"""Deinstallations-Schutz: Klarsicht lässt sich nur nach einer Wartezeit beenden oder entfernen.

off      – kein Schutz
active   – Beenden, Abschalten und Entfernen werden verhindert
pending  – Freigabe angefordert, Wartezeit läuft (Schutz bleibt aktiv)
released – Wartezeit vorbei: 60 Minuten lang lässt sich alles abschalten, danach greift der Schutz wieder
"""

from __future__ import annotations

RELEASE_WINDOW_S = 3600
DEFAULT_COOLDOWN_S = 24 * 3600
CHOICES = [
    (60, "1 Minute"),
    (120, "2 Minuten"),
    (300, "5 Minuten"),
    (3600, "1 Stunde"),
    (6 * 3600, "6 Stunden"),
    (24 * 3600, "24 Stunden (empfohlen)"),
    (3 * 24 * 3600, "3 Tage"),
    (7 * 24 * 3600, "7 Tage"),
]
# Diese Einstellungen dürfen bei aktivem Schutz nicht ausgeschaltet werden
GUARDED_SETTINGS = ("scan_enabled", "hosts_blocking", "lock_enabled", "autostart")


# Einstellungs-Schutz: Änderungen erst nach Wartezeit, dann 15 Minuten frei – ohne Nachricht
SETTINGS_WINDOW_S = 15 * 60
SETTINGS_CHOICES = [
    (0, "Aus"),
    (60, "1 Minute"),
    (120, "2 Minuten"),
    (300, "5 Minuten"),
    (900, "15 Minuten"),
    (3600, "1 Stunde"),
    (6 * 3600, "6 Stunden"),
    (24 * 3600, "24 Stunden"),
]


def status(enabled: bool, requested_at: float, cooldown_s: float, now: float,
           window_s: float = RELEASE_WINDOW_S) -> tuple[str, float]:
    """→ (phase, verbleibende Sekunden)"""
    if not enabled:
        return "off", 0.0
    if requested_at <= 0 or requested_at > now:
        return "active", 0.0
    release_at = requested_at + cooldown_s
    if now < release_at:
        return "pending", release_at - now
    if now < release_at + window_s:
        return "released", release_at + window_s - now
    return "active", 0.0  # Freigabe verfallen


def guarding(phase: str) -> bool:
    return phase in ("active", "pending")


def of_store(store, now: float) -> tuple[str, float]:
    s, st = store.settings, store.state
    return status(s.protect_enabled, st.protect_requested_at, s.protect_cooldown_s, now)


def settings_of_store(store, now: float) -> tuple[str, float]:
    s, st = store.settings, store.state
    return status(s.settings_wait_s > 0, st.settings_requested_at, s.settings_wait_s, now, SETTINGS_WINDOW_S)


def core_locked(uninstall_phase: str, settings_phase: str) -> bool:
    """Dürfen Schutzfunktionen gerade NICHT ausgeschaltet werden?"""
    return (guarding(uninstall_phase) or guarding(settings_phase)) and settings_phase != "released"


def settings_label(sec: int) -> str:
    for value, text in SETTINGS_CHOICES:
        if value == sec:
            return text
    return f"{sec // 60} Min"


def label(sec: int) -> str:
    for value, text in CHOICES:
        if value == sec:
            return text.split(" (")[0]
    return f"{sec // 3600} Std"


def format_remaining(sec: float) -> str:
    """Sekundengenau: „2 T 05 Std 03 Min 09 Sek“, „1 Std 05 Min 09 Sek“, „4 Min 09 Sek“, „9 Sek“."""
    import math

    total = max(0, math.ceil(sec))
    d, h, m, s = total // 86400, (total % 86400) // 3600, (total % 3600) // 60, total % 60
    if d:
        return f"{d} T {h:02d} Std {m:02d} Min {s:02d} Sek"
    if h:
        return f"{h} Std {m:02d} Min {s:02d} Sek"
    if m:
        return f"{m} Min {s:02d} Sek"
    return f"{s} Sek"