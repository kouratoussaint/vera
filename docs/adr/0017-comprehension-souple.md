# 0017 — Compréhension souple des commandes

- **Statut** : Acceptée
- **Date** : 2026-12-10

## Contexte

Jusqu'à la v0.22, une commande n'était comprise que si une formulation connue apparaissait mot pour mot dans la phrase entendue. « Il est quelle heure maintenant » marchait, mais pas « l'heure il est quelle », ni « j'ai changé le filtre à air » quand un seul mot était mal reconnu. En voiture, ces cas reviennent souvent.

## Décision

- Garder le vocabulaire fermé de Vosk (ADR 0003) : c'est lui qui rend la reconnaissance fiable hors ligne. Chaque mot connu y figure aussi seul, pour que la reconnaissance puisse rendre les mots dans l'ordre où ils sont dits.
- Reconnaître une formulation par ses mots-clés (ses mots sans articles, pronoms ni « s'il te plaît », au singulier et sans « e » final), dans n'importe quel ordre, à partir de deux mots-clés.
- Tolérer un mot-clé manquant à partir de trois mots-clés.
- Classer : formulation complète avant formulation à un mot près, puis celle qui couvre le plus de mots-clés, puis la formulation mot pour mot, puis la plus longue.
- Garde-fous : une formulation d'un seul mot-clé n'est reconnue que telle quelle ; une phrase négative (« pas », « jamais », « plus ») n'est jamais comprise de façon souple ; deux intentions différentes à égalité dans la tolérance donnent « je n'ai pas compris » plutôt qu'un pari.

## Conséquences

- Plus de phrases comprises sans écrire chaque tournure dans `intents_fr.json`.
- Risque de fausse compréhension un peu plus élevé : les garde-fous et les tests (`FlexibleMatchTest`, banc de 50 phrases) le bornent.
- Une phrase ne porte toujours qu'une commande.
