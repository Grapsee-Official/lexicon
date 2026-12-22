package com.lexicon.ui.screens

import com.lexicon.data.OcrScript

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.collectAsState
import com.lexicon.data.StudioLanguage
import com.lexicon.data.LexiconData
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import android.provider.OpenableColumns
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.sp
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.ui.theme.DisplayFontFamily
import com.lexicon.ui.theme.LongFontFamily
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.TranslationManuscript
import com.lexicon.data.manuscriptSections
import com.lexicon.data.importReadingText
import com.lexicon.data.readingDocumentMimeTypes
import com.lexicon.data.DocumentImportFailure

/** Deliberately bounded, optional local language identification; a hypothesis never changes metadata automatically. */
internal suspend fun readingLanguageHypotheses(text:String):List<Pair<String,Float>> {
    val sample=text.take(4000).let { if(it.lastOrNull()?.isHighSurrogate()==true) it.dropLast(1) else it }
    if(sample.count { it.isLetter() } < 40) return emptyList()
    val client=LanguageIdentification.getClient(LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.20f).build())
    return try {
        withTimeoutOrNull(10000L) {
            suspendCancellableCoroutine<List<Pair<String,Float>>> { continuation ->
                client.identifyPossibleLanguages(sample)
                    .addOnSuccessListener { rows ->
                        val values=rows.filter { it.languageTag != "und" && it.confidence >= 0.20f }
                            .sortedByDescending { it.confidence }.take(3).map { it.languageTag to it.confidence }
                        if(continuation.isActive) continuation.resume(values)
                    }
                    .addOnFailureListener { if(continuation.isActive) continuation.resume(emptyList()) }
                    .addOnCanceledListener { if(continuation.isActive) continuation.resume(emptyList()) }
            }
        }.orEmpty()
    } finally { client.close() }
}

private data class ReadingHighlight(val id:String,val section:Int,val start:Int,val end:Int,val quote:String,val note:String = "") {
    fun matches(text:String):Boolean = start >= 0 && end > start && end <= text.length && text.substring(start,end) == quote
}
private fun readHighlights(store:android.content.SharedPreferences,id:String):List<ReadingHighlight> = runCatching {
    val json = org.json.JSONArray(store.getString(id + ":highlights","[]"))
    (0 until minOf(json.length(),200)).mapNotNull { n ->
        json.optJSONObject(n)?.let { ReadingHighlight(it.getString("id"),it.getInt("section"),it.getInt("start"),it.getInt("end"),it.getString("quote"),it.optString("note")) }
    }
}.getOrElse { emptyList() }
private fun writeHighlights(store:android.content.SharedPreferences,id:String,items:List<ReadingHighlight>):Boolean {
    val json = org.json.JSONArray()
    items.forEach { mark -> json.put(org.json.JSONObject().put("id",mark.id).put("section",mark.section).put("start",mark.start)
        .put("end",mark.end).put("quote",mark.quote).put("note",mark.note)) }
    return store.edit().putString(id + ":highlights",json.toString()).commit()
}

/** Serialize shelf changes so parallel file pickers cannot exceed capacity or lose metadata. */
@Synchronized
private fun keepReadingCopy(context: android.content.Context, text: String, title: String,
                            author: String, language: String, manuscriptId: String? = null, sourceDescription: String = ""): String {
    require(text.isNotBlank() && '\u0000' !in text)
    val bytes = text.toByteArray(Charsets.UTF_8)
    require(bytes.size <= 262144)
    val store = context.getSharedPreferences("reader_library", android.content.Context.MODE_PRIVATE)
    val root = java.io.File(context.filesDir, "reading_library")
    val ids = store.getStringSet("books", emptySet()).orEmpty().toSet()
    if (manuscriptId != null) {
        val existing = ids.firstOrNull { key ->
            java.io.File(root, key).isFile &&
                (store.getString(key + ":manuscript", null) == manuscriptId || manuscriptId == "library-" + key)
        }
        if (existing != null) return existing
    }
    require(ids.size < 100)
    val key = java.util.UUID.randomUUID().toString()
    require(root.isDirectory || root.mkdirs())
    val file = android.util.AtomicFile(java.io.File(root, key))
    val output = file.startWrite()
    try { output.write(bytes); file.finishWrite(output) }
    catch (issue: Exception) { file.failWrite(output); throw issue }
    val edit = store.edit().putStringSet("books", ids + key)
        .putString(key + ":title", title.trim().ifBlank { "Imported text" })
        .putString(key + ":author", author).putString(key + ":language", language)
        .putString(key + ":format",sourceDescription)
        .putLong(key + ":imported", System.currentTimeMillis())
    if (manuscriptId != null) edit.putString(key + ":manuscript", manuscriptId)
    if (!edit.commit()) {
        file.delete()
        throw java.io.IOException("Library metadata unavailable")
    }
    return key
}

@Composable
internal fun ReadingLibraryForm(vm: LexiconViewModel, route: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val store = remember(context) { context.getSharedPreferences("reader_library", android.content.Context.MODE_PRIVATE) }
    val root = remember(context) { java.io.File(context.filesDir, "reading_library") }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var index by rememberSaveable(route.key) { mutableStateOf(store.getInt(route.key + ":page", 0)) }
    var largeType by remember { mutableStateOf(store.getBoolean("largeType", false)) }
    val openLineSpacing = store.getBoolean("openLineSpacing", false)
    val readerFont = store.getString("readerFont","Literary serif") ?: "Literary serif"
    val readerWidth = store.getString("readerWidth","Comfortable") ?: "Comfortable"
    val readerTheme = store.getString("readerTheme","App appearance") ?: "App appearance"
    val showLanguage = store.getBoolean("showLanguage",true)
    val readerInk = when(readerTheme) { "Daylight" -> Color(0xFF31462F); "Moonlight" -> Color(0xFFF3EBDD); else -> ink }
    val readerPaper = when(readerTheme) { "Daylight" -> Color(0xFFF3EBDD); "Moonlight" -> Color(0xFF1A1F28); else -> Color.Transparent }
    var confirmRemoval by remember { mutableStateOf(false) }
    var shelfQuery by rememberSaveable { mutableStateOf("") }
    var shelfFilter by rememberSaveable { mutableStateOf("All books") }
    var shelfLanguage by rememberSaveable { mutableStateOf("") }
    val incoming = state.manuscripts.firstOrNull { route.index == 1 && route.shareKind == "manuscript" && it.id == route.key }
    var importTitle by rememberSaveable { mutableStateOf(incoming?.name?.take(160).orEmpty()) }
    var importAuthor by rememberSaveable { mutableStateOf("") }
    var importLanguage by rememberSaveable { mutableStateOf(incoming?.source.orEmpty()) }
    var pdfScript by rememberSaveable { mutableStateOf(OcrScript.LATIN.name) }
    var pendingImport by remember(route) { mutableStateOf<Pair<String,com.lexicon.data.ImportedReadingText>?>(null) }
    var importPreviewExpanded by remember(route) { mutableStateOf(false) }
    var identifyingLanguage by remember(route) { mutableStateOf(false) }
    var languageSuggestions by remember(route) { mutableStateOf<List<Pair<String,Float>>?>(null) }
    var editingMetadata by rememberSaveable { mutableStateOf(false) }
    var jumpQuery by rememberSaveable { mutableStateOf("") }
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) } + listOf(StudioLanguage("en","English")) +
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) }).distinctBy { it.code }.sortedBy { it.name }
    }
    var savedSections by remember(route.key) { mutableStateOf(store.getStringSet(route.key + ":marks", emptySet()).orEmpty().toSet()) }
    val id = route.key.takeIf { it.matches(Regex("[0-9a-f-]{36}")) }
    var title by remember(id) { mutableStateOf(id?.let { store.getString(it + ":title",null) }) }
    var author by remember(id) { mutableStateOf(id?.let { store.getString(it + ":author","") }.orEmpty()) }
    var bookLanguage by remember(id) { mutableStateOf(id?.let { store.getString(it + ":language","") }.orEmpty()) }
    val sections = remember(id) {
        id?.let { key ->
            runCatching { java.io.File(root, key).readText().lineSequence()
                .flatMap { it.chunked(1800).asSequence() }.filter { it.isNotBlank() }.toList() }.getOrNull()
        }.orEmpty()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || busy) return@rememberLauncherForActivityResult
        if (store.getStringSet("books",emptySet()).orEmpty().size >= 100) { message = "Your reading shelf holds 100 volumes. Remove one before importing another."; return@rememberLauncherForActivityResult }
        val requestedScript = OcrScript.valueOf(pdfScript)
        pendingImport = null
        importPreviewExpanded = false
        languageSuggestions = null
        busy = true
        message = ""
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val label = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    } ?: "Imported text"
                    label.take(160) to importReadingText(context,uri,label,requestedScript)
                }
            }
            busy = false
            imported.onSuccess { candidate ->
                pendingImport = candidate
                if (importTitle.isBlank()) importTitle = candidate.first
            }.onFailure { message = (it as? DocumentImportFailure)?.message ?: "This document could not be read. Existing books are unchanged." }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (route.index) {
            0 -> {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TranslationWorkshopArtwork(TranslationMotif.bookshelf)
                    Text("THE PERSONAL LIBRARY",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.4.sp)
                    Text("Volumes waiting to be opened",color = ink,fontFamily = DisplayFontFamily,fontSize = 26.sp)
                    ChildParagraph("Return to your own books, revisit a marked passage, or bring a new manuscript into your library.",ink)
                    Button(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,index = 1)) },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Import Book & Document") }
                    TextButton(onClick={vm.openChild(ChildPage(ChildKind.SETTINGS,index=15))}){Text("Reading Volume Backup")}
                    OutlinedTextField(shelfQuery,{ shelfQuery = it.take(160) },label = { Text("Find title or author") },singleLine = true,modifier = Modifier.fillMaxWidth())
                    StudioLanguagePicker("Shelf",shelfFilter,listOf("All books","Recently opened","Bookmarked").map { StudioLanguage(it,it) },"",ink,accent) { shelfFilter = it }
                    StudioLanguagePicker("Language",languages.firstOrNull { it.code == shelfLanguage }?.name ?: "All languages",languages,"All languages",ink,accent) { shelfLanguage = it }
                    val books = store.getStringSet("books",emptySet()).orEmpty().mapNotNull { key ->
                        if (!key.matches(Regex("[0-9a-f-]{36}"))) null
                        else store.getString(key + ":title",null)?.let { key to it }
                    }.filter { (key,name) ->
                        (name.contains(shelfQuery.trim(),true) || store.getString(key + ":author","").orEmpty().contains(shelfQuery.trim(),true)) &&
                        (shelfLanguage.isEmpty() || store.getString(key + ":language","") == shelfLanguage) &&
                        (shelfFilter != "Recently opened" || store.getLong(key + ":opened",0) > 0) &&
                        (shelfFilter != "Bookmarked" || store.getStringSet(key + ":marks",emptySet()).orEmpty().isNotEmpty())
                    }.sortedWith(compareByDescending<Pair<String,String>> { store.getLong(it.first + ":opened",0) }.thenBy { it.second.lowercase() })
                    if (books.isEmpty()) ChildParagraph("No volumes on this shelf. Import a text file or PDF, or change the filters.",ink)
                    books.forEach { (key,name) ->
                        val available = java.io.File(root,key).isFile
                        val code = store.getString(key + ":language","").orEmpty()
                        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(14.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(name,color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                            Text((languages.firstOrNull { it.code == code }?.name ?: "Language not specified") + " · " + if (available) "Local text" else "File unavailable",color = accent,fontSize = 12.sp)
                            ChildParagraph("Reading position: section " + (store.getInt(key + ":page",0)+1) + " · " + store.getStringSet(key + ":marks",emptySet()).orEmpty().size + " bookmarks",ink)
                            Button(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,key,2)) },modifier = Modifier.fillMaxWidth()) { Text("Book Detail") }
                            OutlinedButton(enabled = available,onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,key,3)) },modifier = Modifier.fillMaxWidth()) { Text("Continue reading") }
                        }
                    }
                    if (state.manuscripts.isNotEmpty()) {
                        Text("Manuscripts on the translation desk",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                        ChildParagraph("These manuscripts are available for the current session, not permanently stored on your reading shelf.",ink)
                        state.manuscripts.forEach { doc ->
                            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = doc.id,index = 7)) },modifier = Modifier.fillMaxWidth()) { Text(doc.name) }
                        }
                    }
                    Text("Reading rooms",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                    OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,index = 5)) },modifier = Modifier.fillMaxWidth()) { Text("Parallel Reading") }
                    OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,index = 7)) },modifier = Modifier.fillMaxWidth()) { Text("Reading Preferences") }
                }
            }
            1 -> {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TranslationWorkshopArtwork(TranslationMotif.importBook)
                    Text("THE ACQUISITION SHELF",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                    Text("Bring a volume into the library",color = ink,fontFamily = DisplayFontFamily,fontSize = 25.sp)
                    if (incoming != null) {
                        ChildParagraph("Keep the imported reading text of " + incoming.name + " on your reading shelf. The text on this desk is retained exactly. Session translations, bookmarks and annotations are not transferred by this action.",ink)
                    } else if (route.shareKind == "manuscript") {
                        ChildParagraph("This session manuscript is no longer available. You can still import an original text file.",ink)
                    } else ChildParagraph("Choose UTF-8 or BOM-marked UTF-16 text, Markdown source, or a PDF. Text is limited to 256 KiB; PDFs to 16 MiB and 12 pages. The original file is not edited.",ink)
                    Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(importTitle,{ importTitle = it.take(160) },enabled = !busy,label = { Text("Title (optional, defaults to filename)") },modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(importAuthor,{ importAuthor = it.take(160) },enabled = !busy,label = { Text("Author (if known)") },modifier = Modifier.fillMaxWidth())
                        if (!busy) StudioLanguagePicker("Text language",languages.firstOrNull { it.code == importLanguage }?.name ?: "Not specified",languages,"Not specified",ink,accent) { importLanguage = it }
                        ChildParagraph("Choose the reading language yourself, or request a local language suggestion from the extracted text.",ink)
                        val sample = incoming?.text ?: pendingImport?.second?.text
                        if (sample != null) {
                            OutlinedButton(enabled = !busy && !identifyingLanguage,onClick = {
                                identifyingLanguage = true; languageSuggestions = null
                                scope.launch {
                                    try {
                                        languageSuggestions = readingLanguageHypotheses(sample)
                                    } catch (error:kotlinx.coroutines.CancellationException) { throw error }
                                    catch (_:Exception) { languageSuggestions = emptyList() }
                                    finally { identifyingLanguage = false }
                                }
                            },modifier=Modifier.fillMaxWidth()) { Text("Suggest language on this device") }
                            if (identifyingLanguage) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                            languageSuggestions?.let { suggestions ->
                                if(suggestions.isEmpty()) ChildParagraph("No reliable suggestion. Choose the language manually.",ink)
                                else {
                                    ChildParagraph("These are estimates from the first 4,000 text units. Choose one only if it matches the volume.",ink)
                                    suggestions.forEach { (code,confidence) ->
                                        val choice=languages.firstOrNull { it.code.equals(code,true) }
                                        val name=choice?.name ?: java.util.Locale.forLanguageTag(code).getDisplayLanguage(java.util.Locale.getDefault()).ifBlank { code }
                                        TextButton(enabled=choice != null,onClick={ if(choice != null) importLanguage=choice.code }) {
                                            Text(name+" · "+(confidence*100).toInt()+"% model confidence"+if(choice==null) " · Not listed" else if(importLanguage==choice.code) " · Selected" else "")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ChildParagraph("Destination: your personal reading shelf · " + store.getStringSet("books",emptySet()).orEmpty().size + " of 100 volumes",ink)
                    if (incoming != null) {
                        Button(enabled = !busy && !identifyingLanguage, onClick = {
                            val title = importTitle.trim().ifBlank { incoming.name.take(160) }
                            val author = importAuthor.trim()
                            val language = importLanguage
                            busy = true; message = ""
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching { keepReadingCopy(context, incoming.text, title, author, language, incoming.id, incoming.sourceDescription) }
                                }
                                busy = false
                                result.onSuccess { key ->
                                    vm.openChild(ChildPage(ChildKind.READING_LIBRARY, key, 2))
                                }.onFailure { message = "The manuscript could not be kept. Check shelf capacity and available storage." }
                            }
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Keep original in reading library") }
                    } else if (pendingImport == null) {
                        if (!busy) OcrScriptPicker("PDF printed script",pdfScript,ink,accent) { pdfScript = it }
                        Button(enabled = !busy && store.getStringSet("books",emptySet()).orEmpty().size < 100,onClick = {
                        runCatching { picker.launch(readingDocumentMimeTypes) }.onFailure { message = "The document picker could not open." }
                    },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Choose a document") }
                    }
                    pendingImport?.let { (filename,document) ->
                        Text("THE ACQUISITION LEAF",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                        TranslationWorkshopArtwork(TranslationMotif.sealedVolume)
                        ChildParagraph(filename + " · " + document.description,ink)
                        ChildParagraph(document.text.length.toString() + " text units · " + document.text.toByteArray(Charsets.UTF_8).size + " UTF-8 bytes",ink)
                        ChildParagraph("Review the extracted text before keeping it. You can still adjust the title, author and language above. No volume has been created yet.",ink)
                        SelectionContainer {
                            Text(if (importPreviewExpanded) document.text else document.text.take(2000).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it },
                                color = ink,fontFamily = LongFontFamily,fontSize = 17.sp)
                        }
                        if (document.text.length > 2000) TextButton(onClick = { importPreviewExpanded = !importPreviewExpanded }) {
                            Text(if (importPreviewExpanded) "Show shorter preview" else "Read the entire extracted text")
                        }
                        Button(enabled = !busy && !identifyingLanguage,onClick = {
                            val selectedTitle = importTitle.trim().ifBlank { filename }
                            val selectedAuthor = importAuthor.trim()
                            val selectedLanguage = importLanguage
                            busy = true; message = ""
                            scope.launch {
                                val saved = withContext(Dispatchers.IO) {
                                    runCatching { keepReadingCopy(context,document.text,selectedTitle,selectedAuthor,selectedLanguage,
                                        sourceDescription = document.description) }
                                }
                                busy = false
                                saved.onSuccess { key ->
                                    pendingImport = null
                                    vm.openChild(ChildPage(ChildKind.READING_LIBRARY,key,2))
                                }.onFailure { message = "The reading copy could not be saved. Your extracted text is still available to retry." }
                            }
                        },modifier = Modifier.fillMaxWidth()) { Text("Keep reviewed volume") }
                        TextButton(enabled = !busy && !identifyingLanguage,onClick = { pendingImport = null; importPreviewExpanded = false; languageSuggestions = null; message = "Import cancelled. No volume was created." }) { Text("Discard import") }
                    }
                    if (busy) { androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth()); ChildParagraph("Preparing your reading copy…",ink) }
                    if (message.isNotEmpty()) ChildParagraph(message,ink)
                    ChildParagraph("PDFs are read using the chosen local script model. Unprotected EPUB and DOCX supply extracted main text. Review the reading order and characters; original layout is not retained.",ink)
                }
            }
            else -> if (id == null || title == null || sections.isEmpty()) {
                ChildParagraph("This document could not be opened.", ink)
            } else {
                val position = index.coerceIn(sections.indices)
                androidx.compose.runtime.LaunchedEffect(id,route.index) {
                    index = store.getInt(id + ":page",0).coerceIn(sections.indices)
                    if (route.index == 3 && state.activityEnabled && !state.privateFocus) {
                        store.edit().putLong("$id:opened", System.currentTimeMillis()).putInt("$id:historyPage", index).apply()
                    } else if (!store.contains("$id:historyPage") && store.contains("$id:opened")) {
                        store.edit().putInt("$id:historyPage", index).apply()
                    }
                }
                fun move(to: Int) {
                    index = to
                    store.edit().putInt(id + ":page", to).apply {
                        if (route.index == 3 && state.activityEnabled && !state.privateFocus) putInt("$id:historyPage", to)
                    }.apply()
                }
                val volumeTitle = title ?: "Untitled volume"
                Text(volumeTitle, color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
                ChildParagraph("Section ${position + 1} of ${sections.size}", ink)
                if (route.index == 8) {
                    ManuscriptTextSearch(sections,emptyMap(),ink,accent,"Section") { selected -> move(selected); vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,3)) }
                } else if (route.index == 6) {
                    BookPassageNotes(vm, id, volumeTitle, sections, store, ink, accent, card, rule, bookLanguage)
                } else if (route.index == 2) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TranslationWorkshopArtwork(TranslationMotif.sealedVolume)
                        Text("THE VOLUME RECORD",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                        ChildParagraph(author.ifBlank { "Author not recorded" },ink)
                        ChildParagraph((languages.firstOrNull { it.code == bookLanguage }?.name ?: "Language not specified") + " · " + store.getString(id + ":format","").orEmpty().ifBlank { "UTF-8 reading text" },ink)
                        ChildParagraph(java.io.File(root,id).length().toString() + " bytes · " + sections.size + " reading sections",ink)
                        Text("Reading position",color = ink,fontFamily = DisplayFontFamily,fontSize = 20.sp)
                        androidx.compose.material3.LinearProgressIndicator(progress = (position+1).toFloat()/sections.size,modifier = Modifier.fillMaxWidth(),color = accent)
                        ChildParagraph("Section " + (position+1) + " of " + sections.size + " · position, not mastery",ink)
                        Button(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,3)) },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Continue reading") }
                        OutlinedButton(onClick = { move(0); vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,3)) },modifier = Modifier.fillMaxWidth()) { Text("Read from the beginning") }
                        OutlinedButton(enabled = !busy, onClick = {
                            val manuscriptId = store.getString(id + ":manuscript",null) ?: ("library-" + id)
                            val existing = vm.uiState.value.manuscripts.firstOrNull { it.id == manuscriptId || it.id == "library-" + id }
                            if (existing != null) vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, existing.id, 3))
                            else if (vm.uiState.value.manuscripts.size >= 8) message = "Eight manuscripts are open. Close one from the acquisition shelf first."
                            else {
                                busy = true; message = ""
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val file = java.io.File(root, id)
                                            require(file.isFile && file.length() in 1..262144)
                                            val bytes = file.readBytes()
                                            require(bytes.size <= 262144)
                                            val text = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
                                            require(text.isNotBlank() && '\u0000' !in text)
                                            TranslationManuscript(manuscriptId, volumeTitle, bytes.size, manuscriptSections(text), source = bookLanguage,
                                                sourceDescription = store.getString(id + ":format","").orEmpty())
                                        }
                                    }
                                    busy = false
                                    result.onSuccess { document ->
                                        if (vm.importManuscript(document)) vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, document.id, 3))
                                        else message = "The translation desk is full. Close a manuscript first."
                                    }.onFailure { message = "This local copy could not be opened in Translation Studio." }
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Open original in Translation Studio") }
                        OutlinedTextField(jumpQuery,{ jumpQuery = it.filter { c -> c in '0'..'9' }.take(7) },label = { Text("Go to section (1–" + sections.size + ")") },singleLine = true,modifier = Modifier.fillMaxWidth())
                        val jump = jumpQuery.toIntOrNull()?.takeIf { it in 1..sections.size }
                        OutlinedButton(enabled = jump != null,onClick = { jump?.let { move(it-1); vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,3)) } },modifier = Modifier.fillMaxWidth()) { Text("Open selected section") }
                        OutlinedButton(onClick={vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,8))},modifier=Modifier.fillMaxWidth()){Text("Search Within a Volume")}
                        Text("Opening passage",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                        SelectionContainer { ChildParagraph(sections.first().take(480),ink) }
                        TextButton(onClick = { importTitle = volumeTitle; importAuthor = author; importLanguage = bookLanguage; editingMetadata = !editingMetadata }) { Text(if (editingMetadata) "Cancel metadata edits" else "Edit volume record") }
                        if (editingMetadata) {
                            OutlinedTextField(importTitle,{ importTitle = it.take(160) },label = { Text("Title") },modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(importAuthor,{ importAuthor = it.take(160) },label = { Text("Author") },modifier = Modifier.fillMaxWidth())
                            StudioLanguagePicker("Reading language",languages.firstOrNull { it.code == importLanguage }?.name ?: "Not specified",languages,"Not specified",ink,accent) { importLanguage = it }
                            Button(enabled = importTitle.isNotBlank(),onClick = {
                                if (store.edit().putString(id + ":title",importTitle.trim()).putString(id + ":author",importAuthor.trim()).putString(id + ":language",importLanguage).commit()) {
                                    title = importTitle.trim(); author = importAuthor.trim(); bookLanguage = importLanguage; editingMetadata = false
                                } else message = "The volume record could not be saved."
                            }) { Text("Save volume record") }
                        }
                        ChildParagraph("Imported reading text has reading sections rather than verified chapter metadata. Language settings guide dictionary lookup.",ink)
                    }
                    TextButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, 6)) }) { Text("Highlights & Reading Notes") }
                    TextButton(onClick = { vm.openChild(ChildPage(ChildKind.SETTINGS, id, 15)) }) { Text("Reading Volume Backup") }
                    TextButton(onClick = { confirmRemoval = true }) { Text("Remove from library") }
                    if (message.isNotEmpty()) ChildParagraph(message, ink)
                    if (savedSections.isNotEmpty()) Text("Bookmarks", color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
                    savedSections.mapNotNull(String::toIntOrNull).filter { it in sections.indices }.sorted().forEach { mark ->
                        TextButton(onClick = { move(mark); vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, 3)) }) {
                            Text("Section ${mark + 1}")
                        }
                    }
                } else {
                    val passage = sections[position]
                    var selection by remember(id,position) { mutableStateOf(TextRange.Zero) }
                    val from = minOf(selection.start,selection.end).coerceIn(0,passage.length)
                    val to = maxOf(selection.start,selection.end).coerceIn(from,passage.length)
                    val selected = passage.substring(from,to)
                    var highlights by remember(id) { mutableStateOf(readHighlights(store,id)) }
                    val marked = remember(passage,position,highlights,readerTheme,accent) {
                        buildAnnotatedString {
                            append(passage)
                            highlights.filter { it.section == position && it.matches(passage) }.forEach {
                                addStyle(SpanStyle(background = (if (readerTheme == "Moonlight") Color(0xFFD4A45A) else accent).copy(alpha = .22f)),it.start,it.end)
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(enabled = position > 0,onClick = { move(position-1) }) { Text("Previous") }
                            TextButton(enabled = position < sections.lastIndex,onClick = { move(position+1) }) { Text("Next") }
                        }
                        androidx.compose.material3.LinearProgressIndicator(progress = (position+1).toFloat()/sections.size,modifier = Modifier.fillMaxWidth(),color = accent)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { largeType = !largeType; store.edit().putBoolean("largeType",largeType).apply() }) { Text(if (largeType) "Smaller text" else "Larger text") }
                            TextButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,index = 7)) }) { Text("Reading Preferences") }
                        }
                        Column(Modifier.align(Alignment.CenterHorizontally).then(if (readerWidth == "Comfortable") Modifier.widthIn(max = 540.dp) else Modifier)
                            .fillMaxWidth().background(readerPaper,RoundedCornerShape(8.dp)).padding(horizontal = if (readerTheme == "App appearance") 0.dp else 12.dp,vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (showLanguage) Text(languages.firstOrNull { it.code == bookLanguage }?.name ?: "Language not specified",color = readerInk,fontSize = 12.sp)
                            BasicTextField(value = TextFieldValue(marked,selection),onValueChange = { selection = it.selection },readOnly = true,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = TextStyle(color = readerInk,fontFamily = if (readerFont == "System serif") FontFamily.Serif else LongFontFamily,
                                    fontSize = if (largeType) 23.sp else 18.sp,
                                    lineHeight = ((if (largeType) 34 else 28) + if (openLineSpacing) 6 else 0).sp))
                        }
                        TextButton(onClick={vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,8))}){Text("Search Within a Volume")}
                        if (selected.isNotBlank()) {
                            Text("In the margin",color = accent,fontFamily = DisplayFontFamily,fontSize = 20.sp)
                            ChildParagraph(selected.take(120) + if (selected.length > 120) "…" else "",ink)
                            OutlinedButton(onClick = {
                                vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = selected,index = 5,sourceCode = bookLanguage))
                            },modifier = Modifier.fillMaxWidth()) { Text("Selected Text Companion") }
                            OutlinedButton(onClick = {
                                vm.openChild(ChildPage(ChildKind.READING_LIBRARY,key = selected,index = 4,sourceCode = bookLanguage))
                            },modifier = Modifier.fillMaxWidth()) { Text("Passage Explanation") }
                            val existing = highlights.firstOrNull { it.section == position && it.start == from && it.end == to && it.quote == selected }
                            OutlinedButton(onClick = {
                                if (existing != null) { message = "This exact selection is already highlighted."; return@OutlinedButton }
                                if (highlights.size >= 200) { message = "This volume holds 200 highlights."; return@OutlinedButton }
                                val next = highlights + ReadingHighlight(java.util.UUID.randomUUID().toString(),position,from,to,selected)
                                if (writeHighlights(store,id,next)) { highlights = next; message = "Passage highlighted." }
                                else message = "The highlight could not be saved."
                            },modifier = Modifier.fillMaxWidth()) { Text("Highlight selected passage") }
                            TextButton(onClick = { clipboard.setText(AnnotatedString(selected)); message = "Selection copied." }) { Text("Copy selection") }
                        } else ChildParagraph("Touch and hold a word to bring its meaning into the margin.",ink)
                        OutlinedButton(onClick = {
                            val key = position.toString()
                            savedSections = if (key in savedSections) savedSections - key else savedSections + key
                            store.edit().putStringSet(id + ":marks",savedSections).apply()
                        },modifier = Modifier.fillMaxWidth()) { Text(if (position.toString() in savedSections) "Remove bookmark" else "Bookmark section") }
                        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,6)) },modifier = Modifier.fillMaxWidth()) { Text("Highlights & Reading Notes") }
                        OutlinedButton(onClick = {
                            vm.openChild(ChildPage(ChildKind.READING_LIBRARY,passage,index = 4,sourceCode = bookLanguage))
                        },modifier = Modifier.fillMaxWidth()) { Text("Passage Explanation") }
                        if (message.isNotBlank()) ChildParagraph(message,ink)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(enabled = position > 0,onClick = { move(position-1) }) { Text("Previous section") }
                            TextButton(enabled = position < sections.lastIndex,onClick = { move(position+1) }) { Text("Next section") }
                        }
                    }
                }
            }
        }
    }
    if (confirmRemoval && id != null) {
        InlineConfirmation(
            onDismissRequest = { confirmRemoval = false },
            title = { Text("Remove this document?") },
            text = { Text("The imported copy, reading position, and bookmarks will be removed from Lexora.") },
            dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemoval = false
                    val file = java.io.File(root, id)
                    if (file.exists() && !file.delete()) {
                        message = "The imported copy could not be removed."
                    } else {
                        val ids = store.getStringSet("books", emptySet()).orEmpty() - id
                        store.edit().putStringSet("books", ids)
                            .remove(id + ":title").remove(id + ":opened").remove(id + ":language").remove(id + ":author").remove(id + ":imported").remove(id + ":page").remove(id + ":marks").remove(id + ":readingNotes").remove(id + ":highlights").remove(id + ":format").remove(id + ":manuscript").apply()
                        vm.navigateBack()
                    }
                }) { Text("Remove") }
            },
        )
    }
}

private fun passageTerms(text: String,code: String): List<String> {
    val locale = if (code.isBlank()) java.util.Locale.ROOT else java.util.Locale.forLanguageTag(code)
    val iterator = java.text.BreakIterator.getWordInstance(locale)
    iterator.setText(text)
    val seen = linkedSetOf<String>()
    var start = iterator.first()
    var end = iterator.next()
    while (end != java.text.BreakIterator.DONE && seen.size < 100) {
        val token = text.substring(start,end)
        if (token.any { it.isLetter() } && token.length <= 128) seen.add(token)
        start = end; end = iterator.next()
    }
    return seen.toList()
}

@Composable
internal fun PassageForm(vm: LexiconViewModel, initial: String, ink: Color, accent: Color, card: Color, rule: Color, sourceCode: String? = null) {
    val state by vm.uiState.collectAsState()
    val clipboard = LocalClipboardManager.current
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) } + listOf(StudioLanguage("en","English")) +
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) }).distinctBy { it.code }.sortedBy { it.name }
    }
    var passage by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(initial.take(4096))) }
    var submitted by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf(sourceCode.orEmpty()) }
    var target by rememberSaveable { mutableStateOf("") }
    var termQuery by rememberSaveable { mutableStateOf("") }
    var shown by rememberSaveable { mutableStateOf(10) }
    var status by rememberSaveable { mutableStateOf("") }
    fun name(code: String) = languages.firstOrNull { it.code == code }?.name
    fun update(value: TextFieldValue) {
        if (value.text.length > 4096) { status = "Choose a shorter excerpt of up to 4,096 text units."; return }
        if (value.text != passage.text) { submitted = ""; shown = 10 }
        passage = value; status = ""
    }
    val tokens = remember(submitted,source) { passageTerms(submitted,source) }
    val filtered = tokens.filter { it.contains(termQuery.trim(),true) }
    val visible = filtered.take(shown)
    val entries = remember(visible,source,state.catalogInfo) { visible.map { token -> token to vm.translationEntries(token,name(source)).take(5) } }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TranslationWorkshopArtwork(TranslationMotif.selection)
        Text("READING BETWEEN THE LINES",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        ChildParagraph("Keep the original passage while exploring its recorded words and possible meanings. No contextual interpretation is invented.",ink)
        StudioLanguagePicker("Passage language",name(source) ?: "Not specified",languages,"Not specified",ink,accent) { source = it; submitted = ""; shown = 10 }
        StudioLanguagePicker("Word equivalents in",name(target) ?: "Not specified",languages,"Not specified",ink,accent) { target = it }
        OutlinedTextField(passage,::update,label = { Text("Original passage") },minLines = 4,maxLines = 12,modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(fontFamily = LongFontFamily,fontSize = 18.sp,color = ink))
        TextButton(onClick = { clipboard.getText()?.text?.let { update(TextFieldValue(it)) } }) { Text("Paste passage") }
        val from = minOf(passage.selection.start,passage.selection.end).coerceIn(0,passage.text.length)
        val to = maxOf(passage.selection.start,passage.selection.end).coerceIn(from,passage.text.length)
        val selection = passage.text.substring(from,to)
        OutlinedButton(enabled = selection.isNotBlank(),onClick = {
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = selection,index = 5,sourceCode = source))
        },modifier = Modifier.fillMaxWidth()) { Text("Explore exact selection") }
        Button(enabled = passage.text.isNotBlank(),onClick = { submitted = passage.text.trim(); shown = 10; termQuery = "" },modifier = Modifier.fillMaxWidth()) { Text("Gather recorded meanings") }
        if (submitted.isNotBlank()) {
            Text("Words in the passage",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
            ChildParagraph("Up to 100 distinct word segments; up to five dictionary entries per segment. Segmentation and coverage vary by language.",ink)
            ChildParagraph(entries.count { it.second.isNotEmpty() }.toString() + " of " + entries.size.toString() + " shown word segments have recorded entries.",accent)
            OutlinedTextField(termQuery,{ termQuery = it.take(128); shown = 10 },label = { Text("Find a word in this passage") },singleLine = true,modifier = Modifier.fillMaxWidth())
            if (entries.isEmpty()) ChildParagraph("No word segments match this filter.",ink)
            entries.forEach { (token,matches) ->
                Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(token,color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                    if (matches.isEmpty()) ChildParagraph("No exact local dictionary record. The passage remains unchanged.",ink)
                    matches.forEach { entry ->
                        Text(entry.language + " · " + entry.partOfSpeechLabel,color = accent,fontSize = 12.sp)
                        if (entry.definitions.isEmpty()) ChildParagraph("No definition recorded.",ink)
                        entry.definitions.forEach { SelectionContainer { ChildParagraph(it,ink) } }
                        if (target.isNotBlank()) {
                            val equivalents = vm.translationsFor(entry).filter { it.code == target }.take(5)
                            if (equivalents.isEmpty()) ChildParagraph("No recorded equivalent in the chosen language.",ink)
                            equivalents.forEach { equivalent ->
                                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION,equivalent.identity),entry) }) {
                                    Text(equivalent.translated + if (equivalent.sense.isBlank()) "" else " · " + equivalent.sense)
                                }
                            }
                        }
                        TextButton(onClick = { vm.openWord(entry) }) { Text("Open dictionary entry") }
                    }
                }
            }
            if (filtered.size > shown) TextButton(onClick = { shown += 10 }) { Text("More words") }
            ChildParagraph("These are dictionary senses and recorded equivalents, not a translation or interpretation of the whole passage.",ink)
        }
        if (status.isNotBlank()) ChildParagraph(status,ink)
    }
}

private data class KeptParallelReading(val id:String,val title:String,val original:String,val translation:String,
    val sourceCode:String,val targetCode:String,val position:Int,val display:String,val updated:Long,val machineAssisted:Boolean=false) {
    fun valid():Boolean {
        val count = original.lineSequence().count { it.isNotBlank() }
        return id.matches(Regex("[A-Za-z0-9-]{1,100}")) && title.isNotBlank() && title.length <= 160 &&
            original.length <= 16000 && translation.length <= 16000 && '\u0000' !in original && '\u0000' !in translation &&
            count > 0 && count == translation.lineSequence().count { it.isNotBlank() } && position in 0 until count &&
            sourceCode.length <= 40 && targetCode.length <= 40 && display in listOf("Both","Original","Translation")
    }
}
private class ParallelReadingStore(context:android.content.Context) {
    private val prefs = context.getSharedPreferences("parallel_reading",android.content.Context.MODE_PRIVATE)
    fun load():List<KeptParallelReading> = runCatching {
        val rows = org.json.JSONArray(prefs.getString("volumes","[]") ?: "[]")
        require(rows.length() <= 30)
        (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            KeptParallelReading(row.getString("id"),row.getString("title"),row.getString("original"),row.getString("translation"),
                row.getString("sourceCode"),row.getString("targetCode"),row.getInt("position"),row.getString("display"),row.getLong("updated"),row.optBoolean("machineAssisted",false))
                .also { require(it.valid()) }
        }.also { require(it.distinctBy { row -> row.id }.size == it.size) }
    }.getOrThrow()
    fun write(rows:List<KeptParallelReading>):Boolean = runCatching {
        require(rows.size <= 30 && rows.all { it.valid() })
        val json = org.json.JSONArray()
        rows.forEach { row -> json.put(org.json.JSONObject().put("id",row.id).put("title",row.title)
            .put("original",row.original).put("translation",row.translation).put("sourceCode",row.sourceCode)
            .put("targetCode",row.targetCode).put("position",row.position).put("display",row.display).put("updated",row.updated).put("machineAssisted",row.machineAssisted)) }
        prefs.edit().putString("volumes",json.toString()).commit()
    }.getOrDefault(false)
}

@Composable
internal fun ParallelReadingForm(vm: LexiconViewModel, ink: Color, accent: Color, card: Color, rule: Color) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val store = remember(context) { ParallelReadingStore(context) }
    var archive by remember { mutableStateOf(runCatching { store.load() }.getOrNull()) }
    var volumeId by rememberSaveable { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var volumeTitle by rememberSaveable { mutableStateOf("") }
    var pendingOpen by remember { mutableStateOf<KeptParallelReading?>(null) }
    var pendingRemove by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var importingSide by rememberSaveable { mutableStateOf<String?>(null) }
    var importBusy by remember { mutableStateOf(false) }
    var originalScript by rememberSaveable { mutableStateOf(OcrScript.LATIN.name) }
    var translationScript by rememberSaveable { mutableStateOf(OcrScript.LATIN.name) }
    var pendingText by remember { mutableStateOf<Triple<String,String,com.lexicon.data.ImportedReadingText>?>(null) }
    val state by vm.uiState.collectAsState()
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) } + Argos.languages +
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) }).distinctBy { it.code }.sortedBy { it.name }
    }
    var original by rememberSaveable { mutableStateOf("") }
    var translation by rememberSaveable { mutableStateOf("") }
    var sourceCode by rememberSaveable { mutableStateOf("") }
    var targetCode by rememberSaveable { mutableStateOf("") }
    var reading by rememberSaveable { mutableStateOf(false) }
    var index by rememberSaveable { mutableStateOf(0) }
    var status by rememberSaveable { mutableStateOf("") }
    var display by rememberSaveable { mutableStateOf("Both") }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    var machineAssisted by rememberSaveable { mutableStateOf(false) }
    fun name(code:String) = languages.firstOrNull { it.code == code }?.name ?: "Not specified"
    fun update(text:String,source:Boolean) {
        if (text.length > 16000) { status = "Choose a shorter text of up to 16,000 text units per version."; return }
        if (source) original = text else translation = text
        confirmed = false; status = ""
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val side = importingSide
        importingSide = null
        if (uri == null || side == null || importBusy) return@rememberLauncherForActivityResult
        val requestedScript = OcrScript.valueOf(if (side == "Original") originalScript else translationScript)
        importBusy = true; pendingText = null; status = ""
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val name = context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }.orEmpty().ifBlank { "Imported text" }.take(160)
                    val text = importReadingText(context,uri,name,requestedScript)
                    if (text.text.length > 16000) throw DocumentImportFailure("Choose a shorter text of up to 16,000 text units per version.")
                    Triple(side,name,text)
                }
            }
            importBusy = false
            loaded.onSuccess { pendingText = it }.onFailure { status = (it as? DocumentImportFailure)?.message ?: "The text could not be imported. Both existing leaves are unchanged." }
        }
    }
    fun pick(side:String) {
        importingSide = side
        runCatching { importPicker.launch(readingDocumentMimeTypes) }.onFailure { importingSide = null; status = "The document picker could not open." }
    }
    val source = original.lineSequence().filter { it.isNotBlank() }.toList()
    val target = translation.lineSequence().filter { it.isNotBlank() }.toList()
    val active = archive?.firstOrNull { it.id == volumeId }
    fun snapshot() = KeptParallelReading(volumeId,volumeTitle.trim(),original,translation,sourceCode,targetCode,
        index.coerceIn(0,(source.size-1).coerceAtLeast(0)),display,System.currentTimeMillis(),machineAssisted)
    val dirty = active?.let { snapshot().copy(updated = it.updated) != it } ?: (original.isNotBlank() || translation.isNotBlank() || volumeTitle.isNotBlank())
    fun openVolume(row:KeptParallelReading) {
        volumeId = row.id; volumeTitle = row.title; original = row.original; translation = row.translation
        sourceCode = row.sourceCode; targetCode = row.targetCode; index = row.position; display = row.display; machineAssisted = row.machineAssisted
        confirmed = true; reading = true; status = ""; pendingOpen = null
    }
    fun saveVolume() {
        val rows = archive ?: return
        val row = snapshot()
        if (!confirmed || !row.valid()) { status = "Name the volume and confirm its paired texts before keeping it."; return }
        val next = listOf(row) + rows.filterNot { it.id == row.id }
        if (store.write(next)) { archive = next; status = "Paired volume and reading position saved." }
        else status = "Unable to save this volume. The existing archive is unchanged."
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TranslationWorkshopArtwork(TranslationMotif.pairedLeaves)
        Text("TWO LEAVES OF THE SAME BOOK",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        if (!reading) {
            Text("The paired bookshelf",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
            if (archive == null) ChildParagraph("The saved paired bookshelf cannot be read. Its stored contents have not been overwritten.",ink)
            archive.orEmpty().sortedByDescending { it.updated }.forEach { row ->
                OutlinedButton(onClick = { if (dirty) pendingOpen = row else openVolume(row) },modifier = Modifier.fillMaxWidth()) {
                    Text(row.title + " · Leaf " + (row.position+1))
                }
                TextButton(onClick = { pendingRemove = row.id }) { Text("Remove " + row.title) }
            }
            pendingOpen?.let { row ->
                ChildParagraph("Open " + row.title + " and discard unsaved edits to the current pair?",ink)
                Button(onClick = { openVolume(row) }) { Text("Open saved volume") }
                TextButton(onClick = { pendingOpen = null }) { Text("Continue editing") }
            }
            pendingRemove?.let { id ->
                ChildParagraph("Remove the saved paired volume? Original files and separate notes will remain unchanged.",ink)
                Button(onClick = {
                    val next = archive.orEmpty().filterNot { it.id == id }
                    if (store.write(next)) {
                        archive = next
                        if (volumeId == id) volumeId = java.util.UUID.randomUUID().toString()
                        status = "Saved paired volume removed."
                    } else status = "Unable to remove the volume."
                    pendingRemove = null
                }) { Text("Confirm removal") }
                TextButton(onClick = { pendingRemove = null }) { Text("Cancel removal") }
            }
            OutlinedTextField(volumeTitle,{ volumeTitle = it.take(160) },label = { Text("Paired volume title") },modifier = Modifier.fillMaxWidth())
            if (active != null) TextButton(onClick = { volumeId = java.util.UUID.randomUUID().toString(); status = "Editing a separate copy. Save it under a new name." }) { Text("Keep as a new volume instead") }
            ChildParagraph("Bring two existing versions, or prepare a machine-translated draft of the original lines on this device. Review every pair before confirming the alignment.",ink)
            StudioLanguagePicker("Original language",name(sourceCode),languages,"Not specified",ink,accent) { sourceCode = it; confirmed = false }
            OutlinedTextField(original,{ update(it,true) },label = { Text("Original text") },minLines = 4,maxLines = 12,modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { clipboard.getText()?.text?.let { update(it,true) } }) { Text("Paste original") }
            if (!importBusy) OcrScriptPicker("Original PDF script",originalScript,ink,accent) { originalScript = it }
            OutlinedButton(enabled = !importBusy && pendingText == null,onClick = { pick("Original") },modifier = Modifier.fillMaxWidth()) { Text("Import original from file") }
            StudioLanguagePicker("Translation language",name(targetCode),languages,"Not specified",ink,accent) { targetCode = it; confirmed = false }
            OutlinedTextField(translation,{ update(it,false) },label = { Text("Supplied translation") },minLines = 4,maxLines = 12,modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { clipboard.getText()?.text?.let { update(it,false) } }) { Text("Paste translation") }
            if (!importBusy) OcrScriptPicker("Translation PDF script",translationScript,ink,accent) { translationScript = it }
            OutlinedButton(enabled = !importBusy && pendingText == null,onClick = { pick("Translation") },modifier = Modifier.fillMaxWidth()) { Text("Import translation from file") }
            if (importBusy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            pendingText?.let { (side,filename,document) ->
                Text("Review imported " + side.lowercase(),color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                ChildParagraph(filename + " · " + document.description,ink)
                SelectionContainer { Text(document.text.take(1800).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it },color = ink,fontFamily = LongFontFamily,fontSize = 17.sp) }
                if (document.text.length > 1800) ChildParagraph("Preview shows the first 1,800 text units; the whole extracted text will be used.",ink)
                ChildParagraph("Applying this text replaces only the " + side.lowercase() + " leaf and requires a new alignment confirmation.",ink)
                Button(onClick = {
                    update(document.text,side == "Original"); if(side == "Translation") machineAssisted = false; pendingText = null
                },modifier = Modifier.fillMaxWidth()) { Text("Use imported " + side.lowercase()) }
                TextButton(onClick = { pendingText = null }) { Text("Discard import") }
            }
            if(!importBusy && pendingText == null) {
                androidx.compose.runtime.key(original,translation,sourceCode,targetCode,volumeId) {
                    ParallelDeviceTranslation(original,translation,sourceCode,targetCode,ink,accent,card) { proposed ->
                        update(proposed,false); machineAssisted = true
                        status = "Machine-translated draft inserted. Review and confirm the alignment."
                    }
                }
            }
            if(machineAssisted) ChildParagraph("The translated text includes machine-generated wording. Review it against the original.",ink)
            ChildParagraph(source.size.toString() + " original lines · " + target.size + " translated lines",ink)
            if (source.isNotEmpty() && target.isNotEmpty() && source.size != target.size) ChildParagraph("The two texts need the same number of non-empty lines.",ink)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                androidx.compose.material3.Checkbox(checked = confirmed,onCheckedChange = { confirmed = it })
                Text("I have checked the alignment of the two versions.",color = ink,fontSize = 14.sp)
            }
            Button(enabled = !importBusy && pendingText == null && confirmed && source.isNotEmpty() && source.size == target.size,onClick = {
                index = index.coerceIn(source.indices); reading = true
            },modifier = Modifier.fillMaxWidth()) { Text("Open the paired leaves") }
        } else if (index in source.indices && index in target.indices) {
            Text("Paired leaf " + (index+1) + " of " + source.size,color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
            if(machineAssisted) ChildParagraph("Machine-assisted translation · reviewed alignment",ink)
            androidx.compose.material3.LinearProgressIndicator(progress = (index+1).toFloat()/source.size,modifier = Modifier.fillMaxWidth(),color = accent)
            StudioLanguagePicker("Show",display,listOf("Both","Original","Translation").map { StudioLanguage(it,it) },"",ink,accent) { display = it }
            listOf(Triple("Original",source[index],sourceCode),Triple("Translation",target[index],targetCode)).filter { display == "Both" || it.first == display }.forEach { (heading,text,code) ->
                Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(14.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(heading.uppercase() + " · " + name(code),color = accent,fontSize = 12.sp)
                    var selection by remember(index,heading) { mutableStateOf(TextRange.Zero) }
                    val from = minOf(selection.start,selection.end).coerceIn(0,text.length)
                    val to = maxOf(selection.start,selection.end).coerceIn(from,text.length)
                    val selected = text.substring(from,to)
                    BasicTextField(TextFieldValue(text,selection),{ selection = it.selection },readOnly = true,modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(color = ink,fontFamily = LongFontFamily,fontSize = 18.sp,lineHeight = 29.sp))
                    TextButton(enabled = selected.isNotBlank(),onClick = {
                        if (selected.length <= 4096) vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = selected,index = 5,sourceCode = code))
                        else status = "Select a shorter passage."
                    }) { Text("Selected Text Companion") }
                    TextButton(onClick = { clipboard.setText(AnnotatedString(text)); status = "Leaf copied." }) { Text("Copy leaf") }
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(enabled = index > 0,onClick = { index--; status = "" }) { Text("Previous pair") }
                TextButton(enabled = index < source.lastIndex,onClick = { index++; status = "" }) { Text("Next pair") }
            }
            OutlinedTextField(volumeTitle,{ volumeTitle = it.take(160) },label = { Text("Paired volume title") },modifier = Modifier.fillMaxWidth())
            Button(enabled = confirmed && volumeTitle.isNotBlank() && archive != null && (active != null || archive.orEmpty().size < 30),
                onClick = { saveVolume() },modifier = Modifier.fillMaxWidth()) { Text(if (active == null) "Keep paired volume" else "Save reading position and edits") }
            if (active != null) ChildParagraph(if (dirty) "Unsaved changes to the paired volume." else "Saved on this device.",ink)
            OutlinedButton(onClick = { reading = false },modifier = Modifier.fillMaxWidth()) { Text("Edit paired texts") }
            OutlinedButton(onClick = {
                vm.addNote(com.lexicon.data.NoteCategory.PERSONAL,"Paired leaf " + (index+1),name(sourceCode) + "\n" + source[index] + "\n\n" + name(targetCode) + "\n" + target[index]).let { vm.openChild(ChildPage(ChildKind.NOTE,it.id)) }
            },modifier = Modifier.fillMaxWidth()) { Text("Keep this pair in Notes") }
            ChildParagraph("Both leaves advance together. This is a reader-supplied translation, not a verified semantic alignment.",ink)
        }
        if (status.isNotBlank()) ChildParagraph(status,ink)
    }
}

@Composable
internal fun ReaderPreferencesForm(ink: Color,accent:Color,card:Color,rule:Color) {
    val context = LocalContext.current
    val store = remember(context) { context.getSharedPreferences("reader_library",android.content.Context.MODE_PRIVATE) }
    var large by remember { mutableStateOf(store.getBoolean("largeType",false)) }
    var spacious by remember { mutableStateOf(store.getBoolean("openLineSpacing",false)) }
    var font by remember { mutableStateOf(store.getString("readerFont","Literary serif") ?: "Literary serif") }
    var width by remember { mutableStateOf(store.getString("readerWidth","Comfortable") ?: "Comfortable") }
    var theme by remember { mutableStateOf(store.getString("readerTheme","App appearance") ?: "App appearance") }
    var showLanguage by remember { mutableStateOf(store.getBoolean("showLanguage",true)) }
    val paper = when(theme) { "Daylight" -> Color(0xFFF3EBDD); "Moonlight" -> Color(0xFF1A1F28); else -> card }
    val readerInk = when(theme) { "Daylight" -> Color(0xFF31462F); "Moonlight" -> Color(0xFFF3EBDD); else -> ink }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TranslationWorkshopArtwork(TranslationMotif.readingWindow)
        Text("BESIDE THE READING WINDOW",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.4.sp)
        Text("Make the page your own",color = ink,fontFamily = DisplayFontFamily,fontSize = 25.sp)
        ChildParagraph("Choose the type, spacing and light that suit the books you read. These preferences apply to your personal-library reader, not the entire application.",ink)
        StudioLanguagePicker("Typography",font,listOf("Literary serif","System serif").map { StudioLanguage(it,it) },"",ink,accent) {
            font = it; store.edit().putString("readerFont",it).apply()
        }
        StudioLanguagePicker("Page width",width,listOf("Comfortable","Full width").map { StudioLanguage(it,it) },"",ink,accent) {
            width = it; store.edit().putString("readerWidth",it).apply()
        }
        StudioLanguagePicker("Reading light",theme,listOf("App appearance","Daylight","Moonlight").map { StudioLanguage(it,it) },"",ink,accent) {
            theme = it; store.edit().putString("readerTheme",it).apply()
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(checked = large,onCheckedChange = { large = it; store.edit().putBoolean("largeType",it).apply() })
            Text("Larger text",color = ink)
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(checked = spacious,onCheckedChange = { spacious = it; store.edit().putBoolean("openLineSpacing",it).apply() })
            Text("Spacious lines",color = ink)
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(checked = showLanguage,onCheckedChange = { showLanguage = it; store.edit().putBoolean("showLanguage",it).apply() })
            Text("Show recorded reading language",color = ink)
        }
        Text("A sample leaf",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        Column(Modifier.align(Alignment.CenterHorizontally).then(if (width == "Comfortable") Modifier.widthIn(max = 540.dp) else Modifier).fillMaxWidth()
            .background(paper,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showLanguage) Text("English",color = readerInk,fontSize = 12.sp)
            Text("The lane wound quietly towards the river. Beyond the old stone bridge, the windows of the cottage caught the last light of the afternoon.",
                color = readerInk,fontFamily = if (font == "System serif") FontFamily.Serif else LongFontFamily,fontSize = if (large) 23.sp else 18.sp,
                lineHeight = ((if (large) 34 else 28) + if (spacious) 6 else 0).sp)
        }
        TextButton(onClick = {
            large = false; spacious = false; font = "Literary serif"; width = "Comfortable"; theme = "App appearance"; showLanguage = true
            store.edit().putBoolean("largeType",false).putBoolean("openLineSpacing",false).putString("readerFont",font)
                .putString("readerWidth",width).putString("readerTheme",theme).putBoolean("showLanguage",true).apply()
        }) { Text("Restore reading defaults") }
        ChildParagraph("Changes are kept on this device. System text scaling remains available.",ink)
    }
}

@Composable
private fun BookPassageNotes(vm: LexiconViewModel, id: String, title: String, sections: List<String>,
                             store: android.content.SharedPreferences, ink: Color, accent:Color,card:Color,rule:Color,language:String) {
    val key = id + ":readingNotes"
    var highlights by remember(id) { mutableStateOf(readHighlights(store,id)) }
    var search by rememberSaveable { mutableStateOf("") }
    var editingHighlight by rememberSaveable { mutableStateOf("") }
    var highlightNote by rememberSaveable { mutableStateOf("") }
    var pendingHighlight by remember { mutableStateOf<ReadingHighlight?>(null) }
    var status by rememberSaveable { mutableStateOf("") }
    var notes by remember(id) {
        val json = runCatching { org.json.JSONObject(store.getString(key, "{}")) }.getOrElse { org.json.JSONObject() }
        mutableStateOf(json.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { it to json.optString(k) } }.toMap())
    }
    val marks = store.getStringSet(id + ":marks", emptySet()).orEmpty().mapNotNull(String::toIntOrNull)
    val current = store.getInt(id + ":page", 0).coerceIn(sections.indices)
    val positions = (marks + notes.keys + current).distinct().filter { it in sections.indices }.sorted()
    var editing by rememberSaveable { mutableStateOf(current) }
    var draft by rememberSaveable { mutableStateOf(notes[current].orEmpty()) }
    fun save(replacement: Map<Int, String>) {
        notes = replacement
        val json = org.json.JSONObject()
        notes.forEach { (position, note) -> json.put(position.toString(), note) }
        store.edit().putString(key, json.toString()).apply()
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TranslationWorkshopArtwork(TranslationMotif.quillInk)
        Text("THE READER'S JOURNAL",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        Text("Highlighted passages",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
        OutlinedTextField(search,{ search = it.take(160) },label = { Text("Find a highlight") },singleLine = true,modifier = Modifier.fillMaxWidth())
        val filtered = highlights.filter { it.quote.contains(search.trim(),true) || it.note.contains(search.trim(),true) }
        if (filtered.isEmpty()) ChildParagraph("No matching highlights. Select a passage in the reader to keep it here.",ink)
        filtered.forEach { mark ->
            val valid = sections.getOrNull(mark.section)?.let { mark.matches(it) } == true
            Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Section " + (mark.section+1) + if (valid) "" else " · source range unavailable",color = accent,fontSize = 12.sp)
                SelectionContainer { ChildParagraph(mark.quote,ink) }
                if (mark.note.isNotBlank()) ChildParagraph(mark.note,ink)
                TextButton(enabled = valid,onClick = {
                    store.edit().putInt(id + ":page",mark.section).apply()
                    vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,3))
                }) { Text("Return to source section") }
                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = mark.quote,index = 5,sourceCode = language)) }) { Text("Selected Text Companion") }
                TextButton(onClick = { editingHighlight = mark.id; highlightNote = mark.note }) { Text("Edit annotation") }
                if (editingHighlight == mark.id) {
                    OutlinedTextField(highlightNote,{ highlightNote = it.take(4096) },label = { Text("Personal annotation") },minLines = 3,maxLines = 7,modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        val next = highlights.map { if (it.id == mark.id) it.copy(note = highlightNote.trim()) else it }
                        if (writeHighlights(store,id,next)) { highlights = next; editingHighlight = ""; status = "Annotation saved." }
                        else status = "Could not save the annotation."
                    }) { Text("Save annotation") }
                    TextButton(onClick = { editingHighlight = "" }) { Text("Cancel") }
                }
                TextButton(onClick = { pendingHighlight = mark }) { Text("Remove highlight") }
            }
        }
        if (status.isNotBlank()) ChildParagraph(status,ink)
        Text("Notes and bookmarked sections",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
        ChildParagraph(title,ink)
        positions.forEach { section ->
            TextButton(onClick = { editing = section; draft = notes[section].orEmpty() }) {
                Text("Section ${section + 1}" + if (section == editing) " · editing" else "")
            }
            if (section == editing) {
                SelectionContainer { ChildParagraph(sections[section], ink) }
                OutlinedTextField(draft, { draft = it.take(4096) }, label = { Text("Reading note") },
                    minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
                Button(enabled = draft.isNotBlank(), onClick = { save(notes + (section to draft.trim())) }) { Text("Save note") }
                if (section in notes) TextButton(onClick = { save(notes - section); draft = "" }) { Text("Remove note") }
                TextButton(onClick = {
                    store.edit().putInt(id + ":page", section).apply()
                    vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, index = 3))
                }) { Text("Read this section") }
            }
        }
    }
    if (pendingHighlight != null) InlineConfirmation(onDismissRequest = { pendingHighlight = null },title = { Text("Remove this highlight?") },
        text = { Text("The passage in the original book is unchanged. Its saved highlight and annotation will be removed.") },
        confirmButton = { TextButton(onClick = {
            val next = highlights.filterNot { it.id == pendingHighlight?.id }
            if (writeHighlights(store,id,next)) { highlights = next; status = "Highlight removed." }
            else status = "Could not remove the highlight."
            pendingHighlight = null
        }) { Text("Remove") } },dismissButton = { TextButton(onClick = { pendingHighlight = null }) { Text("Cancel") } })
}


/** Shared, explicit local language identification. Never overwrites a language or sends text away. */
@Composable
internal fun LocalLanguageSuggestions(text:String,languages:List<StudioLanguage>,ink:Color,enabled:Boolean=true,onSelect:(String)->Unit) {
    var request by remember(text) { mutableStateOf(0) }
    var busy by remember(text) { mutableStateOf(false) }
    var suggestions by remember(text) { mutableStateOf<List<Pair<String,Float>>?>(null) }
    val sample=text.take(4000)
    val eligible=sample.count{it.isLetter()}>=40
    androidx.compose.runtime.LaunchedEffect(text,request,enabled) {
        if(request==0 || !enabled)return@LaunchedEffect
        busy=true
        suggestions=null
        try{suggestions=readingLanguageHypotheses(text)}
        catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(_:Exception){suggestions=emptyList()}
        finally{busy=false}
    }
    if(eligible){
        TextButton(enabled=enabled && !busy,onClick={request++}){Text("Suggest source language on this device")}
        if(busy)androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        suggestions?.let { rows ->
            if(rows.isEmpty())ChildParagraph("No reliable language suggestion. Choose manually.",ink)
            else {
                ChildParagraph("Model estimates from up to 4,000 text units. Confirm the language yourself.",ink)
                rows.forEach{(code,confidence)->
                    val choice=languages.firstOrNull{it.code.equals(code,true)}
                    val label=choice?.name ?: java.util.Locale.forLanguageTag(code).getDisplayLanguage().ifBlank{code}
                    TextButton(enabled=enabled && choice!=null,onClick={choice?.let{onSelect(it.code)};suggestions=null;request=0}){
                        Text(label+" · "+(confidence*100).toInt()+"% model confidence"+if(choice==null)" · Not listed" else "")
                    }
                }
            }
        }
    }
}

/** Search actual stored text; each result links to the existing section, never a fabricated page. */
@Composable
internal fun ManuscriptTextSearch(original:List<String>,translations:Map<Int,String>,ink:Color,accent:Color,leafName:String,onOpen:(Int)->Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf("Original") }
    var limit by rememberSaveable { mutableStateOf(25) }
    val needle=query.trim()
    val matches=remember(original,translations,needle,scope) {
        if(needle.isEmpty())emptyList()
        else original.indices.mapNotNull { index ->
            val source=original[index]
            val target=translations[index].orEmpty()
            val first=if(scope!="Translation")source.indexOf(needle,ignoreCase=true) else -1
            val second=if(scope!="Original")target.indexOf(needle,ignoreCase=true) else -1
            when {
                first>=0 -> Triple(index,source,first)
                second>=0 -> Triple(index,target,second)
                else -> null
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("An index of the leaves",color=ink,fontFamily=DisplayFontFamily,fontSize=24.sp)
        ChildParagraph("Search the stored text within each reading section. Select a result to open that exact section.",ink)
        OutlinedTextField(query,{query=it.take(160).let{v->if(v.lastOrNull()?.isHighSurrogate()==true)v.dropLast(1) else v};limit=25},
            label={Text("Find a word or passage")},singleLine=true,modifier=Modifier.fillMaxWidth())
        if(translations.isNotEmpty())StudioLanguagePicker("Search in",scope,listOf("Original","Translation","Both").map{StudioLanguage(it,it)},"",ink,accent){scope=it;limit=25}
        if(needle.isNotEmpty()){
            ChildParagraph(matches.size.toString()+" matching "+leafName.lowercase()+"s",ink)
            matches.take(limit).forEach{(index,value,offset)->
                val start=(offset-55).coerceAtLeast(0).let{if(it>0 && value[it].isLowSurrogate())it-1 else it}
                val end=(offset+needle.length+100).coerceAtMost(value.length).let{if(it<value.length && value[it].isLowSurrogate())it+1 else it}
                val excerpt=(if(start>0)"…" else "")+value.substring(start,end)+(if(end<value.length)"…" else "")
                OutlinedButton(onClick={onOpen(index)},modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text(leafName+" "+(index+1),color=accent,fontFamily=DisplayFontFamily,fontSize=18.sp)
                        ChildParagraph(excerpt,ink)
                    }
                }
            }
            if(matches.size>limit)TextButton(onClick={limit+=25}){Text("Show more results")}
            if(matches.isEmpty())ChildParagraph("No matching text in the chosen leaves.",ink)
        }
    }
}


// Portable volume records keep the original extracted text and its exact section anchors.
// A different reader segmentation must not silently attach a note to the wrong passage.
private const val READING_ARCHIVE_BYTES = 8*1024*1024
private fun archiveReadingSections(text:String):List<String> =
    text.lineSequence().flatMap{it.chunked(1800).asSequence()}.filter{it.isNotBlank()}.toList()
private fun readingSectionDigest(sections:List<String>):String {
    val digest=java.security.MessageDigest.getInstance("SHA-256")
    sections.forEach { part ->
        val bytes=part.toByteArray(Charsets.UTF_8)
        require(Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()==part)
        digest.update((bytes.size.toString()+":").toByteArray(Charsets.UTF_8));digest.update(bytes)
    }
    return digest.digest().joinToString(""){(it.toInt() and 255).toString(16).padStart(2,'0')}
}
private data class PortableReadingVolume(val id:String,val title:String,val author:String,val language:String,
    val sourceDescription:String,val text:String,val sectionDigest:String,val position:Int,val bookmarks:Set<Int>,
    val notes:Map<Int,String>,val highlights:List<ReadingHighlight>,val imported:Long,val opened:Long) {
    fun validate():PortableReadingVolume {
        require(java.util.UUID.fromString(id).toString().equals(id,true))
        require(title.isNotBlank() && title.length<=240 && author.length<=160 && language.length<=64 && language.matches(Regex("[A-Za-z0-9-]*")) && sourceDescription.length<=1024)
        require(listOf(title,author,text,sourceDescription).none{'\u0000' in it})
        require(text.toByteArray(Charsets.UTF_8).size in 1..262144 && text.isNotBlank())
        require(imported in 0L..253402300799999L && opened in 0L..253402300799999L)
        val sections=archiveReadingSections(text)
        require(sections.isNotEmpty() && readingSectionDigest(sections)==sectionDigest){"Reading section boundaries differ"}
        require(position in sections.indices && bookmarks.all{it in sections.indices} && notes.size<=4096)
        require(notes.all{(index,note)->index in sections.indices && note.length<=4096 && '\u0000' !in note})
        require(highlights.size<=200 && highlights.map{it.id.lowercase(java.util.Locale.ROOT)}.distinct().size==highlights.size)
        require(highlights.all{mark->
            java.util.UUID.fromString(mark.id).toString().equals(mark.id,true) &&
            mark.note.length<=4096 && '\u0000' !in mark.note &&
            sections.getOrNull(mark.section)?.let{mark.matches(it)}==true
        })
        return this
    }
}
private fun readingArchiveJson(row:PortableReadingVolume):ByteArray {
    row.validate()
    val notes=org.json.JSONArray()
    row.notes.toSortedMap().forEach{(index,note)->notes.put(org.json.JSONObject().put("section",index).put("text",note))}
    val marks=org.json.JSONArray()
    row.highlights.forEach{marks.put(org.json.JSONObject().put("id",it.id).put("section",it.section)
        .put("start",it.start).put("end",it.end).put("quote",it.quote).put("note",it.note))}
    return org.json.JSONObject().put("format","lexora-reading-volume-v1")
        .put("id",row.id).put("title",row.title).put("author",row.author).put("language",row.language)
        .put("sourceDescription",row.sourceDescription).put("text",row.text).put("sectionDigest",row.sectionDigest)
        .put("position",row.position).put("bookmarks",org.json.JSONArray(row.bookmarks.sorted()))
        .put("notes",notes).put("highlights",marks).put("imported",row.imported).put("opened",row.opened)
        .toString().toByteArray(Charsets.UTF_8).also{require(it.size<=READING_ARCHIVE_BYTES)}
}
private fun decodeReadingArchive(data:ByteArray):PortableReadingVolume {
    require(data.size<=READING_ARCHIVE_BYTES)
    val json=org.json.JSONObject(Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(data)).toString())
    require(json.getString("format")=="lexora-reading-volume-v1")
    val bookmarks=json.getJSONArray("bookmarks")
    val notes=json.getJSONArray("notes")
    val highlights=json.getJSONArray("highlights")
    require(bookmarks.length()<=262144 && notes.length()<=4096 && highlights.length()<=200)
    val noteMap=(0 until notes.length()).map{notes.getJSONObject(it).let{n->n.getInt("section") to n.getString("text")}}.toMap()
    require(noteMap.size==notes.length())
    return PortableReadingVolume(json.getString("id"),json.getString("title"),json.getString("author"),
        json.getString("language"),json.getString("sourceDescription"),json.getString("text"),
        json.getString("sectionDigest"),json.getInt("position"),
        (0 until bookmarks.length()).map{bookmarks.getInt(it)}.toSet(),noteMap,
        (0 until highlights.length()).map{highlights.getJSONObject(it).let{n->ReadingHighlight(n.getString("id"),n.getInt("section"),n.getInt("start"),n.getInt("end"),n.getString("quote"),n.getString("note"))}},
        json.getLong("imported"),json.getLong("opened")).validate()
}
private fun exportReadingVolume(context:android.content.Context,id:String):ByteArray {
    require(java.util.UUID.fromString(id).toString().equals(id,true))
    val store=context.getSharedPreferences("reader_library",android.content.Context.MODE_PRIVATE)
    require(id in store.getStringSet("books",emptySet()).orEmpty())
    val file=java.io.File(java.io.File(context.filesDir,"reading_library"),id)
    require(file.isFile && file.length() in 1L..262144L)
    val bytes=file.readBytes();require(bytes.size<=262144)
    val text=Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    val sections=archiveReadingSections(text)
    require(sections.isNotEmpty())
    val notes=org.json.JSONObject(store.getString(id+":readingNotes","{}") ?: error("Unreadable notes"))
    val marks=org.json.JSONArray(store.getString(id+":highlights","[]") ?: error("Unreadable highlights"))
    require(marks.length()<=200 && notes.length()<=4096)
    return readingArchiveJson(PortableReadingVolume(id,store.getString(id+":title",null) ?: error("Missing title"),
        store.getString(id+":author","").orEmpty(),store.getString(id+":language","").orEmpty(),
        store.getString(id+":format","").orEmpty(),text,readingSectionDigest(sections),
        store.getInt(id+":page",0),store.getStringSet(id+":marks",emptySet()).orEmpty().map{it.toInt()}.toSet(),
        notes.keys().asSequence().associate{it.toInt() to notes.getString(it)},
        (0 until marks.length()).map{marks.getJSONObject(it).let{n->ReadingHighlight(n.getString("id"),n.getInt("section"),n.getInt("start"),n.getInt("end"),n.getString("quote"),n.optString("note"))}},
        store.getLong(id+":imported",0),store.getLong(id+":opened",0)))
}
@Synchronized private fun restoreReadingVolume(context:android.content.Context,row:PortableReadingVolume):String {
    row.validate()
    val id=java.util.UUID.fromString(row.id).toString()
    val store=context.getSharedPreferences("reader_library",android.content.Context.MODE_PRIVATE)
    val ids=store.getStringSet("books",emptySet()).orEmpty().toSet()
    require(ids.size<100 && ids.none{it.equals(id,true)})
    val root=java.io.File(context.filesDir,"reading_library")
    require(root.isDirectory || root.mkdirs())
    val target=java.io.File(root,id);require(!target.exists())
    val file=android.util.AtomicFile(target)
    val output=file.startWrite()
    try{output.write(row.text.toByteArray(Charsets.UTF_8));file.finishWrite(output)}
    catch(error:Exception){file.failWrite(output);throw error}
    val notes=org.json.JSONObject()
    row.notes.forEach{(index,note)->notes.put(index.toString(),note)}
    val marks=org.json.JSONArray()
    row.highlights.forEach{marks.put(org.json.JSONObject().put("id",it.id).put("section",it.section).put("start",it.start).put("end",it.end).put("quote",it.quote).put("note",it.note))}
    val saved=store.edit().putStringSet("books",ids+id).putString(id+":title",row.title)
        .putString(id+":author",row.author).putString(id+":language",row.language).putString(id+":format",row.sourceDescription)
        .putInt(id+":page",row.position).putStringSet(id+":marks",row.bookmarks.map(Int::toString).toSet())
        .putString(id+":readingNotes",notes.toString()).putString(id+":highlights",marks.toString())
        .putLong(id+":imported",row.imported).putLong(id+":opened",row.opened).commit()
    if(!saved){file.delete();error("Library metadata unavailable")}
    return id
}
@Composable
internal fun ReadingBackupForm(vm:LexiconViewModel,preferred:String,ink:Color) {
    val context=LocalContext.current
    val store=remember(context){context.getSharedPreferences("reader_library",android.content.Context.MODE_PRIVATE)}
    val scope=rememberCoroutineScope()
    var ids by remember{mutableStateOf(store.getStringSet("books",emptySet()).orEmpty().toSet())}
    var selected by rememberSaveable{mutableStateOf(preferred.takeIf{it in ids}.orEmpty())}
    var pending by remember{mutableStateOf<PortableReadingVolume?>(null)}
    var bytes by remember{mutableStateOf<ByteArray?>(null)}
    var busy by remember{mutableStateOf(false)}
    var status by rememberSaveable{mutableStateOf("")}
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val data=bytes;bytes=null
        if(uri==null)return@rememberLauncherForActivityResult
        if(data==null){status="Export interrupted. Start again.";return@rememberLauncherForActivityResult}
        busy=true
        scope.launch{
            val ok=withContext(Dispatchers.IO){runCatching{context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(data)} ?: error("No output stream")}.isSuccess}
            busy=false;status=if(ok)"Reading volume backup saved." else "Unable to write the backup."
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri==null)return@rememberLauncherForActivityResult
        busy=true;pending=null;status=""
        scope.launch{
            pending=withContext(Dispatchers.IO){runCatching{
                val data=context.contentResolver.openInputStream(uri)?.use{input->
                    val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                    while(true){val n=input.read(buffer);if(n<0)break;require(output.size()+n<=READING_ARCHIVE_BYTES);output.write(buffer,0,n)}
                    output.toByteArray()
                } ?: error("No readable stream")
                decodeReadingArchive(data)
            }.getOrNull()}
            busy=false
            if(pending==null)status="The archive is invalid, exceeds its limits, or its section boundaries differ on this device. Nothing was restored."
        }
    }
    Text("Carry a volume and its margins",color=ink,fontFamily=DisplayFontFamily,fontSize=25.sp)
    ChildParagraph("Back up one saved reading volume at a time, including extracted text, title, author, language, position, bookmarks, highlights and reading notes. Original document layout and translation-desk associations are excluded. Keep the unencrypted file private.",ink)
    ids.sortedBy{store.getString(it+":title","").orEmpty().lowercase()}.forEach{id->
        OutlinedButton(enabled=!busy,onClick={selected=id},modifier=Modifier.fillMaxWidth()){
            Text((if(selected==id)"✓ " else "")+store.getString(id+":title","Untitled volume").orEmpty())
        }
    }
    Button(enabled=!busy && selected in ids,onClick={
        busy=true;status=""
        scope.launch{
            val result=withContext(Dispatchers.IO){runCatching{exportReadingVolume(context,selected)}}
            busy=false
            result.onSuccess{data->bytes=data;runCatching{exporter.launch("lexora-reading-volume.json")}.onFailure{bytes=null;status="Could not open the document picker."}}
                .onFailure{status="This volume could not be exported with all its exact reading anchors."}
        }
    },modifier=Modifier.fillMaxWidth()){Text("Export selected volume")}
    OutlinedButton(enabled=!busy,onClick={runCatching{importer.launch(arrayOf("application/json","text/plain"))}.onFailure{status="Could not open the document picker."}},modifier=Modifier.fillMaxWidth()){Text("Choose reading volume backup")}
    pending?.let{row->
        ChildParagraph(row.title+" · "+row.bookmarks.size+" bookmarks · "+row.highlights.size+" highlights · "+row.notes.size+" reading notes",ink)
        ChildParagraph("Reading position: section "+(row.position+1)+". Existing volumes are never overwritten.",ink)
        val exists=ids.any{it.equals(row.id,true)}
        if(exists)ChildParagraph("This volume ID is already on the shelf.",ink)
        Button(enabled=!busy && !exists && ids.size<100,onClick={
            busy=true
            scope.launch{
                val result=withContext(Dispatchers.IO){runCatching{restoreReadingVolume(context,row)}}
                busy=false
                result.onSuccess{id->ids=store.getStringSet("books",emptySet()).orEmpty().toSet();selected=id;pending=null;status="Volume restored with its reading anchors."}
                    .onFailure{status="Unable to restore the volume. Existing volumes are unchanged."}
            }
        },modifier=Modifier.fillMaxWidth()){Text("Restore volume")}
        TextButton(onClick={pending=null}){Text("Discard backup preview")}
    }
    if(busy)androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    if(status.isNotBlank())ChildParagraph(status,ink)
    if(selected in ids && !busy)TextButton(onClick={vm.openChild(ChildPage(ChildKind.READING_LIBRARY,selected,2))}){Text("Book Detail")}
}


@Composable
private fun ParallelDeviceTranslation(original:String,existing:String,sourceCode:String,targetCode:String,ink:Color,accent:Color,card:Color,onApply:(String)->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val lines=remember(original){original.lineSequence().filter{it.isNotBlank()}.toList()}
    val valid=sourceCode.isNotBlank() && targetCode.isNotBlank() && sourceCode!=targetCode && lines.size in 1..32 && lines.all{it.length<=4096}
    var ready by remember{mutableStateOf(false)}
    var checked by remember{mutableStateOf(false)}
    var refresh by remember{mutableStateOf(0)}
    var busy by remember{mutableStateOf(false)}
    var completed by remember{mutableStateOf(0)}
    var job by remember{mutableStateOf<kotlinx.coroutines.Job?>(null)}
    var preview by remember{mutableStateOf<List<String>?>(null)}
    var status by remember{mutableStateOf("")}
    androidx.compose.runtime.LaunchedEffect(refresh,valid,sourceCode,targetCode){
        checked=false
        val packs = Argos.route(sourceCode,targetCode)
        ready = valid && packs.isNotEmpty() && packs.all { it.installed(context) }
        checked=true
    }
    Column(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        TranslationWorkshopArtwork(TranslationMotif.pairedLetters)
        Text("Prepare the facing leaf",color=ink,fontFamily=DisplayFontFamily,fontSize=22.sp)
        ChildParagraph("Optional local machine translation: up to 32 lines, 4,096 text units per line and 16,000 in the resulting text. Each original line remains paired with its own translation.",ink)
        ChildParagraph(when{
            !valid -> "Choose two different languages and a passage within the limits."
            !checked -> "Checking installed resources…"
            ready -> "Installed on-device translation pair is available."
            else -> "Choose a supported pair and download its packs, or supply your own translation."
        },ink)
        if(busy){
            androidx.compose.material3.LinearProgressIndicator(progress=completed.toFloat()/lines.size.coerceAtLeast(1),modifier=Modifier.fillMaxWidth())
            ChildParagraph(completed.toString()+" of "+lines.size+" lines translated",ink)
            OutlinedButton(onClick={job?.cancel();status="Preparation cancelled. Existing text is unchanged."}){Text("Cancel preparation")}
        }else{
            if(valid) PackControls(sourceCode,targetCode,ink) { refresh++ }
            Button(enabled=valid && ready && checked,onClick={
                if(ready){
                    busy=true;completed=0;preview=null;status=""
                    job=scope.launch{
                        try{
                            val translated=mutableListOf<String>()
                            var units=0
                            for((index,line) in lines.withIndex()){
                                val result=Argos.translate(context,Argos.route(sourceCode,targetCode),line)
                                val clean=result?.lineSequence()?.map{it.trim()}?.filter{it.isNotEmpty()}?.joinToString(" ").orEmpty()
                                if(clean.isBlank() || '\u0000' in clean){status="No usable translation for line "+(index+1)+". Existing text is unchanged.";return@launch}
                                units+=clean.length+if(index==0)0 else 1
                                if(units>16000){status="The result exceeds the reading limit. Choose a shorter passage.";return@launch}
                                translated.add(clean);completed=translated.size
                            }
                            preview=translated.toList()
                        }catch(error:kotlinx.coroutines.CancellationException){throw error}
                        catch(_:Exception){status="Translation could not finish. Existing text is unchanged."}
                        finally{busy=false;job=null}
                    }
                }
            },modifier=Modifier.fillMaxWidth()){Text("Prepare aligned machine translation")}
        }
        preview?.let{results->
            Text("Review each proposed pair",color=ink,fontFamily=DisplayFontFamily,fontSize=20.sp)
            results.forEachIndexed{index,translated->
                Column(Modifier.fillMaxWidth().border(1.dp,accent.copy(alpha=.35f),RoundedCornerShape(10.dp)).padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                    Text("Leaf "+(index+1),color=accent,fontSize=12.sp)
                    ChildParagraph(lines[index],ink);ChildParagraph(translated,ink)
                }
            }
            ChildParagraph(if(existing.isNotBlank())"Applying replaces only the current translated draft. Saved volumes remain unchanged until explicitly saved." else "Machine translations may contain errors. Review all pairs before applying.",ink)
            Button(onClick={onApply(results.joinToString("\n"));preview=null},modifier=Modifier.fillMaxWidth()){Text(if(existing.isBlank())"Use reviewed draft" else "Replace translated draft")}
            TextButton(onClick={preview=null}){Text("Discard proposed translation")}
        }
        if(status.isNotBlank())ChildParagraph(status,ink)
    }
}
