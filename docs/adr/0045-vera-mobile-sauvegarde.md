# 0045 — Vera Mobile : sauvegarde chiffrée copiée sur le téléphone (protocole 5)

- **Statut** : Acceptée (Vera v0.72 ; côté téléphone : discussion Dev Vera Mobile, lot M3)
- **Date** : 2026-12-12
- **Complète** : [0044](0044-vera-mobile-changements.md), [0028](0028-sauvegarde-google-drive.md)

## Contexte

Le lot M3 de Vera Mobile garde une copie de la sauvegarde de Vera. Règle validée au Labo : la sauvegarde part **déjà chiffrée** (en morceaux `chunk`), Vera ne l'ouvre jamais pour le téléphone. Critère : sauvegarde restaurable depuis la copie du téléphone.

## Décision

- **Protocole 5** (`SyncProtocol.VERSION = 5`, toujours `MIN_VERSION = 2`) ; la sauvegarde demande une séance au protocole 5 (`BackupSync.VERSION_BACKUP`).
- **Vers le téléphone** : `backupPull(known, from, partial)` → `backupInfo` (disponible ou non avec le motif `mot-de-passe`, nom, taille, SHA-256, heure, taille des morceaux, nombre, `upToDate` si le téléphone l'a déjà), puis les `chunk(sha256, index, data)` en Base64, de 128 Kio chacun (une trame reste sous 256 Kio). Reprise : le téléphone redemande à partir du morceau suivant avec l'empreinte de la sauvegarde en cours ; si Vera en a fait une autre entre-temps, l'envoi repart du début.
- **La sauvegarde envoyée** est celle de l'écran Sauvegarde (`Backups.bytes`, chiffrée par le mot de passe du conducteur, AES-256-GCM, PBKDF2). Vera la prépare au premier envoi et garde la même 20 heures (fichier du cache), pour que la reprise et `upToDate` marchent. Sans mot de passe choisi, rien ne part.
- **Retour vers Vera** : `backupPush(name, size, sha256)` → `backupStored(ok)` (« envoie »), puis les morceaux, puis `backupStored(ok, reason, received)`. Vera vérifie la taille (64 Mio au plus), l'empreinte et l'en-tête d'une sauvegarde de Vera (`BackupFormat.looksLike`), la garde dans ses fichiers (trois au plus) et affiche une notification qui ouvre l'écran Sauvegarde avec ce fichier : la restauration demande le mot de passe, comme pour une clé USB ou Google Drive.
- **Outils** (`core:sync`, testés) : `BackupBlob`, `BackupTransfer` (côté Vera), `BackupSync.download` / `upload` (côté téléphone, avec `BackupDownload.Partial` pour reprendre), `BackupReceiver` (côté Vera), `LinkHandlers` (toutes les réponses de Vera sur une liaison).
- **Journal** : « sauvegarde chiffrée envoyée », « sauvegarde reçue », jamais de contenu.

## Conséquences

- Le téléphone ne peut pas lire la sauvegarde : seule Vera la déchiffre, avec le mot de passe.
- Les messages par liaison passent à 1 500 au plus (512 morceaux pour 64 Mio).
- Vera Mobile 0.4 (protocole 3) se relie toujours ; un téléphone au protocole 5 ne se relie pas à Vera 0.71 : mettre Vera à jour d'abord.
