# 0026 — Premier démarrage guidé, autorisations au plus juste, données visibles

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.45)

## Contexte

Jusqu'à la v0.44, Vera demandait la position et les notifications dès l'ouverture de l'accueil, sans dire pourquoi, puis ouvrait l'assistant de compatibilité. Le conducteur ne savait ni ce que Vera garde ni comment tout effacer. Une saisie au clavier restait possible en roulant si le mode conduite était coupé.

## Décision

- Au premier lancement, un démarrage guidé en cinq étapes (écran d'accueil, position et notification, micro, boîtier OBD, véhicule). Chaque autorisation est demandée à l'étape où elle sert, après une phrase qui dit à quoi elle sert. Aucune étape n'est obligatoire ; « Plus tard » ferme le guide. Qui avait fini l'assistant de compatibilité ne le revoit pas.
- L'accueil ne demande ses autorisations qu'une fois le guide terminé.
- Page « Tes données » : ce qui est gardé, ce qui ne l'est jamais (positions, sons, répertoire), l'état de chaque autorisation. « Tout effacer » passe par `ActivityManager.clearApplicationUserData()`, après confirmation et proposition de sauvegarder.
- Mot de passe de sauvegarde : jamais gardé ; « Vérifier » le compare à la clé dérivée (PBKDF2, comparaison en temps constant). Seule la date de la dernière vérification est notée ; rappel après 30 jours.
- Aucune saisie au clavier au-dessus de 10 km/h (`feature:speed/Typing`), indépendamment du mode conduite : fenêtres de saisie refusées ou refermées (`TypingGuard.show`), clavier des écrans bloqué (`FLAG_ALT_FOCUSABLE_IM`).
- « Quoi de neuf » et licences lus dans des fichiers de l'appli (`assets/nouveautes.txt`, `assets/licences.txt`), vérifiés par des tests.

## Conséquences

- Moins de fenêtres d'autorisation au premier lancement, et chacune est comprise.
- Chaque version doit ajouter ses nouveautés à `nouveautes.txt` (test `NewsTest`) ; toute modification de NOTICE, LICENSE ou des polices impose de relancer `scripts/licences/generer_licences.py` (test `LicencesFileTest`).
