#!/usr/bin/env python3
"""Rassemble les licences affichées dans l'appli (v0.45) : app/src/main/assets/licences.txt.

À relancer après un changement de NOTICE, de LICENSE, des polices ou des bibliothèques.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

INTRO = """Vera — licences

Vera, éditée par FasoSoft, est un logiciel libre, publié sous licence Apache 2.0.
Elle marche sans internet ; internet, coupé par défaut, ne sert qu'aux mises à jour si tu l'autorises.

Composants inclus dans l'appli :
- Vosk (reconnaissance vocale hors ligne), Alpha Cephei : Apache 2.0
- Modèle français vosk-model-small-fr-0.22, Alpha Cephei : Apache 2.0
- JNA (utilisé par Vosk) : Apache 2.0 (ou LGPL 2.1, au choix)
- AndroidX (Core, Activity, Lifecycle, Room), Kotlin et kotlinx.coroutines : Apache 2.0
- ZXing (codes QR) : Apache 2.0
- Polices Sora, Inter, Barlow Condensed, Space Grotesk et DM Sans : SIL Open Font License 1.1
"""


def main() -> None:
    parts = [INTRO, "=" * 40, (ROOT / "NOTICE").read_text(encoding="utf-8").strip(), "=" * 40]
    parts.append((ROOT / "LICENSE").read_text(encoding="utf-8").strip())
    for ofl in sorted((ROOT / "docs" / "licences").glob("OFL-*.txt")):
        parts += ["=" * 40, ofl.name, ofl.read_text(encoding="utf-8").strip()]
    out = ROOT / "app" / "src" / "main" / "assets" / "licences.txt"
    out.write_text("\n\n".join(parts) + "\n", encoding="utf-8")
    print(f"{out.relative_to(ROOT)} : {out.stat().st_size} octets")


if __name__ == "__main__":
    main()
