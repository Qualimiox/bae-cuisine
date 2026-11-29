# Design : « la cuisine de chef, le soir »

Univers : une cuisine professionnelle après le service. Plan de travail en inox brossé, carrelage noir, braises
encore rouges sous la plancha, casseroles en cuivre, étiquettes de brigade écrites au feutre. Sombre, chaud, précis.

## Couleurs (tokens CSS)

| Token | Valeur | Rôle |
|---|---|---|
| `--bg` « carrelage » | #0E0F10 | fond |
| `--s1` « inox » | #17191B | cartes |
| `--s2` « inox clair » | #1F2225 | champs, puces |
| `--s3` « plan de travail » | #2A2E32 | surfaces surélevées |
| `--stroke` « joint » | #2C3035 | filets |
| `--text` « craie » | #F2EEE8 | texte |
| `--text2` « fumée » | #A8A39B | texte secondaire |
| `--accent` « braise » | #FF7A2F | action principale, chaleur |
| `--accent2` « cuivre » | #E0A070 | accent doux, chiffres |
| `--ok` « basilic » | #5FB97A | réussi, de saison |
| `--warn` « safran » | #F2B544 | à toi, attention |
| `--danger` « piment » | #E5484D | stop, erreur |
| `--cool` « eau » | #5CC0E8 | vapeur, balance |

## Typographie

- **Titres** : Oswald (600/700), condensé, façon ardoise de bistrot ; capitales espacées pour les étiquettes.
- **Texte** : Barlow (400/500/600/700), très lisible, chiffres tabulaires pour les réglages.
- Fichiers embarqués dans `assets/web/fonts/` (licence SIL OFL), aucune requête externe.

## Principes

- Lisible à 2 m : chiffres de cuisson ≥ 40 px, réglages en gros sur les schémas.
- Une seule action principale par écran (bouton braise).
- Schémas : le vrai Monsieur Cuisine en illustration réaliste (inox, reflets, écran lisible), un seul chiffre clé.
- Mouvement : seulement pour expliquer (lame, vapeur, bulles) ; transform/opacity ; doux si « réduire les animations ».

## Règles d'interface (lot UI du 22/11/2026)

- **Aucun geste de glissement** : ni balayage, ni curseur `range` obligatoire. Les réglages se font avec des boutons + / −.
- **Mode manuel** : les trois réglages d'origine du Monsieur Cuisine côte à côte (Temps, Température, Vitesse), + au-dessus,
  − en dessous, chiffre ≥ 40 px (56 px sur le robot). La vitesse plafonne d'elle-même (3 en chauffant ou lame à l'envers,
  4 avec le fouet). Options « Lame à l'envers » et « Fouet » en boutons bascule au-dessus de « Démarrer ».
- **Actions critiques toujours visibles** : pendant une cuisson, Pause / Stop (ou Stop / C'est ajouté) sont dans la barre fixe du bas.
- **Pas à pas** : plein écran sans barre d'onglets, boutons ≥ 64 px (72 px sur le robot), pas de doublon entre le schéma et le texte ;
  sur l'écran 1280 : schéma à gauche, consigne à droite.
- **Listes** : le contenu commence dans le premier tiers de l'écran (recettes : 4 cartes visibles sur iPhone).
- **Schémas** (`schemas.js`) : un seul chiffre clé (≥ 40 px), robot vu de face (lame 4 branches, fouet papillon, résistance sous le bol,
  Varoma avec plateau), sens inverse en safran, vapeur seulement à partir de 90 °C, aucun filtre SVG, transform/opacity seulement.
