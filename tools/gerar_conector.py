"""
Conector lateral das maquinas: flange que aparece SO no lado onde ha cabo ou tubo encostado (desenhado pelo
Fx.connectors). Modelo voltado para o norte (z = 0): placa de 8x8 px com aro de latao e boca escura.
Gera models/block/machine_connector.json e textures/block/machine_connector.png.

Uso: python tools/gerar_conector.py
"""
import json
import os

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
ACO = [(56, 62, 72), (76, 84, 96), (100, 109, 122), (132, 142, 156), (170, 178, 190)]
LATAO = [(116, 80, 36), (160, 116, 56), (200, 155, 84), (220, 186, 130), (240, 216, 170)]
ESCURO = (20, 23, 28)


def textura():
    img = Image.new("RGBA", (32, 32), ACO[2] + (255,))
    p = img.load()
    for y in range(32):
        for x in range(32):
            if x < 16 and y < 16:                         # placa: chanfro claro em cima/esquerda
                c = ACO[3] if x == 0 or y == 0 else ACO[1] if x == 15 or y == 15 else ACO[2]
                if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
                    c = LATAO[4]                          # parafusos
            elif x >= 16 and y < 16:                      # aro de latao
                c = LATAO[3] if y < 2 else LATAO[1] if y > 13 else LATAO[2]
            elif x < 16:                                  # boca escura
                c = ESCURO
            else:                                         # lateral da placa
                c = ACO[1]
            p[x, y] = c + (255,)
    img.save(os.path.join(A, "textures", "block", "machine_connector.png"))


def box(frm, to, faces):
    return {"from": frm, "to": to, "faces": faces}


def main():
    textura()
    t = "#t"
    placa = box([4, 4, -.5], [12, 12, 0], {
        "north": {"uv": [0, 0, 8, 8], "texture": t}, "south": {"uv": [0, 0, 8, 8], "texture": t},
        "east": {"uv": [8, 8, 16, 9], "texture": t}, "west": {"uv": [8, 8, 16, 9], "texture": t},
        "up": {"uv": [8, 8, 16, 9], "texture": t}, "down": {"uv": [8, 8, 16, 9], "texture": t}})
    aro = box([5.5, 5.5, -1], [10.5, 10.5, -.5], {
        f: {"uv": [8, 0, 16, 8] if f in ("north", "south") else [8, 0, 16, 1], "texture": t}
        for f in ("north", "south", "east", "west", "up", "down")})
    boca = box([6.5, 6.5, -1.02], [9.5, 9.5, -1], {"north": {"uv": [0, 8, 8, 16], "texture": t}})
    m = {"credit": "ModTek - tools/gerar_conector.py", "parent": "minecraft:block/block",
         "textures": {"t": "modtek:block/machine_connector", "particle": "modtek:block/machine_connector"},
         "elements": [placa, aro, boca]}
    with open(os.path.join(A, "models", "block", "machine_connector.json"), "w", encoding="utf-8", newline="\n") as h:
        json.dump(m, h, indent=1)


if __name__ == "__main__":
    main()
