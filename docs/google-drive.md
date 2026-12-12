# Préparer la sauvegarde Google Drive (une seule fois)

La sauvegarde sur Google Drive (v0.47) a besoin d'un **identifiant OAuth Google** propre à Vera. Il se crée gratuitement dans Google Cloud, puis se donne à GitHub sous forme de deux secrets : la CI le met dans l'APK signé. Sans lui, l'écran Google Drive de Vera affiche « non configuré » et rien d'autre ne change.

## 1. Créer le projet et activer l'API Drive

1. Ouvre https://console.cloud.google.com avec ton compte Google, et crée un projet nommé **Vera**.
2. Menu › **API et services › Bibliothèque** : cherche **Google Drive API** et clique sur **Activer**.

## 2. Écran de consentement (Google Auth Platform)

1. Menu › **Google Auth Platform › Branding** (ou « Écran de consentement OAuth ») : nom de l'application **Vera**, adresse e-mail d'assistance (la tienne), coordonnées du développeur (la tienne).
   - Domaine de l'application (facultatif pour `drive.file`, publié par `pages.yml` une fois GitHub Pages activé) :
     - Page d'accueil : https://kouratoussaint.github.io/vera/
     - Règles de confidentialité : https://kouratoussaint.github.io/vera/confidentialite.html (source : `docs/confidentialite.md`)
     - Conditions d'utilisation : https://kouratoussaint.github.io/vera/conditions.html (source : `docs/conditions-utilisation.md`)
     - Domaines autorisés : `kouratoussaint.github.io`
2. **Audience** : type **Externe**.
3. **Accès aux données** › Ajouter des champs d'application : coche `.../auth/drive.file` (« Voir, modifier, créer et supprimer uniquement les fichiers Google Drive que vous utilisez avec cette appli »). C'est le seul.
4. **Audience › État de publication** : clique sur **Publier l'application** (passer « En production »).
   - Important : tant que l'appli reste « En test », Google fait expirer la liaison **au bout de 7 jours**, et il faudrait relier Drive chaque semaine.
   - `drive.file` est un champ d'application non sensible : la publication ne demande pas d'examen de sécurité. Google peut seulement demander de vérifier le nom et le logo si tu en mets un ; sans logo, ce n'est pas nécessaire.

## 3. Créer l'identifiant

1. Menu › **Google Auth Platform › Clients** › **Créer un client**.
2. Type d'application : **TV et appareils à entrée limitée** (« TVs and Limited Input devices »). Nom : `Vera autoradio`.
3. Google affiche l'**ID client** (`…apps.googleusercontent.com`) et le **code secret du client**. Ce secret n'est pas vraiment secret pour ce type d'appli (il est dans l'APK) ; ne le publie quand même pas dans le dépôt.

## 4. Donner l'identifiant à GitHub

Dépôt `kouratoussaint/vera` › **Settings › Secrets and variables › Actions › New repository secret** :

| Nom | Valeur |
| --- | --- |
| `VERA_GOOGLE_CLIENT_ID` | l'ID client |
| `VERA_GOOGLE_CLIENT_SECRET` | le code secret du client |

L'APK signé suivant (prochaine fusion, ou onglet Actions › APK signé de test › Run workflow) contient l'identifiant.

## 5. Relier Drive dans Vera

1. Réglages › Internet et mises à jour › Internet : **Autoriser internet** (l'autoradio doit être connecté, par exemple au partage de connexion du téléphone).
2. Réglages › Sauvegarde : choisis un mot de passe si ce n'est pas fait. Puis Réglages › **Google Drive** (tuile depuis la v0.54) › **Relier Google Drive**.
3. Sur ton téléphone, ouvre l'adresse affichée (google.com/device), tape le code, accepte. L'écran de l'autoradio se met à jour seul et envoie une première sauvegarde.

Ensuite, Vera envoie une sauvegarde par jour et garde les 7 dernières. Pour restaurer, sur ce même autoradio ou un autre : relie le même compte, puis **Restaurer depuis Drive** et ton mot de passe.
