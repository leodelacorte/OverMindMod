"""Pedreira, armazem, estante, curral e moedor com silhueta propria, madeira, latao e pecas que se mexem.
Uso: python fabrica_bonita.py  (gera texturas, modelos do mundo, pecas moveis e modelos de item)."""
import copy
import random

from PIL import Image

from modelos import A, box, modelo

TUDO = ("north", "south", "east", "west", "up", "down")
rnd = random.Random(11)


# ------------------------------------------------------------------ texturas 32x32
def salvar(nome, pixel):
    im = Image.new("RGBA", (32, 32))
    for y in range(32):
        for x in range(32):
            c = pixel(x, y)
            r = rnd.randint(-5, 5)
            im.putpixel((x, y), tuple(max(0, min(255, v + r)) for v in c) + (255,))
    im.save(A + "/textures/block/bz_%s.png" % nome)


def vezes(c, k):
    return tuple(int(min(255, v * k)) for v in c)


def borda(x, y, e):
    return x < e or y < e or x > 31 - e or y > 31 - e


def moldurado(fora, dentro, rebite=(236, 226, 196)):
    """Painel com moldura: o que faz a maquina parecer montada, e nao um cubo liso."""
    def p(x, y):
        for rx, ry in ((3, 3), (27, 3), (3, 27), (27, 27)):
            if rx - 1 <= x <= rx + 1 and ry - 1 <= y <= ry + 1:
                return rebite if (x, y) <= (rx, ry) else vezes(fora, .55)
        if borda(x, y, 5):
            if x == 0 or y == 0:
                return vezes(fora, 1.35)
            if x == 31 or y == 31:
                return vezes(fora, .5)
            return vezes(fora, 1.05 - y / 200)
        if x == 5 or y == 5:
            return vezes(dentro, .5)
        if x == 26 or y == 26:
            return vezes(dentro, 1.35)
        return vezes(dentro, 1.08 - y / 180 - (.14 if y in (15, 16) else 0))
    return p


def tabuas(x, y):
    base = ((168, 116, 66), (150, 100, 56), (178, 126, 74), (158, 108, 60))[y // 8]
    if y % 8 == 0:
        return vezes(base, .55)
    if x in (2, 3, 28, 29) and y % 8 in (3, 4):
        return (70, 62, 54)
    veio = .9 if (x * 3 + y * 7) % 23 < 4 else 1.0
    return vezes(base, veio * (1.1 if y % 8 == 1 else 1))


def caixote(x, y):
    if borda(x, y, 4):
        return vezes((112, 76, 44), 1.25 if x == 0 or y == 0 else .6 if x == 31 or y == 31 else 1)
    if abs(x - y) < 3:
        return (128, 88, 50)
    return vezes((182, 132, 78), .85 if y % 7 == 0 else 1)


def feno(x, y):
    return vezes((222, 182, 70), .7 + ((x * 5 + y * 11 + x * y) % 13) / 30)


def mostrador(x, y):
    d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** .5
    if d > 15:
        return (60, 66, 84)
    if d > 12:
        return (214, 164, 70) if y < 16 else (150, 110, 46)
    if abs((x - 15.5) - (15.5 - y)) < 1.6 and x >= 15 and y <= 16:
        return (200, 50, 40)
    if 8.5 < d < 11 and (x + y) % 4 == 0:
        return (40, 40, 48)
    return (238, 232, 214)


def texturas():
    salvar("casco", moldurado((206, 156, 68), (92, 102, 124)))
    salvar("casco_escuro", moldurado((122, 134, 158), (52, 58, 78)))
    salvar("madeira", tabuas)
    salvar("caixote", caixote)
    salvar("feno", feno)
    salvar("mostrador", mostrador)


# ------------------------------------------------------------------ formas
def cubo(x0, y0, z0, x1, y1, z1, t):
    return box(x0, y0, z0, x1, y1, z1, t, cheia=TUDO)


def tubo(cx, cz, y0, y1, r, t):
    """Cilindro em pe (octogono)."""
    k = r * .93
    return [box(cx - k, y0, cz - k, cx + k, y1, cz + k, t), box(cx - k, y0 + .01, cz - k, cx + k, y1 - .01, cz + k, t, rot=("y", 45, [cx, y0, cz]))]


def engrenagem():
    """No plano XY, eixo em Z, centrada em (8, 8, 8)."""
    e = [box(4.5, 4.5, 7, 11.5, 11.5, 9, "latao"), box(4.5, 4.5, 7.01, 11.5, 11.5, 8.99, "latao", rot=("z", 45, [8, 8, 8])),
         box(6.8, 6.8, 6.4, 9.2, 9.2, 9.6, "preto")]
    for dente in ((7, 11, 9, 13.6), (7, 2.4, 9, 5), (2.4, 7, 5, 9), (11, 7, 13.6, 9)):
        x0, y0, x1, y1 = dente
        e += [box(x0, y0, 7.2, x1, y1, 8.8, "latao"), box(x0, y0, 7.21, x1, y1, 8.79, "latao", rot=("z", 45, [8, 8, 8]))]
    return e


def rolo():
    """Rolo de laminas ao longo de X, centrado em (8, 8, 8)."""
    e = [box(2, 6.6, 6.6, 14, 9.4, 9.4, "preto"), box(2, 6.61, 6.61, 13.99, 9.39, 9.39, "preto", rot=("x", 45, [8, 8, 8]))]
    for i, x in enumerate((2.6, 5.2, 7.8, 10.4, 12.6)):
        if i % 2:
            e += [box(x, 4.4, 7.4, x + .9, 11.6, 8.6, "cromo"), box(x, 7.4, 4.4, x + .9, 8.6, 11.6, "cromo")]
        else:
            e += [box(x, 4.8, 7.4, x + .9, 11.2, 8.6, "cromo", rot=("x", 45, [8, 8, 8])), box(x, 7.4, 4.8, x + .9, 8.6, 11.2, "cromo", rot=("x", 45, [8, 8, 8]))]
    return e


def aspersor():
    """Gira em torno do eixo vertical em (8, y, 8)."""
    return tubo(8, 8, 6, 9, 1.4, "latao") + [box(2, 7.2, 7.4, 14, 8.2, 8.6, "cobre"), box(2, 5.6, 7.3, 3.4, 7.2, 8.7, "cromo"),
                                             box(12.6, 5.6, 7.3, 14, 7.2, 8.7, "cromo")]


def holo():
    e = []
    for x in (5, 10):
        for z in (5, 10):
            e.append(box(x, 5, z, x + 1, 11, z + 1, "luz"))
    for y in (5, 10):
        e += [box(6, y, 5, 10, y + 1, 6, "luz"), box(6, y, 10, 10, y + 1, 11, "luz"), box(5, y, 6, 6, y + 1, 10, "luz"), box(10, y, 6, 11, y + 1, 10, "luz")]
    return e + [box(7, 7, 7, 9, 9, 9, "luz", rot=("y", 45, [8, 8, 8]))]


def tambor():
    """Guincho ao longo de X, centrado em (8, 8, 8)."""
    e = [box(3.5, 5.6, 5.6, 12.5, 10.4, 10.4, "cobre"), box(3.5, 5.61, 5.61, 12.49, 10.39, 10.39, "cobre", rot=("x", 45, [8, 8, 8]))]
    for x in (2.5, 12.5):
        e += [box(x, 4.4, 4.4, x + 1, 11.6, 11.6, "latao"), box(x, 4.41, 4.41, x + .99, 11.59, 11.59, "latao", rot=("x", 45, [8, 8, 8]))]
    return e


# ------------------------------------------------------------------ maquinas
def pedreira():
    e = [box(0, 0, 0, 2.5, 2, 16, "preto"), box(13.5, 0, 0, 16, 2, 16, "preto"), box(2.5, .5, 1, 13.5, 1.5, 15, "grade"),
         cubo(1, 2, 7.5, 15, 12, 15.5, "casco"), box(.5, 12, 7, 15.5, 13, 16, "aco")]
    for x in (1, 13):                                                             # mancais do guincho
        e += [box(x, 2, 1.5, x + 2, 9, 5.5, "laranja"), box(x - .2, 9, 2, x + 2.2, 10, 5, "aco")]
    e += tubo(3.8, 12.8, 13, 19, 1.3, "cromo") + tubo(12.2, 12.8, 13, 17.5, 1.3, "cromo")
    e += tubo(3.8, 12.8, 19, 20, 1.8, "preto") + tubo(12.2, 12.8, 17.5, 18.5, 1.8, "preto")
    e += [box(5.5, 13, 8.5, 10.5, 16, 11, "laranja"), box(6, 16, 9, 10, 16.6, 10.5, "aco"),
          box(6, 5, 7, 10, 9, 7.5, "mostrador", cheia=("north",)), box(3, 3, 15.5, 13, 11, 16, "grade")]
    return e


def armazem():
    e = [box(0, 0, 0, 16, 2, 16, "preto"), cubo(.5, 2, .5, 15.5, 12, 15.5, "casco"), box(0, 12, 0, 16, 13, 16, "aco"),
         box(3, 4.5, -.3, 13, 11, .5, "latao"), box(4, 5.5, -.5, 12, 10, -.3, "luz"), box(4, 3, -.4, 12, 4.2, .5, "preto"),
         cubo(1, 13, 7, 8, 19, 14, "caixote"), cubo(8.6, 13, 8, 14.4, 17.5, 13.8, "caixote"), cubo(2, 13, 1.5, 6.5, 16.5, 6, "caixote")]
    return e


def estante():
    e = [box(x, 0, z, x + 1.5, 16, z + 1.5, "aco") for x in (0, 14.5) for z in (0, 14.5)]
    e += [box(0, y, 0, 16, y + 1, 16, "madeira") for y in (0, 5, 10, 15)]
    e += [cubo(1.8, 1, 1.8, 7.6, 4.8, 13, "caixote"), cubo(8.6, 1, 3, 14.2, 4, 14, "madeira"),
          cubo(2, 6, 2.5, 6, 9, 13.5, "madeira"), cubo(6.8, 6, 1.6, 10.4, 9.6, 12, "caixote")]
    e += tubo(12.6, 5, 6, 9.6, 1.9, "cobre") + tubo(12.6, 11, 6, 9, 1.9, "latao")
    e += [cubo(1.8, 11, 3, 8.4, 14, 14, "madeira"), cubo(9.2, 11, 1.8, 14.2, 14.8, 8, "caixote"), box(9.4, 11, 9.5, 14, 13, 14, "verde")]
    e += [box(x, y, 1.4, x + 2.5, y + 1.2, 1.8, "cromo") for x, y in ((3.4, 2.4), (10, 2), (3, 12))]
    return e


def curral():
    e = [box(0, 0, 0, 16, 2, 16, "madeira"), cubo(1, 2, 6, 15, 8, 15, "casco"), box(.5, 8, 5.5, 15.5, 9, 15.5, "madeira")]
    e += tubo(10.5, 11.5, 9, 17, 3.6, "madeira") + tubo(10.5, 11.5, 10.5, 11.5, 3.9, "latao") + tubo(10.5, 11.5, 15, 16, 3.9, "latao")
    for i, r in enumerate((4.4, 3.2, 2, .9)):                                      # telhado do silo
        e += tubo(10.5, 11.5, 17 + i * 1.3, 18.3 + i * 1.3, r, "cobre")
    e += [box(1, 2, .5, 15, 3, 5, "madeira"), box(1, 3, .5, 15, 5, 1.5, "madeira"), box(1, 3, 4, 15, 5, 5, "madeira"),       # cocho
          box(1.2, 3, 1.5, 14.8, 4.2, 4, "feno")]
    e += [box(x, 2, 1, x + 1, 7, 2, "preto") for x in (.2, 14.8)]
    e += [box(x, 9, 6, x + 1, 13, 7, "madeira") for x in (1, 5)] + [box(1, 11.5, 6.2, 6, 12.5, 6.8, "madeira")]
    e += tubo(4, 11, 9, 13, 1, "cobre")
    e += [box(2.5, 4, 5.6, 5.5, 7, 6, "mostrador", cheia=("north",)), box(11, 4.5, 5.6, 13, 6.5, 6, "luz")]
    return e


def moedor():
    e = [box(0, 0, 0, 16, 2, 16, "preto"), cubo(.5, 2, .5, 15.5, 7, 15.5, "casco_escuro"), box(.5, 3.5, -.2, 15.5, 5.5, .5, "faixa")]
    for x in (0, 13.5):
        for z in (0, 13.5):
            e += [box(x, 7, z, x + 2.5, 15, z + 2.5, "latao"), box(x - .2, 15, z - .2, x + 2.7, 16, z + 2.7, "aco")]
    e += [box(.5, 7, 2.5, 2, 12, 13.5, "casco_escuro", cheia=("east", "west")), box(14, 7, 2.5, 15.5, 12, 13.5, "casco_escuro", cheia=("east", "west")),
          box(2.5, 14, .2, 13.5, 15.4, 1.6, "aco"), box(2.5, 14, 14.4, 13.5, 15.4, 15.8, "aco"), box(2.5, 7, 14, 13.5, 13, 15, "grade"),
          box(2, 7, 2.5, 14, 7.6, 14, "preto"), box(7, 15.4, .4, 9, 17, 1.4, "quente")]
    e += [box(x, 7, .6, x + 1, 9.5, 1.6, "cromo") for x in (3.5, 6, 8.5, 11)]
    return e


def mover(els, dx=0, dy=0, dz=0, k=1.0):
    """Copia deslocada (e reduzida em volta de (8,8,8)) para o modelo de item."""
    out = copy.deepcopy(els)
    for e in out:
        for chave in ("from", "to"):
            e[chave] = [round(8 + (v - 8) * k + d, 3) for v, d in zip(e[chave], (dx, dy, dz))]
        if "rotation" in e:
            e["rotation"]["origin"] = [round(8 + (v - 8) * k + d, 3) for v, d in zip(e["rotation"]["origin"], (dx, dy, dz))]
    return out


def lado(els, para_x):
    """Engrenagem (plano XY) virada para uma face lateral (plano ZY), em x = para_x."""
    out = copy.deepcopy(els)
    for e in out:
        a, b = e["from"], e["to"]
        e["from"], e["to"] = [a[2] - 8 + para_x, a[1], a[0]], [b[2] - 8 + para_x, b[1], b[0]]
        f = e["faces"]
        f["north"], f["south"], f["east"], f["west"] = f["west"], f["east"], f["south"], f["north"]
        if "rotation" in e:
            o = e["rotation"]["origin"]
            e["rotation"] = {"axis": "x", "angle": e["rotation"]["angle"], "origin": [o[2] - 8 + para_x, o[1], o[0]]}
    return out


# pecas moveis: onde ficam em cada maquina (as mesmas contas do FactoryRenderer)
def montagens():
    g = engrenagem()
    return {
        "quarry": (pedreira(), mover(tambor(), 0, -1, -4.5) + lado(mover(g, 3.5, -1, 0, .9), 15.6) + lado(mover(g, 3.5, -1, 0, .9), .4)),
        "warehouse": (armazem(), lado(mover(g, 0, -1, 0), 15.9) + lado(mover(g, 0, -1, 0), .1) + mover(holo(), 3, 12.5, -5, .7)),
        "warehouse_shelf": (estante(), []),
        "animal_pen": (curral(), mover(aspersor(), -4, 5.5, 2.5, .8)),
        "mob_grinder": (moedor(), mover(rolo(), 0, 2.5, -2.8) + mover(rolo(), 0, 2.5, 3.2)),
    }


def main():
    texturas()
    for nome, els in (("fab_engrenagem", engrenagem()), ("fab_rolo", rolo()), ("fab_aspersor", aspersor()), ("fab_holo", holo()), ("fab_tambor", tambor())):
        modelo(nome, els)
    for nome, (parado, movel) in montagens().items():
        modelo(nome, parado)
        modelo(nome + "_item", parado + movel)


if __name__ == "__main__":
    main()
