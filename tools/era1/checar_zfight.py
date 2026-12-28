"""Procura z-fighting nos modelos de bloco: duas faces visiveis, no mesmo plano, com a mesma normal e area em comum.
Uso: python tools/era1/checar_zfight.py [arquivos...]   (sem argumentos: todos os modelos de bloco do mod)"""
import glob, json, os, sys
from collections import Counter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
AX = {"north": (2, 0), "south": (2, 1), "west": (0, 0), "east": (0, 1), "down": (1, 0), "up": (1, 1)}

def faces(model):
    out = []
    for i, e in enumerate(model["elements"]):
        if e.get("rotation") and e["rotation"].get("angle", 0) != 0:
            continue
        f, t = e["from"], e["to"]
        for name, fd in e.get("faces", {}).items():
            a, side = AX[name]
            plane = (f, t)[side][a]
            others = [k for k in range(3) if k != a]
            rect = tuple((f[k], t[k]) for k in others)
            out.append((name, plane, rect, i, e.get("name", "?")))
    return out

def overlap(r1, r2):
    # tolerancia 0.05: ignora as frestas de 0.01 criadas de proposito pelo fix_zfight
    return all(min(a[1], b[1]) - max(a[0], b[0]) > 0.05 for a, b in zip(r1, r2))

def check(path):
    m = json.load(open(path, encoding="utf-8"))
    if "elements" not in m:
        return []
    fs = faces(m)
    bad = []
    for i in range(len(fs)):
        for j in range(i + 1, len(fs)):
            a, b = fs[i], fs[j]
            if a[0] == b[0] and abs(a[1] - b[1]) < 1e-6 and a[3] != b[3] and overlap(a[2], b[2]):
                bad.append((a[4], b[4], a[0]))
    return bad

if __name__ == "__main__":
    files = sys.argv[1:] or sorted(glob.glob(os.path.join(ROOT, "src/main/resources/assets/modtek/models/block/*.json")))
    total = 0
    for p in files:
        bad = check(p)
        total += len(bad)
        if bad:
            c = Counter(bad)
            print(f"{os.path.basename(p)}: {len(bad)} pares")
            for (x, y, f), n in c.most_common(8):
                print(f"   {n:3d}x  {x} <-> {y}  ({f})")
    print("TOTAL:", total)
