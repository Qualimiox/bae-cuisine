# Prépare les photos des recettes pour le robot : téléchargées une fois, recadrées et compressées en WebP.
# Le robot (et le simulateur) les servent ensuite en local : aucune attente réseau, décodage léger -> pas de lag.
#
#   python tools/web-dev/vignettes.py [dossier-recettes] [dossier-sortie]
#
#   <id>-s.webp : vignette carrée 360 px (~15 Ko) pour les listes et grilles
#   <id>-l.webp : grande photo 1080 px de large (~80 Ko) pour la fiche recette
import io, json, subprocess, sys, time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from PIL import Image

RECETTES = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[3] / "Toque-outils" / "recettes"
SORTIE = Path(sys.argv[2]) if len(sys.argv) > 2 else RECETTES.parent / "vignettes"
UA = {"User-Agent": "toque-recettes-dev/1.0 (outil local de recettes)"}

def sources():
    photos = json.loads((RECETTES / "photos.json").read_text(encoding="utf-8")) if (RECETTES / "photos.json").exists() else {}
    for f in sorted(RECETTES.glob("*.json")):
        if f.name == "photos.json": continue
        try: data = json.loads(f.read_text(encoding="utf-8"))
        except Exception: continue
        for r in (data.get("recipes") if isinstance(data, dict) else data) or []:
            url = r.get("image") or (photos.get(r["id"]) or {}).get("url")
            if url: yield r["id"], url

def fetch(url):
    # curl plutôt qu'urllib : le CDN Lidl n'envoie pas toute sa chaîne de certificats, que curl (magasin
    # de certificats Windows) sait compléter ; la vérification TLS reste active
    for i in range(5):
        p = subprocess.run(["curl", "-sSfL", "--max-time", "40", "-A", UA["User-Agent"], url], capture_output=True)
        if p.returncode == 0 and p.stdout: return p.stdout
        err = RuntimeError((p.stderr or b"").decode(errors="replace").strip() or f"curl {p.returncode}")
        time.sleep(30 if "429" in str(err) else 2 * (i + 1))
    raise err

def make(item):
    rid, url = item
    small, large = SORTIE / f"{rid}-s.webp", SORTIE / f"{rid}-l.webp"
    if small.exists() and large.exists(): return "déjà"
    if "wikimedia" in url: time.sleep(3.0)   # Wikimedia limite le débit
    im = Image.open(io.BytesIO(fetch(url))).convert("RGB")
    w, h = im.size
    big = im if w <= 1080 else im.resize((1080, round(h * 1080 / w)), Image.LANCZOS)
    big.save(large, "WEBP", quality=76, method=5)
    side = min(w, h)
    sq = im.crop(((w - side) // 2, (h - side) // 2, (w + side) // 2, (h + side) // 2)).resize((360, 360), Image.LANCZOS)
    sq.save(small, "WEBP", quality=72, method=5)
    return "ok"

def main():
    SORTIE.mkdir(parents=True, exist_ok=True)
    items = list(dict(sources()).items())
    wiki = [x for x in items if "wikimedia" in x[1]]
    rest = [x for x in items if "wikimedia" not in x[1]]
    done = fail = 0
    def run(pool_size, lst):
        nonlocal done, fail
        with ThreadPoolExecutor(pool_size) as pool:
            for (rid, _), fut in zip(lst, [pool.submit(make, x) for x in lst]):
                try: fut.result(); done += 1
                except Exception as e: fail += 1; print(f"échec {rid} : {e}")
                if (done + fail) % 200 == 0: print(f"{done + fail} / {len(items)}")
    run(8, rest)
    run(1, wiki)
    size = sum(f.stat().st_size for f in SORTIE.glob("*.webp")) / 1e6
    print(f"OK : {done} recettes, {fail} échecs, {size:.0f} Mo dans {SORTIE}")

if __name__ == "__main__":
    main()
