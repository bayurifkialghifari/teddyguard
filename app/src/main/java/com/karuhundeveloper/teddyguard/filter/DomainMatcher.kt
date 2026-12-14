package com.karuhundeveloper.teddyguard.filter

/**
 * Matches a hostname against a domain set. A parent domain entry also covers
 * every subdomain, so "doubleclick.net" blocks "ads.g.doubleclick.net".
 */
class DomainMatcher(
    private val blocked: Set<String>,
    private val allowed: Set<String>,
) {

    val blockedCount: Int get() = blocked.size

    fun isBlocked(host: String): Boolean {
        val normalized = normalize(host)
        if (normalized.isEmpty()) return false
        if (matches(normalized, allowed)) return false
        return matches(normalized, blocked)
    }

    private fun matches(host: String, domains: Set<String>): Boolean {
        if (domains.isEmpty()) return false
        var current = host
        while (true) {
            if (current in domains) return true
            val dot = current.indexOf('.')
            if (dot < 0) return false
            current = current.substring(dot + 1)
        }
    }

    companion object {
        fun normalize(host: String): String = host.trim().lowercase().trimEnd('.')
    }
}
