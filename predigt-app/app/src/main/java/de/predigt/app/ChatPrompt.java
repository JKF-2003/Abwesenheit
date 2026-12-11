package de.predigt.app;

import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * Für die kostenlose Variante: Anweisung + Transkript zum Einfügen in die Claude-App,
 * und das Einlesen der Antwort, die man zurückkopiert.
 */
final class ChatPrompt {

    /** Beschreibung der Herkunft des Textes – für die Anweisung an Claude (Chat und API). */
    static String sourceNote(boolean photo) {
        return photo
                ? String.join("\n",
                    "Der Text wurde von Fotos abgeschrieben (automatische Texterkennung): Zeilenumbrüche, Trennstriche",
                    "und einzelne Zeichen können falsch sein. Es kann eine Predigt, eine Andacht, ein Bibeltext oder ein",
                    "anderer Text sein. Ist es keine Predigt, fasse ihn sinngemäß in denselben Feldern zusammen",
                    "(\"prediger\" = Autor, falls genannt).")
                : String.join("\n",
                    "Das Transkript stammt aus einer automatischen Spracherkennung: Satzzeichen fehlen oft, Wörter",
                    "(besonders Namen und Bibelstellen) können falsch erkannt sein, und am Anfang oder Ende können Teile",
                    "des Gottesdienstes stehen, die nicht zur Predigt gehören – lass diese weg.");
    }

    static String build(String transcript) {
        return build(transcript, false);
    }

    static String build(String transcript, boolean photo) {
        return String.join("\n",
                photo ? "Bitte erstelle Notizen aus dem folgenden Text."
                      : "Bitte erstelle Predigt-Notizen aus dem folgenden Transkript einer Predigt.",
                sourceNote(photo),
                "Gib wieder, was gesagt wurde, und erfinde nichts dazu. Korrigiere offensichtliche Erkennungsfehler",
                "(z. B. 'Johannes drei sechzehn' → 'Johannes 3,16'). Schreibe auf Deutsch, klar und in kurzen Sätzen.",
                "",
                "Antworte NUR mit einem JSON-Codeblock genau in diesem Format (ohne weiteren Text):",
                "```json",
                "{",
                "  \"titel\": \"kurzer Titel, max. 8 Wörter\",",
                "  \"prediger\": \"Name, falls genannt, sonst leer\",",
                "  \"bibelstellen\": [\"Johannes 3,16\"],",
                "  \"kernaussage\": \"die zentrale Botschaft in einem Satz\",",
                "  \"hauptpunkte\": [{\"titel\": \"2–6 Wörter\", \"text\": \"1–2 Sätze\"}],",
                "  \"zusammenfassung\": \"1–3 kurze Absätze\",",
                "  \"anwendung\": [\"2–4 konkrete Anregungen für den Alltag\"],",
                "  \"zitat\": \"ein prägnanter Satz aus der Predigt, sonst leer\"",
                "}",
                "```",
                "Gib 3 bis 5 Hauptpunkte in der Reihenfolge der Predigt an.",
                "",
                "<transkript>",
                transcript.trim(),
                "</transkript>");
    }

    private static final JsonMapper LENIENT = JsonMapper.builder()
            .enable(JsonReadFeature.ALLOW_TRAILING_COMMA)
            .enable(JsonReadFeature.ALLOW_JAVA_COMMENTS)
            .enable(JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** Liest die eingefügte Antwort (mit oder ohne ```-Codeblock und Begleittext). null = nicht lesbar. */
    static Summary parse(String answer) {
        if (answer == null) return null;
        int a = answer.indexOf('{'), b = answer.lastIndexOf('}');
        if (a < 0 || b <= a) return null;
        String json = answer.substring(a, b + 1)
                // Typografische Anführungszeichen, falls die Antwort durch eine Autokorrektur ging
                .replace('“', '"').replace('”', '"').replace('„', '"');
        try {
            return normalize(LENIENT.readValue(json, Summary.class));
        } catch (Exception e) {
            return null;
        }
    }

    /** null-Felder durch leere Werte ersetzen, damit Grafik und Formular nie stolpern. */
    static Summary normalize(Summary s) {
        if (s == null) return null;
        if (s.titel == null) s.titel = "";
        if (s.prediger == null) s.prediger = "";
        if (s.kernaussage == null) s.kernaussage = "";
        if (s.zusammenfassung == null) s.zusammenfassung = "";
        if (s.zitat == null) s.zitat = "";
        s.bibelstellen = clean(s.bibelstellen);
        s.anwendung = clean(s.anwendung);
        List<Summary.Punkt> pts = new ArrayList<>();
        if (s.hauptpunkte != null) {
            for (Summary.Punkt p : s.hauptpunkte) {
                if (p == null) continue;
                if (p.titel == null) p.titel = "";
                if (p.text == null) p.text = "";
                if (!p.titel.isBlank() || !p.text.isBlank()) pts.add(p);
            }
        }
        s.hauptpunkte = pts;
        return s;
    }

    private static List<String> clean(List<String> in) {
        List<String> out = new ArrayList<>();
        if (in != null) for (String x : in) if (x != null && !x.isBlank()) out.add(x.trim());
        return out;
    }

    private ChatPrompt() {}
}
