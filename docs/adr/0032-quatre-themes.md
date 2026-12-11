# 0032 — Thèmes Néon, Cadran, Horizon et Course

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.51)

## Contexte

Après Lagon (ADR 0031), le porteur a demandé d'ajouter aussi les quatre autres maquettes du canevas « Vera — cinq nouveaux thèmes du lanceur » : Néon (son autoradio), Cadran (noir et or), Horizon (paysage clair) et Course (rouge et carbone). Ses règles restent : vitesse actuelle en grand, salutation de Vera bien visible, « Toutes les applis » toujours à gauche, route et voiture animées quand la voiture roule, logo Vera partout, seulement les données réelles de Vera.

## Décision

- Quatre thèmes de plus (`VeraTheme.NEON`, `CADRAN`, `HORIZON`, `COURSE`), chacun de nuit et de jour (P1, 7:1 comme les autres), mêmes rôles de couleur qu'Aurore (`neon_*`, `cadran_*`, `horizon_*`, `course_*`). Polices déjà livrées : Space Grotesk (Néon), Barlow Condensed (Cadran, Course), Sora et DM Sans (Horizon). Course utilise Barlow Condensed à la place de la police de la maquette, pour ne pas ajouter de fichier.
- Néon : `NeonRoadView` (route en perspective, traînées, voiture vue de l'arrière ; traits et traînées qui défilent et voiture qui vibre seulement en roulant, au plus 30 images par seconde), barre verticale des cinq entrées, heure et salutation, lecteur, huit raccourcis (Toutes les applis à gauche) et bloc Voiture.
- Cadran : `CadranDialView` (arc de vitesse sur 270°, 0 à 140 km/h), pilules de chaque côté comme Lagon, carburant et entretien dans la barre du bas.
- Horizon : `HorizonHeroView` (paysage), salutation en grand sur le paysage (texte blanc, `veraOnHero`), huit raccourcis ronds dans la barre de gauche (Toutes les applis en haut), cartes heure, lecteur, voiture et trajet. Pas de voiture dessinée, donc pas d'animation.
- Course : `CourseGaugeView` (compteur à aiguille 0 à 240 km/h), menu des cinq entrées, quatre mesures (mêmes vues que Lagon), carte Vera, trajet, lecteur, huit boutons inclinés.
- Les cadrans et la route suivent la vitesse par une interface commune `SpeedDial`. Vignettes de thème : trois par ligne dans « Personnaliser l'accueil », quatre par ligne dans Apparence.

## Conséquences

- Huit thèmes, une seule logique d'accueil (`HomeScreen`, `LauncherScreen`, mêmes identifiants).
- Les captures de chaque écran se font désormais dans huit thèmes : la CI prend plus de temps.
