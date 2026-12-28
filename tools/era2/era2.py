"""
Modulo comum da estetica da ERA 2 do ModTek (Data-Center / multiblocos industriais).

Mesmas regras da Era 1 (docs/ESTILO_VISUAL.md): 32 px por bloco (2 texels por pixel de modelo), luz so de cima,
chanfro de 1 texel, rebites 2x2, paineis rebaixados, aco escovado na horizontal, nada de ruido por face.
Muda a paleta: grafite (estrutura), ceramica branca (paineis), aco, cobre (tubos) e CIANO emissivo (luz da era).

Diferente do era1 (cubos JSON de ate 2x1 ou 1x3), aqui tudo vira UMA malha OBJ em coordenadas livres, para
multiblocos inteiros (ex.: torre 3x6x3) desenhados pelo BlockEntityRenderer do controlador quando formados.

Coordenadas: pixels de modelo, origem no centro da base (x, z) e no chao (y). Frente = -Z.
Para quem olha a frente, +X fica a ESQUERDA (igual ao mundo com a maquina virada para o norte).

Uso tipico (ver tools/cristalizacao/gerar_torre_formada.py):
    sh = Shell()
    sh.box((-24, 0, -24), (24, 16, 24), "F", {"north": "panel"})
    sh.export("crystallizer_shell", here)
"""
import math
import os
import sys
import zlib

import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
import era1  # noqa: E402
import obj3d  # noqa: E402

ASSETS = era1.ASSETS
K = 2
PAD = 2
WH = (255, 255, 255)
mix, mul = era1.mix, era1.mul

# ============================================================================================
# Paleta (rampas de 5 tons: sombra funda, sombra, base, luz, brilho)
# ============================================================================================
CERAMICA = (220, 225, 230)
CIANO = (51, 214, 240)
GELO = (159, 227, 245)
RAMP = {
    "F": era1.F,                      # grafite (estrutura)
    "S": era1.S,                      # aco escovado
    "C": era1.C,                      # cobre (tubos, bobinas)
    "B": era1.B,                      # latao (pouco: so detalhes)
    "W": [(122, 132, 146), (168, 177, 188), CERAMICA, (238, 241, 244), (252, 253, 255)],   # ceramica branca
    "Y": [(14, 95, 115), (26, 155, 181), CIANO, (140, 235, 250), (223, 250, 255)],         # ciano (emissivo)
    "I": [(90, 160, 190), (124, 196, 222), GELO, (200, 240, 252), (236, 250, 255)],        # gelo / cristal
}
DARK = mul(era1.GRAFITE, .62)

# --------------------------------------------------------------------------------------------
# TEMA. "industrial" = 1a versao (grafite, rebites, cobre). "clean" = branco de laboratorio: estrutura cinza
# bem claro, sem rebites, cobre/latao viram aluminio escovado, ciano so como acento suave.
# --------------------------------------------------------------------------------------------
TEMA = os.environ.get("MODTEK_ERA2_TEMA", "ceramica")
MAT_MAP = {}
if TEMA == "clean":
    RAMP["F"] = [(150, 158, 168), (178, 186, 195), (204, 210, 217), (224, 229, 234), (240, 243, 246)]  # cinza claro
    RAMP["W"] = [(170, 176, 184), (214, 219, 224), (241, 243, 245), (250, 251, 252), (255, 255, 255)]  # branco
    RAMP["S"] = [(140, 150, 160), (170, 179, 188), (196, 203, 210), (218, 223, 228), (236, 239, 242)]  # aluminio
    RAMP["Y"] = [(70, 150, 175), (110, 190, 212), (150, 218, 234), (196, 238, 248), (232, 250, 255)]  # ciano suave
    DARK = (92, 100, 110)
    MAT_MAP = {"C": "S", "B": "W"}
elif TEMA == "ceramica":
    # Identidade ORIGINAL das maquinas da Era 2 (paleta de tools/supercritico/gerar_supercritico.py):
    # ceramica branca na estrutura, latao nas quinas/rebites, cobre nos tubos, aco claro, vidro e luz azul-gelo.
    _LAT, _COB, _ACO = (200, 155, 84), (184, 105, 60), (141, 150, 160)
    RAMP["W"] = [(118, 128, 150), (178, 186, 200), (222, 226, 232), (240, 243, 246), (255, 255, 255)]   # ceramica (menos branca)
    RAMP["F"] = [(40, 48, 64), (72, 84, 104), (112, 126, 150), (158, 172, 194), (204, 214, 228)]      # aco quente (estrutura)
    RAMP["B"] = [(110, 62, 30), (170, 108, 44), (226, 162, 62), (246, 198, 100), (255, 232, 166)]
    RAMP["C"] = [(106, 44, 40), (164, 78, 46), (220, 124, 64), (242, 164, 98), (255, 212, 156)]
    RAMP["S"] = [(66, 76, 96), (104, 116, 138), (150, 160, 178), (190, 200, 214), (226, 234, 242)]
    RAMP["Y"] = [(90, 160, 190), (124, 196, 222), (159, 227, 245), (200, 240, 252), (236, 250, 255)]   # azul-gelo
    DARK = (32, 36, 42)
elif TEMA == "era3":
    # ERA 3 (Acelerador e o que vier depois): titanio grafite escuro, titanio branco, ouro, cobre nos magnetos,
    # luz VIOLETA (docs/ESTILO_VISUAL.md: "Era 3 Poderes: cristal/vidro escuro; luz violeta e dourada").
    _OURO = (222, 178, 74)
    RAMP["F"] = [(26, 27, 33), (40, 42, 50), (58, 60, 70), (80, 82, 94), (104, 106, 120)]                 # titanio grafite
    RAMP["W"] = [(120, 124, 134), (170, 174, 184), (206, 209, 216), (226, 228, 234), (244, 245, 248)]     # titanio branco
    RAMP["B"] = [(110, 78, 28), (160, 122, 46), _OURO, mix(_OURO, WH, .3), mix(_OURO, WH, .6)]          # ouro
    RAMP["Y"] = [(70, 30, 120), (110, 56, 180), (160, 100, 240), (200, 160, 255), (236, 222, 255)]      # violeta
    DARK = (14, 14, 20)
SCREEN = (12, 26, 34)

# Cor de cada usina (mesmas familias da Era 1). usina("ar_") troca as rampas no lugar; chamar antes de pintar.
_f = era1.FAMILIAS
USINAS = {
    "ar_": dict(F=_f["avancada"]["T"], W=_f["avancada"]["W"], Y=era1.rampa("#4A20A8", "#7A3CE4", "#AE70FF", "#D4AEFF", "#F6EAFF"), padrao="chapa"),
    "sc_": dict(F=_f["calor"]["F"], W=_f["calor"]["M"], C=_f["calor"]["B"], Y=era1.rampa("#8A3A10", "#C8661C", "#F09E30", "#FFC860", "#FFECB0"), padrao="tijolo"),
    "cr_": dict(F=era1.rampa("#16324A", "#245674", "#3A80A0", "#6CB4CC", "#B4E4F0"), W=_f["medica"]["W"], padrao="azulejo"),
    "ec_": dict(F=_f["energia"]["F"], W=_f["quimica"]["T"], C=_f["calor"]["B"], Y=era1.rampa("#12704C", "#1EAC6C", "#40E494", "#90FFC0", "#E0FFEC"), padrao="azulejo"),
    "ac_": dict(F=_f["dados"]["T"], padrao="chapa"),
    "cirurgia": dict(F=_f["medica"]["T"], W=_f["medica"]["W"], padrao="chapa"),
}
_NEUTRO = {k: list(v) for k, v in RAMP.items()}


def usina(nome=None):
    u = USINAS.get(nome, {})
    for k in RAMP:
        RAMP[k][:] = u.get(k, _NEUTRO[k])
    era1.PADRAO[0] = u.get("padrao")


def _rng(*key):
    return np.random.default_rng(zlib.crc32(repr(key).encode()))


# ============================================================================================
# Pintura de faces (cada face recebe uma imagem do tamanho exato dela: 2 texels por pixel)
# ============================================================================================
class Face:
    """Imagem RGBA w x h texels com ajudantes de desenho."""

    def __init__(self, w, h, R):
        self.w, self.h, self.R = w, h, R
        self.a = np.zeros((h, w, 4), float)
        self.a[..., :3] = R[2]
        self.a[..., 3] = 255

    def fill(self, x0, y0, x1, y1, c, alpha=255):
        x0, y0, x1, y1 = (int(round(v)) for v in (x0, y0, x1, y1))
        x0, y0, x1, y1 = max(0, x0), max(0, y0), min(self.w, x1), min(self.h, y1)
        if x1 > x0 and y1 > y0:
            self.a[y0:y1, x0:x1, :3] = c
            self.a[y0:y1, x0:x1, 3] = alpha

    def px(self, x, y, c, alpha=255):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.a[y, x, :3] = c
            self.a[y, x, 3] = alpha

    def bevel(self, x0, y0, x1, y1, R, inset=False):
        """Chanfro de 1 texel: saltado = cima claro / baixo escuro; rebaixado = o contrario."""
        hi, lo = (R[1], R[3]) if inset else (R[4], R[0])
        self.fill(x0, y0, x1, y0 + 1, hi)
        self.fill(x0, y1 - 1, x1, y1, lo)
        self.fill(x0, y0 + 1, x0 + 1, y1 - 1, R[3] if not inset else R[1])
        self.fill(x1 - 1, y0 + 1, x1, y1 - 1, R[1] if not inset else R[3])

    def grad(self, x0, y0, x1, y1, top=1.06, bottom=.92):
        """Luz so de cima: escurece suavemente para baixo."""
        y0, y1 = max(0, int(y0)), min(self.h, int(y1))
        for y in range(y0, y1):
            t = round((y - y0) / max(1, y1 - y0 - 1) * 2) / 2                  # 3 degraus, sem degrade liso
            k = top + (bottom - top) * t
            self.a[y, max(0, int(x0)):min(self.w, int(x1)), :3] *= k
        np.clip(self.a, 0, 255, out=self.a)

    def rivet(self, x, y, R=None):
        if TEMA == "clean":
            return
        R = R or (RAMP["B"] if TEMA in ("ceramica", "era3") else RAMP["S"])
        self.px(x, y, R[4])
        self.px(x + 1, y, R[3])
        self.px(x, y + 1, R[3])
        self.px(x + 1, y + 1, R[1])

    def brushed(self, x0, y0, x1, y1, seed, dens=.08):
        """Aco escovado: riscos horizontais curtos (determinista, sem ruido por pixel)."""
        r = _rng("br", seed, self.w, self.h)
        n = int((x1 - x0) * (y1 - y0) * dens / 6)
        for _ in range(n):
            y = int(r.integers(y0, max(y0 + 1, y1)))
            x = int(r.integers(x0, max(x0 + 1, x1)))
            L = int(r.integers(3, 9))
            c = self.R[3] if r.random() < .5 else self.R[1]
            self.a[y, x:min(x1, x + L), :3] = mix(c, self.R[2], .45)

    def image(self):
        return Image.fromarray(np.clip(self.a, 0, 255).astype(np.uint8), "RGBA")


def paint(mat, style, w, h):
    """Pinta uma face w x h (texels) do material `mat` no estilo `style`."""
    mat = MAT_MAP.get(mat, mat)
    if TEMA == "clean" and style == "rivets":
        style = "plain"
    R = RAMP[mat]
    f = Face(w, h, R)
    if mat == "S":
        f.brushed(0, 0, w, h, style)
    f.grad(0, 0, w, h)
    big = w >= 10 and h >= 10

    def desenho(x0, y0, x1, y1):                             # tabua/tijolo/azulejo/chapa da usina
        if mat != "W" or not big or era1.PADRAO[0] is None:
            return
        for y in range(max(0, y0), min(h, y1)):
            for x in range(max(0, x0), min(w, x1)):
                k = era1.desenho(x, y)
                if k:
                    f.a[y, x, :3] = R[2 + k]
    if style in ("plain", "rivets"):
        desenho(1, 1, w - 1, h - 1)

    if style == "under":
        f.a[..., :3] *= .62
        return f.image()
    if style == "topo":                                  # tampa redonda: disco com anel mais claro na borda
        f.fill(0, 0, w, h, R[2])
        for y in range(h):
            for x in range(w):
                d = math.hypot(x + .5 - w / 2, y + .5 - h / 2) / (w / 2)
                f.a[y, x, :3] = R[3] if d > .86 else R[1] if d > .8 else R[2] if d > .4 else R[1] if d > .34 else R[2]
        return f.image()
    if style == "led":                                   # fita emissiva: brilho no meio
        f.fill(0, 0, w, h, R[2])
        if w >= h:
            f.fill(0, h // 2 - (h > 2), w, h // 2 + 1, R[4])
        else:
            f.fill(w // 2 - (w > 2), 0, w // 2 + 1, h, R[4])
        return f.image()
    if style == "glow":
        f.fill(0, 0, w, h, R[3])
        f.bevel(0, 0, w, h, R)
        return f.image()
    if style == "pipe":                                  # cilindro: faixas claras/escuras em volta (s = volta)
        for x in range(w):
            c = math.cos(2 * math.pi * (x + .5) / w - .6)
            f.a[:, x, :3] = R[3] if c > .55 else R[2] if c > -.1 else R[1] if c > -.7 else R[0]
        for y in range(0, h, 12):
            f.a[y, :, :3] = R[1]
        return f.image()

    f.bevel(0, 0, w, h, R)
    if style in ("panel", "panel_v") and big:            # painel rebaixado com rebites nos cantos
        m = 4 if min(w, h) > 18 else 3
        f.fill(m, m, w - m, h - m, R[2])
        if mat == "S":
            f.brushed(m, m, w - m, h - m, ("p", style))
        f.grad(m, m, w - m, h - m, 1.0, .9)
        desenho(m + 1, m + 1, w - m - 1, h - m - 1)
        f.bevel(m, m, w - m, h - m, R, inset=True)
        f.fill(m + 1, m + 1, w - m - 1, m + 2, R[0])        # sombra de contato em cima
        for x, y in ((1, 1), (w - 3, 1), (1, h - 3), (w - 3, h - 3)):
            f.rivet(x, y)
        if style == "panel_v" and w >= 8:                  # vinco vertical no meio (pilares altos)
            f.fill(w // 2 - 1, m + 2, w // 2, h - m - 1, R[1])
            f.fill(w // 2, m + 2, w // 2 + 1, h - m - 1, R[3])
    elif style == "rivets":
        for x in range(3, w - 3, 10):
            f.rivet(x, 1 if h < 8 else h // 2 - 1)
    elif style == "vent" and big:                        # grelha: fendas horizontais com labio iluminado
        f.bevel(3, 3, w - 3, h - 3, R, inset=True)
        for y in range(5, h - 5, 4):
            f.fill(5, y, w - 5, y + 2, DARK)
            f.fill(5, y + 2, w - 5, y + 3, R[3])
    elif style == "fins":                                # aletas de radiador
        for x in range(1, w - 1, 3):
            f.fill(x, 1, x + 1, h - 1, R[4])
            f.fill(x + 1, 1, x + 2, h - 1, R[1])
            f.fill(x + 2, 1, x + 3, h - 1, DARK)
    elif style == "screen":                              # console: grafico + barras + cristal
        f.fill(2, 2, w - 2, h - 2, SCREEN)
        Y = RAMP["Y"]
        f.fill(2, 2, w - 2, 4, Y[1])                          # barra de titulo
        f.fill(3, 2, 7, 4, RAMP["B"][3])
        n = max(3, (w - 6) // 5)                              # poucas barras largas, sem grade nem linha de 1 texel
        for i in range(n):
            alt = int((h - 9) * (.35, .6, .45, .85, .7, 1.0, .55)[i % 7])
            f.fill(4 + i * 5, h - 4 - alt, 7 + i * 5, h - 4, Y[2])
            f.fill(4 + i * 5, h - 4 - alt, 7 + i * 5, h - 3 - alt, Y[4])
        f.fill(3, h - 4, w - 3, h - 3, Y[0])
        f.bevel(0, 0, w, h, RAMP["F"])
    elif style == "chute":                               # boca de saida: escuro + rampa de aco
        S = RAMP["S"]
        f.fill(2, 2, w - 2, h - 2, DARK)
        for i in range(h // 2 - 2):
            y = h - 3 - i
            f.fill(3 + i // 2, y, w - 3 - i // 2, y + 1, S[3] if i % 2 == 0 else S[1])
        f.grad(2, 2, w - 2, h // 2, .6, 1.0)
        I = RAMP["I"]
        for x, y, c in ((w // 3, h // 2 + 1, I[4]), (w // 3 + 1, h // 2, I[2]), (2 * w // 3, h // 2 + 2, I[3])):
            f.px(x, y, c)
        f.bevel(0, 0, w, h, S)
    elif style == "energy":                              # porta de energia: placa escura + raio ciano
        f.fill(3, 3, w - 3, h - 3, DARK)
        f.bevel(3, 3, w - 3, h - 3, R, inset=True)
        Y = RAMP["Y"]
        cx, cy = w // 2, h // 2
        bolt = [(1, -6), (0, -5), (-1, -4), (-2, -3), (-3, -2), (-2, -1), (-1, -1), (0, -1), (1, -1),
                (0, 0), (-1, 1), (-2, 2), (-3, 3)]
        for dx, dy in bolt:
            f.px(cx + dx + 1, cy + dy + 1, Y[3])
            f.px(cx + dx + 2, cy + dy + 1, Y[1])
        for x, y in ((1, 1), (w - 3, 1), (1, h - 3), (w - 3, h - 3)):
            f.rivet(x, y)
    elif style == "nozzles":                             # teto da camara: 9 bicos de latao
        Bm = RAMP["B"]
        for gx in (.25, .5, .75):
            for gy in (.25, .5, .75):
                cx, cy = int(w * gx), int(h * gy)
                f.fill(cx - 3, cy - 3, cx + 3, cy + 3, Bm[2])
                f.bevel(cx - 3, cy - 3, cx + 3, cy + 3, Bm)
                f.fill(cx - 1, cy - 1, cx + 1, cy + 1, RAMP["I"][3])
    elif style == "drain":                               # piso: grelha coletora
        f.fill(3, 3, w - 3, h - 3, R[1])
        slot = R[0] if TEMA == "ceramica" else DARK
        for x in range(5, w - 5, 6 if TEMA == "ceramica" else 4):
            f.fill(x, 5, x + 1 + (TEMA != "ceramica"), h - 5, slot)
    elif style == "label" and big:                       # placa de identificacao (ceramica + ciano)
        f.bevel(3, 3, w - 3, h - 3, R, inset=True)
        Y = RAMP["Y"]
        f.fill(6, 6, 6 + min(10, w - 12), 8, Y[1])
        for i, L in enumerate((.7, .5, .6)):
            f.fill(6, 11 + i * 3, 6 + int((w - 12) * L), 12 + i * 3, R[0])
    return f.image()


def glass_img(w, h):
    """Vidro: quase transparente, reflexos em diagonal e filete claro na borda."""
    a = np.zeros((h, w, 4), float)
    a[..., :3] = (214, 240, 250)
    a[..., 3] = 46
    # dois reflexos largos e continuos em diagonal, do tamanho do vidro (nada de tracinhos repetidos)
    lado = min(w, h)
    for c0, larg in ((.55, .10), (.75, .035)):
        for y in range(h):
            for x in range(w):
                if lado * c0 <= x + y < lado * (c0 + larg) or w + h - lado * (c0 + larg) <= x + y < w + h - lado * c0:
                    a[y, x] = (*WH, 84)
    a[0, :, 3] = a[-1, :, 3] = a[:, 0, 3] = a[:, -1, 3] = 150
    return Image.fromarray(a.astype(np.uint8), "RGBA")


# ============================================================================================
# Malha + atlas
# ============================================================================================
FACE_NAMES = ("up", "down", "north", "south", "west", "east")   # mesma ordem dos quads de obj3d.Mesh.box


class Shell:
    """Malha OBJ do multibloco: `opaque` (cutout) e `glass` (translucida), imagens pintadas por face."""

    def __init__(self):
        self.opaque = obj3d.Mesh()
        self.glass = obj3d.Mesh()
        self.lights = obj3d.Mesh()          # tudo que acende: o renderer controla o brilho (maquina parada = fraco)
        self.parts = {}                     # pecas animadas por nome ("fan", "arm_l"...): <nome>_<peca>.obj
        self.group = None                   # "fan" -> proximas pecas vao para a helice
        self.preview_only = obj3d.Mesh()
        self.images = {}

    def img(self, key, maker):
        if key not in self.images:
            self.images[key] = maker()
        return key

    def face_img(self, mat, style, w, h, glass=False):
        w, h = max(1, int(round(w * K))), max(1, int(round(h * K)))
        if glass:
            return self.img(("glass", w, h), lambda: glass_img(w, h))
        return self.img((mat, style, w, h), lambda: paint(mat, style, w, h))

    def box(self, frm, to, mat, styles=None, default="plain", glow=False, mesh=None, xform=None, skip=()):
        """Caixa alinhada. `styles` = {face: estilo}; face em up/down/north(-z)/south(+z)/west(+x)/east(-x)...
        (west/east aqui = lados -X/+X do modelo: 'xneg'/'xpos' tambem servem)."""
        styles = dict(styles or {})
        for a, b in (("xneg", "x0"), ("xpos", "x1")):
            if a in styles:
                styles[b] = styles.pop(a)
        x0, y0, z0 = frm
        x1, y1, z1 = to
        dims = {"up": (x1 - x0, z1 - z0), "down": (x1 - x0, z1 - z0), "north": (x1 - x0, y1 - y0),
                "south": (x1 - x0, y1 - y0), "x0": (z1 - z0, y1 - y0), "x1": (z1 - z0, y1 - y0)}
        tmp = obj3d.Mesh()
        tmp.box(frm, to, None)
        names = ("up", "down", "north", "south", "x0", "x1")
        target = mesh or self._target(mat == "glass", glow)
        for (pts, sts, _, _), name in zip(tmp.faces, names):
            if name in skip:
                continue
            st = styles.get(name, "under" if name == "down" else default)
            w, h = dims[name]
            key = self.face_img(mat, st, w, h, glass=(mat == "glass"))
            if xform:
                pts = [xform(p) for p in pts]
            target.add(pts, sts, key, glow)

    def _target(self, glass=False, glow=False):
        if self.group:
            return self.parts.setdefault(self.group, obj3d.Mesh())
        if glass:
            return self.glass
        return self.lights if glow else self.opaque

    def cylinder(self, p0, p1, r, mat, segs=10, glow=False, caps=True):
        key = self.img((mat, "pipe", 24, 24), lambda: paint(mat, "pipe", 24, 24))
        self._target(glow=glow).cylinder(p0, p1, r, key, segs=segs, glow=glow, caps=caps)

    def lathe(self, cx, cz, profile, mat, segs=20, glow=False, style="pipe", a0=0.0):
        key = self.img((mat, style, 32, 16), lambda: paint(mat, style, 32, 16))
        self._target(glow=glow).lathe(cx, cz, profile, key, segs=segs, glow=glow, a0=a0)

    def prisma(self, R, y0, y1, mat, style="plain", n=8, R1=None, cx=0.0, cz=0.0, glow=False, tampa=True, fundo=False, furo=0.0, a0=None):
        """Prisma de n lados (face reta para a frente), raio R embaixo e R1 em cima, com o texel certo em cada face.
        furo > 0: a tampa vira um anel aberto. mat "glass" = vidro."""
        R1 = R if R1 is None else R1
        a0 = math.pi / n if a0 is None else a0
        vidro = mat == "glass"
        alvo = self._target(vidro, glow)
        P = lambda r, y, k: (cx + r * math.cos(a0 + 2 * math.pi * k / n), y, cz + r * math.sin(a0 + 2 * math.pi * k / n))
        larg = 2 * max(R, R1) * math.sin(math.pi / n)
        lado = math.hypot(y1 - y0, (R1 - R) * math.cos(math.pi / n))
        key = self.face_img(mat, style, larg, lado, glass=vidro)
        dy = (R - R1) / max(.01, y1 - y0)
        for k in range(n):
            t = a0 + 2 * math.pi * (k + .5) / n
            fa, fb = R / max(R, R1), R1 / max(R, R1)
            alvo.add_out([P(R, y0, k), P(R1, y1, k), P(R1, y1, k + 1), P(R, y0, k + 1)],
                         [(.5 - fa / 2, 1), (.5 - fb / 2, 0), (.5 + fb / 2, 0), (.5 + fa / 2, 1)], key, glow, (math.cos(t), dy, math.sin(t)))
        for ok, r, y, out in ((tampa and not vidro, R1, y1, 1), (fundo, R, y0, -1)):
            if not ok or r < .1:
                continue
            tk = self.face_img(mat, "topo", 2 * r, 2 * r)
            uv = lambda p, r=r: (.5 + (p[0] - cx) / (2 * r), .5 + (p[2] - cz) / (2 * r))
            for k in range(n):
                a, b = P(r, y, k), P(r, y, k + 1)
                pts = [a, b, P(furo, y, k + 1), P(furo, y, k)] if furo else [a, b, (cx, y, cz)]
                alvo.add_out(pts, [uv(p) for p in pts], tk, glow, (0, out, 0))

    # ------------------------------------------------------------------ saida
    def atlas(self):
        """Empacota as imagens (prateleiras, maiores primeiro) com margem repetida de PAD texels."""
        items = sorted(self.images.items(), key=lambda kv: (-kv[1].size[1], -kv[1].size[0]))
        area = sum((im.size[0] + 2 * PAD) * (im.size[1] + 2 * PAD) for _, im in items)
        size = 64
        while True:
            while size * size < area * 1.15:
                size *= 2
            pos, x, y, row = {}, 0, 0, 0
            ok = True
            for k, im in items:
                w, h = im.size[0] + 2 * PAD, im.size[1] + 2 * PAD
                if x + w > size:
                    x, y, row = 0, y + row, 0
                if y + h > size or w > size:
                    ok = False
                    break
                pos[k] = (x, y)
                x += w
                row = max(row, h)
            if ok:
                break
            size *= 2
        atlas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        for k, im in items:
            atlas.paste(era1.extrude(im, PAD), pos[k])
        img_pos = {k: (pos[k], im.size) for k, im in items}
        return atlas, size, img_pos

    def export(self, name, here, title="", preview=True):
        """Grava textures/block/<name>.png, models/block/<name>.obj/.json e <name>_glass.obj/.json + previa."""
        atlas, size, img_pos = self.atlas()
        tex_path = os.path.join(ASSETS, "textures", "block", name + ".png")
        atlas.save(tex_path)
        tex_ref = "modtek:block/" + name
        out = {}
        for suffix, mesh, rt in (("", self.opaque, "minecraft:cutout"), ("_glass", self.glass, "minecraft:translucent"),
                                 ("_lights", self.lights, "minecraft:cutout"),
                                 *(("_" + k, m, "minecraft:cutout") for k, m in self.parts.items())):
            if not mesh.faces:
                continue
            faces = [(pts, sts, img, glow) for pts, sts, img, glow in mesh.faces]
            base = os.path.join(ASSETS, "models", "block", name + suffix)
            obj3d.write_obj(base + ".obj", faces, img_pos, size, PAD, name + suffix)
            era1.write_json(base + ".json", obj3d.obj_model_json(f"modtek:models/block/{name}{suffix}.obj", tex_ref, rt))
            out[suffix] = faces
        print(f"{name}: atlas {size}x{size}, {len(self.images)} imagens, "
              f"{len(self.opaque.faces)} faces opacas, {len(self.glass.faces)} de vidro")
        if preview:
            self.preview(atlas, size, img_pos, here, title)
        return atlas

    def preview(self, atlas, size, img_pos, here, title=""):
        """previa_<pasta>.png: 4 angulos + tamanho de jogo (vidro aparece so nos reflexos)."""
        a = np.array(atlas).astype(float)
        a[..., 3] = np.where(a[..., 3] < 100, 0, a[..., 3])          # vidro "transparente" na previa
        tris = []
        for mesh in (self.opaque, self.glass, self.lights, *self.parts.values(), self.preview_only):
            tris += obj3d.preview_tris(mesh.faces, img_pos, size, PAD)
        model = [({"tris": tris}, 0.0, 0.0)]
        cams = [("iso frente", (0.75, 0.62, -1.0)), ("frente", (0.0, 0.18, -1.0)),
                ("iso tras", (-0.75, 0.62, 1.0)), ("de cima", (0.35, 2.2, -1.0))]
        imgs = [era1.render(model, a, d, 5.2) for _, d in cams]
        small = era1.render(model, a, (0.75, 0.62, -1.0), 1.6, pad=6)
        small = small.resize((small.size[0] * 2, small.size[1] * 2), Image.NEAREST)
        cw, ch = max(i.size[0] for i in imgs), max(i.size[1] for i in imgs)
        final = Image.new("RGB", (cw * 4 + small.size[0] + 40, ch + 40), (30, 33, 39))
        dr = ImageDraw.Draw(final)
        for n, (im, (label, _)) in enumerate(zip(imgs, cams)):
            final.paste(im, (n * cw + (cw - im.size[0]) // 2, 30 + (ch - im.size[1]) // 2))
            dr.text((n * cw + 8, 8), label, fill=(200, 200, 200))
        final.paste(small, (cw * 4 + 20, 30 + ch - small.size[1]))
        dr.text((cw * 4 + 20, 8), "tamanho de jogo (aprox.)", fill=(200, 200, 200))
        if title:
            dr.text((8, ch + 22), title, fill=(150, 150, 150))
        path = os.path.join(here, "previa_" + os.path.basename(here) + "_formada.png")
        final.save(path)
        print("previa ->", path)


def rot_x(deg, pivot):
    """Rotacao em torno de um eixo paralelo a X passando por `pivot` (positivo = topo vai para +Z)."""
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    py, pz = pivot[1], pivot[2]

    def f(p):
        y, z = p[1] - py, p[2] - pz
        return (p[0], py + y * c - z * s, pz + y * s + z * c)
    return f


def rot_y(deg):
    """Rotacao em torno do eixo Y pelo centro (0, 0). Faces: frente=0, tras=180, esquerda(+X)=-90, direita(-X)=90."""
    c, s = round(math.cos(math.radians(deg)), 9), round(math.sin(math.radians(deg)), 9)
    return lambda p: (p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c)


FACE_ROT = {"front": 0, "back": 180, "left": -90, "right": 90}


# ============================================================================================
# Kit de pecas dos multiblocos da Era 2 (mesma familia da Torre de Cristalizacao aprovada)
# Medidas em pixels. hx/hz = meia largura/profundidade da carcaca (ex.: 3x3 -> 24).
# Pecas de fachada sao desenhadas na FRENTE (plano z = -d) e giradas para a face pedida.
# ============================================================================================
BRACKET = "B" if TEMA in ("ceramica", "era3") else "F"     # suportes das quinas dos pilares (latao no tema ceramica)


def corners(hx, hz):
    return ((hx, hz), (hx, -hz), (-hx, hz), (-hx, -hz))


def _sgn_box(sx, sz, a, b):
    """Intervalo [a, b] (a < b, valores positivos) espelhado pelo sinal do canto."""
    x0, x1 = sorted((sx * a, sx * b))
    return x0, x1


def kit_base(sh, hx, hz, h=16, vents=True):
    """Base de grafite: pes rebitados nos cantos, corpo com painel, tampo de aco, grelhas de ceramica nas laterais."""
    for sx, sz in corners(1, 1):
        x0, x1 = _sgn_box(sx, 0, hx - 5.5, hx + .5)
        z0, z1 = _sgn_box(sz, 0, hz - 5.5, hz + .5)
        sh.box((x0, 0, z0), (x1, h, z1), "F", default="rivets", styles={"up": "plain"})
    sh.box((-hx + 1, 1, -hz + 1), (hx - 1, h - 2, hz - 1), "F", default="panel")
    sh.box((-hx + 2, h - 2, -hz + 2), (hx - 2, h, hz - 2), "S", styles={"up": "drain"})
    if vents:
        for sx in (1, -1):
            x0, x1 = sorted((sx * (hx - 1), sx * (hx - .5)))
            sh.box((x0, 3, -hz + 9), (x1, h - 4, hz - 9), "W", default="vent")


def kit_chamber(sh, hx, hz, y0, y1, glass=True, led=True, inner_ceiling="nozzles"):
    """Camara: pilares de ceramica com fita ciano, aneis de grafite, vidro panoramico recuado."""
    for sx, sz in corners(1, 1):
        x0, x1 = _sgn_box(sx, 0, hx - 5, hx)
        z0, z1 = _sgn_box(sz, 0, hz - 5, hz)
        sh.box((x0, y0, z0), (x1, y1, z1), "W", default="panel_v", skip=("up", "down"))
        if led and y1 - y0 > 20:
            cx, cz = sx * (hx - 2.5), sz * (hz - 2.5)
            zf, xf = sz * hz, sx * hx
            sh.box((cx - .5, y0 + 8, min(zf, zf + sz * .5)), (cx + .5, y1 - 8, max(zf, zf + sz * .5)), "Y", default="led", glow=True)
            sh.box((min(xf, xf + sx * .5), y0 + 8, cz - .5), (max(xf, xf + sx * .5), y1 - 8, cz + .5), "Y", default="led", glow=True)
        for a, b in ((y0, y0 + 6), (y1 - 6, y1)):
            sh.box((x0 - .5, a, z0 - .5), (x1 + .5, b, z1 + .5), BRACKET, default="rivets")
    ix, iz = hx - 5, hz - 5
    for a, b in ((y0, y0 + 4), (y1 - 4, y1)):
        sh.box((-ix, a, -hz), (ix, b, -hz + 4), "F", default="rivets")
        sh.box((-ix, a, hz - 4), (ix, b, hz), "F", default="rivets")
        sh.box((-hx, a, -iz), (-hx + 4, b, iz), "F", default="rivets")
        sh.box((hx - 4, a, -iz), (hx, b, iz), "F", default="rivets")
    if inner_ceiling:
        sh.box((-hx + 4, y1 - 1, -hz + 4), (hx - 4, y1, hz - 4), "S", styles={"down": inner_ceiling})
    if glass:
        g0, g1 = y0 + 4, y1 - 4
        sh.box((-ix, g0, -hz + 2.5), (ix, g1, -hz + 3), "glass")
        sh.box((-ix, g0, hz - 3), (ix, g1, hz - 2.5), "glass")
        sh.box((-hx + 2.5, g0, -iz), (-hx + 3, g1, iz), "glass")
        sh.box((hx - 3, g0, -iz), (hx - 2.5, g1, iz), "glass")


def kit_roof(sh, hx, hz, y0, beacons=True):
    """Cornija de grafite + corpo de ceramica com grelhas + postes de canto com farol ciano. Devolve o y do teto."""
    sh.box((-hx - 1, y0, -hz - 1), (hx + 1, y0 + 3, hz + 1), "F", default="rivets", styles={"up": "plain"})
    sh.box((-hx + 2, y0 + 3, -hz + 2), (hx - 2, y0 + 9, hz - 2), "W", default="vent", styles={"up": "plain"})
    if beacons:
        for sx, sz in corners(1, 1):
            x0, x1 = _sgn_box(sx, 0, hx - 5, hx)
            z0, z1 = _sgn_box(sz, 0, hz - 5, hz)
            sh.box((x0, y0 + 3, z0), (x1, y0 + 11, z1), "F", default="rivets", styles={"up": "plain"})
            cx, cz = sx * (hx - 2.5), sz * (hz - 2.5)
            sh.box((cx - 1.5, y0 + 11, cz - 1.5), (cx + 1.5, y0 + 14, cz + 1.5), "Y", default="glow", glow=True)
            sh.box((cx - 2, y0 + 14, cz - 2), (cx + 2, y0 + 15, cz + 2), "F")
    return y0 + 9


def kit_radiators(sh, y, xs=((8, 18), (-18, -8)), hz=13):
    for a, b in xs:
        sh.box((a, y, -hz), (b, y + 5, hz), "S", default="fins", styles={"up": "fins"})


def kit_injector(sh, y, r=6.5, cx=0, cz=0):
    """Tambor de cobre com anel ciano e valvula de latao (assinatura do teto da Era 2)."""
    sh.lathe(cx, cz, [(r, y), (r, y + 1.5), (r - .5, y + 2), (r - .5, y + 7), (r - 2, y + 8.5), (0, y + 8.5)], "C", segs=20)
    sh.lathe(cx, cz, [(r + .1, y + 3.5), (r + .1, y + 5)], "Y", segs=20, glow=True)
    sh.box((cx - 1.5, y + 8.5, cz - 1.5), (cx + 1.5, y + 11, cz + 1.5), "S")
    sh.box((cx - 4, y + 11, cz - 1), (cx + 4, y + 12, cz + 1), "B")


def _face(sh, face, d, fn):
    """Chama fn(add_box, add_cyl, d) no referencial da frente e gira para `face`."""
    R = rot_y(FACE_ROT[face])

    def add_box(frm, to, mat, styles=None, default="plain", glow=False, xform=None):
        tf = R if xform is None else (lambda p, x=xform: R(x(p)))
        sh.box(frm, to, mat, styles, default, glow, xform=tf)

    def add_cyl(p0, p1, r, mat, segs=12, glow=False):
        sh.cylinder(R(p0), R(p1), r, mat, segs=segs, glow=glow)
    fn(add_box, add_cyl, d)


def port_console(sh, face, d, u=0, base_y=1):
    """Console: pedestal de ceramica com placa + tela ciano inclinada 20 graus (frente do controlador)."""
    def fn(box, cyl, d):
        box((u - 7, base_y, -d - 4), (u + 7, base_y + 11, -d + 1), "W", styles={"north": "label"})
        box((u - 8, base_y + 11, -d - 4.5), (u + 8, base_y + 12, -d + .5), "F")
        tilt = rot_x(20, (0, base_y + 12, -d - 2))
        box((u - 7.5, base_y + 12, -d - 3), (u + 7.5, base_y + 21, -d - 1), "F", xform=tilt)
        box((u - 6.5, base_y + 13, -d - 3.5), (u + 6.5, base_y + 20, -d - 3), "Y", default="screen", glow=True, xform=tilt)
    _face(sh, face, d, fn)


def port_fluid(sh, face, d, u=0, y=7, ring="Y"):
    """Entrada/saida de fluido: placa rebitada + flange de cobre + anel aceso (Y ciano, I gelo)."""
    def fn(box, cyl, d):
        box((u - 5, y - 5, -d - 1.5), (u + 5, y + 5, -d), "F", default="rivets")
        cyl((u, y, -d), (u, y, -d - 5), 3.5, "C")
        cyl((u, y, -d - 5), (u, y, -d - 5.6), 4.2, "C")
        cyl((u, y, -d - 1.5), (u, y, -d - 2.3), 4.3, ring, glow=True)
    _face(sh, face, d, fn)


def port_item(sh, face, d, u=0):
    """Saida de itens: moldura de aco com boca escura e rampa + bandeja."""
    def fn(box, cyl, d):
        box((u - 5.75, 2, -d - 1), (u + 5.75, 12, -d + 1), "S", styles={"north": "chute"})
        box((u - 4.75, 1, -d - 5), (u + 4.75, 3, -d - 1), "S", styles={"up": "drain"})
        for x in (u - 5.25, u + 4.75):
            box((x, 1, -d - 5), (x + .5, 5, -d - 1), "S")
    _face(sh, face, d, fn)


def port_energy(sh, face, d, u=0):
    """Porta de energia: placa escura com raio ciano + 2 bornes de cobre."""
    def fn(box, cyl, d):
        box((u - 6, 2, -d - 2), (u + 6, 13, -d), "F", styles={"north": "energy"})
        cyl((u - 3, 1, -d - 1), (u - 3, 2, -d - 1), 1, "C", segs=8)
        cyl((u + 3, 1, -d - 1), (u + 3, 2, -d - 1), 1, "C", segs=8)
    _face(sh, face, d, fn)


def back_pipes(sh, xs, z, y0, y1, into):
    """Tubos de cobre subindo pelas costas com bracadeiras, dobrando para dentro do teto em y1."""
    for x in xs:
        sh.cylinder((x, y0, z), (x, y1, z), 1.6, "C", segs=10)
        sh.cylinder((x, y1, z), (x, y1, into), 1.6, "C", segs=10)
        n = max(2, int((y1 - y0) / 18))
        for k in range(n):
            yy = y0 + 16 + k * (y1 - y0 - 24) / max(1, n - 1)
            sh.box((x - 2.5, yy, z - 2.5), (x + 2.5, yy + 2, z + 2)  , "F")


def kit_trim(sh, hx, hz, base_h=16, roof_y=None, pillars=None):
    """Detalhes de latao e cobre (tema ceramica): tubo de cobre contornando a base com valvulas de latao,
    friso de latao na cornija e aneis de cobre nos pilares."""
    y = 5
    sh.cylinder((-hx + 6, y, hz + 1.2), (hx - 6, y, hz + 1.2), 1.2, "C", segs=8)      # tras (a frente tem as portas)
    for sgn in (1, -1):
        sh.cylinder((sgn * (hx + 1.2), y, -hz + 6), (sgn * (hx + 1.2), y, hz - 6), 1.2, "C", segs=8)
    for x in (-hx + 6, hx - 6):                       # valvulas de latao com volante nos cantos de tras
        for z in (hz + 1.2,):
            sh.box((x - 1.5, y - 1.5, z - 1.5), (x + 1.5, y + 1.5, z + 1.5), "B")
            sh.box((x - .5, y + 1.5, z - .5), (x + .5, y + 3, z + .5), "B")
            sh.box((x - 2, y + 3, z - .5), (x + 2, y + 3.5, z + .5), "B")
    if roof_y is not None:                            # friso de latao na cornija
        sh.box((-hx - 1.2, roof_y + 1, -hz - 1.2), (hx + 1.2, roof_y + 2, -hz - 1), "B")
        sh.box((-hx - 1.2, roof_y + 1, hz + 1), (hx + 1.2, roof_y + 2, hz + 1.2), "B")
        sh.box((-hx - 1.2, roof_y + 1, -hz - 1), (-hx - 1, roof_y + 2, hz + 1), "B")
        sh.box((hx + 1, roof_y + 1, -hz - 1), (hx + 1.2, roof_y + 2, hz + 1), "B")
    if pillars and pillars[1] - pillars[0] > 30:      # aneis de cobre no meio dos pilares
        ym = (pillars[0] + pillars[1]) / 2
        for sx, sz in corners(1, 1):
            x0, x1 = sorted((sx * (hx - 5.5), sx * (hx + .5)))
            z0, z1 = sorted((sz * (hz - 5.5), sz * (hz + .5)))
            sh.box((x0, ym - 1.5, z0), (x1, ym + 1.5, z1), "C")


def roof_detail(sh, top, rad_x=(8, 18), r_inj=6.5, hz=13, cx=0, cz=0):
    """Teto: tubos de cobre do injetor ate os radiadores (com luvas de latao) e duas tampas de inspecao."""
    y = top + 2.5
    for sgn in (1, -1):
        a, b = cx + sgn * (r_inj - .5), sgn * rad_x[0]
        sh.cylinder((a, y, cz), (b, y, cz), 1.3, "C", segs=8)
        m = (a + b) / 2
        sh.cylinder((m - .8, y, cz), (m + .8, y, cz), 1.8, "B", segs=8)
    z = -hz - 4.5                                        # tampa de inspecao (frente)
    sh.box((-7, top, z - 2.5), (7, top + .5, z + 2.5), "S", default="plain", styles={"up": "panel"})
    for x in (-6, 5):
        sh.box((x, top + .5, z - .5), (x + 1, top + 1, z + .5), "B")
    fan(sh, 0, top, hz + 4.5)


FAN_R = 3.8


def fan(sh, cx, y, cz):
    """Ventoinha de exaustao no teto: carcaca fixa + helice (grupo "fan", gira em torno de (cx, cz) no renderer).
    O centro de giro vai para fan_center no export (renderer usa)."""
    sh.lathe(cx, cz, [(FAN_R + 1.2, y), (FAN_R + 1.2, y + 2), (FAN_R + .4, y + 2), (FAN_R + .4, y + .3), (0, y + .3)], "F", segs=16)
    sh.lathe(cx, cz, [(FAN_R + 1.3, y + 1.6), (FAN_R + 1.3, y + 2.1)], "B", segs=16)
    sh.group = "fan"
    for k in range(4):
        R = _rot_about(45 * k + 20, cx, cz)
        sh.box((cx - .6, y + .8, cz), (cx + .6, y + 1.2, cz + FAN_R), "S", xform=R)
    sh.lathe(cx, cz, [(1.2, y + .6), (1.2, y + 1.6), (0, y + 1.6)], "B", segs=8)
    sh.group = None
    sh.fan_center = (cx, y, cz)


def _rot_about(deg, cx, cz):
    c, s_ = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return lambda p: (cx + (p[0] - cx) * c + (p[2] - cz) * s_, p[1], cz - (p[0] - cx) * s_ + (p[2] - cz) * c)
