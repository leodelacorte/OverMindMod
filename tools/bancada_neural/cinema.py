"""
Malhas da cena de cinema da Bancada Neural. Quem desenha e grava tudo e tools/fabrica/neural_tek.py; aqui ficam as formas e o arquivo.
Coordenadas da bancada em pixels: x direita, y cima, z fundo.
Saida: assets/modtek/cinema/bancada.bin (gzip): "nome, n vertices, dados"; vertice = pos 3f, normal 3b + material 1b, borda 1b, uv 3b.
Material TEK e TEK_LUZ: borda e uv guardam a cor do pixel (r, g, b), sem textura.
"""
import gzip, math, os, struct
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek", "cinema", "bancada.bin")
PINT, GUN, ACO, PRETO, ANOD, GELO, LARANJA, VERM, MESA, OURO, SILICIO, PAREDE, OLHO, PCB, BRANCO, VIDRO, ACIDO, FRIO, PELE, TELA, COBRE, TEK, TEK_LUZ = range(23)
V = lambda *a: np.array(a, float)
LISO = (GELO, LARANJA, VERM, OLHO, VIDRO, ACIDO, FRIO, PELE, TELA)


class M:
    def __init__(s): s.p, s.n, s.m, s.e, s.gb = [], [], [], [], {}

    def cor(s, p, n, rgb, luz=False):
        """Retangulo de uma cor so, como sai do desenho."""
        p = np.asarray(p, float); s.gb[len(s.p)] = rgb[1:]
        s.p.append(p[[0, 1, 2, 0, 2, 3]]); s.n.append(np.repeat(V(*n)[None], 6, 0)); s.m.append(np.full(6, TEK_LUZ if luz else TEK)); s.e.append(np.full(6, rgb[0] / 255)); return s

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


def basicas():
    """Formas brancas que o jogo pinta e estica (caixinha, disco, gota) e as pecas de material proprio: silicio, liquidos e vidro."""
    P = {"ponto": M().box((-.5, 0, -.5), (.5, 1, .5), BRANCO), "disco": M().lathe([(.5, 0), (.5, 1), (0, 1)], BRANCO), "gota": M().box((-.5, -.5, -.5), (.5, .5, .5), BRANCO)}
    P["lamina"], P["bolacha"] = M().lathe([(3.3, 0), (3.3, .35), (0, .35)], SILICIO), M().lathe([(4, 0), (4, .33), (0, .33)], SILICIO)
    P["lampada"] = M().box((11.4, 32.2, 9.9), (20.6, 32.6, 12.3), BRANCO)
    P["acido"], P["frio"] = M().box((-12.4, 15, 3), (-3.6, 16, 10), ACIDO), M().lathe([(4.7, 0), (4.7, 1), (0, 1)], FRIO, (16, 0, 6))
    P["reserva"] = M().lathe([(1.7, 15), (1.7, 21)], FRIO, (37.4, 0, 10))
    return P


def gravar(P):
    tot = 0; raw = struct.pack(">i", len(P))
    for n, m in P.items():
        p, nn, e, k = np.concatenate(m.p), np.concatenate(m.n), np.concatenate(m.e), np.concatenate(m.m)
        nn = nn / np.maximum(1e-9, np.linalg.norm(nn, axis=1, keepdims=True))
        a = np.zeros(len(p), dtype=[("p", "<f4", 3), ("n", "i1", 3), ("m", "u1"), ("e", "u1"), ("x", "u1", 3)])
        a["p"], a["n"], a["m"], a["e"] = p, np.round(nn * 127), k, np.clip(np.round(e * 255), 0, 255)
        i = np.cumsum([0] + [len(q) for q in m.p])
        for k2, gb in m.gb.items(): a["x"][i[k2]:i[k2 + 1], :2] = gb
        b = a.tobytes(); tot += len(p); raw += struct.pack(">H", len(n)) + n.encode() + struct.pack(">i", len(p)) + b
    with open(OUT, "wb") as f: f.write(gzip.compress(raw, 9, mtime=0))
    print(len(P), "pecas,", tot, "vertices,", os.path.getsize(OUT) // 1024, "KB")

