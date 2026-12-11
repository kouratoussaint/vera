# 0022 — Répertoire du téléphone en mémoire seulement

- **Statut** : Acceptée
- **Date** : 2026-12-11 (décision prise en v0.34, fiche écrite en v0.41)

## Contexte

Pour « appelle Moussa » et l'annonce des appels entrants, Vera a besoin des noms et numéros du téléphone relié. Ce sont des données personnelles du conducteur et de ses contacts.

## Décision

- Le répertoire vient du module Bluetooth de l'autoradio (ADR 0019), fiche par fiche, et reste en mémoire : jamais écrit sur le disque, jamais sauvegardé, jamais envoyé.
- Il est effacé dès que le téléphone se déconnecte.
- Le journal ne dit que le nombre de contacts reçus et si l'appelant était connu, jamais un nom ni un numéro.
- Les noms entrent dans la grammaire de la reconnaissance vocale (« appelle <nom> ») le temps de la connexion.
- v0.41 : au plus 5 000 fiches, chaque texte coupé à 200 caractères.

## Conséquences

- Après un redémarrage de Vera, le répertoire est redemandé au téléphone (quelques secondes).
- Sans téléphone relié, « appelle <nom> » répond que le répertoire est vide.
