// Construit une démo autonome de l'appli téléphone (sans robot) : mêmes fichiers web, plus un « faux robot » qui tourne
// dans le navigateur (vrai moteur de cuisson autonomie.js, temps accéléré ×10) et une sélection de recettes avec photos.
//   node tools/web-dev/construire-demo.js [dossier de sortie]
// Rien n'est envoyé nulle part : les données de la démo restent dans le navigateur (localStorage « demo. »).
const fs = require("fs"), path = require("path");
const auto = require("./autonomie.js");
const OUT = path.resolve(process.argv[2] || path.join(__dirname, "..", "..", "..", "Toque-outils", "demo-telephone"));
const DEF = path.join(__dirname, "..", "..", "..", "Toque-outils", "recettes");
const THUMBS = path.join(DEF, "..", "vignettes");
const WEB = path.join(__dirname, "..", "..", "app", "src", "main", "assets", "web");

fs.rmSync(OUT, { recursive: true, force: true });
fs.mkdirSync(path.join(OUT, "fonts"), { recursive: true });
fs.mkdirSync(path.join(OUT, "api", "image"), { recursive: true });

// recettes : les miennes (dont le Pasulj) et celles du monde, celles qui ont une vignette
const PHOTOS = JSON.parse(fs.readFileSync(path.join(DEF, "photos.json"), "utf8"));
const NUTRI = fs.existsSync(path.join(DEF, "nutrition.json")) ? JSON.parse(fs.readFileSync(path.join(DEF, "nutrition.json"), "utf8")) : {};
const recipes = ["toque-recettes-perso.json", "toque-recettes-monde.json"].flatMap((f) => {
  const raw = JSON.parse(fs.readFileSync(path.join(DEF, f), "utf8"));
  return (Array.isArray(raw) ? raw : raw.recipes).filter((r) => r.steps.some((s) => s.machine) && auto.safe(r));
}).map((r) => {
  if (!r.image && PHOTOS[r.id]) { r.image = PHOTOS[r.id].url; r.imageCredit = PHOTOS[r.id].credit + (PHOTOS[r.id].licence ? " · " + PHOTOS[r.id].licence : "") + " · Wikimedia Commons"; }
  const p = auto.prepare(r); if (NUTRI[r.id]) p.nutrition = NUTRI[r.id]; return p;
}).filter((r) => fs.existsSync(path.join(THUMBS, r.id + "-s.webp")));
for (const r of recipes) {
  fs.copyFileSync(path.join(THUMBS, r.id + "-s.webp"), path.join(OUT, "api", "image", r.id + ".webp"));
}
fs.writeFileSync(path.join(OUT, "demo-recettes.json"), JSON.stringify(recipes));

// fichiers de l'appli, identiques ; seule l'adresse du robot devient relative (« ./api/… »)
const app = fs.readFileSync(path.join(WEB, "app.js"), "utf8").replace('base: "",', 'base: ".",')
  // photos publiées comme fichiers .webp (une seule taille dans la démo)
  .replace('"/api/image/" + encodeURIComponent(r.id) + (big ? "?s=l" : "")', '"/api/image/" + encodeURIComponent(r.id) + ".webp"');
if (!app.includes('encodeURIComponent(r.id) + ".webp"')) throw new Error("app.js : adresse des photos introuvable");
if (!app.includes('base: ".",')) throw new Error("app.js : adresse du robot introuvable");
fs.writeFileSync(path.join(OUT, "app.js"), app);
for (const f of ["app.css", "schemas.js", "guide.js", "courses.js", "batch.js"]) fs.copyFileSync(path.join(WEB, f), path.join(OUT, f));
for (const f of fs.readdirSync(path.join(WEB, "fonts"))) fs.copyFileSync(path.join(WEB, "fonts", f), path.join(OUT, "fonts", f));
fs.writeFileSync(path.join(OUT, "demo-moteur.js"),
  "(function(){var module={exports:{}};\n" + fs.readFileSync(path.join(__dirname, "autonomie.js"), "utf8") + "\nwindow.Auto=module.exports;})();\n");
fs.copyFileSync(path.join(__dirname, "demo-robot.js"), path.join(OUT, "demo-robot.js"));

// page : le corps de index.html, sans les liens d'installation (manifeste, icônes)
const index = fs.readFileSync(path.join(WEB, "index.html"), "utf8");
const body = index.slice(index.indexOf("<body>") + 6, index.indexOf("</body>"))
  .replace('<script src="schemas.js"></script>', '<script src="demo-moteur.js"></script>\n<script src="demo-robot.js"></script>\n<script src="schemas.js"></script>');
if (!body.includes("demo-robot.js")) throw new Error("index.html : scripts introuvables");
fs.writeFileSync(path.join(OUT, "index.html"),
  '<title>Bae best bae cuisine</title>\n<meta name="theme-color" content="#0E0F10">\n<meta name="color-scheme" content="dark">\n' +
  '<link rel="preload" href="fonts/oswald.woff2" as="font" type="font/woff2" crossorigin>\n<link rel="stylesheet" href="fonts/fonts.css">\n<link rel="stylesheet" href="app.css">\n' +
  "<style>:root{color-scheme:dark}html,body{background:#0E0F10}</style>\n" + body);
console.log("OK", recipes.length, "recettes →", OUT);
