(window.COURSES = window.COURSES || []).push({
  id: "rust", name: "Rust", icon: "🦀", color: "#b7410e", runner: "wandbox", language: "Rust",
  blurb: "Schnell wie C++, aber sicher. Der Compiler findet viele Fehler, bevor sie passieren.",
  lessons: {
    hallo: {
      text: `<p>Ein Rust-Programm startet in <code>fn main()</code>. Ausgaben machst du mit dem <b>Makro</b> <code>println!</code> (Makros erkennst du am Ausrufezeichen):</p>
<pre><code>fn main() {
    println!("Guten Morgen!");
}</code></pre>`,
      starter: `fn main() {\n    \n}\n`,
      solution: `fn main() {\n    println!("Hallo Welt");\n}`,
      hints: ["println!(\"Hallo Welt\");"]
    },
    variablen: {
      text: `<p>Variablen legst du mit <code>let</code> an. Sie sind standardmäßig <b>unveränderlich</b>! Soll sich der Wert ändern, schreibst du <code>let mut</code>:</p>
<pre><code>let name = "Mia";
let mut punkte = 10;
punkte += 5;   // geht nur wegen mut</code></pre>
<p>In <code>println!</code> setzt du Werte mit <code>{}</code> ein:</p>
<pre><code>println!("{} hat {} Punkte", name, punkte);
println!("{name} hat {punkte} Punkte");   // Kurzform</code></pre>`,
      starter: `fn main() {\n    \n}\n`,
      solution: `fn main() {\n    let name = "Mia";\n    let alter = 15;\n    println!("{} ist {} Jahre alt.", name, alter);\n}`,
      hints: ["let name = \"Mia\"; let alter = 15;", "println!(\"{} ist {} Jahre alt.\", name, alter);"]
    },
    rechnen: {
      text: `<pre><code>println!("{}", 7 / 2);     // 3
println!("{}", 7 % 2);     // 1
println!("{}", 7.0 / 2.0); // 3.5</code></pre>
<p>Rust mischt Ganz- und Kommazahlen nicht automatisch: <code>7.0 / 2</code> ist ein Fehler.</p>`,
      starter: `fn main() {\n    let breite = 12;\n    let hoehe = 7;\n    \n}\n`,
      solution: `fn main() {\n    let breite = 12;\n    let hoehe = 7;\n    println!("{}", breite * hoehe);\n    println!("{}", 2 * (breite + hoehe));\n}`,
      hints: ["println!(\"{}\", breite * hoehe);"]
    },
    eingabe: {
      text: `<p>Eingaben zu lesen ist in Rust etwas ausführlicher. Ein bewährtes Muster: die ganze Eingabe lesen und in „Wörter“ zerlegen:</p>
<pre><code>use std::io::Read;

let mut eingabe = String::new();
std::io::stdin().read_to_string(&amp;mut eingabe).unwrap();
let mut woerter = eingabe.split_whitespace();
let a: i64 = woerter.next().unwrap().parse().unwrap();</code></pre>
<p><code>i64</code> ist eine ganze Zahl mit 64 Bit. <code>unwrap()</code> heißt: „Ich bin sicher, dass das klappt – sonst brich ab.“</p>`,
      starter: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let mut woerter = eingabe.split_whitespace();\n    let a: i64 = woerter.next().unwrap().parse().unwrap();\n    let b: i64 = woerter.next().unwrap().parse().unwrap();\n    \n}\n`,
      solution: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let mut woerter = eingabe.split_whitespace();\n    let a: i64 = woerter.next().unwrap().parse().unwrap();\n    let b: i64 = woerter.next().unwrap().parse().unwrap();\n    println!("{}", a + b);\n}`,
      hints: ["println!(\"{}\", a + b);"]
    },
    ifelse: {
      text: `<p>Wie in Go stehen um die Bedingung keine Klammern:</p>
<pre><code>if temperatur > 25 {
    println!("Freibad!");
} else if temperatur > 15 {
    println!("Schön draußen.");
} else {
    println!("Jacke an.");
}</code></pre>`,
      starter: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let punkte: i64 = eingabe.trim().parse().unwrap();\n    \n}\n`,
      solution: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let punkte: i64 = eingabe.trim().parse().unwrap();\n    if punkte >= 50 {\n        println!("bestanden");\n    } else {\n        println!("nicht bestanden");\n    }\n}`,
      hints: ["if punkte >= 50 { ... } else { ... }"]
    },
    schleifen: {
      text: `<pre><code>for i in 1..=5 {     // 1 bis einschließlich 5
    println!("{}", i);
}

let mut z = 3;
while z > 0 {
    println!("{}", z);
    z -= 1;
}</code></pre>
<p><code>1..5</code> wäre 1 bis 4, <code>1..=5</code> schließt die 5 ein.</p>`,
      starter: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let n: i64 = eingabe.trim().parse().unwrap();\n    let mut summe = 0;\n    \n    println!("{}", summe);\n}\n`,
      solution: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let n: i64 = eingabe.trim().parse().unwrap();\n    let mut summe = 0;\n    for i in 1..=n {\n        summe += i;\n    }\n    println!("{}", summe);\n}`,
      hints: ["for i in 1..=n { summe += i; }"]
    },
    funktionen: {
      text: `<p>Funktionen mit <code>fn</code>, Typen hinter einem Doppelpunkt, der Rückgabetyp hinter <code>-&gt;</code>. Der letzte Ausdruck ohne Semikolon ist automatisch der Rückgabewert:</p>
<pre><code>fn quadrat(x: i64) -> i64 {
    x * x
}</code></pre>`,
      starter: `use std::io::Read;\n\nfn ist_schaltjahr(jahr: i64) -> bool {\n    false // ändere diese Zeile\n}\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let jahr: i64 = eingabe.trim().parse().unwrap();\n    if ist_schaltjahr(jahr) {\n        println!("Schaltjahr");\n    } else {\n        println!("kein Schaltjahr");\n    }\n}\n`,
      solution: `use std::io::Read;\n\nfn ist_schaltjahr(jahr: i64) -> bool {\n    (jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0\n}\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let jahr: i64 = eingabe.trim().parse().unwrap();\n    if ist_schaltjahr(jahr) {\n        println!("Schaltjahr");\n    } else {\n        println!("kein Schaltjahr");\n    }\n}`,
      hints: ["(jahr % 4 == 0 && jahr % 100 != 0) || jahr % 400 == 0"]
    },
    arrays: {
      text: `<p>Ein <code>Vec</code> ist eine Liste, die wachsen kann:</p>
<pre><code>let mut zahlen: Vec&lt;i64&gt; = Vec::new();
zahlen.push(5);
zahlen.push(8);
println!("{}", zahlen.len());  // 2

for &amp;z in &amp;zahlen {             // jedes Element ansehen
    println!("{}", z);
}</code></pre>`,
      starter: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let mut woerter = eingabe.split_whitespace();\n    let n: usize = woerter.next().unwrap().parse().unwrap();\n    let mut zahlen: Vec<i64> = Vec::new();\n    for _ in 0..n {\n        zahlen.push(woerter.next().unwrap().parse().unwrap());\n    }\n    \n}\n`,
      solution: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let mut woerter = eingabe.split_whitespace();\n    let n: usize = woerter.next().unwrap().parse().unwrap();\n    let mut zahlen: Vec<i64> = Vec::new();\n    for _ in 0..n {\n        zahlen.push(woerter.next().unwrap().parse().unwrap());\n    }\n    let mut groesste = zahlen[0];\n    for &z in &zahlen {\n        if z > groesste {\n            groesste = z;\n        }\n    }\n    println!("{}", groesste);\n}`,
      hints: ["let mut groesste = zahlen[0];", "for &z in &zahlen { if z > groesste { groesste = z; } }"],
      forbid: [/\.max\s*\(/]
    },
    strings: {
      text: `<p>Rust-Strings sind UTF-8. Über die einzelnen Zeichen läufst du mit <code>.chars()</code>; <code>.rev()</code> dreht die Reihenfolge um, <code>.collect()</code> baut daraus wieder einen String:</p>
<pre><code>let wort = "Hallo";
for c in wort.chars() {
    println!("{}", c);
}
let anzahl = wort.chars().count();   // 5</code></pre>`,
      starter: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let wort = eingabe.trim();\n    \n}\n`,
      solution: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let wort = eingabe.trim();\n    let rueckwaerts: String = wort.chars().rev().collect();\n    println!("{}", rueckwaerts);\n    println!("{}", wort.chars().count());\n}`,
      hints: ["let rueckwaerts: String = wort.chars().rev().collect();", "wort.chars().count() liefert die Anzahl der Zeichen."]
    },
    fizzbuzz: {
      text: `<p>Rust hat ein mächtiges <code>match</code>. Damit kannst du z. B. ein Paar von Resten auf einmal prüfen:</p>
<pre><code>match (i % 3, i % 5) {
    (0, 0) =&gt; println!("..."),
    (0, _) =&gt; println!("..."),   // _ = egal
    _ =&gt; println!("{}", i),
}</code></pre>
<p>Natürlich klappt es auch mit <code>if / else if / else</code>.</p>`,
      starter: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let n: i64 = eingabe.trim().parse().unwrap();\n    for i in 1..=n {\n        \n    }\n}\n`,
      solution: `use std::io::Read;\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let n: i64 = eingabe.trim().parse().unwrap();\n    for i in 1..=n {\n        match (i % 3, i % 5) {\n            (0, 0) => println!("FizzBuzz"),\n            (0, _) => println!("Fizz"),\n            (_, 0) => println!("Buzz"),\n            _ => println!("{}", i),\n        }\n    }\n}`,
      hints: ["match (i % 3, i % 5) { (0, 0) => ..., (0, _) => ..., (_, 0) => ..., _ => ... }"]
    },
    primzahlen: {
      text: `<p>Sammle die Primzahlen als Strings in einem <code>Vec&lt;String&gt;</code> und verbinde sie mit <code>.join(" ")</code>. Eine Zahl wird mit <code>z.to_string()</code> zu Text.</p>`,
      starter: `use std::io::Read;\n\nfn ist_prim(z: i64) -> bool {\n    false // ändere das\n}\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let n: i64 = eingabe.trim().parse().unwrap();\n    let mut teile: Vec<String> = Vec::new();\n    \n    println!("{}", teile.join(" "));\n}\n`,
      solution: `use std::io::Read;\n\nfn ist_prim(z: i64) -> bool {\n    if z < 2 {\n        return false;\n    }\n    let mut t = 2;\n    while t * t <= z {\n        if z % t == 0 {\n            return false;\n        }\n        t += 1;\n    }\n    true\n}\n\nfn main() {\n    let mut eingabe = String::new();\n    std::io::stdin().read_to_string(&mut eingabe).unwrap();\n    let n: i64 = eingabe.trim().parse().unwrap();\n    let mut teile: Vec<String> = Vec::new();\n    for z in 2..=n {\n        if ist_prim(z) {\n            teile.push(z.to_string());\n        }\n    }\n    println!("{}", teile.join(" "));\n}`,
      hints: ["ist_prim: while t * t <= z { if z % t == 0 { return false; } t += 1; }", "teile.push(z.to_string());"]
    }
  }
});
