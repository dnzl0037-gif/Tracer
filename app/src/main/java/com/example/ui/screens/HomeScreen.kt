package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HomePeriod
import com.example.data.local.ResultDisplayMode
import com.example.data.local.TradeEntity
import com.example.domain.MacroRiskEngine
import com.example.ui.MainUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.components.InfoExplainerButton
import com.example.ui.components.TracerFormatters
import com.example.ui.components.TracerLogoGlyph
import com.example.ui.components.TracerSyncIcon
import com.example.ui.theme.AnimationPreference
import com.example.ui.theme.AppMotion
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: MainUiState,
    animateColdReveal: Boolean,
    onColdRevealConsumed: () -> Unit,
    onSelectPeriod: (HomePeriod) -> Unit,
    onOpenStats: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenTradeDetail: (String) -> Unit,
    onOpenAddTrade: () -> Unit,
    onLoadSampleData: () -> Unit,
    onToggleHideBalances: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncRetry: () -> Unit,
    onOpenExplainer: (String) -> Unit,
    onOpenMarketHub: () -> Unit = {},
    onInstantPdfShare: () -> Unit = {},
    onOpenDesk: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = TracerThemeTokens.colors
    val view = LocalView.current
    val settings = state.settings
    val animFull = settings.animationPreference == AnimationPreference.FULL
    val stats = state.homeStats
    val risk = state.riskStatus

    // Staggered cold-start entrance
    val revealAlpha = remember { Animatable(if (animateColdReveal && animFull) 0f else 1f) }
    val sparkProgress = remember { Animatable(if (animateColdReveal && animFull) 0f else 1f) }
    val riskFill = remember { Animatable(if (animateColdReveal && animFull) 0f else 1f) }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(animateColdReveal) {
        if (animateColdReveal && animFull) {
            revealAlpha.animateTo(1f, tween(AppMotion.HOME_ITEM_MS, easing = AppMotion.EaseOutCubic))
            sparkProgress.animateTo(1f, tween(AppMotion.SPARKLINE_DRAW_MS, easing = AppMotion.EaseOutCubic))
            riskFill.animateTo(1f, tween(AppMotion.RISK_METER_MS, easing = AppMotion.EaseOutCubic))
            onColdRevealConsumed()
        } else {
            revealAlpha.snapTo(1f)
            sparkProgress.snapTo(1f)
            riskFill.snapTo(1f)
        }
    }

    LaunchedEffect(risk.isBreached) {
        if (risk.isBreached && animFull) {
            if (settings.hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            }
            val pattern = listOf(-4f, 4f, -3f, 3f, 0f)
            pattern.forEach { target ->
                shakeOffset.animateTo(target, tween(45))
            }
        }
    }

    val recentTrades = remember(state.trades) { state.trades.take(3) }
    val zone = remember(settings.timezoneId) {
        runCatching { ZoneId.of(settings.timezoneId) }.getOrElse { ZoneId.systemDefault() }
    }
    val timeFmt = remember(settings.use24HourClock) {
        DateTimeFormatter.ofPattern(if (settings.use24HourClock) "MMM d, HH:mm" else "MMM d, h:mm a").withZone(zone)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .alpha(revealAlpha.value),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // 1. Top row: 24dp logo glyph left, Day / Week / Month right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TracerLogoGlyph(size = 24.dp, color = colors.textPrimary)
                if (!settings.localOnlyMode) {
                    TracerSyncIcon(status = state.syncStatus, onRetry = onSyncRetry)
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                HomePeriod.entries.forEach { period ->
                    val selected = state.homePeriod == period
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onSelectPeriod(period) }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = period.label,
                            fontFamily = GeistFontFamily,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 13.sp,
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                        )
                    }
                }
            }
        }

        // Quick Desk & Report Strip (Multi-Format Import + Instant PDF Export)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onOpenMarketHub,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("home_import_data_button"),
            ) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import Data", fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = onInstantPdfShare,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("home_instant_pdf_button"),
            ) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Instant PDF", fontSize = 13.sp)
            }
        }

        if (state.trades.isEmpty()) {
            // Empty state (0 trades)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TracerLogoGlyph(
                    size = 64.dp,
                    color = colors.textPrimary,
                    driftSpeedLines = true,
                    animationPreference = settings.animationPreference,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "No trades yet",
                    fontFamily = GeistFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Log a trade or try sample data",
                    fontSize = 15.sp,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onOpenAddTrade,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(50.dp)
                        .testTag("home_empty_log_trade_button"),
                ) {
                    Text("Log a trade", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onLoadSampleData,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("home_empty_sample_button"),
                ) {
                    Text("Load sample data", color = colors.textSecondary, fontSize = 15.sp)
                }
            }
        } else {
            // 2. Hero: NET RESULT + R + Currency + 40dp sparkline
            var dragDelta by remember { mutableFloatStateOf(0f) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .combinedClickable(
                        onClick = onOpenStats,
                        onLongClick = {
                            if (settings.hapticsEnabled) {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            }
                            onToggleHideBalances()
                        },
                    )
                    .pointerInput(state.homePeriod) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val entries = HomePeriod.entries
                                val cur = entries.indexOf(state.homePeriod)
                                if (dragDelta < -60f && cur < entries.lastIndex) {
                                    onSelectPeriod(entries[cur + 1])
                                } else if (dragDelta > 60f && cur > 0) {
                                    onSelectPeriod(entries[cur - 1])
                                }
                                dragDelta = 0f
                            },
                            onHorizontalDrag = { _, dragAmount -> dragDelta += dragAmount },
                        )
                    }
                    .padding(vertical = 4.dp)
                    .testTag("home_hero_section"),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "NET RESULT",
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                    )
                    InfoExplainerButton("r_multiple", onOpenExplainer)
                }
                val rColor = when {
                    stats.totalR > 0.0 -> colors.profit
                    stats.totalR < 0.0 -> colors.loss
                    else -> colors.textPrimary
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    val mainText = when (settings.resultDisplayMode) {
                        ResultDisplayMode.CURRENCY_ONLY -> TracerFormatters.formatSignedCurrency(stats.totalPnl, settings.currencySymbol, settings.hideBalances)
                        else -> String.format(Locale.US, "%+.2f", stats.totalR)
                    }
                    Text(
                        text = mainText,
                        style = TracerTextStyles.mono40,
                        color = rColor,
                    )
                    if (settings.resultDisplayMode != ResultDisplayMode.CURRENCY_ONLY) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "R",
                            style = TracerTextStyles.mono15,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val secondaryLine = when {
                    settings.resultDisplayMode == ResultDisplayMode.R_ONLY -> "${stats.closedTradesCount} closed trades"
                    else -> "${TracerFormatters.formatSignedCurrency(stats.totalPnl, settings.currencySymbol, settings.hideBalances)}  •  ${stats.closedTradesCount} closed"
                }
                Text(
                    text = secondaryLine,
                    style = TracerTextStyles.mono13,
                    color = colors.textSecondary,
                )

                if (settings.showSparkline && stats.equityCurve.size >= 2) {
                    Spacer(Modifier.height(14.dp))
                    HomeSparkline(
                        values = stats.equityCurve.map { it.cumulativeR.toFloat() },
                        lineColor = if (stats.totalR >= 0) colors.profit else colors.loss,
                        drawFraction = sparkProgress.value,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                    )
                }
            }

            // 3. Risk meter
            if (settings.showRiskMeter && risk.dailyLimitR != null && risk.dailyLimitR > 0.0) {
                val limit = risk.dailyLimitR
                val ratio = (risk.todayUsedR / limit).toFloat().coerceIn(0f, 1.25f)
                val barColor = when {
                    ratio >= 1.0f -> colors.loss
                    ratio >= 0.8f -> colors.warning
                    else -> colors.accent
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(shakeOffset.value.dp.roundToPx(), 0) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.hairline),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((ratio.coerceIn(0f, 1f)) * riskFill.value)
                                .height(4.dp)
                                .background(barColor),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1fR of %.1fR today", risk.todayUsedR, limit),
                            style = TracerTextStyles.mono13,
                            color = if (risk.isBreached) colors.loss else if (risk.isWarning) colors.warning else colors.textSecondary,
                        )
                        if (risk.maxTradesPerDay != null) {
                            Text(
                                text = "${risk.todayTradesCount}/${risk.maxTradesPerDay} trades",
                                style = TracerTextStyles.mono13,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }

            val macroAudit = remember(state.trades) {
                MacroRiskEngine.auditMacroExposure(state.trades)
            }
            if (macroAudit.concentrationWarning != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.warning.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .clickable { onOpenDesk() }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = "Macro factor concentration alert",
                        tint = colors.warning,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MACRO CONCENTRATION ALERT",
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.warning,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = macroAudit.concentrationWarning,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = colors.textPrimary,
                        )
                    }
                }
            }

            // 4. RECENT: up to 3 rows + View all
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "RECENT",
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                    )
                    TextButton(
                        onClick = onOpenJournal,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_view_all_button"),
                    ) {
                        Text("View all", fontSize = 13.sp, color = colors.accent)
                    }
                }
                HairlineDivider()
                recentTrades.forEach { trade ->
                    HomeRecentTradeRow(
                        trade = trade,
                        formattedTime = timeFmt.format(Instant.ofEpochMilli(trade.closedAtMs ?: trade.openedAtMs)),
                        onClick = { onOpenTradeDetail(trade.id) },
                    )
                    HairlineDivider()
                }
            }
        }

        Spacer(Modifier.height(72.dp))
    }
}

@Composable
private fun HomeSparkline(
    values: List<Float>,
    lineColor: Color,
    drawFraction: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = values.minOrNull() ?: 0f
        val maxVal = values.maxOrNull() ?: 1f
        val span = (maxVal - minVal).takeIf { it > 1e-4f } ?: 1f

        val count = values.size
        val points = values.mapIndexed { idx, v ->
            val x = (idx.toFloat() / (count - 1)) * size.width
            val y = size.height - ((v - minVal) / span) * (size.height * 0.82f) - size.height * 0.09f
            Offset(x, y)
        }

        val maxIdx = ((points.size - 1) * drawFraction).roundToInt().coerceIn(1, points.size - 1)
        val visible = points.take(maxIdx + 1)
        val path = Path().apply {
            moveTo(visible.first().x, visible.first().y)
            visible.drop(1).forEach { lineTo(it.x, it.y) }
        }

        val fillPath = Path().apply {
            addPath(path)
            lineTo(visible.last().x, size.height)
            lineTo(visible.first().x, size.height)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.08f), Color.Transparent)),
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(
            color = lineColor,
            radius = 3.dp.toPx(),
            center = visible.last(),
        )
    }
}

@Composable
private fun HomeRecentTradeRow(
    trade: TradeEntity,
    formattedTime: String,
    onClick: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    val isLong = trade.side == "LONG"
    val rText = if (trade.closedAtMs == null) "OPEN" else TracerFormatters.formatR(trade.rMultiple)
    val rColor = when {
        trade.closedAtMs == null -> colors.accent
        (trade.rMultiple ?: 0.0) > 0.0 -> colors.profit
        (trade.rMultiple ?: 0.0) < 0.0 -> colors.loss
        else -> colors.textSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isLong) Icons.AutoMirrored.Outlined.TrendingUp else Icons.AutoMirrored.Outlined.TrendingDown,
                contentDescription = trade.side,
                tint = if (isLong) colors.profit else colors.loss,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = trade.instrument,
                        fontFamily = GeistFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = colors.textPrimary,
                    )
                    if (trade.demo) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "DEMO",
                            fontSize = 10.sp,
                            color = colors.textSecondary,
                        )
                    }
                }
                Text(
                    text = formattedTime,
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                )
            }
        }
        Text(
            text = rText,
            style = TracerTextStyles.mono15,
            fontWeight = FontWeight.SemiBold,
            color = rColor,
        )
    }
}
