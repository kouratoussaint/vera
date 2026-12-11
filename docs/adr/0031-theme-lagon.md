# 0031 — Thème Lagon

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.50)

## Contexte

Le porteur a montré cinq lanceurs d'autoradio qui lui plaisent. Cinq maquettes en ont été tirées (canevas « Vera — cinq nouveaux thèmes du lanceur »), avec le logo Vera et seulement des données réelles de Vera. Il a retenu **Lagon**, inspiré d'un lanceur turquoise à cadran central, après deux demandes : la vitesse actuelle en grand comme dans les autres thèmes, et « Toutes les applis » toujours à gauche ; et, pour tout thème qui montre une voiture, une route et une voiture animées quand la voiture roule.

## Décision

- Quatrième thème `VeraTheme.LAGON` (`Theme.Vera.Lagon`, `Theme.Vera.Lagon.Jour`), en plus d'Aurore, Carbone et Harmattan. Mêmes rôles de couleur qu'Aurore (`lagon_*`), turquoise `#2DD4BF` de nuit, `#0B5D57` de jour (P1, 7:1 comme les autres thèmes de jour). Polices Sora et Inter, comme Aurore. Pas d'image de fond : un halo dessiné (`bg_lagon_root`).
- Accueil `launcher_lagon.xml` : cadran `LagonDialView` au centre (vitesse en grand, voiture vue de dessus `car_top_solid`), quatre mesures autour (moteur, batterie, carburant, entretien), codes défaut et prochaine échéance dessous, musique en bas du cadran ; salutation de Vera en haut à gauche, limite en haut à droite ; huit raccourcis en pilules, quatre à gauche (« Toutes les applis » en haut) et quatre à droite (`LauncherStyle.LAGON`) ; barre du bas : profils, Vera, trajet en cours, Voiture, Réglages. Le bandeau d'alerte prend la place du logo.
- Animation : les deux lignes de route défilent à 3 dp par seconde et par km/h et la voiture vibre de 1,5 dp, seulement si la vitesse GPS est au-dessus de 0 ; à l'arrêt, rien ne se redessine. Au plus 30 images par seconde, et seulement quand le cadran est visible.

## Conséquences

- Mêmes identifiants et même logique (`HomeScreen`, `LauncherScreen`) que les autres thèmes ; seul le cadran (`LauncherLagon.kt`) est propre à Lagon.
- Les quatre autres maquettes (Néon, Cadran, Horizon, Course) restent sur le canevas, sans date.
