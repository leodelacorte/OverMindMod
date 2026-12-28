"""
PC Pessoal (Era 3) pelo metodo da Bancada (tools/era1/era1.py): os 2 gabinetes (caixa oca com vidro) e os
COMPONENTES em 3D, cada um encaixado onde fica num PC de verdade, como modelos parciais desenhados pelo
BlockEntityRenderer do gabinete so quando a peca esta instalada:

  placa-mae : presa na parede esquerda (bx 1..1.5), com soquete, 2 slots de RAM, slot PCIe, dissipadores dos VRMs,
              chipset e o escudo de I/O na traseira;
  CPU       : no soquete (tier 1 PCB verde e tampa prata; tier 2 grafite com nucleo ciano);
  cooler    : torre de aletas sobre a CPU, ventoinha com anel ciano virada para o vidro;
  RAM       : pentes em pe nos slots (o 2o pente o BER desloca 1,5 px); cor e dissipador por tier;
  GPU       : deitada no slot PCIe, do soquete ate a frente, suporte preso na traseira; 1 ou 2 ventoinhas, ciano
              nos tiers altos;
  disco     : na baia de baixo da frente (HDD, SSD, M.2 e o quantico);
  fonte ATX : no piso de tras, com grade de ventilacao e etiqueta ciano.

Convencao do era1: bx 0..16 da esquerda para a direita de quem olha a FRENTE (o x local e espelhado ao exportar);
por isso a face "west" das pecas e a que olha para o vidro (lado direito, bx 16).

Uso: python tools/pc/gerar_pc.py
"""
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era1"))
from era1 import *  # noqa: E402,F401,F403
import componentes  # noqa: E402

RAMP["T"] = [(38, 42, 50), (56, 62, 72), (76, 84, 96), (100, 109, 122), (132, 142, 156)]        # titanio grafite
RAMP["W"] = [(150, 158, 167), (194, 200, 207), (224, 228, 232), (238, 241, 243), (250, 251, 252)]  # ceramica
RAMP["Q"] = [(12, 52, 64), (24, 104, 124), (53, 214, 240), (120, 235, 250), (200, 250, 255)]   # ciano
RAMP["K"] = [(14, 16, 20), (20, 23, 28), (26, 30, 36), (34, 39, 46), (44, 50, 58)]             # preto/interior
RAMP["G"] = [(14, 48, 28), (24, 74, 42), (38, 106, 60), (62, 136, 82), (100, 170, 116)]        # PCB verde
RAMP["N"] = [(14, 22, 30), (20, 32, 44), (28, 44, 58), (40, 60, 78), (58, 84, 106)]           # PCB escura
RAMP["U"] = [(20, 40, 80), (34, 64, 120), (52, 90, 160), (90, 130, 196), (150, 180, 230)]      # PCB azul
T, W, Q, KK, G, NN, U = (RAMP[k] for k in "TWQKGNU")
GOLD = (214, 176, 84)
WHITE = (240, 242, 244)


# ============================================================================================
# Imagens das faces das pecas (2 px por unidade)
# ============================================================================================
def img(w_units, h_units, bg):
    im = Image.new("RGBA", (int(w_units * K), int(h_units * K)), tuple(bg) + (255,))
    return im, ImageDraw.Draw(im), im.load()


def mb_face():
    """Placa-mae vista pelo vidro: PCB escura com trilhas ciano e serigrafia."""
    im, d, p = img(12, 11.5, NN[2])
    for x in range(0, im.width, 3):
        for y in range(0, im.height):
            if (x * 7 + y * 3) % 11 == 0:
                p[x, y] = NN[3] + (255,)
    for y in (4, 9, 15, 19):                                   # trilhas
        d.line([(1, y), (im.width - 2, y)], fill=Q[1] + (255,))
    for x in (3, 12, 20):
        d.line([(x, 2), (x, im.height - 3)], fill=Q[1] + (255,))
    for (x, y) in ((5, 6), (15, 3), (9, 17), (19, 12)):
        p[x, y] = Q[3] + (255,)
    d.rectangle([0, 0, im.width - 1, im.height - 1], outline=NN[0] + (255,))
    return im


def cpu_face(tier):
    im, d, p = img(2.5, 2.5, G[2] if tier == 1 else T[1])
    if tier == 1:
        d.rectangle([1, 1, 3, 3], fill=W[3] + (255,))
        p[0, 0] = GOLD + (255,)
    else:
        d.rectangle([1, 1, 3, 3], fill=T[3] + (255,))
        d.rectangle([2, 2, 2, 2], fill=Q[3] + (255,))
        p[0, 0] = GOLD + (255,)
    return im


def fan_face(w_units=3.5, h_units=3.5, ring=Q[2], hub=T[3]):
    im, d, p = img(w_units, h_units, T[1])
    c = (im.width - 1) / 2
    r = im.width / 2 - .5
    for y in range(im.height):
        for x in range(im.width):
            dd = math.hypot(x - c, y - c)
            if dd <= r:
                p[x, y] = (ring if dd > r - 1 else KK[1]) + (255,)
    for k in range(3):                                         # pas
        a = k * 2.1 + .4
        for s in range(1, int(r)):
            x, y = int(round(c + math.cos(a + s * .25) * s)), int(round(c + math.sin(a + s * .25) * s))
            p[x, y] = T[2] + (255,)
    p[int(c), int(c)] = hub + (255,)
    return im


def ram_side(tier):
    """Pente visto de lado (face grande): 5 x 3 unidades na vertical (10 x 6 px, deitado = comprimento em pe)."""
    im, d, p = img(3, 5, G[2] if tier == 1 else U[2] if tier == 2 else T[1])
    h, w = im.height, im.width
    d.line([(0, h - 1), (w - 1, h - 1)], fill=GOLD + (255,))
    if tier == 1:
        for y in (1, 4, 7):
            d.rectangle([1, y, w - 2, y + 1], fill=KK[1] + (255,))
    elif tier == 2:
        d.rectangle([0, 1, w - 1, h - 3], fill=W[1] + (255,))
        d.line([(0, 1), (w - 1, 1)], fill=W[3] + (255,))
    elif tier == 3:
        d.rectangle([0, 0, w - 1, h - 3], fill=T[2] + (255,))
        for y in range(1, h - 3, 2):
            p[0, y] = T[0] + (255,)
        d.line([(0, 0), (w - 1, 0)], fill=Q[2] + (255,))
    else:
        d.rectangle([0, 0, w - 1, h - 3], fill=W[2] + (255,))
        d.rectangle([1, 2, w - 2, h - 4], fill=T[0] + (255,))
        d.line([(2, 3), (2, h - 5)], fill=Q[2 if tier == 4 else 3] + (255,))
        d.line([(0, 0), (w - 1, 0)], fill=Q[2] + (255,))
    return im


def gpu_faces(tier):
    """Face do vidro (borda da carenagem), topo (backplate) e baixo (ventoinhas)."""
    shroud = {1: KK[3], 2: T[1], 3: T[1], 4: W[1], 5: W[2], 6: W[3]}[tier]
    edge, d, p = img(10.5, 2, shroud)
    led = Q[2] if tier >= 3 else (T[3] if tier == 2 else G[3])
    d.line([(1, 1), (edge.width - 2, 1)], fill=led + (255,))
    if tier >= 5:
        d.line([(1, 2), (edge.width - 2, 2)], fill=Q[3] + (255,))
    d.line([(0, 3), (edge.width - 1, 3)], fill=(G[1] if tier == 1 else KK[0]) + (255,))
    top, d2, p2 = img(7.5, 10.5, shroud if tier >= 4 else T[0])
    for y in range(2, top.height - 2, 4):
        d2.line([(2, y), (top.width - 3, y)], fill=(T[2] if tier < 4 else W[0]) + (255,))
    if tier >= 3:
        d2.rectangle([top.width // 2 - 1, 3, top.width // 2, top.height - 4], fill=Q[1] + (255,))
    bottom, d3, p3 = img(7.5, 10.5, shroud)
    fans = 1 if tier == 1 else 2 if tier < 5 else 3
    fan = fan_face(3.5, 3.5, ring=Q[2] if tier >= 3 else T[3])
    for i in range(fans):
        y = 1 + i * (bottom.height - 8) // max(1, fans - 1) if fans > 1 else (bottom.height - 7) // 2
        bottom.paste(fan, ((bottom.width - 7) // 2, y))
    front, d4, _ = img(7.5, 2, shroud)
    d4.line([(1, 1), (front.width - 2, 1)], fill=led + (255,))
    return {"edge": edge, "top": top, "bottom": bottom, "front": front}


def drive_top(tier, w_units, d_units):
    bg = {1: W[1], 2: T[1], 3: G[2], 4: W[2], 5: W[2]}[tier]
    im, d, p = img(w_units, d_units, bg)
    if tier == 1:
        d.rectangle([2, 2, im.width - 3, im.height - 4], fill=W[3] + (255,))
        d.line([(3, 4), (im.width - 4, 4)], fill=T[1] + (255,))
    elif tier == 2:
        d.line([(1, im.height // 2), (im.width - 2, im.height // 2)], fill=Q[2] + (255,))
    elif tier == 3:
        d.rectangle([1, 1, im.width - 3, im.height - 2], fill=T[0] + (255,))
        d.line([(im.width - 1, 0), (im.width - 1, im.height - 1)], fill=GOLD + (255,))
    elif tier == 4:
        d.rectangle([1, 1, im.width - 3, im.height - 2], fill=T[2] + (255,))
        d.line([(2, im.height - 2), (5, im.height - 2)], fill=Q[2] + (255,))
        d.line([(im.width - 1, 0), (im.width - 1, im.height - 1)], fill=GOLD + (255,))
    else:
        d.rectangle([2, 2, im.width - 3, im.height - 3], fill=T[0] + (255,))
        d.rectangle([im.width // 2 - 1, im.height // 2 - 1, im.width // 2 + 1, im.height // 2 + 1], fill=Q[3] + (255,))
    return im


def psu_faces():
    side, d, p = img(13.5, 3, T[1])
    d.rectangle([2, 1, 9, 4], fill=T[0] + (255,))
    d.line([(3, 2), (8, 2)], fill=Q[2] + (255,))
    d.line([(3, 3), (6, 3)], fill=W[2] + (255,))
    top, d2, p2 = img(7, 6.5, T[1])
    fan = fan_face(5, 5, ring=T[3], hub=T[4])
    top.paste(fan, (2, 1))
    return side, top


# ============================================================================================
# Componentes (modelos parciais, um grupo por peca/tier)
# ============================================================================================
def face_img(key, w, h):
    return ("img", key, (0, 0, int(w * K), int(h * K)))


def tiles(mat, style=None, under=True):
    f = {k: ("tile", mat, style) for k in FACES}
    if under:
        f["down"] = ("tile", mat, "under")
    return f


def comp(b, name, frm, to, mat, style=None, faces=None, emissive=False):
    f = tiles(mat, style)
    f.update(faces or {})
    b.raw(name, frm, to, f, emissive=emissive)


def components(b, extra):
    # ---------------- placa-mae ----------------
    b.group = "mb"
    extra["mb"] = mb_face()
    comp(b, "placa", (1, 3, 2), (1.5, 14.5, 14), "N", faces={"west": face_img("mb", 12, 11.5)})
    comp(b, "soquete", (1.5, 10, 5), (2, 12.5, 7.5), "K")
    for z0 in (10, 11.5):
        comp(b, "slot_ram", (1.5, 8.5, z0), (2, 13.5, z0 + .5), "K")
    comp(b, "slot_pcie", (1.5, 6.5, 3), (2, 7, 12), "K")
    comp(b, "vrm", (1.5, 12.5, 2.5), (3, 13.5, 8.5), "T", "fins")
    comp(b, "vrm", (1.5, 9, 2.5), (3, 12.5, 4), "T", "fins")
    comp(b, "chipset", (1.5, 4, 9), (2.5, 6, 12), "T", "rivet")
    comp(b, "chipset_led", (2.5, 4.5, 10), (3, 5.5, 11), "Q", "glow", emissive=True)
    comp(b, "io", (1.5, 9.5, 13), (3, 13.5, 14), "S", "slots")

    # ---------------- CPUs ----------------
    for t in (1, 2):
        b.group = f"cpu_t{t}"
        extra[f"cpu{t}"] = cpu_face(t)
        comp(b, "cpu", (2, 10, 5), (2.5, 12.5, 7.5), "G" if t == 1 else "T", faces={"west": face_img(f"cpu{t}", 2.5, 2.5)})

    # ---------------- cooler torre ----------------
    b.group = "cooler"
    extra["fan_cooler"] = fan_face(3.5, 3.5)
    comp(b, "base", (2.5, 10, 5), (3, 12.5, 7.5), "S")
    comp(b, "heatpipe", (3, 10.5, 5.5), (5.5, 11, 6), "B", "pipe")
    comp(b, "heatpipe", (3, 11.5, 6.5), (5.5, 12, 7), "B", "pipe")
    comp(b, "aletas", (3.5, 9.5, 4.5), (6.5, 13, 8), "S", "vfins")
    comp(b, "ventoinha", (6.5, 9.5, 4.5), (7, 13, 8), "T", faces={"west": face_img("fan_cooler", 3.5, 3.5)})

    # ---------------- RAMs (slot 1; o BER desloca o 2o pente em z) ----------------
    for t in range(1, 6):
        b.group = f"ram_t{t}"
        extra[f"ram{t}"] = ram_side(t)
        side = face_img(f"ram{t}", 3, 5)
        top_mat = "Q" if t >= 3 else ("G" if t == 1 else "W")
        comp(b, "pente", (2, 8.5, 10), (5, 13.5, 10.5), "G" if t == 1 else "U" if t == 2 else "T",
             faces={"north": side, "south": side, "up": ("tile", top_mat, "glow" if t >= 3 else None)},
             emissive=False)
        if t >= 3:
            comp(b, "led", (2.5, 13.5, 10), (5, 14, 10.5), "Q", "glow", emissive=True)

    # ---------------- GPUs ----------------
    for t in range(1, 7):
        b.group = f"gpu_t{t}"
        f = gpu_faces(t)
        for k, im in f.items():
            extra[f"gpu{t}_{k}"] = im
        mat = {1: "K", 2: "T", 3: "T", 4: "W", 5: "W", 6: "W"}[t]
        comp(b, "placa_video", (2, 5, 2), (9.5, 7, 12.5), mat,
             faces={"west": face_img(f"gpu{t}_edge", 10.5, 2), "up": face_img(f"gpu{t}_top", 7.5, 10.5),
                    "down": face_img(f"gpu{t}_bottom", 7.5, 10.5), "north": face_img(f"gpu{t}_front", 7.5, 2)})
        comp(b, "pcb", (2, 7, 2.5), (9, 7.5, 12), "G" if t == 1 else "N")
        comp(b, "conector", (1.5, 6.5, 3.5), (2, 7, 11), "B")
        comp(b, "suporte", (1.5, 4.5, 12.5), (9.5, 7.5, 13), "S", "slots")
        if t >= 3:
            comp(b, "faixa_led", (9.5, 5.5, 3), (10, 6.5, 12), "Q", "glow", emissive=True)

    # ---------------- discos (baia de baixo, frente direita) ----------------
    sizes = {1: ((8.5, 13.5), (1.5, 3), (1.5, 7.5)), 2: ((9, 13), (1.5, 2), (2, 6.5)), 3: ((9.5, 13), (1.5, 2), (2, 4.5)),
             4: ((9.5, 13), (1.5, 2.5), (2, 5)), 5: ((9, 13), (1.5, 3.5), (2, 6))}
    for t in range(1, 6):
        b.group = f"drive_t{t}"
        bx, by, bz = sizes[t]
        w, dd = bx[1] - bx[0], bz[1] - bz[0]
        extra[f"drive{t}"] = drive_top(t, w, dd)
        mat = {1: "W", 2: "T", 3: "G", 4: "W", 5: "W"}[t]
        comp(b, "disco", (bx[0], by[0], bz[0]), (bx[1], by[1], bz[1]), mat, faces={"up": face_img(f"drive{t}", w, dd)})
        if t == 5:
            comp(b, "cristal", (10.5, 3.5, 3.5), (11.5, 4, 4.5), "Q", "glow", emissive=True)

    # ---------------- fonte ATX ----------------
    b.group = "psu"
    side, top = psu_faces()
    extra["psu_side"], extra["psu_top"] = side, top
    comp(b, "fonte", (1, 1.5, 8.5), (8, 4.5, 15), "T",
         faces={"west": face_img("psu_side", 6.5, 3), "up": face_img("psu_top", 7, 6.5)})
    comp(b, "cabo", (3, 4.5, 9), (3.5, 6.5, 9.5), "K", "pipe")
    b.group = None


# ============================================================================================
# Gabinetes (caixa oca: paredes finas, vidro translucido, frente e traseira desenhadas)
# ============================================================================================
def paint_case(panoramic):
    familia("dados")
    vs = make_views(1)
    front, back, top, endl, endr = vs["front"], vs["back"], vs["top"], vs["end_l"], vs["end_r"]
    for v, seed in ((front, 1), (back, 2), (endl, 3), (endr, 4)):
        v.fill(0, 16, 0, 16, DARK)
        v.bevel(.5, 15.5, 1, 16, T)
        v.grad(.5, 15.5, 1, 16, 1.08, .88)
        v.streaks(.5, 15.5, 1, 16, T, seed, .03)
    top.fill(0, 16, 0, 16, DARK)
    top.bevel(.5, 15.5, .5, 15.5, T)
    if not panoramic:
        # frente: malha a esquerda e faixa branca com power, USB e LEDs a direita
        front.bevel(1, 10.5, 1.5, 15.5, T, inset=True)
        x0, y0 = front.conv(1.5, 15)
        x1, y1 = front.conv(10, 2)
        for py in range(int(y0), int(y1)):
            for px in range(int(x0), int(x1)):
                if (px + py) % 2 == 0:
                    front.put(px, py, KK[1])
        front.bevel(11, 15.5, 1, 16, W)
        front.fill(12.5, 14, 13, 14.5, KK[1])
        front.fill(13, 13.5, 13.5, 14, Q[2])                     # power
        front.fill(12.75, 13.75, 10, 11.5, Q[1])                 # USB
        front.fill(13, 13.5, 8, 8.5, (90, 214, 110))
        front.fill(13, 13.5, 7, 7.5, (220, 70, 60))
        # topo com grade
        for bb in range(4, 13):
            top.hline(4, 12, bb, KK[0])
        # lateral solida (end_l) com parafusos e veneziana
        endl.bevel(2, 14, 2.5, 14.5, T, inset=True)
        for (a, bb) in ((1.5, 15), (14.5, 15), (1.5, 2), (14.5, 2)):
            endl.rivet(a, bb, T, big=False)
        for bb in (4, 5, 6):
            endl.hline(4, 9, bb, KK[0])
    else:
        endl.bevel(1.5, 14.5, 2, 15, T, inset=True)
    # traseira: escudo de I/O, exaustor, tampas PCIe e fonte
    back.fill(2, 5.5, 9, 14, W[1])
    for bb in (10, 11.5, 13):
        back.fill(2.5, 5, bb, bb + .5, KK[1])
    back.fill(7, 12, 9.5, 14.5, KK[1])
    back.fill(9, 10, 11.5, 12.5, Q[2] if panoramic else T[3])
    for bb in (5.5, 6.5, 7.5):
        back.fill(2, 9, bb, bb + .5, KK[0])
    back.fill(1.5, 9, 1.5, 4.5, T[0])
    back.fill(2.5, 4, 2, 3.5, KK[0])
    return vs


def case_model(panoramic):
    b = Model(1)
    for x0 in (1, 12):
        for z0 in (1, 12):
            b.part("pe", "K", (x0, x0 + 3), (0, 1), (z0, z0 + 3), skip=("up",))
    # piso, teto, parede esquerda solida e traseira
    b.body("piso", (.5, 15.5), (1, 1.5), (.5, 15.5), mat="K", out=("north", "south", "east", "west"))
    b.body("traseira", (.5, 15.5), (1.5, 15.5), (15, 15.5), mat="K", out=("south",))
    b.body("parede_esq", (.5, 1), (1.5, 15.5), (.5, 15), mat="K", out=("east",))        # x espelhado: externa = east
    if not panoramic:
        b.body("teto", (.5, 15.5), (15.5, 16), (.5, 15.5), mat="T", out=("north", "south", "east", "west", "up"))
        b.body("frente", (1, 15.5), (1.5, 15.5), (.5, 1), mat="K", out=("north",))
        # lateral direita: moldura e janela grande de vidro
        b.body("moldura", (15, 15.5), (1.5, 15.5), (1, 2), mat="T", out=("west",))
        b.body("moldura", (15, 15.5), (1.5, 15.5), (14, 15), mat="T", out=("west",))
        b.body("moldura", (15, 15.5), (1.5, 2.5), (2, 14), mat="T", out=("west",))
        b.body("moldura", (15, 15.5), (14.5, 15.5), (2, 14), mat="T", out=("west",))
        b.part("vidro", "W", (15, 15.5), (2.5, 14.5), (2, 14), style="glass_t")
    else:
        # colunas brancas nas quinas da frente e do lado do vidro; vidro na frente, no lado e no teto
        for (x0, z0) in ((.5, .5), (14.5, .5), (14.5, 14.5)):
            b.part("coluna", "W", (x0, x0 + 1), (1, 16), (z0, z0 + 1), style="rivet")
        b.part("viga", "W", (1.5, 14.5), (15, 16), (.5, 1.5))
        b.part("viga", "W", (14.5, 15.5), (15, 16), (1.5, 14.5))
        b.part("viga", "W", (.5, 14.5), (15, 16), (14.5, 15.5))
        b.part("viga", "W", (.5, 1.5), (15, 16), (1.5, 14.5))
        b.part("rodape", "W", (1.5, 14.5), (1, 2), (.5, 1.5))
        b.part("rodape", "W", (14.5, 15.5), (1, 2), (1.5, 14.5))
        b.part("vidro", "W", (1.5, 14.5), (2, 15), (.5, 1), style="glass_t")
        b.part("vidro", "W", (15, 15.5), (2, 15), (1.5, 14.5), style="glass_t")
        b.part("vidro", "W", (1.5, 14.5), (15.5, 16), (1.5, 14.5), style="glass_t")
        # botao power na coluna da frente direita
        b.part("power", "Q", (14.5, 15.5), (13, 14), (0, .5), style="glow", emissive=True)
    return b


GROUPS = (["mb", "cooler", "psu", "psu_cables", "cpu_t1", "cpu_t2"] + [f"ram_t{t}" for t in range(1, 6)]
          + [f"gpu_t{t}" for t in range(1, 7)] + [f"drive_t{t}" for t in range(1, 6)])


def assembled_preview(name, picks, tag, with_case=True):
    """Previa do PC montado: gabinete + as pecas escolhidas (2o pente de RAM deslocado como no BER)."""
    import copy
    import json
    blk = os.path.join(ASSETS, "models", "block")
    load = lambda n: json.load(open(os.path.join(blk, n + ".json"), encoding="utf-8"))
    case = load(name)
    case["elements"] = [e for e in case["elements"] if e.get("name") != "vidro"]   # a previa nao desenha transparencia
    models = [(case, 0.0, 0.0)] if with_case else []
    for g in picks:
        models.append((load(f"{name}_{g}"), 0.0, 0.0))
        if g.startswith("ram"):
            m2 = copy.deepcopy(load(f"{name}_{g}"))
            for e in m2["elements"]:
                e["from"][2] += 1.5
                e["to"][2] += 1.5
            models.append((m2, 0.0, 0.0))
    atlas = Image.open(os.path.join(ASSETS, "textures", "block", name + ".png")).convert("RGBA")
    preview_sheet(models, atlas, HERE, None, tag=tag)


def main():
    for name, pano, picks in (
            ("pc_case_standard", False, ["mb", "cpu_t1", "cooler", "ram_t3", "gpu_t3", "drive_t1", "psu"]),
            ("pc_case_panoramic", True, ["mb", "cpu_t2", "cooler", "ram_t5", "gpu_t6", "drive_t5", "psu"])):
        extra = {}
        b = case_model(pano)
        componentes.build(b, comp, extra)
        export(name, b, paint_case(pano), HERE, None, render_type="minecraft:translucent", extra=extra,
               extra_props={"powered": ["false", "true"], "populated": ["false", "true"]})
        # pecas: opacas (cutout), para o vidro translucido do gabinete ser desenhado por cima delas
        import json as _json
        for g in GROUPS:
            fp = os.path.join(ASSETS, "models", "block", f"{name}_{g}.json")
            m = _json.load(open(fp, encoding="utf-8"))
            m["render_type"] = "minecraft:cutout"
            write_json(fp, m)
        assembled_preview(name, picks, "_" + name.replace("pc_case_", "") + "_montado")
        assembled_preview(name, picks, "_" + name.replace("pc_case_", "") + "_pecas", with_case=False)
    for leftover in ("previa_pc.png",):
        if os.path.exists(os.path.join(HERE, leftover)):
            os.remove(os.path.join(HERE, leftover))


if __name__ == "__main__":
    main()
