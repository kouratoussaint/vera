# 0044 — Vera Mobile : changements venus du téléphone (protocole 4)

- **Statut** : Acceptée (Vera v0.71 ; côté téléphone : discussion Dev Vera Mobile, lot M2)
- **Date** : 2026-12-12
- **Complète** : [0043](0043-vera-mobile-donnees.md)

## Contexte

Le lot M2 de Vera Mobile permet de saisir sur le téléphone un plein, un entretien fait, une échéance, les contrôles, les papiers et certains réglages. Règles validées au Labo : Vera fait foi (conflit → refus `conflict`), un même identifiant n'est jamais appliqué deux fois, les changements ne sont appliqués qu'à l'arrêt (sous 10 km/h). Critère : un plein reçu en roulant n'est appliqué qu'à l'arrêt, une seule fois.

## Décision

- **Protocole 4** (`SyncProtocol.VERSION = 4`), toujours compatible avec les protocoles 2 et 3 (`MIN_VERSION = 2`) ; les changements demandent une séance au protocole 4 (`ChangeSync.VERSION_CHANGES`).
- **Messages** : `change` (téléphone → Vera : `id` UUID, `kind`, `payload`, `createdAt`, `basis`) et `ack` (Vera → téléphone : `ids`, état `QUEUED`/`APPLIED`/`REJECTED`, `reason`, `at`). Le téléphone renvoie le même `change` (même `id`) tant que l'état n'est pas définitif ; Vera répond toujours l'état enregistré.
- **Types** (`ChangeData.kt`) : `FUEL_ENTRY`, `MAINTENANCE_DONE`, `SCHEDULE` (un intervalle absent garde celui de Vera), `CHECK_DONE`, `PAPER` (sans date : échéance effacée), `SETTING`.
- **Liste blanche** (`SettingKeys`) : thème, alerte de vitesse (marche, profil actif, tolérance, délai, rappel, seuil d'un profil), annonces (`appels`, `clim`, `bilan`, `controles`, `pause`), prénom du conducteur actif, nom du véhicule actif, disposition de l'accueil Synapse. Toute autre clé est refusée (`interdit`) : jamais internet, la sauvegarde, les boîtiers OBD et CAN, les essais, les téléphones associés.
- **Vérification à la réception** (`ChangeCheck`) : type connu, contenu lisible, valeurs possibles (dates pas après demain, litres ≤ 300, kilométrage ≤ 2 000 000…) → sinon `REJECTED` (`invalide`, `inconnu`, `interdit`).
- **Conflit** : `basis` est l'empreinte de ce que le téléphone a vu (`ChangeCheck.basisOf`) : pour un entretien, la dernière fois et les intervalles (pas le reste en km, qui bouge en roulant) ; pour un papier, l'échéance ; pour les contrôles, la dernière fois et les points ; pour les réglages, tout. Si l'élément a changé sur Vera au moment d'appliquer → `REJECTED` `conflict`. Un plein identique (jour, compteur, litres) déjà noté → `conflict`.
- **Registre** (`ChangeBook`, pur, testé) : un identifiant n'est enregistré qu'une fois ; en attente jamais oubliés ; 200 derniers gardés. Côté Vera : `phone/PhoneChanges` (fichier `vera_telephone_changements`, hors sauvegardes), application immédiate si la voiture est à l'arrêt, sinon à l'arrêt suivant (suivi de la vitesse démarré avec l'écoute), dans l'ordre où le téléphone les a faits ; `ChangeApply`, `ChangeSettings` (bornes de Vera). Journal : type et motif seulement.
- **Écran** : « Reçu des téléphones » montre les trois derniers, avec « appliqué HH:mm », « attend l'arrêt » ou « refusé ».

## Conséquences

- Un changement saisi hors de portée part à la liaison suivante ; s'il arrive en roulant, il attend l'arrêt.
- Les données copiées (protocole 3) reflètent le changement à la demande suivante.
- Vera Mobile 0.3 et 0.4 (protocoles 2 et 3) se relient toujours ; un téléphone au protocole 4 ne se relie pas à Vera 0.70 : mettre Vera à jour d'abord.
- La sauvegarde en `chunk` reste à faire.
