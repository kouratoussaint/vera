# 0008 — Trois thèmes au choix, portés par des attributs de thème

- **Statut** : Acceptée, modifiée par l'[ADR 0013](0013-maquettes-du-labo.md) (polices embarquées, tailles de la maquette)
- **Date** : 2026-12-09

## Contexte

Le Labo Vera a proposé trois directions artistiques (Aurore, Carbone, Harmattan). Le porteur du projet veut les garder toutes les trois comme thèmes au choix, avec Aurore par défaut.

Contraintes : vues Android classiques (ADR 0002), Android 8.1 sur 2 Go de RAM, aucune ressource téléchargée (ADR 0001), et des couleurs d'état qui gardent leur sens dans chaque thème (cyan ou vert : tout va bien, ambre : ça approche, rouge : danger).

Options envisagées :

1. Dupliquer les layouts par thème : trop de fichiers à maintenir.
2. Changer les couleurs à la main dans le code de chaque écran : fragile, facile d'oublier un écran.
3. **Attributs de thème** (`?attr/veraAccent`, `?attr/veraDanger`…) lus par les layouts, les formes et le code, avec un style Android par thème.

## Décision

Option 3. `values/attrs.xml` déclare les attributs de couleur, d'arrondi et de police. `values/themes.xml` définit `Theme.Vera` (valeurs d'Aurore), `Theme.Vera.Aurore`, `Theme.Vera.Carbone` et `Theme.Vera.Harmattan`. Aucun écran n'utilise de couleur fixe : le code passe par `Context.themeColor(R.attr.…)`.

Tous les écrans héritent de `VeraActivity`, qui applique le thème enregistré avant de dessiner. Au retour sur un écran resté en mémoire, il est redessiné si le thème a changé. Le choix se fait dans l'écran « Apparence », ouvert depuis la carte du même nom à l'accueil.

Règles de couleur :

- `veraAccent` sert aux actions (boutons, sélection). Il ne sert jamais à dire si tout va bien.
- `veraPositive`, `veraWarning` et `veraDanger` portent les états. Dans Carbone, dont l'accent est ambre, l'avertissement passe au jaune et l'état normal au vert, pour ne jamais confondre action et alerte.
- Polices : ~~uniquement celles du système~~. **Remplacé par l'ADR 0013** : chaque thème embarque ses polices sous licence OFL, en graisses statiques (Sora + Inter pour Aurore, Barlow Condensed + Inter pour Carbone, Space Grotesk + DM Sans pour Harmattan), environ 680 Ko en tout, citées dans `NOTICE`.
- Tailles de texte : celles de la maquette, au pixel près (1 px de maquette = 1 dp à 1280 × 800). Les petits libellés de 14 à 16 sp sont une exception assumée à la règle « texte ≥ 20 sp » ; tout ce qui se lit en roulant (vitesse, limite, alertes, mode conduite) garde les grandes tailles.

## Conséquences

- Ajouter un quatrième thème : un style dans `themes.xml`, ses couleurs dans `colors.xml` et une entrée dans `VeraTheme`.
- Toute nouvelle couleur d'écran doit passer par un attribut ; une couleur `@color/…` directe dans un layout est une erreur de relecture.
- Les décors restent statiques pour ménager l'autoradio : halos d'Aurore en dégradés dessinés une fois, liseré d'Harmattan en petite image répétée, paysage baobab en VectorDrawable. Seul l'orbe d'Aurore s'anime, et seulement pendant l'écoute.
- La mise en page de l'accueil change avec le thème (`?attr/veraHomeLayout`), la logique reste unique (voir ADR 0013).
- L'icône de l'application garde ses couleurs d'origine dans tous les thèmes ; seul le logo affiché dans l'appli suit le thème.
- À valider sur l'autoradio : lisibilité de chaque thème de jour et de nuit, et absence de ralentissement au changement de thème.
