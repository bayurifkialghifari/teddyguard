package com.karuhundeveloper.teddyguard.filter

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Domains the user explicitly allowed from the activity log. An entry also
 * covers subdomains, matching the behaviour of the block list.
 */
object AllowlistStore {
    private const val PREFS = "teddyguard_allowlist"
    private const val KEY_DOMAINS = "domains"

    private val domainPattern =
        Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")

    private val _domains = MutableStateFlow<Set<String>>(emptySet())
    val domains = _domains.asStateFlow()

    fun load(context: Context) {
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_DOMAINS, emptySet())
            .orEmpty()
        _domains.value = stored
            .map { DomainMatcher.normalize(it) }
            .filter { isValidDomain(it) }
            .toSet()
    }

    fun snapshot(): Set<String> = _domains.value

    fun add(context: Context, domain: String): Boolean {
        val normalized = DomainMatcher.normalize(domain)
        if (!isValidDomain(normalized)) return false
        val updated = _domains.value + normalized
        persist(context, updated)
        return true
    }

    fun remove(context: Context, domain: String) {
        val updated = _domains.value - DomainMatcher.normalize(domain)
        persist(context, updated)
    }

    fun isValidDomain(domain: String): Boolean =
        domain.length in 3..253 && domainPattern.matches(domain)

    /** Checks a host against the given allowed set, including parent domains. */
    fun matches(host: String, domains: Set<String>): Boolean {
        if (domains.isEmpty()) return false
        var current = DomainMatcher.normalize(host)
        while (true) {
            if (current in domains) return true
            val dot = current.indexOf('.')
            if (dot < 0) return false
            current = current.substring(dot + 1)
        }
    }

    private fun persist(context: Context, domains: Set<String>) {
        _domains.value = domains
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_DOMAINS, HashSet(domains))
            .apply()
        BlocklistRepository.onAllowlistChanged()
    }
}
