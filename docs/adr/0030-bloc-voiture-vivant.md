# 0030 — Bloc Voiture vivant sur l'accueil du lanceur

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.49)

## Contexte

Depuis la v0.43, le lanceur est le seul accueil. Il a fait de la place pour la musique et les raccourcis, et l'accueil de l'appli a perdu des informations vues d'un coup d'œil : codes défaut, échéance administrative, carburant et autonomie (hors Carbone), trajet en cours, choix du profil de vitesse (rapport « ce que l'accueil unique a fait perdre », 11 décembre 2026).

## Décision

- Un **bloc Voiture vivant** dans les trois thèmes : 3 lignes choisies par `CarBoard` dans cet ordre — alerte moteur (code défaut, ≥ 105 °C, < 12 V moteur tournant), échéance à 30 jours ou moins, carburant, entretien, moteur sans souci. Une information sans donnée laisse sa place.
- Un **bandeau voiture** en haut, seulement en cas d'alerte moteur ou d'échéance à 7 jours ou moins ; un appui ouvre Moteur ou Suivi. Les phrases dites restent celles qui existent déjà (codes, surchauffe et batterie par le suivi OBD, échéances par le rappel du jour) : le bandeau n'ajoute pas de voix.
- **Trajet en cours** et **profils Ville, Route, Autoroute** (un appui) dans chaque thème.
- Aurore : lecteur à gauche, Vera au centre (validé par le porteur sur captures).
- Hub Voiture : Suivi, Carburant et Moteur affichent leur valeur du moment.

## Conséquences

- Aucune donnée nouvelle n'est collectée : tout vient des calculs de l'accueil.
- Les anciennes mises en page `home_*.xml` restent pour les captures `accueil_*` ; à retirer dans un lot de nettoyage.
