package com.karuhundeveloper.teddyguard.filter

import android.content.Context
import com.karuhundeveloper.teddyguard.core.RuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Holds the active domain set. The bundled list is used on first launch, while
 * updates are written to internal storage.
 */
object BlocklistRepository {
    private const val ASSET_NAME = "blocklist.txt"
    private const val FILE_NAME = "filters.txt"
    private const val PREFS = "teddyguard_filters"
    private const val KEY_UPDATED_AT = "updated_at"
    private const val MIN_RULES = 1000

    private val UPDATE_URL = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"
    private const val FALLBACK_URL = "https://cdn.jsdelivr.net/gh/StevenBlack/hosts@master/hosts"
    private val WHITESPACE = Regex("\\s+")
    private val IP_PREFIXES = setOf("0.0.0.0", "127.0.0.1", "::1")

    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var blockedSet: Set<String> = emptySet()

    @Volatile
    private var matcher = DomainMatcher(emptySet(), emptySet())

    @Volatile
    private var loaded = false

    val updating = MutableStateFlow(false)

    fun isBlocked(host: String): Boolean = matcher.isBlocked(host)

    fun ensureLoadedAsync(context: Context) {
        if (loaded) return
        scope.launch { ensureLoaded(context.applicationContext) }
    }

    suspend fun ensureLoaded(context: Context) = withContext(Dispatchers.IO) {
        ensureLoadedBlocking(context)
    }

    fun ensureLoadedBlocking(context: Context) {
        synchronized(lock) {
            if (loaded) return

            AllowlistStore.load(context)
            val stored = File(context.filesDir, FILE_NAME)
            val storedRules = try {
                if (stored.exists() && stored.length() > 1024L) {
                    stored.bufferedReader().use { reader -> parse(reader.lineSequence()) }
                } else {
                    emptySet()
                }
            } catch (_: Exception) {
                emptySet()
            }

            val rules = if (storedRules.size >= MIN_RULES) {
                storedRules
            } else {
                context.assets.open(ASSET_NAME).bufferedReader().use { reader ->
                    parse(reader.lineSequence())
                }
            }

            blockedSet = rules
            matcher = DomainMatcher(rules, AllowlistStore.snapshot())
            RuntimeState.filterRules.value = rules.size
            RuntimeState.filtersUpdatedAt.value = context
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getLong(KEY_UPDATED_AT, 0L)
            loaded = true
        }
    }

    fun onAllowlistChanged() {
        synchronized(lock) {
            matcher = DomainMatcher(blockedSet, AllowlistStore.snapshot())
        }
    }

    suspend fun update(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        if (updating.value) {
            return@withContext Result.failure(IllegalStateException("An update is already running"))
        }
        updating.value = true
        try {
            var lastError: Throwable = IOException("Download failed")
            var rules: Set<String>? = null

            for (url in listOf(UPDATE_URL, FALLBACK_URL)) {
                try {
                    val parsed = parse(fetch(url).lineSequence())
                    if (parsed.size >= MIN_RULES) {
                        rules = parsed
                        break
                    }
                    lastError = IOException("Not enough rules from $url")
                } catch (error: Exception) {
                    lastError = error
                }
            }

            val downloaded = rules
                ?: return@withContext Result.failure(lastError)

            val destination = File(context.filesDir, FILE_NAME)
            val temporary = File(context.filesDir, "$FILE_NAME.tmp")
            temporary.bufferedWriter().use { writer ->
                downloaded.forEach { domain ->
                    writer.write(domain)
                    writer.newLine()
                }
            }
            if (!temporary.renameTo(destination)) {
                temporary.copyTo(destination, overwrite = true)
                temporary.delete()
            }

            synchronized(lock) {
                blockedSet = downloaded
                matcher = DomainMatcher(downloaded, AllowlistStore.snapshot())
                RuntimeState.filterRules.value = downloaded.size
            }

            val now = System.currentTimeMillis()
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_UPDATED_AT, now)
                .apply()
            RuntimeState.filtersUpdatedAt.value = now
            Result.success(downloaded.size)
        } catch (error: Throwable) {
            Result.failure(error)
        } finally {
            updating.value = false
        }
    }

    private fun fetch(url: String): String {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "TeddyGuard/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            return response.body?.string() ?: throw IOException("Empty response")
        }
    }

    private fun parse(lines: Sequence<String>): Set<String> {
        val rules = HashSet<String>(128000)
        for (raw in lines) {
            var line = raw.trim()
            if (line.isEmpty() || line.startsWith('#') || line.startsWith('!')) continue

            val comment = line.indexOf('#')
            if (comment >= 0) line = line.substring(0, comment).trim()
            if (line.isEmpty()) continue

            val parts = line.split(WHITESPACE)
            val candidate = when {
                parts.size >= 2 && parts[0] in IP_PREFIXES -> parts[1]
                parts.size == 1 -> parts[0]
                else -> continue
            }

            val domain = DomainMatcher.normalize(candidate)
            if (AllowlistStore.isValidDomain(domain)) rules.add(domain)
        }
        return rules
    }
}
