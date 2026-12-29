"""
Pixel art dos blocos soltos do Reator de Arco, estilo "oficina tek" (32x32, sem degrade):
estrutura de ferro escuro, indigo so nos paineis, ouro/cobre so onde ha funcao, violeta so onde ha energia. Rampas de 5 tons com sombra fria e
brilho quente; cada bloco tem o seu desenho (sem a moldura de 4 rebites) e a base emenda com a vizinha.
Os desenhos encaixam no relevo dos modelos "_assado". So troca os PNG (mesmo tamanho e mesma UV): modelos, colisao e FPS nao mudam.

Uso: python tools/reator_arco/pintar_blocos.py   (rodar DEPOIS de era2/repintar_blocos.py, que sobrescreve estas texturas)
"""
import math
import os

from PIL import Image

N = 32
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources", "assets", "modtek", "textures", "block")


def ramp(*hexes):
    return [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in hexes]


#             funda     sombra    base      luz       brilho
I = ramp("1f1a45", "372f78", "4f45a0", "6d64c0", "a39ce0")      # aco indigo
F = ramp("161826", "292d40", "41475c", "626a82", "98a1b6")      # ferro escuro (estrutura)
S = ramp("2c3148", "545d7c", "7f8aa6", "aab4c8", "dfe5ec")      # aco escovado
G = ramp("5e3426", "a0662c", "d69a3c", "f2c860", "fff0b4")      # ouro
C = ramp("4f2130", "8e4030", "c86a3c", "ea9a5c", "ffd09a")      # cobre
W = ramp("6a5f74", "a89c9c", "d6cbb8", "eee6d2", "fffaec")      # ceramica
V = ramp("35186e", "6a34c4", "9b5df5", "c9a0ff", "f3e6ff")      # luz violeta
Y = ramp("16506e", "2b8fb4", "58c8e4", "a4ecf8", "eafcff")      # luz gelo
K = ramp("0e0d1c", "17162c", "232140", "2e2c52", "3d3a68")      # vao escuro


class Arte:
    def __init__(self, c):
        self.im = Image.new("RGBA", (N, N), c + (255,))
        self.p = self.im.load()

    def px(self, x, y, c, a=255):
        if 0 <= x < N and 0 <= y < N:
            self.p[x, y] = tuple(c) + (a,)

    def r(self, x0, y0, x1, y1, c, a=255):
        """Retangulo com as pontas incluidas."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c, a)

    def chapa(self, x0, y0, x1, y1, R, t=2):
        """Peca saltada: brilho em cima, luz a esquerda, sombra embaixo e a direita."""
        self.r(x0, y0, x1, y1, R[t])
        self.r(x1, y0, x1, y1, R[t - 1])
        self.r(x0, y0, x0, y1, R[t + 1])
        self.r(x0, y0, x1, y0, R[min(4, t + 2)])
        self.r(x0, y1, x1, y1, R[max(0, t - 2)])
        self.px(x1, y0, R[t + 1])
        self.px(x0, y1, R[t - 1])

    def vao(self, x0, y0, x1, y1, R, fundo=K[1]):
        """Peca afundada: sombra em cima, luz embaixo."""
        self.r(x0, y0, x1, y1, R[0])
        self.r(x0, y1, x1, y1, R[3])
        self.r(x1, y0 + 1, x1, y1, R[3])
        self.r(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fundo)
        self.r(x0 + 1, y0 + 1, x1 - 1, y0 + 1, K[0])

    def rebite(self, x, y, R):
        self.px(x, y, R[4]); self.px(x + 1, y, R[3]); self.px(x, y + 1, R[2]); self.px(x + 1, y + 1, R[0])

    def manchas(self, pts, c):
        """Marcas curtas do material, postas a mao: (x, y, comprimento)."""
        for x, y, n in pts:
            self.r(x, y, x + n - 1, y, c)

    def disco(self, r, R, furo=0.0, cx=16.0, cy=16.0, plano=None):
        """Anel com volume em 5 degraus, luz vindo de cima e da esquerda."""
        for y in range(N):
            for x in range(N):
                dx, dy = x + .5 - cx, y + .5 - cy
                d = math.hypot(dx, dy)
                if not furo <= d <= r:
                    continue
                if plano is not None:
                    self.px(x, y, plano)
                    continue
                luz = -(dx * .5 + dy * .87) / max(d, .01)
                if d < furo + 1.1 and furo:
                    luz = -luz                                       # a borda de dentro vira para o outro lado
                self.px(x, y, R[4 if luz > .85 else 3 if luz > .3 else 2 if luz > -.35 else 1 if luz > -.85 else 0])


# ------------------------------------------------------------------ carcaca comum
def carcaca():
    """Faixa de aco em cima, colunas e rodape de ferro escuro, painel indigo no meio. A parede fica continua."""
    a = Arte(I[2])
    a.r(0, 0, 31, 0, S[4]); a.r(0, 1, 31, 2, S[2]); a.r(0, 3, 31, 3, S[0])
    a.r(10, 0, 10, 2, S[1]); a.r(11, 0, 11, 2, S[4])                 # emenda da faixa
    a.r(0, 26, 31, 26, F[3]); a.r(0, 27, 31, 30, F[1]); a.r(0, 31, 31, 31, F[0])
    for x in (0, 28):
        a.chapa(x, 4, x + 3, 25, F)
        a.rebite(x + 1, 6, S); a.rebite(x + 1, 22, S)
        a.px(x, 25, F[4]); a.px(x, 24, F[4])                         # quina gasta, onde se esbarra
    a.r(20, 26, 23, 26, F[4]); a.px(21, 27, F[3]); a.px(22, 27, F[2])   # lasca no rodape
    a.r(4, 4, 27, 4, I[0]); a.r(4, 5, 27, 5, I[3]); a.r(4, 25, 27, 25, I[0])
    return a


def base_side():
    """Relevo do modelo: colunas de 4 px nos lados e painel afundado entre as linhas 6 e 25."""
    a = carcaca()
    a.r(4, 6, 27, 6, I[4])
    a.r(7, 8, 24, 23, F[0]); a.r(7, 23, 24, 23, F[3]); a.r(24, 8, 24, 23, F[3]); a.r(8, 9, 23, 22, K[0])
    for y in (9, 14, 19):                                            # tres aletas grossas de ferro
        a.r(8, y, 23, y, F[4]); a.r(8, y + 1, 23, y + 1, F[1])
    for y in (11, 16):                                               # a energia no vao: clara no centro, some nas pontas
        for x0, x1, t in ((9, 22, 0), (10, 21, 1), (12, 19, 2), (14, 17, 3)):
            a.r(x0, y, x1, y + 2, V[t])
        a.r(14, y + 1, 17, y + 1, V[4])
        a.r(9, y + 2, 22, y + 2, V[0]); a.r(12, y + 2, 19, y + 2, V[1])
    a.r(9, 21, 22, 22, K[1])
    return a


def base_top():
    """Piso: tres placas com poucos ressaltos grandes e uma tampa de inspecao em indigo."""
    a = Arte(F[2])
    for bx, by in ((0, 0), (16, 0), (0, 16), (16, 16)):
        R = I if (bx, by) == (16, 16) else F
        a.chapa(bx, by, bx + 15, by + 15, R)
        a.r(bx, by, bx + 15, by, R[3])
        if R is I:                                                   # tampa: rebaixo, parafusos e puxador
            a.r(bx + 3, by + 3, bx + 12, by + 12, I[1]); a.r(bx + 3, by + 3, bx + 12, by + 3, I[0]); a.r(bx + 3, by + 12, bx + 12, by + 12, I[3])
            a.r(bx + 5, by + 7, bx + 10, by + 8, G[2]); a.r(bx + 5, by + 7, bx + 10, by + 7, G[3]); a.r(bx + 5, by + 9, bx + 10, by + 9, I[0])
            continue
        for x, y, deitado in ((3, 4, 1), (10, 3, 0), (4, 9, 0), (9, 11, 1)):
            w, h = (4, 2) if deitado else (2, 4)
            a.r(bx + x, by + y, bx + x + w - 1, by + y + h - 1, F[3])
            a.r(bx + x, by + y, bx + x + w - 1, by + y, F[4])
            a.r(bx + x, by + y + h, bx + x + w - 1, by + y + h, F[1])
    a.r(0, 13, 0, 15, F[4]); a.r(1, 15, 2, 15, F[2])                 # quina gasta
    return a


def cap_side():
    """Radiador: aletas de aco, tubo de cobre atravessando, tampa grossa em cima."""
    a = Arte(K[1])
    a.r(0, 0, 31, 0, I[4]); a.r(0, 1, 31, 3, I[2]); a.r(0, 3, 31, 3, I[1]); a.r(0, 4, 31, 4, I[0])
    for x in range(0, 32, 4):
        a.r(x, 5, x, 27, S[3]); a.r(x + 1, 5, x + 1, 27, S[1])
        a.px(x, 5, S[4]); a.px(x, 6, S[4])
        a.r(x, 23, x, 27, S[2]); a.r(x + 1, 23, x + 1, 27, S[0])
        a.r(x + 2, 5, x + 3, 6, K[0])
    for y in (10, 19):
        for k, t in enumerate((3, 2, 2, 1)):
            a.r(0, y + k, 31, y + k, C[t])
        a.r(0, y + 4, 31, y + 4, K[0])
        a.chapa(14, y - 1, 17, y + 4, F, 3)                          # abracadeira
        a.r(12, y, 13, y, C[4]); a.r(18, y, 19, y, C[4])             # brilho so ao lado dela
    a.r(0, 28, 31, 28, F[3]); a.r(0, 29, 31, 30, F[1]); a.r(0, 31, 31, 31, F[0])
    return a


def cap_top():
    """Relevo do modelo: moldura de 3 px, tres ripas e quatro fendas fundas. Nas fendas aparecem aletas e a serpentina quente."""
    a = Arte(I[2])
    a.r(0, 0, 31, 0, I[4]); a.r(0, 0, 0, 31, I[3]); a.r(0, 31, 31, 31, I[0]); a.r(31, 1, 31, 31, I[0])
    a.r(0, 0, 3, 0, S[3]); a.r(0, 0, 0, 2, S[3])                     # quina gasta
    for x0, x1 in ((7, 9), (15, 17), (22, 24)):                      # ripas de aco
        a.r(x0, 3, x1, 28, S[2]); a.r(x0, 3, x0, 28, S[4]); a.r(x1, 3, x1, 28, S[1])
        for y in (4, 26):
            a.r(x0 + 1, y, x0 + 1, y + 1, G[3]); a.px(x0 + 1, y + 1, G[1])
    for x0, x1 in ((3, 6), (10, 14), (18, 21), (25, 28)):
        a.r(x0, 3, x1, 28, K[0])
        for y in range(4, 28, 3):
            a.r(x0, y, x1, y, S[1]); a.r(x0, y + 1, x1, y + 1, K[2])
        for y in (9, 15, 21):                                        # a serpentina passa por baixo de tudo
            a.r(x0, y, x1, y, C[4]); a.r(x0, y + 1, x1, y + 1, C[2]); a.r(x0, y + 2, x1, y + 2, C[0])
    return a


def cap_bottom():
    """Escudo termico: quatro ladrilhos grandes de ceramica, cada um preso por um pino de aco."""
    a = Arte(W[0])
    for bx in (0, 16):
        for by in (0, 16):
            a.r(bx, by, bx + 14, by + 14, W[2])
            a.r(bx, by, bx + 14, by, W[4]); a.r(bx, by + 1, bx, by + 14, W[3])
            a.r(bx, by + 14, bx + 14, by + 14, W[1]); a.r(bx + 14, by + 1, bx + 14, by + 14, W[1])
            a.r(bx + 5, by + 5, bx + 9, by + 9, W[1]); a.r(bx + 5, by + 9, bx + 9, by + 9, W[3]); a.r(bx + 9, by + 5, bx + 9, by + 9, W[3])
            a.chapa(bx + 6, by + 6, bx + 8, by + 8, S)
    a.px(12, 1, W[0]); a.px(12, 2, W[0]); a.px(11, 3, W[1]); a.px(11, 4, W[1])   # uma trinca fina, um ladrilho so
    a.px(17, 29, W[1]); a.px(17, 28, W[1]); a.px(18, 29, W[1])                   # queimado no canto
    return a


def controller(on, k=0):
    """So aparece entre as linhas 4 e 26 e as colunas 4 e 27: em volta o modelo poe a moldura (textura da lateral)."""
    a = carcaca()
    a.chapa(4, 4, 27, 18, S)                                         # monitor
    a.vao(5, 5, 26, 17, S, K[1])
    if on:
        a.r(6, 6, 25, 16, K[2])
        for y in (8, 13):
            for x in range(7, 26, 3):
                a.px(x, y, V[0])
        onda = [0, 0, -1, -2, -4, -2, 0, 2, 4, 2, 1, 0, 0, -1, -3, -1, 1, 3, 1, 0]
        for x, o in enumerate(onda):                                 # o arco eletrico, da esquerda para a direita
            antes = onda[max(0, x - 1)]
            atras = (k * 20 // 8 - x) % 20
            for yy in range(10 + min(o, antes), 11 + max(o, antes)):
                a.px(6 + x, yy, V[4] if atras < 3 else V[3] if atras < 8 else V[2])
        a.r(6, 16, 25, 16, V[0])
        a.r(6, 16, 9 + (k if k < 5 else 8 - k) * 4, 16, V[3])        # barra de carga
    else:
        a.manchas([(8, 7, 5), (7, 8, 4), (6, 9, 3)], K[4])           # reflexo no vidro apagado
        a.r(23, 14, 24, 15, (196, 62, 66)); a.px(23, 14, (246, 128, 112))
    a.r(4, 19, 27, 19, F[0]); a.r(4, 20, 27, 20, F[4]); a.r(4, 21, 27, 27, F[1])   # mesa de comando
    for i, R in enumerate((Y, V, G)):
        x = 5 + i * 4
        a.r(x, 22, x + 2, 24, R[2] if on else R[1]); a.r(x, 22, x + 2, 22, R[4] if on else R[2]); a.r(x, 25, x + 2, 25, K[0])
    a.r(17, 23, 26, 23, K[0]); a.r(17, 24, 26, 24, F[3])             # alavanca no trilho
    x = 23 if on else 18
    a.chapa(x, 21, x + 2, 26, G)
    return a


def controller_side():
    """Lateral de servico: um cano grosso de cobre e a tampa com etiqueta e macaneta."""
    a = carcaca()
    a.r(5, 4, 5, 25, C[3]); a.r(6, 4, 7, 25, C[2]); a.r(8, 4, 8, 25, C[0])
    for y in (8, 19):
        a.chapa(4, y, 9, y + 2, S)
    a.chapa(11, 6, 26, 24, I)
    for y in (18, 21):
        a.r(13, y, 24, y + 1, K[0]); a.r(13, y + 2, 24, y + 2, I[3])
    a.r(13, 9, 19, 14, W[3]); a.r(13, 14, 19, 14, W[1])
    a.r(14, 10, 18, 11, V[1]); a.r(14, 13, 17, 13, W[0])
    a.chapa(22, 9, 23, 15, G)
    return a


def porta(R):
    """Relevo do modelo nas portas: miolo saltado de 16x16 (8 a 23) e um sulco de 4 px, que vira o colarinho da peca."""
    a = carcaca()
    a.r(4, 4, 27, 27, R[1])
    a.r(4, 4, 27, 4, R[0]); a.r(4, 4, 4, 27, R[0]); a.r(4, 27, 27, 27, R[3]); a.r(27, 5, 27, 27, R[2])
    a.r(7, 24, 24, 24, R[0]); a.r(24, 8, 24, 24, R[0])               # sombra do miolo no colarinho
    for x in (5, 25):
        for y in (5, 25):
            a.rebite(x, y, S)
    return a


def coolant_port():
    """Boca redonda de cobre, grossa, com o liquido gelado no fundo."""
    a = porta(C)
    a.chapa(8, 8, 23, 23, F)
    a.disco(8, C, 4.9)
    a.disco(4.9, K, plano=K[0])
    a.disco(4.2, Y, plano=Y[1], cy=16.8)
    a.r(13, 13, 18, 13, Y[2]); a.r(13, 14, 14, 15, Y[4]); a.px(15, 14, Y[3]); a.px(13, 16, Y[3])
    a.px(17, 17, Y[3]); a.px(16, 19, Y[2]); a.r(14, 20, 17, 20, Y[0])  # bolhas
    return a


def gas_port():
    """Valvula de gas: volante grosso de ouro sobre fundo escuro."""
    a = porta(F)
    a.chapa(8, 8, 23, 23, S)
    a.disco(7.6, K, plano=K[0])
    a.r(15, 10, 15, 21, G[3]); a.r(16, 10, 16, 21, G[1])
    a.r(10, 15, 21, 15, G[3]); a.r(10, 16, 21, 16, G[1])
    a.disco(7.6, G, 5.6)
    a.r(14, 14, 17, 17, V[2]); a.r(14, 17, 17, 17, V[0]); a.r(14, 14, 17, 14, V[3]); a.r(15, 15, 16, 16, V[4])
    return a


def energy_port():
    """Tomada: isolador de ceramica e um raio grande."""
    a = porta(W)
    a.chapa(8, 8, 23, 23, F)
    a.r(9, 9, 22, 22, K[0]); a.r(9, 22, 22, 22, F[3])
    raio = ["....####", "...####.", "..####..", ".####...", ".#######", "...####.", "..####..", "..###...", ".###....", ".##....."]
    for j, l in enumerate(raio):
        for i, c in enumerate(l):
            if c == "#":
                a.px(11 + i, 11 + j, V[2])
                if i == 0 or l[i - 1] != "#":
                    a.px(11 + i, 11 + j, V[4])
                elif i + 1 == len(l) or l[i + 1] != "#":
                    a.px(11 + i, 11 + j, V[1])
                elif l[i - 2] != "#":
                    a.px(11 + i, 11 + j, V[3])
    return a


def glass():
    a = Arte(I[2])
    a.r(0, 0, 31, 31, (206, 214, 255), 40)
    for i in range(N):                                               # caixilho fino, metade do antigo mais uma linha de luz
        a.px(i, 0, I[4]); a.px(0, i, I[3]); a.px(i, 31, I[0]); a.px(31, i, I[1])
    for x0, y0, sx, sy in ((1, 1, 1, 1), (30, 1, -1, 1), (1, 30, 1, -1), (30, 30, -1, -1)):
        for i in range(4):                                           # cantoneira de ouro em degrau
            for j in range(4 - i):
                a.px(x0 + sx * i, y0 + sy * j, G[3] if j == 3 - i else G[2] if sy > 0 else G[1])
    for x0, n, al in ((8, 9, 96), (11, 11, 60), (22, 6, 60)):        # tres reflexos curtos
        for k in range(n):
            x, y = x0 + n - k - 1, 5 + k + (9 if x0 == 22 else 0)
            a.px(x, y, (244, 240, 255), al); a.px(x + 1, y, (244, 240, 255), al)
    return a


def flange():
    a = Arte(C[2])
    a.chapa(0, 0, 31, 31, C)
    a.r(3, 3, 28, 3, C[1]); a.r(3, 3, 3, 28, C[1]); a.r(3, 28, 28, 28, C[3]); a.r(28, 3, 28, 28, C[3])
    a.r(4, 15, 27, 15, C[1]); a.r(4, 16, 27, 16, C[3])               # emenda no meio
    for x, y in ((5, 5), (25, 5), (5, 25), (25, 25)):
        a.r(x - 1, y - 1, x + 2, y + 2, C[1])                        # cobre escurecido em volta do parafuso
        a.rebite(x, y, G)
    a.r(0, 28, 0, 31, C[4]); a.r(1, 31, 3, 31, C[3])                 # quina gasta
    return a


def insulator():
    """Aneis de ceramica empilhados: saia clara, sombra embaixo."""
    a = Arte(W[2])
    for y0 in range(0, N, 8):
        for k, c in enumerate((W[4], W[3], W[3], W[2], W[2], W[1], W[0], K[3])):
            a.r(0, y0 + k, 31, y0 + k, c)
        a.r(6, y0 + 1, 6 + 5, y0 + 1, W[4])                      # reflexo alinhado em todos os aneis
    return a


def tip():
    """Ponta de tungstenio: chapa usinada em faixas, com o canto queimado pelo arco."""
    a = Arte(S[2])
    a.chapa(0, 0, 31, 31, S)
    for y in (8, 16, 24):
        a.r(1, y, 30, y, S[1]); a.r(1, y + 1, 30, y + 1, S[3])
    for x0, y0, sx, sy in ((1, 1, 1, 1), (30, 1, -1, 1), (1, 30, 1, -1), (30, 30, -1, -1)):
        for i in range(6):
            for j in range(6 - i):
                a.px(x0 + sx * i, y0 + sy * j, V[1] if i + j < 2 else S[0] if i + j < 4 else S[1])
    return a


def main():
    fixas = {"ar_base_side": base_side, "ar_base_top": base_top, "ar_cap_side": cap_side, "ar_cap_top": cap_top, "ar_cap_bottom": cap_bottom,
             "ar_controller_off": lambda: controller(False), "ar_controller_side": controller_side, "ar_coolant_port": coolant_port,
             "ar_gas_port": gas_port, "ar_energy_port": energy_port, "ar_glass": glass, "ar_flange": flange, "ar_insulator": insulator, "ar_tip": tip}
    for nome, fn in fixas.items():
        fn().im.save(os.path.join(OUT, nome + ".png"))
    tira = Image.new("RGBA", (N, N * 8))                             # 8 quadros (ar_controller_on.png.mcmeta)
    for k in range(8):
        tira.paste(controller(True, k).im, (0, k * N))
    tira.save(os.path.join(OUT, "ar_controller_on.png"))
    print(len(fixas) + 1, "texturas ->", os.path.normpath(OUT))


if __name__ == "__main__":
    main()
