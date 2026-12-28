"""
Icones 32x32 do hardware da Era 3, DESENHADOS a mao por codigo copiando a coluna "icone de inventario 2D" das
pranchas (RAM: Gemini_..._x0j3..., discos: ..._m1lj..., CPUs: ..._kqj1... (1) e (2)). Mesmas formas, cores e
detalhes (chips, aletas, faixas ciano, contatos dourados, etiquetas com numeros em fonte de pixel). Itens sem
prancha (GPUs, placa-mae, cooler, fonte, wafer, fibra) seguem os modelos 3D de tools/pc/gerar_pc.py.

Saida: textures/item/<id>.png + models/item/<id>.json; previa tools/itens_era3/previa_icones.png (prancha x icone).

Uso: python tools/itens_era3/gerar_icones_hardware.py
"""
import json
import math
import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
S = 32

# ---------------- paleta (amostrada das pranchas) ----------------
OUT = (22, 26, 32)
GREEN = [(22, 70, 40), (36, 104, 58), (52, 136, 76), (84, 166, 100), (130, 196, 140)]
BLUE = [(18, 36, 70), (30, 58, 108), (46, 84, 146), (84, 122, 186), (140, 172, 222)]
SIL = [(104, 110, 118), (140, 146, 154), (178, 184, 192), (212, 216, 222), (240, 242, 245)]
GR = [(30, 34, 40), (46, 52, 60), (66, 72, 82), (92, 100, 112), (124, 132, 146)]
WHT = [(170, 176, 184), (204, 208, 214), (226, 230, 234), (240, 242, 244), (252, 252, 253)]
CY = [(18, 80, 96), (34, 150, 176), (60, 210, 236), (140, 238, 250), (220, 252, 255)]
GOLD = [(140, 104, 40), (186, 146, 62), (222, 184, 92), (244, 214, 138)]
CHIP = (26, 28, 32)

# fonte de pixel 3x5
FONT = {
    "0": ["111", "101", "101", "101", "111"], "1": ["010", "110", "010", "010", "111"], "2": ["111", "001", "111", "100", "111"],
    "3": ["111", "001", "111", "001", "111"], "4": ["101", "101", "111", "001", "001"], "5": ["111", "100", "111", "001", "111"],
    "6": ["111", "100", "111", "101", "111"], "7": ["111", "001", "010", "010", "010"], "8": ["111", "101", "111", "101", "111"],
    "9": ["111", "101", "111", "001", "111"], "T": ["111", "010", "010", "010", "010"], "B": ["110", "101", "110", "101", "110"],
    "C": ["111", "100", "100", "100", "111"], "P": ["111", "101", "111", "100", "100"], "U": ["101", "101", "101", "101", "111"],
    "G": ["111", "100", "101", "101", "111"], "H": ["101", "101", "111", "101", "101"], "z": ["000", "111", "010", "100", "111"],
    ".": ["000", "000", "000", "000", "010"], " ": ["000", "000", "000", "000", "000"],
}


def new():
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im), im.load()


def R(d, x0, y0, x1, y1, c):
    d.rectangle([x0, y0, x1, y1], fill=tuple(c) + (255,))


def text(p, s, x, y, c, w=3):
    for ch in s:
        g = FONT.get(ch, FONT[" "])
        if ch == ".":                                        # ponto estreito (1 px)
            if 0 <= x < S and 0 <= y + 4 < S:
                p[x, y + 4] = tuple(c) + (255,)
            x += 2
            continue
        for j, row in enumerate(g):
            for i, v in enumerate(row):
                if v == "1" and 0 <= x + i < S and 0 <= y + j < S:
                    p[x + i, y + j] = tuple(c) + (255,)
        x += w + 1


def outline(im, color=OUT):
    p = im.load()
    pts = {(x, y) for y in range(S) for x in range(S) if p[x, y][3]}
    for y in range(S):
        for x in range(S):
            if not p[x, y][3] and any((x + a, y + b) in pts for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = color + (255,)
    return im


def contacts(d, p, x0, x1, y, notch):
    """Fileira de contatos dourados com o entalhe."""
    R(d, x0, y, x1, y + 1, GOLD[1])
    for x in range(x0, x1 + 1, 2):
        p[x, y] = GOLD[3] + (255,)
    for yy in (y, y + 1):
        p[notch, yy] = (0, 0, 0, 0)


# ============================================================================================
# RAM (pentes horizontais 30 x 11)
# ============================================================================================
def ram(tier):
    im, d, p = new()
    y0, y1 = 10, 21
    if tier == 1:
        R(d, 1, y0, 30, y1 - 2, GREEN[2])
        R(d, 1, y0, 30, y0, GREEN[3])
        for x in (3, 7, 11, 18, 22, 26):                      # 6 chips pretos
            R(d, x, y0 + 2, x + 2, y0 + 6, CHIP)
            R(d, x, y0 + 2, x + 2, y0 + 2, GR[2])
        R(d, 15, y0 + 4, 16, y0 + 6, CHIP)                    # chip do meio
        for x in range(2, 30, 3):
            p[x, y1 - 3] = GREEN[1] + (255,)
        p[0, y0 + 3] = (0, 0, 0, 0)
        p[31, y0 + 3] = (0, 0, 0, 0)
    elif tier == 2:
        R(d, 1, y0, 30, y1 - 2, BLUE[2])
        R(d, 1, y0, 30, y0, BLUE[3])
        for x in (2, 5, 24, 27):                              # 2 chips em cada ponta
            R(d, x, y0 + 2, x + 1, y0 + 6, CHIP)
            R(d, x, y0 + 2, x + 1, y0 + 2, GR[2])
        # dissipador prata escovado cobrindo o meio, com as pontas recortadas em degrau (como na prancha)
        d.polygon([(10, y0), (21, y0), (21, y0 + 1), (23, y0 + 3), (23, y0 + 7), (8, y0 + 7), (8, y0 + 3), (10, y0 + 1)],
                  fill=SIL[3] + (255,))
        d.line([(10, y0), (21, y0)], fill=SIL[4] + (255,))
        d.line([(9, y0 + 4), (22, y0 + 4)], fill=SIL[2] + (255,))
        d.line([(8, y0 + 7), (23, y0 + 7)], fill=SIL[1] + (255,))
        for x in (12, 16, 19):                                # tracos do circuito gravado
            p[x, y0 + 2] = SIL[1] + (255,)
            p[x + 1, y0 + 2] = SIL[1] + (255,)
        for x in range(3, 29, 4):
            p[x, y1 - 3] = BLUE[1] + (255,)
    elif tier == 3:
        R(d, 1, y0 - 1, 30, y1 - 2, GR[2])
        R(d, 1, y0 - 1, 30, y0 - 1, GR[3])
        for x in range(2, 9, 2):                              # cortes inclinados das aletas
            d.line([(x, y0 + 1), (x + 1, y0)], fill=GR[0] + (255,))
            d.line([(x + 21, y0 + 1), (x + 22, y0)], fill=GR[0] + (255,))
        R(d, 11, y0 - 2, 20, y0 - 1, CY[2])                    # barra ciano de cima
        R(d, 12, y0 - 2, 19, y0 - 2, CY[4])
        for yy in (y0 + 3, y0 + 5):
            d.line([(2, yy), (29, yy)], fill=GR[1] + (255,))
        text(p, "128", 19, y0 + 4, SIL[3])
    else:
        return ram_white(tier)
    contacts(d, p, 2, 29, y1 - 1, 17)
    return outline(im)


def ram_white(tier):
    """256/512 GB: moldura branca com aletas nas pontas, barra ciano no rebaixo e painel escuro com circuitos."""
    im, d, p = new()
    for x in range(3, 10):                                   # pente de aletas
        R(d, x, 7, x, 9, GR[1] if x % 2 else WHT[1])
        R(d, x + 19, 7, x + 19, 9, GR[1] if x % 2 else WHT[1])
    d.polygon([(1, 10), (2, 9), (9, 9), (11, 11), (20, 11), (22, 9), (29, 9), (30, 10), (30, 20), (1, 20)],
              fill=WHT[2] + (255,))
    d.line([(2, 9), (9, 9)], fill=WHT[4] + (255,))
    d.line([(22, 9), (29, 9)], fill=WHT[4] + (255,))
    d.line([(10, 10), (11, 11), (20, 11), (21, 10)], fill=WHT[0] + (255,))
    R(d, 11, 9, 20, 10, CY[2])                               # barra ciano no rebaixo
    R(d, 12, 9, 19, 9, CY[4])
    R(d, 1, 19, 30, 20, WHT[0])
    p[3, 11] = SIL[0] + (255,)                               # parafusos
    p[28, 11] = SIL[0] + (255,)
    R(d, 3, 13, 28, 18, GR[0])                               # painel escuro
    d.line([(3, 13), (28, 13)], fill=OUT + (255,))
    d.line([(4, 18), (27, 18)], fill=GR[1] + (255,))
    if tier == 4:
        for x in (4, 6):                                     # hachura diagonal
            d.line([(x, 17), (x + 2, 14)], fill=GR[2] + (255,))
        d.line([(9, 17), (11, 15), (16, 15)], fill=CY[2] + (255,))
        d.line([(10, 14), (14, 14)], fill=CY[1] + (255,))
        p[16, 15] = CY[4] + (255,)
        p[14, 14] = CY[3] + (255,)
        for x in range(20, 27, 2):                           # pontinhos ciano e o texto miudo
            p[x, 14] = CY[2] + (255,)
        for x in range(19, 27):
            if x % 3:
                p[x, 16] = SIL[1] + (255,)
        d.line([(18, 17), (19, 16)], fill=CY[2] + (255,))
    else:
        for x in range(13, 19, 2):                           # grade central
            for y in (14, 16):
                p[x, y] = CY[3] + (255,)
        for sgn, x0 in ((-1, 12), (1, 19)):                  # tracos que se abrem para os lados
            xe = x0 + sgn * 5
            d.line([(x0, 15), (xe, 15)], fill=CY[2] + (255,))
            d.line([(x0 + sgn, 15), (x0 + sgn * 3, 14), (xe, 14)], fill=CY[1] + (255,))
            d.line([(x0 + sgn, 15), (x0 + sgn * 3, 16), (xe, 16)], fill=CY[1] + (255,))
        for x0 in (4, 25):                                   # caixinhas nas pontas
            R(d, x0, 14, x0 + 2, 16, CY[0])
            p[x0 + 1, 15] = CY[3] + (255,)
        p[1, 15] = CY[2] + (255,)
        p[30, 15] = CY[2] + (255,)
    R(d, 2, 21, 29, 22, GOLD[1])                             # contatos dourados com entalhe
    for x in range(2, 30, 2):
        p[x, 21] = GOLD[3] + (255,)
    for y in (21, 22):
        p[17, y] = (0, 0, 0, 0)
    return outline(im)


class Iso:
    """Plano isometrico 2:1 do topo de um disco: P(u, v) = L + u*(T-L) + v*(B-L), u e v em 0..1."""

    def __init__(self, d, L, T, B, h):
        self.d, self.L, self.T, self.B, self.h = d, L, T, B, h

    def pt(self, u, v):
        L, T, B = self.L, self.T, self.B
        return (L[0] + u * (T[0] - L[0]) + v * (B[0] - L[0]), L[1] + u * (T[1] - L[1]) + v * (B[1] - L[1]))

    def quad(self, u0, u1, v0, v1, c):
        self.d.polygon([self.pt(u0, v0), self.pt(u1, v0), self.pt(u1, v1), self.pt(u0, v1)], fill=tuple(c) + (255,))

    def line_u(self, v, u0, u1, c):
        self.d.line([self.pt(u0, v), self.pt(u1, v)], fill=tuple(c) + (255,))

    def line_v(self, u, v0, v1, c):
        self.d.line([self.pt(u, v0), self.pt(u, v1)], fill=tuple(c) + (255,))

    def sides(self, left, right):
        L, B, h = self.L, self.B, self.h
        Rr = self.pt(1, 1)
        self.d.polygon([L, B, (B[0], B[1] + h), (L[0], L[1] + h)], fill=left + (255,))
        self.d.polygon([B, Rr, (Rr[0], Rr[1] + h), (B[0], B[1] + h)], fill=right + (255,))

    def on_left(self, v, w):
        """Ponto na face lateral esquerda (abaixo da aresta L-B): v ao longo da aresta, w de 0 a h para baixo."""
        x, y = self.pt(0, v)
        return (int(round(x)), int(round(y + w)))


# ============================================================================================
# Discos
# ============================================================================================
def iso_box(d, p, cx, top_y, hw, hd, h, top, left, right):
    """Caixa isometrica: losango do topo (meia largura hw, meia profundidade hd) e altura h."""
    tp = [(cx - hw, top_y + hd), (cx, top_y), (cx + hw, top_y + hd), (cx, top_y + 2 * hd)]
    d.polygon([tp[0], tp[3], (tp[3][0], tp[3][1] + h), (tp[0][0], tp[0][1] + h)], fill=left + (255,))
    d.polygon([tp[3], tp[2], (tp[2][0], tp[2][1] + h), (tp[3][0], tp[3][1] + h)], fill=right + (255,))
    d.polygon(tp, fill=top + (255,))
    return tp


def drive(tier):
    im, d, p = new()
    if tier == 1:                                            # HDD 500 GB: prata, tampa com recortes, etiqueta
        iso = Iso(d, (1, 15), (17, 7), (15, 22), 5)
        iso.sides(SIL[1], SIL[0])
        iso.quad(0, 1, 0, 1, SIL[3])
        iso.line_u(0, 0, 1, SIL[4])
        iso.line_v(0, 0, 1, SIL[4])
        iso.quad(.12, .9, .1, .9, SIL[2])                    # tampa rebaixada
        iso.quad(.16, .86, .14, .86, SIL[3])
        iso.quad(.26, .84, .2, .8, WHT[4])                    # etiqueta branca
        iso.line_v(.26, .2, .8, SIL[1])
        for v in (.36, .58):                                  # 2 linhas de texto cinza claro
            iso.line_u(v, .36, .74, SIL[1])
        iso.line_u(.7, .36, .56, SIL[2])
        for (u, v) in ((.04, .04), (.96, .04), (.04, .96), (.96, .96)):
            x, y = iso.pt(u, v)
            p[int(x), int(y)] = GR[1] + (255,)
        for v in range(4):                                   # aresta escura de baixo
            pass
        d.line([iso.on_left(0, 5), iso.on_left(1, 5)], fill=GR[1] + (255,))
        for k, v in enumerate((.18, .26, .34, .42)):         # conector dourado na lateral
            x, y = iso.on_left(v, 2)
            R(d, x, y, x, y + 1, GOLD[2] if k % 2 == 0 else GOLD[1])
        x, y = iso.on_left(.55, 2)
        R(d, x, y, x + 1, y + 1, GR[0])
    elif tier == 2:                                          # SSD 1 TB: chapa fina escura, etiqueta preta
        iso = Iso(d, (1, 15), (17, 7), (15, 22), 3)
        iso.sides(GR[1], GR[0])
        iso.quad(0, 1, 0, 1, GR[2])
        iso.line_u(0, 0, 1, GR[3])
        iso.line_v(0, 0, 1, GR[3])
        iso.quad(.14, .9, .12, .88, (20, 22, 26))            # etiqueta
        iso.line_u(.66, .2, .86, CY[2])                      # faixa ciano
        iso.line_u(.74, .5, .86, SIL[0])
        for (u, v) in ((.06, .06), (.94, .06), (.06, .94), (.94, .94)):
            x, y = iso.pt(u, v)
            p[int(x), int(y)] = GR[0] + (255,)
        text(p, "1", 9, 12, WHT[4])
        text(p, "TB", 13, 11, WHT[4])
        x, y = iso.pt(.72, .3)
        p[int(x), int(y)] = SIL[2] + (255,)
        p[int(x) + 2, int(y)] = SIL[2] + (255,)
        for k, v in enumerate((.12, .2, .28, .36, .44)):    # conector SATA dourado
            x, y = iso.on_left(v, 1)
            R(d, x, y, x, y + 1, GOLD[2] if k % 2 == 0 else GOLD[1])
        d.line([iso.on_left(0, 3), iso.on_left(1, 3)], fill=GR[0] + (255,))
    elif tier == 3:                                          # NVMe 5 TB: dissipador a esquerda, chips a direita
        R(d, 1, 10, 30, 21, (30, 32, 36))
        R(d, 1, 10, 30, 10, GR[1])
        R(d, 2, 11, 18, 20, GR[1])                           # dissipador
        for y in (12, 13.5):
            pass
        for y in (12, 14):
            d.line([(3, y), (17, y)], fill=GR[3] + (255,))
            d.line([(3, y + 1), (17, y + 1)], fill=GR[0] + (255,))
        R(d, 2, 16, 18, 20, (24, 26, 30))                    # etiqueta
        d.line([(3, 18), (5, 18)], fill=CY[1] + (255,))
        d.line([(3, 19), (4, 19)], fill=CY[2] + (255,))
        text(p, "5TB", 7, 16, WHT[4])
        for x0 in (20, 25):                                  # 2 chips com perninhas
            R(d, x0, 12, x0 + 3, 15, GR[2])
            R(d, x0 + 1, 13, x0 + 2, 14, GR[1])
            for x in range(x0, x0 + 4, 2):
                p[x, 11] = SIL[1] + (255,)
                p[x, 16] = SIL[1] + (255,)
        R(d, 21, 18, 23, 20, GR[2])                          # controlador
        p[22, 19] = GR[1] + (255,)
        for (x, y) in ((25, 18), (27, 18), (26, 20), (20, 19)):
            p[x, y] = (150, 110, 80) + (255,)
        for y in range(11, 21, 2):                           # contatos
            p[30, y] = GOLD[2] + (255,)
            p[29, y] = GOLD[1] + (255,)
        p[29, 17] = (30, 32, 36) + (255,)
        p[30, 17] = (0, 0, 0, 0)
        p[1, 15] = GOLD[2] + (255,)                          # meia-lua do parafuso
        p[1, 14] = GOLD[1] + (255,)
        p[1, 16] = GOLD[1] + (255,)
    elif tier == 4:                                          # NVMe 10 TB: casco prata com degraus
        R(d, 1, 11, 30, 20, (30, 32, 36))
        d.polygon([(3, 10), (8, 10), (10, 8), (20, 8), (22, 10), (27, 10), (27, 21), (22, 21), (20, 23), (10, 23),
                   (8, 21), (3, 21)], fill=SIL[3] + (255,))
        d.line([(3, 10), (8, 10), (10, 8), (20, 8), (22, 10), (27, 10)], fill=SIL[4] + (255,))
        d.line([(3, 21), (8, 21), (10, 23), (20, 23), (22, 21), (27, 21)], fill=SIL[0] + (255,))
        for y in (11, 13, 15):                               # grade
            d.line([(4, y), (26, y)], fill=SIL[1] + (255,))
            d.line([(4, y + 1), (26, y + 1)], fill=GR[3] + (255,))
        R(d, 4, 17, 26, 21, WHT[3])                          # faixa branca de baixo
        d.line([(4, 17), (26, 17)], fill=WHT[1] + (255,))
        R(d, 5, 19, 8, 19, CY[2])
        p[5, 19] = CY[4] + (255,)
        text(p, "10", 12, 17, GR[0])
        text(p, "TB", 20, 17, GR[0])
        for y in range(11, 21, 2):
            p[30, y] = GOLD[2] + (255,)
            p[29, y] = GOLD[1] + (255,)
        p[1, 15] = GOLD[2] + (255,)
        p[1, 14] = GOLD[1] + (255,)
        p[1, 16] = GOLD[1] + (255,)
    else:                                                    # 50 TB quantico
        R(d, 4, 7, 27, 24, SIL[2])
        R(d, 4, 7, 27, 7, SIL[4])
        R(d, 6, 9, 25, 22, GR[1])
        R(d, 8, 11, 18, 20, GR[0])                           # janela do cristal
        R(d, 10, 13, 16, 18, CY[1])
        R(d, 11, 14, 15, 17, CY[3])
        R(d, 12, 15, 14, 16, CY[4])
        text(p, "50", 19, 11, WHT[4])
        text(p, "TB", 19, 17, WHT[4])
        for yy in range(10, 22, 2):                          # contatos dourados a esquerda
            p[3, yy] = GOLD[2] + (255,)
            p[2, yy] = GOLD[1] + (255,)
        R(d, 27, 9, 28, 22, CY[2])                           # barra de luz a direita
    return outline(im)


# ============================================================================================
# CPUs
# ============================================================================================
def cpu(tier):
    im, d, p = new()
    base = GREEN if tier == 1 else GR
    R(d, 1, 1, 30, 30, base[2])
    for (x, y) in ((0, 8), (0, 9), (31, 8), (31, 9), (0, 22), (0, 23), (31, 22), (31, 23)):
        p[x, y] = (0, 0, 0, 0)                               # entalhes laterais
    d.polygon([(2, 2), (5, 2), (2, 5)], fill=GOLD[2] + (255,))
    d.polygon([(2, 29), (5, 29), (2, 26)], fill=GOLD[2] + (255,))
    for x in range(9, 23, 2):
        p[x, 2] = GOLD[2] + (255,)
    R(d, 13, 27, 14, 28, (150, 110, 80))                     # capacitores
    R(d, 17, 27, 18, 28, (150, 110, 80))
    if tier == 1:
        R(d, 5, 5, 26, 25, SIL[1])                           # tampa metalica
        R(d, 6, 6, 25, 24, SIL[3])
        d.line([(6, 6), (25, 6)], fill=SIL[4] + (255,))
        d.line([(6, 6), (6, 24)], fill=SIL[4] + (255,))
        text(p, "CPU", 9, 9, GR[1])
        d.line([(9, 15), (19, 15)], fill=GR[2] + (255,))
        text(p, "T1", 7, 17, GR[2])
        p[14, 19] = GR[2] + (255,)                           # ponto do meio
        text(p, "3.2", 16, 17, GR[2])
        for x in range(9, 18, 2):
            p[x, 23] = GR[2] + (255,)
    else:
        R(d, 4, 4, 27, 27, SIL[2])                           # moldura prata
        R(d, 4, 4, 27, 4, SIL[4])
        R(d, 6, 6, 25, 25, GR[1])                            # vidro escuro
        cx = cy = 15.5
        for k in range(8):                                   # trilhas ciano
            a = k * math.pi / 4 + math.pi / 8
            for s in range(5, 10):
                x, y = int(round(cx + math.cos(a) * s)), int(round(cy + math.sin(a) * s))
                if 6 <= x <= 25 and 6 <= y <= 25:
                    p[x, y] = CY[2] + (255,)
        R(d, 12, 12, 19, 19, GR[0])                          # nucleo
        R(d, 13, 13, 18, 18, CY[1])
        R(d, 14, 14, 17, 17, CY[3])
        R(d, 15, 15, 16, 16, CY[4])
        for x in range(13, 19, 2):
            p[x, 11] = GOLD[2] + (255,)
            p[x, 20] = GOLD[2] + (255,)
    return outline(im)


# ============================================================================================
# Sem prancha: seguem os modelos 3D do PC
# ============================================================================================
def gpu(tier):
    im, d, p = new()
    shroud = {1: GR[1], 2: GR[2], 3: GR[2], 4: SIL[2], 5: WHT[2], 6: WHT[3]}[tier]
    y0, y1 = 9, 22
    R(d, 1, y0, 30, y1 - 3, shroud)
    R(d, 1, y0, 30, y0, tuple(min(255, c + 30) for c in shroud))
    R(d, 2, y1 - 2, 28, y1 - 2, GREEN[2] if tier == 1 else GR[0])     # PCB
    contacts(d, p, 6, 18, y1 - 1, 12)
    fans = 1 if tier == 1 else 2 if tier < 5 else 3
    for i in range(fans):
        cx = {1: [15.5], 2: [9.5, 21.5], 3: [6.5, 15.5, 24.5]}[fans][i]
        r = 4.6 if fans < 3 else 3.8
        for yy in range(y0 + 1, y1 - 3):
            for xx in range(1, 31):
                dd = math.hypot(xx - cx, yy - (y0 + y1 - 3) / 2)
                if dd <= r:
                    p[xx, yy] = ((CY[2] if tier >= 3 else GR[3]) if dd > r - 1 else CHIP) + (255,)
        for k in range(3):
            a = k * 2.1
            p[int(cx + math.cos(a) * 2), int((y0 + y1 - 3) / 2 + math.sin(a) * 2)] = GR[3] + (255,)
    if tier >= 3:
        d.line([(2, y1 - 3), (29, y1 - 3)], fill=CY[2] + (255,))
    if tier == 6:
        R(d, 14, y0 + 4, 17, y0 + 6, CY[4])
    return outline(im)


def motherboard():
    im, d, p = new()
    R(d, 2, 2, 29, 29, (24, 34, 44))
    for x in range(3, 29, 3):
        for y in range(3, 29, 4):
            p[x, y] = (34, 50, 64) + (255,)
    R(d, 6, 5, 13, 12, SIL[1])                               # soquete
    R(d, 7, 6, 12, 11, GR[1])
    R(d, 18, 4, 19, 17, CHIP)                                # slots de RAM
    R(d, 22, 4, 23, 17, CHIP)
    R(d, 4, 19, 24, 20, CHIP)                                # PCIe
    R(d, 4, 3, 5, 12, GR[3])                                 # VRM
    R(d, 18, 22, 25, 27, GR[3])                              # chipset
    R(d, 21, 24, 22, 25, CY[3])
    for y in (14, 23, 26):
        d.line([(4, y), (15, y)], fill=CY[1] + (255,))
    return outline(im)


def cooler():
    im, d, p = new()
    R(d, 3, 3, 28, 28, GR[2])
    R(d, 3, 3, 28, 3, GR[4])
    for yy in range(S):
        for xx in range(S):
            dd = math.hypot(xx - 15.5, yy - 15.5)
            if dd <= 11:
                p[xx, yy] = (CY[2] if dd > 9.6 else CHIP) + (255,)
    for k in range(7):
        a = k * 2 * math.pi / 7
        for s in range(3, 9):
            x, y = int(15.5 + math.cos(a + s * .14) * s), int(15.5 + math.sin(a + s * .14) * s)
            p[x, y] = GR[3] + (255,)
    R(d, 14, 14, 17, 17, SIL[3])
    return outline(im)


def psu():
    im, d, p = new()
    R(d, 2, 7, 29, 26, GR[1])
    R(d, 2, 7, 29, 7, GR[3])
    for yy in range(S):
        for xx in range(S):
            dd = math.hypot(xx - 11.5, yy - 16.5)
            if dd <= 7:
                p[xx, yy] = (GR[3] if dd > 6 else CHIP) + (255,)
    for k in range(-6, 7, 3):
        d.line([(11 + k, 10), (11 + k, 23)], fill=GR[2] + (255,))
    R(d, 21, 10, 27, 14, CHIP)                               # tomada
    R(d, 22, 11, 23, 12, GR[3])
    R(d, 25, 11, 26, 12, GR[3])
    R(d, 22, 18, 26, 23, GR[0])                              # etiqueta com raio
    d.line([(25, 18), (23, 21), (25, 21), (23, 23)], fill=CY[2] + (255,))
    return outline(im)


def wafer():
    im, d, p = new()
    for yy in range(S):
        for xx in range(S):
            dd = math.hypot(xx - 15.5, yy - 15.5)
            if dd <= 13:
                c = (92, 104, 140) if (xx // 4 + yy // 4) % 2 == 0 else (110, 124, 164)
                if xx % 4 == 0 or yy % 4 == 0:
                    c = (150, 170, 210)
                p[xx, yy] = c + (255,)
    d.arc([3, 3, 28, 28], 200, 250, fill=(220, 236, 255, 255))
    for x in (14, 15, 16, 17):
        p[x, 29] = (0, 0, 0, 0)
    return outline(im)


def fiber():
    im, d, p = new()
    pts = [(3, 27), (8, 22), (12, 20), (16, 15), (20, 12), (24, 8), (28, 4)]
    for a, b in zip(pts, pts[1:]):
        d.line([a, b], fill=CY[1] + (255,), width=3)
        d.line([a, b], fill=CY[3] + (255,), width=1)
    R(d, 1, 25, 5, 29, GR[2])
    R(d, 26, 2, 30, 6, GR[2])
    p[3, 27] = CY[4] + (255,)
    p[28, 4] = CY[4] + (255,)
    return outline(im)


# ============================================================================================
# ============================================================================================
# Item 3D na mao: a mesma peca 3D que fica dentro do PC (modelos parciais de tools/pc/gerar_pc.py); no inventario
# continua o icone desenhado (loader forge:separate_transforms, perspectiva "gui").
# ============================================================================================
PART_GROUP = {"motherboard_item": "mb", "pc_cpu_cooler": "cooler", "pc_psu": "psu", "cpu_tier1": "cpu_t1",
              "cpu_tier2": "cpu_t2", "ram_16gb": "ram_t1", "ram_32gb": "ram_t2", "ram_64gb": "ram_t2",
              "ram_128gb": "ram_t3", "ram_256gb": "ram_t4", "ram_512gb": "ram_t5",
              **{f"gpu_{c}gb": f"gpu_t{i + 1}" for i, c in enumerate((16, 32, 64, 128, 256, 512))},
              **{n: f"drive_t{i + 1}" for i, n in enumerate(("drive_500gb", "drive_1tb", "drive_5tb", "drive_10tb", "drive_50tb"))}}
# rotacao (x, y) que vira a face com a arte para a camera (coordenadas do modelo: o vidro do PC e a face -x)
VIEW = {"mb": (10, 65, 0), "cpu": (10, 65, 0), "cooler": (10, 135, 0), "ram": (10, 30, -90), "gpu": (-40, 90, 0),
        "psu": (10, 115, 0), "drive_t1": (50, 20, 0), "drive_t2": (50, 20, 0), "drive_t3": (10, 65, 0),
        "drive_t4": (10, 65, 0), "drive_t5": (10, 65, 0)}


def _rot(rx, ry, rz=0):
    """R = Rx * Ry * Rz (Quaternionf.rotationXYZ do ItemTransform)."""
    a, b, c = math.radians(rx), math.radians(ry), math.radians(rz)
    Rx = [[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]
    Ry = [[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]
    Rz = [[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]]
    mm = lambda A, B: [[sum(A[i][k] * B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mm(mm(Rx, Ry), Rz)


def _display(lo, hi, rx, ry, rz, size_px, base):
    """Transform que gira, escala para size_px e centraliza a peca (t = base - R*S*(centro - 8))."""
    S = min(4.0, size_px / max(h - l for l, h in zip(lo, hi)))
    R = _rot(rx, ry, rz)
    m = [(l + h) / 2 - 8 for l, h in zip(lo, hi)]
    t = [base[i] - S * sum(R[i][k] * m[k] for k in range(3)) for i in range(3)]
    return {"rotation": [rx, ry, rz], "translation": [round(max(-80, min(80, v)), 3) for v in t],
            "scale": [round(S, 4)] * 3}


def item_model_3d(n):
    g = PART_GROUP.get(n)
    path = os.path.join(ASSETS, "models", "block", f"pc_case_standard_{g}.json") if g else None
    if not path or not os.path.exists(path):
        return None
    els = json.load(open(path, encoding="utf-8"))["elements"]
    lo = [min(e["from"][i] for e in els) for i in range(3)]
    hi = [max(e["to"][i] for e in els) for i in range(3)]
    rx, ry, rz = VIEW.get(g) or VIEW[g.split("_")[0]]
    disp = {"firstperson_righthand": _display(lo, hi, rx, ry, rz, 9, (0, 2, 0)),
            "thirdperson_righthand": _display(lo, hi, rx + 40, ry, rz, 7, (0, 3, 1)),
            "ground": _display(lo, hi, rx, ry, rz, 6, (0, 2, 0)),
            "fixed": _display(lo, hi, rx - 10, ry, rz, 11, (0, 0, 0)),
            "head": _display(lo, hi, rx, ry, rz, 10, (0, 14, 0))}
    return {"loader": "forge:separate_transforms", "gui_light": "front",
            "textures": {"particle": "modtek:item/" + n},
            "base": {"parent": f"modtek:block/pc_case_standard_{g}", "display": disp},
            "perspectives": {"gui": {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + n}}}}


def main():
    icons = {}
    for i, n in enumerate(("ram_16gb", "ram_32gb", "ram_64gb", "ram_128gb", "ram_256gb", "ram_512gb")):
        icons[n] = ram([1, 2, 2, 3, 4, 5][i])
    p = icons["ram_64gb"].load()                             # 64 GB: dissipador escovado mais escuro que o de 32
    for y in range(S):
        for x in range(S):
            if p[x, y][:3] == SIL[3]:
                p[x, y] = SIL[1] + (255,)
    for i, n in enumerate(("drive_500gb", "drive_1tb", "drive_5tb", "drive_10tb", "drive_50tb")):
        icons[n] = drive(i + 1)
    icons["cpu_tier1"], icons["cpu_tier2"] = cpu(1), cpu(2)
    for i, n in enumerate(("gpu_16gb", "gpu_32gb", "gpu_64gb", "gpu_128gb", "gpu_256gb", "gpu_512gb")):
        icons[n] = gpu(i + 1)
    icons["motherboard_item"] = motherboard()
    icons["pc_cpu_cooler"] = cooler()
    icons["pc_psu"] = psu()
    icons["silicon_wafer"] = wafer()
    icons["fiber_optic_cable"] = fiber()
    for n, im in icons.items():
        im.save(os.path.join(ASSETS, "textures", "item", n + ".png"))
        model = item_model_3d(n) or {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + n}}
        with open(os.path.join(ASSETS, "models", "item", n + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(model, f, indent=1)
            f.write("\n")
    preview(icons)
    print("ok:", len(icons), "icones ->", os.path.join(HERE, "previa_icones.png"))


def preview(icons):
    """Prancha (so para comparar) ao lado do icone ampliado e do tamanho de inventario."""
    F = 2720 / 2576
    R_ = "Gemini_Generated_Image_"
    refs = {
        "ram_16gb": ("x0j3wx0j3wx0j3wx.jpeg", (230, 280, 690, 410)), "ram_32gb": ("x0j3wx0j3wx0j3wx.jpeg", (230, 505, 690, 650)),
        "ram_128gb": ("x0j3wx0j3wx0j3wx.jpeg", (230, 745, 690, 890)), "ram_256gb": ("x0j3wx0j3wx0j3wx.jpeg", (230, 990, 690, 1135)),
        "ram_512gb": ("x0j3wx0j3wx0j3wx.jpeg", (230, 1230, 690, 1380)),
        "drive_500gb": ("m1ljhxm1ljhxm1lj.jpeg", (340, 300, 560, 455)), "drive_1tb": ("m1ljhxm1ljhxm1lj.jpeg", (340, 535, 560, 690)),
        "drive_5tb": ("m1ljhxm1ljhxm1lj.jpeg", (270, 770, 630, 920)), "drive_10tb": ("m1ljhxm1ljhxm1lj.jpeg", (270, 1005, 630, 1150)),
        "drive_50tb": ("m1ljhxm1ljhxm1lj.jpeg", (310, 1235, 590, 1400)),
        "cpu_tier1": ("kqj1x9kqj1x9kqj1 (1).jpeg", (190, 470, 720, 980)), "cpu_tier2": ("kqj1x9kqj1x9kqj1 (2).jpeg", (170, 450, 725, 1005)),
    }
    names = list(icons)
    cols = 4
    rows = (len(names) + cols - 1) // cols
    cw, ch = 420, 150
    sheet = Image.new("RGB", (cols * cw, rows * ch), (30, 33, 39))
    dr = ImageDraw.Draw(sheet)
    for i, n in enumerate(names):
        x, y = (i % cols) * cw, (i // cols) * ch
        if n in refs:
            f, box = refs[n]
            r = Image.open(os.path.join(ROOT, R_ + f)).convert("RGB").crop(tuple(int(v * F) for v in box))
            r.thumbnail((200, 128))
            sheet.paste(r, (x + 6, y + 6))
        big = icons[n].resize((128, 128), Image.NEAREST)
        sheet.paste(big, (x + 214, y + 6), big)
        small = icons[n].resize((32, 32), Image.NEAREST)
        sheet.paste(small, (x + 350, y + 40), small)
        dr.text((x + 350, y + 80), n, fill=(210, 210, 210))
    sheet.save(os.path.join(HERE, "previa_icones.png"))


if __name__ == "__main__":
    main()
