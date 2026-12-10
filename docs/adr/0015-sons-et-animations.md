# 0015 — Sons et animations de Vera

- **Statut** : Acceptée
- **Date** : 2026-12-10

## Contexte

Jusqu'à la v0.15, Vera n'avait qu'un bip standard d'Android à l'ouverture de l'écoute, et seul l'orbe bougeait pendant l'écoute. Le conducteur ne pouvait pas savoir, sans regarder l'écran, si Vera l'écoutait, réfléchissait ou avait fini. L'analyse d'après la v0.14 propose une petite famille de signaux et des animations utiles ; le porteur les a toutes validées. L'autoradio a 2 Go de mémoire et tourne sous Android 8.1.

## Décision

- **Sept signaux** créés pour Vera, sans aucun son de marque : ouverture, « à toi », pas compris, fin, alerte de vitesse, rappel, problème du véhicule. Ils sont fabriqués par `scripts/sons/generer_sons.py` (notes de synthèse, OGG Vorbis, moins de 6 Ko chacun) et joués par `SoundPool` sur le canal choisi pour la voix (`VeraSounds`).
- **Musique baissée, pas coupée**, le temps d'un signal (focus audio « atténuation »). Pendant une conversation, la musique est déjà en pause.
- **Volumes** : signaux sous la voix, alerte de vitesse au niveau de la voix ; de 22 h à 6 h, signaux à 60 % et voix (alerte comprise) à 70 %, sur option (active par défaut). Logique sans Android dans `core:support` (`SoundPolicy`, `VoiceTuning`), testée.
- **Réglages** dans Son et mot de réveil : sons activés, discrets (ouverture, fin, alerte) ou coupés ; vitesse de la voix de 0,9 à 1,2 ; voix française hors ligne au choix (toucher une voix la fait entendre).
- **Orbe à trois états** (accueil d'Aurore, lanceur, écran d'écoute) : écoute (les barres battent à chaque mot entendu), réflexion (un arc tourne, un tour en 1,2 s), parole (impulsion à chaque mot prononcé, signalé par `onRangeStart` du moteur vocal). Le niveau du micro n'est pas lu : Vosk le garde pour lui ; les mots reconnus en tiennent lieu.
- **Animations** de 120 à 600 ms, faites d'opacité, de déplacements et d'agrandissements, jamais de flou : enfoncement à l'appui (96 %), arc de vitesse qui glisse (300 ms), alerte en fondu puis deux pulsations, anneau du score qui se remplit (600 ms), repère de la barre du bas, fondu enchaîné du bloc média, fondu du mode conduite, orbe qui grandit vers l'écran d'écoute (250 ms).
- **Règles** (`Motion`) : rien si les animations d'Android sont désactivées ; au-dessus de 10 km/h, aucune animation décorative. Restent permis en roulant : l'alerte, l'arc de vitesse, le fondu du mode conduite, l'orbe (il dit ce que fait Vera) et l'enfoncement à l'appui (retour au toucher).

## Conséquences

- Le conducteur entend où en est Vera sans regarder l'écran ; le mode discret ou coupé reste possible.
- Les sons se régénèrent à l'identique avec le script ; en changer un se fait dans le script, pas à la main.
- Le moteur vocal doit signaler les mots (`onRangeStart`, Android 8) pour l'impulsion de parole ; sinon l'orbe reste en état « parole » sans battre.
