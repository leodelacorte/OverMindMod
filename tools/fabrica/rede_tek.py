"""IA e rede no tek com cor: Terminal, Rack, Nobreak, Resfriador, Roteador, Nucleo de Rede, Antena e Camera. Desenho, ainda fora do jogo.

Frente = norte (z 0). Medidas presas ao jogo: baias do rack em x 2.6..13.4, y 3..15, z 7; a camera gira em (8, 8, 8) e a antena em x 8, z 8.
"""
from cor_tek import *

VERDE, VERMELHO, ROXO = "42c86a", "ff5a5a", dict(zip("*+-", ("f3e6ff", "b87aff", "7a3fd0")))


def cores(nome):
    familia(nome)
    P.update({"$": H(VERDE), "Z": H(VERMELHO), **{k: H(v) for k, v in ROXO.items()}})


def vidro(x0, y0, z0, x1, y1, z1, faces="ns"):
    d = {k: vidro_lado(x1 - x0 if k in "ns" else z1 - z0, y1 - y0) for k in faces}
    return [dict(a=(x0, y0, z0), b=(x1, y1, z1), f=d, rot=None, o=(8, 8, 8))]


def terminal():
    """Mesa de comando com a capsula do Nucleo encaixada em cima: o mesmo cristal montado na Bancada Neural."""
    cores("eletronica")
    b = base(3) + [pb(1.6, 3, 3, 14.4, 9, 14.4), pb(1.2, 7.6, 2.6, 14.8, 8.6, 14.8, cinta)]
    for x in (.4, 13):
        b += [pb(x, 3, 3.6, x + 2.6, 13, 14.6, branca)]
    b += [pb(4.6, 3.6, 2.4, 11.4, 7.2, 3.2, grade)]
    # teclado que avanca e a tela inclinada
    teclas = arte("SSSSSSSSSSSS\nSgSgSgSgSgNS\nSSSSSSSSSSSS\nSgSgSgSgSgSS\nTTTTTTTTTTTT")
    b += [pb(1.4, 8.6, -.4, 14.6, 9.6, 5, branca, u=teclas), pb(2.4, 7.4, .6, 13.6, 8.7, 4.6, grafite)]
    inc = dict(rot=("x", 22.5), o=(8, 9.4, 4.6))
    monitor = arte("kkkkkkkkkkk\nkNNNNkkkMkk\nkkkkkkkMkMk\nkMMkMMMkkMk\nkkkkkkkkkkk")
    b += [dict(pb(1.8, 9.4, 4.4, 14.2, 16, 6.4, grafite), **inc), cx(2.5, 10, 4.2, 13.5, 15.4, 4.6, "k", n=monitor, **inc)]
    # berco da capsula
    b += [pb(2.4, 9, 7.6, 13.6, 13, 14.2), pb(2, 12.4, 7.2, 14, 13.4, 14.6, cinta)]
    c = 10.8
    b += cily(8, c, 13.4, 14.6, 3.5, cor_lisa("i"), "hi") + cily(8, c, 14.6, 15.6, 3.1, cor_lisa("S"), "ST") + cily(8, c, 15.5, 16, 2.4, cor_lisa("N"), "N")
    b += cily(8, c, 22, 23, 3.1, cor_lisa("S"), "ST") + cily(8, c, 22.3, 22.8, 3.3, cor_lisa("Q"), "Q") + cily(8, c, 23, 23.7, 2, cor_lisa("i"), "hi") + cily(8, c, 23.6, 24, 1, cor_lisa("N"), "N")
    for dx in (-1, 1):
        for dz in (-1, 1):
            b.append(pb(8 + dx * 2.2 - .35, 15.6, c + dz * 2.2 - .35, 8 + dx * 2.2 + .35, 22.1, c + dz * 2.2 + .35, branca))
    claro = arte("*++\n" * 3 + "++-")
    for x, z, y1, r in ((8, c, 21.4, 1), (6.9, c - .7, 19, .6), (9.2, c - .4, 18.2, .6)):
        g = dict(rot=("y", 45), o=(x, 8, z))
        b += [cx(x - r, 16, z - r, x + r, y1 - .9, z + r, "+", n=claro, e=arte("+--"), **g), cx(x - r * .55, y1 - .9, z - r * .55, x + r * .55, y1, z + r * .55, "*", **g)]
    return b + oito(8, c, 2.75, 15.7, 22, vidro_lado)


def rack():
    """Armario de servidor: quadro branco, porta de vidro e as laterais com respiro."""
    cores("eletronica")
    b = [pb(0, 0, 0, 16, 2, 16, grafite), pb(.6, 2, .6, 15.4, 2.8, 15.4, cinta), pb(0, 14.6, 0, 16, 16, 16, branca), pb(2, 16, 3, 14, 16.8, 14, grafite, u=grade(12, 11))]
    for x in (0, 13.6):
        for z in (0, 13.6):
            b += [pb(x, 2, z, x + 2.4, 14.7, z + 2.4, branca), pb(x - .2, 7.4, z - .2, x + 2.6, 8.8, z + 2.6, cinta)]
    b += [pb(.4, 2.8, 2.4, 1.6, 14.6, 13.6, e=grade(11.2, 11.8), w=grade(11.2, 11.8)), pb(14.4, 2.8, 2.4, 15.6, 14.6, 13.6, e=grade(11.2, 11.8), w=grade(11.2, 11.8)), pb(2.4, 2.8, 13.4, 13.6, 14.6, 15, grafite)]
    # as baias (no jogo entram as pecas de verdade do jogador)
    for y, f in ((11.6, "NkMMMkkk$"), (9, "$kNNkNNkk"), (6.4, "$kMMMMMkk"), (3.6, "NkkMMkMM$")):
        w = arte("4444444444\n4" + f + "\n3333333333")
        b += [cx(2.8, y, 3, 13.2, y + 2.2, 12.6, "43", n=w, u="5"), pb(2.4, y - .4, 2.6, 13.6, y, 13, grafite)]
    for k in range(4):                                                             # luzes da coluna, uma por baia
        b.append(cx(.7, 4 + k * 2.6 + (.9 if k > 1 else 0), -.12, 1.7, 5 + k * 2.6 + (.9 if k > 1 else 0), .1, "N"))
    b += [pb(2.4, 2.8, .4, 13.6, 3.6, 1.4, grafite), pb(2.4, 13.8, .4, 13.6, 14.6, 1.4, grafite), pb(12.2, 7.2, -.3, 13, 10.2, .6, cinta)]
    return b + vidro(2.4, 3.6, .7, 13.6, 13.8, 1)


def nobreak():
    """Quatro baterias a vista e a barra de carga em cima: laranja, porque e energia."""
    cores("energia")
    b = base(2.6) + [pb(.8, 2.6, 5, 15.2, 13, 15.2), pb(.4, 11, 1.2, 15.6, 14, 15.4, branca), pb(.2, 10.4, 1, 15.8, 11.2, 15.6, cinta), pb(.8, 2.6, 1.4, 15.2, 3.6, 5, grafite)]
    for i in range(4):
        x = 2.6 + i * 3.6
        b += cily(x, 3.2, 3.6, 10.4, 1.55, cor_lisa("C"), "BCCD") + cily(x, 3.2, 3.6, 4.6, 1.7, cor_lisa("i"), "hi") + cily(x, 3.2, 9.2, 10.4, 1.7, cor_lisa("S"), "ST")
        b.append(cx(x - .5, 5.4, 1.45, x + .5, 8.4, 1.8, "$" if i < 3 else "g"))
    barra = arte("kkkkkkkkkkkk\nk$$$$$$$ggkk\nkkkkkkkkkkkk".replace("kk\nkkkkkkkkkkkk", "gk\nkkkkkkkkkkkk"))
    b += [cx(2, 11.6, 1, 14, 13.6, 1.4, "k", n=barra)]
    for x in (0, 14.8):
        b += [cx(x, 4.4, 6.6, x + 1.2, 10, 13.4, "g", e=grade(7, 6), w=grade(7, 6))]
    b += [pb(3, 14, 7, 5, 16, 9, grafite), pb(11, 14, 7, 13, 16, 9, grafite), pb(3, 15.4, 7, 13, 16.6, 9, cinta)]     # alca
    return b + [pb(3.4, 14, 11, 12.6, 14.6, 14, grade)]


def resfriador():
    """Uma ventoinha grande de frente, aletas dos lados e o cano do frio."""
    cores("quimica")
    b = base(2.2) + [pb(.8, 2.2, 2.6, 15.2, 15, 15, branca), pb(.2, 14.4, .8, 15.8, 16, 15.6), pb(2, 16, 4, 14, 16.6, 14, grade)]
    for x in (0, 13.8):
        b.append(pb(x, 2.2, .6, x + 2.2, 14.5, 3, branca))
    b += [pb(.4, 2.2, .8, 15.6, 3.2, 3, cinta)]
    b += disco(8, 8.8, 5.6, 1, 2.8, cor_lisa("Q"), "OQW") + disco(8, 8.8, 4.8, .9, 1.2, cor_lisa("k"), "k")
    for a in (0, 45, -45):                                                         # pas
        for w, h in (((9, 1.7), (1.7, 9)) if a == 0 else ((9, 1.7),)):
            b.append(dict(cx(8 - w / 2, 8.8 - h / 2, .7, 8 + w / 2, 8.8 + h / 2, 1, "C" if a else "A"), rot=("z", a) if a else None, o=(8, 8.8, 1)))
    b += disco(8, 8.8, 1.5, .4, 1.2, cor_lisa("Q"), "Q")
    b += [cx(2.6, 8.5, .1, 13.4, 9.1, .4, "S"), cx(5.6, 14.9, .5, 10.4, 15.6, .9, "N")]                 # barra de protecao e a luz de frio
    for x in (-.2, 15.2):
        for z in range(4, 14, 2):
            b.append(cx(x, 4, z, x + 1, 13, z + 1, "BCD"))
    b += [cx(3, 15.9, 1.4, 4.2, 18, 2.6, "Q"), cx(3, 17, 1.4, 13, 18, 2.6, "OQ"), cx(11.8, 15.9, 1.4, 13, 18, 2.6, "Q")]
    return b


def roteador():
    """Oito portas com os cabos plugados e duas antenas."""
    cores("eletronica")
    b = base(2, False) + [pb(.6, 2, 1.4, 15.4, 9.6, 15.2), pb(.2, 9.4, .8, 15.8, 11, 15.6, branca), pb(2.4, 11, 8, 13.6, 11.6, 14, grade)]
    b += [pb(1.4, 2.8, .8, 14.6, 8.8, 1.6, grafite), pb(.4, 2, 1.2, 15.6, 2.9, 15.4, cinta)]
    for l, y in enumerate((6.2, 3.4)):
        for i in range(4):
            x = 2.2 + i * 3
            b += [cx(x, y, .6, x + 2.2, y + 1.7, .9, "k"), cx(x + .1, y + 1.8, .6, x + .7, y + 2.3, .9, "N"), cx(x + 1.4, y + 1.8, .6, x + 2, y + 2.3, .9, "$" if (i + l) % 3 else "Q")]
    for x, y, y2, c in ((2.8, 6.4, 1, "BC"), (8.8, 6.4, 1, "OQ"), (11.8, 3.6, .2, "BC")):       # cabos que descem
        b += [cx(x, y, -.6, x + 1, y + 1.2, .8, "ST"), cx(x + .1, y2, -1, x + .9, y + 1, -.2, c)]
    for x in (1.6, 12):
        b += [pb(x, 11, 10.6, x + 2.4, 13, 13, grafite), pb(x + .3, 13, 11.1, x + 2.1, 21, 12.5, branca), pb(x, 15.6, 10.8, x + 2.4, 16.8, 12.8, cinta), cx(x + .4, 21, 11.2, x + 2, 22, 12.4, "N")]
    return b + [cx(4.6, 11, 2.4, 11.4, 11.25, 5, "N"), pb(4, 10.9, 1.9, 12, 11.15, 5.5, grafite)]


def nucleo_rede():
    """Criativo: energia e internet sem fim. Dois aneis cruzados em volta de um nucleo aceso."""
    cores("ciencia")
    b = base(3) + [pb(.8, 3, .8, 15.2, 4.4, 15.2, cinta), pb(1.6, 4.4, 1.6, 14.4, 5.2, 14.4, branca)]
    b += cily(8, 8, 5.2, 6, 5, cor_lisa("i"), "hi") + cily(8, 8, 5.9, 6.3, 3.6, cor_lisa("N"), "N")
    for x in (.4, 13.2):
        for z in (.4, 13.2):
            b += [pb(x, 3, z, x + 2.4, 9.6, z + 2.4, branca), pb(x - .3, 8.8, z - .3, x + 2.7, 10, z + 2.7, cinta), cx(x + .5, 10, z + .5, x + 1.9, 11, z + 1.9, "N")]
    y = 14.4
    nuc = [cx(6, y - 2, 6, 10, y + 2, 10, "N", rot=("y", 45), o=(8, y, 8)), cx(5.4, y - 1, 5.4, 10.6, y + 1, 10.6, "M"), cx(7, y - 3.2, 7, 9, y + 3.2, 9, "M")]
    a1 = anel(8, y, 5.6, 6.9, 7.2, 8.8, "O\nQ", "OQW")
    a2 = virar(anel(0, 0, 4.1, 5.3, -.7, .7, "R\nS", "RST"), "y", (0, 0, 0), (8, y, 8))
    return b + nuc + a1 + a2


def antena_base():
    cores("eletronica")
    b = base(2.4) + [pb(2, 2.4, 2, 14, 5, 14), pb(1.6, 4.6, 1.6, 14.4, 5.6, 14.4, cinta, u=branca(13, 13)), pb(4, 3, 1.5, 12, 4.4, 2.2, grafite, n=arte("kkkkkkkk\nkNkN$kMk"))]
    b += cily(8, 8, 5.6, 7, 3.4, cor_lisa("i"), "hi") + cily(8, 8, 7, 11.4, 1.9, cor_lisa("S"), "RST") + cily(8, 8, 9, 10, 2.3, cor_lisa("Q"), "Q")
    return b + [cx(12.2, 5.6, 11.6, 13.4, 9, 12.8, "gh"), cx(12.4, 9, 11.8, 13.2, 9.8, 12.6, "N")]


def antena_prato():
    """Prato fundo em degraus, aberto para o norte; no jogo ele sobe a mira e varre o ceu."""
    cores("eletronica")
    y = 16
    b = [pb(6, 11, 8, 10, 13, 11.4, grafite)]
    b += anel(8, y, 6.7, 7.7, 5.4, 7, "O\nQ", "OQW") + anel(8, y, 4.8, 6.9, 6.2, 7.8, "R\nS", "STU") + anel(8, y, 2.6, 5, 7.2, 8.8, "S\nT", "STU")
    b += disco(8, y, 2.8, 8.2, 9.6, cor_lisa("U"), "TUV") + disco(8, y, 3.4, 9, 10.4, cor_lisa("B"), "BCD")
    b += [cx(7.6, y - .4, 2.6, 8.4, y + .4, 8.4, "h"), pb(6.9, y - 1.1, 1.4, 9.1, y + 1.1, 2.8, chapa), cx(7.4, y - .6, 1, 8.6, y + .6, 1.5, "N")]
    for lado in (-1, 1):                                                           # quatro tirantes retos ate o alimentador
        g = lambda e: dict(rot=(e, 45 * lado if e == "x" else -45 * lado), o=(8, y, 2.4))
        b.append(cx(7.7, y - .3 if lado > 0 else y - 6.6, 2.1, 8.3, y + 6.6 if lado > 0 else y + .3, 2.7, "ih", **g("x")))
        b.append(cx(7.7 if lado > 0 else 1.4, y - .3, 2.1, 14.6 if lado > 0 else 8.3, y + .3, 2.7, "ih", **g("y")))
    return b


def camera_base():
    cores("eletronica")
    b = [pb(3, 0, 3, 13, 1.6, 13, grafite), pb(3.6, 1.6, 3.6, 12.4, 2.4, 12.4, cinta, u=branca(9, 9))]
    for x in (2.6, 11.2):
        for z in (2.6, 11.2):
            b.append(pb(x, 0, z, x + 2.2, 2, z + 2.2))
    return b + cily(8, 8, 2.4, 3.4, 2.8, cor_lisa("i"), "hi") + cily(8, 8, 3.4, 7, 1.4, cor_lisa("S"), "RST") + cily(8, 8, 5, 5.8, 1.8, cor_lisa("Q"), "Q")


def camera_cabeca():
    """Corpo comprido com aba de sol; a lente quadrada fica no fundo do tubo."""
    cores("eletronica")
    b = [pb(6.4, 6.6, 6.6, 9.6, 8.8, 9.6, grafite), pb(4.8, 8.6, 3, 11.2, 13, 14, branca), pb(4.2, 12.6, .4, 11.8, 14, 14.4), pb(4.5, 8.3, 9.6, 11.5, 13.2, 11, cinta)]
    b += [pb(5, 8.8, 1.8, 11, 12.7, 3.2, grafite), cx(5.9, 9.4, 1.6, 9.7, 12.2, 2, "k", n=arte("kkkk\nkMMk\nkkkk")), cx(10.1, 11.4, 1.6, 10.7, 12, 2, "Z")]
    for x in (4.3, 10.9):
        b.append(cx(x, 9.6, 4.4, x + .8, 11.8, 8.6, "g", e=grade(4, 2), w=grade(4, 2)))
    return b + [pb(6, 9.4, 13.8, 10, 12, 14.8, grafite), cx(7.4, 9.8, 14.6, 8.6, 11, 15.6, "BC")]


def cena(nome):
    return dict(ai_terminal=terminal, datacenter_rack=rack, datacenter_ups=nobreak, rack_cooler=resfriador, network_router=roteador, infinite_network_core=nucleo_rede,
                uplink_antenna=lambda: antena_base() + antena_prato(), security_camera=lambda: camera_base() + camera_cabeca())[nome]()
