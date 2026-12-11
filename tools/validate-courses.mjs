#!/usr/bin/env node
/*
 * Prüft alle Kurse mit lokal installierten Compilern:
 *  - jede Musterlösung muss alle Tests bestehen
 *  - jeder Startcode muss mindestens einen Test NICHT bestehen
 *
 * Aufruf: node tools/validate-courses.mjs [kurs-id ...]
 * Benötigt je nach Kurs: python3, gcc, g++, javac/java, go, rustc, mcs/mono.
 */
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import vm from "node:vm";
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const root = path.join(path.dirname(fileURLToPath(import.meta.url)), "..", "web");
const ctx = { window: {} };
vm.createContext(ctx);
for (const f of ["curriculum.js", ...fs.readdirSync(path.join(root, "courses")).filter(f => f !== "curriculum.js")]) {
  vm.runInContext(fs.readFileSync(path.join(root, "courses", f), "utf8"), ctx, { filename: f });
}
const { CURRICULUM, COURSES } = ctx.window;
const normalize = (s) => s.replace(/\r/g, "").split("\n").map(l => l.replace(/\s+$/, "")).join("\n").replace(/\n+$/, "");

function sh(cmd, args, opts = {}) {
  return spawnSync(cmd, args, { encoding: "utf8", timeout: 60000, ...opts });
}

const BUILD = {
  python: { file: "prog.py", run: (d) => ["python3", [path.join(d, "prog.py")]] },
  C: { file: "prog.c", build: (d) => sh("gcc", ["-O1", "-o", path.join(d, "a.out"), path.join(d, "prog.c"), "-lm"]), run: (d) => [path.join(d, "a.out"), []] },
  "C++": { file: "prog.cc", build: (d) => sh("g++", ["-std=c++17", "-O1", "-o", path.join(d, "a.out"), path.join(d, "prog.cc")]), run: (d) => [path.join(d, "a.out"), []] },
  Java: { file: "prog.java", build: (d) => sh("javac", ["-d", d, path.join(d, "prog.java")]), run: (d) => ["java", ["-cp", d, "Main"]] },
  Go: { file: "prog.go", build: (d) => sh("go", ["build", "-o", path.join(d, "a.out"), path.join(d, "prog.go")], { env: { ...process.env, GOCACHE: path.join(os.tmpdir(), "gocache"), GOFLAGS: "-mod=mod" } }), run: (d) => [path.join(d, "a.out"), []] },
  Rust: { file: "prog.rs", build: (d) => sh("rustc", ["--edition", "2021", "-O", "-A", "warnings", "-o", path.join(d, "a.out"), path.join(d, "prog.rs")]), run: (d) => [path.join(d, "a.out"), []] },
  "C#": { file: "prog.cs", build: (d) => sh("mcs", ["-out:" + path.join(d, "a.exe"), path.join(d, "prog.cs")]), run: (d) => ["mono", [path.join(d, "a.exe")]] }
};
const toolFor = { python: "python3", C: "gcc", "C++": "g++", Java: "javac", Go: "go", Rust: "rustc", "C#": "mcs" };

function runProgram(lang, code, tests) {
  const b = BUILD[lang];
  const d = fs.mkdtempSync(path.join(os.tmpdir(), "kurs-"));
  try {
    fs.writeFileSync(path.join(d, b.file), code);
    if (b.build) {
      const r = b.build(d);
      if (r.status !== 0) return { ok: false, msg: "Compilerfehler: " + (r.stderr || r.stdout).split("\n").slice(0, 4).join(" | ") };
    }
    for (const t of tests) {
      const [cmd, args] = b.run(d);
      const r = sh(cmd, args, { input: t.in, timeout: 10000 });
      const out = normalize(r.stdout || "");
      if (r.status !== 0 || out !== normalize(t.out)) {
        return { ok: false, msg: `Eingabe ${JSON.stringify(t.in)}: erwartet ${JSON.stringify(t.out)}, bekommen ${JSON.stringify(out)} ${r.stderr ? "| " + r.stderr.slice(0, 200) : ""}` };
      }
    }
    return { ok: true };
  } finally {
    fs.rmSync(d, { recursive: true, force: true });
  }
}

const only = process.argv.slice(2);
let failures = 0, checked = 0;
for (const course of COURSES) {
  if (!course.lessons || (only.length && !only.includes(course.id))) continue;
  const lang = course.runner === "python" ? "python" : course.language;
  if (!BUILD[lang]) continue;
  if (sh("which", [toolFor[lang]]).status !== 0) { console.log(`⚠️  ${course.name}: ${toolFor[lang]} nicht installiert – übersprungen`); continue; }
  for (const L of CURRICULUM) {
    const l = course.lessons[L.id];
    if (!l) { console.log(`❌ ${course.name}/${L.id}: Lektion fehlt`); failures++; continue; }
    checked++;
    const sol = runProgram(lang, l.solution, L.tests);
    if (!sol.ok) { console.log(`❌ ${course.name}/${L.id} Lösung: ${sol.msg}`); failures++; }
    const forbid = [...(L.forbid || []), ...(l.forbid || [])];
    for (const re of forbid) if (re.test(l.solution)) { console.log(`❌ ${course.name}/${L.id}: Lösung enthält Verbotenes ${re}`); failures++; }
    const st = runProgram(lang, l.starter, L.tests);
    if (st.ok) { console.log(`❌ ${course.name}/${L.id}: Startcode besteht bereits alle Tests`); failures++; }
  }
  console.log(`✓ ${course.name} geprüft`);
}
console.log(`\n${checked} Lektionen geprüft, ${failures} Probleme.`);
process.exit(failures ? 1 : 0);
