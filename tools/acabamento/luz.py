"""
Forno de luz: grava sombra macia (cantos, vaos, peso no chao) na cor dos vertices de TODOS os modelos 3D do mod, blocos e itens.
Nao pesa no jogo: a luz ja vai pronta no modelo. Modelos de cubos (JSON "elements") viram malha OBJ com a mesma textura.

  python tools/acabamento/luz.py [filtro]     assa tudo, ou so os modelos cujo nome contem o filtro
  python tools/acabamento/luz.py --faltam     so os que ainda nao tem luz
  python tools/acabamento/luz.py --desfazer   devolve os modelos como sairam dos geradores

Rodar SEMPRE por ultimo, depois de qualquer gerador. O modelo de antes fica em tools/acabamento/originais; arquivo novo de gerador
nao tem a marca "luz" e por isso e adotado como o original da vez.
"""
import glob, json, math, os, shutil, sys
for _v in ("OPENBLAS_NUM_THREADS", "OMP_NUM_THREADS", "MKL_NUM_THREADS"): os.environ[_v] = "1"          # rodar com tools/leve.py
from concurrent.futures import ProcessPoolExecutor
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__))
M = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek", "models")
O = os.path.join(AQUI, "originais")
CEL, ALCANCE, RAIOS = 4.0, 12.0, 32
MARCA = "luz: tools/acabamento/luz.py"
CANTOS = {"down": "010 000 100 101", "up": "010 011 111 110", "north": "110 100 000 010", "south": "011 001 101 111", "west": "010 000 001 011", "east": "111 101 100 110"}
CANTOS["down"] = "001 000 100 101"


def ler(rel):
    """Le o original de um arquivo de modelo; guarda uma copia se for novo."""
    f, o = os.path.join(M, rel), os.path.join(O, rel)
    novo = os.path.exists(f) and MARCA not in open(f, encoding="utf-8").read()
    if novo:
        os.makedirs(os.path.dirname(o), exist_ok=True); shutil.copyfile(f, o)
        if rel.endswith(".obj") and os.path.exists(f[:-3] + "mtl"): shutil.copyfile(f[:-3] + "mtl", o[:-3] + "mtl")
    return open(o, encoding="utf-8").read() if os.path.exists(o) else None


def cubos(j):
    """elements -> faces (pontos em pixels, uv 0..1, material)."""
    out = []
    for e in j["elements"]:
        a, b = np.array(e["from"], float), np.array(e["to"], float); r = e.get("rotation"); lux = e.get("forge_data", {}).get("block_light", 0) > 7
        for d, f in e["faces"].items():
            if "tintindex" in f: return None
            P = np.array([[(a, b)[int(q[i])][i] for i in range(3)] for q in CANTOS[d].split()])
            (x0, y0, z0), (x1, y1, z1) = a, b
            uv = f.get("uv") or {"down": [x0, 16 - z1, x1, 16 - z0], "up": [x0, z0, x1, z1], "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
                                 "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[d]
            s = f.get("rotation", 0) // 90
            T = np.array([[uv[0] if (i + s) % 4 < 2 else uv[2], uv[1] if (i + s) % 4 in (0, 3) else uv[3]] for i in range(4)]) / 16
            if r and r["angle"]:
                t = math.radians(r["angle"]); c, n = math.cos(t), math.sin(t); o = np.array(r["origin"], float); i = "xyz".index(r["axis"]); u, w = (i + 1) % 3, (i + 2) % 3
                Q = P - o; R = Q.copy(); R[:, u] = Q[:, u] * c - Q[:, w] * n; R[:, w] = Q[:, u] * n + Q[:, w] * c
                if r.get("rescale"): R[:, u] /= abs(c); R[:, w] /= abs(c)
                P = R + o
            out.append((P, T, f["texture"].lstrip("#") + ("|glow" if lux or f.get("forge_data", {}).get("block_light", 0) > 7 else "")))
    return out


def malha(txt):
    """OBJ -> as mesmas faces. Material glow acende."""
    v, vt, out, mat = [], [], [], "0"
    for l in txt.splitlines():
        p = l.split()
        if not p: continue
        if p[0] == "v": v.append([float(q) * 16 for q in p[1:4]])
        elif p[0] == "vt": vt.append([float(p[1]), 1 - float(p[2])])
        elif p[0] == "usemtl": mat = p[1]
        elif p[0] == "f":
            i = [q.split("/") for q in p[1:]]; out.append((np.array([v[int(q[0]) - 1] for q in i]), np.array([vt[int(q[1]) - 1] for q in i]), "0|glow" if mat == "glow" else "0"))
    return out


def normal(P):
    n = sum((np.cross(P[i] - P[0], P[(i + 1) % len(P)] - P[0]) for i in range(1, len(P) - 1)), np.zeros(3)); l = np.linalg.norm(n)
    return n / l if l > 1e-9 else np.array([0., 1, 0])


def picar(faces):
    """Divide face grande em pedacos, para a sombra ter onde se apoiar."""
    out = []
    for P, T, m in faces:
        if len(P) != 4 or m.endswith("glow"): out.append((P, T, m)); continue
        a, b = max(np.linalg.norm(P[1] - P[0]), np.linalg.norm(P[2] - P[3])), max(np.linalg.norm(P[3] - P[0]), np.linalg.norm(P[2] - P[1]))
        na, nb = (max(1, min(8, math.ceil(q / CEL - .3))) for q in (a, b))
        if na * nb == 1: out.append((P, T, m)); continue
        g = lambda Q, s, t: (Q[0] * (1 - s) + Q[1] * s) * (1 - t) + (Q[3] * (1 - s) + Q[2] * s) * t
        for i in range(na):
            for k in range(nb):
                c = ((i / na, k / nb), ((i + 1) / na, k / nb), ((i + 1) / na, (k + 1) / nb), (i / na, (k + 1) / nb)); out.append((np.array([g(P, *q) for q in c]), np.array([g(T, *q) for q in c]), m))
    return out


def raios():
    i = np.arange(RAIOS) + .5; z = np.sqrt(1 - i / RAIOS); r = np.sqrt(i / RAIOS); t = i * 2.39996; return np.stack([r * np.cos(t), r * np.sin(t), z], 1)


def bate(o, d, T):
    """Distancia ate o primeiro triangulo (ou o chao); o, d: (n, 3)."""
    best = np.full(len(o), 1e9); chao = (d[:, 1] < -1e-6) & (o[:, 1] > -.01); best[chao] = np.maximum(.01, -o[chao, 1] / d[chao, 1])
    if not len(T): return best
    A, E1, E2 = T[:, 0], T[:, 1] - T[:, 0], T[:, 2] - T[:, 0]
    for s in range(0, len(o), 4000):
        oo, dd = o[s:s + 4000, None], d[s:s + 4000, None]; h = np.cross(dd, E2[None]); a = (E1[None] * h).sum(2)
        with np.errstate(all="ignore"):
            f = 1 / a; q = oo - A[None]; u = f * (q * h).sum(2); c = np.cross(q, E1[None]); v = f * (dd * c).sum(2); t = f * (E2[None] * c).sum(2)
            t = np.where((np.abs(a) > 1e-9) & (u >= -1e-5) & (v >= -1e-5) & (u + v <= 1.00001) & (t > .02), t, 1e9)
        best[s:s + 4000] = np.minimum(best[s:s + 4000], t.min(1))
    return best


def assar(faces, tapa):
    """Cor de cada vertice: aberto = branco; canto, vao e pe = sombra fria."""
    T = np.array([[P[0], P[i], P[i + 1]] for P, _, m in tapa for i in range(1, len(P) - 1)], np.float32).reshape(-1, 3, 3)
    pts, ns, idx = [], [], {}; cor = []
    for P, _, m in faces:
        n = normal(P); c = P.mean(0); L = []
        for p in P:
            q = p + (c - p) * .06 + n * .06; k = (tuple(np.round(p + n * .5, 2)), m.endswith("glow"))
            if k not in idx: idx[k] = len(pts); pts.append(q); ns.append(n)
            L.append(idx[k])
        cor.append(L)
    pts, ns = np.array(pts, np.float32), np.array(ns, np.float32); B = raios(); n = len(pts)
    ref = np.where(np.abs(ns[:, 1:2]) < .9, [[0, 1, 0]], [[1, 0, 0]]); X = np.cross(ref, ns); X /= np.linalg.norm(X, axis=1, keepdims=True); Y = np.cross(ns, X)
    D = (X[:, None] * B[None, :, 0:1] + Y[:, None] * B[None, :, 1:2] + ns[:, None] * B[None, :, 2:3]).reshape(-1, 3)
    d = bate(np.repeat(pts, RAIOS, 0), D.astype(np.float32), T).reshape(n, RAIOS)
    livre = np.clip(d / ALCANCE, 0, 1) ** .7; a = livre.mean(1)
    ceu = D[:, 1].reshape(n, RAIOS) > .15; k = np.where(ceu.any(1), (livre * ceu).sum(1) / np.maximum(1, ceu.sum(1)), .35)                                # quanto do alto ele enxerga
    s = np.clip(.72 * a + .28 * k, 0, 1); s = np.clip((s - .12) / .80, 0, 1)[:, None] ** 1.5
    C = np.array([[.24, .25, .38]]) * (1 - s) + np.array([[1., 1., 1.]]) * s
    return [None if m.endswith("glow") else C[L] for L, (_, _, m) in zip(cor, faces)]


def gravar(rel, faces, cores, titulo):
    """OBJ + MTL com a luz nos vertices (vc e extensao do Forge)."""
    f = os.path.join(M, rel); vs, ts, ns, cs = {}, {}, {}, {"1 1 1 1": 1}; corpo = {}
    pos = lambda D, k: D.setdefault(k, len(D) + 1)
    for (P, T, m), C in zip(faces, cores):
        n = normal(P); i = range(len(P))
        if C is not None and len(P) == 4 and C[0].sum() + C[2].sum() < C[1].sum() + C[3].sum() - .02: i = [1, 2, 3, 0]             # diagonal certa: a sombra nao quebra
        nn = pos(ns, "%.4f %.4f %.4f" % tuple(n))
        corpo.setdefault(m, []).append("f " + " ".join("%d/%d/%d/%d" % (pos(vs, "%.5f %.5f %.5f" % tuple(P[q] / 16)), pos(ts, "%.6f %.6f" % (T[q][0], 1 - T[q][1])), nn, 1 if C is None else pos(cs, "%.3f %.3f %.3f 1" % tuple(C[q]))) for q in i))
    mats = {m: "m_" + m.replace("|", "_") for m in corpo}; mtl = os.path.basename(rel)[:-4] + ".mtl"
    with open(f, "w", encoding="utf-8", newline="\n") as h:
        h.write(f"# ModTek - {titulo} ({MARCA})\nmtllib modtek:models/{os.path.dirname(rel)}/{mtl}\n".replace("\\", "/"))
        for t, D in (("v", vs), ("vt", ts), ("vn", ns), ("vc", cs)): h.writelines(f"{t} {k}\n" for k in D)
        for m, L in corpo.items(): h.write(f"usemtl {mats[m]}\n" + "\n".join(L) + "\n")
    with open(f[:-3] + "mtl", "w", encoding="utf-8", newline="\n") as h:
        for m in corpo: h.write(f"newmtl {mats[m]}\nKa {'1 1 1' if m.endswith('glow') else '0 0 0'}\nKd 1 1 1\nmap_Kd #{m.split('|')[0]}\n{'forge_TintIndex -1' if rel.endswith('_assado.obj') and '_ac_luz' not in rel else ''}\n\n")
    return sum(len(x) for x in corpo.values())


def casca(j, rel, rt=None):
    """JSON que troca os cubos pela malha assada."""
    k = {q: v for q, v in j.items() if q not in ("elements", "groups", "texture_size")}; k.update(loader="forge:obj", model="modtek:models/" + rel, flip_v=True, automatic_culling=False, shade_quads=True, emissive_ambient=True, luz=MARCA)
    if rt and "render_type" not in k: k["render_type"] = rt
    return k


def salvar(rel, j):
    with open(os.path.join(M, rel), "w", encoding="utf-8", newline="\n") as h: json.dump(j, h, indent=1)


def serve(j):
    e = j.get("elements")
    return bool(e) and (len(e) >= 3 or any(q.get("name") for q in e)) and all(f["texture"].lstrip("#") in j.get("textures", {}) for q in e for f in q["faces"].values())


def cheio(j):
    """Bloco inteirico de construcao: o jogo ja faz a sombra, e os vizinhos precisam poder esconder as faces."""
    return any(e["from"] == [0, 0, 0] and e["to"] == [16, 16, 16] and sum("cullface" in f for f in e["faces"].values()) >= 5 for e in j["elements"])


def trabalho(t):
    """t = (tipo, nome). Cada um cuida dos seus arquivos."""
    tipo, nome = t; n = 0
    if tipo == "item":                                                             # icone montado: tudo junto, parado
        rel = f"item/{nome}.json"; j = json.loads(ler(rel)); partes = []
        for k, c in j["children"].items():
            if serve(c): partes.append((k, cubos(c), c, f"item/{nome}_{k}_assado.obj"))
            elif c.get("loader") == "forge:obj" and "translucent" not in c.get("render_type", ""):
                r = c["model"].split("models/")[1]; x = ler(r)
                if x: partes.append((k, malha(x), None, r))
        partes = [p for p in partes if p[1]]; tapa = [f for p in partes for f in p[1]]
        for k, F, c, r in partes:
            F = picar(F); n += gravar(r, F, assar(F, tapa), nome)
            if c: j["children"][k] = casca(c, r, j.get("render_type"))
        j["luz"] = MARCA; salvar(rel, j); return n
    rel = f"{tipo}/{nome}.json"; j = json.loads(ler(rel)); fixo = []
    if j.get("loader") == "forge:obj":
        r = j["model"].split("models/")[1]
        if "translucent" in j.get("render_type", "") or not os.path.exists(os.path.join(M, r)): return 0
        F = malha(ler(r)); meu = nome.rsplit("_fixo", 1)[0] if nome.endswith("_fixo") else None
        if meu:                                                                    # parte parada: os cubos do mesmo bloco tambem fazem sombra
            q = ler(f"block/{meu}_cubos.json")
            if q and json.loads(q).get("elements"): fixo = cubos(json.loads(q)) or []
        P = picar(F); return gravar(r, P, assar(P, F + fixo), nome)
    if not serve(j) or cheio(j): return 0
    F = cubos(j)
    if not F: return 0
    if nome.endswith("_cubos"):
        q = ler(f"block/{nome[:-6]}_fixo.obj")
        if q: fixo = malha(q)
    r = f"{tipo}/{nome}_assado.obj"; P = picar(F); n = gravar(r, P, assar(P, F + fixo), nome); salvar(rel, casca(j, r)); return n


def pronto(f):
    """Ja tem luz: o proprio arquivo, ou a malha para onde ele aponta."""
    t = open(f, encoding="utf-8").read(); j = json.loads(t)
    if MARCA in t: return True
    if j.get("loader") != "forge:obj": return False
    o = os.path.join(M, j["model"].split("models/")[1]); return not os.path.exists(o) or MARCA in open(o, encoding="utf-8").read()


def main():
    if "--desfazer" in sys.argv:
        for d, _, fs in os.walk(O):
            for f in fs: shutil.copyfile(os.path.join(d, f), os.path.join(M, os.path.relpath(os.path.join(d, f), O)))
        for f in glob.glob(os.path.join(M, "*", "*_assado.*")): os.remove(f)
        print("originais de volta"); return
    filtro = next((a for a in sys.argv[1:] if a[0] != "-"), ""); T = []
    for d in ("block", "item"):
        for f in sorted(glob.glob(os.path.join(M, d, "*.json"))):
            nome = os.path.basename(f)[:-5]
            if filtro not in nome or nome.startswith("neural_bench"): continue                 # a Bancada Neural tem o proprio: fabrica/neural_tek.py
            if "--faltam" in sys.argv and pronto(f): continue
            txt = ler(f"{d}/{nome}.json"); j = json.loads(txt)
            if j.get("loader") == "forge:composite":
                if d == "item" and "children" in j: T.append(("item", nome))
            elif j.get("elements") or j.get("loader") == "forge:obj": T.append((d if d == "block" else "item1", nome))
    for f in glob.glob(os.path.join(M, "*", "*.obj")): ler(os.path.relpath(f, M).replace("\\", "/"))                      # guarda tudo antes de comecar
    with ProcessPoolExecutor(14) as ex: R = list(ex.map(faz, T))
    print(sum(1 for r in R if r), "modelos com luz,", sum(R), "faces;", [t[1] for t, r in zip(T, R) if not r][:400])


def faz(t):
    try:
        return _simples("item", t[1]) if t[0] == "item1" else trabalho(t)
    except Exception as e: raise RuntimeError(f"{t}: {e!r}") from e


def _simples(tipo, nome):
    rel = f"{tipo}/{nome}.json"; j = json.loads(ler(rel))
    if not serve(j) or cheio(j): return 0
    F = cubos(j)
    if not F: return 0
    r = f"{tipo}/{nome}_assado.obj"; P = picar(F); n = gravar(r, P, assar(P, F), nome); salvar(rel, casca(j, r)); return n


if __name__ == "__main__":
    main()
