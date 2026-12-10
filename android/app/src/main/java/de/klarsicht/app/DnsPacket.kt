package de.klarsicht.app

/**
 * Minimaler IPv4/UDP/DNS-Parser für den lokalen DNS-Filter.
 * Reine Byte-Logik ohne Android-Abhängigkeiten (per Unit-Test geprüft).
 */
object DnsPacket {

    class Query(
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val srcPort: Int,
        val dstPort: Int,
        val dns: ByteArray,
        val name: String?,
    )

    /** Liest ein IPv4-UDP-Paket an Port 53. Gibt null zurück für alles andere. */
    fun parse(packet: ByteArray, length: Int): Query? {
        if (length < 28) return null
        val version = (packet[0].toInt() shr 4) and 0xF
        if (version != 4) return null
        val ihl = (packet[0].toInt() and 0xF) * 4
        if (packet[9].toInt() != 17) return null // UDP
        val totalLen = u16(packet, 2).coerceAtMost(length)
        if (totalLen < ihl + 8) return null
        val srcPort = u16(packet, ihl)
        val dstPort = u16(packet, ihl + 2)
        if (dstPort != 53) return null
        val dns = packet.copyOfRange(ihl + 8, totalLen)
        if (dns.size < 12) return null
        return Query(
            srcIp = packet.copyOfRange(12, 16),
            dstIp = packet.copyOfRange(16, 20),
            srcPort = srcPort,
            dstPort = dstPort,
            dns = dns,
            name = questionName(dns),
        )
    }

    /** Erster Name im Frageteil, z. B. "www.example.com". */
    fun questionName(dns: ByteArray): String? {
        if (dns.size < 12 || u16(dns, 4) < 1) return null
        val sb = StringBuilder()
        var i = 12
        while (i < dns.size) {
            val len = dns[i].toInt() and 0xFF
            if (len == 0) return sb.toString().lowercase()
            if (len and 0xC0 != 0) return null // Kompression im Fragenteil unüblich
            if (i + 1 + len > dns.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (j in 1..len) sb.append((dns[i + j].toInt() and 0xFF).toChar())
            i += len + 1
        }
        return null
    }

    /** Ende des ersten Frageteils (Name + QTYPE + QCLASS). */
    private fun questionEnd(dns: ByteArray): Int {
        var i = 12
        while (i < dns.size) {
            val len = dns[i].toInt() and 0xFF
            if (len == 0) return (i + 1 + 4).coerceAtMost(dns.size)
            i += len + 1
        }
        return dns.size
    }

    /** Antwort "Domain existiert nicht" (NXDOMAIN) auf eine Anfrage. */
    fun blockedResponse(query: ByteArray): ByteArray {
        val end = questionEnd(query)
        val r = query.copyOfRange(0, end)
        // QR=1 setzen, Opcode und RD beibehalten, AA und TC löschen
        r[2] = ((query[2].toInt() and 0x79) or 0x80).toByte()
        r[3] = (0x80 or 0x03).toByte() // RA=1, RCODE=3 (NXDOMAIN)
        put16(r, 4, 1)  // QDCOUNT
        put16(r, 6, 0)  // ANCOUNT
        put16(r, 8, 0)  // NSCOUNT
        put16(r, 10, 0) // ARCOUNT
        return r
    }

    /** Baut ein IPv4/UDP-Antwortpaket (Absender/Empfänger vertauscht). */
    fun buildResponse(q: Query, dnsPayload: ByteArray): ByteArray {
        val total = 20 + 8 + dnsPayload.size
        val p = ByteArray(total)
        p[0] = 0x45
        put16(p, 2, total)
        put16(p, 4, 0)
        p[6] = 0x40 // Don't fragment
        p[8] = 64   // TTL
        p[9] = 17   // UDP
        System.arraycopy(q.dstIp, 0, p, 12, 4)
        System.arraycopy(q.srcIp, 0, p, 16, 4)
        put16(p, 10, checksum(p, 0, 20))
        put16(p, 20, q.dstPort)
        put16(p, 22, q.srcPort)
        put16(p, 24, 8 + dnsPayload.size)
        put16(p, 26, 0) // UDP-Prüfsumme ist bei IPv4 optional
        System.arraycopy(dnsPayload, 0, p, 28, dnsPayload.size)
        return p
    }

    fun checksum(b: ByteArray, off: Int, len: Int): Int {
        var sum = 0L
        var i = off
        while (i < off + len - 1) {
            sum += u16(b, i)
            i += 2
        }
        if (len % 2 == 1) sum += (b[off + len - 1].toInt() and 0xFF) shl 8
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return (sum.inv() and 0xFFFF).toInt()
    }

    fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    private fun put16(b: ByteArray, i: Int, v: Int) {
        b[i] = (v shr 8).toByte()
        b[i + 1] = v.toByte()
    }
}
