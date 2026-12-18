package com.example.domain

import com.example.data.local.InstrumentEntity
import com.example.data.local.TradeEntity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

enum class MarketRegime(
    val title: String,
    val description: String,
    val sizeMultiplier: Double,
    val stopWideningMultiplier: Double,
    val spreadStressMultiplier: Double,
) {
    NORMAL_LIQUIDITY(
        title = "Normal Liquidity (1.00x)",
        description = "Tight spreads, standard intraday ATR. Full planned position size.",
        sizeMultiplier = 1.0,
        stopWideningMultiplier = 1.0,
        spreadStressMultiplier = 1.0,
    ),
    ELEVATED_RATES_VIX(
        title = "High-Rate / Elevated Volatility (0.70x)",
        description = "Higher intraday swings & gap risk. Cut size 30% and widen stop 1.35x.",
        sizeMultiplier = 0.70,
        stopWideningMultiplier = 1.35,
        spreadStressMultiplier = 1.5,
    ),
    CPI_FOMC_EVENT_SHOCK(
        title = "CPI / FOMC / NFP Event Shock (0.40x)",
        description = "Extreme whipsaw & slippage windows. De-risk 60% to prevent stop runs.",
        sizeMultiplier = 0.40,
        stopWideningMultiplier = 1.65,
        spreadStressMultiplier = 2.2,
    ),
    THIN_SESSION_ROLLOVER(
        title = "Thin / Rollover Spread Window (0.50x)",
        description = "Low depth & wide spreads (Asia open / NY close). Halve exposure.",
        sizeMultiplier = 0.50,
        stopWideningMultiplier = 1.45,
        spreadStressMultiplier = 2.0,
    ),
}

data class RealEconomyAudit(
    val capitalBase: Double,
    val grossTradingPnl: Double,
    val totalFeeAndSwapDrag: Double,
    val feeDragPctOfGrossWin: Double,
    val preTaxNetPnl: Double,
    val estimatedTaxReserve: Double,
    val afterTaxNetPnl: Double,
    val afterTaxReturnPct: Double,
    val cpiInflationHurdlePct: Double,
    val tBillBenchmarkPct: Double,
    val realAlphaAfterInflationAndTaxPct: Double,
    val beatsCashBenchmark: Boolean,
    val verdict: String,
)

data class RegimeSizingOutput(
    val baseSize: Double,
    val adjustedSize: Double,
    val adjustedRiskDollars: Double,
    val recommendedStopPips: Double,
    val normalSpreadCost: Double,
    val stressedSpreadCost: Double,
    val slippageErosionR: Double,
)

data class MacroBucketExposure(
    val factorName: String,
    val directionalBias: String,
    val tradesCount: Int,
    val openTradesCount: Int,
    val sharePct: Double,
    val symbols: List<String>,
)

data class CorrelationRadarReport(
    val openCount: Int,
    val recentCount: Int,
    val buckets: List<MacroBucketExposure>,
    val concentrationWarning: String?,
)

object MacroRiskEngine {

    fun computeRealEconomyAudit(
        trades: List<TradeEntity>,
        capitalBase: Double,
        taxRatePct: Double = 22.0,
        inflationCpiPct: Double = 3.0,
        tBillYieldPct: Double = 4.25,
    ): RealEconomyAudit {
        val closed = trades.filter { it.closedAtMs != null && it.pnl != null }
        val preTaxNet = closed.sumOf { it.pnl ?: 0.0 }
        val totalFees = closed.sumOf { abs(it.fees) }
        val swapNet = closed.sumOf { it.swap }
        // Fee + negative swap cost
        val netDrag = totalFees + if (swapNet < 0.0) abs(swapNet) else 0.0
        val grossPnl = preTaxNet + netDrag
        val grossWins = closed.filter { (it.pnl ?: 0.0) > 0.0 }.sumOf { (it.pnl ?: 0.0) + abs(it.fees) }
        val feeDragPct = if (grossWins > 1e-6) (netDrag / grossWins) * 100.0 else 0.0

        val effectiveTaxRate = taxRatePct.coerceIn(0.0, 55.0) / 100.0
        val taxReserve = if (preTaxNet > 0.0) preTaxNet * effectiveTaxRate else 0.0
        val afterTaxNet = preTaxNet - taxReserve

        val safeCap = capitalBase.coerceAtLeast(1.0)
        val afterTaxReturnPct = (afterTaxNet / safeCap) * 100.0
        val hurdlePct = maxOf(inflationCpiPct, tBillYieldPct)
        val realAlpha = afterTaxReturnPct - inflationCpiPct
        val beatsTbill = afterTaxReturnPct > tBillYieldPct

        val verdict = when {
            closed.isEmpty() -> "Log closed trades to measure true after-fee, after-tax, and inflation-adjusted alpha."
            preTaxNet <= 0.0 -> String.format(
                Locale.US,
                "Negative expectancy plus $%.2f fee/swap drag. Cut size and reduce low-conviction entries.",
                netDrag,
            )
            feeDragPct > 25.0 -> String.format(
                Locale.US,
                "High friction alert: fees & carry consume %.1f%% of gross winners. Shift to higher R:R setups or lower-fee venues.",
                feeDragPct,
            )
            !beatsTbill -> String.format(
                Locale.US,
                "After %.0f%% tax reserve, net return (%.2f%%) trails the %.2f%% risk-free T-bill yield. Focus on A+ setups.",
                taxRatePct,
                afterTaxReturnPct,
                tBillYieldPct,
            )
            else -> String.format(
                Locale.US,
                "Outperforming cash & inflation hurdle by %+.2f%% real after-tax return. Reserve $%.2f for taxes.",
                afterTaxReturnPct - hurdlePct,
                taxReserve,
            )
        }

        return RealEconomyAudit(
            capitalBase = safeCap,
            grossTradingPnl = grossPnl,
            totalFeeAndSwapDrag = netDrag,
            feeDragPctOfGrossWin = feeDragPct,
            preTaxNetPnl = preTaxNet,
            estimatedTaxReserve = taxReserve,
            afterTaxNetPnl = afterTaxNet,
            afterTaxReturnPct = afterTaxReturnPct,
            cpiInflationHurdlePct = inflationCpiPct,
            tBillBenchmarkPct = tBillYieldPct,
            realAlphaAfterInflationAndTaxPct = realAlpha,
            beatsCashBenchmark = beatsTbill,
            verdict = verdict,
        )
    }

    fun computeRegimePositionScalar(
        baseResult: PositionSizeResult,
        instrument: InstrumentEntity,
        regime: MarketRegime,
        typicalSpreadPips: Double = 1.2,
        lotStep: Double = 0.01,
    ): RegimeSizingOutput {
        if (!baseResult.isValid) {
            return RegimeSizingOutput(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        }
        val step = lotStep.takeIf { it > 0.0 } ?: 0.01
        val rawAdj = baseResult.positionSize * regime.sizeMultiplier
        val adjSize = if (instrument.type.startsWith("CRYPTO")) {
            floor(rawAdj * 10_000.0) / 10_000.0
        } else {
            floor(rawAdj / step + 1e-9) * step
        }
        val adjRisk = baseResult.riskAmount * (if (baseResult.positionSize > 0.0) adjSize / baseResult.positionSize else 0.0)
        val recStopPips = baseResult.stopDistancePips * regime.stopWideningMultiplier

        val pipValueForBase = if (baseResult.stopDistancePips > 0.0) {
            baseResult.riskAmount / baseResult.stopDistancePips
        } else 0.0
        val normalSpreadCost = typicalSpreadPips * pipValueForBase
        val stressedSpreadCost = typicalSpreadPips * regime.spreadStressMultiplier * pipValueForBase
        val extraSlippage = (stressedSpreadCost - normalSpreadCost).coerceAtLeast(0.0)
        val erosionR = if (baseResult.riskAmount > 1e-6) extraSlippage / baseResult.riskAmount else 0.0

        return RegimeSizingOutput(
            baseSize = baseResult.positionSize,
            adjustedSize = adjSize,
            adjustedRiskDollars = adjRisk,
            recommendedStopPips = recStopPips,
            normalSpreadCost = normalSpreadCost,
            stressedSpreadCost = stressedSpreadCost,
            slippageErosionR = erosionR,
        )
    }

    fun auditMacroExposure(trades: List<TradeEntity>): CorrelationRadarReport {
        val openTrades = trades.filter { it.closedAtMs == null }
        val activePool = if (openTrades.isNotEmpty()) openTrades else trades.take(12)
        if (activePool.isEmpty()) {
            return CorrelationRadarReport(0, 0, emptyList(), null)
        }

        val bucketMap = linkedMapOf<Pair<String, String>, MutableList<TradeEntity>>()
        activePool.forEach { t ->
            val (factor, dir) = classifyMacroFactor(t.instrument, t.side)
            bucketMap.getOrPut(factor to dir) { mutableListOf() }.add(t)
        }

        val total = activePool.size.toDouble()
        val buckets = bucketMap.entries.map { (key, list) ->
            MacroBucketExposure(
                factorName = key.first,
                directionalBias = key.second,
                tradesCount = list.size,
                openTradesCount = list.count { it.closedAtMs == null },
                sharePct = (list.size / total) * 100.0,
                symbols = list.map { it.instrument }.distinct(),
            )
        }.sortedByDescending { it.tradesCount }

        val top = buckets.firstOrNull()
        val warning = if (top != null && ((top.openTradesCount >= 2) || (top.tradesCount >= 3 && top.sharePct >= 45.0))) {
            String.format(
                Locale.US,
                "Hidden correlation alert: %d trades (%.0f%%) stack '%s (%s)' via %s. Avoid doubling correlated risk.",
                top.tradesCount,
                top.sharePct,
                top.factorName,
                top.directionalBias,
                top.symbols.joinToString(", "),
            )
        } else null

        return CorrelationRadarReport(
            openCount = openTrades.size,
            recentCount = activePool.size,
            buckets = buckets,
            concentrationWarning = warning,
        )
    }

    private fun classifyMacroFactor(symbol: String, side: String): Pair<String, String> {
        val sym = symbol.uppercase()
        val isLong = side.uppercase() == "LONG"
        return when {
            sym.contains("XAU") || sym.contains("XAG") || sym == "GOLD" || sym == "SILVER" ->
                "Safe-Haven Metals" to if (isLong) "Bullish Hedge / Short USD" else "Bearish Hedge / Long USD"
            sym.contains("BTC") || sym.contains("ETH") || sym.contains("SOL") ->
                "Crypto Liquidity Beta" to if (isLong) "Risk-On Long" else "Risk-Off Short"
            sym in listOf("US30", "NAS100", "SPX500", "AAPL", "NVDA", "TSLA", "MSFT", "SPY", "QQQ") ->
                "US Equity Index / Tech Beta" to if (isLong) "Risk-On Long" else "Risk-Off Short"
            sym.endsWith("JPY") ->
                "JPY Carry / Rate Spread" to if (isLong) "Short JPY Carry" else "Long JPY Haven"
            sym.startsWith("USD") ->
                "USD Rate Direction" to if (isLong) "Long USD" else "Short USD"
            sym.endsWith("USD") || sym.endsWith("USDT") ->
                "USD Rate Direction" to if (isLong) "Short USD" else "Long USD"
            else -> "G10 Cross / Idiosyncratic" to if (isLong) "Long $sym" else "Short $sym"
        }
    }
}
