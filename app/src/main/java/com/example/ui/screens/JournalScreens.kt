package com.example.ui.screens

import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.AppConfig
import com.example.data.local.DailyReviewEntity
import com.example.data.local.TradeEntity
import com.example.data.local.TradeLegEntity
import com.example.domain.InstrumentPresets
import com.example.domain.learn.ExplainersAndPrompts
import com.example.ui.MainUiState
import com.example.ui.TradeDraft
import com.example.ui.components.HairlineDivider
import com.example.ui.components.TracerCustomNumericKeypad
import com.example.ui.components.TracerFormatters
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JournalScreen(
    state: MainUiState,
    onOpenTradeDetail: (String) -> Unit,
    onEditTrade: (TradeEntity) -> Unit,
    onCloseTradeQuick: (String, Double) -> Unit,
    onDeleteTrade: (String) -> Unit,
    onBulkDelete: (Set<String>) -> Unit,
    onBulkTagStrategy: (Set<String>, String) -> Unit,
    onOpenDailyReview: () -> Unit,
    onClearDemoData: () -> Unit,
    onOpenMarketHub: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = TracerThemeTokens.colors
    var query by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("ALL") } // ALL, OPEN, CLOSED
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkStrategyDialog by remember { mutableStateOf(false) }
    var quickCloseTarget by remember { mutableStateOf<TradeEntity?>(null) }
    var quickClosePriceText by remember { mutableStateOf("") }

    val zone = remember(settingsZone(state)) {
        runCatching { ZoneId.of(state.settings.timezoneId) }.getOrElse { ZoneId.systemDefault() }
    }
    val dateFmt = remember(state.settings.use24HourClock) {
        DateTimeFormatter.ofPattern(if (state.settings.use24HourClock) "MMM d, HH:mm" else "MMM d, h:mm a").withZone(zone)
    }

    val filtered = remember(state.trades, query, filterStatus) {
        state.trades.filter { t ->
            val matchesFilter = when (filterStatus) {
                "OPEN" -> t.closedAtMs == null
                "CLOSED" -> t.closedAtMs != null
                else -> true
            }
            val q = query.trim()
            val matchesSearch = q.isEmpty() ||
                t.instrument.contains(q, ignoreCase = true) ||
                (t.strategy ?: "").contains(q, ignoreCase = true) ||
                t.mistakeTagsCsv.contains(q, ignoreCase = true) ||
                t.notes.contains(q, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (selectedIds.isNotEmpty()) "${selectedIds.size} selected" else "Journal",
                fontFamily = GeistFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                color = colors.textPrimary,
            )
            if (selectedIds.isNotEmpty()) {
                Row {
                    TextButton(onClick = { showBulkStrategyDialog = true }) {
                        Text("Tag", color = colors.accent)
                    }
                    TextButton(onClick = {
                        onBulkDelete(selectedIds)
                        selectedIds = emptySet()
                    }) {
                        Text("Delete", color = colors.loss)
                    }
                    IconButton(onClick = { selectedIds = emptySet() }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel multi-select", tint = colors.textSecondary)
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenMarketHub,
                        modifier = Modifier.testTag("journal_import_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = "Import market data",
                            tint = colors.accent,
                        )
                    }
                    TextButton(
                        onClick = onOpenDailyReview,
                        modifier = Modifier.height(48.dp).testTag("journal_daily_review_button"),
                    ) {
                        Icon(Icons.Outlined.EditNote, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Daily review", color = colors.accent, fontSize = 14.sp)
                    }
                }
            }
        }

        if (state.demoTradesCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.raisedSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${state.demoTradesCount} demo trades active", fontSize = 13.sp, color = colors.textSecondary)
                Text(
                    "Remove demo",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    modifier = Modifier.clickable { onClearDemoData() },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search symbol, strategy, mistake, notes") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
            singleLine = true,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "All", "OPEN" to "Open", "CLOSED" to "Closed").forEach { (key, label) ->
                FilterChip(
                    selected = filterStatus == key,
                    onClick = { filterStatus = key },
                    label = { Text(label) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        HairlineDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filtered, key = { it.id }) { trade ->
                var dragOffset by remember { mutableFloatStateOf(0f) }
                val isSelected = trade.id in selectedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(if (isSelected) colors.raisedSurface else colors.background)
                        .combinedClickable(
                            onClick = {
                                if (selectedIds.isNotEmpty()) {
                                    selectedIds = if (isSelected) selectedIds - trade.id else selectedIds + trade.id
                                } else {
                                    onOpenTradeDetail(trade.id)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (isSelected) selectedIds - trade.id else selectedIds + trade.id
                            },
                        )
                        .pointerInput(trade.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragOffset < -90f) {
                                        onDeleteTrade(trade.id)
                                    } else if (dragOffset > 90f) {
                                        if (trade.closedAtMs == null) {
                                            quickCloseTarget = trade
                                            quickClosePriceText = trade.entryPrice.toString()
                                        } else {
                                            onEditTrade(trade)
                                        }
                                    }
                                    dragOffset = 0f
                                },
                                onHorizontalDrag = { _, delta -> dragOffset += delta },
                            )
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (trade.side == "LONG") Icons.AutoMirrored.Outlined.TrendingUp else Icons.AutoMirrored.Outlined.TrendingDown,
                            contentDescription = trade.side,
                            tint = if (trade.side == "LONG") colors.profit else colors.loss,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(trade.instrument, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
                                if (!trade.strategy.isNullOrBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(trade.strategy, fontSize = 12.sp, color = colors.textSecondary)
                                }
                                if (trade.demo) {
                                    Spacer(Modifier.width(6.dp))
                                    Text("DEMO", fontSize = 10.sp, color = colors.textSecondary)
                                }
                            }
                            Text(
                                text = dateFmt.format(Instant.ofEpochMilli(trade.closedAtMs ?: trade.openedAtMs)),
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        val rStr = if (trade.closedAtMs == null) "OPEN" else TracerFormatters.formatR(trade.rMultiple)
                        val rColor = when {
                            trade.closedAtMs == null -> colors.accent
                            (trade.rMultiple ?: 0.0) > 0.0 -> colors.profit
                            (trade.rMultiple ?: 0.0) < 0.0 -> colors.loss
                            else -> colors.textSecondary
                        }
                        Text(rStr, style = TracerTextStyles.mono15, fontWeight = FontWeight.SemiBold, color = rColor)
                        if (trade.closedAtMs != null) {
                            Text(
                                TracerFormatters.formatSignedCurrency(trade.pnl, state.settings.currencySymbol, state.settings.hideBalances),
                                style = TracerTextStyles.mono11,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
                HairlineDivider()
            }
            item { Spacer(Modifier.height(84.dp)) }
        }
    }

    if (quickCloseTarget != null) {
        val target = quickCloseTarget!!
        AlertDialog(
            onDismissRequest = { quickCloseTarget = null },
            title = { Text("Close ${target.instrument}") },
            text = {
                OutlinedTextField(
                    value = quickClosePriceText,
                    onValueChange = { quickClosePriceText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Exit price") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = quickClosePriceText.toDoubleOrNull()
                    if (p != null && p > 0.0) {
                        onCloseTradeQuick(target.id, p)
                    }
                    quickCloseTarget = null
                }) { Text("Close trade") }
            },
            dismissButton = {
                TextButton(onClick = { quickCloseTarget = null }) { Text("Cancel") }
            },
        )
    }

    if (showBulkStrategyDialog) {
        val strategies = state.tags.filter { it.kind == "STRATEGY" }
        AlertDialog(
            onDismissRequest = { showBulkStrategyDialog = false },
            title = { Text("Assign strategy") },
            text = {
                Column {
                    strategies.forEach { tag ->
                        Text(
                            text = tag.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onBulkTagStrategy(selectedIds, tag.name)
                                    selectedIds = emptySet()
                                    showBulkStrategyDialog = false
                                }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBulkStrategyDialog = false }) { Text("Cancel") }
            },
        )
    }
}

private fun settingsZone(state: MainUiState): String = state.settings.timezoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTradeBottomSheet(
    draft: TradeDraft,
    state: MainUiState,
    onUpdateDraft: ((TradeDraft) -> TradeDraft) -> Unit,
    onSave: () -> Result<TradeEntity>,
    onOpenPaywall: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    var activeKeypadField by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showMoreDetails by remember { mutableStateOf(draft.editingTradeId != null) }

    val maxScreenshots = if (state.settings.isPro) 10 else AppConfig.FREE_SCREENSHOT_LIMIT
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            onUpdateDraft { d ->
                val combined = (d.screenshotUris + uris.map { it.toString() }).distinct()
                d.copy(screenshotUris = combined.take(maxScreenshots))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (draft.editingTradeId == null) "Log trade" else "Edit trade",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("LONG", "SHORT").forEach { side ->
                        val selected = draft.side == side
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) (if (side == "LONG") colors.profit else colors.loss) else colors.raisedSurface)
                                .clickable { onUpdateDraft { it.copy(side = side) } }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = side,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) colors.background else colors.textSecondary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            // Instrument selector chips
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.instruments.take(7).forEach { inst ->
                    FilterChip(
                        selected = draft.instrument == inst.symbol,
                        onClick = { onUpdateDraft { it.copy(instrument = inst.symbol) } },
                        label = { Text(inst.symbol, style = TracerTextStyles.mono13) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            // Custom keypad-backed number fields
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeypadFieldBox("ENTRY", draft.entryText, activeKeypadField == "ENTRY", Modifier.weight(1f)) {
                    activeKeypadField = "ENTRY"
                }
                KeypadFieldBox("STOP LOSS", draft.stopText, activeKeypadField == "STOP", Modifier.weight(1f)) {
                    activeKeypadField = "STOP"
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeypadFieldBox("EXIT (OR BLANK = OPEN)", draft.exitText, activeKeypadField == "EXIT", Modifier.weight(1f)) {
                    activeKeypadField = "EXIT"
                }
                KeypadFieldBox("SIZE", draft.sizeText, activeKeypadField == "SIZE", Modifier.weight(1f)) {
                    activeKeypadField = "SIZE"
                }
            }

            if (activeKeypadField != null) {
                Spacer(Modifier.height(10.dp))
                val inst = InstrumentPresets.findBySymbol(draft.instrument, state.instruments)
                val curVal = when (activeKeypadField) {
                    "ENTRY" -> draft.entryText
                    "STOP" -> draft.stopText
                    "EXIT" -> draft.exitText
                    else -> draft.sizeText
                }
                TracerCustomNumericKeypad(
                    currentValue = curVal,
                    tickSize = if (activeKeypadField == "SIZE") state.settings.lotRoundingStep else inst.pipSize,
                    lastValue = if (activeKeypadField == "SIZE") state.trades.firstOrNull()?.size?.toString() else null,
                    hapticsEnabled = state.settings.hapticsEnabled,
                    onValueChange = { next ->
                        onUpdateDraft {
                            when (activeKeypadField) {
                                "ENTRY" -> it.copy(entryText = next)
                                "STOP" -> it.copy(stopText = next)
                                "EXIT" -> it.copy(exitText = next, isOpen = next.isBlank())
                                else -> it.copy(sizeText = next)
                            }
                        }
                    },
                    onDone = { activeKeypadField = null },
                )
            }

            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { showMoreDetails = !showMoreDetails }) {
                Text(if (showMoreDetails) "Hide details" else "Drag / expand for strategy, tags, checklist & notes", color = colors.accent)
            }

            if (showMoreDetails) {
                val strategies = state.tags.filter { it.kind == "STRATEGY" }
                Text("STRATEGY", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    strategies.forEach { st ->
                        FilterChip(
                            selected = draft.strategy == st.name,
                            onClick = { onUpdateDraft { it.copy(strategy = st.name) } },
                            label = { Text(st.name) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                val mistakes = state.tags.filter { it.kind == "MISTAKE" }
                Text("MISTAKE TAGS", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    mistakes.forEach { mt ->
                        val selected = mt.name in draft.mistakeTags
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateDraft {
                                    it.copy(mistakeTags = if (selected) it.mistakeTags - mt.name else it.mistakeTags + mt.name)
                                }
                            },
                            label = { Text(mt.name) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Followed plan", fontSize = 15.sp)
                    Switch(
                        checked = draft.followedPlan,
                        onCheckedChange = { v -> onUpdateDraft { it.copy(followedPlan = v) } },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Emotion (1-5): ${draft.emotion}", fontSize = 14.sp, color = colors.textSecondary)
                    Row {
                        (1..5).forEach { n ->
                            TextButton(onClick = { onUpdateDraft { it.copy(emotion = n) } }) {
                                Text("$n", color = if (draft.emotion == n) colors.accent else colors.textSecondary)
                            }
                        }
                    }
                }
                if (state.checklistItems.any { it.enabled }) {
                    Text("PRE-TRADE CHECKLIST", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
                    state.checklistItems.filter { it.enabled }.forEach { item ->
                        val checked = item.id in draft.checkedChecklistIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateDraft {
                                        it.copy(checkedChecklistIds = if (checked) it.checkedChecklistIds - item.id else it.checkedChecklistIds + item.id)
                                    }
                                },
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                onUpdateDraft {
                                    it.copy(checkedChecklistIds = if (checked) it.checkedChecklistIds - item.id else it.checkedChecklistIds + item.id)
                                }
                            })
                            Text(item.text, fontSize = 13.sp, color = colors.textPrimary)
                        }
                    }
                }
                OutlinedTextField(
                    value = draft.notes,
                    onValueChange = { v -> onUpdateDraft { it.copy(notes = v) } },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (!state.settings.isPro && draft.screenshotUris.size >= maxScreenshots) {
                            onOpenPaywall("screenshots")
                        } else {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Attach chart screenshots (${draft.screenshotUris.size}/$maxScreenshots)")
                }
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(8.dp))
                Text(errorMsg!!, color = colors.loss, fontSize = 13.sp)
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    val res = onSave()
                    res.fold(
                        onSuccess = {
                            if (state.settings.hapticsEnabled) {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            }
                            onDismiss()
                        },
                        onFailure = { e -> errorMsg = e.message },
                    )
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_trade_button"),
            ) {
                Text("Save trade", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun KeypadFieldBox(
    label: String,
    value: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.raisedSurface)
            .border(1.dp, if (isActive) colors.accent else colors.hairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column {
            Text(label, fontSize = 10.sp, letterSpacing = 0.6.sp, color = colors.textSecondary)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value.ifBlank { "--" },
                style = TracerTextStyles.mono17,
                color = if (value.isBlank()) colors.textDisabled else colors.textPrimary,
            )
        }
    }
}

@Composable
fun TradeDetailScreen(
    trade: TradeEntity,
    legs: List<TradeLegEntity>,
    currencySymbol: String,
    hideBalances: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddPartialLeg: (legType: String, price: Double, size: Double) -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    var showLegDialog by remember { mutableStateOf(false) }
    var legType by remember { mutableStateOf("EXIT") }
    var legPrice by remember { mutableStateOf(trade.entryPrice.toString()) }
    var legSize by remember { mutableStateOf((trade.size / 2.0).toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit trade", tint = colors.textPrimary)
                }
                IconButton(onClick = {
                    onDelete()
                    onBack()
                }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete trade", tint = colors.loss)
                }
            }
        }

        Text(trade.instrument, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (trade.closedAtMs == null) "OPEN ${trade.side}" else "${trade.side}  •  ${TracerFormatters.formatR(trade.rMultiple)}",
            style = TracerTextStyles.mono24,
            color = if (trade.closedAtMs == null) colors.accent else if ((trade.rMultiple ?: 0.0) >= 0) colors.profit else colors.loss,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            TracerFormatters.formatSignedCurrency(trade.pnl, currencySymbol, hideBalances),
            style = TracerTextStyles.mono15,
            color = colors.textSecondary,
        )

        Spacer(Modifier.height(20.dp))
        HairlineDivider()
        DetailRow("Entry Price", trade.entryPrice.toString())
        DetailRow("Exit Price", trade.exitPrice?.toString() ?: "Open")
        DetailRow("Stop Loss", trade.stopLoss?.toString() ?: "None (excluded from R)")
        DetailRow("Take Profit", trade.takeProfit?.toString() ?: "None")
        DetailRow("Size", trade.size.toString())
        DetailRow("Fees / Swap", "${trade.fees} / ${trade.swap}")
        DetailRow("Strategy", trade.strategy ?: "Untagged")
        DetailRow("Mistakes", trade.mistakeTagsCsv.ifBlank { "None" })
        DetailRow("Followed Plan", if (trade.followedPlan) "Yes" else "No")
        DetailRow("Emotion / Confidence", "${trade.emotion}/5  •  ${trade.confidence}/5")
        if (trade.checklistScore != null) DetailRow("Checklist Score", "${trade.checklistScore}%")

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("EXECUTION LEGS (${legs.size})", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
            TextButton(onClick = { showLegDialog = true }) {
                Text("Add leg / partial close", color = colors.accent)
            }
        }
        legs.forEach { leg ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("${leg.type}  •  ${leg.size}", style = TracerTextStyles.mono13, color = colors.textPrimary)
                Text(leg.price.toString(), style = TracerTextStyles.mono13, color = colors.textSecondary)
            }
            HairlineDivider()
        }

        if (trade.notes.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Text("NOTES", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
            Spacer(Modifier.height(6.dp))
            Text(trade.notes, fontSize = 15.sp, lineHeight = 22.sp, color = colors.textPrimary)
        }

        val uris = trade.screenshotUrisCsv.split("|").filter { it.isNotBlank() }
        if (uris.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("SCREENSHOTS", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                uris.forEach { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Trade screenshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(8.dp)),
                    )
                }
            }
        }
        Spacer(Modifier.height(80.dp))
    }

    if (showLegDialog) {
        AlertDialog(
            onDismissRequest = { showLegDialog = false },
            title = { Text("Add leg (Partial close / Scale-in)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("EXIT", "ENTRY").forEach { t ->
                            FilterChip(selected = legType == t, onClick = { legType = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(value = legPrice, onValueChange = { legPrice = it }, label = { Text("Price") })
                    OutlinedTextField(value = legSize, onValueChange = { legSize = it }, label = { Text("Size") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = legPrice.toDoubleOrNull()
                    val s = legSize.toDoubleOrNull()
                    if (p != null && p > 0 && s != null && s > 0) {
                        onAddPartialLeg(legType, p, s)
                        showLegDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showLegDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = TracerThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 14.sp, color = colors.textSecondary)
        Text(value, style = TracerTextStyles.mono15, color = colors.textPrimary)
    }
    HairlineDivider()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyReviewSheet(
    reviews: List<DailyReviewEntity>,
    onSave: (dateKey: String, followedPlan: Boolean, biggestMistake: String, tomorrowNote: String, promptId: String, promptAnswer: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    val todayKey = remember { LocalDate.now().toString() }
    val promptIndex = remember { (LocalDate.now().dayOfYear) % ExplainersAndPrompts.reflectionPrompts.size }
    val prompt = ExplainersAndPrompts.reflectionPrompts[promptIndex]

    var followedPlan by remember { mutableStateOf(true) }
    var mistake by remember { mutableStateOf("") }
    var tomorrow by remember { mutableStateOf("") }
    var promptAnswer by remember { mutableStateOf("") }
    var showWeekly by remember { mutableStateOf(false) }

    // Quiet streak shown only inside Journal Daily Review (never on Home)
    val streakCount = remember(reviews) { reviews.size }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Daily review ($todayKey)", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("$streakCount logged", style = TracerTextStyles.mono13, color = colors.textSecondary)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showWeekly, onClick = { showWeekly = false }, label = { Text("Daily") })
                FilterChip(selected = showWeekly, onClick = { showWeekly = true }, label = { Text("Weekly template") })
            }
            Spacer(Modifier.height(12.dp))

            if (showWeekly) {
                ExplainersAndPrompts.weeklyReviewQuestions.forEach { q ->
                    Text(q, fontSize = 14.sp, color = colors.textPrimary, modifier = Modifier.padding(vertical = 4.dp))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = promptAnswer,
                    onValueChange = { promptAnswer = it },
                    label = { Text("Weekly reflection notes") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Did you follow your plan?", fontSize = 15.sp)
                    Switch(checked = followedPlan, onCheckedChange = { followedPlan = it })
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = mistake,
                    onValueChange = { mistake = it },
                    label = { Text("Biggest mistake today") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = tomorrow,
                    onValueChange = { tomorrow = it },
                    label = { Text("One thing for tomorrow") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text("REFLECTION PROMPT (${prompt.focusArea.uppercase()})", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.accent)
                Spacer(Modifier.height(4.dp))
                Text(prompt.question, fontSize = 15.sp, color = colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = promptAnswer,
                    onValueChange = { promptAnswer = it },
                    label = { Text("Your reflection") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    onSave(todayKey, followedPlan, mistake, tomorrow, if (showWeekly) "weekly" else prompt.id, promptAnswer)
                    onDismiss()
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save review", fontWeight = FontWeight.SemiBold)
            }

            if (reviews.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text("PAST REVIEWS", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.textSecondary)
                Spacer(Modifier.height(6.dp))
                reviews.take(5).forEach { r ->
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text("${r.dateKey}  •  ${if (r.followedPlan) "Followed plan" else "Off plan"}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        if (r.tomorrowNote.isNotBlank()) Text("Tomorrow: ${r.tomorrowNote}", fontSize = 13.sp, color = colors.textSecondary)
                    }
                    HairlineDivider()
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
