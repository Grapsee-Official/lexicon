package com.lexicon.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.data.LexiconViewModel
import com.lexicon.ui.theme.BrandGreen
import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkBackground
import com.lexicon.ui.theme.DisplayFontFamily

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
            Watercolor(folioPainter("profile_library_card",state.isDark),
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
                painter = folioPainter("avatar",isDark),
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
internal fun Watercolor(resource: androidx.compose.ui.graphics.painter.Painter, heightDp: Int, modifier: Modifier = Modifier.fillMaxWidth()) {
    val quiet = com.lexicon.ui.theme.LocalQuietArtwork.current
    com.lexicon.ui.components.WatercolorScene(
        resource, modifier.height(heightDp.dp * if (quiet) .60f else 1f),
        alignment = Alignment.Center, left = .13f, right = .13f
    )
}
