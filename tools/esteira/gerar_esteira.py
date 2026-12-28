"""
Esteira a FE: longarinas de madeira com friso de latao, roletes de aco e lona com setas (a lona anda pela textura animada:
2 texels por tick, a mesma velocidade dos itens). Gera modelo, textura, estado, receita, drop e textos; e as chapas do Martelo.
Uso: python tools/esteira/gerar_esteira.py
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403

D = os.path.join(ROOT, "src", "main", "resources", "data")
TB = os.path.join(ASSETS, "textures", "block")


def lona(k):
    """Um quadro da lona: borracha escura, ripas e seta para a frente (v = 0)."""
    im = Image.new("RGBA", (32, 32))
    for y in range(32):
        w = (y + 2 * k) % 16
        for x in range(32):
            c = (62, 58, 70) if w not in (0, 15) else (88, 80, 88) if w == 0 else (38, 36, 48)
            d = abs(x - 15.5) - .5
            if 4 <= w - d < 7 and d < 6:
                c = (246, 190, 88) if w - d < 6 else (176, 116, 48)
            if x in (4, 27):
                c = tuple(int(v * .75) for v in c)
            im.putpixel((x, y), c + (255,))
    return im


def modelo():
    familia("mecanica")
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
    b = Model(1)
    for x in ((0, 2), (14, 16)):
        d = (.5, 2) if x[0] == 0 else (14, 15.5)
        b.part("longarina", "F", x, (3, 4.5), (0, 16), style="plain")
        b.part("luz", "A", d, (4.5, 5), (0, 16), style="glow", emissive=True)          # filete que acende com a esteira ligada
        b.part("longarina", "M", x, (5, 7), (0, 16), style="plain")
        for z in (3, 12):
            b.part("grampo", "S", (0, 2) if x[0] == 0 else (14, 16), (5, 8), (z, z + 1.5), style="rivet")
        b.part("friso", "B", x, (7, 7.5), (0, 16), style="pipe")
        for z in ((1, 3.5), (12.5, 15)):
            b.part("perna", "F", x, (1, 3), z)
            b.part("sapata", "S", x, (0, 1), (z[0] - .5, z[1] + .5))
    for z in (3, 7, 11):
        b.part("rolete", "S", (2, 14), (3.5, 5), (z, z + 2), style="pipe")
    b.part("lona", "K", (2, 14), (5, 7), (0, 16), style="plain")
    export("conveyor", b, vs, HERE, None)


LUZ = {}


def main():
    RAMP["K"] = [(30, 28, 38), (38, 36, 48), (62, 58, 70), (76, 70, 82), (88, 80, 88)]
    modelo()
    lona(0).save(os.path.join(TB, "conveyor_belt.png"))
    tira = Image.new("RGBA", (32, 32 * 8))
    for k in range(8):
        tira.paste(lona(k), (0, 32 * k))
    tira.save(os.path.join(TB, "conveyor_belt_on.png"))
    write_json(os.path.join(TB, "conveyor_belt_on.png.mcmeta"), {"animation": {"frametime": 1}})
    mp = os.path.join(ASSETS, "models", "block", "conveyor.json")
    m = json.load(open(mp, encoding="utf-8"))
    for e in m["elements"]:
        if e["name"] == "lona":
            e["faces"]["up"] = {"uv": [2, 0, 14, 16], "texture": "#lona"}
    for suf in ("", "_on"):
        for e in m["elements"]:
            if e["name"] == "luz" and not suf:
                LUZ[id(e)] = e.pop("forge_data", None)
            elif id(e) in LUZ and LUZ[id(e)]:
                e["forge_data"] = LUZ[id(e)]
        m["textures"]["lona"] = "modtek:block/conveyor_belt" + suf
        write_json(mp.replace("conveyor.json", f"conveyor{suf}.json"), m)
    ip = os.path.join(ASSETS, "models", "item", "conveyor.json")
    it = json.load(open(ip, encoding="utf-8"))
    write_json(ip, {"parent": "modtek:block/conveyor", "display": it["display"]})
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    write_json(os.path.join(ASSETS, "blockstates", "conveyor.json"), {"variants": {
        f"facing={f},running={r}": {"model": "modtek:block/conveyor" + ("_on" if r == "true" else ""), **({"y": y} if y else {})}
        for f, y in rot.items() for r in ("false", "true")}})
    write_json(os.path.join(D, "modtek", "loot_tables", "blocks", "conveyor.json"), {"type": "minecraft:block", "pools": [{
        "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": "modtek:conveyor"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write_json(os.path.join(D, "modtek", "recipes", "conveyor.json"), {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["LLL", "IRI"],
        "key": {"L": {"item": "minecraft:leather"}, "I": {"tag": "forge:ingots/iron"}, "R": {"item": "minecraft:redstone"}}, "result": {"item": "modtek:conveyor", "count": 8}})
    tp = os.path.join(D, "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    t = json.load(open(tp, encoding="utf-8"))
    if "modtek:conveyor" not in t["values"]:
        t["values"].append("modtek:conveyor")
        write_json(tp, t)
    for n in ("iron", "copper", "brass", "steel", "titanium"):          # chapa forjada: 1 lingote (na bancada sao 2)
        write_json(os.path.join(D, "modtek", "recipes", "resonant_crushing", f"forge_{n}_plate.json"), {"type": "modtek:resonant_crushing", "input": {"tag": "forge:ingots/" + n},
            "count": 1, "profile": "crush", "tier": 1, "time": 5, "result": {"item": f"modtek:{n}_plate", "count": 1}})
    for lid, nome in (("pt_br", "Esteira"), ("en_us", "Conveyor Belt")):
        p = os.path.join(ASSETS, "lang", lid + ".json")
        d = json.load(open(p, encoding="utf-8"))
        d["block.modtek.conveyor"] = nome
        with open(p, "w", encoding="utf-8", newline="\n") as fh:
            json.dump(d, fh, indent=2, ensure_ascii=False)
            fh.write("\n")


main()
