package com.lexicon.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.CancellationSignal
import android.view.translation.TranslationCapability
import android.view.translation.TranslationContext
import android.view.translation.TranslationManager
import android.view.translation.TranslationRequest
import android.view.translation.TranslationRequestValue
import android.view.translation.TranslationResponse
import android.view.translation.TranslationSpec
import android.view.translation.Translator
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.lexicon.data.*
import kotlinx.coroutines.*
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

/** Uses only the installed system on-device translation provider. */
@RequiresApi(31)
internal object LocalPassageTranslator {
    private fun capability(manager: TranslationManager, source: String, target: String): TranslationCapability? {
        val from = Locale.forLanguageTag(source)
        val to = Locale.forLanguageTag(target)
        fun matches(tag: String, wanted: Locale): Boolean {
            val actual = Locale.forLanguageTag(tag)
            return actual.language == wanted.language &&
                (wanted.script.isEmpty() || actual.script == wanted.script) &&
                (wanted.country.isEmpty() || actual.country == wanted.country)
        }
        return manager.getOnDeviceTranslationCapabilities(TranslationSpec.DATA_FORMAT_TEXT, TranslationSpec.DATA_FORMAT_TEXT)
            .filter { it.state == TranslationCapability.STATE_ON_DEVICE &&
                matches(it.sourceSpec.locale.toLanguageTag(), from) &&
                matches(it.targetSpec.locale.toLanguageTag(), to) }
            .sortedBy { it.sourceSpec.locale.toLanguageTag() + "/" + it.targetSpec.locale.toLanguageTag() }
            .firstOrNull()
    }

    suspend fun ready(context: Context, source: String, target: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val manager = context.getSystemService(TranslationManager::class.java) ?: return@runCatching false
            capability(manager, source, target) != null
        }.getOrDefault(false)
    }

    suspend fun translate(context: Context, source: String, target: String, text: String): String? {
        val manager = context.getSystemService(TranslationManager::class.java) ?: return null
        val cap = withContext(Dispatchers.IO) { runCatching { capability(manager, source, target) }.getOrNull() } ?: return null
        val spec = TranslationContext.Builder(cap.sourceSpec, cap.targetSpec).build()
        val request = TranslationRequest.Builder().setTranslationRequestValues(listOf(TranslationRequestValue.forText(text))).build()
        val executor = context.mainExecutor
        return withTimeoutOrNull(30000L) {
            suspendCancellableCoroutine<String?> { continuation ->
                val signal = CancellationSignal()
                val active = AtomicReference<Translator?>(null)
                val done = AtomicBoolean(false)
                fun dispose() { active.getAndSet(null)?.let { runCatching { it.destroy() } } }
                fun finish(value: String?) {
                    if (done.compareAndSet(false, true)) {
                        dispose()
                        if (continuation.isActive) continuation.resume(value)
                    }
                }
                continuation.invokeOnCancellation {
                    if (done.compareAndSet(false, true)) {
                        signal.cancel()
                        executor.execute { dispose() }
                    }
                }
                try {
                    manager.createOnDeviceTranslator(spec, executor) { translator ->
                        if (translator == null) { finish(null); return@createOnDeviceTranslator }
                        active.set(translator)
                        if (done.get()) { dispose(); return@createOnDeviceTranslator }
                        try {
                            translator.translate(request, signal, executor) { response ->
                                if (response.isFinalResponse) {
                                    val translated = if (response.translationStatus == TranslationResponse.TRANSLATION_STATUS_SUCCESS)
                                        response.translationResponseValues.get(0)?.text?.toString() else null
                                    finish(translated?.takeIf { it.isNotBlank() && it.length <= 16384 })
                                }
                            }
                        } catch (_: Exception) { finish(null) }
                    }
                } catch (_: Exception) { finish(null) }
            }
        }
    }
}

@Composable
internal fun DevicePassageTranslationForm(vm: LexiconViewModel, route: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val languages = (listOf(StudioLanguage("en", "English")) + LexiconData.thirtySixLanguages.map { StudioLanguage(it.second, it.first) })
        .distinctBy { it.code }.sortedBy { it.name }
    fun name(code: String) = languages.firstOrNull { it.code == code }?.name ?: code
    fun bounded(value: String) = value.take(4096).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
    var source by rememberSaveable { mutableStateOf(route.sourceCode.orEmpty()) }
    var target by rememberSaveable { mutableStateOf(route.targetCode.orEmpty()) }
    var draft by rememberSaveable { mutableStateOf(bounded(route.key)) }
    var result by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    val valid = source.isNotBlank() && target.isNotBlank() && source != target
    val manuscript = state.manuscripts.firstOrNull { it.id == route.manuscriptId }
    val leaf = route.manuscriptLeaf
    val canAttach = manuscript != null && leaf != null && leaf in manuscript.sections.indices &&
        manuscript.sections[leaf] == draft && manuscript.source == source && manuscript.target == target && result.length in 1..8192
    var confirmReplace by rememberSaveable { mutableStateOf(false) }
    var confirmHandoff by rememberSaveable { mutableStateOf(false) }
    val caller = findHandoffActivity(context)
    fun nextConversation(): ConversationSession? {
        val speaker = route.conversationSpeaker ?: return null
        val count = route.conversationCount ?: return null
        return acceptDeviceConversationTurn(vm.uiState.value.conversation,source,target,draft,result,speaker,count,languages)
    }
    fun attach() {
        val id = route.manuscriptId ?: return
        val index = leaf ?: return
        val current = vm.uiState.value.manuscripts.firstOrNull { it.id == id }
        if (current == null || current.sections.getOrNull(index) != draft || current.source != source || current.target != target || result.length !in 1..8192) {
            message = "The original leaf or language pair has changed. Translation was not attached."; return
        }
        vm.editManuscript(id) { it.copy(translatedSections = it.translatedSections + (index to result),
            machineTranslatedLeaves = it.machineTranslatedLeaves + index, displayMode = "Facing leaves") }
        vm.navigateBack()
    }
    LaunchedEffect(source, target, refresh) {
        ready = false
        checking = valid
        try {
            if (valid && Build.VERSION.SDK_INT >= 31) ready = LocalPassageTranslator.ready(context, source, target)
        } finally { checking = false }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TranslationWorkshopArtwork(TranslationMotif.pairedLeaves, accent, card)
        ChildParagraph("Machine translation uses an installed Android on-device provider. It is separate from the dictionary's recorded meanings.", ink)
        if (!busy) {
            StudioLanguagePicker("Original language", name(source).ifBlank { "Choose language" }, languages, "Choose language", ink, accent) {
                source = it; ready = false; result = ""; message = ""
            }
            StudioLanguagePicker("Destination language", name(target).ifBlank { "Choose language" }, languages, "Choose language", ink, accent) {
                target = it; ready = false; result = ""; message = ""
            }
            OutlinedButton(onClick = { val old = source; source = target; target = old; ready = false; result = ""; message = "" }, enabled = valid, modifier = Modifier.fillMaxWidth()) { Text("Swap languages") }
        } else ChildParagraph(name(source) + " → " + name(target), ink)
        OutlinedTextField(draft, { draft = bounded(it); result = ""; message = "" }, enabled = !busy,
            label = { Text("Original passage") }, minLines = 4, maxLines = 12, modifier = Modifier.fillMaxWidth(),
            supportingText = { Text(draft.length.toString() + " / 4096 text units") })
        LocalLanguageSuggestions(draft,languages,ink,enabled=!busy){code -> source=code;ready=false;result="";message=""}
        if (route.key.length > 4096) ChildParagraph("Only the first 4096 text units were brought to this desk.", ink)
        ChildParagraph(when {
            Build.VERSION.SDK_INT < 31 -> "System passage translation requires Android 12 or newer."
            !valid -> "Choose two different languages."
            checking -> "Checking installed translation resources…"
            ready -> "Installed on-device language pair is available."
            else -> "No installed on-device provider reports this pair. Use the dictionary instead or install language resources through your device settings if supported."
        }, ink)
        if (valid && !busy && Build.VERSION.SDK_INT >= 31) TextButton(onClick = { refresh++ }) { Text("Check availability again") }
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedButton(onClick = { job?.cancel(); message = "Translation cancelled." }, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        } else Button(enabled = ready && !checking && valid && draft.isNotBlank(), onClick = {
            if (Build.VERSION.SDK_INT >= 31) {
                busy = true; result = ""; message = ""
                job = scope.launch {
                    try {
                        result = LocalPassageTranslator.translate(context, source, target, draft).orEmpty()
                        message = if (result.isEmpty()) "The device could not translate this passage. No substitute result was generated." else ""
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { message = "The device translator is unavailable." }
                    finally { busy = false }
                }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Translate on device") }
        if (message.isNotBlank()) ChildParagraph(message, ink)
        if (result.isNotBlank() && !busy) {
            Text("Machine translation · " + name(target), color = accent)
            SelectionContainer { Text(result, color = ink) }
            ChildParagraph("Review the meaning before sharing or attaching this translation.", ink)
            if (route.manuscriptId != null) {
                if (!canAttach) ChildParagraph("To attach to the original leaf, keep its exact text and language pair. The result must fit the 8192-unit annotation limit.", ink)
                Button(enabled = canAttach, onClick = {
                    if (leaf != null && manuscript?.translatedSections?.containsKey(leaf) == true) confirmReplace = true else attach()
                }, modifier = Modifier.fillMaxWidth()) { Text("Attach machine translation to original leaf") }
            }
            if (route.conversationSpeaker != null) {
                Button(enabled = nextConversation() != null,onClick = {
                    val next = nextConversation()
                    if (next == null) message = "The original conversation turn has changed. Nothing was sent."
                    else { vm.editConversation { next }; vm.navigateBack() }
                },modifier = Modifier.fillMaxWidth()) { Text("Send reviewed machine translation") }
                if (nextConversation() == null) ChildParagraph("The original draft, language pair and turn must remain unchanged to send this translation.",ink)
            }
            if (caller?.canReplaceOriginalSelection(draft) == true) {
                OutlinedButton(onClick = { confirmHandoff = true },modifier = Modifier.fillMaxWidth()) { Text("Replace original selected text") }
            }
            if (caller?.hasOriginalTextCaller() == true) {
                TextButton(onClick = { if (!caller.returnToTextCaller()) message = "The original caller is no longer available." }) { Text("Return to source app without replacing") }
            }
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(result)); message = "Translation copied." }, modifier = Modifier.fillMaxWidth()) { Text("Copy translation") }
            OutlinedButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, result)
                context.startActivity(Intent.createChooser(send, "Share translation"))
            }, modifier = Modifier.fillMaxWidth()) { Text("Share translation") }
            Button(onClick = {
                val note = vm.addNote(NoteCategory.PERSONAL, "Passage · " + name(source) + " → " + name(target),
                    "Original:\n" + draft + "\n\nMachine translation (Android on-device):\n" + result)
                recordTranslationHistory(context, TranslationHistoryItem(note.id, draft, "device-passage", name(target), result,
                    System.currentTimeMillis(), name(source), "Passage", true), explicit = true)
                vm.openChild(ChildPage(ChildKind.NOTE, note.id))
            }, modifier = Modifier.fillMaxWidth()) { Text("Keep in my notebook") }
        }
    }
    if (confirmHandoff) InlineConfirmation(onDismissRequest = { confirmHandoff = false },
        title = { Text("Replace the selected text?") },
        text = { Text("The original selection in the calling app will be replaced by:\n\n" + (caller?.replacementForOriginalSelection(draft, result) ?: result) + "\n\nReview it before continuing.") },
        confirmButton = { TextButton(onClick = {
            confirmHandoff = false
            if (caller?.replaceOriginalSelection(draft,result) != true) message = "The original selection is no longer eligible for replacement. Copy the result instead."
        }) { Text("Replace selection") } },
        dismissButton = { TextButton(onClick = { confirmHandoff = false }) { Text("Cancel") } })
    if (confirmReplace) InlineConfirmation(onDismissRequest = { confirmReplace = false },
        title = { Text("Replace existing leaf translation?") },
        text = { Text("The existing translation will be replaced with this machine translation. The original text and reading notes will stay unchanged.") },
        confirmButton = { TextButton(onClick = { confirmReplace = false; attach() }) { Text("Replace translation") } },
        dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text("Cancel") } })

}
