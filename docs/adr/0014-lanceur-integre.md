# 0014 — Lanceur intégré à Vera, sur option

- **Statut** : Acceptée (remplace l'[ADR 0004](0004-mode-lanceur-differe.md))
- **Date** : 2026-12-09

## Contexte

L'ADR 0004 prévoyait un lanceur en déclinaison séparée, après l'application. L'application est faite (v0.12, v0.13) et le Labo a dessiné le lanceur (maquettes LanceurAurore, LanceurCarbone, LanceurHarmattan, LanceurApplis, LanceurReglages). Deux applis séparées auraient chacune leurs données, leur service et leur micro, et se gêneraient sur l'autoradio.

## Décision

- **Une seule appli.** Le lanceur est une activité de Vera (`LauncherActivity`). Son entrée « écran d'accueil » (catégorie HOME) est un `activity-alias` **désactivé par défaut** : tant que le conducteur ne l'active pas (Réglages › Écran d'accueil de l'autoradio), rien ne change pour son lanceur. « Revenir au lanceur d'origine » désactive l'alias et rouvre l'autre lanceur.
- **Mêmes règles que la v0.13** (ADR 0013) : une mise en page par thème (`?attr/veraLauncherLayout`), une seule logique (`HomeScreen` pour la salutation et la vitesse, `LauncherScreen` pour le reste), 1 px de maquette = 1 dp, une donnée absente cache son bloc. Les écrans Applis et Personnaliser, dessinés en Aurore, gardent leur structure dans les deux autres thèmes.
- **Logique sans Android** dans le module `feature:launcher`, testée : sorte d'une appli et raccourcis (`ShortcutResolver`), filtres (`AppCatalog`), réglages (`LauncherConfig`), applis peu utilisées (`UsageBook`), retour à l'accueil (`ReturnHomeTimer`).
- **Raccourcis.** Par défaut, ceux de la maquette du thème ; chaque raccourci trouve son appli par le rôle déclaré à Android (lecteur de musique, cartes, numéroteur, paramètres), puis par le nom (« Radio », « Recopie »…). Sans appli trouvée, il propose d'en choisir une. Le huitième ouvre toujours toutes les applis.
- **Bloc média.** Android ne donne les sessions média qu'à un service d'écoute des notifications, accordé par le conducteur. Vera lit la musique en cours (source, titre, artiste, pochette, avancement) et n'enregistre rien. Sans cet accès, le bloc invite à l'accorder. **v0.21** : pour un lecteur sans session média (lecteur audio de l'autoradio), Vera lit seulement le titre et le texte de la notification des applis de musique ou de radio, sait par Android si du son joue, et pilote le lecteur par les touches média ; aucune autre notification n'est lue.
- **Retour à l'accueil** (option) : à l'arrêt depuis 30 s (vitesse connue sous 5 km/h), si une autre appli est devant ; une seule fois par arrêt.
- **Applis peu utilisées** (option) : Vera compte les ouvertures faites depuis le lanceur, sur l'autoradio seulement ; masquées après une semaine d'apprentissage si elles n'ont pas servi depuis 30 jours. Raccourcis et Vera jamais masqués.
- **Musique gardée au retour sur l'accueil** (option, active par défaut, v0.15.1) : certains lecteurs ou autoradios arrêtent la musique quand l'accueil de Vera passe devant. Si elle jouait et s'arrête dans les 2,5 s avant ou les 5 s après, sans action du conducteur ni parole de Vera, `MusicKeeper` la relance une fois par la session média (`KeepMusicPlaying`, testé). Le journal note le lecteur et les délais.
- La liste des applis installées (noms et paquets) figure dans le journal de diagnostic, pour régler les raccourcis selon l'autoradio.

## Conséquences

- Nouvelles autorisations : aucune permission dangereuse ; un service d'écoute des notifications que le conducteur active lui-même ; des `<queries>` pour voir les applis qu'on peut ouvrir.
- Le démarrage de Vera devient infaillible une fois le lanceur choisi : Android ouvre l'écran d'accueil au démarrage.
- À valider sur l'autoradio : choix du lanceur (« Toujours »), retour au lanceur d'origine, applis propres à l'autoradio (radio, recopie, caméra de recul) et bloc média avec la radio du constructeur.
