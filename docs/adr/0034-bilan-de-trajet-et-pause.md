# 0034 — Bilan de fin de trajet et pause après 2 h

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.55)

## Contexte

Le plan validé le 11 déc. 2026 prévoit, dans « Au quotidien » (v1.1), un bilan de fin de trajet à l'écran et une alerte de fatigue. Vera disait déjà la distance, la durée et un conseil d'éco-conduite à l'arrivée (F12, F23), et proposait une pause après 2 h de route (1 h 30 de nuit). Mais un arrêt de 4 minutes (un plein) terminait le trajet et remettait le compte à zéro. Le porteur a demandé de lancer ce lot le 11 déc. à 23 h 20.

## Décision

- `TripReport` (module `feature:assistant`) : distance, durée, vitesse moyenne, carburant (celui du carnet), alertes de vitesse (`SpeedAlertController.takeAlerts`), gestes brusques (`EcoDriving.take`) et note sur 10 (un point de moins par geste brusque, deux par alerte de vitesse). Gardé **en mémoire seulement** (`VeraState.lastTrip`) ; le carnet ne change pas, aucun lieu.
- À l'arrivée d'un trajet d'au moins 3 km, Vera ajoute « Note de conduite : 8 sur 10. » et ouvre `TripReportActivity` pendant une minute, si le réglage « Afficher le bilan à l'arrivée » est actif (par défaut ; réglable sur l'écran du bilan). Contact coupé : pas de bilan.
- Sur l'accueil (tous les thèmes), la ligne de trajet montre le dernier trajet et sa note pendant 30 minutes ; un appui ouvre le bilan. Voix : « bilan du trajet » (`SCREEN bilan-trajet`).
- Pause : un arrêt de moins de 15 minutes n'est plus une vraie pause ; le temps de conduite continue d'un trajet au suivant. La pause rappelle « Vera, la station la plus proche » ; de nuit, une phrase plus ferme.

## Conséquences

- La note est une indication, pas un jugement : elle dépend du GPS et du boîtier OBD.
- Rappels et minuteurs à la voix (aussi dans « Au quotidien ») restent écartés (choix du porteur du 10 déc.).

## Suite (v0.56, 12 déc. 2026)

- Contrôles avant départ (`WeeklyChecks`, `vehicle/ChecksActivity`) : pneus, niveaux (moteur froid) et feux, à cocher le temps de l'écran ; « C'est fait » garde seulement la date (`checksDone`). Dus tous les 7 jours, rappelés à la première salutation du jour (`Greeter`, `checksReminded`), une fois par jour au plus. Barre « Contrôles avant départ » sous les tuiles de Voiture ; voix « les contrôles » (`SCREEN controles`).
- Démarrage guidé : première étape « Déjà utilisé Vera ? » (`WelcomeStep.RESTORE`) vers la sauvegarde sur clé USB ou Google Drive.
