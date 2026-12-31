"""Fabrica que pensa: o Cerebro, o Olho da Linha e o Conector Neural.  So o Cerebro esta no jogo; os outros dois sao desenho."""
import os

from cor_tek import *
from lote1_tek import VISTA
from lote2_tek import esteira
from lote3_tek import tira


def cerebro():
    """Bloco com um nucleo flutuando em cima: um cristal facetado dentro de dois aneis que giram em sentidos opostos."""
    familia("ciencia")
    faixa = arte("BBBBBBBBBBBB\nCkkkkkkkkkkD\nCkLMNNNNMLkD\nDkkkkkkkkkkE\nEEEEEEEEEEEE")
    b = base(3) + [pb(.8, 3, .8, 15.2, 7.6, 15.2), pb(.2, 7.4, .2, 15.8, 8.6, 15.8, cinta)]
    for p in (.44, 14.96):
        b += [cx(2, 2.9, p, 14, 7.3, p + .6, "k", n=faixa, s=faixa), cx(p, 2.9, 2, p + .6, 7.3, 14, "k", e=faixa, w=faixa)]
    b += cily(8, 8, 8.6, 10.2, 6, cor_lisa("S"), "RST") + cily(8, 8, 10.2, 11, 5, lambda q, t: "N" if .55 < q < .85 else "k", "M") + cily(8, 8, 11, 12, 2.6, cor_lisa("Q"), "OQW")
    for x in (.6, 12.8):                                                                                       # quatro garras que seguram o campo
        for z in (.6, 12.8):
            dx, dz = (1.4 if x < 8 else -1.2), (1.4 if z < 8 else -1.2)
            b += [pb(x, 8.4, z, x + 2.6, 14.6, z + 2.6), pb(x - .3, 10.6, z - .3, x + 2.9, 11.8, z + 2.9, cinta)]
            b += [pb(x + dx, 14.6, z + dz, x + dx + 2.4, 17, z + dz + 2.4, branca), cx(x + dx + .6, 17, z + dz + .6, x + dx + 1.8, 17.8, z + dz + 1.8, "N")]
    face = arte("NMMMML\nNNMMML\nMNNMML\nMMNNML\nLMMNNL\nLLMMNL")
    nucleo = [cx(5, 18.4, 5, 11, 24.4, 11, face, rot=("y", 45), o=(8, 21, 8)), cx(6, 17, 6, 10, 25.8, 10, "NML", rot=("y", 45), o=(8, 21, 8)), cx(7, 15.8, 7, 9, 27, 9, "NM", rot=("y", 45), o=(8, 21, 8))]
    anel1 = anel(8, 21, 7.2, 8.4, 7.3, 8.7, "O\nQ", "OQW") + anel(8, 21, 6.9, 7.25, 7.6, 8.4, "N", "N")
    anel2 = virar(anel(0, 0, 5.8, 6.7, -.6, .6, "R\nS", "RST"), "y", (0, 0, 0), (8, 21, 8))
    return {"fixo": b, "nucleo": nucleo, "anel1": anel1, "anel2": anel2}


def olho():
    """Fica em cima da esteira: a lente olha cada peca e o empurrador tira a ruim."""
    b = esteira()["fixo"]
    for x in (-.6, 14):
        b.append(cx(x, 0, 5, x + 2.6, 17, 11, "654", n=tira(17), s=tira(17), e="painel", w="painel"))
    b.append(cx(-1, 16, 4, 17, 19.6, 12, "654", u="painel", **{k: arte("6666666666666666\nggLMMNNNNNNMMLgg\ngggggggggggggggg\n4444444444444444") for k in "ns"}))
    b += cily(8, 8, 19.6, 21.4, 3.6, LISA, "654") + cily(8, 8, 21.4, 22, 2.4, lambda q, t: "N" if q < .7 else "M", "N")
    for r, z, tom in ((3, 4.6, "6"), (2.5, 4.2, "g"), (1.9, 3.9, "M"), (1, 3.6, "N")):                          # lente em degraus, acima das pecas (y 11)
        b += disco(8, 14.2, r, z, 6.4, lambda q, t, tom=tom: tom, tom if tom != "g" else "4")
    b += [cx(6, 13, 6.4, 10, 16, 9.6, "54")]
    b += [cx(1.4, 7.4, 12.6, 3, 10.4, 15.4, "yxw"), cx(-.8, 8, 13.2, 1.4, 9.8, 14.8, "54")]                    # empurrador
    return {"fixo": b}


def conector():
    """Plaquinha que encosta em qualquer maquina e liga ela na IA."""
    b = disco(8, 8, 4.6, 14.4, 16, lambda q, t: "6" if q > .85 else "4" if q > .72 else "g", "654")
    b += disco(8, 8, 2.7, 13.6, 14.6, lambda q, t: "M" if q > .7 else "N", "M")
    for x, y in ((7.4, 11), (7.4, 3.8), (3.8, 7.4), (11, 7.4)):
        b.append(cx(x, y, 14, x + 1.2, y + 1.2, 14.6, "N"))
    b.append(cx(7.2, 0, 14.8, 8.8, 3.6, 16, "5N4"))
    return {"fixo": b}


MAQUINAS = {"factory_brain": cerebro}
BLOCOS = {"factory_brain": cerebro, "line_eye": olho, "neural_link": conector}


def main():
    atlas, tex = T.Atlas(512), "ia_tek"
    T.acende("off")
    off, nome = cerebro(), "factory_brain"
    for k, p in off.items():
        T.grava(f"models/block/{nome}{'' if k == 'fixo' else '_' + k}.json", T.modelo(p, {"parent": "minecraft:block/block"} if k == "fixo" else None, atlas, tex))
    for estado, luz in (("on", "ia"), ("erro", "erro")):
        T.acende(luz)
        for k, p in cerebro().items():
            casca = T.casca(p, off[k])
            if casca:
                T.grava(f"models/block/{nome}_{'luz' if k == 'fixo' else k}_{estado}.json", T.modelo(casca, None, atlas, tex))
    T.acende("ia")
    T.grava(f"models/item/{nome}.json", T.modelo(encolher(sum(cerebro().values(), []), .62), {"display": VISTA, "gui_light": "side"}, atlas, tex))
    T.grava(f"blockstates/{nome}.json", {"variants": {"": {"model": f"modtek:block/{nome}"}}})
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))


if __name__ == "__main__":
    main()
