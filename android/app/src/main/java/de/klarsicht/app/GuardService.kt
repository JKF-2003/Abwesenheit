package de.klarsicht.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.telecom.TelecomManager
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import java.util.concurrent.Executors

/**
 * Herzstück der App (Bedienungshilfe-Dienst):
 *  1. erkennt, welche App im Vordergrund ist (gesperrte Apps, Sperrmodus)
 *  2. liest die Adresszeile bekannter Browser (nur die geladene Seite, nie Eingaben)
 *  3. macht regelmäßig einen Screenshot und prüft ihn lokal auf Nacktheit
 *  4. reagiert auf Vorfälle (Umleiten / Hinweis / Sperre)
 */
class GuardService : AccessibilityService() {

    companion object {
        private const val TAG = "Klarsicht"
        @Volatile var instance: GuardService? = null
            private set

        /** Bekannte Browser → View-IDs ihrer Adresszeile. */
        private val URL_BAR_IDS: Map<String, List<String>> = buildMap {
            for (p in listOf(
                "com.android.chrome", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
                "com.brave.browser", "com.microsoft.emmx", "com.vivaldi.browser",
                "com.kiwibrowser.browser", "org.chromium.chrome", "com.ecosia.android",
            )) put(p, listOf("$p:id/url_bar"))
            for (p in listOf("org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix")) {
                put(p, listOf("$p:id/mozac_browser_toolbar_url_view"))
            }
            for (p in listOf("org.mozilla.focus", "org.mozilla.klar")) {
                put(p, listOf("$p:id/display_url", "$p:id/mozac_browser_toolbar_url_view"))
            }
            for (p in listOf("com.sec.android.app.sbrowser", "com.sec.android.app.sbrowser.beta")) {
                put(p, listOf("$p:id/location_bar_edit_text", "$p:id/custom_tab_toolbar_url_bar_text"))
            }
            put("com.opera.browser", listOf("com.opera.browser:id/url_field"))
            put("com.opera.mini.native", listOf("com.opera.mini.native:id/url_field"))
            put("com.opera.gx", listOf("com.opera.gx:id/addressbarEdit"))
            put("com.duckduckgo.mobile.android", listOf("com.duckduckgo.mobile.android:id/omnibarTextInput"))
            put("com.mi.globalbrowser", listOf("com.mi.globalbrowser:id/url"))
            put("com.android.browser", listOf("com.android.browser:id/url"))
            put("com.UCMobile.intl", listOf("com.UCMobile.intl:id/address_bar_text"))
        }
    }

    private lateinit var prefs: Prefs
    private lateinit var overlay: OverlayController
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var detector: NudityDetector? = null
    private var blocklist: DomainBlocklist? = null

    @Volatile private var scanning = false
    /** Erster Treffer einer Bestätigung (0 = keiner). Erst ein zweiter Treffer kurz danach löst aus. */
    @Volatile private var firstHitAt = 0L
    private val CONFIRM_WINDOW_MS = 6_000L
    @Volatile private var scanStartedAt = 0L
    @Volatile var foregroundPkg: String = ""
        private set
    private var lastUrlCheck = 0L
    private var lastHandledAt = 0L
    /** Kurze Schonfrist, während eine erlaubte App startet (sonst flackert die Sperre). */
    @Volatile private var graceUntil = 0L
    /** Während der Rückfall-Meldung sind Klarsicht und WhatsApp trotz Sperre erreichbar. */
    @Volatile private var reportUntil = 0L
    @Volatile private var autoSendPkg: String? = null
    @Volatile private var autoSendUntil = 0L
    private var ignoredPkgs: Set<String> = emptySet()
    private var cameraPkgs: Set<String> = emptySet()

    private val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == Prefs.CUSTOM_DOMAINS || key == Prefs.KEYWORD_DOMAINS) blocklist = null
    }

    private val scanLoop = object : Runnable {
        override fun run() {
            try { scanScreen() } catch (t: Throwable) { Log.w(TAG, "Scan-Fehler", t) }
            main.postDelayed(this, prefs.scanIntervalMs.coerceAtLeast(700))
        }
    }

    private val lockLoop = object : Runnable {
        override fun run() {
            enforceLock(currentPackage() ?: foregroundPkg)
            main.postDelayed(this, 1000)
        }
    }

    // ---------------------------------------------------------------- Lebenszyklus

    override fun onServiceConnected() {
        instance = this
        Diag.serviceStartedAt = System.currentTimeMillis()
        prefs = Prefs(this)
        prefs.sp.registerOnSharedPreferenceChangeListener(prefListener)
        overlay = OverlayController(this)
        refreshIgnoredPackages()
        main.postDelayed(scanLoop, 2000)
        main.post(lockLoop)
        Log.i(TAG, "Schutz aktiv")
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        main.removeCallbacksAndMessages(null)
        if (::prefs.isInitialized) prefs.sp.unregisterOnSharedPreferenceChangeListener(prefListener)
        if (::overlay.isInitialized) overlay.hide()
        worker.execute { detector?.close(); detector = null }
        worker.shutdown()
        super.onDestroy()
    }

    private fun refreshIgnoredPackages() {
        val imes = try {
            getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }
        } catch (_: Throwable) { emptyList() }
        ignoredPkgs = (imes + listOf("com.android.systemui")).toSet()
        cameraPkgs = try {
            listOf(
                android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
                android.provider.MediaStore.ACTION_IMAGE_CAPTURE,
                android.provider.MediaStore.INTENT_ACTION_VIDEO_CAMERA,
            ).flatMap { action -> packageManager.queryIntentActivities(Intent(action), 0).map { it.activityInfo.packageName } }
                .toSet() + setOf("com.sec.android.app.camera", "com.google.android.GoogleCamera")
        } catch (_: Throwable) { setOf("com.sec.android.app.camera", "com.google.android.GoogleCamera") }
    }

    // ---------------------------------------------------------------- Ereignisse

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (pkg == autoSendPkg) tryAutoSend(pkg)
        if (Protection.isSettingsLike(pkg) && guardSettings(pkg)) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg in ignoredPkgs) return
                if (pkg == packageName && overlay.isShowing) return // eigenes Overlay
                foregroundPkg = pkg
                if (overlay.mode == OverlayController.Mode.REDIRECT && pkg == prefs.redirectApp) overlay.hide()
                if (enforceLock(pkg)) return
                checkBlockedApp(pkg)
                if (pkg in URL_BAR_IDS) checkBrowserUrl(pkg)
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                if (pkg in URL_BAR_IDS) {
                    val now = System.currentTimeMillis()
                    if (now - lastUrlCheck > 600) {
                        lastUrlCheck = now
                        checkBrowserUrl(pkg)
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- Deinstallations-Schutz

    private var lastProtectCheck = 0L
    private var lastProtectToast = 0L

    /** Verlässt Einstellungsseiten, auf denen man Klarsicht entfernen/abschalten könnte. */
    private fun guardSettings(pkg: String): Boolean {
        if (!::prefs.isInitialized) return false
        val status = prefs.protection()
        if (!status.guarding) return false
        val now = System.currentTimeMillis()
        if (now - lastProtectCheck < 300) return false
        lastProtectCheck = now
        val root = try { rootInActiveWindow } catch (_: Throwable) { null } ?: return false
        val texts = ArrayList<String>()
        collectTexts(root, texts, intArrayOf(0))
        val marker = "ausschließlich auf deinem Handy" // Teil der Bedienungshilfe-Beschreibung
        if (!Protection.isDangerousScreen(pkg, texts, getString(R.string.app_name), marker)) return false
        performGlobalAction(GLOBAL_ACTION_BACK)
        main.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 250)
        if (now - lastProtectToast > 4000) {
            lastProtectToast = now
            toast(
                if (status.phase == Protection.Phase.PENDING)
                    "Klarsicht-Schutz: Freigabe läuft – noch ${Protection.formatRemaining(status.remainingMs)}"
                else "Klarsicht ist geschützt. Zum Entfernen in Klarsicht „Freigabe anfordern“."
            )
        }
        return true
    }

    private fun collectTexts(node: android.view.accessibility.AccessibilityNodeInfo, out: MutableList<String>, count: IntArray) {
        if (count[0]++ > 600) return
        node.text?.let { out += it.toString() }
        node.contentDescription?.let { out += it.toString() }
        for (i in 0 until node.childCount) {
            val child = try { node.getChild(i) } catch (_: Throwable) { null } ?: continue
            collectTexts(child, out, count)
        }
    }

    private fun currentPackage(): String? = try {
        rootInActiveWindow?.packageName?.toString()?.takeIf { it !in ignoredPkgs }
    } catch (_: Throwable) { null }

    // ---------------------------------------------------------------- Sperrmodus

    fun alwaysAllowedDuringLock(): Set<String> {
        val set = mutableSetOf(
            packageName, "com.android.systemui", "com.android.phone", "com.android.server.telecom",
            "com.android.emergency", "com.google.android.dialer", "com.samsung.android.dialer",
            "com.android.dialer",
        )
        try {
            getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { set += it }
        } catch (_: Throwable) {}
        return set + ignoredPkgs
    }

    /** @return true, wenn die App wegen der Sperre verdeckt wird. */
    private fun enforceLock(pkg: String): Boolean {
        if (!::prefs.isInitialized) return false
        if (!Relapse.isLocked(prefs)) {
            if (overlay.mode == OverlayController.Mode.LOCK) overlay.hide()
            return false
        }
        if (overlay.mode == OverlayController.Mode.REPORT) return true // Meldebildschirm offen lassen
        if (isReporting() && (pkg == packageName || pkg in WhatsAppReport.PACKAGES)) {
            if (overlay.mode == OverlayController.Mode.LOCK) overlay.hide()
            return false
        }
        val allowed = pkg in prefs.lockAllowedApps || pkg in alwaysAllowedDuringLock()
        if (allowed && pkg != packageName) {
            if (overlay.mode == OverlayController.Mode.LOCK) overlay.hide()
            return false
        }
        if (pkg == packageName && overlay.mode != OverlayController.Mode.LOCK) return false
        if (System.currentTimeMillis() < graceUntil) return false
        if (overlay.mode != OverlayController.Mode.LOCK) overlay.showLock()
        return true
    }

    // ---------------------------------------------------------------- Apps & Webseiten

    private fun checkBlockedApp(pkg: String) {
        if (pkg == packageName) return
        val byKeyword = DomainBlocklist.HOST_KEYWORDS.any { pkg.lowercase().contains(it) }
        if (pkg in prefs.blockedApps || byKeyword) {
            onIncident("Gesperrte App geöffnet", pkg)
        }
    }

    private fun blocklist(): DomainBlocklist =
        blocklist ?: DomainBlocklist.fromPrefs(this, prefs).also { blocklist = it }

    private fun checkBrowserUrl(pkg: String) {
        if (!prefs.urlCheckEnabled) return
        val root = try { rootInActiveWindow } catch (_: Throwable) { null } ?: return
        if (root.packageName?.toString() != pkg) return
        for (id in URL_BAR_IDS[pkg].orEmpty()) {
            val nodes = try { root.findAccessibilityNodeInfosByViewId(id) } catch (_: Throwable) { null } ?: continue
            for (node in nodes) {
                // Tippt der Nutzer gerade in der Adresszeile? Dann NICHT prüfen –
                // Wörter schreiben bleibt erlaubt, nur das Aufrufen einer Seite nicht.
                if (node.isFocused) continue
                val text = node.text?.toString() ?: continue
                val host = DomainBlocklist.normalizeHost(text) ?: continue
                Diag.lastUrl = host
                if (blocklist().isBlocked(host)) {
                    onIncident("Gesperrte Webseite: $host", pkg)
                    return
                }
            }
        }
    }

    // ---------------------------------------------------------------- Bildschirm-Scan

    private fun scanScreen() {
        // Watchdog: hängt ein Screenshot länger als 10 s, neu beginnen
        if (scanning && System.currentTimeMillis() - scanStartedAt > 10_000) scanning = false
        if (!prefs.scanEnabled) { Diag.lastScanInfo = "Scan ist in den Einstellungen aus"; return }
        if (scanning || overlay.isShowing || isReporting()) return
        val pm = getSystemService(PowerManager::class.java)
        if (!pm.isInteractive) return
        val pkg = currentPackage() ?: foregroundPkg
        if (pkg == packageName || pkg in prefs.scanExemptApps) return
        if (prefs.scanSkipCamera && pkg in cameraPkgs) {
            Diag.lastScanInfo = "Kamera geöffnet – wird nicht gescannt ($pkg)"
            return
        }

        scanning = true
        scanStartedAt = System.currentTimeMillis()
        val threshold = prefs.threshold
        val covered = prefs.blockCovered
        try { takeScreenshot(Display.DEFAULT_DISPLAY, worker, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                try {
                    val buffer = result.hardwareBuffer
                    val hw = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                    val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                    hw?.recycle()
                    buffer.close()
                    if (bmp != null) {
                        val det = detector ?: NudityDetector(this@GuardService).also { detector = it }
                        val verdict = det.analyze(bmp, threshold, covered)
                        bmp.recycle()
                        Diag.scans++
                        Diag.lastScanAt = System.currentTimeMillis()
                        Diag.lastScanInfo = if (verdict.hit) "Treffer: ${Detection.describe(verdict.label)} " +
                            "(%.0f %%)".format(verdict.score * 100) else "ok, nichts erkannt ($pkg)"
                        if (verdict.hit) {
                            Log.i(TAG, "Treffer ${verdict.label} %.2f".format(verdict.score))
                            val now = System.currentTimeMillis()
                            if (now - firstHitAt < CONFIRM_WINDOW_MS) {
                                // Zweiter Treffer kurz hintereinander → wirklich blockieren
                                firstHitAt = 0L
                                main.post { onIncident(Detection.describe(verdict.label) + " erkannt", pkg) }
                            } else {
                                // Erster Treffer: sofort ein zweites Mal prüfen (gegen Fehlalarme)
                                firstHitAt = now
                                Diag.lastScanInfo += " – wird bestätigt …"
                                main.postDelayed({ try { scanScreen() } catch (_: Throwable) {} }, 500)
                            }
                        } else {
                            firstHitAt = 0L
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Analyse fehlgeschlagen", t)
                    Diag.lastScanInfo = "Analyse-Fehler: ${t.javaClass.simpleName}: ${t.message}"
                } finally {
                    scanning = false
                }
            }

            override fun onFailure(errorCode: Int) {
                // z. B. geschützte Fenster (FLAG_SECURE) oder zu kurzes Intervall
                Diag.lastScanAt = System.currentTimeMillis()
                Diag.lastScanInfo = "Screenshot nicht möglich: ${Diag.screenshotError(errorCode)} ($pkg)"
                scanning = false
            }
        }) } catch (t: Throwable) {
            scanning = false
            Diag.lastScanInfo = "Screenshot-Fehler: ${t.message}"
        }
    }

    // ---------------------------------------------------------------- Reaktion

    private fun onIncident(reason: String, pkg: String) {
        val now = System.currentTimeMillis()
        if (now - lastHandledAt < 1500) return // Ereignis-Flut entprellen
        lastHandledAt = now

        val result = Relapse.register(prefs, reason, now)
        val lockStarted = result.lockStarted
        val report = result.counted && prefs.reportReady

        // Inhalt sofort verlassen: zurück (z. B. vorherige Seite im Browser), dann Startbildschirm
        performGlobalAction(GLOBAL_ACTION_BACK)
        main.postDelayed({
            // Bei Umleitung in eine App NICHT erst zum Startbildschirm: Nach „Home“ verzögert
            // Android das Öffnen anderer Apps um mehrere Sekunden.
            val redirect = !report && !lockStarted && !Relapse.isLocked(prefs) &&
                prefs.redirectMode == "app" && prefs.redirectApp.isNotBlank()
            if (!redirect) performGlobalAction(GLOBAL_ACTION_HOME)
            if (report) {
                // Erst Grund abfragen und an die Vertrauensperson schicken, danach ggf. Sperre.
                // Als Überlagerung (eine App-Seite dürfte Android aus dem Hintergrund nicht öffnen).
                overlay.showReport(reason)
                return@postDelayed
            }
            if (lockStarted || Relapse.isLocked(prefs)) {
                overlay.showLock()
                return@postDelayed
            }
            when (prefs.redirectMode) {
                "app" -> if (!redirectToApp(prefs.redirectApp)) {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    overlay.showMessage(reason)
                }
                "home" -> Unit
                else -> overlay.showMessage(reason)
            }
        }, 250)
        Log.i(TAG, "Vorfall: $reason ($pkg), Sperre: $lockStarted")
    }

    /** Umleitung: sichtbarer Übergang, App starten, Übergang ausblenden. */
    fun redirectToApp(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: run {
            toast("Umleitungs-App nicht gefunden – bitte in den Einstellungen neu wählen")
            return false
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        overlay.showRedirect(pkg)
        main.postDelayed({
            try {
                startActivity(intent)
            } catch (t: Throwable) {
                Log.w(TAG, "Umleitung fehlgeschlagen: $pkg", t)
                toast("Umleitung fehlgeschlagen")
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }, 150)
        // Übergang ausblenden, sobald die App offen ist (spätestens nach 2 s)
        main.postDelayed({ if (overlay.mode == OverlayController.Mode.REDIRECT) overlay.hide() }, 2000)
        return true
    }

    fun launchApp(pkg: String, immediate: Boolean = false): Boolean {
        if (pkg.isBlank()) return false
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (Relapse.isLocked(prefs) && (pkg in prefs.lockAllowedApps)) {
            graceUntil = System.currentTimeMillis() + 2500
        }
        overlay.keepVisibleBriefly()
        main.postDelayed({
            try { startActivity(intent) } catch (t: Throwable) { Log.w(TAG, "Start fehlgeschlagen: $pkg", t) }
        }, if (immediate) 0 else 350)
        return true
    }

    // ---------------------------------------------------------------- WhatsApp-Meldung

    private fun isReporting() =
        System.currentTimeMillis() < reportUntil || overlay.mode == OverlayController.Mode.REPORT

    /** „Senden“ auf dem Meldebildschirm. */
    fun sendReport(reason: String) {
        plainSend = false
        val number = WhatsAppReport.normalizeNumber(prefs.reportNumber)
        val pkg = WhatsAppReport.installedPackage(this)
        if (number == null || pkg == null) {
            toast(if (pkg == null) "WhatsApp ist nicht installiert" else "Keine gültige Nummer in den Einstellungen")
            skipReport()
            return
        }
        extendReport()
        if (prefs.reportAutoSend) armAutoSend(pkg)
        // WhatsApp öffnen, solange unser Fenster noch sichtbar ist (sonst blockiert Android den Start)
        overlay.keepVisibleBriefly()
        val opened = WhatsAppReport.open(this, number, WhatsAppReport.buildMessage(prefs.reportText, reason))
        main.postDelayed({ if (overlay.mode == OverlayController.Mode.REPORT) overlay.hide() }, 700)
        if (opened == null) {
            toast("WhatsApp konnte nicht geöffnet werden")
            endReport(goHome = false)
        }
    }

    /** Nachricht ist raus: Sperre greift wieder, sonst ggf. zur gewählten App weiter. */
    private fun afterReportSent() {
        val locked = Relapse.isLocked(prefs)
        endReport(goHome = locked)
        if (locked) return
        val wantsApp = prefs.redirectMode == "app" || prefs.afterMessage == "auto"
        if (wantsApp && prefs.hasRedirectApp) redirectToApp(prefs.redirectApp)
    }

    /** „Fehlalarm – nicht senden“ auf dem Meldebildschirm. */
    fun skipReport(toApp: Boolean = false) {
        endReport(goHome = false)
        val wantsApp = toApp || prefs.redirectMode == "app" || prefs.afterMessage == "auto"
        if (!Relapse.isLocked(prefs) && wantsApp && redirectToApp(prefs.redirectApp)) return
        overlay.hide()
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    fun extendReport() {
        reportUntil = System.currentTimeMillis() + 2 * 60_000L
    }

    /** Meldung beendet (gesendet oder übersprungen) → Sperre greift wieder. */
    fun endReport(goHome: Boolean) {
        reportUntil = 0L
        autoSendPkg = null
        if (goHome) performGlobalAction(GLOBAL_ACTION_HOME)
        main.postDelayed({ enforceLock(currentPackage() ?: foregroundPkg) }, 400)
    }

    /** Nur eine Nachricht verschicken (z. B. Freigabe-Info), ohne Rückfall-Ablauf danach. */
    @Volatile private var plainSend = false

    fun sendPlainMessage(number: String, message: String): Boolean {
        val pkg = WhatsAppReport.installedPackage(this) ?: return false
        if (prefs.reportAutoSend) {
            plainSend = true
            armAutoSend(pkg)
        }
        return WhatsAppReport.open(this, number, message) != null
    }

    fun armAutoSend(pkg: String) {
        Diag.autoSendInfo = "gestartet"
        autoSendPkg = pkg
        autoSendUntil = System.currentTimeMillis() + 25_000L
        main.removeCallbacks(autoSendPoll)
        main.postDelayed(autoSendPoll, 1500)
    }

    /** Prüft regelmäßig (nicht nur bei Ereignissen), ob der Senden-Knopf bereit ist. */
    private val autoSendPoll = object : Runnable {
        override fun run() {
            val pkg = autoSendPkg ?: return
            if (System.currentTimeMillis() > autoSendUntil) {
                autoSendPkg = null
                reportUntil = System.currentTimeMillis() + 60_000L // noch 1 Min. zum selbst Senden
                Diag.autoSendInfo = "Zeit abgelaufen – " + Diag.autoSendInfo
                toast("Automatisch senden hat nicht geklappt – bitte in WhatsApp selbst auf Senden tippen.")
                return
            }
            tryAutoSend(pkg)
            if (autoSendPkg != null) main.postDelayed(this, 500)
        }
    }

    private fun toast(text: String) = main.post {
        android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show()
    }

    /** Sucht das Fenster von WhatsApp (auch wenn die Tastatur gerade aktiv ist). */
    private fun whatsappRoot(pkg: String): android.view.accessibility.AccessibilityNodeInfo? {
        try {
            rootInActiveWindow?.takeIf { it.packageName?.toString() == pkg }?.let { return it }
            for (w in windows) {
                val r = w.root ?: continue
                if (r.packageName?.toString() == pkg) return r
            }
        } catch (_: Throwable) {}
        return null
    }

    /** Senden-Knopf finden: per View-ID, sonst über die Beschriftung („Senden“/„Send“). */
    private fun findSendButton(root: android.view.accessibility.AccessibilityNodeInfo, pkg: String):
        android.view.accessibility.AccessibilityNodeInfo? {
        for (id in listOf("$pkg:id/send", "$pkg:id/send_btn", "$pkg:id/send_button")) {
            root.findAccessibilityNodeInfosByViewId(id).firstOrNull { it.isVisibleToUser }?.let { return it }
        }
        val labels = setOf("senden", "send", "enviar", "envoyer", "invia", "verzenden", "gönder")
        val queue = ArrayDeque<android.view.accessibility.AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 1500) {
            val n = queue.removeFirst()
            visited++
            val desc = (n.contentDescription ?: "").toString().trim().lowercase()
            if (desc in labels && n.isVisibleToUser) return n
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it) }
        }
        return null
    }

    /** Kurzbeschreibung der Knöpfe im Fenster (für die Diagnose). */
    private fun describeTree(root: android.view.accessibility.AccessibilityNodeInfo): String {
        val found = mutableListOf<String>()
        val queue = ArrayDeque<android.view.accessibility.AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && found.size < 12) {
            val n = queue.removeFirst()
            if (n.isClickable && n.isVisibleToUser) {
                val id = n.viewIdResourceName?.substringAfter(":id/") ?: "-"
                found += "$id/${n.contentDescription ?: ""}"
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it) }
        }
        return found.joinToString(", ")
    }

    /** Tippt im geöffneten WhatsApp-Chat einmal auf „Senden“. */
    private fun tryAutoSend(pkg: String) {
        if (System.currentTimeMillis() > autoSendUntil) return
        val root = whatsappRoot(pkg) ?: run { Diag.autoSendInfo = "WhatsApp-Fenster nicht gefunden"; return }
        // Nur senden, wenn der vorausgefüllte Text im Eingabefeld steht (max. 4 s darauf warten)
        val waited = System.currentTimeMillis() - (autoSendUntil - 25_000L)
        val entry = root.findAccessibilityNodeInfosByViewId("$pkg:id/entry").firstOrNull()
        if (entry != null && entry.text.isNullOrBlank() && waited < 4000) {
            Diag.autoSendInfo = "warte auf Text im Eingabefeld"
            return
        }
        var send = findSendButton(root, pkg) ?: run {
            Diag.autoSendInfo = "Senden-Knopf nicht gefunden (${describeTree(root)})"
            return
        }
        // Falls nur ein Symbol darin gefunden wurde: zum klickbaren Elternelement hochgehen
        var depth = 0
        while (!send.isClickable && depth < 3) {
            send = send.parent ?: break
            depth++
        }
        autoSendPkg = null
        main.removeCallbacks(autoSendPoll)
        main.postDelayed({
            val ok = send.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
            Log.i(TAG, "Meldung gesendet: $ok")
            Diag.autoSendInfo = (if (ok) "Senden getippt" else "Tippen fehlgeschlagen") +
                " (${send.viewIdResourceName ?: send.contentDescription})"
            if (!ok) toast("Bitte in WhatsApp selbst auf Senden tippen.")
            // Kurz danach greift die Sperre wieder (falls aktiv)
            main.postDelayed({
                if (plainSend) { plainSend = false; reportUntil = 0L } else afterReportSent()
            }, 2500)
        }, 400)
    }

    fun openDialer() {
        graceUntil = System.currentTimeMillis() + 2500
        overlay.keepVisibleBriefly()
        try {
            startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (t: Throwable) { Log.w(TAG, "Telefon-App nicht gefunden", t) }
    }

    val settings: Prefs get() = prefs
}
