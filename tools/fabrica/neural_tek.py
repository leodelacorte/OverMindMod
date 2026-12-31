"""Bancada Neural no tek com cor. Desenho; o jogo ainda usa tools/bancada_neural/gerar_bancada_neural.py.

Tudo e escrito nas medidas de la (x para a direita de quem olha, -24 a 40, com o prato em -5 e o nucleo em 8) e espelhado no fim, porque
os minijogos tem as posicoes presas: mesa y 14, prato (-5, 15, 6), nucleo (8, 23, 6), tanque -21..-11, alavancas 33.3 + 2.2 i, monitor z 12.85,
mostrador (35.5, 24), trilho y 35.6.
"""
from cor_tek import *

PRATO, NUCLEO = -5, 8


def espelhar(pecas):
    """x de quem olha -> x do modelo (8 - x)."""
    r = []
    for e in pecas:
        (x0, y0, z0), (x1, y1, z1) = e["a"], e["b"]
        o = e.get("o", (8, 8, 8))
        f = dict(e["f"])
        for a, b in (("e", "w"),):
            f = {{a: b, b: a}.get(k, k): (t if k in "ew" else t[:, ::-1]) for k, t in f.items()}
        rot = e["rot"] and (e["rot"][0], -e["rot"][1] if e["rot"][0] in "yz" else e["rot"][1])
        r.append(dict(e, a=(8 - x1, y0, z0), b=(8 - x0, y1, z1), f=f, rot=rot, o=(8 - o[0], o[1], o[2])))
    return r


def base_e_mesa():
    # sapata inteira, com o fio de luz correndo de ponta a ponta
    b = [pb(-23.4, 0, 1.4, 39.4, 2, 15.4, grafite), pb(-22.8, 2, 2, 38.8, 2.6, 14.8, funda), cx(-21, .7, 1.2, 37, 1.3, 1.5, "N")]
    for x in (-24, 36):                                                            # pes de ponta: grafite, com coluna branca
        b += [pb(x, 0, .8, x + 4, 3, 15.8, grafite), pb(x + .5, 3, 1.6, x + 3.5, 11.4, 15, branca), pb(x + .2, 6.4, 1.3, x + 3.8, 7.8, 15.2, cinta)]
    b += [pb(-20, 2.6, 9, 36, 11.4, 14.8, grafite), pb(-20, 10.4, 8.7, 36, 11.4, 9.2, cinta)]                 # armario do fundo
    for x in (-18.6, -4.8, 9, 22.8):
        b += [pb(x, 3.4, 8.2, x + 12, 9.8, 9.1), pb(x + 3.5, 7.4, 7.6, x + 8.5, 8.4, 8.3, branca)]
    b += [pb(-24, 11.4, -.6, 40, 12.6, 16.6, grafite), pb(-24.4, 12.6, -1.4, 40.4, 14, 17, branca), cx(-22.6, 13, -1.6, 38.6, 13.6, -1.3, "N")]
    b += [cx(-22.6, 13.9, -.2, 38.6, 14.12, 13.6, "h", u=cor_lisa_manta(61, 14))]
    for x in (-24.7, 38.1):                                                        # cantoneiras douradas
        b.append(pb(x, 12.3, -1.7, x + 2.6, 14.3, .9, cinta))
    return b


def cor_lisa_manta(w, h):
    """Manta de trabalho: grafite com quadriculado bem de leve, para a peca aparecer."""
    t = np.zeros((h, w, 3), np.uint8)
    for y in range(h):
        for x in range(w):
            t[y, x] = P["i" if x % 6 == 3 or y % 6 == 3 else "h"][:3]
    return t


def fundo():
    # parede baixa em placas brancas; no meio, a tela larga sobe por cima dela
    b = [pb(-23, 14.1, 14.6, 39, 28.6, 16, grafite)]
    for x0, x1 in ((-22.4, -13), (-12.4, -4), (20, 29.4), (30, 38.4)):
        b.append(pb(x0, 15.8, 13.9, x1, 27.6, 14.9, branca))
    for x0, x1 in ((-23.2, -3.4), (19.4, 39.2)):
        b.append(pb(x0, 28, 13.5, x1, 29.6, 16.4, cinta))
    b += [pb(-3.4, 15.4, 13.4, 19.4, 32, 16.2, branca), pb(-2.4, 16.4, 13.1, 18.4, 31, 13.6, grafite), cx(-1.4, 17.2, 12.95, 17.4, 30.2, 13.3, "k")]
    for x in (-4, 17.4):
        for y in (14.9, 30):
            b.append(pb(x, y, 12.8, x + 2.6, y + 2.6, 16.6, cinta))
    b += [pb(1, 14.1, 13.6, 15, 15.6, 15.8)]
    # prateleira dos frascos
    b += [pb(-21.6, 22.4, 10.8, -5, 23.4, 14.2, branca), cx(-21.2, 22, 11.4, -5.4, 22.4, 12, "N")]
    for x, c in ((-20, "42c86a a4f0b0 1f8a48"), (-16.6, "46b8f0 b4e8ff 1f78b0"), (-13.2, "f5943c ffcf8a c1662a"), (-9.8, "e05a7a ffb0c4 a03050")):
        for l, h in zip("xyz", c.split()):
            P[{"x": "(", "y": ")", "z": "="}[l]] = T.H(h)
        b += cily(x + 1.3, 12.4, 23.4, 26, 1.3, cor_lisa(")"), ")(=") + cily(x + 1.3, 12.4, 26, 26.9, .8, cor_lisa("S"), "S")
    # colunas finas do trilho, com golas
    for x in (-22.6, 38.6):
        b += [pb(x - 1.1, 14, 10.4, x + 1.1, 37, 12.6, branca)]
        for y in (14, 24.6, 33.4):
            b.append(pb(x - 1.6, y, 9.9, x + 1.6, y + 1.5, 13.1, cinta))
        b += [pb(x - 1.8, 34.2, 9.6, x + 1.8, 37.4, 13.4, grafite), cx(x - .7, 37.4, 10.8, x + .7, 38, 12.2, "N")]
    b += cilx(-22, 38, 35.8, 11.5, .8, cor_lisa("S"), "RST") + [cx(-21, 33.7, 11.2, 37, 34.2, 11.8, "Q")]
    b += [pb(2, 32.6, 9.6, 14, 33.6, 12.6, grafite)]                                # luminaria: o vidro aceso (lampada) fica embaixo
    return b


def posto_prato():
    return cily(PRATO, 6, 14.1, 14.6, 4.9, cor_lisa("Q"), "Q") + cily(PRATO, 6, 14.5, 14.9, 4.4, cor_lisa("S"), "S") + cily(PRATO, 6, 14.8, 15, 3.8, cor_lisa("i"), "i")


def posto_nucleo():
    b = cily(NUCLEO, 6, 14.1, 14.7, 7.2, cor_lisa("Q"), "Q") + cily(NUCLEO, 6, 14.6, 15.1, 6.6, cor_lisa("S"), "S") + cily(NUCLEO, 6, 15, 15.3, 5.7, cor_lisa("N"), "N")
    return b + cily(NUCLEO, 6, 15.2, 15.45, 5.1, cor_lisa("h"), "h")


def tanque():
    x0, x1, z0, z1 = -21, -11, 2.4, 10.6
    b = [pb(x0 - .4, 14, z0 - .4, x1 + .4, 15, z1 + .4, grafite)]
    for x in (x0, x1 - .9):
        for z in (z0, z1 - .9):
            b.append(pb(x, 15, z, x + .9, 20.6, z + .9, branca))
    b += [pb(x0 - .3, 20.4, z0 - .3, x1 + .3, 21.4, z0 + .7, cinta), pb(x0 - .3, 20.4, z1 - .7, x1 + .3, 21.4, z1 + .3, cinta), pb(x0 - .3, 20.4, z0 + .7, x0 + .7, 21.4, z1 - .7, cinta), pb(x1 - .7, 20.4, z0 + .7, x1 + .3, 21.4, z1 - .7, cinta)]
    return b


def solda():
    b = [pb(20.4, 14.1, 7, 25.8, 15, 12, grafite), pb(20.7, 15, 7.2, 25.5, 18.6, 11.8), pb(20.5, 18.2, 7, 25.7, 19, 12, branca)]
    b += [cx(21.3, 16, 6.9, 23.5, 17.6, 7.3, "k"), cx(21.6, 16.3, 6.8, 22.8, 17.3, 7, "N")] + disco(24.5, 16.6, .75, 6.6, 7.4, cor_lisa("Q"), "Q")
    b += disco(22.6, 16.2, 1.9, 2.6, 3.1, cor_lisa("S"), "S") + disco(22.6, 16.2, .9, 3, 5, cor_lisa("Q"), "Q") + disco(22.6, 16.2, 1.9, 4.9, 5.4, cor_lisa("S"), "S")
    return b


def reserva():
    b = cily(29.4, 10, 14.1, 15, 2.2, cor_lisa("Q"), "OQ") + cily(29.4, 10, 21, 22.2, 2.2, cor_lisa("Q"), "OQ") + cily(29.4, 10, 22.1, 23, 1.5, cor_lisa("S"), "S")
    b += cily(29.4, 10, 23, 23.6, .7, cor_lisa("N"), "N")
    b += [cx(15, 14.1, 12, 30, 15.1, 13, "BC"), cx(29, 14.1, 11.6, 30, 15.1, 13, "BC"), cx(14, 14.1, 9.6, 15, 15.1, 13, "BC")]   # o cano do frio, rente a parede
    for x in (17.4, 24.6):
        b.append(pb(x, 13.9, 11.8, x + 1.2, 15.4, 13.2, cinta))
    return b


def alavancas():
    b = [pb(31.6, 14, 1.6, 39.4, 15, 12.4, grafite), pb(32, 15, 2, 39, 17, 12, branca), pb(31.8, 16.4, 11, 39.2, 18.6, 12.6)]
    for i in range(3):
        x = 33.3 + i * 2.2
        b += [cx(x - .5, 16.9, 3.2, x + .5, 17.08, 10.8, "k"), cx(x - .5, 15.2, 1.88, x + .5, 16.2, 2.1, "k")]
    b += disco(35.5, 24, 3.3, 13, 14.2, cor_lisa("Q"), "Q") + disco(35.5, 24, 2.7, 12.8, 13.4, cor_lisa("S"), "S") + disco(35.5, 24, 2.3, 12.75, 13, cor_lisa("k"), "k")
    return b


def ferramentas_na_parede():
    b = [pb(19.4, 27, 12.8, 27.6, 27.9, 14.2, branca)]
    for x, k in ((20.7, "N"), (23.1, "Q"), (25.5, "B")):
        b += [cx(x - .5, 23.6, 12.9, x + .5, 27.6, 13.9, "gh"), cx(x - .3, 22.4, 13.1, x + .3, 23.7, 13.7, k)]
    return b


def carro():
    return [pb(-7.8, 33, 8.6, -2.2, 37.4, 13.2), pb(-8.1, 35, 8.3, -1.9, 36.4, 13.5, cinta), pb(-6.3, 31.4, -1, -3.7, 33, 9, branca), cx(-5.4, 37.3, 10.2, -4.6, 37.8, 11.6, "N")]


def bico():
    b = [pb(-7, 30.4, 4, -3, 33.8, 8, branca), pb(-7.2, 30.2, 3.8, -2.8, 31.2, 8.2, cinta)]
    b += cily(PRATO, 6, 27.6, 30.4, 1.5, cor_lisa("S"), "RST") + cily(PRATO, 6, 26.6, 27.7, 1.8, cor_lisa("Q"), "OQ") + cily(PRATO, 6, 25, 26.6, 1.1, cor_lisa("S"), "ST")
    return b + cily(PRATO, 6, 24, 25, .5, cor_lisa("Z"), "Z")


# ---------------------------------------------------------------- o nucleo: capsula de vidro com o cristal da IA (o mesmo do Cerebro da Fabrica)
def nucleo_base():
    b = cily(NUCLEO, 6, 15.4, 16.6, 6, cor_lisa("i"), "hi") + cily(NUCLEO, 6, 16.5, 17.9, 5.6, cor_lisa("S"), "ST") + cily(NUCLEO, 6, 16.9, 17.5, 5.9, cor_lisa("Q"), "Q")
    return b + cily(NUCLEO, 6, 17.8, 18.3, 4.2, cor_lisa("N"), "N") + cily(NUCLEO, 6, 18.2, 18.6, 3.2, cor_lisa("i"), "i")


def nucleo_topo():
    b = cily(NUCLEO, 6, 28.6, 30, 5.6, cor_lisa("S"), "ST") + cily(NUCLEO, 6, 29, 29.6, 5.9, cor_lisa("Q"), "Q") + cily(NUCLEO, 6, 30, 31, 4, cor_lisa("i"), "hi")
    return b + cily(NUCLEO, 6, 31, 31.5, 2.2, cor_lisa("N"), "N") + cily(NUCLEO, 6, 28.1, 28.7, 3.4, cor_lisa("i"), "i")


def nucleo_hastes():
    """Quatro hastes finas seguram a tampa."""
    b = []
    for dx in (-1, 1):
        for dz in (-1, 1):
            x, z = NUCLEO + dx * 3.9, 6 + dz * 3.9
            b += [pb(x - .5, 17.8, z - .5, x + .5, 28.7, z + .5, branca), pb(x - .8, 22.6, z - .8, x + .8, 23.8, z + .8, cinta)]
    return b


def nucleo_vidro():
    b = cily(NUCLEO, 6, 17.9, 28.6, 4.9, cor_lisa("S"), "S")
    for e in b:
        for k, t in list(e["f"].items()):
            if k in "ud":
                del e["f"][k]
                continue
            a = np.zeros((*t.shape[:2], 4), np.uint8)
            a[:] = (170, 226, 240, 40)
            a[:, 0] = (235, 250, 255, 120)
            e["f"][k] = a
    return b


def cristal():
    """Comprido e facetado, roxo: e a unica peca roxa da bancada, porque e a mente da IA."""
    for l, h in zip("*+-", ("f3e6ff", "b87aff", "7a3fd0")):
        P[l] = T.H(h)
    def lasca(x, z, y0, y1, r):
        """Uma ponta de cristal: corpo com uma quina clara e bico em dois degraus."""
        g = dict(rot=("y", 45), o=(x, 23, z))
        claro, medio = arte("*++\n" * 3 + "++-"), arte("++-")
        lados = dict(n=claro, w=medio, e=arte("+--"), s=medio)
        return [cx(x - r, y0, z - r, x + r, y1 - 1.6, z + r, "+", **lados, **g), cx(x - r * .66, y1 - 1.7, z - r * .66, x + r * .66, y1 - .7, z + r * .66, "*", **g), cx(x - r * .33, y1 - .8, z - r * .33, x + r * .33, y1, z + r * .33, "*", **g)]
    return lasca(8, 6, 18.5, 27.4, 1.5) + lasca(5.9, 5.2, 18.5, 23.4, .95) + lasca(10.1, 5, 18.5, 22.2, .95) + lasca(9.6, 7.8, 18.5, 24.4, .9)


def lamina():
    """Bolacha de silicio no prato, com o circuito que o jogo desenha por cima."""
    b = cily(PRATO, 6, 15, 15.35, 3.4, cor_lisa("&"), "&")
    for x0, z0, x1, z1 in ((-2, -1.6, 2, -1.2), (-2, 1.2, 2, 1.6), (-2, -1.6, -1.6, 1.6), (1.6, -1.6, 2, 1.6), (-.5, -.5, .5, .5)):
        b.append(cx(PRATO + x0, 15.3, 6 + z0, PRATO + x1, 15.45, 6 + z1, "Q"))
    return b


def preparar():
    familia("eletronica")
    P["Z"], P["&"] = T.H("ff5a5a"), T.H("8a93b8")


def fixo():
    return base_e_mesa() + fundo() + posto_prato() + posto_nucleo() + tanque() + solda() + reserva() + alavancas() + ferramentas_na_parede()


def cena(com_nucleo=True):
    """A bancada trabalhando, so para ver: nucleo montado e acordado, lamina no prato, acido no tanque."""
    preparar()
    b = fixo() + carro() + bico() + lamina()
    b += [cx(3, 32.2, 10, 13, 32.6, 12, "N")]
    P["$"], P["%"] = T.H("68d638"), T.H("46c4ec")
    b += [cx(-20, 15, 3.3, -12, 18.4, 9.7, "$")] + cily(29.4, 10, 15, 21, 1.6, cor_lisa("%"), "%")
    for i in range(3):
        x = 33.3 + i * 2.2
        b += [dict(cx(x - .3, 17, 6.7, x + .3, 21, 7.3, "S", rot=("x", 22.5), o=(x, 17, 7))), dict(cx(x - .7, 21, 6.3, x + .7, 22.2, 7.7, "Z", rot=("x", 22.5), o=(x, 17, 7)))]
        b.append(cx(x - .4, 15.3, 1.8, x + .4, 16.1, 2, "$"))
    b += [cx(35.2, 24, 12.6, 35.8, 25.8, 12.8, "O")]
    for x0, y0, x1, y1 in ((0, 18.4, 16, 18.8), (0, 18.3, 11, 18.9), (1, 21, 1.5, 28), (1, 27.5, 4, 28), (1, 21, 4, 21.5), (12.5, 27.5, 15.5, 28), (15, 21, 15.5, 28), (12.5, 21, 15.5, 21.5), (1, 24.2, 3, 24.7), (13.5, 24.2, 15.5, 24.7)):
        b.append(cx(x0, y0, 12.8, x1, y1, 13, "M" if y0 != 18.3 else "N"))
    if com_nucleo:
        b += nucleo_base() + nucleo_hastes() + cristal() + nucleo_topo() + nucleo_vidro()
    else:
        for x0, y0, x1, y1 in ((5, 21, 11, 21.5), (5, 27.5, 11, 28), (5, 21, 5.5, 28), (10.5, 21, 11, 28), (6.8, 23.2, 9.2, 25.8)):
            b.append(cx(x0, y0, 12.8, x1, y1, 13, "N"))
    return espelhar(b)
