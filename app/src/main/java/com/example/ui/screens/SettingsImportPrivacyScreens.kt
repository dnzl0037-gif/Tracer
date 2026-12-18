package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.core.AppConfig
import com.example.data.local.AppSettings
import com.example.data.remote.AuthManager
import com.example.domain.CsvImportPreview
import com.example.domain.legal.LegalDoc
import com.example.domain.legal.LegalDocuments
import com.example.ui.MainUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.io.OutputStream

@Composable
fun LanguageRegionSubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeader("Language & region", onBack)
        Text("Language: English (default). Layout direction adapts automatically for LTR/RTL system locales.", fontSize = 14.sp, color = colors.textSecondary)
        Text("DISPLAY CURRENCY SYMBOL", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("$", "€", "£", "R", "¥").forEach { sym ->
                FilterChip(
                    selected = state.settings.currencySymbol == sym,
                    onClick = { onUpdateSettings { it.copy(currencySymbol = sym) } },
                    label = { Text(sym, style = TracerTextStyles.mono15) },
                )
            }
        }
    }
}

@Composable
fun SecuritySettingsSubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val s = state.settings
    var showPinDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeader("Security", onBack)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("4-digit App Lock PIN", fontSize = 15.sp, color = colors.textPrimary)
                Text(if (s.appLockPin.isBlank()) "Disabled" else "Active (prompts on launch)", fontSize = 12.sp, color = colors.textSecondary)
            }
            TextButton(onClick = { showPinDialog = true }) {
                Text(if (s.appLockPin.isBlank()) "Set PIN" else "Change / Clear", color = colors.accent)
            }
        }
        HairlineDivider()
        SettingsToggleRow("Screenshot blocking", "Apply Android FLAG_SECURE across screens", s.screenshotBlocking) { v ->
            onUpdateSettings { it.copy(screenshotBlocking = v) }
        }
        SettingsToggleRow("Hide balances in recent apps", "Applies window privacy cover when multitasking", s.hideInRecents) { v ->
            onUpdateSettings { it.copy(hideInRecents = v) }
        }
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-digit PIN") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4) pinInput = it.filter(Char::isDigit) },
                    label = { Text("4 digits (or leave blank to clear)") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pinInput.isEmpty() || pinInput.length == 4) {
                        onUpdateSettings { it.copy(appLockPin = pinInput) }
                        showPinDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun DataPrivacySubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onLoadSampleData: () -> Unit,
    onClearDemoData: () -> Unit,
    onDeleteAllData: (deleteCloud: Boolean, onDone: () -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteTyped by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeader("Data & privacy", onBack)
        SettingsToggleRow("Usage analytics events", "Opt-in event names only. Zero trade contents.", state.settings.analyticsOptIn) { v ->
            onUpdateSettings { it.copy(analyticsOptIn = v) }
        }
        SettingsToggleRow("Crash reports", "Opt-in stability logs without personal records.", state.settings.crashReportsOptIn) { v ->
            onUpdateSettings { it.copy(crashReportsOptIn = v) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onLoadSampleData, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Load 60 demo")
            }
            OutlinedButton(onClick = onClearDemoData, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Clear demo")
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { showDeleteConfirm = true },
            colors = ButtonDefaults.buttonColors(containerColor = colors.loss, contentColor = colors.background),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("delete_all_data_button"),
        ) {
            Text("Delete account & all local data", fontWeight = FontWeight.SemiBold)
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Confirm permanent deletion") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This permanently erases all local trades, reviews, and any synced cloud records. Type DELETE to confirm.", fontSize = 13.sp)
                    OutlinedTextField(value = deleteTyped, onValueChange = { deleteTyped = it }, label = { Text("Type DELETE") })
                }
            },
            confirmButton = {
                TextButton(
                    enabled = deleteTyped.trim() == "DELETE",
                    onClick = {
                        onDeleteAllData(!state.settings.localOnlyMode) {
                            showDeleteConfirm = false
                            onBack()
                        }
                    },
                ) { Text("Delete forever", color = colors.loss) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun BackupSyncSubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onTriggerSync: () -> Unit,
    onOpenPaywall: (String) -> Unit,
    onBuildJsonBackup: suspend () -> String,
    onRestoreJsonBackup: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }
    var isSigningIn by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }

    val saveJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onBuildJsonBackup()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                statusText = "Full JSON backup saved."
            }
        }
    }
    val openJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val txt = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!txt.isNullOrBlank()) {
                onRestoreJsonBackup(txt)
                statusText = "Restore requested."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeader("Backup & sync", onBack)
        if (currentUser == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Google account not linked", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Text("Sign in with Google to enable cloud sync across devices.", fontSize = 13.sp, color = colors.textSecondary)
                Button(
                    onClick = {
                        isSigningIn = true
                        statusText = null
                        AuthManager.onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isSigningIn = false
                                currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                                onUpdateSettings { it.copy(localOnlyMode = false) }
                                statusText = "Signed in as ${currentUser?.email ?: "Google Account"}."
                            },
                            onAuthError = {
                                isSigningIn = false
                                statusText = it
                            },
                            scope = scope,
                            onAuthCancelled = { isSigningIn = false },
                        )
                    },
                    enabled = !isSigningIn,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(if (isSigningIn) "Signing in..." else "Sign in with Google", fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            Text(
                text = "Signed in as ${currentUser?.email ?: currentUser?.displayName ?: "Google Account"}",
                fontSize = 13.sp,
                color = colors.textSecondary,
            )
        }
        SettingsToggleRow("Cloud backup & sync (Pro)", "Syncs trades & settings when signed in", state.settings.syncEnabled) { want ->
            if (want && !state.settings.isPro) {
                onOpenPaywall("cloud_sync")
            } else {
                onUpdateSettings { it.copy(syncEnabled = want) }
            }
        }
        SettingsToggleRow("Sync on Wi-Fi only", "Avoid cellular data usage during sync", state.settings.syncWifiOnly) { v ->
            onUpdateSettings { it.copy(syncWifiOnly = v) }
        }
        Button(
            onClick = {
                if (!state.settings.isPro) onOpenPaywall("cloud_sync") else onTriggerSync()
            },
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Sync now")
        }
        if (state.syncError != null) Text(state.syncError, fontSize = 12.sp, color = colors.loss)

        Spacer(Modifier.height(8.dp))
        Text("LOCAL JSON BACKUP", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { saveJsonLauncher.launch("tracer_backup.json") }, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Save backup")
            }
            OutlinedButton(onClick = { openJsonLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Restore JSON")
            }
        }
        if (statusText != null) Text(statusText!!, fontSize = 13.sp, color = colors.accent)
    }
}

@Composable
fun ImportExportSubScreen(
    isPro: Boolean = false,
    importPreview: CsvImportPreview?,
    onPreviewCsv: (String) -> Unit,
    onConfirmImport: () -> Int,
    onClearImportPreview: () -> Unit,
    onBuildCsvExport: suspend () -> String,
    onWritePdf: suspend (OutputStream, (String) -> Unit) -> Unit,
    onOpenPaywall: (String) -> Unit = {},
    onOpenMarketHub: () -> Unit = {},
    onInstantPdfShare: () -> Unit = {},
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportStage by remember { mutableStateOf<String?>(null) }

    val openCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) onPreviewCsv(content)
        }
    }
    val saveCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            scope.launch {
                val csv = onBuildCsvExport()
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
                exportStage = "CSV exported."
            }
        }
    }
    val savePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            scope.launch {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    onWritePdf(os) { stage -> exportStage = stage }
                }
                exportStage = "PDF report saved."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeader("Import & export", onBack)

        Button(
            onClick = onOpenMarketHub,
            colors = ButtonDefaults.buttonColors(containerColor = colors.raisedSurface, contentColor = colors.accent),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_open_market_hub_button"),
        ) {
            Text("Open Data Desk (Screenshots, PDF, JSON, Instant PDF)", fontWeight = FontWeight.SemiBold)
        }

        if (!isPro) {
            Text(
                text = "Settings bulk CSV import requires Pro ($1/mo or $12/yr, 7-day free trial). Data Desk screenshot/PDF/ticket import, Instant PDF tear-sheet, and JSON backup remain accessible.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.textSecondary,
            )
        }

        Button(
            onClick = {
                if (!isPro) onOpenPaywall("import_export")
                else openCsvLauncher.launch(arrayOf("text/*", "application/*"))
            },
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(if (isPro) "Import broker CSV / HTML statement" else "Import broker CSV / HTML (Pro)", fontWeight = FontWeight.SemiBold)
        }

        if (importPreview != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.accent, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Preview: ${importPreview.detectedFormat}", fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Text("Parsed: ${importPreview.allParsedTrades.size} trades  |  Skipped duplicates: ${importPreview.duplicatesSkipped}  |  Bad rows: ${importPreview.badRowsCount}", fontSize = 13.sp, color = colors.textSecondary)
                importPreview.problems.take(3).forEach { p ->
                    Text(p, fontSize = 12.sp, color = colors.warning)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onClearImportPreview, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
                    Button(
                        onClick = {
                            val n = onConfirmImport()
                            exportStage = "Imported $n trades."
                        },
                        enabled = importPreview.allParsedTrades.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Import") }
                }
            }
        }

        HairlineDivider()
        OutlinedButton(
            onClick = {
                if (!isPro) onOpenPaywall("import_export")
                else saveCsvLauncher.launch("tracer_trades.csv")
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(if (isPro) "Export trades as CSV" else "Export trades as CSV (Pro)")
        }
        OutlinedButton(
            onClick = {
                if (!isPro) onOpenPaywall("import_export")
                else savePdfLauncher.launch("tracer_monthly_report.pdf")
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(if (isPro) "Export monthly PDF report" else "Export monthly PDF report (Pro)")
        }
        OutlinedButton(
            onClick = onInstantPdfShare,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Share instant institutional PDF")
        }
        if (exportStage != null) Text(exportStage!!, fontSize = 13.sp, color = colors.accent)
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
fun SubscriptionHelpAndLegalSubScreen(
    mode: SettingsDestination,
    state: MainUiState,
    onOpenPaywall: (String) -> Unit,
    onRestorePurchases: () -> Unit,
    onOpenLegalDoc: (String) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onClearLocalDb: () -> Unit,
    onLoadSampleData: () -> Unit,
    analyticsEventCount: Int,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val view = LocalView.current
    var tapCount by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (mode) {
            SettingsDestination.SUBSCRIPTION -> {
                SettingsHeader("Subscription", onBack)
                val tierLabel = when (state.settings.planTier) {
                    AppConfig.SUB_PRODUCT_YEARLY -> "PRO YEARLY ($12.00/year)"
                    AppConfig.SUB_PRODUCT_MONTHLY -> "PRO MONTHLY ($1.00/month)"
                    else -> "FREE MODE ($0)"
                }
                Text("Current plan: $tierLabel", style = TracerTextStyles.mono17, color = colors.textPrimary)
                Text(
                    text = "Free mode includes 30 trades/month, 1 trading account, 1 screenshot/trade, full calculators, basic stats, local JSON backup, and Risk/Foundations education. Pro ($1.00/month or $12.00/year with a 7-day free trial) unlocks everything.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = colors.textSecondary,
                )
                Button(
                    onClick = { onOpenPaywall("settings") },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) { Text(if (state.settings.isPro) "Manage Pro plan" else "Start 7-day free trial", fontWeight = FontWeight.SemiBold) }
                OutlinedButton(onClick = onRestorePurchases, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Restore purchases")
                }
            }
            SettingsDestination.HELP_FEEDBACK -> {
                SettingsHeader("Help & feedback", onBack)
                Text("Need support, found a bug, or want to request a feature?", fontSize = 15.sp, color = colors.textPrimary)
                Text("Contact: ${AppConfig.SUPPORT_EMAIL}", style = TracerTextStyles.mono13, color = colors.accent)
                HairlineDivider()
                Text("Q: How is R-multiple calculated?\nA: Net P&L divided by initial planned dollar risk. Trades without a stop loss are excluded from R metrics.", fontSize = 14.sp, lineHeight = 20.sp, color = colors.textSecondary)
                Text("Q: Does Tracer connect to brokers?\nA: No. Tracer never asks for broker passwords or API keys and uses CSV/HTML imports and manual logging.", fontSize = 14.sp, lineHeight = 20.sp, color = colors.textSecondary)
            }
            else -> {
                SettingsHeader("About & legal", onBack)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            tapCount++
                            if (tapCount >= 7) {
                                onUpdateSettings { it.copy(developerUnlocked = true) }
                                if (state.settings.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            }
                        }
                        .padding(vertical = 8.dp),
                ) {
                    Text("${AppConfig.APP_NAME} v${AppConfig.APP_VERSION} (Build ${AppConfig.APP_BUILD})", fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Text("Company: ${AppConfig.COMPANY_NAME}  |  Reviewer: ${AppConfig.REVIEWER_NAME}", fontSize = 12.sp, color = colors.textSecondary)
                }
                HairlineDivider()
                LegalDocuments.allDocs.forEach { doc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { onOpenLegalDoc(doc.id) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(doc.title, fontSize = 15.sp, color = colors.textPrimary)
                        Text("v${doc.version}", style = TracerTextStyles.mono11, color = colors.textSecondary)
                    }
                    HairlineDivider()
                }

                if (state.settings.developerUnlocked) {
                    Spacer(Modifier.height(10.dp))
                    Text("DEVELOPER TOOLS", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.warning)
                    Text("Session analytics logged: $analyticsEventCount", style = TracerTextStyles.mono13, color = colors.textSecondary)
                    OutlinedButton(onClick = onLoadSampleData, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Load 60 demo trades") }
                    OutlinedButton(onClick = onClearLocalDb, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Reset local database") }
                }
            }
        }
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
fun LegalDocDialog(doc: LegalDoc, onDismiss: () -> Unit) {
    val colors = TracerThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(doc.title, color = colors.textPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(doc.body, fontSize = 13.sp, lineHeight = 19.sp, color = colors.textPrimary)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = colors.accent) }
        },
    )
}
