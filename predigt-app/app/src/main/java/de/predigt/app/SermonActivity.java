package de.predigt.app;

import android.app.Activity;
import android.app.AlertDialog;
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
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Zeigt Zusammenfassung und Grafik einer Predigt; erstellt die Zusammenfassung bei Bedarf. */
public class SermonActivity extends Activity {

    private static final ExecutorService BG = Executors.newSingleThreadExecutor();

    private SermonStore store;
    private Sermon sermon;
    private Summary summary;
    private Bitmap graphic;
    private boolean showGraphic = true;
    private boolean destroyed;

    private View scroll, progressBox, actions, tabs, progress, btnRetry;
    private TextView progressText, text;
    private ImageView image;
    private Button tabGraphic, tabText;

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
        text = findViewById(R.id.text);
        image = findViewById(R.id.image);
        tabGraphic = findViewById(R.id.tabGraphic);
        tabText = findViewById(R.id.tabText);

        tabGraphic.setOnClickListener(v -> setTab(true));
        tabText.setOnClickListener(v -> setTab(false));
        btnRetry.setOnClickListener(v -> summarize());
        findViewById(R.id.btnShare).setOnClickListener(v -> share());
        findViewById(R.id.btnSave).setOnClickListener(v -> saveToGallery());

        summary = sermon.summary();
        if (summary == null) summarize();
        else showSummary();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        super.onDestroy();
    }

    // ---------------------------------------------------------------- Zusammenfassen

    private void summarize() {
        String key = new Prefs(this).apiKey();
        if (key.isEmpty()) {
            showError("Bitte zuerst deinen Claude-API-Schlüssel eintragen.");
            SettingsDialog.show(this, () -> {
                if (!new Prefs(this).apiKey().isEmpty()) summarize();
            });
            return;
        }
        setTitle("Wird zusammengefasst …");
        scroll.setVisibility(View.GONE);
        actions.setVisibility(View.GONE);
        tabs.setVisibility(View.GONE);
        progressBox.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        btnRetry.setVisibility(View.GONE);
        progressText.setText("Claude fasst die Predigt zusammen …\nDas dauert meist unter einer Minute.");

        String transcript = sermon.transcript;
        BG.execute(() -> {
            try {
                Summary result = new Summarizer(key).summarize(transcript);
                runOnUiThread(() -> {
                    if (destroyed) return;
                    summary = result;
                    sermon.summaryJson = SummaryJson.write(result);
                    store.save(sermon);
                    showSummary();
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
        scroll.setVisibility(View.GONE);
        actions.setVisibility(View.GONE);
        tabs.setVisibility(View.GONE);
        progressBox.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        progressText.setText(msg);
        btnRetry.setVisibility(View.VISIBLE);
    }

    private void showSummary() {
        setTitle(sermon.displayTitle());
        progressBox.setVisibility(View.GONE);
        scroll.setVisibility(View.VISIBLE);
        actions.setVisibility(View.VISIBLE);
        tabs.setVisibility(View.VISIBLE);
        text.setText(SummaryJson.toPlainText(summary, sermon.createdAt));
        graphic = new GraphicRenderer(summary, sermon.createdAt).render();
        image.setImageBitmap(graphic);
        setTab(showGraphic);
        invalidateOptionsMenu();
    }

    private void setTab(boolean g) {
        showGraphic = g;
        image.setVisibility(g ? View.VISIBLE : View.GONE);
        text.setVisibility(g ? View.GONE : View.VISIBLE);
        tabGraphic.setBackgroundResource(g ? R.drawable.btn_primary : R.drawable.btn_outline);
        tabGraphic.setTextColor(g ? 0xFFFFFFFF : getColor(R.color.primary));
        tabText.setBackgroundResource(g ? R.drawable.btn_outline : R.drawable.btn_primary);
        tabText.setTextColor(g ? getColor(R.color.primary) : 0xFFFFFFFF);
        ((Button) findViewById(R.id.btnSave)).setText(g ? "In Galerie speichern" : "Text kopieren");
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
            android.content.ClipboardManager cm = getSystemService(android.content.ClipboardManager.class);
            cm.setPrimaryClip(android.content.ClipData.newPlainText(summary.titel, text.getText()));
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

    // ---------------------------------------------------------------- Menü

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "Transkript ansehen / bearbeiten");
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
                summarize();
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
