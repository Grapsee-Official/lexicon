package com.lexicon.ui.screens

import androidx.compose.material3.MaterialTheme
import com.lexicon.ui.theme.DarkBackground
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DarkPrimary
import android.media.MediaPlayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lexicon.R
import kotlinx.coroutines.delay
import kotlin.math.*

internal const val APPROACH_MS = 5400L
internal enum class GuildView { ROAD, DOOR, NELL, LETTER, KIT }

/** Keep the same track across dialogue changes. Release it when Explore leaves the foreground. */
@Composable
internal fun GuildAmbience(outdoors: Boolean, onError: () -> Unit) {
    val context = LocalContext.current
    val failed by rememberUpdatedState(onError)
    DisposableEffect(outdoors, context) {
        val track = if (outdoors) R.raw.alder_brook else R.raw.alder_study
        val player = runCatching { MediaPlayer.create(context, track) }.getOrNull()
        if (player == null) failed() else {
            player.setOnErrorListener { _, _, _ -> failed(); true }
            runCatching {
                player.isLooping = true
                player.start()
            }.onFailure { failed() }
        }
        onDispose { player?.release() }
    }
}

/** The paintings stay intact. Only the road camera, reflected light and airborne dust move. */
@Composable
internal fun GuildStage(
    view: GuildView, active: Boolean, elapsed: Long, panelTop: Float, modifier: Modifier,
    record: GuildRecord, choose: (Boolean, Int) -> Unit,
) {
    if (view == GuildView.KIT) {
        KitPainting(modifier, panelTop, record, choose)
        return
    }
    val outside = view == GuildView.ROAD || view == GuildView.DOOR
    val art = ImageBitmap.imageResource(if (outside) R.drawable.guild_road else R.drawable.guild_nell)
    val clock = remember(outside) { mutableLongStateOf(0) }
    LaunchedEffect(active, view) {
        if (active) {
            val start = withFrameMillis { it }
            val previous = clock.longValue
            while (true) {
                withFrameMillis { clock.longValue = previous + it - start }
                delay(if (view == GuildView.ROAD) 24L else 64L)
            }
        }
    }
    val startAt = remember(view, active) { clock.longValue - elapsed }
    Canvas(modifier.clipToBounds().background(Color(0xFF412A1C))) {
        val w = size.width
        val h = size.height
        val t = clock.longValue / 1000f
        val fraction = if (view == GuildView.ROAD)
            ((clock.longValue - startAt) / APPROACH_MS.toFloat()).coerceIn(0f, 1f) else 1f
        val push = fraction * fraction * (3 - 2 * fraction)
        val top = panelTop.takeIf { it > 0f }?.coerceAtMost(h) ?: h
        val close = view == GuildView.LETTER
        val zoom = if (outside) 1f + .095f * push else if (close) 1.13f else 1f
        val scale = max(w / art.width, h / art.height) * zoom
        val x = (w - art.width * scale) * if (outside || close) .8f else .45f
        val y = when {
            outside -> (h - art.height * scale) * .24f
            close -> top * .56f - 1400f * scale
            else -> min(0f, top * .58f - 490f * scale)
        }.coerceIn(min(0f, (if (close) top else h) - art.height * scale), 0f)
        withTransform({ translate(x, y); scale(scale, scale, Offset.Zero) }) {
            drawImage(art)
            if (outside) {
                val door = Offset(751f, 457f)
                drawCircle(Brush.radialGradient(listOf(Color(0x55FFBC51), Color.Transparent), door, 59f),
                    59f, door, alpha = .83f + .14f * sin(t * 2.4f))
                for (i in 0..30) {
                    val phase = i * 5.13f + t * (1.4f + i % 3 * .22f)
                    val sx = 502f + i * 73 % 366 + 6f * sin(phase)
                    val sy = 892f + (sx - 502f) / 9f + i * 13 % 40
                    val glint = max(0f, sin(phase))
                    drawLine(Color(0xFFFFE6B1), Offset(sx, sy), Offset(sx + 14f * glint, sy - 1),
                        2.2f, alpha = glint * .7f, cap = StrokeCap.Round)
                }
            } else {
                for (i in 0..27) {
                    val phase = i * 2.73f + t * .56f
                    val cx = 616f + i * 79 % 260 + cos(phase) * 13
                    val cy = (i * 139 + t * (5 + i % 6)) % 1540f
                    drawCircle(Color(0xFFFFEDBD), 1.4f + i % 3, Offset(cx, cy), alpha = .24f + .23f * sin(phase))
                }
            }
        }
        if (close) {
            val edge = y + art.height * scale
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF412A1C)),
                startY = edge - 75.dp.toPx(), endY = edge))
        }
    }
}

/** Both the painting and its six touch targets use the same scale, including on short phones. */
@Composable
private fun KitPainting(modifier: Modifier, panelTop: Float, record: GuildRecord, choose: (Boolean, Int) -> Unit) {
    val night = MaterialTheme.colorScheme.background == DarkBackground
    val art = ImageBitmap.imageResource(R.drawable.guild_kit)
    BoxWithConstraints(modifier.clipToBounds().background(Color(0xFF372419))) {
        val height = panelTop.takeIf { it > 0f } ?: constraints.maxHeight.toFloat()
        val w = min(constraints.maxWidth.toFloat(), height / 1.04f)
        val h = w * art.height / art.width
        val left = (constraints.maxWidth - w) / 2
        val top = (height - h * .78f).coerceAtMost(0f)
        Canvas(Modifier.fillMaxSize()) {
            withTransform({ translate(left, top); scale(w / art.width, w / art.width, Offset.Zero) }) {
                drawImage(art)
            }
        }
        val points = listOf(.19f to .35f, .46f to .35f, .70f to .35f, .18f to .66f, .56f to .68f, .87f to .48f)
        points.forEachIndexed { i, (x, y) ->
            val cloak = i < 3
            val index = i % 3
            val label = if (cloak) AlderRoad.cloaks[index] + " cloak" else AlderRoad.gear[index]
            val selected = index == (if (cloak) record.cloth else record.gear)
            Box(Modifier.absoluteOffset {
                androidx.compose.ui.unit.IntOffset((left + w*x).roundToInt() - 24.dp.roundToPx(),
                    (top + h*y).roundToInt() - 24.dp.roundToPx())
            }.size(48.dp).semantics { contentDescription = label }
                .selectable(selected, role = Role.RadioButton) { choose(cloak, index) }, contentAlignment = Alignment.Center) {
                if (selected) Icon(Icons.Outlined.Check, null,
                    Modifier.size(25.dp).background(if (night) DarkForeground else Color(0xF5FFF3D9), CircleShape).padding(4.dp), tint = if (night) DarkPrimary else Color(0xFF234D42))
                else Box(Modifier.size(10.dp).background(if (night) DarkForeground.copy(.78f) else Color(0xC3FFF3D9), CircleShape))
            }
        }
    }
}

@Composable
internal fun LetterDetail() {
    val art = ImageBitmap.imageResource(R.drawable.guild_nell)
    Canvas(Modifier.fillMaxWidth().aspectRatio(3.1f).clipToBounds()) {
        val scale = size.width / art.width
        withTransform({ translate(0f, size.height / 2 - 1410 * scale); scale(scale, scale, Offset.Zero) }) {
            drawImage(art)
        }
    }
}
