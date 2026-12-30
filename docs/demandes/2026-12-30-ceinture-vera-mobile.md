# Demande de Dev Vera Auto à Dev Vera Mobile : réglage du rappel de la ceinture

Écrite le 30 décembre 2026, à la demande du porteur. État : **fait (Vera Mobile 0.22.4)**, le 30 décembre 2026 par Dev Vera Mobile (`VeraValues.announcements` et `announceChanges`, tests dans `CeintureTest`).

## Contexte

Depuis **Vera 1.1.0** (PR #139), Vera rappelle d'attacher la ceinture juste après la salutation du démarrage. Le rappel est activé par défaut. Sur l'autoradio, il se coupe dans Réglages › Annonces de Vera. Le porteur veut aussi pouvoir le régler depuis Vera Mobile.

## Ce qui est fait côté Vera (1.1.2, PR #141, sur `main`)

- **`core/sync`** : `SettingKeys.ANNOUNCEMENTS` contient maintenant `ceinture`. Le changement de réglage `announce.ceinture` (booléen) passe la liste blanche, comme `announce.pause`.
- **Données envoyées** : dans `SyncData`, `announcements` contient `"ceinture": true|false`, en premier (`app/.../phone/PhoneData.kt`).
- **Changement reçu** : Vera applique `announce.ceinture` à l'arrêt, comme les autres annonces (`app/.../phone/ChangeSettings.kt`).
- **Protocole** : 6, inchangé. L'ajout est compatible avec les versions précédentes. Voir la ligne « Ceinture (1.1.2) » dans [`docs/vera-mobile.md`](../vera-mobile.md).

## Ce qui est demandé à Vera Mobile

1. **Ajouter la ligne** dans `VeraValues.ANNOUNCEMENTS` (`mobile/src/main/java/com/fasosoft/vera/mobile/data/VeraValues.kt`), en premier : `"ceinture" to "Ceinture au démarrage"`. Vera l'affiche aussi en tête de ses annonces.
2. **Ne la montrer que si Vera envoie la clé**, c'est-à-dire si `settings.announcements` contient `"ceinture"`. Une Vera antérieure à 1.1.2 refuse ce changement (état `UNKNOWN`) : la ligne doit donc rester cachée pour elle. Aujourd'hui, `VeraValues.announce` met `true` par défaut quand une clé manque, ce qui afficherait un réglage qui n'existe pas sur cette Vera.
3. **Envoyer le changement** sous la forme `announce.ceinture`, avec une valeur booléenne. Le chemin est le même que pour les autres annonces (`VeraSheets`).
4. **Tests** à prévoir :
   - ligne cachée sans la clé ;
   - ligne affichée avec la valeur reçue ;
   - changement envoyé avec la bonne clé.

## Essai attendu

Couper « Ceinture au démarrage » sur le téléphone, puis se relier à Vera. Au démarrage suivant, après au moins 10 minutes contact coupé, Vera salue sans rappeler la ceinture. Le réglage apparaît aussi coupé dans Réglages › Annonces de Vera, sur l'autoradio.

## Suivi

Quand c'est fait, Dev Vera Mobile met l'état de cette demande à « fait (Vera Mobile x.y.z) » en haut de ce fichier, dans sa propre PR. Pour toute question sur la partie Vera ou sur le protocole, passer par le porteur vers Dev Vera Auto.
