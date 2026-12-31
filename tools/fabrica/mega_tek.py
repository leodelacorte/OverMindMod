"""As mega industrias (Prensa, Triturador e Alto-forno) no tek com cor.

A carcaca e neutra (branca e grafite) porque serve para as tres; quando a estrutura fecha, as carcacas dos quatro cantos de cima somem
(o meio fica a vista) e o renderer desenha a base
inteira e a maquina de cada uma, na cor da funcao. Os dois usam o bloco do meio como origem e a
frente e o norte, entao a estrutura 3x3 vai de -16 a 32.
"""
import os

from cor_tek import *
from lote1_tek import VISTA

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


OURO = "OQW"


def barril(x, z, r, y0, y1, tex, topo="C"):
    """Tambor de oito lados com chapa desenhada em cada lado (o cily so sabe fazer degrade)."""
    b = cily(x, z, y0, y1, r, cor_lisa(topo), topo)
    for e in b:
        larga = e["b"][0] - e["a"][0] > e["b"][2] - e["a"][2]
        t = tex(max(1, round(2 * r * .4142)), max(1, round(y1 - y0)))
        for k in ("ew" if larga else "ns"):
            e["f"][k] = t
    return b


def placa(tons="ABCDE"):
    """Chapa com rebite dourado nos cantos, como a dos reatores."""
    def f(w, h):
        a = chapa(w, h, tons, False)
        if h >= 5 and w >= 6:
            for y in (1, h - 2):
                for x in (1, w - 2):
                    a[y, x] = P["O"]
        return a
    return f


def aro_ouro(x, z, r, y, h=1.6):
    """Cinta dourada com rebites, dando a volta."""
    def f(w, h_):
        a = arte("\n".join((("Q" * w), ("W" * w))[:max(1, h_)]))
        a[0, w // 4] = a[0, w - 1 - w // 4] = P["O"]
        return a
    return barril(x, z, r, y, y + h, f, "Q")


def fio_luz(x, z, r, y, h=1):
    return cily(x, z, y, y + h, r, cor_lisa("M"), "N")


def coluna(x, z, y0, y1, tons="zyyx"):
    """Coluna fina e redonda com sapata, anel no meio e capitel dourado."""
    m = (y0 + y1) / 2
    b = cily(x, z, y0, y1, 1.9, cor_lisa(tons[1]), tons)
    b += [pb(x - 3, y0, z - 3, x + 3, y0 + 3.4, z + 3, grafite), pb(x - 2.6, y0 + 3.4, z - 2.6, x + 2.6, y0 + 4.8, z + 2.6, cinta)]
    b += [pb(x - 2.5, m - 1.6, z - 2.5, x + 2.5, m + 1.6, z + 2.5, placa("OQQWW")), pb(x - 2.7, y1 - 3, z - 2.7, x + 2.7, y1, z + 2.7, cinta)]
    return b


CANTOS = [(MIN + 3.2, MIN + 3.2), (MAX - 3.2, MIN + 3.2), (MIN + 3.2, MAX - 3.2), (MAX - 3.2, MAX - 3.2)]


def base_inteira(nome):
    """A base 3x3 vira uma peca so: rodape, paineis, fio de luz continuo e piso de grade."""
    familia(FAMILIA[nome])
    painel_ = np.concatenate([chapa(16, 9, "ghhgg", False) for _ in range(3)], axis=1)
    for i in range(3):
        for y in (1, 7):
            for x in (1, 14):
                painel_[y, i * 16 + x] = P["Q"]
    piso = np.array([[P["o" if y % 3 == 0 else "g" if y % 3 == 1 else "h"] for _ in range(44)] for y in range(44)], np.uint8)
    b = [pb(MIN, 0, MIN, MAX, 2.4, MAX, grafite), pb(MIN + .5, 2.4, MIN + .5, MAX - .5, 11, MAX - .5, **{k: painel_[:, :47] for k in "nsew"})]
    b += [cx(MIN + .3, 11, MIN + .3, MAX - .3, 12.2, MAX - .3, "N", u=None, d=None), pb(MIN, 12.2, MIN, MAX, 15, MAX), pb(MIN + 2, 15, MIN + 2, MAX - 2, 15.6, MAX - 2, u=piso)]
    for x in (MIN - .01, MAX - 5):                                                # sapatas dos cantos
        for z in (MIN - .01, MAX - 5):
            b += [pb(x, 0, z, x + 5.01, 15.8, z + 5.01, placa()), pb(x - .03, 1.6, z - .03, x + 5.03, 3, z + 5.03, cinta)]
    return b


def controlador(nome):
    """O console sai para a frente da base: armario branco e a tela inclinada, igual aos reatores."""
    familia(FAMILIA[nome])
    arm = chapa(12, 9, "RSSTU", False)
    for x in range(3, 9): arm[3, x] = P["M"]
    for x in range(3, 7): arm[5, x] = P["U"]
    b = [pb(.4, 0, .6, 15.6, 15.4, 15.4, grafite), pb(2, 0, -4, 14, 1.4, 1, grafite), pb(2, 1.4, -3.6, 14, 10.4, 1, n=arm), pb(1.6, 10.4, -4, 14.4, 11.6, 1, cinta)]
    tela = arte("AAAAAAAAAAAAAA\nAkkkkkkkkkkkkD\nAkMkkkkNkkkkkD\nAkMkNkkNkMkkkD\nAkMkNkMNkMkNkD\nAkMkNkMNkMkNkD\nAkkkkkkkkkkkkD\nDDDDDDDDDDDDDD")
    b.append(cx(1, 11.4, -2.6, 15, 19.4, -.6, "C", n=tela, u="A", rot=("x", 22.5), o=(8, 11.4, -1.6)))
    return {"fixo": b}


# ---------------------------------------------------------------- prensa: quatro colunas cromadas e um cilindro enorme
def prensa():
    familia("metal")
    b = barril(8, 8, 15, 15.6, 18.6, placa("ghhgg"), "h") + fio_luz(8, 8, 14.2, 18.6) + barril(8, 8, 13.6, 19.6, 21.6, lambda w, h: chapa(w, h, "yxxwv", False), "x")
    for x, z in CANTOS:
        b += coluna(x, z, 15.6, 47)
    faixa = np.concatenate([chapa(46, 1), np.repeat(np.array([[P["L"]] * 6 + [P["M"]] * 8 + [P["N"]] * 18 + [P["M"]] * 8 + [P["L"]] * 6], np.uint8), 1, 0), chapa(46, 4)[1:]])
    b += [pb(MIN + .6, 47, MIN + .6, MAX - .6, 52, MAX - .6, **{k: faixa for k in "nsew"}), pb(MIN, 46, MIN, MAX, 47.4, MAX, cinta), pb(MIN + .1, 52, MIN + .1, MAX - .1, 53.2, MAX - .1, grafite)]
    b += barril(8, 8, 15, 53.2, 56, placa(), "C") + aro_ouro(8, 8, 15.5, 55.6, 1.8)
    b += barril(8, 8, 13, 57.4, 71, manometro, "S") + aro_ouro(8, 8, 13.6, 60) + aro_ouro(8, 8, 13.6, 68.6)
    b += barril(8, 8, 11, 71, 74, placa(), "C") + barril(8, 8, 7.4, 74, 76.4, placa(), "C") + aro_ouro(8, 8, 4.6, 76.4, 1.6) + fio_luz(8, 8, 3.2, 78, 1.4)
    for x in (MIN + 3.2, MAX - 3.2):                                              # canos que alimentam o cilindro
        b += cily(x, 8, 53, 63, 2, cor_lisa("Q"), "OQQW") + cilx(min(x, 8), max(x, 8), 63.6, 8, 1.8, cor_lisa("Q"), "Q") + [pb(x - 2.6, 61.4, 5.4, x + 2.6, 66, 10.6, placa("OQQWW")), pb(x - 3, 53, 5, x + 3, 55, 11, grafite)]
    return b


def manometro(w, h):
    a = chapa(w, h, "RSSTU", False)
    if h > 9:
        m = w // 2
        a[4:9, m - 3:m + 3] = P["k"]
        a[5, m - 2:m + 2], a[6:8, m - 2:m + 2] = P["M"], P["N"]
    return a


def martelo():
    """Base em y 0. A haste entra no cilindro."""
    familia("metal")
    b = barril(8, 8, 12.6, 0, 3, lambda w, h: chapa(w, h, "zyxxw", False), "y") + fio_luz(8, 8, 12, 3) + barril(8, 8, 13.4, 4, 10, placa(), "C") + aro_ouro(8, 8, 13.8, 9, 1.8)
    return b + barril(8, 8, 9, 10.8, 13.4, placa("RSSTU"), "S") + cily(8, 8, 13.4, 30, 4.4, cor_lisa("y"), "yyxyyx")


# ---------------------------------------------------------------- triturador: dois tambores dentados, engrenagens na frente e um funil redondo
def triturador():
    familia("mina")
    b = []
    for x, z in CANTOS:
        b += coluna(x, z, 15.6, 44, "SSRS")
    for z in (MIN + 6.8, MAX - 4.6):                                              # travessas que seguram os eixos
        b += [pb(-10, 25.5, z, 26, 30.5, z + 3), pb(-10.2, 24.9, z - .3, 26.2, 26.1, z + 3.3, cinta)]
    for a, c in ((MIN + .6, MIN + 5.6), (MAX - 5.6, MAX - .6)):
        b += [pb(MIN + .6, 43, a, MAX - .6, 47, c), pb(a, 43, MIN + 5.6, c, 47, MAX - 5.6)]
    f = lambda w, h: placa()(w, h)
    for r, R, y, h in ((13.4, 17, 46, 5), (16, 19.6, 51, 5), (18.8, 22, 56, 4)):
        b += gola(r, R, y, y + h, f)
    b += gola(18.4, 22.8, 60, 62, lambda w, h: arte("Q" * w + "\n" + "W" * w), "O") + gola(16.4, 20, 50.6, 51.6, lambda w, h: arte("N" * w), "N")
    return b


def gola(r, R, y0, y1, tex, cima="A"):
    """Anel largo de oito lados em pe, oco, com a chapa desenhada por fora e a sombra por dentro."""
    b = anelh(8, 8, r, R, y0, y1 - y0, "CCD")
    for e in b:
        dx, dz = e["b"][0] - e["a"][0], e["b"][2] - e["a"][2]
        w = max(dx, dz)
        for k in ("ns" if dx > dz else "ew"):
            e["f"][k] = tex(max(1, round(w)), max(1, round(y1 - y0)))
        e["f"]["u"] = cor(cima, max(1, round(dx)), max(1, round(dz)))
    return b


def tambor():
    """Rolo dentado grosso, deitado em z, girando em (8, 8)."""
    familia("mina")
    b = disco(8, 8, 6.4, -9.6, 26.4, cor_lisa("w"), "wvwvwvwvwvwvwvwv")
    for i in range(5):
        z = -5 + 6 * i
        b += disco(8, 8, 7.8, z, z + 3.6, cor_lisa("x"), "yxxw") + dentes(8, 8, 7.8, z + .3, z + 3.3, 8 if i % 2 else 4, 0, 2.6, 1.6, "zy\nyx\nxw")
    return b


def engrenagem():
    """Na frente de cada tambor; gira junto. Plano z -13 a -10."""
    familia("mina")
    b = disco(8, 8, 8, -13, -10, cor_lisa("Q"), "OQW") + dentes(8, 8, 8, -12.8, -10.2, 8, 0, 2.8, 1.8, "OQ\nQQ\nQW")
    return b + disco(8, 8, 6, -13.3, -9.8, cor_lisa("W"), "W") + disco(8, 8, 4.4, -13.8, -9.8, cor_lisa("S"), "RT") + disco(8, 8, 2.2, -14.3, -9.8, cor_lisa("N"), "N")


# ---------------------------------------------------------------- alto-forno: torre redonda de ceramica com o metal aceso nas janelas
def forno():
    familia("metal")
    fogo()
    b = barril(8, 8, 19, 15.6, 19, placa("ghhgg"), "h") + aro_ouro(8, 8, 18, 19, 1.4)
    b += barril(8, 8, 15.4, 20.4, 40, janela, "S") + aro_ouro(8, 8, 16, 21.4) + aro_ouro(8, 8, 16, 38.4, 1.8)
    for r, y0, y1 in ((15, 40, 44), (13, 44, 48), (10.8, 48, 52)):
        b += barril(8, 8, r, y0, y1, placa(), "B")
    b += aro_ouro(8, 8, 11.2, 51.4, 1.6) + barril(8, 8, 8.6, 53, 64, placa("RSSTU"), "S") + aro_ouro(8, 8, 9.2, 57) + gola(7.2, 10.2, 64, 67, placa(), "A") + cily(8, 8, 64, 65, 7.4, cor_lisa("e"), "d")
    b += gola(19.4, 22.4, 42, 45, lambda w, h: arte("\n".join(("O" * w, "Q" * w, "W" * w)[:h])), "O")   # o anel de ar quente em volta
    for x, z in CANTOS:                                                           # postes de luz: nao seguram nada, iluminam o patio
        b += [pb(x - 3, 15.6, z - 3, x + 3, 19, z + 3, grafite), pb(x - 2.6, 19, z - 2.6, x + 2.6, 20.4, z + 2.6, cinta), pb(x - 2.6, 29, z - 2.6, x + 2.6, 30.4, z + 2.6, cinta), pb(x - 2, 35, z - 2, x + 2, 36.4, z + 2, placa())]
        b += cily(x, z, 20.4, 29, 1.9, cor_lisa("S"), "SSRS") + [cx(x - 1.6, 30.4, z - 1.6, x + 1.6, 35, z + 1.6, "NNM")]
    for x0, z0, x1, z1 in ((-13, 6, -7, 10), (23, 6, 29, 10), (6, -13, 10, -7), (6, 23, 10, 29)):   # bicos que sopram para dentro
        b.append(pb(x0, 34, z0, x1, 37.4, z1, placa("OQQWW")))
    for x, z in ((-12.8, 8), (28.8, 8), (8, -12.8), (8, 28.8)):
        b += cily(x, z, 34, 43, 1.9, cor_lisa("Q"), "OQQW")
    # a bica: o metal escorre para a forma na frente
    b += [pb(4, 20, -13, 12, 21.6, -6, grafite), cx(5.4, 21.6, -13, 10.6, 22.2, -6, "ed")]
    return b


def fogo():
    """O metal so acende trabalhando; parado vira carvao."""
    aceso = P["N"] == T.H(T.LUZ["on"][2])
    P.update({"d": T.H("ff6a14" if aceso else "2c1a1c"), "e": T.H("ffab2e" if aceso else "3b2323"), "f": T.H("fff2a8" if aceso else "4c2d29")})


def janela(w, h):
    a = chapa(w, h, "RSSTU", False)
    m = w // 2
    for y in range(4, h - 4):
        for x in range(m - 3, m + 3):
            borda = y in (4, h - 5) or x in (m - 3, m + 2)
            q = (y - 4) / (h - 9)
            a[y, x] = P["k" if borda else "f" if q > .75 else "e" if q > .4 else "d"]
    return a


def alturas(nome, pecas):
    """O jogo so aceita -16 a 32 por modelo: o corpo vai com y 0 = 31 e o topo com y 0 = 64."""
    corpo, topo = [e for e in pecas if e["b"][1] <= 62.9], [e for e in pecas if e["b"][1] > 62.9]
    out = {nome + "_corpo": mover(corpo, (0, -31, 0))}
    if topo:
        out[nome + "_topo"] = mover(topo, (0, -64, 0))
    return out


def partes():
    out = {n + "_base": base_inteira(n) for n in FAMILIA}
    for n, f in (("mega_press", prensa), ("mega_crusher", triturador), ("mega_furnace", forno)):
        out.update(alturas(n, f()))
    return {**out, "mega_martelo": martelo(), "mega_tambor": tambor() + engrenagem()}


def inteira(n):
    c = base_inteira(n) + mover(controlador(n)["fixo"], (0, 0, -16))
    if n == "mega_press":
        return c + prensa() + mover(martelo(), (0, 28, 0))
    if n == "mega_crusher":
        return c + triturador() + sum((mover(tambor() + engrenagem(), (10 * sg, 20, 0)) for sg in (-1, 1)), [])
    return c + forno()


MAQUINAS = {"industrial_casing": carcaca_industrial, **{n: (lambda n=n: controlador(n)) for n in FAMILIA}, "mega": partes}


def main():
    atlas, tex = T.Atlas(1024), "mega_tek"
    soltas = lambda: {**{n: controlador(n)["fixo"] for n in FAMILIA}, **partes()}
    T.acende("off")
    off = soltas()
    T.grava("models/block/industrial_casing.json", T.modelo(carcaca_industrial()["fixo"], {"parent": "minecraft:block/block"}, atlas, tex))
    for k, p in off.items():
        T.grava(f"models/block/{k}.json", T.modelo(p, {"parent": "minecraft:block/block"} if k in FAMILIA else None, atlas, tex))
    com_luz = []
    for estado in ("on", "erro"):
        T.acende(estado)
        for k, p in soltas().items():
            luz = T.casca(p, off[k])
            nome = (k + "_luz" if k in FAMILIA else k) + "_" + estado              # vazia tambem: o renderer pede as duas
            com_luz.append(nome)
            T.grava(f"models/block/{nome}.json", T.modelo(luz, None, atlas, tex))
    T.acende("on")
    for n in FAMILIA:                                                              # o icone e a maquina inteira em miniatura
        T.grava(f"models/item/{n}.json", T.modelo(encolher(inteira(n), .25), {"display": VISTA, "gui_light": "side"}, atlas, tex))
    T.grava("blockstates/industrial_casing.json", {"variants": {"": {"model": "modtek:block/industrial_casing"}}})
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))
    return sorted(list(partes()) + com_luz)


if __name__ == "__main__":
    main()
