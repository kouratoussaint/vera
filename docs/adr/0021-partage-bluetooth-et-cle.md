# 0021 — Partage par Bluetooth, avec la clé USB en secours

- **Statut** : Acceptée
- **Date** : 2026-12-11 (décision prise en v0.30, complétée en v0.40, fiche écrite en v0.41)

## Contexte

Vera produit des fichiers à sortir de la voiture : rapport PDF pour le garagiste, carnet de trajets en CSV, sauvegarde chiffrée, journal de diagnostic, rapport d'essai (v0.40). L'autoradio n'a ni internet ni sélecteur de fichiers fiable ; il a le Bluetooth et des ports USB.

## Décision

- Envoyer par l'appli Bluetooth d'Android (`ACTION_SEND` ciblé, fichier exposé par un FileProvider `…partage` le temps de l'envoi).
- Si le Bluetooth manque ou refuse : copier le fichier sur la clé USB branchée et le dire.
- Recevoir par Bluetooth une mise à jour ou une sauvegarde : le dossier de réception est vérifié chaque minute, une notification propose de l'ouvrir ; la mise à jour reste contrôlée par sa signature.
- Rien ne passe par internet ; aucun fichier envoyé ne contient de position, et le journal ni le rapport d'essai ne contiennent de nom ni de numéro.

## Conséquences

- Le porteur récupère rapports et journaux sur son téléphone sans câble ni compte.
- Le comportement dépend de l'appli Bluetooth du firmware ; la ligne « Partage : … » au journal dit quelle voie a été prise.
