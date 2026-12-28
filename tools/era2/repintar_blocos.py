"""
Repinta no padrao da Era 2 as texturas 32x32 dos blocos soltos dos multiblocos (antes de formar) - os icones
de inventario usam os mesmos modelos, entao mudam junto. Mesma paleta e linguagem da malha formada (era2.py):
grafite com rebites, ceramica branca, aco escovado, cobre, ciano emissivo, vidro limpo.

Uso: python tools/era2/repintar_blocos.py   (gera tambem previa_blocos_era2.png nesta pasta)
"""
import math
import os
import sys

# Uso: python repintar_blocos.py          -> Era 2 (tudo menos ac_*)
#      python repintar_blocos.py era3     -> Era 3 (so ac_*, Acelerador)
ERA3 = len(sys.argv) > 1 and sys.argv[1] == "era3"
if ERA3:
    os.environ["MODTEK_ERA2_TEMA"] = "industrial"

from PIL import Image, ImageDraw

import era2
from era2 import Face, RAMP, DARK, SCREEN

N = 32
OUT = os.path.join(era2.ASSETS, "textures", "block")
F, S, C, W, Y, I, B = (RAMP[k] for k in "FSCWYIB")


def frame(mat="F", inner=None, m=3):
    """Moldura de grafite com rebites nos cantos e miolo rebaixado (material `inner`)."""
    f = Face(N, N, RAMP[mat])
    f.grad(0, 0, N, N)
    f.bevel(0, 0, N, N, RAMP[mat])
    if inner:
        R = RAMP[inner]
        f.fill(m, m, N - m, N - m, R[2])
        if inner == "S":
            f.brushed(m, m, N - m, N - m, "fr")
        f.grad(m, m, N - m, N - m, 1.0, .9)
        f.bevel(m, m, N - m, N - m, R, inset=True)
        f.fill(m + 1, m + 1, N - m - 1, m + 2, R[0])
    for x, y in ((1, 1), (N - 3, 1), (1, N - 3), (N - 3, N - 3)):
        f.rivet(x, y)
    return f


def circle(f, cx, cy, r, c, ring=None, alpha=255):
    for y in range(N):
        for x in range(N):
            d = math.hypot(x + .5 - cx, y + .5 - cy)
            if (ring is None and d <= r) or (ring is not None and r - ring <= d <= r):
                f.px(x, y, c, alpha)


def vents(f, x0, y0, x1, y1):
    f.bevel(x0, y0, x1, y1, W, inset=True)
    for y in range(y0 + 2, y1 - 2, 4):
        f.fill(x0 + 2, y, x1 - 2, y + 2, DARK)
        f.fill(x0 + 2, y + 2, x1 - 2, y + 3, W[3])


# ------------------------------------------------------------------ desenhos
def side():                                    # lateral de base/tanque/carcaca: grafite + grelha de ceramica
    f = frame("F", "W", 3)
    vents(f, 5, 7, N - 5, N - 7)
    return f


def top():                                     # topo/fundo de base: tampo de aco com grelha
    f = frame("F", "S", 3)
    for x in range(7, N - 7, 4):
        f.fill(x, 7, x + 2, N - 7, DARK)
    return f


def glass():
    a = era2.glass_img(N, N)
    f = Face(N, N, F)
    f.a[...] = __import__("numpy").array(a).astype(float)
    for i in range(N):
        for j in range(2):
            for (x, y) in ((i, j), (i, N - 1 - j), (j, i), (N - 1 - j, i)):
                f.px(x, y, F[3] if j == 0 else F[2])
    for x, y in ((2, 2), (N - 4, 2), (2, N - 4), (N - 4, N - 4)):
        f.rivet(x, y)
    return f


def controller(on):
    f = frame("F", None)
    f.fill(3, 3, N - 3, 22, SCREEN if on else (34, 40, 46))
    f.bevel(3, 3, N - 3, 22, F, inset=True)
    if on:
        for x in range(6, N - 6, 5):
            f.fill(x, 5, x + 1, 20, era2.mix(SCREEN, Y[0], .5))
        pts = [(5, 17), (10, 12), (14, 14), (20, 8), (26, 5)]
        for (xa, ya), (xb, yb) in zip(pts, pts[1:]):
            for k in range(12):
                f.px(int(xa + (xb - xa) * k / 11), int(ya + (yb - ya) * k / 11), Y[3])
        for i in range(4):
            f.fill(18 + i * 2, 19 - (i + 1) * 2, 19 + i * 2, 20, Y[2] if i % 2 else Y[4])
    else:
        f.fill(24, 16, 26, 18, (200, 60, 50))
    f.fill(4, 24, N - 4, 29, W[2])
    f.bevel(4, 24, N - 4, 29, W)
    for i, c in enumerate(((77, 190, 110), Y[2], B[3])):
        f.fill(7 + i * 6, 25, 11 + i * 6, 28, c if on else era2.mix(c, W[1], .6))
    return f


def controller_side():
    f = frame("F", "W", 3)
    f.fill(6, 6, N - 6, 10, Y[1])
    for i, L in enumerate((.8, .55, .7, .4)):
        f.fill(6, 13 + i * 3, 6 + int((N - 12) * L), 14 + i * 3, W[0])
    return f


def energy():
    f = Face(N, N, F)
    g = era2.paint("F", "energy", N, N)
    f.a[...] = __import__("numpy").array(g).astype(float)
    return f


def flange(ring):
    """Porta de fluido/gas: flange de cobre com anel aceso no meio da moldura de grafite."""
    f = frame("F", None)
    circle(f, 16, 16, 12, C[1])
    circle(f, 16, 16, 11, C[2])
    circle(f, 16, 16, 11, C[3], ring=1)
    circle(f, 16, 16, 8, RAMP[ring][3], ring=1.6)
    circle(f, 16, 16, 6.2, DARK)
    circle(f, 16, 16, 3, era2.mix(RAMP[ring][2], DARK, .5))
    for a in range(4):
        t = math.pi / 4 + a * math.pi / 2
        f.rivet(round(16 + math.cos(t) * 9.5) - 1, round(16 + math.sin(t) * 9.5) - 1)
    return f


def item_port():
    f = frame("F", None)
    g = era2.paint("S", "chute", 24, 22)
    f.a[5:27, 4:28] = __import__("numpy").array(g).astype(float)
    return f


def fins_side():
    f = frame("F", None)
    f.fill(3, 3, N - 3, N - 3, S[2])
    for x in range(4, N - 4, 3):
        f.fill(x, 4, x + 1, N - 4, S[4])
        f.fill(x + 1, 4, x + 2, N - 4, S[1])
        f.fill(x + 2, 4, x + 3, N - 4, DARK)
    f.fill(3, 13, N - 3, 17, C[2])
    f.fill(3, 13, N - 3, 14, C[4])
    return f


def fins_top():
    f = frame("W", None)
    for gx in (4, 18):
        f.fill(gx, 4, gx + 10, N - 4, S[2])
        for x in range(gx, gx + 10, 3):
            f.fill(x, 5, x + 1, N - 5, S[4])
            f.fill(x + 1, 5, x + 2, N - 5, DARK)
    return f


def plate_bottom():
    f = frame("S", "S", 6)
    return f


def nozzles(on):
    f = Face(N, N, S)
    g = era2.paint("S", "nozzles", N, N)
    f.a[...] = __import__("numpy").array(g).astype(float)
    if on:
        for gx in (8, 16, 24):
            for gy in (8, 16, 24):
                f.fill(gx - 1, gy - 1, gx + 1, gy + 1, Y[4])
    return f


def injector_top():
    f = frame("W", None)
    circle(f, 16, 16, 11, C[2])
    circle(f, 16, 16, 11, Y[3], ring=1.2)
    circle(f, 16, 16, 8, C[3], ring=1)
    f.fill(13, 13, 19, 19, S[2])
    f.bevel(13, 13, 19, 19, S)
    f.fill(9, 15, 23, 17, B[3])
    return f


def magnet_side():
    f = Face(N, N, C)
    for y in range(N):
        c = C[3] if y % 4 == 0 else C[2] if y % 4 in (1, 3) else C[1]
        f.fill(2, y, N - 2, y + 1, c)
    for x in range(N):
        cc = math.cos(2 * math.pi * (x + .5) / N)
        f.a[:, x, :3] *= .85 + .2 * cc
    f.fill(0, 13, N, 18, Y[2])
    f.fill(0, 15, N, 16, Y[4])
    f.fill(0, 0, N, 3, F[2])
    f.fill(0, N - 3, N, N, F[1])
    return f


def magnet_top():
    f = frame("F", None)
    circle(f, 16, 16, 12, C[2])
    circle(f, 16, 16, 12, C[4], ring=1)
    circle(f, 16, 16, 7, W[2])
    circle(f, 16, 16, 7, Y[3], ring=1.2)
    return f


def chamber():
    f = frame("W", None)
    circle(f, 16, 16, 11, F[2])
    circle(f, 16, 16, 9, Y[3], ring=1.5)
    circle(f, 16, 16, 7, SCREEN)
    circle(f, 16, 16, 2.5, Y[4])
    return f


def exhaust_side():
    f = frame("F", "S", 3)
    vents(f, 6, 6, N - 6, N - 6)
    return f


def exhaust_top():
    f = frame("F", None)
    for cx in (10, 22):
        circle(f, cx, 16, 6, S[2])
        circle(f, cx, 16, 6, S[4], ring=1)
        circle(f, cx, 16, 4, DARK)
        circle(f, cx, 16, 5, Y[2], ring=.8)
    return f


def feeder_side():
    f = frame("F", "S", 3)
    f.fill(8, 6, 24, 12, B[2])
    f.bevel(8, 6, 24, 12, B)
    f.fill(10, 15, 22, 26, DARK)
    f.fill(10, 15, 22, 16, Y[2])
    return f


def feeder_top():
    f = frame("F", None)
    for k in range(6):
        c = S[3] if k % 2 == 0 else S[1]
        f.fill(5 + k, 5 + k, N - 5 - k, N - 5 - k, c)
    f.fill(11, 11, 21, 21, DARK)
    f.fill(13, 15, 19, 16, Y[3])
    return f


def rack_side():
    f = frame("F", None)
    f.fill(3, 3, N - 3, 9, S[2])
    f.bevel(3, 3, N - 3, 9, S)
    for x in range(6, N - 4, 5):
        f.fill(x, 9, x + 2, N - 4, C[2])
        f.fill(x, 9, x + 1, N - 4, C[3])
        f.fill(x - 1, 9, x + 3, 11, B[3])
    return f


def rack_top():
    f = frame("F", "S", 3)
    for y in (10, 21):
        f.fill(5, y, N - 5, y + 2, C[2])
        f.fill(5, y, N - 5, y + 1, C[4])
    return f


def rack_bottom():
    f = frame("S", None)
    for x in range(6, N - 4, 5):
        f.fill(x, 4, x + 2, N - 4, C[1])
        f.fill(x - 1, 14, x + 3, 18, B[2])
    return f


JOBS = {
    # bases, tanques, carcacas (laterais e tampos)
    "cr_base_side": side, "ar_base_side": side, "ec_tank_side": side, "sc_compressor_side": side,
    "ac_casing_side": side,
    "cr_base_top": top, "ar_base_top": top, "ec_tank_top": top, "sc_ceramic": top, "ac_casing_top": top,
    # vidros
    "cr_glass": glass, "ar_glass": glass, "ec_glass": glass, "sc_glass": glass, "ac_glass": glass,
    # controladores
    "cr_controller_off": lambda: controller(False), "cr_controller_on": lambda: controller(True),
    "ar_controller_off": lambda: controller(False), "ar_controller_on": lambda: controller(True),
    "ec_controller_off": lambda: controller(False), "ec_controller_on": lambda: controller(True),
    "sc_controller_off": lambda: controller(False), "sc_controller_on": lambda: controller(True),
    "ac_controller_off": lambda: controller(False), "ac_controller_on": lambda: controller(True),
    "ar_controller_side": controller_side, "cr_controller_side": controller_side, "ec_controller_side": controller_side,
    "ar_energy_port": energy, "cr_energy_port": energy, "ec_plate_bottom": plate_bottom,
    "sc_controller_side": controller_side, "ac_controller_side": controller_side,
    # portas
    "sc_energy_port": energy, "ec_energy_port": energy, "ac_energy_in": energy, "ac_energy_out": energy,
    "cr_fluid_in": lambda: flange("I"), "sc_fluid_port": lambda: flange("Y"), "ar_gas_port": lambda: flange("Y"),
    "ar_coolant_port": lambda: flange("I"), "ac_coolant_port": lambda: flange("I"),
    "ec_fluid_in": lambda: flange("Y"), "ec_fluid_out": lambda: flange("I"),
    "cr_item_out": item_port, "ac_item_port": item_port,
    # tetos, radiadores, tampas
    "cr_cap_side": fins_side, "ar_cap_side": fins_side, "sc_radiator_side": fins_side,
    "cr_cap_top": fins_top, "ar_cap_top": fins_top, "sc_radiator_top": fins_top,
    "cr_cap_bottom": plate_bottom, "ar_cap_bottom": plate_bottom, "sc_radiator_bottom": plate_bottom,
    "cr_core_top": injector_top, "cr_core_bottom": lambda: nozzles(False), "cr_core_bottom_on": lambda: nozzles(True),
    # acelerador
    "ac_magnet_side": magnet_side, "ac_magnet_top": magnet_top, "ac_chamber": chamber,
    # eletroquimica
    "ec_exhaust_side": exhaust_side, "ec_exhaust_top": exhaust_top,
    "ec_feeder_side": feeder_side, "ec_feeder_top": feeder_top,
    "ec_rack_side": rack_side, "ec_rack_top": rack_top, "ec_rack_bottom": rack_bottom,
}


ACENTO = {"sc_": (240, 158, 48), "ec_": (64, 178, 142), "ar_": (150, 108, 222), "cr_": (120, 206, 240), "ac_": (51, 214, 240)}
SO = {a for a in os.environ.get("MODTEK_SO", "").split(",") if a}      # repinta so estas texturas


def faixa(f, c):
    """Cor da usina: filete em cima e embaixo da grelha, para saber de longe de qual maquina e o bloco."""
    for y in (4, N - 6):
        f.fill(6, y, N - 6, y + 2, c)
        f.fill(6, y, N - 6, y + 1, era2.mix(c, (255, 255, 255), .4))
    return f


def quadros(name, fn):
    """Texturas animadas (as que tem .mcmeta): 8 quadros com uma varredura de luz no visor ou o bico pulsando."""
    if not os.path.exists(os.path.join(OUT, name + ".png.mcmeta")):
        return None
    base = fn().image()
    tira = Image.new("RGBA", (N, N * 8))
    for k in range(8):
        q = base.copy()
        p = q.load()
        for y in range(N):
            for x in range(N):
                c = p[x, y]
                if "controller" in name:
                    if 4 <= y < 21 and x in (4 + k * 3, 5 + k * 3):
                        p[x, y] = era2.mix(c[:3], tuple(Y[3]), .35) + (255,)
                elif max(c[:3]) - min(c[:3]) > 60:
                    p[x, y] = era2.mix(c[:3], (255, 255, 255), .25 * (1 + math.sin(k * math.pi / 4)) / 2) + (255,)
        tira.paste(q, (0, k * N))
    return tira


def main():
    imgs = {}
    for name, fn in JOBS.items():
        if name.startswith("ac_") != ERA3:
            continue
        if SO and name not in SO:
            continue
        era2.usina(name[:3])                                 # cada usina na cor da sua familia
        im = quadros(name, fn) or (faixa(fn(), ACENTO[name[:3]]) if fn is side else fn()).image()
        im.save(os.path.join(OUT, name + ".png"))
        imgs[name] = im
    cols, S4 = 12, 4
    rows = math.ceil(len(imgs) / cols)
    sheet = Image.new("RGB", (cols * (N * S4 + 8) + 8, rows * (N * S4 + 22) + 8), (30, 33, 39))
    d = ImageDraw.Draw(sheet)
    for k, (n, im) in enumerate(imgs.items()):
        x, y = 8 + (k % cols) * (N * S4 + 8), 8 + (k // cols) * (N * S4 + 22)
        bg = Image.new("RGBA", im.size, (90, 100, 110, 255))
        bg = bg.crop((0, 0, N, N))
        bg.alpha_composite(im.crop((0, 0, N, N)))
        sheet.paste(bg.resize((N * S4, N * S4), Image.NEAREST), (x, y + 12))
        d.text((x, y), n, fill=(200, 200, 200))
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "previa_blocos_era3.png" if ERA3 else "previa_blocos_era2.png")
    sheet.save(path)
    print(len(imgs), "texturas ->", OUT, "\nprevia ->", path)


if __name__ == "__main__":
    main()
