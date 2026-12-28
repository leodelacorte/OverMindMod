"""
Itens simples da Era 1 (ModTek, Forge 1.20.1): lingotes das ligas, silicio, po de vidro, molde de lingote e o
bloco de Vidro de Borossilicato. Sprites 16x16 desenhados por geometria (sem ruido aleatorio), com as rampas
de 5 tons da Era 1: luz de cima, contorno escuro, quina da frente clara.

Gera: textures/item/<id>.png, models/item/<id>.json (item/generated), a textura/modelo/blockstate do vidro e a
previa tools/itens/previa_itens.png.

Uso: python tools/itens/gerar_itens.py
"""
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import ASSETS, WH, mix, mul, write_json, RAMP, GRAFITE  # noqa: E402


def ramp(base, cool=(58, 78, 108), warm=None):
    """Rampa de 5 tons a partir da cor base (sombras puxadas para o frio ou para o quente)."""
    shade = warm or cool
    return [mix(mul(base, .5), shade, .25), mix(mul(base, .76), shade, .1), base, mix(base, WH, .25), mix(base, WH, .52)]


QUENTE = (96, 52, 18)
METAIS = {
    # id                     cor base           sombra
    "zinc_ingot":            ((150, 170, 178), None),
    "tin_ingot":             ((206, 208, 200), None),
    "brass_ingot":           ((200, 155, 84), QUENTE),     # Latao Acetinado (mesmo latao da Era 1)
    "bronze_ingot":          ((176, 110, 56), QUENTE),     # Bronze Mecanico
    "carbon_steel_ingot":    ((112, 119, 130), None),      # Aco Carbono
    "champagne_gold_ingot":  ((232, 204, 146), QUENTE),    # Ouro Champagne
    "titanium_ingot":        ((152, 150, 168), None),
    "titanium_silicon_ingot": ((104, 128, 156), None),     # Liga de Titanio-Silicio
}


def inside(poly, x, y):
    n, ok = len(poly), False
    for i in range(n):
        (x1, y1), (x2, y2) = poly[i], poly[(i + 1) % n]
        if (y1 > y) != (y2 > y) and x < x1 + (y - y1) * (x2 - x1) / (y2 - y1):
            ok = not ok
    return ok


def solid(front, topf, side, R):
    """Sprite 16x16 de um solido em perspectiva obliqua a partir de 3 poligonos (frente, topo, lado direito):
    topo claro com quina de tras brilhante, frente na base com quina de cima clara, lado na sombra."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = img.load()
    kind = {}
    for y in range(16):
        for x in range(16):
            cx, cy = x + .5, y + .5
            for k, poly in (("f", front), ("t", topf), ("s", side)):
                if inside(poly, cx, cy):
                    kind[x, y] = k
                    break
    for (x, y), k in kind.items():
        if k == "f":
            up, down = kind.get((x, y - 1)), kind.get((x, y + 1))
            c = R[4] if up != "f" else R[1] if down != "f" else R[2]
            if kind.get((x - 1, y)) is None and up == "f":
                c = R[3]
        elif k == "t":
            c = R[4] if kind.get((x, y - 1)) is None else R[3]
        else:
            c = mix(R[1], R[0], .4) if kind.get((x - 1, y)) == "s" else R[1]
        p[x, y] = c + (255,)
    edge = mul(R[0], .55)
    for y in range(16):
        for x in range(16):
            if (x, y) not in kind and any((x + dx, y + dy) in kind for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = edge + (255,)
    return img


def cuboid(fl, fr, top, depth, R):
    """Caixa: frente (fl[0]..fl[1]) x (fr[0]..fr[1]) com topo recuado `depth` para cima e para a direita."""
    (x0, x1), (y0, y1) = fl, fr
    return solid([(x0, y0), (x1, y0), (x1, y1), (x0, y1)],
                 [(x0, y0), (x1, y0), (x1 + depth, y0 - depth), (x0 + depth, y0 - depth)],
                 [(x1, y0), (x1 + depth, y0 - depth), (x1 + depth, y1 - depth), (x1, y1)], R)


def ingot(R):
    """Lingote de fundicao: faces chanfradas (o topo e mais estreito que a base)."""
    img = solid([(2.5, 8), (10.5, 8), (12, 12.5), (1, 12.5)],
                [(2.5, 8), (10.5, 8), (13, 5), (5.5, 5)],
                [(10.5, 8), (13, 5), (14.5, 9), (12, 12.5)], R)
    img.load()[3, 9] = WH + (255,)            # brilho na quina da frente
    return img


def silicon():
    """Lasca de silicio: cristal facetado azul-grafite com reflexo."""
    R = ramp((86, 98, 122))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    facets = [([(3, 9), (7, 3), (9, 8), (6, 13)], R[3]),
              ([(7, 3), (12, 5), (13, 10), (9, 8)], R[2]),
              ([(6, 13), (9, 8), (13, 10), (10, 13)], R[1])]
    for poly, c in facets:
        d.polygon(poly, fill=c + (255,))
    d.line([(7, 3), (9, 8), (6, 13)], fill=R[4] + (255,))
    d.line([(9, 8), (13, 10)], fill=R[0] + (255,))
    p = img.load()
    out = mul(R[0], .55)
    pts = [(x, y) for y in range(16) for x in range(16) if p[x, y][3]]
    for y in range(16):
        for x in range(16):
            if not p[x, y][3] and any((x + a, y + b) in pts for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = out + (255,)
    p[6, 6] = WH + (255,)
    return img


def piezo_crystal():
    """Cristal Piezoeletrico: prisma ambar alongado com ponta facetada, brilho quente (ambar da Era 1)."""
    R = ramp((255, 159, 28), warm=QUENTE)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    facets = [([(5, 13), (5, 6), (8, 2), (8, 11)], R[3]),          # face clara (esquerda)
              ([(8, 2), (11, 6), (11, 13), (8, 11)], R[2]),        # face do meio
              ([(5, 13), (8, 11), (11, 13), (8, 14)], R[1]),       # base na sombra
              ([(2, 12), (3, 8), (5, 7), (5, 13)], R[2]),          # lasca menor a esquerda
              ([(11, 13), (11, 9), (13, 8), (14, 12)], R[1])]      # lasca menor a direita
    for poly, c in facets:
        d.polygon(poly, fill=c + (255,))
    d.line([(8, 2), (8, 11)], fill=R[4] + (255,))
    d.line([(5, 6), (8, 2), (11, 6)], fill=R[4] + (255,))
    p = img.load()
    out = mul(R[0], .55)
    pts = {(x, y) for y in range(16) for x in range(16) if p[x, y][3]}
    for y in range(16):
        for x in range(16):
            if not p[x, y][3] and any((x + a, y + b) in pts for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = out + (255,)
    p[6, 6] = WH + (255,)
    p[6, 7] = R[4] + (255,)
    return img


def glass_dust():
    """Monte de po de vidro: graos claros levemente azulados, luz de cima."""
    R = ramp((196, 222, 226))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = img.load()
    rows = {8: (6, 9), 9: (4, 11), 10: (3, 12), 11: (2, 13), 12: (2, 13), 13: (3, 12)}
    for y, (a, b) in rows.items():
        for x in range(a, b + 1):
            c = R[4] if y == 8 or x == a and y < 11 else R[1] if y == 13 else R[3] if (x * 3 + y) % 5 == 0 else R[2]
            p[x, y] = c + (255,)
    for (x, y) in ((5, 9), (9, 10), (7, 12), (11, 11)):
        p[x, y] = WH + (255,)
    out = mul(R[0], .55)
    pts = {(x, y) for y in range(16) for x in range(16) if p[x, y][3]}
    for y in range(16):
        for x in range(16):
            if (x, y) not in pts and any((x + a, y + b) in pts for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = out + (255,)
    return img


def ingot_mold():
    """Molde de lingote: bandeja de aco baixa com duas cavidades escuras no topo."""
    R = RAMP["S"]
    img = cuboid((1, 11), (9, 12), None, 4, R)
    p = img.load()
    for y, slots in ((6, ((5, 8), (10, 12))), (7, ((4, 7), (9, 11)))):
        for (a, b) in slots:
            for x in range(a, b + 1):
                p[x, y] = (mul(GRAFITE, .8) if y == 6 else mix(GRAFITE, R[0], .5)) + (255,)
    return img


def axial_bearing(base, race, ball):
    """Rolamento axial visto em 3/4: anel achatado (topo claro, banda lateral na sombra), pista de esferas com
    8 esferas brilhantes e furo central passante (parede de tras escura)."""
    R, A, Bl = ramp(base), ramp(race, warm=QUENTE), ramp(ball)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = img.load()

    def ell(x, y, cx, cy, rx, ry):
        return ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1

    import math
    balls = {(round(8 + 4.6 * math.cos(math.radians(a))), round(6.5 + 2.6 * math.sin(math.radians(a)))) for a in range(0, 360, 45)}
    for y in range(16):
        for x in range(16):
            cx, cy = x + .5, y + .5
            top = ell(cx, cy, 8, 6.5, 7, 4.2)
            side = ell(cx, cy, 8, 9, 7, 4.2) and cy > 6.5
            hole = ell(cx, cy, 8, 6.5, 2.6, 1.6)
            if top and not hole:
                race_ring = ell(cx, cy, 8, 6.5, 5.4, 3.3) and not ell(cx, cy, 8, 6.5, 3.8, 2.2)
                if (x, y) in balls:
                    c = Bl[4] if y < 7 else Bl[3]
                elif race_ring:
                    c = A[1] if y >= 7 else A[2]
                else:
                    c = R[4] if cy < 4 or (cx < 5 and cy < 7) else R[3] if cy < 7.5 else R[2]
            elif hole:
                c = R[0] if cy < 6.5 else None                      # parede de tras do furo; frente passa direto
            elif side:
                c = R[1] if cy < 11 else mix(R[1], R[0], .5)
            else:
                c = None
            if c is not None:
                p[x, y] = c + (255,)
    out = mul(R[0], .55)
    pts = {(x, y) for y in range(16) for x in range(16) if p[x, y][3]}
    for y in range(16):
        for x in range(16):
            if (x, y) not in pts and not ell(x + .5, y + .5, 8, 6.5, 2.6, 1.6) and \
                    any((x + a, y + b) in pts for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = out + (255,)
    return img


def industrial_grease():
    """Lata de graxa aberta: corpo de aco, rotulo ambar na frente e graxa marrom-ambar no topo."""
    img = cuboid((3, 11), (8, 14), None, 3, RAMP["S"])
    p = img.load()
    G = ramp((150, 96, 40), warm=QUENTE)
    for y in range(16):
        for x in range(16):
            # topo do cuboid (entre y 5 e 8, recuado para a direita): graxa
            if p[x, y][3] and 5 <= y < 8 and x >= 4 + (8 - y) - 1 and x <= 13 - (y - 5) + 1:
                p[x, y] = (G[3] if (x + y) % 4 == 0 else G[2]) + (255,)
    for x in range(4, 11):                                      # rotulo ambar
        p[x, 10] = (255, 159, 28, 255)
        p[x, 11] = (200, 110, 20, 255)
    p[4, 10] = (255, 214, 150, 255)
    return img


def generator_manual():
    """Manual dos Geradores: livro de capa grafite em pe, lombada e cantoneiras de latao, borda das folhas clara
    e um raio ambar no centro da capa."""
    C, Bz = ramp((74, 80, 89)), ramp((200, 155, 84), warm=QUENTE)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = img.load()
    for y in range(2, 15):
        for x in range(3, 14):
            if x <= 4:
                c = Bz[3] if x == 3 else Bz[2]                          # lombada de latao
            elif x == 13:
                c = (236, 224, 196) if y % 2 else (214, 200, 170)      # folhas
            else:
                c = C[3] if y == 2 else C[1] if y == 14 else C[2]
            p[x, y] = c + (255,)
    for (x, y) in ((11, 2), (12, 2), (12, 3), (11, 14), (12, 14), (12, 13)):  # cantoneiras
        p[x, y] = Bz[3] + (255,)
    for (x, y) in ((9, 4), (8, 5), (8, 6), (7, 7), (8, 7), (9, 7), (10, 7), (9, 8), (9, 9), (8, 10), (8, 11), (7, 12)):
        p[x, y] = (255, 159, 28, 255)                                  # raio ambar
    p[9, 4] = (255, 214, 150, 255)
    out = mul(C[0], .55)
    pts = {(x, y) for y in range(16) for x in range(16) if p[x, y][3]}
    for y in range(16):
        for x in range(16):
            if (x, y) not in pts and any((x + a, y + b) in pts for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = out + (255,)
    return img


def borosilicate_glass():
    """Vidro de Borossilicato (32 px por bloco): quase transparente, leve tom azul, moldura clara de 1 texel
    e reflexos diagonais."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    p = img.load()
    tint = (190, 226, 236)
    for y in range(32):
        for x in range(32):
            if x in (0, 31) or y in (0, 31):
                p[x, y] = (mix(tint, WH, .35) if y == 0 or x == 0 else mul(tint, .78)) + (200,)
            elif x in (1, 30) or y in (1, 30):
                p[x, y] = tint + (90,)
            else:
                p[x, y] = tint + (34,)
    for k in (9, 13, 22):
        for t in range(-12, 13):
            x, y = 16 + t, k + 16 - (16 + t)
            for dx in (0, 1) if k == 13 else (0,):
                if 3 <= x + dx <= 28 and 3 <= y <= 28:
                    p[x + dx, y] = WH + (120,)
    p[2, 2] = WH + (230,)
    return img


def main():
    tex_item = os.path.join(ASSETS, "textures", "item")
    os.makedirs(tex_item, exist_ok=True)
    sprites = {k: ingot(ramp(c, warm=w)) for k, (c, w) in METAIS.items()}
    sprites["silicon"] = silicon()
    sprites["glass_dust"] = glass_dust()
    sprites["piezo_crystal"] = piezo_crystal()
    sprites["ingot_mold"] = ingot_mold()
    sprites["axial_bearing_t1"] = axial_bearing((176, 180, 186), (112, 119, 130), (230, 232, 236))   # Ferro
    sprites["axial_bearing_t2"] = axial_bearing((96, 104, 116), (200, 155, 84), (200, 206, 214))     # Aco Blindado
    sprites["axial_bearing_t3"] = axial_bearing((200, 155, 84), (192, 100, 48), (150, 190, 230))     # Mancal Magnetico
    sprites["industrial_grease"] = industrial_grease()
    sprites["generator_manual"] = generator_manual()
    for k, im in sprites.items():
        im.save(os.path.join(tex_item, k + ".png"))
        write_json(os.path.join(ASSETS, "models", "item", k + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + k}})

    glass = borosilicate_glass()
    glass.save(os.path.join(ASSETS, "textures", "block", "borosilicate_glass.png"))
    write_json(os.path.join(ASSETS, "models", "block", "borosilicate_glass.json"),
               {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                "textures": {"all": "modtek:block/borosilicate_glass"}})
    write_json(os.path.join(ASSETS, "models", "item", "borosilicate_glass.json"), {"parent": "modtek:block/borosilicate_glass"})
    write_json(os.path.join(ASSETS, "blockstates", "borosilicate_glass.json"),
               {"variants": {"": {"model": "modtek:block/borosilicate_glass"}}})

    # previa: cada sprite ampliado 8x sobre o fundo da Era 1
    n = len(sprites) + 1
    sheet = Image.new("RGB", (n * 144, 160), (30, 33, 39))
    dr = ImageDraw.Draw(sheet)
    for i, (k, im) in enumerate(list(sprites.items()) + [("borosilicate_glass", glass.resize((16, 16), Image.NEAREST))]):
        big = im.resize((128, 128), Image.NEAREST)
        sheet.paste(big, (i * 144 + 8, 8), big)
        dr.text((i * 144 + 8, 142), k[:22], fill=(200, 200, 200))
    sheet.save(os.path.join(HERE, "previa_itens.png"))
    print("itens:", ", ".join(sprites), "+ borosilicate_glass")


if __name__ == "__main__":
    main()
