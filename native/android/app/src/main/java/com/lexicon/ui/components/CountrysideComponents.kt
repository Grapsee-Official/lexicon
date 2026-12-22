package com.lexicon.ui.components

import com.lexicon.ui.screens.Moon
import com.lexicon.ui.screens.NightLandscape
import com.lexicon.ui.screens.nightSubject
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
import com.lexicon.ui.theme.DarkSage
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
fun CountrysidePainting(
    painter: Painter,
    modifier: Modifier = Modifier,
    fadeLeft: Float = .12f,
    fadeBottom: Float = .08f,
    alignment: Alignment = Alignment.BottomEnd,
) {
    if (fadeLeft <= 0f && fadeBottom <= 0f) {
        Image(painter, null, modifier, contentScale = ContentScale.Fit, alignment = alignment)
        return
    }
    Image(painter, null, modifier.graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    }.drawWithContent {
        drawContent()
        val intrinsic = painter.intrinsicSize
        // Asynchronous vector preparation starts with a transparent ColorPainter.
        // Size.Unspecified has no readable width or height.
        if (intrinsic == Size.Unspecified || size.width <= 0f || size.height <= 0f) return@drawWithContent
        val scale = if (intrinsic.width.isFinite() && intrinsic.height.isFinite() &&
            intrinsic.width > 0f && intrinsic.height > 0f) {
            minOf(size.width / intrinsic.width, size.height / intrinsic.height)
        } else 1f
        val paintedWidth = if (intrinsic.width.isFinite() && intrinsic.width > 0f)
            (intrinsic.width * scale).coerceAtMost(size.width) else size.width
        val paintedHeight = if (intrinsic.height.isFinite() && intrinsic.height > 0f)
            (intrinsic.height * scale).coerceAtMost(size.height) else size.height
        if (fadeLeft > 0f && paintedWidth > 0f) {
            val left = size.width - paintedWidth
            drawRect(Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color.Black),
                startX = left, endX = left + paintedWidth * fadeLeft
            ), blendMode = BlendMode.DstIn)
        }
        if (fadeBottom > 0f && paintedHeight > 0f) {
            drawRect(Brush.verticalGradient(
                colors = listOf(Color.Black, Color.Transparent),
                startY = size.height - paintedHeight * fadeBottom, endY = size.height
            ), blendMode = BlendMode.DstIn)
        }
    }, contentScale = ContentScale.Fit, alignment = alignment)
}

@Composable
fun resolveCountrysideDrawable(baseName: String, isDark: Boolean, scene: String? = null): Painter =
    com.lexicon.ui.screens.folioPainter(listOfNotNull(scene, baseName).joinToString("-"), isDark)

@Composable
fun CountrysideHeroHeader(
    title: String,
    subtitle: String,
    illustrationBase: String,
    isDark: Boolean,
    onHistoryClick: () -> Unit,
    onLogoToggleTheme: () -> Unit = {},
    heroHeight: Dp = 146.dp,
    onBack: (() -> Unit)? = null,
    showHistory: Boolean = true,
    frontispiece: String? = null,
    showPainting: Boolean = true,
    bottomContent: (@Composable () -> Unit)? = null,
) {
    val ink = if (isDark) DarkForeground else DeepForest
    val accent = if (isDark) DarkAccent else BrandGreen
    val painted = showPainting && !com.lexicon.ui.theme.LocalQuietArtwork.current
    val art = when {
        frontispiece != null && frontispiece != "panorama" -> frontispiece
        title == "Notes" -> "books"
        title == "Quick Templates" -> "bridge"
        else -> illustrationBase
    }
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
    ) {
        val inset = maxWidth * .045f
        val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val height = if (painted) (maxWidth * .34f).coerceIn(100.dp, heroHeight) else 76.dp
        val compact = title.length > 18 || scale > 1.35f
        val titleSize = (maxWidth.value * (if (compact) .048f else .059f)).coerceIn(18f, 28f)
        Column {
            Box(Modifier.fillMaxWidth().heightIn(min = height)) {
                if (painted && isDark) {
                    val scene = when (title) {
                        "Collections" -> Moon.Garden
                        "Notes" -> Moon.Ink
                        "Quick Templates" -> Moon.Quill
                        "Draft Editor" -> Moon.Journal
                        "Camera Translator" -> Moon.Study
                        "Document Translation Import" -> Moon.Library
                        "Conversation Translator" -> Moon.Post
                        else -> nightSubject(art)
                    }
                    NightLandscape(
                        scene, Modifier.fillMaxWidth().height(height),
                        wideTitle = true, longHeading = compact,
                    )
                } else if (painted) {
                    WatercolorScene(com.lexicon.ui.screens.folioPainter(art, isDark),
                        Modifier.align(Alignment.BottomEnd).fillMaxWidth(.66f).height(height),
                        alignment = Alignment.BottomEnd, left = if (compact) .64f else .43f)
                }
                Column(Modifier.align(Alignment.CenterStart)
                    .fillMaxWidth(if (!painted || compact) .81f else .58f)
                    .padding(start = inset, top = 12.dp, bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                            Box(Modifier.size(34.dp).testTag("reading-back").clickable(role = Role.Button, onClick = onBack),
                                contentAlignment = Alignment.CenterStart) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = accent)
                            }
                        } else {
                            LeafSprig(Modifier.size(28.dp).clickable(role = Role.Button, onClick = onLogoToggleTheme))
                        }
                        Text(title, color = accent, fontFamily = LongFontFamily,
                            fontSize = titleSize.sp, lineHeight = (titleSize * 1.12f).sp)
                    }
                    if (subtitle.isNotBlank()) Text(subtitle, Modifier.padding(top = 5.dp, end = 5.dp),
                        color = ink, fontFamily = LongFontFamily, fontSize = 12.sp, lineHeight = 16.sp)
                }
                if (showHistory) {
                    Box(Modifier.align(Alignment.TopEnd).padding(end = 7.dp).size(44.dp)
                        .clip(CircleShape).background(if (isDark) DarkCard.copy(.8f) else CardSurface.copy(.8f))
                        .clickable(role = Role.Button, onClick = onHistoryClick),contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.History, "History", Modifier.size(20.dp), tint = accent)
                    }
                }
            }
            bottomContent?.invoke()
        }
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
    val bg = if (isDark) DarkCard.copy(alpha = 0.96f) else SearchPillLight
    val border = if (isDark) DarkChipBorder else OldWoodGold.copy(alpha = 0.22f)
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
            .heightIn(min = 42.dp)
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
                active && isDark -> DarkAccent
                active -> BrandGreen
                isDark -> DarkCard
                else -> Color.Transparent
            }
            val fg = when {
                active && isDark -> Color(0xFF0E131B)
                active -> Color.White
                isDark -> DarkForeground.copy(alpha = 0.88f)
                else -> DeepForest.copy(alpha = 0.86f)
            }
            val border = if (active) Color.Transparent else if (isDark) DarkChipBorder else DeepForest.copy(alpha = 0.12f)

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

/**
 * CountrysideQuoteBanner — Panoramic English village / stone bridge / stacked books quote banner
 * with unified "— Lexora —" literary attribution.
 */
@Composable
fun CountrysideQuoteBanner(
    quote: String,
    attribution: String = "Lexora",
    illustrationBase: String = "ill_banner_bridge",
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val cardBg = if (isDark) DarkCard.copy(alpha = .32f) else Color.Transparent
    val border = if (isDark) DarkChipBorder else OldWoodGold.copy(alpha = .27f)
    val quoteColor = if (isDark) DarkForeground else Color(0xFF243B37)
    val attrColor = if (isDark) DarkAccent else Color(0xFF657D5A)
    val scene = when (quote) {
        "A collection of words is a collection of worlds." -> "collections-quote"
        "A well-written note is a small step towards wisdom." -> "notes-quote"
        "Knowledge is a journey, not a destination." -> "study-quote"
        "Better words. A brighter mind." -> "templates-quote"
        "A word is a doorway to a bigger world." -> "search-quote"
        "Words are doors to new worlds." -> "dictionary-books"
        "Sometimes, the best things in life are found by chance." -> "detail-quote"
        "Discover the beauty in every word." -> "result-quote"
        else -> null
    }
    val resId = resolveCountrysideDrawable(illustrationBase, isDark, scene)
    val approved = true
    val shape = RoundedCornerShape(16.dp)
    val fontScale = androidx.compose.ui.platform.LocalConfiguration.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth
        val ratio = when (scene) {
            "search-quote" -> .30f
            "detail-quote" -> .203f
            "dictionary-books" -> .27f
            "result-quote" -> .24f
            "study-quote" -> .232f
            else -> .245f
        }
        val bannerHeight = (width * ratio).coerceIn(64.dp, 180.dp)
        val stacked = fontScale >= 1.3f || width.value / fontScale.coerceAtLeast(1f) < 260f
        val painter = resId
        val copy: @Composable (Modifier) -> Unit = { position ->
            Column(position, horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                Text("“$quote”", color = quoteColor,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = TextStyle(fontFamily = LongFontFamily, fontStyle = FontStyle.Italic,
                        fontSize = (width.value * .041f).coerceIn(12f, 22f).sp,
                        lineHeight = (width.value * .051f).coerceIn(16f, 28f).sp))
                Text("— $attribution —", color = attrColor,
                    style = TextStyle(fontFamily = LongFontFamily, fontSize = 11.sp))
            }
        }
        val surface = Modifier.fillMaxWidth().clip(shape).background(cardBg).border(1.dp, border, shape)
        if (stacked) {
            Column(surface) {
                copy(Modifier.fillMaxWidth().padding(16.dp))
                Image(painter, null, Modifier.fillMaxWidth().height((width * .36f).coerceIn(90.dp, 180.dp)),
                    contentScale = ContentScale.Fit, alignment = Alignment.BottomEnd)
            }
        } else {
            Box(surface.heightIn(min = bannerHeight)) {
                Box(Modifier.matchParentSize(), contentAlignment = Alignment.BottomEnd) {
                    CountrysidePainting(painter,
                        Modifier.fillMaxWidth(.67f).fillMaxHeight().paperWash(.25f, .52f),
                        fadeLeft = if (approved) 0f else .24f, fadeBottom = 0f)
                }
                if (!approved) LeafSprig(color = attrColor.copy(alpha = .62f),
                    modifier = Modifier.align(Alignment.BottomStart).padding(5.dp).size((width * .10f).coerceIn(24.dp, 48.dp)))
                copy(Modifier.align(Alignment.CenterStart).fillMaxWidth(.55f)
                    .padding(start = 19.dp, end = 5.dp, top = 6.dp, bottom = 6.dp))
            }
        }
    }
}
