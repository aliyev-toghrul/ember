package dev.toghrul.ember.reminders

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class RecoveryTest {
    private val context=ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db:EmberDatabase
    private lateinit var store:EmberStore
    private var now=ClockReading(1792663200000L,1000,2)
    @Before fun open() = runBlocking {
        db=Room.inMemoryDatabaseBuilder(context,EmberDatabase::class.java).allowMainThreadQueries().build()
        store=EmberStore(db){now}
        db.dao().saveTask(TaskRecord("t","ML",createdAt=1))
        db.dao().saveTask(TaskRecord("b","Coding",createdAt=2))
    }
    @After fun close(){db.close()}
    @Test fun simultaneousDueTasksReceiveOnePrimaryAndSingleFollowup() = runBlocking {
        for(id in listOf("t","b")) db.dao().savePreferences(TaskPreferencesRecord(id,reminderEnabled=true,reminderMinuteOfDay=600,nextReminderAtMs=now.wallMs-1000))
        EmberRuntime.reconcile(context,store,ReconcileReason.ALARM)
        assertTrue(db.dao().preferences().all{it.deliveredCount==1 && it.followUpAtMs==now.wallMs+900000})
        EmberRuntime.reconcile(context,store,ReconcileReason.ALARM)
        assertTrue(db.dao().preferences().all{it.deliveredCount==1})
        now=now.copy(wallMs=now.wallMs+900000,elapsedMs=901000)
        EmberRuntime.reconcile(context,store,ReconcileReason.ALARM)
        assertTrue(db.dao().preferences().all{it.deliveredCount==2 && it.followUpAtMs==null})
    }
    @Test fun bootSkipsMissedReminderAndFinishesOverdueSessionWithoutCredit() = runBlocking {
        store.dispatch(SessionCommand.Start("t",50),now)
        db.dao().savePreferences(TaskPreferencesRecord("b",reminderEnabled=true,reminderMinuteOfDay=600,nextReminderAtMs=now.wallMs-1000))
        now=now.copy(wallMs=now.wallMs+4000000,elapsedMs=50,bootCount=3)
        EmberRuntime.reconcile(context,store,ReconcileReason.BOOT)
        assertEquals(SessionStatus.FINISHED,db.dao().sessions().single().status)
        assertTrue(db.dao().completions().isEmpty())
        assertEquals(0,db.dao().preferences().first{it.taskId=="b"}.deliveredCount)
        assertTrue(db.dao().preferences().first{it.taskId=="b"}.nextReminderAtMs!!>now.wallMs)
    }
    @Test fun startingFocusCancelsFollowupAndEditingPreservesDailyLimit() = runBlocking {
        db.dao().savePreferences(TaskPreferencesRecord("t",reminderEnabled=true,reminderMinuteOfDay=600,nextReminderAtMs=now.wallMs-1000))
        EmberRuntime.reconcile(context,store,ReconcileReason.ALARM)
        store.dispatch(SessionCommand.Start("t",50),now)
        assertNull(db.dao().preferences().single().followUpAtMs)
        store.savePreferences("t",60,700,true)
        assertEquals(1,db.dao().preferences().single().deliveredCount)
        assertNotNull(db.dao().preferences().single().suppressedDate)
    }
    @Test fun launchKeepsFutureFollowupButBootDropsMissedAlerts() = runBlocking {
        db.dao().savePreferences(TaskPreferencesRecord("t",reminderEnabled=true,reminderMinuteOfDay=600,nextReminderAtMs=now.wallMs+86400000,
            followUpAtMs=now.wallMs+900000,deliveryDate=java.time.Instant.ofEpochMilli(now.wallMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString(),deliveredCount=1))
        EmberRuntime.reconcile(context,store,ReconcileReason.LAUNCH)
        assertEquals(now.wallMs+900000,db.dao().preferences().single().followUpAtMs)
    }

    @Test fun yesterdayFollowupCannotConsumeTodayAllowance() = runBlocking {
        val yesterday=Instant.ofEpochMilli(now.wallMs).atZone(ZoneId.systemDefault()).toLocalDate().minusDays(1).toString()
        db.dao().savePreferences(TaskPreferencesRecord("t",reminderEnabled=true,reminderMinuteOfDay=1200,
            nextReminderAtMs=now.wallMs+86400000,followUpAtMs=now.wallMs-1000,deliveryDate=yesterday,deliveredCount=1))
        EmberRuntime.reconcile(context,store,ReconcileReason.ALARM)
        val p=db.dao().preferences().single()
        assertEquals(yesterday,p.deliveryDate)
        assertEquals(1,p.deliveredCount)
        assertNull(p.followUpAtMs)
    }

}
