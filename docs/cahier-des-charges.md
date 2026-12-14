# Cahier des charges de Vera (résumé)

Vera est une assistante vocale en français, entièrement hors ligne, installée sur l'autoradio Android d'une voiture personnelle. Elle démarre avec le véhicule, salue le conducteur selon le moment de la journée, surveille la vitesse et répond à la voix. Ce fichier résume le cahier des charges validé le 9 décembre 2026.

## Objectifs

- Accueillir le conducteur à chaque démarrage, sans action de sa part.
- Alerter le conducteur dès qu'il dépasse la vitesse limite qu'il a choisie.
- Donner des informations et exécuter des ordres à la voix, sans quitter la route des yeux.
- Tenir le suivi du véhicule (entretien, échéances, carburant) et le rappeler au bon moment.
- Fonctionner à 100 % sans connexion internet.
- Publier un code propre, documenté et facile à installer sur d'autres autoradios.

## Périmètre fonctionnel

| ID | Fonctionnalité | Priorité | Version |
| --- | --- | --- | --- |
| F01 | Démarrage automatique au démarrage de l'autoradio et au réveil de l'écran | Must | v0.1 |
| F02 | Salutation selon l'heure, avec prénom, date et heure | Must | v0.1 |
| F03 | Synthèse vocale française hors ligne, musique baissée pendant la réponse | Must | v0.1 |
| F13 | Alerte de dépassement de vitesse, avec au moins 2 seuils configurables | Must | v0.2 |
| F04 | Reconnaissance vocale française hors ligne | Must | v0.3 |
| F05 | Commandes de base : heure, date, répéter, se taire, aide, changer de seuil de vitesse | Must | v0.3 |
| F06 | Activation par un gros bouton à l'écran, et par la commande au volant si l'autoradio la transmet | Must | v0.3 |
| F07 | Mot de réveil « Vera » | Should | v0.4 |
| F08 | Carnet d'entretien à la voix, rappels par kilométrage ou par date | Should | v0.5 |
| F09 | Échéances administratives : assurance, visite technique | Should | v0.5 |
| F10 | Suivi du carburant et calcul de la consommation | Could | v0.6 |
| F11 | Lecture OBD-II (codes défaut, température moteur) via boîtier ELM327 Bluetooth | Could | v0.7 |
| F12 | Petites conversations scriptées : encouragements, salutations de fin de trajet | Could | v0.7 |
| F14 | Trois thèmes au choix : Aurore (par défaut), Carbone, Harmattan | Should | v0.8 |

### Détail de F13, alerte de vitesse

Valeurs par défaut proposées, toutes modifiables :

- **Source** : GPS de l'autoradio (sans internet) ; vitesse OBD-II en complément à partir de la v0.7.
- **Seuils** : au moins 2 profils nommés, par exemple « Ville » 50 km/h et « Route » 90 km/h ; un troisième possible (« Autoroute »).
- **Changement de profil** : bouton à l'écran dès la v0.2, à la voix (« Vera, mode ville ») dès la v0.3.
- **Déclenchement** : vitesse au-dessus du seuil plus une tolérance de 3 km/h, pendant plus de 3 secondes.
- **Alerte** : phrase courte (« Attention, 97 pour une limite de 90 »), vitesse affichée en ambre puis en rouge, rappel toutes les 30 secondes tant que le dépassement dure.
- **Retour sous la limite** : l'alerte s'arrête sans message.

### Hors périmètre de la v1.0

- Conversation libre par modèle de langage (2 Go de RAM ne suffisent pas).
- Langues locales (mooré, dioula) : pas de modèle vocal hors ligne fiable aujourd'hui.
- Détection automatique des limitations (panneaux, cartes) : envisageable après la v1.0 avec OpenStreetMap hors ligne.
- Appels, SMS, navigation GPS et toute fonction qui exige internet.

### Lanceur (v0.14, ADR 0014)

Vera peut devenir l'écran d'accueil de l'autoradio, sur option (désactivée par défaut) et dans la même appli. D'après les maquettes Lanceur* du Labo :

- Accueil propre à chaque thème : bloc Vera (salutation, vitesse, micro), bloc média (source en cours, titre, artiste, avancement, commandes), bloc de droite (navigation et véhicule), huit raccourcis et barre du bas (Accueil, Navigation, Vera, Musique ou Radio, Applis).
- Toutes les applis de l'autoradio, avec recherche et filtres (En roulant, Musique et vidéo, Voiture, Outils) ; un appui long met une appli en raccourci.
- Personnaliser l'accueil : contenu des blocs et des raccourcis 1 à 7, thème, mot de réveil, retour à l'accueil après 30 s d'arrêt sur une autre appli, applis peu utilisées masquées, musique gardée en lecture au retour sur l'accueil (active par défaut, v0.15.1), retour au lanceur d'origine.
- Le bloc média lit les sessions média d'Android grâce à l'« accès aux notifications », accordé par le conducteur ; pour un lecteur sans session (v0.21), seuls le titre et le texte de la notification des lecteurs de musique ou de radio sont lus ; rien n'est enregistré.

## Exigences non fonctionnelles

| Domaine | Exigence | Cible |
| --- | --- | --- |
| Hors ligne | Toutes les fonctions marchent sans connexion, aucune donnée envoyée | 100 % |
| Réactivité | Délai entre le contact et la salutation | < 15 s après réveil, < 60 s après démarrage à froid |
| Réactivité | Délai entre la fin d'une phrase et le début de la réponse | < 2 s |
| Réactivité | Délai entre la fin de la tolérance de vitesse et l'alerte vocale | < 2 s |
| Ressources | Mémoire utilisée, modèle vocal chargé | < 300 Mo |
| Ressources | Taille de l'APK, modèle vocal inclus | < 80 Mo |
| Sécurité routière | Aucune manipulation de l'écran nécessaire en roulant | Réponse < 15 s de parole |
| Sécurité routière | L'alerte de vitesse passe avant toute autre réponse | Priorité absolue |
| Confidentialité | Aucun enregistrement audio ni trajet GPS conservé | Aucun fichier audio ni historique de positions |
| Fiabilité | Redémarrage seul après un arrêt forcé | 0 plantage bloquant |
| Compatibilité | Android 8.0 et plus, ARM 32 et 64 bits | API 26+, armeabi-v7a et arm64-v8a |
| Lisibilité | Thème sombre, écran 1280 × 800 | Boutons ≥ 64 dp, texte ≥ 20 sp ; exception : les petits libellés des maquettes du Labo (14 à 16 sp) sur les écrans consultés à l'arrêt (ADR 0013). Ce qui se lit en roulant garde les grandes tailles. |

## Matériel

- **Autoradio de référence** : UIS8141E 4 cœurs 1,3 GHz, 2 Go de RAM, 32 Go, écran 1280 × 800. Affiche « Android 12 », mais le build `OPM2.171019.012` correspond à Android 8.1 (API 27). Accepte les lanceurs tiers.
- **Développement** : téléphone Android en paysage ; l'autoradio valide chaque version.

## Jalons et critères d'acceptation

| Version | Contenu | Critère d'acceptation |
| --- | --- | --- |
| v0.0 Cadrage | Dépôt, CI, normes | Une pull request de test passe toute la CI |
| v0.1 Accueil | F01 à F03 | Salutation dans les 15 s après le contact, 10 démarrages sur 10 |
| v0.2 Vitesse | F13 | Sur 5 trajets tests : alerte à chaque dépassement des 2 seuils, aucune sous le seuil |
| v0.3 Écoute | F04 à F06 | ≥ 80 % de 50 phrases test comprises, moteur tournant |
| v0.4 Réveil | F07 | ≥ 90 % des « Vera » détectés, ≤ 1 faux réveil par heure |
| v0.5 Suivi | F08, F09 | Rappels au bon kilométrage et à la bonne date sur un scénario de test |
| v0.6 Carburant | F10 | Consommation identique au calcul manuel sur 5 pleins |
| v0.7 OBD-II | F11, F12 | Codes défaut lus et expliqués avec un boîtier ELM327 réel |
| v0.8 Thèmes | F14 | Les 3 thèmes appliqués à tous les écrans, lisibles sur l'autoradio de jour et de nuit |
| v1.0 Publique | Stabilisation, F32, F33 | 2 semaines d'usage quotidien sans plantage, README complet |
| v1.1 Véhicule | F15 à F18, F20, F21, F24 à F28, F34 | Fiche du véhicule remplie par l'OBD en moins d'une minute sur l'autoradio de référence |
| v1.2 Pro | F19, F22, F23, F29 à F31 | Rapport garagiste et sauvegarde restaurée sur un second appareil |

### Évolutions validées pour après la v0.8

Issues du Labo Vera (9 décembre 2026) et validées par le porteur du projet. Toutes fonctionnent sans internet.

| ID | Fonctionnalité | Source | Priorité | Version |
| --- | --- | --- | --- | --- |
| F15 | Assistant de premier démarrage : lecture du VIN, du protocole, du carburant et des capteurs disponibles par l'OBD | OBD | Must | v1.1 |
| F16 | Décodage du VIN hors ligne : constructeur, pays, année modèle (table locale) | Local | Should | v1.1 |
| F17 | Compléter la fiche à la voix (« le compteur affiche 148 320 ») | Voix | Should | v1.1 |
| F18 | Kilométrage lu par l'OBD quand la voiture le fournit, sinon GPS recalé au plein | OBD + GPS | Could | v1.1 |
| F19 | Plusieurs véhicules et conducteurs : profils, seuils et carnets séparés | Local | Could | v1.2 |
| F20 | Import et export de la fiche par QR code ou fichier | Local | Should | v1.1 |
| F21 | Données moteur complétées : charge et consommation instantanée | OBD | Should | v1.1 |
| F22 | Score de santé du véhicule sur 100, calculé au démarrage | Local | Could | v1.2 |
| F23 | Éco-conduite : accélérations et freinages brusques, conseil en fin de trajet | GPS + OBD | Could | v1.2 |
| F24 | Surveillance de la batterie : alerte sous 12 V à l'arrêt ou 13,2 V moteur tournant | OBD | Should | v1.1 |
| F25 | Vitesse OBD en renfort du GPS (ville, tunnels, démarrage) | OBD | Should | v1.1 |
| F26 | Bilan de fin de trajet complété : consommation et coût en F CFA, sans garder les positions | GPS + OBD | Should | v1.1 |
| F27 | Mode conduite : écran simplifié au-dessus de 10 km/h | GPS | Should | v1.1 |
| F28 | Variante jour et nuit automatique de chaque thème (soleil calculé hors ligne) | GPS | Could | v1.1 |
| F29 | Rapport pour le garagiste : carnet, codes et kilométrage en PDF ou QR code | Local | Should | v1.2 |
| F30 | Sauvegarde automatique chiffrée sur clé USB ou carte SD | Local | Should | v1.2 |
| F31 | Écran de veille horloge à l'arrêt | Local | Could | v1.2 |
| F32 | Journal de diagnostic exportable pour les tickets GitHub | Local | Must | v1.0 |
| F33 | Mise à jour par clé USB, signature vérifiée | Local | Could | v1.0 |
| F34 | Assistant de compatibilité au premier lancement : micro, son, GPS, Bluetooth, commande au volant | Local | Should | v1.1 |
| F35 | Mode conversation : écoute relancée après chaque réponse jusqu'à « c'est terminé » ou au bouton Terminer, veille après 5 min de silence | Local | Should | v0.15 |
| F36 | Sons de Vera : sept signaux courts (ouverture, à toi, pas compris, fin, alerte, rappel, problème), activés, discrets ou coupés ; musique atténuée ; plus doux la nuit | Local | Should | v0.16 |
| F37 | Voix réglable : vitesse de 0,9 à 1,2, voix française hors ligne au choix, voix plus douce de 22 h à 6 h | Local | Should | v0.16 |
| F39 | Applis à la voix : « ouvre la radio », « mets la navigation », « retour à l'accueil », « ouvre <nom de l'appli> » | Local | Should | v0.17 |
| F40 | Musique à la voix : « suivant », « précédent », « pause », « mets la musique », « qu'est-ce qui joue ? » | Local | Should | v0.17 |
| F41 | Suite de conversation : « et maintenant ? », « encore » reprennent le sujet précédent ; « et demain ? » | Local | Could | v0.17 |
| F42 | Alerte de carburant bas : réservoir sous 15 % ou autonomie sous 50 km (OBD), une fois par réservoir | Local | Should | v0.17 |
| F43 | Appui long sur la touche voix du volant : fin de la conversation ; première pause proposée après 1 h 30 de nuit (22 h à 6 h) | Local | Could | v0.17 |
| F44 | Finitions d'interface : Réglages au style de Personnaliser l'accueil, fenêtres de choix au thème (lignes de 64 dp), retour visuel au toucher partout, icônes d'applis inconnues en pastille, variantes de jour à 4,5:1 au moins | Local | Should | v0.18 |
| F45 | Carnet de trajets : chaque trajet de plus de 3 km noté à l'arrivée (date, heure, durée, distance, carburant mesuré ou estimé, coût), sans position, gardé 13 mois ; bilan de la semaine et du mois à l'écran et à la voix (« mes trajets ») | Local | Should | v0.19 |
| F46 | Écrans sans maquette dans la direction artistique commune (ADR 0016) : écoute, mode conduite, alerte de vitesse, Vitesse, Suivi, Carburant, carnet de trajets | Local | Should | v0.20 |
| F70 | PDF partout et boîtier CAN : chaque envoi qui peut l'être existe en PDF (carnet de trajets, rapport d'essai, relevé CAN ; rapport garagiste déjà en PDF ; la sauvegarde reste chiffrée), choix du format à l'écran, PDF par défaut à la voix ; écran « Boîtier CAN » en lecture seule (module 7 des autoradios FYT : valeurs, changements, clim lue par codes génériques à confirmer) et relevé à envoyer | Local | Must | v0.48 |
| F69 | Sauvegarde Google Drive : la sauvegarde chiffrée par le mot de passe envoyée une fois par jour sur le Drive du conducteur (7 gardées) quand internet est autorisé ; liaison par code tapé sur le téléphone (flux OAuth des appareils à saisie limitée, portée `drive.file`) ; jeton de renouvellement chiffré par le coffre d'Android, hors sauvegardes ; restauration depuis Drive ; déliaison avec révocation | Local | Must | v0.47 |
| F68 | Internet en option et distribution : réglage « Internet » coupé par défaut, un seul passage contrôlé (HTTPS, services nommés) ; mises à jour par internet depuis GitHub (canaux stable et essai, recherche quotidienne, même vérification de signature que par clé) ; retour à la version précédente guidé ; publication automatique sur le canal essai à chaque version, promotion en stable après 3 jours sans problème signalé ; guide du conducteur d'une page (appli et PDF) ; fiche d'installation FYT ; liste des autoradios compatibles ; page de présentation ; modèle de ticket « Problème sur l'autoradio » ; éditeur FasoSoft | Local | Must | v0.46 |
| F67 | Premier démarrage et confiance : démarrage guidé en 5 étapes (écran d'accueil, autorisations expliquées, micro, OBD, véhicule), autorisations demandées à l'étape où elles servent, page « Tes données » (ce qui est gardé, jamais gardé, autorisations) et « Tout effacer », vérification du mot de passe de sauvegarde tous les 30 jours, licences et « Quoi de neuf » dans l'appli, version et nouveautés dans Mise à jour, aucune saisie au clavier au-dessus de 10 km/h, kilométrage du compteur aussi en miles | Local | Must | v0.45 |
| F66 | Écrans finis : écoute en grands sous-titres avec suggestions à toucher, jauge d'usure par entretien et « Fait » seul bouton (la ligne se touche pour régler), courbe de consommation, prix moyen du litre et coût du mois, « Modifier » un plein, suppression rattrapable 5 s (« Annuler ») pour les pleins et les trajets, bilan du mois et envoi du carnet par période, cartes santé touchables, « Essayer le signal », états vides utiles, contrôle 7:1 et descriptions étendus à tous les écrans | Local | Must | v0.44 |
| F65 | Navigation unique : un seul accueil (le lanceur), barre de 5 entrées partout (Accueil, Vera, Voiture, Applis, Réglages), écran Voiture en 8 tuiles, Réglages en 6 tuiles + Avancé, mode conduite sur tous les écrans, textes de 16 points au moins, pastilles d'état agrandies, transitions de 180 ms | Local | Must | v0.43 |
| F64 | Voix sobre : dialogue à deux tours (Qui ? Où ? Quel niveau ?), confirmation des actions à risque, contact incertain, doute entre deux commandes, « annule » pendant 10 s, mesure de la compréhension, interruption à la voix (essai) ; sans limite de mots | Local | Must | v0.42 |
| F63 | Stabilité et diagnostic : 30 essais sur l'autoradio à cocher (écran Essais, à la voix), rapport d'essai par Bluetooth ou clé, compteur de plantages et de démarrages, pastille « À vérifier » sur l'accueil et le lanceur, relance du moteur de synthèse bloqué | Local | Must | v0.40 |
| F62 | Faire taire Vera : bouton « Arrête de parler » sur tous les écrans pendant qu'elle parle, touche voix du volant pendant qu'elle parle ; réglage « Annoncer les appels entrants » (actif par défaut) dans Son et à la voix | Local | Must | v0.39 |
| F61 | Alerte de vitesse : signal en boucle dès le dépassement, arrêté au retour sous le seuil ou au bout de 45 s en ville, 1 min sur route, 1 min 30 sur autoroute ; ensuite rappel réglable de 5 en 5 et de 1 en 1 (5 à 180 s) | Local | Must | v0.38 |
| F60 | Appels entrants annoncés à voix haute (nom du répertoire, sinon numéro) ; radio (station ou fréquence) et musique du téléphone (titre, artiste, avancement) dans le bloc musique, par le service FYT, avec suivant et précédent | Local | Should | v0.37 |
| F59 | Conversation de tous les jours : blagues, proverbes, bonne nuit, ennui, faim, chaleur, bouchons, stress, compliments, excuses, fêtes, météo (sans internet), saluts en mooré et en dioula | Local | Could | v0.36 |
| F58 | Moteur et infos du jour à la voix : régime, niveau du réservoir, températures extérieure et d'admission, charge, consommation instantanée, bilan du moteur (OBD) ; jours fériés du Burkina (loi du 9 janvier 2026), comptes à rebours jusqu'à une date ou une fête, jour d'une date, numéro de semaine, calculs | Local | Should | v0.35 |
| F57 | Téléphone et navigation à la voix : appeler un contact du répertoire (gardé en mémoire seulement) ou un numéro dicté par paires, rappeler, décrocher, raccrocher, refuser ; itinéraire vers une ville du Burkina, un lieu nommé (maison, bureau…) ou un service proche (station, pharmacie, vulcanisateur…) par l'appli de navigation | Local | Must | v0.34 |
| F56 | Réglages de l'autoradio à la voix : volume (plus, moins, niveau, sourdine), radio (fréquence dite, stations, recherche), source (radio, téléphone, clé), luminosité, Wi-Fi, Bluetooth ; service système FYT `com.syu.ms`, repli Android | Local | Must | v0.33 |
| F55 | Lecteur de l'autoradio FYT (com.syu.music) : titre, artiste, avancement et commandes dans le bloc musique, reçus comme le lanceur d'origine quand Vera est le lanceur par défaut | Local | Must | v0.32 |
| F54 | Fond d'écran réglable (aucun, image du thème, photo du conducteur) et fonds de Carbone et d'Harmattan | Local | Could | v0.31 |
| F53 | Bluetooth : envoi du rapport, du carnet et de la sauvegarde (repli sur la clé USB), réception d'une mise à jour ou d'une sauvegarde, envoi à la voix | Local | Should | v0.30 |
| F52 | Carnet de trajets complet : tous les trajets dès 100 m, fin au contact coupé, regroupement par jour, tris, ~~trajets pro ou perso~~ (retiré en v0.77, ADR 0047), arrêts courts regroupés, graphique du mois ; v0.77 : détail à gauche, jours repliables, Voir sur Maps | Local | Must | v0.29 |
| F51 | Saisies à la voix : date d'une échéance, plein (litres, montant), entretien fait avec son kilométrage | Local | Should | v0.28 |
| F50 | Fonctions de l'appli à la voix : échéances, prochain entretien d'une pièce, ouverture des écrans, réglages (jour, nuit, sons, voix, texte, mode conduite), bilans (autonomie, dernier trajet, trajets du jour, échéances du mois), aide de l'écran ouvert | Local | Must | v0.27 |
| F49 | Fond d'écran d'Aurore : image de ciel (aurore la nuit, aube le jour) sous un fondu, blocs en verre fumé dense | Local | Could | v0.26 |
| F48 | Thèmes de jour lisibles en plein soleil (P1 « Clair renforcé », ADR 0018) : couleurs renforcées, cartes opaques à bordure de 2 dp, graisses plus fortes, icônes plus épaisses, états en pastilles pleines, contraste d'au moins 7:1 | Local | Must | v0.25 |
| F47 | Compréhension souple (ADR 0017) : mots-clés d'une commande dans n'importe quel ordre, un mot mal reconnu toléré à partir de trois mots-clés, jamais pour une phrase négative | Local | Should | v0.23 |
| F38 | Animations utiles : orbe à trois états (écoute, réflexion, parole) et transitions courtes, rien de décoratif au-dessus de 10 km/h | Local | Could | v0.16 |

## Identité

- **Nom et mot de réveil** : Vera. Voix féminine, tutoiement, phrases courtes.
- **Logo** : « Poignées » (proposition D du Labo, v0.24) : volant à jante, deux poignées à 9 h et 3 h et trois branches, traversé d'une onde vocale de 7 barres ; cyan `#22D3EE` et blanc cassé sur bleu nuit `#0E1116`. Logo, palette, typographie : [docs/brand](brand/README.md).
- **Direction artistique des écrans** : trois thèmes (ADR 0008). Aurore par défaut : fond nuit profonde, cyan pour l'action ; Carbone : noir mat, ambre ; Harmattan : brun terre, terracotta. Dans tous : ambre ou jaune pour ce qui approche, rouge pour le danger, zones tactiles ≥ 64 dp.
