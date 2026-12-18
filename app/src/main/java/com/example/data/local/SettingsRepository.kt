package com.example.data.local

import com.example.ui.theme.AccentOption
import com.example.ui.theme.AnimationPreference
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId

enum class HomePeriod(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
}

enum class StatsPeriod(val label: String) {
    ONE_WEEK("1W"),
    ONE_MONTH("1M"),
    THREE_MONTHS("3M"),
    YTD("YTD"),
    ALL("All"),
}

enum class ResultDisplayMode(val label: String) {
    R_AND_CURRENCY("R & Currency"),
    R_ONLY("R Only"),
    CURRENCY_ONLY("Currency Only"),
    PERCENT_OF_ACCOUNT("% of Account"),
}

data class AppSettings(
    // Flow state
    val hasCompletedFirstLaunch: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val localOnlyMode: Boolean = false,
    val riskDisclosureAcceptedVersion: String = "",
    val termsAcceptedVersion: String = "",
    val isAdultConfirmed: Boolean = false,

    // Plan / Pro (simulated or RevenueCat entitlement cache)
    val planTier: String = "free", // free, pro_monthly, pro_yearly, pro_lifetime
    val renewalEpochMs: Long? = null,

    // Trading defaults
    val defaultAccountId: String = "acc_default",
    val combinedAccountView: Boolean = true,
    val defaultInstrument: String = "EURUSD",
    val defaultRiskPercent: Double = 1.0,
    val defaultFixedRiskAmount: Double = 100.0,
    val riskModeFixed: Boolean = false,
    val defaultSide: String = "LONG",
    val defaultStrategy: String = "London Breakout",
    val rememberLastValues: Boolean = true,
    val requireStopLoss: Boolean = false,
    val defaultTargetRR: Double = 2.0,
    val lotRoundingStep: Double = 0.01,
    val autoDecimals: Boolean = true,

    // Sessions & time
    val timezoneId: String = ZoneId.systemDefault().id,
    val brokerUtcOffsetHours: Double = 0.0,
    val firstDayOfWeek: String = "MONDAY",
    val rolloverHour: Int = 0, // 0 = 00:00, 17 = 17:00 NY
    val asiaStartHour: Int = 0,
    val asiaEndHour: Int = 7,
    val londonStartHour: Int = 8,
    val londonEndHour: Int = 15,
    val use24HourClock: Boolean = true,
    val dateFormat: String = "MMM d, HH:mm",

    // Appearance
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val pureBlackOled: Boolean = true,
    val accentOption: AccentOption = AccentOption.SLATE_BLUE,
    val colorBlindPalette: Boolean = false,
    val textScale: Float = 1.0f,
    val compactDensity: Boolean = false,
    val resultDisplayMode: ResultDisplayMode = ResultDisplayMode.R_AND_CURRENCY,
    val currencySymbol: String = "$",
    val defaultHomePeriod: HomePeriod = HomePeriod.WEEK,
    val showSparkline: Boolean = true,
    val showRiskMeter: Boolean = true,
    val showNavLabels: Boolean = true,
    val hideBalances: Boolean = false,

    // Animations & haptics
    val animationPreference: AnimationPreference = AnimationPreference.FULL,
    val launchIntroEnabled: Boolean = true,
    val numberRollEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val hapticsStandardIntensity: Boolean = false,
    val soundsEnabled: Boolean = false,

    // Notifications
    val notificationsEnabled: Boolean = false,
    val dailyLogReminderEnabled: Boolean = false,
    val dailyLogReminderHour: Int = 18,
    val dailyReviewReminderEnabled: Boolean = false,
    val riskRuleAlertsEnabled: Boolean = true,

    // Language & Region
    val languageCode: String = "en",

    // Security
    val appLockPin: String = "",
    val biometricLockEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = 0,
    val hideInRecents: Boolean = false,
    val screenshotBlocking: Boolean = false,

    // Privacy & Sync
    val analyticsOptIn: Boolean = false,
    val crashReportsOptIn: Boolean = false,
    val syncEnabled: Boolean = false,
    val syncWifiOnly: Boolean = true,
    val syncScreenshots: Boolean = false,
    val lastSyncAtMs: Long = 0L,

    // Report branding
    val traderName: String = "",
    val reportNote: String = "",
    val reportIncludeBalances: Boolean = true,

    // Developer
    val developerUnlocked: Boolean = false,
    val frameOverlayEnabled: Boolean = false,
) {
    val isPro: Boolean
        get() = planTier != "free"
}

class SettingsRepository(private val dao: TracerDao) {
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    suspend fun loadFromDb() {
        val entries = dao.getSettingsOnce().associate { it.key to it.value }
        if (entries.isNotEmpty()) {
            _settings.value = decode(entries)
        }
    }

    suspend fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val next = transform(_settings.value)
        _settings.value = next
        val now = System.currentTimeMillis()
        dao.upsertSettings(encode(next, now))
        return next
    }

    suspend fun restoreFromMap(raw: Map<String, String>) {
        val next = decode(raw)
        _settings.value = next
        val now = System.currentTimeMillis()
        dao.upsertSettings(encode(next, now))
    }

    suspend fun resetTradingDefaults() {
        update { s ->
            s.copy(
                defaultRiskPercent = 1.0,
                defaultFixedRiskAmount = 100.0,
                riskModeFixed = false,
                defaultSide = "LONG",
                rememberLastValues = true,
                requireStopLoss = false,
                defaultTargetRR = 2.0,
                lotRoundingStep = 0.01,
                autoDecimals = true,
            )
        }
    }

    suspend fun resetAppearance() {
        update { s ->
            s.copy(
                themeMode = ThemeMode.SYSTEM,
                pureBlackOled = true,
                accentOption = AccentOption.SLATE_BLUE,
                colorBlindPalette = false,
                textScale = 1.0f,
                compactDensity = false,
                resultDisplayMode = ResultDisplayMode.R_AND_CURRENCY,
                showSparkline = true,
                showRiskMeter = true,
                showNavLabels = true,
            )
        }
    }

    private fun decode(m: Map<String, String>): AppSettings {
        fun b(k: String, d: Boolean) = m[k]?.toBooleanStrictOrNull() ?: d
        fun i(k: String, d: Int) = m[k]?.toIntOrNull() ?: d
        fun l(k: String, d: Long?) = m[k]?.toLongOrNull() ?: d
        fun d(k: String, def: Double) = m[k]?.toDoubleOrNull() ?: def
        fun f(k: String, def: Float) = m[k]?.toFloatOrNull() ?: def
        fun s(k: String, def: String) = m[k] ?: def

        return AppSettings(
            hasCompletedFirstLaunch = b("hasCompletedFirstLaunch", false),
            hasCompletedOnboarding = b("hasCompletedOnboarding", false),
            localOnlyMode = b("localOnlyMode", false),
            riskDisclosureAcceptedVersion = s("riskDisclosureAcceptedVersion", ""),
            termsAcceptedVersion = s("termsAcceptedVersion", ""),
            isAdultConfirmed = b("isAdultConfirmed", false),
            planTier = s("planTier", "free"),
            renewalEpochMs = l("renewalEpochMs", null),
            defaultAccountId = s("defaultAccountId", "acc_default"),
            combinedAccountView = b("combinedAccountView", true),
            defaultInstrument = s("defaultInstrument", "EURUSD"),
            defaultRiskPercent = d("defaultRiskPercent", 1.0),
            defaultFixedRiskAmount = d("defaultFixedRiskAmount", 100.0),
            riskModeFixed = b("riskModeFixed", false),
            defaultSide = s("defaultSide", "LONG"),
            defaultStrategy = s("defaultStrategy", "London Breakout"),
            rememberLastValues = b("rememberLastValues", true),
            requireStopLoss = b("requireStopLoss", false),
            defaultTargetRR = d("defaultTargetRR", 2.0),
            lotRoundingStep = d("lotRoundingStep", 0.01),
            autoDecimals = b("autoDecimals", true),
            timezoneId = s("timezoneId", ZoneId.systemDefault().id),
            brokerUtcOffsetHours = d("brokerUtcOffsetHours", 0.0),
            firstDayOfWeek = s("firstDayOfWeek", "MONDAY"),
            rolloverHour = i("rolloverHour", 0),
            asiaStartHour = i("asiaStartHour", 0),
            asiaEndHour = i("asiaEndHour", 7),
            londonStartHour = i("londonStartHour", 8),
            londonEndHour = i("londonEndHour", 15),
            use24HourClock = b("use24HourClock", true),
            dateFormat = s("dateFormat", "MMM d, HH:mm"),
            themeMode = ThemeMode.entries.firstOrNull { it.name == m["themeMode"] } ?: ThemeMode.SYSTEM,
            pureBlackOled = b("pureBlackOled", true),
            accentOption = AccentOption.fromKey(m["accentOption"]),
            colorBlindPalette = b("colorBlindPalette", false),
            textScale = f("textScale", 1.0f),
            compactDensity = b("compactDensity", false),
            resultDisplayMode = ResultDisplayMode.entries.firstOrNull { it.name == m["resultDisplayMode"] } ?: ResultDisplayMode.R_AND_CURRENCY,
            currencySymbol = s("currencySymbol", "$"),
            defaultHomePeriod = HomePeriod.entries.firstOrNull { it.name == m["defaultHomePeriod"] } ?: HomePeriod.WEEK,
            showSparkline = b("showSparkline", true),
            showRiskMeter = b("showRiskMeter", true),
            showNavLabels = b("showNavLabels", true),
            hideBalances = b("hideBalances", false),
            animationPreference = AnimationPreference.entries.firstOrNull { it.name == m["animationPreference"] } ?: AnimationPreference.FULL,
            launchIntroEnabled = b("launchIntroEnabled", true),
            numberRollEnabled = b("numberRollEnabled", true),
            hapticsEnabled = b("hapticsEnabled", true),
            hapticsStandardIntensity = b("hapticsStandardIntensity", false),
            soundsEnabled = b("soundsEnabled", false),
            notificationsEnabled = b("notificationsEnabled", false),
            dailyLogReminderEnabled = b("dailyLogReminderEnabled", false),
            dailyLogReminderHour = i("dailyLogReminderHour", 18),
            dailyReviewReminderEnabled = b("dailyReviewReminderEnabled", false),
            riskRuleAlertsEnabled = b("riskRuleAlertsEnabled", true),
            languageCode = s("languageCode", "en"),
            appLockPin = s("appLockPin", ""),
            biometricLockEnabled = b("biometricLockEnabled", false),
            lockTimeoutSeconds = i("lockTimeoutSeconds", 0),
            hideInRecents = b("hideInRecents", false),
            screenshotBlocking = b("screenshotBlocking", false),
            analyticsOptIn = b("analyticsOptIn", false),
            crashReportsOptIn = b("crashReportsOptIn", false),
            syncEnabled = b("syncEnabled", false),
            syncWifiOnly = b("syncWifiOnly", true),
            syncScreenshots = b("syncScreenshots", false),
            lastSyncAtMs = l("lastSyncAtMs", 0L) ?: 0L,
            traderName = s("traderName", ""),
            reportNote = s("reportNote", ""),
            reportIncludeBalances = b("reportIncludeBalances", true),
            developerUnlocked = b("developerUnlocked", false),
            frameOverlayEnabled = b("frameOverlayEnabled", false),
        )
    }

    private fun encode(s: AppSettings, now: Long): List<SettingEntity> {
        val pairs = listOf(
            "hasCompletedFirstLaunch" to s.hasCompletedFirstLaunch.toString(),
            "hasCompletedOnboarding" to s.hasCompletedOnboarding.toString(),
            "localOnlyMode" to s.localOnlyMode.toString(),
            "riskDisclosureAcceptedVersion" to s.riskDisclosureAcceptedVersion,
            "termsAcceptedVersion" to s.termsAcceptedVersion,
            "isAdultConfirmed" to s.isAdultConfirmed.toString(),
            "planTier" to s.planTier,
            "renewalEpochMs" to (s.renewalEpochMs?.toString() ?: ""),
            "defaultAccountId" to s.defaultAccountId,
            "combinedAccountView" to s.combinedAccountView.toString(),
            "defaultInstrument" to s.defaultInstrument,
            "defaultRiskPercent" to s.defaultRiskPercent.toString(),
            "defaultFixedRiskAmount" to s.defaultFixedRiskAmount.toString(),
            "riskModeFixed" to s.riskModeFixed.toString(),
            "defaultSide" to s.defaultSide,
            "defaultStrategy" to s.defaultStrategy,
            "rememberLastValues" to s.rememberLastValues.toString(),
            "requireStopLoss" to s.requireStopLoss.toString(),
            "defaultTargetRR" to s.defaultTargetRR.toString(),
            "lotRoundingStep" to s.lotRoundingStep.toString(),
            "autoDecimals" to s.autoDecimals.toString(),
            "timezoneId" to s.timezoneId,
            "brokerUtcOffsetHours" to s.brokerUtcOffsetHours.toString(),
            "firstDayOfWeek" to s.firstDayOfWeek,
            "rolloverHour" to s.rolloverHour.toString(),
            "asiaStartHour" to s.asiaStartHour.toString(),
            "asiaEndHour" to s.asiaEndHour.toString(),
            "londonStartHour" to s.londonStartHour.toString(),
            "londonEndHour" to s.londonEndHour.toString(),
            "use24HourClock" to s.use24HourClock.toString(),
            "dateFormat" to s.dateFormat,
            "themeMode" to s.themeMode.name,
            "pureBlackOled" to s.pureBlackOled.toString(),
            "accentOption" to s.accentOption.key,
            "colorBlindPalette" to s.colorBlindPalette.toString(),
            "textScale" to s.textScale.toString(),
            "compactDensity" to s.compactDensity.toString(),
            "resultDisplayMode" to s.resultDisplayMode.name,
            "currencySymbol" to s.currencySymbol,
            "defaultHomePeriod" to s.defaultHomePeriod.name,
            "showSparkline" to s.showSparkline.toString(),
            "showRiskMeter" to s.showRiskMeter.toString(),
            "showNavLabels" to s.showNavLabels.toString(),
            "hideBalances" to s.hideBalances.toString(),
            "animationPreference" to s.animationPreference.name,
            "launchIntroEnabled" to s.launchIntroEnabled.toString(),
            "numberRollEnabled" to s.numberRollEnabled.toString(),
            "hapticsEnabled" to s.hapticsEnabled.toString(),
            "hapticsStandardIntensity" to s.hapticsStandardIntensity.toString(),
            "soundsEnabled" to s.soundsEnabled.toString(),
            "notificationsEnabled" to s.notificationsEnabled.toString(),
            "dailyLogReminderEnabled" to s.dailyLogReminderEnabled.toString(),
            "dailyLogReminderHour" to s.dailyLogReminderHour.toString(),
            "dailyReviewReminderEnabled" to s.dailyReviewReminderEnabled.toString(),
            "riskRuleAlertsEnabled" to s.riskRuleAlertsEnabled.toString(),
            "languageCode" to s.languageCode,
            "appLockPin" to s.appLockPin,
            "biometricLockEnabled" to s.biometricLockEnabled.toString(),
            "lockTimeoutSeconds" to s.lockTimeoutSeconds.toString(),
            "hideInRecents" to s.hideInRecents.toString(),
            "screenshotBlocking" to s.screenshotBlocking.toString(),
            "analyticsOptIn" to s.analyticsOptIn.toString(),
            "crashReportsOptIn" to s.crashReportsOptIn.toString(),
            "syncEnabled" to s.syncEnabled.toString(),
            "syncWifiOnly" to s.syncWifiOnly.toString(),
            "syncScreenshots" to s.syncScreenshots.toString(),
            "lastSyncAtMs" to s.lastSyncAtMs.toString(),
            "traderName" to s.traderName,
            "reportNote" to s.reportNote,
            "reportIncludeBalances" to s.reportIncludeBalances.toString(),
            "developerUnlocked" to s.developerUnlocked.toString(),
            "frameOverlayEnabled" to s.frameOverlayEnabled.toString(),
        )
        return pairs.map { (k, v) -> SettingEntity(k, v, now) }
    }
}
