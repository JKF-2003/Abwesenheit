package de.klarsicht.app

import android.content.Context

/**
 * Prüft Domains (nicht eingetippten Text!) gegen die Sperrliste.
 * "porno" in eine Suchmaschine zu tippen ist erlaubt – erst das Öffnen einer
 * pornografischen Seite wird verhindert.
 */
class DomainBlocklist(
    baseDomains: Collection<String>,
    customDomains: Collection<String> = emptyList(),
    private val useKeywords: Boolean = true,
) {
    private val domains: Set<String> = (baseDomains + customDomains)
        .mapNotNull { normalizeHost(it) }
        .toHashSet()

    fun isBlocked(hostOrUrl: String): Boolean {
        val host = normalizeHost(hostOrUrl) ?: return false
        if (host.substringAfterLast('.') in ADULT_TLDS) return true
        // Domain selbst und alle übergeordneten Domains prüfen
        var h = host
        while (true) {
            if (h in domains) return true
            val dot = h.indexOf('.')
            if (dot < 0) break
            h = h.substring(dot + 1)
        }
        if (useKeywords) {
            val labels = host.split('.', '-')
            if (labels.any { label -> HOST_KEYWORDS.any { label.contains(it) } }) return true
        }
        return false
    }

    companion object {
        /** Von der ICANN für Erwachseneninhalte vorgesehene Top-Level-Domains. */
        val ADULT_TLDS = setOf("xxx", "porn", "sex", "adult")

        /** Teilwörter, die in Hostnamen (nicht in Suchbegriffen!) auf Pornoseiten hinweisen. */
        val HOST_KEYWORDS = listOf("porn", "xvideo", "xnxx", "xhamster", "hentai", "redtube", "youjizz")

        /**
         * Extrahiert den Hostnamen aus einer Adresse. Gibt null zurück, wenn der Text
         * keine Adresse ist (z. B. ein Suchbegriff mit Leerzeichen oder ohne Punkt).
         */
        fun normalizeHost(input: String): String? {
            var s = input.trim().lowercase()
            if (s.isEmpty() || s.startsWith("#")) return null
            if (s.any { it.isWhitespace() }) return null
            s = s.substringAfter("://")
            s = s.takeWhile { it != '/' && it != '?' && it != '#' }
            s = s.substringAfterLast('@').substringBefore(':')
            s = s.trimEnd('.').removePrefix("*.")
            if (!s.contains('.')) return null
            if (!s.all { it.isLetterOrDigit() || it == '.' || it == '-' }) return null
            return s
        }

        fun parseList(text: String): List<String> =
            text.lineSequence().map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }.toList()

        @Volatile private var cachedBase: List<String>? = null

        fun fromPrefs(context: Context, prefs: Prefs): DomainBlocklist {
            val base = cachedBase ?: context.assets.open("blocked_domains.txt").bufferedReader()
                .use { parseList(it.readText()) }.also { cachedBase = it }
            return DomainBlocklist(base, prefs.customDomains, prefs.keywordDomains)
        }
    }
}
