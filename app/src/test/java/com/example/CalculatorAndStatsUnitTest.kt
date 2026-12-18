package com.example

import com.example.data.local.TradeEntity
import com.example.data.local.TradeLegEntity
import com.example.domain.CsvImporter
import com.example.domain.InstrumentPresets
import com.example.domain.PositionSizeCalculator
import com.example.domain.PositionSizeInput
import com.example.domain.TradeStatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorAndStatsUnitTest {

    @Test
    fun `position size calculator - EURUSD 1 pct risk`() {
        val eurusd = InstrumentPresets.findBySymbol("EURUSD")
        val res = PositionSizeCalculator.calculate(
            PositionSizeInput(
                balance = 10_000.0,
                accountCurrency = "USD",
                riskPercent = 1.0,
                entryPrice = 1.08500,
                stopLossPrice = 1.08300,
                takeProfitPrice = 1.08900,
                instrument = eurusd,
                quoteToAccountRate = 1.0,
                lotRoundingStep = 0.01,
            )
        )
        assertTrue(res.isValid)
        assertEquals(0.50, res.positionSize, 1e-6)
        assertEquals(100.0, res.riskAmount, 0.05)
        assertEquals(20.0, res.stopDistancePips, 0.05)
        assertEquals(2.0, res.riskRewardRatio!!, 0.01)
    }

    @Test
    fun `position size calculator - USDJPY quote conversion & pip decimals`() {
        val usdjpy = InstrumentPresets.findBySymbol("USDJPY")
        val convRate = PositionSizeCalculator.defaultConversionRate("USD", "JPY", 150.0)
        val res = PositionSizeCalculator.calculate(
            PositionSizeInput(
                balance = 10_000.0,
                accountCurrency = "USD",
                riskPercent = 1.0,
                entryPrice = 150.000,
                stopLossPrice = 149.500,
                instrument = usdjpy,
                quoteToAccountRate = convRate,
                lotRoundingStep = 0.01,
            )
        )
        assertTrue(res.isValid)
        assertTrue(res.needsConversionRate)
        assertEquals(0.30, res.positionSize, 0.01)
        assertEquals(50.0, res.stopDistancePips, 0.05)
    }

    @Test
    fun `position size calculator - XAUUSD US30 BTCUSDT AAPL`() {
        val xau = InstrumentPresets.findBySymbol("XAUUSD")
        val resXau = PositionSizeCalculator.calculate(
            PositionSizeInput(10_000.0, "USD", fixedRiskAmount = 100.0, entryPrice = 2350.0, stopLossPrice = 2345.0, instrument = xau)
        )
        assertEquals(0.20, resXau.positionSize, 1e-6)

        val us30 = InstrumentPresets.findBySymbol("US30")
        val resUs30 = PositionSizeCalculator.calculate(
            PositionSizeInput(10_000.0, "USD", fixedRiskAmount = 100.0, entryPrice = 39250.0, stopLossPrice = 39200.0, instrument = us30)
        )
        assertEquals(2.0, resUs30.positionSize, 1e-6)

        val btc = InstrumentPresets.findBySymbol("BTCUSDT")
        val resBtc = PositionSizeCalculator.calculate(
            PositionSizeInput(10_000.0, "USD", fixedRiskAmount = 100.0, entryPrice = 65000.0, stopLossPrice = 64500.0, instrument = btc)
        )
        assertEquals(0.2, resBtc.positionSize, 1e-4)

        val aapl = InstrumentPresets.findBySymbol("AAPL")
        val resAapl = PositionSizeCalculator.calculate(
            PositionSizeInput(10_000.0, "USD", fixedRiskAmount = 100.0, entryPrice = 185.0, stopLossPrice = 182.5, instrument = aapl)
        )
        assertEquals(40.0, resAapl.positionSize, 1e-6)
    }

    @Test
    fun `position size calculator rejects zero stop distance`() {
        val eurusd = InstrumentPresets.findBySymbol("EURUSD")
        val res = PositionSizeCalculator.calculate(
            PositionSizeInput(10_000.0, "USD", riskPercent = 1.0, entryPrice = 1.0850, stopLossPrice = 1.0850, instrument = eurusd)
        )
        assertFalse(res.isValid)
        assertNotNull(res.validationMessage)
    }

    @Test
    fun `teaching tools math accuracy`() {
        assertEquals(100.0, PositionSizeCalculator.drawdownRecoveryPercent(50.0), 0.1)
        assertEquals(25.0, PositionSizeCalculator.drawdownRecoveryPercent(20.0), 0.1)
        assertEquals(33.33, PositionSizeCalculator.breakEvenWinRatePercent(2.0), 0.1)
        val margin = PositionSizeCalculator.calculateMargin(10_000.0, 100_000.0, 1.0, 20.0)
        assertEquals(5_000.0, margin.requiredMargin, 0.1)
        assertEquals(5_000.0, margin.freeMargin, 0.1)
        val streakProb = PositionSizeCalculator.simulateLosingStreakProbability(50.0, 100, 5)
        assertTrue(streakProb in 50.0..99.9)
    }

    @Test
    fun `trade stats excludes missing stop loss from R while keeping P&L`() {
        val withStopWin = TradeEntity(
            id = "t1", accountId = "acc", instrument = "EURUSD", side = "LONG",
            entryPrice = 1.0800, exitPrice = 1.0840, stopLoss = 1.0780, size = 0.5,
            rMultiple = 2.0, pnl = 200.0, openedAtMs = 1000L, closedAtMs = 2000L,
        )
        val withoutStopWin = TradeEntity(
            id = "t2", accountId = "acc", instrument = "EURUSD", side = "LONG",
            entryPrice = 1.0800, exitPrice = 1.0820, stopLoss = null, size = 0.5,
            rMultiple = null, pnl = 100.0, openedAtMs = 3000L, closedAtMs = 4000L,
        )
        val withStopLoss = TradeEntity(
            id = "t3", accountId = "acc", instrument = "EURUSD", side = "LONG",
            entryPrice = 1.0800, exitPrice = 1.0780, stopLoss = 1.0780, size = 0.5,
            rMultiple = -1.0, pnl = -100.0, openedAtMs = 5000L, closedAtMs = 6000L,
        )

        val stats = TradeStatsCalculator.computeStats(listOf(withStopWin, withoutStopWin, withStopLoss))
        assertEquals(3, stats.closedTradesCount)
        assertEquals(2, stats.rTradesCount)
        assertEquals(1, stats.excludedNoStopCount)
        assertTrue(stats.isLowSample)
        assertEquals(200.0, stats.totalPnl, 0.01)
        assertEquals(1.0, stats.totalR, 0.01)
        assertEquals(3.0, stats.profitFactor!!, 0.01)
        assertEquals(-1, stats.currentStreak)
        assertTrue(stats.insights.isEmpty()) // < 15 threshold enforced
    }

    @Test
    fun `partial close weighted exit legs compute blended net P&L and R`() {
        val eurusd = InstrumentPresets.findBySymbol("EURUSD")
        val trade = TradeEntity(
            id = "p1", accountId = "acc", instrument = "EURUSD", side = "LONG",
            entryPrice = 1.0800, stopLoss = 1.0780, size = 1.0, fees = 7.0, openedAtMs = 1000L,
        )
        val legs = listOf(
            TradeLegEntity("l1", "p1", "ENTRY", 1.0800, 1.0, 1000L),
            TradeLegEntity("l2", "p1", "EXIT", 1.0820, 0.5, 2000L),
            TradeLegEntity("l3", "p1", "EXIT", 1.0840, 0.5, 3000L),
        )
        val computed = TradeStatsCalculator.computeTradeMetrics(trade, legs, eurusd, 1.0)
        assertNotNull(computed.closedAtMs)
        assertEquals(1.0830, computed.exitPrice!!, 1e-6)
        assertEquals(293.0, computed.pnl!!, 0.01) // +300 gross - 7 fee
        assertEquals(293.0 / 200.0, computed.rMultiple!!, 0.01)
    }

    @Test
    fun `csv importer parses semicolon comma-decimal CSV and skips duplicates`() {
        val csv = """
            Time;Symbol;Type;Volume;Price;Close Price;Commission;Profit
            2026.12.10 09:30:00;EURUSD;BUY;0,50;1,08500;1,08700;-3,50;96,50
            2026.12.10 11:00:00;BADROW;BUY;0;0;;0;0
        """.trimIndent()

        val first = CsvImporter.parse(csv, "acc_default", emptyList(), brokerOffsetHours = 2.0)
        assertTrue(first.detectedDecimalComma)
        assertEquals(';', first.detectedDelimiter)
        assertEquals(1, first.allParsedTrades.size)
        assertEquals(1, first.badRowsCount)
        assertEquals("LONG", first.allParsedTrades.first().side)

        val second = CsvImporter.parse(csv, "acc_default", first.allParsedTrades, brokerOffsetHours = 2.0)
        assertEquals(0, second.allParsedTrades.size)
        assertEquals(1, second.duplicatesSkipped)
    }
}
