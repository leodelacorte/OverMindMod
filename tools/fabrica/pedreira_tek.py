"""A pedreira no estilo tek (docs/ESTUDO_ESTILO.md): 1 pixel do modelo = 1 pixel da textura, com a luz pintada face a face.

    python3 tools/fabrica/pedreira_tek.py
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek")
H = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))
# rampas com mudanca de tom: sombra arroxeada, luz esverdeada no aco; sombra alaranjada, luz clara no latao
R = {
    "claro":  [H(c) for c in ("34364c", "50556c", "6f778d", "8f99ac", "b0bbc8", "d3dee2", "f4fbfa")],   # molduras
    "escuro": [H(c) for c in ("0e0d17", "181724", "222233", "2d2e41", "3a3c51", "4b4f65", "626880")],   # paineis
    "latao":  [H(c) for c in ("4a2408", "7a4a10", "a9741a", "d9a526", "ffcc38", "ffe56e", "fff6b8")],
    "cromo":  [H(c) for c in ("2b2c3d", "474b60", "6b7286", "929cae", "b9c5d0", "dfe9ea", "ffffff")],
}
LUZ = {"apagada": [H(c) for c in ("120f16", "2a2126", "453430")], "ambar": [H(c) for c in ("e0700f", "ffab28", "fff0bc")],
       "erro": [H(c) for c in ("a81428", "ff4444", "ffc0b0")]}


# ---------------------------------------------------------------- pintura de uma face
def pinta(mat, w, h, face):
    im = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(im)
    rng = random.Random(f"{mat}{w}x{h}{face == 'up'}")
    if mat.startswith("luz_"):
        c = LUZ[mat[4:]]
        d.rectangle([0, 0, w - 1, h - 1], fill=c[1])
        if w >= h and w >= 3:
            d.line([1, h // 2, w - 2, h // 2], fill=c[2])
            d.point((0, h // 2), fill=c[0]); d.point((w - 1, h // 2), fill=c[0])
        elif h >= 3:
            d.line([w // 2, 1, w // 2, h - 2], fill=c[2])
            d.point((w // 2, 0), fill=c[0]); d.point((w // 2, h - 1), fill=c[0])
        return im
    if mat == "furo":
        d.rectangle([0, 0, w - 1, h - 1], fill=R["escuro"][0])
        if w > 2 and h > 2:
            d.rectangle([1, 1, w - 2, h - 2], outline=R["escuro"][2])
        return im
    if mat == "cromo":
        for x in range(w):
            d.line([x, 0, x, h - 1], fill=R["cromo"][(2, 4, 6, 3)[x * 4 // max(4, w)]])
        return im
    if mat == "broca":                                  # metal usinado: faixas lisas e um sulco so, sem xadrez
        for y in range(h):
            d.line([0, y, w - 1, y], fill=R["cromo"][5 if y == 0 else 2 if y == h - 1 else 4])
        for x in range(1, w - 1, 6):                    # o sulco desce na diagonal
            for y in range(h):
                if x + y < w - 1:
                    d.point((x + y, y), fill=R["cromo"][2])
        return im
    nome, _, extra = mat.partition("_")
    rampa = R[nome]
    d.rectangle([0, 0, w - 1, h - 1], fill=rampa[3])
    # escovado: riscos curtos na horizontal, em dois tons vizinhos
    for y in range(h if w >= 5 else 0):                                         # peca estreita fica lisa
        x = rng.randint(-3, 1)
        while x < w:
            n = rng.randint(2, 5)
            t = rng.choice((2, 3, 3, 4))
            d.line([max(0, x), y, min(w - 1, x + n - 1), y], fill=rampa[t])
            x += n
    for _ in range((w * h) // 40):                                              # manchas de tom: metal, nao plastico
        x, y = rng.randint(0, max(0, w - 3)), rng.randint(0, max(0, h - 2))
        d.rectangle([x, y, x + rng.randint(1, 2), y + rng.randint(0, 1)], fill=rampa[rng.choice((2, 4))])
    if w == 1 or h == 1:
        d.line([0, 0, w - 1, h - 1], fill=rampa[4])
        return im
    # chanfro e desgaste
    d.line([0, 0, w - 1, 0], fill=rampa[5 if min(w, h) >= 3 else 4])
    d.line([0, h - 1, w - 1, h - 1], fill=rampa[1])
    if min(w, h) >= 3:
        d.line([0, 1, 0, h - 2], fill=rampa[4])
        d.line([w - 1, 1, w - 1, h - 2], fill=rampa[2])
        d.point((0, 0), fill=rampa[6]); d.point((w - 1, h - 1), fill=rampa[0])
        for _ in range(max(1, w // 5)):                                         # quina gasta: o metal cru aparece
            d.point((rng.randint(1, w - 2), 0), fill=rampa[6])
            d.point((rng.randint(1, w - 2), rng.choice((1, h - 2))), fill=rampa[2])
    if extra == "rebite" and w >= 3 and h >= 3:
        cantos = {(1, 1), (w - 2, h - 2)} if w >= 5 and h >= 5 else {(w // 2, h // 2)}
        for x, y in cantos:
            d.point((x, y), fill=rampa[5]); d.point((min(w - 1, x + 1), min(h - 1, y + 1)), fill=rampa[1])
    latao = R["latao"]
    if extra == "placa" and w >= 10 and h >= 5:                                 # aletas e a trilha de circuito
        for x in (2, 4, 6):
            d.line([x, 1, x, h - 2], fill=rampa[0]); d.line([x + 1, 1, x + 1, h - 2], fill=rampa[5])
        d.line([8, h - 2, 9, h - 2], fill=latao[2]); d.line([10, h - 3, 10, 2], fill=latao[2]); d.line([11, 1, w - 2, 1], fill=latao[2])
        d.point((8, h - 2), fill=latao[5]); d.point((w - 2, 1), fill=latao[5])
    if extra == "trilha" and w >= 12 and h >= 12:
        for seg in ((2, 3, 2, h - 6), (2, h - 6, 3, h - 5), (w - 3, 4, w - 3, h - 4), (w - 4, 3, w - 3, 4)):
            d.line(seg, fill=latao[2])
        for x, y in ((2, 3), (3, h - 5), (w - 4, 3), (w - 3, h - 4)):
            d.point((x, y), fill=latao[5])
    if extra == "rasgo" and w >= 3 and h >= 6:                                  # o rasgo onde a luz assenta
        d.rectangle([w // 2 - 1, 1, w // 2 + 1 - (w % 2 == 0), h - 2], fill=rampa[0])
    return im


# ---------------------------------------------------------------- atlas
class Atlas:
    LADO = 256

    def __init__(self):
        self.im = Image.new("RGBA", (self.LADO, self.LADO), (0, 0, 0, 0))
        self.x = self.y = self.alto = 0
        self.feitas = {}

    def uv(self, mat, w, h, face):
        chave = (mat, w, h, "up" if face == "up" else "lado")
        if chave not in self.feitas:
            face_im = pinta(mat, w, h, face).convert("RGBA")
            if self.x + w + 2 > self.LADO:
                self.x, self.y, self.alto = 0, self.y + self.alto, 0
            assert self.y + h + 2 <= self.LADO, "atlas cheio"
            # borda repetida em volta, para o mipmap nao puxar o vizinho
            grande = face_im.resize((w + 2, h + 2), Image.NEAREST)
            grande.paste(face_im, (1, 1))
            self.im.paste(grande, (self.x, self.y))
            self.feitas[chave] = (self.x + 1, self.y + 1)
            self.x += w + 2
            self.alto = max(self.alto, h + 2)
        x, y = self.feitas[chave]
        k = 16 / self.LADO
        return [round(x * k, 4), round(y * k, 4), round((x + w) * k, 4), round((y + h) * k, 4)]


ATLAS = Atlas()
LADOS = ("north", "south", "east", "west", "up", "down")


def caixa(x0, y0, z0, x1, y1, z1, mat, faces=None, sem=()):
    tam = {"north": (x1 - x0, y1 - y0), "south": (x1 - x0, y1 - y0), "east": (z1 - z0, y1 - y0), "west": (z1 - z0, y1 - y0),
           "up": (x1 - x0, z1 - z0), "down": (x1 - x0, z1 - z0)}
    f = {}
    for lado in LADOS:
        if lado in sem:
            continue
        w, h = (max(1, math.ceil(v - 1e-6)) for v in tam[lado])
        f[lado] = {"uv": ATLAS.uv((faces or {}).get(lado, mat), w, h, lado), "texture": "#t"}
    return {"from": [round(v, 3) for v in (x0, y0, z0)], "to": [round(v, 3) for v in (x1, y1, z1)], "faces": f}


def redondo(y0, y1, r, mat, cx=8, cz=8):
    """Octogono em cruz: duas caixas, para a peca nao parecer um cubo."""
    c = max(.5, r * .6)
    return [caixa(cx - r, y0, cz - c, cx + r, y1, cz + c, mat), caixa(cx - c, y0 + .01, cz - r, cx + c, y1 - .01, cz + r, mat)]


# ---------------------------------------------------------------- o bloco
def girada(e, ang, origem=(8, 8, 8)):
    if ang:
        e["rotation"] = {"angle": ang, "axis": "y", "origin": list(origem)}
    return e


def corpo():
    e = [caixa(0, 0, 0, 16, 2, 16, "claro"),                                           # base
         caixa(1, 2, 1, 15, 8, 15, "escuro", {"east": "escuro_placa", "west": "escuro_placa"}),
         caixa(0, 8, 0, 16, 10, 16, "claro", {"up": "escuro_trilha"})]                 # tampa
    for x in (0, 13):
        for z in (0, 13):
            e.append(caixa(x, 2, z, x + 3, 8, z + 3, "claro_rebite"))                 # cantoneiras
    for z0, z1 in ((0, 1), (15, 16)):                                                  # rasgo de luz na frente e atras
        e += [caixa(3, 6, z0, 13, 7, z1, "claro"), caixa(3, 3, z0, 13, 4, z1, "claro")]
    e += [caixa(0, 10, 0, 16, 10.5, 1.5, "claro"), caixa(0, 10, 14.5, 16, 10.5, 16, "claro"),
          caixa(0, 10, 1.5, 1.5, 10.5, 14.5, "claro"), caixa(14.5, 10, 1.5, 16, 10.5, 14.5, "claro"),
          caixa(4, 10, 4, 12, 10.7, 5, "latao"), caixa(4, 10, 11, 12, 10.7, 12, "latao"),
          caixa(4, 10, 5, 5, 10.7, 11, "latao"), caixa(11, 10, 5, 12, 10.7, 11, "latao"),
          caixa(5, 10, 5, 11, 10.15, 11, "furo")]
    # os dois trilhos: o carro do motor desliza por eles
    for x0, x1 in ((0, 2.8), (13.2, 16)):
        e += [caixa(x0, 10.5, 5.5, x1, 12.5, 10.5, "claro_rebite"),
              caixa(x0 + .2, 12.5, 6, x1 - .2, 26, 10, "claro", {"north": "claro_rasgo", "south": "claro_rasgo"}),
              caixa(x0, 26, 5.5, x1, 28, 10.5, "claro_rebite")]
    return e


ANEL = (22.2, 23.4, 3.4)                                                             # anel do motor: y0, y1, raio


def motor():
    """O carro que sobe e desce: a travessa presa nos trilhos e o motor inteiro."""
    e = [caixa(2.7, 22.2, 6.5, 13.3, 24.2, 9.5, "claro")]                              # travessa
    for x0 in (2.3, 12.5):
        e.append(caixa(x0, 21.8, 6.2, x0 + 1.2, 24.6, 9.8, "latao"))                   # sapatas que correm no trilho
    e += redondo(20.2, 22.2, 4.0, "escuro")
    e += redondo(22.2, 23.4, 3.1, "escuro")
    e += redondo(23.4, 26.4, 3.9, "claro")                                             # capa clara: o motor vira uma peca so
    e += redondo(26.4, 27.4, 2.4, "escuro")
    e.append(caixa(7, 27.4, 7, 9, 28.2, 9, "latao"))
    return e


def anel(cor, folga=0.0):
    y0, y1, r = ANEL
    e = redondo(y0, y1, r + folga, "luz_" + cor)
    for caixa_ in e:
        for f in caixa_["faces"].values():
            f["tintindex"] = 0                                                        # o renderer faz o anel pulsar
    return e


def broca():
    """A parte que gira: gola de latao e o cone em degraus torcidos, como laminas em espiral."""
    e = redondo(18.6, 20.2, 4.4, "latao")
    degraus = ((17.1, 18.6, 4.3, 0), (15.6, 17.1, 3.6, 22.5), (14.1, 15.6, 2.9, 45), (12.7, 14.1, 2.2, -22.5), (11.4, 12.7, 1.5, 0))
    for y0, y1, r, ang in degraus:
        e.append(girada(caixa(8 - r, y0, 8 - r, 8 + r, y1, 8 + r, "broca"), ang))
    e.append(girada(caixa(7.3, 10.4, 7.3, 8.7, 11.4, 8.7, "broca"), 22.5))
    return e


# as luzes paradas: (x0, y0, z0, x1, y1, z1); apagadas no bloco, acesas pelo QuarryRenderer. Todas assentadas em rasgos.
LUZES = [(4, 4.5, .6, 12, 5.5, 1.05), (4, 4.5, 14.95, 12, 5.5, 15.4),           # frente e costas
         (1, 13.5, 5.93, 2, 21, 6.05), (14, 13.5, 5.93, 15, 21, 6.05),            # trilhos, na frente
         (1, 13.5, 9.95, 2, 21, 10.07), (14, 13.5, 9.95, 15, 21, 10.07)]          # trilhos, atras


def luzes(cor, folga=0.0):
    return [caixa(x0 - folga, y0 - folga, z0 - folga, x1 + folga, y1 + folga, z1 + folga, "luz_" + cor)
            for x0, y0, z0, x1, y1, z1 in LUZES]


# ---------------------------------------------------------------- o portico (pecas que o QuarryRenderer repete)
def portico():
    viga = [caixa(0, 0, 6.5, 16, 1.5, 9.5, "claro"), caixa(0, 1.5, 7, 16, 4.5, 9, "escuro"),
            caixa(0, 4.5, 6.5, 16, 6, 9.5, "claro"), caixa(6.5, .02, 6.2, 9.5, 5.98, 9.8, "claro_rebite"),
            caixa(1.5, 2.5, 6.95, 5, 3.5, 9.05, "latao"), caixa(11, 2.5, 6.95, 14.5, 3.5, 9.05, "latao")]
    poste = [caixa(6, 0, 6, 10, 16, 10, "claro"), caixa(5.5, 0, 5.5, 10.5, 2, 10.5, "escuro"),
             caixa(5.6, 7, 5.6, 10.4, 9, 10.4, "latao")]
    eixo = [caixa(6, 0, 6, 10, 16, 10, "cromo"), caixa(5.4, 3, 5.4, 10.6, 5, 10.6, "latao"),
            caixa(5.4, 11, 5.4, 10.6, 13, 10.6, "latao")]
    carro = [caixa(3, 0, 3, 13, 5, 13, "claro_rebite"), caixa(4.5, 5, 4.5, 11.5, 7, 11.5, "escuro")]
    for x0 in (1.8, 13):
        carro.append(caixa(x0, 0, 5, x0 + 1.2, 3, 11, "latao"))
    # a cabeca que cava: grande e clara, para ler de longe
    cabeca = redondo(9, 12, 4.5, "claro") + redondo(7, 9, 6.0, "latao")
    for y0, y1, r, ang in ((5, 7, 5.4, 0), (3.2, 5, 4.2, 22.5), (1.6, 3.2, 2.9, 45), (0, 1.6, 1.5, -22.5)):
        cabeca.append(girada(caixa(8 - r, y0, 8 - r, 8 + r, y1, 8 + r, "broca"), ang))
    return {"viga": viga, "poste": poste, "eixo": eixo, "carro": carro, "cabeca": cabeca}


def modelo(elementos, extra=None):
    tex = {"t": "modtek:block/quarry_tek", "particle": "modtek:block/quarry_tek"}
    m = {"credit": "ModTek - tools/fabrica/pedreira_tek.py", "render_type": "minecraft:cutout", "textures": tex, "elements": elementos}
    m.update(extra or {})
    return m


def grava(caminho, dado):
    with open(os.path.join(ASSETS, caminho), "w") as f:
        json.dump(dado, f, separators=(",", ":"))


def main():
    with open(os.path.join(ASSETS, "models", "item", "quarry.json")) as f:
        display = json.load(f)["display"]
    grava("models/block/quarry.json", modelo(corpo() + luzes("apagada")))
    grava("models/block/quarry_motor.json", modelo(motor() + anel("apagada")))
    grava("models/block/quarry_broca.json", modelo(broca()))
    for nome, cor in (("on", "ambar"), ("erro", "erro")):
        grava(f"models/block/quarry_luz_{nome}.json", modelo(luzes(cor, .03)))
        grava(f"models/block/quarry_anel_{nome}.json", modelo(anel(cor, .04)))
    for nome, pecas in portico().items():
        grava(f"models/block/quarry_{nome}.json", modelo(pecas))
    grava("models/item/quarry.json", modelo(corpo() + motor() + broca() + luzes("ambar", .03) + anel("ambar", .04),
                                            {"display": display, "gui_light": "side"}))
    ATLAS.im.save(os.path.join(ASSETS, "textures", "block", "quarry_tek.png"))


if __name__ == "__main__":
    main()
