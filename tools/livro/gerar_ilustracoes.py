"""
Ilustracoes do Manual dos Geradores: os geradores de varios blocos (multiblocos) desenhados com as TEXTURAS REAIS
dos blocos do mod:

  <maq>_iso.png     a estrutura montada em isometrico (frente = lado do terminal, embaixo a esquerda)
  <maq>_camadas.png planta camada por camada (vista de cima, frente embaixo) + legenda numerada com cada bloco

Saida em textures/gui/manual/ a 3 px por pixel de pagina (a pagina do livro tem 114 px de largura); a tela do
livro (GuideBookScreen) desenha a imagem pedida pelo marcador "@img <nome> <altura>" no inicio da pagina.
As estruturas aqui sao as mesmas que os controladores conferem (check() de cada *ControllerBlockEntity).

Uso: python tools/livro/gerar_ilustracoes.py
"""
import json
import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
OUT = os.path.join(ASSETS, "textures", "gui", "manual")
R = 3                       # px de textura por px de pagina
PAGE_W = 114 * R

# ------------------------------------------------------------------------------------------------- estruturas
# Camadas de baixo para cima; cada camada e uma lista de fileiras do FUNDO para a FRENTE (frente = terminal);
# colunas da esquerda para a direita de quem olha a frente. "." = ar (tem que ficar vazio).
MACHINES = {
    "supercritical": {
        "legend": [("C", "supercritical_controller"), ("B", "supercritical_compressor_base"),
                   ("F", "supercritical_fluid_port"), ("E", "supercritical_energy_port"),
                   ("G", "supercritical_reinforced_glass"), ("R", "supercritical_rotor_core"),
                   ("X", "supercritical_radiator")],
        "layers": [["BBB", "FBE", "BCB"], ["GGG", "G.G", "GGG"], ["GGG", "GRG", "GGG"], ["GGG", "G.G", "GGG"],
                   ["XXX", "XXX", "XXX"]],
    },
    "electrochem": {
        "legend": [("C", "electrochem_controller"), ("B", "electrochem_tank_base"), ("I", "electrochem_fluid_in"),
                   ("O", "electrochem_fluid_out"), ("E", "electrochem_energy_port"), ("G", "electrochem_glass"),
                   ("R", "electrochem_electrode_rack"), ("X", "electrochem_exhaust"), ("P", "electrochem_plate_feeder")],
        "layers": [["BBBBB", "IBBBO", "BBCBE"], ["GGGGG", "G...G", "GGGGG"], ["GGGGG", "G...G", "GGGGG"],
                   ["XXXXX", "XRRRX", "XXPXX"]],
    },
    "arc_reactor": {
        "legend": [("C", "arc_reactor_controller"), ("B", "arc_reactor_base"), ("S", "arc_reactor_gas_port"),
                   ("K", "arc_reactor_coolant_port"), ("E", "arc_reactor_energy_port"), ("G", "arc_reactor_glass"),
                   ("L", "arc_reactor_electrode"), ("X", "arc_reactor_cooling_cap")],
        "layers": [["BBB", "SBK", "BCE"], ["GGG", "GLG", "GGG"], ["GGG", "G.G", "GGG"], ["GGG", "GLG", "GGG"],
                   ["XXX", "XXX", "XXX"]],
    },
    "crystallizer": {
        "legend": [("C", "crystallizer_controller"), ("B", "crystallizer_base"), ("F", "crystallizer_fluid_in"),
                   ("O", "crystallizer_item_out"), ("E", "crystallizer_energy_port"), ("G", "crystallizer_glass"),
                   ("T", "crystallizer_top_cap"), ("K", "crystallizer_thermal_core")],
        "layers": [["BBB", "FBO", "BCE"]] + [["GGG", "G.G", "GGG"]] * 4 + [["TTT", "TKT", "TTT"]],
    },
    "accelerator": {
        "legend": [("C", "accelerator_controller"), ("B", "accelerator_casing"), ("M", "accelerator_supermagnet"),
                   ("I", "accelerator_energy_in"), ("O", "accelerator_energy_out"), ("K", "accelerator_coolant_port"),
                   ("T", "accelerator_item_port"), ("G", "accelerator_beam_glass"), ("X", "accelerator_collision_chamber")],
        "layers": [["MBBBBBM", "B.....B", "B.....B", "K.....T", "B.....B", "B.....B", "MBICOBM"],
                   ["MGGXGGM", "G.....G", "G.....G", "G.....G", "G.....G", "G.....G", "MGGGGGM"],
                   ["MBBBBBM", "B.....B", "B.....B", "B.....B", "B.....B", "B.....B", "MBBBBBM"]],
    },
}


# ------------------------------------------------------------------------------------------------- texturas
def load_tex(ref):
    ns, path = ref.split(":") if ":" in ref else ("minecraft", ref)
    if ns != "modtek":
        return None
    p = os.path.join(ASSETS, "textures", path + ".png")
    if not os.path.exists(p):
        return None
    im = Image.open(p).convert("RGBA")
    return im.crop((0, 0, im.width, im.width))            # textura animada: so o 1o quadro


def model_chain(ref):
    """Junta texturas e elementos seguindo os parents (os parents vanilla viram mapeamentos conhecidos)."""
    textures, elements, vanilla = {}, None, None
    while ref:
        ns, path = ref.split(":") if ":" in ref else ("minecraft", ref)
        if ns != "modtek":
            vanilla = path.split("/")[-1]
            break
        m = json.load(open(os.path.join(ASSETS, "models", path + ".json"), encoding="utf-8"))
        for k, v in m.get("textures", {}).items():
            textures.setdefault(k, v)
        if elements is None and "elements" in m:
            elements = m["elements"]
        ref = m.get("parent")
    def res(v, depth=0):
        while isinstance(v, str) and v.startswith("#") and depth < 8:
            v, depth = textures.get(v[1:]), depth + 1
        return v
    return {k: res(v) for k, v in textures.items()}, elements, vanilla


VANILLA_FACES = {
    "cube_all": {"up": "all", "north": "all", "east": "all"},
    "cube_bottom_top": {"up": "top", "north": "side", "east": "side"},
    "cube_column": {"up": "end", "north": "side", "east": "side"},
    "cube_column_horizontal": {"up": "side", "north": "end", "east": "side"},
    "orientable": {"up": "top", "north": "front", "east": "side"},
    "orientable_with_bottom": {"up": "top", "north": "front", "east": "side"},
    "cube": {"up": "up", "north": "north", "east": "east"},
}


def block_faces(block):
    """{"up","north","east"} -> imagens 16x16 do bloco (frente = north no modelo sem rotacao)."""
    bs = json.load(open(os.path.join(ASSETS, "blockstates", block + ".json"), encoding="utf-8"))
    if "variants" in bs:
        vs = bs["variants"]
        key = next((k for k in vs if "facing=north" in k and "formed=true" in k), None) \
            or next((k for k in vs if "facing=north" in k), None) or next(iter(vs))
        v = vs[key]
        ref = (v[0] if isinstance(v, list) else v)["model"]
    else:
        ref = bs["multipart"][0]["apply"]["model"]
    tex, els, vanilla = model_chain(ref)
    out = {}
    if els:
        for d in ("up", "north", "east"):
            best, area = None, -1
            for e in els:
                f = e.get("faces", {}).get(d)
                if not f:
                    continue
                fr, to = e["from"], e["to"]
                dims = {"up": (to[0] - fr[0]) * (to[2] - fr[2]), "north": (to[0] - fr[0]) * (to[1] - fr[1]),
                        "east": (to[2] - fr[2]) * (to[1] - fr[1])}[d]
                if dims > area:
                    best, area = (e, f), dims
            if best:
                e, f = best
                t = load_tex(tex.get(f["texture"].lstrip("#"), "")) if f["texture"].startswith("#") else load_tex(f["texture"])
                if t is not None:
                    fr, to = e["from"], e["to"]
                    uv = f.get("uv") or {"up": [fr[0], fr[2], to[0], to[2]], "north": [16 - to[0], 16 - to[1], 16 - fr[0], 16 - fr[1]],
                                         "east": [16 - to[2], 16 - to[1], 16 - fr[2], 16 - fr[1]]}[d]
                    s = t.width / 16
                    x0, x1 = sorted((uv[0] * s, uv[2] * s))
                    y0, y1 = sorted((uv[1] * s, uv[3] * s))
                    crop = t.crop((int(x0), int(y0), max(int(x0) + 1, int(x1)), max(int(y0) + 1, int(y1))))
                    out[d] = crop.resize((16, 16), Image.NEAREST)
    if vanilla in VANILLA_FACES:
        for d, k in VANILLA_FACES[vanilla].items():
            if d not in out:
                t = load_tex(tex.get(k, "")) if tex.get(k) else None
                if t is not None:
                    out[d] = t.resize((16, 16), Image.NEAREST)
    fallback = next(iter(out.values()), None) or load_tex(tex.get("particle", "")) or Image.new("RGBA", (16, 16), (128, 128, 128, 255))
    for d in ("up", "north", "east"):
        out.setdefault(d, fallback.resize((16, 16), Image.NEAREST))
    return out


def shade(c, k):
    return (int(c[0] * k), int(c[1] * k), int(c[2] * k), c[3])


# ------------------------------------------------------------------------------------------------- isometrico
def ghost(faces, k):
    """Vidro meio transparente (deixa ver o miolo da maquina)."""
    out = {}
    for d, t in faces.items():
        t = t.copy()
        a = t.getchannel("A").point(lambda v: int(v * k))
        t.putalpha(a)
        out[d] = t
    return out


def iso(machine, box_w, box_h, faces):
    layers = machine["layers"]
    H, D, W = len(layers), len(layers[0]), len(layers[0][0])
    s = min(box_w / (W + D), box_h / ((W + D) / 2 + H))
    s = int(s)
    cw, ch = int((W + D) * s) + 4, int((W + D) * s / 2 + H * s) + 4
    img = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    ox, oy = D * s + 2, H * s + 2

    def P(u, w, y):                # u = coluna (direita), w = para a frente, y = altura
        return (ox + (u - w) * s, oy + (u + w) * s / 2 - y * s)

    cells = []
    for y, layer in enumerate(layers):
        for row, line in enumerate(layer):
            w = row - (D - 1)      # fileira do fundo = mais longe
            for u, ch_ in enumerate(line):
                if ch_ != ".":
                    cells.append((u, w + D - 1, y, ch_))
    cells.sort(key=lambda c: (c[0] + c[1], c[2]))
    for u, w, y, key in cells:
        f = faces[key]
        for name, corner, du, dw, dy, k in (
                ("up", lambda a, b: P(u + a, w + b, y + 1), None, None, None, 1.0),
                ("north", lambda a, b: P(u + a, w + 1, y + 1 - b), None, None, None, .80),
                ("east", lambda a, b: P(u + 1, w + 1 - a, y + 1 - b), None, None, None, .62)):
            tex = f[name]
            px = tex.load()
            for ty in range(16):
                for tx in range(16):
                    c = px[tx, ty]
                    if c[3] == 0:
                        continue
                    a0, a1, b0, b1 = tx / 16, (tx + 1) / 16, ty / 16, (ty + 1) / 16
                    poly = [corner(a0, b0), corner(a1, b0), corner(a1, b1), corner(a0, b1)]
                    d.polygon(poly, fill=shade(c, k))
    return img.crop(img.getbbox())


# ------------------------------------------------------------------------------------------------- camadas
DIG = {"0": ["111", "101", "101", "101", "111"], "1": ["010", "110", "010", "010", "111"], "2": ["111", "001", "111", "100", "111"],
       "3": ["111", "001", "111", "001", "111"], "4": ["101", "101", "111", "001", "001"], "5": ["111", "100", "111", "001", "111"],
       "6": ["111", "100", "111", "101", "111"], "7": ["111", "001", "010", "010", "010"], "8": ["111", "101", "111", "101", "111"],
       "9": ["111", "101", "111", "001", "111"]}
INK = (60, 44, 28, 255)
PAPER_DARK = (205, 190, 160, 255)


def digits(d, s, x, y, k, color=INK):
    for ch in s:
        for j, row in enumerate(DIG[ch]):
            for i, v in enumerate(row):
                if v == "1":
                    d.rectangle([x + i * k, y + j * k, x + (i + 1) * k - 1, y + (j + 1) * k - 1], fill=color)
        x += 4 * k


def layers_img(machine, faces):
    layers = machine["layers"]
    H, D, W = len(layers), len(layers[0]), len(layers[0][0])
    per_row = 3 if W <= 3 else 2 if W <= 5 else 3
    cell = min(30, (PAGE_W - 8 - (per_row - 1) * 12) // (per_row * W))
    gw, gh = W * cell, D * cell
    rows = (H + per_row - 1) // per_row
    lab = 18
    legend = machine["legend"]
    icon = 30
    leg_cols = 5
    leg_rows = (len(legend) + leg_cols - 1) // leg_cols
    total_h = rows * (gh + lab + 8) + 10 + leg_rows * (icon + 22)
    img = Image.new("RGBA", (PAGE_W, total_h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    minis = {}
    start_x = (PAGE_W - (per_row * gw + (per_row - 1) * 12)) // 2
    for i, layer in enumerate(layers):
        gx = start_x + (i % per_row) * (gw + 12)
        gy = (i // per_row) * (gh + lab + 8)
        digits(d, str(i + 1), gx + gw // 2 - 4, gy, 3)
        gy += lab
        d.rectangle([gx - 2, gy - 2, gx + gw + 1, gy + gh + 1], fill=PAPER_DARK)
        for r, line in enumerate(layer):
            for c, key in enumerate(line):
                x, y = gx + c * cell, gy + r * cell
                if key == ".":
                    for k in range(0, cell, 4):
                        d.point((x + k, y + k), fill=(150, 130, 100, 255))
                    continue
                if key not in minis:
                    mini = iso({"layers": [[key]]}, cell - 2, cell - 2, faces)
                    mini.thumbnail((cell - 2, cell - 2), Image.NEAREST)
                    minis[key] = mini
                m_ = minis[key]
                img.alpha_composite(m_, (x + (cell - m_.width) // 2, y + (cell - m_.height) // 2))
                d.rectangle([x, y, x + cell - 1, y + cell - 1], outline=(90, 70, 50, 160))
        # seta da frente embaixo
        ax = gx + gw // 2
        d.polygon([(ax - 4, gy + gh + 4), (ax + 4, gy + gh + 4), (ax, gy + gh + 8)], fill=INK)
    # legenda: icone isometrico mini + numero
    ly = rows * (gh + lab + 8) + 10
    lw = PAGE_W // leg_cols
    for n, (key, _) in enumerate(legend):
        x = (n % leg_cols) * lw + (lw - icon) // 2
        y = ly + (n // leg_cols) * (icon + 22)
        mini = iso({"layers": [[key]]}, icon, icon, faces)
        mini.thumbnail((icon, icon), Image.NEAREST)
        img.alpha_composite(mini, (x + (icon - mini.width) // 2, y))
        digits(d, str(n + 1), x + icon // 2 - (4 if n + 1 < 10 else 8), y + icon + 4, 3)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    heights = {}
    sheet = []
    for name, m in MACHINES.items():
        faces = {k: block_faces(b) for k, b in m["legend"]}
        see = {k: (ghost(f, .3) if "glass" in b else f) for (k, b), f in zip(m["legend"], faces.values())}
        a = iso(m, PAGE_W - 6, 75 * R, see)
        b = layers_img(m, faces)
        for suffix, im in (("iso", a), ("camadas", b)):
            h = (im.height + R - 1) // R          # altura em px de pagina; a textura fica com exatamente h*R px
            canvas = Image.new("RGBA", (PAGE_W, h * R), (0, 0, 0, 0))
            canvas.alpha_composite(im, ((PAGE_W - im.width) // 2, 0))
            canvas.save(os.path.join(OUT, f"{name}_{suffix}.png"))
            heights[f"{name}_{suffix}"] = h
            sheet.append(canvas)
    json.dump(heights, open(os.path.join(HERE, "alturas_ilustracoes.json"), "w"), indent=1)
    # previa
    W_ = 2 * (PAGE_W + 20)
    Hs = [max(sheet[i].height, sheet[i + 1].height) + 20 for i in range(0, len(sheet), 2)]
    prev = Image.new("RGB", (W_, sum(Hs)), (236, 224, 196))
    y = 0
    for i in range(0, len(sheet), 2):
        prev.paste(sheet[i], (10, y), sheet[i])
        prev.paste(sheet[i + 1], (PAGE_W + 30, y), sheet[i + 1])
        y += Hs[i // 2]
    prev.save(os.path.join(HERE, "previa_ilustracoes.png"))
    print("ok:", heights)


if __name__ == "__main__":
    main()
