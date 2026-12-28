package com.lexicon.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.*
import com.lexicon.ui.theme.*

@Composable
internal fun settingsCount(@androidx.annotation.PluralsRes label: Int, count: Int): String =
    androidx.compose.ui.res.pluralStringResource(label, count, count)

private val Binding = Color(0xff20483e)
private val Vellum = Color(0xfffff7e8)

internal fun Context.openAppPermissions() {
    launchPreference(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
}

@Composable
internal fun ThemeChoices(vm: LexiconViewModel, state: LexiconUiState) {
    val system = isSystemInDarkTheme()
    val active = when {
        state.followsSystemTheme -> 1
        state.isDark -> 2
        else -> 0
    }
    val ink = if (state.isDark) DarkForeground else Binding
    val shape = RoundedCornerShape(14.dp)
    val modes = listOf("Light" to Icons.Outlined.LightMode, "System" to Icons.Outlined.SettingsBrightness,
        "Dark" to Icons.Outlined.DarkMode)
    val frame = if (state.isDark) Modifier.ledgerEdges(state.highContrast).padding(vertical = 3.dp)
        else Modifier.clip(shape).background(Color(0xffebe6d5))
        .border(1.dp, ink.copy(if (state.highContrast) .65f else .14f), shape).padding(4.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().then(frame)) {
        val scale = LocalDensity.current.fontScale
        val vertical = maxWidth / scale < 211.dp
        val stacked = !vertical && (state.isDark || maxWidth / scale < 302.dp)
        @Composable fun choice(i: Int, modifier: Modifier) {
            val (label, icon) = modes[i]
            val selected = active == i
            val bg = if (state.isDark) DarkAccent.copy(.08f) else Binding
            val tone = when {
                state.isDark && selected -> DarkHighlight
                state.isDark -> DarkMutedForeground
                selected -> Vellum
                else -> ink
            }
            Box(modifier.then(if (state.isDark) Modifier else Modifier.clip(RoundedCornerShape(11.dp)))
                .background(if (selected) bg else Color.Transparent)
                .then(if (state.isDark && selected) Modifier.drawBehind {
                    val y = size.height - 1.dp.toPx()
                    drawLine(DarkAccent, Offset(size.width * .22f, y), Offset(size.width * .78f, y), 2.dp.toPx())
                }
                    else Modifier)
                .selectable(selected, role = Role.RadioButton) {
                    when (i) {
                        1 -> vm.followSystemTheme(system)
                        else -> vm.setDarkMode(i == 2)
                    }
                }.heightIn(min = if (state.largeTargets) 56.dp else 48.dp)
                .padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                @Composable fun modeLabel() {
                    Text(label, color = tone, fontFamily = if (state.isDark) LongFontFamily else BodyFontFamily,
                        fontSize = if (state.isDark) 16.sp else 14.sp,
                        lineHeight = 19.sp, fontWeight = FontWeight.Medium)
                }
                if (stacked) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, null, Modifier.size(if (state.isDark) 24.dp else 19.dp), tint = tone)
                    Spacer(Modifier.height(3.dp))
                    modeLabel()
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, Modifier.size(19.dp), tint = tone)
                    Spacer(Modifier.width(6.dp))
                    modeLabel()
                }
            }
        }
        if (vertical) Column(Modifier.selectableGroup()) {
            modes.indices.forEach { choice(it, Modifier.fillMaxWidth()) }
        } else Row(Modifier.selectableGroup().height(IntrinsicSize.Min)) {
            modes.indices.forEach { choice(it, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}

@Composable
internal fun ProfileLink(name: String, state: LexiconUiState, edit: Boolean = false, action: () -> Unit) {
    val count = state.savedWordIds.size
    val words = settingsCount(com.lexicon.R.plurals.settings_saved_words, count)
    val shape = RoundedCornerShape(16.dp)
    val panel = if (state.isDark) Modifier.nightPanel(NightPaper.Settings, shape, state.highContrast, raised = true)
        else Modifier.background(Binding, shape)
    Row(Modifier.fillMaxWidth().clip(shape).then(panel)
        .clickable(role = Role.Button, onClick = action)
        .padding(horizontal = 15.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).then(if (state.isDark)
            Modifier.background(DarkDeep, CircleShape).border(1.dp, DarkAccent, CircleShape)
            else Modifier.background(Vellum, CircleShape)), contentAlignment = Alignment.Center) {
            val initial = remember(name) {
                val text = name.trim().ifEmpty { "?" }
                text.substring(0, text.offsetByCodePoints(0, 1))
            }
            Text(initial, Modifier.clearAndSetSemantics {}, fontFamily = LongFontFamily, fontSize = 20.sp,
                lineHeight = 24.sp, color = if (state.isDark) DarkHighlight else Binding)
        }
        Column(Modifier.padding(horizontal = 12.dp).weight(1f)) {
            Text(name, color = if (state.isDark) DarkForeground else Vellum, fontFamily = LongFontFamily, fontSize = 19.sp, lineHeight = 25.sp)
            Spacer(Modifier.height(2.dp))
            Text(words, color = if (state.isDark) DarkMutedForeground else Color(0xfff0d89a), fontFamily = BodyFontFamily, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Icon(if (edit) Icons.Outlined.Edit else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            if (edit) "Edit profile" else "Open profile", Modifier.size(22.dp), tint = if (state.isDark) DarkAccent else Vellum)
    }
}

@Composable
internal fun SettingsSection(label: String, ink: Color, modifier: Modifier = Modifier) {
    val night = MaterialTheme.colorScheme.background == DarkBackground
    Row(modifier.semantics { heading() }, verticalAlignment = Alignment.CenterVertically) {
        if (night) {
            Sprig(Modifier.size(16.dp, 21.dp), true)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, Modifier.weight(1f, fill = false), color = ink,
            fontFamily = if (night) ChapterFontFamily else LongFontFamily,
            fontSize = 21.sp, lineHeight = 28.sp)
        if (!night) {
            Spacer(Modifier.width(14.dp))
            Spacer(Modifier.width(36.dp).height(1.dp).background(ink.copy(.22f)))
        }
    }
}

@Composable
internal fun PreferenceRow(
    state: LexiconUiState, icon: ImageVector, title: String, details: String = "",
    checked: Boolean? = null, destructive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null, click: () -> Unit,
) {
    val ink = if (state.isDark) DarkForeground else Color(0xff18362f)
    val accent = when {
        destructive -> if (state.isDark) DarkHighlight else Color(0xff982f17)
        state.isDark -> DarkAccent
        else -> Binding
    }
    val action = if (checked == null) Modifier.clickable(role = Role.Button, onClick = click)
        else Modifier.toggleable(checked, role = Role.Switch, onValueChange = { click() })
    Row(Modifier.fillMaxWidth().heightIn(min = if (state.largeTargets) 60.dp else 52.dp)
        .clip(RoundedCornerShape(8.dp)).then(action).padding(horizontal = 5.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(23.dp), tint = accent)
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
            Text(title, color = if (destructive) accent else ink,
                fontFamily = if (state.isDark) LongFontFamily else BodyFontFamily,
                fontWeight = FontWeight.Medium, fontSize = if (state.isDark) 17.sp else 16.sp,
                lineHeight = if (state.isDark) 23.sp else 21.sp)
            if (details.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(details, color = if (state.isDark && !state.highContrast) NightPaper.Settings.detail
                    else ink.copy(if (state.highContrast) 1f else .78f),
                    fontFamily = BodyFontFamily, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        when {
            trailing != null -> trailing()
            checked != null -> Switch(checked, null, colors = SwitchDefaults.colors(
                checkedTrackColor = accent, checkedThumbColor = if (state.isDark) DarkDeep else Vellum,
                uncheckedTrackColor = ink.copy(.08f), uncheckedThumbColor = ink.copy(.70f),
                uncheckedBorderColor = ink.copy(.45f)))
            else -> Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp), tint = if (state.isDark) DarkMutedForeground else accent)
        }
    }
}

@Composable
internal fun Folio.PreferenceSearch(label: String, query: String, change: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val shape = if (night) CircleShape else RoundedCornerShape(16.dp)
    BasicTextField(query, change, Modifier.fillMaxWidth().clip(shape)
        .then(if (night) Modifier.nightSearch(shape, s.highContrast)
            else Modifier.background(surface).border(1.dp, line, shape)).semantics { contentDescription = label },
        singleLine = true, textStyle = TextStyle(color = ink, fontSize = 16.sp, fontFamily = BodyFontFamily),
        cursorBrush = SolidColor(green), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() })) { input ->
        Row(Modifier.heightIn(min = if (s.largeTargets) 60.dp else 52.dp).padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, null, Modifier.size(22.dp), tint = green)
            Box(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 7.dp)) {
                if (query.isEmpty()) Text(label, color = ink.copy(.75f), fontSize = 16.sp, fontFamily = BodyFontFamily)
                input()
            }
            if (query.isNotEmpty()) IconButton(onClick = { change("") }) {
                Icon(Icons.Outlined.Close, "Clear search", tint = green)
            }
        }
    }
}

@Composable
internal fun NavigationDrawer(vm: LexiconViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val ink = if (state.isDark) DarkForeground else Binding
    val background = if (state.isDark) DarkMidnightPaper else Vellum
    val name = remember(context) {
        context.getSharedPreferences("personal_profile", Context.MODE_PRIVATE)
            .getString("name", "").orEmpty().ifBlank { "Curious Soul" }
    }
    var expanded by rememberSaveable { mutableStateOf("") }
    fun close() = vm.setSidebarOpen(false)
    fun open(kind: ChildKind, index: Int) {
        close()
        vm.openChild(ChildPage(kind, index = index))
    }
    @Composable fun link(icon: ImageVector, title: String, action: () -> Unit) {
        PreferenceRow(state, icon, title, click = action)
    }
    @Composable fun group(icon: ImageVector, title: String, children: @Composable () -> Unit) {
        val show = expanded == title
        Column(Modifier.clip(RoundedCornerShape(12.dp)).background(if (show) ink.copy(.06f) else Color.Transparent)) {
            PreferenceRow(state, icon, title, trailing = {
                Icon(if (show) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    if (show) "Collapse" else "Expand", tint = ink)
            }) { expanded = if (show) "" else title }
            if (show) Column(Modifier.padding(start = 16.dp, end = 4.dp, bottom = 4.dp)) { children() }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(if (state.isDark) DarkDeep.copy(.76f) else Color(0xff091c18).copy(.49f))
            .clickable(onClickLabel = "Dismiss menu", onClick = ::close))
        Column(Modifier.width(minOf(356.dp, maxWidth - 44.dp)).fillMaxHeight()
            .then(if (state.isDark) Modifier.nightPage(NightPaper.Settings, state.highContrast)
                else Modifier.background(background)).safeDrawingPadding()
            .semantics { paneTitle = "Lexora menu" }
            .verticalScroll(rememberScrollState()).padding(horizontal = 17.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Lexora", Modifier.weight(1f).padding(start = 4.dp), color = ink,
                    fontFamily = if (state.isDark) ChapterFontFamily else LongFontFamily, fontSize = 29.sp, lineHeight = 38.sp)
                IconButton(onClick = ::close) { Icon(Icons.Outlined.Close, "Close menu", tint = ink) }
            }
            if (state.isDark) ChapterRule(Modifier.fillMaxWidth().padding(bottom = 8.dp))
            else Spacer(Modifier.height(10.dp))
            ProfileLink(name, state, action = vm::openProfile)
            Spacer(Modifier.height(12.dp))
            link(Icons.Outlined.Settings, "Settings") { vm.openSettingsPage(0) }
            link(Icons.Outlined.History, "Activity history") { open(ChildKind.HISTORY, 1) }
            link(Icons.Outlined.FileDownload, "Offline library") { open(ChildKind.LANGUAGES, 2) }
            link(Icons.Outlined.Widgets, "More") { close(); vm.navigate(ScreenRoute.MORE) }
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = ink.copy(.2f))
            group(Icons.Outlined.Translate, "Language tools") {
                link(Icons.Outlined.Keyboard, "Language & input") { vm.openSettingsPage(2) }
                link(Icons.Outlined.SwapHoriz, "Language pairs") { open(ChildKind.LANGUAGES, 1) }
                link(Icons.Outlined.TextFields, "Text selection") { open(ChildKind.ONBOARDING, 4) }
            }
            group(Icons.Outlined.Tune, "Preferences") {
                link(Icons.Outlined.Visibility, "Appearance & accessibility") { vm.openSettingsPage(1) }
                link(Icons.Outlined.NotificationsNone, "Notifications") { vm.openSettingsPage(6) }
                link(Icons.Outlined.Storage, "Offline storage") { vm.openSettingsPage(3) }
            }
            group(Icons.Outlined.Shield, "Privacy & support") {
                link(Icons.Outlined.Lock, "Privacy & data") { vm.openSettingsPage(4) }
                link(Icons.Outlined.Security, "App permissions") { close(); context.openAppPermissions() }
                link(Icons.AutoMirrored.Outlined.HelpOutline, "Help & about") { vm.openSettingsPage(8) }
                link(Icons.AutoMirrored.Outlined.MenuBook, "Welcome to Lexora") { open(ChildKind.ONBOARDING, 0) }
            }
            Spacer(Modifier.height(18.dp))
            SettingsSection("Theme", ink, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            ThemeChoices(vm, state)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
internal fun PreferencePanel(state: LexiconUiState, title: String, content: @Composable ColumnScope.() -> Unit) {
    val ink = if (state.isDark) DarkForeground else Binding
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SettingsSection(title, ink, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 9.dp))
        Column(Modifier.fillMaxWidth()
            .then(if (state.isDark) Modifier.ledgerEdges(state.highContrast)
                else Modifier.clip(shape).background(Vellum.copy(.54f))
                    .border(1.dp, ink.copy(if (state.highContrast) .58f else .19f), shape))
            .padding(horizontal = 9.dp), content = content)
    }
}

@Composable
internal fun BackupDirectory(vm: LexiconViewModel, state: LexiconUiState, ink: Color) {
    @Composable fun destination(icon: ImageVector, title: String, description: String, index: Int) {
        PreferenceRow(state, icon, title, description) { vm.openSettingsPage(index) }
    }
    Text("Choose what to export or restore. Each backup is a separate file you control.",
        Modifier.padding(horizontal = 18.dp), fontFamily = BodyFontFamily, fontSize = 15.sp,
        lineHeight = 22.sp, color = ink)
    PreferencePanel(state, "Words & study") {
        destination(Icons.Outlined.Bookmarks, "Vocabulary", "Saved words, favourites, lists and templates", 10)
        destination(Icons.Outlined.FolderOpen, "Collections", "Collection entries and notebook links", 13)
        destination(Icons.Outlined.School, "Learning journal", "Recall ratings and review dates", 12)
    }
    PreferencePanel(state, "Reading & writing") {
        destination(Icons.Outlined.EditNote, "Notebook", "Notes, bookmarks and linked entries", 9)
        destination(Icons.AutoMirrored.Outlined.MenuBook, "Reading volumes", "Imported books and reading records", 15)
        destination(Icons.Outlined.Edit, "Writing", "Saved drafts and writing history", 14)
    }
}

@Composable
internal fun SettingsBody(text: String, ink: Color) {
    androidx.compose.foundation.text.selection.SelectionContainer {
        Text(text, Modifier.fillMaxWidth().padding(vertical = 4.dp), color = ink,
            fontFamily = BodyFontFamily, fontSize = 15.sp, lineHeight = 22.sp)
    }
}
