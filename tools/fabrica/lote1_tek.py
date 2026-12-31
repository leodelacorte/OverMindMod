"""Lote 1 das maquinas, no tek com cor: serra, broca, ceifadeira, moedor, curral e armazem. Cada uma tem UMA peca principal."""
import os

from cor_tek import *

def miolo(eixo, u, v, r, a, b=None):
    """Tampa de motor com discos lisos (um disco pintado em degraus sai serrilhado): aro preto e o centro aceso. a e b sao as pontas."""
    o = []
    for k, (raio, tom, sai) in enumerate(((.62, "k", .2), (.4, "N", .4))):
        x0, x1 = (a - sai, b + sai) if b is not None else (a, a + sai)
        o += cilx(x0, x1, u, v, r * raio, cor_lisa(tom), tom) if eixo == "x" else cily(u, v, x0, x1, r * raio, cor_lisa(tom), tom)
    return o


def serra():
    """Corta arvore: verde da farm. A lamina gira em (8, 8, 1,5)."""
    familia("farm")
    fixo = [pb(1.1, 0, 7.1, 14.9, 1.6, 15.95, grafite), pb(1.4, 1.6, 7.4, 14.6, 9.4, 15.6), pb(1.1, 9.2, 7.1, 14.9, 10.4, 15.9, cinta)]
    for x in (.8, 13):
        for z in (6.8, 14):
            fixo.append(pb(x, 1.2, z, x + 2.2, 9.2, z + 2.2, branca))
    for x0, x1 in ((1, 6), (10, 15)):                                           # bochechas: a lamina passa no meio
        fixo += [pb(x0, 0, 1.5, x1, 6.8, 7.4), pb(x0 - .25, 6.6, 1.3, x1 + .2, 7.8, 7.3, branca), pb(x0 + .8, 1.4, 1.2, x1 - .8, 5.4, 1.7, grade)]
    fixo += [cx(6, 0, 1.6, 10, 1, 7, "g"), cx(6, 1, 6.6, 10, 9.1, 7.1, "ggk")]
    motor = cilx(2.2, 13.8, 13, 11.5, 3.2, cor_lisa("S"), "OQWCCCCCCWQO") + miolo("x", 13, 11.5, 3.2, 2.2, 13.8) + [pb(6.4, 10.4, 7.8, 9.6, 16.6, 15.2, branca), pb(6.1, 11.8, 7.5, 9.9, 13, 15.5, cinta)]
    lam = disco(0, 0, 6.9, -.5, .5, cor_lisa("x"), "y") + disco(0, 0, 6.1, -.55, .55, cor_lisa("w"), "w") + disco(0, 0, 3.5, -.8, .8, cor_lisa("N"), "N")
    lam += dentes(0, 0, 6.9, -.6, .6, 8, 0, 1.8, 1, "zy\nyx") + disco(0, 0, 2.7, -1.1, 1.1, cor_lisa("Q"), "Q") + disco(0, 0, 1.7, -1.8, 1.8, cor_lisa("S"), "RST")
    for e in lam:                                                                # a outra face da lamina
        e["f"].setdefault("s", e["f"]["n"])
    return {"fixo": fixo + motor, "lamina": virar(lam, "x", (0, 0, 0), (8, 8, 1.5))}


def broca():
    """A ponta gira em (8, 8) apontando para a frente."""
    familia("mina")
    fixo = [pb(1.8, 1.8, 5.4, 14.2, 14.2, 15.4), pb(1.4, 1.4, 8.6, 14.6, 14.6, 10, cinta), pb(2, 0, 6, 14, 1.8, 15.7, grafite)]
    for x in (.8, 13):
        for y in (1, 12.8):
            fixo += [pb(x, y, 4.8, x + 2.2, y + 2.2, 8.4, branca), pb(x, y, 10.2, x + 2.2, y + 2.2, 15.8, branca)]
    fixo += disco(8, 8, 6, 3.4, 5.6, lambda q, t: "Q" if q > .86 else "W" if q > .8 else "k", "OQW") + anel(8, 8, 4.4, 5, 3, 5.2, "MNNNNNM", "L")
    fixo += [pb(1.5, 4.6, 11, 2, 11.4, 14.6, grade), pb(14, 4.6, 11, 14.5, 11.4, 14.6, grade)]
    fixo += cily(8, 11, 14.2, 16.2, 3, cor_lisa("S"), "OQW") + miolo("y", 8, 11, 3, 16.2)
    p = []
    for i, (r, a, b) in enumerate(((4.3, .4, 4.6), (3.4, -2.8, .4), (2.4, -5.6, -2.8), (1.4, -7.8, -5.6))):
        p += disco(8, 8, r, a, b, lambda q, t: "Q" if q > .85 else "W" if q > .7 else "x", "OQQW" if i % 2 == 0 else "RSST") + (dentes(8, 8, r, a - .3, a + 2.2, 2, 45 * i, 1.4, .5) if i < 3 else [])
    p.append(cx(7.3, 7.3, -8.6, 8.7, 8.7, -7.4, "zyx"))
    return {"fixo": fixo, "ponta": p}


def ceifadeira():
    """O rolo gira em (y 5,5, z -2)."""
    familia("farm")
    tela = np.concatenate([chapa(12, 1), arte("BCkkkkkkkkCD\nBCkMNNNNMkCD\nDDkkkkkkkkDE")])
    fixo = [pb(2, 3, 5.4, 14, 11.4, 15.6), pb(1.7, 11, 5.1, 14.3, 12.2, 15.9, cinta), pb(2.4, 12.2, 6.2, 13.6, 14.4, 15, branca, u=arte("\n".join(["RRRRRRRRRRR"] + ["RkkkkkkkkkS", "RkCkBkCkBkS", "RkkBkCkBkkS"] * 2 + ["RkkkkkkkkkS", "TTTTTTTTTTT"])))]
    fixo += [cx(3, 7, 5, 13, 10.4, 5.6, "k", n=tela[:, 1:11])]
    for x in (0, 14):                                                            # bracos do rolo, com o mancal aceso
        fixo += [pb(x, 4, -3, x + 2, 7, 7), pb(x - .2, 3.8, 1.4, x + 2.2, 7.2, 3, cinta), cx(x + .01 if x else -.02, 4.8, -2.8, x + 2.02 if x else 1.99, 6.2, -1.4, "N", n=None)]
    for x in (1, 12.8):                                                          # rodas de borracha com calota branca
        for z in (8, 13.6):
            fixo += cilx(x, x + 2.2, 2.4, z, 2.4, lambda q, t: "Q" if q < .25 else "S" if q < .55 else "h", "ikki")
    rolo = disco(0, 0, 2.2, -5.8, 5.8, cor_lisa("W"), "QWQWQWQWQWQW")
    for g in range(4):                                                           # quatro laminas inteiras, como um cortador de grama
        for sg in ((-1, 1) if g < 2 else ()):
            rolo.append(cx(-.5, min(sg * 1.8, sg * 4.6), -5.7, .5, max(sg * 1.8, sg * 4.6), 5.7, "ywwv" if sg > 0 else "vwwy", rot=("z", 45 * g), o=(0, 0, 0)))
            rolo.append(cx(min(sg * 1.8, sg * 4.6), -.5, -5.7, max(sg * 1.8, sg * 4.6), .5, 5.7, "wv", rot=("z", 45 * g), o=(0, 0, 0)))
    for z in (-5.9, 4.9):                                                        # discos das pontas amarram as laminas
        rolo += disco(0, 0, 3.4, z, z + 1, cor_lisa("T"), "SU") + disco(0, 0, 1.9, z - .15, z + 1.15, cor_lisa("Q"), "Q")
    return {"fixo": fixo, "rolo": virar(rolo, "x", (0, 0, 0), (8, 5.5, -2))}


def moedor():
    """Rolos em (y 10,5, z 5) e (y 10,5, z 11)."""
    familia("metal")
    fixo = base(3.4) + [pb(.8, 3.4, .8, 15.2, 8, 15.2, u=chapa(14, 14, "ghhkk", False))]
    for a, b in (((.4, 8, 0), (15.6, 14, 1.6)), ((.4, 8, 14.4), (15.6, 14, 16)), ((0, 8, 1.6), (1.6, 14, 14.4)), ((14.4, 8, 1.6), (16, 14, 14.4))):
        fixo.append(pb(*a, *b))
    for a, b in (((-.2, 13.6, -.2), (16.2, 14.8, 1.9)), ((-.2, 13.6, 14.1), (16.2, 14.8, 16.2)), ((-.2, 13.6, 1.9), (1.9, 14.8, 14.1)), ((14.1, 13.6, 1.9), (16.2, 14.8, 14.1))):
        fixo.append(pb(*a, *b, cinta))
    for x in (-.3, 14):
        for z in (-.3, 14):
            fixo.append(pb(x, 7.4, z, x + 2.3, 15.4, z + 2.3, branca))
    fixo += [pb(1, 7.6, .4, 15, 8.4, 15.6, cinta), pb(.4, 4.4, 4, .9, 7.4, 12, grade), pb(15.1, 4.4, 4, 15.6, 7.4, 12, grade)]
    fixo += sum((disco(x, 5.6, 1.7, -.1, .9, cor_lisa("S"), "ST") + disco(x, 5.6, .9, -.3, .8, cor_lisa("N"), "N") for x in (4, 12)), []) + [cx(6.4, 4.8, .3, 9.6, 6.6, .9, "k", n=arte("MNM\nkkk"))]
    out = {"fixo": fixo}
    for nome, z, passo in (("rolo_a", 5, 0), ("rolo_b", 11, 45)):
        r = disco(0, 0, 1.7, -6.2, 6.2, cor_lisa("Q"), "OWWWWWWWWWWO")
        for k in (-5.6, -2.8, 0, 2.8) if nome == "rolo_a" else (-4.2, -1.4, 1.4, 4.2):
            r += disco(0, 0, 3, k, k + 1.3, lambda q, t: "y" if q > .85 else "w", "xw") + dentes(0, 0, 3, k, k + 1.3, 4, passo, 1.6, .8, "zy\nxw")
        out[nome] = virar(r, "x", (0, 0, 0), (8, 10.5, z))
    return out


def curral():
    """Silo de racao com visor, cocho na frente e o aspersor girando em (12, 13,5, 11)."""
    familia("farm")
    fixo = [pb(.1, 0, 5.2, 15.9, 1.6, 15.95, grafite), pb(.4, 1.6, 5.4, 15.6, 7, 15.6), pb(.1, 6.8, 5.1, 15.9, 8, 15.9, cinta)]
    for x in (-.02, 13.8):
        fixo.append(pb(x, 1.2, 13.8, x + 2.22, 6.8, 16.02, branca))
    fixo += cily(5, 11, 8, 9.6, 4.6, cor_lisa("C"), "BD") + cily(5, 11, 9.6, 17.6, 4, cor_lisa("S"), "RSSSSTTT") + cily(5, 11, 13, 14, 4.2, cor_lisa("Q"), "OW")
    fixo += cily(5, 11, 17.6, 19, 4.6, cor_lisa("B"), "BCD") + cily(5, 11, 19, 20.6, 3, cor_lisa("C"), "BD") + cily(5, 11, 20.6, 21.6, 1.2, cor_lisa("Q"), "OW")
    fixo.append(cx(4, 10.4, 6.6, 6, 16.8, 7.3, "k", n=arte("kk\nLk\nMk\nNN\nNN\nkk"), s=None))                     # nivel da racao
    racao = arte("\n".join(("decdedcdedcede", "cdedcedecdedcd", "dcdecdedcedcde", "edcdedcdecdedc")))
    fixo += [cx(1, 1, .4, 15, 2, 5, "g"), pb(0, .6, 0, 16, 5.2, 1.2), pb(-.2, 5, -.2, 16.2, 5.8, 1.4, branca), cx(1.2, 2, 1.2, 14.8, 4.4, 5, "dc", u=racao)]
    for x in (0, 14.8):
        fixo += [pb(x, .6, 1.2, x + 1.2, 5.2, 5.4), pb(x - .2, 5, 1.4, x + 1.4, 5.8, 5.1, branca)]
    haste = [cx(11.3, 8, 10.3, 12.7, 13, 11.7, "RST"), pb(10.6, 8, 9.6, 13.4, 9.2, 12.4)]
    asp = cily(12, 11, 12.8, 14.4, 1.8, cor_lisa("S"), "OQ") + miolo("y", 12, 11, 1.8, 14.4) + [cx(8, 13.2, 10.4, 16, 14, 11.6, "OW")] + [cx(x, 12.2, 10.3, x + 1.4, 13.2, 11.7, "NM") for x in (8, 14.6)]
    return {"fixo": fixo + haste, "aspersor": asp}


def armazem():
    """O terminal do armazem: gavetas dos lados, cofre com visor na frente e o holograma girando em cima."""
    familia("logistica")
    gav = arte("\n".join(("BBBBBBBBBBBBBBB", "CRSSSSCRSSSSSSC", "CSSNSTCSSMNMSTC", "CTTTTTCTTTTTTTC", "DCCCCCCCCCCCCCD", "CRSSSSSSCRSSSSC", "CSSMNMSTCSSNSTC", "CTTTTTTTCTTTTTC", "EEEEEEEEEEEEEEE")))
    fixo = base(3) + [pb(.7, 3, .7, 15.3, 12.4, 15.3, e=gav, w=gav, s=gav), pb(.1, 12, .1, 15.9, 13, 15.9, cinta), pb(0, 13, 0, 16, 14.4, 16)]
    for x in (.1, 13.9):
        for z in (.1, 13.9):
            fixo.append(pb(x, 3.6, z, x + 2, 12, z + 2, branca))
    # cofre: a porta com o visor
    fixo += [pb(2.6, 3.4, 0, 13.4, 11.8, 1, branca), cx(4, 5.4, -.3, 12, 10.6, .4, "k", n=arte("kkkkkkkk\nkMNMkNkk\nkMMkkMNk\nkLMNkMMk\nkkkkkkkk")), cx(4, 3.9, -.35, 12, 4.8, 0, "OW")]
    fixo += cily(8, 8, 14.4, 15.2, 4.6, cor_lisa("S"), "RT") + cily(8, 8, 15.2, 15.4, 3.8, cor_lisa("N"), "M") + cily(8, 8, 15.4, 15.6, 3, cor_lisa("k"), "k") + cily(8, 8, 15.6, 15.8, 1.3, cor_lisa("M"), "M")
    holo = [cx(6.4, 17, 6.4, 9.6, 20.2, 9.6, "LML", **{k: arte("MMM\nMLM\nMMM") for k in "nsewud"})]
    holo += [cx(7.5, 21.2, 7.5, 8.5, 22.2, 8.5, "N"), cx(7.5, 15.9, 7.5, 8.5, 16.6, 8.5, "N")]
    return {"fixo": fixo, "holo": holo}


MAQUINAS = {"mechanical_saw": serra, "mechanical_drill": broca, "mechanical_harvester": ceifadeira, "mob_grinder": moedor, "animal_pen": curral, "warehouse": armazem}


VISTA = {"gui": {"rotation": [30, 225, 0], "scale": [.56, .56, .56]}, "ground": {"translation": [0, 3, 0], "scale": [.25, .25, .25]}, "fixed": {"scale": [.5, .5, .5]},
         "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [.375, .375, .375]},
         "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [.4, .4, .4]}, "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [.4, .4, .4]}}


def exportar(maquinas, textura):
    """{id}.json (apagada), {id}_{peca}.json, as cascas acesas {id}_luz_on, {id}_{peca}_on, ..._erro e o icone montado."""
    atlas = T.Atlas(512)
    for nome, fazer in maquinas.items():
        T.acende("off")
        apagadas = fazer()
        for k, pecas in apagadas.items():
            T.grava(f"models/block/{nome}{'' if k == 'fixo' else '_' + k}.json", T.modelo(pecas, None, atlas, textura))
        for estado in ("on", "erro"):
            T.acende(estado)
            for k, pecas in fazer().items():
                luz = T.casca(pecas, apagadas[k])
                if luz and (nome, estado) != ("warehouse", "erro"):                          # o armazem nao tem como dar problema
                    T.grava(f"models/block/{nome}_{'luz' if k == 'fixo' else k}_{estado}.json", T.modelo(luz, None, atlas, textura))
        T.acende("on")
        T.grava(f"models/item/{nome}.json", T.modelo([e for v in fazer().values() for e in v], {"display": VISTA, "gui_light": "side"}, atlas, textura))
    T.Image.fromarray(painel(16, 16)).save(os.path.join(T.ASSETS, "textures", "block", "tek_particula.png"))
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", textura + ".png"))


if __name__ == "__main__":
    exportar(MAQUINAS, "lote1_tek")
