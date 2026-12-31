"""
Modelos com relevo da farm, das maquinas grandes e da Montadora (fases A3, B e C), no estilo "oficina tek".
Gera as texturas bz_*.png e os modelos JSON (blocos e pecas moveis).  Uso: python tools/beleza_fases/modelos.py
"""
import json
import math
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "reator_arco"))
import pintar_blocos as P  # noqa: E402

A = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek")
F, S, G, C, K, W = P.F, P.S, P.G, P.C, P.K, P.W
VERDE = P.ramp("0f302c", "1c5046", "2f7462", "4c9a80", "86c8a8")
GRAF = P.ramp("141a2e", "232a3c", "3a4358", "566178", "8a95ac")
BRASA = P.ramp("6e2408", "b8480e", "f07c1e", "ffb648", "fff0b0")


# ------------------------------------------------------------------ texturas
def metal(R, rebites=True, rr=S):
    a = P.Arte(R[2])
    a.chapa(0, 0, 31, 31, R)
    a.r(2, 15, 29, 15, R[1]); a.r(2, 16, 29, 16, R[3])
    for x, y, n in ((5, 5, 7), (18, 9, 4), (8, 22, 5), (20, 25, 6)):
        a.r(x, y, x + n, y, R[3])
    if rebites:
        for x, y in ((3, 3), (27, 3), (3, 27), (27, 27)):
            a.rebite(x, y, rr)
    return a


def grade():
    a = P.Arte(K[1])
    a.chapa(0, 0, 31, 31, F)
    a.vao(3, 3, 28, 28, F)
    for y in range(6, 27, 5):
        a.r(5, y, 26, y + 1, F[3]); a.r(5, y, 26, y, F[4]); a.r(5, y + 2, 26, y + 2, K[0])
    return a


def listra():
    a = P.Arte(G[2])
    for y in range(32):
        for x in range(32):
            if (x + y) // 6 % 2:
                a.px(x, y, F[0])
            elif (x + y) % 6 == 0:
                a.px(x, y, G[4])
    return a


def quente():
    a = P.Arte(BRASA[2])
    for cx, cy, r, t in ((7, 8, 6, 3), (22, 6, 5, 1), (24, 21, 7, 3), (9, 25, 5, 1), (16, 15, 4, 4), (30, 30, 4, 3), (2, 17, 3, 0)):
        a.disco(r, BRASA, plano=BRASA[t], cx=cx, cy=cy)
        a.disco(r * .5, BRASA, plano=BRASA[min(4, t + 1)], cx=cx - 1, cy=cy - 1)
    return a


def luz(R):
    a = P.Arte(R[2])
    a.chapa(0, 0, 31, 31, R)
    a.disco(9, R, plano=R[3]); a.disco(5, R, plano=R[4], cx=14, cy=14)
    return a


TEXTURAS = {"bz_aco": lambda: metal(S), "bz_ferro": lambda: metal(F), "bz_latao": lambda: metal(G, rr=G), "bz_cobre": lambda: metal(C, rr=G),
            "bz_verde": lambda: metal(VERDE), "bz_grafite": lambda: metal(GRAF), "bz_grade": grade, "bz_listra": listra, "bz_quente": quente,
            "bz_luz": lambda: luz(P.ramp("0d5a34", "169a54", "2ede7c", "8cffb4", "e4ffee"))}


# ------------------------------------------------------------------ geometria
def box(x0, y0, z0, x1, y1, z1, tex, cheia=(), faces=None, rot=None):
    """UV tirada da posicao (encaixada em 0..16); faces em {cheia} mostram a textura inteira."""
    def uv(u0, v0, w, h):
        w, h = min(16, w), min(16, h)
        u0, v0 = u0 % 16, v0 % 16
        u0, v0 = min(u0, 16 - w), min(v0, 16 - h)
        return [round(u0, 3), round(v0, 3), round(u0 + w, 3), round(v0 + h, 3)]
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    planos = {"north": uv(16 - x1, 16 - y1, dx, dy), "south": uv(x0, 16 - y1, dx, dy), "west": uv(z0, 16 - y1, dz, dy),
              "east": uv(16 - z1, 16 - y1, dz, dy), "up": uv(x0, z0, dx, dz), "down": uv(x0, 16 - z1, dx, dz)}
    out = {}
    for f, u in planos.items():
        t = (faces or {}).get(f, tex)
        out[f] = {"texture": "#" + t, "uv": [0, 0, 16, 16] if f in cheia else u}
    e = {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": out}
    if rot:
        e["rotation"] = {"axis": rot[0], "angle": rot[1], "origin": rot[2]}
    return e


def modelo(nome, els, extra=None):
    usadas = {f["texture"][1:] for e in els for f in e["faces"].values()}
    tex = {t: "modtek:block/" + (extra or {}).get(t, "bz_" + t) for t in sorted(usadas)}
    tex["particle"] = next(iter(tex.values()))
    m = {"parent": "minecraft:block/block", "textures": tex, "render_type": "minecraft:cutout", "elements": els}
    with open(os.path.join(A, "models", "block", nome + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(m, f, indent=1)
        f.write("\n")


def moldura(t, e=3):
    """As doze arestas de um cubo."""
    out = []
    for a in (0, 16 - e):
        for b in (0, 16 - e):
            out.append(box(a, 0, b, a + e, 16, b + e, t))                      # em pe
            out.append(box(e, a, b, 16 - e, a + e, b + e, t))                  # ao longo de x
            out.append(box(b, a, e, b + e, a + e, 16 - e, t))                  # ao longo de z
    return out


def cantos(t):
    return [box(x, y, z, x + 4, y + 1, z + 4, t) for x in (-0.25, 12.25) for y in (-0.25, 15.25) for z in (-0.25, 12.25)]


def blocos():
    pass                                                                    # as mega industrias ficam em tools/fabrica/mega_tek.py


def pecas():
    pass
    # braco da Montadora: gira em torno do proprio centro (8, 8) e aponta para +x


def main():
    for nome, fn in TEXTURAS.items():
        fn().im.save(os.path.join(A, "textures", "block", nome + ".png"))
    blocos()
    pecas()
    print("ok")


if __name__ == "__main__":
    main()
