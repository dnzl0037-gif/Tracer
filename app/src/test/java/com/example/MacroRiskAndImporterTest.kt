package com.example

import com.example.data.local.TradeEntity
import com.example.domain.InstrumentPresets
import com.example.domain.MacroRiskEngine
import com.example.domain.MarketRegime
import com.example.domain.MultiFormatTradeImporter
import com.example.domain.PositionSizeCalculator
import com.example.domain.PositionSizeInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MacroRiskAndImporterTest {

    @Test
    fun `real economy audit accounts for fees swaps taxes and T-bill hurdle`() {
        val now = 1_760_000_000_000L
        val trades = listOf(
            TradeEntity(
                id = "t1",
                accountId = "acc_default",
                instrument = "EURUSD",
                side = "LONG",
                entryPrice = 1.0800,
                exitPrice = 1.0900,
                size = 1.0,
                fees = 14.0,
                swap = -6.0,
                pnl = 980.0,
                openedAtMs = now - 3600_000L,
                closedAtMs = now,
                updatedAtMs = now,
            ),
            TradeEntity(
                id = "t2",
                accountId = "acc_default",
                instrument = "GBPUSD",
                side = "LONG",
                entryPrice = 1.2600,
                exitPrice = 1.2650,
                size = 1.0,
                fees = 10.0,
                swap = 0.0,
                pnl = 220.0,
                openedAtMs = now - 1800_000L,
                closedAtMs = now,
                updatedAtMs = now,
            ),
        )

        val audit = MacroRiskEngine.computeRealEconomyAudit(
            trades = trades,
            capitalBase = 10_000.0,
            taxRatePct = 25.0,
            inflationCpiPct = 3.0,
            tBillYieldPct = 4.5,
        )

        assertEquals(30.0, audit.totalFeeAndSwapDrag, 0.01)
        assertEquals(1200.0, audit.preTaxNetPnl, 0.01)
        assertEquals(300.0, audit.estimatedTaxReserve, 0.01)
        assertEquals(900.0, audit.afterTaxNetPnl, 0.01)
        assertEquals(9.0, audit.afterTaxReturnPct, 0.01)
        assertTrue(audit.beatsCashBenchmark)
        assertEquals(6.0, audit.realAlphaAfterInflationAndTaxPct, 0.01)
    }

    @Test
    fun `cpi fomc regime scalar reduces position size and widens stop`() {
        val inst = InstrumentPresets.findBySymbol("EURUSD")
        val base = PositionSizeCalculator.calculate(
            PositionSizeInput(
                balance = 10_000.0,
                accountCurrency = "USD",
                riskPercent = 1.0,
                fixedRiskAmount = null,
                entryPrice = 1.08500,
                stopLossPrice = 1.08300,
                takeProfitPrice = 1.08900,
                instrument = inst,
                quoteToAccountRate = 1.0,
                lotRoundingStep = 0.01,
            )
        )
        assertTrue(base.isValid)

        val scaled = MacroRiskEngine.computeRegimePositionScalar(
            baseResult = base,
            instrument = inst,
            regime = MarketRegime.CPI_FOMC_EVENT_SHOCK,
            typicalSpreadPips = 1.2,
            lotStep = 0.01,
        )

        assertEquals(base.positionSize * 0.40, scaled.adjustedSize, 0.011)
        assertTrue(scaled.recommendedStopPips > base.stopDistancePips)
        assertTrue(scaled.slippageErosionR > 0.0)
    }

    @Test
    fun `macro exposure radar detects correlated USD stacking across pairs`() {
        val now = 1_760_000_000_000L
        val openTrades = listOf(
            TradeEntity("o1", "acc_default", "EURUSD", "LONG", 1.085, size = 1.0, openedAtMs = now, closedAtMs = null, updatedAtMs = now),
            TradeEntity("o2", "acc_default", "GBPUSD", "LONG", 1.265, size = 1.0, openedAtMs = now, closedAtMs = null, updatedAtMs = now),
        )
        val report = MacroRiskEngine.auditMacroExposure(openTrades)
        assertEquals(2, report.openCount)
        assertNotNull(report.concentrationWarning)
        assertTrue(report.concentrationWarning!!.contains("USD"))
    }

    @Test
    fun `multi format importer parses json arrays and pasted execution tickets`() {
        val json = """
            [
              {"symbol": "EURUSD", "side": "LONG", "entryPrice": 1.0850, "exitPrice": 1.0890, "size": 1.0, "pnl": 400.0},
              {"symbol": "XAUUSD", "side": "SELL", "entryPrice": 2360.0, "stopLoss": 2370.0, "size": 0.5}
            ]
        """.trimIndent()
        val jsonPreview = MultiFormatTradeImporter.parseJsonTrades(json, "acc_default", emptyList())
        assertEquals(2, jsonPreview.allParsedTrades.size)
        assertEquals("LONG", jsonPreview.allParsedTrades[0].side)
        assertEquals("SHORT", jsonPreview.allParsedTrades[1].side)

        val pasted = "LONG EURUSD 0.50 @ 1.0850 SL 1.0830 EXIT 1.0890 PNL +200"
        val pastePreview = MultiFormatTradeImporter.parseQuickPasteOrStructured(pasted, "acc_default", emptyList())
        assertEquals(1, pastePreview.allParsedTrades.size)
        assertEquals("EURUSD", pastePreview.allParsedTrades[0].instrument)
        assertEquals(0.5, pastePreview.allParsedTrades[0].size, 0.001)
        assertEquals(200.0, pastePreview.allParsedTrades[0].pnl ?: 0.0, 0.001)
    }
}
