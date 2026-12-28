"""
Modelos em blocos da cena da Bancada Neural (so a cena de cinema; o bloco no mundo continua o de gerar_bancada_neural.py).
Coordenadas da bancada em pixels: x direita, y cima, z fundo. Mesmos nomes e mesmos pontos de apoio das pecas do bloco.
Saida: assets/modtek/cinema/bancada.bin (gzip): "nome, n vertices, dados"; vertice = pos 3f, normal 3b + material 1b, borda 1b, uv 3b.
Uso: python tools/bancada_neural/cinema.py
"""
import gzip, math, os, struct
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek", "cinema", "bancada.bin")
PINT, GUN, ACO, PRETO, ANOD, GELO, LARANJA, VERM, MESA, OURO, SILICIO, PAREDE, OLHO, PCB, BRANCO, VIDRO, ACIDO, FRIO, PELE, TELA, COBRE = range(21)
V = lambda *a: np.array(a, float)
LISO = (GELO, LARANJA, VERM, OLHO, VIDRO, ACIDO, FRIO, PELE, TELA)


class M:
    def __init__(s): s.p, s.n, s.m, s.e = [], [], [], []

    def grid(s, P, N, mat, E=None):
        """P, N: (a, b, 3). Vira triangulos."""
        P, N = np.asarray(P, float), np.asarray(N, float)
        E = np.zeros(P.shape[:2]) if E is None else np.broadcast_to(E, P.shape[:2])
        q = lambda A: np.stack([A[:-1, :-1], A[1:, :-1], A[1:, 1:], A[:-1, :-1], A[1:, 1:], A[:-1, 1:]], 2).reshape((-1,) + A.shape[2:])
        s.p.append(q(P)); s.n.append(q(N)); s.e.append(q(E)); s.m.append(np.full(len(s.p[-1]), mat))
        return s

    def add(s, o, at=(0, 0, 0)):
        for i in range(len(o.p)): s.p.append(o.p[i] + V(*at)); s.n.append(o.n[i]); s.m.append(o.m[i]); s.e.append(o.e[i])
        return s

    def rot(s, axis, deg, piv=(0, 0, 0)):
        a = math.radians(deg); c, k = math.cos(a), math.sin(a)
        R = np.array({"x": [[1, 0, 0], [0, c, -k], [0, k, c]], "y": [[c, 0, k], [0, 1, 0], [-k, 0, c]], "z": [[c, -k, 0], [k, c, 0], [0, 0, 1]]}[axis])
        o = M(); o.p = [(p - V(*piv)) @ R.T + V(*piv) for p in s.p]; o.n = [n @ R.T for n in s.n]; o.m, o.e = list(s.m), list(s.e)
        return o

    # ---------------------------------------------------------------- formas: tudo de face reta, como bloco
    def quad(s, p, n, mat, tom=0.):
        """p: 4 cantos em volta. tom: -1 escuro, 0 normal, 1 claro (a moldura de pixel das texturas do jogo)."""
        p = np.asarray(p, float); n = V(*n) / max(1e-9, np.linalg.norm(n))
        s.p.append(p[[0, 1, 2, 0, 2, 3]]); s.n.append(np.repeat(n[None], 6, 0)); s.m.append(np.full(6, mat)); s.e.append(np.full(6, .5 + tom * .5))
        return s

    def face(s, p, n, mat, lados):
        """Face com moldura de 1 pixel (meio pixel nas pecas pequenas). p: baixo-esq, baixo-dir, cima-dir, cima-esq; lados: tom esq, dir, baixo, cima."""
        p = [V(*q) for q in p]; w, h = np.linalg.norm(p[1] - p[0]), np.linalg.norm(p[3] - p[0]); m = min(w, h); t = 1. if m >= 5 else .5 if m >= 1.6 else 0
        if t == 0 or mat in LISO: return s.quad(p, n, mat)
        at = lambda u, v: (p[0] * (1 - u) + p[1] * u) * (1 - v) + (p[3] * (1 - u) + p[2] * u) * v
        U, W = (0, t / w, 1 - t / w, 1), (0, t / h, 1 - t / h, 1)
        for a in range(3):
            for b in range(3):
                q = lados[3] if b == 2 else lados[2] if b == 0 else lados[0] if a == 0 else lados[1] if a == 2 else 0
                s.quad([at(U[a], W[b]), at(U[a + 1], W[b]), at(U[a + 1], W[b + 1]), at(U[a], W[b + 1])], n, mat, q)
        return s

    def box(s, a, b, mat, r=0, k=0):
        (x0, y0, z0), (x1, y1, z1) = np.minimum(a, b).astype(float), np.maximum(a, b).astype(float); L = (.15, -.35, -.7, .75)
        s.face([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], (0, 0, -1), mat, L).face([(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], (0, 0, 1), mat, L)
        s.face([(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], (-1, 0, 0), mat, L).face([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], (1, 0, 0), mat, L)
        return s.face([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, 1, 0), mat, (.4, .4, .75, .4)).quad([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (0, -1, 0), mat, -.4)

    def lathe(s, prof, mat, o=(0, 0, 0), axis=(0, 1, 0), seg=0, bev=0, arc=None):
        """Roda de bloco: 4 lados se for fina, 8 se for larga."""
        pr = [V(*q) for q in prof]; big = max(q[0] for q in pr); n = 4 if big < 1.36 else 8
        area = sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(pr, pr[1:] + pr[:1])); fl = 1 if area >= 0 else -1
        A = V(*axis); A = A / np.linalg.norm(A); X = np.cross(A, V(0, 0, 1) if abs(A[2]) < .9 else V(1, 0, 0)); X /= np.linalg.norm(X); Y = np.cross(A, X)
        k = 1.2 if n == 4 else 1; ring = [(X * math.cos(t) + Y * math.sin(t)) * k for t in (math.radians(360 / n * (i + .5)) for i in range(n + 1))]
        P = lambda q, i: V(*o) + ring[i] * q[0] + A * q[1]
        for a, b in zip(pr, pr[1:]):
            d = b - a; l = np.linalg.norm(d)
            if l < 1e-6: continue
            nr, na = d[1] / l * fl, -d[0] / l * fl; side = abs(nr) > .3 and l > 2.2 and max(a[0], b[0]) > 1
            for i in range(n):
                R = ring[i] + ring[i + 1]; R = R / np.linalg.norm(R); N = R * nr + A * na
                if side: lo, hi = (a, b) if a[1] < b[1] else (b, a); s.face([P(lo, i), P(lo, i + 1), P(hi, i + 1), P(hi, i)], N, mat, (0, 0, -.6, .7))
                else: s.quad([P(a, i), P(a, i + 1), P(b, i + 1), P(b, i)], N, mat, .3 if na > .7 else 0)
        return s

    def cyl(s, a, b, r, mat, seg=0, bev=0, r2=None):
        a, b = V(*a), V(*b); L = np.linalg.norm(b - a); return s.lathe([(0, 0), (r, 0), (r if r2 is None else r2, L), (0, L)], mat, a, b - a)

    def tube(s, pts, r, mat, seg=0, sub=0):
        """Mangueira de trechos retos e secao quadrada."""
        c = [V(*q) for q in pts]; r = max(r, .2)
        for a, b in zip(c, c[1:]):
            T = (b - a) / np.linalg.norm(b - a); X = np.cross(T, V(0, 1, 0) if abs(T[1]) < .9 else V(1, 0, 0)); X /= np.linalg.norm(X); Y = np.cross(X, T); a2, b2 = a - T * r * .5, b + T * r * .5
            k = [X * r + Y * r, -X * r + Y * r, -X * r - Y * r, X * r - Y * r]
            for i in range(4): q, w = k[i], k[(i + 1) % 4]; s.quad([a2 + q, a2 + w, b2 + w, b2 + q], q + w, mat, .4 if (q + w)[1] > 0 else -.2)
            for e, d in ((a2, -T), (b2, T)): s.quad([e + q for q in k], d, mat)
        return s

    def torus(s, c, R, r, mat, axis=(0, 1, 0), seg=0, sec=0):
        r = max(r, .16); return s.lathe([(R - r, -r), (R + r, -r), (R + r, r), (R - r, r), (R - r, -r)], mat, c, axis)

    def screw(s, c, axis=(0, 0, -1), r=.3):
        if r < .28: return s
        a = V(*axis); a = a / np.linalg.norm(a); X = np.cross(a, V(0, 1, 0) if abs(a[1]) < .9 else V(1, 0, 0)); X /= np.linalg.norm(X); Y = np.cross(a, X); o = V(*c) + a * .06
        return s.quad([o + X * .5 + Y * .5, o - X * .5 + Y * .5, o - X * .5 - Y * .5, o + X * .5 - Y * .5], a, ACO)

    def painel(s, c, R, lat, lon, mat, th=.8, bev=0):
        """Placa reta da carcaca, com espessura."""
        def P(a, o, r): a, o = math.radians(a), math.radians(o); return V(*c) + r * V(math.cos(a) * math.cos(o), math.sin(a), math.cos(a) * math.sin(o))
        q = [(lat[0], lon[0]), (lat[0], lon[1]), (lat[1], lon[1]), (lat[1], lon[0])]; F, B = [P(*k, R) for k in q], [P(*k, R - th) for k in q]
        n = sum(F) / 4 - V(*c); n = np.cross(F[1] - F[0], F[3] - F[0]) * 1.; n = n if n @ (sum(F) / 4 - V(*c)) > 0 else -n
        s.face(F, n, mat, (.2, -.3, -.7, .8)).quad(B, -n, PRETO)
        for i in range(4): e = (F[i] + F[(i + 1) % 4]) / 2 - sum(F) / 4; s.quad([F[i], F[(i + 1) % 4], B[(i + 1) % 4], B[i]], e, mat, -.5)
        return s


X0, X1 = -16, 48
CORE = (16, 23, 6)


def fixo():
    m = M()
    for x in (-15, 43):                                                        # pes
        m.box((x, 0, 1), (x + 4, 12, 15), PINT, .5).box((x - .5, 0, .5), (x + 4.5, 1.4, 15.5), GUN, .3)
    m.box((-11, 1, 9), (43, 11, 14.5), GUN, .3)
    m.box((-16.4, 11.8, -1.6), (48.4, 13.85, 17), ACO, .5, 4)                    # tampo
    m.box((-14.6, 13.7, .1), (46.6, 14.12, 13), MESA, .2)
    m.box((-16, 12.5, -1.75), (48, 12.8, -1.5), GELO, .08)                       # fio de luz na borda
    for x in range(-14, 48, 6): m.screw((x, 13.2, -1.6))
    for x in (-15.4, 47.4):
        for z in (.5, 6.5, 12.5): m.screw((x, 13.85, z), (0, 1, 0), .35)
    m.box((-16, 13.8, 14), (48, 32, 17), PINT, .4)                               # painel do fundo
    for a, b in ((-15, -3), (-1.6, 5.6), (26.4, 37.6), (38.6, 47)): m.box((a, 15, 13.72), (b, 31, 14.3), GUN, .28)
    for x in (-14.3, -3.7, -.9, 4.9, 27.1, 36.9, 39.3, 46.3):
        for y in (15.7, 30.3): m.screw((x, y, 13.75))
    for y in range(17, 30, 2): m.box((-13, y, 13.55), (-5, y + .7, 13.9), PRETO, .2)          # grelha
    m.box((-16.4, 32, 13.4), (48.4, 33.2, 17.4), ACO, .4)
    m.box((6.6, 17.1, 12.9), (25.4, 30.1, 14.4), PRETO, .5, 4).box((7.2, 17.7, 12.93), (24.8, 29.5, 13.2), TELA, .1)          # monitor
    for x in (-14, 45):
        m.box((x, 13.8, 10.5), (x + 2, 37, 13), GUN, .3).box((x - .5, 34.4, 9.9), (x + 2.5, 37.4, 13.6), ANOD, .4)
    m.cyl((-13, 35.8, 11.6), (46, 35.8, 11.6), .75, ACO).cyl((-13, 33.7, 11.6), (46, 33.7, 11.6), .35, COBRE)
    # prato da lamina
    m.lathe([(4.7, 14), (4.7, 14.5), (4.2, 14.7), (3.9, 15), (1.2, 15), (1.1, 14.9), (0, 14.9)], GUN, (3, 0, 6), seg=72).torus((3, 14.66, 6), 4.42, .13, ANOD)
    for i in range(8):
        a = i * math.pi / 4 + .39; m.screw((3 + 4.45 * math.cos(a), 14.5, 6 + 4.45 * math.sin(a)), (0, 1, 0), .2)
    # tanque
    x0, x1, z0, z1 = -13, -3, 2.4, 10.6
    m.box((x0, 14, z0), (x1, 14.95, z1), GUN, .3)
    for x in (x0, x1 - .5):
        for z in (z0, z1 - .5): m.box((x, 14.8, z), (x + .5, 21, z + .5), ACO, .15)
    for a, b in (((x0, 20.7, z0), (x1, 21.2, z0 + .5)), ((x0, 20.7, z1 - .5), (x1, 21.2, z1)), ((x0, 20.7, z0), (x0 + .5, 21.2, z1)), ((x1 - .5, 20.7, z0), (x1, 21.2, z1))): m.box(a, b, ACO, .15)
    # pedestal do Nucleo
    m.lathe([(6.8, 14), (6.8, 14.6), (6.3, 14.9), (5.9, 15.3), (3, 15.3), (2.8, 15.1), (0, 15.1)], GUN, (16, 0, 6), seg=80).torus((16, 14.8, 6), 6.52, .14, ANOD).torus((16, 15.3, 6), 4.6, .1, GELO)
    # estacao de solda, bobina e suporte
    m.box((28.5, 14, 7), (33.5, 18.4, 12), PINT, .5, 4).box((29.2, 16, 6.8), (31.6, 17.6, 7.2), LARANJA, .1).lathe([(.6, 0), (.6, .5), (.5, .65), (0, .65)], ANOD, (32.6, 16.7, 7), (0, 0, -1), 24)
    m.lathe([(1.9, 0), (1.9, .4), (.9, .4), (.9, 2.4), (1.9, 2.4), (1.9, 2.8), (.45, 2.8), (.45, 0)], BRANCO, (30.6, 16.2, 3.1), (0, 0, 1), 40, .08)
    # garrafa de reserva e mangueira
    m.lathe([(1.9, 14), (1.9, 15), (1.7, 15.1), (0, 15.1)], GUN, (37.4, 0, 10)).lathe([(1.8, 21), (1.8, 21.7), (.8, 22.6), (.7, 23.4), (0, 23.4)], ACO, (37.4, 0, 10))
    m.tube([(37.4, 23.3, 10), (36.4, 25.6, 10.8), (31, 25.8, 12), (26.6, 22, 12.2), (24, 17, 10), (21.6, 15.4, 8)], .38, PRETO)
    # caixa das alavancas
    m.box((40, 14, 2), (47, 17, 12), PINT, .5, 4).box((39.6, 14, 1.6), (47.4, 14.7, 12.4), GUN, .25)
    for i in range(3):
        x = 41.3 + i * 2.2; m.box((x - .45, 16.9, 3.2), (x + .45, 17.06, 10.8), PRETO, .05).box((x - .62, 16.85, 3), (x + .62, 17.02, 11), ACO, .05)
    m.lathe([(2.5, 0), (2.5, .9), (2.2, 1.15), (1.95, 1.15), (1.95, .85), (0, .85)], ACO, (43.5, 24, 13.6), (0, 0, -1), 64).lathe([(1.95, .88), (0, .88)], PRETO, (43.5, 24, 13.6), (0, 0, -1), 48)
    for x, k in ((28.5, VERM), (30.8, GELO), (33.1, LARANJA)):                                   # ferramentas penduradas
        m.cyl((x, 29.4, 13), (x, 26.6, 13), .42, PRETO).cyl((x, 26.7, 13), (x, 26.2, 13), .3, ACO).cyl((x, 26.2, 13), (x, 25.5, 13), .14, k)
    m.box((11, 32.7, 9.4), (21, 33.6, 12.6), GUN, .25)
    # miudezas de quem trabalha
    for i, (x, z) in enumerate(((25.4, 2.2), (26.1, 3), (25.1, 3.4), (26.6, 1.8), (9.5, 11.6), (10.4, 11.9))): m.lathe([(.32, 0), (.32, .2), (0, .24)], ACO if i % 2 else COBRE, (x, 14.12, z), seg=6, bev=.04)
    m.box((23.4, 14.1, 9.3), (26.6, 14.7, 12.3), PCB, .08)
    for i in range(4): m.box((23.8 + i * .7, 14.7, 9.8), (24.2 + i * .7, 15.1, 11.8), PRETO if i % 2 else OURO, .06)
    m.tube([(-14, 14.3, 12), (-9, 14.35, 12.4), (0, 14.35, 12.2), (6, 14.35, 12.7), (12, 14.3, 13)], .25, PRETO).tube([(-14, 14.3, 11.5), (-6, 14.32, 11.7), (4, 14.3, 11.9), (9, 14.3, 13)], .17, COBRE)
    return m


def nucleo(lados):
    m = M()
    for i in lados:
        a = i * 45
        for lat, mat, g in (((-21, 21), PINT, 0), ((23.4, 58), GUN, 1), ((-58, -23.4), GUN, 1)):
            m.painel(CORE, 7, lat, (a - 21.2, a + 21.2), mat)
        if i != 6:                                                                       # faixa de luz no meio da placa
            O = math.radians(a); T = V(-math.sin(O), 0, math.cos(O)); n = V(math.cos(O), 0, math.sin(O)); c = V(*CORE) + n * 6.12
            m.quad([c - T * 1.5 - V(0, .25, 0), c + T * 1.5 - V(0, .25, 0), c + T * 1.5 + V(0, .25, 0), c - T * 1.5 + V(0, .25, 0)], n, LARANJA)
    return m


def anel(y):
    m = M(); r = math.sqrt(49 - (y - 23) ** 2); m.lathe([(r - 1.1, y - .42), (r + .12, y - .42), (r + .12, y + .42), (r - 1.1, y + .42), (r - 1.1, y - .42)], ANOD, (16, 0, 6), seg=80, bev=.14)
    for i in range(16):
        a = i * math.pi / 8; m.screw((16 + (r + .1) * math.cos(a), y, 6 + (r + .1) * math.sin(a)), (math.cos(a), 0, math.sin(a)), .2)
    return m


def ferramenta(q):
    m = M(); c = lambda a, b, r, k, r2=None: m.cyl((0, a, 0), (0, b, 0), r, k, 28, .08, r2)
    if q == "pinca":
        for s in (-1, 1): m.tube([(s * .08, 0, 0), (s * .42, 1.4, 0), (s * .55, 3.4, 0), (s * .2, 5.6, 0), (0, 6.6, 0)], .15, ACO, 10)
        c(5.8, 7, .32, ANOD); return m
    if q == "garrafa":
        m.lathe([(.28, 0), (.36, 0), (.42, 1), (1.3, 1.9), (1.35, 2.3)], ACO, bev=.1).lathe([(1.3, 2.2), (1.3, 5.4)], FRIO).torus((0, 2.35, 0), 1.32, .14, ANOD).torus((0, 5.3, 0), 1.32, .16, ANOD).lathe([(1.35, 5.3), (1.35, 5.9), (1, 6.3), (0, 6.3)], ACO); return m
    k = {"laser": VERM, "caneta": GELO, "ferro": LARANJA}[q]
    c(0, .75, .05, k, .15); c(.75, 2, .16, COBRE if q == "ferro" else ACO, .34)
    m.lathe([(.34, 2), (.5, 2.2), (.52, 3), (.46, 3.4), (.46, 5.4), (.54, 5.8), (.54, 6.6), (0, 6.7)], PRETO, bev=.08, seg=32)
    for i in range(6): m.torus((0, 3.45 + i * .32, 0), .47, .055, GUN, seg=28, sec=8)
    m.torus((0, 6, 0), .54, .06, k, seg=32, sec=8).torus((0, 2.1, 0), .42, .09, ACO, seg=32, sec=8)
    if q == "ferro": m.torus((0, 2, 0), .6, .16, ACO, seg=32)
    return m


def pecas():
    P = {"fixo": fixo()}
    c = M(); c.box((.6, 32.6, 8.8), (5.4, 37, 13.2), PINT, .5).box((1.8, 31.2, -1), (4.2, 32.7, 9), ACO, .3).box((1.5, 32.8, 8.6), (4.5, 33.5, 9), GELO, .1); P["carro"] = c
    c = M(); c.box((1.2, 30.4, 4), (4.8, 33.8, 8), GUN, .5).lathe([(1.25, 30.5), (1.25, 27.6), (1.7, 27.4), (1.7, 26), (.75, 24.5), (.45, 24.2), (0, 24.2)], ACO, (3, 0, 6)).torus((3, 27.5, 6), 1.55, .16, ANOD).lathe([(.42, 24.25), (.42, 24.05), (0, 24.05)], VERM, (3, 0, 6)); P["bico"] = c
    b = M(); b.lathe([(3.4, 15.3), (3.4, 16), (2.4, 16.5), (1.25, 16.7), (1.1, 20.3), (0, 20.3)], ACO, (16, 0, 6)).add(anel(19.6)); b.lathe([(5.2, 16.6), (5.6, 16.6), (6.05, 19.4), (5.7, 19.4), (5.2, 16.6)], GUN, (16, 0, 6), seg=80); b.lathe([(5.3, 16.5), (0, 16.5)], GUN, (16, 0, 6)); P["nucleo_base"] = b
    P["nucleo_topo"] = anel(26.4).add(M().lathe([(3.5, 28.6), (3.7, 29), (3.3, 29.6), (1.4, 30.1), (1.2, 30.6), (0, 30.6)], ANOD, (16, 0, 6)))
    for n, l in (("dir", (0, 1)), ("esq", (3, 4)), ("fundo", (2,)), ("frente", (5, 6, 7))): P["nucleo_" + n] = nucleo(l)
    k = M(); k.box((13.6, 0, 3.6), (18.4, .4, 8.4), PCB, .12).box((14.7, .4, 4.7), (17.3, 1.05, 7.3), ACO, .15).box((15.3, 1.0, 5.3), (16.7, 1.22, 6.7), GELO, .06)
    for dx in (-1.95, 1.95):
        for i in range(5): k.box((16 + dx - .22, .4, 4 + i * .85), (16 + dx + .22, .78, 4.55 + i * .85), PRETO, .06)
    for i in range(7): k.box((14.3 + i * .53, .1, 3.45), (14.6 + i * .53, .34, 3.8), OURO, .04)
    P["cerebro"] = k
    P["olho"] = M().quad([(-3.4, -3.4, -2.6), (3.4, -3.4, -2.6), (3.4, 3.4, -2.6), (-3.4, 3.4, -2.6)], (0, 0, -1), OLHO)      # tela de pixels; o desenho da iris esta em cena.fsh
    o = M()
    for x in (-4.5, 3.5): o.box((x, -4.5, -3.2), (x + 1, 4.5, 1), GUN)
    for y in (-4.5, 3.5): o.box((-3.5, y, -3.2), (3.5, y + 1, 1), GUN)
    o.box((-3.5, -3.5, -2.4), (3.5, 3.5, 1), PRETO)
    for x in (-4.5, 3.5):
        for y in (-4.5, 3.5): o.box((x, y, -3.4), (x + 1, y + 1, -3.2), ANOD)
    P["olho_aro"] = o
    P["palpebra"] = M().box((-3.5, -3.5, -3), (3.5, 0, -2.65), PINT).box((-3.5, -.5, -3.1), (3.5, 0, -3), ANOD)      # y -3.5 = borda; encolhe para abrir
    a = M(); a.cyl((0, -1.4, 0), (0, 4, 0), .28, ACO).lathe([(.4, -.9), (.85, -.7), (.95, 0), (.85, .7), (.4, .9), (0, .9)], VERM, (0, 4.1, 0), seg=32); P["alavanca"] = a
    P["lamina"] = M().lathe([(3.3, 0), (3.3, .35), (0, .35)], SILICIO, seg=8, bev=.05); 
    P["bolacha"] = M().lathe([(4, 0), (4, .33), (0, .33)], SILICIO, seg=96, bev=.06)
    s = M(); s.box((-4, 0, -4), (4, .5, 4), PRETO, .15)
    for x in (-4.6, 4):
        for z in (-2.4, 0, 2.4): s.box((x, 0, z - .45), (x + .6, .7, z + .45), OURO, .1)
    P["soquete"] = s
    P["ponto"] = M().box((-.5, 0, -.5), (.5, 1, .5), BRANCO, .16, 2); P["disco"] = M().lathe([(.5, 0), (.5, 1), (0, 1)], BRANCO, seg=24, bev=.12); P["gota"] = M().box((-.5, -.5, -.5), (.5, .5, .5), BRANCO)
    P["lampada"] = M().box((11.4, 32.3, 9.8), (20.6, 32.75, 12.2), BRANCO, .12)
    for f in ("laser", "caneta", "ferro", "pinca", "garrafa"): P[f] = ferramenta(f)
    P["plugue"] = M().cyl((0, -.35, 0), (0, .25, 0), .28, OURO).lathe([(.5, .2), (.56, .4), (.56, 1.3), (.36, 1.7), (0, 1.7)], BRANCO)
    v = M(); g = .1                                                                 # vidro: 4 paredes finas
    for a, b in (((-12.7, 15, 2.55), (-3.3, 20.8, 2.75)), ((-12.7, 15, 10.25), (-3.3, 20.8, 10.45)), ((-12.85, 15, 2.8), (-12.65, 20.8, 10.2)), ((-3.35, 15, 2.8), (-3.15, 20.8, 10.2))): v.box(a, b, VIDRO, .06, 1)
    P["vidro"] = v
    P["acido"] = M().box((-12.6, 15, 2.8), (-3.4, 16, 10.2), ACIDO, .02, 1); P["frio"] = M().lathe([(5.25, 0), (5.25, 1), (0, 1)], FRIO, (16, 0, 6), bev=.03, seg=64); P["reserva"] = M().lathe([(1.6, 15), (1.6, 21)], FRIO, (37.4, 0, 10))
    return P


def main():
    P = pecas(); tot = 0; raw = struct.pack(">i", len(P))
    for n, m in P.items():
        p, nn, e, k = np.concatenate(m.p), np.concatenate(m.n), np.concatenate(m.e), np.concatenate(m.m)
        nn = nn / np.maximum(1e-9, np.linalg.norm(nn, axis=1, keepdims=True))
        a = np.zeros(len(p), dtype=[("p", "<f4", 3), ("n", "i1", 3), ("m", "u1"), ("e", "u1"), ("x", "u1", 3)])
        a["p"], a["n"], a["m"], a["e"] = p, np.round(nn * 127), k, np.clip(e * 255, 0, 255)
        b = a.tobytes(); tot += len(p); raw += struct.pack(">H", len(n)) + n.encode() + struct.pack(">i", len(p)) + b
    with open(OUT, "wb") as f: f.write(gzip.compress(raw, 9, mtime=0))
    print(len(P), "pecas,", tot, "vertices,", os.path.getsize(OUT) // 1024, "KB")


if __name__ == "__main__":
    main()
