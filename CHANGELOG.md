# Notes de version

## 0.2.1

Android versionCode 3.

Les messages d'erreur de la connexion disent maintenant ce qui ne va pas, au lieu d'un « Serveur injoignable » pour tout.

- Adresse introuvable, quand le nom du serveur n'existe pas ou plus : cas fréquent quand un fournisseur change d'adresse.
- Connexion sécurisée impossible, avec le conseil d'essayer en http://, quand le serveur ne fait pas de HTTPS.
- Erreur renvoyée par le serveur, avec son code, quand il refuse la connexion sans le dire clairement.
- Serveur trop lent à répondre.
- Les messages ne parlent plus de « la télé » : ils valent aussi sur téléphone.

## 0.2.0

Android versionCode 2.

IPZappeur fonctionne maintenant sur téléphone Android, en paysage, entièrement au doigt. Le même APK sert à la télé et au téléphone.

- Tous les boutons, chaînes, onglets et interrupteurs réagissent au toucher. Un appui long sur une chaîne l'ajoute aux favoris.
- Sur la vidéo : un toucher affiche la barre d'infos, un glissement vers le haut passe à la chaîne suivante, vers le bas à la précédente.
- Sur téléphone, la barre d'infos propose trois boutons : Chaînes, Favori et Paramètres.
- La liste des chaînes a un bouton Fermer sur téléphone.
- L'écran de connexion défile sur les petits écrans, et le clavier ne s'ouvre plus tout seul sur téléphone.
- La touche « OK » du clavier, sur le dernier champ de la connexion, lance directement la connexion.
- Sur téléphone, l'application s'affiche en plein écran, dans les deux sens du paysage.
- Sur télé et box, rien ne change à la télécommande. Une souris ou une télécommande pointeur peut désormais cliquer sur les boutons.

## 0.1.0

Android versionCode 1.

Première version, pour télés et box Android à partir d'Android 6.0.

- Connexion par identifiants Xtream ou par lien M3U.
- Lecture plein écran avec barre d'infos : chaîne, programme en cours et suivant, qualité.
- Liste des chaînes par catégories, recherche sans tenir compte des accents, favoris.
- Zapping par les flèches, par numéro, ou depuis la liste.
- En cas de coupure du flux : cinq reconnexions automatiques, puis le choix de réessayer ou de changer de chaîne.
- Reprise de la dernière chaîne au lancement.
- Paramètres : compte, actualisation de la liste, format du flux, reconnexion, déconnexion.
