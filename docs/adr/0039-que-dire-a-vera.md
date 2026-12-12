# 0039 — Que dire à Vera, suggestions selon le moment, Synapse à la voix

- **Statut** : Acceptée
- **Date** : 2026-12-12 (v0.61)

## Contexte

L'analyse du 12 déc. 2026 : Vera comprend beaucoup, mais le conducteur ne le sait pas. Plan validé par le porteur (11 h 57) : une page des phrases, des suggestions selon le moment, et dans Synapse « Vera, modifie l'accueil » avec un retour sur la dernière modification.

## Décision

- `core:nlu/PhraseGuide` construit la page à partir du catalogue des intentions : la première phrase de chaque formulation, rangée en six sujets ; les réponses de dialogue (oui, non, annule…) sont cachées. Un test vérifie que chaque intention a un sujet et que chaque phrase de la page est comprise.
- `support/PhrasesActivity` « Que dire à Vera » : ouverte par le bouton de l'écran d'écoute, par « aide » (la réponse générale ouvre la page), ou par « liste des phrases ».
- Écran d'écoute : quatre suggestions à l'arrêt (contrôles, autonomie, bilan du trajet, « qu'est-ce que tu sais faire ») et quatre en roulant à 10 km/h ou plus (musique, station, rappel du dernier appel, heure) ; le même test vérifie qu'elles sont comprises.
- Synapse : « modifie l'accueil » (`SCREEN accueil-edition`) ouvre l'accueil avec `FreeLayoutEditor.EXTRA_EDIT` ; le mode édition reste réservé à l'arrêt, et un autre thème le dit. « Annuler » revient sur la dernière modification de la séance d'édition (30 pas au plus, Réinitialiser compris).
- Correctif : les phrases contenant « Vera » perdent ce mot à la reconnaissance ; « annonces de Vera » et « à propos de Vera » (v0.58) sont remplacées par « ouvre les annonces » et « ouvre à propos ».

## Conséquences

- Toute nouvelle intention doit recevoir un sujet dans `PhraseGuide` (le test échoue sinon).
