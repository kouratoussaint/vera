# 0012 — Plusieurs véhicules, rapport garagiste et sauvegarde chiffrée

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

La v1.2 « Pro » ajoute plusieurs véhicules et conducteurs, un score de santé, l'éco-conduite, un rapport pour le garagiste, une sauvegarde chiffrée et un écran de veille. Il faut le faire sans internet, sans perdre les données des versions précédentes et sans exposer de données personnelles.

## Décision

- **Garage** : un petit JSON dans les préférences (`vera_garage`) liste véhicules et conducteurs, cinq au plus de chaque. Chaque véhicule a sa propre base Room et ses propres préférences (compteur, fiche) ; chaque conducteur ses seuils de vitesse. Le premier garde les noms de fichiers d'avant (`vera-suivi.db`, `vera_odometer`…), les suivants prennent un suffixe (`vera-suivi-2.db`, `vera_odometer_2`). Une mise à jour ne migre rien et ne perd rien. Changer de véhicule ouvre une autre base ; l'ancienne est fermée deux secondes plus tard, puis effacée si le véhicule a été retiré.
- **Reconnaissance par le VIN** : à chaque branchement, si le garage connaît au moins un VIN, Vera lit le VIN (mode 09 02) et passe au véhicule correspondant. Une voiture inconnue alors que le véhicule actif a déjà un VIN est signalée ; sa fiche et son compteur ne sont pas écrits.
- **Score de santé** : 100 moins des pénalités fixes (entretien en retard 15, proche 5 ; échéance dépassée 20, proche 5 ; code défaut 10, 30 au plus ; voyant 10 ; batterie faible 10 ; surchauffe 20). Sans boîtier branché, seul le carnet compte. Dit une fois par jour.
- **Éco-conduite** : accélération entre deux vitesses GPS espacées de 0,5 à 3 s ; brusque au-delà de 3 m/s² en accélération et de 3,5 m/s² au freinage (environ 0,3 g, seuils courants des boîtiers d'assurance), régime haut à partir de 4 000 tr/min. Un épisode ne compte qu'une fois ; un saut de plus de 9 m/s² est une erreur GPS. Rien n'est gardé après le trajet.
- **Rapport garagiste** : construit dans `feature:assistant` (testé sans Android), mis en page en PDF A4 par `PdfDocument` d'Android, sans bibliothèque. Le QR code porte une version texte de 1 200 caractères au plus. Ni prénom ni position.
- **Sauvegarde** : fichier `.vera` = en-tête (`VERASAV1`, itérations, sel, IV) puis archive ZIP chiffrée en AES-256-GCM, l'en-tête étant authentifié. Clé dérivée du mot de passe par PBKDF2-HMAC-SHA256, 150 000 itérations. Seule la clé dérivée est gardée, chiffrée par une clé du Keystore d'Android ; le mot de passe ne l'est jamais. Écriture dans le dossier de Vera sur la clé ou la carte (`getExternalFilesDirs`, aucune autorisation), au plus une fois toutes les 20 heures, 7 fichiers gardés. Contenu : bases des véhicules et préférences `vera*`, jamais la clé de sauvegarde ni le journal de diagnostic.
- **Restauration** : le fichier est déchiffré et vérifié (authentification, noms limités à `databases/` et `shared_prefs/`, taille) puis posé à part ; il remplace toutes les données de Vera au redémarrage, avant toute ouverture de base ou de préférence.
- **Écran de veille** : à moins de 5 km/h, après deux minutes sans toucher l'écran, sur fond noir ; position de l'horloge tirée de la minute (SplitMix64), donc différente chaque minute.

## Conséquences

- Les sauvegardes restent sur la clé si l'appli est désinstallée clé débranchée ; Android les efface si la clé est branchée pendant la désinstallation.
- Un mot de passe oublié rend ses sauvegardes illisibles : c'est voulu.
- Sur Android 10 et plus, Android peut empêcher Vera de se rouvrir seule après une restauration : il faut la rouvrir à la main.
