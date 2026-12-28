"""
Conceito da Bancada Neural (so imagem, nada entra no mod): a bancada inteira e a visao do jogador em cada etapa.
Uso: python tools/bancada_neural/conceito.py   ->  previa_bancada.png e previa_etapas.png
"""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from concurrent.futures import ProcessPoolExecutor

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "automacao"))
import pecas3d, obj3d  # noqa
from pecas3d import PM, RAMP, IMGS, band, familia  # noqa

familia("dados")
obj3d.FACE_RETA[0] = True
RAMP.update({
    "K": [(8, 10, 16), (12, 15, 23), (18, 22, 32), (26, 32, 45), (40, 48, 64)],
    "I": [(10, 70, 110), (22, 116, 160), (44, 170, 212), (70, 196, 232), (150, 232, 250)],
    "g": [(28, 90, 20), (50, 140, 30), (96, 206, 52), (150, 236, 96), (214, 255, 170)],
    "r": [(110, 20, 24), (170, 32, 36), (232, 58, 52), (252, 120, 96), (255, 204, 186)],
    "o": [(140, 60, 8), (200, 96, 14), (255, 156, 40), (255, 200, 110), (255, 240, 200)],
    "e": [(120, 24, 10), (176, 40, 14), (232, 74, 22), (246, 104, 34), (255, 160, 80)],
    "v": [(60, 30, 120), (92, 50, 176), (140, 92, 236), (184, 150, 250), (226, 212, 255)],
    "q": [(118, 74, 52), (146, 96, 70), (178, 122, 92), (196, 140, 108), (212, 158, 126)],       # mao
    "j": [(20, 28, 46), (30, 42, 66), (42, 58, 90), (56, 76, 114), (74, 98, 142)],                # manga
    "w": [(48, 54, 74), (68, 76, 102), (92, 102, 134), (120, 132, 166), (164, 176, 206)],        # silicio
    "Q": [(150, 98, 30), (190, 130, 44), (226, 168, 70), (244, 200, 112), (255, 232, 172)]})      # ouro


def img(nome, w, h, fn, base=(18, 22, 32)):
    if nome not in IMGS:
        im = Image.new("RGBA", (w, h), base + (255,)); fn(ImageDraw.Draw(im)); IMGS[nome] = im
    return nome


def circuito(d, aceso=1.0):
    """Tracado do chip Sentinela: um olho dentro de um escudo."""
    pts = [[(16, 3), (27, 7), (27, 17), (16, 28)], [(16, 28), (5, 17), (5, 7), (16, 3)], [(9, 13), (13, 9), (19, 9), (23, 13), (19, 17), (13, 17), (9, 13)],
           [(16, 17), (16, 23)], [(5, 13), (9, 13)], [(23, 13), (27, 13)]]
    tot = sum(len(p) - 1 for p in pts); n = aceso * tot; k = 0
    for p in pts:
        for a, b in zip(p, p[1:]):
            d.line([a, b], fill=(255, 176, 60) if k < n else (58, 66, 92)); k += 1
    for x, y in ((16, 3), (27, 7), (27, 17), (16, 28), (5, 17), (5, 7), (9, 13), (23, 13)):
        d.rectangle((x - 1, y - 1, x + 1, y + 1), fill=(255, 226, 150) if aceso >= 1 else (120, 214, 240))
    d.rectangle((15, 12, 17, 14), fill=(255, 226, 150) if aceso >= 1 else (120, 214, 240))


def chapa(m, x0, x1, y, z0, z1, nome, glow=False):
    m.add([(x0, y, z1), (x0, y, z0), (x1, y, z0), (x1, y, z1)], [(0, 0), (0, 1), (1, 1), (1, 0)], nome, glow)


def quadro(m, x0, x1, y0, y1, z, nome, glow=True):
    m.add([(x0, y1, z), (x0, y0, z), (x1, y0, z), (x1, y1, z)], [(0, 0), (0, 1), (1, 1), (1, 0)], nome, glow)


def lamina(m, x, y, z, r=3.2, nome=None):
    m.turn([(r, y), (r, y + .35), (0, y + .35)], "w", x, z, 8)
    if nome: chapa(m, x - r * .72, x + r * .72, y + .39, z - r * .72, z + r * .72, nome)


def nucleo(m, cx, cy, cz, aberto=True, cerebro=3, nervos=5, frio=False, aceso=False, r=7.0):
    """Esfera de 8 lados em placas; os lados da frente ficam abertos enquanto se trabalha."""
    aneis = [(-r * .92, r * .38), (-r * .55, r * .84), (r * .55, r * .84), (r * .92, r * .38)]
    for i in range(8):
        a0, a1 = math.pi / 8 + i * math.pi / 4 + .05, math.pi / 8 + (i + 1) * math.pi / 4 - .05
        frente = math.sin((a0 + a1) / 2) < -.3
        for k, ((y0, r0), (y1, r1)) in enumerate(zip(aneis, aneis[1:])):
            if frente and aberto and k: continue
            if frente and not aberto and k == 1 and i in (5, 6) and aceso: continue
            for e, mat in ((0, "F" if k == 1 else "M"), (-.5, "K")):
                p = [(cx + (q + e) * math.cos(a), cy + y, cz + (q + e) * math.sin(a)) for a, y, q in ((a0, y1, r1), (a0, y0, r0), (a1, y0, r0), (a1, y1, r1))]
                m.add(p, [(0, 0), (0, 1), (1, 1), (1, 0)], pecas3d.tile(mat, 5, 6, "rivet" if e == 0 else None), False)
    for s in (-1, 1):
        m.turn([(r * .92, cy + s * r * .55 - .4), (r * .92, cy + s * r * .55 + .4), (r * .82, cy + s * r * .55 + .4), (r * .82, cy + s * r * .55 - .4), (r * .92, cy + s * r * .55 - .4)], "Q", cx, cz, 8)
        m.turn([(r * .42, cy + s * r * .9 - .5), (r * .42, cy + s * r * .9 + .5), (0, cy + s * r * .9 + .5)], "Q", cx, cz, 8)
    m.cyl((cx, cy - r * .85, cz), (cx, cy - 2.6, cz), 1.1, "S", 8)
    for i in range(cerebro):                                                       # cerebro: andares de processador
        y = cy - 2.6 + i * 1.9
        m.tbox((cx - 2.4, y, cz - 2.4), (cx + 2.4, y + .5, cz + 2.4), "g" if False else "j")
        m.tbox((cx - 1.6, y + .5, cz - 1.6), (cx + 1.6, y + 1.2, cz + 1.6), "S")
        for dx in (-2, 2): m.tbox((cx + dx - .25, y + .5, cz - 2.2), (cx + dx + .25, y + .8, cz + 2.2), "Q")
        m.tbox((cx - .9, y + 1.2, cz - .9), (cx + .9, y + 1.35, cz + .9), "I", glow=True)
        m.tbox((cx - 1.9, y + .15, cz - 2.5), (cx + 1.9, y + .35, cz - 2.4), "I", glow=True)
    cores = ["r", "I", "o", "v", "g"]
    for i in range(nervos):                                                        # nervos: do cerebro ate a carcaca
        a = math.radians(20 + i * 35); y = cy - 1.8 + (i % 3) * 1.9
        p0, p2 = np.array([cx + 2.4 * math.cos(a), y, cz + 2.4 * math.sin(a) * .8]), np.array([cx + 5.4 * math.cos(a), y + 1 - (i % 2) * 2.4, cz + 5.4 * math.sin(a)])
        p1 = (p0 + p2) / 2 + [0, 1.3, -.6]
        pts = [tuple((1 - t) ** 2 * p0 + 2 * t * (1 - t) * p1 + t * t * p2) for t in np.linspace(0, 1, 6)]
        m.hose(pts, .32, cores[i], 6)
        m.cyl(pts[-1], tuple(np.array(pts[-1]) + [.5 * math.cos(a), 0, .5 * math.sin(a)]), .7, "Q", 8)
    if frio:
        m.turn([(4.6, cy - 4.6), (5.3, cy - 3.4), (5.3, cy - 3.2), (3.2, cy - 3.2)], "I", cx, cz, 12, glow=True)
    if aceso:
        m.turnz([(0, cz - 5.8), (3.5, cz - 5.8), (3.9, cz - 5)], "K", cx, cy, 16)              # orbita, iris, fenda e palpebra
        m.turnz([(1.5, cz - 6.1), (2.6, cz - 6.1)], "e", cx, cy, 16, glow=True)
        m.turnz([(2.85, cz - 6), (3.05, cz - 6)], "e", cx, cy, 16, glow=True)
        m.tbox((cx - .28, cy - 1.15, cz - 6.3), (cx + .28, cy + 1.15, cz - 6.1), "o", glow=True)
        m.tbox((cx - 3.6, cy + 1.5, cz - 6.6), (cx + 3.6, cy + 3.7, cz - 5.6), "F", "rivet")


def braco(ponta, ferramenta, ombro):
    """Braco do jogador: manga, mao e a ferramenta que termina em 'ponta'."""
    m = PM(); p, o = np.array(ponta, float), np.array(ombro, float)
    f = (o - p) / np.linalg.norm(o - p)
    comp = {"laser": 4.2, "caneta": 3.8, "pinca": 5.2, "peca": 2.2, "ferro": 5, "garrafa": 3.6, "alavanca": 1.2}[ferramenta]
    mao = p + f * comp
    # referencial do braco
    u = np.cross(f, [0, 1, 0]); u /= np.linalg.norm(u); v = np.cross(u, f)
    def caixa(a, b, w, h, mat, dw=0, dh=0):
        c0, c1 = p + f * a + u * dw + v * dh, p + f * b + u * dw + v * dh
        q = [c0 - u * w - v * h, c0 + u * w - v * h, c0 + u * w + v * h, c0 - u * w + v * h]; k = [c1 + (x - c0) for x in q]
        for i in range(4):
            j = (i + 1) % 4
            m.add([tuple(k[i]), tuple(q[i]), tuple(q[j]), tuple(k[j])], [(0, 0), (0, 1), (1, 1), (1, 0)], pecas3d.tile(mat, max(1, w * 2), max(1, b - a)), False)
        for s, n in ((q, 0), (k, 0)): m.add([tuple(x) for x in s], [(0, 0), (0, 1), (1, 1), (1, 0)], pecas3d.tile(mat, max(1, w * 2), max(1, h * 2)), False)
    caixa(comp, comp + 2.6, 1.25, 1.25, "q"); caixa(comp + 2.6, comp + 22, 1.35, 1.35, "j"); caixa(comp + 2.5, comp + 3.2, 1.5, 1.5, "Q")
    if ferramenta in ("laser", "caneta", "ferro"):
        cor = {"laser": "r", "caneta": "I", "ferro": "o"}[ferramenta]
        m.cyl(tuple(p), tuple(p + f * 1), .16, cor, 8, glow=True); m.cyl(tuple(p + f * 1), tuple(p + f * 2), .38, "Q", 8); m.cyl(tuple(p + f * 2), tuple(mao + f * .6), .65, "K", 8)
        m.cyl(tuple(p + f * 2.3), tuple(p + f * 2.6), .72, cor, 8, glow=True)
    if ferramenta == "pinca":
        for s in (-1, 1): m.cyl(tuple(p + u * s * .5), tuple(mao + u * s * .25), .2, "S", 6)
    if ferramenta == "peca":
        m.tbox(tuple(p - [2, .25, 2]), tuple(p + [2, .25, 2]), "j"); m.tbox(tuple(p + [-1.3, .25, -1.3]), tuple(p + [1.3, .85, 1.3]), "S"); m.tbox(tuple(p + [-.8, .85, -.8]), tuple(p + [.8, 1, .8]), "I", glow=True)
    if ferramenta == "garrafa":
        m.cyl(tuple(p), tuple(p + f * 1.4), .4, "Q", 8); m.cyl(tuple(p + f * 1.4), tuple(p + f * 5), 1.3, "I", 8, glow=True); m.cyl(tuple(p + f * 1.2), tuple(p + f * 1.7), 1.4, "S", 8)
    return m


def faiscas(m, p, n, cor, seed, esp=2.4):
    r = np.random.default_rng(seed)
    for _ in range(n):
        d = r.normal(size=3); d[1] = abs(d[1]); d /= np.linalg.norm(d); a = np.array(p) + d * r.uniform(.3, esp); s = r.uniform(.05, .13)
        m.tbox(tuple(a - s), tuple(a + s), cor, glow=True)


TANQUE, CENTRO, SOLDA, CORTE = (-15.5, 0), (8, 8), (27, 0), (-3, 0)


def bancada(nivel=(0, 0, 0), monitor=.6, chama=None):
    m = PM()
    for x in (-23, 35):                                                            # dois pes de armario
        m.tbox((x, 0, 1), (x + 4, 12, 15), "F", "rivet").tbox((x - .5, 0, .5), (x + 4.5, 1.6, 15.5), "Q")
    m.tbox((-19, 1, 9), (35, 11, 14.5), "M").tbox((-19, 3, 8.6), (35, 3.6, 9), "I", glow=True)
    for x in (-17, -3, 11, 25):                                                    # gavetas
        m.tbox((x, 4.6, 7.8), (x + 8, 10.6, 9.2), "F", "rivet").tbox((x + 2.6, 7.4, 7.2), (x + 5.4, 8.2, 7.8), "Q")
    m.tbox((-24, 12, -1), (40, 14, 17), "S").tbox((-24.4, 12.4, -1.5), (40.4, 13.4, -1), "Q").tbox((-23, 14, 0), (39, 14.12, 13), "j")
    m.tbox((-24, 14, 14), (40, 31, 16), "F", "rivet").tbox((-24.4, 31, 13.6), (40.4, 32.2, 16.4), "Q")    # parede de tras
    # monitor com o tracado
    m.tbox((-1, 17.6, 13), (17, 29.6, 14), "K"); quadro(m, -.2, 16.2, 18.4, 28.8, 12.95, img(f"mon{monitor}", 48, 32, lambda d: tela(d, monitor)))
    # trilho do laser
    for x in (-22, 37): m.tbox((x, 14, 10.5), (x + 2, 36, 13), "M").tbox((x - .4, 34.6, 10), (x + 2.4, 36.6, 13.5), "Q")
    m.cyl((-21, 35.6, 11.5), (38, 35.6, 11.5), .7, "S", 8); m.cyl((-21, 33.4, 11.5), (38, 33.4, 11.5), .35, "Q", 8)
    # cortador a laser (sobre a lamina)
    lx = -5
    m.tbox((lx - 2.4, 32.4, 8.6), (lx + 2.4, 36.8, 13), "F", "rivet").cyl((lx, 32.4, 6), (lx, 26, 6), 1.2, "S", 8).tbox((lx - 1.6, 31, 4.4), (lx + 1.6, 34, 9), "M")
    m.turn([(1.7, 27.5), (1.7, 26), (.7, 24.4), (0, 24.4)], "Q", lx, 6, 8).cyl((lx, 24.4, 6), (lx, 24, 6), .5, "r", 8, glow=True)
    m.turn([(4.4, 14.1), (4.4, 14.8), (3.8, 15), (0, 15)], "M", lx, 6, 8).turn([(4.6, 14.1), (4.6, 14.4), (4.2, 14.4)], "Q", lx, 6, 8)
    # tanque de acido
    x0, x1, z0, z1 = -21, -11, 2.4, 10.6
    m.tbox((x0, 14, z0), (x1, 15, z1), "Q")
    for a, b in (((x0, 15, z0), (x0 + .7, 21, z0 + .7)), ((x1 - .7, 15, z0), (x1, 21, z0 + .7)), ((x0, 15, z1 - .7), (x0 + .7, 21, z1)), ((x1 - .7, 15, z1 - .7), (x1, 21, z1))): m.tbox(a, b, "Q")
    m.tbox((x0, 20.6, z0), (x1, 21.2, z0 + .5), "Q").tbox((x0, 20.6, z1 - .5), (x1, 21.2, z1), "Q").tbox((x0, 20.6, z0), (x0 + .5, 21.2, z1), "Q").tbox((x1 - .5, 20.6, z0), (x1, 21.2, z1), "Q")
    # prato giratorio do nucleo
    m.turn([(6.6, 14.1), (6.6, 15), (5.8, 15.3), (0, 15.3)], "M", 8, 6, 8).turn([(6.8, 14.1), (6.8, 14.6), (6.4, 14.6)], "Q", 8, 6, 8).turn([(3.4, 15.3), (3.4, 16.4), (2.6, 16.4)], "Q", 8, 6, 8)
    # solda: suporte, rolo de fio e fonte
    m.tbox((20.5, 14, 7), (25.5, 18.4, 12), "F", "rivet").tbox((21.2, 16, 6.8), (23.6, 17.6, 7), "o", glow=True).cyl((24.6, 16.6, 7), (24.6, 16.6, 6.4), .5, "Q", 8)
    m.turnz([(1.9, 2.6), (1.9, 3.1), (.9, 3.1), (.9, 4.9), (1.9, 4.9), (1.9, 5.4)], "S", 22.6, 16.2, 8); m.turnz([(1.5, 3.2), (1.5, 4.8)], "o", 22.6, 16.2, 8)
    # resfriamento
    m.turn([(1.9, 14), (1.9, 15), (1.7, 15)], "Q", 29.4, 10).turn([(1.6, 15), (1.6, 21)], "I", 29.4, 10, 8, glow=True).turn([(1.8, 21), (1.8, 22), (.6, 23), (0, 23)], "S", 29.4, 10, 8)
    m.hose([(29.4, 23, 10), (28, 25, 10.6), (22, 25.4, 12), (18, 22, 12), (15.6, 18, 9), (13.4, 16, 7)], .35, "K", 6)
    # painel de ignicao: tres alavancas
    m.tbox((32, 14, 2), (39, 17, 12), "F", "rivet").tbox((31.6, 14, 1.6), (39.4, 14.8, 12.4), "Q")
    for i, k in enumerate(nivel):
        x = 33.3 + i * 2.2
        m.tbox((x - .4, 17, 3.4), (x + .4, 17.1, 10.6), "K")
        a = np.array([x, 17, 7]); b = a + [0, 4 * math.cos(.7), (4 * math.sin(.7)) * (1 if k else -1)]
        m.cyl(tuple(a), tuple(b), .3, "S", 6).cyl(tuple(b - [.6, 0, 0]), tuple(b + [.6, 0, 0]), .65, "r" if not k else "o", 8, glow=bool(k))
        m.tbox((x - .4, 15.3, 1.9), (x + .4, 16.1, 2), "o" if k else "K", glow=bool(k))
    # medidor
    m.turnz([(0, 12.8), (2.4, 12.8), (2.8, 13.2), (2.8, 14)], "S", 35.5, 24, 12); m.turnz([(0, 12.75), (2.1, 12.75)], "K", 35.5, 24, 12)
    ang = math.radians(150 - 60 * sum(map(bool, nivel)) * .8); m.cyl((35.5, 24, 12.6), (35.5 + 1.8 * math.cos(ang), 24 + 1.8 * math.sin(ang), 12.6), .16, "r", 6, glow=True)
    # ferramentas penduradas
    for x, c in ((20.5, "r"), (22.8, "I"), (25.1, "o")): m.cyl((x, 29, 13.4), (x, 26.4, 13.4), .45, "K", 6).cyl((x, 26.4, 13.4), (x, 25.6, 13.4), .25, c, 6, glow=True)
    # luz de cima
    m.tbox((3, 32.6, 9.6), (13, 33.4, 12.4), "M").tbox((3.4, 32.3, 10), (12.6, 32.6, 12), "K" if all(nivel) else "Z", glow=not all(nivel))
    return m


def tela(d, k):
    for y in range(3, 32, 4): d.line([(0, y), (47, y)], fill=(20, 30, 44))
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); circuito(ImageDraw.Draw(im), k)
    for y in range(32):
        for x in range(32):
            p = im.getpixel((x, y))
            if p[3]: d.point((x, y), fill=p[:3])
    for i, w in enumerate((12, 8, 11, 5, 9)): d.rectangle((34, 4 + i * 5, 34 + w, 5 + i * 5), fill=(80, 206, 236) if i != 3 else (255, 156, 40))


def acido(m, y=19.4):
    IMGS.setdefault("acido", Image.new("RGBA", (4, 4), (96, 206, 52, 150))); IMGS.setdefault("vidro", Image.new("RGBA", (4, 4), (150, 220, 230, 34)))
    v = PM(); x0, x1, z0, z1 = -20.6, -11.4, 2.8, 10.2
    chapa(v, x0, x1, y, z0, z1, "acido", True); quadro(v, x0, x1, 15, y, z0, "acido", False); quadro(v, x0, x1, 15, 20.8, z0 - .1, "vidro", False)
    v.add([(x1, y, z0), (x1, 15, z0), (x1, 15, z1), (x1, y, z1)], [(0, 0), (0, 1), (1, 1), (1, 0)], "acido", False)
    return v


# ------------------------------------------------------------------ desenho
def borrao(a, r):
    for ax in (0, 1):
        q = np.pad(a, [(r + 1, r) if i == ax else (0, 0) for i in (0, 1)], mode="edge").cumsum(ax); n = a.shape[ax]
        a = (np.take(q, range(2 * r + 1, 2 * r + 1 + n), ax) - np.take(q, range(n), ax)) / (2 * r + 1)
    return a


def render(m, transp, eye, alvo, fov, W, H, luzes, amb=.34, fundo=((20, 24, 34), (9, 11, 17)), sala=True):
    S = 2; w, h = W * S, H * S
    eye, alvo = np.array(eye, float), np.array(alvo, float)
    f = alvo - eye; f /= np.linalg.norm(f); rgt = np.array([f[2], 0, -f[0]]); rgt /= np.linalg.norm(rgt)
    if rgt[0] < 0: rgt = -rgt                                                     # mais x = direita
    up = np.cross(f, rgt); up = up if up[1] > 0 else -up
    k = h / 2 / math.tan(math.radians(fov) / 2)
    base = PM()
    if sala:
        piso = img("piso", 32, 32, lambda d: [d.rectangle((x, y, x + 14, y + 14), fill=(38, 42, 56) if (x + y) // 16 % 2 else (32, 36, 49)) for x in (0, 16) for y in (0, 16)])
        par = img("parede", 32, 32, lambda d: [d.rectangle((0 if r % 2 else -8, r * 8, 0, r * 8), fill=(0, 0, 0)) or [d.rectangle((x + (8 if r % 2 else 0), r * 8 + 1, x + (8 if r % 2 else 0) + 14, r * 8 + 7), fill=(44, 46, 62)) for x in (-16, 0, 16)] for r in range(4)], (26, 28, 40))
        for x in range(-88, 104, 16):
            for z in range(-64, 32, 16): chapa(base, x, x + 16, 0, z, z + 16, piso)
            for y in range(0, 80, 16): quadro(base, x, x + 16, y, y + 16, 24, par, False)
    Z = np.full((h, w), 1e9); A = np.zeros((h, w, 3)); N = np.zeros((h, w, 3)); P = np.zeros((h, w, 3)); G = np.zeros((h, w))
    camadas = []
    def tri(p3, uv, tex, glow, n, dest):
        c = (p3 - eye) @ np.stack([rgt, up, f]).T
        if (c[:, 2] < .4).any(): return
        sx, sy = w / 2 + c[:, 0] / c[:, 2] * k, h / 2 - c[:, 1] / c[:, 2] * k
        x0, x1, y0, y1 = max(0, int(sx.min())), min(w, int(sx.max()) + 2), max(0, int(sy.min())), min(h, int(sy.max()) + 2)
        if x0 >= x1 or y0 >= y1: return
        ar = (sx[1] - sx[0]) * (sy[2] - sy[0]) - (sx[2] - sx[0]) * (sy[1] - sy[0])
        if abs(ar) < 1e-6: return
        X, Y = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
        b1 = ((X - sx[0]) * (sy[2] - sy[0]) - (sx[2] - sx[0]) * (Y - sy[0])) / ar; b2 = ((sx[1] - sx[0]) * (Y - sy[0]) - (X - sx[0]) * (sy[1] - sy[0])) / ar; b0 = 1 - b1 - b2
        i = 1 / c[:, 2]; iz = b0 * i[0] + b1 * i[1] + b2 * i[2]
        ok = (b0 >= -1e-4) & (b1 >= -1e-4) & (b2 >= -1e-4) & (iz > 0)
        if not ok.any(): return
        z = 1 / np.where(ok, iz, 1); ok &= z < Z[y0:y1, x0:x1] - 1e-4
        if not ok.any(): return
        B = np.stack([b0 * i[0], b1 * i[1], b2 * i[2]], -1) * z[..., None]
        st = B @ uv; th, tw = tex.shape[:2]
        t = tex[np.clip((st[..., 1] * th).astype(int), 0, th - 1), np.clip((st[..., 0] * tw).astype(int), 0, tw - 1)]
        if dest is None:
            ok &= t[..., 3] > 60; s = (slice(y0, y1), slice(x0, x1))
            Z[s][ok] = z[ok]; A[s][ok] = t[ok][:, :3] / 255; N[s][ok] = n; P[s][ok] = (B @ p3)[ok]; G[s][ok] = float(glow)
        else: dest.append((y0, y1, x0, x1, ok, t, glow, z.mean()))
    cache = {n: np.asarray(im.convert("RGBA")).astype(float) for n, im in IMGS.items()}
    def malha(M, dest):
        for pts, st, im, g in M.faces:
            p = np.array([tuple(q) for q in pts], float); uv = np.array(st, float); n = np.cross(p[1] - p[0], p[2] - p[0]); L = np.linalg.norm(n)
            if L < 1e-9 and len(p) > 3: n = np.cross(p[2] - p[0], p[3] - p[0]); L = np.linalg.norm(n)
            if L < 1e-9: continue
            n /= L; n = n if n @ (eye - p.mean(0)) > 0 else -n
            for a in range(1, len(p) - 1): tri(p[[0, a, a + 1]], uv[[0, a, a + 1]], cache[im], g, n, dest)
    malha(base, None); malha(m, None)
    if transp: malha(transp, camadas)
    luz = np.full((h, w, 3), amb) * [.86, .94, 1.12] * (.72 + .28 * N[..., 1:2])
    for pos, cor, forca, alc in luzes:
        d = np.array(pos) - P; r2 = (d ** 2).sum(-1); r = np.sqrt(r2) + 1e-6
        luz += (np.clip((d * N).sum(-1) / r, 0, 1) * forca / (1 + r2 / alc ** 2))[..., None] * np.array(cor)
    # sombra de contato: escurece onde a vizinhanca esta mais perto da camera
    zb = borrao(np.where(Z > 1e8, 200, Z), 9 * S)
    luz *= np.clip(1 - np.clip(np.where(Z > 1e8, 200, Z) - zb, 0, 3) * .13, .55, 1)[..., None]
    grad = np.linspace(0, 1, h)[:, None, None]; bg = (np.array(fundo[0]) * (1 - grad) + np.array(fundo[1]) * grad) / 255
    C = np.where((Z > 1e8)[..., None], bg, np.where(G[..., None] > 0, A * 1.08, A * luz)); E = A * (G[..., None] > 0)
    for y0, y1, x0, x1, ok, t, g, _ in sorted(camadas, key=lambda q: -q[-1]):
        a = (t[..., 3:] / 255) * ok[..., None]; C[y0:y1, x0:x1] = C[y0:y1, x0:x1] * (1 - a) + t[..., :3] / 255 * a * (1.05 if g else .8)
        if g: E[y0:y1, x0:x1] += t[..., :3] / 255 * a * .5
    e = Image.fromarray((np.clip(E, 0, 1) * 255).astype(np.uint8)); b = sum(np.asarray(e.filter(ImageFilter.GaussianBlur(r * S))) / 255 * q for r, q in ((3, .28), (12, .3), (34, .3)))
    return Image.fromarray((np.clip(C + b, 0, 1) ** .92 * 255).astype(np.uint8)).resize((W, H), Image.LANCZOS)


QUENTE, FRIA = (1, .9, .74), (.7, .86, 1)
TETO = ((8, 44, -16), QUENTE, .95, 60)


def cena(n):
    m, t = PM(), None; luz = [TETO, ((8, 31, 4), FRIA, .6, 16)]; amb = .34; e = 5.4
    lam = lambda k: img(f"lam{k}", 32, 32, lambda d: circuito(d, k), (92, 102, 134))
    if n == 0:
        m = bancada(); lamina(m, -5, 15, 6, nome=lam(.6)); nucleo(m, 8, 23, 6); t = acido(m)
        luz += [((-16, 22, 0), (.4, 1, .3), .5, 8), ((29, 22, 4), (.4, .8, 1), .4, 8)]
        return render(m, t, (-14, 47, -62), (8, 17.5, 6), 38, 1400, 880, luz)
    if n == 1:
        m = bancada(); lamina(m, -5, 15, 6); m.cyl((-5, 24, 6), (-3.6, 15.4, 4.2), .12, "r", 6, glow=True)
        faiscas(m, (-3.6, 15.5, 4.2), 40, "o", 3); m = m.merged(braco((-1.6, 15.8, 4.4), "pinca", (8, 21, -16)))
        for i in range(7): m.tbox((-6.8 + i * .5, 15.36, 3.9 + (i % 2) * .05), (-6.4 + i * .5, 15.42, 4.1), "o", glow=True)
        luz += [((-3.6, 17, 3), (1, .4, .2), 1.4, 5)]; cam = ((-3, 27, -10), (-4.5, 17, 6), 48); t = acido(m)
    if n == 2:
        m = bancada(monitor=.62); lamina(m, -5, 15, 6, 3.9, lam(.62)); m = m.merged(braco((-3.2, 15.6, 4.6), "caneta", (8, 23, -13)))
        faiscas(m, (-3.2, 15.6, 4.6), 9, "I", 5, 1); luz += [((-3, 17, 3), (.5, .85, 1), .8, 5)]; cam = ((-4, 27.5, -4), (-4.4, 15.6, 5.6), 40)
    if n == 3:
        m = bancada(); d = PM(); lamina(d, -16, 17.6, 6, 3, lam(1)); m = m.merged(d.rotated("x", -35, (-16, 18, 6)), braco((-14.6, 20.4, 4.6), "pinca", (-3, 27, -15))); t = acido(m, 19)
        faiscas(m, (-16, 19, 6), 22, "g", 8, 3.6); luz += [((-16, 21, 3), (.4, 1, .3), 1.1, 8)]; cam = ((-15, 29, -13), (-15.6, 18.2, 6), 42)
    if n == 4:
        m = bancada(); nucleo(m, 8, 23, 6, cerebro=2, nervos=0); m = m.merged(braco((8.6, 26.2, 1.6), "peca", (20, 22, -18))); luz += [((8, 25, -2), (.5, .85, 1), .7, 8)]; cam = ((9, 29, -16), (8.2, 22.6, 6), 48)
    if n == 5:
        m = bancada(); nucleo(m, 8, 23, 6, nervos=4); p = (10.6, 22.8, 3); m = m.merged(braco(p, "ferro", (21, 24, -16))); faiscas(m, p, 38, "o", 4, 2.6)
        m.hose([(6, 21, 3.4), (3.4, 20, 1), (2, 17.6, -2), (2.6, 15, -4), (6, 14.6, -5)], .32, "r", 6); luz += [((10.4, 24, 1), (1, .6, .2), 1.5, 5)]; cam = ((8, 27.5, -10.5), (8.4, 22.4, 6), 48)
    if n == 6:
        m = bancada(); nucleo(m, 8, 23, 6, frio=True); p = (9.6, 23.4, -.6); m = m.merged(braco((10, 24.4, -1), "garrafa", (22, 31, -14)))
        m.hose([(10, 24.4, -1), (9.4, 23.4, .4), (9, 21, 1.6), (9, 19.7, 2.2)], .3, "I", 6); m.faces = [f if f[2] != band("I") else (f[0], f[1], band("I", True), True) for f in m.faces]
        faiscas(m, (9, 20, 2.2), 16, "I", 6, 1.8); luz += [((8, 20, 0), (.4, .85, 1), 1.3, 7)]; cam = ((8.6, 29.5, -13), (8.4, 21.6, 6), 48)
    if n == 7:
        m = bancada((1, 1, 0), 1); nucleo(m, 8, 23, 6, aberto=False, frio=True); m = m.merged(braco((37.7, 20.2, 4.4), "alavanca", (44, 25, -13)))
        for i in range(5):
            r = np.random.default_rng(20 + i); a = np.array([14, 23 + r.uniform(-4, 4), 4]); pts = [a]
            for _ in range(5): pts.append(pts[-1] + [r.uniform(.6, 1.6), r.uniform(-1.3, 1.3), r.uniform(-.8, .8)])
            m.hose([tuple(q) for q in pts], .1, "I", 4)
        m.faces = [f if f[2] != band("I") else (f[0], f[1], band("I", True), True) for f in m.faces]
        luz = [((8, 44, -16), (1, .35, .25), .3, 60), ((15, 25, 0), (.5, .85, 1), 1.2, 9), ((35, 21, 2), (1, .55, .2), .9, 7)]; amb = .15; cam = ((29, 31, -17), (25, 20.5, 6), 56)
    if n == 8:
        m = bancada((1, 1, 1), 1); nucleo(m, 8, 23, 6, aberto=False, frio=True, aceso=True)
        luz = [((8, 24, -4), (1, .36, .14), 1.3, 9), ((8, 31, 4), (1, .3, .15), .3, 14)]; amb = .1; cam = ((8, 24.4, -19), (8, 22.6, 6), 46)
    return render(m, t, cam[0], cam[1], cam[2], 620, 440, luz, amb)


NOMES = ["1. Corte a laser", "2. Desenhar o circuito", "3. Banho de ácido", "4. Carcaça e cérebro", "5. Nervos e solda", "6. Resfriamento", "7. Ignição", "8. Ela acorda"]

if __name__ == "__main__":
    with ProcessPoolExecutor(6) as ex: ims = list(ex.map(cena, range(9)))
    ims[0].save(os.path.join(AQUI, "previa_bancada.png"))
    fonte = ImageFont.truetype("C:/Windows/Fonts/segoeuib.ttf", 22)
    out = Image.new("RGB", (620 * 2 + 30, 4 * 484 + 10), (12, 14, 20)); d = ImageDraw.Draw(out)
    for i, im in enumerate(ims[1:]):
        x, y = 10 + (i % 2) * 630, 10 + (i // 2) * 484; out.paste(im, (x, y + 36)); d.text((x + 4, y + 2), NOMES[i], fill=(236, 240, 248), font=fonte)
    out.save(os.path.join(AQUI, "previa_etapas.png"))
