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
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import java.util.zip.ZipFile
import java.util.zip.CRC32
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

internal data class ImportedReadingText(val text: String, val description: String)
internal class DocumentImportFailure(message: String): Exception(message)

internal val readingDocumentMimeTypes = arrayOf("text/plain", "text/markdown", "application/pdf",
    "application/epub+zip", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
private const val PDF_MAX_BYTES = 16 * 1024 * 1024
private const val PDF_MAX_PAGES = 12

internal enum class OcrScript(val label: String) {
    LATIN("Latin"), CHINESE("Chinese"), DEVANAGARI("Devanagari"), JAPANESE("Japanese"), KOREAN("Korean")
}

internal fun localTextRecognizer(script: OcrScript): TextRecognizer = when (script) {
    OcrScript.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    OcrScript.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    OcrScript.DEVANAGARI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    OcrScript.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    OcrScript.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
}

/** Read a granted document locally. PDF layout is not retained; Android uses the selected bundled OCR model. */
internal fun importReadingText(context: Context, uri: Uri, name: String, script: OcrScript = OcrScript.LATIN): ImportedReadingText {
    val resolver = context.contentResolver
    val mime=resolver.getType(uri)
    val declaredPdf = mime == "application/pdf" || name.endsWith(".pdf",true)
    val docx = mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" || name.endsWith(".docx",true)
    val epub = mime == "application/epub+zip" || name.endsWith(".epub",true)
    if (listOf(declaredPdf,docx,epub).count { it } > 1) throw DocumentImportFailure("The document type is ambiguous.")
    val bytes = resolver.openInputStream(uri)?.use { source ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var limit = if (declaredPdf || docx || epub) PDF_MAX_BYTES else MANUSCRIPT_BYTE_LIMIT
        var first = true
        while (true) {
            val n = source.read(buffer)
            if (n < 0) break
            if (first && n > 0) {
                first = false
                if (n >= 5 && String(buffer,0,5,Charsets.US_ASCII) == "%PDF-") limit = PDF_MAX_BYTES
            }
            if (output.size() + n > limit) throw DocumentImportFailure(
                if (limit == PDF_MAX_BYTES) "Choose a document no larger than 16 MiB." else "Choose a text file no larger than 256 KiB.")
            output.write(buffer,0,n)
        }
        output.toByteArray()
    } ?: throw DocumentImportFailure("This file is unavailable.")
    val pdf = bytes.size >= 5 && String(bytes,0,5,Charsets.US_ASCII) == "%PDF-"
    if (declaredPdf && !pdf) throw DocumentImportFailure("This file is not a readable PDF.")
    val imported = if (docx || epub) extractPackage(context,bytes,epub) else if (pdf) extractPdf(context,bytes,script) else {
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

private fun extractPdf(context:Context, bytes:ByteArray, script:OcrScript):ImportedReadingText {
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
            val recognizer = localTextRecognizer(script)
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
                if (readable == 0) throw DocumentImportFailure("No readable ${script.label} text was recognised in this PDF.")
                return ImportedReadingText(pages.joinToString("\n\n"),
                    "PDF · ${script.label} OCR · $readable of ${pdf.pageCount} pages with recognised text · review for errors")
            } finally { recognizer.close() }
        }
    } finally { file.delete() }
}


/** Read only named package members. Never extract a ZIP tree or follow package links. */
private class ReadingPackage(private val zip:ZipFile) {
    private val entries = linkedMapOf<String,java.util.zip.ZipEntry>()
    private var expanded=0L
    init {
        val items=zip.entries()
        var count=0
        while(items.hasMoreElements()) {
            val entry=items.nextElement()
            require(++count <= 4096)
            require(entry.name.length <= 2048 && entries.put(entry.name,entry)==null)
        }
    }
    fun has(path:String)=entries.containsKey(path)
    fun read(path:String,limit:Int=4*1024*1024):ByteArray {
        val entry=entries[path] ?: error("Missing package member")
        require(!entry.isDirectory && entry.size in 0L..limit.toLong())
        val result=zip.getInputStream(entry).use { input ->
            val out=java.io.ByteArrayOutputStream()
            val buffer=ByteArray(8192)
            while(true) {
                val n=input.read(buffer)
                if(n<0) break
                require(out.size()+n <= limit && expanded+n <= 16L*1024*1024)
                expanded+=n
                out.write(buffer,0,n)
            }
            out.toByteArray()
        }
        require(result.size.toLong()==entry.size && CRC32().apply{update(result)}.value==entry.crc)
        return result
    }
}
private fun safePackagePath(base:String,href:String):String {
    val encoded=href.substringBefore('#')
    require(encoded.isNotBlank() && '?' !in encoded && ':' !in encoded && !encoded.startsWith('/'))
    val path=java.net.URI(encoded.replace(" ","%20")).path ?: error("Invalid path")
    require(!path.startsWith('/') && '\\' !in path && '\u0000' !in path && ':' !in path)
    val parts=base.substringBeforeLast('/',"").split('/').filter{it.isNotEmpty()}.toMutableList()
    for(part in path.split('/')) when(part) {
        "", "." -> Unit
        ".." -> { require(parts.isNotEmpty());parts.removeAt(parts.lastIndex) }
        else -> parts.add(part)
    }
    require(parts.isNotEmpty())
    return parts.joinToString("/").also{require(it.length<=2048)}
}
private fun packageXml(bytes:ByteArray):String {
    val encoding=when {
        bytes.size>=2 && bytes[0]==0xff.toByte() && bytes[1]==0xfe.toByte() -> Charsets.UTF_16LE
        bytes.size>=2 && bytes[0]==0xfe.toByte() && bytes[1]==0xff.toByte() -> Charsets.UTF_16BE
        else -> Charsets.UTF_8
    }
    val text=encoding.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        .replace(Regex("<!DOCTYPE\\s+html\\s*>",RegexOption.IGNORE_CASE),"")
    require('\u0000' !in text && !text.contains("<!DOCTYPE",true) && !text.contains("<!ENTITY",true))
    return text
}
private fun parsePackageXml(bytes:ByteArray,start:(XmlPullParser)->Unit,end:(XmlPullParser)->Unit,text:(String)->Unit={}) {
    val reader=XmlPullParserFactory.newInstance().apply{isNamespaceAware=true}.newPullParser()
    reader.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false)
    reader.setInput(StringReader(packageXml(bytes)))
    var event=reader.eventType
    while(event!=XmlPullParser.END_DOCUMENT) {
        require(reader.depth<=128)
        when(event) {
            XmlPullParser.START_TAG -> start(reader)
            XmlPullParser.END_TAG -> end(reader)
            XmlPullParser.TEXT -> text(reader.text.orEmpty())
        }
        event=reader.next()
    }
}
private class PackageText {
    private val output=StringBuilder()
    private var bytes=0
    fun append(text:String) {
        bytes+=text.toByteArray(Charsets.UTF_8).size
        require(bytes<=MANUSCRIPT_BYTE_LIMIT)
        output.append(text)
    }
    fun paragraph(){ if(output.isNotEmpty() && output.last()!='\n') append("\n") }
    fun value()=output.toString().trim()
}
private val wordNamespaces=setOf("http://schemas.openxmlformats.org/wordprocessingml/2006/main","http://purl.oclc.org/ooxml/wordprocessingml/main")
private fun readWordDocument(packageFile:ReadingPackage):String {
    require(packageFile.has("[Content_Types].xml") && packageFile.has("word/document.xml"))
    val output=PackageText()
    var body=0
    var capture=0
    var skipped=0
    parsePackageXml(packageFile.read("word/document.xml"),start={p->
        if(p.namespace in wordNamespaces) {
            if(p.name=="body") body=p.depth
            else if(body>0) {
                if(skipped==0 && p.name in setOf("del","moveFrom","instrText","drawing","pict","object")) skipped=p.depth
                if(skipped==0) when(p.name) {
                    "t" -> capture=p.depth
                    "tab" -> output.append("\t")
                    "br","cr" -> output.append("\n")
                }
            }
        }
    },end={p->
        if(capture==p.depth) capture=0
        if(skipped==p.depth) skipped=0
        if(body>0 && skipped==0 && p.namespace in wordNamespaces && p.name=="p") output.paragraph()
        if(body==p.depth) body=0
    },text={value->if(body>0 && skipped==0 && capture>0) output.append(value)})
    return output.value()
}
private fun readEpubDocument(packageFile:ReadingPackage):String {
    require(String(packageFile.read("mimetype",128),Charsets.US_ASCII).trim()=="application/epub+zip")
    if(packageFile.has("META-INF/encryption.xml")) throw DocumentImportFailure("EPUB files with encrypted or obfuscated resources are not supported.")
    var root:String?=null
    parsePackageXml(packageFile.read("META-INF/container.xml"),start={p->
        if(p.name=="rootfile" && root==null && p.getAttributeValue(null,"media-type")=="application/oebps-package+xml")
            root=p.getAttributeValue(null,"full-path")
    },end={})
    val opf=safePackagePath("",root ?: error("No EPUB package document"))
    val manifest=linkedMapOf<String,Pair<String,String>>()
    val spine=mutableListOf<String>()
    var manifestDepth=0
    var spineDepth=0
    parsePackageXml(packageFile.read(opf),start={p->
        if(p.name=="manifest") manifestDepth=p.depth
        if(p.name=="spine") spineDepth=p.depth
        if(manifestDepth>0 && p.name=="item") {
            val id=p.getAttributeValue(null,"id") ?: error("Missing item identity")
            val href=p.getAttributeValue(null,"href") ?: error("Missing item path")
            val type=p.getAttributeValue(null,"media-type").orEmpty()
            require(manifest.size<4096 && manifest.put(id,href to type)==null)
        }
        if(spineDepth>0 && p.name=="itemref" && p.getAttributeValue(null,"linear")!="no") {
            require(spine.size<128)
            spine.add(p.getAttributeValue(null,"idref") ?: error("Missing spine identity"))
        }
    },end={p->
        if(manifestDepth==p.depth) manifestDepth=0
        if(spineDepth==p.depth) spineDepth=0
    })
    require(spine.isNotEmpty())
    val output=PackageText()
    val blocks=setOf("p","div","section","article","li","blockquote","h1","h2","h3","h4","h5","h6","tr","pre","dt","dd")
    for(id in spine) {
        val item=manifest[id] ?: error("Missing EPUB spine member")
        require(item.second=="application/xhtml+xml" || item.second=="text/html")
        var body=0
        var skip=0
        parsePackageXml(packageFile.read(safePackagePath(opf,item.first)),start={p->
            val tag=p.name.lowercase(java.util.Locale.ROOT)
            if(tag=="body" && body==0) body=p.depth
            else if(body>0 && skip==0) {
                if(tag in setOf("script","style","svg","math","audio","video","iframe","object")) skip=p.depth
                else if(tag=="br" || tag in blocks) output.paragraph()
            }
        },end={p->
            if(skip==p.depth) skip=0
            if(body>0 && skip==0 && p.name.lowercase(java.util.Locale.ROOT) in blocks) output.paragraph()
            if(body==p.depth) body=0
        },text={value->if(body>0 && skip==0) output.append(value)})
        output.paragraph()
    }
    return output.value()
}
private fun extractPackage(context:Context,bytes:ByteArray,epub:Boolean):ImportedReadingText {
    val file=File.createTempFile("lexora-package-",".zip",context.cacheDir)
    try {
        file.writeBytes(bytes)
        return ZipFile(file).use { zip ->
            file.delete()
            val reader=ReadingPackage(zip)
            val text=if(epub) readEpubDocument(reader) else readWordDocument(reader)
            ImportedReadingText(text,if(epub) "EPUB · linear spine text · review reading order" else "DOCX · main document text · formatting and revisions omitted")
        }
    } catch(error:DocumentImportFailure) { throw error }
    catch(_:Exception) { throw DocumentImportFailure("This document is damaged, protected, too large, or uses unsupported package content. No reading copy was created.") }
    finally { file.delete() }
}
