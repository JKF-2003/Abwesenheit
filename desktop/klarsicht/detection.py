"""Lokale Nacktheitserkennung mit NudeNet 320n (ONNX).

Die Entscheidungslogik (evaluate) ist identisch zur Android-Version
(android/app/src/main/java/de/klarsicht/app/Detection.kt).
"""

from __future__ import annotations

import sys
from dataclasses import dataclass
from pathlib import Path

import numpy as np

LABELS = [
    "FEMALE_GENITALIA_COVERED", "FACE_FEMALE", "BUTTOCKS_EXPOSED", "FEMALE_BREAST_EXPOSED",
    "FEMALE_GENITALIA_EXPOSED", "MALE_BREAST_EXPOSED", "ANUS_EXPOSED", "FEET_EXPOSED",
    "BELLY_COVERED", "FEET_COVERED", "ARMPITS_COVERED", "ARMPITS_EXPOSED", "FACE_MALE",
    "BELLY_EXPOSED", "MALE_GENITALIA_EXPOSED", "ANUS_COVERED", "FEMALE_BREAST_COVERED",
    "BUTTOCKS_COVERED",
]
_I = {name: i for i, name in enumerate(LABELS)}
# Klare Nacktheit. Freier Männeroberkörper zählt bewusst nicht (Badehose).
EXPOSED = ["FEMALE_BREAST_EXPOSED", "FEMALE_GENITALIA_EXPOSED", "MALE_GENITALIA_EXPOSED", "ANUS_EXPOSED"]


# Klassen, die das Modell bei Gegenständen (Werkzeug, Griffe, Obst …) am häufigsten fälschlich meldet
OBJECT_PRONE = {"MALE_GENITALIA_EXPOSED", "ANUS_EXPOSED", "BUTTOCKS_EXPOSED"}
OBJECT_PRONE_EXTRA = 0.10
CONTEXT_MIN = 0.35  # ab hier zählt ein anderes Körperteil als „Mensch im Bild“
# Körperteile, die einen Menschen belegen. Füße/Achseln zählen nicht: Hände und Haut in Nahaufnahme
# hält das Modell oft dafür.
CONTEXT = {"FACE_FEMALE", "FACE_MALE", "BELLY_EXPOSED", "BELLY_COVERED", "FEMALE_BREAST_EXPOSED",
           "FEMALE_BREAST_COVERED", "BUTTOCKS_EXPOSED", "BUTTOCKS_COVERED", "FEMALE_GENITALIA_COVERED",
           "FEMALE_GENITALIA_EXPOSED", "MALE_GENITALIA_EXPOSED", "ANUS_EXPOSED", "ANUS_COVERED",
           "MALE_BREAST_EXPOSED"}


def strong_threshold(threshold: float) -> float:
    """Ohne weiteres Körperteil im Bild zählt ein Treffer nur, wenn das Modell sehr sicher ist."""
    return min(threshold + 0.25, 0.90)


def has_body_context(s, except_index: int) -> bool:
    return any(i != except_index and s[_I[name]] >= CONTEXT_MIN for name in CONTEXT for i in (_I[name],))


def _exposed_hit(s, name: str, threshold: float) -> bool:
    i = _I[name]
    t = threshold + (OBJECT_PRONE_EXTRA if name in OBJECT_PRONE else 0.0)
    if s[i] < t:
        return False
    return s[i] >= strong_threshold(t) or has_body_context(s, i)


def threshold_for(sensitivity: int) -> float:
    return {1: 0.75, 2: 0.62, 3: 0.50, 4: 0.40}.get(sensitivity, 0.32)


@dataclass
class Verdict:
    hit: bool
    label: str = ""
    score: float = 0.0


def evaluate(max_scores, threshold: float, include_covered: bool) -> Verdict:
    s = [float(x) for x in max_scores]
    assert len(s) == len(LABELS)
    for name in EXPOSED:
        if _exposed_hit(s, name, threshold):
            return Verdict(True, name, s[_I[name]])
    # Gesäß meldet das Modell auch bei knappen Bikinis und Gegenständen → strengere Schwelle
    if _exposed_hit(s, "BUTTOCKS_EXPOSED", threshold):
        return Verdict(True, "BUTTOCKS_EXPOSED", s[_I["BUTTOCKS_EXPOSED"]])
    if include_covered:
        t = threshold + 0.05
        for name in ("FEMALE_GENITALIA_COVERED", "BUTTOCKS_COVERED"):
            if s[_I[name]] >= t and (s[_I[name]] >= strong_threshold(t) or has_body_context(s, _I[name])):
                return Verdict(True, name, s[_I[name]])
        # Bedeckte Brust allein trifft auch auf T-Shirts zu → nur mit freiem Bauch
        if s[_I["FEMALE_BREAST_COVERED"]] >= t and s[_I["BELLY_EXPOSED"]] >= 0.30:
            return Verdict(True, "FEMALE_BREAST_COVERED", s[_I["FEMALE_BREAST_COVERED"]])
    return Verdict(False)


def describe(label: str) -> str:
    if label == "FEMALE_BREAST_EXPOSED":
        return "Nacktheit (Brust)"
    if label.endswith("GENITALIA_EXPOSED"):
        return "Nacktheit (Intimbereich)"
    if label in ("ANUS_EXPOSED", "BUTTOCKS_EXPOSED"):
        return "Nacktheit (Gesäß)"
    if label.endswith("_COVERED"):
        return "Unterwäsche/Bademode"
    return "Nacktheit"


def find_model() -> Path:
    candidates = []
    if getattr(sys, "frozen", False):  # PyInstaller
        candidates.append(Path(getattr(sys, "_MEIPASS", ".")) / "models" / "320n.onnx")
    here = Path(__file__).resolve().parent
    candidates += [here / "models" / "320n.onnx", here.parent / "models" / "320n.onnx"]
    try:  # Fallback: installiertes nudenet-Paket
        import importlib.util

        spec = importlib.util.find_spec("nudenet")
        if spec and spec.origin:
            candidates.append(Path(spec.origin).parent / "320n.onnx")
    except Exception:
        pass
    for c in candidates:
        if c.exists():
            return c
    raise FileNotFoundError(
        "Erkennungsmodell 320n.onnx nicht gefunden. Bitte 'python fetch_model.py' ausführen."
    )


class NudityDetector:
    SIZE = 320

    def __init__(self, model_path: Path | None = None):
        import onnxruntime as ort

        opts = ort.SessionOptions()
        opts.intra_op_num_threads = 2
        self.session = ort.InferenceSession(
            str(model_path or find_model()), sess_options=opts, providers=["CPUExecutionProvider"]
        )
        self.input_name = self.session.get_inputs()[0].name

    def class_maxima(self, image) -> np.ndarray:
        """image: PIL.Image (RGB). Liefert die höchste Konfidenz je Klasse."""
        from PIL import Image

        w, h = image.size
        side = max(w, h)
        scale = self.SIZE / side
        # Wie im Original: rechts/unten schwarz auf Quadrat auffüllen, dann skalieren
        canvas = Image.new("RGB", (self.SIZE, self.SIZE))
        resized = image.resize((max(1, round(w * scale)), max(1, round(h * scale))), Image.BILINEAR)
        canvas.paste(resized, (0, 0))
        arr = np.asarray(canvas, dtype=np.float32) / 255.0  # HWC, RGB
        blob = np.ascontiguousarray(arr.transpose(2, 0, 1)[None])  # 1x3x320x320
        out = self.session.run(None, {self.input_name: blob})[0][0]  # 22 x Anker
        return out[4:].max(axis=1)

    def analyze(self, image, threshold: float, include_covered: bool) -> Verdict:
        """Breite Bildschirme werden in zwei überlappende Hälften geteilt (kleine Bilder besser erkennbar)."""
        w, h = image.size
        if w > h * 1.3:
            tiles = [(0, 0, int(w * 0.55), h), (int(w * 0.45), 0, w, h)]
        elif h > w * 1.3:
            tiles = [(0, 0, w, int(h * 0.55)), (0, int(h * 0.45), w, h)]
        else:
            tiles = [(0, 0, w, h)]
        for box in tiles:
            verdict = evaluate(self.class_maxima(image.crop(box)), threshold, include_covered)
            if verdict.hit:
                return verdict
        return Verdict(False)
