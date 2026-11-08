package dev.toghrul.ember.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.domain.*
import java.time.LocalDate

// Deterministic design fixtures only. No database, ViewModel, timer or user data.
private val previewTask = TaskRecord("preview-ml", "ML practice", createdAt = 1)
private val previewState = EmberState(
    tasks = listOf(previewTask, TaskRecord("preview-book", "Read book", createdAt = 2)),
    today = LocalDate.of(2026, 11, 8), loading = false,
    nextSteps = listOf(NextStepRecord("preview-step", previewTask.id, "Inspect participant IDs before splitting", 1)),
)

@Preview(name = "Today · existing return point", widthDp = 393, heightDp = 852)
@Composable
fun TodayReturnPointPreview() {
    EmberTheme { Surface { TodayScreen(previewState, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }) } }
}

@Preview(name = "Today · no setup", widthDp = 320, heightDp = 640)
@Composable
fun TodayEmptyPreview() {
    EmberTheme { Surface { TodayScreen(EmberState(today = LocalDate.of(2026, 11, 8), loading = false), {}, {}, {}, {}, {}, {}, {}, { _, _ -> }) } }
}

@Preview(name = "Focus · paused", widthDp = 393, heightDp = 852)
@Composable
fun PausedFocusPreview() {
    val session = SessionRecord("preview-session", previewTask.id, status = SessionStatus.PAUSED,
        startedAtMs = 1000, remainingMs = 25 * 60_000L, title = "Participant split")
    EmberTheme { Surface { FocusScreen(session, previewTask, ClockReading(1000, 1000, 1), null,
        {}, { _, done -> done(true) }, {}, {},
        workContext = WorkRecord(session.id, firstStep = "Inspect participant IDs", expectedResult = "No participant overlap")) } }
}
