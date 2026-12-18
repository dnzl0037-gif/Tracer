package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.InstrumentPresets
import com.example.domain.MacroRiskEngine
import com.example.domain.MarketRegime
import com.example.ui.CalculatorState
import com.example.ui.DeskBriefUiState
import com.example.ui.MainUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.components.TracerFormatters
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WallStreetDeskPane(
    state: MainUiState,
    calcState: CalculatorState,
    marketRegime: MarketRegime,
    deskBriefState: DeskBriefUiState,
    onSelectRegime: (MarketRegime) -> Unit,
    onApplyRegimeRisk: (Double) -> Unit,
    onRunDeskBrief: (taxPct: Double, cpiPct: Double, tBillPct: Double) -> Unit,
    onOpenInstantPdf: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances

    var taxRateText by remember { mutableStateOf("22.0") }
    var cpiText by remember { mutableStateOf("3.0") }
    var tBillText by remember { mutableStateOf("4.25") }
    var spreadPipsText by remember { mutableStateOf("1.2") }

    val taxPct = taxRateText.toDoubleOrNull() ?: 22.0
    val cpiPct = cpiText.toDoubleOrNull() ?: 3.0
    val tBillPct = tBillText.toDoubleOrNull() ?: 4.25
    val spreadPips = spreadPipsText.toDoubleOrNull() ?: 1.2

    val activeAcc = state.accounts.firstOrNull { it.id == state.settings.defaultAccountId } ?: state.accounts.firstOrNull()
    val capitalBase = ((activeAcc?.startingBalance ?: 10_000.0) + state.fullStats.totalPnl).coerceAtLeast(100.0)

    val economyAudit = remember(state.trades, capitalBase, taxPct, cpiPct, tBillPct) {
        MacroRiskEngine.computeRealEconomyAudit(
            trades = state.trades,
            capitalBase = capitalBase,
            taxRatePct = taxPct,
            inflationCpiPct = cpiPct,
            tBillYieldPct = tBillPct,
        )
    }

    val inst = InstrumentPresets.findBySymbol(calcState.instrumentSymbol, state.instruments)
    val regimeSizing = remember(calcState.result, marketRegime, spreadPips, state.settings.lotRoundingStep) {
        MacroRiskEngine.computeRegimePositionScalar(
            baseResult = calcState.result,
            instrument = inst,
            regime = marketRegime,
            typicalSpreadPips = spreadPips,
            lotStep = state.settings.lotRoundingStep,
        )
    }

    val correlationReport = remember(state.trades) {
        MacroRiskEngine.auditMacroExposure(state.trades)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Current-Economy Real Return, Fee Drag & Tax Reserve
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("REAL-ECONOMY FRICTION, TAX & CPI AUDIT", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
            Text(
                text = "Measure true purchasing-power alpha after broker fees, swap carry, short-term capital gains tax reserve, and T-bill cash yield.",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.textSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = taxRateText,
                    onValueChange = { taxRateText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Tax %") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = cpiText,
                    onValueChange = { cpiText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("CPI %") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = tBillText,
                    onValueChange = { tBillText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("T-Bill %") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            HairlineDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DeskStatCol("Fee & Swap Drag", TracerFormatters.formatBalance(economyAudit.totalFeeAndSwapDrag, sym, hide), colors.warning)
                DeskStatCol("Tax Reserve", TracerFormatters.formatBalance(economyAudit.estimatedTaxReserve, sym, hide), colors.textPrimary)
                DeskStatCol(
                    "After-Tax Net",
                    TracerFormatters.formatSignedCurrency(economyAudit.afterTaxNetPnl, sym, hide),
                    if (economyAudit.afterTaxNetPnl >= 0) colors.profit else colors.loss,
                )
            }
            Text(
                text = String.format(
                    Locale.US,
                    "After-Tax Return: %+.2f%%  |  Real Alpha (vs CPI): %+.2f%%",
                    economyAudit.afterTaxReturnPct,
                    economyAudit.realAlphaAfterInflationAndTaxPct,
                ),
                style = TracerTextStyles.mono13,
                color = if (economyAudit.beatsCashBenchmark) colors.profit else colors.warning,
            )
            Text(
                text = economyAudit.verdict,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.textPrimary,
            )
        }

        // 2. High-Rate / CPI / FOMC Volatility & Spread Stress Scalar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("MACRO REGIME & EVENT-SHOCK SIZING", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MarketRegime.entries.forEach { reg ->
                    FilterChip(
                        selected = marketRegime == reg,
                        onClick = { onSelectRegime(reg) },
                        label = { Text(reg.title.substringBefore(" ("), fontSize = 12.sp) },
                        modifier = Modifier.testTag("desk_regime_${reg.name}"),
                    )
                }
            }
            Text(marketRegime.description, fontSize = 12.sp, color = colors.textSecondary)

            OutlinedTextField(
                value = spreadPipsText,
                onValueChange = { spreadPipsText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Normal spread (${inst.symbol} pips/ticks)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (calcState.result.isValid) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    DeskStatCol("Base Size", String.format(Locale.US, "%.2f", regimeSizing.baseSize), colors.textSecondary)
                    DeskStatCol("Regime Size", String.format(Locale.US, "%.2f", regimeSizing.adjustedSize), colors.accent)
                    DeskStatCol("Wider Stop", String.format(Locale.US, "%.1f pips", regimeSizing.recommendedStopPips), colors.textPrimary)
                }
                Text(
                    text = String.format(
                        Locale.US,
                        "Spread stress (%.1fx): %s%.2f -> %s%.2f  (-%.2fR extra drag)",
                        marketRegime.spreadStressMultiplier,
                        sym,
                        regimeSizing.normalSpreadCost,
                        sym,
                        regimeSizing.stressedSpreadCost,
                        regimeSizing.slippageErosionR,
                    ),
                    style = TracerTextStyles.mono11,
                    color = if (regimeSizing.slippageErosionR > 0.1) colors.warning else colors.textSecondary,
                )
                OutlinedButton(
                    onClick = { onApplyRegimeRisk(marketRegime.sizeMultiplier) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Apply ${String.format(Locale.US, "%.0f%%", marketRegime.sizeMultiplier * 100)} Regime Risk to Calculator")
                }
            } else {
                Text("Configure valid prices in Calculators to compute regime lot scaling.", fontSize = 12.sp, color = colors.textSecondary)
            }
        }

        // 3. Hidden Macro Correlation & Concentration Radar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, if (correlationReport.concentrationWarning != null) colors.warning else colors.hairline, RoundedCornerShape(10.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (correlationReport.concentrationWarning != null) Icons.Outlined.WarningAmber else Icons.Outlined.Analytics,
                    contentDescription = null,
                    tint = if (correlationReport.concentrationWarning != null) colors.warning else colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("MACRO CORRELATION RADAR", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
            }
            if (correlationReport.buckets.isEmpty()) {
                Text("Log trades to audit hidden USD, equity beta, metals, or JPY carry stacking.", fontSize = 13.sp, color = colors.textSecondary)
            } else {
                if (correlationReport.concentrationWarning != null) {
                    Text(
                        text = correlationReport.concentrationWarning,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colors.warning,
                        fontWeight = FontWeight.Medium,
                    )
                }
                correlationReport.buckets.take(5).forEach { b ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${b.factorName} (${b.directionalBias})", fontSize = 13.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                            Text("${b.tradesCount} (${String.format(Locale.US, "%.0f%%", b.sharePct)})", style = TracerTextStyles.mono11, color = colors.accent)
                        }
                        LinearProgressIndicator(
                            progress = { (b.sharePct / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = colors.accent,
                            trackColor = colors.hairline,
                        )
                    }
                }
            }
        }

        // 4. Institutional AI Risk Desk Analyst + Instant Tear-Sheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.raisedSurface)
                .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("INSTITUTIONAL AI RISK DESK", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
            Text(
                text = "Run an institutional risk manager critique over your real return, fee drag, correlation stack, and execution discipline.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.textSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onRunDeskBrief(taxPct, cpiPct, tBillPct) },
                    enabled = deskBriefState !is DeskBriefUiState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("desk_run_audit_button"),
                ) {
                    Text(if (deskBriefState is DeskBriefUiState.Loading) "Auditing..." else "Run Risk Audit", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onOpenInstantPdf,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("desk_instant_pdf_button"),
                ) {
                    Text("Instant PDF")
                }
            }

            when (deskBriefState) {
                is DeskBriefUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.accent, strokeWidth = 2.dp)
                        Text("Desk analyst reviewing equity curve & macro friction...", fontSize = 13.sp, color = colors.textSecondary)
                    }
                }
                is DeskBriefUiState.Streaming -> {
                    Text(deskBriefState.text, fontSize = 13.sp, lineHeight = 20.sp, color = colors.textPrimary)
                }
                is DeskBriefUiState.Success -> {
                    Text(deskBriefState.text, fontSize = 13.sp, lineHeight = 20.sp, color = colors.textPrimary)
                }
                is DeskBriefUiState.Error -> {
                    Text(deskBriefState.message, fontSize = 13.sp, color = colors.loss)
                }
                DeskBriefUiState.Idle -> {}
            }
        }

        Spacer(Modifier.height(84.dp))
    }
}

@Composable
private fun DeskStatCol(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
) {
    val colors = TracerThemeTokens.colors
    Column {
        Text(label.uppercase(), fontSize = 10.sp, color = colors.textSecondary)
        Text(value, style = TracerTextStyles.mono15, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}
