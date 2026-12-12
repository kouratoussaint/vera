# Installer Vera sur un autoradio FYT

Fiche pour un autoradio Android **FYT** (marques Joying, Ownice, TEYES, Dasaita et de nombreux modèles sans marque vendus en ligne), reconnaissable à son service système `com.syu.ms` et à son lecteur `com.syu.music`. Vera marche aussi sur d'autres autoradios Android 8.0 ou plus, sans les commandes propres à FYT (volume, radio, téléphone Bluetooth).

## Avant de commencer

| Il faut | Comment vérifier |
| --- | --- |
| Android 8.0 ou plus | Réglages › À propos de l'appareil. Le numéro de build donne la vraie version (OPM… = Android 8.1). |
| 2 Go de RAM | Même écran. Avec 1 Go, la reconnaissance vocale est trop lente. |
| Environ 300 Mo libres | Le modèle vocal français est inclus dans l'appli. |
| Un micro | Celui de l'autoradio, ou un micro externe branché sur la prise MIC. |
| Une clé USB ou une carte SD | Pour l'installation et les sauvegardes. |

## Installer

1. Sur un ordinateur ou un téléphone, télécharge `vera-x.y.z.apk` depuis [les versions publiées](https://github.com/kouratoussaint/vera/releases) : prends la dernière version **sans** la mention « Pre-release » (canal stable).
2. Copie le fichier sur la clé USB, branche-la sur l'autoradio.
3. Ouvre le gestionnaire de fichiers de l'autoradio, touche le fichier, et autorise l'installation depuis cette source quand Android le demande.
4. Ouvre Vera. Le **démarrage guidé** te fait passer six étapes : restauration d'une sauvegarde (si tu en as une), écran d'accueil, position et notification, micro, boîtier OBD, véhicule. Chaque autorisation est expliquée ; aucune n'est obligatoire.

## Régler l'autoradio FYT

- **Son de la voix** : Réglages › Son et mot de réveil › essaie chaque canal ; garde celui où tu entends la phrase de test. Si tu n'entends rien, dans les réglages d'usine de l'autoradio, active le mixage du GPS (« GPS mix ») ou choisis Vera comme appli de navigation.
- **Touche du volant** : dans « Apprentissage des touches au volant » de l'autoradio, affecte la touche voix à « Voix » ou « Assistant ». Vera la reconnaît.
- **Écran d'accueil** : à l'étape 1 du démarrage guidé, ou plus tard dans Réglages › Écran d'accueil. « Revenir au lanceur d'origine » rend la main à l'écran d'origine.
- **Démarrage avec la voiture** : Vera démarre seule à l'allumage. Si elle ne démarre pas, ajoute-la dans la liste des applis à lancer au démarrage de l'autoradio (réglages d'usine, selon le modèle).
- **Boîtier OBD** (facultatif) : un ELM327 Bluetooth ou Wi-Fi. Voiture › Moteur › Relier le boîtier.

## Vérifier que tout marche

Réglages › Diagnostic › **Essais sur l'autoradio** : passe chaque cas (OK / Problème), puis « Envoyer le rapport d'essai » par Bluetooth ou sur la clé. Le journal ne contient ni nom ni numéro.

Merci d'ajouter ton autoradio à la [liste de compatibilité](autoradios-compatibles.md) avec le modèle « Rapport de compatibilité d'autoradio », et de signaler un problème avec le modèle « Problème sur l'autoradio ».

## Mises à jour

- **Par internet** (si tu l'as autorisé, Réglages › Internet et mises à jour › Internet) : Mise à jour › Chercher une mise à jour. Canal « stable » conseillé ; « essai » reçoit chaque version dès sa sortie.
- **Par clé USB** : copie le nouvel APK sur la clé, puis Mise à jour › Choisir l'APK.

Vera n'installe que Vera, signée par la clé de publication (empreinte SHA-256 `0E:48:60:13:29:6D:89:CA:2F:02:40:1C:CF:0C:60:96:18:63:09:C1:F5:4F:83:50:87:3B:FF:DD:98:17:72:F6`), et plus récente que celle installée.
