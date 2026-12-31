"""
Previa isometrica com textura (z-buffer) das maquinas montadas, sem abrir o jogo.
Uso: python tools/beleza_fases/previa.py pasta_de_saida
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources", "assets", "modtek")
SHADE = {"up": 1.0, "down": .5, "north": .62, "south": .82, "east": .66, "west": .6}
TEX = {}


def tex(ref):
    if ref not in TEX:
        TEX[ref] = np.array(Image.open(os.path.join(A, "textures", ref.split(":")[1] + ".png")).convert("RGBA").crop((0, 0, 32, 32)))
    return TEX[ref]


def cantos(a, b, f):
    (x0, y0, z0), (x1, y1, z1) = a, b
    return {"up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
            "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
            "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)]}[f]


def girar(p, eixo, ang, o):
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    x, y, z = (p[i] - o[i] for i in range(3))
    if eixo == "x":
        y, z = y * c - z * s, y * s + z * c
    elif eixo == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def cena(pecas, largura, altura, escala, meio, fundo=(30, 33, 41, 255)):
    """pecas: (modelo, (dx, dy, dz) em blocos, giro em y em graus)."""
    img = np.zeros((altura, largura, 4), np.uint8)
    img[:] = fundo
    zb = np.full((altura, largura), -1e9)
    cos30, sin30 = math.cos(math.radians(30)), .5

    def proj(p):
        x, y, z = (p[i] / 16 - meio[i] for i in range(3))
        return (largura / 2 + (x - z) * cos30 * escala, altura / 2 + ((x + z) * sin30 - y) * escala, x + y + z)

    for nome, pos, giro in pecas:
        m = nome if isinstance(nome, dict) else json.load(open(os.path.join(A, "models", "block", nome + ".json"), encoding="utf-8"))
        for e in m["elements"]:
            for f, fd in e["faces"].items():
                pts = cantos(e["from"], e["to"], f)
                if "rotation" in e:
                    r = e["rotation"]
                    pts = [girar(p, r["axis"], r["angle"], r["origin"]) for p in pts]
                face = f
                if giro:
                    pts = [girar(p, "y", giro, (8, 8, 8)) for p in pts]
                    lados = ["north", "west", "south", "east"]
                    if f in lados:
                        face = lados[(lados.index(f) + int(giro // 90)) % 4]
                pts = [proj(tuple(p[i] + pos[i] * 16 for i in range(3))) for p in pts]
                t = tex(m["textures"][fd["texture"][1:]])
                k = t.shape[0] / 16
                u0, v0, u1, v1 = [c * k for c in fd["uv"]]
                uvs = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
                for tri in ((0, 1, 2), (0, 2, 3)):
                    (ax, ay, ad), (bx, by, bd), (cx, cy, cd) = (pts[i] for i in tri)
                    den = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
                    if abs(den) < 1e-6:
                        continue
                    x0, x1 = max(0, int(min(ax, bx, cx))), min(largura - 1, int(max(ax, bx, cx)) + 1)
                    y0, y1 = max(0, int(min(ay, by, cy))), min(altura - 1, int(max(ay, by, cy)) + 1)
                    if x1 < x0 or y1 < y0:
                        continue
                    xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
                    w0 = ((by - cy) * (xs - cx) + (cx - bx) * (ys - cy)) / den
                    w1 = ((cy - ay) * (xs - cx) + (ax - cx) * (ys - cy)) / den
                    w2 = 1 - w0 - w1
                    dentro = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
                    d = w0 * ad + w1 * bd + w2 * cd
                    uu = w0 * uvs[tri[0]][0] + w1 * uvs[tri[1]][0] + w2 * uvs[tri[2]][0]
                    vv = w0 * uvs[tri[0]][1] + w1 * uvs[tri[1]][1] + w2 * uvs[tri[2]][1]
                    cor = t[np.clip(vv.astype(int), 0, t.shape[0] - 1), np.clip(uu.astype(int), 0, t.shape[1] - 1)].copy()
                    cor[..., :3] = (cor[..., :3] * SHADE[face]).astype(np.uint8)
                    z = zb[y0:y1 + 1, x0:x1 + 1]
                    ok = dentro & (d > z) & (cor[..., 3] > 0)
                    z[ok] = d[ok]
                    img[y0:y1 + 1, x0:x1 + 1][ok] = cor[ok]
    return Image.fromarray(img)


def estrutura(ctrl):
    """Controlador com a frente para quem olha (sul) e as 12 carcacas."""
    out = [(ctrl, (0, 0, 0), 180)]
    for prof in range(3):
        for lado in (-1, 0, 1):
            if prof or lado:
                out.append(("industrial_casing", (lado, 0, -prof), 0))
            if prof != 1 and lado:
                out.append(("industrial_casing", (lado, 1, -prof), 0))
    return out


def main():
    saida = sys.argv[1]
    fonte = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 26) if os.path.exists("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf") else ImageFont.load_default()

    def nome(im, t):
        ImageDraw.Draw(im).text((im.width / 2, im.height - 24), t, font=fonte, fill=(232, 234, 240), anchor="ms")
        return im

    megas = []
    for ctrl, rotulo, extra in (("mega_press", "Prensa", [("mega_press_ponte", (0, 2, -1), 0), ("mega_press_cabeca", (0, 1.15, -1), 0)]),
                                ("mega_crusher", "Triturador", [("mega_rolo", (-.3, .7, -1), 0), ("mega_rolo", (.3, .7, -1), 0)]),
                                ("mega_furnace", "Alto-forno", [("mega_cadinho", (0, 1, -1), 0), ("mega_metal", (0, 1, -1), 0)])):
        megas.append(nome(cena(estrutura(ctrl) + [("mega_mesa", (0, 0, -1), 0)] + extra, 560, 560, 105, (.5, 1.2, -.5)), rotulo))
    folha = Image.new("RGBA", (1680, 560))
    for i, im in enumerate(megas):
        folha.paste(im, (i * 560, 0))
    folha.save(os.path.join(saida, "previa_mega.png"))

    # farm: trilhos em z, plantacao para -x (a direita de quem olha do sul e a esquerda na imagem)
    farm = [("farm_station", (0, 0, 0), 180)]
    for i in range(1, 7):
        farm.append(("farm_rail", (0, 0, -i), 0))
    carro = -3
    farm += [("farm_carro_poste", (0, 0, carro), 0), ("farm_carro_poste", (5, 0, carro), 0), ("farm_carro_motor", (0, 1, carro), 0)]
    farm += [("farm_carro_viga", (c, 0, carro), 0) for c in range(0, 6)]
    fm = nome(cena(farm, 1100, 640, 105, (2.8, .9, -2.6)), "Farm modular")
    fm.save(os.path.join(saida, "previa_farm.png"))

    mont = [("auto_assembler", (0, 0, 0), 180), ("montadora_braco", (-.32, 0, .32), 45), ("montadora_braco", (.32, 0, -.32), 225)]
    nome(cena(mont, 560, 480, 230, (.5, .75, .5)), "Montadora").save(os.path.join(saida, "previa_montadora.png"))


if __name__ == "__main__":
    main()
