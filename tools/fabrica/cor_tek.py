"""O tek com cor (aprovado em 2026-12-31): a mesma linguagem dos multiblocos nas maquinas de um bloco.

Tres materiais que contrastam: chapa pintada (a cor diz a funcao), placa branca e cinta laranja com rebite.
Luz so no ponto focal (tela, nucleo, lampada). Chame familia(...) antes de desenhar."""
from tek import *

H = T.H
# cinco tons do brilho a sombra; a sombra gira para o azul/roxo
FAMILIAS = {"quimica": "8fe0c8 3fae9d 257c7c 1b565f 143a47", "mina": "8fb8ff 4a78d8 3355a8 263c7c 1c2857", "metal": "ffb08a e0603f ad3c36 7a2836 4f1b2e",
            "farm": "d3ee7c 86bd45 548f3e 366638 24442f", "logistica": "fff0a0 f7c83a d79a27 9a6526 603c26", "eletronica": "b5efff 4cc0e8 2f86bd 2a568c 243660", "energia": "ffd9a0 f79a3e dc7026 a04a2c 5e2b2a", "ciencia": "d3a8ff 9a5fe0 6d3bb4 4a2885 301c5c"}
CINTAS = {"padrao": "ffd08a f2953c c4642c 84402b", "logistica": "949fab 5e637a 37384c 1c1b2a", "energia": "9fb0d0 5c6b96 38446f 20264a", "ciencia": "ffeaa0 f5bd45 c47f2a 7d4a27"}
P.update({"R": H("fffdf4"), "S": H("e8e4da"), "T": H("c3bdb8"), "U": H("938c92"), "V": H("665f70")})


def familia(nome):
    for l, c in zip("ABCDE", FAMILIAS[nome].split()):
        P[l] = H(c)
    for l, c in zip("OQWX", CINTAS.get(nome, CINTAS["padrao"]).split()):
        P[l] = H(c)


familia("quimica")


def chapa(w, h, tons="ABCDE", rebite=True):
    """Chapa com quina viva: brilho em cima e na esquerda, sombra embaixo e um rebite em cada canto."""
    w, h = max(1, round(w)), max(1, round(h))
    a, b, c, d, e = tons
    g = [[c] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            if h > 5 and y >= h * .62:
                g[y][x] = d
            if h > 9 and 0 < y <= h * .2 + 1:
                g[y][x] = b
            if x == 0:
                g[y][x] = b
            if x == w - 1:
                g[y][x] = d
            if y == h - 1:
                g[y][x] = e
            if y == 0:
                g[y][x] = a if x < w - 1 else b
    if rebite and w >= 8 and h >= 5:
        for x in (1, w - 2):
            g[1][x], g[h - 2][x] = a, b
    return arte("\n".join("".join(l) for l in g))


branca = lambda w, h: chapa(w, h, "RSSTU", False)
grafite = lambda w, h: chapa(w, h, "5oihg", False)
funda = lambda w, h: chapa(w, h, "BDEEg", False)


def cinta(w, h):
    """Na face fina: brilho em cima, sombra embaixo e um rebite a cada quatro pixels."""
    w, h = max(1, round(w)), max(1, round(h))
    if h <= 2:
        return arte("\n".join(("".join("O" if x % 4 == 1 else "Q" for x in range(w)), "".join("X" if x % 4 == 1 else "W" for x in range(w)))[:h]))
    return chapa(w, h, "OQQWW", False)


def grade(w, h):
    """Respiro: fendas pretas com o labio iluminado."""
    w, h = max(1, round(w)), max(1, round(h))
    return arte("\n".join("".join("E" if x in (0, w - 1) or y == 0 else "D" if y == h - 1 else "k" if y % 2 else "C" for x in range(w)) for y in range(h)))


def pb(x0, y0, z0, x1, y1, z1, f=chapa, **k):
    """Caixa com o desenho f feito no tamanho de cada face."""
    d = dict(n=f(x1 - x0, y1 - y0), e=f(z1 - z0, y1 - y0), u=f(x1 - x0, z1 - z0))
    d.update(s=d["n"], w=d["e"], d=d["u"])
    d.update(k)
    return cx(x0, y0, z0, x1, y1, z1, "g", **d)


def pintavel(m, *quais):
    """Marca as pecas que o renderer pinta (fluido, metal, estado): sem isso o jogo ignora a cor."""
    return {k: [dict(e, tinta=True) for e in p] if k in quais else p for k, p in m.items()}


def base(h=3.4, pes=True):
    b = [pb(0, 0, 0, 16, h - 1, 16, grafite), pb(.5, h - 1, .5, 15.5, h, 15.5, funda)]
    for x in (0, 12.6) if pes else ():
        for z in (0, 12.6):
            b.append(pb(x - .02, -.02, z - .02, x + 3.42, h + .6, z + 3.42))
    return b


def poste(x, z, y0, y1, w=2.2):
    return [pb(x, y0, z, x + w, y1 - .1, z + w), pb(x - .4, y0, z - .4, x + w + .4, y0 + 1.3, z + w + .4, cinta), pb(x - .4, y1 - 1.3, z - .4, x + w + .4, y1, z + w + .4, cinta)]


def console(x, y, z):
    """Placa branca de etiqueta e a telinha inclinada com as barras: a luz de estado da maquina."""
    tela = arte("55555o\n5kkkkg\n5kNkkg\n5MNkNg\n5MMMNg")
    return [pb(x, y, z, x + 5, y + 3, z + 2, branca, n=arte("RSSST\nSQVVT\nTTTTU")),
            cx(x - .4, y + 3, z - .1, x + 5.4, y + 7, z + 1, "543", rot=("x", 22.5), o=(8, y + 3, z + 1), n=tela, u=arte("6"))]


def volante(x, y, z, r=1.5):
    return disco(x, y, r, z - 1, z + .1, lambda q, t: "X" if q < .25 else "O" if int((t + 3.2) * 4 / math.pi) % 2 else "Q", "QW") + disco(x, y, r * .5, z, z + .1, LISO5, "65")


LISO5 = lambda q, t: "5"
cor_lisa = lambda c: (lambda q, t: c)


def anelh(x, z, r, R, y, h, tons="OQW"):
    return virar(anel(0, 0, r, R, 0, h, tons[0] * 3 + "\n" + tons[1] * 3, tons), "y", (0, 0, 0), (x, y, z))


def domo(x, z, r, y, tons="RSSTU"):
    f = lambda q, t: tons[0] if q > .55 and -2.6 < t < -1.2 else tons[1] if q < .75 else tons[2]
    return cily(x, z, y, y + 1.6, r, f, tons[1:4]) + cily(x, z, y + 1.6, y + 2.8, r * .72, f, tons[1:4])


def oito(x, z, r, y0, y1, lado, topo=None):
    """Prisma de oito lados em pe com as faces desenhadas por funcao (w, h) e so os lados de fora."""
    s, out = r * .4142, []
    for i, (w, d, a) in enumerate(((2 * s, 2 * r, 0), (2 * r, 2 * s, 0), (2 * s, 2 * r, 45), (2 * r, 2 * s, 45))):
        t = lado(2 * s, y1 - y0)
        f = {"n": t, "s": t} if w < d else {"e": t, "w": t}
        if topo is not None:
            f["u"] = topo(w, d)
        out.append(dict(a=(x - w / 2, y0, z - d / 2), b=(x + w / 2, y1 + .003 * i, z + d / 2), f=f, rot=("y", a) if a else None, o=(x, 8, z)))
    return out


def vidro_lado(w, h):
    """Quase invisivel no meio; reflexo na quina e um risco de brilho."""
    w, h = max(1, round(w)), max(1, round(h))
    t = np.zeros((h, w, 4), np.uint8)
    t[..., :3], t[..., 3] = (214, 246, 255), 34
    t[:, 0, 3], t[0, :, 3], t[-1, :, 3] = 150, 130, 110
    if w > 2:
        t[1:h // 2 + 1, 1, 3] = 120
    return t


def liquido_lado(w, h):
    """Branco: o renderer pinta com a cor do fluido. Mais claro no topo, com bolhas."""
    w, h = max(1, round(w)), max(1, round(h))
    return np.array([[(255,) * 3 if y == 0 else (235,) * 3 if (x * 5 + y * 7) % 17 == 0 else (int(205 - 60 * y / h),) * 3 for x in range(w)] for y in range(h)], np.uint8)


def tanque_vidro(x, z, r, y0, y1):
    return oito(x, z, r, y0, y1, vidro_lado)


def tanque_liquido(x, z, r, y0, y1):
    return oito(x, z, r, y0, y1, liquido_lado, lambda w, d: np.full((max(1, round(d)), max(1, round(w)), 3), 255, np.uint8))
