package com.lexicon.ui.components

import com.lexicon.ui.theme.DarkBackground
import com.lexicon.ui.theme.DarkMutedForeground
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.ScreenRoute
import com.lexicon.data.TabKey
import com.lexicon.ui.AccessibilityAudit
import com.lexicon.ui.enforceTouchTarget
import com.lexicon.ui.iconButton
import com.lexicon.ui.theme.BrandGreen
import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DarkHighlight
import com.lexicon.ui.theme.DeepForest
import com.lexicon.ui.theme.LexiconTextStyles
import com.lexicon.ui.theme.OldWoodGold

/**
 * Exact header layout from the Light & Dark reference PNGs:
 *   [Hamburger] [Crest Mark] [Lexicon / Words. Wisdom. Worlds.] ...... [Bell+dot] [Avatar]
 * (Zero invented extra icons in the top bar; tapping the brand crest or More->Theme switches mode.)
 */
@Composable
fun LexiconHeader(
    viewModel: LexiconViewModel,
    modifier: Modifier = Modifier,
    referencePageWidth: Dp? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = state.isDark
    val homeNight = isDark && state.route == ScreenRoute.HOME
    val homeEditorial = state.route == ScreenRoute.HOME
    val reference = referencePageWidth?.takeIf { homeNight }
    val pageInset = reference?.let { (it * (30f / 591f)).coerceIn(12.dp, 32.dp) } ?: 16.dp
    val crestWidth = reference?.let { (it * (62f / 591f)).coerceIn(31.dp, 62.dp) } ?: if (homeEditorial) 36.dp else 42.dp
    val crestHeight = reference?.let { (it * (57f / 591f)).coerceIn(29.dp, 57.dp) } ?: crestWidth
    val avatarSize = reference?.let { (it * (49f / 591f)).coerceIn(28.dp, 49.dp) } ?: if (homeEditorial) 32.dp else 36.dp
    val brandSize = reference?.value?.let { (it * 29f / 591f).coerceIn(16f, 29f) } ?: 19f
    val taglineSize = reference?.value?.let { (it * 11f / 591f).coerceIn(8f, 11f) } ?: 8f
    val symbolSize = reference?.let { (it * (25f / 591f)).coerceIn(15.dp, 25.dp) } ?: 21.dp
    val gap = reference?.let { (it * (8f / 591f)).coerceIn(4.dp, 9.dp) } ?: 8.dp

    val iconTint = if (homeNight) DarkAccent else if (isDark) DarkAccent.copy(alpha = 0.88f) else DeepForest.copy(alpha = 0.72f)
    val wordmarkColor = if (isDark) DarkForeground else BrandGreen
    val taglineColor = if (homeNight) DarkMutedForeground else if (isDark) DarkForeground.copy(alpha = 0.76f) else DeepForest.copy(alpha = 0.70f)
    val dotColor = if (isDark) DarkHighlight else OldWoodGold
    var notifications by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = pageInset, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .iconButton(AccessibilityAudit.Descriptions.Menu)
                .enforceTouchTarget()
                .clickable(role = Role.Button) { viewModel.setSidebarOpen(true) },
            contentAlignment = Alignment.CenterStart,
        ) {
            Icon(
                imageVector = Icons.Outlined.Menu,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(symbolSize),
            )
        }

        Spacer(Modifier.width(4.dp))

        Image(
            painter = com.lexicon.ui.screens.folioPainter("crest",isDark),
            contentDescription = null,
            modifier = Modifier
                .size(width = crestWidth, height = crestHeight)
                .iconButton(if (isDark) "Switch to light mode" else "Switch to dark mode")
                .clickable(role = Role.Button) { viewModel.toggleTheme() },
            contentScale = ContentScale.Fit,
        )

        Spacer(Modifier.width(gap))

        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(role = Role.Button) { viewModel.setActiveTab(TabKey.HOME) },
        ) {
            Text(
                text = "Lexora",
                color = wordmarkColor,
                style = if (homeEditorial) LexiconTextStyles.BrandWordmark.copy(fontSize = brandSize.sp, lineHeight = (brandSize * 1.16f).sp) else LexiconTextStyles.BrandWordmark,
                maxLines = 1,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = "Words. Wisdom. Worlds.",
                color = taglineColor,
                style = if (homeEditorial) LexiconTextStyles.BrandTagline.copy(fontSize = taglineSize.sp, lineHeight = (taglineSize * 1.25f).sp) else LexiconTextStyles.BrandTagline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .iconButton(AccessibilityAudit.Descriptions.Bell)
                .enforceTouchTarget()
                .clickable(role = Role.Button) { notifications = true },
            contentAlignment = Alignment.Center,
        ) {
            if (notifications) NotificationPopover(viewModel) { notifications = false }
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(symbolSize),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(5.5.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }

        Spacer(Modifier.width(gap))

        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .border(
                    width = 1.dp,
                    color = if (isDark) DarkAccent.copy(alpha = 0.35f) else DeepForest.copy(alpha = 0.16f),
                    shape = CircleShape,
                )
                .iconButton(AccessibilityAudit.Descriptions.Avatar)
                .enforceTouchTarget()
                .clickable(role = Role.Button) { viewModel.openProfile() },
        ) {
            Image(
                painter = com.lexicon.ui.screens.folioPainter("avatar",isDark),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

}

@Composable
private fun MaterialTheme_isDark(): Boolean =
    androidx.compose.material3.MaterialTheme.colorScheme.background == com.lexicon.ui.theme.DarkBackground

