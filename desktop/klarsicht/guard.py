"""Hintergrund-Überwachung: Vordergrund-App, Bildschirm-Scan, Sperre."""

from __future__ import annotations

import logging
import os
import queue
import threading
import time

from klarsicht import relapse, system
from klarsicht.blocklist import HOST_KEYWORDS
from klarsicht.detection import NudityDetector, describe

log = logging.getLogger("klarsicht")


class Guard(threading.Thread):
    """Läuft im Hintergrund und meldet Ereignisse über eine Queue an die Oberfläche:
    ("incident", grund, sperre_begonnen, neuer_rückfall) und ("lock", True/False/None)."""

    def __init__(self, store, events: queue.Queue):
        super().__init__(daemon=True, name="klarsicht-guard")
        self.store = store
        self.events = events
        self.stop_event = threading.Event()
        self.overlay_visible = threading.Event()
        self.detector: NudityDetector | None = None
        self.detector_error: str | None = None
        self.my_pid = os.getpid()
        self._last_incident = 0.0

    def stop(self):
        self.stop_event.set()

    def run(self):
        try:
            import mss

            grabber = mss.mss()
        except Exception as e:  # noqa: BLE001
            grabber = None
            log.warning("Bildschirmaufnahme nicht verfügbar: %s", e)
        try:
            self.detector = NudityDetector()
        except Exception as e:  # noqa: BLE001
            self.detector_error = str(e)
            log.error("Erkennung nicht verfügbar: %s", e)

        while not self.stop_event.is_set():
            s = self.store.settings
            try:
                fg = system.foreground()
                if relapse.is_locked(self.store):
                    self.events.put(("lock", self._allowed_during_lock(fg)))
                    self.stop_event.wait(0.5)
                    continue
                if fg and fg.pid != self.my_pid and self._is_blocked_app(fg.name):
                    system.kill(fg.pid)
                    self._incident(f"Gesperrte App: {fg.name}", None)
                elif grabber and self.detector and s.scan_enabled and not self.overlay_visible.is_set():
                    if not (fg and (fg.pid == self.my_pid or fg.name.lower() in self._lower(s.scan_exempt_processes)
                                    or (s.scan_skip_camera and self._is_camera(fg)))):
                        self._scan(grabber, fg)
            except Exception:  # noqa: BLE001
                log.exception("Fehler in der Überwachung")
            self.stop_event.wait(max(0.5, float(s.scan_interval_s)))

    # ----------------------------------------------------------------------------
    @staticmethod
    def _lower(items):
        return {os.path.basename(i).lower() for i in items}

    @staticmethod
    def _is_camera(fg) -> bool:
        """Windows-Kamera-App (läuft oft im ApplicationFrameHost mit Fenstertitel „Kamera“)."""
        name = (fg.name or "").lower()
        if name in ("windowscamera.exe", "camera.exe"):
            return True
        return name == "applicationframehost.exe" and (fg.title or "").strip().lower() in ("kamera", "camera")

    def _is_blocked_app(self, name: str) -> bool:
        n = name.lower()
        return n in self._lower(self.store.settings.blocked_processes) or any(k in n for k in HOST_KEYWORDS)

    def _allowed_during_lock(self, fg) -> bool | None:
        """True = erlaubtes Programm, False = verdecken, None = eigenes Fenster (nichts ändern)."""
        if fg is None:
            return False
        if fg.pid == self.my_pid:
            return None
        return fg.name.lower() in self._lower(self.store.settings.lock_allowed_processes)

    def _scan(self, grabber, fg):
        from PIL import Image

        s = self.store.settings
        monitors = grabber.monitors[1:] or grabber.monitors[:1]
        for mon in monitors:
            shot = grabber.grab(mon)
            img = Image.frombytes("RGB", shot.size, shot.bgra, "raw", "BGRX")
            verdict = self.detector.analyze(img, s.threshold, s.block_covered)
            if verdict.hit:
                # Gegen Fehlalarme: kurz danach ein zweites Mal prüfen, erst dann blockieren
                self.stop_event.wait(0.4)
                shot = grabber.grab(mon)
                img = Image.frombytes("RGB", shot.size, shot.bgra, "raw", "BGRX")
                second = self.detector.analyze(img, s.threshold, s.block_covered)
                if not second.hit:
                    log.info("Treffer %s %.2f nicht bestätigt", verdict.label, verdict.score)
                    continue
                log.info("Treffer %s %.2f", verdict.label, verdict.score)
                if s.close_tab:
                    system.close_content(fg)
                self._incident(describe(verdict.label) + " erkannt", fg)
                return

    def _incident(self, reason: str, fg):
        now = time.time()
        if now - self._last_incident < 1.5:
            return
        self._last_incident = now
        counted, lock_started = relapse.register(self.store, reason, now)
        self.events.put(("incident", reason, lock_started, counted))
