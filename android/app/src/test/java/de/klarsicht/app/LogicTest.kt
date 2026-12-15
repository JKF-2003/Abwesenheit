package de.klarsicht.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainBlocklistTest {
    private val list = DomainBlocklist(listOf("pornhub.com", "xvideos.com", "onlyfans.com"), listOf("beispiel.de"))

    @Test fun blocksDomainsAndSubdomains() {
        assertTrue(list.isBlocked("pornhub.com"))
        assertTrue(list.isBlocked("www.pornhub.com"))
        assertTrue(list.isBlocked("https://de.pornhub.com/view_video.php?x=1"))
        assertTrue(list.isBlocked("m.beispiel.de"))
        assertTrue(list.isBlocked("irgendwas.xxx"))
        assertTrue(list.isBlocked("free-porn-videos.net")) // Stichwort im Hostnamen
    }

    @Test fun allowsSearchWordsAndNormalSites() {
        // Tippen/Suchen nach Wörtern bleibt erlaubt
        assertFalse(list.isBlocked("porno"))
        assertFalse(list.isBlocked("porno videos"))
        assertFalse(list.isBlocked("google.com/search?q=porno"))
        assertFalse(list.isBlocked("https://www.google.com/search?q=pornhub"))
        assertFalse(list.isBlocked("wikipedia.org"))
        assertFalse(list.isBlocked("sussex.ac.uk"))
    }

    @Test fun keywordsCanBeDisabled() {
        val strict = DomainBlocklist(emptyList(), emptyList(), useKeywords = false)
        assertFalse(strict.isBlocked("free-porn-videos.net"))
    }

    @Test fun normalizeHost() {
        assertEquals("example.com", DomainBlocklist.normalizeHost("HTTPS://user@Example.com:8080/a"))
        assertNull(DomainBlocklist.normalizeHost("zwei worte"))
        assertNull(DomainBlocklist.normalizeHost("porno"))
    }
}

class DetectionTest {
    private fun scores(vararg pairs: Pair<String, Float>) = FloatArray(Detection.LABELS.size).also { a ->
        for ((l, v) in pairs) a[Detection.LABELS.indexOf(l)] = v
    }

    @Test fun exposedIsBlocked() {
        val v = Detection.evaluate(scores("FEMALE_BREAST_EXPOSED" to 0.7f, "FACE_FEMALE" to 0.6f), 0.5f, false)
        assertTrue(v.hit)
        // sehr sicher → auch ohne weiteres Körperteil
        assertTrue(Detection.evaluate(scores("FEMALE_BREAST_EXPOSED" to 0.8f), 0.5f, false).hit)
    }

    @Test fun objectsAndHandsAreNotBlocked() {
        // Werkzeug: einzelne Klasse mittelstark, kein Mensch im Bild
        assertFalse(Detection.evaluate(scores("MALE_GENITALIA_EXPOSED" to 0.62f), 0.5f, false).hit)
        assertFalse(Detection.evaluate(scores("ANUS_EXPOSED" to 0.7f), 0.5f, true).hit)
        // Hand in Nahaufnahme: Modell meint „Füße“ – zählt nicht als Mensch
        assertFalse(Detection.evaluate(scores("FEMALE_BREAST_EXPOSED" to 0.6f, "FEET_EXPOSED" to 0.8f,
            "ARMPITS_EXPOSED" to 0.5f), 0.5f, false).hit)
        // echter Mensch im Bild → wird erkannt
        assertTrue(Detection.evaluate(scores("MALE_GENITALIA_EXPOSED" to 0.65f, "BELLY_EXPOSED" to 0.5f), 0.5f, false).hit)
    }

    @Test fun underwearOnlyWhenEnabled() {
        val s = scores("FEMALE_GENITALIA_COVERED" to 0.8f, "BELLY_EXPOSED" to 0.5f)
        assertFalse(Detection.evaluate(s, 0.5f, includeCovered = false).hit)
        assertTrue(Detection.evaluate(s, 0.5f, includeCovered = true).hit)
    }

    @Test fun coveredBreastNeedsBareBelly() {
        assertFalse(Detection.evaluate(scores("FEMALE_BREAST_COVERED" to 0.9f), 0.5f, true).hit)
        assertTrue(Detection.evaluate(scores("FEMALE_BREAST_COVERED" to 0.9f, "BELLY_EXPOSED" to 0.6f), 0.5f, true).hit)
    }

    @Test fun shirtlessManIsFine() {
        assertFalse(Detection.evaluate(scores("MALE_BREAST_EXPOSED" to 0.95f, "FACE_MALE" to 0.9f), 0.32f, true).hit)
    }
}

class RelapseTest {
    @Test fun locksAfterThreshold() {
        val hour = 3_600_000L
        var log = emptyList<Long>()
        var d = Relapse.decide(log, 0, hour, 3); assertFalse(d.lock); log = d.log
        d = Relapse.decide(log, 60_000, hour, 3); assertFalse(d.lock); log = d.log
        d = Relapse.decide(log, 120_000, hour, 3); assertTrue(d.lock)
        assertTrue(d.log.isEmpty())
    }

    @Test fun duplicatesWithin30sCountOnce() {
        val d1 = Relapse.decide(emptyList(), 0, 3_600_000, 2)
        val d2 = Relapse.decide(d1.log, 10_000, 3_600_000, 2)
        assertFalse(d2.counted)
        assertFalse(d2.lock)
    }

    @Test fun oldIncidentsExpire() {
        val d = Relapse.decide(listOf(0L), 2 * 3_600_000L, 3_600_000L, 2)
        assertFalse(d.lock)
        assertEquals(1, d.log.size)
    }
}

class DnsPacketTest {
    private fun query(name: String): ByteArray {
        val dns = mutableListOf<Byte>()
        dns += listOf(0x12, 0x34, 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, 0).map { it.toByte() }
        for (label in name.split('.')) { dns += label.length.toByte(); dns += label.toByteArray().toList() }
        dns += listOf(0, 0, 1, 0, 1).map { it.toByte() }
        val payload = dns.toByteArray()
        val total = 28 + payload.size
        val p = ByteArray(total)
        p[0] = 0x45; p[2] = (total shr 8).toByte(); p[3] = total.toByte(); p[8] = 64; p[9] = 17
        byteArrayOf(10, 111, 222.toByte(), 1).copyInto(p, 12)
        byteArrayOf(10, 111, 222.toByte(), 2).copyInto(p, 16)
        p[20] = (40000 shr 8).toByte(); p[21] = 40000.toByte(); p[23] = 53
        p[24] = ((8 + payload.size) shr 8).toByte(); p[25] = (8 + payload.size).toByte()
        payload.copyInto(p, 28)
        return p
    }

    @Test fun parsesAndAnswers() {
        val pkt = query("www.pornhub.com")
        val q = DnsPacket.parse(pkt, pkt.size)!!
        assertEquals("www.pornhub.com", q.name)
        assertEquals(40000, q.srcPort)
        val resp = DnsPacket.blockedResponse(q.dns)
        assertEquals(0x12, resp[0].toInt() and 0xFF)
        assertEquals(0x81, resp[2].toInt() and 0xFF)  // QR + RD
        assertEquals(3, resp[3].toInt() and 0x0F)      // NXDOMAIN
        val ip = DnsPacket.buildResponse(q, resp)
        assertEquals(0, DnsPacket.checksum(ip, 0, 20))  // gültige IP-Prüfsumme
        assertEquals(53, DnsPacket.u16(ip, 20))
        assertEquals(40000, DnsPacket.u16(ip, 22))
        assertEquals(2, ip[15].toInt() and 0xFF) // Absender = DNS-Adresse
    }

    @Test fun ignoresNonDns() {
        val pkt = query("a.de"); pkt[23] = 80
        assertNull(DnsPacket.parse(pkt, pkt.size))
    }
}

class LockDurationTest {
    @Test fun sliderRoundTripAndRange() {
        assertEquals(1L, LockDuration.fromSlider(0))
        assertEquals(86_400L, LockDuration.fromSlider(LockDuration.SLIDER_MAX))
        for (sec in listOf(1L, 30L, 60L, 120L, 180L, 300L, 600L, 3600L, 86_400L)) {
            val back = LockDuration.fromSlider(LockDuration.toSlider(sec))
            assertTrue("$sec -> $back", kotlin.math.abs(back - sec) <= sec / 50 + 1)
        }
        // links fein: die ersten Schritte sind einzelne Sekunden
        assertTrue(LockDuration.fromSlider(100) <= 4)
    }

    @Test fun formatting() {
        assertEquals("45 Sek", LockDuration.format(45))
        assertEquals("10 Min", LockDuration.format(600))
        assertEquals("1 Std 2 Min 5 Sek", LockDuration.format(3725))
        assertEquals("24 Std", LockDuration.format(999_999))
    }
}

class WhatsAppReportTest {
    @Test fun normalizesNumbers() {
        assertEquals("491761234567", WhatsAppReport.normalizeNumber("+49 176 1234567"))
        assertEquals("491761234567", WhatsAppReport.normalizeNumber("0176 1234567"))
        assertEquals("491761234567", WhatsAppReport.normalizeNumber("0049 (176) 123-4567"))
        assertEquals("436641234567", WhatsAppReport.normalizeNumber("+43 664 1234567"))
        assertNull(WhatsAppReport.normalizeNumber(""))
        assertNull(WhatsAppReport.normalizeNumber("123"))
    }

    @Test fun buildsMessage() {
        assertEquals("Ich wurde heute rückfällig.", WhatsAppReport.buildMessage("", " "))
        assertEquals("Ich wurde heute rückfällig.\nGrund: Stress",
            WhatsAppReport.buildMessage("Ich wurde heute rückfällig.", "Stress"))
    }

    @Test
    fun protectionPhases() {
        val h = 3600_000L
        assertEquals(Protection.Phase.OFF, Protection.status(false, 0, 24 * h, 1000).phase)
        assertEquals(Protection.Phase.ACTIVE, Protection.status(true, 0, 24 * h, 1000).phase)
        val req = 10 * h
        val pending = Protection.status(true, req, 24 * h, req + h)
        assertEquals(Protection.Phase.PENDING, pending.phase)
        assertEquals(23 * h, pending.remainingMs)
        assertTrue(pending.guarding)
        val rel = Protection.status(true, req, 24 * h, req + 24 * h + 1)
        assertEquals(Protection.Phase.RELEASED, rel.phase)
        assertFalse(rel.guarding)
        assertEquals(Protection.Phase.ACTIVE, Protection.status(true, req, 24 * h, req + 25 * h + 1).phase)
    }

    @Test
    fun protectionScreens() {
        val settings = "com.android.settings"
        val marker = "ausschließlich auf deinem Handy"
        assertTrue(Protection.isDangerousScreen(settings, listOf("Klarsicht", "Öffnen", "Stopp erzwingen", "Deinstallieren"), "Klarsicht", marker))
        assertTrue(Protection.isDangerousScreen("com.google.android.packageinstaller", listOf("Klarsicht", "Möchtest du diese App deinstallieren?"), "Klarsicht", marker))
        assertTrue(Protection.isDangerousScreen(settings, listOf("Die Analyse passiert ausschließlich auf deinem Handy"), "Klarsicht", marker))
        // Andere App-Info-Seite oder Liste ohne gefährliche Knöpfe
        assertFalse(Protection.isDangerousScreen(settings, listOf("WhatsApp", "Deinstallieren"), "Klarsicht", marker))
        assertFalse(Protection.isDangerousScreen(settings, listOf("Apps", "Klarsicht", "WhatsApp", "Chrome"), "Klarsicht", marker))
        // Keine Einstellungs-App (z. B. Chat über Klarsicht)
        assertFalse(Protection.isDangerousScreen("com.whatsapp", listOf("Klarsicht deinstallieren?"), "Klarsicht", marker))
    }

    @Test
    fun settingsProtection() {
        val m = 60_000L
        val w = Protection.SETTINGS_WINDOW_MS
        val off = Protection.status(false, 0, 0, 1000, w)
        val active = Protection.status(true, 0, 5 * m, 1000, w)
        val pending = Protection.status(true, 1000, 5 * m, 1000 + m, w)
        val released = Protection.status(true, 1000, 5 * m, 1000 + 6 * m, w)
        assertEquals(Protection.Phase.RELEASED, released.phase)
        assertEquals(Protection.Phase.ACTIVE, Protection.status(true, 1000, 5 * m, 1000 + 21 * m, w).phase)
        val uninstallOn = Protection.status(true, 0, 0, 1000)
        val uninstallOff = Protection.status(false, 0, 0, 1000)
        assertFalse(Protection.coreLocked(uninstallOff, off))
        assertTrue(Protection.coreLocked(uninstallOn, off))
        assertTrue(Protection.coreLocked(uninstallOff, active))
        assertTrue(Protection.coreLocked(uninstallOn, pending))
        assertFalse(Protection.coreLocked(uninstallOn, released))
    }

    @Test
    fun remainingToTheSecond() {
        assertEquals("1 T 02 Std 03 Min 10 Sek", Protection.formatRemaining((26 * 3600 + 3 * 60 + 9) * 1000L + 200))
        assertEquals("1 Std 30 Min 00 Sek", Protection.formatRemaining(90 * 60_000L))
        assertEquals("1 Min 09 Sek", Protection.formatRemaining(69_000L))
        assertEquals("9 Sek", Protection.formatRemaining(9_000L))
    }
}
