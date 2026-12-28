"""
Forno de Inducao Eletromagnetica (multibloco 1x2, ModTek Era 1, Forge 1.20.1).

Referencia: referencias/forno_inducao_ref.jpeg. Estetica da Era 1 via tools/era1/era1.py.

LEFT  (bx 0..16): base trapezoidal, 4 colunas com cantoneiras de latao e X nas laterais, cadinho cilindrico
                  exposto envolvido por 3 bobinas grossas de cobre com isoladores ceramicos.
RIGHT (bx 16..32): gabinete de controle com o termometro analogico frontal (0 a 2000 C), lampada de status,
                  molde de lingote em cima e a canaleta de latao que leva o metal do cadinho ate o molde.
A base trapezoidal e continua sob os dois blocos.

Estados de calor (propriedade heat do blockstate, sem renderizador para isso):
  heat=0  frio       : interior cinza escuro, metal solidificado          (modelo principal, grupo "@off")
  heat=1  ~500 C     : vermelho fosco profundo                            (<bloco>_h1)
  heat=2  ~950 C     : vermelho-laranja brilhante, metal escorrendo       (<bloco>_h2)
  heat=3  ~1400 C+   : ambar quase branco                                 (<bloco>_h3)
Peca animada: induction_furnace_right_agulha (ponteiro do termometro, girado pelo InductionFurnaceRenderer).

Uso: python tools/forno/gerar_forno.py
"""
import math
import os
import random
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403

REF_IMG = os.path.join(ROOT, "referencias", "forno_inducao_ref.jpeg")
NAME = "induction_furnace"
CX, CZ = 8, 8          # centro do cadinho
R_RIM, R_MOLTEN = 4, 3  # aro do cadinho e superficie do metal
GAUGE_X, GAUGE_Y = 24, 10.5   # centro do termometro (bx, y); o Java usa o mesmo ponto
GAUGE_R = 3                   # raio do mostrador (6 x 6 unidades = 12 x 12 texels)

# Rampas de incandescencia (sombra funda .. brilho), do vermelho fosco ao ambar quase branco.
RAMP["H1"] = [(58, 14, 10), (92, 22, 14), (128, 32, 20), (162, 50, 30), (192, 72, 42)]
RAMP["H2"] = [(138, 36, 12), (188, 60, 16), (232, 92, 24), (255, 134, 48), (255, 174, 96)]
RAMP["H3"] = [mul(AMBAR, .84), AMBAR, mix(AMBAR, WH, .38), mix(AMBAR, WH, .62), mix(AMBAR, WH, .86)]
HEATS = (("h1", "H1"), ("h2", "H2"), ("h3", "H3"))


# ============================================================================================
# Vistas desenhadas (bx 0..32 de quem olha de frente; a vista de tras ja e espelhada pelo era1)
# ============================================================================================
def column(v, a0, a1, seed):
    v.bevel(a0, a1, 7, 15.5, F)
    v.grad(a0, a1, 7, 15.5, 1.05, .9)
    v.wear(a0, a1, 7, 15.5, F, seed, 2)
    v.rivet((a0 + a1) / 2, 11, F, big=False)


def base_band(v, o0, o1, u0, u1):
    """Base trapezoidal: faixa larga embaixo (y 1..4.5), faixa recuada (4.5..6.5) e chapa de cima (6.5..7)."""
    v.bevel(o0, o1, 1, 4.5, M)
    v.hline(o0, o1, 4.5, F[4])
    v.hline(o0, o1, 1, GRAFITE, -1)
    v.bevel(u0, u1, 4.5, 6.5, F)
    v.grad(u0, u1, 4.5, 6.5, 1.08, .88)
    v.bevel(u0 + .5, u1 - .5, 6.5, 7, M)
    v.hline(u0 + .5, u1 - .5, 7, M[4])


def cabinet_face(v, a0, a1, seed, vents=False):
    """Face do gabinete de controle (y 7..14.5)."""
    v.bevel(a0, a1, 7, 14.5, F)
    v.hline(a0, a1, 14.5, S[3])
    panel(v, a0 + .5, a1 - .5, 7.5, 14, seed)
    if vents:
        vent(v, a0 + 1.5, a1 - 1.5, 8.5, 12.5)


def paint_views():
    vs = make_views(2)
    front, back, top, endl, endr = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]

    for v, seed in ((front, 11), (back, 21)):
        base_band(v, 1, 31, 1.5, 30.5)
        panel(v, 1.5, 9, 1.5, 4, seed)
        panel(v, 9, 16, 1.5, 4, seed + 1)
        vent(v, 17, 22, 1.5, 4)
        panel(v, 22.5, 30.5, 1.5, 4, seed + 2)
        for i, (a0, a1) in enumerate(((2, 3.5), (12.5, 14))):
            column(v, a0, a1, 400 + seed + i)
        v.bevel(3.5, 12.5, 14.5, 15.5, F)
        v.hline(3.5, 12.5, 15.5, S[3])
        cabinet_face(v, 18, 30, seed + 5, vents=(v is back))

    v = top
    v.fill(0, 32, 0, 16, DARK)
    v.bevel(1, 31, 1, 15, M)                    # degrau de baixo
    v.bevel(1.5, 30.5, 1.5, 14.5, F)            # faixa recuada
    v.bevel(2, 30, 2, 14, M, inset=True)        # chapa de cima
    v.streaks(2, 30, 2, 14, M, 31, .03)
    for (x, y) in ((2.5, 2.5), (29.5, 2.5), (2.5, 13.5), (29.5, 13.5), (16, 2.5), (16, 13.5)):
        v.rivet(x, y, M, big=False)
    v.bevel(18, 30, 3, 13, M)                   # tampo do gabinete
    v.streaks(18, 30, 3, 13, M, 32, .05)

    for v, seed in ((endl, 41), (endr, 51)):
        base_band(v, 1, 15, 1.5, 14.5)
        vent(v, 9.5, 13.5, 1.5, 4)
    for i, (a0, a1) in enumerate(((2.5, 4), (12, 13.5))):
        column(endl, a0, a1, 341 + i)
    endl.bevel(4, 12, 14.5, 15.5, F)
    endl.hline(4, 12, 15.5, S[3])
    cabinet_face(endr, 3, 13, 57, vents=True)
    endl.brighten(1.12)
    endr.brighten(1.12)
    return vs


# ============================================================================================
# Imagens extras
# ============================================================================================
def disk_img(R, painter):
    """Imagem quadrada 2R x 2R unidades (vista de cima, fundo em cima) pintada por painter(x, y, r) -> cor."""
    n = int(2 * R * K)
    img = Image.new("RGBA", (n, n), (0, 0, 0, 255))
    for y in range(n):
        for x in range(n):
            dx, dy = (x + .5) / K - R, (y + .5) / K - R
            img.putpixel((x, y), painter(dx, dy, math.hypot(dx, dy)) + (255,))
    return img


def molten(ramp):
    """Superficie do metal no cadinho: fundido na rampa dada ou solidificado (ramp=None, crosta escura)."""
    rnd = random.Random(5)
    blobs = [(rnd.uniform(-2, 2), rnd.uniform(-2, 2), rnd.uniform(.6, 1.2)) for _ in range(5)]

    def paint(x, y, r):
        heat = max(0.0, 1 - r / R_MOLTEN)
        for (bx, by, br) in blobs:
            if math.hypot(x - bx, y - by) < br:
                heat += .35
        if ramp:
            R = RAMP[ramp]
            return R[4] if heat > .9 else R[3] if heat > .55 else R[2] if heat > .25 else R[1]
        return mix(F[2], C[1], .35) if heat > .9 else F[2] if heat > .4 else F[1]
    return disk_img(R_MOLTEN, paint)


def rim_img():
    """Topo do aro de latao: chanfro de luz por dentro e rebites."""
    def paint(x, y, r):
        if r > R_RIM - .5:
            return B[1]
        if r < R_MOLTEN + .5:
            return B[4] if y < 0 else B[3]
        ang = math.degrees(math.atan2(y, x)) % 45
        return B[4] if (ang < 4 and abs(r - (R_MOLTEN + R_RIM) / 2) < .3) else B[2]
    return disk_img(R_RIM, paint)


def plate_img():
    """Base de latao sob o cadinho (raio 4.5): aro com parafusos."""
    def paint(x, y, r):
        if r > 4:
            return B[1]
        ang = math.degrees(math.atan2(y, x)) % 60
        if 3.4 < r < 4 and ang < 8:
            return B[4]
        return B[2] if r > 3.5 else B[3]
    return disk_img(4.5, paint)


def gauge_img():
    """Termometro analogico 0..2000 C (12 x 12 texels): aro de latao, mostrador claro, marcas a cada 250 C
    em 270 graus (0 C embaixo a esquerda, 2000 C embaixo a direita) e faixa quente de 1400 C para cima."""
    n = GAUGE_R * 2 * K
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    p = img.load()
    c = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            r = math.hypot(x - c, y - c)
            if r > c + .5:
                col = F[1]                       # cantos: chapa do gabinete
            elif r > c - .8:
                col = B[3] if y < c else B[1]    # aro de latao, luz em cima
            else:
                col = P[4] if y < c else P[3]
            p[x, y] = col + (255,)
    for k in range(9):                           # marcas de 250 em 250 C
        th = math.radians(-135 + k * 33.75)
        rr = c - 1.6
        x, y = int(round(c + rr * math.sin(th))), int(round(c - rr * math.cos(th)))
        p[x, y] = (mix(AMBAR, (200, 40, 20), .6) if k >= 6 else GRAFITE) + (255,)
    p[int(c) + 1, int(c) + 3] = AMBAR + (255,)   # visor do numero
    p[int(c), int(c) + 3] = AMBAR + (255,)
    return img


# ============================================================================================
# Geometria
# ============================================================================================
def corner_cap(b, xs, zs, y0, y1, top, mid=(8, 8)):
    (x0, x1), (z0, z1) = xs, zs
    fx = (x0, x0 + .5) if x0 < mid[0] else (x1 - .5, x1)
    fz = (z0, z0 + .5) if z0 < mid[1] else (z1 - .5, z1)
    if top:
        b.part("cantoneira_topo", "B", (x0, x1), (y1, y1 + .5), (z0, z1), style="rivet")
    b.part("cantoneira_aba", "B", (x0, x1), (y0, y1), fz, style="rivet", skip=("up",) if top else ())
    b.part("cantoneira_aba", "B", fx, (y0, y1), (z0, z1), style="rivet", skip=("up",) if top else ())


def heat_parts(b, ramp, hot):
    """Pecas que mudam com o calor: brasa entre as bobinas, metal no cadinho, metal na canaleta e no molde."""
    if ramp is None:
        round_slab(b, "cadinho", "F", CX, CZ, 3.5, 7.5, 13.5, side_style="under", skip=("down", "up"))
        round_slab(b, "metal", "F", CX, CZ, R_MOLTEN, 13.5, 14, top="metal_off", skip=("down",))
        b.part("lampada", "F", (28.5, 29.5), (11.5, 13), (2, 2.5), style="glow")
        return
    round_slab(b, "cadinho_brasa", ramp, CX, CZ, 3.5, 7.5, 13.5, side_style="glow", skip=("down", "up"), emissive=True)
    round_slab(b, "metal_fundido", ramp, CX, CZ, R_MOLTEN, 13.5, 14, top="metal_" + ramp, side_style="glow",
               emissive=True, skip=("down",))
    b.part("lampada", "A", (28.5, 29.5), (11.5, 13), (2, 2.5), style="glow", emissive=True)
    if hot:
        b.part("filete", ramp, (11, 23), (16, 16.5), (8, 9), style="glow", emissive=True, skip=("down",))
        b.part("jorro", ramp, (22.5, 23), (15.5, 16), (8, 9), style="glow", emissive=True, skip=("up",))
        for (z0, z1) in ((6, 7.5), (8.5, 10)):
            b.part("lingote_fundido", ramp, (22, 28), (15, 15.5), (z0, z1), style="glow", emissive=True, skip=("down",))


def build():
    b = Model(2)
    # ---------------- base trapezoidal continua ----------------
    for (x0, x1) in ((1, 4.5), (14, 18), (27.5, 31)):
        for (z0, z1) in ((1, 4.5), (11.5, 15)):
            b.part("pe", "F", (x0, x1), (0, 1), (z0, z1), skip=("up",))
    b.body("base_baixa", (1, 31), (1, 4.5), (1, 15), mat="M")
    b.body("base_recuada", (1.5, 30.5), (4.5, 6.5), (1.5, 14.5), skip=("down",))
    b.body("base_chapa", (2, 30), (6.5, 7), (2, 14), mat="M", skip=("down",))
    round_slab(b, "prato", "B", CX, CZ, 4.5, 7, 7.5, top="prato", side_style="pipe", skip=("down",))

    # ---------------- LEFT: estrutura (4 colunas, vigas, X nas laterais) ----------------
    for (x0, x1, sx) in ((2, 3.5, "east"), (12.5, 14, "west")):
        for (z0, z1, sz) in ((2.5, 4, "north"), (12, 13.5, "south")):
            b.body("coluna", (x0, x1), (7, 14.5), (z0, z1), out=(sx, sz), skip=("up", "down"))
    b.body("viga", (2, 14), (14.5, 15.5), (2.5, 4), out=("north", "east", "west"), tiles={"up": ("F", None)})
    b.body("viga", (2, 14), (14.5, 15.5), (12, 13.5), out=("south", "east", "west"), tiles={"up": ("F", None)})
    b.body("viga", (2, 3.5), (14.5, 15.5), (4, 12), out=("east",), tiles={"up": ("F", None)})
    b.body("viga", (12.5, 14), (14.5, 15.5), (4, 12), out=("west",), tiles={"up": ("F", None)})
    for x0 in (2.5, 13):
        for ang in (45, -45):
            b.part("travessa_x", "F", (x0, x0 + .5), (10.5, 11.5), (2.5, 13.5), rot=("x", ang, (x0, 11, 8)))

    # ---------------- LEFT: cadinho, bobinas e isoladores ----------------
    b.group = "@off"
    heat_parts(b, None, False)
    for suffix, ramp in HEATS:
        b.group = "@" + suffix
        heat_parts(b, ramp, suffix != "h1")
    b.group = None
    round_slab(b, "aro", "B", CX, CZ, R_RIM, 13.5, 15, Ri=R_MOLTEN, top="aro", side_style="pipe", skip=("down",))
    for y0 in (8, 10, 12):                       # 3 bobinas grossas; o vao de 1 entre elas acende
        round_slab(b, "bobina", "C", CX, CZ, 4.5, y0, y0 + 1, Ri=3.5, side_style="coil")
    for (x0, x1, z0, z1) in ((5, 6, 3, 3.5), (10, 11, 3, 3.5), (5, 6, 12.5, 13), (10, 11, 12.5, 13)):
        for y0 in (8, 10, 12):                   # isoladores ceramicos: um tarugo por bobina
            b.part("isolador", "P", (x0, x1), (y0, y0 + 1), (z0, z1))
    b.part("radiador", "F", (2, 6), (1.5, 4), (15, 16), style="vfins", styles={"up": None})
    b.part("cano", "B", (6, 7.5), (2.5, 3.5), (15, 16), style="pipe")
    b.part("cano", "B", (7.5, 8.5), (2.5, 5.5), (15, 16), style="pipe")
    b.part("cano", "B", (7.5, 8.5), (4.5, 5.5), (14.5, 15), style="pipe")

    # ---------------- canaleta de latao: do cadinho ate o molde ----------------
    b.part("canaleta", "B", (11, 23), (15.5, 16), (7.5, 9.5), style="pipe", styles={"up": "under"})
    for (z0, z1) in ((7.5, 8), (9, 9.5)):
        b.part("canaleta_aba", "B", (11, 23), (16, 17), (z0, z1), style="rivet", skip=("down",))
    b.part("canaleta_suporte", "F", (18.5, 19.5), (14.5, 15.5), (8, 9))

    # ---------------- RIGHT: gabinete de controle ----------------
    b.body("gabinete", (18, 30), (7, 14.5), (3, 13), mat="M", out=("north", "south", "west", "up"))
    b.raw("termometro", (GAUGE_X - GAUGE_R, GAUGE_Y - GAUGE_R, 2.5), (GAUGE_X + GAUGE_R, GAUGE_Y + GAUGE_R, 3),
          {"north": ("img", "termometro", (0, 0, 12, 12)), "south": None, "up": ("tile", "B", None),
           "down": ("tile", "B", "under"), "east": ("tile", "B", "side"), "west": ("tile", "B", "side")})
    b.part("eixo_agulha", "B", (23.5, 24.5), (10, 11), (1.5, 2), style="rivet")
    b.group = "agulha"                            # ponteiro em pe (1000 C); o renderizador gira em Z
    b.part("agulha", "F", (23.5, 24.5), (10.5, 12.5), (2, 2.5), styles={"north": "pipe"})
    b.part("agulha_ponta", "A", (23.5, 24.5), (12.5, 13.5), (2, 2.5), emissive=True, style="glow")
    b.group = None
    b.part("lampada_aro", "B", (28, 30), (11, 13.5), (2.5, 3), style="rivet")
    for y0 in (8, 9.5):
        b.part("botao", "B", (28.5, 29.5), (y0, y0 + 1), (2, 3), style="rivet")
    b.part("chave", "F", (18.5, 20.5), (8.5, 12.5), (2.5, 3), style="under")
    b.part("chave_alavanca", "B", (19, 20), (10, 12), (1.5, 2.5), style="pipe")

    # molde de lingote sobre o gabinete (2 cavidades)
    b.part("molde_fundo", "S", (21, 29), (14.5, 15), (5, 11), styles={"up": "under"})
    for (x0, x1, z0, z1) in ((21, 29, 5, 6), (21, 29, 7.5, 8.5), (21, 29, 10, 11), (21, 22, 6, 10), (28, 29, 6, 10)):
        b.part("molde_aro", "S", (x0, x1), (15, 15.5), (z0, z1), style="rivet")

    # fundo do gabinete: barramento de cobre e tomada de forca
    b.part("barramento", "C", (19, 29), (12, 13), (13, 13.5), style="pipe")
    b.raw("tomada", (24, 2, 15), (26.5, 4.5, 15.5),
          {"south": ("img", "tomada", (0, 0, 5, 5)), "north": None, "up": ("tile", "B", None),
           "down": ("tile", "B", "under"), "east": ("tile", "B", "side"), "west": ("tile", "B", "side")})

    # ---------------- cantoneiras de latao ----------------
    for xs in ((.5, 3), (29, 31.5)):
        for zs in ((.5, 3), (13, 15.5)):
            corner_cap(b, xs, zs, 1, 3, top=False, mid=(16, 8))      # pes da base
    for xs in ((1.5, 4), (12, 14.5)):
        for zs in ((2, 4.5), (11.5, 14)):
            corner_cap(b, xs, zs, 13.5, 15.5, top=True)              # topo das colunas
            corner_cap(b, xs, zs, 7, 8.5, top=False)                 # pe das colunas
    for xs in ((17.5, 20), (28, 30.5)):
        for zs in ((2.5, 5), (11, 13.5)):
            corner_cap(b, xs, zs, 12.5, 14.5, top=True, mid=(24, 8))  # topo do gabinete
            corner_cap(b, xs, zs, 7, 8.5, top=False, mid=(24, 8))     # pe do gabinete
    return b


def main():
    familia("calor")
    extra = {"tomada": socket_tex(), "prato": plate_img(), "aro": rim_img(), "termometro": gauge_img(),
             "metal_off": molten(None)}
    for _, ramp in HEATS:
        extra["metal_" + ramp] = molten(ramp)
    export(NAME, build(), paint_views(), HERE, REF_IMG, extra=extra,
           extra_props={"heat": ["0", "1", "2", "3"]},
           state_models={"heat=1": "h1", "heat=2": "h2", "heat=3": "h3"})


if __name__ == "__main__":
    main()
