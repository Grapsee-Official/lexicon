package com.lexicon.ui.components

import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DarkWotdLeft
import com.lexicon.ui.theme.DarkWotdRight
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.screens.Art
import com.lexicon.ui.screens.artSheet
import com.lexicon.ui.theme.BodyFontFamily
import com.lexicon.ui.theme.LongFontFamily

/** Keep the landscape and the rotating entry on the same grid as the Home painting. */
@Composable
fun WordOfTheDayCard(word: WordEntry, viewModel: LexiconViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val night = state.isDark
    val sheet = artSheet(if (night) R.drawable.night_home else R.drawable.lexora_daylight_atlas)
    val gold = if (night) DarkAccent else Color(0xFFEAC789)
    val label = if (night) gold else Color(0xFFFFDF9F)
    val ink = if (night) DarkForeground else Color(0xFF252C24)
    val paper = if (night) DarkWotdRight else Color(0xFFFCF6EC)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val u = maxWidth / 776f
        fun type(n:Int) = (n * u.value).sp
        val shape = RoundedCornerShape(u * 25)
        Box(Modifier.fillMaxWidth().height(u * 254).clip(shape).background(paper)
            .border(u, gold.copy(alpha = .48f), shape)
            .clickable(role = Role.Button) { viewModel.navigate(ScreenRoute.WORD_OF_THE_DAY,word) }) {
            val scene = Modifier.align(Alignment.CenterEnd).width(u * 240).fillMaxHeight().paperWash(0f, .38f)
            if (night) Art(sheet, 571, 801, 234, 248, scene)
            else Art(sheet, 578, 808, 239, 251, scene)
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(u * 300).fillMaxHeight()
                    .background(if (night) DarkWotdLeft else Color(0xFF677350))
                    .padding(start = u * 30, end = u * 10),
                    verticalArrangement = Arrangement.spacedBy(u * 14, Alignment.CenterVertically)) {
                    Text("WORD OF THE DAY", color = label, fontSize = type(18), fontFamily = BodyFontFamily)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(word.word, Modifier.weight(1f, fill = false), fontFamily = LongFontFamily,
                            fontSize = type(if (word.word.length > 10) 35 else 40), color = if (night) DarkForeground else Color.White)
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, "Pronounce " + word.word,
                            Modifier.size(u * 45).clickable { viewModel.pronounce(word.word,word.language) }
                                .padding(u * 10), tint = label)
                    }
                    Text(word.phonetic, color = if (night) DarkForeground else Color.White, fontSize = type(18))
                    Text(word.partOfSpeechLabel.lowercase(), color = label, fontSize = type(19))
                }
                Column(Modifier.padding(start = u * 39).width(u * 218)) {
                    Text(word.definitions.firstOrNull().orEmpty(), color = ink, fontFamily = BodyFontFamily,
                        fontSize = type(18), lineHeight = type(28))
                    Spacer(Modifier.height(u * 21))
                    Text("Explore more  →", color = if (night) gold else Color(0xFF455B37), fontSize = type(18))
                }
            }
        }
    }
}
