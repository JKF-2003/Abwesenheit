package de.predigt.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

/**
 * Nimmt die Predigt auf, indem die Android-Spracherkennung fortlaufend neu gestartet wird.
 * Jedes erkannte Stück wird an das Transkript angehängt und sofort gespeichert.
 */
public class RecordActivity extends Activity implements RecognitionListener {

    private static final int REQ_MIC = 1;
    private static final int[] MUTED_STREAMS = {
            AudioManager.STREAM_MUSIC, AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SermonStore store;
    private Prefs prefs;
    private Sermon sermon;

    private Button btnRec;
    private TextView timer, status, partial;
    private EditText transcript;

    private SpeechRecognizer recognizer;
    private boolean useOnDevice = true;
    private boolean recording;
    private long startedAt;       // elapsedRealtime beim Start des aktuellen Abschnitts
    private long baseDuration;    // Dauer aus früheren Abschnitten
    private int errorStreak;
    private boolean muted;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            timer.setText(Format.duration(currentDuration()));
            if (recording) handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_record);
        store = new SermonStore(this);
        prefs = new Prefs(this);

        String id = getIntent().getStringExtra("id");
        if (id == null && savedInstanceState != null) id = savedInstanceState.getString("id");
        sermon = id != null ? store.load(id) : null;
        if (sermon == null) sermon = store.create();
        setTitle(sermon.displayTitle());

        btnRec = findViewById(R.id.btnRec);
        timer = findViewById(R.id.timer);
        status = findViewById(R.id.status);
        partial = findViewById(R.id.partial);
        transcript = findViewById(R.id.transcript);

        transcript.setText(sermon.transcript);
        baseDuration = sermon.durationMs;
        timer.setText(Format.duration(baseDuration));
        if (!sermon.transcript.isEmpty()) status.setText("Tippe auf ●, um weiter aufzunehmen");

        btnRec.setOnClickListener(v -> {
            if (recording) stopRecording();
            else startRecordingWithPermission();
        });
        findViewById(R.id.btnDone).setOnClickListener(v -> finishAndSummarize());

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.setText("Keine Spracherkennung auf diesem Gerät gefunden. Du kannst aber einen Text einfügen.");
            btnRec.setEnabled(false);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("id", sermon.id);
    }

    // ---------------------------------------------------------------- Aufnahme

    private void startRecordingWithPermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
        } else {
            startRecording();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        if (requestCode == REQ_MIC && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            startRecording();
        } else {
            Toast.makeText(this, "Ohne Mikrofon-Erlaubnis kann nicht mitgeschrieben werden.", Toast.LENGTH_LONG).show();
        }
    }

    private void startRecording() {
        recording = true;
        errorStreak = 0;
        startedAt = SystemClock.elapsedRealtime();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        btnRec.setText("■");
        status.setText("Hört zu … Bildschirm bleibt an");
        if (prefs.muteBeeps()) setMuted(true);
        handler.post(tick);
        listen();
    }

    private void stopRecording() {
        if (!recording) return;
        baseDuration = currentDuration();
        recording = false;
        handler.removeCallbacksAndMessages(null);
        destroyRecognizer();
        setMuted(false);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        btnRec.setText("●");
        status.setText("Pausiert – ● zum Fortsetzen");
        commitPartial();
        persist();
    }

    private long currentDuration() {
        return recording ? baseDuration + SystemClock.elapsedRealtime() - startedAt : baseDuration;
    }

    private void listen() {
        if (!recording) return;
        if (recognizer == null) {
            if (useOnDevice && Build.VERSION.SDK_INT >= 31
                    && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
                recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
            } else {
                useOnDevice = false;
                recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            }
            recognizer.setRecognitionListener(this);
        }
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, prefs.language());
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        // Längere Pausen erlauben, damit Sätze nicht mitten im Gedanken abgeschnitten werden
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L);
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L);
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 60000L);
        if (Build.VERSION.SDK_INT >= 33) {
            i.putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY);
        }
        try {
            recognizer.startListening(i);
        } catch (Exception e) {
            restartSoon(500, true);
        }
    }

    private void restartSoon(long delayMs, boolean recreate) {
        if (!recording) return;
        if (recreate) destroyRecognizer();
        handler.postDelayed(this::listen, delayMs);
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            try {
                recognizer.cancel();
                recognizer.destroy();
            } catch (Exception ignored) {
            }
            recognizer = null;
        }
    }

    // ------------------------------------------------- RecognitionListener

    @Override public void onReadyForSpeech(Bundle params) { status.setText("Hört zu … Bildschirm bleibt an"); }
    @Override public void onBeginningOfSpeech() { }
    @Override public void onRmsChanged(float rmsdB) { }
    @Override public void onBufferReceived(byte[] buffer) { }
    @Override public void onEndOfSpeech() { }
    @Override public void onEvent(int eventType, Bundle params) { }

    @Override
    public void onPartialResults(Bundle b) {
        String t = best(b);
        if (t != null && !t.isEmpty()) partial.setText(t);
    }

    @Override
    public void onResults(Bundle b) {
        errorStreak = 0;
        append(best(b));
        partial.setText("");
        listen();
    }

    @Override
    public void onError(int error) {
        if (!recording) return;
        switch (error) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                // Stille oder nichts verstanden – einfach weiter zuhören
                commitPartial();
                restartSoon(100, false);
                return;
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                stopRecording();
                status.setText("Mikrofon-Erlaubnis fehlt");
                return;
            case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED:
            case SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE:
            case SpeechRecognizer.ERROR_CLIENT:
                if (useOnDevice) {
                    // Offline-Erkennung kann diese Sprache nicht – auf normale Erkennung wechseln
                    useOnDevice = false;
                    restartSoon(200, true);
                    return;
                }
                break;
            default:
                break;
        }
        commitPartial();
        errorStreak++;
        if (error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT
                || error == SpeechRecognizer.ERROR_SERVER) {
            status.setText("Keine Verbindung zur Spracherkennung – versuche es weiter …");
        } else if (errorStreak > 3) {
            status.setText("Spracherkennung hakt (Fehler " + error + ") – versuche es weiter …");
        }
        restartSoon(Math.min(5000, 300L * errorStreak), true);
    }

    private static String best(Bundle b) {
        ArrayList<String> r = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return r == null || r.isEmpty() ? null : r.get(0);
    }

    /** Teilergebnis übernehmen, falls die Erkennung abbricht, bevor ein Endergebnis kommt. */
    private void commitPartial() {
        CharSequence p = partial.getText();
        if (p != null && p.length() > 0) {
            append(p.toString());
            partial.setText("");
        }
    }

    private void append(String piece) {
        if (piece == null) return;
        piece = piece.trim();
        if (piece.isEmpty()) return;
        String cur = transcript.getText().toString();
        String sep = cur.isEmpty() || cur.endsWith(" ") || cur.endsWith("\n") ? "" : " ";
        // Erkennung liefert oft klein geschriebene Satzanfänge ohne Punkt
        if (!cur.isEmpty() && !cur.trim().matches("(?s).*[.!?:]$")) {
            transcript.append(sep + piece);
        } else {
            transcript.append(sep + Character.toUpperCase(piece.charAt(0)) + piece.substring(1));
        }
        transcript.setSelection(transcript.length());
        persist();
    }

    private void setMuted(boolean mute) {
        if (mute == muted) return;
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        for (int s : MUTED_STREAMS) {
            try {
                am.adjustStreamVolume(s, mute ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
            } catch (SecurityException ignored) {
                // z. B. bei "Bitte nicht stören" – dann eben mit Signalton
            }
        }
        muted = mute;
    }

    // ---------------------------------------------------------------- Speichern

    private void persist() {
        sermon.transcript = transcript.getText().toString();
        sermon.durationMs = currentDuration();
        if (!sermon.transcript.trim().isEmpty()) store.save(sermon);
    }

    private void finishAndSummarize() {
        stopRecording();
        persist();
        String text = sermon.transcript.trim();
        if (text.split("\\s+").length < 30) {
            new AlertDialog.Builder(this)
                    .setMessage(text.isEmpty()
                            ? "Es wurde noch nichts mitgeschrieben."
                            : "Der Text ist sehr kurz. Trotzdem zusammenfassen?")
                    .setPositiveButton(text.isEmpty() ? "OK" : "Ja", (d, w) -> {
                        if (!text.isEmpty()) openResult();
                    })
                    .setNegativeButton(text.isEmpty() ? null : "Abbrechen", null)
                    .show();
            return;
        }
        openResult();
    }

    private void openResult() {
        sermon.summaryJson = "";   // Transkript hat sich evtl. geändert → neu zusammenfassen
        store.save(sermon);
        startActivity(new Intent(this, SermonActivity.class).putExtra("id", sermon.id));
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        persist();
    }

    @Override
    protected void onDestroy() {
        if (recording) stopRecording();
        setMuted(false);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (recording) {
            new AlertDialog.Builder(this)
                    .setMessage("Aufnahme beenden? Der bisherige Text bleibt gespeichert.")
                    .setPositiveButton("Beenden", (d, w) -> {
                        stopRecording();
                        finish();
                    })
                    .setNegativeButton("Weiter aufnehmen", null)
                    .show();
        } else {
            super.onBackPressed();
        }
    }
}
