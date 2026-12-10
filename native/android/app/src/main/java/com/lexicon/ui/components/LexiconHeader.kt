package com.lexicon.ui.components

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.R
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.LexiconData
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
import com.lexicon.ui.theme.CardSurface
import com.lexicon.ui.theme.DarkCard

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

    val iconTint = if (homeNight) Color(0xFFD0AD75) else if (isDark) DarkAccent.copy(alpha = 0.88f) else DeepForest.copy(alpha = 0.72f)
    val wordmarkColor = if (isDark) DarkForeground else BrandGreen
    val taglineColor = if (homeNight) Color(0xFFC9BDA9) else if (isDark) DarkForeground.copy(alpha = 0.76f) else DeepForest.copy(alpha = 0.70f)
    val dotColor = if (isDark) DarkHighlight else OldWoodGold
    val markRes = if (homeNight) R.drawable.ref_home_crest else if (isDark) R.drawable.lexicon_mark_dark else R.drawable.lexicon_mark
    val avatarRes = if (homeNight) R.drawable.ref_home_avatar else if (isDark) R.drawable.avatar_dark else R.drawable.avatar_default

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
            painter = rememberCountrysidePainter(markRes, crestWidth),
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
                .clickable(role = Role.Button) { viewModel.navigate(ScreenRoute.WORD_OF_THE_DAY, word = LexiconData.featuredWord()) },
            contentAlignment = Alignment.Center,
        ) {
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
                painter = rememberCountrysidePainter(avatarRes, avatarSize),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

}

/**
 * Sidebar — quiet application-management panel opened by the header hamburger.
 * Language/device, privacy and preferences only: discovery lives in Explore
 * and is deliberately not duplicated here. Restrained botanical ornament,
 * no scenic illustration panel.
 */
@Composable
fun LexiconSidebar(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = state.isDark
    val context = androidx.compose.ui.platform.LocalContext.current
    val displayName = remember(context) {
        context.getSharedPreferences("personal_profile", android.content.Context.MODE_PRIVATE)
            .getString("name", "").orEmpty().ifBlank { "Curious Soul" }
    }
    val ink = if (isDark) DarkForeground else DeepForest
    val accent = if (isDark) DarkAccent else BrandGreen
    val muted = if (isDark) DarkForeground.copy(alpha = 0.68f) else DeepForest.copy(alpha = 0.62f)
    fun go(page: ChildPage) { viewModel.setSidebarOpen(false); viewModel.openChild(page) }
    fun goSettings(index: Int) { viewModel.setSidebarOpen(false); viewModel.openSettingsPage(index) }

    Column(
        modifier = Modifier
            .width(300.dp)
            .fillMaxHeight()
            .background(if (isDark) DarkCard else CardSurface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Lexora", color = ink, style = LexiconTextStyles.BrandWordmark)
                Text("Your quiet corners", color = muted, style = LexiconTextStyles.BrandTagline)
            }
            LeafSprig(modifier = Modifier.size(22.dp), color = if (isDark) DarkAccent else OldWoodGold)
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier.size(40.dp).enforceTouchTarget()
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { viewModel.setSidebarOpen(false) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Close menu", tint = ink, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        // Identity shortcut (opens the local Profile; no account is required).
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { viewModel.openProfile() }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = rememberCountrysidePainter(if (isDark) R.drawable.avatar_dark else R.drawable.avatar_default, 44.dp),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(CircleShape),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(displayName, color = ink, style = LexiconTextStyles.SectionAction, maxLines = 1)
                Text("${state.savedWordIds.size} saved words · On this device", color = muted, style = LexiconTextStyles.BrandTagline)
            }
        }
        SidebarGroup("Language and device", ink, accent)
        SidebarRow(Icons.Outlined.Storage, "Offline language library") { go(ChildPage(ChildKind.LANGUAGES, index = 2)) }
        SidebarRow(Icons.Outlined.Storage, "Storage & temporary files") { goSettings(3) }
        SidebarRow(Icons.Outlined.Language, "Language preferences") { goSettings(2) }
        SidebarRow(Icons.Outlined.Language, "Preferred language pairs") { go(ChildPage(ChildKind.LANGUAGES, index = 1)) }
        SidebarRow(Icons.Outlined.Info, "Text selection & sharing") { go(ChildPage(ChildKind.ONBOARDING, index = 4)) }
        SidebarGroup("Privacy and personal control", ink, accent)
        SidebarRow(Icons.Outlined.Lock, "Privacy & data controls") { goSettings(4) }
        SidebarRow(Icons.Outlined.Info, "Activity history") { go(ChildPage(ChildKind.HISTORY, index = 1)) }
        SidebarRow(Icons.Outlined.Lock, "App permissions") { goSettings(4) }
        SidebarGroup("Application preferences", ink, accent)
        SidebarRow(Icons.Outlined.Settings, "Settings") { goSettings(0) }
        SidebarRow(if (isDark) Icons.Outlined.Visibility else Icons.Outlined.Visibility, "Switch to " + if (isDark) "Daylight" else "Moonlight") { viewModel.toggleTheme() }
        SidebarRow(Icons.Outlined.Visibility, "Appearance & themes") { goSettings(1) }
        SidebarRow(Icons.Outlined.Visibility, "Accessibility & reading controls") { goSettings(7) }
        SidebarRow(Icons.Outlined.Notifications, "Notifications & reminders") { goSettings(6) }
        SidebarRow(Icons.Outlined.Info, "Help & support") { goSettings(8) }
        SidebarRow(Icons.Outlined.Info, "Welcome & setup") { go(ChildPage(ChildKind.ONBOARDING, index = 0)) }
        Spacer(Modifier.height(10.dp))
        Text("No account needed. Your words stay on this device.", color = muted, style = LexiconTextStyles.BrandTagline)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SidebarGroup(title: String, ink: Color, accent: Color) {
    Text(
        text = title.uppercase(),
        color = accent,
        style = LexiconTextStyles.WotdLabel,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun SidebarRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val isDark = MaterialTheme_isDark()
    Row(
        modifier = Modifier.fillMaxWidth().height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button) { onClick() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (isDark) DarkAccent else BrandGreen, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = if (isDark) DarkForeground else DeepForest, style = LexiconTextStyles.SectionAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MaterialTheme_isDark(): Boolean =
    androidx.compose.material3.MaterialTheme.colorScheme.background == com.lexicon.ui.theme.DarkBackground

