# Préparation du robot : pas de mise à jour, pilotage par Wi-Fi

À faire le jour J, **après** les sauvegardes (boot, recovery) vérifiées. Chaque commande qui écrit sur le
robot est d'abord expliquée et confirmée par l'utilisateur (règles du CLAUDE.md, section 6). On commence
toujours par la solution réversible.

## 1. Le robot ne doit plus se mettre à jour

Une mise à jour Lidl pourrait remplacer le système, effacer le root, Toque, et l'accès au moteur.

| Qui met à jour | Risque | Mesure |
|---|---|---|
| Système du robot (mise à jour « OTA » Lidl) | remplace le système, retire le root | désactiver l'appli de mise à jour (étape 1.2) |
| Appli Monsieur Cuisine d'origine | peut proposer une mise à jour, réactiver ses services | ne l'ouvrir que si nécessaire ; désactiver ses services de mise à jour |
| Bae Cuisine (Toque) elle-même | aucune : mise à jour **seulement manuelle** (Réglages › Mettre à jour) | rien à faire ; jamais de mise à jour automatique |

### 1.1 Repérer les applis de mise à jour (lecture seule, sans risque)

```
adb shell pm list packages -f | findstr /i "ota update fota tecpal lidl monsieur"
adb shell dumpsys package <paquet> | findstr /i "versionName"
```

On note les noms exacts avant toute action (ils ne sont pas connus à l'avance).

### 1.2 Désactiver (réversible)

```
adb shell pm disable-user --user 0 <paquet-de-mise-à-jour>
```

- Réversible : `adb shell pm enable <paquet>`.
- Ne touche pas au système (pas d'écriture dans `/system`).
- À confirmer paquet par paquet, après vérification qu'il ne sert pas au moteur ni à la balance.

### 1.3 En plus, si besoin (avec root, moins réversible)

Bloquer les serveurs de mise à jour dans `/system/etc/hosts`. Écrire dans `/system` est plus risqué :
seulement si 1.2 ne suffit pas, avec sauvegarde du fichier et accord explicite.

### 1.4 Garder le Wi-Fi sans mise à jour

Le robot garde Internet pour les recettes Lidl et l'heure. Seules les mises à jour sont coupées.

## 2. Piloter le robot par Wi-Fi

### 2.1 Au quotidien : l'appli téléphone (en cours, pas encore sur le robot)

**État réel** : l'appli web et l'API (docs/API-WEB.md) tournent seulement dans le simulateur Node
(`tools/web-dev/robot-simule.js`). Le serveur Kotlin du robot est en cours d'écriture (étape 1 : lecture seule,
étape 2 : commandes) ; rien n'est encore servi par le robot. Cible : l'appli web servie sur le Wi-Fi de la maison,
le téléphone s'appairant une fois avec le code à 4 chiffres affiché sur le robot.

- **Adresse fixe** : réserver l'adresse IP du robot dans la box (bail DHCP fixe), puis ajouter
  `http://<IP>:8080` à l'écran d'accueil de l'iPhone.
- **Jamais ouvert sur Internet** : pas de redirection de port sur la box. Le pilotage ne marche qu'à la maison.
- Commandes protégées par le jeton d'appairage ; le robot revérifie toutes les limites de sécurité.

### 2.2 Pour la maintenance : ADB par Wi-Fi (temporaire)

Permet d'installer une nouvelle version de Bae Cuisine sans câble.

```
adb tcpip 5555              (avec le câble, une fois)
adb connect <IP du robot>:5555
```

- S'arrête au redémarrage du robot : c'est voulu.
- **Ne pas** le rendre permanent (`persist.adb.tcp.port`) : n'importe quel appareil du Wi-Fi aurait alors
  un accès complet au robot, root compris.

### 2.3 Mises à jour de Bae Cuisine par Wi-Fi

Depuis le PC : `adb connect` (2.2) puis installation de l'APK. Ou bouton Réglages › Mettre à jour (depuis
GitHub). Jamais automatique.

## 3. Ordre du jour J (rappel)

1. Pilote, sauvegardes boot + recovery vérifiées (taille non nulle).
2. TWRP, root, installation de Bae Cuisine.
3. Repérage des applis de mise à jour (1.1), puis désactivation confirmée (1.2).
4. Adresse IP fixe dans la box, appairage du téléphone.
5. Premier essai moteur et chauffe : **bol vide**, utilisateur présent, main près de l'interrupteur.
