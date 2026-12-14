package com.karuhundeveloper.teddyguard.vpn

import java.nio.charset.StandardCharsets

/**
 * A DNS query taken out of a TUN packet together with the information needed
 * to send the answer back to the requesting app.
 */
data class ParsedQuery(
    val sourceAddress: ByteArray,
    val destinationAddress: ByteArray,
    val sourcePort: Int,
    val destinationPort: Int,
    val message: DnsMessage,
)

data class DnsMessage(
    val id: Int,
    val flags: Int,
    val host: String,
    val qType: Int,
    val payload: ByteArray,
    val questionEnd: Int,
)

/**
 * Minimal IPv4/UDP DNS packet handling. TeddyGuard only routes DNS servers
 * into the tunnel, so only UDP DNS needs to be understood here.
 */
object DnsPacket {

    const val RCODE_SERVFAIL = 2
    const val RCODE_NXDOMAIN = 3

    fun parseQuery(packet: ByteArray, length: Int): ParsedQuery? {
        if (length < 28) return null
        if ((packet[0].toInt() and 0xF0) != 0x40) return null

        val headerLength = (packet[0].toInt() and 0x0F) * 4
        if (headerLength < 20 || length < headerLength + 8) return null

        val totalLength = readU16(packet, 2)
        if (totalLength < headerLength + 8 || totalLength > length) return null
        if ((packet[9].toInt() and 0xFF) != 17) return null

        val udpOffset = headerLength
        val destinationPort = readU16(packet, udpOffset + 2)
        if (destinationPort != 53) return null

        val udpLength = readU16(packet, udpOffset + 4)
        if (udpLength < 8 || udpOffset + udpLength > totalLength) return null

        val dnsLength = udpLength - 8
        if (dnsLength < 12) return null
        val dnsStart = udpOffset + 8
        val dns = packet.copyOfRange(dnsStart, dnsStart + dnsLength)

        val id = readU16(dns, 0)
        val flags = readU16(dns, 2)
        if (flags and 0x8000 != 0) return null // A response, not a query.
        if (readU16(dns, 4) != 1) return null // Only one question is supported.

        var cursor = 12
        val name = StringBuilder()
        while (true) {
            if (cursor >= dns.size) return null
            val labelLength = dns[cursor].toInt() and 0xFF
            if (labelLength == 0) {
                cursor++
                break
            }
            if (labelLength and 0xC0 != 0) return null // Compression in a question.
            if (labelLength > 63 || cursor + 1 + labelLength > dns.size) return null
            if (name.isNotEmpty()) name.append('.')
            name.append(String(dns, cursor + 1, labelLength, StandardCharsets.US_ASCII))
            cursor += 1 + labelLength
            if (name.length > 253) return null
        }
        if (cursor + 4 > dns.size) return null

        val qType = readU16(dns, cursor)
        val questionEnd = cursor + 4
        val host = name.toString().lowercase()
        if (host.isEmpty()) return null

        return ParsedQuery(
            sourceAddress = packet.copyOfRange(12, 16),
            destinationAddress = packet.copyOfRange(16, 20),
            sourcePort = readU16(packet, udpOffset),
            destinationPort = destinationPort,
            message = DnsMessage(
                id = id,
                flags = flags,
                host = host,
                qType = qType,
                payload = dns,
                questionEnd = questionEnd,
            ),
        )
    }

    /**
     * Builds a response without an answer section, used for blocked domains and
     * upstream failures.
     */
    fun buildErrorResponse(query: DnsMessage, rcode: Int): ByteArray {
        val questionLength = query.questionEnd - 12
        if (questionLength < 0 || query.questionEnd > query.payload.size) return ByteArray(0)

        val response = ByteArray(12 + questionLength)
        System.arraycopy(query.payload, 0, response, 0, response.size)

        val flags = 0x8000 or (query.flags and 0x7900) or 0x0080 or (rcode and 0x000F)
        response[2] = ((flags ushr 8) and 0xFF).toByte()
        response[3] = (flags and 0xFF).toByte()
        for (i in 6..11) response[i] = 0
        return response
    }

    /** Wraps a DNS payload in an IPv4/UDP packet addressed back to the client. */
    fun buildUdpResponse(query: ParsedQuery, dnsPayload: ByteArray): ByteArray {
        val totalLength = 20 + 8 + dnsPayload.size
        if (totalLength > 65535) return ByteArray(0)

        val output = ByteArray(totalLength)
        output[0] = 0x45
        writeU16(output, 2, totalLength)
        writeU16(output, 4, 0)
        writeU16(output, 6, 0x4000)
        output[8] = 64
        output[9] = 17

        // The reply comes from the address the client asked, and goes back to
        // the address the query came from.
        System.arraycopy(query.destinationAddress, 0, output, 12, 4)
        System.arraycopy(query.sourceAddress, 0, output, 16, 4)
        writeU16(output, 10, checksum(output, 0, 20))

        val udp = 20
        writeU16(output, udp, query.destinationPort)
        writeU16(output, udp + 2, query.sourcePort)
        writeU16(output, udp + 4, 8 + dnsPayload.size)
        writeU16(output, udp + 6, 0) // The UDP checksum is optional for IPv4.
        System.arraycopy(dnsPayload, 0, output, udp + 8, dnsPayload.size)
        return output
    }

    private fun readU16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)

    private fun writeU16(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = ((value ushr 8) and 0xFF).toByte()
        bytes[offset + 1] = (value and 0xFF).toByte()
    }

    private fun checksum(bytes: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var i = offset
        while (i < offset + length) {
            sum += readU16(bytes, i)
            i += 2
        }
        while (sum ushr 16 != 0) sum = (sum and 0xFFFF) + (sum ushr 16)
        return sum.inv() and 0xFFFF
    }
}
