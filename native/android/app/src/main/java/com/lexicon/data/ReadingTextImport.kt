package com.lexicon.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

internal data class ImportedReadingText(val text: String, val description: String)
internal class DocumentImportFailure(message: String): Exception(message)

internal val readingDocumentMimeTypes = arrayOf("text/plain", "text/markdown", "application/pdf")
private const val PDF_MAX_BYTES = 16 * 1024 * 1024
private const val PDF_MAX_PAGES = 12

/** Read a granted document locally. PDF layout is not retained; Android uses bundled Latin OCR. */
internal fun importReadingText(context: Context, uri: Uri, name: String): ImportedReadingText {
    val resolver = context.contentResolver
    val declaredPdf = resolver.getType(uri) == "application/pdf" || name.endsWith(".pdf",true)
    val bytes = resolver.openInputStream(uri)?.use { source ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var limit = if (declaredPdf) PDF_MAX_BYTES else MANUSCRIPT_BYTE_LIMIT
        var first = true
        while (true) {
            val n = source.read(buffer)
            if (n < 0) break
            if (first && n > 0) {
                first = false
                if (n >= 5 && String(buffer,0,5,Charsets.US_ASCII) == "%PDF-") limit = PDF_MAX_BYTES
            }
            if (output.size() + n > limit) throw DocumentImportFailure(
                if (limit == PDF_MAX_BYTES) "Choose a PDF no larger than 16 MiB." else "Choose a text file no larger than 256 KiB.")
            output.write(buffer,0,n)
        }
        output.toByteArray()
    } ?: throw DocumentImportFailure("This file is unavailable.")
    val pdf = bytes.size >= 5 && String(bytes,0,5,Charsets.US_ASCII) == "%PDF-"
    if (declaredPdf && !pdf) throw DocumentImportFailure("This file is not a readable PDF.")
    val imported = if (pdf) extractPdf(context,bytes) else {
        val utf16le = bytes.size >= 2 && bytes[0] == 0xff.toByte() && bytes[1] == 0xfe.toByte()
        val utf16be = bytes.size >= 2 && bytes[0] == 0xfe.toByte() && bytes[1] == 0xff.toByte()
        val charset = if (utf16le) Charsets.UTF_16LE else if (utf16be) Charsets.UTF_16BE else Charsets.UTF_8
        val text = try {
            charset.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        } catch (_: Exception) { throw DocumentImportFailure("Choose UTF-8 text or UTF-16 text with a byte-order mark.") }
        ImportedReadingText(text, if (name.endsWith(".md",true) || resolver.getType(uri) == "text/markdown")
            "Markdown source text" else if (utf16le || utf16be) "UTF-16 text converted to UTF-8" else "UTF-8 text")
    }
    if (imported.text.isBlank() || '\u0000' in imported.text) throw DocumentImportFailure("No readable text was found.")
    if (imported.text.toByteArray(Charsets.UTF_8).size > MANUSCRIPT_BYTE_LIMIT)
        throw DocumentImportFailure("The extracted reading text exceeds 256 KiB. Choose a shorter document.")
    return imported
}

private fun extractPdf(context:Context, bytes:ByteArray):ImportedReadingText {
    val file = File.createTempFile("lexora-pdf-", ".pdf", context.cacheDir)
    try {
        file.writeBytes(bytes)
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        // The open descriptor remains valid after unlinking; avoid retaining a crash-time PDF copy.
        file.delete()
        val renderer = try { PdfRenderer(descriptor) } catch (error:Exception) {
            runCatching { descriptor.close() }
            throw DocumentImportFailure("The PDF could not be opened. Password-protected and damaged PDFs are not supported.")
        }
        renderer.use { pdf ->
            if (pdf.pageCount !in 1..PDF_MAX_PAGES) throw DocumentImportFailure("Choose a PDF of 1–12 pages.")
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                val pages = ArrayList<String>()
                var readable = 0
                var totalBytes = 0
                for (index in 0 until pdf.pageCount) {
                    val text = pdf.openPage(index).use { page ->
                        val scale = 2048f / maxOf(page.width,page.height).coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap((page.width*scale).roundToInt().coerceAtLeast(1),
                            (page.height*scale).roundToInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888)
                        var submitted = false
                        try {
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val task = recognizer.process(InputImage.fromBitmap(bitmap,0))
                            submitted = true
                            task.addOnCompleteListener { bitmap.recycle() }
                            Tasks.await(task,45,TimeUnit.SECONDS).text
                        } finally { if (!submitted) bitmap.recycle() }
                    }
                    if (text.isNotBlank()) readable++
                    totalBytes += text.toByteArray(Charsets.UTF_8).size + 2
                    if (totalBytes > MANUSCRIPT_BYTE_LIMIT) throw DocumentImportFailure("The extracted reading text exceeds 256 KiB. Choose a shorter document.")
                    pages.add(text)
                }
                if (readable == 0) throw DocumentImportFailure("No readable Latin-script text was recognised in this PDF.")
                return ImportedReadingText(pages.joinToString("\n\n"),
                    "PDF · Latin OCR · $readable of ${pdf.pageCount} pages with recognised text · review for errors")
            } finally { recognizer.close() }
        }
    } finally { file.delete() }
}
