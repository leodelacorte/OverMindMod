"""
Celula Termoeletrica (Peltier) - bloco 1x1 (ModTek Era 1, Forge 1.20.1).

Referencia: referencias/celula_peltier_1x1_ref.jpeg (copiar o mais fiel possivel). Estetica via tools/era1/era1.py.
Faces (frente para o norte, como o jogador ve ao colocar):
  frente   : ENTRADA QUENTE - escotilha de latao com 4 abas parafusadas nas diagonais; nucleo recuado com 4 barras
             verticais e 1 horizontal; 5 tubos de cobre empilhados de cada lado, passando por tras do anel.
  tras     : RADIADOR FRIO - aletas verticais altas de aco, ventoinha central com grade concentrica e 2 tubos de
             cobre verticais nas bordas, com cotovelos entrando no chassi.
  topo     : 2 capacitores de vidro (translucido) e latao com filamento, ponte aletada de latao no centro, fitas de
             cobre trancado ligando a ponte a cinta larga da esquerda e ao cotovelo de aco da direita, grade de
             ventilacao perto da frente.
  esquerda : PAINEL - 2 relogios, 3 seletores, barra ambar segmentada (borda da frente), grade e soquete de FE.
  direita  : limpa, so tubulacao curta.
Estados: lit=false/true. Pecas animadas: fan (ventoinha de tras, gira em Z), needle_hot / needle_cold (giram em X).
O modelo usa render_type translucent por causa do vidro dos capacitores.

Uso: python tools/peltier/gerar_peltier.py
"""
import math
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403
from era1 import _half_widths  # noqa: E402
from obj3d import Mesh  # noqa: E402

REF_IMG = os.path.join(ROOT, "referencias", "celula_peltier_1x1_ref.jpeg")
NAME = "peltier_generator"

BODY_Y = (1.5, 14)
MOUTH = (8, 8)                           # centro da escotilha (bx, y)
FAN = (8, 8)                             # centro da ventoinha de tras (bx, y); o Java usa o mesmo
DIALS = ((11.25, 11.25), (7.25, 11.25))  # relogios do painel esquerdo (z, y): quente, frio; o Java usa os mesmos

# cobre alaranjado (sem puxar para o rosa: o brilho mistura com laranja claro, nao com branco)
_CU = (222, 118, 58)
RAMP["CU"] = [mix(mul(_CU, .45), (80, 40, 14), .3), mul(_CU, .74), _CU, mix(_CU, (255, 186, 112), .38),
              mix(_CU, (255, 214, 164), .62)]
# brasa apagada (nucleo sem gerar): vermelho escuro, nunca preto
RAMP["EMB"] = [(40, 16, 12), (62, 24, 16), (86, 34, 20), (112, 46, 26), (140, 60, 32)]


# ============================================================================================
# Vistas desenhadas
# ============================================================================================
def frame_face(v, a0, a1, seed, b0=BODY_Y[0], b1=BODY_Y[1]):
    v.bevel(a0, a1, b0, b1, F)
    v.grad(a0, a1, b0, b1, 1.05, .9)
    v.wear(a0, a1, b0, b1, F, seed, 3)


def paint_views():
    vs = make_views(1)
    front, back, top, endl, endr = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]

    frame_face(front, 1, 15, 11)
    panel(front, 2, 14, 2.5, 13, 12, R=F)                    # chapa rebaixada com rebites (atras do anel)

    frame_face(back, 1, 15, 21)
    panel(back, 2, 14, 2.5, 13, 22)
    back.fill(4, 12, 4, 12, mul(GRAFITE, .7))           # poco da ventoinha

    v = top
    v.fill(0, 16, 0, 16, DARK)
    frame_face(v, 1, 15, 31, 1, 15)
    panel(v, 1.5, 14.5, 1.5, 14.5, 32, R=F)
    vent(v, 5, 11, 2.5, 4.5)                            # grade de ventilacao perto da frente

    frame_face(endl, 1, 15, 41)
    panel(endl, 1.5, 14.5, 2, 13.5, 42)                 # painel de instrumentos
    vent(endl, 8.5, 13.5, 2.5, 5.5)
    frame_face(endr, 1, 15, 51)
    panel(endr, 1.5, 14.5, 2, 13.5, 52)
    vent(endr, 9, 13, 3, 6)
    endl.brighten(1.1)
    endr.brighten(1.1)
    return vs


def dial_img():
    """Relogio analogico 3.5 x 3.5 unidades (7 x 7 texels): aro de aco, fundo claro, escala e marca vermelha."""
    n = 7
    img = Image.new("RGBA", (n, n), F[1] + (255,))
    p = img.load()
    c = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            r = math.hypot(x - c, y - c)
            if r <= c + .3:
                p[x, y] = ((S[3] if y < c else S[1]) if r > c - .7 else (P[4] if y < c + 1 else P[3])) + (255,)
    for k, (x, y) in enumerate(((1, 4), (2, 2), (3, 1), (5, 2))):
        p[x, y] = (GRAFITE if k < 3 else (200, 50, 30)) + (255,)
    return img


# ============================================================================================
# Geometria
# ============================================================================================
def disc_z(b, name, mat, z, cx, cy, R, Ri=0.0, style=None, emissive=False):
    """Disco (ou anel) no plano X-Y, de z[0] a z[1]."""
    outer = _half_widths(R)
    inner = {round(a, 3): w for a, _, w in _half_widths(Ri)} if Ri > 0 else {}
    for y0, y1, wo in outer:
        wi = inner.get(round(y0, 3), 0.0)
        for (ya, yb) in ((y0, y1), (-y1, -y0)):
            spans = [(-wo, -wi), (wi, wo)] if wi > 0 else [(-wo, wo)]
            for (xa, xb) in spans:
                b.part(name, mat, (cx + xa, cx + xb), (cy + ya, cy + yb), z, style=style, emissive=emissive)


def corner_cap(b, xs, zs, y0, y1, top):
    (x0, x1), (z0, z1) = xs, zs
    fx = (x0, x0 + .5) if x0 < 8 else (x1 - .5, x1)
    fz = (z0, z0 + .5) if z0 < 8 else (z1 - .5, z1)
    if top:
        b.part("cantoneira_topo", "B", (x0, x1), (y1, y1 + .5), (z0, z1), style="rivet")
    b.part("cantoneira_aba", "B", (x0, x1), (y0, y1), fz, style="rivet", skip=("up",) if top else ())
    b.part("cantoneira_aba", "B", fx, (y0, y1), (z0, z1), style="rivet", skip=("up",) if top else ())


def mesh_textures():
    def grad(R, w=16, h=16, band=True):
        img = Image.new("RGBA", (w, h))
        p = img.load()
        for y in range(h):
            for x in range(w):
                t = y / max(1, h - 1)
                c = R[3] if t < .2 else R[2] if t < .7 else R[1]
                if band and abs(t - .35) < .07:
                    c = R[4]
                p[x, y] = c + (255,)
        return img

    def glass():
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        p = img.load()
        tint = mix(S[4], WH, .35)
        for y in range(16):
            for x in range(16):
                a = 190 if x in (2, 3) else 120 if x in (9,) else 60
                p[x, y] = tint + (a,)
        return img

    def flat(c):
        return Image.new("RGBA", (4, 4), tuple(c) + (255,))
    return {"m_latao": grad(B), "m_cobre": grad(RAMP["CU"]), "m_aco": grad(S), "m_vidro": glass(),
            "m_brasa": flat(RAMP["EMB"][2]), "m_brasa_on": flat(A[3])}


def curves_mesh():
    """Pecas curvas fixas: escotilha, serpentinas, aros da ventoinha e capacitores."""
    m = Mesh()
    cx, cy = MOUTH
    # escotilha de latao: furo de r=3, face da frente com chanfro, aro externo r=4.75
    m.lathe_z(cx, cy, [(3, 1.6), (3, .4), (3.4, 0), (4.4, 0), (4.75, .4), (4.75, 1.6)], "m_latao", segs=32)
    # 5 tubos de cobre de cada lado, passando por tras do anel
    for y in (5, 8, 11):                                       # tres tubos grossos: le melhor que cinco finos
        m.cylinder((1.5, y, 1), (4.5, y, 1), 1, "m_cobre", segs=8)
        m.cylinder((11.5, y, 1), (14.5, y, 1), 1, "m_cobre", segs=8)
    # aros concentricos da grade da ventoinha (atras)
    fx, fy = FAN
    for (ri, ro) in ((3.6, 4.1), (2.1, 2.5), (1.1, 1.5)):
        m.lathe_z(fx, fy, [(ri, 16), (ri, 15.5), (ro, 15.5), (ro, 16)], "m_aco", segs=32)
    # capacitores: base, tampa e pino de latao
    for x in (6, 10):
        m.lathe(x, 11, [(0, 14), (2, 14), (2, 15), (1.5, 15)], "m_latao", segs=20)
        m.lathe(x, 11, [(1.5, 18.5), (2, 18.5), (2, 19.5), (1, 19.5), (1, 20.5), (0, 20.5)], "m_latao", segs=20)
    return m


def glass_mesh():
    m = Mesh()
    for x in (6, 10):
        m.lathe(x, 11, [(1.5, 15), (1.5, 18.5)], "m_vidro", segs=20)
    return m


def core_mesh(on):
    m = Mesh()
    m.lathe_z(MOUTH[0], MOUTH[1], [(0, 1.6), (3, 1.6)], "m_brasa_on" if on else "m_brasa", segs=24, glow=on)
    return m


def lit_parts(b, on):
    """Nucleo da escotilha, filamentos dos capacitores e barra segmentada: acesos (ambar) ou apagados (brasa)."""
    em = on
    for cx in (6, 10):
        b.part("filamento", "A" if on else "EMB", (cx - .5, cx + .5), (15.5, 18), (10.5, 11.5),
               style="glow", emissive=em)
    for k in range(5):
        y0 = 6 + k * 1.5
        b.part("barra_segmento", "A" if on else "EMB", (.5, 1), (y0, y0 + 1), (3, 4), style="glow", emissive=em)


def build():
    b = Model(1)
    # ---------------- pes e corpo ----------------
    for (x0, x1) in ((1, 4), (12, 15)):
        for (z0, z1) in ((1, 4), (12, 15)):
            b.part("pe", "F", (x0, x1), (0, 1.5), (z0, z1), skip=("up",))
    b.body("corpo", (1, 15), BODY_Y, (2, 15), out=("south", "east", "west", "up"))
    # chapa da frente vazada no centro (o nucleo aparece pela escotilha)
    for (bx, y) in (((1, 15), (1.5, 5)), ((1, 15), (11, 14)), ((1, 5), (5, 11)), ((11, 15), (5, 11))):
        b.body("chapa_frente", bx, y, (1, 2), out=("north", "east", "west", "up"), skip=("south",))

    # ---------------- FRENTE: escotilha quente ----------------
    for (x0, y0) in ((3, 3), (11.5, 3), (3, 11.5), (11.5, 11.5)):       # 4 abas parafusadas nas diagonais
        b.part("aba", "B", (x0, x0 + 1.5), (y0, y0 + 1.5), (0, .5), style="rivet")
    for x0 in (5.5, 7, 8.5, 10):
        b.part("barra", "F", (x0, x0 + .5), (5, 11), (.5, 1), style="pipe")
    b.part("barra", "F", (5, 11), (9, 9.5), (.5, 1), style="pipe")

    # ---------------- TRAS: radiador frio ----------------
    x = 2.5
    while x < 13.5:
        if 4 <= x < 12:
            for ys in ((2.5, 4), (12, 13.5)):
                b.part("aleta", "S", (x, x + .5), ys, (15, 16))
        else:
            b.part("aleta", "S", (x, x + .5), (2.5, 13.5), (15, 16))
        x += 1
    for (bx, by) in (((4.5, 11.5), (7.5, 8.5)), ((7.5, 8.5), (4.5, 11.5))):
        b.part("grade_raio", "S", bx, by, (15.5, 16))
    b.group = "fan"
    for ang in (45, -45):
        b.part("helice", "S", (4.5, 11.5), (7.5, 8.5), (15, 15.5), rot=("z", ang, (8, 8, 15.25)))
    b.part("cubo", "B", (7.5, 8.5), (7.5, 8.5), (15, 15.5), style="rivet")
    b.group = None
    for bx in ((1, 2), (14, 15)):                                         # tubos de retorno nas bordas
        b.part("tubo_retorno", "CU", bx, (4, 12), (16, 17), style="pipe")
        for ys in ((3, 4), (12, 13)):
            b.part("tubo_cotovelo", "CU", bx, ys, (15, 17), style="pipe")

    # ---------------- TOPO ----------------
    b.part("ponte", "B", (6, 10), (14, 15), (5, 8.5), style="rivet")       # ponte aletada de latao
    for z0 in (5.5, 6.5, 7.5):
        b.part("ponte_aleta", "B", (6.5, 9.5), (15, 15.5), (z0, z0 + .5), style="pipe")
    b.part("cinta_cobre", "CU", (2, 4), (14, 14.5), (2, 14), style="pipe")      # cinta larga frente-fundo
    for zs in ((2.5, 3.5), (12.5, 13.5)):
        b.part("grampo", "S", (1.5, 4.5), (14, 15), zs, style="rivet")
    b.part("fita_cobre", "CU", (4, 6), (14, 14.5), (6, 7.5), style="thread")      # ponte -> cinta
    b.part("fita_cobre", "CU", (10, 12.5), (14, 14.5), (6, 7.5), style="thread")  # ponte -> cotovelo
    b.part("fita_cobre", "CU", (12, 13), (14, 14.5), (7.5, 11), style="thread")
    b.part("cotovelo", "S", (12, 14), (14, 16), (11, 13), style="pipe")           # cotovelo de aco
    b.part("cotovelo", "S", (12.5, 13.5), (15, 16), (9.5, 11), style="pipe")

    # ---------------- ESQUERDA: painel de instrumentos e saida de FE ----------------
    for i, (dz, dy) in enumerate(DIALS):
        b.raw("relogio", (.5, dy - 1.75, dz - 1.75), (1, dy + 1.75, dz + 1.75),
              {"east": ("img", "relogio", (0, 0, 7, 7)), "west": None, "up": ("tile", "S", None),
               "down": ("tile", "S", "under"), "north": ("tile", "S", "side"), "south": ("tile", "S", "side")})
        b.group = ("needle_hot", "needle_cold")[i]
        b.part("ponteiro", "F", (0, .5), (dy - .25, dy + 1.25), (dz - .25, dz + .25))
        b.group = None
    for (z0, y, big) in ((10.5, (7, 8.5), True), (7.5, (7, 8.5), True), (5.5, (7.5, 8.5), False)):
        b.part("seletor", "B", (0, 1), y, (z0, z0 + (1.5 if big else 1)), style="rivet")
    b.part("soquete_moldura", "B", (.5, 1), (2.5, 5.5), (3, 6.5), style="rivet")
    b.raw("tomada", (0, 3, 3.5), (.5, 5.5, 6),
          {"east": ("img", "tomada", (0, 0, 5, 5)), "west": None, "up": ("tile", "B", None),
           "down": ("tile", "B", "under"), "north": ("tile", "B", "side"), "south": ("tile", "B", "side")})

    # ---------------- DIREITA: tubulacao curta ----------------
    b.part("tubo_lateral", "CU", (15, 16), (4, 12), (12, 13), style="pipe")
    for ys in ((4, 5), (11, 12)):
        b.part("tubo_lateral", "CU", (15, 16), ys, (10.5, 12), style="pipe")

    # ---------------- estados de luz ----------------
    b.group = "@off"
    lit_parts(b, False)
    b.group = "@on"
    lit_parts(b, True)
    b.group = None

    # ---------------- cantoneiras de latao (8 quinas) ----------------
    for xs in ((.5, 3), (13, 15.5)):
        for zs in ((.5, 3), (13, 15.5)):
            corner_cap(b, xs, zs, 12, 14, top=True)
            corner_cap(b, xs, zs, 1.5, 3.5, top=False)
    return b


def main():
    familia("calor")
    extra = {"tomada": socket_tex(), "relogio": dial_img()}
    extra.update(mesh_textures())
    export(NAME, build(), paint_views(), HERE, REF_IMG, render_type="minecraft:cutout", extra=extra,
           meshes={"curvas": (curves_mesh(), None), "vidro": (glass_mesh(), None, True, "minecraft:translucent"),
                   "nucleo_off": (core_mesh(False), None), "nucleo_on": (core_mesh(True), None, False)},
           extra_props={"lit": ["false", "true"]}, state_models={"lit=true": "on"}, ref_crop=(0, 0, .5, .5))


if __name__ == "__main__":
    main()
