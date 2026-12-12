# 0040 — Positions des trajets, au choix du conducteur

- **Statut** : Acceptée ; remplace, pour les trajets seulement, la règle « aucune position gardée » (ADR 0006, 0019, 0034)
- **Date** : 2026-12-12 (v0.62)

## Contexte

Depuis la v0.19, Vera ne gardait aucune position : seules la vitesse et la distance étaient calculées. Le 12 déc. 2026 (11 h 57), le porteur a demandé que Vera garde les positions ; à 14 h 38 il a précisé : au choix, le tracé du trajet ou le départ et l'arrivée ; gardées jusqu'à ce qu'il les efface ; comprises dans la sauvegarde Google Drive.

## Décision

- Réglage `VeraPreferences.tripPlaces` (Réglages › Conduite › Positions des trajets) : **Départ et arrivée** (par défaut), **Tracé complet**, ou **Coupées**.
- `feature:followup/TrackRecorder` (pur, testé) note les positions reçues pendant que la voiture roule (`OdometerTracker` → `TrackFeed`) : premier et dernier point, ou un point tous les 50 m (5 000 au plus) et le dernier. Tout reste en mémoire jusqu'à la fin du trajet.
- Table `trip_point` (base v6, migration automatique) reliée au trajet ; `TripPointDao`. Les trajets qui ont des positions ne sont plus effacés après 13 mois : positions et trajet restent jusqu'à ce que le conducteur les efface (par trajet dans « Lieux du trajet », ou toutes dans « Tes données »). Les positions d'un trajet effacé partent au trajet suivant (après le délai d'« Annuler »).
- Écran `trips/TripPlacesActivity` (bouton « Lieux » d'un trajet) : tracé sans fond de carte (`TrackView`, `TrackShape`), coordonnées du départ et de l'arrivée, ouverture dans l'appli de navigation (`geo:`), effacement. Aucune adresse n'est cherchée sur internet.
- Les positions vont dans la sauvegarde (fichiers de la base), donc chiffrées sur la clé et sur Google Drive. Elles n'entrent ni dans le carnet envoyé (PDF, tableur), ni dans le journal, ni dans le rapport d'essai.
- Textes mis à jour : règles de confidentialité, « Tes données », démarrage guidé, guide, site.

## Conséquences

- La règle « jamais de position » reste vraie pour le journal, les rapports, les relevés et les envois.
- Un futur lot qui afficherait une carte avec fond devra passer par internet (coupé par défaut) ou par des cartes hors ligne : à décider avec le porteur.
