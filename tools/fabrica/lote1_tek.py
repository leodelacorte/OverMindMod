"""Lote 1 das maquinas tek: serra, broca, ceifadeira, moedor, curral e armazem. Cada uma tem UMA peca principal."""
import os

from tek import *

ACO = lambda p: (lambda q, t: "g" if q < p else "5" if q > .9 else "i")
NUCLEO = lambda q, t: "k" if q > .88 else "h" if q > .6 else "L" if q > .46 else "M" if q > .28 else "N"


def serra():
    fixo = carcaca(1, 0, 7, 15, 10, 16)
    for x0, x1 in ((1, 6), (10, 15)):                                           # bochechas: a lamina passa no meio
        fixo += [cx(x0, 0, 1.5, x1, 8, 7.4, "painel", u="painel"), cx(x0 + 1, 8, 2.5, x1 - 1, 8.4, 6.5, "654")]
    fixo += [cx(6, 0, 1.6, 10, 1, 7, "escuro"), cx(6, 1, 6.6, 10, 9.9, 7.1, "ggk")]
    motor = virar(disco(0, 0, 3.6, 2, 12, ACO(.6), "5oiihhhiio5"[:10]) + anel(0, 0, 3.4, 4.1, 6.2, 7.8, "5555555\n4444444", "5N4"), "x", (0, 0, 7), (8, 11.6, 11.5))
    # lamina de aco claro com anel de luz perto do cubo e oito dentes finos
    lam = disco(0, 0, 6.9, -.5, .5, lambda q, t: "y" if q > .93 else "w" if q > .8 else "v" if q > .52 else "N" if q > .42 else "h", "x")
    lam += dentes(0, 0, 6.9, -.6, .6, 8, 0, 1.8, 1, "zy\nyx") + disco(0, 0, 1.9, -1.8, 1.8, lambda q, t: "N" if q < .45 else "5", "543")
    for e in lam:                                                                # a outra face da lamina
        e["f"].setdefault("s", e["f"]["n"])
    return {"fixo": fixo + motor, "lamina": virar(lam, "x", (0, 0, 0), (8, 8, 1.5))}


def broca():
    fixo = carcaca(1, 1, 5, 15, 15, 16)
    fixo += [cx(2, 0, 6, 14, 1, 15, "escuro")]
    fixo += anel(8, 8, 5, 6.7, 3.2, 5.4, "5555555\n4oo4oo4", "ohhhhho") + anel(8, 8, 4.4, 5, 3.5, 5.2, "MNNNNNM", "L")
    fixo += disco(8, 8, 4.6, 4.6, 5.2, lambda q, t: "k", "k")
    p = []
    for i, (r, a, b) in enumerate(((4.3, .4, 4.6), (3.4, -2.8, .4), (2.4, -5.6, -2.8), (1.4, -7.8, -5.6))):
        p += disco(8, 8, r, a, b, ACO(.8), "4oih") + (dentes(8, 8, r, a - .3, a + 2.2, 2, 45 * i, 1.4, .5) if i < 3 else [])
    p.append(cx(7.3, 7.3, -8.6, 8.7, 8.7, -7.4, "zyx"))
    return {"fixo": fixo, "ponta": p}


def ceifadeira():
    fixo = carcaca(1, 2, 5, 15, 14, 16, topo=painel(13.2, 11, miolo="k"))
    fixo += [cx(3, 13.9, 7, 13, 14.05, 14, "k", u=arte("\n".join(["gkgkgkgkgk"] * 7)))]
    for x in (0, 14):                                                            # bracos do rolo, com o mancal aceso
        fixo += [cx(x, 4, -3, x + 2, 7, 7, "654"), cx(x + 2 - 1.99 if x else -.02, 4.8, -2.8, x + 2.02 if x else 2, 6.2, -1.4, "N", n=None)]
    for x in (1.4, 12.6):
        for z in (6, 12):
            fixo += [cx(x, 0, z, x + 2, 3, z + 3, "ogg")]
    rolo = disco(0, 0, 2.2, -5.9, 5.9, ACO(.6), "5oihhhhhhhio")
    for g in range(4):                                                           # quatro laminas inteiras, como um cortador de grama
        for sg in ((-1, 1) if g < 2 else ()):
            rolo.append(cx(-.5, min(sg * 1.8, sg * 4.6), -5.7, .5, max(sg * 1.8, sg * 4.6), 5.7, "zyw" if sg > 0 else "wyz", rot=("z", 45 * g), o=(0, 0, 0)))
            rolo.append(cx(min(sg * 1.8, sg * 4.6), -.5, -5.7, max(sg * 1.8, sg * 4.6), .5, 5.7, "yw", rot=("z", 45 * g), o=(0, 0, 0)))
    for z in (-5.9, 4.9):                                                        # discos das pontas amarram as laminas
        rolo += disco(0, 0, 3.4, z, z + 1, ACO(.5), "54")
    return {"fixo": fixo, "rolo": virar(rolo, "x", (0, 0, 0), (8, 5.5, -2))}


def moedor():
    fixo = carcaca(0, 0, 0, 16, 8, 16, topo=painel(15.2, 16, miolo="k"))
    for a, b in (((0, 8, 0), (16, 14, 1.6)), ((0, 8, 14.4), (16, 14, 16))):
        fixo.append(cx(*a, *b, "painel", u="655"))
    for x in (0, 14.4):
        fixo.append(cx(x, 8, 1.6, x + 1.6, 14, 14.4, "painel", u="655"))
    for x in (0, 13.6):
        for z in (0, 13.6):
            fixo.append(cx(x - .1, 7.6, z - .1, x + 2.5, 15, z + 2.5, "654", u="6"))
    out = {"fixo": fixo}
    for nome, z, passo in (("rolo_a", 5, 0), ("rolo_b", 11, 45)):
        r = disco(0, 0, 1.7, -6.2, 6.2, ACO(.5), "4oihhhhhhhio")
        for k in (-5.6, -2.8, 0, 2.8) if nome == "rolo_a" else (-4.2, -1.4, 1.4, 4.2):
            r += disco(0, 0, 3, k, k + 1.3, lambda q, t: "w" if q > .85 else "v", "wv") + dentes(0, 0, 3, k, k + 1.3, 4, passo, 1.6, .8, "yx\nwv")
        out[nome] = virar(r, "x", (0, 0, 0), (8, 10.5, z))
    return out


def curral():
    fixo = carcaca(0, 0, 5, 16, 8, 16)
    # tanque de racao: vidro escuro com o nivel aceso
    tanque = disco(0, 0, 4, 0, 10, lambda q, t: "h", "ihggggghio") + disco(0, 0, 4.5, -1, 1, lambda q, t: "5" if q > .7 else "i", "54") \
        + disco(0, 0, 4.5, 9, 10.6, lambda q, t: "5" if q > .7 else "i", "54") + disco(0, 0, 2.8, 10.6, 11.6, lambda q, t: "N" if q < .4 else "o", "5")
    fixo += virar(tanque, "y", (0, 0, 0), (5, 9.2, 11))
    fixo.append(cx(4.2, 10.8, 6.9, 5.8, 17.8, 7.2, arte("LL\nMM\nNN\nNN\nNN\nMM\nLL"), s=None, e=None, w=None, u=None, d=None))
    # cocho na frente
    fixo += [cx(1, 1, .4, 15, 2, 5, "escuro"), cx(0, 1, 0, 16, 5.5, 1.2, "painel", u="6"), cx(0, 1, 1.2, 1.2, 5.5, 5.4, "654"), cx(14.8, 1, 1.2, 16, 5.5, 5.4, "654")]
    fixo.append(cx(1.2, 2, 1.2, 14.8, 4.4, 5, "escuro", u=arte("\n".join(("decdedcdedcede", "cdedcedecdedcd", "dcdecdedcedcde", "edcdedcdecdedc"))) if "d" in P else "654"))
    haste = [cx(11.2, 8, 10.2, 12.8, 13, 11.8, "654")]
    asp = virar(disco(0, 0, 1.8, -.8, .8, lambda q, t: "N" if q < .5 else "5", "54"), "y", (0, 0, 0), (12, 13.6, 11))
    asp += [cx(8, 13.2, 10.4, 16, 14, 11.6, "54")] + [cx(x, 12.2, 10.3, x + 1.4, 13.2, 11.7, "NM") for x in (8, 14.6)]
    return {"fixo": fixo + haste, "aspersor": asp}


def armazem():
    gav = arte("\n".join(("555555555555555", "5ooooo5ooooooo5"[:15], "5ohhho5ohhhhho5", "5ohNho5ohMNMho5", "5ooooo5ooooooo5", "555555555555555", "5ooooooo5ooooo5", "5ohhhhho5ohhho5", "5ohMNMho5ohNho5",
                          "5ooooooo5ooooo5", "555555555555555", "444444444444444", "333333333333333")))
    fixo = carcaca(0, 0, 0, 16, 14, 16, luz=False, e=gav, w=gav, s=gav)
    # cofre: a porta com o visor
    fixo += [cx(2.4, 2.4, -.1, 13.6, 11.8, 1, "painel"), cx(4, 5, -.5, 12, 10.4, .2, "k", n=arte("\n".join(["LLLLLLLL"] + ["LggggggL"] * 3 + ["LLLLLLLL"])))]
    fixo.append(cx(4, 3.2, -.4, 12, 4.2, 0, "6"))
    proj = disco(0, 0, 4.4, 0, 1, lambda q, t: "5" if q > .85 else "N" if q > .7 else "h" if q > .35 else "M", "5")
    fixo += virar(proj, "y", (0, 0, 0), (8, 14, 8))
    holo = [cx(6.4, 17, 6.4, 9.6, 20.2, 9.6, "LML", **{k: arte("MMM\nMLM\nMMM") for k in "nsewud"})]
    holo += [cx(7.5, 21.2, 7.5, 8.5, 22.2, 8.5, "N"), cx(7.5, 15.2, 7.5, 8.5, 16, 8.5, "N")]
    return {"fixo": fixo, "holo": holo}


MAQUINAS = {"mechanical_saw": serra, "mechanical_drill": broca, "mechanical_harvester": ceifadeira, "mob_grinder": moedor, "animal_pen": curral, "warehouse": armazem}


VISTA = {"gui": {"rotation": [30, 225, 0], "scale": [.56, .56, .56]}, "ground": {"translation": [0, 3, 0], "scale": [.25, .25, .25]}, "fixed": {"scale": [.5, .5, .5]},
         "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [.375, .375, .375]},
         "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [.4, .4, .4]}, "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [.4, .4, .4]}}


def exportar(maquinas, textura):
    """{id}.json (apagada), {id}_{peca}.json, as cascas acesas {id}_luz_on, {id}_{peca}_on, ..._erro e o icone montado."""
    atlas = T.Atlas()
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
