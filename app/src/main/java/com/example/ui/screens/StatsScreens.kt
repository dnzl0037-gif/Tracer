package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.StatsPeriod
import com.example.domain.EquityPoint
import com.example.domain.GroupStat
import com.example.ui.MainUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.components.InfoExplainerButton
import com.example.ui.components.TracerFormatters
import com.example.ui.theme.AnimationPreference
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    state: MainUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onOpenExplainer: (String) -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenPaywall: (String) -> Unit,
    onInstantPdfShare: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = TracerThemeTokens.colors
    val stats = state.fullStats
    val settings = state.settings
    val context = LocalContext.current

    var chartUseR by remember { mutableStateOf(true) }
    var showDrawdown by remember { mutableStateOf(false) }
    var breakdownTab by remember { mutableIntStateOf(0) }
    var showShareCard by remember { mutableStateOf(false) }

    // Staged real Analysis Reveal status lines
    var revealStageText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.statsPeriod, stats.closedTradesCount) {
        if (settings.animationPreference == AnimationPreference.FULL && stats.closedTradesCount > 0) {
            val stages = listOf(
                "Reading ${stats.closedTradesCount} trades",
                "Matching sessions",
                "Measuring risk",
                "Comparing outcomes",
            )
            for (stage in stages) {
                revealStageText = stage
                delay(110)
            }
            revealStageText = null
        } else {
            revealStageText = null
        }
    }

    var swipeDelta by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .pointerInput(state.statsPeriod) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val periods = StatsPeriod.entries
                        val idx = periods.indexOf(state.statsPeriod)
                        if (swipeDelta < -80f && idx < periods.lastIndex) {
                            onSelectPeriod(periods[idx + 1])
                        } else if (swipeDelta > 80f && idx > 0) {
                            onSelectPeriod(periods[idx - 1])
                        }
                        swipeDelta = 0f
                    },
                    onHorizontalDrag = { _, d -> swipeDelta += d },
                )
            }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Header + Share Card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Stats",
                    fontFamily = GeistFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp,
                    color = colors.textPrimary,
                )
                if (revealStageText != null) {
                    Text(
                        text = revealStageText!!,
                        fontSize = 12.sp,
                        color = colors.accent,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedButton(
                    onClick = onInstantPdfShare,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("stats_instant_pdf_button"),
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF", fontSize = 13.sp)
                }
                IconButton(
                    onClick = { showShareCard = true },
                    modifier = Modifier.testTag("stats_share_card_button"),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share summary card", tint = colors.textPrimary)
                }
            }
        }

        // Period chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatsPeriod.entries.forEach { period ->
                val selected = state.statsPeriod == period
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) colors.surface else colors.background)
                        .border(1.dp, if (selected) colors.accent else colors.hairline, RoundedCornerShape(8.dp))
                        .clickable { onSelectPeriod(period) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = period.label,
                        style = TracerTextStyles.mono13,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                    )
                }
            }
        }

        if (stats.closedTradesCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No closed trades in this period", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text("Stats calculate from closed trades. Open positions (${stats.openTradesCount}) remain excluded.", fontSize = 13.sp, color = colors.textSecondary)
                }
            }
        } else {
            // Notices: Low sample size & excluded no-stop trades
            if (stats.isLowSample || stats.excludedNoStopCount > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.raisedSurface)
                        .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (stats.isLowSample) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Low sample (${stats.closedTradesCount} < 30 trades). Variance is wide.",
                                fontSize = 12.sp,
                                color = colors.warning,
                                modifier = Modifier.weight(1f),
                            )
                            InfoExplainerButton("sample_size", onOpenExplainer)
                        }
                    }
                    if (stats.excludedNoStopCount > 0) {
                        Text(
                            "${stats.excludedNoStopCount} closed trade(s) without a stop loss excluded from R-multiple calculations.",
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            // Equity & Drawdown interactive chart
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showDrawdown) "DRAWDOWN CURVE" else "EQUITY CURVE",
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = chartUseR,
                            onClick = { chartUseR = true },
                            label = { Text("R", style = TracerTextStyles.mono11) },
                        )
                        FilterChip(
                            selected = !chartUseR,
                            onClick = { chartUseR = false },
                            label = { Text(settings.currencySymbol, style = TracerTextStyles.mono11) },
                        )
                        FilterChip(
                            selected = showDrawdown,
                            onClick = { showDrawdown = !showDrawdown },
                            label = { Text("DD", style = TracerTextStyles.mono11) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                InteractiveEquityChart(
                    points = stats.equityCurve,
                    useR = chartUseR,
                    showDrawdown = showDrawdown,
                    currencySymbol = settings.currencySymbol,
                    hideBalances = settings.hideBalances,
                    hapticsEnabled = settings.hapticsEnabled,
                )
            }

            // Core Metrics Grid
            Text("CORE METRICS", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Total R",
                        value = TracerFormatters.formatR(stats.totalR),
                        valueColor = if (stats.totalR >= 0) colors.profit else colors.loss,
                        explainerKey = "r_multiple",
                        onOpenExplainer = onOpenExplainer,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        title = "Win Rate",
                        value = String.format(Locale.US, "%.1f%%", stats.winRatePct),
                        valueColor = colors.textPrimary,
                        explainerKey = "win_rate",
                        onOpenExplainer = onOpenExplainer,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Expectancy",
                        value = TracerFormatters.formatR(stats.expectancyR),
                        valueColor = if (stats.expectancyR >= 0) colors.profit else colors.loss,
                        explainerKey = "expectancy",
                        onOpenExplainer = onOpenExplainer,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        title = "Profit Factor",
                        value = stats.profitFactor?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A",
                        valueColor = colors.textPrimary,
                        explainerKey = "profit_factor",
                        onOpenExplainer = onOpenExplainer,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Avg Win / Loss",
                        value = String.format(Locale.US, "+%.2f / -%.2fR", stats.avgWinR, stats.avgLossR),
                        valueColor = colors.textPrimary,
                        explainerKey = "avg_win_loss",
                        onOpenExplainer = onOpenExplainer,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        title = "Max Drawdown",
                        value = String.format(Locale.US, "-%.2fR", stats.maxDrawdownR),
                        valueColor = colors.loss,
                        explainerKey = "max_drawdown",
                        onOpenExplainer = onOpenExplainer,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Current Streak",
                        value = when {
                            stats.currentStreak > 0 -> "+${stats.currentStreak}W"
                            stats.currentStreak < 0 -> "${stats.currentStreak}L"
                            else -> "0"
                        },
                        valueColor = if (stats.currentStreak >= 0) colors.profit else colors.loss,
                        explainerKey = "streaks",
                        onOpenExplainer = onOpenExplainer,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        title = "Risk of Ruin (Est.)",
                        value = stats.riskOfRuinPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "N/A (<10 R)",
                        valueColor = colors.textPrimary,
                        explainerKey = "risk_of_ruin",
                        onOpenExplainer = onOpenExplainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Plan Adherence summary
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("PLAN ADHERENCE", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    InfoExplainerButton("plan_adherence", onOpenExplainer)
                }
                Text(
                    text = String.format(Locale.US, "%.1f%% followed plan", stats.planAdherencePct),
                    style = TracerTextStyles.mono17,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "On-plan: ${TracerFormatters.formatR(stats.followedPlanTotalR)}  |  Off-plan: ${TracerFormatters.formatR(stats.brokePlanTotalR)}",
                    style = TracerTextStyles.mono13,
                    color = colors.textSecondary,
                )
            }

            // Pro Breakdowns & Insights
            val breakdownTabs = listOf("Instrument", "Strategy", "Session", "Weekday", "Hour", "Mistake", "Emotion")
            val activeRows: List<GroupStat> = when (breakdownTab) {
                0 -> stats.byInstrument
                1 -> stats.byStrategy
                2 -> stats.bySession
                3 -> stats.byWeekday
                4 -> stats.byHour
                5 -> stats.byMistake
                else -> stats.byEmotion
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("BREAKDOWNS & INSIGHTS", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    if (!settings.isPro) {
                        Text(
                            "PRO",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                // Horizontal scrollable chips wrapped in 2 rows cleanly
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    breakdownTabs.take(4).forEachIndexed { idx, label ->
                        FilterChip(
                            selected = breakdownTab == idx,
                            onClick = { breakdownTab = idx },
                            label = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    breakdownTabs.drop(4).forEachIndexed { offset, label ->
                        val idx = offset + 4
                        FilterChip(
                            selected = breakdownTab == idx,
                            onClick = { breakdownTab = idx },
                            label = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (!settings.isPro) Modifier.blur(6.dp) else Modifier)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (activeRows.isEmpty()) {
                            Text("No grouped records in this category yet.", fontSize = 13.sp, color = colors.textSecondary)
                        } else {
                            activeRows.take(10).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(row.label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                                        Text(
                                            String.format(Locale.US, "%d trades  |  %.0f%% win", row.tradesCount, row.winRatePct),
                                            style = TracerTextStyles.mono11,
                                            color = colors.textSecondary,
                                        )
                                    }
                                    Text(
                                        text = TracerFormatters.formatR(row.totalR),
                                        style = TracerTextStyles.mono15,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (row.totalR >= 0) colors.profit else colors.loss,
                                    )
                                }
                                HairlineDivider()
                            }
                        }

                        if (stats.insights.isNotEmpty()) {
                            Text("FACTUAL OBSERVATIONS (>= 15 TRADES)", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
                            stats.insights.forEach { insight ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.raisedSurface)
                                        .clickable { onOpenLesson(insight.lessonId) }
                                        .padding(10.dp),
                                ) {
                                    Text(insight.message, fontSize = 13.sp, color = colors.textPrimary)
                                    Spacer(Modifier.height(2.dp))
                                    Text("Open related lesson", fontSize = 12.sp, color = colors.accent)
                                }
                            }
                        }
                    }

                    if (!settings.isPro) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background.copy(alpha = 0.65f))
                                .clickable { onOpenPaywall("stats_pro") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                                Icon(Icons.Outlined.Lock, contentDescription = "Pro feature", tint = colors.accent, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("Pro Analytics", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.textPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text("Unlock instrument, session, mistake & factual insights", fontSize = 13.sp, color = colors.textSecondary)
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = { onOpenPaywall("stats_pro") },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                    modifier = Modifier.height(48.dp).testTag("stats_unlock_pro_button"),
                                ) {
                                    Text("Unlock Pro", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(84.dp))
    }

    if (showShareCard) {
        val pfText = stats.profitFactor?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A"
        val summaryText = buildString {
            appendLine("TRACER SUMMARY (${state.statsPeriod.label})")
            appendLine("Win Rate: ${String.format(Locale.US, "%.1f%%", stats.winRatePct)}")
            appendLine("Profit Factor: $pfText")
            appendLine("Total R: ${TracerFormatters.formatR(stats.totalR)}")
            appendLine("Tracer - Record-keeping summary. Not financial advice.")
        }

        AlertDialog(
            onDismissRequest = { showShareCard = false },
            title = { Text("Share Summary Card") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.raisedSurface)
                        .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("TRACER (${state.statsPeriod.label})", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
                    Text(TracerFormatters.formatR(stats.totalR), style = TracerTextStyles.mono24, color = if (stats.totalR >= 0) colors.profit else colors.loss)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("WIN RATE", fontSize = 10.sp, color = colors.textSecondary)
                            Text(String.format(Locale.US, "%.1f%%", stats.winRatePct), style = TracerTextStyles.mono15)
                        }
                        Column {
                            Text("PROFIT FACTOR", fontSize = 10.sp, color = colors.textSecondary)
                            Text(pfText, style = TracerTextStyles.mono15)
                        }
                    }
                    HairlineDivider()
                    Text(
                        "Tracer - Record-keeping summary. Not financial advice.",
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Tracer Summary", summaryText))
                    showShareCard = false
                }) {
                    Text("Copy summary")
                }
            },
            dismissButton = {
                TextButton(onClick = { showShareCard = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun InteractiveEquityChart(
    points: List<EquityPoint>,
    useR: Boolean,
    showDrawdown: Boolean,
    currencySymbol: String,
    hideBalances: Boolean,
    hapticsEnabled: Boolean,
) {
    val colors = TracerThemeTokens.colors
    val view = LocalView.current
    var selectedIdx by remember(points) { mutableStateOf<Int?>(null) }

    if (points.size < 2) {
        Text("Need at least 2 closed trades to draw curve.", fontSize = 13.sp, color = colors.textSecondary)
        return
    }

    val values = remember(points, useR, showDrawdown) {
        points.map { pt ->
            when {
                showDrawdown && useR -> -pt.drawdownR.toFloat()
                showDrawdown && !useR -> -pt.drawdownPnl.toFloat()
                useR -> pt.cumulativeR.toFloat()
                else -> pt.cumulativePnl.toFloat()
            }
        }
    }

    val activeIdx = selectedIdx?.coerceIn(0, values.lastIndex) ?: values.lastIndex
    val activePoint = points[activeIdx]
    val activeDisplay = when {
        showDrawdown && useR -> String.format(Locale.US, "-%.2fR DD", activePoint.drawdownR)
        showDrawdown && !useR -> if (hideBalances) "-$currencySymbol•••• DD" else String.format(Locale.US, "-%s%.2f DD", currencySymbol, activePoint.drawdownPnl)
        useR -> TracerFormatters.formatR(activePoint.cumulativeR)
        else -> TracerFormatters.formatSignedCurrency(activePoint.cumulativePnl, currencySymbol, hideBalances)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Trade #${activeIdx + 1}: $activeDisplay",
            style = TracerTextStyles.mono15,
            fontWeight = FontWeight.SemiBold,
            color = if (showDrawdown) colors.loss else if (values[activeIdx] >= 0f) colors.profit else colors.loss,
        )
        if (selectedIdx != null) {
            Text(
                text = "Double-tap chart to reset",
                fontSize = 11.sp,
                color = colors.textSecondary,
            )
        }
    }
    Spacer(Modifier.height(10.dp))

    val strokeColor = if (showDrawdown) colors.loss else if (values.last() >= 0f) colors.profit else colors.loss

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .pointerInput(values) {
                detectTapGestures(
                    onDoubleTap = { selectedIdx = null },
                    onTap = { pos ->
                        val fraction = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val idx = (fraction * (values.size - 1)).roundToInt().coerceIn(0, values.lastIndex)
                        if (idx != selectedIdx && hapticsEnabled) {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                        selectedIdx = idx
                    },
                )
            }
            .pointerInput(values) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val idx = (fraction * (values.size - 1)).roundToInt().coerceIn(0, values.lastIndex)
                        if (idx != selectedIdx) {
                            if (hapticsEnabled) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            selectedIdx = idx
                        }
                    },
                )
            },
    ) {
        val minVal = (values.minOrNull() ?: 0f).coerceAtMost(0f)
        val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(0f)
        val span = (maxVal - minVal).takeIf { it > 1e-4f } ?: 1f

        val coords = values.mapIndexed { i, v ->
            val x = (i.toFloat() / (values.size - 1)) * size.width
            val y = size.height - ((v - minVal) / span) * (size.height * 0.84f) - size.height * 0.08f
            Offset(x, y)
        }

        // Zero baseline
        val zeroY = size.height - ((0f - minVal) / span) * (size.height * 0.84f) - size.height * 0.08f
        drawLine(colors.hairline, Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = 1.dp.toPx())

        val linePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            coords.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, zeroY)
            lineTo(coords.first().x, zeroY)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(strokeColor.copy(alpha = 0.14f), Color.Transparent)),
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )

        val focus = coords[activeIdx]
        if (selectedIdx != null) {
            drawLine(colors.hairline, Offset(focus.x, 0f), Offset(focus.x, size.height), strokeWidth = 1.dp.toPx())
        }
        drawCircle(color = strokeColor, radius = 4.dp.toPx(), center = focus)
    }
}

@Composable
private fun StatTile(
    title: String,
    value: String,
    valueColor: Color,
    explainerKey: String,
    onOpenExplainer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TracerThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
            .padding(start = 14.dp, top = 8.dp, end = 6.dp, bottom = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            InfoExplainerButton(explainerKey, onOpenExplainer)
        }
        Text(
            text = value,
            style = TracerTextStyles.mono17,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
        )
    }
}
