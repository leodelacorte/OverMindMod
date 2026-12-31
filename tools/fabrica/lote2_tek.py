"""Lote 2 das maquinas tek: a linha de producao. Bracos, esteiras, estante, montadora e bancada de hardware."""
import os

from lote1_tek import VISTA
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


ANDARES = (0, 7.2, 14.5)


def estante():
    """Em partes: as que se encostam viram um movel so (o blockstate escolhe quais aparecem)."""
    fio = lambda: arte("LMMNNNNNNNNNNMML")
    out = {"fixo": [cx(.4, y, .4, 15.6, y + 1.5, 15.6, "64", u="painel") for y in ANDARES]}
    for k, (x, z) in {"nw": (0, 0), "ne": (14.2, 0), "sw": (0, 14.2), "se": (14.2, 14.2)}.items():
        out[k] = [cx(x, 0, z, x + 1.8, 16, z + 1.8, "654")]
    for k, (x0, z0, x1, z1) in {"north": (0, 0, 16, .4), "south": (0, 15.6, 16, 16), "west": (0, 0, .4, 16), "east": (15.6, 0, 16, 16)}.items():
        nsew = {"north": "n", "south": "s", "west": "w", "east": "e"}[k]
        out[k] = [cx(x0, y, z0, x1, y + 1.5, z1, "64") for y in ANDARES]                                      # emenda com a vizinha
        g = (1.8, .1, 14.2, .4) if k == "north" else (1.8, 15.6, 14.2, 15.9) if k == "south" else (.1, 1.8, .4, 14.2) if k == "west" else (15.6, 1.8, 15.9, 14.2)
        borda = [cx(g[0], y + .3, g[1], g[2], y + 1.3, g[3], "5", **{nsew: fio()}) for y in ANDARES]
        if k in ("west", "east"):
            borda += [cx(g[0], y + 1.5, g[1], g[2], ANDARES[i + 1], g[3], "painel") for i, y in enumerate(ANDARES[:2])]
        out["borda_" + k] = borda
    return out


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
    # o monitor fica apagado: a onda, as etapas e o tapete sao desenhados pelo HwRenderer
    e += [cx(-2.8, 16.4, 13.9, 18.8, 28.4, 14.1, "54", n=painel(21.6, 12, miolo="g")), cx(-13.6, 18, 13.4, -4, 27, 14.1, "painel"), cx(20, 18, 13.4, 29.6, 27, 14.1, "painel")]
    for i, x in enumerate((-12.6, -10.4, -8.2, -6)):                             # ferramentas no painel
        e += [cx(x, 22.4, 12.6, x + 1.2, 26, 13.6, "5N4" if i % 2 else "5o4"), cx(x + .3, 19, 12.9, x + .9, 22.4, 13.5, "yx")]
    for y in (19, 21.6, 24.2):
        e += [cx(21, y, 12.6, 28.6, y + 1.8, 13.6, "54"), cx(22, y + .5, 12.5, 23.4, y + 1.2, 12.9, "N")]
    folga = lambda p: (min(max(p[0], -15.96), 31.96), *p[1:])                       # o jogo recusa modelo que passe de -16..32, e a luz fica .03 para fora
    return {"fixo": [dict(q, a=folga(q["a"]), b=folga(q["b"])) for q in e]}


def serra_esteira():
    p = portal() + [cx(5.4, 16.6, 5, 6.8, 22, 11, "654"), cx(9.2, 16.6, 5, 10.6, 22, 11, "654")]
    lam = disco(0, 0, 4.6, -.5, .5, lambda q, t: "y" if q > .9 else "w" if q > .72 else "v" if q > .45 else "N" if q > .3 else "5", "x")
    lam += dentes(0, 0, 4.6, -.6, .6, 8, 0, 1.4, .8, "zy\nyx") + disco(0, 0, 1.2, -1.6, 1.6, LISA, "54")
    return {"fixo": esteira()["fixo"] + p, "blade": virar(lam, "x", (0, 0, 0), (8, 12.5, 8))}


def filtro():
    b = esteira()["fixo"]
    for x in (-.3, 14):
        b.append(cx(x, 7.6, 5.6, x + 2.3, 14, 10.4, "654"))
    b.append(cx(-.5, 13.4, 5.2, 16.5, 16, 10.8, "654", u="painel"))
    b += disco(8, 18.6, 3.4, 7, 9, lambda q, t: "5" if q > .82 else "L" if q > .66 else "M" if q > .5 else "g", "54")      # a lente que le o item
    b.append(cx(7.2, 17.8, 6.8, 8.8, 19.4, 9.2, "N"))
    b.append(cx(2.2, 12.6, 7.4, 13.8, 13.4, 8.6, "NM"))
    return {"fixo": b}


def elevador():
    b = [cx(1, 0, 1, 15, 1, 15, "54", u=lona(False)[:, :12])]
    for x in (0, 14):
        for z in (0, 14):
            b.append(cx(x, 0, z, x + 2, 16, z + 2, "654"))
    for x0, z0, x1, z1 in ((2, 0, 14, 1.4), (2, 14.6, 14, 16), (0, 2, 1.4, 14), (14.6, 2, 16, 14)):
        b.append(cx(x0, 0, z0, x1, 1.6, z1, "65"))
    sobe = arte("\n".join(["ooo"] + (["gNg", "MgM", "ggg", "ggg", "ggg"] * 3)[:14] + ["ooo"]))                 # setinhas subindo
    for z in (.3, 14.9):
        b.append(cx(6.5, 0, z, 9.5, 16, z + .8, "o", n=sobe, s=sobe))
    return {"fixo": b}


def ponte():
    b = esteira()["fixo"]
    for x in (-.4, 14):
        b.append(cx(x, 7.6, 3.6, x + 2.4, 17, 7.4, "654", e=FAIXA(9)[:, 1:5], w=FAIXA(9)[:, 1:5]))
    return {"fixo": b + [cx(-.6, 16.6, 3.2, 16.6, 19.4, 7.8, "6", u="painel", **{k: arte("6666666666666666\nLMMNNNNNNNNNNMML\n4444444444444444") for k in "nsew"})]}


def braco_mecanico():
    """Braco pequeno: ombro em (y 7, z 8), cotovelo em (y 17, z 8), dedos de y 26,6 a 30."""
    base = carcaca(1, 0, 1, 15, 4, 15, luz=False) + [cx(4, 1, .8, 12, 3, 1.2, "o", n=arte("LMMNNMML\nLMMNNMML"))]
    anel_ = cily(8, 8, 4, 5, 5.6, LISA, "5")
    torre = cily(8, 8, 5, 6, 4.6, LISA, "4")
    for x in (3.8, 10.2):
        torre.append(cx(x, 5.5, 5.4, x + 2, 9.8, 10.6, "654"))
    torre += cilx(3.2, 12.8, 7, 8, 1.6, TAMPA, "5") + [cx(6, 6, 10.4, 10, 10, 14.4, "painel", s="luz")]
    baixo = [cx(6.1, 6, 6.4, 9.9, 16, 9.6, "654", e=FAIXA(10)[:, 1:5], w=FAIXA(10)[:, 1:5])] + cilx(5, 11, 17, 8, 2.5, TAMPA, "5oiio5")
    cima = [cx(6.6, 18, 6.7, 9.4, 24.4, 9.3, "5o4"), cx(6.2, 19, 6.3, 9.8, 20.2, 9.7, "N"), cx(5, 25.2, 6.8, 11, 26.6, 9.2, "65")] + cily(8, 8, 24, 25.4, 1.9, LISA, "5")
    dedo = [cx(5.1, 26.6, 7.2, 6.4, 28.6, 8.8, "wx"), cx(5.7, 28.6, 7.2, 7, 30, 8.8, "xy")]
    dedo2 = [cx(9.6, 26.6, 7.2, 10.9, 28.6, 8.8, "wx"), cx(9, 28.6, 7.2, 10.3, 30, 8.8, "xy")]
    return {"fixo": base, "anel": anel_, "torre": torre, "baixo": baixo, "cima": cima, "dedo": dedo, "dedo2": dedo2}


# ---------------------------------------------------------------- saida
def mover(pecas, d):
    return [dict(e, a=tuple(p + q for p, q in zip(e["a"], d)), b=tuple(p + q for p, q in zip(e["b"], d)), o=tuple(p + q for p, q in zip(e.get("o", (8, 8, 8)), d))) for e in pecas]


def encolher(pecas, k, c=(8, 0, 8), sobe=0):
    f = lambda p: tuple(c[i] + (p[i] - c[i]) * k + (sobe if i == 1 else 0) for i in range(3))
    return [dict(e, a=f(e["a"]), b=f(e["b"]), o=f(e.get("o", (8, 8, 8)))) for e in pecas]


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
