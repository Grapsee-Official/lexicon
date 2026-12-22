package com.lexicon.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale

/** Blend only the edges of the painting. Leave the page and foreground controls opaque. */
internal fun Modifier.featherWatercolor(
    top: Float = .1f,
    bottom: Float = .15f,
    left: Float = 0f,
    right: Float = 0f,
) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
    fun stops(start: Float, end: Float) = buildList {
        if (start > 0f) {
            add(0f to Color.Transparent)
            add(start * .42f to Color.Black.copy(alpha = .32f))
        }
        add(start to Color.Black)
        add(1f - end to Color.Black)
        if (end > 0f) {
            add(1f - end * .42f to Color.Black.copy(alpha = .32f))
            add(1f to Color.Transparent)
        }
    }.toTypedArray()
    val vertical = Brush.verticalGradient(*stops(top, bottom))
    val horizontal = if (left > 0 || right > 0) Brush.horizontalGradient(*stops(left, right)) else null
    onDrawWithContent {
        drawContent()
        drawRect(vertical, blendMode = BlendMode.DstIn)
        horizontal?.let { drawRect(it, blendMode = BlendMode.DstIn) }
    }
}

/** Size the mask to the fitted illustration, including when the parent is much wider. */
@Composable
internal fun WatercolorScene(
    painter: Painter,
    modifier: Modifier,
    alignment: Alignment = Alignment.CenterEnd,
    left: Float = .2f,
    right: Float = 0f,
) {
    Box(modifier, contentAlignment = alignment) {
        Image(painter, null, Modifier
            .aspectRatio(painter.intrinsicSize.width / painter.intrinsicSize.height)
            .featherWatercolor(left = left, right = right), contentScale = ContentScale.Fit)
    }
}
