package com.example.domain

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.TradeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object InstantPdfHelper {

    suspend fun generateAndSharePdf(
        context: Context,
        traderName: String,
        periodLabel: String,
        stats: ComputedStats,
        trades: List<TradeEntity>,
        includeBalances: Boolean,
        note: String,
        capitalBase: Double,
        currencySymbol: String,
        onProgress: (String) -> Unit = {},
    ): Result<File> = runCatching {
        val outFile = withContext(Dispatchers.IO) {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            // Clean previous temp tear sheets
            exportDir.listFiles()?.forEach { f ->
                if (f.name.startsWith("tracer_tear_sheet_") && System.currentTimeMillis() - f.lastModified() > 600_000L) {
                    f.delete()
                }
            }
            val file = File(exportDir, "tracer_tear_sheet_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { fos ->
                ExportEngine.writeMonthlyPdfReport(
                    outputStream = fos,
                    traderName = traderName,
                    periodLabel = periodLabel,
                    stats = stats,
                    trades = trades,
                    includeBalances = includeBalances,
                    note = note,
                    capitalBase = capitalBase,
                    currencySymbol = currencySymbol,
                    onProgress = onProgress,
                )
            }
            file
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Tracer Institutional Tear-Sheet ($periodLabel)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share or open PDF tear-sheet").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        outFile
    }
}
