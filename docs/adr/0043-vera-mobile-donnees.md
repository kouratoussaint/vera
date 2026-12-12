# 0043 — Vera Mobile : données copiées sur le téléphone (protocole 3)

- **Statut** : Acceptée (Vera v0.70 ; côté téléphone : discussion Dev Vera Mobile, lot M1)
- **Date** : 2026-12-12
- **Complète** : [0041](0041-vera-mobile-liaison.md), [0042](0042-vera-mobile-association.md)

## Contexte

Le lot M1 de Vera Mobile (« Lecture ») montre sur le téléphone les données de Vera : accueil, suivi, carburant, trajets, moteur et clim. Le Labo a validé les messages `snapshot` et `delta` et les sections `vehicle`, `followup`, `fuel`, `trips`, `engine`, `air`, `settings`. Critère : données identiques des deux côtés après un trajet. Les positions des trajets ne partent que si le conducteur l'autorise sur Vera et sur le téléphone. Vera Mobile 0.3 (protocole 2) est déjà sur le téléphone du porteur.

## Décision

- **Protocole 3**, compatible avec le 2 : Vera accepte un téléphone de protocole 2 à 3 (`SyncProtocol.MIN_VERSION`). Les clés de séance sont dérivées avec la version annoncée par le téléphone. Le format du QR code reste en version 2 (`SyncProtocol.QR_VERSION`). La version commune de la séance est sur `SecureLink.protocol`.
- **Le téléphone demande** (`pull`), Vera répond : pas d'état gardé par téléphone sur Vera. Dans `pull`, le téléphone donne, par section, l'identifiant et l'empreinte de chaque élément qu'il a ; une section absente est demandée entière.
- **Réponse de Vera** (`SyncDiff`) : `snapshot` (section entière, la partie 1 remplace la copie) si le téléphone n'a rien de la section, sinon `delta` (ajoutés ou modifiés, identifiants retirés) seulement si quelque chose a changé ; messages découpés à environ 160 000 caractères de JSON (sous les 256 Ko d'une trame) ; puis `synced` avec l'empreinte de chaque section.
- **Éléments** (`SyncItem`) : identifiant, empreinte (16 caractères hexadécimaux du SHA-256 du JSON), contenu JSON. Identifiants : `vehicle`, `task:<id>`, `paper:<id>`, `checks`, `fill:<id>`, `trip:<id>`, `engine`, `air`, `settings`. Empreinte d'une section : SHA-256 des lignes `id:empreinte` triées. Un élément dont l'empreinte ne correspond pas au contenu est refusé.
- **Contenu** (`SyncData.kt`, typé, partagé) : `VehicleData`, `TaskData` (avec reste, urgence, usure calculés par Vera), `PaperData`, `ChecksData`, `FillData`, `TripData`, `EngineData`, `AirData` (consigne en °C), `SettingsData` (thème, alerte de vitesse, annonces, accueil Synapse). Dates ISO, heures `HH:mm`.
- **Positions** : `TripData.points` (latitude et longitude alternées, en cent-millièmes de degré) seulement si `pull.places` **et** le réglage de Vera « Positions des trajets vers le téléphone » (Réglages › Conduite, `VeraPreferences.phonePlaces`, désactivé par défaut). Retirer l'accord efface les positions de la copie à la liaison suivante (l'empreinte change).
- **Côté téléphone** : `PhoneCopy` (demande, application, vérification, `save`/`load` pour la garder), `DataSync.phone(link, copy, places)` et `SyncRead` (lecture typée).
- **Côté Vera** : `phone/PhoneData` lit le véhicule actif, `PhoneSession` répond aux `pull` (lecture seule, même en roulant) ; journal « Téléphone : synchronisé (N élément(s) envoyé(s)) », sans aucune donnée.

## Conséquences

- Seul ce qui a changé repart : après un trajet, le trajet, le compteur et les mesures du moteur.
- Les mesures du moteur et de la clim sont des dernières valeurs : elles repartent à chaque demande si elles ont bougé.
- Un changement de véhicule actif sur Vera remplace la copie (identifiants et contenus changent).
- Vera Mobile 0.3 se relie toujours à Vera 0.70 (protocole 2, sans données) ; un téléphone au protocole 3 ne se relie pas à Vera 0.69 : mettre Vera à jour d'abord.
- Les changements venus du téléphone (`change`, `ack`) et la sauvegarde (`chunk`) viendront dans les lots suivants.
