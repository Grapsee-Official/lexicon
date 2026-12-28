package com.lexicon.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.*
import com.lexicon.ui.screens.gardenTab
import com.lexicon.ui.theme.*

@Composable
fun BottomNav(viewModel: LexiconViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val night = state.isDark
    // Drawer destinations have no matching tab. Keep Explore for its own routes.
    val active = when (state.childPage?.kind) {
        ChildKind.SETTINGS, ChildKind.PROFILE, ChildKind.HISTORY, ChildKind.ONBOARDING -> null
        ChildKind.EXPLORE -> TabKey.EXPLORE
        else -> state.childPage?.gardenTab() ?: state.activeTab.takeUnless { state.route == ScreenRoute.MORE }
    }
    val exploring = state.route == ScreenRoute.EXPLORE || state.childPage?.kind == ChildKind.EXPLORE
    val paper = when {
        night -> DarkDeep
        exploring -> Color(0xFFFBF5E9)
        else -> Color(0xFFFDEDD6)
    }
    val accent = if (night) DarkHighlight else Color(0xFF536535)
    val dock = if (night) DarkMidnightPaper else if (exploring) Color(0xFFFFFAF0) else Color(0xFFFCF1DC)
    val line = if (night) DarkSecondary else Color(0xFFE7DCC5)
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontFamily = BodyFontFamily)
    BoxWithConstraints(modifier.fillMaxWidth().background(paper).navigationBarsPadding().padding(9.dp, 7.dp)) {
        // Preserve full destination names for accessibility when magnification
        // leaves too little space for unbroken captions.
        val unitWidth = (constraints.maxWidth - with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.roundToPx() }) / 5.4f
        val captionsFit = listOf("Collections", "Dictionary", "Explore", "Home").all { name ->
            val width = measurer.measure(name, labelStyle.copy(fontWeight = FontWeight.Bold), softWrap = false).size.width
            width <= unitWidth * (if (name.length > 7) 1.2f else 1f)
        }
        val bar = Modifier.background(dock, CircleShape)
            .border(1.dp, if (night && state.highContrast) DarkMutedForeground else line, CircleShape)
        Row(Modifier.fillMaxWidth().shadow(6.dp, CircleShape).then(bar).padding(5.dp, 3.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(TabKey.HOME, TabKey.DICTIONARY, TabKey.SEARCH, TabKey.COLLECTIONS, TabKey.EXPLORE).forEach { tab ->
                val label = tab.name.lowercase().replaceFirstChar { it.uppercase() }
                val current = active == tab
                val tint = if (night && !current) DarkAccent else accent
                val icon = when (tab) {
                    TabKey.HOME -> if (current) Icons.Filled.Home else Icons.Outlined.Home
                    TabKey.DICTIONARY -> if (current) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
                    TabKey.COLLECTIONS -> if (current) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
                    TabKey.SEARCH -> Icons.Outlined.Search
                    else -> if (current) Icons.Filled.Explore else Icons.Outlined.Explore
                }
                Column(Modifier.weight(if (tab == TabKey.COLLECTIONS || tab == TabKey.DICTIONARY) 1.2f else 1f)
                    .heightIn(min = 54.dp).clip(CircleShape)
                    .then(if (night && current && tab != TabKey.SEARCH && captionsFit) {
                        Modifier.drawBehind {
                            val center = Offset(size.width / 2, size.height - 4.dp.toPx())
                            drawCircle(accent, 1.8.dp.toPx(), center)
                        }
                    } else Modifier)
                    .semantics { selected = current }
                    .clickable(role = Role.Tab) {
                        if (tab == TabKey.SEARCH) viewModel.openSearch() else viewModel.setActiveTab(tab)
                    }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (tab == TabKey.SEARCH) {
                        val search = when {
                            night && current -> Modifier.background(
                                Brush.verticalGradient(listOf(DarkSelected, DarkSecondary)), CircleShape).border(1.dp, DarkHighlight, CircleShape)
                            night -> Modifier.background(DarkDeep, CircleShape).border(1.dp, DarkAccent, CircleShape)
                            else -> Modifier.background(accent, CircleShape).border(1.dp, accent, CircleShape)
                        }
                        Icon(icon, label, Modifier.size(48.dp).then(search).padding(11.dp),
                            tint = if (!night) Color.White else if (current) DarkForeground else DarkHighlight)
                    } else {
                        if (captionsFit) {
                            Icon(icon, null, Modifier.size(23.dp), tint = tint)
                            Text(label, style = labelStyle, color = if (current || night) tint else Color(0xFF36392F),
                                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal)
                        } else {
                            Icon(icon, label, Modifier.size(44.dp)
                                .background(if (current) accent.copy(alpha = .16f) else Color.Transparent, CircleShape)
                                .padding(9.dp), tint = tint)
                        }
                    }
                }
            }
        }
    }
}
