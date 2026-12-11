package de.predigt.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.fakes.RoboMenuItem;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class FlowTest {

    private Sermon newSermon() {
        Context ctx = ApplicationProvider.getApplicationContext();
        SermonStore store = new SermonStore(ctx);
        Sermon s = store.create();
        s.transcript = FreeModesTest.SAMPLE;
        store.save(s);
        return s;
    }

    private SermonActivity open(Sermon s) {
        Intent i = new Intent(ApplicationProvider.getApplicationContext(), SermonActivity.class).putExtra("id", s.id);
        return Robolectric.buildActivity(SermonActivity.class, i).setup().get();
    }

    @Test
    public void offlineThenEditAndSave() {
        Sermon s = newSermon();
        SermonActivity a = open(s);
        assertEquals(View.VISIBLE, a.findViewById(R.id.chooseBox).getVisibility());

        a.findViewById(R.id.optOffline).performClick();
        Intent next = shadowOf(a).getNextStartedActivity();
        assertEquals(EditSummaryActivity.class.getName(), next.getComponent().getClassName());
        assertEquals(View.VISIBLE, a.findViewById(R.id.scroll).getVisibility());

        ActivityController<EditSummaryActivity> ec = Robolectric.buildActivity(EditSummaryActivity.class, next).setup();
        ec.get().onOptionsItemSelected(new RoboMenuItem(1));
        assertTrue(ec.get().isFinishing());

        Summary saved = new SermonStore(a).load(s.id).summary();
        assertNotNull(saved);
        assertEquals(3, saved.bibelstellen.size());
    }

    @Test
    public void pasteAnswerFromClaudeApp() {
        Sermon s = newSermon();
        SermonActivity a = open(s);
        a.findViewById(R.id.optChat).performClick();
        assertEquals(View.VISIBLE, a.findViewById(R.id.pasteBox).getVisibility());

        a.findViewById(R.id.btnOpenChat).performClick();
        ClipboardManager cm = a.getSystemService(ClipboardManager.class);
        assertTrue(cm.getPrimaryClip().getItemAt(0).getText().toString().contains("<transkript>"));
        assertNotNull(shadowOf(a).getNextStartedActivity());   // Claude-App bzw. claude.ai

        cm.setPrimaryClip(ClipData.newPlainText("a", "```json\n{\"titel\":\"Der gute Hirte\",\"kernaussage\":\"Gott sucht.\","
                + "\"hauptpunkte\":[{\"titel\":\"Eins\",\"text\":\"Zwei.\"}]}\n```"));
        a.findViewById(R.id.btnPaste).performClick();
        assertEquals(View.VISIBLE, a.findViewById(R.id.scroll).getVisibility());
        assertEquals("Der gute Hirte", new SermonStore(a).load(s.id).summary().titel);
    }
}
