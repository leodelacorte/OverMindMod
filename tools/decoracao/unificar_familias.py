"""
Pisos, chapas, grades, vigas, corrimaos e vidros das 3 familias, desenhados limpos com UMA paleta por familia (sem mancha, sem chiado).
Viga e corrimao vem de gerar_decoracao.py. O miolo do vidro tem a MESMA cor do _ctm: assim os vidros ligados nao mostram faixas.
Uso: python tools/decoracao/unificar_familias.py
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gerar_decoracao as g
from gerar_decoracao import Tex, h, mixc

B = os.path.join(g.A, "textures", "block")
VIDRO = {"workshop": (206, 214, 204, 74), "ceramic": (176, 226, 240, 70), "titanium": (126, 178, 214, 84)}


def placa(t, x0, y0, x1, y1, R, k=0.0):
    """Placa saltada: borda clara em cima, escura embaixo, miolo liso escurecendo pouco."""
    lo, base, hi = R
    for y in range(y0, y1):
        t.r(x0, y, x1, y + 1, mixc(mixc(base, hi, .12), mixc(base, lo, .22), min(1, (y - y0) / max(1, y1 - y0 - 1) + k)))
    t.r(x0, y0, x1, y0 + 1, mixc(base, hi, .8)).r(x0, y1 - 1, x1, y1, mixc(base, lo, .8)).r(x0, y0 + 1, x0 + 1, y1 - 1, mixc(base, hi, .35)).r(x1 - 1, y0 + 1, x1, y1 - 1, mixc(base, lo, .4))


def familia(e):
    p = g.ERAS[e]
    m, c, d = ([h(x) for x in p[k]] for k in "mcd")
    chapa = m if e == "workshop" else c                                  # Oficina = grafite; Ceramica = creme; Titanio = titanio claro
    junta = mixc(m[0], m[1], .25)
    out = {}
    for nome, passo, brilho in (("tiles", 16, 0), ("tiles_2", 8, 0), ("tiles_3", 16, .35)):
        t = Tex(junta)
        for i in range(0, 32, passo):
            for j in range(0, 32, passo):
                placa(t, i, j, i + passo - 1, j + passo - 1, chapa, brilho if (i // passo + j // passo) % 2 else 0)
        out[nome] = t
    t = Tex(junta); placa(t, 1, 1, 31, 31, chapa)                         # chapa xadrez: gomos grandes alternados
    for i in range(4):
        for j in range(4):
            x, y = 3 + i * 7, 3 + j * 7
            for k in range(4):
                a, b = (x + k, y + 3 - k) if (i + j) % 2 else (x + k, y + k)
                t.r(a, b + 1, a + 2, b + 2, mixc(chapa[1], chapa[0], .6)); t.r(a, b, a + 2, b + 1, mixc(chapa[1], chapa[2], .85))
    out["tread_plate"] = t
    t = Tex()                                                             # grade: 3 barras largas em cada sentido, vao de verdade
    for q in (0, 9, 19, 28):
        t.r(q, 0, q + 4, 32, chapa[1]).r(q, 0, q + 1, 32, chapa[2]).r(q + 3, 0, q + 4, 32, chapa[0])
    for q in (0, 9, 19, 28):
        t.r(0, q, 32, q + 4, chapa[1]).r(0, q, 32, q + 1, chapa[2]).r(0, q + 3, 32, q + 4, chapa[0])
    out["grate"] = t
    liso = mixc(chapa[1], chapa[2], .1)
    t = Tex(liso).r(0, 0, 32, 1, mixc(chapa[1], chapa[2], .7)).r(0, 31, 32, 32, mixc(chapa[1], chapa[0], .7)).r(0, 1, 1, 31, mixc(chapa[1], chapa[2], .35)).r(31, 1, 32, 31, mixc(chapa[1], chapa[0], .4))
    out["panel_smooth"] = t; out["panel_smooth_ctm"] = Tex(liso)
    v = VIDRO[e]
    t = Tex(v)
    for y in range(3, 29):                                                # dois reflexos em diagonal
        for x in range(3, 29):
            if 17 <= x + y <= 20 or 23 <= x + y <= 23: t.im.putpixel((x, y), (255, 255, 255, 96))
    f = m if e != "ceramic" else c
    t.r(0, 0, 32, 3, f[1]).r(0, 29, 32, 32, f[1]).r(0, 0, 3, 32, f[1]).r(29, 0, 32, 32, f[1]).r(0, 0, 32, 1, f[2]).r(0, 31, 32, 32, f[0])
    t.r(2, 2, 30, 3, f[0]).r(2, 2, 3, 30, f[0]).r(2, 29, 30, 30, f[2]).r(29, 2, 30, 30, f[2])
    for x in (0, 30):
        for y in (0, 30): t.rivet(x, y, d)
    out["glass"] = t; out["glass_ctm"] = Tex(v)
    for k, x in out.items(): x.im.save(os.path.join(B, f"{e}_{k}.png"))


if __name__ == "__main__":
    for e in g.ERAS:
        guarda = {k: open(k, "rb").read() for k in (os.path.join(B, f) for f in os.listdir(B) if f.startswith(e + "_"))}
        g.texturas(e)                                                     # grava tudo da familia...
        for k, b in guarda.items():                                       # ...e volta o que nao e viga nem corrimao
            if not any(s in os.path.basename(k) for s in ("_beam", "_railing")): open(k, "wb").write(b)
        familia(e)
    im = Image.open(os.path.join(B, "borosilicate_glass.png")).convert("RGBA")
    c = [im.getpixel((x, y)) for x in range(6, 26) for y in range(6, 26)]
    Image.new("RGBA", im.size, max(set(c), key=c.count)).save(os.path.join(B, "borosilicate_glass_ctm.png"))
