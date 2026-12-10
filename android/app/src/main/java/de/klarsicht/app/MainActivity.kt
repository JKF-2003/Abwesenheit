package de.klarsicht.app

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs
    private val main = Handler(Looper.getMainLooper())
    private lateinit var dnsSwitch: MaterialSwitch
    private var updatingSwitch = false

    private val vpnConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (VpnService.prepare(this) == null) {
            prefs.dnsEnabled = true
            DnsVpnService.start(this)
        } else {
            prefs.dnsEnabled = false
        }
        refresh()
    }

    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            main.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)
        dnsSwitch = findViewById(R.id.dnsSwitch)

        findViewById<Button>(R.id.guardButton).setOnClickListener { explainAccessibility() }
        findViewById<Button>(R.id.batteryButton).setOnClickListener {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }
        findViewById<Button>(R.id.settingsButton).setOnClickListener {
            if (Relapse.isLocked(prefs)) return@setOnClickListener
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        dnsSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingSwitch) return@setOnCheckedChangeListener
            if (checked) {
                val consent = VpnService.prepare(this)
                if (consent != null) vpnConsent.launch(consent) else {
                    prefs.dnsEnabled = true
                    DnsVpnService.start(this)
                }
            } else {
                if (Relapse.isLocked(prefs)) { refresh(); return@setOnCheckedChangeListener }
                prefs.dnsEnabled = false
                DnsVpnService.stop(this)
            }
            main.postDelayed({ refresh() }, 400)
        }
    }

    override fun onResume() {
        super.onResume()
        // Filter ggf. neu starten (z. B. nach geänderter Sperrliste)
        if (prefs.dnsEnabled && VpnService.prepare(this) == null) DnsVpnService.start(this)
        main.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        main.removeCallbacks(ticker)
    }

    private fun accessibilityEnabled(): Boolean {
        if (GuardService.instance != null) return true
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        val me = ComponentName(this, GuardService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(me, ignoreCase = true) }
    }

    private fun explainAccessibility() {
        AlertDialog.Builder(this)
            .setTitle("Bedienungshilfe aktivieren")
            .setMessage(
                "Klarsicht braucht die Bedienungshilfe, um\n\n" +
                    "• den Bildschirm regelmäßig lokal auf Nacktheit zu prüfen,\n" +
                    "• die aufgerufene Webseite in Browsern zu erkennen,\n" +
                    "• gesperrte Apps zu verlassen und die Sperre durchzusetzen.\n\n" +
                    "Alles bleibt auf deinem Handy. Was du tippst, wird nicht ausgewertet.\n\n" +
                    "Tippe im nächsten Bildschirm auf „Installierte Apps“ → „Klarsicht“ → einschalten.\n\n" +
                    "Tipp: Wenn Android die Einstellung als „eingeschränkt“ ausgraut, öffne " +
                    "Einstellungen → Apps → Klarsicht → ⋮ → „Eingeschränkte Einstellungen zulassen“.",
            )
            .setPositiveButton("Zu den Einstellungen") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun refresh() {
        val guardOn = accessibilityEnabled()
        findViewById<TextView>(R.id.guardStatus).text =
            if (guardOn) "✅ Aktiv – Bildschirm, Apps und Browser werden überwacht."
            else "⚠️ Nicht aktiv. Ohne Bedienungshilfe kann Klarsicht nichts erkennen."
        findViewById<Button>(R.id.guardButton).visibility = if (guardOn) View.GONE else View.VISIBLE

        updatingSwitch = true
        dnsSwitch.isChecked = prefs.dnsEnabled && DnsVpnService.running
        updatingSwitch = false

        val pm = getSystemService(PowerManager::class.java)
        findViewById<View>(R.id.batteryCard).visibility =
            if (pm.isIgnoringBatteryOptimizations(packageName)) View.GONE else View.VISIBLE

        val locked = Relapse.isLocked(prefs)
        findViewById<View>(R.id.lockCard).visibility = if (locked) View.VISIBLE else View.GONE
        if (locked) {
            val until = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(prefs.lockUntil))
            findViewById<TextView>(R.id.lockText).text =
                "🔒 Sperre aktiv bis $until (noch ${Relapse.formatRemaining(prefs.lockUntil - System.currentTimeMillis())}).\n" +
                    "Einstellungen sind während der Sperre nicht änderbar."
        }
        findViewById<Button>(R.id.settingsButton).isEnabled = !locked

        val day = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val week = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        val history = prefs.history
        val last = history.lastOrNull()
        val cleanFor = if (last == null) "bisher kein Vorfall" else {
            val min = (System.currentTimeMillis() - last) / 60_000
            when {
                min < 1 -> "weniger als 1 Minute"
                min < 60 -> "$min Minuten"
                min < 48 * 60 -> "${min / 60} Std ${min % 60} Min"
                else -> "${min / 1440} Tagen"
            }
        }
        findViewById<TextView>(R.id.stats).text = buildString {
            append("📊 Statistik\n")
            append("Heute: ${history.count { it >= day }} · Letzte 7 Tage: ${history.count { it >= week }}\n")
            append("Ohne Vorfall seit: $cleanFor\n")
            append("Bis zur Sperre: ${prefs.windowLog.size} von ${prefs.relapseThreshold} Vorfällen " +
                "(in ${LockDuration.format(prefs.relapseWindowMin * 60)})")
            if (prefs.lockEnabled) append("\nSperrdauer: ${LockDuration.format(prefs.lockDurationSec)}")
        }
    }
}
