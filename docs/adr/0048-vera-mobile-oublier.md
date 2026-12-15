# 0048 — Le téléphone qui oublie Vera retire son association (protocole 6)

- **Statut** : Acceptée (Vera v0.80 ; côté téléphone : discussion Dev Vera Mobile, après Vera Mobile 0.15)
- **Date** : 2026-12-15
- **Complète** : [0042](0042-vera-mobile-association.md), [0044](0044-vera-mobile-changements.md)

## Contexte

Demande 3 de « Dev Vera Mobile » (document commun du protocole), feu vert du porteur le 15 déc. : sur le téléphone, « Oublier cette Vera » efface tout ce qui vient de Vera, mais Vera gardait l'association. Le téléphone oublié occupait l'une des 3 places et son secret restait valable tant que le conducteur ne le retirait pas lui-même.

## Décision

- **Protocole 6** (`SyncProtocol.VERSION = 6`, `MIN_VERSION` toujours 2) : message `forget` (téléphone → Vera, chiffré, sans contenu, à tout moment après `welcome`) ; Vera retire l'association de **ce** téléphone, répond `forgotten` (`ok`), puis ferme la liaison sans attendre `bye`.
- Accepté **même en roulant** : retirer ne demande rien au conducteur et ne touche à rien d'autre.
- Même effet que « Retirer » sur l'écran Téléphones associés (`phone/PhoneForget`) : secret effacé, place libérée, **changements en attente de ce téléphone abandonnés** (`ChangeBook.abandon`, motif `oublie` ; chaque changement retient désormais le téléphone qui l'a envoyé, `ChangeEntry.from`, vide pour les anciens), écoute Bluetooth arrêtée s'il n'y a plus de téléphone.
- Côté téléphone : `ForgetSync.phone(link)` ; sous le protocole 6, il n'envoie rien et renvoie faux.
- Journal : le fait et le nombre de changements abandonnés, jamais le nom. Écran Téléphones associés ouvert : le téléphone disparaît et un message « … retiré à sa demande » glisse.

## Conséquences

- Un téléphone recompilé avec ce `core:sync` annonce le protocole 6, qu'une Vera 0.79 refuse (« version ») : mettre Vera à jour d'abord.
- Une Vera plus ancienne qui recevrait `forget` sur une séance plus basse fermerait la liaison en erreur : le téléphone ne l'envoie qu'au protocole 6.
