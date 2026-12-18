package com.example.data

import com.example.core.AppConfig
import com.example.data.local.AccountEntity
import com.example.data.local.BrokerProfileEntity
import com.example.data.local.CashMovementEntity
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.ConsentEntity
import com.example.data.local.DailyReviewEntity
import com.example.data.local.InstrumentEntity
import com.example.data.local.LessonProgressEntity
import com.example.data.local.RiskRuleEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.TagEntity
import com.example.data.local.TracerDao
import com.example.data.local.TradeEntity
import com.example.data.local.TradeLegEntity
import com.example.data.remote.FirestoreSyncRepository
import com.example.domain.InstrumentPresets
import com.example.domain.SampleDataGenerator
import com.example.domain.learn.ExplainersAndPrompts
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.util.UUID

class TracerRepository(
    val dao: TracerDao,
    val settingsRepo: SettingsRepository,
    private val syncRepo: FirestoreSyncRepository?,
    private val auth: FirebaseAuth?,
) {
    val accounts: Flow<List<AccountEntity>> = dao.observeAccounts()
    val cashMovements: Flow<List<CashMovementEntity>> = dao.observeCashMovements()
    val instruments: Flow<List<InstrumentEntity>> = dao.observeInstruments()
    val trades: Flow<List<TradeEntity>> = dao.observeTrades()
    val tradeLegs: Flow<List<TradeLegEntity>> = dao.observeTradeLegs()
    val tags: Flow<List<TagEntity>> = dao.observeTags()
    val checklistItems: Flow<List<ChecklistItemEntity>> = dao.observeChecklistItems()
    val dailyReviews: Flow<List<DailyReviewEntity>> = dao.observeDailyReviews()
    val riskRules: Flow<List<RiskRuleEntity>> = dao.observeRiskRules()
    val consents: Flow<List<ConsentEntity>> = dao.observeConsents()
    val lessonProgress: Flow<List<LessonProgressEntity>> = dao.observeLessonProgress()
    val brokerProfiles: Flow<List<BrokerProfileEntity>> = dao.observeBrokerProfiles()

    suspend fun ensureSeeded() {
        settingsRepo.loadFromDb()
        if (dao.getAccountsOnce().isEmpty()) {
            dao.upsertAccount(
                AccountEntity(
                    id = "acc_default",
                    name = "Main Account",
                    type = "LIVE",
                    currency = "USD",
                    startingBalance = 10_000.0,
                    colorHex = "#7DA8FF",
                )
            )
        }
        if (dao.getInstrumentsOnce().isEmpty()) {
            dao.upsertInstruments(InstrumentPresets.defaultInstruments)
        }
        if (dao.getTagsOnce().isEmpty()) {
            dao.upsertTags(InstrumentPresets.defaultTags)
        }
        if (dao.getChecklistItemsOnce().isEmpty()) {
            val defaults = ExplainersAndPrompts.defaultChecklistTemplates.first().second
                .mapIndexed { idx, text -> ChecklistItemEntity("chk_$idx", text, idx, true) }
            dao.upsertChecklistItems(defaults)
        }
        if (dao.getRiskRulesOnce().isEmpty()) {
            dao.upsertRiskRule(
                RiskRuleEntity(
                    accountId = "GLOBAL",
                    maxDailyLossR = 3.0,
                    maxWeeklyLossR = 6.0,
                    maxTradesPerDay = 4,
                    maxRiskPerTradePct = 2.0,
                    maxOpenTrades = 3,
                    cooldownAfterLosses = 3,
                    breachMode = "WARN_ONLY",
                )
            )
        }
    }

    suspend fun saveTradeWithLegs(trade: TradeEntity, legs: List<TradeLegEntity>) {
        dao.saveTradeWithLegs(trade, legs)
        maybeSyncTrade(trade)
    }

    suspend fun softDeleteTrade(id: String) {
        val now = System.currentTimeMillis()
        dao.softDeleteTrade(id, now)
        dao.getAllTradesIncludingDeletedOnce().firstOrNull { it.id == id }?.let { maybeSyncTrade(it) }
    }

    suspend fun restoreTrade(id: String) {
        val now = System.currentTimeMillis()
        dao.restoreTrade(id, now)
        dao.getAllTradesIncludingDeletedOnce().firstOrNull { it.id == id }?.let { maybeSyncTrade(it) }
    }

    suspend fun loadSampleData(accountId: String) {
        val (demoTrades, demoLegs) = SampleDataGenerator.generateSampleTrades(accountId)
        dao.upsertTrades(demoTrades)
        dao.upsertLegs(demoLegs)
        SampleDataGenerator.generateSampleReviews().forEach { dao.upsertDailyReview(it) }
    }

    suspend fun clearDemoData() {
        dao.deleteDemoTrades()
    }

    suspend fun saveAccount(account: AccountEntity) {
        dao.upsertAccount(account)
        if (canCloudSync()) syncRepo?.pushAccount(account)
    }

    suspend fun saveDailyReview(review: DailyReviewEntity) {
        dao.upsertDailyReview(review)
        if (canCloudSync()) syncRepo?.pushDailyReview(review)
    }

    suspend fun recordConsent(document: String, version: String) {
        val consent = ConsentEntity(
            id = "${document}_${version.replace('.', '_')}",
            document = document,
            version = version,
            acceptedAtMs = System.currentTimeMillis(),
        )
        dao.upsertConsent(consent)
        if (canCloudSync()) syncRepo?.syncConsent(consent)
    }

    suspend fun syncNow(): Result<Int> {
        val repo = syncRepo ?: return Result.failure(IllegalStateException("Cloud sync not configured."))
        val user = auth?.currentUser ?: return Result.failure(IllegalStateException("Sign in with Google to enable cloud sync."))
        val s = settingsRepo.settings.value

        repo.upsertProfile(user.displayName ?: "Trader", user.email, s.planTier).onFailure { return Result.failure(it) }

        dao.getAccountsOnce().forEach { acc ->
            repo.pushAccount(acc).onFailure { return Result.failure(it) }
        }
        val localTrades = dao.getAllTradesIncludingDeletedOnce()
        localTrades.forEach { t ->
            repo.pushTrade(t).onFailure { return Result.failure(it) }
        }
        dao.getDailyReviewsOnce().forEach { rev ->
            repo.pushDailyReview(rev).onFailure { return Result.failure(it) }
        }
        dao.getConsentsOnce().forEach { c ->
            repo.syncConsent(c).onFailure { return Result.failure(it) }
        }
        dao.getSettingsOnce().forEach { st ->
            repo.pushSetting(st).onFailure { return Result.failure(it) }
        }

        // Pull remote trades and merge last-write-wins by updatedAtMs
        val remote = repo.pullTrades().getOrElse { return Result.failure(it) }
        val localMap = localTrades.associateBy { it.id }
        val toSave = remote.filter { r ->
            val l = localMap[r.id]
            l == null || r.updatedAtMs > l.updatedAtMs
        }
        if (toSave.isNotEmpty()) dao.upsertTrades(toSave)

        settingsRepo.update { it.copy(lastSyncAtMs = System.currentTimeMillis()) }
        return Result.success(localTrades.size + toSave.size)
    }

    suspend fun restoreFromJsonBackup(jsonText: String): Result<Int> {
        return try {
            val root = JSONObject(jsonText)
            val accArr = root.optJSONArray("accounts")
            if (accArr != null) {
                val accountsList = (0 until accArr.length()).map { idx ->
                    val o = accArr.getJSONObject(idx)
                    AccountEntity(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        type = o.optString("type", "LIVE"),
                        currency = o.optString("currency", "USD"),
                        startingBalance = o.optDouble("startingBalance", 10_000.0),
                        colorHex = o.optString("colorHex", "#7DA8FF"),
                        archived = o.optBoolean("archived", false),
                    )
                }
                dao.upsertAccounts(accountsList)
            }
            var tradeCount = 0
            val trArr = root.optJSONArray("trades")
            if (trArr != null) {
                val list = (0 until trArr.length()).map { idx ->
                    val o = trArr.getJSONObject(idx)
                    TradeEntity(
                        id = o.getString("id"),
                        accountId = o.optString("accountId", "acc_default"),
                        instrument = o.getString("instrument"),
                        side = o.optString("side", "LONG"),
                        entryPrice = o.getDouble("entryPrice"),
                        exitPrice = if (o.isNull("exitPrice")) null else o.optDouble("exitPrice"),
                        stopLoss = if (o.isNull("stopLoss")) null else o.optDouble("stopLoss"),
                        takeProfit = if (o.isNull("takeProfit")) null else o.optDouble("takeProfit"),
                        size = o.optDouble("size", 0.01),
                        fees = o.optDouble("fees", 0.0),
                        swap = o.optDouble("swap", 0.0),
                        strategy = if (o.isNull("strategy")) null else o.optString("strategy"),
                        mistakeTagsCsv = o.optString("mistakeTagsCsv", ""),
                        setupTagsCsv = o.optString("setupTagsCsv", ""),
                        emotion = o.optInt("emotion", 3),
                        confidence = o.optInt("confidence", 3),
                        followedPlan = o.optBoolean("followedPlan", true),
                        checklistScore = if (o.isNull("checklistScore")) null else o.optInt("checklistScore"),
                        notes = o.optString("notes", ""),
                        rMultiple = if (o.isNull("rMultiple")) null else o.optDouble("rMultiple"),
                        pnl = if (o.isNull("pnl")) null else o.optDouble("pnl"),
                        openedAtMs = o.optLong("openedAtMs", System.currentTimeMillis()),
                        closedAtMs = if (o.isNull("closedAtMs")) null else o.optLong("closedAtMs"),
                        demo = o.optBoolean("demo", false),
                    )
                }
                dao.upsertTrades(list)
                tradeCount = list.size
            }
            val revArr = root.optJSONArray("dailyReviews")
            if (revArr != null) {
                for (idx in 0 until revArr.length()) {
                    val o = revArr.getJSONObject(idx)
                    dao.upsertDailyReview(
                        DailyReviewEntity(
                            id = o.getString("id"),
                            dateKey = o.getString("dateKey"),
                            followedPlan = o.optBoolean("followedPlan", true),
                            biggestMistake = o.optString("biggestMistake", ""),
                            tomorrowNote = o.optString("tomorrowNote", ""),
                            promptId = o.optString("promptId", "p01"),
                            promptAnswer = o.optString("promptAnswer", ""),
                            createdAtMs = System.currentTimeMillis(),
                            updatedAtMs = System.currentTimeMillis(),
                        )
                    )
                }
            }
            val setObj = root.optJSONObject("settings")
            if (setObj != null) {
                val map = mutableMapOf<String, String>()
                setObj.keys().forEach { k -> map[k] = setObj.optString(k, "") }
                settingsRepo.restoreFromMap(map)
            }
            Result.success(tradeCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(deleteCloud: Boolean): Result<Unit> {
        if (deleteCloud && auth?.currentUser != null && syncRepo != null) {
            syncRepo.deleteAllCloudUserData().onFailure { return Result.failure(it) }
        }
        dao.clearAllUserData()
        settingsRepo.update {
            it.copy(
                hasCompletedFirstLaunch = false,
                hasCompletedOnboarding = false,
                localOnlyMode = false,
                riskDisclosureAcceptedVersion = "",
                termsAcceptedVersion = "",
                isAdultConfirmed = false,
                syncEnabled = false,
                lastSyncAtMs = 0L,
            )
        }
        ensureSeeded()
        return Result.success(Unit)
    }

    private fun canCloudSync(): Boolean {
        val s = settingsRepo.settings.value
        return auth?.currentUser != null && s.syncEnabled && s.isPro
    }

    private suspend fun maybeSyncTrade(trade: TradeEntity) {
        if (canCloudSync()) {
            syncRepo?.pushTrade(trade)
        }
    }
}
