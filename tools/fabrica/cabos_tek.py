"""Os tubos e cabos no tek com cor. Cada familia tem uma forma propria, para dar para saber o que passa ali so de olhar:

  energia   conduite redondo e grosso, com quatro fios de luz ao longo e abracadeiras (a tinta diz o nivel)
  itens     tubo de vidro com colares amarelos e um trilho aceso: o item viaja a vista
  fluidos   cano de ceramica com flanges verde-agua parafusados e um visor
  rede      chicote de tres fios azuis preso por presilhas brancas
  fibra     fio fino de vidro com o miolo aceso

Pecas, todas centradas em (8, 8): `reto` (z 0 a 16), `braco` (z 0 ate o no), `no` (emenda), `ponta` (encosta na maquina, z 0) e `puxa` (tira da maquina).
"""
from cor_tek import *

NIVEIS = {1: ("ffc9a0 f08a3c b8561f 7e3318 4f1e14", 2.6), 2: ("fff0a8 f2c53d b98a1f 7d571a 4e3317", 2.8), 3: ("d3e6ff 7fa8e0 4a6fb0 2f4a80 1e2f5c", 3.1), 4: ("e2c4ff a56bf0 6f3cc4 4a2590 2f1763", 3.4)}


def tinta(tons):
    P.update(zip("ABCDE", map(T.H, tons.split())))


def cano(r, z0, z1, tom, lado):
    return disco(8, 8, r, z0, z1, cor_lisa(tom), lado)


def flange(r, z0, z1, tons="OQW"):
    """Anel de aperto com quatro parafusos."""
    b = cano(r, z0, z1, tons[1], tons[:max(1, round(z1 - z0))])
    k = r * .74
    for sx in (-1, 1):
        for sy in (-1, 1):
            b.append(cx(8 + sx * k - .5, 8 + sy * k - .5, z0 - .25, 8 + sx * k + .5, 8 + sy * k + .5, z1 + .25, "S"))
    return b


def fios(r, z0, z1, tom="N"):
    """Os quatro fios de luz ao longo do cano."""
    b = []
    for a0, b0, a1, b1 in ((7.45, 8 + r - .5, 8.55, 8 + r + .12), (7.45, 8 - r - .12, 8.55, 8 - r + .5), (8 + r - .5, 7.45, 8 + r + .12, 8.55), (8 - r - .12, 7.45, 8 - r + .5, 8.55)):
        b.append(cx(a0, b0, z0, a1, b1, z1, tom))
    return b


# ---------------------------------------------------------------- energia
def energia(nivel=1):
    familia("energia")
    tons, r = NIVEIS[nivel]
    tinta(tons)
    corpo = lambda z0, z1: cano(r, z0, z1, "C", "C") + fios(r, z0, z1)
    clipe = lambda z, l=1.8: cano(r + .9, z, z + l, "h", "ih") + cano(r + 1.15, z + (.5 if l > 1 else 0 if z < 1 else .5), z + (1.3 if l > 1 else .4 if z < 1 else l), "S", "S")
    no = [pb(8 - r - 1.4, 8 - r - 1.4, 8 - r - 1.4, 8 + r + 1.4, 8 + r + 1.4, 8 + r + 1.4)]
    k = r + 1.4                                                                   # olho de luz em cima e embaixo
    no += cily(8, 8, 8 - k - .4, 8 + k + .4, r * .95, cor_lisa("S"), "S") + cily(8, 8, 8 - k - .6, 8 + k + .6, r * .45, cor_lisa("N"), "N")
    ponta = cano(r + 2, 0, 1.4, "S", "RT") + flange(r + 1.5, 1.4, 3) + cano(r + .5, 3, 4.4, "h", "ih")
    return {"reto": corpo(0, 16) + clipe(0, .9) + clipe(7.1) + clipe(15.1, .9), "braco": corpo(0, 8 - r - 1) + clipe(0, .9), "no": no, "ponta": ponta + corpo(4.4, 8 - r), "puxa": ponta}


# ---------------------------------------------------------------- itens
def itens():
    """Vidro redondo com um colar amarelo em cada emenda e um trilho embaixo: quase tudo e vidro, porque a graca e ver o item."""
    familia("logistica")
    def vidro(z0, z1):
        b = cano(3.6, z0, z1, "S", "S")
        for e in b:
            for k, t in list(e["f"].items()):
                if k in "ns":
                    del e["f"][k]
                    continue
                a = np.zeros((*t.shape[:2], 4), np.uint8)
                a[:] = (165, 222, 240, 58)
                a[0] = (225, 248, 255, 120)
                e["f"][k] = a
        return b
    trilho = lambda z0, z1: [pb(6, 3.7, z0, 10, 4.9, z1), cx(7.4, 4.8, z0, 8.6, 5.1, z1, "N"), cx(6.6, 11.3, z0, 9.4, 12, z1, "ST")]
    colar = lambda z: vazado(3.4, 4.9, z, z + 1, "BC") + vazado(3.4, 5.15, 0 if z == 0 else 15.6, .4 if z == 0 else 16, "Q")
    no = [pb(3.4, 3.4, 3.4, 12.6, 5.2, 12.6), pb(3.4, 11, 3.4, 12.6, 12.6, 12.6), cx(5.6, 5.1, 5.6, 10.4, 5.4, 10.4, "k"), pb(5.4, 12.6, 5.4, 10.6, 13.2, 10.6, branca), cx(7, 13.1, 7, 9, 13.4, 9, "N")]
    for x in (3.4, 11):
        for z in (3.4, 11):
            no.append(pb(x, 5.2, z, x + 1.6, 11, z + 1.6, branca))
    claro = np.zeros((6, 6, 4), np.uint8); claro[:] = (165, 222, 240, 58)
    no.append(dict(a=(4, 5.2, 4), b=(12, 11, 12), f={k: claro for k in "nsew"}, rot=None))
    boca = vazado(3.4, 6, 0, 1.4, "S") + vazado(3.4, 5.4, 1.4, 2.8, "BC")
    puxa = vazado(3.4, 6.6, 0, 1.6, "S") + vazado(3.4, 6.9, .5, 1.1, "Q") + vazado(3.4, 5.9, 1.6, 3.4, "BC") + [cx(7, 13.4, 1.8, 9, 14.2, 3.2, "N")]
    return {"reto": vidro(0, 16) + trilho(0, 16) + colar(0) + colar(15), "braco": vidro(0, 4) + trilho(0, 4) + colar(0), "no": no, "ponta": boca + vidro(2.8, 4) + trilho(2.8, 4), "puxa": puxa + vidro(3.4, 4)}


def vazado(r, R, z0, z1, lado):
    """Anel oco de oito lados deitado em z."""
    return anel(8, 8, r, R, z0, z1, lado[0] * 5 + "\n" + lado[-1] * 5, lado)


# ---------------------------------------------------------------- fluidos
def fluidos():
    familia("quimica")
    corpo = lambda z0, z1: cano(3.5, z0, z1, "S", "RS" + "ST" * max(0, round((z1 - z0 - 2) / 2)))
    verde = lambda z0, z1, r=4.8: cano(r, z0, z1, "C", "BC" if z1 - z0 > 1.2 else "B") + cano(r + .2, z0 + .45, z1 - .45, "Q", "Q")
    liquido = np.array([[(60, 190, 235)] * 6, [(120, 225, 250)] * 6, [(60, 190, 235)] * 6], np.uint8)
    visor = [pb(3.95, 6, 5, 12.05, 10, 11, lambda w, h: chapa(w, h, "ABCDE", False)), cx(3.8, 6.7, 5.9, 12.2, 9.3, 10.1, "k", e=liquido, w=liquido), pb(6, 3.95, 5, 10, 12.05, 11, lambda w, h: chapa(w, h, "ABCDE", False)), cx(6.7, 3.8, 5.9, 9.3, 12.2, 10.1, "k", u=liquido.transpose(1, 0, 2), d=liquido.transpose(1, 0, 2))]
    no = cily(8, 8, 3.8, 12.2, 4.6, cor_lisa("S"), "RSSSSTT") + cily(8, 8, 3.2, 4.4, 5.2, cor_lisa("C"), "CD") + cily(8, 8, 11.6, 12.8, 5.2, cor_lisa("B"), "BC") + cily(8, 8, 12.8, 13.4, 2.6, cor_lisa("Q"), "O") + cily(8, 8, 2.6, 3.2, 2.6, cor_lisa("Q"), "W")
    ponta = verde(0, 1.6, 5.8) + flange(5, 1.6, 2.8) + corpo(2.8, 5)
    puxa = verde(0, 1.6, 5.8) + flange(5, 1.6, 2.8) + corpo(2.8, 5) + [pb(6.4, 11, 2.6, 9.6, 13.4, 5)] + disco(8, 14.2, 2.2, 3.2, 4.4, cor_lisa("Q"), "OW") + disco(8, 14.2, 1, 2.9, 4.7, cor_lisa("S"), "S")
    return {"reto": corpo(0, 16) + verde(0, 1.5) + verde(14.5, 16) + visor, "braco": corpo(0, 4.4) + verde(0, 1.5), "no": no, "ponta": ponta, "puxa": puxa}


# ---------------------------------------------------------------- rede e fibra
def rede():
    familia("eletronica")
    def fio(x, y, z0, z1, tons):
        return [cx(x - 1.05, y - 1.05, z0, x + 1.05, y + 1.05, z1, tons)]
    corpo = lambda z0, z1: fio(6.75, 7.1, z0, z1, "BCD") + fio(9.25, 7.1, z0, z1, "CDE") + fio(8, 9.2, z0, z1, "ABC")
    clipe = lambda z: [pb(5, 5.4, z, 11, 10.8, z + 1.6, branca), cx(7.4, 10.7, z + .3, 8.6, 11.1, z + 1.3, "N")]
    no = [pb(4.8, 4.8, 4.8, 11.2, 11.2, 11.2, branca), pb(4.5, 7, 4.5, 11.5, 9, 11.5), cx(6, 11.1, 6.2, 10, 11.5, 9.8, "k"), cx(6.7, 11.4, 7.2, 7.7, 11.8, 8.8, "N"), cx(8.4, 11.4, 7.2, 9.4, 11.8, 8.8, "M")]
    ponta = [pb(4, 4, 0, 12, 12, 1.4), pb(4.8, 4.8, 1.4, 11.2, 11.4, 4.6, branca), cx(5.8, 11.3, 2, 6.8, 11.8, 3, "N"), cx(9.2, 11.3, 2, 10.2, 11.8, 3, "M")]
    return {"reto": corpo(0, 16) + clipe(7.2), "braco": corpo(0, 5) + clipe(1.2), "no": no, "ponta": ponta, "puxa": ponta}


def fibra():
    familia("ciencia")
    P.update(zip("ABCDE", map(T.H, "ffffff e8f4f8 bcd3dd 8aa3b2 5c7486".split())))
    corpo = lambda z0, z1: cano(1.25, z0, z1, "N", "NNMNN" if z1 - z0 > 8 else "NM")
    capa = lambda z0, z1: cano(2, z0, z1, "S", "RSST"[:max(1, round(z1 - z0))]) + cano(2.4, (z0 + z1) / 2 - .5, (z0 + z1) / 2 + .5, "Q", "Q")
    no = [pb(5.4, 5.4, 5.4, 10.6, 10.6, 10.6, branca), cx(5.2, 7.6, 5.2, 10.8, 8.4, 10.8, "Q")] + cily(8, 8, 5, 11, 1.7, cor_lisa("N"), "N")
    ponta = cano(3.6, 0, 1.2, "S", "S") + cano(3, 1.2, 2.2, "Q", "O") + cano(2.2, 2.2, 5, "S", "RST")
    return {"reto": corpo(0, 16) + capa(6.4, 9.6), "braco": corpo(0, 6) + capa(1, 3.4), "no": no, "ponta": ponta + corpo(4, 6), "puxa": ponta}


FAMILIAS_CABO = {"energy_cable": energia, "item_pipe": itens, "fluid_pipe": fluidos, "network_cable": rede, "fiber_optic_cable": fibra}
MAQUINAS = FAMILIAS_CABO
