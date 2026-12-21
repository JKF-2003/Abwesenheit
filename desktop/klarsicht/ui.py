"""Benutzeroberfläche (tkinter): Einstellungen, Hinweis-Overlay und Sperrbildschirm."""

from __future__ import annotations

import logging
import os
import queue
import time
import tkinter as tk
from datetime import datetime
from pathlib import Path
from tkinter import messagebox, ttk

from klarsicht import APP_NAME, __version__, protection, relapse, system, whatsapp
from klarsicht.blocklist import apply_hosts, load_base_domains, normalize_host
from klarsicht.config import DEFAULT_MESSAGE, Store, config_dir
from klarsicht.guard import Guard

log = logging.getLogger(__name__)

DARK = "#12312A"
DARKER = "#0E2420"
ACCENT = "#2E7D6B"
LIGHT = "#A8D5C8"
REDIRECT_MODES = {
    "message": "Hinweis mit meiner Nachricht anzeigen",
    "program": "Sofort mein Programm starten (ohne Hinweis)",
    "url": "Sofort meine Webseite öffnen (ohne Hinweis)",
    "none": "Nichts weiter (nur schließen)",
}
SENSITIVITY_TEXT = {1: "1 – nur eindeutige Fälle", 2: "2 – zurückhaltend", 3: "3 – ausgewogen (empfohlen)",
                    4: "4 – streng", 5: "5 – sehr streng (mehr Fehlalarme)"}


class Overlay:
    """Bildschirmfüllendes, immer oben liegendes Fenster (über alle Monitore unter Windows)."""

    def __init__(self, app: "App"):
        self.app = app
        self.win: tk.Toplevel | None = None
        self.mode: str | None = None
        self._after: str | None = None

    @property
    def visible(self) -> bool:
        return self.win is not None and self.win.winfo_viewable()

    def _create(self, bg: str) -> tk.Frame:
        self.destroy()
        win = tk.Toplevel(self.app.root)
        win.configure(bg=bg)
        win.overrideredirect(True)
        pw, ph = win.winfo_screenwidth(), win.winfo_screenheight()
        vs = system.virtual_screen()
        if vs and vs[2] >= pw and vs[3] >= ph:
            x, y, w, h = vs
        else:
            x, y, w, h = 0, 0, pw, ph
        win.geometry(f"{w}x{h}+{x}+{y}")  # "+-1920" = links vom Hauptmonitor
        win.attributes("-topmost", True)
        win.protocol("WM_DELETE_WINDOW", lambda: None)  # Alt+F4 ignorieren
        win.bind("<Alt-F4>", lambda e: "break")
        self.win = win
        frame = tk.Frame(win, bg=bg)
        # Inhalt in die Mitte des Hauptmonitors (der liegt bei 0,0 – das Fenster beginnt bei x,y).
        frame.place(x=pw // 2 - x, y=ph // 2 - y, anchor="center")
        self.app.guard.overlay_visible.set()
        return frame

    def _finish(self):
        """Fenster wirklich zeichnen und nach vorne holen (unter Windows sonst teils leer)."""
        if self.win is None:
            return
        try:
            self.win.update_idletasks()
            self.win.deiconify()
            self.win.lift()
            self.win.attributes("-topmost", True)
            self.win.focus_force()
            self.win.update()
        except tk.TclError:
            pass

    def _fallback(self, reason: str, exc: Exception):
        """Falls beim Aufbau etwas schiefgeht: nie einen leeren Bildschirm ohne Knopf zeigen."""
        log.exception("Overlay-Aufbau fehlgeschlagen: %s", exc)
        try:
            f = self._create(DARK)
            self.mode = "message"
            tk.Label(f, text="Klarsicht hat blockiert", fg="white", bg=DARK, font=("Arial", 26, "bold")).pack()
            tk.Label(f, text=reason, fg="white", bg=DARK, font=("Arial", 13)).pack(pady=12)
            tk.Button(f, text="Weiter", width=24, font=("Arial", 13), command=self.destroy).pack(pady=10)
            self._finish()
        except Exception:  # noqa: BLE001
            log.exception("Auch die Ersatzanzeige ist fehlgeschlagen")
            self.destroy()

    def destroy(self):
        if self._after:
            try:
                self.app.root.after_cancel(self._after)
            except tk.TclError:
                pass
            self._after = None
        if self.win is not None:
            self.win.destroy()
        self.win = None
        self.mode = None
        self.app.guard.overlay_visible.clear()

    def hide(self):
        if self.win is not None and self.mode == "lock":
            self.win.withdraw()
            self.app.guard.overlay_visible.clear()

    def unhide(self):
        if self.win is not None:
            self.win.deiconify()
            self.win.lift()
            self.win.attributes("-topmost", True)
            self.app.guard.overlay_visible.set()

    @staticmethod
    def _label(parent, text, size, bold=False, fg="white", bg=DARK, wrap=760):
        return tk.Label(parent, text=text, fg=fg, bg=bg, wraplength=wrap, justify="center",
                        font=("Segoe UI", size, "bold" if bold else "normal"))

    # ------------------------------------------------------------------- Hinweis
    def show_message(self, reason: str):
        try:
            self._show_message(reason)
            self._finish()
        except Exception as exc:  # noqa: BLE001
            self._fallback(reason, exc)

    def _show_message(self, reason: str):
        s, st = self.app.store.settings, self.app.store.state
        f = self._create(DARK)
        self.mode = "message"
        self._label(f, "KLARSICHT", 12, True, fg=LIGHT).pack()
        self._label(f, "Klarsicht hat blockiert", 26, True).pack(pady=(4, 0))
        self._label(f, reason, 12, fg=LIGHT).pack(pady=(0, 18))
        self._label(f, s.redirect_message or DEFAULT_MESSAGE, 16).pack(pady=10)
        today = self.app.count_today()
        left = max(0, s.relapse_threshold - len(st.window_log))
        info = f"Heute: {today} Vorfall/Vorfälle"
        if s.lock_enabled:
            info += f" · noch {left} bis zur Sperre ({relapse.format_duration(s.lock_duration_s)})"
        self._label(f, info, 11, fg=LIGHT).pack(pady=(10, 20))
        target = s.redirect_target.strip()
        name = os.path.basename(target.rstrip("/\\")) or target
        auto = bool(target) and s.after_message == "auto"
        offer = bool(target) and s.after_message == "button"
        go = lambda: (self.destroy(), system.launch(target))  # noqa: E731
        btn = tk.Button(f, text=f"Weiter zu {name} (5)" if auto else "Weiter (5)", state="disabled",
                        font=("Segoe UI", 13), width=30, command=go if auto else self.destroy,
                        relief="flat", bg="white", fg=DARK)
        btn.pack()
        open_btn = None
        if offer:
            open_btn = tk.Button(f, text=f"Öffne {name} (5)", state="disabled", font=("Segoe UI", 13), width=30,
                                 command=go, relief="flat", bg="white", fg=DARK)
            open_btn.pack(pady=(8, 0))
        if auto:
            tk.Button(f, text="Nur schließen", font=("Segoe UI", 10), bg=DARK, fg=LIGHT, relief="flat",
                      activebackground=DARK, command=self.destroy).pack(pady=(8, 0))
        remaining = [5]

        def tick():
            remaining[0] -= 1
            if remaining[0] > 0:
                btn.configure(text=f"Weiter zu {name} ({remaining[0]})" if auto else f"Weiter ({remaining[0]})")
                if open_btn:
                    open_btn.configure(text=f"Öffne {name} ({remaining[0]})")
                self._after = self.app.root.after(1000, tick)
                return
            self._after = None
            if auto:
                go()
                return
            btn.configure(text="Weiter", state="normal")
            if open_btn:
                open_btn.configure(text=f"Öffne {name}", state="normal")

        self._after = self.app.root.after(1000, tick)

    # ------------------------------------------------------------------- Sperre
    def show_lock(self):
        if self.mode == "lock" and self.win is not None:
            self.unhide()
            return
        try:
            self._show_lock()
            self._finish()
        except Exception as exc:  # noqa: BLE001
            self._fallback("Computer gesperrt – zu viele Vorfälle", exc)

    def _show_lock(self):
        s = self.app.store.settings
        f = self._create(DARKER)
        self.mode = "lock"
        self._label(f, "KLARSICHT", 12, True, fg=LIGHT, bg=DARKER).pack()
        self._label(f, "Computer gesperrt", 28, True, bg=DARKER).pack()
        countdown = self._label(f, "", 44, True, bg=DARKER)
        countdown.pack(pady=8)
        self._label(f, "Zu viele Vorfälle in kurzer Zeit. Nutze die Pause bewusst – die Sperre endet automatisch.",
                    13, fg=LIGHT, bg=DARKER).pack(pady=(0, 16))
        launchable = [p for p in s.lock_allowed_processes if os.sep in p or "/" in p]
        if s.lock_allowed_processes:
            names = ", ".join(os.path.basename(p) for p in s.lock_allowed_processes)
            self._label(f, f"Erlaubt: {names}", 11, fg=LIGHT, bg=DARKER).pack(pady=(0, 6))
        for path in launchable:
            tk.Button(f, text=f"▶ {os.path.basename(path)} öffnen", font=("Segoe UI", 12), width=32, relief="flat",
                      bg="white", fg=DARK, command=lambda p=path: self._open_allowed(p)).pack(pady=4)

        def tick():
            rest = self.app.store.state.lock_until - time.time()
            if rest <= 0:
                self.destroy()
                self.app.refresh()
                return
            countdown.configure(text=relapse.format_remaining(rest))
            self._after = self.app.root.after(1000, tick)

        tick()

    def _open_allowed(self, path: str):
        self.hide()
        system.launch(path)


class App:
    def __init__(self, background: bool = False):
        self.store = Store()
        self._held_files: list = []
        self._last_protect_fix = 0.0
        self.events: queue.Queue = queue.Queue()
        system.set_dpi_aware()
        self.root = tk.Tk()
        self.root.report_callback_exception = lambda *a: log.error("Tk-Fehler", exc_info=a)
        self.root.title(f"{APP_NAME} {__version__}")
        self.root.geometry("760x620")
        self.root.minsize(680, 560)
        self.root.protocol("WM_DELETE_WINDOW", self.on_close)
        self.guard = Guard(self.store, self.events)
        self.overlay = Overlay(self)
        self.vars: dict[str, tk.Variable] = {}
        self.reporting_until = 0.0
        self._build()
        self._load_into_form()
        self.guard.start()
        self.apply_system_settings(initial=True)
        self.root.after(200, self.poll)
        self.root.after(1000, self.periodic)
        if background:
            self.root.iconify()
        self.root.protocol("WM_SAVE_YOURSELF", self.shutdown_now)
        self.root.after(100, lambda: system.install_shutdown_hook(self.root, self.cleanup))

    # ------------------------------------------------------------------- Aufbau
    def _build(self):
        style = ttk.Style(self.root)
        try:
            style.theme_use("vista" if system.IS_WIN else "clam")
        except tk.TclError:
            pass
        head = tk.Frame(self.root, bg=DARK)
        head.pack(fill="x")
        tk.Label(head, text=APP_NAME, bg=DARK, fg="white", font=("Segoe UI", 20, "bold")).pack(
            anchor="w", padx=16, pady=(12, 0))
        tk.Label(head, text="Dein Schutz vor pornografischen Inhalten", bg=DARK, fg=LIGHT,
                 font=("Segoe UI", 11)).pack(anchor="w", padx=16, pady=(0, 12))

        self.nb = ttk.Notebook(self.root)
        self.nb.pack(fill="both", expand=True, padx=10, pady=10)
        self._tab_status()
        self._tab_detection()
        self._tab_sites()
        self._tab_reaction()
        self._tab_lock()
        self._tab_whatsapp()
        self._tab_protect()

        bar = ttk.Frame(self.root)
        bar.pack(fill="x", padx=10, pady=(0, 10))
        self.save_btn = ttk.Button(bar, text="Speichern", command=self.save)
        self.save_btn.pack(side="right")
        self.msg = ttk.Label(bar, text="")
        self.msg.pack(side="left")

    def _tab(self, title):
        frame = ttk.Frame(self.nb, padding=14)
        self.nb.add(frame, text=title)
        return frame

    def _var(self, key, kind=tk.StringVar):
        v = kind()
        self.vars[key] = v
        return v

    def _check(self, parent, key, text):
        cb = ttk.Checkbutton(parent, text=text, variable=self._var(key, tk.BooleanVar))
        cb.pack(anchor="w", pady=3)
        return cb

    def _toggle_report(self, var: tk.BooleanVar):
        """WhatsApp-Meldung sofort ein-/ausschalten (ohne „Speichern“)."""
        s = self.store.settings
        s.report_enabled = bool(var.get())
        for v in self._report_vars:
            v.set(s.report_enabled)
        self.store.save_settings()
        if s.report_enabled and not whatsapp.normalize_number(s.report_number):
            self.msg.configure(text="WhatsApp-Meldung an – bitte im Reiter „WhatsApp“ eine Nummer eintragen und speichern.")
        else:
            self.msg.configure(text="Nachricht an Vertrauensperson: " + ("AN" if s.report_enabled else "AUS"))

    def _textbox(self, parent, key, height=6):
        t = tk.Text(parent, height=height, width=60, font=("Consolas", 10))
        t.pack(fill="x", pady=(2, 8))
        setattr(self, f"txt_{key}", t)
        return t

    def _tab_status(self):
        f = self._tab("Übersicht")
        self.status_label = ttk.Label(f, text="", font=("Segoe UI", 11), justify="left")
        self.status_label.pack(anchor="w")
        ttk.Separator(f).pack(fill="x", pady=10)
        self.stats_label = ttk.Label(f, text="", font=("Segoe UI", 11), justify="left")
        self.stats_label.pack(anchor="w")
        ttk.Separator(f).pack(fill="x", pady=10)
        row = ttk.Frame(f)
        row.pack(anchor="w")
        if system.IS_WIN and not system.is_admin():
            ttk.Button(row, text="Als Administrator neu starten", command=self.relaunch_admin).pack(side="left")
        ttk.Button(row, text="Einstellungsordner öffnen",
                   command=lambda: system.launch(str(config_dir()))).pack(side="left", padx=6)
        self._check(f, "autostart", "Beim Anmelden automatisch starten")
        ttk.Separator(f).pack(fill="x", pady=10)
        self.overview_report = tk.BooleanVar(value=self.store.settings.report_enabled)
        self._report_vars = [self.overview_report]
        ttk.Checkbutton(f, text="Nachricht an meine Vertrauensperson senden (WhatsApp) – wirkt sofort",
                        variable=self.overview_report,
                        command=lambda: self._toggle_report(self.overview_report)).pack(anchor="w", pady=3)

    def _tab_detection(self):
        f = self._tab("Erkennung")
        self._check(f, "scan_enabled", "Bildschirm regelmäßig auf Nacktheit prüfen (lokal, nichts wird gespeichert)")
        ttk.Label(f, text="Empfindlichkeit der Erkennung:").pack(anchor="w", pady=(10, 0))
        sens = self._var("sensitivity", tk.IntVar)
        self.sens_text = ttk.Label(f, text="")
        scale = ttk.Scale(f, from_=1, to=5, orient="horizontal", length=320,
                          command=lambda v: (sens.set(round(float(v))), self._update_sens()))
        scale.pack(anchor="w")
        self.sens_scale = scale
        self.sens_text.pack(anchor="w")
        self._check(f, "block_covered", "Unterwäsche und Bademode ebenfalls blockieren (Standard: aus)")
        self._check(f, "scan_skip_camera", "Kamera-App nicht scannen (z. B. beim Fotografieren von Hand oder Füßen)")
        ttk.Label(f, text="Scan-Intervall in Sekunden:").pack(anchor="w", pady=(10, 0))
        ttk.Spinbox(f, from_=0.5, to=10, increment=0.5, width=6,
                    textvariable=self._var("scan_interval_s", tk.DoubleVar)).pack(anchor="w")
        ttk.Label(f, text="Programme, die nicht gescannt werden (Prozessname, einer pro Zeile):").pack(
            anchor="w", pady=(10, 0))
        self._textbox(f, "scan_exempt_processes", 4)

    def _update_sens(self):
        self.sens_text.configure(text=SENSITIVITY_TEXT.get(self.vars["sensitivity"].get(), ""))

    def _tab_sites(self):
        f = self._tab("Apps & Webseiten")
        self._check(f, "hosts_blocking", "Pornoseiten systemweit über die hosts-Datei sperren (Administratorrechte)")
        self._check(f, "keyword_domains", "Verdächtige Adressen (z. B. mit „porn“, „hentai“) sperren – Suchbegriffe "
                                          "bleiben erlaubt")
        ttk.Label(f, text="Eigene gesperrte Webseiten (eine Domain pro Zeile):").pack(anchor="w", pady=(8, 0))
        self._textbox(f, "custom_domains", 5)
        ttk.Label(f, text="Gesperrte Programme (Prozessname, z. B. „app.exe“, einer pro Zeile):").pack(anchor="w")
        self._textbox(f, "blocked_processes", 4)
        ttk.Button(f, text="Laufende Programme anzeigen", command=self.show_processes).pack(anchor="w")

    def _tab_reaction(self):
        f = self._tab("Reaktion")
        self._check(f, "close_tab", "Inhalt sofort schließen (Browser-Tab schließen bzw. Fenster minimieren)")
        ttk.Label(f, text="Danach:").pack(anchor="w", pady=(10, 0))
        mode = self._var("redirect_mode")
        for key, text in REDIRECT_MODES.items():
            ttk.Radiobutton(f, text=text, value=key, variable=mode).pack(anchor="w")
        ttk.Label(f, text="Mein Programm bzw. meine Webseite für Umleitungen (Pfad oder https://…):").pack(
            anchor="w", pady=(10, 0))
        ttk.Entry(f, textvariable=self._var("redirect_target"), width=70).pack(anchor="w")
        ttk.Label(f, text="Nach dem Hinweis-Bildschirm:").pack(anchor="w", pady=(10, 0))
        after = self._var("after_message")
        for key, text in (("none", "Nur „Weiter“-Knopf"), ("button", "Knopf „Öffnen“ anzeigen – ich entscheide selbst"),
                          ("auto", "Nach 5 Sekunden automatisch öffnen")):
            ttk.Radiobutton(f, text=text, value=key, variable=after).pack(anchor="w")
        ttk.Label(f, text="Meine Nachricht:").pack(anchor="w", pady=(10, 0))
        self._textbox(f, "redirect_message", 5)

    def _tab_lock(self):
        f = self._tab("Sperre")
        self._check(f, "lock_enabled", "Computer bei zu vielen Vorfällen sperren")
        grid = ttk.Frame(f)
        grid.pack(anchor="w", pady=8)
        ttk.Label(grid, text="Sperr-Empfindlichkeit: sperren nach").grid(row=0, column=0, sticky="w")
        ttk.Spinbox(grid, from_=1, to=20, width=5, textvariable=self._var("relapse_threshold", tk.IntVar)).grid(
            row=0, column=1, padx=6)
        ttk.Label(grid, text="Vorfällen").grid(row=0, column=2, sticky="w")
        ttk.Label(grid, text="innerhalb von (Minuten)").grid(row=1, column=0, sticky="w", pady=4)
        ttk.Spinbox(grid, from_=5, to=1440, increment=5, width=5,
                    textvariable=self._var("relapse_window_min", tk.IntVar)).grid(row=1, column=1, padx=6)
        self._duration_widget(f)
        ttk.Label(f, text="Während der Sperre erlaubte Programme – Prozessname („spotify.exe“) oder vollständiger "
                          "Pfad (dann gibt es einen Start-Knopf auf dem Sperrbildschirm):", wraplength=680).pack(
            anchor="w", pady=(10, 0))
        self._textbox(f, "lock_allowed_processes", 5)

    def _tab_whatsapp(self):
        f = self._tab("WhatsApp")
        cb = self._check(f, "report_enabled",
                         "Nach jedem Rückfall meine Vertrauensperson per WhatsApp benachrichtigen (wirkt sofort)")
        rv = self.vars["report_enabled"]
        self._report_vars.append(rv)
        cb.configure(command=lambda: self._toggle_report(rv))
        ttk.Label(f, text="WhatsApp-Nummer der Person (mit Ländervorwahl, z. B. +49 176 1234567):").pack(
            anchor="w", pady=(10, 0))
        ttk.Entry(f, textvariable=self._var("report_number"), width=30).pack(anchor="w")
        ttk.Label(f, text="Nachricht (dein Grund wird darunter angehängt):").pack(anchor="w", pady=(10, 0))
        ttk.Entry(f, textvariable=self._var("report_text"), width=60).pack(anchor="w")
        self._check(f, "report_autosend", "Automatisch senden (Windows: drückt in WhatsApp Enter)")
        self._check(f, "protect_notify", "Auch benachrichtigen, wenn ich eine Freigabe zum Deinstallieren anfordere")
        ttk.Label(f, wraplength=680, justify="left", text=(
            "Nach einem Rückfall fragt Klarsicht nach dem Grund und öffnet WhatsApp (Desktop-App, sonst WhatsApp "
            "Web) mit der fertigen Nachricht. Bei einem Fehlalarm kannst du das Senden überspringen.")).pack(
            anchor="w", pady=(12, 0))

    def _duration_widget(self, parent):
        """Sperrdauer: logarithmischer Schieberegler (1 Sek … 24 Std), ±-Knöpfe, Schnellwahl."""
        box = ttk.LabelFrame(parent, text="Dauer der Sperre", padding=8)
        box.pack(fill="x", pady=(4, 4))
        dur = self._var("lock_duration_s", tk.IntVar)
        self.dur_label = ttk.Label(box, text="", font=("Segoe UI", 14, "bold"))
        self.dur_label.pack(anchor="w")
        self._dur_sync = False

        def on_slide(v):
            if not self._dur_sync:
                dur.set(relapse.duration_from_slider(float(v)))
                self.dur_label.configure(text=relapse.format_duration(dur.get()))

        self.dur_scale = ttk.Scale(box, from_=0, to=relapse.SLIDER_MAX, orient="horizontal", length=480,
                                   command=on_slide)
        self.dur_scale.pack(anchor="w", fill="x")
        fine = ttk.Frame(box)
        fine.pack(anchor="w", pady=4)
        for label, delta in (("−1 Min", -60), ("−1 Sek", -1), ("+1 Sek", 1), ("+1 Min", 60)):
            ttk.Button(fine, text=label, width=8,
                       command=lambda d=delta: self._set_duration(dur.get() + d)).pack(side="left", padx=2)
        presets = ttk.Frame(box)
        presets.pack(anchor="w")
        for sec, label in relapse.PRESETS:
            ttk.Button(presets, text=label, width=7,
                       command=lambda x=sec: self._set_duration(x)).pack(side="left", padx=1)

    def _set_duration(self, sec):
        sec = relapse.clamp_duration(sec)
        self.vars["lock_duration_s"].set(sec)
        self._dur_sync = True
        self.dur_scale.set(relapse.duration_to_slider(sec))
        self._dur_sync = False
        self.dur_label.configure(text=relapse.format_duration(sec))

    # ------------------------------------------------------------------- Formular
    LIST_KEYS = ("custom_domains", "blocked_processes", "scan_exempt_processes", "lock_allowed_processes")

    def _load_into_form(self):
        s = self.store.settings
        for key, var in self.vars.items():
            var.set(getattr(s, key))
        self.overview_report.set(s.report_enabled)
        self.sens_scale.set(s.sensitivity)
        self._set_duration(s.lock_duration_s)
        self._update_sens()
        for key in self.LIST_KEYS:
            t: tk.Text = getattr(self, f"txt_{key}")
            t.delete("1.0", "end")
            t.insert("1.0", "\n".join(getattr(s, key)))
        t = self.txt_redirect_message
        t.delete("1.0", "end")
        t.insert("1.0", s.redirect_message)

    def save(self):
        if relapse.is_locked(self.store):
            messagebox.showinfo(APP_NAME, "Während der Sperre lassen sich die Einstellungen nicht ändern.")
            return
        if protection.guarding(self.settings_phase()[0]):
            self._load_into_form()  # nicht übernommene Änderungen zurücksetzen
            self.settings_request()
            return
        s = self.store.settings
        notify_before = s.protect_notify
        try:
            for key, var in self.vars.items():
                setattr(s, key, var.get())
        except tk.TclError:
            messagebox.showerror(APP_NAME, "Bitte nur gültige Zahlen eingeben.")
            return
        s.sensitivity = max(1, min(5, int(s.sensitivity)))
        s.relapse_threshold = max(1, int(s.relapse_threshold))
        s.lock_duration_s = relapse.clamp_duration(s.lock_duration_s)
        s.scan_interval_s = max(0.5, float(s.scan_interval_s))
        for key in self.LIST_KEYS:
            text = getattr(self, f"txt_{key}").get("1.0", "end")
            items = [x.strip() for x in text.replace(",", "\n").splitlines() if x.strip()]
            if key == "custom_domains":
                items = [h for h in (normalize_host(x) for x in items) if h]
            setattr(s, key, items)
        s.redirect_message = self.txt_redirect_message.get("1.0", "end").strip() or DEFAULT_MESSAGE
        blocked = []
        if self.core_locked():
            blocked = [k for k in protection.GUARDED_SETTINGS if not getattr(s, k)]
            for k in blocked:
                setattr(s, k, True)
        if self.guarding():
            if notify_before and not s.protect_notify:  # Benachrichtigung nur mit Freigabe abschaltbar
                s.protect_notify = True
                blocked.append("protect_notify")
        if blocked:
            messagebox.showinfo(APP_NAME, "Schutz aktiv: Erkennung, Webseiten-Sperre, Sperre, Autostart und die "
                                          "Benachrichtigung bei Freigabe-Anfragen bleiben an. Zum Ausschalten im "
                                          "Reiter „Schutz“ eine Freigabe anfordern.")
        self.store.save_settings()
        self.apply_system_settings()
        self._load_into_form()

    def apply_system_settings(self, initial=False):
        s = self.store.settings
        notes = []
        if s.hosts_blocking or not initial:
            ok, text = apply_hosts(load_base_domains() + s.custom_domains, s.hosts_blocking)
            if s.hosts_blocking or ok:
                notes.append(text)
        if not initial:
            ok, text = system.set_autostart(s.autostart)
            if s.autostart or ok:
                notes.append(text)
            notes.insert(0, "Gespeichert.")
        self.msg.configure(text="  ".join(notes))
        self.refresh()

    # ------------------------------------------------------------------- Deinstallations-Schutz
    def _tab_protect(self):
        f = self._tab("Schutz")
        ttk.Label(f, text="Deinstallations-Schutz", font=("Segoe UI", 13, "bold")).pack(anchor="w")
        ttk.Label(f, wraplength=680, justify="left", text=(
            "Eingeschaltet lässt sich Klarsicht nicht mehr spontan beenden, abschalten oder löschen – nur nach "
            "einer Wartezeit. So entfernst du es nicht im schwachen Moment, aber jederzeit mit Abstand.\n\n"
            "Was dann passiert: Beenden ist gesperrt, Erkennung/Webseiten-Sperre/Sperre/Autostart bleiben an, "
            "ein Wächter startet Klarsicht jede Minute neu, falls es beendet wurde, die Programmdateien lassen "
            "sich nicht löschen und die hosts-Sperre wird wiederhergestellt.")).pack(anchor="w", pady=(4, 10))
        self.protect_status = ttk.Label(f, text="", font=("Segoe UI", 11, "bold"), wraplength=680, justify="left")
        self.protect_status.pack(anchor="w", pady=(0, 8))
        row = ttk.Frame(f)
        row.pack(anchor="w")
        ttk.Label(row, text="Wartezeit für eine Freigabe:").pack(side="left")
        self.protect_choice = tk.StringVar()
        self.protect_combo = ttk.Combobox(row, textvariable=self.protect_choice, state="readonly", width=24,
                                          values=[t for _, t in protection.CHOICES])
        self.protect_combo.pack(side="left", padx=6)
        btns = ttk.Frame(f)
        btns.pack(anchor="w", pady=10)
        self.protect_btn1 = ttk.Button(btns, text="", command=lambda: None)
        self.protect_btn1.pack(side="left")
        self.protect_btn2 = ttk.Button(btns, text="", command=lambda: None)
        self.protect_btn2.pack(side="left", padx=8)
        ttk.Separator(f).pack(fill="x", pady=12)
        ttk.Label(f, text="Einstellungs-Schutz (ohne Nachricht)", font=("Segoe UI", 13, "bold")).pack(anchor="w")
        ttk.Label(f, wraplength=680, justify="left", text=(
            "Vor jeder Änderung der Einstellungen musst du eine Wartezeit abwarten, danach sind sie 15 Minuten frei. "
            "Erst dann lassen sich auch einzelne Schutzfunktionen ausschalten. Es wird niemand benachrichtigt.")).pack(
            anchor="w", pady=(4, 6))
        srow = ttk.Frame(f)
        srow.pack(anchor="w")
        ttk.Label(srow, text="Wartezeit:").pack(side="left")
        self.settings_choice = tk.StringVar(value=protection.settings_label(self.store.settings.settings_wait_s))
        ttk.Combobox(srow, textvariable=self.settings_choice, state="readonly", width=14,
                     values=[t for _, t in protection.SETTINGS_CHOICES]).pack(side="left", padx=6)
        ttk.Button(srow, text="Übernehmen", command=self.settings_wait_apply).pack(side="left")
        self.settings_status = ttk.Label(f, text="", wraplength=680, justify="left")
        self.settings_status.pack(anchor="w", pady=(6, 0))
        ttk.Label(f, wraplength=680, justify="left", foreground="#666", text=(
            "Notausgang: Mit Administratorrechten (Aufgabenplanung, Task-Manager, abgesicherter Modus) lässt sich "
            "Klarsicht immer entfernen – der Schutz soll dich bremsen, nicht einsperren.")).pack(anchor="w", pady=(16, 0))

    def protection_phase(self) -> tuple[str, float]:
        return protection.of_store(self.store, time.time())

    def guarding(self) -> bool:
        return protection.guarding(self.protection_phase()[0])

    def settings_phase(self) -> tuple[str, float]:
        return protection.settings_of_store(self.store, time.time())

    def core_locked(self) -> bool:
        return protection.core_locked(self.protection_phase()[0], self.settings_phase()[0])

    def settings_request(self):
        phase, rest = self.settings_phase()
        wait = protection.settings_label(self.store.settings.settings_wait_s)
        if phase == "pending":
            if messagebox.askyesno(APP_NAME, f"Die Einstellungen sind in {protection.format_remaining(rest)} frei.\n\n"
                                             "Anfrage abbrechen?"):
                self.store.state.settings_requested_at = 0.0
                self.store.save_state()
        elif messagebox.askyesno(APP_NAME, f"Die Einstellungen sind geschützt.\n\nFreigabe anfordern? Nach {wait} "
                                           "kannst du 15 Minuten lang alles ändern. Es wird niemand benachrichtigt."):
            self.store.state.settings_requested_at = time.time()
            self.store.save_state()
        self.refresh()

    def settings_wait_apply(self):
        s = self.store.settings
        sec = next((v for v, t in protection.SETTINGS_CHOICES if t == self.settings_choice.get()), 0)
        phase = self.settings_phase()[0]
        if sec < s.settings_wait_s and phase not in ("off", "released"):
            messagebox.showinfo(APP_NAME, "Ausschalten oder verkürzen geht nur, während die Einstellungen frei sind. "
                                          "Klicke unten auf „Änderung freischalten…“.")
            self.settings_choice.set(protection.settings_label(s.settings_wait_s))
            return
        s.settings_wait_s = sec
        self.store.state.settings_requested_at = 0.0
        self.store.save_settings()
        self.store.save_state()
        self.msg.configure(text=f"Einstellungs-Schutz: {protection.settings_label(sec)}")
        self.refresh()

    def _refresh_protect(self):
        phase, rest = self.protection_phase()
        s = self.store.settings
        wait = protection.label(s.protect_cooldown_s)
        if not self.protect_choice.get() or phase in ("active", "pending"):
            current = next((t for v, t in protection.CHOICES if v == s.protect_cooldown_s),
                           protection.label(protection.DEFAULT_COOLDOWN_S) + " (empfohlen)")
            self.protect_choice.set(current)
        self.protect_combo.configure(state="readonly" if phase in ("off", "released") else "disabled")
        b1, b2 = self.protect_btn1, self.protect_btn2
        b2.pack_forget()
        if phase == "off":
            text = "Aus – Klarsicht lässt sich jederzeit beenden und entfernen."
            b1.configure(text="Schutz einschalten", command=self.protect_enable)
        elif phase == "active":
            text = f"Aktiv. Wartezeit für eine Freigabe: {wait}."
            if system.IS_WIN and not system.is_admin():
                text += "\n⚠ Ohne Administratorrechte gibt es keinen Wächter und keine hosts-Sperre."
            b1.configure(text="Freigabe anfordern", command=self.protect_request)
        elif phase == "pending":
            text = (f"Freigabe angefordert – noch {protection.format_remaining(rest)}. Danach hast du 60 Minuten "
                    "Zeit, den Schutz auszuschalten oder Klarsicht zu entfernen.")
            b1.configure(text="Anfrage abbrechen", command=self.protect_cancel)
        else:
            text = (f"Freigegeben – noch {protection.format_remaining(rest)}. Danach ist der Schutz automatisch "
                    "wieder aktiv.")
            b1.configure(text="Nur Schutz ausschalten", command=self.protect_disable)
            b2.configure(text="Klarsicht vollständig entfernen", command=self.protect_uninstall)
            b2.pack(side="left", padx=8)
        self.protect_status.configure(text=text)

    def _apply_protection(self):
        """Bei aktivem Schutz: Wächter, Dateien festhalten, wichtige Schalter an, hosts wiederherstellen."""
        guard = self.guarding()
        s = self.store.settings
        if guard:
            if not self._held_files:
                self._held_files = system.hold_files(Path(__file__).resolve().parent)
            if time.time() - self._last_protect_fix > 60:
                self._last_protect_fix = time.time()
                if system.is_admin():
                    if s.hosts_blocking:
                        apply_hosts(load_base_domains() + s.custom_domains, True)
                    if not system.watchdog_installed():
                        system.set_watchdog(True)
                        system.set_autostart(True)
        elif self._held_files:
            for h in self._held_files:
                try:
                    h.close()
                except OSError:
                    pass
            self._held_files = []

    def protect_enable(self):
        s = self.store.settings
        sec = next((v for v, t in protection.CHOICES if t == self.protect_choice.get()), protection.DEFAULT_COOLDOWN_S)
        if system.IS_WIN and not system.is_admin():
            if not messagebox.askyesno(APP_NAME, "Ohne Administratorrechte ist der Schutz schwach (kein Wächter, "
                                                 "keine hosts-Sperre). Trotzdem einschalten?\n\nTipp: In der Übersicht "
                                                 "„Als Administrator neu starten“."):
                return
        if not messagebox.askyesno(APP_NAME, (
                f"Deinstallations-Schutz einschalten?\n\nDanach kannst du Klarsicht nur noch so beenden oder "
                f"entfernen:\n1. Hier „Freigabe anfordern“\n2. {protection.label(sec)} warten\n"
                f"3. Innerhalb von 60 Minuten ausschalten/entfernen"
                + ("\n\nDeine Vertrauensperson bekommt eine WhatsApp-Nachricht, wenn du eine Freigabe anforderst."
                   if self._report_ready() else ""))):
            return
        s.protect_enabled = True
        s.protect_cooldown_s = sec
        for key in protection.GUARDED_SETTINGS:
            setattr(s, key, True)
        self.store.state.protect_requested_at = 0.0
        self.store.save_settings()
        self.store.save_state()
        notes = [system.set_autostart(True)[1]]
        if system.IS_WIN:
            notes.append(system.set_watchdog(True)[1])
        self._last_protect_fix = 0.0
        self._load_into_form()
        self._apply_protection()
        self.msg.configure(text="Schutz eingeschaltet. " + " · ".join(notes))
        self.refresh()

    def _report_ready(self) -> bool:
        s = self.store.settings
        return bool(s.protect_notify and s.report_enabled and whatsapp.normalize_number(s.report_number))

    def protect_request(self):
        wait = protection.label(self.store.settings.protect_cooldown_s)
        if not messagebox.askyesno(APP_NAME, (
                f"Freigabe anfordern?\n\nNach {wait} kannst du Klarsicht 60 Minuten lang ausschalten oder entfernen. "
                "Du kannst die Anfrage jederzeit abbrechen.\n\nBist du gerade in einem schwachen Moment? Dann warte "
                "lieber erst ab.")):
            return
        self.store.state.protect_requested_at = time.time()
        self.store.save_state()
        if self._report_ready():
            s = self.store.settings
            whatsapp.open_chat(whatsapp.normalize_number(s.report_number),
                               "Info von Klarsicht: Ich habe die Freigabe zum Deinstallieren angefordert. "
                               f"Sie wird in {wait} wirksam.", s.report_autosend)
        self.refresh()

    def protect_cancel(self):
        self.store.state.protect_requested_at = 0.0
        self.store.save_state()
        self.refresh()

    def protect_disable(self):
        if self.protection_phase()[0] != "released":
            return
        self.store.settings.protect_enabled = False
        self.store.state.protect_requested_at = 0.0
        self.store.save_settings()
        self.store.save_state()
        system.set_watchdog(False)
        self._apply_protection()
        self.msg.configure(text="Schutz ausgeschaltet.")
        self.refresh()

    def protect_uninstall(self):
        if self.protection_phase()[0] != "released":
            return
        if not messagebox.askyesno(APP_NAME, "Klarsicht vollständig entfernen?\n\nWächter, Autostart und "
                                             "hosts-Sperre werden entfernt und Klarsicht beendet. Danach kannst du "
                                             "den Klarsicht-Ordner löschen."):
            return
        self.protect_disable()
        system.set_autostart(False)
        apply_hosts([], False)
        folder = Path(__file__).resolve().parent.parent
        messagebox.showinfo(APP_NAME, f"Erledigt. Lösche jetzt den Ordner:\n{folder}\n\n"
                                      f"Deine Einstellungen liegen in:\n{config_dir()}")
        system.launch(str(folder))
        self.quit(force=True)

    def _show_requested(self):
        """Ein zweiter Start (z. B. Doppelklick auf die .bat) holt das Fenster nach vorne."""
        flag = config_dir() / "show.flag"
        if flag.exists():
            try:
                flag.unlink()
            except OSError:
                pass
            self.root.deiconify()
            self.root.lift()
            self.root.focus_force()

    # ------------------------------------------------------------------- Laufzeit
    def count_today(self) -> int:
        start = datetime.now().replace(hour=0, minute=0, second=0, microsecond=0).timestamp()
        return sum(1 for t in self.store.state.history if t >= start)

    def refresh(self):
        s, st = self.store.settings, self.store.state
        locked = relapse.is_locked(self.store)
        lines = []
        if self.guard.detector_error:
            lines.append(f"⚠ Bilderkennung nicht verfügbar: {self.guard.detector_error}")
        else:
            lines.append("✅ Bildschirm-Erkennung " + ("aktiv" if s.scan_enabled else "ausgeschaltet"))
        if s.hosts_blocking:
            lines.append("✅ Webseiten-Sperre aktiv" if system.is_admin()
                         else "⚠ Webseiten-Sperre braucht Administratorrechte")
        if locked:
            lines.append(f"Gesperrt bis {datetime.fromtimestamp(st.lock_until):%H:%M} – Einstellungen sind gesperrt")
        self.status_label.configure(text="\n".join(lines))

        week = time.time() - 7 * 24 * 3600
        last = st.history[-1] if st.history else None
        if last is None:
            clean = "bisher kein Vorfall"
        else:
            hours = int((time.time() - last) // 3600)
            clean = f"{hours // 24} Tagen" if hours >= 48 else f"{hours} Stunden"
        self.stats_label.configure(text=(
            f"Heute: {self.count_today()} · Letzte 7 Tage: {sum(1 for t in st.history if t >= week)}\n"
            f"Ohne Vorfall seit: {clean}\n"
            f"Bis zur Sperre: {len(st.window_log)} von {s.relapse_threshold} Vorfällen "
            f"(in {s.relapse_window_min} Min.)"))
        sphase, srest = self.settings_phase()
        if locked:
            self.save_btn.configure(state="disabled", text="Speichern")
        elif sphase == "active":
            self.save_btn.configure(state="normal", text="Änderung freischalten…")
        elif sphase == "pending":
            self.save_btn.configure(state="normal", text=f"Frei in {protection.format_remaining(srest)}")
        elif sphase == "released":
            self.save_btn.configure(state="normal", text=f"Speichern (frei noch {protection.format_remaining(srest)})")
        else:
            self.save_btn.configure(state="normal", text="Speichern")
        self.settings_status.configure(text={
            "off": "Aus – Einstellungen lassen sich jederzeit ändern.",
            "active": f"Aktiv – Wartezeit {protection.settings_label(self.store.settings.settings_wait_s)}.",
            "pending": f"Freigabe angefordert – noch {protection.format_remaining(srest)}.",
            "released": f"Einstellungen frei – noch {protection.format_remaining(srest)}.",
        }[sphase])
        self._refresh_protect()

    def periodic(self):
        try:
            self._apply_protection()
        except Exception:  # noqa: BLE001
            log.exception("Schutz-Wartung fehlgeschlagen")
        self.refresh()
        self.root.after(1000, self.periodic)  # jede Sekunde: Countdown sekundengenau

    def poll(self):
        try:
            self._poll_events()
        except Exception:  # noqa: BLE001
            log.exception("Fehler bei der Ereignisverarbeitung")
        self.root.after(200, self.poll)

    def _poll_events(self):
        try:
            while True:
                ev = self.events.get_nowait()
                if ev[0] == "incident":
                    _, reason, lock_started, counted = ev
                    self.on_incident(reason, lock_started, counted)
                elif ev[0] == "lock":
                    if time.time() < self.reporting_until:
                        continue  # Meldung läuft: WhatsApp nicht verdecken
                    allowed = ev[1]
                    if allowed is None:  # eigenes Fenster im Vordergrund
                        if self.overlay.mode != "lock":
                            self.overlay.show_lock()
                    elif allowed:
                        if self.overlay.mode == "lock":
                            self.overlay.hide()
                    else:
                        self.overlay.show_lock()
        except queue.Empty:
            pass
        if self.overlay.mode == "lock" and not relapse.is_locked(self.store):
            self.overlay.destroy()
        self._show_requested()

    def on_incident(self, reason: str, lock_started: bool, counted: bool = False):
        s = self.store.settings
        self.refresh()
        if counted and s.report_enabled and whatsapp.normalize_number(s.report_number):
            self.show_report(reason, lock_started)
            return
        self._react(reason, lock_started)

    def _react(self, reason: str, lock_started: bool):
        s = self.store.settings
        if lock_started or relapse.is_locked(self.store):
            self.overlay.show_lock()
            return
        if s.redirect_mode == "message":
            self.overlay.show_message(reason)
        elif s.redirect_mode in ("program", "url"):
            if not system.launch(s.redirect_target):
                self.overlay.show_message(reason)

    # ------------------------------------------------------------------- WhatsApp
    def show_report(self, reason: str, lock_started: bool):
        """Fragt den Grund ab und schickt die Meldung an die Vertrauensperson."""
        s = self.store.settings
        self.reporting_until = time.time() + 300
        self.overlay.destroy()
        self.guard.overlay_visible.set()  # während der Meldung nicht scannen
        win = tk.Toplevel(self.root)
        win.title("Rückfall melden")
        win.configure(bg=DARK, padx=24, pady=20)
        win.attributes("-topmost", True)
        win.resizable(False, False)
        lbl = lambda text, size=11, bold=False, fg="white": tk.Label(  # noqa: E731
            win, text=text, bg=DARK, fg=fg, wraplength=480, justify="left",
            font=("Segoe UI", size, "bold" if bold else "normal"))
        lbl("Klarsicht hat blockiert", 18, True).pack(anchor="w")
        lbl(reason, 10, fg=LIGHT).pack(anchor="w", pady=(0, 10))
        lbl(s.redirect_message or DEFAULT_MESSAGE, 12).pack(anchor="w", pady=(0, 14))
        lbl("Was war der Grund? (optional)", 11, True).pack(anchor="w")
        reason_box = tk.Text(win, height=3, width=56, font=("Segoe UI", 11))
        reason_box.pack(anchor="w", pady=(2, 10))
        lbl("Diese Nachricht wird per WhatsApp gesendet:", 10, True).pack(anchor="w")
        preview = tk.Label(win, bg="#DCF8C6", fg="black", justify="left", anchor="w", wraplength=480,
                           padx=10, pady=8, font=("Segoe UI", 11))
        preview.pack(fill="x", pady=(2, 14))

        def update(_=None):
            preview.configure(text=whatsapp.build_message(s.report_text, reason_box.get("1.0", "end")))

        reason_box.bind("<KeyRelease>", update)
        update()
        done = [False]

        def finish(send: bool):
            if done[0]:
                return
            done[0] = True
            text = whatsapp.build_message(s.report_text, reason_box.get("1.0", "end"))
            win.destroy()
            self.guard.overlay_visible.clear()
            if send:
                whatsapp.open_chat(whatsapp.normalize_number(s.report_number), text, s.report_autosend)
                # WhatsApp kurz frei lassen; eine aktive Sperre greift danach automatisch wieder
                self.reporting_until = time.time() + (35 if s.report_autosend else 120)
            else:
                self.reporting_until = 0
                self._react(reason, lock_started)

        tk.Button(win, text="An Vertrauensperson senden", font=("Segoe UI", 12), bg="white", fg=DARK,
                  relief="flat", command=lambda: finish(True)).pack(fill="x")
        tk.Button(win, text="Fehlalarm – nicht senden", font=("Segoe UI", 10), bg=DARK, fg=LIGHT, relief="flat",
                  activebackground=DARK, command=lambda: finish(False)).pack(fill="x", pady=(6, 0))
        win.protocol("WM_DELETE_WINDOW", lambda: finish(False))
        reason_box.focus_set()

    def show_processes(self):
        win = tk.Toplevel(self.root)
        win.title("Laufende Programme")
        win.geometry("360x460")
        ttk.Label(win, text="Doppelklick übernimmt den Namen in „Gesperrte Programme“.").pack(pady=6)
        lb = tk.Listbox(win)
        lb.pack(fill="both", expand=True, padx=8, pady=8)
        for n in system.running_process_names():
            lb.insert("end", n)

        def pick(_):
            sel = lb.get(lb.curselection()[0])
            self.txt_blocked_processes.insert("end", ("\n" if self.txt_blocked_processes.get("1.0", "end").strip()
                                                      else "") + sel)

        lb.bind("<Double-Button-1>", pick)

    def relaunch_admin(self):
        if system.relaunch_as_admin():
            self.quit(force=True)

    def on_close(self):
        # Fenster schließen = im Hintergrund weiterlaufen
        if self.guarding():
            self.root.iconify()
            return
        if messagebox.askyesno(APP_NAME, "Klarsicht im Hintergrund weiterlaufen lassen?\n\n"
                                         "„Nein“ beendet den Schutz vollständig."):
            self.root.iconify()
        else:
            self.quit()

    def quit(self, force=False):
        if not force and relapse.is_locked(self.store):
            messagebox.showinfo(APP_NAME, "Während der Sperre kann Klarsicht nicht beendet werden.")
            return
        if not force and self.guarding():
            messagebox.showinfo(APP_NAME, "Deinstallations-Schutz aktiv: Zum Beenden im Reiter „Schutz“ eine "
                                          "Freigabe anfordern.")
            return
        self.guard.stop()
        self.root.destroy()

    def run(self):
        self.root.mainloop()

    def cleanup(self):
        """Alles sauber anhalten: Überwachung stoppen, Zustand speichern, Dateien freigeben."""
        try:
            self.guard.stop()
            self.guard.join(timeout=3)  # laufende Bilderkennung zu Ende rechnen lassen
        except Exception:  # noqa: BLE001
            pass
        for h in self._held_files:
            try:
                h.close()
            except OSError:
                pass
        self._held_files = []
        try:
            self.store.save_state()
        except OSError:
            pass
        log.info("Klarsicht beendet")
        logging.shutdown()

    def shutdown_now(self):
        """Windows meldet sich ab/fährt herunter → sofort und sauber beenden."""
        self.cleanup()
        os._exit(0)


def main():
    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s %(levelname)s %(message)s",
        handlers=[logging.FileHandler(config_dir() / "klarsicht.log", encoding="utf-8")],
    )
    import sys

    background = "--hintergrund" in sys.argv
    if not system.single_instance(wait_s=8 if "--neustart" in sys.argv else 0):
        if not background:  # Doppelklick: laufendes Fenster nach vorne holen
            try:
                (config_dir() / "show.flag").write_text("1", encoding="utf-8")
            except OSError:
                pass
        return
    app = App(background=background)
    app.run()
    # Fenster zu → sauber beenden. os._exit verhindert, dass die Bilderkennung (onnxruntime) beim
    # Aufräumen von Python abstürzt („Programm wurde nicht richtig beendet“).
    app.cleanup()
    os._exit(0)
