"""
Pedreira, armazem, estante, curral e moedor no padrao oficial da Era 1 (tools/era1/era1.py): mesma paleta,
mesma madeira, mesmo metal azulado, latao e ambar das outras maquinas. Os grupos viram modelos parciais
<bloco>_<grupo>.json, girados pelos renderizadores (os pivos estao anotados em cada maquina).

Uso: python tools/fabrica/gerar_fabrica.py
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
import era1  # noqa: E402
from era1 import *  # noqa: E402,F401,F403

era1.preview_sheet = lambda *a, **k: None      # a previa de todas juntas sai do previa_fabrica.py


def vistas(altura_painel=(3, 9.5)):
    vs = make_views(1)
    for seed, (n, v) in enumerate(vs.items()):
        if n == "top":
            v.bevel(0, 16, 0, 16, F)
            v.bevel(2, 14, 2, 14, S, inset=True)
            v.streaks(2, 14, 2, 14, S, 7, .05)
            for x in (3, 13):
                for y in (3, 13):
                    v.rivet(x, y, F)
            continue
        v.bevel(0, 16, 0, 16, F)
        v.grad(0, 16, 0, 16, 1.05, .9)
        b0, b1 = altura_painel
        v.bevel(2, 14, b0, b1, M, inset=True)
        v.pattern(2, 14, b0, b1, M, seed)
        for x, y in ((2.5, b1 - .5), (13.5, b1 - .5), (2.5, b0 + .5), (13.5, b0 + .5)):
            v.rivet(x, y, F, big=False)
        v.hline(1, 15, b1 + 1, B[3])
        v.hline(1, 15, b1 + .5, B[1])
        for x in (1, 15):
            for y in (2, 8):
                v.rivet(x, y, F, big=False)
    return vs


def pes(b):
    for x in ((0, 3), (13, 16)):
        for z in ((0, 3), (13, 16)):
            b.part("pe", "F", x, (0, 2), z)


def coluna(b, nome, mat, cx, cz, y0, y1, r, style=None):
    """Octogono em pe."""
    b.part(nome, mat, (cx - r, cx + r), (y0, y1), (cz - r, cz + r), style=style)
    b.part(nome, mat, (cx - r, cx + r), (y0, y1 - .5), (cz - r, cz + r), style=style, rot=("y", 45, (cx, y0, cz)))


def caixote(b, x, y, z):
    """Caixa de madeira com cantos de ferro."""
    b.part("caixote", "M", x, y, z)
    for cx in ((x[0] - .5, x[0] + .5), (x[1] - .5, x[1] + .5)):
        for cz in ((z[0] - .5, z[0] + .5), (z[1] - .5, z[1] + .5)):
            b.part("cinta", "F", cx, (y[0], y[1] + .5), cz)


def lampada(b, x, y, z):
    b.part("lampada_base", "F", (x, x + 2), (y, y + 1), (z, z + 2))
    b.part("lampada", "A", (x + .5, x + 1.5), (y + 1, y + 3), (z + .5, z + 1.5), style="glow", emissive=True)


# ---------------------------------------------------------------- estante
# o export espelha o X (x no jogo = 16 - x daqui): o "oeste" do jogo e desenhado do lado de x grande
PES = {"nw": (14.5, 0), "ne": (0, 0), "sw": (14.5, 14.5), "se": (0, 14.5)}
# emenda para o lado da vizinha: (x da tabua, z da tabua)
LIGAS = {"north": ((.5, 15.5), (0, .5)), "south": ((.5, 15.5), (15.5, 16)), "west": ((15.5, 16), (.5, 15.5)), "east": ((0, .5), (.5, 15.5))}
NIVEIS = ((0, 1), (7.5, 8.5), (15, 16))


def salvar_estante():
    """Estantes encostadas viram um movel so: o modelo e montado por partes (multipart). Os itens guardados sao
    desenhados pelo ShelfRenderer; os caixotes ficam so no icone."""
    familia("mecanica")
    b = Model(1)
    b.group = "base"
    for y in NIVEIS:
        b.part("prateleira", "M", (.5, 15.5), y, (.5, 15.5))
    for k, (x, z) in PES.items():
        b.group = k
        b.part("montante", "F", (x, x + 1.5), (0, 16), (z, z + 1.5))
    for k, (x, z) in LIGAS.items():
        b.group = k
        for y in NIVEIS:
            b.part("emenda", "M", x, y, z)
    b.group = "enfeite"
    caixote(b, (2, 8), (1, 6), (2, 12))
    caixote(b, (9.5, 14), (1, 5), (4, 14))
    coluna(b, "barril", "B", 4.5, 9, 8.5, 13.5, 2, style="coil")
    coluna(b, "barril", "S", 11.5, 4.5, 8.5, 12.5, 2, style="pipe")
    caixote(b, (8, 14), (8.5, 12), (9, 14))
    b.group = None
    halves = split_blocks(b)
    atlas, size, *_ = build_atlas(halves, make_views(1), None, wu=16, hu=16)
    atlas.save(os.path.join(ASSETS, "textures", "block", "warehouse_shelf.png"))
    tex, credit = "modtek:block/warehouse_shelf", "ModTek Era 1 - gerado por tools/fabrica/gerar_fabrica.py"
    for g in ["base", *PES, *LIGAS]:
        m = model_json([e for e in halves["left"] if e["group"] == g], size, tex, credit, "minecraft:cutout")
        for e in m["elements"]:
            for face in e["faces"].values():
                face.pop("cullface", None)
        nome = "warehouse_shelf" if g == "base" else "warehouse_shelf_" + g
        write_json(os.path.join(ASSETS, "models", "block", nome + ".json"), m)
    icone = item_json({"left": [e for e in halves["left"] if e["group"] not in LIGAS]}, size, tex, credit, "minecraft:cutout")
    write_json(os.path.join(ASSETS, "models", "item", "warehouse_shelf.json"), icone)
    partes = [{"apply": {"model": "modtek:block/warehouse_shelf"}}]
    for k, (a, c) in (("nw", ("north", "west")), ("ne", ("north", "east")), ("sw", ("south", "west")), ("se", ("south", "east"))):
        partes.append({"when": {a: "false", c: "false"}, "apply": {"model": "modtek:block/warehouse_shelf_" + k}})
    for k in LIGAS:
        partes.append({"when": {k: "true"}, "apply": {"model": "modtek:block/warehouse_shelf_" + k}})
    write_json(os.path.join(ASSETS, "blockstates", "warehouse_shelf.json"), {"multipart": partes})


def main():
    salvar_estante()                                # o resto virou tek: pedreira_tek.py e lote1_tek.py


if __name__ == "__main__":
    main()
