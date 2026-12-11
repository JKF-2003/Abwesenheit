package de.predigt.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Formular, um eine Zusammenfassung vor der Grafik zu korrigieren oder selbst zu schreiben. */
public class EditSummaryActivity extends Activity {

    private SermonStore store;
    private Sermon sermon;
    private float dp;

    private EditText titel, prediger, bibel, kern, zusammenfassung, anwendung, zitat;
    private LinearLayout pointsBox;
    private final List<EditText[]> points = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new SermonStore(this);
        sermon = store.load(getIntent().getStringExtra("id"));
        if (sermon == null) {
            finish();
            return;
        }
        Summary s = sermon.summary();
        if (s == null) s = new Summary();
        dp = getResources().getDisplayMetrics().density;
        setTitle("Zusammenfassung bearbeiten");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = px(16);
        root.setPadding(pad, pad, pad, px(32));

        if (getIntent().getBooleanExtra("hint", false)) {
            TextView hint = new TextView(this);
            hint.setText("Das ist ein automatischer Entwurf. Passe Titel, Kernaussage und Punkte an – "
                    + "danach tippe oben auf „Fertig“.");
            hint.setBackgroundResource(R.drawable.card);
            hint.setPadding(pad, pad, pad, pad);
            hint.setTextColor(getColor(R.color.primary));
            root.addView(hint);
        }

        titel = field(root, "Titel", s.titel, false);
        prediger = field(root, "Prediger (optional)", s.prediger, false);
        bibel = field(root, "Bibelstellen (eine pro Zeile)", String.join("\n", s.bibelstellen), true);
        kern = field(root, "Kernaussage", s.kernaussage, true);

        label(root, "Hauptpunkte");
        pointsBox = new LinearLayout(this);
        pointsBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(pointsBox);
        for (Summary.Punkt p : s.hauptpunkte) addPoint(p.titel, p.text);
        if (s.hauptpunkte.isEmpty()) addPoint("", "");
        Button add = new Button(this);
        add.setText("+ Punkt hinzufügen");
        add.setAllCaps(false);
        add.setBackgroundResource(R.drawable.btn_outline);
        add.setTextColor(getColor(R.color.primary));
        add.setOnClickListener(v -> addPoint("", ""));
        root.addView(add, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(46)));

        zusammenfassung = field(root, "Zusammenfassung", s.zusammenfassung, true);
        anwendung = field(root, "Für meinen Alltag (eine Anregung pro Zeile)", String.join("\n", s.anwendung), true);
        zitat = field(root, "Zitat (optional)", s.zitat, true);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    private int px(int v) {
        return (int) (v * dp);
    }

    private void label(LinearLayout root, String text) {
        TextView l = new TextView(this);
        l.setText(text);
        l.setTypeface(Typeface.DEFAULT_BOLD);
        l.setTextColor(getColor(R.color.muted));
        l.setPadding(px(4), px(18), 0, px(6));
        root.addView(l);
    }

    private EditText field(LinearLayout root, String label, String value, boolean multi) {
        label(root, label);
        EditText e = edit(value, multi);
        root.addView(e);
        return e;
    }

    private EditText edit(String value, boolean multi) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setBackgroundResource(R.drawable.card);
        e.setPadding(px(12), px(10), px(12), px(10));
        e.setTextColor(getColor(R.color.text));
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | (multi ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        e.setGravity(Gravity.TOP | Gravity.START);
        return e;
    }

    private void addPoint(String t, String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, 0, 0, px(14));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        EditText et = edit(t, false);
        et.setHint("Überschrift");
        et.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(et, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button del = new Button(this);
        del.setText("✕");
        del.setBackground(null);
        del.setTextColor(getColor(R.color.muted));
        head.addView(del, new LinearLayout.LayoutParams(px(48), px(48)));
        row.addView(head);

        EditText ex = edit(text, true);
        ex.setHint("Erklärung");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(6);
        row.addView(ex, lp);

        EditText[] pair = {et, ex};
        points.add(pair);
        del.setOnClickListener(v -> {
            points.remove(pair);
            pointsBox.removeView(row);
        });
        pointsBox.addView(row);
    }

    private static List<String> lines(EditText e) {
        List<String> out = new ArrayList<>();
        for (String l : e.getText().toString().split("\n")) {
            l = l.replaceFirst("^\\s*[•\\-*]\\s*", "").trim();
            if (!l.isEmpty()) out.add(l);
        }
        return out;
    }

    private void save() {
        Summary s = new Summary();
        s.titel = titel.getText().toString().trim();
        s.prediger = prediger.getText().toString().trim();
        s.bibelstellen = lines(bibel);
        s.kernaussage = kern.getText().toString().trim();
        for (EditText[] p : points) {
            Summary.Punkt pt = new Summary.Punkt();
            pt.titel = p[0].getText().toString().trim();
            pt.text = p[1].getText().toString().trim();
            if (!pt.titel.isEmpty() || !pt.text.isEmpty()) s.hauptpunkte.add(pt);
        }
        s.zusammenfassung = zusammenfassung.getText().toString().trim();
        s.anwendung = lines(anwendung);
        s.zitat = zitat.getText().toString().trim();
        sermon.summaryJson = SummaryJson.write(s);
        store.save(sermon);
        setResult(RESULT_OK);
        finish();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "Fertig").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1) {
            save();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onBackPressed() {
        new AlertDialog.Builder(this)
                .setMessage("Änderungen speichern?")
                .setPositiveButton("Speichern", (d, w) -> save())
                .setNegativeButton("Verwerfen", (d, w) -> finish())
                .setNeutralButton("Abbrechen", null)
                .show();
    }

}
