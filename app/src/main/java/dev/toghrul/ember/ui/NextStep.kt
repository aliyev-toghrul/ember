package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.domain.*

@Composable
fun NextStepCard(taskId: String, step: NextStepRecord?, readOnly: Boolean,
                 save: (String, NextStepRecord?, (Boolean) -> Unit) -> Unit,
                 finish: (NextStepRecord, (Boolean) -> Unit) -> Unit) {
    if (readOnly && step == null) return
    var editorOpen by rememberSaveable(taskId) { mutableStateOf(false) }
    var draft by rememberSaveable(taskId) { mutableStateOf("") }
    var initialId by rememberSaveable(taskId) { mutableStateOf<String?>(null) }
    var initialText by rememberSaveable(taskId) { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    PlainCard(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Lucide.Target, null, Modifier.size(16.dp), tint = EmberColors.Secondary)
            Text("Next step", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
        }
        Text(step?.text ?: "One clear starting point for your next session.",
            style = if (step == null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
            color = if (step == null) EmberColors.Muted else MaterialTheme.colorScheme.onSurface)
        if (!readOnly) {
            PillButton(
                label = if (step == null) "Add next step" else "Edit next step",
                onClick = {
                    initialId = step?.id; initialText = step?.text.orEmpty(); draft = initialText
                    error = null; editorOpen = true
                },
                modifier = Modifier.fillMaxWidth(),
                icon = if (step == null) Lucide.Plus else Lucide.Pencil,
                enabled = !finishing,
            )
            if (step != null) PillButton(
                label = if (finishing) "Saving…" else "Mark step done",
                onClick = {
                    finishing = true; error = null
                    finish(step) { success ->
                        finishing = false
                        if (!success) error = "Couldn't finish this step. Open it again and try once more."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                icon = Lucide.Check,
                enabled = !finishing,
            )
            if (step != null) Meta("Step progress is separate from today's task completion.")
            if (!editorOpen) error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
    if (editorOpen && !readOnly) AlertDialog(
        onDismissRequest = { if (!saving) editorOpen = false },
        modifier = Modifier.imePadding(),
        title = { Text("Next step") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("What will you start with next time?", color = EmberColors.Muted)
                OutlinedTextField(draft, { if (it.length <= MAX_NEXT_STEP_LENGTH) { draft = it; error = null } },
                    label = { Text("Next step (optional)") },
                    placeholder = { Text("Reproduce the failing case, then compare baseline MAE.") },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp), minLines = 2, maxLines = 5,
                    enabled = !saving, isError = error != null,
                    supportingText = { Text("${draft.length} / 300 · Leave empty to clear") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            PillButton(
                label = if (saving) "Saving…" else "Save next step",
                onClick = {
                    if (step?.id != initialId || step?.text.orEmpty() != initialText) {
                        error = "This next step has changed. Cancel and reopen it before saving."
                    } else {
                        saving = true; error = null
                        save(draft, step) { success ->
                            saving = false
                            if (success) editorOpen = false
                            else error = "Couldn't save this step. Your draft is kept; please try again."
                        }
                    }
                },
                enabled = !saving,
                filled = true,
            )
        },
        dismissButton = { PillButton("Cancel", { editorOpen = false }, enabled = !saving) },
    )
}
