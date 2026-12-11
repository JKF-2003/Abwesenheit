/*
 * Ausführung von Code.
 *  - JavaScript: Web Worker im Gerät (mit Zeitlimit gegen Endlosschleifen)
 *  - Python:     Pyodide (Python als WebAssembly) in einem Web Worker, offline-fähig
 *  - Rest:       Online-Compiler Wandbox (https://wandbox.org), braucht Internet
 *
 * Alle Runner liefern: { stdout, error, kind }   kind: "compile" | "runtime" | "timeout" | "network"
 */
(function () {
  const PYODIDE_VERSION = "0.27.7";
  const PYODIDE_CDN = `https://cdn.jsdelivr.net/pyodide/v${PYODIDE_VERSION}/full/`;
  const WANDBOX = "https://wandbox.org/api";
  const RUN_TIMEOUT_MS = 4000;

  const workerFromSource = (src) => new Worker(URL.createObjectURL(new Blob([src], { type: "text/javascript" })));

  /* ---------------- JavaScript ---------------- */
  const JS_WORKER = `
    self.onmessage = (ev) => {
      const { code, check } = ev.data;
      const logs = [];
      const fmt = (v) => typeof v === "string" ? v : (() => { try { return JSON.stringify(v) ?? String(v); } catch (e) { return String(v); } })();
      const out = (...a) => logs.push(a.map(fmt).join(" "));
      const fakeConsole = { log: out, info: out, warn: out, error: out };
      let fn;
      try {
        fn = new Function("console", "__code", "__logs", code + "\\n;return (" + (check || "() => null") + ")(__logs);");
      } catch (e) { self.postMessage({ logs, error: e.name + ": " + e.message, kind: "compile" }); return; }
      try { const r = fn(fakeConsole, code, logs); self.postMessage({ logs, checkError: r }); }
      catch (e) { self.postMessage({ logs, error: e.name + ": " + e.message, kind: "runtime" }); }
    };`;

  function runJS(code, check) {
    return new Promise((resolve) => {
      const w = workerFromSource(JS_WORKER);
      const timer = setTimeout(() => { w.terminate(); resolve({ logs: [], stdout: "", error: "Zeitlimit überschritten", kind: "timeout" }); }, 2000);
      w.onmessage = (e) => { clearTimeout(timer); w.terminate(); resolve({ ...e.data, stdout: e.data.logs.join("\n") }); };
      w.onerror = (e) => { clearTimeout(timer); w.terminate(); e.preventDefault(); resolve({ logs: [], stdout: "", error: e.message, kind: "runtime" }); };
      w.postMessage({ code, check });
    });
  }

  /* ---------------- Python (Pyodide) ---------------- */
  const PY_WORKER = `
    let ready = null;
    self.onmessage = async (ev) => {
      const { id, code, stdin, indexURL } = ev.data;
      try {
        if (!ready) { importScripts(indexURL + "pyodide.js"); ready = loadPyodide({ indexURL }); }
        const py = await ready;
        const chunks = [];
        const sink = { write: (buf) => { chunks.push(buf.slice()); return buf.length; }, isatty: false };
        py.setStdout(sink);
        py.setStderr(sink);
        let given = false;
        py.setStdin({ stdin: () => { if (given) return null; given = true; return stdin; }, isatty: false });
        const g = py.globals.get("dict")();
        g.set("__name__", "__main__");
        self.postMessage({ id, started: true });
        let error = null;
        try { await py.runPythonAsync(code, { globals: g }); }
        catch (e) { error = String(e.message || e); }
        finally { g.destroy(); }
        let len = 0; for (const c of chunks) len += c.length;
        const all = new Uint8Array(len); let o = 0; for (const c of chunks) { all.set(c, o); o += c.length; }
        self.postMessage({ id, stdout: new TextDecoder().decode(all), error });
      } catch (e) {
        self.postMessage({ id, loadError: String(e.message || e) });
      }
    };`;

  let pyWorker = null, pyIndexURL = null, pySeq = 0;
  const pyPending = new Map();

  async function pyodideURL() {
    if (pyIndexURL) return pyIndexURL;
    // Mitgelieferte Kopie (Android-/Desktop-App, eigener Server) bevorzugen, sonst CDN.
    if (location.protocol.startsWith("http") || location.protocol === "app:") {
      const local = new URL("vendor/pyodide/", location.href).href;
      try {
        const r = await fetch(local + "pyodide.js", { method: "HEAD" });
        if (r.ok) return (pyIndexURL = local);
      } catch (e) { /* weiter mit CDN */ }
    }
    return (pyIndexURL = PYODIDE_CDN);
  }

  function getPyWorker() {
    if (pyWorker) return pyWorker;
    pyWorker = workerFromSource(PY_WORKER);
    pyWorker.onmessage = (e) => {
      const p = pyPending.get(e.data.id);
      if (!p) return;
      if (e.data.started) { p.onStart(); return; }
      pyPending.delete(e.data.id);
      p.resolve(e.data);
    };
    return pyWorker;
  }

  function killPyWorker() {
    if (pyWorker) pyWorker.terminate();
    pyWorker = null;
    for (const p of pyPending.values()) p.resolve({ stdout: "", error: "abgebrochen", kind: "timeout" });
    pyPending.clear();
  }

  function cleanPythonError(msg) {
    const lines = msg.split("\n");
    const i = lines.findIndex(l => l.includes('File "<exec>"'));
    const keep = i >= 0 ? ["Traceback (most recent call last):", ...lines.slice(i)] : lines;
    return keep.join("\n").replace(/File "<exec>", line (\d+)/g, "Dein Code, Zeile $1").replace(/File "<exec>"/g, "Dein Code").replace(/\n+$/, "");
  }

  async function runPython(code, stdin, onStatus) {
    const indexURL = await pyodideURL();
    const w = getPyWorker();
    const id = ++pySeq;
    return new Promise((resolve) => {
      let timer = null;
      const loadingTimer = setTimeout(() => onStatus && onStatus("Python wird geladen … (beim ersten Mal einige Sekunden)"), 400);
      pyPending.set(id, {
        onStart: () => {
          clearTimeout(loadingTimer);
          onStatus && onStatus("Läuft …");
          timer = setTimeout(() => {
            pyPending.delete(id);
            killPyWorker();
            resolve({ stdout: "", error: "Zeitlimit überschritten (" + RUN_TIMEOUT_MS / 1000 + " Sekunden)", kind: "timeout" });
          }, RUN_TIMEOUT_MS);
        },
        resolve: (d) => {
          clearTimeout(timer); clearTimeout(loadingTimer);
          if (d.loadError) { killPyWorker(); resolve({ stdout: "", error: "Python konnte nicht geladen werden. Beim ersten Start wird eine Internetverbindung benötigt.\n" + d.loadError, kind: "network" }); return; }
          resolve(d.error ? { stdout: d.stdout || "", error: cleanPythonError(d.error), kind: d.kind || "runtime" } : { stdout: d.stdout });
        }
      });
      w.postMessage({ id, code, stdin: stdin || "", indexURL });
    });
  }

  /* ---------------- Wandbox (C, C++, Java, C#, Go, Rust …) ---------------- */
  const PREFER = { "C": ["gcc"], "C++": ["gcc", "clang"], "Java": ["openjdk"], "C#": ["dotnetcore", "mono"], "Go": ["go"], "Rust": ["rust"] };
  let compilerList = null;

  function versionKey(name) {
    return (name.match(/\d+/g) || []).map(n => n.padStart(6, "0")).join(".");
  }

  async function loadCompilers() {
    if (compilerList) return compilerList;
    try {
      const cached = JSON.parse(localStorage.getItem("wandbox-list") || "null");
      if (cached && Date.now() - cached.t < 24 * 3600e3) return (compilerList = cached.list);
    } catch (e) {}
    const r = await fetch(WANDBOX + "/list.json");
    if (!r.ok) throw new Error("HTTP " + r.status);
    const list = (await r.json()).map(c => ({ name: c.name, language: c.language, version: c.version }));
    try { localStorage.setItem("wandbox-list", JSON.stringify({ t: Date.now(), list })); } catch (e) {}
    return (compilerList = list);
  }

  async function pickCompiler(language) {
    const list = (await loadCompilers()).filter(c => c.language === language && !/head/i.test(c.name));
    for (const prefix of PREFER[language] || [""]) {
      const cands = list.filter(c => c.name.startsWith(prefix)).sort((a, b) => versionKey(b.name).localeCompare(versionKey(a.name)));
      if (cands.length) return cands[0];
    }
    if (list.length) return list[0];
    throw new Error("Für " + language + " wurde bei Wandbox kein Compiler gefunden.");
  }

  function prepareCode(language, code) {
    // Wandbox speichert Java-Code als prog.java – eine "public class" müsste dann "prog" heißen.
    if (language === "Java") return code.replace(/\bpublic\s+((?:final\s+)?class\s)/g, "$1");
    return code;
  }

  async function runWandbox(language, code, stdin) {
    let compiler;
    try { compiler = await pickCompiler(language); }
    catch (e) { return { stdout: "", error: "Keine Verbindung zum Online-Compiler. Bist du mit dem Internet verbunden?\n(" + e.message + ")", kind: "network" }; }
    const ctrl = new AbortController();
    const t = setTimeout(() => ctrl.abort(), 45000);
    let res;
    try {
      const body = { compiler: compiler.name, code: prepareCode(language, code), stdin: stdin || "", save: false };
      if (language === "Rust") body["compiler-option-raw"] = "--edition=2021";
      const r = await fetch(WANDBOX + "/compile.json", {
        method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body), signal: ctrl.signal
      });
      if (!r.ok) throw new Error("HTTP " + r.status);
      res = await r.json();
    } catch (e) {
      return { stdout: "", error: "Der Online-Compiler ist gerade nicht erreichbar. Prüfe deine Internetverbindung und versuche es noch einmal.\n(" + (e.name === "AbortError" ? "Zeitüberschreitung" : e.message) + ")", kind: "network" };
    } finally { clearTimeout(t); }

    const stdout = res.program_output || "";
    const compileErr = (res.compiler_error || "").trim();
    if (String(res.status) !== "0" || res.signal) {
      if (!stdout && compileErr && !res.program_error) return { stdout: "", error: compileErr, kind: "compile", compiler };
      let err = (res.program_error || "").trim();
      if (res.signal === "Killed" || res.signal === "SIGKILL" || /time ?limit|timeout/i.test(res.program_message || "")) err = (err ? err + "\n" : "") + "Zeitlimit überschritten";
      else if (res.signal) err = (err ? err + "\n" : "") + "Programm abgestürzt (" + res.signal + ")";
      else if (!err) err = compileErr || ("Programm endete mit Status " + res.status);
      return { stdout, error: err, kind: /Zeitlimit/.test(err) ? "timeout" : "runtime", compiler };
    }
    return { stdout, compiler };
  }

  window.Runners = {
    runJS,
    run(course, code, stdin, onStatus) {
      if (course.runner === "python") return runPython(code, stdin, onStatus);
      if (course.runner === "wandbox") return runWandbox(course.language, code, stdin);
      return runJS(code, null);
    },
    describe(course) {
      if (course.runner === "python") return "Python (Pyodide) · läuft auf dem Gerät";
      if (course.runner === "wandbox") return "Online-Compiler Wandbox";
      return "läuft auf dem Gerät";
    },
    _pickCompiler: pickCompiler
  };
})();
