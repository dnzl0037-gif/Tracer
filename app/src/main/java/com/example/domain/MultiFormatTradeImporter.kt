package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import com.example.data.local.TradeEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class ExtractedTradeRow(
    val instrument: String,
    val side: String,
    val entryPrice: Double,
    val exitPrice: Double? = null,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val size: Double = 1.0,
    val fees: Double = 0.0,
    val pnl: Double? = null,
    val strategy: String? = null,
    val notes: String = "",
)

object MultiFormatTradeImporter {

    fun parseJsonTrades(
        rawJson: String,
        accountId: String,
        existingTrades: List<TradeEntity>,
    ): CsvImportPreview {
        val trimmed = rawJson.trim()
        val array: JSONArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("trades")
                    ?: obj.optJSONArray("orders")
                    ?: obj.optJSONArray("positions")
                    ?: obj.optJSONArray("executions")
                    ?: JSONArray()
            }
            else -> return CsvImportPreview("JSON", ',', false, emptyList(), CsvColumnMapping(), emptyList(), emptyList(), 0, 0, 1, listOf("Not valid JSON trade data."))
        }

        val now = System.currentTimeMillis()
        val parsed = mutableListOf<TradeEntity>()
        val problems = mutableListOf<String>()
        val dedup = existingTrades.map { CsvImporter.dedupKey(it.instrument, it.openedAtMs, it.entryPrice, it.size) }.toMutableSet()
        var duplicates = 0
        var bad = 0

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val symbol = (item.optString("instrument").ifBlank {
                item.optString("symbol").ifBlank { item.optString("pair") }
            }).uppercase().replace("/", "").replace("-", "").trim()
            val entry = item.optDouble("entryPrice", item.optDouble("entry", item.optDouble("price", Double.NaN)))
            val size = item.optDouble("size", item.optDouble("qty", item.optDouble("quantity", item.optDouble("lots", 1.0))))
            if (symbol.isBlank() || entry.isNaN() || entry <= 0.0 || size.isNaN() || size <= 0.0) {
                bad++
                problems.add("JSON record #${i + 1}: missing symbol, entry price, or size.")
                continue
            }

            val rawSide = item.optString("side", item.optString("type", "LONG")).uppercase()
            val side = if ("SELL" in rawSide || "SHORT" in rawSide) "SHORT" else "LONG"
            val exitVal = item.optDouble("exitPrice", item.optDouble("exit", Double.NaN)).takeIf { !it.isNaN() && it > 0.0 }
            val stopVal = item.optDouble("stopLoss", item.optDouble("sl", Double.NaN)).takeIf { !it.isNaN() && it > 0.0 }
            val tpVal = item.optDouble("takeProfit", item.optDouble("tp", Double.NaN)).takeIf { !it.isNaN() && it > 0.0 }
            val pnlVal = item.optDouble("pnl", item.optDouble("profit", Double.NaN)).takeIf { !it.isNaN() }
            val feeVal = abs(item.optDouble("fees", item.optDouble("fee", item.optDouble("commission", 0.0))).takeIf { !it.isNaN() } ?: 0.0)
            val openedAt = item.optLong("openedAtMs", now - (i * 60_000L))
            val closedAt = if (item.has("closedAtMs") && !item.isNull("closedAtMs")) {
                item.optLong("closedAtMs")
            } else if (exitVal != null || pnlVal != null) {
                openedAt
            } else {
                null
            }

            val key = CsvImporter.dedupKey(symbol, openedAt, entry, size)
            if (!dedup.add(key)) {
                duplicates++
                continue
            }

            val instPreset = InstrumentPresets.findBySymbol(symbol)
            val baseTrade = TradeEntity(
                id = "json_${UUID.randomUUID()}",
                accountId = accountId,
                instrument = symbol,
                side = side,
                entryPrice = entry,
                exitPrice = exitVal,
                stopLoss = stopVal,
                takeProfit = tpVal,
                size = size,
                fees = feeVal,
                pnl = pnlVal,
                strategy = item.optString("strategy").ifBlank { null },
                notes = item.optString("notes").ifBlank { "Imported from JSON" },
                openedAtMs = openedAt,
                closedAtMs = closedAt,
                updatedAtMs = now,
            )
            val finalTrade = if (pnlVal == null && exitVal != null) {
                TradeStatsCalculator.computeTradeMetrics(baseTrade, emptyList(), instPreset, 1.0)
            } else {
                baseTrade
            }
            parsed.add(finalTrade)
        }

        return CsvImportPreview(
            detectedFormat = "JSON Trade Data",
            detectedDelimiter = ',',
            detectedDecimalComma = false,
            headers = listOf("symbol", "side", "entry", "exit", "size", "pnl"),
            mapping = CsvColumnMapping(),
            previewTrades = parsed.take(10),
            allParsedTrades = parsed,
            totalRows = array.length(),
            duplicatesSkipped = duplicates,
            badRowsCount = bad,
            problems = problems.take(20),
        )
    }

    /**
     * Deterministic quick parser for clipboard text, broker copy-paste, or CSV/TSV/JSON snippets.
     * Supports lines such as:
     *   "LONG EURUSD 1.0 @ 1.0850 SL 1.0830 TP 1.0890 EXIT 1.0885 PNL +350"
     *   "SELL XAUUSD 0.25 2350.00 -> 2341.00 +225"
     */
    fun parseQuickPasteOrStructured(
        rawText: String,
        accountId: String,
        existingTrades: List<TradeEntity>,
        brokerOffsetHours: Double = 0.0,
    ): CsvImportPreview {
        val text = rawText.trim()
        if (text.startsWith("{") || text.startsWith("[")) {
            return parseJsonTrades(text, accountId, existingTrades)
        }
        val firstLine = text.lines().firstOrNull { it.isNotBlank() }.orEmpty()
        if (text.contains("<tr", ignoreCase = true) ||
            (text.lines().count { it.isNotBlank() } >= 2 && (firstLine.contains(",") || firstLine.contains("\t") || firstLine.contains(";")))
        ) {
            val csvAttempt = CsvImporter.parse(text, accountId, existingTrades, brokerOffsetHours)
            if (csvAttempt.allParsedTrades.isNotEmpty()) return csvAttempt
        }

        val now = System.currentTimeMillis()
        val dedup = existingTrades.map { CsvImporter.dedupKey(it.instrument, it.openedAtMs, it.entryPrice, it.size) }.toMutableSet()
        val parsed = mutableListOf<TradeEntity>()
        val problems = mutableListOf<String>()
        var bad = 0
        var dup = 0

        val lineRegex = Regex(
            pattern = """\b(BUY|LONG|SELL|SHORT)\b\s+([A-Z0-9._/\-]{2,14})(?:.*?(\d+(?:\.\d+)?)\s*(?:lots?|shares?|units?)?)?.*?(?:@\s*|entry[:\s]+|at\s+)(\d+(?:\.\d+)?)""",
            option = RegexOption.IGNORE_CASE,
        )

        text.lines().filter { it.isNotBlank() }.forEachIndexed { idx, line ->
            val match = lineRegex.find(line)
            if (match == null) {
                bad++
                problems.add("Line ${idx + 1}: could not match execution pattern. Try AI Smart Parse for unstructured notes.")
                return@forEachIndexed
            }
            val sideToken = match.groupValues[1].uppercase()
            val side = if (sideToken == "SELL" || sideToken == "SHORT") "SHORT" else "LONG"
            val symbol = match.groupValues[2].uppercase().replace("/", "").replace("-", "")
            val size = match.groupValues[3].toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
            val entry = match.groupValues[4].toDoubleOrNull()
            if (entry == null || entry <= 0.0) {
                bad++
                return@forEachIndexed
            }

            val sl = Regex("""\b(?:SL|STOP)[:\s]+(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?.toDoubleOrNull()
            val tp = Regex("""\b(?:TP|TARGET)[:\s]+(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?.toDoubleOrNull()
            val exit = Regex("""\b(?:EXIT|CLOSE|OUT)[:\s@]+(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?.toDoubleOrNull()
            val pnl = Regex("""\b(?:PNL|PROFIT|PL)[:\s]+([+\-]?\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?.toDoubleOrNull()

            val openedAt = now - (idx * 60_000L)
            val key = CsvImporter.dedupKey(symbol, openedAt, entry, size)
            if (!dedup.add(key)) {
                dup++
                return@forEachIndexed
            }
            val inst = InstrumentPresets.findBySymbol(symbol)
            val base = TradeEntity(
                id = "txt_${UUID.randomUUID()}",
                accountId = accountId,
                instrument = symbol,
                side = side,
                entryPrice = entry,
                exitPrice = exit,
                stopLoss = sl,
                takeProfit = tp,
                size = size,
                pnl = pnl,
                notes = "Pasted order ticket import",
                openedAtMs = openedAt,
                closedAtMs = if (exit != null || pnl != null) openedAt else null,
                updatedAtMs = now,
            )
            val computed = if (pnl == null && exit != null) {
                TradeStatsCalculator.computeTradeMetrics(base, emptyList(), inst, 1.0)
            } else base
            parsed.add(computed)
        }

        return CsvImportPreview(
            detectedFormat = "Execution Text / Ticket",
            detectedDelimiter = ',',
            detectedDecimalComma = false,
            headers = listOf("symbol", "side", "size", "entry"),
            mapping = CsvColumnMapping(),
            previewTrades = parsed.take(10),
            allParsedTrades = parsed,
            totalRows = text.lines().count { it.isNotBlank() },
            duplicatesSkipped = dup,
            badRowsCount = bad,
            problems = problems.take(10),
        )
    }

    fun fromExtractedRows(
        rows: List<ExtractedTradeRow>,
        sourceLabel: String,
        accountId: String,
        existingTrades: List<TradeEntity>,
    ): CsvImportPreview {
        val now = System.currentTimeMillis()
        val dedup = existingTrades.map { CsvImporter.dedupKey(it.instrument, it.openedAtMs, it.entryPrice, it.size) }.toMutableSet()
        val parsed = mutableListOf<TradeEntity>()
        val problems = mutableListOf<String>()
        var dup = 0
        var bad = 0

        rows.forEachIndexed { idx, row ->
            val symbol = row.instrument.uppercase().replace("/", "").replace("-", "").replace(" ", "").trim()
            if (symbol.isBlank() || row.entryPrice <= 0.0 || row.size <= 0.0) {
                bad++
                problems.add("Row ${idx + 1}: missing valid symbol, entry price, or size.")
                return@forEachIndexed
            }
            val side = if (row.side.uppercase().let { "SELL" in it || "SHORT" in it }) "SHORT" else "LONG"
            val openedAt = now - (idx * 60_000L)
            val key = CsvImporter.dedupKey(symbol, openedAt, row.entryPrice, row.size)
            if (!dedup.add(key)) {
                dup++
                return@forEachIndexed
            }

            val inst = InstrumentPresets.findBySymbol(symbol)
            val base = TradeEntity(
                id = "ai_${UUID.randomUUID()}",
                accountId = accountId,
                instrument = symbol,
                side = side,
                entryPrice = row.entryPrice,
                exitPrice = row.exitPrice?.takeIf { it > 0.0 },
                stopLoss = row.stopLoss?.takeIf { it > 0.0 },
                takeProfit = row.takeProfit?.takeIf { it > 0.0 },
                size = row.size,
                fees = abs(row.fees),
                pnl = row.pnl,
                strategy = row.strategy?.ifBlank { null },
                notes = row.notes.ifBlank { "Extracted from $sourceLabel" },
                openedAtMs = openedAt,
                closedAtMs = if (row.exitPrice != null || row.pnl != null) openedAt else null,
                updatedAtMs = now,
            )
            val finalTrade = if (row.pnl == null && base.exitPrice != null) {
                TradeStatsCalculator.computeTradeMetrics(base, emptyList(), inst, 1.0)
            } else {
                base
            }
            parsed.add(finalTrade)
        }

        return CsvImportPreview(
            detectedFormat = sourceLabel,
            detectedDelimiter = ',',
            detectedDecimalComma = false,
            headers = listOf("symbol", "side", "entry", "exit", "size", "pnl"),
            mapping = CsvColumnMapping(),
            previewTrades = parsed.take(10),
            allParsedTrades = parsed,
            totalRows = rows.size,
            duplicatesSkipped = dup,
            badRowsCount = bad,
            problems = problems.take(15),
        )
    }

    fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1440): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
        if (maxSide <= 0) return null
        var sampleSize = 1
        while (maxSide / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return null
        return scaleDownIfNeeded(bmp, maxDim)
    }

    fun renderPdfPages(context: Context, uri: Uri, maxPages: Int = 4, maxWidth: Int = 1320): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = minOf(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val scale = (maxWidth.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 2.2f)
                        val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                        val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        result.add(bitmap)
                    }
                }
            }
        }
        return result
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val maxSide = max(w, h)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val newW = (w * ratio).roundToInt().coerceAtLeast(1)
        val newH = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
