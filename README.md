<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/svg/vera-logo-horizontal-fond-sombre.svg">
    <img alt="Vera" src="docs/brand/svg/vera-logo-horizontal-fond-clair.svg" width="320">
  </picture>
</p>

<p align="center"><strong>Assistante vocale hors ligne pour autoradio Android</strong></p>

<p align="center">
  <a href="https://github.com/kouratoussaint/vera/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/kouratoussaint/vera/actions/workflows/ci.yml/badge.svg"></a>
  <a href="LICENSE"><img alt="Licence Apache 2.0" src="https://img.shields.io/badge/licence-Apache--2.0-22D3EE"></a>
</p>

Vera démarre avec la voiture, salue le conducteur selon le moment de la journée, surveille la vitesse et répond à la voix. Tout fonctionne **sans internet**, en français, sur les autoradios Android d'entrée de gamme (Android 8.0 et plus, 2 Go de RAM).

> **Statut : v0.8, Thèmes.** Vera démarre avec l'appareil, salue le conducteur, l'alerte quand il dépasse la vitesse du profil choisi, rappelle les entretiens et les échéances, calcule la consommation, lit les codes défaut et la température du moteur par un boîtier ELM327, propose des pauses, et répond à la voix, au bouton ou au mot de réveil « Vera » ou « Véra » : heure, date, vitesse, kilométrage, prochain entretien, consommation, dépenses, codes défaut, température du moteur, batterie, changement de profil, aide. Trois thèmes au choix : Aurore (par défaut), Carbone et Harmattan.

## Feuille de route

| Version | Contenu |
| --- | --- |
| v0.0 Cadrage | Dépôt, intégration continue, normes de qualité |
| v0.1 Accueil | Démarrage automatique, salutation selon l'heure, synthèse vocale hors ligne |
| v0.2 Vitesse | Alerte de dépassement de vitesse, au moins 2 seuils configurables |
| v0.3 Écoute | Reconnaissance vocale hors ligne (Vosk), commandes de base, bouton et commande au volant |
| v0.4 Réveil | Mot de réveil « Vera » |
| v0.5 Suivi | Carnet d'entretien, assurance, visite technique |
| v0.6 Carburant | Suivi des pleins et de la consommation |
| v0.7 OBD-II | Codes défaut via un boîtier ELM327 Bluetooth |
| v0.8 Thèmes | Aurore (par défaut), Carbone et Harmattan au choix |
| v1.0 Publique | Stabilisation et documentation |
| v1.1 et v1.2 | Fiche véhicule par OBD, diagnostic enrichi, conduite, outils pro (voir le cahier des charges) |

Une déclinaison « lanceur » (Vera comme écran d'accueil de l'autoradio) suivra l'application. Détails : [cahier des charges](docs/cahier-des-charges.md).

## Compiler et lancer

Prérequis : JDK 17 et le SDK Android (Android Studio suffit).

```bash
git clone https://github.com/kouratoussaint/vera.git
cd vera
./gradlew assembleDebug                 # APK : app/build/outputs/apk/debug/
./gradlew installDebug                  # installation sur l'appareil branché en USB
```

Le développement se fait sur téléphone (en paysage) ; chaque version est validée sur autoradio avant sa sortie.

Vera parle avec le moteur de synthèse vocale de l'appareil : installe une voix française hors ligne (par exemple « Services vocaux Google », puis télécharger la voix française) si l'écran d'accueil affiche « Voix française absente ».

Pour tester l'alerte de vitesse sans rouler : installe une application de position fictive, choisis-la dans Options pour les développeurs › Sélectionner une application de position fictive, puis simule un trajet. Si l'appli ne fournit pas de vitesse, Vera la calcule à partir des positions.

La première compilation télécharge le modèle vocal français (42 Mo) dans `models/` et vérifie son empreinte ; les suivantes le réutilisent. L'APK ne contient que les versions ARM de la reconnaissance vocale : utilise un vrai téléphone plutôt qu'un émulateur x86.

Avant chaque pull request, lance les mêmes vérifications que la CI :

```bash
./gradlew ktlintCheck detekt lint test koverVerify assembleDebug
```

`./gradlew ktlintFormat` corrige automatiquement la plupart des problèmes de formatage.

## Structure

```
vera/
├── app/            application Android (écrans, service, ressources)
├── core/nlu/       compréhension des phrases (Kotlin pur, testé)
├── core/voice/     voix : synthèse, reconnaissance, mot de réveil
├── feature/greeting/ salutation selon l'heure (Kotlin pur, testé)
├── feature/speed/  alerte de vitesse : profils, règle de déclenchement (Kotlin pur, testé)
├── feature/assistant/ réponses aux commandes vocales (Kotlin pur, testé)
├── feature/followup/ suivi : compteur, entretiens, échéances, rappels, carburant (Kotlin pur, testé)
├── feature/obd/    boîtier ELM327 : protocole, codes défaut expliqués, surchauffe (Kotlin pur, testé)
├── models/         modèle vocal téléchargé à la compilation (ignoré par Git)
├── config/detekt/  règles d'analyse statique
└── docs/           cahier des charges, décisions (adr/), identité visuelle (brand/)
```

La base locale du suivi (Room) est dans `app/data/followup`, son schéma dans `app/schemas`. Les autres modules sont ajoutés quand leur version arrive.

## Contribuer

Les contributions sont bienvenues, en particulier les **rapports de compatibilité d'autoradio**. Lis [CONTRIBUTING.md](CONTRIBUTING.md) avant d'ouvrir une pull request.

## Licence

[Apache 2.0](LICENSE). Le logo et l'identité visuelle sont décrits dans [docs/brand](docs/brand/README.md).
