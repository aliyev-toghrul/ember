package dev.toghrul.ember.data

import androidx.room.withTransaction
import dev.toghrul.ember.domain.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.Writer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

@Serializable
data class ExportUsageSource(
    val deviceId: String,
    val displayName: String,
    val kind: String,
    val collectorId: String,
    val metricId: String,
    val enabled: Boolean,
    val consentStartMs: Long,
    val readFloorMs: Long,
    val retainedFromMs: Long,
    val processedThroughMs: Long?,
)

@Serializable
data class ExportUsageWindow(
    val deviceId: String,
    val collectionEpochId: String,
    val windowStartMs: Long,
    val effectiveStartMs: Long,
    val effectiveEndMs: Long,
    val capturedAtMs: Long,
    val checkedAtMs: Long,
    val algorithmVersion: Int,
)

@Serializable
data class ExportUsageInterval(
    val deviceId: String,
    val collectionEpochId: String,
    val windowStartMs: Long,
    val episodeId: String,
    val startMs: Long,
    val endMs: Long,
    val packageName: String,
    val provisional: Boolean,
)

@Serializable
data class FullArchivePayload(
    val formatVersion: Int = 1,
    val exportedAtMs: Long,
    val packagesAnonymized: Boolean,
    val core: Snapshot,
    val usageSources: List<ExportUsageSource>,
    val usageWindows: List<ExportUsageWindow>,
    val usageIntervals: List<ExportUsageInterval>,
)

data class DeleteVerificationResult(
    val coreRowsRemaining: Int,
    val usageWindowRowsRemaining: Int,
    val usageIntervalRowsRemaining: Int,
    val readFloorMs: Long,
) {
    val completelyCleared: Boolean
        get() = coreRowsRemaining == 0 && usageWindowRowsRemaining == 0 && usageIntervalRowsRemaining == 0
}

/**
 * Full user data export (JSON/CSV, unbounded past 8 MiB, excluding OAuth secrets,
 * optional salted SHA-256 package anonymization) and atomic verified all-data deletion.
 */
class DataLifecycleManager(
    private val store: EmberStore,
    private val clearNonEssentialPrefs: () -> Unit = {},
) {
    private val json = Json { prettyPrint = true; encodeDefaults = true }

    suspend fun exportFullArchiveJson(
        writer: Writer,
        anonymizePackages: Boolean = false,
        exportedAtMs: Long = store.clock().wallMs,
    ) {
        val payload = buildArchivePayload(anonymizePackages, exportedAtMs)
        val encoded = json.encodeToString(payload)
        assertNoLeakedSecrets(encoded)
        writer.write(encoded)
        writer.flush()
    }

    suspend fun exportFullArchiveCsv(
        writer: Writer,
        anonymizePackages: Boolean = false,
        exportedAtMs: Long = store.clock().wallMs,
    ) {
        val payload = buildArchivePayload(anonymizePackages, exportedAtMs)
        val sb = StringBuilder()
        sb.appendLine("# Ember Full Archive CSV (formatVersion=1, exportedAtMs=$exportedAtMs, packagesAnonymized=$anonymizePackages)")
        sb.appendLine()
        sb.appendLine("[sessions]")
        sb.appendLine("id,taskId,status,kind,timingMode,startedAtMs,endedAtMs,durationMs,activeDurationMs,breakDurationMs,interruptionCount,expectedDurationMs,difficultyRating,focusRating,startingEnergy,endingEnergy,outcome,hybridGoalTag")
        payload.core.sessions.forEach { s ->
            sb.appendLine(
                listOf(
                    s.id, s.taskId, s.status.name, s.kind.name, s.timingMode.name,
                    s.startedAtMs, s.endedAtMs, s.durationMs, s.activeDurationMs,
                    s.breakDurationMs, s.interruptionCount, s.expectedDurationMs,
                    s.difficultyRating, s.focusRating, s.startingEnergy, s.endingEnergy,
                    s.outcome?.name, s.hybridGoalTag?.name,
                ).joinToString(",") { csvCell(it) },
            )
        }
        sb.appendLine()
        sb.appendLine("[tasks]")
        sb.appendLine("id,name,categoryId,priority,dueDate,sourceProvider,externalTaskId,externalListId,archived")
        payload.core.tasks.forEach { t ->
            sb.appendLine(
                listOf(
                    t.id, t.name, t.categoryId, t.priority, t.dueDate,
                    t.sourceProvider.name, t.externalTaskId, t.externalListId, t.archived,
                ).joinToString(",") { csvCell(it) },
            )
        }
        sb.appendLine()
        sb.appendLine("[available_time_entries]")
        sb.appendLine("id,date,availableMinutes,windowStartMs,windowEndMs,note,createdAtMs")
        payload.core.availableTimeEntries.forEach { e ->
            sb.appendLine(listOf(e.id, e.date, e.availableMinutes, e.windowStartMs, e.windowEndMs, e.note, e.createdAtMs).joinToString(",") { csvCell(it) })
        }
        sb.appendLine()
        sb.appendLine("[usage_intervals]")
        sb.appendLine("deviceId,collectionEpochId,windowStartMs,episodeId,startMs,endMs,packageName,provisional")
        payload.usageIntervals.forEach { u ->
            sb.appendLine(listOf(u.deviceId, u.collectionEpochId, u.windowStartMs, u.episodeId, u.startMs, u.endMs, u.packageName, u.provisional).joinToString(",") { csvCell(it) })
        }
        val text = sb.toString()
        assertNoLeakedSecrets(text)
        writer.write(text)
        writer.flush()
    }

    suspend fun deleteAllUserData(confirmationToken: String, atMs: Long = store.clock().wallMs): DeleteVerificationResult {
        require(confirmationToken == DELETE_CONFIRMATION_TOKEN) {
            "Invalid confirmation token. Deletion aborted."
        }
        return store.mutate {
            val db = store.db
            val dao = db.dao()
            val usageDao = db.usageDao()
            dao.clearAllCoreAndV11Tables()
            usageDao.clearAllIntervals()
            usageDao.clearAllWindows()
            val sources = usageDao.sources()
            var maxFloor = atMs
            for (src in sources) {
                val floor = maxOf(atMs, src.readFloorMs, src.processedThroughMs ?: 0L)
                maxFloor = maxOf(maxFloor, floor)
                usageDao.saveSource(
                    src.copy(
                        enabled = false,
                        generation = Math.addExact(src.generation, 1L),
                        revision = Math.addExact(src.revision, 1L),
                        collectionEpochId = "none",
                        consentStartMs = floor,
                        readFloorMs = floor,
                        retainedFromMs = floor,
                        processedThroughMs = null,
                        frontierJson = null,
                        awaitingAccess = false,
                        hasObservedAccess = false,
                        lastSuccessfulReadAtMs = null,
                        lastCheckedAtMs = null,
                        lastBootCount = null,
                        lastWallMs = null,
                        lastElapsedMs = null,
                        lastProblem = null,
                        provisionalFloorMs = 0L,
                        replayResetReason = null,
                    ),
                )
            }
            clearNonEssentialPrefs()
            val remainingCore = dao.categories().size +
                dao.tasks().size +
                dao.completions().size +
                dao.sessions().size +
                dao.allSessionIntervals().size +
                dao.preferences().size +
                dao.nextSteps().size +
                dao.outcomes().size +
                dao.milestones().size +
                dao.workRecords().size +
                dao.recallPrompts().size +
                dao.recallAttempts().size +
                dao.availableTimeEntries().size +
                dao.googleTaskLists().size +
                dao.syncStates().size +
                dao.experimentConfigs().size +
                dao.dailyCheckins().size +
                dao.readingGoals().size +
                dao.readingLogs().size
            DeleteVerificationResult(
                coreRowsRemaining = remainingCore,
                usageWindowRowsRemaining = usageDao.allWindows().size,
                usageIntervalRowsRemaining = usageDao.allIntervals().size,
                readFloorMs = maxFloor,
            )
        }
    }

    private suspend fun buildArchivePayload(anonymizePackages: Boolean, exportedAtMs: Long): FullArchivePayload {
        val core = store.snapshot().let { snap ->
            snap.copy(
                syncStates = snap.syncStates.map { st ->
                    st.copy(lastError = st.lastError?.let { GoogleTasksApiClient.sanitizeSyncError(it) })
                },
            )
        }
        val usageDao = store.db.usageDao()
        val sources = usageDao.sources()
        val windows = usageDao.allWindows()
        val rawIntervals = usageDao.allIntervals()
        val intervals = if (!anonymizePackages) {
            rawIntervals
        } else {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
            val cache = hashMapOf<String, String>()
            rawIntervals.map { row ->
                val hashed = cache.getOrPut(row.packageName) { "pkg_${sha256Hex("$salt|${row.packageName}").take(16)}" }
                row.copy(packageName = hashed)
            }
        }
        return FullArchivePayload(
            formatVersion = 1,
            exportedAtMs = exportedAtMs,
            packagesAnonymized = anonymizePackages,
            core = core,
            usageSources = sources.map {
                ExportUsageSource(
                    deviceId = it.deviceId,
                    displayName = it.displayName,
                    kind = it.kind,
                    collectorId = it.collectorId,
                    metricId = it.metricId,
                    enabled = it.enabled,
                    consentStartMs = it.consentStartMs,
                    readFloorMs = it.readFloorMs,
                    retainedFromMs = it.retainedFromMs,
                    processedThroughMs = it.processedThroughMs,
                )
            },
            usageWindows = windows.map {
                ExportUsageWindow(
                    deviceId = it.deviceId,
                    collectionEpochId = it.collectionEpochId,
                    windowStartMs = it.windowStartMs,
                    effectiveStartMs = it.effectiveStartMs,
                    effectiveEndMs = it.effectiveEndMs,
                    capturedAtMs = it.capturedAtMs,
                    checkedAtMs = it.checkedAtMs,
                    algorithmVersion = it.algorithmVersion,
                )
            },
            usageIntervals = intervals.map {
                ExportUsageInterval(
                    deviceId = it.deviceId,
                    collectionEpochId = it.collectionEpochId,
                    windowStartMs = it.windowStartMs,
                    episodeId = it.episodeId,
                    startMs = it.startMs,
                    endMs = it.endMs,
                    packageName = it.packageName,
                    provisional = it.provisional,
                )
            },
        )
    }

    private fun csvCell(value: Any?): String {
        if (value == null) return ""
        val raw = value.toString()
        // A leading = + - @ tab or CR makes spreadsheets run the cell as a formula; numbers are left as they are.
        val s = if (value !is Number && raw.isNotEmpty() && raw[0] in "=+-@\t\r") "'$raw" else raw
        return if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${s.replace("\"", "\"\"")}\""
        } else s
    }

    private fun sha256Hex(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun assertNoLeakedSecrets(text: String) {
        val lower = text.lowercase(Locale.ROOT)
        val forbidden = listOf("ya29.", "bearer ", "refresh_token", "client_secret", "access_token", "id_token")
        require(forbidden.none { it in lower }) { "Export blocked: detected forbidden credential pattern." }
    }

    companion object {
        const val DELETE_CONFIRMATION_TOKEN = "DELETE_ALL_EMBER_DATA"
    }
}
