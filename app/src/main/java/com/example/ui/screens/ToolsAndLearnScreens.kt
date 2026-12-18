package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.InstrumentPresets
import com.example.domain.MarketRegime
import com.example.domain.PositionSizeCalculator
import com.example.domain.learn.DiagramType
import com.example.domain.learn.GlossaryCatalog
import com.example.domain.learn.LearnLessonsExtended
import com.example.domain.learn.Lesson
import com.example.domain.learn.LessonCategory
import com.example.ui.CalculatorState
import com.example.ui.DeskBriefUiState
import com.example.ui.MainUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.components.InfoExplainerButton
import com.example.ui.components.TracerCustomNumericKeypad
import com.example.ui.theme.AnimationPreference
import com.example.ui.theme.AppMotion
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale

@Composable
fun ToolsScreen(
    state: MainUiState,
    calcState: CalculatorState,
    initialSegment: Int = 0,
    marketRegime: MarketRegime = MarketRegime.NORMAL_LIQUIDITY,
    deskBriefState: DeskBriefUiState = DeskBriefUiState.Idle,
    onSelectRegime: (MarketRegime) -> Unit = {},
    onApplyRegimeRisk: (Double) -> Unit = {},
    onRunDeskBrief: (Double, Double, Double) -> Unit = { _, _, _ -> },
    onInstantPdfShare: () -> Unit = {},
    onUpdateCalculator: (
        instrumentSymbol: String?,
        balanceText: String?,
        riskText: String?,
        useFixedRisk: Boolean?,
        entryText: String?,
        stopText: String?,
        targetText: String?,
        conversionRateText: String?,
        changedField: String,
    ) -> Unit,
    onLogAsTrade: () -> Unit,
    onOpenExplainer: (String) -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenGlossary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TracerThemeTokens.colors
    var segment by remember(initialSegment) { mutableIntStateOf(initialSegment) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Tools",
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 24.sp,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(12.dp))

        // Top segmented switch: Calculators | Desk | Learn
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(0 to "Calculators", 1 to "Desk", 2 to "Learn").forEach { (idx, label) ->
                val selected = segment == idx
                val tag = when (idx) {
                    0 -> "tools_segment_calc"
                    1 -> "tools_segment_desk"
                    else -> "tools_segment_learn"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) colors.raisedSurface else colors.surface)
                        .clickable { segment = idx }
                        .testTag(tag),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 14.sp,
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        when (segment) {
            0 -> CalculatorsPane(
                state = state,
                calcState = calcState,
                onUpdateCalculator = onUpdateCalculator,
                onLogAsTrade = onLogAsTrade,
                onOpenExplainer = onOpenExplainer,
            )
            1 -> WallStreetDeskPane(
                state = state,
                calcState = calcState,
                marketRegime = marketRegime,
                deskBriefState = deskBriefState,
                onSelectRegime = onSelectRegime,
                onApplyRegimeRisk = onApplyRegimeRisk,
                onRunDeskBrief = onRunDeskBrief,
                onOpenInstantPdf = onInstantPdfShare,
            )
            else -> LearnHubPane(
                state = state,
                onOpenLesson = onOpenLesson,
                onOpenGlossary = onOpenGlossary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalculatorsPane(
    state: MainUiState,
    calcState: CalculatorState,
    onUpdateCalculator: (
        instrumentSymbol: String?,
        balanceText: String?,
        riskText: String?,
        useFixedRisk: Boolean?,
        entryText: String?,
        stopText: String?,
        targetText: String?,
        conversionRateText: String?,
        changedField: String,
    ) -> Unit,
    onLogAsTrade: () -> Unit,
    onOpenExplainer: (String) -> Unit,
) {
    val colors = TracerThemeTokens.colors
    val context = LocalContext.current
    val view = LocalView.current
    val res = calcState.result
    val preset = InstrumentPresets.findBySymbol(calcState.instrumentSymbol, state.instruments)
    var activeField by remember { mutableStateOf<String?>(null) }
    var expandedTool by remember { mutableIntStateOf(-1) }

    fun copyValue(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        if (state.settings.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Instrument selector chips
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.instruments.take(8).forEach { inst ->
                FilterChip(
                    selected = calcState.instrumentSymbol == inst.symbol,
                    onClick = {
                        onUpdateCalculator(inst.symbol, null, null, null, null, null, null, null, "INST")
                    },
                    label = { Text(inst.symbol, style = TracerTextStyles.mono13) },
                )
            }
        }

        // Output hero card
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("POSITION SIZE", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    InfoExplainerButton("position_size", onOpenExplainer)
                }
                if (res.isValid) {
                    IconButton(onClick = { copyValue("Position Size", res.positionSize.toString()) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy position size", tint = colors.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (res.isValid) {
                val unitLabel = when (preset.type) {
                    "STOCK" -> "shares"
                    "CRYPTO_SPOT", "CRYPTO_FUTURES" -> "units"
                    else -> "lots"
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = String.format(Locale.US, "%.4f", res.positionSize).trimEnd('0').trimEnd('.'),
                        style = TracerTextStyles.mono40,
                        color = colors.accent,
                        modifier = Modifier.testTag("calc_result_size"),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(unitLabel, style = TracerTextStyles.mono15, color = colors.textSecondary, modifier = Modifier.padding(bottom = 6.dp))
                }
                Spacer(Modifier.height(10.dp))
                HairlineDivider()
                Spacer(Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    CalcMetricMini("Risk", String.format(Locale.US, "%s%.2f", state.settings.currencySymbol, res.riskAmount))
                    CalcMetricMini("Stop", String.format(Locale.US, "%.1f pips", res.stopDistancePips))
                    CalcMetricMini("Pip Val", String.format(Locale.US, "%s%.2f", state.settings.currencySymbol, res.positionPipValue))
                    CalcMetricMini("R:R", res.riskRewardRatio?.let { String.format(Locale.US, "%.2f:1", it) } ?: "--")
                }
            } else {
                Text(
                    text = res.validationMessage ?: "Enter prices to compute size.",
                    fontSize = 14.sp,
                    color = colors.warning,
                )
            }
        }

        // Inputs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (calcState.useFixedRisk) "Fixed risk amount (${state.settings.currencySymbol})" else "Risk % of balance", fontSize = 14.sp, color = colors.textPrimary)
            Switch(
                checked = calcState.useFixedRisk,
                onCheckedChange = { onUpdateCalculator(null, null, null, it, null, null, null, null, "RISK_MODE") },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalcInputTile("BALANCE", calcState.balanceText, activeField == "BAL", Modifier.weight(1f)) { activeField = "BAL" }
            CalcInputTile(if (calcState.useFixedRisk) "RISK (${state.settings.currencySymbol})" else "RISK %", calcState.riskText, activeField == "RISK", Modifier.weight(1f)) { activeField = "RISK" }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalcInputTile("ENTRY PRICE", calcState.entryText, activeField == "ENTRY", Modifier.weight(1f)) { activeField = "ENTRY" }
            CalcInputTile("STOP LOSS", calcState.stopText, activeField == "STOP", Modifier.weight(1f)) { activeField = "STOP" }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalcInputTile("TAKE PROFIT", calcState.targetText, activeField == "TP", Modifier.weight(1f)) { activeField = "TP" }
            if (res.needsConversionRate) {
                CalcInputTile("QUOTE CONV RATE", calcState.conversionRateText, activeField == "CONV", Modifier.weight(1f)) { activeField = "CONV" }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }

        if (activeField != null) {
            val curVal = when (activeField) {
                "BAL" -> calcState.balanceText
                "RISK" -> calcState.riskText
                "ENTRY" -> calcState.entryText
                "STOP" -> calcState.stopText
                "TP" -> calcState.targetText
                else -> calcState.conversionRateText
            }
            TracerCustomNumericKeypad(
                currentValue = curVal,
                tickSize = if (activeField in listOf("ENTRY", "STOP", "TP")) preset.pipSize else 1.0,
                hapticsEnabled = state.settings.hapticsEnabled,
                onValueChange = { next ->
                    when (activeField) {
                        "BAL" -> onUpdateCalculator(null, next, null, null, null, null, null, null, "BAL")
                        "RISK" -> onUpdateCalculator(null, null, next, null, null, null, null, null, "RISK")
                        "ENTRY" -> onUpdateCalculator(null, null, null, null, next, null, null, null, "ENTRY")
                        "STOP" -> onUpdateCalculator(null, null, null, null, null, next, null, null, "STOP")
                        "TP" -> onUpdateCalculator(null, null, null, null, null, null, next, null, "TP")
                        "CONV" -> onUpdateCalculator(null, null, null, null, null, null, null, next, "CONV")
                    }
                },
                onDone = { activeField = null },
            )
        }

        Button(
            onClick = onLogAsTrade,
            enabled = res.isValid,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("calc_log_as_trade_button"),
        ) {
            Text("Log as trade", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }

        Spacer(Modifier.height(6.dp))
        Text("TEACHING TOOLS", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)

        TeachingToolAccordion(
            title = "Drawdown Recovery",
            subtitle = "Gain required to return to prior equity peak",
            expanded = expandedTool == 0,
            onToggle = { expandedTool = if (expandedTool == 0) -1 else 0 },
        ) {
            var ddText by remember { mutableStateOf("20") }
            val dd = ddText.toDoubleOrNull() ?: 0.0
            val rec = PositionSizeCalculator.drawdownRecoveryPercent(dd)
            OutlinedTextField(value = ddText, onValueChange = { ddText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Drawdown %") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text("Gain required to recover: ${String.format(Locale.US, "%.1f%%", rec)}", style = TracerTextStyles.mono17, color = colors.warning)
        }

        TeachingToolAccordion(
            title = "Break-Even Win Rate",
            subtitle = "Win rate needed for 0R expectancy at a given R:R",
            expanded = expandedTool == 1,
            onToggle = { expandedTool = if (expandedTool == 1) -1 else 1 },
        ) {
            var rrText by remember { mutableStateOf("2.0") }
            val rr = rrText.toDoubleOrNull() ?: 1.0
            val be = PositionSizeCalculator.breakEvenWinRatePercent(rr)
            OutlinedTextField(value = rrText, onValueChange = { rrText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Reward-to-Risk (R:R)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text("Break-even win rate: ${String.format(Locale.US, "%.1f%%", be)}", style = TracerTextStyles.mono17, color = colors.accent)
        }

        TeachingToolAccordion(
            title = "Losing-Streak Simulator",
            subtitle = "Probability of hitting K consecutive losses over N trades",
            expanded = expandedTool == 2,
            onToggle = { expandedTool = if (expandedTool == 2) -1 else 2 },
        ) {
            var wrText by remember { mutableStateOf("45") }
            var nText by remember { mutableStateOf("100") }
            var kText by remember { mutableStateOf("6") }
            val prob = PositionSizeCalculator.simulateLosingStreakProbability(
                wrText.toDoubleOrNull() ?: 50.0,
                nText.toIntOrNull() ?: 100,
                kText.toIntOrNull() ?: 5,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = wrText, onValueChange = { wrText = it.filter(Char::isDigit) }, label = { Text("Win %") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = nText, onValueChange = { nText = it.filter(Char::isDigit) }, label = { Text("Trades") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = kText, onValueChange = { kText = it.filter(Char::isDigit) }, label = { Text("Streak") }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text("Estimated probability: ${String.format(Locale.US, "%.1f%%", prob)}", style = TracerTextStyles.mono17, color = colors.textPrimary)
        }

        TeachingToolAccordion(
            title = "Compounding vs Fixed Risk",
            subtitle = "Fixed dollar risk vs percentage-of-equity compounding",
            expanded = expandedTool == 3,
            onToggle = { expandedTool = if (expandedTool == 3) -1 else 3 },
        ) {
            var riskText by remember { mutableStateOf("1.0") }
            val points = remember(riskText) {
                PositionSizeCalculator.simulateCompoundingVsFixed(10_000.0, riskText.toDoubleOrNull() ?: 1.0, 45.0, 2.0, 60)
            }
            OutlinedTextField(value = riskText, onValueChange = { riskText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Risk % per trade") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            val last = points.last()
            Text("After 60 trades (45% WR, 2:1 RR):", fontSize = 12.sp, color = colors.textSecondary)
            Text("Fixed risk: $${String.format(Locale.US, "%,.0f", last.fixedRiskBalance)}  |  Compounded: $${String.format(Locale.US, "%,.0f", last.compoundingBalance)}", style = TracerTextStyles.mono13, color = colors.profit)
        }

        TeachingToolAccordion(
            title = "Margin & Leverage",
            subtitle = "Collateral locked per notional size and leverage",
            expanded = expandedTool == 4,
            onToggle = { expandedTool = if (expandedTool == 4) -1 else 4 },
        ) {
            var levText by remember { mutableStateOf("30") }
            val units = if (res.isValid) res.unitsCount else 10_000.0
            val price = calcState.entryText.toDoubleOrNull() ?: 1.085
            val bal = calcState.balanceText.toDoubleOrNull() ?: 10_000.0
            val marginOut = PositionSizeCalculator.calculateMargin(bal, units, price, levText.toDoubleOrNull() ?: 30.0)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = levText, onValueChange = { levText = it.filter(Char::isDigit) }, label = { Text("Leverage (1:X)") }, modifier = Modifier.weight(1f))
                InfoExplainerButton("leverage_margin", onOpenExplainer)
            }
            Spacer(Modifier.height(8.dp))
            Text("Notional: $${String.format(Locale.US, "%,.0f", marginOut.notionalValue)}  |  Required margin: $${String.format(Locale.US, "%,.2f", marginOut.requiredMargin)}", style = TracerTextStyles.mono13, color = colors.textPrimary)
            Text("Free margin: $${String.format(Locale.US, "%,.2f", marginOut.freeMargin)}", style = TracerTextStyles.mono13, color = if (marginOut.freeMargin >= 0) colors.profit else colors.loss)
        }

        TeachingToolAccordion(
            title = "Session Clock",
            subtitle = "Major regional forex liquidity windows (UTC)",
            expanded = expandedTool == 5,
            onToggle = { expandedTool = if (expandedTool == 5) -1 else 5 },
        ) {
            val utcNow = remember { ZonedDateTime.now(ZoneOffset.UTC) }
            val utcHour = utcNow.hour
            val sessions = listOf(
                Triple("Asia (Tokyo)", 0..8, "00:00 - 09:00 UTC"),
                Triple("London", 8..16, "08:00 - 17:00 UTC"),
                Triple("New York", 13..21, "13:00 - 22:00 UTC"),
            )
            Text("Current UTC time: ${String.format(Locale.US, "%02d:%02d UTC", utcNow.hour, utcNow.minute)}", style = TracerTextStyles.mono13, color = colors.textSecondary)
            Spacer(Modifier.height(6.dp))
            sessions.forEach { (name, range, hours) ->
                val open = utcHour in range
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("$name ($hours)", fontSize = 13.sp, color = colors.textPrimary)
                    Text(if (open) "ACTIVE" else "CLOSED", style = TracerTextStyles.mono11, color = if (open) colors.profit else colors.textSecondary)
                }
            }
        }

        Spacer(Modifier.height(84.dp))
    }
}

@Composable
private fun CalcMetricMini(label: String, value: String) {
    val colors = TracerThemeTokens.colors
    Column {
        Text(label.uppercase(), fontSize = 10.sp, color = colors.textSecondary)
        Text(value, style = TracerTextStyles.mono13, color = colors.textPrimary)
    }
}

@Composable
private fun CalcInputTile(
    label: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface)
            .border(1.dp, if (active) colors.accent else colors.hairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column {
            Text(label, fontSize = 10.sp, letterSpacing = 0.6.sp, color = colors.textSecondary)
            Spacer(Modifier.height(2.dp))
            Text(value.ifBlank { "--" }, style = TracerTextStyles.mono17, color = colors.textPrimary)
        }
    }
}

@Composable
private fun TeachingToolAccordion(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(10.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
                Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = colors.textSecondary,
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                HairlineDivider()
                Spacer(Modifier.height(10.dp))
                content()
            }
        }
    }
}

@Composable
private fun LearnHubPane(
    state: MainUiState,
    onOpenLesson: (String) -> Unit,
    onOpenGlossary: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    val allLessons = remember { LearnLessonsExtended.allLessons }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<LessonCategory?>(null) }

    val todaysConcept = remember(allLessons) {
        allLessons[LocalDate.now().dayOfYear % allLessons.size]
    }
    val inProgressLesson = remember(state.lessonProgress, allLessons) {
        val id = state.lessonProgress.values.firstOrNull { it.status == "IN_PROGRESS" }?.lessonId
        if (id != null) allLessons.firstOrNull { it.id == id } else null
    }

    val filteredLessons = remember(allLessons, search, selectedCategory) {
        allLessons.filter { l ->
            val catOk = selectedCategory == null || l.category == selectedCategory
            val q = search.trim()
            val qOk = q.isEmpty() || l.title.contains(q, true) || l.summary.contains(q, true) || l.body.contains(q, true)
            catOk && qOk
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search 30 lessons") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search lessons") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Offline educational library", fontSize = 12.sp, color = colors.textSecondary)
                OutlinedButton(
                    onClick = onOpenGlossary,
                    modifier = Modifier.height(48.dp).testTag("learn_open_glossary_button"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("A-Z Glossary (${GlossaryCatalog.terms.size})")
                }
            }
        }

        if (search.isBlank() && selectedCategory == null) {
            if (inProgressLesson != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.raisedSurface)
                            .border(1.dp, colors.accent, RoundedCornerShape(10.dp))
                            .clickable { onOpenLesson(inProgressLesson.id) }
                            .padding(14.dp),
                    ) {
                        Text("CONTINUE READING", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.accent, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(inProgressLesson.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Text("${inProgressLesson.readMinutes} min read", fontSize = 12.sp, color = colors.textSecondary)
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                        .clickable { onOpenLesson(todaysConcept.id) }
                        .padding(14.dp),
                ) {
                    Text("TODAY'S CONCEPT", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.accent, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(todaysConcept.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(todaysConcept.summary, fontSize = 13.sp, color = colors.textSecondary)
                }
            }

            item {
                Text("TOPICS", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
            }

            items(LessonCategory.entries) { cat ->
                val catLessons = allLessons.filter { it.category == cat }
                val completed = catLessons.count { state.lessonProgress[it.id]?.status == "COMPLETED" }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                        .clickable { selectedCategory = cat }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
                        Text(cat.description, fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Text("$completed/${catLessons.size}", style = TracerTextStyles.mono13, color = colors.accent)
                }
            }
        } else {
            if (selectedCategory != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { selectedCategory = null }) {
                            Text("All topics", color = colors.accent)
                        }
                        Text(" / ${selectedCategory!!.title}", fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    }
                }
            }

            items(filteredLessons, key = { it.id }) { lesson ->
                val progress = state.lessonProgress[lesson.id]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                        .clickable { onOpenLesson(lesson.id) }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(lesson.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text("${lesson.category.title}  •  ${lesson.readMinutes} min", fontSize = 12.sp, color = colors.textSecondary)
                    }
                    if (progress?.status == "COMPLETED") {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = "Completed", tint = colors.profit, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
fun LessonDetailScreen(
    lesson: Lesson,
    isBookmarked: Boolean,
    previousScore: Int?,
    animationPreference: AnimationPreference,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onQuizCompleted: (Int) -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val scrollState = rememberScrollState()
    val progress = if (scrollState.maxValue > 0) (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f) else 1f
    val diagramProgress = remember { Animatable(if (animationPreference == AnimationPreference.FULL) 0f else 1f) }

    LaunchedEffect(lesson.id) {
        if (animationPreference == AnimationPreference.FULL) {
            diagramProgress.snapTo(0f)
            diagramProgress.animateTo(1f, tween(AppMotion.RISK_METER_MS, easing = AppMotion.EaseOutCubic))
        } else {
            diagramProgress.snapTo(1f)
        }
    }

    var selectedAnswers by remember(lesson.id) { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var submittedQuiz by remember(lesson.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = colors.accent,
            trackColor = colors.hairline,
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text(lesson.category.title.uppercase(), fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
            IconButton(onClick = onToggleBookmark) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Bookmark lesson",
                    tint = if (isBookmarked) colors.accent else colors.textSecondary,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(lesson.title, fontFamily = GeistFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp, color = colors.textPrimary)
            Text(
                "${lesson.readMinutes} min read  •  v${lesson.version}  •  Reviewed ${lesson.lastReviewedDate}",
                fontSize = 12.sp,
                color = colors.textSecondary,
            )

            if (lesson.diagramType != DiagramType.NONE) {
                LessonDiagramCanvas(lesson.diagramType, diagramProgress.value)
            }

            // 17.sp body typography for comfortable reading
            Text(
                text = lesson.body,
                fontFamily = GeistFontFamily,
                fontSize = 17.sp,
                lineHeight = 26.sp,
                color = colors.textPrimary,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(14.dp),
            ) {
                Text("WORKED EXAMPLE", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
                Spacer(Modifier.height(6.dp))
                Text(lesson.workedExample, fontSize = 15.sp, lineHeight = 22.sp, color = colors.textPrimary)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.raisedSurface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(14.dp),
            ) {
                Text("COMMON MISTAKE", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.warning)
                Spacer(Modifier.height(6.dp))
                Text(lesson.commonMistake, fontSize = 15.sp, lineHeight = 22.sp, color = colors.textPrimary)
            }

            // 3-question Quiz
            HairlineDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("CHECK YOUR UNDERSTANDING", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                if (previousScore != null) {
                    Text("Best: $previousScore/${lesson.quiz.size}", style = TracerTextStyles.mono11, color = colors.profit)
                }
            }

            lesson.quiz.forEachIndexed { qIdx, q ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${qIdx + 1}. ${q.prompt}", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
                    q.options.forEachIndexed { optIdx, optText ->
                        val picked = selectedAnswers[qIdx] == optIdx
                        val isCorrect = optIdx == q.correctIndex
                        val borderColor = when {
                            submittedQuiz && isCorrect -> colors.profit
                            submittedQuiz && picked && !isCorrect -> colors.loss
                            picked -> colors.accent
                            else -> colors.hairline
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surface)
                                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                .clickable(enabled = !submittedQuiz) {
                                    selectedAnswers = selectedAnswers + (qIdx to optIdx)
                                }
                                .padding(12.dp),
                        ) {
                            Text(optText, fontSize = 14.sp, color = colors.textPrimary)
                        }
                    }
                    if (submittedQuiz) {
                        Text(q.explanation, fontSize = 13.sp, color = colors.textSecondary)
                    }
                }
            }

            if (!submittedQuiz) {
                Button(
                    onClick = {
                        submittedQuiz = true
                        val score = lesson.quiz.indices.count { selectedAnswers[it] == lesson.quiz[it].correctIndex }
                        onQuizCompleted(score)
                    },
                    enabled = selectedAnswers.size == lesson.quiz.size,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Text("Check answers", fontWeight = FontWeight.SemiBold)
                }
            } else {
                val score = lesson.quiz.indices.count { selectedAnswers[it] == lesson.quiz[it].correctIndex }
                Text("Quiz recorded: $score/${lesson.quiz.size} correct.", fontWeight = FontWeight.SemiBold, color = colors.profit)
            }

            Text("Sources: ${lesson.sources.joinToString(", ")}", fontSize = 11.sp, color = colors.textDisabled)
            Spacer(Modifier.height(60.dp))
        }
    }
}

@Composable
private fun LessonDiagramCanvas(diagramType: DiagramType, drawFraction: Float) {
    val colors = TracerThemeTokens.colors
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(10.dp)),
    ) {
        val w = size.width
        val h = size.height
        val p = drawFraction.coerceIn(0.05f, 1f)
        when (diagramType) {
            DiagramType.DRAWDOWN_RECOVERY -> {
                val path = Path().apply {
                    moveTo(w * 0.1f, h * 0.85f)
                    lineTo(w * (0.1f + 0.4f * p), h * (0.85f - 0.25f * p))
                    lineTo(w * (0.1f + 0.8f * p), h * (0.85f - 0.72f * p))
                }
                drawPath(path, colors.warning, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }
            DiagramType.BREAKEVEN_CURVE -> {
                val path = Path().apply {
                    moveTo(w * 0.1f, h * 0.2f)
                    lineTo(w * (0.1f + 0.35f * p), h * (0.2f + 0.35f * p))
                    lineTo(w * (0.1f + 0.8f * p), h * (0.2f + 0.62f * p))
                }
                drawPath(path, colors.accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }
            else -> {
                val path = Path().apply {
                    moveTo(w * 0.08f, h * 0.72f)
                    lineTo(w * (0.08f + 0.25f * p), h * 0.45f)
                    lineTo(w * (0.08f + 0.45f * p), h * 0.60f)
                    lineTo(w * (0.08f + 0.82f * p), h * 0.22f)
                }
                drawPath(path, colors.profit, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                drawLine(colors.hairline, Offset(w * 0.08f, h * 0.78f), Offset(w * 0.92f, h * 0.78f), strokeWidth = 1.dp.toPx())
            }
        }
    }
}

@Composable
fun GlossaryScreen(
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    var query by remember { mutableStateOf("") }
    var selectedLetter by remember { mutableStateOf<String?>(null) }

    val filtered = remember(query, selectedLetter) {
        GlossaryCatalog.terms.filter { t ->
            val lOk = selectedLetter == null || t.term.startsWith(selectedLetter!!, ignoreCase = true)
            val q = query.trim()
            val qOk = q.isEmpty() || t.term.contains(q, true) || t.definition.contains(q, true) || t.category.contains(q, true)
            lOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text("Glossary (${GlossaryCatalog.terms.size})", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search term or definition") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search glossary") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(null to "All", "A" to "A", "E" to "E", "L" to "L", "M" to "M", "P" to "P", "R" to "R", "S" to "S").forEach { (key, label) ->
                FilterChip(
                    selected = selectedLetter == key,
                    onClick = { selectedLetter = key },
                    label = { Text(label, fontSize = 11.sp) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        HairlineDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filtered, key = { it.term }) { item ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.term, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
                        Text(item.category.uppercase(), fontSize = 10.sp, color = colors.textSecondary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(item.definition, fontSize = 14.sp, lineHeight = 20.sp, color = colors.textSecondary)
                    if (!item.formula.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(item.formula, style = TracerTextStyles.mono11, color = colors.accent)
                    }
                }
                HairlineDivider()
            }
        }
    }
}
