"""O computador no tek com cor: Gabinete, Gabinete Panoramico, Monitor, Teclado com Mouse e Mesa, mais as pecas que aparecem dentro.

Frente = norte (z 0). O vidro dos gabinetes fica em x 0 (a direita de quem olha a frente) e a placa-mae na parede de x 15.
As pecas sao modelos separados: datacenter/client/PcCaseRenderer desenha so as instaladas; o 2o pente de RAM anda RAM_PASSO em z.
"""
import os

from cor_tek import *
from lote1_tek import VISTA
from mega_tek import aro_ouro, barril
from rede_tek import anelz, placa

RAM_PASSO = 1.8
LUZ = {1: "a8ffc0 4fdc7c 2a8f58", 2: "d4f4ff 48c4ff 2478c0", 3: "fff4b8 ffcf48 c8862a", 4: "ffd8f0 ff74cc b23a8e", 5: "ffd2b0 ff7a3a b8431c", 6: "ffffff e6fbff 9fd8ea"}      # verde, azul, amarelo, rosa, laranja, branco


def luz(nivel):
    P.update(zip("*+-", map(H, LUZ[nivel].split())))


def anelx(x0, x1, y, z, r, R, tons="OQW"):
    return virar(anel(0, 0, r, R, x0, x1, tons[0] + "\n" + tons[1], tons), "x", (0, 0, 0), (0, y, z))


def pas(q, t):
    """Helice de ventoinha vista de frente: miolo claro, cinco pas azuis sobre o fundo escuro."""
    return "O" if q < .2 else "Q" if q < .32 else ("B" if (t * 5 / (2 * math.pi) + q * .5) % 1 < .5 else "k")


def ventoinha_frente(x, y, r, z=0.):
    """Ventoinha virada para a frente: aro branco grosso, cinta e as pas."""
    return anelz(x, y, r - .7, r, z - .5, z + .8, "RST") + disco(x, y, r - .6, z, z + .4, pas, "k") + disco(x, y, r * .28, z - .4, z + .1, cor_lisa("Q"), "OQW")


def ventoinha_lado(y, z, r, x0, x1, tons="RST"):
    """A mesma, virada para o vidro (x menor)."""
    return anelx(x0, x1, y, z, r - .55, r, tons) + cilx(x0 + .5, x1, y, z, r - .5, pas, "k") + cilx(x0 + .1, x0 + .6, y, z, r * .3, cor_lisa("Q"), "OQW")


def traseira(b):
    """Costas iguais nos dois: painel de portas, exaustor e respiro da fonte."""
    b += [cx(9.4, 8.4, 15.9, 14.2, 14, 16.2, "S", s=arte("RSSSS\nSkkTk\nSNNTN\nSkkTk\nSkkTk\nTTTTU")), cx(1.8, 2.6, 15.9, 14.2, 6.4, 16.2, "g", s=grade(12, 4))]
    return b + disco(5.2, 11, 2.8, 15.6, 16.3, pas, "S")


def gabinete():
    """O classico: frente fechada com duas ventoinhas grandes e janela so de um lado."""
    cores_pc()
    b = [pb(.4, .8, .4, 15.6, 2.2, 15.6, grafite)] + [pb(x, 0, z, x + 3, 1.4, z + 3, cinta) for x in (.2, 12.8) for z in (.2, 12.8)]
    b += [pb(.2, 2.2, .2, 15.8, 15, 1.4, placa()), pb(14.8, 2.2, 1.4, 15.8, 15, 15.8, placa()), pb(.2, 2.2, 14.8, 14.8, 15, 15.8, placa())]
    b += ventoinha_frente(9.6, 11.4, 3.1, 0) + ventoinha_frente(9.6, 5.4, 3.1, 0)
    b += [pb(1.2, 3, -.4, 4.6, 14.2, .4, branca), cx(2.1, 11.6, -.7, 3.7, 13.2, -.3, "N"), cx(1.9, 11.4, -.55, 3.9, 13.4, -.35, "k")]          # tira branca com o botao
    b += [cx(2.2, y, -.55, 3.6, y + .8, -.3, t) for y, t in ((9.6, "k"), (8.2, "k"), (6, "M"), (4.8, "Q"))]
    b += [pb(0, 14.8, 0, 16, 16, 16, cinta), pb(.8, 16, .8, 15.2, 17, 15.2, branca)] + [cx(3, 16.9, 3 + i * 2.2, 13, 17.1, 4.2 + i * 2.2, "k") for i in range(5)]
    b += [pb(0, 2.2, z, 1.2, 14.8, z + 1.8, branca) for z in (1.2, 14)] + [pb(-.2, 7.6, z - .2, 1.4, 9.2, z + 2, cinta) for z in (1.2, 14)]
    b += [cx(14.4, 2.2, 1.4, 14.8, 14.8, 14.8, "ih"), cx(1.2, 14.4, 1.6, 14.4, 14.8, 14.6, "h"), cx(1.6, 14.1, 2, 2.4, 14.5, 14, "N"), cx(1.4, 2.2, 1.6, 14.4, 2.4, 14.6, "hg")]
    f = vidro_lado(11, 12)
    return {"fixo": traseira(b), "vidro": [dict(a=(.4, 2.4, 3), b=(.6, 14.8, 14), f=dict(w=f, e=f), rot=None, o=(8, 8, 8))]}


def panoramico():
    """Aquario: vidro na frente e do lado, sem coluna na quina, e a coluna de agua acesa na frente."""
    cores_pc()
    b = [pb(.2, .8, .2, 15.8, 2.4, 15.8, branca)] + cily(3, 3, 0, 1, 2, cor_lisa("Q"), "OQW") + [pb(x, 0, z, x + 3, 1.6, z + 3, cinta) for x, z in ((12.8, .2), (.2, 12.8), (12.8, 12.8))]
    b += [pb(14.8, 2.4, 1.6, 15.8, 14.6, 15.8, placa()), pb(2, 2.4, 14.8, 14.8, 14.6, 15.8, placa()), cx(14.4, 2.4, 1.6, 14.8, 14.6, 14.8, "ih"), cx(1.2, 2.3, 1.2, 14.8, 2.6, 14.8, "ih"), cx(2, 2.4, 14.4, 14.8, 14.6, 14.8, "ih")]
    for x, z in ((13.8, 0), (0, 13.8)):                                            # as duas colunas que sobram
        b += [pb(x, 2.4, z, x + 2.2, 14.6, z + 2.2, branca), pb(x - .3, 7.6, z - .3, x + 2.5, 9.4, z + 2.5, cinta)]
    b += [pb(0, 14.4, 0, 16, 15.4, 16, cinta), pb(.3, 15.4, .3, 15.7, 16.4, 15.7, branca), cx(1.2, 14.1, 1.2, 14.2, 14.5, 2, "N"), cx(1.2, 14.1, 2, 2, 14.5, 13.8, "N")]
    b += cily(8, 8, 16.4, 17.3, 5.6, cor_lisa("B"), "ABC") + cily(8, 8, 17.2, 17.5, 4.8, pas, "k") + cily(8, 8, 17.4, 17.9, 1.5, cor_lisa("Q"), "OQW")
    b += cily(3, 3, 2.4, 4, 1.9, cor_lisa("Q"), "OQW") + cily(3, 3, 12.8, 14.4, 1.9, cor_lisa("Q"), "OQW")               # reservatorio
    b += cily(3, 3, 4, 12.8, 1.15, cor_lisa("M"), "NMM") + cily(3, 3, 7.7, 8.5, 1.45, cor_lisa("Q"), "OQW")
    f, g = vidro_lado(14, 12), vidro_lado(13, 12)
    return {"fixo": traseira(b), "vidro": [dict(a=(1, 2.4, .4), b=(13.8, 14.4, .6), f=dict(n=f, s=f), rot=None, o=(8, 8, 8)), dict(a=(.4, 2.4, 1), b=(.6, 14.4, 13.8), f=dict(w=g, e=g), rot=None, o=(8, 8, 8))]}


def cores_pc():
    familia("eletronica")
    luz(2)


def pecas():
    """O que aparece por dentro. Tudo virado para o vidro (x menor), grande o bastante para ler de longe."""
    cores_pc()
    m = {}
    trilha = arte("CDDDDDDDDDDD\nDDODDDDDODDD\nDDQQQDDDODDD\nDDDDQDDDQQQD\nDCDDQDDDDDQD\nDDDDQQQDDDQD\nDDODDDDDDDDD\nDDQQQQQQDDCD\nDDDDDDDQDDDD\nDCDDDDDQDDOD\nDDDDDDDDDDDE\nEEEEEEEEEEEE")
    m["mb"] = [cx(13.8, 2.8, 2.2, 14.4, 14, 14.2, "D", w=trilha), pb(12.6, 12.6, 6, 13.9, 13.8, 12.4, branca), pb(12.6, 8.8, 12.4, 13.9, 13.8, 14, branca), cx(13, 8.8, 2.6, 13.9, 13.6, 6, "ih"),
               pb(13.2, 7.6, 3, 13.9, 8.4, 13.6, cinta), pb(13, 3, 10, 13.9, 5, 13, placa())]
    for t in (1, 2):                                                               # a tampa da CPU some atras do cooler
        luz(2 * t)
        m[f"cpu_t{t}"] = [cx(13.2, 8.9, 7.3, 13.9, 12.9, 11.3, "D" if t == 1 else "i", w=arte("QOQO\nOSSQ\nQSSO\nOQOQ" if t == 1 else "QOQO\nO*+Q\nQ+-O\nOQOQ"))]
    m["cooler"] = [cx(x, 8.9, 7.3, x + .5, 13, 11.5, "ST") for x in (9.4, 10.4, 11.4, 12.4)] + [cx(9.6, y, z, 13.2, y + .7, z + .7, "Q") for y in (9.6, 11.6) for z in (8, 10.2)]
    m["cooler"] += ventoinha_lado(10.95, 9.4, 2.9, 7.4, 9.2)
    for t in range(1, 6):
        luz(t)
        m[f"ram_t{t}"] = [pb(9.6, 8.6, 2.7, 13.6, 13, 3.8, placa()), cx(9.4, 11.2, 2.6, 13.7, 11.9, 3.9, "S"), cx(9.3, 12.8, 2.6, 13.6, 13.7, 3.9, "+", w="+", u="*")]
    for t in range(1, 7):                                                          # em pe, com as ventoinhas para o vidro
        luz(t)
        n = (1, 2, 2, 2, 3, 3)[t - 1]
        z0 = 7.4 if n == 1 else 4.6
        b = [pb(4.6, 3.2, z0, 7, 8, 14, placa()), pb(4.4, 2.9, z0 - .3, 7.2, 3.7, 14.2, branca), cx(4.4, 7.8, z0, 7.1, 8.4, 14, "+", w="+", u="*"), cx(7, 4.8, z0 + 1, 13.6, 5.6, 13.4, "ih")]
        r = 1.95 if n < 3 else 1.6
        for i in range(n):
            z = (z0 + 14) / 2 if n == 1 else z0 + r + .3 + i * (14 - z0 - 2 * r - .6) / (n - 1)
            b += ventoinha_lado(5.9, z, r, 3.7, 4.7, "RST")
        m[f"gpu_t{t}"] = b
    for t in range(1, 6):
        luz(t)
        m[f"drive_t{t}"] = [pb(8, 2.4, 2.4, 13, 3.8 + .3 * t, 7, placa()), cx(7.8, 2.8, 2.9, 8.1, 3.6, 6.5, "+"), cx(8.8, 2.4, 2.2, 12.2, 4 + .3 * t, 2.5, "ST"), cx(9, 3.7 + .3 * t, 3, 12, 4 + .3 * t, 6.4, "+", u=arte("+++\n+*+\n+-+"))]
    luz(5)
    for e in cily(10.5, 4.7, 5.2, 6.4, 1.2, cor_lisa("+"), "*+-"):
        m["drive_t5"].append(e)
    cores_pc()
    m["psu"] = [pb(8, 2.4, 7.8, 13.6, 4.7, 14.2, grafite, w=arte("5oooooo\noQOQOQi\nggggggg")), cx(7.8, 2.8, 12.4, 8.1, 3.8, 13.4, "N")]
    m["psu_cables"] = [cx(12.4, 4.7, z, 13.2, 8.8, z + .8, c) for z, c in ((8.4, "O"), (9.4, "Q"), (10.4, "O"))] + [cx(7, 4.6, 12.8, 12, 5.3, 13.5, "Q")]
    return m


def montado(caso, picks):
    m = caso()
    p = pecas()
    cores_pc()
    dentro = []
    for g in picks:
        dentro += p[g] + (mover(p[g], (0, 0, RAM_PASSO)) if g.startswith("ram") else [])
    return m["fixo"] + dentro + m["vidro"]


def monitor():
    """Tela curva em tres gomos com moldura branca, barra de luz em cima e pe redondo."""
    cores_pc()
    b = cily(8, 8.6, 0, 1, 4.4, cor_lisa("i"), "hi") + aro_ouro(8, 8.6, 4, .9, .9) + cily(8, 8.6, 1.7, 2.2, 3.4, cor_lisa("S"), "RST")
    b += [pb(6.9, 2, 9.2, 9.1, 9.6, 11, branca), pb(6.6, 4.4, 8.9, 9.4, 5.8, 11.3, cinta), pb(5.2, 6.4, 8.8, 10.8, 11.6, 10.4, placa())]
    tela = ("kkkkkkkk\nkMMMMMMk\nkkkkkkkk\nkNNNkMMk\nkkkkkMkk\nkNNkkMMk\nkkkkkkkk\nkMkMMkMk\nkkkkkkkk", "kkkk\nkNkk\nkMMk\nkkkk\nkMkk\nkMMk\nkkkk\nkNNk\nkkkk", "kkkk\nkMMk\nkkkk\nkNNk\nkNNk\nkkkk\nkMkk\nkMMk\nkkkk")
    b += [pb(4, 3.6, 8, 12, 15, 9, branca), cx(4, 4.8, 7.85, 12, 13.8, 8.2, "k", n=arte(tela[0])), pb(4, 15, 7.6, 12, 16, 9.2, cinta), cx(4.6, 14.6, 7.3, 11.4, 15.1, 8, "N")]
    for s, t in ((-1, tela[1]), (1, tela[2])):                                     # abas viradas para quem usa
        o = (8 + 4 * s, 8, 8)
        x0, x1 = (-.3, 4) if s < 0 else (12, 16.3)
        g = dict(rot=("y", -22.5 * s), o=o)
        u0, u1 = (x0 + .7, x1) if s < 0 else (x0, x1 - .7)
        b += [dict(pb(x0, 3.6, 8, x1, 15, 9, branca), **g), cx(u0, 4.8, 7.85, u1, 13.8, 8.2, "k", n=arte(t), **g)]
        q0, q1 = (x0 - .2, x0 + 1.6) if s < 0 else (x1 - 1.6, x1 + .2)
        b += [dict(pb(q0, y, 7.6, q1, y + 1.7, 9.2, cinta), **g) for y in (3.4, 13.5)]
    return {"fixo": b}


def espelho(e):
    """Troca esquerda e direita (so pecas de giro em pe)."""
    f = dict(e["f"])
    f = {{"e": "w", "w": "e"}.get(k, k): v[:, ::-1] for k, v in f.items()}
    a, b, o = e["a"], e["b"], e.get("o", (8, 8, 8))
    return dict(e, a=(16 - b[0], a[1], a[2]), b=(16 - a[0], b[1], b[2]), o=(16 - o[0], o[1], o[2]), f=f, rot=(e["rot"][0], -e["rot"][1]) if e.get("rot") else None)


def teclado():
    """Teclas grandes e coloridas numa bandeja branca, um botao giratorio e o mouse no tapete."""
    cores_pc()
    b = [pb(.4, 0, 4.4, 11.6, 1, 11.4, grafite), pb(.6, .8, 4.6, 11.4, 1.5, 11.2, branca), pb(.2, .2, 10.8, 11.8, 1.9, 11.7, cinta), cx(.9, 1.5, 4.7, 11.1, 1.65, 4.9, "N")]
    cor_ = ["SSSSSSS", "QSSSSSB", "BSSSSSQ"]
    for l in range(3):                                                             # fileira de tras (perto da tela) primeiro
        for c in range(7):
            if l == 0 and c > 4:
                continue
            t = cor_[l][c]
            x, z = 1 + c * 1.45, 8.9 - l * 1.45
            b.append(cx(x, 1.4, z, x + 1.2, 2.2, z + 1.2, {"S": "TU", "Q": "W", "B": "CD"}[t], u={"S": "R", "Q": "O", "B": "A"}[t]))
    b += [cx(3.4, 1.4, 4.75, 8.6, 2.1, 5.7, "TU", u="R")] + cily(9.9, 9.6, 1.4, 2.9, 1.15, cor_lisa("O"), "OQW")
    b += [cx(12, 0, 4.4, 16, .3, 11.6, "ih", u=arte("BBBB\nBhhB\nBhhB\nBhhB\nBhhB\nBhhB\nBBBB"))]
    b += [pb(12.8, .3, 5.8, 15.2, 1.5, 10.2, branca), pb(13, 1.4, 6.4, 15, 2.2, 9.4, branca), cx(13.7, 1.6, 8.2, 14.3, 2.6, 9.6, "Q"), cx(12.7, .7, 6.4, 15.3, 1, 9.6, "M"), cx(13.7, .4, 10.2, 14.3, .8, 11.8, "i")]
    return {"fixo": [espelho(e) for e in b]}


def mesa(esq=True, dir_=True):
    """Tampo branco de borda laranja com tapete escuro, gaveta azul e pes grossos."""
    cores_pc()
    b = [pb(0, 13.2, 0, 16, 14.6, 16, cinta), pb(0, 14.6, .3, 16, 16, 15.7, branca), cx(0, 15.95, 2, 16, 16.02, 14, "i", u=arte("B" * 16 + "\n" + ("h" * 16 + "\n") * 2 + ("hhhohhhhhhhohhhh\n" + "h" * 16 + "\n") * 3 + ("h" * 16 + "\n") * 2 + "B" * 16)),
         pb(0, 10.6, 11.4, 16, 13.2, 13.6, grafite), cx(0, 12.7, .6, 16, 13.2, 1.2, "N"),
         pb(4.2, 9.8, 1.4, 11.8, 13.2, 11.4, placa()), pb(4.6, 10.2, 1, 11.4, 12.6, 1.6, branca), pb(6.8, 11, .4, 9.2, 11.9, 1.1, cinta)]           # gaveta
    def pe(x):
        return [pb(x, 0, .6, x + 2.6, 1.8, 15.4, grafite), pb(x + .2, 1.8, 2, x + 2.4, 13.2, 5, placa()), pb(x + .2, 1.8, 11, x + 2.4, 13.2, 14, placa()), pb(x - .05, 6.6, 1.7, x + 2.65, 8.2, 5.3, cinta), pb(x - .05, 6.6, 10.7, x + 2.65, 8.2, 14.3, cinta),
                pb(x + .5, 3.4, 5, x + 2.1, 5, 11, branca)]
    return {"fixo": b, "pe_a": pe(.3), "pe_b": pe(13.1)}


PICKS = {"pc_case_standard": ["mb", "cpu_t1", "cooler", "ram_t3", "gpu_t2", "drive_t2", "psu", "psu_cables"], "pc_case_panoramic": ["mb", "cpu_t2", "cooler", "ram_t4", "gpu_t6", "drive_t5", "psu", "psu_cables"]}
