"""Einstellungen und Laufzeit-Zustand (JSON im Benutzerordner)."""

from __future__ import annotations

import json
import os
import sys
import threading
from dataclasses import asdict, dataclass, field
from pathlib import Path

DEFAULT_MESSAGE = (
    "Stopp. Atme einmal tief durch.\n\n"
    "Du hast dich für einen klaren Kopf entschieden – dieser Moment geht vorbei. "
    "Steh kurz auf, trink ein Glas Wasser oder schreib jemandem."
)


def config_dir() -> Path:
    if sys.platform == "win32":
        base = Path(os.environ.get("APPDATA", Path.home() / "AppData" / "Roaming"))
    elif sys.platform == "darwin":
        base = Path.home() / "Library" / "Application Support"
    else:
        base = Path(os.environ.get("XDG_CONFIG_HOME", Path.home() / ".config"))
    d = base / "Klarsicht"
    d.mkdir(parents=True, exist_ok=True)
    return d


@dataclass
class Settings:
    # Erkennung
    scan_enabled: bool = True
    scan_interval_s: float = 1.5
    sensitivity: int = 3  # 1 (wenig) … 5 (sehr streng)
    block_covered: bool = False  # Unterwäsche / Bademode mitzählen
    # Apps & Webseiten
    hosts_blocking: bool = True
    keyword_domains: bool = True
    custom_domains: list[str] = field(default_factory=list)
    blocked_processes: list[str] = field(default_factory=list)  # z. B. "pornapp.exe"
    scan_exempt_processes: list[str] = field(default_factory=list)
    scan_skip_camera: bool = True  # Kamera-App nicht scannen (Fotos von Hand/Füßen)
    # Reaktion
    close_tab: bool = True  # Strg+W an das Fenster senden (Tab schließen)
    redirect_mode: str = "message"  # message | program | url | none
    redirect_target: str = ""  # Programmpfad oder URL
    redirect_message: str = DEFAULT_MESSAGE
    after_message: str = "button"  # none | button | auto
    # Sperre
    lock_enabled: bool = True
    relapse_threshold: int = 3
    relapse_window_min: int = 60
    lock_duration_s: int = 3600  # 1 Sekunde … 24 Stunden
    lock_allowed_processes: list[str] = field(default_factory=list)  # z. B. "spotify.exe"
    # Rückfall per WhatsApp melden
    report_enabled: bool = False
    report_number: str = ""
    report_text: str = "Ich wurde heute rückfällig."
    report_autosend: bool = True
    # Sonstiges
    autostart: bool = False
    # Deinstallations-Schutz
    protect_enabled: bool = False
    protect_cooldown_s: int = 24 * 3600
    protect_notify: bool = True  # Vertrauensperson bei Freigabe-Anfrage benachrichtigen
    settings_wait_s: int = 0  # Einstellungs-Schutz: 0 = aus

    @property
    def threshold(self) -> float:
        from klarsicht.detection import threshold_for

        return threshold_for(self.sensitivity)


@dataclass
class State:
    lock_until: float = 0.0
    window_log: list[float] = field(default_factory=list)
    history: list[float] = field(default_factory=list)
    last_reason: str = ""
    protect_requested_at: float = 0.0
    settings_requested_at: float = 0.0


class Store:
    """Thread-sichere Ablage für Einstellungen und Zustand."""

    def __init__(self, directory: Path | None = None):
        self.dir = directory or config_dir()
        self._lock = threading.RLock()
        self.settings = self._load(self.dir / "settings.json", Settings)
        self.state = self._load(self.dir / "state.json", State)

    @staticmethod
    def _load(path: Path, cls):
        try:
            data = json.loads(path.read_text(encoding="utf-8"))
            if "lock_duration_min" in data and "lock_duration_s" not in data:  # alte Einstellung übernehmen
                data["lock_duration_s"] = int(data["lock_duration_min"]) * 60
            known = {k: v for k, v in data.items() if k in cls.__dataclass_fields__}
            return cls(**known)
        except (OSError, ValueError, TypeError):
            return cls()

    def _write(self, path: Path, obj) -> None:
        tmp = path.with_suffix(".tmp")
        tmp.write_text(json.dumps(asdict(obj), indent=2, ensure_ascii=False), encoding="utf-8")
        tmp.replace(path)

    def save_settings(self) -> None:
        with self._lock:
            self._write(self.dir / "settings.json", self.settings)

    def save_state(self) -> None:
        with self._lock:
            self._write(self.dir / "state.json", self.state)

    @property
    def lock(self):
        return self._lock
