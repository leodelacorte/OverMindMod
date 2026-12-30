"""Bancada de Drones, drone voando e os icones da linha do motor. Uso: python drones_modelos.py"""
from PIL import Image, ImageDraw

from modelos import box, modelo
from logistica_modelos import base

ICONES = "../../src/main/resources/assets/modtek/textures/item/"
ESCURO, ACO, CLARO, COBRE, CIANO = (38, 42, 50, 255), (120, 132, 148, 255), (190, 200, 212, 255), (200, 112, 56, 255), (90, 230, 240, 255)


def icone(nome, desenho):
    im = Image.new("RGBA", (16, 16))
    desenho(ImageDraw.Draw(im))
    im.save(ICONES + nome + ".png")


def estator(d):
    d.ellipse([2, 2, 13, 13], ACO, ESCURO)
    d.ellipse([5, 5, 10, 10], ESCURO)
    for x, y in ((7, 3), (3, 7), (11, 7), (7, 11)):
        d.rectangle([x, y, x + 1, y + 1], COBRE)


def rotor(d):
    estator(d)
    d.rectangle([7, 0, 8, 15], CLARO)


def motor(d):
    d.rectangle([2, 4, 11, 12], ACO, ESCURO)
    for x in (4, 6, 8):
        d.line([x, 5, x, 11], ESCURO)
    d.rectangle([12, 7, 15, 9], CLARO)
    d.rectangle([3, 13, 10, 14], ESCURO)
    d.rectangle([4, 2, 8, 3], COBRE)


def drone(d):
    for x in (1, 10):
        d.line([x, 4, x + 4, 4], CLARO)
        d.line([x + 2, 5, x + 2, 7], ESCURO)
    d.rectangle([4, 7, 11, 11], ACO, ESCURO)
    d.rectangle([7, 9, 8, 10], CIANO)
    d.line([5, 12, 4, 14], ESCURO)
    d.line([10, 12, 11, 14], ESCURO)


def main():
    modelo("drone_bench", base() + [box(x, 7, z, x + 2, 13, z + 2, "ferro") for x in (-0.5, 14.5) for z in (0, 14)]
           + [box(x, 13, z, x + 3, 14, z + 3, "luz") for x in (-1, 14) for z in (-0.5, 13.5)])
    modelo("assembly_drone_fly", [box(6, 7, 6, 10, 9.5, 10, "aco"), box(7.3, 6, 7.3, 8.7, 7, 8.7, "luz")]
           + [box(x, 9.5, z, x + 3, 10, z + 3, "grafite") for x in (4, 9) for z in (4, 9)])
    for nome, f in (("assembly_drone", drone), ("motor_stator", estator), ("motor_rotor", rotor), ("drive_motor", motor)):
        icone(nome, f)


if __name__ == "__main__":
    main()
