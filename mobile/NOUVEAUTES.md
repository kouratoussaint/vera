# Vera Mobile — notes de version

Vera Mobile, l'appli du téléphone compagnon de Vera, a sa propre version (`vera.mobile.versionName` dans `gradle.properties`). Les nouveautés de Vera (l'appli de l'autoradio) sont dans `app/src/main/assets/nouveautes.txt`.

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
