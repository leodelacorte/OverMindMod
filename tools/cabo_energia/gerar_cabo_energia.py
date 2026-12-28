"""
Cabo de Energia em 4 niveis (EnergyCableBlock; ids energy_cable, energy_cable_t2..t4), metodo da Bancada:
  1 Cobre              capa grafite, filete de cobre, colar de latao, flange de cobre, faixa ambar   1.024 FE/t
  2 Latao Reforcado    capa de aco, filete e colar de latao, faixa ambar                               8.192 FE/t
  3 Titanio Blindado   capa de titanio (Era 3), filete e colar de ceramica branca, faixa ciano        32.768 FE/t
  4 Supercondutor      capa preta, filete e faixa ciano acesos, colar branco com flange acesa       131.072 FE/t
Cada nivel: energy_cable[_tN] (emenda), _arm (ate outro cabo de energia) e _plug (conector na face da maquina).
Blockstate multipart: cada direcao vale none / cable / plug. Icone 16x16 desenhado a mao em cada material.

Uso: python tools/cabo_energia/gerar_cabo_energia.py
"""
import os
import sys

from PIL import Image

OUTDIR = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(OUTDIR, "..", "era3"))
from era3 import *  # noqa: E402,F401,F403  (paleta da Era 1 + titanio/ceramica/ciano da Era 3)

ARMS = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}

# capa, filete, colar, flange, faixa da emenda, (filete/faixa/flange acesos?)
TIERS = {
    1: dict(jacket="F", stripe="C", collar="B", flange="C", band="A", glow=False),
    2: dict(jacket="S", stripe="B", collar="B", flange="B", band="A", glow=False),
    3: dict(jacket="T", stripe="W", collar="W", flange="T", band="Q", glow=False),
    4: dict(jacket="K", stripe="Q", collar="W", flange="Q", band="Q", glow=True),
}


def suffix(tier):
    return "" if tier == 1 else f"_t{tier}"


def energy_cable(tier):
    t = TIERS[tier]
    name = "energy_cable" + suffix(tier)
    g = t["glow"]
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
    b = Model(1)
    b.part("emenda", t["jacket"], (5.5, 10.5), (5.5, 10.5), (5.5, 10.5), style="rivet")
    b.part("faixa", t["band"], (5, 11), (7.5, 8.5), (5, 11), style="glow", emissive=t["band"] == "Q")
    b.group = "arm"
    b.part("capa", t["jacket"], (6, 10), (6, 10), (0, 5.5), style="pipe")
    b.part("filete", t["stripe"], (7.5, 8.5), (10, 10.5), (0, 5.5), style="glow" if g else "coil", emissive=g)
    b.group = "plug"
    b.part("capa", t["jacket"], (6, 10), (6, 10), (2, 5.5), style="pipe")
    b.part("filete", t["stripe"], (7.5, 8.5), (10, 10.5), (2, 5.5), style="glow" if g else "coil", emissive=g)
    b.part("colar", t["collar"], (5, 11), (5, 11), (.5, 2), style="ring")
    b.part("flange", t["flange"], (5.5, 10.5), (5.5, 10.5), (0, .5), style="glow" if g else None, emissive=g)
    b.group = None
    export(name, b, vs, OUTDIR, None, render_type="minecraft:cutout")
    mp = [{"apply": {"model": f"modtek:block/{name}"}}]
    for dname, r in ARMS.items():
        mp.append({"when": {dname: "cable"}, "apply": dict({"model": f"modtek:block/{name}_arm"}, **r)})
        mp.append({"when": {dname: "plug"}, "apply": dict({"model": f"modtek:block/{name}_plug"}, **r)})
    write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"multipart": mp})
    write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + name}})
    return name


def icon(tier):
    """Pedaco de cabo na diagonal (16x16) com conectores nas pontas, nas cores do nivel."""
    t = TIERS[tier]
    J, St, Co, Fl = RAMP[t["jacket"]], RAMP[t["stripe"]], RAMP[t["collar"]], RAMP[t["flange"]]
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = im.load()
    out = (22, 24, 28, 255)
    for i in range(3, 13):                          # capa: diagonal de 3 px
        x, y = i, 15 - i
        p[x - 1, y] = J[3] + (255,)
        p[x, y] = J[2] + (255,)
        p[x, y + 1] = J[1] + (255,)
        p[x, y - 1] = J[4] + (255,)
    for i in range(4, 12, 2):                       # filete
        p[i, 15 - i] = St[3 if not t["glow"] else 4] + (255,)
    for (x0, y0) in ((0, 11), (11, 0)):             # conectores
        for y in range(y0, y0 + 5):
            for x in range(x0, x0 + 5):
                p[x, y] = (Co[3] if (x - x0) + (y - y0) < 4 else Co[1]) + (255,)
        p[x0 + 1, y0 + 1] = Co[4] + (255,)
    for (x, y) in ((0, 15), (1, 15), (0, 14), (15, 0), (15, 1), (14, 0)):
        p[x, y] = Fl[2 if not t["glow"] else 3] + (255,)
    src = im.copy().load()
    for y in range(16):
        for x in range(16):
            if src[x, y][3] == 0 and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and src[x + dx, y + dy][3]
                                         for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = out
    return im


def main():
    icons = []
    for tier in (1, 2, 3, 4):
        name = energy_cable(tier)
        ic = icon(tier)
        ic.save(os.path.join(ASSETS, "textures", "item", name + ".png"))
        icons.append(ic)
    sheet = Image.new("RGBA", (4 * 132, 132), (30, 33, 39, 255))
    for i, ic in enumerate(icons):
        sheet.alpha_composite(ic.resize((128, 128), Image.NEAREST), (2 + i * 132, 2))
    sheet.save(os.path.join(OUTDIR, "previa_icones.png"))
    old = os.path.join(OUTDIR, "previa_icone.png")
    if os.path.exists(old):
        os.remove(old)
    print("ok: energy_cable (4 niveis)")


if __name__ == "__main__":
    main()
