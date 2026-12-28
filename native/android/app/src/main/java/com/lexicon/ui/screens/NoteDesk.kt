package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.lexicon.ui.theme.BodyFontFamily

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
    val shelves = rememberPersonalShelves(store)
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
        status = "Saved"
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
    PersonalHeader("Note Editor", "", done = ::done)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (night) surface else Color(0xFFFFF7E9))
            .border(1.dp, s.libraryLine, RoundedCornerShape(12.dp))) {
            Column(Modifier.padding(start = 15.dp, end = 15.dp, top = 14.dp, bottom = 10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(category.label, Modifier.weight(1f).padding(end = 8.dp), color = s.libraryAccent,
                        fontFamily = BodyFontFamily, fontSize = 13.sp, lineHeight = 19.sp)
                    val saveLabel = status.ifBlank { if (note == null) "" else "Saved" }
                    if (saveLabel.isNotBlank()) Text(saveLabel, color = s.libraryAccent, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(10.dp))
                BasicTextField(
                    title,
                    {
                        title = it.take(maxOf(160, title.length))
                        save()
                    },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
                        contentDescription = "Note title"
                    },
                    cursorBrush = SolidColor(s.libraryAccent),
                    textStyle = TextStyle(color = s.libraryInk, fontFamily = LongFontFamily,
                        fontSize = 28.sp, lineHeight = 34.sp),
                    decorationBox = { field ->
                        Box(Modifier.padding(vertical = 5.dp)) {
                            if (title.isEmpty()) Text("Note title", color = s.libraryAccent,
                                fontFamily = LongFontFamily, fontSize = 28.sp, lineHeight = 34.sp)
                            field()
                        }
                    },
                )
            }
            HorizontalDivider(color = s.libraryLine)
            BoxWithConstraints(Modifier.fillMaxWidth().background(s.libraryAccent.copy(alpha = .06f))) {
                val minimum = if (s.largeTargets) 56.dp else 48.dp
                val columns = if (maxWidth >= minimum * 6) 6 else 3
                val tools = listOf(
                    Triple(Icons.Outlined.FormatBold, "Bold") { applyStyle("**", "**") },
                    Triple(Icons.Outlined.FormatItalic, "Italic") { applyStyle("*", "*") },
                    Triple(Icons.Outlined.FormatUnderlined, "Underline") { applyStyle("<u>", "</u>") },
                    Triple(Icons.AutoMirrored.Outlined.FormatListBulleted, "List") {
                        applyStyle(if (body.selection.min == 0) "- " else "\n- ")
                    },
                    Triple(Icons.Outlined.FormatQuote, "Quote") { applyStyle("“", "”") },
                    Triple(Icons.Outlined.Link, "Link and text tools") { panel = "Text tools" },
                )
                Column {
                    tools.chunked(columns).forEachIndexed { index, row ->
                        if (index > 0) HorizontalDivider(color = s.libraryLine)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { (icon, label, action) -> ButtonIcon(icon, label, action) }
                        }
                    }
                }
            }
            HorizontalDivider(color = s.libraryLine)
            BasicTextField(
                body,
                ::edit,
                Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 15.dp)
                    .heightIn(min = 180.dp, max = 450.dp).semantics { contentDescription = "Note body" },
                cursorBrush = SolidColor(s.libraryAccent),
                textStyle = TextStyle(color = s.libraryInk, fontSize = 20.sp,
                    lineHeight = 29.sp, fontFamily = LongFontFamily),
                visualTransformation = notebookStyle,
                decorationBox = { field ->
                    Box {
                        if (body.text.isEmpty()) Text("Start writing…", color = s.libraryAccent,
                            fontFamily = LongFontFamily, fontSize = 20.sp, lineHeight = 29.sp)
                        field()
                    }
                },
            )
        }
        SettingsSection("References", s.libraryInk)
        Column {
            PreferenceRow(s, Icons.Outlined.Link, "Link a dictionary word", click = { panel = "Link word" })
            if (links.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    links.forEach { key ->
                        val word = vm.resolveWord(key)
                        var open by remember(key) { mutableStateOf(false) }
                        Box {
                            Chip(word?.word ?: "Unavailable word") { open = true }
                            FolioMenu(open, { open = false }, buildList {
                                if (word != null) add("Open entry" to { vm.openWord(word) })
                                add("Unlink word" to {
                                    links = ArrayList(links - key)
                                    save()
                                    Unit
                                })
                            })
                        }
                    }
                }
            }
            HorizontalDivider(color = s.libraryLine)
            val attachments = note?.attachments.orEmpty()
            PreferenceRow(s, Icons.Outlined.AttachFile,
                if (attachments.isEmpty()) "Add attachment" else "Attachments (${attachments.size})") {
                if (save(true)) panel = "Attachments"
            }
            HorizontalDivider(color = s.libraryLine)
            val kept = shelves.filter { id in it.notes || it.id == scope }
            PreferenceRow(s, Icons.Outlined.FolderOpen, "Collections",
                kept.joinToString(", ") { it.title }.ifEmpty { "My Notes" }) { panel = "Collections" }
        }
    }
    when (panel) {
        "Collections" -> Sheet(panel, { panel = "" }) {
            shelves.forEach { shelf ->
                val selected = id in shelf.notes || scope == shelf.id
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(shelf.title, Modifier.weight(1f), color = s.libraryInk)
                    Checkbox(selected, onCheckedChange = {
                        if (id.isBlank()) scope = if (selected) "" else shelf.id
                        else toggleShelf(shelf)
                    })
                }
            }
            Option("Create collection") {
                panel = ""
                vm.openChild(ChildPage(ChildKind.COLLECTION, index = 2))
            }
            Option("Manage collections") {
                panel = ""
                vm.openChild(ChildPage(ChildKind.COLLECTION, index = 1))
            }
        }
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

private val notebookTokens = Regex(styles.joinToString("|") { it.first.pattern })

// Render only the inline conventions produced by the notebook toolbar.
internal fun notebookReadingText(raw: String): AnnotatedString = buildAnnotatedString {
    val tokens = notebookTokens
    var start = 0
    tokens.findAll(raw).forEach { match ->
        append(raw.substring(start, match.range.first))
        val index = styles.indices.first { match.groups[it + 1] != null }
        withStyle(styles[index].second) { append(match.groupValues[index + 1]) }
        start = match.range.last + 1
    }
    append(raw.substring(start))
}

@Composable
internal fun Folio.NoteReading(note: NoteItem) {
    val clipboard = LocalClipboardManager.current
    var finding by rememberSaveable(note.id) { mutableStateOf(false) }
    var query by rememberSaveable(note.id) { mutableStateOf("") }
    var source by rememberSaveable(note.id) { mutableStateOf(false) }
    val text = remember(note.body, source) {
        if (source) AnnotatedString(note.body) else notebookReadingText(note.body)
    }
    val needle = if (finding) query.trim() else ""
    val lines = remember(text, needle, green) {
        if (needle.isBlank()) listOf(text) else buildList {
            var start = 0
            for (line in text.text.lineSequence()) {
                val first = text.text.indexOf(line, start)
                val end = first + line.length
                start = end
                if (!line.contains(needle, true)) continue
                add(buildAnnotatedString {
                    append(text.subSequence(first, end))
                    var pos = line.indexOf(needle, ignoreCase = true)
                    while (pos >= 0) {
                        addStyle(SpanStyle(background = green.copy(alpha = .25f), fontWeight = FontWeight.Bold),
                            pos, pos + needle.length)
                        pos = line.indexOf(needle, pos + needle.length, true)
                    }
                })
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ButtonIcon(Icons.Outlined.Edit, "Edit note") { vm.openChild(ChildPage(ChildKind.NOTE_EDITOR, note.id)) }
            ButtonIcon(if (note.bookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                if (note.bookmarked) "Remove bookmark" else "Bookmark note") { vm.toggleNoteBookmark(note.id) }
            if (note.body.isNotBlank()) {
                ButtonIcon(if (finding) Icons.Outlined.Close else Icons.Outlined.Search,
                    if (finding) "Close find" else "Find in note") { finding = !finding }
                ButtonIcon(Icons.Outlined.ContentCopy, "Copy note") { clipboard.setText(AnnotatedString(note.body)) }
                ButtonIcon(if (source) Icons.Outlined.MenuBook else Icons.Outlined.Code,
                    if (source) "Reading view" else "Show original text") { source = !source }
            }
        }
        Rule()
        if (!finding) Text(note.dateLabel, color = green, fontFamily = BodyFontFamily, fontSize = 14.sp)
        if (finding) PreferenceSearch("Search this note", query) { query = it.take(160) }
        if (needle.isNotBlank()) SettingsBody(when (lines.size) {
            0 -> "No matching lines"
            1 -> "1 matching line"
            else -> "${lines.size} matching lines"
        }, ink)
        if (text.isBlank()) SettingsBody("This note is empty.", ink)
        else if (lines.isNotEmpty()) androidx.compose.foundation.text.selection.SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                lines.forEach { line ->
                    Text(line, color = ink, fontFamily = if (source) BodyFontFamily else LongFontFamily,
                        fontSize = 18.sp, lineHeight = 28.sp)
                }
            }
        }
        Rule()
    }
}

private fun draftText(prompt: String, words: List<String>) =
    listOf(prompt.trim(), words.joinToString("\n") { "• $it" }).filter { it.isNotBlank() }.joinToString("\n\n")

internal fun VocabTemplate.draftText() = draftText(subtitle, sampleWords)

@Composable
internal fun Folio.TemplateDesk(template: VocabTemplate?) {
    var title by rememberSaveable(template?.id) { mutableStateOf(template?.title.orEmpty()) }
    var prompt by rememberSaveable(template?.id) { mutableStateOf(template?.subtitle.orEmpty()) }
    var samples by rememberSaveable(template?.id) { mutableStateOf(template?.sampleWords?.joinToString(", ").orEmpty()) }
    var category by rememberSaveable(template?.id) { mutableStateOf(template?.category ?: TemplateCategory.LEARNING) }
    var preview by rememberSaveable { mutableStateOf(false) }
    val words = remember(samples) { templateWords(samples) }
    val issue = when {
        title.trim().length > 160 -> "Use up to 160 characters for the name."
        prompt.trim().length > 2000 -> "Use up to 2,000 characters for the prompt."
        words.size > 500 -> "Keep up to 500 words in one template."
        words.any { it.length > 512 } -> "Each word or phrase can have up to 512 characters."
        else -> null
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).imePadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        WorkTabs(listOf("Write", "Preview"), if (preview) "Preview" else "Write",
            ink, green, "Template views") { preview = it == "Preview" }
        if (preview) {
            Text(category.label, color = green, fontFamily = BodyFontFamily)
            SettingsSection(title.ifBlank { "Untitled template" }, ink)
            Rule()
            Text(notebookReadingText(draftText(prompt, words).ifBlank { "Add a prompt or words in Write." }),
                fontFamily = LongFontFamily, fontSize = 18.sp, lineHeight = 27.sp, color = ink)
        } else {
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(),
                label = { Text("Template name") }, singleLine = true,
                textStyle = TextStyle(color = ink, fontFamily = LongFontFamily, fontSize = 20.sp))
            WorkTabs(TemplateCategory.entries.map { it.label }, category.label, ink, green,
                "More categories") { label -> category = TemplateCategory.entries.first { it.label == label } }
            OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(),
                label = { Text("Writing prompt") }, minLines = 3, maxLines = 8,
                textStyle = TextStyle(color = ink, fontFamily = LongFontFamily, fontSize = 17.sp))
            OutlinedTextField(samples, { samples = it }, Modifier.fillMaxWidth(),
                label = { Text("Words and phrases") }, minLines = 2, maxLines = 6,
                supportingText = { Text("Separate with commas or new lines. Repeats appear once.") })
        }
        if (issue != null) SettingsBody(issue, ink)
        if (title.isNotBlank() && issue == null) {
            LibraryButton(s, if (template == null) "Create template" else "Save template") {
                if (template == null) {
                    val created = vm.createCustomTemplate(title, prompt, category, samples)
                    vm.navigateBack()
                    vm.openChild(ChildPage(ChildKind.TEMPLATE, created.id))
                } else {
                    vm.updateCustomTemplate(template.id, title, prompt, category, samples)
                    vm.navigateBack()
                }
            }
        } else if (title.isBlank()) SettingsBody("Give your template a name to save it.", ink)
    }
}
