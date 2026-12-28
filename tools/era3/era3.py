"""
Base dos blocos da Era 3 pelo metodo da Bancada (tools/era1/era1.py): a mesma pipeline (vistas desenhadas,
pecas 3D, 32 px por bloco, previa ao lado da referencia) com a paleta da Era 3 no lugar do latao/ambar:
titanio grafite (T), ceramica branca (W), ciano emissivo (Q), preto/interior (K), verde de status (V).

Lembrete da convencao do era1: bx 0..16 da esquerda para a direita de quem olha a FRENTE e o x e espelhado ao
exportar; nas faces de corpo (out=...) o lado esquerdo (bx baixo) e "east" e o direito (bx alto) e "west".
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403

RAMP["T"] = [(30, 36, 48), (50, 60, 78), (76, 90, 112), (116, 132, 156), (168, 184, 204)]
RAMP["W"] = [(126, 138, 160), (188, 198, 210), (232, 236, 240), (246, 248, 250), (255, 255, 255)]
RAMP["Q"] = [(12, 52, 64), (24, 104, 124), (53, 214, 240), (120, 235, 250), (200, 250, 255)]
RAMP["K"] = [(14, 16, 20), (20, 23, 28), (26, 30, 36), (34, 39, 46), (44, 50, 58)]
RAMP["V"] = [(20, 70, 30), (40, 120, 50), (90, 214, 110), (150, 236, 160), (210, 250, 215)]
RAMP["R"] = [(70, 20, 16), (120, 34, 26), (220, 70, 60), (240, 130, 120), (250, 200, 196)]
T3, W3, Q3, K3, V3, R3 = (RAMP[k] for k in "TWQKVR")
REFS = os.path.join(ROOT, "referencias")


def ref(name):
    return os.path.join(REFS, name)


def panel_face(v, a0, a1, b0, b1, seed, R=None):
    R = R or T3
    v.bevel(a0, a1, b0, b1, R)
    v.grad(a0, a1, b0, b1, 1.08, .88)
    v.streaks(a0, a1, b0, b1, R, seed, .03)


def inset(v, a0, a1, b0, b1, seed, R=None):
    R = R or T3
    v.bevel(a0, a1, b0, b1, R, inset=True)
    v.streaks(a0, a1, b0, b1, R, seed, .025)


def slots(v, a0, a1, b0, b1, step=1.0, glow=True, vertical=False):
    v.bevel(a0, a1, b0, b1, T3, inset=True)
    if vertical:
        a = a0 + .75
        while a < a1 - .4:
            v.vline(a, b0 + .5, b1 - .5, K3[0])
            if glow:
                v.vline(a, b0 + 1, b1 - 1, Q3[2], 1)
            a += step
    else:
        y = b1 - 1
        while y > b0 + .2:
            v.hline(a0 + .5, a1 - .5, y, K3[0])
            if glow:
                v.hline(a0 + 1, a1 - 1, y, Q3[2], 1)
            y -= step


def mesh(v, a0, a1, b0, b1, c=None):
    """Malha (xadrez de 1 texel)."""
    x0, y0 = v.conv(a0, b1)
    x1, y1 = v.conv(a1, b0)
    for py in range(int(min(y0, y1)), int(max(y0, y1))):
        for px in range(int(min(x0, x1)), int(max(x0, x1))):
            if (px + py) % 2 == 0 and 0 <= px < v.w and 0 <= py < v.h:
                v.put(px, py, c or K3[1])


def circle_px(v, ca, cb, r, color, ring=None):
    cx, cy = v.conv(ca, cb)
    rp = r * K
    for py in range(int(cy - rp) - 1, int(cy + rp) + 2):
        for px in range(int(cx - rp) - 1, int(cx + rp) + 2):
            d = math.hypot(px + .5 - cx, py + .5 - cy)
            if (ring is None and d <= rp) or (ring is not None and rp - ring * K <= d <= rp):
                if 0 <= px < v.w and 0 <= py < v.h:
                    v.put(px, py, color)


def fan(v, ca, cb, r, ring=None):
    circle_px(v, ca, cb, r, K3[1])
    circle_px(v, ca, cb, r, ring or T3[3], ring=.5)
    cx, cy = v.conv(ca, cb)
    for k in range(5):
        ang = k * 2 * math.pi / 5 + .5
        for s in range(2, int(r * K) - 1):
            px, py = int(cx + math.cos(ang + s * .12) * s), int(cy + math.sin(ang + s * .12) * s)
            if 0 <= px < v.w and 0 <= py < v.h:
                v.put(px, py, T3[2])
    circle_px(v, ca, cb, r * .28, T3[3])


def caps_white(b, lo=0, hi=13, y_lo=0, y_hi=13, size=3):
    """Cantoneiras brancas nas 8 quinas (as da prancha)."""
    for x0 in (lo, hi):
        for z0 in (lo, hi):
            for y0 in (y_lo, y_hi):
                b.part("cantoneira", "W", (x0, x0 + size), (y0, y0 + size), (z0, z0 + size), style="rivet")


def base_views(body=(0, 16), seed=1, R=None):
    vs = make_views(1)
    for i, (k, v) in enumerate(vs.items()):
        v.fill(0, 16, 0, 16, DARK)
        if k == "top":
            panel_face(v, .5, 15.5, .5, 15.5, seed + i, R)
        else:
            panel_face(v, .5, 15.5, body[0], body[1], seed + i, R)
    return vs


def img_face(key, w, h):
    return ("img", key, (0, 0, int(w * K), int(h * K)))


def raw_box(b, name, frm, to, mat, style=None, faces=None, emissive=False):
    f = {k: ("tile", mat, style) for k in FACES}
    f["down"] = ("tile", mat, "under")
    f.update(faces or {})
    b.raw(name, frm, to, f, emissive=emissive)


def run(name, model, views, ref_img, sub, render_type="minecraft:cutout", extra=None, extra_props=None,
        state_models=None, ref_crop=(.5, .5, 1, 1)):
    """export() numa pasta propria (as previas ficam em tools/era3/<sub>/)."""
    here = os.path.join(HERE, sub)
    os.makedirs(here, exist_ok=True)
    return export(name, model, views, here, ref_img, render_type=render_type, extra=extra or {},
                  extra_props=extra_props, state_models=state_models, ref_crop=ref_crop)
