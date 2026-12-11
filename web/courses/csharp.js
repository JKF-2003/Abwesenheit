(window.COURSES = window.COURSES || []).push({
  id: "csharp", name: "C#", icon: "🎮", color: "#68217a", runner: "wandbox", language: "C#",
  blurb: "Von Microsoft. Spiele mit Unity, Windows-Programme und Web-Server.",
  lessons: {
    hallo: {
      text: `<p>Ein C#-Programm startet in der Methode <code>Main</code> einer Klasse. Ausgaben machst du mit <code>Console.WriteLine</code>:</p>
<pre><code>using System;

class Program {
    static void Main() {
        Console.WriteLine("Guten Morgen!");
    }
}</code></pre>`,
      starter: `using System;\n\nclass Program {\n    static void Main() {\n        \n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static void Main() {\n        Console.WriteLine("Hallo Welt");\n    }\n}`,
      hints: ["Console.WriteLine(\"Hallo Welt\");"]
    },
    variablen: {
      text: `<pre><code>int alter = 15;
double groesse = 1.72;
bool magPizza = true;
string name = "Mia";
var stadt = "Berlin";   // var: Typ wird erkannt</code></pre>
<p>Werte setzt du am elegantesten mit <b>String-Interpolation</b> ein – ein <code>$</code> vor dem Text:</p>
<pre><code>Console.WriteLine($"{name} wohnt in {stadt}.");</code></pre>`,
      starter: `using System;\n\nclass Program {\n    static void Main() {\n        \n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static void Main() {\n        string name = "Mia";\n        int alter = 15;\n        Console.WriteLine($"{name} ist {alter} Jahre alt.");\n    }\n}`,
      hints: ["string name = \"Mia\"; int alter = 15;", "Console.WriteLine($\"{name} ist {alter} Jahre alt.\");"]
    },
    rechnen: {
      text: `<pre><code>Console.WriteLine(7 / 2);    // 3
Console.WriteLine(7 % 2);    // 1
Console.WriteLine(7.0 / 2);  // 3.5</code></pre>`,
      starter: `using System;\n\nclass Program {\n    static void Main() {\n        int breite = 12;\n        int hoehe = 7;\n        \n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static void Main() {\n        int breite = 12;\n        int hoehe = 7;\n        Console.WriteLine(breite * hoehe);\n        Console.WriteLine(2 * (breite + hoehe));\n    }\n}`,
      hints: ["Console.WriteLine(breite * hoehe);"]
    },
    eingabe: {
      text: `<p><code>Console.ReadLine()</code> liest eine ganze Zeile als Text. Mit <code>Split</code> zerlegst du sie, mit <code>int.Parse</code> wird daraus eine Zahl:</p>
<pre><code>string[] teile = Console.ReadLine().Split(' ');
int a = int.Parse(teile[0]);</code></pre>`,
      starter: `using System;\n\nclass Program {\n    static void Main() {\n        string[] teile = Console.ReadLine().Split(' ');\n        int a = int.Parse(teile[0]);\n        int b = int.Parse(teile[1]);\n        \n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static void Main() {\n        string[] teile = Console.ReadLine().Split(' ');\n        int a = int.Parse(teile[0]);\n        int b = int.Parse(teile[1]);\n        Console.WriteLine(a + b);\n    }\n}`,
      hints: ["Console.WriteLine(a + b);"]
    },
    ifelse: {
      text: `<pre><code>if (temperatur > 25) {
    Console.WriteLine("Freibad!");
} else if (temperatur > 15) {
    Console.WriteLine("Schön draußen.");
} else {
    Console.WriteLine("Jacke an.");
}</code></pre>
<p>Verknüpfungen: <code>&amp;&amp;</code>, <code>||</code>, <code>!</code>.</p>`,
      starter: `using System;\n\nclass Program {\n    static void Main() {\n        int punkte = int.Parse(Console.ReadLine());\n        \n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static void Main() {\n        int punkte = int.Parse(Console.ReadLine());\n        if (punkte >= 50) {\n            Console.WriteLine("bestanden");\n        } else {\n            Console.WriteLine("nicht bestanden");\n        }\n    }\n}`,
      hints: ["if (punkte >= 50) { ... } else { ... }"]
    },
    schleifen: {
      text: `<pre><code>for (int i = 1; i &lt;= 5; i++) {
    Console.WriteLine(i);
}

int z = 3;
while (z &gt; 0) {
    Console.WriteLine(z);
    z--;
}</code></pre>`,
      starter: `using System;\n\nclass Program {\n    static void Main() {\n        int n = int.Parse(Console.ReadLine());\n        int summe = 0;\n        \n        Console.WriteLine(summe);\n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static void Main() {\n        int n = int.Parse(Console.ReadLine());\n        int summe = 0;\n        for (int i = 1; i <= n; i++) {\n            summe += i;\n        }\n        Console.WriteLine(summe);\n    }\n}`,
      hints: ["for (int i = 1; i <= n; i++) { summe += i; }"]
    },
    funktionen: {
      text: `<p>Methoden ohne Objekt bekommen das Schlüsselwort <code>static</code>. In C# schreibt man Methodennamen groß:</p>
<pre><code>static int Quadrat(int x) {
    return x * x;
}</code></pre>`,
      starter: `using System;\n\nclass Program {\n    static bool IstSchaltjahr(int jahr) {\n        return false; // ändere diese Zeile\n    }\n\n    static void Main() {\n        int jahr = int.Parse(Console.ReadLine());\n        if (IstSchaltjahr(jahr)) {\n            Console.WriteLine("Schaltjahr");\n        } else {\n            Console.WriteLine("kein Schaltjahr");\n        }\n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static bool IstSchaltjahr(int jahr) {\n        return (jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0;\n    }\n\n    static void Main() {\n        int jahr = int.Parse(Console.ReadLine());\n        if (IstSchaltjahr(jahr)) {\n            Console.WriteLine("Schaltjahr");\n        } else {\n            Console.WriteLine("kein Schaltjahr");\n        }\n    }\n}`,
      hints: ["return (jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0;"]
    },
    arrays: {
      text: `<pre><code>int[] zahlen = new int[5];
zahlen[0] = 3;
Console.WriteLine(zahlen.Length);   // 5

foreach (int z in zahlen) {
    Console.WriteLine(z);
}</code></pre>
<p>Für wachsende Listen gibt es <code>List&lt;int&gt;</code> aus <code>System.Collections.Generic</code>.</p>`,
      starter: `using System;\n\nclass Program {\n    static void Main() {\n        int n = int.Parse(Console.ReadLine());\n        string[] teile = Console.ReadLine().Split(' ');\n        int[] zahlen = new int[n];\n        for (int i = 0; i < n; i++) {\n            zahlen[i] = int.Parse(teile[i]);\n        }\n        \n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static void Main() {\n        int n = int.Parse(Console.ReadLine());\n        string[] teile = Console.ReadLine().Split(' ');\n        int[] zahlen = new int[n];\n        for (int i = 0; i < n; i++) {\n            zahlen[i] = int.Parse(teile[i]);\n        }\n        int groesste = zahlen[0];\n        foreach (int z in zahlen) {\n            if (z > groesste) groesste = z;\n        }\n        Console.WriteLine(groesste);\n    }\n}`,
      hints: ["int groesste = zahlen[0];", "foreach (int z in zahlen) if (z > groesste) groesste = z;"],
      forbid: [/\.Max\s*\(/]
    },
    strings: {
      text: `<pre><code>string wort = "Hallo";
Console.WriteLine(wort.Length);     // 5
Console.WriteLine(wort[0]);         // H
Console.WriteLine(wort.ToUpper());  // HALLO</code></pre>`,
      starter: `using System;\n\nclass Program {\n    static void Main() {\n        string wort = Console.ReadLine();\n        \n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static void Main() {\n        string wort = Console.ReadLine();\n        string rueckwaerts = "";\n        for (int i = wort.Length - 1; i >= 0; i--) {\n            rueckwaerts += wort[i];\n        }\n        Console.WriteLine(rueckwaerts);\n        Console.WriteLine(wort.Length);\n    }\n}`,
      hints: ["Schleife von wort.Length - 1 bis 0.", "rueckwaerts += wort[i];"]
    },
    fizzbuzz: {
      text: `<p>Kombiniere <code>for</code>, <code>if / else if / else</code> und <code>%</code>.</p>`,
      starter: `using System;\n\nclass Program {\n    static void Main() {\n        int n = int.Parse(Console.ReadLine());\n        for (int i = 1; i <= n; i++) {\n            \n        }\n    }\n}\n`,
      solution: `using System;\n\nclass Program {\n    static void Main() {\n        int n = int.Parse(Console.ReadLine());\n        for (int i = 1; i <= n; i++) {\n            if (i % 15 == 0) Console.WriteLine("FizzBuzz");\n            else if (i % 3 == 0) Console.WriteLine("Fizz");\n            else if (i % 5 == 0) Console.WriteLine("Buzz");\n            else Console.WriteLine(i);\n        }\n    }\n}`,
      hints: ["Prüfe i % 15 == 0 zuerst."]
    },
    primzahlen: {
      text: `<p>Sammle die Primzahlen in einer <code>List&lt;int&gt;</code> und gib sie mit <code>string.Join(" ", liste)</code> aus.</p>`,
      starter: `using System;\nusing System.Collections.Generic;\n\nclass Program {\n    static bool IstPrim(int z) {\n        return false; // ändere das\n    }\n\n    static void Main() {\n        int n = int.Parse(Console.ReadLine());\n        \n    }\n}\n`,
      solution: `using System;\nusing System.Collections.Generic;\n\nclass Program {\n    static bool IstPrim(int z) {\n        if (z < 2) return false;\n        for (int t = 2; t * t <= z; t++) {\n            if (z % t == 0) return false;\n        }\n        return true;\n    }\n\n    static void Main() {\n        int n = int.Parse(Console.ReadLine());\n        var primzahlen = new List<int>();\n        for (int z = 2; z <= n; z++) {\n            if (IstPrim(z)) primzahlen.Add(z);\n        }\n        Console.WriteLine(string.Join(" ", primzahlen));\n    }\n}`,
      hints: ["IstPrim: for (int t = 2; t * t <= z; t++) if (z % t == 0) return false;", "var primzahlen = new List<int>(); ... Console.WriteLine(string.Join(\" \", primzahlen));"]
    }
  }
});
