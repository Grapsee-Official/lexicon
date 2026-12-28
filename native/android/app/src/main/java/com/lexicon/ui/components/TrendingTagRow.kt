package com.lexicon.ui.components

import com.lexicon.ui.theme.DarkDeep
import com.lexicon.ui.theme.DarkHighlight
import com.lexicon.ui.theme.DarkMutedForeground
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.LexiconData
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.TrendingTag
import com.lexicon.ui.AccessibilityAudit
import com.lexicon.ui.iconButton
import com.lexicon.ui.theme.CardSurface
import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkCard
import com.lexicon.ui.theme.DarkChipBorder
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DeepForest
import com.lexicon.ui.theme.LexiconTextStyles

@Composable
fun TrendingTagRow(
    viewModel: LexiconViewModel,
    tags: List<TrendingTag> = LexiconData.trendingTags,
    modifier: Modifier = Modifier,
    sceneIntegrated: Boolean = false,
    referencePageWidth: Dp? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = state.isDark

    val integrated = isDark && sceneIntegrated
    val compact = referencePageWidth != null && LocalConfiguration.current.fontScale < 1.5f
    val chipBg = if (integrated) DarkDeep.copy(alpha = 0.88f)
        else if (isDark) DarkCard else CardSurface.copy(alpha = 0.78f)
    val chipBorder = if (integrated) DarkMutedForeground.copy(alpha = 0.12f)
        else if (isDark) DarkChipBorder else DeepForest.copy(alpha = 0.12f)
    val chipText = if (integrated) DarkHighlight else if (isDark) DarkForeground.copy(alpha = 0.88f) else DeepForest.copy(alpha = 0.84f)
    val gridTint = if (integrated) DarkAccent else if (isDark) DarkAccent else DeepForest.copy(alpha = 0.68f)

    val scrollState = rememberScrollState()
    val reference = referencePageWidth
    val gap = if (reference != null) (reference * (9f / 591f)).coerceIn(5.dp, 10.dp)
        else if (compact) 6.dp else 9.dp
    val gridWidth = if (reference != null) (reference * (50f / 591f)).coerceIn(32.dp, 54.dp)
        else 34.dp
    val chipHeight = if (reference != null) (reference * (40f / 591f)).coerceIn(26.dp, 44.dp)
        else 34.dp
    val sizes = mapOf("Ephemeral" to 105f, "Serendipity" to 106f, "Limerence" to 102f, "Ethereal" to 92f)
    val fontScale = LocalConfiguration.current.fontScale
    val fixedReference = reference != null && fontScale <= 1.1f && tags.all { sizes.containsKey(it.label) }
    val available = if (reference != null) (reference * (492f / 591f))
        .coerceAtLeast(0.dp) else null
    val tagFont = reference?.value?.let { (it * 13f / 591f).coerceIn(9.5f, 13f) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val rowWidth = if (available != null && fixedReference && reference != null && reference >= 370.dp)
            minOf(maxWidth, maxOf(available, reference * (405f / 591f) + gap * 4 + gridWidth + 4.dp)) else maxWidth
        Row(
            modifier = Modifier.width(rowWidth),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tags.forEach { tag ->
                    val nominalWidth = if (fixedReference && reference != null)
                        reference * ((sizes[tag.label] ?: 100f) / 591f) else 0.dp
                    Box(
                        modifier = Modifier
                            .widthIn(min = nominalWidth)
                            .heightIn(min = chipHeight)
                            .clip(CircleShape)
                            .background(chipBg)
                            .border(1.dp, chipBorder, CircleShape)
                            .clickable(role = Role.Button) {
                                LexiconData.getWordById(tag.wordId)?.let { viewModel.openWord(it) }
                            }
                            .padding(horizontal = if (compact) 5.dp else 12.dp, vertical = if (compact) 3.dp else 8.5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tag.label,
                            color = chipText,
                            style = if (compact) LexiconTextStyles.TagChip.copy(
                                fontSize = (tagFont ?: 10.5f).sp, lineHeight = ((tagFont ?: 10.5f) * 1.3f).sp)
                                else LexiconTextStyles.TagChip,
                            maxLines = 1,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(width = gridWidth, height = if (fontScale >= 1.5f) maxOf(chipHeight, 44.dp) else chipHeight)
                    .clip(CircleShape)
                    .background(chipBg)
                    .border(1.dp, chipBorder, CircleShape)
                    .iconButton(AccessibilityAudit.Descriptions.Grid)
                    .clickable(role = Role.Button) { viewModel.navigate(com.lexicon.data.ScreenRoute.CATEGORY_DIRECTORY) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.GridView,
                    contentDescription = null,
                    tint = gridTint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
