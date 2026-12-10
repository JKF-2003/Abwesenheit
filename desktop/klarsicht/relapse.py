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


def register(store, reason: str, now: float | None = None) -> bool:
    """Registriert einen Vorfall. True, wenn dadurch eine Sperre beginnt."""
    now = time.time() if now is None else now
    s, st = store.settings, store.state
    with store.lock:
        st.last_reason = reason
        if is_locked(store, now):
            store.save_state()
            return False
        log, counted, lock = decide(st.window_log, now, s.relapse_window_min * 60, s.relapse_threshold)
        if counted:
            st.history = [t for t in st.history if now - t < HISTORY_S] + [now]
        lock = lock and s.lock_enabled
        st.window_log = log  # nach einer (auch deaktivierten) Sperrschwelle leer
        if lock:
            st.lock_until = now + s.lock_duration_min * 60
        store.save_state()
        return lock


def is_locked(store, now: float | None = None) -> bool:
    return store.state.lock_until > (time.time() if now is None else now)


def format_remaining(seconds: float) -> str:
    s = max(0, int(seconds))
    h, m, sec = s // 3600, (s % 3600) // 60, s % 60
    return f"{h}:{m:02d}:{sec:02d}" if h else f"{m:02d}:{sec:02d}"
