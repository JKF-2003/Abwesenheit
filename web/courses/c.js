(window.COURSES = window.COURSES || []).push({
  id: "c", name: "C", icon: "⚙️", color: "#5c6bc0", runner: "wandbox", language: "C",
  blurb: "Die Mutter vieler Sprachen. Nah an der Hardware – Betriebssysteme, Mikrocontroller, Embedded.",
  lessons: {
    hallo: {
      text: `<p>Jedes C-Programm beginnt in der Funktion <code>main</code>. Für Ausgaben brauchst du die Bibliothek <code>stdio.h</code> und die Funktion <code>printf</code>. <code>\\n</code> ist ein Zeilenumbruch.</p>
<pre><code>#include &lt;stdio.h&gt;

int main(void) {
    printf("Guten Morgen!\\n");
    return 0;
}</code></pre>
<p>Jede Anweisung endet mit einem Semikolon <code>;</code>, Blöcke stehen in geschweiften Klammern.</p>`,
      starter: `#include <stdio.h>\n\nint main(void) {\n    \n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint main(void) {\n    printf("Hallo Welt\\n");\n    return 0;\n}`,
      hints: ["printf(\"Hallo Welt\\n\");"]
    },
    variablen: {
      text: `<p>In C musst du bei jeder Variable den <b>Typ</b> angeben:</p>
<pre><code>int alter = 15;          // ganze Zahl
double groesse = 1.72;   // Kommazahl
char buchstabe = 'A';    // ein Zeichen
char name[] = "Mia";     // Text = Array von Zeichen</code></pre>
<p><code>printf</code> setzt Werte über <b>Platzhalter</b> ein: <code>%d</code> für int, <code>%f</code> für double, <code>%c</code> für char, <code>%s</code> für Text.</p>
<pre><code>printf("%s ist %d\\n", name, alter);</code></pre>`,
      starter: `#include <stdio.h>\n\nint main(void) {\n    char name[] = "Mia";\n    int alter = 15;\n    \n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint main(void) {\n    char name[] = "Mia";\n    int alter = 15;\n    printf("%s ist %d Jahre alt.\\n", name, alter);\n    return 0;\n}`,
      hints: ["%s für den Namen, %d für das Alter.", "printf(\"%s ist %d Jahre alt.\\n\", name, alter);"]
    },
    rechnen: {
      text: `<p>Achtung bei der Division: Sind beide Zahlen <code>int</code>, ist auch das Ergebnis ganzzahlig.</p>
<pre><code>printf("%d\\n", 7 / 2);      // 3
printf("%d\\n", 7 % 2);      // 1
printf("%f\\n", 7.0 / 2);    // 3.500000</code></pre>`,
      starter: `#include <stdio.h>\n\nint main(void) {\n    int breite = 12;\n    int hoehe = 7;\n    \n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint main(void) {\n    int breite = 12;\n    int hoehe = 7;\n    printf("%d\\n", breite * hoehe);\n    printf("%d\\n", 2 * (breite + hoehe));\n    return 0;\n}`,
      hints: ["printf(\"%d\\n\", breite * hoehe);", "Umfang: 2 * (breite + hoehe)"]
    },
    eingabe: {
      text: `<p>Mit <code>scanf</code> liest du Werte ein. Wichtig ist das <code>&amp;</code> vor dem Variablennamen – es übergibt die <b>Adresse</b> der Variable, damit <code>scanf</code> hineinschreiben kann:</p>
<pre><code>int a, b;
scanf("%d %d", &amp;a, &amp;b);</code></pre>`,
      starter: `#include <stdio.h>\n\nint main(void) {\n    int a, b;\n    scanf("%d %d", &a, &b);\n    \n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint main(void) {\n    int a, b;\n    scanf("%d %d", &a, &b);\n    printf("%d\\n", a + b);\n    return 0;\n}`,
      hints: ["printf(\"%d\\n\", a + b);"]
    },
    ifelse: {
      text: `<pre><code>if (temperatur > 25) {
    printf("Freibad!\\n");
} else if (temperatur > 15) {
    printf("Schön draußen.\\n");
} else {
    printf("Jacke an.\\n");
}</code></pre>
<p>Verknüpfungen: <code>&amp;&amp;</code> (und), <code>||</code> (oder), <code>!</code> (nicht). Gleichheit prüfst du mit <code>==</code> (ein einzelnes <code>=</code> ist eine Zuweisung – ein häufiger Fehler!).</p>`,
      starter: `#include <stdio.h>\n\nint main(void) {\n    int punkte;\n    scanf("%d", &punkte);\n    \n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint main(void) {\n    int punkte;\n    scanf("%d", &punkte);\n    if (punkte >= 50) {\n        printf("bestanden\\n");\n    } else {\n        printf("nicht bestanden\\n");\n    }\n    return 0;\n}`,
      hints: ["if (punkte >= 50) { ... } else { ... }"]
    },
    schleifen: {
      text: `<p>Die <code>for</code>-Schleife hat drei Teile: Start; Bedingung; Schritt.</p>
<pre><code>for (int i = 1; i &lt;= 5; i++) {
    printf("%d\\n", i);
}

int z = 3;
while (z &gt; 0) {
    printf("%d\\n", z);
    z--;
}</code></pre>`,
      starter: `#include <stdio.h>\n\nint main(void) {\n    int n;\n    scanf("%d", &n);\n    int summe = 0;\n    \n    printf("%d\\n", summe);\n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint main(void) {\n    int n;\n    scanf("%d", &n);\n    int summe = 0;\n    for (int i = 1; i <= n; i++) {\n        summe += i;\n    }\n    printf("%d\\n", summe);\n    return 0;\n}`,
      hints: ["for (int i = 1; i <= n; i++)", "summe += i;"]
    },
    funktionen: {
      text: `<p>Eine Funktion hat einen Rückgabetyp, einen Namen und Parameter. Sie muss <b>vor</b> ihrer Verwendung stehen:</p>
<pre><code>int quadrat(int x) {
    return x * x;
}

int main(void) {
    printf("%d\\n", quadrat(5)); // 25
}</code></pre>
<p>C kennt (ohne Zusatzbibliothek) keinen eigenen Wahrheitstyp: <code>0</code> bedeutet falsch, alles andere wahr.</p>`,
      starter: `#include <stdio.h>\n\nint ist_schaltjahr(int jahr) {\n    return 0; /* ändere diese Zeile */\n}\n\nint main(void) {\n    int jahr;\n    scanf("%d", &jahr);\n    if (ist_schaltjahr(jahr)) {\n        printf("Schaltjahr\\n");\n    } else {\n        printf("kein Schaltjahr\\n");\n    }\n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint ist_schaltjahr(int jahr) {\n    return (jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0;\n}\n\nint main(void) {\n    int jahr;\n    scanf("%d", &jahr);\n    if (ist_schaltjahr(jahr)) {\n        printf("Schaltjahr\\n");\n    } else {\n        printf("kein Schaltjahr\\n");\n    }\n    return 0;\n}`,
      hints: ["return (jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0;"]
    },
    arrays: {
      text: `<p>Ein Array hat in C eine feste Größe und nur einen Typ:</p>
<pre><code>int zahlen[5];          // Platz für 5 ints
zahlen[0] = 3;
for (int i = 0; i &lt; 5; i++) {
    scanf("%d", &amp;zahlen[i]);
}</code></pre>
<p>C prüft nicht, ob ein Index gültig ist – greifst du über das Ende hinaus, passiert Unvorhersehbares. Sei also sorgfältig mit den Grenzen!</p>`,
      starter: `#include <stdio.h>\n\nint main(void) {\n    int n;\n    scanf("%d", &n);\n    int zahlen[1000];\n    for (int i = 0; i < n; i++) {\n        scanf("%d", &zahlen[i]);\n    }\n    \n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint main(void) {\n    int n;\n    scanf("%d", &n);\n    int zahlen[1000];\n    for (int i = 0; i < n; i++) {\n        scanf("%d", &zahlen[i]);\n    }\n    int groesste = zahlen[0];\n    for (int i = 1; i < n; i++) {\n        if (zahlen[i] > groesste) groesste = zahlen[i];\n    }\n    printf("%d\\n", groesste);\n    return 0;\n}`,
      hints: ["int groesste = zahlen[0];", "Schleife über alle i und if (zahlen[i] > groesste) groesste = zahlen[i];"]
    },
    strings: {
      text: `<p>Ein String ist in C ein <code>char</code>-Array, das mit dem Zeichen <code>'\\0'</code> endet. Die Länge liefert <code>strlen</code> aus <code>string.h</code>:</p>
<pre><code>#include &lt;string.h&gt;

char wort[100];
scanf("%99s", wort);         // kein &amp; bei Arrays!
int laenge = strlen(wort);
printf("%c\\n", wort[0]);     // erstes Zeichen</code></pre>
<p>Ein einzelnes Zeichen gibst du mit <code>putchar(c)</code> oder <code>printf("%c", c)</code> aus.</p>`,
      starter: `#include <stdio.h>\n#include <string.h>\n\nint main(void) {\n    char wort[100];\n    scanf("%99s", wort);\n    int laenge = strlen(wort);\n    \n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n#include <string.h>\n\nint main(void) {\n    char wort[100];\n    scanf("%99s", wort);\n    int laenge = strlen(wort);\n    for (int i = laenge - 1; i >= 0; i--) {\n        putchar(wort[i]);\n    }\n    printf("\\n%d\\n", laenge);\n    return 0;\n}`,
      hints: ["Schleife rückwärts: for (int i = laenge - 1; i >= 0; i--)", "putchar(wort[i]); und danach einen Zeilenumbruch und die Länge ausgeben."]
    },
    fizzbuzz: {
      text: `<p>Kombiniere <code>for</code>, <code>if / else if / else</code> und <code>%</code>.</p>`,
      starter: `#include <stdio.h>\n\nint main(void) {\n    int n;\n    scanf("%d", &n);\n    for (int i = 1; i <= n; i++) {\n        \n    }\n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint main(void) {\n    int n;\n    scanf("%d", &n);\n    for (int i = 1; i <= n; i++) {\n        if (i % 15 == 0) printf("FizzBuzz\\n");\n        else if (i % 3 == 0) printf("Fizz\\n");\n        else if (i % 5 == 0) printf("Buzz\\n");\n        else printf("%d\\n", i);\n    }\n    return 0;\n}`,
      hints: ["if (i % 15 == 0) zuerst prüfen.", "else printf(\"%d\\n\", i);"]
    },
    primzahlen: {
      text: `<p>Trick für die Leerzeichen: Gib vor jeder Zahl außer der ersten ein Leerzeichen aus. Dafür eignet sich eine Variable <code>int erste = 1;</code>.</p>`,
      starter: `#include <stdio.h>\n\nint ist_prim(int z) {\n    /* gib 1 zurück, wenn z eine Primzahl ist, sonst 0 */\n    return 0;\n}\n\nint main(void) {\n    int n;\n    scanf("%d", &n);\n    \n    printf("\\n");\n    return 0;\n}\n`,
      solution: `#include <stdio.h>\n\nint ist_prim(int z) {\n    if (z < 2) return 0;\n    for (int t = 2; t * t <= z; t++) {\n        if (z % t == 0) return 0;\n    }\n    return 1;\n}\n\nint main(void) {\n    int n;\n    scanf("%d", &n);\n    int erste = 1;\n    for (int z = 2; z <= n; z++) {\n        if (ist_prim(z)) {\n            if (!erste) printf(" ");\n            printf("%d", z);\n            erste = 0;\n        }\n    }\n    printf("\\n");\n    return 0;\n}`,
      hints: ["In ist_prim: for (int t = 2; t * t <= z; t++) und if (z % t == 0) return 0;", "In main: for (int z = 2; z <= n; z++) { if (ist_prim(z)) ... }"]
    }
  }
});
