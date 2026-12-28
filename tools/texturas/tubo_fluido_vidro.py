"""Visor do Tubo de Fluido vira vidro de verdade: a faixa azul pintada (agua falsa, sempre cheia) fica translucida,
e o fluido que passa de verdade (FlowFx.fluid) aparece por ela. Modelos do tubo passam a render_type translucent.
Uso: python tools/texturas/tubo_fluido_vidro.py"""
import json, os
from PIL import Image
ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
f = os.path.join(A, "textures", "block", "fluid_pipe.png")
im = Image.open(f).convert("RGBA"); p = im.load()
for y in range(32):
    for x in range(32):
        r, g, b, a = p[x, y]
        if b > 180 and b > r + 60:                       # pixels do "agua" pintada
            brilho = y in (9, 10)
            p[x, y] = (200, 235, 245, 120) if brilho else (170, 205, 220, 46)
im.save(f)
for n in ("fluid_pipe_arm", "fluid_pipe_arm_extract", "fluid_pipe_core"):
    mf = os.path.join(A, "models", "block", n + ".json")
    m = json.load(open(mf, encoding="utf-8"))
    m["render_type"] = "minecraft:translucent"
    json.dump(m, open(mf, "w", encoding="utf-8", newline="\n"), indent=2)
print("ok")
