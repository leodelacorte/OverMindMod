"""
Leva o estilo "oficina tek" do Reator de Arco (tools/reator_arco/pintar_blocos.py) para as outras quatro usinas.
Mesma estrutura de ferro e aco; cada familia troca a cor do painel e a cor da energia. Pecas proprias sao desenhadas aqui.
So troca os PNG (32x32, mesma UV). Rodar DEPOIS de era2/repintar_blocos.py.

Uso: python tools/usinas_tek/pintar_usinas.py
"""
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "reator_arco"))
import pintar_blocos as P  # noqa: E402

N, F, S, G, C, W, K = P.N, P.F, P.S, P.G, P.C, P.W, P.K
GELO = P.ramp("12384f", "1f6485", "2f8cae", "58b4cc", "9adcea")
GELO_LUZ = P.ramp("16506e", "2b8fb4", "58c8e4", "a4ecf8", "eafcff")
TIJOLO = P.ramp("3a1519", "6a2622", "9c3c2e", "c25a3e", "e88c62")
BRASA = P.ramp("6e2408", "b8480e", "f07c1e", "ffb648", "fff0b0")
VERDE = P.ramp("0f302c", "1c5046", "2f7462", "4c9a80", "86c8a8")
VERDE_LUZ = P.ramp("0d5a34", "169a54", "2ede7c", "8cffb4", "e4ffee")
GRAFITE = P.ramp("141a2e", "222d4c", "33446e", "4c6294", "7f98c4")
CIANO = P.ramp("0a4a5e", "1184a2", "22c6e2", "7eeaf8", "e2fdff")


def familia(painel, luz):
    """As funcoes do Reator leem I (painel) e V (energia) na hora de desenhar."""
    P.I, P.V = painel, luz


# ------------------------------------------------------------------ pecas que se repetem
def saida_itens():
    """Boca de saida: vao fundo com rampa de roletes."""
    a = P.porta(S)
    a.chapa(8, 8, 23, 23, F)
    a.r(9, 9, 22, 22, K[0])
    for i, y in enumerate((14, 17, 20)):
        x = 3 - i
        a.r(9 + x, y, 22 - x, y, S[3]); a.r(9 + x, y + 1, 22 - x, y + 1, S[1])
    a.r(10, 10, 21, 11, K[1]); a.r(13, 9, 18, 9, G[3])
    return a


def boca(R, liquido, saindo=False):
    """Boca redonda de cano; a seta em cima diz se entra ou sai."""
    a = P.porta(R)
    a.chapa(8, 8, 23, 23, F)
    a.disco(8, R, 4.9)
    a.disco(4.9, K, plano=K[0])
    a.disco(4.2, liquido, plano=liquido[1], cy=16.8)
    a.r(13, 13, 18, 13, liquido[2]); a.r(13, 14, 14, 15, liquido[4]); a.r(14, 20, 17, 20, liquido[0])
    for k in range(3):                                               # seta na borda de cima
        y = 3 - k if saindo else 1 + k
        a.r(15 - k, y, 16 + k, y, G[3])
    return a


def energia_saida():
    """A tomada de sempre, com a seta de saida na borda de cima."""
    a = P.energy_port()
    for k in range(3):
        a.r(15 - k, 3 - k, 16 + k, 3 - k, G[3])
    return a


def grade():
    """Grelha de ferro: barras largas sobre vao escuro, moldura na cor da familia."""
    a = P.Arte(P.I[2])
    a.chapa(0, 0, 31, 31, P.I)
    a.vao(4, 4, 27, 27, F)
    for x in (7, 13, 19):
        a.r(x, 6, x + 2, 25, F[2]); a.r(x, 6, x, 25, F[4]); a.r(x + 2, 6, x + 2, 25, F[1])
    a.r(5, 15, 26, 16, F[3]); a.r(5, 17, 26, 17, F[0])
    for x, y in ((1, 1), (29, 1), (1, 29), (29, 29)):
        a.rebite(x, y, S)
    return a


def barras(R, deitado=False, travessa=S):
    """Feixe de eletrodos presos por uma travessa."""
    a = P.Arte(K[1])
    for x in range(2, 30, 6):
        a.r(x, 0, x, 31, R[3]); a.r(x + 1, 0, x + 2, 31, R[2]); a.r(x + 3, 0, x + 3, 31, R[0])
        a.r(x + 1, 3, x + 1, 9, R[4])
    a.chapa(0, 13, 31, 18, travessa)
    for x in range(3, 30, 6):
        a.rebite(x, 15, G)
    if deitado:
        a.im = a.im.rotate(90); a.p = a.im.load()
    return a


def bobina(R):
    """Enrolamento: voltas com volume, uma faixa de luz no meio."""
    a = P.Arte(R[1])
    for y in range(0, N, 4):
        a.r(0, y, 31, y, R[4]); a.r(0, y + 1, 31, y + 1, R[3]); a.r(0, y + 2, 31, y + 2, R[1]); a.r(0, y + 3, 31, y + 3, R[0])
    for x in (5, 26):
        a.chapa(x - 2, 0, x + 1, 31, F)
    return a


def lisa(R):
    """Metal de rotor: chapa usinada em tres faixas."""
    a = P.Arte(R[2])
    a.chapa(0, 0, 31, 31, R)
    for y in (10, 21):
        a.r(1, y, 30, y, R[1]); a.r(1, y + 1, 30, y + 1, R[3])
    a.r(4, 3, 4, 8, R[4]); a.r(5, 3, 5, 6, R[4]); a.r(24, 13, 24, 19, R[3])
    return a


def moega(topo):
    """Alimentador: funil em degraus com o material no fundo."""
    a = P.Arte(P.I[2])
    a.chapa(0, 0, 31, 31, P.I)
    if topo:
        for k, c in enumerate((S[3], S[2], S[1], F[1])):
            a.r(3 + k * 3, 3 + k * 3, 28 - k * 3, 28 - k * 3, c)
        a.r(13, 13, 18, 18, K[0]); a.r(14, 15, 17, 17, P.V[1]); a.r(14, 15, 17, 15, P.V[3])
    else:
        for k in range(10):
            a.r(3 + k // 2, 4 + k, 28 - k // 2, 4 + k, S[3] if k < 2 else S[2])
            a.r(3 + k // 2, 4 + k, 4 + k // 2, 4 + k, S[4])
        a.chapa(9, 14, 22, 27, F)
        a.vao(11, 17, 20, 25, F)
        a.r(13, 20, 18, 23, G[2]); a.r(13, 20, 18, 20, G[4])
    return a


def chamines():
    """Duas bocas de escape."""
    a = P.base_top()
    for cx in (9, 23):
        a.disco(6.6, S, 4.0, cx=cx)
        a.disco(4.0, K, plano=K[0], cx=cx)
        a.disco(2.2, P.V, plano=P.V[0], cx=cx, cy=17)
    return a


def eletrodo():
    """Placa de cobre gasta pelo banho: bordas verdes."""
    a = P.Arte(C[2])
    a.chapa(0, 0, 31, 31, C)
    for x, y, n in ((3, 3, 9), (3, 4, 7), (3, 5, 4), (20, 25, 8), (23, 24, 5), (26, 23, 2)):
        a.r(x, y, x + n - 1, y, VERDE[3])
    for y in (10, 16, 22):
        a.r(5, y, 26, y, C[1]); a.r(5, y + 1, 26, y + 1, C[3])
    for x, y in ((2, 27), (27, 2)):
        a.rebite(x, y, S)
    return a


def camara():
    """Camara de colisao: aneis de aco e o feixe no centro."""
    a = P.Arte(P.I[2])
    a.chapa(0, 0, 31, 31, P.I)
    a.disco(13, S, 9)
    a.disco(9, K, plano=K[0])
    a.disco(7, P.V, 5.6)
    a.disco(2.6, P.V, plano=P.V[3])
    a.r(15, 15, 16, 16, P.V[4])
    for x, y in ((2, 2), (28, 2), (2, 28), (28, 28)):
        a.rebite(x, y, G)
    return a


def anel_magnetico():
    """Ima visto de cima: cobre enrolado em volta do tubo."""
    a = P.Arte(P.I[2])
    a.chapa(0, 0, 31, 31, P.I)
    a.disco(13, C, 7)
    for k in range(16):
        g = math.radians(k * 22.5)
        for r in range(8, 13):
            a.px(int(16 + math.cos(g) * r), int(16 + math.sin(g) * r), C[0])
    a.disco(7, S, 5)
    a.disco(5, P.V, plano=P.V[2])
    a.disco(2.5, P.V, plano=P.V[4])
    return a


def nucleo_topo():
    a = P.Arte(P.I[2])
    a.chapa(0, 0, 31, 31, P.I)
    a.disco(12, C, 7)
    a.disco(7, S)
    a.r(10, 14, 21, 17, F[1]); a.r(10, 14, 21, 14, F[3]); a.r(12, 15, 19, 16, G[3])
    return a


def emissores(on, k=0):
    """Nove cristais emissores; ligados, o brilho corre na diagonal."""
    a = P.Arte(F[2])
    a.chapa(0, 0, 31, 31, F)
    for i in range(3):
        for j in range(3):
            x, y = 4 + i * 9, 4 + j * 9
            a.chapa(x, y, x + 5, y + 5, G)
            t = (i + j - k) % 4 if on else 3
            c = (P.V[4], P.V[3], P.V[2], P.V[1])[t] if on else K[3]
            a.r(x + 2, y + 2, x + 3, y + 3, c)
    return a


def cristais():
    """Pilha de cristais: losangos facetados."""
    a = P.Arte(P.I[0])
    for cx, cy, r in ((7, 7, 7), (22, 5, 6), (16, 17, 9), (3, 22, 6), (28, 20, 7), (10, 28, 6), (24, 30, 6), (31, 5, 4)):
        for y in range(cy - r, cy + r + 1):
            for x in range(cx - r, cx + r + 1):
                dx, dy = x - cx, y - cy
                if abs(dx) * 1.3 + abs(dy) <= r:
                    a.px(x % N, y % N, P.V[3] if dx < 0 and dy < 0 else P.V[2] if dx < 0 else P.V[1] if dy < 0 else P.V[0])
        a.r(max(0, cx - 1), max(0, cy - r + 2), max(0, cx - 1), max(0, cy - 1), P.V[4])
    return a


def tira(fn):
    im = Image.new("RGBA", (N, N * 8))
    for k in range(8):
        im.paste(fn(k).im, (0, k * N))
    return im


def pintar():
    out = {}

    def usina(pre):
        out[pre + "_controller_off"] = P.controller(False).im
        out[pre + "_controller_on"] = tira(lambda k: P.controller(True, k))
        out[pre + "_controller_side"] = P.controller_side().im
        out[pre + "_glass"] = P.glass().im

    def fixa(nome, arte):
        out[nome] = arte.im

    familia(GELO, GELO_LUZ)
    usina("cr")
    for nome, arte in (("base_side", P.base_side()), ("base_top", P.base_top()), ("cap_side", P.cap_side()), ("cap_top", P.cap_top()),
                       ("cap_bottom", P.cap_bottom()), ("energy_port", P.energy_port()), ("fluid_in", boca(C, GELO_LUZ)),
                       ("item_out", saida_itens()), ("core_top", nucleo_topo()), ("core_bottom", emissores(False)), ("pile", cristais())):
        fixa("cr_" + nome, arte)
    out["cr_core_bottom_on"] = tira(lambda k: emissores(True, k))

    familia(TIJOLO, BRASA)
    usina("sc")
    for nome, arte in (("compressor_side", P.base_side()), ("ceramic", grade()), ("radiator_side", P.cap_side()), ("radiator_top", P.cap_top()),
                       ("radiator_bottom", P.cap_bottom()), ("energy_port", P.energy_port()), ("fluid_port", boca(C, BRASA)),
                       ("rotor_brass", lisa(G)), ("rotor_gold", lisa(G)), ("rotor_steel", lisa(S)), ("rotor_coil", bobina(C))):
        fixa("sc_" + nome, arte)

    familia(VERDE, VERDE_LUZ)
    usina("ec")
    for nome, arte in (("tank_side", P.base_side()), ("tank_top", grade()), ("exhaust_side", P.cap_side()), ("exhaust_top", chamines()),
                       ("feeder_side", moega(False)), ("feeder_top", moega(True)), ("energy_port", P.energy_port()),
                       ("fluid_in", boca(C, VERDE_LUZ)), ("fluid_out", boca(S, GELO_LUZ, True)), ("plate", eletrodo()),
                       ("plate_bottom", P.cap_bottom()), ("rack_side", barras(C)), ("rack_top", barras(C, True)), ("rack_bottom", barras(C, False, F))):
        fixa("ec_" + nome, arte)

    familia(GRAFITE, CIANO)
    usina("ac")
    for nome, arte in (("casing_side", P.base_side()), ("casing_top", P.base_top()), ("chamber", camara()), ("coolant_port", boca(C, CIANO)),
                       ("energy_in", P.energy_port()), ("energy_out", energia_saida()), ("item_port", saida_itens()),
                       ("magnet_side", bobina(C)), ("magnet_top", anel_magnetico())):
        fixa("ac_" + nome, arte)
    return out


def main():
    out = pintar()
    for nome, im in out.items():
        destino = os.path.join(P.OUT, nome + ".png")
        with Image.open(destino) as velho:                           # so troca o que ja existe, no mesmo tamanho
            assert velho.size == im.size, (nome, velho.size, im.size)
        im.save(destino)
    print(len(out), "texturas ->", os.path.normpath(P.OUT))


if __name__ == "__main__":
    main()
