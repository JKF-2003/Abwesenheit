package de.klarsicht.app

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Bildschirmfüllende Überlagerung, die die Bedienungshilfe ohne Zusatzberechtigung
 * über alles legen kann (TYPE_ACCESSIBILITY_OVERLAY):
 *  - MESSAGE: Hinweis nach einem Vorfall
 *  - LOCK: Sperrbildschirm mit Countdown und erlaubten Apps
 */
class OverlayController(private val service: GuardService) {
    enum class Mode { NONE, MESSAGE, REPORT, REDIRECT, LOCK }

    private val wm = service.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var view: View? = null
    var mode = Mode.NONE
        private set
    val isShowing get() = view != null

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), service.resources.displayMetrics,
    ).toInt()

    fun hide() {
        main.removeCallbacksAndMessages(null)
        view?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        view = null
        mode = Mode.NONE
    }

    private fun show(newMode: Mode, content: View, focusable: Boolean = false) {
        hide()
        var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!focusable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.OPAQUE,
        )
        if (focusable) lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        wm.addView(content, lp)
        view = content
        mode = newMode
    }

    private var anchor: View? = null
    private val anchorHandler = Handler(Looper.getMainLooper())

    /**
     * Android erlaubt Apps nur dann, eine andere App zu öffnen, wenn sie gerade ein
     * sichtbares Fenster haben. Dafür kurz ein winziges, durchsichtiges Fenster zeigen.
     */
    fun keepVisibleBriefly(ms: Long = 2500) {
        if (anchor == null) {
            val v = View(service).apply { setBackgroundColor(0x01000000) }
            val lp = WindowManager.LayoutParams(
                1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.TOP or Gravity.START }
            try { wm.addView(v, lp); anchor = v } catch (_: Throwable) {}
        }
        anchorHandler.removeCallbacks(removeAnchor)
        anchorHandler.postDelayed(removeAnchor, ms)
    }

    private val removeAnchor = Runnable {
        anchor?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        anchor = null
    }

    private fun column(bg: Int): LinearLayout = LinearLayout(service).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setBackgroundColor(bg)
        setPadding(dp(28), dp(72), dp(28), dp(40))
        isClickable = true // alle Berührungen abfangen
    }

    private fun text(s: String, sizeSp: Float, bold: Boolean = false, color: Int = Color.WHITE) =
        TextView(service).apply {
            text = s
            setTextColor(color)
            textSize = sizeSp
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(8), 0, dp(8))
        }

    private fun button(label: String, onClick: () -> Unit) = Button(service).apply {
        text = label
        isAllCaps = false
        textSize = 16f
        setTextColor(Color.parseColor("#12312A"))
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(Color.WHITE)
        }
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(12) }
    }

    // ---------------------------------------------------------------- Hinweis

    fun showMessage(reason: String) {
        val prefs = service.settings
        val root = column(Color.parseColor("#12312A"))
        root.addView(text("🛡️", 48f))
        root.addView(text("Klarsicht hat blockiert", 24f, bold = true))
        root.addView(text(reason, 14f, color = Color.parseColor("#A8D5C8")))
        root.addView(text(prefs.redirectMessage, 18f).apply { setPadding(0, dp(24), 0, dp(24)) })

        val today = Relapse.countSince(prefs, startOfDay())
        val left = (prefs.relapseThreshold - prefs.windowLog.size).coerceAtLeast(0)
        val info = if (prefs.lockEnabled)
            "Heute: $today Vorfall/Vorfälle · noch $left bis zur Sperre (${LockDuration.format(prefs.lockDurationSec)})"
        else "Heute: $today Vorfall/Vorfälle"
        root.addView(text(info, 13f, color = Color.parseColor("#A8D5C8")))

        val app = prefs.redirectApp
        val appName = if (prefs.hasRedirectApp) appLabel(app) else ""
        val auto = prefs.hasRedirectApp && prefs.afterMessage == "auto"
        val showAppButton = prefs.hasRedirectApp && prefs.afterMessage == "button"

        // Kurz innehalten: Knöpfe erst nach 5 Sekunden aktiv
        val ok = if (auto) button("Weiter zu $appName (5)") { service.redirectToApp(app) }
        else button("Weiter (5)") { hide() }
        ok.isEnabled = false
        root.addView(ok)
        val openApp = if (showAppButton) button("Öffne $appName (5)") { service.redirectToApp(app) }
            .apply { isEnabled = false }.also { root.addView(it) } else null
        if (auto) {
            root.addView(button("Nur schließen") { hide() }.apply {
                setTextColor(Color.parseColor("#A8D5C8"))
                background = null
            })
        }
        show(Mode.MESSAGE, ScrollView(service).apply { addView(root); isFillViewport = true })

        var remaining = 5
        val tick = object : Runnable {
            override fun run() {
                remaining--
                if (remaining > 0) {
                    ok.text = if (auto) "Weiter zu $appName ($remaining)" else "Weiter ($remaining)"
                    openApp?.text = "Öffne $appName ($remaining)"
                    main.postDelayed(this, 1000)
                    return
                }
                if (auto) {
                    service.redirectToApp(app) // automatisch weiterleiten
                    return
                }
                ok.text = "Weiter"
                ok.isEnabled = true
                openApp?.text = "Öffne $appName"
                openApp?.isEnabled = true
            }
        }
        main.postDelayed(tick, 1000)
    }

    // ---------------------------------------------------------------- Umleitung

    /** Kurzer, sichtbarer Übergang „Weiter zu …“ – währenddessen wird die App gestartet. */
    fun showRedirect(pkg: String) {
        val root = column(Color.parseColor("#12312A")).apply { gravity = Gravity.CENTER }
        root.addView(text("🛡️", 48f))
        root.addView(text("Klarsicht leitet dich um", 22f, bold = true))
        root.addView(text("Weiter zu ${appLabel(pkg)} …", 17f, color = Color.parseColor("#A8D5C8")))
        show(Mode.REDIRECT, root)
    }

    // ---------------------------------------------------------------- Rückfall melden

    /** Hinweis + Grund abfragen + per WhatsApp an die Vertrauensperson senden. */
    fun showReport(reason: String) {
        val prefs = service.settings
        val name = prefs.reportName.ifBlank { "deine Vertrauensperson" }
        val root = column(Color.parseColor("#12312A")).apply { setPadding(dp(24), dp(48), dp(24), dp(32)) }
        root.addView(text("🛡️", 40f))
        root.addView(text("Klarsicht hat blockiert", 24f, bold = true))
        root.addView(text(reason, 14f, color = Color.parseColor("#A8D5C8")))
        root.addView(text(prefs.redirectMessage, 17f).apply { setPadding(0, dp(16), 0, dp(16)) })

        root.addView(text("Was war der Grund? (optional)", 15f, bold = true))
        val input = android.widget.EditText(service).apply {
            hint = "eigener Grund …"
            setHintTextColor(Color.parseColor("#7FA89C"))
            setTextColor(Color.WHITE)
            textSize = 16f
            minLines = 2
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        // Schnellauswahl, damit man nicht tippen muss
        val chips = LinearLayout(service).apply { orientation = LinearLayout.HORIZONTAL }
        for (r in listOf("Langeweile", "Stress", "Einsamkeit", "Müdigkeit", "Neugier", "Frust")) {
            chips.addView(Button(service).apply {
                text = r
                isAllCaps = false
                textSize = 13f
                setTextColor(Color.parseColor("#12312A"))
                background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#A8D5C8")) }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { marginEnd = dp(8) }
                setOnClickListener { input.setText(r); input.setSelection(r.length) }
            })
        }
        root.addView(android.widget.HorizontalScrollView(service).apply {
            isHorizontalScrollBarEnabled = false
            addView(chips)
            setPadding(0, dp(6), 0, dp(6))
        })
        root.addView(input)

        val preview = text("", 14f, color = Color.BLACK).apply {
            gravity = Gravity.START
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#DCF8C6")) }
        }
        fun update() { preview.text = WhatsAppReport.buildMessage(prefs.reportText, input.text.toString()) }
        update()
        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = update()
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        root.addView(text("Diese Nachricht geht an $name:", 13f, color = Color.parseColor("#A8D5C8")).apply {
            gravity = Gravity.START
        })
        root.addView(preview)

        val send = button("An $name senden (5)") {
            service.sendReport(input.text.toString())
        }.apply { isEnabled = false }
        root.addView(send)
        root.addView(button("Fehlalarm – nicht senden") { service.skipReport() }.apply {
            setTextColor(Color.parseColor("#A8D5C8"))
            background = null
        })
        if (prefs.hasRedirectApp && prefs.afterMessage == "button") {
            root.addView(button("Fehlalarm – zu ${appLabel(prefs.redirectApp)}") {
                service.skipReport(toApp = true)
            }.apply {
                setTextColor(Color.parseColor("#A8D5C8"))
                background = null
            })
        }
        show(Mode.REPORT, ScrollView(service).apply { addView(root); isFillViewport = true }, focusable = true)

        var remaining = 5
        val tick = object : Runnable {
            override fun run() {
                remaining--
                if (remaining <= 0) {
                    send.text = "An $name senden"
                    send.isEnabled = true
                } else {
                    send.text = "An $name senden ($remaining)"
                    main.postDelayed(this, 1000)
                }
            }
        }
        main.postDelayed(tick, 1000)
    }

    // ---------------------------------------------------------------- Sperre

    fun showLock() {
        val prefs = service.settings
        val root = column(Color.parseColor("#0E2420"))
        root.addView(text("🔒", 48f))
        root.addView(text("Handy gesperrt", 26f, bold = true))
        val countdown = text("", 40f, bold = true)
        root.addView(countdown)
        root.addView(text(
            "Zu viele Vorfälle in kurzer Zeit. Nutze die Pause bewusst – " +
                "die Sperre endet automatisch.", 15f, color = Color.parseColor("#A8D5C8"),
        ))

        val allowed = prefs.lockAllowedApps.filter { service.packageManager.getLaunchIntentForPackage(it) != null }
        if (allowed.isNotEmpty()) {
            root.addView(text("Erlaubte Apps", 16f, bold = true).apply { setPadding(0, dp(24), 0, 0) })
            for (pkg in allowed.sortedBy { appLabel(it) }) {
                root.addView(appButton(pkg))
            }
        }
        root.addView(button("📞 Telefon / Notruf") {
            hide()
            service.openDialer()
        })

        show(Mode.LOCK, ScrollView(service).apply { addView(root); isFillViewport = true })

        val tick = object : Runnable {
            override fun run() {
                val rest = prefs.lockUntil - System.currentTimeMillis()
                if (rest <= 0) {
                    hide()
                    if (prefs.redirectAfterLock && prefs.hasRedirectApp) service.redirectToApp(prefs.redirectApp)
                    return
                }
                countdown.text = Relapse.formatRemaining(rest)
                main.postDelayed(this, 1000)
            }
        }
        tick.run()
    }

    private fun appButton(pkg: String): View = LinearLayout(service).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(10), dp(14), dp(10))
        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.WHITE) }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(10) }
        addView(ImageView(service).apply {
            try { setImageDrawable(service.packageManager.getApplicationIcon(pkg)) } catch (_: Throwable) {}
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
        })
        addView(TextView(service).apply {
            text = appLabel(pkg)
            textSize = 16f
            setTextColor(Color.parseColor("#12312A"))
            setPadding(dp(14), 0, 0, 0)
        })
        setOnClickListener {
            // Sperrbildschirm erst ausblenden, wenn die erlaubte App wirklich offen ist
            // (Android startet Apps nur, solange unser Fenster sichtbar ist)
            service.launchApp(pkg, immediate = true)
            main.postDelayed({ if (mode == Mode.LOCK) hide() }, 1500)
        }
    }

    private fun appLabel(pkg: String): String = try {
        val pm = service.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Throwable) { pkg }

    private fun startOfDay(): Long {
        val c = java.util.Calendar.getInstance()
        c.set(java.util.Calendar.HOUR_OF_DAY, 0)
        c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0)
        c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }
}
