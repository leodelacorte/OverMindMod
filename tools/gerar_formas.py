"""
Gera a forma de colisao/selecao (VoxelShape) de cada bloco a partir do proprio modelo.

Para cada bloco da lista BLOCOS: le o blockstate, e para cada variante aplica a rotacao x/y do blockstate nas
caixas dos elementos do modelo, passa tudo para uma grade de 1 px, junta em caixas grandes (guloso) e grava
src/main/resources/data/modtek/shapes/<bloco>.json = {"<variante>": [[x0,y0,z0,x1,y1,z1], ...]}.
O Java (core/ModelShapes) le esse arquivo; assim a colisao acompanha o desenho sem medida feita a mao.
Uso: python tools/gerar_formas.py [bloco ...]
"""
import json
import os
import sys

import numpy as np

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
OUT = os.path.join(ROOT, "src", "main", "resources", "data", "modtek", "shapes")

BLOCOS = ["creative_source", "datacenter_rack", "datacenter_ups", "drone_dock", "fluid_tank", "leaching_vat",
          "light_loom", "mechanical_drill", "mechanical_harvester", "mechanical_saw", "pc_case_standard",
          "pc_case_panoramic", "redstone_io_node", "security_camera",
          "auto_assembler", "farm_station", "mega_press", "mega_crusher", "mega_furnace"]
MIN_VOL = 1.0      # caixas menores que isso (parafusos, LEDs) nao entram na colisao


def ler(ref):
    p = os.path.join(A, "models", ref.replace("modtek:", "") + ".json")
    return json.load(open(p, encoding="utf-8")) if os.path.exists(p) else None


def elementos(ref):
    m, guard = ler(ref), 0
    while m and guard < 8:
        if "elements" in m:
            return m["elements"]
        if m.get("loader") == "forge:composite":
            out = []
            for ch in m.get("children", {}).values():
                if isinstance(ch, dict) and "parent" in ch:
                    out += elementos(ch["parent"])
            return out
        if not m.get("parent"):
            break
        m, guard = ler(m["parent"]), guard + 1
    return []


def girar(box, x, y):
    """Rotacao do blockstate (graus, sentido do jogo) aplicada a uma caixa 0..16."""
    pts = [(a, b, c) for a in (box[0], box[3]) for b in (box[1], box[4]) for c in (box[2], box[5])]
    out = []
    for px, py, pz in pts:
        for _ in range(x // 90 % 4):          # x: gira em torno do eixo X
            py, pz = 16 - pz, py
        for _ in range(y // 90 % 4):          # y: gira em torno do eixo Y (horario visto de cima)
            px, pz = 16 - pz, px
        out.append((px, py, pz))
    xs, ys, zs = zip(*out)
    return [min(xs), min(ys), min(zs), max(xs), max(ys), max(zs)]


def voxel(boxes):
    g = np.zeros((16, 16, 16), bool)
    for b in boxes:
        lo = [max(0, int(np.floor(v + 1e-3))) for v in b[:3]]
        hi = [min(16, int(np.ceil(v - 1e-3))) for v in b[3:]]
        if all(h > l for l, h in zip(lo, hi)):
            g[lo[0]:hi[0], lo[1]:hi[1], lo[2]:hi[2]] = True
    return g


def juntar(g):
    """Guloso: cresce cada caixa em X, depois Z, depois Y."""
    g, out = g.copy(), []
    for y in range(16):
        for z in range(16):
            for x in range(16):
                if not g[x, y, z]:
                    continue
                x1 = x
                while x1 + 1 < 16 and g[x1 + 1, y, z]:
                    x1 += 1
                z1 = z
                while z1 + 1 < 16 and g[x:x1 + 1, y, z1 + 1].all():
                    z1 += 1
                y1 = y
                while y1 + 1 < 16 and g[x:x1 + 1, y1 + 1, z:z1 + 1].all():
                    y1 += 1
                g[x:x1 + 1, y:y1 + 1, z:z1 + 1] = False
                out.append([x, y, z, x1 + 1, y1 + 1, z1 + 1])
    return out


def forma(ref, x, y):
    boxes = []
    for e in elementos(ref):
        f, t = e["from"], e["to"]
        if (t[0] - f[0]) * (t[1] - f[1]) * (t[2] - f[2]) < MIN_VOL:
            continue
        boxes.append(girar([*f, *t], x, y))
    return juntar(voxel(boxes))


def gerar(bloco):
    bs = json.load(open(os.path.join(A, "blockstates", bloco + ".json"), encoding="utf-8"))
    out = {}
    for key, v in bs.get("variants", {}).items():
        v = v[0] if isinstance(v, list) else v
        out[key] = forma(v["model"], v.get("x", 0), v.get("y", 0))
    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, bloco + ".json"), "w", encoding="utf-8") as h:
        json.dump(out, h, separators=(",", ":"))
    n = max((len(b) for b in out.values()), default=0)
    print(f"{bloco}: {len(out)} variantes, ate {n} caixas")


if __name__ == "__main__":
    for b in sys.argv[1:] or BLOCOS:
        gerar(b)
