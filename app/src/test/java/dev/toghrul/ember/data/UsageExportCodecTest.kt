package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class UsageExportCodecTest {
    private fun fixture(intervals:List<UsageExportInterval>):UsageExport {
        val range=UsageRange(10,100)
        val window=UsageExportWindow("epoch",0,range,100,100,1,1,listOf(range),emptyList(),
            listOf(UsageExportUncertainty(range,CoverageReason.OPEN_INTERVAL,"app")),intervals)
        return UsageExport(exportedAtMs=100,selectedRange=range,sources=listOf(
            UsageExportSource("phone","This phone","PHONE","ANDROID_USAGE_EVENTS_V1",USAGE_METRIC,1,10,listOf(window))))
    }
    @Test fun portableFileIdentifiesItsMetricAndContainsNoPrivateControlOrReplayFields() {
        val text=UsageExportCodec.encode(fixture(listOf(UsageExportInterval("app",UsageRange(20,80),true)))).toString(Charsets.UTF_8)
        assertTrue(text.contains(USAGE_METRIC));assertTrue(text.contains("OPEN_INTERVAL"));assertTrue(text.contains("\"provisional\":true"))
        assertTrue(text.contains("\"osCompleteness\":\"NOT_ATTESTED\""))
        for(privateField in listOf("enabled","generation","consentStartMs","frontier","className","episodeId","localSlot","awaitingAccess"))
            assertFalse(privateField,text.contains("\"$privateField\""))
        val document=Json.parseToJsonElement(text).jsonObject
        assertEquals("\"ember-usage\"",document["format"].toString())
        try {BackupCodec.decode(text);fail("Usage file was accepted as a core backup")} catch(_:IllegalArgumentException){}
    }
    @Test fun intervalBudgetFailsBeforeSerializationWithoutTakingAnArbitraryPrefix() {
        val item=UsageExportInterval("app",UsageRange(20,80),false)
        try {UsageExportCodec.encode(fixture(List(100_001){item}));fail("Oversized export succeeded")}
        catch(e:IllegalArgumentException){assertTrue(e.message!!.contains("100,000"))}
    }
    @Test fun utf8ByteBudgetIsEnforcedDuringEncoding() {
        val item=UsageExportInterval("界".repeat(200),UsageRange(20,80),false)
        try {UsageExportCodec.encode(fixture(List(30_000){item}));fail("Oversized UTF-8 export succeeded")}
        catch(e:IllegalArgumentException){assertTrue(e.message!!.contains("16 MB"))}
    }
}
