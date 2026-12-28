package com.lexicon.ui.screens

import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkCard
import com.lexicon.ui.theme.DarkHighlight
import com.lexicon.ui.theme.DarkMutedForeground
import com.lexicon.ui.theme.DarkPrimary
import com.lexicon.ui.theme.DarkRule
import com.lexicon.ui.theme.DarkSecondary
import com.lexicon.ui.theme.DarkSelected
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.*
import kotlin.random.Random

// The road, landmarks and touch targets share the same survey coordinates.
private val stops = listOf(.15f to .72f, .32f to .44f, .17f to .17f, .58f to .18f, .82f to .48f, .61f to .79f)
private val dayInk = Color(0xFF765B3D)
private val dayParchment = Color(0xFFFFEDC4)
private val dayMoss = Color(0xFF365846)

@Composable
internal fun Expedition.GuildMap(r: GuildRecord, sector: Int, modifier: Modifier, select: ((Int) -> Unit)? = null) {
    val frame = RoundedCornerShape(18.dp)
    val ground = if (night) listOf(wash, paper) else listOf(Color(0xFFF8EBCB), Color(0xFFEACF99))
    BoxWithConstraints(modifier.aspectRatio(1.48f).clip(frame).border(1.dp, if (night) line else dayInk.copy(.4f), frame)
        .background(Brush.radialGradient(ground))) {
        Canvas(Modifier.fillMaxSize()) { valley(r.decisions.length, night) }
        if (select != null) stops.forEachIndexed { i, (x, y) ->
            val reached = i <= r.region
            val status = when {
                i < r.decisions.length -> "Complete"
                !reached -> "Locked"
                r.member -> "Current region"
                else -> "Start"
            }
            val fill = when {
                night && i == sector -> green
                night && reached -> DarkSelected
                night -> paper
                i == sector -> Color(0xFF883F30)
                reached -> dayMoss
                else -> dayParchment
            }
            val number = when {
                night && i == sector -> paper
                night -> ink
                reached || sector == i -> dayParchment
                else -> dayInk
            }
            Box(Modifier.offset(maxWidth * x - 24.dp, maxHeight * y - 24.dp).size(48.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${AlderRoad.provinces[i].place}, $status"
                    selected = sector == i
                }.clip(CircleShape).clickable(role = Role.Button) { select(i) }.padding(5.dp)
                .then(if (i == sector) Modifier.border(1.dp, fill, CircleShape) else Modifier)
                .padding(3.dp).background(fill, CircleShape)
                .border(1.dp, number, CircleShape),
                contentAlignment = Alignment.Center) {
                Title((i + 1).toString(), 16, color = number)
            }
        }
    }
}

private fun DrawScope.valley(completed: Int, night: Boolean) {
    val surveyInk = if (night) DarkMutedForeground else dayInk
    val parchment = if (night) DarkCard else dayParchment
    val moss = if (night) DarkAccent else dayMoss
    val w = size.width
    val h = size.height
    val dice = Random(368)
    fun point(x: Float, y: Float) = Offset(x * w, y * h)
    val river = Path().apply {
        moveTo(.43f*w, -.04f*h)
        cubicTo(.62f*w, .33f*h, .27f*w, .43f*h, .4f*w, .62f*h)
        cubicTo(.52f*w, .95f*h, .22f*w, .78f*h, .28f*w, 1.06f*h)
    }
    fun trace(path: Path, color: Color, width: Float) = drawPath(path, color, style = Stroke(width*w))
    trace(river, surveyInk.copy(.13f), .068f)
    trace(river, parchment, .048f)
    trace(river, surveyInk, .036f)
    trace(river, if (night) DarkSelected else Color(0xFF83B3B3), .032f)
    trace(river, if (night) DarkRule else Color(0xFFB5D2C6), .021f)
    trace(river, parchment.copy(.45f), .003f)

    // Small groves, sorted from ridge to foreground to keep the ink outlines visible.
    for ((cx, cy) in listOf(.07f to .38f, .26f to .23f, .7f to .57f, .92f to .36f, .5f to .94f)) {
        val center = point(cx, cy)
        drawCircle(Brush.radialGradient(listOf(moss.copy(.18f), Color.Transparent), center, w*.14f), w*.14f, center)
        List(31) {
            val angle = dice.nextFloat() * 2f * PI.toFloat()
            val radius = sqrt(dice.nextFloat()) * w * .116f
            center + Offset(cos(angle), sin(angle)) * radius
        }.sortedBy { it.y }.forEach { p ->
            val k = w * (.012f + dice.nextFloat() * .011f)
            translate(p.x, p.y) {
                drawLine(surveyInk, Offset.Zero, Offset(0f, k*.46f), k*.2f)
                val tree = Path().apply {
                    moveTo(0f, -2*k)
                    lineTo(-.56f*k, -.76f*k); lineTo(-.31f*k, -.8f*k)
                    lineTo(-.78f*k, 0f); lineTo(.78f*k, 0f)
                    lineTo(.31f*k, -.8f*k); lineTo(.56f*k, -.76f*k); close()
                }
                val shaded = dice.nextBoolean()
                drawPath(tree, if (night) {
                    if (shaded) DarkSecondary else DarkSelected
                } else if (shaded) Color(0xFF82935B) else Color(0xFFADB56F))
                drawPath(tree, moss.copy(.85f), style = Stroke(k*.1f))
                drawLine(parchment.copy(.6f), Offset(0f, -k*1.37f), Offset(-k*.22f, -k*.32f), k*.11f)
            }
        }
    }
    repeat(10) { i ->
        val k = w * (.04f + dice.nextFloat()*.045f)
        translate(w*(.58f + i*.049f), h*(.13f + dice.nextFloat()*.12f)) {
            val ridge = Path().apply {
                moveTo(-k, 0f); lineTo(-.36f*k, -.74f*k); lineTo(0f, -1.46f*k)
                lineTo(.35f*k, -.82f*k); lineTo(k, 0f)
            }
            drawPath(ridge, if (night) DarkRule else Color(0xFFD6BE95))
            drawPath(Path().apply {
                moveTo(0f, -1.46f*k); lineTo(-.14f*k, -.45f*k); lineTo(.19f*k, -.68f*k)
                lineTo(.33f*k, -.2f*k); lineTo(k, 0f); close()
            }, if (night) DarkPrimary else Color(0xFF9E876B))
            drawPath(Path().apply {
                moveTo(-.36f*k, -.74f*k); lineTo(0f, -1.46f*k); lineTo(.35f*k, -.82f*k)
                lineTo(.13f*k, -.93f*k); lineTo(0f, -.7f*k); lineTo(-.1f*k, -.97f*k); close()
            }, if (night) DarkHighlight else Color(0xFFFFF9EB))
            drawPath(ridge, surveyInk, style = Stroke(.0022f*w))
        }
    }
    repeat(650) { drawCircle(surveyInk.copy(.12f), w*.0018f, point(dice.nextFloat(), dice.nextFloat())) }
    stops.zipWithNext().forEachIndexed { i, (a, b) ->
        val start = point(a.first, a.second)
        val end = point(b.first, b.second)
        val bend = (end - start).let { Offset(-it.y, it.x) } * .27f
        val c1 = start + (end - start)*.33f + bend
        val c2 = end - (end - start)*.33f - bend
        val path = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
        }
        trace(path, parchment.copy(.88f), .016f)
        if (i < completed) trace(path, moss, .007f)
        else drawPath(path, surveyInk, style = Stroke(.005f*w, cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(.012f*w, .011f*w))))
    }
    val compass = point(.872f, .815f)
    drawCircle(surveyInk, w*.05f, compass, style = Stroke(.002f*w))
    repeat(8) { i ->
        rotate(45f*i, compass) {
            val tip = compass - Offset(0f, w * if (i%2 == 0) .077f else .041f)
            for (side in listOf(-1, 1)) {
                val wing = Path().apply {
                    moveTo(compass.x, compass.y); lineTo(tip.x, tip.y)
                    lineTo(compass.x+side*w*.011f, compass.y-w*.01f); close()
                }
                drawPath(wing, if (side < 0) surveyInk else parchment)
                drawPath(wing, surveyInk, style = Stroke(w*.0016f))
            }
        }
    }
    drawCircle(moss, w*.009f, compass)
}
