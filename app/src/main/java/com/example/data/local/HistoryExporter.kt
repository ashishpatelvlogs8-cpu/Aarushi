package com.example.data.local

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class HistoryExportFormat(
    val extension: String,
    val mimeType: String,
) {
    JSON("json", "application/json"),
    TEXT("txt", "text/plain"),
}

object HistoryExporter {

    fun formatAsJson(
        messages: List<ChatMessageEntity>,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): String {
        val chronological = messages.sortedWith(compareBy<ChatMessageEntity> { it.timestamp }.thenBy { it.id })
        val entriesArray = JSONArray()
        chronological.forEach { msg ->
            val obj = JSONObject().apply {
                put("id", msg.id)
                put("role", msg.role.name)
                put("source", msg.source.name)
                put("actionTag", msg.actionTag ?: JSONObject.NULL)
                put("timestamp", msg.timestamp)
                put("timestampIso", formatIsoUtc(msg.timestamp))
                if (msg.responseTimeMs != null) {
                    put("responseTimeMs", msg.responseTimeMs)
                }
                put("text", msg.text)
            }
            entriesArray.put(obj)
        }

        val root = JSONObject().apply {
            put("app", "Arushi")
            put("exportedAt", exportedAtMs)
            put("exportedAtIso", formatIsoUtc(exportedAtMs))
            put("entryCount", chronological.size)
            put("entries", entriesArray)
        }
        return root.toString(2)
    }

    fun formatAsPlainText(
        messages: List<ChatMessageEntity>,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): String {
        val chronological = messages.sortedWith(compareBy<ChatMessageEntity> { it.timestamp }.thenBy { it.id })
        val localFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        return buildString {
            appendLine("=== Arushi Conversation History ===")
            appendLine("Exported: ${localFormatter.format(Date(exportedAtMs))}")
            appendLine("Total Entries: ${chronological.size}")
            appendLine("===================================")
            appendLine()
            chronological.forEach { msg ->
                val who = if (msg.role == MessageRole.USER) "YOU" else "ARUSHI"
                val tag = msg.actionTag?.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
                val time = localFormatter.format(Date(msg.timestamp))
                appendLine("[$time] $who$tag:")
                appendLine(msg.text)
                appendLine()
            }
        }
    }

    fun writeExportFile(
        context: Context,
        messages: List<ChatMessageEntity>,
        format: HistoryExportFormat,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply {
            if (!exists()) mkdirs()
        }
        // Clean previous temporary exports so cache remains tidy
        exportDir.listFiles()?.forEach { oldFile ->
            if (oldFile.isFile) oldFile.delete()
        }

        val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(exportedAtMs))
        val targetFile = File(exportDir, "arushi_history_${fileStamp}.${format.extension}")
        val payload = when (format) {
            HistoryExportFormat.JSON -> formatAsJson(messages, exportedAtMs)
            HistoryExportFormat.TEXT -> formatAsPlainText(messages, exportedAtMs)
        }
        targetFile.writeText(payload, Charsets.UTF_8)
        return targetFile
    }

    suspend fun exportAndShare(
        context: Context,
        messages: List<ChatMessageEntity>,
        format: HistoryExportFormat,
    ): Result<Unit> = runCatching {
        val file = withContext(Dispatchers.IO) {
            writeExportFile(context, messages, format)
        }
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.export_share_subject))
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(
            shareIntent,
            context.getString(R.string.export_share_chooser_title),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun formatIsoUtc(timestampMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(timestampMs))
    }
}
