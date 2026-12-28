"""
Area 2 da beleza (lista nova, item 10): ferramentas com volume de verdade na mao. O desenho 16x16 do item vira
blocos (uma caixa por trecho continuo de pixels em cada linha) com 2 px de espessura, faces da frente/tras com o
proprio desenho e bordas com a cor do pixel da ponta. Pose de ferramenta (item/handheld) na mao; no inventario fica
igual ao desenho.
Uso: python tools/modelos/itens_3d.py
"""
import json
import os
import zipfile

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
JAR = os.path.join(os.path.expanduser("~"), ".gradle", "caches", "forge_gradle", "minecraft_repo", "versions", "1.20.1", "client-extra.jar")
ITENS = ["blueprint_scanner", "engineering_wrench", "plasma_multitool", "tuning_fork", "prism_gauntlet"]
Z0, Z1 = 7, 9                                         # 2 px de espessura, centrado


def vanilla_display(n):
    with zipfile.ZipFile(JAR) as z:
        return json.loads(z.read(f"assets/minecraft/models/item/{n}.json")).get("display", {})


def modelo(nome):
    im = Image.open(os.path.join(A, "textures", "item", nome + ".png")).convert("RGBA")
    if im.size != (16, 16):
        im = im.resize((16, 16), Image.NEAREST)
    a = im.load()
    els = []
    for y in range(16):
        x = 0
        while x < 16:
            if a[x, y][3] < 128:
                x += 1
                continue
            x0 = x
            while x < 16 and a[x, y][3] >= 128:
                x += 1
            u0, u1, v0, v1 = x0, x, y, y + 1
            px = lambda u: [u, v0, u + 1, v1]
            els.append({"from": [x0, 15 - y, Z0], "to": [x, 16 - y, Z1], "faces": {
                "south": {"uv": [u0, v0, u1, v1], "texture": "#t"},
                "north": {"uv": [u1, v0, u0, v1], "texture": "#t"},
                "west": {"uv": px(x0), "texture": "#t"},
                "east": {"uv": px(x - 1), "texture": "#t"},
                "up": {"uv": [u0, v0, u1, v1], "texture": "#t"},
                "down": {"uv": [u0, v0, u1, v1], "texture": "#t"}}})
    disp = dict(vanilla_display("generated"))
    disp.update(vanilla_display("handheld"))
    disp["gui"] = {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}
    m = {"textures": {"t": f"modtek:item/{nome}", "particle": f"modtek:item/{nome}"}, "gui_light": "front",
         "display": disp, "elements": els}
    with open(os.path.join(A, "models", "item", nome + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(m, f, indent=1)
    print(f"  {nome}: {len(els)} blocos")


if __name__ == "__main__":
    for n in ITENS:
        if os.path.exists(os.path.join(A, "textures", "item", n + ".png")):
            modelo(n)
