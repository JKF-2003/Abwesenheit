# 🎓 Code-Schule

Eine Lern-App, mit der man Programmieren lernt – Schritt für Schritt, mit Erklärungen,
Aufgaben und sofortiger automatischer Prüfung des eigenen Codes.

**Sprachen:** Python · JavaScript · Java · C · C++ · C# · Go · Rust

| Sprache | Lektionen | Ausführung |
|---|---|---|
| Python | 11 | auf dem Gerät (Pyodide), offline |
| JavaScript | 15 | auf dem Gerät, offline |
| Java, C, C++, C#, Go, Rust | je 11 | Online-Compiler [Wandbox](https://wandbox.org) (Internet nötig) |

Alle Sprachen folgen demselben Lehrplan: Hallo Welt → Variablen → Rechnen → Eingaben →
if/else → Schleifen → Funktionen → Arrays → Strings → FizzBuzz → Primzahlen.

> **Neu im Repo:** [Predigt-Notizen](predigt-app/README.md) – eine Android-App, die Predigten mitschreibt,
> zusammenfasst (kostenlos über die Claude-App oder offline) und eine teilbare Grafik daraus macht (`Predigt-Notizen.apk` unter Releases).

## Funktionen

- Erklärung + Codebeispiele pro Lektion, danach eine Aufgabe
- **Prüfen** testet den Code mit mehreren Eingaben und zeigt genau, was abweicht
- Fehlermeldungen werden auf Deutsch erklärt (fehlendes Semikolon, Tippfehler, Endlosschleife …)
- Schritt-für-Schritt-Tipps und Musterlösung
- Fortschritt und Code werden lokal gespeichert
- **Spielwiese:** eigene Programme in jeder Sprache schreiben, mit Eingabe ausführen, speichern,
  umbenennen und löschen – auch Code aus einer Übung lässt sich mit 🧪 dorthin übernehmen
- Handy-Ansicht mit Symbolleiste für `{ } ( ) ;` usw.

## Benutzen

Alle Versionen werden bei jedem Push automatisch von GitHub Actions gebaut und unter
**Releases → „app-latest“** zum Herunterladen bereitgestellt:

| System | Datei |
|---|---|
| Android | `Code-Schule.apk` – auf dem Handy öffnen und installieren („Installation aus unbekannten Quellen“ erlauben) |
| Windows | `Code-Schule-…-Windows-Setup.exe` (Installer) oder `…-Windows-portable.exe` (ohne Installation) |
| macOS | `Code-Schule-…-macOS.dmg` (beim ersten Start Rechtsklick → „Öffnen“) |
| Linux | `Code-Schule-…-Linux.AppImage` oder `…-Linux.deb` |

Die Programme sind nicht von einer Zertifizierungsstelle signiert. Windows warnt deshalb beim
ersten Start („Der Computer wurde durch Windows geschützt“ → „Weitere Informationen“ → „Trotzdem ausführen“).

### Android selbst bauen

Mit Android Studio oder der Kommandozeile (Android-SDK nötig):

```bash
./tools/fetch-pyodide.sh          # Python für Offline-Nutzung beilegen (~14 MB)
cd android && ./gradlew assembleDebug
# → android/app/build/outputs/apk/debug/app-debug.apk
```

### Desktop-App selbst bauen (Windows, macOS, Linux)

```bash
./tools/fetch-pyodide.sh
cd desktop && npm install
npm start          # zum Ausprobieren
npm run dist       # Installer für das aktuelle Betriebssystem → desktop/dist/
```

### Im Browser
Den Ordner `web/` über einen Webserver ausliefern, z. B.:

```bash
./tools/fetch-pyodide.sh          # optional: Python offline statt vom CDN
cd web && python3 -m http.server 8000
# → http://localhost:8000
```

Die Web-Version lässt sich auf dem Handy auch „Zum Startbildschirm hinzufügen“ (PWA).

## Projektaufbau

```
web/                  Die App (HTML/CSS/JS, ohne Build-Schritt)
  courses/            Lehrplan (curriculum.js) und ein Kurs pro Sprache
  js/runners.js       Code ausführen: JS-Worker, Python (Pyodide), Wandbox
  js/app.js           Oberfläche, Prüflogik, Fortschritt
android/              Android-App (WebView, packt web/ als Assets ein)
desktop/              Desktop-App für Windows/macOS/Linux (Electron, packt web/ ein)
tools/
  validate-courses.mjs  prüft alle Musterlösungen mit echten Compilern
  fetch-pyodide.sh      lädt Pyodide nach web/vendor/
```

## Neue Lektion oder Sprache hinzufügen

1. In `web/courses/curriculum.js` eine Lektion mit `tests` (Eingabe → erwartete Ausgabe) ergänzen.
2. In jeder Kursdatei unter `lessons` Erklärung (`text`), `starter`, `solution` und `hints` eintragen.
3. Neue Sprache: Kursdatei anlegen (`runner: "wandbox"`, `language` wie bei Wandbox), in `index.html` einbinden.
4. `node tools/validate-courses.mjs` ausführen – prüft, dass alle Lösungen bestehen und kein Startcode schon richtig ist.

**Datenschutz-Hinweis:** Bei Java, C, C++, C#, Go und Rust wird der Code zum Ausführen an wandbox.org gesendet.
