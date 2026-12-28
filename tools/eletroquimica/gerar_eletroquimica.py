"""
Usina Eletroquimica (Era 2): texturas 32 px, modelos JSON, blockstates, loot tables, receitas e previa.
Mesma familia visual da Camara Supercritica (reaproveita as funcoes de tools/supercritico/gerar_supercritico.py):
ceramica branca, latao nas quinas, aco claro nas canaletas, vidro levemente esverdeado e acido esmeralda.

Uso: python tools/eletroquimica/gerar_eletroquimica.py
"""
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "supercritico"))
import gerar_supercritico as sc  # noqa: E402
from gerar_supercritico import (Tex, N, CER, BR, CU, ST, AMB, CYAN, CYAN_L, DARK, SCREEN, WH, mix,  # noqa: E402
                                ceramic_frame, fins, write_json, model, tex, ASSETS, DATA, RES)

ESM = (79, 227, 193)       # acido limpo (esmeralda/ciano)
ESM_D = (30, 140, 118)
GASTO = (181, 154, 46)     # acido gasto (amarelo turvo)


# ============================================================================================
# Texturas
# ============================================================================================
def tank_base_side():
    t = Tex()
    ceramic_frame(t, 3)
    for y0 in (8, 18):                                   # canaletas de aco
        t.bevel(4, y0, 28, y0 + 6, ST, inset=True)
        t.rect(5, y0 + 2, 27, y0 + 4, ST[0])
        t.rect(5, y0 + 3, 27, y0 + 4, ESM_D)              # filete de acido no fundo
    t.bevel(13, 6, 19, 26, BR, depth=1)                  # registro central de latao
    t.rect(15, 14, 17, 18, BR[0])
    t.corner_caps()
    return t.save("block", "ec_tank_side.png")


def tank_base_top():
    t = Tex()
    ceramic_frame(t, 3)
    t.bevel(5, 5, 27, 27, ST, inset=True)                # grelha de dreno
    for x in range(7, 26, 3):
        t.rect(x, 7, x + 1, 25, ST[0])
    t.corner_caps()
    return t.save("block", "ec_tank_top.png")


def glass():
    t = Tex()
    t.rect(0, 0, N, N, (205, 236, 228), 44)
    for k in range(-N, N, 11):
        for d in range(5):
            for w in range(2):
                t.px(k + 2 * d + 6 + w, 6 + 2 * d, WH, 115)
    t.rect(13, 22, 15, 24, WH, 100)
    for i in range(N):                                   # moldura de aco claro
        for j in range(2):
            t.px(i, j, ST[4] if j == 0 else ST[3])
            t.px(i, N - 1 - j, ST[2] if j == 0 else ST[3])
            t.px(j, i, ST[4] if j == 0 else ST[3])
            t.px(N - 1 - j, i, ST[2] if j == 0 else ST[3])
    t.corner_caps(4)
    for y in (10, 21):
        t.rivet(0, y, BR)
        t.rivet(N - 2, y, BR)
    return t.save("block", "ec_glass.png")


def rack_bottom():
    """Face de baixo do suporte (vista de dentro do tanque): barramento com as garras das placas."""
    t = Tex()
    t.bevel(0, 0, N, N, ST)
    t.bevel(0, 12, N, 20, CU)                            # barramento de cobre
    t.rect(0, 13, N, 14, CU[4])
    for x in range(3, N, 6):                             # garras
        t.bevel(x, 10, x + 3, 22, BR)
    return t.save("block", "ec_rack_bottom.png")


def rack_side():
    t = Tex()
    t.bevel(0, 0, N, N, CER)
    t.bevel(0, 10, N, 18, CU)
    t.rect(0, 11, N, 12, CU[4])
    for x in range(2, N, 6):
        t.rect(x, 18, x + 2, N, ST[1])                    # hastes descendo
        t.rect(x, 18, x + 1, N, ST[3])
    t.rivet(1, 3)
    t.rivet(N - 3, 3)
    return t.save("block", "ec_rack_side.png")


def rack_top():
    t = Tex()
    ceramic_frame(t, 3)
    t.bevel(4, 12, 28, 20, CU)
    t.bevel(13, 10, 19, 22, BR, depth=2)
    t.corner_caps()
    return t.save("block", "ec_rack_top.png")


def exhaust_top():
    t = Tex()
    ceramic_frame(t, 3)
    t.circle(16, 16, 11.5, ST[0])
    t.circle(16, 16, 10.5, ST[3], ring=1)
    for a in range(6):                                   # pas do exaustor
        ang = a * math.pi / 3
        for r in range(3, 10):
            x = 16 + math.cos(ang + r * 0.08) * r
            y = 16 + math.sin(ang + r * 0.08) * r
            t.px(int(x), int(y), ST[3])
            t.px(int(x) + 1, int(y), ST[2])
    t.circle(16, 16, 2.5, BR[3])
    t.corner_caps()
    return t.save("block", "ec_exhaust_top.png")


def exhaust_side():
    t = Tex()
    t.rect(0, 0, N, N, CER[2])
    fins(t, 0, 12)
    t.rect(0, 11, N, 12, ST[0])
    t.bevel(0, 12, N, N, CER)
    for y in (16, 20, 24):                               # venezianas
        t.rect(6, y, 26, y + 1, CER[0])
        t.rect(6, y + 1, 26, y + 2, CER[4])
    t.rect(0, 12, 4, N, BR[2])
    t.rect(N - 4, 12, N, N, BR[2])
    t.rect(0, 12, 4, 13, BR[4])
    t.rect(N - 4, 12, N, 13, BR[4])
    return t.save("block", "ec_exhaust_side.png")


def fluid_port(name, ring):
    t = Tex()
    ceramic_frame(t, 3)
    t.circle(16, 16, 11.5, BR[1])
    t.circle(16, 16, 10.5, BR[2])
    t.circle(16, 16, 10.5, BR[3], ring=1)
    t.circle(16, 16, 7.5, ring, ring=1.4)
    t.circle(16, 16, 6.1, DARK)
    t.circle(16, 16, 3, mix(ring, DARK, .55))
    for a in range(4):
        ang = math.pi / 4 + a * math.pi / 2
        t.rivet(round(16 + math.cos(ang) * 9) - 1, round(16 + math.sin(ang) * 9) - 1, ST)
    t.corner_caps()
    return t.save("block", name)


def energy_port():
    img = Image.open(os.path.join(ASSETS, "textures", "block", "sc_energy_port.png")).copy()
    img.save(os.path.join(ASSETS, "textures", "block", "ec_energy_port.png"))
    return img


def feeder_top():
    t = Tex()
    ceramic_frame(t, 2)
    for i in range(9):                                   # funil quadrado
        c = ST[3] if i < 3 else ST[2] if i < 6 else ST[1]
        t.rect(3 + i, 3 + i, N - 3 - i, N - 3 - i, c)
    t.rect(12, 12, 20, 20, DARK)
    t.rect(3, 3, N - 3, 4, ST[4])
    t.corner_caps()
    return t.save("block", "ec_feeder_top.png")


def feeder_side():
    t = Tex()
    ceramic_frame(t, 3)
    t.bevel(9, 4, 23, 28, ST)                            # calha de placas
    t.rect(12, 6, 20, 26, ST[0])
    for y in range(8, 25, 4):                            # placas empilhadas
        t.rect(13, y, 19, y + 2, (217, 128, 74) if (y // 4) % 2 else (169, 183, 194))
    t.corner_caps()
    return t.save("block", "ec_feeder_side.png")


def controller_front(on):
    t = Tex()
    ceramic_frame(t, 2)
    t.bevel(3, 3, 29, 23, CER, inset=True)
    t.rect(4, 4, 28, 22, SCREEN if on else (44, 50, 58))
    if on:
        t.rect(5, 5, 16, 15, (24, 52, 50))               # grafico esmeralda subindo
        pts = [(5, 13), (8, 11), (10, 12), (13, 8), (15, 6)]
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            for k in range(6):
                t.px(round(x0 + (x1 - x0) * k / 5), round(y0 + (y1 - y0) * k / 5), ESM)
        t.rect(18, 5, 27, 15, (30, 52, 62))              # segundo grafico ciano
        for x in range(18, 27):
            t.px(x, 10 + round(2 * math.sin(x * 1.3)), CYAN_L)
        t.rect(5, 17, 11, 18, AMB)
        t.rect(5, 19, 9, 20, AMB)
        for i, h in enumerate((3, 5, 4, 5)):
            t.rect(19 + i * 2, 21 - h, 20 + i * 2, 21, ESM if i % 2 else CYAN)
    else:
        t.rect(5, 5, 10, 6, (70, 78, 88))
        t.rect(5, 6, 7, 9, (70, 78, 88))
        t.rect(24, 18, 26, 20, (190, 50, 40))
    t.bevel(4, 24, 28, 29, CER)
    for i, c in enumerate(((77, 179, 90), AMB)):
        t.rect(6 + i * 6, 25, 10 + i * 6, 28, c if on else mix(c, CER[1], .6))
    t.rivet(23, 25)
    return t.save("block", "ec_controller_on.png" if on else "ec_controller_off.png")


def plate():
    """Placa de eletrodo (clara, tingida pela cor do metal no renderizador)."""
    t = Tex()
    for y in range(N):
        for x in range(N):
            v = 205 + (14 if (x * 7 + y * 3) % 11 < 2 else 0) - (12 if x % 9 == 0 else 0)
            t.px(x, y, (v, v, v))
    t.rect(0, 0, N, 1, (250, 250, 250))
    t.rect(0, N - 1, N, N, (150, 150, 150))
    return t.save("block", "ec_plate.png")


# ============================================================================================
# JSON
# ============================================================================================
SIMPLE = {
    "electrochem_tank_base": ("ec_tank_top", "ec_tank_side", "ec_tank_top"),
    "electrochem_fluid_in": ("ec_tank_top", "ec_fluid_in", "ec_tank_top"),
    "electrochem_fluid_out": ("ec_tank_top", "ec_fluid_out", "ec_tank_top"),
    "electrochem_energy_port": ("ec_tank_top", "ec_energy_port", "ec_tank_top"),
    "electrochem_electrode_rack": ("ec_rack_top", "ec_rack_side", "ec_rack_bottom"),
    "electrochem_exhaust": ("ec_exhaust_top", "ec_exhaust_side", "sc_radiator_bottom"),
    "electrochem_plate_feeder": ("ec_feeder_top", "ec_feeder_side", "sc_radiator_bottom"),
}
ALL = list(SIMPLE) + ["electrochem_glass", "electrochem_controller"]


def models():
    for name, (top, side, bottom) in SIMPLE.items():
        model(name, {"parent": "minecraft:block/cube_bottom_top",
                     "textures": {"top": tex(top), "side": tex(side), "bottom": tex(bottom)}})
    model("electrochem_glass", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                                "textures": {"all": tex("ec_glass")}})
    for suffix, front in (("", "ec_controller_off"), ("_on", "ec_controller_on")):
        model("electrochem_controller" + suffix, {"parent": "minecraft:block/orientable", "textures": {
            "top": tex("ec_tank_top"), "front": tex(front), "side": tex("sc_controller_side")}})


def blockstates():
    bs = os.path.join(ASSETS, "blockstates")
    for name in list(SIMPLE) + ["electrochem_glass"]:
        write_json(os.path.join(bs, name + ".json"), {"variants": {"": {"model": "modtek:block/" + name}}})
    variants = {}
    for facing, y in {"north": 0, "east": 90, "south": 180, "west": 270}.items():
        for formed in ("false", "true"):
            v = {"model": "modtek:block/electrochem_controller" + ("_on" if formed == "true" else "")}
            if y:
                v["y"] = y
            variants[f"facing={facing},formed={formed}"] = v
    write_json(os.path.join(bs, "electrochem_controller.json"), {"variants": variants})


def items_loot_tags():
    import json
    for name in ALL:
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "modtek:block/" + name})
        write_json(os.path.join(DATA, "loot_tables", "blocks", name + ".json"), {
            "type": "minecraft:block",
            "pools": [{"rolls": 1, "bonus_rolls": 0,
                       "entries": [{"type": "minecraft:item", "name": "modtek:" + name}],
                       "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    tag = os.path.join(RES, "data", "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    with open(tag, encoding="utf-8") as f:
        obj = json.load(f)
    for name in ALL:
        if name != "electrochem_glass" and "modtek:" + name not in obj["values"]:
            obj["values"].append("modtek:" + name)
    with open(tag, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def recipes():
    r = os.path.join(DATA, "recipes", "electrochem")
    I = lambda i: {"item": i}
    T = lambda t: {"tag": t}

    def shaped(name, pattern, key, count=1):
        write_json(os.path.join(r, name + ".json"), {"type": "minecraft:crafting_shaped", "category": "misc",
                                                     "pattern": pattern, "key": key,
                                                     "result": {"item": "modtek:" + name, "count": count}})

    def shapeless(name, ings, count=1):
        write_json(os.path.join(r, name + ".json"), {"type": "minecraft:crafting_shapeless", "category": "misc",
                                                     "ingredients": ings,
                                                     "result": {"item": "modtek:" + name, "count": count}})

    brass, steel, copper = T("forge:ingots/brass"), T("forge:ingots/steel"), I("minecraft:copper_ingot")
    base = I("modtek:electrochem_tank_base")
    shaped("electrochem_tank_base", ["CSC", "SPS", "CSC"],
           {"C": I("minecraft:white_terracotta"), "S": steel, "P": I("minecraft:cauldron")}, 4)
    shaped("electrochem_glass", ["GGG", "GHG", "GGG"],
           {"G": I("modtek:borosilicate_glass"), "H": I("minecraft:honeycomb")}, 8)
    shaped("electrochem_electrode_rack", ["SSS", "CBC", "I I"],
           {"S": steel, "C": copper, "B": brass, "I": I("minecraft:iron_bars")})
    shaped("electrochem_exhaust", ["SBS", "BCB", "SBS"],
           {"S": steel, "B": I("minecraft:iron_bars"), "C": copper}, 4)
    shaped("electrochem_controller", ["BPB", "CXC", "BRB"],
           {"B": brass, "P": I("minecraft:glass_pane"), "C": I("minecraft:comparator"), "X": base,
            "R": I("minecraft:redstone")})
    shapeless("electrochem_fluid_in", [base, I("minecraft:bucket"), copper])
    shapeless("electrochem_fluid_out", [base, I("minecraft:bucket"), brass])
    shapeless("electrochem_energy_port", [base, I("minecraft:redstone_block"), copper])
    shapeless("electrochem_plate_feeder", [I("modtek:electrochem_exhaust"), I("minecraft:hopper")])


# ============================================================================================
# Previa: folha de texturas + fachada 5x4 com o banho e as placas
# ============================================================================================
def preview(t):
    S = 4
    names = list(t)
    sheet = Image.new("RGBA", (len(names) * (N * S + 8) + 8, N * S + 16), (40, 44, 50, 255))
    for i, n in enumerate(names):
        sheet.alpha_composite(t[n].resize((N * S, N * S), Image.NEAREST), (8 + i * (N * S + 8), 8))
    B = 64
    back = Image.new("RGBA", (5 * B, 4 * B), (205, 214, 222, 255))
    d = ImageDraw.Draw(back)
    d.rectangle([B, B + 26, 4 * B - 1, 3 * B - 1], fill=ESM + (200,))                 # banho
    d.rectangle([B, B + 26, 4 * B - 1, B + 28], fill=mix(ESM, WH, .5) + (255,))
    for i in range(6):                                                                  # placas
        x = B + 14 + i * 32
        col = (217, 128, 74) if i % 2 == 0 else (169, 183, 194)
        d.rectangle([x, B + 6, x + 7, 3 * B - 14], fill=col + (255,))
        d.rectangle([x + 2, B, x + 5, B + 8], fill=BR[2] + (255,))
    for k in range(25):
        x = B + 6 + (k * 37) % (3 * B - 12)
        y = B + 40 + (k * 53) % (B + 10)
        d.ellipse([x, y, x + 4, y + 4], outline=(230, 255, 245, 230))
    grid = [["ec_exhaust_side"] * 5, ["ec_glass"] * 5, ["ec_glass"] * 5,
            ["ec_tank_side", "ec_fluid_in", "ec_controller_on", "ec_energy_port", "ec_tank_side"]]
    for row, cells in enumerate(grid):
        for col, n in enumerate(cells):
            back.alpha_composite(t[n].resize((B, B), Image.NEAREST), (col * B, row * B))
    out = Image.new("RGBA", (max(sheet.width, back.width + 16), sheet.height + back.height + 16), (40, 44, 50, 255))
    out.alpha_composite(sheet, (0, 0))
    out.alpha_composite(back, (8, sheet.height + 8))
    path = os.path.join(HERE, "previa_eletroquimica.png")
    out.save(path)
    return path


def main():
    t = {
        "ec_tank_side": tank_base_side(), "ec_tank_top": tank_base_top(), "ec_glass": glass(),
        "ec_rack_bottom": rack_bottom(), "ec_rack_side": rack_side(), "ec_rack_top": rack_top(),
        "ec_exhaust_top": exhaust_top(), "ec_exhaust_side": exhaust_side(),
        "ec_fluid_in": fluid_port("ec_fluid_in.png", ESM), "ec_fluid_out": fluid_port("ec_fluid_out.png", GASTO),
        "ec_energy_port": energy_port(), "ec_feeder_top": feeder_top(), "ec_feeder_side": feeder_side(),
        "ec_controller_off": controller_front(False), "ec_controller_on": controller_front(True), "ec_plate": plate(),
    }
    models()
    blockstates()
    items_loot_tags()
    recipes()
    print("ok ->", preview(t))


if __name__ == "__main__":
    main()
