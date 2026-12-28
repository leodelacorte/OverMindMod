"""
Opcao 1 (fidelidade as pranchas) para os BLOCOS: as faces sao recortadas das vistas ortograficas das pranchas
(frontal, lateral, traseira) e o topo vem da vista isometrica, endireitado com transformacao de perspectiva.
Cada face vira uma textura 64x64 propria; o modelo JSON copia a silhueta da prancha (pes, recortes).
A previa monta uma isometrica com as proprias texturas ao lado da isometrica da prancha.

Coordenadas medidas na imagem exibida (2576 px de largura); o script converte para a original (2720 px).

Uso: python tools/referencias_recorte/recorte_blocos.py [bloco ...]   (sem argumento: todos)
"""
import json
import os
import sys

from PIL import Image, ImageDraw, ImageEnhance

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
F = 2720 / 2576
RES = 64


def sheet(name):
    return Image.open(os.path.join(ROOT, name)).convert("RGB")


def crop_face(img, box, res=RES):
    """Recorta a face (caixa na imagem exibida) e reduz para res x res."""
    c = img.crop(tuple(int(round(v * F)) for v in box)).resize((res, res), Image.LANCZOS)
    return ImageEnhance.Sharpness(c).enhance(1.4).convert("RGBA")


def warp_quad(img, quad, res=RES):
    """Endireita uma face vista em perspectiva. quad = (x,y) na imagem exibida, na ordem:
    canto da textura (0,0), (0,1), (1,1), (1,0) -> ou seja NO, SO, SE, NE da textura."""
    data = []
    for (x, y) in quad:
        data += [x * F, y * F]
    big = img.transform((res * 4, res * 4), Image.QUAD, data, Image.BICUBIC)
    return ImageEnhance.Sharpness(big.resize((res, res), Image.LANCZOS)).enhance(1.4).convert("RGBA")


def glass(face, box, alpha=34, keep_bright=150):
    """Janela de vidro: fundo quase transparente (deixa ver o interior), mantem os reflexos claros."""
    p = face.load()
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            r, g, b, a = p[x, y]
            lum = (r + g + b) / 3
            if lum > keep_bright:
                p[x, y] = (r, g, b, min(200, int((lum - keep_bright) * 2.2) + 60))
            else:
                p[x, y] = (150, 215, 230, alpha)
    return face


def save_tex(img, name):
    path = os.path.join(ASSETS, "textures", "block", name + ".png")
    img.save(path)
    return img


def write_json(path, obj):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=1)
        f.write("\n")


def full(tex):
    return {"uv": [0, 0, 16, 16], "texture": "#" + tex}


# ============================================================================================
# Previa isometrica com as texturas (frente a esquerda, lateral a direita, topo em cima)
# ============================================================================================
def iso_preview(front, side, top, body=(0, 16), ref=None, ref_box=None, name="previa"):
    S = 8                                      # pixels de previa por unidade de modelo
    h = (body[1] - body[0]) / 16
    W, H = int(16 * S * 1.8), int(16 * S * 2.0)
    canvas = Image.new("RGBA", (W, H), (30, 33, 39, 255))
    cx, cy = W // 2, int(16 * S * .5)
    a, b = 16 * S * .87, 16 * S * .5           # projecao isometrica
    hh = 16 * S * h

    def put(tex, quad):
        # quad: destino dos cantos (0,0),(1,0),(1,1),(0,1) da textura
        (x0, y0), (x1, y1), (x2, y2), (x3, y3) = quad
        minx, miny = int(min(x0, x1, x2, x3)), int(min(y0, y1, y2, y3))
        maxx, maxy = int(max(x0, x1, x2, x3)) + 1, int(max(y0, y1, y2, y3)) + 1
        coeffs = _persp([(x0 - minx, y0 - miny), (x1 - minx, y1 - miny), (x2 - minx, y2 - miny), (x3 - minx, y3 - miny)],
                        [(0, 0), (tex.width, 0), (tex.width, tex.height), (0, tex.height)])
        t = tex.transform((maxx - minx, maxy - miny), Image.PERSPECTIVE, coeffs, Image.NEAREST)
        canvas.alpha_composite(t, (minx, miny))

    top_c = [(cx - a, cy + 0), (cx, cy - b), (cx + a, cy), (cx, cy + b)]
    put(top, [top_c[0], top_c[1], top_c[2], top_c[3]])
    put(front, [top_c[0], top_c[3], (top_c[3][0], top_c[3][1] + hh), (top_c[0][0], top_c[0][1] + hh)])
    put(ImageEnhance.Brightness(side).enhance(.8), [top_c[3], top_c[2], (top_c[2][0], top_c[2][1] + hh), (top_c[3][0], top_c[3][1] + hh)])
    out = canvas
    if ref is not None:
        r = ref.crop(tuple(int(v * F) for v in ref_box))
        r.thumbnail((W, H))
        both = Image.new("RGBA", (W + r.width + 20, max(H, r.height)), (30, 33, 39, 255))
        both.paste(r, (0, 0))
        both.alpha_composite(canvas, (r.width + 20, 0))
        out = both
    out.save(os.path.join(HERE, name + ".png"))


def _persp(dst, src):
    """Coeficientes de Image.PERSPECTIVE (mapeia pontos de saida -> entrada)."""
    import numpy as np
    m = []
    for (x, y), (u, v) in zip(dst, src):
        m.append([x, y, 1, 0, 0, 0, -u * x, -u * y])
        m.append([0, 0, 0, x, y, 1, -v * x, -v * y])
    A = np.array(m, dtype=float)
    B = np.array([c for p in src for c in p], dtype=float)
    return np.linalg.solve(A, B).tolist()


# ============================================================================================
# Rack de Servidor
# ============================================================================================
def rack():
    img = sheet("Gemini_Generated_Image_rdlw9lrdlw9lrdlw.jpeg")
    front = crop_face(img, (428.4, 209, 861.6, 637.4))
    side = crop_face(img, (1716.5, 209, 2147.8, 637.4))
    back = crop_face(img, (428.4, 862, 861.6, 1292.4))
    # topo: cantos medidos na isometrica (crop de (1640,740) em pixels originais) -> imagem exibida
    o = (1640, 740)
    iso = lambda x, y: (o[0] + x / F, o[1] + y / F)
    top = warp_quad(img, [iso(42, 158), iso(310, 38), iso(575, 158), iso(308, 262)])
    # janela da porta (vidro): u 10..53, v 8..56 na textura 64
    front = glass(front, (11, 8, 53, 56))
    bottom = ImageEnhance.Brightness(top).enhance(.45)
    for n, t in (("rf_rack_front", front), ("rf_rack_side", side), ("rf_rack_back", back), ("rf_rack_top", top),
                 ("rf_rack_bottom", bottom)):
        save_tex(t, n)
    tx = {"front": "modtek:block/rf_rack_front", "side": "modtek:block/rf_rack_side", "back": "modtek:block/rf_rack_back",
          "top": "modtek:block/rf_rack_top", "bottom": "modtek:block/rf_rack_bottom", "inner": "modtek:block/dc_rack_inner",
          "foot": "modtek:block/dc_desk_leg", "particle": "modtek:block/rf_rack_side"}
    body = {"from": [0, 1, 0], "to": [16, 16, 16], "faces": {
        "north": full("front"), "south": full("back"), "east": full("side"), "west": full("side"),
        "up": full("top"), "down": full("bottom")}}
    els = [body]
    for (x0, z0) in ((1, 1), (11, 1), (1, 11), (11, 11)):                    # pes (como na prancha)
        els.append({"from": [x0, 0, z0], "to": [x0 + 4, 1, z0 + 4],
                    "faces": {f: {"texture": "#foot"} for f in ("north", "south", "east", "west", "down")}})
    inner = lambda frm, to, face: {"from": frm, "to": to, "faces": {face: full("inner")}}
    els += [inner([2.5, 2.5, 14], [13.5, 15, 14.5], "north"),
            inner([2.5, 2.5, .5], [3, 15, 14], "east"), inner([13, 2.5, .5], [13.5, 15, 14], "west"),
            inner([2.5, 14.5, .5], [13.5, 15, 14], "down"), inner([2.5, 2.5, .5], [13.5, 3, 14], "up")]
    write_json(os.path.join(ASSETS, "models", "block", "datacenter_rack.json"),
               {"credit": "ModTek Era 3 - tools/referencias_recorte/recorte_blocos.py (recortado da prancha)",
                "render_type": "minecraft:translucent", "textures": tx, "elements": els})
    iso_preview(front, side, top, ref=img, ref_box=(1650, 760, 2215, 1350), name="previa_rack")


BLOCKS = {"rack": rack}

if __name__ == "__main__":
    for b in (sys.argv[1:] or list(BLOCKS)):
        BLOCKS[b]()
        print("ok:", b)
