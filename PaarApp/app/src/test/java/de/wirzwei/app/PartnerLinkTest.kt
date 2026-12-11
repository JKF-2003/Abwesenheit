package de.wirzwei.app

import de.wirzwei.app.location.LinkMessage
import de.wirzwei.app.location.PairCrypto
import de.wirzwei.app.location.PartnerLink
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.Socket

class PartnerLinkTest {

    @Test fun codeFormat() {
        val c = PairCrypto.newCode()
        assertEquals(12, c.length)
        assertEquals(c, PairCrypto.normalize(PairCrypto.pretty(c).lowercase()))
    }

    @Test fun encryptRoundTripAndWrongKey() {
        val k = PairCrypto.key("ABCDEFGHJKLM")
        val data = "hallo".toByteArray()
        val enc = PairCrypto.encrypt(k, data)
        assertArrayEquals(data, PairCrypto.decrypt(k, enc))
        assertNull(PairCrypto.decrypt(PairCrypto.key("ABCDEFGHJKLN"), enc))
    }

    @Test fun topicDoesNotRevealCode() {
        val t = PairCrypto.topicBase("ABCDEFGHJKLM")
        assertEquals(t, PairCrypto.topicBase("abcd-efgh-jklm"))
        assertNotEquals(t, PairCrypto.topicBase("ABCDEFGHJKLN"))
        assert(!t.contains("ABCD"))
    }

    /** Ende-zu-Ende über einen lokalen MQTT-Server (läuft nur, wenn auf localhost:1883 einer läuft). */
    @Test fun partnerReceivesRetainedLocation() {
        assumeTrue(runCatching { Socket("localhost", 1883).close() }.isSuccess)
        PartnerLink.brokers = listOf("tcp://localhost:1883")
        val code = PairCrypto.newCode()

        // "Partner"-Handy legt verschlüsselten Standort als retained message ab
        val other = MqttAsyncClient("tcp://localhost:1883", "test-other", MemoryPersistence())
        other.connect().waitForCompletion(5000)
        val json = """{"t":"loc","name":"Lisa","lat":52.52,"lng":13.405,"acc":12.0,"ts":1}"""
        val payload = PairCrypto.encrypt(PairCrypto.key(code), json.toByteArray())
        other.publish(PairCrypto.topicBase(code) + "/partnerDevice", MqttMessage(payload).apply { isRetained = true; qos = 1 })
            .waitForCompletion(5000)

        // Eigenes Handy verbindet sich danach und bekommt den Standort sofort
        PartnerLink.connect(code, "myDevice")
        val deadline = System.currentTimeMillis() + 5000
        while (PartnerLink.partner.value == null && System.currentTimeMillis() < deadline) Thread.sleep(50)
        val p = PartnerLink.partner.value
        assertNotNull(p)
        assertEquals("Lisa", p!!.name)
        assertEquals(52.52, p.location!!.lat, 1e-9)

        // Eigene Nachricht kommt beim Partner verschlüsselt an
        val received = java.util.concurrent.ArrayBlockingQueue<ByteArray>(4)
        other.subscribe(PairCrypto.topicBase(code) + "/myDevice", 1) { _, m -> received.add(m.payload) }
            .waitForCompletion(5000)
        PartnerLink.publishBlocking(LinkMessage("hi", "Max"))
        val raw = received.poll(5, java.util.concurrent.TimeUnit.SECONDS)
        assertNotNull(raw)
        assert(!String(raw!!).contains("Max")) // verschlüsselt
        assert(String(PairCrypto.decrypt(PairCrypto.key(code), raw)!!).contains("\"name\":\"Max\""))

        // Partner trennt → leere retained message → Partner verschwindet
        other.publish(PairCrypto.topicBase(code) + "/partnerDevice", MqttMessage(ByteArray(0)).apply { isRetained = true; qos = 1 })
            .waitForCompletion(5000)
        val d2 = System.currentTimeMillis() + 5000
        while (PartnerLink.partner.value != null && System.currentTimeMillis() < d2) Thread.sleep(50)
        assertNull(PartnerLink.partner.value)

        PartnerLink.disconnect()
        other.disconnect().waitForCompletion(5000)
        other.close()
    }
}
