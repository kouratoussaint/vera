# 0028 — Sauvegarde sur Google Drive par le flux des appareils à saisie limitée

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.47)

## Contexte

Le porteur veut une sauvegarde en ligne et a choisi Google Drive (11 déc. 2026). L'autoradio n'a ni clavier pratique ni, souvent, les services Google ; internet y est coupé par défaut (ADR 0027).

## Décision

- Liaison par le flux OAuth 2.0 « TV et appareils à entrée limitée » : Vera affiche un code, le conducteur le tape sur son téléphone (google.com/device). Rien à saisir sur l'autoradio, ce qui respecte aussi la règle « pas de clavier en roulant ».
- Portée `drive.file` seulement : Vera ne voit et ne modifie que les fichiers qu'elle a créés.
- Le fichier envoyé est la sauvegarde existante (F30), déjà chiffrée par une clé dérivée du mot de passe du conducteur : Google ne voit qu'un fichier illisible. Une par jour au plus, 7 gardées sur Drive comme sur la clé.
- Jeton de renouvellement chiffré par une clé du coffre d'Android (`KeystoreWrap`), dans `vera_drive` exclu des sauvegardes ; jeton d'accès en mémoire seulement ; aucun jeton au journal ; les en-têtes ne suivent pas une redirection.
- « Délier » révoque le jeton chez Google puis l'efface.
- L'identifiant OAuth (ID et « secret », non confidentiel pour ce type de client) vient des secrets de la CI ; il n'est pas dans le dépôt. Sans lui, la fonction est simplement indisponible.
- L'application Google Cloud doit être publiée (« En production ») : en mode test, Google fait expirer les jetons au bout de 7 jours.

## Conséquences

- Une restauration sur un autre autoradio demande le même compte Google et le mot de passe de sauvegarde.
- Le porteur doit créer l'identifiant (marche à suivre : `docs/google-drive.md`).
