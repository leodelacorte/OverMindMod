"""Da para chegar em todo item do mod jogando sobrevivencia, na ordem certa?

Comeca com os itens do Minecraft + minerios do mod que nascem no mundo e vai fabricando. Uma receita de maquina so vale
depois que a propria maquina ja foi fabricada. Mostra o que fica fora de alcance. Uso: python tools/conteudo/checar_alcance.py
"""
import re
from receitas import *

MACHINE = {"arc_cutting": "arc_cutter", "lathe": "cnc_lathe", "resonant_crushing": "resonant_hammer", "leaching": "leaching_vat",
           "induction_melting": "induction_furnace", "assembly": "engineering_workbench"}
CODE = {"modtek:exotic_isotope": "modtek:accelerator_controller", "modtek:precipitated_crystal": "modtek:crystallizer_controller"}
D = R + "modtek/"
lang = json.load(open("src/main/resources/assets/modtek/lang/pt_br.json", encoding="utf-8"))
mine = {"modtek:" + k.split(".")[2] for k in lang if re.fullmatch(r"(item|block)\.modtek\.[a-z0-9_]+", k)}
types = collections.Counter(d["type"] for n, d in rec.items() if n.startswith("modtek"))
print("tipos:", dict(types))
have = {i for o in [r[1] for r in rows] for s, _ in o for i in s if not i.startswith("modtek:")}
for f in glob.glob(D + "worldgen/configured_feature/*.json"):
    have |= {b for b in re.findall(r'"(modtek:[a-z0-9_]+)"', open(f, encoding="utf-8").read())}
drops = {}
for f in glob.glob(D + "loot_tables/blocks/*.json"):
    b = "modtek:" + os.path.basename(f)[:-5]
    drops[b] = set(re.findall(r'"name": *"(modtek:[a-z0-9_]+)"', open(f, encoding="utf-8").read()))
order, turn = {}, 0
while True:
    turn += 1
    new = set()
    for name, ins, outs in rows:
        m = MACHINE.get(rec[name]["type"].split(":")[1])
        if m and "modtek:" + m not in have: continue
        if all(o & have for o, _ in ins): new |= {i for i, _ in outs}
    for b, d in drops.items():
        if b in have: new |= d
    new |= {i for i, m in CODE.items() if m in have}
    new -= have
    if not new: break
    have |= new
    for i in new: order[i] = turn
gone = sorted(mine - have)
print("itens do mod:", len(mine), "| alcancados em", turn - 1, "etapas | fora de alcance:", len(gone))
print(" ", gone)
used = {i for _, a, _ in rows for o, _ in a for i in o}
print("maior caminho:", sorted((t, i) for i, t in order.items() if i in mine)[-6:])
