// Ingrédients de « Mon frigo » (écran du robot et téléphone) : liste choisie à la main, rangée par rayon, du plus
// courant au plus rare dans les recettes ; plus un vocabulaire large pour la recherche.
//   node tools/web-dev/exporter-frigo.js <recettes.json>     (recettes.json = GET /api/recipes du robot)
const fs = require("fs"), path = require("path");
const norm = (s) => (s || "").toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "").replace(/œ/g, "oe").replace(/[’'-]/g, " ");
const CHOIX = {
  "Légumes": "Ail, Artichaut, Asperge, Aubergine, Avocat, Betterave, Blette, Brocoli, Butternut, Carotte, Céleri, Céleri-rave, Champignon, Chou blanc, Chou rouge, Chou vert, Chou-fleur, Chou de Bruxelles, Chou chinois, Chou kale, Chou-rave, Ciboule, Concombre, Courge, Courgette, Échalote, Endive, Épinard, Fenouil, Gingembre, Haricot vert, Laitue, Mâche, Navet, Oignon, Panais, Patate douce, Petit pois, Pois gourmand, Poireau, Poivron, Pomme de terre, Potimarron, Potiron, Radis, Roquette, Salade, Tomate, Tomate cerise, Topinambour",
  "Fruits": "Abricot, Ananas, Banane, Cassis, Cerise, Citron, Citron vert, Clémentine, Coing, Figue, Fraise, Framboise, Fruit de la passion, Grenade, Groseille, Kiwi, Mangue, Melon, Mirabelle, Mûre, Myrtille, Nectarine, Orange, Pamplemousse, Papaye, Pastèque, Pêche, Poire, Pomme, Prune, Raisin, Rhubarbe",
  "Viandes": "Agneau, Bacon, Bœuf, Bœuf haché, Boudin, Canard, Chorizo, Côte de porc, Dinde, Escalope, Filet mignon, Foie, Jambon, Jambon cru, Lapin, Lardons, Merguez, Poitrine, Porc, Porc haché, Poulet, Rôti, Salami, Saucisse, Saucisson, Steak, Veau, Viande hachée",
  "Poissons": "Anchois, Bar, Cabillaud, Calamar, Colin, Crabe, Crevette, Dorade, Gambas, Haddock, Hareng, Lieu, Lotte, Maquereau, Merlu, Moules, Œufs de saumon, Pétoncle, Poulpe, Raie, Saint-Jacques, Sardine, Saumon, Saumon fumé, Sole, Surimi, Thon, Truite",
  "Œufs et laitages": "Babeurre, Beurre, Brie, Camembert, Cheddar, Chèvre, Comté, Crème, Crème fraîche, Emmental, Feta, Fromage blanc, Fromage frais, Gorgonzola, Gouda, Gruyère, Halloumi, Lait, Mascarpone, Mozzarella, Œuf, Parmesan, Pecorino, Raclette, Reblochon, Ricotta, Roquefort, Skyr, Yaourt",
  "Herbes": "Aneth, Basilic, Cerfeuil, Ciboulette, Citronnelle, Coriandre, Estragon, Laurier, Menthe, Origan, Persil, Romarin, Sauge, Thym",
  "Féculents": "Boulgour, Chapelure, Couscous, Farine, Fécule, Flocons d'avoine, Gnocchi, Lasagne, Lentilles, Lentilles corail, Macaroni, Nouilles, Pain, Pain de mie, Pâte brisée, Pâte feuilletée, Pâtes, Penne, Polenta, Quinoa, Riz, Riz arborio, Riz basmati, Semoule, Spaghetti, Tagliatelle, Tortilla, Vermicelle",
  "Conserves": "Câpres, Choucroute, Concentré de tomates, Cornichon, Coulis de tomate, Crème de coco, Haricot blanc, Haricot rouge, Lait de coco, Maïs, Olives, Pois cassés, Pois chiches, Pulpe de tomate, Thon en boîte, Tomates concassées, Tomates pelées, Tomates séchées",
  "Épices": "Bouillon, Cannelle, Cardamome, Clou de girofle, Cumin, Curcuma, Curry, Garam masala, Gélatine, Levure, Muscade, Paprika, Piment, Poivre, Ras el hanout, Safran, Sel, Sésame, Vanille",
  "Huiles et sauces": "Harissa, Huile, Huile d'olive, Huile de sésame, Ketchup, Mayonnaise, Miso, Moutarde, Pesto, Sauce huître, Sauce poisson, Sauce soja, Sauce Worcestershire, Tahini, Vinaigre, Vinaigre balsamique",
  "Sucré": "Biscuits, Cacao, Caramel, Cassonade, Chocolat, Chocolat au lait, Chocolat blanc, Chocolat noir, Compote, Confiture, Miel, Nougat, Pâte à tartiner, Pâte d'amande, Sirop d'agave, Sirop d'érable, Spéculoos, Sucre, Sucre glace, Sucre vanillé",
  "Fruits secs": "Amandes, Cacahuètes, Châtaigne, Dattes, Graines de courge, Graines de lin, Graines de tournesol, Marrons, Noisettes, Noix, Noix de cajou, Noix de coco, Pignons, Pistaches, Pruneaux, Raisins secs",
  "Boissons": "Bière, Café, Cidre, Cognac, Jus d'orange, Jus de pomme, Lait d'amande, Rhum, Thé, Vin blanc, Vin rouge",
  "Végétal": "Edamame, Lait d'avoine, Lait de soja, Seitan, Tempeh, Tofu, Tofu fumé",
};
const x = JSON.parse(fs.readFileSync(process.argv[2], "utf8")), list = Array.isArray(x) ? x : x.recipes;
const ings = list.map((r) => (r.ing || []).map((v) => " " + norm(v) + " "));
// mots entiers, pluriels compris : « riz » ne trouve pas « paprizé », « citron vert » veut les deux mots
const rx = (w) => new RegExp(" " + norm(w).split(/\s+/).filter((t) => t.length > 1).map((t) => t.replace(/[sx]$/, "").replace(/eau$/, "eaux?") + "(s|x)?").join("[ ,]+(?:[a-z]+ )?") + "(?![a-z])");
const out = [], miss = [];
for (const [t, s] of Object.entries(CHOIX)) {
  const l = s.split(", ").map((w) => [w, ings.filter((a) => a.some((v) => rx(w).test(v))).length]);
  miss.push(...l.filter((e) => !e[1]).map((e) => e[0]));
  out.push({ t, l: l.filter((e) => e[1]).sort((a, b) => b[1] - a[1]).map((e) => e[0]) });
}
fs.writeFileSync(path.join(__dirname, "../../app/src/main/assets/robot/frigo.json"), JSON.stringify(out));
console.log(out.map((o) => o.t + " " + o.l.length + " : " + o.l.slice(0, 12).join(", ")).join("\n"));
console.log(out.reduce((n, o) => n + o.l.length, 0), "ingrédients ; sans recette :", miss.join(", "));
