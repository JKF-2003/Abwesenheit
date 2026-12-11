package de.predigt.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Einfache Zusammenfassung ohne KI und ohne Internet: wählt die aussagekräftigsten Sätze
 * aus dem Transkript aus (nach Häufigkeit der Schlüsselwörter) und findet Bibelstellen.
 * Das Ergebnis ist ein Entwurf, den man im Formular nachbessert.
 */
final class OfflineSummarizer {

    private static final Set<String> STOP = new HashSet<>(Arrays.asList((
            "aber alle allem allen aller alles also als am an ander andere anderen auch auf aus bei bin bis bist "
            + "da dabei damit dann das dass daß dein deine deinem deinen deiner dem den denn der des dich die dies "
            + "diese diesem diesen dieser dieses dir doch dort du durch ein eine einem einen einer eines einfach "
            + "er es etwas euch euer eure für gar gegen gehabt geht gewesen gibt ganz gut hab habe haben hat hatte "
            + "hätte hier hin hinter ich ihm ihn ihnen ihr ihre im immer in ins ist ja jede jedem jeden jeder jetzt "
            + "kann kein keine können könnte machen macht mal man manche mehr mein meine mich mir mit muss müssen "
            + "nach nicht nichts noch nun nur ob oder ohne schon sehr sein seine sich sie sind so solche soll sollen "
            + "sondern sozusagen über um und uns unser unsere unter viel vom von vor war waren warum was weil "
            + "welche wenn wer werde werden wie wieder will wir wird wirklich wo wollen worden würde zu zum zur "
            + "zwar zwischen heute gerade eben genau okay also ähm äh mhm halt eigentlich dann wurde haben heißt "
            + "sagen sagt gesagt mal manchmal irgendwie natürlich vielleicht weiß glaube denke meinen schon").split(" ")));

    /** Großgeschriebene Wörter, die kein gutes Thema/keine gute Überschrift sind. */
    private static final Set<String> NOT_TOPIC = new HashSet<>(Arrays.asList((
            "amen gemeinde morgen abend sonntag vers verse kapitel bibel predigt beispiel leute menschen "
            + "psalm johannes lukas markus matthäus römer korinther mose jesaja hebräer epheser galater "
            + "philipper kolosser petrus jakobus offenbarung apostelgeschichte timotheus").split(" ")));

    /** Hinweise auf Aufforderungen/Anwendung. */
    private static final Pattern APPLY = Pattern.compile(
            "(?i).*\\b(lasst uns|lass uns|wir (sollen|sollten|dürfen|können|müssen)|du (kannst|darfst|sollst)"
            + "|ihr (könnt|dürft|sollt)|probier|nimm dir|diese woche|im alltag|ermutig|ich lade (dich|euch) ein"
            + "|frag dich|überleg).*");

    static Summary summarize(String transcript) {
        String text = transcript.replaceAll("\\s+", " ").trim();
        List<String> sentences = sentences(text);

        // Wortgewichte: Häufigkeit, großgeschriebene Wörter (Substantive) zählen mehr
        Map<String, Double> weight = new HashMap<>();
        Map<String, String> display = new HashMap<>();
        for (String s : sentences) {
            String[] words = s.split("[^\\p{L}]+");
            for (int i = 0; i < words.length; i++) {
                String w = words[i];
                String lw = w.toLowerCase(Locale.GERMAN);
                if (lw.length() < 4 || STOP.contains(lw)) continue;
                boolean noun = i > 0 && Character.isUpperCase(w.charAt(0)) && !NOT_TOPIC.contains(lw);
                weight.merge(lw, noun ? 1.5 : 1.0, Double::sum);
                if (noun) display.putIfAbsent(lw, w);
            }
        }

        // Sätze bewerten
        List<Integer> idx = new ArrayList<>();
        double[] score = new double[sentences.size()];
        for (int i = 0; i < sentences.size(); i++) {
            String[] words = sentences.get(i).split("[^\\p{L}]+");
            if (words.length < 6 || words.length > 40) continue;
            Set<String> seen = new HashSet<>();
            double sc = 0;
            for (String w : words) {
                String lw = w.toLowerCase(Locale.GERMAN);
                if (seen.add(lw)) sc += weight.getOrDefault(lw, 0.0);
            }
            score[i] = sc / Math.sqrt(words.length);
            idx.add(i);
        }
        idx.sort(Comparator.comparingDouble((Integer i) -> -score[i]));

        Summary s = new Summary();
        s.bibelstellen = BibleRefs.find(text);
        if (s.bibelstellen.size() > 6) s.bibelstellen = new ArrayList<>(s.bibelstellen.subList(0, 6));

        List<String> nouns = topNouns(weight, display, 6);
        s.titel = nouns.isEmpty() ? "Predigt"
                : nouns.size() == 1 ? nouns.get(0) : nouns.get(0) + " und " + nouns.get(1);

        Set<Integer> used = new HashSet<>();
        if (!idx.isEmpty()) {
            s.kernaussage = tidy(sentences.get(idx.get(0)));
            used.add(idx.get(0));
        }

        // Hauptpunkte: die nächstbesten Sätze, in der Reihenfolge der Predigt
        List<Integer> points = new ArrayList<>();
        for (int i : idx) {
            if (points.size() >= 4) break;
            if (!used.contains(i) && farFrom(points, i, sentences.size())) points.add(i);
        }
        Collections.sort(points);
        Set<String> usedTitles = new HashSet<>();
        int n = 1;
        for (int i : points) {
            used.add(i);
            Summary.Punkt p = new Summary.Punkt();
            p.titel = bestNoun(sentences.get(i), weight, display, usedTitles);
            if (p.titel.isEmpty()) p.titel = "Gedanke " + n;
            usedTitles.add(p.titel.toLowerCase(Locale.GERMAN));
            p.text = tidy(sentences.get(i));
            s.hauptpunkte.add(p);
            n++;
        }

        for (int i = 0; i < sentences.size() && s.anwendung.size() < 3; i++) {
            String sen = sentences.get(i);
            int len = sen.split(" ").length;
            if (!used.contains(i) && len >= 5 && len <= 30 && APPLY.matcher(sen).matches()) {
                s.anwendung.add(tidy(sen));
                used.add(i);
            }
        }

        for (int i : idx) {
            int len = sentences.get(i).split(" ").length;
            if (!used.contains(i) && len >= 6 && len <= 18) {
                s.zitat = tidy(sentences.get(i));
                break;
            }
        }

        s.zusammenfassung = "Automatisch auf dem Handy aus dem Transkript ausgewählt (ohne KI) – "
                + "bitte prüfen und in eigenen Worten ergänzen.";
        return s;
    }

    private static final Set<String> SPLIT_BEFORE = new HashSet<>(Arrays.asList(
            "und", "aber", "denn", "doch", "sondern", "deshalb", "darum", "also", "lasst", "wie", "weil", "jetzt"));
    private static final Pattern LEADING_CONJ = Pattern.compile("(?i)^(und|aber|denn|doch|also|deshalb|darum|sondern)\\s+");

    /**
     * Zerlegt in Sätze. Ohne Satzzeichen (manche Spracherkennungen) werden lange Stücke
     * vor Bindewörtern wie "und", "aber", "denn" in Abschnitte von ~10–22 Wörtern geteilt.
     */
    static List<String> sentences(String text) {
        List<String> out = new ArrayList<>();
        for (String part : text.split("(?<=[.!?])\\s+")) {
            part = part.trim();
            if (part.isEmpty()) continue;
            String[] w = part.split(" ");
            if (w.length <= 25) {
                out.add(part);
                continue;
            }
            int start = 0;
            while (start < w.length) {
                int end = Math.min(w.length, start + 22);
                if (w.length - start > 22) {
                    // bestes Bindewort zwischen Wort 10 und 22 suchen, möglichst spät
                    for (int k = start + 22; k >= start + 10; k--) {
                        if (k < w.length && SPLIT_BEFORE.contains(w[k].toLowerCase(Locale.GERMAN))) {
                            end = k;
                            break;
                        }
                    }
                }
                if (w.length - end < 6) end = w.length;      // kein winziger Rest
                out.add(String.join(" ", Arrays.copyOfRange(w, start, end)));
                start = end;
            }
        }
        List<String> cleaned = new ArrayList<>();
        for (String s : out) {
            String c = LEADING_CONJ.matcher(s).replaceFirst("");
            if (!c.isBlank()) cleaned.add(c);
        }
        return cleaned;
    }

    private static boolean farFrom(List<Integer> chosen, int i, int total) {
        int gap = Math.max(1, total / 12);
        for (int c : chosen) if (Math.abs(c - i) < gap) return false;
        return true;
    }

    private static List<String> topNouns(Map<String, Double> weight, Map<String, String> display, int k) {
        List<Map.Entry<String, Double>> e = new ArrayList<>();
        for (Map.Entry<String, Double> x : weight.entrySet()) if (display.containsKey(x.getKey())) e.add(x);
        e.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        List<String> out = new ArrayList<>();
        for (int i = 0; i < e.size() && out.size() < k; i++) out.add(display.get(e.get(i).getKey()));
        return out;
    }

    private static String bestNoun(String sentence, Map<String, Double> weight, Map<String, String> display,
                                   Set<String> exclude) {
        String best = "";
        double bw = 0;
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (String w : sentence.split("[^\\p{L}]+")) {
            String lw = w.toLowerCase(Locale.GERMAN);
            if (!display.containsKey(lw) || exclude.contains(lw) || seen.containsKey(lw)) continue;
            seen.put(lw, true);
            double v = weight.getOrDefault(lw, 0.0);
            if (v > bw) {
                bw = v;
                best = display.get(lw);
            }
        }
        return best;
    }

    static String tidy(String s) {
        s = s.trim();
        if (s.isEmpty()) return s;
        s = Character.toUpperCase(s.charAt(0)) + s.substring(1);
        if (!s.matches("(?s).*[.!?…]$")) s += ".";
        return s;
    }

    private OfflineSummarizer() {}
}
