# 0023 — Dialogue à deux tours, confirmations et « annule »

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.42)

## Contexte

Jusqu'à la v0.41, chaque phrase était comprise seule. « Appelle » sans nom donnait un exemple à répéter ; une action à risque (couper le Bluetooth en plein appel) partait sans prévenir ; une phrase mal reconnue ne pouvait pas être défaite à la voix. Le porteur a choisi de ne pas limiter la longueur des réponses : le bouton « Arrête de parler » suffit.

## Décision

- Une réponse peut poser une question (`AssistantReply.question`). `Dialogue` garde la question 20 secondes : la phrase suivante y répond (un nom, un lieu, un niveau, « oui », « non », « le premier »…). Une autre demande est comprise normalement et la question tombe.
- Confirmation avant : couper le Bluetooth, couper le Wi-Fi, volume à 35 ou plus. Pas d'autre action à risque à la voix : rien ne se supprime à la voix.
- Plusieurs contacts pour un nom : Vera en cite trois au plus et demande lequel ; au-delà, le nom complet.
- Deux formulations à égalité (compréhension souple, ADR 0017) : Vera cite les deux et demande laquelle.
- « Annule » défait la dernière action pendant 10 secondes ; ce qui ne se défait pas à la voix (ouvrir une appli, un itinéraire, un envoi) est dit.
- Compréhension mesurée par deux compteurs ; le texte des phrases non comprises n'est gardé que sur option, sur l'autoradio, hors rapports et sauvegardes.
- Interruption à la voix pendant que Vera parle : essai sur option, avec l'annulation d'écho d'Android (`AcousticEchoCanceler`), quatre mots seulement, confiance d'au moins 0,7.

## Conséquences

- Moins de phrases à répéter en entier ; moins d'actions faites par erreur.
- « Oui », « non », « annule », « le premier » entrent dans le vocabulaire ; dits sans question, Vera répond qu'elle n'a rien demandé.
- L'interruption à la voix dépend du micro et de l'annulation d'écho de l'autoradio : elle reste un essai tant qu'elle n'est pas validée sur la route.
