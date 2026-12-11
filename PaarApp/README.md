# 💕 Wir Zwei – Android-App für Paare

Eine Android-App (Kotlin + Jetpack Compose), die

1. **zählt, wie lange ihr zusammen seid** – in Tagen, Jahren/Monaten/Tagen und live in Stunden, Minuten und Sekunden, plus kommende Meilensteine (z. B. 1.000 Tage),
2. **an besondere Tage erinnert** – Geburtstage, Jahrestag (wird automatisch aus eurem Startdatum erzeugt), erstes Date, Valentinstag … mit frei wählbaren Erinnerungen (am Tag, 1/3/7/14/30 Tage vorher), optional auch an jeden Monatstag,
3. **eure Standorte gegenseitig auf einer Karte zeigt** – beide installieren die App, koppeln sich über einen Paar-Code, und jeder schaltet seine Freigabe selbst ein oder aus.

## Standortfreigabe – wie sie funktioniert

- Geteilt wird **nur mit Zustimmung**: Jeder muss die App selbst installieren, den Paar-Code eingeben und „Meinen Standort teilen“ einschalten.
- Solange geteilt wird, zeigt das Handy eine **dauerhafte Benachrichtigung** („Standort wird geteilt“) mit einem Knopf „Teilen beenden“.
- Beim Ausschalten wird der letzte Standort aus der Datenbank gelöscht.
- Nur die beiden gekoppelten Geräte können die Standorte lesen (abgesichert über `database.rules.json`).
- Die Karte nutzt OpenStreetMap (kein API-Schlüssel nötig).

## App bauen

Voraussetzung: [Android Studio](https://developer.android.com/studio) (enthält das Android-SDK und Java).

1. Ordner `PaarApp` in Android Studio öffnen (*File → Open*).
2. Handy per USB anschließen (Entwickleroptionen + USB-Debugging an) und auf ▶ *Run* klicken.
   Alternativ im Terminal: `./gradlew assembleDebug` → APK liegt unter `app/build/outputs/apk/debug/app-debug.apk`.

Zähler und Erinnerungen funktionieren sofort. Für die Standortfreigabe braucht ihr noch ein kostenloses Firebase-Projekt:

## Firebase einrichten (für die Standortfreigabe, ca. 10 Minuten)

1. Auf <https://console.firebase.google.com> ein neues Projekt anlegen (Google Analytics kann aus bleiben).
2. **Android-App hinzufügen** mit dem Paketnamen `de.wirzwei.app`.
3. Die angebotene Datei **`google-services.json`** herunterladen und in den Ordner `PaarApp/app/` legen.
4. Unter *Build → Authentication → Sign-in method* den Anbieter **Anonym** aktivieren.
5. Unter *Build → Realtime Database* eine Datenbank erstellen (Standort z. B. `europe-west1`, im **gesperrten Modus** starten).
6. Im Tab *Regeln* den Inhalt von [`database.rules.json`](database.rules.json) einfügen und **veröffentlichen**.
7. App neu bauen und auf **beiden** Handys installieren.

Dann in der App auf „Standort“ → **„Neuen Paar-Code erstellen“** tippen, den 8-stelligen Code an deine Freundin schicken und sie gibt ihn in ihrer App unter „Code eingeben“ ein. Fertig 💕

> Hinweis: Die Datei `google-services.json` ist per `.gitignore` vom Repository ausgeschlossen.

## Projektaufbau

```
app/src/main/java/de/wirzwei/app/
├── MainActivity.kt              Navigation (Wir · Besondere Tage · Standort)
├── WirZweiApp.kt                App-Start: Kanäle & Erinnerungs-Job
├── data/                        Datenmodell, Datumslogik, Speicherung (DataStore)
├── reminders/                   WorkManager-Job + Benachrichtigungen
├── location/                    Firebase-Sync + Vordergrunddienst für die Freigabe
└── ui/                          Compose-Bildschirme
```

Tests: `./gradlew testDebugUnitTest`
