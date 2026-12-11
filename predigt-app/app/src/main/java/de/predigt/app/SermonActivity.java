package de.predigt.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Zeigt Zusammenfassung und Grafik einer Predigt. Fehlt die Zusammenfassung, wählt man,
 * wie sie entstehen soll: Claude-App (kostenlos, kopieren/einfügen), offline, API-Schlüssel oder selbst.
 */
public class SermonActivity extends Activity {

    private static final ExecutorService BG = Executors.newSingleThreadExecutor();
    private static final String CLAUDE_APP = "com.anthropic.claude";
    private static final int MODE_CHOOSE = 0, MODE_PASTE = 1, MODE_SHOW = 2;

    private SermonStore store;
    private Sermon sermon;
    private Summary summary;
    private Bitmap graphic;
    private boolean showGraphic = true;
    private boolean destroyed;
    private int mode = MODE_CHOOSE;

    private View scroll, progressBox, actions, tabs, progress, btnRetry, chooseBox, pasteBox;
    private TextView progressText, text;
    private EditText answer;
    private ImageView image;
    private Button tabGraphic, tabText;
    private ReaderBar readerBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sermon);
        store = new SermonStore(this);
        sermon = store.load(getIntent().getStringExtra("id"));
        if (sermon == null) {
            finish();
            return;
        }

        scroll = findViewById(R.id.scroll);
        progressBox = findViewById(R.id.progressBox);
        progress = findViewById(R.id.progress);
        progressText = findViewById(R.id.progressText);
        btnRetry = findViewById(R.id.btnRetry);
        actions = findViewById(R.id.actions);
        tabs = findViewById(R.id.tabs);
        chooseBox = findViewById(R.id.chooseBox);
        pasteBox = findViewById(R.id.pasteBox);
        answer = findViewById(R.id.answer);
        text = findViewById(R.id.text);
        image = findViewById(R.id.image);
        tabGraphic = findViewById(R.id.tabGraphic);
        tabText = findViewById(R.id.tabText);

        readerBar = new ReaderBar(this);
        tabGraphic.setOnClickListener(v -> setTab(true));
        tabText.setOnClickListener(v -> setTab(false));
        btnRetry.setOnClickListener(v -> show(MODE_CHOOSE));
        findViewById(R.id.btnShare).setOnClickListener(v -> share());
        findViewById(R.id.btnSave).setOnClickListener(v -> saveToGallery());
        findViewById(R.id.btnEdit).setOnClickListener(v -> openEditor(false));

        findViewById(R.id.optChat).setOnClickListener(v -> show(MODE_PASTE));
        findViewById(R.id.optOffline).setOnClickListener(v -> summarizeOffline());
        findViewById(R.id.optApi).setOnClickListener(v -> summarizeWithApi());
        findViewById(R.id.optManual).setOnClickListener(v -> {
            if (sermon.summary() == null) {
                Summary empty = new Summary();
                empty.titel = "";
                sermon.summaryJson = SummaryJson.write(empty);
                store.save(sermon);
            }
            openEditor(false);
        });
        findViewById(R.id.btnOpenChat).setOnClickListener(v -> openChat());
        findViewById(R.id.btnPaste).setOnClickListener(v -> pasteFromClipboard());
        findViewById(R.id.btnUseAnswer).setOnClickListener(v -> useAnswer(answer.getText().toString()));

        summary = sermon.summary();
        int saved = savedInstanceState != null ? savedInstanceState.getInt("mode", -1) : -1;
        if (saved == MODE_PASTE) show(MODE_PASTE);
        else show(summary == null ? MODE_CHOOSE : MODE_SHOW);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("mode", mode);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Nach dem Bearbeiten-Formular neu laden
        Sermon fresh = store.load(sermon.id);
        if (fresh != null && !fresh.summaryJson.equals(sermon.summaryJson)) {
            sermon = fresh;
            summary = sermon.summary();
            if (summary != null) show(MODE_SHOW);
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (readerBar != null) readerBar.release(isFinishing());
        super.onDestroy();
    }

    private void show(int m) {
        mode = m;
        progressBox.setVisibility(View.GONE);
        chooseBox.setVisibility(m == MODE_CHOOSE ? View.VISIBLE : View.GONE);
        pasteBox.setVisibility(m == MODE_PASTE ? View.VISIBLE : View.GONE);
        boolean sh = m == MODE_SHOW && summary != null;
        scroll.setVisibility(sh ? View.VISIBLE : View.GONE);
        actions.setVisibility(sh ? View.VISIBLE : View.GONE);
        tabs.setVisibility(sh ? View.VISIBLE : View.GONE);
        if (m == MODE_PASTE) setTitle("Mit Claude-App zusammenfassen");
        else if (m == MODE_CHOOSE) setTitle("Zusammenfassen");
        if (sh) showSummary();
    }

    // ---------------------------------------------------------------- Kostenlos: Claude-App

    private void openChat() {
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        cm.setPrimaryClip(ClipData.newPlainText("Predigt", ChatPrompt.build(sermon.transcript, sermon.isPhoto())));
        Toast.makeText(this, "Text kopiert – in Claude einfügen und absenden", Toast.LENGTH_LONG).show();
        Intent app = getPackageManager().getLaunchIntentForPackage(CLAUDE_APP);
        if (app == null) app = new Intent(Intent.ACTION_VIEW, Uri.parse("https://claude.ai/new"));
        try {
            startActivity(app);
        } catch (Exception e) {
            Toast.makeText(this, "Bitte claude.ai im Browser öffnen und dort einfügen.", Toast.LENGTH_LONG).show();
        }
    }

    private void pasteFromClipboard() {
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        ClipData clip = cm.getPrimaryClip();
        CharSequence t = clip != null && clip.getItemCount() > 0 ? clip.getItemAt(0).coerceToText(this) : null;
        if (t == null || t.length() == 0) {
            Toast.makeText(this, "Die Zwischenablage ist leer – erst Claudes Antwort kopieren.", Toast.LENGTH_LONG).show();
            return;
        }
        answer.setText(t);
        useAnswer(t.toString());
    }

    private void useAnswer(String a) {
        if (a.contains("<transkript>")) {
            showMessage("In der Zwischenablage ist noch der Predigttext, nicht Claudes Antwort. "
                    + "Bitte in Claude unter der Antwort auf „Kopieren“ tippen.");
            return;
        }
        Summary s = ChatPrompt.parse(a);
        if (s == null || (s.titel.isEmpty() && s.hauptpunkte.isEmpty() && s.kernaussage.isEmpty())) {
            showMessage("Die Antwort konnte nicht gelesen werden. Wichtig ist der Block, der mit { beginnt "
                    + "und mit } endet. Tipp: In Claude das Kopieren-Symbol unter der Antwort benutzen.");
            return;
        }
        setSummary(s);
        answer.setText("");
        show(MODE_SHOW);
    }

    private void showMessage(String msg) {
        new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK", null).show();
    }

    // ---------------------------------------------------------------- Kostenlos: offline

    private void summarizeOffline() {
        Summary s = OfflineSummarizer.summarize(sermon.transcript);
        setSummary(s);
        show(MODE_SHOW);
        openEditor(true);
    }

    private void openEditor(boolean hint) {
        startActivity(new Intent(this, EditSummaryActivity.class)
                .putExtra("id", sermon.id).putExtra("hint", hint));
    }

    private void setSummary(Summary s) {
        summary = s;
        sermon.summaryJson = SummaryJson.write(s);
        store.save(sermon);
    }

    // ---------------------------------------------------------------- API-Schlüssel

    private void summarizeWithApi() {
        String key = new Prefs(this).apiKey();
        if (key.isEmpty()) {
            SettingsDialog.show(this, () -> {
                if (!new Prefs(this).apiKey().isEmpty()) summarizeWithApi();
            });
            return;
        }
        setTitle("Wird zusammengefasst …");
        chooseBox.setVisibility(View.GONE);
        pasteBox.setVisibility(View.GONE);
        scroll.setVisibility(View.GONE);
        actions.setVisibility(View.GONE);
        tabs.setVisibility(View.GONE);
        progressBox.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        btnRetry.setVisibility(View.GONE);
        progressText.setText("Claude fasst die Predigt zusammen …\nDas dauert meist unter einer Minute.");

        String transcript = sermon.transcript;
        boolean photo = sermon.isPhoto();
        BG.execute(() -> {
            try {
                Summary result = new Summarizer(key).summarize(transcript, photo);
                runOnUiThread(() -> {
                    if (destroyed) return;
                    setSummary(ChatPrompt.normalize(result));
                    show(MODE_SHOW);
                });
            } catch (Summarizer.SummarizeException e) {
                runOnUiThread(() -> { if (!destroyed) showError(e.getMessage()); });
            } catch (Exception e) {
                runOnUiThread(() -> { if (!destroyed) showError("Unerwarteter Fehler: " + e); });
            }
        });
    }

    private void showError(String msg) {
        setTitle(sermon.displayTitle());
        progressBox.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        progressText.setText(msg + "\n\nDu kannst auch eine kostenlose Variante wählen.");
        btnRetry.setVisibility(View.VISIBLE);
    }

    private void showSummary() {
        setTitle(sermon.displayTitle());
        text.setText(SummaryJson.toPlainText(summary, sermon.createdAt));
        graphic = new GraphicRenderer(summary, sermon.createdAt, sermon.isPhoto() ? "NOTIZEN" : "PREDIGT-NOTIZEN").render();
        image.setImageBitmap(graphic);
        setTab(showGraphic);
    }

    private void setTab(boolean g) {
        showGraphic = g;
        image.setVisibility(g ? View.VISIBLE : View.GONE);
        text.setVisibility(g ? View.GONE : View.VISIBLE);
        tabGraphic.setBackgroundResource(g ? R.drawable.btn_primary : R.drawable.btn_outline);
        tabGraphic.setTextColor(g ? 0xFFFFFFFF : getColor(R.color.primary));
        tabText.setBackgroundResource(g ? R.drawable.btn_outline : R.drawable.btn_primary);
        tabText.setTextColor(g ? getColor(R.color.primary) : 0xFFFFFFFF);
        ((Button) findViewById(R.id.btnSave)).setText(g ? "Speichern" : "Kopieren");
    }

    // ---------------------------------------------------------------- Teilen / Speichern

    private String fileName() {
        String t = summary.titel.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        if (t.isEmpty()) t = "Predigt";
        return t.replace(' ', '_') + "_" + new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT)
                .format(new java.util.Date(sermon.createdAt));
    }

    private void share() {
        if (summary == null) return;
        Intent send = new Intent(Intent.ACTION_SEND);
        if (showGraphic) {
            try {
                File dir = new File(getCacheDir(), "shared");
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
                File f = new File(dir, fileName() + ".png");
                try (FileOutputStream out = new FileOutputStream(f)) {
                    graphic.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", f);
                send.setType("image/png");
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception e) {
                Toast.makeText(this, "Bild konnte nicht erstellt werden.", Toast.LENGTH_LONG).show();
                return;
            }
        } else {
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, summary.titel);
            send.putExtra(Intent.EXTRA_TEXT, text.getText().toString());
        }
        startActivity(Intent.createChooser(send, "Teilen"));
    }

    private void saveToGallery() {
        if (summary == null) return;
        if (!showGraphic) {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText(summary.titel, text.getText()));
            Toast.makeText(this, "Text kopiert", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "Auf diesem Android bitte „Teilen“ benutzen, um das Bild zu speichern.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, fileName() + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Predigten");
        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) {
            Toast.makeText(this, "Speichern nicht möglich.", Toast.LENGTH_LONG).show();
            return;
        }
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            graphic.compress(Bitmap.CompressFormat.PNG, 100, out);
            Toast.makeText(this, "In Galerie gespeichert (Bilder/Predigten)", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Speichern fehlgeschlagen.", Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- Vorlesen

    private void askWhatToRead() {
        String full = sermon.isPhoto() ? "Ganzen Text" : "Ganze Mitschrift";
        if (summary == null) {
            readerBar.read(full, sermon.transcript);
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Was soll vorgelesen werden?")
                .setItems(new String[]{"Zusammenfassung", full}, (d, which) -> {
                    if (which == 0) readerBar.read("Zusammenfassung", SummaryJson.toSpeech(summary));
                    else readerBar.read(full, sermon.transcript);
                })
                .show();
    }

    // ---------------------------------------------------------------- Menü

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 5, 0, "🔊 Vorlesen").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        menu.add(0, 1, 0, sermon.isPhoto() ? "Text ansehen / Seiten hinzufügen" : "Transkript ansehen / bearbeiten");
        menu.add(0, 4, 0, "Bearbeiten");
        menu.add(0, 2, 0, "Neu zusammenfassen");
        menu.add(0, 3, 0, "Löschen");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case 1:
                startActivity(new Intent(this, RecordActivity.class).putExtra("id", sermon.id));
                finish();
                return true;
            case 2:
                show(MODE_CHOOSE);
                return true;
            case 4:
                if (summary != null) openEditor(false);
                return true;
            case 5:
                askWhatToRead();
                return true;
            case 3:
                new AlertDialog.Builder(this)
                        .setMessage("Diese Predigt löschen?")
                        .setPositiveButton("Löschen", (d, w) -> {
                            store.delete(sermon.id);
                            finish();
                        })
                        .setNegativeButton("Abbrechen", null)
                        .show();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }
}
