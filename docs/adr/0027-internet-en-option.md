# 0027 — Internet en option, coupé par défaut ; mises à jour par GitHub

- **Statut** : Acceptée
- **Date** : 2026-12-11 (v0.46)
- **Remplace en partie** : la règle « rien qui demande internet » (décisions du 11 déc. 2026)

## Contexte

Le porteur veut des mises à jour par internet (v0.46) et une sauvegarde en ligne sur Google Drive (v0.47), à condition que l'accès à internet soit un réglage **désactivé par défaut**. Jusqu'ici, l'autorisation INTERNET ne servait qu'à joindre un boîtier OBD Wi-Fi sur son réseau local.

## Décision

- Réglage « Internet » (`VeraPreferences.internetAllowed`), faux par défaut ; l'autoriser demande une confirmation qui dit à quoi il sert ; le couper est immédiat.
- Un seul passage vers internet, `support/Online`. Chaque adresse, et chaque redirection suivie une à une, doit passer `core:support/OnlinePolicy` : internet autorisé, HTTPS sur le port 443, sans identifiant dans l'adresse, hôte de la liste (`api.github.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com` ; Google Drive s'y ajoutera en v0.47). Réponses bornées (1 Mo de texte, 120 Mo d'APK).
- `network_security_config` : aucun trafic HTTP en clair, autorités du système seulement. Le boîtier OBD (socket TCP locale) n'est pas concerné.
- Mises à jour : lecture de `repos/kouratoussaint/vera/releases` (`core:support/Releases`), APK téléchargé dans le cache, puis la vérification existante de la mise à jour par clé (même paquet, même signature, version plus récente) avant l'installation confirmée par Android.
- Canaux : « essai » = toute version publiée (pre-release, publiée automatiquement à la fusion d'une nouvelle version) ; « stable » = version promue après 3 jours sans ticket étiqueté `autoradio` (`promotion.yml`).
- Retour en arrière : Android refuse d'installer une version plus ancienne par-dessus ; Vera copie l'ancienne version stable sur la clé et guide sauvegarde → désinstallation → installation → restauration.
- Le journal ne note que l'hôte joint et le résultat ; rien de personnel n'est envoyé (seul un en-tête `User-Agent: Vera/<version>`).

## Conséquences

- Sans action du conducteur, Vera se comporte exactement comme avant.
- La CI publie désormais une version (pre-release) à chaque fusion d'une nouvelle `vera.versionName`.
- GitHub Pages doit être activé une fois par le propriétaire du dépôt (Settings › Pages › Source : GitHub Actions) ; le proxy de la session refuse cette API.
