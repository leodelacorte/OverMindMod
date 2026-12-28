"""
Era 3 (padrao do datacenter: titanio grafite, cantoneiras brancas, ciano): os 4 blocos que ainda eram cubos
simples - UPS do Data Center, No de E/S Redstone, Camera de Seguranca e Doca de Drones.
Esses blocos NAO tem FACING: depois do export o blockstate e reescrito com as chaves que eles usam.

Uso: python tools/era3/gerar_blocos_dc_extra.py
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from era3 import *  # noqa: E402,F401,F403
from gerar_blocos_pc_ia import pil, digits  # noqa: E402


def blockstate(name, variants):
    with open(os.path.join(ASSETS, "blockstates", name + ".json"), "w", encoding="utf-8", newline="\n") as fh:
        json.dump({"variants": variants}, fh, indent=1)


def ups():
    familia("dados")
    vs = base_views((.5, 15.5), 21)
    f, bk, top, el, er = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]
    inset(f, 1.5, 14.5, 1.5, 14.5, 22)
    f.fill(3, 13, 9.5, 13.5, K3[0])                                     # janela das celulas
    for i in range(4):
        f.bevel(3.5 + i * 2.5, 5.5 + i * 2.5, 10, 13, T3, inset=True)
    for v in (el, er):
        inset(v, 2, 14, 2, 14, 23)
        slots(v, 4, 12, 4, 12, step=1.5, glow=False)
    slots(bk, 2, 14, 2, 14, step=1.5, glow=False)
    fan(top, 8, 8, 4)
    b = Model(1)
    b.body("painel", (.5, 15.5), (.5, 15.5), (.5, 5.5), mat="T")
    b.part("base", "T", (.5, 15.5), (.5, 5.5), (5.5, 15.5))              # atras do painel: 6 baterias em pe, a vista
    for bx in (3, 8, 13):
        for bz in (8, 12.5):
            b.part("bateria", "Q" if bz > 9 else "W", (bx - 2, bx + 2), (5.5, 11.5), (bz - 2, bz + 2), style="pipe")
            b.part("polo", "B", (bx - 1, bx + 1), (11.5, 12.5), (bz - 1, bz + 1), style="pipe")
    for bz in (8, 12.5):
        b.part("barramento", "W", (2, 14), (12.5, 13), (bz - .5, bz + .5), style="pipe")
    for i in range(4):                                                  # 4 celulas, 3 cheias + 1 meio
        h = 2 if i < 3 else 1
        b.part("celula", "Q", (4 + i * 2.5, 5 + i * 2.5), (10.5, 10.5 + h), (0, .5), style="glow", emissive=True)
    extra = {}
    im, d, p = pil(5, 2.5, K3[0])
    digits(p, "88", 0, 0, Q3[3])                                       # visor de carga (so ha glifos 1, 8, C)
    extra["display"] = im
    raw_box(b, "display", (3, 5.5, 0), (8, 8, .5), "K", faces={"north": img_face("display", 5, 2.5)}, emissive=True)
    b.part("led", "V", (10, 11), (6.5, 7.5), (0, .5), style="glow", emissive=True)
    b.part("botao", "W", (12, 13.5), (6, 8), (-.5, .5))
    for y in (2.5, 4):
        b.part("tomada", "K", (3, 13), (y, y + 1), (0, .5), style="hole")
    caps_white(b)
    run("datacenter_ups", b, vs, ref("rack_servidor_ref.jpeg"), "datacenter_ups", extra=extra)
    blockstate("datacenter_ups", {"": {"model": "modtek:block/datacenter_ups"}})


def redstone_io():
    familia("dados")
    vs = base_views((.5, 15.5), 31)
    f, top = vs["front"], vs["top"]
    for k in ("front", "back", "end_l", "end_r"):
        inset(vs[k], 1.5, 14.5, 1.5, 14.5, 32)
        for (a, bb) in ((4, 4), (10, 4), (4, 10), (10, 10)):         # 4 soquetes de redstone por face
            vs[k].bevel(a, a + 2.5, bb, bb + 2.5, T3)
            vs[k].fill(a + .5, a + 2, bb + .5, bb + 2, R3[0])
    slots(top, 3, 13, 3, 13, step=2, glow=False)
    b = Model(1)
    b.body("corpo", (.5, 15.5), (.5, 15.5), (.5, 15.5), mat="T")
    b.part("chip", "K", (6.5, 9.5), (6.5, 9.5), (-.5, .5), style="hole")
    b.part("chip_led", "Q", (7.5, 8.5), (7.5, 8.5), (-1, -.5), style="glow", emissive=True)
    b.group = "@off"
    b.part("fita", "R", (2, 14), (15, 15.5), (-.5, .5))
    b.group = "@on"
    b.part("fita", "R", (2, 14), (15, 15.5), (-.5, .5), style="glow", emissive=True)
    for (a, bb) in ((4, 4), (10, 4), (4, 10), (10, 10)):
        b.part("soquete_aceso", "R", (a + .5, a + 2), (bb + .5, bb + 2), (-.5, .5), style="glow", emissive=True)
    b.group = None
    caps_white(b)
    run("redstone_io_node", b, vs, ref("rack_servidor_ref.jpeg"), "redstone_io_node",
        extra_props={"powered": ["false", "true"]}, state_models={"powered=true": "on"})
    blockstate("redstone_io_node", {"powered=false": {"model": "modtek:block/redstone_io_node"},
                                    "powered=true": {"model": "modtek:block/redstone_io_node_on"}})


def security_camera():
    familia("dados")
    vs = make_views(1)
    for v in vs.values():
        v.fill(0, 16, 0, 16, DARK)
        panel_face(v, 0, 16, 0, 16, 41)
    b = Model(1)
    b.part("base", "T", (3, 13), (0, 2), (3, 13), style="rivet")
    b.part("aro", "W", (3.5, 12.5), (2, 2.5), (3.5, 12.5))
    b.part("haste", "W", (7, 9), (2.5, 7), (7, 9))
    b.part("junta", "T", (6.5, 9.5), (7, 9), (6.5, 9.5), style="rivet")
    rot = ("x", 22.5, (8, 10, 8))
    b.part("carcaca", "W", (5, 11), (8.5, 12.5), (2, 13), rot=rot)
    b.part("viseira", "T", (4.5, 11.5), (12.5, 13.5), (1, 13), rot=rot)
    b.part("lente_aro", "T", (6, 10), (9, 12), (1.5, 2), rot=rot)
    b.part("lente", "K", (6.5, 9.5), (9.5, 11.5), (1, 1.5), style="hole", rot=rot)
    b.part("lente_anel", "Q", (7, 9), (10, 11), (.5, 1), style="glow", emissive=True, rot=rot)
    b.part("led_rec", "R", (10, 10.5), (12, 12.5), (1.5, 2), style="glow", emissive=True, rot=rot)
    b.part("cabo", "K", (7.5, 8.5), (8.5, 9.5), (12.5, 14.5), rot=rot)
    run("security_camera", b, vs, ref("rack_servidor_ref.jpeg"), "security_camera")
    blockstate("security_camera", {"": {"model": "modtek:block/security_camera"}})


def drone_dock():
    familia("dados")
    vs = base_views((.5, 8.5), 51)
    top = vs["top"]
    top.fill(.5, 15.5, .5, 15.5, T3[1])
    circle_px(top, 8, 8, 6.5, K3[1])
    circle_px(top, 8, 8, 6.5, Q3[2], ring=.5)
    circle_px(top, 8, 8, 5.5, T3[2])
    for a in (5.5, 9.5):                                                # "H" de pouso
        top.fill(a, a + 1, 5, 11, W3[2])
    top.fill(6.5, 9.5, 7.5, 8.5, W3[2])
    for k in ("front", "back", "end_l", "end_r"):
        slots(vs[k], 2, 14, 2.5, 7, step=1.5, glow=k == "front")
    b = Model(1)
    b.body("corpo", (.5, 15.5), (0, 9), (.5, 15.5), mat="T")
    for x, z in ((2, 2), (13, 2), (2, 13), (13, 13)):                   # pinos de recarga
        b.part("pino", "S", (x, x + 1), (9, 11), (z, z + 1), style="rivet")
        b.part("pino_luz", "Q", (x, x + 1), (11, 11.5), (z, z + 1), style="glow", emissive=True)
    b.part("faixa", "W", (0, 16), (8.5, 9), (0, 1))
    caps_white(b, lo=0, hi=13, y_lo=0, y_hi=6)
    run("drone_dock", b, vs, ref("rack_servidor_ref.jpeg"), "drone_dock")
    blockstate("drone_dock", {"": {"model": "modtek:block/drone_dock"}})


def holo_projector():
    familia("dados")
    """Projetor Holografico (Fase 1): base de titanio com aro branco, prato emissor e lente ciano; acende ativo."""
    vs = base_views((0, 6), 61)
    top = vs["top"]
    circle_px(top, 8, 8, 6, K3[1])
    circle_px(top, 8, 8, 6, W3[3], ring=.5)
    for k in ("front", "back", "end_l", "end_r"):
        slots(vs[k], 3, 13, 1.5, 4.5, step=1.5, glow=False)
    b = Model(1)
    b.body("base", (1, 15), (0, 6), (1, 15), mat="T")
    b.part("aro", "W", (2, 14), (6, 7), (2, 14), style="rivet")
    b.part("prato", "T", (4, 12), (7, 8), (4, 12))
    b.part("coluna", "S", (7, 9), (8, 9.5), (7, 9))
    b.part("led", "Q", (6, 10), (2, 2.5), (.5, 1), style="glow", emissive=True)
    b.group = "@off"
    b.part("lente", "K", (6.5, 9.5), (9.5, 10.5), (6.5, 9.5), style="hole")
    b.group = "@on"
    b.part("lente", "Q", (6.5, 9.5), (9.5, 10.5), (6.5, 9.5), style="glow", emissive=True)
    b.part("feixe", "Q", (7.5, 8.5), (10.5, 16), (7.5, 8.5), style="glow", emissive=True)
    b.group = None
    run("holo_projector", b, vs, ref("rack_servidor_ref.jpeg"), "holo_projector",
        extra_props={"active": ["false", "true"]}, state_models={"active=true": "on"})
    blockstate("holo_projector", {"active=false": {"model": "modtek:block/holo_projector"},
                                  "active=true": {"model": "modtek:block/holo_projector_on"}})


if __name__ == "__main__":
    holo_projector()
    ups()
    redstone_io()
    security_camera()
    drone_dock()
