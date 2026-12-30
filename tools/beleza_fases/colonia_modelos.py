"""Formiga, formigueiro, bancada e os icones da colonia. Uso: python colonia_modelos.py"""
from PIL import Image, ImageDraw

from modelos import box, modelo

ICONES = "../../src/main/resources/assets/modtek/textures/item/"
ESCURO, ACO, CLARO, COBRE, CIANO, OURO = (38, 42, 50, 255), (120, 132, 148, 255), (190, 200, 212, 255), (200, 112, 56, 255), (90, 230, 240, 255), (232, 190, 72, 255)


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


def placa(d):
    d.rectangle([1, 3, 14, 12], (44, 118, 82, 255), ESCURO)
    d.rectangle([6, 5, 9, 8], ESCURO)
    for x in (3, 12):
        d.line([x, 5, x, 10], OURO)
    d.line([3, 10, 12, 10], OURO)
    for x in (6, 8):
        d.point((x, 9), CLARO)
    d.point((11, 5), CIANO)


def formiga(cor):
    def f(d):
        for x, a, b in ((4, 2, 1), (8, 8, 2), (11, 14, 13)):
            d.line([x, 9, a, 14], ESCURO)
            d.line([x, 9, b, 12], ESCURO)
        d.ellipse([9, 4, 15, 10], ACO, ESCURO)
        d.ellipse([5, 6, 10, 10], cor, ESCURO)
        d.ellipse([1, 4, 6, 9], ACO, ESCURO)
        d.point((2, 6), CIANO)
        d.line([3, 4, 1, 1], ESCURO)
        d.line([5, 4, 5, 1], ESCURO)
    return f


def corpo(cor):
    return ([box(5, 4, 1, 11, 9, 5, "aco"), box(5.5, 6, 0.6, 7, 7.5, 1.2, "luz"), box(9, 6, 0.6, 10.5, 7.5, 1.2, "luz"),
             box(5.5, 9, 1.5, 6.3, 13, 2.3, "grafite"), box(9.7, 9, 1.5, 10.5, 13, 2.3, "grafite"),
             box(6, 4.5, 5, 10, 8, 9, cor), box(4, 4, 9, 12, 10, 16, "aco"), box(6, 10, 10, 10, 10.6, 15, cor)])


def main():
    modelo("ant_carrier_body", corpo("cobre"))
    modelo("ant_assembler_body", corpo("latao") + [box(3.5, 3, -1, 5, 5, 3, "grafite"), box(11, 3, -1, 12.5, 5, 3, "grafite")])
    modelo("ant_leg", [box(1.5, 4.5, 7.5, 7, 5.5, 8.5, "grafite"), box(1.5, 0, 7.5, 2.5, 4.5, 8.5, "grafite")])
    modelo("ant_nest", [box(0, 0, 0, 16, 4, 16, "grafite"), box(1.5, 4, 1.5, 14.5, 8, 14.5, "ferro"), box(3.5, 8, 3.5, 12.5, 12, 12.5, "cobre"),
                        box(5.5, 12, 5.5, 10.5, 15, 10.5, "latao"), box(6.5, 15, 6.5, 9.5, 16, 9.5, "luz"),
                        box(5.5, 4, 1, 10.5, 7, 1.5, "grade"), box(5.5, 4, 14.5, 10.5, 7, 15, "grade")])
    modelo("ant_bench", [box(x, 0, z, x + 2, 9, z + 2, "grafite") for x in (1, 13) for z in (1, 13)]
           + [box(0, 9, 0, 16, 11, 16, "ferro"), box(1, 11, 1, 15, 12, 15, "aco"),
              box(12.5, 12, 1.5, 14, 14, 3, "latao"), box(1.5, 12, 13, 3, 13.5, 14.5, "luz"), box(3, 4, 3, 13, 5, 13, "grade")])
    icone("control_board", placa)
    icone("motor_stator", estator)
    icone("motor_rotor", rotor)
    icone("drive_motor", motor)
    icone("ant_carrier", formiga(COBRE))
    icone("ant_assembler", formiga(OURO))


if __name__ == "__main__":
    main()
