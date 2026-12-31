"""Lote 2 das maquinas tek: a linha de producao no tek com cor. Bracos, esteiras, estante, montadora e bancada de hardware."""
import os

from cor_tek import *
from lote1_tek import VISTA


def faixa(h, w=6):
    """Lado de um elo: chapa pintada com um rasgo preto e o fio de luz dentro."""
    h, m = max(6, round(h)), w - 4
    fora = lambda a, c: a + c * (w - 2) + "D"
    return arte("\n".join([fora("A", "A"), fora("B", "C"), "Bk" + "k" * m + "kD", "Bk" + "L" * m + "kD"] + ["Bk" + "N" * m + "kD"] * max(1, h - 8) + ["Bk" + "L" * m + "kD", "Bk" + "k" * m + "kD", fora("B", "D"), fora("D", "E")][:h - 5]))


JUNTA = lambda q, t: "S" if q > .8 else "T" if q > .68 else "k" if q > .5 else "Q" if q > .34 else "N"                         # articulacao: anel branco e miolo aceso


def braco():
    """Braco robotico amarelo de fabrica. Pivos: (8, 0, 8) na base e (8, 8, 8) nas moveis."""
    familia("logistica")
    base = [pb(0, 0, 0, 16, 1.8, 16, grafite), pb(1.6, 1.8, 1.6, 14.4, 5, 14.4)]
    for x in (.3, 13.1):
        for z in (.3, 13.1):
            base.append(pb(x, 1.4, z, x + 2.6, 3.2, z + 2.6, branca))
    base += cily(8, 8, 5, 6, 7, cor_lisa("S"), "RT")
    luz = cily(8, 8, 6, 7, 6.6, cor_lisa("N"), "N")
    torre = cily(8, 8, 7, 10, 6.2, cor_lisa("C"), "ABCD")
    for x in (2.5, 11):
        torre.append(pb(x, 10, 4, x + 2.5, 16, 12))
    torre += [cx(5, 6.6, .2, 11, 11, 4, "RSTU", u="R", n=arte("RSSSST\nSkkkkT\nSkMNkT\nTUUUUU"))] + cilx(1.6, 14.4, 13, 8, 3.7, JUNTA, "RSTooooTSR")
    cima = []                                                                    # do ombro ao cotovelo
    for x in (4, 9.6):
        cima.append(pb(x, 8, 5.2, x + 2.4, 26, 10.8, e=faixa(18), w=faixa(18)))
    cima += [pb(6.4, 9, 6.2, 9.6, 25, 9.8, grafite)]
    for y in (12, 20.4):
        cima.append(pb(3.7, y, 4.9, 12.3, y + 1.3, 11.1, cinta))
    cima += cilx(2.8, 13.2, 26, 8, 4, JUNTA, "RSToooTSR")
    frente = [pb(5, 8, 5.4, 11, 17, 10.6, e=faixa(9, 5), w=faixa(9, 5)), pb(5.9, 17, 6.2, 10.1, 24, 9.8, branca), pb(4.7, 15.4, 5.1, 11.3, 17.4, 10.9, cinta)]
    frente += cilx(4.6, 11.4, 24, 8, 2.6, JUNTA, "RSoSR")
    garra = cily(8, 8, 3.5, 7, 2.6, cor_lisa("S"), "RST") + [pb(3.5, 2, 6, 12.5, 3.5, 10, cinta)]
    dedo = [cx(7.3, -2, 6.8, 8.7, 2, 9.2, "BCD"), cx(7.1, .6, 6.6, 8.9, 1.4, 9.4, "N")]
    pistao = [cx(6.8, 8, 6.8, 9.2, 18, 9.2, "oih"), cx(7.4, 17, 7.4, 8.6, 24, 8.6, "zyx")]
    solda = cily(8, 8, 3, 7, 2.4, cor_lisa("S"), "RST") + cily(8, 8, 1, 3, 1.4, cor_lisa("C"), "BD") + cily(8, 8, -1, 1, .7, cor_lisa("y"), "y") + cily(8, 8, -2, -1, 1, cor_lisa("N"), "NM")
    prensa = cily(8, 8, 3, 7, 3, cor_lisa("S"), "RST") + cily(8, 8, .5, 3, 1.5, cor_lisa("y"), "yx") + [pb(2.5, -2, 2.5, 13.5, .5, 13.5), cx(2.3, -.6, 2.3, 13.7, .1, 13.7, "N")]
    chave = cily(8, 8, 2, 7, 2.8, cor_lisa("S"), "RSTUU") + cily(8, 8, 1, 2, 3.1, cor_lisa("N"), "N")
    bit = [cx(7.2, -2, 7.2, 8.8, 1, 8.8, "yxw"), cx(6, -2, 7.4, 10, -1, 8.6, "zy")]
    return {"fixo": base, "light": luz, "turret": torre, "upper": cima, "fore": frente, "piston": pistao, "gripper": garra, "finger": dedo,
            "welder": solda, "press": prensa, "wrench": chave, "bit": bit}


def lona(seta=True):
    """Borracha escura com nervuras e uma seta de luz apontando para a frente (norte)."""
    g = [["h" if y % 4 else "g" for _ in range(12)] for y in range(16)]
    for y in range(16):
        g[y][0] = g[y][11] = "k"
    if seta:
        for k in range(4):
            for y in (3 + k, 11 + k):
                g[y][5 - k] = g[y][6 + k] = "N" if k == 0 else "M" if k < 3 else "L"
    return arte("\n".join("".join(l) for l in g))


def esteira():
    """Trilho amarelo com pes brancos. A lona e sempre a primeira peca, em (2, 4.6, 0): a ligada troca por uma animada."""
    familia("logistica")
    trilho = arte("AAAAAAAAAAAAAAAA\nBBCCCCCCCCCCCCBB\nCCkLMNNkkNNMLkCC\nDDDDDDDDDDDDDDDD\nEEEEEEEEEEEEEEEE")
    b = [cx(2, 4.6, 0, 14, 7, 16, "hg", u=lona(), d="h")]
    for x in (0, 14):
        b.append(cx(x, 3, 0, x + 2, 7.6, 16, "ABCDE", e=trilho, w=trilho))
        for z in (1.5, 11.5):
            b += [pb(x + .1, 0, z, x + 1.9, 3, z + 3, branca), pb(x - .05, 0, z - .5, x + 2.05, 1, z + 3.5, grafite)]
    for z in (2.5, 7, 11.5):
        b.append(cx(2, 3.4, z, 14, 4.6, z + 2, "yw"))
    return {"fixo": b}


def coluna(w, h=22):
    """Lado do portal: chapa pintada com um filete de luz curto no meio."""
    a = chapa(w, h)
    m = a.shape[1] // 2
    for y in range(6, 15):
        a[y, m - 2:m + 2] = P["k"]
        if 6 < y < 14:
            a[y, m - 1:m + 1] = P["N" if 8 < y < 12 else "M"]
    return a


def portal(z0=4, z1=12):
    """O portal vermelho da oficina por cima da esteira amarela: aqui se mexe no metal."""
    familia("metal")
    b = []
    for x in (-1.5, 15.5):
        b += [pb(x, 0, z0, x + 2, 22, z1, e=coluna(z1 - z0), w=coluna(z1 - z0)), pb(x - .4, 0, z0 - .4, x + 2.4, 2, z1 + .4, grafite), pb(x - .3, 17, z0 - .3, x + 2.3, 18.4, z1 + .3, cinta)]
    f = np.concatenate([chapa(20, 1), arte("BCkkkkkkkkkkkkkkkkCD\nBCkLMMNNNNNNNNMMLkCD\nDDkkkkkkkkkkkkkkkkDE"), arte("E" * 20)])
    b += [pb(-1.9, 21, z0 - .6, 17.9, 26, z1 + .6, n=f, s=f), pb(-2.2, 20.4, z0 - .9, 18.2, 21.4, z1 + .9, cinta)]
    for x in (-2.1, 15.9):
        b.append(pb(x, 22, z0 - .8, x + 2.2, 26.6, z1 + .8, branca))
    return b


def prensa_esteira():
    b = esteira()["fixo"] + portal() + cily(8, 8, 26, 28.4, 3.4, cor_lisa("Q"), "OQW") + cily(8, 8, 28.4, 29.4, 2.2, lambda q, t: "N" if q < .6 else "S", "RT")
    cab = cily(8, 8, 17, 24, 1.8, cor_lisa("y"), "zyxw") + [pb(3, 13.4, 3, 13, 17, 13, branca), cx(2.6, 12.6, 2.6, 13.4, 13.6, 13.4, "yw"), pb(2.7, 15.4, 2.7, 13.3, 16.4, 13.3, cinta), cx(2.9, 14.4, 2.9, 13.1, 15, 13.1, "N")]
    return {"fixo": b, "head": cab}


def separador():
    b = esteira()["fixo"]
    for x in (0, 14):
        b += [pb(x, 7.6, 6, x + 2, 15, 10), pb(x - .3, 7.6, 5.7, x + 2.3, 9, 10.3, cinta)]
    f = arte("RSSSSSSSSSSSSSST\nSSkLMNNNNNNMLkST\nTTTTTTTTTTTTTTTU")
    b += [pb(-.4, 14.4, 5.4, 16.4, 17.4, 10.6, branca, n=f, s=f), pb(1.4, 17.4, 6.4, 14.6, 18.2, 9.6)]
    b += cily(8, 8, 11.6, 14.4, 3, cor_lisa("C"), "BCD") + cily(8, 8, 11, 11.6, 2.2, cor_lisa("N"), "N") + cily(8, 8, 18.2, 19.8, 2.4, EIXO, "OQW")
    return {"fixo": b}


EIXO = lambda q, t: "N" if q < .35 else "k" if q < .5 else "S" if q < .85 else "T"
ANDARES = (0, 7.2, 14.5)


def estante():
    """Em partes: as que se encostam viram um movel so (o blockstate escolhe quais aparecem)."""
    familia("logistica")
    fio = lambda: arte("QOQQLMNNNNMLQQOQ")
    out = {"fixo": [cx(.4, y, .4, 15.6, y + 1.5, 15.6, "ST", u=chapa(15, 15, "RSSTT", False), d="T") for y in ANDARES]}
    for k, (x, z) in {"nw": (0, 0), "ne": (14.2, 0), "sw": (0, 14.2), "se": (14.2, 14.2)}.items():
        out[k] = [pb(x, 0, z, x + 1.8, 16, z + 1.8)]
    for k, (x0, z0, x1, z1) in {"north": (0, 0, 16, .4), "south": (0, 15.6, 16, 16), "west": (0, 0, .4, 16), "east": (15.6, 0, 16, 16)}.items():
        nsew = {"north": "n", "south": "s", "west": "w", "east": "e"}[k]
        out[k] = [cx(x0, y, z0, x1, y + 1.5, z1, "ST", u="S", d="T") for y in ANDARES]                                      # emenda com a vizinha
        g = (1.8, .1, 14.2, .4) if k == "north" else (1.8, 15.6, 14.2, 15.9) if k == "south" else (.1, 1.8, .4, 14.2) if k == "west" else (15.6, 1.8, 15.9, 14.2)
        borda = [cx(g[0], y + .1, g[1], g[2], y + 1.4, g[3], "Q", **{nsew: fio()}) for y in ANDARES]
        if k in ("west", "east"):
            borda += [pb(g[0], y + 1.5, g[1], g[2], ANDARES[i + 1], g[3], grade) for i, y in enumerate(ANDARES[:2])]
        out["borda_" + k] = borda
    return out


def montadora():
    familia("logistica")
    topo = [["h"] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            k = min(x, y, 15 - x, 15 - y)
            if k == 0: topo[y][x] = "A" if y == 0 or x == 0 else "D"
            elif k == 1: topo[y][x] = "C"
            elif k >= 3:
                topo[y][x] = "o" if (x - 3) % 3 == 0 or (y - 3) % 3 == 0 else "g"
    for i in (3, 6, 9, 12):
        for j in (3, 6, 9, 12):
            topo[i][j] = "L"
    b = base(3) + [pb(.8, 3, .8, 15.2, 13.6, 15.2), pb(.1, 13.4, .1, 15.9, 14.6, 15.9, cinta), pb(0, 14.6, 0, 16, 16, 16, u=arte("\n".join("".join(l) for l in topo)))]
    for x in (.1, 13.7):
        for z in (.1, 13.7):
            b.append(pb(x, 4, z, x + 2.2, 13.4, z + 2.2, branca))
    # janela da frente: a bancada acesa la dentro
    b += [pb(2.8, 4.2, .1, 13.2, 12.8, 1, branca), cx(3.8, 5.2, -.1, 12.2, 11.8, .5, "k", n=arte("kkkkkkkk\nkLLLLLLk\nkLMMMMLk\nkLMNNMLk\nkLMMMMLk\nkkkkkkkk\nQOQQQQOQ"))]
    b += [pb(.4, 5, 4, .9, 12, 12, grade), pb(15.1, 5, 4, 15.6, 12, 12, grade), pb(3.6, 5, 15.1, 12.4, 12, 15.6, grade)]
    arm = cily(8, 8, 16, 17.4, 1.9, cor_lisa("S"), "RT") + [cx(7.3, 17.2, 7.3, 8.7, 22, 8.7, "BCD"), cx(7.2, 21, 7.2, 8.8, 22.6, 13, "RT"), cx(7.5, 19.4, 11.6, 8.5, 21, 12.6, "QN")]
    return {"fixo": b, "braco": arm}


def bancada():
    """Bancada de hardware (tres blocos): azul de eletronica, tampo branco e o tapete escuro que o renderer usa."""
    familia("eletronica")
    e = []
    for x in (-15.6, 29.4):
        for z in (1, 13):
            e += [pb(x, 0, z, x + 2.2, 11, z + 2.2), pb(x - .2, 0, z - .2, x + 2.4, 1.6, z + 2.4, grafite)]
    tampo = arte("\n".join(["RRRRRRRRRRRRRRRR"] + ["SSSSSSSSSSSSSSSS" if y in (0, 12) else "ohhhhhhhhhhhhhho" if y % 5 else "ohggghggghggghho" for y in range(13)] + ["TTTTTTTTTTTTTTTT"] * 2))
    for x in (-16, 0, 16):
        e.append(pb(x, 12, 0, x + 16, 14, 16, branca, u=tampo))
        e.append(pb(x, 11, .1, x + 16, 12, 15.9, cinta))
        e.append(pb(x, 14, 14, x + 16, 28.8, 15.8, rebite_))
        e.append(pb(x, 29.4, 10.5, x + 16, 31.4, 15.8, rebite_, d="N"))
        e.append(cx(x, 28.8, 13.2, x + 16, 29.4, 15.9, "Q"))
    for x in (-14, 18):                                                          # gaveteiros
        e.append(pb(x, 1.4, 2.6, x + 12, 11, 14))
        for y in (2.2, 5.2, 8.2):
            e += [pb(x + .8, y, 2, x + 11.2, y + 2.5, 2.8, branca), cx(x + 4, y + .8, 1.6, x + 8, y + 1.6, 2.1, "N" if y > 8 else "QW")]
    # o monitor fica apagado: a onda, as etapas e o tapete sao desenhados pelo HwRenderer
    e += [pb(-3.6, 15.6, 13.7, 19.6, 28.8, 14.1, branca), cx(-2.8, 16.4, 13.6, 18.8, 28.4, 14.05, "54", n=painel(21.6, 12, miolo="g")), pb(-13.6, 18, 13.4, -4.4, 27, 14.1, funda), pb(20.4, 18, 13.4, 29.6, 27, 14.1, funda)]
    for i, x in enumerate((-12.6, -10.4, -8.2, -6)):                             # ferramentas no painel, cabos coloridos
        e += [cx(x, 22.4, 12.6, x + 1.2, 26, 13.6, ("OQW", "RST", "OQW", "BND")[i]), cx(x + .3, 19, 12.9, x + .9, 22.4, 13.5, "yx")]
    for y in (19, 21.6, 24.2):
        e += [pb(21, y, 12.6, 28.8, y + 1.9, 13.6, branca), cx(22, y + .5, 12.4, 23.4, y + 1.3, 12.9, "N"), cx(26, y + .5, 12.4, 27.4, y + 1.3, 12.9, "Q")]
    folga = lambda p: (min(max(p[0], -15.96), 31.96), *p[1:])                       # o jogo recusa modelo que passe de -16..32, e a luz fica .03 para fora
    return {"fixo": [dict(q, a=folga(q["a"]), b=folga(q["b"])) for q in e]}


rebite_ = lambda w, h: chapa(w, h, rebite=False)


def serra_esteira():
    b = esteira()["fixo"] + portal() + [pb(5.2, 16.6, 5, 6.8, 21, 11, branca), pb(9.2, 16.6, 5, 10.8, 21, 11, branca)] + cilx(2.6, 13.4, 28, 8, 2.4, cor_lisa("Q"), "OQWWWWQO") + [pb(6, 25.6, 5.4, 10, 30.6, 10.6, branca)]
    lam = disco(0, 0, 4.6, -.5, .5, lambda q, t: "x" if q > .88 else "w" if q > .5 else "M" if q > .38 else "Q", "w")
    lam += dentes(0, 0, 4.6, -.6, .6, 8, 0, 1.4, .8, "yx\nxw") + disco(0, 0, 1.2, -1.6, 1.6, cor_lisa("Q"), "OW")
    return {"fixo": b, "blade": virar(lam, "x", (0, 0, 0), (8, 12.5, 8))}


def filtro():
    b = esteira()["fixo"]
    for x in (-.3, 14):
        b += [pb(x, 7.6, 5.6, x + 2.3, 14, 10.4), pb(x - .3, 7.6, 5.3, x + 2.6, 9, 10.7, cinta)]
    b.append(pb(-.5, 13.4, 5.2, 16.5, 16, 10.8, branca))
    b += disco(8, 18.6, 3.6, 6.8, 9.2, lambda q, t: "C" if q > .82 else "k" if q > .7 else "M" if q > .48 else "k", "BCD")      # a lente que le o item
    b += [cx(7.2, 17.8, 6.6, 8.8, 19.4, 9.4, "N"), cx(2.2, 12.6, 7.4, 13.8, 13.4, 8.6, "NM"), pb(3.4, 16, 6.2, 5.2, 18, 9.8), pb(10.8, 16, 6.2, 12.6, 18, 9.8)]
    return {"fixo": b}


def elevador():
    familia("logistica")
    b = [cx(1, 0, 1, 15, 1, 15, "54", u=lona(False)[:, :12])]
    for x in (0, 14):
        for z in (0, 14):
            b.append(pb(x, 0, z, x + 2, 16, z + 2))
    for x0, z0, x1, z1 in ((2, 0, 14, 1.4), (2, 14.6, 14, 16), (0, 2, 1.4, 14), (14.6, 2, 16, 14)):
        b.append(pb(x0, 0, z0, x1, 1.6, z1, branca))
    sobe = arte("\n".join(["SSSS"] + (["kNNk", "MkkM", "kkkk", "kkkk", "kkkk"] * 3)[:14] + ["TTTT"]))                 # setinhas subindo
    for z in (.3, 14.9):
        b.append(cx(6, 0, z, 10, 16, z + .8, "S", n=sobe, s=sobe))
    return {"fixo": b}


def ponte():
    b = esteira()["fixo"]
    for x in (-.4, 14):
        b += [pb(x, 7.6, 3.6, x + 2.4, 17, 7.4), pb(x - .3, 11, 3.3, x + 2.7, 12.4, 7.7, cinta)]
    f = arte("RSSSSSSSSSSSSSST\nSSkLMNNNNNNMLkST\nTTTTTTTTTTTTTTTU")
    return {"fixo": b + [pb(-.6, 16.6, 3.2, 16.6, 19.4, 7.8, branca, n=f, s=f), pb(1, 19.4, 4, 15, 20.2, 7)]}


def braco_mecanico():
    """Braco pequeno: ombro em (y 7, z 8), cotovelo em (y 17, z 8), dedos de y 26,6 a 30."""
    familia("logistica")
    base = [pb(1, 0, 1, 15, 1.6, 15, grafite), pb(2, 1.6, 2, 14, 4, 14, n=arte("AAAAAAAAAAAA\nCkLMNNNNMLkD")), pb(1.6, 1.4, 11, 4, 4.3, 14.4, branca), pb(12, 1.4, 11, 14.4, 4.3, 14.4, branca)]
    anel_ = cily(8, 8, 4, 5, 5.6, cor_lisa("S"), "S")
    torre = cily(8, 8, 5, 6, 4.6, cor_lisa("C"), "C")
    for x in (3.8, 10.2):
        torre.append(pb(x, 5.5, 5.4, x + 2, 9.8, 10.6))
    torre += cilx(3.2, 12.8, 7, 8, 1.6, JUNTA, "S") + [pb(6, 6, 10.4, 10, 10, 14.4, branca, s=arte("SSSS\nkNNk\nkMMk\nTTTT"))]
    baixo = [pb(6.1, 6, 6.4, 9.9, 16, 9.6, e=faixa(10, 5), w=faixa(10, 5)), pb(5.8, 12.6, 6.1, 10.2, 13.8, 9.9, cinta)] + cilx(5, 11, 17, 8, 2.5, JUNTA, "RSooSR")
    cima = [pb(6.6, 18, 6.7, 9.4, 24.4, 9.3), cx(6.2, 20, 6.3, 9.8, 21, 9.7, "N"), pb(5, 25.2, 6.8, 11, 26.6, 9.2, cinta)] + cily(8, 8, 24, 25.4, 1.9, cor_lisa("S"), "S")
    dedo = [cx(5.1, 26.6, 7.2, 6.4, 28.6, 8.8, "ST"), cx(5.7, 28.6, 7.2, 7, 30, 8.8, "RS")]
    dedo2 = [cx(9.6, 26.6, 7.2, 10.9, 28.6, 8.8, "ST"), cx(9, 28.6, 7.2, 10.3, 30, 8.8, "RS")]
    return {"fixo": base, "anel": anel_, "torre": torre, "baixo": baixo, "cima": cima, "dedo": dedo, "dedo2": dedo2}


# ---------------------------------------------------------------- saida
def icone_braco():
    p = braco()
    e = p["fixo"] + p["light"] + p["turret"] + mover(p["upper"], (0, 5, 0)) + virar(p["fore"], "y", (8, 8, 8), (8, 31, 8))
    e += mover(p["gripper"] + mover(p["finger"], (-2.4, 0, 0)) + mover(p["finger"], (2.4, 0, 0)), (0, 23, -16))
    return encolher(e, .52, sobe=0)


def icone_braco_mecanico():
    p = braco_mecanico()
    e = p["fixo"] + p["anel"] + p["torre"] + p["baixo"] + virar(p["cima"] + p["dedo"] + p["dedo2"], "y", (8, 17, 8), (8, 17, 8))
    return encolher(e, .72)


BLOCO = {"parent": "minecraft:block/block"}
ESTEIRAS = {"conveyor": esteira, "belt_press": prensa_esteira, "belt_saw": serra_esteira, "belt_splitter": separador, "belt_filter": filtro, "belt_lift": elevador, "belt_bridge": ponte}
PECAS = {"belt_press": "head", "belt_saw": "blade"}


MAQUINAS = {"robot_arm": braco, "mechanical_arm": braco_mecanico, "auto_assembler": montadora, "warehouse_shelf": estante, "hw_bench": bancada, **ESTEIRAS}                # para o confere.py


def main():
    atlas, tex = T.Atlas(512), "lote2_tek"
    grava = T.grava

    def modelo(pecas, extra=None):
        return T.modelo(pecas, extra, atlas, tex)

    def aceso(pecas, apagadas, extra=None):
        """Modelo parado com a luz embutida (brilha sozinho, sem renderer)."""
        m, luz = modelo(apagadas, extra), modelo(T.casca(pecas, apagadas))
        for e in luz["elements"]:
            e["forge_data"] = {"block_light": 15, "sky_light": 15}
            for f in e["faces"].values():
                f.pop("tintindex", None)
        m["elements"] += luz["elements"]
        return m

    def em(estado, fazer):
        T.acende(estado)
        return fazer()

    # braco robotico e braco mecanico: o renderer acende as cascas
    for nome, fazer, icone in (("robot_arm", braco, icone_braco), ("mechanical_arm", braco_mecanico, icone_braco_mecanico)):
        off = em("off", fazer)
        for k, p in off.items():
            if (nome, k) != ("robot_arm", "light"):
                grava(f"models/block/{nome}{'' if k == 'fixo' else '_' + k}.json", modelo(p))
        for estado in ("on", "erro", "ia") if nome == "robot_arm" else ("on", "erro"):
            for k, p in em(estado, fazer).items():
                luz = T.casca(p, off[k])
                if luz:
                    grava(f"models/block/{nome}_{'luz' if k == 'fixo' else k}_{estado}.json", modelo(luz))
        T.acende("on")
        grava(f"models/item/{nome}.json", modelo(icone(), {"display": VISTA, "gui_light": "side"}))
    off = em("off", braco)
    grava("models/block/robot_arm_light.json", modelo(off["light"]))

    # montadora
    off = em("off", montadora)
    grava("models/block/auto_assembler.json", modelo(off["fixo"], BLOCO))
    grava("models/block/montadora_braco.json", modelo(off["braco"]))
    for estado in ("on", "erro"):
        p = em(estado, montadora)
        grava(f"models/block/auto_assembler_luz_{estado}.json", modelo(T.casca(p["fixo"], off["fixo"])))
        grava(f"models/block/montadora_braco_{estado}.json", modelo(T.casca(p["braco"], off["braco"])))
    T.acende("on")
    grava("models/item/auto_assembler.json", modelo(montadora()["fixo"], {"display": VISTA, "gui_light": "side"}))

    # esteiras: parada = apagada; andando = lona animada e luz embutida
    giro = {"north": 0, "east": 90, "south": 180, "west": 270}
    for nome, fazer in ESTEIRAS.items():
        off, on = em("off", fazer), em("on", fazer)
        eh_lona = lambda e: tuple(e["a"]) == (2, 4.6, 0)
        grava(f"models/block/{nome}.json", modelo(off["fixo"], BLOCO))
        T.acende("on")
        m = aceso([e for e in on["fixo"] if not eh_lona(e)], [e for e in off["fixo"] if not eh_lona(e)], BLOCO)
        if any(eh_lona(e) for e in off["fixo"]):
            m["textures"].update(lona="modtek:block/conveyor_belt_on", seta="modtek:block/conveyor_belt_on_luz")
            base = modelo([e for e in off["fixo"] if eh_lona(e)])["elements"][0]
            base["faces"]["up"] = {"uv": [2, 0, 14, 16], "texture": "#lona"}
            m["elements"] += [base, {"from": [2, 7.02, 0], "to": [14, 7.02, 16], "forge_data": {"block_light": 15, "sky_light": 15},
                                     "faces": {"up": {"uv": [2, 0, 14, 16], "texture": "#seta"}}}]
        grava(f"models/block/{nome}_on.json", m)
        if nome in PECAS:
            grava(f"models/block/{nome}_{PECAS[nome]}.json", aceso(on[PECAS[nome]], off[PECAS[nome]]))
        T.acende("on")
        grava(f"models/item/{nome}.json", modelo(sum(fazer().values(), []), {"display": VISTA, "gui_light": "side"}))
        grava(f"blockstates/{nome}.json", {"variants": {f"facing={f},running={r}": {"model": f"modtek:block/{nome}{'_on' if r == 'true' else ''}", **({"y": y} if y else {})}
                                                        for f, y in giro.items() for r in ("false", "true")}})
    # a lona andando: 8 quadros, 2 pixels por tick
    T.acende("on")
    cheia, lisa = lona(), lona(False)
    quadro = lambda a: np.pad(a, ((0, 0), (2, 2), (0, 0)), mode="edge")
    seta = np.dstack([cheia, (cheia != lisa).any(2).astype(np.uint8) * 255])
    for nome, a in (("conveyor_belt_on", quadro(lisa)), ("conveyor_belt_on_luz", np.pad(seta, ((0, 0), (2, 2), (0, 0))))):
        T.Image.fromarray(np.concatenate([np.roll(a, -2 * k, 0) for k in range(8)])).save(os.path.join(T.ASSETS, "textures", "block", nome + ".png"))
        grava(f"textures/block/{nome}.png.mcmeta", {"animation": {"frametime": 1}})

    # estante e bancada: sempre acesas
    off, on = em("off", estante), em("on", estante)
    for k in off:
        grava(f"models/block/warehouse_shelf{'' if k == 'fixo' else '_' + k}.json", aceso(on[k], off[k]))
    partes = [{"apply": {"model": "modtek:block/warehouse_shelf"}}]
    for k, (a, c) in {"nw": ("north", "west"), "ne": ("north", "east"), "sw": ("south", "west"), "se": ("south", "east")}.items():
        partes.append({"when": {a: "false", c: "false"}, "apply": {"model": "modtek:block/warehouse_shelf_" + k}})
    for k in ("north", "south", "west", "east"):
        partes += [{"when": {k: "true"}, "apply": {"model": "modtek:block/warehouse_shelf_" + k}}, {"when": {k: "false"}, "apply": {"model": "modtek:block/warehouse_shelf_borda_" + k}}]
    grava("blockstates/warehouse_shelf.json", {"multipart": partes})
    T.acende("on")
    grava("models/item/warehouse_shelf.json", modelo([e for k, p in estante().items() if k not in ("north", "south", "west", "east") for e in p], {"display": VISTA, "gui_light": "side"}))
    off, on = em("off", bancada), em("on", bancada)
    grava("models/block/hw_bench.json", aceso(on["fixo"], off["fixo"], BLOCO))
    T.acende("on")
    grava("models/item/hw_bench.json", modelo(encolher(bancada()["fixo"], .34, sobe=3), {"display": VISTA, "gui_light": "side"}))
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))


if __name__ == "__main__":
    main()
