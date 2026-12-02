package com.lexicon.ui.screens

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
        Text("AN OPEN MANUSCRIPT",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        ChildParagraph(if (dirty) "Unsaved changes · Save your manuscript before leaving the desk." else "Saved manuscript",ink)
        StudioLanguagePicker("Writing language",languages.firstOrNull { it.code == language }?.name ?: "Unspecified",languages,"",ink,accent) { language = it }
        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title,{ title = draftPrefix(it,160) },label = { Text("Manuscript title") },singleLine = true,
                modifier = Modifier.fillMaxWidth(),textStyle = TextStyle(fontFamily = DisplayFontFamily,fontSize = 23.sp,color = ink))
            OutlinedTextField(field,::change,label = { Text("Your own words") },minLines = 9,maxLines = 22,
                modifier = Modifier.fillMaxWidth(),textStyle = TextStyle(fontFamily = LongFontFamily,fontSize = 18.sp,lineHeight = 28.sp,color = ink))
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
        ChildParagraph("Editorial tools create separate suggestions. They never overwrite this manuscript automatically.",ink)
        Text("Keep or carry your words",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        OutlinedButton(enabled = field.text.isNotBlank(),onClick = {
            vm.addNote(NoteCategory.PERSONAL,title.trim().ifEmpty { "Untitled manuscript" },field.text)
            vm.uiState.value.notes.firstOrNull()?.let { vm.openChild(ChildPage(ChildKind.NOTE,it.id)) }
        },modifier = Modifier.fillMaxWidth()) { Text("Keep a separate copy in Notes") }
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

@Composable
internal fun WritingRevisionForm(vm: LexiconViewModel, page: ChildPage, ink: Color) {
    var original by rememberSaveable { mutableStateOf(page.key) }
    var suggestion by rememberSaveable { mutableStateOf<String?>(null) }
    var friendly by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChildParagraph(when (page.index) {
            1 -> "Preview a few offline English tone changes."
            2 -> "Check spacing and common punctuation spacing."
            else -> "Preview simpler versions of common English phrases."
        }, ink)
        OutlinedTextField(original, { original = it.take(16_000); suggestion = null },
            label = { Text("Original") }, minLines = 5, maxLines = 15, modifier = Modifier.fillMaxWidth())
        if (page.index == 1) {
            OutlinedButton(onClick = { friendly = !friendly; suggestion = null }) {
                Text(if (friendly) "Tone: conversational" else "Tone: formal")
            }
        }
        Button(enabled = original.isNotBlank(), onClick = { suggestion = reviseDraft(original, page.index, friendly) }) {
            Text("Preview changes")
        }
        suggestion?.let { revision ->
            if (revision == original) ChildParagraph("No changes suggested by the offline rules.", ink)
            else {
                Text("Suggested version", color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
                SelectionContainer { ChildParagraph(revision, ink) }
                TextButton(onClick = { clipboard.setText(AnnotatedString(revision)) }) { Text("Copy suggestion") }
                Button(onClick = { vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR, revision)) }) { Text("Open as draft") }
            }
        }
    }
}

private fun reviseDraft(text: String, mode: Int, friendly: Boolean): String {
    val phrases = when {
        mode == 3 -> listOf("in order to" to "to", "at this point in time" to "now", "due to the fact that" to "because")
        mode != 1 -> emptyList()
        friendly -> listOf("approximately" to "about", "purchase" to "buy", "assist" to "help")
        else -> listOf("can't" to "cannot", "don't" to "do not")
    }
    var revision = text
    phrases.forEach { (original, replacement) ->
        revision = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(original) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
            .replace(revision) { match ->
                if (match.value.all { !it.isLetter() || it.isUpperCase() }) replacement.uppercase()
                else if (match.value.first().isUpperCase()) replacement.replaceFirstChar { it.titlecase() }
                else replacement
            }
    }
    return if (mode == 2) revision.replace(Regex(" {2,}"), " ")
        .replace(Regex(" +([,;!?])"), "$1").lines().joinToString("\n") { it.trimEnd() } else revision
}

@Composable
internal fun GuidedWritingForm(vm: LexiconViewModel, mode: Int, ink: Color) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var original by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable { mutableStateOf("") }
    val prompt = when (mode) {
        4 -> "Acknowledge the message, answer its main question, and state a clear next step."
        5 -> "Start with one clear thought. Read it aloud to check how it sounds."
        else -> "Where does the scene take place? What does your character want, and what stands in their way?"
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mode == 4) {
            OutlinedTextField(original, { original = it.take(16_000) }, label = { Text("Incoming email") },
                minLines = 3, maxLines = 10, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { original = clipboard.getText()?.text?.take(16_000) ?: original }) { Text("Paste email") }
        }
        ChildParagraph(prompt, ink)
        OutlinedTextField(draft, { draft = it.take(16_000) },
            label = { Text(if (mode == 4) "Reply" else if (mode == 5) "Message or caption" else "Scene draft") },
            minLines = 6, maxLines = 16, modifier = Modifier.fillMaxWidth())
        Button(enabled = draft.isNotBlank(), onClick = { vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR, draft)) }) {
            Text("Continue in Draft Editor")
        }
        TextButton(enabled = draft.isNotBlank(), onClick = {
            vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, draft, index = 1))
        }) { Text("Review tone") }
        TextButton(enabled = draft.isNotBlank(), onClick = { clipboard.setText(AnnotatedString(draft)) }) { Text("Copy draft") }
        if (mode != 6) {
            TextButton(enabled = draft.isNotBlank(), onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, draft)
                }
                context.startActivity(Intent.createChooser(intent, "Share draft"))
            }) { Text("Share draft") }
        }
    }
}


/** Drafts are separate from the personal notebook, never inferred from ordinary notes. */
internal data class DeskDraft(val id: String, val title: String, val body: String, val language: String, val updated: Long)
internal class WritingDeskStore(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("writing_desk", android.content.Context.MODE_PRIVATE)
    fun load(): List<DeskDraft> = runCatching {
        val json = org.json.JSONArray(prefs.getString("drafts","[]"))
        (0 until json.length()).mapNotNull { n ->
            json.optJSONObject(n)?.let { row ->
                DeskDraft(row.getString("id"),row.optString("title"),row.optString("body"),
                    row.optString("language","en"),row.optLong("updated"))
            }
        }.sortedByDescending { it.updated }
    }.getOrElse { emptyList() }
    private fun write(items: List<DeskDraft>): Boolean {
        val json = org.json.JSONArray()
        items.forEach { row -> json.put(org.json.JSONObject().put("id",row.id).put("title",row.title)
            .put("body",row.body).put("language",row.language).put("updated",row.updated)) }
        return prefs.edit().putString("drafts",json.toString()).commit()
    }
    fun save(row: DeskDraft): Boolean {
        val existing = load()
        if (existing.size >= 50 && existing.none { it.id == row.id }) return false
        return write(listOf(row) + existing.filterNot { it.id == row.id })
    }
    fun remove(id: String): Boolean = write(load().filterNot { it.id == id })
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
        WritingDeskAction("Rewrite & Tone","Compare a few recorded English wording rules",ink,accent,card,rule) { open(1) }
        WritingDeskAction("Grammar & Proofreading","Review spacing and punctuation; not a full grammar engine",ink,accent,card,rule) { open(2) }
        WritingDeskAction("Paraphrase & Clarity","Review simpler expressions without replacing your meaning",ink,accent,card,rule) { open(3) }
        Text("The correspondence table",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        WritingDeskAction("Email & professional replies","Write beside the incoming letter",ink,accent,card,rule) { open(4) }
        WritingDeskAction("Social & message composer","Prepare a message in your own voice",ink,accent,card,rule) { open(5) }
        Text("The storyteller's corner",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        WritingDeskAction("Creative writing desk","Find a scene, character or expression",ink,accent,card,rule) { open(6) }
        WritingDeskAction("Quick templates","Choose a starting point from your templates",ink,accent,card,rule) { vm.navigate(com.lexicon.data.ScreenRoute.QUICK_TEMPLATES) }
        WritingDeskAction("Vocabulary & expression","Find exact meanings, synonyms and pronunciation",ink,accent,card,rule) {
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 5))
        }
        Text("Your manuscripts",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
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
    if (pending != null) androidx.compose.material3.AlertDialog(onDismissRequest = { pending = null },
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
