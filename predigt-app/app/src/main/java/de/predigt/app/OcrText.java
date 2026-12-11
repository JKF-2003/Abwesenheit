package de.predigt.app;

import java.util.ArrayList;
import java.util.List;

/** Macht aus erkannten Textblöcken (Zeilen) einen gut lesbaren Fließtext. */
final class OcrText {

    /** blocks: Absätze, jeweils als Liste ihrer Zeilen. */
    static String join(List<List<String>> blocks) {
        List<String> paras = new ArrayList<>();
        for (List<String> lines : blocks) {
            StringBuilder b = new StringBuilder();
            for (String raw : lines) {
                String line = raw.trim();
                if (line.isEmpty()) continue;
                int n = b.length();
                if (n == 0) {
                    b.append(line);
                } else if (b.charAt(n - 1) == '-' && n >= 2 && Character.isLetter(b.charAt(n - 2))
                        && Character.isLowerCase(line.charAt(0))) {
                    // Silbentrennung am Zeilenende: "Barm-" + "herzigkeit" → "Barmherzigkeit"
                    b.setLength(n - 1);
                    b.append(line);
                } else {
                    b.append(' ').append(line);
                }
            }
            if (b.length() > 0) paras.add(b.toString());
        }
        return String.join("\n\n", paras);
    }

    private OcrText() {}
}
