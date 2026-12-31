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


def luz(nivel):
    P.update(zip("*+-", map(H, LUZ[nivel].split())))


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
    for g in (None, 45) if r > 3.5 else (None,):
        rot = dict(rot=("z", g), o=(x, y, 8)) if g else dict(o=(x, y, 8))
        b += [cx(x - c, y - k, zm - .1, x + c, y + k, z1 - .4, "C", n=arte("B"), **rot), cx(x - k, y - c, zm - .13, x + k, y + c, z1 - .4, "C", n=arte("B"), **rot)]
    return b + disco(x, y, max(.6, r * .27), z0 - .1, z1 - .4, cor_lisa("Q"), "OQW")


def ventoinha_lado(y, z, r, x0, x1):
    """A mesma, virada para o vidro (x menor)."""
    return virar(ventoinha(0, 0, r, x0, x1), "x", (0, 0, 0), (0, y, z))


def traseira():
    """Costas iguais nos dois: painel de portas, exaustor e respiro da fonte."""
    return [cx(10, 8.6, 15.9, 13.6, 13.8, 16.2, "S", s=arte("RSSS\nSkkT\nSNNT\nSkkT\nTTTU")), cx(2.4, 3.2, 15.9, 13.6, 5.8, 16.2, "g", s=arte("ihihihihihi\nihihihihihi\nihihihihihi"))] + disco(5.4, 11.2, 2.6, 15.7, 16.2, cor_lisa("k"), "S")


def miolo(x0, z0):
    """O forro escuro de dentro: chao, fundo e parede da placa."""
    return [cx(x0, 2, z0, 14.8, 2.4, 14.8, "ih", u="i"), cx(x0, 2.4, 14.4, 14.8, 14.6, 14.8, "ih"), cx(11.6, 2.4, z0, 14.8, 14.6, 14.4, "ih", w="h")]


def gabinete():
    """O classico: uma ventoinha enorme na frente limpa e janela inteira de um lado."""
    cores_pc()
    b = [pb(.6, 0, .6, 15.4, 1, 15.4, escura), pb(0, 1, 0, 16, 2.2, 16, marfim)]                       # rodape marfim
    b += [pb(0, 2.2, .3, 16, 14.4, 1.6, azul), pb(14.8, 2.2, 1.6, 15.8, 14.4, 15.8, azul), pb(.2, 2.2, 14.8, 14.8, 14.4, 15.8, azul)]
    b += ventoinha(8, 8.3, 5.5, -.9, .7)
    b += [pb(0, 14.4, 0, 16, 15, 16, fio), pb(0, 15, 0, 16, 16, 16, marfim)]
    b += [cx(2, 15.95, 3, 14, 16.03, 13, "i", u=arte("\n".join(("iiiiiiiiiiii", "hhhhhhhhhhhh") * 5)))]                    # respiro rente
    b += [cx(1.4, 15.2, -.15, 3.4, 15.8, .2, "N"), pb(0, 2.2, 14.6, 1, 14.4, 15.8, marfim), pb(0, 2.2, .3, 1, 14.4, 1.7, marfim)]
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
    f, g = vidro_lado(11, 12), vidro_lado(14, 12)
    return {"fixo": b + traseira(), "vidro": [dict(a=(.4, 2.2, .3), b=(11.4, 14.4, .5), f=dict(n=f, s=f), rot=None, o=(8, 8, 8)), dict(a=(.3, 2.2, .5), b=(.5, 14.4, 14.4), f=dict(w=g, e=g), rot=None, o=(8, 8, 8))]}


def teto_ventoinha():
    """A ventoinha grande deitada no teto."""
    b = anelh(8, 8, 5, 5.8, 16, .8, "RST") + cily(8, 8, 15.9, 16.1, 5.1, cor_lisa("k"), "k")
    for g in (None, 45):
        rot = dict(rot=("y", g), o=(8, 8, 8)) if g else {}
        b += [cx(3.2, 16.1, 7.2, 12.8, 16.45, 8.8, "C", u=arte("B"), **rot), cx(7.2, 16.1, 3.2, 8.8, 16.47, 12.8, "C", u=arte("B"), **rot)]
    return b + cily(8, 8, 16.1, 16.9, 1.5, cor_lisa("Q"), "OQW")


def pecas():
    """O que aparece por dentro, em tres andares com folga: CPU e RAM em cima, placa de video no meio, fonte e disco no chao."""
    cores_pc()
    m = {}
    m["mb"] = [cx(13.9, 5.2, 2.4, 14.4, 14, 14, "E", w=arte("DDDDDDDDDDDD\nDEEEEEEEEEED\nDEEEEEEEEEED\nDEEEEEEEEEED\nDEEEEEEEEEED\nDEQQQQQEEEED\nDEEEEEQQQEED\nDEEEEEEEEEED\nDDDDDDDDDDDD")), cx(13.4, 9.2, 2.9, 14, 13.4, 3.5, "g"), cx(13.4, 9.2, 4.9, 14, 13.4, 5.5, "g")]
    for t in (1, 2):                                                               # a tampa da CPU some atras do cooler
        luz(2 * t)
        m[f"cpu_t{t}"] = [cx(13.3, 9.5, 8.5, 14, 13.1, 12.1, "T" if t == 1 else "i", w=arte("OOOO\nOSSO\nOSSO\nOOOO" if t == 1 else "QQQQ\nQ++Q\nQ++Q\nQQQQ"))]
    m["cooler"] = [pb(11, 9, 8, 13.4, 13.6, 12.6, marfim)] + ventoinha_lado(11.3, 10.3, 2.5, 9.6, 11)
    for t in range(1, 6):
        luz(t)
        m[f"ram_t{t}"] = [cx(10.6, 9.2, 2.8, 13.9, 13, 3.6, "CD", w="C"), cx(10.5, 12.6, 2.7, 13.9, 13.5, 3.7, "+", w="+", u="*")]
    for t in range(1, 7):
        luz(t)
        z0, fans = ((7.4, 1), (6, 1), (5, 2), (4, 2), (3, 3), (3, 3))[t - 1]
        b = [pb(8.6, 5, z0, 13.9, 8, 13.8, azul), cx(8.4, 7.5, z0 - .1, 9.4, 8.2, 13.9, "+", w="+", u="*")]
        passo = (13.8 - z0) / fans
        for i in range(fans):
            b += ventoinha_lado(6.2, z0 + passo * (i + .5), 1.4, 8, 9.1)
        m[f"gpu_t{t}"] = b
    for t in range(1, 6):
        luz(t)
        m[f"drive_t{t}"] = [pb(8.6, 2.4, 2.4, 13.9, 4, 6.6, escura), cx(8.5, 3, 2.9, 8.8, 3.5, 6.1, "+")]
    cores_pc()
    m["psu"] = [pb(8.6, 2.4, 7.4, 13.9, 4, 13.8, escura), cx(8.5, 3, 12.4, 8.8, 3.4, 13.3, "Q")]
    m["psu_cables"] = [cx(12.8, 3.8, 14, 13.6, 10, 14.35, "g")]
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
    centro = "hhhhhhhh\nhMMMhhhh\nhhhhhhhh\nhhhhNNhh\nhhhNhhNh\nhhNhhhhN\nNNhhhhhh\nhhhhhhhh\nMMhMhhMh\nhhhhhhhh"
    esq = "hhhh\nhNNh\nhhhh\nhhhh\nhhhh\nhhhh\nNNNN\nhhhh\nhMMh\nhhhh"
    dir_ = "hhhh\nhMMh\nhhhh\nhhhh\nhhhh\nhhhh\nhNNN\nNhhh\nMMMh\nhhhh"
    b += [pb(4, 3.4, 8, 12, 15, 9, marfim), cx(3.96, 4.2, 7.84, 12.04, 14.2, 8.2, "h", n=arte(centro))]
    b += [pb(5.4, 15, 7.4, 10.6, 15.7, 9, escura), cx(5.8, 14.8, 7.5, 10.2, 15.05, 8, "N")]                                     # lampada de leitura
    for s, t in ((1, esq), (-1, dir_)):                                            # quem olha a tela ve x maior a esquerda
        o = (8 + 4 * s, 8, 8)
        x0, x1 = (-.3, 4) if s < 0 else (12, 16.3)
        g = dict(rot=("y", -22.5 * s), o=o)
        u0, u1 = (x0 + .6, x1) if s < 0 else (x0, x1 - .6)
        b += [dict(pb(x0, 3.4, 8, x1, 15, 9, marfim), **g), cx(u0, 4.2, 7.85, u1, 14.2, 8.2, "h", n=arte(t), **g)]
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
    b = [pb(.6, 0, 4.8, 11.2, .9, 11.2, escura), cx(1, .85, 5.2, 10.8, .95, 10.8, "h")]
    for l in range(3):                                                             # l 0 = perto da tela
        for c in range(6):
            if l == 0 and c > 4:
                continue
            x, z = 1.3 + c * 1.6, 9.2 - l * 1.5
            cor_ = "BCD" if (l, c) == (2, 0) else "OQW" if (l, c) == (0, 0) else "RST"
            b.append(cx(x, .9, z, x + 1.25, 1.7, z + 1.15, cor_[1:], u=cor_[0]))
    b += [cx(3.6, .9, 5.35, 8.4, 1.5, 5.95, "ST", u="R")] + cily(10, 9.8, .9, 2.1, 1.05, cor_lisa("Q"), "QW") + cily(10, 9.8, 2.1, 2.3, .7, cor_lisa("O"), "O")
    b += [cx(12, 0, 5, 15.8, .2, 11, "ih", u=arte("iiii\nihhi\nihhi\nihhi\nihhi\niiii"))]
    b += [pb(12.8, .2, 5.9, 15, 1.1, 9.9, marfim), cx(13, 1, 6.1, 14.8, 1.7, 9.5, "ST", u="R"), cx(13.65, 1.2, 8, 14.15, 2, 9.6, "Q"), cx(12.75, .55, 6.4, 15.05, .8, 9.4, "M")]
    return {"fixo": [espelho(e) for e in b]}


def mesa():
    """Tampo marfim de borda fina com tapete liso, uma gaveta rasa e dois pes de coluna unica."""
    cores_pc()
    tapete = arte("\n".join(["i" * 16] + ["h" * 16] * 9 + ["i" * 16]))
    b = [pb(0, 13.8, 0, 16, 14.4, 16, fio), pb(0, 14.4, 0, 16, 16, 16, marfim), cx(0, 15.95, 2.4, 16, 16.03, 13.4, "i", u=tapete)]
    b += [pb(0, 12.6, 4, 16, 13.8, 13, escura), pb(4.4, 11.8, 2, 11.6, 13.8, 11, azul), pb(4, 11.6, 1.4, 12, 13.8, 2.2, marfim), cx(6.8, 12.5, 1, 9.2, 13, 1.5, "QW")]       # gaveta rasa

    def pe(x):
        return [pb(x, 0, 1, x + 2.4, 1.4, 15, escura), pb(x + .2, 1.4, 5.2, x + 2.2, 12.6, 10.8, azul), pb(x - .1, 11.2, 4, x + 2.5, 12.7, 12, marfim)]
    return {"fixo": b, "pe_a": pe(.5), "pe_b": pe(13.1)}


PICKS = {"pc_case_standard": ["mb", "cpu_t1", "cooler", "ram_t3", "gpu_t2", "drive_t2", "psu", "psu_cables"], "pc_case_panoramic": ["mb", "cpu_t2", "cooler", "ram_t4", "gpu_t6", "drive_t5", "psu", "psu_cables"]}
