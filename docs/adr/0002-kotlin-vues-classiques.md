# 0002 — Kotlin et vues Android classiques

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

L'autoradio de référence a un processeur 4 cœurs à 1,3 GHz, 2 Go de RAM, et tourne réellement sous Android 8.1 (API 27). Jetpack Compose demande plus de mémoire et ralentit le premier affichage sur ce type de matériel.

## Décision

Application native en Kotlin, interface en vues Android classiques avec ViewBinding, version minimale API 26, cible API 34.

## Conséquences

- Démarrage rapide et faible consommation de mémoire.
- Moins de confort de développement qu'avec Compose ; la décision pourra être revue si le matériel cible évolue.
