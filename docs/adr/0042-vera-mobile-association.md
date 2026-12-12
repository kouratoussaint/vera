# 0042 — Vera Mobile : association d'après la maquette 11 (protocole 2)

- **Statut** : Acceptée (Vera v0.69 ; côté téléphone : discussion Dev Vera Mobile)
- **Date** : 2026-12-12
- **Complète** : [0041](0041-vera-mobile-liaison.md)

## Contexte

Le lot M0 (ADR 0041) a validé une liaison Bluetooth chiffrée, avec un QR code sans durée de validité et un écran de test rangé dans Diagnostic. La planche 11 « VeraTelephones » du Labo dessine l'écran définitif côté autoradio : tuile dans les Réglages, trois téléphones au plus, QR code de 2 minutes avec compte à rebours, confirmation d'un code avant d'enregistrer, « Retirer » confirmé, messages en haut de l'écran. Le développement est désormais partagé : cette discussion (Dev Vera Auto) fait `app/`, `app/phone/` et `core:sync`, et tient seule le document commun du protocole ; la discussion Dev Vera Mobile fait `mobile/`.

## Décision

- **Protocole 2** (`SyncProtocol.VERSION = 2`) ; un téléphone du protocole 1 est refusé avec le motif « version ».
- **Un seul UUID** : le canal « ouvert » `5f1c2a6e-7a0b-4d3e-9c41-56657261310a` (RFCOMM sans appairage Android). Vera n'écoute plus le canal « appairé » (`…310b`) ; la constante reste dans `core:sync` pour l'appli du téléphone tant qu'elle s'en sert. Choix fait avant l'essai de l'autoradio (« pas encore essayé ») : la sécurité vient du secret du QR code, du chiffrement et du code à 6 chiffres, pas de l'appairage d'Android. Si l'essai montre que l'autoradio refuse le canal ouvert, on reviendra au canal appairé, seul.
- **QR code** : `vera://associer?v=2&id=…&s=…&exp=…&nom=…&bt=…&btn=…`. `exp` est la fin de validité (secondes depuis 1970), 2 minutes après l'affichage ; sans `exp`, le code est refusé. Vera refuse aussi une liaison d'association arrivée après `exp` (motif « expire »).
- **Code à 6 chiffres** : HKDF-SHA256 du secret, sel = nonce du téléphone + nonce de Vera, info `vera-mobile code`, 4 octets lus en entier non signé, modulo 1 000 000, sur 6 chiffres (affiché « 482 913 »). Il change à chaque liaison, comme les clés de séance, qui restent neuves à chaque liaison.
- **Messages** : `welcome` porte `pairing` (vrai à la première liaison d'un QR code) ; puis `confirm` (téléphone → Vera, le code que le téléphone affiche) et `paired` (Vera → téléphone, `accepted` et le motif : `non`, `code`, `roule`, `delai`). L'association n'est enregistrée qu'après « Oui, associer » sur l'autoradio ; un code différent est refusé sans demander au conducteur.
- **Refus avant les clés** (`refused`) : `expire`, `roule` (la voiture roule), `complet` (trois téléphones déjà), en plus de `version` et `inconnu`.
- **Règles côté Vera** (`phone/PairingRules`) : association à 10 km/h au plus (comme la saisie au clavier), trois téléphones au plus ; un téléphone déjà associé se relie toujours, en lecture seule en roulant. Si la voiture se met à rouler, le QR code affiché est annulé et une association en cours est refusée (« Association annulée : la voiture roule »). 2 minutes au plus pour confirmer, 90 s pour la réponse du conducteur.
- **Écran** : `PhonesActivity` d'après la planche 11 ; tuile « Téléphones associés » dans le hub des Réglages, qui passe à dix tuiles sur deux rangées de cinq (elle quitte Diagnostic). « Retirer » efface le secret et coupe aussitôt la liaison du téléphone. Messages en haut qui partent en glissant vers la droite. Trois sons ajoutés : association faite, refus ou code expiré, fenêtre de confirmation.
- **Voix** : « associe mon téléphone » ouvre l'écran avec le QR code affiché, à l'arrêt seulement ; « téléphones associés » ouvre l'écran.
- **Journal** : association affichée, confirmée, non confirmée (motif), retirée ; jamais le nom du téléphone ni le code.

## Conséquences

- Vera Mobile 0.1 (protocole 1) ne se relie plus à Vera 0.69 : l'appli du téléphone doit passer au protocole 2 (lire `exp`, afficher le code, envoyer `confirm`, lire `paired`). C'est le lot de la discussion Dev Vera Mobile ; `PairingFlow.phone` lui donne le côté téléphone, testé.
- Le panneau « Reçu des téléphones » reste vide jusqu'au protocole « données ».
- Le texte du QR code dit qu'aucun appairage Bluetooth n'est demandé (la maquette parlait d'accepter l'appairage, ce qui ne vaut que pour le canal appairé).
