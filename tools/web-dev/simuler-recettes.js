#!/usr/bin/env node
/*
 * Simulation large : déroule de bout en bout, via l'API du robot SIMULÉ, des recettes tirées au hasard
 * (graine fixe), accélérées ×120. Jamais le vrai robot : refuse tout hôte autre que localhost.
 *   node tools/web-dev/simuler-recettes.js <code d'appairage> <port> [n=80] [graine=1]
 * Pour chaque recette : lancement sans refus inattendu, fin du programme, aucun texte technique
 * (undefined, null, NaN, [object…), aucune alerte « incohérence » dans le journal (GET /api/logs?min=A),
 * et chaque étape facultative (« si nécessaire… ») est sautée avec « skip » (le moteur doit passer à la suivante).
 * Les recettes variées sont tirées par familles : Lidl, Bae (perso/monde), fouet, vapeur, pétrir, Turbo, rissoler.
 * Limite d'API : 900 requêtes/min au total (la lecture des ~2000 recettes est donc étalée, ~3 min) et 90 commandes/min (hors /api/sim) : le script attend sur 429. Compter ~10 min pour 80 recettes.
 */
"use strict";
const http = require("http");
const CODE = process.argv[2], PORT = Number(process.argv[3] || 0), N = Number(process.argv[4] || 80), SEED = Number(process.argv[5] || 1), ONLY = (process.argv[6] || "").split(",").filter(Boolean);   // 6e argument facultatif : ids à rejouer
if (!/^\d{4}$/.test(CODE || "") || !PORT) { console.error("Usage : node tools/web-dev/simuler-recettes.js <code> <port> [n] [graine]"); process.exit(2); }
if (PORT === 8090) { console.error("Le port 8090 est celui de l'utilisateur : utilise un autre simulateur."); process.exit(2); }

let TOKEN = "";
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
function call(method, path, body) { return call1(method, path, body).then(async (r) => { for (let i = 0; i < 30 && r.status === 429 && !path.startsWith("/api/pair"); i++) { await sleep(3000); r = await call1(method, path, body); } return r; }); }
function call1(method, path, body) {
  return new Promise((resolve) => {
    const headers = { "Content-Type": "application/json" };
    if (TOKEN) headers.Authorization = "Bearer " + TOKEN;
    const q = http.request({ host: "127.0.0.1", port: PORT, path, method, headers }, (s) => {
      let d = ""; s.on("data", (c) => (d += c)); s.on("end", () => { let j = null; try { j = JSON.parse(d); } catch (_) {} resolve({ status: s.statusCode, body: j }); });
    });
    q.on("error", (e) => resolve({ status: 0, body: { error: e.message } }));
    q.end(body === undefined ? undefined : JSON.stringify(body));
  });
}
// POST qui attend si le limiteur répond 429
async function post(path, body) {
  for (let i = 0; i < 40; i++) {
    const r = await call("POST", path, body);
    if (r.status !== 429) return r;
    await sleep(3000);
  }
  return { status: 429, body: { error: "limiteur" } };
}
function rng(seed) { let a = seed >>> 0; return () => { a = (a + 0x6D2B79F5) >>> 0; let t = a; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }

const TECH = /undefined|\bnull\b|\bNaN\b|\[object|\{\{|\$\{|=>|\bfunction\b|\bTODO\b|%s|\bmachine\.|\bstop:/;
const OPTIONAL = /si n[ée]cessaire|si besoin|sinon|le cas échéant/i;
const feats = (r) => {
  const st = r.steps || [], progs = st.map((s) => s.machine && s.machine.program).filter(Boolean);
  const f = [];
  if (/^(perso|monde)-/.test(r.id)) f.push("bae"); else f.push("lidl");
  if (st.some((s) => s.machine && s.machine.accessory === "whisk")) f.push("fouet");
  if (progs.includes("vapeur")) f.push("vapeur");
  if (progs.includes("petrir")) f.push("petrir");
  if (progs.includes("turbo")) f.push("turbo");
  if (progs.includes("rissoler")) f.push("rissoler");
  if (st.some((s) => (s.stop === "add" || s.stop === "hand") && OPTIONAL.test(s.text || ""))) f.push("facultative");
  return f;
};

(async () => {
  let r = await call("POST", "/api/pair", { code: CODE, device: "simulation-large" });
  TOKEN = r.body && r.body.token;
  if (!TOKEN) { console.error("Appairage refusé :", JSON.stringify(r.body)); process.exit(1); }
  r = await call("GET", "/api/info");
  if (!r.body || !r.body.simulator) { console.error("Ce n'est pas un robot simulé : arrêt."); process.exit(1); }
  const list = (await call("GET", "/api/recipes")).body.recipes;
  const details = [];
  for (const s of list) { await sleep(75); const d = await call("GET", "/api/recipes/" + encodeURIComponent(s.id)); if (d.body && d.body.steps) details.push(d.body); }
  const rand = rng(SEED), fam = {};
  for (const d of details) for (const f of feats(d)) (fam[f] = fam[f] || []).push(d);
  const pick = new Map(), names = Object.keys(fam).sort();
  const quota = Math.max(2, Math.floor(N / names.length));
  for (const f of names) { let t = 0; while (t < quota && pick.size < N && t < fam[f].length * 2) { const d = fam[f][Math.floor(rand() * fam[f].length)]; if (!pick.has(d.id)) pick.set(d.id, d); t++; } }
  while (pick.size < N && pick.size < details.length) { const d = details[Math.floor(rand() * details.length)]; pick.set(d.id, d); }
  const todo = ONLY.length ? details.filter((d) => ONLY.includes(d.id)) : [...pick.values()];
  console.log("Simulation de " + todo.length + " recettes (graine " + SEED + ", familles " + names.map((f) => f + ":" + fam[f].length).join(" ") + ")");

  await post("/api/sim", { action: "speed", x: 120 });
  await call("POST", "/api/sim", { action: "close" });
  const problems = []; let ok = 0, skips = 0;
  const known = new Set();
  const lg0 = (await call("GET", "/api/logs?min=A&max=1000")).body.entries || [];
  lg0.forEach((e) => known.add(e.time + e.tag + e.msg));

  for (let n = 0; n < todo.length; n++) {
    const rec = todo[n], bad = [];
    const fail = (m) => bad.push(m);
    for (const s of rec.steps) if (TECH.test(s.text || "")) fail("texte technique dans la recette : « " + String(s.text).slice(0, 80) + " »");
    // bol froid et pesée remise à zéro entre deux recettes
    for (let i = 0; i < 100; i++) { const st = (await call("GET", "/api/state")).body; if (!st || st.machine.tempC < 45) break; await sleep(200); }
    { const st0 = (await call("GET", "/api/state")).body; if (st0 && st0.run) { if (st0.run.phase !== "done" && st0.run.phase !== "stopped") await post("/api/control", { action: "stop" }); await post("/api/control", { action: "clear" }); } }
    await post("/api/tare", {});
    let c = await post("/api/cook", { id: rec.id });
    if (c.status === 409 && /mixage chaud/.test(c.body.error || "")) c = await post("/api/cook", { id: rec.id, hotBlendOk: true });
    if (c.status !== 200) { fail("lancement refusé : " + (c.body && c.body.error)); problems.push([rec.id, bad]); console.log("ÉCHEC " + rec.id + " : " + bad.join(" ; ")); continue; }
    const t0 = Date.now(); let last = null, stuck = 0, finished = false, lastKey = "";
    const seenSkip = new Set();
    while (Date.now() - t0 < 180000) {
      const st = (await call("GET", "/api/state")).body, v = st && st.run;
      if (!v) { fail("le moteur n'a plus de cuisson en cours avant la fin"); break; }
      for (const k of ["text", "next", "message", "title"]) if (TECH.test(String(v[k] || ""))) fail("texte technique (" + k + ") : « " + String(v[k]).slice(0, 80) + " »");
      const key = v.step + ":" + v.phase;
      if (key !== lastKey) { lastKey = key; stuck = 0; } else stuck++;
      if (stuck > 300) { fail("bloquée à l'étape " + (v.step + 1) + " (" + v.phase + ") : " + v.message); break; }
      if (v.phase === "done") { finished = true; await post("/api/control", { action: "clear" }); break; }
      if (v.phase === "stopped") { fail("arrêtée toute seule : " + v.message); break; }
      if (v.phase === "paused") {
        if (/chaud/i.test(v.message)) await post("/api/control", { action: "resume" });
        else { fail("pause inattendue à l'étape " + (v.step + 1) + " : " + v.message); await post("/api/control", { action: "stop" }); break; }
      } else if (v.phase === "add" || v.phase === "hand") {
        if (OPTIONAL.test(v.text || "") && !seenSkip.has(v.step)) {
          seenSkip.add(v.step); const before = v.step;
          const s = await post("/api/control", { action: "skip" });
          if (s.status !== 200) fail("« skip » refusé à l'étape " + (before + 1) + " : " + (s.body && s.body.error));
          else {
            skips++; await sleep(60);
            const w = (await call("GET", "/api/state")).body.run;
            if (w && w.phase !== "done" && w.step <= before) fail("« skip » sans effet : toujours à l'étape " + (before + 1));
            if (w && w.phase === "cooking" && w.step === before) fail("l'étape facultative a démarré malgré « skip »");
          }
        } else if (v.phase === "add" && last !== key) {
          if (v.add && v.add.grams) { await call("POST", "/api/sim", { action: "open" }); await call("POST", "/api/sim", { action: "pourAll" }); await call("POST", "/api/sim", { action: "close" }); await post("/api/tare", {})   /* l'utilisateur retare la balance (ingrédients mis de côté) */; }
          else { await call("POST", "/api/sim", { action: "open" }); await call("POST", "/api/sim", { action: "close" }); }
        } else if (v.phase === "hand") await post("/api/control", { action: "added" });
        else if (v.phase === "add" && stuck > 20) await post("/api/control", { action: "added" });
      } else if (v.phase === "timer") { /* minuteur : on attend */ }
      last = key;
      await sleep(250);
    }
    if (!finished && !bad.length) fail("pas terminée en 180 s");
    // le journal ne doit contenir ni incohérence ni erreur nouvelle
    const lg = (await call("GET", "/api/logs?min=A&max=1000")).body.entries || [];
    for (const e of lg) { const k = e.time + e.tag + e.msg; if (known.has(k)) continue; known.add(k); if (/incoh/i.test(e.tag) || e.level === "E") fail("journal " + e.level + " " + e.tag + " : " + e.msg); }
    await call("POST", "/api/sim", { action: "close" });
    if (bad.length) { problems.push([rec.id, bad]); console.log("ÉCHEC " + rec.id + " (" + rec.title + ") : " + bad.join(" ; ")); }
    else { ok++; console.log("ok " + (n + 1) + "/" + todo.length + " " + rec.id + " · " + feats(rec).join(",") + " · " + Math.round((Date.now() - t0) / 1000) + " s"); }
  }
  await post("/api/sim", { action: "speed", x: 1 });
  console.log("\n" + ok + "/" + todo.length + " recettes sans problème, " + skips + " étapes facultatives sautées, " + problems.length + " en échec.");
  process.exit(problems.length ? 1 : 0);
})();
