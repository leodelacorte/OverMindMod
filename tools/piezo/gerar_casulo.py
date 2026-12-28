"""
Casulo Piezoeletrico (Era 1): blocos naturais do cristal e a geracao de mundo.
  piezo_casing_stone  : rocha escura estriada (camadas horizontais) com veios ambar finos (casca do casulo)
  budding_piezo_block : matriz - a mesma rocha com cristais ambar incrustados (faz brotar os aglomerados)
  small/medium/large_piezo_bud, piezo_cluster : 4 estagios em cruz (como a ametista), prismas ambar
Tudo desenhado por geometria (sem ruido por pixel), 32 px por bloco, rampas da Era 1.
Tambem gera: modelos, blockstates, loot tables (aglomerado: Cristal Piezoeletrico com Fortuna), tags de picareta,
o geodo (configured/placed feature + biome modifier do Forge) e a receita do gerador. Previa em
tools/piezo/previa_casulo.png.

Uso: python tools/piezo/gerar_casulo.py
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import ASSETS, ROOT, WH, mix, mul, write_json, GRAFITE, AMBAR, A  # noqa: E402

DATA = os.path.join(ROOT, "src", "main", "resources", "data")
N = 32
ROCHA = [(30, 32, 38), (42, 45, 52), (56, 60, 68), (70, 75, 84), (86, 92, 102)]
AMB = [mul(AMBAR, .45), mul(AMBAR, .7), AMBAR, mix(AMBAR, WH, .35), mix(AMBAR, WH, .7)]


def stone_base():
    """Camadas horizontais (estrias) de alturas variadas, cada uma com quina de cima clara e base escura."""
    img = Image.new("RGBA", (N, N))
    p = img.load()
    bands = [4, 3, 5, 2, 4, 3, 4, 3, 4]                   # soma 32
    tones = [2, 1, 3, 1, 2, 0, 2, 1, 3]
    y = 0
    for h, t in zip(bands, tones):
        for yy in range(y, y + h):
            for x in range(N):
                wav = 1 if (x // 7 + yy) % 9 == 0 else 0   # leve ondulacao da camada
                c = ROCHA[min(4, t + 1)] if yy == y else ROCHA[max(0, t - 1)] if yy == y + h - 1 else ROCHA[t]
                p[x, (yy + wav) % N] = c + (255,)
        y += h
    for (x, yy) in ((5, 9), (20, 3), (27, 22), (11, 27), (16, 15)):   # fissuras curtas
        for k in range(3):
            p[(x + k) % N, yy] = ROCHA[0] + (255,)
    return img


def veins(img, seeds, bright=True):
    """Veios ambar finos (1 px) serpenteando na diagonal, com pontos brilhantes."""
    p = img.load()
    for (x0, y0, dx, length) in seeds:
        x, y = x0, y0
        for i in range(length):
            p[x % N, y % N] = (AMB[1] if i % 4 else AMB[2]) + (255,)
            if bright and i % 9 == 4:
                p[x % N, y % N] = AMB[4] + (255,)
            y += 1
            if i % 2 == 0:
                x += dx
            if i % 7 == 3:
                dx = -dx if abs(dx) else 1
    return img


def casing_stone():
    img = stone_base()
    return veins(img, [(4, 0, 1, 20), (22, 10, -1, 18), (15, 22, 1, 12)])


def facet_gem(d, cx, cy, w, h):
    """Cristal incrustado: losango facetado (claro a esquerda, medio a direita, sombra embaixo)."""
    top, bot, l, r = (cx, cy - h), (cx, cy + h), (cx - w, cy), (cx + w, cy)
    d.polygon([top, l, (cx, cy)], fill=AMB[3] + (255,))
    d.polygon([top, r, (cx, cy)], fill=AMB[2] + (255,))
    d.polygon([l, bot, (cx, cy)], fill=AMB[2] + (255,))
    d.polygon([r, bot, (cx, cy)], fill=AMB[1] + (255,))
    d.line([top, l, bot, r, top], fill=AMB[0] + (255,))
    d.point((cx - 1, cy - h + 2), fill=AMB[4] + (255,))


def budding():
    img = stone_base()
    veins(img, [(3, 0, 1, 14), (25, 14, -1, 16)], bright=False)
    d = ImageDraw.Draw(img)
    for (cx, cy, w, h) in ((8, 8, 4, 5), (23, 6, 3, 4), (17, 18, 5, 6), (6, 25, 3, 4), (27, 26, 4, 4)):
        d.ellipse([cx - w - 1, cy - h - 1, cx + w + 1, cy + h + 1], fill=ROCHA[0] + (255,))   # cavidade
        facet_gem(d, cx, cy, w, h)
    return img


def prism(d, base_x, base_y, w, h, lean):
    """Prisma de cristal em pe: duas faces (clara/media), ponta em V, contorno escuro."""
    tip = (base_x + lean, base_y - h)
    l0, r0 = (base_x - w, base_y), (base_x + w, base_y)
    l1, r1 = (base_x - w + lean, base_y - h + w + 1), (base_x + w + lean, base_y - h + w + 1)
    mid0, mid1 = (base_x, base_y), (base_x + lean, base_y - h + w + 1)
    d.polygon([l0, l1, tip, mid1, mid0], fill=AMB[3] + (255,))
    d.polygon([mid0, mid1, tip, r1, r0], fill=AMB[2] + (255,))
    d.line([l0, l1, tip, r1, r0], fill=AMB[0] + (255,))
    d.line([mid0, mid1, tip], fill=AMB[4] + (255,))


def cluster(stage):
    """Estagio 0..3: broto pequeno, medio, grande e aglomerado completo (cruz 32 x 32)."""
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    specs = [
        [(16, 31, 3, 7, 0)],
        [(13, 31, 3, 11, -1), (20, 31, 2, 7, 1)],
        [(10, 31, 3, 12, -2), (17, 31, 4, 17, 0), (24, 31, 3, 10, 2)],
        [(7, 31, 3, 13, -3), (13, 31, 3, 19, -1), (19, 31, 4, 25, 0), (26, 31, 3, 15, 3), (16, 31, 2, 9, 1)],
    ][stage]
    for (bx, by, w, h, lean) in specs:
        prism(d, bx, by, w, h, lean)
    return img


# ============================================================================================
# JSON
# ============================================================================================
CLUSTERS = ["small_piezo_bud", "medium_piezo_bud", "large_piezo_bud", "piezo_cluster"]


def models_and_states():
    for name in ("piezo_casing_stone", "budding_piezo_block"):
        write_json(os.path.join(ASSETS, "models", "block", name + ".json"),
                   {"parent": "minecraft:block/cube_all", "textures": {"all": "modtek:block/" + name}})
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "modtek:block/" + name})
        write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": {"": {"model": "modtek:block/" + name}}})
    rot = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
           "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270}}
    for name in CLUSTERS:
        write_json(os.path.join(ASSETS, "models", "block", name + ".json"),
                   {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout",
                    "textures": {"cross": "modtek:block/" + name}})
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:block/" + name}})
        write_json(os.path.join(ASSETS, "blockstates", name + ".json"),
                   {"variants": {f"facing={f}": dict({"model": "modtek:block/" + name}, **r) for f, r in rot.items()}})


def loot():
    lt = os.path.join(DATA, "modtek", "loot_tables", "blocks")
    silk = {"condition": "minecraft:match_tool", "predicate": {"enchantments": [{"enchantment": "minecraft:silk_touch",
                                                                               "levels": {"min": 1}}]}}
    write_json(os.path.join(lt, "piezo_casing_stone.json"), {"type": "minecraft:block", "pools": [
        {"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": "modtek:piezo_casing_stone"}],
         "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write_json(os.path.join(lt, "budding_piezo_block.json"), {"type": "minecraft:block"})        # como a ametista
    for name in CLUSTERS[:3]:                                                                     # brotos: so toque suave
        write_json(os.path.join(lt, name + ".json"), {"type": "minecraft:block", "pools": [
            {"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": "modtek:" + name}],
             "conditions": [silk]}]})
    write_json(os.path.join(lt, "piezo_cluster.json"), {"type": "minecraft:block", "pools": [{
        "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": "modtek:piezo_cluster", "conditions": [silk]},
            {"type": "minecraft:item", "name": "modtek:piezo_crystal",
             "conditions": [{"condition": "minecraft:match_tool", "predicate": {"tag": "minecraft:cluster_max_harvestables"}}],
             "functions": [{"function": "minecraft:set_count", "count": 2, "add": False},
                           {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"}]},
            {"type": "minecraft:item", "name": "modtek:piezo_crystal",
             "functions": [{"function": "minecraft:set_count", "count": 1, "add": False},
                           {"function": "minecraft:explosion_decay"}]}]}]}]})


def tags():
    tag = os.path.join(DATA, "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    with open(tag, encoding="utf-8") as f:
        obj = json.load(f)
    for name in ["piezo_generator", "piezo_casing_stone", "budding_piezo_block"] + CLUSTERS:
        if "modtek:" + name not in obj["values"]:
            obj["values"].append("modtek:" + name)
    with open(tag, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    write_json(os.path.join(DATA, "modtek", "loot_tables", "blocks", "piezo_generator.json"), {
        "type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0,
                                              "entries": [{"type": "minecraft:item", "name": "modtek:piezo_generator"}],
                                              "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def worldgen():
    """Casulo = geodo do vanilla com os nossos blocos; Y -40 a 30, raridade igual a do geodo de ametista (1 em 24)."""
    st = lambda n, props=None: {"Name": n, **({"Properties": props} if props else {})}
    simple = lambda n: {"type": "minecraft:simple_state_provider", "state": st(n)}
    wg = os.path.join(DATA, "modtek", "worldgen")
    write_json(os.path.join(wg, "configured_feature", "piezo_cocoon.json"), {
        "type": "minecraft:geode",
        "config": {
            "blocks": {
                "filling_provider": simple("minecraft:air"),
                "inner_layer_provider": simple("modtek:piezo_casing_stone"),
                "alternate_inner_layer_provider": simple("modtek:budding_piezo_block"),
                "middle_layer_provider": simple("minecraft:tuff"),
                "outer_layer_provider": simple("modtek:piezo_casing_stone"),
                "inner_placements": [st("modtek:" + n, {"facing": "up", "waterlogged": "false"}) for n in CLUSTERS],
                "cannot_replace": "#minecraft:features_cannot_replace",
                "invalid_blocks": "#minecraft:geode_invalid_blocks"},
            "layers": {"filling": 1.7, "inner_layer": 2.2, "middle_layer": 3.2, "outer_layer": 4.2},
            "crack": {"generate_crack_chance": 0.95, "base_crack_size": 2.0, "crack_point_offset": 2},
            "noise_multiplier": 0.05,
            "use_potential_placements_chance": 0.35,
            "use_alternate_layer0_chance": 0.083,
            "placements_require_layer0_alternate": True,
            "outer_wall_distance": {"type": "minecraft:uniform", "value": {"min_inclusive": 4, "max_inclusive": 6}},
            "distribution_points": {"type": "minecraft:uniform", "value": {"min_inclusive": 3, "max_inclusive": 4}},
            "point_offset": {"type": "minecraft:uniform", "value": {"min_inclusive": 1, "max_inclusive": 2}},
            "min_gen_offset": -16, "max_gen_offset": 16, "invalid_blocks_threshold": 1}})
    write_json(os.path.join(wg, "placed_feature", "piezo_cocoon.json"), {
        "feature": "modtek:piezo_cocoon",
        "placement": [
            {"type": "minecraft:rarity_filter", "chance": 24},
            {"type": "minecraft:in_square"},
            {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                                                          "min_inclusive": {"absolute": -40}, "max_inclusive": {"absolute": 30}}},
            {"type": "minecraft:biome"}]})
    write_json(os.path.join(DATA, "modtek", "forge", "biome_modifier", "piezo_cocoon.json"), {
        "type": "forge:add_features", "biomes": "#minecraft:is_overworld",
        "features": "modtek:piezo_cocoon", "step": "local_modifications"})


def recipe():
    write_json(os.path.join(DATA, "modtek", "recipes", "piezo_generator.json"), {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "pattern": ["BPB", "GRG", "III"],
        "key": {"B": {"tag": "forge:ingots/brass"}, "P": {"item": "minecraft:heavy_weighted_pressure_plate"},
                "G": {"item": "minecraft:iron_bars"}, "R": {"item": "minecraft:redstone"},
                "I": {"item": "minecraft:iron_ingot"}},
        "result": {"item": "modtek:piezo_generator"}})


def main():
    tex = os.path.join(ASSETS, "textures", "block")
    imgs = {"piezo_casing_stone": casing_stone(), "budding_piezo_block": budding()}
    for i, n in enumerate(CLUSTERS):
        imgs[n] = cluster(i)
    for n, im in imgs.items():
        im.save(os.path.join(tex, n + ".png"))
    models_and_states()
    loot()
    tags()
    worldgen()
    recipe()
    sheet = Image.new("RGB", (len(imgs) * 136 + 8, 152), (30, 33, 39))
    dr = ImageDraw.Draw(sheet)
    for i, (n, im) in enumerate(imgs.items()):
        big = im.resize((128, 128), Image.NEAREST)
        sheet.paste(big, (i * 136 + 8, 8), big)
        dr.text((i * 136 + 8, 138), n, fill=(200, 200, 200))
    sheet.save(os.path.join(HERE, "previa_casulo.png"))
    print("ok ->", os.path.join(HERE, "previa_casulo.png"))


if __name__ == "__main__":
    main()
