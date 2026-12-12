# Vera Mobile

Vera Mobile est l'appli Android du téléphone, compagnon de Vera. Ce n'est pas un assistant vocal : elle servira à **voir** les données de Vera depuis le téléphone, même loin de la voiture, et à **régler** Vera. La liaison est directe, en Bluetooth, chiffrée, sans internet ni serveur ([ADR 0041](adr/0041-vera-mobile-liaison.md)).

## Lots

| Lot | Contenu | Critère | État |
| --- | --- | --- | --- |
| M0 Liaison | Canal de test des deux côtés, association par QR code, échange chiffré, mesures, cohabitation avec la musique et les appels | 20 liaisons sur 20 sur l'autoradio, musique Bluetooth jamais coupée | À l'essai (Vera 0.67, Vera Mobile 0.1) |
| M1 Lecture | Synchronisation de Vera vers le téléphone ; tableau de bord, Suivi, Carburant, Trajets, Moteur | Données identiques des deux côtés après un trajet | |
| M2 Saisie et réglages | Pleins, entretiens, échéances, réglages ; file d'attente appliquée à l'arrêt | Un plein saisi au téléphone apparaît dans Vera à l'arrêt, jamais en roulant | |
| M3 Pratique | Rappels en notification, rapport PDF, copie de la sauvegarde, liste des téléphones associés | Rappel le bon jour, PDF lisible, sauvegarde restaurable | |
| M4 Option | Lecture à distance par la sauvegarde Google Drive | À décider | |

## Essai du lot M0

1. Installer l'APK de Vera (`vera-0.67.0-signe-….apk`) sur l'autoradio, par-dessus, et celui de Vera Mobile (`vera-mobile-0.1.0-signe-….apk`) sur le téléphone. Les deux sont dans l'artefact « vera-apk-signe » de l'action « APK signé de test ».
2. Sur l'autoradio : Réglages › Diagnostic › **Téléphones associés** › « Associer un téléphone ». Un QR code s'affiche.
3. Sur le téléphone : Vera Mobile › « Associer à Vera », autoriser « Appareils à proximité » (Bluetooth) et l'appareil photo, viser le QR code. « Associée : la liaison chiffrée marche » doit s'afficher, et le téléphone apparaît dans la liste de Vera.
   - Si le téléphone ne trouve pas l'autoradio : sur Vera, toucher « Rendre l'autoradio visible », puis réessayer « Tester une liaison ».
   - Si Android demande d'appairer les appareils : accepter des deux côtés (c'est le canal « appairé », en repli).
4. Mettre de la musique du téléphone sur l'autoradio en Bluetooth, puis Vera Mobile › **« Essai de 20 liaisons »** (environ une minute). Écouter : la musique ne doit pas couper.
5. Résultat attendu : « Critère du lot M0 atteint : 20 liaisons sur 20 », la ligne « musique Bluetooth en lecture, aucune coupure · appels reliés », et la même ligne « Téléphone : Essai de liaison : 20/20 · … » dans le journal de Vera. « Partager le résultat » envoie le détail (temps de chaque liaison, canal, aller-retour, débit).
6. Passer ensuite un appel pour vérifier que le mains libres marche toujours, puis cocher les trois essais « v0.67 » dans Réglages › Diagnostic › Essais sur l'autoradio et envoyer le rapport d'essai.

## Ce qui passe sur la liaison

Au lot M0 : le nom du téléphone, la version de chaque appli, si la voiture roule, des messages de mesure (données aléatoires renvoyées telles quelles) et le bilan de l'essai. Aucune donnée de la voiture ni du conducteur.
