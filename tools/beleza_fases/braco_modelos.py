"""Texturas e modelos do braco robotico. Uso: python braco_modelos.py"""
import json
import math
import os
import random
import sys

import numpy as np
from PIL import Image

from modelos import A, box, modelo

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "era1"))
import era1  # noqa: E402

rnd = random.Random(7)


def tex(nome, base, linhas=(), rebites=False, ruido=7, borda=True, faixa=None, brilho=False):
    a = np.zeros((32, 32, 4), np.uint8)
    for y in range(32):
        for x in range(32):
            c = np.array(base, float) + rnd.randint(-ruido, ruido)
            c *= 1.1 - .2 * y / 31
            if faixa and ((x + y) // 8) % 2:
                c = np.array(faixa, float)
            if borda:
                if x == 0 or y == 0:
                    c = c * 1.35 + 14
                elif x == 31 or y == 31:
                    c *= .55
                elif x == 1 or y == 1:
                    c = c * 1.15 + 5
            if y in linhas:
                c *= .6
            if y - 1 in linhas:
                c = c * 1.25 + 8
            if brilho:
                d = math.hypot(x - 15.5, y - 15.5) / 22
                c = np.array(base, float) + (255 - np.array(base, float)) * max(0, .75 - d)
            a[y, x] = (*np.clip(c, 0, 255), 255)
    if rebites:
        for x, y in ((4, 4), (26, 4), (4, 26), (26, 26)):
            a[y:y + 3, x:x + 3, :3] = (60, 50, 45)
            a[y:y + 2, x:x + 2, :3] = (235, 230, 215)
    Image.fromarray(a).save(f"{A}/textures/block/bz_{nome}.png")


def cil_x(x0, x1, y, z, r, t):
    k = r * .83
    return [box(x0, y - k, z - k, x1, y + k, z + k, t), box(x0 + .02, y - k, z - k, x1 - .02, y + k, z + k, t, rot=("x", 45, (8, y, z)))]


def cil_y(x, z, y0, y1, r, t):
    k = r * .83
    return [box(x - k, y0, z - k, x + k, y1, z + k, t), box(x - k, y0 + .02, z - k, x + k, y1 - .02, z + k, t, rot=("y", 45, (x, y0, z)))]


def main():
    # a mesma paleta das outras maquinas (tools/era1): latao, madeira e metal azulado; nada de laranja proprio
    era1.familia("mecanica")
    for nome, mat, estilo in (("laranja", "B", "rivet"), ("laranja2", "M", None), ("preto", "F", "rivet"), ("cabo", "F", "under"),
                              ("prata", "S", "pipe"), ("cromo", "S", None), ("faixa", "B", "pipe")):
        im = era1.tile_img(mat, 32, 32, estilo).convert("RGBA")
        if nome in ("laranja", "faixa"):                             # latao envelhecido: o braco nao grita na fabrica
            im = Image.merge("RGBA", [c.point(lambda v, k=k: int(v * k)) for c, k in zip(im.split(), (.74, .72, .74, 1))])
        im.save(f"{A}/textures/block/bz_{nome}.png")
    tex("branco", (236, 244, 250), borda=False, ruido=3)          # recebe a cor do estado
    tex("solda", (255, 150, 30), brilho=True, borda=False)

    base = [box(0, 0, 0, 16, 1.5, 16, "faixa"), box(.5, 1.5, .5, 15.5, 3, 15.5, "ferro")] + cil_y(8, 8, 3, 6, 7, "preto")
    modelo("robot_arm", base)
    turret = cil_y(8, 8, 7, 10, 6.2, "laranja") + [box(2.5, 10, 4, 5, 16, 12, "laranja2"), box(11, 10, 4, 13.5, 16, 12, "laranja2"),
                                                    box(5, 6.5, 0, 11, 10, 4, "preto")]
    turret += cil_x(1.5, 14.5, 13, 8, 3.6, "preto") + cil_x(.8, 15.2, 13, 8, 1.7, "prata")
    modelo("robot_arm_turret", turret)
    modelo("robot_arm_light", cil_y(8, 8, 6, 7, 6.6, "branco"))
    # braco e antebraco: o eixo fica em (8, 8, 8) e a peca sobe ate 8 + comprimento
    modelo("robot_arm_upper", [box(4, 8, 5.3, 6.4, 26, 10.7, "laranja"), box(9.6, 8, 5.3, 12, 26, 10.7, "laranja"), box(6.4, 8, 6.7, 9.6, 26, 9.3, "preto"),
                               box(12, 9, 3, 13.2, 25, 4.2, "cabo"), box(12, 23.8, 4.2, 13.2, 25, 7, "cabo")]
           + cil_x(2.6, 13.4, 26, 8, 4.2, "preto") + cil_x(2, 14, 26, 8, 2.4, "laranja") + cil_x(1.4, 14.6, 26, 8, 1, "cromo"))
    modelo("robot_arm_fore", [box(5, 8, 5.5, 11, 17, 10.5, "laranja"), box(5.8, 17, 6.1, 10.2, 24, 9.9, "laranja2"), box(4.6, 15, 5.2, 11.4, 18, 10.8, "preto"),
                              box(11.5, 9, 3.5, 12.7, 23, 4.7, "cabo")]
           + cil_x(4.6, 11.4, 24, 8, 2.6, "preto") + cil_x(4, 12, 24, 8, 1.2, "prata"))
    modelo("robot_arm_piston", [box(6.8, 8, 6.8, 9.2, 18, 9.2, "preto"), box(7.4, 17, 7.4, 8.6, 24, 8.6, "cromo")])
    # ferramentas: penduradas do pulso (8, 8, 8), a ponta fica em y = -2
    modelo("robot_arm_gripper", cil_y(8, 8, 3.5, 7, 2.6, "preto") + [box(3.5, 2, 6, 12.5, 3.5, 10, "prata")])
    modelo("robot_arm_finger", [box(7.3, -2, 6.8, 8.7, 2, 9.2, "cromo"), box(7.3, -2, 6.8, 8.7, -1, 9.2, "laranja")])
    modelo("robot_arm_welder", cil_y(8, 8, 3, 7, 2.2, "laranja") + cil_y(8, 8, 1, 3, 1.3, "cobre") + cil_y(8, 8, -1, 1, .6, "cromo")
           + cil_y(8, 8, -2, -1, .9, "solda") + [box(5, -1, 6, 6, 7, 7, "cabo")])
    modelo("robot_arm_press", cil_y(8, 8, 3, 7, 3, "preto") + cil_y(8, 8, .5, 3, 1.5, "cromo")
           + [box(2.5, -2, 2.5, 13.5, .5, 13.5, "ferro"), box(2.3, -1.1, 2.3, 13.7, -.3, 13.7, "faixa")])
    modelo("robot_arm_wrench", cil_y(8, 8, 2, 7, 2.8, "verde") + cil_y(8, 8, 1, 2, 3.1, "prata"))
    modelo("robot_arm_bit", [box(7.2, -2, 7.2, 8.8, 1, 8.8, "cromo"), box(6, -2, 7.4, 10, -1, 8.6, "prata")])
    # o icone do item: o braco montado, com os angulos que o jogo aceita nos modelos
    def girado(x0, y0, z0, x1, y1, z1, t, ang, o):
        return box(x0, y0, z0, x1, y1, z1, t, rot=("x", ang, o))
    item = base + cil_y(8, 8, 7, 10, 6.2, "laranja") + cil_x(1.5, 14.5, 12, 8, 3, "preto")
    item += [girado(5, 12, 6, 11, 26, 10, "laranja", -22.5, (8, 12, 8))] + cil_x(3, 13, 25, 2.6, 3, "preto")
    item += [girado(5.5, 25, 1, 10.5, 27.5, 15, "laranja2", 22.5, (8, 26, 3))] + cil_y(8, 14.5, 14, 21, 2, "preto")
    item += [box(5.5, 11, 13, 6.8, 14, 16, "cromo"), box(9.2, 11, 13, 10.5, 14, 16, "cromo")]
    modelo("robot_arm_item", item)
    f = f"{A}/models/block/robot_arm_item.json"
    m = json.load(open(f))
    m["display"] = {"gui": {"rotation": [30, 45, 0], "translation": [0, -3, 0], "scale": [.45, .45, .45]},
                    "ground": {"translation": [0, 2, 0], "scale": [.2, .2, .2]},
                    "fixed": {"translation": [0, -3, 0], "scale": [.4, .4, .4]},
                    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2, 0], "scale": [.28, .28, .28]},
                    "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [.3, .3, .3]}}
    json.dump(m, open(f, "w", newline="\n"), indent=1)


if __name__ == "__main__":
    main()
