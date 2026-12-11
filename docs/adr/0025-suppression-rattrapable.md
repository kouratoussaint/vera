# 0025 — Suppression rattrapable plutôt que confirmée

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.44)

## Contexte

Jusqu'à la v0.43, supprimer un plein ou effacer un trajet ouvrait une fenêtre « Supprimer … ? ». Sur l'autoradio, c'est un appui de plus, une petite fenêtre aux boutons serrés, et la réponse devient machinale : la fenêtre ne protège plus de rien.

## Décision

- « Supprimer » (pleins) et l'appui long (trajets) suppriment tout de suite. Une barre « … supprimé. Annuler » reste 5 secondes en bas de l'écran ; « Annuler » remet la ligne avec son identifiant d'origine (`@Upsert` Room), donc sans doublon ni changement d'ordre.
- La copie gardée pour « Annuler » ne vit que dans la mémoire de l'écran ; rien n'est écrit ailleurs.
- Les suppressions lourdes et sans retour gardent leur confirmation : effacer les codes défaut du moteur, restaurer une sauvegarde, retirer un véhicule.
- Aucune suppression ne se fait à la voix (ADR 0023).

## Conséquences

- Un geste de moins pour le cas courant, et une erreur se rattrape.
- Fermer l'écran pendant les 5 secondes rend la suppression définitive, comme attendu.
