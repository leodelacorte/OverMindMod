"""Previa do vidro conectado (mesma regra do ConnectedGlassModel): parede 4x3 de cada vidro, antes e depois.
Uso: python tools/texturas/previa_vidro_conectado.py saida.png"""
import os, sys
from PIL import Image
ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
T = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek", "textures", "block")
B = 3 / 32

def face(tex, l, r, d, u, limpo=None):
    N = 32; out = Image.new("RGBA", (N, N)); cut = [0, B, 1 - B, 1]
    for i in range(3):
        for j in range(3):
            s0, s1, t0, t1 = cut[i], cut[i + 1], cut[j], cut[j + 1]
            us0, us1, vt0, vt1 = s0, s1, 1 - t1, 1 - t0
            fonte = tex
            h = l if i == 0 else r if i == 2 else False
            v = d if j == 0 else u if j == 2 else False
            if i != 1 and j == 1 and h: fonte = limpo
            if j != 1 and i == 1 and v: fonte = limpo
            if i != 1 and j != 1:
                if h and v: fonte = limpo
                elif h: us0, us1 = .5 - B / 2, .5 + B / 2
                elif v: vt0, vt1 = .5 - B / 2, .5 + B / 2
            src = fonte.crop((round(us0 * N), round(vt0 * N), round(us1 * N), round(vt1 * N)))
            w, hh = round((s1 - s0) * N), round((t1 - t0) * N)
            out.paste(src.resize((w, hh), Image.NEAREST), (round(s0 * N), round((1 - t1) * N)))
    return out

def parede(nome, W=4, H=3, ligado=True):
    tex = Image.open(os.path.join(T, nome + ".png")).convert("RGBA")
    limpo = Image.open(os.path.join(T, nome + "_ctm.png")).convert("RGBA")
    img = Image.new("RGBA", (32 * W, 32 * H), (90, 120, 90, 255))
    for x in range(W):
        for y in range(H):
            f = face(tex, x > 0, x < W - 1, y < H - 1, y > 0, limpo) if ligado else tex
            img.alpha_composite(f, (32 * x, 32 * y))
    return img

ims = []
for n in ("workshop_glass", "ceramic_glass", "titanium_glass", "borosilicate_glass"):
    ims += [parede(n, ligado=False), parede(n)]
sheet = Image.new("RGBA", (138 * 2, 106 * 4), (30, 33, 39, 255))
for k, im in enumerate(ims):
    sheet.paste(im, ((k % 2) * 138 + 5, (k // 2) * 106 + 5))
sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save(sys.argv[1])
