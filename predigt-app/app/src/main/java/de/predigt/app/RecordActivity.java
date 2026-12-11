package de.predigt.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Nimmt die Predigt auf, indem die Android-Spracherkennung fortlaufend neu gestartet wird.
 * Jedes erkannte Stück wird an das Transkript angehängt und sofort gespeichert.
 */
public class RecordActivity extends Activity implements RecognitionListener {

    private static final int REQ_MIC = 1, REQ_CAMERA = 2, REQ_GALLERY = 3;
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
    private ReaderBar readerBar;
    private TextRecognizer ocr;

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
        boolean isNew = sermon == null;
        if (isNew) {
            sermon = store.create();
            if (getIntent().getBooleanExtra("photo", false)) sermon.source = Sermon.SOURCE_PHOTO;
        }
        setTitle(isNew && sermon.isPhoto() ? "Text fotografieren" : sermon.displayTitle());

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
        findViewById(R.id.btnPhoto).setOnClickListener(v -> takePhoto());
        findViewById(R.id.btnGallery).setOnClickListener(v -> pickImages());
        readerBar = new ReaderBar(this);

        if (sermon.isPhoto()) {
            findViewById(R.id.recRow).setVisibility(View.GONE);
            partial.setVisibility(View.GONE);
            ((android.widget.Button) findViewById(R.id.btnPhoto)).setText("📷  Seite hinzufügen");
            transcript.setHint("Hier erscheint der erkannte Text. Du kannst ihn bearbeiten, weitere Seiten "
                    + "fotografieren oder ihn dir vorlesen lassen (⋮ oben rechts).");
            if (isNew && savedInstanceState == null) takePhoto();
        }

        if (!sermon.isPhoto() && !SpeechRecognizer.isRecognitionAvailable(this)) {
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
        ReadAloud.get(this).pause();   // sonst schreibt das Mikrofon die eigene Vorlesestimme mit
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

    // ---------------------------------------------------------------- Fotos → Text

    private void takePhoto() {
        stopRecording();
        try {
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                    .putExtra(MediaStore.EXTRA_OUTPUT, photoUri())
                    .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, REQ_CAMERA);
        } catch (Exception e) {
            Toast.makeText(this, "Keine Kamera-App gefunden – nimm „Aus Galerie“.", Toast.LENGTH_LONG).show();
        }
    }

    private Uri photoUri() {
        File dir = new File(getCacheDir(), "shared");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return FileProvider.getUriForFile(this, getPackageName() + ".files", new File(dir, "seite.jpg"));
    }

    private void pickImages() {
        stopRecording();
        Intent i = new Intent(Intent.ACTION_GET_CONTENT)
                .setType("image/*")
                .addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(Intent.createChooser(i, "Bilder mit Text auswählen"), REQ_GALLERY);
        } catch (Exception e) {
            Toast.makeText(this, "Keine Galerie-App gefunden.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) return;
        List<Uri> uris = new ArrayList<>();
        if (requestCode == REQ_CAMERA) {
            uris.add(photoUri());
        } else if (requestCode == REQ_GALLERY && data != null) {
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
        }
        recognize(uris, 0);
    }

    /** Erkennt den Text der Bilder nacheinander (Reihenfolge = Seitenreihenfolge). */
    private void recognize(List<Uri> uris, int i) {
        if (i >= uris.size()) {
            status.setText(uris.size() > 1 ? uris.size() + " Seiten erkannt" : "Seite erkannt – weitere hinzufügen oder zusammenfassen");
            return;
        }
        if (ocr == null) ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        status.setText("Text wird erkannt … " + (uris.size() > 1 ? "(" + (i + 1) + "/" + uris.size() + ")" : ""));
        InputImage img;
        try {
            img = InputImage.fromFilePath(this, uris.get(i));
        } catch (Exception e) {
            Toast.makeText(this, "Bild konnte nicht geöffnet werden.", Toast.LENGTH_LONG).show();
            recognize(uris, i + 1);
            return;
        }
        ocr.process(img)
                .addOnSuccessListener(result -> {
                    if (isDestroyed()) return;
                    String t = OcrText.join(blocks(result));
                    if (t.isEmpty()) {
                        Toast.makeText(this, "Auf dem Bild wurde kein Text gefunden. Tipp: nah ran, gerade halten, gutes Licht.",
                                Toast.LENGTH_LONG).show();
                    } else {
                        appendParagraph(t);
                    }
                    recognize(uris, i + 1);
                })
                .addOnFailureListener(e -> {
                    if (isDestroyed()) return;
                    String msg = String.valueOf(e.getMessage());
                    Toast.makeText(this, msg.toLowerCase().contains("download")
                            ? "Die Texterkennung wird gerade noch geladen (Google-Play-Dienste, Internet nötig). "
                              + "Bitte in einer Minute nochmal versuchen."
                            : "Texterkennung fehlgeschlagen: " + msg, Toast.LENGTH_LONG).show();
                    recognize(uris, i + 1);
                });
    }

    private static List<List<String>> blocks(Text result) {
        List<List<String>> out = new ArrayList<>();
        for (Text.TextBlock b : result.getTextBlocks()) {
            List<String> lines = new ArrayList<>();
            for (Text.Line l : b.getLines()) lines.add(l.getText());
            out.add(lines);
        }
        return out;
    }

    private void appendParagraph(String t) {
        String cur = transcript.getText().toString().trim();
        transcript.setText(cur.isEmpty() ? t : cur + "\n\n" + t);
        transcript.setSelection(transcript.length());
        persist();
    }

    // ---------------------------------------------------------------- Vorlesen

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "🔊 Vorlesen").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1) {
            stopRecording();
            String t = transcript.getText().toString().trim();
            if (t.isEmpty()) Toast.makeText(this, "Noch kein Text zum Vorlesen.", Toast.LENGTH_SHORT).show();
            else readerBar.read(sermon.isPhoto() ? "Text" : "Mitschrift", t);
            return true;
        }
        return super.onOptionsItemSelected(item);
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
        if (readerBar != null) readerBar.release(isFinishing());
        if (ocr != null) ocr.close();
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
