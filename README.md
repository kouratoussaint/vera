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

Vera démarre avec la voiture, salue le conducteur selon le moment de la journée, surveille la vitesse et répond à la voix. Tout fonctionne **sans internet**, en français, sur les autoradios Android d'entrée de gamme (Android 8.0 et plus, 2 Go de RAM). Éditeur : **FasoSoft**.

> **Statut : v0.67.** Toutes les fonctions de la v1.0 sont là ; la v1.0 sera publiée après deux semaines d'usage quotidien sans plantage sur l'autoradio de référence et tous les essais validés.

<p align="center">
  <img alt="Accueil de Vera, thème Aurore" src="docs/maquettes/captures/lanceur_aurore.png" width="48%">
  <img alt="Suivi de la voiture" src="docs/maquettes/captures/ecran_suivi.png" width="48%">
</p>

**Documentation** : [guide du conducteur (PDF, une page)](docs/guide-conducteur.pdf) · [installer sur un autoradio FYT](docs/installation-fyt.md) · [autoradios compatibles](docs/autoradios-compatibles.md) · [page de présentation](https://kouratoussaint.github.io/vera/) · [captures de tous les écrans](docs/maquettes/README.md)

## Ce que fait Vera

- **Accueil** : démarre avec l'autoradio et salue le conducteur selon le moment de la journée, avec son prénom, la date et l'heure.
- **Vitesse** : alerte à la voix au-dessus de la limite du profil choisi (Ville, Route, Autoroute), par le GPS, sans internet.
- **Écoute** : comprend des phrases en français hors ligne, après un appui sur le bouton, la commande au volant ou le mot de réveil « Vera » (« Véra »).
- **Suivi** : compteur estimé, carnet d'entretien, assurance et visite technique, avec des rappels au bon kilométrage et à la bonne date.
- **Carburant** : pleins, consommation de plein à plein, coût aux 100 km et dépenses du mois en F CFA.
- **Moteur** : avec un boîtier ELM327 Bluetooth ou Wi-Fi, température, régime, charge, consommation instantanée, batterie et codes défaut expliqués en français ; alertes de surchauffe et de batterie ; vitesse OBD quand le GPS ne capte pas.
- **Fiche du véhicule** : VIN, constructeur, année, carburant et capteurs lus par l'OBD, exportable en QR code ou en fichier.
- **Mode conduite** : écran simplifié au-dessus de 10 km/h ; à l'arrêt, écran de veille horloge.
- **Véhicules et conducteurs** : jusqu'à cinq de chaque ; chaque voiture a son carnet, son compteur et sa fiche, reconnue à son VIN dès que le boîtier OBD est branché ; chaque conducteur a son prénom et ses seuils de vitesse.
- **Santé et éco-conduite** : score de santé sur 100 au premier démarrage du jour ; accélérations, freinages brusques et montées en régime comptés, avec un conseil à l'arrivée.
- **Rapport pour le garagiste** : carnet, échéances, codes défaut expliqués et kilométrage, en PDF ou en QR code.
- **Sauvegarde** : chiffrée par ton mot de passe, chaque jour sur la clé USB ou la carte SD branchée ; restaurable sur un autre autoradio.
- **Compagnon de route** : propose une pause après deux heures de conduite et salue la fin du trajet.
- **Apparence** : trois thèmes, Aurore (par défaut), Carbone et Harmattan, chacun avec son accueil, sa barre de navigation en bas et ses polices, en version de nuit et de jour, automatique selon le soleil.
- **Lanceur** (sur option) : Vera devient l'écran d'accueil de l'autoradio, avec la musique en cours, la navigation, le véhicule, huit raccourcis et toutes les applis. **Réglages › Écran d'accueil de l'autoradio**, puis « Utiliser Vera comme écran d'accueil ». « Revenir au lanceur d'origine » rend la main à l'autre lanceur.
- **Entretien de l'appli** : journal de diagnostic à joindre à un ticket, mise à jour par clé USB avec vérification de la signature.

Rien n'est envoyé sur internet en clair : ni son, ni position, ni donnée de la voiture ; les lieux des trajets (gardés au choix du conducteur, v0.62) ne sortent que dans la sauvegarde chiffrée. **Internet est coupé par défaut** ; si le conducteur l'autorise (Réglages › Internet et mises à jour › Internet), Vera ne joint que GitHub (mises à jour) et, si le conducteur l'a relié, son Google Drive (sauvegarde chiffrée par son mot de passe), en HTTPS. Sinon, l'accès réseau sert uniquement à joindre un boîtier OBD Wi-Fi sur son réseau local. La page « Tes données » de l'appli montre tout ce qui est gardé, et « Tout effacer ».

## Installer sur l'autoradio

Fiche détaillée : [installer sur un autoradio FYT](docs/installation-fyt.md).

1. Sur un ordinateur, télécharge le dernier fichier `vera-X.Y.Z.apk` depuis la page [Releases](https://github.com/kouratoussaint/vera/releases) : la dernière version stable (sans « Pre-release »), ou la plus récente pour le canal essai.
2. Copie-le sur une clé USB, branche-la sur l'autoradio, ouvre le fichier avec le gestionnaire de fichiers et accepte l'installation d'applis de cette source.
3. Ouvre Vera : le démarrage guidé explique chaque autorisation à son étape (écran d'accueil, position et notification, micro, boîtier OBD, véhicule).
4. Dans **Réglages › Son et mot de réveil**, essaie chaque canal : garde celui où tu entends la phrase de test. Si tu n'entends rien sur aucun, choisis Vera comme application de navigation (ou active le mixage GPS) dans les réglages de l'autoradio.
5. Réglages › Avancé › Compatibilité vérifie le son, le micro, le GPS, le Bluetooth et la touche du volant ; Réglages › Avancé › Essais sur l'autoradio liste ce qu'il faut essayer.
6. Écris ton prénom, puis renseigne le kilométrage et tes échéances dans **Suivi**. Avec un boîtier OBD, la fiche du véhicule se remplit toute seule.

Les mises à jour suivantes se font depuis Vera, **Réglages › Avancé › Mise à jour** : par internet si tu l'as autorisé (canal **stable** : versions sans problème signalé pendant 3 jours ; canal **essai** : chaque version dès sa sortie), ou par clé USB. Vera n'installe que Vera, signée par la même clé et plus récente.

## Parler à Vera

Dis « Vera » (ou « Hé Vera »), attends le bip, puis ta demande. Tu peux aussi toucher **Parler à Vera** ou la touche vocale du volant.

Vera reste ensuite en conversation : après chaque réponse, un signal plus doux, et tu peux enchaîner. Ses signaux te disent où elle en est sans regarder l'écran : deux notes montantes à l'ouverture, une note douce quand c'est à toi, deux notes descendantes si elle n'a pas compris, trois à la fin ; l'alerte de vitesse, un rappel et un problème du véhicule ont chacun le leur. **Réglages › Son et mot de réveil** : sons activés, discrets ou coupés, vitesse et choix de la voix, plus doux la nuit. Dis « c'est terminé » (ou « au revoir », « merci, c'est tout ») ou touche **Terminer** pour finir (ou appuie longuement sur la touche voix du volant). « Tais-toi » coupe seulement la phrase en cours. Après 5 minutes sans rien entendre, Vera se remet en veille d'elle-même.

| Demande | Exemples |
| --- | --- |
| Heure, date | « quelle heure est-il », « on est quel jour » |
| Vitesse | « quelle est ma vitesse », « mode ville », « mode route », « mode autoroute » |
| Suivi | « prochain entretien », « mes échéances », « kilométrage », « le compteur affiche cent quarante-huit mille », « vidange faite » |
| Carburant | « ma consommation », « dernier plein », « combien j'ai dépensé ce mois » |
| Moteur | « codes défaut », « voyant moteur », « température du moteur », « état de la batterie » |
| Véhicules | « qui conduit », « change de conducteur », « quelle voiture », « change de voiture » |
| Santé, conduite | « comment va la voiture », « score de santé », « comment je conduis » |
| Apparence | « thème carbone », « thème harmattan », « change de thème » (ou barre du bas › **Réglages** › Accueil et apparence) |
| Trajets | « mes trajets », « bilan de la semaine », « bilan du mois » |
| Applis | « ouvre la radio », « mets la navigation », « ouvre le téléphone », « ouvre ZLink » (nom d'une appli), « retour à l'accueil » |
| Musique | « suivant », « précédent », « pause », « mets la musique », « qu'est-ce qui joue » (accès aux notifications requis) |
| Conversation | « comment ça va », « qui es-tu », « je suis fatigué », « encourage-moi », « et maintenant ? », « encore », « et demain ? » |
| Contrôle | « répète », « tais-toi », « aide » |

## Dépannage

| Problème | Que faire |
| --- | --- |
| Vera ne parle pas | **Réglages › Son et mot de réveil** : essaie chaque canal. L'accueil affiche « Voix française absente » si aucune voix française n'est installée. |
| Le mot de réveil ne répond pas | Vérifie l'autorisation du micro ; monte la sensibilité dans **Son de Vera**. Elle se réveille toute seule ? Baisse-la. |
| Pas de vitesse | Autorise la localisation et active le GPS ; à l'intérieur d'un garage, le signal peut manquer. |
| Le boîtier OBD Bluetooth ne se connecte pas | Associe-le d'abord dans les réglages Bluetooth de l'autoradio (code 1234 ou 0000), puis choisis-le dans **Moteur**. Contact mis, moteur de préférence tournant. |
| Le boîtier OBD Wi-Fi ne se connecte pas | Dans **Moteur**, choisis Wi-Fi. Connecte l'autoradio au réseau du boîtier (souvent « WiFi_OBDII ») dans les réglages Wi-Fi. Laisse l'adresse vide : Vera essaie les adresses courantes. |
| Vera reste muette | Si le bip du test passe mais pas la phrase, la voix française n'est pas téléchargée : réglages de synthèse vocale de l'appareil › moteur (par exemple Google) › installer les données vocales › français. |
| Aucune sauvegarde sur la clé | **Réglages › Sauvegarde** : choisis un mot de passe, puis « Sauvegarder maintenant ». Les fichiers sont dans `Android/data/com.fasosoft.vera/files` sur la clé. Sans le mot de passe, une sauvegarde ne peut pas être relue. |
| « Je ne connais pas cette voiture » | La voiture branchée n'est dans aucune fiche : **Réglages › Véhicules et conducteurs** › Ajouter un véhicule, puis **Fiche du véhicule** › Lire par l'OBD. |
| Autre problème | **Réglages › Journal de diagnostic** › Enregistrer le rapport, puis joins-le à un [ticket](https://github.com/kouratoussaint/vera/issues). Le rapport ne contient ni position ni prénom. |

## Feuille de route

| Version | Contenu |
| --- | --- |
| v0.0 à v0.8 | Cadrage, accueil, vitesse, écoute, réveil, suivi, carburant, OBD-II, thèmes : livrés |
| v0.9 | Candidate à la 1.0 : journal de diagnostic, mise à jour par clé USB, outils de compilation à jour |
| v0.10 | Boîtier OBD Wi-Fi, écran Réglages, détection de la voix française non téléchargée |
| v0.11 | Contenu de la v1.1 « Véhicule » : fiche par OBD, kilométrage à la voix, batterie, vitesse OBD, mode conduite, jour et nuit, assistant de compatibilité |
| v0.12 | Contenu de la v1.2 « Pro » : plusieurs véhicules et conducteurs, score de santé, éco-conduite, rapport pour le garagiste, sauvegarde chiffrée, écran de veille |
| v1.0 Publique | Deux semaines d'usage quotidien sans plantage, première version signée |
| v0.13 | Écrans reproduits d'après les maquettes du Labo |
| v0.14 | Lanceur : Vera comme écran d'accueil de l'autoradio, sur option |
| v0.15 | Conversation : Vera reste à l'écoute jusqu'à « c'est terminé » |
| v0.16 | Sons et animations : signaux de Vera, voix réglable, orbe à trois états |
| v0.17 | Voix et lanceur : applis et musique à la voix, carburant bas, suite de conversation |
| v0.18 | Finitions : Réglages au style du Labo, fenêtres de choix au thème, variantes de jour lisibles |
| v0.19 | Carnet de trajets : trajets notés sans position, bilan de la semaine et du mois |
| v0.20 | Écrans restants dans la direction artistique commune : écoute, conduite, alerte, Vitesse, Suivi, Carburant |
| v0.67 + Vera Mobile 0.1 | Lot M0 de Vera Mobile : association par QR code et liaison Bluetooth chiffrée, à l'essai ([docs/vera-mobile.md](docs/vera-mobile.md)) |

Détails : [cahier des charges](docs/cahier-des-charges.md).

## Pour les développeurs

Prérequis : JDK 17 et le SDK Android (Android Studio suffit). Outils : Gradle 9.9, AGP 9.5 (Kotlin intégré), Kotlin 2.5, KSP 2.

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

### Structure

```
vera/
├── app/            application Android (écrans, service, ressources)
├── core/nlu/       compréhension des phrases (Kotlin pur, testé)
├── core/voice/     voix : synthèse, reconnaissance, mot de réveil
├── core/support/   journal de diagnostic et règles de mise à jour (Kotlin pur, testé)
├── core/sync/      liaison avec Vera Mobile : QR code, chiffrement, protocole (Kotlin pur, testé)
├── feature/greeting/ salutation selon l'heure (Kotlin pur, testé)
├── feature/speed/  alerte de vitesse : profils, règle de déclenchement (Kotlin pur, testé)
├── feature/assistant/ réponses aux commandes vocales (Kotlin pur, testé)
├── feature/followup/ suivi : compteur, entretiens, échéances, rappels, carburant (Kotlin pur, testé)
├── feature/obd/    boîtier ELM327 : protocole, codes défaut expliqués, surchauffe (Kotlin pur, testé)
├── mobile/         Vera Mobile, l'appli compagnon du téléphone (docs/vera-mobile.md)
├── models/         modèle vocal téléchargé à la compilation (ignoré par Git)
├── config/detekt/  règles d'analyse statique
└── docs/           cahier des charges, décisions (adr/), identité visuelle (brand/)
```

La base locale du suivi (Room) est dans `app/data/followup`, son schéma dans `app/schemas`. Les décisions d'architecture sont dans [docs/adr](docs/adr/README.md), la publication d'une version signée dans [docs/publication.md](docs/publication.md).

## Contribuer

Les contributions sont bienvenues, en particulier les **rapports de compatibilité d'autoradio**. Lis [CONTRIBUTING.md](CONTRIBUTING.md) avant d'ouvrir une pull request.

## Licence

[Apache 2.0](LICENSE). Les polices embarquées sont sous licence OFL 1.1 (voir [NOTICE](NOTICE)). Le logo et l'identité visuelle sont décrits dans [docs/brand](docs/brand/README.md).
