package com.fasosoft.vera.core.support

import java.time.Duration
import java.time.Instant

/** Résultat d'un essai sur l'autoradio (v0.40). */
enum class TrialResult { TODO, OK, PROBLEM }

/** Un cas d'essai : sa version, ce qu'on vérifie et comment le faire. */
data class TrialCase(val id: String, val version: String, val title: String, val how: String)

/**
 * Les essais sur l'autoradio (v0.40 : 30, v0.42 : 34, v0.43 : 36, v0.44 : 39, v0.45 : 42,
 * v0.46 : 44, v0.47 : 46, v0.48 : 48, v0.56 : 53, v0.63 : 67,
 * v0.67 : 70) : ce qui doit marcher avant la v1.0,
 * à cocher dans l'appli et joint au rapport d'essai.
 */
object Trials {
    val all: List<TrialCase> = listOf(
        TrialCase(
            "service",
            "Base",
            "Service de l'autoradio relié",
            "Journal : « Autoradio : service com.syu.ms relié »",
        ),
        TrialCase(
            "reveil",
            "Base",
            "Mot de réveil moteur tournant",
            "Dire « Vera », moteur tournant et musique allumée",
        ),
        TrialCase(
            "demarrage",
            "Base",
            "Démarrage à froid",
            "Couper puis remettre le contact : Vera salue en moins de 20 s",
        ),
        TrialCase("son", "v0.33", "Monter et baisser le son", "« monte le son », « baisse le son »"),
        TrialCase("muet", "v0.33", "Couper et remettre le son", "« coupe le son », puis « remets le son »"),
        TrialCase("volume", "v0.33", "Volume à un niveau", "« volume à quinze »"),
        TrialCase(
            "frequence",
            "v0.33",
            "Radio sur une fréquence",
            "« mets la radio quatre-vingt-seize virgule quatre »",
        ),
        TrialCase("station", "v0.33", "Station suivante et précédente", "« station suivante », « station précédente »"),
        TrialCase("source", "v0.33", "Changer de source", "« mets la musique du téléphone », « passe sur la clé USB »"),
        TrialCase("lumiere", "v0.33", "Luminosité", "« baisse la luminosité » (autoriser la première fois)"),
        TrialCase("wifi", "v0.33", "Wi-Fi", "« coupe le Wi-Fi », puis « allume le Wi-Fi »"),
        TrialCase(
            "repertoire",
            "v0.34",
            "Répertoire du téléphone",
            "« mets à jour le répertoire » ; journal « répertoire reçu »",
        ),
        TrialCase("appel-nom", "v0.34", "Appeler un contact", "« appelle » suivi du nom d'un contact"),
        TrialCase("appel-numero", "v0.34", "Composer un numéro", "« compose le » suivi du numéro dit par paires"),
        TrialCase("raccrocher", "v0.34", "Rappeler et raccrocher", "« rappelle », puis « raccroche »"),
        TrialCase(
            "itineraire",
            "v0.34",
            "Itinéraire vers une ville",
            "« emmène-moi à Ouaga », « direction Bobo-Dioulasso » : le guidage démarre dans Maps (v0.76)",
        ),
        TrialCase("service-proche", "v0.34", "Service proche", "« la station la plus proche »"),
        TrialCase("moteur", "v0.35", "Mesures du moteur", "« régime moteur », « comment va le moteur » (OBD relié)"),
        TrialCase(
            "jour",
            "v0.35",
            "Infos du jour",
            "« prochain jour férié », « dans combien de jours est la Tabaski »",
        ),
        TrialCase("calcul", "v0.35", "Calcul", "« combien font douze fois trente » : 360"),
        TrialCase("causerie", "v0.36", "Blague et proverbe", "Deux blagues différentes, puis un proverbe"),
        TrialCase("annonce", "v0.37", "Annonce d'un appel entrant", "Se faire appeler : Vera dit qui appelle"),
        TrialCase("decrocher", "v0.37", "Décrocher à la voix", "Pendant la sonnerie : « Vera, décroche »"),
        TrialCase(
            "bloc-radio",
            "v0.37",
            "Radio dans le bloc musique",
            "Station ou fréquence affichée ; suivant change de station",
        ),
        TrialCase(
            "bloc-telephone",
            "v0.37",
            "Musique du téléphone dans le bloc",
            "Titre et artiste affichés ; suivant, pause, précédent",
        ),
        TrialCase(
            "alerte-boucle",
            "v0.38",
            "Signal en boucle",
            "Dépasser le seuil : la phrase, puis le signal en boucle",
        ),
        TrialCase(
            "alerte-arret",
            "v0.38",
            "Arrêt sous le seuil",
            "Ralentir sous le seuil : le signal s'arrête aussitôt",
        ),
        TrialCase(
            "alerte-duree",
            "v0.38",
            "Durée de la boucle",
            "45 s en ville, 1 min sur route, 1 min 30 sur autoroute, puis rappel",
        ),
        TrialCase("silence", "v0.39", "Faire taire Vera", "Bouton « Arrête de parler », puis touche voix du volant"),
        TrialCase(
            "annonce-off",
            "v0.39",
            "Annonce des appels coupée",
            "Son : décocher l'annonce, puis un appel : Vera se tait",
        ),
        TrialCase(
            "deux-tours",
            "v0.42",
            "Dialogue à deux tours",
            "« Appelle », puis le nom quand Vera demande « Qui ? »",
        ),
        TrialCase(
            "confirmation",
            "v0.42",
            "Confirmation",
            "« Coupe le Bluetooth » : Vera demande ; « non » laisse tomber, « oui » coupe",
        ),
        TrialCase("annule", "v0.42", "Annuler", "« Monte le son », puis « annule » dans les 10 secondes"),
        TrialCase(
            "interruption",
            "v0.42",
            "Interrompre à la voix (essai)",
            "Réglages › Voix : activer l'interruption, puis « stop » pendant qu'elle parle",
        ),
        TrialCase(
            "barre-cinq",
            "v0.43",
            "Un seul accueil, cinq entrées",
            "Accueil, Vera, Voiture, Applis, Réglages, depuis l'accueil et depuis un autre écran",
        ),
        TrialCase(
            "conduite-partout",
            "v0.43",
            "Mode conduite partout",
            "Ouvrir Carburant à l'arrêt, puis rouler : l'écran de conduite le couvre",
        ),
        TrialCase(
            "suggestion",
            "v0.44",
            "Suggestion touchée",
            "Écoute : toucher « Quelle heure est-il » : Vera répond comme si on l'avait dit",
        ),
        TrialCase(
            "essai-signal",
            "v0.44",
            "Essayer le signal",
            "Vitesse et alertes : « Essayer le signal », ou « Vera, essaie le signal » : phrase puis bip, assez fort",
        ),
        TrialCase(
            "annuler-suppression",
            "v0.44",
            "Annuler une suppression",
            "Carburant : « Supprimer » un plein, puis « Annuler » : le plein revient",
        ),
        TrialCase(
            "demarrage-guide",
            "v0.45",
            "Démarrage guidé",
            "Réglages › Diagnostic › Démarrage guidé : les six étapes, chaque autorisation demandée à son étape",
        ),
        TrialCase(
            "saisie-arret",
            "v0.45",
            "Pas de clavier en roulant",
            "Au-dessus de 10 km/h, « Corriger le compteur » ne s'ouvre pas ; une fenêtre ouverte se ferme",
        ),
        TrialCase("miles", "v0.45", "Kilométrage en miles", "Suivi et fiche : les miles à côté des km, plus petits"),
        TrialCase(
            "internet-coupe",
            "v0.46",
            "Internet coupé par défaut",
            "Réglages › Internet et mises à jour › Internet : « Coupé » ; Mise à jour propose seulement les réglages",
        ),
        TrialCase(
            "maj-internet",
            "v0.46",
            "Mise à jour par internet",
            "Internet autorisé (partage du téléphone) : « Chercher une mise à jour », télécharger, installer",
        ),
        TrialCase(
            "drive-relier",
            "v0.47",
            "Relier Google Drive",
            "Sauvegarde › Google Drive : code tapé sur le téléphone, puis « Sauvegarde envoyée »",
        ),
        TrialCase(
            "drive-restaurer",
            "v0.47",
            "Restaurer depuis Drive",
            "Google Drive › Restaurer depuis Drive : choisir la sauvegarde du jour, mot de passe, données revenues",
        ),
        TrialCase(
            "pdf-carnet",
            "v0.48",
            "Carnet en PDF",
            "Trajets › Envoyer le carnet › Ce mois-ci › PDF : le PDF s'ouvre sur le téléphone",
        ),
        TrialCase(
            "releve-can",
            "v0.48",
            "Relevé du boîtier CAN",
            "Réglages › Diagnostic › Boîtier CAN : tourner chaque molette de la clim, puis Envoyer le relevé",
        ),
        TrialCase(
            "clim-voix",
            "v0.54",
            "Clim dite par Vera",
            "Contact mis : « Vera, état de la clim » ; changer une molette et redemander (degrés, ventilation, air)",
        ),
        TrialCase(
            "bilan-trajet",
            "v0.55",
            "Bilan de fin de trajet",
            "Rouler au moins 3 km puis rester arrêté 4 min : Vera dit la note et le bilan s'ouvre une minute",
        ),
        TrialCase(
            "pause-fatigue",
            "v0.55",
            "Pause après 2 h de route",
            "Long trajet : après 2 h (1 h 30 de nuit), Vera propose une pause et la station la plus proche",
        ),
        TrialCase(
            "controles",
            "v0.56",
            "Contrôles avant départ",
            "Voiture › Contrôles avant départ : cocher, « C'est fait » ; Vera n'en reparle pas avant 7 jours",
        ),
        TrialCase(
            "restauration-guide",
            "v0.56",
            "Restaurer depuis le démarrage guidé",
            "Réglages › Diagnostic › Démarrage guidé, étape 1 : « Depuis la clé USB » ouvre la sauvegarde",
        ),
        // v0.63 : les essais des thèmes et des v0.57 à v0.62
        TrialCase(
            "themes",
            "v0.51",
            "Les 9 thèmes, de nuit et de jour",
            "Réglages › Accueil et apparence : chaque thème s'ouvre sans planter, lisible au soleil",
        ),
        TrialCase(
            "synapse-libre",
            "v0.57",
            "Accueil libre de Synapse",
            "À l'arrêt, quatre flèches : glisser, agrandir, masquer un bloc ; Terminer ; redémarrer : gardé",
        ),
        TrialCase(
            "reglages-ranges",
            "v0.58",
            "Réglages en neuf tuiles",
            "Réglages : ouvrir chaque tuile ; Conduite, Annonces, Diagnostic, Internet, À propos",
        ),
        TrialCase(
            "annonces",
            "v0.58",
            "Annonces de Vera",
            "Réglages › Annonces : couper « pause après 2 h », Sons de Vera › Changer ; « ouvre les annonces »",
        ),
        TrialCase(
            "dock-moteur",
            "v0.59",
            "Moteur dans la barre du bas",
            "Accueil de chaque thème : Moteur ouvre l'écran Moteur (Horizon : à côté de Voiture)",
        ),
        TrialCase(
            "voiture-clim",
            "v0.59",
            "Santé et Clim dans Voiture",
            "Voiture : le bandeau Santé ouvre Mon véhicule ; contact mis, la tuile Clim suit les molettes",
        ),
        TrialCase(
            "drive-rappel",
            "v0.60",
            "Rappel de la sauvegarde Drive",
            "Tuile Sauvegarde « Drive : il y a N jours » ; internet coupé : Autoriser internet sur l'écran Drive",
        ),
        TrialCase(
            "note-carnet",
            "v0.60",
            "Note de conduite au carnet",
            "Après un trajet de 3 km ou plus : « note N/10 » sur la ligne et note moyenne de la semaine",
        ),
        TrialCase(
            "controles-probleme",
            "v0.60",
            "Problème aux contrôles",
            "Contrôles : deux appuis sur un point = Problème ; au démarrage suivant, Vera le rappelle",
        ),
        TrialCase(
            "que-dire",
            "v0.61",
            "Que dire à Vera",
            "« Vera, aide » : réponse puis la page ; bouton « Que dire à Vera » de l'écran d'écoute",
        ),
        TrialCase(
            "suggestions",
            "v0.61",
            "Suggestions selon le moment",
            "Écran d'écoute à l'arrêt puis en roulant : les quatre suggestions changent",
        ),
        TrialCase(
            "synapse-voix",
            "v0.61",
            "« Modifie l'accueil » et Annuler",
            "Synapse à l'arrêt : « Vera, modifie l'accueil », déplacer un bloc, puis Annuler",
        ),
        TrialCase(
            "lieux-trajet",
            "v0.62",
            "Départ et arrivée d'un trajet",
            "Après un trajet : Trajets › Lieux ; toucher Départ ouvre l'appli de navigation",
        ),
        TrialCase(
            "lieux-trace",
            "v0.62",
            "Tracé complet",
            "Réglages › Conduite › Positions › Tracé complet, rouler : le tracé suit la route ; l'effacer",
        ),
        // v0.67 : Vera Mobile, lot M0 « Liaison » (ADR 0041)
        TrialCase(
            "mobile-association",
            "v0.67",
            "Associer Vera Mobile",
            "Réglages › Téléphones associés › Associer ; scanner le QR code, même code des deux côtés : « Associé »",
        ),
        TrialCase(
            "mobile-vingt",
            "v0.67",
            "Vingt liaisons sur vingt",
            "Vera Mobile › Essai de 20 liaisons : « 20/20 » ; le compte rendu arrive au journal de Vera",
        ),
        TrialCase(
            "mobile-musique",
            "v0.67",
            "Musique et appels gardés",
            "Pendant l'essai, musique du téléphone en Bluetooth : elle ne coupe pas ; un appel passe ensuite",
        ),
        // v0.69 : association d'après la maquette 11 (protocole 2, ADR 0042), avec Vera Mobile à jour
        TrialCase(
            "mobile-code-expire",
            "v0.69",
            "QR code de 2 minutes",
            "Associer, ne rien scanner : compte à rebours, ambre à 20 s, puis « Code expiré » ; « Nouveau code »",
        ),
        TrialCase(
            "mobile-arret",
            "v0.69",
            "Association à l'arrêt seulement",
            "En roulant : bouton « À l'arrêt seulement », « associe mon téléphone » refusé, QR code annulé",
        ),
        TrialCase(
            "mobile-retirer",
            "v0.69",
            "Retirer un téléphone",
            "Retirer › confirmer : « X retiré » glisse vers la droite ; le téléphone ne se relie plus",
        ),
        // v0.70 : données de Vera copiées sur le téléphone (protocole 3, ADR 0043)
        TrialCase(
            "mobile-donnees",
            "v0.70",
            "Données sur le téléphone",
            "Après un trajet, relier Vera Mobile : trajet, compteur et pleins identiques ; journal « synchronisé »",
        ),
        // v0.71 : changements du téléphone, appliqués à l'arrêt (protocole 4, ADR 0044)
        TrialCase(
            "mobile-changement",
            "v0.71",
            "Plein saisi sur le téléphone",
            "Plein saisi sur Vera Mobile en roulant : « attend l'arrêt », puis appliqué à l'arrêt, une seule fois",
        ),
        // v0.72 : sauvegarde chiffrée copiée sur le téléphone (protocole 5, ADR 0045)
        TrialCase(
            "mobile-sauvegarde",
            "v0.72",
            "Sauvegarde sur le téléphone",
            "Vera Mobile copie la sauvegarde ; la rendre à Vera : notification, puis restauration avec le mot de passe",
        ),
        // v1.1.1 : demande du porteur du 30 déc.
        TrialCase(
            "phrases-dans-le-journal",
            "v1.1.1",
            "Phrases non comprises dans le journal",
            "Réglages › Diagnostic : activer « Garder les 20 dernières phrases non comprises », dire une phrase " +
                "que Vera ne comprend pas, puis Partager : le fichier reçu a la section « Phrases non comprises »",
        ),
        // v1.1.0 : demandes du porteur du 30 déc. et rapport d'essai du 28 déc.
        TrialCase(
            "ceinture-au-demarrage",
            "v1.1.0",
            "Rappel de la ceinture au démarrage",
            "Contact coupé plus de 10 minutes, puis démarrer : après la salutation, Vera rappelle d'attacher " +
                "sa ceinture ; Réglages › Annonces de Vera permet de couper ce rappel",
        ),
        TrialCase(
            "conso-en-roulant",
            "v1.1.0",
            "Consommation raisonnable en roulant",
            "Moteur › Consommation pendant un trajet en ville : plus de valeurs à plusieurs centaines de L/100 ; " +
                "sous 20 km/h, la valeur est en L/h ; « quelle est ma consommation » le dit aussi",
        ),
        TrialCase(
            "voix-sans-fausse-alerte",
            "v1.1.0",
            "Pas de « phrase sans fin » après le réveil",
            "Après un réveil de l'autoradio, le journal montre « moteur de synthèse déconnecté, relancé » " +
                "puis « Voix prête », sans « phrase sans fin » juste après",
        ),
        TrialCase(
            "emmene-moi",
            "v1.1.0",
            "« Emmène-moi à Ouaga » compris",
            "Dire « Vera, emmène-moi à Ouaga » plusieurs fois : le guidage se lance à chaque fois",
        ),
        // v0.82.1 : retours du rapport d'essai du 21 déc.
        TrialCase(
            "voix-apres-veille",
            "v0.82.1",
            "Vera parle dès le réveil de l'autoradio",
            "Couper le contact une heure, puis démarrer : l'accueil est dit ; au journal, " +
                "pas de « phrase sans fin » (au plus « moteur de synthèse déconnecté, relancé »)",
        ),
        TrialCase(
            "journal-obd-calme",
            "v0.82.1",
            "Journal lisible moteur coupé",
            "Autoradio allumé moteur coupé 5 minutes, puis démarrer : une seule ligne « la voiture ne répond pas », " +
                "puis « La voiture répond de nouveau, après N essai(s) »",
        ),
        TrialCase(
            "journal-en-fichier",
            "v0.82.1",
            "Journal de diagnostic reçu en fichier",
            "Réglages › Diagnostic › Enregistrer (ou Partager) : un fichier vera-diagnostic-….txt arrive " +
                "sur le téléphone par Bluetooth, lisible, sans numéros de téléphone ajoutés",
        ),
        // v0.82 : demande 4 de Vera Mobile, historique des entretiens faits
        TrialCase(
            "historique-entretiens",
            "v0.82",
            "Historique des entretiens sur le téléphone",
            "Vera Mobile (une fois son lot fait) › Suivi › un entretien fait plusieurs fois › Historique : " +
                "toutes les dates et kilométrages notés sur Vera, du plus récent au plus ancien",
        ),
        // v0.80 : demande 3 de Vera Mobile, le téléphone qui oublie Vera la fait retirer
        TrialCase(
            "telephone-oublie",
            "v0.80",
            "Oublier Vera depuis le téléphone",
            "Vera Mobile (une fois son lot fait) › Oublier cette Vera, près de l'autoradio : " +
                "le téléphone disparaît de Téléphones associés (« retiré à sa demande ») et une place se libère",
        ),
        // v0.79 : réponses écrites, voix plus forte que la musique, thèmes
        TrialCase(
            "voix-plus-forte",
            "v0.79.1",
            "Vera parle plus fort que la musique",
            "Musique en marche, « Vera, quelle heure est-il » : la voix passe nettement au-dessus de la musique, " +
                "sans barre de volume ; le volume ne change pas",
        ),
        TrialCase(
            "reponses-ecrites",
            "v0.79",
            "Les réponses de Vera restent écrites",
            "« Vera, ouvre le carnet » : la réponse s'écrit en bas du carnet le temps de la lire ; " +
                "« c'est terminé » : la réponse reste avant que l'écran se ferme",
        ),
        // v0.78 : marque, modèle, année, carrosserie et couleur du véhicule (demande 2 de Vera Mobile)
        TrialCase(
            "modele-vehicule",
            "v0.78",
            "Modèle et couleur du véhicule",
            "Véhicules et conducteurs › Modèle : Toyota, Corolla LE, 2014, Berline, Blanc ; " +
                "Vera Mobile dessine la voiture d'après eux",
        ),
        // v0.77 : carnet de trajets (détail à gauche, jours repliables, Voir sur Maps)
        TrialCase(
            "carnet-detail",
            "v0.77",
            "Détail d'un trajet et jours repliables dans le carnet",
            "Toucher un trajet : détail à gauche, semaine et mois visibles ; toucher un jour le replie ; " +
                "« Voir sur Maps » montre l'itinéraire",
        ),
        // v0.76 : retours du rapport d'essai du 13 déc.
        TrialCase(
            "voix-sans-relance",
            "v0.76",
            "Vera répond à chaque commande sans se relancer",
            "« thème néon », « thème Synapse », « mode nuit » de suite : réponse à chaque fois, " +
                "aucune ligne « moteur relancé » au journal",
        ),
        // v0.75 : copie pour le téléphone dans la sauvegarde
        TrialCase(
            "sauvegarde-copie-telephone",
            "v0.75",
            "Données de Vera lues sur le téléphone depuis Google Drive",
            "Sauvegarde envoyée sur Drive, puis Vera Mobile relié à Google : " +
                "il affiche les données, sans positions ; une restauration sur Vera marche toujours",
        ),
        // v0.74 : boîtier OBD en Wi-Fi et Vera Mobile ensemble
        TrialCase(
            "obd-wifi-telephone",
            "v0.74",
            "Boîtier OBD en Wi-Fi et Vera Mobile en même temps",
            "Moteur relié, relier Vera Mobile : le Wi-Fi du boîtier tient-il ? " +
                "Envoyer le journal (lignes « Wi-Fi » et « Téléphone : liaison terminée »)",
        ),
        // v0.73 : Bluetooth coupé avec un téléphone associé
        TrialCase(
            "bluetooth-telephone",
            "v0.73",
            "Bluetooth coupé avec un téléphone associé",
            "Couper le Bluetooth : bandeau et « Activer » dans Téléphones associés ; " +
                "après une minute, Vera propose de l'allumer",
        ),
    )

    /** « 12 OK · 2 problèmes · 16 à faire ». */
    fun counts(results: Map<String, TrialResult>): Map<TrialResult, Int> =
        TrialResult.entries.associateWith { result -> all.count { (results[it.id] ?: TrialResult.TODO) == result } }

    /** Section du rapport d'essai : une ligne par cas, avec son résultat. */
    fun report(results: Map<String, TrialResult>): String = buildString {
        val counts = counts(results)
        appendLine("## Essais sur l'autoradio")
        appendLine()
        appendLine(
            "${counts[TrialResult.OK]} OK, ${counts[TrialResult.PROBLEM]} problème(s), " +
                "${counts[TrialResult.TODO]} à faire.",
        )
        appendLine()
        appendLine("| Version | Essai | Résultat |")
        appendLine("| --- | --- | --- |")
        all.forEach { case ->
            val result = when (results[case.id] ?: TrialResult.TODO) {
                TrialResult.OK -> "OK"
                TrialResult.PROBLEM -> "**Problème**"
                TrialResult.TODO -> "à faire"
            }
            appendLine("| ${case.version} | ${case.title} | $result |")
        }
    }

    /** Résultats lus depuis le texte enregistré (« son=OK;muet=PROBLEM »). */
    fun decode(text: String?): Map<String, TrialResult> = text.orEmpty().split(';').mapNotNull { pair ->
        val (id, value) = pair.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
        TrialResult.entries.firstOrNull { it.name == value }?.let { id to it }
    }.toMap()

    fun encode(results: Map<String, TrialResult>): String =
        results.filterValues { it != TrialResult.TODO }.entries.joinToString(";") { "${it.key}=${it.value.name}" }
}

/**
 * Stabilité (v0.40) : plantages et démarrages de Vera, comptés depuis [since] (dernière remise à
 * zéro ou installation). Critère de la v1.0 : 14 jours sans plantage.
 */
data class Stability(val crashes: List<Instant>, val starts: List<Instant>, val since: Instant) {
    fun summary(now: Instant): String {
        val days = Duration.between(since, now).toDays()
        val crashCount = crashes.count { !it.isBefore(since) }
        val lastCrash = crashes.filter { !it.isBefore(since) }.maxOrNull()
        val quiet = Duration.between(lastCrash ?: since, now).toDays()
        val crashWords = when (crashCount) {
            0 -> "aucun plantage"
            1 -> "1 plantage"
            else -> "$crashCount plantages"
        }
        return "$crashWords en ${dayWords(days)}, ${dayWords(quiet)} sans plantage, " +
            "${starts.count { !it.isBefore(since) }} démarrage(s) de Vera"
    }

    private fun dayWords(days: Long) = if (days <= 1) "$days jour" else "$days jours"

    companion object {
        /** On garde les 50 derniers instants de chaque sorte. */
        const val KEPT = 50
    }
}
