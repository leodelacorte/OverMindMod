"""
Area 7 da beleza: estrutura no mundo - Oficina Abandonada (mostra o estilo do mod logo no comeco do jogo).
Ruina 9x6x7 nos blocos de Oficina: piso de chapa e azulejo, vigas nos cantos, paredes de painel com buracos,
vidracas quebradas, teto pela metade, faixa de aviso na porta, teia, bigorna lascada e um bau com loot do mod.
Gera: data/modtek/structures/oficina_abandonada.nbt, worldgen (structure, structure_set, template_pool), a tag de
biomas e a loot table do bau. Uso: python tools/mundo/gerar_oficina.py
"""
import gzip
import io
import json
import os
import random
import struct
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "simulacoes"))
from gerar_simulacoes import COMP, INT, LIST, ROOT, STR, _payload, _str  # noqa: E402

D = os.path.join(ROOT, "src", "main", "resources", "data", "modtek")
M = "modtek:"
LOOT = "modtek:chests/oficina_abandonada"


def wj(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(o, f, indent=1)
        f.write("\n")


def oficina():
    rnd = random.Random(1912)
    b, nbt = {}, {}
    W, H, L = 9, 6, 7
    for x in range(W):                                             # interior e arredores vazios: limpa o terreno
        for y in range(1, H):
            for z in range(L):
                b[(x, y, z)] = "air"
    for x in range(W):
        for z in range(L):
            r = rnd.random()
            b[(x, 0, z)] = M + ("workshop_tread_plate" if (x + z) % 3 == 0 else "workshop_tiles") if r > .12 else \
                ("mossy_cobblestone" if r > .05 else "cobblestone")
    b[(4, 0, 0)] = M + "workshop_hazard"
    b[(3, 0, 0)] = b[(5, 0, 0)] = M + "workshop_hazard"
    for x in (0, W - 1):                                           # vigas nos cantos
        for z in (0, L - 1):
            for y in range(1, 5):
                b[(x, y, z)] = M + "workshop_beam[axis=y]"
    for y in range(1, 4):                                          # paredes
        for x in range(1, W - 1):
            for z in (0, L - 1):
                b[(x, y, z)] = M + "workshop_panel"
        for z in range(1, L - 1):
            for x in (0, W - 1):
                b[(x, y, z)] = M + "workshop_panel"
    for y in (1, 2):                                               # porta
        b[(4, y, 0)] = "air"
    for z in (2, 3, 4):                                            # janelas (vidraca nos lados x)
        b[(0, 2, z)] = M + "workshop_glass_pane[north=true,south=true]"
        b[(W - 1, 2, z)] = M + "workshop_glass_pane[north=true,south=true]"
    b[(0, 2, 3)] = "air"                                           # vidro quebrado
    b[(W - 1, 2, 4)] = "air"
    for x, y, z in ((1, 3, 0), (2, 3, 0), (7, 3, 6), (8, 3, 3), (6, 3, 0), (0, 3, 5)):   # buracos de ruina
        b[(x, y, z)] = "air"
    for x in range(W):                                             # teto: viga no meio e meio telhado
        b[(x, 4, 3)] = M + "workshop_beam[axis=x]"
    for x in range(1, W - 1):
        for z in range(1, L - 1):
            if z < 3 and rnd.random() > .25:
                b[(x, 4, z)] = M + "workshop_panel_slab[type=bottom]"
    b[(4, 3, 6)] = M + "workshop_lamp"
    # moveis
    b[(1, 1, 5)] = "chest[facing=south]"
    nbt[(1, 1, 5)] = {"id": STR("minecraft:chest"), "LootTable": STR(LOOT)}
    b[(2, 1, 5)] = "barrel[facing=up]"
    b[(7, 1, 5)] = "crafting_table"
    b[(7, 1, 1)] = "chipped_anvil[facing=west]"
    b[(6, 1, 5)] = M + "workshop_grate"
    b[(6, 2, 5)] = M + "workshop_grate"
    b[(1, 1, 1)] = M + "workshop_railing[north=true,south=true]"
    b[(1, 1, 2)] = M + "workshop_railing[north=true,south=true]"
    for p in ((1, 3, 1), (7, 3, 5), (4, 3, 5), (7, 2, 1)):
        b[p] = "cobweb"
    return b, nbt, (W, H, L)


def gravar(path, blocks, nbt, size):
    palette, idx = [], {}
    for st in blocks.values():
        if st not in idx:
            idx[st] = len(palette)
            palette.append(st)

    def pal(st):
        name, _, props = st.partition("[")
        d = {"Name": STR(name if ":" in name else "minecraft:" + name)}
        if props:
            d["Properties"] = COMP({k: STR(v) for k, v in (p.split("=") for p in props.rstrip("]").split(","))})
        return d

    def ent(p, s):
        e = {"pos": LIST(3, list(p)), "state": INT(idx[s])}
        if p in nbt:
            e["nbt"] = COMP(nbt[p])
        return e
    root = {"DataVersion": INT(3465), "size": LIST(3, list(size)), "palette": LIST(10, [pal(p) for p in palette]),
            "blocks": LIST(10, [ent(p, s) for p, s in sorted(blocks.items())]), "entities": LIST(10, [])}
    raw = struct.pack(">b", 10) + _str("") + _payload(COMP(root))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    buf = io.BytesIO()
    with gzip.GzipFile(fileobj=buf, mode="wb", mtime=0) as gz:
        gz.write(raw)
    open(path, "wb").write(buf.getvalue())


def dados():
    wj(os.path.join(D, "worldgen", "structure", "oficina_abandonada.json"), {
        "type": "minecraft:jigsaw", "biomes": "#modtek:has_structure/oficina_abandonada", "step": "surface_structures",
        "spawn_overrides": {}, "terrain_adaptation": "beard_thin", "start_pool": "modtek:oficina_abandonada/inicio", "size": 1,
        "start_height": {"absolute": 0}, "project_start_to_heightmap": "WORLD_SURFACE_WG", "max_distance_from_center": 80,
        "use_expansion_hack": False})
    wj(os.path.join(D, "worldgen", "template_pool", "oficina_abandonada", "inicio.json"), {
        "fallback": "minecraft:empty", "elements": [{"weight": 1, "element": {"element_type": "minecraft:single_pool_element",
            "location": "modtek:oficina_abandonada", "processors": "minecraft:empty", "projection": "rigid"}}]})
    wj(os.path.join(D, "worldgen", "structure_set", "oficina_abandonada.json"), {
        "structures": [{"structure": "modtek:oficina_abandonada", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 40, "separation": 14, "salt": 73519284}})
    wj(os.path.join(D, "tags", "worldgen", "biome", "has_structure", "oficina_abandonada.json"), {"replace": False, "values": [
        "minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:savanna", "minecraft:forest",
        "minecraft:birch_forest", "minecraft:taiga", "minecraft:snowy_plains", "minecraft:desert"]})
    item = lambda n, w, lo, hi: {"type": "minecraft:item", "name": n, "weight": w,
                                 "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]}
    wj(os.path.join(D, "loot_tables", "chests", "oficina_abandonada.json"), {"type": "minecraft:chest", "pools": [
        {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
            item("modtek:brass_ingot", 10, 2, 6), item("modtek:brass_plate", 8, 1, 4), item("modtek:iron_plate", 10, 2, 5),
            item("modtek:copper_plate", 8, 1, 4), item("modtek:tin_ingot", 8, 2, 5), item("modtek:zinc_ingot", 8, 2, 5),
            item("modtek:bearing_ring", 4, 1, 2), item("minecraft:redstone", 8, 2, 8), item("minecraft:iron_ingot", 6, 1, 4),
            item("minecraft:bread", 5, 1, 3)]},
        {"rolls": 1, "entries": [item("modtek:workshop_hazard", 3, 2, 6), item("modtek:workshop_tread_plate", 3, 4, 12),
                                 item("modtek:workshop_glass_pane", 3, 4, 12), {"type": "minecraft:empty", "weight": 4}]}]})


if __name__ == "__main__":
    b, nbt, size = oficina()
    gravar(os.path.join(D, "structures", "oficina_abandonada.nbt"), b, nbt, size)
    dados()
    print("oficina abandonada:", sum(1 for s in b.values() if s != "air"), "blocos")
