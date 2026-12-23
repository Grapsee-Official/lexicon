package com.lexicon.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import com.lexicon.world.*

/** Parse only on a change of appearance, never in the walk cycle. */
internal class PortraitDrawing(lines: List<Linework>) {
    private val strokes = lines.map { part ->
        requireNotNull(PathParser.createPathFromPathData(part.d)) to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = part.rgb or -0x1000000
            style = if (part.width == 0f) Paint.Style.FILL else Paint.Style.STROKE
            strokeWidth = part.width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    fun paint(canvas: android.graphics.Canvas, width: Float) {
        canvas.save()
        canvas.scale(width / 240f, width / 240f)
        for ((path, brush) in strokes) canvas.drawPath(path, brush)
        canvas.restore()
    }
}

@Composable
private fun PortraitTile(id: String, cloth: Int, modifier: Modifier) {
    val drawing = remember(id,cloth) { PortraitDrawing(Portrait(Travellers[id], cloth).draw()) }
    Canvas(modifier.background(Brush.verticalGradient(listOf(Color(0xFFFFEFCC),Color(0xFFD3B582))))) {
        drawing.paint(drawContext.canvas.nativeCanvas,size.width)
    }
}

@Composable
internal fun Expedition.PortraitBadge(r: GuildRecord, modifier: Modifier) {
    PortraitTile(r.portrait,r.cloth,modifier.clip(CircleShape).border(1.dp,line,CircleShape))
}

@Composable
internal fun Expedition.PortraitLink(r: GuildRecord, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PortraitBadge(r,Modifier.size(48.dp))
        Column(Modifier.weight(1f)) {
            Title("Traveller’s portrait",18)
            Caption(Travellers[r.portrait].title, size = 14)
        }
        Icon(Icons.Outlined.ChevronRight,null,tint = green)
    }
}

@Composable
internal fun Expedition.PortraitBook(r: GuildRecord, draft: String, select: (String) -> Unit, save: () -> Unit) {
    Title("Traveller’s portrait",26)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        PortraitTile(draft,r.cloth,Modifier.fillMaxWidth(.39f).aspectRatio(240f/260).clip(RoundedCornerShape(60.dp,60.dp,8.dp,8.dp)))
        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Title(Travellers[draft].title,23,color = green)
            Caption("Your name, kit and progress stay the same.",size = 14)
        }
    }
    GuildButton("Use this portrait",true,tap = save)
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.selectableGroup(),verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (row in Travellers.all.chunked(4)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (model in row) {
                    val picked = model.id == draft
                    PortraitTile(model.id,r.cloth,Modifier.weight(1f).aspectRatio(240f/260).clip(shape)
                        .border(if(picked) 3.dp else 1.dp,if(picked) green else line,shape)
                        .semantics { contentDescription = model.title }
                        .selectable(picked,role = Role.RadioButton) { select(model.id) })
                }
                repeat(4-row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
