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


# ---------------------------------------------------------------- pedreira
def pedreira():
    b = Model(1)
    pes(b)
    b.body("corpo", (.5, 15.5), (2, 11), (3, 15.5))
    b.part("aro", "F", (0, 16), (11, 12.5), (2.5, 16), styles={"up": "rivet"})
    for x in ((1, 3), (13, 15)):
        b.part("mancal", "F", x, (2, 9), (.5, 3.5))
        b.part("mancal_topo", "B", x, (9, 9.5), (.5, 3.5), style="rivet")
        b.part("torre_sapata", "S", (x[0] + 1.5, x[0] + 4) if x[0] < 8 else (x[0] - 2, x[0] + .5), (12.5, 13.5), (6.5, 9.5), style="rivet")
    for x in ((3, 4.5), (11.5, 13)):
        b.part("torre", "F", x, (13.5, 21), (7, 9))
    b.part("travessa", "S", (2.5, 13.5), (21, 23), (6.5, 9.5), style="pipe")
    b.part("motor", "F", (4, 12), (12.5, 16), (11, 15.5), style="fins", styles={"up": "fins", "south": "rivet"})
    lampada(b, 1, 12.5, 12.5)
    b.group = "tambor"          # pivo (8, 6, 2), eixo X
    octagon(b, "tambor", "B", (3, 13), 6, 2, 2, style="coil")
    for x in ((3, 4), (12, 13)):
        octagon(b, "flange", "S", x, 6, 2, 3, style="pipe", styles={"east": "ring", "west": "ring"})
    octagon(b, "porca", "F", (15, 16), 6, 2, 1, style="rivet")
    b.group = "polia"           # pivo (8, 22, 8), eixo X
    octagon(b, "polia", "S", (7, 9), 22, 8, 2.5, style="pipe", styles={"east": "ring", "west": "ring"})
    b.group = "broca"           # pivo (8, -, 5.5), eixo Y
    b.part("cabo", "F", (7.5, 8.5), (16.5, 21), (5, 6))
    b.part("cabeca", "B", (6, 10), (14.5, 16.5), (3.5, 7.5), style="rivet")
    b.part("broca", "S", (6.5, 9.5), (13, 14.5), (4, 7), style="knurl")
    b.part("ponta", "S", (7.5, 8.5), (12.5, 13), (5, 6))
    b.group = None
    return b, vistas()


# ---------------------------------------------------------------- armazem central
def armazem():
    b = Model(1)
    pes(b)
    b.body("corpo", (1, 15), (2, 12), (1, 15))
    b.part("aro", "F", (.5, 15.5), (12, 13.5), (.5, 15.5), styles={"up": "rivet"})
    # visor na frente, com moldura de latao
    b.part("moldura", "B", (3.5, 12.5), (4.5, 11), (0, 1), style="rivet")
    b.part("tela", "F", (4.5, 11.5), (5.5, 10), (-.5, 0), style="interior")
    for y, fim in ((8.5, 10), (7, 8.5), (5.5, 9.5)):
        b.part("linha", "A", (5, fim), (y, y + .5), (-1, -.5), style="glow", emissive=True)
    b.part("bandeja", "S", (4, 12), (3, 4), (-.5, 1), style="rivet")
    caixote(b, (2, 8), (13.5, 19), (7.5, 13.5))
    caixote(b, (9.5, 14), (13.5, 17.5), (8.5, 13.5))
    caixote(b, (2.5, 6.5), (13.5, 16.5), (2.5, 6))
    b.part("projetor", "F", (10, 14), (13.5, 14.5), (2, 6))
    b.part("projetor_lente", "A", (11, 13), (14.5, 15), (3, 5), style="glow", emissive=True)
    b.group = "roda"            # pivo (8, 7, 8), eixo X: uma de cada lado
    for x, aro in (((15, 15.5), (15.5, 16)), ((.5, 1), (0, .5))):
        octagon(b, "roda", "S", x, 7, 8, 3.5, style="pipe", styles={"east": "ring", "west": "ring"})
        b.part("dente", "S", x, (11, 12), (7.5, 8.5))
        b.part("dente", "S", x, (2, 3), (7.5, 8.5))
        b.part("dente", "S", x, (6.5, 7.5), (3, 4))
        b.part("dente", "S", x, (6.5, 7.5), (12, 13))
        b.part("cubo", "B", aro, (5.5, 8.5), (6.5, 9.5), style="rivet")
    b.group = "holo"            # pivo (12, 19, 4), eixo Y
    b.part("holo", "A", (11, 13), (18, 20), (3, 5), style="glow", emissive=True)
    b.part("holo", "A", (11, 13), (18, 20), (3, 5), style="glow", emissive=True, rot=("y", 45, (12, 19, 4)))
    b.part("holo_ponta", "A", (11.5, 12.5), (20, 21), (3.5, 4.5), style="glow", emissive=True)
    b.part("holo_ponta", "A", (11.5, 12.5), (17, 18), (3.5, 4.5), style="glow", emissive=True)
    b.group = None
    return b, vistas()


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


# ---------------------------------------------------------------- curral
def curral():
    b = Model(1)
    pes(b)
    b.body("corpo", (.5, 15.5), (2, 8), (6, 15.5))
    b.part("aro", "F", (0, 16), (8, 9.5), (5.5, 16), styles={"up": "rivet"})
    # silo de racao
    coluna(b, "silo", "M", 11, 11, 9.5, 18, 3.5)
    for y in (10.5, 15.5):
        coluna(b, "cinta", "F", 11, 11, y, y + 1.5, 4)
    for y, r in ((18, 4), (19, 3), (20, 2), (21, 1)):
        coluna(b, "telhado", "B", 11, 11, y, y + 1, r)
    # cocho na frente, cheio de feno
    b.part("cocho_fundo", "M", (1, 15), (2, 3), (0, 5))
    b.part("cocho_frente", "M", (1, 15), (3, 5.5), (0, 1))
    b.part("cocho_tras", "M", (1, 15), (3, 5.5), (4, 5))
    for x in ((0, 1), (15, 16)):
        b.part("cocho_lado", "F", x, (2, 6), (0, 5), style="rivet")
    b.part("feno", "B", (1, 15), (3, 4.5), (1, 4), style="vfins")
    b.part("moldura", "B", (2.5, 6.5), (3.5, 7.5), (5, 6), style="rivet")
    b.part("visor", "A", (3.5, 5.5), (4.5, 6.5), (4.5, 5), style="glow", emissive=True)
    coluna(b, "haste", "S", 4, 11, 9.5, 13, 1, style="pipe")
    b.group = "aspersor"        # pivo (4, 13.5, 11), eixo Y
    coluna(b, "cubo", "B", 4, 11, 13, 14.5, 1.5)
    b.part("cano", "S", (0, 8), (13.5, 14), (10.5, 11.5), style="pipe")
    for x in ((0, 1), (7, 8)):
        b.part("bico", "F", x, (12.5, 13.5), (10.5, 11.5))
    b.group = None
    return b, vistas((3, 6))


# ---------------------------------------------------------------- moedor
def moedor():
    b = Model(1)
    pes(b)
    b.body("corpo", (.5, 15.5), (2, 7), (.5, 15.5))
    b.part("bandeja", "F", (1.5, 14.5), (7, 7.5), (1.5, 14.5), style="under")
    for x in ((0, 2.5), (13.5, 16)):
        for z in ((0, 2.5), (13.5, 16)):
            b.part("poste", "F", x, (7, 15), z)
            b.part("poste_topo", "B", x, (15, 16), z, style="rivet")
    for x in ((.5, 2), (14, 15.5)):
        b.part("lateral", "M", x, (7, 12), (2.5, 13.5))
        b.part("lateral_borda", "F", x, (12, 13), (2.5, 13.5))
    b.part("fundo", "F", (2.5, 13.5), (7, 13), (14, 15), style="vfins")
    for z in ((.5, 1.5), (14.5, 15.5)):
        b.part("viga", "S", (2.5, 13.5), (14, 15), z, style="pipe")
    for x in (3.5, 6, 9, 11.5):
        b.part("dente", "S", (x, x + 1), (7, 9.5), (.5, 1.5))
    lampada(b, 7, 15, 14)
    for nome, z in (("rolo_a", 5), ("rolo_b", 11)):     # pivos (8, 10.5, 5) e (8, 10.5, 11), eixo X
        b.group = nome
        octagon(b, "eixo", "F", (2, 14), 10.5, z, 1.5)
        for i, x in enumerate((3, 5.5, 8, 10.5, 12)):
            giro = None if i % 2 else ("x", 45, (8, 10.5, z))
            b.part("lamina", "S", (x, x + 1), (7.5, 13.5), (z - .5, z + .5), rot=giro)
            b.part("lamina", "S", (x, x + 1), (10, 11), (z - 3, z + 3), rot=giro)
    b.group = None
    return b, vistas((3, 5))


# ---------------------------------------------------------------- portico da pedreira
def portico():
    """Pecas que o QuarryRenderer repete e estica. Saem num atlas proprio, fora do bloco e do item."""
    b = Model(1)
    b.group = "viga"            # 16 de comprimento em X, de y 0 a 6, centrada em z = 8
    for y in ((0, 1), (5, 6)):
        b.part("banzo", "F", (0, 16), y, (6.5, 9.5), styles={"up": "rivet"})
    for x, giro in ((4.5, 45), (11.5, -45)):
        b.part("diagonal", "S", (x - .5, x + .5), (.5, 5.5), (7.5, 8.5), rot=("z", giro, (x, 3, 8)))
    for x in ((0, 1), (7.5, 8.5), (15, 16)):
        b.part("no", "F", x, (0, 6), (7, 9), style="rivet")
    b.group = "poste"           # 16 de altura, centrado em x = 8, z = 8
    b.part("coluna", "F", (6.5, 9.5), (0, 16), (6.5, 9.5))
    for y in ((0, 2), (7.5, 8.5)):
        b.part("cinta", "B", (6, 10), y, (6, 10), style="rivet")
    b.group = "eixo"
    b.part("eixo", "S", (7, 9), (0, 16), (7, 9), style="pipe")
    b.group = "carro"           # assenta em cima da viga
    b.part("caixa", "M", (4, 12), (0, 4), (4, 12))
    b.part("tampa", "F", (3.5, 12.5), (4, 5), (3.5, 12.5), styles={"up": "rivet"})
    for x in ((3, 4), (12, 13)):
        b.part("roda", "B", x, (0, 2), (6, 10), style="rivet")
    b.group = "cabeca"          # a ponta fica em y = 0
    b.part("aro", "B", (4.5, 11.5), (3.5, 7), (4.5, 11.5), style="rivet")
    b.part("corpo", "S", (5.5, 10.5), (1.5, 3.5), (5.5, 10.5), style="knurl")
    b.part("ponta", "S", (7, 9), (0, 1.5), (7, 9))
    for x in ((3.5, 4.5), (11.5, 12.5)):
        b.part("dente", "F", x, (2, 6), (7, 9))
    b.group = None
    return b


def salvar_portico():
    familia("mecanica")
    halves = split_blocks(portico())
    atlas, size, *_ = build_atlas(halves, make_views(1), None, wu=16, hu=16)
    atlas.save(os.path.join(ASSETS, "textures", "block", "quarry_portico.png"))
    for g in ("viga", "poste", "eixo", "carro", "cabeca"):
        m = model_json([e for e in halves["left"] if e["group"] == g], size, "modtek:block/quarry_portico",
                       "ModTek Era 1 - gerado por tools/fabrica/gerar_fabrica.py", "minecraft:cutout")
        for e in m["elements"]:
            for face in e["faces"].values():
                face.pop("cullface", None)
        write_json(os.path.join(ASSETS, "models", "block", "quarry_" + g + ".json"), m)


MAQUINAS = {"quarry": pedreira, "warehouse": armazem, "animal_pen": curral, "mob_grinder": moedor}


def main():
    for nome, fazer in MAQUINAS.items():
        familia("mecanica")
        modelo, views = fazer()
        export(nome, modelo, views, HERE, render_type="minecraft:cutout")
    salvar_portico()
    salvar_estante()
    # o armazem nao tem a propriedade "facing": um estado so
    for nome in ("warehouse",):
        write_json(os.path.join(ASSETS, "blockstates", nome + ".json"), {"variants": {"": {"model": "modtek:block/" + nome}}})


if __name__ == "__main__":
    main()
