package com.lexicon.world

/** The same 240 × 260 drawing is rendered at licence, selector and header sizes. */
internal data class Linework(val d: String, val rgb: Int, val width: Float = 0f)

private fun mix(a: Int, b: Int, percent: Int): Int {
    fun channel(s: Int) = (((a shr s and 255) * (100-percent) + (b shr s and 255) * percent) / 100) shl s
    return channel(16) or channel(8) or channel(0)
}

internal class Portrait(private val model: Likeness, private val cloth: Int) {
    private val paths = mutableListOf<Linework>()
    private val ink = 0x302027
    private val brass = 0xE6B86C
    private val skin = model.skin
    private val shade = mix(skin, 0x74272C, 31)
    private val lip = mix(skin, 0x93282D, 58)
    private val hair = model.hair
    private val dark = mix(hair, 0x160E20, 45)
    private val shine = mix(hair, 0xFFE2AA, 24)
    private val broad = model.squareJaw
    private val coat = Travellers.cloaks[cloth]
    private val fold = mix(coat, 0x160F23, 49)
    private fun fill(rgb: Int, d: String) { paths.add(Linework(d, rgb)) }
    private fun line(rgb: Int, d: String, w: Float = 1f) { paths.add(Linework(d, rgb, w)) }
    private fun cel(rgb: Int, d: String, w: Float = 1.7f) { fill(rgb,d); line(ink,d,w) }
    private fun dot(rgb: Int, x: Int, y: Int, r: Int) =
        fill(rgb, "M${x-r} $y a$r $r 0 1 0 ${r*2} 0 a$r $r 0 1 0 ${-r*2} 0Z")

    fun draw(headOnly: Boolean = false): List<Linework> {
        check(paths.isEmpty())
        backHair()
        if (!headOnly) neckAndCloak()
        face()
        fringe()
        accessory()
        return paths
    }

    private fun neckAndCloak() {
        cel(skin, "M92 134 Q100 186 80 194 L53 211 L114 260 H182 L162 207 Q132 198 147 153Z")
        fill(shade, "M92 141 L145 168 L139 192 L128 202 L102 173 L95 184Z")
        line(lip, "M106 181 Q116 198 127 221 M140 208 L136 217")
        outfit()
    }

    private fun face() {
        val jaw = when {
            model.detail == Detail.MOUSTACHE -> "L179 148 L159 178 Q144 185 125 176 L90 155"
            model.cut == Cut.CURLS || model.cut == Cut.WAVE -> "Q179 166 145 178 Q126 178 93 151"
            model.cut == Cut.CROP -> "L174 146 Q166 165 144 175 Q136 176 92 151"
            broad -> "L177 144 L156 177 Q149 184 135 181 L92 156"
            else ->
            "Q178 155 150 181 Q145 185 137 182 Q105 167 92 153"
        }
        cel(skin, "M79 125 Q55 61 107 43 Q173 29 183 86 L179 115 L181 129 $jaw Q64 154 63 127 Q63 110 79 125Z")
        fill(shade, "M75 119 Q70 55 112 46 Q158 31 180 77 L172 72 L179 99 Q165 78 144 72 Q132 90 108 95 L117 85 Q94 94 89 119 L97 133 L92 128 L95 147 L118 168 L93 152 Q85 156 78 147 Q63 138 67 124Z")
        line(0x633633,"M69 129 Q70 119 78 127 Q85 131 85 140 M76 130 Q75 135 81 139 L80 143 M95 149 L99 155",1.3f)
        features()
    }

    private fun outfit() {
        cel(0xF8E4BD,"M80 175 Q100 202 130 224 Q141 208 144 186 L161 197 L174 247 L172 265 H64Z")
        fill(0xB49978,"M92 191 Q104 209 99 226 L108 215 L139 258 L131 225 L117 219 L116 212Z M142 207 L159 196 L149 231 L138 239Z")
        line(0x754537,"M99 231 L107 215 L116 214 M130 225 L141 260 M134 229 L153 211")
        cel(coat,"M-5 265 Q9 223 48 209 Q30 190 55 182 L87 165 Q84 191 109 214 L134 265Z M143 265 Q165 220 144 178 Q169 182 178 203 Q226 216 245 265Z")
        fill(fold,"M0 265 Q12 233 48 216 L34 235 L86 225 L58 220 Q100 222 123 260 L74 246 L100 265Z M148 257 Q177 200 228 248 L203 246 L228 264Z")
        line(ink,"M46 209 Q69 227 106 220 M51 188 Q59 199 83 203 M178 203 Q160 210 155 226")
        line(brass,"M78 177 Q82 205 103 217 L123 260 M151 188 Q170 214 152 260",2.5f)
        line(0xFFE6AC,"M74 180 Q79 206 100 220 L118 260 M157 191 Q174 213 157 260")
        cel(0x784637,"M16 265 L58 215 L74 220 L39 265Z")
        line(brass,"M23 265 L61 217 M37 262 L69 224")
        cel(brass,"M91 233 L106 219 L121 233 L107 250Z")
        cel(fold,"M98 233 L106 225 L114 233 L107 243Z",1f)
        fill(0xFFE8BA,"M102 232 L106 227 L104 234Z")
        line(brass,"M117 236 Q144 254 164 221 M120 233 Q146 246 165 220",1.6f)
        dot(ink,164,221,5); dot(brass,164,221,4)
    }

    private fun features() {
        if (model.detail == Detail.SCAR) {
            fill(lip,"M166 78 L163 99 L154 143 L161 102Z")
            line(mix(skin,0xFFEFDB,48),"M166 82 L162 103 L155 140")
        }
        val lash = if (broad) "M95 103 Q107 98 128 106 L131 110 Q112 102 100 107Z M154 105 Q169 95 179 100 L174 103 Q169 100 154 108Z" else
            "M92 105 L99 105 Q111 92 130 105 L133 110 Q111 95 99 111Z M153 107 Q164 93 175 99 L180 96 L175 103 Q166 98 153 110Z"
        fill(0xFFEFDB, if (broad) "M100 105 Q115 101 130 109 Q113 121 100 105Z M154 107 Q164 100 175 102 Q169 115 154 107Z" else
            "M99 108 Q111 93 131 108 Q113 125 99 108Z M154 107 Q164 95 175 101 Q172 115 154 107Z")
        for ((x,y) in listOf(115 to 107,166 to 104)) {
            val r = if (broad) 6 else 8
            dot(ink,x,y,r)
            dot(model.iris,x,y,r-1)
            dot(ink,x,y-1,r/2)
            dot(mix(model.iris,0xFFDF83,66),x+1,y+r-2,1)
            dot(0xFFFFF4,x-3,y-2,if(broad)1 else 2)
        }
        fill(ink,lash)
        line(ink,"M102 112 Q108 117 117 115 M158 109 Q164 112 169 109",.8f)
        line(lip,"M97 101 Q111 90 124 99 M155 102 Q164 94 173 96")
        fill(dark, if(broad) "M95 91 Q101 86 132 96 Q132 101 125 99 L106 93Z M152 95 Q177 80 179 88 Q173 87 156 98Z" else
            "M95 92 Q107 83 130 92 L131 95 Q107 87 95 92Z M155 93 Q167 84 177 87 Q168 87 154 96Z")
        fill(shade,"M143 105 Q140 121 152 132 L143 138 L136 133 L146 133Z")
        line(0x643530,"M145 116 L152 132 L148 135 M136 135 L139 135",1.25f)
        if (model.detail == Detail.BEARD || model.detail == Detail.MOUSTACHE) {
            line(shade,"M130 138 Q121 141 120 150 M159 136 Q165 139 167 146 M101 119 Q110 123 119 120 M158 115 L169 114",1.4f)
        }
        fill(lip,"M129 150 Q144 149 155 146 Q145 156 129 150Z")
        line(ink, when (model.cut) {
            Cut.CURLS, Cut.WAVE -> "M124 146 Q141 157 157 144"
            Cut.THICKET, Cut.BOB -> "M126 148 Q141 152 155 147 L158 145"
            Cut.PLAIT, Cut.MANE -> "M130 151 Q144 148 154 150"
            else -> if (broad) "M130 150 L146 149 L155 147" else "M128 148 Q139 154 156 146"
        },1.35f)
        line(shade,"M138 157 Q144 159 149 156",1.5f)
        if (model.detail == Detail.FRECKLES) for (x in listOf(99,104,109,114,118,123,130,134,158,162,167,171))
            dot(0xA45D3D,x,122+x*x%7,1)
    }

    private fun backHair() {
        val shape = when (model.cut) {
            Cut.BOB -> "M108 169 Q70 187 42 157 L50 160 Q26 128 45 73 Q68 12 132 29 Q198 30 194 109 Q193 139 209 148 Q184 164 154 156Z"
            Cut.THICKET -> "M88 171 L61 157 L64 164 L43 137 L51 140 L29 85 L50 89 L30 61 L53 66 L47 37 L68 49 Q72 21 112 22 L98 12 L156 26 L155 14 L189 52 L205 46 L194 78 L205 77 L178 138Z"
            Cut.TOPKNOT -> "M64 98 C6 77 46 6 79 29 Q123 -3 140 42Z"
            Cut.CURLS -> "M89 169 Q52 182 44 150 Q14 140 29 116 Q0 81 37 67 Q24 37 64 34 Q61 8 93 17 Q128 -1 143 24 Q181 7 186 39 Q224 51 204 83 Q220 105 180 130Z"
            Cut.MANE -> "M11 243 Q63 212 45 127 Q28 39 98 25 Q202 11 192 122 Q176 190 231 224 Q202 239 157 192 L67 235 L81 219Z"
            Cut.BRAID, Cut.PLAIT -> "M106 172 Q47 185 38 129 Q22 64 77 35 Q147 2 188 66 L180 119Z"
            Cut.PART, Cut.CROP -> "M91 163 L65 151 L52 118 Q23 67 82 35 Q137 6 174 41 L193 66 L184 101Z"
            Cut.WAVE -> "M75 171 Q27 155 44 129 Q12 117 42 78 Q23 65 56 45 Q63 12 114 27 Q152 9 181 47 Q219 59 188 91 Q203 118 178 126Z"
        }
        cel(dark,shape)
        if (model.cut == Cut.BRAID || model.cut == Cut.PLAIT) {
            for (i in 0..5) {
                val x = 62-i*3
                val y = 140+i*16
                cel(hair, "M$x $y q-28 -5 -10 22 l10 6 q26 -16 14 -28Z")
                line(shine,"M${x-14} ${y+6} q2 7 13 13 M${x+10} ${y+5} l-9 8",2f)
            }
            cel(brass,"M34 230 L58 230 L54 238 L37 238Z")
            cel(dark,"M39 238 Q40 250 24 260 H56 L52 238Z")
        }
    }

    private fun fringe() {
        val crown = when (model.cut) {
            Cut.CROP -> "M61 122 Q27 77 67 47 L60 44 L95 32 L91 24 L124 29 L124 21 Q185 22 187 85 L169 69 L171 79 L142 66 L146 74 L107 68 L93 86 L88 80 L83 112 L75 101 L77 119Z"
            Cut.PART -> "M62 121 Q33 92 61 59 Q66 24 132 32 Q166 17 189 56 Q204 74 183 99 Q188 73 147 57 Q151 88 129 99 Q143 79 132 65 Q110 89 77 91 L84 128 Q72 115 62 121Z"
            Cut.TOPKNOT -> "M62 122 Q29 61 86 37 C126 17 196 30 184 95 Q179 68 150 62 L140 67 Q113 59 91 89 Q79 109 94 140 Q79 131 78 117Z"
            Cut.THICKET -> "M61 122 L38 95 L62 96 L39 72 L63 78 L59 41 L91 48 L86 26 L118 36 L113 15 L149 41 L154 23 L181 55 L201 54 L188 98 L169 74 L176 89 L144 70 L150 98 L124 73 L102 102 L105 80 L87 113 L80 101 L82 129Z"
            Cut.CURLS -> "M60 124 C31 124 43 102 50 101 C20 93 37 61 54 63 C35 41 69 27 78 44 C74 11 107 20 116 33 C127 10 154 21 155 38 C188 19 205 55 188 65 C213 72 193 104 181 90 Q192 69 167 67 Q154 83 138 68 Q127 93 111 84 Q92 111 87 95 Q78 114 90 130 Q75 115 60 124Z"
            Cut.BOB -> "M40 146 Q13 30 107 26 Q193 15 195 97 L180 75 L183 88 L156 71 L163 84 L133 79 L134 65 L129 80 L102 83 L104 69 L91 89 Q79 159 104 176 Q61 170 55 132 L53 155Z"
            Cut.MANE -> "M58 156 Q15 52 87 34 Q129 11 146 39 Q192 33 189 98 Q182 75 153 62 Q162 81 168 88 Q153 84 141 61 Q122 88 85 95 Q65 171 97 206 Q73 197 61 168 L59 188Z"
            Cut.BRAID -> "M59 125 Q22 73 72 40 Q132 4 173 42 Q196 60 185 90 Q177 58 152 57 Q158 79 147 93 Q149 83 141 71 Q103 98 78 90 Q73 117 93 141 Q79 135 74 119Z"
            Cut.PLAIT -> "M61 121 Q19 61 92 30 Q167 6 194 65 L181 93 L174 69 L165 81 L164 65 Q136 95 95 95 L119 76 Q85 92 88 122 Q74 112 78 89Z"
            Cut.WAVE -> "M61 122 Q27 103 53 76 C8 49 83 16 105 31 C122 3 166 28 168 43 C211 32 219 87 183 94 Q195 72 171 72 Q153 74 149 60 Q136 100 100 87 Q123 78 120 65 Q72 107 94 135 Q80 132 74 117Z"
        }
        cel(hair,crown)
        when (model.cut) {
            Cut.CURLS -> {
                line(shine,"M50 84 Q45 69 60 69 M63 52 Q65 43 75 49 M92 43 Q86 27 102 34 M114 59 Q107 45 124 44 M150 55 Q150 40 165 49 M75 81 Q68 64 87 66",4f)
                line(dark,"M55 90 Q74 99 68 83 M81 51 Q100 68 104 45 M124 66 Q145 66 139 44 M166 61 Q180 62 177 49",2f)
            }
            Cut.THICKET, Cut.CROP -> {
                fill(shine,"M57 73 L78 60 L74 50 L97 58 L96 42 L113 58 L103 56 L112 64 L91 60 L82 70 L82 64Z M124 36 L146 50 L141 52Z")
                line(dark,"M61 91 L79 80 L73 96 M112 67 L106 48 M150 57 L161 47 L164 59",1.6f)
            }
            else -> {
                fill(shine,"M57 79 Q66 50 110 39 L92 51 L120 39 L106 51 L113 50 Q89 56 69 76 L75 64Z M153 44 Q167 42 180 61 L168 54 L170 60Z")
                line(dark,"M58 107 Q46 74 78 51 M74 83 Q92 67 116 58 M132 40 Q116 30 94 36",1.3f)
                line(mix(shine,0xFFF2CA,21),"M68 61 L81 53 M90 49 L97 45",1.2f)
            }
        }
    }

    private fun accessory() {
        when (model.detail) {
            Detail.SPECTACLES -> {
                for ((x,y) in listOf(113 to 108, 166 to 105)) {
                    val r = if (x==113) 18 else 15
                    line(ink,"M${x-r} $y a$r $r 0 1 0 ${r*2} 0 a$r $r 0 1 0 ${-r*2} 0Z",2f)
                    line(0xFFF4D8,"M${x-12} $y l8 -10")
                }
                line(ink,"M131 107 Q142 101 151 106 M95 108 L73 119",2f)
            }
            Detail.HOOP -> {
                line(ink,"M81 147 C68 180 98 169 85 149",4.2f)
                line(brass,"M81 147 C68 180 98 169 85 149",2.5f)
            }
            Detail.STUD -> { dot(ink,83,146,5); dot(brass,83,146,4); dot(0xFFF5DD,82,145,2) }
            Detail.BEARD -> {
                cel(hair,"M86 117 L103 143 L129 162 L141 166 L151 161 L164 160 L181 131 Q177 176 149 194 L149 188 L139 194 Q96 174 90 151Z")
                fill(dark,"M92 136 L101 156 L102 152 L128 176 L127 170 L143 188 Q101 174 92 147Z")
                line(shine,"M115 160 L128 169 M147 174 L146 181 M153 174 L159 167")
            }
            Detail.MOUSTACHE -> cel(hair,"M144 143 Q128 137 115 154 Q127 155 144 146 Q155 151 165 146 Q155 139 144 143Z",1f)
            Detail.FEATHER -> {
                cel(0x56908A,"M63 105 Q14 75 31 17 Q41 42 56 54 L57 68 L61 62 L67 87Z")
                line(0xF9CC70,"M34 32 L68 115",2f)
                dot(ink,64,101,7); dot(brass,64,101,5)
            }
            Detail.DIADEM -> {
                line(ink,"M58 66 Q140 106 188 52",4f)
                line(brass,"M58 66 Q140 106 188 52",2.7f)
                cel(brass,"M131 80 L143 68 L152 79 L142 96Z")
                cel(0x257F83,"M136 80 L143 74 L148 79 L142 90Z",1f)
            }
            Detail.RIBBON -> {
                cel(0xAC3641,"M61 129 Q35 91 12 105 L32 137 L58 134 L27 159 L47 169 L62 137 L66 187 L80 160Z")
                dot(ink,60,133,7); dot(brass,60,133,6)
            }
            Detail.FRECKLES, Detail.SCAR -> Unit
        }
    }
}
