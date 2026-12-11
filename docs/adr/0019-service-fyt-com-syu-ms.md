# 0019 — Parler au service système des autoradios FYT (`com.syu.ms`)

- **Statut** : Acceptée
- **Date** : 2026-12-11 (décision prise en v0.33, fiche écrite en v0.41)

## Contexte

Sur les autoradios FYT / SYU (dont celui du porteur, carte sp7731e), Android ne tient ni la radio, ni le téléphone Bluetooth, ni le volume général : c'est le service système `com.syu.ms` qui s'en charge. Il n'a pas d'API publique. Les lanceurs libres faits pour ces autoradios (CarLauncherFYT, TheCarLauncher, Display-Media-Titles) lui parlent par ses transactions de liaison `com.syu.ipc`.

## Décision

- Se lier à `com.syu.ms/app.ToolkitService` et parler en transactions brutes (`IRemoteToolkit` → `IRemoteModule.cmd` / `register` → `IModuleCallback.update`), sans copier aucune classe du firmware.
- Vérifier le descripteur du service avant tout envoi ; sans service SYU, une ligne au journal et rien d'autre. Chaque commande a un repli (volume d'Android, clavier du téléphone, touches média) ou une phrase « je n'arrive pas à joindre l'autoradio ».
- Codes du firmware rangés dans l'objet `Syu` ; modules 0 principal, 1 radio, 2 Bluetooth, 4 son.
- v0.41 : toutes les fonctions passent par l'interface `Autoradio`, dont `SyuToolkit` est la version FYT et qu'une version simulée remplace dans les tests. Les messages du service sont bornés (200 caractères par texte, 8 textes, 16 entiers) et un module qui en envoie plus de 100 par seconde est ignoré le temps d'une seconde (1 000 par seconde pour le répertoire).

## Conséquences

- Son, radio, source, appels, répertoire, annonce des appels et bloc musique marchent sur les autoradios FYT, et seulement sur eux.
- Le protocole n'est pas documenté : une autre version du firmware peut changer un code. Le journal (« Autoradio : … ») et le rapport d'essai servent à le voir.
- Aucune donnée venue du service n'est écrite ni journalisée (voir ADR 0022).
