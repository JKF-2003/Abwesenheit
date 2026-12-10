package de.klarsicht.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService

/** Startet den DNS-Filter nach einem Neustart wieder (die Bedienungshilfe startet Android selbst). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = Prefs(context)
        if (prefs.dnsEnabled && VpnService.prepare(context) == null) {
            try { DnsVpnService.start(context) } catch (_: Throwable) {}
        }
    }
}
