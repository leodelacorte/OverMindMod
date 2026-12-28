"""
Camara de Gas Supercritico (Era 2): texturas 32 px, modelos JSON, blockstates, loot tables e previa.
Paleta da referencia: ceramica branca limpa, latao polido nas cantoneiras, cobre nos paineis/bobinas, aco nas aletas
e brilho ambar. Sem ruido procedural por pixel (so sombreado limpo, como a Bancada).

Uso: python tools/supercritico/gerar_supercritico.py
"""
import json
import math
import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
RES = os.path.join(ROOT, "src", "main", "resources")
ASSETS = os.path.join(RES, "assets", "modtek")
DATA = os.path.join(RES, "data", "modtek")
N = 32


def mix(c, d, t):
    return tuple(round(a + (b - a) * t) for a, b in zip(c, d))


WH = (255, 255, 255)
CER = [(150, 158, 167), (194, 200, 207), (224, 228, 232), (238, 241, 243), (250, 251, 252)]
LAT = (200, 155, 84)
BR = [(116, 80, 36), (160, 116, 56), LAT, mix(LAT, WH, .28), mix(LAT, WH, .55)]
COB = (184, 105, 60)
CU = [(98, 48, 26), (140, 72, 40), COB, mix(COB, WH, .22), mix(COB, WH, .45)]
ACO = (141, 150, 160)
ST = [(70, 78, 90), (104, 113, 124), ACO, mix(ACO, WH, .25), mix(ACO, WH, .5)]
GOLD = [(140, 96, 20), (196, 140, 34), (236, 186, 64), (250, 214, 110), (255, 238, 170)]
AMB = (255, 159, 28)
CYAN = (43, 183, 209)
CYAN_L = (143, 230, 242)
SCREEN = (24, 34, 44)
DARK = (32, 36, 42)


class Tex:
    def __init__(self, size=N, bg=(0, 0, 0, 0)):
        self.img = Image.new("RGBA", (size, size), bg)
        self.p = self.img.load()
        self.n = size

    def px(self, x, y, c, a=255):
        if 0 <= x < self.n and 0 <= y < self.n:
            self.p[x, y] = tuple(c[:3]) + (a,)

    def rect(self, x0, y0, x1, y1, c, a=255):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.px(x, y, c, a)

    def bevel(self, x0, y0, x1, y1, R, depth=1, inset=False):
        """Painel com luz em cima/esquerda e sombra embaixo/direita (invertido se inset)."""
        self.rect(x0, y0, x1, y1, R[2])
        hi, hi2, lo, lo2 = (R[3], R[4], R[1], R[0]) if not inset else (R[1], R[0], R[3], R[4])
        for d in range(depth):
            self.rect(x0 + d, y0 + d, x1 - d, y0 + d + 1, hi2 if d == 0 else hi)
            self.rect(x0 + d, y0 + d, x0 + d + 1, y1 - d, hi)
            self.rect(x0 + d, y1 - d - 1, x1 - d, y1 - d, lo2 if d == 0 else lo)
            self.rect(x1 - d - 1, y0 + d, x1 - d, y1 - d, lo)

    def rivet(self, x, y, R=BR):
        self.px(x, y, R[4])
        self.px(x + 1, y, R[2])
        self.px(x, y + 1, R[2])
        self.px(x + 1, y + 1, R[0])

    def corner_caps(self, s=5):
        """Cantoneiras de latao nas 4 quinas (como na referencia)."""
        n = self.n
        for cx, cy in ((0, 0), (n - s, 0), (0, n - s), (n - s, n - s)):
            self.bevel(cx, cy, cx + s, cy + s, BR)
            self.px(cx + s // 2, cy + s // 2, BR[0])

    def circle(self, cx, cy, r, c, a=255, ring=None):
        for y in range(self.n):
            for x in range(self.n):
                d = math.hypot(x + .5 - cx, y + .5 - cy)
                if (ring is None and d <= r) or (ring is not None and r - ring <= d <= r):
                    self.px(x, y, c, a)

    def save(self, *path):
        full = os.path.join(ASSETS, "textures", *path)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        self.img.save(full)
        return self.img


def ceramic_frame(t, border=4):
    t.bevel(0, 0, N, N, CER)
    t.rect(border, border, N - border, border + 1, CER[1])
    t.rect(border, border, border + 1, N - border, CER[1])
    t.rect(border, N - border - 1, N - border, N - border, CER[4])
    t.rect(N - border - 1, border, N - border, N - border, CER[4])


# ============================================================================================
# Texturas dos blocos
# ============================================================================================
def ceramic_top():
    t = Tex()
    ceramic_frame(t, 3)
    t.bevel(8, 8, 24, 24, CER, inset=True)
    t.rect(10, 10, 22, 22, CER[3])
    t.corner_caps()
    for x, y in ((14, 4), (14, 26), (4, 14), (26, 14)):
        t.rivet(x, y, ST)
    return t.save("block", "sc_ceramic.png")


def compressor_side():
    t = Tex()
    ceramic_frame(t, 4)
    t.bevel(5, 5, 27, 27, CU, inset=True)
    for y in range(8, 26, 4):                            # ranhuras do pistao
        t.rect(6, y, 26, y + 1, CU[1])
        t.rect(6, y + 1, 26, y + 2, CU[3])
    t.bevel(11, 11, 21, 21, BR, depth=2)                 # valvula de latao
    t.rect(14, 14, 18, 18, BR[0])
    t.rect(15, 12, 17, 20, BR[1])
    t.rect(12, 15, 20, 17, BR[1])
    t.rect(15, 15, 17, 17, BR[4])
    t.corner_caps()
    return t.save("block", "sc_compressor_side.png")


def fluid_port():
    t = Tex()
    ceramic_frame(t, 3)
    t.circle(16, 16, 11.5, BR[1])
    t.circle(16, 16, 10.5, BR[2])
    t.circle(16, 16, 10.5, BR[3], ring=1)
    t.circle(16, 16, 7.5, CYAN, ring=1.2)                # anel azul: entrada de resfriamento
    t.circle(16, 16, 6.3, DARK)
    t.circle(16, 16, 3, (20, 60, 90))
    for a in range(4):                                   # parafusos do flange
        ang = math.pi / 4 + a * math.pi / 2
        t.rivet(round(16 + math.cos(ang) * 9) - 1, round(16 + math.sin(ang) * 9) - 1, ST)
    t.corner_caps()
    return t.save("block", "sc_fluid_port.png")


def energy_port():
    t = Tex()
    ceramic_frame(t, 3)
    t.bevel(7, 7, 25, 25, CU, depth=2)
    t.bevel(11, 10, 21, 22, ST, inset=True)
    t.rect(12, 11, 20, 21, DARK)
    bolt = ["...##", "..##.", ".####", "..##.", ".##..", "##..."]  # raio ambar
    for j, row in enumerate(bolt):
        for i, ch in enumerate(row):
            if ch == "#":
                t.px(13 + i, 13 + j, AMB)
    for x, y in ((8, 8), (22, 8), (8, 22), (22, 22)):
        t.rivet(x, y)
    t.rect(13, 4, 19, 5, AMB)                            # lampada da tomada
    t.corner_caps()
    return t.save("block", "sc_energy_port.png")


def controller_front(on):
    t = Tex()
    ceramic_frame(t, 2)
    t.bevel(3, 3, 29, 23, CER, inset=True)
    t.rect(4, 4, 28, 22, SCREEN if on else (44, 50, 58))
    if on:
        t.circle(10, 11, 5, AMB, ring=1)                  # diagrama ambar
        t.circle(10, 11, 2, AMB)
        t.rect(5, 18, 16, 19, AMB)
        t.rect(5, 20, 12, 21, mix(AMB, SCREEN, .4))
        t.rect(17, 5, 27, 15, (30, 52, 62))               # grafico ciano
        pts = [(17, 13), (19, 12), (21, 13), (23, 9), (25, 8), (26, 6)]
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            for k in range(6):
                t.px(round(x0 + (x1 - x0) * k / 5), round(y0 + (y1 - y0) * k / 5), CYAN_L)
        for i, h in enumerate((3, 5, 4, 6)):              # barras
            t.rect(18 + i * 2, 21 - h, 19 + i * 2, 21, CYAN if i % 2 else AMB)
    else:
        t.rect(5, 5, 10, 6, (70, 78, 88))                 # reflexo da tela apagada
        t.rect(5, 6, 7, 9, (70, 78, 88))
        t.rect(24, 18, 26, 20, (190, 50, 40))             # led vermelho: desmontada
    t.bevel(4, 24, 28, 29, CER)
    for i, c in enumerate(((77, 179, 90), AMB, CYAN)):    # 3 botoes do painel
        t.rect(6 + i * 5, 25, 9 + i * 5, 28, c if on else mix(c, CER[1], .6))
    t.rivet(23, 25)
    t.rect(1, 1, 3, 3, BR[3])
    t.rect(N - 3, 1, N - 1, 3, BR[3])
    return t.save("block", "sc_controller_on.png" if on else "sc_controller_off.png")


def controller_side():
    t = Tex()
    ceramic_frame(t, 3)
    for y in range(9, 24, 3):                             # grade de ventilacao
        t.rect(8, y, 24, y + 1, CER[0])
        t.rect(8, y + 1, 24, y + 2, CER[4])
    t.corner_caps()
    return t.save("block", "sc_controller_side.png")


def glass():
    t = Tex()
    t.rect(0, 0, N, N, (214, 232, 238), 46)
    for k in range(-N, N, 11):                            # reflexos diagonais
        for d in range(5):
            x, y = k + d + 6, 6 + d
            for w in range(2):
                t.px(x + w + d, y + d, WH, 120)
    t.rect(13, 22, 15, 24, WH, 100)
    t.rect(22, 12, 24, 14, WH, 100)
    for i in range(N):                                    # moldura de ceramica
        for j in range(2):
            t.px(i, j, CER[3] if j == 0 else CER[2])
            t.px(i, N - 1 - j, CER[1] if j == 0 else CER[2])
            t.px(j, i, CER[3] if j == 0 else CER[2])
            t.px(N - 1 - j, i, CER[1] if j == 0 else CER[2])
    t.corner_caps(4)
    for y in (10, 21):                                    # rebites da moldura
        t.rivet(0, y, BR)
        t.rivet(N - 2, y, BR)
    return t.save("block", "sc_glass.png")


def fins(t, y0, y1, x0=0, x1=N):
    for x in range(x0, x1):
        k = (x - x0) % 3
        c = ST[4] if k == 0 else ST[2] if k == 1 else ST[0]
        t.rect(x, y0, x + 1, y1, c)


def radiator_top():
    t = Tex()
    ceramic_frame(t, 3)
    fins(t, 4, 28, 4, 28)
    t.bevel(4, 13, 28, 19, CU)                            # cano de cobre atravessando
    t.rect(4, 14, 28, 15, CU[4])
    t.bevel(13, 12, 19, 20, BR, depth=2)                  # registro de latao
    t.corner_caps()
    return t.save("block", "sc_radiator_top.png")


def radiator_side():
    t = Tex()
    t.rect(0, 0, N, N, CER[2])
    fins(t, 0, 13)
    t.rect(0, 12, N, 13, ST[0])
    t.bevel(0, 13, N, 20, CU)                             # cano
    t.bevel(0, 20, N, N, CER)                             # viga de ceramica
    for x in range(3, N, 7):
        t.rivet(x, 24, BR)
    t.rect(0, 20, 4, N, BR[2])
    t.rect(N - 4, 20, N, N, BR[2])
    t.rect(0, 20, 4, 21, BR[4])
    t.rect(N - 4, 20, N, 21, BR[4])
    return t.save("block", "sc_radiator_side.png")


def radiator_bottom():
    t = Tex()
    t.bevel(0, 0, N, N, ST)
    t.circle(16, 16, 11, CU[2])
    t.circle(16, 16, 11, CU[4], ring=1)
    t.circle(16, 16, 7, ST[1])
    t.circle(16, 16, 3, BR[3])
    for x in (3, 27):
        for y in (3, 27):
            t.rivet(x, y, BR)
    return t.save("block", "sc_radiator_bottom.png")


def rotor_textures():
    t = Tex(32)                                          # 32 px: mesma densidade do resto da Era 2
    for x in range(32):
        h = x // 2
        c = ST[4] if h in (4, 5) else ST[3] if h < 4 else ST[2] if h < 10 else ST[1]
        t.rect(x, 0, x + 1, 32, c)
    t.save("block", "sc_rotor_steel.png")
    t = Tex(32)                                           # espiras de cobre (32 px, fio redondo: luz/base/sombra)
    for y in range(32):
        t.rect(0, y, 32, y + 1, (CU[4], CU[3], CU[2], CU[1])[y % 4])
    for y in range(0, 32, 4):
        t.rect(6, y, 10, y + 1, CU[4])
    t.save("block", "sc_rotor_coil.png")
    t = Tex(32)
    t.bevel(0, 0, 32, 32, GOLD, depth=3)
    t.rect(6, 14, 26, 16, GOLD[4])
    t.save("block", "sc_rotor_gold.png")
    t = Tex(32)
    t.bevel(0, 0, 32, 32, BR, depth=3)
    t.rivet(6, 6)
    t.rivet(24, 24)
    t.save("block", "sc_rotor_brass.png")


def canister(name, band, glow):
    t = Tex(16)
    t.rect(7, 1, 9, 2, BR[3])                             # registro
    t.rect(6, 2, 10, 3, BR[2])
    t.rect(7, 3, 9, 4, BR[1])
    body = [ST[4], ST[3], ST[3], ST[2], ST[2], ST[1]]
    for i, c in enumerate(body):
        t.rect(5 + i, 4, 6 + i, 15, c)
    t.rect(5, 4, 11, 5, ST[4])
    t.rect(5, 14, 11, 15, ST[0])
    for i in range(6):
        t.rect(5 + i, 8, 6 + i, 11, mix(band, WH, .35) if i < 2 else band if i < 4 else mix(band, (0, 0, 0), .3))
    t.px(7, 9, glow)
    t.px(8, 9, glow)
    t.rect(4, 5, 5, 14, ST[0])
    t.rect(11, 5, 12, 14, ST[0])
    return t.save("item", name + ".png")


# ============================================================================================
# JSON
# ============================================================================================
def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=1, ensure_ascii=False)
        f.write("\n")


def model(name, obj):
    write_json(os.path.join(ASSETS, "models", "block", name + ".json"), obj)


def tex(name):
    return "modtek:block/" + name


def box(frm, to, texture, rotation=None):
    """Elemento com as 6 faces e UV pelo tamanho (textura 16x16 repetida)."""
    def uv(face):
        (x0, y0, z0), (x1, y1, z1) = frm, to
        if face in ("north", "south"):
            return [x0, 16 - y1, x1, 16 - y0]
        if face in ("east", "west"):
            return [z0, 16 - y1, z1, 16 - y0]
        return [x0, z0, x1, z1]
    el = {"from": frm, "to": to,
          "faces": {f: {"uv": uv(f), "texture": "#" + texture} for f in ("north", "south", "east", "west", "up", "down")}}
    if rotation:
        el["rotation"] = rotation
    return el


def rotor_model():
    els = [
        box([7, 0, 7], [9, 16, 9], "steel"),                        # eixo
        box([5, 13, 5], [11, 15, 11], "brass"),                     # mancal de cima
        box([5.5, 7, 5.5], [10.5, 12, 10.5], "coil"),               # tambor de bobina
        box([2, 8, 6], [5, 11, 10], "coil"),                        # 4 bobinas em volta
        box([11, 8, 6], [14, 11, 10], "coil"),
        box([6, 8, 2], [10, 11, 5], "coil"),
        box([6, 8, 11], [10, 11, 14], "coil"),
        box([4.5, 7.5, 7.5], [11.5, 8, 8.5], "brass"),              # bracos
        box([7.5, 7.5, 4.5], [8.5, 8, 11.5], "brass"),
        box([6, 3, 6], [10, 5, 10], "brass"),                       # cubo das pas
    ]
    # 4 pas de ouro torcidas (22,5 graus no proprio eixo)
    els.append(box([10, 3.5, 7], [15.5, 4.5, 9], "gold", {"angle": 22.5, "axis": "x", "origin": [12, 4, 8]}))
    els.append(box([0.5, 3.5, 7], [6, 4.5, 9], "gold", {"angle": -22.5, "axis": "x", "origin": [4, 4, 8]}))
    els.append(box([7, 3.5, 10], [9, 4.5, 15.5], "gold", {"angle": 22.5, "axis": "z", "origin": [8, 4, 12]}))
    els.append(box([7, 3.5, 0.5], [9, 4.5, 6], "gold", {"angle": -22.5, "axis": "z", "origin": [8, 4, 4]}))
    model("supercritical_rotor_core", {
        "credit": "ModTek - tools/supercritico/gerar_supercritico.py",
        "render_type": "minecraft:cutout",
        "textures": {"particle": tex("sc_rotor_coil"), "steel": tex("sc_rotor_steel"), "coil": tex("sc_rotor_coil"),
                     "brass": tex("sc_rotor_brass"), "gold": tex("sc_rotor_gold")},
        "elements": els})
    model("supercritical_rotor_core_formed", {"textures": {"particle": tex("sc_rotor_coil")}, "elements": []})


def models():
    cbt = "minecraft:block/cube_bottom_top"
    model("supercritical_compressor_base", {"parent": cbt, "textures": {
        "top": tex("sc_ceramic"), "bottom": tex("sc_ceramic"), "side": tex("sc_compressor_side")}})
    for kind in ("fluid", "energy"):
        model(f"supercritical_{kind}_port", {"parent": cbt, "textures": {
            "top": tex("sc_ceramic"), "bottom": tex("sc_ceramic"), "side": tex(f"sc_{kind}_port")}})
    for suffix, front in (("", "sc_controller_off"), ("_on", "sc_controller_on")):
        model("supercritical_controller" + suffix, {"parent": "minecraft:block/orientable", "textures": {
            "top": tex("sc_ceramic"), "front": tex(front), "side": tex("sc_controller_side")}})
    model("supercritical_reinforced_glass", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                                             "textures": {"all": tex("sc_glass")}})
    model("supercritical_radiator", {"parent": cbt, "textures": {
        "top": tex("sc_radiator_top"), "bottom": tex("sc_radiator_bottom"), "side": tex("sc_radiator_side")}})
    rotor_model()


SIMPLE = ["supercritical_compressor_base", "supercritical_fluid_port", "supercritical_energy_port",
          "supercritical_reinforced_glass", "supercritical_radiator"]
ALL = SIMPLE + ["supercritical_controller", "supercritical_rotor_core"]


def blockstates():
    bs = os.path.join(ASSETS, "blockstates")
    for name in SIMPLE:
        write_json(os.path.join(bs, name + ".json"), {"variants": {"": {"model": "modtek:block/" + name}}})
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    variants = {}
    for facing, y in rot.items():
        for formed in ("false", "true"):
            v = {"model": "modtek:block/supercritical_controller" + ("_on" if formed == "true" else "")}
            if y:
                v["y"] = y
            variants[f"facing={facing},formed={formed}"] = v
    write_json(os.path.join(bs, "supercritical_controller.json"), {"variants": variants})
    write_json(os.path.join(bs, "supercritical_rotor_core.json"), {"variants": {
        "formed=false": {"model": "modtek:block/supercritical_rotor_core"},
        "formed=true": {"model": "modtek:block/supercritical_rotor_core_formed"}}})


def items():
    im = os.path.join(ASSETS, "models", "item")
    for name in ALL:
        write_json(os.path.join(im, name + ".json"), {"parent": "modtek:block/" + name})
    for name in ("co2_canister", "noble_gas_canister"):
        write_json(os.path.join(im, name + ".json"), {"parent": "minecraft:item/generated",
                                                       "textures": {"layer0": "modtek:item/" + name}})


def loot_and_tags():
    for name in ALL:
        write_json(os.path.join(DATA, "loot_tables", "blocks", name + ".json"), {
            "type": "minecraft:block",
            "pools": [{"rolls": 1, "bonus_rolls": 0,
                       "entries": [{"type": "minecraft:item", "name": "modtek:" + name}],
                       "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    tag = os.path.join(RES, "data", "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    with open(tag, encoding="utf-8") as f:
        obj = json.load(f)
    for name in ALL:
        if name != "supercritical_reinforced_glass" and "modtek:" + name not in obj["values"]:
            obj["values"].append("modtek:" + name)
    with open(tag, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def recipes():
    r = os.path.join(DATA, "recipes", "supercritical")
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
    shaped("supercritical_compressor_base", ["SBS", "CPC", "SBS"],
           {"S": steel, "B": brass, "C": copper, "P": I("minecraft:piston")}, 4)
    shaped("supercritical_reinforced_glass", ["GGG", "GQG", "GGG"],
           {"G": I("modtek:borosilicate_glass"), "Q": I("minecraft:quartz")}, 8)
    shaped("supercritical_radiator", ["BBB", "CSC", "BBB"],
           {"B": I("minecraft:iron_bars"), "C": copper, "S": steel}, 4)
    shaped("supercritical_rotor_core", ["BCB", "CRC", "BGB"],
           {"B": brass, "C": copper, "R": I("minecraft:redstone_block"), "G": I("minecraft:gold_ingot")})
    shaped("supercritical_controller", ["BPB", "CXC", "BRB"],
           {"B": brass, "P": I("minecraft:glass_pane"), "C": I("minecraft:comparator"),
            "X": I("modtek:supercritical_compressor_base"), "R": I("minecraft:redstone")})
    shapeless("supercritical_fluid_port", [I("modtek:supercritical_compressor_base"), I("minecraft:bucket"), brass])
    shapeless("supercritical_energy_port", [I("modtek:supercritical_compressor_base"), I("minecraft:redstone_block"), copper])
    shaped("co2_canister", [" B ", "ICI", " I "], {"B": brass, "I": I("minecraft:iron_ingot"), "C": I("minecraft:charcoal")}, 2)
    shaped("noble_gas_canister", [" B ", "GEG", "III"],
           {"B": brass, "G": I("minecraft:glowstone_dust"), "E": I("minecraft:ender_pearl"), "I": I("minecraft:iron_ingot")}, 2)


# ============================================================================================
# Previa: folha de texturas + fachada montada (vista frontal 3x5)
# ============================================================================================
def preview(t):
    S = 4
    names = ["sc_ceramic", "sc_compressor_side", "sc_fluid_port", "sc_energy_port", "sc_controller_off",
             "sc_controller_on", "sc_controller_side", "sc_glass", "sc_radiator_top", "sc_radiator_side",
             "sc_radiator_bottom"]
    sheet = Image.new("RGBA", (len(names) * (N * S + 8) + 8, N * S + 16), (40, 44, 50, 255))
    for i, n in enumerate(names):
        im = t[n].resize((N * S, N * S), Image.NEAREST)
        sheet.alpha_composite(im, (8 + i * (N * S + 8), 8))
    # fachada: base (comp | terminal | comp), 3 camadas de vidro com o rotor no meio, teto de radiadores
    B = 64
    front = Image.new("RGBA", (3 * B + 40, 5 * B + 40), (226, 232, 238, 255))
    inner = Image.new("RGBA", (3 * B, 5 * B), (0, 0, 0, 0))
    d = ImageDraw.Draw(inner)
    cx = B * 1.5
    for k in range(60):                                   # vortice ambar
        y = B + k * (3 * B) / 60
        r = 6 + 22 * abs(k / 60 - .5) * 2
        for s in range(3):
            a = k * .37 + s * 2.1
            x = cx + math.cos(a) * r
            d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=(255, 190, 80, 150))
    rot = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rot)
    rd.rectangle([7, 0, 8, 15], fill=ST[2])
    rd.rectangle([2, 7, 13, 11], fill=CU[2])
    rd.rectangle([1, 12, 14, 12], fill=GOLD[2])
    inner.alpha_composite(rot.resize((B, B), Image.NEAREST), (B, 2 * B))
    grid = [["sc_radiator_side"] * 3, ["sc_glass"] * 3, ["sc_glass"] * 3, ["sc_glass"] * 3,
            ["sc_compressor_side", "sc_controller_on", "sc_compressor_side"]]
    face = Image.new("RGBA", (3 * B, 5 * B), (0, 0, 0, 0))
    for row, cells in enumerate(grid):
        for col, n in enumerate(cells):
            if n:
                face.alpha_composite(t[n].resize((B, B), Image.NEAREST), (col * B, row * B))
    back = Image.new("RGBA", (3 * B, 5 * B), (205, 214, 222, 255))
    back.alpha_composite(inner)
    back.alpha_composite(face)
    front.alpha_composite(back, (20, 20))
    out = Image.new("RGBA", (sheet.width, sheet.height + front.height + 8), (40, 44, 50, 255))
    out.alpha_composite(sheet, (0, 0))
    out.alpha_composite(front, (8, sheet.height + 4))
    path = os.path.join(HERE, "previa_supercritico.png")
    out.save(path)
    return path


def main():
    t = {
        "sc_ceramic": ceramic_top(), "sc_compressor_side": compressor_side(), "sc_fluid_port": fluid_port(),
        "sc_energy_port": energy_port(), "sc_controller_off": controller_front(False),
        "sc_controller_on": controller_front(True), "sc_controller_side": controller_side(), "sc_glass": glass(),
        "sc_radiator_top": radiator_top(), "sc_radiator_side": radiator_side(), "sc_radiator_bottom": radiator_bottom(),
    }
    rotor_textures()
    canister("co2_canister", (120, 196, 210), WH)
    canister("noble_gas_canister", (150, 100, 230), (230, 200, 255))
    models()
    blockstates()
    items()
    loot_and_tags()
    recipes()
    print("ok ->", preview(t))


if __name__ == "__main__":
    main()
