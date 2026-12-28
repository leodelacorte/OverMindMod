"""
Area 1 da beleza (texturas). Refaz so o que estava fraco e acrescenta o que faltava:
  minerios: estanho, zinco e titanio (deepslate) no estilo do vanilla, 16 px, pedra do proprio jogo + veios
            recoloridos pelas rampas de paleta.py (forma espelhada do minerio de ferro, para nao parecer copia);
            o jogo sorteia 4 giros por posicao (blockstate com peso) para paredes de minerio nao repetirem;
  mb_brass: chapa de latao escovado com rebites (combina com mb_steel), no lugar do degrade diagonal;
  mb_solution: solucao com ondinhas animadas (.mcmeta);
  luz solida: solid_light e solid_light_cyan com moldura, trama hexagonal e brilho que corre (animadas);
  grades conectadas: <grade>_ctm.png (miolo da grade sem moldura) para o ConnectedGlassModel;
  limpeza: apaga as texturas que nenhum modelo usa (auditoria).
Nada de ruido aleatorio: cada pixel vem de forma desenhada ou da textura do vanilla.
Uso: python tools/texturas/area1_texturas.py   (previa em tools/texturas/previa_area1.png)
"""
import json
import math
import os
import sys
import zipfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from paleta import RAMPAS  # noqa: E402

ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
T = os.path.join(A, "textures", "block")
JAR = os.path.join(os.path.expanduser("~"), ".gradle", "caches", "forge_gradle", "minecraft_repo", "versions", "1.20.1", "client-extra.jar")
ANTES = {}


def guardar_antes(nome):
    p = os.path.join(T, nome + ".png")
    if os.path.exists(p) and nome not in ANTES:
        ANTES[nome] = Image.open(p).convert("RGBA").copy()


def salvar(nome, im, mcmeta=None):
    guardar_antes(nome)
    im.save(os.path.join(T, nome + ".png"))
    meta = os.path.join(T, nome + ".png.mcmeta")
    if mcmeta:
        json.dump(mcmeta, open(meta, "w", encoding="utf-8"))
    elif os.path.exists(meta):
        os.remove(meta)


def vanilla(nome):
    with zipfile.ZipFile(JAR) as z:
        return Image.open(z.open(f"assets/minecraft/textures/block/{nome}.png")).convert("RGBA")


# ------------------------------------------------------------------ minerios
def minerio(nome, pedra, molde, rampa, espelhar):
    base, ore = vanilla(pedra), vanilla(molde)
    if espelhar == "h":
        ore = ore.transpose(Image.FLIP_LEFT_RIGHT)
    elif espelhar == "v":
        ore = ore.transpose(Image.FLIP_TOP_BOTTOM)
    elif espelhar == "r":
        ore = ore.transpose(Image.ROTATE_90)
    b, o = base.load(), ore.load()
    rb = base.copy()
    if espelhar in ("h", "v", "r"):           # a pedra tambem gira, senao o veio nao encaixa no desenho da pedra
        rb = {"h": base.transpose(Image.FLIP_LEFT_RIGHT), "v": base.transpose(Image.FLIP_TOP_BOTTOM),
              "r": base.transpose(Image.ROTATE_90)}[espelhar]
    out = vanilla(pedra)
    q, r = out.load(), rb.load()
    R = RAMPAS[rampa]
    for y in range(16):
        for x in range(16):
            po, pb = o[x, y], r[x, y]
            if max(po[:3]) - min(po[:3]) < 9:
                continue                          # cinza = pedra: fica a pedra do jogo (o veio de ferro e colorido)
            lum = sum(po[:3]) / 3                 # brilho do veio de ferro -> degrau da rampa
            k = 0 if lum < 95 else 1 if lum < 130 else 2 if lum < 160 else 3 if lum < 185 else 4
            q[x, y] = R[k] + (255,)
    salvar(nome, out)


def blockstate_giros(nome):
    bs = {"variants": {"": [{"model": f"modtek:block/{nome}"}, {"model": f"modtek:block/{nome}", "y": 90},
                             {"model": f"modtek:block/{nome}", "y": 180}, {"model": f"modtek:block/{nome}", "y": 270}]}}
    json.dump(bs, open(os.path.join(A, "blockstates", nome + ".json"), "w", encoding="utf-8"), indent=2)


# ------------------------------------------------------------------ latao escovado
def chapa(nome, rampa, molde="mb_steel"):
    """Mesma chapa do mb_steel (emendas e rebites), recolorida pela rampa: as chapas do multibloco combinam."""
    R = RAMPAS[rampa]
    src = Image.open(os.path.join(T, molde + ".png")).convert("RGBA")
    lums = sorted({sum(c[:3]) for c in src.getdata()})
    im = src.copy()
    p = im.load()
    for y in range(src.height):
        for x in range(src.width):
            c = p[x, y]
            k = round(lums.index(sum(c[:3])) / max(1, len(lums) - 1) * 4)
            p[x, y] = R[k] + (c[3],)
    salvar(nome, im)


# ------------------------------------------------------------------ solucao animada
def solucao():
    R = RAMPAS["gelo"]
    frames = 8
    im = Image.new("RGBA", (32, 32 * frames))
    p = im.load()
    for f in range(frames):
        fase = f / frames * 2 * math.pi
        for y in range(32):
            for x in range(32):
                w = math.sin(x * 0.39 + fase) + math.sin(y * 0.33 - fase * 1.0 + x * 0.1)
                k = 3 if w > 1.3 else 2 if w > -0.2 else 1
                if w > 1.75:
                    k = 4
                p[x, y + 32 * f] = R[k] + (255,)
    salvar("mb_solution", im, {"animation": {"frametime": 4, "interpolate": True}})


# ------------------------------------------------------------------ luz solida (hexagonos + brilho correndo)
def luz_solida(nome, rampa, alfa_miolo, setas=False):
    R = RAMPAS[rampa]
    frames = 16
    im = Image.new("RGBA", (32, 32 * frames))
    p = im.load()
    cells = {}
    for y in range(32):
        for x in range(32):
            # linha da trama: pixel cuja celula vizinha (direita/baixo) e outra = borda do hexagono
            def cel(px, py):
                if (px, py) not in cells:
                    s = 6
                    bx, by, bd = 0, 0, 1e9
                    for cx in range(-1, 6):
                        for cy in range(-1, 5):
                            hx = cx * s * 1.5
                            hy = (cy + (0.5 if cx % 2 else 0)) * s * math.sqrt(3)
                            d = (px + .5 - hx) ** 2 + (py + .5 - hy) ** 2
                            if d < bd:
                                bx, by, bd = cx, cy, d
                    cells[(px, py)] = (bx, by)
                return cells[(px, py)]
            cells.setdefault((x, y), cel(x, y))
    for f in range(frames):
        varre = f / frames * 48 - 8              # faixa de brilho descendo na diagonal
        for y in range(32):
            for x in range(32):
                c0 = cells[(x, y)]
                borda = any(cells.get((x + dx, y + dy), c0) != c0 for dx, dy in ((1, 0), (0, 1)))
                faixa = max(0.0, 1 - abs((x + y) / 2 - varre) / 3)
                if x in (0, 31) or y in (0, 31):
                    c, a = R[4], 255                         # moldura
                elif x in (1, 30) or y in (1, 30):
                    c, a = R[3], 230
                elif borda:
                    c, a = (R[4] if faixa > .3 else R[3]), 210
                else:
                    c, a = (R[3] if faixa > .5 else R[2]), alfa_miolo
                if setas and 3 < x < 28 and 3 < y < 28:        # setas subindo (fluxo da ponte/escada de luz)
                    sy = (y + f * 2) % 10
                    if abs(x - 15.5) + 0.5 == 6 - sy or abs(x - 15.5) + 0.5 == 7 - sy:
                        c, a = R[4], 255
                p[x, y + 32 * f] = c + (a,)
    salvar(nome, im, {"animation": {"frametime": 2, "interpolate": True}})


# ------------------------------------------------------------------ grades conectadas
def grade_ctm(nome, periodo=6, moldura=3):
    src = Image.open(os.path.join(T, nome + ".png")).convert("RGBA")
    p = src.load()
    out = Image.new("RGBA", src.size)
    q = out.load()

    def dentro(v):
        if v < moldura:
            return v + periodo
        if v > 31 - moldura:
            return v - periodo
        return v
    for y in range(32):
        for x in range(32):
            q[x, y] = p[dentro(x), dentro(y)]
    out.save(os.path.join(T, nome + "_ctm.png"))
    return out


def limpar_sem_uso():
    import auditar_texturas as au
    usadas = au.usadas()
    apagadas = []
    for f in sorted(os.listdir(T)):
        if not f.endswith(".png"):
            continue
        n = "block/" + f[:-4]
        if n not in usadas and not n.endswith("_ctm") and n.split("/")[1].rsplit("_", 1)[0] + "" != "":
            if any(n.startswith("block/" + k) for k in ("energy_cable", "fiber_optic_cable", "redstone_io_node_on")) and \
                    not any(s in n for s in ("_jacket", "_glow", "_plug")):
                os.remove(os.path.join(T, f))
                apagadas.append(n)
    return apagadas


def previa():
    nomes = list(ANTES)
    S = 128
    im = Image.new("RGB", (len(nomes) * (S + 10) + 10, 2 * (S + 10) + 30), (40, 40, 48))
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.text((10, 4), "em cima: antes   embaixo: depois", fill=(230, 230, 230))
    for i, n in enumerate(nomes):
        x = 10 + i * (S + 10)
        for j, t in enumerate((ANTES[n], Image.open(os.path.join(T, n + ".png")).convert("RGBA"))):
            t = t.crop((0, 0, t.width, t.width)).resize((S, S), Image.NEAREST)
            bg = Image.new("RGBA", (S, S), (60, 60, 70, 255))
            bg.alpha_composite(t)
            im.paste(bg, (x, 20 + j * (S + 10)))
        d.text((x, 20 + 2 * (S + 10) - 6), n[:20], fill=(220, 220, 220))
    # parede 3x3 de minerio (com giros) e de grade conectada, para ver no tamanho de jogo
    im.save(os.path.join(HERE, "previa_area1.png"))


if __name__ == "__main__":
    minerio("tin_ore", "stone", "iron_ore", "estanho", "h")
    minerio("zinc_ore", "stone", "iron_ore", "zinco", "r")
    minerio("deepslate_titanium_ore", "deepslate", "deepslate_iron_ore", "titanio", "v")
    for n in ("tin_ore", "zinc_ore", "deepslate_titanium_ore"):
        blockstate_giros(n)
    chapa("mb_brass", "latao")
    solucao()
    luz_solida("solid_light", "violeta", 120)
    luz_solida("solid_light_flow", "violeta", 120, setas=True)
    luz_solida("solid_light_cyan", "ciano", 120)
    for g in ("workshop_grate", "ceramic_grate", "titanium_grate"):
        grade_ctm(g)
    print("apagadas:", limpar_sem_uso())
    previa()
    print("ok ->", os.path.join(HERE, "previa_area1.png"))
