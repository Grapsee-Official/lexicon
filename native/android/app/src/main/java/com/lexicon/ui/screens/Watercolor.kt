package com.lexicon.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lexicon.R.drawable as Art
import kotlin.math.roundToInt

// Only library, Explore and the existing Home subjects use paintings.
private val Moon.day: Int
    get() = when (this) {
        Moon.Garden -> Art.paint_light_study_hero
        Moon.Meadow -> Art.paint_light_detail_meadow
        Moon.Willow -> Art.paint_light_study_quote
        Moon.Library -> Art.wash_library
        Moon.Globe -> Art.wash_atlas
        Moon.Robin -> Art.paint_light_study_books
        Moon.Nib -> Art.paint_light_notes_quill
        Moon.Lavender -> Art.paint_light_study_vocab
        Moon.Leaf -> Art.paint_light_notes_flowers
        else -> Art.paint_light_explore_hero
    }

@Composable
internal fun daylightSubject(scene: Moon): Painter = painterResource(scene.day)

@Composable
internal fun Folio.Illustration(scene: Moon, mod: Modifier, ratio: Float? = null, left: Float = .19f) {
    if (night) Nocturne(scene, mod, ratio, left)
    else Image(painterResource(scene.day), null, if (ratio == null) mod else mod.aspectRatio(ratio),
        alpha = if (s.quietArtwork) .45f else 1f)
}

@Composable
internal fun Folio.HeaderWash(mod: Modifier, wide: Boolean) {
    if (night) NightLandscape(Moon.Library, mod, s.quietArtwork, wide)
    else PaintedHeading(painterResource(Art.wash_library), mod, wide, s.quietArtwork)
}

@Composable
private fun PaintedHeading(
    art: Painter, mod: Modifier, wide: Boolean, quiet: Boolean,
) {
    BoxWithConstraints(mod) {
        // Leave room for the translucent sky behind the system inset and let the
        // lowest brush strokes run beneath the search field's paper shadow.
        val rise = minOf(maxWidth * .065f, 22.dp)
        val bleed = minOf(maxWidth * .052f, 18.dp)
        val height = maxHeight + rise + bleed
        Canvas(Modifier.matchParentSize().wrapContentSize(Alignment.TopStart, unbounded = true)
            .offset(y = -rise).size(maxWidth, height).graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = if (quiet) .42f else 1f
            }) {
            val w = size.width
            val h = size.height
            val ratio = art.intrinsicSize.width / art.intrinsicSize.height
            val width = minOf(w * (if (wide) .84f else .95f), h * ratio)
            val high = width / ratio
            translate(w - width, (h - high) * .78f) {
                scale(-1f, 1f, Offset(width / 2, high / 2)) {
                    with(art) { draw(Size(width, high)) }
                }
            }
            // Keep the ink behind long subtitle lines light. The sky and
            // near meadow can still flow all the way under the title margin.
            drawRect(Brush.horizontalGradient(
                .33f to Color.Transparent,
                .46f to Color.Black.copy(.16f),
                .54f to Color.Black.copy(.6f),
                .63f to Color.Black
            ), blendMode = BlendMode.DstIn)
            drawImage(if (wide) NightWash.extended else NightWash.standard,
                dstSize = IntSize(w.roundToInt(), h.roundToInt()), blendMode = BlendMode.DstIn)
        }
    }
}
