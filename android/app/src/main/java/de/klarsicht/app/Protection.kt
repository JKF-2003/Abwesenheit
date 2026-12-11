package de.klarsicht.app

/**
 * Deinstallations-Schutz: Klarsicht lässt sich nur nach einer Wartezeit entfernen.
 *
 *  AUS       – kein Schutz
 *  AKTIV     – Deinstallieren, Beenden und Abschalten werden verhindert
 *  WARTEND   – Freigabe angefordert, Wartezeit läuft (Schutz bleibt aktiv)
 *  FREI      – Wartezeit vorbei: 60 Minuten lang lässt sich alles abschalten/deinstallieren,
 *              danach greift der Schutz automatisch wieder.
 */
object Protection {
    const val RELEASE_WINDOW_MS = 60 * 60 * 1000L
    const val DEFAULT_COOLDOWN_SEC = 24 * 3600L

    val COOLDOWN_CHOICES_SEC = longArrayOf(60, 120, 300, 3600, 6 * 3600, 24 * 3600, 3 * 24 * 3600, 7 * 24 * 3600)
    val COOLDOWN_LABELS = arrayOf("1 Minute", "2 Minuten", "5 Minuten", "1 Stunde", "6 Stunden", "24 Stunden (empfohlen)", "3 Tage", "7 Tage")

    enum class Phase { OFF, ACTIVE, PENDING, RELEASED }

    data class Status(val phase: Phase, val remainingMs: Long = 0L) {
        /** Schutz greift (Einstellungsseiten werden verlassen, Abschalten verhindert). */
        val guarding get() = phase == Phase.ACTIVE || phase == Phase.PENDING
    }

    /** Einstellungs-Schutz: Änderungen erst nach Wartezeit, dann 15 Minuten frei. Keine Nachricht. */
    const val SETTINGS_WINDOW_MS = 15 * 60 * 1000L
    val SETTINGS_CHOICES_SEC = longArrayOf(0, 60, 120, 300, 900, 3600, 6 * 3600, 24 * 3600)
    val SETTINGS_LABELS = arrayOf(
        "Aus", "1 Minute", "2 Minuten", "5 Minuten", "15 Minuten", "1 Stunde", "6 Stunden", "24 Stunden",
    )

    fun settingsLabel(sec: Long): String {
        val i = SETTINGS_CHOICES_SEC.indexOf(sec)
        return if (i >= 0) SETTINGS_LABELS[i] else LockDuration.format(sec)
    }

    /**
     * Sind Abschalt-Änderungen (Erkennung aus, Filter aus …) gerade gesperrt?
     * Gesperrt durch den Deinstallations- oder den Einstellungs-Schutz, frei während einer Einstellungs-Freigabe.
     */
    fun coreLocked(uninstall: Status, settings: Status): Boolean =
        (uninstall.guarding || settings.guarding) && settings.phase != Phase.RELEASED

    fun status(
        enabled: Boolean, requestedAt: Long, cooldownMs: Long, now: Long,
        windowMs: Long = RELEASE_WINDOW_MS,
    ): Status {
        if (!enabled) return Status(Phase.OFF)
        if (requestedAt <= 0L || requestedAt > now) return Status(Phase.ACTIVE)
        val releaseAt = requestedAt + cooldownMs
        return when {
            now < releaseAt -> Status(Phase.PENDING, releaseAt - now)
            now < releaseAt + windowMs -> Status(Phase.RELEASED, releaseAt + windowMs - now)
            else -> Status(Phase.ACTIVE) // Freigabe verfallen
        }
    }

    /** Wörter, an denen man die gefährlichen Einstellungsseiten erkennt (de/en). */
    private val DANGER_WORDS = listOf(
        "deinstallieren", "uninstall", "stopp erzwingen", "beenden erzwingen", "force stop",
        "geräteadministrator", "geräte-administrator", "device admin", "administrator-app",
        "deaktivieren", "deactivate", "trennen", "disconnect", "vergessen", "forget",
    )

    private val INSTALLER_HINTS = listOf("packageinstaller", "package.installer")
    private val SETTINGS_HINTS = listOf(
        "settings", "packageinstaller", "permissioncontroller", "securitycenter", "devicecare", ".lool",
        "com.samsung.android.sm",
    )

    fun isSettingsLike(pkg: String): Boolean {
        val p = pkg.lowercase()
        return SETTINGS_HINTS.any { p.contains(it) }
    }

    /**
     * Zeigt dieses Fenster eine Möglichkeit, Klarsicht zu entfernen oder abzuschalten?
     * @param texts sichtbare Texte des Fensters
     * @param ownMarker ein Ausschnitt der Bedienungshilfe-Beschreibung (eindeutig für Klarsicht)
     */
    fun isDangerousScreen(pkg: String, texts: List<String>, appLabel: String, ownMarker: String): Boolean {
        if (!isSettingsLike(pkg)) return false
        val all = texts.joinToString("\n").lowercase()
        if (ownMarker.isNotBlank() && all.contains(ownMarker.lowercase())) return true // Bedienungshilfe-Seite
        if (!all.contains(appLabel.lowercase())) return false
        val p = pkg.lowercase()
        if (INSTALLER_HINTS.any { p.contains(it) }) return true // „Klarsicht deinstallieren?“
        return DANGER_WORDS.any { all.contains(it) }
    }

    fun formatRemaining(ms: Long): String {
        val totalMin = (ms + 59_999) / 60_000
        val d = totalMin / 1440
        val h = (totalMin % 1440) / 60
        val m = totalMin % 60
        return when {
            d > 0 -> if (h > 0) "$d T $h Std" else "$d T"
            h > 0 -> "$h Std $m Min"
            else -> "$m Min"
        }
    }

    fun cooldownLabel(sec: Long): String {
        val i = COOLDOWN_CHOICES_SEC.indexOf(sec)
        return if (i >= 0) COOLDOWN_LABELS[i].substringBefore(" (") else LockDuration.format(sec)
    }
}
