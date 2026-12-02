package com.lexicon.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import com.lexicon.DailyWordReminder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.sp
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconData
import com.lexicon.ui.theme.DisplayFontFamily
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.LexiconViewModel

@Composable
internal fun LanguagePairForm(vm:LexiconViewModel, initialSource:String?, ink: Color,accent:Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val preferences = remember(context) { context.getSharedPreferences("language_pair",android.content.Context.MODE_PRIVATE) }
    val choices = remember(state.catalogInfo) {
        (listOf("en" to "English") + state.catalogInfo?.languages.orEmpty().map { it.code to it.name } +
            LexiconData.thirtySixLanguages.map { it.second to it.first }).distinctBy { it.first }.sortedBy { it.second }
    }
    val starter = remember { LexiconData.dictionary.flatMap { LexiconData.translationsFor(it) }.map { it.code }.toSet() + "en" }
    var source by rememberSaveable { mutableStateOf(initialSource ?: preferences.getString("source","en").orEmpty()) }
    var target by rememberSaveable { mutableStateOf(preferences.getString("target","").orEmpty()) }
    var native by rememberSaveable { mutableStateOf(preferences.getString("native","en").orEmpty()) }
    var pairs by rememberSaveable { mutableStateOf(ArrayList(preferences.getString("preferredPairs","").orEmpty().split(",").filter { it.contains(":") }.distinct().take(20))) }
    var status by rememberSaveable { mutableStateOf("") }
    fun name(code:String) = choices.firstOrNull { it.first == code }?.second ?: code
    fun valid(s:String,t:String) = s != t && choices.any { it.first == s } && choices.any { it.first == t }
    fun savePairs(next:List<String>) {
        if (preferences.edit().putString("preferredPairs",next.joinToString(",")).commit()) pairs = ArrayList(next)
        else status = "Unable to save preferred pairs."
    }
    fun readiness(code:String):String = when {
        state.catalogInfo?.languages?.any { it.code == code } == true -> "Catalog present"
        code in starter -> "Starter records only"
        else -> "No local records identified"
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("A TABLE OF CORRESPONDENCE",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp)
        ChildParagraph("Keep the languages you return to most often. A saved pair is a preference, not a promise of offline sentence translation.",ink)
        LanguagePairChoice("Native language",native,choices) {
            if (preferences.edit().putString("native",it).commit()) native = it
            else status = "Unable to save native language."
        }
        LanguagePairChoice("Source",source,choices) { source = it; status = "" }
        ChildParagraph(readiness(source),ink)
        LanguagePairChoice("Destination",target,choices) { target = it; status = "" }
        ChildParagraph(readiness(target),ink)
        OutlinedButton(enabled = valid(source,target),onClick = { val previous = source; source = target; target = previous; status = "" }) { Text("Reverse direction") }
        Button(enabled = valid(source,target),onClick = {
            val key = source + ":" + target
            val next = (listOf(key) + pairs.filterNot { it == key }).take(20)
            if (preferences.edit().putString("source",source).putString("sourceName",name(source)).putString("target",target)
                    .putString("preferredPairs",next.joinToString(",")).commit()) {
                pairs = ArrayList(next); status = "Default pair saved for new Translation Studio sessions."
            } else status = "Unable to save the default pair."
        }) { Text("Save as default pair") }
        Text("Preferred directions",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        if (pairs.isEmpty()) ChildParagraph("No preferred pairs yet.",ink)
        pairs.forEach { pair ->
            val parts = pair.split(":")
            if (parts.size == 2 && valid(parts[0],parts[1])) {
                ChildParagraph(name(parts[0]) + " → " + name(parts[1]),ink)
                Row {
                    TextButton(onClick = { source = parts[0]; target = parts[1]; status = "" }) { Text("Choose") }
                    TextButton(onClick = { savePairs(pairs.filterNot { it == pair }) }) { Text("Forget") }
                }
            }
        }
        ChildParagraph("Installed entries do not guarantee a direct translation for every word or language pair. Native language is recorded independently of the default translation direction.",ink)
        if (status.isNotBlank()) ChildParagraph(status,ink)
    }
}

@Composable
private fun LanguagePairChoice(title: String, code: String, choices: List<Pair<String, String>>, select: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text("$title: " + (choices.firstOrNull { it.first == code }?.second ?: "Choose")) }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { (key, label) ->
                androidx.compose.material3.DropdownMenuItem(text = { Text(label) }, onClick = { open = false; select(key) })
            }
        }
    }
}

@Composable
internal fun WordBuilderForm(vm:LexiconViewModel, initial:String, ink:Color,accent:Color) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var prefix by rememberSaveable { mutableStateOf("") }
    var base by rememberSaveable { mutableStateOf(initial) }
    var suffix by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    val candidate = prefix.trim() + base.trim() + suffix.trim()
    val matches = remember(submitted,state.catalogInfo) { if (submitted.isEmpty()) emptyList() else vm.translationEntries(submitted) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE ROOTS OF WORDS",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp)
        ChildParagraph("Join a prefix, a base and a suffix, then compare the resulting spelling with recorded dictionary entries. Spelling alone does not establish grammatical validity or historical origin.",ink)
        OutlinedTextField(prefix,{ prefix = it.take(40); submitted = "" },label = { Text("Prefix") },singleLine = true,modifier = Modifier.fillMaxWidth())
        OutlinedTextField(base,{ base = it.take(80); submitted = "" },label = { Text("Base word") },singleLine = true,modifier = Modifier.fillMaxWidth())
        OutlinedTextField(suffix,{ suffix = it.take(40); submitted = "" },label = { Text("Suffix") },singleLine = true,modifier = Modifier.fillMaxWidth())
        Text(candidate.ifBlank { "Your spelling" },color = ink,fontFamily = DisplayFontFamily,fontSize = 28.sp)
        Button(enabled = base.isNotBlank(),onClick = { submitted = candidate }) { Text("Check spelling in dictionary") }
        TextButton(onClick = { prefix = ""; suffix = ""; base = initial; submitted = "" }) { Text("Restore starting word") }
        if (submitted.isNotEmpty() && matches.isEmpty()) ChildParagraph("No matching offline entry. This is not proof that the spelling is invalid.",ink)
        matches.take(20).forEach { entry ->
            Text(entry.word + " · " + entry.language,color = ink,fontFamily = DisplayFontFamily,fontSize = 20.sp)
            entry.definitions.take(2).forEach { ChildParagraph(it,ink) }
            OutlinedButton(onClick = { vm.openWord(entry) }) { Text("Open dictionary entry") }
        }
        Text("The root notebook",color = ink,fontFamily = DisplayFontFamily,fontSize = 24.sp)
        ChildParagraph("A small curated collection of historical roots, not an automatic morpheme analysis.",ink)
        OutlinedTextField(query,{ query = it.take(100) },label = { Text("Find a root or derivative") },singleLine = true,modifier = Modifier.fillMaxWidth())
        val roots = LexiconData.morphemeRoots.filter { root -> (listOf(root.root,root.meaning,root.origin)+root.derivatives).any { it.contains(query.trim(),true) } }
        if (roots.isEmpty()) ChildParagraph("No recorded roots match.",ink)
        roots.forEach { root ->
            Text(root.root,color = accent,fontFamily = DisplayFontFamily,fontSize = 24.sp)
            ChildParagraph(root.meaning + " · " + root.origin,ink)
            root.derivatives.forEach { term ->
                TextButton(onClick = { base = term; prefix = ""; suffix = ""; submitted = term }) { Text(term + " · check dictionary") }
            }
        }
    }
}

@Composable
internal fun ReviewStudyList(vm: LexiconViewModel, ids: List<String>, ink: Color) {
    val words = ids.mapNotNull { vm.resolveWord(it) }
    var index by rememberSaveable { mutableStateOf(0) }
    var correct by rememberSaveable { mutableStateOf(0) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val word = words.getOrNull(index)
        if (words.isEmpty()) ChildParagraph("This list has no available dictionary entries.", ink)
        else if (word == null) {
            ChildParagraph("$correct of ${words.size} recalled", ink)
            Button(onClick = { index = 0; correct = 0; revealed = false }) { Text("Review again") }
        } else {
            ChildParagraph("Card ${index + 1} of ${words.size}", ink)
            Text(word.word, color = ink, fontFamily = DisplayFontFamily, fontSize = 26.sp)
            TextButton(onClick = { vm.pronounce(word.word, word.language) }) { Text("Pronounce") }
            if (revealed) {
                word.definitions.forEach { ChildParagraph(it, ink) }
                Button(onClick = { correct++; index++; revealed = false }) { Text("I remembered") }
                OutlinedButton(onClick = { index++; revealed = false }) { Text("Still learning") }
            } else Button(onClick = { revealed = true }) { Text("Reveal meaning") }
        }
    }
}

@Composable
internal fun LearningTools(vm: LexiconViewModel, mode: Int, ink: Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val preferences = remember(context) { context.getSharedPreferences("learning", android.content.Context.MODE_PRIVATE) }
    var goal by remember { mutableStateOf(preferences.getInt("dailyGoal", 10).coerceIn(1, 50)) }
    val remaining = state.studyLists.sumOf { (it.wordIds.size - it.completedWords).coerceAtLeast(0) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (mode) {
            1 -> {
                ChildParagraph("$goal words per day", ink)
                Row {
                    TextButton(enabled = goal > 1, onClick = { goal--; preferences.edit().putInt("dailyGoal", goal).apply() }) { Text("Fewer") }
                    TextButton(enabled = goal < 50, onClick = { goal++; preferences.edit().putInt("dailyGoal", goal).apply() }) { Text("More") }
                }
            }
            2 -> {
                val learned = state.studyLists.sumOf { it.completedWords.coerceIn(0, it.wordIds.size) }
                ChildParagraph("$learned learned · $remaining still to practice", ink)
                state.studyLists.forEach { ChildParagraph(it.title + " · " + it.completedWords + " of " + it.wordIds.size, ink) }
            }
            else -> {
                ChildParagraph(if (remaining == 0) "All current study lists are complete."
                    else "Aim for ${minOf(goal, remaining)} words today · ${(remaining + goal - 1) / goal} days at this pace.", ink)
                state.studyLists.filter { it.completedWords < it.wordIds.size }.forEach { list ->
                    OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.PRACTICE, list.id)) }) { Text("Practice " + list.title) }
                }
            }
        }
    }
}

private data class PersonalShelf(val id: String, val title: String, val description: String, val words: List<String>)

private fun readShelves(store: android.content.SharedPreferences): List<PersonalShelf> {
    val data = runCatching { org.json.JSONArray(store.getString("shelves", "[]")) }.getOrElse { org.json.JSONArray() }
    return (0 until minOf(data.length(), 100)).mapNotNull { index ->
        val item = data.optJSONObject(index) ?: return@mapNotNull null
        val ids = item.optJSONArray("words") ?: org.json.JSONArray()
        PersonalShelf(item.optString("id"), item.optString("title"), item.optString("description"),
            (0 until ids.length()).map { ids.optString(it) }.filter { it.isNotEmpty() })
    }
}

@Composable
internal fun PersonalCollections(vm: LexiconViewModel, page: ChildPage, ink: Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val store = remember(context) { context.getSharedPreferences("personal_shelves", android.content.Context.MODE_PRIVATE) }
    var shelves by remember { mutableStateOf(readShelves(store)) }
    val shelf = shelves.firstOrNull { it.id == page.key }
    var title by rememberSaveable(page.key) { mutableStateOf(shelf?.title.orEmpty()) }
    var description by rememberSaveable(page.key) { mutableStateOf(shelf?.description.orEmpty()) }
    var chosen by rememberSaveable(page.key) { mutableStateOf(ArrayList(shelf?.words.orEmpty())) }
    var query by rememberSaveable(page.key) { mutableStateOf("") }
    fun save(collection: PersonalShelf) {
        shelves = if (shelf == null) shelves + collection else shelves.map { if (it.id == collection.id) collection else it }
        val json = org.json.JSONArray()
        shelves.forEach { item ->
            json.put(org.json.JSONObject().put("id", item.id).put("title", item.title)
                .put("description", item.description).put("words", org.json.JSONArray(item.words)))
        }
        store.edit().putString("shelves", json.toString()).apply()
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (page.index) {
            1 -> {
                Button(enabled = shelves.size < 100, onClick = { vm.openChild(ChildPage(ChildKind.COLLECTION, index = 2)) }) {
                    Text("New collection")
                }
                if (shelves.isEmpty()) ChildParagraph("Create a shelf for words you want to keep together.", ink)
                shelves.sortedBy { it.title.lowercase() }.forEach { item ->
                    OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.COLLECTION, item.id, 3)) }) {
                        Text(item.title + " · " + item.words.size)
                    }
                }
            }
            2 -> {
                OutlinedTextField(title, { title = it.take(100) }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it.take(500) }, label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(), maxLines = 5)
                ChildParagraph("Choose from your bookmarked and favorite words.", ink)
                (state.savedWordIds + state.favoriteWordIds + chosen).distinct().mapNotNull { vm.resolveWord(it) }.forEach { word ->
                    OutlinedButton(onClick = {
                        chosen = ArrayList(if (word.id in chosen) chosen - word.id else chosen + word.id)
                    }) { Text((if (word.id in chosen) "✓ " else "") + word.word) }
                }
                Button(enabled = title.isNotBlank(), onClick = {
                    val updated = PersonalShelf(shelf?.id ?: java.util.UUID.randomUUID().toString(),
                        title.trim(), description.trim(), chosen)
                    save(updated)
                    vm.openChild(ChildPage(ChildKind.COLLECTION, updated.id, 3))
                }) { Text("Save collection") }
            }
            3 -> if (shelf == null) {
                ChildParagraph("This collection is unavailable.", ink)
            } else {
                Text(shelf.title, color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp)
                if (shelf.description.isNotEmpty()) ChildParagraph(shelf.description, ink)
                val words = shelf.words.mapNotNull { vm.resolveWord(it) }.sortedBy { it.word.lowercase() }
                OutlinedTextField(query, { query = it }, label = { Text("Search collection") }, modifier = Modifier.fillMaxWidth())
                words.filter { it.word.contains(query.trim(), ignoreCase = true) }.forEach { word ->
                    TextButton(onClick = { vm.openWord(word) }) { Text(word.word) }
                }
                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.COLLECTION, shelf.id, 2)) }) { Text("Edit collection") }
                TextButton(enabled = words.isNotEmpty(), onClick = {
                    clipboard.setText(AnnotatedString(words.joinToString("\n") { it.word }))
                }) { Text("Copy word list") }
            }
        }
    }
}

@Composable
internal fun ActivityHistoryForm(vm: LexiconViewModel, ink: Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val preferences = remember(context) { context.getSharedPreferences("translation_history", android.content.Context.MODE_PRIVATE) }
    var query by rememberSaveable { mutableStateOf("") }
    var section by rememberSaveable { mutableStateOf("Searches") }
    val term = query.trim()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(query, { query = it }, label = { Text("Search activity") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        listOf("Searches", "Translations", "Notes").forEach { label ->
            TextButton(onClick = { section = label }) { Text(if (section == label) "✓ $label" else label) }
        }
        when (section) {
            "Searches" -> {
                val results = state.recentSearches.filter { it.contains(term, ignoreCase = true) }
                if (results.isEmpty()) ChildParagraph("No matching searches.", ink)
                results.forEach { search -> TextButton(onClick = { vm.lookupCategoryTerm(search) }) { Text(search) } }
            }
            "Translations" -> {
                val results = readTranslationHistory(preferences).filter { entry ->
                    listOf(entry.original, entry.language, entry.translated).any { it.contains(term, ignoreCase = true) }
                }
                if (results.isEmpty()) ChildParagraph("No matching translations.", ink)
                results.forEach { entry -> TextButton(onClick = {
                    vm.resolveWord(entry.wordId)?.let { word ->
                        vm.openChild(ChildPage(ChildKind.TRANSLATION, entry.translationId), word)
                    }
                }) { Text(entry.original + " → " + entry.translated) } }
                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 4)) }) { Text("Manage translation history") }
            }
            else -> {
                val results = state.notes.filter { it.title.contains(term, true) || it.body.contains(term, true) }
                if (results.isEmpty()) ChildParagraph("No matching notes.", ink)
                results.forEach { note ->
                    TextButton(onClick = { vm.openChild(ChildPage(ChildKind.NOTE, note.id)) }) { Text(note.title + " · " + note.dateLabel) }
                }
            }
        }
    }
}

@Composable
internal fun WelcomeForm(vm: LexiconViewModel, mode: Int, ink: Color) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("personal_profile", android.content.Context.MODE_PRIVATE) }
    val available = (listOf("en" to "English") + state.catalogInfo?.languages.orEmpty().map { it.code to it.name } +
        LexiconData.thirtySixLanguages.map { it.second to it.first }).distinctBy { it.first }.sortedBy { it.second }
    var name by rememberSaveable { mutableStateOf(preferences.getString("name", "").orEmpty()) }
    var language by rememberSaveable { mutableStateOf(preferences.getString("language", "en").orEmpty()) }
    var interests by remember { mutableStateOf(preferences.getStringSet("interests", emptySet()).orEmpty().toSet()) }
    var saved by remember { mutableStateOf(false) }
    fun open(index: Int) { vm.openChild(ChildPage(ChildKind.ONBOARDING, index = index)) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (mode) {
            0 -> {
                ChildParagraph("Look up a word, bring a passage, or keep a note for next time.", ink)
                Button(onClick = { open(1) }) { Text("Set up Lexora") }
                TextButton(onClick = { open(4) }) { Text("Using selected text") }
            }
            1 -> {
                ChildParagraph("Choose the language you know best.", ink)
                LanguagePairChoice("Native language", language, available) { language = it }
                Button(onClick = { preferences.edit().putString("language", language).apply(); open(2) }) { Text("Continue") }
            }
            2 -> {
                ChildParagraph("Choose a destination language for word translation.", ink)
                LanguagePairForm(available, ink)
                TextButton(onClick = { open(3) }) { Text("Continue to interests") }
            }
            3 -> {
                ChildParagraph("Choose what you’d like to do in Lexora.", ink)
                listOf("Reading", "Writing", "Translation", "Study").forEach { interest ->
                    OutlinedButton(onClick = {
                        interests = if (interest in interests) interests - interest else interests + interest
                        preferences.edit().putStringSet("interests", interests).apply()
                    }) { Text((if (interest in interests) "✓ " else "") + interest) }
                }
                Button(onClick = { open(4) }) { Text("Continue") }
            }
            4 -> {
                ChildParagraph("In compatible apps, select text and choose Lexora from the text actions or Share menu. You can also copy text and paste it into Selected Text Companion.", ink)
                Button(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 5)) }) { Text("Try Selected Text Companion") }
                TextButton(onClick = { open(5) }) { Text("Open profile") }
            }
            else -> {
                OutlinedTextField(name, { name = it.take(80); saved = false }, label = { Text("Display name") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                ChildParagraph("Native language: " + (available.firstOrNull { it.first == language }?.second ?: language), ink)
                if (interests.isNotEmpty()) ChildParagraph(interests.sorted().joinToString(" · "), ink)
                ChildParagraph("${state.savedWordIds.size} bookmarks · ${state.notes.size} notes on this device", ink)
                Button(onClick = { preferences.edit().putString("name", name.trim()).apply(); saved = true }) { Text("Save profile") }
                if (saved) ChildParagraph("Profile saved on this device.", ink)
                TextButton(onClick = { open(1) }) { Text("Change native language") }
                TextButton(onClick = { open(3) }) { Text("Edit interests") }
            }
        }
    }
}

internal val settingsPageNames = listOf(
    "Settings", "Appearance & Themes", "Language & Input", "Offline Storage",
    "Privacy & Data Control", "Backup & Export", "Notifications & Reminders",
    "Accessibility & Reading Controls", "Help & About",
)

@Composable
internal fun SettingsTools(vm: LexiconViewModel, mode: Int, ink: Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var reminders by remember { mutableStateOf(DailyWordReminder.enabled(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { approved ->
        if (approved) reminders = DailyWordReminder.enable(context)
        else message = "Notifications are disabled in system settings."
    }
    fun navigate(kind: ChildKind, index: Int) { vm.openChild(ChildPage(kind, index = index)) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (mode) {
            0 -> settingsPageNames.drop(1).forEachIndexed { i, title ->
                OutlinedButton(onClick = { navigate(ChildKind.SETTINGS, i + 1) }, modifier = Modifier.fillMaxWidth()) { Text(title) }
            }
            1 -> {
                OutlinedButton(onClick = { vm.setDarkMode(false) }) { Text(if (state.isDark) "Daylight" else "✓ Daylight") }
                OutlinedButton(onClick = { vm.setDarkMode(true) }) { Text(if (state.isDark) "✓ Moonlight" else "Moonlight") }
                TextButton(onClick = { navigate(ChildKind.READING_LIBRARY, 7) }) { Text("Reading typography") }
            }
            2 -> {
                TextButton(onClick = { navigate(ChildKind.ONBOARDING, 1) }) { Text("Native language") }
                TextButton(onClick = { navigate(ChildKind.LANGUAGES, 1) }) { Text("Preferred language pair") }
                TextButton(onClick = { navigate(ChildKind.LANGUAGES, 0) }) { Text("Explore available languages") }
            }
            3 -> {
                ChildParagraph(state.catalogInfo?.let { "${it.wordCount} installed dictionary entries" } ?: "Using the bundled starter dictionary.", ink)
                Button(onClick = { navigate(ChildKind.LANGUAGES, 2) }) { Text("View installed resources") }
            }
            4 -> {
                ChildParagraph("Search history, translation history, notes, and imported books are stored on this device.", ink)
                TextButton(onClick = { navigate(ChildKind.HISTORY, 1) }) { Text("View activity history") }
                TextButton(onClick = { navigate(ChildKind.TRANSLATION_STUDIO, 4) }) { Text("Manage translation history") }
                TextButton(enabled = state.recentSearches.isNotEmpty(), onClick = { confirm = true }) { Text("Clear recent searches") }
            }
            5 -> {
                ChildParagraph("Export a text copy of your notes using the system share menu.", ink)
                Button(enabled = state.notes.isNotEmpty(), onClick = {
                    val payload = state.notes.joinToString("\n\n") { it.title + "\n" + it.body }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, payload)
                    }
                    context.startActivity(Intent.createChooser(intent, "Export notes"))
                }) { Text("Export notes") }
            }
            6 -> {
                ChildParagraph("Word of the Day · 9:00 AM local time", ink)
                Button(onClick = {
                    message = ""
                    when {
                        reminders -> { DailyWordReminder.disable(context); reminders = false }
                        DailyWordReminder.allowed(context) -> reminders = DailyWordReminder.enable(context)
                        Build.VERSION.SDK_INT >= 33 -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else -> message = "Notifications are disabled in system settings."
                    }
                }) { Text(if (reminders) "Turn off daily reminder" else "Turn on daily reminder") }
                TextButton(onClick = {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    runCatching { context.startActivity(intent) }
                }) { Text("Open system notification settings") }
                if (message.isNotEmpty()) ChildParagraph(message, ink)
            }
            7 -> {
                TextButton(onClick = { navigate(ChildKind.READING_LIBRARY, 7) }) { Text("Reading text and line spacing") }
                TextButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }) {
                    Text("Open system accessibility settings")
                }
            }
            else -> {
                val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
                ChildParagraph("Lexora · $version", ink)
                TextButton(onClick = { navigate(ChildKind.ONBOARDING, 4) }) { Text("How text selection works") }
                TextButton(onClick = { navigate(ChildKind.SETTINGS, 4) }) { Text("Privacy and stored data") }
                TextButton(onClick = { navigate(ChildKind.LANGUAGES, 2) }) { Text("Troubleshoot offline resources") }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Clear recent searches?") },
        confirmButton = { TextButton(onClick = { vm.clearRecentSearches(); confirm = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}

internal fun atlasFamily(code:String):String = when(code) {
    "en","de","nl","sv","no","da","is" -> "Germanic"
    "fr","es","it","pt","ro" -> "Romance"
    "ga","cy","gd" -> "Celtic"
    "pl","cs","ru","uk" -> "Slavic"
    "fi","hu" -> "Uralic"
    "el" -> "Hellenic"
    "tr" -> "Turkic"
    "ar" -> "Semitic"
    "fa" -> "Iranian"
    "hi","bn","ur" -> "Indo-Aryan"
    "ta" -> "Dravidian"
    "ja" -> "Japonic"
    "ko" -> "Koreanic"
    "zh" -> "Sinitic"
    "vi" -> "Austroasiatic"
    "th" -> "Kra-Dai"
    "id" -> "Austronesian"
    "sw" -> "Bantu"
    "la" -> "Italic"
    else -> "Not recorded"
}

internal fun atlasScript(code:String):String = when(code) {
    "en","de","nl","sv","no","da","is","fr","es","it","pt","ro","ga","cy","gd","pl","cs","fi","hu","tr","vi","id","sw","la" -> "Latin"
    "ru","uk" -> "Cyrillic"
    "el" -> "Greek"
    "ar" -> "Arabic"
    "fa","ur" -> "Perso-Arabic"
    "hi" -> "Devanagari"
    "bn" -> "Bengali"
    "ta" -> "Tamil"
    "ja" -> "Kanji and kana"
    "ko" -> "Hangul"
    "zh" -> "Han"
    "th" -> "Thai"
    else -> "Not recorded"
}
