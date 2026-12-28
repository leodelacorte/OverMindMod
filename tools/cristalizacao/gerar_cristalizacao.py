"""
Torre de Cristalizacao Reativa (Era 2): texturas 32 px, modelos JSON, blockstates, loot tables, receitas, o item
Cristal Precipitado e previa. Mesma familia visual das outras maquinas da Era 2 (reaproveita
tools/supercritico/gerar_supercritico.py): ceramica branca, aco claro, latao nas quinas e vidro azul-gelo.

Uso: python tools/cristalizacao/gerar_cristalizacao.py
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "supercritico"))
from gerar_supercritico import (Tex, N, CER, BR, CU, ST, AMB, CYAN, CYAN_L, DARK, SCREEN, WH, mix,  # noqa: E402
                                ceramic_frame, fins, write_json, model, tex, ASSETS, DATA, RES)

ICE = (159, 227, 245)
ICE_L = (221, 246, 255)
ICE_D = (90, 160, 190)


# ============================================================================================
# Texturas
# ============================================================================================
def base_side():
    t = Tex()
    ceramic_frame(t, 3)
    t.bevel(4, 4, 28, 28, CER, inset=True)
    for x in (8, 14, 20):                                # canaletas de drenagem
        t.bevel(x, 6, x + 4, 26, ST, inset=True)
        t.rect(x + 1, 8, x + 3, 25, ST[0])
        t.rect(x + 1, 22, x + 3, 25, ICE_D)               # solucao escorrendo no fundo
    t.bevel(6, 26, 26, 28, BR)
    t.corner_caps()
    return t.save("block", "cr_base_side.png")


def base_top():
    t = Tex()
    ceramic_frame(t, 3)
    t.circle(16, 16, 10, ST[2])
    t.circle(16, 16, 10, ST[4], ring=1)
    for a in range(8):                                   # ralo coletor
        ang = a * math.pi / 4
        for r in range(3, 9):
            t.px(int(16 + math.cos(ang) * r), int(16 + math.sin(ang) * r), ST[0])
    t.circle(16, 16, 2.5, DARK)
    t.corner_caps()
    return t.save("block", "cr_base_top.png")


def glass():
    t = Tex()
    t.rect(0, 0, N, N, (214, 238, 248), 42)
    for k in range(-N, N, 11):
        for d in range(5):
            for w in range(2):
                t.px(k + 2 * d + 6 + w, 6 + 2 * d, WH, 115)
    t.rect(13, 22, 15, 24, WH, 100)
    t.rect(22, 12, 24, 14, WH, 100)
    for i in range(N):
        for j in range(2):
            t.px(i, j, CER[3] if j == 0 else CER[2])
            t.px(i, N - 1 - j, CER[1] if j == 0 else CER[2])
            t.px(j, i, CER[3] if j == 0 else CER[2])
            t.px(N - 1 - j, i, CER[1] if j == 0 else CER[2])
    t.corner_caps(4)
    for y in (10, 21):
        t.rivet(0, y, BR)
        t.rivet(N - 2, y, BR)
    return t.save("block", "cr_glass.png")


def cap_top():
    t = Tex()
    ceramic_frame(t, 3)
    fins(t, 4, 28, 4, 14)
    t.bevel(4, 14, 28, 19, CU)                           # tubo de cobre
    t.rect(4, 15, 28, 16, CU[4])
    fins(t, 19, 28, 4, 28)
    t.corner_caps()
    return t.save("block", "cr_cap_top.png")


def cap_side():
    t = Tex()
    t.rect(0, 0, N, N, CER[2])
    fins(t, 0, 10)
    t.rect(0, 9, N, 10, ST[0])
    t.bevel(0, 10, N, 16, CU)
    t.rect(0, 11, N, 12, CU[4])
    t.bevel(0, 16, N, N, CER)
    for x in range(3, N, 7):
        t.rivet(x, 22, BR)
    t.rect(0, 16, 4, N, BR[2])
    t.rect(N - 4, 16, N, N, BR[2])
    t.rect(0, 16, 4, 17, BR[4])
    t.rect(N - 4, 16, N, 17, BR[4])
    return t.save("block", "cr_cap_side.png")


def cap_bottom():
    t = Tex()
    t.bevel(0, 0, N, N, ST)
    for x in (2, 28):
        for y in (2, 28):
            t.rivet(x, y, BR)
    t.bevel(8, 8, 24, 24, ST, inset=True)
    return t.save("block", "cr_cap_bottom.png")


def core_top():
    t = Tex()
    ceramic_frame(t, 3)
    t.circle(16, 16, 10, CU[2])
    t.circle(16, 16, 10, CU[4], ring=1)
    t.bevel(11, 11, 21, 21, BR, depth=2)                 # registro do injetor
    t.rect(15, 6, 17, 26, BR[1])
    t.rect(6, 15, 26, 17, BR[1])
    t.rect(14, 14, 18, 18, BR[4])
    t.corner_caps()
    return t.save("block", "cr_core_top.png")


def core_bottom(on):
    """Face de baixo (vista de dentro da torre): 9 bicos de latao; acesos em azul-gelo no choque termico."""
    t = Tex()
    t.bevel(0, 0, N, N, ST)
    t.circle(16, 16, 14, CU[1], ring=1.5)
    for gx in (8, 16, 24):
        for gy in (8, 16, 24):
            t.circle(gx, gy, 3.2, BR[2])
            t.circle(gx, gy, 3.2, BR[4], ring=0.7)
            t.circle(gx, gy, 1.6, ICE_L if on else DARK)
    return t.save("block", "cr_core_bottom_on.png" if on else "cr_core_bottom.png")


def port(name, ring):
    t = Tex()
    ceramic_frame(t, 3)
    t.circle(16, 16, 11.5, BR[1])
    t.circle(16, 16, 10.5, BR[2])
    t.circle(16, 16, 10.5, BR[3], ring=1)
    t.circle(16, 16, 7.5, ring, ring=1.4)
    t.circle(16, 16, 6.1, DARK)
    t.circle(16, 16, 3, mix(ring, DARK, .5))
    for a in range(4):
        ang = math.pi / 4 + a * math.pi / 2
        t.rivet(round(16 + math.cos(ang) * 9) - 1, round(16 + math.sin(ang) * 9) - 1, ST)
    t.corner_caps()
    return t.save("block", name)


def item_out():
    """Extrator: boca escura com rampa de aco (como na referencia)."""
    t = Tex()
    ceramic_frame(t, 3)
    t.bevel(6, 7, 26, 27, ST)
    t.rect(8, 9, 24, 20, DARK)
    for i in range(6):                                   # rampa
        t.rect(8 + i, 20 + i, 24 - i, 21 + i, ST[3] if i % 2 == 0 else ST[2])
    t.px(12, 17, ICE_L)                                  # cristais na boca
    t.px(13, 16, ICE)
    t.px(19, 18, ICE_L)
    t.corner_caps()
    return t.save("block", "cr_item_out.png")


def controller_front(on):
    t = Tex()
    ceramic_frame(t, 2)
    t.bevel(3, 3, 29, 23, CER, inset=True)
    t.rect(4, 4, 28, 22, SCREEN if on else (44, 50, 58))
    if on:
        t.rect(5, 5, 16, 16, (28, 46, 60))                # cristal no visor
        for y in range(6, 15):
            w = 4 - abs(y - 10) // 2
            t.rect(10 - w, y, 11 + w, y + 1, ICE if y < 10 else ICE_D)
        t.rect(10, 6, 11, 15, ICE_L)
        t.rect(18, 5, 27, 15, (30, 52, 62))               # grafico subindo
        pts = [(18, 13), (20, 12), (22, 10), (24, 9), (26, 6)]
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            for k in range(6):
                t.px(round(x0 + (x1 - x0) * k / 5), round(y0 + (y1 - y0) * k / 5), CYAN_L)
        t.rect(5, 18, 12, 19, AMB)
        t.rect(5, 20, 9, 21, AMB)
        for i, h in enumerate((2, 3, 4, 5)):
            t.rect(18 + i * 2, 21 - h, 19 + i * 2, 21, ICE if i % 2 else CYAN)
    else:
        t.rect(5, 5, 10, 6, (70, 78, 88))
        t.rect(5, 6, 7, 9, (70, 78, 88))
        t.rect(24, 18, 26, 20, (190, 50, 40))
    t.bevel(4, 24, 28, 29, CER)
    for i, c in enumerate(((77, 179, 90), ICE)):
        t.rect(6 + i * 6, 25, 10 + i * 6, 28, c if on else mix(c, CER[1], .6))
    t.rivet(23, 25)
    return t.save("block", "cr_controller_on.png" if on else "cr_controller_off.png")


def pile():
    """Camada de cristais acumulados: facetas azul-gelo e branco."""
    t = Tex()
    t.rect(0, 0, N, N, ICE)
    import random
    rnd = random.Random(11)
    for _ in range(26):
        cx, cy, r = rnd.randrange(N), rnd.randrange(N), rnd.randrange(2, 6)
        for dy in range(-r, r + 1):
            w = r - abs(dy)
            for dx in range(-w, w + 1):
                c = ICE_L if dx < 0 else ICE if dx == 0 else ICE_D
                t.px((cx + dx) % N, (cy + dy) % N, c)
    return t.save("block", "cr_pile.png")


def crystal_item():
    t = Tex(16)
    shape = ["......#.........", ".....###........", ".....###...#....", "....#####.###...",
             "....#####.###...", "...######.###...", "...#######.#....", "..#########.....",
             "..##########....", "...########.....", "....######......", ".....####.......",
             "......##........"]
    for y, row in enumerate(shape):
        for x, ch in enumerate(row):
            if ch == "#":
                t.px(x, y + 2, ICE_L if x < 6 else ICE if x < 9 else ICE_D)
    t.px(6, 4, WH)
    t.px(5, 6, WH)
    return t.save("item", "precipitated_crystal.png")


# ============================================================================================
# JSON
# ============================================================================================
SIMPLE = {
    "crystallizer_base": ("cr_base_top", "cr_base_side", "cr_base_top"),
    "crystallizer_fluid_in": ("cr_base_top", "cr_fluid_in", "cr_base_top"),
    "crystallizer_item_out": ("cr_base_top", "cr_item_out", "cr_base_top"),
    "crystallizer_energy_port": ("cr_base_top", "sc_energy_port", "cr_base_top"),
    "crystallizer_top_cap": ("cr_cap_top", "cr_cap_side", "cr_cap_bottom"),
}
ALL = list(SIMPLE) + ["crystallizer_glass", "crystallizer_controller", "crystallizer_thermal_core"]


def models():
    cbt = "minecraft:block/cube_bottom_top"
    for name, (top, side, bottom) in SIMPLE.items():
        model(name, {"parent": cbt, "textures": {"top": tex(top), "side": tex(side), "bottom": tex(bottom)}})
    for suffix, bottom in (("", "cr_core_bottom"), ("_on", "cr_core_bottom_on")):
        model("crystallizer_thermal_core" + suffix, {"parent": cbt, "textures": {
            "top": tex("cr_core_top"), "side": tex("cr_cap_side"), "bottom": tex(bottom)}})
    model("crystallizer_glass", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                                 "textures": {"all": tex("cr_glass")}})
    for suffix, front in (("", "cr_controller_off"), ("_on", "cr_controller_on")):
        model("crystallizer_controller" + suffix, {"parent": "minecraft:block/orientable", "textures": {
            "top": tex("cr_base_top"), "front": tex(front), "side": tex("sc_controller_side")}})


def blockstates():
    bs = os.path.join(ASSETS, "blockstates")
    for name in list(SIMPLE) + ["crystallizer_glass"]:
        write_json(os.path.join(bs, name + ".json"), {"variants": {"": {"model": "modtek:block/" + name}}})
    variants = {}
    for facing, y in {"north": 0, "east": 90, "south": 180, "west": 270}.items():
        for formed in ("false", "true"):
            v = {"model": "modtek:block/crystallizer_controller" + ("_on" if formed == "true" else "")}
            if y:
                v["y"] = y
            variants[f"facing={facing},formed={formed}"] = v
    write_json(os.path.join(bs, "crystallizer_controller.json"), {"variants": variants})
    write_json(os.path.join(bs, "crystallizer_thermal_core.json"), {"variants": {
        "lit=false": {"model": "modtek:block/crystallizer_thermal_core"},
        "lit=true": {"model": "modtek:block/crystallizer_thermal_core_on"}}})


def items_loot_tags():
    for name in ALL:
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "modtek:block/" + name})
        write_json(os.path.join(DATA, "loot_tables", "blocks", name + ".json"), {
            "type": "minecraft:block",
            "pools": [{"rolls": 1, "bonus_rolls": 0,
                       "entries": [{"type": "minecraft:item", "name": "modtek:" + name}],
                       "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write_json(os.path.join(ASSETS, "models", "item", "precipitated_crystal.json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/precipitated_crystal"}})
    tag = os.path.join(RES, "data", "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    with open(tag, encoding="utf-8") as f:
        obj = json.load(f)
    for name in ALL:
        if name != "crystallizer_glass" and "modtek:" + name not in obj["values"]:
            obj["values"].append("modtek:" + name)
    with open(tag, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def recipes():
    r = os.path.join(DATA, "recipes", "crystallizer")
    I = lambda i: {"item": i}
    T = lambda t: {"tag": t}

    def shaped(name, pattern, key, count=1, result=None):
        write_json(os.path.join(r, name + ".json"), {"type": "minecraft:crafting_shaped", "category": "misc",
                                                     "pattern": pattern, "key": key,
                                                     "result": {"item": result or "modtek:" + name, "count": count}})

    def shapeless(name, ings, count=1, result=None):
        write_json(os.path.join(r, name + ".json"), {"type": "minecraft:crafting_shapeless", "category": "misc",
                                                     "ingredients": ings,
                                                     "result": {"item": result or "modtek:" + name, "count": count}})

    brass, steel, copper = T("forge:ingots/brass"), T("forge:ingots/steel"), I("minecraft:copper_ingot")
    base = I("modtek:crystallizer_base")
    shaped("crystallizer_base", ["CSC", "SHS", "CSC"],
           {"C": I("minecraft:white_terracotta"), "S": steel, "H": I("minecraft:hopper")}, 4)
    shaped("crystallizer_glass", ["GGG", "GIG", "GGG"],
           {"G": I("modtek:borosilicate_glass"), "I": I("minecraft:packed_ice")}, 8)
    shaped("crystallizer_thermal_core", ["BCB", "IRI", "BCB"],
           {"B": brass, "C": copper, "I": I("minecraft:blue_ice"), "R": I("minecraft:redstone_block")})
    shaped("crystallizer_top_cap", ["BBB", "CSC", "BBB"],
           {"B": I("minecraft:iron_bars"), "C": copper, "S": steel}, 4)
    shaped("crystallizer_controller", ["BPB", "CXC", "BRB"],
           {"B": brass, "P": I("minecraft:glass_pane"), "C": I("minecraft:comparator"), "X": base,
            "R": I("minecraft:redstone")})
    shapeless("crystallizer_fluid_in", [base, I("minecraft:bucket"), copper])
    shapeless("crystallizer_item_out", [base, I("minecraft:hopper"), brass])
    shapeless("crystallizer_energy_port", [base, I("minecraft:redstone_block"), copper])
    shapeless("quartz_from_precipitated_crystal", [I("modtek:precipitated_crystal")] * 9, 1, "minecraft:quartz")


# ============================================================================================
# Previa
# ============================================================================================
def preview(t):
    S = 4
    names = list(t)
    sheet = Image.new("RGBA", (len(names) * (N * S + 8) + 8, N * S + 16), (40, 44, 50, 255))
    for i, n in enumerate(names):
        sheet.alpha_composite(t[n].resize((N * S, N * S), Image.NEAREST), (8 + i * (N * S + 8), 8))
    B = 56
    back = Image.new("RGBA", (3 * B, 6 * B), (205, 214, 222, 255))
    d = ImageDraw.Draw(back)
    d.rectangle([B, B + 10, 2 * B - 1, 5 * B - 1], fill=(200, 236, 248, 220))          # solucao
    d.rectangle([B, 5 * B - 22, 2 * B - 1, 5 * B - 1], fill=ICE + (255,))             # pilha
    for k in range(5):
        x = B + 6 + k * 10
        d.polygon([(x, 5 * B - 22), (x + 4, 5 * B - 36 + (k % 2) * 6), (x + 8, 5 * B - 22)], fill=ICE_L + (255,))
    for k in range(40):                                                                # nevasca
        x = B + 4 + (k * 37) % (B - 8)
        y = B + 20 + (k * 53) % (4 * B - 50)
        d.polygon([(x, y - 3), (x + 2, y), (x, y + 3), (x - 2, y)], fill=(240, 252, 255, 255))
    grid = [["cr_cap_side"] * 3] + [["cr_glass"] * 3] * 4 + [["cr_base_side", "cr_controller_on", "cr_item_out"]]
    for row, cells in enumerate(grid):
        for col, n in enumerate(cells):
            back.alpha_composite(t[n].resize((B, B), Image.NEAREST), (col * B, row * B))
    out = Image.new("RGBA", (max(sheet.width, back.width + 16), sheet.height + back.height + 16), (40, 44, 50, 255))
    out.alpha_composite(sheet, (0, 0))
    out.alpha_composite(back, (8, sheet.height + 8))
    path = os.path.join(HERE, "previa_cristalizacao.png")
    out.save(path)
    return path


def main():
    t = {
        "cr_base_side": base_side(), "cr_base_top": base_top(), "cr_glass": glass(),
        "cr_cap_top": cap_top(), "cr_cap_side": cap_side(), "cr_cap_bottom": cap_bottom(),
        "cr_core_top": core_top(), "cr_core_bottom": core_bottom(False), "cr_core_bottom_on": core_bottom(True),
        "cr_fluid_in": port("cr_fluid_in.png", ICE), "cr_item_out": item_out(),
        "cr_controller_off": controller_front(False), "cr_controller_on": controller_front(True), "cr_pile": pile(),
    }
    crystal_item()
    models()
    blockstates()
    items_loot_tags()
    recipes()
    print("ok ->", preview(t))


if __name__ == "__main__":
    main()
