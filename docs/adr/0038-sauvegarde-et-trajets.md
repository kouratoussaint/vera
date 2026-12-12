# 0038 — Sauvegarde qui se rappelle, note au carnet, problèmes aux contrôles

- **Statut** : Acceptée
- **Date** : 2026-12-12 (v0.60)

## Contexte

Plan validé par le porteur le 12 déc. 2026 (11 h 57) : la sauvegarde Google Drive dépend d'internet, coupé par défaut, et pouvait ne plus partir sans que personne le voie ; la note de conduite du bilan (v0.55) était perdue au redémarrage ; un point raté aux contrôles avant départ n'était gardé nulle part.

## Décision

- Tuile Sauvegarde : « Drive : aujourd'hui / hier / il y a N jours » (`core:support/UpkeepNotes`). Écran Drive : date du dernier envoi avec le même délai ; internet s'autorise directement, avec la confirmation de l'écran Internet (`confirmInternet`).
- Salutation (`service/GreeterNotes`) : Drive relié et rien envoyé depuis 7 jours (ou jamais) → phrase qui dit quoi faire (autoriser internet, ou connecter l'autoradio), une fois par jour au plus (`driveReminded`).
- Carnet : colonne `score` (note sur 10) dans `trip`, base v5 en migration automatique ; gardée seulement pour les trajets qui ont un bilan (arrivée, 3 km et plus). Trajets : « Note moyenne » de la semaine, et la note sur chaque ligne. Toujours aucun lieu.
- Contrôles avant départ : un appui coche, le deuxième signale « Problème », le troisième le dit réglé. Les points signalés (`checksProblems`, leurs noms seulement) sont rappelés à chaque salutation et montrés dans la barre de Voiture jusqu'à leur réglage.

## Conséquences

- Les sauvegardes restaurées d'une base v4 migrent seules ; les anciens trajets n'ont pas de note.
- Pages de confidentialité et « Tes données » mentionnent la note de conduite.
