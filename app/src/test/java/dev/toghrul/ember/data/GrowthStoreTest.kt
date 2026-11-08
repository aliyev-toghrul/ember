package dev.toghrul.ember.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class GrowthStoreTest {
    private lateinit var db: EmberDatabase
    private lateinit var store: EmberStore
    private var now = ClockReading(1000,1000,1)
    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), EmberDatabase::class.java).build()
        store = EmberStore(db) { now }
        db.dao().saveTask(TaskRecord("a","ML",createdAt=1)); db.dao().saveTask(TaskRecord("b","Film",createdAt=2))
    }
    @After fun close() { db.close() }
    private suspend fun start(): SessionRecord {
        store.setNextStep("a","Write the split",null)
        store.createOutcome("a","Build a baseline","Split data","No participant overlap")
        store.dispatch(SessionCommand.Start("a",1,db.dao().milestones().single().id))
        return db.dao().sessions().single()
    }
    @Test fun unfinishedWorkRecallAndReturnPointRemainSeparateFromCompletion() = runBlocking {
        val initial = start()
        now = now.copy(wallMs=21000,elapsedMs=21000)
        store.dispatch(SessionCommand.Cancel(initial.id,initial.generation))
        val session = db.dao().sessions().single()
        val work = db.dao().workRecords().single()
        assertEquals(40000L, session.remainingMs)
        store.saveWork(session,work,work.copy(blocker="Group mapping",independentWork="Loaded the data",assistance=Assistance.HINTS,artifactUrl="https://github.com/example/log"),"Participant split","Checked groups","Inspect group IDs",db.dao().nextSteps().single { it.activeSlot != null })
        val p = RecallPromptRecord("p",session.id,"Why group split?","Avoid participant leakage",revision="new")
        store.saveRecall(null,p)
        val saved = db.dao().recallPrompts().single()
        store.recordRecall(saved,"op","Same person across sets",false,RecallAssessment.NEEDED_HELP,"2026-11-05")
        store.recordRecall(saved,"op","Same person across sets",false,RecallAssessment.NEEDED_HELP,"2026-11-05")
        assertEquals(1,db.dao().recallAttempts().size)
        assertEquals("Inspect group IDs",currentNextStep("a",db.dao().nextSteps())!!.text)
        assertTrue(db.dao().completions().isEmpty()); assertFalse(db.dao().milestones().single().completed)
        val snapshot = BackupCodec.decode(BackupCodec.encode(store.snapshot()))
        store.restore(snapshot)
        assertEquals(snapshot.workRecords,db.dao().workRecords())
        assertEquals(snapshot.recallAttempts,db.dao().recallAttempts())
        assertEquals(snapshot.nextSteps.toSet(),db.dao().nextSteps().toSet())
    }
    @Test fun activeConflictDoesNotAttachAnotherMilestone() = runBlocking {
        val session = start()
        assertEquals(CommandResult.Conflict(session.id),store.dispatch(SessionCommand.Start("b",1)))
        assertEquals(1,db.dao().workRecords().size)
    }
    @Test fun crossTaskAndStaleWorkAreRejectedAtomically() = runBlocking {
        val session = start(); val work = db.dao().workRecords().single()
        db.dao().saveSession(SessionRecord("foreign","b",startedAtMs=1,activeSlot=null,status=SessionStatus.CANCELLED,title="Other note"))
        val before = db.dao().snapshot()
        assertTrue(runCatching { store.saveWork(session,work,work.copy(sourceSessionId="foreign"),"Changed","note","Bad step",currentNextStep("a",db.dao().nextSteps())) }.isFailure)
        assertEquals(before,db.dao().snapshot())
        store.setNextStep("a","Newer",currentNextStep("a",db.dao().nextSteps()))
        assertTrue(runCatching { store.saveWork(session,work,work,"Changed","note","Stale",currentNextStep("a",before.nextSteps)) }.isFailure)
        assertEquals("",db.dao().sessions().first { it.id == session.id }.title)
    }
    @Test fun explicitMilestoneAndOutcomeCompletionRequireTheirOwnActions() = runBlocking {
        start()
        val o = db.dao().outcomes().single(); val m = db.dao().milestones().single()
        assertTrue(runCatching { store.changeOutcome(o,true) }.isFailure)
        store.changeMilestone(m,completed=true)
        assertNull(db.dao().milestones().single().currentSlot)
        store.changeOutcome(o,true)
        assertTrue(db.dao().completions().isEmpty())
        store.changeOutcome(db.dao().outcomes().single(),false)
        store.changeMilestone(db.dao().milestones().single(),completed=false)
        assertFalse(db.dao().milestones().single().completed)
    }
    @Test fun mentalAttemptsAndArchivedOwnersAreValidated() = runBlocking {
        val session=start(); val work=db.dao().workRecords().single()
        store.saveWork(session,work,work,"Topic","Note","Next",currentNextStep("a",db.dao().nextSteps()))
        store.saveRecall(null,RecallPromptRecord("p",session.id,"Question?","Reference",revision="r"))
        val p=db.dao().recallPrompts().single()
        assertTrue(runCatching { store.recordRecall(p,"blank","",false,RecallAssessment.NOT_YET,null) }.isFailure)
        store.recordRecall(p,"mental","",true,RecallAssessment.NOT_YET,null)
        assertTrue(db.dao().recallAttempts().single().mental)
        store.archive("a",true)
        assertTrue(runCatching { store.recordRecall(db.dao().recallPrompts().single(),"blocked","answer",false,RecallAssessment.RECALLED,null) }.isFailure)
    }
    @Test fun focusCannotOverwriteANoteSavedThroughWorkAndTimerChangesPreserveWorkEdits() = runBlocking {
        val session=start(); val work=db.dao().workRecords().single()
        store.dispatch(SessionCommand.Pause(session.id,session.generation))
        // A timer transition changes generation, but not the work being edited.
        store.saveWork(session,work,work.copy(blocker="Keep this"),"B","Newer note","Continue",currentNextStep("a",db.dao().nextSteps()))
        val before=db.dao().snapshot()
        assertTrue(runCatching { store.dispatch(SessionCommand.SaveNote(session.id,"A","Old note", "", "")) }.isFailure)
        assertEquals(before,db.dao().snapshot())
    }
    @Test fun invalidRestoreDoesNotEraseExistingGrowthAndChangedQuestionRejectsOldAttempt() = runBlocking {
        val session=start();val work=db.dao().workRecords().single()
        store.saveWork(session,work,work,"Topic","Note","Next",currentNextStep("a",db.dao().nextSteps()))
        store.saveRecall(null,RecallPromptRecord("p",session.id,"Question","Reference",revision="r"))
        val prompt=db.dao().recallPrompts().single()
        val before=db.dao().snapshot()
        assertTrue(runCatching { store.restore(before.copy(workRecords=listOf(work.copy(milestoneId="missing")))) }.isFailure)
        assertEquals(before,db.dao().snapshot())
        store.restore(before.copy(recallPrompts=listOf(prompt.copy(reference="Restored reference"))))
        assertTrue(runCatching { store.recordRecall(prompt,"old","Answer",false,RecallAssessment.RECALLED,null) }.isFailure)
        assertTrue(db.dao().recallAttempts().isEmpty())
    }
}
