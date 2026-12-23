package com.lexicon.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lexicon.R
import com.lexicon.data.*

internal data class LexoraShortcut(val group: String, val title: String, val subtitle: String, val visit: () -> Unit)

internal fun Expedition.shortcuts(): List<LexoraShortcut> = listOf(
    LexoraShortcut("Study", "Flashcards & Review", "Review your study lists") { native(ChildKind.PRACTICE) },
    LexoraShortcut("Study", "Study lists", "Manage your decks") { vm.navigate(ScreenRoute.STUDY_LISTS) },
    LexoraShortcut("Study", "Learning progress", "Review activity and streaks") { native(ChildKind.STUDY_LIST, 2) },
    LexoraShortcut("Study", "Personal study plan", "Daily targets and weekly goals") { native(ChildKind.STUDY_LIST, 3) },
    LexoraShortcut("Languages", "Pronunciation Studio", "Hear a word") {
        vm.openChild(ChildPage(ChildKind.WORD_ACTIONS, index = 1), LexiconData.featuredWord())
    },
    LexoraShortcut("Languages", "Language Explorer", "Browse supported languages") { native(ChildKind.LANGUAGES) },
    LexoraShortcut("Languages", "Offline library", "Manage language downloads") { native(ChildKind.LANGUAGES, 2) },
    LexoraShortcut("Languages", "Phrases & idioms", "Everyday expressions") { native(ChildKind.IDIOM) },
    LexoraShortcut("Languages", "Word Builder", "Explore roots and endings") { native(ChildKind.WORD_ACTIONS, 2) },
    LexoraShortcut("Translation", "Translation Studio", "Translate text") { native(ChildKind.TRANSLATION_STUDIO) },
    LexoraShortcut("Translation", "Conversation translator", "Take turns speaking") { native(ChildKind.CONVERSATION) },
    LexoraShortcut("Translation", "Camera translator", "Read text in a picture") { native(ChildKind.TRANSLATION_STUDIO, 1) },
    LexoraShortcut("Translation", "Document translation", "Import a file") { native(ChildKind.TRANSLATION_STUDIO, 3) },
    LexoraShortcut("Translation", "Language pairs", "Set translation directions") { native(ChildKind.LANGUAGES, 1) },
    LexoraShortcut("Translation", "Selected text companion", "Paste or select text") { native(ChildKind.TRANSLATION_STUDIO, 5) },
    LexoraShortcut("Words", "Expanded exploration", "Words in other languages") { vm.navigate(ScreenRoute.EXPANDED_EXPLORATION) },
    LexoraShortcut("Words", "Word of the day", "Read today’s entry") { vm.navigate(ScreenRoute.WORD_OF_THE_DAY) },
    LexoraShortcut("Words", "Explore categories", "Browse by subject") { vm.navigate(ScreenRoute.CATEGORY_DIRECTORY) },
    LexoraShortcut("Writing", "Writing Studio", "Your drafts and writing tools") { native(ChildKind.WRITING_STUDIO) },
    LexoraShortcut("Writing", "Draft editor", "Blank manuscript") { native(ChildKind.DRAFT_EDITOR) },
    LexoraShortcut("Reading", "Reading Library", "Books and manuscripts") { native(ChildKind.READING_LIBRARY) },
    LexoraShortcut("Reading", "From the Library", "Read articles") { vm.openLibrary() },
    LexoraShortcut("Adventures", "Adventurers’ Guild", "Notice board and solo adventures") { open("guild") },
    LexoraShortcut("Adventures", "Map of the valley", "Walk Alderwick, Heron Hall and Thorn Ferry") { open("guild/map") },
    LexoraShortcut("Adventures", "Field journal", "Search discoveries and personal notes") { open("guild/journal") },
    LexoraShortcut("Reading", "Reading preferences", "Typography") { native(ChildKind.READING_LIBRARY, 7) }
)

@Composable
internal fun Expedition.NativeTools(initialQuery: String? = null) {
    val embedded = initialQuery != null
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val interests = remember { context.getSharedPreferences("personal_profile", 0).getStringSet("interests", emptySet()).orEmpty() }
    val all = shortcuts()
    val categories = listOf("All") + all.map { it.group }.distinct()
    if (!embedded) Banner("All Lexora tools", "The workshop", R.drawable.explore_workshop)
    Column(if (embedded) Modifier else Modifier.padding(horizontal = 16.dp)) {
        if (!embedded) {
            Find("Find a tool…", query) { query = it }
            Choices(categories, selected) { selected = it }
        }
        val term = (initialQuery ?: query).trim()
        val matches = all.filter {
            (selected == 0 || categories[selected] == it.group) &&
                "${it.group} ${it.title} ${it.subtitle}".contains(term, true)
        }
        if (!embedded && matches.isEmpty()) Caption("No tools match these filters.")
        val groups = matches.groupBy { if (embedded) "Lexora tools" else it.group }
        groups.keys.sortedByDescending { it in interests || (it == "Translation" && "Communication" in interests) }.forEach { name ->
            Section(name)
            ListPanel {
                groups.getValue(name).forEachIndexed { n, tool ->
                    if (n > 0) RuleLine()
                    Option(tool.title, tool.subtitle, onTap = tool.visit)
                }
            }
        }
    }
}
