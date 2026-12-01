package com.lexicon.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import com.lexicon.data.StudioLanguage
import com.lexicon.data.StudioPair
import com.lexicon.data.StudioLookup
import com.lexicon.data.WordEntry
import com.lexicon.data.WordTranslation
import com.lexicon.data.bilingualNoteBody
import com.lexicon.data.translationAlternatives
import com.lexicon.data.translationSenseGroups
import com.lexicon.data.translationMatchesQuery
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalConfiguration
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
internal fun TranslationStudioForm(vm: LexiconViewModel, initialText: String, ink: Color, accent: Color, card: Color, rule: Color) {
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
    var source by rememberSaveable { mutableStateOf(studioLanguageCode(preferences.getString("sourceName", "").orEmpty(), languages).orEmpty()) }
    var target by rememberSaveable { mutableStateOf(preferences.getString("target", "").orEmpty().takeIf { code -> languages.any { it.code == code } } ?: "") }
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
    fun changeText(value: String) { draft = value.take(512); submitted = "" }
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
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("THE CORRESPONDENCE DESK", color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.5.sp)
        Column(Modifier.fillMaxWidth().border(1.dp, rule, RoundedCornerShape(14.dp))
            .background(card, RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            StudioLanguagePicker("From", if (source.isBlank()) "Detect from word" else name(source), languages, "Detect from word", ink, accent, ::chooseSource)
            OutlinedTextField(draft, ::changeText,
                modifier = Modifier.fillMaxWidth().testTag("studio-input"),
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = LongFontFamily, fontSize = 17.sp, color = ink),
                label = { Text("Word or recorded phrase") }, minLines = 3, maxLines = 6,
                supportingText = { Text("${draft.length} / 512 · exact dictionary entries") })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { clipboard.getText()?.text?.let(::changeText) }) { Text("Paste") }
                TextButton(onClick = { changeText("") }, enabled = draft.isNotEmpty()) { Text("Clear") }
            }
            if (source.isNotBlank()) InterpreterMicrophone(source, ::changeText)
            else ChildParagraph("Choose a source language to use the microphone.", ink)
            TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 1)) }) { Text("Camera / scan") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            OutlinedButton(enabled = swapSource.isNotEmpty() && target.isNotEmpty() && swapSource != target,
                onClick = { source = target; target = swapSource; submitted = "" },
                modifier = Modifier.testTag("studio-swap")) { Text("⇅  Swap languages") }
        }
        Column(Modifier.fillMaxWidth().border(1.dp, rule, RoundedCornerShape(14.dp))
            .background(card, RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            StudioLanguagePicker("To", if (target.isBlank()) "All destinations" else name(target), languages, "All destinations", ink, accent, ::chooseTarget)
            ChildParagraph(if (state.catalogLoading) "Checking the offline library…" else if (state.catalogInfo == null)
                "Starter dictionary · translation coverage varies by language."
            else if (state.catalogInfo?.developmentOnly == true) "Partial development library · only recorded equivalents."
            else "Offline dictionary · only recorded equivalents.", ink)
            Button(onClick = { submitted = draft.trim() }, enabled = draft.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("studio-translate")) { Text("Find translations") }
            Text("Dictionary equivalents, not automatic sentence translation.", color = accent, fontFamily = LongFontFamily, fontSize = 13.sp)
        }
        if (submitted.isNotEmpty()) {
            Text("From the dictionary", color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
            if (source.isBlank()) ChildParagraph(when (lookup.sources.size) {
                0 -> "No exact source language match."
                1 -> "Matching source: " + lookup.sources.first() + "."
                else -> "This spelling occurs in: " + lookup.sources.joinToString(", ") + ". Choose a source to narrow it."
            }, ink)
            if (lookup.matches.isEmpty()) ChildParagraph("No recorded equivalent for this selection. Try another language or a single dictionary word.", ink)
            lookup.matches.forEach { match ->
                OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, match.translation.identity), match.entry) },
                    modifier = Modifier.fillMaxWidth().testTag("studio-result:" + match.entry.id + ":" + match.translation.code),
                    shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(match.translation.translated, color = ink, fontFamily = DisplayFontFamily, fontSize = 21.sp)
                        Text(studioLanguageName(match.entry.language) + " → " + match.translation.language + " · " + match.entry.partOfSpeechLabel, color = accent, fontSize = 12.sp)
                        val sense = match.translation.sense
                        val variant = match.translation.sourceLanguage
                        if (variant.isNotBlank() && variant != match.translation.code) Text("Variant · " + variant, color = accent, fontSize = 12.sp)
                        Text(sense.ifBlank { "Translation sense not recorded" }, color = ink, fontFamily = LongFontFamily, fontSize = 14.sp)
                    }
                }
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
        Text("Letters & manuscripts", color = ink, fontFamily = DisplayFontFamily, fontSize = 20.sp)
        listOf(3 to "Import a text document", 4 to "Translation history", 5 to "Selected Text Companion", 6 to "Bring text from another app").forEach { (index, title) ->
            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = index)) }, modifier = Modifier.fillMaxWidth()) { Text(title) }
        }
    }
}

@Composable
private fun StudioLanguagePicker(label: String, current: String, languages: List<StudioLanguage>, auto: String,
                                 ink: Color, accent: Color, select: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label.uppercase(), color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.sp)
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("studio-language:" + label)) {
                Text(current + "  ▾", color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
            }
            androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                androidx.compose.material3.DropdownMenuItem(text = { Text(auto) }, onClick = { select(""); open = false })
                languages.forEach { language ->
                    androidx.compose.material3.DropdownMenuItem(text = { Text(language.name) }, onClick = { select(language.code); open = false })
                }
            }
        }
    }
}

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
        Text("A BILINGUAL FOLIO", color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.5.sp)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val original: @Composable (Modifier) -> Unit = { modifier ->
                TranslationFolioLeaf(modifier, "I · ORIGINAL", sourceLanguage, word.word,
                    word.phonetic, ink, accent, card, rule,
                    onSpeak = { vm.pronounce(word.word, word.language) },
                    onCopy = { copy(word.word, "Original copied") })
            }
            val translated: @Composable (Modifier) -> Unit = { modifier ->
                TranslationFolioLeaf(modifier, "II · TRANSLATION", translation.language, translation.translated,
                    translation.transliteration, ink, accent, card, rule,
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
        Text("Recorded dictionary equivalent · not a generated sentence", color = accent, fontFamily = LongFontFamily, fontSize = 13.sp)
        if (translation.sense.isNotBlank()) {
            Text("In this sense", color = ink, fontFamily = DisplayFontFamily, fontSize = 21.sp)
            SelectionContainer { ChildParagraph(translation.sense, ink) }
        }
        if (translation.sourceLanguage.isNotBlank() && translation.sourceLanguage != translation.code)
            ChildParagraph("Recorded language variant: " + translation.sourceLanguage, ink)
        Button(onClick = {
            vm.addNote(NoteCategory.WORD_NOTE, word.word + " — " + translation.language, noteBody)
            vm.uiState.value.notes.firstOrNull()?.let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("translation-save")) { Text("Keep in my notebook") }
        OutlinedButton(onClick = {
            val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, noteBody) }
            context.startActivity(Intent.createChooser(intent, "Share bilingual entry"))
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Share both languages") }
        OutlinedButton(onClick = { copy(noteBody, "Bilingual entry copied") }, modifier = Modifier.fillMaxWidth()) { Text("Copy both languages") }
        Text("Other ways to say it", color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
        if (alternatives.isEmpty()) ChildParagraph("No other equivalent in this language is recorded for this entry.", ink)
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
            modifier = Modifier.testTag("translation-nuance")) { Text("Explore all recorded meanings & alternatives") }
        Column(Modifier.fillMaxWidth().border(1.dp, rule, RoundedCornerShape(12.dp)).background(card, RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Read a little deeper", color = ink, fontFamily = DisplayFontFamily, fontSize = 21.sp)
            ChildParagraph("Select and copy a word from either folio, then paste it below. Lookup stays in the chosen language.", ink)
            OutlinedButton(onClick = { targetLookup = !targetLookup; lookupTerm = "" }) { Text("Look up in $lookupLanguage · Change") }
            OutlinedTextField(lookupDraft, { lookupDraft = it.take(256); lookupTerm = "" },
                label = { Text("Selected word or phrase") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { clipboard.getText()?.text?.let { lookupDraft = it.take(256); lookupTerm = "" } }) { Text("Paste") }
                TextButton(onClick = { lookupDraft = if (targetLookup) translation.translated else word.word; lookupTerm = "" }) { Text("Use entry") }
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
            modifier = Modifier.fillMaxWidth()) { Text("Sources & attribution") }
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, translation.identity, index = 2), word) },
            modifier = Modifier.fillMaxWidth().testTag("translation-handoff")) { Text("Copy, share, or return to your app") }
    }
}

@Composable
private fun TranslationFolioLeaf(modifier: Modifier, label: String, language: String, text: String, phonetic: String,
                                 ink: Color, accent: Color, card: Color, rule: Color, onSpeak: () -> Unit, onCopy: () -> Unit) {
    Column(modifier.border(1.dp, rule, RoundedCornerShape(12.dp)).background(card, RoundedCornerShape(12.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = accent, fontFamily = DisplayFontFamily, fontSize = 12.sp, letterSpacing = 1.2.sp)
        Text(language, color = ink, fontFamily = DisplayFontFamily, fontSize = 19.sp)
        Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
        SelectionContainer { Text(text, color = ink, fontFamily = LongFontFamily, fontSize = 25.sp) }
        if (phonetic.isNotBlank()) SelectionContainer { Text(phonetic, color = ink, fontFamily = LongFontFamily, fontSize = 15.sp) }
        TextButton(onClick = onSpeak, modifier = Modifier.heightIn(min = 48.dp)) { Text("Speak") }
        TextButton(onClick = onCopy, modifier = Modifier.heightIn(min = 48.dp)) { Text("Copy") }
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
            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, selected.identity), word) }, modifier = Modifier.fillMaxWidth()) { Text("Open compared equivalent") }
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
                        TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION, row.identity), word) }) { Text("Open equivalent") }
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
        if (vm.wordSources(word).isNotEmpty()) OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.SOURCES), word) }, modifier = Modifier.fillMaxWidth()) { Text("Consult recorded sources") }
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
