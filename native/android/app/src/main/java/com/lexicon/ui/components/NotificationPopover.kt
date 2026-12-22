package com.lexicon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.*
import com.lexicon.ui.theme.DarkSecondary
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DarkHighlight
import com.lexicon.ui.theme.DarkPrimary
import com.lexicon.ui.theme.BodyFontFamily
import com.lexicon.ui.theme.LongFontFamily

private val pointerInset = 50.dp
private val shadowSpace = 8.dp
private val pointerHeight = 8.dp

private object BellBubble : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val y = pointerHeight.toPx()
        val x = size.width - pointerInset.toPx()
        val body = Path().apply {
            addRoundRect(RoundRect(0f, y, size.width, size.height, CornerRadius(17.dp.toPx())))
        }
        val tip = Path().apply {
            moveTo(x - y, y + 1f)
            lineTo(x, 0f)
            lineTo(x + y, y + 1f)
            close()
        }
        Outline.Generic(Path.combine(PathOperation.Union, body, tip))
    }
}

/** Compose inside the bell's Box so the window follows its actual position on every screen. */
@Composable
internal fun NotificationPopover(vm: LexiconViewModel, dismiss: () -> Unit) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val night = state.isDark
    val background = if (night) DarkPrimary else Color(0xFFFFF8EC)
    val accent = if (night) DarkHighlight else Color(0xFF53643E)
    val ink = if (night) DarkForeground else Color(0xFF20332E)
    val rule = if (night) DarkSecondary else Color(0xFFE7D8BF)
    val word = LexiconData.featuredWord()
    val density = LocalDensity.current
    val position = remember(density) {
        val inset = with(density) { (pointerInset + shadowSpace).roundToPx() }
        val margin = with(density) { 8.dp.roundToPx() }
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize
            ): IntOffset {
                val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
                val maxY = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
                return IntOffset(
                    (anchorBounds.center.x + inset - popupContentSize.width).coerceIn(margin, maxX),
                    (anchorBounds.bottom - margin / 2).coerceIn(margin, maxY)
                )
            }
        }
    }
    Popup(popupPositionProvider = position, onDismissRequest = dismiss,
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)) {
        // A separate rounded shadow works on Android versions that cannot
        // cast shadows from a concave outline with a pointer.
        Box(Modifier.padding(horizontal = shadowSpace).padding(bottom = shadowSpace).width(196.dp)) {
            Box(Modifier.matchParentSize().padding(top = pointerHeight)
                .shadow(6.dp, RoundedCornerShape(17.dp)))
            Surface(
                modifier = Modifier.fillMaxWidth().semantics { paneTitle = "Notifications" },
                color = background, contentColor = ink, shape = BellBubble,
                border = BorderStroke(.75.dp, rule)
            ) {
                Column(Modifier.padding(top = pointerHeight + 3.dp, bottom = 5.dp)
                    .heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth().padding(start = 13.dp, end = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Notifications", Modifier.weight(1f), fontFamily = LongFontFamily, fontSize = 15.sp)
                        IconButton(onClick = dismiss, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Close, "Close notifications", Modifier.size(16.dp), tint = accent)
                        }
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), .75.dp, rule)
                    @Composable fun Entry(icon: ImageVector, label: String, value: String, open: () -> Unit) {
                        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { dismiss(); open() }
                            .padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(accent.copy(alpha = .10f)),
                                contentAlignment = Alignment.Center) {
                                Icon(icon, null, Modifier.size(16.dp), tint = accent)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                Text(label, color = accent, fontSize = 10.sp, lineHeight = 14.sp, fontFamily = BodyFontFamily)
                                Text(value, fontFamily = LongFontFamily, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(17.dp), tint = accent)
                        }
                    }
                    Entry(Icons.AutoMirrored.Outlined.MenuBook, "Word of the Day", word.word) {
                        vm.navigate(ScreenRoute.WORD_OF_THE_DAY, word)
                    }
                    Entry(Icons.Outlined.School, "Today’s study", "${state.todayStudiedWords} of ${state.todayGoalWords} words") {
                        vm.navigate(ScreenRoute.STUDY_LISTS)
                    }
                }
            }
        }
    }
}
