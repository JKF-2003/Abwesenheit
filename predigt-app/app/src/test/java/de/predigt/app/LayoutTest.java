package de.predigt.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** Schmales Handy (360 dp) mit großer Systemschrift: kein Knopf darf umbrechen oder abgeschnitten sein. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w360dp-h740dp-xxhdpi", fontScale = 1.3f)
public class LayoutTest {

    private void check(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView().findViewById(android.R.id.content);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2000);
        Bitmap b = Bitmap.createBitmap(1080, 2000, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        String dir = System.getProperty("shotDir");
        if (dir != null) {
            try (FileOutputStream f = new FileOutputStream(new File(dir, "layout-" + name + ".png"))) {
                b.compress(Bitmap.CompressFormat.PNG, 100, f);
            }
        }
        checkButtons(root, root, name);
    }

    private void checkButtons(View v, View root, String name) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof Button && v.getWidth() > 0) {
            Button btn = (Button) v;
            int[] p = new int[2], r = new int[2];
            btn.getLocationInWindow(p);
            root.getLocationInWindow(r);
            String label = name + ": " + btn.getText();
            assertTrue(label + " bricht um", btn.getLineCount() <= 1);
            assertTrue(label + " unten abgeschnitten", p[1] + btn.getHeight() <= r[1] + root.getHeight());
            if (btn.getLayout() != null) {
                assertEquals(label + " Text gekürzt", 0, btn.getLayout().getEllipsisCount(0));
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) checkButtons(g.getChildAt(i), root, name);
        }
    }

    @Test
    public void screens() throws Exception {
        Context ctx = ApplicationProvider.getApplicationContext();
        SermonStore store = new SermonStore(ctx);
        Sermon s = store.create();
        s.transcript = FreeModesTest.SAMPLE;
        s.summaryJson = SummaryJson.write(RenderTest.sample());
        store.save(s);

        check(Robolectric.buildActivity(MainActivity.class).setup().get(), "main");
        check(Robolectric.buildActivity(RecordActivity.class,
                new Intent(ctx, RecordActivity.class).putExtra("id", s.id)).setup().get(), "record");
        // vorhandener Foto-Text (ein neuer würde sofort die Kamera öffnen)
        Sermon photo = store.create();
        photo.source = Sermon.SOURCE_PHOTO;
        photo.transcript = "Selig sind die Barmherzigen.";
        store.save(photo);
        check(Robolectric.buildActivity(RecordActivity.class,
                new Intent(ctx, RecordActivity.class).putExtra("id", photo.id)).setup().get(), "photo");
        check(Robolectric.buildActivity(SermonActivity.class,
                new Intent(ctx, SermonActivity.class).putExtra("id", s.id)).setup().get(), "sermon");

        Sermon fresh = store.create();
        fresh.transcript = "Kurzer Text.";
        store.save(fresh);
        SermonActivity choose = Robolectric.buildActivity(SermonActivity.class,
                new Intent(ctx, SermonActivity.class).putExtra("id", fresh.id)).setup().get();
        check(choose, "choose");
        choose.findViewById(R.id.optChat).performClick();
        check(choose, "paste");
    }
}
