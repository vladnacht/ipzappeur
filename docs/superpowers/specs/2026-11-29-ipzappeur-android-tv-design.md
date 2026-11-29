# IPZappeur, lecteur IPTV pour télé Android : conception de la v1

Date : 29 novembre 2026. Statut : approuvé par le propriétaire le 29 novembre 2026.
Maquette de référence : https://claude.ai/artifact/PEmgiemtehg8D9ZM7JV45w (cinq écrans 1920×1080 et une note de règles).

## 1. Intention et pourquoi

Les lecteurs IPTV installables aujourd'hui (IPTV Smarters, TiviMate et consorts) demandent un abonnement mensuel à l'application, en plus de l'abonnement au fournisseur IPTV. Pour une communauté de développeurs, des parents et des amis, c'est pénible et cher. IPZappeur est un lecteur IPTV gratuit, sans compte ni activation, qu'on installe soi-même sur une télé Android ou une box Android TV, et dans lequel on entre une seule fois les identifiants donnés par son fournisseur.

Le nom « IPZappeur » a été choisi par le propriétaire le 29 novembre 2026. Le nom affiché pourrait encore changer à peu de frais ; l'identifiant d'application, lui, ne change plus après la première publication (voir 7.8).

Public : l'auteur du projet (télé « LG » qui démarre sous Android, installée par clé USB), sa communauté de développeurs, ses parents et amis. Beaucoup d'utilisateurs ne sont pas techniques : l'interface doit être comprise sans explication, à la télécommande, à trois mètres de l'écran.

## 2. Objectifs de la v1

- Se connecter une fois avec des identifiants Xtream Codes (serveur, utilisateur, mot de passe) ou un lien M3U.
- Afficher les chaînes par catégories, avec le programme en cours et le suivant quand le fournisseur le donne.
- Zapper : haut et bas, saisie d'un numéro, liste par-dessus la vidéo, recherche par nom.
- Mettre des chaînes en favoris et les retrouver en tête de liste.
- Lire en plein écran avec la meilleure qualité que le flux permet, en profitant du décodage matériel de l'appareil.
- Encaisser les coupures : reconnexion automatique sans quitter la chaîne, et un choix clair si ça ne revient pas.
- Reprendre la dernière chaîne au lancement.
- S'installer et se mettre à jour par un simple fichier APK téléchargé depuis une page GitHub Releases.
- Rester légère et fluide sur une box à 1 Go de RAM : navigation sans saccade, zapping rapide, mémoire contenue, et aucune erreur qui fasse planter l'application (demande explicite du propriétaire, cibles en 7.10).

## 3. Non-objectifs de la v1

Pas dans cette version, à ne pas construire même si c'est tentant :

- Version webOS pour les vraies télés LG : c'est le chantier suivant, avec son propre document.
- VOD, séries, replay, enregistrement, time-shift, guide des programmes complet sur plusieurs jours.
- Plusieurs comptes ou fournisseurs en même temps, profils, contrôle parental par code.
- Publication sur Google Play ou le LG Content Store.
- Vérification de mise à jour depuis l'application.
- Lecture sur téléphone ou tablette, interface tactile.
- Autre langue que le français.
- Statistiques d'usage, télémétrie, compte en ligne.

## 4. Anti-objectifs

Ce qui ferait de la v1 un échec même si elle fonctionne techniquement :

- Une interface qu'un parent ne comprend pas sans aide, ou qui demande une souris ou un clavier.
- Une coupure de flux qui renvoie l'utilisateur à la liste ou à l'écran de connexion.
- Une image dégradée par rapport à ce que donne le même flux dans un autre lecteur sur le même appareil.
- Une application lourde ou lente sur une télé clone à 1 Go de RAM sous un Android ancien.
- Des identifiants du fournisseur envoyés ailleurs que chez le fournisseur.

## 5. Contraintes

- Appareils cibles : télés et box Android (Android TV certifié ou Android générique de type AOSP), pilotées à la télécommande. Android 6.0 (API 23) minimum : c'est le plancher des versions actuelles de Compose, Media3 et des bibliothèques AndroidX. La première version de ce document visait Android 5.0 ; la décision a été revue au moment du plan, le 29 novembre 2026, pour garder des bibliothèques à jour. Les box sous Android 5 sont hors cible. Aucune dépendance aux services Google : l'application doit tourner sans Play Store ni Play Services. La télé de référence du propriétaire a le Google Play Store : c'est un Android TV certifié, avec le lanceur et le clavier Leanback.
- Installation hors store : APK chargé par clé USB ou téléchargé depuis le navigateur de la télé. L'application doit apparaître dans le lanceur quel qu'il soit, lanceur Android TV ou lanceur Android classique.
- Fournisseurs : la grande majorité servent en HTTP clair, en MPEG-TS brut par défaut et en HLS sur demande. Beaucoup ont des listes de 10 000 à 30 000 chaînes.
- Matériel faible : une partie des box de la communauté n'ont que 1 Go de RAM, un processeur modeste et une sortie en 720p. C'est l'appareil de référence pour les performances, pas la télé du propriétaire.
- Connexions simultanées : la plupart des abonnements Xtream n'autorisent qu'une seule connexion à la fois (`max_connections`). L'application n'ouvre donc jamais deux flux en même temps : pas d'aperçu vidéo d'une autre chaîne, et le flux en cours est fermé avant d'ouvrir le suivant.
- Légalité : l'application est un lecteur neutre, comme TiviMate. Elle ne contient aucune chaîne ni aucun fournisseur ; l'utilisateur apporte son propre abonnement.
- Mode développeur et store LG : hors sujet pour cette v1 Android.

## 6. Approches envisagées

Trois façons de construire ont été comparées. Le propriétaire a retenu la A.

- **A. Deux applications natives, Android d'abord (retenue).** Android en Kotlin avec Compose for TV et Media3 ExoPlayer ; plus tard, webOS en application web avec le lecteur natif de la télé. Rien n'est partagé à part la maquette et le dialogue avec le serveur Xtream, qui tient en quelques centaines de lignes. Avantages : meilleure image et navigation la plus fluide sur chaque appareil, y compris les clones peu puissants. Coût : deux bases de code quand webOS arrivera.
- **B. Une seule application web, emballée en APK.** Le même HTML et JavaScript sur webOS et dans une WebView sur Android. Une seule base de code, mais sur Android la vidéo passe par le navigateur embarqué : pas de MPEG-TS, décodage 4K et HEVC incertain, navigation télécommande moins nette, performances médiocres sur 1 Go de RAM. Écartée : contredit les objectifs de qualité et de robustesse.
- **C. Logique partagée en Kotlin Multiplatform, interfaces natives.** Client Xtream, lecteur de M3U et favoris écrits une fois, compilés pour Android et en JavaScript pour webOS. Écartée pour la v1 : l'outillage coûte plus que les lignes économisées tant que la logique reste petite. À reconsidérer si le guide complet, le replay ou la VOD arrivent.

## 7. Décisions prises

### 7.1 Pile technique (choix du concepteur)

- Kotlin, Gradle, Android minSdk 23, compileSdk et targetSdk sur la dernière version stable au moment du build.
- Interface : Jetpack Compose avec la bibliothèque Compose for TV (`androidx.tv`), qui gère le focus à la télécommande.
- Vidéo : Media3 ExoPlayer avec les modules HLS et progressif (extracteur MPEG-TS), décodage matériel.
- Réseau : OkHttp ; JSON : kotlinx.serialization. Logos : Coil.
- Stockage : préférences et identifiants dans DataStore ; liste des chaînes et catégories dans un fichier JSON en cache privé, chargé en mémoire au lancement ; favoris et dernière chaîne dans DataStore. Pas de base de données en v1 : 30 000 chaînes en mémoire tiennent dans quelques mégaoctets. Si le filtrage devient lent au-delà, passer à Room sera un changement interne.
- Manifest : catégories `LEANBACK_LAUNCHER` et `LAUNCHER` toutes deux déclarées ; `android.hardware.touchscreen` et `android.software.leanback` non requis ; bannière 320×180 pour le lanceur TV ; trafic HTTP clair autorisé car les fournisseurs servent en HTTP.
- Aucune bibliothèque Google Play Services, aucun SDK d'analyse.

### 7.2 Connexion

- Deux onglets, Xtream et M3U, rien d'autre à l'écran. Le premier champ a le focus à l'ouverture.
- Xtream : l'adresse est normalisée (ajout de `http://` si absent, suppression de la barre finale, port conservé). L'application appelle `player_api.php` avec utilisateur et mot de passe. La réponse donne l'état du compte (`auth`, `status`, `exp_date`) et les formats de sortie autorisés (`allowed_output_formats`), mémorisés pour la lecture.
- M3U : téléchargement du fichier, lecture des lignes `#EXTINF` (nom, `group-title`, `tvg-logo`, `tvg-chno`, `tvg-id`) et de l'URL qui suit. Pas de programme en cours en mode M3U dans la v1.
- Messages d'erreur distincts et en français : serveur injoignable, identifiants refusés, abonnement expiré ou désactivé, lien M3U illisible. Le texte saisi est conservé après une erreur.
- Les identifiants sont gardés dans le stockage privé de l'application, sans chiffrement supplémentaire, comme le font les lecteurs du marché. Limite assumée : une télé rootée peut les lire. Ils ne sont jamais écrits dans les journaux.

### 7.3 Liste des chaînes

- Xtream : `get_live_categories` puis `get_live_streams` (tout d'un coup). Champs conservés : identifiant, numéro (`num`), nom, logo, catégorie, identifiant EPG, indicateur adulte.
- Ordre : catégories dans l'ordre du serveur ; chaînes par numéro. La catégorie « Favoris » est toujours en premier, puis « Toutes », puis les catégories du fournisseur.
- Contenu adulte : les chaînes marquées `is_adult` et les catégories dont le nom contient « adult », « xxx » ou « 18+ » sont masquées, sans réglage pour les afficher dans la v1 (choix du concepteur, parce que l'application vise des familles). Un réglage viendra si on le demande.
- Cache : la liste est rechargée au lancement si elle a plus de 24 heures, et à la demande depuis Paramètres. La navigation fonctionne depuis le cache même si le serveur ne répond pas.
- Panneau de droite de la liste : la tuile « Aperçu en direct » de la maquette n'est pas un second flux vidéo. Elle montre le logo de la chaîne focalisée en grand, ou la tuile d'initiales, et la vidéo en cours continue derrière le panneau assombri. Les lignes de la liste montrent le numéro et le nom ; le programme en cours ne s'affiche que pour la chaîne focalisée (panneau de droite) et la chaîne en lecture (barre d'infos). Le programme sur chaque ligne, comme sur la maquette, viendra avec le guide complet, hors v1.
- Favoris : ensemble d'identifiants de chaînes, local à l'appareil (en mode M3U, l'URL du flux sert d'identifiant). Basculé par un appui long sur OK sur une chaîne focalisée ou en cours de lecture, ou par la touche jaune quand la télécommande en a une. Un retour visuel immédiat (étoile) confirme l'action sans quitter l'écran.
- Recherche : filtre par nom, insensible aux accents et à la casse, déclenché au fil de la saisie avec un court délai.
- Programme en cours et suivant : `get_short_epg` avec deux entrées, pour la chaîne en lecture et la chaîne focalisée dans la liste, chargé à la demande et gardé dix minutes. Les titres Xtream sont encodés en base64 : à décoder. Si le fournisseur ne donne rien, la ligne est simplement absente.
- Logos : chargés depuis l'URL du fournisseur ; en cas d'échec ou d'absence, une tuile colorée avec les initiales de la chaîne, comme sur la maquette.

### 7.4 Lecture

- URL de flux Xtream : `{serveur}/live/{utilisateur}/{motdepasse}/{id}.{ext}`. Réglage « Format du flux » : Auto, HLS ou MPEG-TS. En Auto, l'application prend MPEG-TS (`ts`) s'il est dans les formats autorisés, sinon HLS (`m3u8`), et bascule sur l'autre format si le premier échoue sur une chaîne. La maquette dit l'inverse pour webOS, où le HLS est le format sûr ; sur Android, MPEG-TS est le plus fiable chez les fournisseurs. Le texte d'aide du réglage dira : « Auto choisit le format le plus fiable pour cet appareil ». La bascule d'un format vers l'autre ne compte pas comme un essai de reconnexion.
- Une seule connexion au fournisseur : le lecteur libère le flux en cours avant d'ouvrir le suivant, à chaque changement de chaîne.
- Les badges de qualité et de langue de la barre d'infos ne s'affichent que si le lecteur donne l'information.
- Plein écran, format d'image ajusté sans déformation, écran maintenu allumé pendant la lecture, son en passthrough quand l'appareil le permet.
- Zapper : haut et bas parcourent la liste de la catégorie d'où vient la chaîne en cours (ou les favoris si on y était). Les chiffres affichent le numéro tapé en haut à droite et changent de chaîne deux secondes après le dernier chiffre, ou tout de suite sur OK. CH+ et CH- font comme haut et bas.
- Barre d'infos : affichée au changement de chaîne et sur OK ou Info ; disparaît seule après cinq secondes ; Retour la masque tout de suite. OK pendant que la barre est visible ouvre la liste des chaînes.
- Retour depuis la vidéo sans panneau ouvert : une question en une ligne « Quitter IPZappeur ? » avec OK pour confirmer, pour éviter de sortir par erreur.
- Reprise : au lancement, l'application retourne sur la dernière chaîne regardée si le réglage est actif (actif par défaut). Au premier lancement après connexion, elle ouvre la liste des chaînes.
- Passage en arrière-plan : la lecture est arrêtée et le lecteur libéré pour ne pas consommer de bande passante ; au retour, la même chaîne reprend.

### 7.5 Interruptions

- Déclencheurs : erreur du lecteur, ou absence d'image pendant plus de dix secondes.
- Réaction : la dernière image reste figée et assombrie, la carte « Le flux a été interrompu » s'affiche avec le compteur d'essais. Cinq essais, attentes de 1, 2, 4, 8 et 16 secondes. Si l'appareil n'a plus de réseau, l'application attend le retour du réseau puis réessaie tout de suite, sans compter cet essai.
- Après le cinquième échec : la carte reste avec « Réessayer maintenant » (focus par défaut) et « Changer de chaîne ». La chaîne n'est jamais quittée automatiquement.
- Au retour du flux : la carte disparaît et un court message « Connexion rétablie » s'affiche deux secondes.
- Le réglage « Reconnexion automatique » peut couper les essais automatiques ; la carte propose alors directement les deux boutons.

### 7.6 Paramètres

- Compte : serveur, nom d'utilisateur, état et date d'expiration de l'abonnement, nombre de chaînes et date de la dernière mise à jour de la liste, bouton « Actualiser », bouton « Se déconnecter » qui efface identifiants, cache et favoris après confirmation.
- Lecture : format du flux (Auto, HLS, MPEG-TS), reconnexion automatique, reprise de la dernière chaîne.
- À propos : nom, version, lien de la page de téléchargement.
- Pas d'autre réglage dans la v1, et pas d'entrée « Chaînes » dans le menu, contrairement à la maquette.

### 7.7 Navigation et lisibilité à la télécommande

- Tout est faisable avec les seules flèches, OK (court et long) et Retour, car beaucoup de télécommandes Android TV n'ont ni chiffres ni touches de couleur. Chiffres, CH+ et CH-, Info et touche jaune sont des raccourcis pris en compte quand la télécommande les a ; l'aide à l'écran ne mentionne que les flèches, OK et Retour. Lecture et pause sont ignorées sur un flux en direct.
- Deux niveaux au maximum : la vidéo, et un seul panneau par-dessus (barre d'infos, liste des chaînes, carte de coupure, confirmation de sortie). Paramètres et Connexion sont des écrans pleins.
- Focus toujours visible : anneau blanc et fond plus clair, comme sur la maquette.
- Saisie de texte (connexion, recherche) : clavier système de l'appareil. La télé du propriétaire a le Play Store, donc le clavier Leanback pilotable à la télécommande ; aucun clavier intégré n'est prévu en v1. Si une box générique de la communauté n'a pas de clavier utilisable, on l'ajoutera ensuite.
- Tailles : la maquette est en pixels 1080p ; sur Android TV en 1080p la densité est de 2, donc les tailles de la maquette se divisent par deux en dp et sp. Aucun texte sous 12 sp.
- Thème sombre uniquement, accent ambre `#FFB020`, fond `#0B0F14`, surfaces `#151B23` et `#1E2733`, texte `#F2F4F7` et `#A3ADB8`.

### 7.8 Distribution

- Un APK universel signé (armeabi-v7a, arm64-v8a, x86 et x86_64 pour l'émulateur) publié sur la page GitHub Releases du dépôt, avec un court guide d'installation par clé USB et par navigateur dans le README.
- Versions en semver ; `versionCode` incrémenté à chaque publication.
- L'identifiant d'application (`applicationId`) et la clé de signature sont fixés avant la première publication et ne changent plus jamais : les changer ferait une nouvelle application pour tous les utilisateurs, sans mise à jour en place, avec reconnexion et favoris perdus. Identifiant : `io.github.vladnacht.ipzappeur`, confirmé par le propriétaire le 29 novembre 2026 (dépôt sous son compte GitHub vladnacht).
- Le constructeur développe et teste avec la clé de debug. La clé de signature de release est créée une fois par le propriétaire et gardée hors du dépôt. Une action GitHub qui construit et attache l'APK à chaque tag est souhaitée mais laissée au constructeur ; un build local signé suffit pour la première publication.

### 7.9 Tests

- Tests unitaires : normalisation de l'adresse du serveur, construction des URL de flux, lecture des réponses `player_api.php`, lecteur de M3U, filtre adulte, décodage des titres EPG, politique de reconnexion, saisie des numéros.
- Développement et tests automatisés contre un faux serveur Xtream local : quelques réponses `player_api.php` figées, une liste de 30 000 chaînes générée, un flux MPEG-TS et un flux HLS de test produits une fois avec ffmpeg, et un interrupteur pour couper et rétablir les flux à volonté. C'est un petit lot de travail à prévoir dès le début du plan.
- Les tests avec un vrai fournisseur sont faits par le propriétaire sur sa télé, avec son propre abonnement. Ses identifiants ne sont jamais saisis par le constructeur ni stockés dans le dépôt.
- Mesures de performance de 7.10 sur un émulateur Android TV configuré à 1 Go de RAM et en 720p, avant chaque publication.
- Vérification manuelle sur la télé du propriétaire et sur un émulateur Android TV : les cinq écrans de la maquette, le zapping dans les deux sens, la saisie d'un numéro, un favori ajouté puis retiré, une coupure provoquée en coupant le Wi-Fi puis en le rétablissant, le passage en arrière-plan et le retour, la reprise après redémarrage de l'application.

### 7.10 Performance et robustesse sur petites box

Cibles, mesurées sur un émulateur Android TV limité à 1 Go de RAM et sur une box réelle de la communauté dès qu'il y en a une :

- Mémoire : moins de 200 Mo occupés par l'application pendant la lecture, tampons vidéo compris (`dumpsys meminfo`).
- Démarrage à froid jusqu'à l'image de la dernière chaîne : moins de 4 secondes, liste en cache.
- Changement de chaîne : première image en moins de 2 secondes en moyenne sur un flux MPEG-TS.
- Liste de 30 000 chaînes : ouverture du panneau et défilement sans saccade visible ; recherche qui répond au fil de la saisie.
- Zéro plantage et zéro blocage d'interface (ANR) sur la liste de vérification manuelle de 7.9, y compris avec des réponses serveur malformées.
- APK de moins de 15 Mo.

Règles de construction qui découlent de ces cibles :

- Un seul lecteur ExoPlayer créé une fois et réutilisé à chaque changement de chaîne, jamais recréé ; libéré en arrière-plan. Tampons réduits par un `LoadControl` dédié (de l'ordre de 5 à 30 secondes, pas de tampon arrière). Rendu sur `SurfaceView`, pas `TextureView`.
- Liste des chaînes : objets légers en mémoire, catégories et favoris par index et non par copie, `LazyColumn` avec clés stables ; logos chargés à la demande, réduits à la taille de la tuile, cache mémoire de Coil plafonné.
- Chargement et analyse du JSON du fournisseur hors du fil principal, en flux si la bibliothèque le permet ; aucune opération réseau ou disque sur le fil principal.
- Interface sobre : pas de flou, pas d'ombres lourdes, pas de fond animé, pas d'image plein écran ; les panneaux par-dessus la vidéo sont de simples aplats translucides. Tailles en dp pour rester juste en 720p.
- Programme en cours demandé 300 ms après l'arrêt du focus sur une chaîne, pas à chaque déplacement.
- Peu de bibliothèques : une seule pour le JSON, une pour le réseau, une pour les images ; pas de cadre d'injection de dépendances. Build release minifié (R8) avec suppression des ressources inutilisées.
- Analyse tolérante des réponses Xtream : nombres envoyés comme chaînes, champs absents ou `null`, catégories en double. Clés inconnues ignorées, valeurs manquantes remplacées par des valeurs sûres. Tests unitaires avec des réponses réelles et abîmées.
- Toute erreur réseau, d'analyse ou de lecture est attrapée et devient un message à l'écran ou un nouvel essai, jamais un plantage. Délais réseau fixés : 10 secondes pour se connecter, 20 secondes pour lire.
- Vérification des cibles ci-dessus sur l'émulateur à 1 Go avant chaque publication ; une cible ratée bloque la publication.

## 8. Laissé au constructeur

- Organisation interne du code (modules, couches, gestion d'état), tant que l'application reste légère.
- Choix précis des composants Compose for TV et des animations.
- Format exact du fichier de cache et stratégie de mise en cache des logos.
- Icône et bannière de l'application.
- Mise en place de l'action GitHub de publication.
- Tout ce que ce document ne tranche pas et qu'un développeur Android TV expérimenté déciderait sans changer ce que l'utilisateur voit.

## 9. Questions posées au propriétaire et réponses

Trois questions issues de la relecture, toutes répondues le 29 novembre 2026 et reportées dans les sections concernées.

1. Télé de référence : répondu le 29 novembre, elle a le Google Play Store, donc Android TV certifié (lanceur et clavier Leanback). Version exacte, RAM et touches de la télécommande non communiquées : l'application fonctionne entièrement avec flèches, OK et Retour, les autres touches étant des raccourcis optionnels.
2. Abonnement de test : répondu le 29 novembre, le propriétaire a un abonnement Xtream actif pour tester sur sa télé. Pas de lien M3U réel connu : le mode M3U sera vérifié contre le faux serveur seulement.
3. Identifiant : répondu le 29 novembre, le dépôt sera sous le compte GitHub vladnacht ; l'identifiant est `io.github.vladnacht.ipzappeur`.

## 10. Suite prévue

Après approbation de ce document : plan d'implémentation détaillé, puis construction de la v1 Android. La version webOS fera l'objet d'un second document quand la v1 Android sera en main des premiers utilisateurs.
