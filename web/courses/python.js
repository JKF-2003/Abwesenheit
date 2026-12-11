(window.COURSES = window.COURSES || []).push({
  id: "python", name: "Python", icon: "🐍", color: "#3776ab", runner: "python",
  blurb: "Leicht lesbar, perfekt für den Einstieg. Wird für KI, Datenanalyse und Automatisierung genutzt.",
  offline: true,
  lessons: {
    hallo: {
      text: `<p>In Python gibst du mit <code>print(...)</code> etwas aus. Texte stehen in Anführungszeichen:</p>
<pre><code>print("Guten Morgen!")</code></pre>
<p>Python braucht keine Semikolons und keine geschweiften Klammern – das macht es so gut lesbar.</p>`,
      starter: `# Schreibe deinen Code hier\n`,
      solution: `print("Hallo Welt")`,
      hints: ["print(\"...\") mit dem gesuchten Text in den Anführungszeichen."]
    },
    variablen: {
      text: `<p>In Python legst du eine Variable einfach durch eine Zuweisung an – den Typ erkennt Python selbst:</p>
<pre><code>stadt = "Berlin"      # str (Text)
einwohner = 3700000   # int (ganze Zahl)
groesse = 891.8       # float (Kommazahl)
ist_hauptstadt = True # bool</code></pre>
<p>Werte in Texte einsetzen geht am bequemsten mit einem <b>f-String</b>:</p>
<pre><code>print(f"{stadt} hat {einwohner} Einwohner.")</code></pre>`,
      starter: `name = \nalter = \n\n`,
      solution: `name = "Mia"\nalter = 15\nprint(f"{name} ist {alter} Jahre alt.")`,
      hints: ["name = \"Mia\" und alter = 15", "print(f\"{name} ist {alter} Jahre alt.\")"]
    },
    rechnen: {
      text: `<p>Python rechnet mit <code>+ - * /</code>. Dabei liefert <code>/</code> immer eine Kommazahl, <code>//</code> die ganzzahlige Division:</p>
<pre><code>print(7 / 2)   # 3.5
print(7 // 2)  # 3
print(7 % 2)   # 1
print(2 ** 10) # 1024 (Potenz)</code></pre>`,
      starter: `breite = 12\nhoehe = 7\n\n`,
      solution: `breite = 12\nhoehe = 7\nprint(breite * hoehe)\nprint(2 * (breite + hoehe))`,
      hints: ["print(breite * hoehe)", "Der Umfang ist 2 * (breite + hoehe)."]
    },
    eingabe: {
      text: `<p><code>input()</code> liest eine Zeile als <b>Text</b>. Mit <code>int(...)</code> machst du daraus eine Zahl. Stehen mehrere Werte in einer Zeile, zerlegst du sie mit <code>split()</code>:</p>
<pre><code>zeile = input()           # z. B. "3 4"
teile = zeile.split()     # ["3", "4"]
a = int(teile[0])
b = int(teile[1])

# Kurzform:
a, b = map(int, input().split())</code></pre>
<p>Schreibe <code>input()</code> ohne Text in den Klammern, sonst landet der Text in der Ausgabe.</p>`,
      starter: `a, b = map(int, input().split())\n\n`,
      solution: `a, b = map(int, input().split())\nprint(a + b)`,
      hints: ["Die erste Zeile liest schon beide Zahlen.", "print(a + b)"]
    },
    ifelse: {
      text: `<p>In Python wird der Block durch <b>Einrückung</b> (4 Leerzeichen) markiert, die Bedingung endet mit einem Doppelpunkt:</p>
<pre><code>temperatur = int(input())
if temperatur > 25:
    print("Freibad!")
elif temperatur > 15:
    print("Schön draußen.")
else:
    print("Jacke an.")</code></pre>
<p>Verknüpfen kannst du Bedingungen mit <code>and</code>, <code>or</code> und <code>not</code>.</p>`,
      starter: `punkte = int(input())\n\n`,
      solution: `punkte = int(input())\nif punkte >= 50:\n    print("bestanden")\nelse:\n    print("nicht bestanden")`,
      hints: ["if punkte >= 50:", "Vergiss den Doppelpunkt und die Einrückung nicht."]
    },
    schleifen: {
      text: `<p>Die <code>for</code>-Schleife läuft über einen Bereich. <code>range(1, 6)</code> liefert 1, 2, 3, 4, 5 – die obere Grenze ist <b>nicht</b> dabei!</p>
<pre><code>for i in range(1, 6):
    print(i)

zaehler = 3
while zaehler > 0:
    print(zaehler)
    zaehler -= 1</code></pre>`,
      starter: `n = int(input())\nsumme = 0\n\n`,
      solution: `n = int(input())\nsumme = 0\nfor i in range(1, n + 1):\n    summe += i\nprint(summe)`,
      hints: ["for i in range(1, n + 1):", "Im Schleifenkörper: summe += i"]
    },
    funktionen: {
      text: `<p>Funktionen definierst du mit <code>def</code>:</p>
<pre><code>def quadrat(x):
    return x * x

print(quadrat(5))  # 25</code></pre>
<p>Eine Funktion, die <code>True</code> oder <code>False</code> zurückgibt, kannst du direkt in einem <code>if</code> benutzen.</p>`,
      starter: `def ist_schaltjahr(jahr):\n    return False  # ändere diese Zeile\n\n\njahr = int(input())\nif ist_schaltjahr(jahr):\n    print("Schaltjahr")\nelse:\n    print("kein Schaltjahr")\n`,
      solution: `def ist_schaltjahr(jahr):\n    return (jahr % 4 == 0 and jahr % 100 != 0) or jahr % 400 == 0\n\n\njahr = int(input())\nif ist_schaltjahr(jahr):\n    print("Schaltjahr")\nelse:\n    print("kein Schaltjahr")`,
      hints: ["Durch 4 teilbar: jahr % 4 == 0", "(jahr % 4 == 0 and jahr % 100 != 0) or jahr % 400 == 0"]
    },
    arrays: {
      text: `<p>Python hat <b>Listen</b>:</p>
<pre><code>zahlen = [3, 9, 2]
print(zahlen[0])     # 3
zahlen.append(7)     # hinten anfügen
print(len(zahlen))   # 4
for z in zahlen:
    print(z)</code></pre>
<p>Es gibt zwar die eingebaute Funktion <code>max()</code> – aber programmiere das Maximum hier einmal selbst, dabei lernst du am meisten.</p>`,
      starter: `n = int(input())\nzahlen = list(map(int, input().split()))\n\n`,
      solution: `n = int(input())\nzahlen = list(map(int, input().split()))\ngroesste = zahlen[0]\nfor z in zahlen:\n    if z > groesste:\n        groesste = z\nprint(groesste)`,
      hints: ["groesste = zahlen[0]", "for z in zahlen: und darin if z > groesste: groesste = z"],
      forbid: [/\bmax\s*\(/]
    },
    strings: {
      text: `<p>Strings verhalten sich in Python fast wie Listen:</p>
<pre><code>wort = "Python"
print(wort[0])      # P
print(wort[-1])     # n (von hinten)
print(len(wort))    # 6
print(wort[1:4])    # yth (Ausschnitt)
print(wort.upper()) # PYTHON</code></pre>
<p>Mit einem Ausschnitt und Schrittweite <code>-1</code> (<code>wort[::-1]</code>) geht Umdrehen sehr kurz. Probiere es aber auch einmal mit einer Schleife!</p>`,
      starter: `wort = input()\n\n`,
      solution: `wort = input()\nprint(wort[::-1])\nprint(len(wort))`,
      hints: ["wort[::-1] dreht einen String um.", "len(wort) liefert die Länge."]
    },
    fizzbuzz: {
      text: `<p>Du kennst jetzt alles, was du brauchst: <code>for</code>, <code>range</code>, <code>if/elif/else</code> und <code>%</code>.</p>`,
      starter: `n = int(input())\nfor i in range(1, n + 1):\n    pass  # ersetze pass durch deinen Code\n`,
      solution: `n = int(input())\nfor i in range(1, n + 1):\n    if i % 15 == 0:\n        print("FizzBuzz")\n    elif i % 3 == 0:\n        print("Fizz")\n    elif i % 5 == 0:\n        print("Buzz")\n    else:\n        print(i)`,
      hints: ["Prüfe i % 15 == 0 zuerst.", "Dann i % 3, dann i % 5, sonst print(i)."]
    },
    primzahlen: {
      text: `<p>Nützlich: <code>" ".join(liste)</code> verbindet eine Liste von Strings mit Leerzeichen. Zahlen wandelst du mit <code>str(z)</code> in Text um.</p>
<pre><code>print(" ".join(["a", "b", "c"]))  # a b c</code></pre>`,
      starter: `def ist_prim(z):\n    # Gib True zurück, wenn z eine Primzahl ist\n    return False\n\n\nn = int(input())\n`,
      solution: `def ist_prim(z):\n    if z < 2:\n        return False\n    t = 2\n    while t * t <= z:\n        if z % t == 0:\n            return False\n        t += 1\n    return True\n\n\nn = int(input())\nprimzahlen = [str(z) for z in range(2, n + 1) if ist_prim(z)]\nprint(" ".join(primzahlen))`,
      hints: ["In ist_prim: Gehe alle Teiler t von 2 bis z-1 durch. Ist z % t == 0, ist z keine Primzahl.", "Sammle die Primzahlen als Strings in einer Liste und gib \" \".join(liste) aus."]
    }
  }
});
