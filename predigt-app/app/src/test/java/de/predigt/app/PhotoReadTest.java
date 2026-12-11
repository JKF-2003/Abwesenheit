package de.predigt.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowTextToSpeech;

import java.util.Arrays;
import java.util.List;

import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class PhotoReadTest {

    @Test
    public void ocrJoinsLinesAndHyphenation() {
        String t = OcrText.join(Arrays.asList(
                Arrays.asList("Selig sind die Barm-", "herzigen, denn sie werden", "Barmherzigkeit erlangen."),
                Arrays.asList("Matthäus 5,7"),
                List.of("  ")));
        assertEquals("Selig sind die Barmherzigen, denn sie werden Barmherzigkeit erlangen.\n\nMatthäus 5,7", t);
        // Bindestrich vor Großbuchstaben bleibt ("Alt- und Neues")
        assertEquals("Alt- Neues", OcrText.join(List.of(Arrays.asList("Alt-", "Neues"))));
    }

    @Test
    public void splitsTextForReading() {
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 200; i++) longText.append("wort ").append(i).append(' ');
        List<String> chunks = ReadAloud.split("Erster Satz. Zweiter Satz!\n\nNeuer Absatz.\n\n" + longText);
        assertEquals("Erster Satz. Zweiter Satz!", chunks.get(0));
        assertEquals("Neuer Absatz.", chunks.get(1));
        assertTrue(chunks.size() > 3);
        for (String c : chunks) assertTrue(c.length() <= 350);
        assertTrue(ReadAloud.split("   ").isEmpty());
    }

    @Test
    public void speechTextAndPhotoPrompt() {
        String sp = SummaryJson.toSpeech(RenderTest.sample());
        assertTrue(sp.contains("Lukas 15, Vers 1-7"));
        assertTrue(sp.contains("Erstens: Gott zählt anders."));
        assertFalse(sp.contains("📖"));
        assertTrue(ChatPrompt.build("x", true).contains("von Fotos abgeschrieben"));
        assertFalse(ChatPrompt.build("x", false).contains("von Fotos abgeschrieben"));
    }

    @Test
    public void photoModeOpensCamera() {
        Intent i = new Intent(ApplicationProvider.getApplicationContext(), RecordActivity.class).putExtra("photo", true);
        RecordActivity a = Robolectric.buildActivity(RecordActivity.class, i).setup().get();
        assertEquals(View.GONE, a.findViewById(R.id.recRow).getVisibility());
        Intent cam = shadowOf(a).getNextStartedActivity();
        assertNotNull(cam);
        assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, cam.getAction());
        assertNotNull(cam.getParcelableExtra(MediaStore.EXTRA_OUTPUT));
    }

    @Test
    public void readsFullTextAloud() {
        Context ctx = ApplicationProvider.getApplicationContext();
        SermonStore store = new SermonStore(ctx);
        Sermon s = store.create();
        s.source = Sermon.SOURCE_PHOTO;
        s.transcript = "Der Herr ist mein Hirte. Mir wird nichts mangeln.";
        store.save(s);
        assertTrue(store.load(s.id).isPhoto());

        ShadowTextToSpeech.addLanguageAvailability(java.util.Locale.GERMANY);
        SermonActivity a = Robolectric.buildActivity(SermonActivity.class,
                new Intent(ctx, SermonActivity.class).putExtra("id", s.id)).setup().get();
        // ohne Zusammenfassung wird direkt der ganze Text vorgelesen
        a.onOptionsItemSelected(new org.robolectric.fakes.RoboMenuItem(5));
        ShadowTextToSpeech tts = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance());
        tts.getOnInitListener().onInit(TextToSpeech.SUCCESS);
        ShadowLooper.idleMainLooper();
        assertEquals(null, ReadAloud.get(ctx).error());
        assertEquals("Der Herr ist mein Hirte. Mir wird nichts mangeln.", tts.getLastSpokenText());
        assertEquals(View.VISIBLE, a.findViewById(R.id.readerBar).getVisibility());

        a.findViewById(R.id.readerClose).performClick();
        assertEquals(View.GONE, a.findViewById(R.id.readerBar).getVisibility());
    }
}
