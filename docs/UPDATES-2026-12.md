# Décembre 2026 — Hamigo Wrapped

Le bilan s’ouvre depuis le haut de Moi en décembre civil local. La pochette de disque, les ondes et les rayons sont dessinés avec Pico. Le lecteur accepte glissement, boutons, passage au dernier écran, relecture et fermeture. La lecture automatique est facultative et s’arrête en arrière-plan. Les commandes restent accessibles pendant le défilement du texte. Les animations désactivées dans Android laissent une lecture manuelle.

Le bilan prend un instantané à chaque ouverture et se recalcule après fermeture, y compris si une synchronisation a apporté de nouvelles données. Il ne modifie ni les XP, ni la série, ni les révisions. Les journées d’étude restent celles de Hamigo, coupure à 3 h. Les dates futures et les autres années sont exclues.

- Les points, le jour le plus riche (premier en cas d’égalité) et la plus longue suite de jours avec XP viennent de dailyXp, déjà consolidé. La suite est bornée à l’année et distincte de la série actuelle.
- Les réponses viennent des tentatives datées de syncEvents via StudyActivity.day, y compris celles sans XP. Les totaux historiques sans date ne sont jamais répartis par estimation. Un historique détecté comme partiel est signalé. Hors ligne, une activité absente de la sauvegarde locale reste inconnue.
- Les styles de fin sont ludiques. Les années à partir de 20 jours avec XP, 100 réponses ou 300 XP ont une tonalité de célébration. Aucun classement global, temps de révision estimé ni lecture de profils tiers.

Le canal annuel silencieux peut être désactivé séparément du rappel dans Android. Le contrôle a lieu après une mise à jour, au retour dans l’application après l’accueil, au redémarrage, au changement de fuseau ou d’heure et par alarme inexacte non réveillante en décembre. Sous Ne pas déranger, nouvel essai trois heures plus tard ou au retour. Aucune permission supplémentaire n’est demandée. Le marqueur annuel local est posé après publication par Android, sans synchronisation entre appareils. Une réinstallation sans données peut donc recevoir un nouveau bilan. Une notification périmée ne lance pas un autre millésime.

## Livraison en attente de validation

La préversion personnelle utilise le package et la signature historiques, le code déjà installé 59 et un nom distinct. Sa configuration Gradle locale est exclue du dépôt. Aucune modification du circuit de diffusion. Pour une future livraison validée, suivre VERSIONING.md, reprendre les changements dans la branche de version et réserver le prochain numéro via la CI. Le workflow play.yml réagit aux tags v* et aux relances manuelles sur ces tags. Le précontrôle play-preflight.yml est manuel.
