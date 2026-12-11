/*
 * Starttest für die fertig gebaute Desktop-App:
 *   node smoke-test.js <Pfad zur ausführbaren Datei> [screenshot.png]
 * Prüft, dass ein sichtbares Fenster erscheint, die Kursübersicht lädt
 * und ein Python-Programm (offline) läuft.
 */
const { _electron: electron } = require("playwright-core");

(async () => {
  const exe = process.argv[2];
  const shot = process.argv[3] || "starttest.png";
  console.log("Starte", exe);
  const app = await electron.launch({ executablePath: exe, args: process.platform === "linux" ? ["--no-sandbox"] : [], timeout: 90000 });
  app.process().stderr.on("data", (d) => process.stderr.write("[app] " + d));
  const page = await app.firstWindow({ timeout: 90000 });
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  await page.waitForSelector(".card", { timeout: 60000 });
  const visible = await app.evaluate(({ BrowserWindow }) => BrowserWindow.getAllWindows().map((w) => w.isVisible()));
  console.log("Titel:", await page.title(), "| URL:", page.url(), "| Fenster sichtbar:", visible);
  if (!visible.includes(true)) throw new Error("Kein sichtbares Fenster!");

  await page.evaluate(() => CodeSchule.go("python", 0));
  await page.evaluate(() => { const e = document.getElementById("editor"); e.value = 'print("Hallo Welt")'; e.dispatchEvent(new Event("input")); });
  await page.click("#checkBtn");
  await page.waitForFunction(() => /ok|fail/.test(document.getElementById("verdict").className), null, { timeout: 120000 });
  const verdict = await page.textContent("#verdict");
  console.log("Python-Prüfung:", verdict);
  await page.screenshot({ path: shot });
  await app.close();
  if (!verdict.includes("Richtig")) throw new Error("Python-Lektion nicht bestanden: " + verdict);
  if (errors.length) throw new Error("Seitenfehler: " + errors.join(" | "));
  console.log("STARTTEST OK");
})().catch((e) => { console.error("STARTTEST FEHLGESCHLAGEN:", e); process.exit(1); });
