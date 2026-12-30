"""A pedreira no estilo tek (docs/ESTUDO_ESTILO.md): 1 pixel do modelo = 1 pixel da textura, com a luz pintada face a face.

    python3 tools/fabrica/pedreira_tek.py
"""
import json
import math
import os

from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek")
H = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))
# rampas com mudanca de tom: sombra arroxeada, luz esverdeada no aco; sombra alaranjada, luz clara no latao
R = {
    "aco":   [H(c) for c in ("15131f", "24232f", "34354a", "474b60", "5f6579", "8b95a8", "c3d0d6")],
    "chapa": [H(c) for c in ("110f1a", "1c1b27", "292a3b", "373a4e", "484d62", "656c80", "8f99aa")],
    "latao": [H(c) for c in ("4a2408", "7a4a10", "a9741a", "d9a526", "ffcc38", "ffe56e", "fff6b8")],
    "cromo": [H(c) for c in ("2b2c3d", "474b60", "6b7286", "929cae", "b9c5d0", "dfe9ea", "ffffff")],
}
VIDRO = [H(c) for c in ("05080f", "0a1220", "12253a", "24486a", "6fa8c8")]
LUZ = {"apagada": [H(c) for c in ("120f16", "231c22", "3a2c28")], "ambar": [H(c) for c in ("c85a10", "ff9f1c", "ffe9a8")],
       "erro": [H(c) for c in ("8a1020", "ff3b3b", "ffb0a0")]}


# ---------------------------------------------------------------- pintura de uma face
def pinta(mat, w, h, face):
    im = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(im)
    if mat.startswith("luz_"):
        c = LUZ[mat[4:]]
        d.rectangle([0, 0, w - 1, h - 1], fill=c[1])
        if min(w, h) >= 1 and max(w, h) >= 3:
            if w >= h:
                d.line([w // 4, h // 2, w - 1 - w // 4, h // 2], fill=c[2])
                d.point((0, h // 2), fill=c[0]); d.point((w - 1, h // 2), fill=c[0])
            else:
                d.line([w // 2, h // 4, w // 2, h - 1 - h // 4], fill=c[2])
        return im
    if mat == "vidro":
        d.rectangle([0, 0, w - 1, h - 1], fill=VIDRO[1])
        d.line([0, 0, w - 1, 0], fill=VIDRO[0]); d.line([0, 0, 0, h - 1], fill=VIDRO[0])
        d.line([0, h - 1, w - 1, h - 1], fill=VIDRO[2])
        for k, c in ((w - 4, VIDRO[3]), (w - 2, VIDRO[2])):                       # reflexo na diagonal
            for y in range(h):
                x = k - y
                if 0 < x < w:
                    d.point((x, y), fill=c)
        if w > 3 and h > 2:
            d.point((w - 3, 1), fill=VIDRO[4])
        return im
    if mat == "furo":
        d.rectangle([0, 0, w - 1, h - 1], fill=VIDRO[0])
        if w > 2 and h > 2:
            d.rectangle([1, 1, w - 2, h - 2], outline=VIDRO[1])
        return im
    if mat in ("broca", "cabo"):
        for y in range(h):
            for x in range(w):
                if mat == "cabo":
                    c = R["chapa"][(4, 3, 1)[y % 3]]
                    if x == 0:
                        c = R["chapa"][(5, 4, 2)[y % 3]]
                else:                                                             # estrias em espiral
                    c = R["cromo"][(5, 4, 2)[(y + x // 3) % 3]]                 # rosca: filetes largos, sem xadrez
                    if x == 0:
                        c = R["cromo"][6]
                    if x == w - 1:
                        c = R["cromo"][1]
                d.point((x, y), fill=c)
        return im
    rampa = R[mat.split("_")[0]]
    topo = face == "up"
    d.rectangle([0, 0, w - 1, h - 1], fill=rampa[3])
    # degrade: a parte de cima pega mais luz (nas laterais)
    if not topo and h >= 4:
        d.rectangle([0, 0, w - 1, h // 3], fill=rampa[4] if mat != "chapa" else rampa[3])
        d.rectangle([0, h - max(1, h // 4), w - 1, h - 1], fill=rampa[2])
    if w == 1 or h == 1:
        d.rectangle([0, 0, w - 1, h - 1], fill=rampa[4])
        d.point((w - 1, h - 1), fill=rampa[2]); d.point((0, 0), fill=rampa[5])
        return im
    if min(w, h) < 4:                                                           # peca fina: so um filete de luz
        d.rectangle([0, 0, w - 1, h - 1], fill=rampa[3])
        d.line([0, 0, w - 1, 0], fill=rampa[5 if w >= 8 else 4])
        d.line([0, h - 1, w - 1, h - 1], fill=rampa[2])
        return im
    # chanfro: luz em cima e a esquerda, sombra embaixo e a direita
    d.line([0, 0, w - 1, 0], fill=rampa[5]); d.line([0, 0, 0, h - 1], fill=rampa[4])
    d.line([0, h - 1, w - 1, h - 1], fill=rampa[1]); d.line([w - 1, 0, w - 1, h - 1], fill=rampa[2])
    d.point((0, 0), fill=rampa[6]); d.point((w - 1, h - 1), fill=rampa[0])
    d.point((w - 1, 0), fill=rampa[3]); d.point((0, h - 1), fill=rampa[2])
    if w >= 7:
        d.line([2, 0, 3, 0], fill=rampa[6])
    if mat.endswith("_rebite") and w >= 3 and h >= 3:
        cantos = {(1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)} if w >= 5 and h >= 5 else {(w // 2, h // 2)}
        for x, y in cantos:
            d.point((x, y), fill=rampa[5])
            if x + 1 < w - 1 and y + 1 < h - 1:
                d.point((x + 1, y + 1), fill=rampa[1])
    if mat.endswith("_junta") and w >= 8 and h >= 4:                               # junta de chapa e um furinho
        d.line([2, h - 3, w - 3, h - 3], fill=rampa[1]); d.line([2, h - 2, w - 3, h - 2], fill=rampa[4])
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
    e = [caixa(0, 0, 0, 16, 2, 16, "chapa"),                                          # rodape
         caixa(1, 2, 1, 15, 9, 15, "chapa"),                                          # miolo, recuado 1 px
         caixa(0, 9, 0, 16, 11, 16, "aco_junta")]                                     # tampa saliente: faz sombra
    for x in (0, 13):
        for z in (0, 13):
            e.append(caixa(x, 2, z, x + 3, 9, z + 3, "aco_rebite"))                   # cantoneiras
    # visores (frente e costas): moldura de latao em relevo com o vidro no fundo
    for z0, z1, g0, g1 in ((.2, 1, .7, 1), (15, 15.8, 15, 15.3)):
        e += [caixa(3.5, 8, z0, 12.5, 9, z1, "latao"), caixa(3.5, 3, z0, 12.5, 4, z1, "latao"),
              caixa(3.5, 4, z0, 4.5, 8, z1, "latao"), caixa(11.5, 4, z0, 12.5, 8, z1, "latao"),
              caixa(4.5, 4, g0, 11.5, 8, g1, "vidro")]
    # laterais: aletas de ventilacao em relevo sobre fundo escuro
    for x0, x1, f0, f1 in ((.3, 1, .8, 1), (15, 15.7, 15, 15.2)):
        e.append(caixa(f0, 4.5, 3.5, f1, 8.5, 12.5, "furo"))
        for y in (5, 6.5, 8):
            e.append(caixa(x0, y - .5, 4, x1, y + .5, 12, "aco"))
    # tampo: aro de latao em volta do poco e o fundo escuro
    e += [caixa(4, 11, 4, 12, 11.6, 5, "latao"), caixa(4, 11, 11, 12, 11.6, 12, "latao"),
          caixa(4, 11, 5, 5, 11.6, 11, "latao"), caixa(11, 11, 5, 12, 11.6, 11, "latao"),
          caixa(5, 11, 5, 11, 11.2, 11, "furo")]
    # bandeja do ultimo item cavado, na quina da frente
    e += [caixa(12, 11, 1, 15.5, 11.4, 4.5, "chapa_rebite")]
    # torre: sapata, coluna, colar e mao francesa
    for x in (1, 13):
        e += [caixa(x - .5, 11, 12, x + 2.5, 13, 15.5, "aco_rebite"), caixa(x, 13, 12.5, x + 2, 25, 14.5, "aco"),
              caixa(x - .3, 18, 12.2, x + 2.3, 19, 14.8, "latao")]
    for x0, x1 in ((3, 4.2), (11.8, 13)):
        e += [caixa(x0, 23.6, 12.8, x1, 24.8, 14.2, "aco"), caixa(x0 + (.9 if x0 < 8 else -.9), 22.4, 12.8,
                                                                  x1 + (.9 if x0 < 8 else -.9) - 0, 23.6, 14.2, "aco")]
    # ponte: viga com testeiras mais altas e o braco que segura o motor
    e += [caixa(2.5, 25, 12, 13.5, 27.5, 15, "aco_junta"),
          caixa(0, 24.6, 11.5, 2.5, 28, 15.5, "aco_rebite"), caixa(13.5, 24.6, 11.5, 16, 28, 15.5, "aco_rebite"),
          caixa(6.5, 25.2, 8, 9.5, 27, 12, "chapa"), caixa(5.5, 25, 6, 10.5, 26.2, 10, "aco_rebite")]
    # motor: tampa, camisa e um flange (poucas pecas grandes, para nao virar chuvisco)
    e += redondo(24.2, 25, 2.4, "chapa")
    e += redondo(21.8, 24.2, 3.4, "aco")
    e += redondo(21, 21.8, 2.4, "chapa")
    # cabos com conector nas duas pontas
    for x0 in (2.2, 12.6):
        dentro = x0 + 1.2 if x0 < 8 else x0 - 1.1
        e += [caixa(x0, 11, 7.4, x0 + 1.2, 23.6, 8.6, "cabo"),
              caixa(x0 - .3, 11, 7.1, x0 + 1.5, 12.4, 8.9, "latao"),
              caixa(x0 - .2, 22.4, 7.2, x0 + 1.4, 23.8, 8.8, "aco"),
              caixa(min(dentro, x0 + 1.4) if x0 < 8 else dentro, 22.6, 7.5,
                    4.4 if x0 < 8 else x0 - .2, 23.6, 8.5, "aco")]
    return e


def broca():
    """A parte que gira (pivo x 8, z 8): bobina, haste e o cone apontado para baixo."""
    e = redondo(19.6, 21, 2.8, "latao") + [caixa(7, 19, 7, 9, 19.6, 9, "cromo")]
    for y0, y1, r in ((17.6, 19, 3.9), (16.1, 17.6, 3.2), (14.6, 16.1, 2.5), (13.2, 14.6, 1.8), (12.1, 13.2, 1.1)):
        e += redondo(y0, y1, r, "broca")
    e.append(caixa(7.5, 11.3, 7.5, 8.5, 12.1, 8.5, "cromo"))
    return e


# as luzes: (x0, y0, z0, x1, y1, z1); apagadas no bloco, acesas pelo QuarryRenderer
LUZES = [(5, 5.5, .55, 11, 6.5, .75), (5, 5.5, 15.25, 11, 6.5, 15.45),        # visores
         (.7, 2.8, 4, 1.05, 3.8, 12), (14.95, 2.8, 4, 15.3, 3.8, 12),          # faixas dos lados
         (4.5, 22.6, 7.2, 4.75, 23.4, 8.8), (11.25, 22.6, 7.2, 11.5, 23.4, 8.8),  # testemunhos do motor
         (4, 25.7, 11.6, 12, 26.6, 12.05)]                                     # ponte


def luzes(cor, folga=0.0):
    return [caixa(x0 - folga, y0 - folga, z0 - folga, x1 + folga, y1 + folga, z1 + folga, "luz_" + cor)
            for x0, y0, z0, x1, y1, z1 in LUZES]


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
