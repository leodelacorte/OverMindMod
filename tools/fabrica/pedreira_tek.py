"""A pedreira no estilo tek de 16 px (docs/ESTUDO_ESTILO.md). Escreve texturas, o bloco, o item e as pecas moveis.

    python3 tools/fabrica/pedreira_tek.py
"""
import json
import os

from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek")
H = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))
ACO = [H(c) for c in ("1d1b2b", "34344a", "4f5468", "737c90", "a3b0bd", "d6e2e4")]      # sombra arroxeada, luz esverdeada
LAT = [H(c) for c in ("7a4a10", "a9741a", "d9a526", "ffcc38", "ffe56e", "fff6b8")]      # latao amarelo, sem marrom
VID = [H(c) for c in ("070b14", "0e1a2a", "1c3a55")]
AMB = [H(c) for c in ("c85a10", "ff9f1c", "ffd879")]
ERRO = [H(c) for c in ("8a1020", "ff3b3b", "ff9a8a")]


def nova(cor):
    return Image.new("RGB", (16, 16), cor)


def moldura(d, h=16):
    b = h - 1
    d.rectangle([0, 0, 15, b], outline=ACO[1])
    d.rectangle([1, 1, 14, b - 1], outline=ACO[3])
    d.line([0, 0, 15, 0], fill=ACO[2])
    d.line([1, 1, 14, 1], fill=ACO[4])
    d.line([1, 1, 1, b - 1], fill=ACO[4])
    d.line([2, b - 1, 14, b - 1], fill=ACO[2])
    d.line([14, 2, 14, b - 1], fill=ACO[2])
    d.line([0, b, 15, b], fill=ACO[0])
    for x, y in ((0, 0), (15, 0), (0, b), (15, b)):
        d.point((x, y), fill=ACO[0])
    d.line([4, 1, 6, 1], fill=ACO[5])


def listras(tons, vertical=True):
    im = nova(tons[0])
    d = ImageDraw.Draw(im)
    for i in range(16):
        d.line([i, 0, i, 15] if vertical else [0, i, 15, i], fill=tons[i % len(tons)])
    return im


def texturas():
    t = {}
    # frente (16 x 11): visor de vidro com aro amarelo e uma trilha fina embaixo
    im = nova(ACO[2]); d = ImageDraw.Draw(im); moldura(d, 11)
    d.rectangle([3, 2, 12, 6], fill=VID[1], outline=LAT[2])
    d.line([3, 2, 12, 2], fill=LAT[1]); d.line([3, 6, 12, 6], fill=LAT[3])
    d.line([4, 3, 11, 3], fill=VID[0]); d.point((10, 3), fill=VID[2]); d.point((11, 4), fill=VID[2])
    d.line([3, 8, 6, 8], fill=ACO[0]); d.line([7, 8, 12, 8], fill=ACO[1]); d.point((3, 8), fill=LAT[3])
    t["frente"] = im
    # lado (16 x 11): fendas de ventilacao e o rasgo da faixa de luz
    im = nova(ACO[2]); d = ImageDraw.Draw(im); moldura(d, 11)
    for y in (3, 5):
        d.line([4, y, 11, y], fill=ACO[0]); d.line([4, y + 1, 11, y + 1], fill=ACO[3])
    d.rectangle([3, 8, 12, 8], fill=ACO[0])
    t["lado"] = im
    # tampo: um aro so, em volta do furo da broca
    im = nova(ACO[2]); d = ImageDraw.Draw(im); moldura(d)
    d.rectangle([4, 4, 11, 11], fill=VID[0], outline=LAT[2])
    d.rectangle([6, 6, 9, 9], fill=VID[1])
    t["topo"] = im
    t["aco"] = nova(ACO[2]); moldura(ImageDraw.Draw(t["aco"]))
    t["motor"] = listras([ACO[i] for i in (1, 2, 3, 3, 2, 2, 1, 0)])
    t["bobina"] = listras([LAT[i] for i in (2, 3, 4, 5, 4, 3, 2, 1)])
    t["cromo"] = listras([ACO[i] for i in (3, 4, 5, 5, 4, 3, 2, 2)])
    t["cabo"] = listras([ACO[i] for i in (2, 1, 0, 1)], vertical=False)
    # broca: estrias na diagonal, para o giro aparecer
    im = nova(ACO[4]); d = ImageDraw.Draw(im)
    for y in range(16):
        for x in range(16):
            d.point((x, y), fill=ACO[(5, 4, 3, 1)[(x + y) % 4]])
    t["ponta"] = im
    for nome, c in (("luz_apagada", (ACO[0], ACO[1])), ("luz_ambar", (AMB[1], AMB[2])), ("luz_erro", (ERRO[1], ERRO[2]))):
        im = nova(c[0]); d = ImageDraw.Draw(im); d.rectangle([0, 0, 15, 0], fill=c[1]); d.rectangle([5, 0, 10, 15], fill=c[1])
        t[nome] = im
    return t


LADOS = ("north", "south", "east", "west", "up", "down")


def caixa(x0, y0, z0, x1, y1, z1, tex, faces=None):
    """Um cubo; o uv acompanha o tamanho da face, para o pixel nunca esticar."""
    tam = {"north": (x1 - x0, y1 - y0), "south": (x1 - x0, y1 - y0), "east": (z1 - z0, y1 - y0), "west": (z1 - z0, y1 - y0),
           "up": (x1 - x0, z1 - z0), "down": (x1 - x0, z1 - z0)}
    f = {}
    for lado in LADOS:
        w, h = tam[lado]
        f[lado] = {"uv": [0, 0, round(min(16, w), 3), round(min(16, h), 3)], "texture": "#" + (faces or {}).get(lado, tex)}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": f}


# as luzes: (x0, y0, z0, x1, y1, z1); apagadas no bloco, acesas pelo QuarryRenderer
LUZES = [(5, 6.2, -.02, 11, 7.2, .3), (5, 6.2, 15.7, 11, 7.2, 16.02),          # visores
         (-.02, 2.2, 3.5, .3, 3.0, 12.5), (15.7, 2.2, 3.5, 16.02, 3.0, 12.5),   # faixas dos lados
         (4.2, 22, 4.2, 11.8, 23, 11.8),                                        # anel do motor
         (4, 25.7, 11.3, 12, 26.6, 11.55)]                                      # ponte


def corpo():
    e = [caixa(0, 0, 0, 16, 11, 16, "lado", {"north": "frente", "south": "frente", "up": "topo", "down": "aco"})]
    for x in (1, 13):
        e.append(caixa(x, 11, 12.5, x + 2, 25, 14.5, "aco"))
    e.append(caixa(.5, 25, 11.5, 15.5, 27.5, 15, "aco"))
    e.append(caixa(6.5, 25.05, 8, 9.5, 27, 11.5, "aco"))                        # braco que segura o motor
    e.append(caixa(4.5, 20.5, 4.5, 11.5, 25.05, 11.5, "motor"))
    for x0 in (2.6, 12.2):
        e.append(caixa(x0, 11, 7.4, x0 + 1.2, 23.4, 8.6, "cabo"))
    e.append(caixa(3.8, 22.2, 7.45, 4.5, 23.4, 8.55, "cabo"))
    e.append(caixa(11.5, 22.2, 7.45, 12.2, 23.4, 8.55, "cabo"))
    return e


def broca():
    """A parte que gira (pivo x 8, z 8): bobina, haste e o cone apontado para baixo."""
    e = [caixa(5, 18.8, 5, 11, 20.5, 11, "bobina"), caixa(7, 17, 7, 9, 18.8, 9, "cromo")]
    for y0, y1, r in ((15.6, 17, 3.6), (14.4, 15.6, 2.8), (13.2, 14.4, 2.0), (12.2, 13.2, 1.3), (11.1, 12.2, .6)):
        e.append(caixa(8 - r, y0, 8 - r, 8 + r, y1, 8 + r, "ponta"))
    e.append(caixa(3.6, 16, 7.5, 12.4, 16.7, 8.5, "cromo"))                      # aletas: mostram o giro
    return e


def luzes(tex, folga=0.0):
    return [caixa(x0 - folga, y0 - folga, z0 - folga, x1 + folga, y1 + folga, z1 + folga, tex) for x0, y0, z0, x1, y1, z1 in LUZES]


def modelo(elementos, extra=None):
    usadas = sorted({f["texture"][1:] for e in elementos for f in e["faces"].values()})
    tex = {k: "modtek:block/quarry_tek_" + k for k in usadas}
    tex["particle"] = "modtek:block/quarry_tek_aco"
    m = {"credit": "ModTek - tools/fabrica/pedreira_tek.py", "render_type": "minecraft:cutout", "textures": tex, "elements": elementos}
    m.update(extra or {})
    return m


def grava(caminho, dado):
    with open(os.path.join(ASSETS, caminho), "w") as f:
        json.dump(dado, f, separators=(",", ":"))


def main():
    for nome, im in texturas().items():
        im.save(os.path.join(ASSETS, "textures", "block", f"quarry_tek_{nome}.png"))
    with open(os.path.join(ASSETS, "models", "item", "quarry.json")) as f:
        display = json.load(f)["display"]
    grava("models/block/quarry.json", modelo(corpo() + luzes("luz_apagada")))
    grava("models/block/quarry_broca.json", modelo(broca()))
    grava("models/block/quarry_luz_on.json", modelo(luzes("luz_ambar", .03)))
    grava("models/block/quarry_luz_erro.json", modelo(luzes("luz_erro", .03)))
    grava("models/item/quarry.json", modelo(corpo() + broca() + luzes("luz_ambar"), {"display": display, "gui_light": "side"}))


if __name__ == "__main__":
    main()
