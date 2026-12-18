package com.example.domain

import com.example.data.local.DailyReviewEntity
import com.example.data.local.TradeEntity
import com.example.data.local.TradeLegEntity
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.abs

object SampleDataGenerator {

    fun generateSampleTrades(accountId: String, nowMs: Long = System.currentTimeMillis()): Pair<List<TradeEntity>, List<TradeLegEntity>> {
        val instruments = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "AAPL")
        val strategies = listOf("London Breakout", "Trend Pullback", "Range Fade", "Opening Range")
        val mistakes = listOf("", "", "", "Moved Stop", "FOMO Entry", "Early Exit", "Off Plan", "")

        // Deterministic realistic 60-trade equity profile (mix of winners, losers, partial closes, and 2 open trades)
        val rPattern = listOf(
            1.8, -1.0, 2.4, -1.0, -1.0, 1.5, 2.1, -0.8, -1.0, 3.0,
            -1.0, 1.2, -1.4, 2.6, -1.0, 1.9, -1.0, -1.0, 2.2, 1.4,
            -1.0, -1.0, -1.2, 2.8, 1.6, -1.0, 1.1, -1.0, 2.3, -0.9,
            1.7, -1.0, 2.5, -1.0, 1.3, -1.5, -1.0, 2.0, 1.8, -1.0,
            -1.0, 2.9, 1.4, -1.0, -1.0, 2.2, -1.0, 1.6, -0.7, 2.4,
            -1.0, 1.5, -1.0, 2.1, 1.3, -1.0, 2.7, -1.0,
        )

        val trades = mutableListOf<TradeEntity>()
        val legs = mutableListOf<TradeLegEntity>()
        val dayMs = 86_400_000L

        rPattern.forEachIndexed { idx, targetR ->
            val instSymbol = instruments[idx % instruments.size]
            val preset = InstrumentPresets.findBySymbol(instSymbol)
            val side = if (idx % 3 == 0) "SHORT" else "LONG"
            val daysAgo = (60 - idx).coerceAtLeast(0)
            val hourOffset = listOf(8, 9, 13, 14, 15, 2, 19)[idx % 7]
            val openedAt = nowMs - (daysAgo * dayMs) - ((24 - hourOffset) * 3_600_000L)
            val closedAt = openedAt + (2_400_000L * ((idx % 4) + 1))

            val baseEntry = when (instSymbol) {
                "EURUSD" -> 1.0840 + (idx % 5) * 0.0012
                "GBPUSD" -> 1.2650 + (idx % 4) * 0.0015
                "USDJPY" -> 149.20 + (idx % 5) * 0.25
                "XAUUSD" -> 2345.00 + (idx % 6) * 4.50
                "US30" -> 39250.0 + (idx % 5) * 40.0
                "BTCUSDT" -> 64500.0 + (idx % 7) * 320.0
                else -> 185.0 + (idx % 6) * 2.1
            }
            val stopDist = when (instSymbol) {
                "EURUSD", "GBPUSD" -> 0.0020
                "USDJPY" -> 0.25
                "XAUUSD" -> 5.0
                "US30" -> 50.0
                "BTCUSDT" -> 450.0
                else -> 2.50
            }
            val dir = if (side == "LONG") 1.0 else -1.0
            val stopPrice = baseEntry - dir * stopDist
            val tpPrice = baseEntry + dir * stopDist * 2.2
            val size = when (instSymbol) {
                "EURUSD", "GBPUSD", "USDJPY" -> 0.50
                "XAUUSD" -> 0.20
                "US30" -> 2.0
                "BTCUSDT" -> 0.22
                else -> 40.0
            }
            val convRate = PositionSizeCalculator.defaultConversionRate("USD", preset.quoteCurrency, baseEntry)
            val riskDollars = stopDist * size * preset.contractSize * convRate
            val fee = preset.defaultCommission * size
            val grossPnlNeeded = targetR * riskDollars + fee
            val priceMove = grossPnlNeeded / (size * preset.contractSize * convRate)
            val exitPrice = baseEntry + dir * priceMove
            val actualPnl = (exitPrice - baseEntry) * dir * size * preset.contractSize * convRate - fee
            val actualR = actualPnl / riskDollars

            val mistake = if (targetR < -1.05) "Moved Stop" else mistakes[idx % mistakes.size]
            val followedPlan = mistake.isEmpty()
            val id = "demo_trade_${idx + 1}"

            trades.add(
                TradeEntity(
                    id = id,
                    accountId = accountId,
                    instrument = instSymbol,
                    side = side,
                    entryPrice = baseEntry,
                    exitPrice = exitPrice,
                    stopLoss = stopPrice,
                    takeProfit = tpPrice,
                    size = size,
                    fees = fee,
                    swap = 0.0,
                    strategy = strategies[idx % strategies.size],
                    mistakeTagsCsv = mistake,
                    setupTagsCsv = "Break & Retest",
                    emotion = if (followedPlan) 4 else 2,
                    confidence = if (followedPlan) 4 else 3,
                    followedPlan = followedPlan,
                    checklistScore = if (followedPlan) 100 else 60,
                    notes = if (followedPlan) "Demo trade: executed planned setup within risk limits." else "Demo trade: rule deviation logged for review.",
                    rMultiple = actualR,
                    pnl = actualPnl,
                    openedAtMs = openedAt,
                    closedAtMs = closedAt,
                    updatedAtMs = closedAt,
                    demo = true,
                )
            )
            legs.add(TradeLegEntity("${id}_e1", id, "ENTRY", baseEntry, size, openedAt))
            if (idx % 5 == 0) {
                legs.add(TradeLegEntity("${id}_x1", id, "EXIT", exitPrice, size * 0.5, closedAt - 600_000L))
                legs.add(TradeLegEntity("${id}_x2", id, "EXIT", exitPrice, size * 0.5, closedAt))
            } else {
                legs.add(TradeLegEntity("${id}_x1", id, "EXIT", exitPrice, size, closedAt))
            }
        }

        // Add 2 realistic open demo trades (total 60 demo trades)
        listOf("EURUSD" to 1.0865, "BTCUSDT" to 65400.0).forEachIndexed { oIdx, (sym, entry) ->
            val preset = InstrumentPresets.findBySymbol(sym)
            val stop = if (sym == "EURUSD") 1.0845 else 64900.0
            val tp = if (sym == "EURUSD") 1.0910 else 66600.0
            val size = if (sym == "EURUSD") 0.5 else 0.2
            val id = "demo_trade_${59 + oIdx}"
            val openedAt = nowMs - (oIdx + 1) * 3_600_000L
            trades.add(
                TradeEntity(
                    id = id,
                    accountId = accountId,
                    instrument = sym,
                    side = "LONG",
                    entryPrice = entry,
                    stopLoss = stop,
                    takeProfit = tp,
                    size = size,
                    fees = preset.defaultCommission * size,
                    strategy = strategies[oIdx],
                    setupTagsCsv = "Liquidity Sweep",
                    emotion = 4,
                    confidence = 4,
                    followedPlan = true,
                    checklistScore = 100,
                    notes = "Demo open position.",
                    openedAtMs = openedAt,
                    updatedAtMs = openedAt,
                    demo = true,
                )
            )
            legs.add(TradeLegEntity("${id}_e1", id, "ENTRY", entry, size, openedAt))
        }

        return trades to legs
    }

    fun generateSampleReviews(nowMs: Long = System.currentTimeMillis()): List<DailyReviewEntity> {
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC)
        return (0..2).map { offset ->
            val ts = nowMs - offset * 86_400_000L
            val dateKey = fmt.format(Instant.ofEpochMilli(ts))
            DailyReviewEntity(
                id = "demo_rev_${UUID.nameUUIDFromBytes(dateKey.toByteArray())}",
                dateKey = dateKey,
                followedPlan = offset != 1,
                biggestMistake = if (offset == 1) "Entered slightly early before candle close" else "None",
                tomorrowNote = "Wait for session open confirmation and stick to 1% risk.",
                promptId = "prompt_0${offset + 1}",
                promptAnswer = "Demo review reflection entry.",
                createdAtMs = ts,
                updatedAtMs = ts,
            )
        }
    }
}
