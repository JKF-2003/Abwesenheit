package de.klarsicht.app

/**
 * Reine Entscheidungslogik für das NudeNet-Modell (ohne Android-Abhängigkeiten,
 * damit sie per Unit-Test geprüft werden kann). Identisch zur PC-Version
 * (desktop/klarsicht/detection.py).
 */
object Detection {
    val LABELS = listOf(
        "FEMALE_GENITALIA_COVERED", // 0
        "FACE_FEMALE",              // 1
        "BUTTOCKS_EXPOSED",         // 2
        "FEMALE_BREAST_EXPOSED",    // 3
        "FEMALE_GENITALIA_EXPOSED", // 4
        "MALE_BREAST_EXPOSED",      // 5
        "ANUS_EXPOSED",             // 6
        "FEET_EXPOSED",             // 7
        "BELLY_COVERED",            // 8
        "FEET_COVERED",             // 9
        "ARMPITS_COVERED",          // 10
        "ARMPITS_EXPOSED",          // 11
        "FACE_MALE",                // 12
        "BELLY_EXPOSED",            // 13
        "MALE_GENITALIA_EXPOSED",   // 14
        "ANUS_COVERED",             // 15
        "FEMALE_BREAST_COVERED",    // 16
        "BUTTOCKS_COVERED",         // 17
    )

    private const val GENITALIA_COVERED = 0
    private const val BUTTOCKS_EXPOSED = 2
    private const val BREAST_EXPOSED = 3
    private const val F_GENITALIA_EXPOSED = 4
    private const val ANUS_EXPOSED = 6
    private const val BELLY_EXPOSED = 13
    private const val M_GENITALIA_EXPOSED = 14
    private const val BREAST_COVERED = 16
    private const val BUTTOCKS_COVERED = 17

    /** Klare Nacktheit. (Freier Männeroberkörper zählt bewusst nicht – Badehose.) */
    private val EXPOSED = intArrayOf(BREAST_EXPOSED, F_GENITALIA_EXPOSED, M_GENITALIA_EXPOSED, ANUS_EXPOSED)

    /** Empfindlichkeit 1..5 → minimale Modell-Konfidenz. */
    fun thresholdFor(sensitivity: Int): Float = when (sensitivity) {
        1 -> 0.75f
        2 -> 0.62f
        3 -> 0.50f
        4 -> 0.40f
        else -> 0.32f
    }

    data class Verdict(val hit: Boolean, val label: String = "", val score: Float = 0f)

    /**
     * @param maxScores höchste Konfidenz je Klasse (18 Werte)
     * @param includeCovered Unterwäsche/Bademode ebenfalls blockieren
     */
    fun evaluate(maxScores: FloatArray, threshold: Float, includeCovered: Boolean): Verdict {
        require(maxScores.size == LABELS.size)
        for (c in EXPOSED) {
            if (maxScores[c] >= threshold) return Verdict(true, LABELS[c], maxScores[c])
        }
        // Gesäß wird vom Modell auch bei knappen Bikinis gemeldet → etwas strengere Schwelle
        if (maxScores[BUTTOCKS_EXPOSED] >= threshold + 0.10f) {
            return Verdict(true, LABELS[BUTTOCKS_EXPOSED], maxScores[BUTTOCKS_EXPOSED])
        }
        if (includeCovered) {
            val t = threshold + 0.05f
            // Bedeckter Intimbereich / Gesäß: typisch für Unterwäsche & Bademode
            for (c in intArrayOf(GENITALIA_COVERED, BUTTOCKS_COVERED)) {
                if (maxScores[c] >= t) return Verdict(true, LABELS[c], maxScores[c])
            }
            // Bedeckte Brust allein trifft auch auf T-Shirts zu → nur zusammen mit freiem Bauch
            if (maxScores[BREAST_COVERED] >= t && maxScores[BELLY_EXPOSED] >= 0.30f) {
                return Verdict(true, LABELS[BREAST_COVERED], maxScores[BREAST_COVERED])
            }
        }
        return Verdict(false)
    }

    /** Für Hinweistexte: technisches Label → Deutsch. */
    fun describe(label: String): String = when (label) {
        "FEMALE_BREAST_EXPOSED" -> "Nacktheit (Brust)"
        "FEMALE_GENITALIA_EXPOSED", "MALE_GENITALIA_EXPOSED" -> "Nacktheit (Intimbereich)"
        "ANUS_EXPOSED", "BUTTOCKS_EXPOSED" -> "Nacktheit (Gesäß)"
        "FEMALE_GENITALIA_COVERED", "BUTTOCKS_COVERED", "FEMALE_BREAST_COVERED" -> "Unterwäsche/Bademode"
        else -> "Nacktheit"
    }
}
