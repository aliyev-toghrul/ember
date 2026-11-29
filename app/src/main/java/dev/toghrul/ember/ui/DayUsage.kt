package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.domain.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayUsage(state:DayUsageState,onSource:(String)->Unit,onRefresh:()->Unit) {
    PlainCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Lucide.Smartphone, null, Modifier.size(16.dp), tint = EmberColors.Secondary)
            Text("Saved device activity", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            state.sources.forEach {source -> FilterChip(selected=source.deviceId==state.request.deviceId,
                onClick={onSource(source.deviceId)},label={Text(source.displayName)})}
        }
        if(state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let {Text(it,color=EmberColors.Error)}
        val data=state.data
        if(data==null && !state.loading && state.error==null)
            Text("No saved reading for this day. Activity may not have been collected, or its history may have expired.",color=EmberColors.Muted)
        if(data!=null) {
            Text(data.device.displayName,style=MaterialTheme.typography.titleMedium)
            Meta("Observed foreground time")
            Figure(if(data.observedForegroundMs>0) usageDuration(data.observedForegroundMs) else "No duration established",style=MaterialTheme.typography.headlineMedium)
            data.apps.forEach {row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.label ?: row.packageName, Modifier.weight(1f), color = EmberColors.Secondary)
                    Meta(usageDuration(row.observedForegroundMs), color = EmberColors.Text)
                }
            }
            if(data.coverage.unreadRanges.isNotEmpty() || data.coverage.uncertainRanges.isNotEmpty())
                Meta("Partial history · some activity is unknown",color=EmberColors.Gold)
            data.coverage.lastSuccessfulReadAtMs?.let {
                val stamp=DateTimeFormatter.ofPattern("MMM d, HH:mm").format(Instant.ofEpochMilli(it).atZone(ZoneId.of(state.request.zoneId)))
                Meta("Last captured $stamp")
            }
            Meta(if(data.device.kind=="PHONE") "Android foreground estimate" else "Imported device estimate")
            Meta("Each device is shown separately. Overlapping app intervals count once; estimates do not measure attention.")
        }
        PillButton("Refresh saved history", onRefresh, icon = Lucide.RefreshCw, enabled = !state.loading)
    }
}
