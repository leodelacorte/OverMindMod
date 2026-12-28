"""
Bancada Neural: 4 blocos de largura (bx -16..48), casa mestra em bx 0..16. Peca parada = "fixo"; o resto e desenhado pelo
BenchRenderer. Tudo em pixels da bancada: x para a direita de quem olha, y para cima, z para o fundo (no jogo x = 16 - bx).
Pontos usados no jogo (iguais em BenchSpots.java): lamina (3, 15, 6), nucleo (16, 23, 6), tanque -13..-3, alavancas 41.3/43.5/45.7.
Uso: python tools/bancada_neural/gerar_bancada_neural.py
"""
import json, math, os, sys
AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "beleza"))
import gerar_fase1 as g  # noqa: E402
from gerar_fase1 import *  # noqa: E402,F401,F403
import conceito as c  # noqa: E402  (as cores aprovadas moram la)

pecas3d.HERE = AQUI
c.familia("dados")
CORES = {k: RAMP[k] for k in "KIgroevqjwQ"}
NOME, D, CX, CY, CZ, R = "neural_bench", 8, 8, 23, 6, 7.0
ANEIS = [(-R * .92, R * .38), (-R * .55, R * .84), (R * .55, R * .84), (R * .92, R * .38)]


def placas(lados, faixas=(0, 1, 2)):
    """Placas da carcaca do nucleo: lados 0..7 (0 = direita, 2 = fundo, 4 = esquerda, 6 = frente)."""
    m = PM()
    for i in lados:
        a0, a1 = (i - .5) * math.pi / 4 + .05, (i + .5) * math.pi / 4 - .05
        am = (a0 + a1) / 2
        for k in faixas:
            (y0, r0), (y1, r1) = ANEIS[k], ANEIS[k + 1]
            for e, s in ((0, 1), (-.55, -1)):
                p = [(CX + (q + e) * math.cos(a), CY + y, CZ + (q + e) * math.sin(a)) for a, y, q in ((a0, y1, r1), (a0, y0, r0), (a1, y0, r0), (a1, y1, r1))]
                m.add_out(p, [(0, 0), (0, 1), (1, 1), (1, 0)], tile("F" if k == 1 else "M", 5, 6, "rivet" if s > 0 else None) if s > 0 else tile("K", 5, 6), False,
                          (s * math.cos(am), 0, s * math.sin(am)))
    return m


def aro(y):
    return PM().turn([(R * .92, y - .4), (R * .92, y + .4), (R * .8, y + .4), (R * .8, y - .4), (R * .92, y - .4)], "Q", CX, CZ, 8)


def fixo():
    m = PM()
    for x in (-23, 35):
        m.tbox((x, 0, 1), (x + 4, 12, 15), "F", "rivet").tbox((x - .5, 0, .5), (x + 4.5, 1.6, 15.5), "Q")
    m.tbox((-19, 1, 9), (35, 11, 14.5), "M").tbox((-19, 3, 8.6), (35, 3.6, 9), "I", glow=True)
    for x in (-17, -3, 11, 25):
        m.tbox((x, 4.6, 7.8), (x + 8, 10.6, 9.2), "F", "rivet").tbox((x + 2.6, 7.4, 7.2), (x + 5.4, 8.2, 7.8), "Q")
    m.tbox((-24, 12, -1), (40, 14, 17), "S").tbox((-24.4, 12.4, -1.5), (40.4, 13.4, -1), "Q").tbox((-23, 14, 0), (39, 14.12, 13), "j")
    m.tbox((-24, 14, 14), (40, 31, 16), "F", "rivet").tbox((-24.4, 31, 13.6), (40.4, 32.2, 16.4), "Q")
    m.tbox((-1, 17.6, 13), (17, 29.6, 14), "K").tbox((-1.4, 17.2, 13.2), (17.4, 17.6, 14), "S").tbox((-1.4, 29.6, 13.2), (17.4, 30, 14), "S")
    for x in (-22, 37):
        m.tbox((x, 14, 10.5), (x + 2, 36, 13), "M").tbox((x - .4, 34.6, 10), (x + 2.4, 36.6, 13.5), "Q")
    m.cyl((-21, 35.6, 11.5), (38, 35.6, 11.5), .7, "S", 8).cyl((-21, 33.4, 11.5), (38, 33.4, 11.5), .35, "Q", 8)
    m.turn([(4.4, 14.1), (4.4, 14.8), (3.8, 15), (0, 15)], "M", -5, 6, 8).turn([(4.6, 14.1), (4.6, 14.4), (4.2, 14.4)], "Q", -5, 6, 8)
    x0, x1, z0, z1 = -21, -11, 2.4, 10.6                                          # tanque
    m.tbox((x0, 14, z0), (x1, 15, z1), "Q")
    for x in (x0, x1 - .7):
        for z in (z0, z1 - .7):
            m.tbox((x, 15, z), (x + .7, 20.6, z + .7), "Q")
    m.tbox((x0, 20.6, z0), (x1, 21.2, z0 + .5), "Q").tbox((x0, 20.6, z1 - .5), (x1, 21.2, z1), "Q").tbox((x0, 20.6, z0 + .5), (x0 + .5, 21.2, z1 - .5), "Q").tbox((x1 - .5, 20.6, z0 + .5), (x1, 21.2, z1 - .5), "Q")
    m.turn([(6.6, 14.1), (6.6, 15), (5.8, 15.3), (0, 15.3)], "M", 8, 6, 8).turn([(6.8, 14.1), (6.8, 14.6), (6.4, 14.6)], "Q", 8, 6, 8)
    m.tbox((20.5, 14, 7), (25.5, 18.4, 12), "F", "rivet").tbox((21.2, 16, 6.8), (23.6, 17.6, 7), "o", glow=True).cyl((24.6, 16.6, 7), (24.6, 16.6, 6.4), .5, "Q", 8)
    m.turnz([(1.9, 2.6), (1.9, 3.1), (.9, 3.1), (.9, 4.9), (1.9, 4.9), (1.9, 5.4), (0, 5.4)], "S", 22.6, 16.2, 8)
    m.turn([(1.9, 14), (1.9, 15), (1.7, 15)], "Q", 29.4, 10).turn([(1.8, 21), (1.8, 22), (.6, 23), (0, 23)], "S", 29.4, 10, 8)
    m.hose([(29.4, 23, 10), (28, 25, 10.6), (22, 25.4, 12), (18, 22, 12), (15.6, 18, 9), (13.4, 16, 7)], .35, "K", 6)
    m.tbox((32, 14, 2), (39, 17, 12), "F", "rivet").tbox((31.6, 14, 1.6), (39.4, 14.8, 12.4), "Q")
    for i in range(3):
        x = 33.3 + i * 2.2
        m.tbox((x - .4, 17, 3.4), (x + .4, 17.05, 10.6), "K").tbox((x - .4, 15.3, 1.9), (x + .4, 16.1, 2), "K")
    m.turnz([(0, 12.8), (2.4, 12.8), (2.8, 13.2), (2.8, 14)], "S", 35.5, 24, 12).turnz([(0, 12.75), (2.1, 12.75)], "K", 35.5, 24, 12)
    for x, k in ((20.5, "r"), (22.8, "I"), (25.1, "o")):
        m.cyl((x, 29, 13.4), (x, 26.4, 13.4), .45, "K", 6).cyl((x, 26.4, 13.4), (x, 25.6, 13.4), .25, k, 6, glow=True)
    m.tbox((3, 32.6, 9.6), (13, 33.4, 12.4), "M")
    m.tbox((-3, 3, 15.6), (3, 9, 16.4), "Q", "rivet").tbox((-1.8, 4.2, 16.2), (1.8, 7.8, 16.6), "K")          # tomada de FE, no fundo da casa mestra
    return m


def ferramenta(corpo):
    """Ponta em (8, 0, 8); o cabo sobe em y."""
    m = PM()
    c0 = lambda a, b, r, k, gl=False: m.cyl((8, a, 8), (8, b, 8), r, k, 8, glow=gl)
    if corpo in ("laser", "caneta", "ferro"):
        k = {"laser": "r", "caneta": "I", "ferro": "o"}[corpo]
        c0(0, 1, .14, k, True), c0(1, 2, .36, "Q"), c0(2, 5.4, .62, "K"), c0(2.4, 2.7, .7, k, True)
        if corpo == "ferro": c0(1.7, 2, .9, "S")
    elif corpo == "pinca":
        for s in (-1, 1):
            m.cyl((8 + s * .55, 0, 8), (8 + s * .3, 5.2, 8), .17, "S", 6)
        c0(4.6, 5.4, .5, "Q")
    elif corpo == "garrafa":
        c0(0, 1.4, .4, "Q"), c0(1.4, 4.8, 1.25, "I", True), c0(1.2, 1.7, 1.35, "S"), c0(4.6, 5, 1.35, "S")
    elif corpo == "plugue":
        c0(0, .5, .26, "S"), c0(.5, 1.7, .55, "Z"), c0(1.7, 2, .36, "K")
    return m


def main():
    RAMP.update(CORES)
    obj3d.FACE_RETA[0] = True
    vs = g.vistas1(41, 0, 3)
    b = Model(1)
    b.part("travessa", "M", (2, 14), (1, 2.5), (9.5, 13.5))
    ms = {"fixo": (fixo().shifted(D), None)}
    # carro do laser (anda em x) e bico (anda em x e z), com a mira em (3, *, 6)
    ms["carro"] = (PM().tbox((-7.4, 32.4, 8.6), (-2.6, 36.8, 13), "F", "rivet").tbox((-6.2, 31, -1), (-3.8, 32.4, 9), "S").shifted(D), None)
    ms["bico"] = (PM().tbox((-6.8, 30.4, 4), (-3.2, 33.6, 8), "M").cyl((-5, 30.4, 6), (-5, 26, 6), 1.2, "S", 8).turn([(1.7, 27.5), (1.7, 26), (.7, 24.4), (0, 24.4)], "Q", -5, 6, 8)
                  .cyl((-5, 24.4, 6), (-5, 24, 6), .5, "r", 8, glow=True).shifted(D), None)
    n = PM().turn([(3.4, 15.3), (3.4, 16.4), (2.6, 16.4)], "Q", CX, CZ, 8).cyl((CX, 16.2, CZ), (CX, 20.4, CZ), 1.1, "S", 8)
    n.turn([(R * .42, 16.2), (R * .42, 17.2), (0, 17.2)], "Q", CX, CZ, 8)
    ms["nucleo_base"] = (n.merged(aro(CY - R * .55)).shifted(D), None)
    ms["nucleo_topo"] = (aro(CY + R * .55).merged(PM().turn([(0, CY + R * .84), (R * .42, CY + R * .84), (R * .42, CY + R * .95), (0, CY + R * .95)], "Q", CX, CZ, 8)).shifted(D), None)
    ms["nucleo_dir"], ms["nucleo_esq"], ms["nucleo_fundo"], ms["nucleo_frente"] = [(placas(q).shifted(D), None, i) for q, i in (((0, 1), True), ((3, 4), True), ((2,), True), ((5, 6, 7), False))]
    p = PM().tbox((5.6, 0, 3.6), (10.4, .5, 8.4), "j").tbox((6.4, .5, 4.4), (9.6, 1.2, 7.6), "S").tbox((7.1, 1.2, 5.1), (8.9, 1.35, 6.9), "I", glow=True).tbox((6.1, .15, 3.5), (9.9, .35, 3.6), "I", glow=True)
    for dx in (-2, 2):
        p.tbox((8 + dx - .25, .5, 3.8), (8 + dx + .25, .8, 8.2), "Q")
    ms["cerebro"] = (p.shifted(D), None, False)                                    # andar do cerebro, com a base em y 0
    o = PM().turnz([(0, .3), (3.5, .3), (3.9, 1.1), (0, 1.1)], "K", CX, CY, 16)
    ms["olho_fundo"] = (o.shifted(D), None, False)                                 # z 0 = frente do olho
    ms["olho_iris"] = (PM().turnz([(1.35, .1), (2.4, .1)], "e", CX, CY, 16, glow=True).turnz([(1.35, .1), (1.1, .25), (0, .25)], "K", CX, CY, 16).tbox((CX - .26, CY - 1, .02), (CX + .26, CY + 1, .2), "o", glow=True).shifted(D), None, False)
    ms["olho_aro"] = (PM().turnz([(3.05, .15), (3.3, .15)], "e", CX, CY, 16, glow=True).shifted(D), None, False)
    ms["palpebra"] = (PM().tbox((CX - 3.8, 0, -.5), (CX + 3.8, 3.8, .3), "F", "rivet").tbox((CX - 3.8, 0, -.7), (CX + 3.8, .5, -.4), "Q").shifted(D), None, False)
    ms["alavanca"] = (PM().cyl((8, 0, 8), (8, 4, 8), .3, "S", 6).cyl((7.35, 4, 8), (8.65, 4, 8), .7, "Z", 8), None, False)
    ms["lamina"] = (PM().turn([(3.2, 0), (3.2, .35), (0, .35)], "w", 8, 8, 8), None, False)          # base em (8, 0, 8)
    ms["bolacha"] = (PM().turn([(4, 0), (4, .33), (0, .33)], "w", 8, 8, 8), None, False)              # antes do corte
    s = PM().tbox((4, 0, 4), (12, .5, 12), "K")
    for x in (3.4, 12):
        for z in (5.6, 8, 10.4):
            s.tbox((x, 0, z - .45), (x + .6, .7, z + .45), "Q")
    ms["soquete"] = (s, None, False)
    ms["ponto"] = (PM().tbox((7.5, 0, 7.5), (8.5, 1, 8.5), "Z"), None, False)      # cubo branco: tracos, faiscas, ponteiro
    ms["lampada"] = (PM().tbox((3.4, 32.3, 10), (12.6, 32.6, 12), "Z").shifted(D), None, False)
    for f in ("laser", "caneta", "ferro", "pinca", "garrafa", "plugue"):
        ms[f] = (ferramenta(f), None, False)
    from PIL import Image as I
    IMGS["b_vidro"], IMGS["b_acido"], IMGS["b_frio"] = I.new("RGBA", (4, 4), (170, 226, 236, 46)), I.new("RGBA", (4, 4), (104, 214, 56, 168)), I.new("RGBA", (4, 4), (70, 196, 236, 190))
    def caixa(a, q, im, gl=False):
        m = PM(); (x0, y0, z0), (x1, y1, z1) = a, q; uv = [(0, 0), (0, 1), (1, 1), (1, 0)]
        for pts, n in (([(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)], (0, 1, 0)), ([(x1, y1, z0), (x1, y0, z0), (x0, y0, z0), (x0, y1, z0)], (0, 0, -1)), ([(x0, y1, z1), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1)], (0, 0, 1)),
                       ([(x0, y1, z0), (x0, y0, z0), (x0, y0, z1), (x0, y1, z1)], (-1, 0, 0)), ([(x1, y1, z1), (x1, y0, z1), (x1, y0, z0), (x1, y1, z0)], (1, 0, 0))): m.add_out(pts, uv, im, gl, n)
        return m
    T = "minecraft:translucent"
    ms["vidro"] = (caixa((-20.8, 15, 2.6), (-11.2, 20.6, 10.4), "b_vidro").shifted(D), None, True, T)
    ms["acido"] = (caixa((-20.4, 15, 3), (-11.6, 16, 10), "b_acido").shifted(D), None, False, T)                   # 1 px de altura: o jogo estica
    ms["frio"] = (PM(), None, False, T)
    ms["frio"][0].lathe(CX, CZ, [(5.2, 0), (5.2, 1), (0, 1)], "b_frio", segs=8)
    ms["frio"] = (ms["frio"][0].shifted(D), None, False, T)
    fr = PM(); fr.lathe(29.4, 10, [(1.6, 15), (1.6, 21)], "b_frio", segs=8)
    ms["reserva"] = (fr.shifted(D), None, True, T)
    fechar(NOME, b, vs, ms, H4)
    so_mestra(NOME, {"x": "1", "y": "0"})
    grande(NOME, .38, [.5, .08, .31])
    print(sorted(ms))


if __name__ == "__main__":
    main()
