package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.R
import com.lexicon.data.WordEntry
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.theme.LongFontFamily

private val chapterArt = listOf(R.drawable.explore_s0, R.drawable.explore_bridge, R.drawable.explore_library,
    R.drawable.explore_s5, R.drawable.explore_s6, R.drawable.explore_s8)

private val GuildRecord.headline get() = when {
    registrationPending -> "Resume registration"
    !member -> "Adventurers’ Guild"
    finished -> "The last chronicle"
    pending -> "A choice at ${AlderRoad.provinces[region].place}"
    else -> next?.title.orEmpty()
}

@Composable
internal fun Expedition.GuildEntrance() {
    val ledger = remember { GuildLedger.get(context) }
    val record by ledger.record.collectAsStateWithLifecycle()
    LaunchedEffect(record?.needsInvitation) {
        if (record?.needsInvitation == true && vm.uiState.value.pageId == state.pageId) open("guild")
    }
    val r = record
    Column(Modifier.padding(bottom = 13.dp).fillMaxWidth().panel()) {
        Row(Modifier.fillMaxWidth().clickable { open(if (r?.member == true || r?.registrationPending == true) "guild/continue" else "guild") }
            .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Painting(R.drawable.explore_o6, Modifier.size(68.dp).featherWatercolor(.1f,.1f,.1f,.1f), true)
            Column(Modifier.weight(1f).padding(horizontal = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (r?.member == true) Caption("ALDERWICK GUILD   ·   ${r.day} / ${AlderRoad.chapters.size}", size = 10, color = green)
                Title(r?.headline ?: "Adventurers’ Guild", 18)
                Caption(when {
                    r == null -> "Open the notice board"
                    r.registrationPending -> if (r.trials.length == 4) "Review the charter" else "Assessment  ·  ${r.trials.length} of 4 answered"
                    !r.member -> "Join the guild or travel solo"
                    r.finished -> "Read your ending"
                    r.pending -> "Decide how the story continues"
                    else -> "${AlderRoad.provinces[r.region].place}  ·  Continue reading"
                })
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = green)
        }
        RuleLine()
        CompositionLocalProvider(LocalContentColor provides green) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Shortcut(Icons.Outlined.Castle, "Board") { open("guild") }
                DividerTick()
                Shortcut(Icons.Outlined.Map, "Map") { open("guild/map") }
                DividerTick()
                Shortcut(Icons.AutoMirrored.Outlined.MenuBook, "Journal") { open("guild/journal") }
            }
        }
    }
}

@Composable
private fun DividerTick() {
    Box(Modifier.width(1.dp).height(16.dp).background(LocalContentColor.current.copy(alpha = .14f)))
}

@Composable
private fun RowScope.Shortcut(icon: ImageVector, label: String, tap: () -> Unit) {
    val color = LocalContentColor.current
    Row(Modifier.weight(1f).clickable(role = Role.Button, onClick = tap).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = color)
        Text(label, Modifier.padding(start = 6.dp), color = color, fontFamily = LongFontFamily, fontSize = 14.sp)
    }
}

@Composable
internal fun Expedition.BoardHeading(r: GuildRecord, replay: () -> Unit) {
    val area = AlderRoad.provinces[r.region]
    Column(Modifier.fillMaxWidth().panel()) {
        Box(Modifier.fillMaxWidth()) {
            val scene = Modifier.align(Alignment.CenterEnd).fillMaxWidth(.85f)
                .aspectRatio(1.54f).featherWatercolor(0f,.32f,.43f)
            if (r.region == 0) {
                Image(painterResource(R.drawable.guild_road), null, scene,
                    alignment = BiasAlignment(0f, -.54f), contentScale = ContentScale.Crop)
            } else Painting(chapterArt[r.region], scene)
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                .19f to card, .42f to card.copy(alpha = .87f), .69f to card.copy(alpha = 0f))))
            Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(.58f).padding(start = 15.dp, top = 14.dp, bottom = 14.dp)) {
                Overline(if (r.member) "Region ${r.region + 1}" else "Alderwick")
                Title("The notice\nboard", 29, Modifier.padding(top = 6.dp), color = green)
            }
            IconButton(onClick = replay, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)) {
                Icon(Icons.Outlined.PlayArrow, "Replay the south road",
                    Modifier.size(36.dp).background(card.copy(alpha = .94f), CircleShape).padding(6.dp), tint = green)
            }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (r.member) {
                Title(area.name, 21)
                Caption("${area.place}   ·   ${r.day} of ${AlderRoad.chapters.size} dispatches", size = 13)
                LinearProgressIndicator(progress = { r.day.toFloat() / AlderRoad.chapters.size },
                    modifier = Modifier.fillMaxWidth(), color = green, trackColor = wash)
            } else {
                Title(AlderRoad.saga, 20)
                Caption("Thirty letters have come back to Alderwick. The town on every envelope has vanished from the map.", size = 14, color = ink)
                Caption("Join Nell’s expedition, or try a solo adventure below.")
            }
        }
    }
}

@Composable
internal fun Expedition.RankMeter(r: GuildRecord) {
    Column(Modifier.fillMaxWidth().panel().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Title(r.badge, 19, color = green)
        Caption(r.nextThreshold?.let { "${r.points} points   ·   ${it - r.points} to rank ${AlderRoad.letters[r.rank + 1]}" }
            ?: "${r.points} points   ·   Highest rank", size = 13)
        LinearProgressIndicator(progress = { r.rankFraction }, modifier = Modifier.fillMaxWidth(), color = green, trackColor = wash)
    }
}

@Composable
internal fun Expedition.SoloList(r: GuildRecord, select: (Int) -> Unit) {
    val pictures = listOf(R.drawable.explore_c3, R.drawable.explore_s4, R.drawable.explore_s3)
    val clues = listOf("A recipe in the baker’s hand", "Oren’s ferry crossing", "Four notes in the woods")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Title("Solo adventures", 22, Modifier.weight(1f))
        Caption("${AlderRoad.solo.count { it.id in r.completed }} / ${AlderRoad.solo.size}", color = green)
    }
    ListPanel {
        AlderRoad.solo.forEachIndexed { i, m ->
            if (i > 0) RuleLine()
            Row(Modifier.fillMaxWidth().clickable { select(i) }.padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Painting(pictures[i], Modifier.width(89.dp).aspectRatio(1.4f).featherWatercolor(.1f,.1f,0f,.32f))
                Column(Modifier.weight(1f).padding(9.dp)) {
                    Title(m.title, 16)
                    Caption(if (m.id in r.completed) "Read journal entry" else clues[i])
                }
                Icon(if (m.id in r.completed) Icons.Outlined.CheckCircle else Icons.Outlined.ChevronRight,
                    null, Modifier.size(19.dp), tint = green)
            }
        }
    }
}

@Composable
internal fun Expedition.FieldJournal(r: GuildRecord, select: (Dispatch) -> Unit, board: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(JournalFilter.ALL) }
    Box(Modifier.fillMaxWidth()) {
        Painting(R.drawable.explore_journal, Modifier.fillMaxWidth().aspectRatio(2.265f)
            .featherWatercolor(.12f,.2f,.55f,.06f))
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            .12f to paper, .35f to paper.copy(alpha = .85f), .7f to paper.copy(alpha = 0f))))
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(.57f)) {
            Overline("Alder valley")
            Title("Field journal", 28, Modifier.padding(top = 6.dp), color = green)
        }
    }
    if (r.completed.isEmpty()) {
        Title("The first page is yours", 21)
        Caption("Finish a solo adventure or deliver a guild letter to keep the passage, your answer and a note here.", size = 15)
        GuildButton("Find an adventure", true, tap = board)
        return
    }
    Column {
        Find("Search passages and notes…", query) { query = it }
        Choices(JournalFilter.entries.map { it.label }, filter.ordinal) { filter = JournalFilter.entries[it] }
    }
    val entries = r.entries(query, filter)
    if (entries.isEmpty()) {
        Caption(if (filter == JournalFilter.NOTES && r.notes.isEmpty()) "Open a discovery to add a personal note." else "No matching discoveries.", size = 15)
        ButtonText("Show all entries") { query = ""; filter = JournalFilter.ALL }
    } else {
        Caption(if (entries.size == 1) "1 discovery" else "${entries.size} discoveries", color = green)
        ListPanel {
            entries.forEachIndexed { i, m ->
                if (i > 0) RuleLine()
                val place = m.regionIndex?.let { AlderRoad.provinces[it].place } ?: "Solo adventure"
                Option(m.title, place + if (m.id in r.notes) "  ·  Personal note" else "") { select(m) }
            }
        }
    }
}

@Composable
internal fun Expedition.FieldEntry(
    r: GuildRecord, m: Dispatch, note: String, committed: Boolean, change: (String) -> Unit, save: () -> Unit
) {
    val region = m.regionIndex
    Overline(region?.let { AlderRoad.provinces[it].place } ?: "Solo adventure")
    Title(m.title, 27)
    Text(m.passage, fontFamily = LongFontFamily, fontSize = 19.sp, lineHeight = 28.sp, color = ink)
    RuleLine()
    Title(m.prompt, 18)
    Caption(m.answer, size = 16, color = green)
    Caption(m.discovery, size = 15, color = ink)
    if (region != null && region < r.decisions.length && AlderRoad.chapters[region * 5 + 4].id == m.id) {
        val area = AlderRoad.provinces[region]
        Title(if (r.decisions[region] == '1') area.publicChoice else area.privateChoice, 18)
        Caption(r.consequence(region), size = 15)
    }
    m.fieldWord?.let { WordSlip(it) }
    val focus = LocalFocusManager.current
    OutlinedTextField(note, { if (it.length <= NOTE_LIMIT) change(it) }, Modifier.fillMaxWidth(),
        minLines = 3, maxLines = 7, shape = round, label = { Text("Personal note") },
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = ink, unfocusedTextColor = ink,
            focusedLabelColor = green, unfocusedLabelColor = muted, focusedBorderColor = green, unfocusedBorderColor = line))
    Caption("On this device   ·   ${note.length} / $NOTE_LIMIT")
    if (note.trim() != r.notes[m.id].orEmpty()) {
        GuildButton(if (note.isBlank()) "Remove note" else "Save note", true) {
            focus.clearFocus()
            save()
        }
    } else if (note.isNotBlank() && committed) Caption("✓  Saved in your journal", color = green)
}

@Composable
internal fun Expedition.WordSlip(word: WordEntry) {
    Row(Modifier.fillMaxWidth().panel { vm.openWord(word) }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Title(word.word, 20, color = green)
            Caption(word.definitions.first(), size = 14, color = ink)
            Caption("Open dictionary  →", color = green)
        }
        Painting(R.drawable.explore_o4, Modifier.size(58.dp).featherWatercolor(.1f,.1f,.1f,.1f), true)
    }
}
