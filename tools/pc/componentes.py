"""
Componentes do PC em 3D, detalhados e com a MESMA arte dos icones de inventario (tools/itens_era3/
gerar_icones_hardware.py): as faces grandes de cada peca usam o desenho 32x32 do icone (ou um desenho proprio em
alta resolucao, 6-10 px por unidade, onde o icone nao serve), entao o pente de RAM, a CPU, o M.2, a GPU e a
ventoinha dentro do gabinete sao o mesmo objeto que aparece no inventario.

Layout de um PC ATX de verdade (bx 0..16 da esquerda para a direita de quem olha a FRENTE; o vidro fica em bx 15):
  placa-mae  bx 1..1.5, y 4..15, z 2.5..14.5 (frente = z baixo, I/O = traseira em cima), com moldura do soquete,
             dissipadores dos VRMs, capa do I/O, 2 slots de RAM com travas, 2 slots PCIe, conector de 24 pinos,
             chipset e portas SATA;
  CPU        no soquete (z 7..10, y 9.5..12.5) com a tampa (IHS) saltada;
  cooler     torre: base de cobre, 4 aletas separadas por vaos, heatpipes de cobre, tampa com logo e ventoinha na
             frente da torre;
  RAM        pentes em pe nos slots (z 3.5..4.5; o BER desloca o 2o pente +1,5 em z);
  GPU        deitada no PCIe de cima: carenagem com as ventoinhas embaixo, backplate em cima, suporte na traseira,
             faixa de LED e conector de forca virados para o vidro;
  disco      HDD/SSD e o quantico na baia da frente; os M.2 (5 e 10 TB) direto na placa, abaixo do soquete;
  fonte      no piso de tras, com cabos trancados indo ao 24 pinos e a GPU.
"""
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "itens_era3"))
import gerar_icones_hardware as ICON  # noqa: E402

T = [(38, 42, 50), (56, 62, 72), (76, 84, 96), (100, 109, 122), (132, 142, 156)]
W = [(150, 158, 167), (194, 200, 207), (224, 228, 232), (238, 241, 243), (250, 251, 252)]
Q = [(12, 52, 64), (24, 104, 124), (53, 214, 240), (120, 235, 250), (200, 250, 255)]
NN = [(14, 22, 30), (20, 32, 44), (28, 44, 58), (40, 60, 78), (58, 84, 106)]
GOLD = (214, 176, 84)
SIL = ICON.SIL


# ============================================================================================
# Imagens
# ============================================================================================
def canvas(w, h, bg):
    im = Image.new("RGBA", (w, h), tuple(bg) + (255,))
    return im, ImageDraw.Draw(im), im.load()


def icon_art(img, bg, rot=0):
    """Desenho do icone recortado no conteudo, fundo transparente preenchido (face opaca) e girado."""
    im = img.crop(img.getbbox())
    base = Image.new("RGBA", im.size, tuple(bg) + (255,))
    base.alpha_composite(im)
    return base.rotate(rot, expand=True) if rot else base


def face(key, im, flip_u=False, sub=None):
    """Face ("img") com o retangulo inteiro da imagem (ou um sub-retangulo); flip_u espelha na horizontal."""
    x0, y0, x1, y1 = sub or (0, 0, im.width, im.height)
    return ("img", key, (x1, y0, x0, y1) if flip_u else (x0, y0, x1, y1))


def mb_image():
    """Placa-mae vista pelo vidro, 6 px por unidade: z 2.5..14.5 -> x 0..72; y 15..4 -> 0..66."""
    S = 6
    im, d, p = canvas(72, 66, NN[2])
    X = lambda z: int(round((z - 2.5) * S))
    Y = lambda y: int(round((15 - y) * S))
    for x in range(0, 72, 6):                                    # camadas da PCB
        d.line([(x, 0), (x, 65)], fill=NN[1] + (255,))
    for y in range(0, 66, 6):
        d.line([(0, y), (71, y)], fill=NN[1] + (255,))
    # trilhas ciano apagadas
    for (a, b) in (((3, 12), (20, 12)), ((20, 12), (24, 16)), ((24, 16), (24, 40)), ((46, 22), (60, 22)),
                   ((60, 22), (64, 26)), ((30, 50), (50, 50)), ((50, 50), (54, 46)), ((10, 56), (40, 56)),
                   ((8, 30), (8, 44)), ((52, 30), (66, 30)), ((66, 30), (66, 44))):
        d.line([a, b], fill=Q[0] + (255,))
    for (x, y) in ((20, 12), (24, 40), (60, 22), (50, 50), (66, 44), (40, 56)):
        p[x, y] = Q[2] + (255,)
    # soquete (visivel sem CPU): contatos dourados
    d.rectangle([X(7), Y(12.5), X(10) - 1, Y(9.5) - 1], fill=(30, 30, 34, 255))
    for x in range(X(7) + 2, X(10) - 2, 2):
        for y in range(Y(12.5) + 2, Y(9.5) - 2, 2):
            p[x, y] = GOLD + (255,)
    # capacitores (vistos de cima: circulos prata) em volta do soquete
    for z in (6.2, 10.6):
        for y in (9.7, 10.7, 11.7):
            cx, cy = X(z), Y(y)
            d.ellipse([cx - 2, cy - 2, cx + 1, cy + 1], fill=SIL[2] + (255,), outline=SIL[0] + (255,))
            p[cx, cy - 1] = SIL[4] + (255,)
    # area do M.2 (serigrafia)
    d.rectangle([X(6.5) - 1, Y(8.5) - 1, X(11.5), Y(7)], outline=W[1] + (255,))
    for z in (7.5, 9, 10.5):
        p[X(z), Y(7) + 2] = W[1] + (255,)
    # bateria CMOS
    cx, cy = X(12.6), Y(8)
    d.ellipse([cx - 4, cy - 4, cx + 4, cy + 4], fill=SIL[2] + (255,), outline=SIL[0] + (255,))
    d.line([(cx - 2, cy - 2), (cx + 1, cy - 2)], fill=SIL[4] + (255,))
    # secao de audio (canto de baixo-tras), separada por uma linha
    d.line([(X(10.5), Y(7)), (X(14.5), Y(7))], fill=W[0] + (255,))
    for i, z in enumerate((11, 12, 13, 14)):
        cx, cy = X(z), Y(5)
        d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=(200, 170, 60, 255), outline=(120, 96, 30, 255))
    # furos de fixacao
    for (z, y) in ((3, 14.5), (14, 14.5), (3, 4.5), (14, 4.5), (9, 4.5), (9, 14.5)):
        cx, cy = X(z), Y(y)
        d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=SIL[1] + (255,))
        p[cx, cy] = NN[0] + (255,)
    # serigrafia (traços brancos miudos) e logo
    for (x, y, n) in ((4, 4, 8), (4, 6, 5), (40, 38, 6), (56, 60, 9), (30, 62, 7)):
        d.line([(x, y), (x + n, y)], fill=W[0] + (255,))
    d.rectangle([X(4), Y(5.5), X(6), Y(4.5)], fill=Q[1] + (255,))
    d.rectangle([X(4) + 2, Y(5.5) + 2, X(6) - 2, Y(4.5) - 2], fill=Q[3] + (255,))
    d.rectangle([0, 0, 71, 65], outline=NN[0] + (255,))
    return im


def io_cover_image():
    """Capa do I/O (face do vidro): 2 x 6 unidades, 8 px/u, branca com faixa ciano e logo."""
    im, d, p = canvas(16, 48, W[2])
    d.rectangle([0, 0, 15, 47], outline=W[0] + (255,))
    d.line([(1, 1), (14, 1)], fill=W[4] + (255,))
    d.rectangle([5, 6, 10, 40], fill=T[1] + (255,))
    d.line([(7, 8), (7, 38)], fill=Q[2] + (255,))
    d.line([(8, 8), (8, 38)], fill=Q[3] + (255,))
    for y in range(12, 36, 6):
        d.line([(2, y), (3, y)], fill=T[2] + (255,))
        d.line([(12, y), (13, y)], fill=T[2] + (255,))
    return im


def vrm_image(w_u, h_u):
    """Dissipador dos VRMs: grafite com ranhuras e friso ciano."""
    S = 8
    im, d, p = canvas(int(w_u * S), int(h_u * S), T[2])
    for x in range(1, im.width - 1, 3):
        d.line([(x, 1), (x, im.height - 2)], fill=T[0] + (255,))
        d.line([(x + 1, 1), (x + 1, im.height - 2)], fill=T[3] + (255,))
    d.line([(0, im.height - 2), (im.width - 1, im.height - 2)], fill=Q[2] + (255,))
    d.rectangle([0, 0, im.width - 1, im.height - 1], outline=T[0] + (255,))
    return im


def chipset_image():
    im, d, p = canvas(24, 16, T[1])
    d.rectangle([0, 0, 23, 15], outline=T[0] + (255,))
    d.line([(1, 1), (22, 1)], fill=T[3] + (255,))
    d.polygon([(8, 4), (15, 4), (18, 8), (15, 12), (8, 12), (5, 8)], fill=T[0] + (255,), outline=Q[2] + (255,))
    d.rectangle([10, 7, 13, 9], fill=Q[3] + (255,))
    return im


def cooler_cap_image():
    """Tampa da torre (face do vidro): 3,5 x 4,5 unidades, 8 px/u."""
    im, d, p = canvas(28, 36, T[1])
    d.rectangle([0, 0, 27, 35], outline=T[0] + (255,))
    d.line([(1, 1), (26, 1)], fill=T[4] + (255,))
    d.ellipse([6, 10, 21, 25], outline=W[3] + (255,))
    d.ellipse([7, 11, 20, 24], outline=Q[2] + (255,))
    d.ellipse([11, 15, 16, 20], fill=Q[3] + (255,))
    for (x, y) in ((4, 4), (23, 4), (4, 31), (23, 31)):
        p[x, y] = SIL[3] + (255,)
    return im


def fan_edge_image(h_u):
    im, d, p = canvas(8, int(h_u * 8), T[0])
    d.line([(3, 2), (3, im.height - 3)], fill=Q[2] + (255,))
    d.line([(4, 2), (4, im.height - 3)], fill=Q[3] + (255,))
    return im


def gpu_edge_image(tier, h_u):
    """Borda da GPU virada para o vidro: 11 x h unidades, 6 px/u."""
    shroud = {1: T[1], 2: T[2], 3: T[2], 4: SIL[2], 5: W[2], 6: W[3]}[tier]
    dark = {1: T[0], 2: T[0], 3: T[0], 4: SIL[0], 5: W[0], 6: W[0]}[tier]
    im, d, p = canvas(66, int(h_u * 6), shroud)
    h = im.height
    d.rectangle([0, 0, 65, h - 1], outline=dark + (255,))
    d.polygon([(4, 1), (14, 1), (11, h - 2), (4, h - 2)], fill=dark + (255,))       # recortes angulares
    d.polygon([(52, 1), (62, 1), (62, h - 2), (55, h - 2)], fill=dark + (255,))
    ICON.text(p, "GPU", 20, (h - 5) // 2, W[4] if tier < 4 else T[0])
    if tier >= 3:
        d.line([(34, h // 2), (50, h // 2)], fill=Q[2] + (255,))
        d.line([(34, h // 2 + 1), (50, h // 2 + 1)], fill=Q[1] + (255,))
    elif tier == 2:
        d.line([(34, h // 2), (50, h // 2)], fill=W[3] + (255,))
    for i in range(tier):                                                         # pontinhos do tier
        p[36 + i * 2, 2] = (Q[3] if tier >= 3 else W[3]) + (255,)
    return im


def gpu_backplate_image(tier):
    """Backplate (topo): 5,5 x 11 unidades, 6 px/u."""
    base = {1: T[0], 2: T[1], 3: T[1], 4: SIL[1], 5: W[1], 6: W[2]}[tier]
    im, d, p = canvas(33, 66, base)
    d.rectangle([0, 0, 32, 65], outline=T[0] + (255,))
    for y in range(6, 60, 4):
        d.line([(4, y), (14, y)], fill=tuple(max(0, c - 22) for c in base) + (255,))
    d.rectangle([19, 8, 28, 57], fill=tuple(max(0, c - 14) for c in base) + (255,))
    if tier >= 3:
        d.line([(23, 10), (23, 55)], fill=Q[2] + (255,))
        d.line([(24, 10), (24, 55)], fill=Q[1] + (255,))
    for (x, y) in ((2, 2), (30, 2), (2, 63), (30, 63)):
        p[x, y] = SIL[3] + (255,)
    return im


def hdd_top_image():
    im, d, p = canvas(32, 44, SIL[3])
    d.rectangle([0, 0, 31, 43], outline=SIL[0] + (255,))
    d.rectangle([3, 3, 28, 40], outline=SIL[1] + (255,))
    d.rectangle([7, 9, 24, 34], fill=W[4] + (255,), outline=SIL[1] + (255,))
    for y in (13, 17, 21):
        d.line([(10, y), (21, y)], fill=T[2] + (255,))
    d.line([(10, 27), (16, 27)], fill=Q[1] + (255,))
    for (x, y) in ((2, 2), (29, 2), (2, 41), (29, 41)):
        p[x, y] = T[1] + (255,)
    return im


def ssd_top_image():
    im, d, p = canvas(24, 32, T[2])
    d.rectangle([0, 0, 23, 31], outline=T[0] + (255,))
    d.rectangle([3, 4, 20, 27], fill=(20, 22, 26, 255))
    ICON.text(p, "1TB", 6, 8, W[4])
    d.line([(5, 18), (18, 18)], fill=Q[2] + (255,))
    d.line([(5, 21), (12, 21)], fill=SIL[0] + (255,))
    for (x, y) in ((1, 1), (22, 1), (1, 30), (22, 30)):
        p[x, y] = T[0] + (255,)
    return im


def drive_side_image(w_u, h_u, body, gold=True):
    im, d, p = canvas(int(w_u * 8), int(h_u * 8), body)
    d.rectangle([0, 0, im.width - 1, im.height - 1], outline=tuple(max(0, c - 40) for c in body) + (255,))
    if gold:
        for x in range(3, min(im.width - 2, 15), 2):
            d.line([(x, im.height // 2 - 1), (x, im.height // 2 + 1)], fill=GOLD + (255,))
    return im


def psu_side_image():
    """Lateral da fonte (vidro): 6 x 2,5 unidades, 6 px/u: etiqueta, potencia e raio ciano."""
    im, d, p = canvas(36, 15, T[1])
    d.rectangle([0, 0, 35, 14], outline=T[0] + (255,))
    d.line([(1, 1), (34, 1)], fill=T[3] + (255,))
    d.rectangle([3, 3, 22, 11], fill=W[3] + (255,))
    ICON.text(p, "850", 5, 5, T[0])
    d.line([(19, 4), (17, 7), (20, 7), (18, 10)], fill=Q[1] + (255,))
    for y in range(3, 12, 2):
        d.line([(25, y), (33, y)], fill=T[0] + (255,))
    return im


def psu_front_image():
    """Frente modular (lado dos cabos): conectores."""
    im, d, p = canvas(48, 20, T[1])
    d.rectangle([0, 0, 47, 19], outline=T[0] + (255,))
    for x0 in (3, 15, 27, 37):
        d.rectangle([x0, 4, x0 + 7, 9], fill=(18, 20, 24, 255))
        for x in range(x0 + 1, x0 + 7, 2):
            p[x, 6] = T[3] + (255,)
    d.rectangle([3, 12, 44, 16], fill=(18, 20, 24, 255))
    d.line([(4, 14), (43, 14)], fill=Q[1] + (255,))
    return im


# ============================================================================================
# Pecas
# ============================================================================================
def build(b, comp, extra):
    """Adiciona todos os grupos de pecas ao modelo b (um grupo = um modelo parcial)."""
    tile = lambda m, s=None: ("tile", m, s)

    # ---------------- placa-mae ----------------
    b.group = "mb"
    extra["mb"] = mb_image()
    comp(b, "placa", (1, 4, 2.5), (1.5, 15, 14.5), "N", faces={"west": face("mb", extra["mb"])})
    for (y, z) in (((12.5, 13), (6.5, 10.5)), ((9, 9.5), (6.5, 10.5)), ((9.5, 12.5), (6.5, 7)), ((9.5, 12.5), (10, 10.5))):
        comp(b, "soquete", (1.5, y[0], z[0]), (2, y[1], z[1]), "S")
    comp(b, "alavanca", (1.5, 12.5, 10.5), (2.5, 13, 11), "S")
    extra["vrm_top"], extra["vrm_side"] = vrm_image(6, 1.5), vrm_image(1.5, 3.5)
    comp(b, "vrm", (1.5, 13, 6), (3, 14.5, 12), "T", faces={"west": face("vrm_top", extra["vrm_top"]),
                                                            "up": ("tile", "T", "fins")})
    comp(b, "vrm", (1.5, 9, 11), (3, 12.5, 12.5), "T", faces={"west": face("vrm_side", extra["vrm_side"])})
    extra["io_cover"] = io_cover_image()
    comp(b, "capa_io", (1.5, 9, 12.5), (3.5, 15, 14.5), "W", faces={"west": face("io_cover", extra["io_cover"])})
    comp(b, "capa_io_led", (3.5, 10, 13.5), (4, 14, 14), "Q", "glow", emissive=True)
    for z0 in (3.5, 5):                                                    # 2 slots de RAM com travas
        comp(b, "slot_ram", (1.5, 7.5, z0), (2, 14.5, z0 + 1), "K")
        comp(b, "trava", (2, 14, z0), (2.5, 14.5, z0 + 1), "W")
        comp(b, "trava", (2, 7.5, z0), (2.5, 8, z0 + 1), "W")
    comp(b, "atx24", (1.5, 9, 2.5), (2.5, 12, 3.5), "K", "slots")
    comp(b, "pcie", (1.5, 6, 3), (2.5, 6.5, 10.5), "K")
    comp(b, "pcie_2", (1.5, 4.5, 3), (2, 5, 10.5), "K")
    extra["chipset"] = chipset_image()
    comp(b, "chipset", (1.5, 4.5, 11), (2.5, 6.5, 14), "T", faces={"west": face("chipset", extra["chipset"])})
    comp(b, "sata", (1.5, 4.5, 2.5), (2.5, 6, 3), "K", "slots")

    # ---------------- CPUs: substrato com o icone + tampa (IHS) saltada ----------------
    for t in (1, 2):
        b.group = f"cpu_t{t}"
        art = icon_art(ICON.cpu(t), (36, 104, 58) if t == 1 else T[2])
        extra[f"cpu{t}"] = art
        n = art.width
        comp(b, "substrato", (1.5, 9.5, 7), (2, 12.5, 10), "G" if t == 1 else "T", faces={"west": face(f"cpu{t}", art)})
        sub = (4, 4, n - 4, n - 4) if t == 1 else (3, 3, n - 3, n - 3)
        comp(b, "ihs", (2, 10, 7.5), (2.5, 12, 9.5), "S" if t == 1 else "T", faces={"west": face(f"cpu{t}", art, sub=sub)})

    # ---------------- cooler torre ----------------
    b.group = "cooler"
    comp(b, "base", (2.5, 10, 7.5), (3, 12, 9.5), "C")
    for (y, z) in ((10, 7.5), (11, 8.5), (12, 7.5), (12.5, 9.5)):         # heatpipes de cobre atravessando as aletas
        comp(b, "heatpipe", (3, y, z), (7.5, y + .5, z + .5), "C", "pipe")
        comp(b, "heatpipe_ponta", (7.5, y, z), (8, y + .5, z + .5), "C")
    for x0 in (3.5, 4.5, 5.5, 6.5):                                         # 4 aletas com vao entre elas
        comp(b, "aleta", (x0, 9, 7), (x0 + .5, 13.5, 10.5), "S", faces={"west": tile("S", "vfins"), "east": tile("S", "vfins")})
    extra["cooler_cap"] = cooler_cap_image()
    comp(b, "tampa", (7, 9, 7), (7.5, 13.5, 10.5), "T", faces={"west": face("cooler_cap", extra["cooler_cap"])})
    fan = icon_art(ICON.cooler(), T[1])
    extra["fan"], extra["fan_edge"] = fan, fan_edge_image(5.5)
    comp(b, "ventoinha", (3, 8.5, 6), (7.5, 14, 7), "T", faces={"north": face("fan", fan), "south": face("fan", fan, True),
                                                               "west": face("fan_edge", extra["fan_edge"])})
    comp(b, "anel_led", (7.5, 9, 6), (8, 13.5, 7), "Q", "glow", emissive=True)

    # ---------------- RAM: a arte do icone nas 2 faces grandes ----------------
    for t in range(1, 6):
        b.group = f"ram_t{t}"
        bg = {1: (36, 104, 58), 2: (30, 58, 108), 3: T[2], 4: W[1], 5: W[1]}[t]
        art = icon_art(ICON.ram(t), bg)
        extra[f"ram{t}_n"] = art.rotate(-90, expand=True)                 # contatos para o lado da placa
        extra[f"ram{t}_s"] = art.rotate(90, expand=True)
        mat = {1: "G", 2: "U", 3: "T", 4: "W", 5: "W"}[t]
        comp(b, "pente", (2, 8, 3.5), (4.5, 14, 4.5), mat,
             faces={"north": face(f"ram{t}_n", extra[f"ram{t}_n"]), "south": face(f"ram{t}_s", extra[f"ram{t}_s"]),
                    "west": tile("Q", "glow") if t >= 3 else tile(mat)}, emissive=False)
        if t >= 3:                                                          # barra de luz e pente de aletas no topo
            comp(b, "barra_luz", (4.5, 10, 3.5), (5, 12, 4.5), "Q", "glow", emissive=True)
            comp(b, "aleta", (4.5, 8.5, 3.5), (5, 9, 4.5), "W" if t >= 4 else "T")
            comp(b, "aleta", (4.5, 13, 3.5), (5, 13.5, 4.5), "W" if t >= 4 else "T")

    # ---------------- GPUs ----------------
    for t in range(1, 7):
        b.group = f"gpu_t{t}"
        lo = 4.5 if t == 1 else 4
        h = 6 - lo
        mat = {1: "K", 2: "T", 3: "T", 4: "S", 5: "W", 6: "W"}[t]
        bg = {1: T[1], 2: T[2], 3: T[2], 4: SIL[2], 5: W[2], 6: W[3]}[t]
        fans = icon_art(ICON.gpu(t), bg).rotate(90, expand=True)           # pcb/contatos para o lado da placa
        extra[f"gpu{t}_fans"], extra[f"gpu{t}_edge"], extra[f"gpu{t}_bp"] = fans, gpu_edge_image(t, h), gpu_backplate_image(t)
        comp(b, "carenagem", (2.5, lo, 2.5), (8, 6, 13.5), mat,
             faces={"down": face(f"gpu{t}_fans", fans), "west": face(f"gpu{t}_edge", extra[f"gpu{t}_edge"])})
        comp(b, "pcb", (2.5, 6, 2.5), (8, 6.5, 13.5), "G" if t == 1 else "N")
        comp(b, "backplate", (2.5, 6.5, 2.5), (8, 7, 13.5), mat, faces={"up": face(f"gpu{t}_bp", extra[f"gpu{t}_bp"])})
        comp(b, "suporte", (2.5, lo - .5, 13.5), (8, 7, 14), "S", "slots")
        comp(b, "forca", (8, 5, 10), (8.5, 6, 11.5), "K", "slots")
        if t >= 3:
            comp(b, "led", (8, lo + .5, 3.5), (8.5, lo + 1, 9.5), "Q", "glow", emissive=True)
        if t >= 5:
            comp(b, "led", (8, 6.5, 3), (8.5, 7, 13), "Q", "glow", emissive=True)

    # ---------------- discos ----------------
    b.group = "drive_t1"                                                    # HDD 3,5" na baia
    extra["hdd_top"], extra["hdd_side"] = hdd_top_image(), drive_side_image(5.5, 1, SIL[2])
    comp(b, "trilho", (9, 1.5, 1.5), (9.5, 2, 7), "T")
    comp(b, "trilho", (13.5, 1.5, 1.5), (14, 2, 7), "T")
    comp(b, "hdd", (9.5, 1.5, 1.5), (13.5, 2.5, 7), "S", faces={"up": face("hdd_top", extra["hdd_top"]),
                                                              "west": face("hdd_side", extra["hdd_side"])})
    b.group = "drive_t2"                                                    # SSD 2,5"
    extra["ssd_top"], extra["ssd_side"] = ssd_top_image(), drive_side_image(4, .5, T[2])
    comp(b, "ssd", (10, 1.5, 2), (13, 2, 6), "T", faces={"up": face("ssd_top", extra["ssd_top"]),
                                                       "west": face("ssd_side", extra["ssd_side"])})
    for t, n in ((3, "drive_5tb"), (4, "drive_10tb")):                      # M.2 direto na placa
        b.group = f"drive_t{t}"
        art = icon_art(ICON.drive(t), (30, 32, 36))
        extra[f"m2_{t}"] = art
        thick = (1.5, 2) if t == 3 else (1.5, 2.5)
        comp(b, "m2", (thick[0], 7, 6.5), (thick[1], 8.5, 11), "T", faces={"west": face(f"m2_{t}", art)})
        comp(b, "m2_parafuso", (1.5, 7.5, 11), (2, 8, 11.5), "B")
    b.group = "drive_t5"                                                    # quantico na baia, cristal aceso
    art = icon_art(ICON.drive(5), SIL[2])
    extra["q50"] = art
    comp(b, "quantico", (9.5, 1.5, 1.5), (13.5, 4.5, 6), "S", faces={"west": face("q50", art)})
    comp(b, "cristal", (13.5, 2.5, 2.5), (14, 3.5, 3.5), "Q", "glow", emissive=True)

    # ---------------- fonte e cabos trancados ----------------
    b.group = "psu"
    extra["psu_side"], extra["psu_front"] = psu_side_image(), psu_front_image()
    comp(b, "fonte", (1.5, 1.5, 9), (7.5, 4, 15), "T", faces={"west": face("psu_side", extra["psu_side"]),
                                                            "north": face("psu_front", extra["psu_front"]),
                                                            "up": ("tile", "T", "slots")})
    b.group = "psu_cables"                                                  # cabos (o BER desenha junto com a fonte)
    comp(b, "cabo_24p", (2, 1.5, 2), (3, 2.5, 9), "K", "pipe")             # pelo piso ate a frente
    comp(b, "cabo_24p", (2, 2.5, 2), (3, 9, 2.5), "K", "pipe")             # sobe na frente da placa
    for y0 in (3.5, 5.5, 7.5):
        comp(b, "pente_cabo", (1.5, y0, 1.5), (3.5, y0 + .5, 2.5), "Q", "glow", emissive=True)
    comp(b, "cabo_gpu", (7.5, 2.5, 10.5), (8, 3, 11.5), "K")              # sai da fonte
    comp(b, "cabo_gpu", (8, 2.5, 10.5), (8.5, 5, 11.5), "K", "pipe")       # sobe ate a forca da GPU
    b.group = None
