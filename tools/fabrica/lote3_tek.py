"""Terceiro lote de maquinas no estilo tek: oficina e geradores.  Os eixos aqui e nos renderers tem de ser os mesmos.

Uso: python tools/fabrica/lote3_tek.py"""
import os

from lote1_tek import VISTA
from lote2_tek import LISA, TAMPA, cilx, cily, encolher, mover
from tek import *


def fio(n, tons="LMNNML"):
    """Uma linha de luz de n pixels, forte no meio."""
    n = max(1, round(n))
    return arte("".join("N" if abs(i - (n - 1) / 2) < n * .28 else "M" if abs(i - (n - 1) / 2) < n * .42 else "L" for i in range(n)))


def colunas(x0, z0, x1, z1, y0, y1, k=2):
    return [cx(x, y0, z, x + k, y1, z + k, "654") for x in (x0, x1 - k) for z in (z0, z1 - k)]


def tira(h):
    """Faixa vertical de tres pixels com a luz no meio."""
    return arte("\n".join(["ggg"] + ["gLg"] + ["gMg"] + ["gNg"] * max(1, round(h) - 6) + ["gMg"] + ["gLg"] + ["ggg"]))


def torno():
    """Fuso no eixo X em (y 10, z 8); carro e ponta andam em X."""
    b = carcaca(0, 0, 0, 16, 6, 16, topo=painel(16, 16, miolo="g"))
    b += [cx(.4, 6, 13, 15.6, 14, 15.6, "painel"), cx(1.6, 6.2, 12.7, 14.4, 13.8, 13, "g", n=painel(12.8, 7.6, miolo="g"))]       # parede do fundo
    b += [cx(3, 12.6, 12.4, 13, 13.3, 12.8, "N", n=fio(10))]                                                                     # a luz de trabalho
    b += [cx(0, 6, 2.6, 3.2, 15, 15.8, "painel", u="6"), cx(13.2, 6, 3.6, 16, 13.6, 13, "painel", u="6")]                                       # cabecote e contraponta
    b += [cx(-.1, 14, 12, 16.1, 16.4, 16, "654", u="painel", n=arte("6666666666666666\n4LMNNNNNNNNNNML4"))]
    b += [cx(3.2, 6, 1.8, 13.2, 6.6, 2.8, "6"), cx(3.2, 6, 4.2, 13.2, 6.6, 5.2, "6")]                                        # os dois trilhos
    fuso = cilx(3, 5.2, 10, 8, 4.1, TAMPA, "6N5") + cilx(11.6, 13.4, 10, 8, 2.2, TAMPA, "5o5")
    for g in range(4):                                                                                                         # as castanhas que seguram a barra
        a, c = ((1.2, -.8), (-.8, 1.2), (-2.8, -.8), (-.8, -2.8))[g]
        fuso.append(cx(5.2, 10 + a * 1.5, 8 + c * 1.5, 6.4, 10 + a * 1.5 + 1.6, 8 + c * 1.5 + 1.6, "yxw"))
    barra = cilx(5, 11.8, 10, 8, 2.3, LISA, "zyx")                                                                              # bruta; o renderer pinta com a cor do metal
    peca = cilx(5, 8, 10, 8, 1.9, LISA, "zyx") + cilx(8, 10, 10, 8, 1.2, LISA, "yxw") + cilx(10, 11.8, 10, 8, 1.7, LISA, "zyx")
    carro = [cx(6, 6.6, 1.6, 10.4, 8, 5.4, "654", u="painel"), cx(7, 8, 2.4, 9.4, 10, 4.8, "54")]
    ponta = [cx(7.7, 8.8, 4.8, 8.7, 9.8, 6.4, "N")]
    return {"fixo": b, "spindle": fuso, "barra": barra, "peca": peca, "carriage": carro, "tip": ponta}


def cortador():
    """A chapa fica em y 7,5..8; o eletrodo em (8, _, 9,5) e a cabeca anda em X."""
    b = carcaca(0, 0, 0, 16, 7, 16, topo=painel(16, 16, miolo="g"))
    b += [cx(2.4, 7, 2.6, 13.6, 7.5, 12.4, "g", u=arte("\n".join(["oioioioioio"] * 10)))]                                         # mesa
    for x in (0, 13.6):
        b += [cx(x, 7, 7.6, x + 2.4, 19, 12.4, "654", n=tira(12), e="painel", w="painel")]
    b += [cx(-.3, 16.4, 7.2, 16.3, 20, 12.8, "654", u="painel", n=arte("6666666666666666\ngggggggggggggggg\nLMMNNNNNNNNNNMML\ngggggggggggggggg\n4444444444444444"))]
    b += [cx(2.4, 15.4, 9, 13.6, 16.4, 11, "yw")]                                                                                # trilho da cabeca
    chapa = [cx(4.5, 7.5, 3.5, 11.5, 8, 11, "x", u=arte("zyyyyyx\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nxwwwwwv"))]
    cab = [cx(5.6, 12.4, 7, 10.4, 16.6, 12, "654", n=painel(5, 4, miolo="g")), cx(7, 13.6, 6.8, 9, 15.4, 7.2, "N", n=arte("MM\nNN"))]
    cab += cily(8, 9.5, 10.6, 12.4, 2, LISA, "54") + cily(8, 9.5, 9.4, 10.6, 1.3, LISA, "yw")
    return {"fixo": b, "chapa": chapa, "head": cab, "tip": [cx(7.6, 8, 9.1, 8.4, 9.4, 9.9, "NM")]}


METAL = {"m": "ff9a3c", "n": "ffc765", "p": "fff0c0"}
FRIO = {"m": "23262e", "n": "2b2f39", "p": "333844"}


def derrete(quente):
    P.update({k: T.H(v) for k, v in (METAL if quente else FRIO).items()})


derrete(True)


def forno():
    """Dois blocos: o cadinho em x 0..16 e o gabinete em x -16..0. So o metal derretido e laranja: ele diz a temperatura."""
    cad = carcaca(0, 0, 0, 16, 4, 16) + colunas(.4, .4, 15.6, 15.6, 4, 15, 1.8)
    cad += cily(8, 8, 4, 13.6, 4.4, LISA, "oihg")
    for y in (5, 7.9, 10.8):                                                                                                    # as tres bobinas: a peca principal
        cad += cily(8, 8, y, y + 1.9, 6.1, LISA, "654") + cily(8, 8, y + .55, y + 1.35, 6.25, LISA, "N")
    cad += cily(8, 8, 13.4, 15.4, 5.4, lambda q, t: "6" if q > .82 else "4" if q > .7 else "g", "654")
    metal = cily(8, 8, 15.3, 15.45, 3.8, lambda q, t: "m" if q > .75 else "n" if q > .4 else "p", "m")
    gab = carcaca(-16, 0, 0, 0, 4, 16) + [cx(-15.4, 4, 1.6, -1, 14, 15.4, "painel")]
    gab += [cx(-15.6, 13.6, 1.2, -.8, 15.6, 15.8, "654", u="painel")]
    gab += disco(-8, 8.9, 4.2, .8, 1.8, lambda q, t: "6" if q > .86 else "4" if q > .76 else "g", "654")                         # mostrador da temperatura
    for k in range(7):
        a = math.radians(-135 + 45 * k)
        gab.append(cx(-8 - math.sin(a) * 2.8 - .3, 8.9 + math.cos(a) * 2.8 - .3, .7, -8 - math.sin(a) * 2.8 + .3, 8.9 + math.cos(a) * 2.8 + .3, .9, "N" if k < 5 else "L"))
    agulha = [cx(-8.3, 8.9, .5, -7.7, 11.4, .8, "z"), cx(-8.7, 8.2, .4, -7.3, 9.6, .85, "6")]
    canal = [cx(-7, 15.4, 6.6, 4.6, 16.6, 9.4, "654", u=arte("66666666666\nnnnmmmmmmmm\nnnnmmmmmmmm\n44444444444"))]
    molde = [cx(-13.4, 15.6, 5, -6.6, 16.8, 11, "654", u=arte("6666666\n5mmmmm4\n5mnnnm4\n5mnnnm4\n5mmmmm4\n4444444"))]
    return {"fixo": cad + gab, "molde": canal + molde, "metal": metal, "agulha": agulha}


def motor():
    """Volante em (8, 6.5) na frente; pistoes em (11.5, 9) e (4.5, 9)."""
    b = carcaca(0, 0, 3, 16, 12, 16, luz=False)
    b += [cx(5.4, 3.9, 2.2, 10.6, 9.1, 3.4, "54")]                                                                              # mancal do volante
    for x in (4.5, 11.5):                                                                                                       # camisas dos pistoes
        b += cily(x, 9, 12, 14.2, 2.9, LISA, "654") + cily(x, 9, 12.7, 13.4, 3.05, LISA, "N")
    for x, l in ((-.1, "w"), (15.4, "e")):
        b.append(cx(x, 4, 5.5, x + .7, 8.4, 13.5, "painel", **{l: "luz"}))
    b += disco(8, 7, 3.2, 15.4, 16.6, lambda q, t: "5" if q > .8 else "k", "543")                                                # escapamento, atras
    vol = anel(8, 6.5, 3.5, 5.1, .4, 2.6, "66\n54", "654") + anel(8, 6.5, 3.1, 3.6, .3, 2.2, "NN", "M")
    vol += [cx(4.6, 5.7, .9, 11.4, 7.3, 2.1, "54"), cx(7.2, 3.1, .9, 8.8, 9.9, 2.1, "54")] + disco(8, 6.5, 1.5, .1, 2.4, TAMPA, "54")
    pist = lambda x, y: cily(x, 9, y, y + 2, .9, LISA, "zyw") + cily(x, 9, y + 1.8, y + 3.4, 2.3, TAMPA, "654")
    return {"fixo": b, "volante": vol, "pistao_a": pist(11.5, 14), "pistao_b": pist(4.5, 13)}


def turbina():
    """Tres blocos de altura. O rotor gira em Y no centro: quatro pas altas, inclinadas como asa, presas por bracos."""
    b = carcaca(0, 0, 0, 16, 12, 16) + [cx(2, 12, 2, 14, 13.4, 14, "654", u="painel")]
    b += cily(8, 8, 13.4, 15.2, 5, LISA, "654") + cily(8, 8, 15.2, 16.2, 3.8, LISA, "N") + cily(8, 8, 16.2, 18.4, 2.6, LISA, "654")
    mastro = [cx(7, 18, 7, 9, 45, 9, "654")]
    rot = []
    for y in (22, 38.4):                                                                                                        # cubos e bracos
        rot += cily(8, 8, y - .6, y + 2, 2.2, LISA, "6N5")
        rot += [cx(1.4, y, 7.3, 14.6, y + 1.4, 8.7, "65"), cx(7.3, y, 1.4, 8.7, y + 1.4, 14.6, "65")]
    for q in range(4):
        x, z = ((14.2, 8), (8, 1.8), (1.8, 8), (8, 14.2))[q]
        w, p = (.7, 2.3) if q % 2 == 0 else (2.3, .7)
        fora, pa = "enws"[q], []
        for y0, y1 in ((19.4, 30.2), (30.2, 41)):
            n = round(y1 - y0)
            linhas = ["yxNwv"] * n
            linhas[0 if y1 > 40 else n - 1] = "yxwwv"
            pa.append(cx(x - w, y0, z - p, x + w, y1, z + p, "xwv" if y1 < 40 else "zyx", rot=("y", 22.5), o=(x, 8, z), **{fora: arte("\n".join(linhas))}))
        rot += pa
    topo = cily(8, 8, 45, 46.2, 2.2, LISA, "654")
    anemo = [cx(7.2, 46.2, 7.2, 8.8, 47.8, 8.8, "65"), cx(3.4, 46.8, 7.7, 12.6, 47.2, 8.3, "5"), cx(7.7, 46.8, 3.4, 8.3, 47.2, 12.6, "5")]       # mede o vento
    for x, z in ((3, 8), (13, 8), (8, 3), (8, 13)):
        anemo.append(cx(x - .9, 46.1, z - .9, x + .9, 47.8, z + .9, "yxw"))
    return {"base": b, "mastro": mastro, "topo": topo, "rotor": rot, "anemo": anemo}


def peltier():
    """Um sanduiche: dissipador quente na frente, a placa acesa no meio e o radiador frio com ventoinha atras."""
    b = [cx(.4, 0, 0, 15.6, 1.8, 16, "543", u="painel"), cx(.2, 1.8, 6.8, 15.8, 15, 9.2, "654", u="65")]
    for lado in ("w", "e"):
        x = -.05 if lado == "w" else 15.75
        b.append(cx(x, 2.6, 7.5, x + .3, 14.2, 8.5, "N"))
    b.append(cx(1, 14.9, 7.5, 15, 15.2, 8.5, "N", u=fio(14)))
    b += [cx(1, 1.8, 2, 15, 14.4, 6.8, "painel")]
    b += disco(8, 8, 5.4, .3, 2.4, lambda q, t: "6" if q > .88 else "4" if q > .78 else "g", "654")                               # entrada quente
    b += disco(8, 8, 3.9, .2, 1, lambda q, t: "L" if q > .8 else "M" if q > .55 else "N" if q > .25 else "5", "L")
    for x in range(7):                                                                                                          # aletas do lado frio
        b.append(cx(.9 + x * 2.1, 1.8, 9.2, 2.1 + x * 2.1, 14.4, 14.6, "654"))
    b += anel(8, 8, 4.4, 6, 14, 15.8, "66\n54", "654")
    vent = disco(8, 8, 1.4, 14.8, 15.6, TAMPA, "54")
    vent += [cx(3.8, 7.1, 15, 12.2, 8.9, 15.3, "yx", rot=("z", 22.5)), cx(7.1, 3.8, 15, 8.9, 12.2, 15.3, "yx", rot=("z", 22.5))]
    return {"fixo": b, "fan": vent}


def piezo():
    """Cristal no centro da camara aberta; a placa de impacto (y 14,2) afunda ate 2,5 quando algo cai em cima."""
    b = carcaca(0, 0, 0, 16, 3.6, 16, topo=painel(16, 16, miolo="g")) + colunas(.6, .6, 15.4, 15.4, 3.6, 10.6, 1.6)
    b += cily(8, 8, 3.6, 4.8, 4, LISA, "654") + [cx(.3, 10.6, .3, 15.7, 11.6, 15.7, "654", d="painel")]
    face = arte("NNMM\nNNMM\nNMMM\nNMML\nNMLL\nMLLL")
    cr = [cx(5, 4.4, 5, 11, 9.4, 11, face, rot=("y", 45)), cx(6, 9.4, 6, 10, 10.6, 10, "NM", rot=("y", 45))]
    cr += [cx(2.4, 3.8, 8.6, 5.2, 7.8, 11.4, face, rot=("y", 22.5), o=(3.8, 6, 10)), cx(10.6, 3.8, 3.2, 13, 6.8, 5.6, face, rot=("y", -22.5), o=(11.8, 6, 4.4)),
           cx(3.6, 3.8, 3.4, 5.6, 6, 5.4, face, rot=("y", 45), o=(4.6, 5, 4.4))]
    pl = [cx(.3, 14.2, .3, 15.7, 15.6, 15.7, "654", u=painel(15.4, 15.4, miolo="g"))]
    pl += [cx(4, 15.6, 4, 12, 16.3, 12, "65", u=arte("66666666\n6gggggg4\n6gMNNMg4\n6gNNNNg4\n6gNNNNg4\n6gMNNMg4\n6gggggg4\n44444444"))]
    for x in (1.4, 14.6):                                                                                                       # hastes: entram nas colunas quando a placa afunda
        for z in (1.4, 14.6):
            pl += [cx(x - .6, 11.4, z - .6, x + .6, 14.2, z + .6, "xw")]
    return {"fixo": b, "crystal": cr, "plate": pl}


def martelo():
    """A bigorna termina em y 10,9; a cabeca (y 10,9 a 22) sobe 6,5."""
    b = carcaca(0, 0, 0, 16, 8, 16)
    b += [cx(3, 8, 3, 13, 9.6, 13, "654", u="painel"), cx(4.4, 9.6, 4.4, 11.6, 10.9, 11.6, "xw", u=arte("zyyyyyx\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nyxxxxxw\nxwwwwwv"))]
    for x in (0, 13.4):
        b.append(cx(x, 8, 5.4, x + 2.6, 28, 10.6, "654", n=tira(20), s=tira(20), e="painel", w="painel"))
    b += [cx(-.3, 25.4, 4.6, 16.3, 29, 11.4, "654", u="painel", **{k: arte("6666666666666666\ngggggggggggggggg\nLMMNNNNNNNNNNMML\ngggggggggggggggg\n4444444444444444") for k in "ns"})]
    b += cily(8, 8, 29, 31.95, 2.8, LISA, "654")                                                                                # a haste sobe por dentro desta capa
    cab = [cx(2.8, 14, 3.6, 13.2, 20.4, 12.4, "painel", n="luz", s="luz")]
    for y in (13.4, 19.8):
        cab.append(cx(2.5, y, 3.3, 13.5, y + 1.4, 12.7, "654", u="painel"))
    cab += [cx(4, 12, 4.4, 12, 13.4, 11.6, "54"), cx(4.6, 10.9, 5, 11.4, 12, 11, "yxw")] + cily(8, 8, 21.2, 25.4, 1.6, LISA, "zyxw")
    for x in (2.2, 12.6):
        cab.append(cx(x, 15.4, 6, x + 1.2, 18.8, 10, "65"))
    return {"fixo": b, "head": cab}


MAQUINAS = {"cnc_lathe": torno, "arc_cutter": cortador, "induction_furnace": forno, "atomized_engine": motor,
            "wind_turbine": turbina, "peltier_generator": peltier, "piezo_generator": piezo, "resonant_hammer": martelo}

# peca do desenho -> (modelo, quanto andar para cair no bloco dele); o resto vira {id}_{peca}
FORA = {"wind_turbine": {"base": ("_bottom", 0), "mastro": ("_middle", -16), "topo": ("_top", -32), "rotor": ("_middle_rotor", -16), "anemo": ("_top_anemo", -32)}}
ICONE = {"cnc_lathe": .92, "arc_cutter": .8, "atomized_engine": .92, "peltier_generator": .94, "piezo_generator": .94, "resonant_hammer": .6, "wind_turbine": .36, "induction_furnace": .56}


def main():
    atlas, tex = T.Atlas(512), "lote3_tek"
    modelo = lambda pecas: T.modelo(pecas, None, atlas, tex)

    def monta(estado, fazer):
        T.acende(estado)
        return fazer()

    for nome, fazer in MAQUINAS.items():
        derrete(False)
        off, fora = monta("off", fazer), FORA.get(nome, {})
        destino = lambda k: fora.get(k, ("" if k == "fixo" else "_" + k, 0))
        for k, p in off.items():
            suf, dy = destino(k)
            if nome == "induction_furnace":
                if k == "fixo":                                                              # dois blocos: o gabinete vai para o bloco do lado
                    for lado, dx, es in (("left", 0, [e for e in p if e["a"][0] + e["b"][0] > 0]), ("right", 16, [e for e in p if e["a"][0] + e["b"][0] < 0] + off["molde"])):
                        T.grava(f"models/block/{nome}_{lado}.json", modelo(mover(es, (dx, 0, 0))))
                elif k == "agulha":
                    T.grava(f"models/block/{nome}_right_agulha.json", modelo(mover(p, (16, 0, 0))))
                continue
            if (nome, k) != ("piezo_generator", "crystal"):
                T.grava(f"models/block/{nome}{suf}.json", modelo(mover(p, (0, dy, 0))))
        if nome == "piezo_generator":
            T.grava(f"models/block/{nome}_crystal.json", modelo(off["fixo"] + off["crystal"]))
        for estado in ("on", "erro"):
            for k, p in monta(estado, fazer).items():
                luz, (suf, dy) = T.casca(p, off[k]), destino(k)
                if luz:
                    T.grava(f"models/block/{nome}{'_luz' if k in ('fixo', 'base') else suf}_{estado}.json", modelo(mover(luz, (0, dy, 0))))
        derrete(True)
        if nome == "induction_furnace":                                                      # o metal so aparece quente, por cima do frio
            quente = monta("off", fazer)
            T.grava(f"models/block/{nome}_metal.json", modelo(quente["metal"]))
            T.grava(f"models/block/{nome}_molde.json", modelo(T.casca(quente["molde"], off["molde"])))
        tudo = [e for k, v in monta("on", fazer).items() if k != "barra" for e in v]
        if nome == "induction_furnace":
            tudo = mover(tudo, (8, 0, 0))
        T.grava(f"models/item/{nome}.json", T.modelo(encolher(tudo, ICONE[nome]), {"display": VISTA, "gui_light": "side"}, atlas, tex))
    GIRO = {"north": 0, "east": 90, "south": 180, "west": 270}

    def estados(nome, props, qual):
        v = {}
        for f, y in GIRO.items():
            for p in props:
                chave = ",".join(sorted([f"facing={f}"] + p.split(",")))
                v[chave] = {"model": f"modtek:block/{nome}{qual(p)}", **({"y": y} if y else {})}
        T.grava(f"blockstates/{nome}.json", {"variants": v})

    estados("induction_furnace", [f"part={p},heat={h}" for p in ("left", "right") for h in range(4)], lambda p: "_left" if "left" in p else "_right")
    estados("wind_turbine", [f"part={p},lit={l}" for p in ("bottom", "middle", "top") for l in ("false", "true")], lambda p: "_" + p.split("=")[1].split(",")[0])
    estados("peltier_generator", ["lit=false", "lit=true"], lambda p: "")
    print("atlas usado ate a linha", atlas.y + atlas.alto)
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))


if __name__ == "__main__":
    main()
