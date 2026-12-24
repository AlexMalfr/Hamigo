# Décembre 2026 — Hamigo Wrapped

Le bilan s’ouvre depuis Parcours et Moi en décembre civil local. La pochette de disque, les ondes et les rayons sont dessinés avec Pico. Le lecteur avance au rythme du joueur. Les commandes restent accessibles pendant le défilement du texte. Quand les animations sont désactivées dans Android, le lecteur présente directement les résultats.

Le bilan prend un instantané à chaque ouverture et se recalcule après fermeture, y compris si une synchronisation a apporté de nouvelles données. Il ne modifie ni les XP, ni la série, ni les révisions. Les journées d’étude restent celles de Hamigo, coupure à 3 h. Les dates futures et les autres années sont exclues.

- Les points, le jour le plus riche (premier en cas d’égalité) et la plus longue suite de jours avec XP viennent de dailyXp, déjà consolidé. La suite est bornée à l’année et distincte de la série actuelle.
- Les réponses viennent des tentatives datées de syncEvents via StudyActivity.day, y compris celles sans XP. Les totaux historiques sans date ne sont jamais répartis par estimation. Un historique détecté comme partiel est signalé. Hors ligne, une activité absente de la sauvegarde locale reste inconnue.
- Les styles de fin sont ludiques. Les années à partir de 20 jours avec XP, 100 réponses ou 300 XP ont une tonalité de célébration. Aucun classement global, temps de révision estimé ni lecture de profils tiers.

Le canal annuel silencieux peut être désactivé séparément du rappel dans Android. Le contrôle a lieu après une mise à jour, au retour dans l’application après l’accueil, au redémarrage, au changement de fuseau ou d’heure et par alarme inexacte non réveillante en décembre. Sous Ne pas déranger, nouvel essai trois heures plus tard ou au retour. Aucune permission supplémentaire n’est demandée. Le marqueur annuel local est posé après publication par Android, sans synchronisation entre appareils. Une réinstallation sans données peut donc recevoir un nouveau bilan. Une notification périmée ne lance pas un autre millésime.

## Livraison en attente de validation

La préversion personnelle utilise le package et la signature historiques, le code déjà installé 59 et un nom distinct. Sa configuration Gradle locale est exclue du dépôt. Aucune modification du circuit de diffusion. Pour une future livraison validée, suivre VERSIONING.md, reprendre les changements dans la branche de version et réserver le prochain numéro via la CI. Le workflow play.yml réagit aux tags v* et aux relances manuelles sur ces tags. Le précontrôle play-preflight.yml est manuel.

## Deuxième préversion locale

Chaque page emporte son fond jusqu’aux bords de la fenêtre. Les pages voisines préchargées restent hors de l’arbre d’accessibilité. La pochette ouvre sur une cassette pour les réponses, un cadran pour les XP, un calendrier pour la série et un billet pour la meilleure journée. Seules les pages que l’historique permet de renseigner sont affichées.

Le récapitulatif final rassemble le style, son explication, les réponses et réussites, les points, le nombre de jours avec XP, la série et le meilleur jour avec son score. La première date est retenue en cas d’égalité. Les tirets signalent une valeur absente ou sans objet.

- Sans activité locale datée, Pico annonce « Silence radio » ou « Bande incomplète » si les données manquent.
- Dès 20 jours avec XP, 100 réponses ou 300 XP, le style est « Onde continue » si la série atteint sept jours, « Haute puissance » sinon.
- Sous ces seuils, « Émission flash » récompense au maximum dix réponses et trois jours avec XP dans un historique complet. Le reste relève de « Fréquence libre ».

Les icônes de téléchargement et de partage agissent sur la page affichée. La finale ajoute « Tout enregistrer », qui comprend aussi le récapitulatif. Le rendu est le même dessin que dans le lecteur, au format PNG 1 080 × 1 920 sans les commandes. Le lot utilise l’instantané du lecteur et génère une seule image à la fois. Les images du dossier Pictures/Hamigo sont visibles dans la galerie et peuvent suivre les réglages de sauvegarde du téléphone. Android 8 et 9 demandent l’écriture sur le stockage partagé au premier enregistrement. Android 10 et versions suivantes passent par MediaStore sans cette permission.

Le partage ouvre le sélecteur Android avec un fichier en cache et une autorisation temporaire de lecture. Il n’enregistre rien dans la galerie. Aucun nom, avatar, identifiant de compte, lien de sauvegarde ni contenu de question n’est ajouté aux images. Les résultats personnels restent visibles sur l’image choisie.

## Troisième préversion locale

En décembre, Parcours affiche la pochette sous la salutation après le tutoriel. Une croix permet de la masquer sur cet appareil pour l’année civile en cours. Elle reste dans Moi et revient sur Parcours en décembre suivant. Fermer le lecteur ramène à son point de départ. Le masquage et la réception de la notification sont indépendants.

L’annonce annuelle utilise une icône d’étincelles, un titre court « 🎉 Wrapped » suivi de l’année et la question « Quel est ton style radio ? 📻 ». Le canal reste silencieux. Le lecteur ajoute six bruitages liés à la pochette, à la cassette, au cadran, au calendrier, au billet et au récapitulatif. Ils suivent le réglage Sons.

## Quatrième préversion locale

Les barres, la croix et les actions restent en place pendant le glissement. Toucher le bord gauche recule, toucher le bord droit avance. Le centre reste neutre. Le bouton principal avance puis propose de rejouer. Fermer l’encart de Parcours déclenche un message Android qui rappelle sa disponibilité dans Moi.

Les compteurs de la cassette et du cadran défilent, le calendrier se déplie et le billet se met en place. Avant le récapitulatif, une médaille se retourne pour dévoiler le style radio et expliquer ses critères. Le récapitulatif reprend le style et les chiffres. Chaque export montre le résultat final, même pendant l’animation.

Avec un historique complet, il y a cinq pages sans XP, six avec un seul jour crédité et sept dès deux jours crédités. Le calendrier demande au moins un jour et la meilleure journée prend une page dédiée seulement s’il y a plusieurs jours à comparer. Si l’historique est partiel, les chiffres inconnus restent omis.

## Cinquième préversion locale

Pico voyage entre les illustrations. Le déplacement horizontal pilote la profondeur, les changements de couleur des commandes et le début du mouvement de chaque objet. La cassette, le calendrier et le billet entrent en gros plan. Un geste annulé ramène Pico à son point de départ. Le lecteur respecte la désactivation des animations Android.

Le jeton mystère tremble, se comprime puis éclate. La médaille et ses lauriers se déplacent ensemble vers le récapitulatif. Les six effets de l’interface reprennent désormais le micro, les impulsions et les recherches de fréquence d’un poste radio. Ils suivent toujours le réglage Sons et le volume média. Les images exportées restent lisibles à n’importe quel instant.
