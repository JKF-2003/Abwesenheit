package de.klarsicht.app

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors

/**
 * Lokaler DNS-Filter über die VPN-Schnittstelle von Android.
 *
 * Es wird KEIN Internetverkehr umgeleitet – nur DNS-Anfragen (Namensauflösung)
 * laufen über diesen Dienst. Gesperrte Domains bekommen "existiert nicht" als
 * Antwort, alle anderen werden an einen Familien-DNS (Standard: Cloudflare for
 * Families 1.1.1.3, der zusätzlich Hunderttausende Erwachsenenseiten kennt)
 * weitergereicht. Funktioniert in allen Apps und Browsern.
 */
class DnsVpnService : VpnService() {

    companion object {
        private const val TAG = "KlarsichtDNS"
        const val ACTION_START = "de.klarsicht.app.DNS_START"
        const val ACTION_STOP = "de.klarsicht.app.DNS_STOP"
        private const val VPN_ADDRESS = "10.111.222.1"
        private const val VPN_DNS = "10.111.222.2"

        /** Firefox prüft diese Domain: NXDOMAIN → Firefox schaltet sein eigenes DoH ab. */
        private val ALWAYS_BLOCK = setOf("use-application-dns.net")

        @Volatile var running = false
            private set

        val UPSTREAMS = mapOf(
            "1.1.1.3" to "1.0.0.3",               // Cloudflare for Families (Malware + Erwachsene)
            "185.228.168.10" to "185.228.169.11", // CleanBrowsing Adult Filter
            "208.67.222.123" to "208.67.220.123", // OpenDNS FamilyShield
            "1.1.1.1" to "1.0.0.1",               // Cloudflare (nur Klarsicht-Liste)
        )

        fun start(context: Context) {
            context.startService(Intent(context, DnsVpnService::class.java).setAction(ACTION_START))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, DnsVpnService::class.java).setAction(ACTION_STOP))
        }
    }

    private var tun: ParcelFileDescriptor? = null
    private var reader: Thread? = null
    private val pool = Executors.newFixedThreadPool(6)
    private lateinit var prefs: Prefs
    @Volatile private var blocklist: DomainBlocklist? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            shutdown()
            stopSelf()
            return START_NOT_STICKY
        }
        blocklist = DomainBlocklist.fromPrefs(this, prefs)
        if (tun == null) establish()
        return START_STICKY
    }

    private fun establish() {
        val pfd = try {
            Builder()
                .setSession("Klarsicht DNS-Filter")
                .addAddress(VPN_ADDRESS, 32)
                .addDnsServer(VPN_DNS)
                .addRoute(VPN_DNS, 32) // nur DNS läuft durch den Tunnel
                .setMtu(1500)
                .setBlocking(true)
                .establish()
        } catch (t: Throwable) {
            Log.e(TAG, "VPN konnte nicht gestartet werden", t)
            null
        } ?: run { stopSelf(); return }

        tun = pfd
        running = true
        reader = Thread({ readLoop(pfd) }, "klarsicht-dns").also { it.start() }
        Log.i(TAG, "DNS-Filter aktiv, Upstream ${prefs.dnsUpstream}")
    }

    private fun readLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buf = ByteArray(32767)
        try {
            while (!Thread.currentThread().isInterrupted) {
                val n = input.read(buf)
                if (n <= 0) continue
                val query = DnsPacket.parse(buf, n) ?: continue
                pool.execute { handle(query, output) }
            }
        } catch (t: Throwable) {
            if (running) Log.w(TAG, "Lesefehler", t)
        }
    }

    private fun handle(q: DnsPacket.Query, output: FileOutputStream) {
        val name = q.name
        val answer = if (name != null && (name in ALWAYS_BLOCK || isBlocked(name))) {
            DnsPacket.blockedResponse(q.dns)
        } else {
            forward(q.dns) ?: return
        }
        val packet = DnsPacket.buildResponse(q, answer)
        synchronized(output) {
            try { output.write(packet) } catch (_: Throwable) {}
        }
    }

    private fun isBlocked(name: String): Boolean =
        (blocklist ?: DomainBlocklist.fromPrefs(this, prefs).also { blocklist = it }).isBlocked(name)

    private fun forward(dns: ByteArray): ByteArray? {
        val primary = prefs.dnsUpstream
        val servers = listOfNotNull(primary, UPSTREAMS[primary])
        for (server in servers) {
            try {
                DatagramSocket().use { socket ->
                    protect(socket) // eigene Anfrage nicht wieder in den Tunnel schicken
                    socket.soTimeout = 4000
                    val addr = InetAddress.getByName(server)
                    socket.send(DatagramPacket(dns, dns.size, addr, 53))
                    val resp = ByteArray(4096)
                    val packet = DatagramPacket(resp, resp.size)
                    socket.receive(packet)
                    return resp.copyOf(packet.length)
                }
            } catch (t: Throwable) {
                Log.d(TAG, "Upstream $server fehlgeschlagen: ${t.message}")
            }
        }
        return null
    }

    private fun shutdown() {
        running = false
        reader?.interrupt()
        reader = null
        try { tun?.close() } catch (_: Throwable) {}
        tun = null
    }

    override fun onRevoke() {
        shutdown()
        super.onRevoke()
    }

    override fun onDestroy() {
        shutdown()
        pool.shutdownNow()
        super.onDestroy()
    }
}
