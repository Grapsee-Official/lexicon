package com.lexicon.ui.components

import com.lexicon.data.OcrScript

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.compose.runtime.saveable.rememberSaveable
import android.net.Uri
import java.io.File
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.lexicon.data.localTextRecognizer
import kotlinx.coroutines.delay
import java.util.Locale

internal class SearchInputActions(val camera: () -> Unit, val voice: () -> Unit)

/**
 * Camera and microphone are explicit, independent user actions. OCR uses
 * the bundled Latin model and speech uses only the platform on-device
 * recognizer (Android 12+). No network speech fallback or image upload.
 * Captured words are presented for confirmation, not silently searched.
 */
@Composable
internal fun rememberSearchInputActions(onText: (String) -> Unit): SearchInputActions {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val deliver by rememberUpdatedState(onText)
    var active by remember { mutableStateOf(true) }
    var sourcePicker by remember { mutableStateOf(false) }
    var script by rememberSaveable { mutableStateOf(OcrScript.LATIN.name) }
    var words by remember { mutableStateOf<List<String>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var reading by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var speech by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun endVoice() {
        val instance = speech
        speech = null
        listening = false
        instance?.cancel()
        instance?.destroy()
    }

    fun readImage(image: InputImage) {
        reading = true
        val recognizer = localTextRecognizer(OcrScript.valueOf(script))
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (!active) return@addOnSuccessListener
                val candidates = Regex("""[\p{L}\p{M}]+(?:['’\-][\p{L}\p{M}]+)*""")
                    .findAll(result.text).map { it.value }
                    .distinctBy { it.lowercase(Locale.ROOT) }.take(80).toList()
                if (candidates.isEmpty()) message = "No readable words were found for the selected script. Try a clearer photograph."
                else words = candidates
            }
            .addOnFailureListener { if (active) message = "This image could not be read on your device." }
            .addOnCompleteListener {
                recognizer.close()
                if (active) reading = false
            }
    }

    var pendingPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingPhoto?.let(::File)
        pendingPhoto = null
        if (success && active && file != null) {
            runCatching { InputImage.fromFilePath(context, Uri.fromFile(file)) }
                .onSuccess { readImage(it) }
                .onFailure { message = "This photograph could not be opened." }
        }
        file?.delete()
    }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && active) {
            runCatching { InputImage.fromFilePath(context, uri) }
                .onSuccess { readImage(it) }
                .onFailure { message = "This photograph could not be opened." }
        }
    }

    fun startVoice() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            message = "Offline speech recognition is unavailable on this device. You can still type your search."
            return
        }
        endVoice()
        try {
            val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            speech = recognizer
            listening = true
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onError(error: Int) {
                    if (speech !== recognizer) return
                    endVoice()
                    if (active) message = "No offline speech result. Check your device's speech language and try again."
                }
                override fun onResults(results: Bundle?) {
                    if (speech !== recognizer) return
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    endVoice()
                    if (active && text.isNotEmpty()) deliver(text)
                    else if (active) message = "No words were heard. Try again."
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
        } catch (_: Exception) {
            endVoice()
            message = "Offline speech recognition could not start."
        }
    }

    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && active) startVoice()
        else if (active) message = "Microphone access is needed only while you choose voice search."
    }
    DisposableEffect(owner) {
        active = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) endVoice()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            active = false
            owner.lifecycle.removeObserver(observer)
            endVoice()
        }
    }
    LaunchedEffect(listening) {
        if (listening) {
            delay(20_000L)
            if (listening) {
                endVoice()
                message = "Voice search ended. Please try again."
            }
        }
    }

    if (sourcePicker) {
        AlertDialog(
            onDismissRequest = { sourcePicker = false },
            title = { Text("Read a printed word") },
            text = {
                Column {
                    Text("Choose the printed script. Recognition runs entirely on this device.")
                    OcrScript.values().forEach { option ->
                        TextButton(onClick = { script = option.name }) {
                            Text(if (script == option.name) "✓ " + option.label else option.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = {
                sourcePicker = false
                runCatching {
                    val dir = File(context.cacheDir, "word_scan").apply { mkdirs() }
                    val file = File.createTempFile("scan_", ".jpg", dir)
                    pendingPhoto = file.absolutePath
                    camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.scanfiles", file))
                }.onFailure {
                    pendingPhoto?.let { File(it).delete() }
                    pendingPhoto = null
                    message = "No camera is available."
                }
            }) { Text("Camera") } },
            dismissButton = { TextButton(onClick = {
                sourcePicker = false
                runCatching { photo.launch("image/*") }.onFailure { message = "No photo picker is available." }
            }) { Text("Choose photo") } },
        )
    }
    if (reading) {
        AlertDialog(onDismissRequest = {}, title = { Text("Reading the page") },
            text = { Text("Recognising printed words on your device…") }, confirmButton = {})
    }
    if (words.isNotEmpty()) {
        AlertDialog(onDismissRequest = { words = emptyList() }, title = { Text("Choose a word") },
            text = { Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                words.forEach { word ->
                    TextButton(onClick = { words = emptyList(); deliver(word) }) { Text(word) }
                }
            } },
            confirmButton = { TextButton(onClick = { words = emptyList() }) { Text("Close") } })
    }
    if (listening) {
        AlertDialog(onDismissRequest = { endVoice() }, title = { Text("Listening") },
            text = { Text("Speak a word. Your device recognises it locally.") },
            confirmButton = { TextButton(onClick = { speech?.stopListening() }) { Text("Finish") } },
            dismissButton = { TextButton(onClick = { endVoice() }) { Text("Cancel") } })
    }
    message?.let { description ->
        AlertDialog(onDismissRequest = { message = null }, title = { Text("Search assistance") },
            text = { Text(description) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("Done") } })
    }
    return SearchInputActions(
        camera = { if (!reading && !listening) sourcePicker = true },
        voice = {
            if (!reading && !listening) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                    startVoice()
                else microphone.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
    )
}
