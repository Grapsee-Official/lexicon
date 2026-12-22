package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.*
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.theme.*

@Composable
internal fun Expedition.EntryRow(item: DiscoveryEntry, bookmark: Boolean = false) {
    val mini = item in catalog.tools || item in catalog.words || item in catalog.roots
    Row(Modifier.padding(bottom = 7.dp).fillMaxWidth().panel { open(item.id) }.padding(9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        val width = if (mini || item in catalog.curios) 46.dp else 86.dp
        Painting(item.art, Modifier.width(width).height(if (mini) 46.dp else 56.dp).clip(round), mini)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Title(item.title, 16)
            Caption(if (item.id in read) "Read · ${item.sub}" else item.sub, Modifier.padding(top = 3.dp))
        }
        if (bookmark) Bookmark(item)
        else Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp), tint = green)
    }
}

@Composable
internal fun Expedition.Option(title: String, sub: String = "", number: String = "", onTap: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onTap).heightIn(min = 55.dp).padding(14.dp, 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (number.isNotEmpty()) {
            Title(number, 15, Modifier.padding(end = 14.dp), color = green)
        }
        Column(Modifier.weight(1f)) {
            Title(title, 16)
            if (sub.isNotBlank()) Caption(sub, Modifier.padding(top = 3.dp))
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = green)
    }
}

@Composable
internal fun Expedition.ListPanel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().panel(), content = content)
}

@Composable
internal fun Expedition.RuleLine() {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(line))
}

internal fun List<DiscoveryEntry>.matching(query: String) = filter {
    query.isBlank() || "${it.title} ${it.sub} ${it.body}".contains(query.trim(), ignoreCase = true)
}

@Composable
internal fun Expedition.Directory() {
    val tools = catalog.tools
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val library = key == "tools4"
    val grid = key == "tools" || key == "more"
    val title = when (key) {
        "tools" -> "Explore tools"
        "more" -> "More to explore"
        "stories" -> "Story collections"
        "curios" -> "Curiosities"
        "words" -> "Words for the road"
        "saved" -> "Saved from Explore"
        "search" -> "Search Explore"
        else -> "Reading Library"
    }
    val (art, eyebrow) = when (key) {
        "tools" -> R.drawable.explore_workshop to "The workshop"
        "more" -> R.drawable.explore_journal to "Beyond the bridge"
        "curios" -> R.drawable.explore_s2 to "From the archives"
        "words" -> R.drawable.explore_bridge to "The traveller’s lexicon"
        "saved", "tools4" -> R.drawable.explore_library to "Your bookshelf"
        else -> R.drawable.explore_valley to "Across the valley"
    }
    Banner(title, eyebrow, art)
    Column(Modifier.padding(horizontal = 16.dp)) {
        if (library) {
            val unfinished = history.firstOrNull { id ->
                canOpen(id) && id !in read && catalog.entries[id] in catalog.reading
            }
            if (unfinished != null && query.isBlank() && filter == 0) {
                Section("Continue reading")
                EntryRow(catalog.entries.getValue(unfinished), true)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ButtonText("My editions") { open("owned") }
                ButtonText("Field notes") { open("notebook") }
            }
        }
        if (key == "curios") ButtonText("Books and original sources") { open("sources") }
        if (key == "saved") ButtonText("My editions") { open("owned") }
        Find(if (grid) "Find a tool…" else if (key == "search") "Words, tales, tools and more…" else "Search ${title.lowercase()}…", query) {
            query = it
            if (key == "search" && it.isBlank()) filter = 0
        }
        val labels = when (key) {
            "tools" -> listOf("All", "Language", "Stories", "Practice")
            "more" -> listOf("All", "Read & write", "Your journey")
            "stories", "words" -> listOf("All", "Saved")
            "curios", "tools4" -> listOf("All", "Saved", "Read", "Unread")
            "search" -> if (query.isNotBlank()) listOf("All", "Reading", "Words", "Tools") else emptyList()
            "saved" -> listOf("All", "Words", "Reading", "Tools", "Editions")
            else -> emptyList()
        }
        if (labels.isNotEmpty()) Choices(labels, filter) { filter = it }
        val reading = catalog.reading.filter { canOpen(it.id) }
        val texts = reading + catalog.stories + catalog.walks
        val vocabulary = catalog.words + catalog.expressions + catalog.roots + catalog.phrases
        val features = tools + catalog.locales + catalog.decks + catalog.places
        val items = when (key) {
            "tools" -> when (filter) {
                1 -> tools.take(3)
                2 -> tools.slice(4..6)
                3 -> listOf(tools[3], tools[7], tools[8])
                else -> tools
            }
            "more" -> when (filter) {
                1 -> tools.slice(4..6)
                2 -> tools.drop(7)
                else -> tools.drop(4)
            }
            "search" -> if (query.isBlank()) {
                Section(if (history.isEmpty()) "Suggested reading" else "Recently visited")
                history.filter { canOpen(it) }.take(5).mapNotNull { catalog.entries[it] }.ifEmpty { reading.take(4) }
            } else {
                Section("Search results")
                when (filter) {
                    1 -> texts
                    2 -> vocabulary
                    3 -> features
                    else -> catalog.entries.values.filter { canOpen(it.id) }
                }.sortedBy { if (it.title.startsWith(query.trim(), true)) 0 else 1 }
            }
            "saved" -> saved.mapNotNull { catalog.entries[it] }.filter {
                when (filter) {
                    1 -> it in vocabulary
                    2 -> it in texts
                    3 -> it in features
                    4 -> it in catalog.editions || it == catalog.shop
                    else -> true
                }
            }
            else -> when (key) {
                "stories" -> catalog.stories
                "curios" -> catalog.curios
                "words" -> catalog.words
                else -> reading
            }.filter {
                when (filter) {
                    1 -> it.id in saved
                    2 -> it.id in read
                    3 -> it.id !in read
                    else -> true
                }
            }
        }.matching(query)
        val showNative = query.isNotBlank() && (key == "search" && filter in listOf(0, 3) || key == "tools" && filter == 0)
        val alsoNative = showNative && shortcuts().any { "${it.group} ${it.title} ${it.subtitle}".contains(query.trim(), true) }
        if (items.isEmpty() && !alsoNative) Caption(when {
            query.isNotBlank() -> "No matches here. Try another word."
            key == "saved" || filter == 1 -> "Tap a bookmark to keep a discovery here."
            filter == 3 -> "You’ve read everything on this shelf."
            else -> "Mark a story as read to find it here."
        }, Modifier.padding(vertical = 20.dp), 15)
        else if (grid || key == "stories" || key == "curios") Cells(items, grid)
        else {
            var limit by rememberSaveable(query, filter) { mutableIntStateOf(12) }
            items.take(limit).forEach { EntryRow(it, true) }
            if (items.size > limit) Action("Show more · ${items.size - limit} left") { limit += 12 }
        }
        if (alsoNative) NativeTools(query)
        if (key == "words" && items.isNotEmpty()) Action("Practise these words") { practise(items) }
        if (library) Action("Books & manuscripts") { native(ChildKind.READING_LIBRARY) }
        if (grid) {
            Action("All Lexora tools") { open("allTools") }
            if (query.isBlank() && filter == 0) {
                Section("Your journey")
                catalog.places.forEach { EntryRow(it) }
                EntryRow(catalog.shop)
            }
        }
        if (key == "search" && query.isNotBlank()) Action("Look up in Dictionary") { vm.submitSearch(query, true) }
    }
}

@Composable
internal fun Expedition.Collection(i: Int) {
    val collection = catalog.stories[i]
    Banner(collection.title, collection.sub, collection.art)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Section("Tales from here")
        ListPanel {
            listOf(catalog.readings[i], catalog.companion[i]).forEachIndexed { n, story ->
                if (n > 0) RuleLine()
                Option(story.title, if (story.id in read) "Read" else "Short story", "0${n + 1}") { open(story.id) }
            }
        }
        Section("A word to take along")
        EntryRow(catalog.words[listOf(1, 2, 3, 6, 0, 7, 4, 5, 8)[i]])
        Section("Further afield")
        Cells(listOf(catalog.stories[(i + 1) % catalog.stories.size], catalog.stories[(i + 2) % catalog.stories.size]))
    }
}

@Composable
internal fun Expedition.Speak(text: String, language: String = "English") {
    IconButton(onClick = { vm.pronounce(text, language) }) {
        Icon(Icons.AutoMirrored.Outlined.VolumeUp, "Listen to ${text.take(28)}", tint = green)
    }
}

@Composable
internal fun Expedition.Prose(text: String, size: Int = 17, mod: Modifier = Modifier) {
    Text(text, mod, fontSize = size.sp, lineHeight = (size * 1.52f).sp, color = ink, fontFamily = LongFontFamily)
}

@Composable
internal fun Expedition.Word(i: Int) {
    val item = catalog.words[i]
    val example = catalog.examples[i]
    val scene = listOf(0, 3, 8, 2, 6, 1, 7, 5, 4)[i]
    Banner(item.title, item.sub, catalog.stories[scene].art)
    Column(Modifier.padding(16.dp)) {
        Column(Modifier.fillMaxWidth().panel().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Title(item.body, 19, Modifier.weight(1f))
                Speak(item.title)
            }
            Prose(example[0], 16, Modifier.padding(vertical = 10.dp).fillMaxWidth().background(wash, round).padding(14.dp))
            listOf("Related words", "In use").forEachIndexed { j, label ->
                Caption(label, Modifier.padding(vertical = 4.dp))
                Title(example[j + 1], 16)
            }
        }
        val group = List(3) { catalog.words[(i + it) % catalog.words.size] }
        Action("Practise three words") { practise(group) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ButtonText("Dictionary") { vm.submitSearch(item.title, true) }
            NoteLink(item)
        }
        Section("Keep exploring", "words")
        group.drop(1).forEach { EntryRow(it, true) }
    }
}

@Composable
internal fun Expedition.Expression(item: DiscoveryEntry) {
    Banner(item.title, "${item.sub} · Idiom", item.art)
    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Title(item.body.substringBefore('|'), 20, Modifier.weight(1f))
            Speak(item.title)
        }
        Prose(item.body.substringAfter('|'), mod = Modifier.fillMaxWidth().background(wash, round).padding(15.dp))
        NoteLink(item)
        Section("More expressions", "tools2")
        catalog.expressions.filter { it != item }.take(3).forEach { EntryRow(it, true) }
    }
}

@Composable
internal fun Expedition.Reader(item: DiscoveryEntry) {
    val trail = catalog.trails.indexOf(item)
    val deck = catalog.trailWords.getOrNull(trail).orEmpty().map { catalog.words[it] }
    val curiosity = catalog.curios.indexOf(item)
    if (curiosity >= 0) {
        Painting(item.art, Modifier.padding(16.dp).fillMaxWidth().aspectRatio(1f).clip(round))
        Column(Modifier.padding(horizontal = 18.dp)) { Overline(item.sub); Title(item.title, 30) }
    } else Banner(item.title, item.sub, item.art)
    Column(Modifier.padding(horizontal = 19.dp)) {
        var size by rememberSaveable { mutableIntStateOf(prefs.getInt("readerSize", 18)) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Prose("Aa · $size", 16, Modifier.clickable {
                size = if (size >= 24) 16 else size + 2
                prefs.edit().putInt("readerSize", size).apply()
            }.padding(vertical = 14.dp))
            Painting(R.drawable.explore_leaf, Modifier.size(37.dp, 22.dp), true)
            Speak(item.body)
        }
        val story = buildAnnotatedString {
            append(item.body)
            addStyle(SpanStyle(fontSize = (size * 1.6f).sp, color = green), 0, 1)
            for (word in deck) {
                Regex("\\b${Regex.escape(word.title)}\\b", RegexOption.IGNORE_CASE).findAll(item.body).forEach { match ->
                    val start = match.range.first
                    val end = match.range.last + 1
                    addStringAnnotation("word", word.id, start, end)
                    addStyle(SpanStyle(color = green, textDecoration = TextDecoration.Underline), start, end)
                }
            }
        }
        @Suppress("DEPRECATION")
        ClickableText(story, style = TextStyle(color = ink, fontSize = size.sp, lineHeight = (size * 1.52f).sp,
            fontFamily = LongFontFamily)) { offset ->
            story.getStringAnnotations("word", offset, offset).firstOrNull()?.let { open(it.item) }
        }
        if (item.source.startsWith("https://")) SourceLink(item, "Read the original source")
        NoteLink(item)
        val finished = item.id in read
        Action(if (finished) "Mark as unread" else "Mark as read") {
            read = store("read", if (finished) read - item.id else read + item.id)
        }
        if (deck.isNotEmpty()) {
            Section("Choose a turning")
            Cells(catalog.detours.slice(trail * 2..trail * 2 + 1))
            Section("Words on this trail")
            deck.forEach { EntryRow(it, true) }
            Action("Review the trail") { practise(deck) }
        }
        val turning = catalog.detours.indexOf(item)
        if (turning >= 0) {
            Section("The other path")
            EntryRow(catalog.detours[turning xor 1])
            Action("Return to the trail guide") { returnTo(catalog.walks[turning / 2].id) }
        } else {
            Section("Read next")
            EntryRow(when (item) {
                in catalog.readings -> catalog.companion[catalog.readings.indexOf(item)]
                in catalog.companion -> catalog.stories[(catalog.companion.indexOf(item) + 1) % catalog.stories.size]
                in catalog.curios -> catalog.curios[(curiosity + 1) % catalog.curios.size]
                in catalog.trails -> catalog.trails[(trail + 1) % catalog.trails.size]
                in catalog.bonus -> catalog.bonus.getOrNull(catalog.bonus.indexOf(item) + 1)?.takeIf { canOpen(it.id) } ?: catalog.editions.first()
                else -> catalog.stories.first()
            })
        }
    }
}

@Composable
private fun Expedition.NoteLink(item: DiscoveryEntry) {
    val savedNote = prefs.getString("note/" + item.id, "").orEmpty().isNotBlank()
    ButtonText(if (savedNote) "View field note" else "Add field note") { open("note/" + item.id) }
}
