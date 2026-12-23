package com.lexicon.world

import kotlin.math.abs

/** A clerk looks up before lifting the pen. Only time spent writing advances the ink. */
internal class CounterMotion {
    private var lastTime: Long? = null
    private var arrival: Long? = null
    private var talkingSince: Long? = null
    var writingTime = 0L
        private set
    var rise = 0f
        private set
    var exposure = 0
        private set

    fun update(now: Long, visitor: Boolean, dialogue: Boolean, reduced: Boolean, offset: Int) {
        val dt = (now - (lastTime ?: now)).coerceAtLeast(0)
        lastTime = now
        if (visitor && arrival == null) arrival = now
        if (!visitor) arrival = null
        if (dialogue && visitor) {
            if (talkingSince == null) talkingSince = now
        } else talkingSince = null
        if (reduced) {
            rise = if (visitor) 1f else 0f
            exposure = if (visitor) 2 else 0
            return
        }
        val elapsed = arrival?.let { now - it }
        if (elapsed == null) rise = (rise - dt / 360f).coerceAtLeast(0f)
        else if (elapsed > 80) rise = (rise + dt / 320f).coerceAtMost(1f)
        if (!visitor && rise == 0f) writingTime += dt
        val speech = talkingSince?.let { now - it }
        exposure = when {
            (now + offset) % 4310 < 125 -> 1
            speech != null && rise == 1f && speech in 300..1750 && speech % 650 in 0..160 -> 3
            visitor || rise > .3f -> 2
            else -> 0
        }
    }

    companion object {
        fun withinReach(feet: Point, x: Float, y: Float, scale: Float): Boolean =
            abs(feet.x - x) <= 68f * scale && feet.y - y in 42f * scale..117f * scale
    }
}
