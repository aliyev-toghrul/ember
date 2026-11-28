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
            GoogleTasksHttpResponse(200, """{"items":[{"id":"list-A","title":"Inbox","etag":"eL1"}],"nextPageToken":"p2"}""", etag = "eL1"))
        enqueue("pageToken=p2",
            GoogleTasksHttpResponse(200, """{"items":[{"id":"list-B","title":"Study","etag":"eL2"}]}""", etag = "eL2"))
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
            GoogleTasksHttpResponse(200, """{"items":[{"id":"list-A","title":"Inbox"},{"id":"list-B","title":"Study"}]}"""))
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

    private class FakeTransport(private val map: Map<String, GoogleTasksHttpResponse>) : GoogleTasksTransport {
        override suspend fun get(url: String, headers: Map<String, String>): GoogleTasksHttpResponse =
            map[url] ?: GoogleTasksHttpResponse(500, "unexpected")
    }
}
