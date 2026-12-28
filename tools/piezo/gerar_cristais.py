"""
Cristais piezo (broto pequeno, medio, grande e aglomerado) em 3D: prismas de verdade no lugar do "cross" plano.
Cada estagio tem mais prismas e mais altos; os prismas laterais inclinam 22,5 graus para fora. Textura propria
piezo_crystal.png (32 px): faces com veio claro no meio e ponta mais clara. O item continua o sprite plano.
O blockstate (facing, igual a ametista) nao muda: o modelo aponta para cima.

Uso: python tools/piezo/gerar_cristais.py
"""
import json
import os

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
RAMPA = [(115, 72, 13), (190, 112, 20), (255, 159, 28), (255, 193, 107), (255, 226, 187)]

# (cx, cz, largura, altura, inclinacao: eixo e angulo)
ESTAGIOS = {
    "small_piezo_bud": [(8, 8, 3, 4, None), (6, 9.5, 2, 2.5, ("x", 22.5))],
    "medium_piezo_bud": [(8, 8, 3, 7, None), (5.5, 9, 2.5, 4, ("x", 22.5)), (10.5, 7, 2, 3.5, ("z", -22.5))],
    "large_piezo_bud": [(8, 8, 4, 10, None), (5, 9, 3, 6, ("x", 22.5)), (11, 7, 3, 5.5, ("z", -22.5)),
                        (8.5, 11.5, 2, 4, ("x", -22.5))],
    "piezo_cluster": [(8, 8, 4, 13, None), (4.5, 9, 3, 8, ("x", 22.5)), (11.5, 7, 3, 7.5, ("z", -22.5)),
                      (8.5, 12, 2.5, 6, ("x", -22.5)), (7, 4, 2.5, 5.5, ("z", 22.5))],
}


def textura():
    img = Image.new("RGBA", (32, 32))
    p = img.load()
    for y in range(32):
        for x in range(32):
            k = 2
            if x in (14, 15, 16):
                k = 4 if x == 15 else 3                  # veio claro no meio da face
            elif x < 3 or x > 28:
                k = 1                                    # quinas escuras
            if y < 6:
                k = min(4, k + 1)                        # ponta mais clara
            if y > 27:
                k = max(0, k - 1)                        # pe mais escuro
            p[x, y] = RAMPA[k] + (235,)
    img.save(os.path.join(A, "textures", "block", "piezo_crystal.png"))


def num(v):
    return int(v) if float(v).is_integer() else round(v, 4)


def prisma(cx, cz, w, h, inc):
    x0, x1, z0, z1 = cx - w / 2, cx + w / 2, cz - w / 2, cz + w / 2
    tip = min(w / 2, 2)
    corpo = {"from": [num(x0), 0, num(z0)], "to": [num(x1), num(h - tip), num(z1)], "shade": True, "faces": {}}
    for f in ("north", "south", "east", "west"):
        corpo["faces"][f] = {"uv": [0, 6, 16, 16], "texture": "#c"}
    corpo["faces"]["down"] = {"uv": [0, 14, 16, 16], "texture": "#c", "cullface": "down"}
    ponta = {"from": [num(x0 + w / 4), num(h - tip), num(z0 + w / 4)], "to": [num(x1 - w / 4), num(h), num(z1 - w / 4)],
             "faces": {f: {"uv": [4, 0, 12, 4], "texture": "#c"} for f in ("north", "south", "east", "west", "up")}}
    els = [corpo, ponta]
    if inc:
        for e in els:
            e["rotation"] = {"angle": inc[1], "axis": inc[0], "origin": [num(cx), 0, num(cz)]}
    return els


def main():
    textura()
    for nome, prismas in ESTAGIOS.items():
        els = []
        for pr in prismas:
            els += prisma(*pr)
        m = {"credit": "ModTek - tools/piezo/gerar_cristais.py", "parent": "minecraft:block/block",
             "render_type": "minecraft:translucent", "ambientocclusion": False,
             "textures": {"c": "modtek:block/piezo_crystal", "particle": "modtek:block/" + nome}, "elements": els}
        with open(os.path.join(A, "models", "block", nome + ".json"), "w", encoding="utf-8", newline="\n") as h:
            json.dump(m, h, indent=1)
        print(nome, len(els), "elementos")


if __name__ == "__main__":
    main()
