"""Rückfall-Meldung an eine Vertrauensperson per WhatsApp (Desktop-App oder WhatsApp Web)."""

from __future__ import annotations

import threading
import time
import urllib.parse
import webbrowser

from klarsicht import system

DEFAULT_TEXT = "Ich wurde heute rückfällig."


def normalize_number(raw: str, default_cc: str = "49") -> str | None:
    raw = (raw or "").strip()
    digits = "".join(c for c in raw if c.isdigit())
    if not digits:
        return None
    if raw.startswith("+"):
        pass
    elif digits.startswith("00"):
        digits = digits[2:]
    elif digits.startswith("0"):
        digits = default_cc + digits[1:]
    return digits if 8 <= len(digits) <= 15 else None


def build_message(template: str, reason: str) -> str:
    base = (template or "").strip() or DEFAULT_TEXT
    reason = (reason or "").strip()
    return f"{base}\nGrund: {reason}" if reason else base


def open_chat(number: str, message: str, auto_send: bool) -> bool:
    """Öffnet den Chat mit fertigem Text. Mit auto_send wird unter Windows Enter gedrückt."""
    text = urllib.parse.quote(message)
    opened = False
    if system.IS_WIN:
        try:
            import os

            os.startfile(f"whatsapp://send?phone={number}&text={text}")  # type: ignore[attr-defined]
            opened = True
        except OSError:
            opened = False
    if not opened:
        opened = webbrowser.open(f"https://web.whatsapp.com/send?phone={number}&text={text}")
    if opened and auto_send and system.IS_WIN:
        threading.Thread(target=_press_enter_when_ready, daemon=True).start()
    return opened


def _press_enter_when_ready(timeout: float = 25.0) -> None:
    """Wartet, bis WhatsApp im Vordergrund ist und der Text geladen ist, und drückt dann Enter."""
    import ctypes

    start = time.time()
    while time.time() - start < timeout:
        fg = system.foreground()
        if fg and ("whatsapp" in fg.name.lower() or "whatsapp" in fg.title.lower()):
            time.sleep(3.0)  # Chat und vorausgefüllten Text laden lassen
            fg2 = system.foreground()
            if fg2 and fg2.hwnd == fg.hwnd:
                user32 = ctypes.windll.user32
                user32.keybd_event(0x0D, 0, 0, 0)
                user32.keybd_event(0x0D, 0, 0x0002, 0)
            return
        time.sleep(0.5)
