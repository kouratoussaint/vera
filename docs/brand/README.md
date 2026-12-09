# Identité visuelle de Vera

Ce dossier contient le logo officiel de Vera, « Volant et onde vocale » : un anneau qui évoque le volant, traversé d'une onde vocale de 7 barres.

## Contenu

| Dossier | Fichiers | Usage |
| --- | --- | --- |
| `svg/` | `vera-symbole-*.svg` | Symbole seul : fond sombre, fond clair, monochrome noir, monochrome blanc |
| `svg/` | `vera-logo-horizontal-*.svg`, `vera-logo-vertical-*.svg` | Symbole + mot « Vera » (texte vectorisé, aucune police requise) |
| `app/src/main/res/` | `drawable/ic_launcher_*`, `mipmap-*/`, `values/ic_launcher_background.xml` | Icône de l'application (déjà en place dans le module `app`) |
| `png/` | `vera-play-store-512.png` | Icône pour la fiche Play Store ou F-Droid |
| `png/` | `vera-github-avatar-500.png` | Avatar du dépôt ou de l'organisation GitHub |
| `png/` | `vera-github-social-1280x640.png` | Aperçu social du dépôt (Settings › Social preview) |
| `png/` | `vera-symbole-*-1024.png`, `vera-logo-horizontal-*.png` | Documents, présentations, README |

L'icône Android est adaptative (Android 8 et plus) : avant-plan vectoriel, arrière-plan bleu nuit, et couche monochrome pour les icônes à thème d'Android 13. Les PNG `mipmap-*` servent aux versions plus anciennes.

## Couleurs

| Rôle | Couleur | Code |
| --- | --- | --- |
| Fond principal | Bleu nuit | `#0E1116` |
| Surfaces | Gris ardoise | `#1A1F27` |
| Anneau sur fond sombre | Cyan | `#22D3EE` |
| Anneau sur fond clair | Cyan foncé | `#0891B2` |
| Barres et mot sur fond sombre | Blanc cassé | `#E6EDF3` |
| Fond clair de référence | Gris très clair | `#F4F6F8` |
| Avertissement (interface) | Ambre | `#F5B301` |
| Défaut ou urgence (interface) | Rouge | `#EF4444` |

## Typographie

Le mot « Vera » est en **Roboto Medium**, avec un espacement de 0,06 em. L'interface utilise Roboto, déjà présente sur Android.

## Règles d'usage

- **Zone de protection** : laissez autour du logo un espace vide au moins égal au quart du diamètre de l'anneau.
- **Taille minimale** : 24 px (ou 6 mm) de haut pour le symbole seul ; 96 px de large pour le logo horizontal.
- **Choix de la version** : version « fond sombre » sur fond foncé, version « fond clair » sur fond clair, monochrome quand une seule couleur est possible (gravure, tampon, impression noir et blanc).

À ne pas faire :

- Changer les couleurs, ajouter un dégradé, une ombre ou un contour.
- Étirer, incliner ou faire pivoter le logo.
- Modifier le nombre ou les hauteurs des barres.
- Récrire le mot « Vera » dans une autre police.
- Poser le logo sur une photo chargée sans fond uni derrière.
