"""Confere modelos/texturas/blockstates/idioma e monta a previa das texturas novas das maquinas e itens."""
import glob, json, os, re
from PIL import Image
from lib import *

bad = []
for f in glob.glob(A + "/models/**/*.json", recursive=True) + glob.glob(A + "/blockstates/*.json"):
    t = open(f, encoding="utf-8").read()
    for kind, ref in re.findall(r'"(model|parent)": *"modtek:([^"]+)"', t):
        if not ref.startswith("models/") and not os.path.exists(os.path.join(A, "models", ref + ".json")):
            bad.append((os.path.basename(f), "modelo", ref))
    for ref in re.findall(r'"(?:layer\d|top|bottom|side|front|end|texture|particle|[a-z])": *"modtek:((?:block|item)/[^"]+)"', t):
        if not os.path.exists(os.path.join(A, "textures", ref + ".png")) and not os.path.exists(os.path.join(A, "models", ref + ".json")):
            bad.append((os.path.basename(f), "textura", ref))
lg = json.load(open(A + "/lang/pt_br.json", encoding="utf-8"))
new = ["item_drum", "item_drum_large", "transport_pad", "atomized_engine", "atomized_fuel", "pure_fuel", "coil_magnet", "shock_baton", "grapple_hook"]
new += [e + "_" + k for e in ("workshop", "ceramic", "titanium") for k in ("door", "trapdoor", "table", "duct")] + ["workshop_shelf", "ceramic_cabinet", "titanium_console"]
for n in new:
    if not os.path.exists(A + "/models/item/%s.json" % n): bad.append((n, "sem modelo de item", ""))
    if not ("block.modtek." + n in lg or "item.modtek." + n in lg): bad.append((n, "sem nome", ""))
print("problemas:", bad[:20], len(bad))
names = ["item/atomized_fuel", "item/pure_fuel", "item/coil_magnet", "item/shock_baton", "item/grapple_hook"]
sheet = Image.new("RGBA", (6 * 132, 132), (30, 33, 38, 255))
for i, n in enumerate(names):
    im = Image.open(os.path.join(A, "textures", n + ".png")).convert("RGBA").resize((128, 128), Image.NEAREST)
    sheet.paste(im, (i % 6 * 132 + 2, i // 6 * 132 + 2), im)
sheet.save(os.path.join(os.path.dirname(__file__), "previa_maquinas.png"))
