package com.lexicon.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.random.Random

/** One sheet behind both the header and the scrolling content. Grain stays
 * still during scroll, and is only recalculated when the viewport changes. */
internal fun Modifier.folioPaper(night: Boolean, contrast: Boolean): Modifier {
    if (night) return this // RootScreen supplies one continuous night surface behind the dock.
    if (contrast) return background(Color(0xfffff7ea))
    return drawWithCache {
        val paper = Brush.radialGradient(
            listOf(Color(0xfffff6e7), Color(0xffffefd9), Color(0xfffbe5c5)),
            center = Offset(size.width * .39f, size.height * .36f),
            radius = maxOf(size.width, size.height) * .78f,
        )
        val seed = Random(319)
        val grain = FloatArray((size.width * size.height / 40).toInt().coerceAtMost(42000) * 2) {
            seed.nextFloat() * (if (it % 2 == 0) size.width else size.height)
        }
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x107f531c
            strokeWidth = density * .69f
            strokeCap = Paint.Cap.ROUND
        }
        onDrawBehind {
            drawRect(paper)
            drawIntoCanvas { it.nativeCanvas.drawPoints(grain, pen) }
        }
    }
}
