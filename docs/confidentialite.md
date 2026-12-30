# Règles de confidentialité de Vera

Dernière mise à jour : 12 décembre 2026

Vera est une assistante vocale en français pour autoradio Android, éditée par **FasoSoft** (Ouagadougou, Burkina Faso) et publiée comme logiciel libre sous licence Apache 2.0. Ces règles décrivent ce que Vera fait des données de ses utilisateurs.

## En bref

- Vera fonctionne **sans internet** : tout se passe sur l'autoradio.
- FasoSoft **n'exploite aucun serveur** pour Vera et **ne reçoit aucune donnée** de ses utilisateurs.
- Vera ne contient **ni publicité, ni mesure d'audience, ni traceur**.
- Internet est **coupé par défaut**. S'il est autorisé par le conducteur, Vera ne joint que GitHub, qui héberge ses mises à jour, et, si le conducteur la relie, sa sauvegarde Google Drive.

## Ce que Vera garde, sur l'autoradio seulement

- Suivi de la voiture : compteur, échéances (assurance, visite technique), entretiens notés.
- Pleins de carburant : date, litres, montant.
- Carnet de trajets : jour, heure, durée, distance et note de conduite sur 10 ; effacés après 13 mois, sauf ceux qui ont des positions.
- **Positions des trajets**, au choix du conducteur (Réglages › Conduite › Positions des trajets) : départ et arrivée (choix par défaut), tracé complet, ou rien. Elles restent sur l'autoradio jusqu'à ce que le conducteur les efface (par trajet, ou toutes depuis « Tes données »), et ne sortent que dans la sauvegarde chiffrée, vers Vera Mobile si tu l'autorises (voir plus bas), ou vers Google Maps quand tu touches « Voir sur Maps » dans le détail d'un trajet : le départ, l'arrivée et au plus 8 points du tracé sont alors passés à l'appli Maps pour qu'elle trace l'itinéraire (avec internet, Google les reçoit). Aucune adresse n'est cherchée sur internet ; elles ne figurent pas dans le carnet envoyé par Bluetooth.
- Véhicules et conducteurs : nom du véhicule (et, si tu les donnes, marque, modèle, année, carrosserie et couleur), prénom du conducteur, fiches et réglages de vitesse.
- Réglages de l'appli : thème, son, voix, écran d'accueil, raccourcis.
- Journal de diagnostic : lignes de fonctionnement, sans nom ni numéro de téléphone ; compteurs de démarrages, de plantages et de compréhension. Sur option (Réglages › Diagnostic, désactivée par défaut), les 20 dernières phrases non comprises, numéros masqués, pour améliorer la compréhension : elles peuvent contenir un nom dit à voix haute.
- **Téléphones associés à Vera Mobile** : nom du téléphone, date de la dernière liaison et clé secrète de liaison, chiffrée par le coffre d'Android de l'autoradio. Ils n'entrent jamais dans les sauvegardes ; un téléphone se retire depuis Réglages › Téléphones associés (« Retirer », avec confirmation), ou depuis Vera Mobile (« Oublier cette Vera » le retire aussi de Vera, avec ses changements en attente).
- **Copie sur le téléphone (Vera Mobile)** : un téléphone associé peut copier les données de Vera (véhicule, entretiens, papiers, contrôles, pleins, trajets, dernières mesures du moteur et de la clim, réglages). La copie passe en Bluetooth, chiffrée, sans internet. Les positions des trajets ne partent que si tu l'autorises sur Vera (Réglages › Conduite) **et** sur le téléphone. Rien n'est copié de l'audio, du répertoire ni du journal.
- **Changements venus du téléphone (Vera Mobile)** : un plein, un entretien fait, un intervalle, les contrôles, une échéance ou un réglage autorisé, gardés sur l'autoradio jusqu'à leur application (à l'arrêt), puis les 200 derniers pour l'écran « Reçu des téléphones ». Ils n'entrent jamais dans les sauvegardes ; le journal ne note que leur type.
- **Sauvegarde sur le téléphone (Vera Mobile)** : un téléphone associé peut garder une copie de la sauvegarde de Vera, **toujours chiffrée par ton mot de passe** (personne ne peut la lire sans lui ; Vera Mobile ne l'ouvre que si tu tapes ce mot de passe sur le téléphone), et la rendre à Vera pour la restaurer. Vera garde la copie préparée 20 heures et les trois dernières sauvegardes rendues.

Ces données restent dans la mémoire privée de l'appli, sur l'autoradio.

## Ce que Vera ne garde jamais

- **Les sons du micro** : les phrases sont reconnues sur place, hors ligne, puis oubliées.
- **Le répertoire du téléphone** (Bluetooth) : gardé en mémoire le temps de la connexion, jamais écrit ; ni nom ni numéro au journal.
- Les valeurs du boîtier CAN de la voiture (clim) et du boîtier OBD (moteur) : lues en mémoire ; seul le relevé que le conducteur choisit d'envoyer en sort.

## Autorisations Android

- **Position** : calculer la vitesse et les kilomètres, et garder les lieux des trajets selon le choix du conducteur.
- **Micro** : entendre le mot « Vera » et les demandes du conducteur.
- **Notification** : montrer que Vera veille.
- **Bluetooth** : boîtier OBD et envoi de fichiers au téléphone.
- **Stockage** : sauvegarde et mise à jour par clé USB ou carte SD.
- **Modifier les paramètres système** : régler la luminosité à la voix.
- **Installer des applis** : mettre Vera à jour.

Chaque autorisation se retire à tout moment dans Android ou depuis l'écran « Tes données » de Vera.

## Partage décidé par le conducteur

Vera n'envoie un fichier (rapport, carnet de trajets, relevé, sauvegarde) que lorsque le conducteur le demande : par Bluetooth vers son téléphone ou sur une clé USB. Ces fichiers ne passent par aucun serveur de FasoSoft.

**Vera Mobile**, l'appli du téléphone, se relie à Vera directement en Bluetooth, sans internet ni serveur, après association par un QR code affiché sur l'autoradio. Chaque message est chiffré (AES-256) avec une clé qui ne quitte pas les deux appareils. Elle copie les données de Vera, envoie des changements que Vera n'applique qu'à l'arrêt, et peut garder une copie chiffrée de la sauvegarde (voir plus haut).

## Internet (désactivé par défaut)

Le conducteur peut autoriser internet dans Réglages › Internet et mises à jour › Internet. Vera ne joint alors que :

- **GitHub**, qui héberge les mises à jour de Vera (api.github.com, github.com et ses serveurs de fichiers) : chercher et télécharger une nouvelle version de Vera. Aucune donnée personnelle n'est envoyée ; GitHub voit, comme pour toute page web, l'adresse IP de la connexion.
- **Google** (oauth2.googleapis.com, www.googleapis.com) : seulement si le conducteur relie sa sauvegarde Google Drive (voir ci-dessous), sur Vera ou sur Vera Mobile.

Toutes les connexions sont chiffrées (HTTPS). Vera refuse toute autre adresse.

## Sauvegarde sur Google Drive (facultative)

Si le conducteur relie son compte Google (code tapé sur son téléphone, sur google.com/device) :

- **Données Google demandées** : uniquement l'autorisation `drive.file`, qui ne permet d'accéder qu'aux fichiers que Vera a elle-même créés sur le Drive du conducteur. Vera ne voit **aucun autre fichier**, ni le nom, ni l'adresse e-mail, ni les contacts du compte Google.
- **Utilisation** : Vera envoie une sauvegarde par jour (fichiers nommés `vera-sauvegarde-…`), garde les 7 dernières et efface les plus anciennes, liste ces sauvegardes et en télécharge une quand le conducteur demande une restauration.
- **Copie pour le téléphone** (depuis Vera 0.75) : chaque sauvegarde contient aussi les données qu'affiche Vera Mobile (les mêmes que la copie Bluetooth : véhicule, entretiens, papiers, contrôles, pleins, trajets, dernières mesures, réglages), **jamais les positions des trajets**. Elle est chiffrée avec le reste ; Vera ne la reprend pas lors d'une restauration.
- **Chiffrement** : chaque sauvegarde est chiffrée sur l'autoradio (AES-256-GCM, clé tirée du mot de passe de sauvegarde par PBKDF2) avant l'envoi. Ce mot de passe n'est gardé nulle part : ni Google ni FasoSoft ne peuvent lire le contenu des sauvegardes.
- **Jetons** : le jeton de liaison est chiffré sur l'autoradio (Android Keystore) et n'entre pas dans les sauvegardes de Vera ; le jeton d'accès reste en mémoire. « Délier Google Drive » révoque l'accès auprès de Google et efface le jeton.
- **Partage** : les données reçues des API Google ne sont transmises à personne, ne servent à aucune publicité et ne sont lues par aucune personne.

### Vera Mobile et Google Drive (facultatif, désactivé par défaut)

Si le conducteur relie aussi son compte Google **sur son téléphone**, dans Vera Mobile (même code sur google.com/device) :

- **Données Google demandées** : la même autorisation `drive.file`, qui ne donne accès qu'aux sauvegardes que Vera a créées. Vera Mobile ne voit aucun autre fichier, ni le nom, ni l'adresse e-mail, ni les contacts du compte.
- **Utilisation** : Vera Mobile liste les sauvegardes de Vera, télécharge la plus récente et l'ouvre **sur le téléphone seulement**, avec le mot de passe de sauvegarde, pour afficher les données de la voiture loin d'elle. C'est le seul usage d'internet de Vera Mobile ; la liaison avec Vera reste en Bluetooth, sans internet.
- L'accès de Vera Mobile se retire dans Vera Mobile ou sur https://myaccount.google.com/permissions.

L'utilisation et le transfert vers toute autre application des informations reçues des API Google par Vera respectent les [règles relatives aux données des utilisateurs des services d'API Google](https://developers.google.com/terms/api-services-user-data-policy), y compris les exigences d'utilisation limitée (Limited Use).

## Conservation et suppression

- Dans Vera, Réglages › À propos › **Tes données** montre tout ce qui est gardé ; « Tout effacer » supprime toutes les données de l'appli.
- Les trajets sont effacés automatiquement après 13 mois ; ceux qui ont des positions restent jusqu'à ce que le conducteur efface ces positions.
- Désinstaller Vera efface toutes ses données de l'autoradio.
- Les sauvegardes sur Google Drive se suppriment depuis Google Drive ; l'accès de Vera se retire dans Vera (« Délier Google Drive ») ou sur https://myaccount.google.com/permissions.

## Enfants

Vera est faite pour les conducteurs et ne s'adresse pas aux enfants.

## Modifications

Toute modification de ces règles est publiée sur cette page, avec sa date.

## Contact

FasoSoft, Ouagadougou, Burkina Faso.
