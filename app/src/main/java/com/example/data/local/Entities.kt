package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String, // LIVE, DEMO, PROP_FIRM, EXCHANGE
    val currency: String,
    val startingBalance: Double,
    val colorHex: String,
    val archived: Boolean = false,
    val propProfitTarget: Double? = null,
    val propMaxDailyLoss: Double? = null,
    val propMaxTotalDrawdown: Double? = null,
    val sortOrder: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val deletedAtMs: Long? = null,
)

@Entity(tableName = "cash_movements")
data class CashMovementEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val type: String, // DEPOSIT, WITHDRAWAL
    val amount: Double,
    val timestampMs: Long,
    val note: String = "",
)

@Entity(tableName = "instruments")
data class InstrumentEntity(
    @PrimaryKey val id: String,
    val symbol: String,
    val type: String, // FOREX, CRYPTO_SPOT, CRYPTO_FUTURES, STOCK, INDEX, COMMODITY
    val contractSize: Double,
    val decimals: Int,
    val pipSize: Double,
    val quoteCurrency: String,
    val defaultCommission: Double = 0.0,
    val defaultSwap: Double = 0.0,
    val favorite: Boolean = false,
)

@Entity(tableName = "trades")
data class TradeEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val instrument: String,
    val side: String, // LONG, SHORT
    val entryPrice: Double,
    val exitPrice: Double? = null,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val size: Double,
    val fees: Double = 0.0,
    val swap: Double = 0.0,
    val strategy: String? = null,
    val mistakeTagsCsv: String = "",
    val setupTagsCsv: String = "",
    val emotion: Int = 3,
    val confidence: Int = 3,
    val followedPlan: Boolean = true,
    val checklistScore: Int? = null,
    val notes: String = "",
    val screenshotUrisCsv: String = "",
    val rMultiple: Double? = null,
    val pnl: Double? = null,
    val openedAtMs: Long,
    val closedAtMs: Long? = null,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val deletedAtMs: Long? = null,
    val demo: Boolean = false,
)

@Entity(tableName = "trade_legs")
data class TradeLegEntity(
    @PrimaryKey val id: String,
    val tradeId: String,
    val type: String, // ENTRY, EXIT
    val price: Double,
    val size: Double,
    val timestampMs: Long,
)

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey val id: String,
    val kind: String, // STRATEGY, MISTAKE, SETUP, EMOTION
    val name: String,
    val colorHex: String = "#7DA8FF",
    val archived: Boolean = false,
    val sortOrder: Int = 0,
)

@Entity(tableName = "checklist_items")
data class ChecklistItemEntity(
    @PrimaryKey val id: String,
    val text: String,
    val position: Int,
    val enabled: Boolean = true,
)

@Entity(tableName = "daily_reviews")
data class DailyReviewEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val followedPlan: Boolean,
    val biggestMistake: String,
    val tomorrowNote: String,
    val promptId: String,
    val promptAnswer: String = "",
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "risk_rules")
data class RiskRuleEntity(
    @PrimaryKey val accountId: String, // "GLOBAL" or specific accountId
    val maxDailyLossR: Double? = null,
    val maxWeeklyLossR: Double? = null,
    val maxTradesPerDay: Int? = null,
    val maxRiskPerTradePct: Double? = null,
    val maxOpenTrades: Int? = null,
    val cooldownAfterLosses: Int? = null,
    val tradingWindowEnabled: Boolean = false,
    val tradingWindowStartHour: Int = 8,
    val tradingWindowEndHour: Int = 17,
    val breachMode: String = "WARN_ONLY", // WARN_ONLY, WARN_CONFIRM
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "consents")
data class ConsentEntity(
    @PrimaryKey val id: String,
    val document: String,
    val version: String,
    val acceptedAtMs: Long,
)

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val status: String, // UNREAD, IN_PROGRESS, COMPLETED
    val quizScore: Int? = null,
    val bookmarked: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "broker_profiles")
data class BrokerProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val delimiter: String,
    val decimalComma: Boolean,
    val timezoneOffsetHours: Double,
    val dateColumn: String,
    val instrumentColumn: String,
    val sideColumn: String,
    val entryColumn: String,
    val exitColumn: String,
    val sizeColumn: String,
    val pnlColumn: String,
    val feeColumn: String,
)
