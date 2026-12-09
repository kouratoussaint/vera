# Publier une version signée

Une version publiée est un APK signé par **la clé du projet**. Toutes les versions suivantes doivent être signées par la même clé : c'est elle qui permet la mise à jour sans désinstaller, et que Vera vérifie avant une mise à jour par clé USB (ADR 0009). Si la clé est perdue, il faudra désinstaller Vera (et perdre ses données) pour passer à une nouvelle clé.

## 1. Créer la clé, une seule fois

Sur ton ordinateur, avec le JDK 17 :

```bash
keytool -genkeypair -v -keystore vera-publication.jks -alias vera \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=Vera, O=Fasosoft, C=BF"
```

`keytool` demande un mot de passe et le fait confirmer : avec le JDK 17 (format PKCS12), le même protège le fichier et la clé. Garde `vera-publication.jks` et son mot de passe en lieu sûr, hors du dépôt, avec une copie de secours (clé USB rangée à part, gestionnaire de mots de passe). Ne les envoie à personne, pas même dans une conversation.

## 2. Donner la clé à GitHub, une seule fois

Encode le fichier en texte :

```bash
base64 -w 0 vera-publication.jks > vera-publication.b64     # Linux
base64 -i vera-publication.jks -o vera-publication.b64      # macOS
```

Dans le dépôt, **Settings › Secrets and variables › Actions › New repository secret**, crée quatre secrets :

| Secret | Valeur |
| --- | --- |
| `VERA_KEYSTORE_BASE64` | le contenu de `vera-publication.b64` |
| `VERA_KEYSTORE_PASSWORD` | le mot de passe |
| `VERA_KEY_ALIAS` | `vera` |
| `VERA_KEY_PASSWORD` | le même mot de passe |

Supprime ensuite `vera-publication.b64`.

Enfin, inscris l'empreinte du certificat dans `gradle.properties` (`vera.signingCertSha256`). Elle est publique et sert à refuser tout APK signé par une autre clé :

```bash
keytool -list -v -keystore vera-publication.jks -alias vera | grep SHA256
```

La clé actuelle a pour empreinte `0E:48:60:13:29:6D:89:CA:2F:02:40:1C:CF:0C:60:96:18:63:09:C1:F5:4F:83:50:87:3B:FF:DD:98:17:72:F6`.

## 2 bis. Tester la signature sans publier

Le workflow **APK signé de test** compile l'APK signé, vérifie qu'il porte bien la clé de Vera (`scripts/verifier-signature.sh`) et le dépose dans les artefacts, sans rien publier dans Releases. Il se lance :

- à chaque fusion dans `main` ;
- à la main : onglet **Actions › APK signé de test › Run workflow** ;
- sur une pull request qui touche à la signature.

En cas d'échec, le journal dit quel secret pose problème : secret absent, base64 tronqué, mot de passe ou alias faux, ou clé différente de l'empreinte attendue. L'APK obtenu (`vera-X.Y.Z-signe-<commit>.apk`, dans l'artefact `vera-apk-signe`) est l'appli publiée `com.fasosoft.vera` : il s'installe à côté de la version de débogage, et les versions suivantes signées de la même clé le mettront à jour sans perte de données.

## 3. Publier une version

1. Sur une branche, passe `vera.versionName` à la nouvelle version dans `gradle.properties` et complète `CHANGELOG.md`. Fusionne la pull request.
2. Sur `main` à jour, pose l'étiquette et envoie-la :

   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```

3. Le workflow « Publication » vérifie que l'étiquette correspond à la version, lance toutes les vérifications, compile l'APK signé, contrôle sa signature et le publie dans **Releases** sous le nom `vera-v1.0.0.apk`.

## Bon à savoir

- L'APK de débogage (`com.fasosoft.vera.debug`) et l'APK publié (`com.fasosoft.vera`) sont deux applis différentes : elles peuvent cohabiter, et l'une ne met pas l'autre à jour.
- Pour passer de l'APK de débogage à la version publiée, installe la version publiée, refais les réglages, puis désinstalle la version de débogage.
