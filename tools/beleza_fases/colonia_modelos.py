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


def corpo(extra):
    """Cabeca com mandibulas, cintura fina e abdomen arredondado em degraus. A cor vem do material (tingida no jogo)."""
    return ([box(5, 4, 1, 11, 9, 5, "aco"), box(5.5, 9, 1.5, 10.5, 10, 4.5, "aco"),
             box(5, 3, -1, 6.3, 4.5, 1.5, "grafite"), box(9.7, 3, -1, 11, 4.5, 1.5, "grafite"),
             box(7, 5, 5, 9, 7, 6, "grafite"),
             box(5.5, 4, 6, 10.5, 8.5, 9, "ferro"),
             box(7.2, 5, 9, 8.8, 6.5, 10, "grafite"),
             box(5, 4.5, 10, 11, 10, 16, "aco"), box(4, 5.5, 10.8, 12, 9, 15.2, "aco"), box(5.8, 10, 11, 10.2, 11, 15, "aco"),
             box(6, 5, 16, 10, 8.5, 17, "ferro")] + extra)


def main():
    modelo("ant_carrier_body", corpo([box(4.5, 10, 10.5, 5.5, 12, 15.5, "grafite"), box(10.5, 10, 10.5, 11.5, 12, 15.5, "grafite")]))
    modelo("ant_assembler_body", corpo([box(3.5, 3, -2.5, 5, 4.5, 4, "latao"), box(11, 3, -2.5, 12.5, 4.5, 4, "latao"),
                                        box(6.5, 8.5, 6.5, 9.5, 10.5, 8.5, "latao")]))
    modelo("ant_soldier_body", corpo([box(2.5, 3, -4, 4.5, 5, 4, "cobre"), box(11.5, 3, -4, 13.5, 5, 4, "cobre"),           # presas
                                      box(4.5, 3, -4, 6, 4.5, -2.5, "cobre"), box(10, 3, -4, 11.5, 4.5, -2.5, "cobre"),
                                      box(4.5, 9, 0.8, 11.5, 11, 5.2, "grafite"), box(7.2, 11, 1, 8.8, 14, 2.5, "cobre"),        # elmo e chifre
                                      box(7.2, 11, 11, 8.8, 13, 12.5, "cobre"), box(7.2, 11, 13.5, 8.8, 12.5, 15, "cobre")]))    # espinhos
    modelo("ant_eyes", [box(4.8, 6.5, 0.6, 6.8, 8.3, 2, "luz"), box(9.2, 6.5, 0.6, 11.2, 8.3, 2, "luz"),
                        box(6.5, 6, 16.9, 9.5, 7.5, 17.3, "luz")])
    modelo("ant_antenna", [box(7.6, 9, 7.6, 8.4, 13, 8.4, "grafite"), box(7.6, 12.4, 5.5, 8.4, 13.2, 8.4, "grafite"),
                           box(7.4, 12.2, 4.8, 8.6, 13.4, 5.8, "ferro")])
    modelo("ant_leg_up", [box(3.5, 4.5, 7.5, 8, 5.5, 8.5, "grafite"), box(3, 4.5, 7.3, 4.2, 8, 8.7, "grafite")])
    modelo("ant_leg_low", [box(1, 7, 7.5, 4, 8, 8.5, "grafite"), box(0.5, 0, 7.5, 1.5, 7.5, 8.5, "grafite"),
                           box(0, 0, 7.2, 2, 1, 8.8, "ferro")])
    modelo("ant_forge", [box(0, 0, 0, 16, 5, 16, "grafite"), box(2, 5, 2, 14, 9, 14, "ferro"),
                         box(1, 9, 1, 5, 14, 15, "grafite"), box(11, 9, 1, 15, 14, 15, "grafite"), box(5, 9, 11, 11, 14, 15, "grafite"),
                         box(5, 9, 3, 11, 10, 11, "luz"), box(1, 14, 1, 15, 15, 15, "latao"), box(6, 15, 6, 10, 16, 10, "cobre")])
    modelo("ant_nest", [box(0, 0, 0, 16, 4, 16, "grafite"), box(1, 4, 1, 15, 8, 15, "ferro"), box(0.5, 8, 0.5, 15.5, 9, 15.5, "cobre")]
           + [box(x, 9, z, x + 2, 12, z + 2, "latao") for x in (0, 14) for z in (0, 14)]
           + [box(x, 12, z, x + 1, 13, z + 1, "luz") for x in (0.5, 14.5) for z in (0.5, 14.5)]
           + [box(5.5, 4, 0.5, 10.5, 7.5, 1, "grade"), box(5.5, 4, 15, 10.5, 7.5, 15.5, "grade")])
    modelo("ant_queen", [box(5, 3, 1, 11, 9, 5, "aco"), box(5.5, 5.5, 0.6, 7, 7.5, 1.2, "luz"), box(9, 5.5, 0.6, 10.5, 7.5, 1.2, "luz"),
                         box(5.5, 9, 1.5, 6.5, 12, 3, "latao"), box(7.5, 9, 1.5, 8.5, 13, 3, "latao"), box(9.5, 9, 1.5, 10.5, 12, 3, "latao"),
                         box(5.5, 9, 3, 10.5, 9.8, 4.5, "latao"), box(6, 2.5, 5, 10, 7, 8, "ferro"),
                         box(4, 1, 8, 12, 9, 16, "cobre"), box(2.5, 2, 9, 13.5, 8, 15, "cobre"), box(5, 9, 9, 11, 10, 15, "latao"),
                         box(5, 2.5, 16, 11, 7, 18, "latao")]
           + [box(x, 0, z, x + 1, 4, z + 1, "grafite") for x in (2.5, 12.5) for z in (3, 7, 13)]
           + [box(x, 3.5, z, x + 2.5, 4.5, z + 1, "grafite") for x in (3, 10.5) for z in (3, 7, 13)])
    modelo("ant_egg", [box(6.5, 0, 6.5, 9.5, 1, 9.5, "latao"), box(6, 1, 6, 10, 4, 10, "luz"), box(6.7, 4, 6.7, 9.3, 5, 9.3, "luz")])
    modelo("ant_bench", [box(x, 0, z, x + 2, 9, z + 2, "grafite") for x in (1, 13) for z in (1, 13)]
           + [box(0, 9, 0, 16, 11, 16, "ferro"), box(1, 11, 1, 15, 12, 15, "aco"),
              box(12.5, 12, 1.5, 14, 14, 3, "latao"), box(1.5, 12, 13, 3, 13.5, 14.5, "luz"), box(3, 4, 3, 13, 5, 13, "grade")])
    icone("control_board", placa)
    icone("motor_stator", estator)
    icone("motor_rotor", rotor)
    icone("drive_motor", motor)
    icone("ant_carrier", formiga(COBRE))
    icone("ant_assembler", formiga(OURO))
    icone("ant_soldier", formiga((214, 74, 62)))


if __name__ == "__main__":
    main()
