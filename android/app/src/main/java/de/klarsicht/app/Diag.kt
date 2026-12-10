package de.klarsicht.app

import android.app.Application
import android.content.Context
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Laufzeit-Diagnose, damit Probleme sichtbar werden (Startbildschirm → Diagnose). */
object Diag {
    @Volatile var scans = 0
    @Volatile var lastScanAt = 0L
    @Volatile var lastScanInfo = "noch kein Scan"
    @Volatile var lastUrl = ""
    @Volatile var autoSendInfo = ""
    @Volatile var serviceStartedAt = 0L

    private const val PREF_CRASH = "diag_last_crash"

    fun time(ms: Long): String =
        if (ms == 0L) "–" else SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(Date(ms))

    fun screenshotError(code: Int): String = when (code) {
        1 -> "interner Fehler"
        2 -> "kein Zugriff (Bedienungshilfe neu einschalten)"
        3 -> "zu kurzer Abstand"
        4 -> "ungültiger Bildschirm"
        5 -> "geschütztes Fenster (Screenshot-Schutz der App)"
        else -> "Fehler $code"
    }

    fun lastCrash(context: Context): String = Prefs(context).sp.getString(PREF_CRASH, "") ?: ""

    fun clearCrash(context: Context) = Prefs(context).sp.edit().remove(PREF_CRASH).apply()

    /** Merkt sich Abstürze, damit sie in der App angezeigt werden können. */
    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val text = "${time(System.currentTimeMillis())} ${BuildConfig.VERSION_NAME}\n" + sw.toString().take(3000)
                Prefs(app).sp.edit().putString(PREF_CRASH, text).commit()
            } catch (_: Throwable) {}
            previous?.uncaughtException(thread, error)
        }
    }
}

class KlarsichtApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Diag.install(this)
    }
}
