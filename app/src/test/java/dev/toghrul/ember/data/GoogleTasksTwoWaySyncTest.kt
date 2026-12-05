package dev.toghrul.ember.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Status
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Two-way Google Tasks behaviour: completion push (Ember → Google), completion pull (Google → Ember), worker, outbox. */
@RunWith(RobolectricTestRunner::class)
class GoogleTasksTwoWaySyncTest {
    private lateinit var db: EmberDatabase
    private lateinit var store: EmberStore
    private val utc: ZoneId = ZoneOffset.UTC
    private val today = LocalDate.parse("2026-12-06")
    private var nowWall = today.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val outbox = InMemoryGoogleTasksOutbox()
    private val transport = Scripted()

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EmberDatabase::class.java).allowMainThreadQueries().build()
        store = EmberStore(db) { ClockReading(nowWall, 1000L, 1) }
    }

    @After fun tearDown() { db.close() }

    private fun repo() = GoogleTasksSyncRepository(store, GoogleTasksApiClient(transport, maxRetries = 1, sleepMs = {}), outbox, utc) { nowWall }
    private fun iso(date: LocalDate, hour: Int = 8) = date.atTime(hour, 0).toInstant(ZoneOffset.UTC).toString()
    private fun lists() = GoogleTasksHttpResponse(200, """{"items":[{"id":"list-M","title":"Manage"},{"id":"list-U","title":"University"},{"id":"list-P","title":"Projects"}]}""")
    private fun empty() = GoogleTasksHttpResponse(200, """{"items":[]}""")
    private fun tasks(vararg items: String) = GoogleTasksHttpResponse(200, """{"items":[${items.joinToString(",")}]}""")
    private fun open(id: String, title: String) = """{"id":"$id","title":"$title","status":"needsAction","updated":"${iso(today.minusDays(3))}"}"""
    private fun done(id: String, title: String, on: LocalDate) = """{"id":"$id","title":"$title","status":"completed","completed":"${iso(on)}","updated":"${iso(on)}"}"""

    /** First sync: one open task "Pay rent" in Manage. Returns its Ember id. */
    private suspend fun seedOpenTask(): String {
        transport.enqueue("/users/@me/lists?", lists())
        transport.enqueue("/lists/list-M/tasks?", tasks(open("m-1", "Pay rent")))
        transport.enqueue("/lists/list-U/tasks?", empty())
        transport.enqueue("/lists/list-P/tasks?", empty())
        assertTrue(repo().sync("t") is GoogleTasksSyncResult.Synced)
        transport.requests.clear()
        return store.dao.taskByExternalId(TaskSourceProvider.GOOGLE_TASKS, "m-1")!!.id
    }

    private fun resyncUnchanged() {
        transport.enqueue("/users/@me/lists?", lists())
        listOf("M", "U", "P").forEach { transport.enqueue("/lists/list-$it/tasks?", GoogleTasksHttpResponse(304, "")) }
    }

    private suspend fun columns(day: LocalDate = today) =
        homepageTaskColumns(store.dao.tasks(), store.dao.googleTaskLists(), emptyList(), store.dao.completions(), day.toString())
            .associate { c -> c.title to c.tasks.map { it.name } }

    @Test fun completionInEmberIsPushedToGoogleAndKeptAfterThePull() = runBlocking {
        val id = seedOpenTask()
        store.setCompleted(id, true)
        outbox.put(PendingCompletion("m-1", "list-M", completed = true))
        transport.enqueuePatch("/lists/list-M/tasks/m-1", GoogleTasksHttpResponse(200, """{"id":"m-1","status":"completed","etag":"e2","updated":"${iso(today, 9)}"}"""))
        // The pull finds nothing newer than the push, so the etag Google returned for the PATCH is kept.
        transport.enqueue("/users/@me/lists?", lists())
        transport.enqueue("/lists/list-M/tasks?", GoogleTasksHttpResponse(304, ""))
        transport.enqueue("/lists/list-U/tasks?", GoogleTasksHttpResponse(304, ""))
        transport.enqueue("/lists/list-P/tasks?", GoogleTasksHttpResponse(304, ""))

        val res = repo().sync("t") as GoogleTasksSyncResult.Synced
        assertEquals(1, res.pushed)
        assertNull(res.pushError)
        assertEquals("""{"status":"completed"}""", transport.patches.single().second)
        assertTrue(outbox.pending().isEmpty())
        assertEquals(listOf(today.toString()), store.dao.completionsForTask(id).map { it.date })
        assertEquals("e2", store.dao.taskByExternalId(TaskSourceProvider.GOOGLE_TASKS, "m-1")!!.externalEtag)
        // Today it stays visible (checked); tomorrow it is gone.
        assertEquals(listOf("Pay rent"), columns()["Manage"])
        assertEquals(emptyList<String>(), columns(today.plusDays(1))["Manage"])
    }

    @Test fun reopeningInEmberSendsNeedsActionAndClearsTheCompletedTime() = runBlocking {
        val id = seedOpenTask()
        store.setCompleted(id, true)
        store.setCompleted(id, false)
        assertTrue(store.dao.completionsForTask(id).isEmpty())
        outbox.put(PendingCompletion("m-1", "list-M", completed = true))
        outbox.put(PendingCompletion("m-1", "list-M", completed = false)) // latest change wins
        transport.enqueuePatch("/lists/list-M/tasks/m-1", GoogleTasksHttpResponse(200, """{"id":"m-1","status":"needsAction"}"""))
        resyncUnchanged()
        val res = repo().sync("t") as GoogleTasksSyncResult.Synced
        assertEquals(1, res.pushed)
        assertEquals("""{"status":"needsAction","completed":null}""", transport.patches.single().second)
    }

    @Test fun offlinePushStaysQueuedAndLocalStateWinsOverGoogle() = runBlocking {
        val id = seedOpenTask()
        store.setCompleted(id, true)
        outbox.put(PendingCompletion("m-1", "list-M", completed = true))
        transport.enqueuePatch("/lists/list-M/tasks/m-1", GoogleTasksHttpResponse(503, "backend"), GoogleTasksHttpResponse(503, "backend"))
        // Google still reports the task open (the change never arrived).
        transport.enqueue("/users/@me/lists?", lists())
        transport.enqueue("/lists/list-M/tasks?", tasks(open("m-1", "Pay rent")))
        transport.enqueue("/lists/list-U/tasks?", GoogleTasksHttpResponse(304, ""))
        transport.enqueue("/lists/list-P/tasks?", GoogleTasksHttpResponse(304, ""))

        val res = repo().sync("t") as GoogleTasksSyncResult.Synced
        assertEquals(0, res.pushed)
        assertNotNull(res.pushError)
        assertEquals(listOf("m-1"), outbox.pending().map { it.externalTaskId })
        assertEquals("Ember's pending completion must not be undone by Google's stale state", 1, store.dao.completionsForTask(id).size)
        assertTrue(googleSyncMessage(res).contains("Couldn't update Google"))
    }

    @Test fun readOnlyPermissionKeepsTheChangeQueuedWithAClearMessage() = runBlocking {
        seedOpenTask()
        outbox.put(PendingCompletion("m-1", "list-M", completed = true))
        transport.enqueuePatch("/lists/list-M/tasks/m-1",
            GoogleTasksHttpResponse(403, """{"error":{"errors":[{"reason":"insufficientPermissions"}],"message":"Request had insufficient authentication scopes."}}"""))
        resyncUnchanged()
        val res = repo().sync("t") as GoogleTasksSyncResult.Synced
        assertTrue(res.pushError!!, res.pushError!!.contains("allow Ember to manage your tasks"))
        assertEquals(1, outbox.pending().size)
        assertEquals(res.pushError, store.dao.syncState(GOOGLE_TASKS_PROVIDER)!!.lastError)
    }

    @Test fun taskDeletedInGoogleDropsItsQueuedChange() = runBlocking {
        seedOpenTask()
        outbox.put(PendingCompletion("m-1", "list-M", completed = true))
        transport.enqueuePatch("/lists/list-M/tasks/m-1", GoogleTasksHttpResponse(404, "not found"))
        resyncUnchanged()
        val res = repo().sync("t") as GoogleTasksSyncResult.Synced
        assertNull(res.pushError)
        assertTrue(outbox.pending().isEmpty())
    }

    @Test fun completingInGoogleShowsCompletedInEmberAndReopeningClearsIt() = runBlocking {
        val id = seedOpenTask()
        nowWall += 3 * 60_000L
        transport.enqueue("/users/@me/lists?", lists())
        transport.enqueue("/lists/list-M/tasks?", tasks(done("m-1", "Pay rent", today)))
        transport.enqueue("/lists/list-U/tasks?", GoogleTasksHttpResponse(304, ""))
        transport.enqueue("/lists/list-P/tasks?", GoogleTasksHttpResponse(304, ""))
        repo().sync("t")
        assertEquals(listOf(today.toString()), store.dao.completionsForTask(id).map { it.date })
        assertTrue(statistics(store.dao.tasks().single { it.id == id }, store.dao.completions(), today).completedToday)

        nowWall += 3 * 60_000L
        transport.enqueue("/users/@me/lists?", lists())
        transport.enqueue("/lists/list-M/tasks?", tasks(open("m-1", "Pay rent")))
        transport.enqueue("/lists/list-U/tasks?", GoogleTasksHttpResponse(304, ""))
        transport.enqueue("/lists/list-P/tasks?", GoogleTasksHttpResponse(304, ""))
        repo().sync("t")
        assertTrue(store.dao.completionsForTask(id).isEmpty())
        assertEquals(listOf("Pay rent"), columns()["Manage"])
    }

    @Test fun newTasksAreImportedButOldCompletedOrDeletedHistoryIsNot() = runBlocking {
        transport.enqueue("/users/@me/lists?", lists())
        transport.enqueue("/lists/list-M/tasks?", tasks(
            open("m-new", "Call the bank"),
            done("m-today", "Book flights", today),
            done("m-old", "Old chore", today.minusDays(9)),
            """{"id":"m-del","title":"Deleted","deleted":true,"status":"needsAction"}""",
            """{"id":"m-hid","title":"Cleared","hidden":true,"status":"completed","completed":"${iso(today.minusDays(2))}"}""",
        ))
        transport.enqueue("/lists/list-U/tasks?", tasks(open("u-1", "Linear algebra HW")))
        transport.enqueue("/lists/list-P/tasks?", empty())
        repo().sync("t")
        val imported = store.dao.tasks().mapNotNull { it.externalTaskId }.toSet()
        assertEquals(setOf("m-new", "m-today", "u-1"), imported)
        val cols = columns()
        assertEquals(setOf("Call the bank", "Book flights"), cols["Manage"]!!.toSet())
        assertEquals(listOf("Linear algebra HW"), cols["University"])
        assertEquals(emptyList<String>(), cols["Projects"])
    }

    @Test fun incrementalCursorOverlapsTenMinutesForPhoneClockSkew() = runBlocking {
        seedOpenTask()
        val cursor = Instant.parse(store.dao.syncState(GOOGLE_TASKS_PROVIDER)!!.cursorUpdatedMin)
        assertEquals(nowWall - 10 * 60_000L, cursor.toEpochMilli())
    }

    @Test fun reopeningAGoogleTaskInEmberClearsEveryCompletionDay() = runBlocking {
        val id = seedOpenTask()
        store.dao.complete(CompletionRecord(id, today.minusDays(1).toString(), "UTC"))
        store.setCompleted(id, true)
        assertEquals(2, store.dao.completionsForTask(id).size)
        store.setCompleted(id, false)
        assertTrue(store.dao.completionsForTask(id).isEmpty())
        // Local habit tasks keep their day-by-day undo.
        store.dao.saveTask(TaskRecord("local", "Stretch", createdAt = 1))
        store.dao.complete(CompletionRecord("local", today.minusDays(1).toString(), "UTC"))
        store.setCompleted("local", true)
        store.setCompleted("local", false)
        assertEquals(listOf(today.minusDays(1).toString()), store.dao.completionsForTask("local").map { it.date })
    }

    @Test fun setTaskCompletedTargetsTheTaskUrlWithPatch() = runBlocking {
        transport.enqueuePatch("/lists/list%2FA/tasks/t%2B1", GoogleTasksHttpResponse(200, """{"etag":"x"}"""))
        val res = GoogleTasksApiClient(transport, sleepMs = {}).setTaskCompleted("t", "list/A", "t+1", true)
        assertEquals(RemoteWriteResult.Ok("x", null), res)
        assertTrue(transport.patches.single().first.endsWith("/lists/list%2FA/tasks/t%2B1"))
        assertEquals("Bearer t", transport.patchHeaders.single()["Authorization"])
    }

    @Test fun workerSyncsWithASilentTokenAndStaysQuietOtherwise() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        fun worker(token: SilentToken, result: GoogleTasksSyncResult, calls: MutableList<String>) =
            TestListenableWorkerBuilder<GoogleTasksSyncWorker>(ctx).setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker =
                    GoogleTasksSyncWorker(appContext, workerParameters, { token }, { t -> calls += t; result })
            }).build()
        val calls = mutableListOf<String>()
        assertEquals(ListenableWorker.Result.success(), worker(SilentToken.Granted("tok"), GoogleTasksSyncResult.Synced(3, 1, false), calls).doWork())
        assertEquals(listOf("tok"), calls)
        assertEquals(ListenableWorker.Result.retry(), worker(SilentToken.Granted("tok"), GoogleTasksSyncResult.Failed("offline", true), calls).doWork())
        assertEquals(ListenableWorker.Result.success(), worker(SilentToken.Granted("tok"), GoogleTasksSyncResult.Failed("denied", false), calls).doWork())
        calls.clear()
        assertEquals(ListenableWorker.Result.success(), worker(SilentToken.NeedsConsent, GoogleTasksSyncResult.Synced(0, 0, true), calls).doWork())
        assertEquals(ListenableWorker.Result.success(), worker(SilentToken.Unavailable("no play"), GoogleTasksSyncResult.Synced(0, 0, true), calls).doWork())
        assertTrue("No token, no network call", calls.isEmpty())
    }

    @Test fun sharedPrefsOutboxPersistsLatestChangePerTask() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val box = SharedPrefsGoogleTasksOutbox(ctx)
        box.put(PendingCompletion("a", "list-M", true))
        box.put(PendingCompletion("b", "list-U", true))
        box.put(PendingCompletion("a", "list-M", false))
        val reopened = SharedPrefsGoogleTasksOutbox(ctx) // as after an app restart
        assertEquals(setOf(PendingCompletion("a", "list-M", false), PendingCompletion("b", "list-U", true)), reopened.pending().toSet())
        assertTrue(reopened.isPending("b"))
        reopened.remove("b")
        assertFalse(box.isPending("b"))
    }

    @Test fun playServicesFailuresExplainThemselves() {
        assertTrue(GoogleTasksAuthorizer.describeFailure(ApiException(Status(10))).contains("code 10"))
        assertTrue(GoogleTasksAuthorizer.describeFailure(ApiException(Status(10))).contains("preview APK"))
        assertTrue(GoogleTasksAuthorizer.describeFailure(ApiException(Status(7))).contains("internet"))
        assertTrue(GoogleTasksAuthorizer.describeFailure(ApiException(Status(99))).contains("code 99"))
        assertEquals(listOf(GoogleTasksApiClient.TASKS_SCOPE), GoogleTasksAuthorizer.scopes)
    }

    /** Scripted HTTP: GET and PATCH responses queued per URL fragment; records every request. */
    private class Scripted : GoogleTasksTransport {
        val requests = mutableListOf<String>()
        val patches = mutableListOf<Pair<String, String>>()
        val patchHeaders = mutableListOf<Map<String, String>>()
        private val gets = linkedMapOf<String, MutableList<GoogleTasksHttpResponse>>()
        private val patchResponses = linkedMapOf<String, MutableList<GoogleTasksHttpResponse>>()
        fun enqueue(match: String, vararg res: GoogleTasksHttpResponse) { gets.getOrPut(match) { mutableListOf() }.addAll(res) }
        fun enqueuePatch(match: String, vararg res: GoogleTasksHttpResponse) { patchResponses.getOrPut(match) { mutableListOf() }.addAll(res) }
        override suspend fun get(url: String, headers: Map<String, String>): GoogleTasksHttpResponse {
            requests += url
            val key = gets.keys.firstOrNull { url.contains(it) && gets[it]!!.isNotEmpty() } ?: return GoogleTasksHttpResponse(500, "unexpected GET $url")
            return gets[key]!!.removeAt(0)
        }
        override suspend fun patch(url: String, headers: Map<String, String>, body: String): GoogleTasksHttpResponse {
            patches += url to body
            patchHeaders += headers
            val key = patchResponses.keys.firstOrNull { url.contains(it) && patchResponses[it]!!.isNotEmpty() } ?: return GoogleTasksHttpResponse(500, "unexpected PATCH $url")
            return patchResponses[key]!!.removeAt(0)
        }
    }

    @Test fun removedFromEmberStaysRemovedWhenGoogleChangesTheTask() = runBlocking {
        val id = seedOpenTask()
        store.archive(id, true)
        transport.enqueue("/users/@me/lists?", lists())
        transport.enqueue("/lists/list-M/tasks?", tasks("""{"id":"m-1","title":"Pay rent today","status":"needsAction","updated":"${iso(today)}"}"""))
        transport.enqueue("/lists/list-U/tasks?", GoogleTasksHttpResponse(304, ""))
        transport.enqueue("/lists/list-P/tasks?", GoogleTasksHttpResponse(304, ""))
        assertTrue(repo().sync("t") is GoogleTasksSyncResult.Synced)
        val task = store.dao.taskByExternalId(TaskSourceProvider.GOOGLE_TASKS, "m-1")!!
        assertTrue(task.archived)
        assertEquals(emptyList<String>(), columns()["Manage"].orEmpty())
        assertTrue(transport.patches.isEmpty()) // removing never writes to Google
    }
}
