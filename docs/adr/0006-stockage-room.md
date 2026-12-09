# 0006 — Stockage local avec Room

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

Jusqu'à la v0.4, Vera ne gardait que quelques réglages, dans les préférences Android. Le suivi de la voiture (v0.5) ajoute un carnet d'entretien qui grandit avec le temps, et la v0.6 ajoutera les pleins de carburant. Ces données doivent survivre aux mises à jour de l'appli et pouvoir évoluer.

## Décision

- Le suivi est enregistré dans une base SQLite gérée par Room 2.6, compilée avec KSP. Le schéma de chaque version est exporté dans `app/schemas` et versionné, pour écrire et tester les migrations.
- Le catalogue des entretiens et des échéances reste dans un fichier JSON du module `feature:followup`. La base ne garde que ce que le conducteur a renseigné : une ligne n'existe qu'une fois un entretien modifié.
- Le compteur estimé, mis à jour une fois par seconde en roulant, reste dans les préférences et n'est écrit que tous les 200 m.
- Les règles (urgence, rappels, phrases) sont dans `feature:followup`, sans Android, et testées sans base.

## Conséquences

- Les données restent sur l'appareil, conformément à l'ADR 0001.
- Toute modification du schéma demande une migration Room et un nouveau fichier de schéma.
- KSP doit suivre la version de Kotlin : il faudra le mettre à jour en même temps (voir la PR Dependabot #10).
