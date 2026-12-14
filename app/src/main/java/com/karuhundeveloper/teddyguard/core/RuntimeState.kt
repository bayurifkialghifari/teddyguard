package com.karuhundeveloper.teddyguard.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Process-wide state shared by the VPN service, the activity and the QS tile.
 * Everything here is written from background threads and observed on main.
 */
object RuntimeState {
    val running = MutableStateFlow(false)
    val starting = MutableStateFlow(false)
    val blockedToday = MutableStateFlow(0L)
    val queriesToday = MutableStateFlow(0L)
    val filterRules = MutableStateFlow(0)
    val filtersUpdatedAt = MutableStateFlow(0L)
    val privateDnsStrict = MutableStateFlow(false)

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errors = _errors

    fun error(message: String) {
        _errors.tryEmit(message)
    }
}
