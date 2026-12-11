package de.predigt.app;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Findet Bibelstellen in einem (gesprochenen) Text, z. B. "Johannes 3,16",
 * "Johannes drei sechzehn", "Psalm dreiundzwanzig", "erster Korinther dreizehn Vers vier bis sieben".
 */
final class BibleRefs {

    /** {Anzeigename, Schreibweisen (klein, ohne Ordnungszahl)…}; "#" = Buch hat 1./2./3. */
    private static final String[][] BOOKS = {
            {"#Mose", "mose"}, {"Genesis", "genesis"}, {"Exodus", "exodus"}, {"Levitikus", "levitikus"},
            {"Numeri", "numeri"}, {"Deuteronomium", "deuteronomium"}, {"Josua", "josua"},
            {"Richter", "richter"}, {"Rut", "rut", "ruth"}, {"#Samuel", "samuel"}, {"#Könige", "könige", "koenige"},
            {"#Chronik", "chronik"}, {"Esra", "esra"}, {"Nehemia", "nehemia"}, {"Ester", "ester", "esther"},
            {"Hiob", "hiob", "ijob"}, {"Psalm", "psalm", "psalmen", "psalmist"}, {"Sprüche", "sprüche", "sprueche", "sprichwörter"},
            {"Prediger", "prediger", "kohelet"}, {"Hohelied", "hohelied", "hoheslied"}, {"Jesaja", "jesaja"},
            {"Jeremia", "jeremia"}, {"Klagelieder", "klagelieder"}, {"Hesekiel", "hesekiel", "ezechiel"},
            {"Daniel", "daniel"}, {"Hosea", "hosea"}, {"Joel", "joel"}, {"Amos", "amos"}, {"Obadja", "obadja"},
            {"Jona", "jona"}, {"Micha", "micha"}, {"Nahum", "nahum"}, {"Habakuk", "habakuk"},
            {"Zefanja", "zefanja", "zephanja"}, {"Haggai", "haggai"}, {"Sacharja", "sacharja"},
            {"Maleachi", "maleachi"}, {"Matthäus", "matthäus", "matthaeus", "mattäus"}, {"Markus", "markus"},
            {"Lukas", "lukas"}, {"#Johannes", "johannes"}, {"Apostelgeschichte", "apostelgeschichte"},
            {"Römer", "römer", "roemer", "römerbrief"}, {"#Korinther", "korinther", "korintherbrief"},
            {"Galater", "galater"}, {"Epheser", "epheser"}, {"Philipper", "philipper"}, {"Kolosser", "kolosser"},
            {"#Thessalonicher", "thessalonicher"}, {"#Timotheus", "timotheus"}, {"Titus", "titus"},
            {"Philemon", "philemon"}, {"Hebräer", "hebräer", "hebraeer", "hebräerbrief"}, {"Jakobus", "jakobus"},
            {"#Petrus", "petrus"}, {"Judas", "judas"}, {"Offenbarung", "offenbarung"},
    };

    private static final Pattern TOKEN = Pattern.compile("\\d+|[\\p{L}]+|[,:\\-–.]");

    static List<String> find(String text) {
        List<String> toks = new ArrayList<>();
        Matcher m = TOKEN.matcher(text);
        while (m.find()) toks.add(m.group().toLowerCase(Locale.GERMAN));

        Set<String> found = new LinkedHashSet<>();
        for (int i = 0; i < toks.size(); i++) {
            int j = i;
            int ord = ordinal(toks, j);
            if (ord > 0) j += toks.get(j).matches("\\d") ? 2 : 1;   // "1" "." oder "erster"
            if (j >= toks.size()) break;
            String[] book = book(toks.get(j));
            if (book == null) continue;
            boolean numbered = book[0].startsWith("#");
            String name = numbered ? book[0].substring(1) : book[0];
            if (numbered && ord > 0) name = ord + ". " + name;
            else if (!numbered && ord > 0) continue;       // "erster Markus" gibt es nicht
            j++;
            if (j < toks.size() && toks.get(j).equals("kapitel")) j++;
            int[] chap = number(toks, j);
            if (chap == null || chap[0] < 1 || chap[0] > 150) continue;
            j = chap[1];
            StringBuilder ref = new StringBuilder(name).append(' ').append(chap[0]);
            int k = j;
            boolean sep = false;
            while (k < toks.size() && (toks.get(k).equals(",") || toks.get(k).equals(":")
                    || toks.get(k).matches("vers|verse|versen"))) {
                k++;
                sep = true;
            }
            int[] verse = number(toks, k);
            // ohne Trennzeichen nur, wenn direkt eine zweite Zahl folgt ("johannes drei sechzehn")
            if (verse != null && verse[0] >= 1 && verse[0] <= 176 && (sep || k == j)) {
                ref.append(',').append(verse[0]);
                k = verse[1];
                if (k < toks.size() && (toks.get(k).equals("-") || toks.get(k).equals("–") || toks.get(k).equals("bis"))) {
                    int[] end = number(toks, k + 1);
                    if (end != null && end[0] > verse[0] && end[0] <= 176) ref.append('-').append(end[0]);
                }
            }
            found.add(ref.toString());
            i = j - 1;
        }
        return new ArrayList<>(found);
    }

    private static String[] book(String tok) {
        for (String[] b : BOOKS) {
            for (int i = 1; i < b.length; i++) if (b[i].equals(tok)) return b;
        }
        return null;
    }

    /** 1/2/3, wenn an Position i eine Ordnungszahl steht ("1." / "erster" / "zweiten" …), sonst 0. */
    private static int ordinal(List<String> t, int i) {
        String s = t.get(i);
        if (s.matches("[123]") && i + 1 < t.size() && t.get(i + 1).equals(".")) return Integer.parseInt(s);
        if (s.matches("erste[nrs]?")) return 1;
        if (s.matches("zweite[nrs]?")) return 2;
        if (s.matches("dritte[nrs]?")) return 3;
        return 0;
    }

    /** Zahl (Ziffern oder Zahlwort) an Position i: {Wert, Position danach} oder null. */
    static int[] number(List<String> t, int i) {
        if (i >= t.size()) return null;
        String s = t.get(i);
        if (s.matches("\\d{1,3}")) return new int[]{Integer.parseInt(s), i + 1};
        int v = word(s);
        return v > 0 ? new int[]{v, i + 1} : null;
    }

    private static final String[] ONES = {"", "eins", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun"};
    private static final String[] TEENS = {"zehn", "elf", "zwölf", "dreizehn", "vierzehn", "fünfzehn",
            "sechzehn", "siebzehn", "achtzehn", "neunzehn"};
    private static final String[] TENS = {"", "", "zwanzig", "dreißig", "vierzig", "fünfzig",
            "sechzig", "siebzig", "achtzig", "neunzig"};

    /** Deutsches Zahlwort 1–199 → Zahl, sonst 0. */
    static int word(String s) {
        s = s.replace("dreissig", "dreißig").replace("fuenf", "fünf").replace("zwoelf", "zwölf");
        int hundred = 0;
        if (s.startsWith("einhundert")) { hundred = 100; s = s.substring(10); }
        else if (s.startsWith("hundert")) { hundred = 100; s = s.substring(7); }
        if (s.isEmpty()) return hundred;
        // "ein"/"eine" allein sind fast immer Artikel ("Markus, ein Freund …"), keine Zahl
        if (s.equals("ein") || s.equals("eine")) return hundred > 0 ? hundred + 1 : 0;
        int v = below100(s);
        return v > 0 ? hundred + v : 0;
    }

    private static int below100(String s) {
        for (int i = 1; i < ONES.length; i++) if (ONES[i].equals(s)) return i;
        for (int i = 0; i < TEENS.length; i++) if (TEENS[i].equals(s)) return 10 + i;
        for (int i = 2; i < TENS.length; i++) if (TENS[i].equals(s)) return 10 * i;
        int und = s.indexOf("und");
        if (und > 0) {
            String one = s.substring(0, und), ten = s.substring(und + 3);
            int o = one.equals("ein") ? 1 : 0;
            for (int i = 2; i < ONES.length && o == 0; i++) if (ONES[i].equals(one)) o = i;
            for (int i = 2; i < TENS.length; i++) if (TENS[i].equals(ten) && o > 0) return 10 * i + o;
        }
        return 0;
    }

    private BibleRefs() {}
}
