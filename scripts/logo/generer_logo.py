#!/usr/bin/env python3
"""Logo D « Poignées » (v0.24) : génère les icônes Android et la charte (docs/brand).

Repère 100 × 100. Jante, poignées et branches dans la couleur du volant, onde vocale de
7 barres inchangée. Lancer depuis la racine du dépôt : python3 scripts/logo/generer_logo.py
Les PNG de docs/brand demandent rsvg-convert et Pillow.
"""
import re
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res/drawable"
BRAND = ROOT / "docs/brand"

CYAN, LIGHT, NIGHT = "#22D3EE", "#E6EDF3", "#0E1116"

# --- Dessin (SVG) -----------------------------------------------------------------------------
HANDLES = "M13.75 66.9 A40 40 0 0 1 13.75 33.1 M86.25 33.1 A40 40 0 0 1 86.25 66.9"
SPOKE_LOW = "M46.5 72 L53.5 72 L56 87.5 L44 87.5 Z"
BARS = [(26, 10), (34, 20), (42, 32), (50, 42), (58, 32), (66, 20), (74, 10)]


def wheel_svg(color: str) -> str:
    """Jante, poignées et branches (sans l'onde), en SVG."""
    return (
        f'<circle cx="50" cy="50" r="40" fill="none" stroke="{color}" stroke-width="7"/>'
        f'<path d="{HANDLES}" fill="none" stroke="{color}" stroke-width="11" stroke-linecap="butt"/>'
        f'<g fill="{color}"><rect x="13" y="47.5" width="11.5" height="5" rx="2.5"/>'
        f'<rect x="75.5" y="47.5" width="11.5" height="5" rx="2.5"/><path d="{SPOKE_LOW}"/></g>'
    )


def bars_svg(color: str) -> str:
    rects = "".join(
        f'<rect x="{x - 2.5:g}" y="{50 - h / 2:g}" width="5" height="{h}" rx="2.5"/>' for x, h in BARS
    )
    return f'<g fill="{color}">{rects}</g>'


def symbol_svg(rim: str, bars: str) -> str:
    return wheel_svg(rim) + bars_svg(bars)


# --- Dessin (VectorDrawable) ------------------------------------------------------------------
RIM_PATH = "M50,10 A40,40 0 1,1 50,90 A40,40 0 1,1 50,10 Z"
HANDLES_PATH = "M13.75,66.9 A40,40 0 0,1 13.75,33.1 M86.25,33.1 A40,40 0 0,1 86.25,66.9"
SPOKES_PATH = (
    "M15.5,47.5 h6.5 a2.5,2.5 0 0 1 0,5 h-6.5 a2.5,2.5 0 0 1 0,-5 z "
    "M78,47.5 h6.5 a2.5,2.5 0 0 1 0,5 h-6.5 a2.5,2.5 0 0 1 0,-5 z "
    "M46.5,72 L53.5,72 L56,87.5 L44,87.5 Z"
)


def bar_path(x: float, h: float, w: float = 5) -> str:
    r, top, straight = w / 2, 50 - h / 2, h - w
    return (
        f"M{x:.1f},{top:g} a{r:g},{r:g} 0 0 1 {r:g},{r:g} v{straight:.1f} a{r:g},{r:g} 0 0 1 -{r:g},{r:g} "
        f"a{r:g},{r:g} 0 0 1 -{r:g},-{r:g} v-{straight:.1f} a{r:g},{r:g} 0 0 1 {r:g},-{r:g} z"
    )


BARS_PATH = " ".join(bar_path(x, h) for x, h in BARS)


def vector(rim: str, bars: str, comment: str, size: int = 108, framed: bool = True,
           wheel: tuple = (7, 11), spokes: bool = True, bars_path: str = BARS_PATH) -> str:
    rim_w, handle_w = wheel
    inner = [
        f'<path android:pathData="{RIM_PATH}" android:strokeColor="{rim}" '
        f'android:strokeWidth="{rim_w}" android:fillColor="#00000000" />',
        f'<path android:pathData="{HANDLES_PATH}" android:strokeColor="{rim}" '
        f'android:strokeWidth="{handle_w}" android:strokeLineCap="butt" android:fillColor="#00000000" />',
    ]
    if spokes:
        inner.append(f'<path android:pathData="{SPOKES_PATH}" android:fillColor="{rim}" />')
    inner.append(f'<path android:pathData="{bars_path}" android:fillColor="{bars}" />')
    body = "\n".join("        " + line if framed else "    " + line for line in inner)
    viewport = 108 if framed else 100
    if framed:
        body = (
            '    <group\n        android:scaleX="0.66"\n        android:scaleY="0.66"\n'
            '        android:translateX="21"\n        android:translateY="21">\n' + body + "\n    </group>"
        )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f"<!-- {comment} -->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{size}dp"\n    android:height="{size}dp"\n'
        f'    android:viewportWidth="{viewport}"\n    android:viewportHeight="{viewport}">\n'
        f"{body}\n</vector>\n"
    )


# Notification (24 dp) : jante et poignées plus épaisses, onde réduite à 3 barres larges ; pas de
# branches, illisibles à cette taille.
STAT_BARS = " ".join(bar_path(x, h, 7) for x, h in [(34, 22), (50, 42), (66, 22)])


def android() -> None:
    (RES / "ic_launcher_foreground.xml").write_text(
        vector(CYAN, LIGHT, "Icône de l'appli : logo D « Poignées » (v0.24), généré par scripts/logo/generer_logo.py")
    )
    (RES / "ic_launcher_monochrome.xml").write_text(
        vector("#FFFFFFFF", "#FFFFFFFF", "Icône à thème d'Android 13 : logo D en une couleur (v0.24)")
    )
    (RES / "ic_vera_logo.xml").write_text(
        vector(
            "?attr/veraAccent",
            "?attr/veraText",
            "Logo aux couleurs du thème actif. L'icône de l'appli garde ses couleurs.",
        )
    )
    # Logo de l'en-tête de l'accueil, propre à chaque thème (volant en couleur d'action, onde en
    # couleur secondaire), sans marge autour
    for theme, size in (("aurore", 44), ("carbone", 36), ("harmattan", 44)):
        (RES / f"logo_{theme}.xml").write_text(
            vector(
                "?attr/veraAccent",
                "?attr/veraAccent2",
                f"Logo D de l'en-tête de l'accueil, thème {theme.capitalize()} (v0.24)",
                size=size,
                framed=False,
            )
        )
    (RES / "ic_stat_vera.xml").write_text(
        vector(
            "#FFFFFFFF",
            "#FFFFFFFF",
            "Icône de notification : jante, poignées et onde simplifiée, en blanc (Android la teinte)",
            size=24,
            framed=False,
            wheel=(9, 13),
            spokes=False,
            bars_path=STAT_BARS,
        )
    )


# --- Charte -------------------------------------------------------------------------------------
CIRCLE = re.compile(r'<circle cx="50" cy="50" r="40" fill="none" stroke="(#[0-9A-Fa-f]{6})" stroke-width="7"/>')


def brand_svgs() -> None:
    for svg in sorted((BRAND / "svg").glob("*.svg")):
        text = svg.read_text()
        if "M13.75" in text:
            continue  # déjà au logo D
        new = CIRCLE.sub(lambda m: wheel_svg(m.group(1)), text, count=1)
        if new == text:
            sys.exit(f"Jante introuvable dans {svg}")
        svg.write_text(new)


def render(svg: Path, png: Path, width: int, height: int) -> None:
    subprocess.run(["rsvg-convert", "-w", str(width), "-h", str(height), "-o", str(png), str(svg)], check=True)


def overlay(png: Path, center: tuple, scale: float) -> None:
    """Remplace le symbole d'un visuel sur fond bleu nuit uni (Play Store, avatar, aperçu social)."""
    from PIL import Image, ImageDraw

    image = Image.open(png).convert("RGB")
    cx, cy = center
    radius = 46 * scale + 2
    ImageDraw.Draw(image).ellipse((cx - radius, cy - radius, cx + radius, cy + radius), fill=NIGHT)
    size = round(100 * scale)
    with tempfile.TemporaryDirectory() as tmp:
        src = Path(tmp) / "s.svg"
        src.write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">{symbol_svg(CYAN, LIGHT)}</svg>')
        out = Path(tmp) / "s.png"
        render(src, out, size, size)
        layer = Image.open(out).convert("RGBA")
        image.paste(layer, (round(cx - size / 2), round(cy - size / 2)), layer)
    image.save(png)


def brand_pngs() -> None:
    svg, png = BRAND / "svg", BRAND / "png"
    for tone in ("sombre", "clair"):
        render(svg / f"vera-symbole-fond-{tone}.svg", png / f"vera-symbole-fond-{tone}-1024.png", 1024, 1024)
        render(svg / f"vera-logo-horizontal-fond-{tone}.svg", png / f"vera-logo-horizontal-fond-{tone}.png", 604, 300)
    # Centre et échelle mesurés sur la jante des visuels existants
    overlay(png / "vera-play-store-512.png", (255.5, 255.5), 3.2)
    overlay(png / "vera-github-avatar-500.png", (249.5, 249.5), 3.125)
    overlay(png / "vera-github-social-1280x640.png", (512, 229.5), 1.69)


if __name__ == "__main__":
    android()
    brand_svgs()
    brand_pngs()
    print("Logo D généré.")
