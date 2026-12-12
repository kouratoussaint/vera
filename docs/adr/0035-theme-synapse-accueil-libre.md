# 0035 — Thème Synapse et accueil libre

- **Statut** : Acceptée
- **Date** : 2026-12-12 (v0.57)

## Contexte

Le porteur a demandé un thème où il place lui-même chaque bloc de l'accueil, au doigt, puis un style « IT, high-tech, IA ». La maquette « Synapse » (canevas https://claude.ai/artifact/MYLj7zCviedt1dTJVn6LsV : nuit, mode édition jouable, jour) a été validée le 12 déc. 2026 à 1 h 09, avec Moteur à la place d'Applis dans la barre du bas, et les deux lots (déplacer ; redimensionner) faits ensemble.

## Décision

- 9e thème `VeraTheme.SYNAPSE` (couleurs `synapse_*`, mêmes rôles qu'Aurore, jour P1 à 7:1), polices Space Grotesk et Inter, étiquettes en police à chasse fixe. Fond `SynapseBackdropView` (grille de points de 16 dp, deux lueurs), cœur de Vera `SynapseCoreView` (anneaux qui tournent, 20 images par seconde au plus, seulement visible), compteur `SynapseGaugeView` (arc de 270°, `SpeedDial`).
- Accueil libre : six blocs `FreeBlockView` (raccourcis, Vera, vitesse, musique, voiture, trajet) ; l'en-tête et la barre du bas restent fixes. Le contenu de chaque bloc garde sa mise en page de départ et suit la taille du bloc à la même échelle dans les deux sens (0,8 à 1,6 fois), textes compris.
- Règles pures dans `feature:launcher/FreeLayout` (testées) : grille de 16 dp, zone entre l'en-tête et la barre du bas, pas de chevauchement (le bloc revient à sa place), tailles permises, disposition enregistrée en texte (`VeraPreferences.freeLayout`, donc dans les sauvegardes) ; une disposition abîmée repart de celle de départ.
- Mode édition (`FreeLayoutEditor`, `FreeLayoutToolbar`) : bouton aux quatre flèches de l'en-tête ou appui long sur le fond, **à l'arrêt seulement** (sous 10 km/h), refermé dès que la voiture roule ou que l'accueil est quitté. Glisser, poignée du coin bas-droit, œil pour masquer, « + Bloc » pour remettre, grille, Réinitialiser, Terminer.
- « Toutes les applis » reste en tête de la colonne de raccourcis dans la disposition de départ ; Synapse a Moteur à la place d'Applis dans sa barre du bas (`launcherDockEngine`).

## Conséquences

- Les huit autres thèmes ne changent pas.
- Une disposition ne vaut que pour Synapse.
