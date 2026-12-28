package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.data.StudioLanguage
import com.lexicon.ui.theme.*

internal val workShape = RoundedCornerShape(19.dp)

internal fun workPaper(ink: Color) = if (ink.luminance() > .5f) DarkPrimary else Color(0xfffffaf0)

@Composable
internal fun ToolIcon(icon: ImageVector, label: String, tint: Color, enabled: Boolean = true, click: () -> Unit) {
    IconButton(onClick = click, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(icon, label, tint = if (enabled) tint else tint.copy(alpha = .36f), modifier = Modifier.size(21.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StudioLanguagePicker(label: String, current: String, languages: List<StudioLanguage>, auto: String,
                                 ink: Color, accent: Color, select: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun choose(code: String) {
        open = false
        select(code)
    }
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { focus.clearFocus(); open = true }
            .testTag("studio-language:" + label).heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, color = accent, fontSize = 12.sp, lineHeight = 16.sp, fontFamily = BodyFontFamily)
                Text(current, color = ink, fontSize = 17.sp, lineHeight = 22.sp, fontFamily = LongFontFamily)
            }
            Icon(Icons.Outlined.ExpandMore, null, Modifier.size(19.dp), tint = accent)
        }
        if (languages.size <= 6) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = workPaper(ink)) {
                if (auto.isNotBlank()) DropdownMenuItem(text = { Text(auto) }, onClick = { choose("") })
                languages.forEach { language ->
                    DropdownMenuItem(text = { Text(language.name) }, onClick = { choose(language.code) })
                }
                if (auto.isBlank() && languages.isEmpty()) DropdownMenuItem(text = { Text("No options available") },
                    enabled = false, onClick = { open = false })
            }
        } else if (open) {
            var query by rememberSaveable { mutableStateOf("") }
            val matches = remember(query, languages, auto) {
                val options = if (auto.isBlank()) languages else listOf(StudioLanguage("",auto)) + languages
                options.filter { it.name.contains(query.trim(), true) || it.code.contains(query.trim(), true) }
            }
            ModalBottomSheet(onDismissRequest = { open = false }, containerColor = workPaper(ink),
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), fontFamily = DisplayFontFamily, fontSize = 23.sp, color = ink)
                        ToolIcon(Icons.Outlined.Close,"Close options",accent) { open = false }
                    }
                    OutlinedTextField(query, { query = it.take(120) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("option-filter"), shape = RoundedCornerShape(16.dp),
                        leadingIcon = { Icon(Icons.Outlined.Search,null) }, placeholder = { Text("Search options") })
                    if (matches.isEmpty()) Text("No matching options.", Modifier.padding(vertical = 18.dp), color = ink)
                    key(query) {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 390.dp)) {
                            items(matches) { item ->
                                Row(Modifier.fillMaxWidth().selectable(item.name == current, role = Role.RadioButton) {
                                    choose(item.code)
                                }.heightIn(min = 52.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.name, Modifier.weight(1f), fontFamily = LongFontFamily, fontSize = 17.sp, color = ink)
                                    if (item.name == current) Icon(Icons.Outlined.Check, "Selected", tint = accent)
                                }
                                HorizontalDivider(color = accent.copy(.16f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LanguagePairBar(ink: Color, accent: Color, rule: Color, swap: (() -> Unit)?,
                             from: @Composable () -> Unit, to: @Composable () -> Unit) {
    val pairFrame = if (ink.luminance() > .5f) Modifier.ledgerEdges(contrast = ink == Color.White)
        else Modifier.clip(workShape).background(workPaper(ink)).border(1.dp, rule, workShape)
    BoxWithConstraints(Modifier.fillMaxWidth().then(pairFrame).padding(4.dp)) {
        val stacked = maxWidth < 266.dp * LocalDensity.current.fontScale
        val direction: @Composable () -> Unit = {
            if (swap != null) IconButton(onClick = swap, modifier = Modifier.size(48.dp).testTag("studio-swap")) {
                Icon(if (stacked) Icons.Outlined.SwapVert else Icons.Outlined.SwapHoriz, "Swap languages",
                    tint = accent, modifier = Modifier.background(accent.copy(.10f),CircleShape).padding(7.dp).size(22.dp))
            } else Icon(if (stacked) Icons.Outlined.ArrowDownward else Icons.AutoMirrored.Outlined.ArrowForward,
                null, Modifier.padding(8.dp).size(19.dp),tint = accent)
        }
        if (stacked) Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { from(); HorizontalDivider(color = rule); to() }
            direction()
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { from() }
            direction()
            Box(Modifier.weight(1f)) { to() }
        }
    }
}

@Composable
internal fun DraftInput(text: String, change: (String) -> Unit, tag: String, hint: String, limit: Int,
                        ink: Color, accent: Color, rule: Color, enabled: Boolean = true,
                        actions: @Composable RowScope.() -> Unit) {
    var local by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    val display = if (local.text == text) local else TextFieldValue(text, TextRange(text.length))
    PassageEditor(display, { next ->
        local = next
        if (next.text != text) change(next.text)
    }, tag, hint, limit, ink, accent, rule, enabled, actions)
}

internal fun editorSurface(ink: Color) = if (ink.luminance() > .5f) NightPaper.Languages.top else Color(0xff25473c)
internal val writingInk @Composable get() = if (MaterialTheme.colorScheme.background == DarkBackground) DarkForeground else Color(0xfffff7e6)
internal val writingGold @Composable get() = if (MaterialTheme.colorScheme.background == DarkBackground) DarkAccent else Color(0xfff0d89a)

@Composable
internal fun PassageEditor(value: TextFieldValue, change: (TextFieldValue) -> Unit, tag: String, hint: String,
                           limit: Int, ink: Color, accent: Color, rule: Color, enabled: Boolean = true,
                           actions: @Composable RowScope.() -> Unit) {
    val short = value.text.length <= 24 && '\n' !in value.text
    val size = if (short) 29 else 18
    val surface = editorSurface(ink)
    val dark = ink.luminance() > .5f
    Column(Modifier.fillMaxWidth().then(if (dark) Modifier.nightPanel(NightPaper.Languages, workShape,
        contrast = ink == Color.White, raised = true)
        else Modifier.background(surface, workShape).border(1.dp, rule, workShape))) {
        BasicTextField(value, change, enabled = enabled, maxLines = 5,
            modifier = Modifier.fillMaxWidth().testTag(tag).semantics { contentDescription = hint },
            textStyle = TextStyle(fontFamily = LongFontFamily, fontSize = size.sp, lineHeight = (size + 9).sp, color = writingInk),
            cursorBrush = SolidColor(writingGold), decorationBox = { edit ->
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).heightIn(min = 48.dp),
                    contentAlignment = Alignment.CenterStart) {
                    if (value.text.isEmpty()) Text(hint, fontSize = 18.sp, fontFamily = LongFontFamily, color = writingInk.copy(.85f))
                    edit()
                }
            })
        HorizontalDivider(Modifier.padding(horizontal = 14.dp),color = writingGold.copy(.28f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp),verticalAlignment = Alignment.CenterVertically) {
            Text("${value.text.length} / $limit", Modifier.padding(start = 9.dp).weight(1f), fontSize = 12.sp,
                color = if (dark) NightPaper.Languages.detail else writingGold, fontFamily = BodyFontFamily)
            Row(Modifier.horizontalScroll(rememberScrollState()),content = actions)
        }
    }
}

@Composable
internal fun WorkTabs(options: List<String>, selected: String, ink: Color, accent: Color,
                      menuLabel: String = "More word tools",
                      select: (String) -> Unit) {
    val focus = LocalFocusManager.current
    var expanded by remember { mutableStateOf(false) }
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontFamily = BodyFontFamily, fontSize = 15.sp, lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold)
    fun choose(item: String) {
        expanded = false
        focus.clearFocus()
        select(item)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Keep the current section and as many primary tabs as fit. Even at large
        // font scales every other section is reachable through the same menu.
        val room = constraints.maxWidth - with(LocalDensity.current) { 48.dp.roundToPx() }
        val gap = with(LocalDensity.current) { 14.dp.roundToPx() }
        val visible = (3 downTo 1).map { n ->
            val primary = options.take(n)
            if (selected in primary) primary else primary.dropLast(1) + selected
        }.first { row ->
            row.size == 1 || row.sumOf { measurer.measure(it, style, softWrap = false).size.width } +
                gap * (row.size - 1) <= room
        }
        HorizontalDivider(Modifier.align(Alignment.BottomCenter), color = accent.copy(.23f))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                visible.forEach { item ->
                    val active = item == selected
                    Column(Modifier.width(IntrinsicSize.Max).selectable(active, role = Role.Tab) { choose(item) }) {
                        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                            Text(item, style = style, color = if (active) accent else ink,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                        }
                        Box(Modifier.fillMaxWidth().height(3.dp).background(if (active) accent else Color.Transparent, CircleShape))
                    }
                }
            }
            if (visible.size < options.size) Box {
                ToolIcon(Icons.Outlined.ExpandMore, menuLabel, accent) { expanded = true }
                DropdownMenu(expanded, { expanded = false }, containerColor = workPaper(ink)) {
                    options.filterNot { it in visible }.forEach { item ->
                        DropdownMenuItem(text = { Text(item, color = ink, fontSize = 16.sp) }, onClick = { choose(item) })
                    }
                }
            }
        }
    }
}

@Composable
internal fun WorkLink(title: String, ink: Color, accent: Color, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = action)
        .heightIn(min = 52.dp).padding(vertical = 7.dp),verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = ink, fontFamily = LongFontFamily, fontSize = 17.sp)
        Icon(Icons.AutoMirrored.Outlined.ArrowForward,null,Modifier.size(19.dp),tint = accent)
    }
    HorizontalDivider(color = accent.copy(.18f))
}
