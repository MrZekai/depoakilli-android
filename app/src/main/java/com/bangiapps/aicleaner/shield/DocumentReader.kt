package com.bangiapps.aicleaner.shield

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * Reads the text of a picture, the first page of a PDF, or a text or office
 * file, on this phone only. The text lives in memory until it is classified.
 * The reading model is part of the app, so it works in the first scan and
 * without a connection. Should it fail to start, [modelMissing] is set and
 * nothing is treated as read.
 */
class DocumentReader : AutoCloseable {
    private val recognizer: TextRecognizer by lazy {
        used = true
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private var used = false
    private var failures = 0

    /** The model could not run several times in a row: stop, and try again on a later run. */
    val modelMissing: Boolean get() = failures >= MAX_FAILURES

    /** Null when this run should not count (the model did not run); the file is read again later. */
    fun read(file: File, mimeType: String): ShieldAnswer? {
        DocumentRules.fromName(file.name)?.let { return ShieldAnswer(ShieldVerdict.DOCUMENT, it) }
        return try {
            when (ShieldRules.readWay(file.name, mimeType)) {
                ReadWay.PICTURE -> picture(file)
                ReadWay.PDF -> pdf(file)
                ReadWay.OFFICE -> answer(officeText(file))
                ReadWay.TEXT -> answer(file.inputStream().use { String(it.readNBytesCompat(MAX_TEXT_BYTES), Charsets.UTF_8) })
                ReadWay.NONE -> UNREADABLE
            }
        } catch (_: ModelNotReady) {
            null
        } catch (_: SecurityException) {
            // PdfRenderer: the PDF asks for a password. People lock papers, not memes.
            ShieldAnswer(ShieldVerdict.DOCUMENT, DocumentKind.LOCKED)
        } catch (_: Exception) {
            UNREADABLE
        } catch (_: OutOfMemoryError) {
            UNREADABLE
        }
    }

    private fun answer(text: String): ShieldAnswer {
        val kind = DocumentRules.classify(text) ?: return ShieldAnswer(ShieldVerdict.CLEAR)
        return ShieldAnswer(ShieldVerdict.DOCUMENT, kind)
    }

    private fun picture(file: File): ShieldAnswer {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val longSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (longSide <= 0) return UNREADABLE
        var sample = 1
        while (longSide / (sample * 2) >= MIN_LONG_SIDE) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return UNREADABLE
        return try {
            answer(recognize(bitmap))
        } finally {
            bitmap.recycle()
        }
    }

    private fun pdf(file: File): ShieldAnswer {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount == 0) return UNREADABLE
                renderer.openPage(0).use { page ->
                    val scale = PDF_LONG_SIDE.toFloat() / maxOf(page.width, page.height).coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(
                        (page.width * scale).toInt().coerceAtLeast(1),
                        (page.height * scale).toInt().coerceAtLeast(1),
                        Bitmap.Config.ARGB_8888,
                    )
                    return try {
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        answer(recognize(bitmap))
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
        }
    }

    private fun recognize(bitmap: Bitmap): String = try {
        // The model reads pictures of at least 32 x 32.
        if (bitmap.width < 32 || bitmap.height < 32) {
            ""
        } else {
            Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)), READ_SECONDS, TimeUnit.SECONDS).text.also { failures = 0 }
        }
    } catch (error: Exception) {
        failures++
        throw ModelNotReady(error)
    }

    /** The words of a docx, xlsx, pptx or OpenDocument file, without its formatting. */
    private fun officeText(file: File): String {
        val text = StringBuilder()
        ZipInputStream(file.inputStream().buffered()).use { zip ->
            while (text.length < MAX_TEXT_BYTES) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                val wanted = name == "word/document.xml" || name == "xl/sharedStrings.xml" || name == "content.xml" ||
                    (name.startsWith("ppt/slides/slide") && name.endsWith(".xml"))
                if (wanted) text.append(String(zip.readNBytesCompat(MAX_XML_BYTES), Charsets.UTF_8).replace(TAG, " ")).append(' ')
            }
        }
        require(text.isNotEmpty())
        return text.toString()
    }

    override fun close() {
        if (used) runCatching { recognizer.close() }
    }

    private class ModelNotReady(cause: Exception) : Exception(cause)

    private companion object {
        val UNREADABLE = ShieldAnswer(ShieldVerdict.UNREADABLE)
        val TAG = Regex("<[^>]*>")
        const val MIN_LONG_SIDE = 1_400
        const val PDF_LONG_SIDE = 1_600
        const val MAX_TEXT_BYTES = 200_000
        const val MAX_XML_BYTES = 1_500_000
        const val READ_SECONDS = 20L
        const val MAX_FAILURES = 3
    }
}

/** InputStream.readNBytes needs API 33. */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
