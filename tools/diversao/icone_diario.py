"""Icone do Diario do Engenheiro (32 px): caderno de couro grafite, cinta de latao, fita ambar e lapis."""
import json, os
from PIL import Image
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources", "assets", "modtek")
im = Image.new("RGBA", (32, 32)); p = im.load()
def rect(x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1): p[x, y] = c + (255,)
E = (27, 29, 33)
rect(5, 3, 26, 30, E)
rect(6, 4, 25, 29, (86, 58, 40))
rect(6, 4, 25, 5, (122, 86, 60)); rect(6, 28, 25, 29, (58, 38, 26))
rect(6, 4, 9, 29, (62, 42, 30)); rect(9, 4, 10, 29, (48, 32, 23))
rect(23, 6, 25, 27, (236, 224, 196))
for y in range(7, 27, 2): p[24, y] = (206, 192, 162, 255)
rect(12, 8, 21, 15, (200, 155, 84)); rect(12, 8, 21, 9, (232, 194, 124)); rect(12, 14, 21, 15, (138, 102, 48))
for x, y in ((17, 9), (16, 10), (15, 11), (16, 11), (17, 11), (16, 12), (15, 13)): p[x, y] = (43, 46, 51, 255)
rect(6, 19, 25, 22, (200, 155, 84)); rect(6, 19, 25, 20, (232, 194, 124)); rect(6, 21, 25, 22, (138, 102, 48))
rect(18, 22, 20, 31, (255, 159, 28)); p[18, 30] = (0, 0, 0, 0); rect(19, 22, 20, 30, (196, 112, 12))
for k in range(17):                                            # lapis
    x, y = 29 - k // 3, 6 + k
    c = (255, 176, 60) if k < 13 else (236, 210, 170) if k < 16 else (40, 40, 44)
    if k == 0: c = (214, 120, 120)
    p[x, y] = c + (255,)
    if x + 1 < 32: p[x + 1, y] = tuple(int(v * .7) for v in c) + (255,)
im.save(os.path.join(A, "textures/item/engineer_diary.png"))
json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/engineer_diary"}}, open(os.path.join(A, "models/item/engineer_diary.json"), "w"), indent=1)
im.resize((256, 256), Image.NEAREST).save(os.path.join(os.path.dirname(os.path.abspath(__file__)), "previa_diario.png"))
