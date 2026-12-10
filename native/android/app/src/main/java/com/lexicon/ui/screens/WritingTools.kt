package com.lexicon.ui.screens

import com.lexicon.data.OcrScript

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import com.lexicon.data.StudioLanguage
import com.lexicon.data.LexiconData
import com.lexicon.ui.theme.LongFontFamily
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.sp
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.NoteCategory
import com.lexicon.ui.theme.DisplayFontFamily
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.ImportedReadingText
import com.lexicon.data.importReadingText
import com.lexicon.data.readingDocumentMimeTypes
import com.lexicon.data.DocumentImportFailure
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DRAFT_LIMIT = 16000
private fun draftPrefix(text: String, limit: Int): String {
    val cut = text.take(limit)
    return if (cut.lastOrNull()?.isHighSurrogate() == true) cut.dropLast(1) else cut
}

@Composable
internal fun WritingDraftForm(vm: LexiconViewModel, route: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val store = remember(context) { WritingDeskStore(context) }
    val existing = remember(route) { if (route.index == 1) store.load().firstOrNull { it.id == route.key } else null }
    if (route.index == 1 && existing == null) {
        ChildParagraph("This saved manuscript is unavailable. Return to the writing room.",ink)
        return
    }
    var id by rememberSaveable { mutableStateOf(existing?.id ?: java.util.UUID.randomUUID().toString()) }
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(existing?.body ?: draftPrefix(route.key,DRAFT_LIMIT)))
    }
    var language by rememberSaveable { mutableStateOf(existing?.language ?: route.sourceCode ?: "en") }
    var savedTitle by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var savedBody by rememberSaveable { mutableStateOf(existing?.body.orEmpty()) }
    var savedLanguage by rememberSaveable { mutableStateOf(existing?.language ?: language) }
    var wasSaved by rememberSaveable { mutableStateOf(existing != null) }
    var status by rememberSaveable { mutableStateOf(if (route.index == 0 && route.key.length > DRAFT_LIMIT)
        "The opening text exceeded the editor limit. Only its first 16,000 text units were loaded." else "") }
    var undo by remember { mutableStateOf(listOf<TextFieldValue>()) }
    var redo by remember { mutableStateOf(listOf<TextFieldValue>()) }
    val scope = rememberCoroutineScope()
    var pendingFile by remember { mutableStateOf<Pair<String,ImportedReadingText>?>(null) }
    var exportPayload by remember { mutableStateOf<String?>(null) }
    var fileBusy by remember { mutableStateOf(false) }
    var pdfScript by rememberSaveable { mutableStateOf(OcrScript.LATIN.name) }
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) } +
            listOf(StudioLanguage("en","English")) + LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) })
            .distinctBy { it.code }.sortedBy { it.name }
    }
    val start = minOf(field.selection.start,field.selection.end).coerceIn(0,field.text.length)
    val end = maxOf(field.selection.start,field.selection.end).coerceIn(start,field.text.length)
    val selected = field.text.substring(start,end)
    val dirty = !wasSaved || title != savedTitle || field.text != savedBody || language != savedLanguage
    val wordCount = remember(field.text) { field.text.splitToSequence(Regex("\\s+")).count { it.isNotBlank() } }
    fun change(value: TextFieldValue) {
        if (value.text.length > DRAFT_LIMIT) {
            status = "The manuscript limit is 16,000 text units. The previous text is unchanged."
            return
        }
        if (value.text != field.text) { undo = (undo + field).takeLast(24); redo = emptyList(); status = "" }
        field = value
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || fileBusy) return@rememberLauncherForActivityResult
        val requestedScript = OcrScript.valueOf(pdfScript)
        fileBusy = true; status = ""; pendingFile = null
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val label = context.contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }.orEmpty().ifBlank { "Imported manuscript" }
                    val imported = importReadingText(context,uri,label,requestedScript)
                    if (imported.text.length > DRAFT_LIMIT) throw DocumentImportFailure("The extracted text exceeds the 16,000-text-unit editor limit. No existing text has changed.")
                    draftPrefix(label,160) to imported
                }
            }
            fileBusy = false
            loaded.onSuccess { pendingFile = it }.onFailure {
                status = (it as? DocumentImportFailure)?.message ?: "The file could not be opened. Your manuscript is unchanged."
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val text = exportPayload
        exportPayload = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (text == null) { status = "Export was interrupted. Start it again."; return@rememberLauncherForActivityResult }
        fileBusy = true
        scope.launch {
            val written = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri,"wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        ?: error("No writable stream")
                }.isSuccess
            }
            fileBusy = false
            status = if (written) "Text file exported." else "The text file could not be written. Your manuscript is unchanged."
        }
    }
    fun save(): Boolean {
        if (field.text.isBlank() && title.isBlank()) { status = "Write a title or a passage first."; return false }
        val ok = store.save(DeskDraft(id,title,field.text,language,System.currentTimeMillis()))
        if (ok) {
            wasSaved = true; savedTitle = title; savedBody = field.text; savedLanguage = language
            status = "Manuscript saved on this device."
        } else status = "The manuscript could not be saved. Check whether the writing desk is full."
        return ok
    }
    fun inspect(index: Int) {
        val text = selected.ifBlank { field.text }
        if (text.isNotBlank()) vm.openChild(ChildPage(ChildKind.WRITING_STUDIO,key = text,index = index,sourceCode = language))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TranslationWorkshopArtwork(TranslationMotif.notes, accent, card)
        Text("AN OPEN MANUSCRIPT",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        ChildParagraph(if (dirty) "Unsaved changes · Save your manuscript before leaving the desk." else "Saved manuscript",ink)
        StudioLanguagePicker("Writing language",languages.firstOrNull { it.code == language }?.name ?: "Unspecified",languages,"",ink,accent) { language = it }
        LocalLanguageSuggestions(field.text,languages,ink){language=it}
        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title,{ title = draftPrefix(it,160) },label = { Text("Manuscript title") },singleLine = true,
                modifier = Modifier.fillMaxWidth(),textStyle = TextStyle(fontFamily = DisplayFontFamily,fontSize = 23.sp,color = ink,lineHeight = 34.sp,lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None)))
            OutlinedTextField(field,::change,label = { Text("Your own words") },minLines = 9,maxLines = 22,
                modifier = Modifier.fillMaxWidth(),textStyle = TextStyle(fontFamily = LongFontFamily,fontSize = 18.sp,lineHeight = 34.sp,color = ink,lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None)))
            Text("$wordCount whitespace-delimited words · " + field.text.length + " / 16,000 text units",color = accent,fontSize = 12.sp)
            Row {
                TextButton(enabled = undo.isNotEmpty(),onClick = {
                    redo = (redo + field).takeLast(24); field = undo.last(); undo = undo.dropLast(1); status = ""
                }) { Text("Undo") }
                TextButton(enabled = redo.isNotEmpty(),onClick = {
                    undo = (undo + field).takeLast(24); field = redo.last(); redo = redo.dropLast(1); status = ""
                }) { Text("Redo") }
                TextButton(onClick = {
                    val pasted = clipboard.getText()?.text.orEmpty()
                    val next = field.text.replaceRange(start,end,pasted)
                    change(TextFieldValue(next,TextRange(start + pasted.length)))
                }) { Text("Paste") }
            }
        }
        Text("Bring a written leaf",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        if (!fileBusy) OcrScriptPicker("PDF printed script",pdfScript,ink,accent) { pdfScript = it }
        OutlinedButton(enabled = !fileBusy && pendingFile == null,onClick = {
            runCatching { importer.launch(readingDocumentMimeTypes) }.onFailure { status = "The document picker could not open." }
        },modifier = Modifier.fillMaxWidth()) { Text("Import a document") }
        if (fileBusy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        pendingFile?.let { (filename,document) ->
            ChildParagraph(filename + " · " + document.description,ink)
            ChildParagraph("Review this extracted text. The existing manuscript will only change if you insert it. The source file is untouched.",ink)
            SelectionContainer { Text(draftPrefix(document.text,1800),color = ink,fontFamily = LongFontFamily,fontSize = 17.sp) }
            if (document.text.length > 1800) ChildParagraph("Preview shows the first 1,800 text units; insertion uses the entire extracted passage.",ink)
            val fits = field.text.length - (end-start) + document.text.length <= DRAFT_LIMIT
            if (!fits) ChildParagraph("This text would exceed the editor limit. Select a larger replacement range or shorten the current manuscript.",ink)
            Button(enabled = fits && !fileBusy,onClick = {
                val next = field.text.replaceRange(start,end,document.text)
                change(TextFieldValue(next,TextRange(start+document.text.length)))
                if (title.isBlank()) title = filename
                pendingFile = null
                status = "Imported text inserted. Save the manuscript to keep it."
            },modifier = Modifier.fillMaxWidth()) { Text(if (end > start) "Replace selected text" else "Insert at cursor") }
            TextButton(onClick = { pendingFile = null }) { Text("Discard extracted text") }
        }
        Button(enabled = field.text.isNotBlank() || title.isNotBlank(),onClick = { save() },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Save manuscript") }
        if (status.isNotBlank()) ChildParagraph(status,ink)
        Text("Words in the margin",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        if (selected.isNotBlank()) ChildParagraph("Selected: " + selected.take(120) + if (selected.length > 120) "…" else "",ink)
        else ChildParagraph("Touch and hold a word or passage to select it for dictionary help.",ink)
        OutlinedButton(enabled = selected.isNotBlank() && selected.length <= 4096,onClick = {
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = selected,index = 5,sourceCode = language))
        },modifier = Modifier.fillMaxWidth()) { Text("Explore selected words") }
        OutlinedButton(enabled = selected.isNotBlank(),onClick = { clipboard.setText(AnnotatedString(selected)); status = "Selection copied." },
            modifier = Modifier.fillMaxWidth()) { Text("Copy selection") }
        Text("The editor's annotations",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        if (language != "en") ChildParagraph("The current wording rules cover English only. Your original language remains unchanged.",ink)
        listOf(1 to "Review tone",2 to "Check punctuation and spacing",3 to "Explore clearer wording").forEach { (index,label) ->
            OutlinedButton(enabled = field.text.isNotBlank() && language == "en",onClick = { inspect(index) },modifier = Modifier.fillMaxWidth()) { Text(label) }
        }
        OutlinedButton(enabled = field.text.isNotBlank(),onClick = { inspect(7) },modifier = Modifier.fillMaxWidth()) { Text("Find dictionary alternatives") }
        ChildParagraph("Editorial tools create separate suggestions. They never overwrite this manuscript automatically.",ink)
        Text("Keep or carry your words",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        OutlinedButton(enabled = field.text.isNotBlank(),onClick = {
            vm.addNote(NoteCategory.PERSONAL,title.trim().ifEmpty { "Untitled manuscript" },field.text).let { vm.openChild(ChildPage(ChildKind.NOTE,it.id)) }
        },modifier = Modifier.fillMaxWidth()) { Text("Keep a separate copy in Notes") }
        OutlinedButton(enabled = field.text.isNotBlank() && !fileBusy,onClick = {
            exportPayload = field.text
            val filename = title.trim().replace(Regex("[^\\p{L}\\p{N} _-]"),"_").take(80).ifBlank { "lexora-manuscript" }
            runCatching { exporter.launch(filename + ".txt") }.onFailure { exportPayload = null; status = "The document picker could not open." }
        },modifier = Modifier.fillMaxWidth()) { Text("Export as text file") }
        OutlinedButton(enabled = field.text.isNotBlank(),onClick = { clipboard.setText(AnnotatedString(field.text)); status = "Manuscript copied." },modifier = Modifier.fillMaxWidth()) { Text("Copy manuscript") }
        OutlinedButton(enabled = field.text.isNotBlank(),onClick = {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(Intent.EXTRA_TEXT,field.text)
            },"Share manuscript"))
        },modifier = Modifier.fillMaxWidth()) { Text("Share manuscript") }
        OutlinedButton(enabled = field.text.isNotBlank() || title.isNotBlank(),onClick = {
            if (save()) vm.navigateBack()
        },modifier = Modifier.fillMaxWidth()) { Text("Save and return") }
    }
}

internal data class EditorialMark(val start: Int,val end: Int,val original: String,val replacement: String,val label: String,val reason: String) {
    val id: String get() = "$start:$end:$label"
}
private data class EditorialRule(val phrase: String,val replacement: String,val reason: String)
private val formalRules = listOf(
    EditorialRule("can't","cannot","An expanded contraction may suit formal prose."),
    EditorialRule("don't","do not","An expanded contraction may suit formal prose."),
    EditorialRule("won't","will not","An expanded contraction may suit formal prose."),
    EditorialRule("isn't","is not","An expanded contraction may suit formal prose."),
    EditorialRule("aren't","are not","An expanded contraction may suit formal prose."),
    EditorialRule("haven't","have not","An expanded contraction may suit formal prose."),
    EditorialRule("couldn't","could not","An expanded contraction may suit formal prose."),
    EditorialRule("wouldn't","would not","An expanded contraction may suit formal prose."),
    EditorialRule("shouldn't","should not","An expanded contraction may suit formal prose."),
    EditorialRule("wasn't","was not","An expanded contraction may suit formal prose."),
    EditorialRule("weren't","were not","An expanded contraction may suit formal prose."),
    EditorialRule("doesn't","does not","An expanded contraction may suit formal prose."),
    EditorialRule("didn't","did not","An expanded contraction may suit formal prose."),
    EditorialRule("hasn't","has not","An expanded contraction may suit formal prose."),
    EditorialRule("hadn't","had not","An expanded contraction may suit formal prose."),
    EditorialRule("mustn't","must not","An expanded contraction may suit formal prose."))
private val conversationalRules = listOf(
    EditorialRule("approximately","about","A shorter familiar equivalent; check precision in technical contexts."),
    EditorialRule("inquire","ask","A more conversational alternative; check the intended sense."),
    EditorialRule("commence","begin","A familiar alternative to this formal verb."),
    EditorialRule("subsequently","afterwards","A less formal alternative when describing sequence."),
    EditorialRule("utilise","use","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("utilize","use","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("assistance","help","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("endeavour","try","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("endeavor","try","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("terminate","end","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("purchase","buy","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("reside","live","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("ascertain","find out","A familiar alternative; confirm the intended sense and register."))
private val clarityRules = listOf(
    EditorialRule("in order to","to","The shorter phrase often expresses the same purpose."),
    EditorialRule("at this point in time","now","A shorter expression for the present moment."),
    EditorialRule("due to the fact that","because","A shorter expression of cause; check the sentence."),
    EditorialRule("in the event that","if","A shorter conditional expression."),
    EditorialRule("prior to","before","A shorter expression of time or order."),
    EditorialRule("subsequent to","after","A shorter expression of time or order."),
    EditorialRule("with regard to","regarding","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("for the purpose of","for","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("in spite of the fact that","although","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("on the grounds that","because","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("at a later date","later","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("a period of time","a period","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("in the near future","soon","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("in relation to","about","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("make a decision","decide","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("give consideration to","consider","A shorter expression may preserve the meaning in context. Review before accepting."))

private data class GrammarRule(val phrase: String, val replacement: String, val label: String, val reason: String)
private val grammarRules = listOf(
    GrammarRule("could of","could have","Possible auxiliary verb error","After the modal 'could', the perfect auxiliary is 'have', not 'of'. Review dialect and dialogue."),
    GrammarRule("would of","would have","Possible auxiliary verb error","After 'would', the perfect auxiliary is 'have'."),
    GrammarRule("should of","should have","Possible auxiliary verb error","After 'should', the perfect auxiliary is 'have'."),
    GrammarRule("must of","must have","Possible auxiliary verb error","After 'must', the perfect auxiliary is 'have'."),
    GrammarRule("might of","might have","Possible auxiliary verb error","After 'might', the perfect auxiliary is 'have'."),
    GrammarRule("may of","may have","Possible auxiliary verb error","After 'may', the perfect auxiliary is 'have'."),
    GrammarRule("more better","better","Possible double comparative","In standard English, 'better' already expresses comparison. Preserve deliberate dialect."),
    GrammarRule("more worse","worse","Possible double comparative","In standard English, 'worse' already expresses comparison."),
    GrammarRule("most easiest","easiest","Possible double superlative","'Easiest' already expresses the superlative."),
    GrammarRule("most hardest","hardest","Possible double superlative","'Hardest' already expresses the superlative."),
    GrammarRule("between you and I","between you and me","Possible pronoun case","Standard English ordinarily uses the object form after the preposition 'between'.")
)

/** Exclude complete fenced code blocks, inline code, and paired quotations from proposed edits. */
private fun protectedEditorialRanges(text: String): List<IntRange> {
    val ranges = mutableListOf<IntRange>()
    var fenceStart: Int? = null
    var fenceChar = ' '
    var fenceSize = 0
    var cursor = 0
    for (line in text.split('\n')) {
        val trimmed = line.trimStart()
        val first = trimmed.firstOrNull()
        val size = if (first == '`' || first == '~') trimmed.takeWhile { it == first }.length else 0
        val start = fenceStart
        if (start != null) {
            if (first == fenceChar && size >= fenceSize && trimmed.drop(size).isBlank()) {
                ranges.add(start until (cursor + line.length))
                fenceStart = null
            }
        } else if (size >= 3 && first != null) {
            fenceStart = cursor; fenceChar = first; fenceSize = size
        }
        cursor += line.length + 1
    }
    fenceStart?.let { ranges.add(it until text.length) }
    val literal = Regex("(?m)`+[^`\\r\\n]+`+|\"[^\"\\r\\n]*\"|“[^”]*”|‘[^’]*’")
    ranges.addAll(literal.findAll(text).map { it.range })
    return ranges
}

internal fun editorialMarks(text: String,mode: Int,style: String): List<EditorialMark> {
    val marks = mutableListOf<EditorialMark>()
    // Avoid proposing changes to entire code-like lines and literal web/email addresses.
    val protected = Regex("(?m)^(?:[ \\t]{4,}|\\t|[ \\t]*\u0060\u0060\u0060).*$|(?i:https?://\\S+|www\\.\\S+|[\\w.+-]+@[\\w.-]+\\.[\\w-]+)")
        .findAll(text).map { it.range }.toList() + protectedEditorialRanges(text)
    fun add(match: MatchResult,replacement: String,label: String,reason: String) {
        if (match.value == replacement || protected.any { match.range.first <= it.last && match.range.last >= it.first }) return
        marks.add(EditorialMark(match.range.first,match.range.last + 1,match.value,replacement,label,reason))
    }
    fun preserveCase(value: String, replacement: String): String = when {
        value.all { !it.isLetter() || it.isUpperCase() } -> replacement.uppercase(java.util.Locale.ROOT)
        value.firstOrNull()?.isUpperCase() == true -> replacement.replaceFirstChar { it.titlecase(java.util.Locale.ROOT) }
        else -> replacement
    }
    if (mode == 2) {
        grammarRules.forEach { rule ->
            Regex("(?<![\\p{L}\\p{M}\\p{N}_])" + Regex.escape(rule.phrase) + "(?![\\p{L}\\p{M}\\p{N}_])",RegexOption.IGNORE_CASE)
                .findAll(text).forEach { match -> add(match,preserveCase(match.value,rule.replacement),rule.label,rule.reason) }
        }
        Regex("(?<=[^\\s]) {2,}(?=[^\\s])").findAll(text).forEach { add(it," ","Extra spacing","A single space is customary between prose words. Keep intentional alignment.") }
        Regex("(?<=[\\p{L}\\p{N}]) +(?=[,;!?])").findAll(text).forEach { add(it,"","Punctuation spacing","English prose usually has no space before this punctuation.") }
        Regex("(?m)(?<=[^\\s]) +(?=\\r?$)").findAll(text).forEach { add(it,"","Trailing space","A trailing space is often unnecessary. Keep intentional line-break formatting.") }
        Regex("(?i)(?<![\\p{L}\\p{M}\\p{N}])([a-z]+) +\\1(?![\\p{L}\\p{M}\\p{N}])").findAll(text).forEach {
            add(it,it.groupValues[1],"Repeated word","This may be an accidental repetition. Some repeated words are grammatical or deliberate.")
        }
    } else {
        val rules = when {
            mode == 3 || style == "Concise" -> clarityRules
            style == "Formal" || style == "Academic" -> formalRules
            style == "Conversational" || style == "Friendly" -> conversationalRules
            else -> emptyList()
        }
        rules.forEach { rule ->
            val phrase = Regex.escape(rule.phrase).replace("'","\\E['’]\\Q")
            Regex("(?<![\\p{L}\\p{M}\\p{N}_])" + phrase + "(?![\\p{L}\\p{M}\\p{N}_])",RegexOption.IGNORE_CASE)
                .findAll(text).forEach { match ->
                    val replacement = when {
                        match.value.all { !it.isLetter() || it.isUpperCase() } -> rule.replacement.uppercase(java.util.Locale.ROOT)
                        match.value.first().isUpperCase() -> rule.replacement.replaceFirstChar { it.titlecase(java.util.Locale.ROOT) }
                        else -> rule.replacement
                    }
                    add(match,replacement,if (mode == 3) "Clarity" else "Wording",rule.reason)
                }
        }
    }
    val output = mutableListOf<EditorialMark>()
    marks.sortedWith(compareBy<EditorialMark> { it.start }.thenByDescending { it.end }).forEach {
        if (output.lastOrNull()?.end?.let { end -> end > it.start } != true) output.add(it)
    }
    return output.take(150)
}

internal fun editorialPreview(original: String,marks: List<EditorialMark>,accepted: Set<String>): String {
    var result = original
    marks.filter { it.id in accepted }.sortedByDescending { it.start }.forEach {
        if (it.start >= 0 && it.end <= result.length && result.substring(it.start,it.end) == it.original)
            result = result.replaceRange(it.start,it.end,it.replacement)
    }
    return result
}

private fun editorialPurpose(mode: Int): String = when (mode) {
    1 -> "Compare recorded wording alternatives. Your tone and intention remain yours."
    2 -> "Read the manuscript with marginal notes. Review common grammatical constructions, punctuation and repetition. This rule-based review is not a comprehensive grammar checker."
    else -> "Look for shorter familiar English expressions. Preserve deliberate rhythm, imagery and meaning."
}
private fun toneGuidance(style: String): String = when (style) {
    "Formal" -> "Use precise wording and a respectful register; expand contractions only where appropriate."
    "Conversational" -> "Prefer familiar language and natural phrasing."
    "Friendly" -> "Use a personal greeting, warmth and considerate phrasing; review the familiar-word suggestions."
    "Concise" -> "Remove unnecessary repetition and retain every material fact."
    "Academic" -> "Distinguish evidence from interpretation; keep technical vocabulary and qualifications."
    "Confident" -> "State the central point plainly without adding certainty the evidence does not support."
    "Persuasive" -> "Give reasons and a clear request without inventing evidence."
    "Expressive" -> "Choose imagery and rhythm that fit your own voice."
    else -> "Keep the natural rhythm of the original."
}

@Composable
internal fun WritingRevisionForm(vm: LexiconViewModel, page: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    var original by rememberSaveable { mutableStateOf(draftPrefix(page.key,DRAFT_LIMIT)) }
    var style by rememberSaveable { mutableStateOf("Formal") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var accepted by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var rejected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var status by rememberSaveable { mutableStateOf("") }
    var shown by rememberSaveable { mutableStateOf(12) }
    val clipboard = LocalClipboardManager.current
    val english = page.sourceCode.isNullOrBlank() || page.sourceCode == "en"
    val marks = remember(original,page.index,style,submitted) { if (submitted && english) editorialMarks(original,page.index,style) else emptyList() }
    val preview = remember(original,marks,accepted) { editorialPreview(original,marks,accepted.toSet()) }
    fun reset() { submitted = false; accepted = arrayListOf(); rejected = arrayListOf(); shown = 12; status = "" }
    fun change(value: String) {
        if (value.length > DRAFT_LIMIT) status = "Choose a passage of up to 16,000 text units."
        else { original = value; reset() }
    }
    fun decide(mark: EditorialMark,accept: Boolean) {
        accepted = ArrayList(accepted.filterNot { it == mark.id } + if (accept) listOf(mark.id) else emptyList())
        rejected = ArrayList(rejected.filterNot { it == mark.id } + if (!accept) listOf(mark.id) else emptyList())
        status = ""
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TranslationWorkshopArtwork(when (page.index) { 1 -> TranslationMotif.quillInk; 2 -> TranslationMotif.proof; else -> TranslationMotif.clarity }, accent, card)
        Text(when(page.index) { 1 -> "THE EDITOR'S CORRESPONDENCE"; 2 -> "MARGINAL CORRECTIONS"; else -> "THE CLEARER EXPRESSION" },
            color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        ChildParagraph(editorialPurpose(page.index),ink)
        ChildParagraph(if (english) "Rules: English only · Suggestions require your approval." else "No rules for this selected language. Copy or explore the passage in the dictionary.",ink)
        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Original manuscript",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
            OutlinedTextField(original,::change,label = { Text("Original") },minLines = 5,maxLines = 15,modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontFamily = LongFontFamily,fontSize = 18.sp,color = ink,lineHeight = 30.sp,lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None)))
            TextButton(onClick = { clipboard.getText()?.text?.let(::change) }) { Text("Paste manuscript") }
            Text(original.length.toString() + " / 16,000 text units",color = accent,fontSize = 12.sp)
        }
        if (page.index == 1) {
            val styles = listOf("Formal","Conversational","Friendly","Concise","Academic","Confident","Persuasive","Expressive")
            StudioLanguagePicker("Editorial intention",style,styles.map { StudioLanguage(it,it) },"",ink,accent) { style = it; reset() }
            ChildParagraph(toneGuidance(style),ink)
            if (style in setOf("Confident","Persuasive","Expressive")) ChildParagraph("This intention provides a writing guide only; no automated transformation is available.",ink)
        }
        if (page.index == 2) ChildParagraph("Checks include common auxiliary-verb and comparison errors, pronoun case, spacing and repetition. Quoted text and fenced code are protected; every suggestion still needs judgement.",ink)
        if (page.index == 3) {
            ChildParagraph("The rules compare fixed phrases, not entire sentence meanings. Review each alternative in its context.",ink)
            OutlinedButton(enabled = original.isNotBlank(),onClick = {
                vm.openChild(ChildPage(ChildKind.WRITING_STUDIO,original,7,sourceCode = page.sourceCode ?: "en"))
            },modifier = Modifier.fillMaxWidth()) { Text("Explore recorded synonyms in this passage") }
        }
        Button(enabled = original.isNotBlank() && english,onClick = { reset(); submitted = true },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Examine manuscript") }
        if (submitted) {
            Text("Editorial annotations",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
            ChildParagraph(marks.size.toString() + " suggestions · " + accepted.size + " accepted · " + rejected.size + " declined" +
                if (marks.size == 150) " · Review limit reached" else "",ink)
            if (marks.isEmpty()) ChildParagraph("No matching suggestions. This does not certify that the text is correct or complete.",ink)
            marks.take(shown).forEach { mark ->
                Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(mark.label,color = accent,fontSize = 12.sp)
                    val before = original.substring((mark.start - 45).coerceAtLeast(0),mark.start)
                    val after = original.substring(mark.end,(mark.end + 45).coerceAtMost(original.length))
                    SelectionContainer { ChildParagraph("…" + before + "[" + mark.original + "]" + after + "…",ink) }
                    Text("Suggested: " + mark.replacement.ifEmpty { "(remove extra space)" },color = ink,fontFamily = DisplayFontFamily,fontSize = 19.sp)
                    ChildParagraph(mark.reason,ink)
                    if (mark.id in accepted || mark.id in rejected) {
                        Text(if (mark.id in accepted) "Accepted" else "Declined",color = accent)
                        TextButton(onClick = { accepted = ArrayList(accepted.filterNot { it == mark.id }); rejected = ArrayList(rejected.filterNot { it == mark.id }) }) { Text("Reconsider") }
                    } else Column {
                        TextButton(onClick = { decide(mark,true) }) { Text("Accept") }
                        TextButton(onClick = { decide(mark,false) }) { Text("Decline") }
                    }
                }
            }
            if (marks.size > shown) TextButton(onClick = { shown += 12 }) { Text("More annotations") }
            if (marks.isNotEmpty()) {
                Text("Revised manuscript",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
                Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(14.dp)) {
                    SelectionContainer { ChildParagraph(preview,ink) }
                }
                OutlinedButton(enabled = accepted.isNotEmpty(),onClick = {
                    clipboard.setText(AnnotatedString(preview)); status = "Accepted revision copied."
                },modifier = Modifier.fillMaxWidth()) { Text("Copy accepted revision") }
                Button(enabled = accepted.isNotEmpty() && preview.length <= DRAFT_LIMIT,onClick = {
                    vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR,key = preview,sourceCode = "en"))
                },modifier = Modifier.fillMaxWidth()) { Text("Open as a separate manuscript") }
                if (preview.length > DRAFT_LIMIT) ChildParagraph("This revision exceeds the draft limit. Copy it or decline some expansions.",ink)
            }
        }
        OutlinedButton(enabled = original.isNotBlank() && original.length <= 4096,onClick = {
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = original,index = 5,sourceCode = page.sourceCode))
        },modifier = Modifier.fillMaxWidth()) { Text("Explore words in the original") }
        if (status.isNotBlank()) ChildParagraph(status,ink)
        TextButton(onClick = { vm.navigateBack() }) { Text("Return without changing original") }
    }
}

private fun correspondenceKinds(mode: Int) = when (mode) {
    4 -> listOf("Reply", "Job application", "Request", "Follow-up")
    5 -> listOf("Message", "Caption", "Comment", "Reply")
    else -> listOf("Scene", "Poetry", "Dialogue", "Description")
}

@Composable
internal fun GuidedWritingForm(vm: LexiconViewModel, route: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    val mode = route.index
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val state by vm.uiState.collectAsState()
    val store = remember(context) { WritingDeskStore(context) }
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) } +
            listOf(StudioLanguage("en","English")) + LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) })
            .distinctBy { it.code }.sortedBy { it.name }
    }
    var kind by rememberSaveable { mutableStateOf(correspondenceKinds(mode).first()) }
    var source by rememberSaveable { mutableStateOf("en") }
    var language by rememberSaveable { mutableStateOf(route.sourceCode ?: "en") }
    var original by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(draftPrefix(route.key,DRAFT_LIMIT))) }
    var title by rememberSaveable { mutableStateOf("") }
    var intention by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("") }
    var id by rememberSaveable { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var showOriginal by rememberSaveable { mutableStateOf(mode == 4) }
    var target by rememberSaveable { mutableStateOf("") }
    var audience by rememberSaveable { mutableStateOf("") }
    var setting by rememberSaveable { mutableStateOf("") }
    var character by rememberSaveable { mutableStateOf("") }
    var tension by rememberSaveable { mutableStateOf("") }
    var imagery by rememberSaveable { mutableStateOf("") }
    var checks by rememberSaveable { mutableStateOf(arrayListOf<Int>()) }
    fun name(code: String) = languages.firstOrNull { it.code == code }?.name ?: code
    fun update(value: TextFieldValue, incoming: Boolean) {
        if (value.text.length > DRAFT_LIMIT) { status = "Choose a passage of up to 16,000 text units."; return }
        if (incoming) { if (original.text != value.text) checks = arrayListOf(); original = value }
        else { if (draft.text != value.text) checks = arrayListOf(); draft = value }
        status = ""
    }
    fun selected(value: TextFieldValue): String = value.text.substring(
        minOf(value.selection.start,value.selection.end).coerceIn(0,value.text.length),
        maxOf(value.selection.start,value.selection.end).coerceIn(0,value.text.length))
    fun explore(value: TextFieldValue, code: String) {
        val text = selected(value).ifBlank { value.text }
        if (text.isBlank()) return
        if (text.length > 4096) { status = "Select a shorter excerpt, up to 4,096 text units."; return }
        vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = text,index = 5,sourceCode = code))
    }
    fun paste(value: TextFieldValue,incoming: Boolean) {
        val copied = clipboard.getText()?.text ?: return
        val start = minOf(value.selection.start,value.selection.end).coerceIn(0,value.text.length)
        val end = maxOf(value.selection.start,value.selection.end).coerceIn(start,value.text.length)
        update(TextFieldValue(value.text.replaceRange(start,end,copied),TextRange(start + copied.length)),incoming)
    }
    val prompt = when (kind) {
        "Job application" -> "Refer to the actual role and request. Mention only experience and availability you can confirm."
        "Request" -> "State your request, its context and a practical next step."
        "Follow-up" -> "Refer to the earlier letter and ask a specific question."
        "Caption" -> "Begin with the moment behind the image."
        "Poetry" -> "Listen to the rhythm and choose a concrete image."
        "Dialogue" -> "Give each speaker a reason to speak."
        "Description" -> "Notice light, texture, scent and sound."
        else -> if (mode == 6) "Give the scene a place, a character and a change that matters." else "Acknowledge the reader, answer the actual question and state your next step."
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TranslationWorkshopArtwork(when (mode) { 4 -> TranslationMotif.returnLetter; 5 -> TranslationMotif.pairedLetters; else -> TranslationMotif.storyHearth }, accent, card)
        Text(when(mode) { 4 -> "THE CORRESPONDENCE TABLE"; 5 -> "THE PERSONAL LETTER"; else -> "THE STORYTELLER'S WINDOW" },color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        StudioLanguagePicker("Intention",kind,correspondenceKinds(mode).map { StudioLanguage(it,it) },"",ink,accent) { kind = it; checks = arrayListOf() }
        ChildParagraph(prompt,ink)
        if (mode != 6) {
            if (mode == 5) TextButton(onClick = { showOriginal = !showOriginal }) { Text(if (showOriginal) "Hide original message" else "Read original message") }
            if (showOriginal) {
                Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("The incoming letter",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
                    StudioLanguagePicker("Incoming language",name(source),languages,"",ink,accent) { source = it }
                    OutlinedTextField(original,{ update(it,true) },label = { Text("Original text") },minLines = 4,maxLines = 12,modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(fontFamily = LongFontFamily,fontSize = 17.sp,color = ink,lineHeight = 29.sp,lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None)))
                    TextButton(onClick = { paste(original,true) }) { Text("Paste incoming text") }
                    OutlinedButton(enabled = original.text.isNotBlank(),onClick = { explore(original,source) },modifier = Modifier.fillMaxWidth()) { Text("Understand selected words") }
                    ChildParagraph("Select a difficult word to find recorded meanings or translations. The original remains separate.",ink)
                }
            }
        }
        if (mode != 6) OutlinedTextField(audience,{ audience = draftPrefix(it,300); checks = arrayListOf() },label = { Text("Reader or recipient (optional)") },modifier = Modifier.fillMaxWidth())
        OutlinedTextField(intention,{ intention = draftPrefix(it,1000); checks = arrayListOf() },label = { Text(if (mode == 6) "Scene or idea" else "What must your message say?") },minLines = 2,maxLines = 5,modifier = Modifier.fillMaxWidth())
        if (mode == 6) {
            Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The storyteller's notebook",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
                ChildParagraph("A place to gather details before they become a story.",ink)
                OutlinedTextField(setting,{ setting = draftPrefix(it,1000) },label = { Text("Place, season and time") },modifier = Modifier.fillMaxWidth())
                OutlinedTextField(character,{ character = draftPrefix(it,1000) },label = { Text("Character or narrative voice") },modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tension,{ tension = draftPrefix(it,1000) },label = { Text("Desire, tension or change") },modifier = Modifier.fillMaxWidth())
                OutlinedTextField(imagery,{ imagery = draftPrefix(it,1500) },label = { Text("Light, texture, scent and sound") },minLines = 3,maxLines = 6,modifier = Modifier.fillMaxWidth())
                OutlinedButton(enabled = listOf(intention,setting,character,tension,imagery).any { it.isNotBlank() },onClick = {
                    val body = listOf("Form" to kind,"Idea" to intention,"Setting" to setting,"Voice" to character,"Change" to tension,"Sensory details" to imagery)
                        .filter { it.second.isNotBlank() }.joinToString("\n\n") { it.first + "\n" + it.second }
                    vm.addNote(NoteCategory.IDEA,title.ifBlank { "Story notebook" },body).let { vm.openChild(ChildPage(ChildKind.NOTE,it.id)) }
                },modifier = Modifier.fillMaxWidth()) { Text("Keep planning notes separately") }
            }
            ChildParagraph("Choose a word in your draft to explore its recorded definitions, synonyms and pronunciation. Let the language follow the character rather than replacing the character's voice.",ink)
        }
        Text(if (mode == 4) "Your reply" else "Your own words",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
        StudioLanguagePicker("Writing language",name(language),languages,"",ink,accent) { language = it; checks = arrayListOf() }
        OutlinedTextField(title,{ title = draftPrefix(it,160); checks = arrayListOf() },label = { Text(if (mode == 4) "Subject" else "Title (optional)") },singleLine = true,modifier = Modifier.fillMaxWidth())
        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(draft,{ update(it,false) },label = { Text("Manuscript") },minLines = 7,maxLines = 18,modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontFamily = LongFontFamily,fontSize = 18.sp,lineHeight = 34.sp,color = ink,lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None)))
            Text(draft.text.length.toString() + " / 16,000 text units",color = accent,fontSize = 12.sp)
            TextButton(onClick = { paste(draft,false) }) { Text("Paste into manuscript") }
            OutlinedButton(enabled = selected(draft).isNotBlank(),onClick = { explore(draft,language) },modifier = Modifier.fillMaxWidth()) { Text("Explore selected expression") }
        }
        if (mode == 5) {
            Text("Length and rhythm",color = ink,fontFamily = DisplayFontFamily,fontSize = 21.sp)
            OutlinedTextField(target,{ target = it.filter { c -> c in '0'..'9' }.take(5) },label = { Text("Your own length target (optional)") },singleLine = true,modifier = Modifier.fillMaxWidth())
            val count = draft.text.codePointCount(0,draft.text.length)
            ChildParagraph(count.toString() + " Unicode code points",ink)
            target.toIntOrNull()?.takeIf { it > 0 }?.let { goal ->
                ChildParagraph(if (count > goal) (count-goal).toString() + " over your target." else (goal-count).toString() + " remaining.",ink)
            }
            ChildParagraph("This is your own target, not a platform-specific post limit.",ink)
        }
        if (mode != 6) {
            Text("Read it once more",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
            val labels = if (mode == 4) listOf("I understood the request","Facts and dates are correct","The reply answers the question","The next step is clear")
                else listOf("My point is clear","The tone suits the reader","Names and facts are accurate","I have read it before sharing")
            labels.forEachIndexed { n,label ->
                Row(Modifier.fillMaxWidth(),verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = n in checks,onCheckedChange = { checked ->
                        checks = ArrayList(if (checked) checks + n else checks.filterNot { it == n })
                    })
                    Text(label,color = ink,fontSize = 15.sp)
                }
            }
            ChildParagraph("A personal review, not an automated accuracy certificate.",ink)
        }
        if (mode == 6) {
            Text("Read as a storyteller",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
            val labels = listOf("The voice is my own","The details serve the scene","The rhythm suits the form","The words express the intended meaning")
            labels.forEachIndexed { n,label ->
                Row(Modifier.fillMaxWidth(),verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = n in checks,onCheckedChange = { checked ->
                        checks = ArrayList(if (checked) checks + n else checks.filterNot { it == n })
                    })
                    Text(label,color = ink,fontSize = 15.sp)
                }
            }
        }
        if (language != "en") ChildParagraph("Editorial wording rules currently cover English only.",ink)
        listOf(1 to "Review tone",2 to "Review punctuation and spacing",3 to "Review clearer wording").forEach { (index,label) ->
            OutlinedButton(enabled = draft.text.isNotBlank() && language == "en",onClick = {
                vm.openChild(ChildPage(ChildKind.WRITING_STUDIO,key = selected(draft).ifBlank { draft.text },index = index,sourceCode = language))
            },modifier = Modifier.fillMaxWidth()) { Text(label) }
        }
        Button(enabled = draft.text.isNotBlank(),onClick = {
            status = if (store.save(DeskDraft(id,title.ifBlank { kind },draft.text,language,System.currentTimeMillis()))) "Saved in your writing desk." else "Unable to save. Check your draft shelf."
        },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Save manuscript") }
        OutlinedButton(enabled = draft.text.isNotBlank(),onClick = {
            vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR,key = draft.text,sourceCode = language))
        },modifier = Modifier.fillMaxWidth()) { Text("Open separate manuscript in Draft Editor") }
        val output = if (mode == 4 && title.isNotBlank()) "Subject: " + title + "\n\n" + draft.text else draft.text
        OutlinedButton(enabled = draft.text.isNotBlank(),onClick = { clipboard.setText(AnnotatedString(output)); status = "Draft copied." },modifier = Modifier.fillMaxWidth()) { Text("Copy draft") }
        OutlinedButton(enabled = draft.text.isNotBlank(),onClick = {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(Intent.EXTRA_TEXT,draft.text)
                if (mode == 4 && title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT,title)
            },"Share draft"))
        },modifier = Modifier.fillMaxWidth()) { Text("Share draft") }
        ChildParagraph("Nothing is sent automatically. Incoming text and planning fields remain in the current session; only the outgoing draft is saved.",ink)
        if (status.isNotBlank()) ChildParagraph(status,ink)
    }
}

/** Drafts are separate from the personal notebook, never inferred from ordinary notes. */
internal data class DeskDraft(val id: String, val title: String, val body: String, val language: String, val updated: Long)
private const val WRITING_BACKUP_BYTES = 4 * 1024 * 1024
private fun validDeskDraft(row:DeskDraft):Boolean =
    runCatching{java.util.UUID.fromString(row.id).toString().equals(row.id,true)}.getOrDefault(false) &&
    row.title.length<=160 && row.body.length<=16000 &&
    (row.title.isNotBlank() || row.body.isNotBlank()) &&
    '\u0000' !in row.title && '\u0000' !in row.body &&
    row.language.length<=64 && row.language.matches(Regex("[A-Za-z0-9-]*")) &&
    row.updated in 0L..253402300799999L

private fun decodeDeskDrafts(json:org.json.JSONArray):List<DeskDraft> {
    require(json.length()<=50)
    val rows=(0 until json.length()).map { n ->
        val row=json.getJSONObject(n)
        DeskDraft(row.getString("id"),row.getString("title"),row.getString("body"),
            row.getString("language"),row.getLong("updated")).also { require(validDeskDraft(it)) }
    }
    require(rows.map{it.id.lowercase(java.util.Locale.ROOT)}.distinct().size==rows.size)
    return rows.sortedByDescending{it.updated}
}
private fun encodeDeskDrafts(items:List<DeskDraft>):org.json.JSONArray {
    require(items.size<=50 && items.all(::validDeskDraft))
    require(items.map{it.id.lowercase(java.util.Locale.ROOT)}.distinct().size==items.size)
    return org.json.JSONArray().also{json->items.forEach{row->
        json.put(org.json.JSONObject().put("id",row.id).put("title",row.title)
            .put("body",row.body).put("language",row.language).put("updated",row.updated))
    }}
}
internal class WritingDeskStore(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("writing_desk", android.content.Context.MODE_PRIVATE)
    fun checkedLoad(): List<DeskDraft> {
        val raw=prefs.getString("drafts","[]") ?: error("Writing desk unavailable")
        require(raw.toByteArray(Charsets.UTF_8).size<=WRITING_BACKUP_BYTES)
        return decodeDeskDrafts(org.json.JSONArray(raw))
    }
    fun load(): List<DeskDraft> = runCatching { checkedLoad() }.getOrElse { emptyList() }
    private fun write(items: List<DeskDraft>): Boolean = runCatching {
        val raw=encodeDeskDrafts(items).toString()
        require(raw.toByteArray(Charsets.UTF_8).size<=WRITING_BACKUP_BYTES)
        prefs.edit().putString("drafts",raw).commit()
    }.getOrDefault(false)
    fun save(row: DeskDraft): Boolean = synchronized(lock) {
        val existing=runCatching{checkedLoad()}.getOrNull() ?: return@synchronized false
        if (existing.size>=50 && existing.none{it.id.equals(row.id,true)}) return@synchronized false
        write(listOf(row)+existing.filterNot{it.id.equals(row.id,true)})
    }
    fun remove(id: String): Boolean = synchronized(lock) {
        val existing=runCatching{checkedLoad()}.getOrNull() ?: return@synchronized false
        write(existing.filterNot{it.id.equals(id,true)})
    }
    fun restore(rows:List<DeskDraft>):Int = synchronized(lock) {
        val existing=checkedLoad()
        val ids=existing.map{it.id.lowercase(java.util.Locale.ROOT)}.toSet()
        val additions=rows.filter{it.id.lowercase(java.util.Locale.ROOT) !in ids}
        require(existing.size+additions.size<=50)
        if(additions.isNotEmpty())check(write(existing+additions))
        additions.size
    }
    companion object { private val lock=Any() }
}

private fun writingArchive(rows:List<DeskDraft>):ByteArray =
    org.json.JSONObject().put("format","lexora-writing-v1").put("drafts",encodeDeskDrafts(rows))
        .toString().toByteArray(Charsets.UTF_8).also{require(it.size<=WRITING_BACKUP_BYTES)}

private fun readWritingArchive(data:ByteArray):List<DeskDraft> {
    require(data.size<=WRITING_BACKUP_BYTES)
    val text=Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(data)).toString()
    val json=org.json.JSONObject(text)
    require(json.getString("format")=="lexora-writing-v1")
    return decodeDeskDrafts(json.getJSONArray("drafts"))
}

@Composable
internal fun WritingBackupForm(ink:Color) {
    val context=LocalContext.current
    val store=remember(context){WritingDeskStore(context)}
    val scope=rememberCoroutineScope()
    var rows by remember{mutableStateOf(runCatching{store.checkedLoad()}.getOrNull())}
    var pending by remember{mutableStateOf<List<DeskDraft>?>(null)}
    var payload by remember{mutableStateOf<ByteArray?>(null)}
    var busy by remember{mutableStateOf(false)}
    var status by rememberSaveable{mutableStateOf("")}
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val bytes=payload;payload=null
        if(uri==null)return@rememberLauncherForActivityResult
        if(bytes==null){status="Export interrupted. Start again.";return@rememberLauncherForActivityResult}
        busy=true
        scope.launch {
            val ok=withContext(Dispatchers.IO){runCatching{context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(bytes)} ?: error("No output stream")}.isSuccess}
            busy=false;status=if(ok)"Writing archive saved." else "Unable to write the archive."
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri==null)return@rememberLauncherForActivityResult
        busy=true;pending=null;status=""
        scope.launch{
            pending=withContext(Dispatchers.IO){runCatching{
                val bytes=context.contentResolver.openInputStream(uri)?.use{input->
                    val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                    while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=WRITING_BACKUP_BYTES);out.write(buffer,0,n)}
                    out.toByteArray()
                } ?: error("No readable stream")
                readWritingArchive(bytes)
            }.getOrNull()}
            busy=false
            if(pending==null)status="This writing archive is invalid or exceeds its limits."
        }
    }
    Text("Your words, kept together",color=ink,fontFamily=DisplayFontFamily,fontSize=25.sp)
    ChildParagraph("Carry saved manuscripts, titles, languages and last edited dates between devices. Unsaved sessions are excluded. This is an unencrypted private file; no text is uploaded.",ink)
    if(rows==null)ChildParagraph("The writing store is unreadable. Nothing has been overwritten.",ink)
    else{
        ChildParagraph("${rows.orEmpty().size} saved drafts · 50 drafts and 4 MiB maximum",ink)
        Button(enabled=!busy && rows.orEmpty().isNotEmpty(),onClick={
            val bytes=runCatching{writingArchive(store.checkedLoad())}.getOrNull()
            if(bytes==null)status="Unable to export the complete writing desk."
            else{payload=bytes;runCatching{exporter.launch("lexora-writing.json")}.onFailure{payload=null;status="Could not open the document picker."}}
        },modifier=Modifier.fillMaxWidth()){Text("Export writing archive")}
        OutlinedButton(enabled=!busy,onClick={runCatching{importer.launch(arrayOf("application/json","text/plain"))}.onFailure{status="Could not open the document picker."}},modifier=Modifier.fillMaxWidth()){Text("Choose writing archive")}
        pending?.let{imported->
            val ids=rows.orEmpty().map{it.id.lowercase(java.util.Locale.ROOT)}.toSet()
            val missing=imported.filter{it.id.lowercase(java.util.Locale.ROOT) !in ids}
            ChildParagraph("${imported.size} drafts · ${missing.size} new · ${imported.size-missing.size} existing IDs skipped. Existing manuscripts are never replaced.",ink)
            missing.take(10).forEach{ChildParagraph(it.title.ifBlank{"Untitled manuscript"},ink)}
            if(missing.size>10)ChildParagraph("And ${missing.size-10} more drafts.",ink)
            Button(enabled=!busy && missing.isNotEmpty() && ids.size+missing.size<=50,onClick={
                busy=true
                scope.launch {
                    val result=withContext(Dispatchers.IO){runCatching{store.restore(imported)}}
                    busy=false
                    result.onSuccess{count->rows=runCatching{store.checkedLoad()}.getOrNull();pending=null;status="$count drafts restored."}
                        .onFailure{status="Unable to restore the archive. Existing manuscripts are unchanged."}
                }
            },modifier=Modifier.fillMaxWidth()){Text("Restore new drafts")}
            TextButton(onClick={pending=null}){Text("Discard backup preview")}
        }
    }
    if(busy)androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    if(status.isNotBlank())ChildParagraph(status,ink)
}

@Composable
internal fun WritingStudioDesk(vm: LexiconViewModel, ink: Color, accent: Color, card: Color, rule: Color) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val store = remember(context) { WritingDeskStore(context) }
    var drafts by remember { mutableStateOf(store.load()) }
    var query by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<DeskDraft?>(null) }
    val state by vm.uiState.collectAsState()
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) } +
            listOf(StudioLanguage("en","English")) + LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) })
            .distinctBy { it.code }.sortedBy { it.name }
    }
    fun open(index: Int) = vm.openChild(ChildPage(ChildKind.WRITING_STUDIO,index = index))
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(13.dp)) {
        TranslationWorkshopArtwork(TranslationMotif.writingDesk, accent, card)
        Text("THE LITERARY WRITING ROOM",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.4.sp)
        Text("A place for your own words",color = ink,fontFamily = DisplayFontFamily,fontSize = 26.sp)
        ChildParagraph("Begin with a thought, a letter or a scene. Keep your voice; use the dictionary and editorial tools only when you need them.",ink)
        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(14.dp)).border(1.dp,rule,RoundedCornerShape(14.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR)) },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Open a blank manuscript") }
            OutlinedButton(onClick = {
                val input = clipboard.getText()?.text.orEmpty()
                if (input.isBlank()) status = "There is no text to paste."
                else if (input.length > 16000) status = "Select a shorter passage of up to 16,000 text units."
                else vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR,key = input))
            },modifier = Modifier.fillMaxWidth()) { Text("Begin with copied text") }
            if (status.isNotBlank()) ChildParagraph(status,ink)
        }
        Text("The editor's desk",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        WritingDeskAction("Rewrite & Tone","Compare English register and wording alternatives",ink,accent,card,rule) { open(1) }
        WritingDeskAction("Grammar & Proofreading","Review common grammar patterns, spacing and punctuation",ink,accent,card,rule) { open(2) }
        WritingDeskAction("Paraphrase & Clarity","Review simpler expressions without replacing your meaning",ink,accent,card,rule) { open(3) }
        Text("The correspondence table",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        WritingDeskAction("Email & Professional Replies","Write beside the incoming letter",ink,accent,card,rule) { open(4) }
        WritingDeskAction("Social & Message Composer","Prepare a message in your own voice",ink,accent,card,rule) { open(5) }
        Text("The storyteller's corner",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        WritingDeskAction("Creative Writing Desk","Find a scene, character or expression",ink,accent,card,rule) { open(6) }
        WritingDeskAction("Quick templates","Choose a starting point from your templates",ink,accent,card,rule) { vm.navigate(com.lexicon.data.ScreenRoute.QUICK_TEMPLATES) }
        WritingDeskAction("Vocabulary & expression","Find exact meanings, synonyms and pronunciation",ink,accent,card,rule) {
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 5))
        }
        WritingDeskAction("Vocabulary Revision","Revise vocabulary in a draft",ink,accent,card,rule) { open(7) }
        Text("Your manuscripts",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
        OutlinedButton(onClick={vm.openChild(ChildPage(ChildKind.SETTINGS,index=14))},modifier=Modifier.fillMaxWidth()){Text("Carry your writing desk")}
        OutlinedTextField(query,{ query = it.take(160) },label = { Text("Find a draft") },singleLine = true,modifier = Modifier.fillMaxWidth())
        val visible = drafts.filter { it.title.contains(query.trim(),true) || it.body.contains(query.trim(),true) }
        if (visible.isEmpty()) ChildParagraph(if (drafts.isEmpty()) "No saved drafts yet. Your first manuscript begins with a blank page." else "No matching drafts.",ink)
        visible.forEach { draft ->
            Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(draft.title.ifBlank { "Untitled manuscript" },color = ink,fontFamily = DisplayFontFamily,fontSize = 21.sp)
                Text((languages.firstOrNull { it.code == draft.language }?.name ?: draft.language) + " · " +
                    java.text.DateFormat.getDateInstance().format(java.util.Date(draft.updated)),color = accent,fontSize = 12.sp)
                ChildParagraph(draft.body.take(140) + if (draft.body.length > 140) "…" else "",ink)
                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR,key = draft.id,index = 1)) }) { Text("Continue manuscript") }
                TextButton(onClick = { pending = draft }) { Text("Remove draft") }
            }
        }
        if (drafts.size >= 50) ChildParagraph("Your desk holds 50 saved manuscripts. Remove an old draft or keep it in Notes before saving another.",ink)
        ChildParagraph("Drafts stay on this device in the writing desk. Editorial rules are limited to English; other languages can still be written and explored in the dictionary.",ink)
    }
    if (pending != null) InlineConfirmation(onDismissRequest = { pending = null },
        title = { Text("Remove manuscript?") },text = { Text("Only this saved draft will be removed. Notes and previously exported copies are unchanged.") },
        confirmButton = { TextButton(onClick = {
            if (pending?.let { store.remove(it.id) } == true) { drafts = store.load(); status = "Draft removed." }
            else status = "The draft could not be removed."
            pending = null
        }) { Text("Remove") } },dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } })
}

@Composable
private fun WritingDeskAction(title: String, detail: String, ink: Color, accent: Color, card: Color, rule: Color, action: () -> Unit) {
    OutlinedButton(onClick = action,modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp),verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title,color = ink,fontFamily = DisplayFontFamily,fontSize = 19.sp)
            Text(detail,color = ink.copy(alpha = .78f),fontFamily = LongFontFamily,fontSize = 13.sp)
        }
    }
}


@Composable
internal fun VocabularyRevisionForm(vm:LexiconViewModel,page:ChildPage,ink:Color,accent:Color,card:Color,rule:Color) {
    val state by vm.uiState.collectAsState()
    val clipboard=LocalClipboardManager.current
    val languages=remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) } + listOf(StudioLanguage("en","English")) +
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) }).distinctBy { it.code }.sortedBy { it.name }
    }
    var field by rememberSaveable(stateSaver=TextFieldValue.Saver) { mutableStateOf(TextFieldValue(draftPrefix(page.key,DRAFT_LIMIT))) }
    var language by rememberSaveable { mutableStateOf(page.sourceCode.orEmpty().ifBlank{"en"}) }
    var searched by rememberSaveable { mutableStateOf(false) }
    var chosenId by rememberSaveable { mutableStateOf("") }
    var replacement by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("") }
    var undo by remember { mutableStateOf(listOf<TextFieldValue>()) }
    val start=minOf(field.selection.start,field.selection.end).coerceIn(0,field.text.length)
    val end=maxOf(field.selection.start,field.selection.end).coerceIn(start,field.text.length)
    val selection=field.text.substring(start,end)
    val languageName=languages.firstOrNull { it.code==language }?.name
    val entries=remember(searched,selection,languageName,state.catalogInfo) {
        if(searched && selection.isNotBlank() && selection.length<=160 && languageName!=null)
            vm.translationEntries(selection.trim(),languageName) else emptyList()
    }
    val chosen=entries.firstOrNull { it.id==chosenId }
    val synonyms=chosen?.synonyms.orEmpty().filter { it.isNotBlank() && !it.equals(selection.trim(),true) && it.length<=160 }.distinct()
    val preview=if(chosen!=null && replacement in synonyms) field.text.replaceRange(start,end,replacement) else null
    fun reset(){searched=false;chosenId="";replacement="";status=""}
    Column(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TranslationWorkshopArtwork(TranslationMotif.meaningBranches,accent,card)
        Text("THE THESAURUS MARGIN",color=accent,fontFamily=DisplayFontFamily,fontSize=12.sp,letterSpacing=1.3.sp)
        ChildParagraph("Select an exact occurrence in this working copy, choose its recorded dictionary sense and inspect its synonyms. A related word is not necessarily a valid replacement in every sentence.",ink)
        StudioLanguagePicker("Language",languageName ?: "Choose language",languages,"",ink,accent){language=it;reset()}
        OutlinedTextField(field,{value->
            if(value.text.length<=DRAFT_LIMIT){
                if(value.text!=field.text) undo = emptyList()
                if(value.text!=field.text || value.selection!=field.selection) reset()
                field=value
            }else status="Choose a passage of up to 16,000 text units."
        },label={Text("Working passage")},modifier=Modifier.fillMaxWidth(),minLines=5,maxLines=14,
            textStyle=TextStyle(fontFamily=LongFontFamily,fontSize=18.sp,color=ink))
        if(selection.isBlank()) ChildParagraph("Touch and hold a word or phrase to select an occurrence.",ink)
        else ChildParagraph("Selected occurrence: "+selection.take(160),ink)
        Button(enabled=selection.isNotBlank() && selection.length<=160 && languageName!=null,onClick={
            searched=true;chosenId="";replacement="";status=""
        },modifier=Modifier.fillMaxWidth()){Text("Find exact dictionary senses")}
        if(searched){
            if(entries.isEmpty()) ChildParagraph("No exact dictionary entry for this selection in the chosen language.",ink)
            entries.take(64).forEach { entry ->
                OutlinedButton(onClick={chosenId=entry.id;replacement=""},modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.fillMaxWidth()){
                        Text(entry.word+" · "+entry.partOfSpeechLabel,color=ink,fontFamily=DisplayFontFamily,fontSize=18.sp)
                        ChildParagraph(entry.definitions.firstOrNull()?:"Meaning not recorded",ink)
                        if(chosenId==entry.id) Text("Selected sense record",color=accent,fontSize=12.sp)
                    }
                }
            }
            if(chosen!=null){
                Text("Recorded synonyms",color=ink,fontFamily=DisplayFontFamily,fontSize=23.sp)
                if(synonyms.isEmpty()) ChildParagraph("No synonyms are recorded for this entry.",ink)
                synonyms.take(100).forEach { candidate ->
                    TextButton(onClick={replacement=candidate;status=""}){Text(if(replacement==candidate)"✓ "+candidate else candidate)}
                }
                if(synonyms.size>100) ChildParagraph("Showing the first 100 recorded alternatives.",ink)
            }
        }
        preview?.let { text ->
            Text("Proposed working copy",color=ink,fontFamily=DisplayFontFamily,fontSize=22.sp)
            SelectionContainer{ChildParagraph(text,ink)}
            ChildParagraph("Only the selected occurrence changes. Review grammar, capitalization and meaning before applying.",ink)
            Button(enabled=text.length<=DRAFT_LIMIT,onClick={
                undo=(undo+field).takeLast(24)
                field=TextFieldValue(text,TextRange(start,start+replacement.length))
                reset();status="Replacement applied to this working copy only."
            },modifier=Modifier.fillMaxWidth()){Text("Apply to working copy")}
        }
        OutlinedButton(enabled=undo.isNotEmpty(),onClick={field=undo.last();undo=undo.dropLast(1);reset()},modifier=Modifier.fillMaxWidth()){Text("Undo last applied replacement")}
        OutlinedButton(enabled=field.text.isNotBlank(),onClick={clipboard.setText(AnnotatedString(field.text));status="Working copy copied."},modifier=Modifier.fillMaxWidth()){Text("Copy working passage")}
        Button(enabled=field.text.isNotBlank(),onClick={vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR,field.text,sourceCode=language))},modifier=Modifier.fillMaxWidth()){Text("Open as a separate manuscript")}
        if(status.isNotBlank()) ChildParagraph(status,ink)
    }
}
