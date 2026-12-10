package de.klarsicht.app

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import com.google.android.material.slider.Slider

/**
 * Einstellung für die Sperrdauer: Schieberegler (1 Sek … 24 Std),
 * ±-Knöpfe für sekundengenaues Feintuning und Schnellwahl-Knöpfe.
 * Gespeichert wird die Dauer in Sekunden (Int).
 */
class DurationPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : Preference(context, attrs) {

    private var seconds: Long = 3600

    init {
        summaryProvider = SummaryProvider<DurationPreference> { LockDuration.format(it.seconds) }
    }

    override fun onSetInitialValue(defaultValue: Any?) {
        seconds = LockDuration.clamp(Prefs(context).lockDurationSec)
        notifyChanged()
    }

    private fun persist(sec: Long) {
        seconds = LockDuration.clamp(sec)
        persistInt(seconds.toInt())
        notifyChanged()
    }

    override fun onClick() {
        val ctx = context
        fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()
        var current = seconds

        val value = TextView(ctx).apply {
            textSize = 26f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(4))
        }
        val slider = Slider(ctx).apply {
            valueFrom = 0f
            valueTo = LockDuration.SLIDER_MAX.toFloat()
            stepSize = 1f
            setLabelFormatter { LockDuration.format(LockDuration.fromSlider(it.toInt())) }
        }
        var updatingSlider = false
        fun show(sec: Long, moveSlider: Boolean) {
            current = LockDuration.clamp(sec)
            value.text = LockDuration.format(current)
            if (moveSlider) {
                updatingSlider = true
                slider.value = LockDuration.toSlider(current).toFloat()
                updatingSlider = false
            }
        }
        slider.addOnChangeListener { _, v, fromUser ->
            if (fromUser && !updatingSlider) show(LockDuration.fromSlider(v.toInt()), moveSlider = false)
        }

        fun smallButton(label: String, onClick: () -> Unit) = Button(ctx).apply {
            text = label
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener { onClick() }
        }

        val fine = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            for ((label, delta) in listOf("−1 Min" to -60L, "−1 Sek" to -1L, "+1 Sek" to 1L, "+1 Min" to 60L)) {
                addView(smallButton(label) { show(current + delta, moveSlider = true) })
            }
        }
        val presets = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                for ((sec, label) in LockDuration.PRESETS) {
                    addView(smallButton(label) { show(sec, moveSlider = true) })
                }
            })
        }
        val hint = TextView(ctx).apply {
            text = "Regler grob einstellen, mit ±1 Sek / ±1 Min sekundengenau anpassen."
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }

        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(value)
            addView(slider)
            addView(fine)
            addView(presets)
            addView(hint)
        }
        show(seconds, moveSlider = true)

        AlertDialog.Builder(ctx)
            .setTitle(title)
            .setView(content)
            .setPositiveButton("Übernehmen") { _, _ -> if (callChangeListener(current.toInt())) persist(current) }
            .setNegativeButton("Abbrechen", null)
            .show()
    }
}
