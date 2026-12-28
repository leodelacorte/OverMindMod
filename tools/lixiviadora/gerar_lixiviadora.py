"""
Lixiviadora Acida (bloco da Era 3), concentrados de minerio, receitas da cadeia 4x, receitas extras do Torno, Corte,
Martelo e Forno, conquistas do caminho e textos. Uso: python tools/lixiviadora/gerar_lixiviadora.py
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era3"))
from era3 import *  # noqa: E402,F401,F403
from PIL import Image  # noqa: E402

RES_ = os.path.join(ROOT, "src", "main", "resources")
A_, D_ = os.path.join(RES_, "assets", "modtek"), os.path.join(RES_, "data", "modtek")
I = lambda i, n=1: {"item": i if ":" in i else "modtek:" + i, **({"count": n} if n > 1 else {})}
T = lambda t: {"tag": t}


def wj(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(o, f, indent=1, ensure_ascii=False)
        f.write("\n")


# ------------------------------------------------------------------ bloco: cuba com janela de acido e tampa aberta
def bloco():
    vs = base_views((.5, 15.5), 41)
    f, bk, top, el, er = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]
    for k, v in (("f", f), ("l", el), ("r", er)):
        inset(v, 1.5, 14.5, 1.5, 14.5, 42)
        v.bevel(3, 13, 4, 13, T3, inset=True)
    slots(bk, 2, 14, 2, 14, step=1.5, glow=False)
    inset(top, 2, 14, 2, 14, 43)
    b = Model(1)
    b.body("corpo", (.5, 15.5), (.5, 14), (.5, 15.5), mat="T")
    for x0, x1, z0, z1 in ((.5, 15.5, .5, 2.5), (.5, 15.5, 13.5, 15.5), (.5, 2.5, 2.5, 13.5), (13.5, 15.5, 2.5, 13.5)):   # borda da cuba
        b.part("borda", "W", (x0, x1), (14, 15.5), (z0, z1))
    b.part("acido", "V", (2.5, 13.5), (14, 14.75), (2.5, 13.5), style="glow", emissive=True)
    b.part("janela", "V", (4, 12), (5, 11), (0, .5), style="glow", emissive=True)
    for x in (6.5, 9.5):
        b.part("grade", "K", (x, x + .5), (5, 11), (-.25, 0))
    b.part("moldura", "W", (3, 13), (11, 12), (-.25, .5))
    b.part("moldura", "W", (3, 13), (4, 5), (-.25, .5))
    b.part("led", "Q", (6.5, 9.5), (2, 2.75), (0, .5), style="glow", emissive=True)
    run("leaching_vat", b, vs, ref("rack_servidor_ref.jpeg"), "leaching_vat")
    with open(os.path.join(A_, "blockstates", "leaching_vat.json"), "w", encoding="utf-8", newline="\n") as fh:
        json.dump({"variants": {"": {"model": "modtek:block/leaching_vat"}}}, fh, indent=1)


# ------------------------------------------------------------------ concentrados: cristal lapidado na cor do metal
METAIS = {"iron": (206, 196, 188), "gold": (250, 208, 70), "copper": (222, 122, 78), "zinc": (170, 196, 190), "tin": (190, 204, 220), "titanium": (150, 158, 178)}
NOMES = {"iron": ("Ferro", "Iron"), "gold": ("Ouro", "Gold"), "copper": ("Cobre", "Copper"), "zinc": ("Zinco", "Zinc"), "tin": ("Estanho", "Tin"), "titanium": ("Titânio", "Titanium")}
FORMA = [
    "................",
    "................",
    ".......ee.......",
    "......eabe......",
    "..ee.eaabbe.....",
    ".eabeeaabbe.....",
    ".eabbeaabbcee...",
    ".eabbeaabbceabe.",
    ".eabbeaabbceabbe",
    ".eabbeaabbceabbe",
    ".ebbceabbcceabce",
    "..ebceabbcceabce",
    "..ebcebbccdebbce",
    "...eeeebcddeeee.",
    "......eeeee.....",
    "................"]


def icones():
    prev = Image.new("RGBA", (6 * 100 + 8, 108), (30, 33, 39, 255))
    for i, (m, c) in enumerate(METAIS.items()):
        f = lambda k, add=0: tuple(max(0, min(255, int(v * k + add))) for v in c) + (255,)
        pal = {"a": f(1.08, 22), "b": f(1), "c": f(.78), "d": f(.6), "e": f(.34)}
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, row in enumerate(FORMA):
            for x, ch in enumerate(row):
                if ch != ".":
                    im.putpixel((x, y), pal[ch])
        im.save(os.path.join(A_, "textures", "item", m + "_concentrate.png"))
        wj(os.path.join(A_, "models", "item", m + "_concentrate.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"modtek:item/{m}_concentrate"}})
        prev.alpha_composite(im.resize((96, 96), Image.NEAREST), (6 + i * 100, 6))
    prev.save(os.path.join(HERE, "previa_concentrados.png"))


# ------------------------------------------------------------------ receitas
def receitas():
    r = os.path.join(D_, "recipes")
    ores = {"iron": ["minecraft:raw_iron"], "gold": ["minecraft:raw_gold"], "copper": ["minecraft:raw_copper"],
            "zinc": ["modtek:zinc_ore"], "tin": ["modtek:tin_ore"], "titanium": ["modtek:deepslate_titanium_ore"]}
    for m in METAIS:
        wj(os.path.join(r, "leaching", m + ".json"), {"type": "modtek:leaching", "input": [I(o) for o in ores[m]], "acid": 200, "result": I(m + "_concentrate", 2)})
        wj(os.path.join(r, "resonant_crushing", m + "_concentrate.json"), {"type": "modtek:resonant_crushing", "input": I(m + "_concentrate"), "count": 1,
           "profile": "crush", "tier": 1, "time": 4, "result": I(m + "_dust", 2)})

    def hammer(n, inp, out, k, t=3):
        wj(os.path.join(r, "resonant_crushing", n + ".json"), {"type": "modtek:resonant_crushing", "input": inp, "count": 1, "profile": "crush", "tier": 1, "time": t,
                                                              "result": I(out, k)})
    hammer("blaze_rod", I("minecraft:blaze_rod"), "minecraft:blaze_powder", 4)
    hammer("bone", I("minecraft:bone"), "minecraft:bone_meal", 5)
    hammer("cobblestone", I("minecraft:cobblestone"), "minecraft:gravel", 1, 2)
    hammer("gravel", I("minecraft:gravel"), "minecraft:sand", 1, 2)
    hammer("glowstone", I("minecraft:glowstone"), "minecraft:glowstone_dust", 4, 2)
    hammer("quartz_block", I("minecraft:quartz_block"), "minecraft:quartz", 4, 2)
    hammer("amethyst_block", I("minecraft:amethyst_block"), "minecraft:amethyst_shard", 4, 2)
    hammer("netherrack", I("minecraft:netherrack"), "modtek:rock_grit", 2, 2)

    def shape(kind, n, inp, prof, tier, t, out, k, by):
        wj(os.path.join(r, {"lathe": "lathe", "arc_cutting": "arc_cutting"}[kind], n + ".json"), {
            "type": "modtek:" + kind, "input": inp, "count": 1, "profile": prof, "tier": tier, "time": t, "result": I(out, k), "byproduct": I(by), "chance": .4})
    S, C = "metal_shavings", "metal_scrap"
    shape("lathe", "bearing_bronze", T("forge:ingots/bronze"), "bearing", 1, 8, "bearing_ring", 3, S)
    shape("lathe", "end_rods", I("minecraft:blaze_rod"), "pin", 2, 8, "minecraft:end_rod", 2, S)
    shape("arc_cutting", "iron_bars", I("minecraft:iron_block"), "strips", 1, 8, "minecraft:iron_bars", 32, C)
    shape("arc_cutting", "rails", I("steel_plate"), "strips", 1, 6, "minecraft:rail", 24, C)
    shape("arc_cutting", "iron_trapdoor", I("iron_plate"), "cabinet", 1, 5, "minecraft:iron_trapdoor", 1, C)
    shape("arc_cutting", "chain", I("iron_plate"), "perforated", 1, 5, "minecraft:chain", 3, C)

    def melt(n, ings, temp, t, mold, out, k):
        wj(os.path.join(r, "induction", n + ".json"), {"type": "modtek:induction_melting", "ingredients": [{**i, "count": c} for i, c in ings], "temperature": temp, "time": t,
                                                      "mold": mold, "result": {"item": out if ":" in out else "modtek:" + out, "count": k}})
    melt("brass_dust", [(I("copper_dust"), 2), (I("zinc_dust"), 1)], 930, 8, True, "brass_ingot", 3)
    melt("bronze_dust", [(I("copper_dust"), 2), (I("tin_dust"), 1)], 950, 8, True, "bronze_ingot", 3)
    melt("glass", [(I("minecraft:sand"), 4)], 1100, 8, False, "minecraft:glass", 4)
    melt("smooth_basalt", [(I("minecraft:basalt"), 4)], 1150, 8, False, "minecraft:smooth_basalt", 4)
    melt("magma", [(I("minecraft:netherrack"), 4)], 1000, 10, False, "minecraft:magma_block", 1)
    melt("tinted_glass", [(I("minecraft:glass"), 2), (I("minecraft:amethyst_shard"), 2)], 1050, 8, False, "minecraft:tinted_glass", 3)

    wj(os.path.join(r, "leaching_vat.json"), {"type": "modtek:assembly", "category": "misc", "pattern": ["GSG", "PTP", "BRB"],
       "key": {"G": I("borosilicate_glass"), "S": I("precision_shaft"), "P": I("steel_plate"), "T": I("fluid_tank"), "B": I("modtek:bronze_ingot"), "R": I("minecraft:redstone")},
       "result": {"item": "modtek:leaching_vat", "count": 1}})
    wj(os.path.join(D_, "loot_tables", "blocks", "leaching_vat.json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0,
       "entries": [{"type": "minecraft:item", "name": "modtek:leaching_vat"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


# ------------------------------------------------------------------ conquistas: o caminho do mod, um passo de cada vez
PASSOS = [  # id, pai, icone, titulo, descricao (pt, en)
    ("primeira_peca", "workbench", "cnc_lathe", ("Feito no Torno", "Turned on the Lathe"), ("Monte um Torno CNC: dele saem eixos, parafusos e rolamentos", "Build a CNC Lathe: it makes shafts, screws and bearings")),
    ("corte", "primeira_peca", "arc_cutter", ("Corte Limpo", "Clean Cut"), ("Monte a Câmara de Corte a Arco para cortar chapas em painéis e placas", "Build the Arc Cutter to cut plates into panels and boards")),
    ("martelo", "primeira_peca", "resonant_hammer", ("Minério em Dobro", "Double Ore"), ("Monte o Martelo Ressonante: cada minério vira 2 pós", "Build the Resonant Hammer: each ore becomes 2 dusts")),
    ("lixiviacao", "martelo", "leaching_vat", ("Química Pesada", "Heavy Chemistry"), ("Minério na Lixiviadora com ácido, depois no Martelo: 4 vezes mais metal", "Ore in the Leaching Vat with acid, then the Hammer: 4 times the metal")),
    ("modulos", "automacao_mecanica", "speed_upgrade", ("Sob Medida", "Tailored"), ("Faça um módulo de velocidade, eficiência ou alcance e ponha numa máquina", "Craft a speed, efficiency or range module and put it in a machine")),
    ("meus_projetos", "ai_online", "blueprint_scanner", ("Copiar e Colar", "Copy and Paste"), ("Faça o Scanner de Estrutura e salve uma construção sua na Biblioteca", "Craft the Structure Scanner and save one of your builds in the Library")),
    ("prisma", "pillar_chip", "photon_prism", ("Luz Engarrafada", "Bottled Light"), ("Monte um Prisma Giratório para guardar fótons", "Build a Spinning Prism to store photons")),
    ("eco", "pillar_chip", "echo_coil", ("Eu e Meu Eco", "Me and My Echo"), ("Monte uma Bobina de Eco e deixe uma gravação sua trabalhar", "Build an Echo Coil and let a recording of you do the work")),
]


def textos():
    L = {
        "block.modtek.leaching_vat": ("Lixiviadora Ácida", "Acid Leaching Vat"),
        "tooltip.modtek.leaching_vat": ("Minério + ácido industrial → 2 concentrados. No Martelo, cada um vira 2 pós (4× no total)", "Ore + industrial acid → 2 concentrates. In the Hammer each becomes 2 dusts (4× total)"),
        "tooltip.modtek.leaching_vat.use": ("Encoste numa Recicladora: o ácido gasto volta 90% limpo", "Put it next to a Recycler: spent acid comes back 90% clean"),
        "gui.modtek.machine.info.leaching_vat": ("Lixiviação: %s%%", "Leaching: %s%%"),
        "gui.modtek.machine.tank.leaching_vat.0": ("Ácido industrial: %s / %s mB", "Industrial acid: %s / %s mB"),
        "gui.modtek.machine.tank.leaching_vat.1": ("Ácido gasto: %s / %s mB", "Spent acid: %s / %s mB"),
        "jei.modtek.acid": ("Ácido: %s mB (sai gasto)", "Acid: %s mB (comes out spent)"),
    }
    for m, (p, e) in NOMES.items():
        L[f"item.modtek.{m}_concentrate"] = (f"Concentrado de {p}", f"{e} Concentrate")
    for pid, pai, icon, t, d in PASSOS:
        wj(os.path.join(D_, "advancements", pid + ".json"), {
            "parent": "modtek:" + pai, "display": {"icon": I(icon), "title": {"translate": f"advancement.modtek.{pid}.title"},
                                                  "description": {"translate": f"advancement.modtek.{pid}.desc"}, "frame": "task", "show_toast": True, "announce_to_chat": True},
            "criteria": {"has": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": ["modtek:" + icon]}]}}}})
        L[f"advancement.modtek.{pid}.title"], L[f"advancement.modtek.{pid}.desc"] = t, d
    for i, lang in enumerate(("pt_br", "en_us")):
        p = os.path.join(A_, "lang", lang + ".json")
        with open(p, encoding="utf-8") as f:
            o = json.load(f)
        o.update({k: v[i] for k, v in L.items()})
        with open(p, "w", encoding="utf-8", newline="\n") as f:
            json.dump(o, f, indent=2, ensure_ascii=False)
            f.write("\n")


if __name__ == "__main__":
    icones()
    receitas()
    textos()
    # o modelo do bloco agora sai de tools/automacao/gerar_automacao.py (bloco() ficou so como historico)
