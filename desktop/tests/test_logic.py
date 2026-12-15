import sys
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from klarsicht import relapse  # noqa: E402
from klarsicht.blocklist import (  # noqa: E402
    MARK_BEGIN, DomainBlocklist, load_base_domains, merge_hosts, normalize_host, render_hosts_block,
)
from klarsicht.config import Store  # noqa: E402
from klarsicht.detection import LABELS, evaluate  # noqa: E402


def scores(**kw):
    s = [0.0] * len(LABELS)
    for k, v in kw.items():
        s[LABELS.index(k)] = v
    return s


class TestBlocklist:
    bl = DomainBlocklist(["pornhub.com", "xvideos.com"], ["beispiel.de"])

    def test_blocks(self):
        for h in ["pornhub.com", "www.pornhub.com", "https://de.pornhub.com/x?y", "m.beispiel.de", "a.xxx",
                  "free-porn-site.net"]:
            assert self.bl.is_blocked(h), h

    def test_words_and_search_allowed(self):
        for h in ["porno", "porno videos", "google.com/search?q=porno", "https://www.google.com/search?q=pornhub",
                  "wikipedia.org", "sussex.ac.uk"]:
            assert not self.bl.is_blocked(h), h

    def test_normalize(self):
        assert normalize_host("HTTPS://user@Example.com:8080/a") == "example.com"
        assert normalize_host("zwei worte") is None

    def test_shared_list_loads(self):
        base = load_base_domains()
        assert "pornhub.com" in base and len(base) > 50

    def test_hosts_merge_roundtrip(self):
        original = "127.0.0.1 localhost\n"
        block = render_hosts_block(["pornhub.com"])
        merged = merge_hosts(original, block)
        assert "0.0.0.0 www.pornhub.com" in merged and merged.startswith("127.0.0.1 localhost")
        merged2 = merge_hosts(merged, render_hosts_block(["xvideos.com"]))
        assert merged2.count(MARK_BEGIN) == 1 and "pornhub" not in merged2
        assert merge_hosts(merged2, None) == original


class TestDetectionLogic:
    def test_exposed(self):
        assert evaluate(scores(FEMALE_BREAST_EXPOSED=0.7, FACE_FEMALE=0.6), 0.5, False).hit
        assert evaluate(scores(FEMALE_BREAST_EXPOSED=0.8), 0.5, False).hit  # sehr sicher

    def test_objects_and_hands(self):
        assert not evaluate(scores(MALE_GENITALIA_EXPOSED=0.62), 0.5, False).hit
        assert not evaluate(scores(ANUS_EXPOSED=0.7), 0.5, True).hit
        assert not evaluate(scores(FEMALE_BREAST_EXPOSED=0.6, FEET_EXPOSED=0.8, ARMPITS_EXPOSED=0.5), 0.5, False).hit
        assert evaluate(scores(MALE_GENITALIA_EXPOSED=0.65, BELLY_EXPOSED=0.5), 0.5, False).hit

    def test_underwear_optional(self):
        s = scores(FEMALE_GENITALIA_COVERED=0.8, BELLY_EXPOSED=0.5)
        assert not evaluate(s, 0.5, False).hit
        assert evaluate(s, 0.5, True).hit

    def test_tshirt_not_blocked(self):
        assert not evaluate(scores(FEMALE_BREAST_COVERED=0.9), 0.5, True).hit
        assert evaluate(scores(FEMALE_BREAST_COVERED=0.9, BELLY_EXPOSED=0.6), 0.5, True).hit

    def test_shirtless_man(self):
        assert not evaluate(scores(MALE_BREAST_EXPOSED=0.95), 0.32, True).hit


class TestRelapse:
    def test_lock_after_threshold(self, tmp_path):
        store = Store(tmp_path)
        store.settings.relapse_threshold = 3
        assert relapse.register(store, "a", now=1000) == (True, False)
        assert relapse.register(store, "b", now=1100) == (True, False)
        assert relapse.register(store, "c", now=1200) == (True, True)
        assert relapse.is_locked(store, now=1300)
        assert store.state.lock_until == pytest.approx(1200 + 3600)
        assert len(store.state.history) == 3

    def test_dedupe(self, tmp_path):
        store = Store(tmp_path)
        store.settings.relapse_threshold = 2
        relapse.register(store, "a", now=1000)
        assert relapse.register(store, "a", now=1010) == (False, False)
        assert len(store.state.history) == 1

    def test_persisted(self, tmp_path):
        store = Store(tmp_path)
        store.settings.lock_duration_s = 15
        store.save_settings()
        relapse.register(store, "a", now=5)
        again = Store(tmp_path)
        assert again.settings.lock_duration_s == 15
        assert again.state.history == [5]


class TestDuration:
    def test_slider_range_and_roundtrip(self):
        assert relapse.duration_from_slider(0) == 1
        assert relapse.duration_from_slider(relapse.SLIDER_MAX) == 86400
        for sec in (1, 30, 60, 120, 180, 300, 600, 3600, 86400):
            back = relapse.duration_from_slider(relapse.duration_to_slider(sec))
            assert abs(back - sec) <= sec / 50 + 1

    def test_format(self):
        assert relapse.format_duration(45) == "45 Sek"
        assert relapse.format_duration(600) == "10 Min"
        assert relapse.format_duration(3725) == "1 Std 2 Min 5 Sek"

    def test_old_minutes_setting_migrated(self, tmp_path):
        (tmp_path / "settings.json").write_text('{"lock_duration_min": 10}', encoding="utf-8")
        assert Store(tmp_path).settings.lock_duration_s == 600


class TestWhatsApp:
    def test_numbers(self):
        from klarsicht.whatsapp import normalize_number

        assert normalize_number("+49 176 1234567") == "491761234567"
        assert normalize_number("0176 1234567") == "491761234567"
        assert normalize_number("0049 (176) 123-4567") == "491761234567"
        assert normalize_number("123") is None

    def test_message(self):
        from klarsicht.whatsapp import build_message

        assert build_message("", "") == "Ich wurde heute rückfällig."
        assert build_message("Ich wurde heute rückfällig.", "Stress") == "Ich wurde heute rückfällig.\nGrund: Stress"


def test_protection_phases():
    from klarsicht import protection as p

    h = 3600
    assert p.status(False, 0, 24 * h, 1000)[0] == "off"
    assert p.status(True, 0, 24 * h, 1000)[0] == "active"
    req = 10 * h
    phase, rest = p.status(True, req, 24 * h, req + h)
    assert phase == "pending" and rest == 23 * h and p.guarding(phase)
    phase, _ = p.status(True, req, 24 * h, req + 24 * h + 1)
    assert phase == "released" and not p.guarding(phase)
    assert p.status(True, req, 24 * h, req + 25 * h + 1)[0] == "active"
    assert p.format_remaining(90 * 60) == "1 Std 30 Min 00 Sek"
    assert p.format_remaining(26 * 3600 + 3 * 60 + 9.2) == "1 T 02 Std 03 Min 10 Sek"
    assert p.format_remaining(69) == "1 Min 09 Sek"
    assert p.format_remaining(9) == "9 Sek"


def test_settings_protection():
    from klarsicht import protection as p

    w = p.SETTINGS_WINDOW_S
    assert p.status(True, 1000, 300, 1000 + 60, w)[0] == "pending"
    assert p.status(True, 1000, 300, 1000 + 400, w)[0] == "released"
    assert p.status(True, 1000, 300, 1000 + 300 + w + 1, w)[0] == "active"
    assert not p.core_locked("off", "off")
    assert p.core_locked("active", "off")
    assert p.core_locked("off", "active")
    assert not p.core_locked("active", "released")


def test_camera_detection():
    from klarsicht.guard import Guard
    from klarsicht.system import Foreground

    assert Guard._is_camera(Foreground(1, "WindowsCamera.exe", "Kamera"))
    assert Guard._is_camera(Foreground(1, "ApplicationFrameHost.exe", "Kamera"))
    assert not Guard._is_camera(Foreground(1, "ApplicationFrameHost.exe", "Fotos"))
    assert not Guard._is_camera(Foreground(1, "chrome.exe", "Kamera kaufen"))
