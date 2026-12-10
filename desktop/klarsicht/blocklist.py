"""Sperrliste für Domains + Verwaltung der hosts-Datei.

Geprüft werden Domains (aufgerufene Seiten), niemals eingetippter Text:
"porno" schreiben oder suchen bleibt erlaubt.
"""

from __future__ import annotations

import subprocess
import sys
from pathlib import Path

ADULT_TLDS = {"xxx", "porn", "sex", "adult"}
HOST_KEYWORDS = ["porn", "xvideo", "xnxx", "xhamster", "hentai", "redtube", "youjizz"]
MARK_BEGIN = "# >>> Klarsicht Sperrliste (nicht von Hand ändern) >>>"
MARK_END = "# <<< Klarsicht Sperrliste <<<"
HOSTS_PREFIXES = ["", "www.", "m.", "de.", "en.", "fr.", "es.", "it.", "nl.", "pl.", "rt.", "cdn."]


def normalize_host(text: str) -> str | None:
    s = text.strip().lower()
    if not s or s.startswith("#") or any(c.isspace() for c in s):
        return None
    if "://" in s:
        s = s.split("://", 1)[1]
    for sep in "/?#":
        s = s.split(sep, 1)[0]
    s = s.rsplit("@", 1)[-1].split(":", 1)[0].rstrip(".")
    if s.startswith("*."):
        s = s[2:]
    if "." not in s or not all(c.isalnum() or c in ".-" for c in s):
        return None
    return s


def parse_list(text: str) -> list[str]:
    out = []
    for line in text.splitlines():
        line = line.split("#", 1)[0].strip()
        if line:
            out.append(line)
    return out


def shared_list_path() -> Path:
    here = Path(__file__).resolve().parent
    if getattr(sys, "frozen", False):
        return Path(getattr(sys, "_MEIPASS", ".")) / "blocked_domains.txt"
    for p in (here / "blocked_domains.txt", here.parent.parent / "shared" / "blocked_domains.txt"):
        if p.exists():
            return p
    return here / "blocked_domains.txt"


def load_base_domains() -> list[str]:
    try:
        return parse_list(shared_list_path().read_text(encoding="utf-8"))
    except OSError:
        return []


class DomainBlocklist:
    def __init__(self, base, custom=(), use_keywords: bool = True):
        self.domains = {h for h in (normalize_host(d) for d in list(base) + list(custom)) if h}
        self.use_keywords = use_keywords

    def is_blocked(self, host_or_url: str) -> bool:
        host = normalize_host(host_or_url)
        if not host:
            return False
        if host.rsplit(".", 1)[-1] in ADULT_TLDS:
            return True
        h = host
        while True:
            if h in self.domains:
                return True
            if "." not in h:
                break
            h = h.split(".", 1)[1]
        if self.use_keywords:
            labels = host.replace("-", ".").split(".")
            if any(k in label for label in labels for k in HOST_KEYWORDS):
                return True
        return False


# ------------------------------------------------------------------ hosts-Datei

def hosts_path() -> Path:
    if sys.platform == "win32":
        import os

        return Path(os.environ.get("SystemRoot", r"C:\Windows")) / "System32" / "drivers" / "etc" / "hosts"
    return Path("/etc/hosts")


def render_hosts_block(domains) -> str:
    lines = [MARK_BEGIN]
    for d in sorted({normalize_host(x) for x in domains} - {None}):
        for p in HOSTS_PREFIXES:
            lines.append(f"0.0.0.0 {p}{d}")
    lines.append(MARK_END)
    return "\n".join(lines)


def merge_hosts(current: str, block: str | None) -> str:
    """Ersetzt (oder entfernt bei block=None) den Klarsicht-Abschnitt."""
    out, skipping = [], False
    for line in current.splitlines():
        if line.strip() == MARK_BEGIN:
            skipping = True
            continue
        if line.strip() == MARK_END:
            skipping = False
            continue
        if not skipping:
            out.append(line)
    while out and not out[-1].strip():
        out.pop()
    text = "\n".join(out)
    if block:
        text = (text + "\n\n" if text else "") + block
    return text + "\n"


def apply_hosts(domains, enabled: bool = True) -> tuple[bool, str]:
    """Schreibt die Sperrliste in die hosts-Datei. Braucht Administratorrechte."""
    path = hosts_path()
    try:
        current = path.read_text(encoding="utf-8", errors="replace")
        new = merge_hosts(current, render_hosts_block(domains) if enabled else None)
        if new != current:
            path.write_text(new, encoding="utf-8")
            flush_dns()
        return True, f"{len(domains)} Domains in der hosts-Datei gesperrt" if enabled else "hosts-Sperre entfernt"
    except PermissionError:
        return False, "Keine Berechtigung – Klarsicht als Administrator starten, um Webseiten systemweit zu sperren."
    except OSError as e:
        return False, f"hosts-Datei konnte nicht geschrieben werden: {e}"


def flush_dns() -> None:
    try:
        if sys.platform == "win32":
            subprocess.run(["ipconfig", "/flushdns"], capture_output=True, creationflags=0x08000000)
        elif sys.platform == "darwin":
            subprocess.run(["dscacheutil", "-flushcache"], capture_output=True)
        else:
            subprocess.run(["resolvectl", "flush-caches"], capture_output=True)
    except (OSError, ValueError):
        pass
