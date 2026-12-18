package com.example.domain

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.core.AppConfig
import com.example.data.local.AccountEntity
import com.example.data.local.DailyReviewEntity
import com.example.data.local.SettingEntity
import com.example.data.local.TradeEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ExportEngine {

    fun exportTradesCsv(trades: List<TradeEntity>, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(zoneId)
        val sb = StringBuilder()
        sb.appendLine("id,account_id,instrument,side,entry_price,exit_price,stop_loss,take_profit,size,fees,swap,r_multiple,pnl,strategy,mistakes,followed_plan,emotion,confidence,opened_at,closed_at,notes")
        trades.forEach { t ->
            val opened = fmt.format(Instant.ofEpochMilli(t.openedAtMs))
            val closed = t.closedAtMs?.let { fmt.format(Instant.ofEpochMilli(it)) } ?: ""
            val safeNotes = t.notes.replace("\"", "\"\"")
            sb.appendLine(
                listOf(
                    t.id,
                    t.accountId,
                    t.instrument,
                    t.side,
                    t.entryPrice,
                    t.exitPrice ?: "",
                    t.stopLoss ?: "",
                    t.takeProfit ?: "",
                    t.size,
                    t.fees,
                    t.swap,
                    t.rMultiple ?: "",
                    t.pnl ?: "",
                    "\"${(t.strategy ?: "").replace("\"", "\"\"")}\"",
                    "\"${t.mistakeTagsCsv.replace("\"", "\"\"")}\"",
                    t.followedPlan,
                    t.emotion,
                    t.confidence,
                    opened,
                    closed,
                    "\"$safeNotes\"",
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun exportFullJson(
        accounts: List<AccountEntity>,
        trades: List<TradeEntity>,
        reviews: List<DailyReviewEntity>,
        settings: List<SettingEntity>,
    ): String {
        val root = JSONObject()
        root.put("app", AppConfig.APP_NAME)
        root.put("version", AppConfig.APP_VERSION)
        root.put("exportedAtMs", System.currentTimeMillis())

        val accArr = JSONArray()
        accounts.forEach { a ->
            accArr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("type", a.type)
                    put("currency", a.currency)
                    put("startingBalance", a.startingBalance)
                    put("colorHex", a.colorHex)
                    put("archived", a.archived)
                }
            )
        }
        root.put("accounts", accArr)

        val tradeArr = JSONArray()
        trades.forEach { t ->
            tradeArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("accountId", t.accountId)
                    put("instrument", t.instrument)
                    put("side", t.side)
                    put("entryPrice", t.entryPrice)
                    put("exitPrice", t.exitPrice)
                    put("stopLoss", t.stopLoss)
                    put("takeProfit", t.takeProfit)
                    put("size", t.size)
                    put("fees", t.fees)
                    put("swap", t.swap)
                    put("strategy", t.strategy)
                    put("mistakeTagsCsv", t.mistakeTagsCsv)
                    put("setupTagsCsv", t.setupTagsCsv)
                    put("emotion", t.emotion)
                    put("confidence", t.confidence)
                    put("followedPlan", t.followedPlan)
                    put("checklistScore", t.checklistScore)
                    put("notes", t.notes)
                    put("rMultiple", t.rMultiple)
                    put("pnl", t.pnl)
                    put("openedAtMs", t.openedAtMs)
                    put("closedAtMs", t.closedAtMs)
                    put("demo", t.demo)
                }
            )
        }
        root.put("trades", tradeArr)

        val revArr = JSONArray()
        reviews.forEach { r ->
            revArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("dateKey", r.dateKey)
                    put("followedPlan", r.followedPlan)
                    put("biggestMistake", r.biggestMistake)
                    put("tomorrowNote", r.tomorrowNote)
                    put("promptId", r.promptId)
                    put("promptAnswer", r.promptAnswer)
                }
            )
        }
        root.put("dailyReviews", revArr)

        val setObj = JSONObject()
        settings.forEach { s -> setObj.put(s.key, s.value) }
        root.put("settings", setObj)

        return root.toString(2)
    }

    fun writeMonthlyPdfReport(
        outputStream: OutputStream,
        traderName: String,
        periodLabel: String,
        stats: ComputedStats,
        trades: List<TradeEntity>,
        includeBalances: Boolean,
        note: String = "",
        capitalBase: Double = 10_000.0,
        currencySymbol: String = "$",
        onProgress: (String) -> Unit = {},
    ) {
        onProgress("Computing macro audit")
        val economyAudit = MacroRiskEngine.computeRealEconomyAudit(trades, capitalBase)
        val correlation = MacroRiskEngine.auditMacroExposure(trades)
        val doc = PdfDocument()

        val headerBgPaint = Paint().apply { color = Color.rgb(15, 23, 42) }
        val cardBgPaint = Paint().apply { color = Color.rgb(248, 250, 252) }
        val borderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val titlePaint = Paint().apply {
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = Color.WHITE
            isAntiAlias = true
        }
        val subHeaderPaint = Paint().apply {
            textSize = 10f
            color = Color.rgb(148, 163, 184)
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = Color.rgb(30, 41, 59)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            textSize = 10.5f
            color = Color.rgb(15, 23, 42)
            isAntiAlias = true
        }
        val monoPaint = Paint().apply {
            textSize = 10f
            typeface = Typeface.MONOSPACE
            color = Color.rgb(15, 23, 42)
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            textSize = 9.5f
            color = Color.rgb(71, 85, 105)
            isAntiAlias = true
        }

        // PAGE 1: Executive Tear-Sheet + Equity Curve + Macro Audit
        onProgress("Building tear-sheet")
        val page1Info = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page1 = doc.startPage(page1Info)
        val c1 = page1.canvas

        c1.drawRect(0f, 0f, 595f, 82f, headerBgPaint)
        c1.drawText("${AppConfig.APP_NAME.uppercase(Locale.US)} INSTITUTIONAL TEAR-SHEET", 36f, 36f, titlePaint)
        val generatedStr = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault()).format(Instant.now())
        c1.drawText(
            "Trader: ${traderName.ifBlank { "Portfolio Desk" }}  |  Period: $periodLabel  |  Generated: $generatedStr",
            36f,
            58f,
            subHeaderPaint,
        )

        var y = 104f

        // Core Performance Card
        c1.drawRoundRect(RectF(36f, y, 559f, y + 114f), 6f, 6f, cardBgPaint)
        c1.drawRoundRect(RectF(36f, y, 559f, y + 114f), 6f, 6f, borderPaint)
        c1.drawText("PERFORMANCE & RISK METRICS", 48f, y + 20f, sectionPaint)

        val pfStr = stats.profitFactor?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A"
        val calmarR = if (stats.maxDrawdownR > 0.05) String.format(Locale.US, "%.2f", stats.totalR / stats.maxDrawdownR) else "N/A"
        val leftMetrics = listOf(
            "Closed Trades: ${stats.closedTradesCount} (Open: ${stats.openTradesCount})",
            String.format(Locale.US, "Net Result: %+.2fR", stats.totalR),
            String.format(Locale.US, "Win Rate: %.1f%%", stats.winRatePct),
            String.format(Locale.US, "Expectancy: %+.2fR / trade", stats.expectancyR),
        )
        val rightMetrics = listOf(
            "Profit Factor: $pfStr  |  Return/DD: $calmarR",
            String.format(Locale.US, "Max Drawdown: -%.2fR  |  Streak: %d", stats.maxDrawdownR, stats.currentStreak),
            String.format(Locale.US, "Plan Adherence: %.1f%%", stats.planAdherencePct),
            if (includeBalances) String.format(Locale.US, "Pre-Tax Net P&L: %s%+.2f", currencySymbol, stats.totalPnl) else "Balances Redacted",
        )
        leftMetrics.forEachIndexed { idx, line ->
            c1.drawText(line, 48f, y + 40f + idx * 17f, monoPaint)
        }
        rightMetrics.forEachIndexed { idx, line ->
            c1.drawText(line, 305f, y + 40f + idx * 17f, monoPaint)
        }

        y += 130f

        // Real-Economy & Macro Friction Card
        c1.drawRoundRect(RectF(36f, y, 559f, y + 108f), 6f, 6f, cardBgPaint)
        c1.drawRoundRect(RectF(36f, y, 559f, y + 108f), 6f, 6f, borderPaint)
        c1.drawText("REAL-ECONOMY FRICTION, TAX & CORRELATION AUDIT", 48f, y + 20f, sectionPaint)
        val feeLine = String.format(
            Locale.US,
            "Fee & Carry Drag: %s%.2f (%.1f%% of gross wins)  |  Est. Tax Reserve (22%%): %s%.2f",
            currencySymbol,
            economyAudit.totalFeeAndSwapDrag,
            economyAudit.feeDragPctOfGrossWin,
            currencySymbol,
            economyAudit.estimatedTaxReserve,
        )
        val realAlphaLine = String.format(
            Locale.US,
            "After-Tax Return: %+.2f%% vs CPI %.1f%% / T-Bill %.2f%%  ->  Real Alpha: %+.2f%%",
            economyAudit.afterTaxReturnPct,
            economyAudit.cpiInflationHurdlePct,
            economyAudit.tBillBenchmarkPct,
            economyAudit.realAlphaAfterInflationAndTaxPct,
        )
        val corrLine = correlation.concentrationWarning
            ?: "Macro Concentration: ${correlation.buckets.firstOrNull()?.let { "${it.factorName} (${String.format(Locale.US, "%.0f%%", it.sharePct)})" } ?: "Balanced / No active stack"}"
        c1.drawText(feeLine.take(92), 48f, y + 40f, bodyPaint)
        c1.drawText(realAlphaLine.take(92), 48f, y + 58f, bodyPaint)
        c1.drawText(corrLine.take(92), 48f, y + 76f, mutedPaint)
        c1.drawText(economyAudit.verdict.take(94), 48f, y + 94f, mutedPaint)

        y += 124f

        // Equity Curve Chart Box
        onProgress("Rendering equity curve")
        val chartHeight = 148f
        c1.drawRoundRect(RectF(36f, y, 559f, y + chartHeight), 6f, 6f, cardBgPaint)
        c1.drawRoundRect(RectF(36f, y, 559f, y + chartHeight), 6f, 6f, borderPaint)
        c1.drawText("CUMULATIVE EQUITY CURVE (R-MULTIPLE)", 48f, y + 20f, sectionPaint)

        val pts = stats.equityCurve
        if (pts.size >= 2) {
            val left = 52f
            val right = 540f
            val top = y + 34f
            val bottom = y + chartHeight - 16f
            val minR = pts.minOf { it.cumulativeR }.coerceAtMost(0.0)
            val maxR = pts.maxOf { it.cumulativeR }.coerceAtLeast(0.0)
            val span = (maxR - minR).takeIf { it > 1e-4 } ?: 1.0
            val zeroY = bottom - (((0.0 - minR) / span) * (bottom - top)).toFloat()

            c1.drawLine(left, zeroY, right, zeroY, borderPaint)
            val curvePath = Path()
            pts.forEachIndexed { i, p ->
                val x = left + (i.toFloat() / (pts.size - 1)) * (right - left)
                val py = bottom - (((p.cumulativeR - minR) / span) * (bottom - top)).toFloat()
                if (i == 0) curvePath.moveTo(x, py) else curvePath.lineTo(x, py)
            }
            val linePaint = Paint().apply {
                color = if (stats.totalR >= 0) Color.rgb(22, 163, 74) else Color.rgb(220, 38, 38)
                style = Paint.Style.STROKE
                strokeWidth = 2.4f
                isAntiAlias = true
            }
            c1.drawPath(curvePath, linePaint)
        } else {
            c1.drawText("Log at least 2 closed trades to render equity trajectory.", 48f, y + 72f, mutedPaint)
        }

        y += chartHeight + 18f

        if (note.isNotBlank()) {
            c1.drawText("Desk Note: ${note.take(86)}", 36f, y, mutedPaint)
            y += 18f
        }

        // Start Execution Ledger on Page 1
        onProgress("Formatting execution ledger")
        c1.drawText("EXECUTION LEDGER (${trades.size} TRADES)", 36f, y, sectionPaint)
        y += 14f
        c1.drawLine(36f, y, 559f, y, borderPaint)
        y += 14f
        c1.drawText("SYMBOL      SIDE    ENTRY        EXIT         SIZE      RESULT        STRATEGY", 36f, y, sectionPaint)
        y += 12f

        val dateSortedTrades = trades.sortedByDescending { it.closedAtMs ?: it.openedAtMs }
        var currentPage = page1
        var currentCanvas = c1
        var pageNum = 1

        fun drawFooter(canvas: android.graphics.Canvas, pageNumber: Int) {
            canvas.drawText(
                "Tracer Institutional Record Summary  •  Page $pageNumber  •  Record-keeping only, not financial advice.",
                36f,
                818f,
                mutedPaint,
            )
        }

        val maxTradesToPrint = dateSortedTrades.take(75)
        for (t in maxTradesToPrint) {
            if (y > 785f) {
                drawFooter(currentCanvas, pageNum)
                doc.finishPage(currentPage)
                pageNum++
                val nextInfo = PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                currentPage = doc.startPage(nextInfo)
                currentCanvas = currentPage.canvas
                currentCanvas.drawText("${AppConfig.APP_NAME} Execution Ledger (cont.)", 36f, 38f, sectionPaint)
                y = 60f
                currentCanvas.drawText("SYMBOL      SIDE    ENTRY        EXIT         SIZE      RESULT        STRATEGY", 36f, y, sectionPaint)
                y += 14f
            }
            val rStr = t.rMultiple?.let { String.format(Locale.US, "%+.2fR", it) } ?: "OPEN"
            val exitStr = t.exitPrice?.let { String.format(Locale.US, "%.4f", it) } ?: "-"
            val row = String.format(
                Locale.US,
                "%-10s  %-5s  %10.4f  %10s  %8.2f  %10s  %-14s",
                t.instrument.take(10),
                t.side.take(5),
                t.entryPrice,
                exitStr.take(10),
                t.size,
                rStr.take(10),
                (t.strategy ?: "-").take(14),
            )
            currentCanvas.drawText(row, 36f, y, monoPaint)
            y += 15f
        }

        drawFooter(currentCanvas, pageNum)
        doc.finishPage(currentPage)

        onProgress("Writing PDF stream")
        doc.writeTo(outputStream)
        doc.close()
    }
}
