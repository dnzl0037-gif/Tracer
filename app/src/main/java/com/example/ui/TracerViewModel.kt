package com.example.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.AnalyticsEvents
import com.example.core.AnalyticsLogger
import com.example.core.AppConfig
import com.example.data.TracerRepository
import com.example.data.billing.BillingUiState
import com.example.data.billing.PlayBillingManager
import com.example.data.local.AccountEntity
import com.example.data.local.AppSettings
import com.example.data.local.BrokerProfileEntity
import com.example.data.local.CashMovementEntity
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.ConsentEntity
import com.example.data.local.DailyReviewEntity
import com.example.data.local.HomePeriod
import com.example.data.local.InstrumentEntity
import com.example.data.local.LessonProgressEntity
import com.example.data.local.RiskRuleEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.StatsPeriod
import com.example.data.local.TagEntity
import com.example.data.local.TracerDatabase
import com.example.data.local.TradeEntity
import com.example.data.local.TradeLegEntity
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.MarketDataAiService
import com.example.domain.ComputedStats
import com.example.domain.CsvColumnMapping
import com.example.domain.CsvImportPreview
import com.example.domain.CsvImporter
import com.example.domain.ExportEngine
import com.example.domain.InstantPdfHelper
import com.example.domain.InstrumentPresets
import com.example.domain.MacroRiskEngine
import com.example.domain.MarketRegime
import com.example.domain.MultiFormatTradeImporter
import com.example.domain.PositionSizeCalculator
import com.example.domain.PositionSizeInput
import com.example.domain.PositionSizeResult
import com.example.domain.TradeStatsCalculator
import com.example.domain.learn.ExplainersAndPrompts
import com.example.domain.learn.LearnLessonsExtended
import com.example.domain.learn.Lesson
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

enum class SyncUiStatus { IDLE, SYNCING, DONE, ERROR }

sealed interface ImportParseUiState {
    data object Idle : ImportParseUiState
    data class Loading(val status: String) : ImportParseUiState
    data class Success(val message: String) : ImportParseUiState
    data class Error(val message: String) : ImportParseUiState
}

sealed interface DeskBriefUiState {
    data object Idle : DeskBriefUiState
    data object Loading : DeskBriefUiState
    data class Streaming(val text: String) : DeskBriefUiState
    data class Success(val text: String) : DeskBriefUiState
    data class Error(val message: String) : DeskBriefUiState
}

data class CalculatorState(
    val instrumentSymbol: String = "EURUSD",
    val balanceText: String = "10000",
    val riskText: String = "1.0",
    val useFixedRisk: Boolean = false,
    val entryText: String = "1.08500",
    val stopText: String = "1.08300",
    val targetText: String = "1.08900",
    val conversionRateText: String = "1.0",
    val lastChangedField: String = "",
    val result: PositionSizeResult = PositionSizeResult(false),
)

data class TradeDraft(
    val editingTradeId: String? = null,
    val accountId: String = "acc_default",
    val instrument: String = "EURUSD",
    val side: String = "LONG",
    val entryText: String = "",
    val stopText: String = "",
    val targetText: String = "",
    val exitText: String = "",
    val sizeText: String = "0.50",
    val feesText: String = "0",
    val swapText: String = "0",
    val strategy: String = "London Breakout",
    val mistakeTags: Set<String> = emptySet(),
    val setupTags: Set<String> = emptySet(),
    val emotion: Int = 3,
    val confidence: Int = 3,
    val followedPlan: Boolean = true,
    val checkedChecklistIds: Set<String> = emptySet(),
    val notes: String = "",
    val screenshotUris: List<String> = emptyList(),
    val isOpen: Boolean = false,
)

data class RiskStatus(
    val todayUsedR: Double = 0.0,
    val dailyLimitR: Double? = 3.0,
    val todayTradesCount: Int = 0,
    val maxTradesPerDay: Int? = 4,
    val consecutiveLosses: Int = 0,
    val isWarning: Boolean = false,
    val isBreached: Boolean = false,
    val breachReasons: List<String> = emptyList(),
    val showCooldownBanner: Boolean = false,
)

data class MainUiState(
    val isReady: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val accounts: List<AccountEntity> = emptyList(),
    val cashMovements: List<CashMovementEntity> = emptyList(),
    val instruments: List<InstrumentEntity> = emptyList(),
    val trades: List<TradeEntity> = emptyList(),
    val tradeLegs: List<TradeLegEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val checklistItems: List<ChecklistItemEntity> = emptyList(),
    val dailyReviews: List<DailyReviewEntity> = emptyList(),
    val riskRules: List<RiskRuleEntity> = emptyList(),
    val consents: List<ConsentEntity> = emptyList(),
    val lessonProgress: Map<String, LessonProgressEntity> = emptyMap(),
    val brokerProfiles: List<BrokerProfileEntity> = emptyList(),
    val homePeriod: HomePeriod = HomePeriod.WEEK,
    val statsPeriod: StatsPeriod = StatsPeriod.ALL,
    val selectedAccountFilterId: String? = null,
    val homeStats: ComputedStats = TradeStatsCalculator.computeStats(emptyList()),
    val fullStats: ComputedStats = TradeStatsCalculator.computeStats(emptyList()),
    val riskStatus: RiskStatus = RiskStatus(),
    val monthlyTradesUsed: Int = 0,
    val demoTradesCount: Int = 0,
    val syncStatus: SyncUiStatus = SyncUiStatus.IDLE,
    val syncError: String? = null,
    val bannerMessage: String? = null,
    val recentlyDeletedTradeId: String? = null,
)

class TracerViewModel(
    private val repo: TracerRepository,
    val analytics: AnalyticsLogger = AnalyticsLogger(),
    private val billingManager: PlayBillingManager? = null,
) : ViewModel() {

    private val _homePeriod = MutableStateFlow(HomePeriod.WEEK)
    private val _statsPeriod = MutableStateFlow(StatsPeriod.ALL)
    private val _selectedAccountFilterId = MutableStateFlow<String?>(null)
    private val _syncStatus = MutableStateFlow(SyncUiStatus.IDLE)
    private val _syncError = MutableStateFlow<String?>(null)
    private val _bannerMessage = MutableStateFlow<String?>(null)
    private val _recentlyDeletedTradeId = MutableStateFlow<String?>(null)
    private val _isReady = MutableStateFlow(false)

    private val _calcState = MutableStateFlow(CalculatorState())
    val calcState: StateFlow<CalculatorState> = _calcState.asStateFlow()

    private val _tradeDraft = MutableStateFlow(TradeDraft())
    val tradeDraft: StateFlow<TradeDraft> = _tradeDraft.asStateFlow()

    private val _importPreview = MutableStateFlow<CsvImportPreview?>(null)
    val importPreview: StateFlow<CsvImportPreview?> = _importPreview.asStateFlow()

    private val _showPaywallTrigger = MutableStateFlow<String?>(null)
    val showPaywallTrigger: StateFlow<String?> = _showPaywallTrigger.asStateFlow()

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _fallbackBillingState = MutableStateFlow(BillingUiState())
    val billingState: StateFlow<BillingUiState> = billingManager?.billingState ?: _fallbackBillingState.asStateFlow()

    private val _importParseState = MutableStateFlow<ImportParseUiState>(ImportParseUiState.Idle)
    val importParseState: StateFlow<ImportParseUiState> = _importParseState.asStateFlow()

    private val _deskBriefState = MutableStateFlow<DeskBriefUiState>(DeskBriefUiState.Idle)
    val deskBriefState: StateFlow<DeskBriefUiState> = _deskBriefState.asStateFlow()

    private val _marketRegime = MutableStateFlow(MarketRegime.NORMAL_LIQUIDITY)
    val marketRegime: StateFlow<MarketRegime> = _marketRegime.asStateFlow()

    init {
        billingManager?.startConnection()
        viewModelScope.launch {
            repo.ensureSeeded()
            val s = repo.settingsRepo.settings.value
            _homePeriod.value = s.defaultHomePeriod
            _isAppLocked.value = s.appLockPin.isNotBlank()
            recomputeCalculator(s)
            _tradeDraft.value = _tradeDraft.value.copy(
                accountId = s.defaultAccountId,
                instrument = s.defaultInstrument,
                side = s.defaultSide,
                strategy = s.defaultStrategy,
            )
            _isReady.value = true
        }
    }

    override fun onCleared() {
        billingManager?.endConnection()
        super.onCleared()
    }

    val uiState: StateFlow<MainUiState> = combine(
        _isReady,
        repo.settingsRepo.settings,
        repo.accounts,
        repo.cashMovements,
        repo.instruments,
    ) { ready, settings, accounts, cash, instruments ->
        PartialStateA(ready, settings, accounts, cash, instruments)
    }.combine(
        combine(
            repo.trades,
            repo.tradeLegs,
            repo.tags,
            repo.checklistItems,
            repo.dailyReviews,
        ) { trades, legs, tags, checklist, reviews ->
            PartialStateB(trades, legs, tags, checklist, reviews)
        }
    ) { a, b -> a to b }
        .combine(
            combine(
                repo.riskRules,
                repo.consents,
                repo.lessonProgress,
                repo.brokerProfiles,
            ) { rules, consents, progress, profiles ->
                PartialStateC(rules, consents, progress, profiles)
            }
        ) { (a, b), c -> Triple(a, b, c) }
        .combine(
            combine(
                _homePeriod,
                _statsPeriod,
                _selectedAccountFilterId,
                _syncStatus,
                _syncError,
            ) { hp, sp, accFilter, syncSt, syncErr ->
                PartialStateD(hp, sp, accFilter, syncSt, syncErr)
            }
        ) { (a, b, c), d -> Quad(a, b, c, d) }
        .combine(
            combine(_bannerMessage, _recentlyDeletedTradeId) { banner, delId -> banner to delId }
        ) { q, (banner, delId) ->
            val settings = q.a.settings
            val zone = runCatching { ZoneId.of(settings.timezoneId) }.getOrElse { ZoneId.systemDefault() }
            val allTrades = q.b.trades
            val filteredAccountTrades = if (q.d.selectedAccountFilterId != null && !settings.combinedAccountView) {
                allTrades.filter { it.accountId == q.d.selectedAccountFilterId }
            } else {
                allTrades
            }

            val homeFiltered = filterByHomePeriod(filteredAccountTrades, q.d.homePeriod, zone, settings.rolloverHour)
            val statsFiltered = filterByStatsPeriod(filteredAccountTrades, q.d.statsPeriod, zone)

            val asiaRange = settings.asiaStartHour..settings.asiaEndHour
            val londonRange = settings.londonStartHour..settings.londonEndHour

            val homeComputed = TradeStatsCalculator.computeStats(homeFiltered, zone, asiaRange, londonRange)
            val fullComputed = TradeStatsCalculator.computeStats(statsFiltered, zone, asiaRange, londonRange)

            val riskStatus = computeRiskStatus(allTrades, q.c.rules, zone, settings.rolloverHour)
            val monthStart = LocalDate.now(zone).withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val monthlyUsed = allTrades.count { !it.demo && it.openedAtMs >= monthStart }

            MainUiState(
                isReady = q.a.ready,
                settings = settings,
                accounts = q.a.accounts,
                cashMovements = q.a.cash,
                instruments = q.a.instruments,
                trades = allTrades,
                tradeLegs = q.b.legs,
                tags = q.b.tags,
                checklistItems = q.b.checklist,
                dailyReviews = q.b.reviews,
                riskRules = q.c.rules,
                consents = q.c.consents,
                lessonProgress = q.c.progress.associateBy { it.lessonId },
                brokerProfiles = q.c.profiles,
                homePeriod = q.d.homePeriod,
                statsPeriod = q.d.statsPeriod,
                selectedAccountFilterId = q.d.selectedAccountFilterId,
                homeStats = homeComputed,
                fullStats = fullComputed,
                riskStatus = riskStatus,
                monthlyTradesUsed = monthlyUsed,
                demoTradesCount = allTrades.count { it.demo },
                syncStatus = q.d.syncStatus,
                syncError = q.d.syncError,
                bannerMessage = banner,
                recentlyDeletedTradeId = delId,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), MainUiState())

    fun unlockAppWithPin(pin: String): Boolean {
        val expected = uiState.value.settings.appLockPin
        if (expected.isBlank() || pin == expected) {
            _isAppLocked.value = false
            return true
        }
        return false
    }

    fun lockApp() {
        if (uiState.value.settings.appLockPin.isNotBlank()) {
            _isAppLocked.value = true
        }
    }

    fun setHomePeriod(period: HomePeriod) {
        _homePeriod.value = period
    }

    fun setStatsPeriod(period: StatsPeriod) {
        _statsPeriod.value = period
    }

    fun setSelectedAccountFilter(accountId: String?) {
        _selectedAccountFilterId.value = accountId
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun openPaywall(trigger: String) {
        analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.PAYWALL_VIEWED, trigger)
        _showPaywallTrigger.value = trigger
    }

    fun dismissPaywall() {
        _showPaywallTrigger.value = null
    }

    fun postBanner(message: String) {
        _bannerMessage.value = message
    }

    fun purchasePlan(activity: Activity?, planTier: String) {
        if (planTier == "free") {
            switchToFreeMode()
            return
        }
        val bm = billingManager
        if (bm == null) {
            activatePlan(planTier)
            return
        }
        bm.launchSubscriptionPurchase(
            activity = activity,
            planId = planTier,
            onDebugPreviewFallback = { previewTier ->
                activatePlan(previewTier)
            },
        )
    }

    fun switchToFreeMode() {
        viewModelScope.launch {
            repo.settingsRepo.update {
                it.copy(
                    planTier = "free",
                    renewalEpochMs = null,
                    syncEnabled = false,
                )
            }
            _showPaywallTrigger.value = null
            _bannerMessage.value = "Free mode active."
        }
    }

    fun activatePlan(planTier: String) {
        if (planTier == "free") {
            switchToFreeMode()
            return
        }
        viewModelScope.launch {
            val isTrial = planTier == AppConfig.SUB_PRODUCT_YEARLY || planTier == AppConfig.SUB_PRODUCT_MONTHLY
            val renewal = System.currentTimeMillis() + AppConfig.TRIAL_DAYS * 86_400_000L
            repo.settingsRepo.update {
                it.copy(
                    planTier = planTier,
                    renewalEpochMs = renewal,
                )
            }
            if (isTrial) analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.TRIAL_STARTED)
            analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.SUBSCRIPTION_STARTED, planTier)
            _showPaywallTrigger.value = null
            _bannerMessage.value = "7-day free trial started. Pro unlocked."
        }
    }

    fun restorePurchases() {
        viewModelScope.launch {
            val restoredPlan = billingManager?.restoreSubscriptions()
            if (restoredPlan != null) {
                repo.settingsRepo.update {
                    it.copy(planTier = restoredPlan)
                }
                _showPaywallTrigger.value = null
                _bannerMessage.value = "Active Pro subscription restored."
            } else {
                _bannerMessage.value = if (uiState.value.settings.isPro) {
                    "Active Pro plan restored."
                } else {
                    "No prior subscription found on this Google Play account."
                }
            }
        }
    }

    fun completeFirstLaunch(localOnly: Boolean) {
        viewModelScope.launch {
            repo.settingsRepo.update {
                it.copy(
                    hasCompletedFirstLaunch = true,
                    localOnlyMode = localOnly,
                )
            }
        }
    }

    fun acceptConsentsAndRisk(
        isAdult: Boolean,
        acceptedTerms: Boolean,
        analyticsOptIn: Boolean,
        crashOptIn: Boolean,
    ) {
        viewModelScope.launch {
            repo.settingsRepo.update {
                it.copy(
                    isAdultConfirmed = isAdult,
                    termsAcceptedVersion = if (acceptedTerms) AppConfig.LEGAL_VERSION else "",
                    riskDisclosureAcceptedVersion = AppConfig.LEGAL_VERSION,
                    analyticsOptIn = analyticsOptIn,
                    crashReportsOptIn = crashOptIn,
                )
            }
            if (acceptedTerms) {
                repo.recordConsent("terms", AppConfig.LEGAL_VERSION)
                repo.recordConsent("privacy", AppConfig.LEGAL_VERSION)
            }
            repo.recordConsent("risk_disclosure", AppConfig.LEGAL_VERSION)
        }
    }

    fun completeOnboarding(currency: String, startingBalance: Double, defaultInstrument: String, defaultRiskPct: Double) {
        viewModelScope.launch {
            val existingAcc = uiState.value.accounts.firstOrNull { it.id == "acc_default" } ?: uiState.value.accounts.firstOrNull()
            if (existingAcc != null) {
                repo.saveAccount(existingAcc.copy(currency = currency, startingBalance = startingBalance, updatedAtMs = System.currentTimeMillis()))
            }
            val symbol = when (currency) {
                "EUR" -> "€"
                "GBP" -> "£"
                "ZAR" -> "R"
                "JPY" -> "¥"
                else -> "$"
            }
            repo.settingsRepo.update {
                it.copy(
                    hasCompletedOnboarding = true,
                    defaultInstrument = defaultInstrument,
                    defaultRiskPercent = defaultRiskPct,
                    currencySymbol = symbol,
                )
            }
            _calcState.value = _calcState.value.copy(
                instrumentSymbol = defaultInstrument,
                balanceText = startingBalance.toInt().toString(),
                riskText = defaultRiskPct.toString(),
            )
            recomputeCalculator(repo.settingsRepo.settings.value)
            analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.ONBOARDING_COMPLETED)
        }
    }

    fun loadSampleData() {
        viewModelScope.launch {
            val accId = uiState.value.accounts.firstOrNull()?.id ?: "acc_default"
            repo.loadSampleData(accId)
            repo.settingsRepo.update { it.copy(hasCompletedOnboarding = true) }
            analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.DEMO_LOADED)
            _bannerMessage.value = "Loaded 60 demo trades (labeled DEMO)."
        }
    }

    fun clearDemoData() {
        viewModelScope.launch {
            repo.clearDemoData()
            _bannerMessage.value = "Demo trades removed."
        }
    }

    fun toggleHideBalances() {
        viewModelScope.launch {
            repo.settingsRepo.update { it.copy(hideBalances = !it.hideBalances) }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            val next = repo.settingsRepo.update(transform)
            recomputeCalculator(next)
        }
    }

    fun resetTradingDefaults() {
        viewModelScope.launch {
            repo.settingsRepo.resetTradingDefaults()
            _bannerMessage.value = "Trading defaults reset."
        }
    }

    fun resetAppearance() {
        viewModelScope.launch {
            repo.settingsRepo.resetAppearance()
            _bannerMessage.value = "Appearance reset."
        }
    }

    // Calculator
    fun updateCalculator(
        instrumentSymbol: String? = null,
        balanceText: String? = null,
        riskText: String? = null,
        useFixedRisk: Boolean? = null,
        entryText: String? = null,
        stopText: String? = null,
        targetText: String? = null,
        conversionRateText: String? = null,
        changedField: String = "",
    ) {
        val current = _calcState.value
        val nextSymbol = instrumentSymbol ?: current.instrumentSymbol
        val instChanged = instrumentSymbol != null && instrumentSymbol != current.instrumentSymbol
        val preset = InstrumentPresets.findBySymbol(nextSymbol, uiState.value.instruments)

        val nextEntry = if (instChanged && entryText == null) {
            when (preset.symbol) {
                "USDJPY", "GBPJPY" -> "149.500"
                "XAUUSD" -> "2350.00"
                "US30" -> "39250.00"
                "BTCUSDT" -> "65000.00"
                "AAPL" -> "185.00"
                else -> "1.08500"
            }
        } else entryText ?: current.entryText

        val nextStop = if (instChanged && stopText == null) {
            when (preset.symbol) {
                "USDJPY", "GBPJPY" -> "149.000"
                "XAUUSD" -> "2345.00"
                "US30" -> "39200.00"
                "BTCUSDT" -> "64500.00"
                "AAPL" -> "182.50"
                else -> "1.08300"
            }
        } else stopText ?: current.stopText

        val nextTarget = if (instChanged && targetText == null) {
            when (preset.symbol) {
                "USDJPY", "GBPJPY" -> "150.500"
                "XAUUSD" -> "2360.00"
                "US30" -> "39350.00"
                "BTCUSDT" -> "66000.00"
                "AAPL" -> "190.00"
                else -> "1.08900"
            }
        } else targetText ?: current.targetText

        val nextConv = if (instChanged && conversionRateText == null) {
            val e = nextEntry.toDoubleOrNull() ?: 1.0
            val accCur = uiState.value.accounts.firstOrNull()?.currency ?: "USD"
            String.format(java.util.Locale.US, "%.6f", PositionSizeCalculator.defaultConversionRate(accCur, preset.quoteCurrency, e))
        } else conversionRateText ?: current.conversionRateText

        _calcState.value = current.copy(
            instrumentSymbol = nextSymbol,
            balanceText = balanceText ?: current.balanceText,
            riskText = riskText ?: current.riskText,
            useFixedRisk = useFixedRisk ?: current.useFixedRisk,
            entryText = nextEntry,
            stopText = nextStop,
            targetText = nextTarget,
            conversionRateText = nextConv,
            lastChangedField = changedField,
        )
        recomputeCalculator(uiState.value.settings)
    }

    private fun recomputeCalculator(settings: AppSettings) {
        val st = _calcState.value
        val preset = InstrumentPresets.findBySymbol(st.instrumentSymbol, uiState.value.instruments)
        val accCur = uiState.value.accounts.firstOrNull { it.id == settings.defaultAccountId }?.currency ?: "USD"
        val balance = st.balanceText.toDoubleOrNull() ?: 0.0
        val riskVal = st.riskText.toDoubleOrNull() ?: 0.0
        val entry = st.entryText.toDoubleOrNull() ?: 0.0
        val stop = st.stopText.toDoubleOrNull() ?: 0.0
        val target = st.targetText.toDoubleOrNull()
        val rate = st.conversionRateText.toDoubleOrNull() ?: 1.0

        val res = PositionSizeCalculator.calculate(
            PositionSizeInput(
                balance = balance,
                accountCurrency = accCur,
                riskPercent = if (st.useFixedRisk) 1.0 else riskVal,
                fixedRiskAmount = if (st.useFixedRisk) riskVal else null,
                entryPrice = entry,
                stopLossPrice = stop,
                takeProfitPrice = target,
                instrument = preset,
                quoteToAccountRate = rate,
                lotRoundingStep = settings.lotRoundingStep,
            )
        )
        _calcState.value = st.copy(result = res)
    }

    // Trade Draft & CRUD
    fun startNewTradeDraft(prefillFromCalculator: Boolean = false) {
        val s = uiState.value.settings
        if (prefillFromCalculator) {
            val c = _calcState.value
            val isLong = (c.entryText.toDoubleOrNull() ?: 1.0) >= (c.stopText.toDoubleOrNull() ?: 0.0)
            _tradeDraft.value = TradeDraft(
                accountId = s.defaultAccountId,
                instrument = c.instrumentSymbol,
                side = if (isLong) "LONG" else "SHORT",
                entryText = c.entryText,
                stopText = c.stopText,
                targetText = c.targetText,
                sizeText = if (c.result.isValid) c.result.positionSize.toString() else "0.10",
                strategy = s.defaultStrategy,
            )
        } else {
            val inst = InstrumentPresets.findBySymbol(s.defaultInstrument, uiState.value.instruments)
            _tradeDraft.value = TradeDraft(
                accountId = s.defaultAccountId,
                instrument = s.defaultInstrument,
                side = s.defaultSide,
                feesText = (inst.defaultCommission * 0.5).toString(),
                strategy = s.defaultStrategy,
            )
        }
    }

    fun loadTradeIntoDraft(trade: TradeEntity) {
        _tradeDraft.value = TradeDraft(
            editingTradeId = trade.id,
            accountId = trade.accountId,
            instrument = trade.instrument,
            side = trade.side,
            entryText = trade.entryPrice.toString(),
            stopText = trade.stopLoss?.toString().orEmpty(),
            targetText = trade.takeProfit?.toString().orEmpty(),
            exitText = trade.exitPrice?.toString().orEmpty(),
            sizeText = trade.size.toString(),
            feesText = trade.fees.toString(),
            swapText = trade.swap.toString(),
            strategy = trade.strategy.orEmpty(),
            mistakeTags = trade.mistakeTagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            setupTags = trade.setupTagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            emotion = trade.emotion,
            confidence = trade.confidence,
            followedPlan = trade.followedPlan,
            notes = trade.notes,
            screenshotUris = trade.screenshotUrisCsv.split("|").filter { it.isNotBlank() },
            isOpen = trade.closedAtMs == null,
        )
    }

    fun updateDraft(transform: (TradeDraft) -> TradeDraft) {
        _tradeDraft.value = transform(_tradeDraft.value)
    }

    fun saveDraftTrade(): Result<TradeEntity> {
        val state = uiState.value
        val s = state.settings
        val d = _tradeDraft.value

        if (d.editingTradeId == null && !s.isPro && state.monthlyTradesUsed >= AppConfig.FREE_MONTHLY_TRADE_LIMIT) {
            openPaywall("trade_limit")
            return Result.failure(IllegalStateException("Monthly free limit of 30 trades reached."))
        }

        val entry = d.entryText.toDoubleOrNull()
        val size = d.sizeText.toDoubleOrNull()
        val stop = d.stopText.toDoubleOrNull()
        val target = d.targetText.toDoubleOrNull()
        val exit = d.exitText.toDoubleOrNull()
        val fees = d.feesText.toDoubleOrNull() ?: 0.0
        val swap = d.swapText.toDoubleOrNull() ?: 0.0

        if (entry == null || entry <= 0.0) return Result.failure(IllegalArgumentException("Enter a valid entry price."))
        if (size == null || size <= 0.0) return Result.failure(IllegalArgumentException("Enter a valid position size."))
        if (s.requireStopLoss && (stop == null || stop <= 0.0)) {
            return Result.failure(IllegalArgumentException("Stop loss is required by your Trading Defaults."))
        }

        val now = System.currentTimeMillis()
        val tradeId = d.editingTradeId ?: "tr_${UUID.randomUUID()}"
        val inst = InstrumentPresets.findBySymbol(d.instrument, state.instruments)
        val accCur = state.accounts.firstOrNull { it.id == d.accountId }?.currency ?: "USD"
        val convRate = PositionSizeCalculator.defaultConversionRate(accCur, inst.quoteCurrency, entry)

        val closedMs = if (!d.isOpen && exit != null && exit > 0.0) now else null
        val baseTrade = TradeEntity(
            id = tradeId,
            accountId = d.accountId,
            instrument = d.instrument.uppercase(),
            side = d.side,
            entryPrice = entry,
            exitPrice = exit,
            stopLoss = stop,
            takeProfit = target,
            size = size,
            fees = fees,
            swap = swap,
            strategy = d.strategy.ifBlank { null },
            mistakeTagsCsv = d.mistakeTags.joinToString(", "),
            setupTagsCsv = d.setupTags.joinToString(", "),
            emotion = d.emotion,
            confidence = d.confidence,
            followedPlan = d.followedPlan,
            checklistScore = if (state.checklistItems.any { it.enabled }) {
                val enabledCount = state.checklistItems.count { it.enabled }.coerceAtLeast(1)
                ((d.checkedChecklistIds.size.toDouble() / enabledCount) * 100).toInt().coerceIn(0, 100)
            } else null,
            notes = d.notes,
            screenshotUrisCsv = d.screenshotUris.take(if (s.isPro) 10 else AppConfig.FREE_SCREENSHOT_LIMIT).joinToString("|"),
            openedAtMs = state.trades.firstOrNull { it.id == tradeId }?.openedAtMs ?: now,
            closedAtMs = closedMs,
            updatedAtMs = now,
        )

        val computed = TradeStatsCalculator.computeTradeMetrics(
            baseTrade,
            emptyList(),
            inst,
            convRate,
        )

        val legs = mutableListOf(TradeLegEntity("${tradeId}_e1", tradeId, "ENTRY", entry, size, computed.openedAtMs))
        if (exit != null && closedMs != null) {
            legs.add(TradeLegEntity("${tradeId}_x1", tradeId, "EXIT", exit, size, closedMs))
        }

        viewModelScope.launch {
            repo.saveTradeWithLegs(computed, legs)
            if (s.rememberLastValues) {
                repo.settingsRepo.update {
                    it.copy(
                        defaultAccountId = d.accountId,
                        defaultInstrument = d.instrument,
                        defaultSide = d.side,
                        defaultStrategy = d.strategy,
                    )
                }
            }
            if (d.editingTradeId == null) {
                analytics.logEvent(s.analyticsOptIn, AnalyticsEvents.TRADE_ADDED)
            }
            if (closedMs != null) {
                analytics.logEvent(s.analyticsOptIn, AnalyticsEvents.TRADE_CLOSED)
            }
            startNewTradeDraft()
        }
        return Result.success(computed)
    }

    fun addPartialExitOrLeg(tradeId: String, legType: String, price: Double, size: Double) {
        viewModelScope.launch {
            val state = uiState.value
            val trade = state.trades.firstOrNull { it.id == tradeId } ?: return@launch
            val existingLegs = state.tradeLegs.filter { it.tradeId == tradeId }.ifEmpty {
                listOf(TradeLegEntity("${tradeId}_e0", tradeId, "ENTRY", trade.entryPrice, trade.size, trade.openedAtMs))
            }
            val newLeg = TradeLegEntity(
                id = "${tradeId}_${UUID.randomUUID()}",
                tradeId = tradeId,
                type = legType,
                price = price,
                size = size,
                timestampMs = System.currentTimeMillis(),
            )
            val allLegs = existingLegs + newLeg
            val inst = InstrumentPresets.findBySymbol(trade.instrument, state.instruments)
            val accCur = state.accounts.firstOrNull { it.id == trade.accountId }?.currency ?: "USD"
            val convRate = PositionSizeCalculator.defaultConversionRate(accCur, inst.quoteCurrency, trade.entryPrice)

            val updated = TradeStatsCalculator.computeTradeMetrics(
                trade.copy(updatedAtMs = System.currentTimeMillis()),
                allLegs,
                inst,
                convRate,
            )
            repo.saveTradeWithLegs(updated, allLegs)
            if (updated.closedAtMs != null) {
                analytics.logEvent(state.settings.analyticsOptIn, AnalyticsEvents.TRADE_CLOSED)
            }
        }
    }

    fun closeTradeAtPrice(tradeId: String, exitPrice: Double) {
        viewModelScope.launch {
            val state = uiState.value
            val trade = state.trades.firstOrNull { it.id == tradeId } ?: return@launch
            val inst = InstrumentPresets.findBySymbol(trade.instrument, state.instruments)
            val accCur = state.accounts.firstOrNull { it.id == trade.accountId }?.currency ?: "USD"
            val convRate = PositionSizeCalculator.defaultConversionRate(accCur, inst.quoteCurrency, trade.entryPrice)
            val now = System.currentTimeMillis()
            val updated = TradeStatsCalculator.computeTradeMetrics(
                trade.copy(exitPrice = exitPrice, closedAtMs = now, updatedAtMs = now),
                emptyList(),
                inst,
                convRate,
            )
            val legs = state.tradeLegs.filter { it.tradeId == tradeId } +
                TradeLegEntity("${tradeId}_x_${now}", tradeId, "EXIT", exitPrice, trade.size, now)
            repo.saveTradeWithLegs(updated, legs)
            analytics.logEvent(state.settings.analyticsOptIn, AnalyticsEvents.TRADE_CLOSED)
        }
    }

    fun deleteTradeWithUndo(tradeId: String) {
        viewModelScope.launch {
            repo.softDeleteTrade(tradeId)
            _recentlyDeletedTradeId.value = tradeId
        }
    }

    fun undoDeleteTrade() {
        val id = _recentlyDeletedTradeId.value ?: return
        viewModelScope.launch {
            repo.restoreTrade(id)
            _recentlyDeletedTradeId.value = null
        }
    }

    fun dismissUndo() {
        _recentlyDeletedTradeId.value = null
    }

    fun bulkDeleteTrades(ids: Set<String>) {
        viewModelScope.launch {
            ids.forEach { repo.softDeleteTrade(it) }
            _bannerMessage.value = "Deleted ${ids.size} trades."
        }
    }

    fun bulkTagStrategy(ids: Set<String>, strategy: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            uiState.value.trades.filter { it.id in ids }.forEach { t ->
                val legs = uiState.value.tradeLegs.filter { it.tradeId == t.id }
                repo.saveTradeWithLegs(t.copy(strategy = strategy, updatedAtMs = now), legs)
            }
            _bannerMessage.value = "Updated ${ids.size} trades."
        }
    }

    fun saveDailyReview(dateKey: String, followedPlan: Boolean, biggestMistake: String, tomorrowNote: String, promptId: String, promptAnswer: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = "rev_${dateKey.replace('-', '_')}"
            repo.saveDailyReview(
                DailyReviewEntity(
                    id = id,
                    dateKey = dateKey,
                    followedPlan = followedPlan,
                    biggestMistake = biggestMistake,
                    tomorrowNote = tomorrowNote,
                    promptId = promptId,
                    promptAnswer = promptAnswer,
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            )
            _bannerMessage.value = "Daily review saved."
        }
    }

    // Accounts, Instruments, Tags, Rules
    fun saveAccount(account: AccountEntity) {
        viewModelScope.launch { repo.saveAccount(account) }
    }

    fun addCashMovement(accountId: String, type: String, amount: Double, note: String) {
        viewModelScope.launch {
            repo.dao.upsertCashMovement(
                CashMovementEntity(
                    id = "cm_${UUID.randomUUID()}",
                    accountId = accountId,
                    type = type,
                    amount = amount,
                    timestampMs = System.currentTimeMillis(),
                    note = note,
                )
            )
        }
    }

    fun saveInstrument(inst: InstrumentEntity) {
        viewModelScope.launch { repo.dao.upsertInstrument(inst) }
    }

    fun resetInstrumentPresets() {
        viewModelScope.launch { repo.dao.upsertInstruments(InstrumentPresets.defaultInstruments) }
    }

    fun saveTag(tag: TagEntity) {
        viewModelScope.launch { repo.dao.upsertTag(tag) }
    }

    fun deleteTag(id: String) {
        viewModelScope.launch { repo.dao.deleteTag(id) }
    }

    fun saveChecklistItem(item: ChecklistItemEntity) {
        viewModelScope.launch { repo.dao.upsertChecklistItem(item) }
    }

    fun deleteChecklistItem(id: String) {
        viewModelScope.launch { repo.dao.deleteChecklistItem(id) }
    }

    fun saveRiskRule(rule: RiskRuleEntity) {
        viewModelScope.launch { repo.dao.upsertRiskRule(rule) }
    }

    // Learn
    fun markLessonOpened(lessonId: String) {
        viewModelScope.launch {
            val existing = uiState.value.lessonProgress[lessonId]
            if (existing == null || existing.status == "UNREAD") {
                repo.dao.upsertLessonProgress(
                    LessonProgressEntity(
                        lessonId = lessonId,
                        status = "IN_PROGRESS",
                        quizScore = existing?.quizScore,
                        bookmarked = existing?.bookmarked ?: false,
                    )
                )
            }
            analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.LESSON_OPENED, lessonId)
        }
    }

    fun completeLessonQuiz(lesson: Lesson, score: Int) {
        viewModelScope.launch {
            val existing = uiState.value.lessonProgress[lesson.id]
            repo.dao.upsertLessonProgress(
                LessonProgressEntity(
                    lessonId = lesson.id,
                    status = "COMPLETED",
                    quizScore = score,
                    bookmarked = existing?.bookmarked ?: false,
                )
            )
            analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.QUIZ_COMPLETED, lesson.id)
            analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.LESSON_COMPLETED, lesson.id)
        }
    }

    fun toggleLessonBookmark(lessonId: String) {
        viewModelScope.launch {
            val existing = uiState.value.lessonProgress[lessonId]
            repo.dao.upsertLessonProgress(
                LessonProgressEntity(
                    lessonId = lessonId,
                    status = existing?.status ?: "UNREAD",
                    quizScore = existing?.quizScore,
                    bookmarked = !(existing?.bookmarked ?: false),
                )
            )
        }
    }

    // Import & Export
    fun previewCsvImport(rawContent: String, customMapping: CsvColumnMapping? = null) {
        val state = uiState.value
        val accId = state.settings.defaultAccountId
        analytics.logEvent(state.settings.analyticsOptIn, AnalyticsEvents.IMPORT_STARTED)
        _importPreview.value = CsvImporter.parse(
            rawContent = rawContent,
            accountId = accId,
            existingTrades = state.trades,
            brokerOffsetHours = state.settings.brokerUtcOffsetHours,
            customMapping = customMapping,
        )
    }

    fun confirmCsvImport(): Int {
        val preview = _importPreview.value ?: return 0
        val count = preview.allParsedTrades.size
        viewModelScope.launch {
            if (count > 0) {
                repo.dao.upsertTrades(preview.allParsedTrades)
                analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.IMPORT_SUCCEEDED)
            } else {
                analytics.logEvent(uiState.value.settings.analyticsOptIn, AnalyticsEvents.IMPORT_FAILED)
            }
            _importPreview.value = null
        }
        return count
    }

    fun clearImportPreview() {
        _importPreview.value = null
        _importParseState.value = ImportParseUiState.Idle
    }

    fun resetImportParseState() {
        _importParseState.value = ImportParseUiState.Idle
    }

    fun importFromScreenshots(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val state = uiState.value
        analytics.logEvent(state.settings.analyticsOptIn, AnalyticsEvents.IMPORT_STARTED, "screenshot")
        viewModelScope.launch {
            _importParseState.value = ImportParseUiState.Loading("Reading ${uris.size} screenshot(s)...")
            try {
                val bitmaps = withContext(Dispatchers.IO) {
                    uris.take(4).mapNotNull { MultiFormatTradeImporter.decodeScaledBitmap(context, it) }
                }
                if (bitmaps.isEmpty()) {
                    _importParseState.value = ImportParseUiState.Error("Could not decode the selected images.")
                    return@launch
                }
                val (sourceBroker, rows) = MarketDataAiService.extractTradesFromBitmaps(bitmaps, "broker trade screenshot")
                val preview = MultiFormatTradeImporter.fromExtractedRows(
                    rows = rows,
                    sourceLabel = "$sourceBroker (Screenshot Vision)",
                    accountId = state.settings.defaultAccountId,
                    existingTrades = state.trades,
                )
                _importPreview.value = preview
                _importParseState.value = if (preview.allParsedTrades.isNotEmpty()) {
                    ImportParseUiState.Success("Extracted ${preview.allParsedTrades.size} trade(s) from $sourceBroker.")
                } else {
                    ImportParseUiState.Error("No completed or active trade details detected in those screenshots.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("TracerViewModel", "Screenshot extraction timed out", e)
                _importParseState.value = ImportParseUiState.Error("Screenshot analysis timed out. Please retry with fewer or clearer images.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("TracerViewModel", "Screenshot extraction failed", e)
                _importParseState.value = ImportParseUiState.Error(e.localizedMessage ?: "Screenshot parsing failed.")
            }
        }
    }

    fun importFromPdfStatement(context: Context, uri: Uri) {
        val state = uiState.value
        analytics.logEvent(state.settings.analyticsOptIn, AnalyticsEvents.IMPORT_STARTED, "pdf")
        viewModelScope.launch {
            _importParseState.value = ImportParseUiState.Loading("Rendering PDF statement pages...")
            try {
                val pages = withContext(Dispatchers.IO) {
                    MultiFormatTradeImporter.renderPdfPages(context, uri)
                }
                if (pages.isEmpty()) {
                    _importParseState.value = ImportParseUiState.Error("Unable to read pages from this PDF document.")
                    return@launch
                }
                _importParseState.value = ImportParseUiState.Loading("Extracting trades from ${pages.size} PDF page(s)...")
                val (sourceBroker, rows) = MarketDataAiService.extractTradesFromBitmaps(pages, "PDF brokerage statement")
                val preview = MultiFormatTradeImporter.fromExtractedRows(
                    rows = rows,
                    sourceLabel = "$sourceBroker (PDF Statement)",
                    accountId = state.settings.defaultAccountId,
                    existingTrades = state.trades,
                )
                _importPreview.value = preview
                _importParseState.value = if (preview.allParsedTrades.isNotEmpty()) {
                    ImportParseUiState.Success("Parsed ${preview.allParsedTrades.size} trade(s) from PDF statement.")
                } else {
                    ImportParseUiState.Error("No trade rows found in the first ${pages.size} pages of this PDF.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("TracerViewModel", "PDF extraction timed out", e)
                _importParseState.value = ImportParseUiState.Error("PDF statement analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("TracerViewModel", "PDF extraction failed", e)
                _importParseState.value = ImportParseUiState.Error(e.localizedMessage ?: "PDF statement parsing failed.")
            }
        }
    }

    fun importFromRawTextOrJson(rawText: String, allowAiParse: Boolean = true) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            _importParseState.value = ImportParseUiState.Error("Paste broker text, CSV, JSON, or an execution alert first.")
            return
        }
        val state = uiState.value
        analytics.logEvent(state.settings.analyticsOptIn, AnalyticsEvents.IMPORT_STARTED, "text_json")
        val localPreview = MultiFormatTradeImporter.parseQuickPasteOrStructured(
            rawText = trimmed,
            accountId = state.settings.defaultAccountId,
            existingTrades = state.trades,
            brokerOffsetHours = state.settings.brokerUtcOffsetHours,
        )
        if (localPreview.allParsedTrades.isNotEmpty() || !allowAiParse) {
            _importPreview.value = localPreview
            _importParseState.value = if (localPreview.allParsedTrades.isNotEmpty()) {
                ImportParseUiState.Success("Ready to import ${localPreview.allParsedTrades.size} trade(s) (${localPreview.detectedFormat}).")
            } else {
                ImportParseUiState.Error("No structured trades found in text.")
            }
            return
        }

        viewModelScope.launch {
            _importParseState.value = ImportParseUiState.Loading("Parsing unstructured broker text with AI...")
            try {
                val (sourceBroker, rows) = MarketDataAiService.extractTradesFromUnstructuredText(trimmed)
                val preview = MultiFormatTradeImporter.fromExtractedRows(
                    rows = rows,
                    sourceLabel = "$sourceBroker (AI Text Parse)",
                    accountId = state.settings.defaultAccountId,
                    existingTrades = state.trades,
                )
                _importPreview.value = preview
                _importParseState.value = if (preview.allParsedTrades.isNotEmpty()) {
                    ImportParseUiState.Success("Parsed ${preview.allParsedTrades.size} trade(s) from text.")
                } else {
                    ImportParseUiState.Error("Could not detect structured trades in pasted text.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("TracerViewModel", "Text AI extraction timed out", e)
                _importParseState.value = ImportParseUiState.Error("Text analysis timed out. Try CSV or shorter blocks.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("TracerViewModel", "Text AI extraction failed", e)
                _importParseState.value = ImportParseUiState.Error(e.localizedMessage ?: "Text parsing failed.")
            }
        }
    }

    fun setMarketRegime(regime: MarketRegime) {
        _marketRegime.value = regime
    }

    fun runInstitutionalDeskBrief(taxRatePct: Double, inflationCpiPct: Double, tBillYieldPct: Double) {
        val state = uiState.value
        val s = state.settings
        val activeAcc = state.accounts.firstOrNull { it.id == s.defaultAccountId } ?: state.accounts.firstOrNull()
        val capBase = (activeAcc?.startingBalance ?: 10_000.0) + state.fullStats.totalPnl
        val eco = MacroRiskEngine.computeRealEconomyAudit(
            trades = state.trades,
            capitalBase = capBase.coerceAtLeast(100.0),
            taxRatePct = taxRatePct,
            inflationCpiPct = inflationCpiPct,
            tBillYieldPct = tBillYieldPct,
        )
        val corr = MacroRiskEngine.auditMacroExposure(state.trades)
        val regime = _marketRegime.value

        val prompt = buildString {
            appendLine("You are an institutional Wall Street multi-asset risk manager reviewing a trader's journal metrics.")
            appendLine("Give 4 crisp bullet points in plain text (NO markdown hashtags, NO emojis, max 190 words total) addressing:")
            appendLine("1) Current-economy friction (fees/swaps, short-term taxes, CPI/T-bill hurdle)")
            appendLine("2) Macro volatility regime sizing adjustment")
            appendLine("3) Correlated factor concentration risk")
            appendLine("4) Single highest-leverage execution rule to protect and compound capital.")
            appendLine()
            appendLine("DATA:")
            appendLine("Closed Trades: ${state.fullStats.closedTradesCount}, Open: ${state.fullStats.openTradesCount}")
            appendLine("Win Rate: ${String.format(Locale.US, "%.1f%%", state.fullStats.winRatePct)}, Expectancy: ${String.format(Locale.US, "%+.2fR", state.fullStats.expectancyR)}")
            appendLine("Profit Factor: ${state.fullStats.profitFactor ?: "N/A"}, Max Drawdown: ${String.format(Locale.US, "-%.2fR", state.fullStats.maxDrawdownR)}")
            appendLine("Plan Adherence: ${String.format(Locale.US, "%.1f%%", state.fullStats.planAdherencePct)}")
            appendLine("Pre-Tax P&L: ${String.format(Locale.US, "%+.2f", eco.preTaxNetPnl)}, Fee+Swap Drag: ${String.format(Locale.US, "%.2f", eco.totalFeeAndSwapDrag)} (${String.format(Locale.US, "%.1f%%", eco.feeDragPctOfGrossWin)} of gross wins)")
            appendLine("After-Tax Return: ${String.format(Locale.US, "%+.2f%%", eco.afterTaxReturnPct)} vs T-Bill ${String.format(Locale.US, "%.2f%%", tBillYieldPct)} and CPI ${String.format(Locale.US, "%.1f%%", inflationCpiPct)}")
            appendLine("Active Regime: ${regime.title} (size scalar ${regime.sizeMultiplier}x)")
            appendLine("Top Macro Bucket: ${corr.buckets.firstOrNull()?.let { "${it.factorName} ${it.directionalBias} (${it.tradesCount} trades, ${String.format(Locale.US, "%.0f%%", it.sharePct)})" } ?: "None"}")
            appendLine("Top Mistakes: ${state.fullStats.byMistake.take(3).joinToString { "${it.label}=${String.format(Locale.US, "%+.1fR", it.totalR)}" }.ifBlank { "None logged" }}")
        }

        viewModelScope.launch {
            _deskBriefState.value = DeskBriefUiState.Loading
            try {
                val resultText = MarketDataAiService.streamInstitutionalDeskBrief(prompt) { partial ->
                    _deskBriefState.value = DeskBriefUiState.Streaming(partial)
                }
                if (resultText.isNotBlank()) {
                    _deskBriefState.value = DeskBriefUiState.Success(resultText)
                } else {
                    _deskBriefState.value = DeskBriefUiState.Error("Desk briefing returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("TracerViewModel", "Desk brief timed out", e)
                _deskBriefState.value = DeskBriefUiState.Error("Risk desk analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("TracerViewModel", "Desk brief failed", e)
                _deskBriefState.value = DeskBriefUiState.Error(e.localizedMessage ?: "Risk desk briefing failed.")
            }
        }
    }

    fun exportAndShareInstantPdf(context: Context) {
        val state = uiState.value
        val s = state.settings
        val activeAcc = state.accounts.firstOrNull { it.id == s.defaultAccountId } ?: state.accounts.firstOrNull()
        val capBase = ((activeAcc?.startingBalance ?: 10_000.0) + state.fullStats.totalPnl).coerceAtLeast(100.0)
        viewModelScope.launch {
            _bannerMessage.value = "Generating institutional PDF tear-sheet..."
            val res = InstantPdfHelper.generateAndSharePdf(
                context = context,
                traderName = s.traderName,
                periodLabel = state.statsPeriod.label,
                stats = state.fullStats,
                trades = state.trades,
                includeBalances = s.reportIncludeBalances,
                note = s.reportNote,
                capitalBase = capBase,
                currencySymbol = s.currencySymbol,
            )
            res.fold(
                onSuccess = {
                    analytics.logEvent(s.analyticsOptIn, AnalyticsEvents.REPORT_EXPORTED, "pdf_instant")
                    _bannerMessage.value = "Institutional PDF ready."
                },
                onFailure = { e ->
                    _bannerMessage.value = "PDF export failed: ${e.localizedMessage ?: "unknown error"}"
                }
            )
        }
    }

    suspend fun buildCsvExport(): String = withContext(Dispatchers.Default) {
        val state = uiState.value
        val zone = runCatching { ZoneId.of(state.settings.timezoneId) }.getOrElse { ZoneId.systemDefault() }
        analytics.logEvent(state.settings.analyticsOptIn, AnalyticsEvents.REPORT_EXPORTED, "csv")
        ExportEngine.exportTradesCsv(state.trades, zone)
    }

    suspend fun buildFullJsonExport(): String = withContext(Dispatchers.Default) {
        val state = uiState.value
        val settingsList = repo.dao.getSettingsOnce()
        analytics.logEvent(state.settings.analyticsOptIn, AnalyticsEvents.REPORT_EXPORTED, "json")
        ExportEngine.exportFullJson(state.accounts, state.trades, state.dailyReviews, settingsList)
    }

    fun restoreFromJson(jsonText: String) {
        viewModelScope.launch {
            val res = repo.restoreFromJsonBackup(jsonText)
            _bannerMessage.value = res.fold(
                onSuccess = { "Restored $it trades and settings from backup." },
                onFailure = { "Restore failed: ${it.message}" },
            )
        }
    }

    suspend fun writeMonthlyPdf(outputStream: OutputStream, onStage: (String) -> Unit) {
        val state = uiState.value
        val activeAcc = state.accounts.firstOrNull { it.id == state.settings.defaultAccountId } ?: state.accounts.firstOrNull()
        val capBase = ((activeAcc?.startingBalance ?: 10_000.0) + state.fullStats.totalPnl).coerceAtLeast(100.0)
        withContext(Dispatchers.IO) {
            ExportEngine.writeMonthlyPdfReport(
                outputStream = outputStream,
                traderName = state.settings.traderName,
                periodLabel = state.statsPeriod.label,
                stats = state.fullStats,
                trades = state.trades,
                includeBalances = state.settings.reportIncludeBalances,
                note = state.settings.reportNote,
                capitalBase = capBase,
                currencySymbol = state.settings.currencySymbol,
                onProgress = onStage,
            )
        }
        analytics.logEvent(state.settings.analyticsOptIn, AnalyticsEvents.REPORT_EXPORTED, "pdf")
    }

    // Cloud Sync & Account Deletion
    fun triggerSyncNow() {
        viewModelScope.launch {
            _syncStatus.value = SyncUiStatus.SYNCING
            _syncError.value = null
            val res = repo.syncNow()
            res.fold(
                onSuccess = {
                    _syncStatus.value = SyncUiStatus.DONE
                },
                onFailure = { e ->
                    _syncStatus.value = SyncUiStatus.ERROR
                    _syncError.value = e.message ?: "Sync failed"
                }
            )
        }
    }

    fun deleteAllData(deleteCloud: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.deleteAllUserData(deleteCloud)
            _bannerMessage.value = "All data cleared."
            onDone()
        }
    }

    fun clearLocalDatabase() {
        viewModelScope.launch {
            repo.dao.clearAllUserData()
            repo.ensureSeeded()
            _bannerMessage.value = "Local database cleared."
        }
    }

    private fun filterByHomePeriod(trades: List<TradeEntity>, period: HomePeriod, zone: ZoneId, rolloverHour: Int): List<TradeEntity> {
        val nowZoned = ZonedDateTime.now(zone)
        val startOfDay = nowZoned.toLocalDate().atTime(rolloverHour.coerceIn(0, 23), 0).atZone(zone)
        val adjustedTodayStart = if (nowZoned.isBefore(startOfDay)) startOfDay.minusDays(1) else startOfDay
        val cutoff = when (period) {
            HomePeriod.DAY -> adjustedTodayStart.toInstant().toEpochMilli()
            HomePeriod.WEEK -> adjustedTodayStart.minusDays(6).toInstant().toEpochMilli()
            HomePeriod.MONTH -> adjustedTodayStart.minusDays(29).toInstant().toEpochMilli()
        }
        return trades.filter { (it.closedAtMs ?: it.openedAtMs) >= cutoff }
    }

    private fun filterByStatsPeriod(trades: List<TradeEntity>, period: StatsPeriod, zone: ZoneId): List<TradeEntity> {
        val now = ZonedDateTime.now(zone)
        val cutoff = when (period) {
            StatsPeriod.ONE_WEEK -> now.minus(7, ChronoUnit.DAYS).toInstant().toEpochMilli()
            StatsPeriod.ONE_MONTH -> now.minus(30, ChronoUnit.DAYS).toInstant().toEpochMilli()
            StatsPeriod.THREE_MONTHS -> now.minus(90, ChronoUnit.DAYS).toInstant().toEpochMilli()
            StatsPeriod.YTD -> now.withDayOfYear(1).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
            StatsPeriod.ALL -> 0L
        }
        return trades.filter { (it.closedAtMs ?: it.openedAtMs) >= cutoff }
    }

    private fun computeRiskStatus(
        trades: List<TradeEntity>,
        rules: List<RiskRuleEntity>,
        zone: ZoneId,
        rolloverHour: Int,
    ): RiskStatus {
        val rule = rules.firstOrNull { it.accountId == "GLOBAL" } ?: rules.firstOrNull()
        val nowZoned = ZonedDateTime.now(zone)
        val startOfDay = nowZoned.toLocalDate().atTime(rolloverHour.coerceIn(0, 23), 0).atZone(zone)
        val adjustedTodayStart = if (nowZoned.isBefore(startOfDay)) startOfDay.minusDays(1) else startOfDay
        val todayMs = adjustedTodayStart.toInstant().toEpochMilli()

        val todayTrades = trades.filter { it.openedAtMs >= todayMs }
        val todayClosedLossR = todayTrades.mapNotNull { it.rMultiple }.sum()
        val usedLossR = if (todayClosedLossR < 0) abs(todayClosedLossR) else 0.0
        val limitR = rule?.maxDailyLossR
        val maxTrades = rule?.maxTradesPerDay

        val reasons = mutableListOf<String>()
        var isWarn = false
        var isBreach = false
        if (limitR != null && limitR > 0.0) {
            val ratio = usedLossR / limitR
            if (ratio >= 1.0) {
                isBreach = true
                reasons.add("Daily loss limit (${String.format("%.1f", limitR)}R) reached")
            } else if (ratio >= 0.8) {
                isWarn = true
            }
        }
        if (maxTrades != null && todayTrades.size > maxTrades) {
            isBreach = true
            reasons.add("Max trades per day ($maxTrades) exceeded")
        }

        // Consecutive recent losses
        val closedSorted = trades.filter { it.closedAtMs != null }.sortedByDescending { it.closedAtMs!! }
        var consecLosses = 0
        for (t in closedSorted) {
            if ((t.pnl ?: 0.0) < 0.0) consecLosses++ else break
        }
        val cooldown = rule?.cooldownAfterLosses != null && consecLosses >= rule.cooldownAfterLosses

        return RiskStatus(
            todayUsedR = usedLossR,
            dailyLimitR = limitR,
            todayTradesCount = todayTrades.size,
            maxTradesPerDay = maxTrades,
            consecutiveLosses = consecLosses,
            isWarning = isWarn,
            isBreached = isBreach,
            breachReasons = reasons,
            showCooldownBanner = cooldown,
        )
    }

    private data class PartialStateA(
        val ready: Boolean,
        val settings: AppSettings,
        val accounts: List<AccountEntity>,
        val cash: List<CashMovementEntity>,
        val instruments: List<InstrumentEntity>,
    )

    private data class PartialStateB(
        val trades: List<TradeEntity>,
        val legs: List<TradeLegEntity>,
        val tags: List<TagEntity>,
        val checklist: List<ChecklistItemEntity>,
        val reviews: List<DailyReviewEntity>,
    )

    private data class PartialStateC(
        val rules: List<RiskRuleEntity>,
        val consents: List<ConsentEntity>,
        val progress: List<LessonProgressEntity>,
        val profiles: List<BrokerProfileEntity>,
    )

    private data class PartialStateD(
        val homePeriod: HomePeriod,
        val statsPeriod: StatsPeriod,
        val selectedAccountFilterId: String?,
        val syncStatus: SyncUiStatus,
        val syncError: String?,
    )

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val db = TracerDatabase.getInstance(appContext)
                val dao = db.tracerDao()
                val settingsRepo = SettingsRepository(dao)
                val firestoreDb = runCatching {
                    val dbId = appContext.getString(R.string.firestore_database_id)
                    FirebaseFirestore.getInstance(dbId)
                }.getOrNull()
                val auth = runCatching { Firebase.auth }.getOrNull()
                val syncRepo = firestoreDb?.let { FirestoreSyncRepository(it, auth ?: Firebase.auth) }
                var createdVm: TracerViewModel? = null
                val billingManager = PlayBillingManager(
                    context = appContext,
                    onEntitlementVerified = { planTier ->
                        createdVm?.activatePlan(planTier)
                    },
                    onBillingNotice = { msg ->
                        createdVm?.postBanner(msg)
                    },
                )
                TracerViewModel(
                    repo = TracerRepository(dao, settingsRepo, syncRepo, auth),
                    billingManager = billingManager,
                ).also { createdVm = it }
            }
        }
    }
}
