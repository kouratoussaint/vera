# 0029 — Boîtier CAN en lecture seule

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.48)

## Contexte

Le porteur voulait que Vera règle la clim et la ventilation. Sa Toyota Corolla LE 2014 a une clim **à molettes** : l'autoradio l'affiche (le boîtier CAN la décode) mais ne peut pas la commander. Sur les autoradios FYT, le boîtier CAN est le module 7 du service `com.syu.ms` ; ses codes de mise à jour (`FinalCanbus` : `U_AIR_POWER` 10, `U_AIR_AC` 11, `U_AIR_CYCLE` 12, `U_AIR_WIND_LEVEL_LEFT` 21, `U_AIR_TEMP_LEFT` 27, type de boîtier `U_CANBUS_ID` 1000…) sont génériques, mais chaque marque de boîtier peut placer les valeurs ailleurs et les coder différemment (demi-degrés, dixièmes, LO = −2, HI = −3).

## Décision

- Vera s'abonne au module 7 (codes 0 à 199 et 1000) et **n'y envoie aucune commande** ; un test le vérifie.
- Valeurs et changements gardés en mémoire seulement (`CarCan`), 300 changements au plus ; rien d'écrit sur l'autoradio ; au journal, seulement l'arrivée des premières valeurs et le type de boîtier.
- Lecture de la clim par les codes génériques (`core:support/CanAir`), affichée « à confirmer » ; elle ne sera dite à la voix qu'une fois les codes confirmés par un relevé fait sur la voiture (écran « Boîtier CAN » : tourner chaque molette, puis envoyer le relevé).
- Limite de rythme du module CAN portée à 1 000 messages par seconde : à l'abonnement, le boîtier envoie ~200 valeurs d'un coup.

## Conséquences

- Aucune action sur la voiture n'est possible par Vera ; seule une lecture.
- Une voiture avec clim automatique réglable depuis l'écran pourrait un jour être commandée (`C_AIR_*`), mais ce n'est pas le cas de la voiture du porteur ; non prévu.
