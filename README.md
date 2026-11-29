# Bae best bae cuisine

### Ton Monsieur Cuisine Connect, en mieux. Et ton téléphone en télécommande.

![Bae best bae cuisine](docs/captures/hero.webp)

**Site : https://rhaiza93.github.io/bae-cuisine/** · [Télécharger l'APK](https://github.com/rhaiza93/bae-cuisine/releases/latest)

Le robot de Lidl (SilverCrest **SKMC 1200**) est une bonne machine, mais son appli date. **Bae best bae
cuisine** la remplace sur l'écran du robot. Et le robot devient **son propre serveur web** : n'importe quel
téléphone de la maison ouvre son adresse et le pilote. Gratuit, sans pub, sans compte, open source.

- **Près de 2 000 recettes** dans le robot (**1 996** sur le mien) : tout le catalogue Monsieur Cuisine, plus
  des cuisines du monde et des plats de famille, triées, filtrées, adaptées à ton régime.
- **Le robot fait la recette tout seul.** Tu lances, il hache, il cuit, il s'arrête et sonne quand il faut
  ajouter quelque chose, il pèse pour toi, et il repart dès que tu refermes le couvercle.
- **Ton téléphone suit tout**, sans rien installer.

> **In English:** a free, open-source replacement app for Lidl's **Monsieur Cuisine Connect** (SilverCrest
> SKMC 1200, sold across Europe). The robot runs whole recipes on its own (stops for additions, live
> weighing, resumes when the lid closes), carries **~2,000 recipes** with no account, and **serves a web app
> on your home Wi-Fi**: any phone browses recipes, starts a cook and follows it live, with no app store and
> no cloud. Motor commands need a paired phone and the robot re-checks every safety limit. Install needs a
> one-time root (1–2 h, Windows wizard provided). UI in French for now; MIT licence.

⭐ **Si Bae te plaît, mets une étoile au dépôt** : c'est ce qui le fait connaître aux autres propriétaires du robot.

## La démo en 30 secondes

[![Démo : le robot et le téléphone](docs/video/apercu.webp)](docs/video/bae-cuisine-demo.mp4)

[Voir la vidéo en haute qualité (MP4)](docs/video/bae-cuisine-demo.mp4)

## Le robot est aussi un serveur web

![Le robot sert l'appli téléphone sur le Wi-Fi](docs/captures/serveur-web.webp)

Le robot fait tourner son propre site. Sur le Wi-Fi de la maison, tu tapes **`bae.local`** dans le
navigateur du téléphone (ou son adresse IP, affichée dans *Réglages › Téléphone*), puis le code affiché sur le robot, et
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

### Robots compatibles

Bae garde le cœur de Toque (même dialogue avec la base moteur, mêmes sécurités). Elle a été testée sur
les révisions A1, B2, C3, D4 et E5 du Connect SKMC 1200. Vos retours sont les bienvenus dans les
[Discussions](https://github.com/rhaiza93/bae-cuisine/discussions).

| Robot | L'appli Bae | L'assistant « Installer Bae » |
|---|:---:|:---:|
| Connect SKMC 1200 **A1** | ✅ testée | ✅ testé |
| Connect SKMC 1200 **B2** | ✅ testée | ✅ testé |
| Connect SKMC 1200 **C3** | ✅ testée | ✅ testé |
| Connect SKMC 1200 **D4** (carte `spm188a`) | ✅ testée (robot du projet, firmware 4923) | ✅ testé de bout en bout, avec le TWRP standard |
| Connect SKMC 1200 **E5** | ✅ testée | ✅ testé |
| Connect **SKMC 1100 A1** | non testée | ⚠️ Toque y reconstruit TWRP : faites le root avec le [guide de Toque](https://github.com/Wuki60/MrCuisineVibeConnect), puis installez Bae avec `tools\install-robot.ps1` |
| **Smart** SKMS 1200 | ❌ | ❌ |

Tests du 29/11/2026. La sauvegarde du robot reste obligatoire : l'assistant la fait avant toute écriture.

---

## En un coup d'œil

| | Appli d'origine | Toque 0.5.1 | **Bae best bae cuisine** |
|---|:---:|:---:|:---:|
| Recettes dans le robot | catalogue Lidl, avec compte | ≈ 1 700 (catalogue officiel), sans compte | ✅ **≈ 2 000**, sans compte |
| Cuisines du monde, plats de famille | ❌ | ❌ | ✅ |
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

> Comparaison avec **Toque 0.5.1**, la version de départ de ce fork. Toque a beaucoup évolué depuis
> (0.13 en novembre 2026) : appli Android [Toque Compagnon](https://github.com/Wuki60/ToqueCompagnon),
> site communautaire toqueapp.org, Mealie, le Smart, d'autres révisions de carte. Une partie des ❌ de sa
> colonne n'est donc plus à jour.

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

Mises à jour : *Réglages › Mises à jour* télécharge et installe la dernière version publiée sur ce dépôt (jamais pendant un programme).

---

## Installer

Il faut rooter le robot une fois : comptez 1 à 2 heures, un PC Windows, un câble USB-A mâle / mâle et un
petit tournevis Torx. Une erreur peut rendre la tablette du robot inutilisable : la sauvegarde est
obligatoire, et faite automatiquement. Trois façons de faire, au choix :

### 1. À la main, ou avec un agent IA

Le guide pas à pas : [docs/INSTALLATION.fr.md](docs/INSTALLATION.fr.md) (sauvegarde, root, installation,
ADB par Wi-Fi). [AGENTS.md](AGENTS.md) permet de confier l'installation à un agent IA (Claude Code, etc.),
qui vous dit quoi faire à chaque geste physique.

### 2. Avec l'assistant Windows « Installer Bae » (le plus simple)

![L'assistant d'installation](docs/captures/installeur.webp)

1. Télécharger [**BaeCuisine-Installeur.zip**](https://github.com/rhaiza93/bae-cuisine/releases/latest/download/BaeCuisine-Installeur.zip)
   et le décompresser.
2. Double-cliquer sur **`Installer Bae.cmd`**.

Une fenêtre en français enchaîne les 9 étapes et vous dit, à chaque fois, quoi faire de vos mains
(débrancher, allumer, toucher l'écran du robot). Ce qu'elle fait pour vous :
- **tous les téléchargements** (adb, Magisk, TWRP, pilote MediaTek, SP Flash Tool, Bae), chacun vérifié par
  son empreinte SHA-256 : un fichier modifié est refusé ;
- **la sauvegarde du robot d'origine** avant toute écriture, vérifiée (taille, en-tête Android) ; sans elle,
  rien n'est écrit ;
- **l'arrêt au moindre doute**, avant toute action risquée, et la reprise là où vous en étiez si vous fermez ;
- jamais de moteur ni de chauffe : le premier essai de cuisson, c'est vous qui le lancez, bol vide.

Le même travail en ligne de commande : `tools\setup\toque-setup.ps1 -Step status`.

### 3. Compiler soi-même

`gradlew assembleDebug` (Android Studio fournit Java), puis
`adb install -r app/build/outputs/apk/debug/app-debug.apk` sur un robot déjà rooté. Pour garder l'accès
root après chaque redémarrage : copier [`tools/robot/bae-root.sh`](tools/robot/bae-root.sh) dans
`/data/adb/service.d/` (droits 755). L'APK de chaque version est aussi dans les
[Releases](https://github.com/rhaiza93/bae-cuisine/releases).

**Ensuite, sur le téléphone** : ouvrir **`bae.local`** dans le navigateur et entrer le code affiché dans
*Réglages › Téléphone*. Si ton téléphone ne trouve pas le nom (certains Android), l'adresse IP du robot est
affichée juste en dessous.

**Bloqué quelque part ?** Pose ta question dans les [Discussions](https://github.com/rhaiza93/bae-cuisine/discussions), avec le journal `C:\BaeCuisine\setup-log.txt`.
Tu as réussi ? Dis-le aussi : ça rassure les suivants, et tu pourras aider d'autres propriétaires.

## Sécurité : la couche ajoutée

Ouvrir un robot qui chauffe et qui tourne à un serveur web, ça ne se fait pas à la légère. Bae ajoute une
couche de sécurité complète autour de l'appli téléphone, testée à chaque version (37 tests d'API, plus les
tests unitaires). Le détail, menace par menace, est dans [docs/SECURITE.md](docs/SECURITE.md).

**Personne ne pilote le robot sans y être autorisé**
- Chaque commande exige un téléphone **appairé** avec le code à 4 chiffres affiché sur le robot.
- Deviner le code est bloqué : 5 essais ratés par appareil en 10 minutes, 20 au total, comparaison à
  temps constant.
- Le régime, les allergies, le frigo et le profil nutrition (prénom, âge, taille) ne sont lisibles que par
  les téléphones appairés.

**Le robot a le dernier mot sur le moteur et la chauffe**
- Le robot revérifie toutes les limites, quoi que le téléphone envoie : pas de vitesse haute à chaud,
  pas de Turbo hors des conditions prévues, durées bornées, couvercle contrôlé.
- Les recettes créées ou importées passent par les mêmes contrôles ; un bol trop rempli (plus de 2,2 kg)
  est refusé.

**Les attaques web classiques sont fermées**
- Un site piégé ne peut pas viser le robot depuis votre navigateur (protection « DNS rebinding »).
- Pas d'injection de code par un titre de recette (CSP stricte, aucun HTML venant de l'utilisateur), pas
  d'intégration de la page dans un autre site, pas de lecture de fichiers hors de l'appli.
- Débit limité par appareil, pour qu'un appareil du Wi-Fi ne puisse pas saturer le robot (1 Go de mémoire).

**À savoir**
- L'appli téléphone ne marche **que sur le Wi-Fi de la maison**. N'ouvrez jamais les ports 80, 8080 ou 5555
  du robot sur Internet : il tourne sous Android 6, sans mises à jour de sécurité.
- Bae a l'accès root, et sa clé de signature est publique comme celle de Toque. **N'installez que des
  APK compilés par vous ou de confiance.**
- Les risques restants (HTTP en local, jetons sans expiration) sont listés franchement dans
  [docs/SECURITE.md](docs/SECURITE.md).

## Tester sans robot

- **Mode Démo** : l'APK tourne sur n'importe quel Android, avec une base moteur simulée.
- **Appli téléphone** : `node tools/web-dev/robot-simule.js`, puis `http://localhost:8090`.
- Tests : `gradlew :core:test :app:testDebugUnitTest`.

## Contribuer

Toutes les idées sont bienvenues : recettes, traductions, essais sur d'autres robots, corrections.
Ouvrez une *issue* ou une *pull request*.

Proposés par [@rerem8433](https://github.com/rerem8433), et intégrés :
- **Import [Cookomix](https://www.cookomix.com)** : dans l'appli téléphone, *Créer une recette › Importer depuis
  Cookomix*, colle le lien d'une recette. Le robot la lit, et les réglages écrits dans les étapes
  (« 15 sec/vitesse 10 », « 5 min 30 sec/80°C/vitesse 1 ») deviennent des réglages du robot, vérifiés par ses
  limites de sécurité avant l'enregistrement. Seules les pages de recette de cookomix.com sont lues.
- **[ADB Pilot](https://github.com/rerem8433/adb_pilot)** (Windows, Linux, macOS, et
  [version Android](https://github.com/rerem8433/adb_pilot_android)) pour gérer le robot depuis un PC : installer
  une appli, nettoyer les applis inutiles, etc. Le lien est dans l'assistant d'installation et dans les outils de
  l'appli téléphone.

## Données et licences

- Code sous **MIT** ([LICENSE](LICENSE)), comme Toque. L'ancien README de Toque est dans
  [docs/toque](docs/toque/README-toque.fr.md).
- Protocole d'après le [Monsieur Cuisine Developer SDK](https://github.com/antrea/monsieur-cuisine-developer-sdk) (MIT).
- Icônes [Lucide](https://lucide.dev) (ISC, [docs/LICENSE-lucide.txt](docs/LICENSE-lucide.txt)).
- **Aucune recette, image ni valeur nutritionnelle de Lidl n'est dans ce dépôt** : le robot les
  télécharge lui-même depuis monsieur-cuisine.com.
- Les recettes ajoutées (cuisines du monde, plats de famille) sont écrites pour ce projet. Leurs photos, venues de Wikimedia Commons,
  sont téléchargées par le robot.

Si l'appli te rend service, un don est possible depuis les Réglages (PayPal). Elle reste gratuite et
sans pub.
