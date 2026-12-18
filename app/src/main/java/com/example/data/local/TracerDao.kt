package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TracerDao {

    // Accounts
    @Query("SELECT * FROM accounts WHERE deletedAtMs IS NULL ORDER BY sortOrder ASC, name ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE deletedAtMs IS NULL")
    suspend fun getAccountsOnce(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccounts(accounts: List<AccountEntity>)

    @Query("UPDATE accounts SET deletedAtMs = :deletedAtMs, updatedAtMs = :deletedAtMs WHERE id = :id")
    suspend fun softDeleteAccount(id: String, deletedAtMs: Long)

    // Cash Movements
    @Query("SELECT * FROM cash_movements ORDER BY timestampMs DESC")
    fun observeCashMovements(): Flow<List<CashMovementEntity>>

    @Query("SELECT * FROM cash_movements")
    suspend fun getCashMovementsOnce(): List<CashMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCashMovement(movement: CashMovementEntity)

    // Instruments
    @Query("SELECT * FROM instruments ORDER BY favorite DESC, symbol ASC")
    fun observeInstruments(): Flow<List<InstrumentEntity>>

    @Query("SELECT * FROM instruments")
    suspend fun getInstrumentsOnce(): List<InstrumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstrument(instrument: InstrumentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstruments(instruments: List<InstrumentEntity>)

    @Query("DELETE FROM instruments WHERE id = :id")
    suspend fun deleteInstrument(id: String)

    // Trades
    @Query("SELECT * FROM trades WHERE deletedAtMs IS NULL ORDER BY CASE WHEN closedAtMs IS NULL THEN 0 ELSE 1 END ASC, openedAtMs DESC")
    fun observeTrades(): Flow<List<TradeEntity>>

    @Query("SELECT * FROM trades WHERE deletedAtMs IS NULL")
    suspend fun getTradesOnce(): List<TradeEntity>

    @Query("SELECT * FROM trades")
    suspend fun getAllTradesIncludingDeletedOnce(): List<TradeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrade(trade: TradeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrades(trades: List<TradeEntity>)

    @Query("UPDATE trades SET deletedAtMs = :deletedAtMs, updatedAtMs = :deletedAtMs WHERE id = :id")
    suspend fun softDeleteTrade(id: String, deletedAtMs: Long)

    @Query("UPDATE trades SET deletedAtMs = NULL, updatedAtMs = :nowMs WHERE id = :id")
    suspend fun restoreTrade(id: String, nowMs: Long)

    @Query("DELETE FROM trades WHERE demo = 1")
    suspend fun deleteDemoTrades()

    // Trade Legs
    @Query("SELECT * FROM trade_legs ORDER BY timestampMs ASC")
    fun observeTradeLegs(): Flow<List<TradeLegEntity>>

    @Query("SELECT * FROM trade_legs WHERE tradeId = :tradeId ORDER BY timestampMs ASC")
    suspend fun getLegsForTrade(tradeId: String): List<TradeLegEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeg(leg: TradeLegEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLegs(legs: List<TradeLegEntity>)

    @Query("DELETE FROM trade_legs WHERE tradeId = :tradeId")
    suspend fun deleteLegsForTrade(tradeId: String)

    @Transaction
    suspend fun saveTradeWithLegs(trade: TradeEntity, legs: List<TradeLegEntity>) {
        upsertTrade(trade)
        deleteLegsForTrade(trade.id)
        if (legs.isNotEmpty()) upsertLegs(legs)
    }

    // Tags & Strategies
    @Query("SELECT * FROM tags WHERE archived = 0 ORDER BY kind ASC, sortOrder ASC, name ASC")
    fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags")
    suspend fun getTagsOnce(): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTag(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTags(tags: List<TagEntity>)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteTag(id: String)

    // Checklist items
    @Query("SELECT * FROM checklist_items ORDER BY position ASC")
    fun observeChecklistItems(): Flow<List<ChecklistItemEntity>>

    @Query("SELECT * FROM checklist_items ORDER BY position ASC")
    suspend fun getChecklistItemsOnce(): List<ChecklistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklistItem(item: ChecklistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklistItems(items: List<ChecklistItemEntity>)

    @Query("DELETE FROM checklist_items WHERE id = :id")
    suspend fun deleteChecklistItem(id: String)

    // Daily Reviews
    @Query("SELECT * FROM daily_reviews ORDER BY dateKey DESC")
    fun observeDailyReviews(): Flow<List<DailyReviewEntity>>

    @Query("SELECT * FROM daily_reviews")
    suspend fun getDailyReviewsOnce(): List<DailyReviewEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyReview(review: DailyReviewEntity)

    // Risk Rules
    @Query("SELECT * FROM risk_rules")
    fun observeRiskRules(): Flow<List<RiskRuleEntity>>

    @Query("SELECT * FROM risk_rules")
    suspend fun getRiskRulesOnce(): List<RiskRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRiskRule(rule: RiskRuleEntity)

    // Settings
    @Query("SELECT * FROM settings")
    fun observeSettings(): Flow<List<SettingEntity>>

    @Query("SELECT * FROM settings")
    suspend fun getSettingsOnce(): List<SettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: SettingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: List<SettingEntity>)

    @Query("DELETE FROM settings WHERE key = :key")
    suspend fun deleteSetting(key: String)

    // Consents
    @Query("SELECT * FROM consents ORDER BY acceptedAtMs DESC")
    fun observeConsents(): Flow<List<ConsentEntity>>

    @Query("SELECT * FROM consents")
    suspend fun getConsentsOnce(): List<ConsentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConsent(consent: ConsentEntity)

    // Lesson Progress
    @Query("SELECT * FROM lesson_progress")
    fun observeLessonProgress(): Flow<List<LessonProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonProgress(progress: LessonProgressEntity)

    // Broker Profiles
    @Query("SELECT * FROM broker_profiles ORDER BY name ASC")
    fun observeBrokerProfiles(): Flow<List<BrokerProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBrokerProfile(profile: BrokerProfileEntity)

    @Query("DELETE FROM broker_profiles WHERE id = :id")
    suspend fun deleteBrokerProfile(id: String)

    // Clear all local data (user reset / delete account)
    @Transaction
    suspend fun clearAllUserData() {
        deleteAllTrades()
        deleteAllLegs()
        deleteAllReviews()
        deleteAllCashMovements()
        deleteAllAccounts()
        deleteAllRiskRules()
        deleteAllConsents()
        deleteAllLessonProgress()
    }

    @Query("DELETE FROM trades")
    suspend fun deleteAllTrades()

    @Query("DELETE FROM trade_legs")
    suspend fun deleteAllLegs()

    @Query("DELETE FROM daily_reviews")
    suspend fun deleteAllReviews()

    @Query("DELETE FROM cash_movements")
    suspend fun deleteAllCashMovements()

    @Query("DELETE FROM accounts")
    suspend fun deleteAllAccounts()

    @Query("DELETE FROM risk_rules")
    suspend fun deleteAllRiskRules()

    @Query("DELETE FROM consents")
    suspend fun deleteAllConsents()

    @Query("DELETE FROM lesson_progress")
    suspend fun deleteAllLessonProgress()
}
