"""As mega industrias (Prensa, Triturador e Alto-forno) no tek com cor.

A carcaca e neutra (branca e grafite) porque serve para as tres; quando a estrutura fecha, as carcacas dos quatro cantos de cima somem
(viram coluna, para o meio ficar a vista) e o renderer veste a maquina com o
`corpo` (y 0 a 32) e o `topo` (y 32 para cima), pintados na cor da funcao. Os dois usam o bloco do meio como origem e a
frente e o norte, entao a estrutura 3x3 vai de -16 a 32.
"""
from cor_tek import *

FAMILIA = {"mega_press": "metal", "mega_crusher": "mina", "mega_furnace": "metal"}
MIN, MAX = -15.95, 31.95


def carcaca_industrial():
    """Bloco de construcao: placa branca recuada numa moldura de grafite, para o corpo pintado passar por cima."""
    familia("metal")
    b = [pb(1.2, 1.2, 1.2, 14.8, 14.8, 14.8, branca)]
    for u in (.6, 13):
        for v in (.6, 13):
            b += [pb(u, .6, v, u + 2.4, 15.4, v + 2.4, grafite)]
            b += [pb(3, u, v, 13, u + 2.4, v + 2.4, grafite), pb(u, v, 3, u + 2.4, v + 2.4, 13, grafite)]
    return {"fixo": b}


ICONES = {"mega_press": "kkkkkkkk\nkkkNNkkk\nkkkNNkkk\nkNNNNNNk\nkkNNNNkk\nkkkNNkkk\nkMMMMMMk\nkkkkkkkk",
          "mega_crusher": "kkkkkkkk\nkMkMMkMk\nkkNkkNkk\nkMkNNkMk\nkMkNNkMk\nkkNkkNkk\nkMkMMkMk\nkkkkkkkk",
          "mega_furnace": "kkkkkkkk\nkkkNkkkk\nkkNNkNkk\nkkNNNNkk\nkNNMMNNk\nkNMMMMNk\nkkMLLMkk\nkkkkkkkk"}


def controlador(nome):
    """O comando no meio da frente: moldura pintada, tela grande com o desenho da maquina e a boca de entrada embaixo."""
    familia(FAMILIA[nome])
    b = [pb(.4, 0, 1, 15.6, 2, 15.6, grafite), pb(.6, 2, 1.4, 15.4, 15.4, 15.4)]
    b += [pb(2.2, 4.6, .6, 13.8, 14.8, 2, branca), cx(3.8, 6, .2, 12.2, 14, 1, "k", n=arte(ICONES[nome]))]
    b += [pb(2.6, 2.4, .8, 13.4, 4.2, 2, cinta)] + [cx(x, 4.9, .3, x + 1.6, 5.6, 1, "N" if x < 5 else "Q") for x in (4, 7.2, 10.4)]
    return {"fixo": b}


def mesa(nome=None):
    """Fecha o vao do meio: bigorna de grafite com um anel de luz em volta da chapa de aco."""
    familia("metal")
    return [pb(0, 0, 0, 16, 11, 16, funda), pb(-.4, 11, -.4, 16.4, 13.6, 16.4, grafite), cx(.6, 13.6, .6, 15.4, 14.2, 15.4, "N"), pb(1.4, 14, 1.4, 14.6, 16, 14.6, lambda w, h: chapa(w, h, "yxxwv", False))]


def corpo(nome):
    """A roupa da estrutura fechada: rodape, quatro colunas de canto, viga pintada na cintura e cinta."""
    familia(FAMILIA[nome])
    b = []
    for x in (MIN, MAX - 7):
        for z in (MIN, MAX - 7):
            b += [pb(x, 0, z, x + 7, 3, z + 7, grafite), pb(x + .4, 3, z + .4, x + 6.6, 31, z + 6.6)]
            b += [pb(x + .1, 7, z + .1, x + 6.9, 9, z + 6.9, cinta), pb(x + .1, 23, z + .1, x + 6.9, 25, z + 6.9, cinta)]
            b += [pb(x, 29, z, x + 7, 32, z + 7, branca)]
    for z0, z1 in ((MIN + .5, MIN + 4), (MAX - 4, MAX - .5)):                     # vigas da cintura, frente e fundo
        b.append(pb(-9, 13.4, z0, 25, 17, z1, n=viga(34), s=viga(34)))
    for x0, x1 in ((MIN + .5, MIN + 4), (MAX - 4, MAX - .5)):
        b.append(pb(x0, 13.4, -9, x1, 17, 25, e=viga(34), w=viga(34)))
        b += [pb(x0 + .3, 3, z, x1 - .3, 13.4, z + 5, grade) for z in (-6, 5.5, 17)]
    for x in (-6, 5.5, 17):                                                       # costas
        b.append(pb(x, 3, MAX - 3.7, x + 5, 13.4, MAX - .8, grade))
    return b


def viga(w):
    """Viga pintada com o fio de luz."""
    a = chapa(w, 4)
    a[1:3, 2:w - 2] = P["k"]
    m = (w - 4) / 2
    for x in range(3, w - 3):                                                     # um fio so, mais forte no meio
        q = abs(x - w / 2 + .5) / m
        a[2, x] = P["N" if q < .45 else "M" if q < .8 else "L"]
    return a


def topo_prensa():
    """Ponte dupla com o cilindro hidraulico no meio. y 0 = topo dos cantos."""
    familia("metal")
    b = []
    for x in (MIN, MAX - 7):                                                      # laterais que ligam frente e fundo
        b += [pb(x + .5, 0, MIN + .5, x + 6.5, 5, MAX - .5), pb(x + .2, 1.6, -3, x + 6.8, 12.4, 19, branca)]
    f = np.concatenate([chapa(46, 3), np.tile(arte("kkkkkkkkkkkkkkkkkkkkkk\nkLMMNNNNNNNNNNNNNNMMLk\nkkkkkkkkkkkkkkkkkkkkkk"), (1, 3, 1))[:, :46], chapa(46, 4)])
    b += [pb(MIN + 1, 3, -1, MAX - 1, 13, 17, n=f, s=f), pb(MIN + .6, 11, -1.5, MAX - .6, 12.6, 17.5, cinta)]
    b += [pb(-3, 1, -4, 19, 15, 20, branca), pb(-3.4, 2, -4.4, 19.4, 4, 20.4, cinta)]
    mano = arte("kkkkkkkkkkkk\nkNMMMMMMMMNk\nkMkkkNNkkkMk\nkMkkkNNkkkMk\nkMkNNNNNNkMk\nkMkkNNNNkkMk\nkMkkkNNkkkMk\nkNMMMMMMMMNk\nkkkkkkkkkkkk")
    b += [cx(2, 5, -4.7, 14, 14, -3.8, "k", n=mano), pb(2, 5, 19.8, 14, 13.6, 20.4, grade)]
    b += cily(8, 8, 15, 27, 8.4, cor_lisa("C"), "ABCCCCDDE") + cily(8, 8, 17, 19, 8.9, cor_lisa("Q"), "OW") + cily(8, 8, 23.6, 25.6, 8.9, cor_lisa("Q"), "OW")
    b += cily(8, 8, 27, 29, 6.4, cor_lisa("S"), "RT") + cily(8, 8, 29, 30, 3.6, cor_lisa("N"), "M")
    for x in (-10, 23):                                                           # acumuladores de oleo
        b += cily(x + 1.5, 8, 13, 23, 3.6, cor_lisa("S"), "RSSSTT") + cily(x + 1.5, 8, 23, 24.6, 2.4, cor_lisa("Q"), "OW") + cily(x + 1.5, 8, 16, 17.4, 3.9, cor_lisa("Q"), "OW")
    return b


def cabeca_prensa():
    """O martelo: base em y 0, desce ate encostar na mesa."""
    familia("metal")
    b = [pb(-5, 0, -5, 21, 3, 21, lambda w, h: chapa(w, h, "yxwwv", False)), cx(-4.4, 3, -4.4, 20.4, 3.8, 20.4, "N"), pb(-5.4, 3.8, -5.4, 21.4, 9, 21.4, branca), pb(-5.8, 5.4, -5.8, 21.8, 7.2, 21.8, cinta)]
    return b + [pb(0, 9, 0, 16, 11, 16)] + cily(8, 8, 11, 31, 4.4, cor_lisa("y"), "zyxwyxwyxwyxw")


def topo_triturador():
    """Funil aberto em degraus: da para ver os rolos la dentro. Motor dos dois lados."""
    familia("mina")
    b = []
    for a, c in ((MIN + 1.4, MIN + 5.4), (MAX - 5.4, MAX - 1.4)):                  # quadro que apoia o funil nas colunas
        b += [pb(-9, -2.6, a, 25, .4, c), pb(a, -2.6, -9, c, .4, 25)]
    for y0, y1, a, g in ((-1.6, 5, 5, 3.4), (5, 10, 3.4, 3.4), (10, 14, .6, 3.4)):
        p, q = MIN + a, MAX - a
        for z0, z1 in ((p, p + g), (q - g, q)):
            b.append(pb(p, y0, z0, q, y1, z1))
        for x0, x1 in ((p, p + g), (q - g, q)):
            b.append(pb(x0, y0, p + g, x1, y1, q - g))
    for z0, z1 in ((MIN, MIN + 4.6), (MAX - 4.6, MAX)):
        b.append(pb(MIN, 14, z0, MAX, 16.4, z1, cinta))
    for x0, x1 in ((MIN, MIN + 4.6), (MAX - 4.6, MAX)):
        b.append(pb(x0, 14, MIN + 4.6, x1, 16.4, MAX - 4.6, cinta))
    for x in (MIN - .02, MAX - 5.6):
        for z in (MIN - .02, MAX - 5.6):
            b.append(pb(x, 10.6, z, x + 5.62, 18, z + 5.62, branca))
    luz = np.tile(arte("kkkkkkkkkk\nkLMNNNNMLk\nkkkkkkkkkk"), (1, 2, 1))
    b += [cx(-2, 5.8, MIN + 2.9, 18, 9, MIN + 4, "k", n=luz), cx(-2, 5.8, MAX - 4, 18, 9, MAX - 2.9, "k", s=luz)]
    return b


def motores_triturador():
    """Vai junto do corpo: as rodas dentadas na frente e no fundo, no eixo de cada rolo (x 8 +- 6,6; y 21)."""
    familia("mina")
    b = []
    for x in (1.4, 14.6):
        for z0, z1 in ((-9.5, -7), (23, 25.5)):
            b += disco(x, 21, 5, z0, z1, cor_lisa("S"), "RT") + disco(x, 21, 3.4, z0 - .3, z1 + .3, cor_lisa("Q"), "OW") + disco(x, 21, 1.7, z0 - .7, z1 + .7, cor_lisa("N"), "N")
    return b + [pb(-9, 19, -9, 25, 23, -7.5), pb(-9, 19, 23.5, 25, 23, 25)]


def rolo():
    """Gira em (8, 8), deitado em z, com pivo no centro do bloco."""
    familia("mina")
    b = disco(8, 8, 4, -6.5, 22.5, cor_lisa("Q"), "OQWQWQWQWQWO")
    for i in range(6):
        z = -5.4 + 4.8 * i
        b += disco(8, 8, 5.4, z, z + 3, cor_lisa("w"), "xwv") + dentes(8, 8, 5.4, z, z + 3, 4, 45 * (i % 2), 2.6, 1.2, "zy\nyx\nxw")
    return b


def cadinho():
    """O cadinho de ceramica branca, com as espiras laranja. y 0 = em cima da mesa."""
    familia("metal")
    b = cily(8, 8, 0, 3, 11, cor_lisa("C"), "BD") + cily(8, 8, 3, 13, 12, cor_lisa("T"), "RSSSTTU")
    for y in (4.4, 7.4, 10.4):
        b += cily(8, 8, y, y + 1.6, 12.8, cor_lisa("Q"), "OQW")
    return b + anelh(8, 8, 9.4, 12.6, 13, 2.4, "RST") + cily(8, 8, 13, 13.6, 10, cor_lisa("k"), "k")


def metal():
    """O banho de metal: sempre com luz cheia quando a maquina trabalha."""
    P.update({"e": T.H("ffb52e"), "f": T.H("fff0a0"), "d": T.H("ff7a1c")})
    return cily(8, 8, 13.4, 14.4, 9.6, lambda q, t: "f" if q < .4 else "e" if q < .75 else "d", "d")


def topo_forno():
    """Coifa com a chamine: quatro pes nos cantos, chapeu em degraus e o fogo aceso na janela."""
    familia("metal")
    b = []
    for z0 in (MIN + .5, MAX - 6.5):
        b.append(pb(MIN + .5, 0, z0, MAX - .5, 5, z0 + 6))
    for x0 in (MIN + .5, MAX - 6.5):
        b.append(pb(x0, 0, MIN + 6.5, x0 + 6, 5, MAX - 6.5))
    b += [pb(MIN + 2, 5, MIN + 2, MAX - 2, 7, MAX - 2, cinta), pb(MIN + 3, 6.8, MIN + 3, MAX - 3, 8, MAX - 3), pb(-9, 8, -9, 25, 12, 25), pb(-4.6, 12, -4.6, 20.6, 17, 20.6), pb(-5, 11.4, -5, 21, 13, 21, cinta)]
    fogo = arte("kkkkkkkkkkkk\nkLMMMMMMMMLk\nkMNNNNNNNNMk\nkkkkkkkkkkkk")
    for k in "ns":
        z = -9.5 if k == "n" else 24.6
        b.append(cx(2, 7.6, z, 14, 11.4, z + .9, "k", **{k: fogo}))
    for x in (MIN, MAX - 7.4):
        for z in (MIN, MAX - 7.4):
            b.append(pb(x, -.6, z, x + 7.4, 5.8, z + 7.4, branca))
    b += cily(8, 8, 17, 31, 7, cor_lisa("S"), "RSSSSTTTU") + cily(8, 8, 20, 22, 7.6, cor_lisa("Q"), "OW") + cily(8, 8, 27, 29.4, 7.9, cor_lisa("C"), "BD") + cily(8, 8, 31, 31.4, 5.2, cor_lisa("k"), "k")
    return b


MAQUINAS = {"industrial_casing": carcaca_industrial, **{n: (lambda n=n: controlador(n)) for n in FAMILIA},
            "mega": lambda: {"mesa": mesa(), "corpo": corpo("mega_press"), "ponte": topo_prensa(), "cabeca": cabeca_prensa(), "funil": topo_triturador(), "motores": motores_triturador(),
                             "rolo": rolo(), "cadinho": cadinho(), "coifa": topo_forno()}}
