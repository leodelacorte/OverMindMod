"""
Auditoria das texturas: tamanho (potencia de 2, minimo 16; bloco 32+), tira animada sem .mcmeta, textura sem uso,
icone de item sem contorno escuro (padrao: silhueta com borda de 1 px mais escura que o miolo).
Uso: python tools/texturas/auditar_texturas.py   (grava tools/texturas/auditoria_texturas.txt)
"""
import glob
import json
import os

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")


def usadas():
    refs = set()
    for f in glob.glob(os.path.join(A, "models", "**", "*.json"), recursive=True):
        txt = open(f, encoding="utf-8").read()
        for part in txt.split('"modtek:')[1:]:
            refs.add(part.split('"')[0])
        for mtl in glob.glob(os.path.join(A, "models", "**", "*.mtl"), recursive=True):
            for l in open(mtl, encoding="utf-8"):
                if "modtek:" in l:
                    refs.add(l.split("modtek:")[1].strip())
    for f in glob.glob(os.path.join(ROOT, "src", "main", "java", "**", "*.java"), recursive=True):
        txt = open(f, encoding="utf-8").read()
        for part in txt.split('textures/')[1:]:
            refs.add(part.split('"')[0].replace(".png", ""))
        for part in txt.split('"block/')[1:]:
            refs.add("block/" + part.split('"')[0])
    for f in glob.glob(os.path.join(A, "particles", "*.json")):
        for t in json.load(open(f)).get("textures", []):
            refs.add("particle/" + t.split(":")[-1].split("/")[-1])
    return refs


def contorno(im):
    a = im.split()[3].load()
    p = im.convert("RGB").load()
    w, h = im.size
    borda, miolo = [], []
    for y in range(h):
        for x in range(w):
            if a[x, y] < 128:
                continue
            viz = [(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            fora = any(not (0 <= vx < w and 0 <= vy < h) or a[vx, vy] < 128 for vx, vy in viz)
            (borda if fora else miolo).append(sum(p[x, y]))
    if not borda or not miolo:
        return True
    return sum(borda) / len(borda) < sum(miolo) / len(miolo) * .85


# chips: corpo escuro e pinos dourados na borda (os pinos ja fazem o contorno; escurecer apagaria os pinos)
SEM_CONTORNO_OK = {"item/cymatic_chip", "item/echo_chip", "item/photonic_chip"}


def main():
    refs, out, cont = usadas(), [], {"tamanho": 0, "mcmeta": 0, "sem_uso": 0, "icone_sem_contorno": 0}
    for f in sorted(glob.glob(os.path.join(A, "textures", "**", "*.png"), recursive=True)):
        rel = os.path.relpath(f, os.path.join(A, "textures")).replace("\\", "/")[:-4]
        im = Image.open(f)
        w, h = im.size
        # particulas (8 px) e figuras de tela (gui/) nao vao para o atlas de blocos: tamanho livre
        if not rel.startswith(("particle/", "gui/")) and (w & (w - 1) or w < 16):
            out.append(f"tamanho: {rel} {w}x{h}"); cont["tamanho"] += 1
        if h > w and not os.path.exists(f + ".mcmeta") and not rel.startswith(("gui/", "entity/")):
            out.append(f"mcmeta: {rel} e uma tira {w}x{h} sem .mcmeta"); cont["mcmeta"] += 1
        if rel.startswith("block/") and rel not in refs and not rel.endswith("_ctm"):
            out.append(f"sem_uso: {rel}"); cont["sem_uso"] += 1
        if rel.startswith("item/") and rel not in SEM_CONTORNO_OK and not contorno(im.convert("RGBA")):
            out.append(f"icone_sem_contorno: {rel}"); cont["icone_sem_contorno"] += 1
    resumo = ", ".join(f"{k}: {v}" for k, v in cont.items())
    with open(os.path.join(ROOT, "tools", "texturas", "auditoria_texturas.txt"), "w", encoding="utf-8") as h:
        h.write(resumo + "\n" + "\n".join(out) + "\n")
    print(resumo)
    print("\n".join(out[:80]))


if __name__ == "__main__":
    main()
