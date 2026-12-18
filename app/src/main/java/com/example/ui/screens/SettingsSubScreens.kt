package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.AppConfig
import com.example.data.local.AccountEntity
import com.example.data.local.AppSettings
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.InstrumentEntity
import com.example.data.local.RiskRuleEntity
import com.example.data.local.TagEntity
import com.example.domain.learn.ExplainersAndPrompts
import com.example.ui.MainUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TradingDefaultsSubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onResetDefaults: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val s = state.settings
    var riskText by remember(s.defaultRiskPercent) { mutableStateOf(s.defaultRiskPercent.toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader("Trading defaults", onBack)

        Text("DEFAULT INSTRUMENT", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.instruments.take(8).forEach { inst ->
                FilterChip(
                    selected = s.defaultInstrument == inst.symbol,
                    onClick = { onUpdateSettings { it.copy(defaultInstrument = inst.symbol) } },
                    label = { Text(inst.symbol, style = TracerTextStyles.mono13) },
                )
            }
        }

        OutlinedTextField(
            value = riskText,
            onValueChange = {
                riskText = it.filter { c -> c.isDigit() || c == '.' }
                riskText.toDoubleOrNull()?.let { v -> onUpdateSettings { st -> st.copy(defaultRiskPercent = v) } }
            },
            label = { Text("Default risk % per trade") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("LONG", "SHORT").forEach { side ->
                FilterChip(
                    selected = s.defaultSide == side,
                    onClick = { onUpdateSettings { it.copy(defaultSide = side) } },
                    label = { Text("Default $side") },
                )
            }
        }

        SettingsToggleRow("Remember last values", "Carry account, instrument & strategy to next trade", s.rememberLastValues) { v ->
            onUpdateSettings { it.copy(rememberLastValues = v) }
        }
        SettingsToggleRow("Require stop loss", "Block saving closed/open trades without stop price", s.requireStopLoss) { v ->
            onUpdateSettings { it.copy(requireStopLoss = v) }
        }

        Text("LOT ROUNDING STEP", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.01, 0.05, 0.1, 1.0).forEach { step ->
                FilterChip(
                    selected = kotlin.math.abs(s.lotRoundingStep - step) < 1e-4,
                    onClick = { onUpdateSettings { it.copy(lotRoundingStep = step) } },
                    label = { Text(step.toString(), style = TracerTextStyles.mono13) },
                )
            }
        }

        OutlinedButton(onClick = onResetDefaults, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Reset trading defaults")
        }
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
fun AccountsSettingsSubScreen(
    state: MainUiState,
    onSaveAccount: (AccountEntity) -> Unit,
    onAddCashMovement: (accountId: String, type: String, amount: Double, note: String) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenPaywall: (String) -> Unit = {},
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    var showAddAccount by remember { mutableStateOf(false) }
    var cashTargetId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader("Accounts", onBack)

        SettingsToggleRow("Combined account view", "Aggregate stats across all accounts", state.settings.combinedAccountView) { v ->
            onUpdateSettings { it.copy(combinedAccountView = v) }
        }

        state.accounts.forEach { acc ->
            val accTrades = state.trades.filter { it.accountId == acc.id && it.closedAtMs != null }
            val netTradingPnl = accTrades.sumOf { it.pnl ?: 0.0 }
            val cashNet = state.cashMovements.filter { it.accountId == acc.id }.sumOf { if (it.type == "DEPOSIT") it.amount else -it.amount }
            val balance = acc.startingBalance + netTradingPnl + cashNet

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(acc.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.textPrimary)
                    Text(acc.type, fontSize = 11.sp, color = colors.accent)
                }
                Text(
                    text = if (state.settings.hideBalances) "${acc.currency} ••••" else String.format(Locale.US, "%s %,.2f", acc.currency, balance),
                    style = TracerTextStyles.mono17,
                    color = colors.textPrimary,
                )
                if (acc.type == "PROP_FIRM" && acc.propProfitTarget != null && acc.propProfitTarget > 0) {
                    val progress = (netTradingPnl / acc.propProfitTarget).toFloat().coerceIn(0f, 1f)
                    Text("Prop profit target: ${String.format(Locale.US, "%.0f / %.0f", netTradingPnl, acc.propProfitTarget)}", fontSize = 12.sp, color = colors.textSecondary)
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = colors.profit, trackColor = colors.hairline)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onUpdateSettings { it.copy(defaultAccountId = acc.id) } }) {
                        Text(if (state.settings.defaultAccountId == acc.id) "Default" else "Set default", color = colors.accent)
                    }
                    TextButton(onClick = { cashTargetId = acc.id }) {
                        Text("Deposit / Withdraw", color = colors.textSecondary)
                    }
                }
            }
        }

        val atAccountLimit = !state.settings.isPro && state.accounts.size >= AppConfig.FREE_ACCOUNT_LIMIT
        Button(
            onClick = {
                if (atAccountLimit) onOpenPaywall("multi_account") else showAddAccount = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Text(
                text = if (atAccountLimit) "Add account (Pro  •  Free allows 1)" else "Add account (Live / Demo / Prop Firm)",
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(48.dp))
    }

    if (showAddAccount) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("PROP_FIRM") }
        var bal by remember { mutableStateOf("100000") }
        var target by remember { mutableStateOf("8000") }
        AlertDialog(
            onDismissRequest = { showAddAccount = false },
            title = { Text("New account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account name") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("LIVE", "DEMO", "PROP_FIRM").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t, fontSize = 11.sp) })
                        }
                    }
                    OutlinedTextField(value = bal, onValueChange = { bal = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Starting balance") })
                    if (type == "PROP_FIRM") {
                        OutlinedTextField(value = target, onValueChange = { target = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Profit target ($)") })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val b = bal.toDoubleOrNull() ?: 10_000.0
                    onSaveAccount(
                        AccountEntity(
                            id = "acc_${UUID.randomUUID()}",
                            name = name.ifBlank { type },
                            type = type,
                            currency = "USD",
                            startingBalance = b,
                            colorHex = "#7DA8FF",
                            propProfitTarget = if (type == "PROP_FIRM") target.toDoubleOrNull() else null,
                        )
                    )
                    showAddAccount = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddAccount = false }) { Text("Cancel") } },
        )
    }

    if (cashTargetId != null) {
        var amount by remember { mutableStateOf("") }
        var cmType by remember { mutableStateOf("DEPOSIT") }
        AlertDialog(
            onDismissRequest = { cashTargetId = null },
            title = { Text("Cash movement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("DEPOSIT", "WITHDRAWAL").forEach { t ->
                            FilterChip(selected = cmType == t, onClick = { cmType = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Amount") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    amount.toDoubleOrNull()?.takeIf { it > 0 }?.let { amt ->
                        onAddCashMovement(cashTargetId!!, cmType, amt, cmType.lowercase())
                    }
                    cashTargetId = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { cashTargetId = null }) { Text("Cancel") } },
        )
    }
}

@Composable
fun InstrumentsSettingsSubScreen(
    state: MainUiState,
    onSaveInstrument: (InstrumentEntity) -> Unit,
    onResetPresets: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    var showAdd by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SettingsHeader("Instruments", onBack)
        state.instruments.forEach { inst ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(inst.symbol, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Text("${inst.type}  •  Contract ${inst.contractSize}  •  Pip ${inst.pipSize}", fontSize = 12.sp, color = colors.textSecondary)
                }
                Text(inst.quoteCurrency, style = TracerTextStyles.mono13, color = colors.accent)
            }
            HairlineDivider()
        }
        Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Add custom instrument")
        }
        OutlinedButton(onClick = onResetPresets, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Reset built-in presets")
        }
        Spacer(Modifier.height(48.dp))
    }

    if (showAdd) {
        var sym by remember { mutableStateOf("") }
        var contract by remember { mutableStateOf("100000") }
        var pip by remember { mutableStateOf("0.0001") }
        var quote by remember { mutableStateOf("USD") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Custom instrument") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sym, onValueChange = { sym = it.uppercase() }, label = { Text("Symbol (e.g. USDCAD)") })
                    OutlinedTextField(value = contract, onValueChange = { contract = it }, label = { Text("Contract size") })
                    OutlinedTextField(value = pip, onValueChange = { pip = it }, label = { Text("Pip / tick size") })
                    OutlinedTextField(value = quote, onValueChange = { quote = it.uppercase() }, label = { Text("Quote currency") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (sym.isNotBlank()) {
                        onSaveInstrument(
                            InstrumentEntity(
                                id = "inst_${sym.lowercase()}",
                                symbol = sym,
                                type = "FOREX",
                                contractSize = contract.toDoubleOrNull() ?: 100_000.0,
                                decimals = 5,
                                pipSize = pip.toDoubleOrNull() ?: 0.0001,
                                quoteCurrency = quote.ifBlank { "USD" },
                            )
                        )
                    }
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun StrategiesTagsSubScreen(
    state: MainUiState,
    onSaveTag: (TagEntity) -> Unit,
    onDeleteTag: (String) -> Unit,
    onSaveChecklistItem: (ChecklistItemEntity) -> Unit,
    onDeleteChecklistItem: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    var newTagName by remember { mutableStateOf("") }
    var newTagKind by remember { mutableStateOf("STRATEGY") }
    var newCheckText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeader("Strategies, tags & checklist", onBack)

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("STRATEGY", "MISTAKE", "SETUP").forEach { k ->
                FilterChip(selected = newTagKind == k, onClick = { newTagKind = k }, label = { Text(k) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = newTagName, onValueChange = { newTagName = it }, label = { Text("New tag") }, modifier = Modifier.weight(1f))
            Button(onClick = {
                if (newTagName.isNotBlank()) {
                    onSaveTag(TagEntity("tag_${UUID.randomUUID()}", newTagKind, newTagName.trim()))
                    newTagName = ""
                }
            }, modifier = Modifier.height(48.dp)) { Text("Add") }
        }
        state.tags.forEach { tag ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${tag.kind}: ${tag.name}", fontSize = 14.sp, color = colors.textPrimary)
                IconButton(onClick = { onDeleteTag(tag.id) }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete tag", tint = colors.textSecondary)
                }
            }
            HairlineDivider()
        }

        Spacer(Modifier.height(8.dp))
        Text("PRE-TRADE CHECKLIST", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = newCheckText, onValueChange = { newCheckText = it }, label = { Text("Add rule check") }, modifier = Modifier.weight(1f))
            Button(onClick = {
                if (newCheckText.isNotBlank()) {
                    onSaveChecklistItem(ChecklistItemEntity("chk_${UUID.randomUUID()}", newCheckText.trim(), state.checklistItems.size))
                    newCheckText = ""
                }
            }, modifier = Modifier.height(48.dp)) { Text("Add") }
        }
        TextButton(onClick = {
            ExplainersAndPrompts.defaultChecklistTemplates.first().second.forEachIndexed { idx, line ->
                onSaveChecklistItem(ChecklistItemEntity("chk_tpl_$idx", line, idx))
            }
        }) { Text("Load starter pre-trade checklist template", color = colors.accent) }

        state.checklistItems.forEach { item ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(item.text, fontSize = 14.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                IconButton(onClick = { onDeleteChecklistItem(item.id) }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete checklist item", tint = colors.textSecondary)
                }
            }
            HairlineDivider()
        }
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
fun RiskRulesSubScreen(
    state: MainUiState,
    onSaveRiskRule: (RiskRuleEntity) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val existing = state.riskRules.firstOrNull { it.accountId == "GLOBAL" } ?: RiskRuleEntity("GLOBAL", 3.0, 6.0, 4, 2.0, 3, 3)
    var dailyR by remember(existing) { mutableStateOf(existing.maxDailyLossR?.toString() ?: "3.0") }
    var maxTrades by remember(existing) { mutableStateOf(existing.maxTradesPerDay?.toString() ?: "4") }
    var cooldown by remember(existing) { mutableStateOf(existing.cooldownAfterLosses?.toString() ?: "3") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeader("Risk rules", onBack)
        OutlinedTextField(value = dailyR, onValueChange = { dailyR = it }, label = { Text("Max daily loss (R)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = maxTrades, onValueChange = { maxTrades = it }, label = { Text("Max trades per day") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = cooldown, onValueChange = { cooldown = it }, label = { Text("Cooldown reminder after N consecutive losses") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                onSaveRiskRule(
                    existing.copy(
                        maxDailyLossR = dailyR.toDoubleOrNull(),
                        maxTradesPerDay = maxTrades.toIntOrNull(),
                        cooldownAfterLosses = cooldown.toIntOrNull(),
                    )
                )
                onBack()
            },
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text("Save risk rules", fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
fun SessionsTimeSubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val s = state.settings
    var offsetText by remember(s.brokerUtcOffsetHours) { mutableStateOf(s.brokerUtcOffsetHours.toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeader("Sessions & time", onBack)
        Text("Device / Display Timezone: ${s.timezoneId}", fontSize = 14.sp, color = colors.textSecondary)
        OutlinedTextField(
            value = offsetText,
            onValueChange = {
                offsetText = it
                offsetText.toDoubleOrNull()?.let { h -> onUpdateSettings { st -> st.copy(brokerUtcOffsetHours = h) } }
            },
            label = { Text("Broker server UTC offset (hours, e.g. 2 or 3)") },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("DAILY ROLLOVER HOUR", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "00:00 Midnight", 17 to "17:00 NY Close").forEach { (h, label) ->
                FilterChip(selected = s.rolloverHour == h, onClick = { onUpdateSettings { it.copy(rolloverHour = h) } }, label = { Text(label) })
            }
        }
        SettingsToggleRow("24-hour clock", "Display timestamps in 24h format", s.use24HourClock) { v ->
            onUpdateSettings { it.copy(use24HourClock = v) }
        }
    }
}

@Composable
fun NotificationsSettingsSubScreen(
    state: MainUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val context = LocalContext.current
    val s = state.settings
    var permNote by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            onUpdateSettings { it.copy(notificationsEnabled = true) }
            permNote = "Notification permission granted."
        } else {
            onUpdateSettings { it.copy(notificationsEnabled = false) }
            permNote = "Notification permission denied. Local reminders stay disabled."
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
        SettingsHeader("Notifications", onBack)
        SettingsToggleRow("Allow reminders", "Requests Android notification permission only when enabled", s.notificationsEnabled) { want ->
            if (want && Build.VERSION.SDK_INT >= 33) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                if (granted) onUpdateSettings { it.copy(notificationsEnabled = true) }
                else launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onUpdateSettings { it.copy(notificationsEnabled = want) }
            }
        }
        SettingsToggleRow("Daily log reminder", "Evening reminder to log open/closed trades", s.dailyLogReminderEnabled) { v ->
            onUpdateSettings { it.copy(dailyLogReminderEnabled = v) }
        }
        SettingsToggleRow("Daily review reminder", "Reminder to complete reflection prompt", s.dailyReviewReminderEnabled) { v ->
            onUpdateSettings { it.copy(dailyReviewReminderEnabled = v) }
        }
        SettingsToggleRow("Risk limit warnings", "In-app caution banner when daily R reaches 80%+", s.riskRuleAlertsEnabled) { v ->
            onUpdateSettings { it.copy(riskRuleAlertsEnabled = v) }
        }
        if (permNote != null) Text(permNote!!, fontSize = 13.sp, color = colors.accent)
    }
}
