package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.domain.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayUsage(state:DayUsageState,onSource:(String)->Unit,onRefresh:()->Unit) {
    GrowthCard("Saved device activity") {
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            state.sources.forEach {source -> FilterChip(selected=source.deviceId==state.request.deviceId,
                onClick={onSource(source.deviceId)},label={Text(source.displayName)})}
        }
        if(state.loading) LinearProgressIndicator()
        state.error?.let {Text(it,color=EmberColors.Error)}
        val data=state.data
        if(data==null && !state.loading && state.error==null)
            Text("No saved reading for this day. Activity may not have been collected, or its history may have expired.",color=EmberColors.Muted)
        if(data!=null) {
            Text(data.device.displayName,style=MaterialTheme.typography.titleMedium)
            Text("Observed foreground time",color=EmberColors.Muted)
            Text(if(data.observedForegroundMs>0) usageDuration(data.observedForegroundMs) else "No duration established",style=MaterialTheme.typography.headlineMedium)
            data.apps.forEach {row -> Text("${row.label ?: row.packageName} · ${usageDuration(row.observedForegroundMs)}")}
            if(data.coverage.unreadRanges.isNotEmpty() || data.coverage.uncertainRanges.isNotEmpty())
                Text("Partial history · some activity is unknown",color=EmberColors.Gold)
            data.coverage.lastSuccessfulReadAtMs?.let {
                val stamp=DateTimeFormatter.ofPattern("MMM d, HH:mm").format(Instant.ofEpochMilli(it).atZone(ZoneId.of(state.request.zoneId)))
                Text("Last captured $stamp",color=EmberColors.Muted)
            }
            Text(if(data.device.kind=="PHONE") "Android foreground estimate" else "Imported device estimate",color=EmberColors.Muted)
            Text("Each device is shown separately. Overlapping app intervals count once; estimates do not measure attention.",color=EmberColors.Muted)
        }
        TextButton(onClick=onRefresh,enabled=!state.loading){Text("Refresh saved history")}
    }
}
