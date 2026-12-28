"""Itens do corpo robotico: icones 32x32 dos 23 modulos e 3 nucleos, modelos, receitas e a chapa das pecas (rig.png).
Uso: python tools/corpo/gerar_modulos.py   (previa em tools/corpo/previa.png)"""
import json, os
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
A = os.path.join(ROOT, "src/main/resources/assets/modtek")
R = os.path.join(ROOT, "src/main/resources/data/modtek/recipes/corpo")
OUT, ST = (20, 25, 32), [(58, 68, 80), (98, 112, 128), (138, 154, 172), (190, 204, 218)]


def new():
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)


def mul(c, k): return tuple(max(0, min(255, int(v * k))) for v in c)


def module(color, draw):
    """Cartucho de aco com quatro contatos dourados e uma janela escura; o desenho dentro diz o que ele faz."""
    im, d = new()
    for i in range(4):
        d.rectangle([6 + i * 5, 27, 9 + i * 5, 30], fill=(214, 170, 74), outline=(120, 88, 34))
    d.polygon([(5, 2), (26, 2), (29, 5), (29, 27), (2, 27), (2, 5)], fill=ST[1], outline=OUT)
    d.line([(5, 3), (26, 3)], fill=ST[3])
    d.line([(3, 6), (3, 25)], fill=ST[2])
    d.line([(4, 26), (28, 26)], fill=ST[0])
    d.line([(28, 6), (28, 25)], fill=ST[0])
    d.rectangle([5, 5, 26, 24], fill=mul(color, .2), outline=mul(color, .55))
    draw(d, color, mul(color, .6), tuple(min(255, v + 90) for v in color))
    return im


def sensor(d, c, lo, hi):
    for r in (8, 5): d.arc([15 - r, 15 - r, 16 + r, 16 + r], 0, 360, fill=lo)
    d.polygon([(16, 15), (23, 9), (24, 14)], fill=c)
    d.rectangle([14, 14, 17, 17], fill=hi)
    d.rectangle([10, 10, 11, 11], fill=(255, 90, 70))


def shield(d, c, lo, hi):
    d.polygon([(15, 6), (16, 6), (24, 9), (24, 15), (16, 23), (15, 23), (7, 15), (7, 9)], fill=lo, outline=hi)
    d.polygon([(15, 8), (15, 21), (9, 15), (9, 10)], fill=c)


def servo(d, c, lo, hi):
    d.rectangle([8, 7, 13, 22], fill=lo, outline=hi)
    d.rectangle([18, 7, 23, 22], fill=lo, outline=hi)
    d.rectangle([13, 12, 18, 17], fill=c, outline=hi)


def legs(d, c, lo, hi):
    for y in (6, 12, 18): d.polygon([(8, y + 5), (15, y), (16, y), (23, y + 5), (23, y + 1 + 5), (16, y + 2), (15, y + 2), (8, y + 6)], fill=hi if y == 6 else c if y == 12 else lo)


def solar(d, c, lo, hi):
    for x in (6, 17):
        d.rectangle([x, 7, x + 8, 22], fill=lo, outline=hi)
        d.line([(x + 4, 8), (x + 4, 21)], fill=hi)
        for y in (12, 17): d.line([(x + 1, y), (x + 7, y)], fill=hi)
        d.line([(x + 1, 11), (x + 3, 8)], fill=c)


def vision(d, c, lo, hi):
    d.polygon([(6, 15), (12, 9), (19, 9), (25, 15), (19, 21), (12, 21)], fill=lo, outline=hi)
    d.ellipse([12, 11, 19, 18], fill=c)
    d.rectangle([14, 13, 16, 15], fill=(10, 16, 20))


def target(d, c, lo, hi):
    d.ellipse([8, 7, 23, 22], outline=c)
    for q in ([15, 5, 16, 11], [15, 18, 16, 24], [6, 14, 12, 15], [19, 14, 25, 15]): d.rectangle(q, fill=hi)


def suit(d, c, lo, hi):
    d.polygon([(9, 7), (13, 7), (15, 10), (16, 10), (18, 7), (22, 7), (25, 11), (22, 14), (22, 23), (9, 23), (9, 14), (6, 11)], fill=lo, outline=hi)
    d.rectangle([13, 14, 18, 19], fill=c)


def magnet(d, c, lo, hi):
    d.rectangle([9, 7, 13, 18], fill=c); d.rectangle([18, 7, 22, 18], fill=c); d.rectangle([9, 16, 22, 21], fill=c)
    d.rectangle([9, 7, 13, 10], fill=(230, 236, 240)); d.rectangle([18, 7, 22, 10], fill=(230, 236, 240))


def charger(d, c, lo, hi):
    d.polygon([(17, 6), (9, 16), (15, 16), (13, 23), (22, 13), (16, 13), (19, 6)], fill=c, outline=hi)


def blast(d, c, lo, hi):
    d.polygon([(15, 5), (18, 11), (25, 9), (21, 15), (25, 21), (18, 19), (15, 24), (12, 19), (6, 21), (10, 15), (6, 9), (13, 11)], fill=c)
    d.ellipse([12, 11, 19, 18], fill=hi)


def drill(d, c, lo, hi):
    d.rectangle([10, 6, 21, 9], fill=hi)
    for i in range(7): d.rectangle([10 + i * 5 // 6, 10 + i * 2, 21 - i * 5 // 6, 11 + i * 2], fill=c if i % 2 else lo)


def plasma(d, c, lo, hi):
    d.rectangle([6, 12, 14, 18], fill=lo, outline=hi)
    d.rectangle([15, 14, 24, 16], fill=c)
    d.ellipse([18, 10, 25, 20], outline=hi)
    d.ellipse([20, 12, 24, 18], fill=(255, 255, 255))


def claw(d, c, lo, hi):
    d.rectangle([13, 6, 18, 10], fill=hi)
    for x, y in ((8, 8), (15, 10), (22, 8)): d.line([(15, 10), (x, 15), (x + (2 if x < 15 else -2 if x > 15 else 0), 23)], fill=c, width=2)


def welder(d, c, lo, hi):
    d.line([(7, 7), (15, 15)], fill=hi, width=3)
    for x, y in ((17, 17), (21, 17), (17, 21), (21, 21), (19, 19), (23, 19), (19, 23)): d.rectangle([x, y, x + 1, y + 1], fill=c)


def dash(d, c, lo, hi):
    for i, x in enumerate((7, 13, 19)): d.line([(x, 8), (x + 5, 15), (x, 22)], fill=(lo, c, hi)[i], width=2)


def grip(d, c, lo, hi):
    d.rectangle([7, 6, 9, 23], fill=lo)
    d.polygon([(12, 8), (17, 8), (17, 14), (23, 17), (23, 20), (12, 20)], fill=c, outline=hi)
    for x in (13, 17, 21): d.rectangle([x, 21, x + 1, 23], fill=hi)


def turbo(d, c, lo, hi):
    for x in (8, 18):
        d.rectangle([x, 6, x + 5, 13], fill=hi)
        d.polygon([(x, 14), (x + 5, 14), (x + 3, 23), (x + 2, 23)], fill=c)


def blink(d, c, lo, hi):
    d.ellipse([7, 6, 24, 23], outline=c); d.ellipse([10, 9, 21, 20], outline=lo)
    d.polygon([(15, 10), (20, 15), (15, 20), (11, 15)], fill=hi)


def home(d, c, lo, hi):
    d.polygon([(15, 6), (16, 6), (25, 14), (22, 14), (22, 22), (9, 22), (9, 14), (6, 14)], fill=c, outline=hi)
    d.rectangle([14, 16, 17, 22], fill=(16, 24, 28))


def light(d, c, lo, hi):
    d.polygon([(8, 21), (15, 7), (16, 7), (23, 21)], fill=lo, outline=hi)
    d.line([(5, 14), (12, 14)], fill=(255, 255, 255))
    for i, k in enumerate(((255, 120, 90), c, (120, 210, 255))): d.line([(19, 13 + i * 2), (26, 10 + i * 4)], fill=k, width=2)


def wave(d, c, lo, hi):
    d.rectangle([13, 17, 18, 22], fill=hi)
    for i, k in ((4, hi), (7, c), (10, lo)): d.arc([15 - i, 17 - i, 16 + i, 18 + i], 200, 340, fill=k, width=2)


def echo(d, c, lo, hi):
    for i, k in ((0, lo), (4, c), (8, hi)): d.polygon([(8 + i, 8), (11 + i, 8), (17 + i, 15), (11 + i, 22), (8 + i, 22), (13 + i, 15)], fill=k)


def core(color, rings):
    """Reator redondo: aro de aco com garras, vidro aceso no meio."""
    im, d = new()
    for x, y in ((13, 0), (13, 26), (0, 13), (26, 13)):
        d.rectangle([x, y, x + 5, y + 5], fill=ST[2], outline=OUT)
    d.ellipse([2, 2, 29, 29], fill=ST[1], outline=OUT)
    d.arc([3, 3, 28, 28], 180, 300, fill=ST[3])
    d.arc([3, 3, 28, 28], 0, 120, fill=ST[0])
    d.ellipse([6, 6, 25, 25], fill=mul(color, .25), outline=OUT)
    for i in range(rings):
        r = 9 - i * 3
        d.ellipse([16 - r, 16 - r, 15 + r, 15 + r], outline=mul(color, .65 + .2 * i))
    d.ellipse([12, 12, 19, 19], fill=color)
    d.ellipse([13, 13, 17, 17], fill=tuple(min(255, v + 130) for v in color))
    return im


ICONS = {
    "module_sensor": module((70, 214, 130), sensor), "module_shield": module((80, 160, 255), shield), "module_servo": module((255, 140, 60), servo),
    "module_legs": module((250, 206, 70), legs), "module_solar": module((66, 120, 230), solar),
    "module_vision": module((88, 224, 138), vision), "module_target": module((255, 90, 74), target), "module_suit": module((150, 170, 190), suit),
    "module_magnet": module((230, 66, 58), magnet), "module_charger": module((255, 216, 74), charger), "module_blast": module((255, 96, 40), blast),
    "module_drill": module((190, 206, 220), drill), "module_plasma": module((190, 110, 255), plasma), "module_claw": module((240, 170, 60), claw), "module_welder": module((120, 210, 255), welder),
    "module_dash": module((255, 150, 50), dash), "module_grip": module((90, 220, 200), grip), "module_turbo": module((90, 180, 255), turbo),
    "module_blink": module((176, 112, 255), blink), "module_home": module((110, 230, 150), home),
    "module_light": module((255, 208, 112), light), "module_wave": module((95, 216, 255), wave), "module_echo": module((196, 140, 255), echo),
    "core_supercapacitor": core((255, 176, 48), 1), "core_arc": core((77, 255, 224), 2), "core_antimatter": core((255, 90, 200), 3),
}
M, V = "modtek:", "minecraft:"
RECIPES = {
    "module_sensor": (["XSX", "QCQ", "XGX"], {"X": M + "steel_plate", "S": V + "spyglass", "Q": M + "piezo_crystal", "C": M + "circuit_die", "G": V + "redstone"}),
    "module_shield": (["XMX", "QCQ", "XEX"], {"X": M + "titanium_plate", "M": M + "coil_magnet", "Q": M + "piezo_crystal", "C": M + "circuit_die", "E": M + "energy_cube_t2"}),
    "module_servo": (["XBX", "HCH", "XBX"], {"X": M + "steel_plate", "B": M + "armored_bearing", "H": M + "hardened_shaft", "C": M + "circuit_die"}),
    "module_legs": (["XPX", "HCH", "XPX"], {"X": M + "steel_plate", "P": V + "piston", "H": M + "titanium_shaft", "C": M + "circuit_die"}),
    "module_solar": (["WWW", "WCW", "XKX"], {"W": M + "silicon_wafer", "X": M + "steel_plate", "K": M + "copper_contact_strip", "C": M + "circuit_die"}),
    "module_vision": (["XGX", "ACA", "XQX"], {"X": M + "steel_plate", "G": V + "ender_eye", "A": V + "amethyst_shard", "C": M + "circuit_die", "Q": M + "piezo_crystal"}),
    "module_target": (["XSX", "RCR", "XTX"], {"X": M + "steel_plate", "S": V + "spyglass", "R": V + "target", "C": M + "circuit_die", "T": M + "contact_pin"}),
    "module_suit": (["XNX", "OCO", "XNX"], {"X": M + "titanium_plate", "N": V + "obsidian", "O": M + "cladding_plate", "C": M + "circuit_die"}),
    "module_magnet": (["XMX", "MCM", "XRX"], {"X": M + "steel_plate", "M": M + "coil_magnet", "C": M + "circuit_die", "R": V + "redstone"}),
    "module_charger": (["XKX", "ECE", "XKX"], {"X": M + "steel_plate", "K": M + "copper_contact_strip", "E": M + "energy_cube_t1", "C": M + "circuit_die"}),
    "module_blast": (["XTX", "ICI", "XEX"], {"X": M + "titanium_plate", "T": V + "tnt", "I": M + "exotic_isotope", "C": M + "circuit_die", "E": M + "energy_cube_t2"}),
    "module_drill": (["XHX", "BCB", " D "], {"X": M + "steel_plate", "H": M + "hardened_shaft", "B": M + "armored_bearing", "C": M + "circuit_die", "D": M + "lathe_bit_diamond"}),
    "module_plasma": (["XNX", "MCM", "XAX"], {"X": M + "titanium_plate", "N": M + "neon_canister", "M": M + "coil_magnet", "C": M + "circuit_die", "A": M + "electrode_tungsten"}),
    "module_claw": (["XPX", "HCH", "XLX"], {"X": M + "steel_plate", "P": V + "sticky_piston", "H": M + "hardened_shaft", "C": M + "circuit_die", "L": M + "grapple_hook"}),
    "module_welder": (["XGX", "ACA", "XEX"], {"X": M + "steel_plate", "G": M + "argon_canister", "A": M + "electrode_graphite", "C": M + "circuit_die", "E": M + "energy_cube_t1"}),
    "module_dash": (["XPX", "TCT", "XBX"], {"X": M + "steel_plate", "P": V + "piston", "T": M + "titanium_shaft", "C": M + "circuit_die", "B": V + "blaze_rod"}),
    "module_grip": (["XSX", "SCS", "XMX"], {"X": M + "steel_plate", "S": V + "slime_ball", "C": M + "circuit_die", "M": M + "coil_magnet"}),
    "module_turbo": (["XHX", "FCF", "XHX"], {"X": M + "titanium_plate", "H": M + "titanium_shaft", "F": M + "atomized_fuel", "C": M + "circuit_die"}),
    "module_blink": (["XPX", "ICI", "XPX"], {"X": M + "titanium_plate", "P": V + "ender_pearl", "I": M + "exotic_isotope", "C": M + "circuit_die"}),
    "module_home": (["XEX", "LCL", "XIX"], {"X": M + "titanium_plate", "E": V + "ender_eye", "L": V + "lodestone", "C": M + "circuit_die", "I": M + "exotic_isotope"}),
    "module_light": (["XGX", "SCS", "XRX"], {"X": M + "steel_plate", "G": M + "borosilicate_glass", "S": V + "amethyst_shard", "C": M + "circuit_die", "R": M + "resonator_crystal"}),
    "module_wave": (["XRX", "MCM", "XNX"], {"X": M + "steel_plate", "R": M + "resonator_crystal", "M": M + "coil_magnet", "C": M + "circuit_die", "N": V + "note_block"}),
    "module_echo": (["XRX", "DCD", "XKX"], {"X": M + "titanium_plate", "R": M + "resonator_crystal", "D": M + "drive_500gb", "C": M + "circuit_die", "K": M + "piezo_crystal"}),
    "core_supercapacitor": (["XMX", "KEK", "XMX"], {"X": M + "titanium_plate", "M": M + "coil_magnet", "K": M + "copper_contact_strip", "E": M + "energy_cube_t3"}),
    "core_arc": (["TAT", "NSN", "TET"], {"T": M + "titanium_silicon_ingot", "A": M + "electrode_tungsten", "N": M + "noble_gas_canister", "S": M + "core_supercapacitor", "E": M + "energy_cube_t4"}),
    "core_antimatter": (["IMI", "ICI", "IDI"], {"I": M + "exotic_isotope", "M": M + "accelerator_supermagnet", "C": M + "core_arc", "D": M + "drive_50tb"}),
}


def main():
    os.makedirs(R, exist_ok=True)
    sheet = Image.new("RGB", (8 * 140, 4 * 140), (44, 50, 58))
    for i, (n, im) in enumerate(ICONS.items()):
        im.save(os.path.join(A, "textures/item", n + ".png"))
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + n}}, open(os.path.join(A, "models/item", n + ".json"), "w"), indent=1)
        pat, key = RECIPES[n]
        json.dump({"type": "modtek:assembly", "category": "misc", "pattern": pat, "key": {k: {"item": v} for k, v in key.items()}, "result": {"item": "modtek:" + n, "count": 1}}, open(os.path.join(R, n + ".json"), "w"), indent=1)
        big = im.resize((128, 128), Image.NEAREST)
        sheet.paste(big, (6 + i % 8 * 140, 6 + i // 8 * 140), big)
    sheet.save(os.path.join(HERE, "previa.png"))
    plate = Image.new("RGBA", (16, 16), (224, 228, 232, 255))                     # chapa clara, tingida no jogo: borda, brilho em cima, sombra embaixo
    d = ImageDraw.Draw(plate)
    for y in range(16): d.line([(0, y), (15, y)], fill=(238 - y * 3,) * 3 + (255,))
    d.rectangle([0, 0, 15, 15], outline=(150, 154, 160, 255))
    d.line([(1, 1), (14, 1)], fill=(255, 255, 255, 255))
    d.line([(1, 14), (14, 14)], fill=(172, 176, 182, 255))
    plate.save(os.path.join(A, "textures/entity/rig.png"))
    print("ok", len(ICONS))


if __name__ == "__main__":
    main()
