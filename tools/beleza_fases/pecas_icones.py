"""Icones das pecas da linha de fabrica. Uso: python pecas_icones.py"""
from PIL import Image, ImageDraw

ICONES = "../../src/main/resources/assets/modtek/textures/item/"
ESCURO, ACO, CLARO, COBRE, CIANO, OURO = (38, 42, 50, 255), (120, 132, 148, 255), (190, 200, 212, 255), (200, 112, 56, 255), (90, 230, 240, 255), (232, 190, 72, 255)


def icone(nome, desenho):
    im = Image.new("RGBA", (16, 16))
    desenho(ImageDraw.Draw(im))
    im.save(ICONES + nome + ".png")


def placa(d):
    d.rectangle([1, 3, 14, 12], (44, 118, 82, 255), ESCURO)
    d.rectangle([6, 5, 9, 8], ESCURO)
    for x in (3, 12):
        d.line([x, 5, x, 10], OURO)
    d.line([3, 10, 12, 10], OURO)
    for x in (6, 8):
        d.point((x, 9), CLARO)
    d.point((11, 5), CIANO)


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


def servo(d):
    motor(d)
    d.rectangle([2, 1, 9, 4], (44, 118, 82, 255), ESCURO)
    d.point((4, 2), CIANO)
    d.ellipse([12, 5, 15, 11], OURO, ESCURO)


def sensor(d):
    placa(d)
    d.ellipse([4, 1, 11, 8], ACO, ESCURO)
    d.ellipse([6, 3, 9, 6], CIANO)
    d.point((6, 3), CLARO)


def neural(d):
    d.rectangle([3, 3, 12, 12], ESCURO, OURO)
    for i in (4, 7, 10):
        d.line([i, 0, i, 2], OURO)
        d.line([i, 13, i, 15], OURO)
        d.line([0, i, 2, i], OURO)
        d.line([13, i, 15, i], OURO)
    d.line([5, 5, 7, 8], CIANO)
    d.line([10, 5, 7, 8], CIANO)
    d.line([7, 8, 9, 10], CIANO)
    for p in ((5, 5), (10, 5), (7, 8), (9, 10)):
        d.point(p, CLARO)


def membro(d):
    d.line([3, 2, 8, 8], ACO, 3)
    d.line([8, 8, 6, 13], CLARO, 3)
    d.ellipse([6, 6, 10, 10], COBRE, ESCURO)
    d.ellipse([1, 0, 5, 4], COBRE, ESCURO)
    d.rectangle([4, 13, 9, 15], ACO, ESCURO)
    d.line([10, 5, 13, 2], CIANO)


def main():
    icone("servo_motor", servo)
    icone("sensor_module", sensor)
    icone("neural_processor", neural)
    icone("robotic_limb", membro)
    icone("control_board", placa)
    icone("motor_stator", estator)
    icone("motor_rotor", rotor)
    icone("drive_motor", motor)


if __name__ == "__main__":
    main()
