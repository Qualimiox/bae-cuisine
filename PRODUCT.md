# Bae best bae cuisine

Appli de cuisine pour un Monsieur Cuisine Connect (Lidl) débridé (projet Toque). Le robot cuisine seul, l'appli
guide l'humain aux arrêts. Elle tourne sur l'écran du robot (1280×800, Android 6, 1 Go de RAM) et sur l'iPhone
(site servi par le robot sur le Wi-Fi de la maison). Identité visuelle : [DESIGN.md](DESIGN.md).

- **Utilisateur** : un particulier qui cuisine le soir en semaine, parfois avec ses enfants, parfois des recettes de
  famille (pasulj de maman). Débutant ou pressé : il veut ne pas réfléchir, être guidé, être prévenu.
- **Tâches clés** : trouver quoi manger (envie, frigo, semaine), lancer une recette, suivre la cuisson depuis une
  autre pièce, ajouter un ingrédient quand le robot sonne, faire les courses.
- **Mode** : Operate (outil). La précision et la lisibilité priment ; la marque vit dans les détails.
- **Contraintes** : sombre + orange (gardé) ; lisible à 2 m sur le robot ; une main occupée ou sale ; pas de lag ;
  aucune ressource externe (CSP `script-src 'self'`, polices embarquées) ; jamais d'action moteur sans confirmation.
- **Ton** : français simple, tutoiement, chaleureux, aucun jargon (ou expliqué).
