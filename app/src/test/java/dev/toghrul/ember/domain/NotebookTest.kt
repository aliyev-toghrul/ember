package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test

class NotebookTest {
    @Test fun notebookBelongsToTaskAndKeepsTitledOrWrittenLearningEntries() {
        val entry=SessionRecord("s","t",startedAtMs=1000,status=SessionStatus.CANCELLED,activeSlot=null,title="Backpropagation",note="Chain rule")
        val entries=notebookEntries("t",listOf(entry,entry.copy(id="other",taskId="b"),entry.copy(id="blank",title="",note=""),entry.copy(id="break",kind=SessionKind.BREAK)))
        assertEquals(listOf("s"),entries.map{it.id})
        assertEquals("Chain rule",entries.single().note)
    }
    @Test fun newestLearningEntryFirstAndNotesWithoutTitlesStillAppear() {
        val a=SessionRecord("a","t",startedAtMs=1000,title="First")
        val b=SessionRecord("b","t",startedAtMs=2000,note="Next: regularization")
        assertEquals(listOf("b","a"),notebookEntries("t",listOf(a,b)).map{it.id})
    }
    @Test fun focusRouteKeepsFinishedSessionAvailableAfterActiveSlotClears() {
        val finished=SessionRecord("s","t",startedAtMs=1000,status=SessionStatus.FINISHED,remainingMs=0,activeSlot=null)
        assertEquals("s",focusSessionForRoute(null,listOf(finished))?.id)
        assertNull(focusSessionForRoute("removed",listOf(finished)))
    }

    @Test fun expiryKeepsTheSameSaveableKeyForUnsavedDrafts() {
        val active=SessionRecord("s","t",startedAtMs=1000)
        val finished=active.copy(status=SessionStatus.FINISHED,remainingMs=0,activeSlot=null)
        assertEquals("focus:s",focusRouteKey(null,listOf(active)))
        assertEquals("focus:s",focusRouteKey(null,listOf(finished)))
    }

}
