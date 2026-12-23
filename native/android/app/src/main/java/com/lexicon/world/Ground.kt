package com.lexicon.world

import kotlin.math.max
import kotlin.math.min

// The survey measures the traveller's feet. A single step must be covered by
// the floor for its entire length, including crossings between adjacent rooms.
internal class Ground private constructor(private val floor: List<Tile>) {
    private data class Tile(val l: Int, val t: Int, val r: Int, val b: Int) {
        operator fun contains(p: Point) = p.x >= l && p.x <= r && p.y >= t && p.y <= b

        fun overlap(other: Tile): Point? {
            val x = max(l, other.l)
            val y = max(t, other.t)
            val right = min(r, other.r)
            val bottom = min(b, other.b)
            return if (right > x && bottom > y) Point((x + right) / 2f, (y + bottom) / 2f) else null
        }

        fun clip(a: Point, z: Point): Pair<Float, Float>? {
            var enter = 0f
            var leave = 1f
            fun axis(v: Float, d: Float, low: Int, high: Int): Boolean {
                if (d == 0f) return v >= low && v <= high
                val start = (low - v) / d
                val end = (high - v) / d
                enter = max(enter, min(start, end))
                leave = min(leave, max(start, end))
                return enter <= leave
            }
            if (!axis(a.x, z.x - a.x, l, r) || !axis(a.y, z.y - a.y, t, b)) return null
            return enter to leave
        }
    }

    operator fun contains(p: Point) = floor.any { p in it }

    private fun clear(a: Point, z: Point): Boolean {
        var reached = 0f
        for ((enter, leave) in floor.mapNotNull { it.clip(a, z) }.sortedBy { it.first }) {
            if (enter > reached) return false
            reached = max(reached, leave)
            if (reached >= 1f) return true
        }
        return false
    }

    // Each overlap joins two convex floor patches. Precompute the permanent
    // graph once, then attach the endpoints to it when a tap comes in.
    private val portals = floor.flatMapIndexed { i, tile ->
        floor.take(i).mapNotNull(tile::overlap)
    }.distinct()
    private val edges = portals.associateWith { a ->
        portals.filter { b -> a != b && floor.any { a in it && b in it } }
    }

    fun route(start: Point, end: Point): Pathway? {
        if (start !in this || end !in this) return null
        if (clear(start, end)) return Pathway("", "", listOf(start, end))
        val prev = mutableMapOf<Point, Point>()
        val best = mutableMapOf(start to 0f)
        val open = mutableSetOf(start)
        while (open.isNotEmpty()) {
            val p = open.minBy { best.getValue(it) + it.distance(end) }
            if (p == end) break
            open.remove(p)
            val adjacent = edges[p] ?: portals.filter { q -> floor.any { p in it && q in it } }
            val options = if (floor.any { p in it && end in it }) adjacent + end else adjacent
            for (q in options) {
                val distance = best.getValue(p) + p.distance(q)
                if (distance >= (best[q] ?: Float.POSITIVE_INFINITY)) continue
                prev[q] = p
                best[q] = distance
                open.add(q)
            }
        }
        if (end !in prev) return null
        val path = generateSequence(end) { prev[it] }.toList().asReversed()
        val points = mutableListOf(start)
        var i = 0
        while (i < path.lastIndex) {
            i = (path.lastIndex downTo i + 1).first { clear(path[i], path[it]) }
            points.add(path[i])
        }
        return Pathway("", "", points)
    }

    companion object {
        private fun surface(draw: ((Int, Int, Int, Int) -> Unit) -> Unit): Ground {
            val tiles = mutableListOf<Tile>()
            draw { l,t,r,b -> tiles.add(Tile(l,t,r,b)) }
            return Ground(tiles)
        }
        val surveys by lazy {
            mapOf(
                Alderwick.valley to surface { floor ->
                    floor(150,724,539,920)
                    floor(78,697,504,820)
                    floor(188,645,498,759)
                    floor(459,789,738,857)
                    floor(370,465,410,671) // stone bridge
                    floor(110,373,577,478)
                    floor(235,315,487,444)
                    floor(461,270,519,395)
                    floor(494,355,635,438)
                    floor(563,409,684,463)
                    floor(657,437,691,524)
                },
                Alderwick.house to surface { floor ->
                    floor(340,226,460,403)
                    floor(75,397,726,474)
                    floor(322,440,470,705)
                    floor(75,640,725,812)
                    floor(193,789,596,915)
                },
                Alderwick.pilots to surface { floor ->
                    floor(80,244,721,293)
                    floor(285,126,512,275)
                    floor(80,278,290,459)
                    floor(511,278,720,459)
                    floor(80,415,720,468)
                    floor(287,443,518,703)
                    floor(80,634,720,767)
                    floor(345,742,455,932)
                },
                Alderwick.ferry to surface { floor ->
                    floor(164,809,276,826)
                    for (i in 0..10) {
                        val x = 265 + i*9
                        val y = 818 - i*6
                        floor(x-9,y-9,x+9,y+9)
                    }
                    floor(346,735,637,768)
                    floor(367,592,448,748)
                    floor(293,539,657,614)
                    floor(594,360,658,584)
                    floor(621,316,695,390)
                    floor(195,345,635,380)
                    floor(174,363,247,471)
                    floor(203,448,293,522)
                    floor(258,490,332,569)
                }
            )
        }
    }
}

internal val District.ground get() = Ground.surveys.getValue(this)

private val landmarks = mapOf(
    "desks" to Point(178,565), "dispatch" to Point(613,565), "master" to Point(400,160),
    "hearth" to Point(164,340), "arms" to Point(635,340),
    "captain" to Point(165,173), "roll" to Point(165,558), "beacon" to Point(635,155),
    "chart" to Point(400,350), "stores" to Point(635,550), "mill" to Point(148,307),
    "hall" to Point(489,203), "smith" to Point(642,719), "inn" to Point(544,677),
    "bell" to Point(198,294), "cairn" to Point(635,257)
)

internal fun District.atTap(p: Point): Stop? = stops.values.firstOrNull { p.distance(it.at) <= 28f }
    ?: stops.values.firstOrNull { stop -> landmarks[stop.id]?.let { p.distance(it) < 66f } == true }
