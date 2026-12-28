"""
Pecas moveis em malha (para desenhar girando em volta das juntas): caixas com texel certo, cilindros, molas de fita,
rotacao de malha e as imagens dos materiais. Usado por tools/automacao/gerar_automacao.py.

Cada peca movel e modelada na POSE DE REPOUSO, nas coordenadas do bloco; o renderizador so gira em volta do eixo.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era3"))
from era3 import *  # noqa: E402,F401,F403
from obj3d import Mesh  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))                 # o era3 tambem exporta HERE
RAMP["Z"] = [(150, 150, 150), (190, 190, 190), (222, 222, 222), (240, 240, 240), (255, 255, 255)]   # branco: recebe cor no jogo
RAMP["U"] = [(24, 60, 130), (40, 90, 180), (63, 123, 224), (120, 168, 240), (190, 216, 250)]                  # agua
IMGS = {}


def tile(mat, w, h, style=None):
    """Imagem do material no tamanho exato da face (2 texels por pixel)."""
    W, H = max(1, int(round(w * 2))), max(1, int(round(h * 2)))
    key = f"t_{mat}_{W}x{H}_{style}"
    if key not in IMGS:
        IMGS[key] = tile_img(mat, W, H, style)
    return key


def band(mat, glow=False):
    """Imagem para superficies de revolucao: faixa de brilho no meio e quinas escuras no comprimento."""
    key = f"r_{mat}{'_g' if glow else ''}"
    if key not in IMGS:
        R = RAMP[mat]
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            c = R[3] if glow and 3 <= y <= 12 else R[4] if y in (1, 2) else R[1] if y >= 14 else R[2] if y > 5 else R[3]
            for x in range(16):
                im.putpixel((x, y), tuple(mix(c, R[3], .25) if x % 8 == 3 and not glow else c) + (255,))
        IMGS[key] = im
    return key


class PM(Mesh):
    def tbox(self, frm, to, mat, style=None, glow=False, styles=None):
        (x0, y0, z0), (x1, y1, z1) = frm, to
        dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
        st = styles or {}
        for name, w, h, q in (
                ("up", dx, dz, [(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)]),
                ("down", dx, dz, [(x0, y0, z1), (x0, y0, z0), (x1, y0, z0), (x1, y0, z1)]),
                ("front", dx, dy, [(x1, y1, z0), (x1, y0, z0), (x0, y0, z0), (x0, y1, z0)]),
                ("back", dx, dy, [(x0, y1, z1), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1)]),
                ("x0", dz, dy, [(x0, y1, z0), (x0, y0, z0), (x0, y0, z1), (x0, y1, z1)]),
                ("x1", dz, dy, [(x1, y1, z1), (x1, y0, z1), (x1, y0, z0), (x1, y1, z0)])):
            self.add(q, [(0, 0), (0, 1), (1, 1), (1, 0)], tile(mat, w, h, st.get(name, style)), glow)
        return self

    def cyl(self, p0, p1, r, mat, segs=12, glow=False):
        self.cylinder(p0, p1, r, band(mat, glow), segs=segs, glow=glow)
        return self

    def turn(self, profile, mat, cx=8, cz=8, segs=20, glow=False):
        """Torneado em volta do eixo Y."""
        self.lathe(cx, cz, profile, band(mat, glow), segs=segs, glow=glow)
        return self

    def turnz(self, profile, mat, cx=8, cy=8, segs=20, glow=False):
        self.lathe_z(cx, cy, profile, band(mat, glow), segs=segs, glow=glow)
        return self

    def hose(self, pts, r, mat, segs=8):
        for a, b in zip(pts, pts[1:]):
            self.cyl(a, b, r, mat, segs)
        return self

    def merged(self, *others):
        m = PM()
        for o in (self,) + others:
            m.faces += list(o.faces)
        return m

    def rotated(self, axis, deg, pivot):
        a = math.radians(deg)
        c, s = math.cos(a), math.sin(a)
        R = {"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]], "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis]
        R, p = np.array(R), np.array(pivot, float)
        m = PM()
        m.faces = [([tuple(R @ (np.array(q) - p) + p) for q in pts], st, im, g) for pts, st, im, g in self.faces]
        return m

    def shifted(self, dx=0.0, dy=0.0, dz=0.0):
        m = PM()
        m.faces = self.moved(dx, dy, dz).faces
        return m

    def scaled_y(self, k, y0):
        m = PM()
        m.faces = [([(x, y0 + (y - y0) * k, z) for x, y, z in pts], st, im, g) for pts, st, im, g in self.faces]
        return m


def finish(name, model, views, meshes, states, item=True):
    """Exporta e troca o blockstate gerado pelo que o bloco usa de verdade (states: variante -> {x, y})."""
    here = os.path.join(HERE, name)
    os.makedirs(here, exist_ok=True)
    export(name, model, views, here, None, render_type="minecraft:cutout", extra=dict(IMGS), meshes=meshes)
    bs = os.path.join(ASSETS, "blockstates", name + ".json")
    if states is None:
        os.remove(bs)
    else:
        with open(bs, "w", encoding="utf-8", newline="\n") as fh:
            json.dump({"variants": {k: {"model": "modtek:block/" + name, **v} for k, v in states.items()}}, fh, indent=1)
    if not item:
        for f in os.listdir(os.path.join(ASSETS, "models", "item")):
            if f.startswith(name):
                os.remove(os.path.join(ASSETS, "models", "item", f))
    IMGS.clear()


ONE = {"": {}}
H4 = {"facing=north": {}, "facing=south": {"y": 180}, "facing=east": {"y": 90}, "facing=west": {"y": 270}}
H6 = {**H4, "facing=up": {"x": 270}, "facing=down": {"x": 90}}
