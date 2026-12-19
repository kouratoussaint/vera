# Passation : Dev Vera Mobile

> Document rédigé pour la discussion **Dev Vera Mobile** (Vera Mobile uniquement).
> Il résume l'état au lot **0.22.2** (dépôt à jour : `main` = 49b21b6).
> Source de vérité complémentaire : `claude/dev-vera-mobile--etat.md` dans le projet VERA.

## 1. Périmètre et règles

- Cette discussion développe **uniquement** `mobile/` (Vera Mobile, package `com.fasosoft.vera.mobile`) et la ligne `vera.mobile.versionName` dans `gradle.properties`.
- Dépôt : `kouratoussaint/vera`.
- **Ne pas toucher** : `app/`, `app/phone/`, `core:sync`, `core:support`, `feature:obd`, les ADR, le CHANGELOG de Vera, `docs/`, `.github/`, `site/`. La lecture seule est permise.
- Protocole partagé : `claude/commun--protocole-vera-mobile.md` (projet VERA) est **en lecture seule**, sauf la section « Demandes ». Le relire avant toute modification.
- Secrets : la clé de signature n'est jamais manipulée localement. Elle reste dans les secrets CI de GitHub.
- Tout fichier ou document écrit doit indiquer la discussion concernée.
- Vocabulaire imposé : « Bluetooth désactivé » / « Active le Bluetooth ».

## 2. Méthode de travail

- Une branche et une PR **par lot**, créées depuis `origin/main`.
- Fusionner sans demander une fois la CI verte.
- Contrôles locaux avant PR :
  `./gradlew --max-workers=2 -q :mobile:ktlintFormat :mobile:ktlintCheck :mobile:detekt :mobile:lintDebug :mobile:testDebugUnitTest`
  Compter les tests dans `mobile/build/test-results/testDebugUnitTest/*.xml`.
- Fusion : `gh api -X PUT repos/kouratoussaint/vera/pulls/N/merge -f merge_method=merge`.
  Une erreur 405 « Required status check … is expected » signifie que `main` a bougé : fusionner `origin/main` dans la branche, relancer les contrôles, pousser, attendre la CI, puis fusionner.
- Pousser : `git -c push.negotiate=true push -u origin <branche>` (le dépôt est cloné en shallow).
- APK : artefact `vera-apk-signe` du workflow « APK signé de test » sur `main`. Le vérifier avec
  `/opt/android-sdk/build-tools/36.0.0/apksigner verify --print-certs` (CN=Vera, O=Fasosoft, C=BF) et `aapt2 dump badging`. Le transmettre à l'utilisateur.
- À chaque lot : mettre à jour `mobile/NOUVEAUTES.md` et `claude/dev-vera-mobile--etat.md`, puis annoncer le lot suivant.
- **Maquettes d'abord** : présenter les maquettes (canvas) avant d'intégrer un nouvel écran ou un changement de mise en page. Un complément dans un style déjà validé peut être intégré directement.
- Canvas « Vera Mobile — maquettes » : slug `1a6e664f-5361-496f-bad0-b185f3fa8cb9`. Fichiers sous `project/`, index `canvas.json`. Publier avec `publish_files` en mode patch et le `base_version` courant.

## 3. Règles de code (detekt, ktlint, lint)

- Pas de nombres magiques : constantes, tables ou chaînes.
- Au plus 6 paramètres par fonction (les data classes sont exemptées).
- Au plus 2 `return` et 2 `throw` par fonction.
- Au plus 4 opérandes par condition.
- Au plus 10 fonctions par classe (11 déclenche `TooManyFunctions`).
- `LongMethod` : 60 lignes maximum. `CyclomaticComplexMethod` : complexité 15 maximum.
- Lignes de 120 caractères maximum, KDoc compris. Les tests suivent les mêmes règles.
- `AndroidApiTest` interdit les appels java/javax plus récents que l'API 26.
- Robolectric : `@GraphicsMode(NATIVE)`. Captures dans `app/build/outputs/roborazzi/` (ne pas modifier `app/`). Pas de Keystore dans les tests : `SecretPrefs` et `KeyBox` lèvent une exception.

## 4. Stack et protocole

- Gradle 9.9.3, AGP 9.5.3, Kotlin 2.5.0, compileSdk 36, targetSdk 34, minSdk 26. Vues avec viewBinding.
- `SyncProtocol.VERSION = 6` (Vera 0.80).
- Vera 0.78 : `VehicleLook`, `VehicleData` (make, model, year, body, color), liste blanche `vehicle.*`.
- Vera 0.80 : `forget` / `forgotten` (`ForgetSync.phone`).
- Vera 0.82 : `TaskData.history`, liste de `DoneData(date, km?)`, 20 entrées au maximum (`DoneHistory.MAX`). C'est la « demande 4 ».
- Version de Vera au dépôt : `vera.versionName=0.82.0`.

## 5. Lots livrés (tous dans `main`)

| Lot | PR / fusion | Contenu |
|---|---|---|
| 0.15.0 | #117 / 7acc569 | `Forget.kt` ; chiffrement des copies (`CopyCipher`, AES-256-GCM, format « VMC1 ») ; rappels avec le papier et la date ; tests de sécurité |
| 0.16.0 | #120 / e6fb99f | « Ma voiture d'après Vera » (`VeraCar`, `CarPrefs`, `CarLook`) ; `VeraVersion` ; `CarModelFields`. Exige Vera 0.80 |
| 0.17.0 | #122 / e5a25e7 | « Oublier » côté Vera (`PairingSession.forget`, `Forget.run`) ; `OublierTest` |
| 0.18.0 | #123 / 06c89ec | Bilans et confort (`MonthReport`, `BilanSheet`, `HomeBilan`) ; export CSV (`CsvExport`, séparateur `;`, virgule décimale) ; tirer pour synchroniser (`PullToSync`) ; Aide et Confidentialité (`InfoActivity`) |
| 0.19.0 | #124 / 1d15284 | Recherche de trajets (`TripSearch`, `TripSearchView`) ; alerte conso (`FuelAlerts`, préférence `alerte_conso`) |
| 0.20.0 | #125 / 46978f6 | Widgets petit et large (`widget/Widgets.kt`, `WidgetFacts`) |
| 0.21.0 | #126 / 4fbdad2 | Essai réservoir Toyota (retiré en 0.22.2) |
| 0.22.0 | #128 / cc3f80a | Historique des entretiens (`TaskHistory`) ; relié à Vera 0.82 |
| 0.22.1 | #130 / 47bc658 | Liste des PID OBD redemandée si la réponse se perd au branchement (`CarList` dans `scanner/Scanner.kt` : 3 essais, puis un nouvel essai toutes les 15 boucles) |
| 0.22.2 | #132 / 49b21b6 | **Réservoir Toyota retiré** (`ToyotaTank.kt` et `ToyotaTest.kt` supprimés). 129 tests. versionCode 2202 |

APK livré pour 0.22.2 : `vera-mobile-0.22.2-signe-49b21b6.apk` (signé et vérifié).

## 6. Décisions de l'utilisateur (à respecter)

- **Réservoir Toyota : abandonné.** Ne pas le reproposer.
- **Verrou d'application : retiré** (« c'est pas nécessaire »). Ne pas le reproposer.
- **Rappels** : ils indiquent le papier et la date. Ils ne sont pas discrets.
- L'utilisateur valide chaque étape (« oui », « intègre », « vasy ») : livrer par petits lots, annoncer le suivant, ne pas empiler.

## 7. Points ouverts

- Côté utilisateur, sans lot en cours : vérifier l'historique des entretiens dans la voiture avec Vera 0.82 ; vérifier le test « téléphone oublié » avec Vera 0.80 ; vérifier sur le téléphone l'alerte conso, les widgets et la recherche.
- Aucun lot n'est demandé pour l'instant. La prochaine étape vient de l'utilisateur.

## 8. Données OBD (analyse des trajets)

- CSV du 14 déc. (0.10.1) : 2,1 s entre deux lectures ; 8,0 L/100 intégré.
- CSV du 16 déc. 09 h 03 : liste des PID perdue au branchement ; seulement 4 valeurs lues ; 1,0 s entre deux lectures. Cause corrigée en 0.22.1.
- CSV du 16 déc. 12 h 15 (après 0.22.1) : 227 lectures ; 1,5 s entre deux lectures ; moins de 1 % de colonnes vides ; 2,5 km en 5,4 min ; 6,6 L/100 intégré ; température moteur de 67 à 86 °C ; charge maximale 87 %. Pas de colonne `reservoir_toyota_l`.
- Sur la Corolla 2014, le réservoir Toyota ne répond pas (`7C0` / `2129`). Décision : abandonné.
