package de.klarsicht.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

/** Fragt nach einem Rückfall den Grund ab und schickt die Meldung per WhatsApp. */
class ReportActivity : AppCompatActivity() {
    companion object {
        private const val EXTRA_REASON = "reason"

        fun start(context: Context, reason: String) {
            context.startActivity(
                Intent(context, ReportActivity::class.java)
                    .putExtra(EXTRA_REASON, reason)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }
    }

    private var handled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_report)
        setTitle("Rückfall melden")
        val prefs = Prefs(this)
        val name = prefs.reportName.ifBlank { "deine Vertrauensperson" }

        findViewById<TextView>(R.id.reportDetected).text = intent.getStringExtra(EXTRA_REASON) ?: ""
        findViewById<TextView>(R.id.reportMessage).text = prefs.redirectMessage
        findViewById<TextView>(R.id.reportPreviewLabel).text = "Diese Nachricht geht an $name:"
        val preview = findViewById<TextView>(R.id.reportPreview)
        val reasonField = findViewById<EditText>(R.id.reportReason)
        fun updatePreview() { preview.text = WhatsAppReport.buildMessage(prefs.reportText, reasonField.text.toString()) }
        updatePreview()
        reasonField.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = updatePreview()
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        findViewById<Button>(R.id.reportSend).apply {
            text = "An $name senden"
            setOnClickListener { send(prefs, reasonField.text.toString()) }
        }
        findViewById<Button>(R.id.reportSkip).setOnClickListener { skip() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = skip()
        })
    }

    private fun send(prefs: Prefs, reason: String) {
        val number = WhatsAppReport.normalizeNumber(prefs.reportNumber)
        if (number == null) {
            Toast.makeText(this, "Keine gültige Nummer in den Einstellungen", Toast.LENGTH_LONG).show()
            return
        }
        val message = WhatsAppReport.buildMessage(prefs.reportText, reason)
        val pkg = WhatsAppReport.installedPackage(this)
        if (pkg == null) {
            Toast.makeText(this, "WhatsApp ist nicht installiert", Toast.LENGTH_LONG).show()
            return
        }
        handled = true
        if (prefs.reportAutoSend) GuardService.instance?.armAutoSend(pkg)
        GuardService.instance?.extendReport()
        WhatsAppReport.open(this, number, message)
        finish()
    }

    private fun skip() {
        handled = true
        GuardService.instance?.endReport(goHome = true)
        finish()
    }

    override fun onDestroy() {
        if (!handled && isFinishing) GuardService.instance?.endReport(goHome = false)
        super.onDestroy()
    }
}
