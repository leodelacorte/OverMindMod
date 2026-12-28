"""
Modulo comum da estetica da ERA 1 do ModTek (padrao = Bancada de Engenharia, ver docs/ESTILO_VISUAL.md).

Tudo que um gerador de bloco da Era 1 precisa: paleta/rampas, vistas desenhadas (View), azulejos de material,
sprites que viram voxels, montagem do atlas com margem, exportacao JSON (Forge 1.20.1) e previa por software.
Cada bloco tem seu proprio script (ex.: tools/bancada/gerar_bancada.py) que so descreve geometria e desenhos.

Coordenadas do modelo (bx, y, z): bx 0..16*blocos da esquerda para a direita de quem olha de FRENTE,
z 0 = frente, 16 = fundo. Bloco 0 (LEFT) usa x local = 16 - bx; bloco 1 (RIGHT) usa x local = 32 - bx.
"""
import json
import math
import os
import random
import zlib

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
K = 2      # texels por unidade de modelo (32 px por bloco)
PAD = 2    # margem repetida em volta de cada regiao do atlas

# ============================================================================================
# Paleta + rampas (0 sombra funda, 1 sombra, 2 base, 3 luz, 4 brilho)
# ============================================================================================
def hexrgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def mix(c, d, t):
    return tuple(round(a + (b - a) * t) for a, b in zip(c, d))


def mul(c, k):
    return tuple(max(0, min(255, round(a * k))) for a in c)


WH = (255, 255, 255)
FRIO = (58, 78, 108)     # puxa as sombras do aco para o azul
QUENTE = (96, 52, 18)    # puxa as sombras do latao para o quente
GRAFITE = hexrgb("#2B2E33")
CORPO = hexrgb("#4A5059")
ACO = hexrgb("#8D96A0")
LATAO = hexrgb("#C89B54")
AMBAR = hexrgb("#FF9F1C")
PAINEL = mix(CORPO, ACO, .42)

RAMP = {
    "F": [GRAFITE, mix(GRAFITE, CORPO, .55), CORPO, mix(CORPO, WH, .16), mix(CORPO, WH, .34)],
    "M": [mix(GRAFITE, PAINEL, .45), mix(CORPO, PAINEL, .55), PAINEL, mix(PAINEL, WH, .15), mix(PAINEL, WH, .32)],
    "S": [mix(mul(ACO, .56), FRIO, .25), mix(mul(ACO, .8), FRIO, .14), ACO, mix(ACO, WH, .22), mix(ACO, WH, .46)],
    "B": [mix(mul(LATAO, .5), QUENTE, .25), mix(mul(LATAO, .76), QUENTE, .1), LATAO, mix(LATAO, WH, .25), mix(LATAO, WH, .52)],
    "A": [mul(AMBAR, .62), mul(AMBAR, .84), AMBAR, mix(AMBAR, WH, .34), mix(AMBAR, WH, .7)],
    "P": [mix(LATAO, WH, .42), mix(LATAO, WH, .56), mix(LATAO, WH, .7), mix(LATAO, WH, .8), mix(LATAO, WH, .9)],
}
COBRE = mix(mul(LATAO, .78), mul(AMBAR, .55), .5)  # cobre das bobinas: latao + ambar escurecidos (contrasta com o brilho)
RAMP["C"] = [mix(mul(COBRE, .5), QUENTE, .3), mul(COBRE, .74), COBRE, mix(COBRE, WH, .22), mix(COBRE, WH, .45)]
# Etapa 1 do acabamento (2026-12-27): aco claro e frio, latao dourado; contraste de valor como na cena da Bancada Neural.
RAMP["S"] = [(66, 76, 96), (104, 116, 138), (150, 160, 178), (190, 200, 214), (226, 234, 242)]
RAMP["B"] = [(110, 62, 30), (170, 108, 44), (226, 162, 62), (246, 198, 100), (255, 232, 166)]
F, M, S, B, A, P = (RAMP[k] for k in "FMSBAP")
C = RAMP["C"]
DARK = mul(GRAFITE, .78)
INK = mix(mix(mul(ACO, .5), FRIO, .3), P[2], .3)   # tinta da planta (traco fino e claro)


# ============================================================================================
# Familias de cor (nivel novo da beleza): cada tipo de maquina tem a sua cor principal. Sombra puxa para o frio e luz
# para o quente (nunca so cinza). familia("calor") troca as rampas NO LUGAR (F, M, T... continuam os mesmos objetos).
# ============================================================================================
def rampa(*hexs):
    return [hexrgb(h) for h in hexs]


FAMILIAS = {
    #  F estrutura / M painel / S aco / B metal de destaque / T e W corpo e detalhe da Era 3 / P(adrao) do painel
    "mecanica": dict(F=rampa("#20242E", "#343A48", "#4C5466", "#6E788E", "#9CA8BC"), M=rampa("#4A2A22", "#7C4A2E", "#A96C3E", "#C88C52", "#E6B67C"),
                     padrao="madeira"),
    "calor": dict(F=rampa("#22222C", "#383844", "#525262", "#767788", "#A6A8B6"), M=rampa("#55202A", "#86342F", "#B44C3A", "#CF6A4C", "#EE9A74"),
                  B=rampa("#6A2C28", "#A44E2E", "#DC7C40", "#F2A462", "#FFD49C"), padrao="tijolo"),
    "energia": dict(F=rampa("#1C2A36", "#2A4250", "#3C5E6A", "#5E8890", "#94BCBC"), M=rampa("#1C4A4A", "#2A6E66", "#3C9682", "#5CB89A", "#98E0BC"),
                    padrao="chapa"),
    "quimica": dict(T=rampa("#6C7290", "#A4A8B8", "#DAD6CC", "#F0EBDC", "#FFFBEE"), W=rampa("#6A2C28", "#A44E2E", "#DC7C40", "#F2A462", "#FFD49C"),
                    padrao="azulejo"),
    "medica": dict(T=rampa("#12343E", "#1E5660", "#2F8488", "#54B4AE", "#9CE4D4"), W=rampa("#7C8498", "#B8BECA", "#E6E4DE", "#F6F2EA", "#FFFDF8"), padrao="chapa"),
    "dados": dict(T=rampa("#141B3A", "#22356A", "#345498", "#5480C8", "#8CB8F0"), padrao="chapa"),
    "avancada": dict(T=rampa("#1E1840", "#352A6E", "#5244A0", "#7868CC", "#B0A4F0"), W=rampa("#7A4E22", "#BC8434", "#ECB84A", "#FADA80", "#FFF4C4"),
                     padrao="chapa"),
}
_NEUTRA = {}
PADRAO = [None]


def familia(nome=None):
    """Troca a paleta para a familia (None = neutra). Chamar antes de pintar as vistas do bloco."""
    for k, v in RAMP.items():
        _NEUTRA.setdefault(k, list(v))
    f = FAMILIAS.get(nome, {})
    for k, v in _NEUTRA.items():
        RAMP[k][:] = f.get(k, v)
    PADRAO[0] = f.get("padrao")


def desenho(px, py, seed=0):
    """Padrao do painel em texels: degrau de tom (-1 junta, 0 base, +1 luz). Desenhado, nunca ruido solto."""
    p = PADRAO[0]
    if p == "madeira":                                   # tabuas deitadas de 5 texels, com emendas e veio
        t, d = divmod(py, 5)
        if d == 4 or (px + t * 13 + seed * 3) % 23 == 0:
            return -1
        return 1 if d == 0 or (d == 2 and (px * 3 + t * 7) % 11 < 3) else 0
    if p == "tijolo":                                    # fiadas de 4 texels, tijolo de 8
        t, d = divmod(py, 4)
        x = (px + (t % 2) * 4) % 8
        if d == 3 or x == 7:
            return -1
        return 1 if d == 0 and x < 5 else 0
    if p == "azulejo":                                   # pecas de 8 x 8 com quina clara
        if px % 8 == 7 or py % 8 == 7:
            return -1
        return 1 if py % 8 == 0 or (px % 8 == 0 and py % 8 < 4) else 0
    if p == "chapa":                                     # chapas grandes com junta a cada 12
        return -1 if py % 12 == 11 else 1 if py % 12 == 0 else 0
    return 0


# ============================================================================================
# Vistas desenhadas (imagens "humanas": como uma pessoa ve aquela face da bancada)
#


class View:
    """conv(a, b) leva um ponto em unidades de modelo para pixel continuo da imagem."""

    def __init__(self, name, w_units, h_units, conv):
        self.name, self.conv = name, conv
        self.w, self.h = w_units * K, h_units * K
        self.img = Image.new("RGBA", (self.w, self.h), DARK + (255,))
        self.p = self.img.load()

    def prect(self, a0, a1, b0, b1):
        pts = [self.conv(a, b) for a in (a0, a1) for b in (b0, b1)]
        xs, ys = [q[0] for q in pts], [q[1] for q in pts]
        return int(round(min(xs))), int(round(max(xs))) - 1, int(round(min(ys))), int(round(max(ys))) - 1

    def get(self, px, py):
        return self.p[px, py][:3]

    def put(self, px, py, c):
        if 0 <= px < self.w and 0 <= py < self.h:
            self.p[px, py] = tuple(c) + (255,)

    def fill(self, a0, a1, b0, b1, c):
        x0, x1, y0, y1 = self.prect(a0, a1, b0, b1)
        for py in range(y0, y1 + 1):
            for px in range(x0, x1 + 1):
                self.put(px, py, c)

    def bevel(self, a0, a1, b0, b1, R, inset=False, base=2):
        """Chapa com chanfro. Luz so de cima (igual de todos os lados da bancada); laterais neutras."""
        x0, x1, y0, y1 = self.prect(a0, a1, b0, b1)
        side = mix(R[2], R[3], .55)                 # borda clara em toda peca, como na cena
        for py in range(y0, y1 + 1):
            for px in range(x0, x1 + 1):
                self.put(px, py, R[base])
        top, bot = (R[0], R[3]) if inset else (mix(R[3], R[4], .5), mix(R[1], R[0], .5))
        for py in range(y0, y1 + 1):
            self.put(x0, py, R[1] if inset else side)
            self.put(x1, py, side if inset else side)
        for px in range(x0, x1 + 1):
            self.put(px, y0, top)
            self.put(px, y1, bot)
        if not inset:
            self.put(x0, y0, R[4])
            self.put(x1, y0, R[4])
            self.put(x0, y1, R[0])
            self.put(x1, y1, R[0])

    def grad(self, a0, a1, b0, b1, top=1.06, bottom=.9):
        x0, x1, y0, y1 = self.prect(a0, a1, b0, b1)
        n = max(1, y1 - y0)
        for py in range(y0, y1 + 1):
            f = top + (bottom - top) * (py - y0) / n
            for px in range(x0, x1 + 1):
                self.put(px, py, mul(self.get(px, py), f))

    def shade_rows(self, a0, a1, b0, b1, f):
        x0, x1, y0, y1 = self.prect(a0, a1, b0, b1)
        for py in range(y0, y1 + 1):
            for px in range(x0, x1 + 1):
                self.put(px, py, mul(self.get(px, py), f))

    def rivet(self, a, b, R=S, big=True):
        cx, cy = self.conv(a, b)
        px, py = int(round(cx)) - (1 if big else 0), int(round(cy)) - (1 if big else 0)
        if big:
            self.put(px, py, R[4])
            self.put(px + 1, py, R[3])
            self.put(px, py + 1, R[3])
            self.put(px + 1, py + 1, R[1])
            if py + 2 < self.h:
                self.put(px + 1, py + 2, mul(self.get(px + 1, py + 2), .7))
        else:
            self.put(px, py, R[4])
            if py + 1 < self.h:
                self.put(px, py + 1, mul(self.get(px, py + 1), .7))

    def pattern(self, a0, a1, b0, b1, R, seed=0):
        """Desenho do material da familia (tabuas, tijolos, azulejos) por cima da chapa, sem tocar na borda."""
        x0, x1, y0, y1 = self.prect(a0, a1, b0, b1)
        for py in range(y0 + 1, y1):
            for px in range(x0 + 1, x1):
                k = desenho(px, py, seed)
                if k:
                    self.put(px, py, R[1] if k < 0 else mix(R[2], R[3], .6))

    def streaks(self, a0, a1, b0, b1, R, seed, dens=.05):
        """Aco escovado: riscos horizontais curtos, sempre na mesma direcao. Painel de familia: o desenho dela."""
        if PADRAO[0] and (R is RAMP["M"] or R is RAMP.get("T") and PADRAO[0] == "azulejo"):
            return self.pattern(a0, a1, b0, b1, R, seed)
        return                                       # superficie limpa: risco solto virava sujeira de longe
        rnd = random.Random(seed)
        x0, x1, y0, y1 = self.prect(a0, a1, b0, b1)
        for py in range(y0 + 1, y1):
            px = x0 + 1
            while px < x1:
                if rnd.random() < dens:
                    n = rnd.randint(3, 7)
                    tone = R[3] if rnd.random() < .7 else R[1]
                    for k in range(n):
                        if px + k < x1:
                            self.put(px + k, py, mix(self.get(px + k, py), tone, .5))
                    px += n
                px += 1

    def wear(self, a0, a1, b0, b1, R, seed, n=6):
        """Desgaste: lascas claras nas quinas e na borda de cima."""
        rnd = random.Random(seed)
        x0, x1, y0, y1 = self.prect(a0, a1, b0, b1)
        for (cx, cy) in ((x0, y0), (x1, y0), (x0, y1), (x1, y1)):
            self.put(cx, cy, R[4] if cy == y0 else R[3])
        for _ in range(n):
            px = rnd.randint(x0 + 1, max(x0 + 1, x1 - 1))
            self.put(px, y0, R[4])

    def hline(self, a0, a1, b, c, off=0):
        x0, x1, _, _ = self.prect(a0, a1, b, b + .5)
        py = int(round(self.conv(a0, b)[1])) + off
        for px in range(x0, x1 + 1):
            self.put(px, py, c)

    def vline(self, a, b0, b1, c, off=0):
        _, _, y0, y1 = self.prect(a, a + .5, b0, b1)
        px = int(round(self.conv(a, b0)[0])) + off
        for py in range(y0, y1 + 1):
            self.put(px, py, c)

    def brighten(self, f):
        for py in range(self.h):
            for px in range(self.w):
                self.put(px, py, mul(self.get(px, py), f))


def gear_from_mask(rows, R, hubR):
    """Engrenagem desenhada a mao: '#' corpo, 'o' cubo de latao, 'H' furo, 'd' anel rebaixado."""
    n, w = len(rows), len(rows[0])
    filled = lambda y, x: 0 <= y < n and 0 <= x < w and rows[y][x] != "."
    out = [[None] * w for _ in range(n)]
    for y in range(n):
        for x in range(w):
            ch = rows[y][x]
            if ch == ".":
                continue
            if ch == "H":
                out[y][x] = GRAFITE
                continue
            if ch == "d":
                out[y][x] = R[1]
                continue
            if ch == "o":
                out[y][x] = hubR[3] if (rows[y - 1][x] != "o" or rows[y][x - 1] != "o") and y < n // 2 + 1 else hubR[2]
                continue
            up, lf = not filled(y - 1, x), not filled(y, x - 1)
            dn, rt = not filled(y + 1, x), not filled(y, x + 1)
            c = R[2]
            if up and lf:
                c = R[4]
            elif up or lf or ((dn or rt) and (up or lf)):
                c = R[3]
            elif dn or rt:
                c = mix(R[3], R[2], .5)  # pontas dos dentes claras dos dois lados: contraste com a chapa
            out[y][x] = c
    return out


GEAR_11 = [  # 12 dentes, anel rebaixado escuro, cubo de latao em cruz (le como redondo)
    "....#.#....",
    ".#.#####.#.",
    "..#######..",
    ".##ddddd##.",
    "###ddodd###",
    ".##doHod##.",
    "###ddodd###",
    ".##ddddd##.",
    "..#######..",
    ".#.#####.#.",
    "....#.#....",
]
GEAR_5 = ["#.#.#", ".###.", "##H##", ".###.", "#.#.#"]
GEAR_3 = [".#.", "#H#", ".#."]


def sprite_from(rows, cmap):
    return [[cmap[ch] if ch != "." else None for ch in row] for row in rows]


CM = {"L": S[3], "S": S[2], "D": S[1], "K": S[0], "Y": B[3], "B": B[2], "b": B[1], "G": F[2], "g": F[3]}

# ferramentas na resolucao 2 (cada caractere = meio pixel de modelo). Linha 0 = fundo da bandeja.


def sprite_tex(spr, res):
    """Textura do sprite em K texels por unidade; se ampliado, refina as bordas por subpixel."""
    h, w = len(spr), len(spr[0])
    s = K // res
    img = Image.new("RGBA", (w * s, h * s), (0, 0, 0, 0))
    p = img.load()
    for y in range(h):
        for x in range(w):
            c = spr[y][x]
            if c is None:
                continue
            for dy in range(s):
                for dx in range(s):
                    cc = c
                    if s > 1:
                        up = y == 0 or spr[y - 1][x] is None
                        lf = x == 0 or spr[y][x - 1] is None
                        dn = y == h - 1 or spr[y + 1][x] is None
                        rt = x == w - 1 or spr[y][x + 1] is None
                        if (dy == 0 and up) or (dx == 0 and lf):
                            cc = mix(c, WH, .2)
                        elif (dy == s - 1 and dn) or (dx == s - 1 and rt):
                            cc = mul(c, .84)
                    p[x * s + dx, y * s + dy] = cc + (255,)
    return img


# ============================================================================================
# Geometria
# ============================================================================================
FACES = ("north", "south", "east", "west", "up", "down")
VIEW_OF = {"north": "front", "south": "back", "east": "end_l", "west": "end_r", "up": "top"}


def make_views(blocks=1, tall=1):
    """As 5 vistas desenhadas de um modelo com `blocks` blocos de largura e `tall` de altura (profundidade 16)."""
    wu, hu = 16 * blocks, 16 * tall
    return {
        "front": View("front", wu, hu, lambda x, y: (x * K, (hu - y) * K)),
        "back": View("back", wu, hu, lambda x, y: ((wu - x) * K, (hu - y) * K)),
        "top": View("top", wu, 16, lambda x, z: (x * K, (16 - z) * K)),
        "end_l": View("end_l", 16, hu, lambda z, y: ((16 - z) * K, (hu - y) * K)),
        "end_r": View("end_r", 16, hu, lambda z, y: (z * K, (hu - y) * K)),
    }


class Model:
    """Lista de cubos em coordenadas do modelo. `group` != None manda o cubo para um modelo parcial
    separado (pecas animadas por BlockEntityRenderer)."""

    def __init__(self, blocks=1, tall=1):
        """blocks = largura em blocos (1 ou 2, eixo X); tall = altura em blocos (1 a 3, eixo Y). Nao combinar."""
        assert blocks == 1 or tall == 1
        self.blocks = blocks
        self.tall = tall
        self.els = []
        self.group = None

    def raw(self, name, frm, to, faces, rot=None, emissive=False, **extra):
        self.els.append(dict(name=name, frm=list(frm), to=list(to), faces=faces, rot=rot, emissive=emissive,
                             group=self.group, **extra))

    def body(self, name, bx, y, z, mat="F", out=("north", "south", "east", "west", "up"), tiles=None, skip=()):
        """Peca do corpo. Faces em `out` (contorno externo) recortam a vista desenhada;
        as demais recebem azulejo lateral do proprio material."""
        faces = {}
        for f in FACES:
            if f == "down":
                faces[f] = ("tile", mat, "under")
            elif f in out:
                faces[f] = ("view", VIEW_OF[f])
            else:
                faces[f] = ("tile", mat, "side")
        for f, t in (tiles or {}).items():
            faces[f] = ("tile",) + t
        for f in skip:
            faces[f] = None
        self.els.append(dict(name=name, frm=[bx[0], y[0], z[0]], to=[bx[1], y[1], z[1]], faces=faces, rot=None, emissive=False, group=self.group))

    def part(self, name, mat, bx, y, z, style=None, styles=None, skip=(), rot=None, emissive=False):
        """Acessorio: todas as faces com azulejo do material, estilos opcionais por face.
        As cantoneiras iguais em toda maquina sairam: cada maquina tem a sua silhueta."""
        if name.startswith("cantoneira") or name.startswith("canto") and style == "rivet":
            return
        faces = {f: ("tile", mat, style) for f in FACES}
        for f, st in (styles or {}).items():
            faces[f] = ("tile", mat, st)
        for f in skip:
            faces[f] = None
        self.els.append(dict(name=name, frm=[bx[0], y[0], z[0]], to=[bx[1], y[1], z[1]], faces=faces, rot=rot, emissive=emissive, group=self.group))

    def sprite_flat(self, name, spr, bx0, z0, y0, th, R, res=1):
        """Sprite deitado: coluna -> bx, linha 0 -> fundo (z maior). Bordas com chanfro da rampa R."""
        h, s = len(spr), K // res
        for (c0, c1, r0, r1) in rects(spr):
            faces = {"up": ("simg", name, res, (c1 * s, r1 * s, c0 * s, r0 * s)), "down": ("tile", "F", "under")}
            for f in ("north", "south", "east", "west"):
                faces[f] = ("edge", R)
            self.els.append(dict(name=name, frm=[bx0 + c0 / res, y0, z0 + (h - r1) / res],
                                 to=[bx0 + c1 / res, y0 + th, z0 + (h - r0) / res],
                                 faces=faces, rot=None, emissive=False, sprite=spr, group=self.group))

    def sprite_stand(self, name, spr, bx0, y0, z0, th, R, res=1):
        """Sprite em pe (plano X-Y): coluna -> bx, linha 0 -> topo."""
        h, s = len(spr), K // res
        for (c0, c1, r0, r1) in rects(spr):
            faces = {"north": ("simg", name, res, (c0 * s, r0 * s, c1 * s, r1 * s)),
                     "south": ("simg", name, res, (c1 * s, r0 * s, c0 * s, r1 * s))}
            for f in ("up", "down", "east", "west"):
                faces[f] = ("edge", R)
            self.els.append(dict(name=name, frm=[bx0 + c0 / res, y0 + (h - r1) / res, z0],
                                 to=[bx0 + c1 / res, y0 + (h - r0) / res, z0 + th],
                                 faces=faces, rot=None, emissive=False, sprite=spr, group=self.group))


def rects(spr):
    """Une pixels opacos em retangulos (linhas com a mesma corrida sao empilhadas)."""
    h, w = len(spr), len(spr[0])
    runs_prev, out = {}, []
    for r in range(h + 1):
        runs = []
        if r < h:
            c = 0
            while c < w:
                if spr[r][c] is not None:
                    c0 = c
                    while c < w and spr[r][c] is not None:
                        c += 1
                    runs.append((c0, c))
                else:
                    c += 1
        cur = {}
        for run in runs:
            cur[run] = runs_prev.pop(run) if run in runs_prev else r
        for (c0, c1), r0 in runs_prev.items():
            out.append((c0, c1, r0, r))
        runs_prev = cur
    return out


def ipx(v):
    return max(1, math.ceil(round(v * K, 4)))


def tile_img(mat, W, H, style):
    R = RAMP[mat]
    rnd = random.Random(zlib.crc32(repr((mat, W, H, style)).encode()))  # deterministico
    img = Image.new("RGBA", (W, H), R[2] + (255,))
    p = img.load()

    def put(x, y, c):
        if 0 <= x < W and 0 <= y < H:
            p[x, y] = tuple(c) + (255,)

    def get(x, y):
        return p[x, y][:3]

    if style == "glow":  # vidro ambar: aro mais fundo, nucleo claro, reflexo no canto
        cx, cy = (W - 1) / 2, (H - 1) / 2
        for y in range(H):
            for x in range(W):
                d = max(abs(x - cx) / max(cx, .5), abs(y - cy) / max(cy, .5))
                put(x, y, R[4] if d < .4 else R[3] if d < .75 else R[2] if d < .99 else R[1])
        if W >= 2 and H >= 3:
            put(0, 0, mix(R[4], WH, .5))
        return img
    if style == "glass_t":  # vidro translucido (modelo com render_type translucent): tom de aco claro, reflexo vertical
        img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        p = img.load()
        tint = mix(S[4], WH, .3)
        for y in range(H):
            for x in range(W):
                a = 70
                if x == 0 or x == W - 1:
                    a = 130
                if x == 1 and W > 3:
                    a = 190
                p[x, y] = tuple(tint) + (a,)
        if W >= 5 and H >= 5:                       # reflexo: duas faixas diagonais claras (vidro de verdade, nao chapa)
            for x in range(W):
                for y in range(H):
                    d = (x + (H - 1 - y) * .8) / (W + H * .8)
                    if .18 < d < .27 or .33 < d < .36:
                        p[x, y] = tuple(mix(tint, WH, .6)) + (150 if d < .3 else 120,)
        return img
    if style == "glass":  # vidro recortado (cutout): transparente, so reflexos diagonais e quina clara
        img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        p = img.load()
        for y in range(H):
            for x in range(W):
                d = x + (H - 1 - y)
                if d % 9 in (3, 4) and (x + y) % 2 == 0 and 1 < x < W - 2:
                    p[x, y] = mix(S[4], WH, .5) + (255,)
        if W >= 2 and H >= 2:
            p[0, 0] = WH + (255,)
        return img
    if style == "interior":  # interior iluminado pela lampada: quente e claro em cima, escuro embaixo
        for y in range(H):
            t = y / max(1, H - 1)
            c = mix(mix(mix(R[2], WH, .1), AMBAR, .28), R[0], t * .75)
            for x in range(W):
                put(x, y, c)
        return img
    if style == "thread":  # fuso roscado: filetes em diagonal
        for y in range(H):
            for x in range(W):
                put(x, y, R[3] if (x + y) % 3 == 0 else R[1] if (x + y) % 3 == 1 else R[2])
        return img
    if style == "scratched":  # chapa cortada: aco claro com riscos diagonais
        for y in range(H):
            for x in range(W):
                put(x, y, mix(R[2], WH, .08))
        for k in range(0, W + H, 7):
            for t in range(4):
                put(k - t, t + (k % 5), R[3])
        for x in range(W):
            put(x, 0, R[4])
            put(x, H - 1, R[1])
        return img
    if style == "coil":  # espira de cobre: quina de cima clara, corpo saturado, base escura
        for y in range(H):
            for x in range(W):
                put(x, y, R[3] if y == 0 else R[1] if y == H - 1 else R[2])
        return img
    if style == "segments":  # isolador ceramico: gomos horizontais
        for y in range(H):
            for x in range(W):
                put(x, y, R[1] if y % 3 == 2 else (R[4] if y % 3 == 0 else R[3]))
        return img
    if style == "vfins":  # radiador: aletas verticais
        for y in range(H):
            for x in range(W):
                put(x, y, R[3] if x % 2 == 0 else R[0])
        return img
    if style == "fins":  # aletas de motor
        for y in range(H):
            for x in range(W):
                put(x, y, R[3] if y % 2 == 0 else R[1])
        return img
    if style == "under":  # parte de baixo: sombra com contorno
        for y in range(H):
            for x in range(W):
                put(x, y, R[0] if x in (0, W - 1) or y in (0, H - 1) else R[1])
        return img
    if style == "pipe":  # cilindro: brilho na parte de cima, sombra embaixo
        for y in range(H):
            for x in range(W):
                t = y / max(1, H - 1) if H <= W else x / max(1, W - 1)
                put(x, y, R[4] if t < .2 else R[3] if t < .45 else R[2] if t < .75 else R[1])
        return img
    if style != "plain":
        # chanfro: luz em cima, sombra embaixo, laterais neutras (mesma luz de todos os lados)
        side = mix(R[2], R[3], .5)
        if W >= 2 and H >= 2:
            for y in range(H):
                put(0, y, side)
                put(W - 1, y, side)
            for x in range(W):
                put(x, 0, mix(R[3], R[4], .5))
                put(x, H - 1, mix(R[1], R[0], .4))
            put(0, 0, R[4])
            put(W - 1, 0, R[4])
        elif H >= 2:
            for x in range(W):
                put(x, 0, R[3])
        # acabamento do material
        if mat == "B" and W >= 3 and H >= 4:      # latao acetinado: faixa de brilho + desgaste
            band = max(1, H // 3)
            for x in range(1, W - 1):
                put(x, band, mix(get(x, band), R[4], .55))
            put(1, H - 2, R[1])          # desgaste so na quina de baixo
        elif mat == "M" and PADRAO[0] and W >= 4 and H >= 4:
            for y in range(1, H - 1):
                for x in range(1, W - 1):
                    k = desenho(x, y)
                    if k:
                        put(x, y, R[1] if k < 0 else mix(R[2], R[3], .6))
        elif False:
            for y in range(1, H - 1):
                if rnd.random() < .35:
                    x0 = rnd.randint(1, max(1, W - 3))
                    for x in range(x0, min(W - 1, x0 + rnd.randint(2, 5))):
                        put(x, y, mix(get(x, y), R[3], .45))
    cx, cy = W // 2, H // 2
    if style == "rivet" and W >= 4 and H >= 4:
        put(cx - 1, cy - 1, R[4])
        put(cx, cy - 1, R[3])
        put(cx - 1, cy, R[3])
        put(cx, cy, R[1])
    elif style == "rivet" and W >= 3 and H >= 3:
        put(cx, cy, R[4])
    elif style == "hole" and W >= 4 and H >= 3:
        for x in range(W // 4, W - W // 4):
            for y in range(max(1, cy - 1), cy + 1):
                put(x, y, GRAFITE)
        for x in range(W // 4, W - W // 4):
            put(x, cy + 1, R[3])
    elif style == "knurl":
        for y in range(H):
            for x in range(W):
                put(x, y, R[4] if (x + y) % 2 == 0 else (R[1] if (x - y) % 4 == 0 else R[2]))
    elif style == "slots":
        for y in range(1, H - 1):
            put(W // 3, y, GRAFITE)
            put(W - 1 - W // 3, y, GRAFITE)
    elif style == "ring":
        for y in range(H):
            for x in range(W):
                if x in (0, W - 1) or y in (0, H - 1):
                    put(x, y, R[0])
                elif x in (1, W - 2) or y in (1, H - 2):
                    put(x, y, R[1])
        put(cx, cy, B[1])
        put(cx - 1, cy, B[1])
    elif style == "shelf":
        for y in range(H):
            for x in range(W):
                if y % 6 == 5:
                    put(x, y, R[1])
                elif y % 6 == 0:
                    put(x, y, R[3])
    return img


def edge_img(R, W, H):
    """Borda de voxel: linha de luz no topo (quina chanfrada) e metal sombreado abaixo."""
    img = Image.new("RGBA", (W, H), R[1] + (255,))
    for x in range(W):
        img.putpixel((x, 0), R[3] + (255,))
        if H > 2:
            img.putpixel((x, H - 1), R[0] + (255,))
    return img


def face_dims(frm, to, face):
    dx, dy, dz = (to[i] - frm[i] for i in range(3))
    return {"up": (dx, dz), "down": (dx, dz), "north": (dx, dy), "south": (dx, dy)}.get(face, (dz, dy))


def view_uv(view, frm, to, wu, hu=16):
    a, c, z1 = frm
    b, d, z2 = to
    r = {"front": (a, hu - d, b, hu - c),
         "back": (wu - b, hu - d, wu - a, hu - c),
         "top": (b, 16 - z1, a, 16 - z2),
         "end_l": (16 - z2, hu - d, 16 - z1, hu - c),
         "end_r": (z1, hu - d, z2, hu - c)}[view]
    return tuple(v * K for v in r)


TALL_PARTS = {2: ("bottom", "top"), 3: ("bottom", "middle", "top")}


def split_tall(model):
    """Multibloco vertical: divide os cubos entre os blocos empilhados (bottom = y 0..16, middle = 16..32,
    top = 32..48), cortando quem cruza a emenda. As coordenadas continuam globais; "yoff" guarda o deslocamento
    do bloco. Pecas animadas (grupo sem "@") e cubos girados nao sao cortados: vao inteiros para o bloco onde
    comecam (o JSON aceita ate y = 32 local)."""
    names = TALL_PARTS[model.tall]
    parts = {n: [] for n in names}
    group_min = {}
    for el in model.els:
        g = el.get("group") or ""
        if g and not g.startswith("@"):
            group_min[g] = min(group_min.get(g, 1e9), el["frm"][1])
    for el in model.els:
        y0, y1 = el["frm"][1], el["to"][1]
        g = el.get("group") or ""
        if (g and not g.startswith("@")) or el["rot"] is not None:
            k = min(len(names) - 1, max(0, int(group_min.get(g, y0) // 16)))
            e = dict(el, side=names[k], yoff=16 * k)
            assert y1 - e["yoff"] <= 32 and y0 - e["yoff"] >= -16, el["name"]
            parts[names[k]].append(e)
            continue
        for k, n in enumerate(names):
            lo, hi = max(y0, 16 * k), min(y1, 16 * (k + 1))
            if hi - lo <= 1e-9:
                continue
            e = dict(el)
            e["frm"] = [el["frm"][0], lo, el["frm"][2]]
            e["to"] = [el["to"][0], hi, el["to"][2]]
            e["faces"] = dict(el["faces"])
            if lo > y0:
                e["faces"]["down"] = None
            if hi < y1:
                e["faces"]["up"] = None
            e["side"], e["yoff"] = n, 16 * k
            parts[n].append(e)
    return parts


def split_blocks(model):
    """Divide os cubos entre os blocos (LEFT = bx 0..16, RIGHT = bx 16..32), cortando quem cruza a emenda."""
    if getattr(model, "tall", 1) > 1:
        return split_tall(model)
    halves = {"left": [], "right": []} if model.blocks == 2 else {"left": []}
    for el in model.els:
        a, b = el["frm"][0], el["to"][0]
        if b <= 16:
            pieces = [("left", a, b, None)]
        elif a >= 16:
            pieces = [("right", a, b, None)]
        else:
            assert el["rot"] is None, el["name"]
            pieces = [("left", a, 16, "west"), ("right", 16, b, "east")]
        for side, pa, pb, cut in pieces:
            e = dict(el)
            e["frm"] = [pa, el["frm"][1], el["frm"][2]]
            e["to"] = [pb, el["to"][1], el["to"][2]]
            e["faces"] = dict(el["faces"])
            if cut:
                e["faces"][cut] = None
            e["side"] = side
            halves[side].append(e)
    return halves


def extrude(img, pad):
    """Copia a imagem com `pad` px de margem repetindo as bordas (anti-sangramento do mipmap)."""
    w, h = img.size
    out = Image.new("RGBA", (w + 2 * pad, h + 2 * pad))
    out.paste(img, (pad, pad))
    for k in range(pad):
        out.paste(img.crop((0, 0, w, 1)), (pad, k))
        out.paste(img.crop((0, h - 1, w, h)), (pad, pad + h + k))
    for k in range(pad):
        out.paste(out.crop((pad, 0, pad + 1, h + 2 * pad)), (k, 0))
        out.paste(out.crop((pad + w - 1, 0, pad + w, h + 2 * pad)), (pad + w + k, 0))
    return out


ATLAS_INFO = {}   # posicao das imagens extras no ultimo atlas (UV das malhas OBJ)


def build_atlas(halves, views, extra=None, wu=16, hu=16):
    """Monta o atlas. `extra` = {nome: imagem} para faces ("img", nome, uv)."""
    imgs = {("view", n): v.img for n, v in views.items()}
    for k, im in (extra or {}).items():
        imgs[("img", k)] = im
    reqs = []
    for side in halves:
        for el in halves[side]:
            for face, spec in el["faces"].items():
                if spec is None:
                    continue
                w, h = face_dims(el["frm"], el["to"], face)
                if w <= 0 or h <= 0:
                    continue
                kind = spec[0]
                if kind == "view":
                    key, uv = ("view", spec[1]), view_uv(spec[1], el["frm"], el["to"], wu, hu)
                elif kind == "img":
                    key, uv = ("img", spec[1]), spec[2]
                elif kind == "tile":
                    _, mat, style = spec
                    key = ("tile", mat, ipx(w), ipx(h), style)
                    if key not in imgs:
                        imgs[key] = tile_img(mat, ipx(w), ipx(h), style)
                    uv = (0, 0, w * K, h * K)
                elif kind == "simg":
                    _, nm, res, uvr = spec
                    key = ("sprite", nm)
                    if key not in imgs:
                        imgs[key] = sprite_tex(el["sprite"], res)
                    uv = uvr
                elif kind == "edge":
                    R = spec[1]
                    key = ("edge", R[2], ipx(w), ipx(h))
                    if key not in imgs:
                        imgs[key] = edge_img(R, ipx(w), ipx(h))
                    uv = (0, 0, w * K, h * K)
                reqs.append((el, face, key, uv))

    padded = {k: extrude(im, PAD) for k, im in imgs.items()}
    order = sorted(padded, key=lambda k: (-padded[k].size[1], -padded[k].size[0]))
    for size in (64, 128, 256, 512, 1024):
        pos, x, y, row_h, ok = {}, 0, 0, 0, True
        for k in order:
            tw, th = padded[k].size
            if x + tw > size:
                x, y, row_h = 0, y + row_h, 0
            if y + th > size:
                ok = False
                break
            pos[k] = (x, y)
            x += tw
            row_h = max(row_h, th)
        if ok:
            break
    atlas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    for k, (x, y) in pos.items():
        atlas.paste(padded[k], (x, y))
    ATLAS_INFO.clear()
    ATLAS_INFO.update(size=size, pos={k[1]: ((x, y), imgs[k].size) for k, (x, y) in pos.items() if k[0] == "img"})
    f = 16.0 / size
    for el, face, key, (u0, v0, u1, v1) in reqs:
        ox, oy = pos[key][0] + PAD, pos[key][1] + PAD
        el.setdefault("uv", {})[face] = [round((ox + u0) * f, 5), round((oy + v0) * f, 5),
                                         round((ox + u1) * f, 5), round((oy + v1) * f, 5)]
    used = sum(im.size[0] * im.size[1] for im in padded.values())
    return atlas, size, len(imgs), used


# ============================================================================================
# JSON
# ============================================================================================
def num(v):
    v = round(v, 4)
    return int(v) if v == int(v) else v


def local_x(el, bx):
    return (32 if el["side"] == "right" else 16) - bx


def element_json(el, dx=0.0, cull=True):
    lx1, lx2 = local_x(el, el["to"][0]), local_x(el, el["frm"][0])
    yo = el.get("yoff", 0)
    e = {"name": el["name"],
         "from": [num(lx1 + dx), num(el["frm"][1] - yo), num(el["frm"][2])],
         "to": [num(lx2 + dx), num(el["to"][1] - yo), num(el["to"][2])]}
    if el["rot"]:
        axis, ang, (ox, oy, oz) = el["rot"]
        # o X do modelo e espelhado (x = 16 - bx): giros em Y e Z invertem o sentido
        e["rotation"] = {"angle": -ang if axis in ("y", "z") else ang, "axis": axis,
                         "origin": [num(local_x(el, ox) + dx), num(oy - yo), num(oz)]}
    if el["emissive"]:
        e["shade"] = False
        e["forge_data"] = {"block_light": 15, "sky_light": 15}
    faces = {}
    for face, uv in el.get("uv", {}).items():
        fj = {"uv": uv, "texture": "#0"}
        if cull and dx == 0 and not el["rot"]:
            lo = [lx1, el["frm"][1] - yo, el["frm"][2]]
            hi = [lx2, el["to"][1] - yo, el["to"][2]]
            edge = {"down": lo[1] == 0, "up": hi[1] == 16, "north": lo[2] == 0, "south": hi[2] == 16,
                    "west": lo[0] == 0, "east": hi[0] == 16}
            if edge[face]:
                fj["cullface"] = face
        faces[face] = fj
    e["faces"] = faces
    return e


# Faces no mesmo plano, com a mesma normal e area em comum "brigam" no jogo (z-fighting: a textura pisca e
# se mistura). Depois que os UVs ja estao calculados, a peca menor (o detalhe: cantoneira, aba, ferramenta...)
# tem essa face empurrada ZFIGHT_EPS para fora e passa a ficar sempre na frente. Os UVs nao mudam.
ZFIGHT_EPS = 0.01
_FACE_AXIS = {"north": (2, -1), "south": (2, 1), "west": (0, -1), "east": (0, 1), "down": (1, -1), "up": (1, 1)}


def _face_rect(e, face):
    a, sgn = _FACE_AXIS[face]
    plane = e["to"][a] if sgn > 0 else e["from"][a]
    rect = tuple((e["from"][k], e["to"][k]) for k in range(3) if k != a)
    return plane, rect


def _overlap(r1, r2, tol=1e-6):
    return all(min(x[1], y[1]) - max(x[0], y[0]) > tol for x, y in zip(r1, r2))


def fix_zfight(elements):
    """Resolve faces coplanares sobrepostas em uma lista de elementos JSON (altera no lugar).
    Em cada plano, a peca maior fica onde esta; cada peca menor que se sobrepoe a outra no mesmo nivel sobe um
    nivel (ZFIGHT_EPS para fora), ate nao haver sobreposicao no seu nivel."""
    def vol(e):
        return (e["to"][0] - e["from"][0]) * (e["to"][1] - e["from"][1]) * (e["to"][2] - e["from"][2])

    flat = [e for e in elements if not e.get("rotation")]
    for face, (ax, sgn) in _FACE_AXIS.items():
        planes = {}
        for e in flat:
            if face in e["faces"]:
                plane, rect = _face_rect(e, face)
                planes.setdefault(round(plane, 4), []).append((e, rect))
        for group in planes.values():
            if len(group) < 2:
                continue
            group.sort(key=lambda it: -vol(it[0]))
            placed = []  # (nivel, rect)
            for e, rect in group:
                level = 0
                while any(lv == level and _overlap(rect, r) for lv, r in placed):
                    level += 1
                placed.append((level, rect))
                if level:
                    key = "to" if sgn > 0 else "from"
                    moved = round(e[key][ax] + sgn * ZFIGHT_EPS * level, 4)
                    if not -16 <= moved <= 32:          # o jogo recusa o modelo fora de -16..32:
                        moved = round(e[key][ax] - sgn * ZFIGHT_EPS * level, 4)  # recua para dentro
                    e[key][ax] = moved
    return elements


def model_json(els, size, tex_ref, credit, render_type=None):
    m = {"credit": credit,
         "texture_size": [size, size],
         "textures": {"0": tex_ref, "particle": tex_ref},
         "elements": fix_zfight([element_json(e) for e in els])}
    if render_type:
        m["render_type"] = render_type
    return m


DISPLAY_1x1 = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]}}


DISPLAY_TALL = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, -1, 0], "scale": [0.3, 0.3, 0.3]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.15, 0.15, 0.15]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.2, 0.2, 0.2]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.22, 0.22, 0.22]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.22, 0.22, 0.22]}}


def item_json(halves, size, tex_ref, credit, render_type=None):
    """Modelo do item com TODOS os cubos (inclusive pecas animadas, em repouso)."""
    if "bottom" in halves:  # multibloco vertical: tudo num modelo so, descido 16 (y -16..32)
        els = [element_json(dict(e, yoff=16), 0, cull=False) for side in halves for e in halves[side]]
        m = {"credit": credit, "texture_size": [size, size], "textures": {"0": tex_ref, "particle": tex_ref},
             "elements": fix_zfight(els), "display": DISPLAY_TALL}
        if render_type:
            m["render_type"] = render_type
        return m
    if "right" not in halves:
        m = {"credit": credit, "texture_size": [size, size],
             "textures": {"0": tex_ref, "particle": tex_ref},
             "elements": fix_zfight([element_json(e, 0, cull=False) for e in halves["left"]]), "display": DISPLAY_1x1}
        if render_type:
            m["render_type"] = render_type
        return m
    els = fix_zfight([element_json(e, 8) for e in halves["left"]] + [element_json(e, -8) for e in halves["right"]])
    return {"credit": credit,
            "texture_size": [size, size],
            "textures": {"0": tex_ref, "particle": tex_ref},
            "elements": els,
            "display": {
                "gui": {"rotation": [30, 225, 0], "translation": [0, -1, 0], "scale": [0.36, 0.36, 0.36]},
                "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
                "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.38, 0.38, 0.38]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.25, 0.25, 0.25]},
                "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.28, 0.28, 0.28]},
                "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.28, 0.28, 0.28]}}}


def blockstate_json(name, blocks, extra_props=None, state_models=None, tall=1):
    """Variantes facing (+ part se 2 blocos) x todas as combinacoes de `extra_props` (que nao mudam o modelo)."""
    import itertools
    extra = sorted((extra_props or {}).items())
    combos = list(itertools.product(*[[(k, v) for v in vals] for k, vals in extra])) or [()]
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for part in (TALL_PARTS[tall] if tall > 1 else ("left", "right") if blocks == 2 else (None,)):
            for combo in combos:
                v = {"model": f"modtek:block/{name}_{part}" if part else f"modtek:block/{name}"}
                for key, suffix in (state_models or {}).items():
                    k, val = key.split("=")
                    if (k, val) in combo:
                        v["model"] += "_" + suffix
                if y:
                    v["y"] = y
                props = [("facing", facing)] + ([("part", part)] if part else []) + list(combo)
                variants[",".join(f"{k}={val}" for k, val in sorted(props))] = v
    return {"variants": variants}


# ============================================================================================
# Previa por software (le os JSON gerados, igual o jogo faria)
# ============================================================================================
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}
NORMALS = {"down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}


def face_verts(fr, to, face):
    x1, y1, z1 = fr
    x2, y2, z2 = to
    return {"down": [(x1, y1, z2), (x1, y1, z1), (x2, y1, z1), (x2, y1, z2)],
            "up": [(x1, y2, z1), (x1, y2, z2), (x2, y2, z2), (x2, y2, z1)],
            "north": [(x2, y2, z1), (x2, y1, z1), (x1, y1, z1), (x1, y2, z1)],
            "south": [(x1, y2, z2), (x1, y1, z2), (x2, y1, z2), (x2, y2, z2)],
            "west": [(x1, y2, z1), (x1, y1, z1), (x1, y1, z2), (x1, y2, z2)],
            "east": [(x2, y2, z2), (x2, y1, z2), (x2, y1, z1), (x2, y2, z1)]}[face]


def rot_matrix(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def render(models, atlas_np, d, scale, pad=16, bg=(30, 33, 39)):
    d = np.array(d, float)
    d /= np.linalg.norm(d)
    f = -d
    right = np.cross(f, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, f)
    quads = []
    tris = []
    for entry in models:
        model, dx = entry[0], entry[1]
        dy = entry[2] if len(entry) > 2 else 0.0
        for tv, tuv, glow in model.get("tris", []):
            vs = tv + np.array([dx, dy, 0.0])
            n = np.cross(vs[1] - vs[0], vs[2] - vs[0])
            ln = np.linalg.norm(n)
            if ln < 1e-9 or (n / ln) @ d <= 1e-6:
                continue
            nn = n / ln
            sh = 1.0 if glow else (.8 + .2 * nn[1] if nn[1] >= 0 else .8 + .3 * nn[1])  # cima 1, lados .8, baixo .5
            tris.append((vs, tuv, min(1.0, sh)))
        for e in model.get("elements", []):
            Mx, org = np.eye(3), np.zeros(3)
            if "rotation" in e:
                Mx = rot_matrix(e["rotation"]["axis"], e["rotation"]["angle"])
                org = np.array(e["rotation"]["origin"], float)
            for face, fj in e["faces"].items():
                vs = np.array(face_verts(e["from"], e["to"], face), float)
                vs = (vs - org) @ Mx.T + org
                vs[:, 0] += dx
                vs[:, 1] += dy
                n = Mx @ np.array(NORMALS[face], float)
                if n @ d <= 1e-6:
                    continue
                sh = 1.0 if e.get("shade") is False else SHADE[face]
                quads.append((vs, fj["uv"], sh))
    allp = np.concatenate([q[0] for q in quads] + [t[0] for t in tris])
    sx, sy = allp @ right * scale, -(allp @ up) * scale
    ox, oy = sx.min() - pad, sy.min() - pad
    Wd, Hd = int(sx.max() - ox + pad), int(sy.max() - oy + pad)
    img = np.zeros((Hd, Wd, 3), float)
    img[:] = bg
    zb = np.full((Hd, Wd), -1e9)
    T = atlas_np.shape[0]
    k = T / 16.0
    for vs, uv, sh in quads:
        Pp = np.stack([vs @ right * scale - ox, -(vs @ up) * scale - oy], 1)
        Dp = vs @ d
        p0, e1, e2 = Pp[0], Pp[3] - Pp[0], Pp[1] - Pp[0]
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-6:
            continue
        x0, x1 = int(max(0, Pp[:, 0].min())), int(min(Wd - 1, Pp[:, 0].max() + 1))
        y0, y1 = int(max(0, Pp[:, 1].min())), int(min(Hd - 1, Pp[:, 1].max() + 1))
        X, Y = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
        qx, qy = X - p0[0], Y - p0[1]
        s = (e2[1] * qx - e2[0] * qy) / det
        t = (-e1[1] * qx + e1[0] * qy) / det
        m = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1)
        if not m.any():
            continue
        z = Dp[0] + s * (Dp[3] - Dp[0]) + t * (Dp[1] - Dp[0])
        sub = zb[y0:y1 + 1, x0:x1 + 1]
        m &= z > sub + 1e-4
        u0, v0, u1, v1 = [c * k for c in uv]
        u = u0 + s * (u1 - u0)
        v = v0 + t * (v1 - v0)
        tu = np.clip(np.floor(np.clip(u, min(u0, u1), max(u0, u1) - 1e-3)), 0, T - 1).astype(int)
        tv = np.clip(np.floor(np.clip(v, min(v0, v1), max(v0, v1) - 1e-3)), 0, T - 1).astype(int)
        m &= atlas_np[tv, tu, 3] > 0
        reg = img[y0:y1 + 1, x0:x1 + 1]
        reg[m] = (atlas_np[tv, tu, :3] * sh)[m]
        sub[m] = z[m]
    for vs, tuv, sh in tris:                       # malhas OBJ: baricentrico com UV por vertice
        Pp = np.stack([vs @ right * scale - ox, -(vs @ up) * scale - oy], 1)
        Dp = vs @ d
        a, b_, c = Pp
        det = (b_[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b_[1] - a[1])
        if abs(det) < 1e-9:
            continue
        x0, x1 = int(max(0, Pp[:, 0].min())), int(min(Wd - 1, Pp[:, 0].max() + 1))
        y0, y1 = int(max(0, Pp[:, 1].min())), int(min(Hd - 1, Pp[:, 1].max() + 1))
        if x1 < x0 or y1 < y0:
            continue
        X, Y = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
        w1 = ((X - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (Y - a[1])) / det
        w2 = ((b_[0] - a[0]) * (Y - a[1]) - (X - a[0]) * (b_[1] - a[1])) / det
        w0 = 1 - w1 - w2
        m = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
        if not m.any():
            continue
        z = w0 * Dp[0] + w1 * Dp[1] + w2 * Dp[2]
        sub = zb[y0:y1 + 1, x0:x1 + 1]
        m &= z > sub + 1e-4
        u = (w0 * tuv[0, 0] + w1 * tuv[1, 0] + w2 * tuv[2, 0]) * T
        v = (w0 * tuv[0, 1] + w1 * tuv[1, 1] + w2 * tuv[2, 1]) * T
        tu = np.clip(np.floor(u), 0, T - 1).astype(int)
        tv = np.clip(np.floor(v), 0, T - 1).astype(int)
        m &= atlas_np[tv, tu, 3] > 0
        reg = img[y0:y1 + 1, x0:x1 + 1]
        reg[m] = (atlas_np[tv, tu, :3] * sh)[m]
        sub[m] = z[m]
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


# ============================================================================================
def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(obj, fh, indent=1, ensure_ascii=False)
        fh.write("\n")


def check_grid(halves):
    """Todas as medidas na grade de meio pixel (1 texel): nada de texel cortado ao meio."""
    bad = []
    for side in halves:
        for e in halves[side]:
            for v in e["frm"] + e["to"]:
                if abs(v * K - round(v * K)) > 1e-6:
                    bad.append(e["name"])
                    break
    return sorted(set(bad))


def export(name, model, views, here, ref_img=None, extra=None, render_type=None, ref_crop=(0, 0, .5, .5),
           extra_props=None, state_models=None, meshes=None):
    """Gera tudo de um bloco da Era 1: atlas, modelos (bloco, parciais por grupo, item), blockstate e previa.

    Grupos de cubos:
      None      -> modelo principal (sempre)
      "nome"    -> modelo parcial <bloco>_nome.json (peca animada por BlockEntityRenderer)
      "@estado" -> variante de estado: "@off" entra no modelo principal; cada "@x" citado em
                   state_models (ex.: {"running=true": "on"}) vira <bloco>_x.json = principal + "@x",
                   escolhido pelo blockstate quando a propriedade bate.
    Devolve (halves, size)."""
    state_models = state_models or {}
    tex_ref = "modtek:block/" + name
    credit = "ModTek Era 1 - gerado por " + os.path.relpath(os.path.join(here, "gerar_" + os.path.basename(here) + ".py"), ROOT).replace(os.sep, "/")
    halves = split_blocks(model)
    off = check_grid(halves)
    if off:
        print("AVISO fora da grade de 1 texel:", off)
    tall = getattr(model, "tall", 1)
    atlas, size, nimg, used = build_atlas(halves, views, extra, wu=16 * model.blocks, hu=16 * tall)

    tex_path = os.path.join(ASSETS, "textures", "block", name + ".png")
    os.makedirs(os.path.dirname(tex_path), exist_ok=True)
    atlas.save(tex_path)
    block_models, partials, state_previews = [], {}, {}
    for side, els in halves.items():
        dx = -16.0 if side == "right" else 0.0
        dy = float(els[0].get("yoff", 0)) if els else 0.0
        base = [e for e in els if not e.get("group")]
        default = [e for e in els if e.get("group") == "@off"]
        fname = name if (model.blocks == 1 and tall == 1) else f"{name}_{side}"
        m = model_json(base + default, size, tex_ref, credit, render_type)
        write_json(os.path.join(ASSETS, "models", "block", fname + ".json"), m)
        block_models.append((m, dx, dy))
        for suffix in sorted(set(state_models.values())):
            sm = model_json(base + [e for e in els if e.get("group") == "@" + suffix], size, tex_ref, credit, render_type)
            write_json(os.path.join(ASSETS, "models", "block", f"{fname}_{suffix}.json"), sm)
            state_previews.setdefault(suffix, []).append((sm, dx, dy))
        for g in sorted({e["group"] for e in els if e.get("group") and not e["group"].startswith("@")}):
            gm = model_json([e for e in els if e.get("group") == g], size, tex_ref, credit, render_type)
            write_json(os.path.join(ASSETS, "models", "block", f"{fname}_{g}.json"), gm)
            gy = float(next(e.get("yoff", 0) for e in els if e.get("group") == g))
            partials[g] = (gm, dx, gy)
    item_halves = {s_: [e for e in els if not (e.get("group") or "").startswith("@") or e.get("group") == "@off"]
                   for s_, els in halves.items()}
    item_model = item_json(item_halves, size, tex_ref, credit, render_type)

    # ---- malhas OBJ (curvas de verdade): modelo proprio <bloco>_<malha>, desenhado pelo BlockEntityRenderer
    mesh_previews = []
    if meshes:
        import obj3d
        children = {"cubos": {k: v for k, v in item_model.items() if k in ("textures", "elements", "texture_size")}}
        for mname, spec in meshes.items():
            mesh, side = spec[0], spec[1]
            in_item = spec[2] if len(spec) > 2 else True
            mesh_rt = spec[3] if len(spec) > 3 else (render_type or "minecraft:cutout")
            els = halves.get(side or "left", [])
            fname = name if (model.blocks == 1 and tall == 1) else f"{name}_{side}"
            yoff = 16.0 * (TALL_PARTS[tall].index(side) if tall > 1 else 0)
            local = obj3d.to_local(mesh, yoff)
            base = os.path.join(ASSETS, "models", "block", f"{fname}_{mname}")
            obj3d.write_obj(base + ".obj", local, ATLAS_INFO["pos"], size, PAD, f"{fname}_{mname}")
            write_json(base + ".json", obj3d.obj_model_json(f"modtek:models/block/{fname}_{mname}.obj", tex_ref, mesh_rt))
            if in_item:   # (malhas fora do icone sao estados alternativos: ficam fora da previa tambem)
                mesh_previews.append(({"tris": obj3d.preview_tris(local, ATLAS_INFO["pos"], size, PAD)}, 0.0, yoff))
            item_local = obj3d.to_local(mesh, 16.0 if tall > 1 else 0.0)        # mesmo deslocamento do item
            ibase = os.path.join(ASSETS, "models", "item", f"{name}_{mname}")
            obj3d.write_obj(ibase + ".obj", item_local, ATLAS_INFO["pos"], size, PAD, f"{name}_{mname} (item)")
            if in_item:
                children[mname] = obj3d.obj_model_json(f"modtek:models/item/{name}_{mname}.obj", tex_ref, mesh_rt)
        item_model = {"loader": "forge:composite", "children": children, "credit": credit,
                      "textures": {"particle": tex_ref}, "display": item_model["display"]}
        if render_type:
            item_model["render_type"] = render_type
    write_json(os.path.join(ASSETS, "models", "item", name + ".json"), item_model)
    write_json(os.path.join(ASSETS, "blockstates", name + ".json"), blockstate_json(name, model.blocks, extra_props, state_models, tall))
    preview_sheet(block_models + list(partials.values()) + mesh_previews, atlas, here, ref_img, ref_crop)
    for suffix, ms in state_previews.items():
        preview_sheet(ms + list(partials.values()) + mesh_previews, atlas, here, ref_img, ref_crop, tag="_" + suffix)
    print(f"{name}: atlas {size}x{size} ({nimg} imagens, {100 * used / size ** 2:.0f}% ocupado); "
          + ", ".join(f"{s}={len(e)}" for s, e in halves.items()) + (f"; parciais: {sorted(partials)}" if partials else ""))
    return halves, size


def preview_sheet(models, atlas, here, ref_img=None, ref_crop=(0, 0, .5, .5), tag=""):
    """previa_*.png: 4 angulos + tamanho de jogo + referencia; previa_atlas.png ampliado."""
    a = np.array(atlas).astype(float)
    wide = any(m[1] != 0 for m in models)
    tall = any(len(m) > 2 and m[2] != 0 for m in models)
    cams = [("iso frente", (0.75, 0.8, -1.0)), ("topo", (0.0, 2.4, -1.0)),
            ("frente", (0.0, 0.42, -1.0)), ("iso tras", (-0.75, 0.8, 1.0))]
    sc = 14 if wide else 13 if tall else 22
    imgs = [render(models, a, dcam, sc) for _, dcam in cams]
    cw, ch = max(i.size[0] for i in imgs), max(i.size[1] for i in imgs)
    small = render(models, a, (0.75, 0.8, -1.0), 5 if wide else 3 if tall else 6, pad=6)
    small = small.resize((small.size[0] * 2, small.size[1] * 2), Image.NEAREST)
    strip_h = max(small.size[1], 260) + 20
    final = Image.new("RGB", (cw * 2, ch * 2 + strip_h), (30, 33, 39))
    dr = ImageDraw.Draw(final)
    for n, (im, (label, _)) in enumerate(zip(imgs, cams)):
        x, y = (n % 2) * cw, (n // 2) * ch
        final.paste(im, (x + (cw - im.size[0]) // 2, y + (ch - im.size[1]) // 2))
        dr.text((x + 8, y + 6), label, fill=(200, 200, 200))
    if ref_img and os.path.exists(ref_img):
        ref = Image.open(ref_img).convert("RGB")
        w, h = ref.size
        ref = ref.crop((int(ref_crop[0] * w), int(ref_crop[1] * h), int(ref_crop[2] * w), int(ref_crop[3] * h)))
        ref.thumbnail((cw, strip_h - 20))
        final.paste(ref, ((cw - ref.size[0]) // 2, ch * 2 + 18))
        dr.text((8, ch * 2 + 4), "referencia", fill=(200, 200, 200))
    final.paste(small, (cw + (cw - small.size[0]) // 2, ch * 2 + 18))
    dr.text((cw + 8, ch * 2 + 4), "tamanho de jogo (aprox.)", fill=(200, 200, 200))
    final.save(os.path.join(here, "previa_" + os.path.basename(here) + tag + ".png"))
    atlas.resize((atlas.size[0] * 4, atlas.size[1] * 4), Image.NEAREST).save(os.path.join(here, "previa_atlas.png"))


# ============================================================================================
# Kit de pecas comuns das maquinas da Era 1
# ============================================================================================
def control_panel_tex():
    """Frente do painel de controle (5.5 x 4 unidades = 11 x 8 texels): mostrador analogico a esquerda."""
    W, H = 11, 8
    img = Image.new("RGBA", (W, H), F[2] + (255,))
    p = img.load()
    for x in range(W):
        p[x, 0] = F[3] + (255,)
        p[x, H - 1] = F[0] + (255,)
    for y in range(H):
        p[0, y] = F[1] + (255,)
        p[W - 1, y] = F[1] + (255,)
    # mostrador: moldura de aco, fundo claro, ponteiro escuro e marca ambar
    for y in range(1, 7):
        for x in range(1, 7):
            edge = x in (1, 6) or y in (1, 6)
            p[x, y] = (S[1] if edge else P[4]) + (255,)
    for (x, y) in ((1, 1), (6, 1), (1, 6), (6, 6)):
        p[x, y] = F[2] + (255,)
    for (x, y) in ((3, 4), (4, 3)):
        p[x, y] = GRAFITE + (255,)
    p[5, 2] = AMBAR + (255,)
    p[2, 5] = S[2] + (255,)
    for (x, y) in ((8, 1), (9, 6)):  # parafusos
        p[x, y] = F[4] + (255,)
    return img


def socket_tex():
    """Tomada de forca de latao (2.5 x 2.5 unidades = 5 x 5 texels)."""
    img = Image.new("RGBA", (5, 5), B[2] + (255,))
    p = img.load()
    for x in range(5):
        p[x, 0] = B[3] + (255,)
        p[x, 4] = B[1] + (255,)
    for y in range(1, 4):                 # tomada: recesso escuro com 2 pinos de latao
        for x in range(1, 4):
            p[x, y] = GRAFITE + (255,)
    p[2, 1] = B[3] + (255,)
    p[2, 3] = B[3] + (255,)
    return img


def caps(b, lo=.5, hi=15.5, y_top=15.5):
    """Cantoneiras de latao em L nos 8 cantos (estilo da bancada)."""
    for x0, x1, fx in ((lo, lo + 3, (lo, lo + .5)), (hi - 3, hi, (hi - .5, hi))):
        for z0, z1, fz in ((lo, lo + 3, (lo, lo + .5)), (hi - 3, hi, (hi - .5, hi))):
            b.part("cantoneira_topo", "B", (x0, x1), (y_top, y_top + .5), (z0, z1), style="rivet")
            b.part("cantoneira_aba", "B", (x0, x1), (y_top - 3, y_top), fz, style="rivet", skip=("up",))
            b.part("cantoneira_aba", "B", fx, (y_top - 3, y_top), (z0, z1), style="rivet", skip=("up",))
            b.part("cantoneira_pe", "B", (x0, x1), (1, 3.5), fz, style="rivet")
            b.part("cantoneira_pe", "B", fx, (1, 3.5), (z0, z1), style="rivet")


def octagon(b, name, mat, bx, cy, cz, r, style=None, styles=None, inner=None):
    """Prisma octogonal ao longo do eixo X: quadrado reto + quadrado girado 45 graus RECUADO (sem faces
    no mesmo plano, que tremeriam no jogo)."""
    b.part(name, mat, bx, (cy - r, cy + r), (cz - r, cz + r), style=style, styles=styles)
    if inner is None:
        inner = (bx[0] + .5, bx[1] - .5) if bx[1] - bx[0] >= 1.5 else (bx[0] + .5, bx[1])
    b.part(name, mat, inner, (cy - r, cy + r), (cz - r, cz + r), style=style, rot=("x", 45, (bx[0], cy, cz)))


# ajudantes de desenho das vistas de maquinas (colunas, faixas, paineis, grades)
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


# ============================================================================================
# Cilindros em pixel art (eixo vertical): fatias sem sobreposicao formando um circulo "pixelado"
# ============================================================================================
def _half_widths(R, step=.5):
    """Meia-largura (multiplo de 0.5) de cada faixa de 0.5 em z, do centro para fora, de um circulo de raio R."""
    rows = []
    z = 0.0
    while z < R - 1e-9:
        zc = z + step / 2
        w = math.sqrt(max(0.0, R * R - zc * zc))
        rows.append((z, z + step, max(step, math.floor((w + .2) / step) * step)))
        z += step
    return rows


def round_slab(b, name, mat, cx, cz, R, y0, y1, Ri=0.0, top=None, side_style=None, emissive=False, skip=()):
    """Cilindro (ou anel, se Ri > 0) de raio R centrado em (cx, cz), de y0 a y1.
    `top` = nome de uma imagem extra (2R x 2R unidades, vista de cima com o fundo em cima) recortada por posicao;
    sem `top`, o topo usa azulejo do material. Laterais com `side_style`."""
    outer = _half_widths(R)
    inner = {round(z0, 3): w for z0, _, w in _half_widths(Ri)} if Ri > 0 else {}
    bands = []  # (z0, z1, wo, wi) em coordenadas relativas, so a metade z>=0
    for z0, z1, wo in outer:
        wi = inner.get(round(z0, 3), 0.0)
        if bands and bands[-1][2] == wo and bands[-1][3] == wi and abs(bands[-1][1] - z0) < 1e-9:
            bands[-1] = (bands[-1][0], z1, wo, wi)
        else:
            bands.append((z0, z1, wo, wi))
    pieces = []
    for z0, z1, wo, wi in bands:
        for (za, zb) in ((z0, z1), (-z1, -z0)):
            if wi > 0:
                pieces += [(-wo, -wi, za, zb), (wi, wo, za, zb)]
            else:
                pieces.append((-wo, wo, za, zb))
    for (xa, xb, za, zb) in pieces:
        faces = {f: ("tile", mat, side_style) for f in ("north", "south", "east", "west")}
        faces["down"] = ("tile", mat, "under")
        if top:
            # imagem do topo: coluna = bx - (cx - R), linha = (cz + R) - z; topo nativo gira 180 graus
            ca, cb = (xa + R) * K, (xb + R) * K
            rf, rb = (R - za) * K, (R - zb) * K
            faces["up"] = ("img", top, (cb, rf, ca, rb))
        else:
            faces["up"] = ("tile", mat, None)
        for f in skip:
            faces[f] = None
        b.raw(name, (cx + xa, y0, cz + za), (cx + xb, y1, cz + zb), faces, emissive=emissive)
