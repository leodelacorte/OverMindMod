"""
Visual novo das maquinas que ainda eram caixas lisas: Braco, Broca, Serra, Ceifadeira (Era 1) e Laser Quarry,
Sintetizador, Recicladora, Criogenica, Lixiviadora e Drone (Era 3). Corpo fixo em cubos + pecas moveis em malha,
desenhadas no jogo pelos renderizadores (as juntas/eixos estao anotados em cada peca).

Uso: python tools/automacao/gerar_automacao.py [nome...]
"""
import math
import sys

from pecas3d import *  # noqa: F401,F403
from pecas3d import H4, H6, ONE, PM, band, finish


# ============================================================================================ Era 1
def vistas1(seed, y0=1, y1=15):
    """Vistas da Era 1 iguais nos 4 lados: colunas, painel rebaixado, ventilacao e faixa de cima."""
    vs = make_views(1)
    for i, (k, v) in enumerate(vs.items()):
        v.fill(0, 16, 0, 16, DARK)
        if k == "top":
            v.bevel(.5, 15.5, .5, 15.5, F)
            v.bevel(2, 14, 2, 14, M, inset=True)
            v.streaks(2, 14, 2, 14, M, seed + i, .04)
            vent(v, 4, 12, 9, 13)
            for x in (3, 13):
                for z in (3, 13):
                    v.rivet(x, z, M, big=False)
            continue
        v.bevel(.5, 15.5, y0, y1, F)
        v.grad(.5, 15.5, y0, y1, 1.05, .88)
        panel(v, 2.5, 13.5, y0 + 5, y1 - 2, seed + i)
        vent(v, 4, 12, y0 + 1.5, y0 + 4)
        top_band(v, .5, 15.5, seed + 10 + i)
    return vs


def lampada(p0, p1, r=.9):
    """Luz de status: branca, recebe a cor no jogo (verde trabalhando, ambar parada). Devolve tambem a verde do icone."""
    return {"luz": (PM().cyl(p0, p1, r, "Z", 10, glow=True), None, False), "luz_icone": (PM().cyl(p0, p1, r, "V", 10, glow=True), None)}


def braco():
    """Pedestal redondo em degraus, contrapeso atras e mangueira de cobre: le como braco de longe."""
    familia("mecanica")
    vs = vistas1(11, 0, 3)
    b = Model(1)
    b.body("base", (1, 15), (0, 2), (3, 13), mat="F")                           # sapata em cruz
    b.body("base", (3, 13), (0, 2), (1, 15), mat="F")
    for x, z in ((1.5, 7), (12.5, 7), (7, 1.5), (7, 12.5)):
        b.part("parafuso", "B", (x, x + 2), (2, 2.5), (z, z + 2), style="rivet")
    b.part("caixa", "M", (5, 11), (1, 3), (.5, 1), style="rivet")
    anel = PM().turn([(6.4, 2), (6.4, 3.2), (5.6, 4.2), (0, 4.2)], "S").turn([(6.6, 2.6), (6.6, 3.2), (6.3, 3.2)], "B")
    torre = PM().turn([(4.8, 4.2), (4.8, 5.4), (4, 6), (0, 6)], "F")
    for x0, x1 in ((4, 6), (10, 12)):                                           # garfo do ombro
        torre.tbox((x0, 5.5, 5.5), (x1, 9.5, 10.5), "M", "rivet")
    torre.cyl((3.5, 7, 8), (12.5, 7, 8), 1.5, "B")                               # eixo do ombro (y 7)
    torre.tbox((6, 6, 10.5), (10, 10, 14.5), "F", "rivet").tbox((5.6, 7, 11.5), (10.4, 9, 13.5), "B")      # contrapeso
    baixo = PM().tbox((6.2, 6, 6.6), (9.8, 16, 9.4), "M", None)                  # antebraco; gira em (y 7, z 8)
    baixo.tbox((5.9, 8.5, 6.3), (10.1, 9.7, 9.7), "B", "rivet").tbox((5.9, 14, 6.3), (10.1, 15.2, 9.7), "B", "rivet")
    baixo.cyl((8, 8, 10.4), (8, 12, 10.3), 1.1, "F", 8).cyl((8, 12, 10.3), (8, 16, 10), .6, "S", 8)       # pistao
    baixo.cyl((5.5, 17, 8), (10.5, 17, 8), 2.4, "F").cyl((5, 17, 8), (11, 17, 8), 1.3, "B")               # cotovelo (y 17)
    baixo.cyl((4.8, 17, 8), (5, 17, 8), .8, "A", glow=True).cyl((11, 17, 8), (11.2, 17, 8), .8, "A", glow=True)
    cima = PM().tbox((6.7, 18, 6.8), (9.3, 24, 9.2), "M", None).tbox((6.4, 19, 6.5), (9.6, 20.2, 9.5), "B", "rivet")   # gira em (y 17, z 8)
    cima.hose([(9.3, 18, 9.6), (9.8, 20, 10.1), (9.5, 22.5, 9.9), (8.6, 24.4, 9.2)], .5, "C")            # mangueira
    cima.turn([(1.9, 24), (1.9, 25.4), (0, 25.4)], "B")
    cima.tbox((5, 25.4, 6.9), (11, 26.6, 9.1), "F", "rivet")                     # palma
    dedo = PM().tbox((5.1, 26.6, 7.2), (6.4, 28.6, 8.8), "S").tbox((5.7, 28.6, 7.2), (7, 30, 8.8), "S")
    dedo2 = dedo.rotated("y", 180, (8, 0, 8))
    luz = lampada((8, 2.2, .2), (8, 2.2, .55))
    pose_cima = cima.merged(dedo, dedo2).rotated("x", 100, (8, 17, 8))           # dobrado para o icone
    icone = torre.merged(baixo.merged(pose_cima).rotated("x", -28, (8, 7, 8))).rotated("y", 180, (8, 0, 8))
    finish("mechanical_arm", b, vs, {
        "anel": (anel, None), "torre": (torre, None, False), "baixo": (baixo, None, False), "cima": (cima, None, False),
        "dedo": (dedo, None, False), "dedo2": (dedo2, None, False), **luz, "icone": (icone, None)}, ONE)


def vistas_baixas(seed, y1):
    """Vistas de um corpo baixo (0..y1): viga embaixo e em cima, painel da familia no meio."""
    vs = make_views(1)
    for i, (k, v) in enumerate(vs.items()):
        v.fill(0, 16, 0, 16, DARK)
        if k == "top":
            v.bevel(.5, 15.5, .5, 15.5, F)
            v.bevel(1.5, 14.5, 1.5, 14.5, M)
            v.streaks(1.5, 14.5, 1.5, 14.5, M, seed)
            continue
        v.bevel(.5, 15.5, 0, y1, F)
        if y1 >= 5:
            v.bevel(1.5, 14.5, 1.5, y1 - 1, M)
            v.streaks(1.5, 14.5, 1.5, y1 - 1, M, seed + i)
            for x in (2, 14):
                v.rivet(x, y1 - .5, B, big=False)
                v.rivet(x, .75, B, big=False)
    return vs


def caixa_lateral(b, z0=4.5, y0=6):
    """Caixa de engrenagens dos dois lados; a escotilha de inspecao abre nela (x 15.5 no jogo)."""
    for x in ((.5, 2.5), (13.5, 15.5)):
        b.part("caixa_lateral", "F", x, (3, y0 + 7), (z0, z0 + 7), style="rivet")


def broca():
    """Barril deitado de tabuas com aros de latao num berco: silhueta redonda, broca em degraus na frente."""
    vs = vistas_baixas(21, 4) if not familia("mecanica") else None
    b = Model(1)
    for z in ((4, 6.5), (12, 14.5)):                                             # berco: duas sapatas
        b.body("berco", (1.5, 14.5), (0, 3), z, mat="F")
        for x in ((1.5, 3.5), (12.5, 14.5)):
            b.part("calco", "F", x, (3, 5.5), z, style="rivet")
    for x in ((4, 5.5), (10.5, 12)):
        b.part("longarina", "M", x, (.5, 2), (6.5, 12))
    caixa_lateral(b)
    b.part("saida", "B", (5, 11), (5, 11), (15.5, 16), style="rivet")
    b.part("boca", "K", (6, 10), (6, 10), (15.5, 16.5), style="hole")
    b.part("chamine", "C", (7, 9), (13.5, 18), (11, 13), style="pipe")           # escape
    b.part("chamine_aba", "B", (6.5, 9.5), (17, 18.5), (10.5, 13.5))
    colar = PM().turnz([(5.4, 4), (6.2, 5), (6.2, 14.5), (5.4, 15.5), (0, 15.5)], "M")
    for z in (5.4, 9.2, 13):
        colar.turnz([(6.2, z), (6.7, z), (6.7, z + 1.4), (6.2, z + 1.4)], "B")
    colar.turnz([(0, 1.4), (5, 1.4), (5, 4.2)], "F").turnz([(5, 2), (5.6, 2), (5.6, 3.2), (5, 3.2)], "B")
    ponta = PM()                                                                 # gira no eixo Z em (8, 8); avanca em Z
    for i, (rr, z0, z1) in enumerate(((4.2, -1, 1.5), (3.5, -2.8, -1), (2.8, -4.4, -2.8), (2, -5.9, -4.4), (1.2, -7.3, -5.9), (.5, -8.4, -7.3))):
        ponta = ponta.merged(PM().turnz([(0, z0), (rr, z0), (rr, z1), (0, z1)], "B" if i % 2 else "S", segs=8).rotated("z", i * 22.5, (8, 8, 0)))
    for i, rr in enumerate((4.6, 3.9, 3.2)):                                     # dentes
        d = PM()
        for k in range(4):
            d = d.merged(PM().tbox((8 + rr - 1.1, 7.2, -.6 - 1.7 * i), (8 + rr + .4, 8.8, .6 - 1.7 * i), "S").rotated("z", k * 90 + i * 30, (8, 8, 0)))
        ponta = ponta.merged(d)
    luz = lampada((8, 13.9, 4.2), (8, 13.9, 4.95))
    colar.tbox((6.5, 12.6, 4.5), (9.5, 15, 6.5), "F", "rivet")                    # suporte da luz
    finish("mechanical_drill", b, vs, {"colar": (colar, None), "ponta": (ponta, None), **luz}, H6)


def disco_dentado(cx, cy, cz, r, n=12, w=.5):
    """Lamina circular dentada no plano YZ (eixo X)."""
    m = PM()
    rim = []
    for i in range(n):
        a0, a1 = 2 * math.pi * i / n, 2 * math.pi * (i + .8) / n
        rim += [(r * .88, a0), (r, a1)]
    P = lambda rr, a, x: (x, cy + rr * math.sin(a), cz + rr * math.cos(a))
    im, im2 = band("S"), band("M")
    for (r0, a0), (r1, a1) in zip(rim, rim[1:] + [(rim[0][0], rim[0][1] + 2 * math.pi)]):
        for x, s in ((cx - w, -1), (cx + w, 1)):
            m.add_out([P(r * .62, a0, x), P(r0, a0, x), P(r1, a1, x), P(r * .62, a1, x)], [(0, .9), (0, .1), (1, .1), (1, .9)], im, False, (s, 0, 0))
            m.add_out([P(0, a0, x), P(r * .62, a0, x), P(r * .62, a1, x), P(0, a1, x)], [(0, .9), (0, .3), (1, .3), (1, .9)], im2, False, (s, 0, 0))
        am = (a0 + a1) / 2
        m.add_out([P(r0, a0, cx - w), P(r0, a0, cx + w), P(r1, a1, cx + w), P(r1, a1, cx - w)], [(0, 0), (0, .2), (1, .2), (1, 0)], im, False,
                  (0, math.sin(am), math.cos(am)))
    return m


def serra():
    """Mesa de serraria: corpo baixo de madeira, lamina enorme passando por cima e motor redondo atras."""
    familia("mecanica")
    vs = vistas_baixas(31, 8)
    b = Model(1)
    b.body("corpo", (1, 15), (0, 8), (8, 15.5), mat="F")
    for x0, x1 in ((1, 6), (10, 15)):                                           # bochechas: a lamina passa no meio
        b.body("bochecha", (x0, x1), (0, 8), (1.5, 8), mat="F", out=("north", "east" if x0 == 1 else "west"), tiles={"up": ("M", None)})
        b.part("friso", "B", (x0, x1), (8, 8.5), (1, 2), style=None)
    b.part("calha", "S", (6, 10), (0, 1), (1.5, 8))
    b.part("tampo", "S", (1, 15), (8, 9), (8, 15.5), style="rivet")
    b.part("saida", "B", (5, 11), (3, 8), (15.5, 16), style="rivet")
    b.part("boca", "K", (6, 10), (3.5, 7.5), (15.5, 16.5), style="hole")
    b.part("poste_luz", "F", (2.5, 4.5), (6.5, 9.5), (1.2, 1.5))
    lamina = disco_dentado(8, 8, 1.5, 7.4)                                       # gira no eixo X em (y 8, z 1.5)
    lamina.cyl((6.2, 8, 1.5), (9.8, 8, 1.5), 2, "B").cyl((5.9, 8, 1.5), (10.1, 8, 1.5), 1, "S")
    guarda = PM().cyl((3.5, 11.5, 11.8), (12.5, 11.5, 11.8), 3, "M")             # motor deitado com aros
    for x in (4.2, 7.2, 10.2):
        guarda.cyl((x, 11.5, 11.8), (x + 1.4, 11.5, 11.8), 3.4, "B")
    guarda.tbox((7, 14, 1), (9, 15.6, 12), "F", "rivet").tbox((6.6, 13, 6.5), (9.4, 16.2, 8), "B", "rivet")   # braco da capa
    luz = lampada((3.5, 8, .9), (3.5, 8, 1.6))
    finish("mechanical_saw", b, vs, {"lamina": (lamina, None), "guarda": (guarda, None), **luz}, H4)


def ceifadeira():
    """Carroca de colheita: rodas, rolo na frente e um funil de madeira aberto em cima."""
    familia("mecanica")
    vs = vistas_baixas(41, 9)
    b = Model(1)
    b.body("corpo", (1.5, 14.5), (2, 9), (5, 15.5), mat="F")
    for i, (o, y) in enumerate(((3, 9), (2, 11), (1, 13), (0, 15))):             # funil que abre em degraus
        t = 1
        for x in ((o, o + t), (16 - o - t, 16 - o)):
            b.part("funil", "M", x, (y, y + 2), (5 + o, 16 - o))
        for z in ((4 + o, 5 + o), (16 - o - t, 16 - o)):
            b.part("funil", "M", (o, 16 - o), (y, y + 2), z)
    b.part("aro_funil", "B", (0, 16), (17, 17.5), (4, 5))
    b.part("aro_funil", "B", (0, 16), (17, 17.5), (15, 16))
    b.part("aro_funil", "B", (0, 1), (17, 17.5), (5, 15))
    b.part("aro_funil", "B", (15, 16), (17, 17.5), (5, 15))
    b.part("palha", "P", (3.5, 12.5), (10, 13), (8.5, 12.5), style="thread")
    for x0, x1 in ((.5, 1.5), (14.5, 15.5)):                                     # bracos que seguram o rolo
        b.part("braco", "M", (x0, x1), (4, 8), (-3, 5), style="rivet")
    b.part("grade", "K", (3, 13), (3, 8), (4.5, 5), style="hole")
    b.part("saida", "B", (5, 11), (3, 9), (15.5, 16), style="rivet")
    b.part("boca", "K", (6, 10), (4, 8), (15.5, 16.5), style="hole")
    b.part("luz_base", "F", (6.5, 9.5), (12, 15), (3.8, 4.2))
    rolo = PM().cyl((1.5, 5.5, -2), (14.5, 5.5, -2), .9, "F", 8)                 # gira no eixo X em (y 5.5, z -2)
    for x in (2, 8, 14):
        rolo.cyl((x - .4, 5.5, -2), (x + .4, 5.5, -2), 2.4, "B")
    for k in range(6):                                                           # ripas retas, como molinete de colheitadeira
        rolo = rolo.merged(PM().tbox((1.8, 8.3, -2.6), (14.2, 9.1, -1.4), "M").tbox((2, 9.1, -2.3), (14, 9.8, -1.7), "S").rotated("x", k * 60, (0, 5.5, -2)))
    luz = lampada((8, 13.3, 4), (8, 13.3, 4.9))
    finish("mechanical_harvester", b, vs, {"rolo": (rolo, None), **luz}, H4)


# ============================================================================================ Era 3
def gaiola(seed, torre):
    """Base grossa e o meio aberto, onde a maquina trabalha a vista. torre: 4 pernas que fecham para cima (sonda de
    perfuracao); senao: um portico unico atravessado, que deixa a frente e as costas livres."""
    vs = base_views((0, 16), seed)
    for k, v in vs.items():
        if k == "top":
            inset(v, 3, 13, 3, 13, seed + 7)
            slots(v, 4.5, 11.5, 4.5, 11.5, step=1.5, glow=False)
        else:
            slots(v, 4, 12, .75, 2.5, step=1, glow=False)
            slots(v, 4, 12, 13.75, 15.25, step=1, glow=True)
    b = Model(1)
    b.body("base", (.5, 15.5), (.5, 3), (.5, 15.5), mat="T")
    if torre:
        b.body("tampa", (3, 13), (13, 15.5), (3, 13), mat="T", tiles={"down": ("T", None)})
        b.part("friso", "W", (2.5, 13.5), (13.5, 14), (2.5, 13.5))
        for d, y in ((.5, (3, 6)), (1.5, (6, 9.5)), (2.5, (9.5, 13))):
            for x0 in (d, 14 - d):
                for z0 in (d, 14 - d):
                    b.part("perna", "T", (x0, x0 + 2), y, (z0, z0 + 2), style=None)
        for x0 in (0, 13):
            for z0 in (0, 13):
                b.part("sapata", "W", (x0, x0 + 3), (0, 1.5), (z0, z0 + 3))
    else:
        for x0 in (.5, 13):
            b.part("coluna", "T", (x0, x0 + 2.5), (3, 13), (5.5, 10.5), style="rivet")
            b.part("friso", "W", (x0 - .5 if x0 < 8 else x0 + .5, x0 + 2.5 if x0 > 8 else x0 + 2), (7, 8.5), (5, 11))
        b.body("tampa", (.5, 15.5), (13, 15.5), (4.5, 11.5), mat="T", tiles={"down": ("T", None)})
    return vs, b


def quarry():
    familia("avancada")
    vs, b = gaiola(51, True)
    b.part("boca", "K", (4.5, 11.5), (2.5, 3.5), (4.5, 11.5), style="hole")
    fixo = PM().turn([(3.2, 11.4), (4.2, 12), (4.2, 13), (0, 13)], "W").turn([(0, 10.2), (1.5, 11.4), (3.2, 11.4)], "T")
    fixo.turn([(4.4, 3.2), (4.4, 3.9), (3.4, 3.9), (3.4, 3.2)], "W")
    lente = PM().turn([(0, 4.6), (1.7, 7), (1.7, 8.4), (0, 10.4)], "Q", segs=6, glow=True)         # gira no eixo Y
    aro = PM()                                                                   # gira no eixo Y, ao contrario
    aro.turn([(4.9, 7.2), (4.9, 8.4), (4.1, 8.4), (4.1, 7.2), (4.9, 7.2)], "T", segs=24)
    for k in range(3):
        a = k * 2 * math.pi / 3
        x, z = 8 + 4.5 * math.cos(a), 8 + 4.5 * math.sin(a)
        aro.cyl((x, 6.6, z), (x, 9, z), .9, "W", 8).cyl((x, 6.2, z), (x, 6.6, z), .55, "Q", 8, glow=True)
    # silhueta propria (area 2): torre do laser no teto, com aletas de refrigeracao e o canhao apontado para baixo
    fixo.turn([(3.4, 15.5), (3.4, 16.3), (2.6, 16.6), (2.6, 19.2), (3.1, 19.5), (3.1, 20.2), (1.6, 20.8), (0, 20.8)], "T", segs=8)
    fixo.turn([(2.65, 17), (2.65, 18.6)], "Q", segs=8, glow=True)                 # janela do cristal do laser
    for k in range(4):
        a = k * math.pi / 2
        c, sn = math.cos(a), math.sin(a)
        fixo.tbox((8 + 2.5 * c - .3 - .9 * abs(c), 16.6, 8 + 2.5 * sn - .3 - .9 * abs(sn)),
                  (8 + 2.5 * c + .3 + .9 * abs(c), 19, 8 + 2.5 * sn + .3 + .9 * abs(sn)), "W")
    luz = lampada((8, 1.8, .1), (8, 1.8, .55))
    finish("laser_quarry", b, vs, {"fixo": (fixo, None), "lente": (lente, None), "aro": (aro, None), **luz}, ONE)


def sintetizador():
    familia("avancada")
    vs, b = gaiola(61, False)
    fixo = PM().turn([(4.4, 3), (4.4, 3.8), (3.2, 4.6), (2.2, 4.6), (0, 4.4)], "W").turn([(0, 4.5), (1.8, 4.5)][::-1], "Q", glow=True)
    fixo.turn([(0, 11.6), (2, 11.4), (3.2, 11.4), (4.4, 12.2), (4.4, 13)], "W").turn([(0, 11.35), (1.6, 11.35)], "Q", glow=True)
    for k in range(4):                                                           # 4 emissores inclinados para o centro
        a = math.pi / 4 + k * math.pi / 2
        c, s = math.cos(a), math.sin(a)
        fixo.cyl((8 + 4.6 * c, 4, 8 + 4.6 * s), (8 + 3.5 * c, 6, 8 + 3.5 * s), .55, "T", 8)
        fixo.cyl((8 + 3.5 * c, 6, 8 + 3.5 * s), (8 + 3.3 * c, 6.4, 8 + 3.3 * s), .35, "Q", 8, glow=True)
    aro = PM().turn([(4.6, 7.6), (4.6, 8.3), (4, 8.3), (4, 7.6), (4.6, 7.6)], "W", segs=24)        # sobe e desce varrendo o item
    aro.turn([(4.02, 8.2), (4.02, 7.7)], "Q", segs=24, glow=True)
    # silhueta propria (area 2): cupula de contencao no teto, com anel aceso e ponta de antena
    fixo.turn([(5.2, 15.5), (5.2, 16), (4.9, 17.2), (4.1, 18.3), (2.9, 19.1), (1.4, 19.6), (0, 19.7)], "W", segs=20)
    fixo.turn([(5.25, 16.1), (5.25, 16.7)], "Q", segs=20, glow=True)
    fixo.cyl((8, 19.6, 8), (8, 21, 8), .35, "T", 8).cyl((8, 21, 8), (8, 21.5, 8), .55, "Q", 8, glow=True)
    luz = lampada((8, 1.8, .1), (8, 1.8, .55))
    finish("matter_synthesizer", b, vs, {"fixo": (fixo, None), "aro": (aro, None), **luz}, ONE)


def tubos(name, seed, caps_mat, cor, extra):
    """Quimicas: corpo com nicho na frente e dois tubos de vidro; o liquido sobe e desce no jogo."""
    familia("quimica")
    if name == "cryo_plant":
        gelo()
    vs = base_views((0, 16), seed)
    for k in ("end_l", "end_r", "back"):
        inset(vs[k], 2, 14, 2, 14, seed + 5)
        slots(vs[k], 4, 12, 5, 11, step=1.5, glow=False)
    b = Model(1)
    b.body("fundo", (.5, 15.5), (.5, 15.5), (7, 15.5), mat="T")
    b.body("base", (.5, 15.5), (.5, 3), (.5, 7), mat="T", out=("north", "east", "west"))
    b.body("tampa", (.5, 15.5), (13, 15.5), (.5, 7), mat="T", out=("north", "east", "west", "up"), tiles={"down": ("T", None)})
    caps_white(b)
    fixo = PM()
    for cx in (5, 11):
        fixo.turn([(2.7, 3), (2.7, 4), (2.2, 4.3)], caps_mat, cx, 4).turn([(2.2, 11.7), (2.7, 12), (2.7, 13)], caps_mat, cx, 4)
    vidro = PM()
    for cx in (5, 11):
        vidro.lathe(cx, 4, [(2.15, 4), (2.15, 12)], tile("S", 4, 8, "glass_t"), segs=16)
    liq = lambda cx, m, h: PM().turn([(0, 4), (1.75, 4), (1.75, h), (0, h)], m, cx, 4, 14, glow=True)             # escala em Y a partir de y 4
    luz = lampada((8, 14.3, .1), (8, 14.3, .55))
    meshes = {"fixo": (fixo, None), "vidro": (vidro, None, True, "minecraft:translucent"), "liq_a": (liq(5, "Z", 12), None, False), "liq_b": (liq(11, "Z", 12), None, False),
              "liq_icone": (liq(5, "U", 10).merged(liq(11, cor, 8)), None), **luz}
    extra(b, vs, fixo, meshes)
    finish(name, b, vs, meshes, ONE)


def recicladora():
    def extra(b, vs, fixo, meshes):
        fixo.hose([(5, 15.4, 4), (5, 16.6, 4), (11, 16.6, 4), (11, 15.4, 4)], .6, "C").cyl((7.4, 16.6, 4), (8.6, 16.6, 4), 1, "B", 10)
        fixo.turn([(2.6, 15.5), (2.6, 17), (2, 17.5), (0, 17.5)], "S", 8, 10.5).turn([(2.8, 16), (2.8, 16.4), (2.5, 16.4)], "B", 8, 10.5)
        # silhueta propria (area 2): chamine de exaustao (lavador de gases) no canto de tras, com anel de latao e chapeu
        fixo.turn([(1.5, 15.5), (1.5, 22), (1.9, 22.2), (1.9, 22.8), (0, 22.8)], "T", 13, 13, 12)
        fixo.turn([(1.75, 18.5), (1.75, 19.2)], "B", 13, 13, 12).turn([(2.6, 23.4), (2.6, 23.8), (0, 24.6)], "S", 13, 13, 12)
        fixo.cyl((13, 22.8, 13), (13, 23.4, 13), .5, "T", 8)
    tubos("acid_recycler", 71, "B", "V", extra)


def gelo():
    RAMP["W"][:] = rampa("#4A6FA5", "#74A3CC", "#A9D3E8", "#CDEBF5", "#F0FCFF")


def criogenica():
    def extra(b, vs, fixo, meshes):
        fixo.turn([(4.4, 15.5), (4.4, 16.4), (3.8, 16.4), (3.8, 15.5)], "W", 8, 9.5, 24)
        fan_ = PM().turn([(1, 15.6), (1, 16.5), (0, 16.6)], "W", 8, 9.5, 10)     # gira no eixo Y em (8, 9.5)
        for k in range(5):
            fan_ = fan_.merged(PM().tbox((8.8, 15.8, 8.7), (11.6, 16, 10.3), "S").rotated("x", 18, (8, 15.9, 9.5)).rotated("y", k * 72, (8, 0, 9.5)))
        meshes["helice"] = (fan_, None)
        b.part("condensador", "S", (2, 14), (16, 21), (13, 15), style="vfins")     # condensador alto atras
        b.part("condensador", "W", (1.5, 14.5), (21, 22), (12.5, 15.5))
        for x in (2.5, 12.5):
            b.part("condensador", "W", (x, x + 1), (15.5, 21), (12, 13), style="pipe")
        for x in (1, 14):
            for z in range(8, 14, 2):
                b.part("aleta", "W", (x - .5, x + .5) if x == 1 else (x + .5, x + 1.5), (4, 12), (z, z + 1))
    tubos("cryo_plant", 81, "W", "Q", extra)


def lixiviadora():
    familia("quimica")
    vs = base_views((.5, 15.5), 41)
    for k in ("front", "end_l", "end_r", "back"):
        inset(vs[k], 1.5, 14.5, 1.5, 13, 42)
    slots(vs["back"], 3, 13, 3, 11, step=1.5, glow=False)
    b = Model(1)
    b.body("fundo", (.5, 15.5), (.5, 3), (.5, 15.5), mat="T", tiles={"up": ("K", None)})
    b.body("parede", (.5, 2.5), (3, 14), (.5, 15.5), mat="T", out=("east",), tiles={"west": ("K", None)})
    b.body("parede", (13.5, 15.5), (3, 14), (.5, 15.5), mat="T", out=("west",), tiles={"east": ("K", None)})
    b.body("parede", (2.5, 13.5), (3, 14), (13.5, 15.5), mat="T", out=("south",), tiles={"north": ("K", None)})
    for y in ((3, 5), (11, 14)):                                                 # parede da frente com janela
        b.body("parede", (2.5, 13.5), y, (.5, 2.5), mat="T", out=("north",), tiles={"south": ("K", None)})
    for x in ((2.5, 4), (12, 13.5)):
        b.body("parede", x, (5, 11), (.5, 2.5), mat="T", out=("north",), tiles={"south": ("K", None)})
    for x0, x1, z0, z1 in ((.5, 15.5, .5, 2.5), (.5, 15.5, 13.5, 15.5), (.5, 2.5, 2.5, 13.5), (13.5, 15.5, 2.5, 13.5)):
        b.part("borda", "W", (x0, x1), (14, 15.5), (z0, z1))
    b.part("moldura", "B", (3.5, 12.5), (11, 12), (0, .5), style="rivet")
    b.part("moldura", "B", (3.5, 12.5), (4, 5), (0, .5), style="rivet")
    for x in (3.5, 11.5):
        b.part("moldura", "B", (x, x + 1), (5, 11), (0, .5))
    vidro = PM().tbox((4.5, 5, .8), (11.5, 11, 1.2), "S", "glass_t")
    acido = PM().tbox((2.5, 3, 2.5), (13.5, 14.5, 13.5), "Z", "glow", glow=True)                  # escala em Y a partir de y 3
    pa = PM().cyl((8, 5, 8), (8, 18, 8), .6, "S", 8).turn([(2, 16.4), (2, 18.4), (1.2, 19), (0, 19)], "B", segs=12)      # agitador: gira no eixo Y
    for k in range(3):
        pa = pa.merged(PM().tbox((8.5, 6, 7.4), (12, 8, 8.6), "S").rotated("y", k * 120, (8, 0, 8)))
    ponte = PM().tbox((.5, 15.5, 6.5), (6.5, 16.5, 9.5), "T", "rivet").tbox((9.5, 15.5, 6.5), (15.5, 16.5, 9.5), "T", "rivet")
    ponte.turn([(2.6, 15.5), (2.6, 16.5), (.9, 16.5)], "T", segs=14)
    luz = lampada((8, 2, .1), (8, 2, .55))
    finish("leaching_vat", b, vs, {"vidro": (vidro, None, True, "minecraft:translucent"), "acido": (acido, None, False), "pa": (pa, None), "ponte": (ponte, None),
                                   **luz, "acido_icone": (PM().tbox((2.5, 3, 2.5), (13.5, 12.5, 13.5), "V", "glow", glow=True), None)}, ONE)


def drone():
    familia()
    vs = base_views((0, 16), 91, W3)
    b = Model(1)
    b.part("nucleo", "T", (6.5, 9.5), (3.5, 5), (6.5, 9.5))
    casco = PM().turn([(0, 2.4), (2.6, 2.4), (3.6, 3.4), (3.6, 4.6), (2.4, 5.8), (0, 6.2)], "W", segs=16)        # frente = z menor
    casco.turn([(3.75, 3.8), (3.75, 4.2), (3.5, 4.2)], "T", segs=16)
    casco.tbox((6.4, 3.5, 4.1), (9.6, 4.6, 5), "K").tbox((6.9, 3.8, 3.95), (9.1, 4.3, 4.2), "Q", "glow", glow=True)     # visor
    casco.turn([(0, 1.9), (1.2, 2), (1.4, 2.4)], "Q", segs=12, glow=True)                                          # propulsor
    casco.cyl((8, 6, 9), (8, 8, 9.4), .15, "T", 6).cyl((8, 8, 9.4), (8, 8.4, 9.5), .3, "A", 6, glow=True)           # antena
    for k in range(4):
        a = 45 + 90 * k
        arm = PM().tbox((10.8, 4, 7.4), (14, 4.8, 8.6), "T").cyl((14.6, 3.6, 8), (14.6, 5.6, 8), .9, "T", 8)
        arm.turn([(2.9, 4.6), (2.9, 5.6), (2.5, 5.6), (2.5, 4.6), (2.9, 4.6)], "W", 14.6, 8, 18)
        arm.turn([(2.93, 4.9), (2.93, 5.2)], "Q", 14.6, 8, 18, glow=True)
        casco = casco.merged(arm.rotated("y", a, (8, 0, 8)))
    for s in (-1, 1):                                                            # ganchos que seguram o bloco
        casco.cyl((8 + s * 2, 2.6, 8), (8 + s * 2.8, .8, 8), .3, "T", 6).cyl((8 + s * 2.8, .8, 8), (8 + s * 1.9, -.4, 8), .3, "T", 6)
    helice = PM().tbox((5.7, 5.7, 7.65), (10.3, 5.85, 8.35), "S").tbox((7.65, 5.7, 5.7), (8.35, 5.85, 10.3), "S").turn([(.5, 5.5), (.5, 6.1), (0, 6.2)], "T", segs=8)
    pronto = casco
    for k in range(4):
        a = math.radians(45 + 90 * k)
        pronto = pronto.merged(helice.shifted(6.6 * math.cos(a), 0, -6.6 * math.sin(a)))
    finish("ai_drone", b, vs, {"casco": (casco, None, False), "helice": (helice, None, False), "inteiro": (pronto, None)}, None, item=False)


ALL = {"braco": braco, "broca": broca, "serra": serra, "ceifadeira": ceifadeira, "quarry": quarry, "sintetizador": sintetizador,
       "recicladora": recicladora, "criogenica": criogenica, "lixiviadora": lixiviadora, "drone": drone}


def folha():
    """Uma imagem com todas as maquinas lado a lado (vista de frente-cima)."""
    ims = []
    for n in ("mechanical_arm", "mechanical_drill", "mechanical_saw", "mechanical_harvester", "ai_drone",
              "laser_quarry", "matter_synthesizer", "acid_recycler", "cryo_plant", "leaching_vat"):
        p = os.path.join(HERE, n, "previa_" + n + ".png")
        if os.path.exists(p):
            im = Image.open(p)
            sh = max(260, 0) + 20
            im = im.crop((0, 0, im.size[0] // 2, (im.size[1] - sh) // 2))
            im.thumbnail((380, 420))
            ims.append((n, im))
    S = Image.new("RGB", (5 * 390, 2 * 430), (30, 33, 39))
    for i, (n, im) in enumerate(ims):
        S.paste(im, (i % 5 * 390 + (390 - im.size[0]) // 2, i // 5 * 430 + (430 - im.size[1]) // 2))
    S.save(os.path.join(HERE, "previa_todas.png"))


if __name__ == "__main__":
    for k in sys.argv[1:] or ALL:
        ALL[k]()
    folha()
