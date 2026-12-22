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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.*
import com.lexicon.ui.screens.gardenTab
import com.lexicon.ui.theme.*

@Composable
fun BottomNav(viewModel: LexiconViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val night = state.isDark
    val active = state.childPage?.gardenTab() ?: when (state.route) {
        ScreenRoute.MORE -> TabKey.EXPLORE
        ScreenRoute.SEARCH_DISCOVERY, ScreenRoute.STUDY_LISTS, ScreenRoute.MY_NOTES,
        ScreenRoute.QUICK_TEMPLATES -> TabKey.DICTIONARY
        else -> state.activeTab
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
    Box(modifier.fillMaxWidth().background(paper).navigationBarsPadding().padding(9.dp, 7.dp)) {
        Row(Modifier.fillMaxWidth().shadow(6.dp, CircleShape).background(dock, CircleShape)
            .border(1.dp, line, CircleShape).padding(5.dp, 3.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(TabKey.HOME, TabKey.DICTIONARY, TabKey.SEARCH, TabKey.COLLECTIONS, TabKey.EXPLORE).forEach { tab ->
                val label = tab.name.lowercase().replaceFirstChar { it.uppercase() }
                val current = active == tab
                val icon = when (tab) {
                    TabKey.HOME -> if (current) Icons.Filled.Home else Icons.Outlined.Home
                    TabKey.DICTIONARY -> if (current) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
                    TabKey.COLLECTIONS -> if (current) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
                    TabKey.SEARCH -> Icons.Outlined.Search
                    else -> if (current) Icons.Filled.Explore else Icons.Outlined.Explore
                }
                Column(Modifier.weight(if (tab == TabKey.COLLECTIONS || tab == TabKey.DICTIONARY) 1.2f else 1f)
                    .heightIn(min = 54.dp).clip(CircleShape).semantics { selected = current }
                    .clickable(role = Role.Tab) {
                        if (tab == TabKey.SEARCH) viewModel.openSearch() else viewModel.setActiveTab(tab)
                    }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (tab == TabKey.SEARCH) {
                        Icon(icon, label, Modifier.size(48.dp).background(if (night) DarkDeep else accent, CircleShape)
                            .border(1.dp, accent, CircleShape).padding(11.dp), tint = if (night) accent else Color.White)
                    } else {
                        Icon(icon, null, Modifier.size(23.dp), tint = accent)
                        Text(label, fontSize = 11.sp, lineHeight = 16.sp, fontFamily = BodyFontFamily,
                            color = if (current || night) accent else Color(0xFF36392F),
                            fontWeight = if (current) androidx.compose.ui.text.font.FontWeight.Bold else null)
                    }
                }
            }
        }
    }
}
