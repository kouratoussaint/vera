# 0037 — Moteur dans la barre du bas, santé et clim dans Voiture

- **Statut** : Acceptée
- **Date** : 2026-12-12 (v0.59)

## Contexte

Plan validé par le porteur le 12 déc. 2026 (11 h 57) : Moteur dans tous les thèmes, Aurore par défaut, santé en tête de Voiture, une place pour la clim, pas de bloc Clim sur l'accueil.

## Décision

- Barre du bas de l'accueil : Moteur (`launcherDockEngine`, `EngineActivity`) remplace Applis dans les 9 thèmes. Aurore, Carbone, Harmattan, Néon et Course changent l'entrée ; Lagon et Cadran gagnent une pilule Moteur ; Horizon, sans barre du bas, a Moteur à côté de Voiture. « Toutes les applis » reste le premier raccourci. La barre des autres écrans (`DockView`) ne change pas.
- Aurore reste le thème des nouvelles installations (`VeraTheme.DEFAULT`, vérifié par `Android81Test.auroreParDefaut`).
- Voiture : bandeau de santé au-dessus des tuiles (score sur 100 coloré, état, phrase de `ProSpeech.health`) qui ouvre « Mon véhicule » ; la tuile Santé devient la tuile Clim.
- Écran Clim (`vehicle/AirActivity`) : l'état du boîtier CAN ligne par ligne (`core:support/AirRows`), l'interrupteur « Annoncer les changements de la clim », toujours en lecture seule (ADR 0029). Le relevé des codes reste dans Réglages › Diagnostic › Boîtier CAN. À la voix : « montre la clim », « écran de la clim ».
- Pas de bloc Clim sur l'accueil.

## Conséquences

- L'entrée Applis disparaît de l'accueil ; `LauncherActions.apps()` sert encore à « Toutes les applis ».
