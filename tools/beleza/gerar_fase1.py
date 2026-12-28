"""
Fase 1 da beleza: os blocos que ainda eram caixas lisas. Motor Atomizado, Tambores e Plataforma de Transporte no padrao
da Era 1 (grafite, latao, ambar); Estacao de Cirurgia Avancada, Camara Criogenica e Estacao de Skin em ceramica.

As pecas paradas ("fixo") entram no proprio modelo do bloco (forge:composite, sem custo por quadro); so o que se mexe
fica para os renderizadores. Os eixos estao anotados em cada peca. No jogo x = 16 - bx.

Uso: python tools/beleza/gerar_fase1.py [nome...]
"""
import json
import math
import os
import sys

HERE_B = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE_B, "..", "automacao"))
import pecas3d  # noqa: E402
import obj3d  # noqa: E402
from pecas3d import *  # noqa: E402,F401,F403
from pecas3d import H4, IMGS, ONE, PM, tile  # noqa: E402

pecas3d.HERE = HERE_B
RAMP["I"] = [(74, 128, 158), (118, 182, 210), (168, 222, 240), (204, 240, 251), (236, 250, 255)]      # gelo (luz suave)
RAMP["N"] = [(46, 60, 72), (62, 80, 94), (80, 101, 117), (102, 125, 141), (134, 156, 171)]            # estofado
RAMP["r"] = [(92, 26, 24), (140, 40, 36), (196, 66, 56), (222, 112, 98), (244, 170, 158)]              # tintas
RAMP["y"] = [(112, 72, 14), (168, 112, 24), (226, 164, 48), (240, 194, 98), (252, 226, 160)]
RAMP["g"] = [(24, 78, 48), (38, 116, 70), (72, 168, 106), (120, 200, 148), (178, 230, 196)]
RAMP["u"] = [(24, 52, 104), (38, 80, 152), (66, 122, 204), (114, 162, 228), (174, 206, 246)]


CENA = {}


def fechar(name, b, vs, meshes, states, fixas=("fixo",)):
    """finish() e depois junta cubos + malhas fixas num modelo composto (os cubos ficam em <nome>_cubos)."""
    finish(name, b, vs, meshes, states)
    im = Image.open(os.path.join(ASSETS, "textures", "block", name + ".png"))
    CENA[name] = (np.array(im.convert("RGBA")).astype(float),
                  {k: obj3d.preview_tris(obj3d.to_local(m[0]), ATLAS_INFO["pos"], im.size[0], PAD) for k, m in meshes.items()})
    d = os.path.join(ASSETS, "models", "block")
    os.replace(os.path.join(d, name + ".json"), os.path.join(d, name + "_cubos.json"))
    ch = {"cubos": {"parent": f"modtek:block/{name}_cubos"}}
    for f in fixas:
        ch[f] = {"parent": f"modtek:block/{name}_{f}"}
    write_json(os.path.join(d, name + ".json"), {"loader": "forge:composite", "credit": "ModTek - tools/beleza/gerar_fase1.py",
                                               "textures": {"particle": "modtek:block/" + name}, "children": ch})


def meia(m, y):
    """So a metade de cima de uma malha (arcos): faces inteiras acima de y."""
    r = PM()
    r.faces = [f for f in m.faces if min(p[1] for p in f[0]) >= y - 1e-6]
    return r


def luz1(p0, p1, r=.9):
    return {"luz": (PM().cyl(p0, p1, r, "Z", 10, glow=True), None, False), "luz_icone": (PM().cyl(p0, p1, r, "V", 10, glow=True), None)}


# ============================================================================================ Era 1
def vistas1(seed, y0, y1):
    vs = make_views(1)
    for i, (k, v) in enumerate(vs.items()):
        v.fill(0, 16, 0, 16, DARK)
        if k == "top":
            v.bevel(1, 15, 1, 15, F)
            continue
        v.bevel(1, 15, y0, y1, F)
        v.grad(1, 15, y0, y1, 1.05, .88)
        top_band(v, 1, 15, seed + i) if y1 >= 15 else None
    return vs


def motor():
    familia("calor")
    vs = vistas1(11, 1, 10)
    for k in ("end_l", "end_r"):
        panel(vs[k], 3, 13, 3, 8.5, 21)
        vent(vs[k], 4.5, 11.5, 4, 7.5)
    panel(vs["back"], 3, 13, 2.5, 9, 23)
    b = Model(1)
    b.body("carter", (1.5, 14.5), (2, 10), (4, 14.5), mat="F")
    b.part("berco", "M", (.5, 15.5), (0, 2), (1, 15.5), style="rivet")           # berco largo
    for x0 in (0, 13):
        for z0 in (.5, 13):
            b.part("pe", "B", (x0, x0 + 3), (0, 2.5), (z0, z0 + 3), style="rivet")
    b.part("cinta", "B", (1, 15), (8.5, 10), (12, 13.5), style="rivet")
    fixo = PM()
    for x in (4.5, 11.5):                                                        # dois cilindros com aletas
        pf = [(3, 10)]
        for i in range(4):
            y = 10.4 + i * 1.1
            pf += [(2.3, y), (3, y + .15), (3, y + .6), (2.3, y + .75)]
        fixo.turn(pf, "S", x, 9, 16)
        fixo.turn([(3, 14.7), (3, 15.4), (2.4, 15.8), (.7, 15.8)], "B", x, 9, 16)
    fixo.hose([(4.5, 11, 12), (4.5, 12.4, 13), (8, 12.8, 13.4), (11.5, 12.4, 13), (11.5, 11, 12)], .7, "C")     # coletor
    fixo.turnz([(1.6, 3), (1.6, 4)], "B", 8, 6.5, 14)                            # mancal do volante
    fixo.turnz([(3.6, 14.5), (3.6, 15.3), (2.4, 15.3), (2.4, 14.6), (0, 14.6)], "B", 8, 6, 18)       # escapamento atras
    fixo.turnz([(0, 14.7), (2.4, 14.7)][::-1], "K", 8, 6, 18)
    vol = PM().turnz([(3.9, .8), (5.2, .8), (5.2, 2.8), (3.9, 2.8), (3.9, .8)], "S", 8, 6.5, 24)       # gira no eixo Z em (8, 6.5)
    vol.turnz([(5.22, 1.4), (5.22, 2.2)], "B", 8, 6.5, 24)
    vol.turnz([(0, .4), (1.4, .4), (1.4, 3)], "B", 8, 6.5, 12)
    for k in range(3):
        vol = vol.merged(PM().tbox((7.3, 7.5, 1.3), (8.7, 10.6, 2.3), "M").rotated("z", k * 120 + 20, (8, 6.5, 0)))
    pist = lambda x: PM().cyl((x, 14, 9), (x, 16.6, 9), .75, "S", 10).cyl((x, 16.6, 9), (x, 17.5, 9), 1.5, "B", 12)   # sobe 1,6
    luz = luz1((13.6, 9.1, 1.8), (13.6, 9.1, 4.1), .85)
    fechar("atomized_engine", b, vs, {"fixo": (fixo, None), "volante": (vol, None), "pistao_a": (pist(4.5), None),
                                      "pistao_b": (pist(11.5).shifted(dy=-1), None), **luz}, H4)


def frente_tambor(b, z):
    """Placa da frente: janela do item (y 6.5..12.5) e plaqueta do numero (y 3..5)."""
    b.part("placa", "M", (3.5, 12.5), (2.5, 13.5), (z, z + 1.5), style=None)
    b.part("janela", "K", (4.5, 11.5), (6, 12.5), (z - .02, z), skip=("east", "west", "up", "down", "south"), style="plain")
    b.part("numero", "K", (4.5, 11.5), (3, 5), (z - .02, z), skip=("east", "west", "up", "down", "south"), style="plain")
    for y in ((5, 6), (12.5, 13.5)):
        b.part("moldura", "B", (3.5, 12.5), y, (z - .5, z), style="rivet" if y[0] > 6 else None)
    for x in (3.5, 11.5):
        b.part("moldura", "B", (x, x + 1), (6, 12.5), (z - .5, z))


def tambor():
    familia("mecanica")
    vs = vistas1(31, 0, 16)
    b = Model(1)
    frente_tambor(b, 1)
    f = PM().turn([(6.2, 0), (6.6, .4), (6.6, 1.2), (6.3, 1.4)], "F", segs=24)
    f.turn([(6.3, 1.4), (6.5, 5), (6.5, 11), (6.3, 14.6)], "M", segs=24)          # barriga leve
    f.turn([(6.3, 14.6), (6.6, 14.8), (6.6, 15.6), (6.2, 16), (5.6, 16), (5.4, 15.3), (0, 15.3)], "F", segs=24)
    for y in (4, 11):
        f.turn([(6.5, y), (6.9, y + .1), (6.9, y + 1.1), (6.5, y + 1.2)], "B", segs=24)
    f.turn([(1.8, 15.3), (1.8, 15.9), (0, 15.9)], "B", 8, 10.5, 12)               # bocal da tampa
    fechar("item_drum", b, vs, {"fixo": (f, None)}, H4)


def tambor_grande():
    familia("mecanica")
    vs = vistas1(41, 0, 16)
    b = Model(1)
    for x in (0, 13):                                                            # gaiola: 4 colunas, base e tampo
        for z in (0, 13):
            b.part("coluna", "F", (x + .5, x + 2.5), (0, 16), (z + .5, z + 2.5), style="rivet")
            for y in (0, 13):
                b.part("canto", "B", (x, x + 3), (y, y + 3), (z, z + 3), style="rivet")
    for y in ((.5, 2), (14, 15.5)):
        for z in ((.5, 2), (14, 15.5)):
            b.part("travessa", "F", (3, 13), y, z)
        for x in ((.5, 2), (14, 15.5)):
            b.part("travessa", "F", x, y, (3, 13))
    frente_tambor(b, .5)
    f = PM().turn([(6.4, .6), (6.8, 1.4), (6.8, 14.6), (6.4, 15.2), (5.6, 15.4), (5.4, 14.9), (0, 14.9)], "S", segs=24)
    for y in (3.2, 7.4, 11.6):
        f.turn([(6.8, y), (7.2, y + .1), (7.2, y + .9), (6.8, y + 1)], "B", segs=24)
    f.turn([(2.4, 14.9), (2.4, 15.6), (1.6, 16), (0, 16)], "B", 8, 8, 14)
    fechar("item_drum_large", b, vs, {"fixo": (f, None)}, H4)


def plataforma():
    familia("mecanica")
    vs = vistas1(51, 0, 3)
    t = vs["top"]
    t.bevel(.5, 15.5, .5, 15.5, F)
    t.bevel(1.5, 14.5, 1.5, 14.5, M, inset=True)
    for a in (5, 11):
        for x, z in ((a, 1), (a, 15), (1, a), (15, a)):
            t.rivet(x, z, F, big=False)
    b = Model(1)
    b.body("base", (.5, 15.5), (0, 2), (.5, 15.5), mat="F")
    for x in (0, 13):
        for z in (0, 13):
            b.part("canto", "B", (x, x + 3), (0, 3), (z, z + 3), style="rivet")
    for lo in (0, 15):                                                           # soleiras claras nos 4 lados
        b.part("soleira", "S", (5, 11), (.5, 2.5), (lo, lo + 1), style="fins")
        b.part("soleira", "S", (lo, lo + 1), (.5, 2.5), (5, 11), style="fins")
    f = PM().turn([(6.6, 2), (6.6, 2.7), (6.3, 3), (5.7, 3), (5.5, 2.4)], "S", segs=32)                  # trilho
    f.turn([(3, 2), (3, 2.8), (2.6, 3.2), (0, 3.2)], "B", segs=24)
    nucleo = PM().turn([(1.9, 3.22), (1.7, 3.5), (0, 3.5)], "Z", segs=20, glow=True)                   # recebe cor no jogo
    aro = PM().turn([(5.2, 2.5), (5.2, 3.3), (4, 3.3), (4, 2.5)], "B", segs=32)      # gira no eixo Y
    seta = PM()
    for k in range(3):
        a = math.radians(k * 120)
        seta = seta.merged(PM().tbox((10.9, 2.6, 7), (14.4, 3.7, 9), "S").rotated("y", k * 120, (8, 0, 8)))
    brilho = PM()
    for k in range(3):
        brilho = brilho.merged(PM().tbox((11.6, 3.72, 7.4), (13.7, 3.95, 8.6), "Z", "plain", glow=True).rotated("y", k * 120, (8, 0, 8)))
    amb = PM().turn([(1.9, 3.22), (1.7, 3.5), (0, 3.5)], "A", segs=20, glow=True)
    for k in range(3):
        amb = amb.merged(PM().tbox((11.6, 3.72, 7.4), (13.7, 3.95, 8.6), "A", "glow", glow=True).rotated("y", k * 120, (8, 0, 8)))
    fechar("transport_pad", b, vs, {"fixo": (f, None), "aro": (aro.merged(seta), None), "nucleo": (nucleo, None, False),
                                    "brilho": (brilho, None, False), "icone": (amb, None)}, ONE)


# ============================================================================================ ceramica
def vistas_c(seed, y0, y1):
    """Rodape de titanio e painel de ceramica rebaixado nos 4 lados."""
    vs = base_views((y0, y1), seed)
    for k in ("front", "back", "end_l", "end_r"):
        v = vs[k]
        v.bevel(2, 14, y0 + 1.5, y1 - 1, W3)
        v.grad(2, 14, y0 + 1.5, y1 - 1, 1, .9)
    return vs


def tela(w, h, fn):
    im = Image.new("RGBA", (w, h), (12, 26, 34, 255))
    fn(im)
    return im


def pinta(im, x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1):
            if 0 <= x < im.size[0] and 0 <= y < im.size[1]:
                im.putpixel((x, y), tuple(c) + (255,))


def quadro(key, im, x0, x1, y0, y1, z):
    """Face acesa com imagem propria, virada para a frente."""
    IMGS[key] = im
    m = PM()
    m.add([(x1, y1, z), (x1, y0, z), (x0, y0, z), (x0, y1, z)], [(1, 0), (1, 1), (0, 1), (0, 0)], key, True)
    return m


def _x(m):
    """Malha feita em volta do eixo Z vira em volta do eixo X (z continua sendo o comprimento, medido a partir de bx 8)."""
    return m.rotated("y", 90, (8, 0, 8))


def _arco(r, x0, x1, mat, e, y):
    return _x(meia(PM().turnz([(r, x0), (r, x1), (r - e, x1), (r - e, x0), (r, x0)], mat, 8, y, 24), y))


def grande(name, escala, desloc):
    """O modelo do item passa de 1 bloco: encolhe e centraliza (em blocos)."""
    p = os.path.join(ASSETS, "models", "item", name + ".json")
    j = json.load(open(p, encoding="utf-8"))
    j["transform"] = {"origin": "corner", "scale": [escala] * 3, "translation": desloc}
    write_json(p, j)


def so_mestra(name, quando):
    """Bloco de varias casas: so a casa mestra tem modelo."""
    write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"multipart": [
        {"when": {"facing": f, **quando}, "apply": {"model": "modtek:block/" + name, **({"y": y} if y else {})}}
        for f, y in (("north", 0), ("south", 180), ("east", 90), ("west", 270))]})


def pe_de_mesa(m, x):
    """Coluna larga com sapata: a mesa se apoia em duas."""
    return m.tbox((x - 5, 0, 2.5), (x + 5, 1.5, 13.5), "T").tbox((x - 2.5, 1.5, 4.5), (x + 2.5, 8.5, 11.5), "W").tbox((x - 3.5, 7, 3.5), (x + 3.5, 8.5, 12.5), "B")


def cirurgia():
    """2 blocos de largura (bx 0..32), cabeceira em bx 0. O corpo deita por cima do colchao (y 12,5)."""
    familia("medica")
    obj3d.FACE_RETA[0] = False
    vs = vistas_c(61, 0, 8)
    b = Model(1)
    b.part("caixa", "T", (12.2, 15.8), (2.5, 6.5), (5, 11))                      # comando pendurado entre os pes
    m = PM()
    pe_de_mesa(m, 7)
    pe_de_mesa(m, 25)
    m.tbox((9.5, 3.5, 6.8), (22.5, 5.5, 9.2), "B")                               # travessa
    m.tbox((.5, 8.5, 1), (31.5, 10.5, 15), "W")                                  # tampo
    m.tbox((.2, 9, .6), (31.8, 10, 15.4), "T")                                   # borda petroleo
    m.tbox((9.5, 10.5, 3), (30.5, 12.5, 13), "N").tbox((2, 10.5, 3), (8.8, 12.8, 13), "W")     # colchao e travesseiro
    for z in (1.1, 13.9):                                                        # trilhos do arco
        m.tbox((1, 10.5, z), (31, 11.3, z + 1), "S")
    # monitor num braco na cabeceira, virado para quem opera
    m.cyl((2, 10, 14.2), (2, 21, 14.2), .6, "S", 8).tbox((.4, 17, 12.6), (9.4, 23.5, 13.8), "K")

    def sinais(im):
        for i, y in enumerate((5, 5, 5, 2, 8, 4, 5, 5, 5, 5, 3, 7, 5, 5)):
            pinta(im, i + 1, y, i + 2, y + 1, RAMP["I"][3])
        pinta(im, 1, 1, 6, 2, RAMP["V"][2])
        pinta(im, 9, 1, 13, 2, RAMP["I"][2])
    m = m.merged(quadro("tela_cir", tela(16, 11, sinais), .9, 8.9, 17.5, 23, 12.55))
    # arco do scanner: modelado em bx 8, corre ao longo da mesa
    a = _arco(8.1, 6.6, 9.4, "W", 1.3, 11.2).merged(_arco(8.2, 7.5, 8.5, "B", .3, 11.2))
    a.tbox((6.2, 10.6, -.4), (9.8, 12.6, 1.6), "T").tbox((6.2, 10.6, 14.4), (9.8, 12.6, 16.4), "T")
    a.tbox((6.6, 18.7, 5.2), (9.4, 21, 10.8), "T")
    olho = PM().tbox((7.2, 18.3, 6), (8.8, 18.7, 10), "Z", glow=True)
    olho_i = PM().tbox((7.2, 18.3, 6), (8.8, 18.7, 10), "I", glow=True)
    fechar("advanced_surgery_station", b, vs, {"fixo": (m, None), "arco": (a, None), "olho": (olho, None, False), "olho_icone": (olho_i, None)}, H4)
    so_mestra("advanced_surgery_station", {"part": "left"})
    grande("advanced_surgery_station", .56, [.5, .1, .22])


def criogenica():
    """Capsula deitada de 2 blocos. Cuba embaixo, tampa de vidro que abre para tras (dobradica em y 8,3, z 15,3)."""
    familia("medica")
    obj3d.FACE_RETA[0] = False
    vs = vistas_c(71, 0, 7)
    b = Model(1)
    b.part("fundo", "T", (6, 15.9), (0, 1), (3, 13))
    m = PM()
    m.tbox((3, 0, 2.5), (29, 1.2, 13.5), "B")
    m.tbox((1, 1.2, 1), (31, 6.6, 15), "W", styles={"up": None})
    m.tbox((.6, 2.4, .6), (31.4, 3.8, 15.4), "T")                                # faixa petroleo em volta
    for z in (.2, 14):                                                           # borda da cuba
        m.tbox((.4, 6.4, z), (31.6, 8, z + 1.8), "T")
    for x in (.4, 29.8):
        m.tbox((x, 6.4, 2), (x + 1.8, 8, 14), "T")
    m.tbox((2.2, 6.6, 2), (29.8, 7.4, 14), "N").tbox((2.6, 7.4, 3.4), (8, 8, 12.6), "W")
    for x in (6, 16, 26):
        m.cyl((x - 1.3, 8.3, 15.3), (x + 1.3, 8.3, 15.3), .8, "B", 10)
    # garrafas de nitrogenio no pe da capsula
    for z in (4.6, 11.4):
        m.tbox((31.2, 1.6, z - 1.9), (32, 9.5, z + 1.9), "I")

    def frio(im):
        pinta(im, 1, 1, 9, 2, RAMP["I"][3])
        for x, h in ((1, 3), (3, 5), (5, 4), (7, 2), (9, 6), (11, 3), (13, 4)):
            pinta(im, x, 9 - h, x + 1, 9, RAMP["I"][2])
        pinta(im, 12, 1, 15, 2, RAMP["V"][2])
    m.tbox((11.5, 1.8, .3), (20.5, 6.2, 1), "K")
    m = m.merged(quadro("tela_cri", tela(16, 10, frio), 12, 20, 2.1, 5.9, .25))
    arco = lambda x0, x1, mat, e, r=7: _arco(r, x0, x1, mat, e, 8)
    tampa = arco(1, 3.4, "W", 1.1).merged(arco(14.8, 17.2, "W", .8), arco(28.6, 31, "W", 1.1), arco(15.6, 16.4, "B", .2, 7.06))
    tampa.tbox((1, 8, .7), (31, 9, 1.7), "W").tbox((1, 8, 14.3), (31, 9, 15.3), "W").tbox((13.5, 8.1, .2), (18.5, 9.1, .8), "B")
    ponta = lambda x: _x(meia(PM().turnz([(0, x), (6, x)], "T", 8, 8, 24).turnz([(6, x + .5), (0, x + .5)], "T", 8, 8, 24), 8))
    tampa = tampa.merged(ponta(1.4), ponta(30.1))
    vidro = PM()
    for x0, x1 in ((3.4, 14.8), (17.2, 28.6)):
        vidro.lathe_z(8, 8, [(6.6, x0), (6.6, x1)], tile("S", 5, 11, "glass_t"), segs=24)
    vidro = _x(meia(vidro, 8))
    fechar("cryo_chamber", b, vs, {"fixo": (m, None), "tampa": (tampa, None), "vidro": (vidro, None, True, "minecraft:translucent")}, H4)
    so_mestra("cryo_chamber", {"part": "left"})
    grande("cryo_chamber", .56, [.5, .2, .22])


def skin():
    """Cabine de 3x3x3 em volta da casa mestra: bx -16..32, y 0..48, z -16..32. O corpo fica de pe no disco do meio (y 6)."""
    familia("medica")
    obj3d.FACE_RETA[0] = True
    vs = vistas_c(81, 0, 8)
    oct_ = math.pi / 8
    b = Model(1)
    b.part("nucleo", "B", (2, 14), (.2, 1.2), (2, 14))
    m = PM()
    # plataforma de 8 lados, degrau claro e disco onde o corpo fica
    m.lathe(8, 8, [(24.5, 0), (24.5, 2.6), (23, 2.6)], band("T"), segs=8, a0=oct_)
    m.lathe(8, 8, [(22.6, 2.6), (22.6, 4.6), (21.6, 5), (0, 5)], band("W"), segs=8, a0=oct_)
    m.lathe(8, 8, [(10.6, 5), (10.6, 5.5), (9.6, 5.5)], band("B"), segs=8, a0=oct_)
    m.lathe(8, 8, [(9.4, 5), (9.4, 6), (0, 6)], band("T"), segs=8, a0=oct_)
    # duas colunas atras e o painel de medidas entre elas
    for x in (-12, 22):
        m.tbox((x, 5, 21), (x + 6, 43, 27.5), "W").tbox((x - .6, 5, 20.4), (x + 6.6, 10, 28), "T").tbox((x - .6, 38, 20.4), (x + 6.6, 43, 28), "T")
        m.tbox((x + 2.4, 12, 20.7), (x + 3.6, 36, 21.1), "I", glow=True)          # filete de luz
    m.tbox((-6, 7, 25), (22, 41, 27), "T").tbox((-4.6, 8.4, 24.5), (20.6, 39.6, 25), "K")

    def medidas(im):
        w, h = im.size
        for y in range(4, h, 6):
            pinta(im, 0, y, w, y + 1, (20, 44, 54))
        for x in range(5, w, 6):
            pinta(im, x, 0, x + 1, h, (20, 44, 54))
        c, k = RAMP["I"][1], RAMP["I"][3]
        for x0, y0, x1, y1 in ((20, 8, 31, 19), (19, 21, 32, 38), (13, 21, 18, 38), (33, 21, 38, 38), (19, 40, 25, 58), (26, 40, 32, 58)):
            for x in range(x0, x1):
                pinta(im, x, y0, x + 1, y0 + 1, c)
                pinta(im, x, y1 - 1, x + 1, y1, c)
            for y in range(y0, y1):
                pinta(im, x0, y, x0 + 1, y + 1, c)
                pinta(im, x1 - 1, y, x1, y + 1, c)
        for y in range(8, 58, 5):
            pinta(im, 3, y, 6 if y % 10 else 8, y + 1, k)
    m = m.merged(quadro("tela_med", tela(50, 62, medidas), -4.6, 20.6, 8.4, 39.6, 24.45))
    # coroa: anel de 8 lados com luz por baixo
    m.lathe(8, 8, [(18.5, 43.4), (24, 43), (24.4, 45), (23.4, 48), (19.4, 48), (18.5, 46.5), (18.5, 43.4)], band("W"), segs=8, a0=oct_)
    m.lathe(8, 8, [(24.55, 44.6), (24.55, 45.8)], band("T"), segs=8, a0=oct_)
    m.lathe(8, 8, [(21.8, 43.05), (20, 43.05)], band("I", True), segs=8, glow=True, a0=oct_)
    # tanques de tinta, dois de cada lado
    for x, z, t in ((-11.5, 3.5, "r"), (-11.5, 12.5, "y"), (27.5, 3.5, "g"), (27.5, 12.5, "u")):
        m.turn([(3.4, 5), (3.4, 7), (3, 7)], "T", x, z).turn([(2.9, 7), (2.9, 18)], t, x, z).turn([(3, 18), (3.4, 18), (3.4, 20.5), (1.6, 21.6), (0, 21.6)], "W", x, z)
        m.cyl((x, 21.6, z), (x, 24, z), .8, "B", 8)
    for x, s in ((-11.5, 1), (27.5, -1)):                                        # canos dos tanques ate as colunas
        m.cyl((x, 23.6, 3.5), (x, 23.6, 21), .8, "B", 8)
    # comando na frente, a esquerda
    m.tbox((-11, 5, -10), (-5, 13, -5), "W").tbox((-11.5, 5, -10.5), (-4.5, 6.5, -4.5), "T")

    def paleta(im):
        for i, k in enumerate("ryguIW"):
            x, y = 2 + (i % 3) * 5, 2 + (i // 3) * 5
            pinta(im, x, y, x + 4, y + 4, RAMP[k][2])
            pinta(im, x, y, x + 4, y + 1, RAMP[k][3])
    p = PM().tbox((-12.5, 13, -10.8), (-3.5, 20, -9.6), "T").merged(quadro("tela_pal", tela(18, 13, paleta), -11.9, -4.1, 13.6, 19.4, -10.85))
    m = m.merged(p.rotated("x", 38, (0, 13, -10)))
    # tanque de metal na frente, a direita: pe, tampa, tres hastes e o cano ate os tanques de tras
    mx, mz = 24, -7.5
    m.turn([(4, 5), (4, 6.6), (3.5, 7), (0, 7)], "T", mx, mz).turn([(3.5, 21), (4, 21), (4, 23), (2.4, 24.2), (0, 24.2)], "W", mx, mz).turn([(4.1, 21.4), (4.1, 22.2)], "B", mx, mz)
    for i in range(3):
        ang = math.radians(90 + 120 * i)
        hx, hz = mx + 3.6 * math.cos(ang), mz + 3.6 * math.sin(ang)
        m.cyl((hx, 6.6, hz), (hx, 21.2, hz), .4, "B", 6)
    m.hose([(mx, 23.8, mz), (mx + .3, 26, mz + 1.5), (mx + 2, 26.4, mz + 5), (27.5, 25, 1), (27.5, 23.6, 3.5)], .8, "B")
    vd = PM()
    liso = Image.new("RGBA", (4, 28), (214, 236, 242, 34))                        # sem reflexo: ele se repetiria em cada lado do tubo
    liso.paste((236, 248, 252, 120), (0, 0, 4, 1))
    liso.paste((236, 248, 252, 120), (0, 27, 4, 28))
    IMGS["vidro_liso"] = liso
    vd.lathe(mx, mz, [(3.2, 7), (3.2, 21)], "vidro_liso", segs=12)
    # braco de pintura: desce da coroa por fora do corpo e aponta para o meio
    a = PM().tbox((21, 40, 5), (25.5, 43, 11), "T").cyl((23.2, 26, 8), (23.2, 40, 8), 1.1, "S", 10)
    a.tbox((21.4, 21.5, 5.6), (25, 27, 10.4), "W").tbox((21.2, 23.4, 5.4), (25.2, 25, 10.6), "T")
    a.cyl((18.6, 24, 8), (21.6, 24, 8), 1, "B", 8).cyl((17.6, 24, 8), (18.6, 24, 8), .6, "I", 8, glow=True)
    # cabo do chao: 1 bloco ao longo de z
    c = PM().tbox((6.2, 0, 0), (9.8, 1, 16), "B").tbox((6.9, 1, 0), (9.1, 1.6, 16), "T")
    fechar("android_skin_station", b, vs, {"fixo": (m, None), "braco": (a, None), "cabo": (c, None, False), "vidro": (vd, None, True, "minecraft:translucent")}, H4)
    so_mestra("android_skin_station", {"x": "1", "y": "0", "z": "1"})
    grande("android_skin_station", .32, [.34, .02, .34])


def prototipo():
    """Suporte do Prototipo (Era 1): base larga, coluna atras e o gancho que segura o corpo pelos ombros. Frente em bz 0."""
    familia("calor")
    vs = vistas1(83, 0, 3)
    b = Model(1)
    b.body("base", (1, 15), (0, 2.2), (1, 15), mat="F")
    b.part("borda", "B", (.6, 15.4), (2.2, 3), (12, 15.4), style="rivet")
    m = PM()
    m.turn([(6, 2.2), (6, 3), (5.2, 3.3), (0, 3.3)], "M", 8, 8, 24).turn([(6.3, 2.2), (6.3, 2.8), (5.9, 2.8)], "B", 8, 8, 24)     # disco onde ele pisa
    m.tbox((6.4, 3, 11.8), (9.6, 29, 14.2), "F")                                 # coluna
    for y in (4, 16, 26.6):
        m.tbox((5.8, y, 11.4), (10.2, y + 1.6, 14.6), "B")
    m.tbox((1.4, 23.4, 11.2), (14.6, 25.8, 13), "S")                              # travessa dos ombros
    for x in (2.2, 13.8):
        m.cyl((x, 24.6, 8.6), (x, 24.6, 12), .9, "B", 10)
    for x, r in ((4.2, 2.6), (12.4, 1.9)):                                        # duas engrenagens atras da base
        m.turnz([(0, 14.4), (r, 14.4), (r, 15.4), (0, 15.4)], "B", x, 4.4, 12)
    m.hose([(8, 28.6, 13), (12.6, 29.4, 13), (13.6, 20, 14), (12.4, 6, 14.6)], .5, "C")
    luz = PM().cyl((8, 29, 13), (8, 30.6, 13), 1, "Z", 10, glow=True)
    fechar("body_prototype", b, vs, {"fixo": (m.merged(luz), None)}, H4)
    grande("body_prototype", .52, [.5, .05, .5])


TODOS = {"atomized_engine": motor, "item_drum": tambor, "item_drum_large": tambor_grande, "transport_pad": plataforma,
         "advanced_surgery_station": cirurgia, "cryo_chamber": criogenica, "android_skin_station": skin, "body_prototype": prototipo}


def folha():
    """previa_fase1.png: os 7 lado a lado (iso frente) e em tamanho de jogo."""
    ims = [Image.open(os.path.join(HERE_B, n, f"previa_{n}.png")) for n in TODOS]
    q = [i.crop((0, 0, i.size[0] // 2, (i.size[1] - 280) // 2)) for i in ims]
    w, h = 520, 520
    out = Image.new("RGB", (w * 4, h * ((len(q) + 3) // 4)), (30, 33, 39))
    for i, im in enumerate(q):
        im.thumbnail((w, h))
        out.paste(im, ((i % 4) * w, (i // 4) * h))
    out.save(os.path.join(HERE_B, "previa_fase1.png"))


def movimento():
    """previa_fase1_movimento.png: as pecas moveis nas poses do jogo (mesmas contas dos renderizadores, x local = 16 - bx)."""
    def gz(tr, deg, x, y):
        a = math.radians(deg)
        R, p = np.array([[math.cos(a), -math.sin(a), 0], [math.sin(a), math.cos(a), 0], [0, 0, 1]]), np.array([x, y, 0])
        return [((v - p) @ R.T + p, uv, g) for v, uv, g in tr]

    mv = lambda tr, dx=0, dy=0, dz=0: [(v + np.array([dx, dy, dz]), uv, g) for v, uv, g in tr]

    def cena(n, fn):
        at, m = CENA[n]
        cubos = json.load(open(os.path.join(ASSETS, "models", "block", n + "_cubos.json"), encoding="utf-8"))
        return render([(cubos, 0.0), ({"tris": m["fixo"] + fn(m)}, 0.0)], at, (0.75, 0.8, -1.0), 16)
    ims = [cena("advanced_surgery_station", lambda m: mv(m["arco"] + m["olho_icone"], dx=-8)),
           cena("cryo_chamber", lambda m: m["tampa"]),
           cena("atomized_engine", lambda m: gz(m["volante"], 50, 8, 6.5) + mv(m["pistao_a"], dy=-1.6) + mv(m["pistao_b"], dy=1) + m["luz_icone"])]
    w, h = max(i.size[0] for i in ims), max(i.size[1] for i in ims)
    out = Image.new("RGB", (w * 4, h), (30, 33, 39))
    for i, im in enumerate(ims):
        out.paste(im, (i * w + (w - im.size[0]) // 2, h - im.size[1]))
    out.save(os.path.join(HERE_B, "previa_fase1_movimento.png"))


if __name__ == "__main__":
    for n in sys.argv[1:] or TODOS:
        TODOS[n]()
    folha()
    if not sys.argv[1:]:
        movimento()
