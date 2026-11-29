# Bae best bae cuisine

### Ton Monsieur Cuisine Connect, en mieux. Et ton téléphone en télécommande.

![Bae best bae cuisine](docs/captures/hero.webp)

Le robot de Lidl (SilverCrest **SKMC 1200**) est une bonne machine, mais son appli date. **Bae best bae
cuisine** la remplace sur l'écran du robot. Et le robot devient **son propre serveur web** : n'importe quel
téléphone de la maison ouvre son adresse et le pilote. Gratuit, sans pub, sans compte, open source.

- **Près de 2 000 recettes** : sur mon robot, **1 996** une fois les doublons écartés. Ce sont les 1 816 recettes
  Monsieur Cuisine, que le robot télécharge lui-même, plus **180 recettes écrites pour Bae** (cuisines du monde,
  plats de famille).
- **Le robot fait la recette tout seul.** Tu lances, il hache, il cuit, il s'arrête et sonne quand il faut
  ajouter quelque chose, il pèse pour toi, et il repart dès que tu refermes le couvercle.
- **Ton téléphone suit tout**, sans rien installer.

## La démo en 30 secondes

[![Démo : le robot et le téléphone](docs/video/apercu.webp)](docs/video/bae-cuisine-demo.mp4)

[Voir la vidéo en haute qualité (MP4)](docs/video/bae-cuisine-demo.mp4)

## Le robot est aussi un serveur web

![Le robot sert l'appli téléphone sur le Wi-Fi](docs/captures/serveur-web.webp)

Le robot fait tourner son propre site, sur le port 8080. Sur le Wi-Fi de la maison, tu ouvres
`http://<adresse du robot>:8080` dans le navigateur du téléphone, tu tapes le code affiché sur le robot, et
c'est tout :
- **pas d'App Store**, pas d'appli à installer, ça marche sur Android comme sur iPhone ;
- **pas de compte**, pas de cloud : tout reste chez toi, dans le robot ;
- **tous les téléphones de la maison** partagent le même frigo, les mêmes menus, les mêmes favoris ;
- tu peux l'**ajouter à l'écran d'accueil** : elle s'ouvre alors comme une vraie appli.

## Dans ta poche

![Les écrans de l'appli téléphone](docs/captures/telephone.webp)

## Sur l'écran du robot

| | |
|---|---|
| ![Le robot](docs/captures/robot.webp) | ![Pas à pas en 3D](docs/captures/pas-a-pas.webp) |
| ![Mon frigo](docs/captures/frigo.webp) | ![Filtres comme sur le téléphone](docs/captures/filtres.webp) |

> **Projet indépendant**, sans lien avec Lidl, SilverCrest ni Hoyer. Fork de
> [Toque](https://github.com/Wuki60/MrCuisineVibeConnect) de Wuki60 (MIT). Testé sur **un seul robot**
> (SKMC 1200, Android 6, base moteur firmware 4923). Le robot chauffe à 130 °C et sa lame coupe : à
> utiliser à vos risques, en suivant la procédure de premier essai.

---

## En un coup d'œil

| | Appli d'origine | Toque 0.5.1 | **Bae best bae cuisine** |
|---|:---:|:---:|:---:|
| Recettes Monsieur Cuisine (≈ 1 800) | ✅ avec compte | ✅ sans compte | ✅ sans compte |
| Recettes en plus (cuisines du monde, plats de famille) | ❌ | ❌ | ✅ **180** |
| Créer ses propres recettes à l'écran | ❌ | ❌ | ✅ |
| Recherche qui pardonne les fautes | basique | ✅ | ✅ + « **J'ai envie de…** » en langage courant |
| Filtres (temps, viande, calories, saison, favoris…) et tri | catégories | favoris, 30 min | ✅ comme sur le téléphone |
| **Le robot enchaîne toute la recette seul** (« Lancer ») | ❌ | ❌ | ✅ arrêts, pesée, reprise auto |
| Pas à pas étape par étape | ✅ | ✅ | ✅ + **3D animé** + **dose à chaque étape** |
| **Appli téléphone** (sans installation) | ❌ | ❌ | ✅ lancer, suivre, recevoir les alertes |
| Alertes sur le téléphone verrouillé | ❌ | ❌ | ✅ via ntfy |
| **Régimes et allergies** appliqués partout | ❌ | ❌ | ✅ 15 (halal, végé, sans gluten…) |
| **Mon frigo** : que cuisiner avec ce que j'ai | ❌ | recherche par ingrédients | ✅ 300 ingrédients par rayon |
| **Petits pots** (ail en poudre, herbes séchées…) avec dose convertie | ❌ | ❌ | ✅ |
| **Menus de la semaine + liste de courses avec prix** | ❌ | ❌ | ✅ |
| **Batch cooking** dans le bon ordre | ❌ | ❌ | ✅ |
| **Mettre une recette de côté** et la reprendre plus tard | ❌ | ❌ | ✅ même après une coupure |
| « Prêt pour 19 h 30 » avec rappel | ❌ | ❌ | ✅ |
| « Il me manque… » : par quoi remplacer | ❌ | ❌ | ✅ |
| Balance sans le poids du couvercle | ❌ | ❌ | ✅ |
| LED qui dit ce qui se passe | ❌ | ❌ | ✅ pesée, décompte, alertes |
| Sons qui ont un sens | ❌ | ❌ | ✅ 11 sons |
| Bouton rotatif partout | menus | ❌ | ✅ |
| Sécurités renforcées (couvercle, base muette, mixage chaud…) | ❌ | ✅ | ✅ |
| Fonctionne sans Internet | ❌ | ✅ | ✅ |
| Historique des cuissons, statistiques | ❌ | ❌ | ✅ |

---

## Ce que tu peux faire

### Choisir quoi manger
- **« J'ai envie de… »** : tape « poulet et riz », « léger sans porc en 20 min » ou « dessert au chocolat ».
  L'appli comprend les ingrédients, les durées, les cuisines et les « sans… », et corrige les fautes.
- **Idée du jour**, cuisines du monde, Salé / Sucré : on choisit en un coup d'œil.
- **Filtres** comme sur le téléphone : 20, 30, 45 min ; poulet, bœuf, poisson, sans viande ; 350, 500 ou
  700 kcal ; de saison ; facile ; « le robot fait presque tout » ; favoris, 4 étoiles, déjà faites ; batch.
- **Ton régime partout** : halal, végétarien, vegan, sans porc, sans gluten, sans lactose, sans alcool,
  sans poisson, sans fruits à coque, sans arachide, sans œuf, sans sésame, sans soja, sans céleri, sans
  moutarde, plus tes aliments à éviter (coriandre, champignons…). Les recettes qui ne vont pas
  disparaissent de l'accueil, des recherches, du frigo et des menus.

### Avec ce qu'il y a dans les placards
- **Mon frigo** : touche ce que tu as, rayon par rayon (300 ingrédients), ou tape « poulet, riz, crème »
  d'un coup. L'appli montre les recettes où **tout y est**, puis celles où il manque une ou deux choses.
- **« Mes courses »** : ce que tu as coché sur la liste de courses entre dans le frigo d'un appui.
- **Petits pots** : coche tes assaisonnements secs. À la place de « 2 gousses d'ail », l'appli te
  propose « ou ½ c. à café d'ail en poudre » : la dose est convertie pour toi.
- **Il me manque…** : un remplaçant pour chaque ingrédient (crème, beurre, lait, œufs…).
- Le frigo est **le même sur le robot et sur tous les téléphones** de la maison.

### Organiser la semaine
- **Menus proposés** : de vrais plats qui partagent leurs produits frais, des cuisines variées.
  Un plat ne te plaît pas ? Change-le d'un appui.
- **Liste de courses** rangée par rayon, quantités additionnées, **prix estimé**, à cocher depuis le
  téléphone au magasin.
- **Batch cooking** : plusieurs recettes à la suite, dans l'ordre qui salit le moins le bol, avec la
  consigne entre deux (essuyer, rincer, laver) et la conservation de chaque plat.
- **Prêt pour 19 h 30** : l'appli calcule quand commencer et te le rappelle.

### Cuisiner
- **Lancer** : le robot enchaîne toutes les étapes. Il s'arrête et sonne pour les ajouts, **pèse en
  direct** (la LED passe du bleu au vert quand c'est bon) et repart seul 5 secondes après que tu as
  refermé le couvercle.
- **Pas à pas** : chaque étape montre le geste du robot en **3D animée** (la lame tourne, ça chauffe,
  la vapeur monte), le réglage en gros, et **la dose à verser**.
- **Plus tard** : tu dois faire autre chose avec le robot, hacher un oignon par exemple ? La recette se
  met de côté, puis tu la **reprends** où tu en étais ou **depuis le début**. Ça survit même à une
  coupure de courant.
- **Avant de lancer**, l'appli vérifie la base, le bol et le couvercle, et te dit ce qui manque.
- **Cuisson manuelle**, Pétrir, Rissoler, Vapeur, Turbo, et des raccourcis tout prêts : hacher un
  oignon, mixer une soupe, fondre du chocolat, monter des blancs, lait à 37 °C pour les yaourts…
- **Minuteur** de cuisine, **balance** qui ne compte ni le couvercle ni la main qui le ferme.

### Depuis ton téléphone
- Ouvre l'adresse du robot dans le navigateur : pas d'appli à installer, pas de compte.
- Toutes les recettes, la recherche, les filtres, le frigo, la semaine.
- **Lance une recette** à distance et suis-la en direct (étape, temps restant, température, poids).
- **Alertes même écran verrouillé** (avec l'appli gratuite ntfy) : « À toi : ajoute la crème »,
  « C'est prêt ».
- Notes, favoris, historique : partagés par toute la maison.

### Un robot plus agréable
- **Écran repensé** : grandes cartes, une chose à la fois, réglages rangés en 7 rubriques.
- **Bouton rotatif partout** : tourner pour choisir, appuyer pour valider, appui long pour arrêter.
- **LED utile** : couleur de la chauffe, pesée, 10 dernières secondes, à toi, c'est prêt, refus,
  bol encore chaud.
- **11 sons** qui ont chacun un sens, au volume réglable.
- **Température du bol** toujours en haut de l'écran.
- **Rapide** sur la tablette d'origine (1 Go de RAM) : une fiche s'ouvre en 0,2 s.

---

## Par rapport à Toque, en détail

Toque fournissait déjà la base : le pilotage sûr du moteur, dans un processus séparé, avec ses
sécurités ; la synchro des recettes Lidl ; la recherche ; le pas à pas ; la cuisson manuelle ; le mode
démo ; l'installation guidée. Ce fork ajoute :

- l'**appli téléphone** et son serveur sur le robot (appairage par code, API, flux en direct, alertes) ;
- le **moteur de cuisson enchaînée** `CookEngine` (ajouts, pesée, décompte, mixage chaud, mise de côté) ;
- l'**écran refait**, les **icônes Lucide**, les sons, la LED, le bouton rotatif partout ;
- les **régimes, le frigo, les petits pots, la semaine, les courses, le batch, « J'ai envie de »,
  les doses par étape, l'historique et les statistiques** ;
- des **corrections mesurées sur un vrai robot** :
  - le capteur de bol est inversé par rapport au SDK ;
  - la base envoie 0 g pendant un programme ;
  - la sonde ne mesure rien sous 37 °C ;
  - le sens « inverse » a été vérifié dans le code de l'appli d'origine ;
- un **robot mieux tenu** :
  - l'accès root est conservé au démarrage, alors que Magisk l'effaçait sous Android 6 ;
  - l'appli d'origine est refermée, elle prenait 40 % du processeur ;
  - les certificats récents sont ajoutés pour Android 6 ;
- des **règles identiques sur le robot et le téléphone**, vérifiées par des tests de parité.

Retiré : les mises à jour automatiques depuis les versions de Toque, qui ne sont pas celles de ce projet.

---

## Installer

1. Suivre la procédure de Toque ([AGENTS.md](AGENTS.md) ou
   [docs/INSTALLATION.fr.md](docs/INSTALLATION.fr.md)) : sauvegarde, root, ADB par Wi-Fi.
   Elle installe l'APK de Toque : remplacez-le par celui de ce dépôt.
2. Compiler : `gradlew assembleDebug` (Android Studio fournit Java), puis
   `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
3. Pour garder l'accès root après chaque redémarrage : copier
   [`tools/robot/bae-root.sh`](tools/robot/bae-root.sh) dans `/data/adb/service.d/` (droits 755).
4. Sur le téléphone : ouvrir `http://<adresse du robot>:8080` et entrer le code affiché dans
   Réglages › Connexion › Appli téléphone.

Pas envie de compiler ? L'APK de chaque version est dans les [Releases](https://github.com/rhaiza93/bae-cuisine/releases) du dépôt.

## Sécurité

Le détail est dans [docs/SECURITE.md](docs/SECURITE.md). L'essentiel :
- L'appli téléphone ne marche **que sur le Wi-Fi de la maison**. N'ouvrez jamais les ports 8080
  ou 5555 du robot sur Internet.
- Chaque commande du moteur demande un téléphone **appairé** avec le code affiché sur le robot.
- Le robot revérifie toutes les limites (vitesse en chauffe, Turbo à froid, durées, couvercle),
  quoi que le téléphone envoie.
- Bae a l'accès root, et sa clé de signature est publique comme celle de Toque. **N'installez que
  des APK compilés par vous ou de confiance.**

## Ce qui n'est pas encore vérifié

- Les réglages de la base moteur n'ont été essayés que sur un robot.
- Les alertes ntfy n'ont pas encore été vues arriver sur un téléphone.
- Le brassage à vitesse 1 en sens inverse peut défaire les morceaux tendres sur une longue
  cuisson. C'est le minimum du robot : prévoir de gros morceaux.

## Tester sans robot

- **Mode Démo** : l'APK tourne sur n'importe quel Android, avec une base moteur simulée.
- **Appli téléphone** : `node tools/web-dev/robot-simule.js`, puis `http://localhost:8090`.
- Tests : `gradlew :core:test :app:testDebugUnitTest`.

## Contribuer

Toutes les idées sont bienvenues : recettes, traductions, essais sur d'autres robots, corrections.
Ouvrez une *issue* ou une *pull request*.

## Données et licences

- Code sous **MIT** ([LICENSE](LICENSE)), comme Toque. L'ancien README de Toque est dans
  [docs/toque](docs/toque/README-toque.fr.md).
- Protocole d'après le [Monsieur Cuisine Developer SDK](https://github.com/antrea/monsieur-cuisine-developer-sdk) (MIT).
- Icônes [Lucide](https://lucide.dev) (ISC, [docs/LICENSE-lucide.txt](docs/LICENSE-lucide.txt)).
- **Aucune recette, image ni valeur nutritionnelle de Lidl n'est dans ce dépôt** : le robot les
  télécharge lui-même depuis monsieur-cuisine.com.
- Les 180 recettes ajoutées sont écrites pour ce projet. Leurs photos, venues de Wikimedia Commons,
  sont téléchargées par le robot.

Si l'appli te rend service, un don est possible depuis les Réglages (PayPal). Elle reste gratuite et
sans pub.
