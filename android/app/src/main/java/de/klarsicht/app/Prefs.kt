package de.klarsicht.app

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager

/** Zentraler Zugriff auf alle Einstellungen (Schlüssel = res/xml/preferences.xml). */
class Prefs(context: Context) {
    val sp: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    // --- Erkennung -----------------------------------------------------------------
    val scanEnabled get() = sp.getBoolean(SCAN_ENABLED, true)
    val scanIntervalMs get() = sp.getString(SCAN_INTERVAL, "1500")!!.toLongOrNull() ?: 1500L

    /** Empfindlichkeit 1 (wenig) … 5 (sehr hoch). */
    val sensitivity get() = sp.getInt(SENSITIVITY, 3).coerceIn(1, 5)
    val threshold: Float get() = Detection.thresholdFor(sensitivity)

    /** Zählen Unterwäsche / Bademode ebenfalls als Treffer? (Standard: nein) */
    val blockCovered get() = sp.getBoolean(BLOCK_COVERED, false)

    val urlCheckEnabled get() = sp.getBoolean(URL_CHECK, true)
    val keywordDomains get() = sp.getBoolean(KEYWORD_DOMAINS, true)
    val customDomains: List<String>
        get() = (sp.getString(CUSTOM_DOMAINS, "") ?: "")
            .split('\n', ',', ' ', ';').map { it.trim() }.filter { it.isNotEmpty() }

    val blockedApps: Set<String> get() = sp.getStringSet(BLOCKED_APPS, emptySet()) ?: emptySet()
    /** Kamera-Apps nicht scannen (Fotos von Hand/Füßen sollen nicht auslösen). */
    val scanSkipCamera get() = sp.getBoolean(SCAN_SKIP_CAMERA, true)
    val scanExemptApps: Set<String> get() = sp.getStringSet(SCAN_EXEMPT_APPS, emptySet()) ?: emptySet()

    // --- Reaktion ------------------------------------------------------------------
    /** "message" = Hinweis anzeigen, "app" = in gewählte App umleiten, "home" = Startbildschirm */
    val redirectMode get() = sp.getString(REDIRECT_MODE, "message") ?: "message"
    val redirectApp get() = sp.getString(REDIRECT_APP, "") ?: ""
    /** Nach dem Hinweis: "none" = nur Weiter, "button" = Knopf „Öffne App“, "auto" = automatisch zur App */
    val afterMessage get() = sp.getString(AFTER_MESSAGE, "button") ?: "button"
    val redirectAfterLock get() = sp.getBoolean(REDIRECT_AFTER_LOCK, false)
    val hasRedirectApp get() = redirectApp.isNotBlank()
    val redirectMessage: String
        get() = sp.getString(REDIRECT_MESSAGE, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_MESSAGE

    // --- Rückfall-Sperre -----------------------------------------------------------
    val lockEnabled get() = sp.getBoolean(LOCK_ENABLED, true)
    val relapseThreshold get() = sp.getInt(RELAPSE_THRESHOLD, 3).coerceIn(1, 20)
    val relapseWindowMin get() = sp.getString(RELAPSE_WINDOW, "60")!!.toLongOrNull() ?: 60L
    /** Sperrdauer in Sekunden. Übernimmt den Wert der alten Minuten-Einstellung. */
    val lockDurationSec: Long
        get() {
            if (sp.contains(LOCK_DURATION_SEC)) return LockDuration.clamp(sp.getInt(LOCK_DURATION_SEC, 3600).toLong())
            val oldMin = sp.getString(LOCK_DURATION_OLD, null)?.toLongOrNull()
            return LockDuration.clamp(if (oldMin != null) oldMin * 60 else 3600L)
        }
    val lockAllowedApps: Set<String> get() = sp.getStringSet(LOCK_ALLOWED_APPS, emptySet()) ?: emptySet()

    // --- WhatsApp-Meldung ------------------------------------------------------------
    val reportEnabled get() = sp.getBoolean(REPORT_ENABLED, false)
    val reportNumber get() = sp.getString(REPORT_NUMBER, "") ?: ""
    val reportName get() = sp.getString(REPORT_NAME, "") ?: ""
    val reportText: String
        get() = sp.getString(REPORT_TEXT, null)?.takeIf { it.isNotBlank() } ?: WhatsAppReport.DEFAULT_TEXT
    val reportAutoSend get() = sp.getBoolean(REPORT_AUTOSEND, true)
    val reportReady get() = reportEnabled && WhatsAppReport.normalizeNumber(reportNumber) != null

    // --- DNS-Filter ------------------------------------------------------------------
    var dnsEnabled: Boolean
        get() = sp.getBoolean(DNS_ENABLED, false)
        set(v) = sp.edit().putBoolean(DNS_ENABLED, v).apply()
    val dnsUpstream get() = sp.getString(DNS_UPSTREAM, "1.1.1.3") ?: "1.1.1.3"

    // --- Deinstallations-Schutz -------------------------------------------------------
    var protectEnabled: Boolean
        get() = sp.getBoolean(PROTECT_ENABLED, false)
        set(v) = sp.edit().putBoolean(PROTECT_ENABLED, v).apply()
    var protectRequestedAt: Long
        get() = sp.getLong(PROTECT_REQUESTED_AT, 0L)
        set(v) = sp.edit().putLong(PROTECT_REQUESTED_AT, v).apply()
    var protectCooldownSec: Long
        get() = sp.getLong(PROTECT_COOLDOWN, Protection.DEFAULT_COOLDOWN_SEC)
        set(v) = sp.edit().putLong(PROTECT_COOLDOWN, v).apply()

    /** Vertrauensperson bei einer Freigabe-Anfrage benachrichtigen? */
    val protectNotify get() = sp.getBoolean(PROTECT_NOTIFY, true)
    val protectNotifyReady get() = protectNotify && reportReady

    fun protection(now: Long = System.currentTimeMillis()) =
        Protection.status(protectEnabled, protectRequestedAt, protectCooldownSec * 1000, now)

    // --- Einstellungs-Schutz (ohne Nachricht) ---------------------------------------------
    var settingsWaitSec: Long
        get() = sp.getLong(SETTINGS_WAIT, 0L)
        set(v) = sp.edit().putLong(SETTINGS_WAIT, v).apply()
    var settingsRequestedAt: Long
        get() = sp.getLong(SETTINGS_REQUESTED_AT, 0L)
        set(v) = sp.edit().putLong(SETTINGS_REQUESTED_AT, v).apply()

    fun settingsProtection(now: Long = System.currentTimeMillis()) = Protection.status(
        settingsWaitSec > 0, settingsRequestedAt, settingsWaitSec * 1000, now, Protection.SETTINGS_WINDOW_MS,
    )

    /** Dürfen Schutzfunktionen gerade ausgeschaltet werden? */
    fun coreLocked(now: Long = System.currentTimeMillis()) =
        Protection.coreLocked(protection(now), settingsProtection(now))

    // --- Laufzeit-Zustand ----------------------------------------------------------
    var lockUntil: Long
        get() = sp.getLong(LOCK_UNTIL, 0L)
        set(v) = sp.edit().putLong(LOCK_UNTIL, v).apply()

    /** Vorfälle, die für die nächste Sperre zählen (wird nach einer Sperre geleert). */
    var windowLog: List<Long>
        get() = parseLongs(sp.getString(WINDOW_LOG, ""))
        set(v) = sp.edit().putString(WINDOW_LOG, v.joinToString(",")).apply()

    /** Verlauf für die Statistik (30 Tage). */
    var history: List<Long>
        get() = parseLongs(sp.getString(HISTORY, ""))
        set(v) = sp.edit().putString(HISTORY, v.joinToString(",")).apply()

    var lastReason: String
        get() = sp.getString(LAST_REASON, "") ?: ""
        set(v) = sp.edit().putString(LAST_REASON, v).apply()

    private fun parseLongs(s: String?) =
        (s ?: "").split(',').mapNotNull { it.trim().toLongOrNull() }

    companion object {
        const val SCAN_ENABLED = "scan_enabled"
        const val SCAN_INTERVAL = "scan_interval"
        const val SENSITIVITY = "sensitivity"
        const val BLOCK_COVERED = "block_covered"
        const val URL_CHECK = "url_check"
        const val KEYWORD_DOMAINS = "keyword_domains"
        const val CUSTOM_DOMAINS = "custom_domains"
        const val BLOCKED_APPS = "blocked_apps"
        const val SCAN_EXEMPT_APPS = "scan_exempt_apps"
        const val SCAN_SKIP_CAMERA = "scan_skip_camera"
        const val REDIRECT_MODE = "redirect_mode"
        const val REDIRECT_APP = "redirect_app"
        const val REDIRECT_MESSAGE = "redirect_message"
        const val AFTER_MESSAGE = "after_message"
        const val REDIRECT_AFTER_LOCK = "redirect_after_lock"
        const val LOCK_ENABLED = "lock_enabled"
        const val RELAPSE_THRESHOLD = "relapse_threshold"
        const val RELAPSE_WINDOW = "relapse_window"
        const val LOCK_DURATION_OLD = "lock_duration" // früher: Minuten als Text
        const val LOCK_DURATION_SEC = "lock_duration_sec"
        const val LOCK_ALLOWED_APPS = "lock_allowed_apps"
        const val REPORT_ENABLED = "report_enabled"
        const val REPORT_NUMBER = "report_number"
        const val REPORT_NAME = "report_name"
        const val REPORT_CONTACT = "report_contact"
        const val REPORT_TEXT = "report_text"
        const val REPORT_AUTOSEND = "report_autosend"
        const val DNS_ENABLED = "dns_enabled"
        const val DNS_UPSTREAM = "dns_upstream"
        const val PROTECT_ENABLED = "protect_enabled"
        const val PROTECT_REQUESTED_AT = "protect_requested_at"
        const val PROTECT_NOTIFY = "protect_notify"
        const val SETTINGS_WAIT = "settings_wait_sec"
        const val SETTINGS_REQUESTED_AT = "settings_requested_at"
        const val PROTECT_COOLDOWN = "protect_cooldown_sec"
        const val LOCK_UNTIL = "lock_until"
        const val WINDOW_LOG = "window_log"
        const val HISTORY = "history"
        const val LAST_REASON = "last_reason"

        const val DEFAULT_MESSAGE =
            "Stopp. Atme einmal tief durch.\n\nDu hast dich für einen klaren Kopf entschieden – " +
                "dieser Moment geht vorbei. Steh kurz auf, trink ein Glas Wasser oder schreib jemandem."
    }
}
