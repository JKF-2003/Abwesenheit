package de.predigt.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class RenderTest {

    static Summary sample() {
        Summary s = new Summary();
        s.titel = "Der Hirte, der dem Einen nachgeht";
        s.prediger = "Pastor Martin Keller";
        s.bibelstellen = Arrays.asList("Lukas 15,1-7", "Psalm 23", "Johannes 10,11");
        s.kernaussage = "Gott gibt niemanden verloren – er sucht jeden Einzelnen, bis er ihn findet.";
        Summary.Punkt a = new Summary.Punkt();
        a.titel = "Gott zählt anders";
        a.text = "Für den Hirten ist eins von hundert nicht ein Prozent, sondern ein Name. Jeder Mensch zählt.";
        Summary.Punkt b = new Summary.Punkt();
        b.titel = "Er macht den ersten Schritt";
        b.text = "Nicht das Schaf findet zurück, sondern der Hirte geht los. Gnade beginnt bei Gott.";
        Summary.Punkt c = new Summary.Punkt();
        c.titel = "Freude im Himmel";
        c.text = "Umkehr ist kein Gang nach Canossa, sondern ein Fest. Gott freut sich über jeden, der heimkommt.";
        s.hauptpunkte = Arrays.asList(a, b, c);
        s.zusammenfassung = "Die Predigt legt das Gleichnis vom verlorenen Schaf aus.\n\nSie zeigt Gott als den, der sucht.";
        s.anwendung = Arrays.asList(
                "Diese Woche einen Menschen anrufen, den ich aus den Augen verloren habe.",
                "Mir abends bewusst machen: Ich bin gesucht und gefunden.",
                "Mich über die Umkehr anderer freuen, statt sie zu bewerten.");
        s.zitat = "Du bist für Gott nie nur eine Nummer – du bist immer ein Name.";
        return s;
    }

    @Test
    public void rendersGraphic() throws Exception {
        Bitmap bmp = new GraphicRenderer(sample(), 1765706400000L).render();
        assertEquals(1080, bmp.getWidth());
        assertTrue(bmp.getHeight() > 1500);
        File out = new File(System.getProperty("renderOut", "build/test-graphic.png"));
        try (FileOutputStream f = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, f);
        }
        System.out.println("Grafik: " + out.getAbsolutePath() + " " + bmp.getWidth() + "x" + bmp.getHeight());
    }

    @Test
    public void rendersOfflineGraphic() throws Exception {
        Bitmap bmp = new GraphicRenderer(OfflineSummarizer.summarize(FreeModesTest.SAMPLE), 1765706400000L).render();
        File out = new File(System.getProperty("renderOut", "build/test-graphic.png").replace(".png", "-offline.png"));
        try (FileOutputStream f = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, f);
        }
    }

    @Test
    public void jsonRoundTrip() {
        String json = SummaryJson.write(sample());
        Summary back = SummaryJson.parse(json);
        assertEquals(sample().titel, back.titel);
        assertEquals(3, back.hauptpunkte.size());
        assertTrue(SummaryJson.toPlainText(back, 0).contains("Für meinen Alltag"));
    }
}
