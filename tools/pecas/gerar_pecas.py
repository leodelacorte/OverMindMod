"""
Torno CNC + Camara de Corte a Arco (docs/MAQUINAS_ERA1.md): icones 16 px das chapas, pecas, subprodutos e
ferramentas, modelos de item, receitas (modtek:lathe, modtek:arc_cutting, mesa de trabalho e reciclagem no
Forno de Inducao) e traducoes (pt_br + en_us). Previa: tools/pecas/previa_pecas.png.

Uso: python tools/pecas/gerar_pecas.py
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
N = 16


def ramp(base, cool=False):
    """5 tons (sombra funda .. brilho) a partir da cor base; sombras puxadas p/ azul (cool) ou quente."""
    tint = (58, 78, 108) if cool else (96, 52, 18)

    def mix(c, d, t):
        return tuple(round(a + (b - a) * t) for a, b in zip(c, d))
    return [mix(mix(base, (0, 0, 0), .5), tint, .25), mix(mix(base, (0, 0, 0), .24), tint, .1), base,
            mix(base, (255, 255, 255), .25), mix(base, (255, 255, 255), .55)]


M = {
    "iron": ramp((178, 182, 188), True), "copper": ramp((200, 110, 64)), "brass": ramp((200, 155, 84)),
    "steel": ramp((124, 136, 150), True), "titanium": ramp((214, 218, 226), True), "silicon": ramp((70, 78, 104), True),
    "graphite": ramp((58, 60, 66), True), "diamond": ramp((92, 219, 213), True), "carbide": ramp((96, 96, 104), True),
    "pcb": ramp((52, 120, 70)), "dark": ramp((40, 44, 50), True), "cyan": ramp((53, 214, 240), True),
}


class Icon:
    def __init__(self):
        self.im = Image.new("RGBA", (N, N), (0, 0, 0, 0))

    def px(self, x, y, c):
        if 0 <= x < N and 0 <= y < N:
            self.im.putpixel((int(x), int(y)), tuple(c) + (255,) if len(c) == 3 else c)

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.px(x, y, c)

    def outline(self, c):
        """Contorno escuro de 1 px em volta da silhueta (leitura no inventario)."""
        a = self.im.copy()
        for y in range(N):
            for x in range(N):
                if a.getpixel((x, y))[3] == 0 and any(
                        0 <= x + dx < N and 0 <= y + dy < N and a.getpixel((x + dx, y + dy))[3] > 0
                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    self.im.putpixel((x, y), tuple(c) + (255,))


def plate(R, rivets=False, slots=False, holes=False):
    ic = Icon()
    ic.rect(2, 4, 14, 12, R[2])
    ic.rect(2, 4, 14, 5, R[4])
    ic.rect(2, 5, 3, 12, R[3])
    ic.rect(2, 11, 14, 12, R[1])
    ic.rect(13, 5, 14, 11, R[1])
    ic.rect(3, 12, 15, 13, R[0])          # espessura
    ic.rect(14, 5, 15, 12, R[0])
    for x in range(4, 12, 3):
        ic.px(x, 7, R[3])                 # escovado
    if rivets:
        for x, y in ((3, 5), (12, 5), (3, 10), (12, 10)):
            ic.px(x, y, R[4])
    if slots:
        for y in (6, 8, 10):
            ic.rect(4, y, 12, y + 1, R[0])
    if holes:
        for x, y in ((4, 6), (11, 6), (4, 9), (11, 9)):
            ic.px(x, y, R[0])
    ic.outline(R[0])
    return ic


def rod(R, w=2, a=(2, 13), b=(13, 2), cap=None, thread=False):
    ic = Icon()
    (x0, y0), (x1, y1) = a, b
    n = max(abs(x1 - x0), abs(y1 - y0))
    for k in range(n + 1):
        x, y = round(x0 + (x1 - x0) * k / n), round(y0 + (y1 - y0) * k / n)
        for d in range(w):
            ic.px(x + d, y, R[2] if d else R[4])
            ic.px(x + d, y + 1, R[1])
        if thread and k % 2 == 0:
            ic.px(x + w, y, R[0])
    if cap:
        cx, cy = a
        ic.rect(cx - 1, cy - 1, cx + 3, cy + 2, cap[2])
        ic.px(cx - 1, cy - 1, cap[4])
    ic.outline(R[0])
    return ic


def ring(R, ro=6.5, ri=3.0, balls=None):
    ic = Icon()
    for y in range(N):
        for x in range(N):
            d = math.hypot(x + .5 - 8, y + .5 - 8)
            if ri <= d <= ro:
                shade = 4 if (x + y) < 12 and d > ro - 1.5 else 1 if (x + y) > 20 else 2 if d > (ri + ro) / 2 else 3
                ic.px(x, y, R[shade])
    if balls:
        for k in range(6):
            t = k * math.pi / 3
            ic.px(8 + math.cos(t) * (ri + ro) / 2 - .5, 8 + math.sin(t) * (ri + ro) / 2 - .5, balls[4])
    ic.outline(R[0])
    return ic


def can(R, h=8, w=8, hole=False):
    ic = Icon()
    x0, y0 = 8 - w // 2, 8 - h // 2
    ic.rect(x0, y0 + 1, x0 + w, y0 + h, R[2])
    ic.rect(x0, y0 + 1, x0 + 1, y0 + h, R[3])
    ic.rect(x0 + w - 1, y0 + 1, x0 + w, y0 + h, R[1])
    ic.rect(x0 + 1, y0, x0 + w - 1, y0 + 2, R[4])
    if hole:
        ic.rect(x0 + 2, y0, x0 + w - 2, y0 + 2, R[0])
    ic.rect(x0, y0 + h - 1, x0 + w, y0 + h, R[0])
    ic.outline(R[0])
    return ic


def pins(R):
    ic = Icon()
    for x, y in ((3, 4), (7, 6), (11, 3)):
        ic.rect(x, y, x + 2, y + 8, R[2])
        ic.rect(x, y, x + 1, y + 8, R[4])
        ic.rect(x - 1, y + 7, x + 3, y + 9, R[1])
    ic.outline(R[0])
    return ic


def strips(R):
    ic = Icon()
    for i, y in enumerate((4, 8, 12)):
        ic.rect(2 + i, y, 12 + i, y + 2, R[2])
        ic.rect(2 + i, y, 12 + i, y + 1, R[4])
        ic.px(3 + i, y + 1, R[0])
        ic.px(10 + i, y + 1, R[0])
    ic.outline(R[0])
    return ic


def beam(R):
    ic = Icon()
    for k in range(10):                       # perfil em L na diagonal
        x, y = 3 + k, 12 - k
        ic.rect(x, y, x + 2, y + 2, R[2])
        ic.px(x, y, R[4])
        ic.rect(x + 2, y + 1, x + 3, y + 3, R[1])
    ic.outline(R[0])
    return ic


def board(base, trace, extra=None):
    ic = Icon()
    ic.rect(2, 2, 14, 14, base[2])
    ic.rect(2, 2, 14, 3, base[4])
    ic.rect(2, 13, 14, 14, base[0])
    for y in (5, 8, 11):
        ic.rect(4, y, 12, y + 1, trace[3])
    for x in (6, 10):
        ic.rect(x, 4, x + 1, 12, trace[2])
    if extra:
        extra(ic)
    ic.outline(base[0])
    return ic


def server_panel():
    R = M["titanium"]
    ic = plate(R, rivets=True)
    for y in (6, 8):
        ic.rect(4, y, 11, y + 1, M["dark"][1])
    ic.px(12, 9, M["cyan"][3])
    ic.px(12, 7, (90, 214, 110))
    return ic


def shavings():
    ic = Icon()
    R = M["iron"]
    for cx, cy, r in ((5, 6, 3), (10, 10, 3.5), (11, 4, 2)):
        for k in range(22):
            t = k * .45
            rr = r * (1 - k / 30)
            ic.px(round(cx + math.cos(t) * rr), round(cy + math.sin(t) * rr), R[4 if k % 3 == 0 else 2])
    ic.outline(R[0])
    return ic


def scrap():
    ic = Icon()
    R = M["steel"]
    for pts, sh in (([(3, 10), (8, 7), (7, 13)], 2), ([(8, 4), (13, 6), (10, 9)], 3), ([(9, 11), (14, 12), (11, 14)], 1)):
        d = ImageDraw.Draw(ic.im)
        d.polygon(pts, fill=tuple(R[sh]) + (255,))
    ic.px(8, 7, R[4])
    ic.outline(R[0])
    return ic


def bit(tip):
    ic = rod(M["steel"], 3, (2, 12), (10, 4))
    for k, (x, y) in enumerate(((10, 3), (11, 3), (12, 2), (11, 4), (12, 4), (13, 3))):
        ic.px(x, y, tip[4 if k < 2 else 2])
    ic.outline(M["dark"][0])
    return ic


def electrode(R, tip):
    ic = rod(R, 2, (3, 13), (12, 3))
    ic.rect(11, 1, 14, 4, tip[3])
    ic.px(12, 2, tip[4])
    ic.outline(R[0])
    return ic


ICONS = {
    "iron_plate": lambda: plate(M["iron"]), "copper_plate": lambda: plate(M["copper"]),
    "brass_plate": lambda: plate(M["brass"]), "steel_plate": lambda: plate(M["steel"]),
    "titanium_plate": lambda: plate(M["titanium"]), "silicon_plate": lambda: plate(M["silicon"]),
    "precision_shaft": lambda: rod(M["iron"]), "bearing_ring": lambda: ring(M["iron"], balls=M["steel"]),
    "contact_pin": lambda: pins(M["copper"]), "conductive_bushing": lambda: can(M["copper"], 7, 8, hole=True),
    "micrometric_screw": lambda: rod(M["brass"], 2, (3, 12), (12, 3), cap=M["brass"], thread=True),
    "instrument_housing": lambda: can(M["brass"], 10, 10),
    "hardened_shaft": lambda: rod(M["steel"], 3), "armored_bearing": lambda: ring(M["steel"], 7, 2.5, balls=M["brass"]),
    "titanium_shaft": lambda: rod(M["titanium"], 3),
    "iron_contact_strip": lambda: strips(M["iron"]), "thin_structural_beam": lambda: beam(M["iron"]),
    "copper_contact_strip": lambda: strips(M["copper"]), "circuit_die": lambda: board(M["dark"], M["copper"]),
    "cladding_plate": lambda: plate(M["brass"], rivets=True), "reinforced_steel_beam": lambda: beam(M["steel"]),
    "steel_vent_grille": lambda: plate(M["steel"], slots=True),
    "motherboard_base": lambda: board(M["pcb"], M["brass"], lambda ic: [ic.px(x, y, M["dark"][0]) for x, y in ((3, 3), (12, 3), (3, 12), (12, 12))]),
    "server_panel": server_panel, "metal_shavings": shavings, "metal_scrap": scrap,
    "lathe_bit_steel": lambda: bit(M["steel"]), "lathe_bit_carbide": lambda: bit(M["carbide"]),
    "lathe_bit_diamond": lambda: bit(M["diamond"]),
    "electrode_graphite": lambda: electrode(M["graphite"], M["cyan"]), "electrode_tungsten": lambda: electrode(M["steel"], M["cyan"]),
}

NAMES = {  # id: (pt_br, en_us)
    "iron_plate": ("Chapa de Ferro", "Iron Plate"), "copper_plate": ("Chapa de Cobre", "Copper Plate"),
    "brass_plate": ("Chapa de Latão", "Brass Plate"), "steel_plate": ("Chapa de Aço", "Steel Plate"),
    "titanium_plate": ("Chapa de Titânio", "Titanium Plate"), "silicon_plate": ("Placa de Silício", "Silicon Plate"),
    "precision_shaft": ("Eixo de Precisão", "Precision Shaft"), "bearing_ring": ("Anel de Rolamento", "Bearing Ring"),
    "contact_pin": ("Pino de Contato", "Contact Pin"), "conductive_bushing": ("Bucha Condutora", "Conductive Bushing"),
    "micrometric_screw": ("Parafuso Micrométrico", "Micrometric Screw"),
    "instrument_housing": ("Carcaça de Instrumento", "Instrument Housing"),
    "hardened_shaft": ("Eixo de Alta Resistência", "Hardened Shaft"), "armored_bearing": ("Rolamento Blindado", "Armored Bearing"),
    "titanium_shaft": ("Eixo de Titânio Ultra-Leve", "Ultralight Titanium Shaft"),
    "iron_contact_strip": ("Tira Metálica de Contato", "Metal Contact Strip"),
    "thin_structural_beam": ("Viga Estrutural Fina", "Thin Structural Beam"),
    "copper_contact_strip": ("Tira Condutora de Cobre", "Copper Conductive Strip"),
    "circuit_die": ("Matriz de Circuito", "Circuit Die"), "cladding_plate": ("Placa de Revestimento", "Cladding Plate"),
    "reinforced_steel_beam": ("Viga de Aço Reforçada", "Reinforced Steel Beam"),
    "steel_vent_grille": ("Grelha de Ventilação de Aço", "Steel Vent Grille"),
    "motherboard_base": ("Base de Placa-Mãe", "Motherboard Base"), "server_panel": ("Painel de Servidor", "Server Panel"),
    "metal_shavings": ("Limalha de Metal", "Metal Shavings"), "metal_scrap": ("Sucata de Metal", "Metal Scrap"),
    "lathe_bit_steel": ("Bit de Usinagem de Aço Carbono", "Carbon Steel Lathe Bit"),
    "lathe_bit_carbide": ("Bit de Carboneto de Tungstênio", "Tungsten Carbide Lathe Bit"),
    "lathe_bit_diamond": ("Bit de Usinagem de Diamante", "Diamond Lathe Bit"),
    "electrode_graphite": ("Eletrodo de Grafite", "Graphite Electrode"),
    "electrode_tungsten": ("Eletrodo de Tungstênio", "Tungsten Electrode"),
}

GUI = {  # textos das telas (pt_br, en_us)
    "gui.modtek.shaping.power": ("Ideal: %s FE/t · mínimo: %s", "Ideal: %s FE/t · min: %s"),
    "gui.modtek.shaping.status.0": ("Status: PARADO", "Status: IDLE"),
    "gui.modtek.shaping.status.1": ("Status: TRABALHANDO", "Status: WORKING"),
    "gui.modtek.shaping.status.2": ("Status: LENTO (pouca energia)", "Status: SLOW (low power)"),
    "gui.modtek.shaping.status.3": ("Status: SEM ENERGIA", "Status: NO POWER"),
    "gui.modtek.shaping.status.4": ("Status: FALTA FERRAMENTA", "Status: NO TOOL"),
    "gui.modtek.shaping.status.5": ("Status: FERRAMENTA FRACA", "Status: TOOL TOO WEAK"),
    "gui.modtek.shaping.status.6": ("Status: SAÍDA CHEIA", "Status: OUTPUT FULL"),
    "gui.modtek.shaping.status.7": ("Status: SEM RECEITA NESTE PERFIL", "Status: NO RECIPE FOR THIS PROFILE"),
    "gui.modtek.shaping.slot.cnc_lathe.0": ("Matéria-prima (lingote)", "Raw material (ingot)"),
    "gui.modtek.shaping.slot.cnc_lathe.1": ("Bit de usinagem", "Lathe bit"),
    "gui.modtek.shaping.slot.cnc_lathe.2": ("Peça usinada", "Machined part"),
    "gui.modtek.shaping.slot.cnc_lathe.3": ("Limalha (refundível no Forno)", "Shavings (remelt in the Furnace)"),
    "gui.modtek.shaping.slot.arc_cutter.0": ("Chapa / placa", "Plate / sheet"),
    "gui.modtek.shaping.slot.arc_cutter.1": ("Eletrodo", "Electrode"),
    "gui.modtek.shaping.slot.arc_cutter.2": ("Peça cortada", "Cut part"),
    "gui.modtek.shaping.slot.arc_cutter.3": ("Sucata (refundível no Forno)", "Scrap (remelt in the Furnace)"),
    "gui.modtek.profile.cnc_lathe.shaft": ("Eixo", "Shaft"), "gui.modtek.profile.cnc_lathe.bearing": ("Rolamento", "Bearing"),
    "gui.modtek.profile.cnc_lathe.pin": ("Pino", "Pin"), "gui.modtek.profile.cnc_lathe.bushing": ("Bucha", "Bushing"),
    "gui.modtek.profile.cnc_lathe.thread": ("Rosca", "Thread"), "gui.modtek.profile.cnc_lathe.housing": ("Carcaça", "Housing"),
    "gui.modtek.profile.arc_cutter.strips": ("Tiras", "Strips"), "gui.modtek.profile.arc_cutter.profile": ("Perfil L/U", "L/U Profile"),
    "gui.modtek.profile.arc_cutter.circuit": ("Circuito", "Circuit"), "gui.modtek.profile.arc_cutter.cabinet": ("Gabinete", "Cabinet"),
    "gui.modtek.profile.arc_cutter.perforated": ("Perfurada", "Perforated"),
    "gui.modtek.profile.arc_cutter.backplane": ("Backplane", "Backplane"),
    "tooltip.modtek.shaping_tool.cnc_lathe": ("Bit do Torno CNC · nível %s", "CNC Lathe bit · tier %s"),
    "tooltip.modtek.shaping_tool.arc_cutter": ("Eletrodo do Corte a Arco · nível %s", "Arc Cutter electrode · tier %s"),
    "tooltip.modtek.shaping_tool.speed": ("+%s%% de velocidade", "+%s%% speed"),
}

I = lambda i: {"item": i}
T = lambda t: {"tag": t}
SHAV, SCRAP = "modtek:metal_shavings", "modtek:metal_scrap"
# Torno: (nome, entrada, perfil, saida, qtd, segundos, nivel)
LATHE = [
    ("precision_shaft", T("forge:ingots/iron"), "shaft", "precision_shaft", 1, 6, 1),
    ("bearing_ring", T("forge:ingots/iron"), "bearing", "bearing_ring", 2, 10, 1),
    ("contact_pin", T("forge:ingots/copper"), "pin", "contact_pin", 4, 4, 1),
    ("conductive_bushing", T("forge:ingots/copper"), "bushing", "conductive_bushing", 2, 6, 1),
    ("micrometric_screw", T("forge:ingots/brass"), "thread", "micrometric_screw", 6, 5, 1),
    ("instrument_housing", T("forge:ingots/brass"), "housing", "instrument_housing", 1, 8, 1),
    ("hardened_shaft", T("forge:ingots/steel"), "shaft", "hardened_shaft", 1, 12, 2),
    ("armored_bearing", T("forge:ingots/steel"), "bearing", "armored_bearing", 2, 16, 2),
    ("titanium_shaft", T("forge:ingots/titanium"), "shaft", "titanium_shaft", 1, 22, 3),
]
# Corte a Arco: (nome, entrada, gabarito, saida, qtd, segundos, nivel)
ARC = [
    ("iron_contact_strip", I("modtek:iron_plate"), "strips", "iron_contact_strip", 4, 5, 1),
    ("thin_structural_beam", I("modtek:iron_plate"), "profile", "thin_structural_beam", 2, 7, 1),
    ("copper_contact_strip", I("modtek:copper_plate"), "strips", "copper_contact_strip", 6, 4, 1),
    ("circuit_die", I("modtek:copper_plate"), "circuit", "circuit_die", 2, 6, 1),
    ("cladding_plate", I("modtek:brass_plate"), "cabinet", "cladding_plate", 1, 8, 1),
    ("reinforced_steel_beam", I("modtek:steel_plate"), "profile", "reinforced_steel_beam", 2, 12, 2),
    ("steel_vent_grille", I("modtek:steel_plate"), "perforated", "steel_vent_grille", 1, 10, 2),
    ("motherboard_base", I("modtek:silicon_plate"), "backplane", "motherboard_base", 1, 15, 2),
    ("server_panel", I("modtek:titanium_plate"), "cabinet", "server_panel", 1, 20, 2),
]
PLATES = [("iron_plate", "forge:ingots/iron"), ("copper_plate", "forge:ingots/copper"), ("brass_plate", "forge:ingots/brass"),
          ("steel_plate", "forge:ingots/steel"), ("titanium_plate", "forge:ingots/titanium"), ("silicon_plate", "forge:ingots/silicon")]


def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(obj, fh, indent=1, ensure_ascii=False)


def recipes():
    for name, inp, prof, out, n, sec, tier in LATHE:
        wj(os.path.join(DATA, "recipes", "lathe", name + ".json"), {
            "type": "modtek:lathe", "input": inp, "count": 1, "profile": prof, "tier": tier, "time": sec,
            "result": {"item": "modtek:" + out, "count": n}, "byproduct": {"item": SHAV}, "chance": 0.5})
    for name, inp, prof, out, n, sec, tier in ARC:
        wj(os.path.join(DATA, "recipes", "arc_cutting", name + ".json"), {
            "type": "modtek:arc_cutting", "input": inp, "count": 1, "profile": prof, "tier": tier, "time": sec,
            "result": {"item": "modtek:" + out, "count": n}, "byproduct": {"item": SCRAP}, "chance": 0.4})
    cr = os.path.join(DATA, "recipes", "pecas")
    for plate, tag in PLATES:                 # chapa: 2 lingotes empilhados na mesa de trabalho
        wj(os.path.join(cr, plate + ".json"), {"type": "minecraft:crafting_shaped", "category": "misc",
                                               "pattern": ["I", "I"], "key": {"I": T(tag)},
                                               "result": {"item": "modtek:" + plate}})
    shaped = {
        "lathe_bit_steel": (["  S", " S ", "F  "], {"S": T("forge:ingots/steel"), "F": I("minecraft:flint")}, 1),
        "lathe_bit_carbide": (["  D", " S ", "C  "], {"D": I("minecraft:diamond"), "S": T("forge:ingots/steel"), "C": I("minecraft:coal_block")}, 1),
        "lathe_bit_diamond": (["DDD", " S ", " S "], {"D": I("minecraft:diamond"), "S": T("forge:ingots/steel")}, 1),
        "electrode_graphite": (["C", "C", "U"], {"C": I("minecraft:coal"), "U": T("forge:ingots/copper")}, 2),
        "electrode_tungsten": (["D", "T", "S"], {"D": I("minecraft:diamond"), "T": T("forge:ingots/titanium"), "S": T("forge:ingots/steel")}, 2),
        # o Molde de Lingote nao tinha receita: travava o latao e o aco no sobrevivencia
        "ingot_mold": (["B B", "BBB"], {"B": I("minecraft:brick")}, 1),
    }
    for name, (pat, key, n) in shaped.items():
        wj(os.path.join(cr, name + ".json"), {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pat,
                                              "key": key, "result": {"item": "modtek:" + name, "count": n}})
    for name, item in (("recycle_shavings", SHAV), ("recycle_scrap", SCRAP)):   # 4 -> 1 lingote de ferro reciclado
        wj(os.path.join(DATA, "recipes", "induction", name + ".json"), {
            "type": "modtek:induction_melting", "ingredients": [{"item": item, "count": 4}],
            "temperature": 1200, "time": 8, "mold": True, "result": {"item": "minecraft:iron_ingot"}})


def assets_and_lang():
    tdir = os.path.join(ASSETS, "textures", "item")
    S = 6
    cols = 8
    sheet = Image.new("RGBA", (cols * (N * S + 8) + 8, ((len(ICONS) + cols - 1) // cols) * (N * S + 22) + 8), (30, 33, 39, 255))
    d = ImageDraw.Draw(sheet)
    for k, (name, fn) in enumerate(ICONS.items()):
        im = fn().im
        im.save(os.path.join(tdir, name + ".png"))
        wj(os.path.join(ASSETS, "models", "item", name + ".json"),
           {"parent": "minecraft:item/handheld" if name.startswith(("lathe_bit", "electrode")) else "minecraft:item/generated",
            "textures": {"layer0": "modtek:item/" + name}})
        x, y = 8 + (k % cols) * (N * S + 8), 8 + (k // cols) * (N * S + 22)
        sheet.alpha_composite(im.resize((N * S, N * S), Image.NEAREST), (x, y + 12))
        d.text((x, y), name[:16], fill=(200, 200, 200, 255))
    sheet.save(os.path.join(HERE, "previa_pecas.png"))
    for lang, idx in (("pt_br", 0), ("en_us", 1)):
        p = os.path.join(ASSETS, "lang", lang + ".json")
        with open(p, encoding="utf-8") as fh:
            data = json.load(fh)
        for name, tr in NAMES.items():
            data["item.modtek." + name] = tr[idx]
        for key, tr in GUI.items():
            data[key] = tr[idx]
        with open(p, "w", encoding="utf-8", newline="\n") as fh:
            json.dump(data, fh, indent=2, ensure_ascii=False)
            fh.write("\n")


if __name__ == "__main__":
    recipes()
    assets_and_lang()
    print(len(ICONS), "icones,", len(LATHE), "receitas de torno,", len(ARC), "de corte -> previa:", os.path.join(HERE, "previa_pecas.png"))
