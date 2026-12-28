"""Textura auxiliar <vidro>_ctm.png do vidro conectado: a mesma textura com a moldura (3 texels) trocada pelo
vidro limpo (cor mais comum do miolo). O ConnectedGlassModel usa ela nas emendas entre blocos.
Uso: python tools/texturas/gerar_vidro_limpo.py"""
import os
from collections import Counter
from PIL import Image
ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
T = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek", "textures", "block")
for n in ("workshop_glass", "ceramic_glass", "titanium_glass", "borosilicate_glass"):
    im = Image.open(os.path.join(T, n + ".png")).convert("RGBA")
    p = im.load()
    miolo = Counter(p[x, y] for x in range(3, 29) for y in range(3, 29))
    limpo = miolo.most_common(1)[0][0]
    out = Image.new("RGBA", im.size, limpo)
    out.save(os.path.join(T, n + "_ctm.png"))
    print(n, "vidro limpo =", limpo)
