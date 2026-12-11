# ✝️ Predigt-Notizen (Android)

Eine Android-App, die eine Predigt **mitschreibt**, sie mit **Claude** zusammenfasst und daraus eine
**teilbare Grafik** macht.

## So funktioniert's

1. **Aufnehmen** – „Predigt aufnehmen“ → roter Knopf. Das Handy schreibt per Android-Spracherkennung
   fortlaufend mit. Der Bildschirm bleibt dabei an (Helligkeit runterdrehen spart Akku).
   Der Text wird laufend gespeichert und lässt sich bearbeiten oder per Einfügen ergänzen.
2. **Zusammenfassen** – „Zusammenfassen & Grafik erstellen“ schickt den Text an Claude
   (`claude-opus-5-5`). Zurück kommen: Titel, Prediger, Bibelstellen, Kernaussage, Hauptpunkte,
   Zusammenfassung, Anregungen für den Alltag und ein Zitat.
3. **Grafik** – daraus wird eine Infografik (1080 px breit) gezeichnet:
   Teilen (WhatsApp, Signal …), in der Galerie speichern (`Bilder/Predigten`) oder als Text kopieren.

Alle Predigten bleiben in einer Liste gespeichert (lange drücken = löschen).

## Einrichtung

- APK installieren (Download unter **Releases → „app-latest“ → `Predigt-Notizen.apk`**).
- Beim ersten Start einen **Claude-API-Schlüssel** eintragen
  (<https://console.anthropic.com/settings/keys>). Er wird nur auf dem Handy gespeichert.
  Kosten: eine Predigt von 30–45 Minuten (~8 000 Wörter) kostet grob 5–15 Cent.
- Einstellungen (⋮ oben rechts): Sprache (Deutsch / Deutsch-Schweiz / Englisch),
  Signaltöne der Spracherkennung stummschalten.

## Gut zu wissen

- **Spracherkennung**: Wenn das Handy eine Offline-Erkennung für Deutsch hat (Android 12+, z. B. Pixel/Samsung
  mit heruntergeladenem Sprachpaket), wird diese benutzt; sonst die normale Google-Erkennung (braucht Internet).
  Die Erkennung startet nach Pausen automatisch neu – dabei kann einzelnes Gesagtes verloren gehen.
  Claude ist angewiesen, Erkennungsfehler (z. B. Bibelstellen) zu korrigieren, aber nichts zu erfinden.
- Die App muss während der Aufnahme **im Vordergrund** bleiben (Android erlaubt sonst keinen Mikrofonzugriff).
- **Datenschutz**: Der Text geht an die Spracherkennung des Handys (ggf. Google) und zur Zusammenfassung an
  Anthropic. Bitte nur aufnehmen, wo das erlaubt ist – viele Gemeinden freuen sich, wenn man kurz fragt.

## Selbst bauen

```bash
cd predigt-app
./gradlew assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # rendert eine Beispiel-Grafik und prüft die Claude-Anfrage
```

## Aufbau

```
app/src/main/java/de/predigt/app/
  MainActivity       Liste der Predigten
  RecordActivity     Aufnahme: Spracherkennung in Dauerschleife, Transkript-Editor
  SermonActivity     Zusammenfassung holen, Grafik/Text anzeigen, teilen, speichern
  Summarizer         Anfrage an Claude (Anthropic Java SDK, strukturierte Ausgabe → Summary)
  Summary            Felder der Zusammenfassung (daraus wird das JSON-Schema erzeugt)
  GraphicRenderer    zeichnet die Infografik (Canvas → Bitmap)
  SermonStore        speichert jede Predigt als JSON-Datei im App-Speicher
```
