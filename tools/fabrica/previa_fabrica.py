"""Previa das maquinas da fabrica (item completo, com as pecas moveis). Uso: python previa_fabrica.py saida.png"""
import json
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "era1"))
from era1 import ASSETS, render  # noqa: E402

FUNDO = (150, 170, 190)
NOMES = (("quarry", "Pedreira"), ("warehouse", "Armazém"), ("warehouse_shelf", "Estante"),
         ("animal_pen", "Curral"), ("mob_grinder", "Moedor"))


def main():
    folha = Image.new("RGB", (1000, 1500), FUNDO)
    d = ImageDraw.Draw(folha)
    fonte = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 28)
    for i, (nome, rotulo) in enumerate(NOMES):
        m = json.load(open(os.path.join(ASSETS, "models", "item", nome + ".json")))
        atlas = np.array(Image.open(os.path.join(ASSETS, "textures", "block", nome + ".png")).convert("RGBA")).astype(float)
        im = render([(m, 0.0)], atlas, (0.75, 0.8, -1.0), 17, bg=FUNDO)
        x, y = (i % 2) * 500, (i // 2) * 500
        folha.paste(im, (x + (500 - im.width) // 2, y + 40 + (460 - im.height) // 2))
        d.text((x + 16, y + 12), rotulo, font=fonte, fill=(15, 15, 15))
    folha.save(sys.argv[1])


if __name__ == "__main__":
    main()
