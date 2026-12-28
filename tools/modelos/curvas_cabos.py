"""
Area 2 da beleza: curva lisa (canto de fora chanfrado no cabo de energia) nos cabos (energia, rede e fibra, todos os niveis).
Antes, toda curva mostrava a caixa de juncao (o mesmo cubo do cruzamento). Agora, com exatamente 2 ligacoes em
lados vizinhos (propriedade "elbow" dos blocos de cabo), o centro vira um trecho liso do proprio cabo e, no cabo de
energia, as faixas acesas de cima e de baixo fazem a curva em "L". A caixa so aparece em T, cruz e ponta solta.

Idempotente: refaz as regras "elbow" de cada blockstate e os modelos <cabo>_elbow / _elbow_v.
ATENCAO: rodar de novo depois de gerar_cabo_energia.py / gerar_cabo_rede.py (eles reescrevem os blockstates).
Uso: python tools/modelos/curvas_cabos.py
"""
import copy
import json
import os

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
LIG = "cable|plug"
HORIZ = [("north", "east", 0), ("east", "south", 90), ("south", "west", 180), ("west", "north", 270)]


def ler(p):
    return json.load(open(p, encoding="utf-8"))


def gravar(p, d):
    with open(p, "w", encoding="utf-8") as f:
        json.dump(d, f, indent=1)


def modelos_energia(nome):
    """<nome>_elbow (curva norte+leste, faixas em L) e <nome>_elbow_v (curva com cima/baixo: so o miolo)."""
    st = ler(os.path.join(A, "models", "block", nome + "_straight.json"))
    miolo, faixas = st["elements"][0], st["elements"][1:]
    v = {k: st[k] for k in st if k != "elements"}
    v["elements"] = [copy.deepcopy(miolo)]
    gravar(os.path.join(A, "models", "block", nome + "_elbow_v.json"), v)
    h = {k: st[k] for k in st if k != "elements"}
    # miolo em "L" com o canto de fora chanfrado (area 2, item 11): duas caixas + uma peca diagonal a -45 graus
    a_, b_, d_ = copy.deepcopy(miolo), copy.deepcopy(miolo), copy.deepcopy(miolo)
    a_["from"], a_["to"] = [6, 6, 6], [10, 10, 8]
    b_["from"], b_["to"] = [8, 6, 8], [10, 10, 10]                    # sem sobrepor a primeira (z-fighting)
    d_["from"], d_["to"] = [7.5 - 1.414, 6.01, 8.5 - 0.707], [7.5 + 1.414, 9.99, 8.5 + 0.707]   # 0,01 mais baixa: sem piscar
    d_["rotation"] = {"angle": -45, "axis": "y", "origin": [7.5, 8, 8.5]}
    h["elements"] = [a_, b_, d_]
    for f in faixas:
        (x0, y0, _), (x1, y1, _) = f["from"], f["to"]
        tampa = "up" if "up" in f["faces"] else "down"
        uv = f["faces"][tampa]["uv"]
        norte = copy.deepcopy(f)                               # trecho que vem do norte ate a curva
        norte["from"], norte["to"] = [x0, y0, 6], [x1, y1, 8.75]
        leste = copy.deepcopy(f)                               # trecho que sai para o leste
        leste["from"], leste["to"] = [8.75, y0, 7.25], [10, y1, 8.75]
        leste["faces"] = {tampa: {"uv": uv, "rotation": 90, "texture": "#g"},
                          "north": {"uv": uv, "texture": "#g"}, "south": {"uv": uv, "texture": "#g"}}
        h["elements"] += [norte, leste]
    gravar(os.path.join(A, "models", "block", nome + "_elbow.json"), h)


def blockstate(nome, energia):
    p = os.path.join(A, "blockstates", nome + ".json")
    bs = ler(p)
    regras = [r for r in bs["multipart"] if r.get("tag") != "elbow"
              and not ("OR" not in r.get("when", {}) and r.get("when", {}).get("elbow") == "true")
              and not any(c.get("elbow") == "true" for c in r.get("when", {}).get("OR", []))]
    for r in regras:
        w = r.get("when", {})
        if w.get("straight") == "false":
            w["elbow"] = "false"                               # caixa de juncao so fora da curva
    m = f"modtek:block/{nome}"
    novas = []
    if energia:
        for a, b, y in HORIZ:
            novas.append({"when": {"elbow": "true", a: LIG, b: LIG}, "apply": {"model": m + "_elbow", "y": y}})
        novas.append({"when": {"OR": [{"elbow": "true", "up": LIG}, {"elbow": "true", "down": LIG}]},
                      "apply": {"model": m + "_elbow_v"}})
    else:
        novas.append({"when": {"elbow": "true"}, "apply": {"model": m + "_straight"}})   # miolo liso = o do trecho reto
    i = next(k for k, r in enumerate(regras) if r.get("when", {}).get("straight") == "false") + 1
    bs["multipart"] = regras[:i] + novas + regras[i:]
    gravar(p, bs)


if __name__ == "__main__":
    for t in ("", "_t2", "_t3", "_t4"):
        modelos_energia("energy_cable" + t)
        blockstate("energy_cable" + t, True)
        blockstate("network_cable" + t, False)
        blockstate("fiber_optic_cable" + t, False)
    print("curvas ok: 12 cabos")
