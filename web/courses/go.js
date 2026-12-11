(window.COURSES = window.COURSES || []).push({
  id: "go", name: "Go", icon: "🐹", color: "#00add8", runner: "wandbox", language: "Go",
  blurb: "Von Google. Einfach, schnell und ideal für Server, Cloud und Kommandozeilen-Tools.",
  lessons: {
    hallo: {
      text: `<p>Jedes Go-Programm gehört zu einem Paket, das ausführbare heißt <code>main</code>. Ausgaben machst du mit dem Paket <code>fmt</code>:</p>
<pre><code>package main

import "fmt"

func main() {
    fmt.Println("Guten Morgen!")
}</code></pre>`,
      starter: `package main\n\nimport "fmt"\n\nfunc main() {\n\t\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc main() {\n\tfmt.Println("Hallo Welt")\n}`,
      hints: ["fmt.Println(\"Hallo Welt\")"]
    },
    variablen: {
      text: `<p>Mit <code>:=</code> legst du eine Variable an, Go erkennt den Typ selbst. Ausführlich geht es mit <code>var</code>:</p>
<pre><code>name := "Mia"        // string
var alter int = 15
groesse := 1.72      // float64</code></pre>
<p><code>fmt.Println</code> setzt zwischen mehrere Werte automatisch ein Leerzeichen. <code>fmt.Printf</code> arbeitet mit Platzhaltern wie <code>%s</code>, <code>%d</code> und <code>%v</code> (beliebiger Wert).</p>
<p>Achtung: Go meldet einen <b>Fehler</b>, wenn du eine Variable anlegst, aber nie benutzt.</p>`,
      starter: `package main\n\nimport "fmt"\n\nfunc main() {\n\t\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc main() {\n\tname := "Mia"\n\talter := 15\n\tfmt.Printf("%s ist %d Jahre alt.\\n", name, alter)\n}`,
      hints: ["name := \"Mia\" und alter := 15", "fmt.Printf(\"%s ist %d Jahre alt.\\n\", name, alter)"]
    },
    rechnen: {
      text: `<pre><code>fmt.Println(7 / 2)    // 3
fmt.Println(7 % 2)    // 1
fmt.Println(7.0 / 2)  // 3.5</code></pre>`,
      starter: `package main\n\nimport "fmt"\n\nfunc main() {\n\tbreite := 12\n\thoehe := 7\n\t\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc main() {\n\tbreite := 12\n\thoehe := 7\n\tfmt.Println(breite * hoehe)\n\tfmt.Println(2 * (breite + hoehe))\n}`,
      hints: ["fmt.Println(breite * hoehe)"]
    },
    eingabe: {
      text: `<p><code>fmt.Scan</code> liest durch Leerzeichen getrennte Werte. Du übergibst die <b>Adressen</b> der Variablen mit <code>&amp;</code>:</p>
<pre><code>var a, b int
fmt.Scan(&amp;a, &amp;b)</code></pre>`,
      starter: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar a, b int\n\tfmt.Scan(&a, &b)\n\t\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar a, b int\n\tfmt.Scan(&a, &b)\n\tfmt.Println(a + b)\n}`,
      hints: ["fmt.Println(a + b)"]
    },
    ifelse: {
      text: `<p>In Go stehen um die Bedingung <b>keine</b> Klammern, die geschweiften Klammern sind aber Pflicht:</p>
<pre><code>if temperatur > 25 {
    fmt.Println("Freibad!")
} else if temperatur > 15 {
    fmt.Println("Schön draußen.")
} else {
    fmt.Println("Jacke an.")
}</code></pre>`,
      starter: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar punkte int\n\tfmt.Scan(&punkte)\n\t\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar punkte int\n\tfmt.Scan(&punkte)\n\tif punkte >= 50 {\n\t\tfmt.Println("bestanden")\n\t} else {\n\t\tfmt.Println("nicht bestanden")\n\t}\n}`,
      hints: ["if punkte >= 50 { ... } else { ... }"]
    },
    schleifen: {
      text: `<p>Go hat nur <b>eine</b> Schleife: <code>for</code>. Sie kann aber alles:</p>
<pre><code>for i := 1; i &lt;= 5; i++ {
    fmt.Println(i)
}

z := 3
for z &gt; 0 {      // wie while
    fmt.Println(z)
    z--
}</code></pre>`,
      starter: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar n int\n\tfmt.Scan(&n)\n\tsumme := 0\n\t\n\tfmt.Println(summe)\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar n int\n\tfmt.Scan(&n)\n\tsumme := 0\n\tfor i := 1; i <= n; i++ {\n\t\tsumme += i\n\t}\n\tfmt.Println(summe)\n}`,
      hints: ["for i := 1; i <= n; i++ { summe += i }"]
    },
    funktionen: {
      text: `<p>Bei Go steht der Typ <b>hinter</b> dem Namen – auch der Rückgabetyp:</p>
<pre><code>func quadrat(x int) int {
    return x * x
}</code></pre>`,
      starter: `package main\n\nimport "fmt"\n\nfunc istSchaltjahr(jahr int) bool {\n\treturn false // ändere diese Zeile\n}\n\nfunc main() {\n\tvar jahr int\n\tfmt.Scan(&jahr)\n\tif istSchaltjahr(jahr) {\n\t\tfmt.Println("Schaltjahr")\n\t} else {\n\t\tfmt.Println("kein Schaltjahr")\n\t}\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc istSchaltjahr(jahr int) bool {\n\treturn (jahr%4 == 0 && jahr%100 != 0) || jahr%400 == 0\n}\n\nfunc main() {\n\tvar jahr int\n\tfmt.Scan(&jahr)\n\tif istSchaltjahr(jahr) {\n\t\tfmt.Println("Schaltjahr")\n\t} else {\n\t\tfmt.Println("kein Schaltjahr")\n\t}\n}`,
      hints: ["return (jahr%4 == 0 && jahr%100 != 0) || jahr%400 == 0"]
    },
    arrays: {
      text: `<p>In Go benutzt man meist <b>Slices</b> – flexible Arrays:</p>
<pre><code>zahlen := make([]int, 3)  // [0 0 0]
zahlen[0] = 5
zahlen = append(zahlen, 8)
fmt.Println(len(zahlen))  // 4

for i, z := range zahlen {   // Index und Wert
    fmt.Println(i, z)
}</code></pre>
<p>Brauchst du den Index nicht, schreibst du <code>_</code> statt <code>i</code>.</p>`,
      starter: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar n int\n\tfmt.Scan(&n)\n\tzahlen := make([]int, n)\n\tfor i := 0; i < n; i++ {\n\t\tfmt.Scan(&zahlen[i])\n\t}\n\t\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar n int\n\tfmt.Scan(&n)\n\tzahlen := make([]int, n)\n\tfor i := 0; i < n; i++ {\n\t\tfmt.Scan(&zahlen[i])\n\t}\n\tgroesste := zahlen[0]\n\tfor _, z := range zahlen {\n\t\tif z > groesste {\n\t\t\tgroesste = z\n\t\t}\n\t}\n\tfmt.Println(groesste)\n}`,
      hints: ["groesste := zahlen[0]", "for _, z := range zahlen { if z > groesste { groesste = z } }"]
    },
    strings: {
      text: `<p>Ein String besteht in Go aus Bytes. Für Wörter aus normalen Buchstaben (ohne Umlaute) kannst du direkt mit Index und <code>len</code> arbeiten:</p>
<pre><code>wort := "Hallo"
fmt.Println(len(wort))           // 5
fmt.Println(string(wort[0]))     // H</code></pre>
<p><code>wort[i]</code> ist ein einzelnes Byte – mit <code>string(...)</code> wird wieder Text daraus.</p>`,
      starter: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar wort string\n\tfmt.Scan(&wort)\n\t\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar wort string\n\tfmt.Scan(&wort)\n\trueckwaerts := ""\n\tfor i := len(wort) - 1; i >= 0; i-- {\n\t\trueckwaerts += string(wort[i])\n\t}\n\tfmt.Println(rueckwaerts)\n\tfmt.Println(len(wort))\n}`,
      hints: ["for i := len(wort) - 1; i >= 0; i--", "rueckwaerts += string(wort[i])"]
    },
    fizzbuzz: {
      text: `<p>Go hat ein praktisches <code>switch</code> ohne Ausdruck, das wie eine if-else-Kette funktioniert:</p>
<pre><code>switch {
case x &gt; 10:
    fmt.Println("groß")
default:
    fmt.Println("klein")
}</code></pre>`,
      starter: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar n int\n\tfmt.Scan(&n)\n\tfor i := 1; i <= n; i++ {\n\t\t\n\t}\n}\n`,
      solution: `package main\n\nimport "fmt"\n\nfunc main() {\n\tvar n int\n\tfmt.Scan(&n)\n\tfor i := 1; i <= n; i++ {\n\t\tswitch {\n\t\tcase i%15 == 0:\n\t\t\tfmt.Println("FizzBuzz")\n\t\tcase i%3 == 0:\n\t\t\tfmt.Println("Fizz")\n\t\tcase i%5 == 0:\n\t\t\tfmt.Println("Buzz")\n\t\tdefault:\n\t\t\tfmt.Println(i)\n\t\t}\n\t}\n}`,
      hints: ["Prüfe i%15 == 0 zuerst."]
    },
    primzahlen: {
      text: `<p>Mit dem Paket <code>strings</code> kannst du eine Liste von Texten verbinden: <code>strings.Join(liste, " ")</code>. Zahlen wandelst du mit <code>strconv.Itoa(z)</code> in Text um.</p>`,
      starter: `package main\n\nimport (\n\t"fmt"\n\t"strconv"\n\t"strings"\n)\n\nfunc istPrim(z int) bool {\n\treturn false // ändere das\n}\n\nfunc main() {\n\tvar n int\n\tfmt.Scan(&n)\n\tteile := []string{}\n\t_ = strconv.Itoa\n\t\n\tfmt.Println(strings.Join(teile, " "))\n}\n`,
      solution: `package main\n\nimport (\n\t"fmt"\n\t"strconv"\n\t"strings"\n)\n\nfunc istPrim(z int) bool {\n\tif z < 2 {\n\t\treturn false\n\t}\n\tfor t := 2; t*t <= z; t++ {\n\t\tif z%t == 0 {\n\t\t\treturn false\n\t\t}\n\t}\n\treturn true\n}\n\nfunc main() {\n\tvar n int\n\tfmt.Scan(&n)\n\tteile := []string{}\n\tfor z := 2; z <= n; z++ {\n\t\tif istPrim(z) {\n\t\t\tteile = append(teile, strconv.Itoa(z))\n\t\t}\n\t}\n\tfmt.Println(strings.Join(teile, " "))\n}`,
      hints: ["istPrim: for t := 2; t*t <= z; t++ { if z%t == 0 { return false } }", "teile = append(teile, strconv.Itoa(z))"]
    }
  }
});
