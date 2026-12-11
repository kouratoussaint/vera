# 0024 — Navigation unique

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.43)

## Contexte

Jusqu'à la v0.42, Vera avait deux accueils : l'accueil des maquettes (grand compteur) et le lanceur (ADR 0014), et deux barres du bas différentes (sept entrées sur les écrans, cinq dans le lanceur). Le conducteur ne savait pas toujours où il était ; en roulant, seul l'accueil passait en mode conduite.

## Décision

- Un seul accueil : le lanceur, avec le compteur en bloc. `MainActivity` n'est plus qu'une entrée (icône, notification) qui l'ouvre. Retour ne quitte l'accueil que si Vera n'est pas l'écran d'accueil de l'autoradio.
- Une seule barre de cinq entrées, partout : Accueil, Vera, Voiture, Applis, Réglages. Chaque thème garde son dessin.
- Voiture regroupe en huit tuiles ce qui concerne le véhicule ; Réglages tient en six tuiles, le reste dans « Avancé ».
- Mode conduite (F27) par-dessus tous les écrans au-dessus de 10 km/h, sauf l'écoute (on parle à Vera en roulant).
- Textes de 16 points au moins ; transitions en fondu de 180 ms.
- Les mises en page de l'ancien accueil (`home_*.xml`) restent dans le code pour cette version, le temps de valider le nouvel accueil sur la route ; elles seront retirées ensuite.

## Conséquences

- Deux touchers au plus pour atteindre n'importe quel écran.
- Musique et navigation restent sur l'accueil (bloc média, bloc navigation, raccourcis), plus dans la barre.
- L'ancien accueil n'a plus de capture de référence.
