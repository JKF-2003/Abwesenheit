package de.predigt.app;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

final class SummaryJson {
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    static Summary parse(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            return MAPPER.readValue(json, Summary.class);
        } catch (Exception e) {
            return null;
        }
    }

    static String write(Summary s) {
        try {
            return MAPPER.writeValueAsString(s);
        } catch (Exception e) {
            return "";
        }
    }

    /** Lesbarer Text zum Teilen/Kopieren. */
    static String toPlainText(Summary s, long date) {
        StringBuilder b = new StringBuilder();
        b.append(s.titel).append('\n');
        b.append(Format.date(date));
        if (!s.prediger.isEmpty()) b.append(" · ").append(s.prediger);
        b.append("\n\n");
        if (!s.bibelstellen.isEmpty()) b.append("📖 ").append(String.join(" · ", s.bibelstellen)).append("\n\n");
        if (!s.kernaussage.isEmpty()) b.append("Kernaussage: ").append(s.kernaussage).append("\n\n");
        int i = 1;
        for (Summary.Punkt p : s.hauptpunkte) {
            b.append(i++).append(". ").append(p.titel).append('\n').append("   ").append(p.text).append('\n');
        }
        if (!s.hauptpunkte.isEmpty()) b.append('\n');
        if (!s.zusammenfassung.isEmpty()) b.append(s.zusammenfassung).append("\n\n");
        if (!s.anwendung.isEmpty()) {
            b.append("Für meinen Alltag:\n");
            for (String a : s.anwendung) b.append("• ").append(a).append('\n');
            b.append('\n');
        }
        if (!s.zitat.isEmpty()) b.append("„").append(s.zitat).append("“\n");
        return b.toString().trim();
    }

    private SummaryJson() {}
}
