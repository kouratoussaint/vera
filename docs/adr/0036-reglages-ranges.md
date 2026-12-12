# 0036 — Réglages rangés en neuf tuiles

- **Statut** : Acceptée
- **Date** : 2026-12-12 (v0.58)

## Contexte

L'analyse de l'appli (12 déc. 2026) a montré des réglages éparpillés : un écran « Avancé » fourre-tout, le thème réglable à deux endroits (Apparence et Personnaliser l'accueil), les annonces de Vera mélangées aux réglages de la voix, Google Drive séparé de la sauvegarde. Le porteur a validé le rangement le 12 déc. à 11 h 57, avec Diagnostic avant Sauvegarde (12 h 00).

## Décision

- Réglages : neuf tuiles, trois par rangée, dans cet ordre : Véhicules, Conduite, Voix, Annonces de Vera, Accueil et apparence, Diagnostic, Sauvegarde, Internet et mises à jour, À propos. L'écran « Avancé » disparaît.
- Les groupes sans écran propre (Conduite, Annonces, Diagnostic, Internet et mises à jour, À propos) partagent `SettingsGroupActivity` : deux colonnes de lignes, « Ouvrir » ou interrupteur.
- Conduite : alertes de vitesse, mode conduite, écran de veille. Diagnostic : essais, journal, boîtier CAN, compatibilité, démarrage guidé. À propos : guide, nouveautés, tes données, licences.
- Voix garde la voix, le canal et le mot de réveil ; tout ce que Vera dit d'elle-même passe dans Annonces de Vera : appels, clim, bilan à l'arrivée, et deux nouveaux interrupteurs actifs par défaut, rappel des contrôles (`checksReminder`) et pause après 2 h (`breakReminder`). Les sons (activés, discrets, coupés) y sont aussi.
- Le thème se choisit à un seul endroit, Accueil et apparence, qui ouvre aussi « Raccourcis et écran d'accueil ». Personnaliser l'accueil ne règle plus les blocs A, B et C (ils gardent leur valeur enregistrée).
- La tuile Sauvegarde donne l'état de la clé et de Google Drive sur une ligne ; la tuile Google Drive disparaît (Drive reste dans l'écran Sauvegarde).
- À la voix, « réglages avancés » ouvre le Diagnostic ; « annonces de Vera », « réglages de conduite », « internet et mises à jour », « à propos de Vera » ouvrent leur groupe.

## Conséquences

- Aucun réglage n'est perdu : les préférences gardent leurs clés.
- Les textes qui citaient « Réglages › Avancé » (guide, essais, pages de confidentialité et de conditions) suivent le nouveau rangement.
