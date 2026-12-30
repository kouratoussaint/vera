# Vera Mobile — notes de version

Vera Mobile, l'appli du téléphone compagnon de Vera, a sa propre version (`vera.mobile.versionName` dans `gradle.properties`). Les nouveautés de Vera (l'appli de l'autoradio) sont dans `app/src/main/assets/nouveautes.txt`.

## 0.22.4 — Ceinture au démarrage

Demande de Dev Vera Auto du 30 déc. 2026 (`docs/demandes/2026-12-30-ceinture-vera-mobile.md`) :

- Le rappel de la ceinture, que Vera dit juste après la salutation du démarrage, se règle dans Vera › Annonces : nouvelle ligne « Ceinture au démarrage », en tête, comme sur l'autoradio.
- La ligne n'apparaît que si Vera l'envoie (Vera 1.1.2 et après) ; une Vera plus ancienne ne connaît pas ce réglage et le refuserait.
- Le changement part sous la forme `announce.ceinture`, et Vera l'applique à l'arrêt, comme les autres annonces.

## 0.22.3 — Rapport plus net

D'après le rapport pour le garagiste du 21 déc. (Corolla, 201 250 km) :

- Les lettres du PDF sont régulièrement espacées : à la petite taille du texte, leur place était arrondie au point près (« renseign er », « refroidissemen t »), et un PDF copié perdait ses espaces.
- Les entretiens jamais notés tiennent sur une ligne, « Pas encore notés : vidange, filtre à air… », au lieu de « fait jamais noté ; prochain à renseigner » répété pour chacun.
- Un entretien noté se lit « Vidange : dernière fois le 10 sept. 2026, à 144 560 km ; à refaire dans 1 240 km », suivi des fois d'avant tirées de l'historique de Vera 0.82 (trois au plus).
- Les papiers et les pleins portent l'année : « Assurance : expire le 24 juil. 2027, dans 7 mois », « Plein du 14 déc. 2026 ».
- La consommation mesurée par Vera sur les trajets s'ajoute à celle calculée entre deux pleins, quand Vera l'a enregistrée.

## 0.22.2 — Sans le réservoir Toyota

- L'essai du réservoir lu au tableau de bord des Toyota (0.21) est retiré : la Corolla 2014 n'y a pas répondu (enregistrement du 16 déc., 12 h 15), et le porteur l'a abandonné. Le téléphone ne lui envoie plus ces demandes ; la tuile reste « Injection · correction longue » sur la Corolla, comme avant 0.21.

## 0.22.1 — Liste des valeurs du boîtier redemandée

D'après l'enregistrement du 16 déc. (9 h 03 – 9 h 16, 4,3 km) : la réponse de la voiture à la liste des valeurs qu'elle fournit s'était perdue à la liaison, et le téléphone n'a lu que la vitesse, le régime, le liquide et la batterie pendant tout le trajet (charge, consommation et air d'admission vides, réservoir Toyota jamais essayé).

- La liste est demandée jusqu'à trois fois à la liaison, puis, si elle manque encore, toutes les quinze lectures, et tout reprend dès qu'elle arrive (valeurs, tuiles, réservoir Toyota).

## 0.22.0 — Historique des entretiens

Validé sur la planche 27 du canevas « Vera Mobile — maquettes » (15 déc.). Il faut Vera 0.82 pour l'historique complet (demande 4) ; avec une Vera plus ancienne, seulement la dernière fois, comme avant.

- **Suivi › un entretien** : l'historique montre chaque fois où il a été fait (date, kilométrage, avec l'année si ce n'est pas celle-ci), l'écart avec la fois d'avant (« 9 612 km et 5 mois après la précédente ») et, dès deux fois, la moyenne en titre (« faite 4 fois · en moyenne tous les 9 604 km et 6 mois »). Les « fait » encore en attente restent en tête, en ambre.
- **Bilan du mois** : les entretiens faits viennent de l'historique, donc toutes les fois du mois, et plus seulement la dernière.

## 0.21.0 — Réservoir Toyota (essai)

Validé sur la planche 28 du canevas « Vera Mobile — maquettes » (15 déc.).

- **Boîtier OBD** : le téléphone demande aussi le niveau du réservoir au tableau de bord, comme on le fait sur les Toyota (la Corolla ne le donne pas en standard). Essayé une fois à la liaison ; si la voiture répond, la tuile « Réservoir » revient (en litres, « Toyota ») à la place de la correction d'injection, la valeur est relue environ une fois par minute et ajoutée au CSV (`reservoir_toyota_l`). Si elle ne répond pas, rien ne change.
- C'est un essai : litres = valeur ÷ 2, d'après une Toyota récente. À confirmer en comparant avec la jauge de la Corolla (un CSV suffit).

## 0.20.0 — Widgets

Validé sur la planche 28 du canevas « Vera Mobile — maquettes » (15 déc.).

- **Deux widgets pour l'écran d'accueil du téléphone** (appui long sur l'écran d'accueil › Widgets › Vera Mobile) : le petit montre le kilométrage et l'échéance la plus pressante ; le large ajoute le carburant, la consommation moyenne et l'heure des données de Vera.
- Ils lisent la copie du téléphone, sans liaison : mis à jour après chaque synchronisation (ou lecture sur Google Drive) et chaque matin. Échéance proche en ambre, dépassée en rouge, comme sur l'accueil. Les toucher ouvre l'appli.
- Après « Oublier cette Vera », ils disent « Associe Vera dans l'appli ».

## 0.19.0 — Chercher dans les trajets, alerte de consommation

Validé sur la planche 27 du canevas « Vera Mobile — maquettes » (15 déc.). Il faut toujours Vera 0.80 ou plus.

- **Chercher dans les trajets** : un champ en haut de Trajets. Un jour (« 14 déc. », « 14/12 », « lundi », « novembre 2026 »), une heure de départ (« 18 h »), une distance (« 50 km » : 50 km et plus), dans n'importe quel ordre ; et les pastilles « 50 km et plus », « Note basse » (6 ou moins), « Le soir » (après 19 h), « Ce mois ». Les trajets trouvés, rangés par jour, avec leur total (km, temps au volant, note) ; tout effacé, le carnet revient.
- **Alerte de consommation** : dès deux pleins mesurés dans le mois, si la consommation dépasse de 15 % celle des trois mois d'avant, une carte ambre en haut de Carburant (avec des pistes à regarder, jamais un diagnostic) et une notification une fois par mois, qui ouvre Carburant.
- Réglages › Cette appli › « Alerte de consommation » pour la couper.

## 0.18.0 — Bilans et confort

Validé sur les planches 25 et 26 du canevas « Vera Mobile — maquettes » (15 déc.). Il faut toujours Vera 0.80 ou plus.

- **Bilan du mois** : une carte sur l'accueil (« Bilan de décembre » : km et trajets, L/100, dépense), qui s'ouvre aussi depuis « Ce mois-ci » dans Trajets. Distance, trajets, temps au volant, note, pleins, litres, dépense et consommation, comparés au mois d'avant (vert : mieux, ambre : plus cher), et les entretiens faits dans le mois. Les flèches changent de mois. Tout est calculé sur le téléphone.
- **Exporter en CSV** : les trajets ou les pleins, du mois ou de tout le carnet, avec « Enregistrer sur le téléphone » et « Partager ». Séparateur « ; » et virgule décimale pour un tableur ; jamais de positions. Depuis le bilan ou Réglages › Sauvegarde et données.
- **Tirer vers le bas** sur Accueil, Suivi, Carburant et Trajets synchronise (« Relâche pour synchroniser »).
- **Aide et premiers pas** et **Confidentialité** dans Réglages › À propos : quatre étapes, les questions qui reviennent, et ce qui reste sur le téléphone, ce que voit Google Drive, ce qui passe entre le téléphone et Vera.
- **Fenêtres de l'appli** à la place de celles d'Android : « Oublier cette Vera ? » (ce qui est effacé, ce qui reste, bouton rouge) et « Licences ».
- **TalkBack** : les chiffres du bilan sont lus avec leur sens (« Distance : 612 kilomètres »), et un essai vérifie que chaque élément touchable des nouvelles fenêtres a un nom et une taille suffisante.

## 0.17.0 — « Oublier » aussi sur Vera

Il faut Vera 0.80 ou plus (protocole 6, demande 3 livrée par Dev Vera Auto).

- **« Oublier cette Vera »** : si Vera est à portée, le téléphone se relie un instant et lui demande de le retirer de sa liste, comme « Retirer » dans Téléphones associés (place libérée, changements en attente abandonnés). Puis il efface tout comme avant, que Vera ait répondu ou non.
- Message à l'arrivée sur l'association : « Vera a retiré ce téléphone », ou « Retire-le aussi de Vera (Téléphones associés) » si elle n'a pas pu répondre (hors de portée, Bluetooth désactivé…).
- Même chose depuis l'essai de la liaison. Le texte de confirmation le dit.

## 0.16.0 — Ma voiture d'après Vera

Validé sur la planche 24 du canevas « Vera Mobile — maquettes » (15 déc.). **Il faut Vera 0.80 ou plus** : construit avec le `core:sync` de Vera 0.80, le téléphone parle le protocole 6 (demande 3), qu'une Vera 0.79 refuse ; mettre Vera à jour d'abord. Vera garde la voiture depuis 0.78 ; si une version plus ancienne a été vue, tout reste sur le téléphone comme avant.

- **Ma voiture** : marque, modèle et année, en plus du dessin et de la couleur. Avec Vera 0.78 et plus, ils sont gardés par Vera : « Enregistrer » les lui envoie à la prochaine liaison, et Vera les applique voiture à l'arrêt. Un changement fait sur l'autoradio arrive sur le téléphone à la synchronisation suivante.
- Le dessin « Automatique » suit la marque et le modèle de Vera, sinon le nom du véhicule, sinon c'est une berline. La carrosserie et la couleur gardées par Vera passent avant celles du téléphone ; si Vera n'en a pas encore, celles du téléphone lui sont envoyées au premier « Enregistrer ».
- Tant que Vera n'a pas appliqué un changement, il s'affiche en ambre : sur la ligne « Ma voiture », sous la voiture de l'accueil (« Attend la voiture à l'arrêt ») et dans le bandeau des changements en attente.
- **Réglages** : « Ma voiture » passe dans le groupe « Vera · réglages de l'autoradio » et affiche le modèle et la couleur (« Corolla · Blanc »).
- La photo de la voiture reste sur le téléphone et passe toujours avant le dessin.
- Le téléphone retient la version de Vera à chaque liaison ; « Oublier cette Vera » l'efface aussi.

## 0.15.0 — Sécurité

Sans verrou de l'appli (écarté par le porteur le 15 déc.).

- **Mot de passe de sauvegarde** : « Retenir le mot de passe » n'est plus coché par défaut quand on lit une sauvegarde sur Google Drive. On peut toujours le cocher.
- **« Oublier cette Vera »** efface aussi Google Drive de ce téléphone : compte relié, mot de passe retenu et historique, en plus de la liaison, de la copie des données, des changements en attente et de la copie de la sauvegarde. Le texte de confirmation le dit. Réglages et l'essai de la liaison oublient de la même façon.
- **Copie des données de Vera chiffrée** sur le téléphone (AES-256-GCM, clé gardée par le coffre d'Android). Une copie d'avant 0.15 se relit et se chiffre à la synchronisation suivante.
- **Rappels** : le nom du papier en titre et sa date dans le texte, toujours, y compris le jour même (« Expire aujourd'hui, le 15 déc. ») ; visibles en entier sur l'écran verrouillé.
- Demande 3 écrite pour Dev Vera Auto : que Vera retire de son côté un téléphone qu'on oublie.

## 0.14.0 — Carnet repliable, pleins par mois, réglages rangés, outils sur l'accueil

Validé sur les planches 22 et 23 du canevas « Vera Mobile — maquettes » (15 déc.).

- **Trajets** : tout le carnet, et plus seulement les 14 derniers jours. Il se replie par mois, par semaine ou par jour (boutons en haut). Chaque partie repliée garde ses totaux : trajets, temps au volant, note, kilomètres. Le mois, la semaine et le jour en cours sont ouverts la première fois ; ensuite, le niveau choisi et ce qui est ouvert sont gardés. Une partie n'est préparée qu'à son ouverture, pour rester fluide avec des milliers de trajets.
- La carte du haut résume **ce mois-ci** (km, nombre de trajets, temps au volant, note) ; plus de pastilles Pro ni Perso (Vera ne les donne plus depuis la 0.77).
- **Carburant** : tous les pleins, rangés par mois repliables, avec litres, dépense et consommation du mois.
- **Réglages rangés** en six groupes : Liaison (avec l'essai de la liaison), Outils (boîtier OBD, moteur et clim, rapport), Vera (réglages de l'autoradio), Sauvegarde et données (sauvegarde, Google Drive, lieux des trajets), Cette appli, À propos. « Oublier cette Vera » est à part, en rouge, en bas. Une icône différente par ligne. La copie automatique de la sauvegarde se règle dans la fenêtre de la sauvegarde. « Prénom et véhicule » affiche aussi le modèle (« Awa · Corolla »).
- **Accueil** : rangée « Outils » avec Boîtier, Moteur, Rapport et Sauvegarde, chacun avec un mot utile (liaison du boîtier, température du liquide, date de la dernière copie).
- Lignes de pleins et de trajets à hauteur minimale (grands caractères du téléphone) ; apostrophes typographiques partout.

## 0.13.0 — Icônes dans Suivi, Carburant et Trajets

- **Suivi** : chaque entretien a son icône d'après son nom (vidange, freins, courroie, filtre à air, pneus, batterie, bougies, clim…), comme chaque papier (assurance, visite technique, permis, carte grise) et chaque contrôle de la semaine (pneus, huile, refroidissement, lave-glace, feux). Les échéances de l'accueil prennent les mêmes icônes.
- **Carburant** : icônes sur les trois chiffres (moyenne, ce mois, le litre), sur les titres et devant chaque plein (sablier pour un plein en attente).
- **Trajets** : icônes sur les titres et devant chaque trajet. La semaine dit le nombre de trajets et le temps au volant à la place de la part pro (plus de pro ni perso depuis Vera 0.77).
- 10 icônes dessinées en plus, au même trait : pneu, frein, courroie, permis, assurance, visite technique, lave-glace, feux, pièces, horloge.

## 0.12.0 — Enregistrer sur le téléphone, icônes, Ma voiture

Validé sur les planches 17 à 21 du canevas « Vera Mobile — maquettes » (lot 0.12).

- **Enregistrer sur le téléphone** : le rapport pour le garagiste (PDF), la copie de la sauvegarde de Vera et les enregistrements du boîtier (CSV) s'ouvrent dans une fenêtre qui montre le fichier, avec « Enregistrer sur le téléphone » et « Partager ». Enregistrer ouvre la fenêtre d'Android sur Téléchargements, nom du fichier déjà proposé ; aucune autorisation à donner, et le fichier reste même si l'appli est désinstallée. La sauvegarde garde « Rendre à Vera ».
- **Icônes** : 27 nouvelles icônes au même trait que les autres (valeurs du boîtier, familles de « Toutes les valeurs », fichiers, boîtier Wi-Fi ou Bluetooth, Ma voiture). Elles illustrent les cartes de l'accueil, les échéances (vidange, assurance, visite technique…), les tuiles et les familles de l'écran Boîtier OBD, les enregistrements et les réglages.
- **La voiture de l'accueil** est dessinée d'après le modèle du véhicule de Vera : l'appli reconnaît le modèle dans le nom (« Toyota Corolla LE 2014 » → berline) grâce à une table de plus de 200 modèles, sans internet, et choisit l'une des 7 silhouettes (berline, citadine, SUV, pick-up, break, monospace, utilitaire). Modèle inconnu : berline. Ce sont des silhouettes génériques, pas le dessin exact d'un constructeur.
- **Ma voiture** (Réglages › Cette appli, ou toucher la voiture de l'accueil) : dessin automatique ou choisi, 8 couleurs (blanc par défaut), ou une photo de ta voiture, qui reste sur le téléphone et remplace le dessin à l'accueil.

## 0.11.0 — Boîtier OBD : un relevé par seconde, tuiles et CSV adaptés à la voiture

D'après le trajet du 14 décembre sur la Corolla (22 min, 5,2 km, 8,0 L/100) : un relevé toutes les 2,1 s, car le boîtier Wi-Fi met 0,27 s par question.

- **Cadence** : ce qui change en une seconde (vitesse, régime, charge, débit d'essence ou d'air) est lu à chaque relevé ; ce qui bouge lentement (liquide, air d'admission, réservoir, air extérieur, batterie) une fois toutes les 5 lectures, la dernière valeur restant valable entre deux. 4 questions par relevé au lieu de 7 : environ un relevé par seconde avec ce boîtier.
- **Tuiles adaptées** : une tuile que la voiture ne remplit jamais cède sa place à une valeur qu'elle fournit (huile, correction d'injection, catalyseur, tension du calculateur…). Sur la Corolla, « Réservoir » devient « Injection · correction longue ».
- **CSV** : les colonnes que la voiture ne fournit pas (réservoir, air extérieur sur la Corolla) ne sont plus écrites. Les anciens fichiers restent lisibles.
- **Compteur plein** : « 255 ou plus » pour un compteur au maximum (démarrages à chaud depuis l'effacement des codes, par exemple).
- **Arrêt automatique** : l'enregistrement s'arrête tout seul une minute après l'arrêt du moteur, s'il a tourné pendant l'enregistrement (un essai commencé moteur arrêté continue). L'écran l'indique : « Enregistrement arrêté tout seul à … ».

## 0.10.1 — Boîtier OBD : cadence et valeurs perdues (premier essai sur la Corolla)

D'après l'enregistrement du 13 décembre (5 minutes, contact mis, moteur arrêté, boîtier Wi-Fi) : un relevé toutes les 1,7 s au lieu d'une seconde, et 6 à 11 % de valeurs perdues (régime, charge, vitesse, liquide, consommation).

- Une valeur que la voiture fournit mais dont la réponse se perd est redemandée une fois aussitôt.
- Si le boîtier le comprend, chaque demande annonce « une seule réponse attendue » : il répond sans attendre d'autres calculateurs.
- Les autres valeurs de « Toutes les valeurs » ne sont lues à tour de rôle que si la liste est ouverte à l'écran ; sinon seules les 8 valeurs principales et celles marquées d'un point rouge sont lues, pour tenir la cadence.
- À l'écran, une valeur perdue une fois garde la précédente au lieu d'afficher « non lu » ; le CSV, lui, garde la case vide.
- Les textes disent « environ un relevé par seconde selon le boîtier ».

## 0.10.0 — Toutes les valeurs du boîtier OBD

- Écran Boîtier OBD › **Toutes les valeurs** : tout ce que la voiture fournit parmi les 77 valeurs OBD-II normalisées que Vera Mobile sait lire, rangées par famille (moteur, air, carburant, dépollution, compteurs), en français et avec leur unité : avance à l'allumage, papillon, pédale, pressions, corrections d'injection, sondes à oxygène, richesse, catalyseur, huile, couple, compteurs depuis l'effacement des codes, compteur kilométrique… La voiture dit elle-même lesquelles elle fournit ; hors liaison, la liste de la dernière voiture lue reste affichée.
- Le **point rouge** d'une valeur l'ajoute aux enregistrements : une colonne de plus dans le CSV. Ces valeurs sont lues à chaque seconde ; les autres à tour de rôle (toute la liste se renouvelle en quelques secondes) pour garder un relevé par seconde. Un choix fait pendant un enregistrement compte pour le suivant.
- Correctif : un échec immédiat de connexion au boîtier pouvait empêcher les connexions suivantes jusqu'au redémarrage de l'appli.
- Les valeurs propres à Toyota (hors norme) ne sont pas encore lues : elles demandent un essai sur la voiture.
- Lecture à distance (Google Drive, 0.7) : avec Vera 0.75 ou plus, la sauvegarde contient la copie pour le téléphone (demande 1 livrée par Dev Vera Auto) ; « Lire la dernière sauvegarde » met donc à jour l'accueil, le suivi, le carburant et les trajets.

## 0.9.0 — Boîtier OBD lu directement par le téléphone

- Nouvel écran **Boîtier OBD** (Moteur et clim › « Lire le boîtier directement », ou Réglages › Pratique › Boîtier OBD) : le téléphone se relie lui-même au boîtier ELM327, **en Wi-Fi ou en Bluetooth au choix**, sans passer par Vera.
  - Wi-Fi : relier d'abord le téléphone au Wi-Fi du boîtier ; adresse 192.168.0.10:35000 par défaut, modifiable (adresses du réseau local seulement, jamais internet). La liaison passe par ce Wi-Fi même s'il n'a pas internet.
  - Bluetooth : choisir le boîtier parmi les appareils associés au téléphone (ceux qui ressemblent à un boîtier OBD en tête) ; boîtiers Bluetooth classiques (SPP), pas les boîtiers « basse consommation » seuls.
- Valeurs en direct, une par seconde : vitesse, régime, liquide de refroidissement, batterie, consommation (L/100 en roulant, L/h à l'arrêt), réservoir, charge moteur, air d'admission. « Contact coupé ? » si le boîtier répond mais pas la voiture ; elle est attendue.
- « Lire les codes » : codes enregistrés et en attente, expliqués en français, voyant moteur.
- **Enregistrer les relevés** : un relevé par seconde dans un fichier CSV (point-virgule, virgule décimale), sans aucune position ; durée, distance, consommation moyenne et vitesse maxi pour chacun ; « Partager le fichier » ou « Supprimer ». 30 enregistrements au plus, gardés sur le téléphone seulement (ni Vera ni les sauvegardes).
- Relié, l'écran reste allumé ; un service au premier plan (notification « Boîtier OBD relié ») garde la lecture et l'enregistrement écran éteint ou dans une autre appli.
- Le boîtier ne parle qu'à un appareil à la fois : quand Vera l'utilise, le téléphone ne peut pas s'y relier.
- Nouvelles autorisations : état du réseau (trouver le Wi-Fi du boîtier) et service au premier plan « appareil connecté ».

## 0.8.1 — « Bluetooth désactivé »

- L'appli dit « Bluetooth désactivé » (pastille, bandeau de l'accueil, échec de l'association, essai de liaison) au lieu de « éteint » ou « coupé », et « Active le Bluetooth » pour le remettre. Rien d'autre ne change.

## 0.8.0 — Mode nuit, synchroniser depuis l'accueil, Bluetooth éteint

- Réglages › Cette appli › Mode nuit : « Automatique, comme le téléphone » (par défaut), « Toujours nuit » ou « Toujours jour ». Enregistré, l'appli se redessine aussitôt ; tous les écrans le suivent (association, moteur et clim, saisies). Le thème de Vera sur l'autoradio ne change pas.
- Accueil : la pastille d'état en haut à droite se touche pour synchroniser. Une petite icône y remplace le point, prend la couleur de l'état et tourne pendant la recherche de Vera.
- Bluetooth désactivé détecté : pastille « Bluetooth éteint » (« Bluetooth désactivé » depuis 0.8.1), bandeau de l'accueil avec « Activer le Bluetooth » (fenêtre d'Android pour l'allumer), bouton « Activer » dans Réglages › Liaison. Rallumé (par l'appli ou ailleurs), Vera est cherchée aussitôt ; éteint pendant que l'appli est ouverte, la pastille le dit tout de suite.
- Association : si le Bluetooth est éteint, Android propose de l'allumer avant de lire le QR code.
- Il faut toujours Vera 0.72 ou plus (protocole 5).

## 0.7.0 — Lot M4 « À distance » (Google Drive, facultatif)

- Réglages › Pratique › Google Drive (à distance) : loin de la voiture, Vera Mobile peut lire la dernière sauvegarde que Vera a mise sur ton Google Drive. On relie le compte comme sur Vera : un code à taper sur google.com/device (sur ce téléphone ou un autre), puis la fenêtre attend la réponse de Google.
- Portée `drive.file` : Google ne montre au téléphone que les sauvegardes créées par Vera. Elles sont téléchargées puis déchiffrées sur le téléphone avec le mot de passe de sauvegarde de Vera ; on peut garder ce mot de passe sur le téléphone (chiffré par le coffre d'Android) ou le taper à chaque lecture.
- La sauvegarde lue devient aussi la copie de la sauvegarde du téléphone (« Rendre à Vera »), si elle est plus récente.
- Les données de Vera (accueil, suivi, carburant, trajets) se mettent à jour depuis Drive quand la sauvegarde contient la copie pour le téléphone (`vera-mobile/copie.json`). Vera ne l'y met pas encore : c'est la demande 1 du document commun du protocole, adressée à Dev Vera Auto. D'ici là, l'appli garde la sauvegarde et dit « Mets Vera à jour pour lire ses données à distance ».
- Internet : nouvelle autorisation, utilisée seulement si on relie Google Drive, et seulement vers Google (oauth2.googleapis.com et www.googleapis.com, en HTTPS). « Délier Google Drive » retire l'accès chez Google et efface tout sur le téléphone.
- Mot de passe faux : l'appli le dit et oublie le mot de passe gardé. Une sauvegarde d'une Vera plus récente que le téléphone ne sait pas lire : l'appli demande de mettre Vera Mobile à jour.

## 0.6.0 — Lot M3 « Pratique » (protocole 5, avec Vera 0.72 ou plus)

- Copie de la sauvegarde de Vera sur le téléphone, une fois par jour à la synchronisation (Réglages › Pratique › Copie de la sauvegarde). Elle reste chiffrée par le mot de passe de sauvegarde de Vera : le téléphone la garde sans pouvoir la lire. Un envoi coupé reprend à la liaison suivante.
- Réglages › Sauvegarde de Vera : date et taille de la copie ; « Rendre à Vera » l'envoie à l'autoradio, qui la propose en notification (Vera demande le mot de passe et ne restaure jamais seule) ; « Partager le fichier » pour la garder ailleurs. Sans mot de passe choisi sur Vera, l'appli explique quoi faire.
- Rappels en notification (Réglages › Rappels sur ce téléphone) : papiers 30 jours, 7 jours, la veille et le jour même, puis une fois expirés ; entretiens quand Vera les dit proches, puis à faire ; contrôles de la semaine le week-end s'ils ne sont pas faits. Chaque rappel n'est montré qu'une fois ; vérifiés chaque jour vers 9 h et après chaque synchronisation ; toucher le rappel ouvre le Suivi. Sur Android 13 et plus, l'appli demande l'autorisation des notifications.
- Réglages › Rapport pour le garagiste : un PDF fait sur le téléphone à partir de la copie (véhicule, compteur, santé, codes défaut expliqués, entretiens, papiers, derniers pleins et consommation), à partager.
- Moteur et clim : les codes défaut sont expliqués en français, avec le même catalogue que Vera ; un code grave est signalé « à faire vérifier sans attendre ».
- Les lignes de réglages à interrupteur affichent leur explication.

## 0.5.0 — Lot M2 « Saisie et réglages » (protocole 4 ; il faut Vera 0.72 ou plus)

- On peut maintenant saisir sur le téléphone ; tout part vers Vera à la prochaine liaison, et Vera ne l'applique qu'à l'arrêt, une seule fois (Vera fait foi).
- Carburant › « Ajouter un plein » (maquette MobilePlein) : litres, montant, kilométrage, plein complet. Le plein apparaît « en attente » en tête de la liste.
- Suivi › Entretiens : touché, un entretien s'ouvre (maquette MobileEntretien) : usure, prochaine échéance, intervalle, dernière fois. « Marquer fait » (date et compteur) et « Échéance » (tous les … km ou … mois) s'ouvrent dans une fenêtre qui monte du bas.
- Suivi › Papiers : touché, un papier permet de changer son échéance ou de l'effacer.
- Suivi › Contrôles : les cinq contrôles de la semaine se cochent ; le dernier coché, « contrôles faits » part vers Vera.
- Réglages › Vera : thème, seuils de vitesse par profil (pas de 5 km/h), annonces, prénom et nom du véhicule. Une valeur qui attend Vera s'affiche en ambre.
- Bandeau « N changements en attente » (accueil, carburant, réglages) jusqu'à la réponse de Vera ; « Vera a appliqué N changements » quand c'est fait ; les refus de Vera s'affichent avec leur motif dans Réglages, et s'effacent.
- Chaque changement garde son identifiant jusqu'à un état définitif : renvoyé à chaque liaison, Vera ne l'applique jamais deux fois. Les valeurs impossibles sont refusées sur le téléphone avant l'envoi.
- Un entretien usé aux trois quarts s'affiche en ambre, comme sur les maquettes.
- Construite avec `core:sync` au protocole 5 (Vera 0.72) : l'appli l'annonce à la liaison, donc il faut Vera 0.72 ou plus sur l'autoradio (Vera 0.71 répond « Versions différentes »).

## 0.4.1 — Association corrigée sous Android 12 et moins (avec Vera 0.71.1 ou plus)

- Scanner le QR code de Vera faisait planter l'appli sur les téléphones sous Android 13 : la lecture du QR code (`core:sync`) utilisait un appel Java qui n'existe qu'à partir d'Android 13. Corrigé par Vera 0.71.1 ; Vera Mobile est reconstruite avec ce correctif.
- Nouveau garde-fou : un essai lit le code compilé de l'appli et de `core:sync` et refuse tout appel Java plus récent qu'Android 8 (liste des API du SDK Android).
- Vera Mobile parle maintenant le protocole 4 (celui de Vera 0.71) : il faut Vera 0.71 ou plus sur l'autoradio (Vera 0.70 répond « Versions différentes »). Rien ne change à l'écran ; la saisie depuis le téléphone arrive au lot M2.

## 0.4.0 — Lot M1 « Lecture » (protocole 3, avec Vera 0.70 ou plus)

- Vera Mobile passe au protocole 3 : à chaque liaison, elle copie les données de Vera sur le téléphone. Vera fait foi ; seul ce qui a changé repasse (empreintes), et la copie est vérifiée section par section.
- La copie reste sur le téléphone et se consulte sans liaison, même loin de la voiture. La pastille de l'en-tête dit depuis quand (« Synchronisé · 2 min ») ; hors de portée, le bandeau dit de quand datent les données.
- Accueil avec les vraies données : véhicule, kilométrage (km et miles), carburant et consommation moyenne, score de santé (mêmes règles que Vera), dernier trajet et sa note, codes défaut, prochaines échéances.
- Suivi en trois onglets : Entretiens avec leurs jauges d'usure, Papiers avec leurs pastilles d'échéance, Contrôles de la semaine et points à régler.
- Carburant : consommation moyenne (plein à plein), dépense du mois, prix moyen du litre, courbe des derniers pleins, liste des pleins.
- Trajets : la semaine (kilomètres, part pro, note moyenne), puis le carnet jour par jour (Aujourd'hui, Hier…), pro ou perso, note de conduite.
- Moteur et clim (depuis la carte « Codes défaut » ou Réglages) : liquide, batterie, charge, air d'admission, codes défaut et voyant, clim lue par le boîtier CAN. Lecture seule.
- Réglages › Lieux des trajets : le téléphone accepte les positions des trajets (non par défaut) ; elles ne sont copiées que si Vera l'autorise aussi.
- « Synchroniser » dans Réglages ; « Oublier cette Vera » efface aussi la copie.
- Avant la première copie : écran d'attente. Vera 0.69 et moins refuse Vera Mobile 0.4 (« Versions différentes ») : mettre Vera à jour d'abord.

## 0.3.1 — Bouton retour

- Le bouton retour (ou le geste retour) ramène à l'onglet précédent, dans l'ordre des visites ; d'un onglet ouvert directement, il ramène à l'accueil.
- Depuis l'accueil, un premier appui affiche « Appuie encore sur retour pour quitter » en haut ; un second appui dans les 2 secondes quitte l'appli.
- Pendant l'association : retour depuis le code à 6 chiffres ferme poliment la liaison et revient à « Associe ta Vera » ; retour depuis « Association impossible » revient aussi à cette page ; sur cette page, double appui pour quitter.
- L'essai de la liaison revient à Réglages.

## 0.3.0 — Lot M0b « Association à la maquette » (protocole 2, avec Vera 0.69 ou plus)

- Vera Mobile passe au protocole 2 : elle s'associe de nouveau à Vera 0.69 et plus. Vera Mobile 0.1 et 0.2 ne peuvent plus s'associer.
- Sans Vera associée, l'appli s'ouvre sur « Associe ta Vera » (maquette Main) : les trois étapes et « Scanner le QR code ».
- Un QR code de plus de 2 minutes est refusé avant toute liaison : « Le code a expiré (2 minutes). »
- Code à 6 chiffres : le téléphone l'affiche, on vérifie que l'autoradio montre le même, puis « Oui, c'est le même code ». Le conducteur accepte sur l'autoradio ; « Non, pas le même » abandonne l'association.
- « Vera associée » (coche verte, arpège, message en haut), ou « Association impossible » (maquette MobileEchec : secousse, son d'échec, raison et choses à vérifier) : code expiré, voiture qui roule, déjà 3 téléphones, refus sur Vera, codes différents, Vera introuvable, Bluetooth coupé, versions différentes.
- Le secret de l'association n'est enregistré qu'après le « Oui » de Vera.
- Un seul canal Bluetooth (sans appairage Android), comme le veut le protocole 2.
- À l'ouverture, l'appli vérifie que Vera répond. Hors de portée : pastille grise et bandeau ambre avec « Réessayer » (maquette MobileHorsPortee) ; toujours hors de portée : secousse et son d'échec ; reliée : son et message « Vera reliée ». Si Vera a retiré le téléphone : « Associer de nouveau ».
- Réglages : le nom de la Vera associée, « Vérifier » la liaison, « Oublier cette Vera ». L'essai de liaison (une ou vingt) ne fait plus l'association.
- Les chiffres de l'accueil restent d'exemple jusqu'à la synchronisation (lot M1, protocole 3).

## 0.2.0 — Interface des maquettes, en données d'exemple

- L'appli prend l'allure des maquettes du Labo : thème Aurore, de nuit ou de jour selon le téléphone, polices Sora et Inter.
- Barre du bas à cinq onglets (Accueil, Suivi, Carburant, Trajets, Réglages) ; la pastille glisse jusqu'à l'onglet choisi et l'écran arrive du côté de l'onglet.
- Accueil en données d'exemple (pastille « Données d'exemple ») : compteur qui défile, voiture qui entre puis flotte, cartes en cascade, jauge de carburant et anneau de santé qui se remplissent, prochaines échéances.
- Suivi, Carburant et Trajets montrent leur écran vide illustré, en attendant la synchronisation avec Vera (lot M1).
- Sons de l'appli synthétisés (toucher, onglet, fenêtre, réussite, synchronisation, association, échec) ; ils se coupent dans Réglages et se taisent en mode silencieux ou vibreur. Vibration légère sur les boutons principaux et à la réussite.
- Messages de confirmation en haut de l'écran : ils tombent, restent environ 2 s, puis partent en glissant vers la droite.
- Réglages › Animations, et l'option Android qui supprime les animations : tout devient instantané.
- Icônes au trait (grille de 24, trait de 1,9) et illustrations de la planche des icônes, en vecteurs.
- L'essai de liaison du lot M0 (association par QR code, une liaison ou vingt) est maintenant dans Réglages › Essai de la liaison.

## 0.1.0 — Lot M0 « Liaison » (avec Vera 0.67)

- Association à Vera par le QR code affiché sur l'autoradio, liaison Bluetooth directe et chiffrée, sans internet.
- « Tester une liaison » et « Essai de 20 liaisons », avec surveillance de la musique et des appels Bluetooth ; le bilan arrive aussi dans le journal de Vera.
