package dev.toghrul.ember.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun GrowthCard(label: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = EmberColors.Surface, shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, EmberColors.Border), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (label != null) Text(label, color = EmberColors.Muted, style = MaterialTheme.typography.labelMedium)
            content()
        }
    }
}

@Composable
internal fun GrowthField(value: String, change: (String) -> Unit, label: String, max: Int, lines: Int = 1, enabled: Boolean = true) {
    OutlinedTextField(value, { if (it.length <= max) change(it) }, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(), minLines = lines, enabled = enabled)
}

/** rememberSaveable inputs alone do not validate restored state after backup import. */
@Composable
internal fun FreshGrowthDraft(fingerprint: String, content: @Composable () -> Unit) {
    var baseline by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(fingerprint) }
    var epoch by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    if (baseline != fingerprint) {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("This record changed", style = MaterialTheme.typography.headlineMedium)
            Text("A newer save, timer change or backup restore changed the source. Reload before editing so the old draft cannot overwrite it.")
            Button(onClick = { baseline = fingerprint; epoch += 1 }) { Text("Discard old draft and reload") }
        }
    } else androidx.compose.runtime.key(epoch) { content() }
}
