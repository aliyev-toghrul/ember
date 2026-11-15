package dev.toghrul.ember.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class DayRepositoryTest {
    private val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),EmberDatabase::class.java).build()
    private val dao get()=db.dao()
    private fun ms(value:String)=Instant.parse(value).toEpochMilli()
    @After fun close(){db.close()}
    @Test fun completionDatesStayPinnedWhileSessionsWorkAndRecallUseTheirOwnInstants()=runBlocking {
        dao.saveTask(TaskRecord("task","Read",createdAt=1))
        dao.complete(CompletionRecord("task","2026-03-08","Asia/Baku","Pinned note"))
        dao.complete(CompletionRecord("task","2026-03-09","Asia/Baku"))
        val start=ms("2026-03-09T02:30:00Z");val end=ms("2026-03-09T05:30:00Z")
        dao.saveSession(SessionRecord("session","task",status=SessionStatus.FINISHED,startedAtMs=start,
            endedAtMs=end,remainingMs=0,activeSlot=null,note="Saved session note"))
        dao.saveWork(WorkRecord("session",firstStep="A real step",independentWork="A saved result",savedAtMs=end+60_000))
        dao.saveRecallPrompt(RecallPromptRecord("prompt","session","Question","Reference",revision="r"))
        dao.saveRecallAttempt(RecallAttemptRecord("attempt","prompt","Question","Reference","Answer",false,RecallAssessment.RECALLED,end+120_000))
        val repo=DayRepository(db);val zone=ZoneId.of("America/New_York")
        val month=repo.month(YearMonth.of(2026,3),zone)
        assertEquals(DayMarker(completions=1,sessions=1),month.markers[LocalDate.of(2026,3,8)])
        assertEquals(DayMarker(completions=1,work=1,recall=1),month.markers[LocalDate.of(2026,3,9)])
        val first=repo.day(LocalDate.of(2026,3,8),zone)
        assertEquals("Pinned note",first.completions.single().detail)
        assertTrue(first.sessions.single().detail.contains("180m elapsed"))
        assertTrue(first.work.isEmpty());assertTrue(first.recall.isEmpty())
        val next=repo.day(LocalDate.of(2026,3,9),zone)
        assertTrue(next.sessions.isEmpty());assertEquals(1,next.work.size);assertEquals(1,next.recall.size)
        assertEquals(1,repo.day(LocalDate.of(2026,3,9),ZoneId.of("Asia/Baku")).sessions.size)
    }
    @Test fun dstDayStopsAtTheNextLocalMidnightAndBreaksDoNotBecomeFocusSessions()=runBlocking {
        dao.saveTask(TaskRecord("task","Read",createdAt=1))
        dao.saveSession(SessionRecord("before","task",status=SessionStatus.CANCELLED,startedAtMs=ms("2026-03-09T03:59:59Z"),activeSlot=null))
        dao.saveSession(SessionRecord("next","task",status=SessionStatus.CANCELLED,startedAtMs=ms("2026-03-09T04:00:00Z"),activeSlot=null))
        dao.saveSession(SessionRecord("break","task",status=SessionStatus.CANCELLED,kind=SessionKind.BREAK,
            startedAtMs=ms("2026-03-08T12:00:00Z"),durationMs=BREAK_DURATION_MS,activeSlot=null))
        val repo=DayRepository(db)
        assertEquals(listOf("before"),repo.day(LocalDate.of(2026,3,8),ZoneId.of("America/New_York")).sessions.map{it.id})
        assertEquals(listOf("next"),repo.day(LocalDate.of(2026,3,9),ZoneId.of("America/New_York")).sessions.map{it.id})
    }
}
