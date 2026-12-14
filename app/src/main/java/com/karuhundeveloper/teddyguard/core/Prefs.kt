package com.karuhundeveloper.teddyguard.core

import android.content.Context

object Prefs {
    private const val FILE = "teddyguard_prefs"
    private const val KEY_EXCLUDED = "excluded_apps"

    fun excludedApps(context: Context): Set<String> {
        val stored = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getStringSet(KEY_EXCLUDED, emptySet())
            .orEmpty()
        return stored.toSet()
    }

    fun setExcludedApps(context: Context, packages: Set<String>) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_EXCLUDED, packages.toSet())
            .apply()
    }
}
