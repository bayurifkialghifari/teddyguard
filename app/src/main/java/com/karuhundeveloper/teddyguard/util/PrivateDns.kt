package com.karuhundeveloper.teddyguard.util

import android.content.Context
import android.provider.Settings

object PrivateDns {
    /**
     * Strict Private DNS (a hostname instead of automatic/off) resolves through
     * the system's own DoT connection and can bypass the VPN DNS server.
     */
    fun isStrict(context: Context): Boolean = try {
        Settings.Global.getString(context.contentResolver, "private_dns_mode") == "hostname"
    } catch (_: Exception) {
        false
    }
}
