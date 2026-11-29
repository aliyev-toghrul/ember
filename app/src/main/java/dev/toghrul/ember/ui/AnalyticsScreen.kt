package dev.toghrul.ember.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class AnalyticsSection(val label: String) {
    OVERVIEW("Overview"),
    DIMENSIONS("All 10 Stats"),
    EXPERIMENT("30d Study"),
    ASK("Ask Ember"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    state: EmberState,
    model: EmberViewModel,
    usageState: UsagePanelState?,
    openPlanner: () -> Unit,
    openCalendar: () -> Unit,
) {
    var range by rememberSaveable { mutableStateOf(TimeRange.WEEK) }
    var section by rememberSaveable { mutableStateOf(AnalyticsSection.OVERVIEW) }
    var usageSnapshot by remember {
        mutableStateOf<Triple<UsageSourceRecord?, List<UsageWindowRecord>, List<UsageIntervalRecord>>>(
            Triple(null, emptyList(), emptyList()),
        )
    }
    LaunchedEffect(state.today, state.sessions.size, usageState?.payload?.observedForegroundMs) {
        usageSnapshot = model.loadUsageSnapshot()
    }

    val firstDate = remember(range, state.today) { rangeStart(range, state.today) }
    val zone = ZoneId.systemDefault()
    val report = remember(
        state.tasks, state.categories, state.sessions, state.availableTimeEntries,
        state.dailyCheckins, state.experimentConfigs, usageSnapshot, firstDate, state.today,
    ) {
        AnalyticsEngine.analyze(
            tasks = state.tasks,
            categories = state.categories,
            sessions = state.sessions,
            availableTimeEntries = state.availableTimeEntries,
            dailyCheckins = state.dailyCheckins,
            experimentConfigs = state.experimentConfigs,
            usageWindows = usageSnapshot.second,
            usageIntervals = usageSnapshot.third,
            usageSource = usageSnapshot.first,
            firstDate = firstDate,
            lastDate = state.today,
            zone = zone,
        )
    }

    val figures = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    val dayFmt = remember { DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH) }
    val windowLabel = if (report.firstDate == report.lastDate) dayFmt.format(report.firstDate)
    else "${dayFmt.format(report.firstDate)} – ${dayFmt.format(report.lastDate)}"

    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stacked = maxWidth < 340.dp || fontScale >= 1.5f
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ScreenHeader(
                    title = "Analytics",
                    subtitle = windowLabel,
                    trailing = {
                        RoundIcon(Lucide.ListTodo, "Plan next", openPlanner)
                        RoundIcon(Lucide.Calendar, "Open calendar", openCalendar)
                    },
                )
                PillToggle(TimeRange.entries, range, ::enumLabel, { range = it })
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnalyticsSection.entries.forEach { tab ->
                        FilterChip(
                            selected = section == tab,
                            onClick = { section = tab },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }

        when (section) {
            AnalyticsSection.OVERVIEW -> {
                item {
                    BentoCard(title = "Recorded focus time", trailing = windowLabel) {
                        val total = report.timeAllocation.totalActiveMinutes
                        Text(
                            text = total?.let { formatMinutesDouble(it) } ?: "Not recorded",
                            style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "n = ${report.sessionCount} sessions · ${report.dataCompleteness.activeDaysCount} of ${report.dataCompleteness.totalDaysInWindow} active days",
                            style = figures,
                            color = EmberColors.Muted,
                        )
                        if (report.temporalPatterns.days.size > 1) {
                            Spacer(Modifier.height(6.dp))
                            EmberDailyBarChart(report.temporalPatterns.days)
                            Text(
                                text = "Filled = recorded minutes · ○ = unlogged (not zero)",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmberColors.Muted,
                            )
                        }
                    }
                }

                item {
                    BentoCard(title = "Time allocation", trailing = "n = ${report.sessionCount}") {
                        if (report.timeAllocation.byCategory.isEmpty()) {
                            Text("No completed focus sessions in this window.", color = EmberColors.Muted)
                        } else {
                            SegmentedAllocationBar(report.timeAllocation.byCategory)
                            Spacer(Modifier.height(8.dp))
                            report.timeAllocation.byTask.take(5).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(row.label, Modifier.weight(1f))
                                    Text(
                                        "${formatMinutesDouble(row.totalMinutes)} (n=${row.sessionCount})",
                                        style = figures,
                                        color = EmberColors.Muted,
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    if (stacked) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoCard(title = "Focus (1–5)") {
                                SummaryHeadline(report.focusAndDifficulty.focusSummary, unit = "/5")
                            }
                            BentoCard(title = "Start energy") {
                                SummaryHeadline(report.energy.startingEnergy, unit = "/5")
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoCard(
                                title = "Focus (1–5)",
                                modifier = Modifier.weight(1f),
                            ) {
                                SummaryHeadline(report.focusAndDifficulty.focusSummary, unit = "/5")
                            }
                            BentoCard(
                                title = "Start energy",
                                modifier = Modifier.weight(1f),
                            ) {
                                SummaryHeadline(report.energy.startingEnergy, unit = "/5")
                            }
                        }
                    }
                }

                item {
                    if (stacked) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoCard(title = "Planned vs actual") {
                                SummaryHeadline(report.plannedVsActual.signedErrorMinutes, unit = "m", signed = true)
                            }
                            BentoCard(title = "Phone exposure") {
                                SummaryHeadline(report.phoneExposure.exposureMinutes, unit = "m")
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoCard(
                                title = "Planned vs actual",
                                modifier = Modifier.weight(1f),
                            ) {
                                SummaryHeadline(report.plannedVsActual.signedErrorMinutes, unit = "m", signed = true)
                            }
                            BentoCard(
                                title = "Phone exposure",
                                modifier = Modifier.weight(1f),
                            ) {
                                SummaryHeadline(report.phoneExposure.exposureMinutes, unit = "m")
                            }
                        }
                    }
                }

                item {
                    BentoCard(
                        title = "Consistency & completeness",
                        trailing = report.dataCompleteness.activeDayRate?.let { "${(it * 100).toInt()}% active" } ?: "N/A",
                    ) {
                        IndigoDotMatrix(report.temporalPatterns.days)
                        Text(
                            text = "Indigo = recorded · Outline = rest/illness · Hollow = unlogged (NULL)",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmberColors.Muted,
                        )
                        PillButton("Open calendar & daily breakdown", openCalendar, icon = Lucide.Calendar)
                    }
                }
            }

            AnalyticsSection.DIMENSIONS -> {
                item {
                    BentoCard(title = "1. Time allocation", trailing = windowLabel) {
                        SummaryDetailLine("Daily active", report.timeAllocation.dailyActiveMinutes, "m")
                        if (report.timeAllocation.byGoalPillar.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("By goal pillar", style = MaterialTheme.typography.labelSmall, color = EmberColors.Muted)
                            SegmentedAllocationBar(report.timeAllocation.byGoalPillar)
                        }
                    }
                }
                item {
                    BentoCard(title = "2. Session duration distribution") {
                        SummaryDetailLine("Overall", report.durationDistributions.overallMinutes, "m")
                        TimingMode.entries.forEach { mode ->
                            val s = report.durationDistributions.byTimingMode[mode]
                            if (s != null && s.n > 0) {
                                SummaryDetailLine(enumLabel(mode), s, "m")
                            }
                        }
                    }
                }
                item {
                    BentoCard(title = "3. Planned vs actual calibration") {
                        SummaryDetailLine("Signed error (actual − expected)", report.plannedVsActual.signedErrorMinutes, "m", signed = true)
                        SummaryDetailLine("Absolute error", report.plannedVsActual.absoluteErrorMinutes, "m")
                        SummaryDetailLine("Ratio (actual / expected)", report.plannedVsActual.ratioActualToExpected, "x")
                    }
                }
                item {
                    BentoCard(title = "4. Focus & difficulty") {
                        SummaryDetailLine("Focus (1–5)", report.focusAndDifficulty.focusSummary, "")
                        SummaryDetailLine("Difficulty (1–5)", report.focusAndDifficulty.difficultySummary, "")
                        CorrelationLine("Focus vs interruptions", report.focusAndDifficulty.focusVsInterruptions)
                        CorrelationLine("Focus vs breaks", report.focusAndDifficulty.focusVsBreaks)
                        CorrelationLine("Focus vs phone exposure", report.focusAndDifficulty.focusVsExposure)
                    }
                }
                item {
                    BentoCard(title = "5. Starting energy & energy delta") {
                        SummaryDetailLine("Starting energy", report.energy.startingEnergy, "")
                        SummaryDetailLine("Ending energy", report.energy.endingEnergy, "")
                        SummaryDetailLine("Delta (end − start)", report.energy.energyDelta, "", signed = true)
                        report.energy.focusByStartingEnergyStratum.forEach { (label, s) ->
                            if (s.n > 0) SummaryDetailLine("Focus at $label", s, "")
                        }
                    }
                }
                item {
                    BentoCard(title = "6. Task outcomes", trailing = "n=${report.outcomes.recordedCount}, missing=${report.outcomes.missingCount}") {
                        if (report.outcomes.recordedCount == 0) {
                            Text("No session outcomes recorded in this window.", color = EmberColors.Muted)
                        } else {
                            SessionOutcome.entries.forEach { o ->
                                val c = report.outcomes.counts[o] ?: 0
                                val pct = ((report.outcomes.proportions[o] ?: 0.0) * 100).toInt()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(enumLabel(o))
                                    Text("$c ($pct%)", style = figures, color = EmberColors.Muted)
                                }
                            }
                        }
                    }
                }
                item {
                    BentoCard(title = "7. Phone-usage exposure during sessions") {
                        SummaryDetailLine("Exposure", report.phoneExposure.exposureMinutes, "m")
                        SummaryDetailLine("App switches", report.phoneExposure.pickupOrSwitchCount, "")
                        val complete = report.phoneExposure.coverageCounts[ExposureCoverage.VERIFIED_COMPLETE] ?: 0
                        val partial = report.phoneExposure.coverageCounts[ExposureCoverage.PARTIAL] ?: 0
                        val unavail = report.sessionCount - complete - partial
                        Text(
                            "Coverage: $complete verified · $partial partial · $unavail unavailable (NULL)",
                            style = figures,
                            color = EmberColors.Muted,
                        )
                        if (report.phoneExposure.topPackages.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            SegmentedAllocationBar(report.phoneExposure.topPackages.take(5))
                        }
                    }
                }
                item {
                    BentoCard(title = "8. Opportunity cost & capacity") {
                        val avail = report.opportunityCost.totalAvailableMinutes
                        Text(
                            "Available budget entered: ${avail?.let { "${it}m (${report.opportunityCost.daysWithBudget} days)" } ?: "Not recorded"}",
                            style = figures,
                        )
                        SummaryDetailLine("Active / available ratio", report.opportunityCost.utilizationRatio, "x")
                        SummaryDetailLine("Daily phone foreground", report.opportunityCost.dailyForegroundUsageMinutes, "m")
                    }
                }
                item {
                    BentoCard(title = "9. Weekly & monthly patterns") {
                        SummaryDetailLine("Weekday active", report.temporalPatterns.weekdayActiveMinutes, "m")
                        SummaryDetailLine("Weekend active", report.temporalPatterns.weekendActiveMinutes, "m")
                        val ar = report.temporalPatterns.dailyAr1
                        val arText = if (ar.r1 != null && ar.durbinWatson != null) {
                            "Daily AR(1): r1=${"%.2f".format(Locale.US, ar.r1)}, d=${"%.2f".format(Locale.US, ar.durbinWatson)} (pairs=${ar.nPairs}, ${ar.note})"
                        } else {
                            "Daily AR(1): suppressed (${ar.note}, pairs=${ar.nPairs})"
                        }
                        Text(arText, style = figures, color = EmberColors.Muted)
                        Text(
                            "Rest days: ${report.temporalPatterns.restDayCount} · Illness days: ${report.temporalPatterns.illnessDayCount} · Unlogged: ${report.temporalPatterns.unloggedDayCount}",
                            style = figures,
                            color = EmberColors.Muted,
                        )
                    }
                }
                item {
                    BentoCard(title = "10. Data completeness") {
                        report.dataCompleteness.fieldCompleteness.forEach { (field, rate) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(field)
                                Text(
                                    rate?.let { "${(it * 100).toInt()}%" } ?: "N/A",
                                    style = figures,
                                    color = EmberColors.Muted,
                                )
                            }
                        }
                    }
                }
            }

            AnalyticsSection.EXPERIMENT -> {
                item {
                    val adequacy = report.dataCompleteness.experimentAdequacy
                    val config = adequacy.config
                    BentoCard(title = "30-day observational experiment") {
                        Text(adequacy.summaryNote, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "A1 Active days: ${adequacy.activeLoggedDays} / 20 ${if (adequacy.meetsA1ActiveDays) "✓" else ""}",
                            style = figures,
                        )
                        Text(
                            "A2 Focus sessions: ${adequacy.totalStudySessions} / 40 ${if (adequacy.meetsA2Sessions) "✓" else ""}",
                            style = figures,
                        )
                        Text(
                            "A3 Paired forecasts: ${adequacy.pairedForecastSessions} / 25 ${if (adequacy.meetsA3PairedForecasts) "✓" else ""}",
                            style = figures,
                        )
                        Text(
                            "A4 Verified phone telemetry: ${adequacy.verifiedExposureSessions} / 25 ${if (adequacy.meetsA4Telemetry) "✓" else ""}",
                            style = figures,
                        )
                        if (adequacy.reactivityDays1To5MedianMin != null || adequacy.reactivityDays6PlusMedianMin != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Reactivity split — Days 1–5 median: ${adequacy.reactivityDays1To5MedianMin?.let(::formatMinutesDouble) ?: "N/A"} · Days 6+: ${adequacy.reactivityDays6PlusMedianMin?.let(::formatMinutesDouble) ?: "N/A"}",
                                style = figures,
                                color = EmberColors.Muted,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        if (config == null || config.status != ExperimentStatus.ACTIVE) {
                            PillButton(
                                label = "Start 30-day observational window",
                                onClick = { model.startExperiment(state.today) },
                                modifier = Modifier.fillMaxWidth(),
                                icon = Lucide.Play,
                                filled = true,
                            )
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (config.extensionCount < 3) {
                                    PillButton(
                                        label = "Extend +14 days (${config.extensionCount}/3)",
                                        onClick = { model.extendExperiment(config, "Extend +14d for sample adequacy") },
                                        icon = Lucide.Plus,
                                    )
                                }
                                PillButton(
                                    label = "Stop window",
                                    onClick = { model.stopExperiment(config, "Closed by user") },
                                    icon = Lucide.X,
                                    destructive = true,
                                )
                            }
                        }
                    }
                }
                item {
                    val todayCheckin = state.dailyCheckins.firstOrNull { it.date == state.today.toString() }?.status
                    BentoCard(title = "Today's day status (${dayFmt.format(state.today)})") {
                        Text(
                            "Mark rest or illness days explicitly so they are never treated as unlogged gaps or zero focus.",
                            color = EmberColors.Muted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DailyCheckinStatus.entries.forEach { status ->
                                FilterChip(
                                    selected = todayCheckin == status,
                                    onClick = { model.setDailyCheckin(state.today, if (todayCheckin == status) null else status) },
                                    label = { Text(enumLabel(status)) },
                                )
                            }
                        }
                    }
                }
            }

            AnalyticsSection.ASK -> {
                item {
                    AskEmberPanel(state = state, usageState = usageState)
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskEmberPanel(state: EmberState, usageState: UsagePanelState?) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var history by remember { mutableStateOf(listOf<AskEmberAnswer>()) }

    fun submit(q: String) {
        val clean = q.trim()
        if (clean.isEmpty()) return
        val answer = AskEmberEngine.answer(
            rawQuestion = clean,
            state = state,
            now = androidClock(context),
            usageDay = usageState?.payload,
            usageAccess = usageState?.access ?: UsageAccess.OFF,
        )
        history = listOf(answer) + history
        query = ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BentoCard(title = "Ask Ember", trailing = "Offline · Local only") {
            OutlinedTextField(
                value = query,
                onValueChange = { if (it.length <= 240) query = it },
                label = { Text("Ask about your sessions, tasks, or stats") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Ask", { submit(query) }, icon = Lucide.ChevronRight, filled = true, enabled = query.isNotBlank())
                if (history.isNotEmpty()) {
                    PillButton("Clear", { history = emptyList() }, icon = Lucide.Trash)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AskEmberEngine.exampleQuestions.forEach { example ->
                    AssistChip(onClick = { submit(example) }, label = { Text(example) })
                }
            }
        }
        history.forEach { ans ->
            BentoCard(title = ans.question) {
                Text(ans.answer, style = MaterialTheme.typography.bodyLarge)
                Text(
                    buildString {
                        append("${ans.rangeLabel} · ${ans.sourceLabel}")
                        if (ans.sampleSize != null) append(" · n=${ans.sampleSize}")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = EmberColors.Muted,
                )
                if (ans.limitation != null) {
                    Text(ans.limitation, style = MaterialTheme.typography.bodySmall, color = EmberColors.Gold)
                }
            }
        }
    }
}

@Composable
internal fun BentoCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val hue = bentoHue(title)
    val stackedHeader = LocalDensity.current.fontScale >= 1.5f
    Box(modifier.fillMaxWidth().glow(hue, if (hue == Hue.Neutral) 0.6f else 0.75f)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (stackedHeader) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
                if (trailing != null) {
                    Text(trailing, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = EmberColors.Muted)
                }
            } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary, modifier = Modifier.weight(1f))
                if (trailing != null) Text(
                    trailing,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = EmberColors.Muted,
                )
            }
            content()
        }
    }
}

@Composable
private fun SummaryHeadline(summary: DescriptiveSummary, unit: String, signed: Boolean = false) {
    val tnum = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")
    val meta = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
    if (summary.n == 0 || summary.median == null) {
        Text("Not recorded", style = tnum, color = EmberColors.Muted)
        Text("n = 0 (missing ${summary.nMissing})", style = meta, color = EmberColors.Muted)
    } else {
        val prefix = if (signed && summary.median > 0) "+" else ""
        Text("$prefix${"%.1f".format(Locale.US, summary.median)}$unit", style = tnum)
        val iqrText = summary.iqr?.let { "IQR ${"%.1f".format(Locale.US, it)}" } ?: ""
        Text("n = ${summary.n} · $iqrText", style = meta, color = EmberColors.Muted)
        if (summary.ciLow != null && summary.ciHigh != null) {
            Text(
                "95% CI [${"%.1f".format(Locale.US, summary.ciLow)}, ${"%.1f".format(Locale.US, summary.ciHigh)}]",
                style = meta,
                color = EmberColors.Muted,
            )
        } else if (summary.n < AnalyticsEngine.MIN_INFERENCE_N) {
            Text("Insufficient sample (n < 5)", style = meta, color = EmberColors.Muted)
        }
    }
}

@Composable
private fun SummaryDetailLine(label: String, summary: DescriptiveSummary, unit: String, signed: Boolean = false) {
    val figures = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    val valueText = if (summary.n == 0 || summary.median == null) {
        "Not recorded (n=0, missing=${summary.nMissing})"
    } else {
        val sign = if (signed && summary.median > 0) "+" else ""
        val ci = if (summary.ciLow != null && summary.ciHigh != null) {
            " · 95% CI [${"%.1f".format(Locale.US, summary.ciLow)}, ${"%.1f".format(Locale.US, summary.ciHigh)}]"
        } else if ("insufficient_sample" in summary.note) " · n<5" else ""
        "$sign${"%.1f".format(Locale.US, summary.median)}$unit (IQR ${summary.iqr?.let { "%.1f".format(Locale.US, it) } ?: "n/a"}, n=${summary.n}$ci)"
    }
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = EmberColors.Muted)
        Text(valueText, style = figures)
    }
}

@Composable
private fun CorrelationLine(label: String, corr: CorrelationResult) {
    val figures = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    val text = if (corr.kendallTauB == null) {
        "Suppressed (${corr.note}, n=${corr.n})"
    } else {
        val ci = if (corr.ciLow != null && corr.ciHigh != null) {
            " · 95% CI [${"%.2f".format(Locale.US, corr.ciLow)}, ${"%.2f".format(Locale.US, corr.ciHigh)}]"
        } else ""
        "Association: τb=${"%.2f".format(Locale.US, corr.kendallTauB)}, ρ=${corr.spearmanRho?.let { "%.2f".format(Locale.US, it) } ?: "n/a"} (n=${corr.n}$ci)"
    }
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = EmberColors.Muted)
        Text(text, style = figures)
    }
}

@Composable
private fun EmberDailyBarChart(days: List<CalendarDayPoint>) {
    val peak = days.maxOfOrNull { it.activeMinutes ?: 0.0 }?.coerceAtLeast(1.0) ?: 1.0
    val recorded = days.count { it.status == DayCellStatus.RECORDED }
    val barColor = EmberColors.Orange
    val mutedBar = EmberColors.Orange.copy(alpha = 0.45f)
    val gapColor = EmberColors.Muted
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(92.dp)
            .semantics { contentDescription = "Daily focus bars. $recorded of ${days.size} days recorded." },
    ) {
        val slot = size.width / days.size.coerceAtLeast(1)
        val barWidth = (slot * 0.65f).coerceAtLeast(3.dp.toPx())
        days.forEachIndexed { idx, day ->
            val left = idx * slot + (slot - barWidth) / 2f
            val v = day.activeMinutes
            if (v == null) {
                drawCircle(
                    color = gapColor,
                    radius = 2.5.dp.toPx(),
                    center = Offset(idx * slot + slot / 2f, size.height - 4.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
            } else {
                val h = (size.height * (v / peak).toFloat()).coerceAtLeast(4.dp.toPx())
                val isPeak = v >= peak * 0.999
                drawRoundRect(
                    color = if (isPeak) barColor else mutedBar,
                    topLeft = Offset(left, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SegmentedAllocationBar(items: List<LabeledAllocation>) {
    val palette = listOf(EmberColors.Orange, Color(0xFF6366F1), Color(0xFF14B8A6), EmberColors.Gold, EmberColors.Blue)
    val visible = items.take(5)
    Row(
        Modifier
            .fillMaxWidth()
            .height(12.dp)
            .background(EmberColors.Raised, RoundedCornerShape(6.dp)),
    ) {
        visible.forEachIndexed { idx, item ->
            val w = item.share.toFloat().coerceAtLeast(0.02f)
            Box(
                Modifier
                    .weight(w)
                    .fillMaxHeight()
                    .background(palette[idx % palette.size]),
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        visible.forEachIndexed { idx, item ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(8.dp).background(palette[idx % palette.size], CircleShape))
                Text(
                    "${item.label} ${(item.share * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = EmberColors.Muted,
                )
            }
        }
    }
}

@Composable
private fun IndigoDotMatrix(days: List<CalendarDayPoint>) {
    val indigo = Color(0xFF6366F1)
    val muted = EmberColors.Muted
    val cols = 7
    val rows = ((days.size + cols - 1) / cols).coerceAtLeast(1)
    val recorded = days.count { it.status == DayCellStatus.RECORDED }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height((rows * 22).dp)
            .semantics { contentDescription = "Consistency dot matrix. $recorded of ${days.size} days recorded." },
    ) {
        val cellW = size.width / cols
        val cellH = size.height / rows
        val r = (minOf(cellW, cellH) * 0.28f).coerceAtMost(6.dp.toPx())
        days.forEachIndexed { idx, day ->
            val cx = (idx % cols) * cellW + cellW / 2f
            val cy = (idx / cols) * cellH + cellH / 2f
            when (day.status) {
                DayCellStatus.RECORDED -> drawCircle(indigo, r, Offset(cx, cy))
                DayCellStatus.REST_DAY, DayCellStatus.ILLNESS_DAY ->
                    drawCircle(EmberColors.Gold, r, Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                DayCellStatus.UNLOGGED ->
                    drawCircle(muted.copy(alpha = 0.5f), r, Offset(cx, cy), style = Stroke(1.dp.toPx()))
            }
        }
    }
}

private fun formatMinutesDouble(minutes: Double): String {
    val rounded = minutes.toLong().coerceAtLeast(0L)
    return when {
        minutes > 0.0 && rounded == 0L -> "<1m"
        rounded < 60L -> "${rounded}m"
        else -> "${rounded / 60}h ${rounded % 60}m"
    }
}

/** Each statistic glows in the hue of what it measures, so colour stays a meaning across the app. */
private fun bentoHue(title: String): Hue {
    val t = title.lowercase()
    return when {
        "focus" in t || "duration" in t || "time" in t -> Hue.Focus
        "energy" in t || "consisten" in t || "streak" in t -> Hue.Streak
        "planned" in t || "calibration" in t || "plan" in t -> Hue.Plan
        "phone" in t || "usage" in t || "interrupt" in t -> Hue.Recall
        else -> Hue.Neutral
    }
}
