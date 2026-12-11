# ✝️ Predigt-Notizen (Android)

Eine Android-App, die eine Predigt **mitschreibt**, zusammenfasst und daraus eine
**teilbare Grafik** macht – auf Wunsch komplett **kostenlos**.

## So funktioniert's

1. **Aufnehmen** – „Predigt aufnehmen“ → roter Knopf. Das Handy schreibt per Android-Spracherkennung
   fortlaufend mit. Der Bildschirm bleibt dabei an (Helligkeit runterdrehen spart Akku).
   Der Text wird laufend gespeichert und lässt sich bearbeiten oder per Einfügen ergänzen.
2. **Zusammenfassen** – du wählst, wie:

   | Weg | Kosten | So geht's |
   |---|---|---|
   | ✨ **Claude-App** | kostenlos (Claude-Konto) | Text wird kopiert und die Claude-App (oder claude.ai) geöffnet → einfügen, absenden, Antwort kopieren → zurück in die App, „Antwort einfügen“ |
   | 📱 **Offline** | kostenlos, ohne Internet | Findet Bibelstellen (auch gesprochen: „Johannes drei sechzehn“) und wählt wichtige Sätze aus. Ein Entwurf ohne KI, den du im Formular verbesserst |
   | ⚡ **API-Schlüssel** | ca. 5–15 Cent pro Predigt | Ein Tipp, fertig (`claude-opus-5-5`) |
   | ✍️ **Selbst schreiben** | kostenlos | Leeres Formular |

   Ergebnis: Titel, Prediger, Bibelstellen, Kernaussage, Hauptpunkte, Zusammenfassung, Anregungen
   für den Alltag und ein Zitat – alles lässt sich danach unter **„Bearbeiten“** ändern.
3. **Grafik** – daraus wird eine Infografik (1080 px breit) gezeichnet:
   Teilen (WhatsApp, Signal …), in der Galerie speichern (`Bilder/Predigten`) oder als Text kopieren.

Alle Predigten bleiben in einer Liste gespeichert (lange drücken = löschen).

## Einrichtung

- APK installieren (Download unter **Releases → „app-latest“ → `Predigt-Notizen.apk`**).
- Für den kostenlosen Weg: die **Claude-App** installieren und mit einem kostenlosen Konto anmelden
  (oder claude.ai im Browser nutzen). Das Gratis-Konto hat ein Tageslimit für Nachrichten.
- Optional ein **Claude-API-Schlüssel** in den Einstellungen (<https://console.anthropic.com/settings/keys>),
  nur auf dem Handy gespeichert. Eine Predigt von 30–45 Minuten kostet damit grob 5–15 Cent.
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
./gradlew testDebugUnitTest      # Grafik, Bibelstellen, Offline-Modus, Einfügen, Abläufe
```

## Aufbau

```
app/src/main/java/de/predigt/app/
  MainActivity       Liste der Predigten
  RecordActivity     Aufnahme: Spracherkennung in Dauerschleife, Transkript-Editor
  SermonActivity     Weg wählen, Zusammenfassung holen, Grafik/Text anzeigen, teilen, speichern
  EditSummaryActivity  Formular zum Korrigieren/Selbstschreiben
  ChatPrompt         kostenloser Weg: Anweisung für die Claude-App, Antwort tolerant einlesen
  OfflineSummarizer  kostenloser Weg ohne Internet: Satzauswahl nach Schlüsselwörtern
  BibleRefs          erkennt Bibelstellen, auch mit gesprochenen Zahlen
  Summarizer         API-Weg: Anfrage an Claude (Anthropic Java SDK, strukturierte Ausgabe → Summary)
  Summary            Felder der Zusammenfassung (daraus wird das JSON-Schema erzeugt)
  GraphicRenderer    zeichnet die Infografik (Canvas → Bitmap)
  SermonStore        speichert jede Predigt als JSON-Datei im App-Speicher
```
