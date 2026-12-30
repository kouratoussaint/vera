# Vera Mobile

Vera Mobile est l'appli Android du téléphone, compagnon de Vera. Ce n'est pas un assistant vocal : elle servira à **voir** les données de Vera depuis le téléphone, même loin de la voiture, et à **régler** Vera. La liaison est directe, en Bluetooth, chiffrée, sans internet ni serveur ([ADR 0041](adr/0041-vera-mobile-liaison.md)).

## Lots

| Lot | Contenu | Critère | État |
| --- | --- | --- | --- |
| M0 Liaison | Canal de test des deux côtés, association par QR code, échange chiffré, mesures, cohabitation avec la musique et les appels | 20 liaisons sur 20 sur l'autoradio, musique Bluetooth jamais coupée | À l'essai (Vera 0.67, Vera Mobile 0.1) |
| Association (protocole 2) | Écran « Téléphones associés » de la maquette 11 : tuile des Réglages, 3 téléphones au plus, QR code de 2 min, code à 6 chiffres confirmé, un seul canal ([ADR 0042](adr/0042-vera-mobile-association.md)) | 20 associations sur 20 ; refus en roulant, après expiration, au 4ᵉ téléphone | Fait côté Vera (0.69) ; côté téléphone : discussion Dev Vera Mobile |
| Données (protocole 3) | Copie des données de Vera sur le téléphone : `pull`, `snapshot`, `delta`, `synced` ; positions seulement avec l'accord des deux côtés ([ADR 0043](adr/0043-vera-mobile-donnees.md)) | Données identiques des deux côtés après un trajet (empreintes) | Fait côté Vera (0.70) ; côté téléphone : lot M1 |
| Changements (protocole 4) | Plein, entretien, intervalle, contrôles, échéance, réglage de la liste blanche ; `change`/`ack`, registre, application à l'arrêt, « Reçu des téléphones » ([ADR 0044](adr/0044-vera-mobile-changements.md)) | Un plein reçu en roulant n'est appliqué qu'à l'arrêt, une seule fois | Fait côté Vera (0.71) ; côté téléphone : lot M2 |
| Sauvegarde (protocole 5) | Copie de la sauvegarde chiffrée de Vera sur le téléphone, en morceaux de 128 Kio avec reprise ; le téléphone peut la rendre à Vera pour la restaurer ([ADR 0045](adr/0045-vera-mobile-sauvegarde.md)) | Sauvegarde restaurable depuis la copie du téléphone | Fait côté Vera (0.72) ; côté téléphone : lot M3 |
| Bluetooth coupé (0.73) | Si un téléphone est associé et que le Bluetooth de l'autoradio reste coupé une minute, Vera propose de l'allumer (une fois par jour, réglable dans Annonces de Vera) ; bandeau « Bluetooth coupé » et bouton « Activer » dans Téléphones associés | Le téléphone se relie après « Vera, allume le Bluetooth » | Fait côté Vera (0.73) |
| Boîtier OBD en Wi-Fi (0.74) | Sur l'autoradio, le Wi-Fi du boîtier OBD tombait quand Vera Mobile se reliait, et l'inverse (même puce radio pour le Wi-Fi et le Bluetooth intégrés). Pendant la liaison avec un boîtier en Wi-Fi : Wi-Fi tenu éveillé, envoi vers le téléphone par tranches de 2 Kio espacées de 15 ms, journal des pertes du Wi-Fi et des liaisons Bluetooth | Le Wi-Fi du boîtier tient pendant une liaison de Vera Mobile | À essayer (0.74) ; sinon, règle de priorité à décider |
| Copie dans la sauvegarde (0.75, ADR 0046) | Entrée `vera-mobile/copie.json` (`PhoneCopy.full`, sans positions) dans chaque sauvegarde, pour le lot M4 (lecture à distance par Google Drive) ; ignorée par la restauration de Vera | Vera Mobile affiche les données depuis la sauvegarde Drive | Fait côté Vera (0.75) |
| Ceinture (1.1.2) | Rappel de la ceinture après la salutation du démarrage (Vera 1.1.0). Vera 1.1.2 envoie `ceinture` dans `announcements` et accepte le changement `announce.ceinture` (booléen) ; protocole 6 inchangé. Vera Mobile ne montre la ligne que si Vera envoie la clé | Le rappel coupé sur le téléphone n'est plus dit au démarrage suivant | Fait côté Vera (1.1.2), demandé à Vera Mobile ([demande](demandes/2026-12-30-ceinture-vera-mobile.md)) |
| M1 Lecture | Synchronisation de Vera vers le téléphone ; tableau de bord, Suivi, Carburant, Trajets, Moteur | Données identiques des deux côtés après un trajet | |
| M2 Saisie et réglages | Pleins, entretiens, échéances, réglages ; file d'attente appliquée à l'arrêt | Un plein saisi au téléphone apparaît dans Vera à l'arrêt, jamais en roulant | |
| M3 Pratique | Rappels en notification, rapport PDF, copie de la sauvegarde, liste des téléphones associés | Rappel le bon jour, PDF lisible, sauvegarde restaurable | |
| M4 Option | Lecture à distance par la sauvegarde Google Drive | À décider | |

## Essai du lot M0

1. Installer l'APK de Vera (`vera-0.67.0-signe-….apk`) sur l'autoradio, par-dessus, et celui de Vera Mobile (`vera-mobile-0.1.0-signe-….apk`) sur le téléphone. Les deux sont dans l'artefact « vera-apk-signe » de l'action « APK signé de test ».
2. Sur l'autoradio : Réglages › **Téléphones associés** › « Associer un téléphone » (depuis Vera 0.69 ; avant : Réglages › Diagnostic). Un QR code s'affiche, valable 2 minutes.
3. Sur le téléphone : Vera Mobile › « Associer à Vera », autoriser « Appareils à proximité » (Bluetooth) et l'appareil photo, viser le QR code. « Associée : la liaison chiffrée marche » doit s'afficher, et le téléphone apparaît dans la liste de Vera.
   - Si le téléphone ne trouve pas l'autoradio : sur Vera, toucher « Rendre l'autoradio visible », puis réessayer « Tester une liaison ».
   - Si Android demande d'appairer les appareils : accepter des deux côtés (canal « appairé » du lot M0 ; Vera 0.69 n'écoute plus que le canal ouvert).
   - Depuis Vera 0.69 (protocole 2), un code à 6 chiffres s'affiche des deux côtés : s'il est le même, toucher « Oui, associer » sur l'autoradio. Il faut Vera Mobile au protocole 2.
4. Mettre de la musique du téléphone sur l'autoradio en Bluetooth, puis Vera Mobile › **« Essai de 20 liaisons »** (environ une minute). Écouter : la musique ne doit pas couper.
5. Résultat attendu : « Critère du lot M0 atteint : 20 liaisons sur 20 », la ligne « musique Bluetooth en lecture, aucune coupure · appels reliés », et la même ligne « Téléphone : Essai de liaison : 20/20 · … » dans le journal de Vera. « Partager le résultat » envoie le détail (temps de chaque liaison, canal, aller-retour, débit).
6. Passer ensuite un appel pour vérifier que le mains libres marche toujours, puis cocher les trois essais « v0.67 » dans Réglages › Diagnostic › Essais sur l'autoradio et envoyer le rapport d'essai.

## Ce qui passe sur la liaison

Au lot M0 : le nom du téléphone, la version de chaque appli, si la voiture roule, des messages de mesure (données aléatoires renvoyées telles quelles) et le bilan de l'essai. Aucune donnée de la voiture ni du conducteur.
