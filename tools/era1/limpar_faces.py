"""Tira dos modelos as faces que ninguem ve ou que piscam: enterradas em outra peca opaca, ou repetidas no mesmo plano.
Uso: python tools/era1/limpar_faces.py modelo.json [...]"""
import json, os, sys
from PIL import Image
from checar_zfight import AX, ROOT

A = os.path.join(ROOT, "src/main/resources/assets/modtek/textures/")
E = 1e-4


def opaque(model, ref):
    seen = 0
    while ref.startswith("#") and seen < 9: ref, seen = model.get("textures", {}).get(ref[1:], ""), seen + 1
    f = A + ref.split(":")[-1] + ".png"
    if not ref.startswith("modtek:") or not os.path.exists(f): return False
    return Image.open(f).convert("RGBA").getchannel("A").getextrema()[0] == 255


def clean(path):
    m = json.load(open(path, encoding="utf-8"))
    els, gone = m["elements"], 0
    straight = [not (e.get("rotation") and e["rotation"].get("angle", 0)) for e in els]
    solid = [s and len(e["faces"]) == 6 and all(opaque(m, f["texture"]) for f in e["faces"].values()) for e, s in zip(els, straight)]
    for i, e in enumerate(els):
        if not straight[i]: continue
        for name in list(e["faces"]):
            a, side = AX[name]
            plane, oth = (e["from"], e["to"])[side][a], [k for k in range(3) if k != a]
            for j, o in enumerate(els):
                if i == j or not solid[j]: continue
                if not all(o["from"][k] <= e["from"][k] + E and o["to"][k] >= e["to"][k] - E for k in oth): continue
                lo, hi = o["from"][a], o["to"][a]
                buried = lo - E <= plane < hi - E if side else lo + E < plane <= hi + E
                same = abs((lo, hi)[side] - plane) < E and name in o["faces"]
                if buried or same:
                    del e["faces"][name]
                    gone += 1
                    break
    return m, gone


if __name__ == "__main__":
    for p in sys.argv[1:]:
        m, n = clean(p)
        if n: json.dump(m, open(p, "w", encoding="utf-8", newline="\n"), indent=2, ensure_ascii=False)
        print(os.path.basename(p), n)
