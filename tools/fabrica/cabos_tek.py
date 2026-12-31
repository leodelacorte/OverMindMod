"""Os tubos e cabos no tek com cor. Todos falam a mesma lingua: emenda = caixinha branca com faixa de cor e telinha; meio = presilha branca.
O que muda e o miolo, para dar para saber o que passa ali so de olhar:

  energia   dois cabos grossos com a corrente acesa no vao (a tinta diz o nivel)
  itens     calha amarela com vidro: o item viaja a vista
  fluidos   um cano verde-agua liso, com o liquido numa fresta
  rede      chicote de tres fios azuis
  fibra     dois fios finos de luz numa tira branca

Pecas, todas centradas em (8, 8): `reto` (z 0 a 16), `braco` (z 0 ate o no), `no` (emenda), `ponta` (encosta na maquina, z 0) e `puxa` (tira da maquina).
"""
from cor_tek import *

NIVEIS = {1: ("ffc9a0 f08a3c b8561f 7e3318 4f1e14", 2.6), 2: ("fff0a8 f2c53d b98a1f 7d571a 4e3317", 2.8), 3: ("d3e6ff 7fa8e0 4a6fb0 2f4a80 1e2f5c", 3.1), 4: ("c8ffd9 4fd68a 25a065 16704a 0f4a36", 3.4)}


def tinta(tons):
    P.update(zip("ABCDE", map(T.H, tons.split())))


# ---------------------------------------------------------------- a linguagem comum (nasceu no cabo de rede, o aprovado pelo usuario)
def liso(w, tom, meio=None):
    """Topo e fundo de um cabo: uma cor so (e um friso claro de um lado), sem listra atravessada."""
    t = np.full((16, w, 3), tuple(P[tom][:3]), np.uint8)
    if meio:
        t[:, 0] = tuple(P[meio][:3])
    return t


def presilha(z, x=3, y0=5.4, y1=10.8, l=1.6):
    """Presilha branca com uma luzinha em cima."""
    return [pb(8 - x, y0, z, 8 + x, y1, z + l, branca), cx(7.4, y1 - .1, z + .3, 8.6, y1 + .3, z + l - .3, "N")]


def caixinha(k, desenho):
    """Emenda: caixa branca, faixa da cor da familia em volta e a telinha com o simbolo do que passa ali."""
    b = [pb(8 - k, 8 - k, 8 - k, 8 + k, 8 + k, 8 + k, branca), pb(7.7 - k, 7, 7.7 - k, 8.3 + k, 9, 8.3 + k)]
    t = 8 + k
    b.append(cx(5.7, t - .1, 5.7, 10.3, t + .3, 10.3, "k"))
    lin = [l[::-1] for l in desenho.split()][::-1]                                 # de pe para quem olha do norte
    p = 4.2 / len(lin)
    for j, l in enumerate(lin):
        i = 0
        while i < len(l):
            n = i
            while n < len(l) and l[n] == l[i]:
                n += 1
            if l[i] != ".":
                b.append(cx(5.9 + i * p, t + .2, 5.9 + j * p, 5.9 + n * p, t + .5, 5.9 + (j + 1) * p, l[i]))
            i = n
    return b


def tomada(k=4):
    """Encosto na maquina: placa da cor da familia e corpo branco com duas luzinhas."""
    q = k - .8
    return [pb(8 - k, 8 - k, 0, 8 + k, 8 + k, 1.4), pb(8 - q, 8 - q, 1.4, 8 + q, 8 + q, 4.6, branca), cx(6, 7.9 + q, 2.2, 7, 8.4 + q, 3.2, "N"), cx(9, 7.9 + q, 2.2, 10, 8.4 + q, 3.2, "M")]


def energia(nivel=1):
    """Dois cabos grossos lado a lado e a corrente acesa no vao entre eles."""
    familia("energia")
    tinta(NIVEIS[nivel][0])
    def corpo(z0, z1):
        b = [cx(7.3, 6.6, z0, 8.7, 8.9, z1, "N")]
        for x in (4.9, 8.6):
            b += [cx(x, 6.4, z0, x + 2.5, 9.7, z1, "BCD", u=liso(3, "B", "A"), d=liso(3, "D"))]
        return b
    clipe = lambda z: presilha(z, 3.6, 5.6, 10.4)
    no = caixinha(3.5, "...NN ..NN. .NNNN ..NN. .NN.. .N...")
    return {"reto": corpo(0, 16) + clipe(7.2), "braco": corpo(0, 5) + clipe(1.2), "no": no, "ponta": tomada(4.2), "puxa": tomada(4.2)}


def itens():
    """Calha de vidro quadrada: fundo amarelo com o trilho aceso, vidro em volta. O item passa a vista."""
    familia("logistica")
    def vidro(z0, z1):
        f = {}
        for k in "ewu":
            t = np.zeros((8, 6, 4) if k == "u" else (6, 8, 4), np.uint8)
            t[:] = (165, 222, 240, 54)
            f[k] = t
        return [dict(a=(5, 6.2, z0), b=(11, 11, z1), f=f, rot=None)]
    def corpo(z0, z1):
        return [cx(4.8, 4.8, z0, 11.2, 6.2, z1, "BD"), cx(7.4, 6.1, z0, 8.6, 6.4, z1, "N"), cx(4.7, 10.5, z0, 5.5, 11.3, z1, "S"), cx(10.5, 10.5, z0, 11.3, 11.3, z1, "S")] + vidro(z0, z1)
    def arco(z, l=1.6):
        return [pb(4.2, 4.4, z, 5.4, 11.7, z + l, branca), pb(10.6, 4.4, z, 11.8, 11.7, z + l, branca), pb(5.4, 10.7, z, 10.6, 11.7, z + l, branca), cx(7.4, 11.6, z + .3, 8.6, 12, z + l - .3, "N")]
    no = caixinha(3.9, "NNNN N..N N..N NNNN")
    boca = tomada(4.6)
    puxa = tomada(4.6) + [pb(3.1, 7, .4, 12.9, 9, 1.2, branca)]
    return {"reto": corpo(0, 16) + arco(7.2), "braco": corpo(0, 4.4) + arco(1.2), "no": no, "ponta": boca, "puxa": puxa}


def fluidos():
    """Um cano so, liso, com o liquido a vista numa fresta de cada lado."""
    familia("quimica")
    def corpo(z0, z1):
        return [cx(5.6, 5.6, z0, 10.4, 10.4, z1, "ABCCD", u=liso(5, "B", "A"), d=liso(5, "D"))]
    agua = np.full((1, 4, 3), (70, 200, 240), np.uint8)
    fresta = lambda z0, z1: [cx(5.3, 7.2, z0, 10.7, 8.8, z1, "k", e=agua, w=agua), cx(7.2, 5.3, z0, 8.8, 10.7, z1, "k", u=agua.transpose(1, 0, 2), d=agua.transpose(1, 0, 2))]
    clipe = lambda z: presilha(z, 3.2, 4.8, 11.2)
    no = caixinha(3.6, "..M... ..MM.. .MMMM. MMNMMM MMMMMM .MMMM.")
    return {"reto": corpo(0, 16) + fresta(1.6, 5.8) + fresta(10.2, 14.4) + clipe(7.2), "braco": corpo(0, 5) + clipe(1.2), "no": no, "ponta": tomada(4.2), "puxa": tomada(4.2) + [pb(3.5, 7, .4, 12.5, 9, 1.2, branca)]}


# ---------------------------------------------------------------- rede e fibra
def rede():
    familia("eletronica")
    def fio(x, y, z0, z1, tons):
        return [cx(x - 1.05, y - 1.05, z0, x + 1.05, y + 1.05, z1, tons)]
    corpo = lambda z0, z1: fio(6.75, 7.1, z0, z1, "BCD") + fio(9.25, 7.1, z0, z1, "CDE") + fio(8, 9.2, z0, z1, "ABC")
    clipe = lambda z: [pb(5, 5.4, z, 11, 10.8, z + 1.6, branca), cx(7.4, 10.7, z + .3, 8.6, 11.1, z + 1.3, "N")]
    no = [pb(4.8, 4.8, 4.8, 11.2, 11.2, 11.2, branca), pb(4.5, 7, 4.5, 11.5, 9, 11.5), cx(6, 11.1, 6.2, 10, 11.5, 9.8, "k"), cx(6.7, 11.4, 7.2, 7.7, 11.8, 8.8, "N"), cx(8.4, 11.4, 7.2, 9.4, 11.8, 8.8, "M")]
    ponta = [pb(4, 4, 0, 12, 12, 1.4), pb(4.8, 4.8, 1.4, 11.2, 11.4, 4.6, branca), cx(5.8, 11.3, 2, 6.8, 11.8, 3, "N"), cx(9.2, 11.3, 2, 10.2, 11.8, 3, "M")]
    return {"reto": corpo(0, 16) + clipe(7.2), "braco": corpo(0, 5) + clipe(1.2), "no": no, "ponta": ponta, "puxa": ponta}


def fibra():
    """O mais fino de todos: dois fios de luz sobre uma tira branca."""
    familia("ciencia")
    tinta("ffd6de f58aa3 cf4f74 8a2f52 541d38")                                     # rosa: roxo e so da IA
    corpo = lambda z0, z1: [cx(6.2, 7, z0, 9.8, 7.8, z1, "ST"), cx(6.4, 7.7, z0, 7.4, 8.7, z1, "N"), cx(8.6, 7.7, z0, 9.6, 8.7, z1, "M")]
    clipe = lambda z: [pb(5.6, 6.4, z, 10.4, 9.3, z + 1.4), cx(7.5, 9.2, z + .3, 8.5, 9.5, z + 1.1, "S")]
    no = caixinha(2.8, ".NN. NMMN NMMN .NN.")
    return {"reto": corpo(0, 16) + clipe(7.3), "braco": corpo(0, 5.4) + clipe(1.4), "no": no, "ponta": tomada(3.2), "puxa": tomada(3.2)}


FAMILIAS_CABO = {"energy_cable": energia, "item_pipe": itens, "fluid_pipe": fluidos, "network_cable": rede, "fiber_optic_cable": fibra}
MAQUINAS = FAMILIAS_CABO
