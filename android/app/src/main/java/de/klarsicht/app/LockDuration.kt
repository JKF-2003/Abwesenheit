package de.klarsicht.app

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Sperrdauer in Sekunden (1 s … 24 h).
 * Der Schieberegler ist logarithmisch: links sehr fein (einzelne Sekunden),
 * rechts grob (Stunden). Für sekundengenaues Einstellen gibt es ±-Knöpfe.
 */
object LockDuration {
    const val MIN_SEC = 1L
    const val MAX_SEC = 24L * 3600
    const val SLIDER_MAX = 1000

    /** Schnellwahl (Sekunden → Beschriftung). */
    val PRESETS = listOf(
        60L to "1 Min", 120L to "2 Min", 180L to "3 Min", 300L to "5 Min", 600L to "10 Min",
        900L to "15 Min", 1800L to "30 Min", 3600L to "1 Std", 7200L to "2 Std",
        14400L to "4 Std", 28800L to "8 Std", 86400L to "24 Std",
    )

    fun clamp(sec: Long) = sec.coerceIn(MIN_SEC, MAX_SEC)

    fun fromSlider(pos: Int): Long {
        val p = pos.coerceIn(0, SLIDER_MAX).toDouble() / SLIDER_MAX
        return clamp(exp(p * ln(MAX_SEC.toDouble())).roundToLong())
    }

    fun toSlider(sec: Long): Int =
        (ln(clamp(sec).toDouble()) / ln(MAX_SEC.toDouble()) * SLIDER_MAX).roundToInt().coerceIn(0, SLIDER_MAX)

    /** z. B. "1 Std 2 Min 5 Sek", "10 Min", "45 Sek" */
    fun format(sec: Long): String {
        val s = clamp(sec)
        val h = s / 3600
        val m = (s % 3600) / 60
        val r = s % 60
        return buildList {
            if (h > 0) add("$h Std")
            if (m > 0) add("$m Min")
            if (r > 0) add("$r Sek")
        }.joinToString(" ")
    }
}
