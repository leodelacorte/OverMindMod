"""
Camara de Corte a Arco (bloco 1x1, ModTek Era 1, Forge 1.20.1).

Referencia: referencias/camara_corte_arco_ref.jpeg. Estetica da Era 1 via tools/era1/era1.py.

Portico em U invertido (2 colunas + viga) sobre uma base com mesa grelhada vazada; chapa sendo cortada no
centro; abas defletoras grafite nas laterais; grade de exaustao no fundo da mesa.
Pecas animadas (modelos parciais desenhados pelo ArcCutterRenderer):
  - arc_cutter_head : cabeca de corte (corre nos trilhos de latao em X e avanca/recua em Z)
  - arc_cutter_tip  : bocal do eletrodo em ambar (anda junto, brilho total quando ligada)

Uso: python tools/corte/gerar_corte.py
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403

REF_IMG = os.path.join(ROOT, "referencias", "camara_corte_arco_ref.jpeg")
NAME = "arc_cutter"


# ============================================================================================
# Vistas desenhadas
# ============================================================================================
def upright(v, a0, a1, seed):
    """Coluna do portico (de y 7.5 a 14)."""
    v.bevel(a0, a1, 7.5, 14, F)
    v.grad(a0, a1, 7.5, 14, 1.05, .9)
    v.wear(a0, a1, 7.5, 14, F, seed, 2)
    v.rivet((a0 + a1) / 2, 12.5, F, big=False)
    v.rivet((a0 + a1) / 2, 9, F, big=False)


def beam(v, a0, a1, seed):
    """Viga do portico (y 14 a 16)."""
    v.bevel(a0, a1, 14, 16, F)
    v.hline(a0, a1, 16, S[3])
    v.hline(a0, a1, 14, GRAFITE, -1)
    v.wear(a0, a1, 14, 16, F, seed, 5)
    for x in (a0 + 1, a1 - 1):
        v.rivet(x, 15, F, big=False)


def rim(v, a0, a1):
    """Borda da mesa (y 6.5 a 7.5) sobre a base."""
    v.bevel(a0, a1, 6.5, 7.5, F)
    v.hline(a0, a1, 7.5, F[4])


def paint_views():
    vs = make_views(1)
    front, back, top, endl, endr = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]

    # ---------------- FRENTE ----------------
    v = front
    base_band(v, 1, 15)
    panel(v, 1.5, 8, 1.5, 6, 11)
    panel(v, 8, 14.5, 1.5, 6, 12)
    rim(v, 1, 15)
    for i, (a0, a1) in enumerate(((1, 3), (13, 15))):
        upright(v, a0, a1, 300 + i)
    beam(v, 1, 15, 13)

    # ---------------- FUNDO ----------------
    v = back
    base_band(v, 1, 15)
    panel(v, 1.5, 14.5, 1.5, 6, 21, rivets=False)
    rim(v, 1, 15)
    vent(v, 3, 13, 7.5, 10.5)                    # grade de exaustao (parede do fundo da mesa)
    for i, (a0, a1) in enumerate(((1, 3), (13, 15))):
        upright(v, a0, a1, 310 + i)
    beam(v, 1, 15, 23)

    # ---------------- TOPO ----------------
    v = top
    v.fill(0, 16, 0, 16, DARK)
    v.bevel(1, 15, 1.5, 14.5, F)                 # borda da mesa
    v.fill(2.5, 13.5, 2.5, 13.5, mul(GRAFITE, .7))  # poco sob a grelha
    v.bevel(1, 15, 10, 14.5, F)                  # viga do portico
    v.hline(1, 15, 14.5, S[3])
    vent(v, 9, 13.5, 11, 13.5, vertical=True)
    for (x, y) in ((2, 11), (14, 11), (2, 13.5), (14, 13.5)):
        v.rivet(x, y, F, big=False)

    # ---------------- LATERAIS ----------------
    for v, seed in ((endl, 41), (endr, 51)):
        base_band(v, 1.5, 14.5)
        panel(v, 2, 8.5, 1.5, 6, seed)
        vent(v, 9, 13.5, 2, 5.5)
        rim(v, 1.5, 14.5)
        # aba defletora (z 3..10): degrau baixo na frente, alto atras
        v.bevel(3, 6, 7.5, 9, F)
        v.bevel(6, 10, 7.5, 10.5, F)
        v.hline(3, 10, 7.5, GRAFITE, -1)
        upright(v, 10, 14.5, seed + 300)
        beam(v, 10, 14.5, seed + 1)
    endl.brighten(1.12)
    endr.brighten(1.12)
    return vs


# ============================================================================================
# Geometria
# ============================================================================================
def corner_cap(b, xs, zs, y0, y1, top):
    """Cantoneira de latao em L num canto: (xs, zs) = intervalos de 3 unidades; aba de 0.5 na quina externa."""
    (x0, x1), (z0, z1) = xs, zs
    fx = (x0, x0 + .5) if x0 < 8 else (x1 - .5, x1)
    fz = (z0, z0 + .5) if z0 < 8 else (z1 - .5, z1)
    if top:
        b.part("cantoneira_topo", "B", (x0, x1), (y1, y1 + .5), (z0, z1), style="rivet")
    b.part("cantoneira_aba", "B", (x0, x1), (y0, y1), fz, style="rivet", skip=("up",) if top else ())
    b.part("cantoneira_aba", "B", fx, (y0, y1), (z0, z1), style="rivet", skip=("up",) if top else ())


def build():
    b = Model(1)
    # ---------------- base ----------------
    for (x0, x1) in ((1, 4.5), (11.5, 15)):
        for (z0, z1) in ((1.5, 4.5), (11.5, 14.5)):
            b.part("pe", "F", (x0, x1), (0, 1), (z0, z1), skip=("up",))
    b.body("base", (1, 15), (1, 6.5), (1.5, 14.5), mat="M", out=("north", "south", "east", "west"),
           tiles={"up": ("F", "under")})
    b.body("borda", (1, 15), (6.5, 7.5), (1.5, 2.5), out=("north", "east", "west"), tiles={"up": ("F", None), "south": ("F", "side")})
    b.body("borda", (1, 15), (6.5, 7.5), (13.5, 14.5), out=("south", "east", "west"), tiles={"up": ("F", None)})
    b.body("borda", (1, 2.5), (6.5, 7.5), (2.5, 13.5), out=("east",), tiles={"up": ("F", None)})
    b.body("borda", (13.5, 15), (6.5, 7.5), (2.5, 13.5), out=("west",), tiles={"up": ("F", None)})
    # mesa grelhada vazada: ripas de aco no sentido frente-fundo + 2 travessas mais baixas
    for i in range(10):
        x0 = 3 + i
        b.part("grelha", "S", (x0, x0 + .5), (6.5, 7.5), (2.5, 13.5), skip=("down",))
    for z0 in (5, 10.5):
        b.part("grelha_travessa", "S", (2.5, 13.5), (6.5, 7), (z0, z0 + .5), skip=("down",))
    # abas defletoras grafite nas laterais da mesa
    for (x0, x1) in ((1, 2), (14, 15)):
        b.body("aba", (x0, x1), (7.5, 9), (3, 6), out=("east",) if x0 == 1 else ("west",))
        b.body("aba", (x0, x1), (7.5, 10.5), (6, 10), out=("east",) if x0 == 1 else ("west",))
    # parede de exaustao no fundo da mesa (grade dos dois lados)
    b.body("exaustao", (3, 13), (7.5, 10.5), (13.5, 14.5), mat="M", out=("south",), tiles={"north": ("F", "fins")})

    # ---------------- portico ----------------
    for (x0, x1, side) in ((1, 3, "east"), (13, 15, "west")):
        b.body("coluna", (x0, x1), (7.5, 14), (10, 14.5), out=("north", "south", side), skip=("up",))
    b.body("viga", (1, 15), (14, 16), (10, 14.5), out=("north", "south", "east", "west", "up"))
    b.part("trilho", "B", (3, 13), (13, 14), (9, 10), style="pipe")
    b.part("fuso", "S", (3, 13), (11.5, 12.5), (9, 10), style="thread")
    b.part("trilho", "B", (3, 13), (10, 11), (9, 10), style="pipe")
    for (x0, x1) in ((3, 3.5), (12.5, 13)):
        b.part("mancal", "B", (x0, x1), (9.5, 14.5), (8.5, 10), style="rivet")

    # ---------------- chamine, quinas de cobre e filete de luz ----------------
    b.part("chamine_base", "B", (2.5, 6.5), (16, 16.5), (10.5, 14))
    b.part("chamine", "S", (3, 6), (16.5, 19), (11, 13.5), style="segments")
    b.part("chamine_boca", "B", (2.5, 6.5), (19, 20), (10.5, 14))
    for (x0, x1) in ((.5, 2.5), (13.5, 15.5)):
        b.part("quina", "B", (x0, x1), (13.5, 16.5), (9.5, 11.5), style="rivet")
    b.part("filete", "A", (2, 9), (6.5, 7), (1, 1.5), style="glow", emissive=True)

    # ---------------- frente: painel de controle e puxador ----------------
    b.raw("painel", (9.5, 2, .5), (15, 6, 1.5),
          {"north": ("img", "painel", (0, 0, 11, 8)), "south": None, "up": ("tile", "F", None),
           "down": ("tile", "F", "under"), "east": ("tile", "F", "side"), "west": ("tile", "F", "side")})
    b.part("botao", "B", (12.5, 13.5), (4, 5), (0, .5), style="rivet")
    b.part("botao", "B", (12.5, 13.5), (2.5, 3.5), (0, .5), style="rivet")
    b.part("valvula", "A", (14, 14.5), (3, 5.5), (0, .5), emissive=True, style="glow")
    b.part("puxador", "B", (5, 8), (1.5, 2), (1, 1.5), style="pipe")

    # ---------------- fundo: motor e tomada ----------------
    b.part("motor", "S", (3, 7), (1.5, 5), (14.5, 16), style="fins", styles={"south": "rivet", "up": "fins"})
    b.part("motor_tampa", "F", (2.5, 3), (2, 4.5), (14.5, 16))
    b.part("motor_eixo", "B", (7, 8.5), (3, 3.5), (15, 15.5), style="pipe")
    b.raw("tomada", (10.5, 2, 14.5), (13, 4.5, 15),
          {"south": ("img", "tomada", (0, 0, 5, 5)), "north": None, "up": ("tile", "B", None),
           "down": ("tile", "B", "under"), "east": ("tile", "B", "side"), "west": ("tile", "B", "side")})

    # ---------------- cantoneiras de latao ----------------
    for xs in ((.5, 3), (13, 15.5)):
        for zs in ((1, 3.5), (12, 14.5)):
            corner_cap(b, xs, zs, 1, 3, top=False)            # pes da base
        corner_cap(b, xs, (1, 3.5), 5.5, 7.5, top=False)        # quinas da frente da mesa
        for zs in ((9.5, 12), (12.5, 15)):
            corner_cap(b, xs, zs, 14, 16, top=True)            # topo do portico

    # ---------------- PECAS ANIMADAS ----------------
    b.group = "head"
    b.part("cabeca", "S", (6.5, 9.5), (9.5, 14.5), (8, 11), styles={"north": "rivet", "up": "rivet"})
    b.part("cabeca_dobradica", "F", (7.5, 8.5), (12, 13.5), (7.5, 8))
    b.part("suporte_bocal", "S", (7.5, 8.5), (9, 9.5), (9, 10))
    b.part("bocal", "B", (7.5, 8.5), (8.5, 9), (9, 10), style="pipe")
    b.group = "tip"
    b.part("eletrodo", "A", (7.5, 8.5), (8, 8.5), (9, 10), emissive=True, style="glow")
    b.group = None
    return b


def chapa():
    """Chapa sobre a grelha: branca, recebe a cor do metal no jogo e anda em Z com o corte."""
    sys.path.insert(0, os.path.join(HERE, "..", "automacao"))
    import pecas3d as p3
    m = lambda c: p3.PM().tbox((4.5, 7.5, 3.5), (11.5, 8, 11), c, None, styles={"up": "scratched"})
    return {"chapa": (m("Z"), None, False), "chapa_icone": (m("S"), None)}, p3.IMGS


def main():
    familia("calor")
    meshes, imgs = chapa()
    export(NAME, build(), paint_views(), HERE, REF_IMG,
           extra={"painel": control_panel_tex(), "tomada": socket_tex(), **imgs}, meshes=meshes, extra_props={"running": ["false", "true"]})


if __name__ == "__main__":
    main()
