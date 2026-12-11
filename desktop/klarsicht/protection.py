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


def status(enabled: bool, requested_at: float, cooldown_s: float, now: float) -> tuple[str, float]:
    """→ (phase, verbleibende Sekunden)"""
    if not enabled:
        return "off", 0.0
    if requested_at <= 0 or requested_at > now:
        return "active", 0.0
    release_at = requested_at + cooldown_s
    if now < release_at:
        return "pending", release_at - now
    if now < release_at + RELEASE_WINDOW_S:
        return "released", release_at + RELEASE_WINDOW_S - now
    return "active", 0.0  # Freigabe verfallen


def guarding(phase: str) -> bool:
    return phase in ("active", "pending")


def of_store(store, now: float) -> tuple[str, float]:
    s, st = store.settings, store.state
    return status(s.protect_enabled, st.protect_requested_at, s.protect_cooldown_s, now)


def label(sec: int) -> str:
    for value, text in CHOICES:
        if value == sec:
            return text.split(" (")[0]
    return f"{sec // 3600} Std"


def format_remaining(sec: float) -> str:
    total_min = int((sec + 59) // 60)
    d, h, m = total_min // 1440, (total_min % 1440) // 60, total_min % 60
    if d:
        return f"{d} T {h} Std" if h else f"{d} T"
    if h:
        return f"{h} Std {m} Min"
    return f"{m} Min"
