package com.lexicon.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.R
import com.lexicon.ui.theme.LongFontFamily
import com.lexicon.world.*
import org.json.JSONObject
import kotlin.math.roundToInt

@Composable
internal fun Expedition.HeronReach(
    j: Journey, active: Boolean, reduced: Boolean,
    close: () -> Unit, visit: (Stop) -> Unit, cross: () -> Unit
) {
    BackHandler(onBack = close)
    androidx.activity.compose.BackHandler(onBack = close)
    val resources = LocalContext.current.resources
    val west = j.area == Alderwick.valley || j.area == Alderwick.house
    val course = remember(resources, west) {
        val data = resources.openRawResource(R.raw.heron_reach).bufferedReader().use { it.readText() }
        val points = JSONObject(data).getJSONArray("route")
        val path = Pathway("quay", "jetty", List(points.length()) { i ->
            val xy = points.getJSONArray(i)
            Point(xy.getDouble(0).toFloat(), xy.getDouble(1).toFloat())
        })
        if (west) path else path.reversed()
    }
    val port = j.area.stops.getValue(j.routeTo(course.from))
    val destination = if (west) "Thorn Ferry" else "Alderwick"
    val docked = j.at(course.from)
    val progress = remember(course) { Animatable(0f) }
    var sailing by remember(course) { mutableStateOf(false) }
    val onArrival by rememberUpdatedState(cross)
    LaunchedEffect(active, sailing, reduced, course) {
        if (!active || !sailing || !docked) return@LaunchedEffect
        if (!reduced) {
            progress.animateTo(1f, tween(((1f-progress.value)*4200).roundToInt(), easing = LinearEasing))
        }
        onArrival()
    }
    Column(Modifier.fillMaxSize().background(paper).safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = close) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = green) }
            Title("Heron Reach", 23, Modifier.weight(1f), center = true)
            Spacer(Modifier.width(48.dp))
        }
        Column(Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState())) {
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(800f/960f)) {
                Image(painterResource(R.drawable.heron_reach_chart), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                val unit = maxWidth / 800
                for ((point,name) in listOf(course.points.first() to if (west) "Alderwick" else "Thorn Ferry",
                    course.points.last() to destination)) {
                    Box(Modifier.offset(unit * (point.x - 150), unit * (point.y - 160)).width(unit * 300),
                        contentAlignment = Alignment.Center) {
                        Text(name, Modifier.background(if (destination != name) green else if (night) paper else Color(0xFFFFF0CE),
                            RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 3.dp),
                            color = when {
                                night -> if (destination != name) paper else green
                                destination != name -> Color.White
                                else -> Color(0xFF49331D)
                            },
                            fontFamily = LongFontFamily, fontSize = 14.sp)
                    }
                }
                Canvas(Modifier.fillMaxSize()) {
                    val pos = course.position(course.length * progress.value)
                    val scale = size.width / 800f
                    val c = drawContext.canvas
                    c.save()
                    c.scale(scale,scale)
                    translate(pos.x,pos.y) { cutter(west) }
                    c.restore()
                }
            }
            Column(Modifier.padding(18.dp,12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Title(if (sailing) "Bound for $destination" else "The passage to $destination", 22)
                Caption(when {
                    sailing -> "The ferry is under way. Go back to cancel the crossing."
                    docked && west -> "Keep the red cliffs to port. Beyond the point, the bell at Thorn Ferry guides the boat in."
                    docked -> "The bell fades behind you. Follow the headland west until the roofs of Alderwick come into view."
                    else -> "The ferry leaves from ${Alderwick.places.getValue(course.from).name.lowercase()}. Follow the footpath to board."
                }, size = 14)
                if (sailing) {
                    LinearProgressIndicator(progress = { progress.value }, modifier = Modifier.fillMaxWidth(), color = green)
                } else {
                    GuildButton(when {
                        docked -> "Sail to $destination"
                        j.at(port.id) -> "Leave ${j.area.name}"
                        else -> "Walk to ${port.name}"
                    }, primary = true) {
                        when {
                            docked -> sailing = true
                            j.at(port.id) -> cross()
                            else -> visit(port)
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.cutter(eastbound: Boolean) {
    val wood = Color(0xFF4B2D23)
    val light = Color(0xFFFFE7A0)
    drawCircle(Color(0x663D3222), 36f, Offset(0f,2f))
    drawCircle(Color(0xFF275653), 33f, Offset.Zero)
    drawCircle(light, 33f, Offset.Zero, style = androidx.compose.ui.graphics.drawscope.Stroke(2.6f))
    val dir = if (eastbound) 1f else -1f
    drawLine(wood, Offset(0f,-24f), Offset(0f,13f), 3.2f)
    drawPath(Path().apply {
        moveTo(2f*dir,-21f)
        quadraticTo(16f*dir,-11f,22f*dir,6f)
        lineTo(2f*dir,6f)
        close()
        moveTo(-3f*dir,-16f)
        lineTo(-17f*dir,6f)
        lineTo(-3f*dir,6f)
        close()
    }, light)
    drawPath(Path().apply {
        moveTo(-22f,10f)
        lineTo(23f,10f)
        quadraticTo(13f,28f,-15f,19f)
        close()
    },Color(0xFFCB7144))
    drawLine(light,Offset(-22f,10f),Offset(23f,10f),2.5f)
}
