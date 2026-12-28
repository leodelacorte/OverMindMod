"""
Estilo novo dos blocos de construcao: Oficina = madeira com ferro quente e latao; Ceramica = azulejo creme com cobre;
Titanio = chapa azul-noite. Parte sempre das texturas em tools/decoracao/base (pode rodar quantas vezes quiser) e pinta os
paineis que se ligam (<x>_ctm = o mesmo desenho sem moldura).
Uso: python tools/decoracao/novo_estilo.py
"""
import glob
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403

B_ = os.path.join(ASSETS, "textures", "block")
FERRO, MADEIRA = FAMILIAS["mecanica"]["F"], FAMILIAS["mecanica"]["M"]
CREME, COBRE_ = FAMILIAS["quimica"]["T"], FAMILIAS["quimica"]["W"]
AZUL = FAMILIAS["dados"]["T"]
LATAO_ = [tuple(c) for c in RAMP["B"]]
#            cinzas e chapas            metal amarelo
MAPA = {"workshop": (FERRO, LATAO_), "ceramic": (CREME, COBRE_), "titanium": (AZUL, None)}
FAIXA = {"workshop": (40, 150), "ceramic": (90, 240), "titanium": (28, 125)}
lum = lambda c: .3 * c[0] + .59 * c[1] + .11 * c[2]


def tom(R, t):
    t = max(0, min(1, t)) * 4
    i = min(3, int(t))
    return mix(R[i], R[i + 1], t - i)


def recolore(e, im):
    im = im.convert("RGBA")
    p = im.load()
    R, metal = MAPA[e]
    a, b = FAIXA[e]
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            r, g, bl, al = p[x, y]
            if al < 200:
                continue
            sat = max(r, g, bl) - min(r, g, bl)
            if sat < 34 and not (e == "titanium" and lum((r, g, bl)) > 150):
                p[x, y] = tom(R, (lum((r, g, bl)) - a) / (b - a)) + (al,)
            elif metal and r > g > bl and 40 < sat < 130 and lum((r, g, bl)) < 215:
                p[x, y] = tom(metal, (lum((r, g, bl)) - 60) / 160) + (al,)
    return im


def miolo(e, v):
    """Desenho continuo de 32 x 32 que emenda com o vizinho."""
    im = Image.new("RGBA", (32, 32))
    for y in range(32):
        for x in range(32):
            if e == "workshop":                                     # 4 tabuas de 8, emenda deslocada, veio e nos
                t, d = divmod(y, 8)
                R = MADEIRA
                corte = (x + t * 11 + v * 7) % 32
                c = R[1] if d == 7 or corte == 0 else R[3] if d == 0 else mix(R[2], R[3], .35) if (d == 3 and corte % 13 < 6) or (d == 5 and corte % 17 > 9) else R[2]
                if t == (v + 1) % 4 and d in (3, 4) and corte in (20, 21):
                    c = R[1]
                c = mix(c, R[1], .12) if t % 2 and d not in (0, 7) else c
            elif e == "ceramic":                                    # azulejos de 16 com quina clara
                X, Y, R = x % 16, y % 16, CREME
                c = R[1] if X == 15 or Y == 15 else R[4] if Y == 0 or X == 0 else R[3] if (X // 1 + Y) < 9 else R[2] if Y > 11 else mix(R[2], R[3], .5)
            else:                                                   # chapa grande: brilho em cima, sombra embaixo e vinco
                R = AZUL
                c = R[3] if y == 0 else R[1] if y == 31 else mix(R[2], R[1], .25 if y > 20 else 0)
                if y in (15, 16) and 5 < x < 26:
                    c = R[1] if y == 15 else R[3]
            im.putpixel((x, y), tuple(c) + (255,))
    return im


def moldura(e, im):
    R, M_ = {"workshop": (FERRO, LATAO_), "ceramic": (COBRE_, COBRE_), "titanium": (AZUL, [(140, 170, 200)] * 3 + [(190, 214, 232), (230, 242, 250)])}[e]
    p = im.load()
    for y in range(32):
        for x in range(32):
            d = min(x, y, 31 - x, 31 - y)
            if d > 2:
                continue
            c = R[3] if y == d and d == 0 else R[1] if (31 - y == d and d == 0) or d == 2 else R[2]
            p[x, y] = tuple(c) + (255,)
    for x in (3, 27):
        for y in (3, 27):
            for (i, j, k) in ((0, 0, 4), (1, 0, 3), (0, 1, 3), (1, 1, 1)):
                p[x + i, y + j] = tuple(M_[k]) + (255,)
    return im


def vidro(im):
    """Vidro bem transparente: so moldura e brilho aparecem."""
    im = im.convert("RGBA")
    im.putdata([(r, g, b, a // 2) if 0 < a < 120 else (r, g, b, a) for r, g, b, a in im.getdata()])
    return im


def main():
    for f in glob.glob(os.path.join(HERE, "base", "*.png")):
        n = os.path.basename(f)
        im = recolore(n.split("_")[0], Image.open(f))
        (vidro(im) if "_glass" in n else im).save(os.path.join(B_, n))
    for e in MAPA:
        for v, s in enumerate(("panel", "panel_2", "panel_3")):
            miolo(e, v).save(os.path.join(B_, f"{e}_{s}_ctm.png"))
            moldura(e, miolo(e, v)).save(os.path.join(B_, f"{e}_{s}.png"))
    names = ("panel", "panel_smooth", "tiles", "tread_plate", "beam", "duct", "cabinet_front", "shelf_front", "console_front", "door_bottom", "table_top", "lamp", "grate", "hazard", "glass")
    S_ = Image.new("RGBA", (len(names) * 100, 420), (30, 33, 39, 255))
    for j, e in enumerate(MAPA):
        for i, n in enumerate(names):
            p = os.path.join(B_, f"{e}_{n}.png")
            if os.path.exists(p):
                S_.paste(Image.open(p).convert("RGBA").crop((0, 0, 32, 32)).resize((96, 96), 0), (i * 100, j * 100))
        parede = Image.new("RGBA", (96, 96))
        for i in range(9):
            parede.paste(miolo(e, 0), (i % 3 * 32, i // 3 * 32))
        S_.paste(parede, (j * 100, 310))
    S_.save(os.path.join(HERE, "previa_novo_estilo.png"))


main()
