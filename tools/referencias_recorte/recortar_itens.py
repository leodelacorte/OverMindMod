"""
Opcao 1 (fidelidade as pranchas): os icones de inventario dos itens de hardware sao RECORTADOS da coluna
"icone de inventario 2D" das imagens de referencia (na raiz do projeto), em vez de desenhados por codigo.

Para cada icone: recorta a celula da prancha, isola o objeto (preenche o fundo quadriculado a partir das bordas;
o contorno escuro do desenho barra o preenchimento), corta no tamanho do objeto, centraliza num quadrado, reduz
para 64x64 (alfa binario) e limpa a paleta (quantiza em poucas cores, estilo pixel art).
Saida: textures/item/<id>.png e a previa tools/referencias_recorte/previa_itens_recorte.png (referencia x icone).

Itens sem prancha (GPUs, placa-mae, cooler, fonte, wafer, fibra) continuam os desenhados por
tools/datacenter/gerar_datacenter.py.

Uso: python tools/referencias_recorte/recortar_itens.py
"""
import os
from collections import deque

from PIL import Image, ImageDraw, ImageEnhance

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek", "textures", "item")
F = 2720 / 2576            # coordenadas medidas na imagem exibida (2576 px) -> originais (2720 px)
SIZE = 64
R = "Gemini_Generated_Image_"
RAM, DRV = R + "x0j3wx0j3wx0j3wx.jpeg", R + "m1ljhxm1ljhxm1lj.jpeg"

# id do item -> (prancha, celula na imagem exibida)
CELLS = {
    "ram_16gb": (RAM, (60, 265, 855, 432)),
    "ram_32gb": (RAM, (60, 488, 855, 670)),
    "ram_64gb": (RAM, (60, 488, 855, 670)),
    "ram_128gb": (RAM, (60, 728, 855, 912)),
    "ram_256gb": (RAM, (60, 970, 855, 1155)),
    "ram_512gb": (RAM, (60, 1212, 855, 1397)),
    "drive_500gb": (DRV, (60, 293, 600, 465)),
    "drive_1tb": (DRV, (60, 525, 855, 697)),
    "drive_5tb": (DRV, (60, 758, 855, 930)),
    "drive_10tb": (DRV, (60, 992, 855, 1163)),
    "drive_50tb": (DRV, (60, 1225, 855, 1405)),
    "cpu_tier1": (R + "kqj1x9kqj1x9kqj1 (1).jpeg", (60, 280, 850, 1300)),
    "cpu_tier2": (R + "kqj1x9kqj1x9kqj1 (2).jpeg", (60, 250, 850, 1300)),
}


def is_background(p):
    r, g, b = p
    lum = (r + g + b) / 3
    return lum > 200 or (b - r > 8 and lum > 140)        # papel claro e as linhas azuladas da grade (ate as fortes)


def isolate(cell):
    """Mascara do objeto: tudo que o preenchimento do fundo (a partir das bordas) nao alcanca."""
    w, h = cell.size
    px = cell.load()
    seen = bytearray(w * h)
    q = deque()
    for x in range(w):
        q.append((x, 0))
        q.append((x, h - 1))
    for y in range(h):
        q.append((0, y))
        q.append((w - 1, y))
    while q:
        x, y = q.popleft()
        i = y * w + x
        if seen[i] or not is_background(px[x, y]):
            continue
        seen[i] = 1
        if x > 0: q.append((x - 1, y))
        if x < w - 1: q.append((x + 1, y))
        if y > 0: q.append((x, y - 1))
        if y < h - 1: q.append((x, y + 1))
    # fica so o maior pedaco continuo (tira restos de grade e texto)
    label = [0] * (w * h)
    best, best_n, cur = 0, 0, 0
    for start in range(w * h):
        if seen[start] or label[start]:
            continue
        cur += 1
        n = 0
        q.append(start)
        label[start] = cur
        while q:
            i = q.popleft()
            n += 1
            x, y = i % w, i // w
            for j in ((i - 1) if x > 0 else -1, (i + 1) if x < w - 1 else -1, (i - w) if y > 0 else -1, (i + w) if y < h - 1 else -1):
                if j >= 0 and not seen[j] and not label[j]:
                    label[j] = cur
                    q.append(j)
        if n > best_n:
            best, best_n = cur, n
    mask = Image.new("L", (w, h), 0)
    mp = mask.load()
    for y in range(h):
        for x in range(w):
            if label[y * w + x] == best:
                mp[x, y] = 255
    return mask


def to_icon(img, mask):
    box = mask.getbbox()
    img, mask = img.crop(box), mask.crop(box)
    side = max(img.size)
    sq = Image.new("RGB", (side, side), (0, 0, 0))
    sm = Image.new("L", (side, side), 0)
    off = ((side - img.size[0]) // 2, (side - img.size[1]) // 2)
    sq.paste(img, off)
    sm.paste(mask, off)
    small = sq.resize((SIZE, SIZE), Image.LANCZOS)
    small = ImageEnhance.Contrast(small).enhance(1.08)
    small = ImageEnhance.Sharpness(small).enhance(1.6)
    alpha = sm.resize((SIZE, SIZE), Image.BOX).point(lambda a: 255 if a >= 110 else 0)
    pal = small.quantize(colors=28, method=Image.MEDIANCUT, dither=Image.NONE).convert("RGB")
    out = pal.convert("RGBA")
    out.putalpha(alpha)
    return out


def tweak_64(icon):
    """64 GB usa o mesmo desenho do 32 GB (a prancha junta os dois); dissipador um pouco mais escuro."""
    p = icon.load()
    for y in range(SIZE):
        for x in range(SIZE):
            r, g, b, a = p[x, y]
            if a and r > 150 and abs(r - g) < 18 and abs(g - b) < 22:
                p[x, y] = (int(r * .78), int(g * .80), int(b * .86), a)
    return icon


def main():
    rows = []
    for item, (sheet, box) in CELLS.items():
        src = Image.open(os.path.join(ROOT, sheet)).convert("RGB")
        cell = src.crop(tuple(int(v * F) for v in box))
        mask = isolate(cell)
        icon = to_icon(cell, mask)
        if item == "ram_64gb":
            icon = tweak_64(icon)
        icon.save(os.path.join(OUT, item + ".png"))
        ref = cell.crop(mask.getbbox())
        rows.append((item, ref, icon))
    # previa: referencia recortada | icone 32x32 ampliado | icone em tamanho de inventario (2x)
    W = 900
    sheet = Image.new("RGB", (W, len(rows) * 110 + 10), (30, 33, 39))
    d = ImageDraw.Draw(sheet)
    for i, (item, ref, icon) in enumerate(rows):
        y = 10 + i * 110
        r = ref.copy()
        r.thumbnail((360, 100))
        sheet.paste(r, (10, y))
        big = icon.resize((96, 96), Image.NEAREST)
        sheet.paste(big, (400, y), big)
        small = icon.resize((32, 32), Image.BOX)
        sheet.paste(small, (520, y + 32), small)
        d.text((580, y + 40), item, fill=(220, 220, 220))
    sheet.save(os.path.join(HERE, "previa_itens_recorte.png"))
    print("ok:", len(rows), "icones ->", os.path.join(HERE, "previa_itens_recorte.png"))


if __name__ == "__main__":
    main()
