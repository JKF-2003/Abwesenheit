package de.predigt.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class FreeModesTest {

    static final String SAMPLE = String.join(" ",
            "guten Morgen liebe Gemeinde schön dass ihr alle da seid wir lesen heute aus Lukas 15 Vers 1 bis 7",
            "das Gleichnis vom verlorenen Schaf",
            "ein Hirte hat hundert Schafe und eines geht verloren und was macht der Hirte er lässt die neunundneunzig",
            "zurück und sucht das eine Schaf bis er es findet",
            "für den Hirten ist das eine Schaf nicht ein Prozent sondern es hat einen Namen jedes Schaf zählt",
            "so ist Gott er zählt anders als wir bei Gott ist niemand eine Nummer",
            "und das Zweite der Hirte macht den ersten Schritt nicht das Schaf findet zurück sondern der Hirte geht los",
            "Gnade beginnt immer bei Gott und nicht bei uns das sehen wir auch in Johannes drei sechzehn",
            "denn also hat Gott die Welt geliebt",
            "und das Dritte im Himmel ist Freude über einen Sünder der umkehrt Umkehr ist kein Gang nach Canossa",
            "Umkehr ist ein Fest der Hirte trägt das Schaf auf den Schultern nach Hause und feiert mit den Nachbarn",
            "lasst uns diese Woche an einen Menschen denken den wir aus den Augen verloren haben und ihn anrufen",
            "und du darfst dir abends sagen ich bin gesucht und gefunden der Hirte hat mich nicht aufgegeben",
            "wie es auch im Psalm dreiundzwanzig heißt der Herr ist mein Hirte mir wird nichts mangeln",
            "Gott gibt niemanden verloren er sucht jeden einzelnen bis er ihn findet Amen");

    @Test
    public void findsBibleReferences() {
        assertEquals(Arrays.asList("Lukas 15,1-7", "Johannes 3,16", "Psalm 23"), BibleRefs.find(SAMPLE));
        assertEquals(List.of("1. Korinther 13,4-7"), BibleRefs.find("im ersten Korinther dreizehn Vers vier bis sieben"));
        assertEquals(List.of("Römer 8,28"), BibleRefs.find("Römer 8:28 sagt"));
        assertEquals(List.of("Psalm 119"), BibleRefs.find("Psalm hundertneunzehn"));
        assertEquals(List.of("2. Timotheus 3,16"), BibleRefs.find("2. Timotheus Kapitel 3 Vers 16"));
        // Namen ohne Zahl sind keine Bibelstelle
        assertTrue(BibleRefs.find("Markus, ein Freund von mir, und Daniel haben erzählt").isEmpty());
    }

    @Test
    public void numberWords() {
        assertEquals(23, BibleRefs.word("dreiundzwanzig"));
        assertEquals(16, BibleRefs.word("sechzehn"));
        assertEquals(119, BibleRefs.word("hundertneunzehn"));
        assertEquals(31, BibleRefs.word("einunddreißig"));
        assertEquals(0, BibleRefs.word("ein"));
    }

    @Test
    public void offlineSummary() {
        Summary s = OfflineSummarizer.summarize(SAMPLE);
        System.out.println(SummaryJson.toPlainText(s, 0));
        assertFalse(s.titel.isEmpty());
        assertFalse(s.kernaussage.isEmpty());
        assertTrue(s.hauptpunkte.size() >= 3);
        assertEquals(3, s.bibelstellen.size());
        assertFalse(s.anwendung.isEmpty());
        assertTrue(OfflineSummarizer.summarize("").hauptpunkte.isEmpty());
    }

    @Test
    public void parsesPastedAnswer() {
        String answer = "Hier sind deine Notizen:\n```json\n{\n  \"titel\": \"Der gute Hirte\",\n"
                + "  \"prediger\": null,\n  \"bibelstellen\": [\"Lukas 15,1-7\",],\n"
                + "  \"hauptpunkte\": [{\"titel\": \"Gott zählt anders\", \"text\": \"Jeder zählt.\"}],\n"
                + "  \"extra\": 1\n}\n```\nIch hoffe, das hilft!";
        Summary s = ChatPrompt.parse(answer);
        assertNotNull(s);
        assertEquals("Der gute Hirte", s.titel);
        assertEquals("", s.prediger);
        assertEquals(1, s.hauptpunkte.size());
        assertEquals("", s.zitat);
        assertNull(ChatPrompt.parse("kein JSON hier"));
        assertTrue(ChatPrompt.build("Text").contains("<transkript>\nText\n</transkript>"));
    }
}
