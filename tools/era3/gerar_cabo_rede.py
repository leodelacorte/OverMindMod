"""
Cabos de dados da Era 3 em 4 niveis, pelo metodo da Bancada (tools/era3/era3.py):

Cabo de Rede (NetworkCableBlock; ids network_cable, network_cable_t2..t4)
  Cat5e azul, Cat6 verde, Cat7 Blindado amarelo (bota com anel de aco), Cat8 roxo (bota e plugue grafite)
  network_cable[_tN]           nucleo fino (2x2 px, emenda continua em linha reta)
  ..._arm / ..._plug           braco ate outro cabo / ate uma maquina (bota + plugue RJ45 com contatos e trava)
  ..._arm_on / ..._plug_on     acesos com trafego (ACTIVE): faixa ciano de dados e LED verde no plugue
  Blockstate multipart: cada direcao vale none / cable / plug.

Fibra Optica (FiberOpticCableBlock; ids fiber_optic_cable, fiber_optic_cable_t2..t4)
  Multimodo laranja, Monomodo amarela, DWDM ciano, Quantica violeta (cores das fibras de verdade; a Quantica
  ganha um segundo anel). Nucleo de titanio com anel aceso + braco de fibra acesa com colar. Blockstate com
  bracos booleanos.

Icones 32x32 desenhados a mao em cada cor. Roda depois de tools/era3/gerar_blocos_pc_ia.py e de
tools/itens_era3/gerar_icones_hardware.py (gerar_datacenter.py chama este por ultimo).

Uso: python tools/era3/gerar_cabo_rede.py
"""
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from era3 import *  # noqa: E402,F401,F403

ARMS = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
OUT = (22, 26, 32, 255)


def ramp(c):
    """Rampa de 5 tons a partir da cor do meio."""
    return [mix(c, (10, 12, 16), .62), mix(c, (10, 12, 16), .35), c, mix(c, WH, .3), mix(c, WH, .62)]


# capa do Cabo de Rede por nivel
CAT = {1: ramp((40, 92, 172)), 2: ramp((46, 150, 78)), 3: ramp((214, 178, 40)), 4: ramp((126, 64, 178))}
# luz da fibra por nivel
FIBER = {1: ramp((246, 128, 32)), 2: ramp((238, 214, 52)), 3: RAMP["Q"], 4: ramp((178, 92, 246))}


def suffix(tier):
    return "" if tier == 1 else f"_t{tier}"


# ============================================================================================
# Cabo de Rede
# ============================================================================================
def network_cable(tier):
    name = "network_cable" + suffix(tier)
    RAMP["N"] = CAT[tier]
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
    b = Model(1)
    b.part("nucleo", "N", (7, 9), (7, 9), (7, 9), style="pipe")
    b.group = "arm"
    b.part("capa", "N", (7, 9), (7, 9), (0, 7), style="pipe")
    b.group = "plug"
    b.part("capa", "N", (7, 9), (7, 9), (4, 7), style="pipe")
    b.part("bota", "N" if tier < 4 else "K", (6.5, 9.5), (6.5, 9.5), (2.5, 4), style="ring")
    if tier == 3:                                                    # Cat7 blindado: anel de aco na bota
        b.part("blindagem", "S", (6.5, 9.5), (6.5, 9.5), (3.5, 4), style="ring")
    b.part("plugue", "W" if tier < 4 else "T", (6, 10), (6.5, 9.5), (0, 2.5), style="rivet")
    b.part("contatos", "B", (6.5, 9.5), (9.5, 10), (0, 1), style="slots")
    b.part("trava", "W" if tier < 4 else "T", (7, 9), (6, 6.5), (.5, 3))
    b.group = "arm_on"
    b.part("dados", "Q", (7.5, 8.5), (9, 9.5), (0, 7), style="glow", emissive=True)
    b.group = "plug_on"
    b.part("dados", "Q", (7.5, 8.5), (9, 9.5), (4, 7), style="glow", emissive=True)
    b.part("led", "V", (8.5, 9.5), (9.5, 10), (1.5, 2.5), style="glow", emissive=True)
    b.group = None
    here = os.path.join(HERE, "network_cable")
    os.makedirs(here, exist_ok=True)
    export(name, b, vs, here, None, render_type="minecraft:cutout")
    mp = [{"apply": {"model": f"modtek:block/{name}"}}]
    for dname, r in ARMS.items():
        mp.append({"when": {dname: "cable"}, "apply": dict({"model": f"modtek:block/{name}_arm"}, **r)})
        mp.append({"when": {dname: "plug"}, "apply": dict({"model": f"modtek:block/{name}_plug"}, **r)})
        mp.append({"when": {dname: "cable", "active": "true"}, "apply": dict({"model": f"modtek:block/{name}_arm_on"}, **r)})
        mp.append({"when": {dname: "plug", "active": "true"}, "apply": dict({"model": f"modtek:block/{name}_plug_on"}, **r)})
    write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"multipart": mp})
    write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + name}})
    return name


def network_icon(tier):
    """Laco de cabo (pixel art 32x32) na cor do nivel terminando num plugue RJ45 com contatos dourados."""
    N3 = CAT[tier]
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    for box in ([3, 6, 23, 24], [6, 9, 26, 27]):
        d.ellipse(box, outline=OUT, width=6)
    for box in ([4, 7, 22, 23], [7, 10, 25, 26]):
        d.ellipse(box, outline=N3[2] + (255,), width=2)
        d.arc(box, 200, 290, fill=N3[4] + (255,), width=1)
        d.arc(box, 20, 110, fill=N3[1] + (255,), width=1)
    for y in range(13, 19):
        d.rectangle([22, y, 26, y], fill=OUT)
        d.rectangle([23, y, 25, y], fill=N3[2] + (255,))
        im.putpixel((23, y), N3[4] + (255,))
    boot = N3 if tier < 4 else K3
    d.rectangle([21, 9, 27, 14], fill=OUT)
    d.rectangle([22, 10, 26, 13], fill=boot[1] + (255,))
    d.line([(22, 10), (22, 13)], fill=boot[3] + (255,))
    if tier == 3:
        d.line([(22, 12), (26, 12)], fill=S[3] + (255,))
    body, shade = ((206, 218, 226), (176, 190, 200)) if tier < 4 else (T3[3], T3[1])
    d.rectangle([19, 0, 29, 10], fill=OUT)
    d.rectangle([20, 1, 28, 9], fill=body + (255,))
    d.rectangle([20, 6, 28, 9], fill=shade + (255,))
    for x in range(21, 28, 2):
        d.line([(x, 1), (x, 3)], fill=(214, 176, 84, 255))
    d.line([(20, 1), (20, 8)], fill=(240, 246, 250, 255))
    d.rectangle([29, 3, 30, 7], fill=OUT)
    d.line([(29, 4), (29, 6)], fill=shade + (255,))
    return im


# ============================================================================================
# Fibra Optica
# ============================================================================================
def fiber_optic_cable(tier):
    name = "fiber_optic_cable" + suffix(tier)
    RAMP["L"] = FIBER[tier]
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
    b = Model(1)
    b.part("nucleo", "T", (5.5, 10.5), (5.5, 10.5), (5.5, 10.5), style="rivet")
    b.part("anel", "L", (5, 11), (7.5, 8.5), (5, 11), style="glow", emissive=True)
    if tier == 4:
        b.part("anel2", "L", (7.5, 8.5), (5, 11), (5, 11), style="glow", emissive=True)
    b.group = "arm"
    b.part("fibra", "L", (7, 9), (7, 9), (0, 5.5), style="pipe", emissive=True)
    b.part("colar", "S" if tier < 3 else "W", (6.5, 9.5), (6.5, 9.5), (3.5, 5.5), style="ring")
    b.part("ponta", "T", (6.5, 9.5), (6.5, 9.5), (0, .5))
    b.group = None
    here = os.path.join(HERE, "fiber_optic_cable")
    os.makedirs(here, exist_ok=True)
    export(name, b, vs, here, None, render_type="minecraft:cutout")
    mp = [{"apply": {"model": f"modtek:block/{name}"}}]
    for dname, r in ARMS.items():
        mp.append({"when": {dname: "true"}, "apply": dict({"model": f"modtek:block/{name}_arm"}, **r)})
    write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"multipart": mp})
    write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + name}})
    return name


def fiber_icon(tier):
    """Fibra acesa na diagonal (32x32) com os conectores de titanio nas pontas."""
    L = FIBER[tier]
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    pts = [(3, 27), (8, 22), (12, 20), (16, 15), (20, 12), (24, 8), (28, 4)]
    for a, c in zip(pts, pts[1:]):
        d.line([a, c], fill=L[1] + (255,), width=3)
        d.line([a, c], fill=L[3] + (255,), width=1)
    for (x0, y0) in ((1, 25), (26, 2)):
        d.rectangle([x0, y0, x0 + 4, y0 + 4], fill=T3[2] + (255,))
        d.line([(x0, y0), (x0 + 4, y0)], fill=T3[4] + (255,))
    im.putpixel((3, 27), L[4] + (255,))
    im.putpixel((28, 4), L[4] + (255,))
    if tier == 4:                                          # quantica: brilhos soltos em volta
        for (x, y) in ((10, 14), (21, 19), (15, 9), (6, 18)):
            im.putpixel((x, y), L[4] + (255,))
    return outline(im)


def outline(im):
    src = im.copy().load()
    p = im.load()
    W, H = im.size
    for y in range(H):
        for x in range(W):
            if src[x, y][3] == 0 and any(0 <= x + dx < W and 0 <= y + dy < H and src[x + dx, y + dy][3]
                                         for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = OUT
    return im


def main():
    icons = []
    for tier in (1, 2, 3, 4):
        for gen, icon in ((network_cable, network_icon), (fiber_optic_cable, fiber_icon)):
            name = gen(tier)
            ic = icon(tier)
            ic.save(os.path.join(ASSETS, "textures", "item", name + ".png"))
            icons.append(ic)
    sheet = Image.new("RGBA", (8 * 132, 132), (30, 33, 39, 255))
    for i, ic in enumerate(icons):
        sheet.alpha_composite(ic.resize((128, 128), Image.NEAREST), (2 + i * 132, 2))
    sheet.save(os.path.join(HERE, "network_cable", "previa_icones.png"))
    print("ok: network_cable + fiber_optic_cable (4 niveis)")


if __name__ == "__main__":
    main()
