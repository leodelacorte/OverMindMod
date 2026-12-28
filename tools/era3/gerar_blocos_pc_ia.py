"""
Os 8 blocos de rede/PC/IA da Era 3 pelo metodo da Bancada (base em tools/era3/era3.py), cada um copiando a sua
prancha em referencias/:
  rack_cooler        (rack_cooler_ref)    grade + barra ciano, display "18C", botoes, 2 manometros, tubo de nivel,
                                          registro de latao; portas quadradas e venezianas nas laterais; ventoinha atras
  network_router     (network_router_ref) 8 portas com plugues ciano + LEDs, 3 portas com cabos em laco e tela de sinal,
                                          tampa branca com grade, modulo Wi-Fi e 2 antenas
  uplink_antenna     (uplink_antenna_ref) base com faixa branca, telas e blocos pretos nas quinas; mesa giratoria,
                                          garfo, prato inclinado com nervuras e alimentador de ponta ciano; prato
                                          pequeno e mastro com ponta ciano
  ai_terminal        (ai_terminal_ref)    corpo de baixo com janela do chip ciano e colunas brancas; console largo com
                                          tela dupla inclinada e teclado iluminado; emissor do holograma em cima
  modular_desk       (modular_desk_ref)   tampo branco, bandeja e pes de titanio com mao-francesa; pes por lado em
                                          modelos separados (mesas emendadas tiram os pes do meio)
  pc_monitor         (pc_monitor_ref)     moldura branca/prata, tela com graficos (acesa so com o PC ligado), pescoco
                                          e base; traseira com venezianas
  keyboard_and_mouse (keyboard_mouse_ref) teclado com teclas e luz ciano por baixo; mouse com faixas ciano e cabo
  fiber_optic_cable  (sem prancha)        nucleo com anel ciano e bracos de fibra acesa com colar de conexao

Uso: python tools/era3/gerar_blocos_pc_ia.py [bloco ...]
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from era3 import *  # noqa: E402,F401,F403


def pil(w_units, h_units, bg):
    im = Image.new("RGBA", (int(w_units * K), int(h_units * K)), tuple(bg) + (255,))
    return im, ImageDraw.Draw(im), im.load()


DIGITS = {"1": ["01", "11", "01", "01", "01"], "8": ["111", "101", "111", "101", "111"],
          "C": ["11", "10", "10", "10", "11"], "o": ["1", "0", "0", "0", "0"]}


def digits(p, s, x, y, c):
    for ch in s:
        g = DIGITS[ch]
        for j, row in enumerate(g):
            for i, v in enumerate(row):
                if v == "1":
                    p[x + i, y + j] = tuple(c) + (255,)
        x += len(g[0]) + 1


def dial(size_units=2.5):
    im, d, p = pil(size_units, size_units, T3[1])
    n = im.width
    c = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            r = math.hypot(x - c, y - c)
            if r <= c + .2:
                p[x, y] = (W3[1] if r > c - .8 else W3[3]) + (255,)
    for (x, y) in ((1, 2), (2, 1)):
        p[x, y] = T3[1] + (255,)
    p[3, 2] = R3[2] + (255,)
    p[2, 3] = K3[0] + (255,)
    return im


def screen_img(w_units, h_units, on=True, kind="desk"):
    """Tela ciano com janelas: grafico de linha, barras e texto (monitor, terminal, antena, cooler)."""
    im, d, p = pil(w_units, h_units, (16, 40, 52) if on else (22, 26, 32))
    W_, H_ = im.size
    if not on:
        d.line([(1, 1), (4, 1)], fill=(48, 56, 66, 255))
        return im
    hl, mid = Q3[3], Q3[1]
    if W_ < 12 or H_ < 8:                                     # tela pequena: so linhas de dados
        for y in range(0, H_, 2):
            d.line([(0, y), ((y * 5) % max(1, W_ - 1) + 1, y)], fill=Q3[2] + (255,))
        return im
    if kind == "desk":
        d.rectangle([1, 1, W_ // 2 - 1, H_ // 2 - 1], outline=mid + (255,))
        pts = [(2, H_ // 2 - 3), (4, H_ // 2 - 5), (6, H_ // 2 - 4), (8, H_ // 2 - 7), (W_ // 2 - 2, 3)]
        d.line(pts, fill=hl + (255,))
        d.rectangle([1, H_ // 2, W_ // 2 - 1, H_ - 2], outline=mid + (255,))
        for i in range(W_ // 2 - 3):
            h = 1 + (i * 7) % 5
            d.line([(2 + i, H_ - 3), (2 + i, H_ - 3 - h)], fill=Q3[2] + (255,))
        d.rectangle([W_ // 2 + 1, 1, W_ - 2, H_ - 2], outline=mid + (255,))
        for y in range(3, H_ - 6, 2):
            d.line([(W_ // 2 + 3, y), (W_ // 2 + 3 + (y * 5) % 8 + 3, y)], fill=Q3[2] + (255,))
        d.rectangle([W_ - 9, H_ - 7, W_ - 3, H_ - 3], fill=Q3[1] + (255,), outline=hl + (255,))
    elif kind == "net":                                       # rede neural (terminal)
        cx, cy = W_ // 2, H_ // 2
        pts = [(cx - 5, cy - 3), (cx - 5, cy + 3), (cx, cy - 4), (cx, cy), (cx, cy + 4), (cx + 5, cy - 3), (cx + 5, cy + 3)]
        for a in pts[:2]:
            for b in pts[2:5]:
                d.line([a, b], fill=mid + (255,))
        for a in pts[2:5]:
            for b in pts[5:]:
                d.line([a, b], fill=mid + (255,))
        for q in pts:
            p[q[0], q[1]] = hl + (255,)
    elif kind == "stats":                                     # graficos (terminal esquerda)
        d.ellipse([2, 2, 8, 8], outline=hl + (255,))
        for i, h in enumerate((2, 4, 3, 6, 5)):
            d.line([(11 + i * 2, 9), (11 + i * 2, 9 - h)], fill=Q3[2] + (255,))
        d.line([(2, H_ - 3), (6, H_ - 5), (9, H_ - 4), (14, H_ - 7), (W_ - 3, H_ - 8)], fill=hl + (255,))
    return im


# ============================================================================================
# 1. Unidade de Resfriamento
# ============================================================================================
def rack_cooler():
    familia("dados")
    vs = base_views((.5, 15.5), 10)
    f, bk, top, el, er = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]
    slots(f, 1.5, 8, 9.5, 14.5, step=1, glow=False, vertical=True)    # grade de cima
    slots(f, 1.5, 8, 1.5, 7.5, step=1, glow=False, vertical=True)     # grade de baixo
    inset(f, 8.5, 14.5, 1.5, 14.5, 11)
    for v, mirror in ((el, False), (er, True)):                         # laterais: 2 portas, luzes, veneziana
        inset(v, 2, 14, 2, 14, 12)
        pa = 11.5 if mirror else 2.5
        for bb in (10, 3.5):
            v.bevel(pa, pa + 3, bb, bb + 3, T3)
            v.fill(pa + 1, pa + 2, bb + 1, bb + 2, K3[0])
        qa = 3 if mirror else 10
        for bb in (12, 13):
            v.fill(qa, qa + 3, bb, bb + .5, Q3[2])
        for bb in (3, 4, 5, 6):
            v.hline(qa, qa + 3.5, bb, K3[0])
    inset(bk, 1.5, 14.5, 1.5, 14.5, 13)
    fan(bk, 5, 10.5, 3.2)
    slots(bk, 9, 14, 8, 13.5, glow=False)
    slots(bk, 5.5, 10, 2, 7, glow=False, vertical=True)
    bk.fill(11, 14, 2.5, 5.5, K3[1])
    bk.fill(11.5, 13.5, 3, 5, K3[0])
    fan(top, 8, 11, 3)
    slots(top, 2, 7, 2, 7, glow=False, vertical=True)
    slots(top, 9, 14, 2, 7, glow=False, vertical=True)
    top.fill(11, 14, 12, 14, K3[1])

    b = Model(1)
    b.body("painel", (.5, 15.5), (.5, 15.5), (.5, 6.5), mat="T")
    b.part("base", "T", (.5, 15.5), (.5, 4.5), (6.5, 15.5))              # atras do painel: serpentina de cobre e ventoinha
    for k in range(4):
        b.part("serpentina", "W", (2, 14), (5.5 + k * 2.5, 7 + k * 2.5), (8.5, 10), style="pipe")
        b.part("aleta", "S", (2.5 + k * 3.5, 3 + k * 3.5), (4.5, 14.5), (7.5, 13.5), style="plain")
    b.part("coletor", "W", (1, 2.5), (4.5, 15), (8, 10.5), style="pipe")
    b.part("coletor", "W", (13.5, 15), (4.5, 15), (8, 10.5), style="pipe")
    b.part("tampa", "T", (.5, 15.5), (14.5, 15.5), (6.5, 15.5))
    extra = {}
    # barra ciano entre as grades
    b.part("barra", "Q", (2, 7.5), (8, 9), (0, .5), style="glow", emissive=True)
    # display 18C
    im, d, p = pil(5, 3, K3[0])
    digits(p, "18", 0, 0, Q3[3])
    p[7, 0] = Q3[2] + (255,)                                            # grau
    digits(p, "C", 8, 0, Q3[2])
    extra["display"] = im
    raw_box(b, "display", (9, 11, 0), (14, 14, .5), "K", faces={"north": img_face("display", 5, 3)}, emissive=True)
    for i, mat in enumerate(("Q", "Q", "T", "R")):                      # botoes
        b.part("botao", mat, (9 + i * 1.5, 9.5 + i * 1.5), (9.5, 10), (0, .5), style="glow" if mat in "QR" else None,
               emissive=mat in "QR")
    extra["dial"] = dial()
    for a0 in (9, 11.5):                                                # manometros
        raw_box(b, "manometro", (a0, 6.5, 0), (a0 + 2.5, 9, .5), "S", faces={"north": img_face("dial", 2.5, 2.5)})
    b.part("tubo_nivel", "W", (9, 10.5), (1.5, 6), (-.5, .5), style="glass")
    b.part("nivel", "Q", (9.5, 10), (1.5, 4), (0, .5), style="glow", emissive=True)
    # registro de latao com volante vermelho (frente direita) e cano saindo para o lado
    b.part("registro", "B", (11.5, 13.5), (2, 4.5), (-1, .5), style="rivet")
    b.part("volante", "R", (12, 13), (4.5, 5.5), (-.5, 0))
    b.part("cano", "B", (-1, .5), (3, 4), (6, 7), style="pipe")
    b.part("cano", "S", (-1, .5), (11, 12.5), (7, 9), style="pipe")
    b.part("suporte", "K", (15.5, 16), (6, 9), (5, 9), style="hole")
    caps_white(b, lo=0, hi=13, y_lo=0, y_hi=13)
    run("rack_cooler", b, vs, ref("rack_cooler_ref.jpeg"), "rack_cooler", extra=extra,
        extra_props={"active": ["false", "true"]})


# ============================================================================================
# 2. Roteador / Switch
# ============================================================================================
def network_router():
    familia("dados")
    vs = base_views((0, 12.5), 20)
    f, bk, top, el, er = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]
    inset(f, 1, 15, 6.5, 12, 21)
    inset(f, 1, 15, .5, 6, 22)
    for v in (el, er):
        v.bevel(1.5, 10, 4, 12, W3)                                     # placas brancas com veneziana
        for bb in (6, 7, 8, 9, 10):
            v.hline(4, 7.5, bb, T3[1])
        v.bevel(11, 14.5, 7, 12, W3)
        v.bevel(1.5, 14.5, .5, 3, W3)
        v.fill(11.5, 12, 4.5, 5.5, V3[2])
        v.fill(12.5, 13, 4.5, 5.5, Q3[2])
    inset(bk, 1, 15, .5, 12, 23)
    top.fill(0, 16, 0, 16, DARK)
    panel_face(top, .5, 15.5, .5, 15.5, 24, W3)
    top.bevel(4, 11, 7, 12, T3, inset=True)
    for bb in (8, 9, 10, 11):
        top.hline(4.5, 10.5, bb, K3[0])
    for bb in (3, 4, 5):
        top.hline(2.5, 6.5, bb, T3[2])

    b = Model(1)
    b.body("corpo", (.5, 15.5), (0, 12.5), (.5, 15.5), mat="T")
    extra = {}
    for row, yy in enumerate((10, 7.5)):                                # 8 portas com plugue ciano
        for c in range(4):
            x0 = 1.5 + c * 2.5
            b.part("porta", "S", (x0, x0 + 2), (yy, yy + 1.5), (0, .5), style="hole")
            b.part("plugue", "Q", (x0 + .5, x0 + 1.5), (yy + 1, yy + 2), (-.5, .5), style="glow", emissive=True)
            b.part("led", "Q" if (c + row) % 2 else "V", (x0 + .5, x0 + 1.5), (yy - .5, yy), (0, .5), emissive=True)
    for i in range(3):                                                  # LEDs de status a direita
        b.part("status", "V", (12, 12.5), (8 + i * 1.5, 8.5 + i * 1.5), (0, .5), emissive=True)
        b.part("status", "Q", (13, 14), (8 + i * 1.5, 8.5 + i * 1.5), (0, .5), emissive=True)
    for c in range(3):                                                  # 3 portas de baixo com cabo em laco
        x0 = 1.5 + c * 2.5
        b.part("porta", "S", (x0, x0 + 2), (3.5, 5), (0, .5), style="hole")
        b.part("cabo", "Q", (x0 + .5, x0 + 1.5), (1.5, 4.5), (-1, -.5), style="pipe", emissive=True)
        b.part("cabo", "Q", (x0 + .5, x0 + 3), (1, 1.5), (-1, -.5), style="pipe", emissive=True)
    im, d, p = pil(4.5, 2.5, K3[0])                                     # tela de sinal
    for i, h in enumerate((1, 2, 3, 4)):
        d.line([(4 + i * 1, 4), (4 + i * 1, 4 - h)], fill=Q3[2] + (255,))
    d.line([(1, 1), (2, 1)], fill=Q3[3] + (255,))
    extra["sinal"] = im
    raw_box(b, "tela", (9.5, 2.5, 0), (14, 5, .5), "K", faces={"north": img_face("sinal", 4.5, 2.5)}, emissive=True)
    # topo: modulo wi-fi e antenas
    b.part("modulo", "T", (10.5, 14.5), (12.5, 13.5), (11, 14.5), style="rivet")
    for x0 in (11.5, 13):
        b.part("antena", "K", (x0, x0 + 1), (13.5, 21), (12.5, 13.5), style="pipe")
        b.part("ponta", "Q", (x0, x0 + 1), (21, 22), (12.5, 13.5), style="glow", emissive=True)
    b.part("tomada", "K", (2, 4), (12.5, 13), (12, 14))
    run("network_router", b, vs, ref("network_router_ref.jpeg"), "network_router", extra=extra,
        extra_props={"active": ["false", "true"]})


# ============================================================================================
# 3. Antena de Uplink
# ============================================================================================
def uplink_antenna():
    familia("dados")
    vs = base_views((0, 6.5), 30)
    f, bk, top, el, er = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]
    for v, seed in ((f, 31), (bk, 32), (el, 33), (er, 34)):
        v.bevel(2.5, 13.5, 5, 6.5, W3)                                   # faixa branca
        v.fill(3, 13, 5.75, 6, T3[3])
        inset(v, 2.5, 13.5, .5, 4.5, seed)
    for v in (el, er):
        v.bevel(4, 7, 1, 3.5, T3)
        v.fill(5, 6, 1.5, 3, K3[0])
        v.fill(9, 12, 3, 3.5, Q3[2])
        v.fill(9, 12, 1.5, 2, Q3[1])
    bk.bevel(4, 8, 1, 4, T3, inset=True)
    for bb in (1.5, 2.5, 3.5):
        bk.hline(4.5, 7.5, bb, K3[0])
    top.fill(0, 16, 0, 16, DARK)
    panel_face(top, 1, 15, 1, 15, 35)

    b = Model(1)
    extra = {"tela_a": screen_img(4, 2.5, kind="stats"), "tela_b": screen_img(3, 1.5, kind="desk")}
    b.body("base", (1, 15), (0, 6.5), (1, 15), mat="T")
    for x0 in (.5, 13):                                                 # blocos pretos nas quinas
        for z0 in (.5, 13):
            b.part("quina", "K", (x0, x0 + 2.5), (0, 7), (z0, z0 + 2.5), style="rivet")
    raw_box(b, "tela", (3, 1.5, .5), (7, 4, 1), "K", faces={"north": img_face("tela_a", 4, 2.5)}, emissive=True)
    raw_box(b, "tela", (8.5, 2.5, .5), (11.5, 4, 1), "K", faces={"north": img_face("tela_b", 3, 1.5)}, emissive=True)
    for i, mat in enumerate(("Q", "T", "T")):
        b.part("botao", mat, (3 + i * 1, 3.5 + i * 1), (.5, 1), (0, .5), emissive=mat == "Q")
    b.part("porta_rede", "S", (12, 13), (.5, 2.5), (.5, 1), style="hole")
    b.part("cabo", "K", (14.5, 15.5), (0, 5), (7, 8), style="pipe")
    # mesa giratoria, garfo e eixo
    b.part("giratoria", "T", (4, 12), (6.5, 7.5), (4, 12), style="rivet")
    b.part("giratoria", "S", (5, 11), (7.5, 8), (5, 11))
    for x0 in (5, 10):
        b.part("garfo", "W", (x0, x0 + 1), (8, 11.5), (7, 9))
    b.part("eixo", "S", (6, 10), (10, 11), (7.5, 8.5), style="pipe")
    # prato: camadas formando a concha, inclinadas para cima-frente
    rot = ("x", 22.5, (8, 11, 8))
    b.part("prato", "W", (2.5, 13.5), (11, 11.5), (2.5, 13.5), rot=rot)
    b.part("prato_borda", "S", (2, 14), (11.5, 12), (2, 3), rot=rot)
    b.part("prato_borda", "S", (2, 14), (11.5, 12), (13, 14), rot=rot)
    b.part("prato_borda", "S", (2, 3), (11.5, 12), (3, 13), rot=rot)
    b.part("prato_borda", "S", (13, 14), (11.5, 12), (3, 13), rot=rot)
    for (bx, bz) in (((7.5, 8.5), (3, 13)), ((3, 13), (7.5, 8.5))):     # nervuras
        b.part("nervura", "S", bx, (11.5, 12), bz, rot=rot)
    b.part("cubo", "S", (7, 9), (11.5, 12.5), (7, 9), rot=rot)
    b.part("alimentador", "S", (7.5, 8.5), (12.5, 16), (7.5, 8.5), rot=rot)
    b.part("ponta", "Q", (7, 9), (16, 17.5), (7, 9), style="glow", emissive=True, rot=rot)
    for (bx, bz) in (((3, 3.5), (3, 3.5)), ((12.5, 13), (12.5, 13))):    # escoras do alimentador
        b.part("escora", "S", bx, (11.5, 15), bz, rot=rot)
    # prato pequeno e mastro com ponta ciano
    b.part("mastro", "K", (1.5, 2), (7, 9.5), (1.5, 2))
    b.part("prato_mini", "W", (.5, 3), (9.5, 10), (.5, 3), rot=("x", 22.5, (1.75, 9.75, 1.75)))
    b.part("mastro", "K", (14, 14.5), (7, 11), (14, 14.5))
    b.part("ponta_mini", "Q", (13.5, 15), (11, 12), (13.5, 15), style="glow", emissive=True)
    run("uplink_antenna", b, vs, ref("uplink_antenna_ref.jpeg"), "uplink_antenna", extra=extra,
        extra_props={"active": ["false", "true"]})


# ============================================================================================
# 4. Terminal de IA
# ============================================================================================
def ai_terminal():
    familia("dados")
    vs = base_views((0, 15), 40)
    f, bk, top, el, er = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]
    for v, mirror in ((el, False), (er, True)):                         # lateral branca com aletas ciano
        v.fill(0, 16, 0, 16, DARK)
        v.bevel(1, 15, 0, 15, W3)
        a = (2, 9) if mirror else (7, 14)
        v.bevel(a[0], a[1], 9, 13.5, T3, inset=True)
        for k in range(6):
            v.vline(a[0] + 1 + k, 9.5, 13, Q3[2])
        v.fill(a[0] + 1, a[1] - 2, 6.5, 7, Q3[1])
        v.bevel(1, 15, 0, 3, T3)
        cab = (11, 12.5) if mirror else (3.5, 5)
        for c in cab:
            v.vline(c, 0, 6, Q3[2])
    inset(bk, 1.5, 14.5, 1, 14, 41)
    bk.fill(3, 6, 2, 4.5, K3[1])
    bk.fill(4, 5, 3, 3.5, Q3[3])
    slots(bk, 9, 13, 2, 7, glow=False, vertical=True)
    for c in (3.5, 5):
        bk.vline(c, 6, 12, K3[0])
    slots(bk, 9, 13, 8, 12.5, glow=True)
    top.fill(0, 16, 0, 16, DARK)
    panel_face(top, .5, 15.5, .5, 15.5, 42)

    b = Model(1)
    extra = {"telas_l": screen_img(6.5, 4.5, kind="stats"), "telas_r": screen_img(6.5, 4.5, kind="net")}
    # corpo de baixo (mais estreito) com janela do chip
    b.body("corpo_baixo", (2, 14), (0, 8), (2.5, 15.5), mat="T", out=("south", "east", "west"))
    for x0 in (1, 13):
        b.part("coluna", "W", (x0, x0 + 2), (0, 8), (1.5, 15.5), style="rivet")
    im, d, p = pil(8, 6, (14, 40, 50))
    d.rectangle([5, 4, 10, 9], fill=K3[1] + (255,))
    d.rectangle([6, 5, 9, 8], fill=Q3[2] + (255,))
    d.rectangle([7, 6, 8, 7], fill=Q3[4] + (255,))
    for (a, bb, c, dd) in ((0, 6, 5, 6), (10, 6, 15, 6), (7, 0, 7, 4), (7, 9, 7, 11), (2, 2, 6, 5), (13, 10, 9, 8)):
        d.line([(a, bb), (c, dd)], fill=Q3[1] + (255,))
    extra["chip"] = im
    raw_box(b, "janela", (3, 1, 2), (13, 7.5, 2.5), "T", faces={"north": ("tile", "T", None)})
    raw_box(b, "chip", (4, 1.5, 1.5), (12, 7.5, 2), "K", faces={"north": img_face("chip", 8, 6)}, emissive=True)
    # console de cima: tampo, tela dupla inclinada e teclado
    b.body("console", (.5, 15.5), (8, 15), (4.5, 15.5), mat="T", out=("south", "up", "east", "west"))
    b.part("aba", "T", (.5, 15.5), (8, 9.5), (.5, 4.5), style="rivet")
    im, d, p = pil(15, 3.5, T3[1])
    for r in range(3):
        for c in range(13 if r < 2 else 10):
            x, y = 1 + c * 2, 1 + r * 2
            p[x, y] = Q3[3] + (255,)
            p[x, y + 1] = Q3[1] + (255,)
    d.rectangle([24, 1, 27, 5], fill=Q3[1] + (255,))
    extra["teclado"] = im
    raw_box(b, "teclado", (.5, 9.5, .5), (15.5, 10, 4), "T", faces={"up": img_face("teclado", 15, 3.5)}, emissive=True)
    rot = ("x", -22.5, (8, 10, 4.5))
    raw_box(b, "telas", (.5, 10, 4), (15.5, 15, 5), "T")
    b.els[-1]["rot"] = rot
    raw_box(b, "tela_l", (1, 10.5, 3.5), (7.5, 14.5, 4), "K", faces={"north": img_face("telas_l", 6.5, 4)}, emissive=True)
    b.els[-1]["rot"] = rot
    raw_box(b, "tela_r", (8.5, 10.5, 3.5), (15, 14.5, 4), "K", faces={"north": img_face("telas_r", 6.5, 4)}, emissive=True)
    b.els[-1]["rot"] = rot
    # cantos brancos do tampo e o emissor do holograma (centro do bloco, onde o BER desenha)
    for x0 in (.5, 12.5):
        b.part("canto", "W", (x0, x0 + 3), (15, 15.5), (12, 15.5))
    b.part("emissor", "K", (5, 11), (15, 16), (5, 11), style="rivet")
    b.part("emissor_luz", "Q", (6, 10), (16, 16.5), (6, 10), style="glow", emissive=True)
    b.part("alca", "T", (-.5, .5), (9, 13), (9, 13.5), style="pipe")
    run("ai_terminal", b, vs, ref("ai_terminal_ref.jpeg"), "ai_terminal", extra=extra,
        extra_props={"online": ["false", "true"], "training": ["false", "true"]})


# ============================================================================================
# 5. Mesa Modular (pes por lado em grupos; blockstate multipart escrito aqui)
# ============================================================================================
def modular_desk():
    familia("dados")
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
    for v in (vs["front"], vs["back"], vs["end_l"], vs["end_r"]):
        v.bevel(0, 16, 14.5, 16, W3)
    vs["top"].fill(0, 16, 0, 16, W3[2])
    vs["top"].bevel(0, 16, 0, 16, W3)
    vs["top"].grad(0, 16, 0, 16, 1.03, .95)
    # acabamento (area 9): friso embutido, faixa de titanio na borda da frente e passa-cabo no canto de tras
    vs["top"].bevel(1, 15, 1, 15, W3, inset=True)
    vs["top"].fill(1.5, 14.5, 1.5, 14.5, W3[2])
    vs["top"].grad(1.5, 14.5, 1.5, 14.5, 1.04, .96)
    vs["top"].bevel(12, 14.5, 12, 14.5, T3)
    vs["top"].fill(12.5, 14, 12.5, 14, DARK)
    vs["top"].fill(12.75, 13.75, 12.75, 13.75, T3[0])
    for v in (vs["front"], vs["back"], vs["end_l"], vs["end_r"]):
        v.fill(0, 16, 14.5, 15, T3[1])

    b = Model(1)
    b.body("tampo", (0, 16), (14.5, 16), (0, 16), mat="W", out=("north", "south", "east", "west", "up"))
    b.part("bandeja", "S", (3, 13), (12.5, 14.5), (1, 6.5), style="slots")
    b.part("travessa", "T", (2, 14), (13.5, 14.5), (14, 15), style="rivet")
    for side, x0 in (("legs_left", .5), ("legs_right", 14)):      # "esquerda" de quem olha a frente = bx baixo
        b.group = side
        for z0 in (.5, 14):
            b.part("pe", "T", (x0, x0 + 1.5), (0, 14.5), (z0, z0 + 1.5), style="pipe")
            b.part("sapata", "S", (x0, x0 + 1.5), (0, .5), (z0, z0 + 1.5))
        b.part("travessa_lat", "T", (x0 + .5, x0 + 1), (2, 3), (2, 14))
        b.part("travessa_lat", "T", (x0 + .5, x0 + 1), (12.5, 13.5), (2, 14))
        bxm = (x0 + 1.5, x0 + 2) if x0 < 8 else (x0 - .5, x0)
        b.part("mao_francesa", "T", bxm, (7, 13), (1, 1.5), rot=("z", 45 if x0 < 8 else -45, (bxm[0], 13, 1.25)))
        b.group = None
    here = os.path.join(HERE, "modular_desk")
    os.makedirs(here, exist_ok=True)
    export("modular_desk", b, vs, here, ref("modular_desk_ref.jpeg"), render_type="minecraft:cutout",
           extra_props={"left": ["false", "true"], "right": ["false", "true"]})
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    mp = []
    for fdir, y in rot.items():
        r = {"y": y} if y else {}
        mp.append({"when": {"facing": fdir}, "apply": dict({"model": "modtek:block/modular_desk"}, **r)})
        mp.append({"when": {"facing": fdir, "left": "false"}, "apply": dict({"model": "modtek:block/modular_desk_legs_left"}, **r)})
        mp.append({"when": {"facing": fdir, "right": "false"}, "apply": dict({"model": "modtek:block/modular_desk_legs_right"}, **r)})
    write_json(os.path.join(ASSETS, "blockstates", "modular_desk.json"), {"multipart": mp})


# ============================================================================================
# 6. Monitor
# ============================================================================================
def pc_monitor():
    familia("dados")
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
    bk = vs["back"]
    panel_face(bk, 0, 16, 4, 14.5, 61)
    inset(bk, 1.5, 14.5, 5, 13.5, 62)
    for a0, a1 in ((3, 6), (10, 13)):
        for c in range(int(a0 * 2), int(a1 * 2), 1):
            bk.vline(c / 2, 12, 13, K3[0]) if c % 2 == 0 else None
    for bb in (6, 7, 8, 9, 10):
        bk.hline(2, 3, bb, K3[0])
        bk.hline(13, 14, bb, K3[0])
    bk.fill(6.5, 9.5, 7, 11, T3[3])

    b = Model(1)
    extra = {"tela_on": screen_img(14, 8.5, True), "tela_off": screen_img(14, 8.5, False)}
    b.part("base", "T", (4, 12), (0, .5), (6, 11), style="rivet")
    b.part("pescoco", "T", (7, 9), (.5, 5), (9, 10.5))
    b.part("junta", "S", (6.5, 9.5), (5, 7), (8.5, 10), style="rivet")
    b.body("moldura", (0, 16), (4, 14.5), (7.5, 9), mat="T", out=("south", "east", "west", "up"))
    b.part("canto", "S", (0, 2), (12.5, 14.5), (7, 7.5))
    b.part("canto", "S", (14, 16), (12.5, 14.5), (7, 7.5))
    b.part("borda_baixo", "T", (0, 16), (4, 5.5), (7, 7.5))
    for i, mat in enumerate(("T", "T", "V")):
        b.part("led", mat, (12 + i * 1, 12.5 + i * 1), (4.5, 5), (6.5, 7), emissive=mat == "V")
    b.group = "@off"
    raw_box(b, "tela", (1, 5.5, 7), (15, 14, 7.5), "K", faces={"north": img_face("tela_off", 14, 8.5)})
    b.group = "@on"
    raw_box(b, "tela", (1, 5.5, 7), (15, 14, 7.5), "K", faces={"north": img_face("tela_on", 14, 8.5)}, emissive=True)
    b.group = None
    run("pc_monitor", b, vs, ref("pc_monitor_ref.jpeg"), "pc_monitor", extra=extra,
        extra_props={"active": ["false", "true"], "connected": ["false", "true"]}, state_models={"active=true": "on"})


# ============================================================================================
# 7. Teclado e Mouse
# ============================================================================================
def keyboard_and_mouse():
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
    b = Model(1)
    extra = {}
    im, d, p = pil(11, 6, K3[1])
    for r in range(5):
        for c in range(10):
            x, y = 1 + c * 2, 1 + r * 2
            if r == 4 and 3 <= c <= 6:
                continue
            p[x, y] = T3[2] + (255,)
            p[x, y + 1] = Q3[2] + (255,)
    d.rectangle([7, 9, 13, 9], fill=T3[2] + (255,))
    d.line([(7, 10), (13, 10)], fill=Q3[2] + (255,))
    p[1, 1] = Q3[3] + (255,)
    extra["teclas"] = im
    raw_box(b, "teclado", (1, 0, 5), (12, 1, 11), "T", faces={"up": img_face("teclas", 11, 6)}, emissive=True)
    b.part("borda", "S", (.5, 1), (0, 1), (5, 11))
    b.part("borda", "S", (12, 12.5), (0, 1), (5, 11))
    b.part("tecla_esc", "Q", (1.5, 2.5), (1, 1.5), (5.5, 6.5), style="glow", emissive=True)
    b.part("mouse", "K", (12.5, 15), (0, 1), (6.5, 10), style="rivet")
    b.part("mouse_topo", "T", (13, 14.5), (1, 1.5), (7, 9.5))
    b.part("mouse_luz", "Q", (12.5, 13), (.5, 1), (7, 9.5), emissive=True)
    b.part("mouse_luz", "Q", (14.5, 15), (.5, 1), (7, 9.5), emissive=True)
    b.part("cabo", "K", (13.5, 14), (0, .5), (10, 14))
    b.part("cabo", "K", (6, 6.5), (0, .5), (11, 14))
    run("keyboard_and_mouse", b, vs, ref("keyboard_mouse_ref.jpeg"), "keyboard_and_mouse", extra=extra)


# ============================================================================================
# 8. Cabo de Fibra Optica (nucleo + braco; blockstate multipart)
# ============================================================================================
def fiber_optic_cable():
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
    b = Model(1)
    b.part("nucleo", "T", (5.5, 10.5), (5.5, 10.5), (5.5, 10.5), style="rivet")
    b.part("anel", "Q", (5, 11), (7.5, 8.5), (5, 11), style="glow", emissive=True)
    b.group = "arm"
    b.part("fibra", "Q", (7, 9), (7, 9), (0, 5.5), style="pipe", emissive=True)
    b.part("colar", "S", (6.5, 9.5), (6.5, 9.5), (3.5, 5.5), style="ring")
    b.part("ponta", "T", (6.5, 9.5), (6.5, 9.5), (0, .5))
    b.group = None
    here = os.path.join(HERE, "fiber_optic_cable")
    os.makedirs(here, exist_ok=True)
    export("fiber_optic_cable", b, vs, here, None, render_type="minecraft:cutout")
    arms = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
    mp = [{"apply": {"model": "modtek:block/fiber_optic_cable"}}]
    for dname, r in arms.items():
        mp.append({"when": {dname: "true"}, "apply": dict({"model": "modtek:block/fiber_optic_cable_arm"}, **r)})
    write_json(os.path.join(ASSETS, "blockstates", "fiber_optic_cable.json"), {"multipart": mp})
    write_json(os.path.join(ASSETS, "models", "item", "fiber_optic_cable.json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/fiber_optic_cable"}})


# ============================================================================================
# 9. Nucleo de Rede Infinito (criativo): moldura de titanio, vidros e cristal ciano aceso no meio
# ============================================================================================
def infinite_network_core():
    familia("avancada")
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
    b = Model(1)
    extra = {}
    # simbolo de infinito no painel da frente
    im = Image.new("RGBA", (40, 8), K3[0] + (255,))             # 5 px por unidade: infinito nitido
    d = ImageDraw.Draw(im)
    for cx in (14, 26):
        d.ellipse([cx - 6, 1, cx + 6, 7], outline=Q3[2] + (255,))
    d.line([(18, 2), (22, 6)], fill=Q3[4] + (255,))
    d.line([(18, 6), (22, 2)], fill=Q3[4] + (255,))
    d.rectangle([19, 3, 21, 5], fill=K3[0] + (255,))
    d.line([(19, 3), (21, 5)], fill=Q3[4] + (255,))
    d.line([(19, 5), (21, 3)], fill=Q3[4] + (255,))
    for x in (2, 37):
        d.line([(x, 2), (x, 5)], fill=Q3[1] + (255,))
    extra["inf"] = im
    # base e tampo de titanio
    b.part("base", "T", (0, 16), (0, 2), (0, 16), style="rivet")
    b.part("tampo", "T", (0, 16), (14, 16), (0, 16), style="rivet")
    for x0 in (0, 14):                                                  # colunas brancas
        for z0 in (0, 14):
            b.part("coluna", "W", (x0, x0 + 2), (2, 14), (z0, z0 + 2), style="rivet")
    raw_box(b, "painel", (4, .5, -.5), (12, 2, 0), "K", faces={"north": ("img", "inf", (0, 0, 40, 8))}, emissive=True)
    for (bx, bz) in (((2, 14), (.5, 1)), ((2, 14), (15, 15.5)), ((.5, 1), (2, 14)), ((15, 15.5), (2, 14))):
        b.part("vidro", "W", bx, (2, 14), bz, style="glass")
    # cristal flutuante (camadas formando um losango) e aneis
    for (r, y0, y1) in ((1, 4, 5), (2, 5, 6.5), (3, 6.5, 9.5), (2, 9.5, 11), (1, 11, 12)):
        b.part("cristal", "Q", (8 - r, 8 + r), (y0, y1), (8 - r, 8 + r), style="glow", emissive=True)
    for y0 in (3, 12.5):
        b.part("anel", "S", (4, 12), (y0, y0 + .5), (4, 12))
    b.part("suporte", "S", (7.5, 8.5), (2, 4), (7.5, 8.5))
    b.part("suporte", "S", (7.5, 8.5), (12, 14), (7.5, 8.5))
    # antenas no topo e LEDs
    for (x0, z0) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        b.part("antena", "K", (x0, x0 + 1), (16, 17.5), (z0, z0 + 1), style="pipe")
        b.part("ponta", "Q", (x0, x0 + 1), (17.5, 18), (z0, z0 + 1), style="glow", emissive=True)
    b.part("grade", "Q", (5, 11), (16, 16.5), (5, 11), style="glow", emissive=True)
    run("infinite_network_core", b, vs, None, "infinite_network_core", extra=extra,
        extra_props={"active": ["false", "true"]})


BLOCKS = {"rack_cooler": rack_cooler, "network_router": network_router, "uplink_antenna": uplink_antenna,
          "ai_terminal": ai_terminal, "modular_desk": modular_desk, "pc_monitor": pc_monitor,
          "keyboard_and_mouse": keyboard_and_mouse,
          # fiber_optic_cable (4 niveis) agora sai de tools/era3/gerar_cabo_rede.py; a funcao acima ficou so de historico
          "infinite_network_core": infinite_network_core}

if __name__ == "__main__":
    for n in (sys.argv[1:] or list(BLOCKS)):
        BLOCKS[n]()
