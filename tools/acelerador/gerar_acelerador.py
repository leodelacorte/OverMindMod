"""
Acelerador de Particulas em Anel (Era 3): texturas 32 px, modelos JSON, blockstates, loot tables, receitas, o item
Isotopo Exotico e previa. Paleta da Era 3 (futurista limpa, fiel a referencia): titanio grafite escuro, placas de
ceramica branca, conduites e faixas de LED azul-ciano. SEM cobre e SEM latao.

Uso: python tools/acelerador/gerar_acelerador.py
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "supercritico"))
from gerar_supercritico import Tex, N, CER, WH, mix, write_json, model, tex, ASSETS, DATA, RES  # noqa: E402

GR = [(22, 25, 30), (36, 41, 48), (54, 60, 69), (76, 84, 95), (104, 113, 126)]   # titanio grafite
CY = (53, 214, 240)
CY_L = (175, 244, 255)
CY_D = (24, 104, 124)
CY_G = (12, 52, 64)          # brilho ciano apagado
SCREEN = (10, 22, 30)


def bolt(t, x, y):
    t.px(x, y, GR[4])
    t.px(x + 1, y, GR[2])
    t.px(x, y + 1, GR[2])
    t.px(x + 1, y + 1, GR[0])


def led(t, x0, y0, x1, y1):
    """Faixa de LED ciano: borda escura, miolo ciano e risco claro."""
    t.rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, CY_G)
    t.rect(x0, y0, x1, y1, CY)
    if y1 - y0 >= x1 - x0:
        t.rect(x0 + (x1 - x0) // 2, y0, x0 + (x1 - x0) // 2 + 1, y1, CY_L)
    else:
        t.rect(x0, y0 + (y1 - y0) // 2, x1, y0 + (y1 - y0) // 2 + 1, CY_L)


def graphite_frame(t, border=3):
    t.bevel(0, 0, N, N, GR)
    t.rect(border, border, N - border, border + 1, GR[0])
    t.rect(border, border, border + 1, N - border, GR[0])
    t.rect(border, N - border - 1, N - border, N - border, GR[3])
    t.rect(N - border - 1, border, N - border, N - border, GR[3])
    for x, y in ((1, 1), (N - 3, 1), (1, N - 3), (N - 3, N - 3)):
        bolt(t, x, y)


def white_plate(t, x0, y0, x1, y1):
    t.bevel(x0, y0, x1, y1, CER)
    t.rect(x0 + 2, y0 + 2, x0 + 4, y0 + 3, CER[1])         # chanfro modular
    t.px(x1 - 3, y1 - 3, CER[1])


# ============================================================================================
# Texturas
# ============================================================================================
def casing_side():
    t = Tex()
    graphite_frame(t, 2)
    white_plate(t, 2, 3, 10, 29)                           # placas brancas modulares nas pontas
    white_plate(t, 22, 3, 30, 29)
    t.bevel(10, 10, 22, 22, GR, inset=True)
    led(t, 11, 15, 21, 17)                                 # faixa de energia
    for y in (5, 25):
        bolt(t, 15, y)
    return t.save("block", "ac_casing_side.png")


def casing_top():
    t = Tex()
    graphite_frame(t, 2)
    white_plate(t, 3, 3, 13, 13)
    for x in range(17, 29, 3):                             # dissipador
        t.rect(x, 4, x + 2, 13, GR[3])
        t.rect(x, 4, x + 1, 13, GR[4])
    t.bevel(4, 18, 28, 23, GR, inset=True)
    led(t, 5, 20, 27, 21)                                  # conduite ciano
    t.bevel(3, 25, 29, 29, GR)
    return t.save("block", "ac_casing_top.png")


def magnet_side():
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    for y0 in (0, N - 5):                                  # aneis magneticos brancos
        t.bevel(0, y0, N, y0 + 5, CER)
        led(t, 2, y0 + 2, N - 2, y0 + 3)
    # tubo curvo supercondutor (quarto de circulo) brilhando
    for yy in range(N):
        for xx in range(N):
            d = math.hypot(xx + .5 - 0, yy + .5 - N)
            if 15 <= d <= 22:
                c = CY_L if 18 <= d <= 19 else CY if 16 <= d <= 21 else CY_D
                t.px(xx, yy, c)
    t.rect(22, 8, 30, 24, GR[1])
    bolt(t, 24, 10)
    bolt(t, 24, 20)
    return t.save("block", "ac_magnet_side.png")


def magnet_top():
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    t.circle(16, 16, 14, CER[2])
    t.circle(16, 16, 14, CER[4], ring=1)
    t.circle(16, 16, 11, CY, ring=2)
    t.circle(16, 16, 10.2, CY_L, ring=0.6)
    t.circle(16, 16, 7, GR[1])
    t.circle(16, 16, 4, CY, ring=1.2)
    t.circle(16, 16, 2, CY_L)
    for x, y in ((1, 1), (N - 3, 1), (1, N - 3), (N - 3, N - 3)):
        bolt(t, x, y)
    return t.save("block", "ac_magnet_top.png")


def glass():
    t = Tex()
    t.rect(0, 0, N, N, (190, 236, 246), 34)
    for k in range(-N, N, 12):                             # reflexos
        for d in range(4):
            for w in range(2):
                t.px(k + 2 * d + 8 + w, 8 + 2 * d, WH, 110)
    t.rect(22, 22, 24, 24, WH, 100)
    for i in range(N):                                     # bordas finas de titanio
        t.px(i, 0, GR[3])
        t.px(i, N - 1, GR[1])
        t.px(0, i, GR[3])
        t.px(N - 1, i, GR[1])
    for y in (2, N - 4):                                   # aneis ciano nas pontas
        t.rect(1, y, N - 1, y + 2, CY_D, 255)
        t.rect(1, y, N - 1, y + 1, CY, 255)
    return t.save("block", "ac_glass.png")


def chamber():
    """Moldura octogonal de titanio/branco com visor de vidro (translucido) e LEDs ciano."""
    t = Tex()
    oct_ = lambda x, y, r: abs(x) + abs(y) <= r * 1.38 and abs(x) <= r and abs(y) <= r
    for yy in range(N):
        for xx in range(N):
            x, y = xx - 15.5, yy - 15.5
            if oct_(x, y, 10.5):
                t.px(xx, yy, (170, 235, 250), 70)          # visor
            elif oct_(x, y, 13.5):
                t.px(xx, yy, CER[3] if y < 0 else CER[1])  # moldura branca
            else:
                t.px(xx, yy, GR[2] if (xx + yy) % 2 else GR[1])
    for yy in range(N):
        for xx in range(N):
            x, y = xx - 15.5, yy - 15.5
            if oct_(x, y, 11.3) and not oct_(x, y, 10.5):
                t.px(xx, yy, GR[0])                        # aro do visor
    for x, y in ((15, 3), (15, 27), (3, 15), (27, 15)):
        t.rect(x, y, x + 2, y + 2, CY)
    for x, y in ((1, 1), (N - 3, 1), (1, N - 3), (N - 3, N - 3)):
        bolt(t, x, y)
    t.px(11, 10, WH, 160)
    t.px(12, 9, WH, 160)
    return t.save("block", "ac_chamber.png")


def port_base():
    t = Tex()
    graphite_frame(t, 2)
    white_plate(t, 4, 4, 28, 28)
    t.bevel(8, 8, 24, 24, GR, inset=True)
    return t


def port_energy(name, outward):
    t = port_base()
    t.rect(9, 9, 23, 23, SCREEN)
    bolt_px = ["...##", "..##.", ".####", "..##.", ".##..", "##..."]
    for j, row in enumerate(bolt_px):
        for i, ch in enumerate(row):
            if ch == "#":
                t.px(13 + i, 13 + j, CY_L if outward else CY)
    # setas: entrada aponta para dentro, saida para fora
    for k in range(3):
        if outward:
            t.px(10 + k, 10 + k, CY)
            t.px(21 - k, 21 - k, CY)
        else:
            t.px(10, 10 + k, CY)
            t.px(10 + k, 10, CY)
            t.px(21, 21 - k, CY)
            t.px(21 - k, 21, CY)
    led(t, 6, 26, 26, 27)
    return t.save("block", name)


def port_coolant():
    t = port_base()
    t.circle(16, 16, 7.5, (150, 210, 240))
    t.circle(16, 16, 7.5, CY_L, ring=1)
    t.circle(16, 16, 5, SCREEN)
    t.circle(16, 16, 2.5, (120, 200, 255))
    t.rect(1, 14, 8, 18, (150, 210, 240))                  # tubulacao azul-clara
    t.rect(1, 15, 8, 16, CY_L)
    return t.save("block", "ac_coolant_port.png")


def port_item():
    t = port_base()
    t.rect(9, 9, 23, 23, GR[0])
    t.rect(10, 10, 22, 22, SCREEN)
    for i in range(10, 22, 3):                             # escotilha
        t.rect(10, i, 22, i + 1, GR[1])
    led(t, 10, 10, 22, 11)
    t.circle(16, 17, 2.2, CY_L)
    return t.save("block", "ac_item_port.png")


def controller_front(on):
    t = Tex()
    t.bevel(0, 0, N, N, CER)                               # console de ceramica
    t.bevel(2, 2, 30, 20, GR, inset=True)
    t.rect(3, 3, 29, 19, SCREEN if on else (34, 38, 44))
    if on:
        t.circle(9, 10, 5, CY, ring=1)                     # grafico de pizza
        for a in range(0, 90, 6):
            r = math.radians(a)
            for k in range(5):
                t.px(round(9 + math.cos(r) * k), round(10 - math.sin(r) * k), CY_L)
        pts = [(16, 16), (18, 13), (21, 14), (23, 9), (27, 6)]
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            for k in range(6):
                t.px(round(x0 + (x1 - x0) * k / 5), round(y0 + (y1 - y0) * k / 5), CY_L)
        for i, h in enumerate((2, 4, 3, 5)):
            t.rect(16 + i * 3, 18 - h, 18 + i * 3, 18, CY_D)
    else:
        t.rect(4, 4, 9, 5, (60, 66, 76))
        t.rect(25, 15, 27, 17, (190, 60, 50))
    t.bevel(2, 22, 30, 30, GR)                             # teclado holografico
    for x in range(4, 28, 3):
        for y in (24, 27):
            t.rect(x, y, x + 2, y + 2, CY_D if on else GR[3])
    if on:
        t.rect(4, 24, 6, 26, CY)
    return t.save("block", "ac_controller_on.png" if on else "ac_controller_off.png")


def controller_side():
    t = Tex()
    graphite_frame(t, 2)
    white_plate(t, 4, 4, 28, 20)
    led(t, 6, 24, 26, 25)
    return t.save("block", "ac_controller_side.png")


def isotope_item():
    t = Tex(16)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + .5 - 8, y + .5 - 8)
            if 6 <= d <= 7.2:
                t.px(x, y, GR[3] if y < 8 else GR[1])     # anel de contencao
            elif d < 5:
                k = d / 5
                t.px(x, y, mix(WH, CY, k) if k > 0.35 else WH)
    for a in range(6):                                     # garras do anel
        ang = a * math.pi / 3
        t.px(round(8 + math.cos(ang) * 6.6 - .5), round(8 + math.sin(ang) * 6.6 - .5), CY_L)
    t.px(6, 6, WH)
    return t.save("item", "exotic_isotope.png")


# ============================================================================================
# JSON
# ============================================================================================
SIMPLE = {
    "accelerator_casing": ("ac_casing_top", "ac_casing_side", "ac_casing_top"),
    "accelerator_supermagnet": ("ac_magnet_top", "ac_magnet_side", "ac_magnet_top"),
    "accelerator_energy_in": ("ac_casing_top", "ac_energy_in", "ac_casing_top"),
    "accelerator_energy_out": ("ac_casing_top", "ac_energy_out", "ac_casing_top"),
    "accelerator_coolant_port": ("ac_casing_top", "ac_coolant_port", "ac_casing_top"),
    "accelerator_item_port": ("ac_casing_top", "ac_item_port", "ac_casing_top"),
}
ALL = list(SIMPLE) + ["accelerator_beam_glass", "accelerator_collision_chamber", "accelerator_controller"]


def models():
    for name, (top, side, bottom) in SIMPLE.items():
        model(name, {"parent": "minecraft:block/cube_bottom_top",
                     "textures": {"top": tex(top), "side": tex(side), "bottom": tex(bottom)}})
    model("accelerator_beam_glass", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                                     "textures": {"all": tex("ac_glass")}})
    model("accelerator_collision_chamber", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                                            "textures": {"all": tex("ac_chamber")}})
    for suffix, front in (("", "ac_controller_off"), ("_on", "ac_controller_on")):
        model("accelerator_controller" + suffix, {"parent": "minecraft:block/orientable", "textures": {
            "top": tex("ac_casing_top"), "front": tex(front), "side": tex("ac_controller_side")}})


def blockstates():
    bs = os.path.join(ASSETS, "blockstates")
    for name in list(SIMPLE) + ["accelerator_beam_glass", "accelerator_collision_chamber"]:
        write_json(os.path.join(bs, name + ".json"), {"variants": {"": {"model": "modtek:block/" + name}}})
    variants = {}
    for facing, y in {"north": 0, "east": 90, "south": 180, "west": 270}.items():
        for formed in ("false", "true"):
            v = {"model": "modtek:block/accelerator_controller" + ("_on" if formed == "true" else "")}
            if y:
                v["y"] = y
            variants[f"facing={facing},formed={formed}"] = v
    write_json(os.path.join(bs, "accelerator_controller.json"), {"variants": variants})


def items_loot_tags():
    for name in ALL:
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "modtek:block/" + name})
        write_json(os.path.join(DATA, "loot_tables", "blocks", name + ".json"), {
            "type": "minecraft:block",
            "pools": [{"rolls": 1, "bonus_rolls": 0,
                       "entries": [{"type": "minecraft:item", "name": "modtek:" + name}],
                       "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write_json(os.path.join(ASSETS, "models", "item", "exotic_isotope.json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/exotic_isotope"}})
    tag = os.path.join(RES, "data", "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    with open(tag, encoding="utf-8") as f:
        obj = json.load(f)
    for name in ALL:
        if name != "accelerator_beam_glass" and "modtek:" + name not in obj["values"]:
            obj["values"].append("modtek:" + name)
    with open(tag, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def recipes():
    r = os.path.join(DATA, "recipes", "accelerator")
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

    ti = T("forge:ingots/titanium")
    casing = I("modtek:accelerator_casing")
    shaped("accelerator_casing", ["TQT", "GRG", "TQT"],
           {"T": ti, "Q": I("minecraft:quartz_block"), "G": I("minecraft:cyan_stained_glass"), "R": I("minecraft:redstone")}, 4)
    shaped("accelerator_supermagnet", ["TDT", "ICI", "TDT"],
           {"T": ti, "D": I("minecraft:diamond"), "I": I("minecraft:blue_ice"), "C": casing})
    shaped("accelerator_beam_glass", ["TGT", "G G", "TGT"],
           {"T": ti, "G": I("modtek:borosilicate_glass")}, 4)
    shaped("accelerator_collision_chamber", ["TGT", "NEN", "TGT"],
           {"T": ti, "G": I("modtek:borosilicate_glass"), "N": I("minecraft:netherite_ingot"), "E": I("minecraft:end_crystal")})
    shaped("accelerator_controller", ["TPT", "CXC", "TRT"],
           {"T": ti, "P": I("minecraft:glass_pane"), "C": I("minecraft:comparator"), "X": casing,
            "R": I("minecraft:redstone_block")})
    shapeless("accelerator_energy_in", [casing, I("minecraft:redstone_block"), I("minecraft:lightning_rod")])
    shapeless("accelerator_energy_out", [casing, I("minecraft:redstone_block"), I("minecraft:comparator")])
    shapeless("accelerator_coolant_port", [casing, I("minecraft:bucket"), I("minecraft:blue_ice")])
    shapeless("accelerator_item_port", [casing, I("minecraft:hopper"), ti])


# ============================================================================================
# Previa: folha de texturas + vista frontal do anel (7x3) com o feixe
# ============================================================================================
def preview(t):
    S = 4
    names = list(t)
    sheet = Image.new("RGBA", (len(names) * (N * S + 8) + 8, N * S + 16), (40, 44, 50, 255))
    for i, n in enumerate(names):
        sheet.alpha_composite(t[n].resize((N * S, N * S), Image.NEAREST), (8 + i * (N * S + 8), 8))
    B = 48
    back = Image.new("RGBA", (7 * B, 3 * B), (205, 214, 222, 255))
    d = ImageDraw.Draw(back)
    y = int(1.5 * B)
    d.line([(0, y), (7 * B, y)], fill=CY + (150,), width=9)
    d.line([(0, y), (7 * B, y)], fill=(255, 255, 255, 255), width=3)
    grid = [["ac_magnet_side"] + ["ac_casing_side"] * 5 + ["ac_magnet_side"],
            ["ac_magnet_side"] + ["ac_glass"] * 5 + ["ac_magnet_side"],
            ["ac_magnet_side", "ac_casing_side", "ac_energy_in", "ac_controller_on", "ac_item_port", "ac_casing_side", "ac_magnet_side"]]
    for row, cells in enumerate(grid):
        for col, n in enumerate(cells):
            back.alpha_composite(t[n].resize((B, B), Image.NEAREST), (col * B, row * B))
    back.alpha_composite(t["ac_chamber"].resize((B, B), Image.NEAREST), (3 * B, B))      # camara (vista de tras)
    d = ImageDraw.Draw(back)
    d.ellipse([3.5 * B - 8, y - 8, 3.5 * B + 8, y + 8], fill=(230, 252, 255, 230))
    out = Image.new("RGBA", (max(sheet.width, back.width + 16), sheet.height + back.height + 16), (40, 44, 50, 255))
    out.alpha_composite(sheet, (0, 0))
    out.alpha_composite(back, (8, sheet.height + 8))
    path = os.path.join(HERE, "previa_acelerador.png")
    out.save(path)
    return path


def main():
    t = {
        "ac_casing_side": casing_side(), "ac_casing_top": casing_top(), "ac_magnet_side": magnet_side(),
        "ac_magnet_top": magnet_top(), "ac_glass": glass(), "ac_chamber": chamber(),
        "ac_energy_in": port_energy("ac_energy_in.png", False), "ac_energy_out": port_energy("ac_energy_out.png", True),
        "ac_coolant_port": port_coolant(), "ac_item_port": port_item(),
        "ac_controller_off": controller_front(False), "ac_controller_on": controller_front(True),
        "ac_controller_side": controller_side(),
    }
    isotope_item()
    models()
    blockstates()
    items_loot_tags()
    recipes()
    print("ok ->", preview(t))


if __name__ == "__main__":
    main()
