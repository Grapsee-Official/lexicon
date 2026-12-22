package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.theme.*

private fun Expedition.promptAvailable(n: Int) = n in 0..1 || "editions1" in editions

@Composable
internal fun Expedition.WritingRoom() {
    Banner("Writing Studio", "By the window", R.drawable.explore_journal)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Section("Writing prompts", "notebook", "My notes")
        catalog.prompts.forEachIndexed { n, prompt ->
            val draft = prefs.getString("draft$n", "").orEmpty()
            val available = promptAvailable(n)
            val label = when {
                !available -> "Letters from the Valley"
                draft.isNotBlank() -> "Continue writing"
                else -> "Begin writing"
            }
            Column(Modifier.padding(bottom = 10.dp).fillMaxWidth().panel {
                if (available) open("journal", n) else open("editions1")
            }.padding(16.dp)) {
                Overline("Prompt ${n + 1}")
                Prose(prompt, 16, Modifier.padding(vertical = 8.dp))
                Caption("$label  →", color = green)
            }
        }
        Section("Writing desk")
        ListPanel {
            Option("New manuscript", "Start with a blank page") { native(ChildKind.DRAFT_EDITOR) }
            RuleLine()
            Option("My writing desk", "Manuscripts and writing tools") { native(ChildKind.WRITING_STUDIO) }
        }
    }
}

@Composable
internal fun Expedition.Notebook() {
    Banner("Field notes", "Your writing", R.drawable.explore_journal)
    val drafts = prefs.all.filter { (k, value) ->
        (k.startsWith("note/") && k.substringAfter('/') in catalog.entries ||
            k.startsWith("draft") && k.drop(5).toIntOrNull() in catalog.prompts.indices) &&
            value is String && value.isNotBlank()
    }.keys.sortedByDescending { prefs.getLong("modified:$it", 0) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Find("Search your writing…", query) { query = it }
        Choices(listOf("All", "Prompts", "Notes"), filter) { filter = it }
        val matching = drafts.filter { id ->
            val fromPrompt = id.startsWith("draft")
            val title = if (fromPrompt) catalog.prompts[id.drop(5).toInt()] else catalog.entries[id.substringAfter('/')]?.title.orEmpty()
            (filter == 0 || (filter == 1) == fromPrompt) &&
                (title.contains(query.trim(), true) || prefs.getString(id, "").orEmpty().contains(query.trim(), true))
        }
        if (matching.isEmpty()) Prose(if (drafts.isEmpty()) "Write from a prompt or leave a note beside a story. Your writing stays on this device." else "No notes match this search.", 16)
        matching.forEach { id ->
            val n = id.removePrefix("draft").toIntOrNull()
            val name = if (n != null) "Writing prompt ${n + 1}" else catalog.entries.getValue(id.substringAfter('/')).title
            val excerpt = prefs.getString(id, "").orEmpty().trim().lineSequence().first().take(90)
            Box(Modifier.padding(bottom = 9.dp).fillMaxWidth().panel()) {
                Option(name, excerpt) { if (n != null) open("journal", n) else open(id) }
            }
        }
        Action("Browse writing prompts") { open("tools5") }
    }
}

@Composable
internal fun Expedition.Journal() {
    if (index !in catalog.prompts.indices) return Unavailable()
    if (!promptAvailable(index)) return Edition(1)
    Banner("Writing prompt ${index + 1}", "By the window", R.drawable.explore_journal)
    NotePaper("draft$index", catalog.prompts[index])
}

@Composable
internal fun Expedition.FieldNote() {
    val item = catalog.entries[key.substringAfter('/')] ?: return Unavailable()
    Banner(item.title, "Field note", if (item in catalog.words) R.drawable.explore_journal else item.art)
    NotePaper(key, if (item in catalog.words) item.body else "What would you like to remember about “${item.title}”?")
    Box(Modifier.padding(horizontal = 16.dp)) { EntryRow(item) }
}

@Composable
private fun Expedition.NotePaper(id: String, prompt: String) {
    var draft by remember(id) { mutableStateOf(prefs.getString(id, "").orEmpty()) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    fun write(value: String) {
        draft = value
        val edit = prefs.edit()
        if (value.isEmpty()) edit.remove(id).remove("modified:$id")
        else edit.putString(id, value).putLong("modified:$id", System.currentTimeMillis())
        edit.apply()
    }
    Column(Modifier.padding(16.dp)) {
        Column(Modifier.fillMaxWidth().panel().padding(16.dp)) {
            Prose(prompt, 17, Modifier.padding(bottom = 12.dp))
            RuleLine()
            BasicTextField(draft, { write(it) }, Modifier.fillMaxWidth().padding(vertical = 14.dp).heightIn(min = 160.dp),
                textStyle = TextStyle(fontSize = 17.sp, lineHeight = 27.sp, fontFamily = LongFontFamily, color = ink),
                cursorBrush = SolidColor(green), decorationBox = { field ->
                    if (draft.isEmpty()) Caption("Start writing…", size = 16)
                    field()
                })
            Caption(if (draft.isBlank()) "Saved locally as you write" else "Saved on this device · ${draft.trim().split(Regex("\\s+")).size} words")
        }
        if (draft.isNotBlank()) {
            if (draft.length <= 16000) Action("Copy to draft editor") {
                vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR, draft, sourceCode = "en"))
            } else Caption("Your note is saved. The draft editor accepts up to 16,000 characters.")
            if (deleting) {
                Prose("Delete this note from this device?", 16)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ButtonText("Keep note") { deleting = false }
                    ButtonText("Delete note") { write(""); deleting = false }
                }
            } else ButtonText("Delete note") { deleting = true }
        }
        ButtonText("All field notes") { open("notebook") }
    }
}
