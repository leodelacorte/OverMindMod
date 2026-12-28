"""
Fase 5, Pilar 1 (Fotonica): arte e dados. Prisma Giratorio (cristal = parcial animado), Tear de Luz (estado aceso),
Luz Solida (solida / esteira / espinhos), Manopla Prismatica, receitas, traducoes, sons e formas prontas para o
Tear na biblioteca de simulacao (cirurgias_e_poderes/).
Uso: python tools/fotonica/gerar_fotonica.py
"""
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era3"))
sys.path.insert(0, os.path.join(HERE, "..", "simulacoes"))
from era3 import *  # noqa: E402,F401,F403
from PIL import Image  # noqa: E402

VIO = [(60, 24, 110), (100, 50, 170), (160, 100, 240), (200, 160, 255), (236, 222, 255)]
OURO = [(110, 78, 28), (160, 122, 46), (222, 178, 74), (236, 206, 140), (250, 236, 200)]
RAMP["L"] = VIO
RAMP["G"] = OURO
D = os.path.join(ROOT, "src", "main", "resources", "data")


def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(obj, fh, indent=1, ensure_ascii=False)


def prism():
    vs = base_views((0, 4), 71)
    for k in ("front", "back", "end_l", "end_r"):
        slots(vs[k], 2, 14, .8, 3.2, step=1.2, glow=False)
    b = Model(1)
    b.body("base", (1, 15), (0, 4), (1, 15), mat="T")
    b.part("aro", "G", (2, 14), (4, 5), (2, 14), style="rivet")
    for x, z in ((2.5, 2.5), (12.5, 2.5), (2.5, 12.5), (12.5, 12.5)):       # garras que seguram o cristal
        b.part("garra", "T", (x, x + 1), (5, 10), (z, z + 1))
    b.group = "crystal"
    rot = ("y", 45, (8, 8, 8))                                               # facetas na diagonal
    for y0, y1, w in ((5, 6.5, 1), (6.5, 8, 2), (8, 10.5, 2.5), (10.5, 12.5, 2), (12.5, 14, 1.5), (14, 15.5, .5)):
        b.part("cristal", "L", (8 - w, 8 + w), (y0, y1), (8 - w, 8 + w), style="glow", emissive=True, rot=rot)
    b.part("nucleo", "G", (7.5, 8.5), (7, 13), (7.5, 8.5), style="glow", emissive=True)
    b.group = None
    run("photon_prism", b, vs, ref("rack_servidor_ref.jpeg"), "photon_prism")
    with open(os.path.join(ASSETS, "blockstates", "photon_prism.json"), "w", newline="\n") as fh:
        json.dump({"variants": {"": {"model": "modtek:block/photon_prism"}}}, fh, indent=1)


def loom():
    familia("avancada")
    vs = base_views((.5, 9), 81)
    top = vs["top"]
    circle_px(top, 8, 8, 5.5, K3[1])
    circle_px(top, 8, 8, 5.5, OURO[2], ring=.5)
    for k in ("front", "back", "end_l", "end_r"):
        slots(vs[k], 2.5, 13.5, 2, 7.5, step=1.5, glow=False)
    b = Model(1)
    b.body("corpo", (.5, 15.5), (0, 9), (.5, 15.5), mat="T")
    b.part("anel", "G", (3, 13), (9, 10), (3, 13), style="rivet")
    b.part("emissor", "T", (5, 11), (10, 11.5), (5, 11))
    b.part("seta", "G", (7, 9), (2, 7), (0, .5))                          # frente = sentido da esteira
    b.group = "@off"
    b.part("lente", "K", (6, 10), (11.5, 12.5), (6, 10), style="hole")
    b.group = "@on"
    b.part("lente", "L", (6, 10), (11.5, 12.5), (6, 10), style="glow", emissive=True)
    b.part("feixe", "L", (7.5, 8.5), (12.5, 16), (7.5, 8.5), style="glow", emissive=True)
    b.group = None
    caps_white(b, lo=0, hi=13, y_lo=0, y_hi=6)
    run("light_loom", b, vs, ref("rack_servidor_ref.jpeg"), "light_loom",
        extra_props={"active": ["false", "true"]}, state_models={"active=true": "on"})


def light_textures():
    t = os.path.join(ASSETS, "textures", "block")

    def base(alpha=150):
        im = Image.new("RGBA", (32, 32))
        for y in range(32):
            for x in range(32):
                im.putpixel((x, y), VIO[2] + (alpha,))
        for k in range(32):                                    # malha geometrica dourada (hexagonos/diagonais)
            for x, y in ((k, 0), (k, 31), (0, k), (31, k), (k, k), (31 - k, k)):
                im.putpixel((x, y), OURO[3] + (230,))
        for x, y in ((15, 15), (16, 15), (15, 16), (16, 16)):
            im.putpixel((x, y), OURO[4] + (255,))
        return im
    base().save(os.path.join(t, "solid_light.png"))
    flow = base(130)
    for row in range(3, 26, 8):                                # setas para o norte (topo da textura)
        for k in range(5):
            for x in (15 - k, 16 + k):
                flow.putpixel((x, row + k), VIO[4] + (255,))
    flow.save(os.path.join(t, "solid_light_flow.png"))
    sp = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    for cx in (6, 16, 26):
        h = 26 if cx == 16 else 18
        for y in range(h):
            w = max(0, int((y / h) * 3))
            for x in range(cx - w, cx + w + 1):
                sp.putpixel((x, 31 - h + y), (VIO[3] if x < cx else VIO[2]) + (235,))
        sp.putpixel((cx, 31 - h), OURO[4] + (255,))
    sp.save(os.path.join(t, "solid_light_spike.png"))
    m = os.path.join(ASSETS, "models", "block")
    wj(os.path.join(m, "solid_light.json"), {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                                              "textures": {"all": "modtek:block/solid_light"}})
    wj(os.path.join(m, "solid_light_flow.json"), {"parent": "minecraft:block/cube_bottom_top", "render_type": "minecraft:translucent",
        "textures": {"top": "modtek:block/solid_light_flow", "bottom": "modtek:block/solid_light", "side": "modtek:block/solid_light"}})
    wj(os.path.join(m, "solid_light_spike.json"), {"parent": "minecraft:block/cross", "render_type": "minecraft:translucent",
                                                    "textures": {"cross": "modtek:block/solid_light_spike"}})
    var = {"kind=solid": {"model": "modtek:block/solid_light"}, "kind=spike": {"model": "modtek:block/solid_light_spike"}}
    for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        e = {"model": "modtek:block/solid_light_flow"}
        if y:
            e["y"] = y
        var["kind=flow_" + d] = e
    wj(os.path.join(ASSETS, "blockstates", "solid_light.json"), {"variants": var})


def gauntlet():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    T = [(56, 62, 72), (76, 84, 96), (100, 109, 122)]
    for y in range(6, 15):
        for x in range(3, 11):
            im.putpixel((x, y), T[1 + (x + y) % 2] + (255,))
    for x in range(3, 11):
        im.putpixel((x, 14), T[0] + (255,))
    for k, x in enumerate((4, 6, 8, 10)):                       # dedos
        for y in range(3 + (k % 2), 6):
            im.putpixel((x, y), T[2] + (255,))
    for x, y, c in ((12, 4, VIO[3]), (13, 3, VIO[4]), (12, 5, VIO[2]), (11, 4, VIO[2]), (13, 5, OURO[3]), (7, 9, VIO[3]), (6, 10, OURO[3])):
        im.putpixel((x, y), c + (255,))
    im.save(os.path.join(ASSETS, "textures", "item", "prism_gauntlet.png"))
    wj(os.path.join(ASSETS, "models", "item", "prism_gauntlet.json"),
       {"parent": "minecraft:item/handheld", "textures": {"layer0": "modtek:item/prism_gauntlet"}})


def data():
    for name in ("photon_prism", "light_loom"):
        wj(os.path.join(D, "modtek", "loot_tables", "blocks", name + ".json"), {"type": "minecraft:block", "pools": [{
            "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": "modtek:" + name}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    tp = os.path.join(D, "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    tag = json.load(open(tp))
    for n in ("photon_prism", "light_loom"):
        if "modtek:" + n not in tag["values"]:
            tag["values"].append("modtek:" + n)
    wj(tp, tag)
    r = os.path.join(D, "modtek", "recipes", "fotonica")
    P = lambda i: {"item": "modtek:" + i}
    I = lambda i: {"item": "minecraft:" + i}
    def asm(name, pat, key):
        wj(os.path.join(r, name + ".json"), {"type": "modtek:assembly", "category": "misc", "pattern": pat, "key": key,
                                             "result": {"item": "modtek:" + name}})
    asm("photon_prism", [" A ", "AGA", "PBP"], {"A": I("amethyst_shard"), "G": I("glass"), "P": P("titanium_plate"), "B": P("bearing_ring")})
    asm("light_loom", ["PLP", "CDC", "PRP"], {"P": P("titanium_plate"), "L": I("redstone_lamp"), "C": P("circuit_die"),
                                              "D": I("diamond"), "R": I("redstone")})
    asm("prism_gauntlet", ["AGA", "PSP", " P "], {"A": I("amethyst_shard"), "G": I("glowstone_dust"), "P": P("titanium_plate"),
                                                 "S": P("photonic_chip")})
    # formas prontas para o Tear (biblioteca)
    import gerar_simulacoes as gs
    L = "modtek:solid_light"
    b = {(x, 0, z): L for x in range(10) for z in range(3)}
    gs.save("cirurgias_e_poderes", "ponte_de_luz", b, {"name": "Ponte de Luz (10x3)", "description": "Forma para o Tear de Luz: ponte reta.",
            "tags": ["luz", "fotonica", "ponte", "tear"], "notes": ["Ponha o Tear na borda; a ponte sai por cima dele."]})
    b = {(x, 0, z): L for x in range(7) for z in range(7)}
    gs.save("cirurgias_e_poderes", "plataforma_de_luz", b, {"name": "Plataforma de Luz (7x7)", "description": "Forma para o Tear de Luz: piso de obra ou de farm.",
            "tags": ["luz", "fotonica", "plataforma", "tear"], "notes": []})
    b = {(0, k, k): L for k in range(8)} | {(1, k, k): L for k in range(8)}
    gs.save("cirurgias_e_poderes", "escada_de_luz", b, {"name": "Escada de Luz (8 degraus)", "description": "Forma para o Tear de Luz: rampa de subida.",
            "tags": ["luz", "fotonica", "escada", "tear"], "notes": []})


def lang():
    add = {
        "block.modtek.solid_light": ("Luz Sólida", "Solid Light"),
        "block.modtek.photon_prism": ("Prisma Giratório", "Spinning Prism"),
        "block.modtek.light_loom": ("Tear de Luz", "Light Loom"),
        "item.modtek.prism_gauntlet": ("Manopla Prismática", "Prismatic Gauntlet"),
        "item.modtek.prism_gauntlet.mode.bridge": ("Modo: Ponte", "Mode: Bridge"),
        "item.modtek.prism_gauntlet.mode.wall": ("Modo: Parede", "Mode: Wall"),
        "item.modtek.prism_gauntlet.mode.platform": ("Modo: Plataforma", "Mode: Platform"),
        "item.modtek.prism_gauntlet.mode.spikes": ("Modo: Espinhos de Luz", "Mode: Light Spikes"),
        "tooltip.modtek.prism_gauntlet": ("Precisa do Chip Fotônico · %s de Sinal por bloco · agache + clique troca o modo",
                                          "Needs the Photonic Chip · %s Signal per block · sneak + click changes mode"),
        "message.modtek.gauntlet.no_chip": ("A Manopla precisa do Chip Fotônico ativo", "The Gauntlet needs an active Photonic Chip"),
        "message.modtek.gauntlet.no_signal": ("Sinal insuficiente: %s / %s", "Not enough Signal: %s / %s"),
        "message.modtek.prism": ("Fótons: %s / %s · captando %s/s", "Photons: %s / %s · capturing %s/s"),
        "message.modtek.loom.conveyor": ("Tear: modo ESTEIRA (empurra para a frente do tear)", "Loom: CONVEYOR mode (pushes toward the loom front)"),
        "message.modtek.loom.structure": ("Tear: modo ESTRUTURA", "Loom: STRUCTURE mode"),
        "message.modtek.loom.status.0": ("Tear tecendo: %s fótons/s", "Loom weaving: %s photons/s"),
        "message.modtek.loom.status.1": ("Tear: escolha uma forma na Biblioteca (clique)", "Loom: pick a shape in the Library (click)"),
        "message.modtek.loom.status.2": ("Tear: forma grande demais para a GPU da rede", "Loom: shape too big for the network GPU"),
        "message.modtek.loom.status.3": ("Tear: faltam fótons (precisa de %s/s) — ligue Prismas na mesma rede", "Loom: not enough photons (needs %s/s) — link Prisms to the same network"),
        "message.modtek.loom.status.4": ("Tear desligado: precisa de sinal de redstone", "Loom off: needs a redstone signal"),
        "message.modtek.sim.too_big": ("Grande demais para a GPU desta rede (máx. %s blocos)", "Too big for this network's GPU (max %s blocks)"),
        "hud.modtek.signal": ("SINAL %s", "SIGNAL %s"),
    }
    for lid, i in (("pt_br", 0), ("en_us", 1)):
        p = os.path.join(ASSETS, "lang", lid + ".json")
        d = json.load(open(p, encoding="utf-8"))
        for k, v in add.items():
            d[k] = v[i]
        with open(p, "w", encoding="utf-8", newline="\n") as fh:
            json.dump(d, fh, indent=2, ensure_ascii=False)
            fh.write("\n")


if __name__ == "__main__":
    prism()
    loom()
    light_textures()
    gauntlet()
    data()
    lang()
    print("ok")
