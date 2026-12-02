package com.lexicon.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.collectAsState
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

@Composable
internal fun WritingDraftForm(vm: LexiconViewModel, ink: Color, initial: String) {
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf(initial) }
    var undo by remember { mutableStateOf(listOf<String>()) }
    var redo by remember { mutableStateOf(listOf<String>()) }
    val count = remember(body) { body.splitToSequence(Regex("\\s+")).count { it.isNotBlank() } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(title, { title = it.take(160) }, label = { Text("Title") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(body, {
            if (it.length <= 16_000) { undo = (undo + body).takeLast(24); redo = emptyList(); body = it }
        }, label = { Text("Draft") }, minLines = 8, maxLines = 20, modifier = Modifier.fillMaxWidth())
        ChildParagraph("$count words", ink)
        Row {
            TextButton(enabled = undo.isNotEmpty(), onClick = {
                redo = redo + body
                body = undo.last()
                undo = undo.dropLast(1)
            }) { Text("Undo") }
            TextButton(enabled = redo.isNotEmpty(), onClick = {
                undo = undo + body
                body = redo.last()
                redo = redo.dropLast(1)
            }) { Text("Redo") }
        }
        Button(enabled = body.isNotBlank(), onClick = {
            vm.addNote(NoteCategory.PERSONAL, title.trim().ifEmpty { "Untitled draft" }, body)
            vm.uiState.value.notes.firstOrNull()?.let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
        }) { Text("Save to Notes") }
        TextButton(enabled = body.isNotBlank(), onClick = {
            vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, body, index = 1))
        }) { Text("Review tone") }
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
