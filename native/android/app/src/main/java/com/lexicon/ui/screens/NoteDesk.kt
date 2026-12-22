package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.*
import com.lexicon.data.*
import com.lexicon.ui.theme.LongFontFamily

internal fun decorateSelection(
    value: TextFieldValue,
    prefix: String,
    suffix: String,
): TextFieldValue {
    val a = value.selection.min
    val b = value.selection.max
    val selected = value.text.substring(a, b)
    val text = value.text.replaceRange(a, b, prefix + selected + suffix)
    return TextFieldValue(
        text,
        TextRange(if (a == b) a + prefix.length else b + prefix.length + suffix.length),
    )
}

// Keep formatting portable in the same plain-text notebook backups.
private val styles =
    listOf(
        Regex("""\*\*([^*\n]+)\*\*""") to SpanStyle(fontWeight = FontWeight.Bold),
        Regex("""(?<!\*)\*([^*\n]+)\*(?!\*)""") to SpanStyle(fontStyle = FontStyle.Italic),
        Regex("""<u>([^\n]+?)</u>""") to SpanStyle(textDecoration = TextDecoration.Underline),
    )
private val notebookStyle = VisualTransformation { raw ->
    val marked = buildAnnotatedString {
        append(raw)
        styles.forEach { (regex, style) ->
            regex.findAll(raw.text).forEach { m ->
                addStyle(style, m.range.first, m.range.last + 1)
            }
        }
    }
    TransformedText(marked, OffsetMapping.Identity)
}

@Composable
internal fun Folio.NoteDesk(page: ChildPage) {
    val fresh = page.kind == ChildKind.NEW_NOTE
    val fromWord = fresh && page.index == 1
    val store = LocalContext.current.getSharedPreferences("personal_shelves", 0)
    var shelves by remember { mutableStateOf(readShelves(store)) }
    var id by rememberSaveable { mutableStateOf(if (fresh) "" else page.key) }
    val note = s.notes.find { it.id == id }
    if (id.isNotBlank() && note == null) {
        Label("This note is unavailable.", 27, mod = Modifier.padding(u * 32))
        Pill("Back") { vm.navigateBack() }
        return
    }
    val category =
        note?.category ?: NoteCategory.entries.find { it.name == page.key } ?: NoteCategory.PERSONAL
    var title by rememberSaveable {
        mutableStateOf(note?.title ?: if (fromWord) s.detailWord.word else "")
    }
    var body by
        rememberSaveable(stateSaver = TextFieldValue.Saver) {
            mutableStateOf(
                TextFieldValue(
                    note?.body ?: if (fromWord) s.detailWord.definitions.joinToString("\n") else ""
                )
            )
        }
    var links by rememberSaveable {
        mutableStateOf(
            ArrayList(note?.linkedWordIds ?: if (fromWord) listOf(s.detailWord.id) else emptyList())
        )
    }
    var status by rememberSaveable { mutableStateOf("") }
    var panel by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var scope by rememberSaveable { mutableStateOf(page.sourceCode.orEmpty()) }
    val focus = LocalFocusManager.current
    fun toggleShelf(shelf: PersonalShelf): Boolean {
        val next =
            shelves.map {
                if (it.id != shelf.id) it
                else it.copy(notes = if (id in it.notes) it.notes - id else it.notes + id)
            }
        if (!writeShelves(store, next)) {
            status = "Couldn’t update collection"
            return false
        }
        shelves = next
        return true
    }
    fun save(force: Boolean = false): Boolean {
        if (id.isBlank()) {
            if (!force && title.isBlank() && body.text.isBlank() && links.isEmpty()) return true
            id = vm.addNote(category, title, body.text, links).id
        }
        vm.updateNotebook(id, title, body.text, links)
        val target = shelves.find { it.id == scope }
        if (target != null && id !in target.notes && !toggleShelf(target)) return false
        scope = ""
        status = "Saved just now"
        return true
    }
    fun done() {
        focus.clearFocus()
        if (save()) vm.navigateBack()
    }
    fun edit(next: TextFieldValue) {
        if (next.text.length > maxOf(32000, body.text.length)) {
            status = "Text limit reached"
            return
        }
        val changed = body.text != next.text
        body = next
        if (changed) save()
    }
    fun applyStyle(before: String, after: String = "") {
        edit(decorateSelection(body, before, after))
    }
    val clipboard = LocalClipboardManager.current
    PersonalHeader("Note Editor", "Keep your discoveries\nclose to your heart.", 426, done = ::done)
    Column(Modifier.padding(horizontal = u * 32)) {
        Box {
            Row(
                Modifier.fillMaxWidth()
                    .height(u * 74)
                    .shadow(u * 6, CircleShape)
                    .background(surface, CircleShape)
                    .clickable { menu = true }
                    .padding(horizontal = u * 31),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Symbol(Icons.Outlined.BookmarkBorder, null, 36)
                val kept = shelves.filter { id in it.notes || it.id == scope }
                Line(
                    kept.joinToString(", ") { it.title }.ifEmpty { "My Notes" },
                    27,
                    Modifier.weight(1f).padding(horizontal = u * 22),
                    green,
                )
                Symbol(Icons.Outlined.ExpandMore, "Choose collections", 37)
            }
            FolioMenu(
                menu,
                { menu = false },
                shelves.map { shelf ->
                    (if (id in shelf.notes || scope == shelf.id) "✓ " else "") + shelf.title to
                        {
                            if (id.isBlank()) {
                                scope = if (scope == shelf.id) "" else shelf.id
                            } else toggleShelf(shelf)
                            Unit
                        }
                } +
                    listOf(
                        "Create collection" to
                            {
                                vm.openChild(ChildPage(ChildKind.COLLECTION, index = 2))
                            },
                        "Manage collections" to
                            {
                                vm.openChild(ChildPage(ChildKind.COLLECTION, index = 1))
                            },
                    ),
            )
        }
        Gap(20)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Line(
                category.label + if (category == NoteCategory.WORD_NOTE) "" else " note",
                23,
                Modifier.frame(40, Color.Transparent)
                    .padding(horizontal = u * 29, vertical = u * 13),
                green,
            )
            Spacer(Modifier.weight(1f))
            if (status.isNotEmpty() || note != null) {
                Symbol(Icons.Outlined.Check, null, 30)
                Line(status.ifEmpty { "Saved" }, 22, Modifier.padding(start = u * 8), green)
            }
        }
        Gap(24)
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = u * 746)
                .frame(23, surface.copy(.44f))
                .padding(horizontal = u * 26)
        ) {
            Row(Modifier.height(u * 94), verticalAlignment = Alignment.CenterVertically) {
                Symbol(Icons.Outlined.Edit, null, 38)
                BasicTextField(
                    title,
                    {
                        title = it.take(maxOf(160, title.length))
                        save()
                    },
                    Modifier.weight(1f).padding(start = u * 19).semantics {
                        contentDescription = "Note title"
                    },
                    singleLine = true,
                    cursorBrush = SolidColor(green),
                    textStyle =
                        TextStyle(color = ink, fontFamily = LongFontFamily, fontSize = size(39)),
                    decorationBox = { field ->
                        Box {
                            if (title.isEmpty()) Line("Note title", 39, color = green)
                            field()
                        }
                    },
                )
            }
            Rule()
            Row(
                Modifier.fillMaxWidth().height(u * 70),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ButtonIcon(Icons.Outlined.FormatBold, "Bold") { applyStyle("**", "**") }
                ButtonIcon(Icons.Outlined.FormatItalic, "Italic") { applyStyle("*", "*") }
                ButtonIcon(Icons.Outlined.FormatUnderlined, "Underline") {
                    applyStyle("<u>", "</u>")
                }
                ButtonIcon(Icons.AutoMirrored.Outlined.FormatListBulleted, "List") {
                    applyStyle(if (body.selection.min == 0) "- " else "\n- ")
                }
                ButtonIcon(Icons.Outlined.FormatQuote, "Quote") { applyStyle("“", "”") }
                ButtonIcon(Icons.Outlined.Link, "Link and text tools") { panel = "Text tools" }
            }
            Rule()
            BasicTextField(
                body,
                ::edit,
                Modifier.fillMaxWidth()
                    .padding(vertical = u * 29)
                    .heightIn(min = u * 515)
                    .semantics { contentDescription = "Note body" },
                cursorBrush = SolidColor(green),
                textStyle =
                    TextStyle(
                        color = ink,
                        fontSize = size(31),
                        lineHeight = size(41),
                        fontFamily = LongFontFamily,
                    ),
                visualTransformation = notebookStyle,
                decorationBox = { field ->
                    Box {
                        if (body.text.isEmpty()) Label("Write your thoughts here…", 29, true, green)
                        field()
                    }
                },
            )
        }
        Gap(15)
        Title("Linked words", "+  Add") { panel = "Link word" }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(u * 10),
        ) {
            if (links.isEmpty())
                Line(
                    "Add a dictionary word to this note.",
                    22,
                    Modifier.padding(vertical = u * 10),
                    green,
                )
            links.forEach { key ->
                val word = vm.resolveWord(key)
                var open by remember(key) { mutableStateOf(false) }
                Box {
                    Pill(word?.word ?: "Unavailable") { open = true }
                    FolioMenu(
                        open,
                        { open = false },
                        buildList {
                            if (word != null) add("Open entry" to { vm.openWord(word) })
                            add(
                                "Unlink word" to
                                    {
                                        links = ArrayList(links - key)
                                        save()
                                        Unit
                                    }
                            )
                        },
                    )
                }
            }
        }
        Gap(24)
        Row(
            Modifier.fillMaxWidth()
                .height(u * 69)
                .frame(38, Color.Transparent)
                .clickable { if (save(true)) panel = "Attachments" }
                .padding(horizontal = u * 26),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Symbol(Icons.Outlined.AttachFile, null, 34)
            Line(
                if (note?.attachments.isNullOrEmpty()) "Add attachment"
                else "Attachments (${note?.attachments?.size})",
                24,
                Modifier.weight(1f).padding(start = u * 20),
                serif = false,
            )
            Symbol(Icons.AutoMirrored.Outlined.ArrowForward, null, 30)
        }
        Gap(16)
    }
    when (panel) {
        "Link word" ->
            ChooseWord(panel, links, { panel = "" }) {
                links = ArrayList(links + it.id)
                save()
            }
        "Attachments" -> Sheet(panel, { panel = "" }) { NotebookAttachments(vm, id, ink, green) }
        "Text tools" ->
            Sheet(panel, { panel = "" }) {
                var url by rememberSaveable { mutableStateOf("") }
                OutlinedTextField(
                    url,
                    { url = it.take(1024) },
                    label = { Text("Link address") },
                    singleLine = true,
                )
                if (url.isNotBlank())
                    Option("Insert link") {
                        applyStyle("[", "](" + url.trim() + ")")
                        panel = ""
                    }
                Option("Link a dictionary word") { panel = "Link word" }
                Option("Copy manuscript") {
                    clipboard.setText(AnnotatedString(title + "\n\n" + body.text))
                    panel = ""
                }
                val selected = body.text.substring(body.selection.min, body.selection.max)
                if (selected.isNotBlank() && selected.length <= 4096)
                    Option("Selected Text Companion") {
                        panel = ""
                        vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, selected, 5))
                    }
            }
    }
}
