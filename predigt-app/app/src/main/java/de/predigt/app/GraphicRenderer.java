package de.predigt.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

/**
 * Zeichnet aus einer Zusammenfassung eine Infografik (1080 px breit, Höhe je nach Inhalt),
 * die man teilen oder in der Galerie speichern kann.
 */
final class GraphicRenderer {

    private static final int W = 1080;
    private static final int PAD = 72;
    private static final int INNER = W - 2 * PAD;

    private static final int NAVY = 0xFF2E3A87;
    private static final int VIOLET = 0xFF6A3FA0;
    private static final int GOLD = 0xFFE0A030;
    private static final int PAPER = 0xFFF7F4EC;
    private static final int INK = 0xFF1F2330;
    private static final int MUTED = 0xFF6B7080;
    private static final int[] DOTS = {0xFF2E3A87, 0xFF6A3FA0, 0xFFB0487A, 0xFFD9774A, 0xFF3F8F7A};

    private final Summary s;
    private final long date;
    private final String kicker;

    GraphicRenderer(Summary s, long date) {
        this(s, date, "PREDIGT-NOTIZEN");
    }

    GraphicRenderer(Summary s, long date, String kicker) {
        this.s = s;
        this.date = date;
        this.kicker = kicker;
    }

    Bitmap render() {
        int h = draw(null);                       // 1. Durchgang: Höhe messen
        Bitmap bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
        draw(new Canvas(bmp));                    // 2. Durchgang: zeichnen
        return bmp;
    }

    /** Zeichnet alles (wenn c != null) und gibt die benötigte Gesamthöhe zurück. */
    private int draw(Canvas c) {
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        int y;

        // ---------- Kopf mit Farbverlauf ----------
        TextPaint kicker = text(30, 0xCCFFFFFF, Typeface.BOLD);
        kicker.setLetterSpacing(0.15f);
        TextPaint title = text(76, Color.WHITE, Typeface.BOLD);
        title.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        TextPaint meta = text(32, 0xDDFFFFFF, Typeface.NORMAL);

        String metaLine = Format.date(date) + (s.prediger.isEmpty() ? "" : "  ·  " + s.prediger);
        StaticLayout lTitle = layout(s.titel.isEmpty() ? "Predigt" : s.titel, title, INNER - 150);
        StaticLayout lMeta = layout(metaLine, meta, INNER);
        int headerH = PAD + 40 + 28 + lTitle.getHeight() + 24 + lMeta.getHeight() + 64;

        if (c != null) {
            c.drawColor(PAPER);
            fill.setShader(new LinearGradient(0, 0, W, headerH, NAVY, VIOLET, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, headerH, fill);
            fill.setShader(null);
            // dezentes Kreuz als Wasserzeichen
            fill.setColor(0x22FFFFFF);
            float cx = W - 150, cy = headerH / 2f;
            c.drawRoundRect(new RectF(cx - 18, cy - 110, cx + 18, cy + 130), 8, 8, fill);
            c.drawRoundRect(new RectF(cx - 80, cy - 50, cx + 80, cy - 14), 8, 8, fill);
        }
        y = PAD;
        drawText(c, layout(this.kicker, kicker, INNER), PAD, y);
        y += 40 + 28;
        drawText(c, lTitle, PAD, y);
        y += lTitle.getHeight() + 24;
        drawText(c, lMeta, PAD, y);
        y = headerH + 48;

        // ---------- Bibelstellen als Chips ----------
        if (!s.bibelstellen.isEmpty()) {
            TextPaint chip = text(30, NAVY, Typeface.BOLD);
            float x = PAD;
            int chipH = 64;
            for (String ref : s.bibelstellen) {
                String label = "📖 " + ref;
                float w = chip.measureText(label) + 48;
                if (x + w > W - PAD && x > PAD) {
                    x = PAD;
                    y += chipH + 16;
                }
                if (c != null) {
                    fill.setColor(0xFFE4E7F6);
                    c.drawRoundRect(new RectF(x, y, x + w, y + chipH), chipH / 2f, chipH / 2f, fill);
                    c.drawText(label, x + 24, y + chipH / 2f - (chip.descent() + chip.ascent()) / 2, chip);
                }
                x += w + 16;
            }
            y += chipH + 48;
        }

        // ---------- Kernaussage ----------
        if (!s.kernaussage.isEmpty()) {
            TextPaint label = text(28, GOLD, Typeface.BOLD);
            label.setLetterSpacing(0.12f);
            TextPaint core = text(46, INK, Typeface.NORMAL);
            core.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            StaticLayout lCore = layout(s.kernaussage, core, INNER - 96);
            int boxH = 40 + 40 + 20 + lCore.getHeight() + 48;
            if (c != null) {
                fill.setColor(Color.WHITE);
                c.drawRoundRect(new RectF(PAD, y, W - PAD, y + boxH), 32, 32, fill);
                fill.setColor(GOLD);
                c.drawRoundRect(new RectF(PAD, y, PAD + 14, y + boxH), 7, 7, fill);
            }
            drawText(c, layout("KERNAUSSAGE", label, INNER), PAD + 56, y + 40);
            drawText(c, lCore, PAD + 56, y + 40 + 40 + 20);
            y += boxH + 64;
        }

        // ---------- Hauptpunkte als Zeitleiste ----------
        if (!s.hauptpunkte.isEmpty()) {
            y = sectionHeading(c, "DIE GEDANKEN DER PREDIGT", y);
            TextPaint pTitle = text(40, INK, Typeface.BOLD);
            TextPaint pText = text(33, 0xFF3A3F4F, Typeface.NORMAL);
            TextPaint num = text(36, Color.WHITE, Typeface.BOLD);
            num.setTextAlign(Paint.Align.CENTER);
            int r = 34;
            int textX = PAD + 2 * r + 36;
            int textW = W - PAD - textX;
            for (int i = 0; i < s.hauptpunkte.size(); i++) {
                Summary.Punkt p = s.hauptpunkte.get(i);
                StaticLayout lt = layout(p.titel, pTitle, textW);
                StaticLayout lx = layout(p.text, pText, textW);
                int blockH = Math.max(2 * r, lt.getHeight() + 12 + lx.getHeight());
                boolean last = i == s.hauptpunkte.size() - 1;
                int color = DOTS[i % DOTS.length];
                if (c != null) {
                    if (!last) {
                        fill.setColor(0xFFD8D4E6);
                        c.drawRect(PAD + r - 3, y + 2 * r, PAD + r + 3, y + blockH + 56, fill);
                    }
                    fill.setColor(color);
                    c.drawCircle(PAD + r, y + r, r, fill);
                    c.drawText(String.valueOf(i + 1), PAD + r, y + r - (num.descent() + num.ascent()) / 2, num);
                }
                drawText(c, lt, textX, y + 6);
                drawText(c, lx, textX, y + 6 + lt.getHeight() + 12);
                y += blockH + 56;
            }
            y += 8;
        }

        // ---------- Anwendung ----------
        if (!s.anwendung.isEmpty()) {
            y = sectionHeading(c, "FÜR MEINEN ALLTAG", y);
            TextPaint a = text(34, INK, Typeface.NORMAL);
            int boxPad = 40;
            int textX = PAD + boxPad + 64;
            int textW = W - PAD - boxPad - textX;
            int innerH = 0;
            StaticLayout[] ls = new StaticLayout[s.anwendung.size()];
            for (int i = 0; i < ls.length; i++) {
                ls[i] = layout(s.anwendung.get(i), a, textW);
                innerH += Math.max(48, ls[i].getHeight()) + (i < ls.length - 1 ? 28 : 0);
            }
            int boxH = innerH + 2 * boxPad;
            if (c != null) {
                fill.setColor(0xFFFFF3DC);
                c.drawRoundRect(new RectF(PAD, y, W - PAD, y + boxH), 32, 32, fill);
            }
            int yy = y + boxPad;
            Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(5);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setColor(GOLD);
            for (StaticLayout l : ls) {
                if (c != null) {
                    float bx = PAD + boxPad, by = yy + 2;
                    c.drawRoundRect(new RectF(bx, by, bx + 40, by + 40), 10, 10, stroke);
                    c.drawLine(bx + 9, by + 21, bx + 17, by + 30, stroke);
                    c.drawLine(bx + 17, by + 30, bx + 32, by + 11, stroke);
                }
                drawText(c, l, textX, yy);
                yy += Math.max(48, l.getHeight()) + 28;
            }
            y += boxH + 64;
        }

        // ---------- Zitat ----------
        if (!s.zitat.isEmpty()) {
            TextPaint q = text(40, NAVY, Typeface.NORMAL);
            q.setTypeface(Typeface.create(Typeface.SERIF, Typeface.ITALIC));
            TextPaint mark = text(160, 0x332E3A87, Typeface.BOLD);
            mark.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            StaticLayout lq = layout(s.zitat, q, INNER - 120);
            if (c != null) c.drawText("„", PAD - 8, y + 90, mark);
            drawText(c, lq, PAD + 90, y + 10);
            y += lq.getHeight() + 10 + 64;
        }

        // ---------- Fußzeile ----------
        TextPaint foot = text(26, MUTED, Typeface.NORMAL);
        if (c != null) {
            fill.setColor(0xFFE2DDD0);
            c.drawRect(PAD, y, W - PAD, y + 2, fill);
        }
        y += 28;
        drawText(c, layout("Erstellt mit Predigt-Notizen", foot, INNER), PAD, y);
        y += 36 + PAD / 2;
        return y;
    }

    private int sectionHeading(Canvas c, String label, int y) {
        TextPaint p = text(30, MUTED, Typeface.BOLD);
        p.setLetterSpacing(0.14f);
        drawText(c, layout(label, p, INNER), PAD, y);
        return y + 40 + 36;
    }

    private static TextPaint text(float size, int color, int style) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, style));
        return p;
    }

    private static StaticLayout layout(String t, TextPaint p, int width) {
        return StaticLayout.Builder.obtain(t, 0, t.length(), p, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0, 1.15f)
                .setIncludePad(false)
                .build();
    }

    private static void drawText(Canvas c, StaticLayout l, float x, float y) {
        if (c == null) return;
        c.save();
        c.translate(x, y);
        l.draw(c);
        c.restore();
    }
}
