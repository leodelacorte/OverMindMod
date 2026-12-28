"""
Rack de Servidor (datacenter_rack) - bloco 1x1 da Era 3, pelo metodo da Bancada (tools/era1/era1.py):
vistas desenhadas projetadas nas faces do corpo, pecas em 3D por cima, 32 px por bloco, previa ao lado da
referencia (referencias/rack_servidor_ref.jpeg). Paleta da Era 3 no lugar do latao/ambar: titanio grafite (T),
ceramica branca (W), ciano emissivo (Q) e interior escuro (K).

Corpo vazado: a camara (x 2.5..13.5, y 3..14.5) aparece pela porta de vidro translucido; o BlockEntityRenderer
desenha la dentro as pecas instaladas.
  frente  : moldura grafite, porta de vidro com reflexo, 2 dobradicas a esquerda, puxador a direita e a coluna de
            LEDs ciano (2 grupos de 4), cantoneiras brancas nas quinas.
  lateral : painel com cabos verticais dobrando nas pontas, 2 venezianas com brilho ciano, dobradicas na borda.
  tras    : 2 ventoinhas com grade, tomada com raio ciano, portas de rede e os cabos descendo.
  topo    : grade de ventilacao em 2 blocos.
  pes     : 4 sapatas.

Uso: python tools/rack/gerar_rack.py
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403

REF_IMG = os.path.join(ROOT, "referencias", "rack_servidor_ref.jpeg")
NAME = "datacenter_rack"

RAMP["T"] = [(38, 42, 50), (56, 62, 72), (76, 84, 96), (100, 109, 122), (132, 142, 156)]        # titanio grafite
RAMP["W"] = [(150, 158, 167), (194, 200, 207), (224, 228, 232), (238, 241, 243), (250, 251, 252)]  # ceramica
RAMP["Q"] = [(12, 52, 64), (24, 104, 124), (53, 214, 240), (120, 235, 250), (200, 250, 255)]   # ciano
RAMP["K"] = [(14, 16, 20), (20, 23, 28), (26, 30, 36), (34, 39, 46), (44, 50, 58)]             # interior
T, W, Q, KK = RAMP["T"], RAMP["W"], RAMP["Q"], RAMP["K"]
BODY = (1, 15.5)            # altura do corpo (pes embaixo, cantoneiras ate 16)


# ============================================================================================
# Vistas desenhadas
# ============================================================================================
def panel_face(v, a0, a1, b0, b1, seed):
    v.bevel(a0, a1, b0, b1, T)
    v.grad(a0, a1, b0, b1, 1.08, .88)
    v.streaks(a0, a1, b0, b1, T, seed, .03)


def inset(v, a0, a1, b0, b1, seed):
    v.bevel(a0, a1, b0, b1, T, inset=True)
    v.streaks(a0, a1, b0, b1, T, seed, .025)


def slots(v, a0, a1, b0, b1, step=1.0, glow=True):
    """Veneziana: fendas escuras com o brilho ciano de dentro."""
    v.bevel(a0, a1, b0, b1, T, inset=True)
    y = b1 - 1
    while y > b0 + .2:
        v.hline(a0 + .5, a1 - .5, y, KK[0])
        if glow:
            v.hline(a0 + 1, a1 - 1, y, Q[2], 1)
        y -= step


def circle_px(v, ca, cb, r, color, ring=None):
    """Circulo (ou anel) em unidades do modelo, pintado pixel a pixel na vista."""
    cx, cy = v.conv(ca, cb)
    rp = r * K
    for py in range(int(cy - rp) - 1, int(cy + rp) + 2):
        for px in range(int(cx - rp) - 1, int(cx + rp) + 2):
            d = math.hypot(px + .5 - cx, py + .5 - cy)
            if (ring is None and d <= rp) or (ring is not None and rp - ring * K <= d <= rp):
                if 0 <= px < v.w and 0 <= py < v.h:
                    v.put(px, py, color)


def fan(v, ca, cb, r):
    circle_px(v, ca, cb, r, KK[1])
    circle_px(v, ca, cb, r, T[3], ring=.5)
    for k in range(4):                                  # pas
        ang = k * math.pi / 2 + .5
        for s in range(2, int(r * K) - 1):
            cx, cy = v.conv(ca, cb)
            px, py = int(cx + math.cos(ang + s * .09) * s), int(cy + math.sin(ang + s * .09) * s)
            if 0 <= px < v.w and 0 <= py < v.h:
                v.put(px, py, T[2])
    circle_px(v, ca, cb, r * .28, T[3])
    v.hline(ca - r, ca + r, cb, T[1])                   # grade em cruz
    v.vline(ca, cb - r, cb + r, T[1])


def paint_views():
    vs = make_views(1)
    front, back, top, endl, endr = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]
    for v, seed in ((front, 11), (back, 21), (endl, 41), (endr, 51)):
        v.fill(0, 16, 0, 16, DARK)
        panel_face(v, .5, 15.5, BODY[0], BODY[1], seed)

    # frente: aro escuro em volta da porta (a porta e o vidro sao pecas)
    front.bevel(2, 14, 2.5, 15, T, inset=True)

    # laterais: painel rebaixado, cabos e venezianas
    for v, seed, mirror in ((endl, 42, False), (endr, 52, True)):
        inset(v, 2, 14, 2.5, 14, seed)
        ca = (12.5, 13) if mirror else (3, 3.5)                       # cabos do lado da frente
        for a in ca:
            v.vline(a, 4, 12.5, KK[1])
            v.vline(a, 4, 12.5, T[4], 1)
            for bb in (4, 12.5):                                      # cabo dobrando para dentro
                v.hline(min(ca) - 1, a, bb, KK[1])
        for b in (4.5, 12):                                           # presilhas dos cabos
            v.fill(min(ca) - .5, max(ca) + 1, b, b + .5, T[3])
        va = (3, 7.5) if mirror else (8.5, 13)
        slots(v, va[0], va[1], 10, 13)
        slots(v, va[0], va[1], 4, 7)
        for (a, b) in ((2.5, 13.5), (13.5, 13.5), (2.5, 3), (13.5, 3)):
            v.rivet(a, b, T, big=False)

    # tras: 2 ventoinhas a esquerda, tomada e portas a direita
    inset(back, 1.5, 8, 2, 14.5, 22)
    fan(back, 4.75, 11, 2.6)
    fan(back, 4.75, 5.5, 2.6)
    inset(back, 8.5, 14.5, 9.5, 14.5, 23)
    back.fill(11, 14, 10.5, 13, KK[1])                                # tomada
    back.fill(11.5, 13.5, 11, 12.5, KK[0])
    back.fill(12, 12.5, 11.5, 12, T[3])
    back.fill(12.75, 13.25, 11.5, 12, T[3])
    for (a, b) in ((9.5, 13.5), (10, 12.5), (9.5, 11.5)):              # raio ciano
        back.fill(a, a + .5, b, b + .5, Q[3])
    inset(back, 8.5, 14.5, 2, 9, 24)
    for a in (9.5, 12):                                               # portas de rede
        back.fill(a, a + 1.5, 6.5, 8, KK[0])
        back.fill(a + .5, a + 1, 7, 7.5, Q[2])
    for a in (9.5, 12):                                               # tomadas de baixo e cabos
        back.fill(a, a + 1.5, 3, 4.5, KK[1])
        back.vline(a + .75, BODY[0], 3, KK[0])

    # topo: 2 grades de ventilacao
    top.fill(0, 16, 0, 16, DARK)
    panel_face(top, .5, 15.5, .5, 15.5, 31)
    for b0 in (3, 9):
        top.bevel(3, 13, b0, b0 + 4, T, inset=True)
        b = b0 + .5
        while b < b0 + 3.6:
            top.hline(3.5, 12.5, b, KK[0])
            top.hline(3.5, 12.5, b, T[3], 1)
            b += 1
    for v in (front, back, endl, endr):
        v.brighten(1.05)
    return vs


# ============================================================================================
# Geometria
# ============================================================================================
def corner(b, x0, y0, z0):
    """Cantoneira branca em L de 3 x 3 x 3 com rebite (as quinas da prancha)."""
    b.part("cantoneira", "W", (x0, x0 + 3), (y0, y0 + 3), (z0, z0 + 3), style="rivet")


def build():
    b = Model(1)
    # ---------------- pes ----------------
    for x0 in (1, 12):
        for z0 in (1, 12):
            b.part("pe", "T", (x0, x0 + 3), (0, 1), (z0, z0 + 3), skip=("up",))
    # ---------------- corpo vazado (camara x 2.5..13.5, y 3..14.5, aberta na frente) ----------------
    y0, y1 = BODY
    b.body("base", (.5, 15.5), (y0, 3), (.5, 15.5), mat="T", out=("north", "south", "east", "west"))
    b.body("tampo", (.5, 15.5), (14.5, y1), (.5, 15.5), mat="T", out=("north", "south", "east", "west", "up"))
    b.body("parede_esq", (.5, 2.5), (3, 14.5), (.5, 15.5), mat="T", out=("east", "north", "south"))   # x espelhado: externa = east
    b.body("parede_dir", (13.5, 15.5), (3, 14.5), (.5, 15.5), mat="T", out=("west", "north", "south"))
    b.body("fundo", (2.5, 13.5), (3, 14.5), (13.5, 15.5), mat="T", out=("south",))
    # interior escuro com trilhos das baias
    b.part("trilho", "K", (2.5, 3), (3, 14.5), (1.5, 13.5))
    b.part("trilho", "K", (13, 13.5), (3, 14.5), (1.5, 13.5))
    for yy in (5.5, 8.5, 11.5):
        b.part("guia", "K", (3, 13), (yy, yy + .5), (13, 13.5))
    # ---------------- porta de vidro ----------------
    b.part("vidro", "W", (2.5, 13.5), (3, 14.5), (.5, 1), style="glass_t")
    b.part("aro", "T", (2, 2.5), (2.5, 15), (0, 1), style="pipe")
    b.part("aro", "T", (13.5, 14), (2.5, 15), (0, 1), style="pipe")
    b.part("aro", "T", (2.5, 13.5), (2.5, 3), (0, 1))
    b.part("aro", "T", (2.5, 13.5), (14.5, 15), (0, 1))
    for (yy) in (4.5, 11):                                     # dobradicas
        b.part("dobradica", "S", (.5, 2), (yy, yy + 1.5), (0, .5), style="rivet")
    b.part("puxador", "S", (12.5, 13), (6.5, 11), (-.5, 0), style="pipe")
    # coluna de LEDs ciano (emissivos), 2 grupos de 4
    for base in (3.5, 10.5):
        for k in range(4):
            yy = base + k
            b.part("led", "Q", (14.5, 15.5), (yy, yy + .5), (0, .5), style="glow", emissive=True)
    # ---------------- lateral: dobradicas na borda de tras ----------------
    for yy in (4, 11):
        b.part("dobradica_lat", "S", (15.5, 16), (yy, yy + 1.5), (12, 14), style="rivet")
        b.part("dobradica_lat", "S", (0, .5), (yy, yy + 1.5), (12, 14), style="rivet")
    # ---------------- cantoneiras brancas nas 8 quinas ----------------
    for x0 in (0, 13):
        for z0 in (0, 13):
            corner(b, x0, .5, z0)
            corner(b, x0, 13, z0)
    return b


def main():
    familia("dados")
    export(NAME, build(), paint_views(), HERE, REF_IMG, render_type="minecraft:translucent",
           extra_props={"powered": ["false", "true"], "populated": ["false", "true"]}, ref_crop=(.5, .5, 1, 1))


if __name__ == "__main__":
    main()
