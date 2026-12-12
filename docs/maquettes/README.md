# Captures des maquettes

Rendus automatiques des écrans reproduits d'après le Labo Vera, à 1280 × 800 dp, thèmes de nuit (tests `MaquettesScreenshotTest`, Roborazzi + Robolectric). La CI les régénère à chaque pull request dans l'artefact `captures-maquettes`.

| Écran | Aurore | Carbone | Harmattan |
| --- | --- | --- | --- |
| Accueil | ![](captures/accueil_aurore.png) | ![](captures/accueil_carbone.png) | ![](captures/accueil_harmattan.png) |
| Moteur | ![](captures/moteur_aurore.png) | ![](captures/moteur_carbone.png) | ![](captures/moteur_harmattan.png) |
| Fiche du véhicule | ![](captures/fiche_aurore.png) | ![](captures/fiche_carbone.png) | ![](captures/fiche_harmattan.png) |
| Santé du véhicule | ![](captures/sante_aurore.png) | ![](captures/sante_carbone.png) | ![](captures/sante_harmattan.png) |
| Lanceur | ![](captures/lanceur_aurore.png) | ![](captures/lanceur_carbone.png) | ![](captures/lanceur_harmattan.png) |
| Accueil, de jour | ![](captures/accueil_aurore_jour.png) | ![](captures/accueil_carbone_jour.png) | ![](captures/accueil_harmattan_jour.png) |
| Lanceur, de jour | ![](captures/lanceur_aurore_jour.png) | ![](captures/lanceur_carbone_jour.png) | ![](captures/lanceur_harmattan_jour.png) |
| Lanceur, alerte (v0.49) | ![](captures/lanceur_aurore_alerte.png) | ![](captures/lanceur_carbone_alerte.png) | ![](captures/lanceur_harmattan_alerte.png) |
| Moteur, de jour | ![](captures/moteur_aurore_jour.png) | ![](captures/moteur_carbone_jour.png) | ![](captures/moteur_harmattan_jour.png) |
| Réglages, de jour | ![](captures/ecran_reglages_aurore_jour.png) | ![](captures/ecran_reglages_carbone_jour.png) | ![](captures/ecran_reglages_harmattan_jour.png) |
| Personnaliser l'accueil, de jour | ![](captures/reglages_aurore_jour.png) | ![](captures/reglages_carbone_jour.png) | ![](captures/reglages_harmattan_jour.png) |
| Toutes les applis | ![](captures/applis_aurore.png) | ![](captures/applis_carbone.png) | ![](captures/applis_harmattan.png) |
| Personnaliser l'accueil | ![](captures/reglages_aurore.png) | ![](captures/reglages_carbone.png) | ![](captures/reglages_harmattan.png) |

## Lagon (v0.50, ADR 0031)

| Lanceur, nuit | Lanceur, jour | Lanceur, alerte |
| --- | --- | --- |
| ![](captures/lanceur_lagon.png) | ![](captures/lanceur_lagon_jour.png) | ![](captures/lanceur_lagon_alerte.png) |

Les autres écrans en Lagon suivent les couleurs du thème (`moteur_lagon`, `sante_lagon`, `reglages_lagon`…, artefact CI `captures-maquettes`).

## Néon, Cadran, Horizon et Course (v0.51, ADR 0032)

| Thème | Nuit | Jour | Alerte |
| --- | --- | --- | --- |
| Néon | ![](captures/lanceur_neon.png) | ![](captures/lanceur_neon_jour.png) | ![](captures/lanceur_neon_alerte.png) |
| Cadran | ![](captures/lanceur_cadran.png) | ![](captures/lanceur_cadran_jour.png) | ![](captures/lanceur_cadran_alerte.png) |
| Horizon | ![](captures/lanceur_horizon.png) | ![](captures/lanceur_horizon_jour.png) | ![](captures/lanceur_horizon_alerte.png) |
| Course | ![](captures/lanceur_course.png) | ![](captures/lanceur_course_jour.png) | ![](captures/lanceur_course_alerte.png) |

## Synapse, accueil libre (v0.57, ADR 0035)

| Nuit | Jour | Disposition changée | Alerte |
| --- | --- | --- | --- |
| ![](captures/lanceur_synapse.png) | ![](captures/lanceur_synapse_jour.png) | ![](captures/lanceur_synapse_libre.png) | ![](captures/lanceur_synapse_alerte.png) |

Mode édition : artefact CI `captures-maquettes`, `lanceur_synapse_edition.png` et `lanceur_synapse_edition_jour.png`.

Tests `MaquettesScreenshotTest` et `LanceurScreenshotTest`. Données d'exemple : celles des maquettes (72 km/h sur profil Route, 62 % de carburant, vidange dans 1 240 km, code P0171 sur l'écran Moteur).

Depuis la v0.25, les thèmes de jour suivent P1 « Clair renforcé » (ADR 0018).

## Logo « Poignées » (v0.24)

Icône de l'appli carrée et ronde, version une couleur, icône de notification à 24 dp et agrandie (`LogoScreenshotTest`) :

![](captures/logo_icones.png)
