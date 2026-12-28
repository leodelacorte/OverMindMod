"""
Turbina Eolica Vertical (Darrieus) - multibloco VERTICAL 1x3 (1 de largura, 3 de altura), ModTek Era 1.

Referencia: referencias/turbina_eolica_ref.jpeg (copiar o mais fiel possivel), proporcoes medidas na foto:
base ~1/3 da altura, gaiola curta logo acima, rotor do meio ate o topo.
Estetica via tools/era1/era1.py (Model(tall=3): bottom = y 0..16, middle = 16..32, top = 32..48).
  base   : 4 pes, rodape largo, corpo e chanfro em degraus (trapezio); cantoneiras de latao;
           frente: painel rebaixado com 2 relogios, 2 seletores, lampada, caixa da alavanca de freio e barra ambar;
           laterais: janela com bobinas de cobre (brasa laranja quando acesa) e barra de aco;
           direita: lanterna-capacitor; tras: dissipador preto + soquete de latao de saida de FE.
  gaiola : 4 colunas de grafite com cantos de latao e quadro no topo; mancal octogonal escalonado de latao.
  mastro : eixo quadrado de aco ate o cubo do topo.
  topo   : cubo octogonal de latao, farol ambar e anemometro em cruz.
Pecas animadas: rotor (4 pas lisas torcidas 180 graus + bracos de latao em cruz com pontas de aco em 3 alturas,
gira em Y; bloco middle), anemo (bloco top), needle_wind / needle_load e lever (bloco bottom).
Estados: lit=false/true (barra, lampada, bobinas, filamento da lanterna e farol).

Uso: python tools/turbina/gerar_turbina.py
"""
import math
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403
from obj3d import Mesh  # noqa: E402

REF_IMG = os.path.join(ROOT, "referencias", "turbina_eolica_ref.jpeg")
NAME = "wind_turbine"
DIALS = ((4.25, 10.75), (6.75, 10.75))   # relogios (bx, y): vento, carga; o Java usa os mesmos
LEVER = (10.25, 8, .25)                  # pivo da alavanca (bx, y, z); o Java usa o mesmo
ARMS_Y = (21.5, 33, 44)                  # alturas dos bracos do rotor
BLADE_R = 6
SHAFT = (7, 9)

_CU = (192, 100, 48)
RAMP["CU"] = [mix(mul(_CU, .45), (80, 40, 14), .3), mul(_CU, .74), _CU, mix(_CU, (255, 186, 112), .38),
              mix(_CU, (255, 214, 164), .62)]
RAMP["CO"] = [(150, 60, 20), (200, 90, 30), (240, 130, 50), (255, 170, 90), (255, 210, 150)]  # cobre em brasa


def mesh_textures():
    """Imagens das malhas OBJ (entram no atlas do bloco)."""
    def grad(R, w, h, band=True):
        img = Image.new("RGBA", (w, h))
        p = img.load()
        for y in range(h):
            for x in range(w):
                t = y / max(1, h - 1)
                c = R[3] if t < .15 else R[2] if t < .7 else R[1]
                if band and abs(t - .3) < .07:
                    c = R[4]
                p[x, y] = c + (255,)
        return img

    def blade():
        w, h = 12, 64                                 # colunas: borda | face | borda; linhas: ao longo da pa
        img = Image.new("RGBA", (w, h))
        p = img.load()
        for y in range(h):
            for x in range(w):
                if x < 3:
                    c = S[1]
                elif x >= 9:
                    c = S[4] if x == 9 else S[3]
                else:
                    c = S[3] if x == 4 else S[2]
                    if x == 6:
                        c = mix(S[2], F[1], .45)     # nervura de grafite no meio da pa
                p[x, y] = c + (255,)
        return img
    return {"m_latao": grad(B, 16, 16), "m_aco": grad(S, 16, 16), "m_grafite": grad(F, 16, 16, band=False),
            "m_pa": blade()}


def rotor_mesh():
    m = Mesh()
    for y0 in ARMS_Y:
        m.lathe(8, 8, [(0, y0), (1.75, y0), (1.75, y0 + 1.5), (0, y0 + 1.5)], "m_latao", segs=12)
        for ang in (0, 90, 180, 270):                 # bracos de latao (caixas giradas por eixo)
            c, s_ = round(math.cos(math.radians(ang))), round(math.sin(math.radians(ang)))
            a, b = 1.5, BLADE_R - .5
            if c:
                xs = sorted((8 + c * a, 8 + c * b))
                m.box((xs[0], y0 + .5, 7.4), (xs[1], y0 + 1.2, 8.6), "m_latao")
            else:
                zs = sorted((8 + s_ * a, 8 + s_ * b))
                m.box((7.4, y0 + .5, zs[0]), (8.6, y0 + 1.2, zs[1]), "m_latao")
    for y0 in (ARMS_Y[0], ARMS_Y[-1]):               # pontas de aco
        for (cx, cz) in ((8 + BLADE_R, 8), (8 - BLADE_R, 8), (8, 8 + BLADE_R), (8, 8 - BLADE_R)):
            m.box((cx - 1, y0 - .25, cz - 1), (cx + 1, y0 + 1.75, cz + 1), "m_aco")
    y_lo, y_hi, n = ARMS_Y[0] + .5, ARMS_Y[-1] + 1, 48
    for k in range(4):                               # 4 pas helicoidais lisas (meia volta)
        cs, ts, rs = [], [], []
        for i in range(n + 1):
            y = y_lo + (y_hi - y_lo) * i / n
            th = math.radians(k * 90 + 180 * i / n)
            cs.append((8 + BLADE_R * math.cos(th), y, 8 + BLADE_R * math.sin(th)))
            ts.append((-math.sin(th), 0, math.cos(th)))
            rs.append((math.cos(th), 0, math.sin(th)))
        m.ribbon(cs, ts, rs, 3.2, .7, "m_pa")
    return m


def mancal_mesh():
    """Mancal octogonal escalonado de latao com colar de grafite."""
    m = Mesh()
    m.lathe(8, 8, [(0, 15.5), (4.75, 15.5), (4.75, 16.5), (3.75, 16.5), (3.75, 18), (0, 18)], "m_latao", segs=8,
            a0=math.pi / 8)
    m.lathe(8, 8, [(0, 18), (2.25, 18), (2.25, 19.5), (0, 19.5)], "m_grafite", segs=8, a0=math.pi / 8)
    return m


def cubo_mesh():
    """Cubo octogonal de latao do topo (o farol fica no JSON, para acender com o estado lit)."""
    m = Mesh()
    m.lathe(8, 8, [(0, 45.5), (2.75, 45.5), (2.75, 46.25), (2, 46.5), (0, 46.5)], "m_latao", segs=8, a0=math.pi / 8)
    return m


def snap(v):
    return round(v * 2) / 2


# ============================================================================================
# Vistas desenhadas (so a base usa vistas)
# ============================================================================================
def base_view(v, seed, w0=1, w1=15):
    v.bevel(.5, 15.5, 1.5, 3, M)                       # rodape
    v.hline(.5, 15.5, 3, F[4])
    v.hline(.5, 15.5, 1.5, GRAFITE, -1)
    v.bevel(w0, w1, 3, 13, F)                          # corpo
    v.grad(w0, w1, 3, 13, 1.05, .9)
    v.wear(w0, w1, 3, 13, F, seed, 4)
    v.bevel(1.5, 14.5, 13, 14, F)                      # chanfro em degraus
    v.grad(1.5, 14.5, 13, 14, 1.1, .85)
    v.bevel(2, 14, 14, 15, F)
    v.grad(2, 14, 14, 15, 1.1, .85)
    v.bevel(2.5, 13.5, 15, 15.5, M)


def paint_views():
    vs = make_views(1, 3)
    base_view(vs["front"], 11)
    panel(vs["front"], 2, 14, 5, 12.5, 12, R=M)        # painel rebaixado dos instrumentos
    base_view(vs["back"], 21)
    panel(vs["back"], 1.5, 14.5, 3.5, 12.5, 22)
    for k, n in enumerate(("end_l", "end_r")):
        base_view(vs[n], 41 + k * 10)
        vs[n].fill(4, 12, 5, 11, mul(GRAFITE, .6))     # vao da janela das bobinas
    t = vs["top"]
    t.fill(0, 16, 0, 16, DARK)
    t.bevel(.5, 15.5, .5, 15.5, M)
    t.bevel(1.5, 14.5, 1.5, 14.5, F)
    t.bevel(2.5, 13.5, 2.5, 13.5, M, inset=True)
    return vs


def dial_img():
    """Relogio 2.5 x 2.5 unidades (5 x 5 texels, com pixel central): aro de aco, fundo claro, marca vermelha."""
    n = 5
    img = Image.new("RGBA", (n, n), F[1] + (255,))
    p = img.load()
    c = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            r = math.hypot(x - c, y - c)
            if r <= c + .4:
                p[x, y] = ((S[3] if y < c else S[1]) if r > c - .6 else (P[4] if y <= c else P[3])) + (255,)
    p[1, 1] = GRAFITE + (255,)
    p[3, 1] = (200, 50, 30, 255)
    return img


# ============================================================================================
# Geometria
# ============================================================================================
def corner_cap(b, xs, zs, y0, y1, top):
    (x0, x1), (z0, z1) = xs, zs
    fx = (x0, x0 + .5) if x0 < 8 else (x1 - .5, x1)
    fz = (z0, z0 + .5) if z0 < 8 else (z1 - .5, z1)
    if top:
        b.part("cantoneira_topo", "B", (x0, x1), (y1, y1 + .5), (z0, z1), style="rivet")
    b.part("cantoneira_aba", "B", (x0, x1), (y0, y1), fz, style="rivet", skip=("up",) if top else ())
    b.part("cantoneira_aba", "B", fx, (y0, y1), (z0, z1), style="rivet", skip=("up",) if top else ())


def blade_plate(b, theta, y0, y1):
    """Chapa da pa (3 de largura na tangente, 1 de espessura) no angulo theta (graus) do raio BLADE_R, girada em Y
    para acompanhar a curva (giros de 22,5 graus; acima de 45 graus troca o eixo comprido)."""
    t = math.radians(theta)
    cx, cz = snap(8 + BLADE_R * math.cos(t)), snap(8 + BLADE_R * math.sin(t))
    phi = (theta + 90) % 180
    if phi > 90:
        phi -= 180
    if -45 <= phi <= 45:
        frm, to, ang = (cx - 1.5, y0, cz - .5), (cx + 1.5, y1, cz + .5), phi
    else:
        frm, to, ang = (cx - .5, y0, cz - 1.5), (cx + .5, y1, cz + 1.5), phi - 90 if phi > 0 else phi + 90
    ang = round(ang / 22.5) * 22.5
    faces = {f: ("tile", "S", None) for f in FACES}
    faces["down"] = ("tile", "S", "under")
    b.raw("pa", frm, to, faces, rot=("y", -ang, (cx, (y0 + y1) / 2, cz)) if ang else None)


def lit_parts(b, on):
    mat, st, em = ("A", "glow", True) if on else ("F", "under", False)
    for y0 in (7, 8, 9, 10, 11):                                              # barra de saida
        b.part("barra_segmento", mat, (12, 13.5), (y0, y0 + .5), (.5, 1), style=st, emissive=em)
    b.part("lampada", mat, (7.5, 8), (7.5, 8), (.5, 1), style=st, emissive=em)
    for side_x in ((.5, 1), (15, 15.5)):                                      # bobinas das janelas laterais
        for y0 in (5.5, 6.5, 7.5, 8.5, 9.5):
            b.part("bobina", "CO" if on else "CU", side_x, (y0, y0 + .5), (4.5, 11.5),
                   style="glow" if on else "pipe", emissive=em)
    b.part("filamento", mat if on else "P", (16.5, 17), (7, 9), (2.5, 3), style=st if on else None, emissive=em)
    round_slab(b, "farol", mat if on else "B", 8, 8, 1, 46.5, 47.5, side_style=st if on else "pipe", emissive=em)


def build():
    b = Model(1, tall=3)
    # ================= base =================
    for (x0, x1) in ((.5, 3.5), (12.5, 15.5)):
        for (z0, z1) in ((.5, 3.5), (12.5, 15.5)):
            b.part("pe", "F", (x0, x1), (0, 1.5), (z0, z1), skip=("up",))
    b.body("rodape", (.5, 15.5), (1.5, 3), (.5, 15.5), mat="M")
    b.body("corpo", (1, 15), (3, 13), (1, 15), skip=("down",))
    b.body("chanfro", (1.5, 14.5), (13, 14), (1.5, 14.5), skip=("down",))
    b.body("chanfro", (2, 14), (14, 15), (2, 14), skip=("down",))
    b.body("tampa", (2.5, 13.5), (15, 15.5), (2.5, 13.5), mat="M", skip=("down",))

    # frente: relogios, seletores, lampada, caixa da alavanca, barra
    for i, (dx, dy) in enumerate(DIALS):
        b.raw("relogio", (dx - 1.25, dy - 1.25, .5), (dx + 1.25, dy + 1.25, 1),
              {"north": ("img", "relogio", (0, 0, 5, 5)), "south": None, "up": ("tile", "S", None),
               "down": ("tile", "S", "under"), "east": ("tile", "S", "side"), "west": ("tile", "S", "side")})
        b.group = ("needle_wind", "needle_load")[i]
        b.part("ponteiro", "F", (dx - .25, dx + .25), (dy - .25, dy + .75), (0, .5))
        b.group = None
    for x0 in (3.5, 5.5):
        b.part("seletor", "B", (x0, x0 + 1), (7.5, 8.5), (0, 1), style="rivet")
    b.part("caixa_alavanca", "B", (9, 11.5), (6.5, 12), (.5, 1), style="rivet")
    b.part("fenda_alavanca", "F", (10, 10.5), (7, 11.5), (0, .5), style="under")
    b.group = "lever"
    b.part("alavanca", "B", (10, 10.5), (8, 10.5), (-.5, 0), style="pipe")
    b.part("alavanca_punho", "F", (9.5, 11), (10.5, 11.5), (-1, 0), style="rivet")
    b.group = None

    # laterais: janelas das bobinas com moldura de latao e barra de aco
    for frame_x, bar_x in (((.5, 1), (0, .5)), ((15, 15.5), (15.5, 16))):
        for (y0, y1, z0, z1) in ((4.5, 5, 4, 12), (10, 10.5, 4, 12), (5, 10, 4, 4.5), (5, 10, 11.5, 12)):
            b.part("moldura_janela", "B", frame_x, (y0, y1), (z0, z1), style="rivet")
        b.part("barra_janela", "S", bar_x, (5, 10), (5.5, 6), style="pipe")
    # lanterna-capacitor na lateral direita (perto da frente)
    b.part("lanterna_suporte", "CU", (15.5, 17), (10.5, 11), (2.5, 3), style="pipe")
    b.part("lanterna_suporte", "CU", (15.5, 16), (9, 10.5), (2.5, 3), style="pipe")
    b.part("lanterna_tampa", "B", (16, 17.5), (9.5, 10.5), (2, 3.5), style="rivet")
    b.part("lanterna_base", "B", (16, 17.5), (6, 7), (2, 3.5), style="rivet")
    b.part("lanterna_vidro", "S", (16.5, 17), (7, 9.5), (2.5, 3), style="glass", skip=("up", "down"))
    for (px, pz) in ((16, 2), (17, 2), (16, 3), (17, 3)):
        b.part("lanterna_coluna", "B", (px, px + .5), (7, 9.5), (pz, pz + .5), style="pipe")

    # tras: dissipador preto do freio + soquete de saida de FE
    b.part("dissipador_base", "F", (2, 8), (5, 11), (15, 15.5), style="under")
    x = 2.5
    while x < 7.5:
        b.part("dissipador_aleta", "F", (x, x + .5), (5.5, 10.5), (15.5, 16.5))
        x += 1
    b.part("soquete_moldura", "B", (9.5, 13.5), (6, 10), (15, 15.5), style="rivet")
    b.raw("tomada", (10.5, 7, 15.5), (13, 9.5, 16),
          {"south": ("img", "tomada", (0, 0, 5, 5)), "north": None, "up": ("tile", "B", None),
           "down": ("tile", "B", "under"), "east": ("tile", "B", "side"), "west": ("tile", "B", "side")})

    # cantoneiras da base
    for xs in ((.5, 3), (13, 15.5)):
        for zs in ((.5, 3), (13, 15.5)):
            corner_cap(b, xs, zs, 11, 13, top=True)
            corner_cap(b, xs, zs, 1.5, 3.5, top=False)

    # ================= gaiola curta e mancal =================
    for (x0, z0) in ((2, 2), (12.5, 2), (2, 12.5), (12.5, 12.5)):
        b.part("coluna_gaiola", "F", (x0, x0 + 1.5), (15.5, 21), (z0, z0 + 1.5), style="pipe", skip=("down",))
        for y0, y1 in ((15.5, 17), (20, 22)):
            b.part("canto_gaiola", "B", (x0 - .5, x0 + 2), (y0, y1), (z0 - .5, z0 + 2), style="rivet")
    for zs in ((2, 3.5), (12.5, 14)):
        b.part("quadro_gaiola", "F", (3.5, 12.5), (20.5, 21.5), zs, style="pipe")
    for xs in ((2, 3.5), (12.5, 14)):
        b.part("quadro_gaiola", "F", xs, (20.5, 21.5), (3.5, 12.5), style="pipe")
    b.part("eixo", "S", SHAFT, (19.5, 45.5), SHAFT)

    # ================= topo: cubo, farol e anemometro =================
    b.group = "anemo"
    b.part("anemo_braco", "S", (5.5, 10.5), (47.5, 48), (7.5, 8.5))
    b.part("anemo_braco", "S", (7.5, 8.5), (47.5, 48), (5.5, 10.5))
    for (cx, cz) in ((5, 7.5), (10, 7.5), (7.5, 5), (7.5, 10)):
        b.part("anemo_concha", "S", (cx, cx + 1), (47, 48), (cz, cz + 1), style="rivet")
    b.group = None

    b.group = "@off"
    lit_parts(b, False)
    b.group = "@on"
    lit_parts(b, True)
    b.group = None
    return b


def main():
    familia("mecanica")
    extra = {"tomada": socket_tex(), "relogio": dial_img()}
    extra.update(mesh_textures())
    export(NAME, build(), paint_views(), HERE, REF_IMG, render_type="minecraft:cutout", extra=extra,
           meshes={"rotor": (rotor_mesh(), "middle"), "mancal": (mancal_mesh(), "bottom"), "cubo": (cubo_mesh(), "top")},
           extra_props={"lit": ["false", "true"]}, state_models={"lit=true": "on"}, ref_crop=(0, .5, .5, 1))


if __name__ == "__main__":
    main()
