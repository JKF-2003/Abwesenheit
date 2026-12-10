package de.klarsicht.app

/**
 * Zählt Vorfälle ("Rückfälle") und entscheidet, wann das Handy gesperrt wird.
 * Regel: Erreicht die Zahl der Vorfälle innerhalb des Zeitfensters die
 * eingestellte Schwelle, wird für die eingestellte Dauer gesperrt.
 */
object Relapse {
    /** Mehrere Treffer kurz hintereinander (dieselbe Situation) zählen nur einmal. */
    const val DEDUPE_MS = 30_000L
    private const val HISTORY_MS = 30L * 24 * 60 * 60 * 1000

    data class Decision(val log: List<Long>, val counted: Boolean, val lock: Boolean)

    fun decide(log: List<Long>, now: Long, windowMs: Long, threshold: Int): Decision {
        val recent = log.filter { now - it < windowMs }
        if (recent.isNotEmpty() && now - recent.last() < DEDUPE_MS) {
            return Decision(recent, counted = false, lock = false)
        }
        val updated = recent + now
        return if (updated.size >= threshold) Decision(emptyList(), counted = true, lock = true)
        else Decision(updated, counted = true, lock = false)
    }

    /** @property counted neuer Rückfall (nicht nur Wiederholung derselben Situation) */
    data class Result(val counted: Boolean, val lockStarted: Boolean)

    /** Registriert einen Vorfall. */
    @Synchronized
    fun register(prefs: Prefs, reason: String, now: Long = System.currentTimeMillis()): Result {
        prefs.lastReason = reason
        if (isLocked(prefs, now)) return Result(counted = false, lockStarted = false)
        val d = decide(prefs.windowLog, now, prefs.relapseWindowMin * 60_000L, prefs.relapseThreshold)
        if (d.counted) prefs.history = prefs.history.filter { now - it < HISTORY_MS } + now
        val lock = d.lock && prefs.lockEnabled
        prefs.windowLog = if (d.lock && !prefs.lockEnabled) emptyList() else d.log
        if (lock) prefs.lockUntil = now + prefs.lockDurationSec * 1000L
        return Result(d.counted, lock)
    }

    fun isLocked(prefs: Prefs, now: Long = System.currentTimeMillis()) = prefs.lockUntil > now

    fun countSince(prefs: Prefs, since: Long) = prefs.history.count { it >= since }

    fun formatRemaining(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }
}
