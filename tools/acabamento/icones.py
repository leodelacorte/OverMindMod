"""
Acabamento dos icones 2D dos itens: curva lisa onde o pixel era dobrado, volume com luz de cima/esquerda, sombra fria, fio de brilho
na borda e halo em volta do que acende. Sem ruido e em degraus, para continuar pixel art.

  python tools/acabamento/icones.py [folha.png]   refaz a partir dos originais (tools/acabamento/originais/icones)
Icone novo entra sozinho; se um gerador refizer um icone, apague o original dele antes de rodar.
"""
import glob, json, math, os, re, shutil, sys
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); A = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek"); O = os.path.join(AQUI, "originais", "icones")


# o que tem energia propria pulsa no inventario, na mao e no chao (mesma lista em core/client/GroundGlow.java)
VIVO = re.compile(r"(ai_core|chip_.*|.*_chip|core_.*|module_.*|.*_implant|neural_drive|resonator_crystal|piezo_crystal|precipitated_crystal|exotic_isotope|pure_fuel|atomized_fuel|echo_disc|routine_disc|.*_upgrade|shock_baton)$")
QUADROS = 10


def liso(a):
    """Pixel dobrado (16 em 32) -> 32 de verdade, arredondando os degraus (EPX)."""
    p = a[::2, ::2]
    if a.shape[0] != 32 or (np.abs(a.astype(int) - np.repeat(np.repeat(p, 2, 0), 2, 1)).max(2) > 0).mean() > .02: return a
    q = np.pad(p, ((1, 1), (1, 1), (0, 0)), "edge"); c, u, d, l, r = q[1:-1, 1:-1], q[:-2, 1:-1], q[2:, 1:-1], q[1:-1, :-2], q[1:-1, 2:]
    e = lambda x, y: (x == y).all(2); o = a.copy()
    for (i, k), x, y, m, n in (((0, 0), u, l, d, r), ((0, 1), u, r, d, l), ((1, 0), d, l, u, r), ((1, 1), d, r, u, l)):
        o[i::2, k::2] = np.where((e(x, y) & ~e(x, n) & ~e(y, m))[..., None], x, c)
    return o


def viz(m, f, v):
    q = np.pad(m, 1, constant_values=v); return f([q[1:-1, 1:-1], q[:-2, 1:-1], q[2:, 1:-1], q[1:-1, :-2], q[1:-1, 2:]])


def acabar(a, fase=None):
    a = liso(a); c, al = a[..., :3].astype(float) / 255, a[..., 3] > 8; h = np.zeros(al.shape); m = al.copy()
    for _ in range(4): h += m; m = viz(m, lambda x: np.logical_and.reduce(x), False)
    mx, mn = c.max(2), c.min(2); aceso = al & (mx > .80) & (mx - mn > .38); s = h.copy()
    for _ in range(2): s = viz(s, lambda x: np.mean(x, 0), 0)
    g = np.pad(s, 1); gx, gy = (g[1:-1, 2:] - g[1:-1, :-2]) / 2, (g[2:, 1:-1] - g[:-2, 1:-1]) / 2                       # cresce para dentro: borda de cima e esquerda pega luz
    y = np.linspace(1, -1, a.shape[0])[:, None]; luz = np.clip((gx * .55 + gy * .85) * 1.25 + y * .30, -1, 1); luz = np.round(luz * 4) / 4
    k = np.where(luz[..., None] > 0, 1 + luz[..., None] * [.24, .22, .16], 1 + luz[..., None] * [.44, .40, .26])
    borda = h == 1; lum = c @ [.3, .6, .1]; o = c * np.where(aceso[..., None], 1, np.where(borda[..., None], 1 + (k - 1) * .6, k))
    fio = al & ~aceso & (h == 2) & (luz >= .5) & (lum > .22); o[fio] = o[fio] * .74 + np.array([1, .98, .92]) * .26
    o = np.where((borda & ~aceso & (luz < 0))[..., None], o * [.72, .74, .84], o)
    n = al & ~aceso & viz(aceso, lambda x: np.logical_or.reduce(x), False); w = np.pad(aceso.astype(float), 1); cc = np.pad(c * aceso[..., None], ((1, 1), (1, 1), (0, 0)))
    f = lambda q: q[:-2, 1:-1] + q[2:, 1:-1] + q[1:-1, :-2] + q[1:-1, 2:]; hal = f(cc) / np.maximum(1, f(w))[..., None]
    o[n] = 1 - (1 - np.clip(o[n], 0, 1)) * (1 - hal[n] * .30)
    if fase is not None:                                                        # respiracao da luz: o miolo acende e o halo cresce junto
        p = .5 - .5 * math.cos(2 * math.pi * fase); o[aceso] = 1 - (1 - np.clip(o[aceso] * (.80 + .20 * p), 0, 1)) * (1 - .30 * p); o[n] = 1 - (1 - np.clip(o[n], 0, 1)) * (1 - hal[n] * .40 * p)
    r = a.copy(); r[..., :3] = np.where(al[..., None], np.clip(o, 0, 1) * 255, a[..., :3]).round().astype("uint8"); return r


def main():
    nomes = set()
    for f in glob.glob(os.path.join(A, "models", "item", "*.json")):
        j = json.load(open(f, encoding="utf-8"))
        if j.get("parent", "").split(":")[-1] in ("item/generated", "item/handheld"): nomes |= {t.split("item/", 1)[1] for t in j.get("textures", {}).values() if t.startswith("modtek:item/")}
    os.makedirs(O, exist_ok=True); pares = []
    for n in sorted(nomes):
        f, o = os.path.join(A, "textures", "item", n + ".png"), os.path.join(O, n + ".png")
        if not os.path.exists(f) or os.path.exists(f + ".mcmeta") and not os.path.exists(o): continue
        os.makedirs(os.path.dirname(o), exist_ok=True)
        if not os.path.exists(o): shutil.copyfile(f, o)
        a = np.array(Image.open(o).convert("RGBA")); b = acabar(a)
        if VIVO.match(n):
            Image.fromarray(np.concatenate([acabar(a, k / QUADROS) for k in range(QUADROS)]), "RGBA").save(f); json.dump({"animation": {"frametime": 4, "interpolate": True}}, open(f + ".mcmeta", "w"))
        else: Image.fromarray(b, "RGBA").save(f)
        pares.append((a, b))
    print(len(pares), "icones")
    if len(sys.argv) > 1:
        W = 12; S = Image.new("RGBA", (W * 136, -(-len(pares) // W) * 70), (139, 139, 139, 255))
        for i, p in enumerate(pares):
            for k, q in enumerate(p): z = Image.fromarray(q, "RGBA").resize((64, 64), 0); S.alpha_composite(z, (i % W * 136 + k * 66, i // W * 70 + 3))
        S.convert("RGB").save(sys.argv[1])


if __name__ == "__main__": main()
