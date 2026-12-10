# 0018 — Thèmes de jour lisibles en plein soleil (P1 « Clair renforcé »)

- **Statut** : Acceptée
- **Date** : 2026-12-10

## Contexte

Au soleil, les variantes `.Jour` (v0.18) perdaient leurs contrastes : textes secondaires gris moyen, panneaux translucides, halos, chiffres en graisse très fine, bordures pâles. Avec un reflet simulé de 30 % du blanc de l'écran, la plupart des couleurs passaient sous 3,0 (boutons, états, danger à 2,6 ou 2,7). Le Labo a comparé trois palettes ; le porteur a validé P1 « Clair renforcé ».

## Décision

De jour seulement (la nuit ne change pas) :

1. Couleurs P1 (fond, surface, bordure, piste, texte, texte secondaire, action, tout va bien, attention, danger) pour Aurore, Carbone et Harmattan ; texte blanc sur l'action et les états ; aucun texte plus pâle que le texte secondaire.
2. Cartes et panneaux opaques, couleur de surface ; ni transparence, ni halo, ni teinte.
3. Bordures des cartes, puces et boutons secondaires de 2 dp, couleur de bordure du thème (`veraStroke`).
4. Graisses : grands chiffres en 500, titres en 600, libellés et textes secondaires en 600 (Sora Medium ajoutée).
5. Icônes au trait de 2,6 au lieu de 2 (`veraIconStroke`).
6. États (tout va bien, attention, danger) en pastilles pleines à texte blanc (`stateColor`).
7. Orbe d'Aurore à plat : anneau plein de 5 dp couleur d'action, disque blanc, barres couleur d'action.
8. Contraste d'au moins 7:1 sur la surface pour chaque couleur de texte et d'état, vérifié par `PleinSoleilContrasteTest`.

Le paysage d'Harmattan (`veraOnHero`) et le panneau de limitation gardent leurs règles.

## Conséquences

- Pire contraste estimé au soleil : 3,0 à 3,1 au lieu de 2,6.
- Les thèmes de jour sont plus denses et moins « verre » que la nuit : c'est voulu.
- Un nouvel attribut `veraPleinSoleil` distingue ces thèmes pour le code (pastilles d'état, orbe).
