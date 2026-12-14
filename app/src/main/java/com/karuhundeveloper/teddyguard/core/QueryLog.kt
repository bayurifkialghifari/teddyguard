package com.karuhundeveloper.teddyguard.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class QueryEntry(
    val id: Long,
    val host: String,
    val qType: Int,
    val blocked: Boolean,
    val timestamp: Long,
)

/**
 * In-memory ring buffer for the activity log. It is intentionally not written
 * to disk: the log disappears when the service process stops.
 */
object QueryLog {
    private const val MAX_ENTRIES = 2000
    private const val PUBLISH_INTERVAL_MS = 300L

    private val entries = ArrayDeque<QueryEntry>()
    private val lock = Any()
    private var nextId = 1L
    private var lastPublish = 0L

    private val _entries = MutableStateFlow<List<QueryEntry>>(emptyList())
    val entriesFlow = _entries.asStateFlow()

    fun record(host: String, qType: Int, blocked: Boolean) {
        val entry = QueryEntry(
            id = synchronized(lock) { nextId++ },
            host = host,
            qType = qType,
            blocked = blocked,
            timestamp = System.currentTimeMillis(),
        )
        synchronized(lock) {
            entries.addFirst(entry)
            while (entries.size > MAX_ENTRIES) entries.removeLast()
            // Only publish while the log is on screen, and at most a few times
            // per second, so the resolver never copies the buffer per query.
            val now = entry.timestamp
            if (_entries.subscriptionCount.value > 0 &&
                now - lastPublish >= PUBLISH_INTERVAL_MS
            ) {
                lastPublish = now
                _entries.value = entries.toList()
            }
        }
    }

    /** Publishes the current buffer, used when the log screen opens. */
    fun refresh() {
        synchronized(lock) {
            _entries.value = entries.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
            lastPublish = 0
            _entries.value = emptyList()
        }
    }
}
