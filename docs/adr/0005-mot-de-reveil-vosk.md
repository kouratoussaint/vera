# 0005 — Mot de réveil repéré par Vosk

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

Le cahier des charges prévoyait un modèle de mot de réveil dédié (openWakeWord), avec Vosk en secours. Le mot « vera » existe dans le vocabulaire du petit modèle français déjà embarqué pour les commandes. Entraîner et embarquer un second modèle ajoute du poids et un outillage d'entraînement.

## Décision

Le mot de réveil est repéré par Vosk, avec une grammaire réduite à « vera » plus des mots qui sonnent pareil (« verra », « verre », « vers », « vrai », « très ») qui absorbent les faux appels, et une confiance minimale de 0,6 sur le mot reconnu. L'écoute est coupée pendant que Vera parle.

## Conséquences

- Aucun modèle supplémentaire : l'APK ne grossit pas.
- L'écoute continue sollicite le processeur ; à mesurer sur l'autoradio.
- Critère de la v0.4 : au moins 90 % des « Vera » détectés, au plus 1 faux réveil par heure de conduite. S'il n'est pas atteint, on ajuste la confiance et les mots leurres, puis on passe à openWakeWord si besoin.

## Mise à jour du 9 décembre 2026 (v0.6) : « Vera » ou « Véra »

Pour le petit modèle français, « Véra » se prononce comme « verra », qui était un mot leurre : un conducteur qui dit « Véra » n'était presque jamais reconnu. Ajouter « véra » à la grammaire ne règle rien, car les trois mots homophones se partagent alors la confiance.

Nouvelle règle :

- « vera » et « verra » réveillent Vera, mais seulement s'ils ouvrent la phrase (après « hé » au plus) ;
- la grammaire contient des mots d'amorce (« on », « il », « tu », « dis »…) et d'autres mots proches (« verre », « vrai »…), pour que « on verra » ou « tu verras » soient reconnus comme tels et écartés ;
- la confiance minimale dépend de la sensibilité choisie par le conducteur : basse 0,7, normale 0,55 (par défaut), haute 0,45.

Mesures sur des phrases synthétisées (espeak-ng, 7 voix, avec et sans bruit ; 140 appels, 532 phrases sans appel) :

| Règle | « Vera » ou « Véra » détectés | Fausses détections |
| --- | --- | --- |
| v0.4 (« vera » seul, « verra » leurre, seuil 0,6) | 34 % | 8 % |
| v0.6, sensibilité normale (début de phrase, seuil 0,55) | 76 % | 5 % |
| v0.6, sensibilité haute (seuil 0,45) | 88 % | 6 % |

Les appels manqués viennent surtout de « Dis Véra » : « dis » n'est pas accepté devant le mot, car « tu verras » est souvent entendu « dis verra ». On appelle donc Vera par « Vera » ou « Hé Vera ».

Une voix de synthèse n'est pas une vraie voix en voiture : ces chiffres servent à comparer les règles, pas à prédire le résultat sur l'autoradio. Le critère de la v0.4 reste à mesurer en conditions réelles ; s'il n'est pas atteint, on passera à un modèle de mot de réveil dédié.
