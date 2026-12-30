"""Desenho da ideia: linha de montagem com bracos roboticos (so conceito, ainda nao esta no jogo). Uso: python linha_bracos.py"""
import math
import random

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

import previa
from modelos import box

W, H, ESC, MEIO = 2400, 1600, 198, (4.15, 1.15, -.3)
rnd = random.Random(7)


# ------------------------------------------------------------------ texturas so do desenho (32x32)
def tex(nome, base, borda=True, linhas=(), rebites=False, ruido=7, listras=None, chevron=None, brilho=False, xadrez=False):
    a = np.zeros((32, 32, 4), np.uint8)
    for y in range(32):
        for x in range(32):
            c = np.array(base, float) + rnd.randint(-ruido, ruido)
            c *= 1.1 - .2 * y / 31                                   # luz de cima
            if listras and ((x + y) // 8) % 2:
                c = np.array(listras, float)
            if chevron and ((x + abs(y - 16)) % 12) < 3:
                c = np.array(chevron, float)
            if xadrez and ((x % 8 < 4) ^ (y % 8 < 4)):
                c *= .93
            if borda:
                if x == 0 or y == 0:
                    c = c * 1.35 + 14
                elif x == 31 or y == 31:
                    c *= .55
                elif x == 1 or y == 1:
                    c = c * 1.15 + 5
            if y in linhas:
                c *= .6
            if y - 1 in linhas:
                c = c * 1.25 + 8
            if brilho:
                d = math.hypot(x - 15.5, y - 15.5) / 22
                c = np.array(base, float) + (255 - np.array(base, float)) * max(0, .75 - d)
            a[y, x, :3] = np.clip(c, 0, 255)
            a[y, x, 3] = 255
    if rebites:
        for x, y in ((4, 4), (26, 4), (4, 26), (26, 26)):
            a[y:y + 3, x:x + 3, :3] = (60, 50, 45)
            a[y:y + 2, x:x + 2, :3] = (235, 230, 215)
    previa.TEX["d:" + nome] = a


tex("laranja", (240, 138, 28), linhas=(21,), rebites=True)
tex("laranja2", (214, 108, 20), linhas=(9,))
tex("preto", (40, 44, 56), linhas=(15,))
tex("cabo", (24, 24, 30), borda=False)
tex("prata", (188, 198, 214), linhas=(16,), ruido=4)
tex("cromo", (230, 238, 248), borda=False, ruido=2)
tex("aco", (112, 124, 148), rebites=True)
tex("cobre", (214, 112, 58), linhas=(5, 11, 17, 23, 29))
tex("faixa", (246, 196, 40), listras=(34, 34, 40))
tex("amarelo", (246, 196, 40))
tex("borracha", (34, 36, 46), chevron=(66, 72, 90), borda=False)
tex("ciano", (30, 214, 240), brilho=True, borda=False)
tex("quente", (255, 150, 30), brilho=True, borda=False)
tex("verde", (50, 220, 120), brilho=True, borda=False)
tex("chao", (48, 53, 68), ruido=3)
tex("caixa", (178, 128, 72), linhas=(10, 21), rebites=True)
TEX = {k[2:]: "d:" + k[2:] for k in previa.TEX if k.startswith("d:")}


class _Ref(str):
    pass


_orig = previa.tex
previa.tex = lambda ref: previa.TEX[ref] if ref.startswith("d:") else _orig(ref)


def m(els):
    return {"textures": TEX, "elements": els}


def cil_x(x0, x1, y, z, r, t):
    """Cilindro de 8 lados deitado em x (juntas)."""
    k = r * .83
    return [box(x0, y - k, z - k, x1, y + k, z + k, t), box(x0 + .02, y - k, z - k, x1 - .02, y + k, z + k, t, rot=("x", 45, (8, y, z)))]


def cil_y(x, z, y0, y1, r, t):
    k = r * .83
    return [box(x - k, y0, z - k, x + k, y1, z + k, t), box(x - k, y0 + .02, z - k, x + k, y1 - .02, z + k, t, rot=("y", 45, (x, y0, z)))]


def viga(p0, p1, x0, x1, esp, t):
    dy, dz = p1[0] - p0[0], p1[1] - p0[1]
    return box(x0, p0[0], p0[1] - esp / 2, x1, p0[0] + math.hypot(dy, dz), p0[1] + esp / 2, t, rot=("x", math.degrees(math.atan2(dz, dy)), (8, p0[0], p0[1])))


def meio(a, b, f):
    return (a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f)


def braco(mao, cot, pun):
    """cot e pun = (altura, avanco). Devolve o modelo e a ponta da ferramenta."""
    omb = (13, 7)
    e = [box(-1, 0, -1, 17, 1.5, 17, "faixa"), box(0, 1.5, 0, 16, 3, 16, "aco")]
    e += cil_y(8, 8, 3, 6, 7, "preto") + cil_y(8, 8, 6, 7, 6.6, "ciano") + cil_y(8, 8, 7, 10, 6.2, "laranja")
    e += [box(2.5, 10, 3, 5, 16, 11, "laranja2"), box(11, 10, 3, 13.5, 16, 11, "laranja2")]
    e += cil_x(1.5, 14.5, omb[0], omb[1], 3.6, "preto") + cil_x(.8, 15.2, omb[0], omb[1], 1.7, "prata")
    # braco: duas laterais laranja com miolo escuro
    e += [viga(omb, cot, 4, 6.4, 5.4, "laranja"), viga(omb, cot, 9.6, 12, 5.4, "laranja"), viga(omb, cot, 6.4, 9.6, 2.6, "preto")]
    # pistao atras
    p0, p1 = (8, 0), meio(omb, cot, .55)
    e += [viga(p0, meio(p0, p1, .62), 6.6, 9.4, 2.8, "preto"), viga(meio(p0, p1, .55), p1, 7.3, 8.7, 1.4, "cromo")]
    e += cil_x(5.8, 10.2, p1[0], p1[1], 1.5, "prata")
    e += cil_x(2.6, 13.4, cot[0], cot[1], 4.2, "preto") + cil_x(2, 14, cot[0], cot[1], 2.4, "laranja") + cil_x(1.4, 14.6, cot[0], cot[1], 1, "ciano")
    # antebraco afinando
    q = meio(cot, pun, .5)
    e += [viga(cot, q, 5, 11, 5, "laranja"), viga(q, pun, 5.8, 10.2, 3.8, "laranja2"), viga(meio(cot, pun, .46), meio(cot, pun, .54), 4.6, 11.4, 5.6, "preto")]
    # cabo: sobe pelas costas e passa por cima do cotovelo
    pts = [(9, 1), (21, -2.5), (cot[0] + 6, cot[1] - 2), (cot[0] + 6.5, cot[1] + 5), (meio(cot, pun, .65)[0] + 4, meio(cot, pun, .65)[1]), (pun[0] + 2, pun[1] - 2)]
    e += [viga(a, b, 12.3, 13.5, 1.2, "cabo") for a, b in zip(pts, pts[1:])]
    y, z = pun
    e += cil_x(4.6, 11.4, y, z, 2.6, "preto") + cil_x(4, 12, y, z, 1.2, "prata") + cil_y(8, z, y - 4.5, y - 2, 2.6, "aco")
    if mao == "garra":
        e += [box(3.5, y - 6, z - 2, 12.5, y - 4.5, z + 2, "preto")]
        for x, d in ((4, 1), (10.6, -1)):
            e += [box(x, y - 10, z - 1.2, x + 1.4, y - 6, z + 1.2, "prata"), box(x + d * .9, y - 12, z - 1, x + 1.4 + d * .9, y - 10, z + 1, "cromo")]
        ponta = y - 11
    elif mao == "solda":
        e += cil_y(8, z, y - 8, y - 4.5, 2.2, "laranja") + cil_y(8, z, y - 11, y - 8, 1.3, "cobre") + cil_y(8, z, y - 13, y - 11, .6, "cromo")
        e += cil_y(8, z, y - 13.8, y - 13, 1, "quente") + [viga((y - 3, z - 3), (y - 11, z - 2.5), 5.2, 6, .8, "cabo")]
        ponta = y - 13.6
    elif mao == "prensa":
        e += cil_y(8, z, y - 8, y - 4.5, 3, "preto") + cil_y(8, z, y - 10, y - 8, 1.5, "cromo")
        e += [box(2.5, y - 12.5, z - 5.5, 13.5, y - 10, z + 5.5, "aco"), box(2.3, y - 11.6, z - 5.7, 13.7, y - 10.8, z + 5.7, "faixa")]
        ponta = y - 12.5
    else:
        e += cil_y(8, z, y - 9, y - 4.5, 2.8, "verde") + cil_y(8, z, y - 10, y - 9, 3.1, "prata") + cil_y(8, z, y - 12.5, y - 10, 1.2, "cromo")
        ponta = y - 12.5
    return m(e), (8, ponta, z)


def esteira():
    e = [box(0, 7, 2, 16, 9, 14, "borracha"), box(0, 6, .5, 16, 10, 2, "aco"), box(0, 6, 14, 16, 10, 15.5, "aco"),
         box(0, 10, .8, 16, 10.8, 1.7, "amarelo"), box(0, 10, 14.3, 16, 10.8, 15.2, "amarelo"), box(5, 7.4, 15.5, 11, 8.6, 15.8, "ciano"),
         box(1.5, 0, 2, 4, 6, 4.5, "preto"), box(1.5, 0, 11.5, 4, 6, 14, "preto"), box(0, 2.5, 3, 16, 4, 4, "preto"), box(0, 0, 11, 5.5, 1, 15, "prata")]
    return m(e)


def estator():
    e = cil_y(8, 8, 9, 11.5, 5.6, "prata") + cil_y(8, 8, 11.5, 11.8, 2.4, "preto")
    return e


def bobinado():
    e = estator()
    for x, z in ((8, 3.8), (8, 12.2), (3.8, 8), (12.2, 8)):
        e += cil_y(x, z, 11.5, 14, 1.8, "cobre")
    return e


def eixado():
    return bobinado() + cil_y(8, 8, 11.8, 18, 1.2, "cromo")


def motor():
    e = cil_x(3, 12, 14, 8, 5, "aco") + [box(x, 8.4, 2.6, x + .9, 19.6, 13.4, "preto") for x in (4.5, 6.8, 9.1)]
    e += cil_x(12, 13.2, 14, 8, 4, "laranja") + cil_x(13.2, 16, 14, 8, 1, "cromo") + cil_x(2, 3, 14, 8, 3.4, "preto")
    return e + [box(4, 9, 4, 11, 10, 12, "preto"), box(6.5, 18.6, 6.5, 9, 20, 9, "ciano")]


def portico():
    e = [box(0, 0, 0, 4, 52, 4, "preto"), box(-1, 0, -1, 5, 2, 5, "faixa"), box(1, 2, 4, 3, 50, 4.6, "ciano")]
    return m(e)


def trave():
    e = [box(0, 48, 0, 16, 52, 4, "aco"), box(0, 46.6, 1, 16, 48, 2.2, "cabo"), box(0, 44, 5, 16, 46, 7, "cobre"), box(7, 43.5, 4.6, 9, 46.5, 7.4, "preto")]
    return m(e)


def lampada():
    return m([box(7.6, 40, 1.6, 8.4, 48, 2.4, "cabo"), box(4, 38, -1, 12, 40, 5, "preto"), box(5, 37.4, 0, 11, 38, 4, "ciano")])


def console():
    e = [box(1, 0, 3, 15, 11, 13, "preto"), box(0, 11, 2, 16, 13, 15, "aco"), box(2, 13, 11, 14, 13.6, 14, "preto"),
         box(1, 13, 3, 15, 27, 5.5, "preto"), box(2.3, 14.5, 5.5, 13.7, 25.5, 6, "verde"), box(6, 27, 3.5, 10, 28.5, 5, "quente")]
    e += [box(3 + i * 2.6, 13.6, 12, 4.4 + i * 2.6, 14.4, 13.2, t) for i, t in enumerate(("ciano", "quente", "verde", "ciano"))]
    return m(e)


def caixas():
    e = [box(0, 0, 0, 16, 2, 16, "preto")]
    e += [box(x, 2, z, x + 7.4, 9.4, z + 7.4, "caixa") for x, z in ((.4, .4), (8.2, .4), (.4, 8.2), (8.2, 8.2))]
    e += [box(4, 9.4, 3, 11.4, 16.8, 10.4, "caixa")]
    return m(e)


def funil():
    e = [box(x, 0, z, x + 1.5, 18, z + 1.5, "preto") for x in (2, 12.5) for z in (2, 12.5)]
    e += [box(4, 12, 4, 12, 15, 12, "preto"), box(2.5, 15, 2.5, 13.5, 19, 13.5, "aco"), box(1, 19, 1, 15, 24, 15, "laranja"),
          box(0, 24, 0, 16, 26, 16, "faixa"), box(5, 17, 13.5, 11, 18, 14, "ciano")]
    return m(e)


def proj(p):
    x, y, z = (p[i] - MEIO[i] for i in range(3))
    return (W / 2 + (x - z) * math.cos(math.radians(30)) * ESC, H / 2 + ((x + z) * .5 - y) * ESC)


def main():
    fundo = previa.cena([(m([box(0, -3, 0, 16, 0, 16, "chao")]), (x, 0, z), 0) for x in range(-6, 15) for z in range(-8, 8)],
                        W, H, ESC, MEIO, (20, 22, 32, 255))
    cenario, pontas = [], {}
    for x in (-1.4, 2.0, 5.4, 8.8):
        cenario.append((portico(), (x, 0, -2.2), 0))
    cenario += [(trave(), (x / 1.0 - 1.4, 0, -2.2), 0) for x in range(0, 11)]
    cenario += [(lampada(), (x, 0, -2.1), 0) for x in (.3, 3.7, 7.1)]
    cenario += [(esteira(), (x, 0, 0), 0) for x in range(0, 9)]
    bracos = (("garra", 0.4, (36, 1), (30, 23)), ("solda", 2.6, (38, 8), (29.5, 24)), ("prensa", 4.8, (35, -1), (31, 24)), ("chave", 7.0, (37, 6), (34, 22)))
    for mao, x, cot, pun in bracos:
        modelo, ponta = braco(mao, cot, pun)
        cenario.append((modelo, (x, 0, -1.25), 0))
        pontas[mao] = (x + ponta[0] / 16, ponta[1] / 16, -1.25 + ponta[2] / 16)
    for x, peca in ((.4, estator()), (1.5, estator()), (2.6, bobinado()), (3.7, bobinado()), (4.8, eixado()), (5.9, eixado()), (7.0, motor()), (8.1, motor())):
        cenario.append((m(peca), (x, .02, 0), 0))
    cenario += [(funil(), (-1.05, 0, 0), 0), (caixas(), (9.15, 0, .0), 0), (console(), (1.4, 0, 1.55), 0), (caixas(), (9.2, 0, -1.3), 0)]

    obj = previa.cena(cenario, W, H, ESC, MEIO, (0, 0, 0, 0))

    # sombra no chao
    sombra = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(sombra)
    def mancha(x0, z0, x1, z1, forca):
        d.polygon([proj(p) for p in ((x0, 0, z0), (x1, 0, z0), (x1, 0, z1), (x0, 0, z1))], fill=forca)
    mancha(-1.1, .1, 9.3, 1.15, 170)
    for _, x, _, _ in bracos:
        mancha(x - .15, -1.35, x + 1.25, -.1, 170)
    for x, z in ((1.4, 1.55), (9.15, 0), (9.2, -1.3)):
        mancha(x, z, x + 1.2, z + 1.2, 150)
    fundo.paste(Image.new("RGBA", (W, H), (4, 5, 10, 255)), (0, 0), sombra.filter(ImageFilter.GaussianBlur(22)))
    # poca de luz no chao
    luz = Image.new("RGB", (W, H))
    dl = ImageDraw.Draw(luz)
    for x in (1.0, 4.5, 8.0):
        cx, cy = proj((x, 0, .5))
        dl.ellipse([cx - 280, cy - 150, cx + 280, cy + 150], fill=(16, 40, 56))
    fundo = ImageChops.screen(fundo.convert("RGB"), luz.filter(ImageFilter.GaussianBlur(90))).convert("RGBA")
    fundo.alpha_composite(obj)
    im = fundo.convert("RGB")

    # brilho do que e luz
    a = np.array(obj).astype(int)
    r, g, b, al = a[..., 0], a[..., 1], a[..., 2], a[..., 3]
    aceso = (al > 0) & (((b > 150) & (g > 140) & (r < 190) & (b - r > 60)) | ((g > 150) & (g - r > 80) & (g - b > 30)) | ((r > 235) & (g > 130) & (b < 110) & (g - b > 90) & (g < 235)))
    brilho = Image.fromarray(np.where(aceso[..., None], a[..., :3], 0).astype(np.uint8))
    for raio in (10, 34):
        im = ImageChops.screen(im, brilho.filter(ImageFilter.GaussianBlur(raio)))

    # faiscas da solda e da chave
    fx = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(fx)
    for mao, n, alcance in (("solda", 90, 170), ("chave", 26, 80)):
        px, py = proj(pontas[mao])
        for _ in range(n):
            ang, v = rnd.uniform(-math.pi, math.pi), rnd.uniform(.2, 1) ** 1.5 * alcance
            ex, ey = px + math.cos(ang) * v, py + math.sin(ang) * v * .6 + (v / alcance) ** 2 * 50
            d.line([px + (ex - px) * .65, py + (ey - py) * .65, ex, ey], fill=(255, rnd.randint(150, 235), 60), width=4)
        d.ellipse([px - 16, py - 16, px + 16, py + 16], fill=(255, 250, 220))
    im = ImageChops.screen(im, fx.filter(ImageFilter.GaussianBlur(16)))
    im = ImageChops.screen(im, ImageChops.screen(fx, fx.filter(ImageFilter.GaussianBlur(3))))

    # escurece os cantos
    yy, xx = np.mgrid[0:H, 0:W]
    v = 1 - .5 * np.clip(np.hypot((xx - W / 2) / (W * .62), (yy - H / 2) / (H * .66)) - .45, 0, 1)
    im = Image.fromarray((np.array(im) * v[..., None]).astype(np.uint8)).resize((1600, 1067), Image.LANCZOS)
    f = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
    ImageDraw.Draw(im).text((24, 1030), "Conceito: ainda não está no jogo", font=ImageFont.truetype(f, 22), fill=(150, 165, 190))
    im.save("../../docs/linha_bracos.png")


if __name__ == "__main__":
    main()
