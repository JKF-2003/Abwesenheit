"""Lädt das NudeNet-Erkennungsmodell (320n.onnx, MIT-Lizenz) aus dem offiziellen PyPI-Paket."""

import io
import sys
import urllib.request
import zipfile
from pathlib import Path

WHEEL = ("https://files.pythonhosted.org/packages/1c/ee/1aa02d44ba958cc77e16ff1e41a0aac5e721037db7bf62b9c9d124917f87/"
         "nudenet-3.4.2-py3-none-any.whl")
TARGET = Path(__file__).resolve().parent / "klarsicht" / "models" / "320n.onnx"


def main() -> int:
    if TARGET.exists() and TARGET.stat().st_size > 1_000_000:
        print(f"Modell bereits vorhanden: {TARGET}")
        return 0
    print("Lade NudeNet-Modell …")
    data = urllib.request.urlopen(WHEEL, timeout=120).read()
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        name = next(n for n in z.namelist() if n.endswith("320n.onnx"))
        TARGET.parent.mkdir(parents=True, exist_ok=True)
        TARGET.write_bytes(z.read(name))
    print(f"Gespeichert: {TARGET} ({TARGET.stat().st_size // 1024} KB)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
