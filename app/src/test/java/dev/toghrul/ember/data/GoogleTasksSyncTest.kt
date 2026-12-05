package dev.toghrul.ember.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GoogleTasksSyncTest {
    private lateinit var db: EmberDatabase
    private lateinit var store: EmberStore
    private var nowWall = 1_795_000_000_000L

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EmberDatabase::class.java).allowMainThreadQueries().build()
        store = EmberStore(db) { ClockReading(nowWall, 1000L, 1) }
    }

    @After fun tearDown() { db.close() }

    @Test fun missingCredentialsRecordsStatusAndPreservesLocalTasks() = runBlocking {
        store.dao.saveTask(TaskRecord("local-1", "Local study task", createdAt = 1))
        val repo = GoogleTasksSyncRepository(store, GoogleTasksApiClient(FakeTransport(emptyMap()), sleepMs = {})) { nowWall }

        val res = repo.syncReadOnly(null)
        assertTrue(res is GoogleTasksSyncResult.MissingCredentials)
        assertEquals("NO_CREDENTIALS", store.dao.syncState(GOOGLE_TASKS_PROVIDER)?.lastStatus)
        assertEquals(1, store.dao.tasks().size)
    }

    @Test fun paginatesDeduplicatesAcrossListMoveAndHandlesTombstones() = runBlocking {
        val requests = mutableListOf<String>()
        val responses = mutableMapOf<String, MutableList<GoogleTasksHttpResponse>>()
        fun enqueue(match: String, vararg res: GoogleTasksHttpResponse) {
            responses.getOrPut(match) { mutableListOf() }.addAll(res)
        }

        // Sync 1: 2 pages of lists, task g-1 in list-A
        enqueue("/users/@me/lists?maxResults=100",
            GoogleTasksHttpResponse(200, """{"items":[{"id":"list-A","title":"Manage","etag":"eL1"}],"nextPageToken":"p2"}""", etag = "eL1"))
        enqueue("pageToken=p2",
            GoogleTasksHttpResponse(200, """{"items":[{"id":"list-B","title":"Projects","etag":"eL2"}]}""", etag = "eL2"))
        enqueue("/lists/list-A/tasks?",
            GoogleTasksHttpResponse(200, """{"items":[{"id":"g-1","title":"Read chapter 3","notes":"Linear algebra","due":"2026-12-10T00:00:00.000Z","updated":"2026-11-28T10:00:00.000Z","etag":"et1"}]}""", etag = "etA"))
        enqueue("/lists/list-B/tasks?",
            GoogleTasksHttpResponse(200, """{"items":[]}""", etag = "etB"))

        val transport = object : GoogleTasksTransport {
            override suspend fun get(url: String, headers: Map<String, String>): GoogleTasksHttpResponse {
                requests += url
                val key = responses.keys.first { key -> url.contains(key) && responses[key]!!.isNotEmpty() }
                return responses[key]!!.removeAt(0)
            }
        }
        val repo = GoogleTasksSyncRepository(store, GoogleTasksApiClient(transport, sleepMs = {})) { nowWall }
        val r1 = repo.syncReadOnly("test-token-1") as GoogleTasksSyncResult.Synced
        assertEquals(2, r1.listsSynced)
        assertEquals(1, r1.tasksUpserted)
        val firstTask = store.dao.taskByExternalId(TaskSourceProvider.GOOGLE_TASKS, "g-1")!!
        assertEquals("list-A", firstTask.externalListId)
        assertEquals("2026-12-10", firstTask.dueDate)
        // Attach a local session to prove history survives updates & tombstones
        store.dao.saveSession(SessionRecord("s-1", firstTask.id, status = SessionStatus.FINISHED, durationMs = 600_000, remainingMs = 0, startedAtMs = nowWall - 700_000, endedAtMs = nowWall - 100_000, activeSlot = null, activeDurationMs = 600_000))

        // Sync 2: g-1 moved to list-B (`tasks.move`) and later marked deleted; list-A returns 304 Not Modified
        nowWall += 60_000L
        enqueue("/users/@me/lists?maxResults=100",
            GoogleTasksHttpResponse(200, """{"items":[{"id":"list-A","title":"Manage"},{"id":"list-B","title":"Projects"}]}"""))
        enqueue("/lists/list-A/tasks?", GoogleTasksHttpResponse(304, ""))
        enqueue("/lists/list-B/tasks?",
            GoogleTasksHttpResponse(200, """{"items":[{"id":"g-1","title":"Read chapter 3 (moved)","deleted":true,"updated":"2026-11-28T10:01:00.000Z"}]}"""))

        val r2 = repo.syncReadOnly("test-token-1") as GoogleTasksSyncResult.Synced
        assertEquals(1, r2.tasksUpserted)
        val allGoogle = store.dao.tasks().filter { it.sourceProvider == TaskSourceProvider.GOOGLE_TASKS }
        assertEquals("Move must never duplicate task", 1, allGoogle.size)
        assertEquals(firstTask.id, allGoogle.single().id)
        assertEquals("list-B", allGoogle.single().externalListId)
        assertTrue(allGoogle.single().externalDeleted)
        assertTrue(allGoogle.single().archived)
        assertEquals("Historical session must remain intact", 1, store.dao.sessions().size)
        assertTrue(requests.any { "showDeleted=true" in it && "showHidden=true" in it && "showCompleted=true" in it })
    }

    @Test fun retries429AndSanitizesSecretsInErrors() = runBlocking {
        var calls = 0
        val backoffDelays = mutableListOf<Long>()
        val transport = object : GoogleTasksTransport {
            override suspend fun get(url: String, headers: Map<String, String>): GoogleTasksHttpResponse {
                calls++
                return if (calls == 1) GoogleTasksHttpResponse(429, "rateLimitExceeded", retryAfterSeconds = 1)
                else GoogleTasksHttpResponse(401, "Invalid Bearer ya29.secret_token_value")
            }
        }
        val repo = GoogleTasksSyncRepository(store, GoogleTasksApiClient(transport, maxRetries = 2, sleepMs = { backoffDelays += it })) { nowWall }
        val result = repo.syncReadOnly("ya29.secret_token_value")
        assertTrue(result is GoogleTasksSyncResult.Failed)
        assertEquals(2, calls)
        assertEquals(listOf(1000L), backoffDelays)
        val storedError = store.dao.syncState(GOOGLE_TASKS_PROVIDER)?.lastError.orEmpty()
        assertFalse(storedError.contains("ya29."))
        assertFalse(storedError.lowercase().contains("bearer "))
        // Must pass BackupCodec validation without secret-pattern rejection
        BackupCodec.validate(store.snapshot())
    }

    @Test fun onlyAllowlistedListsAreFetchedStoredAndShownAcrossResyncs() = runBlocking {
        // A pre-allowlist cache: a Movie Wishlist list row and task with local focus history.
        store.dao.saveGoogleTaskLists(listOf(GoogleTaskListRecord("list-W", "Movie Wishlist", lastSyncedAtMs = 1)))
        store.dao.saveTask(TaskRecord("gtask-old", "Watch Dune", createdAt = 1, sourceProvider = TaskSourceProvider.GOOGLE_TASKS,
            externalTaskId = "w-1", externalListId = "list-W"))
        store.dao.saveSession(SessionRecord("s-old", "gtask-old", status = SessionStatus.FINISHED, durationMs = 60_000, remainingMs = 0,
            startedAtMs = nowWall - 120_000, endedAtMs = nowWall - 60_000, activeSlot = null, activeDurationMs = 60_000))

        val transport = ScriptedTransport()
        transport.enqueue("/users/@me/lists?maxResults=100", GoogleTasksHttpResponse(200, """{"items":[
            {"id":"list-M","title":"Manage"},{"id":"list-W","title":"Movie Wishlist"},
            {"id":"list-U","title":"University"},{"id":"list-P","title":"Projects"}]}"""))
        transport.enqueue("/lists/list-M/tasks?", GoogleTasksHttpResponse(200, """{"items":[{"id":"m-1","title":"Pay rent"}]}""", etag = "eM"))
        transport.enqueue("/lists/list-U/tasks?", GoogleTasksHttpResponse(200, """{"items":[{"id":"u-1","title":"Linear algebra HW"}]}""", etag = "eU"))
        transport.enqueue("/lists/list-P/tasks?", GoogleTasksHttpResponse(200, """{"items":[{"id":"p-1","title":"Ember release"}]}""", etag = "eP"))
        val repo = GoogleTasksSyncRepository(store, GoogleTasksApiClient(transport, sleepMs = {})) { nowWall }

        val r1 = repo.syncReadOnly("test-token") as GoogleTasksSyncResult.Synced
        assertEquals(3, r1.listsSynced)
        assertEquals(3, r1.tasksUpserted)
        assertFalse("Unapproved list tasks must never be fetched", transport.requests.any { "/lists/list-W/" in it })
        assertEquals(setOf("list-M", "list-U", "list-P"), store.dao.googleTaskLists().map { it.externalListId }.toSet())
        assertNotNull("Cached task rows are kept, never hard-deleted", store.dao.taskByExternalId(TaskSourceProvider.GOOGLE_TASKS, "w-1"))
        assertEquals("Historical sessions stay intact", listOf("s-old"), store.dao.sessions().map { it.id })

        suspend fun columns() = homepageTaskColumns(store.dao.tasks(), store.dao.googleTaskLists(), emptyList())
            .map { c -> c.title to c.tasks.map { it.name } }
        val expected = listOf("Manage" to listOf("Pay rent"), "University" to listOf("Linear algebra HW"), "Projects" to listOf("Ember release"))
        assertEquals(expected, columns())

        // Resync: a new "Groceries" list appears; allowlisted lists are unchanged (304).
        nowWall += 60_000L
        transport.requests.clear()
        transport.enqueue("/users/@me/lists?maxResults=100", GoogleTasksHttpResponse(200, """{"items":[
            {"id":"list-M","title":"Manage"},{"id":"list-W","title":"Movie Wishlist"},{"id":"list-G","title":"Groceries"},
            {"id":"list-U","title":"University"},{"id":"list-P","title":"Projects"}]}"""))
        listOf("M", "U", "P").forEach { transport.enqueue("/lists/list-$it/tasks?", GoogleTasksHttpResponse(304, "")) }
        val r2 = repo.syncReadOnly("test-token") as GoogleTasksSyncResult.Synced
        assertEquals(0, r2.tasksUpserted)
        assertFalse(transport.requests.any { "/lists/list-W/" in it || "/lists/list-G/" in it })
        assertEquals(setOf("list-M", "list-U", "list-P"), store.dao.googleTaskLists().map { it.externalListId }.toSet())
        // Reading straight from Room again (as after an app restart) yields the same three columns.
        assertEquals(expected, columns())
        assertEquals(listOf("s-old"), store.dao.sessions().map { it.id })
    }

    @Test fun listRenamedIntoAllowlistGetsAFullFetchOfItsOlderTasks() = runBlocking {
        val transport = ScriptedTransport()
        // Sync 1: "Practice & Projects" is not allowlisted, so it is skipped and reported.
        transport.enqueue("/users/@me/lists?maxResults=100", GoogleTasksHttpResponse(200, """{"items":[
            {"id":"list-M","title":"Manage"},{"id":"list-P","title":"Practice & Projects"}]}"""))
        transport.enqueue("/lists/list-M/tasks?", GoogleTasksHttpResponse(200, """{"items":[{"id":"m-1","title":"Pay rent"}]}""", etag = "eM"))
        val repo = GoogleTasksSyncRepository(store, GoogleTasksApiClient(transport, sleepMs = {})) { nowWall }
        val r1 = repo.syncReadOnly("test-token") as GoogleTasksSyncResult.Synced
        assertEquals(listOf("Practice & Projects"), r1.skippedListTitles)
        assertTrue(googleSyncMessage(r1).contains("Not synced: Practice & Projects"))
        assertFalse(transport.requests.any { "/lists/list-P/" in it })

        // Sync 2: the user renamed it to "Projects:". Its old task (last updated long before sync 1) must arrive.
        nowWall += 60_000L
        transport.requests.clear()
        transport.enqueue("/users/@me/lists?maxResults=100", GoogleTasksHttpResponse(200, """{"items":[
            {"id":"list-M","title":"Manage"},{"id":"list-P","title":"Projects:"}]}"""))
        transport.enqueue("/lists/list-M/tasks?", GoogleTasksHttpResponse(304, ""))
        transport.enqueue("/lists/list-P/tasks?", GoogleTasksHttpResponse(200,
            """{"items":[{"id":"p-1","title":"Ember release","updated":"2026-01-01T00:00:00.000Z"}]}""", etag = "eP"))
        val r2 = repo.syncReadOnly("test-token") as GoogleTasksSyncResult.Synced
        assertEquals(2, r2.listsSynced)
        assertTrue(r2.skippedListTitles.isEmpty())
        val pRequest = transport.requests.single { "/lists/list-P/tasks?" in it }
        assertFalse("A newly allowlisted list must be fetched in full", "updatedMin=" in pRequest)
        assertTrue("Cached lists stay incremental", transport.requests.single { "/lists/list-M/tasks?" in it }.contains("updatedMin="))
        val columns = homepageTaskColumns(store.dao.tasks(), store.dao.googleTaskLists(), emptyList())
        assertEquals(listOf(listOf("Pay rent"), emptyList(), listOf("Ember release")), columns.map { c -> c.tasks.map { it.name } })
    }

    private class ScriptedTransport : GoogleTasksTransport {
        val requests = mutableListOf<String>()
        private val responses = linkedMapOf<String, MutableList<GoogleTasksHttpResponse>>()
        fun enqueue(match: String, vararg res: GoogleTasksHttpResponse) { responses.getOrPut(match) { mutableListOf() }.addAll(res) }
        override suspend fun get(url: String, headers: Map<String, String>): GoogleTasksHttpResponse {
            requests += url
            val key = responses.keys.firstOrNull { url.contains(it) && responses[it]!!.isNotEmpty() }
                ?: return GoogleTasksHttpResponse(500, "unexpected request")
            return responses[key]!!.removeAt(0)
        }
    }

    private class FakeTransport(private val map: Map<String, GoogleTasksHttpResponse>) : GoogleTasksTransport {
        override suspend fun get(url: String, headers: Map<String, String>): GoogleTasksHttpResponse =
            map[url] ?: GoogleTasksHttpResponse(500, "unexpected")
    }
}
