"""Bancada Neural no tek com cor: o bloco, o item e a cena de cinema dos minijogos saem daqui. Uso: python tools/fabrica/neural_tek.py

Tudo e escrito nas medidas de la (x para a direita de quem olha, -24 a 40, com o prato em -5 e o nucleo em 8) e espelhado no fim, porque
os minijogos tem as posicoes presas: mesa y 14, prato (-5, 15, 6), nucleo (8, 23, 6), tanque -21..-11, alavancas 33.3 + 2.2 i, monitor z 12.85,
mostrador (35.5, 24), trilho y 35.6.
"""
import json, os, sys
AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [os.path.join(AQUI, "..", "bancada_neural"), os.path.join(AQUI, "..", "acabamento")]
import cinema, luz  # noqa: E402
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


def haste(dx, dz):
    """Uma das quatro hastes finas que seguram a tampa."""
    x, z = NUCLEO + dx * 3.9, 6 + dz * 3.9
    return [pb(x - .5, 17.8, z - .5, x + .5, 28.7, z + .5, branca), pb(x - .8, 22.6, z - .8, x + .8, 23.8, z + .8, cinta)]


def vidro(k, y0, y1):
    """Um dos oito vidros da capsula; k = quantos oitavos de volta a partir da frente."""
    w, h = 4, max(1, round(y1 - y0))
    t = np.zeros((h, w, 4), np.uint8)
    t[:] = (170, 226, 240, 40)
    t[:, 0] = (235, 250, 255, 120)
    return [dict(a=(NUCLEO - 2.03, y0, 1.1), b=(NUCLEO + 2.03, y1, 1.2), f=dict(n=t, s=t), rot=("y", 45 * k), o=(NUCLEO, 8, 6))]


# a parede da capsula vem em quatro partes, na ordem em que o jogador monta: vidros e hastes de cada uma
PAREDE = dict(fundo=((4,), ((-1, 1), (1, 1))), esq=((2, 3), ((-1, -1),)), dir=((-2, -3), ((1, -1),)), frente=((-1, 0, 1), ()))


def parede(n):
    return [e for h in PAREDE[n][1] for e in haste(*h)] + [e for k in PAREDE[n][0] for y0, y1 in ((27.9, 28.3),) for e in
            [dict(cx(NUCLEO - 2, y0, .95, NUCLEO + 2, y1, 1.35, "Q"), rot=("y", 45 * k), o=(NUCLEO, 8, 6))]]


def parede_vidro(n):
    return [e for k in PAREDE[n][0] for e in vidro(k, 21.1, 27.9)]


def cuba():
    """O pe de vidro da capsula, onde o frio fica."""
    return [e for k in range(8) for e in vidro(k, 17.9, 21.1)]


def cristal(parte):
    """Comprido e facetado, roxo: a unica peca roxa da bancada, porque e a mente da IA. Vem em tres pedacos: pe com as lascas, meio e ponta."""
    claro, medio = arte("*++\n" * 3 + "++-"), arte("++-")
    lados = dict(n=claro, w=medio, e=arte("+--"), s=medio)

    def corpo(x, z, y0, y1, r):
        return [cx(x - r, y0, z - r, x + r, y1, z + r, "+", rot=("y", 45), o=(x, 23, z), **lados)]

    def bico_(x, z, y1, r):
        g = dict(rot=("y", 45), o=(x, 23, z))
        return [cx(x - r * .66, y1 - 1.7, z - r * .66, x + r * .66, y1 - .7, z + r * .66, "*", **g), cx(x - r * .33, y1 - .8, z - r * .33, x + r * .33, y1, z + r * .33, "*", **g)]

    if parte == 1:
        return corpo(8, 6, 22, 25, 1.5)
    if parte == 2:
        return corpo(8, 6, 25, 25.8, 1.5) + bico_(8, 6, 27.4, 1.5)
    b = corpo(8, 6, 18.5, 22, 1.5)
    for x, z, y1, r in ((5.9, 5.2, 23.4, .95), (10.1, 5, 22.2, .95), (9.6, 7.8, 24.4, .9)):
        b += corpo(x, z, 18.5, y1 - 1.6, r) + bico_(x, z, y1, r)
    return b


def lamina(r=3.4):
    """Bolacha de silicio; o circuito quem desenha e o jogo."""
    return cily(0, 0, 0, .35, r, lambda q, t: "&" if int(t * 3 + 9) % 2 else "%", "&")


# ---------------------------------------------------------------- pecas soltas: ponta em (0, 0, 0), cabo para cima
def tubo(r, y0, y1, c):
    return [cx(-r, y0, -r, r, y1, r, c)]


def ferramenta(q):
    if q == "pinca":
        b = []
        for s in (-1, 1):
            b += [dict(cx(s * .45 - .16, 0, -.2, s * .45 + .16, 5.4, .2, "RST"), rot=("z", -s * 4), o=(s * .45, 5.4, 0))]
        return b + [pb(-.7, 5.2, -.35, .7, 6.6, .35, cinta), pb(-.5, 6.6, -.3, .5, 7.2, .3, grafite)]
    if q == "garrafa":
        b = tubo(.32, 0, 1.2, "RST") + [pb(-.8, 1.2, -.8, .8, 2.1, .8, branca)] + cily(0, 0, 2, 5.4, 1.35, cor_lisa("%"), "%")
        return b + cily(0, 0, 2, 2.5, 1.5, cor_lisa("Q"), "Q") + cily(0, 0, 5.2, 5.7, 1.5, cor_lisa("Q"), "Q") + cily(0, 0, 5.7, 6.4, 1.2, cor_lisa("S"), "RS")
    ponta, corpo = {"laser": ("Z", "RST"), "caneta": ("N", "ABC"), "ferro": ("L", "5oi")}[q]
    b = tubo(.12, 0, .8, ponta) + tubo(.3, .8, 2, "QW" if q == "ferro" else "RST") + [pb(-.62, 2, -.62, .62, 2.6, .62, cinta)]
    return b + tubo(.5, 2.6, 5.8, corpo) + tubo(.56, 3.2, 3.7, "h") + tubo(.56, 4.2, 4.7, "h") + [pb(-.62, 5.8, -.62, .62, 6.8, .62, branca)] + tubo(.3, 6.8, 7, ponta)


def alavanca():
    return tubo(.3, -1.4, 3.6, "RST") + [pb(-.85, 3.3, -.85, .85, 4.9, .85, lambda w, h: cor("%s" % "YZV", w, h))]


def soquete():
    b = [pb(-4, 0, -4, 4, .5, 4, grafite)]
    for x in (-4.6, 4):
        for z in (-2.4, 0, 2.4):
            b.append(cx(x, 0, z - .5, x + .6, .7, z + .5, "e"))
    return b


def preparar():
    familia("eletronica")
    T.acende("on")
    P["N"], P["M"] = T.P["N"], T.P["M"]
    P.update(zip("Z&%*+-Y", map(T.H, "ff5a5a 8a93b8 46c4ec f3e6ff b87aff 7a3fd0 ff9a90".split())))


def fixo():
    return base_e_mesa() + fundo() + posto_prato() + posto_nucleo() + tanque() + solda() + reserva() + alavancas() + ferramentas_na_parede()


def pecas():
    """nome -> (desenho, solta). Solta = feita em volta do zero; as outras ja estao no lugar delas."""
    r = {n: (f(), False) for n, f in dict(fixo=fixo, carro=carro, bico=bico, nucleo_base=nucleo_base, nucleo_topo=nucleo_topo, nucleo_base_vidro=cuba).items()}
    for n in PAREDE:
        r["nucleo_" + n], r[f"nucleo_{n}_vidro"] = (parede(n), False), (parede_vidro(n), False)
    for i in range(3):
        r[f"cristal_{i}"] = cristal(i), False
    for n in ("laser", "caneta", "ferro", "pinca", "garrafa"):
        r[n] = ferramenta(n), True
    r.update(alavanca=(alavanca(), True), soquete=(soquete(), True), lamina=(lamina(3.3), True), bolacha=(lamina(4), True), ponto=(tubo_branco(), True))
    r["lampada"] = [solido(3.4, 32.2, 9.9, 12.6, 32.6, 12.3, (255, 255, 255))], False
    r["acido"], r["frio"] = [solido(-20.4, 15, 3, -11.6, 16, 10, (104, 214, 56, 170))], cily(NUCLEO, 6, 0, 1, 4.7, cor_lisa("%"), "%")
    r["reserva"], r["vidro"] = cily(29.4, 10, 15, 21, 1.7, cor_lisa("%"), "%"), [solido(-20.8, 15, 2.6, -11.2, 20.6, 10.4, (170, 226, 240, 46))]
    for n in ("frio", "reserva"):
        for e in r[n]:
            e["f"] = {k: np.dstack([t, np.full(t.shape[:2], 170, np.uint8)]) for k, t in e["f"].items() if n == "frio" or k in "nsew"}
        r[n] = r[n], False
    for n in ("acido", "vidro"):
        r[n] = r[n], False
    return r


def solido(x0, y0, z0, x1, y1, z1, c):
    t = np.array([[c]], np.uint8)
    return dict(a=(x0, y0, z0), b=(x1, y1, z1), f={k: t for k in "nsewud"}, rot=None, o=(8, 8, 8))


def tubo_branco():
    return [solido(-.5, 0, -.5, .5, 1, .5, (255, 255, 255))]


# ---------------------------------------------------------------- do desenho para o jogo
CANTO = dict(u=("010", "110", "111", "011"), d=("001", "101", "100", "000"), n=("110", "010", "000", "100"), s=("011", "111", "101", "001"), w=("010", "011", "001", "000"), e=("111", "110", "100", "101"))
NORMAL = dict(u=(0, 1, 0), d=(0, -1, 0), n=(0, 0, -1), s=(0, 0, 1), w=(-1, 0, 0), e=(1, 0, 0))


def faces(desenho):
    """Cada face ja espelhada e girada: 4 cantos (na ordem da textura: cima-esq, cima-dir, baixo-dir, baixo-esq), normal e pixels."""
    for e in espelhar(desenho):
        for k, t in e["f"].items():
            p = np.array([[(e["a"], e["b"])[int(c[i])][i] for i in range(3)] for c in CANTO[k]], float)
            n = np.array(NORMAL[k], float)
            if e["rot"]:
                i, a = "xyz".index(e["rot"][0]), math.radians(e["rot"][1])
                u, w = (i + 1) % 3, (i + 2) % 3
                R = np.eye(3)
                R[u, u] = R[w, w] = math.cos(a)
                R[u, w], R[w, u] = -math.sin(a), math.sin(a)
                o = np.array(e["o"], float)
                p, n = (p - o) @ R.T + o, R @ n
            if np.linalg.norm(np.cross(p[1] - p[0], p[3] - p[0])) > 1e-6:
                yield p, n, t


def acesa(rgb):
    return any(tuple(int(v) for v in rgb[:3]) == tuple(int(v) for v in P[l][:3]) for l in "NM")


def atlas(todas, lado=256):
    """Junta os desenhos sem repetir, com um pixel de folga em volta. Devolve a textura e onde cada um ficou."""
    im, onde, x, y, alto = np.zeros((lado, lado, 4), np.uint8), {}, 0, 0, 0
    unicos = {}
    for t in todas:
        unicos.setdefault((t.shape, t.tobytes()), t)
    for k, t in sorted(unicos.items(), key=lambda q: (-q[1].shape[0], -q[1].shape[1])):
        h, w = t.shape[:2]
        if x + w + 2 > lado:
            x, y, alto = 0, y + alto, 0
        assert y + h + 2 <= lado, "atlas cheio"
        c = t if t.shape[2] == 4 else np.dstack([t, np.full((h, w), 255, np.uint8)])
        im[y:y + h + 2, x:x + w + 2] = np.pad(c, ((1, 1), (1, 1), (0, 0)), "edge")
        onde[k] = x + 1, y + 1, w, h
        x, alto = x + w + 2, max(alto, h + 2)
    return im, onde


def retangulos(t):
    """Pixels -> os maiores retangulos de uma cor so."""
    h, w = t.shape[:2]
    livre = np.ones((h, w), bool)
    for y in range(h):
        for x in range(w):
            if not livre[y, x]:
                continue
            c, x1, y1 = t[y, x], x + 1, y + 1
            while x1 < w and livre[y, x1] and (t[y, x1] == c).all():
                x1 += 1
            while y1 < h and livre[y1, x:x1].all() and (t[y1, x:x1] == c).all():
                y1 += 1
            livre[y:y1, x:x1] = False
            yield x / w, y / h, x1 / w, y1 / h, c


VIDROS = ("vidro", "acido", "frio", "reserva")
ICONE = ("fixo", "carro", "bico", "cristal_0", "cristal_1", "cristal_2", "nucleo_base", "nucleo_topo", "nucleo_dir", "nucleo_esq", "nucleo_fundo", "nucleo_frente", "reserva", "vidro", "nucleo_base_vidro",
         "nucleo_fundo_vidro", "nucleo_esq_vidro", "nucleo_dir_vidro", "nucleo_frente_vidro")


def cena_de_cinema(todas):
    """A mesma peca na camera dos minijogos: cada retangulo de cor vira duas faces, sem textura."""
    r = cinema.basicas()
    for n, (fs, solta) in todas.items():
        if n in r:
            continue
        m = cinema.M()
        for p, no, t in fs:
            p, no = p * (-1, 1, 1) + (8 if solta else 16, 0, 0), no * (-1, 1, 1)
            q = lambda u, v: (p[0] * (1 - u) + p[1] * u) * (1 - v) + (p[3] * (1 - u) + p[2] * u) * v
            for x0, y0, x1, y1, c in retangulos(t):
                quatro = [q(x0, y1), q(x1, y1), q(x1, y0), q(x0, y0)]
                if t.shape[2] == 4:
                    m.quad(quatro, no, cinema.VIDRO, 1 if c[3] > 100 else 0)
                else:
                    m.cor(quatro, no, [int(v) for v in c[:3]], acesa(c))
        r[n] = m
    cinema.gravar(r)


def modelo(n):
    v = n.endswith("vidro") or n in VIDROS
    return dict(loader="forge:obj", model=f"modtek:models/block/neural_bench_{n}.obj", flip_v=True, automatic_culling=False, shade_quads=True, emissive_ambient=True,
                render_type="minecraft:" + ("translucent" if v else "cutout"), textures={"0": "modtek:block/neural_bench", "particle": "modtek:block/neural_bench"})


def assadas(ver=False):
    """Peca -> faces na textura com a sombra ja gravada nos cantos, como nos multiblocos."""
    preparar()
    todas = {n: (list(faces(d)), s) for n, (d, s) in pecas().items()}
    im, onde = atlas([t for fs, _ in todas.values() for _, _, t in fs])
    F = {}
    for n, (fs, solta) in todas.items():
        F[n] = []
        for p, no, t in fs:
            x, y, w, h = onde[t.shape, t.tobytes()]
            uv = np.array([(x, y), (x + w, y), (x + w, y + h), (x, y + h)], float) / im.shape[0]
            q = p + ((0, 0, 8) if solta else (0, 0, 0))
            if luz.normal(q) @ no < 0:
                q, uv = q[::-1], uv[::-1]
            F[n].append((q, uv, "0|glow" if t.shape[2] == 3 and all(acesa(c) for c in t.reshape(-1, 3)) else "0"))
    return todas, im, F


def assar(t):
    return luz.assar(*t)


def exportar():
    todas, im, F = assadas()
    R = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek")
    from PIL import Image
    Image.fromarray(im, "RGBA").save(os.path.join(R, "textures", "block", "neural_bench.png"))
    claro = lambda n: n.endswith("vidro") or n in VIDROS or n in ("ponto", "lampada") or n.startswith("cristal")
    trabalho, corte = [], {}
    for n in F:                                                                    # a sombra e o que demora: pedacos de 150 faces, um por processador
        fs = corte[n] = F[n] if claro(n) else luz.picar(F[n])
        tapa = F[n] + (F["fixo"] if n in ("nucleo_base", "carro", "bico") else [])
        trabalho += [] if claro(n) else [(n, (fs[i:i + 150], tapa)) for i in range(0, len(fs), 150)]
    cores, tot = {n: [np.ones((4, 3))] * len(F[n]) if claro(n) else [] for n in F}, 0
    with luz.ProcessPoolExecutor() as ex:
        for (n, _), c in zip(trabalho, ex.map(assar, [t for _, t in trabalho])):
            cores[n] += c
    for n in F:
        tot += luz.gravar(f"block/neural_bench_{n}.obj", corte[n], cores[n], "Bancada Neural")
        luz.salvar(f"block/neural_bench_{n}.json", modelo(n))
    luz.salvar("block/neural_bench.json", modelo("fixo"))
    f = os.path.join(luz.M, "item", "neural_bench.json")
    it = json.load(open(f, encoding="utf-8"))
    it["children"], it["credit"] = {n: modelo(n) for n in ICONE}, "ModTek - tools/fabrica/neural_tek.py"
    luz.salvar("item/neural_bench.json", it)
    cena_de_cinema(todas)
    print(len(F), "pecas,", tot, "faces")


if __name__ == "__main__":
    exportar()
