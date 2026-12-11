# 0020 — Alerte de vitesse en boucle

- **Statut** : Acceptée
- **Date** : 2026-12-11 (décision prise en v0.38 à la demande du porteur, fiche écrite en v0.41)

## Contexte

Jusqu'à la v0.37, un dépassement donnait une phrase puis un rappel toutes les 30 s. Le porteur, sur la route, voulait un signal qu'on ne peut pas ignorer tant qu'on roule trop vite, sans qu'il sonne indéfiniment.

## Décision

- Au dépassement (après le délai de 3 s), Vera dit la phrase d'alerte, puis le signal sonne en boucle.
- La boucle s'arrête seulement quand la vitesse repasse sous le seuil, ou au bout de la durée du profil : 45 s en ville, 1 min sur route, 1 min 30 sur autoroute, 1 min pour un autre profil.
- Ensuite le rappel (signal et phrase) reprend à l'intervalle réglé, de 5 à 180 s, réglable de 5 en 5 et de 1 en 1.
- La boucle a sa propre file de messages et sonne même quand les sons de Vera sont coupés ; « tais-toi » et le bouton « Arrête de parler » (v0.39) ne la coupent pas.

## Conséquences

- L'alerte est difficile à ignorer mais bornée dans le temps.
- Le signal peut couvrir une phrase de Vera ; c'est voulu, la sécurité passe d'abord.
- Logique testée sans Android dans `SpeedAlertMonitor` (`feature:speed`).
