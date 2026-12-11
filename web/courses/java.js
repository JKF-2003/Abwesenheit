(window.COURSES = window.COURSES || []).push({
  id: "java", name: "Java", icon: "☕", color: "#e76f00", runner: "wandbox", language: "Java",
  blurb: "Objektorientiert und weit verbreitet: Android-Apps, Unternehmenssoftware, Minecraft-Mods.",
  lessons: {
    hallo: {
      text: `<p>In Java steht aller Code in einer <b>Klasse</b>. Das Programm startet in der Methode <code>main</code>. Ausgaben machst du mit <code>System.out.println</code>:</p>
<pre><code>class Main {
    public static void main(String[] args) {
        System.out.println("Guten Morgen!");
    }
}</code></pre>
<p><code>println</code> beendet die Zeile automatisch, <code>print</code> nicht.</p>`,
      starter: `class Main {\n    public static void main(String[] args) {\n        \n    }\n}\n`,
      solution: `class Main {\n    public static void main(String[] args) {\n        System.out.println("Hallo Welt");\n    }\n}`,
      hints: ["System.out.println(\"Hallo Welt\");"]
    },
    variablen: {
      text: `<p>In Java hat jede Variable einen festen Typ:</p>
<pre><code>int alter = 15;
double groesse = 1.72;
boolean magPizza = true;
String name = "Mia";   // String mit großem S!</code></pre>
<p>Texte verbindest du mit <code>+</code>: <code>"Hallo " + name</code>. Zahlen werden dabei automatisch in Text umgewandelt.</p>`,
      starter: `class Main {\n    public static void main(String[] args) {\n        \n    }\n}\n`,
      solution: `class Main {\n    public static void main(String[] args) {\n        String name = "Mia";\n        int alter = 15;\n        System.out.println(name + " ist " + alter + " Jahre alt.");\n    }\n}`,
      hints: ["String name = \"Mia\"; int alter = 15;", "System.out.println(name + \" ist \" + alter + \" Jahre alt.\");"]
    },
    rechnen: {
      text: `<pre><code>System.out.println(7 / 2);    // 3   (int / int)
System.out.println(7 % 2);    // 1
System.out.println(7.0 / 2);  // 3.5</code></pre>
<p>Vorsicht: <code>"Summe: " + 3 + 4</code> ergibt <code>Summe: 34</code>! Setze Rechnungen in Klammern: <code>"Summe: " + (3 + 4)</code>.</p>`,
      starter: `class Main {\n    public static void main(String[] args) {\n        int breite = 12;\n        int hoehe = 7;\n        \n    }\n}\n`,
      solution: `class Main {\n    public static void main(String[] args) {\n        int breite = 12;\n        int hoehe = 7;\n        System.out.println(breite * hoehe);\n        System.out.println(2 * (breite + hoehe));\n    }\n}`,
      hints: ["System.out.println(breite * hoehe);"]
    },
    eingabe: {
      text: `<p>Eingaben liest du bequem mit einem <code>Scanner</code>. Dafür brauchst du oben ein <code>import</code>:</p>
<pre><code>import java.util.Scanner;

class Main {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        int a = sc.nextInt();
        String wort = sc.next();
    }
}</code></pre>`,
      starter: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int a = sc.nextInt();\n        int b = sc.nextInt();\n        \n    }\n}\n`,
      solution: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int a = sc.nextInt();\n        int b = sc.nextInt();\n        System.out.println(a + b);\n    }\n}`,
      hints: ["System.out.println(a + b);"]
    },
    ifelse: {
      text: `<pre><code>if (temperatur > 25) {
    System.out.println("Freibad!");
} else if (temperatur > 15) {
    System.out.println("Schön draußen.");
} else {
    System.out.println("Jacke an.");
}</code></pre>
<p>Verknüpfungen: <code>&amp;&amp;</code>, <code>||</code>, <code>!</code>. Texte vergleichst du übrigens nicht mit <code>==</code>, sondern mit <code>a.equals(b)</code>.</p>`,
      starter: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int punkte = sc.nextInt();\n        \n    }\n}\n`,
      solution: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int punkte = sc.nextInt();\n        if (punkte >= 50) {\n            System.out.println("bestanden");\n        } else {\n            System.out.println("nicht bestanden");\n        }\n    }\n}`,
      hints: ["if (punkte >= 50) { ... } else { ... }"]
    },
    schleifen: {
      text: `<pre><code>for (int i = 1; i &lt;= 5; i++) {
    System.out.println(i);
}

int z = 3;
while (z &gt; 0) {
    System.out.println(z);
    z--;
}</code></pre>`,
      starter: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int n = sc.nextInt();\n        int summe = 0;\n        \n        System.out.println(summe);\n    }\n}\n`,
      solution: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int n = sc.nextInt();\n        int summe = 0;\n        for (int i = 1; i <= n; i++) {\n            summe += i;\n        }\n        System.out.println(summe);\n    }\n}`,
      hints: ["for (int i = 1; i <= n; i++) { summe += i; }"]
    },
    funktionen: {
      text: `<p>In Java heißen Funktionen <b>Methoden</b>. Solange du ohne Objekte arbeitest, schreibst du <code>static</code> davor:</p>
<pre><code>static int quadrat(int x) {
    return x * x;
}</code></pre>
<p>Der Wahrheitstyp heißt <code>boolean</code>.</p>`,
      starter: `import java.util.Scanner;\n\nclass Main {\n    static boolean istSchaltjahr(int jahr) {\n        return false; // ändere diese Zeile\n    }\n\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int jahr = sc.nextInt();\n        if (istSchaltjahr(jahr)) {\n            System.out.println("Schaltjahr");\n        } else {\n            System.out.println("kein Schaltjahr");\n        }\n    }\n}\n`,
      solution: `import java.util.Scanner;\n\nclass Main {\n    static boolean istSchaltjahr(int jahr) {\n        return (jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0;\n    }\n\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int jahr = sc.nextInt();\n        if (istSchaltjahr(jahr)) {\n            System.out.println("Schaltjahr");\n        } else {\n            System.out.println("kein Schaltjahr");\n        }\n    }\n}`,
      hints: ["return (jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0;"]
    },
    arrays: {
      text: `<pre><code>int[] zahlen = new int[5];   // fünf Plätze, alle 0
zahlen[0] = 3;
System.out.println(zahlen.length);  // 5

for (int z : zahlen) {   // "für jedes z in zahlen"
    System.out.println(z);
}</code></pre>
<p>Für Listen, die wachsen können, gibt es <code>ArrayList</code>.</p>`,
      starter: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int n = sc.nextInt();\n        int[] zahlen = new int[n];\n        for (int i = 0; i < n; i++) {\n            zahlen[i] = sc.nextInt();\n        }\n        \n    }\n}\n`,
      solution: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int n = sc.nextInt();\n        int[] zahlen = new int[n];\n        for (int i = 0; i < n; i++) {\n            zahlen[i] = sc.nextInt();\n        }\n        int groesste = zahlen[0];\n        for (int z : zahlen) {\n            if (z > groesste) groesste = z;\n        }\n        System.out.println(groesste);\n    }\n}`,
      hints: ["int groesste = zahlen[0];", "for (int z : zahlen) if (z > groesste) groesste = z;"]
    },
    strings: {
      text: `<pre><code>String wort = "Hallo";
System.out.println(wort.length());      // 5
System.out.println(wort.charAt(0));     // H
System.out.println(wort.toUpperCase()); // HALLO</code></pre>
<p>Strings sind in Java <b>unveränderlich</b>. Zum Zusammenbauen nimmt man einen <code>StringBuilder</code> – der hat sogar eine Methode <code>reverse()</code>. Probier es aber zuerst mit einer Schleife!</p>`,
      starter: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        String wort = sc.next();\n        \n    }\n}\n`,
      solution: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        String wort = sc.next();\n        String rueckwaerts = "";\n        for (int i = wort.length() - 1; i >= 0; i--) {\n            rueckwaerts += wort.charAt(i);\n        }\n        System.out.println(rueckwaerts);\n        System.out.println(wort.length());\n    }\n}`,
      hints: ["Schleife von wort.length() - 1 bis 0.", "rueckwaerts += wort.charAt(i);"]
    },
    fizzbuzz: {
      text: `<p>Kombiniere <code>for</code>, <code>if / else if / else</code> und <code>%</code>.</p>`,
      starter: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int n = sc.nextInt();\n        for (int i = 1; i <= n; i++) {\n            \n        }\n    }\n}\n`,
      solution: `import java.util.Scanner;\n\nclass Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int n = sc.nextInt();\n        for (int i = 1; i <= n; i++) {\n            if (i % 15 == 0) System.out.println("FizzBuzz");\n            else if (i % 3 == 0) System.out.println("Fizz");\n            else if (i % 5 == 0) System.out.println("Buzz");\n            else System.out.println(i);\n        }\n    }\n}`,
      hints: ["Prüfe i % 15 == 0 zuerst."]
    },
    primzahlen: {
      text: `<p>Tipp: Baue die Ausgabe in einem <code>StringBuilder</code> zusammen und hänge vor jeder Zahl außer der ersten ein Leerzeichen an. Oder sammle die Zahlen in einer <code>ArrayList&lt;String&gt;</code> und nutze <code>String.join(" ", liste)</code>.</p>`,
      starter: `import java.util.Scanner;\n\nclass Main {\n    static boolean istPrim(int z) {\n        return false; // ändere das\n    }\n\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int n = sc.nextInt();\n        \n    }\n}\n`,
      solution: `import java.util.Scanner;\n\nclass Main {\n    static boolean istPrim(int z) {\n        if (z < 2) return false;\n        for (int t = 2; t * t <= z; t++) {\n            if (z % t == 0) return false;\n        }\n        return true;\n    }\n\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        int n = sc.nextInt();\n        StringBuilder sb = new StringBuilder();\n        for (int z = 2; z <= n; z++) {\n            if (istPrim(z)) {\n                if (sb.length() > 0) sb.append(" ");\n                sb.append(z);\n            }\n        }\n        System.out.println(sb);\n    }\n}`,
      hints: ["istPrim: for (int t = 2; t * t <= z; t++) if (z % t == 0) return false;", "if (sb.length() > 0) sb.append(\" \"); sb.append(z);"]
    }
  }
});
