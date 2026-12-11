package de.wirzwei.app.location

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.UUID
import javax.crypto.spec.SecretKeySpec

/** Was ein Handy über sich veröffentlicht. "hi" = verbunden, teilt aber gerade nicht. "loc" = Standort. */
@Serializable
data class LinkMessage(
    val t: String,
    val name: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val acc: Float? = null,
    val ts: Long = System.currentTimeMillis()
)

data class PartnerStatus(
    val name: String,
    val lastSeen: Long,
    val location: SharedLocation?
)

data class SharedLocation(
    val lat: Double,
    val lng: Double,
    val accuracy: Float,
    val timestamp: Long
)

/**
 * Verbindung zum anderen Handy über einen öffentlichen MQTT-Server.
 *
 * Kein Konto und keine Einrichtung nötig: Beide Handys treffen sich unter einem
 * Kanal, der aus dem Paar-Code abgeleitet ist. Jedes Handy legt seine letzte
 * (verschlüsselte) Nachricht als "retained message" ab, sodass der Partner
 * sie beim Öffnen der App sofort bekommt.
 */
object PartnerLink {
    /** Öffentliche, kostenlose Server – der zweite springt ein, falls der erste nicht erreichbar ist. */
    var brokers = listOf("ssl://broker.emqx.io:8883", "ssl://broker.hivemq.com:8883")

    private val json = Json { ignoreUnknownKeys = true }
    private var client: MqttAsyncClient? = null
    private var code: String? = null
    private var key: SecretKeySpec? = null
    private var deviceId: String = ""

    private val _partner = MutableStateFlow<PartnerStatus?>(null)
    val partner: StateFlow<PartnerStatus?> = _partner

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private fun myTopic() = PairCrypto.topicBase(code!!) + "/" + deviceId

    /** Verbindet (blockierend – nur im Hintergrund-Thread aufrufen). Mehrfachaufrufe sind harmlos. */
    @Synchronized
    fun connect(pairCode: String, myDeviceId: String) {
        val normalized = PairCrypto.normalize(pairCode)
        val c = client
        if (c != null && code == normalized && deviceId == myDeviceId) {
            if (c.isConnected) return
        }
        disconnectInternal()
        code = normalized
        deviceId = myDeviceId
        key = PairCrypto.key(normalized)
        _partner.value = null

        var lastError: Exception? = null
        for (uri in brokers) {
            try {
                val cl = MqttAsyncClient(uri, "wz-" + UUID.randomUUID().toString().take(12), MemoryPersistence())
                cl.setCallback(callback(cl))
                val opts = MqttConnectOptions().apply {
                    isAutomaticReconnect = true
                    isCleanSession = true
                    connectionTimeout = 10
                    keepAliveInterval = 60
                    maxReconnectDelay = 30
                    isHttpsHostnameVerificationEnabled = true
                }
                cl.connect(opts).waitForCompletion(15_000)
                client = cl
                return
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Keine Verbindung")
    }

    private fun callback(cl: MqttAsyncClient) = object : MqttCallbackExtended {
        override fun connectComplete(reconnect: Boolean, serverURI: String?) {
            _connected.value = true
            runCatching { cl.subscribe(PairCrypto.topicBase(code!!) + "/+", 1) }
        }

        override fun connectionLost(cause: Throwable?) {
            _connected.value = false
        }

        override fun messageArrived(topic: String, message: MqttMessage) {
            handle(topic, message.payload)
        }

        override fun deliveryComplete(token: IMqttDeliveryToken?) {}
    }

    internal fun handle(topic: String, payload: ByteArray) {
        val sender = topic.substringAfterLast('/')
        if (sender == deviceId) return
        if (payload.isEmpty()) {
            _partner.value = null // Partner hat die Verbindung getrennt
            return
        }
        val k = key ?: return
        val plain = PairCrypto.decrypt(k, payload) ?: return
        val msg = runCatching { json.decodeFromString(LinkMessage.serializer(), plain.decodeToString()) }.getOrNull() ?: return
        val loc = if (msg.t == "loc" && msg.lat != null && msg.lng != null)
            SharedLocation(msg.lat, msg.lng, msg.acc ?: 0f, msg.ts) else null
        _partner.value = PartnerStatus(msg.name, msg.ts, loc)
    }

    /** Veröffentlicht den eigenen Status. null = eigene Daten vom Server löschen. */
    fun publish(msg: LinkMessage?) {
        val cl = client ?: return
        val k = key ?: return
        if (!cl.isConnected) return
        val payload = if (msg == null) ByteArray(0)
        else PairCrypto.encrypt(k, json.encodeToString(LinkMessage.serializer(), msg).toByteArray())
        runCatching { cl.publish(myTopic(), payload, 1, true) }
    }

    fun publishBlocking(msg: LinkMessage?) {
        val cl = client ?: return
        val k = key ?: return
        if (!cl.isConnected) return
        val payload = if (msg == null) ByteArray(0)
        else PairCrypto.encrypt(k, json.encodeToString(LinkMessage.serializer(), msg).toByteArray())
        runCatching { cl.publish(myTopic(), payload, 1, true).waitForCompletion(10_000) }
    }

    @Synchronized
    fun disconnect() = disconnectInternal()

    private fun disconnectInternal() {
        client?.let { cl ->
            runCatching { cl.disconnect().waitForCompletion(3_000) }
            runCatching { cl.close() }
        }
        client = null
        _connected.value = false
        _partner.value = null
    }
}
