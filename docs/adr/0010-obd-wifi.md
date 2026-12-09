# 0010 — Boîtier OBD-II en Wi-Fi

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

Le boîtier ELM327 du porteur du projet n'a pas de Bluetooth : il crée son propre réseau Wi-Fi (souvent « WiFi_OBDII », adresse 192.168.0.10, port 35000) et parle le même protocole ELM327 sur une connexion TCP. Ouvrir une connexion réseau demande à Android l'autorisation `INTERNET`, que Vera n'avait jamais demandée (ADR 0001 : tout hors ligne).

## Décision

- Deuxième liaison possible, au choix sur l'écran Moteur : Bluetooth (ADR 0007) ou Wi-Fi. Le protocole (`feature:obd`) ne change pas ; seule la liaison diffère.
- En Wi-Fi, Vera n'accepte que des adresses de réseau local (10.x, 172.16 à 172.31.x, 192.168.x), vérifiées dans `WifiAddress`. L'autorisation `INTERNET` ne sert qu'à joindre le boîtier ; aucune autre connexion n'est ouverte.
- Adresse laissée vide : Vera essaie l'adresse choisie, puis les adresses courantes des boîtiers du marché (192.168.0.10:35000, 192.168.0.123:35000, 192.168.1.10:35000, 192.168.0.74:23).
- La connexion est liée au réseau Wi-Fi, même s'il n'a pas internet : sinon un téléphone l'enverrait par les données mobiles.

## Conséquences

- L'autoradio connecté au Wi-Fi du boîtier ne peut pas être connecté à un autre Wi-Fi en même temps ; ça ne gêne pas Vera, qui fonctionne hors ligne.
- La liste des autorisations affiche désormais l'accès réseau : le README et la page de l'appli doivent préciser qu'il ne sert qu'au boîtier.
- L'ADR 0001 reste vraie : aucune donnée ne quitte l'appareil vers internet.
