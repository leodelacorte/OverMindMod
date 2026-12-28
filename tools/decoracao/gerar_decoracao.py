"""
Blocos de construcao das 3 Eras: painel (+ escada e laje), piso, grade, viga, vidro, luminaria e corrimao.
Textura 32x32 limpa: poucas formas grandes, luz so de cima, sem ruido. Gera texturas, modelos, blockstates, drops,
receitas, textos e a previa (parede montada de cada Era).
Uso: python tools/decoracao/gerar_decoracao.py
"""
import json
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.abspath(os.path.join(HERE, "..", "..", "src", "main", "resources"))
A, D = os.path.join(RES, "assets", "modtek"), os.path.join(RES, "data", "modtek")
N = 32
T = (0, 0, 0, 0)


def h(s):
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


# moldura e chapa: [sombra, base, luz]; detalhe: idem; luz: [fundo, base, nucleo]
ERAS = {
    "workshop": {"nome": ("de Oficina", "Workshop"), "m": ["2b2e33", "4a5059", "6a727c"], "c": ["535a63", "666e78", "7f8892"], "d": ["8a6630", "c89b54", "eccb92"],
                 "l": ["c26a08", "ffb347", "fff0cc"], "v": ["3a3f46", "aab4be"], "mat": "minecraft:cobbled_deepslate", "metal": "modtek:iron_plate", "luz": 14},
    "ceramic": {"nome": ("de Cerâmica", "Ceramic"), "m": ["5c5f60", "7f8383", "a4a8a6"], "c": ["c3bfb4", "dcd8cd", "f1eee6"], "d": ["8f6a33", "c9a05a", "edd09a"],
                "l": ["5fb4d6", "b4e8fa", "f4fdff"], "v": ["7f8383", "d6eef5"], "mat": "minecraft:white_terracotta", "metal": "modtek:brass_plate", "luz": 15},
    "titanium": {"nome": ("de Titânio", "Titanium"), "m": ["1d2026", "363c47", "525a68"], "c": ["3d434e", "4d5461", "646d7c"], "d": ["aeb6c0", "e4e8ec", "ffffff"],
                 "l": ["1a6f82", "35d6f0", "d2fbff"], "v": ["1d2026", "8fe6f6"], "mat": "minecraft:polished_deepslate", "metal": "modtek:titanium_plate", "luz": 15},
}
PECAS = {"panel": ("Painel", "Panel"), "panel_stairs": ("Escada de Painel", "Panel Stairs"), "panel_slab": ("Laje de Painel", "Panel Slab"), "tiles": ("Piso", "Floor Tiles"),
         "grate": ("Grade", "Grate"), "beam": ("Viga", "Beam"), "glass": ("Vidro", "Glass"), "lamp": ("Luminária", "Lamp"), "railing": ("Corrimão", "Railing")}


class Tex:
    def __init__(self, bg=T):
        self.im = Image.new("RGBA", (N, N), bg if len(bg) == 4 else bg + (255,))

    def r(self, x0, y0, x1, y1, c):
        c = c if len(c) == 4 else c + (255,)
        for y in range(max(0, y0), min(N, y1)):
            for x in range(max(0, x0), min(N, x1)):
                self.im.putpixel((x, y), c)
        return self

    def bevel(self, x0, y0, x1, y1, R, inset=False):
        lo, base, hi = R
        if inset:
            lo, hi = hi, lo
        self.r(x0, y0, x1, y1, base).r(x0, y0, x1, y0 + 1, hi).r(x0, y1 - 1, x1, y1, lo)
        return self

    def rivet(self, x, y, R):
        return self.r(x, y, x + 2, y + 2, R[1]).r(x, y, x + 1, y + 1, R[2]).r(x + 1, y + 1, x + 2, y + 2, R[0])


def mixc(a, b, t):
    return tuple(round(p + (q - p) * t) for p, q in zip(a, b))


def texturas(e):
    p = ERAS[e]
    m, c, d, l, v = ([h(x) for x in p[k]] for k in "mcdlv")
    out = {}
    # painel: moldura fina + chapa lisa com leve degrade + 4 rebites
    t = Tex().bevel(0, 0, 32, 32, m).bevel(2, 2, 30, 30, c)
    for y in range(3, 29):
        t.r(3, y, 29, y + 1, mixc(mixc(c[1], c[2], .25), mixc(c[1], c[0], .35), (y - 3) / 26))
    for x in (4, 26):
        for y in (4, 26):
            t.rivet(x, y, d)
    out["panel"] = t
    # piso: 4 placas com vinco antiderrapante
    t = Tex(m[0])
    for i in range(2):
        for j in range(2):
            x, y = i * 16, j * 16
            t.bevel(x, y, x + 15, y + 15, m)
            for k in range(3):
                for q in range(3):
                    cx, cy = x + 3 + k * 4, y + 3 + q * 4
                    if (k + q) % 2 == 0:
                        t.r(cx, cy + 1, cx + 2, cy + 2, m[2]).r(cx + 1, cy, cx + 2, cy + 1, m[2])
                    else:
                        t.r(cx, cy, cx + 1, cy + 1, m[2]).r(cx + 1, cy + 1, cx + 2, cy + 2, m[2])
    out["tiles"] = t
    # grade: barras com vao de verdade
    t = Tex()
    for y in range(3, 29, 6):
        t.r(0, y, 32, y + 2, m[1]).r(0, y, 32, y + 1, m[2])
    for x in range(3, 29, 6):
        t.r(x, 0, x + 2, 32, c[1]).r(x, 0, x + 1, 32, c[2])
    t.r(0, 0, 32, 2, m[1]).r(0, 0, 32, 1, m[2]).r(0, 30, 32, 32, m[0]).r(0, 0, 2, 32, m[1]).r(30, 0, 32, 32, m[1])
    for x in (0, 30):
        for y in (0, 30):
            t.rivet(x, y, d)
    out["grate"] = t
    # viga: abas grossas, alma recuada, nervura e rebites
    t = Tex(m[0]).bevel(0, 0, 32, 32, m)
    t.r(0, 0, 6, 32, m[1]).r(26, 0, 32, 32, m[1]).r(0, 0, 1, 32, m[2]).r(26, 0, 27, 32, m[2]).r(5, 0, 6, 32, m[0]).r(31, 0, 32, 32, m[0])
    t.r(6, 0, 26, 32, mixc(m[0], m[1], .35)).r(6, 0, 8, 32, m[0])
    t.r(6, 14, 26, 18, m[1]).r(6, 14, 26, 15, m[2]).r(6, 18, 26, 19, m[0])
    for y in (3, 11, 19, 27):
        t.rivet(2, y, d).rivet(28, y, d)
    out["beam"] = t
    t = Tex(m[0]).bevel(0, 0, 32, 32, m).r(6, 6, 26, 26, mixc(m[0], (0, 0, 0), .45)).r(0, 0, 32, 6, m[1]).r(0, 26, 32, 32, m[1]).r(13, 6, 19, 26, m[1]).r(13, 6, 14, 26, m[2])
    t.r(0, 0, 32, 1, m[2])
    out["beam_end"] = t
    # vidro: caixilho fino e dois reflexos
    t = Tex().r(0, 0, 32, 2, m[1]).r(0, 0, 32, 1, m[2]).r(0, 30, 32, 32, m[0]).r(0, 0, 2, 32, m[1]).r(30, 0, 32, 32, m[1])
    for a, w in ((0, 3), (5, 1)):
        for k in range(8):
            t.r(6 + k + a, 13 - k, 6 + k + a + w, 14 - k, v[1] if k % 2 == 0 or w == 3 else v[1])
    t.r(25, 25, 27, 26, v[1]).r(26, 24, 27, 25, v[1])
    for x in (0, 30):
        for y in (0, 30):
            t.rivet(x, y, d)
    out["glass"] = t
    # luminaria: moldura + difusor aceso com grelha
    t = Tex().bevel(0, 0, 32, 32, m).r(3, 3, 29, 29, d[0]).bevel(4, 4, 28, 28, d, inset=False).r(6, 6, 26, 26, l[0])
    for y in range(7, 25):
        for x in range(7, 25):
            k = max(abs(x - 15.5), abs(y - 15.5)) / 9
            t.im.putpixel((x, y), mixc(l[2], l[1], k ** 1.5) + (255,))
    for x in (12, 19):
        t.r(x, 6, x + 1, 26, mixc(l[1], l[0], .55))
    out["lamp"] = t
    # corrimao: passa-mao, barra do meio e montantes
    t = Tex().r(0, 2, 32, 6, d[1]).r(0, 2, 32, 3, d[2]).r(0, 5, 32, 6, d[0]).r(0, 16, 32, 18, m[1]).r(0, 16, 32, 17, m[2]).r(0, 28, 32, 31, m[1]).r(0, 28, 32, 29, m[2])
    t.r(14, 2, 18, 32, m[1]).r(14, 6, 15, 32, m[2]).r(17, 6, 18, 32, m[0]).r(13, 2, 19, 7, d[1]).r(13, 2, 19, 3, d[2])
    out["railing"] = t
    for k, x in out.items():
        x.im.save(os.path.join(A, "textures", "block", f"{e}_{k}.png"))
    return out


def wj(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(o, f, indent=1, ensure_ascii=False)
        f.write("\n")


def modelos(e):
    B = lambda s: f"modtek:block/{e}_{s}"
    M = lambda n, o: wj(os.path.join(A, "models", "block", f"{e}_{n}.json"), o)
    I = lambda n, par: wj(os.path.join(A, "models", "item", f"{e}_{n}.json"), {"parent": par})
    S = lambda n, o: wj(os.path.join(A, "blockstates", f"{e}_{n}.json"), o)
    cut = {"render_type": "minecraft:cutout"}
    for n in ("panel", "tiles", "lamp"):
        M(n, {"parent": "minecraft:block/cube_all", "textures": {"all": B(n)}})
    for n in ("grate", "glass"):
        M(n, {"parent": "minecraft:block/cube_all", "textures": {"all": B(n)}, **cut})
    for n in ("panel", "tiles", "lamp", "grate", "glass"):
        S(n, {"variants": {"": {"model": B(n)}}})
        I(n, B(n))
    tri = {"bottom": B("panel"), "top": B("panel"), "side": B("panel")}
    for suf, par in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
        M("panel_stairs" + suf, {"parent": "minecraft:block/" + par, "textures": tri})
    var = {}
    rot = {"east": 0, "south": 90, "west": 180, "north": 270}
    for f, y in rot.items():
        for half in ("bottom", "top"):
            for sh, suf, left in (("straight", "", 0), ("inner_left", "_inner", 1), ("inner_right", "_inner", 0), ("outer_left", "_outer", 1), ("outer_right", "_outer", 0)):
                yy = y
                if sh != "straight":
                    yy = (y - 90 * left) % 360 if half == "bottom" else (y + 90 * (1 - left)) % 360
                o = {"model": B("panel_stairs" + suf)}
                if half == "top":
                    o["x"] = 180
                if yy:
                    o["y"] = yy
                if len(o) > 1:
                    o["uvlock"] = True
                var[f"facing={f},half={half},shape={sh}"] = o
    S("panel_stairs", {"variants": var})
    I("panel_stairs", B("panel_stairs"))
    M("panel_slab", {"parent": "minecraft:block/slab", "textures": tri})
    M("panel_slab_top", {"parent": "minecraft:block/slab_top", "textures": tri})
    S("panel_slab", {"variants": {"type=bottom": {"model": B("panel_slab")}, "type=top": {"model": B("panel_slab_top")}, "type=double": {"model": B("panel")}}})
    I("panel_slab", B("panel_slab"))
    M("beam", {"parent": "minecraft:block/cube_column", "textures": {"end": B("beam_end"), "side": B("beam")}})
    M("beam_horizontal", {"parent": "minecraft:block/cube_column_horizontal", "textures": {"end": B("beam_end"), "side": B("beam")}})
    S("beam", {"variants": {"axis=y": {"model": B("beam")}, "axis=z": {"model": B("beam_horizontal"), "x": 90}, "axis=x": {"model": B("beam_horizontal"), "x": 90, "y": 90}}})
    I("beam", B("beam"))
    for n in ("post_ends", "post", "cap", "cap_alt", "side", "side_alt"):
        M("railing_" + n, {"parent": "minecraft:block/iron_bars_" + n, "render_type": "minecraft:cutout_mipped",
                           "textures": {"particle": B("railing"), "bars": B("railing"), "edge": B("railing")}})
    R = lambda n, w=None, y=0: {**({"when": w} if w else {}), "apply": {"model": B("railing_" + n), **({"y": y} if y else {})}}
    no = {"north": "false", "south": "false", "east": "false", "west": "false"}
    S("railing", {"multipart": [R("post_ends"), R("post", no)] + [R("cap" + s, {**no, k: "true"}, y) for k, s, y in (("north", "", 0), ("east", "", 90), ("south", "_alt", 0), ("west", "_alt", 90))]
                  + [R("side" + s, {k: "true"}, y) for k, s, y in (("north", "", 0), ("east", "", 90), ("south", "_alt", 0), ("west", "_alt", 90))]})
    wj(os.path.join(A, "models", "item", f"{e}_railing.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": B("railing")}})


def dados(e):
    p = ERAS[e]
    it = lambda i: {"item": i}
    r = lambda n, o: wj(os.path.join(D, "recipes", "decoracao", f"{e}_{n}.json"), o)
    sh = lambda n, pat, key, c: r(n, {"type": "minecraft:crafting_shaped", "category": "building", "pattern": pat, "key": key, "result": {"item": f"modtek:{e}_{n}", "count": c}})
    P = it(f"modtek:{e}_panel")
    sh("panel", ["SSS", "SMS", "SSS"], {"S": it(p["mat"]), "M": it(p["metal"])}, 16)
    sh("glass", ["GGG", "GMG", "GGG"], {"G": it("minecraft:glass"), "M": it(p["metal"])}, 8)
    sh("lamp", [" P ", "PGP", " P "], {"P": P, "G": it("minecraft:glowstone")}, 4)
    for n, c in (("panel_stairs", 1), ("panel_slab", 2), ("tiles", 1), ("grate", 2), ("beam", 1), ("railing", 4)):
        r(n, {"type": "minecraft:stonecutting", "ingredient": P, "result": f"modtek:{e}_{n}", "count": c})
    sh2 = lambda n, pat, c: r(n + "_mesa", {"type": "minecraft:crafting_shaped", "category": "building", "pattern": pat, "key": {"P": P}, "result": {"item": f"modtek:{e}_{n}", "count": c}})
    sh2("panel_stairs", ["P  ", "PP ", "PPP"], 4)
    sh2("panel_slab", ["PPP"], 6)
    sh2("tiles", ["PP", "PP"], 4)
    sh2("railing", ["PPP", "PPP"], 16)
    for n in PECAS:
        ent = {"type": "minecraft:item", "name": f"modtek:{e}_{n}"}
        if n == "panel_slab":
            ent["functions"] = [{"function": "minecraft:set_count", "count": 2, "add": False,
                                 "conditions": [{"condition": "minecraft:block_state_property", "block": f"modtek:{e}_{n}", "properties": {"type": "double"}}]}]
        wj(os.path.join(D, "loot_tables", "blocks", f"{e}_{n}.json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [ent],
                                                                                                            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def textos():
    for i, lang in enumerate(("pt_br", "en_us")):
        f = os.path.join(A, "lang", lang + ".json")
        with open(f, encoding="utf-8") as fh:
            o = json.load(fh)
        for e, p in ERAS.items():
            for n, t in PECAS.items():
                o[f"block.modtek.{e}_{n}"] = f"{t[0]} {p['nome'][0]}" if i == 0 else f"{p['nome'][1]} {t[1]}"
        o["itemGroup.modtek.decor"] = ("ModTek: Construção", "ModTek: Building")[i]
        with open(f, "w", encoding="utf-8", newline="\n") as fh:
            json.dump(o, fh, indent=2, ensure_ascii=False)
            fh.write("\n")


def previa(tx):
    """Uma parede por Era: piso, painel, viga, vidro, luminaria e corrimao, do jeito que se usa."""
    W = ["bppppppb", "bpglglpb", "bpggggpb", "bpppplpb", "brrrrrrb", "tttttttt"]
    K = {"b": "beam", "p": "panel", "g": "glass", "l": "lamp", "r": "railing", "t": "tiles"}
    S = 2
    im = Image.new("RGBA", (3 * (8 * N * S + 16) + 16, 6 * N * S + 32 + N * S + 16), (30, 33, 39, 255))
    for k, e in enumerate(ERAS):
        ox = 16 + k * (8 * N * S + 16)
        back = Image.new("RGBA", (8 * N * S, 6 * N * S), (92, 112, 138, 255))
        im.paste(back, (ox, 16))
        for y, row in enumerate(W):
            for x, ch in enumerate(row):
                t = tx[e][K[ch]].im.resize((N * S, N * S), Image.NEAREST)
                im.alpha_composite(t, (ox + x * N * S, 16 + y * N * S))
        for j, n in enumerate(("panel", "tiles", "grate", "beam", "beam_end", "glass", "lamp", "railing")):
            im.alpha_composite(tx[e][n].im.resize((N * S, N * S), Image.NEAREST), (ox + j * N * S, 6 * N * S + 32))
    im.save(os.path.join(HERE, "previa_decoracao.png"))


if __name__ == "__main__":
    tx = {}
    for e in ERAS:
        tx[e] = texturas(e)
        modelos(e)
        dados(e)
    textos()
    previa(tx)
    print("ok", len(ERAS) * len(PECAS), "blocos")
