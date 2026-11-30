# IPZappeur

IPZappeur est un lecteur IPTV gratuit pour télés, box et téléphones Android, sans compte ni abonnement à l'application. Il ne contient aucune chaîne : vous y entrez une seule fois les identifiants de votre propre fournisseur.

Android 6.0 ou plus. Sur télé, tout se pilote à la télécommande, avec les flèches, OK et Retour. Sur téléphone, tout se fait au doigt, en paysage. Le même APK sert aux deux.

## Installer

Téléchargez le fichier APK depuis la page des versions : github.com/vladnacht/ipzappeur/releases

**Par clé USB**

1. Copiez le fichier APK sur une clé USB et branchez-la sur la télé ou la box.
2. Ouvrez le fichier avec le gestionnaire de fichiers de l'appareil.
3. Si l'appareil le demande, autorisez l'installation depuis cette source, puis validez.

**Par le navigateur de la télé**

1. Ouvrez la page des versions dans le navigateur de l'appareil et téléchargez l'APK.
2. Ouvrez le fichier téléchargé, autorisez l'installation si on vous le demande, puis validez.

Pour mettre à jour, installez simplement le nouvel APK par-dessus l'ancien : identifiants et favoris sont conservés.

## Première connexion

Deux façons, au choix :

- **Identifiants Xtream** : l'adresse du serveur, le nom d'utilisateur et le mot de passe donnés par votre fournisseur.
- **Lien M3U** : l'adresse de votre playlist. Seules les chaînes en direct sont listées ; les films et séries d'une playlist sont laissés de côté.

Les identifiants restent sur l'appareil et ne sont envoyés qu'à votre fournisseur.

## Télécommande

| Touche | Sur la vidéo | Dans la liste |
|---|---|---|
| ▲ ▼ | Chaîne précédente ou suivante | Se déplacer |
| OK | Barre d'infos, puis liste des chaînes | Regarder la chaîne |
| OK long | Ajouter ou retirer des favoris | Ajouter ou retirer des favoris |
| ◀ ▶ | Ouvrir la liste des chaînes | Changer de colonne ; ◀ depuis les catégories mène aux Paramètres |
| Retour | Masquer la barre, puis quitter après confirmation | Fermer la liste |

Les chiffres, CH+ et CH-, Info et la touche jaune fonctionnent aussi quand la télécommande les a.

## Sur téléphone

| Geste | Effet |
|---|---|
| Toucher la vidéo | Affiche ou masque la barre d'infos, avec les boutons Chaînes, Favori et Paramètres |
| Glisser vers le haut ou le bas | Chaîne suivante ou précédente ; le geste doit couvrir un quart de l'écran |
| Toucher une chaîne dans la liste | La regarder |
| Appui long sur une chaîne | L'ajouter aux favoris ou l'en retirer |
| Glisser depuis le bord de l'écran | Fait revenir les barres du téléphone |

## Coupures

Si le flux d'une chaîne se coupe, l'application se reconnecte toute seule, cinq fois, puis propose de réessayer ou de changer de chaîne.

## Performances mesurées

Build release, émulateur Android TV limité à 1 Go de RAM, liste de 29 250 chaînes. Les chiffres sont ceux de la 0.1.0, mesurés le 30 novembre 2026 ; la 0.2.0, mesurée le même jour à côté de la 0.1.0, donne les mêmes ordres de grandeur. Un émulateur sur un ordinateur récent a un processeur bien plus rapide qu'une petite box : ces chiffres sont à confirmer sur un vrai appareil.

| Mesure | Résultat | Cible |
|---|---|---|
| Taille de l'APK | 2,3 Mo | moins de 15 Mo |
| Mémoire pendant la lecture | 74 Mo | moins de 200 Mo |
| Du lancement à la première image | 0,6 à 0,8 s | moins de 4 s |
| Première image après un changement de chaîne | 0,12 s, plus 0,3 s d'attente volontaire | moins de 2 s |
| Défilement de la liste, images en retard | 6 % | moins de 10 % |
| Plantages et blocages pendant les essais | 0 | 0 |

## Développer

Prérequis : JDK 17, SDK Android avec la plateforme 37.2, Python 3 et ffmpeg pour le faux serveur.

```bash
bash tools/fake-xtream/make-media.sh        # une fois : génère les flux de test
python3 tools/fake-xtream/server.py         # faux fournisseur, identifiants test / test
./gradlew testDebugUnitTest                 # tests unitaires
./gradlew installDebug                      # installe sur l'émulateur ou l'appareil branché
```

Depuis l'émulateur, le faux serveur est à `http://10.0.2.2:8080`. Voir [tools/fake-xtream/README.md](tools/fake-xtream/README.md).

### Construire l'APK

```bash
bash tools/make-keystore.sh     # une seule fois : crée la clé de signature et keystore.properties
bash tools/build-apk.sh         # lance les tests, construit l'APK dans build-out/ et affiche qui l'a signé
```

Sans `keystore.properties`, l'APK est signé avec la clé de debug et ne sert qu'aux essais. La clé et ce fichier ne vont jamais dans le dépôt. Gardez une copie de la clé et de son mot de passe : sans eux, une mise à jour ne peut plus s'installer par-dessus l'ancienne version.

La conception et le plan sont dans [docs/superpowers](docs/superpowers).
