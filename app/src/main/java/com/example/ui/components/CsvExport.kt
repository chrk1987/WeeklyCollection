package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

/** Saves a CSV to a user-chosen location (e.g. Downloads) or shares it via the share sheet. */
class CsvExporter internal constructor(
    private val context: Context,
    private val onNotify: (String) -> Unit,
    private val startSave: (fileName: String, csv: String) -> Unit
) {
    fun download(fileName: String, csv: String) = startSave(fileName, csv)

    fun share(fileName: String, csv: String) {
        runCatching {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, fileName).apply { writeText(csv, Charsets.UTF_8) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName.removeSuffix(".csv"))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "Share sheet"))
        }.onFailure { onNotify("Could not share file") }
    }
}

@Composable
fun rememberCsvExporter(onNotify: (String) -> Unit): CsvExporter {
    val context = LocalContext.current
    var pendingCsv by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingCsv
        pendingCsv = null
        if (uri != null && csv != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                    ?: error("No output stream")
            }.onSuccess { onNotify("Sheet saved") }
                .onFailure { onNotify("Could not save sheet") }
        }
    }
    return remember(context, launcher) {
        CsvExporter(context, onNotify) { fileName, csv ->
            pendingCsv = csv
            launcher.launch(fileName)
        }
    }
}

/** File-name-safe text, e.g. "Ravi K" -> "Ravi_K". */
fun safeFileName(text: String): String =
    text.trim().replace(Regex("[^A-Za-z0-9\\u0900-\\u0DFF]+"), "_").trim('_').ifBlank { "customer" }
