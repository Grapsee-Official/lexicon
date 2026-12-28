package com.lexicon.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.data.*
import com.lexicon.ui.theme.LongFontFamily

@Composable
internal fun ExpressionEntry(vm: LexiconViewModel, p: IdiomPhrase, ink: Color, accent: Color, rule: Color) {
    val prefs = discoveryPrefs()
    var saved by remember(p.id) { mutableStateOf(p.id in prefs.getStringSet("expressions", emptySet()).orEmpty()) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.language + "   ·   " + p.kind, Modifier.weight(1f), color = accent,
                fontFamily = LongFontFamily, fontStyle = FontStyle.Italic, fontSize = 16.sp)
            IconButton(onClick = {
                val ids = prefs.getStringSet("expressions", emptySet()).orEmpty()
                val updated = if (p.id in ids) ids - p.id else ids + p.id
                prefs.edit().putStringSet("expressions", updated).apply()
                saved = p.id in updated
            }) {
                Icon(if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    if (saved) "Remove bookmark" else "Bookmark expression", tint = accent)
            }
        }
        SelectionContainer {
            Column {
                Text(p.phrase, color = ink, fontFamily = LongFontFamily, fontSize = 30.sp, lineHeight = 37.sp)
                Text(p.meaning, Modifier.padding(top = 10.dp, bottom = 18.dp), color = ink,
                    fontFamily = LongFontFamily, fontSize = 19.sp, lineHeight = 26.sp)
                HorizontalDivider(color = rule)
                Text("“${p.example}”", Modifier.padding(vertical = 16.dp), color = ink,
                    fontFamily = LongFontFamily, fontStyle = FontStyle.Italic, fontSize = 18.sp, lineHeight = 27.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.pronounce(p.phrase, p.language) }) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, null, tint = accent)
                Text(" Listen", color = accent)
            }
            TextButton(onClick = { vm.pronounce(p.phrase, p.language, true) }) { Text("Slowly", color = accent) }
        }
        HorizontalDivider(color = accent)
        HorizontalDivider(Modifier.padding(top = 3.dp), color = rule)
    }
}

@Composable
internal fun ExpressionPractice(vm: LexiconViewModel, p: IdiomPhrase, usage: Boolean, ink: Color, accent: Color, rule: Color) {
    val options = rememberSaveable(p.id, usage) {
        val others = LexiconData.idiomsAndPhrases.filter { it.code == p.code && it.id != p.id }
        ArrayList((others.shuffled().take(2).map { it.id } + p.id).shuffled())
    }
    var chosen by rememberSaveable(p.id, usage) { mutableStateOf("") }
    val correct = chosen == p.id
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(if (usage) "Which sentence uses this expression?" else "What does it mean?",
            Modifier.padding(vertical = 12.dp), fontFamily = LongFontFamily, color = ink, fontSize = 22.sp, lineHeight = 29.sp)
        options.forEachIndexed { index, id ->
            val option = LexiconData.idiomsAndPhrases.first { it.id == id }
            HorizontalDivider(color = rule)
            Row(Modifier.fillMaxWidth().then(if (correct) Modifier else Modifier.clickable(role = Role.Button) {
                chosen = id
            }).heightIn(min = 56.dp).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(('A' + index).toString(), Modifier.width(30.dp), color = accent, fontFamily = LongFontFamily, fontSize = 16.sp)
                Text(if (usage) option.example else option.meaning, Modifier.weight(1f), color = ink,
                    fontFamily = LongFontFamily, fontSize = 17.sp, lineHeight = 24.sp)
                if (chosen == id) Icon(if (correct) Icons.Outlined.Check else Icons.Outlined.Close,
                    if (correct) "Correct" else "Incorrect", tint = accent)
            }
        }
        HorizontalDivider(color = rule)
        if (chosen.isNotEmpty()) {
            val picked = LexiconData.idiomsAndPhrases.first { it.id == chosen }
            Text(if (correct) "Correct" else "That answer belongs to “${picked.phrase}”. Try again.",
                Modifier.padding(top = 14.dp), color = accent, fontFamily = LongFontFamily, fontSize = 17.sp)
            if (correct) {
                SelectionContainer {
                    Text(if (usage) p.meaning else p.example, Modifier.padding(vertical = 10.dp),
                        fontFamily = LongFontFamily, color = ink, fontStyle = FontStyle.Italic, fontSize = 17.sp)
                }
                TextButton(onClick = { vm.navigateBack() }) { Text("Return to expression", color = accent) }
            }
        }
    }
}
