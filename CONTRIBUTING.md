# Contribuer à Vera

Merci de ton intérêt ! Ce guide résume les règles du projet ; elles viennent du [cahier des charges](docs/cahier-des-charges.md).

## Principes non négociables

1. **Hors ligne** : aucune fonction ne dépend d'internet, aucune donnée n'est envoyée.
2. **Sécurité routière** : rien ne doit obliger à toucher l'écran en roulant ; les réponses vocales sont courtes.
3. **Matériel modeste** : tout doit tourner sur un autoradio Android 8.1 avec 2 Go de RAM.

## Branches et pull requests

- `main` est protégée : on n'y pousse jamais directement.
- Une branche courte par sujet : `feat/alerte-vitesse`, `fix/salutation-minuit`, `docs/readme`.
- Toute modification passe par une pull request relue, même quand on travaille seul (la liste de contrôle du modèle sert de relecture).

## Messages de commit

Format [Conventional Commits](https://www.conventionalcommits.org/fr/), en anglais :

```
feat(speed): add configurable speed profiles
fix(greeting): use "Bonsoir" after 18:00
docs: describe mock location testing
```

Types : `feat`, `fix`, `docs`, `refactor`, `test`, `chore`.

## Langues

- Code, noms et commits : **anglais**.
- Textes de l'appli, phrases de Vera, documentation : **français**.
- Aucun texte en dur dans le code : `strings.xml` pour l'interface, fichiers JSON pour les phrases et intentions.

## Qualité

Ces vérifications tournent dans la CI et bloquent la fusion en cas d'erreur. Lance-les avant de pousser :

```bash
./gradlew ktlintCheck detekt lint test koverVerify assembleDebug
```

- **Formatage** : ktlint (style Android Studio, lignes de 120 caractères). `./gradlew ktlintFormat` corrige l'essentiel.
- **Analyse statique** : detekt (`config/detekt/detekt.yml`) et Android Lint.
- **Tests** : tests unitaires obligatoires pour les intentions, la salutation et les calculs. Couverture minimale de 70 % sur `core:nlu` et les modules `feature:*` en Kotlin pur.
- **Documentation** : KDoc sur les classes publiques ; une fiche dans `docs/adr/` pour chaque décision d'architecture importante.

## Tester sur un appareil

- Au quotidien : un téléphone Android en paysage.
- Avant chaque version : l'autoradio de référence (UIS8141E, Android 8.1, 2 Go). Indique le modèle testé dans la pull request.

## Versions

Versionnage sémantique, défini par `vera.versionName` dans `gradle.properties`. Pousser un tag `vX.Y.Z` identique publie l'APK signé dans GitHub Releases. Pense à mettre à jour [CHANGELOG.md](CHANGELOG.md).

## Code de conduite

En participant, tu acceptes le [code de conduite](CODE_OF_CONDUCT.md).
