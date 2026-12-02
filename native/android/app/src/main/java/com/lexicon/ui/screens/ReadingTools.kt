package com.lexicon.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.collectAsState
import com.lexicon.data.StudioLanguage
import com.lexicon.data.LexiconData
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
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
    var confirmRemoval by remember { mutableStateOf(false) }
    var shelfQuery by rememberSaveable { mutableStateOf("") }
    var shelfFilter by rememberSaveable { mutableStateOf("All books") }
    var shelfLanguage by rememberSaveable { mutableStateOf("") }
    var importTitle by rememberSaveable { mutableStateOf("") }
    var importAuthor by rememberSaveable { mutableStateOf("") }
    var importLanguage by rememberSaveable { mutableStateOf("") }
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
        val chosenTitle = importTitle.trim()
        val chosenAuthor = importAuthor.trim()
        val chosenLanguage = importLanguage
        busy = true
        message = ""
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val label = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    } ?: "Imported text"
                    val content = resolver.openInputStream(uri)?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val size = input.read(buffer)
                            if (size < 0) break
                            require(output.size() + size <= 262_144)
                            output.write(buffer, 0, size)
                        }
                        Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(output.toByteArray())).toString()
                    } ?: throw java.io.IOException("File unavailable")
                    require(content.removePrefix("\uFEFF").isNotBlank() && '\u0000' !in content)
                    val key = java.util.UUID.randomUUID().toString()
                    root.mkdirs()
                    val file = android.util.AtomicFile(java.io.File(root, key))
                    val output = file.startWrite()
                    try { output.write(content.removePrefix("\uFEFF").toByteArray()); file.finishWrite(output) }
                    catch (issue: java.io.IOException) { file.failWrite(output); throw issue }
                    val ids = store.getStringSet("books",emptySet()).orEmpty() + key
                    if (!store.edit().putStringSet("books",ids).putString(key + ":title",chosenTitle.ifBlank { label.take(160) })
                        .putString(key + ":author",chosenAuthor).putString(key + ":language",chosenLanguage)
                        .putLong(key + ":imported",System.currentTimeMillis()).commit()) {
                        file.delete(); throw java.io.IOException("Library metadata unavailable")
                    }
                    key
                }
            }
            busy = false
            imported.onSuccess { key ->
                vm.openChild(ChildPage(ChildKind.READING_LIBRARY, key, 2))
            }.onFailure { message = "Choose a readable UTF-8 text file up to 256 KB." }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (route.index) {
            0 -> {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("THE PERSONAL LIBRARY",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.4.sp)
                    Text("Volumes waiting to be opened",color = ink,fontFamily = DisplayFontFamily,fontSize = 26.sp)
                    ChildParagraph("Return to your own books, revisit a marked passage, or bring a new manuscript into your library.",ink)
                    Button(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,index = 1)) },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Bring a book or document") }
                    OutlinedTextField(shelfQuery,{ shelfQuery = it.take(160) },label = { Text("Find a volume") },singleLine = true,modifier = Modifier.fillMaxWidth())
                    StudioLanguagePicker("Shelf",shelfFilter,listOf("All books","Recently opened","Bookmarked").map { StudioLanguage(it,it) },"",ink,accent) { shelfFilter = it }
                    StudioLanguagePicker("Language",languages.firstOrNull { it.code == shelfLanguage }?.name ?: "All languages",languages,"All languages",ink,accent) { shelfLanguage = it }
                    val books = store.getStringSet("books",emptySet()).orEmpty().mapNotNull { key ->
                        if (!key.matches(Regex("[0-9a-f-]{36}"))) null
                        else store.getString(key + ":title",null)?.let { key to it }
                    }.filter { (key,name) ->
                        name.contains(shelfQuery.trim(),true) &&
                        (shelfLanguage.isEmpty() || store.getString(key + ":language","") == shelfLanguage) &&
                        (shelfFilter != "Recently opened" || store.getLong(key + ":opened",0) > 0) &&
                        (shelfFilter != "Bookmarked" || store.getStringSet(key + ":marks",emptySet()).orEmpty().isNotEmpty())
                    }.sortedWith(compareByDescending<Pair<String,String>> { store.getLong(it.first + ":opened",0) }.thenBy { it.second.lowercase() })
                    if (books.isEmpty()) ChildParagraph("No volumes on this shelf. Import a UTF-8 text file or change the filters.",ink)
                    books.forEach { (key,name) ->
                        val available = java.io.File(root,key).isFile
                        val code = store.getString(key + ":language","").orEmpty()
                        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(14.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(name,color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                            Text((languages.firstOrNull { it.code == code }?.name ?: "Language not specified") + " · " + if (available) "Local text" else "File unavailable",color = accent,fontSize = 12.sp)
                            ChildParagraph("Reading position: section " + (store.getInt(key + ":page",0)+1) + " · " + store.getStringSet(key + ":marks",emptySet()).orEmpty().size + " bookmarks",ink)
                            Button(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,key,2)) },modifier = Modifier.fillMaxWidth()) { Text("Open volume") }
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
                    OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,index = 5)) },modifier = Modifier.fillMaxWidth()) { Text("Parallel reading") }
                    OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,index = 7)) },modifier = Modifier.fillMaxWidth()) { Text("Reading preferences") }
                }
            }
            1 -> {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("THE ACQUISITION SHELF",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                    Text("Bring a volume into the library",color = ink,fontFamily = DisplayFontFamily,fontSize = 25.sp)
                    ChildParagraph("Choose a UTF-8 plain-text book or manuscript, up to 256 KiB. Lexora keeps a local copy; the original file is not edited.",ink)
                    Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(importTitle,{ importTitle = it.take(160) },enabled = !busy,label = { Text("Title (optional, defaults to filename)") },modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(importAuthor,{ importAuthor = it.take(160) },enabled = !busy,label = { Text("Author (if known)") },modifier = Modifier.fillMaxWidth())
                        if (!busy) StudioLanguagePicker("Text language",languages.firstOrNull { it.code == importLanguage }?.name ?: "Not specified",languages,"Not specified",ink,accent) { importLanguage = it }
                        ChildParagraph("Language is supplied by you. No automatic book-language detection is currently available.",ink)
                    }
                    ChildParagraph("Destination: your personal reading shelf · " + store.getStringSet("books",emptySet()).orEmpty().size + " of 100 volumes",ink)
                    Button(enabled = !busy && store.getStringSet("books",emptySet()).orEmpty().size < 100,onClick = { picker.launch(arrayOf("text/plain")) },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Choose a text file") }
                    if (busy) { androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth()); ChildParagraph("Reading and saving the local copy…",ink) }
                    if (message.isNotEmpty()) ChildParagraph(message,ink)
                    ChildParagraph("PDF, EPUB, DOCX and protected ebooks are not supported by this importer. Export an authorized plain-text copy first.",ink)
                }
            }
            else -> if (id == null || title == null || sections.isEmpty()) {
                ChildParagraph("This document could not be opened.", ink)
            } else {
                val position = index.coerceIn(sections.indices)
                androidx.compose.runtime.LaunchedEffect(id,route.index) {
                    index = store.getInt(id + ":page",0).coerceIn(sections.indices)
                    if (route.index == 3) store.edit().putLong(id + ":opened",System.currentTimeMillis()).apply()
                }
                fun move(to: Int) {
                    index = to
                    store.edit().putInt(id + ":page", to).apply()
                }
                val volumeTitle = title ?: "Untitled volume"
                Text(volumeTitle, color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
                ChildParagraph("Section ${position + 1} of ${sections.size}", ink)
                if (route.index == 6) {
                    BookPassageNotes(vm, id, volumeTitle, sections, store, ink)
                } else if (route.index == 2) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("THE VOLUME RECORD",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                        ChildParagraph(author.ifBlank { "Author not recorded" },ink)
                        ChildParagraph((languages.firstOrNull { it.code == bookLanguage }?.name ?: "Language not specified") + " · UTF-8 text",ink)
                        ChildParagraph(java.io.File(root,id).length().toString() + " bytes · " + sections.size + " reading sections",ink)
                        Text("Reading position",color = ink,fontFamily = DisplayFontFamily,fontSize = 20.sp)
                        androidx.compose.material3.LinearProgressIndicator(progress = (position+1).toFloat()/sections.size,modifier = Modifier.fillMaxWidth(),color = accent)
                        ChildParagraph("Section " + (position+1) + " of " + sections.size + " · position, not mastery",ink)
                        Button(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,3)) },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Continue reading") }
                        OutlinedButton(onClick = { move(0); vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,3)) },modifier = Modifier.fillMaxWidth()) { Text("Read from the beginning") }
                        OutlinedTextField(jumpQuery,{ jumpQuery = it.filter { c -> c in '0'..'9' }.take(7) },label = { Text("Go to section (1–" + sections.size + ")") },singleLine = true,modifier = Modifier.fillMaxWidth())
                        val jump = jumpQuery.toIntOrNull()?.takeIf { it in 1..sections.size }
                        OutlinedButton(enabled = jump != null,onClick = { jump?.let { move(it-1); vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,3)) } },modifier = Modifier.fillMaxWidth()) { Text("Open selected section") }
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
                        ChildParagraph("Plain-text files have reading sections rather than verified chapter metadata. Language settings guide dictionary lookup.",ink)
                    }
                    TextButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, 6)) }) { Text("Highlights and notes") }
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
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(enabled = position > 0,onClick = { move(position-1) }) { Text("Previous") }
                            TextButton(enabled = position < sections.lastIndex,onClick = { move(position+1) }) { Text("Next") }
                        }
                        androidx.compose.material3.LinearProgressIndicator(progress = (position+1).toFloat()/sections.size,modifier = Modifier.fillMaxWidth(),color = accent)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { largeType = !largeType; store.edit().putBoolean("largeType",largeType).apply() }) { Text(if (largeType) "Smaller text" else "Larger text") }
                            TextButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,index = 7)) }) { Text("Reading settings") }
                        }
                        BasicTextField(value = TextFieldValue(passage,selection),onValueChange = { selection = it.selection },readOnly = true,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            textStyle = TextStyle(color = ink,fontFamily = LongFontFamily,fontSize = if (largeType) 23.sp else 18.sp,
                                lineHeight = ((if (largeType) 34 else 28) + if (openLineSpacing) 6 else 0).sp))
                        if (selected.isNotBlank()) {
                            Text("In the margin",color = accent,fontFamily = DisplayFontFamily,fontSize = 20.sp)
                            ChildParagraph(selected.take(120) + if (selected.length > 120) "…" else "",ink)
                            OutlinedButton(onClick = {
                                vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = selected,index = 5,sourceCode = bookLanguage))
                            },modifier = Modifier.fillMaxWidth()) { Text("Look up selected words") }
                            OutlinedButton(onClick = {
                                vm.openChild(ChildPage(ChildKind.READING_LIBRARY,key = selected,index = 4,sourceCode = bookLanguage))
                            },modifier = Modifier.fillMaxWidth()) { Text("Explore selected passage") }
                            TextButton(onClick = { clipboard.setText(AnnotatedString(selected)); message = "Selection copied." }) { Text("Copy selection") }
                        } else ChildParagraph("Touch and hold a word to bring its meaning into the margin.",ink)
                        OutlinedButton(onClick = {
                            val key = position.toString()
                            savedSections = if (key in savedSections) savedSections - key else savedSections + key
                            store.edit().putStringSet(id + ":marks",savedSections).apply()
                        },modifier = Modifier.fillMaxWidth()) { Text(if (position.toString() in savedSections) "Remove bookmark" else "Bookmark section") }
                        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,6)) },modifier = Modifier.fillMaxWidth()) { Text("Highlights and notes") }
                        OutlinedButton(onClick = {
                            vm.openChild(ChildPage(ChildKind.READING_LIBRARY,passage,index = 4,sourceCode = bookLanguage))
                        },modifier = Modifier.fillMaxWidth()) { Text("Explore this passage") }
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
        AlertDialog(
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
                            .remove(id + ":title").remove(id + ":opened").remove(id + ":language").remove(id + ":author").remove(id + ":imported").remove(id + ":page").remove(id + ":marks").remove(id + ":readingNotes").apply()
                        vm.navigateBack()
                    }
                }) { Text("Remove") }
            },
        )
    }
}

@Composable
internal fun PassageForm(vm: LexiconViewModel, initial: String, ink: Color, sourceCode: String? = null) {
    val clipboard = LocalClipboardManager.current
    var passage by rememberSaveable { mutableStateOf(initial) }
    var submitted by rememberSaveable { mutableStateOf("") }
    val sourceName = sourceCode?.takeIf { it.isNotBlank() }?.let { code ->
        vm.uiState.value.catalogInfo?.languages?.firstOrNull { it.code == code }?.name
            ?: if (code == "en") "English" else com.lexicon.data.LexiconData.thirtySixLanguages.firstOrNull { it.second == code }?.first
    }
    val terms = remember(submitted,sourceName) {
        Regex("[\\p{L}][\\p{L}\\p{M}'’\\-]*").findAll(submitted).map { it.value }
            .filter { it.length >= 4 }.distinctBy { it.lowercase() }.take(16)
            .flatMap { word -> vm.translationEntries(word,sourceName).filter { it.definitions.isNotEmpty() }.take(4).asSequence() }
            .distinctBy { it.id }.toList()
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChildParagraph("Find recorded meanings for words in a passage.", ink)
        OutlinedTextField(passage, { passage = it.take(4096); submitted = "" }, label = { Text("Passage") },
            minLines = 4, maxLines = 12, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = { clipboard.getText()?.text?.let { passage = it.take(4096); submitted = "" } }) {
            Text("Paste passage")
        }
        Button(onClick = { submitted = passage.trim() }, enabled = passage.isNotBlank()) { Text("Find word meanings") }
        if (submitted.isNotEmpty() && terms.isEmpty()) ChildParagraph("No offline entries found for these words.", ink)
        terms.forEach { entry ->
            Text(entry.word, color = ink, fontFamily = DisplayFontFamily, fontSize = 17.sp)
            ChildParagraph(entry.language + " · " + entry.partOfSpeechLabel,ink)
            entry.definitions.forEach { ChildParagraph(it,ink) }
            TextButton(onClick = { vm.openWord(entry) }) { Text("Open word entry") }
        }
    }
}

@Composable
internal fun ParallelReadingForm(vm: LexiconViewModel, ink: Color) {
    val clipboard = LocalClipboardManager.current
    var original by rememberSaveable { mutableStateOf("") }
    var translation by rememberSaveable { mutableStateOf("") }
    var reading by rememberSaveable { mutableStateOf(false) }
    var index by rememberSaveable { mutableStateOf(0) }
    val source = original.lineSequence().filter { it.isNotBlank() }.toList()
    val target = translation.lineSequence().filter { it.isNotBlank() }.toList()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!reading) {
            ChildParagraph("Paste two versions of a text. Put matching paragraphs on matching lines.", ink)
            OutlinedTextField(original, { original = it.take(16_000) }, label = { Text("Original") },
                minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { original = clipboard.getText()?.text?.take(16_000) ?: original }) { Text("Paste original") }
            OutlinedTextField(translation, { translation = it.take(16_000) }, label = { Text("Translation") },
                minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { translation = clipboard.getText()?.text?.take(16_000) ?: translation }) { Text("Paste translation") }
            Button(enabled = source.isNotEmpty() && source.size == target.size, onClick = { index = 0; reading = true }) {
                Text("Read in parallel")
            }
            if (source.isNotEmpty() && target.isNotEmpty() && source.size != target.size) {
                ChildParagraph("The two versions need the same number of paragraphs.", ink)
            }
        } else if (index in source.indices && index in target.indices) {
            ChildParagraph("Paragraph ${index + 1} of ${source.size}", ink)
            Text("Original", color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
            SelectionContainer { ChildParagraph(source[index], ink) }
            Text("Translation", color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
            SelectionContainer { ChildParagraph(target[index], ink) }
            Row {
                TextButton(enabled = index > 0, onClick = { index-- }) { Text("Previous") }
                TextButton(enabled = index < source.lastIndex, onClick = { index++ }) { Text("Next") }
                TextButton(onClick = { reading = false }) { Text("Edit texts") }
            }
            TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 5)) }) {
                Text("Look up selected text")
            }
        }
    }
}

@Composable
internal fun ReaderPreferencesForm(ink: Color) {
    val context = LocalContext.current
    val store = remember(context) { context.getSharedPreferences("reader_library", android.content.Context.MODE_PRIVATE) }
    var large by remember { mutableStateOf(store.getBoolean("largeType", false)) }
    var spacious by remember { mutableStateOf(store.getBoolean("openLineSpacing", false)) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = {
            large = !large
            store.edit().putBoolean("largeType", large).apply()
        }) { Text(if (large) "Text size: Large" else "Text size: Standard") }
        OutlinedButton(onClick = {
            spacious = !spacious
            store.edit().putBoolean("openLineSpacing", spacious).apply()
        }) { Text(if (spacious) "Line spacing: Spacious" else "Line spacing: Standard") }
        Text("The lane wound quietly towards the river.", color = ink, fontFamily = LongFontFamily,
            fontSize = if (large) 23.sp else 17.sp, lineHeight = ((if (large) 34 else 27) + if (spacious) 6 else 0).sp)
    }
}

@Composable
private fun BookPassageNotes(vm: LexiconViewModel, id: String, title: String, sections: List<String>,
                             store: android.content.SharedPreferences, ink: Color) {
    val key = id + ":readingNotes"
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChildParagraph("Notes and bookmarked sections · " + title, ink)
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
}
