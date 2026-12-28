"""
Fase 5, Pilares 2 (Acustica & Cimatica) e 3 (Bobinas de Eco): modelos (Era 3), icones, receitas, loot, traducoes.
Uso: python tools/poderes/gerar_pilares_2_3.py
"""
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era3"))
from era3 import *  # noqa: E402,F401,F403
from PIL import Image  # noqa: E402

VIO = [(60, 24, 110), (100, 50, 170), (160, 100, 240), (200, 160, 255), (236, 222, 255)]
AMET = [(70, 40, 110), (110, 70, 170), (154, 108, 220), (196, 160, 245), (232, 214, 255)]
RAMP["L"] = VIO
RAMP["X"] = AMET
D = os.path.join(ROOT, "src", "main", "resources", "data")


def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(obj, fh, indent=1, ensure_ascii=False)


# ------------------------------------------------------------------ modelos
def hammer():
    """Torre de forja: o peso cai entre duas guias altas e bate na bigorna, a vista dos quatro lados."""
    familia("mecanica")
    vs = make_views(1)
    for i, (k, v) in enumerate(vs.items()):
        v.fill(0, 16, 0, 16, DARK)
        if k == "top":
            v.bevel(.5, 15.5, .5, 15.5, F)
            v.bevel(2, 14, 2, 14, M)
            v.streaks(2, 14, 2, 14, M, 3)
            continue
        v.bevel(.5, 15.5, 0, 8, F)
        v.bevel(2, 14, 2, 6.5, M)
        v.streaks(2, 14, 2, 6.5, M, i)
    b = Model(1)
    b.body("base", (.5, 15.5), (0, 3), (.5, 15.5), mat="F")
    b.body("base", (1.5, 14.5), (3, 8), (1.5, 14.5), mat="F")
    b.part("bigorna", "S", (3, 13), (8, 9.5), (4.5, 11.5), style="rivet")
    b.part("bigorna_ponta", "S", (1.5, 3), (8.5, 9.5), (6.5, 9.5))
    b.part("cristal", "X", (6, 10), (9.5, 10.5), (6, 10), style="glow", emissive=True)       # cristal ressonador
    for x in (1, 13):                                                                          # torres-guia
        b.part("guia", "F", (x, x + 2), (8, 24), (6.5, 9.5), style="rivet")
        b.part("sapata", "B", (x - .5, x + 2.5), (8, 9.5), (6, 10))
        b.part("trilho", "S", (x + 2, x + 2.5) if x < 8 else (x - .5, x), (9.5, 23), (7.5, 8.5))
    b.part("travessa", "M", (.5, 15.5), (23, 26), (6, 10), style="rivet")
    b.part("travessa_aro", "B", (0, 16), (24, 25), (5.5, 10.5))
    b.part("motor", "C", (5.5, 10.5), (26, 28), (6.5, 9.5), style="fins")
    b.group = "head"
    b.part("cabeca", "S", (4, 12), (10.5, 12), (5, 11), style="rivet")
    b.part("cabeca", "F", (3.5, 12.5), (12, 16), (4.5, 11.5), style="rivet")
    b.part("cabeca_aro", "B", (3, 13), (13.5, 14.5), (4, 12))
    b.part("haste", "S", (7, 9), (16, 23), (7, 9), style="pipe")
    b.group = None
    run("resonant_hammer", b, vs, ref("rack_servidor_ref.jpeg"), "resonant_hammer", extra_props={"running": ["false", "true"]})


def bell():
    familia("avancada")
    vs = base_views((0, 3), 95)
    b = Model(1)
    b.body("base", (3, 13), (0, 3), (3, 13), mat="T")
    b.part("haste", "S", (7.5, 8.5), (3, 14), (7.5, 8.5))
    b.part("travessa", "S", (4, 12), (13, 14), (7.5, 8.5))
    for y0, w in ((5, 3.5), (7, 3), (9, 2.5), (11, 1.5)):                                       # sino de cristal
        b.part("sino", "X", (8 - w, 8 + w), (y0, y0 + 2), (8 - w, 8 + w), style="glow", emissive=True)
    b.part("badalo", "T", (7.5, 8.5), (4, 5), (7.5, 8.5))
    run("resonant_bell", b, vs, ref("rack_servidor_ref.jpeg"), "resonant_bell")
    wj(os.path.join(ASSETS, "blockstates", "resonant_bell.json"), {"variants": {"": {"model": "modtek:block/resonant_bell"}}})


def coil():
    familia("avancada")
    vs = base_views((0, 4), 97)
    for k in ("front", "back", "end_l", "end_r"):
        slots(vs[k], 2, 14, .8, 3.2, step=1.2, glow=True)
    b = Model(1)
    b.body("base", (1, 15), (0, 4), (1, 15), mat="T")
    for y0 in (4, 6, 8, 10):                                                                    # bobina enrolada
        b.part("espira", "C", (3, 13), (y0, y0 + 1.5), (3, 13), style="pipe")
        b.part("isolante", "K", (3.5, 12.5), (y0 + 1.5, y0 + 2), (3.5, 12.5))
    b.part("disco", "L", (5, 11), (12, 13), (5, 11), style="glow", emissive=True)              # disco de cristal
    b.part("eixo", "S", (7.5, 8.5), (12, 14), (7.5, 8.5))
    run("echo_coil", b, vs, ref("rack_servidor_ref.jpeg"), "echo_coil")
    wj(os.path.join(ASSETS, "blockstates", "echo_coil.json"), {"variants": {"": {"model": "modtek:block/echo_coil"}}})


# ------------------------------------------------------------------ icones
def icon(name, pixels, handheld=False):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for (x, y), c in pixels.items():
        if 0 <= x < 16 and 0 <= y < 16:
            im.putpixel((x, y), tuple(c) + (255,))
    im.save(os.path.join(ASSETS, "textures", "item", name + ".png"))
    wj(os.path.join(ASSETS, "models", "item", name + ".json"),
       {"parent": "minecraft:item/handheld" if handheld else "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + name}})


def icons():
    S = [(70, 78, 90), (104, 113, 124), (141, 150, 160), (188, 196, 204)]
    fork = {}
    for y in range(9, 15):                                     # cabo
        fork[(7, y)] = S[1]
        fork[(8, y)] = S[2]
    for y in range(2, 9):                                      # 2 dentes
        fork[(5, y)] = S[3]
        fork[(6, y)] = S[1]
        fork[(9, y)] = S[3]
        fork[(10, y)] = S[1]
    for x in range(5, 11):
        fork[(x, 9)] = S[2]
    for x, y in ((3, 3), (12, 4), (3, 6), (12, 7)):            # ondas
        fork[(x, y)] = AMET[3]
    icon("tuning_fork", fork, True)
    cr = {}
    for y in range(3, 14):
        w = 3 - abs(y - 8) // 2
        for x in range(8 - w, 9 + w):
            cr[(x, y)] = AMET[4] if x < 8 else AMET[2] if x == 8 else AMET[1]
    icon("resonator_crystal", cr)
    dust_colors = {"iron_dust": (200, 200, 205), "gold_dust": (240, 200, 70), "copper_dust": (210, 120, 70),
                   "zinc_dust": (176, 196, 200), "tin_dust": (214, 214, 222), "titanium_dust": (226, 230, 240),
                   "rock_grit": (128, 124, 120)}
    for name, c in dust_colors.items():
        px = {}
        for y in range(7, 14):
            w = (y - 6) if y < 11 else 4
            for x in range(8 - w, 8 + w):
                k = (x * 7 + y * 13) % 5
                px[(x, y)] = tuple(max(0, min(255, v + (k - 2) * 14)) for v in c)
        icon(name, px)
    disc = {}
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + .5 - 8, y + .5 - 8)
            if d <= 7:
                disc[(x, y)] = VIO[1] if d > 6 else VIO[3] if (int(d * 2) % 2) else VIO[2]
                if d < 1.5:
                    disc[(x, y)] = (20, 16, 30)
    icon("echo_disc", disc)
    reel = {}
    for y in range(3, 13):
        for x in range(4, 12):
            reel[(x, y)] = VIO[2] if 5 <= x <= 10 and 4 <= y <= 11 else S[1]
    for x in range(3, 13):
        reel[(x, 2)] = S[2]
        reel[(x, 13)] = S[0]
    for y in range(4, 12, 2):
        for x in range(5, 11):
            reel[(x, y)] = VIO[4]
    icon("echo_reel", reel, True)


# ------------------------------------------------------------------ dados
def data():
    for name in ("resonant_hammer", "resonant_bell", "echo_coil"):
        wj(os.path.join(D, "modtek", "loot_tables", "blocks", name + ".json"), {"type": "minecraft:block", "pools": [{
            "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": "modtek:" + name}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    tp = os.path.join(D, "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    tag = json.load(open(tp))
    for n in ("resonant_hammer", "resonant_bell", "echo_coil"):
        if "modtek:" + n not in tag["values"]:
            tag["values"].append("modtek:" + n)
    wj(tp, tag)
    R = os.path.join(D, "modtek", "recipes", "poderes")
    P = lambda i: {"item": "modtek:" + i}
    I = lambda i: {"item": "minecraft:" + i}
    T = lambda t: {"tag": t}
    def asm(name, pat, key, n=1):
        wj(os.path.join(R, name + ".json"), {"type": "modtek:assembly", "category": "misc", "pattern": pat, "key": key,
                                             "result": {"item": "modtek:" + name, "count": n}})
    asm("resonant_hammer", ["PHP", "BXB", "PRP"], {"P": P("steel_plate"), "H": P("hardened_shaft"), "B": P("bearing_ring"),
                                                    "X": I("amethyst_block"), "R": I("redstone")})
    asm("resonant_bell", [" S ", "AAA", "PCP"], {"S": P("precision_shaft"), "A": I("amethyst_shard"), "P": P("brass_plate"), "C": P("circuit_die")})
    asm("tuning_fork", ["A A", "SCS", " S "], {"A": I("amethyst_shard"), "S": P("steel_plate"), "C": P("cymatic_chip")})
    asm("resonator_crystal", [" A ", "AQA", " A "], {"A": I("amethyst_shard"), "Q": I("quartz")}, 2)
    asm("echo_coil", ["CDC", "WMW", "PPP"], {"C": P("copper_contact_strip"), "D": I("echo_shard"), "W": I("copper_block"),
                                             "M": P("motherboard_base"), "P": P("titanium_plate")})
    asm("echo_disc", [" A ", "AEA", " A "], {"A": I("amethyst_shard"), "E": I("echo_shard")})
    asm("echo_reel", ["PDP", "SCS", "PDP"], {"P": P("titanium_plate"), "D": P("echo_disc"), "S": P("precision_shaft"), "C": P("echo_chip")})
    G = "modtek:rock_grit"
    crush = [("raw_iron", I("raw_iron"), "iron_dust", 2), ("iron_ore", T("forge:ores/iron"), "iron_dust", 2),
             ("raw_gold", I("raw_gold"), "gold_dust", 2), ("gold_ore", T("forge:ores/gold"), "gold_dust", 2),
             ("raw_copper", I("raw_copper"), "copper_dust", 2), ("copper_ore", T("forge:ores/copper"), "copper_dust", 4),
             ("zinc_ore", P("zinc_ore"), "zinc_dust", 2), ("tin_ore", P("tin_ore"), "tin_dust", 2),
             ("titanium_ore", P("deepslate_titanium_ore"), "titanium_dust", 2)]
    for name, inp, out, n in crush:
        wj(os.path.join(D, "modtek", "recipes", "resonant_crushing", name + ".json"), {
            "type": "modtek:resonant_crushing", "input": inp, "count": 1, "profile": "crush", "tier": 1, "time": 4,
            "result": {"item": "modtek:" + out, "count": n}, "byproduct": {"item": G}, "chance": 0.3})
    ingots = {"iron_dust": "minecraft:iron_ingot", "gold_dust": "minecraft:gold_ingot", "copper_dust": "minecraft:copper_ingot",
              "zinc_dust": "modtek:zinc_ingot", "tin_dust": "modtek:tin_ingot", "titanium_dust": "modtek:titanium_ingot"}
    for dust, ingot in ingots.items():
        for kind, t in (("smelting", 200), ("blasting", 100)):
            wj(os.path.join(D, "modtek", "recipes", "poderes", f"{kind}_{dust}.json"), {"type": "minecraft:" + kind,
               "ingredient": P(dust), "result": ingot, "experience": 0.5, "cookingtime": t})
    wj(os.path.join(R, "gravel_from_grit.json"), {"type": "minecraft:crafting_shapeless", "category": "misc",
       "ingredients": [P("rock_grit")] * 4, "result": {"item": "minecraft:gravel"}})


def lang():
    add = {
        "block.modtek.resonant_hammer": ("Martelo Ressonante", "Resonant Hammer"),
        "block.modtek.resonant_bell": ("Sino Debulhador", "Threshing Bell"),
        "block.modtek.echo_coil": ("Bobina de Eco", "Echo Coil"),
        "item.modtek.tuning_fork": ("Diapasão Portátil", "Portable Tuning Fork"),
        "item.modtek.resonator_crystal": ("Cristal Ressonador", "Resonator Crystal"),
        "item.modtek.iron_dust": ("Pó de Ferro", "Iron Dust"), "item.modtek.gold_dust": ("Pó de Ouro", "Gold Dust"),
        "item.modtek.copper_dust": ("Pó de Cobre", "Copper Dust"), "item.modtek.zinc_dust": ("Pó de Zinco", "Zinc Dust"),
        "item.modtek.tin_dust": ("Pó de Estanho", "Tin Dust"), "item.modtek.titanium_dust": ("Pó de Titânio", "Titanium Dust"),
        "item.modtek.rock_grit": ("Cascalho de Rocha", "Rock Grit"),
        "item.modtek.echo_disc": ("Disco de Cristal", "Crystal Disc"),
        "item.modtek.echo_reel": ("Carretel Pessoal", "Personal Reel"),
        "item.modtek.tuning_fork.mode.scan": ("Modo: Escanear", "Mode: Scan"),
        "item.modtek.tuning_fork.mode.loosen": ("Modo: Soltar minério", "Mode: Loosen ore"),
        "item.modtek.tuning_fork.mode.wave": ("Modo: Onda geométrica", "Mode: Geometric wave"),
        "item.modtek.tuning_fork.mode.counter": ("Modo: Contra-frequência", "Mode: Counter-frequency"),
        "item.modtek.echo_reel.mode.impact": ("Modo: Guardar impacto", "Mode: Store impact"),
        "item.modtek.echo_reel.mode.mark": ("Modo: Marco de memória", "Mode: Memory mark"),
        "tooltip.modtek.tuning_fork.tuned": ("Afinado em %s (%s Hz)", "Tuned to %s (%s Hz)"),
        "tooltip.modtek.tuning_fork.help": ("Agache + clique num bloco/mob: afinar · agache + clique no ar: modo · Chip Cimático",
                                            "Sneak + click a block/mob: tune · sneak + click air: mode · Cymatic Chip"),
        "tooltip.modtek.shaping_tool.resonant_hammer": ("Cristal do Martelo Ressonante · nível %s", "Resonant Hammer crystal · tier %s"),
        "tooltip.modtek.echo.disc": ("Gravação: %s s · %s ações", "Recording: %s s · %s actions"),
        "tooltip.modtek.echo.recording": ("● GRAVANDO: %s s · %s ações", "● RECORDING: %s s · %s actions"),
        "tooltip.modtek.echo.help": ("Agache + clique: gravar/parar (30 s) · clique numa Bobina de Eco: tocar",
                                     "Sneak + click: record/stop (30 s) · click an Echo Coil: play"),
        "tooltip.modtek.echo_reel": ("Chip de Eco · agache + clique: troca o modo", "Echo Chip · sneak + click: change mode"),
        "message.modtek.fork.tuned": ("Diapasão afinado em %s: %s", "Tuning fork tuned to %s: %s"),
        "message.modtek.fork.no_chip": ("O Diapasão precisa do Chip Cimático ativo", "The Tuning Fork needs an active Cymatic Chip"),
        "message.modtek.fork.untuned": ("Afine primeiro: agache + clique num bloco ou mob", "Tune first: sneak + click a block or mob"),
        "message.modtek.fork.scan": ("Ressonância: %s blocos num raio de %s", "Resonance: %s blocks within %s"),
        "message.modtek.fork.nothing": ("Nada vibra nessa frequência aqui", "Nothing resonates at this frequency here"),
        "message.modtek.fork.loosen_hint": ("Modo Soltar: clique num bloco perto do minério", "Loosen mode: click a block near the ore"),
        "message.modtek.fork.counter": ("Contra-frequência ativa contra %s (8 s)", "Counter-frequency active vs %s (8 s)"),
        "message.modtek.bell.tuned": ("Sino afinado em %s", "Bell tuned to %s"),
        "message.modtek.bell.untuned": ("Sino sem frequência: clique com o Diapasão afinado numa planta", "Bell untuned: click with a Tuning Fork tuned to a crop"),
        "message.modtek.bell.status": ("Sino em %s · %s colheitas", "Bell at %s · %s harvests"),
        "message.modtek.echo.rec": ("Gravando o Eco… (%s s, %s ações)", "Recording the Echo… (%s s, %s actions)"),
        "message.modtek.echo.stop": ("Eco gravado: %s s, %s ações", "Echo recorded: %s s, %s actions"),
        "message.modtek.echo.full": ("Disco cheio (30 s): gravação parada", "Disc full (30 s): recording stopped"),
        "message.modtek.coil.cant": ("A bobina já tem disco, ou o disco está vazio/gravando", "The coil already has a disc, or the disc is empty/recording"),
        "message.modtek.coil.status.0": ("Eco tocando: %s s · %s ações", "Echo playing: %s s · %s actions"),
        "message.modtek.coil.status.1": ("Bobina sem disco gravado", "Coil without a recorded disc"),
        "message.modtek.coil.status.2": ("Sem RAM livre no Data-Center (16 GB por Eco)", "No free RAM in the Data Center (16 GB per Echo)"),
        "message.modtek.coil.status.3": ("Ligue a bobina por cabo a um Data-Center", "Link the coil to a Data Center by cable"),
        "message.modtek.reel.no_chip": ("O Carretel precisa do Chip de Eco ativo", "The Reel needs an active Echo Chip"),
        "message.modtek.reel.armed": ("Impacto armado: o próximo golpe forte será guardado", "Impact armed: the next strong hit will be stored"),
        "message.modtek.reel.stored": ("Impacto guardado: %s de dano", "Impact stored: %s damage"),
        "message.modtek.reel.marked": ("Marco de memória gravado aqui", "Memory mark recorded here"),
        "message.modtek.reel.other_dim": ("O marco está em outra dimensão", "The mark is in another dimension"),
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
    hammer()
    bell()
    coil()
    icons()
    data()
    lang()
    print("ok")
