package com.example.domain

import com.example.data.local.TradeEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

data class CsvColumnMapping(
    val dateColumn: String = "",
    val instrumentColumn: String = "",
    val sideColumn: String = "",
    val entryColumn: String = "",
    val exitColumn: String = "",
    val sizeColumn: String = "",
    val pnlColumn: String = "",
    val feeColumn: String = "",
)

data class CsvImportPreview(
    val detectedFormat: String,
    val detectedDelimiter: Char,
    val detectedDecimalComma: Boolean,
    val headers: List<String>,
    val mapping: CsvColumnMapping,
    val previewTrades: List<TradeEntity>,
    val allParsedTrades: List<TradeEntity>,
    val totalRows: Int,
    val duplicatesSkipped: Int,
    val badRowsCount: Int,
    val problems: List<String>,
)

object CsvImporter {

    private val dateTimeFormats = listOf(
        DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy hh:mm:ss a", Locale.US),
        DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"),
    )

    private val dateOnlyFormats = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("yyyy.MM.dd"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
    )

    fun parse(
        rawContent: String,
        accountId: String,
        existingTrades: List<TradeEntity>,
        brokerOffsetHours: Double = 0.0,
        customMapping: CsvColumnMapping? = null,
    ): CsvImportPreview {
        val text = rawContent.trim()
        if (text.isEmpty()) {
            return CsvImportPreview("Empty", ',', false, emptyList(), CsvColumnMapping(), emptyList(), emptyList(), 0, 0, 0, listOf("File is empty."))
        }

        // Support MT4/MT5/Broker HTML statement tables cleanly
        val lines: List<String> = if (text.contains("<tr", ignoreCase = true) && text.contains("<td", ignoreCase = true)) {
            extractHtmlTableLines(text)
        } else {
            text.lines().filter { it.isNotBlank() }
        }

        if (lines.size < 2) {
            return CsvImportPreview("Unknown", ',', false, emptyList(), CsvColumnMapping(), emptyList(), emptyList(), 0, 0, 0, listOf("No data rows found."))
        }

        val headerLine = lines.first()
        val delimiter = detectDelimiter(headerLine)
        val headers = splitCsvLine(headerLine, delimiter).map { it.trim().trim('"') }
        val dataLines = lines.drop(1)
        val decimalComma = detectDecimalComma(dataLines, delimiter)

        val format = detectBrokerFormat(headers)
        val mapping = customMapping ?: inferColumnMapping(headers)

        val dedupKeys = existingTrades.map { dedupKey(it.instrument, it.openedAtMs, it.entryPrice, it.size) }.toMutableSet()
        val parsed = mutableListOf<TradeEntity>()
        val problems = mutableListOf<String>()
        var duplicates = 0
        var badRows = 0

        val idxDate = headers.indexOfFirst { it.equals(mapping.dateColumn, ignoreCase = true) }
        val idxInst = headers.indexOfFirst { it.equals(mapping.instrumentColumn, ignoreCase = true) }
        val idxSide = headers.indexOfFirst { it.equals(mapping.sideColumn, ignoreCase = true) }
        val idxEntry = headers.indexOfFirst { it.equals(mapping.entryColumn, ignoreCase = true) }
        val idxExit = headers.indexOfFirst { it.equals(mapping.exitColumn, ignoreCase = true) }
        val idxSize = headers.indexOfFirst { it.equals(mapping.sizeColumn, ignoreCase = true) }
        val idxPnl = headers.indexOfFirst { it.equals(mapping.pnlColumn, ignoreCase = true) }
        val idxFee = headers.indexOfFirst { it.equals(mapping.feeColumn, ignoreCase = true) }

        dataLines.forEachIndexed { rowIdx, line ->
            val cols = splitCsvLine(line, delimiter).map { it.trim().trim('"') }
            try {
                val rawInst = cols.getOrNull(idxInst)?.trim().orEmpty()
                val rawEntry = parseDouble(cols.getOrNull(idxEntry), decimalComma)
                val rawSize = parseDouble(cols.getOrNull(idxSize), decimalComma)
                if (rawInst.isBlank() || rawEntry == null || rawEntry <= 0.0 || rawSize == null || rawSize <= 0.0) {
                    badRows++
                    problems.add("Row ${rowIdx + 2}: missing instrument, entry price, or size.")
                    return@forEachIndexed
                }

                val instrument = rawInst.uppercase().replace("/", "").replace("-", "").replace(" ", "")
                val rawSide = cols.getOrNull(idxSide)?.uppercase().orEmpty()
                val side = when {
                    rawSide.contains("SELL") || rawSide.contains("SHORT") || rawSide == "S" -> "SHORT"
                    else -> "LONG"
                }

                val openedAtMs = parseTimestampMs(cols.getOrNull(idxDate), brokerOffsetHours)
                    ?: run {
                        badRows++
                        problems.add("Row ${rowIdx + 2}: unrecognized date '${cols.getOrNull(idxDate)}'.")
                        return@forEachIndexed
                    }

                val exitPrice = parseDouble(cols.getOrNull(idxExit), decimalComma)
                val rawPnl = parseDouble(cols.getOrNull(idxPnl), decimalComma)
                val fee = abs(parseDouble(cols.getOrNull(idxFee), decimalComma) ?: 0.0)

                val key = dedupKey(instrument, openedAtMs, rawEntry, rawSize)
                if (!dedupKeys.add(key)) {
                    duplicates++
                    return@forEachIndexed
                }

                val instPreset = InstrumentPresets.findBySymbol(instrument)
                val computedPnl = rawPnl ?: exitPrice?.let { ex ->
                    val dir = if (side == "SHORT") -1.0 else 1.0
                    (ex - rawEntry) * dir * rawSize * instPreset.contractSize - fee
                }

                parsed.add(
                    TradeEntity(
                        id = "imp_${UUID.randomUUID()}",
                        accountId = accountId,
                        instrument = instrument,
                        side = side,
                        entryPrice = rawEntry,
                        exitPrice = exitPrice,
                        size = rawSize,
                        fees = fee,
                        pnl = computedPnl,
                        openedAtMs = openedAtMs,
                        closedAtMs = if (exitPrice != null || rawPnl != null) openedAtMs else null,
                        updatedAtMs = System.currentTimeMillis(),
                    )
                )
            } catch (e: Exception) {
                badRows++
                problems.add("Row ${rowIdx + 2}: ${e.message ?: "invalid format"}")
            }
        }

        return CsvImportPreview(
            detectedFormat = format,
            detectedDelimiter = delimiter,
            detectedDecimalComma = decimalComma,
            headers = headers,
            mapping = mapping,
            previewTrades = parsed.take(10),
            allParsedTrades = parsed,
            totalRows = dataLines.size,
            duplicatesSkipped = duplicates,
            badRowsCount = badRows,
            problems = problems.take(25),
        )
    }

    internal fun dedupKey(instrument: String, openedAtMs: Long, entry: Double, size: Double): String {
        return "${instrument.uppercase()}_${openedAtMs}_${"%.5f".format(Locale.US, entry)}_${"%.4f".format(Locale.US, size)}"
    }

    private fun detectDelimiter(header: String): Char {
        val counts = listOf(',', ';', '\t', '|').associateWith { ch -> header.count { it == ch } }
        return counts.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key ?: ','
    }

    private fun detectDecimalComma(lines: List<String>, delimiter: Char): Boolean {
        if (delimiter == ';') {
            val sample = lines.take(5).joinToString(" ")
            return Regex("\\d+,\\d+").containsMatchIn(sample)
        }
        return false
    }

    private fun detectBrokerFormat(headers: List<String>): String {
        val lower = headers.map { it.lowercase() }
        return when {
            lower.any { it.contains("symbol") } && lower.any { it.contains("volume") || it.contains("profit") } -> "MT4 / MT5 Statement"
            lower.any { it.contains("pair") || it.contains("market") } && lower.any { it.contains("fee") || it.contains("realized profit") } -> "Crypto Exchange CSV"
            lower.any { it.contains("fill price") } && lower.any { it.contains("side") } -> "TradingView Execution CSV"
            lower.any { it.contains("t. price") || it.contains("comm/fee") } -> "Interactive Brokers Flex CSV"
            lower.any { it.contains("contract") } && lower.any { it.contains("buyprice") || it.contains("sellprice") } -> "Tradovate Futures CSV"
            else -> "Generic Broker CSV / TSV"
        }
    }

    private fun inferColumnMapping(headers: List<String>): CsvColumnMapping {
        fun find(vararg candidates: String): String {
            return headers.firstOrNull { h ->
                val l = h.lowercase()
                candidates.any { l.contains(it) }
            }.orEmpty()
        }
        return CsvColumnMapping(
            dateColumn = find("open time", "date/time", "time", "date(utc)", "date"),
            instrumentColumn = find("symbol", "instrument", "ticker", "contract", "pair", "market"),
            sideColumn = find("type", "side", "direction", "buy/sell"),
            entryColumn = find("open price", "entry", "fill price", "t. price", "avg price", "buyprice", "price"),
            exitColumn = find("close price", "exit", "sellprice"),
            sizeColumn = find("volume", "size", "qty", "quantity", "amount", "lots", "shares"),
            pnlColumn = find("profit", "pnl", "realized", "net p/l"),
            feeColumn = find("commission", "comm/fee", "fee"),
        )
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }

    private fun parseDouble(raw: String?, decimalComma: Boolean): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace("$", "").replace(" ", "").let {
            if (decimalComma) it.replace(".", "").replace(",", ".") else it.replace(",", "")
        }
        return cleaned.toDoubleOrNull()
    }

    private fun parseTimestampMs(raw: String?, offsetHours: Double): Long? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        val offsetSeconds = (offsetHours * 3600).toInt()
        val zoneOffset = ZoneOffset.ofTotalSeconds(offsetSeconds)
        for (fmt in dateTimeFormats) {
            try {
                val ldt = LocalDateTime.parse(trimmed, fmt)
                return ldt.toInstant(zoneOffset).toEpochMilli()
            } catch (_: Exception) {
            }
        }
        for (fmt in dateOnlyFormats) {
            try {
                val ld = LocalDate.parse(trimmed, fmt)
                return ld.atStartOfDay().toInstant(zoneOffset).toEpochMilli()
            } catch (_: Exception) {
            }
        }
        return trimmed.toLongOrNull()
    }

    private fun extractHtmlTableLines(html: String): List<String> {
        val rows = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).findAll(html)
        return rows.mapNotNull { match ->
            val cells = Regex("<t[dh][^>]*>(.*?)</t[dh]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .findAll(match.groupValues[1])
                .map { cell -> cell.groupValues[1].replace(Regex("<[^>]+>"), "").trim() }
                .toList()
            if (cells.isNotEmpty()) cells.joinToString(",") else null
        }.toList()
    }
}
