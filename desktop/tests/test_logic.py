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
        assert evaluate(scores(FEMALE_BREAST_EXPOSED=0.7), 0.5, False).hit

    def test_underwear_optional(self):
        s = scores(FEMALE_GENITALIA_COVERED=0.8)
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
        assert not relapse.register(store, "a", now=1000)
        assert not relapse.register(store, "b", now=1100)
        assert relapse.register(store, "c", now=1200)
        assert relapse.is_locked(store, now=1300)
        assert store.state.lock_until == pytest.approx(1200 + 60 * 60)
        assert len(store.state.history) == 3

    def test_dedupe(self, tmp_path):
        store = Store(tmp_path)
        store.settings.relapse_threshold = 2
        relapse.register(store, "a", now=1000)
        assert not relapse.register(store, "a", now=1010)
        assert len(store.state.history) == 1

    def test_persisted(self, tmp_path):
        store = Store(tmp_path)
        store.settings.lock_duration_min = 15
        store.save_settings()
        relapse.register(store, "a", now=5)
        again = Store(tmp_path)
        assert again.settings.lock_duration_min == 15
        assert again.state.history == [5]
