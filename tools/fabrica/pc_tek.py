"""O computador no tek com cor: Gabinete, Gabinete Panoramico, Monitor, Teclado com Mouse e Mesa, mais as pecas que aparecem dentro.

Frente = norte (z 0). O vidro dos gabinetes fica em x 0 (a direita de quem olha a frente) e a placa-mae na parede de x 15.
As pecas sao modelos separados: datacenter/client/PcCaseRenderer desenha so as instaladas; o 2o pente de RAM anda RAM_PASSO em z.
"""
import os

from cor_tek import *
from lote1_tek import VISTA
from mega_tek import aro_ouro, barril
from rede_tek import anelz, placa

RAM_PASSO = 2
LUZ = {1: "a8ffc0 4fdc7c 2a8f58", 2: "d4f4ff 48c4ff 2478c0", 3: "fff4b8 ffcf48 c8862a", 4: "ffd8f0 ff74cc b23a8e", 5: "ffd2b0 ff7a3a b8431c", 6: "ffffff e6fbff 9fd8ea"}      # verde, azul, amarelo, rosa, laranja, branco


LIGADO = True                                                                       # False: tela do monitor apagada
ESCURO = False                                                                      # so para achar os pixels que brilham nas pecas


def luz(nivel):
    P.update(zip("*+-", map(H, ("010203 010204 010205" if ESCURO else LUZ[nivel]).split())))


def cores_pc():
    familia("eletronica")
    luz(2)


def lisa(tons="ABCDE"):
    """Chapa calma: quina viva por fora, um rebaixo e o miolo de uma cor so. Nada de faixas nem rebites."""
    a, b, c, d, e = tons

    def f(w, h):
        w, h = max(1, round(w)), max(1, round(h))
        g = [[c] * w for _ in range(h)]
        for y in range(h):
            for x in range(w):
                if w > 6 and h > 6 and (y == 2 and 1 < x < w - 2 or x == 2 and 1 < y < h - 2):
                    g[y][x] = d                                                    # sombra do rebaixo
                if w > 6 and h > 6 and (y == h - 3 and 2 < x < w - 2 or x == w - 3 and 2 < y < h - 2):
                    g[y][x] = b
                if x == 0:
                    g[y][x] = b
                if x == w - 1:
                    g[y][x] = d
                if y == h - 1:
                    g[y][x] = e if h > 1 else c
                if y == 0:
                    g[y][x] = a
        return arte("\n".join("".join(l) for l in g))
    return f


azul, marfim, escura = lisa(), lisa("RSSTU"), lisa("5oihg")
fio = lambda w, h: arte("\n".join(["Q" * max(1, round(w))] * max(1, round(h))))                                             # a unica linha laranja de cada bloco


def ventoinha(x, y, r, z0, z1, funda_="k"):
    """De frente para z menor: aro marfim, fundo escuro, oito pas em relevo e o miolo laranja."""
    aro = max(.42, r * .16)
    b = anelz(x, y, r - aro, r, z0, z1, "RST") + disco(x, y, r - aro + .1, z1 - .5, z1 - .1, cor_lisa(funda_), funda_)
    c, k, zm = r - aro - .15, max(.3, r * .13), (z0 + z1) / 2
    pas = []
    for g in (None, 45) if r > 3.5 else (None,):
        rot = dict(rot=("z", g), o=(x, y, 8)) if g else dict(o=(x, y, 8))
        pas += [cx(x - c, y - k, zm - .1, x + c, y + k, z1 - .4, "C", n=arte("B"), **rot), cx(x - k, y - c, zm - .13, x + k, y + c, z1 - .4, "C", n=arte("B"), **rot)]
    pas += disco(x, y, max(.6, r * .27), z0 - .1, z1 - .4, cor_lisa("Q"), "OQW")
    return b + [dict(e, gira=True) for e in pas]


def ventoinha_lado(y, z, r, x0, x1):
    """A mesma, virada para o vidro (x menor)."""
    b = ventoinha(0, 0, r, x0, x1)
    return [dict(v, gira=e.get("gira", False)) for v, e in zip(virar(b, "x", (0, 0, 0), (0, y, z)), b)]


def grade_vent(x, y, r, z):
    """Protecao de arame na frente da ventoinha: dois aros finos."""
    return anelz(x, y, r * .72, r * .72 + .22, z, z + .25, "STU") + anelz(x, y, r * .44, r * .44 + .22, z, z + .25, "STU")


def parafusos(pts, z, tons="ST"):
    return [cx(x - .35, y - .35, z, x + .35, y + .35, z + .4, tons, n="R") for x, y in pts]


def ripas(x0, x1, y0, n, z, passo=.9, tons="ih"):
    """Respiro em relevo: ripas deitadas sobre um fundo preto."""
    return [cx(x0, y0, z + .12, x1, y0 + n * passo, z + .3, "k")] + [cx(x0, y0 + i * passo, z, x1, y0 + i * passo + .5, z + .3, tons) for i in range(n)]


def traseira():
    """Costas iguais nos dois: painel de portas, exaustor com grade, placas de encaixe e a fonte com tomada e chave."""
    v = lambda pecas: [dict(e, a=(e["a"][0], e["a"][1], 16.2 - e["b"][2]), b=(e["b"][0], e["b"][1], 16.2 - e["a"][2]), f={{"n": "s", "s": "n"}.get(k, k): t for k, t in e["f"].items()},
                             o=(*e.get("o", (8, 8, 8))[:2], 16.2 - e.get("o", (8, 8, 8))[2])) for e in pecas]
    b = [cx(10.2, 7.8, 0, 13.8, 13.8, .3, "S", n=arte("RSSS\nSkkT\nSNNT\nSkkT\nSQkT\nTTTU"))]
    b += [dict(e, gira=False) for e in ventoinha(5.6, 11, 2.7, -.35, .6)] + parafusos(((3, 13.6), (8.2, 13.6), (3, 8.4), (8.2, 8.4)), -.1)
    b += [cx(3, 6.3 + i * .55, -.1, 9, 6.6 + i * .55, .3, "TU") for i in range(3)]
    b += [pb(2, 2.6, -.1, 14, 5.8, .3, escura)] + ripas(2.8, 8, 3, 3, -.25, .85) + [cx(9.4, 3.2, -.25, 11.6, 5, 0, "S", n=arte("SkS\nkSk")), cx(12.3, 3.6, -.3, 13.2, 4.7, 0, "QW")]
    return v(b)


def miolo(x0, z0):
    """O forro escuro de dentro: chao, fundo e parede da placa."""
    return [cx(x0, 2, z0, 14.8, 2.4, 14.8, "ih", u="i"), cx(x0, 2.4, 14.4, 14.8, 14.6, 14.8, "ih"), cx(11.6, 2.4, z0, 14.8, 14.6, 14.4, "ih", w="h")]


def gabinete():
    """O classico: uma ventoinha enorme na frente limpa e janela inteira de um lado."""
    cores_pc()
    b = [pb(.6, 0, .6, 15.4, 1, 15.4, escura), pb(0, 1, 0, 16, 2.2, 16, marfim)]                       # rodape marfim
    b += [pb(.1, 2.2, .3, 16, 14.4, 1.6, azul), pb(14.8, 2.2, 1.6, 15.8, 14.4, 15.8, azul), pb(.2, 2.2, 14.8, 14.8, 14.4, 15.8, azul)]
    b += ventoinha(8, 8.3, 5.5, -.9, .7)
    b += [pb(0, 14.4, 0, 16, 15, 16, fio), pb(0, 15, 0, 16, 16, 16, marfim)]
    b += grade_vent(8, 8.3, 5.5, -.95) + parafusos(((1.7, 13.4), (14.3, 13.4), (1.7, 3.2), (14.3, 3.2)), 0)
    b += [cx(2.4, 15.9, 3, 13.6, 16.02, 13, "k")] + [cx(2.4, 15.95, 3 + i * 1.25, 13.6, 16.2, 3.7 + i * 1.25, "5o", u="5") for i in range(8)]                    # ripas do teto
    b += [pb(x, 16, 2, x + 1, 16.6, 3.6, escura) for x in (.5, 14.5)] + [pb(x, 16, 12.4, x + 1, 16.6, 14, escura) for x in (.5, 14.5)] + [pb(x + .1, 16.5, 2.4, x + .9, 17.1, 13.6, azul) for x in (.5, 14.5)]        # alcas
    b += [cx(x, 1.35, -.12, x + 1, 1.8, .1, t) for x, t in ((10, "k"), (11.6, "k"), (13.2, "M"))] + [cx(2, 1.35, -.12, 5.4, 1.8, .1, "QW")]                       # portas e etiqueta
    b += [cx(15.7, 4 + i * 1.1, 4, 16, 4.6 + i * 1.1, 12, "BC", e="B") for i in range(3)] + [cx(15.7, 9.4, 6.6, 16, 12.2, 9.4, "S", e=arte("SQS\nQOQ\nSQS"))]       # lado fechado
    b += [cx(-.1, y, z, .2, y + .7, z + .7, "ST", w="R") for y in (3, 13) for z in (.7, 14.9)] + [cx(-.25, 7.4, 14.7, .2, 9.2, 15.3, "QW")]                          # parafusos e trinco da janela
    b += [cx(1.4, 15.2, -.15, 3.4, 15.8, .2, "N"), pb(0, 2.2, 14.6, 1, 14.4, 15.8, marfim), pb(0, 2.2, .25, 1, 14.4, 1.7, marfim)]
    b += miolo(.8, 1.6) + [cx(1.4, 14.1, 2, 2, 14.4, 14.4, "N")]
    f = vidro_lado(13, 12)
    return {"fixo": b + traseira(), "vidro": [dict(a=(.3, 2.2, 1.7), b=(.5, 14.4, 14.6), f=dict(w=f, e=f), rot=None, o=(8, 8, 8))]}


def panoramico():
    """Aquario: vidro de canto a canto, sem coluna na quina, com um fio de luz em volta do chao e do teto."""
    cores_pc()
    b = [pb(.6, 0, .6, 15.4, 1, 15.4, escura), pb(0, 1, 0, 16, 2.2, 16, marfim)]
    b += [pb(14.8, 2.2, 1.4, 15.8, 14.4, 15.8, azul), pb(1.4, 2.2, 14.8, 14.8, 14.4, 15.8, azul)]
    b += [pb(11.4, 2.2, 0, 16, 14.4, 1.5, azul), cx(13.1, 11.2, -.2, 14.5, 12.6, .2, "N"), cx(12.9, 11, -.1, 14.7, 12.8, .1, "k"), pb(13.3, 3.6, -.15, 14.3, 9.4, .2, marfim), pb(0, 2.2, 14.4, 1.5, 14.4, 16, marfim)] + miolo(.9, .9)
    b += [pb(0, 14.4, 0, 16, 15, 16, fio), pb(0, 15, 0, 16, 16, 16, marfim)]
    for y in (2.2, 14):                                                            # luz correndo nas duas bordas de vidro
        b += [cx(.7, y, .7, 11.4, y + .4, 1.1, "N"), cx(.7, y, 1.1, 1.1, y + .4, 14.4, "N")]
    b += teto_ventoinha()
    b += [cx(13.4, y, -.3, 14.2, y + .5, 0, t) for y, t in ((8.4, "k"), (7.4, "k"), (6.4, "k"), (4.4, "QW"))]                                                       # portas no friso
    b += [cx(x, 16, z, x + .8, 16.25, z + .8, "ST", u="R") for x in (.8, 14.4) for z in (.8, 14.4)]
    b += [cx(15.7, 4 + i * 1.1, 4, 16, 4.6 + i * 1.1, 12, "BC", e="B") for i in range(3)] + [cx(15.7, 9.4, 6.6, 16, 12.2, 9.4, "S", e=arte("SQS\nQOQ\nSQS"))]
    b += [cx(-.12, y, .05, 1, y + .9, 1, "ST", w="R", n="S") for y in (2.2, 13.5)] + [cx(-.15, 7.4, 14.7, .2, 9.2, 15.3, "QW")]                                       # presilhas do vidro
    b += [cx(2 + i * 1.6, 1.4, -.1, 2.8 + i * 1.6, 1.8, .1, "M") for i in range(5)]
    f, g = vidro_lado(11, 12), vidro_lado(14, 12)
    return {"fixo": b + traseira(), "vidro": [dict(a=(.4, 2.2, .3), b=(11.4, 14.4, .5), f=dict(n=f, s=f), rot=None, o=(8, 8, 8)), dict(a=(.3, 2.2, .5), b=(.5, 14.4, 14.4), f=dict(w=g, e=g), rot=None, o=(8, 8, 8))]}


def teto_ventoinha():
    """A ventoinha grande deitada no teto."""
    b = anelh(8, 8, 5, 5.8, 16, .8, "RST") + cily(8, 8, 15.9, 16.1, 5.1, cor_lisa("k"), "k")
    pas = cily(8, 8, 16.1, 17, 1.5, cor_lisa("Q"), "OQW")
    for g in (None, 45):
        rot = dict(rot=("y", g), o=(8, 8, 8)) if g else {}
        pas += [cx(3.2, 16.1, 7.2, 12.8, 16.45, 8.8, "C", u=arte("B"), **rot), cx(7.2, 16.1, 3.2, 8.8, 16.47, 12.8, "C", u=arte("B"), **rot)]
    b += [dict(e, gira=True) for e in pas]
    for r_ in (4, 2.5):
        b += anelh(8, 8, r_, r_ + .22, 16.7, .2, "STU")
    return b


def pecas():
    """O que aparece por dentro, em tres andares com folga: CPU e RAM em cima, placa de video no meio, fonte e disco no chao."""
    cores_pc()
    m = {}
    m["mb"] = [cx(13.9, 5.2, 2.4, 14.4, 14, 14, "E", w=arte("DDDDDDDDDDDD\nDEEEEEEEEEED\nDEEEEEEEEEED\nDEEEEEEEEEED\nDEEEEEEEEEED\nDEQQQQQEEEED\nDEEEEEQQQEED\nDEEEEEEEEEED\nDDDDDDDDDDDD")), *[cx(13, 13.3 - .01 * k, 7.6 + k * .8, 14, 14.1, 8.1 + k * .8, "ST") for k in range(7)], cx(13.2, 5.4, 11.2, 14, 7.8, 13.4, "CD", w="B"), cx(13, 6, 11.9, 13.3, 7, 12.7, "M"), *[cx(13.4, 13.3, 2.6 + k * .9, 14, 13.8, 3.1 + k * .9, "Q") for k in range(4)], cx(13.4, 9.2, 2.9, 14, 13.4, 3.5, "g"), cx(13.4, 9.2, 4.9, 14, 13.4, 5.5, "g")]
    for t in (1, 2):                                                               # a tampa da CPU some atras do cooler
        luz(2 * t)
        m[f"cpu_t{t}"] = [cx(13.3, 9.5, 8.5, 14, 13.1, 12.1, "T" if t == 1 else "i", w=arte("OOOO\nOSSO\nOSSO\nOOOO" if t == 1 else "QQQQ\nQ++Q\nQ++Q\nQQQQ"))]
    m["cooler"] = [cx(11 + k * .55, 9.1, 8.1, 11.3 + k * .55, 13.5, 12.5, "ST", u="R") for k in range(4)] + [cx(11, 9.4, 8.4, 13.4, 13.2, 12.2, "k")] + [cx(11.6, 13.4, z, 12.4, 13.9, z + .8, "OQ") for z in (8.8, 9.9, 11)] + ventoinha_lado(11.3, 10.3, 2.5, 9.6, 11)
    for t in range(1, 6):
        luz(t)
        m[f"ram_t{t}"] = [cx(10.6, 9.2, 2.8, 13.9, 13, 3.6, "CD", w="C"), cx(10.5, 12.6, 2.7, 13.9, 13.5, 3.7, "+", w="+", u="*"), cx(10.45, 10.2, 2.75, 13.8, 11.6, 3.65, "S", w="S"), cx(10.4, 9, 2.6, 13.9, 9.4, 3.8, "Q")]
    for t in range(1, 7):
        luz(t)
        z0, fans = ((7.4, 1), (6, 1), (5, 2), (4, 2), (3, 3), (3, 3))[t - 1]
        b = [pb(8.6, 5, z0, 13.9, 8, 13.8, azul), cx(8.4, 7.5, z0 - .1, 9.4, 8.2, 13.9, "+", w="+", u="*")]
        b += [cx(10.4 + k * 1.1, 7.95, z0 + .8, 10.9 + k * 1.1, 8.12, 12.4, "B", u="B") for k in range(3)]                                                           # nervuras da tampa
        b += [cx(9, 4.7, z0 + .3, 13.8, 5.1, 13.6, "ih"), cx(8.4, 5, 13.5, 13.9, 8, 14.1, "TU"), cx(11, 8, 12.6, 12.8, 8.6, 13.4, "k")]                              # base, espelho e tomada
        passo = (13.8 - z0) / fans
        for i in range(fans):
            b += ventoinha_lado(6.2, z0 + passo * (i + .5), 1.4, 8, 9.1)
        m[f"gpu_t{t}"] = b
    for t in range(1, 6):
        luz(t)
        m[f"drive_t{t}"] = [pb(8.6, 2.4, 2.4, 13.9, 4, 6.6, escura), cx(8.45, 3.3, 2.9, 8.8, 3.6, 5, "+"), cx(8.45, 2.8, 5.4, 8.8, 3.6, 6.2, "S"), cx(9.6, 3.9, 3, 12.6, 4.1, 6, "S", u=arte("RSSS\nSQQS\nSSST"))]
    cores_pc()
    m["psu"] = [pb(8.6, 2.4, 7.4, 13.9, 4, 13.8, escura), cx(8.45, 2.9, 12.5, 8.8, 3.5, 13.3, "Q")] + [cx(8.45, 2.8, 8 + k * .8, 8.8, 3.6, 8.4 + k * .8, "k") for k in range(5)]
    m["psu_cables"] = [cx(12.8, 3.8, 14, 13.6, 10, 14.35, "g")] + [cx(11.1 + k * .55, 8.5, 12.8, 11.5 + k * .55, 8.9, 14.3, "QW") for k in range(3)] + [cx(11.1 + k * .55, 3.8, 13.95, 11.5 + k * .55, 8.9, 14.35, "QW") for k in range(3)]
    return {k: mover(v, (-2.8, 0, 0)) for k, v in m.items()}


def montado(caso, picks):
    m = caso()
    p = pecas()
    cores_pc()
    dentro = []
    for g in picks:
        dentro += p[g] + (mover(p[g], (0, 0, RAM_PASSO)) if g.startswith("ram") else [])
    return m["fixo"] + dentro + m["vidro"]


def monitor():
    """Tela curva em tres gomos, borda fina e uma imagem so correndo pelos tres. O pe redondo tem a linha laranja."""
    cores_pc()
    b = cily(8, 9, 0, .8, 4.2, cor_lisa("i"), "hi") + aro_ouro(8, 9, 3.9, .8, .5) + cily(8, 9, 1.3, 1.8, 3.7, cor_lisa("S"), "RST")
    b += [pb(7, 1.8, 9.4, 9, 9, 10.8, marfim), pb(5, 6.6, 8.9, 11, 12, 10, azul)]
    centro = "iiiiiiii\nhMMMhhhh\nhhhhNNhh\nhhhNCCNh\nhhNCDDCN\nNNCDDDDC\nhhhhhhhh\nhhhhhhhh\nhQhMhMhh\nhhhhhhhh"
    esq = "iiiN\nhhhh\nhNNh\nhCCh\nhhhh\nNNNN\nhhhh\nhhhh\nhMhM\nhhhh"
    dir_ = "iiiQ\nhhhh\nhMMh\nhhhh\nhhNN\nNNCC\nhhhh\nhhhh\nhMMh\nhhhh"
    if not LIGADO:
        centro, esq, dir_ = ("\n".join([("i" if y == 0 else "h") * w for y in range(10)]) for w in (8, 4, 4))
    b += [pb(4, 3.4, 8, 12, 15, 9, marfim), cx(3.96, 4.2, 7.84, 12.04, 14.2, 8.2, "h", n=arte(centro))]
    b += [pb(5.4, 15, 7.4, 10.6, 15.7, 9, escura), cx(5.8, 14.8, 7.5, 10.2, 15.05, 8, "N"), cx(7.6, 15.2, 7.2, 8.4, 15.6, 7.5, "k", n="N")]                                     # lampada de leitura
    b += [cx(6.6, 3.55, 7.85, 9.4, 3.95, 8.1, "TU", n="T"), cx(10.4, 3.6, 7.8, 11.2, 3.95, 8.1, "N"), cx(9.8, 3.6, 7.8, 10.1, 3.95, 8.1, "Q")]                   # botoes na borda
    b += [cx(5.6, 9.6 + k * .7, 9.9, 10.4, 10 + k * .7, 10.2, "k") for k in range(3)]                             # costas: respiro
    b += [cx(5.4 + k * 1.3, 7, 9.9, 6.2 + k * 1.3, 7.7, 10.2, "kM"[k % 2]) for k in range(2)] + [cx(9, 7, 9.9, 10.6, 7.8, 10.15, "S")]
    b += cilx(6.7, 9.3, 8.4, 10.6, 1, cor_lisa("Q"), "OQW") + [pb(6.8, 4, 9.2, 9.2, 4.9, 11, azul), cx(7.7, 1.8, 10.8, 8.3, 7.4, 11.2, "ih"), cx(7.5, 5.4, 10.7, 8.5, 6, 11.4, "QW")]  # dobradica, gola e cabo
    b += [cx(7.2, 1.75, 6, 8.8, 1.95, 7, "N")]                                       # toque no pe
    for s, t in ((1, esq), (-1, dir_)):                                            # quem olha a tela ve x maior a esquerda
        o = (8 + 4 * s, 8, 8)
        x0, x1 = (-.3, 4) if s < 0 else (12, 16.3)
        g = dict(rot=("y", -22.5 * s), o=o)
        u0, u1 = (x0 + .6, x1) if s < 0 else (x0, x1 - .6)
        b += [dict(pb(x0, 3.4, 8, x1, 15, 9, marfim), **g), *[cx((x0 + x1) / 2 - .9, 6 + k * 1.1, 8.9, (x0 + x1) / 2 + .9, 6.5 + k * 1.1, 9.12, "TU", **g) for k in range(3)], cx(u0, 4.2, 7.85, u1, 14.2, 8.2, "h", n=arte(t), **g)]
    return {"fixo": b}


def espelho(e):
    """Troca esquerda e direita (so pecas de giro em pe)."""
    f = dict(e["f"])
    f = {{"e": "w", "w": "e"}.get(k, k): v[:, ::-1] for k, v in f.items()}
    a, b, o = e["a"], e["b"], e.get("o", (8, 8, 8))
    return dict(e, a=(16 - b[0], a[1], a[2]), b=(16 - a[0], b[1], b[2]), o=(16 - o[0], o[1], o[2]), f=f, rot=(e["rot"][0], -e["rot"][1]) if e.get("rot") else None)


def teclado():
    """Bandeja baixa e teclas marfim com respiro entre elas; so o Enter e o botao giratorio tem cor. Mouse arredondado no tapete."""
    cores_pc()
    b = [pb(.6, 0, 4.8, 11.2, .9, 11.6, escura), cx(1, .85, 5.1, 10.8, .95, 11.2, "h"), cx(.55, .35, 5.4, 11.25, .6, 11, "M")]
    b += [cx(1, 0, 3.1, 10.8, .7, 4.7, "CD", u="C"), cx(1.3, .65, 3.4, 10.5, .8, 4.4, "D")]                                       # apoio dos pulsos
    for l in range(4):                                                             # l 0 = perto da tela
        for c in range(8):
            if l == 0 and c > 5 or (l, c) == (2, 1):
                continue
            x, z = 1.15 + c * 1.2, 10 - l * 1.15
            larga = (l, c) == (2, 0)                                               # Enter
            cor_ = "BCD" if larga else "OQW" if (l, c) in ((0, 5), (3, 7)) else "STU" if l == 0 or c in (0, 7) else "RST"
            b.append(cx(x, .9, z, x + (2.2 if larga else 1), 1.6, z + .95, cor_[1:], u=cor_[0]))
    b += [cx(3.55, .9, 5.3, 8.15, 1.5, 6.15, "ST", u="R")] + [cx(x, .9, 5.3, x + 1, 1.5, 6.15, "TU", u="S") for x in (1.15, 2.35, 8.35, 9.55)]
    b += cily(9.9, 10.4, .9, 1.9, .95, cor_lisa("Q"), "QW") + cily(9.9, 10.4, 1.9, 2.1, .6, cor_lisa("O"), "O") + [cx(8.3, .95, 10.7, 8.6, 1.1, 11, "N")]
    b += [cx(5, .2, 11.6, 5.8, .8, 12.4, "QW")] + [cx(5.1, .2, 12.4 + k * .7, 5.7, .7 + .2 * (k % 2), 12.9 + k * .7, "OQ") for k in range(5)]                          # cabo espiral
    b += [cx(12, 0, 5, 15.8, .2, 11, "ih", u=arte("iiii\nihhi\nihhi\nihhi\nihhi\niiii"))]
    b += [pb(12.8, .2, 5.9, 15, 1.1, 9.9, marfim), cx(13, 1, 6.1, 14.8, 1.7, 9.5, "ST", u="R"), cx(13.6, 1.2, 8.5, 14.2, 2, 9.4, "QW", u="O"), cx(12.75, .55, 6.4, 15.05, .8, 9.4, "M"), cx(13.8, 1.15, 8.2, 14, 1.75, 9.95, "g"), cx(14.7, .95, 7.2, 15.1, 1.25, 7.9, "ih"), cx(14.7, .95, 8.1, 15.1, 1.25, 8.8, "ih"), cx(13.7, .2, 9.9, 14.1, .6, 13, "ih"), cx(13.2, .9, 5.8, 14.6, 1.1, 6.2, "T")]
    return {"fixo": [espelho(e) for e in b]}


def mesa():
    """Tampo marfim de borda fina com tapete liso, uma gaveta rasa e dois pes de coluna unica."""
    cores_pc()
    tapete = arte("\n".join(["i" * 16] + ["h" * 16] * 9 + ["i" * 16]))
    b = [pb(0, 13.8, 0, 16, 14.4, 16, fio), pb(0, 14.4, 0, 16, 16, 16, marfim), cx(0, 15.95, 2.4, 16, 16.03, 13.4, "i", u=tapete)]
    b += [pb(0, 12.6, 4, 16, 13.8, 13, escura), pb(4.4, 11.8, 2, 11.6, 13.8, 11, azul), pb(4, 11.6, 1.4, 12, 13.8, 2.2, marfim), cx(6.8, 12.5, 1, 9.2, 13, 1.5, "QW")]       # gaveta rasa
    b += [cx(4.4, 12, 1.25, 11.6, 13.5, 1.5, "ST", n=arte("RSSSSSS\nSTTTTTT"))] + [cx(x, 13, 1.1, x + .5, 13.4, 1.4, "U") for x in (4.7, 10.8)]
    b += cily(12.8, 14.6, 15.9, 16.12, 1.1, cor_lisa("S"), "ST") + cily(12.8, 14.6, 16.05, 16.15, .7, cor_lisa("k"), "k")                                             # passa-fio
    b += [pb(2, 15.95, 14.1, 8.6, 16.3, 15.4, escura)] + [cx(2.5 + k * 1.5, 16.2, 14.4, 3.5 + k * 1.5, 16.36, 15.1, "S", u=t) for k, t in enumerate("SSMQ")]          # regua de tomadas
    b += [cx(k * 2 + .6, 16, 2.7, k * 2 + 1.4, 16.05, 2.9, "C") for k in range(8)] + [cx(k * 2 + .6, 16, 12.9, k * 2 + 1.4, 16.05, 13.1, "C") for k in range(8)]     # costura do tapete
    b += [pb(0, 10.8, 13.2, 16, 11.4, 15, escura), cx(0, 11.4, 13.5, 16, 12, 14, "QW"), cx(0, 11.4, 14.2, 16, 11.9, 14.7, "BC")]                                      # calha dos cabos

    def pe(x):
        return [pb(x, 0, 1, x + 2.4, 1.4, 15, escura), pb(x + .2, 1.4, 5.2, x + 2.2, 12.6, 10.8, azul), pb(x - .1, 11.2, 4, x + 2.5, 12.7, 12, marfim), pb(x - .1, 5.6, 4.9, x + 2.5, 6.4, 11.1, marfim), cx(x + .6, 6.4, 5.1, x + 1.8, 11.2, 5.3, "h"), cx(x + .9, 7, 5, x + 1.5, 10.6, 5.2, "M"),
                cx(x + .3, 1.35, 1.6, x + 2.1, 1.7, 3, "ST"), cx(x + .3, 1.35, 13, x + 2.1, 1.7, 14.4, "ST"), cx(x + .1, -.01, .8, x + 2.3, .5, 2, "QW"), cx(x + .1, -.01, 14, x + 2.3, .5, 15.2, "QW")]
    return {"fixo": b, "pe_a": pe(.5), "pe_b": pe(13.1)}


PICKS = {"pc_case_standard": ["mb", "cpu_t1", "cooler", "ram_t3", "gpu_t2", "drive_t2", "psu", "psu_cables"], "pc_case_panoramic": ["mb", "cpu_t2", "cooler", "ram_t4", "gpu_t6", "drive_t5", "psu", "psu_cables"]}


NA_MAO = {"firstperson_righthand": {"rotation": [0, 45, 0], "scale": [.45] * 3}, "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [.38] * 3},
          "ground": {"translation": [0, 3, 0], "scale": [.35] * 3}, "fixed": {"rotation": [0, 90, 0], "scale": [.8] * 3}, "head": {"translation": [0, 12, 0], "scale": [.8] * 3}}


def main():
    global LIGADO, ESCURO
    atlas, tex = T.Atlas(512), "pc_tek"
    modelo = lambda pecas_, extra=None: T.modelo(pecas_, extra, atlas, tex)
    chao = {"parent": "minecraft:block/block"}
    ref = lambda n: "modtek:block/" + n
    parado, gira = (lambda b: [e for e in b if not e.get("gira")]), (lambda b: [e for e in b if e.get("gira")])

    def aceso(on, off):
        """O bloco parado mais as luzes com brilho proprio, no mesmo modelo: sem custo por quadro."""
        m = modelo(off, chao)
        luzes = modelo(T.casca(on, off))["elements"]
        for e in luzes:
            e["forge_data"] = {"block_light": 15, "sky_light": 15}
            for f in e["faces"].values():
                f.pop("tintindex", None)
        m["elements"] += luzes
        return m

    def nos_dois(fazer):
        global LIGADO
        T.acende("off")
        LIGADO = False
        off = fazer()
        T.acende("on")
        LIGADO = True
        return off, fazer()

    def icone(nome, b, k, vidro=False):
        T.grava(f"models/item/{nome}.json", modelo(encolher(b, k), {"display": VISTA, "gui_light": "side", **({"render_type": "minecraft:translucent"} if vidro else {})}))

    for nome, fazer in (("pc_case_standard", gabinete), ("pc_case_panoramic", panoramico)):
        off, on = nos_dois(fazer)
        T.grava(f"models/block/{nome}.json", modelo(parado(off["fixo"]), chao))
        T.grava(f"models/block/{nome}_on.json", aceso(parado(on["fixo"]), parado(off["fixo"])))
        T.grava(f"models/block/{nome}_pas.json", modelo([e for e in gira(off["fixo"]) if (e["b"][2] < 14 if nome == "pc_case_standard" else e["a"][1] > 15)]))
        T.grava(f"models/block/{nome}_vidro.json", modelo(off["vidro"]))
        icone(nome, montado(fazer, PICKS[nome]), .88, True)
        v = {}
        for i, lado in enumerate(("north", "east", "south", "west")):
            for cheio in ("false", "true"):
                for a in ("false", "true"):
                    v[f"facing={lado},populated={cheio},powered={a}"] = {"model": ref(nome + ("_on" if a == "true" else "")), **({"y": 90 * i} if i else {})}
        T.grava(f"blockstates/{nome}.json", {"variants": v})

    off, on = nos_dois(pecas)
    ESCURO = True
    T.acende("off")
    escuras = pecas()
    ESCURO = False
    T.acende("on")
    for g in on:
        fixo, luzes = off[g], T.casca(on[g], escuras[g])
        T.grava(f"models/block/pc_peca_{g}.json", modelo([e for e in fixo if g != "cooler" or not e.get("gira")]))
        if g == "cooler":
            T.grava("models/block/pc_peca_cooler_pas.json", modelo(gira(fixo)))
        if luzes:
            T.grava(f"models/block/pc_peca_{g}_luz.json", modelo(luzes))
        if g != "psu_cables":                                                      # na mao e no chao: a peca centrada e maior
            lo, hi = [min(e["a"][i] for e in on[g]) for i in range(3)], [max(e["b"][i] for e in on[g]) for i in range(3)]
            m = mover(on[g], tuple(8 - (a + b) / 2 for a, b in zip(lo, hi)))
            T.grava(f"models/block/pc_mao_{g}.json", modelo(encolher(m, 13 / max(b - a for a, b in zip(lo, hi)), (8, 8, 8))))
    print("pecas com luz:", [g for g in on if T.casca(on[g], escuras[g])])

    off, on = nos_dois(monitor)
    T.grava("models/block/pc_monitor.json", modelo(off["fixo"], chao))
    T.grava("models/block/pc_monitor_on.json", aceso(on["fixo"], off["fixo"]))
    icone("pc_monitor", on["fixo"], .9)
    v = {}
    for i, lado in enumerate(("north", "east", "south", "west")):
        for a in ("false", "true"):
            for c in ("false", "true"):
                v[f"active={a},connected={c},facing={lado}"] = {"model": ref("pc_monitor" + ("_on" if a == "true" else "")), **({"y": 90 * i} if i else {})}
    T.grava("blockstates/pc_monitor.json", {"variants": v})

    off, on = nos_dois(teclado)                                                    # sempre acesos: nao tem estado
    T.grava("models/block/keyboard_and_mouse.json", aceso(on["fixo"], off["fixo"]))
    icone("keyboard_and_mouse", mover(on["fixo"], (0, 4, 0)), 1)

    off, on = nos_dois(mesa)
    T.grava("models/block/modular_desk.json", aceso(on["fixo"], off["fixo"]))
    T.grava("models/block/modular_desk_legs_left.json", aceso(on["pe_b"], off["pe_b"]))                      # "esquerda" do bloco = x maior
    T.grava("models/block/modular_desk_legs_right.json", aceso(on["pe_a"], off["pe_a"]))
    icone("modular_desk", sum(on.values(), []), .88)
    print("atlas usado ate a linha", atlas.y + atlas.alto)
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))


if __name__ == "__main__":
    main()
