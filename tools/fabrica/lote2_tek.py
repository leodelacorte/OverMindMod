"""Lote 2 das maquinas tek: a linha de producao. Bracos, esteiras, estante, montadora e bancada de hardware."""
from tek import *


def cilx(x0, x1, y, z, r, fn, lado):
    return virar(disco(0, 0, r, x0, x1, fn, lado), "x", (0, 0, 0), (0, y, z))


def cily(x, z, y0, y1, r, fn, lado):
    return virar(disco(0, 0, r, y0, y1, fn, lado), "y", (0, 0, 0), (x, 0, z))


TAMPA = lambda q, t: "5" if q > .82 else "h" if q > .55 else "N" if q < .35 else "g"      # eixo com o miolo aceso
LISA = lambda q, t: "5" if q > .85 else "o" if q > .5 else "i"
FAIXA = lambda h: arte("\n".join(["5oggo5"] * 2 + ["5oLMo5"] + ["5oMNo5"] * max(1, h - 6) + ["5oLMo5"] + ["5oggo5"] * 2))


def braco():
    """Braco robotico. Pecas com os mesmos pivos de antes: (8, 0, 8) na base e (8, 8, 8) nas moveis."""
    base = [cx(0, 0, 0, 16, 1.6, 16, "54", u="painel")] + carcaca(1.5, 1.4, 1.5, 14.5, 5, 14.5, luz=False) + cily(8, 8, 5, 6, 7, LISA, "5")
    luz = cily(8, 8, 6, 7, 6.6, lambda q, t: "N", "N")
    torre = cily(8, 8, 7, 10, 6.2, LISA, "5oi")
    for x in (2.5, 11):
        torre.append(cx(x, 10, 4, x + 2.5, 16, 12, "painel", u="6"))
    torre += [cx(5, 6.5, 0, 11, 11, 4, "painel", n="luz", u="6")] + cilx(1.6, 14.4, 13, 8, 3.7, TAMPA, "65oiiiio56")
    cima = []                                                                    # do ombro ao cotovelo
    for x in (4, 9.6):
        cima.append(cx(x, 8, 5.2, x + 2.4, 26, 10.8, "654", e=FAIXA(18), w=FAIXA(18)))
    cima += [cx(6.4, 9, 6.2, 9.6, 25, 9.8, "4oi")] + cilx(2.8, 13.2, 26, 8, 4, TAMPA, "65oiiio56")
    frente = [cx(5, 8, 5.4, 11, 17, 10.6, "654", e=FAIXA(9), w=FAIXA(9)), cx(5.9, 17, 6.2, 10.1, 24, 9.8, "54o"), cx(4.7, 15.4, 5.1, 11.3, 17.4, 10.9, "65")]
    frente += cilx(4.6, 11.4, 24, 8, 2.6, TAMPA, "5oho5")
    garra = cily(8, 8, 3.5, 7, 2.6, LISA, "5oi") + [cx(3.5, 2, 6, 12.5, 3.5, 10, "65")]
    dedo = [cx(7.3, -2, 6.8, 8.7, 2, 9.2, "yxwv"), cx(7.1, .6, 6.6, 8.9, 1.4, 9.4, "N")]
    pistao = [cx(6.8, 8, 6.8, 9.2, 18, 9.2, "oih"), cx(7.4, 17, 7.4, 8.6, 24, 8.6, "yx")]
    solda = cily(8, 8, 3, 7, 2.4, LISA, "5oi") + cily(8, 8, 1, 3, 1.4, LISA, "65") + cily(8, 8, -1, 1, .7, LISA, "y") + cily(8, 8, -2, -1, 1, lambda q, t: "N", "NM")
    prensa = cily(8, 8, 3, 7, 3, LISA, "5oi") + cily(8, 8, .5, 3, 1.5, LISA, "yx") + [cx(2.5, -2, 2.5, 13.5, .5, 13.5, "xwv"), cx(2.3, -.6, 2.3, 13.7, .1, 13.7, "N")]
    chave = cily(8, 8, 2, 7, 2.8, LISA, "5oihh") + cily(8, 8, 1, 2, 3.1, LISA, "N")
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


TRILHO = lambda: arte("6666666666666666\n4444444444444444\nLMNNNNMLLMNNNNML\ngggggggggggggggg\n3333333333333333")


def esteira():
    b = [cx(2, 4.6, 0, 14, 7, 16, "hg", u=lona(), d="h")]
    for x in (0, 13.8):
        b.append(cx(x, 3, 0, x + 2.2, 7.6, 16, "65432", e=TRILHO(), w=TRILHO()))
        for z in (1.5, 11.5):
            b += [cx(x + .2, 0, z, x + 2, 3, z + 3, "oih"), cx(x, 0, z - .5, x + 2.2, .9, z + 3.5, "54")]
    for z in (2.5, 7, 11.5):
        b.append(cx(2, 3.4, z, 14, 4.6, z + 2, "5o"))
    return {"fixo": b}


def portal(z0=4, z1=12, topo=True):
    b = []
    for x in (-1.5, 15.5):
        b += [cx(x, 0, z0, x + 2, 22, z1, "654", e=FAIXA(22) if z1 - z0 < 7 else coluna(z1 - z0), w=coluna(z1 - z0)), cx(x - .4, 0, z0 - .4, x + 2.4, 2, z1 + .4, "54")]
    return b + ([cx(-1.9, 21, z0 - .6, 17.9, 27, z1 + .6, "luz", u="painel", d="escuro")] if topo else [])


def coluna(w):
    """Coluna do portal: moldura de aco e um filete de luz de cima a baixo."""
    w = round(w)
    m = (w - 1) // 2
    linha = lambda c: "5" + "o" + "g" * (m - 2) + c * (w - 2 * m) + "g" * (m - 2) + "o" + "5"
    return arte("\n".join(["5" * w] + [linha("g")] * 2 + [linha("L")] + [linha("M")] * 2 + [linha("N")] * 9 + [linha("M")] * 2 + [linha("L")] + [linha("g")] * 3 + ["4" * w]))


def prensa_esteira():
    p = portal()
    cab = cily(8, 8, 17, 24, 1.8, LISA, "yxwv") + [cx(3, 13.4, 3, 13, 17, 13, "painel", u="6"), cx(2.6, 12.6, 2.6, 13.4, 13.6, 13.4, "yw"), cx(2.8, 14.6, 2.8, 13.2, 15.4, 13.2, "N")]
    return {"fixo": esteira()["fixo"] + p, "head": cab}


def separador():
    b = esteira()["fixo"]
    for x in (0, 14):
        b.append(cx(x, 7.6, 6, x + 2, 15, 10, "654"))
    b += [cx(-.4, 14.4, 5.4, 16.4, 17.4, 10.6, "6" , u="painel", **{k: arte("6666666666666666\nLMMNNNNNNNNNNMML\n4444444444444444") for k in "nsew"})]
    b += cily(8, 8, 11.6, 14.4, 3, lambda q, t: "5" if q > .8 else "N" if q < .55 else "g", "5oi")
    return {"fixo": b}


def estante():
    b = []
    for y in (0, 7.2, 14.5):
        fio = arte("6666666666666666\nLMMNNNNNNNNNNMML" + "\n4444444444444444")
        b.append(cx(.4, y, .4, 15.6, y + 1.2, 15.6, "64", u="painel", n=fio[1:2], s=fio[1:2], e=fio[1:2], w=fio[1:2]))
        b.append(cx(.2, y + .9, .2, 15.8, y + 1.5, 15.8, "6", u="painel"))
    for x in (0, 14.2):
        for z in (0, 14.2):
            b.append(cx(x, 0, z, x + 1.8, 16, z + 1.8, "654"))
    for x in (.5, 15):
        b.append(cx(x, 1, 2, x + .4, 15, 14, "painel"))
    return {"fixo": b}


def montadora():
    topo = [["h"] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            k = min(x, y, 15 - x, 15 - y)
            if k == 0: topo[y][x] = "5"
            elif k == 1: topo[y][x] = "o"
            elif k >= 3:
                topo[y][x] = "o" if (x - 3) % 3 == 0 or (y - 3) % 3 == 0 else "g"
    for i in (3, 6, 9, 12):
        for j in (3, 6, 9, 12):
            topo[i][j] = "L"
    b = carcaca(0, 0, 0, 16, 16, 16, topo=arte("\n".join("".join(l) for l in topo)))
    # janela da frente: a bancada acesa la dentro
    b += [cx(2.6, 4, -.15, 13.4, 12.6, 1, "painel"), cx(3.8, 5.2, -.3, 12.2, 11.4, .5, "k", n=arte("gggggggg\ngLLLLLLg\ngLMMMMLg\ngLMNNMLg\ngLMMMMLg\ngggggggg"))]
    arm = cily(8, 8, 16, 17.4, 1.9, LISA, "54") + [cx(7.3, 17.2, 7.3, 8.7, 22, 8.7, "654"), cx(7.2, 21, 7.2, 8.8, 22.6, 13, "65"), cx(7.5, 19.4, 11.6, 8.5, 21, 12.6, "yN")]
    return {"fixo": b, "braco": arm}


def bancada():
    e = []
    for x in (-15.6, 29.6):
        e += [cx(x, 0, 1, x + 2, 11, 3, "654"), cx(x, 0, 13, x + 2, 11, 15, "654")]
    beira = arte("6666666666666666\nLMNNNNNNNNNNNNML\n3333333333333333")
    tampo = arte("\n".join(["oooooooooooooooo"] + ["ohhhhhhhhhhhhhho" if y % 5 else "ohggghggghggghho" for y in range(14)] + ["oooooooooooooooo"]))
    for x in (-16, 0, 16):
        e.append(cx(x, 11, 0, x + 16, 14, 16, "654", n=beira, u=tampo))
        e.append(cx(x, 14, 14, x + 16, 30, 15.8, "painel", u="6"))
        e.append(cx(x, 29.4, 10.5, x + 16, 31.4, 15.8, "654", d="N"))
    for x in (-14, 18):                                                          # gaveteiros
        e.append(cx(x, 2, 2.6, x + 12, 11, 14, "painel"))
        for y in (2.8, 5.6, 8.4):
            e += [cx(x + .8, y, 2, x + 11.2, y + 2.2, 2.8, "54o"), cx(x + 4, y + .8, 1.7, x + 8, y + 1.5, 2.1, "N" if y > 8 else "L")]
    tela = arte("\n".join(["555555555555"] + ["5gggggggggg5", "5gNNNgggggg5", "5gggggMMMgg5", "5gLLLLLgggg5", "5ggggggMMgg5", "5gMMMMggggg5", "5gggggggggg5"] + ["444444444444"]))
    e += [cx(2, 17, 13, 14, 26, 14.1, "54", n=tela), cx(7, 14, 12.6, 9, 17, 14, "o"), cx(-12, 18, 13.4, -2, 27, 14.1, "painel"), cx(18, 18, 13.4, 28, 27, 14.1, "painel")]
    for i, x in enumerate((-11, -8.6, -6.2, -3.8)):                             # ferramentas no painel
        e += [cx(x, 22.4, 12.6, x + 1.2, 26, 13.6, "5N4" if i % 2 else "5o4"), cx(x + .3, 19, 12.9, x + .9, 22.4, 13.5, "yx")]
    for y in (19, 21.6, 24.2):
        e += [cx(19, y, 12.6, 27, y + 1.8, 13.6, "54"), cx(20, y + .5, 12.5, 21.4, y + 1.2, 12.9, "N")]
    e += [cx(3, 14, 3, 13, 14.5, 10, "g", u=arte("LLLLLLLLLL\nLgggMMgggL\nLgMMMMMMgL\nLMMNNNNMML\nLgMMMMMMgL\nLgggMMgggL\nLLLLLLLLLL"))]
    return {"fixo": e}


MAQUINAS = {"robot_arm": braco, "conveyor": esteira, "belt_press": prensa_esteira, "belt_splitter": separador, "warehouse_shelf": estante,
            "auto_assembler": montadora, "hw_bench": bancada}
