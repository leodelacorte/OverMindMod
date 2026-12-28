"""
Forma propria de cada multibloco formado (pedido do usuario em 2026-12-26): a silhueta conta o que a maquina faz.
  arco()     Reator de Arco: esfera de vidro presa por garras, com um anel de ouro girando em volta.
  caldeira() Camara Supercritica: caldeira de tijolo com vidro bojudo, turbina aberta em cima e chamine.
  tanques()  Usina Eletroquimica: tres tanques redondos em fila, cada um com cupula, ligados por canos de cobre.
  torre()    Torre de Cristalizacao: prisma alto de vidro coroado por um cristal, com cristais menores em orbita.
As portas ficam no mesmo lado do bloco real. O grupo "fan" gira no ShellRender em volta do eixo Y.
Uso: python tools/era2/usinas.py [arco caldeira tanques torre]
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import era2  # noqa: E402
from era2 import Shell, rot_x, rot_y  # noqa: E402

PASTA = lambda p: os.path.join(HERE, "..", p)


def base8(sh, aletas=True):
    """Base de 8 lados: as 4 faces retas recebem as portas, as diagonais levam aletas."""
    sh.prisma(26, 0, 3, "F", "rivets")
    sh.prisma(25, 3, 13, "W", "panel", tampa=False)
    sh.prisma(26, 13, 16, "F", "rivets")
    if aletas:
        for g in (45, 135, 225, 315):
            R = rot_y(g)
            sh.box((-6, 4, -25), (6, 12, -22), "S", default="fins", xform=R)
            sh.box((-7, 7, -25.5), (7, 9, -22), "C", xform=R)


def aro(sh, r, y, alt, mat, n=12, esp=1.5, **kw):
    sh.prisma(r, y, y + alt, mat, "rivets", n=n, furo=r - esp, fundo=True, **kw)


def arco():
    era2.usina("ar_")
    sh = Shell()
    base8(sh)
    era2.port_console(sh, "front", 24)
    era2.port_fluid(sh, "left", 24, ring="Y")
    era2.port_energy(sh, "right", 24)
    era2.port_fluid(sh, "back", 24, ring="I")
    cy, r, n = 40, 23.5, 12
    for y0, y1, r0, r1 in ((16, 18.5, 17, 16), (18.5, 21, 14, 13)):              # colarinho de baixo
        sh.prisma(r0, y0, y1, "B" if y0 < 18 else "F", "rivets", R1=r1, furo=10)
    for k in range(-3, 3):                                                       # esfera em 6 fiadas de vidro
        a, b = math.radians(k * 20), math.radians((k + 1) * 20)
        sh.prisma(r * math.cos(a), cy + r * math.sin(a), cy + r * math.sin(b), "glass", n=n, R1=r * math.cos(b), tampa=False)
    for g in (45, 135, 225, 315):                                                # garras que seguram a esfera
        R = rot_y(g)
        for sg in (-1, 1):
            pt = [R((0, cy + sg * 25.8 * math.sin(math.radians(e)), -25.8 * math.cos(math.radians(e)))) for e in (66, 52, 38, 26)]
            for a, b in zip(pt, pt[1:]):
                sh.cylinder(a, b, 1.9, "F")
            x, y, z = pt[-1]
            sh.box((x - 2, y - 2, z - 2), (x + 2, y + 2, z + 2), "B", default="rivets")
            sh.box((x - 1.2, y - sg * 2 - (sg > 0) * 1.5, z - 1.2), (x + 1.2, y - sg * 2 + (sg < 0) * 1.5, z + 1.2), "Y", default="glow", glow=True)
    sh.group = "fan"                                                             # anel inclinado que gira
    T, m = rot_x(17, (0, cy, 0)), 16
    for k in range(m):
        Rk = rot_y(k * 360 / m)
        w = 28 * math.tan(math.pi / m)
        sh.box((-w, cy - 1.5, -28), (w, cy + 1.5, -26), "B", default="rivets", xform=lambda p, Rk=Rk: T(Rk(p)))
        if k % 4 == 0:
            sh.box((-2.5, cy - 2.5, -29), (2.5, cy + 2.5, -25.5), "F", default="plain", xform=lambda p, Rk=Rk: T(Rk(p)))
            sh.box((-1.5, cy - 1.5, -29.5), (1.5, cy + 1.5, -29), "Y", default="glow", glow=True, xform=lambda p, Rk=Rk: T(Rk(p)))
    sh.group = None
    sh.prisma(13, 59, 61.5, "F", "rivets", R1=14, furo=10, fundo=True)           # topo: prato, tambor e bobina
    sh.prisma(16, 61.5, 64, "B", "rivets", R1=20, fundo=True)
    sh.prisma(22, 64, 67, "F", "rivets", fundo=True)
    sh.prisma(19, 67, 72, "W", "panel")
    sh.prisma(16, 72, 74, "F", "rivets", R1=12)
    for k in range(3):
        sh.prisma(9 - k, 74 + k * 3, 76 + k * 3, "C", "pipe")
        sh.prisma(7 - k, 76 + k * 3, 77 + k * 3, "F")
    sh.prisma(4, 83, 86, "B")
    sh.prisma(3, 86, 91, "Y", "glow", R1=1, glow=True)
    sh.export("arc_reactor_shell", PASTA("reator_arco"), "Reator de Arco: esfera")


def caldeira():
    era2.usina("sc_")
    sh = Shell()
    H = 24
    era2.kit_base(sh, H, H)
    era2.port_console(sh, "front", H)
    era2.port_fluid(sh, "left", H, ring="Y")
    era2.port_energy(sh, "right", H)
    fiadas = ((16, 19), (24, 22), (40, 23), (56, 22), (64, 19))                  # vidro bojudo
    for (y0, r0), (y1, r1) in zip(fiadas, fiadas[1:]):
        sh.prisma(r0, y0, y1, "glass", n=12, R1=r1, tampa=False)
    for y, r in ((16, 20.5), (24.5, 23), (38.5, 24), (53.5, 23), (61.5, 20.5)):
        aro(sh, r, y, 2.5, "C")
    for x in (21, -21):                                                          # canos de pressao com valvula
        for z in (21, -21):
            sh.cylinder((x, 16, z), (x, 65, z), 2, "C")
            sh.box((x - 3, 16, z - 3), (x + 3, 20, z + 3), "F", default="rivets")
            sh.box((x - 2.5, 39, z - 2.5), (x + 2.5, 43, z + 2.5), "B", default="rivets")
    sh.lathe(0, 0, [(9, 60), (9, 64), (0, 64)], "S")                             # cubo do rotor
    sh.lathe(0, 0, [(5.5, 55), (5.5, 60), (0, 60)], "C")
    sh.lathe(0, 0, [(3, 47), (3, 55), (0, 55)], "B")
    sh.box((-25, 64, -25), (25, 67, 25), "F", default="rivets", styles={"up": "plain"})
    sh.box((-22, 67, -22), (22, 72, 22), "W", default="panel", styles={"up": "plain"})
    aro(sh, 17.5, 72, 7, "F", n=12, esp=1.5)                                     # turbina aberta
    aro(sh, 18.2, 77, 1.5, "B", n=12, esp=1.5)
    sh.prisma(16, 72, 72.6, "S", n=12)
    sh.group = "fan"
    for k in range(8):
        Rk = rot_y(k * 45)
        inc = rot_x(28, (0, 75.5, -8))
        sh.box((-2.6, 75, -15), (2.6, 75.8, -3), "S", xform=lambda p, Rk=Rk: Rk((p[0], p[1] + p[0] * .45, p[2])))
    sh.prisma(4.5, 73, 78, "C", "rivets", R1=3.5)
    sh.prisma(3, 78, 80.5, "B", R1=1)
    sh.group = None
    x, z = 17.5, 17.5                                                            # chamine de tijolo atras
    sh.box((x - 4, 72, z - 4), (x + 4, 92, z + 4), "W")
    sh.box((x - 5, 92, z - 5), (x + 5, 95, z + 5), "C", default="rivets")
    sh.box((x - 2.5, 95, z - 2.5), (x + 2.5, 95.5, z + 2.5), "F", styles={"up": "under"})
    era2.back_pipes(sh, (12, -12), 26.5, 2, 69, 21)
    sh.export("supercritical_shell", PASTA("supercritico"), "Camara Supercritica: caldeira com turbina")


TANQUES, RAIO = (26, 0, -26), 13.5


def tanques():
    era2.usina("ec_")
    sh = Shell()
    HX, HZ = 40, 24
    era2.kit_base(sh, HX, HZ)
    era2.port_console(sh, "front", HZ)
    era2.port_fluid(sh, "front", HZ, u=16, ring="Y")
    era2.port_fluid(sh, "front", HZ, u=-16, ring="I")
    era2.port_energy(sh, "back", HZ)
    for i, x in enumerate(TANQUES):
        sh.prisma(RAIO + 1.3, 16, 20, "F", "rivets", n=12, cx=x)
        sh.prisma(RAIO, 20, 45, "glass", n=12, cx=x, tampa=False)
        aro(sh, RAIO + .7, 31, 2, "C", cx=x)
        sh.prisma(RAIO + 1.3, 44, 48, "F", "rivets", n=12, cx=x, fundo=True)
        sh.prisma(RAIO, 48, 52, "W", "plain", n=12, cx=x, tampa=False)           # cupula em degraus
        sh.prisma(RAIO, 52, 55, "W", "plain", n=12, cx=x, R1=9)
        sh.prisma(8, 55, 57, "C", "rivets", cx=x, R1=6)
        if i == 1:                                                               # o do meio recebe as placas
            sh.prisma(3.5, 57, 63, "S", cx=x, R1=8, furo=6.5)
            aro(sh, 8.4, 62, 1.5, "B", n=8, cx=x)
        else:
            sh.prisma(3, 57, 66, "S", cx=x)
            sh.prisma(3.4, 60, 61.5, "Y", "glow", cx=x, glow=True)
            sh.prisma(4.2, 66, 68, "F", "rivets", cx=x, furo=2.5, fundo=True)
    for x in (13, -13):                                                          # cano que leva de um tanque ao outro
        for z in (13, -13):
            sh.cylinder((x, 16, z), (x, 50, z), 1.7, "C")
            sh.cylinder((x, 50, z), (x + 7, 50, z * .45), 1.7, "C")
            sh.box((x - 2.5, 30, z - 2.5), (x + 2.5, 34, z + 2.5), "B", default="rivets")
    for z in (18, -18):                                                          # barramentos de cobre no alto
        for x in (36, -36):
            sh.box((x - 2, 16, z - 2), (x + 2, 52, z + 2), "F", default="rivets")
        sh.cylinder((-36, 50.5, z), (36, 50.5, z), 1.4, "C")
        for x in TANQUES:
            sh.box((x - 1.5, 49, min(z, z * .7)), (x + 1.5, 52, max(z, z * .7)), "B")
    sh.export("electrochem_shell", PASTA("eletroquimica"), "Usina Eletroquimica: tres tanques")


def torre():
    era2.usina("cr_")
    sh = Shell()
    base8(sh)
    era2.port_console(sh, "front", 24)
    era2.port_fluid(sh, "left", 24, ring="I")
    era2.port_item(sh, "right", 24)
    era2.port_energy(sh, "back", 24)
    sh.prisma(24, 16, 20, "W", "plain", furo=20)
    sh.prisma(22.5, 20, 76, "glass", tampa=False)
    for y in (37, 57):
        aro(sh, 23.4, y, 2, "F", n=8)
    for k in range(8):                                                           # nervuras nas 8 quinas
        a = math.pi / 8 + k * math.pi / 4
        x, z = 23 * math.cos(a), 23 * math.sin(a)
        sh.box((x - 1.2, 20, z - 1.2), (x + 1.2, 76, z + 1.2), "W", default="plain")
        if k % 2:
            sh.box((x - 2, 46, z - 2), (x + 2, 50, z + 2), "B", default="rivets")
    sh.prisma(25, 75, 79, "F", "rivets", fundo=True)
    sh.prisma(23, 79, 84, "W", "plain", R1=17)
    sh.prisma(14, 84, 94, "W", "panel", tampa=False)                             # tambor que esconde o Nucleo Termico
    sh.prisma(15, 94, 97, "F", "rivets")
    sh.prisma(12, 97, 99, "C", "rivets", R1=10)
    sh.prisma(5.5, 99, 109, "Y", "glow", n=6, R1=6)                              # cristal do topo (sempre claro)
    sh.prisma(6, 109, 120, "Y", "glow", n=6, R1=.2, tampa=False)
    for k, (d, h) in enumerate(((9, 7), (9.5, 5), (9, 8), (9.5, 6))):
        a = math.radians(45 + 90 * k)
        x, z = d * math.cos(a), d * math.sin(a)
        sh.prisma(2.2, 98, 98 + h, "I", "glow", n=6, cx=x, cz=z, glow=True, tampa=False)
        sh.prisma(2.2, 98 + h, 102 + h, "I", "glow", n=6, R1=.1, cx=x, cz=z, glow=True, tampa=False)
    sh.group = "fan"                                                             # cristais em orbita
    for k in range(4):
        a = math.radians(90 * k)
        x, z, y = 15 * math.cos(a), 15 * math.sin(a), 106 + (k % 2) * 4
        sh.prisma(.2, y - 4, y, "I", "glow", n=6, R1=2, cx=x, cz=z, glow=True, tampa=False)
        sh.prisma(2, y, y + 5, "I", "glow", n=6, R1=.1, cx=x, cz=z, glow=True, tampa=False)
    sh.group = None
    sh.export("crystallizer_shell", PASTA("cristalizacao"), "Torre de Cristalizacao: prisma e cristal")


if __name__ == "__main__":
    for nome in sys.argv[1:] or ("arco", "caldeira", "tanques", "torre"):
        globals()[nome]()
