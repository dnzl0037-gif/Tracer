package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppConfig
import com.example.core.configureAppCheck
import com.example.domain.learn.ExplainersAndPrompts
import com.example.domain.learn.LearnLessonsExtended
import com.example.domain.legal.LegalDocuments
import com.example.ui.TracerViewModel
import com.example.ui.components.TracerExplainerSheet
import com.example.ui.screens.AccountSettingsSubScreen
import com.example.ui.screens.AccountsSettingsSubScreen
import com.example.ui.screens.AddTradeBottomSheet
import com.example.ui.screens.AnimationsHapticsSubScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AppearanceSettingsSubScreen
import com.example.ui.screens.BackupSyncSubScreen
import com.example.ui.screens.ConsentAndRiskScreen
import com.example.ui.screens.DailyReviewSheet
import com.example.ui.screens.DataPrivacySubScreen
import com.example.ui.screens.FirstLaunchScreen
import com.example.ui.screens.GlossaryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImportExportSubScreen
import com.example.ui.screens.InstrumentsSettingsSubScreen
import com.example.ui.screens.InteractiveQuizChallengeScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.LanguageRegionSubScreen
import com.example.ui.screens.LearnCompanionScreen
import com.example.ui.screens.LegalDocDialog
import com.example.ui.screens.LessonDetailScreen
import com.example.ui.screens.MarketDataHubScreen
import com.example.ui.screens.NotificationsSettingsSubScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PaywallScreen
import com.example.ui.screens.QuizTrack
import com.example.ui.screens.RiskRulesSubScreen
import com.example.ui.screens.SecuritySettingsSubScreen
import com.example.ui.screens.SessionsTimeSubScreen
import com.example.ui.screens.SettingsDestination
import com.example.ui.screens.SettingsRootScreen
import com.example.ui.screens.SplashLogoScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.StrategiesTagsSubScreen
import com.example.ui.screens.SubscriptionHelpAndLegalSubScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.TradeDetailScreen
import com.example.ui.screens.TradingDefaultsSubScreen
import com.example.ui.theme.TracerTheme
import com.example.ui.theme.TracerThemeTokens

private enum class MainTab(val label: String) {
    HOME("Home"),
    JOURNAL("Journal"),
    STATS("Stats"),
    TOOLS("Tools"),
    LEARN("Learn"),
}

class MainActivity : ComponentActivity() {
    private val viewModel: TracerViewModel by viewModels {
        TracerViewModel.provideFactory(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            TracerRootApp(viewModel = viewModel, activity = this)
        }
    }
}

@Composable
fun TracerRootApp(
    viewModel: TracerViewModel,
    activity: ComponentActivity? = null,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val calcState by viewModel.calcState.collectAsStateWithLifecycle()
    val draft by viewModel.tradeDraft.collectAsStateWithLifecycle()
    val importPreview by viewModel.importPreview.collectAsStateWithLifecycle()
    val importParseState by viewModel.importParseState.collectAsStateWithLifecycle()
    val deskBriefState by viewModel.deskBriefState.collectAsStateWithLifecycle()
    val marketRegime by viewModel.marketRegime.collectAsStateWithLifecycle()
    val paywallTrigger by viewModel.showPaywallTrigger.collectAsStateWithLifecycle()
    val isLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val s = state.settings

    LaunchedEffect(s.screenshotBlocking, s.hideInRecents) {
        activity?.window?.let { w ->
            if (s.screenshotBlocking || s.hideInRecents) {
                w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    TracerTheme(
        themeMode = s.themeMode,
        pureBlackOled = s.pureBlackOled,
        accentOption = s.accentOption,
        colorBlindPalette = s.colorBlindPalette,
        textScale = s.textScale,
    ) {
        val colors = TracerThemeTokens.colors
        var showSplash by remember { mutableStateOf(true) }
        var coldRevealPending by remember { mutableStateOf(true) }

        var selectedTab by remember { mutableStateOf(MainTab.HOME) }
        var toolsInitialSegment by remember { mutableIntStateOf(0) }

        var openTradeId by remember { mutableStateOf<String?>(null) }
        var showAddTradeSheet by remember { mutableStateOf(false) }
        var showDailyReviewSheet by remember { mutableStateOf(false) }
        var openExplainerKey by remember { mutableStateOf<String?>(null) }
        var openLessonId by remember { mutableStateOf<String?>(null) }
        var activeQuizTrack by remember { mutableStateOf<QuizTrack?>(null) }
        var showGlossary by remember { mutableStateOf(false) }
        var showMarketDataHub by remember { mutableStateOf(false) }
        var showSettingsRoot by remember { mutableStateOf(false) }
        var activeSettingsDest by remember { mutableStateOf<SettingsDestination?>(null) }
        var openLegalDocId by remember { mutableStateOf<String?>(null) }

        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(state.recentlyDeletedTradeId) {
            if (state.recentlyDeletedTradeId != null) {
                val res = snackbarHostState.showSnackbar(
                    message = "Trade deleted",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.undoDeleteTrade()
                } else {
                    viewModel.dismissUndo()
                }
            }
        }

        LaunchedEffect(state.bannerMessage) {
            state.bannerMessage?.let { msg ->
                snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
                viewModel.clearBanner()
            }
        }

        Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
            when {
                showSplash && (!state.isReady || s.launchIntroEnabled) -> {
                    SplashLogoScreen(
                        isDataReady = state.isReady,
                        animationPreference = s.animationPreference,
                        onFinished = { showSplash = false },
                    )
                }

                isLocked -> {
                    AppLockScreen(onVerifyPin = { viewModel.unlockAppWithPin(it) })
                }

                !s.hasCompletedFirstLaunch -> {
                    FirstLaunchScreen(
                        onGoogleSignInSuccess = { viewModel.completeFirstLaunch(localOnly = false) },
                        onContinueWithoutAccount = { viewModel.completeFirstLaunch(localOnly = true) },
                        onOpenLegalDoc = { openLegalDocId = it },
                    )
                }

                !s.isAdultConfirmed || s.riskDisclosureAcceptedVersion != AppConfig.LEGAL_VERSION -> {
                    ConsentAndRiskScreen(
                        localOnlyMode = s.localOnlyMode,
                        onAccepted = { isAdult, acceptedTerms, analyticsOptIn, crashOptIn ->
                            viewModel.acceptConsentsAndRisk(isAdult, acceptedTerms, analyticsOptIn, crashOptIn)
                        },
                        onOpenLegalDoc = { openLegalDocId = it },
                    )
                }

                !s.hasCompletedOnboarding -> {
                    OnboardingScreen(
                        onComplete = { currency, bal, inst, risk ->
                            viewModel.completeOnboarding(currency, bal, inst, risk)
                        },
                        onLoadSampleData = { viewModel.loadSampleData() },
                    )
                }

                showMarketDataHub -> {
                    MarketDataHubScreen(
                        importPreview = importPreview,
                        importParseState = importParseState,
                        currencySymbol = s.currencySymbol,
                        hideBalances = s.hideBalances,
                        onImportScreenshots = { uris -> viewModel.importFromScreenshots(context, uris) },
                        onImportPdfStatement = { uri -> viewModel.importFromPdfStatement(context, uri) },
                        onPreviewStructuredFile = { raw, _ -> viewModel.importFromRawTextOrJson(raw, allowAiParse = true) },
                        onPreviewRawText = { raw -> viewModel.importFromRawTextOrJson(raw, allowAiParse = true) },
                        onConfirmImport = viewModel::confirmCsvImport,
                        onClearPreview = viewModel::clearImportPreview,
                        onInstantPdfShare = { viewModel.exportAndShareInstantPdf(context) },
                        onWritePdf = viewModel::writeMonthlyPdf,
                        onBuildCsvExport = viewModel::buildCsvExport,
                        onBack = { showMarketDataHub = false },
                    )
                }

                activeSettingsDest != null -> {
                    val dest = activeSettingsDest!!
                    when (dest) {
                        SettingsDestination.ACCOUNT -> AccountSettingsSubScreen(state, viewModel::updateSettings) { activeSettingsDest = null }
                        SettingsDestination.APPEARANCE -> AppearanceSettingsSubScreen(state, viewModel::updateSettings, viewModel::resetAppearance) { activeSettingsDest = null }
                        SettingsDestination.ANIMATIONS_HAPTICS -> AnimationsHapticsSubScreen(state, viewModel::updateSettings) { activeSettingsDest = null }
                        SettingsDestination.TRADING_DEFAULTS -> TradingDefaultsSubScreen(state, viewModel::updateSettings, viewModel::resetTradingDefaults) { activeSettingsDest = null }
                        SettingsDestination.ACCOUNTS -> AccountsSettingsSubScreen(
                            state = state,
                            onSaveAccount = viewModel::saveAccount,
                            onAddCashMovement = viewModel::addCashMovement,
                            onUpdateSettings = viewModel::updateSettings,
                            onOpenPaywall = viewModel::openPaywall,
                            onBack = { activeSettingsDest = null },
                        )
                        SettingsDestination.INSTRUMENTS -> InstrumentsSettingsSubScreen(state, viewModel::saveInstrument, viewModel::resetInstrumentPresets) { activeSettingsDest = null }
                        SettingsDestination.STRATEGIES_TAGS -> StrategiesTagsSubScreen(state, viewModel::saveTag, viewModel::deleteTag, viewModel::saveChecklistItem, viewModel::deleteChecklistItem) { activeSettingsDest = null }
                        SettingsDestination.RISK_RULES -> RiskRulesSubScreen(state, viewModel::saveRiskRule) { activeSettingsDest = null }
                        SettingsDestination.SESSIONS_TIME -> SessionsTimeSubScreen(state, viewModel::updateSettings) { activeSettingsDest = null }
                        SettingsDestination.NOTIFICATIONS -> NotificationsSettingsSubScreen(state, viewModel::updateSettings) { activeSettingsDest = null }
                        SettingsDestination.LANGUAGE_REGION -> LanguageRegionSubScreen(state, viewModel::updateSettings) { activeSettingsDest = null }
                        SettingsDestination.SECURITY -> SecuritySettingsSubScreen(state, viewModel::updateSettings) { activeSettingsDest = null }
                        SettingsDestination.DATA_PRIVACY -> DataPrivacySubScreen(
                            state = state,
                            onUpdateSettings = viewModel::updateSettings,
                            onLoadSampleData = viewModel::loadSampleData,
                            onClearDemoData = viewModel::clearDemoData,
                            onDeleteAllData = viewModel::deleteAllData,
                            onBack = { activeSettingsDest = null },
                        )
                        SettingsDestination.BACKUP_SYNC -> BackupSyncSubScreen(
                            state = state,
                            onUpdateSettings = viewModel::updateSettings,
                            onTriggerSync = viewModel::triggerSyncNow,
                            onOpenPaywall = viewModel::openPaywall,
                            onBuildJsonBackup = viewModel::buildFullJsonExport,
                            onRestoreJsonBackup = viewModel::restoreFromJson,
                            onBack = { activeSettingsDest = null },
                        )
                        SettingsDestination.IMPORT_EXPORT -> ImportExportSubScreen(
                            isPro = s.isPro,
                            importPreview = importPreview,
                            onPreviewCsv = { viewModel.previewCsvImport(it) },
                            onConfirmImport = viewModel::confirmCsvImport,
                            onClearImportPreview = viewModel::clearImportPreview,
                            onBuildCsvExport = viewModel::buildCsvExport,
                            onWritePdf = viewModel::writeMonthlyPdf,
                            onOpenPaywall = viewModel::openPaywall,
                            onOpenMarketHub = { showMarketDataHub = true },
                            onInstantPdfShare = { viewModel.exportAndShareInstantPdf(context) },
                            onBack = { activeSettingsDest = null },
                        )
                        SettingsDestination.SUBSCRIPTION,
                        SettingsDestination.HELP_FEEDBACK,
                        SettingsDestination.ABOUT_LEGAL -> SubscriptionHelpAndLegalSubScreen(
                            mode = dest,
                            state = state,
                            onOpenPaywall = viewModel::openPaywall,
                            onRestorePurchases = viewModel::restorePurchases,
                            onOpenLegalDoc = { openLegalDocId = it },
                            onUpdateSettings = viewModel::updateSettings,
                            onClearLocalDb = viewModel::clearLocalDatabase,
                            onLoadSampleData = viewModel::loadSampleData,
                            analyticsEventCount = viewModel.analytics.recentEvents.size,
                            onBack = { activeSettingsDest = null },
                        )
                    }
                }

                showSettingsRoot -> {
                    SettingsRootScreen(
                        state = state,
                        onBack = { showSettingsRoot = false },
                        onSelectDestination = { activeSettingsDest = it },
                    )
                }

                openLessonId != null -> {
                    val lesson = LearnLessonsExtended.findById(openLessonId!!)
                    if (lesson != null) {
                        val prog = state.lessonProgress[lesson.id]
                        LessonDetailScreen(
                            lesson = lesson,
                            isBookmarked = prog?.bookmarked ?: false,
                            previousScore = prog?.quizScore,
                            animationPreference = s.animationPreference,
                            onBack = { openLessonId = null },
                            onToggleBookmark = { viewModel.toggleLessonBookmark(lesson.id) },
                            onQuizCompleted = { score -> viewModel.completeLessonQuiz(lesson, score) },
                        )
                    } else {
                        openLessonId = null
                    }
                }

                activeQuizTrack != null -> {
                    InteractiveQuizChallengeScreen(
                        track = activeQuizTrack!!,
                        hapticsEnabled = s.hapticsEnabled,
                        onOpenLesson = { id ->
                            viewModel.markLessonOpened(id)
                            openLessonId = id
                        },
                        onBack = { activeQuizTrack = null },
                    )
                }

                showGlossary -> {
                    GlossaryScreen(onBack = { showGlossary = false })
                }

                openTradeId != null -> {
                    val trade = state.trades.firstOrNull { it.id == openTradeId }
                    if (trade != null) {
                        val legs = state.tradeLegs.filter { it.tradeId == trade.id }
                        TradeDetailScreen(
                            trade = trade,
                            legs = legs,
                            currencySymbol = s.currencySymbol,
                            hideBalances = s.hideBalances,
                            onBack = { openTradeId = null },
                            onEdit = {
                                viewModel.loadTradeIntoDraft(trade)
                                showAddTradeSheet = true
                            },
                            onDelete = { viewModel.deleteTradeWithUndo(trade.id) },
                            onAddPartialLeg = { type, price, size ->
                                viewModel.addPartialExitOrLeg(trade.id, type, price, size)
                            },
                        )
                    } else {
                        openTradeId = null
                    }
                }

                else -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isWide = maxWidth >= 600.dp
                        val navItems = listOf(
                            Triple(MainTab.HOME, Icons.Outlined.Home, "nav_home"),
                            Triple(MainTab.JOURNAL, Icons.AutoMirrored.Outlined.ListAlt, "nav_journal"),
                            Triple(MainTab.STATS, Icons.Outlined.BarChart, "nav_stats"),
                            Triple(MainTab.TOOLS, Icons.Outlined.Build, "nav_tools"),
                            Triple(MainTab.LEARN, Icons.Outlined.School, "nav_learn"),
                        )

                        Scaffold(
                            containerColor = colors.background,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            floatingActionButton = {
                                if (selectedTab == MainTab.HOME || selectedTab == MainTab.JOURNAL) {
                                    FloatingActionButton(
                                        onClick = {
                                            viewModel.startNewTradeDraft(prefillFromCalculator = false)
                                            showAddTradeSheet = true
                                        },
                                        shape = CircleShape,
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent,
                                        modifier = Modifier.size(56.dp).testTag("main_add_trade_fab"),
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Log trade")
                                    }
                                }
                            },
                            bottomBar = {
                                if (!isWide) {
                                    NavigationBar(containerColor = colors.surface) {
                                        navItems.forEach { (tab, icon, tag) ->
                                            NavigationBarItem(
                                                selected = selectedTab == tab,
                                                onClick = { selectedTab = tab },
                                                icon = { Icon(icon, contentDescription = tab.label) },
                                                label = if (s.showNavLabels) {
                                                    { Text(tab.label) }
                                                } else null,
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = colors.accent,
                                                    selectedTextColor = colors.textPrimary,
                                                    unselectedIconColor = colors.textSecondary,
                                                    unselectedTextColor = colors.textSecondary,
                                                    indicatorColor = colors.raisedSurface,
                                                ),
                                                modifier = Modifier.testTag(tag),
                                            )
                                        }
                                    }
                                }
                            },
                        ) { innerPadding ->
                            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                                if (isWide) {
                                    NavigationRail(containerColor = colors.surface) {
                                        navItems.forEach { (tab, icon, tag) ->
                                            NavigationRailItem(
                                                selected = selectedTab == tab,
                                                onClick = { selectedTab = tab },
                                                icon = { Icon(icon, contentDescription = tab.label) },
                                                label = if (s.showNavLabels) {
                                                    { Text(tab.label) }
                                                } else null,
                                                modifier = Modifier.testTag(tag),
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.TopCenter,
                                ) {
                                    val contentMod = Modifier.fillMaxSize().widthIn(max = 720.dp)
                                    when (selectedTab) {
                                        MainTab.HOME -> HomeScreen(
                                            state = state,
                                            animateColdReveal = coldRevealPending,
                                            onColdRevealConsumed = { coldRevealPending = false },
                                            onSelectPeriod = viewModel::setHomePeriod,
                                            onOpenStats = { selectedTab = MainTab.STATS },
                                            onOpenJournal = { selectedTab = MainTab.JOURNAL },
                                            onOpenTradeDetail = { openTradeId = it },
                                            onOpenAddTrade = {
                                                viewModel.startNewTradeDraft(false)
                                                showAddTradeSheet = true
                                            },
                                            onLoadSampleData = viewModel::loadSampleData,
                                            onToggleHideBalances = viewModel::toggleHideBalances,
                                            onOpenSettings = { showSettingsRoot = true },
                                            onSyncRetry = viewModel::triggerSyncNow,
                                            onOpenExplainer = { openExplainerKey = it },
                                            onOpenMarketHub = { showMarketDataHub = true },
                                            onInstantPdfShare = { viewModel.exportAndShareInstantPdf(context) },
                                            onOpenDesk = {
                                                toolsInitialSegment = 1
                                                selectedTab = MainTab.TOOLS
                                            },
                                            modifier = contentMod,
                                        )

                                        MainTab.JOURNAL -> JournalScreen(
                                            state = state,
                                            onOpenTradeDetail = { openTradeId = it },
                                            onEditTrade = { t ->
                                                viewModel.loadTradeIntoDraft(t)
                                                showAddTradeSheet = true
                                            },
                                            onCloseTradeQuick = viewModel::closeTradeAtPrice,
                                            onDeleteTrade = viewModel::deleteTradeWithUndo,
                                            onBulkDelete = viewModel::bulkDeleteTrades,
                                            onBulkTagStrategy = viewModel::bulkTagStrategy,
                                            onOpenDailyReview = { showDailyReviewSheet = true },
                                            onClearDemoData = viewModel::clearDemoData,
                                            onOpenMarketHub = { showMarketDataHub = true },
                                            modifier = contentMod,
                                        )

                                        MainTab.STATS -> StatsScreen(
                                            state = state,
                                            onSelectPeriod = viewModel::setStatsPeriod,
                                            onOpenExplainer = { openExplainerKey = it },
                                            onOpenLesson = { id ->
                                                viewModel.markLessonOpened(id)
                                                openLessonId = id
                                            },
                                            onOpenPaywall = viewModel::openPaywall,
                                            onInstantPdfShare = { viewModel.exportAndShareInstantPdf(context) },
                                            modifier = contentMod,
                                        )

                                        MainTab.TOOLS -> ToolsScreen(
                                            state = state,
                                            calcState = calcState,
                                            initialSegment = toolsInitialSegment,
                                            marketRegime = marketRegime,
                                            deskBriefState = deskBriefState,
                                            onSelectRegime = viewModel::setMarketRegime,
                                            onApplyRegimeRisk = { multiplier ->
                                                val baseRisk = s.defaultRiskPercent.coerceAtLeast(0.1)
                                                val scaled = String.format(java.util.Locale.US, "%.2f", (baseRisk * multiplier).coerceAtLeast(0.05))
                                                viewModel.updateCalculator(riskText = scaled, useFixedRisk = false, changedField = "REGIME")
                                                viewModel.postBanner("Calculator risk adjusted to $scaled% (${marketRegime.title}).")
                                            },
                                            onRunDeskBrief = viewModel::runInstitutionalDeskBrief,
                                            onInstantPdfShare = { viewModel.exportAndShareInstantPdf(context) },
                                            onUpdateCalculator = viewModel::updateCalculator,
                                            onLogAsTrade = {
                                                viewModel.startNewTradeDraft(prefillFromCalculator = true)
                                                showAddTradeSheet = true
                                            },
                                            onOpenExplainer = { openExplainerKey = it },
                                            onOpenLesson = { id ->
                                                viewModel.markLessonOpened(id)
                                                openLessonId = id
                                            },
                                            onOpenGlossary = { showGlossary = true },
                                            modifier = contentMod,
                                        )

                                        MainTab.LEARN -> LearnCompanionScreen(
                                            state = state,
                                            onOpenLesson = { id ->
                                                viewModel.markLessonOpened(id)
                                                openLessonId = id
                                            },
                                            onToggleBookmark = viewModel::toggleLessonBookmark,
                                            onOpenGlossary = { showGlossary = true },
                                            onStartQuizChallenge = { activeQuizTrack = it },
                                            onOpenCalculators = {
                                                toolsInitialSegment = 0
                                                selectedTab = MainTab.TOOLS
                                            },
                                            modifier = contentMod,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showAddTradeSheet) {
                AddTradeBottomSheet(
                    draft = draft,
                    state = state,
                    onUpdateDraft = viewModel::updateDraft,
                    onSave = viewModel::saveDraftTrade,
                    onOpenPaywall = viewModel::openPaywall,
                    onDismiss = { showAddTradeSheet = false },
                )
            }

            if (showDailyReviewSheet) {
                DailyReviewSheet(
                    reviews = state.dailyReviews,
                    onSave = viewModel::saveDailyReview,
                    onDismiss = { showDailyReviewSheet = false },
                )
            }

            if (openExplainerKey != null) {
                ExplainersAndPrompts.explainers[openExplainerKey!!]?.let { exp ->
                    TracerExplainerSheet(
                        explainer = exp,
                        onDismiss = { openExplainerKey = null },
                        onLearnMore = { lessonId ->
                            viewModel.markLessonOpened(lessonId)
                            openLessonId = lessonId
                        },
                    )
                }
            }

            if (paywallTrigger != null) {
                PaywallScreen(
                    trigger = paywallTrigger!!,
                    currentPlanTier = s.planTier,
                    billingState = billingState,
                    onActivatePlan = { planId -> viewModel.purchasePlan(activity, planId) },
                    onUseFreeMode = viewModel::switchToFreeMode,
                    onRestorePurchases = viewModel::restorePurchases,
                    onOpenLegalDoc = { openLegalDocId = it },
                    onDismiss = viewModel::dismissPaywall,
                )
            }

            if (openLegalDocId != null) {
                val doc = LegalDocuments.allDocs.firstOrNull { it.id == openLegalDocId }
                if (doc != null) {
                    LegalDocDialog(doc = doc, onDismiss = { openLegalDocId = null })
                } else {
                    openLegalDocId = null
                }
            }
        }
    }
}
