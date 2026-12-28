"""
Cubos de Energia T1..T4 e Tanque de Fluido: antes eram cubos lisos (orientable / 3 caixas). Agora pecas reais,
pela pipeline da Era 3, e cada nivel do cubo tem FORMA propria (nao so cor):
  T1 = estrutura com colunas e bornes de latao;
  T2 = + aletas de dissipacao nas laterais;
  T3 = + anel de bobinas no topo e faixas acesas nas quinas;
  T4 = + nucleo de cristal a mostra por janelas laterais e coroa emissiva.
A frente (z = 0) guarda a janela do medidor de carga desenhado pelo MovingRenderers.cube (x 6,5..9,5, y 2,5..13,5).
O Tanque: base e tampa com flanges, 4 colunas, vidro translucido nas 4 faces e visor graduado; o liquido continua
desenhado pelo MovingRenderers.tank (2,05..13,95).

Uso: python tools/era3/gerar_cubos_tanque.py
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from era3 import *  # noqa: E402,F401,F403

RAMP["U"] = [(52, 26, 80), (96, 52, 140), (192, 128, 255), (216, 176, 255), (240, 224, 255)]   # roxo (T3)
RAMP["G"] = [(110, 74, 20), (170, 120, 36), (255, 208, 96), (255, 226, 150), (255, 244, 210)]  # ouro (T4)
# mesmas cores do medidor (MovingRenderers.TIER): verde, azul, roxo, ouro
COR_NIVEL = {1: "V", 2: "Q", 3: "U", 4: "G"}  # T4 troca as aletas pelas janelas do nucleo   # cor de destaque de cada nivel (combina com o medidor)


def blockstate(name, variants):
    with open(os.path.join(ASSETS, "blockstates", name + ".json"), "w", encoding="utf-8", newline="\n") as fh:
        json.dump({"variants": variants}, fh, indent=1)


def cubo(tier):
    familia((None, "energia", "medica", "dados", "avancada")[tier])
    if tier == 1:                                           # primeiro cubo: tabuas de cobre, da oficina
        RAMP["T"][:] = FAMILIAS["mecanica"]["M"]
        PADRAO[0] = "madeira"
    acc = COR_NIVEL[tier]
    vs = base_views((1, 15), 70 + tier)
    f = vs["front"]
    inset(f, 1.5, 14.5, 1.5, 14.5, 80 + tier)
    f.bevel(5.5, 10.5, 1.5, 14.5, T3, inset=True)          # moldura da janela do medidor
    f.fill(6.5, 9.5, 2.5, 13.5, K3[0])
    for k in ("back", "end_l", "end_r"):
        inset(vs[k], 2, 14, 2, 14, 90 + tier)
        if tier < 2:
            slots(vs[k], 4, 12, 4, 12, step=2, glow=False)
    slots(vs["top"], 4, 12, 4, 12, step=2, glow=False)

    b = Model(1)
    b.body("corpo", (1, 15), (1, 15), (1, 15), mat="T")
    b.part("placa_base", "K", (.5, 15.5), (0, 1), (.5, 15.5), style="under")
    b.part("tampo", "T", (.5, 15.5), (15, 16), (.5, 15.5), style="rivet")
    for x in (0, 14):                                       # 4 colunas nas quinas
        for z in (0, 14):
            b.part("coluna", "W" if tier >= 3 else "S", (x, x + 2), (0, 16), (z, z + 2), style="rivet")
    b.part("visor", "K", (5, 11), (1, 15), (0, 1), style="hole")      # frente: visor escuro do medidor (saltado)
    for (x0, x1, y0, y1) in ((5, 6.5, 1, 15), (9.5, 11, 1, 15), (6.5, 9.5, 1, 2.5), (6.5, 9.5, 13.5, 15)):
        b.part("moldura", "W", (x0, x1), (y0, y1), (-.5, 0), style="rivet")
    b.part("bornes_base", acc, (3, 4), (13, 14), (0, .5), style="glow", emissive=True)
    b.part("bornes_base2", acc, (12, 13), (13, 14), (0, .5), style="glow", emissive=True)
    for x in (4, 10.5):                                     # bornes de latao no topo (+ e -)
        b.part("borne", "B", (x, x + 1.5), (16, 17), (7, 8.5), style="rivet")
    b.part("etiqueta", "W", (2, 4), (3, 9), (0, 1))
    for i in range(tier):                                   # marcas de nivel na etiqueta (1 a 4 tracos)
        b.part("marca", acc, (2.5, 3.5), (3.5 + i * 1.5, 4.5 + i * 1.5), (-.5, 0), style="glow", emissive=True)
    if tier in (2, 3):                                      # aletas de dissipacao nas duas laterais
        for y in range(3, 14, 2):
            for x0, x1 in ((15, 16), (0, 1)):
                b.part("aleta", "S", (x0, x1), (y, y + 1), (3, 13))
    if tier >= 3:                                           # anel de bobinas no topo + faixas acesas nas quinas
        b.part("anel", "C", (4.5, 11.5), (16, 17.5), (4.5, 11.5), style="coil")
        b.part("anel_miolo", "K", (6, 10), (17, 17.5), (6, 10), style="hole")
        for x in (0, 14):
            for z in (0, 14):
                xx = (x + 2, x + 2.5) if x == 0 else (x - .5, x)
                b.part("faixa", acc, xx, (2, 14), (z + .5, z + 1.5), style="glow", emissive=True)
    if tier >= 4:                                           # nucleo de cristal em janelas laterais + coroa
        for x0, x1, xa, xb in ((15, 15.5, 15.5, 16), (.5, 1, 0, .5)):
            b.part("nucleo", "G", (x0, x1), (5, 11), (5, 11), style="glow", emissive=True)
            for (y0, y1, z0, z1) in ((4, 5, 4, 12), (11, 12, 4, 12), (5, 11, 4, 5), (5, 11, 11, 12)):
                b.part("janela_aro", "W", (xa, xb), (y0, y1), (z0, z1))
        b.part("coroa", "G", (6.5, 9.5), (17.5, 19), (6.5, 9.5), style="glow", emissive=True)
    name = f"energy_cube_t{tier}"
    run(name, b, vs, ref("rack_servidor_ref.jpeg"), name)


def tanque():
    familia("quimica")
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
        panel_face(v, 0, 16, 0, 16, 101)
    b = Model(1)
    for y0, y1 in ((0, 2), (14, 16)):                       # base e tampa
        b.part("flange", "T", (.5, 15.5), (y0, y1), (.5, 15.5), style="rivet")
    b.part("aro_base", "W", (1.5, 14.5), (2, 2.5), (1.5, 14.5))
    b.part("aro_tampa", "W", (1.5, 14.5), (13.5, 14), (1.5, 14.5))
    for x in (1, 13):                                       # 4 colunas
        for z in (1, 13):
            b.part("coluna", "T", (x, x + 2), (2, 14), (z, z + 2), style="rivet")
    for (x0, x1, z0, z1) in ((3, 13, 1.5, 2), (3, 13, 14, 14.5), (1.5, 2, 3, 13), (14, 14.5, 3, 13)):
        b.part("vidro", "W", (x0, x1), (2.5, 13.5), (z0, z1), style="glass_t")
    for y in (5, 8, 11):                                    # visor graduado na coluna da frente-esquerda
        b.part("grad", "Q", (13, 13.5), (y, y + .5), (.5, 1), style="glow", emissive=True)
    b.part("valvula", "B", (6.5, 9.5), (16, 17), (6.5, 9.5), style="knurl")
    b.part("bocal", "K", (7, 9), (17, 17.5), (7, 9), style="hole")
    b.part("dreno", "B", (7, 9), (.5, 2), (-.5, .5), style="rivet")
    run("fluid_tank", b, vs, ref("rack_servidor_ref.jpeg"), "fluid_tank", render_type="minecraft:translucent")
    blockstate("fluid_tank", {"": {"model": "modtek:block/fluid_tank"}})


if __name__ == "__main__":
    for t in (1, 2, 3, 4):
        cubo(t)
    tanque()
