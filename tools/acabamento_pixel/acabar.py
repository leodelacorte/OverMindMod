"""
Acabamento no estilo do Reator de Arco para as texturas que nao foram desenhadas a mao: sombra fria e luz quente,
relevo nas bordas de cada peca e metal escovado. O desenho e a transparencia nao mudam (os UVs continuam valendo).
Parte sempre do original guardado no Git (BASE), entao pode rodar de novo sem acumular.
Uso: python tools/acabamento_pixel/acabar.py
"""
import glob
import io
import os
import subprocess

import numpy as np
from PIL import Image

BASE = "111cac9"
ANTES = "6f6d3c8~1"          # tudo o que mudou desde aqui ja foi desenhado no estilo novo
ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
T = "src/main/resources/assets/modtek/textures"
FORA = ("particle", "gui")   # particulas sao tingidas pelo codigo; na tela o texto precisa continuar legivel


def git(*a):
    return subprocess.run(["git", "-C", ROOT, *a], capture_output=True, check=True).stdout


def escala(a):
    """Quantos pixels do arquivo formam um pixel do desenho."""
    for k in (16, 8, 4, 2):
        if a.shape[0] % k == 0 and a.shape[1] % k == 0:
            p = a[::k, ::k]
            if np.array_equal(np.repeat(np.repeat(p, k, 0), k, 1), a):
                return k
    return 1


def viz(a, dy, dx):
    """O vizinho, sem dar a volta: fora da imagem vale o proprio pixel (blocos continuam emendando)."""
    h, w = a.shape[:2]
    y = np.clip(np.arange(h) + dy, 0, h - 1)
    x = np.clip(np.arange(w) + dx, 0, w - 1)
    return a[y][:, x]


def quadro(a):
    cor, alfa = a[..., :3].astype(float), a[..., 3]
    cheio = alfa > 8

    def igual(dy, dx):
        v = viz(a, dy, dx).astype(float)
        return (np.abs(v[..., :3] - cor).sum(-1) < 26) & ((v[..., 3] > 8) == cheio)

    cima, baixo, esq, dir_ = igual(-1, 0), igual(1, 0), igual(0, -1), igual(0, 1)
    lum = cor @ np.array([.299, .587, .114])
    sat = (cor.max(-1) - cor.min(-1)) / np.maximum(cor.max(-1), 1)
    brilho = (lum > 140) & (sat > .55)                                   # telas e luzes: nao sujar

    ganho = np.zeros(lum.shape)
    ganho[(~cima & baixo) | (~esq & dir_)] += .15                        # quina que pega luz
    ganho[(~baixo & cima) | (~dir_ & esq)] -= .17                        # quina na sombra
    liso = cima & baixo & esq & dir_ & ~brilho
    for dy, dx in ((-1, -1), (-1, 1), (1, -1), (1, 1)):
        liso &= igual(dy, dx)
    y, x = np.indices(lum.shape)
    risco = ((x + y * 7 + (y * y) % 5) // 4 * 31 + y * 17) % 19          # tracinhos deitados, sempre os mesmos
    ganho[liso & (risco == 0)] += .09
    ganho[liso & (risco == 7)] -= .07
    ganho[brilho] *= .4

    v = (cor - 128) * 1.07 + 128
    v = np.where(ganho[..., None] > 0, v + (np.array([255, 246, 222]) - v) * np.clip(ganho, 0, 1)[..., None],
                 v + (np.array([16, 20, 48]) - v) * np.clip(-ganho, 0, 1)[..., None])
    sombra = np.clip((110 - lum) / 110, 0, 1)[..., None] * .16
    luz = np.clip((lum - 160) / 95, 0, 1)[..., None] * .12
    v = v + (np.array([30, 34, 78]) - v) * sombra
    v = v + (np.array([255, 236, 190]) - v) * luz
    out = a.copy()
    out[..., :3] = np.where(cheio[..., None], np.clip(v, 0, 255), cor).astype(np.uint8)
    return out


def acabar(a):
    k = escala(a)
    p = a[::k, ::k]
    h, w = p.shape[:2]
    if h > w and h % w == 0:                                             # animacao: quadro a quadro, sem piscar
        p = np.concatenate([quadro(p[i:i + w]) for i in range(0, h, w)])
    else:
        p = quadro(p)
    return np.repeat(np.repeat(p, k, 0), k, 1)


def alvos():
    feitos = set(git("diff", "--name-only", ANTES, BASE, "--", T).decode().split())
    for f in git("ls-tree", "-r", "--name-only", BASE, "--", T).decode().split():
        if f.endswith(".png") and f not in feitos and f.split("textures/")[1].split("/")[0] not in FORA:
            yield f


def main():
    n = 0
    for f in alvos():
        a = np.array(Image.open(io.BytesIO(git("show", BASE + ":" + f))).convert("RGBA"))
        Image.fromarray(acabar(a)).save(os.path.join(ROOT, f), optimize=True)
        n += 1
    print(n, "texturas")


if __name__ == "__main__":
    main()
