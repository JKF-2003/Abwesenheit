package de.predigt.app;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    private final SharedPreferences p;

    Prefs(Context c) {
        p = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    String apiKey() { return p.getString("apiKey", "").trim(); }
    void setApiKey(String k) { p.edit().putString("apiKey", k.trim()).apply(); }

    String language() { return p.getString("language", "de-DE"); }
    void setLanguage(String l) { p.edit().putString("language", l).apply(); }

    boolean muteBeeps() { return p.getBoolean("muteBeeps", true); }
    void setMuteBeeps(boolean b) { p.edit().putBoolean("muteBeeps", b).apply(); }
}
