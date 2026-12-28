"""
Reator de Arco em Gas Nobre (Era 2): texturas 32 px, modelos JSON (inclui o Eletrodo em elementos), blockstates,
loot tables, receitas, capsulas de argonio e neonio, e previa.
Mesma familia visual das outras maquinas da Era 2 (reaproveita tools/supercritico/gerar_supercritico.py):
ceramica branca, aco claro, latao nas quinas, cobre nas bobinas e vidro levemente violeta.

Uso: python tools/reator_arco/gerar_reator_arco.py
"""
import json
import math
import os
import random
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "supercritico"))
import gerar_supercritico as sc  # noqa: E402
from gerar_supercritico import (Tex, N, CER, BR, CU, ST, AMB, CYAN, CYAN_L, DARK, SCREEN, WH, mix,  # noqa: E402
                                ceramic_frame, fins, write_json, model, tex, box, ASSETS, DATA, RES)

VIOLET = (170, 140, 255)
VIOLET_D = (88, 60, 170)


# ============================================================================================
# Texturas
# ============================================================================================
def insulator_icon(t, x, y0, y1):
    """Isolador de disco (porcelana branca com aneis de latao/cobre), vertical."""
    t.bevel(x, y0, x + 6, y1, CER)
    for y in range(y0 + 2, y1 - 1, 3):
        t.rect(x - 1, y, x + 7, y + 1, CER[4])
        t.rect(x - 1, y + 1, x + 7, y + 2, CER[0])
    t.bevel(x + 1, y0 - 2, x + 5, y0, BR)
    t.bevel(x + 1, y1, x + 5, y1 + 2, CU)


def base_side():
    t = Tex()
    ceramic_frame(t, 3)
    t.bevel(4, 4, 28, 28, CER, inset=True)
    insulator_icon(t, 7, 8, 25)
    insulator_icon(t, 19, 8, 25)
    t.rect(13, 15, 19, 17, CU[2])                        # barramento entre os isoladores
    t.rect(13, 15, 19, 16, CU[4])
    t.corner_caps()
    return t.save("block", "ar_base_side.png")


def base_top():
    t = Tex()
    ceramic_frame(t, 3)
    t.bevel(7, 7, 25, 25, ST, inset=True)                # placa dieletrica
    t.circle(16, 16, 6, (60, 66, 76))
    t.circle(16, 16, 6, BR[2], ring=1)
    t.corner_caps()
    for x, y in ((14, 4), (14, 26), (4, 14), (26, 14)):
        t.rivet(x, y, ST)
    return t.save("block", "ar_base_top.png")


def glass():
    t = Tex()
    t.rect(0, 0, N, N, (222, 218, 245), 42)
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
    return t.save("block", "ar_glass.png")


def cap_top():
    t = Tex()
    ceramic_frame(t, 3)
    fins(t, 4, 28, 4, 13)
    fins(t, 4, 28, 19, 28)
    t.bevel(13, 4, 19, 28, CU)                           # tubulacao de resfriamento
    t.rect(14, 4, 15, 28, CU[4])
    t.bevel(12, 13, 20, 19, BR, depth=2)                 # registro
    t.corner_caps()
    return t.save("block", "ar_cap_top.png")


def cap_side():
    t = Tex()
    t.rect(0, 0, N, N, CER[2])
    fins(t, 0, 11)
    t.rect(0, 10, N, 11, ST[0])
    t.bevel(0, 11, N, 18, CU)
    t.rect(0, 12, N, 13, CU[4])
    t.bevel(0, 18, N, N, CER)
    for x in range(3, N, 7):
        t.rivet(x, 23, BR)
    t.rect(0, 18, 4, N, BR[2])
    t.rect(N - 4, 18, N, N, BR[2])
    t.rect(0, 18, 4, 19, BR[4])
    t.rect(N - 4, 18, N, 19, BR[4])
    return t.save("block", "ar_cap_side.png")


def cap_bottom():
    """Face de baixo (vista de dentro): aneis coletores de cobre concentricos."""
    t = Tex()
    t.bevel(0, 0, N, N, ST)
    for r in (14, 10, 6):
        t.circle(16, 16, r, CU[2], ring=1.6)
        t.circle(16, 16, r - 0.6, CU[4], ring=0.5)
    t.circle(16, 16, 2.5, BR[3])
    for x in (2, 28):
        for y in (2, 28):
            t.rivet(x, y, BR)
    return t.save("block", "ar_cap_bottom.png")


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


def controller_front(on):
    t = Tex()
    ceramic_frame(t, 2)
    t.bevel(3, 3, 29, 23, CER, inset=True)
    t.rect(4, 4, 28, 22, SCREEN if on else (44, 50, 58))
    if on:
        t.rect(5, 5, 16, 16, (34, 30, 62))                # visor do arco (zigue-zague violeta)
        pts = [(10, 5), (8, 8), (12, 10), (9, 13), (11, 15)]
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            for k in range(6):
                t.px(round(x0 + (x1 - x0) * k / 5), round(y0 + (y1 - y0) * k / 5), VIOLET)
        t.px(6, 9, VIOLET_D)
        t.px(14, 11, VIOLET_D)
        t.rect(18, 5, 27, 15, (30, 52, 62))               # grafico ciano
        pts = [(18, 13), (20, 11), (22, 12), (24, 8), (26, 7)]
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            for k in range(6):
                t.px(round(x0 + (x1 - x0) * k / 5), round(y0 + (y1 - y0) * k / 5), CYAN_L)
        t.rect(5, 18, 12, 19, AMB)
        t.rect(5, 20, 9, 21, AMB)
        for i, h in enumerate((3, 5, 4, 6)):
            t.rect(18 + i * 2, 21 - h, 19 + i * 2, 21, VIOLET if i % 2 else CYAN)
    else:
        t.rect(5, 5, 10, 6, (70, 78, 88))
        t.rect(5, 6, 7, 9, (70, 78, 88))
        t.rect(24, 18, 26, 20, (190, 50, 40))
    t.bevel(4, 24, 28, 29, CER)
    for i, c in enumerate(((77, 179, 90), VIOLET)):
        t.rect(6 + i * 6, 25, 10 + i * 6, 28, c if on else mix(c, CER[1], .6))
    t.rivet(23, 25)
    return t.save("block", "ar_controller_on.png" if on else "ar_controller_off.png")


def electrode_textures():
    t = Tex(32)                                          # 32 px: mesma densidade do resto da Era 2
    t.bevel(0, 0, 32, 32, ST, depth=2)
    for x, y in ((4, 4), (26, 4), (4, 26), (26, 26)):
        t.rivet(x, y, BR)
    t.save("block", "ar_flange.png")
    t = Tex(32)
    for y in range(32):                                  # porcelana com saias (32 px)
        k = y % 8
        t.rect(0, y, 32, y + 1, CER[4] if k == 0 else CER[3] if k == 1 else CER[2] if k < 6 else CER[1] if k == 6 else CER[0])
    t.save("block", "ar_insulator.png")
    t = Tex(32)
    for x in range(32):                                  # ponta de tungstenio (clara, quase branca; 32 px)
        h = x // 2
        t.rect(x, 0, x + 1, 32, (235, 238, 245) if h in (5, 6) else (200, 205, 215) if h < 8 else (165, 170, 182))
    t.save("block", "ar_tip.png")


# ============================================================================================
# JSON
# ============================================================================================
SIMPLE = {
    "arc_reactor_base": ("ar_base_top", "ar_base_side", "ar_base_top"),
    "arc_reactor_gas_port": ("ar_base_top", "ar_gas_port", "ar_base_top"),
    "arc_reactor_coolant_port": ("ar_base_top", "ar_coolant_port", "ar_base_top"),
    "arc_reactor_energy_port": ("ar_base_top", "sc_energy_port", "ar_base_top"),
    "arc_reactor_cooling_cap": ("ar_cap_top", "ar_cap_side", "ar_cap_bottom"),
}
ALL = list(SIMPLE) + ["arc_reactor_glass", "arc_reactor_controller", "arc_reactor_electrode"]


def models():
    for name, (top, side, bottom) in SIMPLE.items():
        model(name, {"parent": "minecraft:block/cube_bottom_top",
                     "textures": {"top": tex(top), "side": tex(side), "bottom": tex(bottom)}})
    model("arc_reactor_glass", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                                "textures": {"all": tex("ar_glass")}})
    for suffix, front in (("", "ar_controller_off"), ("_on", "ar_controller_on")):
        model("arc_reactor_controller" + suffix, {"parent": "minecraft:block/orientable", "textures": {
            "top": tex("ar_base_top"), "front": tex(front), "side": tex("sc_controller_side")}})
    # eletrodo com a ponta para cima (o blockstate gira 180 em X para o de cima)
    els = [
        box([1, 0, 1], [15, 2, 15], "flange"),
        box([3, 2, 3], [13, 4, 13], "coil"),
        box([5, 4, 5], [11, 8, 11], "insulator"),
        box([4, 6, 4], [12, 7, 12], "insulator"),
        box([6, 8, 6], [10, 11, 10], "steel"),
        box([7, 11, 7], [9, 12, 9], "tip"),
    ]
    model("arc_reactor_electrode", {
        "credit": "ModTek - tools/reator_arco/gerar_reator_arco.py",
        "render_type": "minecraft:cutout",
        "textures": {"particle": tex("ar_flange"), "flange": tex("ar_flange"), "coil": tex("sc_rotor_coil"),
                     "insulator": tex("ar_insulator"), "steel": tex("sc_rotor_steel"), "tip": tex("ar_tip")},
        "elements": els})


def blockstates():
    bs = os.path.join(ASSETS, "blockstates")
    for name in list(SIMPLE) + ["arc_reactor_glass"]:
        write_json(os.path.join(bs, name + ".json"), {"variants": {"": {"model": "modtek:block/" + name}}})
    variants = {}
    for facing, y in {"north": 0, "east": 90, "south": 180, "west": 270}.items():
        for formed in ("false", "true"):
            v = {"model": "modtek:block/arc_reactor_controller" + ("_on" if formed == "true" else "")}
            if y:
                v["y"] = y
            variants[f"facing={facing},formed={formed}"] = v
    write_json(os.path.join(bs, "arc_reactor_controller.json"), {"variants": variants})
    write_json(os.path.join(bs, "arc_reactor_electrode.json"), {"variants": {
        "vertical_direction=up": {"model": "modtek:block/arc_reactor_electrode"},
        "vertical_direction=down": {"model": "modtek:block/arc_reactor_electrode", "x": 180}}})


def items_loot_tags():
    for name in ALL:
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "modtek:block/" + name})
        write_json(os.path.join(DATA, "loot_tables", "blocks", name + ".json"), {
            "type": "minecraft:block",
            "pools": [{"rolls": 1, "bonus_rolls": 0,
                       "entries": [{"type": "minecraft:item", "name": "modtek:" + name}],
                       "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    for name in ("argon_canister", "neon_canister"):
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + name}})
    tag = os.path.join(RES, "data", "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    with open(tag, encoding="utf-8") as f:
        obj = json.load(f)
    for name in ALL:
        if name != "arc_reactor_glass" and "modtek:" + name not in obj["values"]:
            obj["values"].append("modtek:" + name)
    with open(tag, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def recipes():
    r = os.path.join(DATA, "recipes", "arc_reactor")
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
    base = I("modtek:arc_reactor_base")
    shaped("arc_reactor_base", ["QBQ", "SCS", "QBQ"],
           {"Q": I("minecraft:quartz_block"), "B": brass, "S": steel, "C": copper}, 4)
    shaped("arc_reactor_glass", ["GGG", "GAG", "GGG"],
           {"G": I("modtek:borosilicate_glass"), "A": I("minecraft:amethyst_shard")}, 8)
    shaped("arc_reactor_electrode", [" T ", "CRC", "SQS"],
           {"T": I("minecraft:lightning_rod"), "C": copper, "R": I("minecraft:redstone_block"), "S": steel,
            "Q": I("minecraft:quartz")})
    shaped("arc_reactor_cooling_cap", ["BBB", "CSC", "BBB"],
           {"B": I("minecraft:iron_bars"), "C": copper, "S": steel}, 4)
    shaped("arc_reactor_controller", ["BPB", "CXC", "BRB"],
           {"B": brass, "P": I("minecraft:glass_pane"), "C": I("minecraft:comparator"), "X": base,
            "R": I("minecraft:redstone")})
    shapeless("arc_reactor_gas_port", [base, I("minecraft:glass_bottle"), brass])
    shapeless("arc_reactor_coolant_port", [base, I("minecraft:bucket"), copper])
    shapeless("arc_reactor_energy_port", [base, I("minecraft:redstone_block"), copper])
    rr = os.path.join(DATA, "recipes", "arc_reactor")
    for name, mid in (("argon_canister", I("minecraft:redstone")), ("neon_canister", I("minecraft:blaze_powder"))):
        write_json(os.path.join(rr, name + ".json"), {"type": "minecraft:crafting_shaped", "category": "misc",
                                                      "pattern": [" B ", "IXI", " I "],
                                                      "key": {"B": brass, "I": I("minecraft:iron_ingot"), "X": mid},
                                                      "result": {"item": "modtek:" + name, "count": 2}})


# ============================================================================================
# Previa: folha de texturas + fachada 3x5 com o eletrodo e o arco
# ============================================================================================
def preview(t):
    S = 4
    names = list(t)
    sheet = Image.new("RGBA", (len(names) * (N * S + 8) + 8, N * S + 16), (40, 44, 50, 255))
    for i, n in enumerate(names):
        sheet.alpha_composite(t[n].resize((N * S, N * S), Image.NEAREST), (8 + i * (N * S + 8), 8))
    B = 64
    back = Image.new("RGBA", (3 * B, 5 * B), (205, 210, 226, 255))
    d = ImageDraw.Draw(back)
    cx = B * 1.5
    for k in range(4):                                    # brilho
        rr = 40 - k * 9
        d.ellipse([cx - rr, 2.5 * B - rr * 1.5, cx + rr, 2.5 * B + rr * 1.5], fill=VIOLET + (40 + k * 25,))
    # eletrodos (de lado)
    for y0, flip in ((B, True), (3 * B, False)):
        parts = [(1, 0, 15, 2, ST[2]), (3, 2, 13, 4, CU[2]), (5, 4, 11, 8, CER[3]), (6, 8, 10, 11, ST[3]), (7, 11, 9, 12, (235, 238, 245))]
        for x0, a, x1, b2, c in parts:
            ya, yb = (y0 + B - b2 * 4, y0 + B - a * 4) if not flip else (y0 + a * 4, y0 + b2 * 4)
            d.rectangle([B + x0 * 4, ya, B + x1 * 4 - 1, yb - 1], fill=c + (255,))
    rnd = random.Random(3)
    top, bottom = B + 48, 3 * B + 16
    for s in range(2):                                    # arcos entre as pontas
        pts = [(cx, top)]
        for i in range(1, 12):
            pts.append((cx + rnd.uniform(-14, 14) * math.sin(math.pi * i / 12), top + (bottom - top) * i / 12))
        pts.append((cx, bottom))
        d.line(pts, fill=VIOLET + (200,), width=5)
        d.line(pts, fill=(255, 255, 255, 255), width=2)
    grid = [["ar_cap_side"] * 3, ["ar_glass"] * 3, ["ar_glass"] * 3, ["ar_glass"] * 3,
            ["ar_base_side", "ar_controller_on", "ar_base_side"]]
    for row, cells in enumerate(grid):
        for col, n in enumerate(cells):
            back.alpha_composite(t[n].resize((B, B), Image.NEAREST), (col * B, row * B))
    out = Image.new("RGBA", (max(sheet.width, back.width + 16), sheet.height + back.height + 16), (40, 44, 50, 255))
    out.alpha_composite(sheet, (0, 0))
    out.alpha_composite(back, (8, sheet.height + 8))
    path = os.path.join(HERE, "previa_reator_arco.png")
    out.save(path)
    return path


def main():
    t = {
        "ar_base_side": base_side(), "ar_base_top": base_top(), "ar_glass": glass(),
        "ar_cap_top": cap_top(), "ar_cap_side": cap_side(), "ar_cap_bottom": cap_bottom(),
        "ar_gas_port": port("ar_gas_port.png", VIOLET), "ar_coolant_port": port("ar_coolant_port.png", (63, 118, 228)),
        "ar_controller_off": controller_front(False), "ar_controller_on": controller_front(True),
    }
    electrode_textures()
    sc.canister("argon_canister", VIOLET, (235, 225, 255))
    sc.canister("neon_canister", (255, 160, 40), (255, 230, 170))
    models()
    blockstates()
    items_loot_tags()
    recipes()
    print("ok ->", preview(t))


if __name__ == "__main__":
    main()
