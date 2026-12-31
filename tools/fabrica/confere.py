"""Acha faces no mesmo plano que se cobrem (piscam no jogo) e pecas fora de -16..32. Uso: python tools/fabrica/confere.py lote4_tek"""
import importlib
import sys


def piscam(pecas):
    fs = []
    for i, e in enumerate(pecas):
        for ax in range(3):
            for lado, k in (("a", "wdn"[ax]), ("b", "eus"[ax])):
                if k in e["f"]:
                    o = [j for j in range(3) if j != ax]
                    chave = (k, round(e[lado][ax], 3), (e["rot"] or (0, 0))[:2] + (tuple(round(v, 2) for v in e.get("o", ())) if e["rot"] else ()))
                    fs.append((chave, [e["a"][j] for j in o], [e["b"][j] for j in o], i))
    for n, (c, a, b, i) in enumerate(fs):
        for c2, a2, b2, j in fs[n + 1:]:
            if c == c2 and all(min(b[t], b2[t]) - max(a[t], a2[t]) > .05 for t in (0, 1)):
                u, v = pecas[i], pecas[j]
                yield c[0], c[1], [round(float(q), 2) for q in u["a"]], [round(float(q), 2) for q in v["a"]]


if __name__ == "__main__":
    m = importlib.import_module(sys.argv[1])
    m.T.acende("on")
    for nome, f in {**m.MAQUINAS, **getattr(m, "PARADOS", {})}.items():
        r = f()
        for k, p in (r.items() if isinstance(r, dict) else [("", r)]):
            for x in piscam(p):
                print(nome, k, *x)
            for e in p:
                if min(e["a"]) < -15.96 or max(e["b"]) > 31.96:
                    print(nome, k, "fora", e["a"], e["b"])
