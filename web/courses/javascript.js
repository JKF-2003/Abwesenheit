(window.COURSES = window.COURSES || []).push({
  id: "javascript", name: "JavaScript", icon: "🌐", color: "#d4a900", runner: "js",
  blurb: "Die Sprache des Webs. Läuft in jedem Browser – für Webseiten, Apps und Spiele.",
  offline: true,
  /* Eigene Lektionsliste: Die Prüfung erfolgt hier über check-Funktionen (siehe app.js). */
  lessonList: [
{
  chapter: "1 · Grundlagen", title: "Hallo Welt",
  text: `<p>Ein Programm ist eine Folge von Anweisungen, die der Computer der Reihe nach ausführt.</p>
  <p>Mit <code>console.log(...)</code> gibst du etwas aus. Text steht immer in Anführungszeichen:</p>
  <pre><code>console.log("Guten Morgen!");</code></pre>
  <p>Das Semikolon <code>;</code> beendet eine Anweisung.</p>`,
  task: `Gib genau den Text <code>Hallo Welt</code> aus.`,
  hints: ["Schreibe console.log und setze den Text in Anführungszeichen in die Klammern."],
  starter: `// Schreibe deinen Code hier\n`,
  solution: `console.log("Hallo Welt");`,
  check: `(logs) => logs.includes("Hallo Welt") ? null : 'Es wurde nicht genau "Hallo Welt" ausgegeben.'`
},
{
  chapter: "1 · Grundlagen", title: "Variablen",
  text: `<p>Eine <b>Variable</b> ist ein benannter Speicherplatz. Mit <code>let</code> legst du eine an, deren Wert sich ändern darf, mit <code>const</code> eine, die gleich bleibt.</p>
  <pre><code>const name = "Mia";
let alter = 15;
alter = alter + 1;
console.log(name, alter);  // Mia 16</code></pre>
  <p>Tipp: Nimm <code>const</code>, solange du den Wert nicht ändern musst.</p>`,
  task: `Lege eine Konstante <code>stadt</code> mit dem Wert <code>"Berlin"</code> an und eine Variable <code>einwohner</code> mit <code>3700000</code>. Gib beide nacheinander mit <code>console.log</code> aus.`,
  hints: ["const stadt = \"Berlin\";", "Du kannst console.log(stadt) und console.log(einwohner) einzeln aufrufen."],
  starter: `// Lege hier deine Variablen an\n`,
  solution: `const stadt = "Berlin";\nlet einwohner = 3700000;\nconsole.log(stadt);\nconsole.log(einwohner);`,
  check: `(logs) => {
    if (typeof stadt === "undefined" || stadt !== "Berlin") return 'Die Variable stadt fehlt oder hat nicht den Wert "Berlin".';
    if (typeof einwohner === "undefined" || einwohner !== 3700000) return "Die Variable einwohner fehlt oder hat nicht den Wert 3700000.";
    const all = logs.join(" ");
    if (!all.includes("Berlin") || !all.includes("3700000")) return "Gib beide Werte mit console.log aus.";
    return null; }`
},
{
  chapter: "1 · Grundlagen", title: "Rechnen",
  text: `<p>JavaScript kann rechnen: <code>+ - * /</code>, außerdem <code>%</code> (Rest einer Division) und <code>**</code> (Potenz).</p>
  <pre><code>console.log(7 / 2);   // 3.5
console.log(7 % 2);   // 1  (7 = 3·2 + 1)
console.log(2 ** 10); // 1024</code></pre>
  <p>Es gilt Punkt vor Strich; Klammern ändern die Reihenfolge.</p>`,
  task: `Ein Rechteck ist <code>12</code> breit und <code>7</code> hoch. Speichere Breite und Höhe in Variablen, berechne die <b>Fläche</b> und den <b>Umfang</b> und gib beide Zahlen aus (zuerst die Fläche).`,
  hints: ["Fläche = Breite · Höhe", "Umfang = 2 · (Breite + Höhe)"],
  starter: `const breite = 12;\nconst hoehe = 7;\n\n`,
  solution: `const breite = 12;\nconst hoehe = 7;\nconsole.log(breite * hoehe);\nconsole.log(2 * (breite + hoehe));`,
  check: `(logs) => {
    const nums = logs.join(" ").match(/-?\\d+(\\.\\d+)?/g) || [];
    const i = nums.indexOf("84"), j = nums.indexOf("38");
    if (i === -1) return "Die Fläche (84) fehlt in der Ausgabe.";
    if (j === -1) return "Der Umfang (38) fehlt in der Ausgabe.";
    if (j < i) return "Gib zuerst die Fläche und dann den Umfang aus.";
    return null; }`
},
{
  chapter: "1 · Grundlagen", title: "Texte (Strings)",
  text: `<p>Texte heißen <b>Strings</b>. Mit <code>+</code> hängst du sie aneinander. Bequemer sind <b>Template-Strings</b> mit Backticks, in die du mit <code>\${...}</code> Werte einsetzt:</p>
  <pre><code>const name = "Ali";
console.log("Hallo " + name + "!");
console.log(\`Hallo \${name}, dein Name hat \${name.length} Buchstaben.\`);</code></pre>
  <p>Nützlich: <code>.length</code>, <code>.toUpperCase()</code>, <code>.toLowerCase()</code>.</p>`,
  task: `Gegeben ist <code>const wort = "programmieren";</code>. Gib aus: <code>PROGRAMMIEREN hat 13 Buchstaben</code> – berechne Großschreibung und Länge mit Code, nicht von Hand.`,
  hints: ["wort.toUpperCase() und wort.length", "Ein Template-String: `${...} hat ${...} Buchstaben`"],
  starter: `const wort = "programmieren";\n\n`,
  solution: "const wort = \"programmieren\";\nconsole.log(`${wort.toUpperCase()} hat ${wort.length} Buchstaben`);",
  check: `(logs) => logs.includes("PROGRAMMIEREN hat 13 Buchstaben") ? null : 'Erwartet wurde genau: "PROGRAMMIEREN hat 13 Buchstaben".'`
},
{
  chapter: "2 · Entscheidungen", title: "if / else",
  text: `<p>Mit <code>if</code> führt das Programm Code nur aus, wenn eine Bedingung wahr ist:</p>
  <pre><code>const temperatur = 28;
if (temperatur > 25) {
  console.log("Ab ins Freibad!");
} else if (temperatur > 15) {
  console.log("Schön draußen.");
} else {
  console.log("Jacke an.");
}</code></pre>
  <p>Vergleiche: <code>===</code> gleich, <code>!==</code> ungleich, <code>&lt; &gt; &lt;= &gt;=</code>.<br>
  Nimm immer <code>===</code> statt <code>==</code>, das vermeidet Überraschungen.</p>`,
  task: `Schreibe eine Prüfung: Für die Variable <code>punkte</code> gib <code>"bestanden"</code> aus, wenn sie mindestens 50 ist, sonst <code>"nicht bestanden"</code>. Teste mit verschiedenen Werten – der Prüfer setzt <code>punkte</code> nacheinander auf 49, 50 und 80.`,
  hints: ["if (punkte >= 50) { ... } else { ... }", "Lass die erste Zeile (let punkte = ...) stehen, der Prüfer ändert den Wert."],
  starter: `let punkte = 72;\n\n`,
  solution: `let punkte = 72;\nif (punkte >= 50) {\n  console.log("bestanden");\n} else {\n  console.log("nicht bestanden");\n}`,
  vary: { pattern: /let\s+punkte\s*=\s*[^;\n]+/, values: ["let punkte = 49", "let punkte = 50", "let punkte = 80"],
          expect: [["nicht bestanden"], ["bestanden"], ["bestanden"]] },
  check: `(logs) => null`
},
{
  chapter: "2 · Entscheidungen", title: "Logik: && und ||",
  text: `<p>Bedingungen lassen sich verknüpfen:</p>
  <ul><li><code>a &amp;&amp; b</code> – beide müssen wahr sein (UND)</li>
  <li><code>a || b</code> – mindestens eins muss wahr sein (ODER)</li>
  <li><code>!a</code> – kehrt um (NICHT)</li></ul>
  <pre><code>const alter = 17, mitEltern = true;
if (alter >= 18 || mitEltern) {
  console.log("Einlass");
}</code></pre>
  <p>Werte, die <code>true</code> oder <code>false</code> sind, heißen <b>Booleans</b>.</p>`,
  task: `Schreibe eine Funktion <code>istSchaltjahr(jahr)</code>, die <code>true</code> oder <code>false</code> zurückgibt. Ein Jahr ist ein Schaltjahr, wenn es durch 4 teilbar ist, aber nicht durch 100 – außer es ist durch 400 teilbar.<br><small>(Funktionen kommen gleich noch genauer – das Gerüst steht schon.)</small>`,
  hints: ["Teilbar heißt: jahr % 4 === 0", "(jahr % 4 === 0 && jahr % 100 !== 0) || jahr % 400 === 0"],
  starter: `function istSchaltjahr(jahr) {\n  return false; // ändere diese Zeile\n}\n\nconsole.log(istSchaltjahr(2024)); // true\nconsole.log(istSchaltjahr(1900)); // false\n`,
  solution: `function istSchaltjahr(jahr) {\n  return (jahr % 4 === 0 && jahr % 100 !== 0) || jahr % 400 === 0;\n}\n\nconsole.log(istSchaltjahr(2024));\nconsole.log(istSchaltjahr(1900));`,
  check: `(logs) => {
    if (typeof istSchaltjahr !== "function") return "Die Funktion istSchaltjahr fehlt.";
    const tests = [[2024,true],[2023,false],[1900,false],[2000,true],[2100,false],[1996,true]];
    for (const [j, e] of tests) { const r = istSchaltjahr(j); if (r !== e) return \`istSchaltjahr(\${j}) ergibt \${r}, erwartet \${e}.\`; }
    return null; }`
},
{
  chapter: "3 · Wiederholungen", title: "for-Schleife",
  text: `<p>Eine Schleife wiederholt Code. Die <code>for</code>-Schleife hat drei Teile: Start, Bedingung, Schritt.</p>
  <pre><code>for (let i = 1; i <= 3; i++) {
  console.log("Runde " + i);
}
// Runde 1, Runde 2, Runde 3</code></pre>
  <p><code>i++</code> heißt <code>i = i + 1</code>.</p>`,
  task: `Berechne mit einer Schleife die Summe aller Zahlen von 1 bis 100 und gib sie aus.`,
  hints: ["Lege vor der Schleife let summe = 0; an.", "In der Schleife: summe = summe + i; (oder summe += i;)"],
  starter: `let summe = 0;\n\n`,
  solution: `let summe = 0;\nfor (let i = 1; i <= 100; i++) {\n  summe += i;\n}\nconsole.log(summe);`,
  check: `(logs) => {
    if (!logs.includes("5050")) return "Die Ausgabe sollte 5050 sein.";
    if (!/for\\s*\\(|while\\s*\\(/.test(__code)) return "Nutze eine Schleife statt das Ergebnis direkt hinzuschreiben 😉";
    return null; }`
},
{
  chapter: "3 · Wiederholungen", title: "while-Schleife",
  text: `<p><code>while</code> wiederholt, solange eine Bedingung wahr ist. Gut, wenn du vorher nicht weißt, wie oft.</p>
  <pre><code>let geld = 100;
let jahre = 0;
while (geld < 200) {
  geld = geld * 1.05;
  jahre++;
}
console.log(jahre); // 15</code></pre>
  <p>⚠️ Achte darauf, dass die Bedingung irgendwann falsch wird – sonst läuft die Schleife ewig. (Hier bricht die App nach 2 Sekunden ab.)</p>`,
  task: `Die <b>Collatz-Folge</b>: Starte bei <code>n = 27</code>. Ist n gerade, teile durch 2, sonst rechne <code>3·n + 1</code>. Wie viele Schritte, bis n gleich 1 ist? Gib die Anzahl aus.`,
  hints: ["while (n !== 1) { ... schritte++; }", "Gerade prüfst du mit n % 2 === 0"],
  starter: `let n = 27;\nlet schritte = 0;\n\n`,
  solution: `let n = 27;\nlet schritte = 0;\nwhile (n !== 1) {\n  if (n % 2 === 0) n = n / 2;\n  else n = 3 * n + 1;\n  schritte++;\n}\nconsole.log(schritte);`,
  check: `(logs) => logs.includes("111") ? null : "Die richtige Anzahl an Schritten wurde nicht ausgegeben."`
},
{
  chapter: "4 · Funktionen", title: "Eigene Funktionen",
  text: `<p>Eine <b>Funktion</b> fasst Code unter einem Namen zusammen. Sie bekommt <b>Parameter</b> und gibt mit <code>return</code> ein Ergebnis zurück.</p>
  <pre><code>function quadrat(x) {
  return x * x;
}
console.log(quadrat(5)); // 25

// Kurzschreibweise (Pfeilfunktion):
const doppelt = (x) => x * 2;</code></pre>
  <p>Gute Funktionen machen <b>eine</b> Sache und haben einen sprechenden Namen.</p>`,
  task: `Schreibe eine Funktion <code>celsiusZuFahrenheit(c)</code>, die die Temperatur umrechnet: <code>F = C · 9/5 + 32</code>.`,
  hints: ["function celsiusZuFahrenheit(c) { return ...; }"],
  starter: `\n\nconsole.log(celsiusZuFahrenheit(100)); // 212\n`,
  solution: `function celsiusZuFahrenheit(c) {\n  return c * 9 / 5 + 32;\n}\n\nconsole.log(celsiusZuFahrenheit(100));`,
  check: `(logs) => {
    if (typeof celsiusZuFahrenheit !== "function") return "Die Funktion celsiusZuFahrenheit fehlt.";
    for (const [c, f] of [[0,32],[100,212],[-40,-40],[37,98.6]]) {
      const r = celsiusZuFahrenheit(c);
      if (typeof r !== "number" || Math.abs(r - f) > 1e-9) return \`celsiusZuFahrenheit(\${c}) ergibt \${r}, erwartet \${f}. Hast du return vergessen?\`;
    }
    return null; }`
},
{
  chapter: "4 · Funktionen", title: "FizzBuzz",
  text: `<p>Ein Klassiker aus Bewerbungsgesprächen – er kombiniert Schleifen, Bedingungen und den Rest-Operator.</p>
  <p>Wichtig ist die <b>Reihenfolge</b> der Prüfungen: Was durch 15 teilbar ist, ist auch durch 3 und 5 teilbar. Welche Prüfung muss also zuerst kommen?</p>`,
  task: `Schreibe <code>fizzBuzz(n)</code>, die einen String zurückgibt: <code>"FizzBuzz"</code> wenn n durch 3 und 5 teilbar ist, <code>"Fizz"</code> wenn nur durch 3, <code>"Buzz"</code> wenn nur durch 5, sonst die Zahl als String (z. B. <code>"7"</code>). Gib danach die Ergebnisse für 1 bis 15 aus.`,
  hints: ["Prüfe n % 15 === 0 zuerst.", "Eine Zahl wird mit String(n) zum Text."],
  starter: `function fizzBuzz(n) {\n  \n}\n\nfor (let i = 1; i <= 15; i++) {\n  console.log(fizzBuzz(i));\n}\n`,
  solution: `function fizzBuzz(n) {\n  if (n % 15 === 0) return "FizzBuzz";\n  if (n % 3 === 0) return "Fizz";\n  if (n % 5 === 0) return "Buzz";\n  return String(n);\n}\n\nfor (let i = 1; i <= 15; i++) {\n  console.log(fizzBuzz(i));\n}`,
  check: `(logs) => {
    if (typeof fizzBuzz !== "function") return "Die Funktion fizzBuzz fehlt.";
    for (let i = 1; i <= 100; i++) {
      const e = i % 15 === 0 ? "FizzBuzz" : i % 3 === 0 ? "Fizz" : i % 5 === 0 ? "Buzz" : String(i);
      const r = fizzBuzz(i);
      if (r !== e) return \`fizzBuzz(\${i}) ergibt \${JSON.stringify(r)}, erwartet "\${e}".\`;
    }
    return null; }`
},
{
  chapter: "5 · Datenstrukturen", title: "Arrays",
  text: `<p>Ein <b>Array</b> ist eine geordnete Liste. Die Zählung beginnt bei <b>0</b>!</p>
  <pre><code>const obst = ["Apfel", "Birne", "Kiwi"];
console.log(obst[0]);      // Apfel
console.log(obst.length);  // 3
obst.push("Mango");        // hinten anfügen

for (const sorte of obst) {
  console.log(sorte);
}</code></pre>`,
  task: `Schreibe <code>groesste(zahlen)</code>, die die größte Zahl eines Arrays zurückgibt – <b>ohne</b> <code>Math.max</code>. Das Array ist nie leer und kann auch negative Zahlen enthalten.`,
  hints: ["Merke dir zuerst zahlen[0] als bisher größte Zahl.", "Gehe dann alle Zahlen durch und ersetze den Merker, wenn eine größer ist."],
  starter: `function groesste(zahlen) {\n  \n}\n\nconsole.log(groesste([3, 9, 2, 7])); // 9\n`,
  solution: `function groesste(zahlen) {\n  let max = zahlen[0];\n  for (const z of zahlen) {\n    if (z > max) max = z;\n  }\n  return max;\n}\n\nconsole.log(groesste([3, 9, 2, 7]));`,
  check: `(logs) => {
    if (typeof groesste !== "function") return "Die Funktion groesste fehlt.";
    if (/Math\\.max/.test(__code)) return "Bitte ohne Math.max lösen – du lernst mehr dabei!";
    for (const [a, e] of [[[3,9,2,7],9],[[-5,-2,-9],-2],[[42],42],[[1,1,1],1]]) {
      const r = groesste(a.slice());
      if (r !== e) return \`groesste([\${a}]) ergibt \${r}, erwartet \${e}. Denk an negative Zahlen!\`;
    }
    return null; }`
},
{
  chapter: "5 · Datenstrukturen", title: "Objekte",
  text: `<p>Ein <b>Objekt</b> speichert zusammengehörige Werte unter Namen (Schlüsseln):</p>
  <pre><code>const schueler = { name: "Lena", klasse: 9, noten: [2, 1, 3] };
console.log(schueler.name);       // Lena
schueler.klasse = 10;              // ändern
console.log(schueler.noten.length); // 3</code></pre>
  <p>Arrays von Objekten sind sehr häufig – so sehen fast alle Daten aus, die Programme verarbeiten.</p>`,
  task: `Schreibe <code>durchschnitt(schueler)</code>, die den Notendurchschnitt des Arrays <code>schueler.noten</code> zurückgibt.`,
  hints: ["Summiere alle Noten in einer Schleife.", "Teile die Summe durch schueler.noten.length."],
  starter: `function durchschnitt(schueler) {\n  \n}\n\nconst lena = { name: "Lena", noten: [2, 1, 3] };\nconsole.log(durchschnitt(lena)); // 2\n`,
  solution: `function durchschnitt(schueler) {\n  let summe = 0;\n  for (const n of schueler.noten) summe += n;\n  return summe / schueler.noten.length;\n}\n\nconst lena = { name: "Lena", noten: [2, 1, 3] };\nconsole.log(durchschnitt(lena));`,
  check: `(logs) => {
    if (typeof durchschnitt !== "function") return "Die Funktion durchschnitt fehlt.";
    for (const [n, e] of [[[2,1,3],2],[[1,2],1.5],[[4],4],[[1,2,2,3],2]]) {
      const r = durchschnitt({ name: "Test", noten: n });
      if (typeof r !== "number" || Math.abs(r - e) > 1e-9) return \`Für Noten [\${n}] kommt \${r} heraus, erwartet \${e}.\`;
    }
    return null; }`
},
{
  chapter: "5 · Datenstrukturen", title: "map, filter, reduce",
  text: `<p>Arrays haben eingebaute Methoden, die eine Funktion auf jedes Element anwenden:</p>
  <pre><code>const zahlen = [1, 2, 3, 4, 5, 6];
zahlen.map(x => x * 10);         // [10, 20, 30, 40, 50, 60]
zahlen.filter(x => x % 2 === 0); // [2, 4, 6]
zahlen.reduce((s, x) => s + x, 0); // 21</code></pre>
  <p>So schreibt man kurzen, gut lesbaren Code ohne eigene Schleifen.</p>`,
  task: `Schreibe <code>summeGeraderQuadrate(zahlen)</code>: Nimm nur die geraden Zahlen, quadriere sie und gib die Summe zurück. Benutze <code>filter</code>, <code>map</code> und <code>reduce</code>.`,
  hints: ["zahlen.filter(...).map(...).reduce(...)", "reduce((summe, x) => summe + x, 0)"],
  starter: `function summeGeraderQuadrate(zahlen) {\n  \n}\n\nconsole.log(summeGeraderQuadrate([1, 2, 3, 4])); // 4 + 16 = 20\n`,
  solution: `function summeGeraderQuadrate(zahlen) {\n  return zahlen\n    .filter(x => x % 2 === 0)\n    .map(x => x * x)\n    .reduce((s, x) => s + x, 0);\n}\n\nconsole.log(summeGeraderQuadrate([1, 2, 3, 4]));`,
  check: `(logs) => {
    if (typeof summeGeraderQuadrate !== "function") return "Die Funktion summeGeraderQuadrate fehlt.";
    for (const [a, e] of [[[1,2,3,4],20],[[],0],[[1,3,5],0],[[-2,10],104]]) {
      const r = summeGeraderQuadrate(a);
      if (r !== e) return \`summeGeraderQuadrate([\${a}]) ergibt \${r}, erwartet \${e}.\`;
    }
    if (!/\\.filter\\(/.test(__code) || !/\\.map\\(/.test(__code) || !/\\.reduce\\(/.test(__code)) return "Richtig gerechnet! Versuch es jetzt noch mit filter, map und reduce.";
    return null; }`
},
{
  chapter: "6 · Profi-Themen", title: "Rekursion",
  text: `<p>Eine Funktion, die sich selbst aufruft, heißt <b>rekursiv</b>. Sie braucht immer einen <b>Abbruchfall</b>.</p>
  <pre><code>function countdown(n) {
  if (n === 0) {          // Abbruchfall
    console.log("Start!");
    return;
  }
  console.log(n);
  countdown(n - 1);        // kleineres Problem
}</code></pre>`,
  task: `Schreibe <code>fib(n)</code> rekursiv: <code>fib(0) = 0</code>, <code>fib(1) = 1</code>, und sonst <code>fib(n) = fib(n-1) + fib(n-2)</code>.`,
  hints: ["if (n < 2) return n;", "Sonst: return fib(n - 1) + fib(n - 2);"],
  starter: `function fib(n) {\n  \n}\n\nconsole.log(fib(10)); // 55\n`,
  solution: `function fib(n) {\n  if (n < 2) return n;\n  return fib(n - 1) + fib(n - 2);\n}\n\nconsole.log(fib(10));`,
  check: `(logs) => {
    if (typeof fib !== "function") return "Die Funktion fib fehlt.";
    const e = [0,1,1,2,3,5,8,13,21,34,55,89,144];
    for (let i = 0; i < e.length; i++) if (fib(i) !== e[i]) return \`fib(\${i}) ergibt \${fib(i)}, erwartet \${e[i]}.\`;
    if (!/fib\\s*\\([^)]*\\)[\\s\\S]*fib\\s*\\(/.test(__code.replace(/console\\.log\\(fib\\([^)]*\\)\\)/g, ""))) return "Richtig! Aber versuch es mit Rekursion – fib soll sich selbst aufrufen.";
    return null; }`
},
{
  chapter: "6 · Profi-Themen", title: "Abschlussprojekt: Palindrom",
  text: `<p>Ein <b>Palindrom</b> liest sich vorwärts wie rückwärts: „Anna“, „Reliefpfeiler“, „Ein Esel lese nie“.</p>
  <p>Zerlege das Problem in Schritte – so arbeiten echte Programmierer:</p>
  <ol><li>Alles klein schreiben.</li><li>Alles entfernen, was kein Buchstabe ist (Leerzeichen, Satzzeichen).</li><li>Mit der umgedrehten Version vergleichen.</li></ol>
  <p>Hilfreich: <code>text.split("")</code> macht ein Array aus Buchstaben, <code>.reverse()</code> dreht ein Array um, <code>.join("")</code> macht wieder einen String daraus. Nur Buchstaben behältst du mit <code>text.replace(/[^a-zäöüß]/g, "")</code>.</p>`,
  task: `Schreibe <code>istPalindrom(text)</code>, die <code>true</code> oder <code>false</code> zurückgibt. Groß-/Kleinschreibung, Leerzeichen und Satzzeichen sollen keine Rolle spielen.`,
  hints: ["const sauber = text.toLowerCase().replace(/[^a-zäöüß]/g, \"\");", "return sauber === sauber.split(\"\").reverse().join(\"\");"],
  starter: `function istPalindrom(text) {\n  \n}\n\nconsole.log(istPalindrom("Ein Esel lese nie!")); // true\nconsole.log(istPalindrom("Hallo"));              // false\n`,
  solution: `function istPalindrom(text) {\n  const sauber = text.toLowerCase().replace(/[^a-zäöüß]/g, "");\n  return sauber === sauber.split("").reverse().join("");\n}\n\nconsole.log(istPalindrom("Ein Esel lese nie!"));\nconsole.log(istPalindrom("Hallo"));`,
  check: `(logs) => {
    if (typeof istPalindrom !== "function") return "Die Funktion istPalindrom fehlt.";
    const t = [["Anna",true],["Reliefpfeiler",true],["Ein Esel lese nie!",true],["Hallo",false],["Lagerregal",true],["Programm",false],["Nie, Amalie, nie!",false],["Erika feuert nur untreue Fakire",true]];
    for (const [s, e] of t) { const r = istPalindrom(s); if (r !== e) return \`istPalindrom("\${s}") ergibt \${r}, erwartet \${e}.\`; }
    return null; }`
}
]
});
