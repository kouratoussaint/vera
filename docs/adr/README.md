# Décisions d'architecture

Chaque décision importante tient sur une fiche : contexte, décision, conséquences. Une décision remplacée n'est pas effacée : sa fiche passe au statut « Remplacée par … ».

| N° | Décision | Statut |
| --- | --- | --- |
| [0001](0001-tout-hors-ligne.md) | Tout fonctionne hors ligne | Acceptée |
| [0002](0002-kotlin-vues-classiques.md) | Kotlin et vues Android classiques | Acceptée |
| [0003](0003-vosk-et-intentions.md) | Vosk et moteur d'intentions maison | Acceptée |
| [0004](0004-mode-lanceur-differe.md) | Mode lanceur en déclinaison séparée | Remplacée par 0014 |
| [0005](0005-mot-de-reveil-vosk.md) | Mot de réveil repéré par Vosk | Acceptée |
| [0006](0006-stockage-room.md) | Stockage local avec Room | Acceptée |
| [0007](0007-obd-elm327.md) | Lecture du moteur par un boîtier ELM327 Bluetooth | Acceptée |
| [0008](0008-themes.md) | Trois thèmes au choix, portés par des attributs de thème | Acceptée |
| [0009](0009-diagnostic-et-mise-a-jour-usb.md) | Journal de diagnostic et mise à jour par clé USB | Acceptée |
| [0010](0010-obd-wifi.md) | Boîtier OBD-II en Wi-Fi | Acceptée |
| [0011](0011-vehicule-jour-nuit.md) | Fiche du véhicule, mode conduite et thèmes de jour | Acceptée |
| [0012](0012-garage-et-sauvegarde.md) | Plusieurs véhicules, rapport garagiste et sauvegarde chiffrée | Acceptée |
| [0013](0013-maquettes-du-labo.md) | Reproduire les maquettes du Labo Vera | Acceptée |
| [0014](0014-lanceur-integre.md) | Lanceur intégré à Vera, sur option | Acceptée |
| [0015](0015-sons-et-animations.md) | Sons et animations de Vera | Acceptée |
| [0016](0016-direction-artistique-sans-maquette.md) | Direction artistique des écrans sans maquette | Acceptée |
| [0017](0017-comprehension-souple.md) | Compréhension souple des commandes | Acceptée |
| [0018](0018-plein-soleil.md) | Thèmes de jour lisibles en plein soleil (P1) | Acceptée |
| [0019](0019-service-fyt-com-syu-ms.md) | Parler au service système des autoradios FYT (`com.syu.ms`) | Acceptée |
| [0020](0020-alerte-de-vitesse-en-boucle.md) | Alerte de vitesse en boucle | Acceptée |
| [0021](0021-partage-bluetooth-et-cle.md) | Partage par Bluetooth, avec la clé USB en secours | Acceptée |
| [0022](0022-repertoire-en-memoire.md) | Répertoire du téléphone en mémoire seulement | Acceptée |
| [0023](0023-dialogue-et-confirmations.md) | Dialogue à deux tours, confirmations et « annule » | Acceptée |
| [0024](0024-navigation-unique.md) | Navigation unique | Acceptée |
| [0025](0025-suppression-rattrapable.md) | Suppression rattrapable plutôt que confirmée | Acceptée |
| [0026](0026-premier-demarrage-et-donnees.md) | Premier démarrage guidé, autorisations au plus juste, données visibles | Acceptée |
| [0027](0027-internet-en-option.md) | Internet en option, coupé par défaut ; mises à jour par GitHub | Acceptée |
| [0028](0028-sauvegarde-google-drive.md) | Sauvegarde sur Google Drive par le flux des appareils à saisie limitée | Acceptée |
| [0029](0029-boitier-can-lecture-seule.md) | Boîtier CAN en lecture seule | Acceptée |
| [0030](0030-bloc-voiture-vivant.md) | Bloc Voiture vivant sur l'accueil du lanceur | Acceptée |
| [0031](0031-theme-lagon.md) | Thème Lagon | Acceptée |
| [0032](0032-quatre-themes.md) | Thèmes Néon, Cadran, Horizon et Course | Acceptée |
| [0033](0033-clim-dite-par-vera.md) | Clim dite par Vera | Acceptée |
| [0034](0034-bilan-de-trajet-et-pause.md) | Bilan de fin de trajet et pause après 2 h | Acceptée |
| [0035](0035-theme-synapse-accueil-libre.md) | Thème Synapse et accueil libre | Acceptée |
| [0036](0036-reglages-ranges.md) | Réglages rangés en neuf tuiles | Acceptée |
| [0037](0037-barre-du-bas-et-voiture.md) | Moteur dans la barre du bas, santé et clim dans Voiture | Acceptée |
| [0038](0038-sauvegarde-et-trajets.md) | Sauvegarde qui se rappelle, note au carnet, problèmes aux contrôles | Acceptée |
| [0039](0039-que-dire-a-vera.md) | Que dire à Vera, suggestions selon le moment, Synapse à la voix | Acceptée |
| [0040](0040-positions-des-trajets.md) | Positions des trajets, au choix du conducteur | Acceptée |
| [0041](0041-vera-mobile-liaison.md) | Vera Mobile : liaison Bluetooth directe et chiffrée (lot M0) | Acceptée |
| [0042](0042-vera-mobile-association.md) | Vera Mobile : association d'après la maquette 11 (protocole 2) | Acceptée |
| [0043](0043-vera-mobile-donnees.md) | Vera Mobile : données copiées sur le téléphone (protocole 3) | Acceptée |
| [0044](0044-vera-mobile-changements.md) | Vera Mobile : changements venus du téléphone (protocole 4) | Acceptée |
| [0045](0045-vera-mobile-sauvegarde.md) | Vera Mobile : sauvegarde chiffrée copiée sur le téléphone (protocole 5) | Acceptée |
| [0046](0046-copie-telephone-dans-la-sauvegarde.md) | Copie pour le téléphone dans chaque sauvegarde (lot M4 de Vera Mobile) | Acceptée |
| [0047](0047-carnet-detail-et-maps.md) | Carnet de trajets : détail à gauche, jours repliables, Voir sur Maps, plus de pro ni perso | Acceptée |
| [0048](0048-vera-mobile-oublier.md) | Le téléphone qui oublie Vera retire son association (protocole 6) | Acceptée |

Nouvelle fiche : copier [0000-modele.md](0000-modele.md) avec le numéro suivant.
