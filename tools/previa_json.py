"""
Previa de qualquer modelo JSON de bloco (com parent, rotacao de elemento e textura), sem abrir o jogo.
Desenho isometrico por software (pintor: faces de tras para a frente), com sombreamento por face.

Uso: python tools/previa_json.py saida.png modelo1 [modelo2 ...]   (nome do modelo: block/xxx ou xxx)
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
SHADE = {"up": 1.0, "down": .5, "north": .8, "south": .8, "east": .6, "west": .6}


def carregar(ref):
    ref = ref.replace("modtek:", "")
    if "/" not in ref:
        ref = "block/" + ref
    tex, els, m = {}, None, None
    p = os.path.join(A, "models", ref + ".json")
    while p and os.path.exists(p):
        m = json.load(open(p, encoding="utf-8"))
        tex = {**m.get("textures", {}), **tex}
        if els is None and "elements" in m:
            els = m["elements"]
        par = m.get("parent", "")
        p = os.path.join(A, "models", par.replace("modtek:", "") + ".json") if par.startswith("modtek:") else None
    return tex, els or []


def img_tex(tex, key, cache):
    ref = key
    for _ in range(5):
        if ref.startswith("#"):
            ref = tex.get(ref[1:], "")
    if ref not in cache:
        f = os.path.join(A, "textures", ref.split(":")[-1] + ".png")
        cache[ref] = Image.open(f).convert("RGBA") if os.path.exists(f) else None
    return cache[ref]


def cantos(e, face):
    (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
    return {"up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
            "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
            "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)]}[face]


def girar(pts, rot):
    if not rot:
        return pts
    a = math.radians(rot["angle"])
    o = rot["origin"]
    c, s = math.cos(a), math.sin(a)
    out = []
    for x, y, z in pts:
        x, y, z = x - o[0], y - o[1], z - o[2]
        if rot["axis"] == "x":
            y, z = y * c - z * s, y * s + z * c
        elif rot["axis"] == "y":
            x, z = x * c + z * s, -x * s + z * c
        else:
            x, y = x * c - y * s, x * s + y * c
        out.append((x + o[0], y + o[1], z + o[2]))
    return out


def desenhar(ref, S=24):
    tex, els = carregar(ref)
    W = int(48 * S / 2)
    img = Image.new("RGBA", (W, W), (30, 33, 39, 255))
    cache, faces = {}, []

    def proj(p):                                      # vista iso de frente-direita (norte para a esquerda)
        x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
        u = (x - z) * math.cos(math.radians(30))
        v = (x + z) * math.sin(math.radians(30)) - y
        d = x + z + y * .01
        return (W / 2 + u * S / 2 * 1.4, W / 2 + v * S / 2 * 1.4 + S), d

    for e in els:
        for f, fd in e.get("faces", {}).items():
            pts = girar(cantos(e, f), e.get("rotation"))
            pp = [proj(p) for p in pts]
            faces.append((sum(d for _, d in pp) / 4, [q for q, _ in pp], f, fd))
    faces.sort(key=lambda t: t[0])
    for _, poly, f, fd in faces:
        t = img_tex(tex, fd.get("texture", ""), cache)
        if t is None:
            col = (200, 0, 200, 255)
        else:
            uv = fd.get("uv", [0, 0, 16, 16])
            w, h = t.size
            sub = t.crop((int(min(uv[0], uv[2]) * w / 16), int(min(uv[1], uv[3]) * h / 16),
                          max(int(max(uv[0], uv[2]) * w / 16), int(min(uv[0], uv[2]) * w / 16) + 1),
                          max(int(max(uv[1], uv[3]) * h / 16), int(min(uv[1], uv[3]) * h / 16) + 1)))
            arr = np.array(sub).reshape(-1, 4)
            arr = arr[arr[:, 3] > 0]
            if not len(arr):
                continue
            col = tuple(int(v) for v in arr[:, :3].mean(0)) + (255,)
        k = SHADE[f]
        col = tuple(int(c * k) for c in col[:3]) + (255,)
        ImageDraw.Draw(img).polygon(poly, fill=col, outline=tuple(int(c * .7) for c in col[:3]))
    return img


def main():
    out, refs = sys.argv[1], sys.argv[2:]
    ims = [desenhar(r) for r in refs]
    sheet = Image.new("RGBA", (sum(i.width for i in ims), max(i.height for i in ims)))
    x = 0
    for i in ims:
        sheet.paste(i, (x, 0))
        x += i.width
    sheet.save(out)


if __name__ == "__main__":
    main()
