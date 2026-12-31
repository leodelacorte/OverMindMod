"""Caixa de ferramentas do estilo tek (nascido na pedreira): carcaca de aco, painel de grafite, vidro preto e luz de estado.

Uma peca e um dict com a caixa, a textura pronta de cada face e o giro. Um pixel do modelo = um pixel da textura."""
import math

import numpy as np

import pedreira_tek as T
from pedreira_tek import P, arte, cantos

P.update({"c": T.H("a8742c"), "d": T.H("c8953c"), "e": T.H("e2b75a")})                  # racao
NORMAL = {"n": (0, 0, -1), "s": (0, 0, 1), "e": (1, 0, 0), "w": (-1, 0, 0), "u": (0, 1, 0), "d": (0, -1, 0)}


def painel(w, h, luz=False, miolo="h"):
    """Face da carcaca: moldura de aco, degrau de grafite, painel escuro e (opcional) a linha de energia no meio."""
    w, h = max(1, round(w)), max(1, round(h))
    g = [["i"] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            k = min(x, y, w - 1 - x, h - 1 - y)
            g[y][x] = ("5" if y == 0 else "4" if y < h - 1 else "3") if k == 0 else "o" if k == 1 else "i" if k == 2 else miolo
    if luz and h >= 5:
        m = h // 2
        for x in range(w):
            c = abs(x - (w - 1) / 2) / (w / 2)
            for d in (-1, 1):
                g[m + d][x] = "g"
            g[m][x] = "L" if c > .92 else "M" if c > .45 else "N"
        if h >= 9:
            for x in range(w):
                c = abs(x - (w - 1) / 2)
                if c < 2:
                    g[m - 1][x] = g[m + 1][x] = "M" if c < 1 else "L"
    return arte("\n".join("".join(l) for l in g))


def cx(x0, y0, z0, x1, y1, z1, mat, rot=None, o=None, **f):
    """Como a caixa() da pedreira, mas mat pode ser 'painel' ou 'luz' (sai do tamanho da face) e o giro tem centro."""
    t = {"n": (x1 - x0, y1 - y0), "s": (x1 - x0, y1 - y0), "e": (z1 - z0, y1 - y0), "w": (z1 - z0, y1 - y0), "u": (x1 - x0, z1 - z0), "d": (x1 - x0, z1 - z0)}
    faces = {}
    for k, (w, h) in t.items():
        m = f.get(k, mat)
        if m is None:
            continue
        faces[k] = painel(w, h, m == "luz") if isinstance(m, str) and m in ("painel", "luz") else cor(m, w, h) if isinstance(m, str) and len(m) <= 3 else \
            T.reparte(arte(T.LISO[m]) if isinstance(m, str) and m in T.LISO else arte(m) if isinstance(m, str) else m, w, h)
    return dict(a=(x0, y0, z0), b=(x1, y1, z1), f=faces, rot=rot, o=o or (8, 8, 8))


def cor(letras, w, h):
    """Degrade de cima para baixo com ate tres tons."""
    h, w = max(1, round(h)), max(1, round(w))
    return np.array([[P[letras[min(len(letras) - 1, y * len(letras) // h)]]] * w for y in range(h)], np.uint8)


def disco(cx_, cy, r, z0, z1, fn, lado):
    """Prisma de oito lados deitado em z, com a face pintada pela distancia ao centro."""
    guarda, T.CY = T.CY, cy
    try:
        out = T.octo(r, z0, z1, fn, lado)
    finally:
        T.CY = guarda
    for e in out:
        e["a"] = (e["a"][0] + cx_ - 8, *e["a"][1:])
        e["b"] = (e["b"][0] + cx_ - 8, *e["b"][1:])
        e["o"] = (cx_, cy, 8)
    return out


def anel(cx_, cy, r, R, z0, z1, tom, lado):
    guarda, T.CY = T.CY, cy
    try:
        out = T.aro(r, R, z0, z1, tom, lado)
    finally:
        T.CY = guarda
    for e in out:
        e["a"] = (e["a"][0] + cx_ - 8, *e["a"][1:])
        e["b"] = (e["b"][0] + cx_ - 8, *e["b"][1:])
        e["o"] = (cx_, cy, 8)
    return out


GIROS = {"y": np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]]),       # o eixo z vira y (de pe)
         "x": np.array([[0, 0, 1], [0, 1, 0], [-1, 0, 0]])}       # o eixo z vira x (deitado de lado)


def virar(pecas, para, de, em):
    """Gira 90 graus: o ponto `de` do desenho cai em `em`. As texturas acompanham."""
    m, de, em, out = GIROS[para], np.array(de, float), np.array(em, float), []
    leva = lambda p: m @ (np.array(p, float) - de) + em
    for e in pecas:
        p, q = leva(e["a"]), leva(e["b"])
        a, b, f = tuple(np.minimum(p, q)), tuple(np.maximum(p, q)), {}
        velho, novo = cantos(e["a"], e["b"]), cantos(a, b)
        for k, t in e["f"].items():
            n = tuple(int(v) for v in m @ np.array(NORMAL[k]))
            j = next(i for i, v in NORMAL.items() if v == n)
            quina = leva(velho[k][0])
            i = int(np.argmin([np.abs(np.array(c) - quina).sum() for c in novo[j]]))
            f[j] = np.rot90(t, -i)
        rot = None
        if e["rot"]:
            v = m @ np.array({"x": (1, 0, 0), "y": (0, 1, 0), "z": (0, 0, 1)}[e["rot"][0]])
            i = int(np.argmax(np.abs(v)))
            rot = ("xyz"[i], e["rot"][1] * int(v[i]))
        out.append(dict(a=a, b=b, f=f, rot=rot, o=tuple(leva(e.get("o", (8, 8, 8))))))
    return out


def carcaca(x0, y0, z0, x1, y1, z1, luz=True, topo=None, **f):
    """O corpo de toda maquina tek: miolo de painel, quinas de aco e duas cintas. Fica dentro das medidas dadas."""
    b = [cx(x0 + .8, y0 + .6, z0 + .8, x1 - .8, y1 - .6, z1 - .8, "luz" if luz else "painel", d="escuro", u="escuro", **f)]
    for x in (x0, x1 - 2):
        for z in (z0 + .2, z1 - 2.2):
            b.append(cx(x, y0 + 1, z, x + 2, y1 - 1, z + 2, "543"))
    for y, tom in ((y0, "543"), (y1 - 1.6, "654")):
        b.append(cx(x0 + .4, y, z0, x1 - .4, y + 1.6, z1, "6677777777777766\n4555555555555554" if y > y0 else "5555555555555555\n3444444444444443",
                    u=topo if topo is not None and y > y0 else painel(x1 - x0 - .8, z1 - z0), d="escuro"))
    return b


def dentes(cx_, cy, r, z0, z1, quantos=4, passo=0, tam=2.2, fora=.9, tom="zy\nyx\nwv"):
    """Dentes de metal claro em volta de um disco: 4 ou 8, de 45 em 45 graus."""
    out = []
    for k in range(quantos):
        g = k * (360 // quantos) + passo
        base, ang = (g // 90) % 4, g % 90
        if ang > 45:
            base, ang = (base + 1) % 4, ang - 90
        t = tam / 2
        caixas = ((r - 1.6, -t, r + fora, t), (-t, r - 1.6, t, r + fora), (-r - fora, -t, -r + 1.6, t), (-t, -r - fora, t, -r + 1.6))[base]
        out.append(cx(cx_ + caixas[0], cy + caixas[1], z0, cx_ + caixas[2], cy + caixas[3], z1, tom, rot=("z", ang) if ang else None, o=(cx_, cy, 8)))
    return out


def cilx(x0, x1, y, z, r, fn, lado):
    return virar(disco(0, 0, r, x0, x1, fn, lado), "x", (0, 0, 0), (0, y, z))


def cily(x, z, y0, y1, r, fn, lado):
    return virar(disco(0, 0, r, y0, y1, fn, lado), "y", (0, 0, 0), (x, 0, z))


def mover(pecas, d):
    return [dict(e, a=tuple(p + q for p, q in zip(e["a"], d)), b=tuple(p + q for p, q in zip(e["b"], d)), o=tuple(p + q for p, q in zip(e.get("o", (8, 8, 8)), d))) for e in pecas]


def encolher(pecas, k, c=(8, 0, 8), sobe=0):
    f = lambda p: tuple(c[i] + (p[i] - c[i]) * k + (sobe if i == 1 else 0) for i in range(3))
    return [dict(e, a=f(e["a"]), b=f(e["b"]), o=f(e.get("o", (8, 8, 8)))) for e in pecas]


TAMPA = lambda q, t: "5" if q > .82 else "h" if q > .55 else "N" if q < .35 else "g"      # eixo com o miolo aceso
LISA = lambda q, t: "5" if q > .85 else "o" if q > .5 else "i"
