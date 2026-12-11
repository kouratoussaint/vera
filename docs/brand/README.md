# Identité visuelle de Vera

Ce dossier contient le logo officiel de Vera, « Poignées » (proposition D du Labo, depuis la v0.24) : un volant (jante, deux poignées épaisses à 9 h et 3 h, trois branches fines) traversé d'une onde vocale de 7 barres.

Tous les fichiers du logo se régénèrent avec `python3 scripts/logo/generer_logo.py` (icônes Android, SVG et PNG de ce dossier).

## Dessin

Repère 100 × 100 :

- **Jante** : cercle de centre (50, 50), rayon 40, contour de 7, sans remplissage.
- **Poignées** : arcs de la jante de part et d'autre de 9 h et 3 h (`M13.75 66.9 A40 40 0 0 1 13.75 33.1 M86.25 33.1 A40 40 0 0 1 86.25 66.9`), contour de 11, extrémités droites.
- **Branches** : deux barres de 11,5 × 5 arrondies (x = 13 et 75,5 ; y = 47,5) et une branche basse en trapèze (`M46.5 72 L53.5 72 L56 87.5 L44 87.5 Z`).
- **Onde** : 7 barres de 5 de large aux bouts arrondis, centrées en x = 26 à 74 tous les 8, hauteurs 10, 20, 32, 42, 32, 20, 10.
- Jante, poignées et branches prennent la couleur du volant ; l'onde celle des barres.
- **Icône de notification** (24 dp) : jante et poignées plus épaisses, onde réduite à 3 barres, sans branches, illisibles à cette taille.

## Contenu

| Dossier | Fichiers | Usage |
| --- | --- | --- |
| `svg/` | `vera-symbole-*.svg` | Symbole seul : fond sombre, fond clair, monochrome noir, monochrome blanc |
| `svg/` | `vera-logo-horizontal-*.svg`, `vera-logo-vertical-*.svg` | Symbole + mot « Vera » (texte vectorisé, aucune police requise) |
| `app/src/main/res/` | `drawable/ic_launcher_*`, `mipmap-anydpi/`, `values/ic_launcher_background.xml` | Icône de l'application (déjà en place dans le module `app`) |
| `app/src/main/res/` | `drawable/logo_aurore.xml`, `logo_carbone.xml`, `logo_harmattan.xml`, `ic_vera_logo.xml` | Logo aux couleurs du thème (en-tête de l'accueil) |
| `app/src/main/res/` | `drawable/ic_stat_vera.xml` | Icône de notification simplifiée |
| `png/` | `vera-play-store-512.png` | Icône pour la fiche Play Store ou F-Droid |
| `png/` | `vera-github-avatar-500.png` | Avatar du dépôt ou de l'organisation GitHub |
| `png/` | `vera-github-social-1280x640.png` | Aperçu social du dépôt (Settings › Social preview) |
| `png/` | `vera-symbole-*-1024.png`, `vera-logo-horizontal-*.png` | Documents, présentations, README |

L'icône Android est adaptative (Android 8 et plus, la version minimale de Vera) : avant-plan vectoriel, arrière-plan bleu nuit, et couche monochrome pour les icônes à thème d'Android 13. Aucun PNG `mipmap` n'est nécessaire.

## Couleurs

| Rôle | Couleur | Code |
| --- | --- | --- |
| Fond principal | Bleu nuit | `#0E1116` |
| Surfaces | Gris ardoise | `#1A1F27` |
| Volant sur fond sombre | Cyan | `#22D3EE` |
| Volant sur fond clair | Cyan foncé | `#0891B2` |
| Barres et mot sur fond sombre | Blanc cassé | `#E6EDF3` |
| Fond clair de référence | Gris très clair | `#F4F6F8` |
| Avertissement (interface) | Ambre | `#F5B301` |
| Défaut ou urgence (interface) | Rouge | `#EF4444` |

## Thèmes de l'application

Depuis la v0.8, l'interface existe en trois thèmes (ADR 0008), quatre depuis la v0.50 avec Lagon (ADR 0031), huit depuis la v0.51 avec Néon, Cadran, Horizon et Course (ADR 0032, couleurs dans `colors.xml`). Les couleurs ci-dessus restent celles du logo et de l'icône.

| Rôle | Aurore (par défaut) | Carbone | Harmattan | Lagon (v0.50) |
| --- | --- | --- | --- | --- |
| Fond | `#070B1A` | `#050505` | `#17110C` | `#051416` |
| Surfaces | `#121A2E` | `#111214` | `#221912` | `#0B2629` |
| Action (boutons) | Cyan `#22D3EE` | Ambre `#F59E0B` | Terracotta `#E2673A` | Turquoise `#2DD4BF` |
| Texte | `#EAF0FF` | `#F5F5F4` | `#F3E6CF` | `#E6FBF8` |
| Tout va bien | Cyan `#22D3EE` | Vert `#22C55E` | Vert `#6CC486` | Vert `#34D399` |
| Ça approche | Ambre `#FBBF24` | Jaune `#FACC15` | Or `#E9B44C` | Ambre `#FBBF24` |
| Danger | Rouge `#F87171` | Rouge `#EF4444` | Rouge `#FF5A4F` | Rouge `#F87171` |
| Grands chiffres | Roboto Thin | Roboto Condensed | Roboto Light | Sora |
| Arrondis | Doux (24 dp) | Vifs (12 dp) | Ronds (28 dp) | Pilules (36 dp) |
| Décor | Halos cyan et violet | Aucun | Liseré tissé inspiré du Faso Dan Fani | Cadran et voiture animée |

## Typographie

Le mot « Vera » est en **Roboto Medium**, avec un espacement de 0,06 em. L'interface utilise Roboto, déjà présente sur Android.

## Règles d'usage

- **Zone de protection** : laissez autour du logo un espace vide au moins égal au quart du diamètre du volant.
- **Taille minimale** : 24 px (ou 6 mm) de haut pour le symbole seul ; 96 px de large pour le logo horizontal.
- **Choix de la version** : version « fond sombre » sur fond foncé, version « fond clair » sur fond clair, monochrome quand une seule couleur est possible (gravure, tampon, impression noir et blanc).

À ne pas faire :

- Changer les couleurs, ajouter un dégradé, une ombre ou un contour.
- Étirer, incliner ou faire pivoter le logo.
- Modifier le nombre ou les hauteurs des barres, ou retirer les poignées et les branches (sauf l'icône de notification).
- Récrire le mot « Vera » dans une autre police.
- Poser le logo sur une photo chargée sans fond uni derrière.
