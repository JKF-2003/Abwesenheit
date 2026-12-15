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

    /**
     * Klassen, die das Modell bei Gegenständen (Werkzeug, Griffe, Obst …) am häufigsten
     * fälschlich meldet → höhere Schwelle.
     */
    private val OBJECT_PRONE = intArrayOf(M_GENITALIA_EXPOSED, ANUS_EXPOSED, BUTTOCKS_EXPOSED)
    const val OBJECT_PRONE_EXTRA = 0.10f

    /** Mindestwert, ab dem ein anderes Körperteil als „Mensch im Bild“ zählt. */
    const val CONTEXT_MIN = 0.35f

    /**
     * Körperteile, die einen Menschen im Bild belegen. Füße und Achseln zählen bewusst nicht:
     * Hände und Haut in Nahaufnahme hält das Modell oft dafür.
     */
    private val CONTEXT = intArrayOf(
        1, 12, // Gesichter
        13, 8, // Bauch frei / bedeckt
        3, 16, // Brust frei / bedeckt
        2, 17, // Gesäß frei / bedeckt
        0, 4, 14, 6, 15, // Intimbereich / Anus
        5, // Männeroberkörper
    )

    /** Ohne weiteres Körperteil im Bild zählt ein Treffer nur, wenn das Modell sehr sicher ist. */
    fun strongThreshold(threshold: Float): Float = minOf(threshold + 0.25f, 0.90f)

    /** Gibt es außer [except] ein weiteres Körperteil im Bild (Gesicht, Bauch, Achseln, Füße …)? */
    fun hasBodyContext(s: FloatArray, except: Int): Boolean =
        CONTEXT.any { it != except && s[it] >= CONTEXT_MIN }

    /** Freie Körperstelle mit Schutz vor Fehlalarmen. */
    private fun exposedHit(s: FloatArray, c: Int, threshold: Float): Boolean {
        val t = threshold + if (c in OBJECT_PRONE) OBJECT_PRONE_EXTRA else 0f
        if (s[c] < t) return false
        return s[c] >= strongThreshold(t) || hasBodyContext(s, c)
    }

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
            if (exposedHit(maxScores, c, threshold)) return Verdict(true, LABELS[c], maxScores[c])
        }
        // Gesäß wird auch bei knappen Bikinis und Gegenständen gemeldet → strengere Schwelle (OBJECT_PRONE)
        if (exposedHit(maxScores, BUTTOCKS_EXPOSED, threshold)) {
            return Verdict(true, LABELS[BUTTOCKS_EXPOSED], maxScores[BUTTOCKS_EXPOSED])
        }
        if (includeCovered) {
            val t = threshold + 0.05f
            // Bedeckter Intimbereich / Gesäß: typisch für Unterwäsche & Bademode
            for (c in intArrayOf(GENITALIA_COVERED, BUTTOCKS_COVERED)) {
                if (maxScores[c] >= t && (maxScores[c] >= strongThreshold(t) || hasBodyContext(maxScores, c))) return Verdict(true, LABELS[c], maxScores[c])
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
