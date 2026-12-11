#!/usr/bin/env python3
"""Guide du conducteur d'une page (v0.46) : docs/guide-conducteur.pdf, depuis app/src/main/assets/guide.txt.

Le même texte est affiché dans l'appli (Réglages › Avancé › Guide du conducteur). Polices Inter (OFL)
de l'appli. À relancer après chaque changement du guide (le PDF doit tenir sur une page).
"""
from pathlib import Path

from reportlab.lib.colors import HexColor
from reportlab.lib.pagesizes import A4
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import BalancedColumns, Paragraph, SimpleDocTemplate, Spacer
from reportlab.lib.styles import ParagraphStyle

ROOT = Path(__file__).resolve().parents[2]
FONTS = ROOT / "app" / "src" / "main" / "res" / "font"
INK = HexColor("#0E1116")
ACCENT = HexColor("#0B5E86")


def main() -> None:
    pdfmetrics.registerFont(TTFont("Inter", FONTS / "inter_400.ttf"))
    pdfmetrics.registerFont(TTFont("Inter-Bold", FONTS / "inter_600.ttf"))
    title = ParagraphStyle("t", fontName="Inter-Bold", fontSize=26, leading=31, textColor=INK)
    lead = ParagraphStyle("l", fontName="Inter", fontSize=13, leading=17, textColor=INK, spaceAfter=6)
    section = ParagraphStyle("s", fontName="Inter-Bold", fontSize=14.5, leading=18, textColor=ACCENT,
                             spaceBefore=12, spaceAfter=4)
    bullet = ParagraphStyle("b", fontName="Inter", fontSize=11.5, leading=15, textColor=INK,
                            leftIndent=11, bulletIndent=0, spaceAfter=4)

    head, body = [], []
    for raw in (ROOT / "app" / "src" / "main" / "assets" / "guide.txt").read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line:
            continue
        if line.startswith("# "):
            head.append(Paragraph(line[2:], title))
        elif line.startswith("## "):
            body.append(Paragraph(line[3:], section))
        elif line.startswith("- "):
            body.append(Paragraph(line[2:], bullet, bulletText="•"))
        else:
            head.append(Paragraph(line, lead))

    out = ROOT / "docs" / "guide-conducteur.pdf"
    doc = SimpleDocTemplate(str(out), pagesize=A4, leftMargin=14 * mm, rightMargin=14 * mm,
                            topMargin=13 * mm, bottomMargin=12 * mm, title="Vera — guide du conducteur",
                            author="FasoSoft", subject="Guide du conducteur de Vera")
    doc.build(head + [Spacer(1, 4), BalancedColumns(body, nCols=2, spaceBefore=0, innerPadding=7 * mm)])
    print(f"{out.relative_to(ROOT)} : {out.stat().st_size} octets")


if __name__ == "__main__":
    main()
