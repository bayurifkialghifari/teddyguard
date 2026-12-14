package com.karuhundeveloper.teddyguard.core

import android.content.Context
import java.time.LocalDate

/**
 * Keeps today's counters in memory and flushes them to SharedPreferences in
 * small batches so a busy resolver does not touch disk for every packet.
 */
object Stats {
    private const val PREFS = "teddyguard_stats"
    private const val KEY_DATE = "date"
    private const val KEY_BLOCKED = "blocked"
    private const val KEY_QUERIES = "queries"

    private var appContext: Context? = null
    private var day = ""
    private var blocked = 0L
    private var queries = 0L
    private var dirty = false

    @Synchronized
    fun attach(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val prefs = appContext!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        day = prefs.getString(KEY_DATE, "").orEmpty()
        val today = LocalDate.now().toString()

        if (day == today) {
            blocked = prefs.getLong(KEY_BLOCKED, 0L)
            queries = prefs.getLong(KEY_QUERIES, 0L)
        } else {
            day = today
            blocked = 0
            queries = 0
            dirty = true
            persistLocked()
        }
        RuntimeState.blockedToday.value = blocked
        RuntimeState.queriesToday.value = queries
    }

    @Synchronized
    fun record(isBlocked: Boolean) {
        rollOverLocked()
        queries++
        if (isBlocked) blocked++
        RuntimeState.queriesToday.value = queries
        RuntimeState.blockedToday.value = blocked
        dirty = true
        if (queries % 20L == 0L) persistLocked()
    }

    @Synchronized
    fun flush() {
        if (dirty) persistLocked()
    }

    private fun rollOverLocked() {
        val today = LocalDate.now().toString()
        if (day == today) return
        day = today
        blocked = 0
        queries = 0
        dirty = true
        RuntimeState.blockedToday.value = 0
        RuntimeState.queriesToday.value = 0
    }

    private fun persistLocked() {
        val context = appContext ?: return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DATE, day)
            .putLong(KEY_BLOCKED, blocked)
            .putLong(KEY_QUERIES, queries)
            .apply()
        dirty = false
    }
}
