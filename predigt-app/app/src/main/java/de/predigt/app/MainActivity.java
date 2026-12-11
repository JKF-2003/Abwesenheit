package de.predigt.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private SermonStore store;
    private final List<Sermon> sermons = new ArrayList<>();
    private ArrayAdapter<Sermon> adapter;
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new SermonStore(this);

        empty = findViewById(R.id.empty);
        ListView list = findViewById(R.id.list);
        adapter = new ArrayAdapter<Sermon>(this, 0, sermons) {
            @Override
            public View getView(int pos, View v, ViewGroup parent) {
                if (v == null) v = LayoutInflater.from(getContext()).inflate(R.layout.item_sermon, parent, false);
                Sermon s = getItem(pos);
                ((TextView) v.findViewById(R.id.title)).setText(s.displayTitle());
                String sub = (s.isPhoto() ? "📷 " : "🎙 ") + Format.shortDate(s.createdAt);
                if (s.durationMs > 0) sub += " · " + Format.duration(s.durationMs);
                if (s.summaryJson.isEmpty()) sub += " · noch nicht zusammengefasst";
                ((TextView) v.findViewById(R.id.sub)).setText(sub);
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> open(sermons.get(pos)));
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            askDelete(sermons.get(pos));
            return true;
        });

        findViewById(R.id.btnNew).setOnClickListener(v ->
                startActivity(new Intent(this, RecordActivity.class)));
        findViewById(R.id.btnPhotoNew).setOnClickListener(v ->
                startActivity(new Intent(this, RecordActivity.class).putExtra("photo", true)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        sermons.clear();
        sermons.addAll(store.all());
        adapter.notifyDataSetChanged();
        empty.setVisibility(sermons.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void open(Sermon s) {
        Class<?> target = s.summaryJson.isEmpty() ? RecordActivity.class : SermonActivity.class;
        startActivity(new Intent(this, target).putExtra("id", s.id));
    }

    private void askDelete(Sermon s) {
        new AlertDialog.Builder(this)
                .setTitle("Löschen?")
                .setMessage("„" + s.displayTitle() + "“ wird mit Transkript und Zusammenfassung gelöscht.")
                .setPositiveButton("Löschen", (d, w) -> {
                    store.delete(s.id);
                    onResume();
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "Einstellungen");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1) {
            showSettings();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    void showSettings() {
        SettingsDialog.show(this, null);
    }
}
