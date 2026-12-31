"""IA e rede no tek com cor: Terminal, Rack, Nobreak, Resfriador, Roteador, Nucleo de Rede, Antena e Camera.

Cada funcao devolve as pecas separadas: "fixo" vai no bloco, o resto e do renderer (core/client/MovingRenderers, AiTerminalRenderer, DatacenterRackRenderer).

Receita das maquinas aprovadas: uma peca redonda grande como estrela, estrutura aberta com colunas grossas, cor forte no corpo, branco e cinta de acento.
Frente = norte (z 0). Presas ao renderer: baias do rack em z 7; eixos da camera (8, 10.6, 8.5) e do prato (8, 15, 8.2); luzes do Nobreak, do Roteador e da camera.
"""
import os

from cor_tek import *
from lote1_tek import VISTA
from mega_tek import aro_ouro, barril
from mega_tek import placa as placa_


ICONE = False                                                                       # no icone nao ha renderer: as luzes dele vao pintadas


def cores(nome):
    familia(nome)
    P.update(zip("*+-", map(H, "f3e6ff b87aff 7a3fd0".split())))
    P.update(zip("$Z&%", map(H, ("4fd67a ff5a5a 1f7a48 e6fbff" if ICONE else "24303a 24303a 24303a 24303a").split())))


def placa():
    f = placa_()
    return lambda w, h: f(max(1, round(w)), max(1, round(h)))


def anelz(x, y, r, R, z0, z1, tons="OQW", face=None):
    """Aro de frente para quem olha, em gomos alternados."""
    return anel(x, y, r, R, z0, z1, face or tons[0] + "\n" + tons[1], tons)


def cristais(x, z, y0, k=1.):
    """O cristal da IA em lascas, o mesmo da Bancada Neural."""
    claro, b = arte("*++\n" * 3 + "++-"), []
    for dx, dz, h, r in ((0, 0, 9, 1.5), (-2.1, -.8, 5, .95), (2.1, -1, 3.8, .95), (1.6, 1.8, 6, .9)):
        a, c, r, y1 = x + dx * k, z + dz * k, r * k, y0 + h * k
        g = dict(rot=("y", 45), o=(a, 8, c))
        b += [cx(a - r, y0, c - r, a + r, y1 - 1.6 * k, c + r, "+", n=claro, w=arte("++-"), e=arte("+--"), **g)]
        b += [cx(a - r * .66, y1 - 1.7 * k, c - r * .66, a + r * .66, y1 - .7 * k, c + r * .66, "*", **g), cx(a - r * .33, y1 - .8 * k, c - r * .33, a + r * .33, y1, c + r * .33, "*", **g)]
    return b


def terminal():
    """A capsula do Nucleo e a estrela: ocupa o bloco todo. Na frente, o console de comando."""
    cores("eletronica")
    c = 9.4
    b = base(3.4) + barril(8, c, 6.3, 3.4, 6.2, placa(), "C") + aro_ouro(8, c, 6.6, 6, 1.6) + cily(8, c, 7.5, 9, 5.9, cor_lisa("S"), "RST")
    b += cily(8, c, 8.9, 9.5, 5, cor_lisa("N"), "N") + cily(8, c, 9.4, 9.9, 3.9, cor_lisa("i"), "hi")
    b += cily(8, c, 20.6, 22.4, 5.7, cor_lisa("S"), "RST") + aro_ouro(8, c, 6, 21, 1) + barril(8, c, 4.6, 22.4, 24.4, placa(), "C") + cily(8, c, 24.4, 25.2, 2.6, cor_lisa("N"), "MN") + cily(8, c, 25.2, 26, 2, cor_lisa("Q"), "OQ")
    for dx in (-1, 1):
        for dz in (-1, 1):                                                         # hastes com gola
            x, z = 8 + dx * 3.9, c + dz * 3.9
            b += [pb(x - .7, 8, z - .7, x + .7, 20.8, z + .7, branca), pb(x - 1.1, 13.6, z - 1.1, x + 1.1, 15.2, z + 1.1, cinta)]
    inc = dict(rot=("x", 22.5), o=(8, 5.6, 2.6))
    monitor = arte("kkkkkkkkkkkk\nkNNNNkkkMkkk\nkkkkkkkMkMkk\nkMMkMMMkkkMk\nkkkkkkkkkkkk")
    teclas = arte("SSSSSSSSSSSS\nSgSgSgSgSgNS\nTTTTTTTTTTTT")
    b += [pb(.8, 3.4, -1, 15.2, 5.4, 4.4, branca), pb(.4, 3.2, -1.3, 2, 5.9, 4.4, cinta), pb(14, 3.2, -1.3, 15.6, 5.9, 4.4, cinta), cx(2.2, 5.4, -.7, 13.8, 5.9, 2, "S", u=teclas)]
    b += [dict(pb(1.6, 5.4, 2.2, 14.4, 11.4, 3.8, grafite), **inc), cx(2.4, 6.1, 1.95, 13.6, 10.7, 2.3, "k", n=monitor, **inc)]
    return {"fixo": b, "cristal": cristais(8, c, 9.8, 1.12), "vidro": oito(8, c, 4.9, 9.4, 20.8, vidro_lado)}


def rack():
    """Porta de vidro na frente, cabos grossos subindo dos lados e duas ventoinhas grandes no teto."""
    cores("eletronica")
    b = base(2.6) + [pb(1.6, 2.6, 13, 14.4, 13.6, 15.2, placa(), n=grade(13, 11))]
    for x in (0, 13.2):                                                            # colunas azuis com cinta
        for z in (0, 13.2):
            b += [pb(x, 2.6, z, x + 2.8, 13.2, z + 2.8), pb(x - .3, 7, z - .3, x + 3.1, 8.6, z + 3.1, cinta)]
    b += [pb(-.2, 13, -.2, 16.2, 14.2, 16.2, cinta), pb(0, 14.2, 0, 16, 16.2, 16, placa())]
    for x in (4.3, 11.7):
        b += cily(x, 8, 16.2, 17.4, 3.5, cor_lisa("S"), "RST") + cily(x, 8, 17.3, 17.5, 2.8, cor_lisa("k"), "k")
    helice = [cx(5.3, 17.55, 7.4, 10.7, 17.8, 8.6, "A"), cx(7.4, 17.55, 5.3, 8.6, 17.8, 10.7, "B")] + cily(8, 8, 17.5, 18, 1, cor_lisa("Q"), "OQ")
    for x in (.5, 13.9):                                                           # feixes de cabo dos lados
        for z, t in ((3.8, "BC"), (6.2, "OQW"), (8.6, "ST"), (11, "BC")):
            b.append(cx(x, 2.8, z, x + 1.6, 13, z + 1.8, t))
        b += [pb(x - .2, 4.4, 3.4, x + 1.8, 5.8, 13, grafite), pb(x - .2, 10, 3.4, x + 1.8, 11.4, 13, grafite)]
    modulos = []                                                                   # uma gaveta por grupo de pecas (placa-mae e CPU, RAM, GPU, disco): aparece quando o jogador instala
    for y, f in ((10.4, "kNNkkkkk$"), (7.8, "kMMMMMkk$"), (5.2, "kNNkkkkk$"), (2.8, "kMMMMkkk$")):
        frente = arte("6666666666\n5" + f + "\n3333333333")
        modulos.append([cx(3, y, 2, 13, y + 2.1, 12.8, "43", n=frente, u="5"), cx(3.2, y + .5, 1.5, 3.8, y + 1.6, 2, "Q"), cx(12.2, y + .5, 1.5, 12.8, y + 1.6, 2, "Q")])
    b.append(cx(2.8, 3, 12.7, 13.2, 13, 13.1, "h", n=arte("\n".join(("hhhhhhhhhh", "gkkgkkgkkg") * 5))))
    for x in (2.3, 13.2):                                                          # paredes escuras por dentro: o vidro mostra fundo, nao o mundo
        b.append(cx(x, 2.8, 2.6, x + .5, 13, 13, "hg"))
    for y in (5.5, 7.8, 10.1):                                                     # prateleiras atras do plano das pecas
        b.append(cx(2.8, y, 7.8, 13.2, y + .3, 13, "54"))
    b += [cx(2.8, 12.6, .6, 13.2, 13, 1.2, "N"), pb(2.8, 2.6, .3, 13.2, 3.2, 1.2, branca)]
    f = vidro_lado(10.4, 9.4)
    porta = [dict(a=(2.8, 3.2, .5), b=(13.2, 12.6, .7), f=dict(n=f, s=f), rot=None, o=(8, 8, 8))]
    b.append(cx(3.2, 5.8, -.1, 3.9, 9.8, .5, "OQW"))
    out = {"fixo": b, "helice": helice, "vidro": porta, **{f"gaveta{i + 1}": m for i, m in enumerate(modulos)}}
    return {"fixo": b + sum(modulos, []), "h1": mover(helice, (-3.7, 0, 0)), "h2": mover(helice, (3.7, 0, 0)), "vidro": porta} if ICONE else out


def nobreak():
    """Duas baterias enormes na frente, ligadas por um barramento de cobre: a carga sobe nos aneis de luz."""
    cores("energia")
    b = base(3) + [pb(.8, 3, 9.4, 15.2, 12.6, 15.4, placa()), pb(.4, 12.4, 9, 15.6, 13.8, 15.8, cinta), pb(1.2, 13.8, 9.8, 14.8, 15, 15, branca)]
    for x in (4.2, 11.8):
        b += cily(x, 5, 3, 4.6, 3.8, cor_lisa("i"), "hi") + barril(x, 5, 3.3, 4.6, 12.4, chapa, "C")
        for i, y in enumerate((5.4, 7.7, 10)):
            aceso = x < 8 or i < 2
            b += cily(x, 5, y, y + 1.3, 3.5, cor_lisa("i"), "hi") + cily(x, 5, y + .35, y + .95, 3.62, cor_lisa("$"), "$" if aceso else "&")
        b += cily(x, 5, 12.2, 13.8, 3.7, cor_lisa("S"), "RST") + cily(x, 5, 13.8, 14.4, 2.4, cor_lisa("Q"), "QW") + cily(x, 5, 14.4, 16.4, 1.2, cor_lisa("U"), "STU")
        b += [pb(x - 1.8, 15.2, 3.6, x + 1.8, 17, 6.6, cinta), cx(x - .6, 15.2, 6.6, x + .6, 16.4, 12.4, "de")]
    b += [cx(5.6, 15.6, 4.4, 10.4, 16.7, 5.8, "ed"), pb(6.8, 15, 3.8, 9.2, 17.6, 6.4, branca), cx(7.4, 16, 3.6, 8.6, 17, 3.9, "$")]
    b += [pb(3.4, 15, 11, 12.6, 16.4, 14, grafite, u=grade(9, 3))]
    for x in (.4, 15):
        b.append(pb(x, 4.6, 10.6, x + .6, 11, 14.4, grade))
    b.append(pb(6.9, 3, .6, 9.1, 8.6, 2.6, branca, n=arte("SSSS\nSkkS\nS&&S\nS$$S\nS$$S\nTTTT")))
    return {"fixo": b} if ICONE else {"fixo": b, "anel": cily(4.2, 5, 5.72, 6.38, 3.68, cor_lisa("R"), "R")}


def resfriador():
    """A ventoinha salta para fora da frente; em cima, o tambor do frio com os canos."""
    cores("quimica")
    b = base(2.4) + [pb(1, 2.4, 4, 15, 13.4, 15, placa()), pb(.6, 13, 3.6, 15.4, 14.4, 15.4, cinta)]
    for x in (0, 13.6):
        b += [pb(x, 2.4, 12.8, x + 2.4, 13.2, 15.4, branca)]
    y = 8.2
    b += anelz(8, y, 5.7, 7.1, .2, 4.2, "OQW") + anelz(8, y, 5, 5.9, -.1, 3.8, "RST") + disco(8, y, 5.2, 2.6, 3.8, cor_lisa("k"), "k")
    pas = []
    for w, h, a in ((9.4, 2.4, 0), (2.4, 9.4, 0), (9.4, 2.4, 45), (9.4, 2.4, -45)):
        pa = chapa(w, h, "ABBCD" if not a else "BCCDE", False)
        pas.append(dict(pb(8 - w / 2, y - h / 2, 1.2 - (.02 if a else 0), 8 + w / 2, y + h / 2, 2, lambda i, j: chapa(i, j, "ABBCD" if not a else "BCCDE", False), n=pa), rot=("z", a) if a else None, o=(8, y, 1)))
    pas += disco(8, y, 2.1, .5, 2.2, cor_lisa("Q"), "OQW") + disco(8, y, 1.3, .1, .6, cor_lisa("R"), "RS")
    for x in (-.2, 15):                                                            # aletas grossas
        for z in (4.8, 7.2, 9.6):
            b.append(cx(x, 3.6, z, x + 1.2, 12.6, z + 1.4, "RST"))
    b += cilx(2.6, 13.4, 17, 9.4, 3, cor_lisa("S"), "RSTU")
    for x in (3.4, 7.2, 11):
        b += cilx(x, x + 1.6, 17, 9.4, 3.3, cor_lisa("Q"), "OQW" if x != 7.2 else "MNM")
    b += cilx(1.6, 2.7, 17, 9.4, 2.2, cor_lisa("C"), "BCD") + cilx(13.3, 14.4, 17, 9.4, 2.2, cor_lisa("C"), "BCD")
    for x in (3.4, 11):
        b.append(pb(x - .2, 14, 6.4, x + 1.8, 15.2, 12.4, grafite))
    b += [cx(.2, 16.2, 8.6, 1.8, 17.8, 10.2, "de"), cx(.2, 11, 8.6, 1.6, 16.4, 10.2, "de")]
    b += [cx(14.2, 16.2, 8.6, 15.8, 17.8, 10.2, "de"), cx(14.4, 11, 8.6, 15.8, 16.4, 10.2, "de")]
    return {"fixo": b, "pas": pas}


def roteador():
    """Uma torre de sinal em degraus no meio, quatro portas grandes e cabos grossos."""
    cores("eletronica")
    b = base(2.6) + [pb(.8, 2.6, 2.4, 15.2, 8.4, 15.2, placa()), pb(.4, 8, 1.8, 15.6, 9.6, 15.6, cinta, u=placa()(15, 14)), pb(1.2, 3, 1.4, 14.8, 7.8, 2.6, grafite)]
    for i, cor_ in enumerate(("BC", "OQW", None, "ST")):
        x = 1.8 + i * 3.2
        b += [pb(x, 3.6, .9, x + 2.8, 6.2, 1.6, branca), cx(x + .5, 4, .7, x + 2.3, 5.8, 1, "k"), cx(x + .4, 6.6, 1.1, x + 1.2, 7.3, 1.5, "%"), cx(x + 1.6, 6.6, 1.1, x + 2.4, 7.3, 1.5, "$" if cor_ else "Z")]
        if cor_:
            b += [cx(x + .6, 4.1, -1, x + 2.2, 5.7, 1, cor_), cx(x + .4, 3.9, -.2, x + 2.4, 5.9, .7, "gh"), cx(x + .6, .2, -1, x + 2.2, 4.2, .4, cor_)]
    c = 9
    b += cily(8, c, 9.6, 11, 5.4, cor_lisa("S"), "RST") + cily(8, c, 11, 11.7, 4.9, cor_lisa("N"), "N") + barril(8, c, 4.3, 11.7, 14.4, placa(), "C") + aro_ouro(8, c, 4.5, 12.4, 1)
    b += cily(8, c, 14.4, 16.6, 1.9, cor_lisa("U"), "TU") + cily(8, c, 16.4, 17.4, 3.6, cor_lisa("S"), "RS") + cily(8, c, 16.8, 17.1, 3.7, cor_lisa("N"), "N") + cily(8, c, 17.4, 18.4, 2.9, cor_lisa("C"), "BC") + cily(8, c, 18.4, 19.4, 1.5, cor_lisa("U"), "TU")
    b += cily(8, c, 19.3, 20.3, 2.7, cor_lisa("S"), "RS") + cily(8, c, 19.7, 20, 2.8, cor_lisa("N"), "N") + cily(8, c, 20.3, 21.2, 1.9, cor_lisa("Q"), "OQ") + cily(8, c, 21.2, 22.8, .9, cor_lisa("N"), "N")
    for x in (.5, 13.1):
        b += [pb(x, 9.6, 12.6, x + 2.4, 12, 15, grafite), pb(x + .3, 12, 12.9, x + 2.1, 20, 14.7), pb(x, 14.6, 12.6, x + 2.4, 16.2, 15, cinta), pb(x, 19.4, 12.6, x + 2.4, 21, 15, branca), cx(x + .6, 21, 13.2, x + 1.8, 21.8, 14.4, "N")]
    for x in (.4, 15):
        b.append(pb(x, 3.6, 5, x + .6, 7.4, 13, grade))
    return {"fixo": b}


def nucleo_rede():
    """Criativo: um sol preso por garras, com dois aros grossos cruzados girando em volta."""
    cores("ciencia")
    b = base(3.4) + barril(8, 8, 6.4, 3.4, 5, placa(), "C") + aro_ouro(8, 8, 6.7, 4.8, 1.2) + cily(8, 8, 6, 6.8, 5, cor_lisa("S"), "RS") + cily(8, 8, 6.7, 7.2, 3.8, lambda q, t: "k" if .55 < q < .8 else "M", "M")
    for x in (.2, 12.8):                                                           # garras em dois lances
        for z in (.2, 12.8):
            dx, dz = (1.2 if x < 8 else -1.2), (1.2 if z < 8 else -1.2)
            b += [pb(x, 3.4, z, x + 3, 9.4, z + 3), pb(x - .3, 6, z - .3, x + 3.3, 7.6, z + 3.3, cinta), pb(x + dx * .4, 9.4, z + dz * .4, x + 3 + dx * .4, 10.8, z + 3 + dz * .4, branca)]
            b += [cx(x + dx + .5, 10.8, z + dz + .5, x + dx + 2.5, 12, z + dz + 2.5, "N")]
    y = 17
    P["B"], P["C"], guarda = H("38b8ee"), H("2486cc"), (P["B"], P["C"])
    face = arte("MNNMM\nNNMMB\nNMMBB\nMMBBB\nMBBBC")
    sol = [cx(8 - a, y - h, 8 - a, 8 + a, y + h, 8 + a, t, rot=("y", 45) if g else None, o=(8, y, 8), **{k: face for k in "nsew"}) for a, h, t, g in ((2.4, 2.4, "N", 1), (3.1, 1.3, "B", 0), (1.6, 3.9, "M", 0), (.8, 4.9, "N", 0))]
    P["B"], P["C"] = guarda
    a1 = anelz(8, y, 7, 8.7, 6.9, 9.1, "OQW")
    fio = anel(8, y, 6.7, 7.05, 7.4, 8.6, "N", "N")
    a2 = virar(anel(0, 0, 5.3, 6.5, -.9, .9, "R\nS", "RST"), "y", (0, 0, 0), (8, y, 8))
    return {"fixo": b, "sol": sol, "aro": a1, "fio": fio, "giro": a2}


def antena_base():
    cores("eletronica")
    b = base(3) + [pb(1.4, 3, 1.4, 14.6, 5.4, 14.6, placa()), pb(4, 3.4, .8, 12, 5.2, 2, grafite, n=arte("kkkkkkkk\nkNkNMkMk"))]
    b += aro_ouro(8, 8, 6.3, 5.4, 1.4) + cily(8, 8, 6.8, 7.6, 5.4, cor_lisa("S"), "RS") + cily(8, 8, 7.5, 7.9, 4.2, cor_lisa("i"), "hi")
    return b


def antena_garfo():
    """Gira junto com o prato: dois bracos grossos com o eixo no alto."""
    b = []
    for x in (1.4, 11.6):
        b += [pb(x, 7.6, 6, x + 3, 14, 10.4), pb(x - .3, 9.4, 5.7, x + 3.3, 11, 10.7, cinta)]
    for x0, x1 in ((.6, 4.8), (11.2, 15.4)):
        b += cilx(x0, x1, 15, 8.2, 2.7, cor_lisa("S"), "RST")
    return b + cilx(.1, .8, 15, 8.2, 1.7, cor_lisa("Q"), "OQW") + cilx(15.2, 15.9, 15, 8.2, 1.7, cor_lisa("Q"), "OQW")


def antena_prato():
    """Prato largo e fundo, aberto para o norte, com o alimentador na ponta de quatro tirantes. Pivo em (8, 15, 8.2)."""
    y = 17
    b = anelz(8, y, 8.6, 10, 2.4, 4.4, "OQW") + anelz(8, y, 6.6, 8.8, 3.6, 5.6, "STU", "S") + anelz(8, y, 4.4, 6.8, 5, 7, "STU", "T")
    b += disco(8, y, 4.6, 6.2, 7.6, cor_lisa("U"), "TUV") + disco(8, y, 2, 5.4, 6.4, cor_lisa("C"), "BCD") + disco(8, y, 3.6, 7.6, 10, cor_lisa("C"), "BCD") + disco(8, y, 2.4, 10, 11.4, cor_lisa("Q"), "OQW")
    for s in (-1, 1):
        g = lambda e: dict(rot=(e, 45 * s if e == "x" else -45 * s), o=(8, y, -1.6))
        b.append(cx(7.6, y if s > 0 else y - 8.6, -2, 8.4, y + 8.6 if s > 0 else y, -1.2, "gh", **g("x")))
        b.append(cx(8 if s > 0 else -.6, y - .4, -2, 16.6 if s > 0 else 8, y + .4, -1.2, "gh", **g("y")))
    b += disco(8, y, 1.9, -2.6, -.8, cor_lisa("C"), "BCD") + disco(8, y, 1.3, -3.2, -2.5, cor_lisa("N"), "MN")
    return b + disco(8, y, 2.2, -1.8, -1.2, cor_lisa("Q"), "OQW")


def camera_base():
    cores("eletronica")
    b = [pb(1.6, 0, 1.6, 14.4, 1.4, 14.4, grafite)]
    for x in (1, 11.8):
        for z in (1, 11.8):
            b.append(pb(x, 0, z, x + 3.2, 2.4, z + 3.2))
    return b + barril(8, 8, 5.4, 1.4, 3, placa(), "C") + aro_ouro(8, 8, 5.7, 2.8, 1.2) + cily(8, 8, 4, 4.8, 4.4, cor_lisa("S"), "RS")


def camera_cabeca():
    """Tubo grosso com lente em degraus, preso num garfo com juntas redondas."""
    y = 10.6
    b, garfo = [], []
    for x in (1.6, 12):
        garfo += [pb(x, 4.8, 6.4, x + 2.4, 10, 10.6), pb(x - .3, 6, 6.1, x + 2.7, 7.4, 10.9, cinta)]
    garfo += cilx(.9, 4.4, y, 8.5, 2.6, cor_lisa("S"), "RST") + cilx(11.6, 15.1, y, 8.5, 2.6, cor_lisa("S"), "RST") + cilx(.4, 1, y, 8.5, 1.5, cor_lisa("Q"), "OQW") + cilx(15, 15.6, y, 8.5, 1.5, cor_lisa("Q"), "OQW")
    b += [pb(4, 7, 3, 12, 14.2, 14.4, placa()), pb(3.7, 6.7, 11.4, 12.3, 14.5, 13, cinta), pb(3.6, 14.2, -1.4, 12.4, 15.6, 14, branca), pb(5, 15.6, 5, 11, 16.6, 12, grade)]
    b += disco(8, y, 3.5, -.2, 3.2, cor_lisa("i"), "ghi") + disco(8, y, 3.7, 1.2, 2.6, cor_lisa("Q"), "OQW") + anelz(8, y, 2.6, 3.5, -.8, .6, "STU")
    b += disco(8, y, 2.7, -.35, .4, cor_lisa("k"), "k") + [cx(6.2, y + .5, -.5, 7.8, y + 1.7, -.3, "N"), cx(7.8, y - 1.5, -.48, 9.6, y - .9, -.3, "M")]     # reflexo de vidro, fora do centro
    b += [cx(10.6, 13, 2.6, 11.6, 14, 3.1, "Z"), pb(5.6, 8.4, 14.2, 10.4, 12.8, 15.4, grafite), cx(7, 9.6, 15.2, 9, 11.6, 16.6, "OQW")]
    return {"garfo": garfo, "cabeca": b}


def antena():
    return {"fixo": antena_base(), "garfo": antena_garfo(), "prato": antena_prato()}


def camera():
    return {"fixo": camera_base(), **camera_cabeca()}


# nome: (desenho, tamanho do icone)
BLOCOS = {"ai_terminal": (terminal, .62), "datacenter_rack": (rack, .9), "datacenter_ups": (nobreak, .9), "rack_cooler": (resfriador, .78), "network_router": (roteador, .7),
          "infinite_network_core": (nucleo_rede, .62), "uplink_antenna": (antena, .58), "security_camera": (camera, .9)}


def inteiro(nome):
    """Tudo montado e com as luzes pintadas: icone e previa."""
    global ICONE
    ICONE = True
    try:
        return sum(BLOCOS[nome][0]().values(), [])
    finally:
        ICONE = False


def main():
    atlas, tex = T.Atlas(512), "rede_tek"
    modelo = lambda pecas, extra=None: T.modelo(pecas, extra, atlas, tex)
    chao = {"parent": "minecraft:block/block"}
    for nome, (fazer, k) in BLOCOS.items():
        T.acende("off")
        off = fazer()
        T.acende("on")
        on = fazer()
        ref = lambda n: "modtek:block/" + n
        aceso = modelo(off["fixo"], chao)
        luz = modelo(T.casca(on["fixo"], off["fixo"]))["elements"]
        for e in luz:                                                              # a luz vai no proprio modelo: sem custo por quadro
            e["forge_data"] = {"block_light": 15, "sky_light": 15}
            for f in e["faces"].values():
                f.pop("tintindex", None)
        T.grava(f"models/block/{nome}.json", modelo(off["fixo"], chao))
        if luz:
            aceso["elements"] += luz
            T.grava(f"models/block/{nome}_on.json", aceso)
        for p, pecas in off.items():
            if p in ("sol", "fio"):
                pecas = on[p]                                                      # sempre acesos
            if p != "fixo":
                T.grava(f"models/block/{nome}_{p}.json", modelo([dict(e, tinta=True) for e in pecas] if p in ("cristal", "anel", "sol", "fio") else pecas))
            if p in ("prato", "cabeca") or p.startswith("gaveta"):
                T.grava(f"models/block/{nome}_{p}_on.json", modelo(T.casca(on[p], pecas)))
        T.grava(f"models/item/{nome}.json", modelo(encolher(inteiro(nome), k), {"display": VISTA, "gui_light": "side", **({"render_type": "minecraft:translucent"} if "vidro" in off else {})}))
        # blockstate: liga = a propriedade que acende o modelo
        liga, resto = {"ai_terminal": ("online", ["training"]), "datacenter_rack": ("powered", ["populated"]), "datacenter_ups": (None, []), "security_camera": (None, [])}.get(nome, ("active", []))
        if liga is None:
            v = {"": {"model": ref(nome)}}
        else:
            v = {}
            for i, lado in enumerate(("north", "east", "south", "west")):
                for a in ("false", "true"):
                    sempre = nome == "infinite_network_core"
                    for t in ("false", "true") if resto else (None,):
                        props = {"facing": lado, liga: a, **({resto[0]: t} if resto else {})}
                        v[",".join(f"{c}={props[c]}" for c in sorted(props))] = {"model": ref(nome + ("_on" if luz and (a == "true" or sempre) else "")), **({"y": 90 * i} if i else {})}
        T.grava(f"blockstates/{nome}.json", {"variants": v})
        print(nome, {p: len(q) for p, q in off.items()}, "luzes", len(luz))
    print("atlas usado ate a linha", atlas.y + atlas.alto)
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))


if __name__ == "__main__":
    main()
