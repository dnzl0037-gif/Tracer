package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.example.domain.CsvImportPreview
import com.example.ui.ImportParseUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.components.TracerFormatters
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import kotlinx.coroutines.launch
import java.io.OutputStream
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketDataHubScreen(
    importPreview: CsvImportPreview?,
    importParseState: ImportParseUiState,
    currencySymbol: String,
    hideBalances: Boolean,
    onImportScreenshots: (List<Uri>) -> Unit,
    onImportPdfStatement: (Uri) -> Unit,
    onPreviewStructuredFile: (String, Boolean) -> Unit,
    onPreviewRawText: (String) -> Unit,
    onConfirmImport: () -> Int,
    onClearPreview: () -> Unit,
    onInstantPdfShare: () -> Unit,
    onWritePdf: suspend (OutputStream, (String) -> Unit) -> Unit,
    onBuildCsvExport: suspend () -> String,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pastedText by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val screenshotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            statusBanner = null
            onImportScreenshots(uris)
        }
    }

    val pdfDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            statusBanner = null
            onImportPdfStatement(uri)
        }
    }

    val fileDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            statusBanner = null
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                val trimmed = content.trimStart()
                val looksJson = trimmed.startsWith("{") || trimmed.startsWith("[")
                onPreviewStructuredFile(content, looksJson)
            } else {
                statusBanner = "Selected document was empty or unreadable."
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    onWritePdf(os) { stage -> statusBanner = stage }
                }
                statusBanner = "Institutional PDF saved to Files."
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val csv = onBuildCsvExport()
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
                statusBanner = "CSV ledger saved."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("market_hub_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Column {
                Text(
                    text = "Data Desk & PDF",
                    fontFamily = GeistFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Multi-format broker import & instant institutional PDF",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                )
            }
        }

        // Instant PDF Tear-Sheet Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.raisedSurface)
                .border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("INSTANT PDF TEAR-SHEET", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
            }
            Text(
                text = "Generates a multi-page institutional PDF with equity curve, fee/tax real-return audit, macro correlation exposure, and trade execution ledger.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.textPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onInstantPdfShare,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("hub_instant_pdf_button"),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Instant PDF", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { savePdfLauncher.launch("tracer_institutional_report.pdf") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("Save PDF")
                }
            }
            OutlinedButton(
                onClick = { saveCsvLauncher.launch("tracer_trades_export.csv") },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export full ledger as CSV")
            }
        }

        // Import Formats Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("IMPORT MARKET DATA", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
            Text(
                text = "Import broker executions from screenshots, PDF account statements, CSV/TSV/MT4-MT5 HTML, JSON portfolios, or pasted tickets.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.textSecondary,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("hub_import_screenshots_button"),
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Screenshots", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = { pdfDocPicker.launch(arrayOf("application/pdf")) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("hub_import_pdf_button"),
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF Statement")
                }

                OutlinedButton(
                    onClick = { fileDocPicker.launch(arrayOf("text/*", "application/json", "application/*")) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("hub_import_docs_button"),
                ) {
                    Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CSV / HTML / JSON")
                }
            }

            HairlineDivider()
            Text("QUICK-PASTE EXECUTION TICKET OR RAW LOGS", fontSize = 11.sp, letterSpacing = 0.6.sp, color = colors.textSecondary)
            OutlinedTextField(
                value = pastedText,
                onValueChange = { pastedText = it },
                placeholder = { Text("e.g. LONG EURUSD 1.0 @ 1.0850 SL 1.0830 EXIT 1.0890 PNL +400\nOr paste CSV, JSON, or broker email text") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("hub_paste_input"),
            )
            Button(
                onClick = { onPreviewRawText(pastedText) },
                enabled = pastedText.isNotBlank() && importParseState !is ImportParseUiState.Loading,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.raisedSurface, contentColor = colors.accent),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("hub_parse_text_button"),
            ) {
                Text("Parse Pasted Market Data", fontWeight = FontWeight.SemiBold)
            }
        }

        // Parse Status Feedback
        when (importParseState) {
            is ImportParseUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.raisedSurface)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.accent, strokeWidth = 2.dp)
                    Text(importParseState.status, fontSize = 13.sp, color = colors.textPrimary)
                }
            }
            is ImportParseUiState.Error -> {
                Text(importParseState.message, fontSize = 13.sp, color = colors.loss)
            }
            is ImportParseUiState.Success -> {
                Text(importParseState.message, fontSize = 13.sp, color = colors.profit)
            }
            ImportParseUiState.Idle -> {}
        }

        if (statusBanner != null) {
            Text(statusBanner!!, fontSize = 13.sp, color = colors.accent)
        }

        // Staged Preview Card
        if (importPreview != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.5.dp, colors.accent, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("STAGED IMPORT: ${importPreview.detectedFormat}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                Text(
                    text = "Ready: ${importPreview.allParsedTrades.size}  |  Duplicates skipped: ${importPreview.duplicatesSkipped}  |  Skipped rows: ${importPreview.badRowsCount}",
                    style = TracerTextStyles.mono11,
                    color = colors.textSecondary,
                )
                importPreview.previewTrades.take(5).forEach { t ->
                    HairlineDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("${t.instrument}  ${t.side}  (${t.size})", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.textPrimary)
                            Text("Entry ${t.entryPrice}${t.exitPrice?.let { " -> $it" } ?: ""}", style = TracerTextStyles.mono11, color = colors.textSecondary)
                        }
                        Text(
                            text = t.pnl?.let { TracerFormatters.formatSignedCurrency(it, currencySymbol, hideBalances) } ?: "OPEN",
                            style = TracerTextStyles.mono13,
                            color = if ((t.pnl ?: 0.0) >= 0) colors.profit else colors.loss,
                        )
                    }
                }
                importPreview.problems.take(2).forEach { p ->
                    Text(p, fontSize = 12.sp, color = colors.warning)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onClearPreview,
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Discard") }
                    Button(
                        onClick = {
                            val count = onConfirmImport()
                            pastedText = ""
                            statusBanner = "Committed $count trades to journal."
                        },
                        enabled = importPreview.allParsedTrades.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("hub_confirm_import_button"),
                    ) { Text("Commit (${importPreview.allParsedTrades.size})", fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        Spacer(Modifier.height(48.dp))
    }
}
