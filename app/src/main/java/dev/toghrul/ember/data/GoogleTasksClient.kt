package dev.toghrul.ember.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.*
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

data class GoogleTasksHttpResponse(
    val statusCode: Int,
    val body: String,
    val etag: String? = null,
    val retryAfterSeconds: Long? = null,
)

interface GoogleTasksTransport {
    suspend fun get(url: String, headers: Map<String, String>): GoogleTasksHttpResponse
}

class HttpUrlConnectionTransport(
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000,
) : GoogleTasksTransport {
    override suspend fun get(url: String, headers: Map<String, String>): GoogleTasksHttpResponse {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doInput = true
            doOutput = false
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val etag = conn.getHeaderField("ETag")
            val retryAfter = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
            GoogleTasksHttpResponse(code, body, etag, retryAfter)
        } finally {
            conn.disconnect()
        }
    }
}

data class RemoteTaskList(
    val id: String,
    val title: String,
    val etag: String?,
    val updatedAtMs: Long?,
)

data class RemoteTask(
    val id: String,
    val listId: String,
    val title: String,
    val notes: String?,
    val status: String?,
    val dueDate: String?,
    val etag: String?,
    val updatedAtMs: Long?,
    val deleted: Boolean,
    val hidden: Boolean,
)

sealed interface RemotePageResult<out T> {
    data object NotModified : RemotePageResult<Nothing>
    data class Ok<T>(val items: List<T>, val etag: String?) : RemotePageResult<T>
    data class Error(val statusCode: Int, val message: String, val retryable: Boolean) : RemotePageResult<Nothing>
}

class GoogleTasksApiClient(
    private val transport: GoogleTasksTransport = HttpUrlConnectionTransport(),
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val maxRetries: Int = 3,
    private val sleepMs: suspend (Long) -> Unit = { delay(it) },
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchAllTaskLists(accessToken: String, etag: String? = null): RemotePageResult<RemoteTaskList> {
        val all = mutableListOf<RemoteTaskList>()
        var pageToken: String? = null
        var latestEtag: String? = null
        val visitedTokens = mutableSetOf<String>()
        while (true) {
            val query = buildList {
                add("maxResults=100")
                if (pageToken != null) add("pageToken=${encode(pageToken)}")
            }.joinToString("&")
            val url = "${baseUrl.trimEnd('/')}/users/@me/lists?$query"
            val headers = buildHeaders(accessToken, if (pageToken == null) etag else null)
            val response = executeWithBackoff(url, headers)
                ?: return RemotePageResult.Error(0, "Network error while contacting Google Tasks.", retryable = true)
            when (response.statusCode) {
                304 -> return if (pageToken == null) RemotePageResult.NotModified else RemotePageResult.Ok(all, latestEtag)
                in 200..299 -> {
                    val root = parseObject(response.body)
                        ?: return RemotePageResult.Error(response.statusCode, "Invalid Google Tasks list response.", retryable = false)
                    latestEtag = response.etag ?: root.stringOrNull("etag") ?: latestEtag
                    val items = root["items"] as? JsonArray ?: JsonArray(emptyList())
                    for (el in items) {
                        val obj = el as? JsonObject ?: continue
                        val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: continue
                        val title = obj.stringOrNull("title")?.trim().orEmpty().ifEmpty { "Untitled list" }
                        all += RemoteTaskList(
                            id = id,
                            title = title.take(256),
                            etag = obj.stringOrNull("etag")?.take(256),
                            updatedAtMs = parseIsoInstantMs(obj.stringOrNull("updated")),
                        )
                    }
                    val next = root.stringOrNull("nextPageToken")?.takeIf { it.isNotBlank() } ?: break
                    if (!visitedTokens.add(next)) break
                    pageToken = next
                }
                else -> return httpError(response)
            }
        }
        return RemotePageResult.Ok(all, latestEtag)
    }

    suspend fun fetchAllTasks(
        accessToken: String,
        listId: String,
        updatedMin: String? = null,
        etag: String? = null,
    ): RemotePageResult<RemoteTask> {
        val all = mutableListOf<RemoteTask>()
        var pageToken: String? = null
        var latestEtag: String? = null
        val visitedTokens = mutableSetOf<String>()
        while (true) {
            val query = buildList {
                add("maxResults=100")
                add("showCompleted=true")
                add("showHidden=true")
                add("showDeleted=true")
                if (!updatedMin.isNullOrBlank()) add("updatedMin=${encode(updatedMin)}")
                if (pageToken != null) add("pageToken=${encode(pageToken)}")
            }.joinToString("&")
            val url = "${baseUrl.trimEnd('/')}/lists/${encode(listId)}/tasks?$query"
            val headers = buildHeaders(accessToken, if (pageToken == null) etag else null)
            val response = executeWithBackoff(url, headers)
                ?: return RemotePageResult.Error(0, "Network error while syncing task list.", retryable = true)
            when (response.statusCode) {
                304 -> return if (pageToken == null) RemotePageResult.NotModified else RemotePageResult.Ok(all, latestEtag)
                in 200..299 -> {
                    val root = parseObject(response.body)
                        ?: return RemotePageResult.Error(response.statusCode, "Invalid Google Tasks items response.", retryable = false)
                    latestEtag = response.etag ?: root.stringOrNull("etag") ?: latestEtag
                    val items = root["items"] as? JsonArray ?: JsonArray(emptyList())
                    for (el in items) {
                        val obj = el as? JsonObject ?: continue
                        val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: continue
                        val title = obj.stringOrNull("title")?.trim().orEmpty().ifEmpty { "Untitled task" }
                        all += RemoteTask(
                            id = id,
                            listId = listId,
                            title = title,
                            notes = obj.stringOrNull("notes"),
                            status = obj.stringOrNull("status"),
                            dueDate = parseGoogleDueDate(obj.stringOrNull("due")),
                            etag = obj.stringOrNull("etag")?.take(256),
                            updatedAtMs = parseIsoInstantMs(obj.stringOrNull("updated")),
                            deleted = obj.boolOrFalse("deleted"),
                            hidden = obj.boolOrFalse("hidden"),
                        )
                    }
                    val next = root.stringOrNull("nextPageToken")?.takeIf { it.isNotBlank() } ?: break
                    if (!visitedTokens.add(next)) break
                    pageToken = next
                }
                else -> return httpError(response)
            }
        }
        return RemotePageResult.Ok(all, latestEtag)
    }

    private suspend fun executeWithBackoff(url: String, headers: Map<String, String>): GoogleTasksHttpResponse? {
        var attempt = 0
        var backoffMs = 500L
        while (true) {
            val response = try {
                transport.get(url, headers)
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                if (attempt >= maxRetries) return null
                sleepMs(backoffMs)
                attempt++
                backoffMs = (backoffMs * 2).coerceAtMost(8_000L)
                continue
            }
            val retryableRateOrServer = response.statusCode == 429 ||
                response.statusCode in 500..599 ||
                (response.statusCode == 403 && isRateLimit403(response.body))
            if (retryableRateOrServer && attempt < maxRetries) {
                val waitMs = response.retryAfterSeconds?.let { (it * 1_000L).coerceIn(100L, 15_000L) } ?: backoffMs
                sleepMs(waitMs)
                attempt++
                backoffMs = (backoffMs * 2).coerceAtMost(8_000L)
                continue
            }
            return response
        }
    }

    private fun buildHeaders(accessToken: String, etag: String?): Map<String, String> = buildMap {
        put("Authorization", "Bearer $accessToken")
        put("Accept", "application/json")
        if (!etag.isNullOrBlank()) put("If-None-Match", etag)
    }

    private fun parseObject(raw: String): JsonObject? = try {
        json.parseToJsonElement(raw) as? JsonObject
    } catch (_: Exception) {
        null
    }

    private fun httpError(response: GoogleTasksHttpResponse): RemotePageResult.Error {
        val retryable = response.statusCode == 429 || response.statusCode in 500..599 ||
            (response.statusCode == 403 && isRateLimit403(response.body))
        val msg = when (response.statusCode) {
            401 -> "Google Tasks authorization expired or invalid (HTTP 401)."
            403 -> if (retryable) "Google Tasks rate limit reached (HTTP 403)." else "Google Tasks access denied (HTTP 403)."
            429 -> "Google Tasks rate limit exceeded (HTTP 429)."
            else -> "Google Tasks request failed (HTTP ${response.statusCode})."
        }
        return RemotePageResult.Error(response.statusCode, sanitizeSyncError(msg), retryable)
    }

    private fun isRateLimit403(body: String): Boolean {
        val lower = body.lowercase(Locale.ROOT)
        return "ratelimitexceeded" in lower || "userratelimitexceeded" in lower || "quotaexceeded" in lower
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.boolOrFalse(key: String): Boolean =
        (this[key] as? JsonPrimitive)?.booleanOrNull ?: false

    companion object {
        const val DEFAULT_BASE_URL = "https://tasks.googleapis.com/tasks/v1"
        const val READONLY_SCOPE = "https://www.googleapis.com/auth/tasks.readonly"

        /** Google Tasks `due` is RFC-3339 midnight UTC representing a date-only due date. */
        fun parseGoogleDueDate(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val prefix = raw.trim().take(10)
            return try {
                val parsed = LocalDate.parse(prefix)
                if (parsed.toString() == prefix) prefix else null
            } catch (_: Exception) {
                null
            }
        }

        fun parseIsoInstantMs(raw: String?): Long? {
            if (raw.isNullOrBlank()) return null
            return try {
                Instant.parse(raw.trim()).toEpochMilli().coerceAtLeast(0L)
            } catch (_: Exception) {
                null
            }
        }

        fun sanitizeSyncError(raw: String): String {
            val cleaned = raw
                .replace(Regex("(?i)bearer\\s+[a-z0-9._~+/=-]+"), "[redacted]")
                .replace(Regex("ya29\\.[a-zA-Z0-9._-]+"), "[redacted]")
                .replace(Regex("(?i)(access_?token|refresh_?token|client_?secret|id_?token)\\s*[:=]\\s*\\S+"), "$1=[redacted]")
                .replace(Regex("(?i)(accesstoken|refreshtoken|clientsecret|idtoken|access_token|refresh_token|client_secret|id_token)"), "credential")
                .trim()
            return cleaned.take(500).ifEmpty { "Google Tasks sync failed." }
        }
    }
}
