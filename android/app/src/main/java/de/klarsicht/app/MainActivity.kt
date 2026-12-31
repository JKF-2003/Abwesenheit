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
    private lateinit var reportSwitch: MaterialSwitch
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

    /** Antwort auf „Geräteadministrator aktivieren“. */
    private val adminConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (pendingEnable) {
            pendingEnable = false
            prefs.protectEnabled = true
            prefs.protectRequestedAt = 0L
            if (!AdminReceiver.isActive(this)) {
                AlertDialog.Builder(this)
                    .setTitle("Schutz eingeschaltet – aber schwächer")
                    .setMessage("Ohne Geräteadministrator verhindert nur die Bedienungshilfe das Deinstallieren. " +
                        "Du kannst ihn später über „Geräteadministrator aktivieren“ nachholen.")
                    .setPositiveButton("OK", null).show()
            }
        }
        refresh()
    }
    private var pendingEnable = false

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
        reportSwitch = findViewById(R.id.reportSwitch)
        reportSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingSwitch) return@setOnCheckedChangeListener
            prefs.sp.edit().putBoolean(Prefs.REPORT_ENABLED, checked).apply()
            if (checked && WhatsAppReport.normalizeNumber(prefs.reportNumber) == null) {
                android.widget.Toast.makeText(this, "Bitte zuerst die Person auswählen", android.widget.Toast.LENGTH_LONG).show()
                openSettings()
            }
            refresh()
        }

        findViewById<Button>(R.id.guardButton).setOnClickListener { explainAccessibility() }
        findViewById<Button>(R.id.diagCopy).setOnClickListener {
            val cm = getSystemService(android.content.ClipboardManager::class.java)
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Klarsicht-Diagnose",
                findViewById<TextView>(R.id.diag).text))
            android.widget.Toast.makeText(this, "Kopiert – du kannst es jetzt einfügen", android.widget.Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.batteryButton).setOnClickListener {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }
        findViewById<Button>(R.id.settingsButton).setOnClickListener {
            if (Relapse.isLocked(prefs)) return@setOnClickListener
            openSettings()
        }
        findViewById<Button>(R.id.settingsWaitButton).setOnClickListener { chooseSettingsWait() }
        dnsSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingSwitch) return@setOnCheckedChangeListener
            if (!checked && (prefs.coreLocked() || Relapse.isLocked(prefs))) {
                refresh()
                explainVpnLocked()
                return@setOnCheckedChangeListener
            }
            if (checked) {
                val consent = VpnService.prepare(this)
                if (consent != null) vpnConsent.launch(consent) else {
                    prefs.dnsEnabled = true
                    DnsVpnService.start(this)
                }
            } else {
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
        return accessibilitySwitchedOn()
    }

    /** In den Android-Einstellungen eingeschaltet (läuft aber evtl. nicht). */
    private fun accessibilitySwitchedOn(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        val me = ComponentName(this, GuardService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(me, ignoreCase = true) }
    }

    private fun diagnosis(running: Boolean): String = buildString {
        append("🔧 Diagnose (Version ${BuildConfig.VERSION_NAME})\n")
        append("Dienst: ${if (running) "läuft seit ${Diag.time(Diag.serviceStartedAt)}" else "läuft NICHT"}\n")
        append("Scans: ${Diag.scans} · letzter: ${Diag.time(Diag.lastScanAt)}\n")
        append("Ergebnis: ${Diag.lastScanInfo}\n")
        if (Diag.lastUrl.isNotEmpty()) append("Letzte Browser-Adresse: ${Diag.lastUrl}\n")
        append("Empfindlichkeit: ${prefs.sensitivity} · Unterwäsche: ${if (prefs.blockCovered) "ja" else "nein"}\n")
        if (Diag.autoSendInfo.isNotEmpty()) append("WhatsApp-Senden: ${Diag.autoSendInfo}\n")
        val crash = Diag.lastCrash(this@MainActivity)
        if (crash.isNotEmpty()) append("\nLetzter Absturz:\n${crash.take(900)}")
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
        val running = GuardService.instance != null
        val switchedOn = accessibilitySwitchedOn()
        findViewById<TextView>(R.id.guardStatus).text = when {
            running -> "✅ Aktiv – Bildschirm, Apps und Browser werden überwacht."
            switchedOn -> "⚠️ Eingeschaltet, läuft aber nicht. Bitte in den Bedienungshilfen Klarsicht " +
                "einmal AUS und wieder EIN schalten."
            else -> "⚠️ Nicht aktiv. Ohne Bedienungshilfe kann Klarsicht nichts erkennen."
        }
        findViewById<Button>(R.id.guardButton).apply {
            visibility = if (running) View.GONE else View.VISIBLE
            text = if (switchedOn) "Bedienungshilfe neu starten" else "Bedienungshilfe aktivieren"
        }
        findViewById<TextView>(R.id.diag).text = diagnosis(running)

        updatingSwitch = true
        val vpnOn = prefs.dnsEnabled && DnsVpnService.running
        dnsSwitch.isChecked = vpnOn
        findViewById<TextView>(R.id.dnsStatus).text = when {
            vpnOn && prefs.coreLocked() -> "VPN ist AN · Ausschalten erst nach einer Freigabe"
            vpnOn -> "VPN ist AN"
            prefs.dnsEnabled -> "VPN startet … (falls es aus bleibt: Schalter aus und wieder an)"
            else -> "VPN ist AUS"
        }
        reportSwitch.isChecked = prefs.reportEnabled
        updatingSwitch = false
        val who = prefs.reportName.ifBlank { prefs.reportNumber }
        findViewById<TextView>(R.id.reportStatus).text = when {
            !prefs.reportEnabled -> "Aus – es wird keine Nachricht verschickt, weder bei Rückfällen noch bei Freigabe-Anfragen."
            !prefs.reportReady -> "An, aber noch keine gültige Nummer. Tippe auf „Einstellungen“ → „Person auswählen“."
            else -> "An – nach einem Rückfall geht eine WhatsApp-Nachricht an $who" +
                (if (prefs.protectNotify) " (auch bei Freigabe-Anfragen)." else ".")
        }

        val pm = getSystemService(PowerManager::class.java)
        findViewById<View>(R.id.batteryCard).visibility =
            if (pm.isIgnoringBatteryOptimizations(packageName)) View.GONE else View.VISIBLE

        refreshProtection(running)
        refreshSettingsProtection()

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

    // ---------------------------------------------------------------- Deinstallations-Schutz

    private fun refreshProtection(running: Boolean) {
        val st = prefs.protection()
        val text = findViewById<TextView>(R.id.protectStatus)
        val b1 = findViewById<Button>(R.id.protectButton)
        val b2 = findViewById<Button>(R.id.protectButton2)
        val wait = Protection.cooldownLabel(prefs.protectCooldownSec)
        val admin = AdminReceiver.isActive(this)
        b2.visibility = View.GONE
        when (st.phase) {
            Protection.Phase.OFF -> {
                text.text = "Aus. Klarsicht lässt sich jederzeit deinstallieren oder abschalten.\n\n" +
                    "Eingeschaltet geht das nur noch nach einer Wartezeit – so kannst du Klarsicht nicht " +
                    "im schwachen Moment entfernen, aber jederzeit mit Abstand."
                b1.text = "Schutz einschalten"
                b1.setOnClickListener { enableProtection() }
            }
            Protection.Phase.ACTIVE -> {
                text.text = buildString {
                    append("🛡 Aktiv. Deinstallieren, Bedienungshilfe ausschalten, „Beenden erzwingen“ und " +
                        "den Webseiten-Filter abschalten werden verhindert.\nWartezeit für eine Freigabe: $wait.")
                    if (!running) append("\n\n⚠️ Die Bedienungshilfe läuft nicht – so greift der Schutz nur teilweise.")
                    if (!admin) append("\n\n⚠️ Geräteadministrator ist nicht aktiv.")
                }
                b1.text = "Freigabe anfordern"
                b1.setOnClickListener { requestRelease() }
                if (!admin) {
                    b2.visibility = View.VISIBLE
                    b2.text = "Geräteadministrator aktivieren"
                    b2.setOnClickListener { adminConsent.launch(AdminReceiver.requestIntent(this)) }
                }
            }
            Protection.Phase.PENDING -> {
                text.text = "⏳ Freigabe angefordert. Noch ${Protection.formatRemaining(st.remainingMs)}, dann " +
                    "hast du 60 Minuten Zeit, Klarsicht zu deinstallieren oder den Schutz auszuschalten.\n" +
                    "Bis dahin bleibt alles geschützt."
                b1.text = "Anfrage abbrechen"
                b1.setOnClickListener {
                    prefs.protectRequestedAt = 0L
                    refresh()
                }
            }
            Protection.Phase.RELEASED -> {
                text.text = "🔓 Freigegeben – noch ${Protection.formatRemaining(st.remainingMs)}. Danach ist der " +
                    "Schutz automatisch wieder aktiv."
                b1.text = "Klarsicht deinstallieren"
                b1.setOnClickListener { uninstallNow() }
                b2.visibility = View.VISIBLE
                b2.text = "Nur Schutz ausschalten"
                b2.setOnClickListener { disableProtection(); refresh() }
            }
        }
    }

    private fun enableProtection() {
        var choice = Protection.COOLDOWN_CHOICES_SEC.indexOf(prefs.protectCooldownSec).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Wartezeit bis zur Freigabe")
            .setSingleChoiceItems(Protection.COOLDOWN_LABELS, choice) { _, which -> choice = which }
            .setPositiveButton("Weiter") { _, _ ->
                prefs.protectCooldownSec = Protection.COOLDOWN_CHOICES_SEC[choice]
                AlertDialog.Builder(this)
                    .setTitle("Deinstallations-Schutz einschalten?")
                    .setMessage(
                        "Danach kannst du Klarsicht nur noch so entfernen:\n\n" +
                            "1. In Klarsicht „Freigabe anfordern“\n" +
                            "2. ${Protection.cooldownLabel(prefs.protectCooldownSec)} warten\n" +
                            "3. Innerhalb von 60 Minuten deinstallieren\n\n" +
                            (if (prefs.protectNotifyReady) "Deine Vertrauensperson bekommt eine WhatsApp-Nachricht, wenn " +
                                "du eine Freigabe anforderst.\n\n" else "") +
                            "Im nächsten Schritt fragt Android, ob Klarsicht Geräteadministrator werden darf. " +
                            "Das verhindert das Deinstallieren – weitere Admin-Rechte nutzt Klarsicht nicht.",
                    )
                    .setPositiveButton("Einschalten") { _, _ ->
                        if (AdminReceiver.isActive(this)) {
                            prefs.protectEnabled = true
                            prefs.protectRequestedAt = 0L
                            refresh()
                        } else {
                            pendingEnable = true
                            adminConsent.launch(AdminReceiver.requestIntent(this))
                        }
                    }
                    .setNegativeButton("Abbrechen", null)
                    .show()
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun requestRelease() {
        val wait = Protection.cooldownLabel(prefs.protectCooldownSec)
        AlertDialog.Builder(this)
            .setTitle("Freigabe anfordern?")
            .setMessage("Nach $wait kannst du Klarsicht 60 Minuten lang deinstallieren oder den Schutz " +
                "ausschalten. Du kannst die Anfrage jederzeit abbrechen.\n\n" +
                "Bist du gerade in einem schwachen Moment? Dann warte lieber erst ab." +
                if (prefs.protectNotifyReady) "\n\nDeine Vertrauensperson wird per WhatsApp informiert." else "")
            .setPositiveButton("Anfordern") { _, _ ->
                prefs.protectRequestedAt = System.currentTimeMillis()
                notifyPartner(wait)
                refresh()
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun notifyPartner(wait: String) {
        if (!prefs.protectNotifyReady) return
        val number = WhatsAppReport.normalizeNumber(prefs.reportNumber) ?: return
        val msg = "Info von Klarsicht: Ich habe die Freigabe zum Deinstallieren angefordert. " +
            "Sie wird in $wait wirksam."
        val ok = GuardService.instance?.sendPlainMessage(number, msg)
            ?: (WhatsAppReport.open(this, number, msg) != null)
        if (!ok) android.widget.Toast.makeText(this, "WhatsApp konnte nicht geöffnet werden",
            android.widget.Toast.LENGTH_LONG).show()
    }

    private fun disableProtection() {
        AdminReceiver.remove(this)
        prefs.protectEnabled = false
        prefs.protectRequestedAt = 0L
    }

    private fun uninstallNow() {
        if (prefs.protection().phase != Protection.Phase.RELEASED) return
        disableProtection()
        main.postDelayed({
            try {
                @Suppress("DEPRECATION")
                startActivity(Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:$packageName")))
            } catch (_: Throwable) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }, 800)
    }

    // ---------------------------------------------------------------- Einstellungs-Schutz (ohne Nachricht)

    private fun refreshSettingsProtection() {
        val st = prefs.settingsProtection()
        val wait = Protection.settingsLabel(prefs.settingsWaitSec)
        findViewById<TextView>(R.id.settingsProtectStatus).text = when (st.phase) {
            Protection.Phase.OFF -> "Aus. Einstellungen lassen sich jederzeit ändern.\n\n" +
                "Eingeschaltet musst du vor jeder Änderung eine Wartezeit abwarten – ohne dass jemand " +
                "benachrichtigt wird."
            Protection.Phase.ACTIVE -> "🔐 Aktiv. Zum Ändern auf „Einstellungen“ tippen und die Freigabe anfordern. " +
                "Wartezeit: $wait, danach 15 Minuten frei."
            Protection.Phase.PENDING -> "⏳ Einstellungs-Freigabe angefordert – noch " +
                "${Protection.formatRemaining(st.remainingMs)}."
            Protection.Phase.RELEASED -> "🔓 Einstellungen frei – noch ${Protection.formatRemaining(st.remainingMs)}. " +
                "Jetzt lassen sich auch einzelne Schutzfunktionen ausschalten."
        }
        findViewById<Button>(R.id.settingsButton).text = when (st.phase) {
            Protection.Phase.ACTIVE -> "Einstellungen (Freigabe nötig)"
            Protection.Phase.PENDING -> "Einstellungen (frei in ${Protection.formatRemaining(st.remainingMs)})"
            else -> "Einstellungen"
        }
    }

    private fun openSettings() {
        val st = prefs.settingsProtection()
        val wait = Protection.settingsLabel(prefs.settingsWaitSec)
        when (st.phase) {
            Protection.Phase.OFF, Protection.Phase.RELEASED ->
                startActivity(Intent(this, SettingsActivity::class.java))
            Protection.Phase.ACTIVE -> AlertDialog.Builder(this)
                .setTitle("Einstellungen sind geschützt")
                .setMessage("Willst du etwas ändern? Nach $wait sind die Einstellungen 15 Minuten lang frei. " +
                    "Es wird niemand benachrichtigt.")
                .setPositiveButton("Freigabe anfordern") { _, _ ->
                    prefs.settingsRequestedAt = System.currentTimeMillis()
                    refresh()
                }
                .setNegativeButton("Abbrechen", null)
                .show()
            Protection.Phase.PENDING -> AlertDialog.Builder(this)
                .setTitle("Freigabe läuft")
                .setMessage("Die Einstellungen sind in ${Protection.formatRemaining(st.remainingMs)} frei.")
                .setPositiveButton("OK", null)
                .setNegativeButton("Anfrage abbrechen") { _, _ ->
                    prefs.settingsRequestedAt = 0L
                    refresh()
                }
                .show()
        }
    }

    private fun chooseSettingsWait() {
        val current = prefs.settingsWaitSec
        val free = prefs.settingsProtection().phase.let { it == Protection.Phase.OFF || it == Protection.Phase.RELEASED }
        var choice = Protection.SETTINGS_CHOICES_SEC.indexOf(current).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Wartezeit für Einstellungen")
            .setSingleChoiceItems(Protection.SETTINGS_LABELS, choice) { _, which -> choice = which }
            .setPositiveButton("Übernehmen") { _, _ ->
                val sec = Protection.SETTINGS_CHOICES_SEC[choice]
                if (sec < current && !free) {
                    AlertDialog.Builder(this)
                        .setTitle("Verkürzen nicht möglich")
                        .setMessage("Ausschalten oder verkürzen geht nur, während die Einstellungen frei sind. " +
                            "Tippe auf „Einstellungen“ und fordere eine Freigabe an.")
                        .setPositiveButton("OK", null).show()
                } else {
                    prefs.settingsWaitSec = sec
                    prefs.settingsRequestedAt = 0L
                    refresh()
                }
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    /** Warum sich das VPN gerade nicht ausschalten lässt – mit direktem Weg zur Freigabe. */
    private fun explainVpnLocked() {
        val b = AlertDialog.Builder(this).setTitle("VPN bleibt an")
        when {
            Relapse.isLocked(prefs) -> b.setMessage("Während einer Sperre lässt sich das VPN nicht ausschalten. " +
                "Die Sperre endet in ${Relapse.formatRemaining(prefs.lockUntil - System.currentTimeMillis())}.")
                .setPositiveButton("OK", null)
            prefs.settingsWaitSec > 0 -> {
                val st = prefs.settingsProtection()
                if (st.phase == Protection.Phase.PENDING) {
                    b.setMessage("Die Einstellungs-Freigabe läuft. Noch ${Protection.formatRemaining(st.remainingMs)}, " +
                        "dann kannst du das VPN 15 Minuten lang ausschalten.").setPositiveButton("OK", null)
                } else {
                    b.setMessage("Der Einstellungs-Schutz ist aktiv. Nach " +
                        "${Protection.settingsLabel(prefs.settingsWaitSec)} kannst du das VPN 15 Minuten lang " +
                        "ausschalten. Es wird niemand benachrichtigt.")
                        .setPositiveButton("Freigabe anfordern") { _, _ ->
                            prefs.settingsRequestedAt = System.currentTimeMillis()
                            refresh()
                        }
                        .setNegativeButton("Abbrechen", null)
                }
            }
            else -> b.setMessage("Der Deinstallations-Schutz ist aktiv. Damit du das VPN ohne die lange Wartezeit " +
                "ausschalten kannst, stelle unter „5 · Einstellungs-Schutz“ eine kurze Wartezeit ein (z. B. 1 Minute). " +
                "Dann reicht eine Einstellungs-Freigabe – ohne Nachricht.")
                .setPositiveButton("OK", null)
        }
        b.show()
    }
}
