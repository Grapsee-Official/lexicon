package com.lexicon.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.core.graphics.PathParser
import com.lexicon.world.Alderwick
import com.lexicon.world.District
import kotlin.math.*
import kotlin.random.Random

/** Editable vector scenery. The survey is painted once off the UI thread at
 * display resolution. Moving people, wayfinding and labels stay independent. */
internal fun drawAtlas(area: District, pixels: Int): Bitmap {
    val scale = pixels / Alderwick.WIDTH.toFloat()
    val map = Bitmap.createBitmap(pixels, (Alderwick.HEIGHT * scale).roundToInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(map)
    canvas.scale(scale, scale)
    Atlas(canvas, area).draw()
    return map
}

private class Atlas(val c: Canvas, val area: District) {
    private val rand = Random(144)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private fun r(n: Int) = rand.nextInt(n)
    private fun brush(rgb: Int, width: Float = 0f, alpha: Int = 255): Paint {
        p.color = rgb or (alpha shl 24)
        p.style = if (width > 0) Paint.Style.STROKE else Paint.Style.FILL
        p.strokeWidth = width
        return p
    }
    private fun box(x: Int, y: Int, w: Int, h: Int, color: Int, a: Int = 255) =
        c.drawRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),brush(color,alpha=a))
    private fun dot(x: Int,y: Int,w: Int,h: Int,color: Int,a: Int=255) =
        c.drawOval((x-w).toFloat(),(y-h).toFloat(),(x+w).toFloat(),(y+h).toFloat(),brush(color,alpha=a))
    private fun line(x: Int,y: Int,u: Int,v: Int,color: Int,width: Float=1f,a: Int=255) =
        c.drawLine(x.toFloat(),y.toFloat(),u.toFloat(),v.toFloat(),brush(color,width,a))
    private fun shape(d: String, color: Int, edge: Int?=null, width: Float=2f) {
        val path = PathParser.createPathFromPathData(d)!!
        c.drawPath(path,brush(color))
        if (edge != null) c.drawPath(path,brush(edge,width))
    }
    private fun wash(y: Int,h: Int,top: Int,bottom: Int) {
        brush(0)
        p.shader = LinearGradient(0f,y.toFloat(),0f,(y+h).toFloat(),top or -0x1000000,bottom or -0x1000000,Shader.TileMode.CLAMP)
        c.drawRect(0f,y.toFloat(),800f,(y+h).toFloat(),p)
        p.shader = null
    }
    private inline fun at(x: Int,y: Int,s: Float=1f,body: ()->Unit) {
        c.save()
        c.translate(x.toFloat(),y.toFloat())
        c.scale(s,s)
        body()
        c.restore()
    }

    fun draw() {
        if (area == Alderwick.pilots) pilotHall() else outdoors(area == Alderwick.ferry)
        // Scattered fibres keep the washes quiet at phone scale.
        repeat(18000) {
            val x = r(800)
            val y = r(960)
            line(x,y,x+r(4),y+r(2),if (r(2)==0) 0xFFF2CA else 0x513421,.9f,22)
        }
    }

    private fun roads(interior: Boolean) {
        for (road in area.roads) {
            val path = Path()
            road.points.forEachIndexed { i, pt ->
                if (i==0) path.moveTo(pt.x,pt.y) else path.lineTo(pt.x,pt.y)
            }
            if (area == Alderwick.pilots) {
                c.drawPath(path,brush(0x43291B,41f,110))
                c.drawPath(path,brush(0xF6CA73,36f))
                c.drawPath(path,brush(0x234552,31f))
                c.drawPath(path,brush(0x386676,22f))
            } else if (interior) {
                c.drawPath(path,brush(0x391F25,55f,140))
                c.drawPath(path,brush(0xDBAE64,49f))
                c.drawPath(path,brush(0x8A3D2D,45f))
                c.drawPath(path,brush(0xAD5841,33f))
            } else {
                c.drawPath(path,brush(0x927444,49f,110))
                c.drawPath(path,brush(0xE4BD7E,43f))
                c.drawPath(path,brush(0xF6DAA1,32f))
            }
            repeat((road.length/2).toInt()) {
                val pt = road.position(rand.nextFloat()*road.length)
                dot(pt.x.toInt()+r(39)-19,pt.y.toInt()+r(25)-12,1+r(4),1+r(2),
                    if (r(2)==0) 0x754534 else 0xFFF3C0,if (interior) 30 else 65)
            }
        }
    }

    private fun pilotHall() {
        wash(0,960,0x96C6CB,0x125066)
        shape("M0 49 Q161 -28 230 19 T488 41 Q642 -44 800 24 V0 H0Z",0x64807C)
        repeat(1450) {
            val x = r(800)
            val y = r(960)
            line(x,y,x+4+r(31),y-1,if(r(3)==0) 0x194458 else 0xFFF1BC,1+r(3).toFloat(),25+r(85))
        }
        at(83,916,1.16f) { boat() }
        at(681,939,1.43f) { boat() }
        at(438,101,.65f) { boat() }
        // Piled jetty and boathouse floor. Stagger the joins in each plank.
        fun wharf(x:Int, y:Int, width:Int, count:Int) {
            box(x+8,y+14,width,26*count,0x102F35,124)
            box(x,y,width,count*26,0x543221)
            repeat(count) { n ->
                val top = y+n*26
                box(x+3,top+1,width-6,24, listOf(0xBA804E,0xC28551,0xD0975B,0xB67647)[r(4)])
                line(x+4,top+2,x+width-4,top+2,0xFFDC91,2f,145)
                for (joint in x+30+r(155) until x+width-12 step 195) {
                    line(joint,top,joint,top+25,0x673F29,2f)
                    for(i in listOf(-5,5)) dot(joint+i,top+11,2,2,0x493326)
                }
                repeat(width/9) {
                    val a = x+r(width-35)
                    val b = top+3+r(20)
                    line(a,b,a+4+r(30),b+r(3)-1,0x552E22,1f,52)
                }
            }
        }
        wharf(323,778,154,7)
        wharf(38,89,724,27)
        for (x in listOf(37,763)) {
            for(y in 93..800 step 138) {
                line(x,y,x,y+138,0x442F26,18f)
                line(x-2,y,x-2,y+138,0xBB7941,9f)
                line(x-4,y,x-4,y+138,0xFFCB79,2f)
            }
        }
        for (i in 0..1) {
            c.save()
            if (i==1) { c.translate(800f,0f); c.scale(-1f,1f) }
            shape("M24 421 Q86 191 300 85 L225 85 Q104 147 24 288Z",0x483025,0x352522)
            shape("M28 393 Q98 158 294 84 L269 84 Q97 151 28 345Z",0x95603E)
            for(y in listOf(84,311,490,663,786)) {
                dot(38,y,24,21,0x573421)
                dot(38,y-4,19,16,0xD79351)
                dot(38,y-5,14,11,0x8E5835)
                dot(38,y-5,11,9,0xC98B53)
                dot(40,y-5,4,4,0x724329)
            }
            for(x in listOf(85,187,292)) {
                line(x,790,x+105,790,0x4A2B22,13f)
                line(x,786,x+105,786,0xE6AB68,5f)
                dot(x,785,10,10,0x553726)
                dot(x,780,7,7,0xFFD286)
            }
            c.restore()
        }
        roads(true)
        // Brass compass rose inlaid under the pilot’s folding chart.
        for ((radius,rgb) in listOf(135 to 0x4B3325,129 to 0xEEC179,124 to 0x23505B,112 to 0xF0C077,109 to 0x336976)) {
            dot(400,403,radius,radius,rgb)
        }
        at(400,403) {
            repeat(32) { i ->
                line(0,-123,0,if(i%4==0) -109 else -117,0xF7CF7D,2f)
                if (i%4==0) {
                    val tip = if (i%8==0) -103 else -74
                    shape("M0 $tip L21 -17 L0 0Z",0xD49448,0x60381E)
                    shape("M0 $tip L-21 -17 L0 0Z",0xFFF1BC,0x60381E)
                }
                c.rotate(11.25f)
            }
            dot(0,0,24,24,0xC58849)
            dot(0,0,18,18,0xF2D27C)
        }
        at(400,350) {
            dot(5,18,94,38,0x38291B,132)
            box(-88,-34,176,75,0x5B3926)
            box(-89,-38,178,65,0x945528)
            shape("M-69 -33 L66 -27 L62 21 L-73 12Z",0xFCE3A5,0xAA6335)
            shape("M-68 -29 L-17 -27 Q-27 -3 9 -11 T56 17 L-70 11Z",0x7DA695)
            for (i in 0..8) dot(-42+i*9,-8+(sin(i*.85)*8).toInt(),2,2,0x8F3523)
            dot(45,-11,11,11,0x664533)
            dot(45,-11,8,8,0xFFE599)
            line(42,-15,48,-7,0x933925,3f)
        }
        at(165,173,.86f) { desk(0x1D404C) }
        at(165,560,.86f) { desk(0x284C60) }
        at(635,155) {
            for(n in 4 downTo 1) dot(0,6,n*37,n*33,0xFFF0A3,28)
            dot(0,32,73,33,0x422A1E)
            dot(0,24,70,32,0x99704B)
            dot(0,20,58,26,0x362D2E)
            shape("M-42 17 L-48 -65 H48 L42 17 Q0 42 -42 17Z",0xFFF5B1,0x6D381E,5f)
            for (x in -45..45 step 30) line(x,-62,x*9/10,20,0x825128,5f)
            shape("M-62 -56 L-53 -73 Q-26 -76 -9 -108 H9 Q26 -76 53 -73 L62 -56Z",0x32555B,0x402E26,4f)
            line(-53,-65,53,-65,0xE6AE55,5f)
            dot(0,-109,10,10,0xF9D273)
            dot(0,-16,64,57,0xFFDA48,64)
        }
        at(635,549) {
            box(-89,-58,183,110,0x513625)
            box(-83,-53,170,99,0x765136)
            for(i in 0..2) {
                val x = i*55-54
                for(y in -27..19 step 46) {
                    for(n in 4 downTo 1) {
                        dot(x,y,n*6,n*5,0x56321F)
                        dot(x,y-1,n*6-2,n*5-2,if(i==1 && y>0) 0xBF4934 else 0xEABC75)
                    }
                    dot(x,y,6,5,0x462D1D)
                }
            }
        }
    }

    private fun outdoors(coast: Boolean) {
        wash(0,245,if(coast) 0x5C84A6 else 0x70B5CD,0xFFEABC)
        dot(600,78,56,56,0xFFF0BC,120)
        dot(600,78,42,42,0xFFEEBD)
        repeat(24) {
            val x=r(920)-60
            val y=r(116)
            repeat(11) { dot(x+r(100),y+r(15),12+r(40),2+r(12),0xFFF7DA,76) }
        }
        for(i in 0..2) {
            var y=90+i*44
            val ridge = Path().apply { moveTo(-10f,260f) }
            for(x in -10..820 step 10) {
                y = (y+r(25)-12).coerceIn(50+i*52,155+i*35)
                ridge.lineTo(x.toFloat(),y.toFloat())
            }
            ridge.lineTo(820f,270f)
            c.drawPath(ridge,brush(listOf(0x829BA8,0x66868B,0x476F65)[i]))
        }
        for (x in 0..810 step 5) pine(x,234+r(23),16+r(60),0x345F56)
        wash(229,740,if(coast) 0x9AB19A else 0xC6C978,if(coast) 0x45766A else 0x799052)
        repeat(1200) {
            val x=r(810)
            val y=229+r(730)
            dot(x,y,8+r(65),2+r(16),if (r(2)==0) 0xFFF4B4 else 0x3E623B,20)
        }
        if (!coast) {
            shape("M0 380 Q135 370 298 432 L217 510 L0 474Z",0xD9AB52)
            for (x in 0..254 step 12) line(x,390+x/5,x-72,476+x/9,0xFADE87,5f)
            water("M-4 493 C155 505 212 550 389 530 S599 474 807 485 L810 598 C635 555 533 635 389 615 S150 607 -5 570 Z")
        } else {
            water("M-5 236 Q116 289 87 417 T191 573 Q156 718 343 704 Q262 825 582 779 Q727 789 810 699 L810 980 L-5 980Z")
            at(428,874,1.15f) { boat() }
            at(43,620,.43f) { boat() }
        }
        repeat(3200) {
            val x=r(800)
            val y=246+r(713)
            if (if(coast) x<115 || y>755 || x<273 && y>545 else y in 480..630) return@repeat
            line(x,y,x+r(8)-2,y-1-r(7),if (r(2)==0) 0x395B3E else 0xFFEE99,1.5f,115)
            if (r(9)==1) dot(x,y-4,2,2,0xFFF4C4)
        }
        roads(false)
        if (coast) {
            for(i in 0..12) {
                box(146+i*11,798,10,43,if(i%2==0) 0xA46A3E else 0xB88253)
                line(146+i*11,799,146+i*11,838,0x5A4439,2f)
            }
            for (x in listOf(153,211,276)) for(y in listOf(800,840)) {
                box(x-5,y-16,10,23,0x573C31)
                dot(x,y-16,6,4,0xDEA971)
            }
            for(i in 0..8) line(267+i*10,795-i*7,291+i*10,831-i*7,
                if (i%2==0) 0xB9824E else 0x97613D,11f)
            for(i in 0..7) line(346+i*7,595+i*9,398+i*7,559+i*9,0x795F4C,3f)
            grove(0,242,791,260,53)
            grove(303,423,180,31,12)
            at(199,343,1.12f) { tower(true) }
            at(546,724,.96f) { cottage(0x3D666D) }
            at(635,295) {
                repeat(6) { i ->
                    dot(0,-i*13,48-i*6,13,0x595D56)
                    dot(-4,-i*13-4,42-i*6,9,0xACB09B)
                }
                line(1,-68,1,-135,0x614637,4f)
                shape("M3 -134 Q21 -141 55 -124 L35 -119 L45 -108 Q20 -123 3 -115Z",0x983F30)
            }
            for(i in 0..50) {
                val x=645+r(88)
                val y=478+r(49)
                line(x,y,x-6,y-r(55),0x335746,3f)
                dot(x-6,y-47,3,8,0xC49756)
            }
            grove(724,674,80,64,8)
        } else {
            bridge()
            at(673,478) {
                for (i in 0..8) box(-40,-15+i*10,80,9,if(i%2==0) 0x9D623A else 0xCA8A4E)
                for(x in listOf(-40,40)) for(y in listOf(-13,60)) {
                    box(x-6,y-16,12,24,0x5D4131)
                    dot(x,y-16,7,4,0xDDA672)
                }
            }
            grove(-5,237,803,65,68)
            grove(664,337,164,63,17)
            grove(38,372,38,80,10)
            at(690,341,.58f) { cottage(0x865339) }
            at(606,324,.73f) { cottage(0x6B4440) }
            at(490,259,.90f) {
                at(-95,0,.79f) { tower(false, false) }
                at(85,-6,.92f) { tower(false, false) }
                cottage(0x435F66)
                at(0,0,.98f) { tower(false) }
            }
            at(148,360) { mill() }
            at(555,568,.53f) { boat() }
            grove(513,685,288,65,26)
            grove(4,679,177,40,14,true)
            grove(0,888,110,140,12)
            grove(630,937,192,93,18)
            at(646,768,.98f) { cottage(0xA34F32) }
            at(644,765) {
                box(44,-152,20,90,0x704A34)
                box(40,-156,28,8,0x3B3930)
                repeat(9) { i -> dot(57+i*5,-166-i*10,10+i*2,12+i,0xF6EDD7,104-i*9) }
            }
        }
        for (i in 0..6) {
            val x=155+r(260)
            val y=45+r(70)
            line(x-8,y-5,x,y,0x3C4B49,2f)
            line(x,y,x+7,y-7,0x3C4B49,2f)
        }
    }

    private fun water(d: String) {
        val path=PathParser.createPathFromPathData(d)!!
        c.drawPath(path,brush(0x3D694F,16f))
        c.drawPath(path,brush(0xF8DA9C,9f))
        c.save()
        c.clipPath(path)
        wash(250,710,0x49818A,0x327483)
        repeat(2200) {
            val x=r(820)
            val y=245+r(720)
            line(x,y,x+r(37),y-r(3),if(r(2)==0) 0xD0F4D8 else 0x163D5A,1f+r(3),r(102))
        }
        c.restore()
        c.drawPath(path,brush(0xC2E2C3,4f))
    }

    private fun pine(x: Int,y: Int,h: Int,col: Int) {
        for (i in 0..4) {
            val w=h*(i+3)/30
            val b=y-h*(4-i)/7
            val path=Path().apply {
                moveTo(x.toFloat(),(b-h*.45f))
                lineTo((x+w).toFloat(),b.toFloat())
                lineTo((x-w).toFloat(),b.toFloat())
            }
            c.drawPath(path,brush(col))
        }
    }
    private fun grove(x: Int,y: Int,w: Int,h: Int,count: Int,apples: Boolean=false) {
        List(count){ x+r(w) to y+r(h) }.sortedBy { it.second }.forEach { (cx,cy) ->
            val sz=20+r(25)
            dot(cx+13,cy,sz,10,0x132F2A,72)
            line(cx,cy,cx-2,cy-sz,0x493B29,6f)
            line(cx,cy-10,cx-14,cy-sz,0x493B29,3f)
            val tones=if (apples) listOf(0x385734,0x62823C,0xA5AC45,0xEDD36C)
                else listOf(0x234D43,0x39674B,0x739649,0xB2BC63)
            for(i in 0..3) repeat(11) {
                val a=rand.nextFloat()*6.28
                val radius=r(sz*2/3)
                val px=cx+(cos(a)*radius).toInt()-i*3
                val py=cy-sz+(sin(a)*radius*.8).toInt()-i*6
                val side=sz/(2+i)
                dot(px,py,side+2,side,tones[i],if(i==3) 155 else 245)
                if(apples && i==2) dot(px+4,py,3,3,0xBF4524)
            }
        }
    }
    private fun bridge() = at(392,574) {
        dot(13,0,53,71,0x133D41,120)
        for(i in -6..6) {
            val y=i*11
            box(-40,y-6,80,12,if(i%2==0) 0xBEA07C else 0xDDC8A7)
            line(-39,y+5,39,y+5,0x846A56,1f)
            for (x in listOf(-43,36)) {
                box(x,y-11,12,17,0x796657)
                box(x-2,y-12,16,10,0xE3D3AE)
                line(x-1,y-12,x+13,y-12,0xFFF0C6,2f)
            }
        }
    }

    private fun boat() {
        dot(6,4,83,13,0x102F42,120)
        shape("M-79 -23 Q-36 -12 79 -27 L46 -2 Q9 6 -54 -1Z",0x6F3923,0x402B23)
        line(-3,-20,-3,-132,0x543E2C,4f)
        shape("M-7 -121 Q-66 -70 -57 -32 Q-38 -27 -8 -38Z",0xF4DDA4,0xA8774C)
        shape("M3 -109 L55 -46 L3 -35 Q19 -62 3 -109Z",0xE4BB81,0xA8774C)
    }
    private fun window(x: Int,y: Int) {
        box(x-10,y-16,20,34,0x4D3C30)
        box(x-7,y-13,14,26,0xF4B353)
        box(x-6,y-12,5,23,0xFFE49C)
        line(x,y-13,x,y+12,0x65432E,2f)
        line(x-7,y-3,x+7,y-3,0x65432E,2f)
        box(x-13,y+15,26,4,0x594331)
    }
    private fun cottage(roof: Int) {
        dot(17,0,111,19,0x1A382C,112)
        shape("M-82 -83 L80 -83 L80 0 L-82 0Z",0xF0CF90,0x44342B)
        box(47,-80,33,80,0xB98C60)
        shape("M-100 -80 L-60 -138 L54 -138 L99 -79Z",roof,0x392F2A,4f)
        for (i in 1..6) line(-61-i*5,-136+i*8,54+i*6,-136+i*8,0xFFF1CD,1.6f,93)
        for(i in -2..2) line(i*36,-80,i*36,-3,0x69412D,6f)
        box(-84,-40,165,5,0x69412D)
        for(x in listOf(-53,55)) window(x,-55)
        shape("M-17 0 V-30 Q0 -57 17 -30 V0Z",0x523623,0x352625)
        dot(8,-16,2,2,0xFFE6A2)
    }
    private fun tower(bell: Boolean, clock: Boolean = true) {
        val ink=0x3F3430
        box(-37,-129,74,128,0xDAC39B)
        box(12,-129,25,128,0xA88D71)
        for(i in 1..8) {
            line(-37,-i*14,36,-i*14,0x795B42,1f,95)
            line(-24+i%3*14,-i*14,-24+i%3*14,14-i*14,0x795B42,1f,95)
        }
        shape("M-53 -124 Q-20 -160 0 -230 Q17 -165 54 -124Z",0x395261,ink,3f)
        shape("M-48 -126 Q-21 -159 0 -222 L-13 -127Z",0x64848B)
        line(0,-222,0,-259,ink,3f)
        shape("M1 -257 Q14 -267 54 -250 L36 -245 L45 -234 Q23 -246 1 -239Z",0xB44129)
        box(-44,-130,88,9,0x4D352F)
        if (bell) {
            box(-28,-117,56,62,ink)
            shape("M-22 -75 Q-15 -72 -13 -98 Q0 -118 13 -98 Q15 -72 22 -75 L22 -69 H-22Z",0xE9AD44,0x946730)
            dot(0,-66,4,4,0xF4D379)
        } else if (!clock) {
            window(0,-87)
        } else {
            dot(0,-87,24,24,ink)
            dot(0,-87,20,20,0xF7E4B1)
            line(0,-88,-8,-97,ink,3f)
            line(0,-88,13,-91,ink,3f)
        }
        shape("M-18 0 V-36 Q0 -66 18 -36 V0Z",ink,0x725338,5f)
        box(-12,-32,24,32,0xD58B3D)
        line(0,-34,0,0,ink,2f)
    }
    private fun mill() {
        dot(11,0,72,14,0x244331,95)
        shape("M-50 0 L-27 -123 L30 -123 L53 0Z",0xF0D6A2,0x674B39)
        shape("M-42 -113 L0 -162 L42 -113Z",0xA45438,0x663E2F)
        window(0,-19)
        c.save()
        c.rotate(22f,0f,-101f)
        repeat(4) {
            line(0,-100,0,-192,0x583A28,5f)
            box(2,-192,18,62,0xFCEAC3)
            for(i in 0..5) line(0,-192+i*12,21,-192+i*12,0x855E3D,1.8f)
            line(21,-192,21,-130,0x855E3D,2f)
            c.rotate(90f,0f,-101f)
        }
        c.restore()
        dot(0,-101,10,10,0x493424)
        dot(-2,-103,5,5,0xE0A759)
    }

    private fun desk(coat: Int) {
        dot(0,36,121,24,0x361F1A,100)
        box(-40,-78,80,63,0x48251D)
        box(-35,-73,70,60,0xAC6741)
        shape("M-43 -16 Q-41 -57 0 -59 Q41 -57 43 -16Z",coat,0x3C251C)
        dot(0,-68,24,25,0x50291D)
        dot(0,-61,17,18,0xE9AE79)
        shape("M-21 -65 Q-23 -92 0 -89 Q27 -87 21 -57 L9 -75 L-18 -61Z",0x583424)
        when (coat) {
            0x1D404C, 0x284C60 -> {
                dot(0,-82,26,13,coat)
                box(-22,-84,44,8,0xE7AC57)
                dot(0,-78,24,5,0x262525)
                if (coat == 0x1D404C) {
                    for (side in listOf(-1,1)) line(side*19,-70,side*19,-53,0xE3D4B4,5f)
                } else for (i in 0..4) dot(-21+i,-60+i*6,6,5,0x6F3B22)
            }
            0x43534C -> {
                shape("M-18 -62 Q-15 -45 0 -51 Q14 -46 18 -62 Q19 -43 0 -33 Q-18 -43 -18 -62Z",0xD6CDBB)
                shape("M-22 -64 Q-25 -96 1 -91 Q25 -92 23 -58 L10 -75 L-9 -73Z",0xB4ADA5)
            }
            0x456456 -> {
                for(x in -18..18 step 9) dot(x,-80+(x*x)/40,10,11,0x46271E)
                dot(-19,-87,10,9,0x492820)
                line(-23,-82,-15,-86,0xE6A44F,3f)
            }
            else -> shape("M-20 -51 Q-35 -89 2 -92 Q34 -91 21 -41 L13 -63 L6 -77 L-15 -66Z",0x9E4C2B)
        }
        for(x in listOf(-7,7)) dot(x,-60,2,3,0x3E241D)
        box(-117,-24,234,73,0x573021)
        for(x in -105..75 step 45) box(x,17,37,26,0x83452A)
        box(-120,-29,240,45,0xBF7D48)
        line(-120,14,120,14,0xF4C27F,3f)
        for(x in listOf(-42,1)) {
            box(x,-22,41,31,0xF8E1AA)
            for(y in -17..5 step 5) line(x+6,y,x+33,y,0xA07749,1.5f)
        }
        line(34,-33,24,-15,0xFAE3B3,14f)
        dot(20,-15,8,6,0xE3A071)
        dot(-74,-7,12,10,0x252B2F)
        shape("M-74 -7 Q-106 -26 -101 -53 Q-78 -42 -74 -7",0xF6DDB3,0x755339)
        for(i in 0..2) box(61+i*3,-i*6,39,7,if(i==1) 0xF6D591 else coat)
    }
}
