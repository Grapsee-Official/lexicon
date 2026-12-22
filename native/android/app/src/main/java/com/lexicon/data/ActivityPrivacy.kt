package com.lexicon.data

import android.content.Context

// Saved notes and drafts own their modification dates. Hide edits made during
// a pause from the activity index without rewriting the original documents.
internal data class ActivityWindow(
    val clearedThrough: Long = 0L,
    val pausedSince: Long? = null,
    val hidden: List<LongRange> = emptyList(),
) {
    fun visible(date: Long): Boolean =
        (clearedThrough == 0L || date > clearedThrough) &&
            (pausedSince == null || date < pausedSince) &&
            hidden.none { date in it }

    fun change(recording: Boolean, now: Long): ActivityWindow =
        when {
            !recording && pausedSince == null -> copy(pausedSince = now)
            recording && pausedSince != null ->
                copy(
                    pausedSince = null,
                    hidden = hidden + listOf(pausedSince..maxOf(now, pausedSince)),
                )
            else -> this
        }
}

internal class ActivityPrivacy(context: Context) {
    private val store = context.getSharedPreferences("activity", 0)
    val recording
        get() = store.getBoolean("enabled", true) && !store.getBoolean("focus", false)

    private val window =
        ActivityWindow(
            store.getLong("cleared", 0L),
            store.getLong("paused", 0L).takeIf { it > 0 },
            store.getStringSet("intervals", emptySet()).orEmpty().mapNotNull { range ->
                val a = range.substringBefore(':').toLongOrNull()
                val b = range.substringAfter(':').toLongOrNull()
                if (a != null && b != null) a..b else null
            },
        )

    fun visible(date: Long) = window.visible(date)

    fun update(focus: Boolean, enabled: Boolean) {
        val next = window.change(enabled && !focus, System.currentTimeMillis())
        store
            .edit()
            .putBoolean("focus", focus)
            .putBoolean("enabled", enabled)
            .putLong("paused", next.pausedSince ?: 0)
            .putStringSet("intervals", next.hidden.map { "${it.first}:${it.last}" }.toSet())
            .apply()
    }

    fun clearIndex() {
        store.edit().putLong("cleared", System.currentTimeMillis()).remove("intervals").apply()
    }
}
