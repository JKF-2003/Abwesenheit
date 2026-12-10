"""Prüft, dass das echte Modell lädt und auf harmlosen Bildern nicht anschlägt."""

import sys
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from klarsicht.detection import LABELS, NudityDetector, find_model  # noqa: E402

try:
    find_model()
    HAVE_MODEL = True
except FileNotFoundError:
    HAVE_MODEL = False


@pytest.mark.skipif(not HAVE_MODEL, reason="Modell nicht geladen (python fetch_model.py)")
def test_model_runs_on_neutral_images():
    from PIL import Image, ImageDraw

    det = NudityDetector()
    # Bildschirm-ähnliche, harmlose Bilder: Text-Fenster, Farbverlauf, leere Fläche
    img = Image.new("RGB", (1920, 1080), "white")
    d = ImageDraw.Draw(img)
    for i in range(0, 1080, 30):
        d.text((40, i), "Lorem ipsum dolor sit amet porno porn xxx " * 4, fill="black")
    grad = Image.linear_gradient("L").resize((1080, 2400)).convert("RGB")
    for im in (img, grad, Image.new("RGB", (800, 800), "gray")):
        maxima = det.class_maxima(im)
        assert maxima.shape == (len(LABELS),)
        assert not det.analyze(im, 0.5, True).hit
