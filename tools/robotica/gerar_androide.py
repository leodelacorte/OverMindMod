"""
Corpo dos androides e do corpo robotico do jogador: UM modelo (caixas em meio pixel, 32 px por bloco) e UMA textura cinza que
recebe as cores no jogo. Gera textures/entity/android.png e robotics/client/AndroidParts.java.
Uso: python tools/robotica/gerar_androide.py
Eixos do modelo de jogador: y para baixo, frente = -z. Canais: B corpo, T acabamento, J junta de aco (sem cor), P luz principal, A luz do visor.
"""
import os
from PIL import Image

RAIZ = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
W, H = 256, 256
# (osso, canal, estilo ou -1, x, y, z, largura, altura, fundo, desenho)
C = [
    ("head", "J", -1, -4, -2, -4, 8, 4, 8, "nervura"),
    ("head", "T", -1, -8, -16, -8, 16, 14, 16, "capacete"),
    ("head", "J", -1, -7, -12, -9, 14, 7, 1, "liso"),
    ("head", "A", -1, -6, -10, -9.6, 12, 3, 1, "luz"),
    ("head", "B", -1, -6, -5, -9.5, 12, 4, 3, "queixo"),
    ("head", "B", -1, -2, -17.5, -7, 4, 2, 14, "placa"),
    ("head", "B", -1, 8, -11, -3, 2, 6, 6, "disco"),
    ("head", "B", -1, -10, -11, -3, 2, 6, 6, "disco"),
    ("head", "P", -1, 9.6, -9, -1, 1, 2, 2, "luz"),
    ("head", "P", -1, -10.6, -9, -1, 1, 2, 2, "luz"),
    ("head", "T", 3, -1, -24, -3, 2, 8, 6, "placa"),
    ("head", "A", 3, -1.5, -25, -1, 3, 1, 3, "luz"),
    ("body", "B", -1, -9, 0, -5, 18, 12, 10, "peito"),
    ("body", "T", -1, -8.5, 1, -6.2, 6, 8, 2, "placa"),
    ("body", "T", -1, 2.5, 1, -6.2, 6, 8, 2, "placa"),
    ("body", "J", -1, -2.5, 2, -6.4, 5, 6, 2, "liso"),
    ("body", "P", -1, -1.5, 3, -7, 3, 4, 1, "luz"),
    ("body", "J", -1, -6, 12, -4, 12, 6, 8, "nervura"),
    ("body", "B", -1, -8, 18, -5, 16, 6, 10, "placa"),
    ("body", "T", -1, -8.5, 17, -5.5, 17, 2, 11, "liso"),
    ("body", "T", -1, -6, 1, 5, 12, 11, 3, "grelha"),
    ("body", "P", -1, -1, 3, 7.4, 2, 7, 1, "luz"),
    ("body", "P", 2, -9.4, 2, -5.6, 1, 14, 1, "luz"),
    ("body", "P", 2, 8.4, 2, -5.6, 1, 14, 1, "luz"),
    ("pack", "B", -1, -7, 2, 6, 14, 15, 7, "carga"),
    ("arm", "T", -1, -7, -5, -5, 9, 8, 10, "ombro"),
    ("arm", "J", -1, -5, 3, -3, 6, 6, 6, "nervura"),
    ("arm", "B", -1, -6.5, 8, -4.5, 9, 9, 9, "placa"),
    ("arm", "P", -1, -7, 12, -5, 10, 1, 10, "luz"),
    ("arm", "J", -1, -5, 17, -3.5, 6, 4, 7, "mao"),
    ("pauldron", "T", -1, -9.5, -7, -6, 11, 9, 12, "ombro"),
    ("leg", "J", -1, -3, 9, -3, 6, 5, 6, "nervura"),
    ("leg", "B", -1, -4.2, 0, -4.5, 8, 9, 9, "placa"),
    ("leg", "T", -1, -3, 8, -5.8, 6, 5, 2, "placa"),
    ("leg", "B", -1, -4.2, 13, -4.5, 8, 8, 9, "canela"),
    ("leg", "P", -1, -1, 15, -5.2, 2, 4, 1, "luz"),
    ("leg", "T", -1, -4.5, 20, -7, 9, 4, 12, "bota"),
]


def lum(v):
    v = max(0, min(255, round(v)))
    return (v, v, v, 255)


def face(im, x, y, w, h, base, desenho, lado):
    """Luz so de cima: borda de cima clara, de baixo escura; poucas formas grandes."""
    luz = desenho == "luz"
    for j in range(h):
        for i in range(w):
            v = base * (1.04 - 0.12 * j / max(1, h - 1))
            if not luz and w > 2 and h > 2:
                if j == 0: v *= 1.12
                elif j == h - 1: v *= 0.74
                elif i in (0, w - 1): v *= 0.88
            if desenho == "nervura" and j % 2: v *= 0.68
            if desenho == "grelha" and lado == "tras" and 2 <= i < w - 2 and j % 2 and 1 < j < h - 1: v *= 0.5
            if desenho == "placa" and w >= 8 and h >= 6 and j == h // 2: v *= 0.8
            if desenho == "peito" and lado == "frente" and j == h - 3 and 2 <= i < w - 2: v *= 0.66
            if desenho == "capacete":
                if lado in ("dir", "esq") and j == h - 5: v *= 0.72
                if lado == "tras" and i in (4, w - 5): v *= 0.76
            if desenho == "queixo" and lado == "frente" and j == 2 and i % 2 and 2 < i < w - 3: v *= 0.45
            if desenho == "disco" and lado in ("dir", "esq") and (i in (0, w - 1) and j in (0, h - 1)): v *= 0.6
            if desenho == "canela" and lado == "tras" and i in (w // 2 - 1, w // 2): v *= 0.7
            if desenho == "bota" and j == h - 1: v *= 0.7
            if desenho == "mao" and lado in ("frente", "tras") and i % 2 and j > 1: v *= 0.55
            if desenho == "carga" and (j in (4, 5) or i in (3, w - 4)): v *= 0.72
            im.putpixel((x + i, y + j), lum(min(255, v)))
    if desenho in ("placa", "peito", "ombro", "carga") and w >= 8 and h >= 7 and lado not in ("cima", "baixo"):
        for a in (1, w - 2):                                       # rebites
            im.putpixel((x + a, y + 1), lum(base * 1.25)); im.putpixel((x + a, y + 2), lum(base * 0.62))


def main():
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    cx = cy = linha = 0
    saida = []
    for osso, canal, estilo, x, y, z, w, h, d, desenho in C:
        lw, lh = 2 * (w + d), h + d
        if cx + lw + 2 > W: cx, cy, linha = 0, cy + linha + 2, 0
        assert cy + lh <= H, "atlas cheio"
        base = {"B": 214, "T": 206, "J": 150, "P": 255, "A": 255}[canal]
        u, v = cx, cy
        face(im, u + d, v, w, d, min(255, base * 1.1), desenho, "cima")
        face(im, u + d + w, v, w, d, base * 0.6, desenho, "baixo")
        face(im, u, v + d, d, h, base * 0.94, desenho, "dir")
        face(im, u + d, v + d, w, h, base, desenho, "frente")
        face(im, u + d + w, v + d, d, h, base * 0.94, desenho, "esq")
        face(im, u + 2 * d + w, v + d, w, h, base * 0.94, desenho, "tras")
        saida.append(f'            new Part("{osso}", \'{canal}\', {estilo}, {u}, {v}, {x}f, {y}f, {z}f, {w}, {h}, {d}),')
        cx += lw + 2; linha = max(linha, lh)
    im.save(os.path.join(RAIZ, "src/main/resources/assets/modtek/textures/entity/android.png"))
    with open(os.path.join(RAIZ, "src/main/java/com/modtek/robotics/client/AndroidParts.java"), "w", encoding="utf-8", newline="\n") as f:
        f.write("package com.modtek.robotics.client;\n\n/** GERADO por tools/robotica/gerar_androide.py: caixas do corpo robotico em meio pixel. Nao editar a mao. */\nfinal class AndroidParts {\n"
                "    record Part(String bone, char tint, int style, int u, int v, float x, float y, float z, int w, int h, int d) {}\n\n"
                f"    static final int TEX_W = {W}, TEX_H = {H};\n    static final Part[] ALL = {{\n" + "\n".join(saida) + "\n    };\n\n    private AndroidParts() {}\n}\n")


main()
