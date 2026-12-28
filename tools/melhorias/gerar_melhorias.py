"""
Modulos de melhoria (velocidade, eficiencia, alcance): icone 16x16, modelo, receita, textos das maquinas
utilitarias e conquista. Uso: python tools/melhorias/gerar_melhorias.py
"""
import json
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
RES = os.path.join(ROOT, "src", "main", "resources")
A, D = os.path.join(RES, "assets", "modtek"), os.path.join(RES, "data", "modtek")

# placa de ceramica com contatos de latao; o simbolo no visor diz o tipo
BASE = [
    "................",
    "...b..b..b..b...",
    "..cccccccccccc..",
    ".cwwwwwwwwwwwwc.",
    ".cwddddddddddwc.",
    ".cwd........dwc.",
    ".cwd........dwc.",
    ".cwd........dwc.",
    ".cwd........dwc.",
    ".cwd........dwc.",
    ".cwd........dwc.",
    ".cwddddddddddwc.",
    ".csssssssssssc..",
    "..cccccccccccc..",
    "...b..b..b..b...",
    "................"]
SIMBOLO = {  # 8x6 dentro do visor
    "speed": ((255, 179, 71), (255, 226, 160), ["x..x....", ".xo.xo..", "..xo.xo.", "..xo.xo.", ".xo.xo..", "x..x...."]),
    "efficiency": ((91, 214, 138), (190, 250, 212), ["....xxx.", "..xxoox.", ".xxoox..", ".xoxxx..", ".xxx....", "x......."]),
    "range": ((53, 214, 240), (190, 246, 255), ["xxo..oxx", "x......x", "o..xx..o", "o..xx..o", "x......x", "xxo..oxx"]),
}
COR = {"b": (200, 155, 84), "c": (122, 130, 142), "w": (228, 232, 236), "s": (174, 182, 192), "d": (24, 27, 32)}


def icone(kind):
    c, l, rows = SIMBOLO[kind]
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(BASE):
        for x, ch in enumerate(row):
            if ch in COR:
                im.putpixel((x, y), COR[ch] + (255,))
            elif 4 <= x <= 11 and 5 <= y <= 10:
                s = rows[y - 5][x - 4]
                im.putpixel((x, y), (c if s == "x" else l if s == "o" else (14, 26, 34)) + (255,))
    return im


def wj(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(o, f, indent=1, ensure_ascii=False)
        f.write("\n")


I = lambda i: {"item": i}
CORE = {"speed": I("minecraft:sugar"), "efficiency": I("minecraft:amethyst_shard"), "range": I("minecraft:ender_pearl")}
NOMES = {"speed": ("Módulo de Velocidade", "Speed Module"), "efficiency": ("Módulo de Eficiência", "Efficiency Module"), "range": ("Módulo de Alcance", "Range Module")}

L = {
    "tooltip.modtek.upgrade.speed": ("+50% de velocidade, +25% de FE por operação", "+50% speed, +25% FE per operation"),
    "tooltip.modtek.upgrade.efficiency": ("-15% de FE por operação", "-15% FE per operation"),
    "tooltip.modtek.upgrade.range": ("Aumenta a área: túnel +8, colheita +2, braço +2, quarry +1 chunk por lado", "Bigger area: tunnel +8, harvest +2, arm +2, quarry +1 chunk per side"),
    "tooltip.modtek.upgrade.use": ("Coloque na tela da máquina (até 4 de cada)", "Place it in the machine screen (up to 4 of each)"),
    "gui.modtek.machine.upgrade_no": ("Não tem efeito nesta máquina", "No effect in this machine"),
    "gui.modtek.machine.status.idle": ("Parada: nada para fazer", "Idle: nothing to do"),
    "gui.modtek.machine.status.working": ("Trabalhando", "Working"),
    "gui.modtek.machine.status.no_power": ("Sem energia suficiente", "Not enough power"),
    "gui.modtek.machine.status.full": ("Cheia: esvazie a saída", "Full: empty the output"),
    "gui.modtek.machine.status.redstone": ("Parada pelo sinal de redstone", "Stopped by the redstone signal"),
    "gui.modtek.machine.status.no_target": ("Nada ao alcance agora", "Nothing in reach right now"),
    "gui.modtek.machine.status.no_input": ("Falta material de entrada", "Missing input material"),
    "gui.modtek.machine.status.no_template": ("Coloque o item molde no 1º slot", "Put the template item in the 1st slot"),
    "gui.modtek.machine.status.missing": ("Falta material: %s", "Missing material: %s"),
    "gui.modtek.machine.status.blocked": ("Há um bloco no caminho", "A block is in the way"),
    "gui.modtek.machine.status.protected": ("Bloco protegido ou de máquina: não mexo", "Protected or machine block: left alone"),
    "gui.modtek.machine.status.disabled": ("Desligada na configuração do servidor", "Disabled in the server config"),
    "gui.modtek.machine.status.no_ram": ("Sem RAM livre no Data-Center para esta rotina", "No free Data-Center RAM for this routine"),
    "gui.modtek.machine.boost": ("Rede do Data-Center: +%s%% de velocidade", "Data-Center network: +%s%% speed"),
    "gui.modtek.machine.redstone.0": ("Redstone: ignora", "Redstone: ignore"),
    "gui.modtek.machine.redstone.1": ("Liga com sinal", "On with signal"),
    "gui.modtek.machine.redstone.2": ("Para com sinal", "Off with signal"),
    "gui.modtek.machine.sidemode.0": ("Entra e sai", "In and out"),
    "gui.modtek.machine.sidemode.1": ("Só entra", "Input only"),
    "gui.modtek.machine.sidemode.2": ("Só sai", "Output only"),
    "gui.modtek.machine.sidemode.3": ("Fechado", "Closed"),
    "gui.modtek.machine.mode.mechanical_drill.0": ("1×1", "1×1"),
    "gui.modtek.machine.mode.mechanical_drill.1": ("Túnel 3×3", "3×3 tunnel"),
    "gui.modtek.machine.info.mechanical_drill": ("Profundidade %s de %s", "Depth %s of %s"),
    "gui.modtek.machine.info.mechanical_harvester": ("Área de colheita: %s×%s", "Harvest area: %s×%s"),
    "gui.modtek.machine.info.mechanical_arm": ("Alcance %s blocos · rotina com %s passos", "Reach %s blocks · routine with %s steps"),
    "gui.modtek.machine.info.laser_quarry": ("Camada Y %s · %s minérios", "Layer Y %s · %s ores"),
    "gui.modtek.machine.info.matter_synthesizer": ("Síntese: %s%%", "Synthesis: %s%%"),
    "gui.modtek.machine.info.drone_dock": ("Obra: %s de %s blocos", "Build: %s of %s blocks"),
    "gui.modtek.machine.tank.acid_recycler.0": ("Entrada (água ou ácido gasto): %s / %s mB", "Input (water or spent acid): %s / %s mB"),
    "gui.modtek.machine.tank.acid_recycler.1": ("Ácido limpo: %s / %s mB", "Clean acid: %s / %s mB"),
    "gui.modtek.machine.tank.cryo_plant.0": ("Água: %s / %s mB", "Water: %s / %s mB"),
    "gui.modtek.machine.tank.cryo_plant.1": ("Refrigerante criogênico: %s / %s mB", "Cryogenic coolant: %s / %s mB"),
    "gui.modtek.shaping.status.8": ("PAUSADA PELO SINAL DE REDSTONE", "PAUSED BY REDSTONE SIGNAL"),
    "gui.modtek.ai.btn.oc": ("Overclock", "Overclock"),
    "gui.modtek.ai.btn.oc_on": ("Turbo: %s s", "Turbo: %s s"),
    "gui.modtek.ai.btn.oc_wait": ("Descanso: %s s", "Cooldown: %s s"),
    "gui.modtek.ai.tip.btn.3": ("Overclock: as máquinas encostadas na rede trabalham +50% por 1 minuto. Os racks esquentam e gastam o dobro. Precisa de IA v3, resfriador ligado e menos de 60 °C.",
                                "Overclock: machines touching the network run +50% for 1 minute. Racks heat and draw double. Needs AI v3, a running cooler and under 60 °C."),
    "gui.modtek.ai.effect.ram": ("RAM → rotinas de braço %s/%s · Ecos %s/%s · até %s construtores por obra", "RAM → arm routines %s/%s · Echoes %s/%s · up to %s builders per build"),
    "gui.modtek.ai.effect.vram": ("VRAM → hologramas e Luz Sólida de até %s blocos por lado", "VRAM → holograms and Solid Light up to %s blocks per side"),
    "gui.modtek.ai.effect.disk": ("Disco → projetos salvos em Meus Projetos: %s de %s", "Disk → projects saved in My Projects: %s of %s"),
    "gui.modtek.ai.effect.cpu": ("CPU → máquinas encostadas na rede +%s%% mais rápidas", "CPU → machines touching the network +%s%% faster"),
    "gui.modtek.ai.effect.temp": ("Refrigeração → abaixo de 60 °C libera o Overclock; acima de 95 °C o rack desarma", "Cooling → under 60 °C unlocks Overclock; above 95 °C the rack trips"),
    "gui.modtek.ai.effect.net": ("LAN (Roteador): 64 blocos · WAN (Antena): dimensão inteira. Recarrega o Sinal dos chips", "LAN (Router): 64 blocks · WAN (Antenna): whole dimension. Recharges chip Signal"),
    "message.modtek.overclock.on": ("Overclock ligado por %s s", "Overclock on for %s s"),
    "message.modtek.overclock.off": ("[IA] Overclock interrompido: falta refrigeração", "[AI] Overclock stopped: not enough cooling"),
    "message.modtek.overclock.ai": ("Overclock precisa da IA v3.0+ online", "Overclock needs AI v3.0+ online"),
    "message.modtek.overclock.wait": ("Overclock ainda indisponível: %s s", "Overclock not ready: %s s"),
    "message.modtek.overclock.cooler": ("Overclock precisa de uma Unidade de Resfriamento ligada a um rack", "Overclock needs a Cooling Unit running next to a rack"),
    "message.modtek.overclock.hot": ("Racks quentes demais: baixe para menos de 60 °C", "Racks too hot: get under 60 °C"),
    "message.modtek.drone.done": ("[IA] Obra concluída: %s em [%s, %s, %s]!", "[AI] Build complete: %s at [%s, %s, %s]!"),
    "message.modtek.scanner.corner1": ("Canto 1 em [%s, %s, %s]. Agache e clique no canto 2", "Corner 1 at [%s, %s, %s]. Sneak-click corner 2"),
    "message.modtek.scanner.first": ("Marque o canto 1 primeiro", "Set corner 1 first"),
    "message.modtek.scanner.too_big": ("Grande demais: até %s blocos por lado", "Too big: up to %s blocks per side"),
    "message.modtek.scanner.no_network": ("Nenhum Data-Center ao alcance para guardar o projeto", "No Data-Center in reach to store the project"),
    "message.modtek.scanner.full": ("Disco cheio: %s projetos de %s. Instale mais discos", "Disk full: %s of %s projects. Install more drives"),
    "message.modtek.scanner.empty": ("Não há blocos nessa área", "There are no blocks in that area"),
    "message.modtek.scanner.saved": ("Projeto '%s' salvo (%s blocos). Está em Meus Projetos, na Biblioteca", "Project '%s' saved (%s blocks). Find it in My Projects, in the Library"),
    "message.modtek.scanner.none": ("Você não tem projetos salvos", "You have no saved projects"),
    "message.modtek.scanner.removed": ("Projeto '%s' apagado", "Project '%s' deleted"),
    "tooltip.modtek.blueprint_scanner": ("Salva suas construções (até 32×32×32) em Meus Projetos", "Saves your builds (up to 32×32×32) in My Projects"),
    "tooltip.modtek.blueprint_scanner.use": ("Clique: canto 1 · Agachar + clique: canto 2 · Agachar + clique no ar: apaga o último", "Click: corner 1 · Sneak-click: corner 2 · Sneak-click air: delete the last one"),
    "tooltip.modtek.blueprint_scanner.name": ("Renomeie na bigorna para dar nome ao projeto", "Rename it in an anvil to name the project"),
}
LADOS = {"down": ("Baixo", "Down", "B", "D"), "up": ("Cima", "Up", "C", "U"), "north": ("Norte", "North", "N", "N"), "south": ("Sul", "South", "S", "S"),
         "west": ("Oeste", "West", "O", "W"), "east": ("Leste", "East", "L", "E")}


def main():
    prev = Image.new("RGBA", (3 * 136 + 8, 144), (30, 33, 39, 255))
    for i, k in enumerate(SIMBOLO):
        im = icone(k)
        n = k + "_upgrade"
        im.save(os.path.join(A, "textures", "item", n + ".png"))
        prev.alpha_composite(im.resize((128, 128), Image.NEAREST), (8 + i * 136, 8))
        wj(os.path.join(A, "models", "item", n + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + n}})
        wj(os.path.join(D, "recipes", n + ".json"), {
            "type": "modtek:assembly", "category": "misc", "pattern": ["BDB", "DXD", "BRB"],
            "key": {"B": I("modtek:brass_plate"), "D": I("modtek:circuit_die"), "X": CORE[k], "R": I("minecraft:redstone")},
            "result": {"item": "modtek:" + n, "count": 1}})
        L["item.modtek." + n] = NOMES[k]
    prev.save(os.path.join(HERE, "previa_melhorias.png"))
    for d, (p, e, ps, es) in LADOS.items():
        L[f"gui.modtek.machine.side.{d}"] = (p, e)
        L[f"gui.modtek.machine.side.{d}.short"] = (ps, es)
    for i, lang in enumerate(("pt_br", "en_us")):
        p = os.path.join(A, "lang", lang + ".json")
        with open(p, encoding="utf-8") as f:
            o = json.load(f)
        o.update({k: v[i] for k, v in L.items()})
        with open(p, "w", encoding="utf-8", newline="\n") as f:
            json.dump(o, f, indent=2, ensure_ascii=False)
            f.write("\n")
    print("ok", len(L), "textos")


if __name__ == "__main__":
    main()
