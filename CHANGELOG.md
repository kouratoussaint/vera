# Journal des modifications

Format : [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) · versionnage [sémantique](https://semver.org/lang/fr/).

## [Non publié]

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
