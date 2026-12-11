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

### Android
Die APK wird bei jedem Push automatisch von GitHub Actions gebaut:

- **Releases → „android-latest“** → `Code-Schule.apk` herunterladen, oder
- **Actions → Build → Artefakt „Code-Schule-APK“**

Auf dem Handy öffnen und installieren (dafür „Installation aus unbekannten Quellen“ erlauben).

Selbst bauen (Android Studio oder Kommandozeile mit Android-SDK):

```bash
./tools/fetch-pyodide.sh          # Python für Offline-Nutzung beilegen (~14 MB)
cd android && ./gradlew assembleDebug
# → android/app/build/outputs/apk/debug/app-debug.apk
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
