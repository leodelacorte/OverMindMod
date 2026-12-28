"""
Area 7 da beleza (mundo e construcao): pecas novas em cada familia (oficina, ceramica, titanio), no mesmo estilo:
  tread_plate chapa antiderrapante (piso industrial em losangos)
  panel_wall muro do painel
  glass_pane painel de vidro fino (vidraca), com borda na cor da moldura
  hazard     faixa de aviso: listras amarelas e pretas dentro da moldura
Separado de gerar_decoracao.py de proposito: aquele reescreve os blockstates de painel/piso e apagaria as variantes
de tools/texturas/gerar_variantes.py. Este so cria arquivos novos.
Uso: python tools/decoracao/gerar_decoracao_extra.py   (previa: tools/decoracao/previa_decoracao_extra.png)
"""
import json
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gerar_decoracao import A, D, ERAS, HERE, N, Tex, h, mixc, wj  # noqa: E402

PECAS = {"tread_plate": ("Chapa Antiderrapante", "Tread Plate"), "panel_wall": ("Muro de Painel", "Panel Wall"),
         "glass_pane": ("Painel de Vidro", "Glass Pane"), "hazard": ("Faixa de Aviso", "Hazard Stripes"),
         "panel_smooth": ("Painel Liso", "Smooth Panel")}
AMARELO = [h("a8780c"), h("e8b83a"), h("ffd970")]
PRETO = [h("16181b"), h("26282c"), h("3a3d42")]


def texturas(e):
    p = ERAS[e]
    m, c, d = ([h(x) for x in p[k]] for k in "mcd")
    out = {}
    # chapa antiderrapante: fundo liso + "graos" diagonais de 5 px em relevo, alternando a direcao (como chapa xadrez)
    t = Tex().bevel(0, 0, 32, 32, m)
    base = mixc(m[1], c[1], .3)
    t.r(1, 1, 31, 31, base)
    hi, lo = mixc(m[2], (255, 255, 255), .25), mixc(m[0], (0, 0, 0), .2)
    for j in range(4):
        for i in range(4):
            x0, y0 = 2 + i * 7 + (j % 2) * 3, 2 + j * 7
            up = (i + j) % 2 == 0
            for k in range(5):
                x, y = x0 + k, (y0 + 4 - k) if up else (y0 + k)
                if 1 <= x < 30 and 1 <= y < 30:
                    t.r(x, y, x + 1, y + 1, hi)
                    t.r(x, y + 1, x + 1, y + 2, lo)
    out["tread_plate"] = t
    # faixa de aviso: moldura do painel + listras diagonais de 5 px + rebites
    t = Tex().bevel(0, 0, 32, 32, m).bevel(2, 2, 30, 30, m, inset=True)
    for y in range(3, 29):
        for x in range(3, 29):
            band = ((x + y) // 5) % 2
            R = AMARELO if band == 0 else PRETO
            edge = (x + y) % 5
            t.im.putpixel((x, y), (R[2] if edge == 0 else R[0] if edge == 4 else R[1]) + (255,))
    for x in (4, 26):
        for y in (4, 26):
            t.rivet(x, y, d)
    out["hazard"] = t
    # borda da vidraca (topo do painel fino): faixa da moldura com brilho no meio
    t = Tex(m[1]).r(0, 0, 32, 1, m[2]).r(0, 31, 32, 32, m[0]).r(15, 0, 17, 32, m[2])
    out["glass_pane_top"] = t
    # painel liso: moldura do painel sem rebites; junto de outro igual a moldura some (ConnectedGlassModel, 3 px)
    liso = mixc(c[1], c[2], .12)                               # cor unica: parede grande sem listras
    t = Tex().bevel(0, 0, 32, 32, m).bevel(2, 2, 30, 30, c).r(3, 3, 29, 29, liso)
    out["panel_smooth"] = t
    out["panel_smooth_ctm"] = Tex(liso)                        # emenda: a chapa continua
    for k, x in out.items():
        x.im.save(os.path.join(A, "textures", "block", f"{e}_{k}.png"))
    # luminaria conectada (moldura de 6 px): a emenda e o difusor aceso continuando, com as grelhas no mesmo passo
    lamp = Image.open(os.path.join(A, "textures", "block", f"{e}_lamp.png")).convert("RGBA")
    lp = lamp.load()
    lc = Image.new("RGBA", (N, N), lp[16, 8])
    q = lc.load()
    for y in range(N):
        for x in (12, 19, 28):                                 # grelhas: mesma cor e passo do difusor
            q[x % N, y] = lp[12, 16]
    lc.save(os.path.join(A, "textures", "block", f"{e}_lamp_ctm.png"))
    return out


def modelos(e):
    B = lambda s: f"modtek:block/{e}_{s}"
    M = lambda n, o: wj(os.path.join(A, "models", "block", f"{e}_{n}.json"), o)
    S = lambda n, o: wj(os.path.join(A, "blockstates", f"{e}_{n}.json"), o)
    I = lambda n, o: wj(os.path.join(A, "models", "item", f"{e}_{n}.json"), o)
    for n in ("tread_plate", "hazard", "panel_smooth"):
        M(n, {"parent": "minecraft:block/cube_all", "textures": {"all": B(n)}})
        S(n, {"variants": {"": {"model": B(n)}}})
        I(n, {"parent": B(n)})
    # muro (mesmos modelos-modelo do vanilla, textura do painel)
    w = {"wall": B("panel")}
    M("panel_wall_post", {"parent": "minecraft:block/template_wall_post", "textures": w})
    M("panel_wall_side", {"parent": "minecraft:block/template_wall_side", "textures": w})
    M("panel_wall_side_tall", {"parent": "minecraft:block/template_wall_side_tall", "textures": w})
    M("panel_wall_inventory", {"parent": "minecraft:block/wall_inventory", "textures": w})
    mp = [{"when": {"up": "true"}, "apply": {"model": B("panel_wall_post")}}]
    for side, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for hgt, mod in (("low", "panel_wall_side"), ("tall", "panel_wall_side_tall")):
            ap = {"model": B(mod), "uvlock": True}
            if y:
                ap["y"] = y
            mp.append({"when": {side: hgt}, "apply": ap})
    S("panel_wall", {"multipart": mp})
    I("panel_wall", {"parent": B("panel_wall_inventory")})
    # vidraca (modelos-modelo do painel de vidro do vanilla)
    g = {"pane": B("glass"), "edge": B("glass_pane_top"), "particle": B("glass")}
    for n in ("post", "side", "side_alt", "noside", "noside_alt"):
        M("glass_pane_" + n, {"parent": "minecraft:block/template_glass_pane_" + n, "textures": g, "render_type": "minecraft:cutout"})
    P = lambda n, wh=None, y=0: {**({"when": wh} if wh else {}), "apply": {"model": B("glass_pane_" + n), **({"y": y} if y else {})}}
    S("glass_pane", {"multipart": [P("post")]
                     + [P("side" + s, {k: "true"}, y) for k, s, y in (("north", "", 0), ("east", "", 90), ("south", "_alt", 0), ("west", "_alt", 90))]
                     + [P("noside" + s, {k: "false"}, y) for k, s, y in (("north", "", 0), ("east", "_alt", 0), ("south", "_alt", 90), ("west", "", 270))]})
    I("glass_pane", {"parent": "minecraft:item/generated", "textures": {"layer0": B("glass")}})


def dados(e):
    it = lambda i: {"item": i}
    P = it(f"modtek:{e}_panel")
    r = lambda n, o: wj(os.path.join(D, "recipes", "decoracao", f"{e}_{n}.json"), o)
    for n, cnt in (("tread_plate", 1), ("panel_wall", 1), ("hazard", 1), ("panel_smooth", 1)):
        r(n, {"type": "minecraft:stonecutting", "ingredient": P, "result": f"modtek:{e}_{n}", "count": cnt})
    r("panel_wall_mesa", {"type": "minecraft:crafting_shaped", "category": "building", "pattern": ["PPP", "PPP"], "key": {"P": P},
                          "result": {"item": f"modtek:{e}_panel_wall", "count": 6}})
    r("hazard_mesa", {"type": "minecraft:crafting_shaped", "category": "building", "pattern": ["PY", "KP"],
                      "key": {"P": P, "Y": it("minecraft:yellow_dye"), "K": it("minecraft:black_dye")},
                      "result": {"item": f"modtek:{e}_hazard", "count": 2}})
    r("glass_pane", {"type": "minecraft:crafting_shaped", "category": "building", "pattern": ["GGG", "GGG"],
                     "key": {"G": it(f"modtek:{e}_glass")}, "result": {"item": f"modtek:{e}_glass_pane", "count": 16}})
    for n in PECAS:
        wj(os.path.join(D, "loot_tables", "blocks", f"{e}_{n}.json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0,
            "entries": [{"type": "minecraft:item", "name": f"modtek:{e}_{n}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def tags():
    vals = [f"modtek:{e}_panel_wall" for e in ERAS]
    wj(os.path.join(D, "..", "minecraft", "tags", "blocks", "walls.json"), {"replace": False, "values": vals})
    wj(os.path.join(D, "..", "minecraft", "tags", "items", "walls.json"), {"replace": False, "values": vals})


def textos():
    for i, lang in enumerate(("pt_br", "en_us")):
        f = os.path.join(A, "lang", lang + ".json")
        o = json.load(open(f, encoding="utf-8"))
        for e, p in ERAS.items():
            for n, t in PECAS.items():
                o[f"block.modtek.{e}_{n}"] = f"{t[0]} {p['nome'][0]}" if i == 0 else f"{p['nome'][1]} {t[1]}"
        with open(f, "w", encoding="utf-8", newline="\n") as fh:
            json.dump(o, fh, indent=2, ensure_ascii=False)
            fh.write("\n")


def previa(tx):
    S = 3
    im = Image.new("RGBA", (3 * (3 * N * S + 20) + 20, N * S + 40), (30, 33, 39, 255))
    for k, e in enumerate(ERAS):
        for j, n in enumerate(("tread_plate", "hazard", "glass_pane_top")):
            im.alpha_composite(tx[e][n].im.resize((N * S, N * S), Image.NEAREST), (20 + k * (3 * N * S + 20) + j * N * S, 20))
    im.save(os.path.join(HERE, "previa_decoracao_extra.png"))


if __name__ == "__main__":
    tx = {}
    for e in ERAS:
        tx[e] = texturas(e)
        modelos(e)
        dados(e)
    tags()
    textos()
    previa(tx)
    print("ok", len(ERAS) * len(PECAS), "blocos novos")
