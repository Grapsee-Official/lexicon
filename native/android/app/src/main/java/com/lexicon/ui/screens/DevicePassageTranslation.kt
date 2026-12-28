package com.lexicon.ui.screens

import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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

@Composable
internal fun DevicePassageTranslationForm(vm: LexiconViewModel, route: ChildPage, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val languages = Argos.languages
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
            if (valid) {
                val packs = Argos.route(source, target)
                ready = packs.isNotEmpty() && packs.all { it.installed(context) }
            }
        } finally { checking = false }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!busy) {
            LanguagePairBar(ink,accent,rule,if (valid) ({
                val old = source
                source = target; target = old; ready = false; result = ""; message = ""
            }) else null, from = {
                StudioLanguagePicker("From",name(source).ifBlank { "Choose" },languages,"Choose",ink,accent) {
                    if (source != it) { source = it; ready = false; result = ""; message = "" }
                }
            }, to = {
                StudioLanguagePicker("To",name(target).ifBlank { "Choose" },languages,"Choose",ink,accent) {
                    if (target != it) { target = it; ready = false; result = ""; message = "" }
                }
            })
        } else ChildParagraph(name(source) + " → " + name(target),ink)
        DraftInput(draft,{ draft = bounded(it); result = ""; message = "" },"passage-input","Enter a passage",4096,ink,accent,rule,!busy) {
            ToolIcon(Icons.Outlined.ContentPaste,"Paste",writingInk,!busy) {
                val value = clipboard.getText()?.text
                if (value.isNullOrBlank()) message = "No text on the clipboard"
                else {
                    draft = bounded(value); result = ""
                    message = if (draft != value) "Only the first 4,096 text units fit." else ""
                }
            }
            ToolIcon(Icons.Outlined.Close,"Clear",writingInk,!busy && draft.isNotEmpty()) { draft = ""; result = ""; message = "" }
        }
        Text("Offline translation · Your text stays on this device.",color = accent)
        LocalLanguageSuggestions(draft,languages,ink,enabled=!busy){code -> source=code;ready=false;result="";message=""}
        if (route.key.length > 4096) ChildParagraph("Only the first 4096 text units were brought to this desk.", ink)
        if (!valid) ChildParagraph("Choose two different languages.", ink)
        if (valid && !busy) PackControls(source, target, ink) { refresh++ }
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedButton(onClick = { job?.cancel(); message = "Translation cancelled." }, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        } else Button(enabled = ready && !checking && valid && draft.isNotBlank(), onClick = {
            if (ready) {
                busy = true; result = ""; message = ""
                job = scope.launch {
                    try {
                        result = Argos.translate(context, Argos.route(source, target), draft)
                        message = if (result.isEmpty()) "The device could not translate this passage. No substitute result was generated." else ""
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { message = "Check the installed packs or try a shorter passage." }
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
                    "Original:\n" + draft + "\n\nMachine translation (Argos offline):\n" + result)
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
