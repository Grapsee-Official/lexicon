package com.lexicon.ui.screens

import android.graphics.Canvas
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import com.lexicon.world.CounterMotion
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.PathParser
import com.lexicon.world.Point
import com.lexicon.world.Likeness
import com.lexicon.world.Travellers
import com.lexicon.world.Portrait
import kotlin.math.abs
import kotlin.math.sin

/** Map-scale traveller. The soles follow opposite arcs around the survey point. */
internal class Traveller(private val model: Likeness) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val cloak = PathParser.createPathFromPathData("M-7 -51 Q-18 -44 -18 -29 L-24 -14 Q-10 -7 12 -16 L10 -43Z")!!
    private val straw = PathParser.createPathFromPathData(
        "M-21 -66 Q-20 -70 -13 -71 L-10 -80 Q-5 -84 9 -81 L13 -72 Q23 -71 23 -67 Q13 -63 -21 -66Z"
    )!!
    private val head = PortraitDrawing(Portrait(model, 0).draw(headOnly = true))
    private val coat = Travellers.cloaks
    private fun ink(color: Int, width: Float = 0f): Paint {
        paint.color = color or -0x1000000
        paint.strokeWidth = width
        paint.style = if (width > 0) Paint.Style.STROKE else Paint.Style.FILL
        return paint
    }
    fun draw(c: Canvas, at: Point, phase: Float, facing: Int, cloth: Int, gear: Int, weapon: String) {
        val step = sin(phase)
        val dark = 0x352528
        val gold = 0xE9AF59
        val steel = 0xDBE9E1
        fun stroke(x: Int,y: Int,u: Int,v: Int,w: Int,color: Int) =
            c.drawLine(x.toFloat(),y.toFloat(),u.toFloat(),v.toFloat(),ink(color,w.toFloat()))
        fun shape(path: Path,color: Int) {
            c.drawPath(path,ink(dark,4f))
            c.drawPath(path,ink(color))
        }
        c.save()
        c.translate(at.x,at.y)
        c.scale(facing.toFloat(),1f)
        paint.style = Paint.Style.FILL
        paint.color = 0x66382718
        c.drawOval(-23f,-6f,26f,6f,paint)
        for(side in intArrayOf(-1,1)) {
            val x = (side*(5+step*8)).toInt()
            val y = -2+minOf(0,(sin(phase*2)*side*6).toInt())
            stroke(4*side,-24,x,y,8,dark)
            stroke(x,y,x+5,y,6,dark)
            stroke(x,y-7,x+1,y-4,4,0x995637)
        }
        c.translate(0f,-abs(step)*2)
        if (gear == 2) {
            // The staff is slung behind the left shoulder, leaving the right hand free.
            stroke(-25,-64,5,-7,6,dark)
            stroke(-25,-64,5,-7,3,0x87614D)
            stroke(-24,-63,-22,-59,4,gold)
            c.drawCircle(-27f,-68f,7f,ink(dark))
            c.drawCircle(-27f,-68f,5f,ink(0x63CABF))
            c.drawCircle(-28f,-70f,2f,ink(0xEEFFF0))
        }
        shape(cloak,coat[cloth])
        stroke(-18,-16,-7,-14,2,gold)
        stroke(-7,-14,9,-17,2,gold)
        c.save()
        c.translate(-24f,-80f)
        head.paint(c, 48f)
        c.restore()
        stroke(-8,-45,8,-43,6,0xF8D993)
        if (gear == 0) {
            stroke(-11,-41,4,-24,3,0xB2753D)
            c.drawRoundRect(-17f,-32f,-1f,-19f,3f,3f,ink(dark))
            c.drawRoundRect(-16f,-31f,-2f,-21f,2f,2f,ink(0xA6592D))
            c.drawCircle(-9f,-26f,2f,ink(gold))
        } else {
            stroke(-6,-42,-13,-20,2,dark)
            c.drawCircle(-6f,-41f,4f,ink(dark))
            c.drawCircle(-6f,-41f,3f,ink(gold))
            c.drawCircle(-6f,-41f,1.5f,ink(steel))
        }
        if (gear == 1) {
            shape(straw,0xEEC069)
            stroke(-12,-72,12,-73,4,0x913E33)
            stroke(-12,-72,-19,-61,3,0x913E33)
            stroke(-16,-68,13,-69,2,0xFFF0A5)
        }
        c.translate(step*4,0f)
        stroke(6,-38,16,-30,8,dark)
        stroke(6,-38,16,-30,5,coat[cloth])
        c.save()
        c.rotate(5*step,16f,-30f)
        if (weapon == "Buckler") {
            c.drawCircle(17f,-29f,14f,ink(dark))
            c.drawCircle(17f,-29f,12f,ink(gold))
            c.drawCircle(17f,-29f,9f,ink(0x355568))
            c.drawCircle(17f,-29f,4f,ink(steel))
        } else if (weapon == "Yew bow") {
            c.drawArc(1f,-56f,33f,-5f,-90f,180f,false,ink(0x64361F,4f))
            stroke(17,-56,17,-5,1,steel)
        } else {
            stroke(14,-6,20,-57,5,dark)
            stroke(14,-6,20,-57,2,gold)
            when (weapon) {
                "Boat hook" -> {
                    stroke(20,-57,22,-73,4,steel)
                    c.drawArc(21f,-77f,34f,-62f,180f,200f,false,ink(steel,4f))
                }
                "Signal flag" -> {
                    stroke(20,-57,22,-76,4,gold)
                    for (i in 0..16) stroke(22,-75+i,47-i,-72+i,2,if(i in 6..10) 0xFFEDBE else 0xC13A2C)
                }
                "Pike" -> stroke(20,-57,23,-80,5,steel)
                "Glaive" -> c.drawArc(18f,-85f,37f,-54f,90f,101f,false,ink(steel,7f))
                "Wood axe" -> c.drawArc(7f,-70f,32f,-46f,-50f,110f,false,ink(steel,10f))
                "War hammer" -> stroke(11,-57,30,-57,11,steel)
                "Sabre" -> {
                    stroke(18,-36,27,-70,5,steel)
                    stroke(11,-38,24,-35,4,gold)
                }
                else -> c.drawCircle(20f,-57f,4f,ink(0x814126))
            }
            c.drawCircle(16f,-30f,4f,ink(model.skin))
        }
        c.restore()
        c.restore()
    }
}

/** One common nib coordinate drives ink, grip and wrist. The clerk lifts between lines. */
internal class HallWriting(private val heads: Bitmap?) {
    private val motion = Array(3) { CounterMotion() }
    private val cel = Rect()
    private val headBox = RectF(-40f, -40f, 40f, 40f)
    private val celPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    private val candleLight = Paint().apply {
        shader = android.graphics.RadialGradient(0f, 0f, 38f, 0xFFFFD050.toInt(),
            0x00FF9126, android.graphics.Shader.TileMode.CLAMP)
    }

    fun draw(canvas: Canvas, millis: Long, feet: Point, dialogue: Boolean, reduced: Boolean) {
        val pilots = heads == null
        fun clerk(x: Float, y: Float, scale: Float, period: Int, lead: Int, index: Int = 0) {
            canvas.save()
            canvas.translate(x, y)
            canvas.scale(scale, scale)
            val actor = motion[index]
            if (heads != null) {
                actor.update(millis, CounterMotion.withinReach(feet, x, y, scale), dialogue, reduced, lead)
                val side = heads.width / 4
                val left = actor.exposure * side
                cel.set(left, index * side, left + side, index * side + side)
                val lean = 1f - actor.rise
                canvas.save()
                canvas.translate(-3f * lean, -79f + 6f * lean)
                canvas.rotate(if (index == 1) 7f * lean else -7f * lean)
                canvas.drawBitmap(heads, cel, headBox, celPaint)
                canvas.restore()

                val phase = (millis + lead) / 150f
                candleLight.alpha = (85 + 30 * sin(phase) + 24 * sin(phase * 2.31f)).toInt()
                canvas.save()
                canvas.translate(-91f, -38f)
                canvas.drawCircle(0f, 0f, 38f, candleLight)
                canvas.restore()
            }
            val inkTime = if (pilots) millis else actor.writingTime
            val cycle = ((inkTime + lead) % (period * 3)).toFloat() / period
            val row = cycle.toInt()
            val t = cycle - row
            val progress = (t / .68f).coerceAtMost(1f)
            val lift = ((t - .68f) / .32f).coerceAtLeast(0f)
            val returnArc = sin(lift * Math.PI.toFloat())
            val sweep = lift * lift * (3 - 2 * lift)
            val lineY = -13f + row * 8f
            val nibX = -34f + 27 * (progress - sweep) - actor.rise * 4f
            val nibY = lineY + sin(progress * 32) * 1.25f - 13 * returnArc - actor.rise * 12f +
                sweep * (if (row == 2) -16 else 8)
            brush.color = 0xff5d4037.toInt()
            brush.strokeWidth = 1.7f
            for (i in 0..row) {
                val extent = if (i == row) progress else 1f
                val base = -13f + i * 8f
                for (n in 0 until (extent * 27).toInt()) {
                    if (n == 10 || n == 20) continue
                    canvas.drawLine(-34f+n,base+sin(n*32f/27)*1.25f,
                        -33f+n,base+sin((n+1)*32f/27)*1.25f,brush)
                }
            }
            val gripX = nibX - 7
            val gripY = nibY - 9
            brush.color = 0xff614432.toInt()
            brush.strokeWidth = 17f
            canvas.drawLine(-32f,-38f,gripX,gripY,brush)
            brush.color = 0xfffae3b3.toInt()
            brush.strokeWidth = 14f
            canvas.drawLine(-32f,-38f,gripX,gripY,brush)
            brush.color = 0xffe3a071.toInt()
            canvas.drawCircle(gripX-1,gripY,7.7f,brush)
            brush.color = 0xff352225.toInt()
            brush.strokeWidth = 3f
            canvas.drawLine(gripX-12,gripY-18,nibX,nibY,brush)
            brush.color = 0xffffcc91.toInt()
            brush.strokeWidth = 4f
            canvas.drawLine(gripX-4,gripY,gripX+1,gripY-3,brush)
            canvas.restore()
        }
        if (pilots) {
            clerk(165f,560f,.86f,1950,80)
            clerk(165f,173f,.86f,2740,900)
            return
        }
        clerk(178f,572f,1f,1850,680)
        clerk(613f,572f,1f,2350,2720,1)
        clerk(400f,173f,.75f,3100,6000,2)
    }
}
