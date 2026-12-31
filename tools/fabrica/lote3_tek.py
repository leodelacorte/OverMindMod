"""Terceiro lote de maquinas no tek com cor: oficina e geradores.  Os eixos aqui e nos renderers tem de ser os mesmos.

Uso: python tools/fabrica/lote3_tek.py"""
import os

from lote1_tek import VISTA
from cor_tek import *


def fio(n, tons="LMNNML"):
    """Uma linha de luz de n pixels, forte no meio."""
    n = max(1, round(n))
    return arte("".join("N" if abs(i - (n - 1) / 2) < n * .28 else "M" if abs(i - (n - 1) / 2) < n * .42 else "L" for i in range(n)))


def colunas(x0, z0, x1, z1, y0, y1, k=2):
    return [cx(x, y0, z, x + k, y1, z + k, "654") for x in (x0, x1 - k) for z in (z0, z1 - k)]


def tira(h):
    """Faixa vertical de tres pixels com a luz no meio."""
    return arte("\n".join(["ggg"] + ["gLg"] + ["gMg"] + ["gNg"] * max(1, round(h) - 6) + ["gMg"] + ["gLg"] + ["ggg"]))


EIXO = lambda q, t: "N" if q < .35 else "k" if q < .5 else "S" if q < .85 else "T"                                              # ponta de eixo com o miolo aceso


def torno():
    """Fuso no eixo X em (y 10, z 8); carro e ponta andam em X."""
    familia("metal")
    b = base(5.4)
    b += [pb(0, 5.4, 12.8, 16, 14, 15.8), pb(3.4, 6.2, 12.4, 13.2, 12.6, 13, grafite), cx(3.8, 12.8, 12.1, 12.8, 13.7, 12.9, "N", n=fio(9)), pb(-.2, 14, 11.6, 16.2, 16, 16.1)]
    b += [pb(0, 5.4, 3, 3.2, 14.6, 12.8), pb(-.3, 14.6, 2.7, 3.5, 15.8, 12.8, cinta), pb(-.2, 6.6, 5, .1, 12.6, 11, grade)]
    b += [pb(.5, 7, 2.6, 2.8, 13, 3.1, branca), cx(1.1, 11, 2.4, 2.2, 12, 2.8, "N"), cx(1.1, 8.4, 2.3, 2.2, 9.5, 2.8, "Q")]                          # os botoes
    b += [pb(13.2, 5.4, 4.4, 16, 12.8, 11.8), pb(13, 12.8, 4.1, 16.3, 14, 12.1, cinta), pb(13.9, 7, 4, 15.4, 11, 4.5, branca)]
    for z in (1.8, 4.2):
        b.append(cx(3.4, 5.4, z, 13.4, 6.6, z + 1, "yxw"))
    fuso = cilx(3, 5.2, 10, 8, 4.1, EIXO, "RSQ") + cilx(11.6, 13.4, 10, 8, 2.2, cor_lisa("Q"), "OQW")
    for g in range(4):                                                                                                         # as castanhas que seguram a barra
        a, c = ((1.2, -.8), (-.8, 1.2), (-2.8, -.8), (-.8, -2.8))[g]
        fuso.append(cx(5.2, 10 + a * 1.5, 8 + c * 1.5, 6.4, 10 + a * 1.5 + 1.6, 8 + c * 1.5 + 1.6, "OQW"))
    aco = cor_lisa("y")
    barra = cilx(5, 11.8, 10, 8, 2.3, aco, "zyxxyz")                                                                            # bruta; o renderer pinta com a cor do metal
    peca = cilx(5, 8, 10, 8, 1.9, aco, "zyx") + cilx(8, 10, 10, 8, 1.2, aco, "yxw") + cilx(10, 11.8, 10, 8, 1.7, aco, "zyx")
    carro = [pb(6, 6.6, 1.6, 10.4, 8, 5.4, branca), pb(7, 8, 2.4, 9.4, 10, 4.8, cinta)] + disco(8.2, 7.3, 1, .6, 1.6, cor_lisa("Q"), "QW")
    return {"fixo": b, "spindle": fuso, "barra": barra, "peca": peca, "carriage": carro, "tip": [cx(7.7, 8.8, 4.8, 8.7, 9.8, 6.4, "N")]}


def cortador():
    """A chapa fica em y 7,5..8; o eletrodo em (8, _, 9,5) e a cabeca anda em X."""
    familia("metal")
    b = base(6) + [pb(1.6, 6, 1.6, 14.4, 7, 13.6, grafite), cx(2.4, 7, 2.6, 13.6, 7.5, 12.4, "g", u=arte("\n".join(["oioioioioio"] * 10)))]             # mesa
    for x in (0, 13.6):
        b += [pb(x, 6, 7.6, x + 2.4, 17, 12.4), pb(x - .3, 10.6, 7.3, x + 2.7, 12, 12.7, cinta), pb(x - .3, 6, 7.3, x + 2.7, 7.4, 12.7, cinta)]
    frente = np.concatenate([chapa(17, 1), arte("BCkkkkkkkkkkkkkCD\nDDkLMMNNNNNMMLkDE"), arte("E" * 17)])
    b += [pb(-.3, 16.4, 7.2, 16.3, 20, 12.8, n=frente, s=frente), pb(-.6, 15.6, 6.9, 16.6, 16.6, 13.1, cinta), cx(2.4, 14.8, 9, 13.6, 15.6, 11, "yw")]
    for x in (-.5, 14.6):
        b.append(pb(x, 16.6, 6.9, x + 1.9, 20.4, 13.1, branca))
    b += cilx(4.6, 11.4, 20.6, 10.4, 1.7, cor_lisa("Q"), "OQW") + [pb(6.6, 20, 8.4, 9.4, 22.8, 12.4, branca)]                    # bobina do arco
    placa = [cx(4.5, 7.5, 3.5, 11.5, 8, 11, "x", u=arte("zyyyyyx\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nxwwwwwv"))]
    cab = [pb(5.6, 12.4, 7, 10.4, 15.4, 12, branca), cx(6.6, 13.2, 6.7, 9.4, 14.8, 7.2, "N", n=arte("kMk\nkNk"))]
    cab += cily(8, 9.5, 10.6, 12.4, 2, cor_lisa("Q"), "OQW") + cily(8, 9.5, 9.4, 10.6, 1.3, cor_lisa("y"), "yw")
    return {"fixo": b + console(5.5, .8, -.3), "chapa": placa, "head": cab, "tip": [cx(7.6, 8, 9.1, 8.4, 9.4, 9.9, "NM")]}


METAL = {"m": "ff9a3c", "n": "ffc765", "p": "fff0c0"}
FRIO = {"m": "23262e", "n": "2b2f39", "p": "333844"}


def derrete(quente):
    P.update({k: T.H(v) for k, v in (METAL if quente else FRIO).items()})


derrete(True)


def forno():
    """Dois blocos: o cadinho em x 0..16 e o gabinete em x -16..0. So o metal derretido e laranja vivo: ele diz a temperatura."""
    familia("metal")
    cad = base() + cily(8, 8, 3.4, 13.6, 4.4, cor_lisa("U"), "RSTU")
    for y in (5, 7.9, 10.8):                                                                                                    # as tres bobinas: a peca principal
        cad += cily(8, 8, y, y + 1.9, 6.1, cor_lisa("W"), "OQW") + cily(8, 8, y + .6, y + 1.2, 6.25, cor_lisa("N"), "N")
    cad += cily(8, 8, 13.4, 15.4, 5.4, lambda q, t: "R" if q > .82 else "T" if q > .7 else "g", "RST")
    for x in (.3, 13.5):
        cad += poste(x, 13.4, 3.4, 15.4)
    metal = cily(8, 8, 15.3, 15.45, 3.8, lambda q, t: "m" if q > .75 else "n" if q > .4 else "p", "m")
    gab = mover(base(), (-16, 0, 0)) + [pb(-15.2, 3.4, 1.8, -.8, 13.4, 15.2), pb(-15.5, 13.4, 1.5, -.5, 14.4, 15.5, cinta), pb(-15.7, 14.4, 1.2, -.3, 15.6, 15.7)]
    for x in (-15.6, -2.6):
        for z in (1.4, 13.6):
            gab.append(pb(x, 4, z, x + 2.2, 13.4, z + 2, branca))
    gab.append(pb(-15.6, 5, 5, -15.1, 12, 11.6, grade))
    gab += disco(-8, 8.9, 4.2, .8, 1.9, lambda q, t: "R" if q > .86 else "T" if q > .78 else "k", "RST")                         # mostrador da temperatura
    for k in range(7):
        a = math.radians(-135 + 45 * k)
        gab.append(cx(-8 - math.sin(a) * 2.8 - .3, 8.9 + math.cos(a) * 2.8 - .3, .7, -8 - math.sin(a) * 2.8 + .3, 8.9 + math.cos(a) * 2.8 + .3, .9, "N" if k < 5 else "L"))
    agulha = [cx(-8.3, 8.9, .5, -7.7, 11.4, .8, "Q"), cx(-8.7, 8.2, .4, -7.3, 9.6, .85, "R")]
    canal = [cx(-7, 15.4, 6.6, 4.6, 16.6, 9.4, "RSU", u=arte("SSSSSSSSSSS\nnnnmmmmmmmm\nnnnmmmmmmmm\nTTTTTTTTTTT"))]
    molde = [cx(-13.4, 15.6, 5, -6.6, 16.8, 11, "RSU", u=arte("RSSSSSS\nSmmmmmT\nSmnnnmT\nSmnnnmT\nSmmmmmT\nTTTTTTT"))]
    return {"fixo": cad + gab, "molde": canal + molde, "metal": metal, "agulha": agulha}


def motor():
    """Volante em (8, 6.5) na frente; pistoes em (11.5, 9) e (4.5, 9)."""
    familia("energia")
    b = [pb(0, 0, 3, 16, 2, 16, grafite), pb(.6, 2, 3.6, 15.4, 10.6, 15.4), pb(.2, 10.4, 3.2, 15.8, 12, 15.8, cinta)]
    for x in (0, 13.8):
        for z in (3, 13.8):
            b.append(pb(x - .02, 1.4, z - .02, x + 2.22, 10.4, z + 2.22, branca))
    b += [pb(5.2, 3.7, 2.4, 10.8, 9.3, 3.7, branca)]                                                                            # mancal do volante
    for x in (4.5, 11.5):                                                                                                       # camisas dos pistoes
        b += cily(x, 9, 12, 14.2, 2.9, cor_lisa("S"), "RST") + cily(x, 9, 12.9, 13.4, 3.05, cor_lisa("N"), "N")
    for x in (.2, 15.2):
        b.append(pb(x, 3.6, 6, x + .6, 9, 13, grade))
    b += cily(14, 13.6, 10.4, 17, 1.4, lambda q, t: "k" if q < .6 else "Q", "OQW") + [pb(3, 3.4, 15.2, 13, 9, 15.7, branca, s=arte("RSSSSSSSSS\nSkkkkkSQST\nSkMNNkSSST\nSkkkkkSVST\nTTTTTTTTTU"))]
    vol = anel(8, 6.5, 3.5, 5.1, .4, 2.6, "OQ\nQW", "OQW") + anel(8, 6.5, 3.1, 3.6, .3, 2.2, "NN", "M")
    vol += [cx(4.6, 5.7, .9, 11.4, 7.3, 2.1, "BC"), cx(7.2, 3.1, .95, 8.8, 9.9, 2.05, "BC")] + disco(8, 6.5, 1.5, .1, 2.4, EIXO, "ST")
    pist = lambda x, y: cily(x, 9, y, y + 2, .9, cor_lisa("y"), "zyw") + cily(x, 9, y + 1.8, y + 3.4, 2.3, EIXO, "OQW")
    return {"fixo": b, "volante": vol, "pistao_a": pist(11.5, 14), "pistao_b": pist(4.5, 13)}


def turbina():
    """Tres blocos de altura. O rotor gira em Y no centro: quatro pas brancas com a ponta laranja."""
    familia("energia")
    b = base(3.4) + [pb(1.4, 3.4, 1.4, 14.6, 11, 14.6), pb(1, 11, 1, 15, 12.4, 15, cinta)]
    for x in (1, 12.8):
        for z in (1, 12.8):
            b.append(pb(x, 3.4, z, x + 2.2, 11, z + 2.2, branca))
    for a, c in (((4.4, 4.6, 1), (11.6, 9.8, 1.5)), ((4.4, 4.6, 14.5), (11.6, 9.8, 15))):
        b.append(pb(*a, *c, grafite, n=arte("5555555\n5kkkkk4\n5kNMNk4\n5kMNMk4\n4444444"), s=arte("5555555\n5kkkkk4\n5kNMNk4\n5kMNMk4\n4444444")))
    b += cily(8, 8, 12.4, 14.8, 5, cor_lisa("S"), "RST") + cily(8, 8, 14.8, 15.8, 3.8, cor_lisa("N"), "N") + cily(8, 8, 15.8, 18.4, 2.8, cor_lisa("Q"), "OQW")
    mastro = [cx(7, 18, 7, 9, 45, 9, "RST")]
    rot = []
    for y in (22, 38.4):                                                                                                        # cubos e bracos
        rot += cily(8, 8, y - .6, y + 2, 2.2, cor_lisa("C"), "BND")
        rot += [cx(1.4, y, 7.3, 14.6, y + 1.4, 8.7, "OW"), cx(7.3, y + .02, 1.4, 8.7, y + 1.38, 14.6, "OW")]
    for q in range(4):
        x, z = ((14.2, 8), (8, 1.8), (1.8, 8), (8, 14.2))[q]
        w, p = (.7, 2.3) if q % 2 == 0 else (2.3, .7)
        fora = "enws"[q]
        for y0, y1 in ((19.4, 30.2), (30.2, 41)):
            n, cima = round(y1 - y0), y1 > 40
            linhas = ["RSNST"] * n
            for k in range(3):                                                                                                  # ponta pintada
                linhas[k if cima else n - 1 - k] = "ABCCD"
            liso = arte("\n".join(l.replace("N", "S")[1:4] for l in linhas))
            rot.append(cx(x - w, y0, z - p, x + w, y1, z + p, "S", rot=("y", 22.5), o=(x, 8, z), **{k: T.reparte(liso, 5 if (k in "ns") != (q % 2 == 0) else 1, n) for k in "nsew"}))
            rot[-1]["f"][fora] = arte("\n".join(linhas))
    topo = cily(8, 8, 45, 46.2, 2.2, cor_lisa("Q"), "OQW")
    anemo = [cx(7.2, 46.2, 7.2, 8.8, 47.8, 8.8, "BD"), cx(3.4, 46.8, 7.7, 12.6, 47.2, 8.3, "5"), cx(7.7, 46.82, 3.4, 8.3, 47.18, 12.6, "5")]       # mede o vento
    for x, z in ((3, 8), (13, 8), (8, 3), (8, 13)):
        anemo.append(cx(x - .9, 46.1, z - .9, x + .9, 47.8, z + .9, "RST"))
    return {"base": b, "mastro": mastro, "topo": topo, "rotor": rot, "anemo": anemo}


def peltier():
    """Um sanduiche: lado quente laranja na frente, a placa acesa no meio e o radiador branco com ventoinha atras."""
    familia("energia")
    b = [pb(.4, 0, 0, 15.6, 1.8, 16, grafite), pb(0, 1.8, 6.8, 16, 15.2, 9.2, cinta)]
    for x in (-.1, 15.8):
        b.append(cx(x, 3, 7.5, x + .3, 14, 8.5, "N"))
    b.append(cx(1, 15, 7.5, 15, 15.4, 8.5, "N", u=fio(14)))
    b += [pb(1, 1.8, 2, 15, 14.4, 6.8)]
    for x in (.7, 13.3):
        for y in (1.6, 12.6):
            b.append(pb(x, y, 1.7, x + 2, y + 2, 4, branca))
    b += disco(8, 8, 5.4, .3, 2.4, lambda q, t: "S" if q > .88 else "T" if q > .78 else "k", "RST")                               # entrada quente
    b += disco(8, 8, 3.9, .2, 1, lambda q, t: "L" if q > .8 else "M" if q > .55 else "N" if q > .25 else "Q", "L")
    for x in range(7):                                                                                                          # aletas do lado frio
        b.append(pb(.9 + x * 2.1, 1.8, 9.2, 2.1 + x * 2.1, 14.4, 14.6, branca))
    b += anel(8, 8, 4.4, 6, 14, 15.8, "OQ\nQW", "OQW")
    vent = disco(8, 8, 1.4, 14.8, 15.6, EIXO, "OQ")
    vent += [cx(3.8, 7.1, 15, 12.2, 8.9, 15.3, "BC", rot=("z", 22.5)), cx(7.1, 3.8, 15.03, 8.9, 12.2, 15.33, "BC", rot=("z", 22.5))]
    return {"fixo": b, "fan": vent}


def piezo():
    """Cristal no centro da camara aberta; a placa de impacto (y 14,2) afunda ate 2,5 quando algo cai em cima."""
    familia("energia")
    b = base() + cily(8, 8, 3.4, 4.6, 4.4, cor_lisa("S"), "RST")
    for x in (.5, 13.3):
        for z in (.5, 13.3):
            b.append(pb(x, 3.4, z, x + 2.2, 10.4, z + 2.2))
    for a, c in (((.1, 10.2, .1), (15.9, 11.6, 3)), ((.1, 10.2, 13), (15.9, 11.6, 15.9)), ((.1, 10.2, 3), (3, 11.6, 13)), ((13, 10.2, 3), (15.9, 11.6, 13))):
        b.append(pb(*a, *c, cinta))
    face = arte("NNMM\nNNMM\nNMMM\nNMML\nNMLL\nMLLL")
    cr = [cx(5, 4.4, 5, 11, 9.4, 11, face, rot=("y", 45)), cx(6, 9.4, 6, 10, 10.6, 10, "NM", rot=("y", 45))]
    cr += [cx(2.4, 3.8, 8.6, 5.2, 7.8, 11.4, face, rot=("y", 22.5), o=(3.8, 6, 10)), cx(10.6, 3.8, 3.2, 13, 6.8, 5.6, face, rot=("y", -22.5), o=(11.8, 6, 4.4)),
           cx(3.6, 3.8, 3.4, 5.6, 6, 5.4, face, rot=("y", 45), o=(4.6, 5, 4.4))]
    pl = [pb(.3, 14.2, .3, 15.7, 15.6, 15.7, branca), pb(2.6, 15.6, 2.6, 13.4, 16, 13.4)]
    pl += [cx(4, 16, 4, 12, 16.4, 12, "QW", u=arte("OQQQQQQQ\nQkkkkkkW\nQkMNNMkW\nQkNNNNkW\nQkNNNNkW\nQkMNNMkW\nQkkkkkkW\nWWWWWWWX"))]
    for x in (1.6, 14.4):                                                                                                       # hastes: entram nas colunas quando a placa afunda
        for z in (1.6, 14.4):
            pl += [cx(x - .6, 11.4, z - .6, x + .6, 14.2, z + .6, "xw")]
    return {"fixo": b, "crystal": cr, "plate": pl}


def martelo():
    """A bigorna termina em y 10,9; a cabeca (y 10,9 a 22) sobe 6,5."""
    familia("metal")
    b = base(5) + [pb(2, 5, 2, 14, 8, 14), pb(3, 8, 3, 13, 9.6, 13, cinta), cx(4.4, 9.6, 4.4, 11.6, 10.9, 11.6, "xw", u=arte("zyyyyyx\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nxwwwwwv"))]
    for x in (0, 13.4):
        b += [pb(x, 5, 5.4, x + 2.6, 25.4, 10.6)]
        for y in (8, 16, 23.6):
            b.append(pb(x - .3, y, 5.1, x + 2.9, y + 1.4, 10.9, cinta))
        b.append(cx(x + .9, 10, 5.2, x + 1.7, 15.4, 10.8, "N", n=arte("M\nN\nN\nN\nM"), s=arte("M\nN\nN\nN\nM"), e=None, w=None))
    frente = np.concatenate([chapa(17, 1), arte("BCkkkkkkkkkkkkkCD\nBCkLMMNNNNNMMLkCD\nDDkkkkkkkkkkkkkDE"), arte("E" * 17)])
    b += [pb(-.3, 25, 4.6, 16.3, 29, 11.4, n=frente, s=frente), pb(-.6, 28.4, 4.3, 16.6, 29.6, 11.7, branca)]
    b += cily(8, 8, 29.6, 31.95, 2.8, cor_lisa("Q"), "OQW")                                                                      # a haste sobe por dentro desta capa
    cab = [pb(2.8, 14, 3.6, 13.2, 20.4, 12.4, branca)]
    for z in (3.4, 12.2):
        cab.append(cx(4.6, 15.6, z, 11.4, 18.8, z + .4, "k", n=arte("kkkkkkk\nkMNNNMk\nkkkkkkk"), s=arte("kkkkkkk\nkMNNNMk\nkkkkkkk")))
    for y in (13.4, 19.8):
        cab.append(pb(2.5, y, 3.3, 13.5, y + 1.4, 12.7, cinta))
    cab += [pb(4, 12, 4.4, 12, 13.4, 11.6, grafite), cx(4.6, 10.9, 5, 11.4, 12, 11, "yxw")] + cily(8, 8, 21.2, 25.4, 1.6, cor_lisa("y"), "zyxw")
    return {"fixo": b + console(5.5, .8, -.3), "head": cab}


MAQUINAS = {"cnc_lathe": torno, "arc_cutter": cortador, "induction_furnace": forno, "atomized_engine": motor,
            "wind_turbine": turbina, "peltier_generator": peltier, "piezo_generator": piezo, "resonant_hammer": martelo}

# peca do desenho -> (modelo, quanto andar para cair no bloco dele); o resto vira {id}_{peca}
FORA = {"wind_turbine": {"base": ("_bottom", 0), "mastro": ("_middle", -16), "topo": ("_top", -32), "rotor": ("_middle_rotor", -16), "anemo": ("_top_anemo", -32)}}
ICONE = {"cnc_lathe": .92, "arc_cutter": .8, "atomized_engine": .92, "peltier_generator": .94, "piezo_generator": .94, "resonant_hammer": .6, "wind_turbine": .36, "induction_furnace": .56}


def main():
    atlas, tex = T.Atlas(512), "lote3_tek"
    modelo = lambda pecas: T.modelo(pecas, None, atlas, tex)

    def monta(estado, fazer):
        T.acende(estado)
        return fazer()

    for nome, fazer in MAQUINAS.items():
        derrete(False)
        off, fora = pintavel(monta("off", fazer), "barra", "peca", "chapa"), FORA.get(nome, {})
        destino = lambda k: fora.get(k, ("" if k == "fixo" else "_" + k, 0))
        for k, p in off.items():
            suf, dy = destino(k)
            if nome == "induction_furnace":
                if k == "fixo":                                                              # dois blocos: o gabinete vai para o bloco do lado
                    for lado, dx, es in (("left", 0, [e for e in p if e["a"][0] + e["b"][0] > 0]), ("right", 16, [e for e in p if e["a"][0] + e["b"][0] < 0] + off["molde"])):
                        T.grava(f"models/block/{nome}_{lado}.json", modelo(mover(es, (dx, 0, 0))))
                elif k == "agulha":
                    T.grava(f"models/block/{nome}_right_agulha.json", modelo(mover(p, (16, 0, 0))))
                continue
            if (nome, k) != ("piezo_generator", "crystal"):
                T.grava(f"models/block/{nome}{suf}.json", modelo(mover(p, (0, dy, 0))))
        if nome == "piezo_generator":
            T.grava(f"models/block/{nome}_crystal.json", modelo(off["fixo"] + off["crystal"]))
        for estado in ("on", "erro"):
            for k, p in monta(estado, fazer).items():
                luz, (suf, dy) = T.casca(p, off[k]), destino(k)
                if luz:
                    T.grava(f"models/block/{nome}{'_luz' if k in ('fixo', 'base') else suf}_{estado}.json", modelo(mover(luz, (0, dy, 0))))
        derrete(True)
        if nome == "induction_furnace":                                                      # o metal so aparece quente, por cima do frio
            quente = monta("off", fazer)
            T.grava(f"models/block/{nome}_metal.json", modelo(pintavel(quente, "metal")["metal"]))
            T.grava(f"models/block/{nome}_molde.json", modelo(T.casca(quente["molde"], off["molde"])))
        tudo = [e for k, v in monta("on", fazer).items() if k != "barra" for e in v]
        if nome == "induction_furnace":
            tudo = mover(tudo, (8, 0, 0))
        T.grava(f"models/item/{nome}.json", T.modelo(encolher(tudo, ICONE[nome]), {"display": VISTA, "gui_light": "side"}, atlas, tex))
    GIRO = {"north": 0, "east": 90, "south": 180, "west": 270}

    def estados(nome, props, qual):
        v = {}
        for f, y in GIRO.items():
            for p in props:
                chave = ",".join(sorted([f"facing={f}"] + p.split(",")))
                v[chave] = {"model": f"modtek:block/{nome}{qual(p)}", **({"y": y} if y else {})}
        T.grava(f"blockstates/{nome}.json", {"variants": v})

    estados("induction_furnace", [f"part={p},heat={h}" for p in ("left", "right") for h in range(4)], lambda p: "_left" if "left" in p else "_right")
    estados("wind_turbine", [f"part={p},lit={l}" for p in ("bottom", "middle", "top") for l in ("false", "true")], lambda p: "_" + p.split("=")[1].split(",")[0])
    estados("peltier_generator", ["lit=false", "lit=true"], lambda p: "")
    print("atlas usado ate a linha", atlas.y + atlas.alto)
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))


if __name__ == "__main__":
    main()
