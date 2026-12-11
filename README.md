# Klarsicht – Schutz vor pornografischen Inhalten

Klarsicht ist eine App für **Android** und **PC (Windows, Linux)**, die dir hilft, von Pornografie wegzukommen:

- 🖼️ **Bildschirm-Scan:** Was auf dem Bildschirm zu sehen ist, wird regelmäßig **lokal auf dem Gerät** auf Nacktheit geprüft (KI-Modell NudeNet). Es werden keine Bilder gespeichert oder verschickt.
- 👙 **Unterwäsche & Bademode** zählen standardmäßig **nicht** – du kannst sie in den Einstellungen dazunehmen.
- 🌐 **Webseiten & Apps:** Pornoseiten und gesperrte Apps werden erkannt und verlassen. **Wörter wie „Porno“ kannst du weiterhin schreiben und suchen.** Gesperrt wird nur das Öffnen der Seite selbst.
- ↪️ **Reaktion frei wählbar:** Hinweis mit deiner eigenen Nachricht, Umleitung in eine App deiner Wahl (Android) bzw. ein Programm/eine Webseite (PC) oder nur zum Startbildschirm.
- 🔒 **Sperre bei Rückfällen:** Nach *X* Vorfällen innerhalb von *Y* Minuten wird das Gerät für *Z* Minuten gesperrt. Ausgewählte Apps bleiben nutzbar, Telefon/Notruf immer. X, Y und Z stellst du selbst ein.
- 💬 **Vertrauensperson per WhatsApp (optional):** Nach jedem Rückfall fragt Klarsicht nach dem Grund und schickt „Ich wurde heute rückfällig. Grund: …“ an eine Person deiner Wahl. Auf Wunsch tippt Klarsicht selbst auf „Senden“. Bei einem Fehlalarm kannst du das Senden überspringen.
- 🛡 **Deinstallations-Schutz (optional):** Klarsicht lässt sich nur nach einer selbst gewählten Wartezeit (1 Stunde bis 7 Tage) abschalten oder entfernen. Danach gibt es 60 Minuten Zeit dafür, dann greift der Schutz wieder. Die Vertrauensperson wird auf Wunsch informiert. Handy: Geräteadministrator + Bedienungshilfe verlassen die entsprechenden Einstellungsseiten. PC: Beenden gesperrt, Wächter-Aufgabe startet Klarsicht neu, Programmdateien sind gegen Löschen gesperrt. Ein Notausgang bleibt immer (abgesicherter Modus bzw. Administratorrechte).
- 📊 Statistik: Vorfälle heute / 7 Tage, Zeit seit dem letzten Vorfall.

---

## Android

### Installieren
1. APK herunterladen (aus den GitHub-Actions-Artefakten „Klarsicht-Android“ oder selbst bauen, siehe unten) und öffnen. Installation aus unbekannten Quellen erlauben.
2. Klarsicht öffnen und die drei Schritte auf dem Startbildschirm erledigen:
   1. **Bedienungshilfe aktivieren** → Einstellungen → Bedienungshilfen → Installierte Apps → Klarsicht.
      *Ist der Schalter ausgegraut („eingeschränkte Einstellung“)?* → Einstellungen → Apps → Klarsicht → ⋮ (oben rechts) → **„Eingeschränkte Einstellungen zulassen“**, dann nochmal versuchen.
   2. **Webseiten-Filter (DNS)** einschalten und die VPN-Anfrage bestätigen.
   3. **Akku-Optimierung ausschalten**, damit Android den Schutz nicht beendet.
3. Unter **Einstellungen** alles nach deinen Wünschen einstellen.

Voraussetzung: Android 11 oder neuer.

### Wie es funktioniert
| Baustein | Technik |
|---|---|
| Bildschirm-Scan | Bedienungshilfe macht alle 1–5 s einen Screenshot (`takeScreenshot`), ein ONNX-Modell prüft ihn auf dem Gerät |
| Browser-Adressen | Liest die Adresszeile von Chrome, Firefox, Samsung Internet, Brave, Edge, Opera, DuckDuckGo u. a. – **nur wenn du gerade nicht darin tippst** |
| DNS-Filter | Lokales „VPN“, das nur DNS-Anfragen sieht: Sperrliste + Familien-DNS (Standard: Cloudflare for Families) – wirkt in allen Apps |
| Apps | Gesperrte Apps (Auswahl in den Einstellungen) werden sofort verlassen |
| Sperre | Bildschirmfüllende Überlagerung über jeder nicht erlaubten App, mit Countdown und Knöpfen für erlaubte Apps |

### Selbst bauen
```bash
cd android
./gradlew assembleRelease     # APK: app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest   # Unit-Tests
```
Das Erkennungsmodell wird beim ersten Build automatisch aus dem NudeNet-Paket (MIT-Lizenz) geladen.

---

## PC (Windows / Linux)

### Starten
**Fertige EXE (Windows):** Artefakt „Klarsicht-Windows“ aus GitHub Actions herunterladen und `Klarsicht.exe` starten. Sie fragt nach Administratorrechten – die braucht sie, um Pornoseiten systemweit über die *hosts*-Datei zu sperren.

**Aus dem Quellcode:**
```bash
cd desktop
pip install -r requirements.txt
python fetch_model.py          # lädt das Erkennungsmodell (einmalig)
python -m klarsicht            # unter Windows am besten als Administrator
```
Linux: Für Vordergrund-Erkennung und Tab-Schließen wird `xdotool` benötigt (X11).

### Funktionen am PC
- Scan aller Monitore; bei einem Treffer wird der **Browser-Tab geschlossen** (Strg+W) bzw. das Fenster minimiert.
- Webseiten-Sperre über die hosts-Datei (Sperrliste + eigene Einträge).
- Gesperrte Programme (Prozessname, z. B. `app.exe`) werden beendet.
- Sperre: bildschirmfüllendes Fenster über allen Monitoren; erlaubte Programme bleiben nutzbar (mit vollständigem Pfad eingetragen, gibt es einen Start-Knopf).
- Autostart beim Anmelden (Windows).
- **Tipp:** Zusätzlich in Windows den DNS-Server auf `1.1.1.3` / `1.0.0.3` (Cloudflare for Families) stellen – das sperrt sehr viele weitere Seiten.

### Bauen
```bash
cd desktop
pip install -r requirements.txt pyinstaller
python fetch_model.py
pyinstaller Klarsicht.spec     # → dist/Klarsicht.exe
```

---

## Gemeinsame Sperrliste
`shared/blocked_domains.txt` wird von beiden Versionen benutzt. Subdomains werden automatisch mitgesperrt; außerdem alle `.xxx`/`.porn`/`.sex`/`.adult`-Domains und (abschaltbar) Adressen, die z. B. „porn“ oder „hentai“ im Namen haben.

## Ehrliche Grenzen
- **Keine Erkennung ist perfekt.** Je höher die Empfindlichkeit, desto mehr wird erkannt – aber auch mehr Fehlalarme. Stufe 3 ist ein guter Start.
- Apps mit Screenshot-Schutz (z. B. manche Streaming- oder Banking-Apps) liefern Android ein schwarzes Bild und können nicht gescannt werden.
- Wer es wirklich will, kann den Schutz umgehen (Bedienungshilfe abschalten, App deinstallieren, Prozess beenden, abgesicherter Modus). Klarsicht ist eine Hürde und ein Moment zum Innehalten – kein Gefängnis. Während einer Sperre sind die Einstellungen von Klarsicht und die Android-Einstellungen gesperrt (sofern nicht als erlaubte App gewählt).
- Ist auf Android „Privates DNS“ fest auf einen Anbieter eingestellt, umgeht das den DNS-Filter. Stelle es auf „Automatisch“ oder „Aus“.
- Der Scan kostet etwas Akku. Mit „Alle 3 Sekunden“ sparst du deutlich.

## Datenschutz
Alles läuft lokal. Es gibt keine Konten, keine Server, keine Analyse-Dienste. Die App braucht Internet nur für den DNS-Filter (Weiterleitung von Namensanfragen an den gewählten Familien-DNS).

## Lizenzen
Erkennungsmodell: [NudeNet](https://pypi.org/project/nudenet/) 320n (MIT). Laufzeit: ONNX Runtime (MIT).
