package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.core.AppConfig
import com.example.data.local.AccountEntity
import com.example.data.local.AppSettings
import com.example.data.local.HomePeriod
import com.example.data.local.ResultDisplayMode
import com.example.data.remote.AuthManager
import com.example.ui.MainUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.theme.AccentOption
import com.example.ui.theme.AnimationPreference
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.UUID

enum class SettingsDestination(
    val group: String,
    val title: String,
    val keywords: List<String>,
) {
    ACCOUNT("Profile", "Account", listOf("google", "sign in", "email", "profile", "sign out")),
    TRADING_DEFAULTS("Trading", "Trading defaults", listOf("instrument", "risk", "stop", "lot", "side", "rr")),
    ACCOUNTS("Trading", "Accounts", listOf("prop", "firm", "balance", "deposit", "withdrawal", "funded")),
    INSTRUMENTS("Trading", "Instruments", listOf("pair", "forex", "crypto", "stock", "pip", "contract")),
    STRATEGIES_TAGS("Trading", "Strategies & tags", listOf("mistake", "setup", "checklist", "tag")),
    RISK_RULES("Trading", "Risk rules", listOf("limit", "daily loss", "cooldown", "max trades", "breach")),
    SESSIONS_TIME("Trading", "Sessions & time", listOf("timezone", "utc", "offset", "asia", "london", "rollover", "clock")),
    APPEARANCE("App", "Appearance", listOf("dark", "light", "oled", "theme", "accent", "color", "blind", "hide", "balance", "sparkline")),
    ANIMATIONS_HAPTICS("App", "Animations & haptics", listOf("motion", "reduce", "haptic", "vibration", "sound")),
    NOTIFICATIONS("App", "Notifications", listOf("reminder", "alert", "push", "permission")),
    LANGUAGE_REGION("App", "Language & region", listOf("currency", "rtl", "english", "locale")),
    SECURITY("Security & Data", "Security", listOf("pin", "lock", "biometric", "screenshot", "recents")),
    DATA_PRIVACY("Security & Data", "Data & privacy", listOf("analytics", "crash", "delete", "demo", "gdpr")),
    BACKUP_SYNC("Security & Data", "Backup & sync", listOf("cloud", "firestore", "json", "restore", "wifi")),
    IMPORT_EXPORT("Security & Data", "Import & export", listOf("csv", "html", "mt4", "mt5", "binance", "pdf", "report")),
    SUBSCRIPTION("Support", "Subscription", listOf("pro", "plan", "billing", "trial", "lifetime", "restore")),
    HELP_FEEDBACK("Support", "Help & feedback", listOf("faq", "support", "contact", "email")),
    ABOUT_LEGAL("Support", "About & legal", listOf("terms", "privacy", "risk", "license", "trademark", "version", "developer")),
}

@Composable
fun SettingsRootScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSelectDestination: (SettingsDestination) -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    var query by remember { mutableStateOf("") }

    val visibleItems = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) SettingsDestination.entries
        else SettingsDestination.entries.filter { dest ->
            dest.title.lowercase().contains(q) ||
                dest.group.lowercase().contains(q) ||
                dest.keywords.any { it.contains(q) }
        }
    }

    val grouped = remember(visibleItems) { visibleItems.groupBy { it.group } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text("Settings", fontFamily = GeistFontFamily, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search settings (e.g. dark, backup, pin, prop)") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search settings") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_search_input"),
        )
        Spacer(Modifier.height(12.dp))

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            grouped.forEach { (groupName, destinations) ->
                item {
                    Text(
                        text = groupName.uppercase(),
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                    )
                }
                items(destinations, key = { it.name }) { dest ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clickable { onSelectDestination(dest) }
                            .testTag("settings_item_${dest.name.lowercase()}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(dest.title, fontSize = 15.sp, color = colors.textPrimary)
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.textSecondary,
                        )
                    }
                    HairlineDivider()
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }
}

@Composable
fun SettingsHeader(title: String, onBack: () -> Unit) {
    val colors = TracerThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
        }
        Text(title, fontFamily = GeistFontFamily, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
    }
}

@Composable
fun AccountSettingsSubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }
    var isLoading by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        SettingsHeader("Account", onBack)
        if (currentUser != null) {
            Text("Signed in as", fontSize = 12.sp, color = colors.textSecondary)
            Text(currentUser?.displayName ?: "Google Account", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Text(currentUser?.email ?: "", fontSize = 14.sp, color = colors.textSecondary)
            Spacer(Modifier.height(20.dp))
            OutlinedButton(
                onClick = {
                    isLoading = true
                    AuthManager.signOut(credentialManager, scope) {
                        isLoading = false
                        currentUser = null
                        onUpdateSettings { it.copy(localOnlyMode = true, syncEnabled = false) }
                        statusMsg = "Signed out. Local-only mode active."
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Sign out")
            }
        } else {
            Text("Local-only mode", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text("All trades, notes, and reviews stay on this device. Sign in with Google to link an account for optional Pro cloud backup.", fontSize = 14.sp, color = colors.textSecondary)
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    isLoading = true
                    statusMsg = null
                    AuthManager.onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                            onUpdateSettings { it.copy(localOnlyMode = false) }
                            statusMsg = "Signed in."
                        },
                        onAuthError = {
                            isLoading = false
                            statusMsg = it
                        },
                        scope = scope,
                        onAuthCancelled = { isLoading = false },
                    )
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text(if (isLoading) "Signing in..." else "Sign in with Google", fontWeight = FontWeight.SemiBold)
            }
        }
        if (statusMsg != null) {
            Spacer(Modifier.height(12.dp))
            Text(statusMsg!!, fontSize = 13.sp, color = colors.accent)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsSubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onResetAppearance: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val s = state.settings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader("Appearance", onBack)

        Text("THEME", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = s.themeMode == mode,
                    onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                    label = { Text(mode.name.lowercase().replaceFirstChar(Char::uppercase)) },
                )
            }
        }

        SettingsToggleRow("Pure OLED Black (#000000)", "True black canvas in dark mode", s.pureBlackOled) { v ->
            onUpdateSettings { it.copy(pureBlackOled = v) }
        }

        Text("ACCENT COLOR", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentOption.entries.forEach { opt ->
                val selected = s.accentOption == opt
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surface)
                        .border(1.dp, if (selected) colors.accent else colors.hairline, RoundedCornerShape(20.dp))
                        .clickable { onUpdateSettings { it.copy(accentOption = opt) } }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(if (colors.isDark) opt.darkColor else opt.lightColor))
                    Spacer(Modifier.width(8.dp))
                    Text(opt.label, fontSize = 13.sp, color = colors.textPrimary)
                }
            }
        }

        SettingsToggleRow("Color-blind palette (Blue / Orange)", "Replaces green/red with high-contrast blue & orange", s.colorBlindPalette) { v ->
            onUpdateSettings { it.copy(colorBlindPalette = v) }
        }
        SettingsToggleRow("Hide balances (Privacy mode)", "Masks currency amounts across Home, Journal & Stats", s.hideBalances) { v ->
            onUpdateSettings { it.copy(hideBalances = v) }
        }
        SettingsToggleRow("Compact density", "Tighter row spacing for long trade logs", s.compactDensity) { v ->
            onUpdateSettings { it.copy(compactDensity = v) }
        }
        SettingsToggleRow("Home sparkline", "40dp cumulative curve below hero result", s.showSparkline) { v ->
            onUpdateSettings { it.copy(showSparkline = v) }
        }
        SettingsToggleRow("Daily risk meter", "Progress bar below Home hero", s.showRiskMeter) { v ->
            onUpdateSettings { it.copy(showRiskMeter = v) }
        }
        SettingsToggleRow("Navigation labels", "Show text titles under bottom bar icons", s.showNavLabels) { v ->
            onUpdateSettings { it.copy(showNavLabels = v) }
        }

        Text("RESULT DISPLAY FORMAT", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ResultDisplayMode.entries.forEach { mode ->
                FilterChip(
                    selected = s.resultDisplayMode == mode,
                    onClick = { onUpdateSettings { it.copy(resultDisplayMode = mode) } },
                    label = { Text(mode.label, fontSize = 12.sp) },
                )
            }
        }

        Text("DEFAULT HOME PERIOD", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomePeriod.entries.forEach { p ->
                FilterChip(
                    selected = s.defaultHomePeriod == p,
                    onClick = { onUpdateSettings { it.copy(defaultHomePeriod = p) } },
                    label = { Text(p.label) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onResetAppearance, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Reset appearance")
        }
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
fun AnimationsHapticsSubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val s = state.settings
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader("Animations & haptics", onBack)
        Text("ANIMATION LEVEL", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimationPreference.entries.forEach { pref ->
                FilterChip(
                    selected = s.animationPreference == pref,
                    onClick = { onUpdateSettings { it.copy(animationPreference = pref) } },
                    label = { Text(pref.name.lowercase().replaceFirstChar(Char::uppercase)) },
                )
            }
        }
        SettingsToggleRow("Launch logo animation", "Draw Tracer glyph on cold start", s.launchIntroEnabled) { v ->
            onUpdateSettings { it.copy(launchIntroEnabled = v) }
        }
        SettingsToggleRow("Number animations", "Smooth numeric reveals on Home", s.numberRollEnabled) { v ->
            onUpdateSettings { it.copy(numberRollEnabled = v) }
        }
        SettingsToggleRow("Haptic feedback", "Subtle tactile feedback on keypad, saves & scrubbing", s.hapticsEnabled) { v ->
            onUpdateSettings { it.copy(hapticsEnabled = v) }
        }
        SettingsToggleRow("UI sounds", "Off by default for silent journaling", s.soundsEnabled) { v ->
            onUpdateSettings { it.copy(soundsEnabled = v) }
        }
    }
}

@Composable
fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = TracerThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 15.sp, color = colors.textPrimary)
            Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
    HairlineDivider()
}
