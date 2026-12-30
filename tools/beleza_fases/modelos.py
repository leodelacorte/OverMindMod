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
    modelo("industrial_casing", moldura("ferro") + cantos("latao") + [box(1.5, 1.5, 1.5, 14.5, 14.5, 14.5, "grafite", cheia=("north", "south", "east", "west", "up", "down"))])
    for nome, faixa in (("mega_press", "listra"), ("mega_crusher", "cobre"), ("mega_furnace", "latao")):
        els = moldura("ferro") + cantos("latao") + [
            box(1.5, 1.5, 2, 14.5, 14.5, 14.5, "grafite", cheia=("east", "west", "south", "up")),
            box(3, 3, 0.75, 13, 13, 2, "ferro", faces={"north": "frente"}, cheia=("north",)),     # painel saliente
            box(2, 13, -0.5, 14, 14.5, 2, faixa), box(2, 1.5, -0.5, 14, 3, 2, "aco"),             # pala e soleira
            box(3.5, 1.8, -1, 5, 2.8, 0, "luz"),
            box(-0.5, 4, 5, 1.5, 12, 11, "grade", cheia=("west",)), box(14.5, 4, 5, 16.5, 12, 11, "grade", cheia=("east",)),
            box(5, 14.5, 5, 11, 16.5, 11, "aco"), box(6.5, 16.5, 6.5, 9.5, 17.5, 9.5, "latao")]
        modelo(nome, els, {"frente": nome + "_front"})

    modelo("auto_assembler", moldura("ferro", 2) + [
        box(1, 0, 1, 15, 3, 15, "grafite"),
        box(1.5, 3, 1.5, 14.5, 12, 14.5, "ferro", faces={"north": "frente", "south": "lado", "east": "lado", "west": "lado"}, cheia=("north", "south", "east", "west")),
        box(0.5, 12, 0.5, 15.5, 14, 15.5, "latao"),
        box(2, 14, 2, 14, 16, 14, "aco", faces={"up": "topo"}, cheia=("up",)),
        box(-0.5, 5, 6, 1.5, 10, 10, "cobre"), box(14.5, 5, 6, 16.5, 10, 10, "cobre")],
        {"frente": "auto_assembler_front", "lado": "auto_assembler_side", "topo": "auto_assembler_top"})

    modelo("farm_station", [
        box(0, 0, 0, 16, 3, 16, "ferro"), box(-0.25, 0, -0.25, 3, 4, 3, "latao"), box(13, 0, -0.25, 16.25, 4, 3, "latao"),
        box(-0.25, 0, 13, 3, 4, 16.25, "latao"), box(13, 0, 13, 16.25, 4, 16.25, "latao"),
        box(2, 3, 2, 14, 13, 14, "verde", faces={"north": "frente", "south": "lado", "east": "lado", "west": "lado"}, cheia=("north", "south", "east", "west")),
        box(1, 13, 1, 15, 15, 15, "aco"), box(4, 15, 4, 12, 18, 12, "grafite", faces={"north": "grade", "south": "grade"}),
        box(5.5, 18, 5.5, 10.5, 19, 10.5, "latao"),
        box(11.5, 15, 11.5, 13.5, 22, 13.5, "cobre"), box(11, 22, 11, 14, 23.5, 14, "ferro"),
        box(2.5, 15, 2.5, 3.5, 19, 3.5, "aco"), box(2, 19, 2, 4, 21, 4, "luz"),
        box(5, 9, 0.75, 11, 12, 2, "latao"), box(14, 4, 5, 15.5, 8, 11, "cobre")],
        {"frente": "farm_station_front", "lado": "farm_station_side"})

    modelo("farm_rail",
           [box(0, 0, z, 16, 1, z + 3, "grafite") for z in (1, 6.5, 12)]
           + [box(x, 1, 0, x + 2, 2.5, 16, "ferro") for x in (3, 11)]
           + [box(x - 0.5, 2.5, 0, x + 2.5, 3.25, 16, "aco") for x in (3, 11)]
           + [box(x, 1, z, x + 1, 1.75, z + 1, "latao") for x in (1.25, 13.75) for z in (2, 7.5, 13)])


def pecas():
    modelo("farm_carro_poste", [
        box(3, 2, 6, 13, 5, 10, "ferro"),
        box(3.5, 0, 3, 6, 4, 7, "grafite"), box(10, 0, 3, 12.5, 4, 7, "grafite"), box(3.5, 0, 9, 6, 4, 13, "grafite"), box(10, 0, 9, 12.5, 4, 13, "grafite"),
        box(6, 5, 6, 10, 24, 10, "verde"), box(5, 5, 5, 11, 8, 11, "latao"), box(5.5, 14, 5.5, 10.5, 15.5, 10.5, "aco"),
        box(4.5, 23, 4.5, 11.5, 30, 11.5, "ferro"), box(6, 30, 6, 10, 31.5, 10, "latao")])
    # trelica: um trecho de uma casa ao longo de x, com o suporte da cabeca
    modelo("farm_carro_viga", [
        box(0, 24, 6, 16, 26, 10, "verde"), box(0, 29, 7, 16, 30.5, 9, "aco"),
        box(1, 26, 7.25, 2.5, 29, 8.75, "ferro"), box(13.5, 26, 7.25, 15, 29, 8.75, "ferro"),
        box(7, 26, 7.25, 9, 29, 8.75, "ferro"), box(3, 26.5, 7.5, 6.5, 27.5, 8.5, "aco"), box(9.5, 27.5, 7.5, 13, 28.5, 8.5, "aco"),
        box(5.5, 22, 5.5, 10.5, 24, 10.5, "latao"), box(7, 19, 7, 9, 22, 9, "aco"),
        box(0, 24.5, 5.25, 16, 25.5, 6, "cobre")])
    modelo("farm_carro_motor", [
        box(3, 30, 3, 13, 38, 13, "verde", faces={"north": "grade", "south": "grade"}, cheia=("north", "south")),
        box(2.5, 38, 2.5, 13.5, 39.5, 13.5, "latao"), box(6, 39.5, 6, 10, 42, 10, "luz"),
        box(13, 32, 5, 15, 36, 11, "cobre"), box(1, 32, 5, 3, 36, 11, "cobre")])

    modelo("mega_mesa", [box(1, 0, 1, 15, 4, 15, "ferro"), box(3, 4, 3, 13, 12, 13, "grafite"),
                         box(0, 12, 0, 16, 15, 16, "ferro"), box(1, 15, 1, 15, 16, 15, "aco", faces={"up": "grade"})])
    modelo("mega_press_ponte",
           [box(x, 0, -14, x + 8, 5, 30, "grafite") for x in (-12, 20)]
           + [box(x - 0.5, 5, -14, x + 8.5, 6.5, 30, "aco") for x in (-12, 20)]
           + [box(-12, 2, 3, 28, 8, 13, "ferro"), box(-12, 3, 2.5, 28, 6, 3, "listra"), box(-12, 3, 13, 28, 6, 13.5, "listra"),
              box(2, 8, 2, 14, 14, 14, "ferro"), box(3, 14, 3, 13, 15.5, 13, "latao")])
    modelo("mega_press_cabeca", [
        box(-2, 0, -2, 18, 3, 18, "aco"), box(0, 3, 0, 16, 7, 16, "ferro", faces={f: "listra" for f in ("north", "south", "east", "west")}),
        box(3, 7, 3, 13, 9, 13, "latao"), box(5, 9, 5, 11, 22, 11, "aco"), box(4, 14, 4, 12, 16, 12, "cobre")])
    # rolo dentado deitado ao longo de z, centrado no bloco
    rolo = [box(3, 3, -4, 13, 13, 20, "aco"), box(3, 3, -4.1, 13, 13, 20.1, "aco", rot=("z", 45, [8, 8, 8])),
            box(5.5, 5.5, -7, 10.5, 10.5, 23, "latao")]
    for z in (-2, 4, 10, 16):
        rolo += [box(7, 13, z, 9, 16, z + 2.5, "latao"), box(7, 0, z, 9, 3, z + 2.5, "latao"), box(0, 7, z, 3, 9, z + 2.5, "latao"), box(13, 7, z, 16, 9, z + 2.5, "latao")]
    modelo("mega_rolo", rolo)
    modelo("mega_cadinho", [
        box(-10, 0, -10, 26, 6, -6, "ferro"), box(-10, 0, 22, 26, 6, 26, "ferro"), box(-10, 0, -6, -6, 6, 22, "ferro"), box(22, 0, -6, 26, 6, 22, "ferro"),
        box(-10.5, 6, -10.5, 26.5, 7.5, -5.5, "latao"), box(-10.5, 6, 21.5, 26.5, 7.5, 26.5, "latao"),
        box(-10.5, 6, -5.5, -5.5, 7.5, 21.5, "latao"), box(21.5, 6, -5.5, 26.5, 7.5, 21.5, "latao")])
    modelo("mega_metal", [box(-6, 1, -6, 22, 4, 22, "quente")])

    # braco da Montadora: gira em torno do proprio centro (8, 8) e aponta para +x
    modelo("montadora_braco", [
        box(6, 16, 6, 10, 18, 10, "latao"), box(7, 18, 7, 9, 23, 9, "aco"), box(6.5, 22.5, 6.5, 9.5, 25, 9.5, "cobre"),
        box(9, 23, 7.25, 14, 24.5, 8.75, "aco"), box(13, 20, 7, 15, 23.5, 9, "ferro"),
        box(13, 18.5, 6.5, 14, 20, 7.5, "latao"), box(13, 18.5, 8.5, 14, 20, 9.5, "latao")])


def main():
    for nome, fn in TEXTURAS.items():
        fn().im.save(os.path.join(A, "textures", "block", nome + ".png"))
    blocos()
    pecas()
    print("ok")


if __name__ == "__main__":
    main()
