"""
A Bancada Neural do mundo e do inventario com os MESMOS modelos da cena de cinema (cinema.py), textura de pixel e luz gravada.
Substitui a saida de gerar_bancada_neural.py. Uso: python tools/leve.py python tools/bancada_neural/mundo.py
"""
import json, os, sys
AQUI = os.path.dirname(os.path.abspath(__file__)); sys.path[:0] = [AQUI, os.path.join(AQUI, "..", "acabamento")]
import luz, cinema as c  # noqa
import numpy as np
from PIL import Image
A = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek")
F = 1.15                                                                        # a textura guarda o tom claro; o vertice escurece
COR = {c.PINT: (80, 86, 98), c.GUN: (112, 118, 130), c.ACO: (150, 156, 168), c.PRETO: (38, 40, 48), c.ANOD: (40, 132, 154), c.GELO: (190, 240, 255), c.LARANJA: (255, 160, 60), c.VERM: (206, 44, 38), c.MESA: (46, 58, 92),
       c.OURO: (246, 196, 74), c.SILICIO: (70, 66, 136), c.PAREDE: (60, 62, 70), c.OLHO: (255, 190, 70), c.PCB: (34, 122, 92), c.BRANCO: (222, 222, 222), c.VIDRO: (190, 230, 240, 40), c.ACIDO: (96, 206, 60, 176), c.FRIO: (66, 186, 236, 190),
       c.PELE: (200, 150, 120), c.TELA: (14, 16, 22), c.COBRE: (212, 122, 74)}
ACESO = (c.GELO, c.LARANJA, c.OLHO)
PAD, TAM = 2, 128


def atlas():
    im = np.zeros((TAM, TAM, 4)); rng = np.random.default_rng(5)
    for m, q in COR.items():
        t = np.zeros((16, 16, 4)); t[..., :3] = q[:3]; t[..., 3] = q[3] if len(q) > 3 else 255
        if m not in ACESO and m not in (c.BRANCO, c.TELA, c.VIDRO):
            r = rng.random((16, 16)); t[..., :3] *= (1 + .06 * (r > .82) - .06 * (r < .18))[..., None]
        if m == c.MESA: t[::4, :, :3] = t[:, ::4, :3] = (66, 86, 130)
        if m == c.SILICIO:
            y, x = np.mgrid[:16, :16]; t[..., :3] = np.array([70, 66, 136]) + np.sin((x + y) * .39)[..., None] * [22, 8, -10]; t[(x + y) % 2 == 0, :3] *= .92
        if m not in ACESO: t[..., :3] *= F
        X, Y = PAD + m % 6 * 20, PAD + m // 6 * 20; im[Y - PAD:Y + 16 + PAD, X - PAD:X + 16 + PAD] = np.pad(t, ((PAD, PAD), (PAD, PAD), (0, 0)), "edge")
    Image.fromarray(np.clip(im, 0, 255).astype("uint8"), "RGBA").save(os.path.join(A, "textures", "block", "neural_bench.png"))


def quadros(m, solto):
    """Malha da cena -> faces cortadas na grade de 16, com uv de 1 pixel por pixel. Devolve faces e o tom de cada uma."""
    out, tons = [], []
    for p, n, e, k in zip(m.p, m.n, m.e, m.m):
        for i in range(0, len(p), 6):
            P = np.array(p[[i, i + 1, i + 2, i + 5]] if len(p) == 6 else p[i:i + 6][[0, 1, 2, 5]], float); mat, tom = int(k[i]), float(e[i]) * 2 - 1
            a, b = P[1] - P[0], P[3] - P[0]; la, lb = np.linalg.norm(a), np.linalg.norm(b); w = np.linalg.norm(P[2] - P[3])
            if max(la, w) < 1e-6 or lb < 1e-6: continue
            def eixo(v, l):
                i = int(np.argmax(np.abs(v))); return (P[0][i], np.sign(v[i])) if l > 1e-6 and abs(v[i]) / l > .999 else (0., 1.)
            (a0, sa), (b0, sb) = eixo(a, la), eixo(b, lb); L = max(la, w)
            def cortes(o, s, l): q = sorted({0., 1.} | {(g - o) * s / l for g in range(-64, 81, 16) if 1e-4 < (g - o) * s / l < 1 - 1e-4}); return list(zip(q, q[1:]))
            X, Y = PAD + mat % 6 * 20, PAD + mat // 6 * 20
            for s0, s1 in cortes(a0, sa, L):
                for t0, t1 in cortes(b0, sb, lb):
                    g = lambda s, t: (P[0] * (1 - s) + P[1] * s) * (1 - t) + (P[3] * (1 - s) + P[2] * s) * t
                    def uv(o, s, l, x0, x1):
                        u0, u1 = o + s * l * x0, o + s * l * x1; k = 16 * np.floor(min(u0, u1) / 16 + 1e-5); return np.clip([u0 - k, u1 - k], 0, 16)
                    U, W = uv(a0, sa, L, s0, s1), uv(b0, sb, lb, t0, t1); q = np.array([g(s0, t0), g(s1, t0), g(s1, t1), g(s0, t1)]); T = np.array([(U[0], W[0]), (U[1], W[0]), (U[1], W[1]), (U[0], W[1])])
                    q = np.stack([(8 if solto else 16) - q[:, 0], q[:, 1], q[:, 2] + (8 if solto else 0)], 1); N = np.array(n[i]) * [-1, 1, 1]
                    if luz.normal(q) @ N < 0: q, T = q[::-1], T[::-1]
                    out.append((q, (T + [X, Y]) / TAM, "0|glow" if mat in ACESO else "0")); tons.append((1.15 if tom > 0 else 1) and (1 + tom * .20 if tom > 0 else 1 + tom * .34) / F)
    return out, tons


def main():
    atlas(); P = c.pecas(); M = c.M; Z = 1.6
    P["olho_fundo"] = M().add(P.pop("olho_aro"), (16, 23, Z)); P.pop("olho")
    P["olho_aro"] = M()
    for y in (-3.5, 3.34): P["olho_aro"].box((12.5, 23 + y, Z - 2.62), (19.5, 23.16 + y, Z - 2.4), c.LARANJA)
    o = M()
    for x in np.arange(-3, 3, .5):
        for y in np.arange(-3, 3, .5):
            u, v = abs(x + .25), abs(y + .25); r = max(u, v, (u + v) * .72)
            if 2.1 < r < 2.7 or r <= 1.6: a = (16 + x, 23 + y, Z - 2.6); o.quad([a, (a[0] + .5, a[1], a[2]), (a[0] + .5, a[1] + .5, a[2]), (a[0], a[1] + .5, a[2])], (0, 0, -1), c.BRANCO if u < .5 and v < 1.5 else c.LARANJA if r > 2 else c.OLHO)
    P["olho_iris"] = o; P["palpebra"] = M().box((12.5, 0, Z - 3), (19.5, 3.8, Z - 2.65), c.PINT).box((12.5, 0, Z - 3.1), (19.5, .5, Z - 3), c.ANOD)
    solto = {"alavanca", "lamina", "bolacha", "soquete", "ponto", "plugue", "laser", "caneta", "ferro", "pinca", "garrafa"}; fora = {"disco", "gota"}
    icone = ["fixo", "carro", "bico", "nucleo_base", "nucleo_topo", "nucleo_dir", "nucleo_esq", "nucleo_fundo", "nucleo_frente", "olho_fundo", "olho_iris", "vidro", "reserva"]
    Q = {n: quadros(m, n in solto) for n, m in P.items() if n not in fora}; tudo = [f for n in icone if n not in ("vidro", "reserva") for f in Q[n][0]]; casa = Q["fixo"][0]; tot = 0
    def cria(pasta, n, tapa):
        faces, tons = Q[n]; claro = n in ("vidro", "acido", "frio", "reserva"); F2, t2 = [], []
        for f, t in zip(faces, tons): r = [f] if claro else luz.picar([f]); F2 += r; t2 += [t] * len(r)
        C = [np.ones((4, 3)) / 1.0 for _ in F2] if claro or n == "ponto" else luz.assar(F2, tapa)
        C = [None if k is None else np.clip(k * (1 if claro else t), 0, 1) for k, t in zip(C, t2)]
        return luz.gravar(f"{pasta}/neural_bench_{n}.obj", F2, C, "Bancada Neural")
    j = lambda p, n: {"loader": "forge:obj", "model": f"modtek:models/{p}/neural_bench_{n}.obj", "flip_v": True, "automatic_culling": False, "shade_quads": True, "emissive_ambient": True,
                      "render_type": "minecraft:translucent" if n in ("vidro", "acido", "frio", "reserva") else "minecraft:cutout", "textures": {"0": "modtek:block/neural_bench", "particle": "modtek:block/neural_bench"}}
    for n in Q:
        if not Q[n][0]: continue
        tot += cria("block", n, Q[n][0] + (casa if n in ("nucleo_base", "carro", "bico") else [])); luz.salvar(f"block/neural_bench_{n}.json", j("block", n))
    for n in icone: cria("item", n, tudo)
    luz.salvar("block/neural_bench.json", j("block", "fixo"))
    f = os.path.join(A, "models", "item", "neural_bench.json"); it = json.load(open(f, encoding="utf-8")); it["children"] = {n: j("item", n) for n in icone}; luz.salvar("item/neural_bench.json", it)
    print(len(Q), "pecas,", tot, "faces")


if __name__ == "__main__": main()
