"""Desenho (so proposta, nada disso existe no jogo) das pecas de logistica. Uso: python tools/beleza_fases/desenho_logistica.py"""
import os

from PIL import Image, ImageDraw, ImageFont

from modelos import box
from previa import cena

AQUI = os.path.dirname(os.path.abspath(__file__))


def m(*els):
    usadas = {f["texture"][1:] for e in els for f in e["faces"].values()}
    return {"textures": {t: "modtek:block/bz_" + t for t in usadas}, "elements": list(els)}


def esteira(giro):
    """Anda ao longo de z; giro 90 = ao longo de x."""
    e = m(box(1, 0, 0, 15, 5, 16, "grafite"), box(0, 0, 0, 1.5, 7, 16, "ferro"), box(14.5, 0, 0, 16, 7, 16, "ferro"),
          *[box(2, 5, z, 14, 6, z + 2, "aco") for z in (1, 5, 9, 13)])
    return (e, giro)


ITEM = m(box(5, 6, 5, 11, 9, 11, "latao"))
OUTRO = m(box(5, 6, 5, 11, 9, 11, "cobre"))
DIVISOR = m(box(-0.3, 6, -0.3, 16.3, 8, 3, "ferro"), box(-0.3, 6, 13, 16.3, 8, 16.3, "ferro"),
            box(6, 6, 6, 10, 10, 10, "verde"), box(7, 10, 7, 9, 12, 9, "luz"))
FILTRO = m(box(-0.3, 0, 6, 2, 15, 10, "latao"), box(14, 0, 6, 16.3, 15, 10, "latao"), box(-0.3, 13, 6, 16.3, 16, 10, "latao"),
           box(5, 16, 7, 11, 20, 9, "grade"), box(6.5, 17, 6, 9.5, 19, 7, "cobre"))
ELEVADOR = m(box(0, 0, 0, 2, 48, 2, "ferro"), box(14, 0, 0, 16, 48, 2, "ferro"), box(0, 0, 14, 2, 48, 16, "ferro"),
             box(14, 0, 14, 16, 48, 16, "ferro"), box(1, 0, 1, 15, 3, 15, "grafite"), box(0, 46, 0, 16, 49, 16, "latao"),
             *[box(3, y, 3, 13, y + 1.5, 13, "aco") for y in (10, 22, 34)], box(5, 23.5, 5, 11, 27, 11, "latao"))
PONTE = m(box(1, 14, -16, 15, 17, 32, "grafite"), box(0, 14, -16, 1.5, 19, 32, "verde"), box(14.5, 14, -16, 16, 19, 32, "verde"),
          box(1, 0, -16, 15, 14, -12, "ferro"), box(1, 0, 28, 15, 14, 32, "ferro"))
ARCO = [box(-3, 0, 4, 0, 24, 12, "ferro"), box(16, 0, 4, 19, 24, 12, "ferro"), box(-3, 24, 3, 19, 29, 13, "latao"), box(5, 29, 5, 11, 33, 11, "verde")]
PRENSA = m(*ARCO, box(6.5, 15, 6.5, 9.5, 24, 9.5, "aco"), box(3, 11, 3, 13, 15, 13, "listra"))
SERRA = m(*ARCO, box(7, 16, 7, 9, 24, 9, "aco"), box(7.4, 8, 2, 8.6, 17, 14, "aco"), box(7.2, 11, 6, 8.8, 14, 10, "latao"))
BRACO = m(*ARCO, box(6, 18, 6, 10, 24, 10, "cobre"), box(7, 12, 7, 9, 18, 9, "aco"), box(5, 9, 7, 6.5, 13, 9, "latao"), box(9.5, 9, 7, 11, 13, 9, "latao"))


def em(x, z, *coisas, y=0):
    return [(c[0], (x, y, z), c[1]) if isinstance(c, tuple) else (c, (x, y, z), 0) for c in coisas]


def main():
    def linha(z0, z1, x=0):
        return [p for z in range(z0, z1 + 1) for p in em(x, z, esteira(0))]
    lado = [p for x in (-2, -1, 1, 2) for p in em(x, 0, esteira(90))]
    paineis = [
        ("1. Divisor: reparte entre as saidas", linha(-2, 1) + lado + em(0, 0, DIVISOR) + em(-1, 0, ITEM) + em(1, 0, ITEM) + em(0, -1, ITEM) + em(0, 1, ITEM), (.5, .6, .5), 75),
        ("2. Filtro: o item marcado vai para o lado", linha(-2, 1) + lado[2:] + em(0, 0, FILTRO) + em(1, 0, OUTRO) + em(0, -1, ITEM) + em(0, 1, ITEM), (.7, .7, .3), 85),
        ("3. Elevador: sobe de 2 a 8 blocos", linha(1, 2) + em(0, 0, ELEVADOR) + em(0, -1, esteira(0), y=2) + em(0, -1, ITEM, y=2) + em(0, 2, ITEM), (.5, 1.6, .5), 85),
        ("4. Ponte: uma linha passa por cima da outra", [p for x in (-2, -1, 0, 1, 2) for p in em(x, 0, esteira(90))] + linha(-2, -2) + linha(2, 2) + em(0, 0, PONTE) + em(0, 0, ITEM, y=.7) + em(1, 0, OUTRO), (.5, .7, .5), 70),
        ("5. Na esteira: prensa, serra e braco", linha(-3, 3) + em(0, 2, PRENSA) + em(0, 0, SERRA) + em(0, -2, BRACO) + em(0, 3, ITEM) + em(0, 2, ITEM) + em(0, -1, OUTRO) + em(0, -3, OUTRO), (.5, .9, .5), 75),
    ]
    fonte = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 28)
    folha = Image.new("RGBA", (800, 560 * len(paineis)), (30, 33, 41, 255))
    for i, (titulo, pecas, meio, escala) in enumerate(paineis):
        im = cena(pecas, 800, 560, escala, meio)
        ImageDraw.Draw(im).text((400, 30), titulo, font=fonte, fill=(232, 234, 240), anchor="ms")
        ImageDraw.Draw(im).line((0, 558, 800, 558), fill=(90, 96, 112), width=3)
        folha.paste(im, (0, 560 * i))
    folha.save(os.path.join(AQUI, "..", "..", "docs", "logistica.png"), optimize=True)


if __name__ == "__main__":
    main()
