package com.lexicon.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconData
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.StudioLanguage
import com.lexicon.ui.screens.StudioLanguagePicker
import kotlinx.coroutines.delay
import java.util.Locale

internal fun LexiconViewModel.openSearchAcquisition(kind: String) {
    when (kind) {
        "camera" -> openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 1))
        "voice" -> openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 11))
    }
}

/** A native, reviewable search draft. Never falls back to network recognition. */
@Composable
internal fun VoiceSearchForm(vm: LexiconViewModel, ink: Color, accent: Color, useText: (String) -> Unit = {
    vm.setDiscoveryDraft(it)
    vm.openSearch()
}) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val defaultLocale = Locale.getDefault()
    val languages = remember(defaultLocale) {
        (listOf(StudioLanguage(defaultLocale.toLanguageTag(), defaultLocale.displayName), StudioLanguage("en", "English")) +
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second, it.first) })
            .distinctBy { it.code }.sortedBy { it.name }
    }
    var language by rememberSaveable { mutableStateOf(defaultLocale.toLanguageTag()) }
    var draft by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var active by remember { mutableStateOf(true) }
    var listening by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var permissionPending by remember { mutableStateOf(false) }
    var speech by remember { mutableStateOf<SpeechRecognizer?>(null) }
    fun bounded(value: String): String = value.take(512).let {
        if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it
    }
    fun endVoice() {
        val instance = speech
        speech = null
        listening = false
        finishing = false
        runCatching { instance?.cancel() }
        runCatching { instance?.destroy() }
    }
    fun startVoice() {
        if (!active || listening) return
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            message = "Offline speech recognition is unavailable on this device. You can type instead."
            return
        }
        endVoice()
        message = ""
        try {
            val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            speech = recognizer
            listening = true
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() { if (speech === recognizer) finishing = true }
                override fun onError(error: Int) {
                    if (speech !== recognizer) return
                    endVoice()
                    if (active) message = "No offline result. Check the speech language or type your search."
                }
                override fun onResults(results: Bundle?) {
                    if (speech !== recognizer) return
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                    endVoice()
                    if (active && text.isNotEmpty()) {
                        draft = bounded(text)
                        message = if (text.length > draft.length) "Recognition shortened to 512 text units. Review before searching." else "Review the recognised words before searching."
                    } else if (active) message = "No words were heard."
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
        } catch (_: Exception) {
            endVoice()
            message = "Offline speech recognition could not start."
        }
    }
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionPending = false
        if (granted && active && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) startVoice()
        else if (active) message = "Microphone access is optional. You can type your search instead."
    }
    DisposableEffect(owner) {
        active = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) endVoice()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { active = false; owner.lifecycle.removeObserver(observer); endVoice() }
    }
    LaunchedEffect(listening) {
        if (listening) {
            delay(20_000L)
            if (listening) { endVoice(); message = "Voice search timed out. Your previous draft is unchanged." }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Speak a word or phrase", color = ink, style = MaterialTheme.typography.headlineSmall)
        Text("Audio is processed only by your device's offline recognizer. Availability depends on installed speech languages.", color = ink)
        if (!listening && !permissionPending) StudioLanguagePicker("Speech language", languages.firstOrNull { it.code == language }?.name ?: language, languages, "", ink, accent) { if (it.isNotBlank()) language = it }
        else Text(languages.firstOrNull { it.code == language }?.name ?: language, color = ink)
        if (listening) {
            Text(if (finishing) "Preparing recognised words…" else "Listening…", color = accent)
            if (!finishing) OutlinedButton(onClick = { finishing = true; runCatching { speech?.stopListening() }.onFailure { endVoice(); message = "Recognition stopped." } }, modifier = Modifier.fillMaxWidth()) { Text("Finish listening") }
            TextButton(onClick = { endVoice(); message = "Recording cancelled." }) { Text("Cancel recording") }
        } else {
            Button(enabled = !permissionPending, onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startVoice()
                else { permissionPending = true; microphone.launch(Manifest.permission.RECORD_AUDIO) }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(if (permissionPending) "Waiting for permission…" else "Start listening") }
        }
        OutlinedTextField(value = draft, onValueChange = { draft = bounded(it) }, label = { Text("Reviewed search text") }, enabled = !listening && !permissionPending, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 5)
        if (message.isNotBlank()) Text(message, color = ink)
        Button(enabled = draft.isNotBlank() && !listening && !permissionPending, onClick = {
            useText(draft.trim())
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Use text in dictionary search") }
    }
}
