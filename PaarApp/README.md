# 💕 Wir Zwei – Android-App für Paare

Eine Android-App (Kotlin + Jetpack Compose), die

1. **zählt, wie lange ihr zusammen seid** – in Tagen, Jahren/Monaten/Tagen und live in Stunden, Minuten und Sekunden, plus kommende Meilensteine (z. B. 1.000 Tage),
2. **an besondere Tage erinnert** – Geburtstage, Jahrestag (wird automatisch aus eurem Startdatum erzeugt), erstes Date, Valentinstag … mit frei wählbaren Erinnerungen (am Tag, 1/3/7/14/30 Tage vorher), optional auch an jeden Monatstag,
3. **eure Standorte gegenseitig auf einer Karte zeigt** – beide installieren die App, koppeln sich über einen Paar-Code, und jeder schaltet seine Freigabe selbst ein oder aus.

## Standortfreigabe – wie sie funktioniert

- **Keine Einrichtung, kein Konto:** Einer tippt auf „Neuen Paar-Code erstellen“, der andere gibt den 12-stelligen Code ein – fertig.
- Die Standorte laufen über einen öffentlichen, kostenlosen MQTT-Server (`broker.emqx.io`, Ersatz: `broker.hivemq.com`) und sind **Ende-zu-Ende verschlüsselt** (AES-256-GCM, Schlüssel aus dem Paar-Code abgeleitet). Der Server sieht nur unlesbare Daten unter einem zufälligen Kanalnamen; der Code selbst verlässt das Handy nie.
- Geteilt wird **nur mit Zustimmung**: Jeder schaltet „Meinen Standort teilen“ selbst ein oder aus.
- Solange geteilt wird, zeigt das Handy eine **dauerhafte Benachrichtigung** („Standort wird geteilt“) mit dem Knopf „Teilen beenden“.
- Beim Ausschalten wird der Standort vom Server genommen, bei „Verbindung trennen“ werden alle eigenen Daten dort gelöscht.
- Die Karte nutzt OpenStreetMap.

> Öffentliche Server sind kostenlos, aber ohne Verfügbarkeitsgarantie. Fällt einer aus, nimmt die App automatisch den anderen.

## App bauen

Voraussetzung: [Android Studio](https://developer.android.com/studio) (enthält das Android-SDK und Java).

1. Ordner `PaarApp` in Android Studio öffnen (*File → Open*).
2. Handy per USB anschließen (Entwickleroptionen + USB-Debugging an) und auf ▶ *Run* klicken.
   Alternativ im Terminal: `./gradlew assembleDebug` → APK liegt unter `app/build/outputs/apk/debug/app-debug.apk`.

Alle Funktionen – auch die Standortfreigabe – funktionieren direkt nach der Installation.

## Projektaufbau

```
app/src/main/java/de/wirzwei/app/
├── MainActivity.kt              Navigation (Wir · Besondere Tage · Standort)
├── WirZweiApp.kt                App-Start: Kanäle & Erinnerungs-Job
├── data/                        Datenmodell, Datumslogik, Speicherung (DataStore)
├── reminders/                   WorkManager-Job + Benachrichtigungen
├── location/                    Verschlüsselung, MQTT-Verbindung + Vordergrunddienst
└── ui/                          Compose-Bildschirme
```

Tests: `./gradlew testDebugUnitTest`
