# Journal des modifications

Format : [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) · versionnage [sémantique](https://semver.org/lang/fr/).

## [Non publié]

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
