"""
Particulas do ModTek em pixel art (8x8, 4 quadros cada) + particles/<nome>.json + previa ampliada.
Paleta da Era 1/2: latao/ambar, ciano/azul-gelo, branco de vapor.
Uso: python tools/particulas/gerar_particulas.py
"""
import json
import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
N = 8
T = (0, 0, 0, 0)


def img(rows, pal):
    im = Image.new("RGBA", (N, N), T)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                im.putpixel((x, y), pal[ch])
    return im


# paletas (a = brilho, b = base, c = sombra)
LATAO = {"a": (255, 246, 214, 255), "b": (255, 196, 92, 255), "c": (214, 130, 40, 230), "d": (150, 80, 30, 160)}
ARCO = {"a": (255, 255, 255, 255), "b": (190, 245, 255, 255), "c": (90, 200, 240, 230), "d": (40, 120, 200, 150)}
VAPOR = {"a": (255, 255, 255, 200), "b": (236, 240, 244, 150), "c": (210, 218, 226, 100), "d": (190, 200, 210, 55)}
BOLHA = {"a": (255, 255, 255, 230), "b": (190, 240, 220, 170), "c": (120, 210, 190, 120), "d": (80, 170, 160, 70)}
GELO = {"a": (255, 255, 255, 255), "b": (210, 244, 255, 245), "c": (150, 220, 245, 220), "d": (100, 180, 220, 150)}
DADO = {"a": (230, 255, 255, 255), "b": (120, 235, 250, 255), "c": (50, 200, 230, 220), "d": (20, 130, 170, 150)}

FRAMES = {
    "brass_spark": (LATAO, [
        ["........", "........", "...a....", "..aba...", "...a....", "........", "........", "........"],
        ["........", "........", "...b....", "..bab...", "...b....", "........", "........", "........"],
        ["........", "........", "........", "...b....", "..bcb...", "...c....", "........", "........"],
        ["........", "........", "........", "........", "...c....", "...d....", "........", "........"]]),
    "arc_spark": (ARCO, [
        ["...a....", "...a....", "..a.....", "..aa....", "...a....", "....a...", "...a....", "........"],
        ["....b...", "...a....", "...b....", "..ab....", "..b.....", "...b....", "........", "........"],
        ["........", "...b....", "..c.....", "..cb....", "...c....", "........", "........", "........"],
        ["........", "........", "...d....", "...c....", "........", "........", "........", "........"]]),
    "steam": (VAPOR, [
        ["........", "........", "...b....", "..bab...", "...b....", "........", "........", "........"],
        ["........", "...b....", "..bab...", ".babab..", "..bbb...", "........", "........", "........"],
        ["........", "..ccc...", ".cbcbc..", ".cbbbc..", "..cbc...", "...c....", "........", "........"],
        ["..d.d...", ".ddddd..", "dd.d.dd.", ".dd.dd..", "..ddd...", "........", "........", "........"]]),
    "bubble": (BOLHA, [
        ["........", "........", "...c....", "..cac...", "...c....", "........", "........", "........"],
        ["........", "...cc...", "..ca.c..", "..c..c..", "...cc...", "........", "........", "........"],
        ["...cc...", "..ca.c..", ".c....c.", ".c....c.", "..c..c..", "...cc...", "........", "........"],
        ["..d..d..", ".d....d.", "........", "d......d", ".d....d.", "..d..d..", "........", "........"]]),
    "frost": (GELO, [
        ["...a....", ".a.b.a..", "..bab...", "abaaaba.", "..bab...", ".a.b.a..", "...a....", "........"],
        ["...b....", ".b.c.b..", "..cac...", "bcaaacb.", "..cac...", ".b.c.b..", "...b....", "........"],
        ["........", "...c....", "..cbc...", ".cbabc..", "..cbc...", "...c....", "........", "........"],
        ["........", "........", "...d....", "..dcd...", "...d....", "........", "........", "........"]]),
    "data_pixel": (DADO, [
        ["........", "........", "..aa....", "..aa....", "........", "........", "........", "........"],
        ["........", "........", "..ab....", "..bb....", "........", "........", "........", "........"],
        ["........", "........", "..bc....", "..cc....", "........", "........", "........", "........"],
        ["........", "........", "...d....", "........", "........", "........", "........", "........"]]),
}


def geometrica(sides, frame, rot=0.0):
    """Anel poligonal 16x16 (hexagono/triangulo de holograma): desenhado em 8x e reduzido; afina a cada quadro."""
    import math
    S, k = 16, 8
    im = Image.new("RGBA", (S * k, S * k), T)
    d = ImageDraw.Draw(im)
    c = S * k / 2

    def poly(r, fill):
        d.polygon([(c + r * k * math.cos(rot + i * 2 * math.pi / sides), c + r * k * math.sin(rot + i * 2 * math.pi / sides)) for i in range(sides)], fill=fill)
    w = (2.4, 1.9, 1.4, 1.0)[frame]
    poly(7.6, (60, 200, 240, 255))
    poly(7.6 - w * 0.45, (214, 250, 255, 255))
    poly(7.6 - w, (60, 200, 240, (70, 45, 22, 0)[frame]))
    return im.resize((S, S), Image.BOX)


FRAMES["holo_hex"] = (None, [geometrica(6, f) for f in range(4)])
FRAMES["holo_shard"] = (None, [geometrica(3, f, -1.5708) for f in range(4)])

# ---- rodada 2: lasca de metal, serragem, gota, anel de som, brilho de cristal
ACO = {"a": (240, 246, 252, 255), "b": (176, 186, 198, 255), "c": (120, 130, 144, 240), "d": (80, 88, 100, 180)}
MADEIRA = {"a": (236, 206, 150, 255), "b": (196, 160, 100, 245), "c": (150, 116, 70, 220), "d": (110, 84, 50, 150)}
GOTA = {"a": (255, 255, 255, 240), "b": (190, 230, 250, 220), "c": (120, 190, 230, 200), "d": (80, 140, 200, 140)}
CRISTAL = {"a": (255, 255, 255, 255), "b": (255, 226, 160, 255), "c": (255, 170, 60, 230), "d": (200, 110, 30, 150)}
FRAMES["metal_chip"] = (ACO, [
    ["........", "........", "..ab....", "...bc...", "....c...", "........", "........", "........"],
    ["........", "........", "....a...", "...bb...", "..cc....", "........", "........", "........"],
    ["........", "........", "..c.....", "..bc....", "...ba...", "........", "........", "........"],
    ["........", "........", "...c....", "...dc...", "....d...", "........", "........", "........"]])
FRAMES["sawdust"] = (MADEIRA, [
    ["........", "........", "...a....", "..ab....", "........", "........", "........", "........"],
    ["........", "........", "...b....", "...bc...", "........", "........", "........", "........"],
    ["........", "........", "........", "...bc...", "...c....", "........", "........", "........"],
    ["........", "........", "........", "...d....", "...c....", "........", "........", "........"]])
FRAMES["drip"] = (GOTA, [
    ["........", "...b....", "...b....", "..bab...", "..bbb...", "...c....", "........", "........"],
    ["........", "........", "...b....", "..bab...", "..bbc...", "...c....", "........", "........"],
    ["........", "........", "........", "..bab...", "..bcc...", "...c....", "........", "........"],
    ["........", "........", "........", "........", ".c.b.c..", "d.ccc.d.", "........", "........"]])
FRAMES["glint"] = (CRISTAL, [
    ["........", "...c....", "...b....", ".cbabc..", "...b....", "...c....", "........", "........"],
    ["...c....", "...b....", "...b....", "cbbabbc.", "...b....", "...b....", "...c....", "........"],
    ["........", "...c....", "...b....", ".cbabc..", "...b....", "...c....", "........", "........"],
    ["........", "........", "........", "...a....", "........", "........", "........", "........"]])


def anel(frame):
    """Onda de som: anel roxo que abre e afina (16 px, desenhado em 8x e reduzido)."""
    S, k = 16, 8
    im = Image.new("RGBA", (S * k, S * k), T)
    d = ImageDraw.Draw(im)
    c = S * k / 2
    r = (3.5, 5, 6.5, 7.6)[frame] * k
    w = (2.0, 1.6, 1.2, .8)[frame] * k
    a = (255, 220, 160, 90)[frame]
    d.ellipse((c - r, c - r, c + r, c + r), fill=(200, 150, 255, a))
    d.ellipse((c - r + w, c - r + w, c + r - w, c + r - w), fill=T)
    return im.resize((S, S), Image.BOX)


FRAMES["sound_ring"] = (None, [anel(f) for f in range(4)])


def main():
    tdir = os.path.join(ASSETS, "textures", "particle")
    pdir = os.path.join(ASSETS, "particles")
    os.makedirs(tdir, exist_ok=True)
    os.makedirs(pdir, exist_ok=True)
    S = 12
    sheet = Image.new("RGBA", (4 * (N * S + 6) + 140, len(FRAMES) * (N * S + 6) + 6), (30, 33, 39, 255))
    d = ImageDraw.Draw(sheet)
    for r, (name, (pal, frames)) in enumerate(FRAMES.items()):
        names = []
        for k, rows in enumerate(frames):
            im = rows if isinstance(rows, Image.Image) else img(rows, pal)
            im.save(os.path.join(tdir, f"{name}_{k}.png"))
            names.append(f"modtek:{name}_{k}")
            sheet.alpha_composite(im.resize((N * S, N * S), Image.NEAREST), (140 + k * (N * S + 6), 6 + r * (N * S + 6)))
        with open(os.path.join(pdir, name + ".json"), "w", encoding="utf-8", newline="\n") as fh:
            json.dump({"textures": names}, fh, indent=2)
        d.text((8, 6 + r * (N * S + 6) + N * S // 2), name, fill=(220, 220, 220, 255))
    out = os.path.join(HERE, "previa_particulas.png")
    sheet.save(out)
    print(len(FRAMES), "particulas ->", tdir, "\nprevia ->", out)


if __name__ == "__main__":
    main()
