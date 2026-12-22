package com.lexicon.ui.screens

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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

@Composable
internal fun Expedition.GuildMap(r: GuildRecord, sector:Int, modifier:Modifier, select: ((Int)->Unit)? = null) {
    val marks=listOf(.15f to .73f,.32f to .44f,.17f to .17f,.58f to .18f,.82f to .48f,.61f to .8f)
    BoxWithConstraints(modifier.aspectRatio(1.48f).clip(RoundedCornerShape(18.dp)).background(
        Brush.radialGradient(listOf(Color(0xFFF5E2B8),Color(0xFFE7CA92))))) {
        Canvas(Modifier.fillMaxSize()) {
            val w=size.width
            val h=size.height
            val dice=Random(368)
            val river=Path().apply{
                moveTo(.43f*w,0f);cubicTo(.65f*w,.4f*h,.29f*w,.37f*h,.4f*w,.62f*h)
                cubicTo(.52f*w,.95f*h,.22f*w,.78f*h,.28f*w,h)
            }
            drawPath(river,Color(0xFF987857),style=androidx.compose.ui.graphics.drawscope.Stroke(.037f*w))
            drawPath(river,Color(0xFF8DB7B5),style=androidx.compose.ui.graphics.drawscope.Stroke(.032f*w))
            repeat(290) {
                val x=dice.nextFloat()*w
                val y=dice.nextFloat()*h
                val k=w*(.009f+dice.nextFloat()*.011f)
                if(y<h*.22f && x>w*.46f){
                    val peak=Path().apply {moveTo(x-k*2,y);lineTo(x,y-3*k);lineTo(x+2*k,y);close()}
                    drawPath(peak,Color(0xFFB29877));drawLine(Color(0xFF765D46),Offset(x,y-3*k),Offset(x+2*k,y),1.6f)
                } else if((x<.34f*w && y<.6f*h)||(x>.63f*w && y>.36f*h)){
                    drawCircle(Color(0xFF768254),k,Offset(x,y)); drawCircle(Color(0xFFABB075),k*.8f,Offset(x-k*.2f,y-k*.2f))
                }
            }
            marks.zipWithNext().forEachIndexed { i,(a,b) ->
                drawLine(if(i<r.decisions.length)Color(0xFF305D47) else Color(0xFF855131),
                    Offset(w*a.first,h*a.second),Offset(w*b.first,h*b.second),w*.006f,
                    pathEffect=PathEffect.dashPathEffect(floatArrayOf(w*.017f,w*.012f)))
            }
        }
        if (select != null) marks.forEachIndexed { i,(x,y) ->
            Box(Modifier.offset(maxWidth*x-24.dp,maxHeight*y-24.dp).size(48.dp)
                .semantics{contentDescription=AlderRoad.provinces[i].place}
                .clip(CircleShape).clickable{select(i)}.padding(7.dp)
                .background(if(sector==i)Color(0xFF893F2B) else Color(0xFF355345),CircleShape)
                .border(1.dp,Color(0xFFFFE9B3),CircleShape),contentAlignment=Alignment.Center){
                Title((i+1).toString(),17,color=Color.White)
            }
        }
    }
}
