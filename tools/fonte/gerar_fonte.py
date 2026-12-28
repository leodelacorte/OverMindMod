"""
Fonte Criativa (bloco 1x1 de TESTE, ModTek Era 1, Forge 1.20.1).

Energia infinita para testar as maquinas enquanto as fontes de verdade (eixos, Celula Peltier...) nao existem.
Caixa de grafite com cantoneiras de latao, janela ambar emissiva (nucleo de energia) em cada lado e bornes de
latao no topo.

Uso: python tools/fonte/gerar_fonte.py
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403

NAME = "creative_source"


def side_view(v, seed):
    v.bevel(1, 15, 1, 15, F)
    panel(v, 3, 13, 3, 13, seed)
    v.bevel(1, 15, 13.5, 15, F)
    v.hline(1, 15, 15, S[3])
    v.bevel(1, 15, 1, 2.5, F)
    v.hline(1, 15, 1, GRAFITE, -1)
    v.wear(1, 15, 1, 15, F, seed, 4)


def paint_views():
    vs = make_views(1)
    for k, (name, v) in enumerate(vs.items()):
        if name == "top":
            v.fill(0, 16, 0, 16, DARK)
            v.bevel(1, 15, 1, 15, F)
            panel(v, 2.5, 13.5, 2.5, 13.5, 70)
        else:
            side_view(v, 60 + k)
    return vs


def build():
    b = Model(1)
    b.body("corpo", (1, 15), (1, 15), (1, 15), mat="F")
    for (x0, x1) in ((1.5, 4), (12, 14.5)):
        for (z0, z1) in ((1.5, 4), (12, 14.5)):
            b.part("pe", "F", (x0, x1), (0, 1), (z0, z1), skip=("up",))
    # janelas do nucleo (ambar emissivo) com moldura de latao, uma em cada lado
    b.part("janela", "A", (5, 11), (5, 11), (.5, 1), style="glow", emissive=True, skip=("south",))
    b.part("janela", "A", (5, 11), (5, 11), (15, 15.5), style="glow", emissive=True, skip=("north",))
    b.part("janela", "A", (.5, 1), (5, 11), (5, 11), style="glow", emissive=True, skip=("west",))
    b.part("janela", "A", (15, 15.5), (5, 11), (5, 11), style="glow", emissive=True, skip=("east",))
    for (bx, z) in (((4.5, 11.5), (0, .5)), ((4.5, 11.5), (15.5, 16))):
        b.part("moldura", "B", bx, (4.5, 5), z, style="rivet")
        b.part("moldura", "B", bx, (11, 11.5), z, style="rivet")
    for (bx, z) in (((0, .5), (4.5, 11.5)), ((15.5, 16), (4.5, 11.5))):
        b.part("moldura", "B", bx, (4.5, 5), z, style="rivet")
        b.part("moldura", "B", bx, (11, 11.5), z, style="rivet")
    # bornes de latao no topo
    for (x0, z0) in ((4, 4), (10, 10)):
        b.part("borne", "B", (x0, x0 + 2), (15, 16), (z0, z0 + 2), style="pipe")
        b.part("borne_topo", "A", (x0 + .5, x0 + 1.5), (16, 16.5), (z0 + .5, z0 + 1.5), style="glow", emissive=True)
    caps(b, lo=.5, hi=15.5, y_top=15)
    return b


def main():
    export(NAME, build(), paint_views(), HERE)


if __name__ == "__main__":
    main()
