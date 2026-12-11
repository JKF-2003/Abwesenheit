package de.predigt.app;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import java.util.Locale;

/** Bedienleiste fürs Vorlesen (layout/reader_bar.xml), an eine Activity gebunden. */
final class ReaderBar implements ReadAloud.Listener {
    private final ReadAloud reader;
    private final View bar;
    private final TextView status;
    private final Button play, rate;

    ReaderBar(Activity a) {
        reader = ReadAloud.get(a);
        bar = a.findViewById(R.id.readerBar);
        status = a.findViewById(R.id.readerStatus);
        play = a.findViewById(R.id.readerPlay);
        rate = a.findViewById(R.id.readerRate);
        play.setOnClickListener(v -> reader.toggle());
        a.findViewById(R.id.readerPrev).setOnClickListener(v -> reader.skip(-1));
        a.findViewById(R.id.readerNext).setOnClickListener(v -> reader.skip(1));
        rate.setOnClickListener(v -> reader.nextRate());
        a.findViewById(R.id.readerClose).setOnClickListener(v -> reader.stop());
        reader.setListener(this);
        onReaderChanged();
    }

    void read(String title, String text) {
        reader.start(title, text);
    }

    /** In onDestroy aufrufen; beim endgültigen Schließen der Seite wird das Vorlesen beendet. */
    void release(boolean finishing) {
        reader.clearListener(this);
        if (finishing) reader.stop();
    }

    @Override
    public void onReaderChanged() {
        if (!reader.active() && reader.error() == null) {
            bar.setVisibility(View.GONE);
            return;
        }
        bar.setVisibility(View.VISIBLE);
        if (reader.error() != null) {
            status.setText(reader.error());
        } else {
            status.setText("🔊 " + reader.title() + " · " + (reader.index() + 1) + "/" + reader.total());
        }
        play.setText(reader.speaking() ? "⏸" : "▶");
        float r = reader.rate();
        rate.setText((r == (int) r ? String.valueOf((int) r) : String.format(Locale.GERMAN, "%.2g", r)) + "×");
    }
}
