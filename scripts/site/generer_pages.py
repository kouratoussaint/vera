#!/usr/bin/env python3
"""Génère site/confidentialite.html et site/conditions.html depuis leur source Markdown (docs/).

Usage : python3 scripts/site/generer_pages.py   (depuis la racine du dépôt ; pip install markdown)
Le style vient de site/index.html, pour garder la même allure que la page d'accueil.
"""
import re
from pathlib import Path

import markdown

ROOT = Path(__file__).resolve().parents[2]
PAGES = [
    ("docs/confidentialite.md", "site/confidentialite.html", "Règles de confidentialité",
     "Ce que Vera, assistante vocale hors ligne pour autoradio, fait des données : rien ne quitte l'autoradio sans le conducteur."),
    ("docs/conditions-utilisation.md", "site/conditions.html", "Conditions d'utilisation",
     "Conditions d'utilisation de Vera, assistante vocale libre pour autoradio Android, éditée par FasoSoft."),
]
EXTRA_STYLE = """<style>
  header.small { padding: 28px 24px; }
  header.small img.logo { width: 180px; }
  article { max-width: 820px; margin: 0 auto; padding: 8px 24px 48px; }
  article h1 { font-size: 2rem; margin: 32px 0 4px; }
  article h2 { font-size: 1.35rem; margin: 36px 0 10px; }
  article li { margin-bottom: 6px; }
  code { background: #E8EEF3; padding: 1px 6px; border-radius: 6px; }
</style>"""


def main() -> None:
    index = (ROOT / "site/index.html").read_text(encoding="utf-8")
    style = index[index.index("<style>"):index.index("</style>") + len("</style>")]
    for source, target, title, description in PAGES:
        body = markdown.markdown((ROOT / source).read_text(encoding="utf-8"), extensions=["extra"])
        body = re.sub(r'(?<!href=")(https://[^\s<]+[^\s<.,;)])', r'<a href="\1">\1</a>', body)
        html = f"""<!DOCTYPE html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title} — Vera</title>
<meta name="description" content="{description}">
<link rel="icon" href="img/vera-icone.svg" type="image/svg+xml">
{style}
{EXTRA_STYLE}
</head>
<body>
<header class="small"><a href="./"><img class="logo" src="img/vera-logo.svg" alt="Vera, page d'accueil"></a></header>
<article>
{body}
</article>
<footer><a href="./">Accueil</a> · <a href="confidentialite.html">Règles de confidentialité</a> · <a href="conditions.html">Conditions d'utilisation</a><br>Vera · FasoSoft · logiciel libre sous licence Apache 2.0 · Ouagadougou</footer>
</body>
</html>
"""
        (ROOT / target).write_text(html, encoding="utf-8")
        print(f"{target} généré depuis {source}")


if __name__ == "__main__":
    main()
