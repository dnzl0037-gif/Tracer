package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.ExtractedTradeRow
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "MarketDataAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

object MarketDataAiService {

    private val extractedTradesSchema = Schema.obj(
        properties = mapOf(
            "sourceBroker" to Schema.string(description = "Detected platform, broker, or statement type"),
            "trades" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "instrument" to Schema.string(description = "Ticker or pair without slashes, e.g. EURUSD, XAUUSD, BTCUSDT, AAPL, NVDA"),
                        "side" to Schema.enumeration(listOf("LONG", "SHORT"), description = "Trade direction"),
                        "entryPrice" to Schema.double(description = "Entry or fill price as a positive number"),
                        "exitPrice" to Schema.double(description = "Exit or close price if closed", nullable = true),
                        "stopLoss" to Schema.double(description = "Stop loss price if shown", nullable = true),
                        "takeProfit" to Schema.double(description = "Take profit target price if shown", nullable = true),
                        "size" to Schema.double(description = "Position size in lots, shares, or units"),
                        "fees" to Schema.double(description = "Commissions or fees as positive number", nullable = true),
                        "pnl" to Schema.double(description = "Realized net profit or loss in account currency", nullable = true),
                        "notes" to Schema.string(description = "Short broker/ticket reference", nullable = true),
                    ),
                    optionalProperties = listOf("exitPrice", "stopLoss", "takeProfit", "fees", "pnl", "notes"),
                ),
                description = "All trade executions or closed positions found in the screenshot, document, or text",
            ),
        ),
    )

    private fun jsonTradeConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = extractedTradesSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun briefConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = jsonTradeConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = jsonTradeConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primaryBriefModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = briefConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackBriefModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = briefConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun extractTradesFromBitmaps(
        bitmaps: List<Bitmap>,
        sourceHint: String,
    ): Pair<String, List<ExtractedTradeRow>> {
        val promptContent: Content = content {
            text(
                "Extract every trade, order fill, or position shown in these $sourceHint images. " +
                    "Normalize currency pairs like EUR/USD to EURUSD and crypto pairs like BTC/USDT to BTCUSDT. " +
                    "Map Buy to LONG and Sell to SHORT. Return only rows with valid instrument, entryPrice > 0, and size > 0."
            )
            bitmaps.take(4).forEach { bmp -> image(bmp) }
        }
        val jsonText = runWithFallback(primaryJsonModel, fallbackJsonModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        return parseExtractedJson(jsonText)
    }

    suspend fun extractTradesFromUnstructuredText(rawText: String): Pair<String, List<ExtractedTradeRow>> {
        val trimmed = rawText.take(12_000)
        val promptText = "Parse all trading executions, broker confirmations, or position logs from this text into structured JSON:\n\n$trimmed"
        val jsonText = runWithFallback(primaryJsonModel, fallbackJsonModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        return parseExtractedJson(jsonText)
    }

    suspend fun streamInstitutionalDeskBrief(
        metricsSummaryPrompt: String,
        onDelta: (String) -> Unit,
    ): String {
        return runWithFallback(primaryBriefModel, fallbackBriefModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(metricsSummaryPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onDelta(buf.toString())
                }
            }
            buf.toString()
        }
    }

    private fun parseExtractedJson(jsonText: String): Pair<String, List<ExtractedTradeRow>> {
        if (jsonText.isBlank()) throw IllegalStateException("AI parser returned an empty response.")
        val root = JSONObject(jsonText)
        val sourceBroker = root.optString("sourceBroker", "Broker Document").ifBlank { "Broker Document" }
        val tradesArray = root.optJSONArray("trades") ?: return sourceBroker to emptyList()
        val rows = ArrayList<ExtractedTradeRow>(tradesArray.length())
        for (i in 0 until tradesArray.length()) {
            val obj = tradesArray.optJSONObject(i) ?: continue
            val symbol = obj.optString("instrument").trim()
            val side = obj.optString("side", "LONG").trim()
            val entry = obj.optDouble("entryPrice", 0.0)
            val size = obj.optDouble("size", 1.0)
            val exit = if (obj.has("exitPrice") && !obj.isNull("exitPrice")) obj.optDouble("exitPrice") else null
            val stop = if (obj.has("stopLoss") && !obj.isNull("stopLoss")) obj.optDouble("stopLoss") else null
            val tp = if (obj.has("takeProfit") && !obj.isNull("takeProfit")) obj.optDouble("takeProfit") else null
            val fees = if (obj.has("fees") && !obj.isNull("fees")) obj.optDouble("fees", 0.0) else 0.0
            val pnl = if (obj.has("pnl") && !obj.isNull("pnl")) obj.optDouble("pnl") else null
            val notes = obj.optString("notes", "")
            rows.add(
                ExtractedTradeRow(
                    instrument = symbol,
                    side = side,
                    entryPrice = entry,
                    exitPrice = exit,
                    stopLoss = stop,
                    takeProfit = tp,
                    size = size,
                    fees = fees,
                    pnl = pnl,
                    notes = notes,
                )
            )
        }
        return sourceBroker to rows
    }
}
