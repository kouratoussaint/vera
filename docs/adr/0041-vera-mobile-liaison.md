# 0041 — Vera Mobile : liaison Bluetooth directe et chiffrée (lot M0)

- **Statut** : Acceptée (lot M0, essai de liaison) ; complétée par [0042](0042-vera-mobile-association.md) (protocole 2 : un seul canal, QR code de 2 min, code à 6 chiffres, écran dans les Réglages) ; les lots M1 à M4 la compléteront
- **Date** : 2026-12-12 (Vera v0.67, Vera Mobile v0.1)

## Contexte

Le porteur veut une appli Android pour son téléphone, compagnon de Vera, qui ne soit pas un assistant vocal : voir les données de Vera, même loin de la voiture, et la régler depuis le téléphone. Le cadrage a été validé au Labo le 12 déc. 2026 (doc `claude/vera-mobile-cadrage.md` du projet). Constat du porteur : sur l'autoradio, le Bluetooth passe par Android, et l'envoi comme la réception de fichiers marchent. Le Wi-Fi reste réservé au boîtier OBD. Internet est coupé par défaut (ADR 0027).

## Décision

- **Même dépôt** : module d'appli `mobile` (`com.fasosoft.vera.mobile`, minSdk 26, targetSdk 34, version propre `vera.mobile.versionName`) et module pur Kotlin `core:sync`, partagé par les deux applis et testé sans Android.
- **Liaison** : Bluetooth classique, RFCOMM. Vera écoute sur deux canaux, chacun avec son UUID : « ouvert » (`listenUsingInsecureRfcommWithServiceRecord`, sans appairage Android), essayé d'abord par le téléphone, et « appairé » (`listenUsingRfcommWithServiceRecord`), en repli. Le canal qui a marché passe en tête la fois suivante. Le lot M0 dira sur l'autoradio lequel tient le mieux.
- **Association par QR code** : Réglages › Diagnostic › Téléphones associés › « Associer un téléphone ». Le QR code (`vera://associer?v=1&id=…&s=…&nom=…&bt=…&btn=…`) contient un identifiant d'association (8 octets), un secret aléatoire de 32 octets, le nom de Vera, et l'adresse Bluetooth de l'autoradio si Android la donne (sinon son nom Bluetooth, que le téléphone cherche). Un seul QR code en attente à la fois.
- **Chiffrement** : poignée de main en clair (`hello` avec le nonce du téléphone, `challenge` avec celui de Vera), puis deux clés de séance par HKDF-SHA256 du secret et des deux nonces (une par sens, neuves à chaque connexion). Chaque trame est chiffrée en AES-256-GCM ; le nonce est fait du sens et d'un compteur ; une trame rejouée, dans le désordre ou modifiée est refusée. Le premier message chiffré du téléphone (`auth`) prouve qu'il a le secret ; la réponse de Vera (`welcome`) prouve qu'elle l'a aussi. Un téléphone inconnu ou retiré est refusé.
- **Côté Vera** : `phone/PairedPhones` (secrets chiffrés par le coffre d'Android, fichier `vera_telephones` exclu des sauvegardes), `PhoneServer` démarré par `VeraService` seulement si un téléphone est associé (l'écoute reprend seule quand le Bluetooth revient), `PhoneSession` (deux liaisons à la fois au plus, 20 s pour la poignée de main, 5 min par liaison, 500 messages par liaison), écran `PhonesActivity`. Journal, zone `TELEPHONE` : liaisons établies et refusées, compte rendu d'essai du téléphone, sans aucune donnée du conducteur.
- **En roulant** : `welcome` dit si la voiture roule (au-dessus de 10 km/h, comme la saisie au clavier). À partir du lot M2, les réglages venus du téléphone ne s'appliqueront qu'à l'arrêt.
- **Lot M0** : aucune donnée de la voiture n'est échangée. Le téléphone mesure : temps de connexion, aller-retour, débit (messages de 16 Ko renvoyés par Vera), et la cohabitation avec la musique (A2DP) et les appels (HFP) du téléphone. L'« Essai de 20 liaisons » envoie son bilan à Vera, qui l'écrit au journal. Critère : 20 liaisons sur 20 sur l'autoradio, musique Bluetooth jamais coupée.
- **Distribution** : l'APK signé de Vera Mobile (même clé de publication) est joint à l'artefact `vera-apk-signe`, mais pas publié dans Releases, où les mises à jour de Vera ne cherchent que l'APK de Vera.

## Conséquences

- Pas d'internet ni de serveur : rien ne passe par un service en ligne.
- Une Vera restaurée d'une sauvegarde ne connaît plus les téléphones : il faut les associer de nouveau (voulu, le secret reste propre à l'autoradio).
- L'écran « Téléphones associés » est dans Diagnostic tant que la liaison est en essai ; il pourra rejoindre une tuile des Réglages au lot M3 (liste des téléphones associés).
- Questions ouvertes pour l'essai : le canal « ouvert » est-il accepté par l'autoradio sans dialogue d'appairage ? L'adresse Bluetooth est-elle lisible (sinon recherche par le nom, autoradio visible 2 min) ? La musique coupe-t-elle pendant l'ouverture d'une liaison ?
