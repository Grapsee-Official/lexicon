package com.lexicon.ui.screens

import com.lexicon.data.ChildPage
import com.lexicon.data.ChildKind
import com.lexicon.ui.components.rememberCountrysidePainter

import android.content.Intent
import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lexicon.DailyWordReminder
import android.provider.Settings
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.R
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.LexiconData
import com.lexicon.data.ScreenRoute
import com.lexicon.ui.theme.BrandGreen
import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkBackground
import com.lexicon.ui.theme.DisplayFontFamily
import com.lexicon.ui.theme.Terracotta

/**
 * MoreScreen — 1:1 translation of the web more-screen.tsx.
 *
 * Layout:
 *   1. Profile header card — avatar (64dp circular), "Curious Soul" name,
 *      "Lexora Companion · since 2026" subtitle, saved count + recent count.
 *   2. Settings groups (uppercase muted header + card):
 *        APPEARANCE    — Theme (toggle), Text size, Notifications
 *        DICTIONARY    — Language pairs, Storage, Download language packs
 *        PRIVACY & DATA— Clear recent searches, Clear cache
 *        ABOUT         — About Lexora, Privacy policy, Open source licences
 *   3. Footer — "Crafted in the spirit of the Cotswolds" + tagline.
 *
 * Theme toggle reads vm.uiState.isDark and calls vm.toggleTheme().
 * "Clear recent searches" calls vm.clearRecentSearches() and shows the
 * live count from vm.uiState.recentSearches.size.
 */
/**
 * ExploreScreen — curated gateway replacing More as a primary destination.
 * Five editorial sections only; settings/privacy/profile live in the Sidebar
 * and Profile, and the internal 67-entry registry is no longer exposed here.
 * MoreScreen is retained as a deprecated alias for any legacy caller.
 */
@Composable
fun ExploreScreen(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsState()
    val isDark = state.isDark
    val context = LocalContext.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(targetValue = if (visible) 1f else 0f, animationSpec = tween(300), label = "screen-alpha")
    val offsetY by animateDpAsState(targetValue = if (visible) 0.dp else 12.dp, animationSpec = tween(300), label = "screen-offset-y")

    LazyColumn(
        modifier = Modifier.fillMaxSize().alpha(alpha).offset(y = offsetY),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 162.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item(key = "heritage-frontispiece") {
            PaintedHeading("Explore", if (isDark) R.drawable.paint_dark_explore_hero else R.drawable.paint_light_explore_hero, hero = true)
        }
        val interests = context.getSharedPreferences("personal_profile", android.content.Context.MODE_PRIVATE).getStringSet("interests", emptySet()).orEmpty()
        val shortcuts = listOf(
            Triple("Reading", "Reading Library", ChildPage(ChildKind.READING_LIBRARY, index = 0)),
            Triple("Writing", "Writing Studio", ChildPage(ChildKind.WRITING_STUDIO, index = 0)),
            Triple("Translation", "Translation Studio", ChildPage(ChildKind.TRANSLATION_STUDIO, index = 0)),
            Triple("Communication", "Conversation Translator", ChildPage(ChildKind.CONVERSATION, index = 0)),
            Triple("Study", "Personal Study Plan", ChildPage(ChildKind.STUDY_LIST, index = 3)),
        ).filter { it.first in interests }
        if (shortcuts.isNotEmpty()) item(key = "chosen-interests") {
            SettingsGroup(title = "Your favourite corners") {
                shortcuts.forEachIndexed { index, item ->
                    val shortcutIcon = when (item.first) {
                        "Reading" -> Icons.AutoMirrored.Outlined.MenuBook
                        "Writing" -> Icons.Outlined.Edit
                        "Translation" -> Icons.Outlined.Language
                        "Communication" -> Icons.Outlined.Language
                        "Study" -> Icons.Outlined.School
                        else -> Icons.Outlined.Info
                    }
                    SettingsRow(shortcutIcon, item.second, item.second, "", { viewModel.openChild(item.third) }, isLast = index == shortcuts.lastIndex)
                }
            }
        }
        item(key = "explore-communication") {
            SettingsGroup(title = "Language & Communication", artwork = if (isDark) R.drawable.paint_dark_explore_bridge_letters else R.drawable.paint_light_explore_bridge_letters) {
                SettingsRow(Icons.Outlined.Language, "Translation Studio", "Translation Studio", "Local words", { viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 0)) })
                SettingsRow(Icons.Outlined.Language, "Conversation Translator", "Conversation Translator", "Letter by letter", { viewModel.openChild(ChildPage(ChildKind.CONVERSATION, index = 0)) })
                SettingsRow(Icons.Outlined.Language, "Camera Translator", "Camera Translator", "On this device", { viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 1)) })
                SettingsRow(Icons.Outlined.Description, "Document Translation Import", "Document Translation Import", "Import a file", { viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 3)) })
                SettingsRow(Icons.Outlined.Language, "Language Explorer", "Language Explorer", "36 languages", { viewModel.openChild(ChildPage(ChildKind.LANGUAGES, index = 0)) })
                SettingsRow(Icons.Outlined.Language, "Language Pair Manager", "Language Pair Manager", "Your directions", { viewModel.openChild(ChildPage(ChildKind.LANGUAGES, index = 1)) })
                SettingsRow(Icons.Outlined.Description, "Selected Text Companion", "Selected Text Companion", "Paste or select text", { viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 5)) }, isLast = true)
            }
        }
        item(key = "explore-words") {
            SettingsGroup(title = "Words & Expressions", artwork = if (isDark) R.drawable.paint_dark_explore_dictionaries else R.drawable.paint_light_explore_dictionaries) {
                SettingsRow(Icons.Outlined.Description, "Phrase & Idiom Explorer", "Phrase & Idiom Explorer", "Expressions", { viewModel.openChild(ChildPage(ChildKind.IDIOM, index = 0)) })
                SettingsRow(Icons.Outlined.Description, "Expanded Exploration", "Words in other languages", "Where recorded", { viewModel.navigate(ScreenRoute.EXPANDED_EXPLORATION) })
                SettingsRow(Icons.Outlined.DateRange, "Word of the Day", "Word of the Day", "Daily word", { viewModel.navigate(ScreenRoute.WORD_OF_THE_DAY) })
                SettingsRow(Icons.Outlined.StarOutline, "Explore Categories", "Explore Categories", "Subjects", { viewModel.navigate(ScreenRoute.CATEGORY_DIRECTORY) })
                SettingsRow(Icons.Outlined.Description, "Word Builder", "Word Builder", "Try a word", { viewModel.openChild(ChildPage(ChildKind.WORD_ACTIONS, index = 2), LexiconData.featuredWord()) }, isLast = true)
            }
        }
        item(key = "explore-writing") {
            SettingsGroup(title = "Writing & Expression", artwork = if (isDark) R.drawable.paint_dark_explore_writing_desk else R.drawable.paint_light_explore_writing_desk) {
                SettingsRow(Icons.Outlined.Description, "Writing Studio", "Writing Studio", "Your drafts", { viewModel.openChild(ChildPage(ChildKind.WRITING_STUDIO, index = 0)) })
                SettingsRow(Icons.Outlined.Description, "Draft Editor", "Draft Editor", "Blank manuscript", { viewModel.openChild(ChildPage(ChildKind.DRAFT_EDITOR, index = 0)) }, isLast = true)
            }
        }
        item(key = "explore-reading") {
            SettingsGroup(title = "Reading & Literature", artwork = if (isDark) R.drawable.paint_dark_explore_open_book_riverside else R.drawable.paint_light_explore_open_book_riverside) {
                SettingsRow(Icons.Outlined.Description, "Reading Library", "Reading Library", "Books", { viewModel.openChild(ChildPage(ChildKind.READING_LIBRARY, index = 0)) })
                SettingsRow(Icons.Outlined.Description, "From the Library", "From the Library", "Articles", { viewModel.openLibrary() })
                SettingsRow(Icons.Outlined.Description, "Reading Preferences", "Reading Preferences", "Typography", { viewModel.openChild(ChildPage(ChildKind.READING_LIBRARY, index = 7)) }, isLast = true)
            }
        }
        item(key = "explore-learning") {
            SettingsGroup(title = "Learning & Practice", artwork = if (isDark) R.drawable.paint_dark_explore_study_garden else R.drawable.paint_light_explore_study_garden) {
                SettingsRow(Icons.Outlined.Description, "Flashcards & Practice", "Flashcards & Practice", "Review", { viewModel.openChild(ChildPage(ChildKind.PRACTICE, index = 0)) })
                SettingsRow(Icons.Outlined.Description, "Study Lists", "Study Lists", "Your lists", { viewModel.navigate(ScreenRoute.STUDY_LISTS) })
                SettingsRow(Icons.Outlined.Description, "Learning Progress", "Learning Progress", "Progress", { viewModel.openChild(ChildPage(ChildKind.STUDY_LIST, index = 2)) })
                SettingsRow(Icons.Outlined.Description, "Personal Study Plan", "Personal Study Plan", "Goals & plan", { viewModel.openChild(ChildPage(ChildKind.STUDY_LIST, index = 3)) })
                SettingsRow(Icons.Outlined.VolumeUp, "Pronunciation Studio", "Pronunciation Studio", "Hear a word", { viewModel.openChild(ChildPage(ChildKind.WORD_ACTIONS, index = 1), LexiconData.featuredWord()) }, isLast = true)
            }
        }
        item(key = "footer") { MoreFooter() }
    }
}

@Deprecated("Use ExploreScreen. Retained so legacy callers keep resolving.")
@Composable
fun MoreScreen(viewModel: LexiconViewModel) { ExploreScreen(viewModel) }

/**
 * ProfileScreen — local, offline identity (avatar destination).
 * Summary over existing ViewModel state; editing reuses WelcomeForm mode 5
 * (display name, languages, interests, discoveries) rather than duplicating it.
 * No account or sign-in is fabricated.
 */
@Composable
fun ProfileScreen(viewModel: LexiconViewModel, ink: Color, accent: Color, card: Color, rule: Color) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ProfileHeader(
            displayName = context.getSharedPreferences("personal_profile", android.content.Context.MODE_PRIVATE)
                .getString("name", "").orEmpty().ifBlank { "Curious Soul" },
            savedCount = state.savedWordIds.size,
            recentCount = state.recentSearches.size,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "${state.favoriteWordIds.size} favourites · ${state.notes.size} notes · ${state.studyLists.size} study lists · ${state.todayStudiedWords}/${state.todayGoalWords} studied today · ${state.dayStreak}-day streak",
                color = ink, fontSize = 12.sp, modifier = Modifier.weight(1f),
            )
            Watercolor(if (state.isDark) R.drawable.paint_dark_profile_library_card else R.drawable.paint_light_profile_library_card,
                66, Modifier.fillMaxWidth(.38f))
        }
        Text("A local profile, not an online account. Nothing leaves this device.", color = accent, fontSize = 12.sp)
        TextButton(onClick = { viewModel.openSettingsPage(1) }) { Text("Appearance & Themes") }
        WelcomeForm(viewModel, 5, ink, accent, card, rule)
    }
}

// =======================================================================
// Profile header card
// =======================================================================

@Composable
private fun ProfileHeader(
    displayName: String,
    savedCount: Int,
    recentCount: Int,
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val accent = if (isDark) DarkAccent else BrandGreen

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(16.dp), clip = false)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .border(2.dp, accent.copy(alpha = 0.3f), CircleShape),
        ) {
            Image(
                painter = painterResource(if (isDark) R.drawable.avatar_dark else R.drawable.avatar_default),
                contentDescription = "Profile",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Name + subtitle + stats
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayName,
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = DisplayFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Your private literary companion",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // Saved count
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = savedCount.toString(),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "saved",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                    )
                }
                // Recent count
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = recentCount.toString(),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "recent",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}

// =======================================================================
// Illustrated headings and settings rows
// =======================================================================

@Composable
internal fun Watercolor(resource: Int, heightDp: Int, modifier: Modifier = Modifier.fillMaxWidth()) {
    val quiet = com.lexicon.ui.theme.LocalQuietArtwork.current
    Image(
        painter = rememberCountrysidePainter(resource),
        contentDescription = null,
        modifier = modifier.height(heightDp.dp * if (quiet) .60f else 1f),
        contentScale = ContentScale.Fit,
    )
}

@Composable
private fun PaintedHeading(title: String, artwork: Int?, hero: Boolean = false) {
    val scale = LocalConfiguration.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        val stacked = maxWidth.value / scale < 275f
        val artHeight = if (hero) 146 else 82
        val label: @Composable (Modifier) -> Unit = { position ->
            Column(position) {
                Text(
                    title, modifier = Modifier.semantics { heading() },
                    fontFamily = DisplayFontFamily, fontWeight = FontWeight.SemiBold,
                    fontSize = if (hero) 28.sp else 18.sp,
                    lineHeight = if (hero) 34.sp else 23.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (hero) Text("Paths worth discovering", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (stacked || artwork == null) {
            Column {
                label(Modifier.fillMaxWidth())
                if (artwork != null) Watercolor(artwork, artHeight)
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                label(Modifier.weight(1f))
                Watercolor(artwork, artHeight, Modifier.fillMaxWidth(if (hero) .59f else .44f))
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    artwork: Int? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PaintedHeading(title, artwork)
        // Card containing rows
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(2.dp, RoundedCornerShape(16.dp), clip = false)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
        ) {
            content()
        }
    }
}

// =======================================================================
// Single settings row — icon square + label + value + chevron
// =======================================================================

@Composable
private fun SettingsRow(
    icon: ImageVector,
    iconLabel: String,
    label: String,
    value: String,
    onClick: () -> Unit,
    isLast: Boolean = false,
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val accent = if (isDark) DarkAccent else BrandGreen

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Icon in rounded square (primary/10 bg)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = iconLabel,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }

            // Label
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )

            // Value (if non-empty)
            if (value.isNotEmpty()) {
                Text(
                    text = value,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }

            // Chevron right
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp),
            )
        }

        // Hairline divider (skipped on last row)
        if (!isLast) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outline),
            )
        }
    }
}

// =======================================================================
// Footer — heart + tagline
// =======================================================================

@Composable
private fun MoreFooter() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Heart + craft message
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = Terracotta,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Crafted in the spirit of the Cotswolds",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
        }

        // Tagline
        Text(
            text = "Lexora · Words. Wisdom. Worlds.",
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            fontSize = 10.sp,
        )
    }
}
