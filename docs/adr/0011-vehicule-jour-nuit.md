# 0011 — Fiche du véhicule, mode conduite et thèmes de jour

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

La v1.1 « Véhicule » ajoute une fiche du véhicule lue par l'OBD, des données moteur supplémentaires, un écran simplifié en roulant et une variante claire de chaque thème pour le plein soleil. Il faut le faire sans internet, sans garder de position et sans surcharger l'autoradio.

## Décision

- **Fiche** : lue au premier branchement du boîtier (VIN par le mode 09, protocole par `ATDPN`, carburant par le PID 01 51, PID pris en charge par les masques 01 00 à 01 A0, compteur par le PID 01 A6 s'il existe). Le VIN est décodé avec une table locale (constructeurs courants en Afrique de l'Ouest, pays, année modèle). La fiche est un petit JSON gardé dans les préférences, exporté en fichier ou en QR code (ZXing core, Apache 2.0) et importé depuis un fichier. Pas de lecture de QR code : il faudrait la caméra.
- **Relevés** : seuls les PID pris en charge sont demandés. La consommation instantanée vient du PID 01 5E, ou est estimée par le débit d'air (01 10) avec un mélange de 14,7 et 740 g/L.
- **Vitesse OBD** : prend le relais seulement quand le GPS ne capte pas, avec la même règle d'alerte.
- **Bilan de trajet** : litres mesurés par l'OBD pendant le trajet, sinon estimés par la consommation moyenne des pleins ; coût au prix du dernier plein, arrondi à 25 F.
- **Mode conduite** : écran simplifié à partir de 10 km/h, retour après 15 s sous 5 km/h ; désactivable dans Réglages.
- **Jour et nuit** : chaque thème a une variante claire (`Theme.Vera.<Thème>.Jour`) avec les mêmes rôles de couleur (ADR 0008). En automatique, elle s'applique entre le lever et le coucher du soleil, calculés par l'équation du lever du soleil à partir de la dernière position connue d'Android ; Vera ne l'enregistre pas. Sans position, Ouagadougou sert de référence.

## Conséquences

- L'APK grossit d'environ 550 ko (ZXing).
- Toute nouvelle couleur d'écran doit exister dans les six variantes (3 thèmes × jour et nuit).
- L'assistant de compatibilité (F34) affiche le code des touches reçues : il sert à ajouter les touches de volant propres à chaque autoradio.
