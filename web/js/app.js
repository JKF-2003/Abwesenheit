/* Code-Schule – Oberfläche und Lernlogik */
(function () {
  const $ = (id) => document.getElementById(id);
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
  const normalize = (s) => String(s).replace(/\r/g, "").split("\n").map(l => l.replace(/\s+$/, "")).join("\n").replace(/\n+$/, "");

  /* ---------- Kurse vorbereiten ---------- */
  const COURSES = window.COURSES;
  for (const c of COURSES) {
    if (c.lessonList) {
      c.list = c.lessonList.map((l) => ({ ...l, kind: "check" }));
    } else {
      c.list = window.CURRICULUM.map((L) => {
        const l = c.lessons[L.id] || {};
        return { ...L, ...l, kind: "io", concept: window.CONCEPTS[L.id] || "",
                 forbid: [...(L.forbid || []), ...(l.forbid || [])], tests: L.tests };
      });
    }
  }
  const ORDER = ["python", "javascript", "java", "c", "cpp", "csharp", "go", "rust"];
  COURSES.sort((a, b) => ORDER.indexOf(a.id) - ORDER.indexOf(b.id));

  /* ---------- Speicher ---------- */
  const STORE = "code-schule-v2";
  let store = { courses: {}, last: null };
  try { Object.assign(store, JSON.parse(localStorage.getItem(STORE) || "{}")); } catch (e) {}
  try { // Fortschritt aus der ersten Version übernehmen
    const old = JSON.parse(localStorage.getItem("code-schule-v1") || "null");
    if (old && !store.courses.javascript) store.courses.javascript = { current: old.current || 0, done: old.done || {}, code: old.code || {} };
  } catch (e) {}
  const save = () => { try { localStorage.setItem(STORE, JSON.stringify(store)); } catch (e) {} };
  const cs = (id) => (store.courses[id] ||= { current: 0, done: {}, code: {}, stdin: {} });

  store.programs ||= [];
  let course = null, idx = 0, hintIndex = 0, busy = false;
  let mode = "home", prog = null;   // mode: "home" | "course" | "play"
  const courseById = (id) => COURSES.find(c => c.id === id);

  /* ---------- Startseite ---------- */
  function renderHome() {
    const cards = $("cards");
    cards.innerHTML = "";
    for (const c of COURSES) {
      const done = Object.keys(cs(c.id).done).length, total = c.list.length;
      const b = document.createElement("button");
      b.className = "card";
      b.style.setProperty("--c", c.color);
      b.innerHTML = `
        <div class="name"><span>${c.icon}</span>${esc(c.name)}</div>
        <div class="blurb">${esc(c.blurb)}</div>
        <div class="meta"><span>${done} / ${total} Lektionen</span>
          <span class="badge ${c.runner === "wandbox" ? "" : "off"}">${c.runner === "wandbox" ? "Online" : "Offline"}</span></div>
        <div class="bar"><div style="width:${100 * done / total}%"></div></div>`;
      b.onclick = () => go(c.id);
      cards.appendChild(b);
    }
    const n = store.programs.length;
    $("playCount").textContent = n ? `${n} gespeicherte${n === 1 ? "s" : ""} Programm${n === 1 ? "" : "e"} →` : "Los geht's →";
  }

  /* ---------- Navigation zwischen Ansichten ---------- */
  function go(courseId, lesson) {
    const target = courseId ? COURSES.find(c => c.id === courseId) : null;
    const hash = target ? `#${target.id}/${(lesson ?? cs(target.id).current) + 1}` : "#";
    if (location.hash !== hash) history.pushState(null, "", hash);
    route();
  }

  function goPlay(progId) {
    const hash = "#spielwiese" + (progId ? "/" + progId : "");
    if (location.hash !== hash) history.pushState(null, "", hash);
    route();
  }

  function route() {
    const m = location.hash.match(/^#([\w-]+)(?:\/([\w-]+))?/);
    storeCode();
    $("course").classList.remove("play");
    if (m && m[1] === "spielwiese") { openPlayground(m[2]); return; }
    const target = m && COURSES.find(c => c.id === m[1]);
    if (!target) {
      course = null; mode = "home"; prog = null;
      $("home").hidden = false; $("course").hidden = true;
      $("backBtn").hidden = true; $("menuBtn").hidden = true; $("progress").hidden = true;
      $("title").textContent = "🎓 Code-Schule";
      document.title = "Code-Schule – Programmieren lernen";
      renderHome();
      return;
    }
    const n = m[2] ? Math.min(Math.max(parseInt(m[2], 10) - 1, 0), target.list.length - 1) : cs(target.id).current;
    $("home").hidden = true; $("course").hidden = false;
    $("backBtn").hidden = false; $("menuBtn").hidden = false; $("progress").hidden = false;
    store.last = target.id;
    mode = "course"; prog = null;
    for (const id of ["langSelect", "copyBtn"]) $(id).hidden = true;
    $("stdinLabel").textContent = "Eingabe für „Ausführen“";
    openLesson(target, n);
  }

  /* ---------- Lektion ---------- */
  function renderNav() {
    const nav = $("nav");
    nav.innerHTML = "";
    let last = "";
    course.list.forEach((l, i) => {
      if (l.chapter !== last) {
        const c = document.createElement("div");
        c.className = "chapter"; c.textContent = l.chapter; nav.appendChild(c);
        last = l.chapter;
      }
      const done = cs(course.id).done[i];
      const b = document.createElement("button");
      b.className = (i === idx ? "active " : "") + (done ? "done" : "");
      b.innerHTML = `<span class="mark">${done ? "✓" : i + 1}</span><span></span>`;
      b.lastChild.textContent = l.title;
      b.onclick = () => { closeDrawer(); go(course.id, i); };
      nav.appendChild(b);
    });
    const n = Object.keys(cs(course.id).done).length;
    $("progressText").textContent = `${n}/${course.list.length}`;
    $("progressBar").style.width = (100 * n / course.list.length) + "%";
  }

  function examplesHTML(l) {
    if (l.kind !== "io") return "";
    const withInput = l.tests.filter(t => t.in !== "");
    if (!withInput.length) return "";
    const rows = withInput.slice(0, 2).map(t => `<tr><td><pre>${esc(t.in)}</pre></td><td><pre>${esc(t.out)}</pre></td></tr>`).join("");
    return `<div class="examples"><table><tr><th>Beispiel-Eingabe</th><th>Erwartete Ausgabe</th></tr>${rows}</table></div>`;
  }

  function openLesson(c, i) {
    const changed = course !== c || idx !== i || !$("lesson").innerHTML;
    course = c; idx = i;
    const st = cs(c.id);
    st.current = i; save();
    hintIndex = 0;
    const l = c.list[i];
    $("title").textContent = `${c.icon} ${c.name}`;
    document.title = `${l.title} · ${c.name} – Code-Schule`;
    $("lesson").innerHTML = `
      <div class="crumb">${esc(l.chapter)} · Lektion ${i + 1} von ${c.list.length}</div>
      <h2>${esc(l.title)}</h2>
      ${l.concept || ""}${l.text || ""}
      <div class="task"><strong>✏️ Deine Aufgabe</strong>${l.task}${examplesHTML(l)}<div class="hints" id="hints"></div></div>
      <div class="nextnav">
        <button id="prevL" ${i === 0 ? "hidden" : ""}>← Zurück</button>
        <button id="toCode" class="mobile-only">💻 Zum Code</button>
        <button id="nextL" ${i === c.list.length - 1 ? "hidden" : ""}>Weiter →</button>
      </div>`;
    $("prevL").onclick = () => go(c.id, i - 1);
    $("nextL").onclick = () => go(c.id, i + 1);
    $("toCode").onclick = () => setTab("workspace");
    $("toCode").hidden = window.innerWidth > 760;
    if (changed) {
      $("editor").value = st.code[i] ?? l.starter;
      $("stdin").value = st.stdin?.[i] ?? (l.kind === "io" ? (l.tests.find(t => t.in !== "") || { in: "" }).in : "");
      clearOutput();
      setTab("lesson");
      $("lesson").scrollTop = 0;
    }
    $("stdinBox").hidden = l.kind !== "io";
    $("runnerInfo").textContent = Runners.describe(c);
    $("editor").scrollTop = 0;
    updateGutter();
    renderNav();
  }

  function clearOutput() {
    $("console").textContent = "";
    $("verdict").className = "verdict"; $("verdict").textContent = "";
  }

  function storeCode() {
    if (mode === "play" && prog) {
      if (prog.code !== $("editor").value || prog.stdin !== $("stdin").value) {
        prog.code = $("editor").value; prog.stdin = $("stdin").value; prog.updated = Date.now();
        save();
      }
      return;
    }
    if (mode !== "course" || !course) return;
    const st = cs(course.id);
    st.code[idx] = $("editor").value;
    (st.stdin ||= {})[idx] = $("stdin").value;
    save();
  }

  /* Eigenes Eingabefenster (prompt() gibt es in der Desktop-App nicht) */
  function askText(title, value) {
    return new Promise((resolve) => {
      const d = $("askDialog");
      $("askTitle").textContent = title;
      $("askInput").value = value || "";
      d.returnValue = "";
      d.onclose = () => resolve(d.returnValue === "ok" ? $("askInput").value : null);
      $("askInput").onkeydown = (e) => { if (e.key === "Enter") { e.preventDefault(); d.close("ok"); } };
      d.showModal();
      $("askInput").select();
    });
  }

  /* ---------- Spielwiese: frei programmieren ---------- */
  function templateFor(langId) {
    const c = courseById(langId);
    if (c.id === "javascript") return '// Dein JavaScript-Programm\nconsole.log("Hallo Welt");\n';
    const hello = c.lessons.hallo.solution;
    return hello.endsWith("\n") ? hello : hello + "\n";
  }

  function newProgram(langId, code, name) {
    const c = courseById(langId);
    const count = store.programs.filter(p => p.lang === langId).length + 1;
    const p = {
      id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6),
      name: name || `${c.name}-Programm ${count}`,
      lang: langId, code: code ?? templateFor(langId), stdin: "", updated: Date.now()
    };
    store.programs.unshift(p);
    save();
    return p;
  }

  function openPlayground(progId) {
    mode = "play"; course = null;
    $("home").hidden = true; $("course").hidden = false;
    $("course").classList.add("play");
    $("backBtn").hidden = false; $("menuBtn").hidden = false; $("progress").hidden = true;
    $("title").textContent = "🧪 Spielwiese";
    document.title = "Spielwiese – Code-Schule";
    for (const id of ["langSelect", "copyBtn"]) $(id).hidden = false;
    let p = store.programs.find(x => x.id === progId);
    if (!p) p = store.programs.slice().sort((a, b) => b.updated - a.updated)[0];
    if (!p) p = newProgram("python");
    if (p.id !== progId) history.replaceState(null, "", "#spielwiese/" + p.id);
    const changed = prog !== p;
    prog = p;
    if (changed) {
      $("editor").value = p.code;
      $("stdin").value = p.stdin || "";
      clearOutput();
      $("editor").scrollTop = 0;
    }
    $("langSelect").value = p.lang;
    const c = courseById(p.lang);
    $("stdinBox").hidden = c.runner === "js";
    $("stdinLabel").textContent = "Eingabe (was dein Programm einlesen soll)";
    $("runnerInfo").textContent = Runners.describe(c);
    updateGutter();
    renderPlayNav();
  }

  function renderPlayNav() {
    const nav = $("nav");
    nav.innerHTML = "";
    const box = document.createElement("div");
    box.className = "newprog";
    box.innerHTML = `<div class="chapter" style="padding:0">＋ Neues Programm</div><div class="langs"></div>`;
    for (const c of COURSES) {
      const b = document.createElement("button");
      b.textContent = `${c.icon} ${c.name}`;
      b.onclick = () => { closeDrawer(); storeCode(); goPlay(newProgram(c.id).id); };
      box.lastChild.appendChild(b);
    }
    nav.appendChild(box);
    const h = document.createElement("div");
    h.className = "chapter"; h.textContent = "Meine Programme";
    nav.appendChild(h);
    const list = store.programs.slice().sort((a, b) => b.updated - a.updated);
    if (!list.length) { const e = document.createElement("div"); e.className = "empty"; e.textContent = "Noch keine Programme."; nav.appendChild(e); }
    for (const p of list) {
      const c = courseById(p.lang);
      const b = document.createElement("button");
      b.className = "prog" + (p === prog ? " active" : "");
      b.innerHTML = `<span class="mark">${c.icon}</span><span class="pname"></span>
        <span class="act" data-a="rename" title="Umbenennen">✎</span><span class="act" data-a="delete" title="Löschen">🗑</span>`;
      b.querySelector(".pname").textContent = p.name;
      b.title = `${p.name} (${c.name})`;
      b.onclick = (e) => {
        const a = e.target.dataset && e.target.dataset.a;
        if (a === "rename") {
          askText("Programm umbenennen", p.name).then((n) => {
            if (n && n.trim()) { p.name = n.trim(); save(); renderPlayNav(); }
          });
          return;
        }
        if (a === "delete") {
          if (!confirm(`„${p.name}“ wirklich löschen?`)) return;
          store.programs = store.programs.filter(x => x !== p); save();
          if (p === prog) { prog = null; goPlay(); } else renderPlayNav();
          return;
        }
        closeDrawer(); storeCode(); goPlay(p.id);
      };
      nav.appendChild(b);
    }
  }

  // Sprachauswahl in der Werkzeugleiste
  for (const c of COURSES) {
    const o = document.createElement("option");
    o.value = c.id; o.textContent = `${c.icon} ${c.name}`;
    $("langSelect").appendChild(o);
  }
  $("langSelect").onchange = () => {
    if (!prog) return;
    const to = $("langSelect").value;
    const isTemplate = normalize($("editor").value) === normalize(templateFor(prog.lang)) || !$("editor").value.trim();
    if (!isTemplate && !confirm(`Sprache auf ${courseById(to).name} umstellen? Dein Code bleibt stehen – er ist dann aber vermutlich kein gültiges ${courseById(to).name}.\n\n(Tipp: Für eine neue Sprache lieber links ein neues Programm anlegen.)`)) {
      $("langSelect").value = prog.lang; return;
    }
    if (isTemplate) $("editor").value = templateFor(to);
    prog.lang = to; prog.updated = Date.now();
    storeCode(); save();
    prog = null;                 // neu öffnen, damit alles aktualisiert wird
    openPlayground(location.hash.split("/")[1]);
  };
  $("copyBtn").onclick = async () => {
    try { await navigator.clipboard.writeText($("editor").value); }
    catch (e) { $("editor").select(); document.execCommand("copy"); }
    $("copyBtn").textContent = "✓ Kopiert";
    setTimeout(() => { $("copyBtn").textContent = "📋 Kopieren"; }, 1500);
  };
  $("toPlayBtn").onclick = () => {
    if (mode !== "course") return;
    storeCode();
    const l = course.list[idx];
    const p = newProgram(course.id, $("editor").value, `${l.title} (${course.name})`);
    p.stdin = $("stdin").value; save();
    goPlay(p.id);
  };
  $("playCard").onclick = () => goPlay();

  /* ---------- Fehlermeldungen verständlich machen ---------- */
  const TIPS = [
    [/is not defined|NameError|was not declared|undeclared|cannot find symbol|cannot find value|undefined: |does not exist in the current context/, "Ein Name ist unbekannt – Tippfehler? Achte auf Groß- und Kleinschreibung und darauf, dass die Variable vorher angelegt wurde."],
    [/expected ['‘]?;|expected `;`|';' expected|; expected/, "Wahrscheinlich fehlt ein Semikolon ; am Ende einer Zeile (oft in der Zeile davor)."],
    [/IndentationError|unexpected indent|expected an indented block/, "Einrückungsfehler: In Python müssen Blöcke (nach if, for, def …) gleichmäßig eingerückt sein."],
    [/SyntaxError|Unexpected token|Unexpected end|expected expression|expected '\}'|reached end of file|unexpected EOF|expected one of/, "Syntaxfehler – fehlt eine Klammer, ein Anführungszeichen, ein Doppelpunkt oder eine geschweifte Klammer?"],
    [/declared and not used|declared and not used/, "Go erlaubt keine Variablen, die nie benutzt werden. Benutze sie oder lösche sie."],
    [/imported and not used/, "Ein Paket wird importiert, aber nicht benutzt – entferne den Import oder benutze das Paket."],
    [/cannot assign twice to immutable|cannot borrow .* as mutable/, "In Rust sind Variablen unveränderlich. Schreibe let mut, wenn sich der Wert ändern soll."],
    [/EOFError|NoSuchElementException|ArgumentNullException|ParseIntError \{ kind: Empty|called `Option::unwrap\(\)` on a `None`/, "Dein Programm liest mehr Eingaben, als vorhanden sind. Prüfe das Eingabefeld."],
    [/invalid literal for int|NumberFormatException|FormatException|ParseIntError|InputMismatchException/, "Ein Text konnte nicht in eine Zahl umgewandelt werden. Stimmt die Eingabe?"],
    [/ZeroDivisionError|division by zero|ArithmeticException|attempt to divide by zero|Floating point exception|SIGFPE/, "Division durch null!"],
    [/IndexError|index out of range|ArrayIndexOutOfBounds|IndexOutOfRange|out of bounds|Segmentation fault|SIGSEGV/, "Zugriff außerhalb des Arrays/der Liste. Denk daran: Die Zählung beginnt bei 0, der letzte Index ist Länge − 1."],
    [/can only concatenate str|must be str, not int|unsupported operand type/, "Text und Zahl lassen sich nicht direkt verbinden. Nutze str(zahl) oder einen f-String."],
    [/incompatible types|mismatched types|cannot convert|cannot use .* as/, "Die Datentypen passen nicht zusammen (z. B. Text statt Zahl)."],
    [/missing return|not all code paths return|missing return statement/, "Die Funktion gibt nicht in jedem Fall einen Wert mit return zurück."],
    [/Assignment to constant/, "Einer const-Variable kann man keinen neuen Wert geben – nimm let."],
    [/is not a function/, "Hier wird etwas aufgerufen, das keine Funktion ist."],
    [/Maximum call stack|RecursionError|StackOverflow|stack overflow/, "Endlose Rekursion – fehlt der Abbruchfall?"],
    [/Zeitlimit/, "Dauert zu lange – hast du eine Endlosschleife? Prüfe, ob die Schleifenbedingung irgendwann falsch wird."],
  ];
  const explain = (msg) => { const t = TIPS.find(([re]) => re.test(msg)); return t ? "💡 " + t[1] : ""; };

  function showResult(stdout, error) {
    const con = $("console");
    con.innerHTML = "";
    if (stdout) con.append(stdout.replace(/\n$/, "") + "\n");
    if (error) {
      const s = document.createElement("span");
      s.className = "err";
      const tip = explain(error);
      s.textContent = "❌ " + error.trim() + (tip ? "\n\n" + tip : "");
      con.append(s);
    }
    if (!stdout && !error) { const s = document.createElement("span"); s.className = "dim"; s.textContent = "(keine Ausgabe)"; con.append(s); }
  }

  function setVerdict(cls, text) {
    const v = $("verdict");
    v.className = "verdict " + cls; v.textContent = text;
    return v;
  }

  function setBusy(b) {
    busy = b;
    for (const id of ["checkBtn", "runBtn"]) $(id).disabled = b;
  }

  /* ---------- Ausführen ---------- */
  async function run() {
    if (busy) return;
    storeCode();
    if (mode === "play") {
      const c = courseById(prog.lang);
      setBusy(true); clearOutput(); setVerdict("busy", "Läuft …");
      try {
        const res = await Runners.run(c, $("editor").value, $("stdin").value, (s) => setVerdict("busy", s));
        showResult(res.stdout, res.error);
        $("verdict").className = "verdict";
        if (res.compiler) $("runnerInfo").textContent = "Wandbox · " + res.compiler.name;
      } finally { setBusy(false); }
      return;
    }
    const l = course.list[idx];
    setBusy(true); clearOutput(); setVerdict("busy", "Läuft …");
    try {
      const res = l.kind === "check"
        ? await Runners.runJS($("editor").value, null)
        : await Runners.run(course, $("editor").value, $("stdin").value, (s) => setVerdict("busy", s));
      showResult(res.stdout, res.error);
      $("verdict").className = "verdict";
      if (res.compiler) $("runnerInfo").textContent = "Wandbox · " + res.compiler.name;
    } finally { setBusy(false); }
  }

  /* ---------- Prüfen ---------- */
  async function check() {
    if (busy || mode !== "course") return;
    storeCode();
    const l = course.list[idx], code = $("editor").value;
    setBusy(true); clearOutput(); setVerdict("busy", "Prüfe …");
    let problem = null;
    try {
      if (l.kind === "check") problem = await checkJS(l, code);
      else problem = await checkIO(l, code);
    } finally { setBusy(false); }
    if (problem) { setVerdict("fail", "✗ " + problem); return; }
    const st = cs(course.id);
    st.done[idx] = true; save(); renderNav();
    const last = idx === course.list.length - 1;
    const v = setVerdict("ok", last ? "🏆 Geschafft! Du hast den ganzen Kurs gelöst!" : "✓ Richtig! Super gemacht.");
    if (!last) {
      const b = document.createElement("button");
      b.textContent = "Nächste Lektion →";
      const next = idx + 1;
      b.onclick = () => go(course.id, next);
      v.appendChild(b);
    }
  }

  async function checkJS(l, code) {
    const res = await Runners.runJS(code, l.check);
    showResult(res.stdout, res.error);
    if (res.error) return "Dein Code hat einen Fehler – siehe unten.";
    if (res.checkError) return res.checkError;
    if (l.vary) {
      if (!l.vary.pattern.test(code)) return "Die Zeile mit der Variable wurde verändert – lass sie stehen.";
      for (let k = 0; k < l.vary.values.length; k++) {
        const r = await Runners.runJS(code.replace(l.vary.pattern, l.vary.values[k]), null);
        const exp = l.vary.expect[k];
        if (r.error || JSON.stringify(r.logs) !== JSON.stringify(exp))
          return `Mit „${l.vary.values[k]}“ kam ${JSON.stringify(r.logs)} heraus, erwartet ${JSON.stringify(exp)}.`;
      }
    }
    return null;
  }

  function stripComments(code) {
    return code.replace(/\/\*[\s\S]*?\*\//g, "").replace(/\/\/.*$/gm, "").replace(/^\s*#(?!include).*$/gm, "");
  }

  async function checkIO(l, code) {
    for (const re of l.forbid || []) {
      if (re.test(stripComments(code))) {
        return l.id === "rechnen" ? "Lass das Programm rechnen, statt die Ergebnisse direkt hinzuschreiben 😉"
                                  : "Bitte löse die Aufgabe ohne die eingebaute Abkürzung – programmiere es einmal selbst, dabei lernst du am meisten.";
      }
    }
    for (let k = 0; k < l.tests.length; k++) {
      const t = l.tests[k];
      setVerdict("busy", `Test ${k + 1} von ${l.tests.length} läuft …`);
      const res = await Runners.run(course, code, t.in, (s) => setVerdict("busy", `Test ${k + 1}/${l.tests.length}: ${s}`));
      if (res.compiler) $("runnerInfo").textContent = "Wandbox · " + res.compiler.name;
      if (res.kind === "network") { showResult("", res.error); return "Keine Verbindung – siehe unten."; }
      if (res.kind === "compile") { showResult("", res.error); return "Dein Code lässt sich nicht übersetzen – siehe Fehlermeldung unten."; }
      const got = normalize(res.stdout || ""), exp = normalize(t.out);
      if (res.error || got !== exp) {
        const con = $("console"); con.innerHTML = "";
        const head = document.createElement("span"); head.className = "dim";
        head.textContent = (t.in ? `Eingabe:\n${t.in}\n\n` : "") + `Erwartete Ausgabe:\n${exp || "(nichts)"}\n\nDeine Ausgabe:\n`;
        con.append(head, (got || "(nichts)") + "\n");
        if (res.error) { const s = document.createElement("span"); s.className = "err"; const tip = explain(res.error); s.textContent = "\n❌ " + res.error.trim() + (tip ? "\n\n" + tip : ""); con.append(s); }
        else con.append(diffHint(exp, got));
        return `Test ${k + 1} von ${l.tests.length} nicht bestanden.`;
      }
      if (k === 0) showResult(res.stdout, null);
    }
    return null;
  }

  function diffHint(exp, got) {
    const s = document.createElement("span"); s.className = "dim";
    const e = exp.split("\n"), g = got.split("\n");
    for (let i = 0; i < Math.max(e.length, g.length); i++) {
      if (e[i] !== g[i]) {
        let tip = `\n💡 Unterschied in Zeile ${i + 1}`;
        if (e[i] !== undefined && g[i] !== undefined && e[i].toLowerCase() === g[i].toLowerCase()) tip += " – achte auf Groß-/Kleinschreibung.";
        else if (e[i] !== undefined && g[i] !== undefined && e[i].replace(/\s/g, "") === g[i].replace(/\s/g, "")) tip += " – achte auf Leerzeichen.";
        else if (g[i] === undefined) tip += " – deiner Ausgabe fehlt diese Zeile.";
        else if (e[i] === undefined) tip += " – deine Ausgabe hat zu viele Zeilen.";
        else tip += ".";
        s.textContent = tip;
        break;
      }
    }
    return s;
  }

  /* ---------- Editor ---------- */
  const editor = $("editor");
  const indentUnit = () => ((mode === "play" ? prog && prog.lang : course && course.id) === "go" ? "\t" : "    ");

  function updateGutter() {
    const n = editor.value.split("\n").length;
    const g = $("gutter");
    if (g.dataset.n !== String(n)) {
      g.dataset.n = n;
      g.textContent = Array.from({ length: n }, (_, i) => i + 1).join("\n");
    }
    g.scrollTop = editor.scrollTop;
  }

  function insert(text, caretOffset) {
    editor.focus();
    const s = editor.selectionStart, e = editor.selectionEnd;
    editor.setRangeText(text, s, e, "end");
    if (caretOffset !== undefined) editor.selectionStart = editor.selectionEnd = s + caretOffset;
    onEdit();
  }

  function onEdit() { updateGutter(); storeCode(); }

  editor.addEventListener("input", onEdit);
  editor.addEventListener("scroll", () => { $("gutter").scrollTop = editor.scrollTop; });
  editor.addEventListener("keydown", (e) => {
    if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) { e.preventDefault(); e.shiftKey ? check() : run(); return; }
    if (e.key === "Tab" && !e.shiftKey) { e.preventDefault(); insert(indentUnit()); return; }
    if (e.key === "Enter" && !e.altKey) {
      // automatisch einrücken
      e.preventDefault();
      const s = editor.selectionStart, v = editor.value;
      const lineStart = v.lastIndexOf("\n", s - 1) + 1;
      const line = v.slice(lineStart, s);
      let ind = (line.match(/^[ \t]*/) || [""])[0];
      if (/[{:(\[]\s*$/.test(line)) ind += indentUnit();
      const after = v.slice(s, editor.selectionEnd === s ? s + 1 : s);
      if (/[{:]\s*$/.test(line) && after === "}") { insert("\n" + ind + "\n" + ind.slice(indentUnit().length), ind.length + 1); return; }
      insert("\n" + ind);
      return;
    }
    if (e.key === "}" ) {
      // schließende Klammer: eine Einrückungsebene zurück, wenn die Zeile leer ist
      const s = editor.selectionStart, v = editor.value;
      const lineStart = v.lastIndexOf("\n", s - 1) + 1;
      const before = v.slice(lineStart, s);
      const u = indentUnit();
      if (/^[ \t]+$/.test(before) && before.endsWith(u)) {
        e.preventDefault();
        editor.setRangeText(before.slice(0, -u.length) + "}", lineStart, s, "end");
        onEdit();
      }
    }
  });

  // Symbolleiste für Touch-Geräte
  const KEYS = ["⇥", "{", "}", "(", ")", "[", "]", ";", ":", "\"", "'", "=", "<", ">", "+", "-", "*", "/", "%", "&", "|", "!", "#", "_", ".", ","];
  for (const k of KEYS) {
    const b = document.createElement("button");
    b.type = "button"; b.textContent = k;
    b.addEventListener("mousedown", (e) => e.preventDefault()); // Fokus im Editor behalten
    b.onclick = () => insert(k === "⇥" ? indentUnit() : k);
    $("keys").appendChild(b);
  }

  /* ---------- Knöpfe ---------- */
  $("runBtn").onclick = run;
  $("checkBtn").onclick = check;
  $("stdin").addEventListener("input", storeCode);
  $("hintBtn").onclick = () => {
    const l = course.list[idx], box = $("hints");
    setTab("lesson");
    if (hintIndex < (l.hints || []).length) {
      const p = document.createElement("div");
      p.textContent = `💡 Tipp ${hintIndex + 1}: ${l.hints[hintIndex++]}`;
      box.appendChild(p);
    } else if (!box.dataset.more) {
      box.dataset.more = 1;
      const p = document.createElement("div");
      p.textContent = "Keine weiteren Tipps – probier's aus, Fehler sind erlaubt! Notfalls hilft der 🔑-Knopf.";
      box.appendChild(p);
    }
    box.lastChild?.scrollIntoView({ behavior: "smooth", block: "nearest" });
  };
  $("solutionBtn").onclick = () => {
    if (confirm("Musterlösung anzeigen? Versuch es am besten zuerst selbst – dein Code wird ersetzt.")) {
      editor.value = course.list[idx].solution; onEdit();
    }
  };
  $("resetBtn").onclick = () => {
    if (confirm("Code dieser Lektion auf den Anfang zurücksetzen?")) {
      editor.value = course.list[idx].starter; onEdit(); clearOutput();
    }
  };
  $("resetAll").onclick = () => {
    if (confirm("Wirklich den gesamten Fortschritt, den Code aller Lektionen und alle Programme der Spielwiese löschen?")) {
      store = { courses: {}, last: null, programs: [] }; save(); renderHome();
    }
  };

  /* ---------- Layout: Schublade und Reiter ---------- */
  function setTab(tab) {
    $("course").dataset.tab = tab;
    for (const b of $("tabs").children) b.classList.toggle("active", b.dataset.tab === tab);
  }
  for (const b of $("tabs").children) b.onclick = () => setTab(b.dataset.tab);
  const closeDrawer = () => $("course").classList.remove("drawer");
  $("menuBtn").onclick = () => $("course").classList.toggle("drawer");
  $("scrim").onclick = closeDrawer;
  $("backBtn").onclick = () => go(null);
  window.addEventListener("popstate", route);
  window.addEventListener("hashchange", route);
  window.addEventListener("pagehide", storeCode);
  document.addEventListener("visibilitychange", () => { if (document.hidden) storeCode(); });

  // Android-Zurück-Taste (wird von der App aufgerufen)
  window.codeSchuleBack = () => {
    if ($("course").classList.contains("drawer")) { closeDrawer(); return true; }
    if (mode === "course" && window.innerWidth <= 760 && $("course").dataset.tab === "workspace") { setTab("lesson"); return true; }
    if (mode !== "home") { go(null); return true; }
    return false;
  };

  // Offline-Unterstützung (nicht in der Android-App, die liefert alles selbst aus)
  if ("serviceWorker" in navigator && location.protocol === "https:" && location.hostname !== "appassets.androidplatform.net") {
    navigator.serviceWorker.register("sw.js").catch(() => {});
  }

  window.CodeSchule = { COURSES, go, goPlay, check, run, store: () => store };
  setTab("lesson");
  route();
})();
