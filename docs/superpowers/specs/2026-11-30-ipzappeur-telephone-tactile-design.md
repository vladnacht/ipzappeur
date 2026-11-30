# IPZappeur sur téléphone Android, paysage tactile : conception de la 0.2.0

Date : 30 novembre 2026. Statut : approuvé par le propriétaire le 30 novembre 2026.
Suite de `2026-11-29-ipzappeur-android-tv-design.md`, qui reste la référence pour tout ce qui n'est pas dit ici.

## 1. Intention et pourquoi

Le propriétaire veut que les membres de sa communauté puissent aussi utiliser IPZappeur sur leur téléphone Android. Essai fait le 30 novembre sur un émulateur de téléphone avec la version 0.1.0 : l'application s'installe, démarre et lit une chaîne, mais elle n'est pas utilisable au doigt.

- Le toucher est ignoré sur tous les boutons, onglets, lignes et interrupteurs.
- La vidéo ne réagit à aucun geste.
- L'écran de connexion est coupé : le bouton « Se connecter » est hors écran.
- La barre d'état du téléphone chevauche l'en-tête, le clavier s'ouvre seul au lancement, et les aides de touches de télécommande n'ont pas de sens.

Le propriétaire a choisi la forme « paysage tactile » : les cinq écrans actuels, toujours en paysage, rendus utilisables au doigt.

## 2. Objectifs

- Sur téléphone, tout se fait au doigt : se connecter, choisir une chaîne, zapper, mettre en favori, régler, se déconnecter.
- Un seul APK pour la télé et le téléphone, le même identifiant d'application, les mêmes données.
- Sur télé et box, rien ne change : mêmes écrans, mêmes touches, mêmes performances.

## 3. Non-objectifs

- Interface en portrait, rotation libre.
- Mise en page spéciale pour tablette. Une tablette affichera l'interface paysage du téléphone.
- Lecture en arrière-plan, image dans l'image, envoi vers une télé.
- Gestes de volume ou de luminosité sur la vidéo.

## 4. Anti-objectifs

- Une régression sur télé : focus, touches ou fluidité.
- Un écran où une action n'est possible qu'à la télécommande.
- Un zapping déclenché par erreur en effleurant l'écran.

## 5. Approches envisagées

- **A. Ajouter le toucher aux composants existants (retenue par le concepteur).** Tous les contrôles passent déjà par un seul composant maison, `FocusSurface`. Lui apprendre le toucher, l'appui long compris, rend d'un coup tous les boutons, lignes, onglets et interrupteurs utilisables au doigt. Restent les gestes sur la vidéo et l'adaptation des mises en page. Peu de code, un seul jeu d'écrans à maintenir, risque faible pour la télé.
- **B. Remplacer la bibliothèque télé par les composants Material pour téléphone.** Le toucher viendrait gratuitement, mais il faudrait refaire la gestion du focus qui marche sur télé. Écartée : c'est réécrire ce qui est déjà vérifié.
- **C. Une seconde interface réservée au téléphone.** La voie pour un vrai mode portrait. Écartée pour cette version : deux jeux d'écrans à faire vivre, alors que le paysage a été choisi.

## 6. Décisions

Toutes sont des choix du concepteur, sauf le paysage tactile, choisi par le propriétaire.

### 6.1 Reconnaître un téléphone

L'application se met en mode tactile quand l'appareil a un écran tactile et n'est pas une télé (pas de fonction système « leanback »). Ce mode ne fait qu'ajouter des éléments ; il ne retire rien à la télécommande ni au clavier.

### 6.2 Les contrôles

- Toucher un bouton, une ligne, un onglet ou un interrupteur fait ce que fait OK.
- Appui long sur une chaîne de la liste : favori, comme l'appui long sur OK.
- Toucher une catégorie affiche ses chaînes.
- Les listes défilent au doigt, comme aujourd'hui.

### 6.3 La vidéo

- Un toucher affiche la barre d'infos ; un toucher sur la vidéo quand elle est affichée la masque. Elle se masque toujours seule après cinq secondes.
- Glisser vers le haut passe à la chaîne suivante, vers le bas à la précédente. Le geste doit faire au moins un quart de la hauteur de l'écran, pour ne pas zapper par accident.
- En mode tactile, la barre d'infos remplace les aides de touches par trois boutons : « Chaînes », « Favori » et « Paramètres ».
- La lecture est en plein écran : barres du système masquées, elles reviennent par un glissement depuis le bord, comme dans les lecteurs vidéo.

### 6.4 Les autres écrans

- **Connexion.** Le formulaire défile, le bouton « Se connecter » est toujours atteignable, le clavier ne s'ouvre que lorsqu'on touche un champ.
- **Liste des chaînes.** Même panneau à trois colonnes ; un bouton « Fermer » s'ajoute en haut à droite. Le geste Retour du téléphone ferme aussi le panneau.
- **Carte de coupure, confirmations, Paramètres.** Inchangés, boutons utilisables au doigt.
- **Bords de l'écran.** Les écrans respectent l'encoche et les barres du système.
- **Aides de touches.** Masquées en mode tactile.

### 6.5 Orientation

Paysage forcé, dans les deux sens : on peut tenir le téléphone dans un sens ou dans l'autre.

### 6.6 Vérification

- Tests unitaires pour la logique nouvelle qui s'y prête, comme le seuil du geste de zapping.
- Sur un émulateur de téléphone : chaque écran entièrement au doigt, de la connexion à la déconnexion.
- Sur l'émulateur télé à 1 Go : les contrôles de la 0.1.0 rejoués, pour prouver que rien n'a bougé.
- Non vérifiable sur émulateur, à essayer sur un vrai téléphone : appel entrant pendant la lecture, passage du Wi-Fi aux données mobiles.

## 7. Laissé au constructeur

Le dessin exact des trois boutons de la barre, les seuils de geste au pixel près, l'organisation du code.

## 8. Suite

Après approbation : plan d'implémentation, construction sur la branche `feat(ipz)/phone-touch`, puis une PR vers `main` et la version 0.2.0.
