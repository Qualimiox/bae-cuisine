# Sécurité de l'appli téléphone et de l'API du robot

Le robot pilote un moteur et une plaque chauffante. L'API n'est servie que sur le Wi-Fi de la maison.
Le serveur Kotlin du robot (`app/src/main/kotlin/app/toque/web/`) et le simulateur Node `tools/web-dev/robot-simule.js`
appliquent les mêmes protections (testées par `tools/web-dev/test-api.js` et les tests unitaires de l'appli).

## Protections

| Menace | Protection | Test |
|---|---|---|
| Un appareil du Wi-Fi pilote le moteur | Toute commande exige un jeton obtenu avec le code à 4 chiffres affiché sur le robot | `test-api.js` : 8 routes refusées sans jeton |
| Deviner le code (10 000 possibilités) | 5 essais ratés par appareil / 10 min, 20 au total ; comparaison à temps constant ; code numérique uniquement | blocage après 5 essais, même le bon code refusé |
| Site web piégé qui vise le robot (« DNS rebinding ») | Seuls les accès par adresse IP, `localhost` ou nom `.local` sont acceptés (sinon 421) | Host étranger refusé |
| Injection de code (XSS) via un titre de recette | Pages construites en nœuds texte, aucun HTML de l'utilisateur ; nombres forcés dans les schémas SVG ; CSP `script-src 'self'` | recette `<script>` enregistrée comme simple texte |
| Page du robot intégrée dans un autre site | `X-Frame-Options: DENY`, `frame-ancestors 'none'` | en-têtes vérifiés |
| Réglage dangereux (vitesse en chauffe, Turbo à chaud…) | Validation des types puis `safe()` (mêmes limites que `Safety.kt`) sur le mode manuel, les recettes créées et toutes les recettes importées ; `MachineController` revérifie sur le robot | 9 refus testés |
| Bol qui déborde (proportions) | Refus au-delà de 2,2 kg (ou de la recette d'origine si elle dépasse déjà) | ×6 refusé |
| Saturation (mémoire de 1 Go) | 900 requêtes/min et 90 commandes/min par appareil ; 4 flux en direct au maximum (2 par appareil) ; corps de requête ≤ 100 Ko | — |
| Lecture de fichiers hors de l'appli | Chemin normalisé, doit rester dans le dossier `web/` | `..%2f` refusé |
| Lecture du régime, des allergies et du frigo par un appareil du Wi-Fi | Réservés aux téléphones appairés (comme le canal ntfy) | — |
| Fuite du canal ntfy | Canal aléatoire (72 bits), montré seulement aux téléphones appairés ; alertes désactivées par défaut ; message sans donnée personnelle | canal caché sans jeton |
| Plantage par un caractère spécial dans une alerte | En-tête `Title` réduit à de l'ASCII imprimable | — |

## Robot : root et accès

- **Bae a le root** (port série du moteur, LED, heure, fermeture de l'appli d'origine). Le script
  `tools/robot/bae-root.sh` le lui redonne à chaque démarrage, seulement à `app.toque`.
- **La clé de signature est publique** (`app/signature/toque.p12`, comme dans Toque) : n'importe qui peut signer
  un APK qui remplace Bae et hériterait du root. Il faut déjà pouvoir installer sur le robot (ADB ou root) :
  **n'installez que des APK compilés vous-même ou de confiance**, et gardez l'ADB par Wi-Fi réservé à vos ordinateurs
  (`ro.adb.secure=1` : chaque PC doit être autorisé sur l'écran du robot). Pour une sécurité maximale, signez
  avec votre propre clé.
- Le robot n'a pas de mises à jour de sécurité Android (Android 6) : ne le mettez **jamais** en accès direct sur
  Internet, ni lui ni ses ports 8080 et 5555.

## Risques restants, assumés

- **HTTP et non HTTPS** sur le réseau local : le jeton circule en clair sur le Wi-Fi, protégé seulement par le
  chiffrement WPA2/WPA3 de la box. Un invité du Wi-Fi qui écoute le trafic pourrait le capter. À améliorer avec
  un certificat local sur le robot (nécessaire aussi pour les commandes vocales sur iPhone).
- **Jeton gardé dans le téléphone** (localStorage) plutôt qu'en cookie : choix voulu, il évite les attaques CSRF ;
  le risque XSS est contenu par la CSP et l'absence de HTML injecté.
- **Jetons sans expiration** : à ajouter sur le robot, un bouton « Déconnecter tous les téléphones ».
- **`style-src 'unsafe-inline'`** : nécessaire aux variables d'animation des schémas SVG. Aucun script en ligne n'est permis.
- **ntfy.sh est un service public** : toute personne qui connaît le canal lit les alertes (« À toi : ajoute la crème »).
  « Changer de canal » dans Réglages en crée un nouveau.
- **`/api/sim`** (ouvrir le couvercle, verser…) n'existe que dans le simulateur, jamais sur le robot.

## Vérifier

```
node tools/web-dev/robot-simule.js          (noter le code d'appairage)
node tools/web-dev/test-api.js <code>       (37 tests ; bloque ensuite l'appairage de ce PC 10 minutes, c'est voulu)
```

## Chasse aux failles du 21/11/2026

| Faille | Gravité | Correctif |
|---|---|---|
| Recette perso mal formée (étiquettes non textuelles) : erreur 500 **mais enregistrée**, puis le robot ne redémarrait plus | Élevée (panne durable, réparation à la main) | Recette préparée avant enregistrement ; au démarrage une recette illisible est écartée ; identifiant, étiquettes, quantités validés |
| Un seul appareil pouvait occuper les 16 flux en direct et priver les téléphones | Moyenne (LAN) | 4 flux maximum par appareil |
| Adresse mal encodée : erreur 500 | Faible | Réponse 400 |
| Libellé du mode manuel sans limite | Faible | 60 caractères |

Vérifié sans faille : code piégé dans recettes et notes affiché comme texte (jamais exécuté), réglages moteur hors limites refusés, traversée de chemin, jetons forgés, pollution `__proto__`, adresse ntfy figée côté robot (pas de SSRF).

**À ne pas porter sur le vrai robot** : `/api/sim` (faux capteurs, sans appairage) n existe que dans le simulateur.
