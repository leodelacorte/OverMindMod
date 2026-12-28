"""
Padroniza o contorno dos icones de item: o pixel da silhueta que encosta no transparente fica 40% mais escuro
(com leve puxada para o azul, como as sombras da paleta). So mexe nos icones que a auditoria aponta sem contorno;
idempotente (icone ja contornado nao muda). Antes/depois: tools/texturas/previa_icones.png
Uso: python tools/texturas/contornar_icones.py
"""
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from auditar_texturas import A, contorno  # noqa: E402

LISTA = ["copper_dust", "cymatic_chip", "echo_chip", "efficiency_upgrade", "gold_dust", "gpu_unit", "iron_dust",
         "photonic_chip", "precipitated_crystal", "prism_gauntlet", "ram_stick", "ram_stick_mk2", "ram_stick_mk3",
         "range_upgrade", "resonator_crystal", "rock_grit", "routine_disc", "speed_upgrade", "storage_drive",
         "storage_drive_mk3", "tin_dust", "titanium_dust", "zinc_dust"]


def contornar(im):
    out = im.copy()
    a, p, q = im.split()[3].load(), im.load(), out.load()
    w, h = im.size
    for y in range(h):
        for x in range(w):
            if a[x, y] < 128:
                continue
            if any(not (0 <= x + dx < w and 0 <= y + dy < h) or a[x + dx, y + dy] < 128
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                r, g, b, al = p[x, y]
                q[x, y] = (round(r * .6 * .92), round(g * .6 * .95), round(min(255, b * .6 + 10)), al)
    return out


def main():
    antes, depois = [], []
    for n in LISTA:
        f = os.path.join(A, "textures", "item", n + ".png")
        im = Image.open(f).convert("RGBA")
        if contorno(im):
            continue
        novo = contornar(im)
        antes.append(im)
        depois.append(novo)
        novo.save(f)
    if antes:
        s = 64
        sheet = Image.new("RGBA", (len(antes) * (s + 4), 2 * (s + 4)), (60, 60, 66, 255))
        for i, (a, b) in enumerate(zip(antes, depois)):
            sheet.paste(a.resize((s, s), Image.NEAREST), (i * (s + 4), 0), a.resize((s, s), Image.NEAREST))
            sheet.paste(b.resize((s, s), Image.NEAREST), (i * (s + 4), s + 4), b.resize((s, s), Image.NEAREST))
        sheet.save(os.path.join(HERE, "previa_icones.png"))
    print(len(antes), "icones contornados")


if __name__ == "__main__":
    main()
