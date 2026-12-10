# 0016 — Direction artistique des écrans sans maquette

- **Statut** : Acceptée
- **Date** : 2026-12-10

## Contexte

Les accueils, Moteur, Fiche, Santé, le lanceur, Toutes les applis et Personnaliser suivent les maquettes du Labo (ADR 0013, 0014). L'écran d'écoute, le mode conduite, l'alerte de vitesse, Vitesse, Suivi, Carburant et le nouveau carnet de trajets n'ont pas de maquette. Le porteur demande de ne pas les dessiner d'abord : il faut dégager une direction artistique des écrans existants et l'appliquer directement.

## Décision

Une grammaire commune, tirée des écrans du Labo, décrite par les styles `Vera.D.*` (`values/styles_da.xml`). Toutes les couleurs, polices et arrondis viennent du thème : la même mise en page vaut pour Aurore, Carbone et Harmattan, de nuit comme de jour.

1. **Page** : marges de 28 dp sur les côtés et 22 dp en haut ; barre du bas (`DockView`) sur les écrans de navigation.
2. **En-tête de 60 dp** : bouton retour (`Vera.M.Back`), titre du thème (`Vera.M.Title`), puces d'état à droite (`Vera.M.Chip`), éventuellement une action en pilule.
3. **Panneaux** en tuiles du thème (`Vera.D.Panel`, `bg_m_tile`), séparés de 16 à 18 dp ; au plus deux colonnes, la gauche pour les chiffres, la droite pour les listes.
4. **Titres de section** en petites capitales à la couleur secondaire d'accent (`Vera.D.Section`).
5. **Chiffres** : grands chiffres dans la police des nombres du thème (`Vera.D.Figure`, 40 sp, ou 28 sp), libellé en petites capitales dessous (`Vera.D.Label`).
6. **Listes** : lignes d'au moins 72 dp séparées d'un filet (`Vera.D.Row`), titre en 19 sp et détail en 15 sp.
7. **Actions** : pilule à contour d'accent pour les actions secondaires (`Vera.D.Action`), pilule pleine pour l'action principale (`Vera.D.ActionPrimary`), 52 dp de haut.
8. **Écrans lus en roulant** (mode conduite, alerte, écoute) : mêmes matières, mais un seul message par écran, chiffres de 120 sp et plus, aucune liste, aucun panneau secondaire.

## Conséquences

- Les nouveaux écrans s'écrivent sans maquette et restent cohérents avec le reste ; un changement de thème les suit sans code.
- Si le Labo propose plus tard une maquette pour l'un d'eux, elle remplace cette grammaire pour cet écran (ADR 0013).
