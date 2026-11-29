// Tables communes au téléphone et à l'écran du robot : extraites de courses.js, guide.js et app.js pour que les deux
// donnent exactement les mêmes réponses (régimes, saisons, remplaçants, prix). À relancer quand l'un d'eux change :
//   node tools/web-dev/exporter-regles.js
// Écrit app/src/main/assets/robot/*.json et les réponses attendues du test RegimesTest (app/src/test/resources).
const fs = require("fs"), path = require("path");
const ROOT = path.join(__dirname, "..", ".."), WEB = path.join(ROOT, "app/src/main/assets/web"), OUT = path.join(ROOT, "app/src/main/assets/robot");
const TEST = path.join(ROOT, "app/src/test/resources");
fs.mkdirSync(OUT, { recursive: true }); fs.mkdirSync(TEST, { recursive: true });
const read = (f) => fs.readFileSync(path.join(WEB, f), "utf8").replace(/\r\n/g, "\n");
const write = (dir, f, x) => fs.writeFileSync(path.join(dir, f), JSON.stringify(x));
global.window = {};
const src = read("courses.js"), guide = read("guide.js"), app = read("app.js");
(0, eval)(src);
const C = global.window.Courses;

// ---- régimes : chaque régime = motifs interdits (et une étiquette qui suffit à l'autoriser)
const R = {};
for (const n of ["PORC", "ALCOOL", "VIANDE", "POISSON", "LAIT", "GLUTEN"]) R[n] = eval(new RegExp("const " + n + " = (/.*/[a-z]*);").exec(src)[1]).source;
const diets = C.DIETS.map((d) => {
  const line = src.split("\n").find((l) => l.includes('id: "' + d.id + '"')), body = line.slice(line.indexOf("test:"));
  const forbid = Object.keys(R).filter((k) => body.includes("!" + k + ".test")).map((k) => R[k]);
  for (const m of body.matchAll(/!(\/(?:[^/\\]|\\.)+\/)\.test\(k\)/g)) forbid.push(eval(m[1]).source);
  if (!forbid.length) throw new Error("régime illisible : " + d.id);
  return { id: d.id, label: d.label, forbid, tag: (/tagsN \|\| \[\]\)\.includes\("([^"]+)"\)/.exec(body) || [])[1] || "" };
});
const clean = eval(/const clean = \(kw\) => kw\.replace\((\/.*\/g),/.exec(src)[1]).source;
const s0 = src.indexOf("const SEASON = ["), s1 = src.indexOf("\n  ];", s0);
const range = /const R = [^\n]+/.exec(src)[0];
const season = eval("(function(){" + range + "; return [" + src.slice(s0 + "const SEASON = [".length, s1) + "];})()");
let expand = {};
const e0 = app.indexOf("const EXPAND");
if (e0 >= 0) expand = eval("(" + app.slice(app.indexOf("{", e0), app.indexOf("};", e0) + 1) + ")");
write(OUT, "regimes.json", { diets, clean, season, expand });

// ---- remplaçants et prix
const g0 = guide.indexOf("const SUBS = ["), g1 = guide.indexOf("\n  ];", g0);
write(OUT, "remplacants.json", eval(guide.slice(g0 + "const SUBS = ".length, g1 + 4)).map(([r, l]) => [r.source, l]));
const table = (n) => { const i = src.indexOf("const " + n + " = ["), j = src.indexOf("\n  ];", i); return eval('(function(){const SM="Supermarché"; return ' + src.slice(i + ("const " + n + " = ").length, j + 4) + "})()"); };
write(OUT, "prix.json", { P: table("P").map((e) => [e[0].source, e[1], e[2], e[3], e[4], e[5], e[6] || 0, !!e[7]]), U: table("UNITS").map((u) => [u[0].source, u[1], u[2]]) });

// ---- nutrition (données Lidl, par portion)
const nut = path.join(ROOT, "..", "Toque-outils", "recettes", "nutrition.json");
if (fs.existsSync(nut)) {
  const n = JSON.parse(fs.readFileSync(nut, "utf8")), o = {};
  for (const k of Object.keys(n)) o[k] = [n[k].kcal, n[k].glucides, n[k].lipides, n[k].proteines].map((x) => Math.round(x || 0));
  write(OUT, "nutrition.json", o);
}

// ---- réponses du téléphone sur les recettes embarquées : le robot doit donner les mêmes (RegimesTest)
const norm = (s) => (s || "").toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "").replace(/œ/g, "oe");
const expected = {};
for (const f of ["toque-recettes-perso.json", "toque-recettes-monde.json"]) {
  const x = JSON.parse(fs.readFileSync(path.join(ROOT, "app/src/main/assets/recettes", f), "utf8"));
  for (const r of Array.isArray(x) ? x : x.recipes) {
    const kw = norm((r.ingredients || []).flatMap((g) => g.items.map((i) => i.name)).join(" ") + " " + r.title), tagsN = (r.tags || []).map(norm);
    expected[r.id] = { diets: C.DIETS.filter((d) => C.dietOK({ kw, tagsN }, [d.id])).map((d) => d.id), months: [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12].filter((m) => C.seasonOf({ kw }, m).ok) };
  }
}
write(TEST, "regimes-attendus.json", expected);

// ---- « J'ai envie de… » : tables de guide.js, et réponses attendues (WishBatchTest)
(0, eval)(guide);
const G = global.window.Guide;
const w0 = guide.indexOf("const MULTI = ["), w1 = guide.indexOf("let vocab = null", w0);
const T = eval("(function(){ const norm = G.norm;" + guide.slice(w0, w1) + "; return { MULTI, SYN, CUISINES, PLATS, MOODS, EXCL, WSTOP }; })()");
write(OUT, "envie.json", { multi: T.MULTI, syn: T.SYN, cuisines: T.CUISINES, plats: T.PLATS, excl: T.EXCL, stop: [...T.WSTOP], moods: T.MOODS.map(([re, l]) => [re.source, l]) });
(0, eval)(read("batch.js"));
const B = global.window.Batch, all = [];
for (const f of ["toque-recettes-perso.json", "toque-recettes-monde.json"]) { const x = JSON.parse(fs.readFileSync(path.join(ROOT, "app/src/main/assets/recettes", f), "utf8")); all.push(...(Array.isArray(x) ? x : x.recipes)); }
const tagOf = (r, k) => ((r.tags || []).find((t) => t.startsWith(k + ":")) || "").slice(k.length + 1);
const entries = all.map((r, i) => { const words = r.ingredients.flatMap((g) => g.items.map((x) => x.name)).join(" ");
  return { id: r.id, title: r.title, tags: r.tags, minutes: r.totalMinutes || 0, image: r.image || "", theme: tagOf(r, "theme") || "Salé", cuisine: tagOf(r, "cuisine") || "Français",
    plat: tagOf(r, "plat") || "Plats", stops: i % 5, difficulty: r.difficulty || 1, words, kw: norm(words + " " + r.title) }; });
const phone = entries.map((e) => ({ ...e, keywords: norm(e.words), tN: norm(e.title), tagsN: (e.tags || []).map(norm), kcal: 0, favorite: false, servings: 4, source: "import" }));
const Q = ["J'ai du poulet et du riz", "Rapide et léger", "Un dessert au chocolat", "Pâtes au fromage en 20 min", "Végé épicé", "Soupe réconfortante", "Poisson sans gluten", "Asiatique sans porc", "Pour les enfants",
  "Le robot fait tout", "indien épicé sans lactose en 45 minutes", "haricots blancs et tomate", "pouelt au curri", "pour 6 personnes plat facile", "moins de 1 h avec boeuf haché", "sans viande ni oeuf", "salé frais", "passuj"];
const queries = Q.map((q) => { const r = G.wish(phone, q); return { q, understood: r.parsed.understood, ings: r.parsed.ings.map((g) => g.word), full: r.list.filter((x) => x.full).map((x) => x.r.id), part: r.list.filter((x) => !x.full).map((x) => x.r.id) }; });
const groupOf = (p) => p.dry && !p.hot && !p.odor && !p.meat ? 0 : p.sweet ? 1 : !p.odor && !p.meat ? 2 : !p.fish ? 3 : 4;
const batch = {};
all.forEach((r, i) => { const e = entries[i], p = B.profile({ ...r, theme: e.theme, plat: e.plat, stops: 0 });
  batch[r.id] = { theme: e.theme, plat: e.plat, group: groupOf(p), robotMin: p.robotMin, fridge: p.keep.fridge, freezer: p.keep.freezer, flags: [p.sweet, p.hot, p.dry, p.fish, p.meat, p.odor, p.coldStart].map((x) => (x ? "1" : "0")).join("") }; });
write(TEST, "envie-attendue.json", { entries: entries.map(({ words, ...e }) => e), queries, batch });
console.log(queries.map((q) => q.q + " : " + q.full.length + "/" + q.part.length).join(" · "));

// ---- petits pots d'assaisonnement : table de guide.js et réponses attendues sur de vraies lignes d'ingrédients
write(OUT, "petits-pots.json", G.POTS.map((p) => ({ pot: p.pot, alias: p.alias || [], re: p.re.source, not: p.not || "", per: p.per, tip: p.tip || "", count: p.count || "" })));
const LINES = [["2", "", "brins de ciboulette"], ["1", "botte", "persil"], ["20", "g", "persil"], ["2", "c.s.", "menthe, ciselée"], ["3", "", "gousses d’ail"], ["2", "gousses", "ail"], ["150", "g", "oignons"], ["1", "", "oignon"],
  ["1", "", "échalote"], ["15", "g", "gingembre"], ["2", "cm", "gingembre frais"], ["1", "", "piment"], ["1", "c.c.", "piment, en poudre"], ["500", "g", "bouillon de légumes, prêt à l'emploi"], ["2", "", "cubes de bouillon de poulet"],
  ["50", "cl", "bouillon de légumes"], ["1", "c. à soupe", "pâte de curry rouge"], ["1 1/2", "c.c.", "origan, séché"], ["1/2", "poignée", "coriandre"], ["4", "", "feuilles de laurier, séchées"], ["1", "", "feuille de laurier"],
  ["1", "", "gousses de vanille"], ["1", "c.c.", "extrait de vanille"], ["2", "", "brins de thym"], ["1", "", "brins d’aneth"], ["", "", "persil"], ["2", "pincées", "safran"], ["1", "c.c.", "graines de coriandre"], ["1", "", "cuil. d'oignon"],
  ["2", "tiges", "citronnelle"], ["6", "", "feuilles de sauge"], ["1", "c. à café", "garam masala"], ["1", "c.s.", "curry en poudre, doux"], ["200", "g", "oignons nouveaux"], ["1", "pincée", "piment d'espelette"], ["2-3", "", "brins de romarin"]];
for (const r of all.slice(0, 120)) for (const g of r.ingredients) for (const it of g.items) LINES.push([it.qty || "", it.unit || "", it.name]);
write(TEST, "petits-pots-attendus.json", LINES.map(([qty, unit, name]) => ({ qty, unit, name, out: G.potsFor({ qty, unit, name }).map((x) => x.pot + " : " + x.text) })));
console.log(diets.map((d) => d.id + ":" + d.forbid.length + (d.tag ? "+" : "")).join(" "), "·", season.length, "saisons ·", Object.keys(expand).length, "groupes ·", Object.keys(expected).length, "recettes de contrôle");
