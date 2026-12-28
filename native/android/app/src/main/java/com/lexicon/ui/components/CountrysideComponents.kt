package com.lexicon.ui.components

import com.lexicon.ui.theme.DarkDeep
import com.lexicon.ui.theme.DarkRule
import com.lexicon.ui.theme.DarkSelected
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.remember
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.R
import com.lexicon.ui.theme.BodyFontFamily
import com.lexicon.ui.theme.BrandGreen
import com.lexicon.ui.theme.CardSurface
import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkCard
import com.lexicon.ui.theme.DarkChipBorder
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DarkMutedForeground
import com.lexicon.ui.theme.DeepForest
import com.lexicon.ui.theme.DisplayFontFamily
import com.lexicon.ui.theme.LongFontFamily
import com.lexicon.ui.theme.OldWoodGold
import com.lexicon.ui.theme.SearchPillLight
import com.lexicon.ui.theme.WarmGrey

// At larger type sizes the path rises gently from the foot of the card.
internal fun Modifier.drawWithPaperHorizon(band: Dp) =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val horizon = (size.height - band.toPx()).coerceAtLeast(0f)
            drawRect(Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black),
                startY = (horizon - 12.dp.toPx()).coerceAtLeast(0f),
                endY = horizon + band.toPx() * .40f
            ), blendMode = BlendMode.DstIn)
        }

// Keep ink legible without painting an opaque rectangle over the paper grain.
// Stops are relative to the art frame, including its transparent margins.
internal fun Modifier.paperWash(clearUntil: Float, fullAt: Float) =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(Brush.horizontalGradient(
                clearUntil to Color.Transparent,
                (clearUntil + fullAt) / 2f to Color.Black.copy(alpha = .24f),
                fullAt to Color.Black
            ), blendMode = BlendMode.DstIn)
        }

@Composable
internal fun LibraryToolbar(
    title: String,
    isDark: Boolean,
    onHistoryClick: () -> Unit,
    subtitle: String = "",
    onLogoToggleTheme: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    showHistory: Boolean = true,
    bottomContent: (@Composable () -> Unit)? = null,
) {
    val ink = if (isDark) DarkForeground else DeepForest
    val accent = if (isDark) DarkAccent else BrandGreen
    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
        com.lexicon.ui.screens.IndexBar(title, subtitle, accent, ink, leading = {
            if (onBack != null) {
                androidx.compose.material3.IconButton(onClick = onBack, modifier = Modifier.testTag("reading-back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = accent)
                }
            } else if (onLogoToggleTheme != null) {
                androidx.compose.material3.IconButton(onClick = onLogoToggleTheme) {
                    Icon(if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        if (isDark) "Use light theme" else "Use dark theme", tint = accent)
                }
            }
        }) {
            if (showHistory) androidx.compose.material3.IconButton(onClick = onHistoryClick) {
                Icon(Icons.Outlined.History, "History", tint = accent)
            }
        }
        bottomContent?.invoke()
    }
}

/**
 * CountrysideSearchPill — Elevated warm parchment capsule search bar supporting live typing,
 * clear button, camera/mic, or filter sliders icon.
 */
@Composable
fun CountrysideSearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isDark: Boolean,
    onSubmit: () -> Unit = {},
    showCameraMic: Boolean = false,
    showFilter: Boolean = false,
    showMicOnly: Boolean = false,
    onFilterClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    onCaptureRequest: (String) -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val bg = if (isDark) com.lexicon.ui.theme.DarkDeep else SearchPillLight
    val border = if (isDark) DarkRule else OldWoodGold.copy(alpha = 0.22f)
    val iconTint = if (isDark) DarkAccent else DeepForest.copy(alpha = 0.65f)
    val textColor = if (isDark) DarkForeground else DeepForest
    val placeholderColor = if (isDark) DarkMutedForeground else Color(0xFF947650)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!isDark) {
                    Modifier.shadow(
                        elevation = 4.dp,
                        shape = RoundedCornerShape(50),
                        ambientColor = DeepForest.copy(alpha = 0.12f),
                        spotColor = DeepForest.copy(alpha = 0.12f),
                    )
                } else Modifier
            )
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .heightIn(min = 48.dp)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )

        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = placeholderColor,
                    style = TextStyle(fontFamily = BodyFontFamily, fontSize = 13.sp),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = BodyFontFamily,
                    fontSize = 13.5.sp,
                    lineHeight = 24.sp,
                    lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None),
                    color = textColor,
                ),
                cursorBrush = SolidColor(if (isDark) DarkAccent else BrandGreen),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }

        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (isDark) DarkChipBorder else OldWoodGold.copy(alpha = 0.27f))
                    .clickable(role = Role.Button) { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Clear",
                    tint = textColor,
                    modifier = Modifier.size(12.dp),
                )
            }
        }

        if (showCameraMic) {
            Icon(Icons.Outlined.CameraAlt, contentDescription = "Scan word", tint = iconTint,
                modifier = Modifier.size(17.dp).clickable(role = Role.Button) { onCaptureRequest("camera") })
            Icon(Icons.Outlined.Mic, contentDescription = "On-device voice search", tint = iconTint,
                modifier = Modifier.size(17.dp).clickable(role = Role.Button) { onCaptureRequest("voice") })
        } else if (showMicOnly) {
            Icon(
                Icons.Outlined.Mic,
                contentDescription = "On-device voice search",
                tint = iconTint,
                modifier = Modifier.size(26.dp).clickable(role = Role.Button) { onCaptureRequest("voice") },
            )
        }

        if (showFilter) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(border),
            )
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Filter",
                tint = iconTint,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(role = Role.Button) { onFilterClick() },
            )
        }
    }
}

/**
 * CountrysideFilterPills — Horizontal filter chip row ("All" solid forest green + outlined cream pills).
 */
@Composable
fun CountrysideFilterPills(
    items: List<Pair<String, ImageVector?>>,
    selected: String,
    isDark: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.fontScale < 1.2f
    Row(
        modifier = modifier.horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (label, icon) ->
            val active = label == selected
            val bg = when {
                active && isDark -> DarkSelected
                active -> BrandGreen
                isDark -> DarkCard
                else -> Color.Transparent
            }
            val fg = when {
                active && isDark -> DarkForeground
                active -> Color.White
                isDark -> DarkForeground.copy(alpha = 0.88f)
                else -> DeepForest.copy(alpha = 0.86f)
            }
            val border = if (isDark && active) DarkAccent else if (active) Color.Transparent else if (isDark) DarkChipBorder else DeepForest.copy(alpha = 0.12f)

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(bg)
                    .border(1.dp, border, CircleShape)
                    .clickable(role = Role.Tab) { onSelect(label) }
                    .padding(horizontal = if (compact) 9.dp else 13.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
                }
                Text(
                    text = if (label == "Favorites") "Favourites" else label,
                    color = fg,
                    style = TextStyle(
                        fontFamily = BodyFontFamily,
                        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                        fontSize = if (compact) 10.5.sp else 11.5.sp,
                    ),
                )
            }
        }
    }
}

/**
 * BotanicalSectionTitle — Playfair Display title with botanical olive sprig + optional right action ("View all →" or "Clear All").
 */
@Composable
fun BotanicalSectionTitle(
    title: String,
    isDark: Boolean,
    sprigAfterTitle: Boolean = false,
    actionLabel: String? = "View all",
    isClearAction: Boolean = false,
    onAction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val titleColor = if (isDark) DarkForeground else DeepForest
    val sprigColor = if (isDark) DarkAccent else OldWoodGold
    val actionColor = if (isDark) DarkAccent else DeepForest.copy(alpha = 0.76f)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!sprigAfterTitle) {
                LeafSprig(color = sprigColor, modifier = Modifier.size(16.dp))
            }
            Text(
                text = title,
                color = titleColor,
                style = TextStyle(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 18.sp,
                    letterSpacing = (-0.2).sp,
                ),
            )
            if (sprigAfterTitle) {
                LeafSprig(color = sprigColor, modifier = Modifier.size(16.dp))
            }
        }

        if (actionLabel != null) {
            Row(
                modifier = Modifier
                    .clickable(role = Role.Button) { onAction() }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = actionLabel,
                    color = actionColor,
                    style = TextStyle(fontFamily = BodyFontFamily, fontSize = 11.sp),
                )
                Icon(
                    imageVector = if (isClearAction) Icons.Outlined.DeleteOutline else Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    tint = actionColor,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}
