# 0013 — Reproduire les maquettes du Labo Vera

- **Statut** : Acceptée
- **Date** : 2026-12-09

## Contexte

Le Labo Vera (canevas de maquettes HTML) dessine l'accueil des trois thèmes et trois écrans du véhicule : la fiche lue par l'OBD (Aurore), le diagnostic moteur (Carbone) et la santé du véhicule (Harmattan). Le porteur du projet veut ces écrans à l'identique sur l'autoradio 1280 × 800, sans réinterprétation.

Contraintes : Android 8.1 sur 2 Go de RAM, vues classiques (ADR 0002), rien de téléchargé (ADR 0001), lisibilité en roulant.

## Décision

- **Échelle** : 1 px de maquette = 1 dp sur un écran de 1280 × 800 dp. `VeraActivity` recalcule la densité (`MockupScale`) pour que l'écran fasse toujours 1280 × 800 dp, quelle que soit la densité annoncée par l'autoradio ; l'échelle des polices du système est ramenée à 1. Les écrans passent en plein écran.
- **Accueil** : une mise en page par thème (`home_aurore`, `home_carbone`, `home_harmattan`), choisie par l'attribut `?attr/veraHomeLayout`. Les trois partagent les mêmes identifiants de vues ; une seule classe (`HomeScreen`) les remplit et cache ce qui manque. Une donnée indisponible (pas de boîtier OBD, pas de température extérieure par le PID 01 46) cache son bloc ou sa puce, sans laisser de trou.
- **Écrans du véhicule** : chacun garde la structure de son thème d'origine et prend les couleurs, arrondis et polices du thème choisi.
- **Navigation** : une barre en bas (`DockView`) remplace la barre latérale, dans le style de chaque thème (tuiles, barre, pilules). Destinations : Parler, Accueil, Vitesse, Suivi, Carburant, Moteur, Réglages. Dans Harmattan, « Parler à Vera » est la pilule du grand bloc de l'accueil.
- **Dessins** : vues personnalisées sans bibliothèque (orbe, compteur 270°, anneaux, courbes de capteurs), VectorDrawable tirés des SVG (paysage, voiture vue de dessus, icônes). Rien de flou, aucune animation permanente.
- **Polices** : embarquées, licence OFL, graisses statiques générées depuis les polices variables avec `fontTools.varLib.instancer` (Android 8.1 ne gère pas les axes variables), réduites aux caractères latins.
- **Tailles** : celles de la maquette, y compris les libellés de 14 à 16 sp. Exception à la règle « texte ≥ 20 sp » du cahier des charges, limitée aux écrans consultés à l'arrêt ; les zones tactiles restent ≥ 64 dp (agrandies par `TouchDelegate` quand le dessin est plus petit).
- **Contrôle** : tests de capture d'écran Roborazzi + Robolectric, 1280 × 800 dp, les trois thèmes de nuit ; les images sont jointes à la pull request et publiées par la CI.

## Conséquences

- APK plus lourd d'environ 680 Ko (polices). `NOTICE` cite chaque police et sa licence (`docs/licences/OFL-*.txt`).
- Modifier un écran du Labo : changer le layout et relancer les captures ; une différence visible dans la pull request se relit d'un coup d'œil.
- Une donnée de maquette peut ne pas apparaître telle quelle : Vera affiche les vraies valeurs, et le message de l'accueil suit une priorité (avertissement, chaleur, entretien, prêt).
- À valider sur l'autoradio : lisibilité des petits libellés à l'arrêt, densité réelle, fluidité du changement de thème.
