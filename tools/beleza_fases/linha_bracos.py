"""Desenho da ideia: linha de montagem com bracos roboticos (so conceito, ainda nao esta no jogo). Uso: python linha_bracos.py"""
import math
import os

from PIL import ImageDraw, ImageFont

from modelos import box
from previa import cena

TEX = {t: "modtek:block/bz_" + t for t in ("aco", "ferro", "latao", "cobre", "grafite", "grade", "listra", "luz", "quente", "verde")}


def m(*els):
    return {"textures": TEX, "elements": list(els)}


def segmento(p0, p1, w, t, x=8):
    """Peca de braco entre dois pontos (y, z)."""
    dy, dz = p1[0] - p0[0], p1[1] - p0[1]
    return box(x - w / 2, p0[0], p0[1] - w / 2, x + w / 2, p0[0] + math.hypot(dy, dz), p0[1] + w / 2, t,
               rot=("x", math.degrees(math.atan2(dz, dy)), (x, p0[0], p0[1])))


def junta(p, w=7, t="grafite"):
    return [box(8 - w / 2, p[0] - 2.5, p[1] - 2.5, 8 + w / 2, p[0] + 2.5, p[1] + 2.5, t),
            box(8 - w / 2 - .6, p[0] - 1, p[1] - 1, 8 + w / 2 + .6, p[0] + 1, p[1] + 1, "aco")]


def braco(mao, punho=(22, 24), cotovelo=(31, 7)):
    ombro = (11, 7)
    els = [box(1, 0, 1, 15, 3, 15, "grafite"), box(2, 3, 2, 14, 4, 14, "listra"), box(3.5, 4, 3.5, 12.5, 9, 12.5, "ferro"),
           segmento(ombro, cotovelo, 5, "latao"), segmento(cotovelo, punho, 4, "latao")]
    els += junta(ombro, 9) + junta(cotovelo, 8) + junta(punho, 6)
    y, z = punho
    if mao == "garra":
        els += [box(6.5, y - 5, z - 1.5, 9.5, y - 2, z + 1.5, "ferro"), box(4, y - 6, z - 2, 12, y - 5, z + 2, "grafite"),
                box(4, y - 11, z - 1, 5.5, y - 6, z + 1, "aco"), box(10.5, y - 11, z - 1, 12, y - 6, z + 1, "aco")]
    elif mao == "solda":
        els += [box(6, y - 6, z - 2, 10, y - 2, z + 2, "cobre"), box(7, y - 10, z - 1, 9, y - 6, z + 1, "grafite"),
                box(7.4, y - 12, z - .6, 8.6, y - 10, z + .6, "quente")]
        els += [box(8 + dx, y - 13 + dy, z + dz, 9 + dx, y - 12 + dy, z + 1 + dz, "quente") for dx, dy, dz in ((-4, 1, 0), (3, 2, -2), (-2, 3, 3), (4, -1, 2))]
    elif mao == "prensa":
        els += [box(6, y - 6, z - 2, 10, y - 2, z + 2, "ferro"), box(3, y - 9, z - 5, 13, y - 6, z + 5, "grafite"), box(4, y - 10, z - 4, 12, y - 9, z + 4, "aco")]
    else:  # chave de aperto
        els += [box(5.5, y - 7, z - 2.5, 10.5, y - 2, z + 2.5, "verde"), box(7, y - 10, z - 1, 9, y - 7, z + 1, "aco"), box(6, y - 11, z - 2, 10, y - 10, z + 2, "latao")]
    return m(*els)


ESTEIRA = m(box(0, 3, 1, 16, 6, 15, "grade"), box(0, 5, 0, 16, 7.5, 1.5, "ferro"), box(0, 5, 14.5, 16, 7.5, 16, "ferro"),
            box(1, 0, 1, 3, 5, 3, "grafite"), box(1, 0, 13, 3, 5, 15, "grafite"), box(13, 0, 1, 15, 5, 3, "grafite"), box(13, 0, 13, 15, 5, 15, "grafite"))
PLACA = [box(3, 6, 3, 13, 7.5, 13, "aco")]
BOBINAS = [box(x, 7.5, z, x + 3, 10.5, z + 3, "cobre") for x in (4, 9) for z in (4, 9)]
EIXO = [box(7, 7.5, 7, 9, 15, 9, "ferro")]
MOTOR = [box(3, 6, 4, 13, 14, 12, "ferro"), box(4.5, 6, 3, 11.5, 13, 13, "cobre"), box(13, 9, 7, 16, 11, 9, "aco"), box(6, 14, 6, 10, 15, 10, "luz")]
BAU = m(box(1, 0, 1, 15, 10, 15, "cobre"), box(1, 10, 1, 15, 14, 15, "latao"), box(7, 8, 15, 9, 12, 16, "aco"))
PC = m(box(3, 0, 3, 13, 9, 13, "grafite"), box(1, 9, 6, 15, 22, 9, "ferro"), box(2.5, 10.5, 9, 13.5, 20.5, 9.6, "luz"), box(3, 9, 10, 13, 10, 15, "aco"))


def main():
    p = [(ESTEIRA, (x, 0, 0), 0) for x in range(0, 8)]
    for x, mao in ((1, "garra"), (3, "solda"), (5, "prensa"), (6.6, "chave")):
        p.append((braco(mao), (x, 0, -1), 0))
    for x, peca in ((0, PLACA), (1, PLACA), (2, PLACA), (3, PLACA + BOBINAS), (4, PLACA + BOBINAS), (5, PLACA + BOBINAS + EIXO), (6.6, MOTOR)):
        p.append((m(*peca), (x, 1 / 16, 0), 0))
    p += [(BAU, (8, 0, 0), 0), (PC, (-1.3, 0, .3), 0)]
    im = cena(p, 1700, 1060, 118, (3.9, 1.0, -.2))
    d = ImageDraw.Draw(im)
    f = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
    grande, fonte = (ImageFont.truetype(f, 34), ImageFont.truetype(f, 27)) if os.path.exists(f) else (ImageFont.load_default(),) * 2
    d.text((40, 30), "Linha de montagem: motor (desenho da ideia, ainda não é o jogo)", font=grande, fill=(240, 242, 248))
    for i, t in enumerate(("PC: você escreve \"faz 10 motores\"", "1. Garra: põe a chapa na esteira", "2. Solda: prende as bobinas", "3. Prensa: encaixa o eixo", "4. Chave: fecha o motor", "Baú: motor pronto")):
        d.text((40, 850 + i * 33), t, font=fonte, fill=(190, 225, 255))
    im.save("../../docs/linha_bracos.png")


if __name__ == "__main__":
    main()
