package de.klarsicht.app

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.provider.ContactsContract
import android.text.InputType
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import androidx.preference.PreferenceFragmentCompat

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(android.R.id.content, SettingsFragment())
                .commit()
        }
    }

    override fun onResume() {
        super.onResume()
        // Während einer Sperre lassen sich die Einstellungen nicht ändern
        val p = Prefs(this)
        if (Relapse.isLocked(p) || p.settingsProtection().guarding) finish()
        else scheduleClose(p)
    }

    private val closer = android.os.Handler(android.os.Looper.getMainLooper())

    /** Einstellungs-Freigabe läuft ab → Einstellungen schließen. */
    private fun scheduleClose(p: Prefs) {
        closer.removeCallbacksAndMessages(null)
        val st = p.settingsProtection()
        if (st.phase == Protection.Phase.RELEASED) {
            closer.postDelayed({
                Toast.makeText(this, "Einstellungs-Freigabe abgelaufen", Toast.LENGTH_LONG).show()
                finish()
            }, st.remainingMs + 500)
        }
    }

    override fun onDestroy() {
        closer.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onPause() {
        super.onPause()
        // DNS-Filter mit neuer Liste/Anbieter neu laden
        val prefs = Prefs(this)
        if (prefs.dnsEnabled && VpnService.prepare(this) == null) DnsVpnService.start(this)
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        /** Kontaktauswahl ohne Kontakte-Berechtigung (Android gibt nur den gewählten Eintrag frei). */
        private val pickContact = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val uri = res.data?.data ?: return@registerForActivityResult
            val ctx = context ?: return@registerForActivityResult
            ctx.contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val number = c.getString(0) ?: ""
                    val name = c.getString(1) ?: ""
                    preferenceManager.sharedPreferences?.edit()
                        ?.putString(Prefs.REPORT_NUMBER, number)
                        ?.putString(Prefs.REPORT_NAME, name)
                        ?.apply()
                    findPreference<EditTextPreference>(Prefs.REPORT_NUMBER)?.text = number
                    findPreference<Preference>("report_test")?.setOnPreferenceClickListener {
                val prefs = Prefs(ctx)
                when {
                    WhatsAppReport.installedPackage(ctx) == null ->
                        Toast.makeText(ctx, "WhatsApp ist nicht installiert", Toast.LENGTH_LONG).show()
                    WhatsAppReport.normalizeNumber(prefs.reportNumber) == null ->
                        Toast.makeText(ctx, "Bitte zuerst eine gültige Nummer eintragen", Toast.LENGTH_LONG).show()
                    prefs.reportAutoSend && GuardService.instance == null ->
                        Toast.makeText(ctx, "Für automatisches Senden muss die Bedienungshilfe aktiv sein",
                            Toast.LENGTH_LONG).show().also { ReportActivity.start(ctx, "Test") }
                    else -> ReportActivity.start(ctx, "Test – kein echter Rückfall")
                }
                true
            }
            updateContactSummary()
                }
            }
        }

        private fun updateContactSummary() {
            val prefs = Prefs(requireContext())
            val valid = WhatsAppReport.normalizeNumber(prefs.reportNumber) != null
            findPreference<Preference>(Prefs.REPORT_CONTACT)?.summary = when {
                prefs.reportNumber.isBlank() -> "Tippen, um eine Person aus deinen Kontakten zu wählen"
                !valid -> "⚠️ Nummer ungültig – bitte mit Ländervorwahl eingeben"
                prefs.reportName.isNotBlank() -> "${prefs.reportName} (${prefs.reportNumber})"
                else -> prefs.reportNumber
            }
            findPreference<EditTextPreference>(Prefs.REPORT_NUMBER)?.summary =
                prefs.reportNumber.ifBlank { "Mit Ländervorwahl, z. B. +49 176 1234567" }
        }

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)
            val ctx = requireContext()

            // Installierte Apps (mit Startsymbol) für die Auswahllisten
            val pm = ctx.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(launcher, 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .filter { it.first != ctx.packageName }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
            val labels = apps.map { it.second }.toTypedArray<CharSequence>()
            val values = apps.map { it.first }.toTypedArray<CharSequence>()

            for (key in listOf(Prefs.BLOCKED_APPS, Prefs.LOCK_ALLOWED_APPS, Prefs.SCAN_EXEMPT_APPS)) {
                findPreference<MultiSelectListPreference>(key)?.apply {
                    entries = labels
                    entryValues = values
                }
            }
            findPreference<ListPreference>(Prefs.REDIRECT_APP)?.apply {
                entries = arrayOf<CharSequence>("– keine –") + labels
                entryValues = arrayOf<CharSequence>("") + values
            }

            findPreference<EditTextPreference>(Prefs.CUSTOM_DOMAINS)?.setOnBindEditTextListener {
                it.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_VARIATION_URI
                it.isSingleLine = false
                it.minLines = 4
                it.hint = "beispiel.com"
            }
            findPreference<Preference>(Prefs.REPORT_CONTACT)?.setOnPreferenceClickListener {
                try {
                    pickContact.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                } catch (_: Throwable) {
                    Toast.makeText(ctx, "Keine Kontakte-App gefunden – Nummer bitte eintippen", Toast.LENGTH_LONG).show()
                }
                true
            }
            findPreference<EditTextPreference>(Prefs.REPORT_NUMBER)?.apply {
                setOnBindEditTextListener { it.inputType = InputType.TYPE_CLASS_PHONE }
                setOnPreferenceChangeListener { _, _ ->
                    // Von Hand eingegeben → gespeicherten Kontaktnamen verwerfen
                    preferenceManager.sharedPreferences?.edit()?.putString(Prefs.REPORT_NAME, "")?.apply()
                    view?.post { updateContactSummary() }
                    true
                }
            }
            findPreference<SwitchPreferenceCompat>(Prefs.REPORT_ENABLED)?.setOnPreferenceChangeListener { _, on ->
                if (on == true && WhatsAppReport.installedPackage(ctx) == null) {
                    Toast.makeText(ctx, "WhatsApp ist nicht installiert", Toast.LENGTH_LONG).show()
                }
                true
            }
            updateContactSummary()

            // Deinstallations-Schutz: Kern-Schutz lässt sich nicht einfach ausschalten
            for (key in listOf(Prefs.SCAN_ENABLED, Prefs.URL_CHECK, Prefs.LOCK_ENABLED, Prefs.PROTECT_NOTIFY)) {
                findPreference<SwitchPreferenceCompat>(key)?.setOnPreferenceChangeListener { _, on ->
                    val p = Prefs(ctx)
                    val locked = if (key == Prefs.PROTECT_NOTIFY) p.protection().guarding else p.coreLocked()
                    if (on == false && locked) {
                        Toast.makeText(ctx, "Schutz aktiv: Zum Ausschalten erst auf der Startseite eine " +
                            "Freigabe anfordern.", Toast.LENGTH_LONG).show()
                        false
                    } else true
                }
            }

            findPreference<EditTextPreference>(Prefs.REDIRECT_MESSAGE)?.setOnBindEditTextListener {
                it.isSingleLine = false
                it.minLines = 3
                if (it.text.isNullOrBlank()) it.setText(Prefs.DEFAULT_MESSAGE)
            }
        }
    }
}
