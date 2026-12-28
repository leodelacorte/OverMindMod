"""
Acelerador de Particulas em Anel FORMADO (7x3x7) - ERA 3, tema "industrial" do tools/era2/era2.py
(o visual futurista original: grafite, aco, cobre nos magnetos, luz ciano).
Anel: base de grafite (y 0..16), tunel de vidro duplo (y 16..32) por onde passa o feixe (y 24, raio 48, desenhado
pelo AcceleratorRenderer), tampa de grafite (y 32..44). Supermagnetos octogonais de cobre nos cantos, camara de
colisao atras. Portas reais: console na frente, energia entra (+X) e sai (-X) na frente, refrigerante na
lateral esquerda (+X), itens na lateral direita (-X).
Uso: python tools/acelerador/gerar_anel_formado.py
"""
import math
import os
import sys

os.environ["MODTEK_ERA2_TEMA"] = "industrial"    # Era 3: visual futurista original (grafite, aco, cobre, ciano)
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era2"))
import era2  # noqa: E402

O, I = 56, 40          # raio externo e interno do anel (px)
L = 40                 # meio comprimento do trecho reto (entre os magnetos)


def tunnel(sh, face, skip_mid=0.0):
    """Um lado do anel, desenhado na frente (z negativo) e girado."""
    R = era2.rot_y(era2.FACE_ROT[face])

    def box(frm, to, mat, styles=None, default="plain", glow=False):
        sh.box(frm, to, mat, styles, default, glow, xform=R)
    segs = [(-L, -skip_mid), (skip_mid, L)] if skip_mid else [(-L, L)]
    box((-L, 0, -O), (L, 14, -I), "F", default="panel", styles={"up": "plain"})
    box((-L, 14, -O + 1), (L, 16, -I - 1), "S", styles={"up": "drain"})
    for a, b in segs:
        box((a, 16, -O + 1.5), (b, 32, -O + 2), "glass")
        box((a, 16, -I - 2), (b, 32, -I - 1.5), "glass")
        box((a, 32, -O), (b, 44, -I), "F", default="panel", styles={"up": "panel"})
        box((a, 44, -O + 2), (b, 45, -I - 2), "W", default="plain", styles={"up": "rivets"})
        box((a, 38, -O - .5), (b, 39, -O), "Y", default="led", glow=True)
    for x in (-20, 20):
        if skip_mid and abs(x) < skip_mid:
            continue
        box((x - 2, 14, -O - 1), (x + 2, 34, -I + 1), era2.BRACKET, default="rivets")
    if face == "back" and era2.TEMA != "industrial":      # tubo de cobre na base (so atras: os lados tem portas)
        sh.cylinder(R((-L + 4, 5, -O - 1.2)), R((-skip_mid - 2, 5, -O - 1.2)), 1.2, "C", segs=8)
        sh.cylinder(R((skip_mid + 2, 5, -O - 1.2)), R((L - 4, 5, -O - 1.2)), 1.2, "C", segs=8)


def magnet(sh, cx, cz):
    a0 = math.pi / 8
    sh.box((cx - 8.5, 0, cz - 8.5), (cx + 8.5, 6, cz + 8.5), "W", default="panel")
    sh.opaque_lathe = None
    for mat, r, y0, y1, glow in (("C", 7.5, 6, 44, False), ("Y", 8.4, 22, 26, True), ("F", 8.4, 44, 48, False),
                                 ("W", 6, 48, 50, False)):
        key = sh.img((mat, "pipe", 32, 16), lambda m=mat: era2.paint(m, "pipe", 32, 16))
        sh.opaque.lathe(cx, cz, [(r, y0), (r, y1), (0, y1)], key, segs=8, glow=glow, a0=a0)
    for y in (12, 34):
        key = sh.img(("F", "pipe", 32, 16), lambda: era2.paint("F", "pipe", 32, 16))
        sh.opaque.lathe(cx, cz, [(8, y), (8, y + 2), (0, y + 2)], key, segs=8, a0=a0)


def collision_chamber(sh):
    z = 48
    sh.box((-17, 10, z - 12), (17, 44, z + 12), "W", default="panel", styles={"up": "plain"})
    sh.box((-18, 8, z - 13), (18, 11, z + 13), "F", default="rivets")
    sh.box((-18, 43, z - 13), (18, 46, z + 13), "F", default="rivets")
    sh.box((-6, 46, z - 6), (6, 49, z + 6), "S", default="plain")
    if era2.TEMA != "industrial":
        sh.box((-18.5, 26, z - 13.5), (18.5, 28, z + 13.5), "B")      # cinta de latao da camara
    for zz in (z - 12, z + 12):
        sgn = -1 if zz < z else 1
        sh.cylinder((0, 26, zz), (0, 26, zz + sgn * 1.5), 8, "F", segs=8)
        sh.cylinder((0, 26, zz + sgn * 1.5), (0, 26, zz + sgn * 2), 6.5, "Y", segs=8, glow=True)


def main():
    era2.usina("ac_")
    sh = era2.Shell()
    tunnel(sh, "front")
    tunnel(sh, "left")
    tunnel(sh, "right")
    tunnel(sh, "back", skip_mid=17)
    for sx in (1, -1):
        for sz in (1, -1):
            magnet(sh, sx * 48, sz * 48)
    collision_chamber(sh)
    era2.port_console(sh, "front", O)
    era2.port_energy(sh, "front", O, u=16)
    era2.port_energy(sh, "front", O, u=-16)
    era2.port_fluid(sh, "left", O, ring="I")
    era2.port_item(sh, "right", O)
    sh.export("accelerator_shell", HERE, "Acelerador em Anel formado - Era 3 (tema industrial)")


if __name__ == "__main__":
    main()
