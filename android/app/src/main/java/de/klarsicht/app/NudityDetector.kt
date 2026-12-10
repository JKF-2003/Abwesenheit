package de.klarsicht.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import java.io.Closeable
import java.nio.FloatBuffer
import kotlin.math.max

/**
 * Lokale Nacktheitserkennung mit dem NudeNet-320n-Modell (ONNX).
 * Alles läuft auf dem Gerät; es werden keine Bilder gespeichert oder gesendet.
 * Nicht threadsicher – nur aus einem Thread verwenden.
 */
class NudityDetector(context: Context) : Closeable {
    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession
    private val inputName: String
    private val size = 320
    private val pixels = IntArray(size * size)
    private val input = FloatBuffer.allocate(3 * size * size)
    private val canvasBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(canvasBitmap)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    init {
        val bytes = context.assets.open("320n.onnx").use { it.readBytes() }
        val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) }
        session = env.createSession(bytes, opts)
        inputName = session.inputNames.first()
    }

    /**
     * Analysiert einen Screenshot. Hohe Hochformat-Bildschirme werden in zwei
     * überlappende Hälften geteilt, damit auch kleinere Bilder (z. B. im Feed)
     * erkannt werden.
     */
    fun analyze(bitmap: Bitmap, threshold: Float, includeCovered: Boolean): Detection.Verdict {
        val w = bitmap.width
        val h = bitmap.height
        val tiles = when {
            h > w * 1.3f -> listOf(Rect(0, 0, w, (h * 0.55f).toInt()), Rect(0, (h * 0.45f).toInt(), w, h))
            w > h * 1.3f -> listOf(Rect(0, 0, (w * 0.55f).toInt(), h), Rect((w * 0.45f).toInt(), 0, w, h))
            else -> listOf(Rect(0, 0, w, h))
        }
        for (tile in tiles) {
            val verdict = Detection.evaluate(classMaxima(bitmap, tile), threshold, includeCovered)
            if (verdict.hit) return verdict
        }
        return Detection.Verdict(false)
    }

    /** Liefert die höchste Konfidenz je Klasse für einen Bildausschnitt. */
    private fun classMaxima(src: Bitmap, region: Rect): FloatArray {
        // Wie im Original-NudeNet: rechts/unten schwarz auf Quadrat auffüllen, dann auf 320 skalieren
        val side = max(region.width(), region.height()).toFloat()
        val scale = size / side
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(src, region, RectF(0f, 0f, region.width() * scale, region.height() * scale), paint)
        canvasBitmap.getPixels(pixels, 0, size, 0, 0, size, size)

        input.rewind()
        val plane = size * size
        val arr = input.array()
        for (i in 0 until plane) {
            val p = pixels[i]
            arr[i] = ((p shr 16) and 0xFF) / 255f
            arr[plane + i] = ((p shr 8) and 0xFF) / 255f
            arr[2 * plane + i] = (p and 0xFF) / 255f
        }

        val classes = Detection.LABELS.size
        val maxima = FloatArray(classes)
        OnnxTensor.createTensor(env, input, longArrayOf(1, 3, size.toLong(), size.toLong())).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                val out = (result[0].value as Array<Array<FloatArray>>)[0] // [4 + 18][Anker]
                for (c in 0 until classes) {
                    val row = out[4 + c]
                    var m = 0f
                    for (v in row) if (v > m) m = v
                    maxima[c] = m
                }
            }
        }
        return maxima
    }

    override fun close() {
        session.close()
        canvasBitmap.recycle()
    }
}
