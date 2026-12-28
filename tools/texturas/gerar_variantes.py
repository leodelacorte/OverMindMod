"""
Variantes discretas dos blocos de construcao (azulejo e painel das 3 familias: oficina, ceramica e titanio), para
paredes grandes nao parecerem carimbadas. O jogo sorteia por posicao (blockstate com peso):
  azulejo: _2 = um dos 4 ladrilhos 6% mais escuro (troca de lote); _3 = ladrilho com risco fino em diagonal;
  painel:  _2 = plaquinha de identificacao no canto; _3 = 3 frestas de ventilacao.
Nada de ruido espalhado (a bancada v1 foi reprovada por isso): so UMA diferenca por variante, na paleta do bloco.
Uso: python tools/texturas/gerar_variantes.py
"""
import json
import os
from collections import Counter

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
FAMILIAS = ("workshop", "ceramic", "titanium")


def mul(c, k):
    return tuple(max(0, min(255, round(v * k))) for v in c[:3]) + (c[3],)


def base(im):
    p = im.load()
    return Counter(p[x, y] for x in range(8, 24) for y in range(8, 24)).most_common(1)[0][0]


def azulejos(nome):
    im = Image.open(os.path.join(A, "textures", "block", nome + ".png")).convert("RGBA")
    a = im.copy()
    p = a.load()
    for x in range(17, 31):                         # ladrilho de baixo-direita: outro lote
        for y in range(17, 31):
            p[x, y] = mul(p[x, y], .94)
    b = im.copy()
    q = b.load()
    for k in range(9):                              # risco fino em diagonal no ladrilho de cima-esquerda
        x, y = 4 + k, 11 - k // 1
        if 1 < y < 15:
            q[x, y] = mul(q[x, y], .78)
            q[x, y + 1] = mul(q[x, y + 1], 1.12)
    return {"_2": a, "_3": b}


def paineis(nome):
    im = Image.open(os.path.join(A, "textures", "block", nome + ".png")).convert("RGBA")
    c = base(im)
    a = im.copy()
    p = a.load()
    for x in range(6, 15):                          # plaquinha: aro claro em cima/esq, sombra embaixo/dir
        for y in range(21, 26):
            borda_luz, borda_somb = x == 6 or y == 21, x == 14 or y == 25
            p[x, y] = mul(c, 1.25) if borda_luz else mul(c, .7) if borda_somb else mul(c, 1.1)
    for x in range(8, 13):
        p[x, 23] = mul(c, .8)                       # "texto" da plaquinha
    b = im.copy()
    q = b.load()
    for y in (19, 22, 25):                          # 3 frestas: fenda escura com luz embaixo
        for x in range(10, 23):
            q[x, y] = mul(c, .45)
            q[x, y + 1] = mul(c, 1.18)
    return {"_2": a, "_3": b}


def gravar(nome, imgs):
    variantes = [{"model": "modtek:block/" + nome, "weight": 6}]
    modelo = json.load(open(os.path.join(A, "models", "block", nome + ".json"), encoding="utf-8"))
    for suf, img in imgs.items():
        img.save(os.path.join(A, "textures", "block", nome + suf + ".png"))
        m = json.loads(json.dumps(modelo))
        m["textures"] = {k: ("modtek:block/" + nome + suf if v == "modtek:block/" + nome else v) for k, v in m["textures"].items()}
        with open(os.path.join(A, "models", "block", nome + suf + ".json"), "w", encoding="utf-8", newline="\n") as h:
            json.dump(m, h, indent=1)
        variantes.append({"model": "modtek:block/" + nome + suf, "weight": 2 if suf == "_2" else 1})
    with open(os.path.join(A, "blockstates", nome + ".json"), "w", encoding="utf-8", newline="\n") as h:
        json.dump({"variants": {"": variantes}}, h, indent=1)
    print(nome, "->", len(variantes), "variantes")


if __name__ == "__main__":
    for f in FAMILIAS:
        gravar(f + "_tiles", azulejos(f + "_tiles"))
        gravar(f + "_panel", paineis(f + "_panel"))
