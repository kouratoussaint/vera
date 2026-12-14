# 0047 — Carnet de trajets : détail à gauche, jours repliables, Voir sur Maps, plus de pro ni perso

- **Statut** : Acceptée (v0.77)
- **Date** : 2026-12-14
- **Complète** : [0040](0040-positions-des-trajets.md), [0025](0025-suppression-rattrapable.md)

## Contexte

Demande du porteur (14 déc., capture du carnet à l'appui), maquette validée (« c'est parfait ») : enlever les trajets pro et perso ; un appui sur un trajet montre son détail à gauche sans masquer la semaine et le mois ; trajets décalés sous leur jour ; jours repliables ; « Voir sur Maps » à la place de « Lieux et tracé ».

## Décision

- **Plus de motif pro ou perso** : ni pastille, ni appui, ni « km pro » du mois, ni phrase à la voix (`TRIP_PURPOSE` retirée), ni colonne dans le carnet envoyé (la colonne CSV `motif` devient `note`). La colonne `purpose` de la base reste (pas de migration), vide pour les nouveaux trajets ; `TripData.purpose` part toujours vide vers Vera Mobile.
- **Colonne de gauche** : semaine et mois côte à côte, graphique compact (le jour du trajet choisi à l'accent), puis le détail du trajet touché (`TripDetailPanel`) : jour et heures, km, minutes, vitesse moyenne, carburant (L, L/100), coût, note, aperçu du tracé (appui : l'écran des lieux en grand), « Voir sur Maps », « Effacer » (avec « Annuler » 5 s). L'appui long pour effacer disparaît.
- **Liste** : trajets décalés sous leur jour avec un filet ; épingle si le trajet a des positions ; un appui sur un jour le replie ou le déplie ; « Tout replier / Tout déplier ». À l'ouverture, les jours de la semaine en cours sont dépliés, les plus anciens repliés ; gardé le temps de la visite (`TripFolds`).
- **Voir sur Maps** (`TripRoute.mapsUrl`) : lien Google Maps `dir/?api=1` du départ à l'arrivée, par au plus 8 points du tracé répartis le long du trajet, en voiture ; un seul point : le lieu. Google Maps d'abord, sinon toute appli qui ouvre le lien. Maps recalcule la route par ces points : ce n'est pas le tracé exact. Journal : nombre de points seulement.

## Conséquences

- Les positions ne sortent vers Maps qu'à l'appui du conducteur sur « Voir sur Maps » ; avec internet, Google les reçoit. Page de confidentialité mise à jour.
- Sans positions gardées (Réglages › Conduite › Positions des trajets : aucune), le bouton est grisé et le détail le dit.
