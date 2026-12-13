# 0046 — Copie pour le téléphone dans chaque sauvegarde (lot M4 de Vera Mobile)

- **Statut** : Acceptée (Vera v0.75 ; côté téléphone : discussion Dev Vera Mobile, lot M4, Vera Mobile 0.7 et plus)
- **Date** : 2026-12-13
- **Complète** : [0045](0045-vera-mobile-sauvegarde.md), [0043](0043-vera-mobile-donnees.md), [0028](0028-sauvegarde-google-drive.md)

## Contexte

Demande 1 de « Dev Vera Mobile » (document commun du protocole), lancée par le porteur le 13 déc. : voir les données de Vera loin de la voiture, depuis la sauvegarde que Vera met sur Google Drive. Le téléphone ne doit pas lire les tables de Vera, qui changent avec ses versions : il lui faut les données du protocole 3, au même format.

## Décision

- **Entrée `vera-mobile/copie.json`** (`BackupFormat.PHONE_COPY`) dans chaque sauvegarde : clé USB ou carte, fichier choisi, Google Drive, et celle copiée sur le téléphone. Contenu : `PhoneCopy.full(VeraData, readAt)` (`core:sync`), c'est-à-dire le texte de `PhoneCopy.save()` d'une copie complète, construite depuis `VeraData.sections(places = false)` du véhicule actif. **Jamais de positions** : une sauvegarde peut vivre longtemps sur Drive.
- **Relecture** : `BackupFormat.isSafeName` accepte ce seul nom en plus de `databases/` et `shared_prefs/` ; **la restauration de Vera l'ignore** (`BackupFormat.restorable`, `BackupRestore.stage`, nombre de fichiers affiché).
- Si la copie ne se construit pas, la sauvegarde part sans elle (ligne au journal).
- **Google** : le téléphone peut utiliser le même identifiant OAuth que Vera (client « TV et appareils à saisie limitée », secrets `VERA_GOOGLE_CLIENT_ID` / `VERA_GOOGLE_CLIENT_SECRET`) ; avec `drive.file`, l'accès est lié au projet Google « Vera », donc Vera Mobile voit les sauvegardes que Vera a créées.
- **Confidentialité** : page mise à jour (copie sans positions dans la sauvegarde ; Vera Mobile et Google Drive, facultatif, déchiffrement sur le téléphone seulement).

## Conséquences

- Une sauvegarde faite par Vera 0.75 ou plus n'est pas relue par une Vera plus ancienne (nom inconnu, « contenu refusé ») : restaurer avec une Vera à jour.
- La sauvegarde grossit de la taille de la copie (quelques dizaines à centaines de Ko).
