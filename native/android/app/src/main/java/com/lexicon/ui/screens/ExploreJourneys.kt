package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.lexicon.R
import com.lexicon.data.*

internal fun Expedition.finishedWalk(i: Int) = catalog.trails[i].id in read &&
    catalog.detours.slice(i * 2..i * 2 + 1).any { it.id in read }

internal fun Expedition.canOpen(id: String) = when (id) {
    "bonus1", "bonus2" -> "editions0" in editions
    else -> true
}

@Composable
internal fun Expedition.Unavailable() {
    Banner("This path has changed", "Explore", R.drawable.explore_valley)
    Action("Return to Explore") { vm.setActiveTab(TabKey.EXPLORE) }
}

@Composable
internal fun Expedition.Trails() {
    Banner("Word trails", "Choose a path", R.drawable.explore_valley)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Section("Three walks")
        catalog.walks.forEachIndexed { i, walk ->
            val status = when {
                finishedWalk(i) -> "Journey complete"
                catalog.trails[i].id in read -> "Choose a turning"
                else -> catalog.trails[i].sub
            }
            EntryRow(walk.copy(sub = status), true)
        }
        Section("Along the way", "words")
        catalog.words.take(3).forEach { EntryRow(it, true) }
        EntryRow(catalog.places.first())
    }
}

@Composable
internal fun Expedition.Walk(i: Int) {
    val walk = catalog.walks[i]
    val story = catalog.trails[i]
    val forks = catalog.detours.slice(i * 2..i * 2 + 1)
    val words = catalog.trailWords[i].map { catalog.words[it] }
    Banner(walk.title, walk.sub, walk.art)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Prose(walk.body, 17, Modifier.padding(top = 12.dp))
        Action(if (story.id in read) "Read the tale again" else "Read the opening tale") { open(story.id) }
        Section("A fork in the road")
        Cells(forks.map { it.copy(sub = if (it.id in read) "Read" else "Short tale") })
        if (finishedWalk(i)) {
            Caption(if (forks.all { it.id in read }) "You’ve read both endings." else "Journey complete. Another ending awaits on the other path.")
        }
        Section("Trail words", "words")
        words.forEach { EntryRow(it, true) }
        Action("Practise ${words.size} words") { practise(words) }
        Section("From this walk")
        EntryRow(catalog.curios[listOf(4, 3, 2)[i]])
        EntryRow(catalog.stories[listOf(6, 3, 4)[i]])
        Action("Write a field note") { open("note/" + walk.id) }
        ButtonText("All word trails") { open("tools6") }
    }
}

@Composable
internal fun Expedition.Archive() {
    Banner("Original sources", "Behind the curiosities", R.drawable.explore_library)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Section("From the archives")
        catalog.curios.forEachIndexed { i, item ->
            Column(Modifier.padding(bottom = 12.dp).fillMaxWidth().panel().padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Painting(item.art, Modifier.size(68.dp))
                    Column(Modifier.padding(start = 12.dp)) {
                        Title(catalog.sourceTitles[i], 17)
                        Caption(catalog.sourceLibraries[i])
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ButtonText("Read the story") { open(item.id) }
                    SourceLink(item, "Open source")
                }
            }
        }
    }
}

@Composable
internal fun Expedition.SourceLink(item: DiscoveryEntry, label: String) {
    val uri = LocalUriHandler.current
    ButtonText(label) {
        runCatching { uri.openUri(item.source) }.onFailure {
            android.widget.Toast.makeText(context, "A browser is needed to open the source.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
internal fun Expedition.EditionShelf() {
    Banner("My editions", "The Lantern Shop", R.drawable.explore_lanterns)
    Column(Modifier.padding(horizontal = 16.dp)) {
        val owned = catalog.editions.filter { it.id in editions }
        Section("In your library")
        if (owned.isEmpty()) Prose("Try a sample in the Lantern Shop. Once added, an edition stays here even if you remove its bookmark.")
        owned.forEach { EntryRow(it, true) }
        Action("Visit the Lantern Shop") { open("shop") }
    }
}

@Composable
internal fun Expedition.History() {
    Banner("History", "Your journey", R.drawable.explore_s8)
    var confirm by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        if (state.privateFocus || !state.activityEnabled || !state.recordsViewedHistory) {
            Caption("Activity recording is paused.", Modifier.padding(top = 14.dp))
        }
        Find("Search your visits…", query) { query = it }
        Choices(listOf("All", "Reading", "Words", "Tools"), selected) { selected = it }
        val visits = history.mapNotNull { catalog.entries[it] }.matching(query).filter {
            when (selected) {
                1 -> it in catalog.reading || it in catalog.walks || it in catalog.stories
                2 -> it in catalog.words || it in catalog.phrases || it in catalog.roots || it in catalog.expressions
                3 -> it in catalog.tools || it in catalog.decks || it in catalog.places || it in catalog.locales
                else -> true
            }
        }
        if (confirm) {
            Prose("Clear all Explore visits? Saved items, drafts and reading progress will stay.")
            Action("Clear Explore history") {
                history = emptyList()
                prefs.edit().remove("history").apply()
                confirm = false
            }
            ButtonText("Cancel") { confirm = false }
        } else {
            if (history.isNotEmpty()) ButtonText("Clear Explore history") { confirm = true }
            if (visits.isEmpty()) Caption(if (history.isEmpty()) "Your discoveries will appear here." else "No visits match these filters.")
            visits.forEach { EntryRow(it, true) }
        }
        Action("All app activity") { native(ChildKind.HISTORY, 1) }
    }
}
