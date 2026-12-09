# 0009 — Journal de diagnostic et mise à jour par clé USB

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

Vera tourne dans une voiture, hors ligne, sur un autoradio qui n'a souvent ni boutique d'applis ni connexion. Pour corriger un problème, il faut savoir ce qui s'est passé (F32) ; pour livrer la correction, il faut pouvoir installer une nouvelle version sans ordinateur branché ni internet (F33).

## Décision

**Journal (F32)**

- Fichier texte `diagnostic.log` dans l'espace privé de l'appli, 1 000 lignes gardées (le fichier est réécrit à 1 200).
- On note les changements d'état, pas chaque mesure : voix, canal audio, écoute (texte entendu, limité aux mots de la grammaire), mot de réveil, GPS, première alerte de vitesse, liaison et codes OBD, rappels dits, mises à jour, plantages avec leur pile d'appels.
- Jamais de position, de son enregistré, de prénom ni d'identifiant de la voiture. Le rapport exporté repasse par un filtre qui masque positions, adresses Bluetooth, VIN, prénom et nom du boîtier.
- Export par la fenêtre « Enregistrer sous » d'Android (clé USB, carte SD), à défaut dans le dossier de Vera ; partage si une appli le permet.

**Mise à jour (F33)**

- Le conducteur choisit l'APK sur la clé ; jusqu'à Android 9, une notification le signale aussi quand une clé contenant `vera…apk` est branchée.
- Avant d'installer, Vera vérifie que c'est bien Vera (même nom de paquet), signée par la même clé (empreintes SHA-256 des certificats) et plus récente. Android ferait le même contrôle de signature ; le faire avant permet d'expliquer le refus en français.
- Installation par `PackageInstaller` ; Android demande la confirmation du conducteur, et l'autorisation d'installer des applis la première fois.

## Conséquences

- Le journal occupe au plus quelques centaines de kilo-octets.
- La clé de publication devient précieuse : la perdre empêche toute mise à jour (voir `docs/publication.md`).
- L'APK de débogage et l'APK publié ne se mettent pas à jour l'un l'autre.
