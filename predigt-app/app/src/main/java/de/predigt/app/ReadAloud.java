package de.predigt.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Liest Texte mit der Sprachausgabe von Android vor. Lange Texte werden in Abschnitte zerlegt,
 * damit man pausieren, vor- und zurückspringen und das Tempo ändern kann.
 */
final class ReadAloud implements TextToSpeech.OnInitListener {

    interface Listener {
        void onReaderChanged();
    }

    static final float[] RATES = {0.8f, 1.0f, 1.25f, 1.5f};
    private static final int MAX_CHUNK = 350;
    private static ReadAloud instance;

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;
    private boolean ready;
    private boolean playWhenReady;
    private String title = "";
    private List<String> chunks = new ArrayList<>();
    private int index;
    private boolean speaking;
    private int rateIdx = 1;
    private String error;
    private Listener listener;

    static ReadAloud get(Context c) {
        if (instance == null) instance = new ReadAloud(c.getApplicationContext());
        return instance;
    }

    private ReadAloud(Context app) {
        this.app = app;
    }

    void setListener(Listener l) { listener = l; }
    void clearListener(Listener l) { if (listener == l) listener = null; }

    boolean active() { return !chunks.isEmpty(); }
    boolean speaking() { return speaking; }
    int index() { return index; }
    int total() { return chunks.size(); }
    String title() { return title; }
    String error() { return error; }
    float rate() { return RATES[rateIdx]; }

    void start(String title, String text) {
        this.title = title;
        chunks = split(text);
        index = 0;
        error = null;
        if (chunks.isEmpty()) {
            stop();
            return;
        }
        play();
    }

    void play() {
        if (chunks.isEmpty()) return;
        speaking = true;
        if (tts == null) {
            playWhenReady = true;
            tts = new TextToSpeech(app, this);
            changed();
            return;
        }
        if (!ready) {
            playWhenReady = true;
            changed();
            return;
        }
        tts.setSpeechRate(rate());
        for (int i = index; i < chunks.size(); i++) {
            tts.speak(chunks.get(i), i == index ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, null, "c" + i);
        }
        changed();
    }

    void pause() {
        speaking = false;
        playWhenReady = false;
        if (tts != null) tts.stop();
        changed();
    }

    void toggle() {
        if (speaking) pause();
        else play();
    }

    void skip(int delta) {
        if (chunks.isEmpty()) return;
        index = Math.max(0, Math.min(chunks.size() - 1, index + delta));
        if (speaking) play();
        else changed();
    }

    void nextRate() {
        rateIdx = (rateIdx + 1) % RATES.length;
        if (speaking) play();
        else changed();
    }

    void stop() {
        speaking = false;
        error = null;
        playWhenReady = false;
        if (tts != null) tts.stop();
        chunks = new ArrayList<>();
        index = 0;
        changed();
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS) {
            fail("Die Sprachausgabe von Android ist nicht verfügbar.");
            return;
        }
        Locale loc = Locale.forLanguageTag(new Prefs(app).language());
        int r = tts.setLanguage(loc);
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            fail("Für " + loc.getDisplayLanguage(Locale.GERMAN) + " ist keine Stimme installiert. "
                    + "Android-Einstellungen → „Text-in-Sprache“ → Sprachdaten installieren.");
            return;
        }
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String id) {
                main.post(() -> {
                    index = Integer.parseInt(id.substring(1));
                    changed();
                });
            }

            @Override
            public void onDone(String id) {
                main.post(() -> {
                    if (Integer.parseInt(id.substring(1)) == chunks.size() - 1) {
                        speaking = false;     // fertig – zurück an den Anfang
                        index = 0;
                        changed();
                    }
                });
            }

            @Override
            public void onError(String id) {
                main.post(() -> fail("Fehler bei der Sprachausgabe."));
            }
        });
        ready = true;
        if (playWhenReady) {
            playWhenReady = false;
            play();
        }
    }

    private void fail(String msg) {
        error = msg;
        speaking = false;
        playWhenReady = false;
        changed();
    }

    private void changed() {
        if (listener != null) listener.onReaderChanged();
    }

    /** Zerlegt in Abschnitte von höchstens ~350 Zeichen, bevorzugt an Satzenden. */
    static List<String> split(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String para : text.trim().split("\\n\\s*\\n")) {
            for (String sentence : para.replaceAll("\\s+", " ").split("(?<=[.!?:;])\\s+")) {
                for (String piece : hardWrap(sentence.trim())) {
                    if (piece.isEmpty()) continue;
                    if (cur.length() > 0 && cur.length() + piece.length() + 1 > MAX_CHUNK) {
                        out.add(cur.toString());
                        cur.setLength(0);
                    }
                    if (cur.length() > 0) cur.append(' ');
                    cur.append(piece);
                }
            }
            if (cur.length() > 0) {      // Absatzende = Abschnittsende
                out.add(cur.toString());
                cur.setLength(0);
            }
        }
        return out;
    }

    /** Sätze ohne Satzzeichen (Spracherkennung) an Wortgrenzen umbrechen. */
    private static List<String> hardWrap(String s) {
        List<String> out = new ArrayList<>();
        while (s.length() > MAX_CHUNK) {
            int cut = s.lastIndexOf(' ', MAX_CHUNK);
            if (cut <= 0) cut = MAX_CHUNK;
            out.add(s.substring(0, cut).trim());
            s = s.substring(cut).trim();
        }
        out.add(s);
        return out;
    }
}
