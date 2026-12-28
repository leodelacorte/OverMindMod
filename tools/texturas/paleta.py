"""
Paleta UNICA do ModTek (area 1 da beleza): junta as rampas da Era 1 (tools/era1/era1.py), da Era 2 "ceramica" e da
Era 3 (tools/era2/era2.py) num lugar so, com nome de material. Cada rampa tem 5 tons:
0 sombra funda, 1 sombra, 2 base, 3 luz, 4 brilho. Texturas novas devem usar so estas cores.

Uso como modulo: from paleta import RAMPAS, perto
Uso como auditoria: python tools/texturas/paleta.py   (grava tools/texturas/auditoria_paleta.txt: quanto de cada
textura cai fora da paleta, das piores para as melhores; texturas de vanilla recoloridas e telas ficam de fora)
"""
import glob
import os


def _mix(c, d, t):
    return tuple(round(a + (b - a) * t) for a, b in zip(c, d))


def _mul(c, k):
    return tuple(max(0, min(255, round(a * k))) for a in c)


def _hex(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


WH = (255, 255, 255)
_FRIO, _QUENTE = (58, 78, 108), (96, 52, 18)
_GRAF, _CORPO, _ACO, _LAT, _AMB = _hex("#2B2E33"), _hex("#4A5059"), _hex("#8D96A0"), _hex("#C89B54"), _hex("#FF9F1C")
_PAINEL = _mix(_CORPO, _ACO, .42)
_COBRE1 = _mix(_mul(_LAT, .78), _mul(_AMB, .55), .5)


def _ramp(base, sombra_funda, sombra, luz=.22, brilho=.48):
    return [sombra_funda, sombra, base, _mix(base, WH, luz), _mix(base, WH, brilho)]


RAMPAS = {
    # ---- Era 1 (Bancada de Engenharia)
    "grafite": [_GRAF, _mix(_GRAF, _CORPO, .55), _CORPO, _mix(_CORPO, WH, .16), _mix(_CORPO, WH, .34)],
    "painel": [_mix(_GRAF, _PAINEL, .45), _mix(_CORPO, _PAINEL, .55), _PAINEL, _mix(_PAINEL, WH, .15), _mix(_PAINEL, WH, .32)],
    "aco": [_mix(_mul(_ACO, .56), _FRIO, .25), _mix(_mul(_ACO, .8), _FRIO, .14), _ACO, _mix(_ACO, WH, .22), _mix(_ACO, WH, .46)],
    "latao": [_mix(_mul(_LAT, .5), _QUENTE, .25), _mix(_mul(_LAT, .76), _QUENTE, .1), _LAT, _mix(_LAT, WH, .25), _mix(_LAT, WH, .52)],
    "ambar": [_mul(_AMB, .62), _mul(_AMB, .84), _AMB, _mix(_AMB, WH, .34), _mix(_AMB, WH, .7)],
    "cobre_e1": [_mix(_mul(_COBRE1, .5), _QUENTE, .3), _mul(_COBRE1, .74), _COBRE1, _mix(_COBRE1, WH, .22), _mix(_COBRE1, WH, .45)],
    # ---- Era 2 (tema ceramica)
    "ceramica": [(138, 142, 146), (178, 182, 186), (206, 208, 210), (224, 225, 226), (240, 240, 240)],
    "aco_quente": [(76, 78, 82), (108, 110, 114), (138, 140, 143), (164, 166, 168), (190, 191, 192)],
    "latao_e2": [(116, 80, 36), (160, 116, 56), (200, 155, 84), _mix((200, 155, 84), WH, .28), _mix((200, 155, 84), WH, .55)],
    "cobre": [(98, 48, 26), (140, 72, 40), (184, 105, 60), _mix((184, 105, 60), WH, .22), _mix((184, 105, 60), WH, .45)],
    "gelo": [(90, 160, 190), (124, 196, 222), (159, 227, 245), (200, 240, 252), (236, 250, 255)],
    # ---- Era 3
    "titanio_escuro": [(26, 27, 33), (40, 42, 50), (58, 60, 70), (80, 82, 94), (104, 106, 120)],
    "titanio_branco": [(120, 124, 134), (170, 174, 184), (206, 209, 216), (226, 228, 234), (244, 245, 248)],
    "ouro": [(110, 78, 28), (160, 122, 46), (222, 178, 74), _mix((222, 178, 74), WH, .3), _mix((222, 178, 74), WH, .6)],
    "violeta": [(70, 30, 120), (110, 56, 180), (160, 100, 240), (200, 160, 255), (236, 222, 255)],
    "ciano": [(10, 96, 120), (20, 150, 180), (53, 214, 240), (140, 236, 250), (220, 250, 255)],
    # ---- minerios (pedra do vanilla + metal)
    "estanho": [(64, 70, 78), (112, 120, 128), (164, 172, 178), (204, 210, 214), (234, 238, 240)],
    "zinco": [(72, 92, 100), (110, 140, 148), (152, 184, 190), (192, 216, 220), (228, 242, 244)],
    "titanio": [(64, 60, 88), (100, 96, 130), (146, 142, 178), (188, 186, 214), (226, 225, 242)],
    # ---- estado
    "verde": [(20, 90, 40), (40, 140, 60), (90, 210, 100), (156, 255, 138), (220, 255, 210)],
    "vermelho": [(100, 20, 20), (160, 36, 36), (220, 60, 50), (255, 120, 100), (255, 200, 190)],
}
TODAS = sorted({c for r in RAMPAS.values() for c in r})


def perto(c, lim=24):
    """True se a cor c esta a ate lim (distancia RGB) de alguma cor da paleta."""
    return min(sum((a - b) ** 2 for a, b in zip(c, p)) for p in TODAS) <= lim * lim


if __name__ == "__main__":
    from PIL import Image

    ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
    T = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek", "textures")
    FORA = ("monitor_screen", "ups_display", "_glow", "tin_ore", "zinc_ore", "deepslate_titanium_ore", "particle")
    linhas = []
    cache = {}
    for f in sorted(glob.glob(os.path.join(T, "**", "*.png"), recursive=True)):
        rel = os.path.relpath(f, T).replace("\\", "/")
        if any(k in rel for k in FORA) or rel.startswith("gui/manual"):
            continue
        im = Image.open(f).convert("RGBA")
        px = [p[:3] for p in im.get_flattened_data() if p[3] > 128] if hasattr(im, "get_flattened_data") else \
            [p[:3] for p in im.getdata() if p[3] > 128]
        if not px:
            continue
        cores = set(px)
        for c in cores:
            if c not in cache:
                cache[c] = perto(c)
        fora = sum(1 for p in px if not cache[p])
        linhas.append((fora / len(px), rel))
    linhas.sort(reverse=True)
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "auditoria_paleta.txt")
    with open(out, "w", encoding="utf-8") as fh:
        media = sum(p for p, _ in linhas) / max(1, len(linhas))
        fh.write(f"{len(linhas)} texturas, {media:.0%} dos pixels fora da paleta em media\n")
        for p, rel in linhas:
            fh.write(f"{p:5.0%}  {rel}\n")
    print(open(out, encoding="utf-8").read()[:1500])
