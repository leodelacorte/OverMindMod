"""
Telas animadas (textura com .mcmeta, sem custo de CPU): no lugar da tela lisa que so brilhava.
  monitor_screen.png: monitor do PC ligado (pc_monitor_on) - terminal com codigo rolando, grafico de uso e cursor.
  ups_display.png:    visor do UPS - barra de carga enchendo e numero piscando.
Depois de gerar, aponta a face da frente dos elementos "tela" (pc_monitor_on) e "display" (datacenter_ups) para a
textura nova. ATENCAO: rodar de novo depois de gerar_blocos_pc_ia.py / gerar_blocos_dc_extra.py (eles reescrevem
os modelos).
Uso: python tools/texturas/gerar_telas.py
"""
import json
import os
import random

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
FUNDO, CIANO, CIANO2, CLARO, VERDE, AMBAR = (8, 20, 28), (53, 214, 240), (24, 104, 124), (200, 250, 255), (90, 214, 110), (255, 159, 28)


def salvar(nome, frames, tempo):
    w = frames[0].width
    tira = Image.new("RGBA", (w, w * len(frames)))
    for i, f in enumerate(frames):
        tira.paste(f, (0, i * w))
    tira.save(os.path.join(A, "textures", "block", nome + ".png"))
    with open(os.path.join(A, "textures", "block", nome + ".png.mcmeta"), "w", encoding="utf-8", newline="\n") as h:
        json.dump({"animation": {"frametime": tempo, "interpolate": False}}, h)


def monitor():
    """64 px; a area usada e 56x34 (14x8,5 unidades da tela)."""
    rnd = random.Random(7)
    linhas = [(rnd.randint(1, 3), rnd.randint(8, 30), rnd.random() < .25) for _ in range(40)]
    graf = [rnd.randint(3, 12) for _ in range(60)]
    frames = []
    for f in range(16):
        im = Image.new("RGBA", (64, 64), FUNDO + (255,))
        p = im.load()
        for x in range(56):                                   # barra de titulo
            for y in range(3):
                p[x, y] = CIANO2 + (255,)
        p[52, 1] = p[54, 1] = AMBAR + (255,)
        for k in range(8):                                    # codigo rolando (1 linha por quadro)
            ind, comp, destaque = linhas[(f + k) % len(linhas)]
            y = 5 + k * 3
            for x in range(2 + ind * 2, min(34, 2 + ind * 2 + comp)):
                if (x * 7 + k) % 9 != 0:                      # espacos entre "palavras"
                    p[x, y] = (CLARO if destaque else CIANO) + (255,)
        if f % 4 < 2:                                         # cursor piscando
            for x in range(3, 5):
                p[x, 29] = p[x, 30] = CLARO + (255,)
        for x in range(37, 54):                               # grafico de uso a direita, andando
            h = graf[(x + f) % len(graf)]
            for y in range(31 - h, 31):
                p[x, y] = (VERDE if y > 31 - h + 1 else CLARO) + (255,)
        for y in range(5, 32):                                # divisoria
            p[35, y] = CIANO2 + (255,)
        frames.append(im)
    salvar("monitor_screen", frames, 4)


def ups():
    """32 px; area usada 20x10 (5x2,5 unidades)."""
    frames = []
    for f in range(12):
        im = Image.new("RGBA", (32, 32), FUNDO + (255,))
        p = im.load()
        cheio = min(16, 4 + f * 2)
        for x in range(2, 18):                                # barra de carga
            for y in range(2, 5):
                p[x, y] = ((VERDE if x - 2 < cheio else CIANO2) if (x % 3) else FUNDO) + (255,)
        if f % 2 == 0:                                        # "raio" de carga piscando
            for (x, y) in ((9, 6), (10, 6), (8, 7), (9, 7), (10, 8), (11, 8), (9, 9)):
                p[x, y] = AMBAR + (255,)
        frames.append(im)
    salvar("ups_display", frames, 6)


def apontar(modelo, elemento, textura, uv):
    f = os.path.join(A, "models", "block", modelo + ".json")
    m = json.load(open(f, encoding="utf-8"))
    m["textures"]["tela"] = "modtek:block/" + textura
    n = 0
    for e in m["elements"]:
        if e.get("name") == elemento and "north" in e["faces"]:
            e["faces"]["north"]["texture"] = "#tela"
            e["faces"]["north"]["uv"] = uv
            n += 1
    with open(f, "w", encoding="utf-8", newline="\n") as h:
        json.dump(m, h, indent=1)
    print(modelo, elemento, "->", textura, n)


if __name__ == "__main__":
    monitor()
    ups()
    apontar("pc_monitor_on", "tela", "monitor_screen", [0, 0, 14, 8.5])
    apontar("datacenter_ups", "display", "ups_display", [0, 0, 10, 5])
