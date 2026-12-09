# 0001 — Tout fonctionne hors ligne

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

L'autoradio n'a souvent pas de connexion internet, et la couverture mobile est irrégulière sur la route. La voix du conducteur et ses trajets sont des données personnelles.

## Décision

Aucune fonction de Vera ne dépend d'internet. Les modèles vocaux sont embarqués dans l'APK, les données restent sur l'appareil, et l'application ne demande pas la permission `INTERNET`.

## Conséquences

- Fiabilité et confidentialité garanties par construction.
- Pas de conversation libre par grand modèle de langage, ni de détection des limitations de vitesse en ligne.
- Taille de l'APK surveillée (cible inférieure à 80 Mo avec le modèle vocal).
