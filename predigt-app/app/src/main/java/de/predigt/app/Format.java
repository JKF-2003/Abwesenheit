package de.predigt.app;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class Format {
    static String date(long t) {
        return new SimpleDateFormat("EEEE, d. MMMM yyyy", Locale.GERMANY).format(new Date(t));
    }

    static String shortDate(long t) {
        return new SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.GERMANY).format(new Date(t));
    }

    static String duration(long ms) {
        long s = ms / 1000;
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
                     : String.format(Locale.ROOT, "%02d:%02d", m, sec);
    }

    private Format() {}
}
