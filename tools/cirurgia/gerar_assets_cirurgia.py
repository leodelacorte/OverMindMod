"""
Fase 4 - dados e arte da Camara Cirurgica (tema "industrial" da Era 3): texturas/modelos/blockstates/loot das 4
pecas, blockstate do controlador com FORMED, icones dos 3 chips de pilar, receitas (Bancada), traducoes,
conquistas e a simulacao da camara na biblioteca (maquinas_do_mod/camara_cirurgica).
Uso: python tools/cirurgia/gerar_assets_cirurgia.py
"""
import json
import math
import os
import sys

os.environ["MODTEK_ERA2_TEMA"] = "industrial"
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era2"))
sys.path.insert(0, os.path.join(HERE, "..", "simulacoes"))
import repintar_blocos as rb  # noqa: E402
from PIL import Image  # noqa: E402

ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
D = os.path.join(ROOT, "src", "main", "resources", "data")


def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(obj, fh, indent=1, ensure_ascii=False)


def arm_tex():
    f = rb.frame("F", "S", 3)
    rb.circle(f, 16, 16, 7, rb.S[1])
    rb.circle(f, 16, 16, 7, rb.Y[3], ring=1.2)
    f.fill(4, 15, 28, 18, rb.F[3])
    f.fill(24, 14, 28, 19, rb.Y[3])
    return f


TEX = {"sg_base_side": rb.side, "sg_base_top": rb.top, "sg_frame": lambda: rb.frame("F", "S", 3),
       "sg_arm": arm_tex, "sg_lamp": rb.chamber}
PARTS = {"surgical_base": ("sg_base_top", "sg_base_side"), "surgical_frame": ("sg_frame", "sg_frame"),
         "precision_arm": ("sg_frame", "sg_arm"), "operating_lamp": ("sg_lamp", "sg_frame")}


def blocks():
    rb.era2.usina("cirurgia")
    for n, fn in TEX.items():
        fn().image().save(os.path.join(A, "textures", "block", n + ".png"))
    tag_p = os.path.join(D, "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    tag = json.load(open(tag_p))
    for name, (top, side) in PARTS.items():
        wj(os.path.join(A, "models", "block", name + ".json"), {"parent": "minecraft:block/cube_bottom_top",
           "textures": {"top": "modtek:block/" + top, "bottom": "modtek:block/" + top, "side": "modtek:block/" + side}})
        wj(os.path.join(A, "blockstates", name + ".json"), {"variants": {
            "formed=false": {"model": "modtek:block/" + name}, "formed=true": {"model": "modtek:block/" + name}}})
        wj(os.path.join(A, "models", "item", name + ".json"), {"parent": "modtek:block/" + name})
        wj(os.path.join(D, "modtek", "loot_tables", "blocks", name + ".json"), {"type": "minecraft:block", "pools": [{
            "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": "modtek:" + name}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
        if "modtek:" + name not in tag["values"]:
            tag["values"].append("modtek:" + name)
    wj(tag_p, tag)
    v = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for formed in ("false", "true"):
            e = {"model": "modtek:block/surgical_chamber"}
            if y:
                e["y"] = y
            v[f"facing={facing},formed={formed}"] = e
    wj(os.path.join(A, "blockstates", "surgical_chamber.json"), {"variants": v})


def chip_icon(name, glow, motif):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    dark, edge, gold = (26, 30, 38), (70, 78, 92), (222, 178, 74)
    for y in range(2, 14):
        for x in range(2, 14):
            im.putpixel((x, y), (edge if x in (2, 13) or y in (2, 13) else dark) + (255,))
    for k in range(3, 13, 2):                                   # pinos dourados
        for x, y in ((k, 1), (k, 14), (1, k), (14, k)):
            im.putpixel((x, y), gold + (255,))
    for x, y in motif:
        im.putpixel((x, y), glow + (255,))
    im.save(os.path.join(A, "textures", "item", name + ".png"))
    wj(os.path.join(A, "models", "item", name + ".json"), {"parent": "minecraft:item/generated",
       "textures": {"layer0": "modtek:item/" + name}})


def chips():
    prism = [(8, 4), (7, 5), (9, 5), (6, 6), (10, 6), (5, 7), (11, 7), (5, 8), (6, 8), (7, 8), (8, 8), (9, 8), (10, 8), (11, 8),
             (8, 9), (8, 10), (7, 11), (9, 11)]
    wave = [(x, round(8 + 2.5 * math.sin((x - 3) * 0.9))) for x in range(3, 13)] + [(x, round(8 - 2.5 * math.sin((x - 3) * 0.9))) for x in range(4, 12, 2)]
    spiral = [(round(8 + r * math.cos(r * 1.3)), round(8 + r * math.sin(r * 1.3))) for r in [i * 0.35 for i in range(1, 15)]]
    chip_icon("photonic_chip", (255, 236, 150), prism)
    chip_icon("cymatic_chip", (120, 235, 250), wave)
    chip_icon("echo_chip", (196, 150, 255), spiral)


def recipes():
    r = os.path.join(D, "modtek", "recipes", "cirurgia")
    P = lambda i: {"item": "modtek:" + i}
    I = lambda i: {"item": "minecraft:" + i}
    def asm(name, pat, key, n=1):
        wj(os.path.join(r, name + ".json"), {"type": "modtek:assembly", "category": "misc", "pattern": pat, "key": key,
                                             "result": {"item": "modtek:" + name, "count": n}})
    asm("surgical_base", ["PPP", "BRB", "PPP"], {"P": P("titanium_plate"), "B": P("reinforced_steel_beam"), "R": I("redstone")}, 4)
    asm("surgical_frame", ["B B", " G ", "B B"], {"B": P("reinforced_steel_beam"), "G": P("borosilicate_glass")}, 4)
    asm("precision_arm", [" S ", "HAH", " C "], {"S": P("titanium_shaft"), "H": P("armored_bearing"), "A": P("mechanical_arm"),
                                                 "C": P("circuit_die")})
    asm("operating_lamp", ["PPP", "LGL", " C "], {"P": P("titanium_plate"), "L": I("glowstone"), "G": P("borosilicate_glass"),
                                                  "C": P("circuit_die")})
    for chip, extra in (("photonic_chip", I("prismarine_crystals")), ("cymatic_chip", I("amethyst_shard")),
                        ("echo_chip", I("echo_shard"))):
        asm(chip, ["XCX", "IMI", "XCX"], {"X": extra, "C": P("circuit_die"), "I": P("exotic_isotope"), "M": P("motherboard_base")})


def lang():
    add = {
        "block.modtek.surgical_base": ("Base Cirúrgica", "Surgical Base"),
        "block.modtek.surgical_frame": ("Moldura Cirúrgica", "Surgical Frame"),
        "block.modtek.precision_arm": ("Braço de Precisão", "Precision Arm"),
        "block.modtek.operating_lamp": ("Luz Cirúrgica", "Operating Lamp"),
        "item.modtek.photonic_chip": ("Chip Fotônico", "Photonic Chip"),
        "item.modtek.cymatic_chip": ("Chip Cimático", "Cymatic Chip"),
        "item.modtek.echo_chip": ("Chip de Eco", "Echo Chip"),
        "tooltip.modtek.implant.photonic_chip": ("Pilar da Luz Sólida: captura luz e tece estruturas de luz.", "Solid Light pillar: captures light and weaves light structures."),
        "tooltip.modtek.implant.cymatic_chip": ("Pilar Acústico: frequências que leem, soltam e moldam a matéria.", "Acoustic pillar: frequencies that read, loosen and shape matter."),
        "tooltip.modtek.implant.echo_chip": ("Pilar das Bobinas de Eco: grava e reproduz ações e impactos.", "Echo Coil pillar: records and replays actions and impacts."),
        "tooltip.modtek.implant.install": ("Instale na Câmara Cirúrgica (a IA opera)", "Install in the Surgical Chamber (the AI operates)"),
        "tooltip.modtek.surgical.req": ("Multibloco 3x4x3 ligado a um Data-Center com IA v3+", "3x4x3 multiblock linked to a Data Center with AI v3+"),
        "tooltip.modtek.surgical.use": ("Clique: painel de cirurgia (entre no centro da câmara)", "Click: surgery panel (stand in the chamber center)"),
        "surgery.modtek.busy": ("Já há uma cirurgia em andamento", "A surgery is already running"),
        "surgery.modtek.not_formed": ("A câmara não está montada", "The chamber is not built"),
        "surgery.modtek.not_inside": ("Entre no centro da câmara", "Stand in the chamber center"),
        "surgery.modtek.no_ai": ("Precisa de IA v3.0+ online na rede", "Needs an online AI v3.0+ on the network"),
        "surgery.modtek.not_installed": ("Este chip não está instalado", "This chip is not installed"),
        "surgery.modtek.already": ("Este chip já está instalado", "This chip is already installed"),
        "surgery.modtek.load": ("Carga neural: %s + %s passaria de %s", "Neural load: %s + %s would exceed %s"),
        "surgery.modtek.no_chip": ("O chip precisa estar no inventário", "The chip must be in your inventory"),
        "surgery.modtek.cpu": ("CPU do cluster %s / %s", "Cluster CPU %s / %s"),
        "surgery.modtek.coolers": ("Resfriamento %s / %s unidades", "Cooling %s / %s units"),
        "surgery.modtek.hot": ("Racks quentes demais: %s °C (máx. %s °C)", "Racks too hot: %s °C (max %s °C)"),
        "surgery.modtek.no_energy": ("Energia insuficiente (precisa de %s FE)", "Not enough energy (needs %s FE)"),
        "surgery.modtek.start": ("A IA iniciou a cirurgia: %s · precisão %s%%", "The AI started the surgery: %s · precision %s%%"),
        "surgery.modtek.start_remove": ("A IA iniciou a remoção: %s", "The AI started the removal: %s"),
        "surgery.modtek.paused": ("Cirurgia pausada: falta energia", "Surgery paused: out of energy"),
        "surgery.modtek.abort_left": ("Cirurgia abortada: o paciente saiu da câmara (chip devolvido)", "Surgery aborted: patient left the chamber (chip returned)"),
        "surgery.modtek.abort_broken": ("Cirurgia abortada: a câmara foi desmontada (chip devolvido)", "Surgery aborted: chamber broken (chip returned)"),
        "surgery.modtek.removed": ("Chip removido: %s", "Chip removed: %s"),
        "surgery.modtek.complication": ("Complicação na cirurgia (risco era %s%%): o chip foi devolvido intacto", "Surgery complication (risk was %s%%): the chip was returned intact"),
        "surgery.modtek.success": ("Cirurgia concluída: %s instalado · calibração %s%%", "Surgery complete: %s installed · calibration %s%%"),
        "surgery.modtek.build_hint": ("Falta montar a câmara: confira %s %s %s", "Chamber incomplete: check %s %s %s"),
        "surgery.modtek.req.formed": ("Câmara montada", "Chamber built"),
        "surgery.modtek.req.inside": ("Paciente no centro", "Patient in the center"),
        "surgery.modtek.req.ai": ("IA v3.0+ online", "AI v3.0+ online"),
        "surgery.modtek.req.cpu": ("CPU %s / %s", "CPU %s / %s"),
        "surgery.modtek.req.coolers": ("Resfriamento %s / %s", "Cooling %s / %s"),
        "surgery.modtek.req.temp": ("Racks %s °C ≤ %s °C", "Racks %s °C ≤ %s °C"),
        "surgery.modtek.req.energy": ("Energia %s / %s FE", "Energy %s / %s FE"),
        "surgery.modtek.req.load": ("Carga neural %s + %s ≤ %s", "Neural load %s + %s ≤ %s"),
        "surgery.modtek.req.chip": ("Chip no inventário", "Chip in inventory"),
        "surgery.modtek.estimate": ("Precisão %s%% · risco %s%% · calibração %s%%", "Precision %s%% · risk %s%% · calibration %s%%"),
        "surgery.modtek.btn_install": ("INICIAR CIRURGIA", "START SURGERY"),
        "surgery.modtek.btn_remove": ("REMOVER CHIP", "REMOVE CHIP"),
        "surgery.modtek.neural_load": ("Carga neural %s / %s", "Neural load %s / %s"),
        "surgery.modtek.installed_calib": ("Instalado · calibração %s%%", "Installed · calibration %s%%"),
        "surgery.modtek.in_inventory": ("No inventário", "In inventory"),
        "surgery.modtek.tier": ("Nível %s · falta o chip", "Tier %s · chip missing"),
        "surgery.modtek.stage.0": ("Pronta", "Ready"),
        "surgery.modtek.stage.1": ("Escaneando", "Scanning"),
        "surgery.modtek.stage.2": ("Sedação", "Sedation"),
        "surgery.modtek.stage.3": ("IA operando", "AI operating"),
        "surgery.modtek.stage.4": ("Fechamento", "Closing"),
        "surgery.modtek.stage.paused": (" · PAUSADA", " · PAUSED"),
        "advancement.modtek.pillar_chip.title": ("Ondas e Sinais", "Waves and Signals"),
        "advancement.modtek.pillar_chip.desc": ("Instale um chip de pilar (Fotônico, Cimático ou Eco)", "Install a pillar chip (Photonic, Cymatic or Echo)"),
    }
    for lang_id, i in (("pt_br", 0), ("en_us", 1)):
        p = os.path.join(A, "lang", lang_id + ".json")
        d = json.load(open(p, encoding="utf-8"))
        for k, v in add.items():
            d[k] = v[i]
        with open(p, "w", encoding="utf-8", newline="\n") as fh:
            json.dump(d, fh, indent=2, ensure_ascii=False)
            fh.write("\n")


def advancements():
    adv = os.path.join(D, "modtek", "advancements")
    first = json.load(open(os.path.join(adv, "first_implant.json")))
    first["criteria"] = {"done": {"trigger": "minecraft:impossible"}}       # dada pela cirurgia (AdvancementHelper)
    wj(os.path.join(adv, "first_implant.json"), first)
    wj(os.path.join(adv, "pillar_chip.json"), {"parent": "modtek:first_implant", "display": {
        "icon": {"item": "modtek:photonic_chip"}, "title": {"translate": "advancement.modtek.pillar_chip.title"},
        "description": {"translate": "advancement.modtek.pillar_chip.desc"}, "frame": "challenge",
        "show_toast": True, "announce_to_chat": True, "hidden": False},
        "criteria": {"done": {"trigger": "minecraft:impossible"}}})


def simulation():
    import gerar_simulacoes as gs
    b = {}
    M = "modtek:"
    for a in range(3):
        for z in range(3):                       # x = a, z = profundidade (0 = frente)
            b[(a, 0, z)] = M + "surgical_base"
            for y in (1, 2, 3):
                center, door = (a, z) == (1, 1), (a, z) == (1, 0)
                if y == 3:
                    b[(a, y, z)] = M + ("operating_lamp" if center else "surgical_frame")
                elif not (center or door):
                    b[(a, y, z)] = M + ("precision_arm" if y == 2 and z == 1 else "surgical_frame")
    b[(1, 0, 0)] = M + "surgical_chamber[facing=north]"
    gs.save("maquinas_do_mod", "camara_cirurgica", b, {
        "name": "Câmara Cirúrgica", "description": "Multibloco 3x4x3 da Fase 4: a IA do Data-Center opera e instala chips.",
        "tags": ["cirurgia", "chip", "implante", "era 3", "multibloco"],
        "notes": ["A frente (porta) e o centro ficam vazios: o paciente entra e fica no meio.",
                  "Ligue o controlador por cabo/fibra a um Data-Center com IA v3.0+ e resfriamento."]})


if __name__ == "__main__":
    blocks()
    chips()
    recipes()
    lang()
    advancements()
    simulation()
    print("ok")
