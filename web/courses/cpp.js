(window.COURSES = window.COURSES || []).push({
  id: "cpp", name: "C++", icon: "🚀", color: "#00599c", runner: "wandbox", language: "C++",
  blurb: "Schnell und mächtig. Spiele-Engines, Browser, Grafik und alles, wo Leistung zählt.",
  lessons: {
    hallo: {
      text: `<p>In C++ gibst du mit <code>std::cout</code> und dem Operator <code>&lt;&lt;</code> etwas aus. <code>std::endl</code> oder <code>"\\n"</code> beendet die Zeile.</p>
<pre><code>#include &lt;iostream&gt;

int main() {
    std::cout &lt;&lt; "Guten Morgen!" &lt;&lt; std::endl;
    return 0;
}</code></pre>
<p>Das Programm startet immer in der Funktion <code>main</code>.</p>`,
      starter: `#include <iostream>\n\nint main() {\n    \n    return 0;\n}\n`,
      solution: `#include <iostream>\n\nint main() {\n    std::cout << "Hallo Welt" << std::endl;\n    return 0;\n}`,
      hints: ["std::cout << \"Hallo Welt\" << std::endl;"]
    },
    variablen: {
      text: `<p>Jede Variable hat einen festen Typ. Für Texte gibt es <code>std::string</code>:</p>
<pre><code>#include &lt;string&gt;

int alter = 15;
double groesse = 1.72;
bool mag_pizza = true;
std::string name = "Mia";

std::cout &lt;&lt; name &lt;&lt; " mag Pizza" &lt;&lt; "\\n";</code></pre>
<p>Mit <code>&lt;&lt;</code> kannst du beliebig viele Teile hintereinander ausgeben.</p>`,
      starter: `#include <iostream>\n#include <string>\n\nint main() {\n    \n    return 0;\n}\n`,
      solution: `#include <iostream>\n#include <string>\n\nint main() {\n    std::string name = "Mia";\n    int alter = 15;\n    std::cout << name << " ist " << alter << " Jahre alt." << std::endl;\n    return 0;\n}`,
      hints: ["std::string name = \"Mia\"; int alter = 15;", "std::cout << name << \" ist \" << alter << \" Jahre alt.\" << std::endl;"]
    },
    rechnen: {
      text: `<p>Wie in C gilt: <code>int / int</code> ergibt wieder einen <code>int</code>.</p>
<pre><code>std::cout &lt;&lt; 7 / 2 &lt;&lt; "\\n";    // 3
std::cout &lt;&lt; 7 % 2 &lt;&lt; "\\n";    // 1
std::cout &lt;&lt; 7.0 / 2 &lt;&lt; "\\n";  // 3.5</code></pre>`,
      starter: `#include <iostream>\n\nint main() {\n    int breite = 12;\n    int hoehe = 7;\n    \n    return 0;\n}\n`,
      solution: `#include <iostream>\n\nint main() {\n    int breite = 12;\n    int hoehe = 7;\n    std::cout << breite * hoehe << "\\n";\n    std::cout << 2 * (breite + hoehe) << "\\n";\n    return 0;\n}`,
      hints: ["std::cout << breite * hoehe << \"\\n\";"]
    },
    eingabe: {
      text: `<p>Eingaben liest du mit <code>std::cin</code> und dem Operator <code>&gt;&gt;</code>. Leerzeichen und Zeilenumbrüche trennen die Werte automatisch:</p>
<pre><code>int a, b;
std::cin &gt;&gt; a &gt;&gt; b;</code></pre>`,
      starter: `#include <iostream>\n\nint main() {\n    int a, b;\n    std::cin >> a >> b;\n    \n    return 0;\n}\n`,
      solution: `#include <iostream>\n\nint main() {\n    int a, b;\n    std::cin >> a >> b;\n    std::cout << a + b << std::endl;\n    return 0;\n}`,
      hints: ["std::cout << a + b << std::endl;"]
    },
    ifelse: {
      text: `<pre><code>if (temperatur > 25) {
    std::cout &lt;&lt; "Freibad!\\n";
} else if (temperatur > 15) {
    std::cout &lt;&lt; "Schön draußen.\\n";
} else {
    std::cout &lt;&lt; "Jacke an.\\n";
}</code></pre>
<p>Verknüpfungen: <code>&amp;&amp;</code> (und), <code>||</code> (oder), <code>!</code> (nicht).</p>`,
      starter: `#include <iostream>\n\nint main() {\n    int punkte;\n    std::cin >> punkte;\n    \n    return 0;\n}\n`,
      solution: `#include <iostream>\n\nint main() {\n    int punkte;\n    std::cin >> punkte;\n    if (punkte >= 50) {\n        std::cout << "bestanden\\n";\n    } else {\n        std::cout << "nicht bestanden\\n";\n    }\n    return 0;\n}`,
      hints: ["if (punkte >= 50) { ... } else { ... }"]
    },
    schleifen: {
      text: `<pre><code>for (int i = 1; i &lt;= 5; i++) {
    std::cout &lt;&lt; i &lt;&lt; "\\n";
}

int z = 3;
while (z &gt; 0) {
    std::cout &lt;&lt; z-- &lt;&lt; "\\n";
}</code></pre>`,
      starter: `#include <iostream>\n\nint main() {\n    int n;\n    std::cin >> n;\n    int summe = 0;\n    \n    std::cout << summe << std::endl;\n    return 0;\n}\n`,
      solution: `#include <iostream>\n\nint main() {\n    int n;\n    std::cin >> n;\n    int summe = 0;\n    for (int i = 1; i <= n; i++) {\n        summe += i;\n    }\n    std::cout << summe << std::endl;\n    return 0;\n}`,
      hints: ["for (int i = 1; i <= n; i++) summe += i;"]
    },
    funktionen: {
      text: `<p>C++ hat den Typ <code>bool</code> mit den Werten <code>true</code> und <code>false</code>:</p>
<pre><code>bool ist_gerade(int x) {
    return x % 2 == 0;
}</code></pre>
<p>Funktionen müssen vor ihrem ersten Aufruf deklariert sein – schreibe sie also über <code>main</code>.</p>`,
      starter: `#include <iostream>\n\nbool ist_schaltjahr(int jahr) {\n    return false; // ändere diese Zeile\n}\n\nint main() {\n    int jahr;\n    std::cin >> jahr;\n    if (ist_schaltjahr(jahr)) {\n        std::cout << "Schaltjahr\\n";\n    } else {\n        std::cout << "kein Schaltjahr\\n";\n    }\n    return 0;\n}\n`,
      solution: `#include <iostream>\n\nbool ist_schaltjahr(int jahr) {\n    return (jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0;\n}\n\nint main() {\n    int jahr;\n    std::cin >> jahr;\n    if (ist_schaltjahr(jahr)) {\n        std::cout << "Schaltjahr\\n";\n    } else {\n        std::cout << "kein Schaltjahr\\n";\n    }\n    return 0;\n}`,
      hints: ["return (jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0;"]
    },
    arrays: {
      text: `<p>In modernem C++ nimmst du statt fester Arrays meist <code>std::vector</code> – eine Liste, die wachsen kann:</p>
<pre><code>#include &lt;vector&gt;

std::vector&lt;int&gt; zahlen(3);   // drei Elemente
zahlen[0] = 5;
zahlen.push_back(8);           // hinten anfügen
for (int z : zahlen) {         // "für jedes z in zahlen"
    std::cout &lt;&lt; z &lt;&lt; "\\n";
}</code></pre>`,
      starter: `#include <iostream>\n#include <vector>\n\nint main() {\n    int n;\n    std::cin >> n;\n    std::vector<int> zahlen(n);\n    for (int i = 0; i < n; i++) {\n        std::cin >> zahlen[i];\n    }\n    \n    return 0;\n}\n`,
      solution: `#include <iostream>\n#include <vector>\n\nint main() {\n    int n;\n    std::cin >> n;\n    std::vector<int> zahlen(n);\n    for (int i = 0; i < n; i++) {\n        std::cin >> zahlen[i];\n    }\n    int groesste = zahlen[0];\n    for (int z : zahlen) {\n        if (z > groesste) groesste = z;\n    }\n    std::cout << groesste << std::endl;\n    return 0;\n}`,
      hints: ["int groesste = zahlen[0];", "for (int z : zahlen) if (z > groesste) groesste = z;"],
      forbid: [/max_element/]
    },
    strings: {
      text: `<pre><code>std::string wort = "Hallo";
std::cout &lt;&lt; wort.size() &lt;&lt; "\\n";  // 5
std::cout &lt;&lt; wort[0] &lt;&lt; "\\n";      // H
wort += "!";                         // anhängen</code></pre>
<p>Mit <code>std::cin &gt;&gt; wort;</code> liest du ein Wort ein.</p>`,
      starter: `#include <iostream>\n#include <string>\n\nint main() {\n    std::string wort;\n    std::cin >> wort;\n    \n    return 0;\n}\n`,
      solution: `#include <iostream>\n#include <string>\n\nint main() {\n    std::string wort;\n    std::cin >> wort;\n    std::string rueckwaerts = "";\n    for (int i = (int)wort.size() - 1; i >= 0; i--) {\n        rueckwaerts += wort[i];\n    }\n    std::cout << rueckwaerts << "\\n" << wort.size() << std::endl;\n    return 0;\n}`,
      hints: ["Baue einen neuen String rueckwaerts auf: Schleife von wort.size() - 1 bis 0.", "rueckwaerts += wort[i];"]
    },
    fizzbuzz: {
      text: `<p>Kombiniere <code>for</code>, <code>if / else if / else</code> und <code>%</code>.</p>`,
      starter: `#include <iostream>\n\nint main() {\n    int n;\n    std::cin >> n;\n    for (int i = 1; i <= n; i++) {\n        \n    }\n    return 0;\n}\n`,
      solution: `#include <iostream>\n\nint main() {\n    int n;\n    std::cin >> n;\n    for (int i = 1; i <= n; i++) {\n        if (i % 15 == 0) std::cout << "FizzBuzz\\n";\n        else if (i % 3 == 0) std::cout << "Fizz\\n";\n        else if (i % 5 == 0) std::cout << "Buzz\\n";\n        else std::cout << i << "\\n";\n    }\n    return 0;\n}`,
      hints: ["Prüfe i % 15 == 0 zuerst."]
    },
    primzahlen: {
      text: `<p>Sammle die Primzahlen in einem <code>std::vector&lt;int&gt;</code> und gib sie danach aus – mit Leerzeichen <b>zwischen</b> den Zahlen (nicht am Ende).</p>`,
      starter: `#include <iostream>\n#include <vector>\n\nbool ist_prim(int z) {\n    return false; // ändere das\n}\n\nint main() {\n    int n;\n    std::cin >> n;\n    \n    return 0;\n}\n`,
      solution: `#include <iostream>\n#include <vector>\n\nbool ist_prim(int z) {\n    if (z < 2) return false;\n    for (int t = 2; t * t <= z; t++) {\n        if (z % t == 0) return false;\n    }\n    return true;\n}\n\nint main() {\n    int n;\n    std::cin >> n;\n    std::vector<int> primzahlen;\n    for (int z = 2; z <= n; z++) {\n        if (ist_prim(z)) primzahlen.push_back(z);\n    }\n    for (size_t i = 0; i < primzahlen.size(); i++) {\n        if (i > 0) std::cout << " ";\n        std::cout << primzahlen[i];\n    }\n    std::cout << std::endl;\n    return 0;\n}`,
      hints: ["ist_prim: for (int t = 2; t * t <= z; t++) if (z % t == 0) return false;", "Beim Ausgeben: if (i > 0) std::cout << \" \";"]
    }
  }
});
