# API web de Toque (appli téléphone)

**État** : cette API n'est aujourd'hui implémentée que dans le simulateur Node ; le serveur Kotlin du robot est en
cours d'écriture (étape 1 : lecture seule, étape 2 : commandes) et les protections de `docs/SECURITE.md` devront y être reprises.

Cible : le robot sert l'appli web (`app/src/main/assets/web`) et cette API sur le réseau de la maison.
`tools/web-dev/robot-simule.js` implémente la même API avec une machine virtuelle, pour développer
sans le robot :

```
node tools/web-dev/robot-simule.js            # http://<IP du PC>:8090, code d'appairage dans le terminal
```

La logique de cuisson autonome de référence est dans `tools/web-dev/autonomie.js` (à porter en Kotlin
dans `core/`, avec tests).

## Lecture (sans appairage ; `GET /api/notes`, `/api/history`, `/api/reminders` exigent l'appairage)

| Requête | Réponse |
|---|---|
| `GET /api/info` | `{name, robot, version, recipes, simulator?}` |
| `GET /api/recipes` | `{recipes: [{id, title, theme, cuisine, plat, minutes, servings, difficulty, source, image, stops, tags, ing, favorite?}]}` : liste allégée, `favorite` présent seulement s'il est vrai ; les mots-clés de recherche sont recalculés sur le téléphone à partir de `ing` |
| `GET /api/recipes/{id}` | fiche complète : idem + `ingredients`, `steps[]` (chaque étape a `stop` : `add`, `hand`, `auto`, `end`), `hotBlend` |
| `GET /api/events` | flux SSE : l'état (même forme que `/api/state`) poussé à chaque changement |
| `GET /api/image/{id}` | vignette WebP 360 px ; `?s=l` : grande photo 1080 px (fichiers locaux, cache immuable) |
| `GET /api/state` | `{machine: {ready, lidOpen, bowl, weightG, tempC, speed, reverse, message}, run: null \| {...}}` |

`run.phase` : `countdown` (reprise dans `countdown` s), `cooking`, `add` (ajout attendu, `add` = pesée
`{label, grams, startWeight}`), `hand` (action à faire), `timer`, `paused`, `done` (`finish` = étapes
de fin), `stopped`. Autres champs : `step`, `steps`, `text`, `setting`, `remainingMs`, `stepMs`,
`nextStop {text, inMs}`, `next`, `lidCycled`, `message`.

## Pilotage (téléphone appairé : `Authorization: Bearer <token>`)

| Requête | Effet |
|---|---|
| `POST /api/pair {code}` | code à 4 chiffres affiché sur le robot → `{token}` |
| `POST /api/cook {id, hotBlendOk, scale?}` | `scale` : proportions (0,25 à 4) ; les pesées suivent, refus si le bol déborde |
| `POST /api/cook {id, hotBlendOk}` | lance la recette ; refusé si bol absent, couvercle ouvert (première étape enchaînée), mixage chaud non autorisé |
| `POST /api/control {action}` | `pause`, `resume`, `stop`, `added` (« c'est ajouté / fait »), `wait` (annule une reprise), `timer {minutes}`, `clear` |
| `POST /api/favorite {id, on}` | favori |
| `POST /api/manual {program, seconds, speed, tempC, reverse, accessory, pulses, label, hotBlendOk}` | mode manuel : une commande = une étape lancée par le même moteur (mêmes contrôles et limites) |
| `GET /api/notes` | notes, commentaires et historique `{notes: {id: {rating, note, made[]}}}` |
| `GET /api/history` | historique des cuissons, le plus récent d'abord `{history: [{id, title, start, end, maxC, steps, outcome}]}` (300 au plus ; `outcome` : terminée, arrêtée, interrompue) |
| `GET /api/reminders` · `POST /api/reminders {reminders: [{at, title, text, group, recipeId}]}` · `POST /api/reminders/delete {id | group}` | rappels « Prêt pour » gardés par le robot, envoyés par ntfy : entre 30 s et 24 h, 20 au plus, 30 alertes/h au plus ; seuls les rappels pas encore envoyés s'effacent |
| `POST /api/warm {minutes}` | maintien au chaud à distance : réglage fixé par le robot (60 °C, vitesse 1 sens inverse), 5 à 60 min ; refusé si bol absent, couvercle ouvert, bol vide (< 150 g) ou cuisson en cours |
| `POST /api/notes {id, rating?, note?, made?}` | note 0–5, commentaire, « je l'ai faite » (une recette menée au bout par le robot est ajoutée seule) |
| `POST /api/tare` | remet la balance à zéro (`machine.tareG`) |

## Règles de reprise automatique

- Le robot ne reprend jamais couvercle ouvert ni bol absent ; il passe en pause si le couvercle s'ouvre en cuisson.
- Ajout pesé : poids atteint (95 %) **et** couvercle refermé. Ajout non pesé : couvercle ouvert puis refermé, ou `added`.
- Toute reprise passe par un décompte de 5 s avec bip, annulable (`wait`).
- Mixage d'un contenu à 60 °C ou plus : accord donné une fois au lancement (`hotBlendOk`), sinon pause.
- Turbo : jamais automatique (étape `hand`).
- Toutes les limites de `core/.../machine/Safety.kt` restent appliquées par `MachineController`.

Exigences de fluidité (cibles chiffrées) : voir [FLUIDITE.md](FLUIDITE.md).

Préparation du robot (pas de mise à jour Lidl, pilotage Wi-Fi) : voir [ROBOT-PREPARATION.md](ROBOT-PREPARATION.md).

Sécurité (protections, risques restants, tests) : voir [SECURITE.md](SECURITE.md).

## Journal du robot (22/11/2026)

Même format que `Logbook.kt` : une entrée par ligne, `AAAA-MM-JJ HH:mm:ss.SSS N [tag] message` (N = `I` info, `A` attention, `E` erreur ;
une ligne qui commence par une tabulation prolonge l'entrée précédente). Purge automatique : entrées plus vieilles que la durée
choisie (1 à 90 jours, 7 par défaut), plafond de taille. Toutes les routes exigent un téléphone appairé.

| Route | Rôle |
|---|---|
| `GET /api/logs?min=I\|A\|E&q=texte&max=300` | entrées les plus récentes d'abord : `{ entries:[{time,level,tag,msg}], counts:{I,A,E}, total, days, sizeKB }` |
| `GET /api/logs/export` | tout le journal en `text/plain`, `Content-Disposition: attachment; filename="journal-robot-AAAA-MM-JJ-HHmm.txt"` |
| `POST /api/logs/settings {days}` | durée de conservation, 1 à 90 jours (400 sinon) |
| `POST /api/logs/clear` | efface le journal (l'effacement lui-même est noté) |
| `POST /api/logs {level:"E"\|"A", msg, where}` | erreur JavaScript remontée par le téléphone (20/min par appareil) |

Ce qui est noté : chaque commande (et son refus avec la raison), l'appairage, le démarrage et la fin de chaque programme, chaque étape,
chaque arrêt, couvercle et bol, et les incohérences (moteur ou chauffe sans programme, moteur couvercle ouvert ou sans bol,
surchauffe, capteurs muets, trames invalides, poids au-delà du bol). Sur le robot : `MachineService.logCommand`, `SnapshotWatcher`,
écran Réglages > Journal (`LogScreen`, export dans `Android/data/app.toque/files/`). À brancher sur le futur serveur Kotlin.
