"""
Gerador de Vibracao / Impacto (Piezoeletrico) - bloco 1x1 (ModTek Era 1, Forge 1.20.1).

Referencia: referencias/gerador_piezo_1x1_ref.jpeg (copiar o mais fiel possivel). Estetica via tools/era1/era1.py.
Corpo de grafite vazado em volta de uma camara central (cristal no meio, sobre um berco de aco):
  frente   : janela com moldura de aco, grade (2 barras verticais + 1 horizontal) e vidro; embaixo relogio,
             lampada ambar e cotovelo de latao.
  direita  : outra janela igual (a camara aparece pelos dois lados, como na vista isometrica).
  esquerda : chapa lisa com tubo de latao vertical.
  tras     : venezianas, grade vertical e a tomada de FE em moldura de latao.
  topo     : 4 molas de latao nos cantos e a PLACA DE IMPACTO de aco com pino central (grupo "plate", afunda e
             volta com efeito de mola no BlockEntityRenderer).
Estados: has_crystal=false/true ("@crystal": cristal ambar facetado e lampada acesa). active so liga a luz do bloco.

Uso: python tools/piezo/gerar_piezo.py
"""
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403

REF_IMG = os.path.join(ROOT, "referencias", "gerador_piezo_1x1_ref.jpeg")
NAME = "piezo_generator"

RAMP["EMB"] = [(40, 26, 12), (58, 38, 16), (78, 52, 22), (100, 68, 30), (124, 86, 40)]   # lampada/cristal apagados


# ============================================================================================
# Vistas desenhadas
# ============================================================================================
def frame_face(v, a0, a1, seed, b0=0, b1=13):
    v.bevel(a0, a1, b0, b1, F)
    v.grad(a0, a1, b0, b1, 1.05, .9)
    v.wear(a0, a1, b0, b1, F, seed, 3)


def paint_views():
    vs = make_views(1)
    front, back, top, endl, endr = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]

    frame_face(front, 1, 15, 11)
    panel(front, 1.5, 14.5, .5, 4, 12, rivets=False)      # faixa de instrumentos
    panel(front, 1.5, 14.5, 11.25, 12.75, 13)

    frame_face(back, 1, 15, 21)
    panel(back, 1.5, 14.5, .5, 12.5, 22)
    vent(back, 2.5, 7.5, 7, 11)                              # venezianas
    vent(back, 2.5, 7.5, 1.5, 5.5, vertical=True)

    top.fill(0, 16, 0, 16, DARK)
    frame_face(top, 1, 15, 31, 1, 15)
    panel(top, 1.5, 14.5, 1.5, 14.5, 32)

    frame_face(endl, 1, 15, 41)
    panel(endl, 1.5, 14.5, .5, 12.5, 42)
    frame_face(endr, 1, 15, 51)
    panel(endr, 1.5, 14.5, .5, 4, 52, rivets=False)
    endl.brighten(1.08)
    endr.brighten(1.08)
    return vs


def dial_img():
    """Relogio 3.5 x 3.5 unidades (7 x 7 texels): aro de aco, fundo claro, escala e marca vermelha."""
    import math
    n = 7
    img = Image.new("RGBA", (n, n), F[1] + (255,))
    p = img.load()
    c = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            r = math.hypot(x - c, y - c)
            if r <= c + .3:
                p[x, y] = ((S[3] if y < c else S[1]) if r > c - .7 else (P[4] if y < c + 1 else P[3])) + (255,)
    for (x, y) in ((1, 3), (2, 1), (4, 1)):                  # escala em arco (cinza fino)
        p[x, y] = S[1] + (255,)
    p[5, 2] = (200, 50, 30) + (255,)                         # zona vermelha
    for (x, y) in ((3, 4), (4, 3), (5, 2)):                   # ponteiro do centro ate a zona vermelha
        p[x, y] = GRAFITE + (255,)
    p[3, 5] = B[2] + (255,)                                   # eixo de latao
    return img


# ============================================================================================
# Geometria
# ============================================================================================
def window_x(b, z_frame, z_bar, z_glass):
    """Janela da frente (plano X-Y): moldura de aco, 2 barras verticais, 1 horizontal e vidro."""
    b.part("moldura", "S", (3.5, 4.5), (4, 11), z_frame, style="rivet")
    b.part("moldura", "S", (11.5, 12.5), (4, 11), z_frame, style="rivet")
    b.part("moldura", "S", (4.5, 11.5), (4, 5), z_frame)
    b.part("moldura", "S", (4.5, 11.5), (10, 11), z_frame)
    for x0 in (6.5, 9):
        b.part("barra", "F", (x0, x0 + .5), (5, 10), z_bar, style="pipe")
    b.part("barra", "F", (4.5, 11.5), (7.5, 8), (z_bar[0] + .5, z_bar[1] + .5), style="pipe")
    b.part("vidro", "S", (4.5, 11.5), (5, 10), z_glass, style="glass")


def window_z(b, x_frame, x_bar, x_glass):
    """Janela da direita (plano Z-Y), espelho da frente."""
    b.part("moldura", "S", x_frame, (4, 11), (3.5, 4.5), style="rivet")
    b.part("moldura", "S", x_frame, (4, 11), (11.5, 12.5), style="rivet")
    b.part("moldura", "S", x_frame, (4, 5), (4.5, 11.5))
    b.part("moldura", "S", x_frame, (10, 11), (4.5, 11.5))
    for z0 in (6.5, 9):
        b.part("barra", "F", x_bar, (5, 10), (z0, z0 + .5), style="pipe")
    b.part("barra", "F", (x_bar[0] - .5, x_bar[1] - .5), (7.5, 8), (4.5, 11.5), style="pipe")
    b.part("vidro", "S", x_glass, (5, 10), (4.5, 11.5), style="glass")


def crystal(b, lit):
    """Cristal piezoeletrico facetado (ambar) em cima do berco: ponta central e 4 lascas inclinadas."""
    mat, st = ("A", "glow") if lit else ("EMB", "glow")
    b.part("cristal", mat, (7, 9), (5, 10), (7, 9), style=st, emissive=lit,
           rot=("z", 22.5, (8, 5, 8)))
    b.part("cristal", mat, (5.5, 7), (5, 8), (7.5, 8.5), style=st, emissive=lit, rot=("z", -22.5, (6.25, 5, 8)))
    b.part("cristal", mat, (9, 10.5), (5, 8.5), (7.5, 8.5), style=st, emissive=lit, rot=("z", 22.5, (9.75, 5, 8)))
    b.part("cristal", mat, (7.5, 8.5), (5, 7.5), (5.5, 7), style=st, emissive=lit, rot=("x", 22.5, (8, 5, 6.25)))
    b.part("cristal", mat, (7.5, 8.5), (5, 8), (9, 10.5), style=st, emissive=lit, rot=("x", -22.5, (8, 5, 9.75)))


def build():
    b = Model(1)
    # ---------------- corpo de grafite vazado (camara central x 4..12, z 4..12, y 4..11) ----------------
    b.body("base", (1, 15), (0, 4), (1, 15), out=("north", "south", "east", "west"))
    b.body("tampo", (1, 15), (11, 13), (1, 15), out=("north", "south", "east", "west", "up"))
    for (bx, bz, out) in (((1, 4), (1, 4), ("north", "west")), ((12, 15), (1, 4), ("north", "east")),
                          ((1, 4), (12, 15), ("south", "west")), ((12, 15), (12, 15), ("south", "east"))):
        b.body("coluna", bx, (4, 11), bz, out=out)
    b.body("parede_esq", (1, 4), (4, 11), (4, 12), out=("west",))
    b.body("parede_tras", (4, 12), (4, 11), (12, 15), out=("south",))

    # ---------------- camara: berco de aco ----------------
    b.part("berco", "S", (6, 10), (4, 5), (6, 10), style="rivet")
    for (x0, z0) in ((5.5, 7.5), (10, 7.5), (7.5, 5.5), (7.5, 10)):
        b.part("garra", "B", (x0, x0 + .5), (4, 5.5), (z0, z0 + 1))

    # ---------------- janelas (frente e direita) ----------------
    window_x(b, (.5, 1), (1.5, 2), (2.5, 3))
    window_z(b, (15, 15.5), (14, 14.5), (13, 13.5))

    # ---------------- FRENTE: relogio, lampada e cotovelo ----------------
    b.raw("relogio", (3.5, .5, .5), (7, 4, 1),
          {"north": ("img", "relogio", (0, 0, 7, 7)), "south": None, "up": ("tile", "S", None),
           "down": ("tile", "S", "under"), "east": ("tile", "S", "side"), "west": ("tile", "S", "side")})
    b.part("lampada_aro", "B", (8, 10), (1, 3), (.5, 1), style="rivet")
    b.part("cotovelo", "B", (11, 12), (1.5, 2.5), (0, 1), style="pipe")
    b.part("cotovelo", "B", (11, 12), (.5, 1.5), (0, 1), style="pipe")

    for (x0, x1) in ((.5, 2.5), (13.5, 15.5)):                    # colunas de latao abracando o corpo e pes largos
        for (z0, z1) in ((.5, 2.5), (13.5, 15.5)):
            b.part("abraco", "B", (x0, x1), (10.5, 12), (z0, z1))
            b.part("sapata", "F", (x0, x1), (0, 2), (z0, z1))
    # ---------------- ESQUERDA: tubo de latao vertical ----------------
    b.part("tubo", "B", (0, 1), (3.5, 4.5), (10, 11), style="pipe")
    b.part("tubo", "B", (0, 1), (4.5, 9.5), (10, 11), style="pipe")
    b.part("tubo", "B", (0, 1), (9.5, 10.5), (10, 11), style="pipe")
    # ---------------- DIREITA: tubo curto na base ----------------
    b.part("tubo", "B", (15, 16), (.5, 3.5), (11, 12), style="pipe")

    # ---------------- TRAS: tomada de FE em moldura de latao ----------------
    b.part("tomada_moldura", "B", (9, 12.5), (6, 9.5), (15, 15.5), style="rivet")
    b.raw("tomada", (9.5, 6.5, 15.5), (12, 9, 16),
          {"south": ("img", "tomada", (0, 0, 5, 5)), "north": None, "up": ("tile", "B", None),
           "down": ("tile", "B", "under"), "east": ("tile", "B", "side"), "west": ("tile", "B", "side")})

    # ---------------- TOPO: molas de latao ----------------
    for (x0, z0) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        b.part("mola", "B", (x0 - .5, x0 + 2.5), (13, 13.5), (z0 - .5, z0 + 2.5))
        b.part("mola", "B", (x0, x0 + 2), (13.5, 14.5), (z0, z0 + 2), style="coil")
    b.part("guia", "S", (6.5, 9.5), (13, 13.5), (6.5, 9.5), style="rivet")

    # ---------------- placa de impacto (animada) ----------------
    b.group = "plate"
    b.part("placa", "S", (1.5, 14.5), (14.5, 15.5), (1.5, 14.5), style="plain")           # prato com moldura de latao e alvo no meio
    for x in ((.5, 1.5), (14.5, 15.5)):
        b.part("moldura_placa", "B", x, (14.5, 16), (.5, 15.5))
        b.part("moldura_placa", "B", (1.5, 14.5), (14.5, 16), x)
    b.part("alvo", "F", (4, 12), (15.5, 16), (4, 12), style="ring")
    b.part("alvo_luz", "A", (6.5, 9.5), (15.5, 16.5), (6.5, 9.5), style="glow", emissive=True)
    for (x0, z0) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        b.part("parafuso", "B", (x0 + .5, x0 + 1.5), (15.5, 16), (z0 + .5, z0 + 1.5), style="rivet")
    b.part("pino", "S", (7, 9), (13.5, 14.5), (7, 9), style="pipe")
    b.group = None

    # ---------------- estados: sem / com cristal ----------------
    b.group = "@off"
    b.part("lampada", "EMB", (8.5, 9.5), (1.5, 2.5), (0, .5), style="glow")
    b.group = "@crystal"
    crystal(b, True)
    b.part("lampada", "A", (8.5, 9.5), (1.5, 2.5), (0, .5), style="glow", emissive=True)
    b.group = None

    # ---------------- cantoneiras de latao (8 quinas) ----------------
    caps(b, lo=.5, hi=15.5, y_top=13)
    return b


def main():
    familia("energia")
    extra = {"tomada": socket_tex(), "relogio": dial_img()}
    export(NAME, build(), paint_views(), HERE, REF_IMG, render_type="minecraft:cutout", extra=extra,
           extra_props={"has_crystal": ["false", "true"], "active": ["false", "true"]},
           state_models={"has_crystal=true": "crystal"}, ref_crop=(.5, .5, 1, 1))


if __name__ == "__main__":
    main()
