package com.lexicon.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lexicon.ui.theme.*
import kotlin.math.*

/**
 * A soft, irregular transition from the title area to the landscape. The distant sky and foreground
 * can reach further left than the busy middle. Coordinates are relative to the entire page, not to
 * an image frame.
 */
internal fun landscapeOpacity(x: Float, y: Float, grain: Float, wideTitle: Boolean): Float {
    val distance = abs(y - .51f)
    val front = transition(.17f, .42f, distance)
    val start = (if (wideTitle) .445f else .328f) - front * .19f + grain * .075f
    val left = transition(start, start + .24f, x)
    val foot = 1f - transition(.785f + grain * .045f, .985f, y)
    val sky = transition(0f, .12f, y)
    val corner = transition(.72f, .88f, x) * (1f - transition(.18f, .40f, y))
    return left * sky * foot * (1f - .81f * corner)
}

private fun transition(a: Float, b: Float, v: Float): Float {
    val t = ((v - a) / (b - a)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// A small, reusable noise field gives the ink wash an organic contour.
// Draw it once, then scale it on the GPU along with the header.
private object NightWash {
    private const val W = 256
    private const val H = 128
    private val grain =
        FloatArray(W * H).also { field ->
            val random = kotlin.random.Random(317)
            for (step in listOf(32, 16, 8, 4, 2, 1)) {
                val stride = W / step + 1
                val values = FloatArray(stride * (H / step + 1)) { random.nextFloat() - .5f }
                for (y in 0 until H) for (x in 0 until W) {
                    val i = y / step * stride + x / step
                    val dx = (x % step).toFloat() / step
                    val dy = (y % step).toFloat() / step
                    val top = values[i] * (1 - dx) + values[i + 1] * dx
                    val bottom = values[i + stride] * (1 - dx) + values[i + stride + 1] * dx
                    field[y * W + x] += (top * (1 - dy) + bottom * dy) * sqrt(step / 32f)
                }
            }
        }

    private fun layer(color: Color, opacity: (Float, Float, Float) -> Float): ImageBitmap {
        val rgb = color.toArgb() and 0xffffff
        val pixels =
            IntArray(W * H) { i ->
                val a = opacity((i % W) / (W - 1f), (i / W) / (H - 1f), grain[i]).coerceIn(0f, 1f)
                rgb or ((a * 255).roundToInt() shl 24)
            }
        return Bitmap.createBitmap(pixels, W, H, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    val sky by lazy {
        layer(DarkSecondary) { x, y, n ->
            val cloud = 1f - abs(y - .35f + n * .14f) * 1.55f
            val light = 1f - abs(x - .63f) * 1.12f
            (.36f + n * .38f) *
                cloud.coerceAtLeast(0f) *
                light *
                transition(0f, .16f, y) *
                (1 - transition(.62f, .93f, y))
        }
    }
    val standard by lazy { layer(Color.Black) { x, y, n -> landscapeOpacity(x, y, n, false) } }
    val extended by lazy { layer(Color.Black) { x, y, n -> landscapeOpacity(x, y, n, true) } }
}

@Composable
internal fun NightLandscape(
    scene: Moon,
    mod: Modifier,
    quiet: Boolean = false,
    wideTitle: Boolean = false,
    longHeading: Boolean = false,
) {
    val painting = scene.painter()
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(mod) {
        // Only the paint extends behind system bars and the next control.
        // The measured height, text and touch bounds stay in their normal flow.
        val rise = minOf(inset, maxWidth * .075f)
        val bleed = minOf(maxWidth * .055f, 26.dp)
        val height = maxHeight + rise + bleed
        Box(
            Modifier.matchParentSize()
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .offset(y = -rise)
                .size(maxWidth, height)
        ) {
            if (!quiet)
                Canvas(Modifier.matchParentSize()) {
                    drawImage(
                        NightWash.sky,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    )
                    val w = size.width
                    val h = size.height
                    for (i in 0..109) {
                        val x = ((i * 317 + 83) % 997) / 997f
                        val y = ((i * i * 17 + i * 163 + 7) % 941) / 941f
                        if (y > .78f || (x < .44f && y in 0.27f..0.71f)) continue
                        val p = Offset(x * w, y * h)
                        val bright = i % 9 == 0
                        val tint = if (bright) DarkHighlight else DarkForeground
                        if (bright)
                            drawCircle(
                                Brush.radialGradient(
                                    listOf(tint.copy(.18f), Color.Transparent),
                                    p,
                                    w * .014f,
                                ),
                                w * .014f,
                                p,
                            )
                        drawCircle(
                            tint.copy(if (bright) .87f else .41f),
                            w * (if (bright) .00195f else .0011f),
                            p,
                        )
                    }
                }
            Canvas(
                Modifier.matchParentSize().graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = if (quiet) .37f else 1f
                }
            ) {
                // The full scene fits from the sky to the foreground. The
                // continuous mask spans the page, leaving the right edge open.
                val w = size.width
                val h = size.height
                val ratio = painting.intrinsicSize.width / painting.intrinsicSize.height
                val artWidth = min(w * (if (wideTitle) .775f else .84f), h * ratio)
                val artHeight = artWidth / ratio
                val top = (h - artHeight) * .65f
                translate(w - artWidth, top) {
                    // On these plates the focal object would sit under the copy.
                    // Orient the illustration alone so it remains in the clear.
                    val direction = if (scene.subjectAtLeft) -1f else 1f
                    scale(direction, 1f, Offset(artWidth / 2, artHeight / 2)) {
                        with(painting) { draw(Size(artWidth, artHeight)) }
                    }
                }
                // In tall word details the fitted art starts below the page edge.
                // Feather within its own bounds too so there is never a straight seam.
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        .095f to Color.Black,
                        .9f to Color.Black,
                        1f to Color.Transparent,
                        startY = top,
                        endY = top + artHeight,
                    ),
                    blendMode = BlendMode.DstIn,
                )
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.Black),
                        startX = w - artWidth,
                        endX = w - artWidth * .78f,
                    ),
                    blendMode = BlendMode.DstIn,
                )
                // Some secondary pages reserve most of the width for a long heading.
                if (longHeading) {
                    drawRect(
                        Brush.radialGradient(
                            0f to Color.Black.copy(.25f),
                            .53f to Color.Black.copy(.32f),
                            1f to Color.Black,
                            center = Offset(w * .62f, h * .51f),
                            radius = w * .33f,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
                drawImage(
                    if (wideTitle) NightWash.extended else NightWash.standard,
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
}

// The light banners carry a landscape all the way to the card outline.
// Keep their live labels and controls above the same continuous wash at night.
@Composable
internal fun Folio.NightInset(scene: Moon, mod: Modifier) {
    val art = scene.painter()
    Canvas(
        mod.graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            alpha = if (s.quietArtwork) .38f else 1f
        }
    ) {
        val w = size.width
        val h = size.height
        val width = minOf(w * .64f, h * art.intrinsicSize.width / art.intrinsicSize.height)
        val height = width * art.intrinsicSize.height / art.intrinsicSize.width
        val start = w - width
        val top = (h - height) * .5f
        drawRect(
            Brush.radialGradient(
                listOf(DarkSecondary.copy(.58f), Color.Transparent),
                center = Offset(w * .69f, h * .46f),
                radius = w * .52f,
            )
        )
        translate(start, top) { with(art) { draw(Size(width, height)) } }
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Transparent,
                .43f to Color.Transparent,
                .55f to Color.Black.copy(.46f),
                .68f to Color.Black,
                .95f to Color.Black,
                1f to Color.Black.copy(.42f),
            ),
            blendMode = BlendMode.DstIn,
        )
        drawRect(
            Brush.horizontalGradient(
                listOf(Color.Transparent, Color.Black),
                startX = start,
                endX = start + width * .22f,
            ),
            blendMode = BlendMode.DstIn,
        )
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                .09f to Color.Black,
                .91f to Color.Black,
                1f to Color.Transparent,
                startY = top,
                endY = top + height,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
}

private val Moon.subjectAtLeft: Boolean
    get() =
        when (this) {
            Moon.Library,
            Moon.Atlas,
            Moon.Satchel,
            Moon.Robin,
            Moon.Progress,
            Moon.Planner,
            Moon.Quill,
            Moon.Cottage,
            Moon.Study,
            Moon.Journal,
            Moon.Ink,
            Moon.Lantern,
            Moon.Roses,
            Moon.Post,
            Moon.Shop,
            Moon.Manor -> true
            else -> false
        }

/** Paint under the clock at the top, then shield system icons as content scrolls beneath them. */
internal fun Modifier.nightScroll(scroll: ScrollState, inset: Dp): Modifier =
    drawWithContent {
            drawContent()
            if (scroll.value > 0 && inset > 0.dp) {
                val height = inset.toPx()
                drawRect(
                    DarkDeep,
                    size = Size(size.width, height),
                    alpha = (scroll.value / height).coerceAtMost(1f),
                )
            }
        }
        .verticalScroll(scroll)
        .statusBarsPadding()
