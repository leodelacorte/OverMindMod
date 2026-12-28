"""
Bancada de Engenharia 1x2 (ModTek, Forge 1.20.1) - BLOCO DE REFERENCIA DA ESTETICA DA ERA 1.

Gera textura, modelos (left/right/item), blockstate e previa usando o modulo comum tools/era1/era1.py.
Aqui fica so o que e desta bancada: as vistas desenhadas, a planta tecnica, as ferramentas e a geometria.

Uso: python tools/bancada/gerar_bancada.py      (requer Pillow e numpy, locais e gratis)
"""
import math
import os
import random
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403  (paleta, View, Model, azulejos, export...)

REF_IMG = os.path.join(ROOT, "referencias", "bancada_engenharia_ref.jpeg")
NAME = "engineering_workbench"


def paint_views():
    vs = make_views(2)
    front, back, top, endl, endr = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]

    def interior(v, a0, a1, b0, b1):
        """Vao da prateleira: sombra gradual (escuro sob o tampo, mais claro perto do chao)."""
        v.fill(a0, a1, b0, b1, F[1])
        v.grad(a0, a1, b0, b1, top=.68, bottom=1.02)

    def post(v, a0, a1, seed, b0=0, b1=13):
        v.bevel(a0, a1, b0, b1, F)
        v.grad(a0, a1, b0, b1, 1.05, .9)
        v.wear(a0, a1, b0, b1, F, seed, 2)
        mid = (a0 + a1) / 2
        for yy in (11.5, 7, 2.5):
            v.rivet(mid, yy, F)
        v.fill(a0, a1, 0, .5, F[0])

    def tabletop_band(v, a0, a1, seed):
        v.bevel(a0, a1, 13, 16, F)
        v.hline(a0, a1, 16, S[3])           # borda da chapa de aco do tampo
        v.hline(a0, a1, 16, S[2], 1)
        v.hline(a0, a1, 13, GRAFITE, -1)    # sombra embaixo do tampo
        v.wear(a0, a1, 13, 16, F, seed, 8)
        for x in np.arange(a0 + 5.5, a1 - 4, 3.5):
            v.rivet(float(x), 14.5, F, big=False)

    def panel(v, a0, a1, b0, b1, seed, R=M, rivets=True):
        v.bevel(a0, a1, b0, b1, R, inset=True)
        v.streaks(a0, a1, b0, b1, R, seed, .04)
        v.grad(a0, a1, b0, b1, 1.04, .92)
        if rivets:
            for (x, y) in ((a0 + 1, b1 - 1), (a1 - 1, b1 - 1), (a0 + 1, b0 + 1), (a1 - 1, b0 + 1)):
                v.rivet(x, y, R, big=False)

    # ---------------- FRENTE ----------------
    v = front
    interior(v, 18, 28, 1, 9)
    v.fill(4, 14, 2, 13, M[1])
    panel(v, 4, 14, 9, 13, 11)
    v.bevel(4, 14, 8, 9, F)
    v.bevel(5, 13, 3, 8, S)                       # gaveta: aro saliente
    v.bevel(5.5, 12.5, 3.5, 7.5, S, inset=True)   # painel interno rebaixado
    v.streaks(5.5, 12.5, 3.5, 7.5, S, 12, .06)
    v.grad(5, 13, 3, 8, 1.05, .9)
    v.wear(5, 13, 3, 8, S, 14, 4)
    for (x, y) in ((5.5, 7.5), (12.5, 7.5), (5.5, 3.5), (12.5, 3.5)):
        v.rivet(x, y, S, big=False)
    v.bevel(4, 14, 2, 3, F)
    panel(v, 18, 28, 9, 13, 13)
    v.bevel(18, 28, 8, 9, F)
    v.bevel(18, 28, 1, 3, F)
    for x in (20, 23, 26):
        v.rivet(x, 2, F, big=False)
    v.shade_rows(4, 14, 12.5, 13, .78)
    v.shade_rows(18, 28, 12.5, 13, .78)
    tabletop_band(v, 1, 31, 15)
    for i, (a0, a1) in enumerate(((1, 4), (14, 18), (28, 31))):
        post(v, a0, a1, 100 + i)

    # ---------------- FUNDO ----------------
    v = back
    interior(v, 18, 28, 1, 9)
    v.fill(2, 14, 2, 13, F[1])
    panel(v, 4, 14, 9, 13, 21)
    panel(v, 4, 14, 3, 8, 22)
    v.bevel(2, 14, 8, 9, F)
    v.bevel(2, 14, 2, 3, F)
    panel(v, 18, 28, 9, 13, 23)
    v.bevel(18, 28, 8, 9, F)
    v.bevel(18, 28, 1, 3, F)
    v.shade_rows(2, 14, 12.5, 13, .78)
    tabletop_band(v, 1, 31, 25)
    for i, (a0, a1) in enumerate(((1, 4), (14, 18), (28, 31))):
        post(v, a0, a1, 110 + i)

    # ---------------- TOPO (z cresce para o fundo; vista de quem esta na frente) ----------------
    v = top
    v.bevel(1, 31, 1, 15, F)                       # aro fino de 1 px
    v.wear(1, 31, 1, 15, F, 33, 6)
    # metade esquerda: chapa de aco + area de montagem (chapas mais escuras em cruz)
    v.bevel(1.5, 15.5, 1.5, 14.5, S)
    v.streaks(1.5, 15.5, 1.5, 14.5, S, 31, .04)
    v.bevel(3, 14, 3, 14, M, inset=True)
    v.streaks(3, 14, 3, 14, M, 34, .03)
    v.vline(8.5, 3, 14, M[0])
    v.vline(8.5, 3, 14, M[3], 1)
    v.hline(3, 14, 8.5, M[0])
    v.hline(3, 14, 8.5, M[3], 1)
    for (x, y) in ((3.5, 3.5), (13.5, 3.5), (3.5, 13.5), (13.5, 13.5)):
        v.rivet(x, y, M, big=False)
    # sombra projetada da engrenagem (1 texel para baixo/direita na tela)
    gm = [[ch != "." for ch in row] for row in GEAR_11]
    for r in range(11):
        for c in range(11):
            if not gm[r][c]:
                continue
            bx, bz = 3 + c, 3 + (10 - r)
            px0, py0 = bx * K, (16 - bz - 1) * K
            for dy in range(K):
                for dx in range(K):
                    qx, qy = px0 + dx + 1, py0 + dy + 1
                    cc, rr = qx // K - 3, (qy // K) - (16 - 3 - 11)
                    inside = 0 <= cc < 11 and 0 <= rr < 11 and gm[rr][cc]
                    if not inside and 3 * K <= qx < 14 * K and 2 * K <= qy < 13 * K:
                        v.put(qx, qy, mul(M[0], .8))
    for (x, y) in ((2, 2), (15, 2), (2, 14), (15, 14)):
        v.rivet(x, y, S)
    # divisor central: tira grafite fina com junta no meio
    v.bevel(15.5, 16.5, 1, 15, F)
    v.vline(16, 1.5, 14.5, GRAFITE)
    # metade direita: chapa lisa + bandeja rebaixada
    v.bevel(16.5, 30.5, 1.5, 14.5, S)
    v.streaks(16.5, 30.5, 1.5, 14.5, S, 32, .04)
    v.rivet(17.5, 13.5, S)
    v.rivet(17.5, 2.5, S)
    v.fill(26, 30, 3, 13, mul(CORPO, .78))       # fundo da bandeja
    v.grad(26, 30, 3, 13, .82, 1.0)
    v.vline(26, 3, 13, GRAFITE)
    v.hline(26, 30, 13, GRAFITE)
    v.hline(26, 30, 9, GRAFITE)
    v.bevel(26, 30, 8, 9, F)                     # divisoria
    v.bevel(25.5, 26, 2.5, 13.5, F)              # labios da bandeja
    v.bevel(30, 30.5, 2.5, 13.5, F)
    v.hline(25.5, 30.5, 13.5, F[3])
    v.hline(25.5, 30.5, 3, F[1])

    # ---------------- LATERAL ESQUERDA (ventilacao) ----------------
    v = endl
    v.fill(4, 12, 2, 13, F[1])
    panel(v, 4, 12, 2, 13, 41, rivets=False)
    v.bevel(5, 11, 7.5, 12, M, inset=True)
    for k in range(4):
        y = 11.5 - k
        v.hline(5.5, 10.5, y, GRAFITE)
        v.hline(5.5, 10.5, y, M[4], 1)
    for (x, y) in ((5, 3.5), (11, 3.5), (5, 6), (11, 6)):
        v.rivet(x, y, M, big=False)
    v.shade_rows(4, 12, 12.5, 13, .78)
    tabletop_band(v, 1, 15, 45)
    for i, (z0, z1) in enumerate(((1, 4), (12, 15))):
        post(v, z0, z1, 120 + i)

    # ---------------- LATERAL DIREITA (prateleira aberta) ----------------
    v = endr
    interior(v, 2, 14, 1, 9)
    panel(v, 2, 14, 9, 13, 51)
    v.bevel(4, 12, 8, 9, F)
    v.bevel(4, 12, 1, 3, F)
    v.shade_rows(2, 14, 12.5, 13, .78)
    tabletop_band(v, 1, 15, 55)
    for i, (z0, z1) in enumerate(((1, 4), (12, 15))):
        post(v, z0, z1, 130 + i)

    # o jogo escurece as faces laterais (0.6) mais que frente/fundo (0.8): compensa um pouco
    endl.brighten(1.12)
    endr.brighten(1.12)
    return {vv.name: vv for vv in (front, back, top, endl, endr)}


TOOLS = {
    "chave_fenda": ["YB", "BB", "Bb", "bb", "L.", "S.", "D."],
    "paquimetro": ["LLL", "LS.", "LS.", "YBb", "LS.", "LS.", "LS.", "LLD"],
    "chave_boca": ["L.L", "LSL", ".S.", ".S.", ".S.", ".S.", ".S.", "LSD", "S.D"],
    "martelo": ["LSD", "LSD", ".b.", ".B.", ".B.", ".B.", ".b.", ".B.", ".g."],
}


def blueprint_tex():
    """Planta tecnica 12x18 texels (6x9 unidades). Linha 0 = fundo (sob o rolo)."""
    W, H = 6 * K, 9 * K
    rnd = random.Random(7)
    img = Image.new("RGBA", (W, H), P[2] + (255,))
    p = img.load()

    def put(x, y, c):
        if 0 <= x < W and 0 <= y < H:
            p[x, y] = tuple(c) + (255,)

    for y in range(H):  # papel com variacao suave (manchas maiores, nao chuvisco)
        for x in range(W):
            t = .5 + .5 * math.sin(x * .9 + y * .45) * math.cos(y * .6)
            put(x, y, mix(P[2], P[3], t * .6) if rnd.random() > .08 else P[1])
    ink, faint = INK, mix(INK, P[2], .5)
    for x in range(1, W - 1):                       # margem
        put(x, 1, faint)
        put(x, H - 2, faint)
    for y in range(1, H - 1):
        put(1, y, faint)
        put(W - 2, y, faint)
    # peca: retangulo com furo redondo e linhas de centro tracejadas
    for x in range(3, 9):
        put(x, 3, ink)
        put(x, 9, ink)
    for y in range(3, 10):
        put(3, y, ink)
        put(8, y, ink)
    for (x, y) in ((5, 5), (6, 5), (4, 6), (7, 6), (4, 7), (7, 7), (5, 8), (6, 8)):
        put(x, y, ink)
    # cota com setas
    for x in range(3, 9):
        put(x, 11, faint)
    put(3, 10, faint)
    put(8, 10, faint)
    # carimbo / linhas de texto
    for y, (x0, x1) in ((13, (3, 10)), (15, (3, 8))):
        for x in range(x0, x1):
            put(x, y, faint)
    # orelha dobrada (canto da frente/direita) + cantos gastos
    put(W - 1, H - 1, P[0])
    put(W - 2, H - 1, P[0])
    put(W - 1, H - 2, P[0])
    put(W - 2, H - 2, P[4])
    put(0, 0, P[1])
    put(W - 1, 0, P[1])
    put(0, H - 1, P[1])
    return img


def blueprint_tex():
    """Planta tecnica 12x18 texels (6x9 unidades). Linha 0 = fundo (sob o rolo)."""
    W, H = 6 * K, 9 * K
    rnd = random.Random(7)
    img = Image.new("RGBA", (W, H), P[2] + (255,))
    p = img.load()

    def put(x, y, c):
        if 0 <= x < W and 0 <= y < H:
            p[x, y] = tuple(c) + (255,)

    for y in range(H):  # papel com variacao suave (manchas maiores, nao chuvisco)
        for x in range(W):
            t = .5 + .5 * math.sin(x * .9 + y * .45) * math.cos(y * .6)
            put(x, y, mix(P[2], P[3], t * .6) if rnd.random() > .08 else P[1])
    ink, faint = INK, mix(INK, P[2], .5)
    for x in range(1, W - 1):                       # margem
        put(x, 1, faint)
        put(x, H - 2, faint)
    for y in range(1, H - 1):
        put(1, y, faint)
        put(W - 2, y, faint)
    # peca: retangulo com furo redondo e linhas de centro tracejadas
    for x in range(3, 9):
        put(x, 3, ink)
        put(x, 9, ink)
    for y in range(3, 10):
        put(3, y, ink)
        put(8, y, ink)
    for (x, y) in ((5, 5), (6, 5), (4, 6), (7, 6), (4, 7), (7, 7), (5, 8), (6, 8)):
        put(x, y, ink)
    # cota com setas
    for x in range(3, 9):
        put(x, 11, faint)
    put(3, 10, faint)
    put(8, 10, faint)
    # carimbo / linhas de texto
    for y, (x0, x1) in ((13, (3, 10)), (15, (3, 8))):
        for x in range(x0, x1):
            put(x, y, faint)
    # orelha dobrada (canto da frente/direita) + cantos gastos
    put(W - 1, H - 1, P[0])
    put(W - 2, H - 1, P[0])
    put(W - 1, H - 2, P[0])
    put(W - 2, H - 2, P[4])
    put(0, 0, P[1])
    put(W - 1, 0, P[1])
    put(0, H - 1, P[1])
    return img


def build():
    b = Model(2)
    # ---------------- corpo (so o contorno externo usa as vistas) ----------------
    for (x0, x1) in ((1, 4), (14, 18), (28, 31)):
        for (z0, z1) in ((1, 4), (12, 15)):
            out = {"north" if z0 == 1 else "south"}
            if x0 == 1:
                out.add("east")
            if x1 == 31:
                out.add("west")
            b.body("perna", (x0, x1), (0, 13), (z0, z1), out=out, skip=("up",))
    b.body("tampo", (1, 31), (13, 15), (1, 15), out=("north", "south", "east", "west"), skip=("up",))
    # camada de cima com rebaixo da bandeja (bx 26..30, z 3..13; divisoria em z 8..9)
    b.body("tampo_sup", (1, 26), (15, 16), (1, 15), out=("north", "south", "east", "up"), skip=("down",))
    b.body("tampo_sup", (26, 31), (15, 16), (1, 3), out=("north", "west", "up"), skip=("down", "east"))
    b.body("tampo_sup", (26, 31), (15, 16), (13, 15), out=("south", "west", "up"), skip=("down", "east"))
    b.body("tampo_sup", (30, 31), (15, 16), (3, 13), out=("west", "up"), skip=("down", "north", "south"))
    b.body("fundo_bandeja", (26, 30), (14.5, 15), (3, 13), out=("up",), skip=("down", "north", "south", "east", "west"))
    b.body("divisoria", (26, 30), (15, 16), (8, 9), out=("up",), skip=("down", "east", "west"))
    # gabinete esquerdo + gaveta + travessas
    b.body("gabinete", (2, 14), (2, 13), (2, 14), mat="M", out=("north", "south", "east"), skip=("up",))
    b.body("gaveta", (5, 13), (3, 8), (1, 2), mat="S", out=("north",))
    b.body("travessa", (4, 14), (8, 9), (1, 2), out=("north",))
    b.body("trilho", (4, 14), (2, 3), (1, 2), out=("north",))
    # metade direita: faixa superior, travessas, prateleira
    b.body("faixa_sup", (18, 30), (9, 13), (2, 14), mat="M", out=("north", "south", "west"), skip=("up",))
    b.body("travessa", (18, 28), (8, 9), (1, 2), out=("north",))
    b.body("travessa", (18, 28), (8, 9), (14, 15), out=("south",))
    b.body("trilho", (18, 28), (1, 3), (1, 2), out=("north",))
    b.body("trilho", (18, 28), (1, 3), (14, 15), out=("south",))
    b.body("trilho_lado", (29, 30), (1, 3), (4, 12), out=("west",))
    b.body("travessa_lado", (29, 30), (8, 9), (4, 12), out=("west",))
    b.body("prateleira", (18, 29), (2, 3), (2, 14), mat="S", out=(), tiles={"up": ("S", "shelf")})

    # ---------------- acessorios (tudo na grade de meio pixel) ----------------
    for (x0, x1) in ((0, 4), (28, 32)):
        for (z0, z1) in ((0, 4), (12, 16)):
            ox0, ox1 = (0.5, 4) if x0 == 0 else (28, 31.5)
            oz0, oz1 = (0.5, 4) if z0 == 0 else (12, 15.5)
            b.part("cantoneira_topo", "B", (ox0, ox1), (16, 16.5), (oz0, oz1), style="rivet")
            fz = (0.5, 1) if z0 == 0 else (15, 15.5)
            b.part("cantoneira_aba", "B", (ox0, ox1), (12.5, 16), fz, style="rivet", skip=("up",))
            fx = (0.5, 1) if x0 == 0 else (31, 31.5)
            b.part("cantoneira_aba", "B", fx, (12.5, 16), (oz0, oz1), style="rivet", skip=("up",))
    for a in (5, 10, 18, 23):
        b.part("u_corpo", "B", (a, a + 4), (15.5, 17), (13.5, 16), styles={"south": "hole"})
        b.part("u_dente", "B", (a, a + 1), (17, 18), (13.5, 16), skip=("down",))
        b.part("u_dente", "B", (a + 3, a + 4), (17, 18), (13.5, 16), skip=("down",))
    b.part("moldura", "B", (2, 15), (16, 16.5), (2, 3), skip=("down",))
    b.part("moldura", "B", (2, 15), (16, 16.5), (14, 15), skip=("down",))
    b.part("moldura", "B", (2, 3), (16, 16.5), (3, 14), skip=("down",))
    b.part("moldura", "B", (14, 15), (16, 16.5), (3, 14), skip=("down",))
    b.sprite_flat("engrenagem", gear_from_mask(GEAR_11, S, B), 3, 3, 16, 1, S)
    # morsa frontal saliente
    b.part("morsa_base", "F", (6.5, 10.5), (16, 16.5), (1, 4), skip=("down",))
    b.part("morsa_mordente", "S", (6.5, 10.5), (13.5, 18), (0, 1.5))
    b.part("morsa_mordente", "S", (6.5, 10.5), (16.5, 18), (3, 4), skip=("down",))
    b.part("morsa_pastilha", "B", (6.5, 10.5), (17, 18), (1.5, 2), styles={"up": "knurl", "south": "knurl"})
    b.part("morsa_pastilha", "B", (6.5, 10.5), (17, 18), (2.5, 3), styles={"up": "knurl", "north": "knurl"})
    b.part("morsa_fuso", "S", (8, 9), (9.5, 13.5), (0.5, 1.5), skip=("up",), style="pipe")
    b.part("morsa_manopla", "S", (7.5, 9.5), (8.5, 9.5), (0, 1.5))
    b.part("morsa_alavanca", "S", (6.5, 10.5), (14.5, 15), (-0.5, 0), style="pipe")
    # puxador da gaveta (U vazado)
    b.part("puxador", "B", (7, 11), (5, 6), (0, 0.5), style="pipe")
    b.part("puxador", "B", (7, 8), (5, 6), (0.5, 1), skip=("up", "down"))
    b.part("puxador", "B", (10, 11), (5, 6), (0.5, 1), skip=("up", "down"))
    # lampada ambar esquerda (emissiva) com tampas de latao
    b.part("lampada", "A", (11, 12), (10, 12), (1, 2), emissive=True, style="glow")
    b.part("lampada_tampa", "B", (10.5, 12.5), (12, 12.5), (0.5, 2))
    b.part("lampada_tampa", "B", (10.5, 12.5), (9.5, 10), (0.5, 2))
    # metade direita: tubo de latao destacado da parede, placa com fendas, lampada
    b.part("tubo", "B", (19, 24), (11, 12), (0.5, 1.5), style="pipe")
    b.part("tubo_cotovelo", "B", (19, 20), (9, 11), (0.5, 1.5), skip=("up",), style="pipe")
    b.part("tubo_suporte", "F", (21, 22), (11, 12), (1.5, 2))
    b.part("placa_fendas", "B", (24, 26), (9.5, 12.5), (1, 2), styles={"north": "slots"})
    b.part("lampada", "A", (26.5, 27.5), (10, 12), (1, 2), emissive=True, style="glow")
    b.part("lampada_tampa", "B", (26, 28), (12, 12.5), (0.5, 2))
    b.part("lampada_tampa", "B", (26, 28), (9.5, 10), (0.5, 2))
    # tubo lateral ambar (emissivo) afastado da parede, com abracadeiras
    b.part("tubo_lateral", "A", (30.5, 31.5), (10.5, 11.5), (5, 11), emissive=True, style="glow")
    b.part("abracadeira", "B", (30, 32), (10, 12), (5.5, 6.5))
    b.part("abracadeira", "B", (30, 32), (10, 12), (9.5, 10.5))
    # planta tecnica + rolo octogonal
    b.raw("planta", (19, 16, 3), (25, 16.5, 12),
          {"up": ("img", "bp", (6 * K, 9 * K, 0, 0)),  # topo: gira 180 (linha 0 da folha fica no fundo)
           "north": ("tile", "P", "plain"), "south": ("tile", "P", "plain"),
           "east": ("tile", "P", "plain"), "west": ("tile", "P", "plain"), "down": None})
    b.part("rolo", "P", (18.5, 25.5), (16, 18), (11, 13), styles={"east": "ring", "west": "ring"}, style="pipe")
    b.part("rolo", "P", (19, 25), (16, 18), (11, 13), rot=("x", 45, (22, 17, 12)), style="pipe")
    # ferramentas em voxels de meio pixel dentro da bandeja (fundo da bandeja em y 15)
    b.sprite_flat("chave_fenda", sprite_from(TOOLS["chave_fenda"], CM), 26.5, 9.5, 15, 0.5, S, res=2)
    b.sprite_flat("paquimetro", sprite_from(TOOLS["paquimetro"], CM), 28, 9, 15, 0.5, S, res=2)
    b.sprite_flat("chave_boca", sprite_from(TOOLS["chave_boca"], CM), 26.5, 3.5, 15, 0.5, S, res=2)
    b.sprite_flat("martelo", sprite_from(TOOLS["martelo"], CM), 28, 3.5, 15, 0.5, S, res=2)
    # pecas soltas na prateleira (y 3 = tampo da prateleira)
    b.sprite_stand("eng_aco", gear_from_mask(GEAR_5, S, B), 19, 3, 4, 1, S)
    b.sprite_stand("eng_latao", gear_from_mask(GEAR_5, B, B), 22, 3, 8, 1, B)
    b.sprite_stand("eng_mini", gear_from_mask(GEAR_3, B, B), 25, 3, 5, 1, B)
    b.part("chapa", "S", (24, 27.5), (3, 3.5), (10, 13))
    b.part("chapa", "F", (24.5, 27), (3.5, 4), (10.5, 12.5), styles={"up": "rivet"})
    b.part("prensa", "F", (19, 21), (3, 6), (10, 13))
    b.part("prensa_topo", "B", (18.5, 21.5), (6, 6.5), (10, 13))
    b.part("prensa_eixo", "S", (19.5, 20.5), (6.5, 7.5), (11, 12), style="pipe")
    return b


def main():
    familia("mecanica")
    export(NAME, build(), paint_views(), HERE, REF_IMG, extra={"bp": blueprint_tex()})


if __name__ == "__main__":
    main()
