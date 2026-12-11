/*
 * Gemeinsamer Lehrplan für alle kompilierten bzw. "klassischen" Sprachen.
 * Jede Lektion legt Thema, Aufgabe und Tests fest (Eingabe -> erwartete Ausgabe).
 * Die sprachspezifischen Erklärungen, Startcodes und Lösungen stehen in den
 * einzelnen Kursdateien (python.js, c.js, ...).
 */
window.CURRICULUM = [
  {
    id: "hallo", chapter: "1 · Grundlagen", title: "Hallo Welt",
    task: `Gib genau den Text <code>Hallo Welt</code> aus.`,
    tests: [{ in: "", out: "Hallo Welt" }]
  },
  {
    id: "variablen", chapter: "1 · Grundlagen", title: "Variablen",
    task: `Lege eine Variable <code>name</code> mit dem Wert <code>Mia</code> und eine Variable <code>alter</code> mit dem Wert <code>15</code> an. Gib dann mit diesen Variablen genau diesen Satz aus:<br><code>Mia ist 15 Jahre alt.</code>`,
    tests: [{ in: "", out: "Mia ist 15 Jahre alt." }],
    mustContain: [/15/, /Mia/]
  },
  {
    id: "rechnen", chapter: "1 · Grundlagen", title: "Rechnen",
    task: `Ein Rechteck ist <code>12</code> breit und <code>7</code> hoch. Berechne im Programm die <b>Fläche</b> (Breite · Höhe) und den <b>Umfang</b> (2 · (Breite + Höhe)). Gib zuerst die Fläche und in der nächsten Zeile den Umfang aus.`,
    tests: [{ in: "", out: "84\n38" }],
    forbid: [/84|38/]
  },
  {
    id: "eingabe", chapter: "2 · Ein- und Ausgabe", title: "Eingaben lesen",
    task: `Lies zwei ganze Zahlen ein (sie stehen in einer Zeile, getrennt durch ein Leerzeichen) und gib ihre <b>Summe</b> aus.<br>Beispiel: Eingabe <code>3 4</code> → Ausgabe <code>7</code>`,
    tests: [{ in: "3 4", out: "7" }, { in: "-5 10", out: "5" }, { in: "1000000 2000000", out: "3000000" }]
  },
  {
    id: "ifelse", chapter: "2 · Ein- und Ausgabe", title: "Entscheidungen: if / else",
    task: `Lies eine Punktzahl ein. Gib <code>bestanden</code> aus, wenn sie mindestens 50 ist, sonst <code>nicht bestanden</code>.`,
    tests: [{ in: "72", out: "bestanden" }, { in: "49", out: "nicht bestanden" }, { in: "50", out: "bestanden" }, { in: "0", out: "nicht bestanden" }]
  },
  {
    id: "schleifen", chapter: "3 · Wiederholungen", title: "Schleifen",
    task: `Lies eine Zahl <code>n</code> ein und berechne mit einer <b>Schleife</b> die Summe <code>1 + 2 + … + n</code>. Gib die Summe aus.<br>Beispiel: <code>10</code> → <code>55</code>`,
    tests: [{ in: "10", out: "55" }, { in: "100", out: "5050" }, { in: "1", out: "1" }, { in: "0", out: "0" }]
  },
  {
    id: "funktionen", chapter: "3 · Wiederholungen", title: "Funktionen",
    task: `Schreibe eine <b>Funktion</b>, die prüft, ob ein Jahr ein Schaltjahr ist: Es muss durch 4 teilbar sein, aber nicht durch 100 – außer es ist durch 400 teilbar.<br>Lies ein Jahr ein und gib <code>Schaltjahr</code> oder <code>kein Schaltjahr</code> aus.`,
    tests: [{ in: "2024", out: "Schaltjahr" }, { in: "2023", out: "kein Schaltjahr" }, { in: "1900", out: "kein Schaltjahr" }, { in: "2000", out: "Schaltjahr" }]
  },
  {
    id: "arrays", chapter: "4 · Daten", title: "Arrays & Listen",
    task: `In der ersten Zeile steht, wie viele Zahlen kommen (<code>n</code>), in der zweiten Zeile stehen die <code>n</code> Zahlen. Speichere sie in einem Array bzw. einer Liste und gib die <b>größte</b> Zahl aus. Achtung: Es können auch negative Zahlen vorkommen!`,
    tests: [{ in: "4\n3 9 2 7", out: "9" }, { in: "3\n-5 -2 -9", out: "-2" }, { in: "1\n42", out: "42" }, { in: "5\n1 1 8 1 8", out: "8" }]
  },
  {
    id: "strings", chapter: "4 · Daten", title: "Texte (Strings)",
    task: `Lies ein Wort ein. Gib es zuerst <b>rückwärts</b> aus und in der nächsten Zeile seine <b>Länge</b>.<br>Beispiel: <code>Hallo</code> → <code>ollaH</code> und <code>5</code>`,
    tests: [{ in: "Hallo", out: "ollaH\n5" }, { in: "Programmieren", out: "nereimmargorP\n13" }, { in: "a", out: "a\n1" }]
  },
  {
    id: "fizzbuzz", chapter: "5 · Projekte", title: "FizzBuzz",
    task: `Lies <code>n</code> ein und gib für jede Zahl von 1 bis n eine Zeile aus: <code>FizzBuzz</code>, wenn die Zahl durch 3 <b>und</b> 5 teilbar ist, <code>Fizz</code>, wenn nur durch 3, <code>Buzz</code>, wenn nur durch 5 – sonst die Zahl selbst.`,
    tests: [
      { in: "15", out: "1\n2\nFizz\n4\nBuzz\nFizz\n7\n8\nFizz\nBuzz\n11\nFizz\n13\n14\nFizzBuzz" },
      { in: "5", out: "1\n2\nFizz\n4\nBuzz" },
      { in: "1", out: "1" }
    ]
  },
  {
    id: "primzahlen", chapter: "5 · Projekte", title: "Abschluss: Primzahlen",
    task: `Lies <code>n</code> ein (n ≥ 2) und gib alle <b>Primzahlen</b> von 2 bis n in <b>einer</b> Zeile aus, getrennt durch Leerzeichen.<br>Eine Primzahl ist nur durch 1 und sich selbst teilbar.<br>Beispiel: <code>20</code> → <code>2 3 5 7 11 13 17 19</code>`,
    tests: [{ in: "20", out: "2 3 5 7 11 13 17 19" }, { in: "2", out: "2" }, { in: "50", out: "2 3 5 7 11 13 17 19 23 29 31 37 41 43 47" }]
  }
];

/* Gemeinsame Erklärtexte zu den Konzepten (sprachunabhängig). */
window.CONCEPTS = {
  hallo: `<p>Ein Programm ist eine Folge von Anweisungen, die der Computer der Reihe nach ausführt. Das allererste Programm in jeder Sprache gibt traditionell „Hallo Welt“ aus.</p>`,
  variablen: `<p>Eine <b>Variable</b> ist ein benannter Speicherplatz für einen Wert. Jeder Wert hat einen <b>Datentyp</b>: ganze Zahlen, Kommazahlen, Texte (Strings), Wahrheitswerte (true/false) …</p>`,
  rechnen: `<p>Programme rechnen mit <code>+ - * /</code>. Der Operator <code>%</code> liefert den <b>Rest</b> einer Division (<code>7 % 3</code> ist <code>1</code>). Es gilt Punkt vor Strich, Klammern ändern die Reihenfolge.</p><p>Achtung: Bei ganzen Zahlen ist <code>7 / 2</code> in vielen Sprachen <code>3</code> – der Rest wird abgeschnitten!</p>`,
  eingabe: `<p>Programme werden erst richtig nützlich, wenn sie mit <b>Eingaben</b> arbeiten. Im Feld „Eingabe“ unter dem Code kannst du eintragen, was dein Programm lesen soll. Beim <b>Prüfen</b> testet die App dein Programm mit mehreren verschiedenen Eingaben.</p><p>Wichtig: Gib beim Einlesen keinen eigenen Hinweistext wie „Zahl eingeben:“ aus – die Ausgabe muss genau stimmen.</p>`,
  ifelse: `<p>Mit <code>if</code> führt ein Programm Code nur aus, wenn eine <b>Bedingung</b> wahr ist; <code>else</code> ist der „sonst“-Fall. Vergleiche: <code>==</code> gleich, <code>!=</code> ungleich, <code>&lt; &gt; &lt;= &gt;=</code>.</p><p>Bedingungen lassen sich verknüpfen: <b>UND</b> (beide wahr), <b>ODER</b> (mindestens eine wahr), <b>NICHT</b> (umkehren).</p>`,
  schleifen: `<p>Eine <b>Schleife</b> wiederholt Code. Die <code>for</code>-Schleife eignet sich, wenn man die Anzahl der Durchläufe kennt, die <code>while</code>-Schleife, solange eine Bedingung gilt.</p><p>Ein typisches Muster: Vor der Schleife eine Variable <code>summe = 0</code> anlegen und in jedem Durchlauf etwas dazuzählen.</p>`,
  funktionen: `<p>Eine <b>Funktion</b> fasst Code unter einem Namen zusammen. Sie bekommt <b>Parameter</b> (Eingaben) und gibt mit <code>return</code> ein Ergebnis zurück. So kannst du Code wiederverwenden und große Probleme in kleine Teile zerlegen.</p><p>Tipp: „Durch 4 teilbar“ prüfst du mit dem Rest-Operator: <code>jahr % 4 == 0</code>.</p>`,
  arrays: `<p>Ein <b>Array</b> (oder eine Liste) speichert viele Werte unter einem Namen. Auf die einzelnen Elemente greifst du über ihre Position (den <b>Index</b>) zu – die Zählung beginnt bei <b>0</b>!</p><p>Idee für das Maximum: Merke dir das erste Element als „bisher größtes“ und gehe dann alle Elemente durch.</p>`,
  strings: `<p>Ein <b>String</b> ist eine Folge von Zeichen. Wie bei Arrays kannst du über den Index auf einzelne Zeichen zugreifen und mit einer Schleife darüberlaufen – auch rückwärts.</p>`,
  fizzbuzz: `<p>FizzBuzz ist ein Klassiker aus Bewerbungsgesprächen. Er kombiniert Schleife, Bedingungen und den Rest-Operator.</p><p>Wichtig ist die <b>Reihenfolge</b>: Eine Zahl, die durch 15 teilbar ist, ist auch durch 3 teilbar. Welche Prüfung muss also zuerst kommen?</p>`,
  primzahlen: `<p>Jetzt kombinierst du alles: Schleifen, Bedingungen, Funktionen. Zerlege das Problem:</p><ol><li>Schreibe eine Funktion <b>istPrim(z)</b>: Prüfe alle Teiler von 2 bis z−1 (schneller: nur bis √z). Findest du einen, ist z keine Primzahl.</li><li>Gehe alle Zahlen von 2 bis n durch und sammle die Primzahlen.</li><li>Gib sie mit Leerzeichen getrennt aus.</li></ol>`
};
