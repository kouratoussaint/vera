# Passation : Dev Vera Auto

Ce document permet de reprendre le développement de Vera dans une nouvelle session. Il est versionné dans le dépôt pour être lisible par n'importe quelle session qui le clone. Les documents du projet Claude VERA (`claude/etat-du-projet.md`, `claude/commun--protocole-vera-mobile.md`) font aussi foi. Relis-les avant d'agir, car ce texte peut être en retard.

Document rédigé sur la base de `main` à `49b21b6` (Vera 0.82.0, Vera Mobile 0.22.2).

## Projet

- **Vera** : assistant vocal hors ligne, en français, et lanceur pour l'autoradio Android de la voiture (FYT/SYU, sp7731e, Android 8.1 / API 27, 1280×800). Dépôt `kouratoussaint/vera`, paquet `com.fasosoft.vera`.
- **Vera Mobile** : appli compagnon (`com.fasosoft.vera.mobile`), dossier `mobile/`, développée dans une autre discussion (« Dev Vera Mobile »).
- **Répartition** : la discussion « Dev Vera Auto » gère `app/` (dont `app/phone/`) et `core/sync`. Elle seule modifie le document commun du protocole. Les demandes de Dev Vera Mobile arrivent dans sa section « Demandes ». Ne jamais modifier `mobile/`. Tout nouveau paramètre partagé doit avoir une valeur par défaut pour que `mobile/` compile.

## État actuel

- Version livrée : **Vera 0.82.0** (PR #127, merge `5e90c46`). `gradle.properties` indique `vera.versionName=0.82.0`.
- **Vera Mobile 0.22.2** est sur `main` (PR #132). Elle a déjà implémenté l'historique des entretiens (0.22.0, PR #128, demande 4), puis la liste des valeurs du boîtier (0.22.1) et le retrait du réservoir Toyota (0.22.2). Un fichier `mobile/.../Forget.kt` existe, mais son statut côté téléphone (demande 3) reste à confirmer.
- Lots livrés :
  - **v0.79** : réponses affichées jusqu'à la conversation suivante ; voix +5 au-dessus de la musique ; chevauchements corrigés dans les thèmes Harmattan, Cadran, Course, Carbone, Synapse.
  - **v0.79.1** : Vera ne touche plus au volume de l'autoradio. La voix est amplifiée par `LoudnessEnhancer` sur une session audio séparée (`VoiceGain`), après le refus du porteur d'afficher la barre de volume à chaque réponse.
  - **v0.80** (ADR 0048) : protocole 6, messages `forget`/`forgotten`. Un téléphone qui « oublie » Vera est retiré de Vera.
  - **v0.81** : finitions des thèmes Aurore et Horizon (`tag="plain"`) ; ligne de trajet du thème Lagon sur 2 lignes.
  - **v0.82** : historique des entretiens envoyé au téléphone (`TaskData.history`, 20 entrées max, sans changement de version du protocole).
- Essais : 86 cas dans `core/support/.../Trials.kt`, vérifiés par `TrialsTest`.

## Règles permanentes du porteur

- Fusionner dès que la CI est verte, sans demander.
- À chaque livraison, dire quel est le lot suivant.
- Une branche et une PR par lot.
- Un essai « pour validation » va en PR brouillon et n'est pas fusionné sans accord.
- Maquette visuelle avant d'intégrer un élément visible, si le porteur le demande.
- Ne pas toucher à la configuration Wi-Fi. Ne jamais stocker de secrets.
- **Positions GPS** : jamais dans le journal, les rapports, les relevés CAN ni les exports. Elles ne partent vers Maps que si l'utilisateur appuie sur « Voir sur Maps ».
- **Audio et données personnelles** : jamais stockés ni exportés.
- Mettre à jour `claude/etat-du-projet.md` à chaque livraison.
- Empreinte SHA-256 de la clé de signature, vérifiée à chaque APK : `0E:48:60:13:29:6D:89:CA:2F:02:40:1C:CF:0C:60:96:18:63:09:C1:F5:4F:83:50:87:3B:FF:DD:98:17:72:F6`. La clé reste chez le porteur.

## Procédure de livraison

1. Branche `lot/<version>-<sujet>`. Lancer `./gradlew --max-workers=2 -q ktlintFormat` avant la vérification.
2. Vérification locale : `./gradlew --max-workers=2 -q ktlintCheck detekt koverVerify assembleDebug :core:sync:test :core:support:test :app:compileDebugUnitTestKotlin :mobile:compileDebugKotlin -x :app:testDebugUnitTest -x :core:voice:testDebugUnitTest -x :mobile:testDebugUnitTest --continue`. En cas d'erreur KSP : `rm -rf app/build/kspCaches app/build/generated/ksp`.
3. Suivre la CI : `gh api repos/kouratoussaint/vera/actions/runs?head_sha=<sha>`.
4. Fusion gardée : `sha=$(gh api -X PUT …/merge …) || { echo "MERGE REFUSE"; exit 1; }`. Si `main` a bougé, fusionner `main`, pousser, puis attendre à nouveau la CI.
5. Après fusion : télécharger l'artefact `vera-apk-signe` de l'exécution « APK signé de test » (`gh run download <id> -R kouratoussaint/vera -n vera-apk-signe -D dir`). Lancer `bash scripts/verifier-signature.sh <apk>`. Vérifier que `unzip -p apk 'classes*.dex' | strings | grep -c apps.googleusercontent.com` renvoie 1.
6. Copier l'APK dans `/mnt/user-data/outputs`, l'envoyer, et annoncer le lot suivant.
7. Mettre à jour `claude/etat-du-projet.md` (copie locale puis écriture dans le projet).
8. Pour le protocole, ne modifier que la section Vera du document commun.

## Points ouverts

- **v1.0** : attendre les rapports d'essai du porteur sur l'autoradio (installer 0.82, cocher les essais dans Réglages › Diagnostic › Essais). Critère : 14 jours sans plantage et tous les essais validés.
- **Thèmes** : pilule « Moteur » du thème Horizon (jour) trop proche du bloc Voiture. Les lignes de route néon sous le libellé de vitesse sont voulues.
- **Site** : `https://fasosoft.com/projets/vera/` (GitHub Pages arrêté, ne pas réactiver `pages.yml`). Le porteur doit recharger le zip du site, régénérable avec `python3 scripts/site/generer_pages.py`, car la politique de confidentialité a changé en v0.80.
- **Wi-Fi / Bluetooth** : règle de priorité non décidée si le problème de coexistence persiste.
- **Non vérifié sur l'autoradio** : le `LoudnessEnhancer` peut être refusé par le firmware. Le journal affichera alors « amplification refusée ».
- **Futur, non commencé** : empreinte vocale (modèle `vosk-model-spk-0.4`). Logos de marques refusés (marques déposées).

## Prochaine étape

Aucune demande en attente côté Vera. Le prochain lot dépend des rapports d'essai du porteur ou d'une nouvelle demande.
