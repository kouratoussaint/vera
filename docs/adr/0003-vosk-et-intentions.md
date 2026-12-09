# 0003 — Vosk et moteur d'intentions maison

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

Il faut comprendre des commandes en français, hors ligne, sur un processeur ARM peut-être 32 bits, avec 2 Go de RAM. Un modèle de langage embarqué ne tient pas dans ces limites.

## Décision

- Reconnaissance vocale : Vosk, petit modèle français.
- Compréhension : moteur d'intentions maison dans `core:nlu` (normalisation du texte, règles, synonymes, extraction des nombres), décrit par des fichiers JSON.
- Mot de réveil : modèle dédié « Vera » entraîné avec openWakeWord, grammaire restreinte de Vosk en secours.

## Conséquences

- Réponses rapides et prévisibles, logique entièrement testable par des tests unitaires.
- Chaque nouvelle commande demande d'écrire ses formulations ; pas de conversation libre.
