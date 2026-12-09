# Journal des modifications

Format : [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) · versionnage [sémantique](https://semver.org/lang/fr/).

## [Non publié]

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
