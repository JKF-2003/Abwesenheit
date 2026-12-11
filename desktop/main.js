/*
 * Code-Schule für Windows, macOS und Linux (Electron).
 * Zeigt die Web-App aus dem Ordner web/ in einem eigenen Fenster an.
 * Die Dateien werden über das eigene Protokoll app:// ausgeliefert, damit
 * Web Worker und WebAssembly (Python) wie auf einer echten Webseite funktionieren.
 */
const { app, BrowserWindow, protocol, net, shell, Menu } = require("electron");
const path = require("node:path");
const { pathToFileURL } = require("node:url");

const ORIGIN = "app://code-schule";

protocol.registerSchemesAsPrivileged([
  { scheme: "app", privileges: { standard: true, secure: true, supportFetchAPI: true, corsEnabled: true, stream: true } }
]);

// Im fertigen Programm liegt web/ in den Ressourcen, beim Entwickeln daneben.
const webRoot = app.isPackaged ? path.join(process.resourcesPath, "web") : path.join(__dirname, "..", "web");

// Nur ein Fenster gleichzeitig
if (!app.requestSingleInstanceLock()) app.quit();

let win = null;

function createWindow() {
  win = new BrowserWindow({
    width: 1400,
    height: 900,
    minWidth: 400,
    minHeight: 500,
    title: "Code-Schule",
    icon: path.join(webRoot, "icons", "icon-512.png"),
    autoHideMenuBar: true,
    backgroundColor: "#f6f7f9",
    show: false,
    webPreferences: { contextIsolation: true, sandbox: true, nodeIntegration: false, spellcheck: false }
  });
  win.once("ready-to-show", () => win.show());

  // Links nach außen (z. B. wandbox.org) im normalen Browser öffnen
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https?:/.test(url)) shell.openExternal(url);
    return { action: "deny" };
  });
  win.webContents.on("will-navigate", (e, url) => {
    if (!url.startsWith(ORIGIN)) {
      e.preventDefault();
      if (/^https?:/.test(url)) shell.openExternal(url);
    }
  });

  win.loadURL(ORIGIN + "/index.html");
}

app.on("second-instance", () => {
  if (win) { if (win.isMinimized()) win.restore(); win.focus(); }
});

app.whenReady().then(() => {
  protocol.handle("app", (request) => {
    const { pathname } = new URL(request.url);
    const rel = decodeURIComponent(pathname === "/" ? "/index.html" : pathname);
    const file = path.normalize(path.join(webRoot, rel));
    if (!file.startsWith(webRoot)) return new Response("Verboten", { status: 403 });
    return net.fetch(pathToFileURL(file).toString());
  });

  if (process.platform === "darwin") {
    // macOS braucht ein Menü für Kopieren/Einfügen (Cmd+C/V) und Beenden
    Menu.setApplicationMenu(Menu.buildFromTemplate([{ role: "appMenu" }, { role: "editMenu" }, { role: "viewMenu" }, { role: "windowMenu" }]));
  } else {
    Menu.setApplicationMenu(Menu.buildFromTemplate([{ role: "editMenu", visible: false }, {
      label: "Ansicht", visible: false, submenu: [{ role: "reload" }, { role: "toggleDevTools" }, { role: "resetZoom" }, { role: "zoomIn" }, { role: "zoomOut" }, { role: "togglefullscreen" }]
    }]));
  }

  createWindow();
  app.on("activate", () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") app.quit();
});
