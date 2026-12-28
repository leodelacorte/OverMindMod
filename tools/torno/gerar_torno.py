"""
Torno CNC de Precisao (bloco 1x1, ModTek Era 1, Forge 1.20.1).

Referencia: referencias/torno_cnc_ref.jpeg. Estetica da Era 1 (docs/ESTILO_VISUAL.md) via tools/era1/era1.py.

Pecas animadas viram MODELOS PARCIAIS (renderizados pelo CncLatheRenderer):
  - cnc_lathe_spindle : mandris + barra (giram em torno do eixo X que passa por y=10, z=8)
  - cnc_lathe_carriage: carro-ferramenta (desliza no eixo X)
  - cnc_lathe_tip     : ponta da ferramenta em ambar (desliza junto, desenhada com brilho total)
O modelo principal usa render_type cutout por causa do vidro.

Uso: python tools/torno/gerar_torno.py
"""
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403

REF_IMG = os.path.join(ROOT, "referencias", "torno_cnc_ref.jpeg")
NAME = "cnc_lathe"
AXIS_Y, AXIS_Z = 10, 8   # eixo do fuso (o renderer em Java usa os mesmos valores)


# ============================================================================================
# Vistas desenhadas
# ============================================================================================
def paint_views():
    vs = make_views(1)
    front, back, top, endl, endr = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]

    def post(v, a0, a1, seed):
        v.bevel(a0, a1, 1, 15, F)
        v.grad(a0, a1, 1, 15, 1.05, .9)
        v.wear(a0, a1, 1, 15, F, seed, 2)
        for yy in (12.5, 4):
            v.rivet((a0 + a1) / 2, yy, F, big=False)

    def top_band(v, a0, a1, seed):
        v.bevel(a0, a1, 14, 15.5, F)
        v.hline(a0, a1, 15.5, S[3])
        v.hline(a0, a1, 14, GRAFITE, -1)
        v.wear(a0, a1, 14, 15.5, F, seed, 5)

    def base_band(v, a0, a1):
        v.bevel(a0, a1, 1, 6.5, M)
        v.hline(a0, a1, 6.5, F[4])           # quina do tampo da base
        v.hline(a0, a1, 1, GRAFITE, -1)

    def panel(v, a0, a1, b0, b1, seed, R=M, rivets=True):
        v.bevel(a0, a1, b0, b1, R, inset=True)
        v.streaks(a0, a1, b0, b1, R, seed, .04)
        v.grad(a0, a1, b0, b1, 1.04, .92)
        if rivets:
            for (x, y) in ((a0 + .5, b1 - .5), (a1 - .5, b1 - .5), (a0 + .5, b0 + .5), (a1 - .5, b0 + .5)):
                v.rivet(x, y, R, big=False)

    def vent(v, a0, a1, b0, b1, vertical=False):
        """Grade: fendas escuras de 1 texel com labio claro, espacadas de 1 unidade (2 texels)."""
        v.bevel(a0, a1, b0, b1, F, inset=True)
        if vertical:
            x = a0 + 1
            while x < a1 - .5:
                v.vline(x, b0 + .5, b1 - .5, GRAFITE)
                v.vline(x, b0 + .5, b1 - .5, F[4], 1)
                x += 1
        else:
            y = b1 - 1
            while y > b0:
                v.hline(a0 + .5, a1 - .5, y, GRAFITE)
                v.hline(a0 + .5, a1 - .5, y, F[4], 1)
                y -= 1

    # ---------------- FRENTE ----------------
    v = front
    base_band(v, 1, 15)
    panel(v, 1.5, 8, 1.5, 6, 11)
    panel(v, 8, 14.5, 1.5, 6, 12)
    v.bevel(2, 14, 13.5, 14, F)                # viga acima da abertura
    top_band(v, .5, 15.5, 13)
    for i, (a0, a1) in enumerate(((.5, 2), (14, 15.5))):
        post(v, a0, a1, 200 + i)

    # ---------------- FUNDO ----------------
    v = back
    base_band(v, 1, 15)
    v.fill(1, 15, 6.5, 14, M[1])
    panel(v, 1.5, 8, 6.5, 13.5, 21)
    panel(v, 8, 14.5, 6.5, 13.5, 22)
    vent(v, 9.5, 13, 8, 12)                 # grade traseira (lado direito de quem olha o fundo)
    panel(v, 1.5, 14.5, 1.5, 6, 23, rivets=False)
    top_band(v, .5, 15.5, 24)
    for i, (a0, a1) in enumerate(((.5, 2), (14, 15.5))):
        post(v, a0, a1, 210 + i)

    # ---------------- TOPO ----------------
    v = top
    v.bevel(.5, 15.5, .5, 15.5, F)
    v.bevel(1.5, 14.5, 1.5, 14.5, F, inset=True)
    vent(v, 9, 13.5, 11, 13.5, vertical=True)                 # grade de cima (fundo/direita)
    for (x, y) in ((2, 2), (14, 2), (2, 14), (14, 14), (8, 2), (8, 14)):
        v.rivet(x, y, M, big=False)

    # ---------------- LATERAL ESQUERDA (volante + ventilacao) ----------------
    v = endl
    base_band(v, 1.5, 14.5)
    v.fill(1.5, 14.5, 6.5, 14, M[1])
    panel(v, 2, 14, 7, 13.5, 41)
    vent(v, 4, 8, 2, 5.5)
    panel(v, 8.5, 13.5, 2, 6, 42, rivets=True)
    top_band(v, .5, 15.5, 43)
    for i, (a0, a1) in enumerate(((.5, 2), (14, 15.5))):
        post(v, a0, a1, 220 + i)

    # ---------------- LATERAL DIREITA ----------------
    v = endr
    base_band(v, 1.5, 14.5)
    v.fill(1.5, 14.5, 6.5, 14, M[1])
    panel(v, 2, 8, 7, 13.5, 51)
    panel(v, 8, 14, 7, 13.5, 52)
    vent(v, 9.5, 13, 8.5, 12.5)
    vent(v, 9, 13, 2, 5.5)
    top_band(v, .5, 15.5, 53)
    for i, (a0, a1) in enumerate(((.5, 2), (14, 15.5))):
        post(v, a0, a1, 230 + i)

    vs["end_l"].brighten(1.12)
    vs["end_r"].brighten(1.12)
    return vs


# ============================================================================================
# Geometria
# ============================================================================================
def build():
    b = Model(1)
    # ---------------- corpo ----------------
    for (x0, x1) in ((1, 4.5), (11.5, 15)):
        for (z0, z1) in ((1.5, 4.5), (11.5, 14.5)):
            b.part("pe", "F", (x0, x1), (0, 1), (z0, z1), skip=("up",))
    b.body("base", (1, 15), (1, 6.5), (1.5, 14.5), mat="M", out=("north", "south", "east", "west"),
           tiles={"up": ("F", "interior")})
    for (x0, x1) in ((.5, 2), (14, 15.5)):
        for (z0, z1, zo) in ((.5, 2, "north"), (14, 15.5, "south")):
            out = {zo, "east" if x0 == .5 else "west"}
            b.body("coluna", (x0, x1), (1, 15), (z0, z1), out=out, skip=("up", "down"))
    b.body("parede_fundo", (1, 15), (6.5, 14), (12, 14.5), mat="M", out=("south",),
           tiles={"north": ("F", "interior")}, skip=("down", "up"))
    b.body("parede_esq", (1, 2.5), (6.5, 14), (1.5, 12), mat="M", out=("east",),
           tiles={"west": ("F", "interior")}, skip=("down", "up"))
    b.body("parede_dir", (13.5, 15), (6.5, 14), (1.5, 12), mat="M", out=("west",),
           tiles={"east": ("F", "interior")}, skip=("down", "up"))
    b.body("viga", (2, 14), (13.5, 14), (1.5, 2.5), out=("north",))
    b.body("tampo", (.5, 15.5), (14, 15.5), (.5, 15.5), out=("north", "south", "east", "west", "up"),
           tiles={"down": ("F", "interior")})

    # ---------------- capo, sinaleiro e filete de luz ----------------
    b.part("capo", "M", (2.5, 9), (15.5, 16.5), (2.5, 13.5))
    for z in (4, 11):
        b.part("capo_cinta", "B", (2, 9.5), (15.5, 17), (z, z + 1))
    b.part("sinal_base", "F", (11, 14), (15.5, 16.5), (3, 6))
    b.part("sinal_luz", "A", (11.5, 13.5), (16.5, 18.5), (3.5, 5.5), style="glow", emissive=True)
    b.part("sinal_tampa", "B", (11, 14), (18.5, 19), (3, 6))
    b.part("filete", "A", (2, 7.5), (13.5, 14), (1, 1.5), style="glow", emissive=True)

    # ---------------- interior fixo ----------------
    b.part("barramento", "S", (2.5, 13.5), (6.5, 7.5), (5, 6))
    b.part("barramento", "S", (2.5, 13.5), (6.5, 7.5), (10, 11))
    b.part("cabecote", "M", (2.5, 4.5), (7, 13), (4.5, 11.5), styles={"west": "rivet"})
    b.part("contraponto", "M", (11.5, 13.5), (7.5, 12.5), (5.5, 10.5), styles={"east": "rivet"})
    b.part("luminaria", "F", (3, 9), (13, 13.5), (10, 12), skip=("up",))
    b.part("luz", "A", (3.5, 8.5), (12.5, 13), (10.5, 11.5), emissive=True, style="glow")
    # trilhos de latao da cupula e cupula deslizante de vidro (metade direita)
    b.part("trilho", "B", (2.5, 13.5), (13, 13.5), (1.5, 2), style="pipe")
    b.part("trilho", "B", (2.5, 13.5), (6.5, 7), (1.5, 2), style="pipe")
    b.part("cupula_aro", "B", (8, 8.5), (6.5, 14), (1, 1.5))
    b.part("cupula_aro", "B", (13, 13.5), (6.5, 14), (1, 1.5))
    b.part("cupula_aro", "B", (8.5, 13), (13.5, 14), (1, 1.5))
    b.part("cupula_aro", "B", (8.5, 13), (6.5, 7), (1, 1.5))
    b.part("cupula_vidro", "S", (8.5, 13), (7, 13.5), (1, 1.5), style="glass",
           styles={"up": "glass", "down": "glass"})

    # ---------------- painel de controle (frente, direita embaixo) ----------------
    b.raw("painel", (9.5, 2.5, .5), (15, 6.5, 1.5),
          {"north": ("img", "painel", (0, 0, 11, 8)), "south": None, "up": ("tile", "F", None),
           "down": ("tile", "F", "under"), "east": ("tile", "F", "side"), "west": ("tile", "F", "side")})
    b.part("botao", "B", (12.5, 13.5), (4.5, 5.5), (0, .5), style="rivet")
    b.part("botao", "B", (12.5, 13.5), (3, 4), (0, .5), style="rivet")
    b.part("valvula", "A", (14, 14.5), (3.5, 6), (0, .5), emissive=True, style="glow")
    b.part("puxador", "B", (5, 8), (1.5, 2), (1, 1.5), style="pipe")

    # ---------------- lateral esquerda: volante do fuso ----------------
    octagon(b, "volante", "S", (0, 1), 10, 8, 2, style="pipe", styles={"east": "ring"})
    b.part("porca", "S", (-.5, 0), (9, 11), (7, 9), style="rivet")

    # ---------------- fundo: motor e tomada ----------------
    b.part("motor", "S", (3, 7), (1.5, 5), (14.5, 16), style="fins", styles={"south": "rivet", "up": "fins"})
    b.part("motor_tampa", "F", (2.5, 3), (2, 4.5), (14.5, 16))
    b.part("motor_eixo", "B", (7, 8.5), (3, 3.5), (15, 15.5), style="pipe")
    b.raw("tomada", (10.5, 2, 14.5), (13, 4.5, 15),
          {"south": ("img", "tomada", (0, 0, 5, 5)), "north": None, "up": ("tile", "B", None),
           "down": ("tile", "B", "under"), "east": ("tile", "B", "side"), "west": ("tile", "B", "side")})
    caps(b)

    # ---------------- PECAS ANIMADAS ----------------
    b.group = "spindle"
    octagon(b, "mandril", "S", (4.5, 6), AXIS_Y, AXIS_Z, 2.5, styles={"west": "rivet"})
    octagon(b, "mandril", "S", (10, 11.5), AXIS_Y, AXIS_Z, 2.5, styles={"east": "rivet"})
    for x0, x1 in ((6, 6.5), (9.5, 10)):
        b.part("castanha", "F", (x0, x1), (11, 12.5), (7.5, 8.5))
        b.part("castanha", "F", (x0, x1), (7.5, 9), (7.5, 8.5))
        b.part("castanha", "F", (x0, x1), (9.5, 10.5), (5.5, 7))
        b.part("castanha", "F", (x0, x1), (9.5, 10.5), (9, 10.5))
    b.group = "carriage"
    b.part("carro", "F", (6.5, 9.5), (7.5, 8), (4, 7), styles={"up": "rivet"})
    b.part("carro_transversal", "S", (7, 9), (8, 8.5), (4.5, 6.5))
    b.part("porta_ferramenta", "M", (7.5, 8.5), (8.5, 9.5), (5, 6.5))
    b.part("ferramenta", "S", (7.5, 8.5), (9, 9.5), (6, 7))
    b.group = "tip"
    b.part("ponta", "A", (7.5, 8.5), (9, 9.5), (7, 7.5), emissive=True, style="glow")
    b.group = None
    return b


def peca_em_usinagem():
    """Barra bruta e peca pronta entre as castanhas (bx 6 a 10). Brancas: recebem a cor do metal no jogo, que estica
    uma e encolhe a outra conforme o progresso."""
    sys.path.insert(0, os.path.join(HERE, "..", "automacao"))
    import pecas3d as p3
    y, z = AXIS_Y, AXIS_Z
    barra = p3.PM().cyl((6, y, z), (10, y, z), 1.35, "Z", 12)
    pronta = p3.PM()
    for x0, x1, r in ((6, 6.8, 1.2), (6.8, 7.5, .7), (7.5, 8.5, 1.05), (8.5, 9.1, .55), (9.1, 10, 1.2)):
        pronta.cyl((x0, y, z), (x1, y, z), r, "Z", 12)
    icone = p3.PM().cyl((6, y, z), (10, y, z), 1.2, "B", 12)
    return {"barra": (barra, None, False), "peca": (pronta, None, False), "barra_icone": (icone, None)}, p3.IMGS


def main():
    familia("mecanica")
    meshes, imgs = peca_em_usinagem()
    export(NAME, build(), paint_views(), HERE, REF_IMG, render_type="minecraft:cutout",
           extra={"painel": control_panel_tex(), "tomada": socket_tex(), **imgs}, meshes=meshes, extra_props={"running": ["false", "true"]})


if __name__ == "__main__":
    main()
