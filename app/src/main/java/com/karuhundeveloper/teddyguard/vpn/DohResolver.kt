package com.karuhundeveloper.teddyguard.vpn

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

/**
 * DNS over HTTPS client. Sockets are protected so TeddyGuard's own lookups can
 * never be routed back into its tunnel.
 */
class DohResolver(private val protectSocket: (Socket) -> Boolean) {

    private val endpoints = listOf(
        "https://1.1.1.1/dns-query",
        "https://8.8.8.8/dns-query",
    )

    private val client: OkHttpClient = OkHttpClient.Builder()
        .socketFactory(ProtectedSocketFactory(protectSocket))
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val cache = object : LinkedHashMap<String, CacheEntry>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean =
            size > 512
    }

    fun resolve(message: DnsMessage): ByteArray? {
        val key = "${message.host}|${message.qType}"
        val now = System.currentTimeMillis()

        synchronized(cache) {
            val hit = cache[key]
            if (hit != null && hit.expiresAt > now) {
                return hit.payload.copyOf().also { cached ->
                    cached[0] = message.payload[0]
                    cached[1] = message.payload[1]
                }
            }
        }

        for (endpoint in endpoints) {
            val payload = fetch(endpoint, message.payload) ?: continue
            if (payload.size < 12 || (payload[2].toInt() and 0x80) == 0) continue
            synchronized(cache) {
                cache[key] = CacheEntry(payload, now + CACHE_TTL_MS)
            }
            return payload
        }
        return null
    }

    private fun fetch(endpoint: String, query: ByteArray): ByteArray? = try {
        val request = Request.Builder()
            .url(endpoint)
            .post(query.toRequestBody(DNS_MEDIA_TYPE))
            .header("Accept", DNS_MEDIA_TYPE.toString())
            .header("User-Agent", "TeddyGuard/1.0")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                null
            } else {
                response.body?.bytes()
            }
        }
    } catch (_: Exception) {
        null
    }

    private data class CacheEntry(val payload: ByteArray, val expiresAt: Long)

    private class ProtectedSocketFactory(
        private val protectSocket: (Socket) -> Boolean,
    ) : SocketFactory() {

        private fun protectedSocket(): Socket = Socket().also { protectSocket(it) }

        override fun createSocket(): Socket = protectedSocket()

        override fun createSocket(host: String?, port: Int): Socket = protectedSocket()

        override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
            protectedSocket()

        override fun createSocket(host: InetAddress?, port: Int): Socket = protectedSocket()

        override fun createSocket(
            address: InetAddress?,
            port: Int,
            localAddress: InetAddress?,
            localPort: Int,
        ): Socket = protectedSocket()
    }

    private companion object {
        const val CACHE_TTL_MS = 60_000L
        val DNS_MEDIA_TYPE = "application/dns-message".toMediaType()
    }
}
