package com.karuhundeveloper.teddyguard

import com.karuhundeveloper.teddyguard.filter.DomainMatcher
import com.karuhundeveloper.teddyguard.vpn.DnsPacket
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class DnsPacketTest {

    @Test
    fun parsesAnIpv4UdpDnsQuery() {
        val packet = queryPacket(id = 0x1234, host = "ads.example.com", qType = 1)
        val parsed = DnsPacket.parseQuery(packet, packet.size)

        assertNotNull(parsed)
        parsed!!
        assertEquals(0x1234, parsed.message.id)
        assertEquals("ads.example.com", parsed.message.host)
        assertEquals(1, parsed.message.qType)
        assertEquals(53, parsed.destinationPort)
        assertEquals(40000, parsed.sourcePort)
        assertArrayEquals(byteArrayOf(10, 111, 222.toByte(), 1), parsed.sourceAddress)
        assertArrayEquals(byteArrayOf(10, 111, 222.toByte(), 2), parsed.destinationAddress)
    }

    @Test
    fun ignoresNonDnsTraffic() {
        val packet = queryPacket(id = 1, host = "example.com", qType = 1)
        packet[23] = 443.toByte() // destination port 443
        assertEquals(null, DnsPacket.parseQuery(packet, packet.size))
    }

    @Test
    fun buildsNxdomainWithoutAnswers() {
        val packet = queryPacket(id = 0xABCD, host = "doubleclick.net", qType = 1)
        val query = DnsPacket.parseQuery(packet, packet.size)!!
        val response = DnsPacket.buildErrorResponse(query.message, DnsPacket.RCODE_NXDOMAIN)

        assertEquals(0xABCD, ((response[0].toInt() and 0xFF) shl 8) or (response[1].toInt() and 0xFF))
        assertTrue(response[2].toInt() and 0x80 != 0) // QR
        assertEquals(3, response[3].toInt() and 0x0F) // NXDOMAIN
        assertEquals(1, ((response[4].toInt() and 0xFF) shl 8) or (response[5].toInt() and 0xFF))
        assertEquals(0, ((response[6].toInt() and 0xFF) shl 8) or (response[7].toInt() and 0xFF))
    }

    @Test
    fun swapsAddressesAndPortsInTheReply() {
        val packet = queryPacket(id = 7, host = "example.com", qType = 1)
        val query = DnsPacket.parseQuery(packet, packet.size)!!
        val reply = DnsPacket.buildUdpResponse(query, ByteArray(12))

        assertArrayEquals(byteArrayOf(10, 111, 222.toByte(), 2), reply.copyOfRange(12, 16))
        assertArrayEquals(byteArrayOf(10, 111, 222.toByte(), 1), reply.copyOfRange(16, 20))
        assertEquals(53, ((reply[20].toInt() and 0xFF) shl 8) or (reply[21].toInt() and 0xFF))
        assertEquals(40000, ((reply[22].toInt() and 0xFF) shl 8) or (reply[23].toInt() and 0xFF))
    }

    @Test
    fun parentDomainBlocksSubdomainsButAllowlistWins() {
        val matcher = DomainMatcher(
            blocked = setOf("doubleclick.net", "google-analytics.com"),
            allowed = setOf("safe.doubleclick.net"),
        )

        assertTrue(matcher.isBlocked("ads.g.doubleclick.net"))
        assertTrue(matcher.isBlocked("doubleclick.net."))
        assertTrue(matcher.isBlocked("www.google-analytics.com"))
        assertEquals(false, matcher.isBlocked("safe.doubleclick.net"))
        assertEquals(false, matcher.isBlocked("example.com"))
    }

    private fun queryPacket(id: Int, host: String, qType: Int): ByteArray {
        val dns = ByteArrayOutputStream()
        dns.write((id ushr 8) and 0xFF)
        dns.write(id and 0xFF)
        dns.write(0x01) // RD
        dns.write(0x00)
        dns.write(0x00)
        dns.write(0x01) // QDCOUNT
        repeat(6) { dns.write(0) }
        host.split('.').forEach { label ->
            dns.write(label.length)
            dns.write(label.toByteArray())
        }
        dns.write(0)
        dns.write((qType ushr 8) and 0xFF)
        dns.write(qType and 0xFF)
        dns.write(0x00)
        dns.write(0x01) // IN

        val payload = dns.toByteArray()
        val total = 20 + 8 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = ((total ushr 8) and 0xFF).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[8] = 64
        packet[9] = 17
        packet[12] = 10
        packet[13] = 111
        packet[14] = 222.toByte()
        packet[15] = 1
        packet[16] = 10
        packet[17] = 111
        packet[18] = 222.toByte()
        packet[19] = 2
        packet[20] = (40000 ushr 8).toByte()
        packet[21] = 40000.toByte()
        packet[23] = 53
        val udpLength = 8 + payload.size
        packet[24] = ((udpLength ushr 8) and 0xFF).toByte()
        packet[25] = (udpLength and 0xFF).toByte()
        System.arraycopy(payload, 0, packet, 28, payload.size)
        return packet
    }
}
