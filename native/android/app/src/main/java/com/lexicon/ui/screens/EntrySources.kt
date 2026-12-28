package com.lexicon.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.BuildConfig
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.theme.LongFontFamily

@Composable
internal fun EntrySources(
    vm: LexiconViewModel, word: WordEntry, sources: List<String>, ink: Color, accent: Color, rule: Color,
) {
    val clipboard = LocalClipboardManager.current
    val links = sources.filter { it.isNotBlank() }.distinct()
    val volume = stringResource(
        if (word in LexiconData.dictionary) R.string.source_bundled else R.string.source_local
    )
    val citation = stringResource(R.string.source_record, word.word, word.language,
        volume, BuildConfig.VERSION_NAME, word.id)
    var copied by remember(word.id) { mutableStateOf("") }
    fun copy(value: String) {
        clipboard.setText(AnnotatedString(value))
        copied = value
    }
    LaunchedEffect(copied) {
        if (copied.isNotEmpty()) {
            kotlinx.coroutines.delay(2000)
            copied = ""
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(volume, color = accent, letterSpacing = 1.sp, fontSize = 13.sp)
        Text(word.language + "  ·  " + word.partOfSpeechLabel.lowercase(),
            Modifier.padding(top = 6.dp), fontFamily = LongFontFamily, color = ink,
            fontStyle = FontStyle.Italic, fontSize = 17.sp)
        word.definitions.firstOrNull()?.let { sense ->
            SelectionContainer {
                Text(sense, Modifier.padding(vertical = 16.dp), color = ink,
                    fontFamily = LongFontFamily, fontSize = 21.sp, lineHeight = 29.sp)
            }
        }
        HorizontalDivider(color = accent)
        HorizontalDivider(Modifier.padding(top = 3.dp), color = rule)
        Text(stringResource(R.string.source_title),
            Modifier.padding(top = 18.dp, bottom = 8.dp).semantics { heading() },
            fontFamily = LongFontFamily, color = ink, fontSize = 23.sp)
        SelectionContainer {
            Text(citation, color = ink, fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 24.sp)
        }
        if (links.isEmpty()) {
            Text(stringResource(R.string.source_unrecorded), Modifier.padding(top = 10.dp),
                fontSize = 14.sp, lineHeight = 21.sp, color = accent)
        }
        links.forEach { url ->
            SelectionContainer { Text(url, Modifier.padding(top = 12.dp), color = ink) }
            TextButton(onClick = { copy(url) }) {
                Text(stringResource(if (copied == url) R.string.source_copied else R.string.source_link), color = accent)
            }
        }
        val reference = (listOf(citation) + links).joinToString("\n")
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = rule)
        TextButton(onClick = { copy(reference) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Icon(Icons.Outlined.ContentCopy, null, tint = accent)
            Text(stringResource(if (copied == reference) R.string.source_copied else R.string.source_copy),
                Modifier.weight(1f).padding(start = 14.dp), color = ink, fontFamily = LongFontFamily, fontSize = 17.sp)
        }
        HorizontalDivider(color = rule)
        val title = stringResource(R.string.source_note_title, word.word)
        TextButton(onClick = {
            val note = vm.addNote(NoteCategory.WORD_NOTE, title, reference, listOf(word.id))
            vm.openChild(ChildPage(ChildKind.NOTE, note.id))
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Icon(Icons.Outlined.NoteAdd, null, tint = accent)
            Text(stringResource(R.string.source_note), Modifier.weight(1f).padding(start = 14.dp),
                color = ink, fontFamily = LongFontFamily, fontSize = 17.sp)
        }
        HorizontalDivider(color = rule)
        if (word.etymology.isNotBlank()) {
            TextButton(onClick = { vm.openChild(ChildPage(ChildKind.WORD_SECTION, "Etymology"), word) },
                modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.source_origin), color = accent)
            }
        }
    }
}
