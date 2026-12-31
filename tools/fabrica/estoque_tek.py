"""Armazenamento e energia no tek com cor: dois Tambores, Tanque, quatro Cubos, Fonte Criativa e Projetor.

Pecas separadas: "fixo" vai no bloco, o resto e do renderer (core/client/MovingRenderers e simulation/client/HoloProjectorRenderer).

Estoque se empilha: tambores, tanque e cubos cabem num bloco so. Frente = norte (z 0).
Presas ao renderer: janela do tambor (vidro em x 4.6..11.4, y 4.4..11.6), liquido do tanque (r 6.5, y 2.8..12.8), faixas e estrela dos cubos.
"""
import os

from cor_tek import *
from lote1_tek import VISTA
from mega_tek import aro_ouro, barril
from rede_tek import anelz, placa

NIVEL = {1: "a8ffc0 4fdc7c 2a8f58", 2: "d4f4ff 48c4ff 2478c0", 3: "fff4b8 ffcf48 c8862a", 4: "ffd8f0 ff74cc b23a8e"}      # luz de cada cubo: verde, azul, amarelo, rosa


APAGADO = False                                                                     # no bloco a luz do cubo fica escura: quem acende e o renderer


def cores(nome, luz=2):
    familia(nome)
    P.update(zip("*+-", map(H, ("3a4152 262b3a 1a1d29" if APAGADO else NIVEL[luz]).split())))


def janela(x0, y0, x1, y1, z):
    """Moldura branca com vidro escuro: no jogo aparecem ali o item, a barra e a quantidade."""
    w, h = round(x1 - x0) - 2, round(y1 - y0) - 2
    tela = [["k"] * w for _ in range(h)]
    b = [pb(x0, y0, z, x1, y1, z + 2, branca), cx(x0 + 1, y0 + 1, z - .15, x1 - 1, y1 - 1, z + .5, "k", n=arte("\n".join("".join(l) for l in tela)))]
    for x in (x0 - .3, x1 - 1.1):
        for y in (y0 - .3, y1 - 1.1):
            b.append(pb(x, y, z - .35, x + 1.4, y + 1.4, z + .6, cinta))
    return b


def item_previa(z):
    """So na previa: um diamante na janela, a barra de cheio e as luzinhas da quantidade."""
    ling = np.array([[H({"a": "bff4ee", "b": "4adfd2", "c": "1f9a98", "d": "125c66"}[c]) for c in l] for l in ("daaaad", "dabbbc", "dbbbcc", "dddddd")], np.uint8)
    return [cx(5.8, 7.6, z - .5, 10.2, 10.8, z - .2, "k", n=ling), cx(6.4, 5.4, z - .5, 11, 6.2, z - .2, "B"), cx(5, 5.4, z - .45, 11, 6.2, z - .2, "g")]


def tambor():
    """Barril de oito lados: tampa branca que entra no de cima, duas cintas e a janela do item."""
    cores("logistica")
    b = cily(8, 8, 0, 1.4, 7, cor_lisa("i"), "hi") + barril(8, 8, 6.7, 1.4, 14.2, chapa, "C")
    for y in (1.2, 12.4):
        b += aro_ouro(8, 8, 7.3, y, 1.8)
    b += cily(8, 8, 14.2, 15.4, 6.4, cor_lisa("S"), "RST") + cily(8, 8, 15.4, 15.7, 5, cor_lisa("C"), "CD") + cily(8, 8, 15.7, 16, 2, cor_lisa("i"), "hi")
    for x in (.2, 14.2):                                                           # alcas dos lados
        b += [pb(x, 6, 6, x + 1.6, 10, 10, grafite), cx(x - .1 if x < 8 else x + 1, 7, 6.6, x + .6 if x < 8 else x + 1.7, 9, 9.4, "RST")]
    return {"fixo": b + janela(3.6, 3.4, 12.4, 12.6, .3)}


def tambor_grande():
    """O reforcado: o mesmo barril preso numa gaiola de quatro colunas, com tampa de cofre."""
    cores("logistica")
    b = [pb(0, 0, 0, 16, 2, 16, grafite), pb(0, 14, 0, 16, 16, 16, placa())] + barril(8, 8, 7.2, 2, 14, chapa, "C")
    for y in (4.2, 10.2):
        b += aro_ouro(8, 8, 7.6, y, 1.6)
    for x in (0, 13.2):
        for z in (0, 13.2):
            b += [pb(x, 1.6, z, x + 2.8, 14, z + 2.8, branca), pb(x - .15, 1.8, z - .15, x + 2.95, 3.6, z + 2.95, cinta), pb(x - .15, 12.2, z - .15, x + 2.95, 14.2, z + 2.95, cinta)]
    b += cily(8, 8, 15.8, 16.1, 5, cor_lisa("S"), "RS") + cily(8, 8, 16.05, 16.3, 3.8, lambda q, t: "k" if .55 < q < .8 else "Q", "QW")
    for x in (-.1, 15.3):                                                          # volantes do cofre dos lados
        b += cilx(x, x + .8, 8, 8, 2.8, cor_lisa("i"), "hi") + cilx(x - .1, x + .9, 8, 8, 1.6, cor_lisa("Q"), "OQW")
    return {"fixo": b + janela(3.6, 3.4, 12.4, 12.6, -.1)}


def tanque(cheio=.68, cor=("3f9bea", "2f7fd0")):
    """O liquido ocupa o bloco: vidro de oito lados entre duas tampas grossas, com regua de nivel na frente."""
    cores("quimica")
    b = [pb(0, 0, 0, 16, 1.4, 16, grafite)] + barril(8, 8, 7.4, 1, 2.8, placa(), "C") + aro_ouro(8, 8, 7.6, 2.4, 1.2)
    b += aro_ouro(8, 8, 7.6, 12.6, 1.2) + barril(8, 8, 7.4, 13.4, 15, placa(), "C") + cily(8, 8, 15, 15.8, 5.4, cor_lisa("S"), "RST") + cily(8, 8, 15.8, 16, 3.4, cor_lisa("i"), "hi")
    for x in (.3, 13.9):
        for z in (.3, 13.9):
            b += [pb(x, 1.2, z, x + 1.8, 15, z + 1.8), pb(x - .3, 7.2, z - .3, x + 2.1, 8.8, z + 2.1, cinta), pb(x - .3, 14, z - .3, x + 2.1, 16, z + 2.1, branca)]
    regua = arte("SSS\nSkk\nSSk\nSkk\nSSk\nSkk\nSSk\nSkk\nSSS")
    b += [pb(6.8, 3, .5, 9.2, 13, 1.2, branca, n=regua)]
    P["("], P[")"] = H(cor[0]), H(cor[1])
    liq = cily(8, 8, 2.8, 2.8 + 10 * cheio, 6.5, cor_lisa("("), "()")
    return {"fixo": b, "liquido": liq, "vidro": oito(8, 8, 6.8, 3.4, 12.8, vidro_lado)}


def cubo(n):
    """A pilha ocupa o bloco e a luz e a carga. A cada nivel: mais faixas de luz, quinas brancas, barramentos e, no quantico, uma estrela no vidro."""
    cores("energia", n)
    quina, topo, faixas = chapa if n == 1 else branca, [], []
    b = [pb(0, 0, 0, 16, 1.6, 16, grafite), pb(.4, 1.4, .4, 15.6, 3, 15.6, placa()), pb(.4, 13, .4, 15.6, 14.6, 15.6, placa()), pb(.8, 14.4, .8, 15.2, 15.6, 15.2, branca if n > 2 else chapa)]
    for x in (0, 12.8):
        for z in (0, 12.8):
            b += [pb(x, 0, z, x + 3.2, 3.8, z + 3.2, quina), pb(x, 12.2, z, x + 3.2, 16, z + 3.2, quina)]
            c = x + .5 if x == 0 else x + .9
            d = z + .5 if z == 0 else z + .9
            b.append(pb(c, 3.6, d, c + 1.8, 12.4, d + 1.8, cinta if n == 1 else chapa))
            if n > 2:
                topo += [cx(x - .1, 2.2, z - .1, x + 3.3, 3, z + 3.3, "+"), cx(x - .1, 13, z - .1, x + 3.3, 13.8, z + 3.3, "+")]
    b += cily(8, 8, 15.5, 15.8, 4.6, cor_lisa("i"), "hi")
    topo += cily(8, 8, 15.75, 16, 3, cor_lisa("+"), "+")
    if n < 4:
        r = 6.2
        b += barril(8, 8, r, 3, 13, chapa if n < 3 else branca, "C") + aro_ouro(8, 8, r + .5, 3, 1.4) + aro_ouro(8, 8, r + .5, 11.6, 1.4)
        h = (4, 2.2, 1.5)[n - 1]                                                   # faixas de luz: uma larga, duas, tres
        for i in range(n):
            y = 8 + (i - (n - 1) / 2) * (h + .9) - h / 2
            b += cily(8, 8, y - .35, y + h + .35, r + .15, cor_lisa("i"), "hi")
            faixas.append(cily(8, 8, y, y + h, r + .35, cor_lisa("+"), "*++-"))
        if n > 1:                                                                  # barramentos dos quatro lados
            for x, z in ((8, .9), (8, 15.1), (.9, 8), (15.1, 8)):
                a, c = (1.3, .8) if x == 8 else (.8, 1.3)
                b.append(pb(x - a, 3, z - c, x + a, 13, z + c, grafite))
                for y in (3.4, 11) + ((7.2,) if n > 2 else ()):
                    b.append(pb(x - a - .3, y, z - c - .2, x + a + .3, y + 1.6, z + c + .2, cinta))
        return {"fixo": b, "topo": topo, "faixas": faixas}
    b += aro_ouro(8, 8, 6.7, 3, 1.4) + aro_ouro(8, 8, 6.7, 11.6, 1.4) + cily(8, 8, 4.2, 4.7, 5, cor_lisa("i"), "hi") + cily(8, 8, 11.3, 11.8, 5, cor_lisa("i"), "hi")
    topo += cily(8, 8, 4.6, 4.9, 2.6, cor_lisa("+"), "+")
    face, estrela = arte("**++\n*+++\n+++-\n++--"), []
    for a, h, g in ((2.6, 2.6, 1), (4.3, 1, 0), (1.1, 3.4, 0), (1.9, 1.9, 0)):
        estrela.append(cx(8 - a, 8 - h, 8 - a, 8 + a, 8 + h, 8 + a, "+", rot=("y", 45) if g else None, o=(8, 8, 8), **{f: face for f in "nsewud"}))
    return {"fixo": b, "topo": topo, "estrela": estrela, "vidro": oito(8, 8, 6.1, 4.2, 11.8, vidro_lado)}


def fonte():
    """Criativa: um raio dentro de um aro dourado em pe, segurado por dois bracos. Roxo na base, como o Nucleo de Rede."""
    cores("ciencia", 3)
    y = 11.6
    b = base(3) + barril(8, 8, 5.6, 3, 4.4, placa(), "C") + aro_ouro(8, 8, 5.9, 3.9, 1)
    for x, lado in ((0, 1), (12.8, -1)):
        b += [pb(x, 3, 5.4, x + 3.2, 10, 10.6), pb(x - .3, 5.4, 5.1, x + 3.5, 7, 10.9, cinta)]
        b += cilx(x - .2, x + 3, y, 8, 2.9, cor_lisa("S"), "RST")
        b += cilx(x - .8, x - .1, y, 8, 1.7, cor_lisa("Q"), "OQW") if lado > 0 else cilx(x + 2.9, x + 3.6, y, 8, 1.7, cor_lisa("Q"), "OQW")
    aro = anelz(8, y, 5, 6.6, 6.7, 9.3, "OQW")
    raio = anel(8, y, 4.7, 5.05, 7.3, 8.7, "+", "+")
    for i, (x0, x1) in enumerate(((7.6, 10.6), (6.9, 9.9), (6.2, 9.2), (5.4, 11), (5.4, 10.4), (7.6, 9.7), (6.9, 8.9), (6.4, 7.8))):       # o raio em degraus, lido de frente
        t = y + 4.6 - i * 1.15
        raio.append(cx(16 - x1, t - 1.17, 7.2, 16 - x0, t, 8.8, "*+", n=arte("+*+"), s=arte("+*+"), e=arte("+"), w=arte("+")))
    return {"fixo": b, "aro": aro, "raio": raio}


def claro(t, a):
    """Textura de luz meio transparente."""
    t = arte(t)
    return np.dstack([t, np.full(t.shape[:2], a, np.uint8)])


def projetor():
    """Uma lente enorme em degraus apontada para cima; em volta, quatro pinos que prendem a imagem. O holograma e de luz, da para ver atraves."""
    cores("eletronica")
    b = base(3) + barril(8, 8, 6.3, 3, 5, placa(), "C") + aro_ouro(8, 8, 6.6, 4.6, 1.2) + cily(8, 8, 5.8, 8, 5.4, cor_lisa("S"), "RST")
    b += cily(8, 8, 8, 9, 4.7, cor_lisa("i"), "hi") + cily(8, 8, 8.4, 8.7, 4.8, cor_lisa("N"), "N") + cily(8, 8, 9, 10, 4, cor_lisa("S"), "RST") + cily(8, 8, 9.9, 10.15, 3.2, lambda q, t: "k" if q > .8 else "M" if q > .4 else "N", "M")
    for x in (.5, 13.3):
        for z in (.5, 13.3):
            b += [pb(x, 3.4, z, x + 2.2, 10, z + 2.2, branca), pb(x - .3, 6, z - .3, x + 2.5, 7.4, z + 2.5, cinta), cx(x + .5, 10, z + .5, x + 1.7, 11.2, z + 1.7, "N")]
    b.append(pb(4.6, 3.4, -.3, 11.4, 5.2, .8, grafite, n=arte("kkkkkkk\nkNNkMkM\nkkkkkkk")))
    y = 14
    parede, telha = claro("NNNNNNN\nMLLMLLM\nMLLMLLM\nMMMMMMM", 170), claro("NNN", 210)
    porta = claro("NNNNNNN\nMLLMkkM\nMLLMkkM\nMMMMkkM", 190)
    holo = [cx(4.6, y, 5, 11.4, y + 4, 11, "M", **{**{f: parede for f in "sew"}, "n": porta, "u": telha, "d": telha})]
    for i in range(4):                                                             # telhado de duas aguas
        holo.append(cx(3.8 + i * 1.1, y + 4 + i, 4.2, 12.2 - i * 1.1, y + 5 + i, 11.8, "M", **{f: claro("NNN" if i % 2 == 0 else "MMM", 200) for f in "nsewud"}))
    feixe = oito(8, 8, 3, 10.2, 13.6, lambda w, h: claro("M\nM\nN\nN", 70))
    return {"fixo": b, "holo": holo, "feixe": feixe}


BLOCOS = {"item_drum": tambor, "item_drum_large": tambor_grande, "fluid_tank": tanque, "holo_projector": projetor, **{f"energy_cube_t{n}": (lambda n=n: cubo(n)) for n in (1, 2, 3, 4)}, "creative_source": fonte}


ICONE = {"holo_projector": .68, "creative_source": .74}


def inteiro(nome):
    return [e for p in BLOCOS[nome]().values() for e in (sum(p, []) if p and isinstance(p[0], list) else p)]


def cena(nome):
    return inteiro(nome) + (item_previa(.3 if nome == "item_drum" else -.1) if "drum" in nome else [])


def main():
    global APAGADO
    atlas, tex = T.Atlas(512), "estoque_tek"
    modelo = lambda pecas, extra=None: T.modelo(pecas, extra, atlas, tex)
    chao = {"parent": "minecraft:block/block"}
    tinta = lambda pecas: [dict(e, tinta=True) for e in pecas]
    T.acende("on")
    for nome, fazer in BLOCOS.items():
        m = fazer()
        APAGADO = "cube" in nome
        fixo = fazer()
        APAGADO = False
        corpo = modelo(fixo["fixo"] + fixo.get("topo", []) + sum(fixo.get("faixas", []), []) + m.get("aro", []), chao)
        aceso = m.get("raio", [])
        if nome == "holo_projector":                                               # as lampadas dele ficam sempre acesas
            T.acende("off")
            aceso = T.casca(m["fixo"], fazer()["fixo"])
            T.acende("on")
            fazer()
        for e in modelo(aceso)["elements"]:                                        # luz propria no modelo: sem custo por quadro
            e["forge_data"] = {"block_light": 15, "sky_light": 15}
            for f in e["faces"].values():
                f.pop("tintindex", None)
            corpo["elements"].append(e)
        T.grava(f"models/block/{nome}.json", corpo)
        if "topo" in m:                                                            # um tiquinho maior que a parte apagada
            T.grava(f"models/block/{nome}_topo.json", modelo(tinta(infla(m["topo"]))))
        if "faixas" in m:
            T.grava(f"models/block/{nome}_faixa.json", modelo(tinta(infla(m["faixas"][0]))))
        for p in ("estrela", "vidro", "holo", "feixe"):
            if p in m:
                T.grava(f"models/block/{nome}_{p}.json", modelo(tinta(m[p]) if p == "estrela" else m[p]))
        m = inteiro(nome) if nome != "fluid_tank" else m["fixo"] + m["vidro"]      # o icone do tanque e o tanque vazio
        T.grava(f"models/item/{nome}.json", modelo(encolher(m, ICONE.get(nome, .95)), {"display": VISTA, "gui_light": "side", **({"render_type": "minecraft:translucent"} if nome in ("fluid_tank", "holo_projector", "energy_cube_t4") else {})}))
    ref = {"model": "modtek:block/holo_projector"}
    T.grava("blockstates/holo_projector.json", {"variants": {"active=false": ref, "active=true": ref}})
    print("atlas usado ate a linha", atlas.y + atlas.alto)
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))


def infla(pecas, d=.03):
    return [dict(e, a=tuple(v - d for v in e["a"]), b=tuple(v + d for v in e["b"])) for e in pecas]


if __name__ == "__main__":
    main()
