#!/usr/bin/env node
/*
 * Tests de l'API (sécurité + limites du robot) contre le robot simulé déjà lancé.
 *   node tools/web-dev/test-api.js <code d'appairage> [port]
 * Ne laisse rien derrière lui : la recette de test est supprimée, le mode manuel arrêté, ntfy laissé tel quel.
 * À lancer juste après le démarrage du simulateur (le test de blocage d'appairage verrouille ensuite
 * 127.0.0.1 pendant 10 minutes : c'est voulu).
 */
"use strict";
const http = require("http");
const CODE = process.argv[2], PORT = Number(process.argv[3] || 8090);
if (!/^\d{4}$/.test(CODE || "")) { console.error("Usage : node tools/web-dev/test-api.js <code à 4 chiffres> [port]"); process.exit(2); }

function call(method, path, body, opt) {
  opt = opt || {};
  return new Promise((resolve) => {
    const headers = Object.assign({ "Content-Type": "application/json" }, opt.token ? { Authorization: "Bearer " + opt.token } : {}, opt.headers || {});
    const q = http.request({ host: "127.0.0.1", port: PORT, path, method, headers }, (s) => {
      let d = ""; s.on("data", (c) => (d += c)); s.on("end", () => { let j = null; try { j = JSON.parse(d); } catch (_) {} resolve({ status: s.statusCode, headers: s.headers, body: j, raw: d }); });
    });
    q.on("error", (e) => resolve({ status: 0, error: e.message, raw: "" }));
    q.end(body === undefined ? undefined : JSON.stringify(body));
  });
}
let pass = 0, fail = 0;
function check(name, ok, detail) { if (ok) pass++; else fail++; console.log((ok ? "  OK   " : "  ÉCHEC ") + name + (ok || detail === undefined ? "" : "  → " + detail)); }

(async () => {
  console.log("Sécurité");
  let r = await call("GET", "/api/info", undefined, { headers: { Host: "evil.example.com" } });
  check("nom de domaine étranger refusé (anti DNS rebinding)", r.status === 421, r.status);
  r = await call("GET", "/");
  check("en-têtes : CSP sans script en ligne", /script-src 'self'/.test(r.headers["content-security-policy"] || ""), r.headers["content-security-policy"]);
  check("en-têtes : nosniff + anti-iframe", r.headers["x-content-type-options"] === "nosniff" && r.headers["x-frame-options"] === "DENY");
  r = await call("GET", "/..%2f..%2fpackage.json");
  check("lecture hors du dossier web refusée", r.status === 403 || r.status === 404, r.status);
  for (const [m, p, b] of [["POST", "/api/cook", { id: "perso-bechamel" }], ["POST", "/api/control", { action: "stop" }], ["POST", "/api/manual", { program: "manuel", seconds: 5, speed: 5 }],
    ["POST", "/api/settings", { settings: { kid: true } }], ["POST", "/api/week", { week: {} }], ["POST", "/api/recipes", { recipe: {} }], ["POST", "/api/notes", { id: "perso-bechamel", rating: 5 }], ["POST", "/api/tare", {}]]) {
    r = await call(m, p, b);
    check("sans appairage : " + p + " refusé", r.status === 401, r.status);
  }
  r = await call("GET", "/api/settings");
  check("canal ntfy caché sans appairage", r.body && r.body.settings && r.body.settings.ntfy.topic === "", JSON.stringify(r.body && r.body.settings && r.body.settings.ntfy));

  r = await call("POST", "/api/pair", { code: CODE });
  const token = r.body && r.body.token;
  check("appairage avec le bon code", r.status === 200 && !!token, r.status);
  if (!token) { console.log("Arrêt : pas de jeton."); process.exit(1); }
  const T = { token };
  r = await call("GET", "/api/settings", undefined, T);
  check("canal ntfy visible une fois appairé", r.body && /^bae-[0-9a-f]+$/.test(r.body.settings.ntfy.topic));

  console.log("Limites du robot (Safety)");
  const refused = [["vitesse 8 en chauffant", { program: "manuel", seconds: 60, speed: 8, tempC: 100 }], ["température hors table", { program: "manuel", seconds: 60, speed: 2, tempC: 133 }],
    ["pétrir 5 min", { program: "petrir", seconds: 300 }], ["Turbo 20 coups", { program: "turbo", pulses: 20 }], ["vitesse 9 pendant 20 min", { program: "manuel", seconds: 1200, speed: 9 }],
    ["fouet en vitesse 6", { program: "manuel", seconds: 60, speed: 6, accessory: "whisk" }], ["lame à l'envers en vitesse 5", { program: "manuel", seconds: 30, speed: 5, reverse: true }],
    ["programme inconnu", { program: "laser", seconds: 5 }], ["durée nulle", { program: "manuel", seconds: 0, speed: 3 }]];
  for (const [n, b] of refused) { r = await call("POST", "/api/manual", b, T); check("refusé : " + n, r.status === 400, r.status + " " + r.raw.slice(0, 80)); }
  r = await call("POST", "/api/manual", { program: "manuel", seconds: 5, speed: 5, label: "Test" }, T);
  check("accepté : hacher 5 s vitesse 5", r.status === 200, r.raw);
  r = await call("POST", "/api/manual", { program: "manuel", seconds: 5, speed: 5 }, T);
  check("refusé : deuxième commande pendant une cuisson", r.status === 409, r.status);
  await call("POST", "/api/control", { action: "stop" }, T); await call("POST", "/api/control", { action: "clear" }, T);
  r = await call("POST", "/api/cook", { id: "perso-veloute-potiron", scale: 6, hotBlendOk: true }, T);
  check("refusé : ×6 déborde du bol", r.status === 409 && /bol/.test(r.raw), r.raw.slice(0, 80));
  r = await call("POST", "/api/cook", { id: "perso-veloute-potiron" }, T);
  check("refusé : mixage chaud non autorisé", r.status === 409, r.raw.slice(0, 80));

  console.log("Limites du robot : non-régression QA du 22/11");
  const wait = (ms) => new Promise((ok) => setTimeout(ok, ms));
  const reset = async () => { await call("POST", "/api/control", { action: "stop" }, T); await call("POST", "/api/control", { action: "clear" }, T); };
  r = await call("POST", "/api/manual", { program: "turbo", pulses: 2, accessory: "whisk" }, T);
  check("refusé : Turbo avec le fouet (Safety accessory_turbo)", r.status === 400, r.status);
  r = await call("POST", "/api/manual", { program: "manuel", seconds: 10, speed: [5] }, T);
  check("refusé : vitesse en tableau", r.status === 400, r.status);
  r = await call("POST", "/api/cook", { id: "web-10222860", scale: 1.05, hotBlendOk: true }, T);
  check("refusé : 2195 g × 1,05 dépasse 2,2 kg", r.status === 409 && /bol/.test(r.raw), r.status + " " + r.raw.slice(0, 80));
  await reset();
  // Turbo : de vrais coups (1 s de lame, 1 s d'arrêt), jamais plus de 3 s d'affilée (bol froid, temps réel ×1)
  await call("POST", "/api/sim", { action: "speed", x: 1 });
  r = await call("POST", "/api/manual", { program: "turbo", pulses: 3 }, T);
  const sp = [];
  for (let i = 0; i < 60; i++) { const s = (await call("GET", "/api/state")).body; if (s.run && s.run.phase === "cooking") sp.push(s.machine.speed); if (s.run && s.run.phase === "done") break; await wait(200); }
  let run10 = 0; for (let i = 0, n = 0; i < sp.length; i++) { n = sp[i] === 10 ? n + 1 : 0; run10 = Math.max(run10, n); }   // relevés de 200 ms
  check("Turbo : coups séparés, jamais plus de 3 s d'affilée", sp.includes(10) && sp.includes(0) && run10 <= 15, sp.join(""));
  await reset();
  // contenu chaud : chauffer vite à 130 °C, couper, puis tester aussitôt (refroidissement lent à ×1)
  await call("POST", "/api/sim", { action: "speed", x: 120 });
  await call("POST", "/api/manual", { program: "manuel", seconds: 1200, speed: 1, tempC: 130 }, T);
  for (let i = 0; i < 100 && (await call("GET", "/api/state")).body.machine.tempC < 120; i++) await wait(100);
  await reset();
  await call("POST", "/api/sim", { action: "speed", x: 1 });
  r = await call("POST", "/api/manual", { program: "petrir", seconds: 30 }, T);
  check("refusé : pétrir un contenu chaud sans accord (Safety hot_blend)", r.status === 409, r.status + " " + r.raw.slice(0, 80));
  await reset();
  r = await call("POST", "/api/recipes", { recipe: { title: "Test chaud", steps: [{ text: "Turbo", machine: { program: "turbo", pulses: 2 } }] } }, T);
  const hid = r.body && r.body.id;
  if (hid) {
    await call("POST", "/api/cook", { id: hid }, T); await call("POST", "/api/control", { action: "added" }, T);
    await wait(5800);   // décompte de 5 s
    const sh = (await call("GET", "/api/state")).body;
    check("Turbo de recette refusé sur contenu chaud (Safety turbo_hot)", sh.machine.speed !== 10 && sh.run && sh.run.phase === "paused", sh.machine.tempC + " °C, vitesse " + sh.machine.speed + ", " + (sh.run && sh.run.phase));
    await reset(); await call("POST", "/api/recipes/delete", { id: hid }, T);
  } else check("recette Turbo de test créée", false, r.raw.slice(0, 80));
  await call("POST", "/api/sim", { action: "speed", x: 10 });

  console.log("Étape facultative (« Passer cette étape »)");
  await reset();
  r = await call("POST", "/api/recipes", { recipe: { title: "Test facultatif", steps: [
    { text: "Ajouter un peu d'eau si nécessaire." },
    { text: "Mixer", machine: { program: "manuel", seconds: 5, speed: 5 } },
    { text: "Servir." }] } }, T);
  const oid = r.body && r.body.id;
  if (oid) {
    await call("POST", "/api/sim", { action: "speed", x: 1 });
    r = await call("POST", "/api/cook", { id: oid }, T);
    let so = (await call("GET", "/api/state")).body.run;
    check("étape facultative : la recette attend à l'étape 1", r.status === 200 && so && so.step === 0 && /si nécessaire/.test(so.text) && (so.phase === "hand" || so.phase === "add"), JSON.stringify(so && [so.step, so.phase]));
    r = await call("POST", "/api/control", { action: "skip" }, T);
    so = (await call("GET", "/api/state")).body;
    check("« skip » : passe à l'étape suivante sans lancer de réglage", r.status === 200 && so.run && so.run.step === 1 && so.machine.speed === 0, r.status + " " + JSON.stringify(so.run && [so.run.step, so.run.phase]) + " vitesse " + so.machine.speed);
    r = await call("POST", "/api/control", { action: "skip" }, T);
    check("« skip » refusé quand le robot n'attend rien de l'utilisateur (409)", r.status === 409, r.status);
    await reset(); await call("POST", "/api/recipes/delete", { id: oid }, T);
  } else check("recette facultative de test créée", false, r.raw.slice(0, 80));
  await call("POST", "/api/sim", { action: "speed", x: 10 });

  console.log("Recettes créées");
  r = await call("POST", "/api/recipes", { recipe: { title: "Test", steps: [{ text: "x", machine: { program: "manuel", seconds: 60, speed: 8, tempC: 100 } }] } }, T);
  check("refusée : réglage dangereux", r.status === 400, r.raw.slice(0, 80));
  r = await call("POST", "/api/recipes", { recipe: { title: "Test", steps: [{ text: "mélanger" }] } }, T);
  check("refusée : aucune étape robot", r.status === 400);
  r = await call("POST", "/api/recipes", { recipe: { title: "<img src=x onerror=alert(1)>", ingredients: [{ qty: "1", unit: "", name: "<b>x</b>" }], steps: [{ text: "<script>alert(1)</script>", machine: { program: "manuel", seconds: 5, speed: 5 } }] } }, T);
  const id = r.body && r.body.id;
  check("texte avec balises enregistré comme simple texte", r.status === 200 && !!id, r.raw.slice(0, 80));
  r = await call("POST", "/api/recipes/delete", { id: "perso-bechamel" }, T);
  check("refusé : supprimer une recette qui n'est pas à moi", r.status === 400);
  if (id) { r = await call("POST", "/api/recipes/delete", { id }, T); check("ma recette de test supprimée", r.status === 200); }

  console.log("Données partagées");
  const before = (await call("GET", "/api/state")).body.rev;
  const savedWeek = (await call("GET", "/api/week")).body.week;
  await call("POST", "/api/week", { week: { n: 2, people: 2, ids: ["inexistante", "perso-bechamel"], extra: ["café"] } }, T);
  const after = (await call("GET", "/api/state")).body.rev;
  const w = (await call("GET", "/api/week")).body.week;
  check("semaine partagée : identifiants inconnus écartés", w.ids.length === 1 && w.ids[0] === "perso-bechamel", JSON.stringify(w.ids));
  check("les autres téléphones sont prévenus (rev change)", after > before, before + " → " + after);
  await call("POST", "/api/week", { week: savedWeek || { n: 5, people: 2, ids: [] } }, T);

  console.log("Recette piégée (chasse aux failles du 21/11)");
  const X = '<img src=x onerror=alert(1)>';
  r = await call("POST", "/api/recipes", { recipe: { id: 'user-x"><img src=x>', title: "Piège " + X, tags: [{ toLowerCase: 1 }, "a".repeat(5000)],
    ingredients: [{ name: "poulet " + X, qty: X, unit: "g" }, null], steps: [null, { text: X, machine: { program: "manuel", seconds: 60, speed: 1, tempC: 100 } }] } }, T);
  check("données bizarres : pas d'erreur 500", r.status === 200, r.status + " " + r.raw.slice(0, 80));
  const trap = r.body && r.body.id;
  check("identifiant libre refusé (régénéré)", /^user-[a-z0-9-]+$/.test(trap || ""), trap);
  const det = trap ? (await call("GET", "/api/recipes/" + trap)).body : null;
  check("étiquettes nettoyées (texte, 30 caractères max)", det && (det.tags || []).every((t) => typeof t === "string" && t.length <= 30), det && JSON.stringify(det.tags).slice(0, 80));
  if (trap) await call("POST", "/api/recipes/delete", { id: trap }, T);
  const sse = await Promise.all([0, 1, 2, 3, 4, 5].map(() => new Promise((res) => {
    const q = http.get({ host: "127.0.0.1", port: PORT, path: "/api/events" }, (s) => {
      let got = false; s.on("data", (c) => { if (String(c).includes("data:")) got = true; });
      setTimeout(() => { q.destroy(); res(got); }, 900);
    }); q.on("error", () => res(false));
  })));
  check("flux en direct : 2 maximum par appareil (ferme les onglets de l'appli sur ce PC avant le test)", sse.filter(Boolean).length <= 2 && sse.filter(Boolean).length >= 1, sse.filter(Boolean).length + " acceptés");

  console.log("Sécurité : non-régression QA du 22/11");
  r = await call("POST", "/api/sim", { action: "close" }, { headers: { "Content-Type": "text/plain" } });
  check("POST text/plain refusé (CSRF)", r.status === 415, r.status);
  r = await call("POST", "/api/pair", { code: "0000" }, { headers: { "Content-Type": "text/plain" } });
  check("appairage text/plain refusé sans compter d'essai", r.status === 415, r.status);
  r = await call("GET", "/%00");
  check("octet nul dans le chemin : 400, pas 500", r.status === 400, r.status);
  const wk = (await call("GET", "/api/week")).body.week;
  await call("POST", "/api/week", { week: Object.assign({}, wk || {}, { locked: "QA-pas-un-tableau", ids: "x", n: 999 }) }, T);
  const wk2 = (await call("GET", "/api/week")).body.week;
  check("semaine : locked/ids toujours des tableaux, n borné", Array.isArray(wk2.locked) && Array.isArray(wk2.ids) && wk2.n <= 7, JSON.stringify({ locked: wk2.locked, ids: wk2.ids, n: wk2.n }));
  await call("POST", "/api/week", { week: wk || { n: 5, people: 2, ids: [] } }, T);
  // liste des recettes en cache : un favori ajouté/retiré doit quand même apparaître tout de suite
  const favOf = async () => ((await call("GET", "/api/recipes")).body.recipes.find((x) => x.id === "perso-bechamel") || {}).favorite === true;   // absent = pas favori
  const fav0 = await favOf();
  await call("POST", "/api/favorite", { id: "perso-bechamel", on: !fav0 }, T);
  const fav1 = await favOf();
  await call("POST", "/api/favorite", { id: "perso-bechamel", on: !!fav0 }, T);
  check("liste en cache mise à jour après un favori", fav1 === !fav0 && (await favOf()) === !!fav0, fav0 + " → " + fav1);

  console.log("Journal du robot");
  r = await call("GET", "/api/logs");
  check("journal : réservé aux téléphones appairés (401)", r.status === 401, r.status);
  const days0 = ((await call("GET", "/api/logs?max=1", undefined, T)).body || {}).days || 7;
  await call("POST", "/api/manual", { program: "manuel", seconds: 5, speed: 9, tempC: 100, label: "QA-journal" }, T);
  r = await call("GET", "/api/logs?min=A&q=QA-journal&max=5", undefined, T);
  check("journal : un refus de sécurité est noté en alerte, avec sa raison", r.status === 200 && r.body.entries.some((e) => e.level === "A" && /hors des limites/.test(e.msg)), JSON.stringify(r.body && r.body.entries).slice(0, 200));
  r = await call("POST", "/api/logs/settings", { days: 500 }, T);
  check("journal : durée de conservation hors 1-90 jours refusée", r.status === 400, r.status);
  r = await call("POST", "/api/logs/settings", { days: days0 }, T);
  check("journal : durée de conservation enregistrée", r.status === 200 && r.body.days === days0, JSON.stringify(r.body));
  r = await call("GET", "/api/logs/export", undefined, T);
  check("journal : export en fichier texte joint", r.status === 200 && /^text\/plain/.test(r.headers["content-type"] || "") && /attachment; filename="journal-robot-/.test(r.headers["content-disposition"] || "") && /QA-journal/.test(r.raw), r.status + " " + r.headers["content-disposition"]);
  r = await call("POST", "/api/logs", { level: "E", msg: "QA erreur téléphone", where: "test" }, T);
  const seen = (await call("GET", "/api/logs?min=E&q=QA%20erreur&max=1", undefined, T)).body;
  check("journal : une erreur remontée par le téléphone est notée", r.status === 200 && seen.entries.length === 1 && seen.entries[0].tag === "téléphone", JSON.stringify(seen && seen.entries));

  console.log("Appairage : blocage des essais");
  let blocked = false;
  for (let i = 0; i < 7; i++) { r = await call("POST", "/api/pair", { code: CODE === "0000" ? "1111" : "0000" }); if (r.status === 429) { blocked = true; break; } }
  check("après 5 mauvais codes : bloqué", blocked);
  r = await call("POST", "/api/pair", { code: CODE });
  check("même le bon code est refusé pendant le blocage", r.status === 429, r.status);

  console.log("\n" + pass + " réussis, " + fail + " échoués");
  process.exit(fail ? 1 : 0);
})();
