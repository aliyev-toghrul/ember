package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToStream
import java.io.ByteArrayOutputStream

/** Portable observations only. Permission, local identity ownership and replay context are private. */
@Serializable
data class UsageExport(
    val format: String = "ember-usage",val version: Int = 1,
    val exportedAtMs: Long,val selectedRange: UsageRange,val sources: List<UsageExportSource>,
)
@Serializable
data class UsageExportSource(
    val deviceId: String,val displayName: String,val kind: String,val collectorId: String,val metricId: String,
    val revision: Long,val retainedFromMs: Long,val windows: List<UsageExportWindow>,
    val osCompleteness: String = "NOT_ATTESTED",
)
@Serializable
data class UsageExportWindow(
    val collectionEpochId: String,val windowStartMs: Long,val range: UsageRange,
    val capturedAtMs: Long,val checkedAtMs: Long,val sourceRevision: Long,val algorithmVersion: Int,
    val readRanges: List<UsageRange>,val unreadRanges: List<CoverageGap>,
    val uncertainRanges: List<UsageExportUncertainty>,val intervals: List<UsageExportInterval>,
)
@Serializable
data class UsageExportUncertainty(val range: UsageRange,val reason: CoverageReason,val appId: String?)
@Serializable
data class UsageExportInterval(val packageName: String,val range: UsageRange,val provisional: Boolean)

object UsageExportCodec {
    const val MAX_BYTES=16*1024*1024
    const val MAX_INTERVALS=100_000
    private val json=Json { encodeDefaults=true }

    /** Complete validation/encoding precedes opening the user's destination; no truncated success. */
    @OptIn(ExperimentalSerializationApi::class)
    fun encode(value: UsageExport): ByteArray {
        require(value.format=="ember-usage" && value.version==1) { "Unsupported usage export." }
        require(value.sources.sumOf { it.windows.size.toLong() }<=10_000) { "Usage export has too many windows." }
        require(value.sources.sumOf { source -> source.windows.sumOf { it.intervals.size.toLong() } }<=MAX_INTERVALS) {
            "Usage export exceeds 100,000 intervals. Select a shorter range."
        }
        val output=object:ByteArrayOutputStream() {
            private fun reserve(length:Int) { require(count.toLong()+length<=MAX_BYTES) { "Usage export exceeds 16 MB. Select a shorter range." } }
            override fun write(value:Int) {reserve(1);super.write(value)}
            override fun write(value:ByteArray,offset:Int,length:Int) {reserve(length);super.write(value,offset,length)}
        }
        json.encodeToStream(value,output)
        return output.toByteArray()
    }
}
