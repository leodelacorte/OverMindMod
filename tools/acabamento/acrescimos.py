"""
Pecas novas por cima dos modelos de cubos que ja existem (forma nova sem refazer o modelo). Parte do original guardado, tira o que
este script pos antes (nome "ac_...") e poe de novo. Todas usam uma textura so: block/acabamento.png.
Uso: python tools/acabamento/acrescimos.py  e depois  python tools/acabamento/luz.py --faltam
Eixos do modelo: frente = z 0, cima = y, em pixels.
"""
import json, os, sys
AQUI = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, os.path.join(AQUI, "..", "era1"))
import era1  # noqa
from PIL import Image
M = os.path.join(era1.ASSETS, "models"); O = os.path.join(AQUI, "originais"); TAM = 512; q = era1.rampa
era1.RAMP.update({"xD": q("#10141E", "#1C2230", "#2C3446", "#4A566E", "#7888A4"), "xN": q("#141B3A", "#22356A", "#345498", "#5480C8", "#8CB8F0"), "xW": q("#7E8AA0", "#BCC6D2", "#E8ECF0", "#F6F8FA", "#FFFFFF"),
                  "xG": q("#6E3E1E", "#AA6C2C", "#E2A23E", "#F6C664", "#FFE8A6"), "xC": q("#0E6E8C", "#1EB4DC", "#4CE0FF", "#A0F2FF", "#E8FDFF"), "xV": q("#4A20A8", "#7A3CE4", "#AE70FF", "#D4AEFF", "#F6EAFF"), "xT": q("#12343E", "#1E5660", "#2F8488", "#54B4AE", "#9CE4D4")})
era1.RAMP.update({"xA": q("#9A4E0C", "#E0861C", "#FFB63C", "#FFDC86", "#FFF8DC"), "xP": q("#1E1440", "#3A2672", "#563CA0", "#7C62CC", "#AE9CEC"), "xO": q("#5A2A16", "#98492A", "#C86A3C", "#E69A66", "#FBCFA4")})
ACESO = "CVA"
FACES = {"north": (0, 1), "south": (0, 1), "west": (2, 1), "east": (2, 1), "up": (0, 2), "down": (0, 2)}


def tamanho(m, w, h):
    """Azulejo com 2 pixels de textura por pixel de bloco. Peca enorme de usina: faixa ate 96; face grande nos dois lados fica quase toda escondida."""
    w, h = max(1, round(w * 2)), max(1, round(h * 2)); return (m, 24, 24) if min(w, h) > 24 and max(w, h) > 40 else (m, min(w, 96), min(h, 96))


class P:
    """Pecas de um modelo; topo() acha a altura do que ja existe embaixo."""
    def __init__(self, els): self.els, self.n = els, []

    def topo(self, x0, z0, x1, z1, ate=99): return max([e["to"][1] for e in self.els if e["to"][1] <= ate and e["from"][0] < x1 and e["to"][0] > x0 and e["from"][2] < z1 and e["to"][2] > z0] or [0])

    def b(self, a, c, m, giro=None):                                            # folga propria por peca: duas faces nunca caem no mesmo plano (piscariam)
        g = .02 + .006 * (len(self.n) % 24); a, c = [v - g for v in a], [v + g for v in c]; e = {"name": "ac_" + m, "from": a, "to": c, "faces": {}}
        if giro: e["rotation"] = giro
        if m in ACESO: e["shade"] = False; e["forge_data"] = {"block_light": 15, "sky_light": 15}
        for f, (i, k) in FACES.items(): e["faces"][f] = {"t": tamanho(m, c[i] - a[i], c[k] - a[k]), "texture": "#ac"}
        self.n.append(e); return self

    def espelha(self, a, c, m, eixos="x"):
        """A mesma peca nos dois (ou quatro) lados."""
        L = [(a, c)]
        for ex in eixos: i = "xyz".index(ex); L += [([16 - c2[k] if k == i else a2[k] for k in range(3)], [16 - a2[k] if k == i else c2[k] for k in range(3)]) for a2, c2 in L]
        for a2, c2 in L: self.b(a2, c2, m)
        return self

    def moldura(self, x0, z0, x1, z1, y0, y1, w, m):
        self.b((x0, y0, z0), (x1, y1, z0 + w), m).b((x0, y0, z1 - w), (x1, y1, z1), m).b((x0, y0, z0 + w), (x0 + w, y1, z1 - w), m).b((x1 - w, y0, z0 + w), (x1, y1, z1 - w), m); return self


def pes(p, m="G", l=2.5, h=1.5): p.espelha((0, 0, 0), (l, h, l), m, "xz")


def terminal(p):
    pes(p); t = p.topo(6, 6, 10, 10)
    p.espelha((1.5, p.topo(1.5, 1.5, 3, 3), 3), (3, 20, 4.5), "D", "xz").espelha((1, 20, 2.5), (3.5, 21.5, 5), "G", "xz")      # quatro hastes
    p.moldura(1.5, 3, 14.5, 13, 21, 22, 1.5, "N").moldura(3, 4.5, 13, 11.5, 21.2, 21.8, .5, "C")                                     # coroa com fio de luz
    for k, (r, a, b) in enumerate(((1, t + 1.5, t + 2.5), (1.75, t + 2.5, t + 5.5), (1, t + 5.5, t + 7))): p.b((8 - r, a, 8 - r), (8 + r, b, 8 + r), "C", {"angle": 45, "axis": "y", "origin": [8, 8, 8]})
    p.moldura(5, 5, 11, 11, t, t + 1, 1, "G")


def rack(p):
    p.espelha((0, 0, 0), (1.5, 16, 1.5), "W", "xz").espelha((0, 7, 0), (1.7, 8.5, 1.7), "G", "xz").b((2, 0, -.4), (14, .6, .2), "C").b((1.5, 15.4, 0), (14.5, 16, 1), "D").espelha((0, 3, 4), (.3, 13, 4.7), "C", "xz")


def ups(p):
    pes(p, "D", 3, 1); t = p.topo(6, 7, 10, 9)
    p.espelha((3.5, t - 1, 7), (5, t + 2, 9), "D").b((3.5, t + 2, 7), (12.5, t + 3.2, 9), "G")
    for z in (4, 7, 10): p.espelha((0, 3, z), (.7, 12, z + 1), "C")
    p.espelha((0, 12, 3.5), (.9, 13, 11.5), "W").espelha((0, 2, 3.5), (.9, 3, 11.5), "W")


def cooler(p):
    t = p.topo(4, 4, 12, 12); pes(p, "D", 3, 1)
    p.moldura(2, 3, 14, 15, t, t + 2, 1.2, "W").moldura(3.2, 4.2, 12.8, 13.8, t + .2, t + .8, .6, "C")
    for a in (0, 45): p.b((3.4, t + .6, 8.2), (12.6, t + 1.2, 9.8), "D", {"angle": a, "axis": "y", "origin": [8, 8, 9]}).b((7.2, t + .6, 4.4), (8.8, t + 1.2, 13.6), "D", {"angle": a, "axis": "y", "origin": [8, 8, 9]})
    p.b((6.5, t + .6, 7.5), (9.5, t + 2, 10.5), "G").b((7.2, t + 2, 8.2), (8.8, t + 2.4, 9.8), "C")


def router(p):
    pes(p, "G", 2.5, 1); t = p.topo(4, 9, 12, 14, 16)
    for x in (1.5, 13):
        p.b((x - .4, t, 11.6), (x + 1.9, t + 1.2, 13.9), "G").b((x, t + 1.2, 12), (x + 1.5, t + 7, 13.5), "D").b((x - .2, t + 7, 11.8), (x + 1.7, t + 8.5, 13.7), "C")
    p.espelha((0, 4, 3), (.6, 11, 4), "C").espelha((0, 4, 5), (.6, 11, 6), "C")


def nucleo(p):
    pes(p, "G", 3, 2); t = p.topo(5, 5, 11, 11)
    p.moldura(-.3, -.3, 16.3, 16.3, 7.5, 8.5, 1, "G").moldura(-.5, -.5, 16.5, 16.5, 7.8, 8.2, .4, "C")
    for r, a, b in ((1.8, t + 1, t + 2.5), (2.4, t + 2.5, t + 5), (1.2, t + 5, t + 7)): p.b((8 - r, a, 8 - r), (8 + r, b, 8 + r), "V", {"angle": 45, "axis": "y", "origin": [8, 8, 8]})
    p.moldura(4, 4, 12, 12, t, t + 1, 1, "G")


def antena(p):
    h = p.topo(.6, .6, 1.4, 1.4, 12)
    pes(p, "G", 3.5, 1); p.espelha((0, h, 0), (3, h + 1, 3), "G", "xz").moldura(0, 0, 16, 16, 1.2, 1.8, .6, "C")


def camera(p):
    p.espelha((2.6, 0, 2.6), (5, 1.2, 5), "G", "xz").moldura(3.4, 3.4, 12.6, 12.6, p.topo(3.5, 3.5, 5, 5), p.topo(3.5, 3.5, 5, 5) + .5, .6, "C")


def pc(p):
    pes(p, "G", 3, 1); p.b((.8, 15.2, 0), (15.2, 15.8, .7), "C").b((.8, 1.2, 0), (15.2, 1.8, .7), "C")
    for x in (1.5, 13): p.b((x, 15.8, 2.5), (x + 1.5, 17, 4), "D").b((x, 15.8, 12), (x + 1.5, 17, 13.5), "D").b((x, 17, 2), (x + 1.5, 18, 14), "W")


def panoramico(p):
    pes(p, "G", 3, .8); p.moldura(0, 0, 16, 16, 15.4, 16.2, .8, "N").moldura(1.2, 1.2, 14.8, 14.8, .9, 1.3, .5, "C").espelha((1.2, 1.3, 14.2), (1.7, 15, 14.7), "V")


def monitor(p):
    t = p.topo(5, 6, 11, 11, 2.5); p.moldura(4, 5, 12, 12, 0, .5, .8, "C").b((3, 4, 9.4), (13, 12, 10.2), "D").b((6, 6, 10.2), (10, 10, 11.4), "N").b((7, 7, 11.4), (9, 9, 11.7), "C")


def teclado(p):
    e = max(p.els, key=lambda e: (e["to"][0] - e["from"][0]) * (e["to"][2] - e["from"][2])); a, c = e["from"], e["to"]
    p.b((a[0] - .5, 0, a[2] - .5), (c[0] + .5, .3, c[2] + .5), "C").b((a[0], 0, a[2] - 2), (c[0], .7, a[2] - .5), "D")


def mesa(p): p.b((0, 13.6, -.35), (16, 14.2, .1), "C").b((0, 14.2, -.35), (16, 16, .1), "N").b((0, 12.6, .2), (16, 13.4, 1.4), "D")


def holo(p):
    t = p.topo(2, 2, 3.5, 3.5); h = p.topo(6.5, 6.5, 9.5, 9.5)
    p.espelha((1.5, t, 1.5), (3.5, h + 1, 3.5), "D", "xz").espelha((1.2, h + 1, 1.2), (3.8, h + 2, 3.8), "G", "xz").espelha((1.9, h + 2, 1.9), (3.1, h + 3, 3.1), "C", "xz")
    p.moldura(4.5, 4.5, 11.5, 11.5, t, t + .6, 1, "C"); pes(p, "D", 3, 1)


# ---- etapa 4: corpo e cirurgia. Mesa e capsula ocupam 2 blocos (meio em x = 0); a cabine 3x3 tem o meio em x = z = 8.
OCT = {"angle": 45, "axis": "y", "origin": [8, 8, 8]}


def octo(p, r, y0, y1, m, x=8, z=8):
    """Disco de 8 lados iguais: quatro tabuas cruzadas, a mesma forma redonda das outras pecas do mod."""
    k = r * .4142
    for g in (None, {"angle": 45, "axis": "y", "origin": [x, 8, z]}): p.b((x - r, y0, z - k), (x + r, y1, z + k), m, g).b((x - k, y0, z - r), (x + k, y1, z + r), m, g)
    return p


def s_quadro(p):
    """Quadro cirurgico: gaiola aberta com um conduto aceso no meio."""
    p.espelha((0, 0, 0), (3, 3, 3), "W", "xyz")
    p.espelha((.5, 3, .5), (2.5, 13, 2.5), "T", "xz").espelha((3, .5, .5), (13, 2.5, 2.5), "T", "yz").espelha((.5, .5, 3), (2.5, 2.5, 13), "T", "xy")
    p.b((6, 0, 6), (10, 16, 10), "D").espelha((5.4, 3, 5.4), (10.6, 4.4, 10.6), "G", "y").b((5.4, 7.3, 5.4), (10.6, 8.7, 10.6), "G")
    p.espelha((7.2, 4.8, 5.7), (8.8, 6.9, 6.2), "C", "yz").espelha((5.7, 4.8, 7.2), (6.2, 6.9, 8.8), "C", "xy")
    p.espelha((2.5, 7.4, 7.4), (5.4, 8.6, 8.6), "D").espelha((7.4, 7.4, 2.5), (8.6, 8.6, 5.4), "D", "z").espelha((1, 6.5, 6.5), (2.5, 9.5, 9.5), "W").espelha((6.5, 6.5, 1), (9.5, 9.5, 2.5), "W", "z")


def s_base(p):
    """Base cirurgica: pe de ouro, miolo escuro com luz e tampo branco com o alvo."""
    pes(p, "G", 4, 2); p.b((1, 1, 1), (15, 12, 15), "D").b((.4, 2, .4), (15.6, 3.6, 15.6), "T").b((0, 12, 0), (16, 14.6, 16), "T").b((.6, 14.6, .6), (15.4, 16, 15.4), "W")
    for x in (3.4, 7.2, 11): p.espelha((x, 4.6, .7), (x + 1.6, 11, 1.2), "C", "z").espelha((.7, 4.6, x), (1.2, 11, x + 1.6), "C")
    p.espelha((0, 3.6, 0), (2, 12, 2), "W", "xz").moldura(3.5, 3.5, 12.5, 12.5, 15.8, 16.15, 1, "T").moldura(4.7, 4.7, 11.3, 11.3, 15.8, 16.05, .6, "C")


def s_braco(p):
    """Braco de precisao: braco dobrado dentro da gaiola, com a ponta acesa."""
    p.b((0, 0, 0), (16, 2, 16), "T").moldura(0, 0, 16, 16, 14, 16, 2.5, "T").espelha((.3, 2, .3), (1.9, 14, 1.9), "W", "xz").espelha((0, 0, 0), (2.4, 2.6, 2.4), "G", "xz")
    octo(p, 4.6, 2, 3.4, "D").moldura(4.2, 4.2, 11.8, 11.8, 3.2, 3.7, .6, "C").b((5.6, 3.4, 7.4), (10.4, 6, 12.2), "G")
    p.b((6.4, 4.6, 8.2), (9.6, 12.6, 11.4), "W", {"angle": -22.5, "axis": "x", "origin": [8, 5, 9.8]}).b((5.4, 11, 5), (10.6, 14.6, 8.8), "G").b((5, 12, 6.2), (11, 13.6, 7.6), "D")
    p.b((6.8, 7.2, 3), (9.2, 13, 5.4), "W", {"angle": 22.5, "axis": "x", "origin": [8, 13, 5.4]}).b((6, 6.4, .6), (10, 8.6, 4), "D").b((6.2, 4.4, 1.4), (7, 6.6, 3), "G").b((9, 4.4, 1.4), (9.8, 6.6, 3), "G").b((7.5, 3.6, 1.7), (8.5, 6.6, 2.7), "C")


def s_lampada(p):
    """Lampada de cirurgia: presa no teto, prato branco com cinco focos embaixo."""
    p.b((2, 14, 2), (14, 16, 14), "T").espelha((1, 13.4, 1), (4, 16, 4), "G", "xz").b((6.8, 8, 6.8), (9.2, 14, 9.2), "D").b((6, 11, 6), (10, 12.2, 10), "G")
    octo(p, 7, 5, 7.4, "W"); octo(p, 7.6, 4.4, 5.4, "G"); octo(p, 5, 7.4, 8.4, "T")
    p.moldura(5.4, 5.4, 10.6, 10.6, 8.3, 8.8, .6, "C").b((6, 3.6, 6), (10, 4.6, 10), "C").espelha((3, 3.8, 3), (5.4, 4.6, 5.4), "C", "xz").moldura(5.4, 5.4, 10.6, 10.6, 3.9, 4.5, .6, "G")


def s_controle(p):
    p.espelha((0, 0, 0), (2.5, 3.6, 2.5), "G", "xz").b((3, 16, 5), (13, 17.4, 13), "T").moldura(4, 6, 12, 12, 17.4, 17.8, .7, "C").b((6.5, 17.4, 7.5), (9.5, 18.6, 10.5), "W").espelha((0, 14.4, 3), (.4, 15.2, 13), "C").b((2.6, 1, -.2), (13.4, 1.8, .2), "C")


def mesa_cirurgia(p):
    p.moldura(-15.2, 1.2, 15.2, 14.8, 7.9, 8.6, .8, "C")
    for s in (-1, 1):
        x = lambda a, b: (min(a * s, b * s), max(a * s, b * s))
        (a, b), (c, d), (e, f) = x(6, 12), x(8.2, 9.8), x(3.6, 6)
        p.b((a, 5.4, 4), (b, 6.4, 12), "G").b((c, 2, 4.1), (d, 5, 4.6), "C").b((c, 2, 11.4), (d, 5, 11.9), "C").b((e, 0, 2), (f, 1.9, 4.4), "G").b((e, 0, 11.6), (f, 1.9, 14), "G")
    p.b((14.4, 9, 1.2), (15.6, 27, 2.4), "D").b((14.1, 9, .9), (15.9, 11.5, 2.7), "G").b((14.4, 26, 2.4), (15.6, 27, 7), "D").b((14, 20.5, 4.6), (16, 25.4, 7.4), "C").b((13.8, 25.2, 4.4), (16.2, 26, 7.6), "W").b((14.7, 18, 5.6), (15.3, 20.5, 6.4), "G")


def capsula(p):
    p.moldura(-15.35, .65, 15.35, 15.35, 4.4, 5, .6, "C").moldura(-13.6, 1.9, 13.6, 14.1, .2, .8, .8, "C")
    for x in (-15.8, 13.2):
        for z in (.1, 13.3): p.b((x, 0, z), (x + 2.6, 2, z + 2.6), "G")
    for x in (-11.6, -8, 6.4, 10):
        for z in (.35, 15.05): p.b((x, 1.2, z), (x + 1.6, 6.6, z + .6), "W")


def prototipo(p):
    p.espelha((0, 0, 0), (3, 2.8, 3), "G", "xz").moldura(1.2, 1.2, 14.8, 14.8, 2.1, 2.6, .6, "C").espelha((.5, 2.8, 13.2), (2, 23.4, 14.7), "D").espelha((.2, 23.4, 12.9), (2.3, 26.4, 15), "G").espelha((.8, 26.4, 13.5), (1.7, 28, 14.4), "C")
    for y in (9.5, 19): p.b((2, y, 13.7), (14, y + 1.1, 14.5), "D").espelha((3.4, y - .3, 13.4), (4.8, y + 1.4, 14.8), "G")


def cabine(p):
    for y0, y1, r in ((.8, 1.7, 22.75), (46.2, 47, 22.85)): p.b((0, y0, 8 - r), (16, y1, 8.6 - r), "C").b((0, y0, 7.4 + r), (16, y1, 8 + r), "C").b((8 - r, y0, 0), (8.6 - r, y1, 16), "C").b((7.4 + r, y0, 0), (8 + r, y1, 16), "C")
    p.b((1, 0, -15.9), (15, 1.4, -14), "T").b((2, 1.4, -15.6), (14, 1.7, -15), "C").espelha((0, 0, -15.95), (1.6, 2.2, -14), "G")
    p.b((4, 41.6, 4), (12, 43.2, 12), "W").b((4, 41.6, 4), (12, 43.2, 12), "W", OCT).b((5.4, 41, 5.4), (10.6, 41.8, 10.6), "C").moldura(4.6, 4.6, 11.4, 11.4, 41.2, 41.8, .7, "G")
    for x in (-12.4, 21.6):
        for y in (14, 33): p.b((x, y, 20.6), (x + 6.8, y + 1.6, 27.9), "G")


def casca_camara(p):
    """Por cima da camara montada (meio em x = z = 0): luz nos pilares, na laje e no teto, ouro nas juncoes."""
    for x in (-1, 1):
        for z in (-1, 1):
            q = lambda a, b: (min(a, b), max(a, b)); d = lambda x0, x1, y0, y1, z0, z1, m: p.b((q(x * x0, x * x1)[0], y0, q(z * z0, z * z1)[0]), (q(x * x0, x * x1)[1], y1, q(z * z0, z * z1)[1]), m)
            d(20.7, 22.3, 26, 47, 23.6, 24.3, "C"); d(23.6, 24.3, 26, 47, 20.7, 22.3, "C"); d(18, 25, 22, 23.8, 18, 25, "G"); d(18, 25, 48.4, 50.2, 18, 25, "G"); d(18.2, 24.8, 0, 1.8, 18.2, 24.8, "G"); d(20, 23, 70, 71.6, 20, 23, "C")
    p.moldura(-22.4, -22.4, 22.4, 22.4, 61.2, 62.8, .6, "C").moldura(-23.3, -23.3, 23.3, 23.3, 12.4, 13.4, .6, "C").moldura(-10, -10, 10, 10, 16, 16.5, .8, "C").b((-8.2, 12.8, -28.8), (8.2, 13.5, -28.3), "C")
    for x in (-18.4, 7.6): p.moldura(x, -13.4, x + 10.8, 13.4, 65, 66.4, .8, "G")


# ---- fase 5: maquinas avancadas e as 5 usinas
def laser(p):
    p.moldura(.2, .2, 15.8, 15.8, 1.3, 2.1, .6, "C").espelha((3, 15.3, 3), (4.6, 16.8, 4.6), "G", "xz").espelha((3.3, 16.8, 3.3), (4.3, 18.6, 4.3), "C", "xz").espelha((0, 0, 0), (3, 1.2, 3), "G", "xz")
    p.espelha((.3, 3, 6), (2, 6.4, 10), "P").espelha((0, 3.8, 7), (.5, 5.8, 9), "C")


def sintetizador(p):
    p.moldura(.2, .2, 15.8, 15.8, 1.3, 2.1, .6, "C").espelha((0, 0, 0), (3, 1.2, 3), "G", "xz").espelha((.7, 3, .7), (3.1, 4.6, 3.1), "G", "xz").espelha((1.2, 4.6, 1.2), (2.6, 7.4, 2.6), "V", "xz")
    for y in (3.6, 9): p.espelha((0, y, 7.1), (.6, y + 3.2, 8.9), "C")


def reciclador(p, luz="A", metal="O"):
    p.espelha((0, 0, 0), (3, 1.2, 3), "D", "xz").b((3, 1.1, .1), (13, 2, .6), luz).b((1, 13.8, .1), (15, 14.6, .6), luz).espelha((0, 1.2, 13.8), (2.2, 16.2, 16), metal)
    p.espelha((.1, 3, .1), (1.5, 13, 1.5), metal).espelha((-.2, 5, 13.6), (2.4, 6.2, 16.2), "G").espelha((-.2, 11, 13.6), (2.4, 12.2, 16.2), "G").b((3, 4, 15.4), (13, 12, 16), "D")
    for x in (4, 7.2, 10.4): p.b((x, 5, 15.8), (x + 1.6, 11, 16.3), luz)


def criogenica(p): reciclador(p, "C", "N")


def lixiviadora(p):
    p.espelha((0, 0, 0), (3, 1.4, 3), "D", "xz").espelha((-.1, 13.4, -.1), (2.8, 16.4, 2.8), "G", "xz").b((3, 1.1, .1), (13, 2, .6), "A").b((3, 1.1, 15.4), (13, 2, 15.9), "A")
    for z in (4.2, 7.3, 10.4): p.espelha((0, 4, z), (.7, 12, z + 1.4), "A")
    p.espelha((-.1, 3, 3), (.5, 3.9, 13), "O").espelha((-.1, 12.1, 3), (.5, 13, 13), "O")


def doca(p):
    pes(p, "G", 3, 1.4); p.moldura(.2, .2, 15.8, 15.8, 1.6, 2.3, .6, "C").espelha((0, 6.8, 0), (2.2, 9.5, 2.2), "W", "xz").moldura(2.4, 2.4, 13.6, 13.6, 9, 9.35, .5, "C")
    p.espelha((-.1, 3.4, 4), (.6, 7, 12), "D").espelha((-.4, 4.6, 5), (.3, 5.6, 11), "C")


def plataforma(p): p.espelha((0, 0, 0), (2.6, 2.6, 2.6), "G", "xz").moldura(.1, .1, 15.9, 15.9, .9, 1.6, .5, "A").espelha((.6, 2.6, .6), (2, 3.4, 2), "A", "xz")


def tambor(p):
    p.espelha((-.1, 14, -.1), (2.8, 16.3, 2.8), "G", "xz").espelha((-.1, 0, -.1), (2.8, 1.6, 2.8), "G", "xz").espelha((.2, 3, 7.4), (.9, 13, 8.6), "A").b((3, 1, .2), (13, 1.8, .7), "A").b((3, 14.2, .2), (13, 15, .7), "A")


def fonte(p):
    octo(p, 4, 15, 16.2, "D"); octo(p, 3, 16.2, 17, "G"); g = OCT
    for r, a, b in ((1.1, 17, 18), (1.8, 18, 20.4), (1, 20.4, 21.6)): p.b((8 - r, a, 8 - r), (8 + r, b, 8 + r), "A", g)
    p.moldura(.9, .9, 15.1, 15.1, 7.7, 8.3, .4, "A")


def cubo_energia(t):
    metal, luz = "OTNP"[t - 1], "ACCV"[t - 1]

    def f(p):
        h = .8 + .6 * t; p.espelha((1.2, 16, 1.2), (3.8, 16 + h, 3.8), "D", "xz").espelha((1.6, 16 + h, 1.6), (3.4, 16.8 + h, 3.4), luz, "xz").espelha((-.1, 7.2, -.1), (2.3, 8.8, 2.3), metal, "xz")
        p.moldura(.3, .3, 15.7, 15.7, 14.6, 15.3, .5, luz).b((5, 2.6, 15.2), (11, 13.4, 15.9), "D")                    # nivel do cubo = numero de barras acesas atras e dos lados
        for k in range(t): x = 8 - t * .75 + k * 1.5; p.b((x + .25, 3.6, 15.7), (x + 1.25, 12.4, 16.1), luz).espelha((.1, 3, x + .25), (.8, 13, x + 1.25), luz)
    return f


def tanque(p):
    pes(p, "G", 3, 1.2); p.espelha((0, 13.6, 0), (3, 16.3, 3), "G", "xz").moldura(.2, .2, 15.8, 15.8, 1.3, 1.9, .5, "C").moldura(.2, .2, 15.8, 15.8, 14.2, 14.8, .5, "C").espelha((.4, 1.9, .4), (1.8, 13.6, 1.8), "D", "xz")


def bobina_eco(p):
    for y in (5.5, 7.5, 9.5): p.moldura(2.7, 2.7, 13.3, 13.3, y, y + .5, .8, "V")
    p.espelha((.8, 3, .8), (2.8, 12, 2.8), "P", "xz").espelha((.5, 12, .5), (3.1, 13.4, 3.1), "G", "xz").espelha((1.1, 13.4, 1.1), (2.5, 15, 2.5), "V", "xz").espelha((.4, 0, .4), (3.2, 1.4, 3.2), "G", "xz").moldura(.8, .8, 15.2, 15.2, 2, 2.7, .5, "V")


def tear(p):
    p.espelha((0, 0, 0), (3, 1.4, 3), "G", "xz").espelha((.8, 9, 6.8), (2.8, 17, 9.2), "G").b((.4, 17, 6.6), (15.6, 18.8, 9.4), "P").b((1.4, 18.8, 7.4), (14.6, 19.3, 8.6), "V").moldura(.2, .2, 15.8, 15.8, 7.4, 8.2, .5, "V")
    for x in (3.6, 5.2, 10.3, 11.9): p.b((x, 9, 7.75), (x + .5, 17, 8.25), "V")                                        # fios de luz esticados
    p.b((3, 9, 6.8), (13, 9.8, 9.2), "D")


def prisma(p): p.espelha((2.1, 9.6, 2.1), (3.9, 11, 3.9), "G", "xz").espelha((2.5, 11, 2.5), (3.5, 12.6, 3.5), "V", "xz").espelha((.6, 0, .6), (3.4, 1.4, 3.4), "G", "xz").moldura(.7, .7, 15.3, 15.3, 2, 2.8, .5, "V")


def sino(p):
    p.b((.6, 0, 4.6), (15.4, 1.4, 11.4), "D").espelha((.4, 0, 6.4), (3, 2, 9.6), "G").espelha((.9, 2, 7), (2.5, 14.6, 9), "P").b((.4, 14.6, 6.6), (15.6, 16.4, 9.4), "G").espelha((1, 16.4, 7.2), (2.4, 18, 8.8), "V").moldura(2.6, 2.6, 13.4, 13.4, 1.6, 2.3, .5, "V")


def quatro(p, x0, x1, y0, y1, m, z0=None, z1=None):
    """A mesma peca nos quatro cantos, com o meio em x = z = 0."""
    z0, z1 = x0 if z0 is None else z0, x1 if z1 is None else z1
    for a, b in ((x0, x1), (-x1, -x0)):
        for c, d in ((z0, z1), (-z1, -z0)): p.b((a, y0, c), (b, y1, d), m)
    return p


def aro(p, x, z, y0, y1, w, m): return p.moldura(-x, -z, x, z, y0, y1, w, m)


def u_supercritica(p):
    aro(p, 23.5, 23.5, 12, 13.2, .7, "A"); aro(p, 25.5, 25.5, 65, 66, .7, "A"); quatro(p, 18.6, 25, 0, 2, "G")
    for y in (20, 47): quatro(p, 18.6, 23.4, y, y + 1.6, "D"); quatro(p, 18.2, 23.8, y + 1.6, y + 2.6, "G")
    quatro(p, 18.4, 23.6, 61.6, 64, "D"); quatro(p, 20.4, 21.6, 25, 45, "A", 22.5, 23.3); quatro(p, 22.5, 23.3, 25, 45, "A", 20.4, 21.6)              # vapor quente correndo nos pilares
    p.moldura(12.8, 12.8, 22.2, 22.2, 80, 82, 1.2, "G").moldura(12.8, 12.8, 22.2, 22.2, 86.4, 87.2, 1, "A").b((15.4, 95.3, 15.4), (19.6, 96.2, 19.6), "A")
    for x, z in ((21, -21), (-21, -21), (-21, 21)): p.b((x - 2.2, 72 - 5, z - 2.2), (x + 2.2, 69, z + 2.2), "G").b((x - 1.4, 69, z - 1.4), (x + 1.4, 72, z + 1.4), "A")


def u_arco(p):
    octo(p, 24.4, 0, 1.4, "G", 0, 0); octo(p, 23.6, 10.6, 11.8, "V", 0, 0); octo(p, 20.8, 63.6, 64.8, "V", 0, 0); octo(p, 18, 69, 70.2, "V", 0, 0); octo(p, 24.5, 14, 15, "V", 0, 0)
    for r, y in ((9, 74.6), (8, 77.6), (7, 80.6)): octo(p, r, y, y + .9, "V", 0, 0)                                                                  # a bobina do topo acende em degraus
    for k in (0, 1, 2, 3):
        x, z = ((16, 0), (-16, 0), (0, 16), (0, -16))[k]; p.b((x - 2, 66.6, z - 2), (x + 2, 69, z + 2), "G").b((x - 1.2, 69, z - 1.2), (x + 1.2, 74, z + 1.2), "D").b((x - 1.7, 74, z - 1.7), (x + 1.7, 77, z + 1.7), "V")


def u_torre(p):
    octo(p, 24.4, 0, 1.4, "G", 0, 0); octo(p, 23.6, 11, 12.2, "C", 0, 0); octo(p, 23.6, 76.4, 77.6, "C", 0, 0); octo(p, 21.8, 81, 82, "C", 0, 0); octo(p, 13.4, 88, 89.4, "C", 0, 0); octo(p, 14.4, 95, 96, "G", 0, 0); octo(p, 24.5, 14, 15, "C", 0, 0)
    for s in (-1, 1):                                                                                                                                 # cristais de gelo nos quatro lados do teto
        for x, z in ((s * 18, 0), (0, s * 18)):
            p.b((x - 2, 83, z - 2), (x + 2, 85, z + 2), "G")
            for r, a, b in ((.9, 85, 86), (1.6, 86, 91), (.9, 91, 93)): p.b((x - r, a, z - r), (x + r, b, z + r), "C", {"angle": 45, "axis": "y", "origin": [x, 8, z]})


def u_eletro(p):
    aro(p, 39.5, 23.5, 11.8, 13, .7, "C"); quatro(p, 33.4, 40, 0, 2, "G", 17.4, 24); quatro(p, 33.4, 38.6, 26, 28, "G", 15.4, 20.6); quatro(p, 33.4, 38.6, 51, 53, "G", 15.4, 20.6); quatro(p, 34.6, 37.4, 53, 56, "C", 16.6, 19.4)
    for x in (-26, 0, 26): octo(p, 15, 17.4, 18.6, "C", x, 0); octo(p, 15, 45.4, 46.6, "C", x, 0)
    for x in (-26, 26): p.b((x - 1.6, 68, -1.6), (x + 1.6, 69.4, 1.6), "C")


def u_acelerador(p):
    for y0, y1, m in ((11.4, 12.8, "C"), (34, 35.2, "C"), (41.6, 43.4, "G")):                                                                         # so nas paredes, entre as bobinas dos cantos
        for s in (-56.7, 55.9): p.b((-39, y0, s), (39, y1, s + .8), m).b((s, y0, -39), (s + .8, y1, 39), m)
    aro(p, 41.4, 41.4, 44, 44.8, .8, "C")
    quatro(p, 43, 53, 48, 50.4, "G"); quatro(p, 45, 51, 50.4, 53, "D"); quatro(p, 46, 50, 53, 57, "C"); quatro(p, 39, 57, 0, 1.6, "G")


CASCAS = {"surgical_chamber": casca_camara, "supercritical": u_supercritica, "arc_reactor": u_arco, "crystallizer": u_torre, "electrochem": u_eletro, "accelerator": u_acelerador}   # <nome>_shell_ac (metal) e <nome>_shell_ac_luz (acende com a usina)
NOVOS = {"surgical_frame": (s_quadro, "sg_frame"), "surgical_base": (s_base, "sg_base_side"), "precision_arm": (s_braco, "sg_frame"), "operating_lamp": (s_lampada, "sg_lamp")}   # modelo inteiro novo no lugar do cubo comum
MOVEIS = {"laser_quarry": laser, "matter_synthesizer": sintetizador, "acid_recycler": reciclador, "cryo_plant": criogenica, "leaching_vat": lixiviadora, "transport_pad": plataforma, "item_drum_large": tambor, "advanced_surgery_station": mesa_cirurgia, "cryo_chamber": capsula, "body_prototype": prototipo, "android_skin_station": cabine}                                      # bloco: <nome>_cubos; item: a parte "cubos"
JOBS = {"drone_dock": doca, "creative_source": fonte, "energy_cube_t1": cubo_energia(1), "energy_cube_t2": cubo_energia(2), "energy_cube_t3": cubo_energia(3), "energy_cube_t4": cubo_energia(4), "fluid_tank": tanque, "echo_coil": bobina_eco, "light_loom": tear, "light_loom_on": tear, "resonant_bell_base": sino, "photon_prism": prisma, "resonant_bell": sino,
        "surgical_chamber": s_controle, "ai_terminal": terminal, "datacenter_rack": rack, "datacenter_ups": ups, "rack_cooler": cooler, "network_router": router, "infinite_network_core": nucleo, "uplink_antenna": antena, "uplink_antenna_base": antena,
        "security_camera": camera, "security_camera_base": camera, "pc_case_standard": pc, "pc_case_panoramic": panoramico, "pc_monitor": monitor, "pc_monitor_on": monitor, "keyboard_and_mouse": teclado,
        "modular_desk": mesa, "holo_projector": holo, "holo_projector_on": holo}


def main():
    feitos = []
    for nome, (fn, tex) in NOVOS.items():
        p = P([]); fn(p); feitos.append((os.path.join(M, "block", nome + ".json"), {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": {"particle": "modtek:block/" + tex, "ac": "modtek:block/acabamento"}, "elements": p.n}, p.n))
    for nome, fn in CASCAS.items():
        p = P([]); fn(p)
        for suf, els in (("ac", [e for e in p.n if e["name"][3:] not in ACESO]), ("ac_luz", [e for e in p.n if e["name"][3:] in ACESO])):
            feitos.append((os.path.join(M, "block", f"{nome}_shell_{suf}.json"), {"render_type": "minecraft:cutout", "textures": {"particle": f"modtek:block/{nome}_shell", "ac": "modtek:block/acabamento"}, "elements": els}, els))
    for nome, fn in MOVEIS.items():
        for rel in (f"block/{nome}_cubos.json" if os.path.exists(os.path.join(M, f"block/{nome}_cubos.json")) else f"block/{nome}.json", f"item/{nome}.json"):
            o = os.path.join(O, rel); j = json.load(open(o if os.path.exists(o) else os.path.join(M, rel), encoding="utf-8")); c = j["children"]["cubos"] if rel[0] == "i" else j
            c["elements"] = [e for e in c["elements"] if not e.get("name", "").startswith("ac_")]; p = P(c["elements"]); fn(p); c["elements"] += p.n; c["textures"]["ac"] = "modtek:block/acabamento"; feitos.append((os.path.join(M, rel), j, p.n))
    for nome, fn in JOBS.items():
        for d in ("block", "item"):
            o, f = os.path.join(O, d, nome + ".json"), os.path.join(M, d, nome + ".json")
            if not os.path.exists(f): continue
            j = json.load(open(o if os.path.exists(o) else f, encoding="utf-8"))
            if not j.get("elements") and j.get("parent", "").startswith("modtek:"): continue
            if not j.get("elements"): print("sem cubos:", d, nome); continue
            j["elements"] = [e for e in j["elements"] if not e.get("name", "").startswith("ac_")]; p = P(j["elements"]); fn(p); j["elements"] += p.n; j["textures"]["ac"] = "modtek:block/acabamento"; j.pop("groups", None)
            if nome == "surgical_chamber": j["parent"] = "minecraft:block/block"      # sem isto o icone fica chapado, de frente
            feitos.append((f, j, p.n))
    chaves = sorted({x["t"] for _, _, n in feitos for e in n for x in e["faces"].values()}, key=lambda t: (-t[2], -t[1], t[0])); im = Image.new("RGBA", (TAM, TAM)); pos, x, y, alt = {}, 0, 0, 0
    for t in chaves:
        m, w, h = t
        if x + w + 2 > TAM: x, y, alt = 0, y + alt, 0
        assert y + h + 2 <= TAM, "atlas cheio"
        k = era1.tile_img("x" + m, w, h, "glow" if m in ACESO else None)
        for i in range(-1, w + 1):
            for l in range(-1, h + 1): im.putpixel((x + 1 + i, y + 1 + l), k.getpixel((min(w - 1, max(0, i)), min(h - 1, max(0, l)))))
        pos[t] = (x + 1, y + 1); x += w + 2; alt = max(alt, h + 2)
    im.save(os.path.join(era1.ASSETS, "textures", "block", "acabamento.png"))
    for f, j, n in feitos:
        for e in n:
            for x in e["faces"].values(): (a, b) = pos[x["t"]]; (m, w, h) = x.pop("t"); x["uv"] = [a * 16 / TAM, b * 16 / TAM, (a + w) * 16 / TAM, (b + h) * 16 / TAM]
        with open(f, "w", encoding="utf-8", newline="\n") as fh: json.dump(j, fh, indent=1)
    print(len(feitos), "modelos,", len(chaves), "azulejos, altura usada", y + alt)


if __name__ == "__main__": main()
