# 0033 — Clim dite par Vera

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.52)

## Contexte

La Corolla LE 2014 du porteur a une clim manuelle, réglée aux molettes : Vera ne peut pas la commander, seulement la lire (ADR 0029). Le porteur a envoyé le relevé de l'écran « Boîtier CAN » le 11 déc. 2026 (Vera 0.51.1, boîtier de type 2490480, code 1000), en tournant les molettes une à une.

Le relevé confirme les codes génériques des autoradios FYT : marche (10), AC (11), dégivrage de la lunette arrière (16), ventilation (21, de 0 à 4), désembuage du pare-brise (65). Il montre aussi les sorties d'air : pare-brise (18), visage (19), pieds (20), et un code de synthèse (77 : 0 désembuage, 1 pieds, 2 visage, 3 visage et pieds, 5 pieds et pare-brise). La molette de température donne 760 à 780 au code 27, une échelle qui ne correspond ni aux demi-degrés ni aux dixièmes de degré attendus. Le recyclage (12) n'a pas bougé dans la partie gardée du relevé. Deux codes (105 et 134) comptent en boucle toutes les 5 secondes et ont rempli la liste des 300 derniers changements : le début du relevé (dont la molette de température tournée en entier) est perdu.

## Décision

- Intention `OBD` avec l'argument `clim` : « état de la clim », « comment est la clim », « la clim est allumée », « où va l'air », « à combien est la ventilation », « le dégivrage est allumé »… Vera répond par `CanAir.sentence` : « Clim allumée, ventilation 2, air vers le visage et les pieds. » Sans valeurs du boîtier, elle le dit (contact mis ?). « Boîtier CAN » ouvre toujours l'écran du relevé.
- `AirState.outlets` (visage, pieds, pare-brise) tirés des codes 18, 19 et 20 ; rien n'est dit des sorties pendant le désembuage, qui se dit à part.
- La température n'est pas dite tant que l'échelle de la molette n'est pas connue (pas de chiffre faux). Elle reste dans le relevé.
- Compteurs : un code qui fait trois tours (de 1 en 1 puis retour à zéro) est tenu pour un compteur (`CanCounters`) ; ses changements ne sont plus notés et sa valeur est marquée « compteur, ignoré » dans le relevé.
- Toujours aucune commande envoyée au boîtier CAN.

## Conséquences

- Un nouveau relevé, molette de température tournée du plus froid au plus chaud puis bouton de recyclage, permettra de dire la température (en position, ou en degrés si l'échelle le permet) et le recyclage.
- Une annonce spontanée des changements de la clim n'est pas faite : à proposer en option si le porteur la veut.

## Suite (v0.53, 11 déc. 2026)

Le porteur indique que la consigne est en Fahrenheit : 760 = 76 °F, 780 = 78 °F. Le code 27 entre 600 et 900 est donc lu en dixièmes de degré Fahrenheit (`AirTemp.Fahrenheit`) et dit « 76 Fahrenheit, soit 24 degrés » (Celsius arrondi au degré). Les autres échelles (demi-degrés, dixièmes de degré Celsius, LO et HI) restent lues comme avant. Le recyclage attend toujours un relevé.

## Suite (v0.54, 11 déc. 2026)

- À la demande du porteur, la température est dite en degrés Celsius seulement (« 24 degrés ») ; la lecture du code 27 en dixièmes de °F ne change pas.
- Annonce des changements (`AirChanges`, `device/AirAnnouncer`) : réglage « Annoncer les changements de la clim » dans Son, désactivé par défaut ; à la voix « annonce la clim » / « n'annonce plus la clim » (`SETTING` `clim-on` / `clim-off`, annulable). Vera attend 2,5 s sans changement d'un code de clim (`CanAir.AIR_CODES`, les compteurs du boîtier ne comptent pas), puis dit seulement ce qui a changé depuis sa dernière annonce ; le premier état après le démarrage n'est pas annoncé.
- Le recyclage n'est pas fait, à la demande du porteur.
