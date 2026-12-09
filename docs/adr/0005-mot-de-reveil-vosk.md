# 0005 — Mot de réveil repéré par Vosk

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

Le cahier des charges prévoyait un modèle de mot de réveil dédié (openWakeWord), avec Vosk en secours. Le mot « vera » existe dans le vocabulaire du petit modèle français déjà embarqué pour les commandes. Entraîner et embarquer un second modèle ajoute du poids et un outillage d'entraînement.

## Décision

Le mot de réveil est repéré par Vosk, avec une grammaire réduite à « vera » plus des mots qui sonnent pareil (« verra », « verre », « vers », « vrai », « très ») qui absorbent les faux appels, et une confiance minimale de 0,6 sur le mot reconnu. L'écoute est coupée pendant que Vera parle.

## Conséquences

- Aucun modèle supplémentaire : l'APK ne grossit pas.
- L'écoute continue sollicite le processeur ; à mesurer sur l'autoradio.
- Critère de la v0.4 : au moins 90 % des « Vera » détectés, au plus 1 faux réveil par heure de conduite. S'il n'est pas atteint, on ajuste la confiance et les mots leurres, puis on passe à openWakeWord si besoin.
