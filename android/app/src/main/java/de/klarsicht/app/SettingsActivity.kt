package de.klarsicht.app

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.text.InputType
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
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
        if (Relapse.isLocked(Prefs(this))) finish()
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
            findPreference<EditTextPreference>(Prefs.REDIRECT_MESSAGE)?.setOnBindEditTextListener {
                it.isSingleLine = false
                it.minLines = 3
                if (it.text.isNullOrBlank()) it.setText(Prefs.DEFAULT_MESSAGE)
            }
        }
    }
}
