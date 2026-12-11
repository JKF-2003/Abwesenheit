package de.predigt.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

final class SettingsDialog {
    static void show(Activity a, Runnable onSaved) {
        Prefs prefs = new Prefs(a);
        int pad = (int) (20 * a.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);

        TextView info = new TextView(a);
        info.setText("Optional: Mit einem eigenen Claude-API-Schlüssel (console.anthropic.com → API Keys) "
                + "geht das Zusammenfassen mit einem Tipp (ca. 5–15 Cent pro Predigt). Ohne Schlüssel nutzt du "
                + "die kostenlose Claude-App oder die Offline-Zusammenfassung. Der Schlüssel bleibt nur auf diesem Handy.");
        box.addView(info);

        EditText key = new EditText(a);
        key.setHint("API-Schlüssel (optional)");
        key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(prefs.apiKey());
        box.addView(key);

        TextView langLabel = new TextView(a);
        langLabel.setText("\nSprache der Predigt");
        box.addView(langLabel);
        RadioGroup langs = new RadioGroup(a);
        String[][] options = {{"de-DE", "Deutsch"}, {"de-CH", "Deutsch (Schweiz)"}, {"en-US", "Englisch"}};
        for (int i = 0; i < options.length; i++) {
            RadioButton rb = new RadioButton(a);
            rb.setId(100 + i);
            rb.setText(options[i][1]);
            rb.setTag(options[i][0]);
            langs.addView(rb);
            if (options[i][0].equals(prefs.language())) rb.setChecked(true);
        }
        box.addView(langs);

        CheckBox mute = new CheckBox(a);
        mute.setText("Signaltöne der Spracherkennung stummschalten");
        mute.setChecked(prefs.muteBeeps());
        box.addView(mute);

        new AlertDialog.Builder(a)
                .setTitle("Einstellungen")
                .setView(box)
                .setPositiveButton("Speichern", (d, w) -> {
                    prefs.setApiKey(key.getText().toString());
                    View checked = langs.findViewById(langs.getCheckedRadioButtonId());
                    if (checked != null) prefs.setLanguage((String) checked.getTag());
                    prefs.setMuteBeeps(mute.isChecked());
                    if (onSaved != null) onSaved.run();
                })
                .setNeutralButton("Schlüssel holen", (d, w) ->
                        a.startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://console.anthropic.com/settings/keys"))))
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private SettingsDialog() {}
}
