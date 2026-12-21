"""Betriebssystem-Funktionen. Vollständig unter Windows, Grundfunktionen unter Linux (X11)."""

from __future__ import annotations

import os
import shutil
import subprocess
import sys
import webbrowser
from dataclasses import dataclass
from pathlib import Path

import psutil

IS_WIN = sys.platform == "win32"
BROWSERS = {
    "chrome.exe", "msedge.exe", "firefox.exe", "brave.exe", "opera.exe", "vivaldi.exe",
    "chrome", "chromium", "chromium-browser", "firefox", "firefox-esr", "brave", "brave-browser",
    "opera", "vivaldi", "vivaldi-bin", "microsoft-edge",
}


@dataclass
class Foreground:
    pid: int
    name: str
    title: str
    hwnd: int = 0


def foreground() -> Foreground | None:
    try:
        if IS_WIN:
            return _foreground_win()
        if shutil.which("xdotool"):
            return _foreground_x11()
    except Exception:
        pass
    return None


def _foreground_win() -> Foreground | None:
    import ctypes
    from ctypes import wintypes

    user32 = ctypes.windll.user32
    hwnd = user32.GetForegroundWindow()
    if not hwnd:
        return None
    pid = wintypes.DWORD()
    user32.GetWindowThreadProcessId(hwnd, ctypes.byref(pid))
    length = user32.GetWindowTextLengthW(hwnd)
    buf = ctypes.create_unicode_buffer(length + 1)
    user32.GetWindowTextW(hwnd, buf, length + 1)
    try:
        name = psutil.Process(pid.value).name()
    except psutil.Error:
        name = ""
    return Foreground(pid.value, name, buf.value, hwnd)


def _foreground_x11() -> Foreground | None:
    wid = subprocess.run(["xdotool", "getactivewindow"], capture_output=True, text=True, timeout=1).stdout.strip()
    if not wid:
        return None
    pid = subprocess.run(["xdotool", "getwindowpid", wid], capture_output=True, text=True, timeout=1).stdout.strip()
    title = subprocess.run(["xdotool", "getwindowname", wid], capture_output=True, text=True, timeout=1).stdout.strip()
    try:
        name = psutil.Process(int(pid)).name() if pid else ""
    except (psutil.Error, ValueError):
        name = ""
    return Foreground(int(pid or 0), name, title, int(wid))


def close_content(fg: Foreground) -> None:
    """Browser: aktuellen Tab schließen (Strg+W). Andere Programme: Fenster minimieren."""
    if fg is None:
        return
    is_browser = fg.name.lower() in BROWSERS
    try:
        if IS_WIN:
            import ctypes

            user32 = ctypes.windll.user32
            if is_browser:
                user32.SetForegroundWindow(fg.hwnd)
                VK_CONTROL, VK_W, KEYUP = 0x11, 0x57, 0x0002
                user32.keybd_event(VK_CONTROL, 0, 0, 0)
                user32.keybd_event(VK_W, 0, 0, 0)
                user32.keybd_event(VK_W, 0, KEYUP, 0)
                user32.keybd_event(VK_CONTROL, 0, KEYUP, 0)
            else:
                user32.ShowWindow(fg.hwnd, 6)  # SW_MINIMIZE
        elif shutil.which("xdotool"):
            if is_browser:
                subprocess.run(["xdotool", "key", "--window", str(fg.hwnd), "ctrl+w"], timeout=2)
            else:
                subprocess.run(["xdotool", "windowminimize", str(fg.hwnd)], timeout=2)
    except Exception:
        pass


def kill(pid: int) -> None:
    try:
        psutil.Process(pid).kill()
    except psutil.Error:
        pass


def running_process_names() -> list[str]:
    names = set()
    for p in psutil.process_iter(["name"]):
        n = (p.info.get("name") or "").strip()
        if n:
            names.add(n)
    return sorted(names, key=str.lower)


def launch(target: str) -> bool:
    target = target.strip()
    if not target:
        return False
    try:
        if target.startswith(("http://", "https://")):
            webbrowser.open(target)
        elif IS_WIN:
            os.startfile(target)  # type: ignore[attr-defined]
        else:
            subprocess.Popen([target], start_new_session=True)
        return True
    except OSError:
        return False


def is_admin() -> bool:
    try:
        if IS_WIN:
            import ctypes

            return bool(ctypes.windll.shell32.IsUserAnAdmin())
        return os.geteuid() == 0
    except Exception:
        return False


def relaunch_as_admin() -> bool:
    if not IS_WIN:
        return False
    import ctypes

    exe, args = _self_command()
    rc = ctypes.windll.shell32.ShellExecuteW(None, "runas", exe, f"{args} --neustart".strip(), None, 1)
    return rc > 32


def _self_command() -> tuple[str, str]:
    if getattr(sys, "frozen", False):
        return sys.executable, ""
    pyw = Path(sys.executable).with_name("pythonw.exe")
    return str(pyw if pyw.exists() else sys.executable), "-m klarsicht"


def set_autostart(enabled: bool) -> tuple[bool, str]:
    """Windows: Aufgabenplanung (mit Adminrechten) bzw. Registry-Autostart."""
    if not IS_WIN:
        return False, "Autostart wird hier nur unter Windows automatisch eingerichtet."
    exe, args = _self_command()
    cmd = f'"{exe}" {args}'.strip()
    try:
        if is_admin():
            if enabled:
                subprocess.run(
                    ["schtasks", "/create", "/tn", "Klarsicht", "/tr", cmd, "/sc", "onlogon", "/rl", "highest", "/f"],
                    capture_output=True, check=True, creationflags=0x08000000,
                )
            else:
                subprocess.run(["schtasks", "/delete", "/tn", "Klarsicht", "/f"], capture_output=True,
                               creationflags=0x08000000)
            return True, "Autostart (mit Administratorrechten) " + ("eingerichtet" if enabled else "entfernt")
        import winreg

        key = winreg.OpenKey(winreg.HKEY_CURRENT_USER, r"Software\Microsoft\Windows\CurrentVersion\Run", 0,
                             winreg.KEY_SET_VALUE)
        if enabled:
            winreg.SetValueEx(key, "Klarsicht", 0, winreg.REG_SZ, cmd)
        else:
            try:
                winreg.DeleteValue(key, "Klarsicht")
            except FileNotFoundError:
                pass
        winreg.CloseKey(key)
        return True, "Autostart " + ("eingerichtet" if enabled else "entfernt")
    except Exception as e:  # noqa: BLE001
        return False, f"Autostart fehlgeschlagen: {e}"


def virtual_screen() -> tuple[int, int, int, int] | None:
    """Gesamtfläche aller Monitore (x, y, Breite, Höhe) – nur Windows."""
    if not IS_WIN:
        return None
    import ctypes

    m = ctypes.windll.user32.GetSystemMetrics
    return m(76), m(77), m(78), m(79)


def set_dpi_aware() -> None:
    """Prozess DPI-bewusst machen, bevor Tk startet (mss tut das sonst später und verschiebt die Koordinaten)."""
    if not IS_WIN:
        return
    import ctypes

    try:
        ctypes.windll.shcore.SetProcessDpiAwareness(2)
    except Exception:  # noqa: BLE001
        try:
            ctypes.windll.user32.SetProcessDPIAware()
        except Exception:  # noqa: BLE001
            pass


# ------------------------------------------------------------------ Deinstallations-Schutz

WATCHDOG_TASK = "Klarsicht-Waechter"
_mutex = None


def single_instance(wait_s: float = 0) -> bool:
    """True, wenn noch kein anderes Klarsicht läuft (nur Windows geprüft).
    wait_s: so lange warten, bis eine vorherige Instanz beendet ist (Neustart als Administrator)."""
    global _mutex
    if not IS_WIN:
        return True
    import ctypes
    import time

    from ctypes import wintypes

    k32 = ctypes.WinDLL("kernel32", use_last_error=True)
    k32.CreateMutexW.restype = wintypes.HANDLE
    k32.CreateMutexW.argtypes = [ctypes.c_void_p, wintypes.BOOL, wintypes.LPCWSTR]
    deadline = time.time() + wait_s
    while True:
        handle = k32.CreateMutexW(None, False, "Local\\KlarsichtEinzelstart")
        err = ctypes.get_last_error()
        # 183 = existiert schon; kein Handle = gehört einem Prozess mit höheren Rechten
        if handle and err != 183:
            _mutex = handle
            return True
        if handle:
            k32.CloseHandle(handle)
        if time.time() >= deadline:
            return False
        time.sleep(0.5)


def set_watchdog(enabled: bool) -> tuple[bool, str]:
    """Aufgabe, die Klarsicht jede Minute neu startet, falls es beendet wurde (braucht Adminrechte)."""
    if not IS_WIN:
        return False, "Wächter gibt es nur unter Windows."
    if not is_admin():
        return False, "Wächter braucht Administratorrechte."
    exe, args = _self_command()
    cmd = f'"{exe}" {args} --hintergrund'.strip()
    try:
        if enabled:
            subprocess.run(
                ["schtasks", "/create", "/tn", WATCHDOG_TASK, "/tr", cmd, "/sc", "minute", "/mo", "1",
                 "/rl", "highest", "/f"],
                capture_output=True, check=True, creationflags=0x08000000,
            )
            return True, "Wächter eingerichtet"
        subprocess.run(["schtasks", "/delete", "/tn", WATCHDOG_TASK, "/f"], capture_output=True,
                       creationflags=0x08000000)
        return True, "Wächter entfernt"
    except Exception as e:  # noqa: BLE001
        return False, f"Wächter fehlgeschlagen: {e}"


def watchdog_installed() -> bool:
    if not IS_WIN:
        return False
    try:
        r = subprocess.run(["schtasks", "/query", "/tn", WATCHDOG_TASK], capture_output=True,
                           creationflags=0x08000000)
        return r.returncode == 0
    except OSError:
        return False


def hold_files(folder: Path) -> list:
    """Hält die Programmdateien geöffnet: Windows lässt geöffnete Dateien nicht löschen."""
    handles = []
    for p in folder.rglob("*"):
        if p.is_file() and p.suffix in (".py", ".onnx", ".txt"):
            try:
                handles.append(open(p, "rb"))  # noqa: SIM115
            except OSError:
                pass
    return handles


# ------------------------------------------------------------------ Herunterfahren

_shutdown_proc = None  # Referenz halten, sonst räumt Python den Rückruf weg


def install_shutdown_hook(root, on_end) -> bool:
    """Windows: Beim Abmelden/Herunterfahren sofort sauber beenden statt das Herunterfahren aufzuhalten.

    Hängt sich an das Hauptfenster (WM_QUERYENDSESSION / WM_ENDSESSION)."""
    global _shutdown_proc
    if not IS_WIN:
        return False
    import ctypes
    from ctypes import wintypes

    try:
        user32 = ctypes.WinDLL("user32", use_last_error=True)
        lresult = ctypes.c_ssize_t
        wndproc = ctypes.WINFUNCTYPE(lresult, wintypes.HWND, wintypes.UINT, wintypes.WPARAM, wintypes.LPARAM)
        set_long = getattr(user32, "SetWindowLongPtrW", None) or user32.SetWindowLongW
        set_long.restype = ctypes.c_void_p
        set_long.argtypes = [wintypes.HWND, ctypes.c_int, ctypes.c_void_p]
        user32.CallWindowProcW.restype = lresult
        user32.CallWindowProcW.argtypes = [ctypes.c_void_p, wintypes.HWND, wintypes.UINT, wintypes.WPARAM,
                                           wintypes.LPARAM]
        hwnd = int(root.wm_frame(), 16)  # äußeres Tk-Fenster
        old = [None]

        def proc(h, msg, wp, lp):
            if msg == 0x0011:  # WM_QUERYENDSESSION: Herunterfahren erlauben
                return 1
            if msg == 0x0016 and wp:  # WM_ENDSESSION: Sitzung endet wirklich
                try:
                    on_end()
                finally:
                    os._exit(0)
            return user32.CallWindowProcW(old[0], h, msg, wp, lp)

        _shutdown_proc = wndproc(proc)
        old[0] = set_long(hwnd, -4, ctypes.cast(_shutdown_proc, ctypes.c_void_p))  # GWLP_WNDPROC
        return bool(old[0])
    except Exception:  # noqa: BLE001
        return False
