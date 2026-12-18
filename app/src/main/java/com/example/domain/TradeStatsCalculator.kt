package com.example.domain

import com.example.data.local.InstrumentEntity
import com.example.data.local.TradeEntity
import com.example.data.local.TradeLegEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class EquityPoint(
    val index: Int,
    val timestampMs: Long,
    val cumulativeR: Double,
    val cumulativePnl: Double,
    val drawdownR: Double,
    val drawdownPnl: Double,
)

data class GroupStat(
    val label: String,
    val tradesCount: Int,
    val winRatePct: Double,
    val totalR: Double,
    val totalPnl: Double,
    val avgR: Double,
)

data class TradeInsight(
    val id: String,
    val message: String,
    val sampleSize: Int,
    val lessonId: String,
)

data class ComputedStats(
    val closedTradesCount: Int,
    val openTradesCount: Int,
    val rTradesCount: Int,
    val excludedNoStopCount: Int,
    val isLowSample: Boolean,
    val winRatePct: Double,
    val avgWinPnl: Double,
    val avgLossPnl: Double,
    val avgWinR: Double,
    val avgLossR: Double,
    val profitFactor: Double?,
    val expectancyR: Double,
    val totalR: Double,
    val totalPnl: Double,
    val maxDrawdownR: Double,
    val maxDrawdownPnl: Double,
    val currentStreak: Int, // +N wins, -N losses
    val longestLosingStreak: Int,
    val largestLossR: Double,
    val avgRiskR: Double,
    val riskOfRuinPct: Double?,
    val planAdherencePct: Double,
    val followedPlanTotalR: Double,
    val brokePlanTotalR: Double,
    val equityCurve: List<EquityPoint>,
    val byInstrument: List<GroupStat>,
    val byStrategy: List<GroupStat>,
    val bySession: List<GroupStat>,
    val byWeekday: List<GroupStat>,
    val byHour: List<GroupStat>,
    val byMistake: List<GroupStat>,
    val byEmotion: List<GroupStat>,
    val insights: List<TradeInsight>,
)

object TradeStatsCalculator {

    fun computeTradeMetrics(
        trade: TradeEntity,
        legs: List<TradeLegEntity>,
        instrument: InstrumentEntity,
        conversionRate: Double = 1.0,
    ): TradeEntity {
        val entries = legs.filter { it.type == "ENTRY" }
        val exits = legs.filter { it.type == "EXIT" }

        val entryQty = if (entries.isNotEmpty()) entries.sumOf { it.size } else trade.size
        val avgEntry = if (entries.isNotEmpty() && entryQty > 0.0) {
            entries.sumOf { it.price * it.size } / entryQty
        } else {
            trade.entryPrice
        }

        val exitQty = exits.sumOf { it.size }
        val avgExit = if (exits.isNotEmpty() && exitQty > 0.0) {
            exits.sumOf { it.price * it.size } / exitQty
        } else {
            trade.exitPrice
        }

        val effectiveClosedAt = if (exits.isNotEmpty() && exitQty >= entryQty - 1e-6) {
            trade.closedAtMs ?: exits.maxOf { it.timestampMs }
        } else {
            trade.closedAtMs
        }

        if (avgExit == null || effectiveClosedAt == null) {
            return trade.copy(
                entryPrice = avgEntry,
                size = entryQty,
                exitPrice = avgExit,
                pnl = null,
                rMultiple = null,
            )
        }

        val direction = if (trade.side == "SHORT") -1.0 else 1.0
        val closedSize = if (exits.isNotEmpty()) min(entryQty, exitQty) else entryQty
        val grossPnl = (avgExit - avgEntry) * direction * closedSize * instrument.contractSize * conversionRate
        val netPnl = grossPnl - trade.fees + trade.swap

        val stop = trade.stopLoss
        val rMultiple = if (stop != null && stop > 0.0 && abs(avgEntry - stop) > 1e-12 && entryQty > 0.0) {
            val initialRisk = abs(avgEntry - stop) * entryQty * instrument.contractSize * conversionRate
            if (initialRisk > 1e-12) netPnl / initialRisk else null
        } else {
            null
        }

        return trade.copy(
            entryPrice = avgEntry,
            exitPrice = avgExit,
            size = entryQty,
            closedAtMs = effectiveClosedAt,
            pnl = netPnl,
            rMultiple = rMultiple,
        )
    }

    fun computeStats(
        trades: List<TradeEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        asiaHours: IntRange = 0..7,
        londonHours: IntRange = 8..15,
    ): ComputedStats {
        val openTrades = trades.filter { it.closedAtMs == null }
        val closedTrades = trades
            .filter { it.closedAtMs != null && it.pnl != null }
            .sortedBy { it.closedAtMs!! }

        if (closedTrades.isEmpty()) {
            return ComputedStats(
                closedTradesCount = 0,
                openTradesCount = openTrades.size,
                rTradesCount = 0,
                excludedNoStopCount = 0,
                isLowSample = true,
                winRatePct = 0.0,
                avgWinPnl = 0.0,
                avgLossPnl = 0.0,
                avgWinR = 0.0,
                avgLossR = 0.0,
                profitFactor = null,
                expectancyR = 0.0,
                totalR = 0.0,
                totalPnl = 0.0,
                maxDrawdownR = 0.0,
                maxDrawdownPnl = 0.0,
                currentStreak = 0,
                longestLosingStreak = 0,
                largestLossR = 0.0,
                avgRiskR = 0.0,
                riskOfRuinPct = null,
                planAdherencePct = 0.0,
                followedPlanTotalR = 0.0,
                brokePlanTotalR = 0.0,
                equityCurve = emptyList(),
                byInstrument = emptyList(),
                byStrategy = emptyList(),
                bySession = emptyList(),
                byWeekday = emptyList(),
                byHour = emptyList(),
                byMistake = emptyList(),
                byEmotion = emptyList(),
                insights = emptyList(),
            )
        }

        val wins = closedTrades.filter { (it.pnl ?: 0.0) > 0.0 }
        val losses = closedTrades.filter { (it.pnl ?: 0.0) < 0.0 }
        val winRate = wins.size.toDouble() / closedTrades.size
        val lossRate = 1.0 - winRate

        val grossProfit = wins.sumOf { it.pnl ?: 0.0 }
        val grossLoss = losses.sumOf { abs(it.pnl ?: 0.0) }
        val profitFactor = if (grossLoss > 1e-9) grossProfit / grossLoss else null

        val avgWinPnl = if (wins.isNotEmpty()) grossProfit / wins.size else 0.0
        val avgLossPnl = if (losses.isNotEmpty()) grossLoss / losses.size else 0.0
        val totalPnl = closedTrades.sumOf { it.pnl ?: 0.0 }

        val rTrades = closedTrades.filter { it.rMultiple != null }
        val excludedNoStop = closedTrades.size - rTrades.size
        val rWins = rTrades.filter { (it.rMultiple ?: 0.0) > 0.0 }
        val rLosses = rTrades.filter { (it.rMultiple ?: 0.0) < 0.0 }
        val rWinRate = if (rTrades.isNotEmpty()) rWins.size.toDouble() / rTrades.size else 0.0
        val rLossRate = if (rTrades.isNotEmpty()) 1.0 - rWinRate else 0.0
        val avgWinR = if (rWins.isNotEmpty()) rWins.sumOf { it.rMultiple!! } / rWins.size else 0.0
        val avgLossR = if (rLosses.isNotEmpty()) rLosses.sumOf { abs(it.rMultiple!!) } / rLosses.size else 0.0
        val expectancyR = (rWinRate * avgWinR) - (rLossRate * avgLossR)
        val totalR = rTrades.sumOf { it.rMultiple ?: 0.0 }
        val largestLossR = rLosses.minOfOrNull { it.rMultiple ?: 0.0 } ?: 0.0
        val avgRiskR = if (rLosses.isNotEmpty()) avgLossR else if (rTrades.isNotEmpty()) 1.0 else 0.0

        // Equity curve & max drawdown
        var cumR = 0.0
        var cumPnl = 0.0
        var peakR = 0.0
        var peakPnl = 0.0
        var maxDdR = 0.0
        var maxDdPnl = 0.0
        val curve = ArrayList<EquityPoint>(closedTrades.size)

        closedTrades.forEachIndexed { idx, t ->
            cumR += t.rMultiple ?: 0.0
            cumPnl += t.pnl ?: 0.0
            peakR = max(peakR, cumR)
            peakPnl = max(peakPnl, cumPnl)
            val ddR = peakR - cumR
            val ddPnl = peakPnl - cumPnl
            maxDdR = max(maxDdR, ddR)
            maxDdPnl = max(maxDdPnl, ddPnl)
            curve.add(
                EquityPoint(
                    index = idx,
                    timestampMs = t.closedAtMs ?: t.openedAtMs,
                    cumulativeR = cumR,
                    cumulativePnl = cumPnl,
                    drawdownR = ddR,
                    drawdownPnl = ddPnl,
                )
            )
        }

        // Streaks
        var currentStreak = 0
        for (t in closedTrades.asReversed()) {
            val p = t.pnl ?: 0.0
            if (p > 0.0) {
                if (currentStreak >= 0) currentStreak++ else break
            } else if (p < 0.0) {
                if (currentStreak <= 0) currentStreak-- else break
            }
        }
        var longestLosing = 0
        var runningLoss = 0
        for (t in closedTrades) {
            if ((t.pnl ?: 0.0) < 0.0) {
                runningLoss++
                longestLosing = max(longestLosing, runningLoss)
            } else if ((t.pnl ?: 0.0) > 0.0) {
                runningLoss = 0
            }
        }

        // Risk of ruin estimate (20R drawdown ruin barrier with fixed 1R risk)
        val riskOfRuin = if (rTrades.size >= 10 && avgWinR > 0 && avgLossR > 0) {
            val edge = expectancyR / avgWinR
            if (edge <= 0.0) 100.0
            else {
                val base = ((1.0 - edge) / (1.0 + edge)).coerceIn(0.0, 1.0)
                (base.pow(20.0) * 100.0).coerceIn(0.0, 100.0)
            }
        } else null

        val followedCount = closedTrades.count { it.followedPlan }
        val planAdherence = (followedCount.toDouble() / closedTrades.size) * 100.0
        val followedPlanR = closedTrades.filter { it.followedPlan }.sumOf { it.rMultiple ?: 0.0 }
        val brokePlanR = closedTrades.filter { !it.followedPlan }.sumOf { it.rMultiple ?: 0.0 }

        fun groupStats(groups: Map<String, List<TradeEntity>>): List<GroupStat> {
            return groups.entries.map { (label, list) ->
                val w = list.count { (it.pnl ?: 0.0) > 0.0 }
                val sumR = list.sumOf { it.rMultiple ?: 0.0 }
                val sumPnl = list.sumOf { it.pnl ?: 0.0 }
                val rCount = list.count { it.rMultiple != null }.coerceAtLeast(1)
                GroupStat(
                    label = label,
                    tradesCount = list.size,
                    winRatePct = (w.toDouble() / list.size) * 100.0,
                    totalR = sumR,
                    totalPnl = sumPnl,
                    avgR = sumR / rCount,
                )
            }.sortedByDescending { it.totalR }
        }

        val byInstrument = groupStats(closedTrades.groupBy { it.instrument })
        val byStrategy = groupStats(closedTrades.groupBy { it.strategy?.ifBlank { "Untagged" } ?: "Untagged" })
        val bySession = groupStats(closedTrades.groupBy {
            val hour = Instant.ofEpochMilli(it.openedAtMs).atZone(zoneId).hour
            when (hour) {
                in asiaHours -> "Asia"
                in londonHours -> "London"
                else -> "New York"
            }
        })
        val byWeekday = groupStats(closedTrades.groupBy {
            Instant.ofEpochMilli(it.openedAtMs).atZone(zoneId).dayOfWeek
                .getDisplayName(TextStyle.SHORT, Locale.US)
        })
        val byHour = groupStats(closedTrades.groupBy {
            val hour = Instant.ofEpochMilli(it.openedAtMs).atZone(zoneId).hour
            String.format(Locale.US, "%02d:00", hour)
        }).sortedBy { it.label }

        val mistakeMap = mutableMapOf<String, MutableList<TradeEntity>>()
        closedTrades.forEach { t ->
            t.mistakeTagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                mistakeMap.getOrPut(tag) { mutableListOf() }.add(t)
            }
        }
        val byMistake = groupStats(mistakeMap)
        val byEmotion = groupStats(closedTrades.groupBy { "Rating ${it.emotion}/5" })

        val insights = generateInsights(closedTrades, byMistake, bySession, byInstrument)

        return ComputedStats(
            closedTradesCount = closedTrades.size,
            openTradesCount = openTrades.size,
            rTradesCount = rTrades.size,
            excludedNoStopCount = excludedNoStop,
            isLowSample = closedTrades.size < 30,
            winRatePct = winRate * 100.0,
            avgWinPnl = avgWinPnl,
            avgLossPnl = avgLossPnl,
            avgWinR = avgWinR,
            avgLossR = avgLossR,
            profitFactor = profitFactor,
            expectancyR = expectancyR,
            totalR = totalR,
            totalPnl = totalPnl,
            maxDrawdownR = maxDdR,
            maxDrawdownPnl = maxDdPnl,
            currentStreak = currentStreak,
            longestLosingStreak = longestLosing,
            largestLossR = largestLossR,
            avgRiskR = avgRiskR,
            riskOfRuinPct = riskOfRuin,
            planAdherencePct = planAdherence,
            followedPlanTotalR = followedPlanR,
            brokePlanTotalR = brokePlanR,
            equityCurve = curve,
            byInstrument = byInstrument,
            byStrategy = byStrategy,
            bySession = bySession,
            byWeekday = byWeekday,
            byHour = byHour,
            byMistake = byMistake,
            byEmotion = byEmotion,
            insights = insights,
        )
    }

    private fun generateInsights(
        closedTrades: List<TradeEntity>,
        byMistake: List<GroupStat>,
        bySession: List<GroupStat>,
        byInstrument: List<GroupStat>,
    ): List<TradeInsight> {
        // Section 12.5: Show an insight only if its group has at least 15 trades; neutral factual observations only.
        val result = mutableListOf<TradeInsight>()

        val offPlan = closedTrades.filter { !it.followedPlan }
        if (offPlan.size >= 15) {
            val avgR = offPlan.mapNotNull { it.rMultiple }.average().takeIf { !it.isNaN() } ?: 0.0
            result.add(
                TradeInsight(
                    id = "insight_off_plan",
                    message = String.format(Locale.US, "Off-plan trades averaged %+.2fR (%d trades).", avgR, offPlan.size),
                    sampleSize = offPlan.size,
                    lessonId = "journaling_honest_stats",
                )
            )
        }

        byMistake.firstOrNull { it.tradesCount >= 15 }?.let { mistake ->
            result.add(
                TradeInsight(
                    id = "insight_mistake_${mistake.label}",
                    message = String.format(Locale.US, "Trades tagged '%s' averaged %+.2fR (%d trades).", mistake.label, mistake.avgR, mistake.tradesCount),
                    sampleSize = mistake.tradesCount,
                    lessonId = "risk_moving_stops",
                )
            )
        }

        // Results after two consecutive losses
        val afterTwoLosses = mutableListOf<TradeEntity>()
        for (i in 2 until closedTrades.size) {
            if ((closedTrades[i - 1].pnl ?: 0.0) < 0.0 && (closedTrades[i - 2].pnl ?: 0.0) < 0.0) {
                afterTwoLosses.add(closedTrades[i])
            }
        }
        if (afterTwoLosses.size >= 15) {
            val wr = (afterTwoLosses.count { (it.pnl ?: 0.0) > 0.0 }.toDouble() / afterTwoLosses.size) * 100.0
            result.add(
                TradeInsight(
                    id = "insight_after_2_losses",
                    message = String.format(Locale.US, "Results after two consecutive losses: %.0f%% win rate (%d trades).", wr, afterTwoLosses.size),
                    sampleSize = afterTwoLosses.size,
                    lessonId = "psych_revenge_trading",
                )
            )
        }

        bySession.firstOrNull { it.tradesCount >= 15 }?.let { sess ->
            result.add(
                TradeInsight(
                    id = "insight_session_${sess.label}",
                    message = String.format(Locale.US, "%s session trades totaled %+.2fR at %.0f%% win rate (%d trades).", sess.label, sess.totalR, sess.winRatePct, sess.tradesCount),
                    sampleSize = sess.tradesCount,
                    lessonId = "foundations_sessions",
                )
            )
        }

        byInstrument.firstOrNull { it.tradesCount >= 15 }?.let { inst ->
            result.add(
                TradeInsight(
                    id = "insight_inst_${inst.label}",
                    message = String.format(Locale.US, "%s accounted for %+.2fR across %d closed trades.", inst.label, inst.totalR, inst.tradesCount),
                    sampleSize = inst.tradesCount,
                    lessonId = "journaling_sample_size",
                )
            )
        }

        return result
    }
}
