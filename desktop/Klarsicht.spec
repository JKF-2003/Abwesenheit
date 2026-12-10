# PyInstaller-Bauanleitung:  pyinstaller Klarsicht.spec
# Ergebnis: dist/Klarsicht.exe (eine Datei, fragt beim Start nach Administratorrechten)
block_cipher = None

a = Analysis(
    ["run_klarsicht.py"],
    pathex=["."],
    datas=[
        ("klarsicht/models/320n.onnx", "models"),
        ("klarsicht/blocked_domains.txt", "."),
    ],
    hiddenimports=["PIL._tkinter_finder"],
    excludes=["cv2", "matplotlib", "scipy"],
)
pyz = PYZ(a.pure, a.zipped_data, cipher=block_cipher)
exe = EXE(
    pyz, a.scripts, a.binaries, a.zipfiles, a.datas,
    name="Klarsicht",
    console=False,
    uac_admin=True,  # nötig, um Webseiten über die hosts-Datei zu sperren
)
