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
    if mat == "broca":                                                          # metal usinado: rosca e um brilho em pe
        brilho = max(0, w // 3)
        for y in range(h):
            for x in range(w):
                t = (5, 4, 1)[(y + x // 3) % 3]
                if x == brilho:
                    t = min(6, t + 2)
                elif x == w - 1 or x == 0:
                    t = max(1, t - 2)
                d.point((x, y), fill=R["cromo"][t])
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
    if extra == "fenda" and w >= 6 and h >= 5:                                  # duas fendas de ventilacao
        for y in (1, 3):
            d.line([1, y, w - 2, y], fill=rampa[0]); d.line([1, y + 1, w - 2, y + 1], fill=rampa[4])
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
def corpo():
    e = [caixa(0, 0, 0, 16, 2, 16, "claro"),                                           # base
         caixa(1, 2, 1, 15, 8, 15, "escuro", {"east": "escuro_fenda", "west": "escuro_fenda"}),
         caixa(0, 8, 0, 16, 10, 16, "claro", {"up": "escuro"})]                        # tampa
    for x in (0, 13):
        for z in (0, 13):
            e.append(caixa(x, 2, z, x + 3, 8, z + 3, "claro_rebite"))                 # cantoneiras
    # rasgo de luz na frente e atras: dois labios saltados com a luz no fundo
    for z0, z1 in ((0, 1), (15, 16)):
        e += [caixa(3, 6, z0, 13, 7, z1, "claro"), caixa(3, 3, z0, 13, 4, z1, "claro")]
    # moldura clara do tampo e a gola de latao do poco
    e += [caixa(0, 10, 0, 16, 10.5, 1.5, "claro"), caixa(0, 10, 14.5, 16, 10.5, 16, "claro"),
          caixa(0, 10, 1.5, 1.5, 10.5, 14.5, "claro"), caixa(14.5, 10, 1.5, 16, 10.5, 14.5, "claro"),
          caixa(4, 10, 4, 12, 10.7, 5, "latao"), caixa(4, 10, 11, 12, 10.7, 12, "latao"),
          caixa(4, 10, 5, 5, 10.7, 11, "latao"), caixa(11, 10, 5, 12, 10.7, 11, "latao"),
          caixa(5, 10, 5, 11, 10.15, 11, "furo")]
    # dois bracos grossos, um de cada lado: a broca fica livre na frente
    for x0, x1 in ((0, 3), (13, 16)):
        e += [caixa(x0, 10.5, 5.5, x1, 12.5, 10.5, "claro_rebite"),                   # sapata
              caixa(x0 + .2, 12.5, 6, x1 - .2, 21, 10, "claro", {"north": "claro_rasgo", "south": "claro_rasgo"}),
              caixa(x0, 21, 5.5, x1, 25, 10.5, "claro_rebite")]                       # ombro
    e += [caixa(3, 22.5, 6.5, 4.5, 24, 9.5, "escuro"), caixa(11.5, 22.5, 6.5, 13, 24, 9.5, "escuro")]
    # motor: duas carcacas escuras com o anel de luz encaixado no meio
    e += redondo(20.2, 22, 4.0, "escuro")
    e += redondo(23.2, 25, 4.0, "escuro")
    e += redondo(25, 26.4, 2.6, "claro")
    e += redondo(22, 23.2, 3.3, "escuro")
    return e


def broca():
    """A parte que gira (pivo x 8, z 8): gola de latao e o cone grande apontado para baixo."""
    e = redondo(18.6, 20.2, 4.4, "latao")
    for y0, y1, r in ((16.8, 18.6, 4.8), (15.2, 16.8, 3.8), (13.6, 15.2, 2.9), (12.1, 13.6, 2.0), (10.9, 12.1, 1.2)):
        e += redondo(y0, y1, r, "broca")
    e.append(caixa(7.5, 10.2, 7.5, 8.5, 10.9, 8.5, "broca"))
    return e


# as luzes: (x0, y0, z0, x1, y1, z1); apagadas no bloco, acesas pelo QuarryRenderer. Todas assentadas em rasgos.
LUZES = [(4, 4.5, .6, 12, 5.5, 1.05), (4, 4.5, 14.95, 12, 5.5, 15.4),          # frente e costas
         (1, 13.5, 5.93, 2, 20, 6.05), (14, 13.5, 5.93, 15, 20, 6.05),           # bracos, na frente
         (1, 13.5, 9.95, 2, 20, 10.07), (14, 13.5, 9.95, 15, 20, 10.07)]         # bracos, atras
ANEL = (22.1, 23.1, 3.45)                                                        # anel do motor: y0, y1, raio


def luzes(cor, folga=0.0):
    e = [caixa(x0 - folga, y0 - folga, z0 - folga, x1 + folga, y1 + folga, z1 + folga, "luz_" + cor)
         for x0, y0, z0, x1, y1, z1 in LUZES]
    y0, y1, r = ANEL
    return e + redondo(y0, y1, r + folga, "luz_" + cor)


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
    grava("models/block/quarry_broca.json", modelo(broca()))
    grava("models/block/quarry_luz_on.json", modelo(luzes("ambar", .03)))
    grava("models/block/quarry_luz_erro.json", modelo(luzes("erro", .03)))
    grava("models/item/quarry.json", modelo(corpo() + broca() + luzes("ambar", .03), {"display": display, "gui_light": "side"}))
    ATLAS.im.save(os.path.join(ASSETS, "textures", "block", "quarry_tek.png"))


if __name__ == "__main__":
    main()
