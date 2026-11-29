/* Démo sans robot : un « faux robot » dans le navigateur. Il répond aux mêmes adresses /api/… que le robot simulé
 * (tools/web-dev/robot-simule.js) avec le vrai moteur de cuisson (window.Auto = autonomie.js) et le temps accéléré ×10.
 * Utilisé uniquement par la démo construite avec construire-demo.js ; jamais sur le vrai robot.
 * Les données (favoris, notes, semaine, réglages, recettes créées) restent dans ce navigateur (localStorage « demo. »). */
(function () {
  "use strict";
  const A = window.Auto;
  const realFetch = window.fetch.bind(window);
  delete window.EventSource;                       // pas de flux en direct : l'appli interroge l'état chaque seconde
  try { localStorage.setItem("toque.token", "demo"); } catch (_) {}   // déjà « appairé »

  // ---------------------------------------------------------------- données
  const load = (k, d) => { try { return JSON.parse(localStorage.getItem("demo." + k)) || d; } catch (_) { return d; } };
  const save = (k, v) => { try { localStorage.setItem("demo." + k, JSON.stringify(v)); } catch (_) {} };
  const user = Object.assign({ notes: {}, favorites: [], week: null, recipes: [], rev: 1,
    settings: { ntfy: { on: false, topic: "" }, nutrition: { kcal: 2000, dinnerShare: 35, protein: 0 }, kid: false } }, load("user", {}));
  const keep = () => save("user", user);
  const bump = () => { user.rev++; keep(); };
  const noteOf = (id) => user.notes[id] || (user.notes[id] = { rating: 0, note: "", made: [] });
  let RECIPES = [], BY_ID = new Map();
  const ready = realFetch("demo-recettes.json").then((r) => r.json()).then((list) => {
    RECIPES = list.concat(user.recipes.map((r) => { try { return A.prepare(r); } catch (_) { return null; } }).filter(Boolean));
    BY_ID = new Map(RECIPES.map((r) => [r.id, r]));
  });

  // ---------------------------------------------------------------- machine virtuelle (comme robot-simule.js)
  const machine = { lidOpens: 0, lidOpen: false, bowl: true, weightG: 0, tempC: 22, speed: 0, reverse: false, targetC: 0, tareG: 0 };
  let speedup = 10, run = null;
  const TEMPS_OK = [0, 37, 45, 50, 55, 60, 65, 70, 75, 80, 85, 90, 95, 100, 105, 110, 115, 120, 125, 130];
  function manualSetting(b) {
    const int = (v) => Math.round(Number(v)), program = String(b.program || "");
    const base = { seconds: int(b.seconds), speed: 0, tempC: 0, reverse: false, accessory: "blade", pulses: 0 };
    if (program === "turbo") { const n = int(b.pulses); if (!(n >= 1 && n <= 10)) return "Turbo : de 1 à 10 impulsions."; return Object.assign(base, { program, seconds: n, speed: 10, pulses: n }); }
    if (!(base.seconds >= 1)) return "Durée manquante.";
    if (program === "petrir" || program === "vapeur" || program === "rissoler") return Object.assign(base, { program });
    if (program !== "manuel") return "Programme inconnu.";
    const speed = int(b.speed), tempC = int(b.tempC || 0);
    if (!(speed >= 1 && speed <= 10)) return "Vitesse de 1 à 10.";
    if (!TEMPS_OK.includes(tempC)) return "Température non proposée par le robot.";
    return Object.assign(base, { program, speed, tempC, reverse: !!b.reverse, accessory: b.accessory === "whisk" ? "whisk" : "blade" });
  }
  const machineState = () => ({ link: "ok", ready: machine.bowl && !run, lidOpen: machine.lidOpen, bowl: machine.bowl, weightG: Math.round(machine.weightG),
    tempC: Math.round(machine.tempC), speed: machine.speed, reverse: machine.reverse, tareG: Math.round(machine.tareG || 0), message: run ? "Cuisson en cours" : "" });
  const engine = A.createEngine({ machine, setMotor(s) { machine.speed = s ? s.speed : 0; machine.reverse = s ? !!s.reverse : false; machine.targetC = s ? s.tempC || 0 : 0; }, beep() {} });
  let last = Date.now(), lastRecorded = null;
  setInterval(() => {
    const now = Date.now(), dt = now - last; last = now; const simDt = dt * speedup;
    if (machine.targetC > 0) machine.tempC += Math.sign(machine.targetC - machine.tempC) * Math.min(Math.abs(machine.targetC - machine.tempC), 0.004 * simDt);
    else machine.tempC = Math.max(22, machine.tempC - 0.0006 * simDt);
    run = engine.tick(dt, simDt);
    const v = engine.view();
    if (v && v.phase === "done" && v.recipeId !== "manuel" && lastRecorded !== v.recipeId + "@" + v.startedAt) { lastRecorded = v.recipeId + "@" + v.startedAt; noteOf(v.recipeId).made.push(new Date().toISOString()); keep(); }
  }, 200);

  // ---------------------------------------------------------------- adresses /api/…
  async function handle(method, p, body) {
    await ready;
    const fav = new Set(user.favorites);
    if (method === "GET") {
      if (p === "/api/info") return [200, { name: "Toque", robot: "Démo sans robot", version: "demo", recipes: RECIPES.length, simulator: true, speedup }];
      if (p === "/api/recipes") return [200, { recipes: RECIPES.map((r) => A.summary(r, fav.has(r.id))) }];
      if (p.startsWith("/api/recipes/")) { const r = BY_ID.get(decodeURIComponent(p.slice(13))); return r ? [200, A.detail(r, fav.has(r.id))] : [404, { error: "Recette introuvable" }]; }
      if (p === "/api/settings") return [200, { settings: user.settings, rev: user.rev }];
      if (p === "/api/week") return [200, { week: user.week, rev: user.rev }];
      if (p === "/api/notes") return [200, { notes: user.notes }];
      if (p === "/api/state") return [200, { machine: machineState(), run: engine.view(), rev: user.rev }];
      return [404, { error: "Inconnu" }];
    }
    if (p === "/api/pair") return [200, { token: "demo" }];
    if (p === "/api/sim") {
      if (body.action === "open") { machine.lidOpen = true; machine.lidOpens++; }
      else if (body.action === "close") machine.lidOpen = false;
      else if (body.action === "pour" || body.action === "pourAll") {
        if (!machine.lidOpen) return [409, { error: "Ouvre d'abord le couvercle." }];
        const v = engine.view(), want = v && v.add ? Math.max(0, v.add.grams - (machine.weightG - v.add.startWeight)) : 200;
        machine.weightG += body.action === "pour" ? Number(body.grams) || 100 : want;
      } else if (body.action === "speed") speedup = Math.max(1, Math.min(120, Number(body.x) || 1));
      return [200, { ok: true }];
    }
    if (p === "/api/favorite") { if (body.on) fav.add(body.id); else fav.delete(body.id); user.favorites = [...fav]; keep(); return [200, { ok: true }]; }
    if (p === "/api/settings") {
      const s = user.settings, b = body.settings || {};
      if (b.ntfy) s.ntfy.on = !!b.ntfy.on;
      if (b.nutrition) s.nutrition = { kcal: Math.max(1000, Math.min(5000, Math.round(+b.nutrition.kcal) || 2000)), dinnerShare: Math.max(15, Math.min(60, Math.round(+b.nutrition.dinnerShare) || 35)), protein: Math.max(0, Math.min(300, Math.round(+b.nutrition.protein) || 0)),
      persons: (Array.isArray(b.nutrition.persons) ? b.nutrition.persons : []).slice(0, 2).filter((x) => x && typeof x === "object").map((x) => ({ name: String(x.name || "").slice(0, 20), sex: x.sex === "h" || x.sex === "f" ? x.sex : "", age: +x.age > 0 ? Math.max(10, Math.min(100, Math.round(+x.age))) : 0, height: +x.height > 0 ? Math.max(100, Math.min(230, Math.round(+x.height))) : 0, weight: +x.weight > 0 ? Math.max(25, Math.min(250, Math.round(+x.weight))) : 0, sport: Math.max(0, Math.min(30, Math.round(+x.sport) || 0)), goal: ["perdre", "garder", "prendre"].includes(x.goal) ? x.goal : "garder" })) };
      if (b.kid !== undefined) s.kid = !!b.kid;
      bump(); return [200, { settings: s }];
    }
    if (p === "/api/ntfy-test") return [409, { error: "Démo : les alertes sur le téléphone marcheront avec le vrai robot." }];
    if (p === "/api/week") {
      const w = body.week || {};
      user.week = { n: +w.n || 5, people: +w.people || 2, maxMin: +w.maxMin || 0, ids: (w.ids || []).filter((id) => BY_ID.has(id)).slice(0, 7), locked: (w.locked || []).slice(0, 7),
        checked: (w.checked || []).map(String).slice(0, 300), extra: (w.extra || []).map((x) => String(x).slice(0, 80)).slice(0, 60), healthy: !!w.healthy,
      themes: (Array.isArray(w.themes) ? w.themes : []).filter((x) => ["france", "medit", "asie", "orient", "ameriques", "reconfort", "famille", "vege", "poisson", "leger"].includes(x)).slice(0, 10),
      course: { entree: !!(w.course && w.course.entree), dessert: !!(w.course && w.course.dessert) },
      starters: (Array.isArray(w.starters) ? w.starters : []).filter((id) => BY_ID.has(id)).slice(0, 7),
      desserts: (Array.isArray(w.desserts) ? w.desserts : []).filter((id) => BY_ID.has(id)).slice(0, 7) };
      bump(); return [200, { ok: true, week: user.week }];
    }
    if (p === "/api/notes") {
      if (!BY_ID.has(body.id)) return [404, { error: "Recette introuvable" }];
      const n = noteOf(body.id);
      if (body.rating !== undefined) n.rating = Math.max(0, Math.min(5, Math.round(Number(body.rating) || 0)));
      if (body.note !== undefined) n.note = String(body.note).slice(0, 2000);
      if (body.made) n.made.push(new Date().toISOString());
      keep(); return [200, { ok: true, note: n }];
    }
    if (p === "/api/recipes") {
      const b = body.recipe || {};
      const steps = (Array.isArray(b.steps) ? b.steps : []).slice(0, 40).filter((s) => s && typeof s === "object").map((s) => {
        const st = { text: String(s.text || "").slice(0, 600) };
        if (s.machine) { const m = manualSetting(s.machine); if (typeof m === "string") throw Object.assign(new Error(m), { status: 400 }); st.machine = m; }
        if (s.weigh && +s.weigh.grams > 0) st.weigh = { label: String(s.weigh.label || "").slice(0, 40), grams: Math.round(+s.weigh.grams) };
        return st;
      }).filter((s) => s.text || s.machine);
      const r = { id: /^user-[a-z0-9-]{1,40}$/.test(String(b.id || "")) ? String(b.id) : "user-" + Date.now().toString(36), title: String(b.title || "").slice(0, 120).trim(),
        servings: Math.max(1, Math.min(20, +b.servings || 4)), totalMinutes: Math.max(0, +b.totalMinutes || 0), difficulty: 1, source: "user", image: "",
        tags: (Array.isArray(b.tags) ? b.tags : []).filter((t) => typeof t === "string").slice(0, 10).map((t) => t.slice(0, 30)),
        ingredients: [{ group: "", items: (Array.isArray(b.ingredients) ? b.ingredients : []).slice(0, 60).map((it) => ({ qty: String((it && it.qty) || "").slice(0, 12), unit: String((it && it.unit) || "").slice(0, 16), name: String((it && it.name) || "").slice(0, 80), note: "" })).filter((it) => it.name) }],
        steps, author: "Moi", notes: String(b.notes || "").slice(0, 1000) };
      if (!r.title || !r.steps.length) return [400, { error: "Il faut un titre et au moins une étape." }];
      if (!r.steps.some((s) => s.machine)) return [400, { error: "Ajoute au moins une étape avec un réglage du robot." }];
      if (!A.safe(r)) return [400, { error: "Un réglage sort des limites de sécurité du robot." }];
      const prep = A.prepare(r);
      user.recipes = user.recipes.filter((x) => x.id !== r.id).concat(r);
      RECIPES = RECIPES.filter((x) => x.id !== r.id).concat(prep); BY_ID.set(prep.id, prep);
      bump(); return [200, { ok: true, id: r.id }];
    }
    if (p === "/api/recipes/delete") {
      if (!String(body.id).startsWith("user-")) return [400, { error: "Seules tes recettes peuvent être supprimées." }];
      user.recipes = user.recipes.filter((x) => x.id !== body.id); RECIPES = RECIPES.filter((x) => x.id !== body.id); BY_ID.delete(body.id);
      bump(); return [200, { ok: true }];
    }
    if (p === "/api/cook") {
      const r0 = BY_ID.get(body.id); if (!r0) return [404, { error: "Recette introuvable" }];
      const k = Math.max(.25, Math.min(4, Number(body.scale) || 1));
      let r = r0;
      if (k !== 1) {
        const load = (r0.ingredients || []).flatMap((g) => g.items).reduce((t, it) => {
          const q = parseFloat(String(it.qty).replace(",", ".")) || 0, u = A.norm(it.unit || "");
          return t + (u === "kg" || u === "l" ? q * 1000 : u === "g" || u === "ml" ? q : u === "cl" ? q * 10 : 0);
        }, 0) * k;
        if (load > Math.max(2200, (load / k) * 1.05)) return [409, { error: "Trop pour le bol : environ " + String(Math.round(load / 100) / 10).replace(".", ",") + " kg d'ingrédients (2,2 kg maximum). Fais-le en deux fois." }];
        r = Object.assign({}, r0, { title: r0.title + " (×" + (Math.round(k * 100) / 100).toString().replace(".", ",") + ")",
          steps: r0.steps.map((s) => s.weigh ? Object.assign({}, s, { weigh: { label: s.weigh.label, grams: Math.round(s.weigh.grams * k) } }) : s) });
      }
      const err = engine.start(r, { hotBlendOk: !!body.hotBlendOk, from: "téléphone" });
      return err ? [409, { error: err }] : [200, { ok: true }];
    }
    if (p === "/api/control") { const err = engine.control(String(body.action || ""), body); return err ? [409, { error: err }] : [200, { ok: true }]; }
    if (p === "/api/manual") {
      const m = manualSetting(body); if (typeof m === "string") return [400, { error: m }];
      if (machine.lidOpen) return [409, { error: "Ferme le couvercle avant de démarrer." }];
      if (m.program === "turbo" && machine.tempC >= 60) return [409, { error: "Turbo refusé : le contenu est encore à " + Math.round(machine.tempC) + " °C (60 °C maximum)." }];
      const label = String(body.label || "").slice(0, 60);
      const r = { id: "manuel", title: "Mode manuel · " + (label || "réglage libre"), steps: [{ text: label || "Réglage manuel", machine: m, stop: "auto" }], ingredients: [],
        hotBlend: m.program === "manuel" && !m.tempC && m.speed >= 4 && machine.tempC >= 60 };
      if (!A.safe(r)) return [400, { error: "Réglage hors des limites de sécurité du robot." }];
      const err = engine.start(r, { hotBlendOk: !!body.hotBlendOk, from: "téléphone" });
      return err ? [409, { error: err }] : [200, { ok: true }];
    }
    if (p === "/api/tare") { machine.tareG = machine.weightG; return [200, { ok: true }]; }
    return [404, { error: "Inconnu" }];
  }

  window.fetch = async function (input, init) {
    const url = new URL(typeof input === "string" ? input : input.url, location.href);
    const i = url.pathname.indexOf("/api/");
    if (i < 0 || url.pathname.startsWith("/api/image/", i)) return realFetch(input, init);
    const method = ((init && init.method) || "GET").toUpperCase();
    let body = {};
    try { body = init && init.body ? JSON.parse(init.body) : {}; } catch (_) {}
    let out;
    try { out = await handle(method, url.pathname.slice(i), body); }
    catch (e) { out = [e.status || 500, { error: e.status ? e.message : "Erreur de la démo" }]; }
    return new Response(JSON.stringify(out[1]), { status: out[0], headers: { "Content-Type": "application/json" } });
  };
})();
