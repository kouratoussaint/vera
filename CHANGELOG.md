# Journal des modifications

Format : [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) · versionnage [sémantique](https://semver.org/lang/fr/).

## [Non publié]

## [0.48.0] — PDF partout et boîtier CAN

### Ajouté

- **PDF partout où Vera envoie un fichier** (demande du porteur, F70) : carnet de trajets (PDF ou tableur CSV), rapport d'essai (PDF ou texte), relevé du boîtier CAN (PDF ou texte) ; le rapport garagiste l'était déjà. Choix du format à l'écran (« Envoyer en quel format ? »), PDF par défaut à la voix. Le carnet en PDF : bilan puis trajets jour par jour, sans aucun lieu (`TripsText`). Mise en page commune avec le rapport garagiste (`reportFromText` + `ReportPdf`). La sauvegarde reste un fichier chiffré : elle ne peut pas être un PDF.
- **Boîtier CAN** (Réglages › Avancé, ou « boîtier CAN », « état de la clim ») : Vera lit le module CAN (7) du service de l'autoradio FYT, **sans jamais rien commander** (ADR 0029) : dernières valeurs, changements récents, clim lue par les codes génériques FYT (à confirmer selon la marque du boîtier), et relevé à envoyer en PDF. Pour la Corolla LE 2014 du porteur (clim aux molettes), le relevé permettra de confirmer ses codes et de faire dire l'état de la clim par Vera.
- 2 nouveaux essais sur l'autoradio (48 en tout).

## [0.47.0] — Sauvegarde Google Drive

### Ajouté

- **Sauvegarde Google Drive** (F69, ADR 0028), choix du porteur : Réglages › Sauvegarde › Google Drive, ou « sauvegarde Google Drive ». Liaison par un code tapé sur le téléphone (flux OAuth Google des appareils à saisie limitée, portée `drive.file` : Vera ne voit que ses propres fichiers). La sauvegarde envoyée est celle de la clé, déjà chiffrée par le mot de passe ; une par jour, 7 gardées ; « Envoyer maintenant », « Restaurer depuis Drive » (mot de passe demandé), « Délier » (jeton révoqué chez Google).
- Le jeton de renouvellement est chiffré par la clé du coffre d'Android, n'entre ni dans les sauvegardes ni dans le journal ; le jeton d'accès reste en mémoire.
- `oauth2.googleapis.com` et `www.googleapis.com` ajoutés aux services joignables quand internet est autorisé ; `Online.send` (méthode, en-têtes, corps ; en-têtes jamais transmis à une redirection).
- Identifiant OAuth fourni par la CI (secrets `VERA_GOOGLE_CLIENT_ID`, `VERA_GOOGLE_CLIENT_SECRET`) ; marche à suivre dans [docs/google-drive.md](docs/google-drive.md). Sans eux, l'écran Google Drive affiche « non configuré ».
- 2 nouveaux essais sur l'autoradio (46 en tout).

### Modifié

- Internet, Tes données, guide du conducteur et page de présentation mentionnent Google Drive.

## [0.46.0] — Internet en option et distribution

### Ajouté

- Réglage **Internet** (Réglages › Avancé › Internet, ou « réglages internet »), **coupé par défaut** (F68, ADR 0027) : coupé, Vera ne joint que le boîtier OBD sur son réseau local ; autorisé (après confirmation), seulement GitHub, en HTTPS. Un seul passage (`Online`) contrôle chaque adresse et chaque redirection (`OnlinePolicy`) ; le trafic non chiffré est interdit (`network_security_config`).
- **Mises à jour par internet** : recherche une fois par jour quand internet est autorisé, et « Chercher une mise à jour » dans Mise à jour ; téléchargement puis même vérification que par clé (Vera, même signature, plus récente). Canaux **stable** (par défaut) et **essai**. La tuile Mise à jour annonce la version trouvée.
- « Revenir à la version précédente » : copie la dernière version stable plus ancienne sur la clé et explique les étapes (Android n'installe pas une version plus ancienne par-dessus).
- Publication : chaque nouvelle version fusionnée est publiée sur GitHub en « pre-release » (canal essai), avec ses nouveautés ; elle passe en stable après 3 jours sans ticket « autoradio » (`promotion.yml`).
- **Guide du conducteur** d'une page dans l'appli (Réglages › Avancé, « guide du conducteur ») et en PDF (`docs/guide-conducteur.pdf`, `scripts/guide/generer_guide.py`).
- Fiche [installer sur un autoradio FYT](docs/installation-fyt.md), [liste des autoradios compatibles](docs/autoradios-compatibles.md), page de présentation (`site/`, GitHub Pages), modèle de ticket « Problème sur l'autoradio ».
- 2 nouveaux essais sur l'autoradio (44 en tout).

### Modifié

- « Tes données » indique l'état d'internet ; l'écran Mise à jour et les licences portent l'éditeur FasoSoft.
- README à jour (statut, captures, documentation, internet en option).

## [0.45.0] — Premier démarrage et confiance

### Ajouté

- Démarrage guidé (F67) au premier lancement, en cinq étapes : Vera comme écran d'accueil, position et notification expliquées, micro (avec « Écouter Vera »), boîtier OBD, kilométrage et fiche du véhicule. « Plus tard » le referme ; il se rouvre depuis Réglages › Avancé ou « ouvre le démarrage guidé ».
- « Tes données » : ce que Vera garde (sur l'autoradio seulement), ce qu'elle ne garde jamais, chaque autorisation et à quoi elle sert, et « Tout effacer » (avec « Sauvegarder d'abord »).
- Sauvegarde : « Vérifier le mot de passe » (comparé à la clé, jamais gardé) ; rappel tous les 30 jours sur l'écran Sauvegarde et sa tuile.
- « Quoi de neuf » une fois après chaque mise à jour, et dans Réglages › Avancé ; l'écran Mise à jour montre les nouveautés de la version installée.
- Licences de Vera, de ses composants et de ses polices, dans l'appli.
- À la voix : « mes données », « quoi de neuf », « les licences », « démarrage guidé ».
- 3 nouveaux essais sur l'autoradio (42 en tout).

### Modifié

- Le kilométrage du compteur (Suivi, fiche du véhicule) s'affiche aussi en miles, en plus petit (retour du porteur).
- Les autorisations ne sont plus demandées d'un coup à l'ouverture : la première fois, chacune est demandée à son étape du démarrage guidé, avec sa raison.
- Aucune saisie au clavier au-dessus de 10 km/h, même sans mode conduite : les fenêtres de saisie ne s'ouvrent pas en roulant et se referment si la voiture démarre ; le clavier des écrans est bloqué.

## [0.44.0] — Écrans finis

### Ajouté

- Écoute : sous-titres plus grands (ce que tu dis, ce que Vera répond) et quatre suggestions à toucher (« Quelle heure est-il », « Mon autonomie », « Mets la musique », « Qu'est-ce que je peux dire ici ») : une suggestion touchée vaut une phrase dite.
- Suivi : une jauge d'usure par entretien, de la couleur de son état (part de l'intervalle en kilomètres ou en mois déjà consommée).
- Carburant : courbe de consommation (un point par plein complet, les 12 derniers), prix moyen du litre, coût du mois ; « Modifier » un plein (fenêtre déjà remplie).
- « Annuler » pendant 5 secondes après « Supprimer » un plein ou effacer un trajet (appui long) : plus de fenêtre de confirmation, une erreur se rattrape.
- Carnet de trajets : bilan du mois avec les kilomètres pro et le carburant payé ; « Envoyer le carnet » au choix pour ce mois-ci, le mois dernier ou tout le carnet.
- Vitesse : « Essayer le signal » fait entendre la phrase d'alerte puis le signal en boucle, comme en roulant.
- 3 nouveaux essais sur l'autoradio (39 en tout).

### Modifié

- Suivi : « Fait » est le seul bouton d'un entretien ; toucher la ligne règle l'intervalle ou la dernière fois. La consigne est écrite une seule fois sous « Entretien ».
- Mon véhicule, santé : la voiture et les points du moteur mènent à l'écran Moteur, les entretiens et les papiers au Suivi.
- États vides utiles : le carnet d'entretien et la liste des pleins disent quoi toucher ou quoi dire.
- Contraste : le contrôle 7:1 des variantes de jour couvre aussi l'accent clair, l'onglet actif, les pastilles d'action et le panneau de limitation ; un test vérifie sur tous les écrans que chaque couleur de texte vient du thème et que chaque image touchable a une description.

## [0.43.0] — Navigation unique

### Modifié

- Un seul accueil (F65) : l'écran du lanceur (Vera et la vitesse, la musique, la navigation, le véhicule, les raccourcis) est l'accueil de Vera, qu'elle soit ou non l'écran d'accueil de l'autoradio. L'icône et la notification y mènent. Quand Vera n'est pas l'écran d'accueil de l'autoradio, Retour rend la main au lanceur d'origine.
- La même barre de cinq entrées sur tous les écrans et dans l'accueil : Accueil, Vera, Voiture, Applis, Réglages.
- Nouvel écran Voiture, en huit grandes tuiles : vitesse, suivi, carburant, moteur, carnet de trajets, santé, fiche, rapport garagiste (« ouvre le menu voiture »).
- Réglages en six grandes tuiles (véhicules et conducteurs, vitesse et alertes, son et mot de réveil, apparence, écran d'accueil, sauvegarde) et « Avancé » (mode conduite, écran de veille, compatibilité, journal, essais, mise à jour ; « réglages avancés »).
- Mode conduite sur tous les écrans : au-dessus de 10 km/h, l'écran simplifié (vitesse, limite, « Parler à Vera ») couvre l'écran ouvert, sauf l'écoute.
- Aucun texte sous 16 points ; pastilles d'état de l'accueil plus grandes (Téléphone, GPS, OBD).
- Passage d'un écran à l'autre en fondu de 180 ms.
- 2 nouveaux essais sur l'autoradio (36 en tout).

## [0.42.0] — Voix sobre

Sans limite de mots dans les réponses (décision du porteur : le bouton « Arrête de parler » suffit).

### Ajouté

- Dialogue à deux tours (F64) : « Appelle » → « Qui veux-tu appeler ? » → « Maman » ; de même « Emmène-moi » → « Où veux-tu aller ? » et « Volume à » → « À quel niveau ? ». La réponse vaut pendant 20 secondes ; une autre demande est comprise normalement ; « non » laisse tomber.
- Confirmation des actions à risque : couper le Bluetooth (coupe le téléphone), couper le Wi-Fi (coupe le boîtier OBD), volume à 35 ou plus. « Oui » fait l'action, « non » laisse tomber. Aucune suppression ne se fait à la voix.
- Contact incertain : quand plusieurs contacts répondent au nom dit (« appelle Moussa »), Vera les cite et demande lequel (« le premier », « le deuxième », ou un mot du nom).
- Doute entre deux commandes : au lieu de « je n'ai pas compris », Vera demande « Tu veux dire … ou … ? ».
- « Annule » dans les 10 secondes : profil de vitesse, thème, réglages dictés, volume, luminosité, Wi-Fi, Bluetooth, sourdine, source, radio, échéance, entretien, compteur, plein, usage du dernier trajet ; un appel lancé est raccroché.
- Mesure de la compréhension : part des phrases comprises dans le Journal et le rapport (compteurs seulement). Option dans le Journal : garder les 20 dernières phrases non comprises, sur l'autoradio seulement (hors rapports et sauvegardes) ; la désactiver les efface.
- Interrompre Vera à la voix (essai, désactivé par défaut, Son) : pendant qu'elle parle, « stop », « tais-toi », « chut » ou « silence » la font taire ; l'annulation d'écho d'Android est utilisée si l'autoradio la propose (le journal le dit).
- 4 nouveaux essais sur l'autoradio (34 en tout) : deux tours, confirmation, annuler, interruption.

### Modifié

- L'humour reste réservé aux demandes (« raconte-moi une blague ») ; un test le vérifie.
- Les noms des contacts entrent seuls dans la grammaire, pour répondre à « Qui ? ».

## [0.41.0] — Architecture et tests

Rien ne change à l'écran : ce lot rend Vera plus solide et plus facile à faire évoluer.

### Modifié

- Le service de Vera est découpé en quatre parties : voix et commandes (`CommandRouter`), conduite (`Driving` : vitesse, alerte, OBD, compagnon de route, carnet), autoradio (`Autoradio`) et rappels (`Greeter` : salutation, entretiens, échéances, score de santé).
- Interface `Autoradio` : son, radio, téléphone, appels annoncés et bloc musique ne parlent plus directement au service FYT ; une version simulée permet de les tester sans autoradio.

### Sécurité

- Entrées venues d'autres applis bornées : messages du lecteur de l'autoradio et diffusions « metachanged » (textes coupés à 200 caractères, durées de 0 à 24 h, au plus 20 messages par seconde), messages du service FYT (200 caractères, 8 textes, 16 entiers, au plus 100 par seconde et par module), répertoire limité à 5 000 fiches. Un rythme anormal est ignoré et noté une fois au journal.

### Tests et documentation

- Tests de la synthèse vocale (file d'attente, alerte prioritaire, garde-fou, relance du moteur), des commandes vocales et de la salutation, du son, de la radio, du téléphone et du bloc musique contre l'autoradio simulé, et des bornes d'entrée.
- Fiches de décision 0019 (service `com.syu.ms`), 0020 (alerte en boucle), 0021 (partage Bluetooth et clé), 0022 (répertoire en mémoire).
- R8 (réduction du code) n'est pas dans ce lot : reporté sans date à la demande du porteur.

## [0.40.0] — Stabilité et diagnostic

### Ajouté

- Écran « Essais sur l'autoradio » (F63) : les 30 essais à faire avant la v1.0, rangés par version, chacun avec son mode d'emploi et deux boutons « OK » et « Problème ». Depuis Réglages, le Journal, ou à la voix (« ouvre les essais »).
- Rapport d'essai en un appui (Essais, Journal, ou « envoie le rapport d'essai ») : journal de diagnostic, stabilité et résultats des essais, par Bluetooth, sinon sur la clé USB. Ni nom ni numéro dedans.
- Stabilité mesurée : chaque démarrage et chaque plantage de Vera sont comptés ; le Journal et le rapport disent par exemple « aucun plantage en 3 jours, 3 jours sans plantage, 5 démarrage(s) de Vera ». C'est le critère de la v1.0 (14 jours sans plantage).
- Pastille « À vérifier » en haut de l'accueil et du lanceur quand la voix, le micro, le GPS, le boîtier OBD ou le service de l'autoradio manquent ; un appui ouvre le Journal.
- Chien de garde de la voix : une phrase qui ne finit jamais libère la parole ; deux de suite, le moteur de synthèse est relancé (noté au journal).
- Journal : « Démarrage : GPS capté, alerte de vitesse active » mesure quand l'alerte est prête.

## [0.39.0] — Faire taire Vera, annonce des appels réglable

### Ajouté

- Bouton « Arrête de parler » (F62) : il apparaît en bas de tous les écrans de Vera pendant qu'elle parle ; un appui la fait taire tout de suite (phrase en cours et phrases en attente). La touche voix du volant fait de même pendant qu'elle parle.
- Réglage « Annoncer les appels entrants » dans Son, actif par défaut ; aussi à la voix : « coupe l'annonce des appels », « annonce les appels ».
- Nouvelles façons de dire stop : « arrête de parler », « chut », « tais-toi Vera ».

### Modifié

- L'aide (« aide », « qu'est-ce que tu sais faire ») est beaucoup plus courte : quelques exemples, puis « qu'est-ce que je peux dire ici » pour l'écran ouvert.

## [0.38.0] — Alerte de vitesse en boucle

### Modifié

- Alerte de vitesse (F61) : au dépassement, Vera dit l'alerte puis le signal sonne en boucle. Il s'arrête dès que la vitesse repasse sous le seuil, ou au plus tard après 45 s en mode ville, 1 min en mode route, 1 min 30 en mode autoroute. Si le dépassement dure encore, le rappel (signal et phrase) prend le relais à l'intervalle réglé. Le signal en boucle sonne même si les sons de Vera sont coupés.
- Réglage du rappel de 5 en 5 et de 1 en 1 (de 5 à 180 s) ; l'écran Vitesse explique la boucle et ses durées.

## [0.37.0] — Appels annoncés, radio et musique du téléphone

### Ajouté

- Appels entrants annoncés (F60) : « Moussa t'appelle. Dis : Vera, décroche, ou : Vera, refuse l'appel. » Le nom vient du répertoire du téléphone (en mémoire), sinon Vera dit le numéro par paires. Ni nom ni numéro au journal.
- Bloc musique : la radio (nom de la station ou fréquence, « 96,4 FM ») et la musique du téléphone en Bluetooth (titre, artiste, avancement), d'après le service de l'autoradio FYT ; suivant et précédent changent de station ou de morceau.

## [0.36.0] — Conversation de tous les jours

### Ajouté

- Conversation (F59) : « raconte-moi une blague », « dis-moi un proverbe », « bonne nuit », « je m'ennuie », « j'ai faim » (Vera propose de chercher un restaurant), « il fait chaud », « il y a des bouchons », « je suis stressé », « quel âge as-tu », « tu es gentille », « excuse-moi », « bonne année / bonne Tabaski », « la météo » (pas d'internet : Vera propose la température extérieure), « quelle musique tu aimes » ; « dis bonjour en mooré », « salue en dioula ». Les blagues et proverbes changent d'une fois à l'autre.

## [0.35.0] — Moteur et infos du jour

### Ajouté

- Moteur (F58), par le boîtier OBD : « régime moteur », « niveau du réservoir » (en litres si la capacité est notée), « température extérieure », « température d'admission », « charge moteur », « consommation instantanée », « comment va le moteur » (température, batterie et codes défaut d'un coup).
- Infos du jour : « prochain jour férié », « c'est férié aujourd'hui », « dans combien de jours est la Tabaski / Noël / le premier janvier », « quel jour tombe le premier mai », « quelle semaine », « combien font douze fois trente ». Jours fériés du Burkina selon la loi du 9 janvier 2026 (11 jours chômés et payés, plus les journées de commémoration) ; les dates de la fin du Ramadan, de la Tabaski et du Maouloud sont des prévisions jusqu'en 2030, la date exacte dépendant de la lune.

## [0.34.0] — Téléphone et navigation à la voix

### Ajouté

- Téléphone (F57), par le module Bluetooth de l'autoradio FYT : « appelle Moussa », « téléphone à maman », « compose le soixante-dix douze trente-quatre cinquante-six » (numéro dicté par paires), « rappelle », « décroche », « raccroche », « refuse l'appel », « mets à jour le répertoire ». Le répertoire du téléphone reste en mémoire, effacé à la déconnexion ; ni nom ni numéro au journal. Sans le service FYT, le clavier du téléphone s'ouvre avec le numéro.
- Navigation : « emmène-moi à Bobo-Dioulasso » (villes du Burkina et capitales voisines), « emmène-moi à la maison / au bureau » (favoris de l'appli de navigation nommés ainsi), « la station la plus proche », « trouve un vulcanisateur », « une pharmacie », « un distributeur », « un hôpital », « un garage », « un parking »… La recherche part vers l'appli de navigation ; Vera ne garde ni lieu ni position.

## [0.33.0] — Son, radio et écran à la voix

### Ajouté

- Réglages de l'autoradio à la voix (F56) : « monte le son », « baisse le son », « plus fort », « coupe le son », « remets le son », « mets le volume à quinze » ; « mets la radio quatre-vingt-seize virgule quatre », « station suivante », « station précédente », « cherche les stations » ; « passe sur la radio », « mets la musique du téléphone », « passe sur la clé USB » ; « baisse la luminosité », « luminosité au maximum » ; « allume / coupe le Wi-Fi » ; « allume / coupe le Bluetooth ».
- Le son, la radio et la source passent par le service système des autoradios FYT (`com.syu.ms`), comme les lanceurs faits pour ces autoradios ; sans lui, le son passe par Android. La luminosité demande une fois l'autorisation « Modifier les paramètres système ».
- Journal : « Autoradio : service com.syu.ms relié, modules … » au démarrage, puis une ligne par commande.

## [0.32.0] — Lecteur de l'autoradio

### Corrigé

- Bloc musique du lanceur (F55) : le titre et l'artiste du lecteur de l'autoradio (com.syu.music) s'affichent enfin. Ce lecteur ne publie ni session média ni titre dans sa notification ; il donne le morceau au lanceur par défaut, comme au lanceur d'origine. Vera reçoit maintenant ce message (titre, artiste, lecture ou pause, avancement) quand elle est le lanceur par défaut ; un morceau sans titre prend le nom de son fichier. Rien n'est enregistré.
- Suivant, précédent et lecture/pause passent par les commandes du lecteur FYT lui-même, les touches média restant le secours.
- Journal de diagnostic : « Musique : Vera est le lanceur par défaut… » au démarrage et « Musique : com.syu.music parle à Vera… » au premier message reçu.

## [0.31.0] — Fonds d'écran

### Ajouté

- Réglage « Fond d'écran de l'accueil » dans Apparence (F54) : aucun, l'image du thème, ou ta photo. Sans sélecteur de fichiers, Vera prend `vera-fond.jpg` (ou `.png`) à la racine de la clé USB, dans Téléchargements ou parmi les fichiers reçus par Bluetooth, la réduit à la taille de l'écran et la garde.
- Fonds de Carbone (route de nuit et ses traînées de phares ; autoroute grise le jour) et d'Harmattan (nuit de savane sous la lune ; ciel de poussière ocre le jour), sur l'accueil et le lanceur, avec le même fondu qu'Aurore.

## [0.30.0] — Bluetooth

### Ajouté

- Envoi par Bluetooth (F53) : rapport pour le garagiste (PDF), carnet de trajets (CSV pour un tableur) et sauvegarde, depuis leurs écrans ou à la voix (« envoie le rapport à mon téléphone »). Vera confie le fichier à l'appli Bluetooth d'Android ; si l'autoradio ne sait pas envoyer de fichiers, elle l'enregistre sur la clé USB et le dit.
- Réception par Bluetooth : une mise à jour `vera…apk` ou une sauvegarde envoyée depuis le téléphone est signalée par une notification (vérifié chaque minute), et proposée dans Mise à jour et Restaurer.

### Corrigé

- Enregistrer le rapport en PDF, une sauvegarde « ailleurs », la fiche du véhicule ou le journal plantait sans sélecteur de fichiers : le rapport part par Bluetooth ou sur la clé, la sauvegarde va sur la clé, sinon un message explique quoi faire.
- Carnet de trajets : graphique plus haut ; « Envoyer le carnet » en haut de l'écran.

## [0.29.0] — Carnet de trajets complet

### Modifié

- Carnet de trajets (F52) : tous les trajets sont notés, dès 100 m (départ à 6 km/h au lieu de 10). Un trajet se termine après 4 minutes d'arrêt ou dès que l'écran s'éteint (contact coupé), avec la bonne heure de départ même si la fin est constatée après une veille. Vera ne salue que les trajets de plus de 3 km.
- Écran du carnet : trajets regroupés par jour (bilan de chaque jour), tri par date récente ou ancienne, distance, durée ou coût ; heure de départ et d'arrivée de chaque trajet.

### Ajouté

- Trajets pro ou perso : un appui sur un trajet le marque, « ce trajet était pro » à la voix ; le bilan du mois donne les kilomètres pro.
- Option « Regrouper les arrêts courts » : deux trajets séparés de moins de 10 minutes (station, course) n'en font qu'un à l'écran ; rien n'est effacé.
- Graphique des kilomètres par jour du mois.
- Base du suivi v4 (colonne du motif, migration automatique).

## [0.28.0] — La voix pour enregistrer

### Ajouté

- Noter une échéance à la voix (F51) : « mon assurance expire le trente et un mars », « la visite technique est valable jusqu'au quinze juin deux mille vingt-sept » (sans année : la prochaine date à venir).
- Noter un plein à la voix : « j'ai fait le plein de quarante litres pour trente mille francs », au kilométrage estimé.
- Entretien fait avec son kilométrage : « vidange faite à cent quarante-huit mille ».
- Grammaire de la reconnaissance : mois, « premier », litres et francs.

## [0.27.0] — La voix pour consulter et ouvrir

### Ajouté

- Échéances à la voix (F50) : « quand expire mon assurance », « quand est ma visite technique », « mes papiers » (date et jours restants, ou date à noter).
- Prochain entretien d'une pièce : « quand est la prochaine vidange », « quand changer les pneus »…
- Ouvrir les écrans de Vera à la voix : « ouvre le suivi », « ouvre le carnet de trajets », « ouvre le diagnostic », « ouvre les réglages »… (17 écrans).
- Régler Vera à la voix : « mode jour », « mode nuit », « parle plus lentement », « coupe les sons », « texte plus grand », « active le mode conduite »…
- Bilans : « mon autonomie », « mon dernier trajet », « mes trajets d'aujourd'hui », « mes échéances du mois ».
- « Qu'est-ce que je peux dire ici ? » : des exemples pour l'écran ouvert.

## [0.26.0] — Fond d'écran d'Aurore

### Ajouté

- Fond d'écran d'Aurore sur l'accueil et le lanceur (F49) : ciel de nuit avec aurore cyan et violette, ciel d'aube de jour, horizon de savane, sous un fondu vers la couleur de fond (plus fort de jour, pour garder les contrastes du plein soleil). Images dessinées par `scripts/fonds/generer_fonds.py`.

### Modifié

- Aurore de nuit : panneaux, puces et raccourcis en verre fumé plus dense, bordure plus claire, pour que les blocs (Vera, média, navigation, véhicule) restent nets sur l'image.

## [0.25.0] — Plein soleil

### Modifié

- Thèmes de jour lisibles en plein soleil, P1 « Clair renforcé » (F48, ADR 0018), validé dans le Labo. De jour seulement, dans les trois thèmes : couleurs plus sombres et plus franches (contraste d'au moins 7:1 sur les cartes), cartes et panneaux opaques sans halo ni teinte, bordures de 2 dp, chiffres en 500 et textes en 600, icônes au trait plus épais, états (tout va bien, bientôt, danger) en pastilles pleines à texte blanc, orbe d'Aurore à plat. La nuit ne change pas.

### Ajouté

- Police Sora Medium (500), pour les grands chiffres d'Aurore de jour.
- Test `PleinSoleilContrasteTest` : contraste de chaque texte et état des thèmes de jour.

## [0.24.0] — Logo « Poignées », démarrage plus rapide

### Modifié

- Nouveau logo, « Poignées » (proposition D du Labo) : la jante du volant gagne deux poignées à 9 h et 3 h et trois branches, l'onde vocale ne change pas. Icône de l'appli (et sa version une couleur), logo de la barre latérale, de l'écoute et du lanceur aux couleurs du thème, icône de notification simplifiée (jante, poignées, onde de 3 barres) et charte `docs/brand`. Tout se régénère avec `scripts/logo/generer_logo.py`.
- Démarrage : Vera salue dès que sa voix est prête, puis dit les rappels du jour ; le mot de réveil (modèle vocal, lourd pour le processeur) ne se charge qu'après la salutation, au plus tard 20 s après le lancement ; le moteur de voix est relancé après 1 s puis 2 s… au lieu de 5 s s'il n'est pas prêt.

### Ajouté

- Journal de diagnostic : temps de chaque étape du démarrage (service lancé, voix prête, Vera parle, mot de réveil autorisé, reconnaissance prête), depuis le lancement et depuis l'allumage de l'appareil.

## [0.23.0] — Compréhension souple

### Ajouté

- Compréhension souple des commandes (F47, ADR 0017) : Vera reconnaît une commande à ses mots-clés, dans n'importe quel ordre (« l'heure il est quelle », « demain c'est quel jour »), accepte un mot mal reconnu dans les commandes d'au moins trois mots-clés (« j'ai changé le … à air »), et ne confond plus « changé », « changée » ou « changés ». Une phrase négative (« ne mets pas la musique ») n'est jamais comprise de cette façon.

### Corrigé

- Mise à jour par clé : l'écran plantait sur les autoradios sans sélecteur de fichiers. Vera cherche maintenant elle-même les fichiers `vera…apk` à la racine des clés et dans Téléchargements, et propose de choisir s'il y en a plusieurs.
- Restauration d'une sauvegarde et import de fiche véhicule : plus de plantage sans sélecteur de fichiers, un message explique quoi faire.

## [0.22.0] — Barre d'état, raccourcis, lecteur de l'autoradio

### Modifié

- La barre d'état de l'autoradio (accueil, température, heure, volume, applis récentes, retour) reste visible sur tous les écrans de Vera ; les écrans se mettent à l'échelle dans la place restante. Seul l'écran de veille la cache. De jour, ses icônes passent en sombre.
- Lanceur : la ligne de raccourcis occupe tout l'espace libre sous les blocs (plus de bande vide en bas), avec des icônes nettement plus grandes (pastilles de 104 dp, icônes de 50 à 56 dp, libellés en 17 sp).

### Corrigé

- Bloc musique : une session en pause (Bluetooth) passait devant le lecteur audio de l'autoradio, qui n'a pas de session. Le lecteur sans session passe maintenant devant tant qu'il joue ou a joué dans la demi-heure ; boutons et commandes vocales vont à lui. Le journal note les lecteurs reconnus et si leur notification donne le titre.

## [0.21.0] — Retours de l'autoradio (10 décembre)

### Corrigé

- Conversation : Vera ne reprenait pas l'écoute après sa réponse. Le moteur vocal de Google disait encore « en train de parler » juste après la fin d'une phrase ; Vera compte maintenant elle-même les phrases en cours (fin, arrêt, erreur) et un garde-fou la remet au silence si le moteur ne signale rien.
- Lanceur, lecteur audio de l'autoradio (sans session média) : le bloc musique affiche maintenant le lecteur, le titre et l'artiste lus dans sa notification, sait si la musique joue, et pilote le lecteur par les touches média (lecture, pause, pistes, à la voix aussi). Si la musique s'arrête en quittant le lecteur par le bouton retour, Vera la relance une fois.
- Harmattan de jour : le texte du bloc d'accueil (paysage sombre) reste clair et lisible.

### Modifié

- Taille du texte : plus grande par défaut (environ 2 sp de plus), et réglable dans **Réglages › Apparence › Taille du texte** (normale, grande, très grande).
- Lanceur : « Toutes les applis » est le premier raccourci, à gauche, dans les trois thèmes ; un bouton discret (roue dentée, au bout de la ligne d'état) ouvre les Réglages de Vera.
- Icônes des raccourcis et de la barre du bas un peu plus grandes.
- Vitesse : chaque limite se règle de 5 en 5 ou de 1 en 1 (−5, −1, +1, +5) ; le seuil d'alerte va de −10 à +10 km/h autour de la limite (−3 : l'alerte part à 48 km/h pour 50).

## [0.20.0] — Écrans restants dans la DA

### Modifié

- Direction artistique des écrans sans maquette (F46, ADR 0016) appliquée à tous les écrans qui gardaient l'ancien style :
  - **Vera écoute** : grand orbe et état à gauche ; à droite, ce que Vera entend, sa réponse et les actions en pilule.
  - **Mode conduite** : vitesse en 220 sp dans un panneau, limite en pilule, heure et un seul gros bouton Parler.
  - **Alerte de vitesse** : chiffres et polices du thème, vitesse en 200 sp, limite en pilule.
  - **Vitesse**, **Suivi**, **Carburant** : en-tête du Labo, panneaux en tuiles, grands chiffres, lignes et actions en pilule. Suivi mène au carnet de trajets.
- Captures des dix écrans principaux du mode lanceur en Aurore (`EcransLanceurScreenshotTest` et `LanceurScreenshotTest`).

## [0.19.0] — Carnet de trajets

### Ajouté

- Carnet de trajets (F45) : chaque trajet de plus de 3 km est noté à l'arrivée, avec la date, l'heure de départ, la durée, la distance, le carburant (mesuré par l'OBD ou estimé par les pleins) et son coût. Aucune position n'est gardée ; les trajets de plus de 13 mois sont effacés. Écran **Réglages › Carnet de trajets** : bilan de la semaine et du mois, derniers trajets (appui long pour en effacer un).
- À la voix : « mes trajets », « bilan de la semaine », « bilan du mois ».
- Direction artistique des écrans sans maquette (ADR 0016) : styles `Vera.D.*`, appliqués d'abord au carnet.

### Technique

- Base du suivi en version 3 : nouvelle table `trip`, migration automatique (aucune donnée existante touchée).

## [0.18.0] — Finitions de l'interface

### Modifié

- Réglages (F44) : même structure que Personnaliser l'accueil, deux panneaux (« La voiture et la conduite », « L'appli ») de lignes avec leur état, un bouton « Ouvrir » ou un interrupteur pour le mode conduite et l'écran de veille.
- Fenêtres de choix (raccourci, bloc, voix, appli) : panneau arrondi aux couleurs du thème, lignes de 64 dp au moins, texte en 20 sp.
- Retour visuel au toucher sur tous les écrans : léger enfoncement de ce qui se touche.
- Lanceur : l'icône d'une appli que Vera ne range dans aucune sorte est posée dans une pastille neutre, à la taille des icônes au trait.
- Variantes de jour : contrastes relevés à 4,5:1 au moins pour le texte discret et les couleurs d'état (danger, attention, positif) dans les trois thèmes ; test `JourContrasteTest` et captures de jour des écrans des maquettes.

## [0.17.0] — Voix et lanceur

### Ajouté

- Applis à la voix (F39) : « ouvre la radio », « mets la navigation », « ouvre le téléphone », « ouvre la recopie », « toutes les applis », « retour à l'accueil », et n'importe quelle appli par son nom (« ouvre ZLink »). Le raccourci choisi dans le lanceur pour cette sorte d'appli passe en premier.
- Musique à la voix (F40) : « suivant », « précédent », « pause », « mets la musique » (ouvre le lecteur si rien ne joue), « qu'est-ce qui joue ? ».
- Suite de conversation (F41) : « et maintenant ? » ou « encore » reprennent le dernier sujet (heure, vitesse, carburant, moteur…) ; « et demain ? » donne la date de demain.
- Alerte de carburant bas (F42) : réservoir sous 15 % ou autonomie estimée sous 50 km, lue par l'OBD, confirmée sur trois relevés, une fois par réservoir, précédée du carillon de rappel.
- Touche voix du volant (F43) : un appui long (0,8 s) termine la conversation, sur tous les écrans.
- Pause de nuit (F43) : de 22 h à 6 h, la première pause est proposée après 1 h 30 de route au lieu de 2 h.

## [0.16.0] — Sons et animations

### Ajouté

- Sons de Vera (F36, ADR 0015) : sept signaux courts créés pour Vera (ouverture, à toi, pas compris, fin de conversation, alerte de vitesse, rappel, problème du véhicule) à la place du bip unique. La musique baisse un instant pendant un signal. **Réglages › Son et mot de réveil** : sons activés, discrets (ouverture, fin, alerte) ou coupés.
- Voix réglable (F37) : vitesse de 0,9 à 1,2, choix parmi les voix françaises hors ligne installées (toucher une voix la fait entendre), voix et signaux plus doux de 22 h à 6 h (option active par défaut).
- Orbe à trois états (F38) sur l'accueil d'Aurore, le lanceur et l'écran d'écoute : il bat avec ta voix pendant l'écoute, un arc tourne pendant que Vera réfléchit, et il pulse à chaque mot qu'elle prononce.
- Animations courtes : enfoncement à l'appui, arc de vitesse qui glisse, alerte en fondu puis deux pulsations, anneau du score de santé qui se remplit, repère de la barre du bas, fondu enchaîné au changement de morceau (la barre d'avancement suit chaque seconde), fondu du mode conduite, orbe qui grandit vers l'écran d'écoute. Rien de décoratif au-dessus de 10 km/h, rien du tout si les animations d'Android sont coupées.

## [0.15.1] — Musique au retour sur l'accueil

### Corrigé

- Lanceur : la musique s'arrêtait en quittant le lecteur pour l'accueil de Vera. Si elle s'arrête à ce moment-là sans que le conducteur l'ait demandé, Vera la relance une fois par la session média du lecteur (accès aux notifications nécessaire). Option **Garder la musique en lecture au retour sur l'accueil** dans Personnaliser l'accueil, active par défaut.
- Journal de diagnostic : le lecteur suivi et les délais d'arrêt au retour sur l'accueil y sont notés, pour comprendre les lecteurs qui s'arrêtent encore.

## [0.15.0] — Conversation

### Ajouté

- Mode conversation : après chaque réponse, Vera se remet à écouter (signal plus doux), jusqu'à « c'est terminé », « au revoir », « merci, c'est tout » ou le bouton **Terminer**. « Tais-toi » coupe la phrase sans finir la conversation. Une alerte de vitesse interrompt l'écoute, puis la conversation reprend. La musique reste en pause pendant la conversation.
- L'écran d'écoute reste ouvert pendant la conversation et affiche la réponse de Vera.
- Garde-fou : après 5 minutes sans aucune phrase reconnue, Vera se remet en veille et le dit.

## [0.14.0] — Lanceur

### Ajouté

- Lanceur (ADR 0014) : Vera peut devenir l'écran d'accueil de l'autoradio, sur option (**Réglages › Écran d'accueil de l'autoradio**). D'après les maquettes Lanceur* du Labo, dans les trois thèmes : bloc Vera (salutation, vitesse, micro), musique en cours avec ses commandes, navigation et véhicule (ou données moteur dans Carbone), huit raccourcis et barre du bas.
- Toutes les applis : recherche, filtres (En roulant, Musique et vidéo, Voiture, Outils) ; un appui long met une appli en raccourci.
- Personnaliser l'accueil : blocs, raccourcis 1 à 7, thème, mot de réveil, retour à l'accueil après 30 s d'arrêt sur une autre appli, applis peu utilisées masquées, retour au lanceur d'origine.
- Bloc média : titre, artiste, pochette et avancement de la musique en cours, avec l'accès accordé par le conducteur ; rien n'est enregistré.
- Liste des applis installées dans le journal de diagnostic. Module `feature:launcher` et ses tests.

### Changé

- L'ADR 0004 (lanceur en appli séparée) est remplacée par l'ADR 0014 (lanceur intégré, sur option).

## [0.13.1] — APK signé de test

### Ajouté

- Workflow **APK signé de test** : à chaque fusion dans `main` (ou à la main depuis l'onglet Actions), compile l'APK signé par la clé de publication, vérifie sa signature et le dépose dans les artefacts, sans publier de version. Un message clair indique le secret en cause en cas d'échec.
- `scripts/verifier-signature.sh` : refuse un APK qui n'est pas signé par la clé de Vera (empreinte du certificat dans `gradle.properties`). Utilisé aussi par la publication.

### Changé

- `actions/cache` passe en v5 (fin de Node 20 sur GitHub Actions).
- Guide de publication : un seul mot de passe avec le JDK 17, empreinte de la clé, test de la signature.

## [0.13.0] — Maquettes du Labo

### Ajouté

- Accueil propre à chaque thème, reproduit d'après les maquettes du Labo Vera : orbe et panneaux de verre (Aurore), compteur 270° et tuiles de capteurs (Carbone), paysage baobab, soleil et pilule « Parler à Vera » (Harmattan). Une seule logique derrière ; un bloc sans donnée (pas de boîtier OBD, pas de température extérieure) disparaît sans laisser de trou.
- Écran **Moteur** : six capteurs au choix avec leur courbe, code défaut expliqué (à lire à voix haute, à effacer à l'arrêt), tests antipollution prêts ou en cours.
- **Fiche du véhicule** refaite : « Ce que Vera a trouvé », avec l'origine de chaque ligne (OBD, VIN, à confirmer), voiture vue de dessus.
- Écran **Santé du véhicule** : score sur 100 en anneau, points de contrôle sur la voiture, papiers et échéances, fiche technique.
- Lecture OBD du niveau du réservoir, de la température extérieure et de l'air d'admission, quand la voiture les fournit.
- Polices embarquées sous licence OFL : Sora et Inter, Barlow Condensed et Inter, Space Grotesk et DM Sans (voir `NOTICE`).
- Captures d'écran automatiques des écrans (Roborazzi), publiées par la CI. ADR 0013.

### Changé

- La barre de navigation passe en bas de l'écran, dans le style du thème : Parler, Accueil, Vitesse, Suivi, Carburant, Moteur, Réglages.
- L'écran suit les dimensions des maquettes : 1 px = 1 dp sur 1280 × 800, plein écran. Petits libellés de 14 à 16 sp sur les écrans consultés à l'arrêt (cahier des charges et ADR 0008 mis à jour).
- Le mot de réveil s'active dans **Réglages › Son et mot de réveil**.

## [0.12.0] — Pro

Contenu de la v1.2 « Pro » du cahier des charges.

### Ajouté

- Plusieurs véhicules et conducteurs, cinq au plus de chaque (F19) : écran **Réglages › Véhicules et conducteurs**. Chaque véhicule a son carnet, ses pleins, son compteur et sa fiche ; chaque conducteur, son prénom et ses seuils de vitesse. Branché, le boîtier OBD reconnaît la voiture à son VIN et passe à son carnet ; une voiture inconnue ne touche à aucune fiche. À la voix : « qui conduit », « change de conducteur », « quelle voiture », « change de voiture ».
- Score de santé du véhicule sur 100 (F22) : dit à la première salutation du jour, affiché sur l'écran Suivi, donné sur demande (« comment va la voiture »). Il baisse pour chaque entretien ou échéance en retard ou proche, code défaut, voyant moteur, batterie faible ou moteur trop chaud.
- Éco-conduite (F23) : accélérations et freinages brusques (vitesse GPS) et montées en régime (OBD) comptés pendant le trajet, conseil à l'arrivée, bilan sur demande (« comment je conduis »).
- Rapport pour le garagiste (F29) : **Réglages › Rapport pour le garagiste**. Fiche, kilométrage, santé, codes défaut expliqués, entretiens avec leur prochaine échéance, assurance, visite technique et carnet ; en PDF à enregistrer sur une clé, ou en QR code à scanner avec un téléphone. Ni prénom ni position.
- Sauvegarde chiffrée (F30) : **Réglages › Sauvegarde**. Une fois par jour sur la clé USB ou la carte SD branchée, chiffrée en AES-256 par le mot de passe du conducteur ; les 7 dernières sont gardées. Restauration sur n'importe quel appareil, par exemple un second autoradio. Le mot de passe n'est jamais enregistré.
- Écran de veille horloge (F31) : à l'arrêt, après deux minutes sans toucher l'écran, grande heure et date sur fond noir ; l'horloge change de place chaque minute. Désactivable dans Réglages.
- ADR 0012.

### Changé

- Le prénom saisi sur l'accueil devient celui du premier conducteur. Les données existantes deviennent celles du premier véhicule, sans rien perdre.

## [0.11.0] — Véhicule

Contenu de la v1.1 « Véhicule » du cahier des charges.

### Ajouté

- Fiche du véhicule (F15, F16) : remplie toute seule au premier branchement du boîtier OBD (VIN, protocole, carburant, capteurs disponibles), VIN décodé sans internet (constructeur, pays, année modèle). Écran « Fiche du véhicule » depuis Moteur ou Réglages, avec le temps de lecture.
- Export de la fiche par fichier ou QR code, import depuis un fichier (F20).
- Kilométrage dicté : « Vera, le compteur affiche cent quarante-huit mille trois cent vingt » (F17).
- Kilométrage lu par l'OBD sur les voitures qui le fournissent ; sinon, compteur GPS recalé au plein ou à la voix (F18).
- Charge du moteur et consommation instantanée sur l'écran Moteur (F21).
- Alerte batterie sous 12 V moteur arrêté ou 13,2 V moteur tournant (F24).
- Vitesse lue par l'OBD quand le GPS ne capte pas, avec la même alerte de vitesse (F25).
- Bilan de fin de trajet avec le carburant consommé et son coût en F CFA (F26).
- Mode conduite : écran simplifié au-dessus de 10 km/h, désactivable dans Réglages (F27).
- Variante de jour de chaque thème, automatique entre le lever et le coucher du soleil calculés sans internet, ou toujours jour, ou toujours nuit (F28).
- Assistant de compatibilité au premier lancement et dans Réglages : son, micro, GPS, Bluetooth, touche vocale du volant (avec le code des touches reçues) et fiche du véhicule (F34).
- ADR 0011.

## [0.10.0] — Retours de l'autoradio

### Ajouté

- Boîtier OBD-II en Wi-Fi (ADR 0010) : choix Bluetooth ou Wi-Fi sur l'écran Moteur. En Wi-Fi, adresse et port au choix, ou automatique (192.168.0.10:35000 puis les autres adresses courantes). Seules les adresses de réseau local sont acceptées ; l'autorisation réseau d'Android ne sert qu'à joindre le boîtier.
- Écran « Réglages » dans la barre latérale : Apparence, Son et mot de réveil, Journal de diagnostic, Mise à jour par clé USB.
- Taille et densité de l'écran dans le rapport de diagnostic.

### Corrigé

- Voix muette quand la voix française n'est pas téléchargée : Vera choisit une voix française installée et utilisable sans internet ; sinon l'accueil affiche « Voix française absente » avec le bouton d'installation.
- La barre latérale défile sur les écrans trop bas pour tous ses boutons.

## [0.9.0] — Candidate à la 1.0

### Ajouté

- Journal de diagnostic (F32) : écran « Journal », ouvert depuis la carte « Diagnostic et mise à jour » de l'accueil. Vera y note les changements d'état (voix, micro, GPS, alertes, OBD, rappels, mises à jour) et les plantages. Le rapport s'enregistre sur une clé USB ou une carte SD pour être joint à un ticket ; positions, adresses Bluetooth, VIN et prénom y sont masqués.
- Mise à jour par clé USB (F33) : écran « Mise à jour » pour choisir l'APK sur la clé. Vera vérifie qu'il s'agit bien de Vera, signée par la même clé et plus récente, puis Android demande la confirmation. Jusqu'à Android 9, une notification signale une clé contenant une mise à jour.
- Changement de thème à la voix : « thème carbone », « thème harmattan », « thème aurore », « change de thème ». Les écrans ouverts se redessinent aussitôt.
- Guide de publication d'une version signée (`docs/publication.md`) et ADR 0009.

### Changé

- Outils de compilation à jour (remplace la PR Dependabot #10) : Gradle 9.9, AGP 9.5 avec Kotlin intégré, Kotlin 2.5, KSP 2.3, Room 2.8, coroutines 1.11, serialization 1.13, Kover 0.9, ktlint-gradle 15. `compileSdk` 36 et AndroidX à jour ; `targetSdk` reste 34.
- README réécrit : installation sur l'autoradio, commandes vocales, dépannage.
- Le workflow de publication refuse de publier sans clé de signature.

### Corrigé

- Les fenêtres de saisie (plein, entretien, OBD) et le choix de date suivent maintenant le thème actif.

## [0.8.0] — Thèmes

### Ajouté

- Trois thèmes au choix, issus du Labo Vera : **Aurore** (par défaut : nuit profonde, halos cyan et violet, chiffres fins), **Carbone** (noir mat, ambre, angles vifs, chiffres condensés) et **Harmattan** (brun terre, terracotta et or, liseré inspiré du Faso Dan Fani).
- Écran « Apparence », ouvert depuis la nouvelle carte de l'accueil : un aperçu par thème, le choix s'applique tout de suite à tous les écrans.
- Logo de la barre latérale et de l'écran d'écoute aux couleurs du thème actif.

### Changé

- Toutes les couleurs, arrondis et polices des écrans passent par des attributs de thème (ADR 0008) : plus aucune couleur fixe dans les layouts ni dans le code.
- Les états « tout va bien » ont leur propre couleur (`veraPositive`), distincte de la couleur des boutons.
- Fond d'Aurore légèrement plus profond (`#070B1A`) qu'en v0.7 ; l'icône de l'application ne change pas.

## [0.7.0] — OBD-II

### Ajouté

- Écran « Moteur » (F11), dans la barre latérale : choix du boîtier ELM327 Bluetooth associé, état de la liaison, température du moteur, régime et tension de la batterie en direct, codes défaut expliqués en français (en rouge quand il faut faire vérifier sans attendre), codes en attente, relecture et effacement des codes avec confirmation.
- Surveillance en tâche de fond : nouveaux codes défaut annoncés à la voix, alerte de surchauffe à partir de 105 °C avec rappel chaque minute, reconnexion automatique du boîtier.
- À la voix : « codes défaut », « voyant moteur », « température du moteur », « état de la batterie ».
- Compagnon de route (F12) : propose une pause après 2 heures de conduite, puis toutes les 30 minutes ; salue la fin du trajet avec la distance et la durée.
- Petites conversations : « comment ça va », « qui es-tu », « je suis fatigué », « encourage-moi ».
- Module `feature:obd` sans Android, testé contre un faux boîtier ELM327 (ADR 0007).

## [0.6.0] — Carburant

### Ajouté

- Écran « Carburant » (F10), dans la barre latérale : ajout d'un plein (kilométrage, litres, montant en F CFA, plein complet ou partiel, date), liste des pleins avec prix au litre et consommation de chaque trajet, suppression d'un plein saisi par erreur.
- Consommation calculée de plein complet à plein complet (les pleins partiels comptent avec le plein complet suivant) : moyenne, dernier plein, coût aux 100 km et dépenses du mois.
- Un plein daté du jour corrige aussi le compteur estimé.
- À la voix : « ma consommation », « dernier plein », « combien j'ai dépensé ce mois ».
- Base Room en version 2, migrée automatiquement depuis la version 1.
- Test d'acceptation sur 5 pleins comparés au calcul manuel (critère de la v0.6).

### Changé

- Mot de réveil : « Vera » ou « Véra ». Pour le modèle vocal, « Véra » se prononce comme « verra » : les deux réveillent Vera s'ils ouvrent la phrase (après « hé » au plus), ce qui écarte « on verra », « il verra » ou « tu verras ». Sur des voix de synthèse, 76 % des appels détectés au lieu de 34 %, avec moins de fausses détections (ADR 0005 mise à jour).
- Sensibilité du mot de réveil réglable sur l'écran « Son de Vera » : basse, normale ou haute.

## [0.5.0] — Suivi

### Ajouté

- Écran « Suivi » (F08, F09), dans la barre latérale : compteur, échéances, entretiens et carnet.
- Compteur estimé : le conducteur saisit le kilométrage du tableau de bord, Vera le fait avancer avec la distance mesurée par le GPS (arrêts, sauts et pertes de signal ignorés). Aucune position n'est gardée.
- Entretiens par défaut, intervalles modifiables : vidange (5 000 km ou 6 mois), filtre à air, plaquettes de frein, pneus, courroie de distribution, liquide de refroidissement. « Régler » indique les intervalles et la dernière fois ; « Fait » note l'entretien au carnet.
- Échéances : assurance et visite technique, avec leur date limite.
- Rappels au démarrage, après la salutation : au plus deux, chacun au plus une fois par jour, à 500 km ou 15 jours de l'échéance, puis tant qu'elle est dépassée.
- Commandes vocales : « prochain entretien », « mes échéances », « kilométrage », « vidange faite », « plaquettes changées », « pneus changés »…
- Base locale Room (ADR 0006), avec son schéma versionné dans `app/schemas`.
- Scénario de test de trois semaines : rappels au bon kilométrage et à la bonne date (critère de la v0.5).

## [0.4.1] — Son

### Corrigé

- Voix muette sur certains autoradios : le canal audio de Vera se choisit maintenant dans le nouvel écran « Son de Vera » (Guidage GPS, Musique, Alarme, Notification, Appel). Le flux et le volume sont aussi transmis à l'ancienne, car certains moteurs vocaux d'Android 8 ignorent les attributs audio.

### Ajouté

- Écran « Son de Vera », ouvert depuis la carte « Voix de Vera » : toucher un canal le choisit et fait un bip puis une phrase de test ; volume du canal avec − et + ; moteur vocal utilisé et son état ; conseil sur le mixage GPS des autoradios.
- Le bip d'écoute passe par le même canal que la voix.

## [0.4.0] — Réveil

### Ajouté

- Mot de réveil « Vera » (F07) : dis « Vera », attends le bip, puis ta demande. Interrupteur sur l'accueil, désactivé par défaut, avec un indicateur quand le micro écoute.
- Repérage du mot par Vosk avec une grammaire réduite à « vera » et des mots qui sonnent pareil (« verra », « verre »…) pour éviter les faux réveils, et une confiance minimale de 0,6.
- L'écoute du mot de réveil se coupe pendant que Vera parle ou écoute une commande, et reprend toute seule ; aucun son n'est enregistré.
- Tests du repérage et de la règle d'écoute.

### Changé

- Le micro appartient désormais au service : l'écran « Vera écoute » affiche l'écoute menée par le service, quelle que soit la façon dont elle a été lancée.
- Sur Android 11 et plus, le mot de réveil fonctionne après une première ouverture de l'appli (règle d'Android sur le micro en arrière-plan) ; le service passe en type « micro » quand il est activé.

## [0.3.0] — Écoute

### Ajouté

- Reconnaissance vocale française hors ligne avec Vosk et le petit modèle `vosk-model-small-fr-0.22` (Apache 2.0), restreinte aux formulations connues (F04).
- Commandes : heure, date, vitesse, « mode ville / route / autoroute », répète, tais-toi, aide, bonjour, merci (F05). Formulations dans `core/nlu/src/main/resources/nlu/intents_fr.json`, réponses dans `feature/assistant/src/main/resources/assistant/phrases_fr.json`.
- Écran « Vera écoute » : bip, anneau qui pulse, texte entendu en direct, réessayer, annuler. La musique est mise en pause pendant l'écoute.
- Activation par le bouton « Parler à Vera », par la commande au volant (touches voix ou recherche) et par le bouton d'assistant de l'appareil (F06).
- Module `feature:assistant` et banc de 50 phrases test dans `core:nlu`.
- Le modèle vocal est téléchargé à la compilation, vérifié par SHA-256, jamais versionné ; la CI le garde en cache.

### Changé

- Le bouton principal de l'accueil devient « Parler à Vera ».
- APK limité aux processeurs ARM (armeabi-v7a, arm64-v8a).

## [0.2.0] — Vitesse

### Ajouté

- Alerte de dépassement de vitesse (F13) : vitesse lue par le GPS de l'appareil, sans internet.
- Profils Ville 50, Route 90 et Autoroute 110 km/h, modifiables par pas de 10 km/h ; changement de profil par la puce de l'accueil ou les cartes des réglages, confirmé à voix haute.
- Déclenchement au-delà de la limite plus la tolérance (3 km/h), pendant le délai (3 s), puis rappel toutes les 30 s ; arrêt silencieux sous la limite. Tous ces réglages sont modifiables.
- Alerte vocale prioritaire (« Attention, 97 pour une limite de 90. ») et écran d'alerte rouge.
- Vitesse calculée depuis les positions quand le GPS ne fournit pas de vitesse (positions fictives pour les tests).
- Barre latérale (Accueil, Vitesse), carte vitesse en direct sur l'accueil, écran « Alertes de vitesse ».
- Module `feature:speed` (Kotlin pur) et 19 tests unitaires.

## [0.1.0] — Accueil

### Ajouté

- Démarrage automatique : au démarrage de l'appareil, après une mise à jour et au réveil de l'écran (F01).
- Salutation selon le moment de la journée, avec prénom, date et heure en toutes lettres (F02) ; phrases dans `feature/greeting/src/main/resources/greeting/phrases_fr.json`.
- Délai de 10 minutes entre deux salutations, pour ne pas répéter à chaque petit arrêt.
- Synthèse vocale française hors ligne avec le moteur de l'appareil, musique baissée pendant la réponse, priorité urgente prévue pour l'alerte de vitesse (F03).
- Écran d'accueil : salutation, date, heure, état de la voix, réglage du prénom, bouton « Écouter la salutation ».
- Notification permanente qui indique l'état de la voix.

### Changé

- Identifiant de l'application et paquets Kotlin : `com.fasosoft.vera` (auparavant `io.github.kouratoussaint.vera`).

## [0.0.0] — Cadrage

### Ajouté

- Projet Gradle multi-modules : `app`, `core:nlu`, `core:voice`.
- Écran provisoire avec l'identité visuelle et l'icône adaptative de Vera.
- `TextNormalizer` (minuscules, accents, ponctuation) et ses tests, première brique de la compréhension des phrases.
- Contrat `SpeechOutput` de la synthèse vocale.
- Vérifications de qualité : ktlint, detekt, Android Lint, Kover (70 % minimum sur `core:nlu`).
- GitHub Actions : vérifications à chaque pull request, publication de l'APK signé sur tag `vX.Y.Z`.
- Modèles d'issues (bug, idée, compatibilité d'autoradio) et de pull request, Dependabot.
- Documentation : README, CONTRIBUTING, code de conduite, sécurité, cahier des charges, décisions d'architecture, kit du logo.
