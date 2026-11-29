# Génère icon-180.png et icon-512.png (même dessin que icon.svg) sans bibliothèque externe.
#   python tools/web-dev/icones.py
import struct, zlib
from pathlib import Path

WEB = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets" / "web"
BG, FG = (0x0B, 0x0C, 0x0E), (0xFF, 0x8A, 0x3D)

def inside_hat(x, y):  # coordonnées dans un carré de 256
    for cx, cy, r in ((80, 112, 40), (128, 90, 46), (176, 112, 40)):
        if (x - cx) ** 2 + (y - cy) ** 2 <= r * r:
            return True
    if 84 <= x <= 172 and 112 <= y <= 174:
        return True
    if 84 <= x <= 172 and 184 <= y <= 204:
        return True
    return False

def inside_bg(x, y, rx=56):  # carré arrondi (seulement pour l'icône 180 : iOS arrondit lui-même, on remplit tout)
    return True

def render(size, ss=3):
    rows = []
    for py in range(size):
        row = bytearray([0])
        for px in range(size):
            hit = 0
            for sy in range(ss):
                for sx in range(ss):
                    x = (px + (sx + .5) / ss) * 256 / size
                    y = (py + (sy + .5) / ss) * 256 / size
                    hit += inside_hat(x, y)
            a = hit / (ss * ss)
            row += bytes(round(BG[k] + (FG[k] - BG[k]) * a) for k in range(3))
        rows.append(bytes(row))
    raw = b"".join(rows)
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

for s in (180, 512):
    (WEB / f"icon-{s}.png").write_bytes(render(s))
    print("écrit", WEB / f"icon-{s}.png")
