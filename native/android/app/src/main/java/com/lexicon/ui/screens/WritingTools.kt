package com.lexicon.ui.screens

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
