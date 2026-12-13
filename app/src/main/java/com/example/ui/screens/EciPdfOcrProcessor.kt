package com.example.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

object EciPdfOcrProcessor {
    suspend fun readDownloadedPdf(
        context: Context,
        downloadManager: DownloadManager,
        downloadId: Long,
        onProgress: (page: Int, totalPages: Int) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val status = downloadManager.query(DownloadManager.Query().setFilterById(downloadId))?.use { cursor ->
            if (!cursor.moveToFirst()) throw IllegalStateException("डाउनलोड रिकॉर्ड नहीं मिला")
            cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
        } ?: throw IllegalStateException("डाउनलोड की स्थिति नहीं मिल सकी")
        if (status != DownloadManager.STATUS_SUCCESSFUL) throw IllegalStateException("PDF डाउनलोड पूरी नहीं हुई")

        val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val devanagari = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        try {
            downloadManager.openDownloadedFile(downloadId).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val total = renderer.pageCount
                    if (total <= 0) throw IllegalStateException("PDF में कोई पेज नहीं मिला")
                    val output = StringBuilder()
                    for (index in 0 until total) {
                        renderer.openPage(index).use { page ->
                            val width = 1600
                            val height = (width.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val image = InputImage.fromBitmap(bitmap, 0)
                                val english = runCatching { latin.process(image).awaitResult().text }.getOrDefault("")
                                val hindi = runCatching { devanagari.process(image).awaitResult().text }.getOrDefault("")
                                output.append("\n\n========== पेज ").append(index + 1).append(" / ").append(total).append(" ==========\n")
                                if (english.isNotBlank()) output.append("\n[English / Numbers]\n").append(english.trim()).append('\n')
                                if (hindi.isNotBlank()) output.append("\n[हिंदी]\n").append(hindi.trim()).append('\n')
                            } finally {
                                bitmap.recycle()
                            }
                        }
                        withContext(Dispatchers.Main) { onProgress(index + 1, total) }
                    }
                    output.toString().trim().ifBlank {
                        throw IllegalStateException("PDF से पढ़ने योग्य टेक्स्ट नहीं मिला")
                    }
                }
            }
        } finally {
            latin.close()
            devanagari.close()
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { value ->
                if (continuation.isActive) continuation.resumeWith(Result.success(value))
            }
            addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWith(Result.failure(error))
            }
            addOnCanceledListener {
                if (continuation.isActive) continuation.cancel()
            }
        }
}
