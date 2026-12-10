"""Zählt Vorfälle und entscheidet über die Sperre (identisch zur Android-Version)."""

from __future__ import annotations

import time

DEDUPE_S = 30.0
HISTORY_S = 30 * 24 * 3600


def decide(log, now: float, window_s: float, threshold: int):
    """Gibt (neues_log, gezählt, sperren) zurück."""
    recent = [t for t in log if now - t < window_s]
    if recent and now - recent[-1] < DEDUPE_S:
        return recent, False, False
    updated = recent + [now]
    if len(updated) >= threshold:
        return [], True, True
    return updated, True, False


def register(store, reason: str, now: float | None = None) -> tuple[bool, bool]:
    """Registriert einen Vorfall. Gibt (neuer_rückfall, sperre_begonnen) zurück."""
    now = time.time() if now is None else now
    s, st = store.settings, store.state
    with store.lock:
        st.last_reason = reason
        if is_locked(store, now):
            store.save_state()
            return False, False
        log, counted, lock = decide(st.window_log, now, s.relapse_window_min * 60, s.relapse_threshold)
        if counted:
            st.history = [t for t in st.history if now - t < HISTORY_S] + [now]
        lock = lock and s.lock_enabled
        st.window_log = log  # nach einer (auch deaktivierten) Sperrschwelle leer
        if lock:
            st.lock_until = now + s.lock_duration_s
        store.save_state()
        return counted, lock


def is_locked(store, now: float | None = None) -> bool:
    return store.state.lock_until > (time.time() if now is None else now)


def format_remaining(seconds: float) -> str:
    s = max(0, int(seconds))
    h, m, sec = s // 3600, (s % 3600) // 60, s % 60
    return f"{h}:{m:02d}:{sec:02d}" if h else f"{m:02d}:{sec:02d}"


# ------------------------------------------------------------------ Sperrdauer
MIN_S, MAX_S, SLIDER_MAX = 1, 24 * 3600, 1000
PRESETS = [(60, "1 Min"), (120, "2 Min"), (180, "3 Min"), (300, "5 Min"), (600, "10 Min"), (900, "15 Min"),
           (1800, "30 Min"), (3600, "1 Std"), (7200, "2 Std"), (14400, "4 Std"), (28800, "8 Std"), (86400, "24 Std")]


def clamp_duration(sec) -> int:
    return max(MIN_S, min(MAX_S, int(sec)))


def duration_from_slider(pos: float) -> int:
    """Logarithmischer Regler: links einzelne Sekunden, rechts Stunden."""
    import math

    p = max(0.0, min(SLIDER_MAX, float(pos))) / SLIDER_MAX
    return clamp_duration(round(math.exp(p * math.log(MAX_S))))


def duration_to_slider(sec) -> int:
    import math

    return round(math.log(clamp_duration(sec)) / math.log(MAX_S) * SLIDER_MAX)


def format_duration(sec) -> str:
    s = clamp_duration(sec)
    parts = []
    if s // 3600:
        parts.append(f"{s // 3600} Std")
    if s % 3600 // 60:
        parts.append(f"{s % 3600 // 60} Min")
    if s % 60:
        parts.append(f"{s % 60} Sek")
    return " ".join(parts)
