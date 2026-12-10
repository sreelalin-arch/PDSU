package com.personal.digitalvault.analysis

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.personal.digitalvault.util.decodeSampled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile
import kotlin.coroutines.resume

/** Reads text from a file on the phone. Everything here runs offline. */
object TextExtractor {
    private const val MAX_CHARS = 20_000
    private const val MAX_PDF_PAGES = 3

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extract(file: File, ext: String): String = withContext(Dispatchers.Default) {
        try {
            val text = when (ext) {
                "jpg", "jpeg", "png" -> decodeSampled(file, 2000)?.let { ocr(it) }.orEmpty()
                "pdf" -> pdfText(file)
                "docx" -> zipText(file, "word/document.xml")
                "xlsx" -> zipText(file, "xl/sharedStrings.xml")
                else -> ""
            }
            text.take(MAX_CHARS)
        } catch (e: Exception) {
            ""
        }
    }

    private suspend fun ocr(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { cont.resume(it.text) }
            .addOnFailureListener { cont.resume("") }
    }

    private suspend fun pdfText(file: File): String {
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val builder = StringBuilder()
        try {
            val renderer = PdfRenderer(pfd)
            try {
                val pages = minOf(renderer.pageCount, MAX_PDF_PAGES)
                for (i in 0 until pages) {
                    val page = renderer.openPage(i)
                    val bmp: Bitmap
                    try {
                        val w = 1600
                        val h = (w.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                        bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    } finally {
                        page.close()
                    }
                    builder.append(ocr(bmp)).append('\n')
                    bmp.recycle()
                }
            } finally {
                renderer.close()
            }
        } finally {
            pfd.close()
        }
        return builder.toString()
    }

    private fun zipText(file: File, entryName: String): String =
        ZipFile(file).use { zip ->
            val entry = zip.getEntry(entryName) ?: return ""
            val xml = zip.getInputStream(entry).bufferedReader().readText()
            xml.replace(Regex("</(?:w:p|si|row)>"), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
        }
}
