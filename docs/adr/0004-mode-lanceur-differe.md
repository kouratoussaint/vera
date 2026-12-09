# 0004 — Mode lanceur en déclinaison séparée

- **Statut** : Remplacée par l'[ADR 0014](0014-lanceur-integre.md)
- **Date** : 2026-12-09

## Contexte

Utiliser Vera comme lanceur (écran d'accueil) de l'autoradio rendrait son démarrage automatique infaillible. L'autoradio de référence accepte les lanceurs tiers. Mais un lanceur doit aussi ouvrir les autres applications, et d'autres utilisateurs voudront garder le leur.

## Décision

L'application est développée d'abord. Le mode lanceur sera une déclinaison séparée, construite ensuite sur le même code.

## Conséquences

- Le périmètre de l'application reste concentré sur la voix, la vitesse et le suivi du véhicule.
- En attendant, le démarrage automatique repose sur le service de premier plan et la détection du réveil de l'écran.
- L'écran d'accueil doit rester réutilisable comme futur écran de lanceur.
