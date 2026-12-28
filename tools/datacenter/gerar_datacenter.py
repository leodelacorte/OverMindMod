"""
Computacao da Era 3 (Data Center, rede, Terminal de IA e PC Pessoal): texturas 32 px dos blocos, modelos JSON em
elementos (proporcoes das pranchas em referencias/), blockstates (cabo em multipart, mesa com pes por lado),
loot tables, tags, receitas progressivas e os 25 icones 16x16 do hardware (fieis as pranchas de RAM, CPU e
discos; GPUs no mesmo estilo). Paleta da Era 3: titanio grafite, ceramica branca e LED ciano; o Tier 1 usa PCB
verde classica. Previa em tools/datacenter/previa_datacenter.png.

Uso: python tools/datacenter/gerar_datacenter.py
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "acelerador"))
sys.path.insert(0, os.path.join(HERE, "..", "supercritico"))
from gerar_supercritico import Tex, N, CER, WH, mix, write_json, ASSETS, DATA, RES  # noqa: E402
from gerar_acelerador import GR, CY, CY_L, CY_D, CY_G, SCREEN, bolt, led, graphite_frame, white_plate  # noqa: E402

PCB = [(18, 60, 34), (30, 92, 52), (46, 122, 70), (70, 150, 92), (110, 180, 120)]   # PCB verde (tier 1)
BLUE = [(20, 40, 80), (34, 64, 120), (52, 90, 160), (90, 130, 196), (150, 180, 230)]
GOLD = (214, 176, 84)
SILVER = [(110, 116, 124), (150, 156, 164), (190, 196, 204), (220, 224, 230), (246, 248, 250)]
GREEN_LED = (90, 214, 110)
RED_LED = (220, 70, 60)


def T(name):
    return "modtek:block/" + name


def save_block(t, name):
    return t.save("block", name + ".png")


# ============================================================================================
# Texturas dos blocos (32 px)
# ============================================================================================
def rack_front():
    """Porta de vidro: moldura de titanio com cantoneiras brancas, vidro translucido, macanetas e LEDs laterais."""
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    t.rect(4, 3, 26, 29, (150, 215, 230), 60)               # vidro (translucido)
    for k in range(-N, N, 10):                               # reflexos
        for d in range(4):
            t.px(k + d + 8, 5 + d, WH, 120)
            t.px(k + d + 9, 5 + d, WH, 90)
    t.rect(3, 2, 27, 3, GR[4])
    t.rect(3, 29, 27, 30, GR[0])
    for (x, y) in ((0, 0), (N - 5, 0), (0, N - 5), (N - 5, N - 5)):
        t.bevel(x, y, x + 5, y + 5, CER)
        t.px(x + 2, y + 2, GR[1])
    t.rect(27, 12, 29, 20, SILVER[2])                        # macaneta
    t.rect(1, 8, 3, 11, SILVER[1])                           # dobradicas
    t.rect(1, 21, 3, 24, SILVER[1])
    for y in (6, 8, 10, 22, 24, 26):                         # LEDs da coluna
        t.rect(28, y, 30, y + 1, CY)
    return save_block(t, "dc_rack_front")


def rack_side():
    t = Tex()
    graphite_frame(t, 2)
    for (x, y) in ((0, 0), (N - 5, 0), (0, N - 5), (N - 5, N - 5)):
        t.bevel(x, y, x + 5, y + 5, CER)
    t.rect(7, 5, 8, 27, GR[0])                               # cabos verticais
    t.rect(9, 5, 10, 27, GR[0])
    for y in (8, 10, 12, 20, 22, 24):                        # venezianas com brilho ciano
        t.rect(18, y, 27, y + 1, GR[0])
        t.rect(19, y, 26, y + 1, CY_D)
    return save_block(t, "dc_rack_side")


def rack_back():
    t = Tex()
    graphite_frame(t, 2)
    for cy in (9, 22):                                       # 2 ventoinhas
        t.circle(10, cy, 6, GR[0])
        t.circle(10, cy, 6, GR[3], ring=1)
        for a in range(4):
            ang = a * math.pi / 2 + .4
            t.px(round(10 + math.cos(ang) * 3), round(cy + math.sin(ang) * 3), GR[3])
        t.circle(10, cy, 1.5, GR[2])
    t.bevel(19, 5, 28, 12, GR, inset=True)                   # tomada
    t.rect(21, 7, 26, 10, SCREEN)
    t.px(17, 7, CY)
    t.px(17, 8, CY)
    for x in (20, 24):                                       # portas de rede
        t.rect(x, 16, x + 3, 19, GR[0])
        t.px(x + 1, 17, CY)
    t.rect(20, 23, 23, 28, GR[0])
    t.rect(24, 23, 27, 28, GR[0])
    return save_block(t, "dc_rack_back")


def rack_top():
    t = Tex()
    graphite_frame(t, 2)
    for (x, y) in ((0, 0), (N - 5, 0), (0, N - 5), (N - 5, N - 5)):
        t.bevel(x, y, x + 5, y + 5, CER)
    for y in range(8, 25, 3):                                # grade
        t.rect(8, y, 24, y + 1, GR[0])
    return save_block(t, "dc_rack_top")


def rack_inner():
    """Interior do rack (paredes e fundo): grafite escuro com trilhos das baias."""
    t = Tex()
    t.rect(0, 0, N, N, (26, 30, 36))
    for y in range(4, N, 7):
        t.rect(0, y, N, y + 1, (44, 50, 58))
    for x in (2, 29):
        t.rect(x, 0, x + 1, N, (58, 64, 74))
        for y in range(2, N, 4):
            t.px(x, y, (20, 22, 26))
    return save_block(t, "dc_rack_inner")


def cooler_front():
    t = Tex()
    graphite_frame(t, 2)
    for (x, y) in ((0, 0), (N - 4, 0), (0, N - 4), (N - 4, N - 4)):
        t.bevel(x, y, x + 4, y + 4, CER)
    for y in range(5, 27):                                   # grade de ar
        if y in (15, 16):
            continue
        for x in range(5, 15, 2):
            t.px(x, y, GR[0])
    t.rect(5, 15, 15, 16, CY)                                # barra ciano
    t.rect(17, 5, 28, 11, SCREEN)                            # display "18C"
    for x in (18, 20, 22, 24, 25, 26):
        t.rect(x, 6, x + 1, 10, CY if x < 25 else CY_D)
    for x, c in ((18, CY), (20, CY), (22, GR[3]), (24, RED_LED)):
        t.rect(x, 13, x + 1, 14, c)
    t.rect(18, 17, 22, 20, CER[3])                           # manometros
    t.rect(23, 17, 27, 20, CER[3])
    t.rect(18, 22, 20, 28, CY_D)                             # nivel de refrigerante
    t.rect(18, 25, 20, 28, CY)
    return save_block(t, "dc_cooler_front")


def cooler_side():
    t = Tex()
    graphite_frame(t, 2)
    for (x, y) in ((0, 0), (N - 4, 0), (0, N - 4), (N - 4, N - 4)):
        t.bevel(x, y, x + 4, y + 4, CER)
    for cy in (9, 22):
        t.bevel(5, cy - 3, 11, cy + 3, GR)
        t.rect(7, cy - 1, 9, cy + 1, SCREEN)
    t.rect(22, 6, 27, 7, CY)
    t.rect(22, 9, 27, 10, CY)
    for y in range(20, 27, 2):
        t.rect(20, y, 27, y + 1, GR[0])
    return save_block(t, "dc_cooler_side")


def cooler_top():
    t = Tex()
    graphite_frame(t, 2)
    t.circle(16, 12, 8, GR[0])
    t.circle(16, 12, 8, GR[3], ring=1)
    for a in range(6):
        ang = a * math.pi / 3
        for r in range(2, 7):
            t.px(round(16 + math.cos(ang + r * .12) * r), round(12 + math.sin(ang + r * .12) * r), GR[3])
    for y in range(22, 28, 2):
        t.rect(6, y, 26, y + 1, GR[0])
    return save_block(t, "dc_cooler_top")


def fiber():
    t = Tex(16)
    for y in range(16):
        for x in range(16):
            c = CY_L if x in (6, 7) else CY if 4 <= x <= 11 else CY_D
            t.px(x, y, c)
    for y in range(0, 16, 4):
        t.rect(0, y, 16, y + 1, CY_D)
    t.save("block", "dc_fiber.png")
    t = Tex(16)
    t.bevel(0, 0, 16, 16, GR)
    t.rect(4, 4, 12, 12, CY)
    t.rect(6, 6, 10, 10, CY_L)
    t.save("block", "dc_fiber_core.png")


def router_front():
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    t.bevel(2, 2, 30, 14, GR, inset=True)
    for r in range(2):                                       # 8 portas com cabos ciano
        for c in range(4):
            x, y = 4 + c * 5, 3 + r * 5
            t.bevel(x, y, x + 4, y + 4, SILVER)
            t.rect(x + 1, y, x + 3, y + 2, CY)
            t.rect(x + 1, y + 4, x + 3, y + 5, CY_D)
    for y in (4, 8, 12):
        t.rect(25, y, 27, y + 1, GREEN_LED)
        t.rect(22, y, 24, y + 1, CY)
    t.rect(3, 17, 18, 22, GR[0])                             # portas de baixo
    t.rect(19, 17, 29, 23, SCREEN)                           # tela de sinal
    for i, h in enumerate((1, 2, 3, 4)):
        t.rect(23 + i * 1, 22 - h, 24 + i * 1, 22, CY)
    t.rect(4, 18, 5, 21, CY)
    t.rect(9, 18, 10, 21, CY)
    return save_block(t, "dc_router_front")


def router_side():
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    white_plate(t, 3, 3, 18, 20)
    for y in range(6, 18, 2):
        t.rect(7, y, 14, y + 1, GR[1])
    white_plate(t, 20, 3, 29, 11)
    white_plate(t, 20, 14, 29, 29)
    t.rect(4, 23, 18, 24, GR[0])
    t.rect(22, 11, 23, 13, GREEN_LED)
    t.rect(24, 11, 25, 13, CY)
    return save_block(t, "dc_router_side")


def router_top():
    t = Tex()
    t.bevel(0, 0, N, N, CER)
    t.bevel(8, 4, 24, 12, GR, inset=True)
    for y in range(5, 11, 2):
        t.rect(10, y, 22, y + 1, GR[0])
    for y in range(16, 21, 2):
        t.rect(5, y, 13, y + 1, GR[1])
    t.rect(0, 0, 2, N, GR[2])
    t.rect(N - 2, 0, N, N, GR[2])
    return save_block(t, "dc_router_top")


def antenna_base():
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    for (x, y) in ((0, 0), (N - 5, 0), (0, N - 5), (N - 5, N - 5)):
        t.bevel(x, y, x + 5, y + 5, GR)
        t.px(x + 2, y + 2, GR[0])
    t.rect(5, 0, 27, 3, CER[3])
    t.rect(6, 7, 16, 16, SCREEN)
    for y in (9, 11, 13):
        t.rect(7, y, 14, y + 1, CY)
    t.rect(18, 7, 26, 10, SCREEN)
    t.rect(19, 8, 25, 9, CY_D)
    for x in (7, 10, 13):
        t.rect(x, 20, x + 2, 22, CY if x == 7 else GR[0])
    t.bevel(18, 18, 26, 26, SILVER)
    t.rect(20, 20, 24, 24, GR[0])
    return save_block(t, "dc_antenna_base")


def dish():
    t = Tex(16)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            c = SILVER[4] if d < 2 else SILVER[3] if d < 5 else SILVER[2] if d < 7 else SILVER[1]
            t.px(x, y, c)
    for a in range(8):
        ang = a * math.pi / 4
        for r in range(2, 8):
            t.px(round(7.5 + math.cos(ang) * r), round(7.5 + math.sin(ang) * r), SILVER[1])
    t.save("block", "dc_dish.png")
    t = Tex(16)
    t.rect(0, 0, 16, 16, CY)
    t.rect(5, 0, 11, 16, CY_L)
    t.save("block", "dc_glow.png")


def terminal_textures():
    t = Tex()                                                # tela dupla
    t.rect(0, 0, N, N, GR[1])
    t.rect(1, 1, 15, 15, SCREEN)
    t.rect(17, 1, 31, 15, SCREEN)
    t.circle(5, 10, 3, CY, ring=1)
    for i, h in enumerate((2, 4, 3, 6)):
        t.rect(9 + i, 12 - h, 10 + i, 12, CY)
    t.rect(2, 3, 8, 4, CY_D)
    pts = [(20, 4), (24, 8), (28, 4), (24, 12), (20, 8)]
    for a in pts:
        for b in pts:
            for k in range(5):
                t.px(round(a[0] + (b[0] - a[0]) * k / 4), round(a[1] + (b[1] - a[1]) * k / 4), CY_D)
    for p in pts:
        t.px(p[0], p[1], CY_L)
    t.rect(0, 16, N, N, GR[2])                               # teclado iluminado
    for y in (18, 22, 26):
        for x in range(2, 24, 3):
            t.rect(x, y, x + 2, y + 2, GR[0])
            t.px(x, y + 1, CY)
    t.circle(27, 24, 2, CY)
    save_block(t, "dc_terminal_console")
    t = Tex()                                                # frente de baixo: janela com chip
    t.bevel(0, 0, N, N, GR)
    t.bevel(0, 0, 5, N, CER)
    t.bevel(N - 5, 0, N, N, CER)
    t.bevel(7, 3, 25, 25, GR, inset=True)
    t.rect(8, 4, 24, 24, (14, 40, 50))
    t.bevel(13, 10, 19, 16, GR)
    t.rect(14, 11, 18, 15, CY)
    for k in range(4):
        t.rect(10, 11 + k * 1, 13, 12 + k * 1, CY_D) if k % 2 == 0 else None
        t.rect(19, 11 + k, 22, 12 + k, CY_D) if k % 2 == 0 else None
    t.rect(15, 5, 17, 10, CY_D)
    t.rect(15, 16, 17, 22, CY_D)
    t.rect(0, 27, N, N, GR[0])
    save_block(t, "dc_terminal_front")
    t = Tex()                                                # lateral branca com aletas ciano
    t.bevel(0, 0, N, N, CER)
    t.bevel(14, 3, 29, 14, GR, inset=True)
    for x in range(16, 28, 2):
        t.rect(x, 5, x + 1, 12, CY)
    t.rect(18, 18, 27, 20, CY_D)
    t.bevel(0, 23, N, N, GR)
    t.rect(4, 17, 6, 30, CY)
    t.rect(8, 17, 10, 30, CY)
    save_block(t, "dc_terminal_side")
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    t.bevel(9, 9, 23, 23, GR)
    t.rect(11, 11, 21, 21, CY)
    t.rect(13, 13, 19, 19, CY_L)
    for (x, y) in ((1, 1), (25, 1)):
        t.bevel(x, y, x + 6, y + 4, CER)
    save_block(t, "dc_terminal_top")


def desk_textures():
    t = Tex()
    t.bevel(0, 0, N, N, CER)
    t.rect(0, 0, N, 1, CER[4])
    save_block(t, "dc_desk_top")
    t = Tex(16)
    t.bevel(0, 0, 16, 16, GR)
    t.save("block", "dc_desk_leg.png")
    t = Tex(16)
    t.bevel(0, 0, 16, 16, SILVER)
    for x in range(2, 15, 3):
        t.rect(x, 4, x + 2, 12, SILVER[1])
    t.save("block", "dc_desk_tray.png")


def monitor_textures():
    for on in (False, True):
        t = Tex()
        t.rect(0, 0, N, N, CER[3])
        t.bevel(0, 0, N, N, CER)
        t.rect(2, 2, 30, 26, GR[0])
        t.rect(3, 3, 29, 25, SCREEN if on else (24, 28, 34))
        if on:
            t.rect(4, 4, 15, 13, (24, 60, 80))
            pts = [(5, 11), (7, 9), (9, 10), (11, 7), (14, 5)]
            for a, b in zip(pts, pts[1:]):
                for k in range(5):
                    t.px(round(a[0] + (b[0] - a[0]) * k / 4), round(a[1] + (b[1] - a[1]) * k / 4), CY_L)
            t.rect(4, 15, 15, 24, (24, 60, 80))
            for i, h in enumerate((2, 4, 3, 6, 5, 7, 4, 6)):
                t.rect(5 + i, 23 - h, 6 + i, 23, CY)
            t.rect(17, 4, 28, 24, (20, 50, 66))
            for y in range(6, 18, 2):
                t.rect(18, y, 18 + (y * 7) % 9 + 2, y + 1, CY_D)
            t.rect(21, 18, 28, 24, (60, 130, 160))
            t.rect(22, 21, 26, 23, CY)
        else:
            t.rect(4, 4, 9, 5, (50, 56, 64))
        t.rect(24, 28, 25, 29, GR[2])
        t.rect(26, 28, 27, 29, GR[2])
        t.rect(28, 28, 29, 29, GREEN_LED if on else GR[2])
        save_block(t, "dc_monitor_on" if on else "dc_monitor_off")
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    for y in (6, 8, 10):
        t.rect(8, y, 24, y + 1, GR[0])
    t.bevel(12, 14, 20, 24, GR)
    save_block(t, "dc_monitor_back")


def keyboard_textures():
    t = Tex()
    t.rect(0, 0, N, N, GR[0])
    for r in range(6):
        for c in range(14):
            x, y = 1 + c * 2 + (r % 2), 2 + r * 5
            if x + 1 < N:
                t.rect(x, y, x + 2, y + 3, GR[2])
                t.px(x, y + 3, CY)
    t.rect(6, 27, 20, 30, GR[2])
    t.rect(1, 2, 3, 5, CY)
    save_block(t, "dc_keyboard")
    t = Tex(16)
    t.bevel(0, 0, 16, 16, GR)
    t.rect(7, 2, 9, 7, GR[0])
    t.rect(1, 8, 2, 15, CY)
    t.rect(14, 8, 15, 15, CY)
    t.save("block", "dc_mouse.png")


def case_textures():
    t = Tex()                                                # frente padrao: tela de malha + painel branco
    t.bevel(0, 0, N, N, GR)
    t.bevel(2, 2, 21, 30, GR, inset=True)
    for y in range(3, 29):
        for x in range(3, 20):
            if (x + y) % 2 == 0:
                t.px(x, y, GR[0])
    t.bevel(22, 0, N, N, CER)
    t.bevel(24, 3, 30, 9, GR)
    t.circle(27, 6, 2, CY, ring=.8)
    t.rect(26, 11, 28, 15, CY_D)
    t.circle(27, 18, 1.5, GR[0])
    t.rect(26, 21, 28, 22, GREEN_LED)
    t.rect(26, 23, 28, 24, RED_LED)
    save_block(t, "dc_case_front")
    t = Tex()                                                # lateral com janela (translucida)
    t.bevel(0, 0, N, N, GR)
    t.rect(4, 4, 15, 17, (150, 215, 230), 70)
    t.rect(4, 4, 15, 5, GR[0])
    for d in range(4):
        t.px(6 + d, 13 - d, WH, 140)
    for y in range(20, 27, 2):
        t.rect(5, y, 14, y + 1, GR[0])
    t.bevel(18, 13, 27, 25, GR)
    t.rect(N - 2, 0, N, N, CER[3])
    for (x, y) in ((1, 1), (28, 1), (1, 28), (28, 28)):
        t.px(x, y, GR[0])
    save_block(t, "dc_case_side_window")
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    for (x, y) in ((1, 1), (28, 1), (1, 28), (28, 28)):
        t.px(x, y, GR[0])
    t.rect(N - 2, 0, N, N, CER[3])
    save_block(t, "dc_case_side")
    t = Tex()                                                # traseira: I/O, ventoinha, slots, fonte
    t.bevel(0, 0, N, N, GR)
    t.bevel(3, 3, 11, 15, SILVER)
    for y in (5, 8, 11):
        t.rect(5, y, 9, y + 2, GR[0])
    t.circle(21, 9, 6, GR[0])
    t.circle(21, 9, 6, CY, ring=1)
    for y in range(17, 23, 2):
        t.rect(3, y, 15, y + 1, GR[0])
    t.bevel(3, 24, 29, 30, SILVER)
    t.rect(5, 25, 9, 29, GR[0])
    t.px(22, 27, CY)
    save_block(t, "dc_case_back")
    t = Tex()
    t.bevel(0, 0, N, N, GR)
    for y in range(6, 26, 3):
        t.rect(12, y, 28, y + 1, GR[0])
    t.rect(0, 0, N, 2, CER[3])
    save_block(t, "dc_case_top")
    t = Tex()                                                # panoramico: vidro com fitas ciano
    t.rect(0, 0, N, N, (170, 225, 238), 40)
    for k in range(-N, N, 12):
        for d in range(4):
            t.px(k + d + 8, 6 + d, WH, 120)
    for i in range(N):
        t.px(i, 0, GR[2])
        t.px(i, N - 1, GR[2])
        t.px(0, i, GR[2])
        t.px(N - 1, i, GR[2])
    t.rect(3, 1, 13, 2, CY, 255)
    t.rect(19, 1, 29, 2, CY, 255)
    t.rect(3, N - 2, 13, N - 1, CY, 255)
    t.rect(19, N - 2, 29, N - 1, CY, 255)
    save_block(t, "dc_case_glass")
    t = Tex()
    t.bevel(0, 0, N, N, CER)
    t.rect(0, 0, N, 2, CER[4])
    save_block(t, "dc_case_white")


# ============================================================================================
# Modelos
# ============================================================================================
def faces(tex_by_face, frm, to, auto_uv=True):
    out = {}
    for f, tx in tex_by_face.items():
        if tx is None:
            continue
        (x0, y0, z0), (x1, y1, z1) = frm, to
        if f in ("north", "south"):
            uv = [x0, 16 - y1, x1, 16 - y0]
        elif f in ("east", "west"):
            uv = [z0, 16 - y1, z1, 16 - y0]
        else:
            uv = [x0, z0, x1, z1]
        out[f] = {"uv": uv, "texture": "#" + tx}
    return out


def el(frm, to, tex, rot=None, only=None, full_uv=False):
    """Elemento; tex = textura para todas as faces ou dict por face; only = faces desenhadas."""
    fs = ("north", "south", "east", "west", "up", "down")
    tb = tex if isinstance(tex, dict) else {f: tex for f in fs}
    if only:
        tb = {f: tb.get(f) for f in only}
    e = {"from": frm, "to": to, "faces": faces(tb, frm, to)}
    if full_uv:
        for f in e["faces"].values():
            f["uv"] = [0, 0, 16, 16]
    if rot:
        e["rotation"] = rot
    return e


def model(name, textures, elements, render_type=None, parent=None):
    m = {"credit": "ModTek Era 3 - tools/datacenter/gerar_datacenter.py", "textures": textures}
    if parent:
        m["parent"] = parent
    if render_type:
        m["render_type"] = render_type
    if elements is not None:
        m["elements"] = elements
    write_json(os.path.join(ASSETS, "models", "block", name + ".json"), m)


def six(front, back, side, top, bottom=None):
    return {"north": "front", "south": "back", "east": "side", "west": "side", "up": "top", "down": "bottom"}, \
        {"front": T(front), "back": T(back), "side": T(side), "top": T(top), "bottom": T(bottom or top), "particle": T(side)}


def models():
    # rack: casca + paredes internas (o BER desenha as pecas atras do vidro)
    fmap, tx = six("dc_rack_front", "dc_rack_back", "dc_rack_side", "dc_rack_top")
    tx["inner"] = T("dc_rack_inner")
    els = [el([0, 0, 0], [16, 16, 16], fmap, full_uv=True),
           el([1, 1, 14], [15, 15, 15], "inner", only=("north",), full_uv=True),
           el([1, 1, .5], [1.5, 15, 14], "inner", only=("east",)),
           el([14.5, 1, .5], [15, 15, 14], "inner", only=("west",)),
           el([1, 14.5, .5], [15, 15, 14], "inner", only=("down",)),
           el([1, 1, .5], [15, 1.5, 14], "inner", only=("up",))]
    model("datacenter_rack", tx, els, "minecraft:translucent")

    fmap, tx = six("dc_cooler_front", "dc_cooler_side", "dc_cooler_side", "dc_cooler_top")
    model("rack_cooler", tx, [el([0, 0, 0], [16, 16, 16], fmap, full_uv=True)])

    model("fiber_optic_cable_core", {"core": T("dc_fiber_core"), "particle": T("dc_fiber")},
          [el([6, 6, 6], [10, 10, 10], "core")])
    model("fiber_optic_cable_arm", {"f": T("dc_fiber"), "particle": T("dc_fiber")},
          [el([6.5, 6.5, 0], [9.5, 9.5, 6], "f", only=("east", "west", "up", "down", "north"))])

    fmap, tx = six("dc_router_front", "dc_rack_back", "dc_router_side", "dc_router_top", "dc_rack_top")
    tx["leg"] = T("dc_desk_leg")
    model("network_router", tx, [el([0, 0, 0], [16, 12, 16], fmap),
                                 el([10, 12, 11], [11, 16, 12], "leg"), el([12.5, 12, 11], [13.5, 15, 12], "leg"),
                                 el([4, 12, 4], [12, 12.5, 8], "leg")])

    tx = {"base": T("dc_antenna_base"), "top": T("dc_rack_top"), "metal": T("dc_desk_leg"), "dish": T("dc_dish"),
          "glow": T("dc_glow"), "particle": T("dc_antenna_base")}
    model("uplink_antenna", tx, [
        el([1, 0, 1], [15, 7, 15], {"north": "base", "south": "base", "east": "base", "west": "base", "up": "top", "down": "top"}),
        el([4, 7, 4], [12, 8, 12], "metal"),
        el([6, 8, 7], [10, 11, 9], "metal"),
        el([2, 10, 4], [14, 11, 14], "dish", rot={"angle": 22.5, "axis": "x", "origin": [8, 10.5, 9]}),
        el([3, 9.5, 5], [13, 10, 13], "metal", rot={"angle": 22.5, "axis": "x", "origin": [8, 10.5, 9]}),
        el([7.5, 11, 6], [8.5, 15, 7], "metal", rot={"angle": -22.5, "axis": "x", "origin": [8, 11, 9]}),
        el([7, 14, 4.5], [9, 16, 6.5], "glow", rot={"angle": -22.5, "axis": "x", "origin": [8, 11, 9]}),
        el([1.5, 7, 13], [2.5, 12, 14], "metal"), el([1.25, 12, 12.75], [2.75, 12.5, 14.25], "glow"),
        el([13.5, 7, 13], [14.5, 11, 14], "metal"), el([13, 11, 12.5], [15, 12, 14.5], "dish")], "minecraft:cutout")

    tx = {"console": T("dc_terminal_console"), "front": T("dc_terminal_front"), "side": T("dc_terminal_side"),
          "top": T("dc_terminal_top"), "metal": T("dc_desk_leg"), "glow": T("dc_glow"), "particle": T("dc_terminal_side")}
    model("ai_terminal", tx, [
        el([1, 0, 2], [15, 9, 15], {"north": "front", "south": "side", "east": "side", "west": "side", "up": "metal", "down": "metal"}),
        el([0, 9, 0], [16, 10.5, 16], "metal"),
        el([0, 10.5, 6], [16, 15, 16], {"north": "console", "south": "side", "east": "side", "west": "side", "up": "top", "down": "metal"}),
        el([0, 10.5, 1], [16, 12, 6], {"north": "metal", "east": "metal", "west": "metal", "up": "console", "down": "metal"}),
        el([5, 15, 9], [11, 15.5, 15], "glow")])

    tx = {"top": T("dc_desk_top"), "leg": T("dc_desk_leg"), "tray": T("dc_desk_tray"), "particle": T("dc_desk_top")}
    model("modular_desk_top", tx, [el([0, 13, 0], [16, 16, 16], "top"), el([3, 10, 2], [13, 13, 7], "tray"),
                                   el([1, 2, 13], [15, 3.5, 14], "leg")])
    for side, x0 in (("left", 13), ("right", 1)):           # "esquerda" de quem olha a frente = x alto
        model(f"modular_desk_legs_{side}", tx, [
            el([x0, 0, 1], [x0 + 2, 13, 3], "leg"), el([x0, 0, 13], [x0 + 2, 13, 15], "leg"),
            el([x0 + .5, 2, 3], [x0 + 1.5, 3.5, 13], "leg"),
            el([x0 + .5, 6, 3], [x0 + 1.5, 7, 9], "leg", rot={"angle": 45, "axis": "x", "origin": [x0 + 1, 6.5, 3]})])

    for on in (False, True):
        tx = {"screen": T("dc_monitor_on" if on else "dc_monitor_off"), "back": T("dc_monitor_back"),
              "metal": T("dc_desk_leg"), "white": T("dc_case_white"), "particle": T("dc_monitor_back")}
        model("pc_monitor" + ("_on" if on else ""), tx, [
            el([4, 0, 6], [12, 1, 11], "metal"), el([7, 1, 8.5], [9, 5, 10], "metal"),
            el([0, 4, 7], [16, 14, 8.5], {"north": "screen", "south": "back", "east": "white", "west": "white", "up": "white", "down": "white"},
               full_uv=False)])
        # tela inteira na face da frente
        p = os.path.join(ASSETS, "models", "block", "pc_monitor" + ("_on" if on else "") + ".json")
        m = json.load(open(p, encoding="utf-8"))
        m["elements"][2]["faces"]["north"]["uv"] = [0, 0, 16, 16]
        m["elements"][2]["faces"]["south"]["uv"] = [0, 0, 16, 16]
        write_json(p, m)

    tx = {"keys": T("dc_keyboard"), "metal": T("dc_desk_leg"), "mouse": T("dc_mouse"), "particle": T("dc_keyboard")}
    model("keyboard_and_mouse", tx, [
        el([1, 0, 5], [12, 1.5, 11], {"up": "keys", "north": "metal", "south": "metal", "east": "metal", "west": "metal", "down": "metal"}),
        el([12.5, 0, 6.5], [15, 1.5, 10], "mouse")])
    m = json.load(open(os.path.join(ASSETS, "models", "block", "keyboard_and_mouse.json"), encoding="utf-8"))
    m["elements"][0]["faces"]["up"]["uv"] = [0, 0, 16, 16]
    write_json(os.path.join(ASSETS, "models", "block", "keyboard_and_mouse.json"), m)

    # gabinete padrao: frente de malha, janela lateral (leste), interior escuro
    tx = {"front": T("dc_case_front"), "back": T("dc_case_back"), "window": T("dc_case_side_window"),
          "side": T("dc_case_side"), "top": T("dc_case_top"), "inner": T("dc_rack_inner"), "particle": T("dc_case_side")}
    model("pc_case_standard", tx, [
        el([0, 0, 0], [16, 16, 16], {"north": "front", "south": "back", "east": "window", "west": "side", "up": "top", "down": "side"}, full_uv=True),
        el([.5, .5, .5], [15.5, 15.5, 15.5], "inner", only=("east",), full_uv=True),
        el([.5, .5, .5], [1, 15.5, 15.5], "inner", only=("east",), full_uv=True)], "minecraft:translucent")
    # panoramico: vidro na frente, no leste e no topo; quinas brancas; interior escuro atras
    tx = {"glass": T("dc_case_glass"), "back": T("dc_case_back"), "side": T("dc_case_side"), "white": T("dc_case_white"),
          "inner": T("dc_rack_inner"), "particle": T("dc_case_white")}
    model("pc_case_panoramic", tx, [
        el([0, 0, 0], [16, 16, 16], {"north": "glass", "south": "back", "east": "glass", "west": "side", "up": "glass", "down": "white"}, full_uv=True),
        el([.5, .5, .5], [1, 15.5, 15.5], "inner", only=("east",), full_uv=True),
        el([.5, .5, 15], [15.5, 15.5, 15.5], "inner", only=("north",), full_uv=True),
        el([.5, .5, .5], [15.5, 1, 15.5], "inner", only=("up",), full_uv=True),
        el([0, 0, 0], [16, 1, 16], "white", only=("north", "east", "west", "south")),
        el([15, 1, 0], [16, 15, 1], "white", only=("north", "east"))], "minecraft:translucent")


ROT = {"north": 0, "east": 90, "south": 180, "west": 270}


def blockstates():
    bs = os.path.join(ASSETS, "blockstates")
    import itertools

    def facing_variants(name, props, model_for):
        out = {}
        keys = sorted(props)
        for f, y in ROT.items():
            for vals in itertools.product(*[props[k] for k in keys]):
                combo = dict(zip(keys, vals))
                v = {"model": "modtek:block/" + model_for(combo)}
                if y:
                    v["y"] = y
                key = ",".join(f"{k}={combo[k]}" for k in keys)
                out[("facing=" + f + ("," + key if key else "")) if keys else "facing=" + f] = v
        write_json(os.path.join(bs, name + ".json"), {"variants": out})

    b = ["false", "true"]
    facing_variants("datacenter_rack", {"powered": b, "populated": b}, lambda c: "datacenter_rack")
    for n in ("rack_cooler", "network_router", "uplink_antenna"):
        facing_variants(n, {"active": b}, lambda c, n=n: n)
    facing_variants("ai_terminal", {"online": b, "training": b}, lambda c: "ai_terminal")
    facing_variants("pc_monitor", {"active": b, "connected": b}, lambda c: "pc_monitor" + ("_on" if c["active"] == "true" else ""))
    facing_variants("keyboard_and_mouse", {}, lambda c: "keyboard_and_mouse")
    for n in ("pc_case_standard", "pc_case_panoramic"):
        facing_variants(n, {"powered": b, "populated": b}, lambda c, n=n: n)
    # cabo: multipart (nucleo + braco por direcao)
    arms = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
    mp = [{"apply": {"model": "modtek:block/fiber_optic_cable_core"}}]
    for d, r in arms.items():
        mp.append({"when": {d: "true"}, "apply": dict({"model": "modtek:block/fiber_optic_cable_arm"}, **r)})
    write_json(os.path.join(bs, "fiber_optic_cable.json"), {"multipart": mp})
    # mesa: tampo sempre, pes so do lado sem mesa vizinha
    mp = []
    for f, y in ROT.items():
        rot = {"y": y} if y else {}
        mp.append({"when": {"facing": f}, "apply": dict({"model": "modtek:block/modular_desk_top"}, **rot)})
        mp.append({"when": {"facing": f, "left": "false"}, "apply": dict({"model": "modtek:block/modular_desk_legs_left"}, **rot)})
        mp.append({"when": {"facing": f, "right": "false"}, "apply": dict({"model": "modtek:block/modular_desk_legs_right"}, **rot)})
    write_json(os.path.join(bs, "modular_desk.json"), {"multipart": mp})


BLOCKS = ["datacenter_rack", "rack_cooler", "fiber_optic_cable", "network_router", "uplink_antenna", "ai_terminal",
          "modular_desk", "pc_monitor", "keyboard_and_mouse", "pc_case_standard", "pc_case_panoramic"]


def item_models_loot_tags():
    special = {"fiber_optic_cable": "fiber_optic_cable_core", "modular_desk": None, "pc_monitor": "pc_monitor_on"}
    for n in BLOCKS:
        parent = special.get(n, n)
        if n == "modular_desk":
            m = {"parent": "modtek:block/modular_desk_top"}
            # item da mesa: tampo + os dois pares de pes
            top = json.load(open(os.path.join(ASSETS, "models", "block", "modular_desk_top.json"), encoding="utf-8"))
            legs = []
            for s in ("left", "right"):
                legs += json.load(open(os.path.join(ASSETS, "models", "block", f"modular_desk_legs_{s}.json"), encoding="utf-8"))["elements"]
            m = {"textures": top["textures"], "elements": top["elements"] + legs,
                 "display": {"gui": {"rotation": [30, 225, 0], "scale": [0.625, 0.625, 0.625]}}}
            write_json(os.path.join(ASSETS, "models", "item", n + ".json"), m)
        elif n == "fiber_optic_cable":
            write_json(os.path.join(ASSETS, "models", "item", n + ".json"),
                       {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/fiber_optic_cable"}})
        else:
            write_json(os.path.join(ASSETS, "models", "item", n + ".json"), {"parent": "modtek:block/" + parent})
        write_json(os.path.join(DATA, "loot_tables", "blocks", n + ".json"), {
            "type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0,
                                                  "entries": [{"type": "minecraft:item", "name": "modtek:" + n}],
                                                  "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    tag = os.path.join(RES, "data", "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    obj = json.load(open(tag, encoding="utf-8"))
    for n in BLOCKS:
        if "modtek:" + n not in obj["values"]:
            obj["values"].append("modtek:" + n)
    with open(tag, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


# ============================================================================================
# Icones 16x16 do hardware
# ============================================================================================
def icon():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def outline(img, color=(12, 14, 18)):
    p = img.load()
    pts = {(x, y) for y in range(16) for x in range(16) if p[x, y][3]}
    for y in range(16):
        for x in range(16):
            if not p[x, y][3] and any((x + a, y + b) in pts for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = color + (255,)
    return img


def ram_icon(tier):
    img, d = icon()
    y0, y1 = 5, 11
    pcb = PCB if tier == 1 else BLUE if tier == 2 else [GR[0], GR[1], GR[1], GR[2], GR[3]]
    d.rectangle([1, y0, 14, y1], fill=pcb[2] + (255,))
    d.line([(1, y1), (14, y1)], fill=GOLD + (255,))                  # contatos
    img.putpixel((8, y1), (0, 0, 0, 0))
    if tier == 1:
        for x in (2, 5, 9, 12):
            d.rectangle([x, 6, x + 1, 9], fill=(26, 28, 30, 255))
    elif tier == 2:
        d.rectangle([4, 6, 11, 10], fill=SILVER[3] + (255,))
        d.line([(4, 6), (11, 6)], fill=SILVER[4] + (255,))
        d.rectangle([2, 7, 3, 9], fill=(26, 28, 30, 255))
        d.rectangle([12, 7, 13, 9], fill=(26, 28, 30, 255))
    elif tier == 3:
        d.rectangle([1, 4, 14, 10], fill=GR[2] + (255,))
        for x in range(2, 14, 2):
            img.putpixel((x, 4), GR[0] + (255,))
        d.line([(5, 4), (10, 4)], fill=CY + (255,))
        d.line([(2, 8), (13, 8)], fill=GR[3] + (255,))
    else:
        d.rectangle([1, 3 if tier == 5 else 4, 14, 10], fill=SILVER[3] + (255,))
        d.rectangle([3, 6, 12, 9], fill=GR[0] + (255,))
        d.line([(5, 4 if tier == 4 else 3), (10, 4 if tier == 4 else 3)], fill=CY + (255,))
        d.line([(4, 7), (11, 8)], fill=CY_D + (255,))
        if tier == 5:
            d.rectangle([5, 7, 10, 8], fill=CY + (255,))
            img.putpixel((7, 7), CY_L + (255,))
    return outline(img)


def gpu_icon(tier):
    img, d = icon()
    shroud = {1: [(40, 44, 50), (60, 66, 74)], 2: [GR[1], GR[2]], 3: [GR[1], GR[2]], 4: [SILVER[1], SILVER[2]],
              5: [CER[2], CER[3]], 6: [CER[3], CER[4]]}[tier]
    d.rectangle([1, 5, 14, 11], fill=shroud[0] + (255,))
    d.line([(1, 5), (14, 5)], fill=shroud[1] + (255,))
    d.line([(1, 12), (12, 12)], fill=(PCB[2] if tier == 1 else GR[0]) + (255,))
    d.line([(3, 13), (9, 13)], fill=GOLD + (255,))                   # conector PCIe
    fans = 1 if tier == 1 else 2
    for i in range(fans):
        cx = 5 + i * 6 if fans == 2 else 7
        d.ellipse([cx - 2, 6, cx + 2, 10], fill=(18, 20, 24, 255))
        img.putpixel((cx, 8), (CY if tier >= 3 else GR[3]) + (255,))
    if tier >= 3:
        d.line([(2, 11), (13, 11)], fill=CY + (255,))
    if tier >= 5:
        d.line([(1, 5), (14, 5)], fill=CY + (255,))
    if tier == 6:
        d.rectangle([6, 7, 9, 9], fill=CY_L + (255,))
    return outline(img)


def drive_icon(tier):
    img, d = icon()
    if tier == 1:                                                    # HDD
        d.rectangle([2, 3, 13, 13], fill=SILVER[2] + (255,))
        d.rectangle([4, 5, 11, 9], fill=SILVER[4] + (255,))
        d.line([(5, 6), (10, 6)], fill=GR[1] + (255,))
        d.line([(5, 8), (8, 8)], fill=GR[1] + (255,))
        d.line([(3, 13), (6, 13)], fill=GOLD + (255,))
    elif tier == 2:                                                  # SSD SATA
        d.rectangle([2, 4, 13, 12], fill=GR[1] + (255,))
        d.line([(3, 9), (12, 9)], fill=CY + (255,))
        d.rectangle([4, 6, 6, 7], fill=WH + (255,))
    elif tier in (3, 4):                                             # M.2
        d.rectangle([1, 6, 14, 10], fill=(PCB[1] if tier == 3 else GR[0]) + (255,))
        d.rectangle([2, 5, 10, 10], fill=(GR[1] if tier == 3 else SILVER[2]) + (255,))
        for x in range(3, 10, 2):
            d.line([(x, 6), (x, 9)], fill=(GR[0] if tier == 3 else SILVER[1]) + (255,))
        d.line([(14, 6), (14, 10)], fill=GOLD + (255,))
        d.line([(3, 10), (6, 10)], fill=CY + (255,))
    else:                                                            # quantico
        d.rectangle([2, 3, 13, 12], fill=SILVER[3] + (255,))
        d.rectangle([4, 5, 11, 10], fill=GR[0] + (255,))
        d.rectangle([6, 6, 9, 9], fill=CY + (255,))
        img.putpixel((7, 7), CY_L + (255,))
        d.line([(1, 5), (1, 10)], fill=GOLD + (255,))
        d.line([(14, 4), (14, 11)], fill=CY + (255,))
    return outline(img)


def cpu_icon(tier):
    img, d = icon()
    if tier == 1:
        d.rectangle([1, 1, 14, 14], fill=PCB[2] + (255,))
        d.rectangle([3, 3, 12, 12], fill=SILVER[3] + (255,))
        d.line([(3, 3), (12, 3)], fill=SILVER[4] + (255,))
        d.line([(5, 6), (9, 6)], fill=GR[1] + (255,))
        d.line([(5, 9), (10, 9)], fill=GR[2] + (255,))
        img.putpixel((2, 2), GOLD + (255,))
    else:
        d.rectangle([1, 1, 14, 14], fill=GR[1] + (255,))
        d.rectangle([3, 3, 12, 12], fill=SILVER[2] + (255,))
        d.rectangle([4, 4, 11, 11], fill=GR[0] + (255,))
        for a in ((7, 4), (7, 11), (4, 7), (11, 7)):
            d.line([(7.5, 7.5), a], fill=CY_D + (255,))
        d.rectangle([6, 6, 9, 9], fill=CY + (255,))
        img.putpixel((7, 7), CY_L + (255,))
        img.putpixel((2, 2), GOLD + (255,))
    return outline(img)


def misc_icon(kind):
    img, d = icon()
    if kind == "motherboard_item":
        d.rectangle([1, 1, 14, 14], fill=(24, 34, 40, 255))
        d.rectangle([3, 3, 7, 7], fill=SILVER[2] + (255,))
        d.rectangle([9, 2, 10, 9], fill=GR[0] + (255,))
        d.rectangle([12, 2, 13, 9], fill=GR[0] + (255,))
        d.line([(2, 11), (13, 11)], fill=GR[0] + (255,))
        d.line([(3, 9), (7, 9)], fill=CY + (255,))
        d.line([(2, 13), (8, 13)], fill=CY_D + (255,))
        img.putpixel((5, 5), CY + (255,))
    elif kind == "pc_cpu_cooler":
        d.rectangle([2, 2, 13, 13], fill=GR[1] + (255,))
        d.ellipse([3, 3, 12, 12], fill=(18, 20, 24, 255), outline=CY + (255,))
        for a in range(4):
            ang = a * math.pi / 2 + .5
            d.line([(7.5, 7.5), (7.5 + math.cos(ang) * 3.5, 7.5 + math.sin(ang) * 3.5)], fill=GR[3] + (255,))
        img.putpixel((7, 7), SILVER[3] + (255,))
    elif kind == "pc_psu":
        d.rectangle([1, 3, 14, 13], fill=GR[1] + (255,))
        d.line([(1, 3), (14, 3)], fill=GR[3] + (255,))
        d.ellipse([3, 5, 10, 12], fill=(18, 20, 24, 255), outline=GR[3] + (255,))
        d.rectangle([11, 5, 13, 7], fill=GR[0] + (255,))
        img.putpixel((12, 10), CY + (255,))
        img.putpixel((12, 11), CY + (255,))
    elif kind == "silicon_wafer":
        d.ellipse([1, 1, 14, 14], fill=(90, 100, 130, 255))
        for k in range(3, 14, 3):
            d.line([(k, 2), (k, 13)], fill=(120, 140, 180, 255))
            d.line([(2, k), (13, k)], fill=(120, 140, 180, 255))
        d.line([(4, 3), (7, 3)], fill=(200, 220, 255, 255))
        img.putpixel((7, 14), (0, 0, 0, 0))
        img.putpixel((8, 14), (0, 0, 0, 0))
    elif kind == "fiber_optic_cable":
        for i in range(12):
            x, y = 2 + i, 12 - i * 0.7 + math.sin(i * .8) * 1.5
            d.rectangle([x, y, x + 1, y + 1], fill=CY + (255,))
        d.rectangle([1, 11, 3, 14], fill=GR[2] + (255,))
        d.rectangle([12, 1, 14, 4], fill=GR[2] + (255,))
    return outline(img)


def hardware_icons():
    out = {}
    for t, n in enumerate(("ram_16gb", "ram_32gb", "ram_64gb", "ram_128gb", "ram_256gb", "ram_512gb")):
        out[n] = ram_icon([1, 2, 2, 3, 4, 5][t])
    for t, n in enumerate(("gpu_16gb", "gpu_32gb", "gpu_64gb", "gpu_128gb", "gpu_256gb", "gpu_512gb")):
        out[n] = gpu_icon(t + 1)
    for t, n in enumerate(("drive_500gb", "drive_1tb", "drive_5tb", "drive_10tb", "drive_50tb")):
        out[n] = drive_icon(t + 1)
    # 64 GB: dissipador mais escuro que o de 32 GB
    p = out["ram_64gb"].load()
    for y in range(16):
        for x in range(16):
            if p[x, y][:3] == SILVER[3]:
                p[x, y] = SILVER[1] + (255,)
    out["cpu_tier1"] = cpu_icon(1)
    out["cpu_tier2"] = cpu_icon(2)
    for k in ("motherboard_item", "pc_cpu_cooler", "pc_psu", "silicon_wafer", "fiber_optic_cable"):
        out[k] = misc_icon(k)
    for n, im in out.items():
        im.save(os.path.join(ASSETS, "textures", "item", n + ".png"))
        if n != "fiber_optic_cable":
            write_json(os.path.join(ASSETS, "models", "item", n + ".json"),
                       {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + n}})
    return out


# ============================================================================================
# Receitas progressivas
# ============================================================================================
def recipes():
    r = os.path.join(DATA, "recipes", "datacenter")
    I = lambda i: {"item": i}
    T_ = lambda t: {"tag": t}
    M = lambda n: I("modtek:" + n)

    def shaped(name, pattern, key, count=1):
        write_json(os.path.join(r, name + ".json"), {"type": "minecraft:crafting_shaped", "category": "misc",
                                                     "pattern": pattern, "key": key,
                                                     "result": {"item": "modtek:" + name, "count": count}})

    def shapeless(name, ings, count=1):
        write_json(os.path.join(r, name + ".json"), {"type": "minecraft:crafting_shapeless", "category": "misc",
                                                     "ingredients": ings, "result": {"item": "modtek:" + name, "count": count}})

    ti, gold, red, cu = T_("forge:ingots/titanium"), I("minecraft:gold_ingot"), I("minecraft:redstone"), I("minecraft:copper_ingot")
    shapeless("silicon_wafer", [M("silicon"), I("minecraft:quartz")], 2)
    shaped("motherboard_item", ["WRW", "CGC", "WDW"], {"W": M("silicon_wafer"), "R": red, "C": cu, "G": gold, "D": I("minecraft:green_dye")})
    shaped("pc_cpu_cooler", [" I ", "IBI", " C "], {"I": I("minecraft:iron_ingot"), "B": I("minecraft:iron_bars"), "C": cu})
    shaped("pc_psu", ["III", "RCR", "III"], {"I": I("minecraft:iron_ingot"), "R": I("minecraft:redstone_block"), "C": cu})
    shaped("cpu_tier1", ["GWG", "WRW", "GDG"], {"G": I("minecraft:gold_nugget"), "W": M("silicon_wafer"), "R": red, "D": I("minecraft:green_dye")})
    shaped("cpu_tier2", ["TWT", "WXW", "TCT"], {"T": ti, "W": M("silicon_wafer"), "X": M("exotic_isotope"), "C": M("cpu_tier1")})
    # RAM: cada tier junta 2 do anterior + material
    shaped("ram_16gb", ["WRW", "GDG"], {"W": M("silicon_wafer"), "R": red, "G": I("minecraft:gold_nugget"), "D": I("minecraft:green_dye")})
    chain = [("ram_32gb", "ram_16gb", I("minecraft:lapis_lazuli")), ("ram_64gb", "ram_32gb", gold),
             ("ram_128gb", "ram_64gb", ti), ("ram_256gb", "ram_128gb", I("minecraft:diamond")),
             ("ram_512gb", "ram_256gb", M("exotic_isotope"))]
    for out, prev, mat in chain:
        shaped(out, ["PXP"], {"P": M(prev), "X": mat})
    shaped("gpu_16gb", ["WCW", "RIR", "GGG"], {"W": M("silicon_wafer"), "C": M("pc_cpu_cooler"), "R": red, "I": I("minecraft:iron_ingot"), "G": I("minecraft:gold_nugget")})
    chain = [("gpu_32gb", "gpu_16gb", cu), ("gpu_64gb", "gpu_32gb", gold), ("gpu_128gb", "gpu_64gb", ti),
             ("gpu_256gb", "gpu_128gb", I("minecraft:diamond")), ("gpu_512gb", "gpu_256gb", M("exotic_isotope"))]
    for out, prev, mat in chain:
        shaped(out, ["PXP", " R "], {"P": M(prev), "X": mat, "R": I("minecraft:redstone_block")})
    shaped("drive_500gb", ["III", "IRI", "IWI"], {"I": I("minecraft:iron_ingot"), "R": red, "W": M("silicon_wafer")})
    chain = [("drive_1tb", "drive_500gb", gold), ("drive_5tb", "drive_1tb", ti),
             ("drive_10tb", "drive_5tb", I("minecraft:diamond")), ("drive_50tb", "drive_10tb", M("precipitated_crystal"))]
    for out, prev, mat in chain:
        shaped(out, ["PXP"], {"P": M(prev), "X": mat})
    # blocos
    shaped("fiber_optic_cable", ["GGG", "CRC", "GGG"], {"G": I("minecraft:glass_pane"), "C": I("minecraft:cyan_dye"), "R": red}, 8)
    shaped("datacenter_rack", ["TGT", "TMT", "TRT"], {"T": ti, "G": M("borosilicate_glass"), "M": M("motherboard_item"), "R": I("minecraft:redstone_block")})
    shaped("rack_cooler", ["TFT", "BIB", "TCT"], {"T": ti, "F": M("pc_cpu_cooler"), "B": I("minecraft:iron_bars"), "I": I("minecraft:blue_ice"), "C": cu})
    shaped("network_router", [" R ", "TWT", "TFT"], {"R": I("minecraft:lightning_rod"), "T": ti, "W": M("silicon_wafer"), "F": M("fiber_optic_cable")})
    shaped("uplink_antenna", [" E ", "IDI", "TRT"], {"E": I("minecraft:ender_eye"), "I": I("minecraft:iron_ingot"), "D": I("minecraft:daylight_detector"), "T": ti, "R": M("network_router")})
    shaped("ai_terminal", ["GXG", "TMT", "TCT"], {"G": I("minecraft:glass_pane"), "X": M("exotic_isotope"), "T": ti, "M": M("motherboard_item"), "C": M("cpu_tier1")})
    shaped("modular_desk", ["QQQ", "T T", "T T"], {"Q": I("minecraft:quartz_slab"), "T": I("minecraft:iron_ingot")})
    shaped("pc_monitor", ["IGI", "IWI", " T "], {"I": I("minecraft:iron_ingot"), "G": I("minecraft:glass_pane"), "W": M("silicon_wafer"), "T": I("minecraft:iron_nugget")})
    shaped("keyboard_and_mouse", ["BBB", "IWI"], {"B": I("minecraft:stone_button"), "I": I("minecraft:iron_ingot"), "W": M("silicon_wafer")})
    shaped("pc_case_standard", ["IGI", "I I", "III"], {"I": I("minecraft:iron_ingot"), "G": I("minecraft:glass_pane")})
    shaped("pc_case_panoramic", ["GGG", "G C", "TTT"], {"G": M("borosilicate_glass"), "C": M("pc_case_standard"), "T": ti})


# ============================================================================================
def preview(icons, blocks):
    S = 6
    sheet = Image.new("RGB", (len(icons) * (16 * S + 6) + 6, 16 * S + 12), (30, 33, 39))
    for i, (n, im) in enumerate(icons.items()):
        big = im.resize((16 * S, 16 * S), Image.NEAREST)
        sheet.paste(big, (6 + i * (16 * S + 6), 6), big)
    bsheet = Image.new("RGB", (len(blocks) * (N * 3 + 6) + 6, N * 3 + 12), (30, 33, 39))
    for i, im in enumerate(blocks):
        big = im.resize((N * 3, N * 3), Image.NEAREST)
        bsheet.paste(big, (6 + i * (N * 3 + 6), 6), big)
    w = max(sheet.width, bsheet.width)
    out = Image.new("RGB", (w, sheet.height + bsheet.height), (30, 33, 39))
    out.paste(sheet, (0, 0))
    out.paste(bsheet, (0, sheet.height))
    out.save(os.path.join(HERE, "previa_datacenter.png"))


def main():
    blocks = [rack_front(), rack_side(), rack_back(), rack_top(), rack_inner(), cooler_front(), cooler_side(), cooler_top(),
              router_front(), router_side(), router_top(), antenna_base()]
    fiber()
    dish()
    terminal_textures()
    desk_textures()
    monitor_textures()
    keyboard_textures()
    case_textures()
    for n in ("dc_terminal_console", "dc_terminal_front", "dc_terminal_side", "dc_monitor_on", "dc_keyboard",
              "dc_case_front", "dc_case_side_window", "dc_case_back", "dc_case_glass"):
        blocks.append(Image.open(os.path.join(ASSETS, "textures", "block", n + ".png")))
    models()
    blockstates()
    item_models_loot_tags()
    icons = hardware_icons()
    recipes()
    preview(icons, blocks)
    # Os modelos/icones simples daqui foram substituidos pelos geradores novos (metodo da Bancada e icones 32x32):
    # roda-os de novo para que a versao nova sempre fique por cima (receitas, loot, tags e lang continuam daqui).
    import subprocess
    tools = os.path.abspath(os.path.join(HERE, ".."))
    for script in ("rack/gerar_rack.py", "pc/gerar_pc.py", "era3/gerar_blocos_pc_ia.py", "itens_era3/gerar_icones_hardware.py",
                   "era3/gerar_cabo_rede.py"):
        subprocess.run([sys.executable, os.path.join(tools, script)], check=True)
    print("ok ->", os.path.join(HERE, "previa_datacenter.png"))


if __name__ == "__main__":
    main()
