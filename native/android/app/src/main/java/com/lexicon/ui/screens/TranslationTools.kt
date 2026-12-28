package com.lexicon.ui.screens

import com.lexicon.ui.theme.DarkSelected
import com.lexicon.ui.theme.DarkSecondary
import com.lexicon.data.OcrScript

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.produceState
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import com.lexicon.data.TranslationManuscript
import com.lexicon.data.MANUSCRIPT_BYTE_LIMIT
import com.lexicon.data.importReadingText
import com.lexicon.data.readingDocumentMimeTypes
import com.lexicon.data.DocumentImportFailure
import com.lexicon.data.manuscriptSections
import com.lexicon.data.ScanLine
import com.lexicon.data.ScanDraft
import com.lexicon.data.prepareScanDraft
import com.lexicon.data.SCAN_TEXT_LIMIT
import com.lexicon.data.boundedScanText
import com.lexicon.data.scanReviewLabel
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.google.mlkit.vision.common.InputImage
import com.lexicon.data.localTextRecognizer
import java.io.File
import java.util.UUID
import com.lexicon.data.StudioLanguage
import com.lexicon.data.StudioPair
import com.lexicon.data.StudioLookup
import com.lexicon.data.WordEntry
import com.lexicon.data.WordTranslation
import com.lexicon.data.bilingualNoteBody
import com.lexicon.data.translationAlternatives
import com.lexicon.data.translationSenseGroups
import com.lexicon.data.translationMatchesQuery
import com.lexicon.data.ConversationSession
import com.lexicon.data.ConversationTurn
import com.lexicon.data.CONVERSATION_TURN_LIMIT
import com.lexicon.data.acceptConversationTurn
import com.lexicon.data.conversationNote
import com.lexicon.data.StudioMatch
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.lexicon.data.studioLanguageName
import com.lexicon.data.studioLanguageCode
import com.lexicon.data.studioLookup
import com.lexicon.data.rememberStudioPair
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import android.content.Intent
import android.Manifest
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.sp
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconData
import com.lexicon.data.NoteCategory
import com.lexicon.ui.theme.DisplayFontFamily
import com.lexicon.ui.theme.LongFontFamily
import com.lexicon.ui.theme.BodyFontFamily
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.lexicon.data.LexiconViewModel


@Composable
internal fun TranslationStudioForm(vm: LexiconViewModel, initialText: String, ink: Color, accent: Color, card: Color, rule: Color, initialSource: String? = null, initialTarget: String? = null) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val preferences = remember(context) { context.getSharedPreferences("language_pair", android.content.Context.MODE_PRIVATE) }
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code, it.name) } +
            listOf(StudioLanguage("en", "English")) +
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second, it.first) })
            .distinctBy { it.code }.sortedBy { it.name }
    }
    fun name(code: String) = languages.firstOrNull { it.code == code }?.name ?: code
    var draft by rememberSaveable { mutableStateOf(initialText.take(512)) }
    var source by rememberSaveable { mutableStateOf(initialSource?.let { code -> code.takeIf { languages.any { it.code == code } }.orEmpty() }
        ?: studioLanguageCode(preferences.getString("sourceName", "").orEmpty(), languages).orEmpty()) }
    var target by rememberSaveable { mutableStateOf(initialTarget?.takeIf { code -> code.isNotBlank() && code != source && languages.any { it.code == code } }
        ?: preferences.getString("target", "").orEmpty().takeIf { code -> code != source && languages.any { it.code == code } } ?: "") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var recentEncoded by rememberSaveable { mutableStateOf(preferences.getString("studioRecentPairs", "").orEmpty()) }
    val recent = recentEncoded.split(',').mapNotNull { StudioPair.decode(it) }.filter { pair ->
        languages.any { it.code == pair.source } && languages.any { it.code == pair.target }
    }
    val lookup = remember(submitted, source, target, state.catalogInfo) {
        if (submitted.isEmpty()) StudioLookup(emptyList(), emptyList())
        else studioLookup(vm.translationEntries(submitted, source.takeIf { it.isNotEmpty() }?.let(::name)),
            source, target, languages, vm::translationsFor)
    }
    fun changeText(value: String) { draft = value.take(512).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }; submitted = "" }
    fun chooseSource(code: String) { source = code; if (code.isNotEmpty() && code == target) target = ""; submitted = "" }
    fun chooseTarget(code: String) { target = code; if (code.isNotEmpty() && code == source) source = ""; submitted = "" }
    val detectedCode = lookup.sources.singleOrNull()?.let { studioLanguageCode(it, languages) }
    val swapSource = source.ifBlank { detectedCode.orEmpty() }
    LaunchedEffect(submitted, lookup.matches, source, target) {
        if (submitted.isEmpty() || lookup.matches.isEmpty() || target.isEmpty()) return@LaunchedEffect
        val actual = source.ifBlank { detectedCode.orEmpty() }
        if (actual.isEmpty() || actual == target) return@LaunchedEffect
        val updated = rememberStudioPair(recent, StudioPair(actual, target)).joinToString(",") { it.encoded }
        recentEncoded = updated
        preferences.edit().putString("studioRecentPairs", updated).apply()
    }
    var feedback by remember { mutableStateOf("") }
    var listen by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LanguagePairBar(ink,accent,rule,
            if (swapSource.isNotEmpty() && target.isNotEmpty() && swapSource != target) ({
                source = target; target = swapSource; submitted = ""
            }) else null,
            from = {
                StudioLanguagePicker("From", if (source.isBlank()) "Auto" else name(source),languages,"Auto",ink,accent,::chooseSource)
            }, to = {
                StudioLanguagePicker("To", if (target.isBlank()) "All languages" else name(target),languages,"All languages",ink,accent,::chooseTarget)
            })
        DraftInput(draft, { feedback = ""; changeText(it) }, "studio-input", "Word or phrase",512,ink,accent,rule) {
            ToolIcon(Icons.Outlined.ContentPaste,"Paste",writingInk) {
                val paste = clipboard.getText()?.text
                if (!paste.isNullOrBlank()) {
                    changeText(paste)
                    feedback = if (paste.length > 512) "Only the first 512 text units fit. Use passage translation for longer text." else ""
                } else feedback = "No text on the clipboard"
            }
            ToolIcon(Icons.Outlined.Mic,"Voice input",writingInk) { listen = !listen; focus.clearFocus() }
            ToolIcon(Icons.Outlined.PhotoCamera,"Camera Translator",writingInk) { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 1)) }
            ToolIcon(Icons.Outlined.Close,"Clear",writingInk,draft.isNotEmpty()) { changeText(""); feedback = "" }
        }
        if (feedback.isNotEmpty()) Text(feedback,color = accent)
        LocalLanguageSuggestions(draft,languages,ink,onSelect = ::chooseSource)
        if (listen) {
            if (source.isNotBlank()) InterpreterMicrophone(source,::changeText)
            else Text("Choose a source language to use the microphone.",color = ink)
        }
        Button(onClick = { focus.clearFocus(); submitted = draft.trim() },enabled = draft.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("studio-translate")) {
            Text("Find translations",fontSize = 16.sp)
        }
        Text(when {
            state.catalogLoading -> "Checking the offline library…"
            state.catalogInfo == null -> "Starter dictionary · limited coverage"
            state.catalogInfo?.developmentOnly == true -> "Partial development dictionary"
            else -> "Offline dictionary · exact matches"
        },color = accent,fontSize = 13.sp)
        if (submitted.isNotEmpty()) {
            val matches = lookup.matches
            var shown by rememberSaveable(submitted,source,target) { mutableStateOf(8) }
            if (matches.isEmpty()) {
                Text("No match for this language pair. Try another language or a single word.",color = ink,fontSize = 16.sp)
            } else {
                Text("Dictionary results",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                if (source.isBlank() && lookup.sources.size > 1) {
                    Text("Choose a source language to narrow these results.",color = accent,fontSize = 14.sp)
                }
                Column {
                    matches.take(shown).forEach { match ->
                        val result = match.translation
                        Row(Modifier.fillMaxWidth().testTag("studio-result:" + match.entry.id + ":" + result.code)
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                vm.openChild(ChildPage(ChildKind.TRANSLATION, result.identity), match.entry)
                            }.heightIn(min = 56.dp).padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(result.translated, color = ink, fontFamily = LongFontFamily, fontSize = 21.sp, lineHeight = 28.sp)
                                val detail = listOf(studioLanguageName(match.entry.language) + " → " + result.language,
                                    match.entry.partOfSpeechLabel, result.sourceLanguage.takeUnless { it == result.code }.orEmpty())
                                Text(detail.filter { it.isNotBlank() }.joinToString(" · "), color = accent, fontSize = 14.sp)
                                if (result.sense.isNotBlank()) Text(result.sense, color = ink, fontFamily = LongFontFamily,fontSize = 15.sp)
                            }
                            Icon(Icons.Outlined.ChevronRight, null, tint = accent)
                        }
                        HorizontalDivider(color = rule)
                    }
                }
                if (shown < matches.size) TextButton(onClick = { shown += 8 }) { Text("Show more results") }
            }
        }
        if (recent.isNotEmpty()) {
            Text("Recent language pairs", color = ink, fontFamily = DisplayFontFamily, fontSize = 20.sp)
            recent.forEach { pair ->
                OutlinedButton(onClick = { source = pair.source; target = pair.target; submitted = "" },
                    modifier = Modifier.fillMaxWidth()) { Text(name(pair.source) + " → " + name(pair.target)) }
            }
            TextButton(onClick = { recentEncoded = ""; preferences.edit().remove("studioRecentPairs").apply() }) { Text("Clear recent pairs") }
        }
        Text("More ways to translate",color = ink,fontFamily = DisplayFontFamily,fontSize = 21.sp)
        listOf(9 to "Passage on device",3 to "Import a document",5 to "Selected text",6 to "Shared text and images").forEach { (index,title) ->
            WorkLink(title,ink,accent) {
                vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,if (index == 9 || index == 5) draft else "",index,
                    sourceCode = source,targetCode = target))
            }
        }
        WorkLink("Translation history",ink,accent) { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 4)) }
    }
}

@Composable
internal fun ConversationTranslator(vm: LexiconViewModel, ink: Color, accent: Color, card: Color, rule: Color, voice: Boolean) {
    val state by vm.uiState.collectAsState()
    val session = state.conversation
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code, it.name) } +
            listOf(StudioLanguage("en", "English")) + LexiconData.thirtySixLanguages.map { StudioLanguage(it.second, it.first) })
            .distinctBy { it.code }.sortedBy { it.name }
    }
    fun name(code: String) = languages.firstOrNull { it.code == code }?.name ?: code
    var submitted by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var visibleCount by rememberSaveable { mutableStateOf(20) }
    var microphoneBusy by remember { mutableStateOf(false) }
    val sourceLanguage = name(session.source)
    val targetLanguage = name(session.target)
    val clean = session.draft.trim()
    val matches = remember(submitted, session.source, session.target, clean, state.catalogInfo) {
        if (submitted.isBlank() || submitted != clean || submitted.length > 512) emptyList()
        else studioLookup(vm.translationEntries(submitted, sourceLanguage), session.source, session.target,
            languages, vm::translationsFor).matches
    }
    fun updateDraft(text: String) {
        submitted = ""; status = ""; visibleCount = 20
        vm.editConversation { it.copy(draft = text.take(4096).let { value -> if (value.lastOrNull()?.isHighSurrogate() == true) value.dropLast(1) else value }) }
    }
    fun chooseSide(speaker: Int) {
        submitted = ""; status = ""
        vm.editConversation { it.copy(speaker = speaker) }
    }
    fun chooseLanguage(first: Boolean, code: String) {
        submitted = ""; status = ""; visibleCount = 20
        vm.editConversation { current ->
            if (first && code != current.second) current.copy(first = code)
            else if (!first && code != current.first) current.copy(second = code)
            else current
        }
    }
    fun accept(match: StudioMatch) {
        val updated = acceptConversationTurn(session, match, languages) ?: return
        vm.editConversation { if (it == session) updated else it }
        submitted = ""; status = ""; visibleCount = 20
    }
    LaunchedEffect(clean, session.source, session.target, session.autoLookup, microphoneBusy) {
        submitted = ""
        if (session.autoLookup && clean.isNotBlank() && clean.length <= 512 && !microphoneBusy) {
            delay(450)
            submitted = clean
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!microphoneBusy) {
            LanguagePairBar(ink,accent,rule,{ chooseSide(1 - session.speaker) }, from = {
                StudioLanguagePicker("From",sourceLanguage,languages.filter { it.code != session.target },"",ink,accent) {
                    chooseLanguage(session.speaker == 0,it)
                }
            },to = {
                StudioLanguagePicker("To",targetLanguage,languages.filter { it.code != session.source },"",ink,accent) {
                    chooseLanguage(session.speaker != 0,it)
                }
            })
        } else Text("$sourceLanguage → $targetLanguage",color = ink,fontFamily = LongFontFamily,fontSize = 18.sp)
        DraftInput(session.draft,::updateDraft,"conversation-input","Message in $sourceLanguage",4096,ink,accent,rule,!microphoneBusy) {
            ToolIcon(Icons.Outlined.ContentPaste,"Paste",writingInk,!microphoneBusy) {
                val text = clipboard.getText()?.text
                if (text.isNullOrBlank()) status = "No text on the clipboard" else updateDraft(text)
            }
            ToolIcon(Icons.Outlined.VolumeUp,"Hear message",writingInk,!microphoneBusy && clean.isNotEmpty()) {
                vm.pronounce(clean,sourceLanguage)
            }
            ToolIcon(Icons.Outlined.Close,"Clear",writingInk,!microphoneBusy && session.draft.isNotEmpty()) { updateDraft("") }
        }
        if (voice) {
            InterpreterMicrophone(session.source, ::updateDraft, onBusyChange = { microphoneBusy = it })
        }
        Button(onClick = { submitted = clean; visibleCount = 20 },
            enabled = !microphoneBusy && clean.isNotEmpty() && clean.length <= 512 && session.turns.size < CONVERSATION_TURN_LIMIT,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("conversation-lookup")) {
            Text("Find a translation",fontSize = 16.sp)
        }
        if (clean.length > 512) Text("Use passage translation for longer messages.",color = ink)
        if (!microphoneBusy && clean.isNotBlank() && session.turns.size < CONVERSATION_TURN_LIMIT) {
            WorkLink("Translate passage on device",ink,accent) {
                vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,clean,9,sourceCode = session.source,targetCode = session.target,
                    conversationSpeaker = session.speaker,conversationCount = session.turns.size))
            }
        }
        if (session.turns.size >= CONVERSATION_TURN_LIMIT) ChildParagraph("This journal holds 100 turns. Save or copy it, then start a new exchange.", ink)
        if (!microphoneBusy && submitted == clean && submitted.isNotBlank()) {
            Text("Choose what to send", color = ink, fontFamily = DisplayFontFamily, fontSize = 21.sp)
            if (matches.isEmpty()) ChildParagraph("No direct offline equivalent for this selection in the chosen language pair.", ink)
            matches.take(visibleCount).forEach { candidate ->
                OutlinedButton(onClick = { accept(candidate) }, enabled = session.turns.size < CONVERSATION_TURN_LIMIT,
                    modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(candidate.translation.translated, color = ink, fontFamily = DisplayFontFamily, fontSize = 19.sp)
                        Text(candidate.translation.sense.ifBlank { "Sense not recorded" }, color = ink, fontFamily = LongFontFamily, fontSize = 13.sp)
                        Text("Send this equivalent", color = accent, fontSize = 12.sp)
                    }
                }
            }
            if (matches.size > visibleCount) TextButton(onClick = { visibleCount += 20 }) { Text("Show more equivalents") }
        }
        if (!microphoneBusy) {
            val destination = if (voice) 0 else 1
            WorkLink(if (voice) "Text conversation" else "Voice interpreter",ink,accent) {
                val parent = state.readingHistory.lastOrNull()?.childPage
                if (parent?.kind == ChildKind.CONVERSATION && parent.index == destination) vm.navigateBack()
                else vm.openChild(ChildPage(ChildKind.CONVERSATION,index = destination))
            }
        }
        if (!microphoneBusy) WorkLink("Saved conversations",ink,accent) { vm.openChild(ChildPage(ChildKind.CONVERSATION,index = 2)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Look up as I type",Modifier.weight(1f),color = ink,fontSize = 15.sp)
            androidx.compose.material3.Switch(checked = session.autoLookup,onCheckedChange = { next -> vm.editConversation { it.copy(autoLookup = next) } })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Switch languages after sending",Modifier.weight(1f),color = ink,fontSize = 15.sp)
            androidx.compose.material3.Switch(checked = session.autoAdvance,onCheckedChange = { next -> vm.editConversation { it.copy(autoAdvance = next) } })
        }
        if (session.turns.isNotEmpty()) Text("Conversation · " + session.turns.size, color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
        session.turns.asReversed().forEach { turn ->
            val margin = if (turn.speaker == 0) Modifier.padding(end = 16.dp) else Modifier.padding(start = 16.dp)
            val paper = if (turn.speaker == 0) card else if (state.isDark) DarkSecondary.copy(alpha = .46f) else Color(0xFF657D5A).copy(alpha = .10f)
            Column(Modifier.fillMaxWidth().then(margin).background(paper, RoundedCornerShape(12.dp))
                .border(1.dp, rule, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Correspondent " + (turn.speaker + 1) + " · " + turn.sourceLanguage, color = accent, fontSize = 12.sp)
                SelectionContainer { Text(turn.original, color = ink, fontFamily = LongFontFamily, fontSize = 18.sp) }
                Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
                Text(turn.targetLanguage, color = accent, fontSize = 12.sp)
                SelectionContainer { Text(turn.translated, color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp) }
                if (turn.machineTranslated) ChildParagraph("Machine translation · review before use",ink)
                if (turn.sense.isNotBlank()) ChildParagraph(turn.sense, ink)
                TextButton(onClick = { vm.pronounce(turn.translated, turn.targetLanguage) }) { Text("Speak translation") }
                TextButton(onClick = { vm.pronounce(turn.original, turn.sourceLanguage) }) { Text("Speak original") }
                if (!turn.machineTranslated) TextButton(onClick = {
                    val entry = vm.resolveWord(turn.wordId)
                    if (entry != null && vm.translationsFor(entry).any { it.identity == turn.translationId })
                        vm.openChild(ChildPage(ChildKind.TRANSLATION, turn.translationId), entry)
                    else status = "This dictionary record is no longer available."
                }) { Text("Translation Result") }
            }
        }
        if (status.isNotBlank()) ChildParagraph(status, ink)
        if (session.turns.isNotEmpty()) {
            ChildParagraph("The conversation stays in this app session unless you explicitly keep an archive snapshot, save a note or share it.", ink)
            val transcript = remember(session.turns) { conversationNote(session.turns) }
            if (transcript.length > 32000) ChildParagraph("This exchange is too long for a portable note. Keep the complete correspondence in the archive instead.",ink)
            OutlinedButton(enabled = transcript.length <= 32000,onClick = {
                vm.addNote(NoteCategory.PERSONAL, "Correspondence", transcript).let {
                    recordTranslationHistory(context,TranslationHistoryItem(it.id,"Correspondence","note",
                        session.turns.map { turn -> turn.targetLanguage }.distinct().joinToString(" / "),
                        session.turns.size.toString() + " saved turns",System.currentTimeMillis(),
                        session.turns.map { turn -> turn.sourceLanguage }.distinct().joinToString(" / "),"Correspondence",true),explicit = true)
                    vm.openChild(ChildPage(ChildKind.NOTE, it.id))
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Save correspondence") }
            OutlinedButton(enabled = transcript.length <= 262144,onClick = { clipboard.setText(AnnotatedString(transcript)); status = "Correspondence copied." }, modifier = Modifier.fillMaxWidth()) { Text("Copy correspondence") }
            OutlinedButton(enabled = transcript.length <= 262144,onClick = {
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, transcript)
                }, "Share correspondence"))
            }, modifier = Modifier.fillMaxWidth()) { Text("Share correspondence") }
            TextButton(onClick = { confirm = true }) { Text("Clear correspondence") }
        }
    }
    if (confirm) InlineConfirmation(onDismissRequest = { confirm = false },
        title = { Text("Clear this correspondence?") }, text = { Text("The current draft and exchanged turns will be removed. Saved notes are not affected.") },
        confirmButton = { TextButton(onClick = {
            vm.editConversation { it.copy(draft = "", turns = emptyList(), speaker = 0) }
            submitted = ""; status = ""; confirm = false
        }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
}

@Composable
private fun InterpreterMicrophone(language: String, onTranscript: (String) -> Unit, onBusyChange: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val deliver by rememberUpdatedState(onTranscript)
    val busyChanged by rememberUpdatedState(onBusyChange)
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var listening by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var waitingPermission by remember { mutableStateOf(false) }
    var requestedLanguage by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf("") }
    var level by remember { mutableStateOf(0f) }
    val busy = listening || waitingPermission

    fun stop(message: String = "", keepPreview: Boolean = false) {
        val previous = recognizer
        recognizer = null
        // Invalidate the instance before calling cancel so late callbacks cannot publish.
        runCatching { previous?.cancel() }
        runCatching { previous?.destroy() }
        listening = false
        finishing = false
        waitingPermission = false
        requestedLanguage = ""
        level = 0f
        if (!keepPreview) preview = ""
        status = message
    }
    fun start() {
        stop()
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            status = "On-device speech recognition is unavailable. You can type above."
            return
        }
        val active = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
        if (active == null) {
            status = "Could not open the offline recognizer."
            return
        }
        recognizer = active
        active.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { if (recognizer === active) status = "Listening on this device…" }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) {
                if (recognizer === active && rmsdB.isFinite() && !finishing) level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                if (recognizer === active) { finishing = true; level = 0f; status = "Finishing transcription…" }
            }
            override fun onError(error: Int) {
                if (recognizer !== active) return
                stop("Speech could not be recognized offline for this language.", keepPreview = true)
            }
            override fun onResults(results: Bundle?) {
                if (recognizer !== active) return
                val finalText = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                if (finalText.isEmpty()) stop("No completed transcript was returned.", keepPreview = true)
                else {
                    stop("Transcript ready. Review the text before translation.")
                    deliver(finalText)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== active) return
                preview = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        listening = true
        status = "Preparing the offline microphone…"
        runCatching {
            active.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            })
        }.onFailure { stop("Could not start offline speech recognition.") }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (waitingPermission && requestedLanguage == language) {
            waitingPermission = false
            if (granted) start() else stop("Allow microphone access to transcribe speech.")
        }
    }
    LaunchedEffect(busy) { busyChanged(busy) }
    LaunchedEffect(listening) {
        if (listening) {
            delay(60_000)
            stop("Recording ended. Please start again or use the available draft.", keepPreview = true)
        }
    }
    DisposableEffect(language) {
        onDispose { stop(); busyChanged(false) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (listening) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(30.dp)) {
                val bars = listOf(.35f, .58f, .83f, 1f, .72f, .45f, .25f)
                bars.forEach { scale ->
                    Box(Modifier.width(4.dp).height((4f + 25f * level * scale).dp)
                        .background(androidx.compose.material3.MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)))
                }
                Spacer(Modifier.width(4.dp))
                Text(if (finishing) "Finishing" else "Microphone level", fontSize = 12.sp)
            }
        }
        OutlinedButton(enabled = !waitingPermission && !finishing, onClick = {
            if (listening) {
                finishing = true
                level = 0f
                status = "Finishing transcription…"
                runCatching { recognizer?.stopListening() }.onFailure { stop("Could not finish the recording.", keepPreview = true) }
            } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED) start()
            else {
                waitingPermission = true
                requestedLanguage = language
                status = "Microphone permission required."
                permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }, modifier = Modifier.heightIn(min = 48.dp).testTag("voice-record")) {
            Text(if (listening) "Finish listening" else "Start microphone")
        }
        if (busy) TextButton(onClick = { stop("Recording cancelled.") }) { Text("Cancel recording") }
        if (status.isNotEmpty()) Text(status, fontSize = 13.sp)
        if (preview.isNotBlank()) {
            Text(if (busy) "Live transcript · provisional" else "Unconfirmed transcript", fontSize = 12.sp)
            SelectionContainer { Text(preview, fontFamily = LongFontFamily, fontSize = 17.sp) }
            if (!busy) TextButton(onClick = {
                deliver(preview)
                preview = ""
                status = "Draft copied from an unconfirmed transcript. Review it carefully."
            }) { Text("Use provisional text") }
        }
    }
}

@Composable
internal fun ScanTranslationForm(vm: LexiconViewModel, page: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    if (page.index == 1) {
        ScanCaptureForm(vm, ink, accent, card, rule, page.key.takeIf { page.shareKind == "image" })
    } else {
        val draft = state.scanDrafts.firstOrNull { it.id == page.key }
        if (draft == null) {
            ChildParagraph("This scan has expired. Photograph the page again or choose an image to start a new scan.", ink)
            ScanCaptureForm(vm, ink, accent, card, rule)
        } else {
            ScanReviewForm(vm, draft, ink, accent, card, rule)
        }
    }
}

@Composable
private fun ScanReviewForm(vm: LexiconViewModel, draft: ScanDraft, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code, it.name) } +
            listOf(StudioLanguage("en", "English")) + LexiconData.thirtySixLanguages.map { StudioLanguage(it.second, it.first) })
            .distinctBy { it.code }.sortedBy { it.name }
    }
    var field by rememberSaveable(draft.id, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(draft.text)) }
    var source by rememberSaveable(draft.id) { mutableStateOf(draft.source) }
    var uncertainOnly by rememberSaveable(draft.id) { mutableStateOf(true) }
    var confirmRestore by remember { mutableStateOf(false) }
    var status by rememberSaveable(draft.id) { mutableStateOf("") }
    var shown by rememberSaveable(draft.id) { mutableStateOf(12) }
    val original = draft.lines.withIndex().filter { !uncertainOnly || (it.value.confidence ?: 0f) < .65f }
    val from = minOf(field.selection.start, field.selection.end).coerceIn(0, field.text.length)
    val to = maxOf(field.selection.start, field.selection.end).coerceIn(from, field.text.length)
    val selected = field.text.substring(from, to)
    val passage = selected.ifBlank { field.text }.trim()
    val language = languages.firstOrNull { it.code == source }?.name ?: "Not specified"
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE MANUSCRIPT CORRECTOR", color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.3.sp)
        ChildParagraph("Read the captured words as a manuscript. Correct any letters or punctuation before keeping or looking up the passage.", ink)
        if (draft.truncated) ChildParagraph("This scan reached the local page limit. Scan a smaller portion for the remaining text.", ink)
        StudioLanguagePicker("Source language", language, languages, "Not specified", ink, accent) { source = it }
        Column(Modifier.fillMaxWidth().background(card, RoundedCornerShape(12.dp)).border(1.dp, rule, RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Reviewed manuscript", color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp)
            OutlinedTextField(field, { incoming ->
                val text = boundedScanText(incoming.text)
                field = if (text == incoming.text) incoming else TextFieldValue(text,
                    TextRange(incoming.selection.start.coerceAtMost(text.length), incoming.selection.end.coerceAtMost(text.length)))
                status = ""
            }, label = { Text("Correct recognized text") }, modifier = Modifier.fillMaxWidth().testTag("scan-editor"),
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = LongFontFamily, fontSize = 18.sp, color = ink),
                minLines = 6, maxLines = 14)
            Text(field.text.codePointCount(0, field.text.length).toString() + " characters · " +
                if (field.text == draft.text) "Original recognition" else "Edited", color = accent, fontSize = 12.sp)
            if (selected.isNotEmpty()) {
                Text("Selection · " + selected.codePointCount(0, selected.length) + " characters", color = accent, fontSize = 13.sp)
                SelectionContainer { ChildParagraph(selected, ink) }
                TextButton(onClick = { clipboard.setText(AnnotatedString(selected)); status = "Selection copied." }) { Text("Copy selection") }
            } else ChildParagraph("Touch and hold text to select a word or phrase.", ink)
            TextButton(onClick = { confirmRestore = true }, enabled = field.text != draft.text) { Text("Restore original recognition") }
        }
        Text("Marginal notes", color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
        ChildParagraph("Recognition confidence is available per line, not per character. These annotations refer to the original scan, not your corrected text.", ink)
        OutlinedButton(onClick = { uncertainOnly = !uncertainOnly; shown = 12 }, modifier = Modifier.fillMaxWidth()) {
            Text(if (uncertainOnly) "Show every recognized line" else "Show lines to review")
        }
        if (original.isEmpty()) ChildParagraph("No lines in this view. Review the manuscript for spelling and punctuation anyway.", ink)
        original.take(shown).forEach { (index, line) ->
            Column(Modifier.fillMaxWidth().border(1.dp, rule, RoundedCornerShape(10.dp)).background(card, RoundedCornerShape(10.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Line " + (index + 1) + " · " + scanReviewLabel(line.confidence), color = accent, fontSize = 12.sp)
                SelectionContainer { ChildParagraph(line.text, ink) }
                TextButton(onClick = {
                    val at = field.text.indexOf(line.text)
                    if (at >= 0) { field = field.copy(selection = TextRange(at, at + line.text.length)); status = "Original line selected in the manuscript." }
                    else status = "This original line no longer matches the edited manuscript."
                }) { Text("Locate in manuscript") }
            }
        }
        if (original.size > shown) TextButton(onClick = { shown += 12 }) { Text("More lines") }
        Text("Keep or explore", color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
        ChildParagraph("Look up a word or recorded phrase of up to 512 text units, or translate a passage using the device translator.", ink)
        OutlinedButton(enabled = passage.isNotBlank() && passage.length <= 512, onClick = { vm.setDiscoveryDraft(passage); vm.openSearch() }, modifier = Modifier.fillMaxWidth()) { Text("Use reviewed text in dictionary search") }
        Button(enabled = passage.isNotBlank() && passage.length <= 512, onClick = {
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = passage, sourceCode = source))
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("scan-translate")) { Text("Explore selected text in Translation Studio") }
        OutlinedButton(enabled = passage.isNotBlank(), onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, passage, 9, sourceCode = source)) }, modifier = Modifier.fillMaxWidth()) { Text("Translate selected passage on device") }
        OutlinedButton(enabled = field.text.isNotBlank(), onClick = {
            vm.addNote(NoteCategory.PERSONAL, "Scanned manuscript · " + language, field.text).let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
        }, modifier = Modifier.fillMaxWidth()) { Text("Keep reviewed manuscript in Notes") }
        OutlinedButton(enabled = field.text.isNotBlank(), onClick = {
            clipboard.setText(AnnotatedString(field.text)); status = "Reviewed manuscript copied."
        }, modifier = Modifier.fillMaxWidth()) { Text("Copy whole manuscript") }
        OutlinedButton(enabled = field.text.isNotBlank(), onClick = {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(Intent.EXTRA_TEXT, field.text)
            }, "Export reviewed manuscript"))
        }, modifier = Modifier.fillMaxWidth()) { Text("Export as plain text") }
        if (status.isNotBlank()) ChildParagraph(status, ink)
        ChildParagraph("The original scan stays separate. Nothing is added to your library unless you choose to keep it.", ink)
    }
    if (confirmRestore) InlineConfirmation(onDismissRequest = { confirmRestore = false },
        title = { Text("Restore recognized text?") }, text = { Text("Your corrections will be replaced by the original scan.") },
        confirmButton = { TextButton(onClick = { field = TextFieldValue(draft.text); status = "Original recognition restored."; confirmRestore = false }) { Text("Restore") } },
        dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Cancel") } })
}


/** Bounded camera image decode, preserving the physical orientation of the page. */
private fun decodeScanBitmap(context: android.content.Context, uri: Uri): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
            val factor = minOf(1.0, 2400.0 / longest)
            decoder.setTargetSize((info.size.width * factor).toInt().coerceAtLeast(1),
                (info.size.height * factor).toInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
    val bitmap = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("Unreadable photograph")
    val orientation = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            android.media.ExifInterface(stream).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)
        } ?: 1
    }.getOrDefault(1)
    val matrix = Matrix()
    when (orientation) {
        2 -> matrix.setScale(-1f, 1f)
        3 -> matrix.setRotate(180f)
        4 -> matrix.setScale(1f, -1f)
        5 -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
        6 -> matrix.setRotate(90f)
        7 -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
        8 -> matrix.setRotate(-90f)
    }
    if (matrix.isIdentity) return bitmap
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
        if (it !== bitmap) bitmap.recycle()
    }
}

@Composable
private fun ScanCaptureForm(vm: LexiconViewModel, ink: Color, accent: Color, card: Color, rule: Color, incomingImage: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languages = remember {
        (listOf(StudioLanguage("en", "English")) + LexiconData.thirtySixLanguages.map { StudioLanguage(it.second, it.first) })
            .distinctBy { it.code }.sortedBy { it.name }
    }
    var source by rememberSaveable { mutableStateOf("") }
    var script by rememberSaveable { mutableStateOf(OcrScript.LATIN.name) }
    var pendingPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var candidate by remember { mutableStateOf<ScanDraft?>(null) }
    var reading by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(true) }
    var attempt by remember { mutableStateOf(0L) }
    var status by remember { mutableStateOf("") }

    fun read(uri: Uri, temporary: File? = null) {
        val token = ++attempt
        val requestedSource = source
        val requestedScript = OcrScript.valueOf(script)
        reading = true
        candidate = null
        bitmap = null
        status = "Reading the page on this device…"
        scope.launch {
            val decoded = try {
                withContext(Dispatchers.IO) { decodeScanBitmap(context, uri) }
            } catch (_: Exception) {
                null
            } finally { temporary?.delete() }
            if (!active || token != attempt) return@launch
            if (decoded == null) {
                reading = false
                status = "This photograph could not be opened. Choose a readable image."
                return@launch
            }
            bitmap = decoded
            val recognizer = localTextRecognizer(requestedScript)
            try {
                recognizer.process(InputImage.fromBitmap(decoded, 0))
                    .addOnSuccessListener { result ->
                        if (!active || token != attempt) return@addOnSuccessListener
                        val lines = result.textBlocks.flatMap { block -> block.lines }.map { line ->
                            ScanLine(line.text, line.confidence)
                        }
                        val draft = prepareScanDraft(UUID.randomUUID().toString(), requestedSource, lines)
                        if (draft.lines.isEmpty()) status = "No readable ${requestedScript.label} lines were found. Try a clearer photograph."
                        else {
                            candidate = draft
                            status = "Page read · " + draft.lines.size + " recognized lines"
                        }
                    }
                    .addOnFailureListener {
                        if (active && token == attempt) status = "Text recognition failed on this device."
                    }
                    .addOnCompleteListener {
                        recognizer.close()
                        if (active && token == attempt) reading = false
                    }
            } catch (_: Exception) {
                recognizer.close()
                reading = false
                status = "Text recognition could not start."
            }
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingPhoto?.let(::File)
        pendingPhoto = null
        if (success && file != null && active) read(Uri.fromFile(file), file)
        else file?.delete()
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && active) read(uri)
    }
    DisposableEffect(Unit) {
        active = true
        onDispose { active = false; attempt += 1 }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var showGuide by rememberSaveable { mutableStateOf(false) }
        if (!reading) {
            OcrScriptPicker("Printed script", script, ink, accent) { selected ->
                if (script != selected && candidate != null) {
                    candidate = null
                    bitmap = null
                    status = "Select the image again to read it with the new script."
                }
                script = selected
            }
        } else {
            Text("Reading ${OcrScript.valueOf(script).label} text…", color = accent, fontFamily = LongFontFamily, fontSize = 17.sp)
        }
        Column(Modifier.fillMaxWidth().border(1.dp, rule, RoundedCornerShape(12.dp)).background(card, RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            val image = bitmap
            if (image != null) Image(image.asImageBitmap(), contentDescription = "Captured page", contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp))
            else if (!reading) {
                Text("Scan a printed page", color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp, lineHeight = 29.sp)
                Text("Keep the page flat and the text in focus.", color = ink, fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 22.sp)
            }
            if (status.isNotBlank()) ChildParagraph(status, ink)
            if (reading) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            candidate?.let { draft ->
                if (draft.truncated) ChildParagraph("Only the first part of this page fits the local scan limit.", ink)
                Button(onClick = { vm.openScanReview(draft.copy(source = source)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .testTag("scan-review")) { Text("Review recognized passage") }
            }
            if (incomingImage != null) OutlinedButton(enabled = !reading,onClick = {
                val uri = Uri.parse(incomingImage)
                if (uri.scheme == "content") read(uri) else status = "The shared image is unavailable."
            },modifier = Modifier.fillMaxWidth()) { Text("Read the shared image") }
            Button(enabled = !reading && pendingPhoto == null, onClick = {
                runCatching {
                    val directory = File(context.cacheDir, "word_scan").apply { mkdirs() }
                    // Remove abandoned captures from previous sessions, not a live camera file.
                    directory.listFiles()?.filter { it.name.startsWith("folio_") && System.currentTimeMillis() - it.lastModified() > 86_400_000 }?.forEach { it.delete() }
                    val file = File.createTempFile("folio_", ".jpg", directory)
                    pendingPhoto = file.absolutePath
                    camera.launch(FileProvider.getUriForFile(context, context.packageName + ".scanfiles", file))
                }.onFailure {
                    pendingPhoto?.let { File(it).delete() }
                    pendingPhoto = null
                    status = "No camera is available. Choose a photo instead."
                }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("scan-camera")) { Text("Open camera") }
            OutlinedButton(enabled = !reading, onClick = {
                runCatching { gallery.launch("image/*") }.onFailure { status = "No photo picker is available." }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Choose a photograph") }
            if (reading) TextButton(onClick = {
                attempt += 1; reading = false; candidate = null; bitmap = null
                status = "Scan cancelled."
            }) { Text("Cancel scan") }
        }
        StudioLanguagePicker("Reading language", languages.firstOrNull { it.code == source }?.name ?: "Not specified",
            languages, "Not specified", ink, accent) { source = it }
        Text("This language guides dictionary lookup. Images are processed on your device.",
            color = ink, fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 22.sp)
        WorkLink(if (showGuide) "Hide scanning tips" else "Supported scripts and scanning tips", ink, accent) { showGuide = !showGuide }
        if (showGuide) {
            Text("Choose the writing system on the page before scanning. Lexora can read Latin, Chinese, Devanagari, Japanese and Korean text. Avoid shadows and glare, then check the recognised passage before translating.",
                color = ink, fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 23.sp)
            Text("Camera photos stay out of your notebook. Scan reviews are available only during this session.",
                color = accent, fontFamily = LongFontFamily, fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}

/** The acquisition shelf keeps session copies and explicitly saved private snapshots. */
@Composable
internal fun DocumentTranslationForm(vm: LexiconViewModel, route: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedId by rememberSaveable { mutableStateOf(if (route.shareKind == "document") "" else route.key) }
    var pdfScript by rememberSaveable { mutableStateOf(OcrScript.LATIN.name) }
    var loading by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    var confirmRemoval by remember { mutableStateOf(false) }
    val document = state.manuscripts.firstOrNull { it.id == selectedId }
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code, it.name) } +
            listOf(StudioLanguage("en","English")) + LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) })
            .distinctBy { it.code }.sortedBy { it.name }
    }
    fun name(code: String) = languages.firstOrNull { it.code == code }?.name ?: "Not specified"
    fun importUri(uri: Uri) {
        if (loading || state.manuscripts.size >= 8) return
        val requestedScript = OcrScript.valueOf(pdfScript)
        loading = true; message = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val label = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }?.take(240) ?: "Imported text"
                    val imported = importReadingText(context,uri,label,requestedScript)
                    TranslationManuscript(UUID.randomUUID().toString(),label,imported.text.toByteArray(Charsets.UTF_8).size,
                        manuscriptSections(imported.text),sourceDescription = imported.description)
                }
            }
            result.onSuccess {
                if (vm.importManuscript(it)) {
                    selectedId = it.id; message = "Manuscript opened. Choose the reading languages below."
                } else message = "The translation desk is full. Close a manuscript first."
            }.onFailure { message = (it as? DocumentImportFailure)?.message ?: "This document could not be imported. Your previous manuscript is unchanged." }
            loading = false
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(::importUri)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().background(workPaper(ink),workShape).border(1.dp,rule,workShape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Description,null,tint = accent,modifier = Modifier.size(30.dp))
            Text("Read in two languages",color = ink,fontSize = 23.sp,fontFamily = LongFontFamily,lineHeight = 30.sp)
            Text("PDF, EPUB, DOCX, Markdown or plain text",color = accent,fontSize = 14.sp)
            Button(enabled = !loading && state.manuscripts.size < 8, onClick = {
                runCatching { picker.launch(readingDocumentMimeTypes) }.onFailure { message = "The document picker could not open." }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Choose a document",fontSize = 16.sp) }
        }
        if (!loading) OcrScriptPicker("Printed script for PDFs",pdfScript,ink,accent) { pdfScript = it }
        if (route.shareKind == "document") OutlinedButton(enabled = !loading && state.manuscripts.size < 8,onClick = {
            val uri = Uri.parse(route.key)
            if (uri.scheme == "content") importUri(uri) else message = "The shared document is unavailable."
        },modifier = Modifier.fillMaxWidth()) { Text("Import the shared manuscript") }
        if (state.manuscripts.size >= 8) ChildParagraph("Eight manuscripts are open. Remove one from this session before importing another.", ink)
        if (loading) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) ChildParagraph(message, ink)
        if (state.manuscriptStorageWarning) ChildParagraph("Some saved manuscripts could not be read. Their files have not been overwritten. Manage the shelf in Privacy & Data Control.",ink)
        if (state.manuscripts.isNotEmpty()) {
            Text("Manuscripts on the desk", color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
            state.manuscripts.asReversed().forEach { item ->
                OutlinedButton(onClick = { selectedId = item.id; message = "" }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(item.name, color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
                        Text(item.sections.size.toString() + " reading sections" + (if (item.id in state.keptManuscriptIds) " · Kept" else " · Session") + (if (item.id == selectedId) " · Selected" else ""), color = accent, fontSize = 12.sp)
                    }
                }
            }
        }
        if (document != null) {
            Column(Modifier.fillMaxWidth().background(card, RoundedCornerShape(12.dp)).border(1.dp, rule, RoundedCornerShape(12.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(document.name, color = ink, fontFamily = DisplayFontFamily, fontSize = 24.sp)
                ChildParagraph(document.sourceDescription.ifBlank { "UTF-8 reading text" } + " · " + document.text.toByteArray(Charsets.UTF_8).size + " reading-text bytes", ink)
                ChildParagraph(document.sections.size.toString() + " reading sections · not original printed page numbers", ink)
                if (document.translatedSections.isEmpty()) {
                    StudioLanguagePicker("Original language", name(document.source), languages, "Not specified", ink, accent) { code ->
                        vm.editManuscript(document.id) { it.copy(source = code, target = if (it.target == code) "" else it.target) }
                    }
                    StudioLanguagePicker("Destination language", name(document.target), languages.filter { it.code != document.source }, "All destinations", ink, accent) { code ->
                        vm.editManuscript(document.id) { it.copy(target = code) }
                    }
                } else ChildParagraph("Languages: " + name(document.source) + " → " + name(document.target) +
                    ". Remove supplied translations before changing languages.", ink)
                ChildParagraph(if (state.catalogLoading) "Checking the offline dictionary…" else if (state.catalogInfo == null)
                    "Starter dictionary available. Coverage varies by language." else "Offline dictionary available. Individual word coverage varies.", ink)
                Text("First leaf", color = accent, fontFamily = DisplayFontFamily, fontSize = 16.sp)
                SelectionContainer { ChildParagraph(document.sections.first().take(300), ink) }
                Button(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = document.id, index = 7)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Open Bilingual Document Reader") }
                OutlinedButton(onClick = {
                    vm.openChild(ChildPage(ChildKind.READING_LIBRARY, key = document.id, index = 1, shareKind = "manuscript"))
                }, modifier = Modifier.fillMaxWidth()) { Text("Import Book & Document") }
                ManuscriptKeepControls(vm, document.id, ink)
                TextButton(onClick = { confirmRemoval = true }) { Text("Remove this manuscript") }
            }
        }
        Text("Import limits",color = ink,fontFamily = LongFontFamily,fontSize = 20.sp)
        listOf("PDF" to "12 pages · 16 MiB", "EPUB & DOCX" to "16 MiB · unprotected text", "Extracted text" to "256 KiB").forEach { (name,value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name,Modifier.weight(1f),color = ink,fontSize = 14.sp)
                Text(value,Modifier.weight(1.25f),color = accent,fontSize = 14.sp)
            }
            HorizontalDivider(color = rule)
        }
        Text("Files stay on this device. Check scanned text for errors. Use Keep manuscript to save translations, notes and your place.",color = ink,fontSize = 15.sp,lineHeight = 22.sp)
        Text("Plain text supports UTF-8 and BOM-marked UTF-16. Imports omit images, layout and protected content.",color = accent,fontSize = 13.sp)
    }
    if (confirmRemoval && document != null) InlineConfirmation(
        onDismissRequest = { confirmRemoval = false }, title = { Text("Remove this manuscript?") },
        text = { Text("This removes the session and any saved manuscript snapshot, including its notes and supplied translations. Original files, notebook entries and reading-library copies are unchanged.") },
        confirmButton = { TextButton(onClick = {
            if (vm.removeManuscript(document.id)) selectedId = "" else message = "Unable to remove the saved copy. Nothing has been discarded."
            confirmRemoval = false
        }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text("Cancel") } })
}

@Composable
private fun ManuscriptKeepControls(vm: LexiconViewModel, id: String, ink: Color) {
    val state by vm.uiState.collectAsState()
    val kept = id in state.keptManuscriptIds
    val changed = id in state.dirtyManuscriptIds
    var status by rememberSaveable(id) { mutableStateOf("") }
    ChildParagraph(if (!kept) "Session only. Keep a private snapshot to reopen this manuscript after restarting."
        else if (changed) "There are changes since your last saved snapshot."
        else "Saved on this device, outside system backup.",ink)
    OutlinedButton(enabled = !kept || changed,onClick = {
        status = if (vm.keepManuscript(id)) "Manuscript snapshot saved." else "Unable to save this snapshot. The previous saved version and current session are unchanged."
    },modifier = Modifier.fillMaxWidth()) { Text(if (kept) "Save manuscript changes" else "Keep manuscript") }
    if (status.isNotEmpty()) ChildParagraph(status,ink)
}

@Composable
internal fun BilingualDocumentReader(vm: LexiconViewModel, route: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val id = route.key
    val doc = state.manuscripts.firstOrNull { it.id == id }
    if (doc == null || doc.sections.isEmpty()) {
        ChildParagraph("This manuscript is no longer open. Return to the acquisition shelf.", ink)
        return
    }
    val position = doc.position.coerceIn(doc.sections.indices)
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) } + listOf(StudioLanguage("en","English")) +
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) }).distinctBy { it.code }
    }
    fun languageName(code: String) = languages.firstOrNull { it.code == code }?.name ?: "Unspecified language"
    if(route.index == 10){
        ManuscriptTextSearch(doc.sections,doc.translatedSections,ink,accent,"Leaf"){index ->
            vm.editManuscript(id){it.copy(position=index)};vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,id,7))
        }
        return
    }
    if (route.index == 8) {
        ManuscriptAnnotations(vm, doc, position, languageName(doc.target), ink, accent, card, rule)
        return
    }
    var selected by rememberSaveable(id) { mutableStateOf("") }
    var submitted by rememberSaveable(id) { mutableStateOf("") }
    var reverse by rememberSaveable(id) { mutableStateOf(false) }
    var showBookmarks by rememberSaveable(id) { mutableStateOf(false) }
    var resultLimit by rememberSaveable(id) { mutableStateOf(20) }
    var jump by rememberSaveable(id, position) { mutableStateOf((position + 1).toString()) }
    val lookupSource = if (reverse && doc.target.isNotBlank()) doc.target else doc.source
    val lookupTarget = if (reverse && doc.target.isNotBlank()) doc.source else doc.target
    val matches = remember(submitted, lookupSource, lookupTarget, state.catalogInfo) {
        if (submitted.isBlank()) emptyList() else studioLookup(vm.translationEntries(submitted, languages.firstOrNull { it.code == lookupSource }?.name),
            lookupSource, lookupTarget, languages, vm::translationsFor).matches
    }
    fun move(index: Int) {
        if (index !in doc.sections.indices) return
        vm.editManuscript(id) { it.copy(position = index) }
        selected = ""; submitted = ""; resultLimit = 20
    }
    val translation = doc.translatedSections[position]
    val scale = LocalConfiguration.current.fontScale
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE READING ROOM", color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.3.sp)
        Text(doc.name, fontFamily = DisplayFontFamily, fontSize = 24.sp, color = ink)
        ManuscriptKeepControls(vm, doc.id, ink)
        OutlinedButton(onClick={vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,id,10))},modifier=Modifier.fillMaxWidth()){Text("Search original and translated leaves")}
        Text("Leaf " + (position + 1) + " of " + doc.sections.size + " · " + doc.translatedSections.size + " supplied translations",
            color = accent, fontSize = 13.sp)
        androidx.compose.material3.LinearProgressIndicator(progress = (position + 1).toFloat() / doc.sections.size, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            TextButton(enabled = position > 0, onClick = { move(position - 1) }) { Text("Previous") }
            Spacer(Modifier.weight(1f))
            TextButton(enabled = position < doc.sections.lastIndex, onClick = { move(position + 1) }) { Text("Next") }
        }
        StudioLanguagePicker("Reading view", doc.displayMode, listOf("Original","Translation","Facing leaves").map { StudioLanguage(it,it) },
            "", ink, accent) { mode -> vm.editManuscript(id) { it.copy(displayMode = mode) } }
        val original: @Composable (Modifier) -> Unit = { modifier ->
            ManuscriptLeaf(modifier, "I · ORIGINAL", languageName(doc.source), doc.sections[position], doc.largeType, doc.spacious, ink, accent, card, rule)
        }
        val translated: @Composable (Modifier) -> Unit = { modifier ->
            ManuscriptLeaf(modifier, if (position in doc.machineTranslatedLeaves) "II · MACHINE TRANSLATION" else "II · SUPPLIED TRANSLATION", languageName(doc.target),
                translation ?: "No supplied translation for this leaf. Add one in the annotations below.", doc.largeType, doc.spacious, ink, accent, card, rule)
        }
        if (doc.displayMode == "Facing leaves") {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 600.dp && scale <= 1.2f) Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    original(Modifier.weight(1f)); translated(Modifier.weight(1f))
                } else Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    original(Modifier.fillMaxWidth()); translated(Modifier.fillMaxWidth())
                }
            }
        } else if (doc.displayMode == "Translation") translated(Modifier.fillMaxWidth())
        else original(Modifier.fillMaxWidth())
        OutlinedButton(onClick = { vm.editManuscript(id) {
            it.copy(bookmarks = if (position in it.bookmarks) it.bookmarks - position else it.bookmarks + position)
        } }, modifier = Modifier.fillMaxWidth()) { Text(if (position in doc.bookmarks) "Remove this bookmark" else "Bookmark this leaf") }
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = id, index = 8)) },
            modifier = Modifier.fillMaxWidth()) { Text("Annotations & supplied translation") }
        doc.notes[position]?.takeIf { it.isNotBlank() }?.let {
            Text("From your margin", color = accent, fontFamily = DisplayFontFamily, fontSize = 17.sp)
            SelectionContainer { ChildParagraph(it, ink) }
        }
        Text("Reading controls", color = ink, fontFamily = DisplayFontFamily, fontSize = 20.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            TextButton(onClick = { vm.editManuscript(id) { it.copy(largeType = !it.largeType) } }) { Text(if (doc.largeType) "Standard type" else "Larger type") }
            TextButton(onClick = { vm.editManuscript(id) { it.copy(spacious = !it.spacious) } }) { Text(if (doc.spacious) "Closer lines" else "Spacious lines") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(jump, { jump = it.filter(Char::isDigit).take(5) }, label = { Text("Leaf number") }, modifier = Modifier.weight(1f), singleLine = true)
            TextButton(enabled = jump.toIntOrNull()?.let { it in 1..doc.sections.size } == true, onClick = { jump.toIntOrNull()?.let { move(it - 1) } }) { Text("Go") }
        }
        TextButton(onClick = { showBookmarks = !showBookmarks }) { Text(if (showBookmarks) "Hide bookmarks" else "Bookmarks · " + doc.bookmarks.size) }
        if (showBookmarks) {
            if (doc.bookmarks.isEmpty()) ChildParagraph("No bookmarked leaves yet.", ink)
            doc.bookmarks.sorted().filter { it in doc.sections.indices }.forEach { mark ->
                TextButton(onClick = { move(mark) }) { Text("Leaf " + (mark + 1)) }
            }
        }
        Text("A word in the margin", color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
        ChildParagraph("Select and copy a word from the manuscript, then paste it here. The dictionary never silently invents a translated passage.", ink)
        if (doc.target.isNotBlank()) TextButton(onClick = { reverse = !reverse; submitted = ""; resultLimit = 20 }) {
            Text("Look up in " + languageName(lookupSource) + " · Change direction")
        }
        OutlinedTextField(selected, { selected = it.take(512); submitted = "" }, label = { Text("Selected word or phrase") }, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = { clipboard.getText()?.text?.let { selected = it.take(512); submitted = "" } }) { Text("Paste selection") }
        Button(enabled = selected.isNotBlank(), onClick = { submitted = selected.trim(); resultLimit = 20 }, modifier = Modifier.fillMaxWidth()) { Text("Find recorded equivalents") }
        if (submitted.isNotBlank() && matches.isEmpty()) ChildParagraph("No recorded translation for this selection.", ink)
        matches.take(resultLimit).forEach { match ->
            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, match.translation.identity), match.entry) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth()) {
                    Text(match.translation.translated, color = ink, fontFamily = DisplayFontFamily, fontSize = 19.sp)
                    Text(match.translation.language + " · " + match.entry.partOfSpeechLabel, color = accent, fontSize = 12.sp)
                    if (match.translation.sense.isNotBlank()) ChildParagraph(match.translation.sense, ink)
                }
            }
        }
        if (matches.size > resultLimit) TextButton(onClick = { resultLimit += 20 }) { Text("More equivalents") }
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, key = doc.sections[position], index = 4, sourceCode = doc.source)) },
            modifier = Modifier.fillMaxWidth()) { Text("Explore this original passage") }
        OutlinedButton(onClick = {
            val body = buildString {
                append(doc.name); append("\nLeaf "); append(position + 1); append("\n\nOriginal:\n"); append(doc.sections[position])
                translation?.let { append(if (position in doc.machineTranslatedLeaves) "\n\nMachine translation:\n" else "\n\nSupplied translation:\n"); append(it) }
                doc.notes[position]?.let { append("\n\nReading note:\n"); append(it) }
            }
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, body) }, "Export reading leaf"))
        }, modifier = Modifier.fillMaxWidth()) { Text("Share this leaf") }
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, key = doc.id, index = 1, shareKind = "manuscript")) }, modifier = Modifier.fillMaxWidth()) { Text("Import Book & Document") }
        OutlinedButton(onClick = { vm.navigateBack() }, modifier = Modifier.fillMaxWidth()) { Text("Back to acquisition shelf") }
    }
}

@Composable
private fun ManuscriptLeaf(modifier: Modifier, heading: String, language: String, body: String, large: Boolean, spacious: Boolean,
                           ink: Color, accent: Color, card: Color, rule: Color) {
    Column(modifier.background(card, RoundedCornerShape(12.dp)).border(1.dp, rule, RoundedCornerShape(12.dp)).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(heading, color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.sp)
        Text(language, color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
        Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
        SelectionContainer { Text(body, color = ink, fontFamily = LongFontFamily, fontSize = if (large) 23.sp else 18.sp,
            lineHeight = ((if (large) 33 else 27) + if (spacious) 5 else 0).sp) }
    }
}

@Composable
private fun ManuscriptAnnotations(vm: LexiconViewModel, doc: TranslationManuscript, position: Int, targetName: String,
                                  ink: Color, accent: Color, card: Color, rule: Color) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var note by rememberSaveable(doc.id, position) { mutableStateOf(doc.notes[position].orEmpty()) }
    var translation by rememberSaveable(doc.id, position) { mutableStateOf(doc.translatedSections[position].orEmpty()) }
    var lastAttached by rememberSaveable(doc.id, position) { mutableStateOf(doc.translatedSections[position].orEmpty()) }
    LaunchedEffect(doc.translatedSections[position]) {
        val current = doc.translatedSections[position].orEmpty()
        if (current != lastAttached) { translation = current; lastAttached = current }
    }
    var message by rememberSaveable(doc.id, position) { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE READER'S MARGINALIA", color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.3.sp)
        ManuscriptLeaf(Modifier.fillMaxWidth(), "ORIGINAL · LEAF " + (position + 1), doc.name, doc.sections[position], false, true, ink, accent, card, rule)
        Text("Personal reading note", color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
        OutlinedTextField(note, { note = it.take(4096); message = "" }, label = { Text("Your observations") },
            modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 8)
        Button(onClick = {
            vm.editManuscript(doc.id) { it.copy(notes = if (note.isBlank()) it.notes - position else it.notes + (position to note.trim())) }
            message = "Reading note saved in the open manuscript. Keep or update its snapshot to retain it after restart."
        }, modifier = Modifier.fillMaxWidth()) { Text("Save reading note") }
        OutlinedButton(enabled = note.isNotBlank(), onClick = {
            val title = doc.name + " · Leaf " + (position + 1)
            val supplied = doc.translatedSections[position]
            vm.addNote(NoteCategory.PERSONAL, title, doc.sections[position] + (supplied?.let { (if (position in doc.machineTranslatedLeaves) "\n\nMachine translation:\n" else "\n\nSupplied translation:\n") + it } ?: "") + "\n\nReading note:\n" + note.trim()).let {
                recordTranslationHistory(context,TranslationHistoryItem(it.id,title,"note",targetName,"Saved manuscript annotation",
                    System.currentTimeMillis(),doc.source,"Manuscript",true),explicit = true)
                vm.openChild(ChildPage(ChildKind.NOTE,it.id))
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Keep in my notebook") }
        Text("Supplied translation", color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
        if (position in doc.machineTranslatedLeaves) ChildParagraph("The attached text originated from machine translation. Review it before use.",ink)
        if (doc.target.isBlank()) ChildParagraph("Choose a destination language on the acquisition shelf before attaching a translation.", ink)
        else {
            ChildParagraph("Attach reviewed text in " + targetName + ". Machine translations need review before you keep them.", ink)
            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, doc.sections[position], 9, sourceCode = doc.source, targetCode = doc.target, manuscriptId = doc.id, manuscriptLeaf = position)) }, modifier = Modifier.fillMaxWidth()) { Text("Translate this leaf on device") }
            OutlinedTextField(translation, { translation = it.take(8192); message = "" }, label = { Text("Translation for this leaf") },
                modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 12)
            TextButton(onClick = { clipboard.getText()?.text?.let { translation = it.take(8192); message = "" } }) { Text("Paste translation") }
            Button(enabled = translation.isNotBlank(), onClick = {
                vm.editManuscript(doc.id) { it.copy(translatedSections = it.translatedSections + (position to translation), displayMode = "Facing leaves",
                    machineTranslatedLeaves = it.machineTranslatedLeaves) }
                message = "Supplied translation attached."
            }, modifier = Modifier.fillMaxWidth()) { Text("Attach to this leaf") }
            if (position in doc.translatedSections) TextButton(onClick = { confirmClear = true }) { Text("Remove supplied translation") }
        }
        if (message.isNotBlank()) ChildParagraph(message, ink)
        ManuscriptKeepControls(vm, doc.id, ink)
        OutlinedButton(onClick = { vm.navigateBack() }, modifier = Modifier.fillMaxWidth()) { Text("Return to the reading room") }
    }
    if (confirmClear) InlineConfirmation(onDismissRequest = { confirmClear = false }, title = { Text("Remove supplied translation?") },
        text = { Text("Only the attached translation of this leaf will be removed. The original manuscript is unchanged.") },
        confirmButton = { TextButton(onClick = {
            vm.editManuscript(doc.id) { it.copy(translatedSections = it.translatedSections - position, machineTranslatedLeaves = it.machineTranslatedLeaves - position) }
            translation = ""; confirmClear = false; message = "Supplied translation removed."
        }) { Text("Remove") } }, dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } })
}

internal data class TranslationHistoryItem(
    val wordId: String,
    val original: String,
    val translationId: String,
    val language: String,
    val translated: String,
    val date: Long,
    val source: String = "",
    val kind: String = "Word",
    val saved: Boolean = false,
) {
    val identity: String get() = kind + "\u001f" + wordId + "\u001f" + translationId
    val pair: String get() = (source.ifBlank { "Source not recorded" }) + " → " + language.ifBlank { "Unspecified" }
}

internal fun readTranslationHistory(preferences: android.content.SharedPreferences): List<TranslationHistoryItem> {
    val json = runCatching { org.json.JSONArray(preferences.getString("entries", "[]")) }
        .getOrElse { org.json.JSONArray() }
    return (0 until json.length()).mapNotNull { index ->
        json.optJSONObject(index)?.let {
            TranslationHistoryItem(it.optString("wordId"), it.optString("original"), it.optString("translationId"),
                it.optString("language"), it.optString("translated"), it.optLong("date"), it.optString("source"),
                it.optString("kind","Word"), it.optBoolean("saved",false))
        }
    }.filter { it.wordId.isNotBlank() && it.kind in setOf("Word","Correspondence","Manuscript","Passage") }.distinctBy { it.identity }
}

internal fun writeTranslationHistory(preferences: android.content.SharedPreferences, history: List<TranslationHistoryItem>) {
    val json = org.json.JSONArray()
    history.forEach { entry ->
        json.put(org.json.JSONObject().put("wordId", entry.wordId).put("original", entry.original)
            .put("translationId", entry.translationId).put("language", entry.language)
            .put("translated", entry.translated).put("date", entry.date).put("source",entry.source)
            .put("kind",entry.kind).put("saved",entry.saved))
    }
    preferences.edit().putString("entries", json.toString()).apply()
}

internal fun recordTranslationHistory(context: android.content.Context, item: TranslationHistoryItem, explicit: Boolean = false) {
    val preferences = context.getSharedPreferences("translation_history", android.content.Context.MODE_PRIVATE)
    if (!explicit && (!preferences.getBoolean("recordWords",true) || !com.lexicon.data.ActivityPrivacy(context).recording || !com.lexicon.data.LexiconPrefs(context).recordsViewedHistory())) return
    val existing = readTranslationHistory(preferences)
    val previous = existing.firstOrNull { it.identity == item.identity }
    val updated = item.copy(saved = item.saved || previous?.saved == true)
    val combined = listOf(updated) + existing.filterNot { it.identity == item.identity }
    // Limit the recent list independently of the records the reader chose to keep.
    val keep = (combined.filter { it.saved } + combined.filterNot { it.saved }.take(100))
        .sortedByDescending { it.date }
    writeTranslationHistory(preferences, keep)
}

@Composable
internal fun TranslationHistoryForm(vm: LexiconViewModel, ink: Color, accent: Color, card: Color, rule: Color) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val state by vm.uiState.collectAsState()
    val preferences = remember(context) { context.getSharedPreferences("translation_history", android.content.Context.MODE_PRIVATE) }
    var history by remember { mutableStateOf(readTranslationHistory(preferences)) }
    var recording by remember { mutableStateOf(preferences.getBoolean("recordWords",true)) }
    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("All records") }
    var pair by rememberSaveable { mutableStateOf("All language pairs") }
    var savedOnly by rememberSaveable { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }
    var status by rememberSaveable { mutableStateOf("") }
    fun update(items: List<TranslationHistoryItem>) {
        history = items
        if (items.none { it.pair == pair }) pair = "All language pairs"
        writeTranslationHistory(preferences, items)
    }
    val pairs = history.map { it.pair }.distinct().sorted()
    val filtered = history.filter { entry ->
        (kind == "All records" || entry.kind == kind) &&
        (pair == "All language pairs" || entry.pair == pair) && (!savedOnly || entry.saved) &&
        listOf(entry.original, entry.language, entry.source, entry.translated, entry.kind).any { it.contains(query.trim(), ignoreCase = true) }
    }.sortedByDescending { it.date }
    val dateFormat = remember { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val page = Folio(vm, state, 0.5.dp, PageArt.History)
        page.PreferenceSearch("Search the archive", query) { query = it.take(256) }
        WorkTabs(listOf("All records", "Word", "Passage", "Correspondence", "Manuscript"),
            kind, ink, accent, "More record types") { kind = it }
        if (pairs.isNotEmpty()) {
            StudioLanguagePicker("Language pair", pair, pairs.map { StudioLanguage(it,it) },
                "All language pairs", ink, accent) { pair = it.ifBlank { "All language pairs" } }
        }
        PreferenceRow(state, androidx.compose.material.icons.Icons.Outlined.Bookmark,
            "Saved records only", "${filtered.size} shown · ${history.count { it.saved }} saved in archive",
            checked = savedOnly) { savedOnly = !savedOnly }
        page.Rule()
        if (filtered.isEmpty()) {
            SettingsSection(if (history.isEmpty()) "No translations yet" else "No matching records", ink)
            if (history.isEmpty()) {
                SettingsBody("Look up a translation or save a passage to revisit it here.", ink)
                WorkLink("Open Translation Studio", ink, accent) {
                    vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 0))
                }
            } else {
                WorkLink("Reset filters", ink, accent) {
                    query = ""
                    pair = "All language pairs"
                    kind = "All records"
                    savedOnly = false
                }
            }
        }
        var visibleCount by rememberSaveable(query, kind, pair, savedOnly) { mutableStateOf(12) }
        var selected by rememberSaveable(query, kind, pair, savedOnly) { mutableStateOf("") }
        filtered.take(visibleCount).groupBy { dateFormat.format(java.util.Date(it.date)) }.forEach { (day, items) ->
            SettingsSection(day, ink)
            items.forEach { item ->
                val expanded = selected == item.identity
                page.Rule()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).heightIn(min = 56.dp).clickable(
                        onClickLabel = if (expanded) "Hide record actions" else "Show record actions"
                    ) {
                        selected = if (expanded) "" else item.identity
                        status = ""
                    }.padding(vertical = 6.dp)) {
                        Text(item.pair, color = accent, fontSize = 13.sp)
                        Text(item.original, color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp,
                            lineHeight = 28.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        if (item.translated.isNotBlank()) Text(item.translated, color = ink,
                            fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 22.sp,
                            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    ToolIcon(if (item.saved) androidx.compose.material.icons.Icons.Outlined.Bookmark
                        else androidx.compose.material.icons.Icons.Outlined.BookmarkBorder,
                        if (item.saved) "Unsave archive record" else "Keep in archive", accent) {
                        update(history.map { if (it.identity == item.identity) it.copy(saved = !it.saved) else it })
                    }
                    ToolIcon(if (expanded) androidx.compose.material.icons.Icons.Outlined.ExpandLess
                        else androidx.compose.material.icons.Icons.Outlined.ExpandMore,
                        if (expanded) "Hide record actions" else "Show record actions", accent) {
                        selected = if (expanded) "" else item.identity
                        status = ""
                    }
                }
                if (expanded) Column(Modifier.fillMaxWidth().background(card, RoundedCornerShape(12.dp)).padding(12.dp)) {
                    Text(item.kind, color = accent, fontFamily = DisplayFontFamily, fontSize = 18.sp)
                    SelectionContainer { Text(item.original, color = ink, fontFamily = LongFontFamily) }
                    if (item.translated.isNotBlank()) SelectionContainer { ChildParagraph(item.translated, ink) }
                    TextButton(onClick = {
                        if (item.kind == "Word") {
                            val word = vm.resolveWord(item.wordId)
                            if (word != null && vm.translationsFor(word).any { it.identity == item.translationId })
                                vm.openChild(ChildPage(ChildKind.TRANSLATION,item.translationId),word)
                            else status = "The original dictionary record is no longer available. The saved history text remains readable."
                        } else if (state.notes.any { it.id == item.wordId }) vm.openChild(ChildPage(ChildKind.NOTE,item.wordId))
                        else status = "The linked notebook entry is no longer available."
                    }) { Text(if (item.kind == "Word") "Open dictionary record" else "Open saved notebook entry") }
                    if (status.isNotBlank()) SettingsBody(status, ink)
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(listOf(item.original,item.pair,item.translated).filter { it.isNotBlank() }.joinToString("\n")))
                        status = "Archive record copied."
                    }) { Text("Copy record") }
                    TextButton(onClick = { pending = item.identity }) { Text("Remove record") }
                }
            }
        }
        if (filtered.size > visibleCount) {
            WorkLink("Show next ${minOf(12, filtered.size - visibleCount)}", ink, accent) { visibleCount += 12 }
        }
        Text("Private archive settings",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        PreferenceRow(state, androidx.compose.material.icons.Icons.Outlined.Bookmark,
            "Remember viewed word translations",
            if (state.privateFocus || !state.activityEnabled || !state.recordsViewedHistory)
                "Paused by your activity settings"
            else "Keep 100 recent records alongside your saved translations",
            checked = recording) {
            recording = !recording
            preferences.edit().putBoolean("recordWords", recording).apply()
        }
        SettingsBody("Explicit saves remain available when automatic recording is off.", ink)
        TextButton(enabled = history.isNotEmpty(),onClick = { pending = "all" }) { Text("Clear entire archive") }
    }
    if (pending != null) InlineConfirmation(onDismissRequest = { pending = null },
        title = { Text(if (pending == "all") "Clear translation archive?" else "Remove archive record?") },
        text = { Text("Only archive records will be removed. Saved notebook entries and original files are unaffected.") },
        confirmButton = { TextButton(onClick = {
            update(if (pending == "all") emptyList() else history.filterNot { it.identity == pending })
            if (pair !in history.map { it.pair }) pair = "All language pairs"
            pending = null; status = ""
        }) { Text("Remove") } },dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } })
}

@Composable
internal fun SelectedTextCompanion(vm: LexiconViewModel, route: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val shared = route.index == 6
    val languages = remember(state.catalogInfo) {
        (state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) } + listOf(StudioLanguage("en","English")) +
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) }).distinctBy { it.code }.sortedBy { it.name }
    }
    fun bounded(text: String): String {
        val cut = text.take(4096)
        return if (cut.lastOrNull()?.isHighSurrogate() == true) cut.dropLast(1) else cut
    }
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(bounded(route.key))) }
    var source by rememberSaveable { mutableStateOf(route.sourceCode.orEmpty()) }
    var target by rememberSaveable { mutableStateOf(route.targetCode.orEmpty()) }
    var surrounding by rememberSaveable { mutableStateOf("") }
    var contextOpen by rememberSaveable { mutableStateOf(false) }
    var truncated by rememberSaveable { mutableStateOf(route.inputTruncated || route.key.length > 4096) }
    var mode by rememberSaveable { mutableStateOf("Definitions") }
    var status by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableStateOf(12) }
    val from = minOf(field.selection.start, field.selection.end).coerceIn(0,field.text.length)
    val to = maxOf(field.selection.start, field.selection.end).coerceIn(from,field.text.length)
    val chosen = field.text.substring(from,to).trim()
    val term = chosen.ifBlank { field.text.trim() }
    val sourceName = languages.firstOrNull { it.code == source }?.name
    val targetName = languages.firstOrNull { it.code == target }?.name
    val focus = LocalFocusManager.current
    val canLookUp = term.isNotEmpty() && term.length <= 512
    val exact by key(term, sourceName, state.catalogInfo) {
        produceState<List<WordEntry>?>(if (canLookUp) null else emptyList()) {
            if (canLookUp) {
                delay(130)
                value = withContext(Dispatchers.IO) { vm.translationEntries(term, sourceName) }
            }
        }
    }
    var menu by remember { mutableStateOf(false) }
    fun change(value: TextFieldValue) {
        if (value.text != field.text) {
            truncated = value.text.length > 4096
            status = ""
        }
        val text = bounded(value.text)
        field = if (text == value.text) value else TextFieldValue(text,TextRange(value.selection.start.coerceAtMost(text.length),value.selection.end.coerceAtMost(text.length)))
        limit = 12
    }
    fun copyText(value: String) {
        clipboard.setText(AnnotatedString(value))
        status = "Copied to clipboard"
    }
    fun passage() = vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,term,9,sourceCode = source,targetCode = target.ifBlank { null }))
    fun saveNote() {
        val body = term + (sourceName?.let { "\n\nSource language: " + it } ?: "") +
            (surrounding.takeIf { it.isNotBlank() }?.let { "\n\nContext supplied by reader:\n" + it } ?: "")
        val note = vm.addNote(NoteCategory.WORD_NOTE,term.take(72),body)
        vm.openChild(ChildPage(ChildKind.NOTE,note.id))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LanguagePairBar(ink,accent,rule,if (source.isBlank() && target.isBlank()) null else ({
            val previous = source
            source = target
            target = previous
            limit = 12
            mode = "Translations"
        }), from = {
            StudioLanguagePicker("From",sourceName ?: "Auto",languages,"Auto",ink,accent) {
                source = it
                if (source == target) target = ""
                limit = 12
            }
        },to = {
            StudioLanguagePicker("To",targetName ?: "All languages",languages,"All languages",ink,accent) {
                target = it
                if (target == source) source = ""
                mode = "Translations"
                limit = 12
            }
        })
        PassageEditor(field,::change,"companion-input",if (shared) "Paste text or a link" else "Type or paste a word",4096,ink,accent,rule) {
            ToolIcon(Icons.Outlined.ContentPaste,"Paste",writingInk) {
                val paste = clipboard.getText()?.text
                if (!paste.isNullOrBlank()) change(TextFieldValue(paste)) else status = "No text on the clipboard"
            }
            ToolIcon(Icons.Outlined.VolumeUp,"Hear the selection",writingInk,canLookUp) {
                vm.pronounce(term,sourceName ?: exact?.firstOrNull()?.language ?: "English")
            }
            ToolIcon(Icons.Outlined.ContentCopy,"Copy selection",writingInk,term.isNotBlank()) { copyText(term) }
            Box {
                ToolIcon(Icons.Outlined.MoreHoriz,"Selection options",writingInk) { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = workPaper(ink)) {
                    DropdownMenuItem(text = { Text("Save to Notes") }, enabled = term.isNotBlank(), onClick = { menu = false; saveNote() })
                    DropdownMenuItem(text = { Text(if (contextOpen) "Hide context" else "Add context") }, onClick = {
                        menu = false; contextOpen = !contextOpen
                    })
                    DropdownMenuItem(text = { Text("Share selection") }, enabled = term.isNotBlank(), onClick = {
                        menu = false
                        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, term) }
                        runCatching { context.startActivity(Intent.createChooser(send, "Share selection")) }
                            .onFailure { status = "No sharing app available" }
                    })
                    DropdownMenuItem(text = { Text("Write a reply") }, enabled = term.isNotBlank(), onClick = {
                        menu = false; vm.openChild(ChildPage(ChildKind.WRITING_STUDIO,key = term,index = 4,sourceCode = source))
                    })
                    DropdownMenuItem(text = { Text("Clear") }, enabled = field.text.isNotEmpty(), onClick = {
                        menu = false; change(TextFieldValue("")); mode = "Definitions"
                    })
                }
            }
        }
        if (truncated) ChildParagraph("Only the first 4,096 text units are available. Select a shorter excerpt to see the rest.",ink)
        if (shared) Text("Shared links stay as text. Lexora won’t open them.",color = accent,fontSize = 13.sp)
        if (chosen.isNotBlank()) Text("Selection · " + chosen.take(150), color = accent,fontSize = 14.sp)
        if (contextOpen) {
            OutlinedTextField(surrounding,{ surrounding = bounded(it) },label = { Text("Context to include in Notes") },
                modifier = Modifier.fillMaxWidth(),minLines = 2,maxLines = 5)
            TextButton(enabled = term.isNotBlank(),onClick = ::saveNote) { Text("Save to Notes") }
        }
        if (status.isNotBlank()) Text(status,color = accent,fontSize = 14.sp)
        if (canLookUp) {
            WorkTabs(listOf("Definitions","Translations","Examples","Synonyms","Antonyms","Explain","Pronunciation"),
                mode,ink,accent) { mode = it; limit = 12; status = "" }
        }
        val records = exact
        when {
            term.isBlank() -> Text("Enter a word to see its meanings, examples and translations.",color = ink,fontFamily = LongFontFamily,fontSize = 17.sp)
            !canLookUp -> Text("Select a shorter phrase to look it up, or translate the whole passage.",color = ink,fontSize = 16.sp)
            records == null -> androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth(),color = accent)
            records.isEmpty() -> Text("No exact match. Select a single word or try a different source language.",color = ink,fontSize = 16.sp)
            else -> {
                records.take(limit).forEach { entry ->
                    key(entry.id) {
                        CompanionEntry(vm,entry,mode,target,entry.id in state.savedWordIds,ink,accent,rule,
                            copy = ::copyText, choose = {
                                change(TextFieldValue(it)); mode = "Definitions"; focus.clearFocus()
                            })
                    }
                }
                if (records.size > limit) TextButton(onClick = { limit += 12 }) { Text("More dictionary entries") }
            }
        }
        if (term.isNotBlank()) {
            if (canLookUp && mode == "Translations") WorkLink("Open Translation Studio",ink,accent) {
                vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = term,sourceCode = source,targetCode = target.ifBlank { null }))
            }
            WorkLink("Translate passage on device",ink,accent) { passage() }
            WorkLink("Explain passage",ink,accent) { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,key = term,index = 4,sourceCode = source)) }
        }
        val caller = findHandoffActivity(context)
        if (caller?.hasOriginalTextCaller() == true) {
            WorkLink("Return without replacing text",ink,accent) { caller.returnToTextCaller() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompanionEntry(vm: LexiconViewModel, entry: WordEntry, mode: String, target: String, saved: Boolean,
                           ink: Color, accent: Color, rule: Color, copy: (String) -> Unit, choose: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(),verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.word,color = ink,fontFamily = LongFontFamily,fontSize = 23.sp,lineHeight = 30.sp)
                Text(listOf(entry.language,entry.partOfSpeechLabel,entry.phonetic).filter { it.isNotBlank() }.joinToString(" · "),
                    fontFamily = LongFontFamily,fontStyle = FontStyle.Italic,color = accent,fontSize = 15.sp,lineHeight = 22.sp)
            }
            ToolIcon(if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                if (saved) "Remove bookmark" else "Bookmark",accent) { vm.toggleSave(entry.id) }
            ToolIcon(Icons.Outlined.MoreHoriz,"Word actions",accent) { vm.openChild(ChildPage(ChildKind.WORD_ACTIONS,index = 0),entry) }
        }
        when (mode) {
            "Definitions","Explain" -> {
                if (entry.definitions.isEmpty()) Text("No definition recorded.",color = ink)
                entry.definitions.forEachIndexed { i, definition ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text((i+1).toString().padStart(2,'0'), color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp,end = 12.dp))
                        SelectionContainer { Text(definition,color = ink,fontFamily = LongFontFamily,fontSize = 18.sp,lineHeight = 26.sp) }
                    }
                }
                if (mode == "Explain") {
                    entry.examples.forEach { example -> SelectionContainer { ChildParagraph(example,ink) } }
                    SelectionContainer { ChildParagraph(entry.etymology.ifBlank { "No origin recorded." },ink) }
                }
                entry.definitions.firstOrNull()?.let { first ->
                    TextButton(onClick = { copy(first) }) { Text("Copy first definition", fontSize = 15.sp) }
                }
            }
            "Synonyms","Antonyms" -> {
                val words = if (mode == "Synonyms") entry.synonyms else entry.antonyms
                if (words.isEmpty()) Text("No ${mode.lowercase()} recorded.",color = ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    words.forEach { word -> OutlinedButton(onClick = { choose(word) }) { Text(word) } }
                }
            }
            "Examples" -> {
                if (entry.examples.isEmpty()) Text("No examples recorded.",color = ink)
                entry.examples.forEach { example ->
                    SelectionContainer { Text(example,color = ink,fontFamily = LongFontFamily,fontStyle = FontStyle.Italic,fontSize = 19.sp,lineHeight = 28.sp) }
                    Row {
                        ToolIcon(Icons.Outlined.VolumeUp,"Hear example",accent) { vm.pronounce(example,entry.language) }
                        ToolIcon(Icons.Outlined.ContentCopy,"Copy example",accent) { copy(example) }
                    }
                }
            }
            "Pronunciation" -> {
                Text(entry.phonetic.ifBlank { "Phonetics unavailable" },color = ink,fontFamily = LongFontFamily,fontSize = 22.sp)
                Button(onClick = { vm.pronounce(entry.word,entry.language) }) { Text("Speak this word") }
            }
            "Translations" -> {
                val results by key(entry, target) {
                    produceState<List<WordTranslation>?>(null) {
                        value = withContext(Dispatchers.IO) {
                            vm.translationsFor(entry).filter { target.isBlank() || it.code == target }
                        }
                    }
                }
                val matches = results.orEmpty()
                var count by rememberSaveable(entry.id,target) { mutableStateOf(5) }
                if (results == null) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
                else if (matches.isEmpty()) Text("No translation recorded for this language.",color = ink)
                matches.take(count).forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable {
                            vm.openChild(ChildPage(ChildKind.TRANSLATION,item.identity),entry)
                        }.heightIn(min = 48.dp)) {
                            Text(item.translated,color = ink,fontFamily = LongFontFamily,fontSize = 19.sp,lineHeight = 25.sp)
                            Text(listOf(item.language,item.sense).filter { it.isNotBlank() }.joinToString(" · "),color = accent,fontSize = 13.sp)
                        }
                        ToolIcon(Icons.Outlined.ContentCopy,"Copy translation",accent) { copy(item.translated) }
                        ToolIcon(Icons.Outlined.VolumeUp,"Hear translation",accent) { vm.pronounce(item.translated,item.language) }
                    }
                    HorizontalDivider(color = rule)
                }
                if (matches.size > count) TextButton(onClick = { count += 10 }) { Text("More translations") }
            }
        }
        val night = ink.luminance() > .5f
        Button(onClick = { vm.openWord(entry) }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (night) DarkSelected else accent,
                contentColor = if (night) ink else workPaper(ink),
            )) {
            Text("Open dictionary entry",fontSize = 16.sp)
        }
    }
}

/** A bilingual folio: source and destination are separate selectable native text surfaces. */
@Composable
internal fun TranslationResultForm(vm: LexiconViewModel, word: WordEntry, translation: WordTranslation,
                                   ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copied by rememberSaveable { mutableStateOf("") }
    var lookupDraft by rememberSaveable { mutableStateOf("") }
    var lookupTerm by rememberSaveable { mutableStateOf("") }
    var targetLookup by rememberSaveable { mutableStateOf(true) }
    val alternatives = remember(word.id, translation.identity, state.catalogInfo) {
        translationAlternatives(translation, vm.translationsFor(word))
    }
    val sourceLanguage = studioLanguageName(word.language)
    val lookupLanguage = if (targetLookup) translation.language else sourceLanguage
    val matches = remember(lookupTerm, lookupLanguage, state.catalogInfo) {
        if (lookupTerm.isBlank()) emptyList() else vm.translationEntries(lookupTerm, lookupLanguage)
    }
    val attribution = remember(word.id, state.catalogInfo) { vm.wordSources(word) }
    val noteBody = bilingualNoteBody(word, translation)
    val fontScale = LocalConfiguration.current.fontScale
    fun copy(text: String, label: String) {
        clipboard.setText(AnnotatedString(text))
        copied = label
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val original: @Composable (Modifier) -> Unit = { modifier ->
                TranslationFolioLeaf(modifier, true, sourceLanguage, word.word,
                    word.phonetic, ink, accent, rule,
                    onSpeak = { vm.pronounce(word.word, word.language) },
                    onCopy = { copy(word.word, "Original copied") })
            }
            val translated: @Composable (Modifier) -> Unit = { modifier ->
                TranslationFolioLeaf(modifier, false, translation.language, translation.translated,
                    translation.transliteration, ink, accent, rule,
                    onSpeak = { vm.pronounce(translation.translated, translation.language) },
                    onCopy = { copy(translation.translated, "Translation copied") })
            }
            if (maxWidth >= 500.dp && fontScale <= 1.2f) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    original(Modifier.weight(1f)); translated(Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    original(Modifier.fillMaxWidth())
                    translated(Modifier.fillMaxWidth())
                }
            }
        }
        if (copied.isNotBlank()) Text(copied, color = accent, fontSize = 13.sp)
        if (translation.sense.isNotBlank()) {
            Text("In this sense", color = ink, fontFamily = DisplayFontFamily, fontSize = 21.sp)
            SelectionContainer { ChildParagraph(translation.sense, ink) }
        }
        if (translation.sourceLanguage.isNotBlank() && translation.sourceLanguage != translation.code)
            ChildParagraph("Recorded language variant: " + translation.sourceLanguage, ink)
        Button(onClick = {
            vm.addNote(NoteCategory.WORD_NOTE, word.word + " — " + translation.language, noteBody, listOf(word.id)).let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("translation-save")) { Text("Save both in Notes",fontSize = 16.sp) }
        Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
            Text("Both languages",Modifier.weight(1f),color = ink,fontSize = 17.sp,fontFamily = LongFontFamily)
            ToolIcon(Icons.Outlined.ContentCopy,"Copy both languages",accent) { copy(noteBody, "Bilingual entry copied") }
            ToolIcon(Icons.Outlined.Share,"Share both languages",accent) {
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, noteBody) }
                runCatching { context.startActivity(Intent.createChooser(send, "Share bilingual entry")) }
                    .onFailure { copied = "No sharing app available." }
            }
        }
        if (alternatives.isNotEmpty()) Text("Other meanings", color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
        alternatives.take(5).forEach { alternative ->
            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, alternative.identity), word) },
                modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth()) {
                    Text(alternative.translated, color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
                    if (alternative.sense.isNotBlank()) Text(alternative.sense, color = ink, fontFamily = LongFontFamily, fontSize = 13.sp)
                }
            }
        }
        TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, translation.identity, index = 1), word) },
            modifier = Modifier.testTag("translation-nuance")) { Text("Alternatives & Nuance") }
        Column(Modifier.fillMaxWidth().border(1.dp, rule, RoundedCornerShape(12.dp)).background(card, RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Read a little deeper", color = ink, fontFamily = DisplayFontFamily, fontSize = 21.sp)
            ChildParagraph("Select and copy a word from either folio, then paste it below. Lookup stays in the chosen language.", ink)
            OutlinedButton(onClick = { targetLookup = !targetLookup; lookupTerm = "" }) { Text("Look up in $lookupLanguage · Change") }
            OutlinedTextField(lookupDraft, { lookupDraft = it.take(256); lookupTerm = "" },
                label = { Text("Selected word or phrase") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            Column {
                TextButton(onClick = { clipboard.getText()?.text?.let { lookupDraft = it.take(256); lookupTerm = "" } }) { Text("Paste") }
                TextButton(onClick = {
                    lookupDraft = (if (targetLookup) translation.translated else word.word).take(256)
                    lookupTerm = ""
                }) { Text("Use entry") }
            }
            Button(onClick = { lookupTerm = lookupDraft.trim() }, enabled = lookupDraft.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Find dictionary entry") }
            if (lookupTerm.isNotBlank() && matches.isEmpty()) ChildParagraph("No exact entry in $lookupLanguage.", ink)
            matches.forEach { match ->
                OutlinedButton(onClick = { vm.openWord(match) }, modifier = Modifier.fillMaxWidth()) {
                    Text(match.word + " · " + match.partOfSpeechLabel, color = ink)
                }
            }
        }
        OutlinedButton(onClick = { vm.openWord(word) }, modifier = Modifier.fillMaxWidth()) { Text("Read the original dictionary entry") }
        if (attribution.isNotEmpty()) OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.SOURCES), word) },
            modifier = Modifier.fillMaxWidth()) { Text("Word sources") }
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, translation.identity, index = 2), word) },
            modifier = Modifier.fillMaxWidth().testTag("translation-handoff")) { Text("Text Handoff") }
    }
}

@Composable
private fun TranslationFolioLeaf(modifier: Modifier, original: Boolean, language: String, text: String, phonetic: String,
                                 ink: Color, accent: Color, rule: Color, onSpeak: () -> Unit, onCopy: () -> Unit) {
    val foreground = if (original) writingInk else ink
    val secondary = if (original) writingGold else accent
    val background = if (original) editorSurface(ink) else workPaper(ink)
    Column(modifier.background(background,workShape).border(1.dp,rule,workShape)
        .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(language, Modifier.weight(1f), color = secondary, fontFamily = BodyFontFamily, fontSize = 15.sp)
            ToolIcon(Icons.Outlined.VolumeUp, "Hear $language", foreground, click = onSpeak)
            ToolIcon(Icons.Outlined.ContentCopy, "Copy $language", foreground, click = onCopy)
        }
        SelectionContainer { Text(text, color = foreground, fontFamily = LongFontFamily, fontSize = 26.sp, lineHeight = 34.sp) }
        if (phonetic.isNotBlank()) SelectionContainer {
            Text(phonetic, color = secondary, fontFamily = LongFontFamily, fontSize = 16.sp, lineHeight = 23.sp)
        }
    }
}

@Composable
internal fun TranslationNuanceForm(vm: LexiconViewModel, word: WordEntry, translation: WordTranslation,
                                   ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val clipboard = LocalClipboardManager.current
    val groups = remember(word.id, translation.identity, state.catalogInfo) {
        translationSenseGroups(translation, vm.translationsFor(word))
    }
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf("") }
    var knownOnly by rememberSaveable { mutableStateOf(false) }
    var copied by rememberSaveable { mutableStateOf(false) }
    val selected = groups.flatMap { it.records }.firstOrNull { it.identity == chosen && it.identity != translation.identity }
    val filtered = groups.filter { !knownOnly || it.sense.isNotEmpty() }.mapNotNull { group ->
        val rows = group.records.filter { translationMatchesQuery(it, query) }
        if (rows.isEmpty()) null else group.copy(records = rows)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE SCHOLAR'S MARGINALIA", color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.2.sp)
        Text(word.word + " · " + studioLanguageName(word.language) + " → " + translation.language,
            fontFamily = DisplayFontFamily, fontSize = 23.sp, color = ink)
        ChildParagraph("Words may share a meaning without being interchangeable. Compare the exact equivalents recorded for this entry.", ink)
        NuanceRecord(translation, "Current equivalent", ink, accent, card, rule)
        if (selected != null) {
            NuanceRecord(selected, "Compared equivalent", ink, accent, card, rule)
            val first = translation.sense.trim()
            val second = selected.sense.trim()
            ChildParagraph(when {
                first.isEmpty() || second.isEmpty() -> "At least one sense is not recorded; equivalence of meaning is not established."
                first == second -> "Both have the same recorded sense. Register and interchangeability are not established."
                else -> "The dictionary records different sense descriptions. Read them before choosing."
            }, ink)
            TextButton(onClick = { vm.pronounce(selected.translated, selected.language) }) { Text("Hear compared equivalent") }
            TextButton(onClick = { chosen = "" }) { Text("Clear comparison") }
            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, selected.identity), word) }, modifier = Modifier.fillMaxWidth()) { Text("Translation Result") }
        }
        OutlinedTextField(query, { query = it.take(256) }, label = { Text("Find an equivalent or sense") }, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = { knownOnly = !knownOnly }) { Text(if (knownOnly) "Show all recorded equivalents" else "Only equivalents with a recorded sense") }
        if (filtered.isEmpty()) ChildParagraph("No equivalents match these filters.", ink)
        filtered.forEach { group ->
            Text(group.sense.ifBlank { "Sense not recorded" }, color = ink, fontFamily = DisplayFontFamily, fontSize = 19.sp)
            group.records.forEach { row ->
                if (row.identity != translation.identity) {
                    Column(Modifier.fillMaxWidth().border(1.dp, rule, RoundedCornerShape(12.dp)).background(card, RoundedCornerShape(12.dp)).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SelectionContainer { Text(row.translated, fontFamily = LongFontFamily, fontSize = 20.sp, color = ink) }
                        if (row.transliteration.isNotBlank()) ChildParagraph(row.transliteration, ink)
                        if (row.sourceLanguage.isNotBlank() && row.sourceLanguage != row.code) ChildParagraph("Variant: " + row.sourceLanguage, ink)
                        TextButton(onClick = { chosen = row.identity }, enabled = chosen != row.identity) { Text(if (chosen == row.identity) "In comparison" else "Compare with current") }
                        TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, row.identity), word) }) { Text("Translation Result") }
                    }
                } else ChildParagraph("Current: " + row.translated, ink)
            }
        }
        Text("Source entry meanings", fontFamily = DisplayFontFamily, fontSize = 21.sp, color = ink)
        if (word.definitions.isEmpty()) ChildParagraph("No source definition is recorded.", ink)
        word.definitions.forEachIndexed { index, meaning ->
            SelectionContainer { ChildParagraph((index + 1).toString() + ". " + meaning, ink) }
        }
        Text("Editorial notes", fontFamily = DisplayFontFamily, fontSize = 21.sp, color = ink)
        ChildParagraph("The library does not currently supply separate literal, natural, formal, informal, professional, conversational or cultural-register labels. A missing label is not evidence that a phrase is appropriate in every context.", ink)
        OutlinedButton(onClick = {
            val rows = listOfNotNull(translation, selected)
            val body = rows.joinToString("\n\n") { bilingualNoteBody(word, it) }
            clipboard.setText(AnnotatedString(body)); copied = true
        }, modifier = Modifier.fillMaxWidth()) { Text("Copy comparison") }
        if (copied) ChildParagraph("Comparison copied.", accent)
        if (vm.wordSources(word).isNotEmpty()) OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.SOURCES), word) }, modifier = Modifier.fillMaxWidth()) { Text("Word sources") }
    }
}

@Composable
private fun NuanceRecord(row: WordTranslation, label: String, ink: Color, accent: Color, card: Color, rule: Color) {
    Column(Modifier.fillMaxWidth().border(1.dp, rule, RoundedCornerShape(12.dp)).background(card, RoundedCornerShape(12.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label.uppercase(), color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.sp)
        SelectionContainer { Text(row.translated, color = ink, fontFamily = LongFontFamily, fontSize = 24.sp) }
        if (row.transliteration.isNotBlank()) ChildParagraph(row.transliteration, ink)
        ChildParagraph(if (row.sense.isBlank()) "Sense not recorded" else "Recorded sense: " + row.sense, ink)
        if (row.sourceLanguage.isNotBlank() && row.sourceLanguage != row.code) ChildParagraph("Recorded variant: " + row.sourceLanguage, ink)
    }
}


/** Shared attachments are passed to the existing bounded, local readers only after an explicit action. */
@Composable
internal fun ShareInboxForm(vm: LexiconViewModel, route: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    if (route.shareKind == null) {
        SelectedTextCompanion(vm,route,ink,accent,card,rule)
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Bring another manuscript",color = ink,fontFamily = DisplayFontFamily,fontSize = 21.sp)
            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 3)) },modifier = Modifier.fillMaxWidth()) { Text("Choose a text document") }
            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 1)) },modifier = Modifier.fillMaxWidth()) { Text("Choose an image") }
        }
    } else Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE INCOMING LETTER",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.4.sp)
        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(when (route.shareKind) {
                "document" -> "A shared manuscript"
                "image" -> "A shared photograph"
                else -> "Attachment unavailable"
            },color = ink,fontFamily = DisplayFontFamily,fontSize = 24.sp)
            ChildParagraph("The sender has shared a file, not the surrounding app or its private context. The file is not opened until you choose to read it.",ink)
            when (route.shareKind) {
                "document" -> Button(onClick = { vm.openChild(route.copy(index = 3)) },modifier = Modifier.fillMaxWidth()) { Text("Open manuscript import") }
                "image" -> Button(onClick = { vm.openChild(route.copy(index = 1)) },modifier = Modifier.fillMaxWidth()) { Text("Open local image reader") }
                else -> ChildParagraph("The attachment type or read permission is unavailable. Share a supported document or image, or choose a file yourself.",ink)
            }
        }
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 3)) },modifier = Modifier.fillMaxWidth()) { Text("Choose another document") }
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 1)) },modifier = Modifier.fillMaxWidth()) { Text("Choose another image") }
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 5)) },modifier = Modifier.fillMaxWidth()) { Text("Paste text instead") }
        ChildParagraph("No link is fetched, no external app is inspected, and the file is not uploaded. Access may expire when the sender closes the shared file.",ink)
    }
}


internal fun findHandoffActivity(context: android.content.Context): com.lexicon.MainActivity? {
    var current = context
    while (current is android.content.ContextWrapper) {
        if (current is com.lexicon.MainActivity) return current
        val next = current.baseContext
        if (next === current) break
        current = next
    }
    return current as? com.lexicon.MainActivity
}

@Composable
internal fun TextHandoffForm(vm: LexiconViewModel, word: WordEntry, translation: WordTranslation,
                             ink: Color, accent: Color, card: Color, rule: Color) {
    val context = LocalContext.current
    val activity = findHandoffActivity(context)
    val clipboard = LocalClipboardManager.current
    var confirm by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("") }
    val mayReplace = activity?.canReplaceOriginalSelection(word.word) == true
    val bilingual = bilingualNoteBody(word,translation)
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE RETURNING LETTER",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.4.sp)
        ChildParagraph("Review both words before carrying the result back to your conversation or manuscript.",ink)
        ManuscriptLeaf(Modifier.fillMaxWidth(),"I · ORIGINAL",word.language,word.word,false,true,ink,accent,card,rule)
        ManuscriptLeaf(Modifier.fillMaxWidth(),"II · RECORDED EQUIVALENT",translation.language,translation.translated,false,true,ink,accent,card,rule)
        if (translation.sense.isNotBlank()) {
            Text("Recorded sense",color = ink,fontFamily = DisplayFontFamily,fontSize = 18.sp)
            SelectionContainer { ChildParagraph(translation.sense,ink) }
        }
        ChildParagraph("A dictionary equivalent may have a different register or grammatical form. Check that it fits your sentence.",ink)
        Button(onClick = { clipboard.setText(AnnotatedString(translation.translated)); status = "Result copied. Paste it where needed." },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Copy result") }
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(bilingual)); status = "Bilingual entry copied." },
            modifier = Modifier.fillMaxWidth()) { Text("Copy both languages") }
        OutlinedButton(onClick = {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(Intent.EXTRA_TEXT,translation.translated)
            },"Share result"))
        },modifier = Modifier.fillMaxWidth()) { Text("Share result") }
        if (mayReplace) {
            OutlinedButton(onClick = { confirm = true },modifier = Modifier.fillMaxWidth()) { Text("Replace the original selection") }
            ChildParagraph("The calling app permits replacement and the selected original exactly matches this dictionary entry. You must confirm the change.",ink)
        } else ChildParagraph("Direct replacement is unavailable for this result. Copy or share it instead; Lexora never edits another app without an authorized text-selection request.",ink)
        if (activity?.hasOriginalTextCaller() == true) {
            OutlinedButton(onClick = { if (!activity.returnToTextCaller()) status = "The original caller is no longer available." },
                modifier = Modifier.fillMaxWidth()) { Text("Return to source app without replacing") }
        } else ChildParagraph("Switch back to your original app after copying the result.",ink)
        if (status.isNotBlank()) ChildParagraph(status,ink)
        OutlinedButton(onClick = { vm.navigateBack() },modifier = Modifier.fillMaxWidth()) { Text("Return to translation") }
    }
    if (confirm) InlineConfirmation(onDismissRequest = { confirm = false },
        title = { Text("Replace the selected text?") },
        text = { Text((activity?.originalSelectionForReplacement(word.word) ?: word.word) + "\n→ " + (activity?.replacementForOriginalSelection(word.word, translation.translated) ?: translation.translated) + "\n\nThe calling app will receive only this replacement. Review the wording before continuing.") },
        confirmButton = { TextButton(onClick = {
            confirm = false
            if (activity?.replaceOriginalSelection(word.word,translation.translated) != true) status = "The replacement request is no longer available. Copy the result instead."
        }) { Text("Replace") } },dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
}

private data class SavedCorrespondence(val id:String,val title:String,val savedAt:Long,val session:ConversationSession)
private class CorrespondenceShelf(context:android.content.Context) {
    private val root = File(context.noBackupFilesDir,"correspondence-shelf")
    private val file = android.util.AtomicFile(File(root,"archive.json"))
    private val maxBytes = 16*1024*1024
    private fun valid(row:SavedCorrespondence):Boolean {
        val session = row.session
        return row.savedAt in 1L..253402300799999L && runCatching { UUID.fromString(row.id).toString().equals(row.id,true) }.getOrDefault(false) && row.title.isNotBlank() && row.title.length <= 160 &&
            session.first.isNotBlank() && session.second.isNotBlank() && session.first != session.second &&
            session.first.length <= 40 && session.second.length <= 40 && session.speaker in 0..1 &&
            session.draft.length <= 4096 && session.turns.size <= CONVERSATION_TURN_LIMIT &&
            session.turns.all { it.speaker in 0..1 && it.original.isNotBlank() && it.original.length <= 4096 &&
                it.translated.isNotBlank() && it.translated.length <= 16384 && it.sense.length <= 16384 &&
                it.sourceLanguage.length <= 160 && it.targetLanguage.length <= 160 &&
                it.wordId.length <= 1024 && it.translationId.length <= 65536 }
    }
    fun load():List<SavedCorrespondence>? = runCatching {
        if (!file.baseFile.exists() && !File(file.baseFile.path+".bak").exists()) return@runCatching emptyList()
        val bytes = file.openRead().use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16384)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(output.size()+n <= maxBytes)
                output.write(buffer,0,n)
            }
            output.toByteArray()
        }
        decode(bytes)
    }.getOrNull()
    fun decode(bytes:ByteArray):List<SavedCorrespondence> {
        require(bytes.size in 1..maxBytes)
        val json = org.json.JSONObject(Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString())
        require(json.getInt("version") == 1)
        val records = json.getJSONArray("records")
        require(records.length() <= 20)
        return (0 until records.length()).map { n ->
            val item = records.getJSONObject(n)
            val value = item.getJSONObject("session")
            val turns = value.getJSONArray("turns")
            require(turns.length() <= CONVERSATION_TURN_LIMIT)
            SavedCorrespondence(item.getString("id"),item.getString("title"),item.getLong("savedAt"),
                ConversationSession(value.getString("first"),value.getString("second"),value.getInt("speaker"),
                    value.getString("draft"),value.getBoolean("autoAdvance"),value.getBoolean("autoLookup"),
                    (0 until turns.length()).map { j -> turns.getJSONObject(j).let { turn ->
                        ConversationTurn(turn.getInt("speaker"),turn.getString("sourceLanguage"),turn.getString("original"),
                            turn.getString("targetLanguage"),turn.getString("translated"),turn.getString("sense"),
                            turn.getString("wordId"),turn.getString("translationId"),turn.getBoolean("machineTranslated"))
                    } })).also { require(valid(it)) }
        }.also { require(it.distinctBy { row -> row.id.lowercase() }.size == it.size) }
    }
    fun encode(records:List<SavedCorrespondence>):ByteArray {
        require(records.size <= 20 && records.all { valid(it) } && records.distinctBy { it.id.lowercase() }.size == records.size)
        val rows = org.json.JSONArray()
        records.forEach { record ->
            val session = record.session
            val turns = org.json.JSONArray()
            session.turns.forEach { turn -> turns.put(org.json.JSONObject().put("speaker",turn.speaker)
                .put("sourceLanguage",turn.sourceLanguage).put("original",turn.original).put("targetLanguage",turn.targetLanguage)
                .put("translated",turn.translated).put("sense",turn.sense).put("wordId",turn.wordId)
                .put("translationId",turn.translationId).put("machineTranslated",turn.machineTranslated)) }
            rows.put(org.json.JSONObject().put("id",record.id).put("title",record.title).put("savedAt",record.savedAt)
                .put("session",org.json.JSONObject().put("first",session.first).put("second",session.second)
                    .put("speaker",session.speaker).put("draft",session.draft).put("autoAdvance",session.autoAdvance)
                    .put("autoLookup",session.autoLookup).put("turns",turns)))
        }
        return org.json.JSONObject().put("version",1).put("records",rows).toString().toByteArray(Charsets.UTF_8)
            .also { require(it.size <= maxBytes) }
    }
    @Synchronized
    fun write(records:List<SavedCorrespondence>):Boolean = runCatching {
        require(load()!=null)
        val bytes=encode(records)
        require(root.isDirectory || root.mkdirs())
        val stream = file.startWrite()
        try { stream.write(bytes); file.finishWrite(stream) }
        catch (error:Exception) { file.failWrite(stream); throw error }
    }.isSuccess
}

@Composable
internal fun CorrespondenceArchive(vm:LexiconViewModel,ink:Color,accent:Color,card:Color,rule:Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsState()
    val store = remember(context) { CorrespondenceShelf(context) }
    var records by remember { mutableStateOf(store.load()) }
    val scope=rememberCoroutineScope()
    var payload by remember { mutableStateOf<ByteArray?>(null) }
    var imported by remember { mutableStateOf<List<SavedCorrespondence>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<Pair<String,SavedCorrespondence>?>(null) }
    val current = state.conversation
    val format = java.text.DateFormat.getDateTimeInstance()
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val bytes=payload;payload=null
        if(uri==null)return@rememberLauncherForActivityResult
        if(bytes==null){status="Export interrupted. Start again.";return@rememberLauncherForActivityResult}
        busy=true
        scope.launch {
            val success=withContext(Dispatchers.IO){runCatching{context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(bytes)} ?: error("No output stream")}.isSuccess}
            busy=false;status=if(success)"Correspondence backup saved." else "Unable to write the backup."
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri==null)return@rememberLauncherForActivityResult
        busy=true;imported=null;status=""
        scope.launch{
            imported=withContext(Dispatchers.IO){runCatching {
                val bytes=context.contentResolver.openInputStream(uri)?.use{input->
                    val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(16384)
                    while(true){val n=input.read(buffer);if(n<0)break;require(n<=16*1024*1024-output.size());output.write(buffer,0,n)}
                    output.toByteArray()
                } ?: error("No readable stream")
                store.decode(bytes).also{require(it.isNotEmpty())}
            }.getOrNull()}
            busy=false
            if(imported==null)status="Invalid or unsupported correspondence backup."
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("LETTERS KEPT UNDER SEAL",color=accent,fontFamily=DisplayFontFamily,fontSize=12.sp,letterSpacing=1.3.sp)
        ChildParagraph("Keep a complete private snapshot of exchanged turns, the language direction and any unfinished letter. These snapshots are excluded from device backup and are saved only when you choose.",ink)
        if (records == null) ChildParagraph("The archive cannot be read. Existing stored data has not been overwritten.",ink)
        else {
            ChildParagraph(records.orEmpty().size.toString()+" of 20 volumes · 16 MiB total storage limit",ink)
            ChildParagraph("Portable backups contain the full conversation text, including unfinished drafts. They are unencrypted; choose a private destination. Restoring adds only missing snapshot IDs.",ink)
            OutlinedButton(enabled=!busy && records.orEmpty().isNotEmpty(),onClick={
                val bytes=runCatching{store.encode(records.orEmpty())}.getOrNull()
                if(bytes==null)status="Unable to encode this archive."
                else {payload=bytes;runCatching{exporter.launch("lexora-correspondence.json")}.onFailure{payload=null;status="Unable to open the document picker."}}
            },modifier=Modifier.fillMaxWidth()){Text("Export correspondence archive")}
            OutlinedButton(enabled=!busy && imported==null,onClick={
                runCatching{importer.launch(arrayOf("application/json","text/plain"))}.onFailure{status="Unable to open the document picker."}
            },modifier=Modifier.fillMaxWidth()){Text("Choose correspondence backup")}
            if(busy)androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            imported?.let { source ->
                val existing=records.orEmpty().map{it.id.lowercase()}.toSet()
                val missing=source.filter{it.id.lowercase() !in existing}
                ChildParagraph(source.size.toString()+" snapshots · "+missing.size+" new · "+(source.size-missing.size)+" existing IDs skipped.",ink)
                Button(enabled=!busy && missing.isNotEmpty() && records.orEmpty().size+missing.size<=20,onClick={
                    val latest=store.load()
                    if(latest==null)status="The local archive is unreadable; no data was replaced."
                    else {
                        val ids=latest.map{it.id.lowercase()}.toSet()
                        val additions=source.filter{it.id.lowercase() !in ids}
                        val next=latest+additions
                        if(store.write(next)){records=next;imported=null;status=additions.size.toString()+" snapshots restored."}
                        else status="Unable to restore within the archive capacity."
                    }
                },modifier=Modifier.fillMaxWidth()){Text("Restore missing snapshots")}
                TextButton(onClick={imported=null}){Text("Discard backup preview")}
            }
            OutlinedTextField(title,{title=it.take(160)},label={Text("Correspondence title")},modifier=Modifier.fillMaxWidth())
            Button(enabled=!busy && title.isNotBlank() && (current.turns.isNotEmpty() || current.draft.isNotBlank()) && records.orEmpty().size < 20,onClick={
                val snapshot=SavedCorrespondence(UUID.randomUUID().toString(),title.trim(),System.currentTimeMillis(),current)
                val next=listOf(snapshot)+records.orEmpty()
                if(store.write(next)){records=next;title="";status="Correspondence kept in the archive."}
                else status="The snapshot could not be saved within the archive limits. No existing volume was removed."
            },modifier=Modifier.fillMaxWidth()){Text("Keep current correspondence")}
            OutlinedTextField(query,{query=it.take(160)},label={Text("Find kept correspondence")},modifier=Modifier.fillMaxWidth())
            records.orEmpty().filter { it.title.contains(query.trim(),true) }.forEach { row ->
                Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Text(row.title,color=ink,fontFamily=DisplayFontFamily,fontSize=23.sp)
                    ChildParagraph(row.session.turns.size.toString()+" turns · "+row.session.first+" / "+row.session.second+" · "+format.format(java.util.Date(row.savedAt)),ink)
                    OutlinedButton(onClick={vm.openChild(ChildPage(ChildKind.CONVERSATION,row.id,3))},modifier=Modifier.fillMaxWidth()){Text("Read kept correspondence")}
                    TextButton(onClick={pending="resume" to row}){Text("Resume a copy")}
                    TextButton(onClick={pending="remove" to row}){Text("Remove snapshot")}
                }
            }
            pending?.let { (action,row) ->
                ChildParagraph(if(action=="resume") "Resume "+row.title+"? This replaces the current in-memory exchange. The saved snapshot remains unchanged." else "Remove "+row.title+" from the private archive? Other notes and the current exchange remain unchanged.",ink)
                Button(onClick={
                    if(action=="resume"){vm.editConversation{row.session};pending=null;vm.navigateBack()}
                    else {val next=records.orEmpty().filterNot{it.id==row.id};if(store.write(next)){records=next;status="Snapshot removed."}else status="Unable to remove the snapshot.";pending=null}
                }){Text(if(action=="resume")"Confirm resume" else "Confirm removal")}
                TextButton(onClick={pending=null}){Text("Cancel")}
            }
        }
        if(status.isNotBlank()) ChildParagraph(status,ink)
    }
}


@Composable
internal fun KeptCorrespondence(vm:LexiconViewModel,id:String,ink:Color,accent:Color,card:Color,rule:Color) {
    val context=LocalContext.current
    val clipboard=LocalClipboardManager.current
    val row=remember(id){CorrespondenceShelf(context).load()?.firstOrNull{it.id==id}}
    var query by rememberSaveable(id){mutableStateOf("")}
    var side by rememberSaveable(id){mutableStateOf("Facing letters")}
    var shown by rememberSaveable(id){mutableStateOf(20)}
    var status by rememberSaveable(id){mutableStateOf("")}
    Column(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        if(row==null)ChildParagraph("This kept correspondence is missing or unreadable.",ink)
        else {
            Text(row.title,color=ink,fontFamily=DisplayFontFamily,fontSize=26.sp)
            ChildParagraph("Read-only archive · "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(row.savedAt))+" · "+row.session.turns.size+" exchanged letters",ink)
            ChildParagraph("Read and search the saved exchange without replacing the current conversation. Machine translations are retained with their original label.",ink)
            OutlinedTextField(query,{query=it.take(160);shown=20},label={Text("Find a passage")},singleLine=true,modifier=Modifier.fillMaxWidth())
            StudioLanguagePicker("Reading arrangement",side,listOf("Facing letters","Original only","Translation only").map{StudioLanguage(it,it)},"",ink,accent){side=it}
            val matches=row.session.turns.withIndex().filter{(_,turn)->
                listOf(turn.original,turn.translated,turn.sense,turn.sourceLanguage,turn.targetLanguage).any{it.contains(query.trim(),true)}
            }
            ChildParagraph(matches.size.toString()+" matching letters",ink)
            matches.take(shown).forEach{(index,turn)->
                Column(Modifier.fillMaxWidth().border(1.dp,rule,RoundedCornerShape(12.dp)).background(card,RoundedCornerShape(12.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("Letter "+(index+1)+" · Speaker "+(turn.speaker+1),color=accent,fontFamily=DisplayFontFamily,fontSize=16.sp)
                    if(side!="Translation only"){
                        Text(turn.sourceLanguage,color=accent,fontSize=12.sp)
                        SelectionContainer{Text(turn.original,color=ink,fontFamily=LongFontFamily,fontSize=19.sp)}
                    }
                    if(side!="Original only"){
                        Text(turn.targetLanguage+(if(turn.machineTranslated)" · Machine translation" else " · Recorded equivalent"),color=accent,fontSize=12.sp)
                        SelectionContainer{Text(turn.translated,color=ink,fontFamily=LongFontFamily,fontSize=19.sp)}
                        if(turn.sense.isNotBlank())ChildParagraph(turn.sense,ink)
                    }
                    TextButton(onClick={clipboard.setText(AnnotatedString(turn.original+"\n\n"+turn.translated));status="Letter copied."}){Text("Copy both versions")}
                    if(turn.wordId.isNotBlank()) TextButton(onClick={
                        val entry=vm.resolveWord(turn.wordId)
                        if(entry!=null)vm.openWord(entry) else status="The original dictionary entry is unavailable."
                    }){Text("Open recorded dictionary entry")}
                }
            }
            if(matches.size>shown)OutlinedButton(onClick={shown+=20},modifier=Modifier.fillMaxWidth()){Text("Read more letters")}
            if(row.session.draft.isNotBlank() && query.isBlank()){
                Text("Unfinished letter",color=ink,fontFamily=DisplayFontFamily,fontSize=22.sp)
                ChildParagraph(row.session.source,accent)
                SelectionContainer{Text(row.session.draft,color=ink,fontFamily=LongFontFamily,fontSize=19.sp)}
            }
            val transcript=remember(row){conversationNote(row.session.turns)}
            OutlinedButton(enabled=transcript.isNotBlank() && transcript.length<=262144,onClick={
                clipboard.setText(AnnotatedString(transcript));status="Complete exchanged transcript copied."
            },modifier=Modifier.fillMaxWidth()){Text("Copy exchanged transcript")}
            if(transcript.length>262144)ChildParagraph("The exchange is too large to copy at once. Copy individual letters or export the archive.",ink)
            if(status.isNotBlank())ChildParagraph(status,ink)
        }
    }
}


/** Shared inline OCR selection; only available models are offered. */
@Composable
internal fun OcrScriptPicker(label: String, selected: String, ink: Color, accent: Color, onSelect: (String) -> Unit) {
    StudioLanguagePicker(label,OcrScript.valueOf(selected).label,OcrScript.values().map { StudioLanguage(it.name,it.label) },"",ink,accent,onSelect)
}
