package com.lexicon.ui.screens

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
import com.lexicon.ui.components.rememberSearchInputActions
import com.lexicon.ui.theme.DisplayFontFamily
import com.lexicon.ui.theme.LongFontFamily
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
import androidx.compose.ui.unit.dp
import com.lexicon.data.LexiconViewModel

@Composable
internal fun ConversationTranslator(vm: LexiconViewModel, ink: Color, card: Color, voice: Boolean) {
    val languages = remember {
        LexiconData.dictionary.flatMap { entry -> LexiconData.translationsFor(entry) }
            .distinctBy { it.code }.sortedBy { it.language }
    }
    if (languages.isEmpty()) {
        ChildParagraph("No conversation languages are installed.", ink)
        return
    }
    var code by rememberSaveable { mutableStateOf(languages.first().code) }
    val partner = languages.firstOrNull { it.code == code } ?: languages.first()
    var reverse by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var turns by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var missing by rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val sourceLanguage = if (reverse) partner.language else "English"
    val targetLanguage = if (reverse) "English" else partner.language
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text("Partner language: " + partner.language) }
            androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                languages.forEach { language ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(language.language) },
                        onClick = { code = language.code; expanded = false; missing = false },
                    )
                }
            }
        }
        OutlinedButton(onClick = { reverse = !reverse; missing = false }) {
            Text("$sourceLanguage → $targetLanguage · Swap")
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it; missing = false },
            label = { Text("Word in $sourceLanguage") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(enabled = draft.isNotBlank(), onClick = {
            val input = draft.trim()
            val candidates = if (reverse) LexiconData.dictionary else vm.translationEntries(input)
            val answers = candidates.filter { it.language.substringBefore(" (").equals("English", ignoreCase = true) }
                .flatMap { entry ->
                    vm.translationsFor(entry).filter { match ->
                        match.code == partner.code && (!reverse || match.translated.equals(input, ignoreCase = true))
                    }.map { match -> if (reverse) entry.word else match.translated }
                }.distinct()
            if (answers.isEmpty()) missing = true
            else {
                turns = ArrayList(turns + listOf(sourceLanguage, input, targetLanguage, answers.joinToString(" / ")))
                draft = ""
                reverse = !reverse
                missing = false
            }
        }) { Text("Translate turn") }
        if (voice) {
            InterpreterMicrophone(if (reverse) partner.code else "en") { draft = it; missing = false }
        } else {
            TextButton(onClick = { vm.openChild(ChildPage(ChildKind.CONVERSATION, index = 1)) }) {
                Text("Open Live Voice Interpreter")
            }
        }
        if (missing) ChildParagraph("No offline match for this word and language pair.", ink)
        if (turns.isNotEmpty()) {
            Text("Conversation", color = ink, fontFamily = DisplayFontFamily, fontSize = 20.sp)
            turns.chunked(4).asReversed().forEach { turn ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(card).padding(12.dp)) {
                    Text(turn[0] + " · " + turn[1], color = ink)
                    SelectionContainer { Text(turn[3], color = ink, fontFamily = LongFontFamily) }
                    TextButton(onClick = { vm.pronounce(turn[3], turn[2]) }) { Text("Speak in " + turn[2]) }
                }
            }
        }
    }
}

@Composable
private fun InterpreterMicrophone(language: String, onTranscript: (String) -> Unit) {
    val context = LocalContext.current
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var listening by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    fun stop() {
        val previous = recognizer
        recognizer = null
        previous?.cancel()
        previous?.destroy()
        listening = false
    }
    fun start() {
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            status = "On-device speech recognition is unavailable. You can type a word above."
            return
        }
        stop()
        val active = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
        if (active == null) {
            status = "Could not open the offline recognizer."
            return
        }
        recognizer = active
        active.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { if (recognizer === active) status = "Finishing transcription…" }
            override fun onError(error: Int) {
                if (recognizer !== active) return
                status = "Speech could not be recognized offline for this language."
                stop()
            }
            override fun onResults(results: Bundle?) {
                if (recognizer !== active) return
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onTranscript)
                status = ""
                stop()
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== active) return
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onTranscript)
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        listening = true
        status = "Listening offline…"
        runCatching {
            active.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            })
        }.onFailure { stop(); status = "Could not start offline speech recognition." }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else status = "Allow microphone access to transcribe speech."
    }
    DisposableEffect(language) {
        onDispose { stop() }
    }
    OutlinedButton(onClick = {
        if (listening) recognizer?.stopListening()
        else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED) start()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }) {
        Text(if (listening) "Stop listening" else "Start microphone")
    }
    if (status.isNotEmpty()) Text(status)
}

@Composable
internal fun ScanTranslationForm(vm: LexiconViewModel, page: ChildPage, ink: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (page.index == 1) {
            val capture = rememberSearchInputActions { text ->
                vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = text, index = 2))
            }
            ChildParagraph("Photograph a printed word or choose a photo. Latin-script recognition works on this device.", ink)
            Button(onClick = capture.camera) { Text("Open camera or photos") }
        } else {
            var corrected by rememberSaveable { mutableStateOf(page.key) }
            OutlinedTextField(value = corrected, onValueChange = { corrected = it },
                label = { Text("Recognized word") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(enabled = corrected.isNotBlank(), onClick = {
                vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = corrected.trim()))
            }) { Text("Use in Translation Studio") }
        }
    }
}

@Composable
internal fun DocumentTranslationForm(vm: LexiconViewModel, ink: Color) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var document by remember { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var pageNumber by remember { mutableStateOf(0) }
    var selected by rememberSaveable { mutableStateOf("") }
    var lookedUp by rememberSaveable { mutableStateOf("") }
    val pages = remember(document) {
        document.lineSequence().flatMap { it.chunked(1800).asSequence() }.filter { it.isNotBlank() }.toList()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        error = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val label = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    } ?: "Imported text"
                    val data = resolver.openInputStream(uri)?.use { stream ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= 262_144)
                            output.write(buffer, 0, count)
                        }
                        Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(output.toByteArray())).toString()
                    } ?: error("File unavailable")
                    require(data.isNotBlank() && '\u0000' !in data)
                    label to data.removePrefix("\uFEFF")
                }
            }
            result.onSuccess { (label, data) ->
                name = label
                document = data
                reading = false
                pageNumber = 0
            }.onFailure { error = "Choose a readable UTF-8 text file up to 256 KB." }
            loading = false
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!reading || pages.isEmpty()) {
            ChildParagraph("UTF-8 plain text · up to 256 KB. The reader shows the source and offline word translations.", ink)
            Button(onClick = { picker.launch(arrayOf("text/plain")) }, enabled = !loading) { Text("Choose text file") }
            if (loading) ChildParagraph("Opening document…", ink)
            if (error.isNotEmpty()) ChildParagraph(error, ink)
            if (pages.isNotEmpty()) {
                ChildParagraph("$name · ${pages.size} reading sections", ink)
                Button(onClick = { reading = true }) { Text("Open Bilingual Document Reader") }
            }
        } else {
            Text("Bilingual Document Reader", color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp)
            ChildParagraph("$name · ${pageNumber + 1} of ${pages.size}", ink)
            SelectionContainer { ChildParagraph(pages[pageNumber], ink) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(enabled = pageNumber > 0, onClick = { pageNumber -= 1 }) { Text("Previous") }
                TextButton(enabled = pageNumber + 1 < pages.size, onClick = { pageNumber += 1 }) { Text("Next") }
                TextButton(onClick = { reading = false }) { Text("Document info") }
            }
            OutlinedTextField(selected, { selected = it; lookedUp = "" }, label = { Text("Look up a word") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { clipboard.getText()?.text?.let { selected = it; lookedUp = "" } }) { Text("Paste selected word") }
            Button(enabled = selected.isNotBlank(), onClick = { lookedUp = selected.trim() }) { Text("Find word translations") }
            val results = remember(lookedUp) {
                if (lookedUp.isEmpty()) emptyList() else vm.translationEntries(lookedUp)
                    .flatMap { entry -> vm.translationsFor(entry) }
            }
            if (lookedUp.isNotEmpty() && results.isEmpty()) ChildParagraph("No offline word translations found.", ink)
            results.forEach { match -> SelectionContainer { ChildParagraph(match.language + ": " + match.translated, ink) } }
        }
    }
}

internal data class TranslationHistoryItem(
    val wordId: String,
    val original: String,
    val translationId: String,
    val language: String,
    val translated: String,
    val date: Long,
)

internal fun readTranslationHistory(preferences: android.content.SharedPreferences): List<TranslationHistoryItem> {
    val json = runCatching { org.json.JSONArray(preferences.getString("entries", "[]")) }
        .getOrElse { org.json.JSONArray() }
    return (0 until minOf(json.length(), 100)).mapNotNull { index ->
        json.optJSONObject(index)?.let {
            TranslationHistoryItem(it.optString("wordId"), it.optString("original"), it.optString("translationId"),
                it.optString("language"), it.optString("translated"), it.optLong("date"))
        }
    }
}

internal fun writeTranslationHistory(preferences: android.content.SharedPreferences, history: List<TranslationHistoryItem>) {
    val json = org.json.JSONArray()
    history.forEach { entry ->
        json.put(org.json.JSONObject().put("wordId", entry.wordId).put("original", entry.original)
            .put("translationId", entry.translationId).put("language", entry.language)
            .put("translated", entry.translated).put("date", entry.date))
    }
    preferences.edit().putString("entries", json.toString()).apply()
}

@Composable
internal fun TranslationHistoryForm(vm: LexiconViewModel, ink: Color) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("translation_history", android.content.Context.MODE_PRIVATE) }
    var history by remember { mutableStateOf(readTranslationHistory(preferences)) }
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = history.filter { entry ->
        listOf(entry.original, entry.language, entry.translated).any { it.contains(query.trim(), ignoreCase = true) }
    }
    val dateFormat = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(query, { query = it }, label = { Text("Search translations") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        if (filtered.isEmpty()) ChildParagraph(if (history.isEmpty()) "No translations yet." else "No matching translations.", ink)
        filtered.groupBy { dateFormat.format(java.util.Date(it.date)) }.forEach { (day, items) ->
            Text(day, color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
            items.forEach { item ->
                Column {
                    SelectionContainer { ChildParagraph(item.original + " → " + item.translated + " · " + item.language, ink) }
                    Row {
                        TextButton(onClick = {
                            vm.resolveWord(item.wordId)?.let { entry ->
                                vm.openChild(ChildPage(ChildKind.TRANSLATION, item.translationId), entry)
                            }
                        }) { Text("Open") }
                        TextButton(onClick = {
                            history = history.filterNot { it == item }
                            writeTranslationHistory(preferences, history)
                        }) { Text("Remove from history") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SelectedTextCompanion(vm: LexiconViewModel, initialText: String, ink: Color, shared: Boolean) {
    val clipboard = LocalClipboardManager.current
    var selection by rememberSaveable { mutableStateOf(initialText) }
    var lookup by rememberSaveable { mutableStateOf(false) }
    val term = selection.trim()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(selection, { selection = it.take(4096); lookup = false },
            label = { Text(if (shared) "Shared text or link" else "Selected text") }, modifier = Modifier.fillMaxWidth(), maxLines = 8)
        TextButton(onClick = {
            clipboard.getText()?.text?.take(4096)?.let { selection = it; lookup = false }
        }) { Text("Paste selection") }
        Button(enabled = term.isNotEmpty(), onClick = {
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = term))
        }) { Text("Find word translations") }
        OutlinedButton(enabled = term.isNotEmpty(), onClick = { lookup = true }) { Text("Definitions and synonyms") }
        if (lookup) {
            val matches = remember(term) { vm.translationEntries(term) }
            if (matches.isEmpty()) ChildParagraph("No exact offline dictionary entry for this selection.", ink)
            matches.forEach { entry ->
                ChildParagraph(entry.word + " · " + entry.language, ink)
                entry.definitions.forEach { ChildParagraph(it, ink) }
                if (entry.synonyms.isNotEmpty()) ChildParagraph("Synonyms: " + entry.synonyms.joinToString(", "), ink)
                TextButton(onClick = { vm.pronounce(entry.word, entry.language) }) { Text("Pronounce") }
            }
        }
        TextButton(enabled = term.isNotEmpty(), onClick = {
            vm.addNote(NoteCategory.WORD_NOTE, term.take(72), term)
            vm.uiState.value.notes.firstOrNull()?.let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
        }) { Text("Save selection as a note") }
    }
}
