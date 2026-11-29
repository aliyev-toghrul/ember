package dev.toghrul.ember.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.domain.DayMarker
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    month: YearMonth,
    selectedDay: LocalDate,
    today: LocalDate,
    markers: Map<LocalDate, DayMarker>,
    loading: Boolean,
    error: String?,
    onMonth: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
    onBack: () -> Unit,
) {
    val dates = (1..month.lengthOfMonth()).map(month::atDay)
    val firstOffset = month.atDay(1).dayOfWeek.value - 1
    val weeks = (firstOffset + dates.size + 6) / 7
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize().background(EmberColors.Background)) {
        // At 360dp, 12dp outer padding leaves exactly seven 48dp targets.
        val useList = maxWidth < 360.dp || fontScale >= 1.5f
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                ScreenHeader("Calendar", "Your days, in view", back = onBack)
            }
            item(key = "month-controls") {
                GlowCard(Hue.Neutral, Modifier.fillMaxWidth(), title = "Month", icon = Lucide.Calendar, strength = 0.7f) {
                    Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                        style = MaterialTheme.typography.headlineMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PillButton("Previous month", { onMonth(month.minusMonths(1)) }, icon = Lucide.ChevronLeft)
                        PillButton("Next month", { onMonth(month.plusMonths(1)) }, icon = Lucide.ChevronRight, enabled = month < YearMonth.from(today))
                        if (month != YearMonth.from(today)) {
                            PillButton("Current month", { onMonth(YearMonth.from(today)) }, icon = Lucide.Calendar)
                        }
                    }
                    Meta("Choose a day to see its activity. Future dates are unavailable.")
                }
            }
            if (loading) item(key = "loading") {
                PlainCard(Modifier.fillMaxWidth()) { Text("Loading this month’s activity…", color = EmberColors.Muted) }
            }
            if (error != null) item(key = "error") {
                PlainCard(Modifier.fillMaxWidth()) {
                    Text("Could not load this month’s activity.", color = EmberColors.Error)
                    Text(error, style = MaterialTheme.typography.bodyMedium, color = EmberColors.Muted)
                    PillButton("Retry month", { onMonth(month) }, icon = Lucide.RefreshCw)
                }
            }
            if (!useList) {
                item(key = "weekdays") {
                    Row(Modifier.fillMaxWidth()) {
                        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                            Text(it, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                color = EmberColors.Muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                items((0 until weeks).toList(), key = { "${month}:week:$it" }) { week ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { weekday ->
                            val index = week * 7 + weekday - firstOffset
                            if (index in dates.indices) {
                                CalendarDate(dates[index], selectedDay, today, markers[dates[index]],
                                    onSelect, Modifier.weight(1f), activityKnown = !loading && error == null)
                            } else Spacer(Modifier.weight(1f).height(64.dp))
                        }
                    }
                }
                item(key = "legend") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CalendarLegend("Completions", circle = true)
                        CalendarLegend("Focus sessions", circle = false)
                    }
                }
            } else {
                items(dates, key = { it.toString() }) { date ->
                    CalendarDate(date, selectedDay, today, markers[date], onSelect,
                        Modifier.fillMaxWidth(), expanded = true, activityKnown = !loading && error == null)
                }
            }
            if (!loading && error == null && dates.none { markers[it]?.hasActivity() == true }) {
                item(key = "empty") {
                    PlainCard(Modifier.fillMaxWidth()) {
                        Text("No habit, focus, work or Recall entries this month.", style = MaterialTheme.typography.titleMedium)
                        Text("Choose a day to see its details and available usage history.", color = EmberColors.Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDate(
    date: LocalDate,
    selectedDay: LocalDate,
    today: LocalDate,
    marker: DayMarker?,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    activityKnown: Boolean = true,
) {
    val isSelected = date == selectedDay
    val isToday = date == today
    val future = date > today
    val ink = when {
        isSelected -> EmberColors.Background
        future -> EmberColors.Muted
        else -> EmberColors.Text
    }
    val activity = marker ?: DayMarker()
    val dateLabel = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
    val status = buildString {
        append(dateLabel)
        if (isToday) append(", today")
        if (future) append(", unavailable")
        if (activityKnown || marker != null) {
            append(", ${activity.completions} completions, ${activity.sessions} focus sessions")
            append(", ${activity.work} work records, ${activity.recall} Recall records")
        } else append(", activity not loaded")
    }
    Surface(
        onClick = { onSelect(date) }, enabled = !future,
        color = if (isSelected) EmberColors.Orange else EmberColors.Surface,
        shape = RoundedCornerShape(if (expanded) 16.dp else 12.dp),
        border = BorderStroke(1.dp, when {
            isSelected -> EmberColors.Orange
            isToday -> EmberColors.Gold
            else -> EmberColors.Border
        }),
        modifier = modifier.heightIn(min = 64.dp).semantics(mergeDescendants = true) {
            selected = isSelected
            contentDescription = status
        },
    ) {
        if (expanded) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)) +
                    if (isToday) " · Today" else "", style = MaterialTheme.typography.titleMedium, color = ink)
                Text(if (future) "Future date" else if (activity.hasActivity())
                    "${activity.completions} completions · ${activity.sessions} focus sessions\n${activity.work} work · ${activity.recall} Recall"
                    else if (activityKnown) "No habit, focus, work or Recall entries" else "Activity not loaded", color = ink, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = ink)
                Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (activity.completions > 0) Box(Modifier.size(5.dp).background(
                        if (isSelected) EmberColors.Background else EmberColors.Orange, CircleShape))
                    if (activity.sessions > 0) Box(Modifier.size(width = 10.dp, height = 4.dp).background(
                        if (isSelected) EmberColors.Background else EmberColors.Gold, RoundedCornerShape(2.dp)))
                }
            }
        }
    }
}

@Composable
private fun CalendarLegend(label: String, circle: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(width = if (circle) 5.dp else 10.dp, height = if (circle) 5.dp else 4.dp)
            .background(if (circle) EmberColors.Orange else EmberColors.Gold,
                if (circle) CircleShape else RoundedCornerShape(2.dp)))
        Text(label, color = EmberColors.Muted, style = MaterialTheme.typography.bodySmall)
    }
}

private fun DayMarker.hasActivity(): Boolean = completions > 0 || sessions > 0 || work > 0 || recall > 0
