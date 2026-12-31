"""Os tubos e cabos no tek com cor. Todos falam a mesma lingua: emenda = caixinha branca com faixa de cor e telinha; meio = presilha branca.
O que muda e o miolo, para dar para saber o que passa ali so de olhar:

  energia   dois cabos grossos com a corrente acesa no vao (a tinta diz o nivel)
  itens     calha amarela com vidro: o item viaja a vista
  fluidos   um cano verde-agua liso, com o liquido numa fresta
  rede      chicote de tres fios azuis
  fibra     dois fios finos de luz numa tira branca

Pecas, todas centradas em (8, 8): `no` (emenda), `fio`/`fundo` (cabo da frente, z 0, e o de tras, ate a emenda), `clipe`/`clipe_fundo` (as presilhas deles), `meio` (junta dois fios num trecho reto),
`ponta` (encosta na maquina, z 0) e `puxa` (tira da maquina).
Uso: python3 tools/fabrica/cabos_tek.py
"""
import itertools
import os

from cor_tek import *
from lote1_tek import VISTA

# a tinta de cada nivel: cobre, dourado, azul e verde (roxo e so da IA)
NIVEIS = {1: "ffc9a0 f08a3c b8561f 7e3318 4f1e14", 2: "fff0a8 f2c53d b98a1f 7d571a 4e3317", 3: "d3e6ff 7fa8e0 4a6fb0 2f4a80 1e2f5c", 4: "c8ffd9 4fd68a 25a065 16704a 0f4a36"}
FAIXAS = {2: NIVEIS[2], 3: NIVEIS[1], 4: NIVEIS[4]}                                # rede e fibra: o nivel 1 tem cor propria, e o azul ja e da rede


def tinta(tons):
    P.update(zip("ABCDE", map(T.H, tons.split())))


# ---------------------------------------------------------------- a linguagem comum (nasceu no cabo de rede, o aprovado pelo usuario)
def liso(w, tom, meio=None):
    """Topo e fundo de um cabo: uma cor so (e um friso claro de um lado), sem listra atravessada."""
    t = np.full((16, w, 3), tuple(P[tom][:3]), np.uint8)
    if meio:
        t[:, 0] = tuple(P[meio][:3])
    return t


def montar(s, corpo, clipe, no, ponta, puxa=None, vidro=None):
    """As pecas do jogo. s = onde o braco encontra a emenda. Trecho reto = fio + meio + fio, sem caixinha e com uma presilha so."""
    m = {"fio": corpo(0, s), "clipe": clipe(1.2), "fundo": corpo(16 - s, 16), "clipe_fundo": clipe(13.2), "meio": corpo(s, 16 - s) + clipe(7.2), "no": no, "ponta": ponta, "puxa": puxa or ponta}
    if vidro:
        m.update(vidro=vidro(0, s), vidro_fundo=vidro(16 - s, 16), vidro_meio=vidro(s, 16 - s))
    m["icone"] = no + corpo(0, 8) + corpo(8, 16) + clipe(1.2) + clipe(13.2) + (vidro(0, 16) if vidro else [])
    return m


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


def tomada(k=4, ate=4.6):
    """Encosto na maquina: placa da cor da familia e corpo branco com duas luzinhas."""
    q = k - .8
    return [pb(8 - k, 8 - k, 0, 8 + k, 8 + k, 1.4), pb(8 - q, 8 - q, 1.4, 8 + q, 8 + q, ate, branca), cx(6, 7.9 + q, 2.2, 7, 8.4 + q, 3.2, "N"), cx(9, 7.9 + q, 2.2, 10, 8.4 + q, 3.2, "M")]


def energia(nivel=1):
    """Dois cabos grossos lado a lado e a corrente acesa no vao entre eles."""
    familia("energia")
    tinta(NIVEIS[nivel])
    def corpo(z0, z1):
        b = [cx(7.3, 6.6, z0, 8.7, 8.9, z1, "N")]
        for x in (4.9, 8.6):
            b += [cx(x, 6.4, z0, x + 2.5, 9.7, z1, "BCD", u=liso(3, "B", "A"), d=liso(3, "D"))]
        return b
    clipe = lambda z: presilha(z, 3.6, 5.6, 10.4)
    no = caixinha(3.5, "...NN ..NN. .NNNN ..NN. .NN.. .N...")
    return montar(4.5, corpo, clipe, no, tomada(4.2))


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
    costas = np.array([[P[k][:3] for k in "DBCCBD"]] * 16, np.uint8)                  # em pe esta face fica a vista: com frisos, nao uma chapa lisa
    def corpo(z0, z1):
        return [cx(4.8, 4.8, z0, 11.2, 6.2, z1, "BD", u=liso(6, "B"), d=costas), cx(7.4, 6.1, z0, 8.6, 6.4, z1, "N"), cx(4.7, 10.5, z0, 5.5, 11.3, z1, "S"), cx(10.5, 10.5, z0, 11.3, 11.3, z1, "S")]
    def arco(z, l=1.6):
        return [pb(4.2, 4.4, z, 5.4, 11.7, z + l, branca), pb(10.6, 4.4, z, 11.8, 11.7, z + l, branca), pb(5.4, 10.7, z, 10.6, 11.7, z + l, branca), cx(7.4, 11.6, z + .3, 8.6, 12, z + l - .3, "N")]
    no = caixinha(3.9, "NNNN N..N N..N NNNN")
    return montar(4.1, corpo, arco, no, tomada(4.6), tomada(4.6) + [pb(3.1, 7, .4, 12.9, 9, 1.2, branca)], vidro)


def fluidos():
    """Um cano so, liso, com o liquido a vista numa fresta de cada lado."""
    familia("quimica")
    def corpo(z0, z1):
        return [cx(5.6, 5.6, z0, 10.4, 10.4, z1, "BCD", u=liso(5, "B", "A"), d=liso(5, "D"))]
    agua = np.full((1, 4, 3), (70, 200, 240), np.uint8)
    fresta = lambda z0, z1: [cx(5.3, 7.2, z0, 10.7, 8.8, z1, "k", e=agua, w=agua), cx(7.2, 5.3, z0, 8.8, 10.7, z1, "k", u=agua.transpose(1, 0, 2), d=agua.transpose(1, 0, 2))]
    clipe = lambda z: presilha(z, 3.2, 4.8, 11.2)
    no = caixinha(3.6, "..M... ..MM.. .MMMM. MMNMMM MMMMMM .MMMM.")
    cano = lambda z0, z1: corpo(z0, z1) + (fresta(1.6, z1) if z0 == 0 else fresta(z0, 14.4) if z1 == 16 else fresta(z0, 5.8) + fresta(10.2, z1))
    return montar(4.4, cano, clipe, no, tomada(4.2), tomada(4.2) + [pb(3.5, 7, .4, 12.5, 9, 1.2, branca)])


# ---------------------------------------------------------------- rede e fibra
def rede(nivel=1):
    """O aprovado pelo usuario: chicote de tres fios azuis. O nivel muda a faixa, a placa do encosto e o fio de cima."""
    familia("eletronica")
    azul = {k: P[k] for k in "ABCDE"}
    if nivel > 1:
        tinta(FAIXAS[nivel])
    faixa = {k: P[k] for k in "ABCDE"}
    def fio(x, y, z0, z1, tons, tinta_do_fio=azul):
        P.update(tinta_do_fio)
        b = [cx(x - 1.05, y - 1.05, z0, x + 1.05, y + 1.05, z1, tons, u=liso(2, tons[0]), d=liso(2, tons[-1]))]
        P.update(faixa)
        return b
    corpo = lambda z0, z1: fio(6.75, 7.1, z0, z1, "BCD") + fio(9.25, 7.1, z0, z1, "CDE") + fio(8, 9.2, z0, z1, "ABC", faixa)
    clipe = lambda z: [pb(5, 5.4, z, 11, 10.8, z + 1.6, branca), cx(7.4, 10.7, z + .3, 8.6, 11.1, z + 1.3, "N")]
    no = [pb(4.8, 4.8, 4.8, 11.2, 11.2, 11.2, branca), pb(4.5, 7, 4.5, 11.5, 9, 11.5), cx(6, 11.1, 6.2, 10, 11.5, 9.8, "k"), cx(6.7, 11.4, 7.2, 7.7, 11.8, 8.8, "N"), cx(8.4, 11.4, 7.2, 9.4, 11.8, 8.8, "M")]
    ponta = [pb(4, 4, 0, 12, 12, 1.4), pb(4.8, 4.8, 1.4, 11.2, 11.4, 4.8, branca), cx(5.8, 11.3, 2, 6.8, 11.8, 3, "N"), cx(9.2, 11.3, 2, 10.2, 11.8, 3, "M")]
    return montar(4.8, corpo, clipe, no, ponta)


def fibra(nivel=1):
    """O mais fino de todos: dois fios de luz sobre uma tira branca."""
    familia("ciencia")
    tinta("ffd6de f58aa3 cf4f74 8a2f52 541d38" if nivel == 1 else FAIXAS[nivel])     # rosa: roxo e so da IA
    corpo = lambda z0, z1: [cx(6.2, 7, z0, 9.8, 7.8, z1, "ST"), cx(6.4, 7.7, z0, 7.4, 8.7, z1, "N"), cx(8.6, 7.7, z0, 9.6, 8.7, z1, "M")]
    clipe = lambda z: [pb(5.6, 6.4, z, 10.4, 9.3, z + 1.4), cx(7.5, 9.2, z + .3, 8.5, 9.5, z + 1.1, "S")]
    no = caixinha(2.8, ".NN. NMMN NMMN .NN.")
    return montar(5.2, corpo, clipe, no, tomada(3.2, 5.2))


LADOS = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
OPOSTO = {"north": "south", "east": "west", "up": "down"}
OPOSTO.update({b: a for a, b in list(OPOSTO.items())})
# as duas metades de um eixo usam o mesmo giro (frente e fundo): girar a frente 180 graus trocaria as cores de lado no meio do cabo
METADE = {"north": ("fio", "clipe", "vidro", {}), "south": ("fundo", "clipe_fundo", "vidro_fundo", {}),
          "east": ("fio", "clipe", "vidro", {"y": 90}), "west": ("fundo", "clipe_fundo", "vidro_fundo", {"y": 90}),
          "up": ("fio", "clipe", "vidro", {"x": 270}), "down": ("fundo", "clipe_fundo", "vidro_fundo", {"x": 270})}
EIXOS = {"north": {}, "east": {"y": 90}, "up": {"x": 270}}


def modelo_cabo(pecas, atlas, acesa=True, extra=None, vidro=False):
    """Como T.modelo, mas o que e luz brilha sozinho (o cabo nao tem renderer para acender por cima)."""
    m = T.modelo(pecas, extra, atlas, "cabos_tek")
    luz = {tuple(P[k][:3]) for k in "NM"}
    if acesa:
        for q, e in zip(m["elements"], pecas):
            if all({tuple(c[:3]) for c in t.reshape(-1, t.shape[2])} <= luz for t in e["f"].values()):
                q["forge_data"] = {"block_light": 15, "sky_light": 15}
    if vidro:
        m["render_type"] = "minecraft:translucent"
    return m


def estado_cabo(nome, ativo):
    """Energia, rede e fibra: cada lado e none/cable/plug, e `straight` diz se o trecho e reto."""
    partes = []
    def poe(quando, peca, giro):
        for a, sufixo in ((("true", ""), ("false", "_off")) if ativo and peca not in ("fio", "fundo") else ((None, ""),)):
            partes.append({"when": {**quando, **({"active": a} if a else {})}, "apply": {"model": f"modtek:block/{nome}{peca and '_' + peca}{sufixo}", **giro}})
    poe({"straight": "false"}, "", {})
    for d, g in EIXOS.items():
        poe({"straight": "true", d: "cable|plug"}, "meio", g)
    for d, g in LADOS.items():
        fio, clipe, _, eixo = METADE[d]
        poe({d: "cable"}, fio, eixo)
        poe({d: "cable", "straight": "false"}, clipe, eixo)
        poe({d: "plug"}, "ponta", g)
    return {"multipart": partes}


def estado_tubo(nome, vidro):
    """Itens e fluidos: cada lado e none/normal/extract/locked. O bloco nao guarda se e reto, entao a conta e feita aqui."""
    sim, nao = "normal|extract", "none|locked"
    partes = []
    poe = lambda quando, peca, giro: partes.append({"when": quando, "apply": {"model": f"modtek:block/{nome}{peca and '_' + peca}", **giro}})
    cruza = [{a: sim, b: sim} for a, b in itertools.combinations(LADOS, 2) if b != OPOSTO[a]]
    solto = [{a: nao, b: nao, c: nao} for a in ("north", "south") for b in ("east", "west") for c in ("up", "down")]
    poe({"OR": cruza + solto}, "", {})
    for d, g in EIXOS.items():
        reto = {k: sim if k in (d, OPOSTO[d]) else nao for k in LADOS}
        poe(reto, "meio", g)
        if vidro:
            poe(reto, "vidro_meio", g)
    for d, g in LADOS.items():
        fio, clipe, copo, eixo = METADE[d]
        poe({d: "normal"}, fio, eixo)
        poe({"OR": [{d: "normal", OPOSTO[d]: nao}] + [{d: "normal", k: sim} for k in LADOS if k not in (d, OPOSTO[d])]}, clipe, eixo)
        poe({d: "extract"}, "ponta", g)
        if vidro:
            poe({d: "normal"}, copo, eixo)
    return {"multipart": partes}


def todos():
    """{bloco: (fazer, tipo)}"""
    r = {"item_pipe": (itens, "tubo"), "fluid_pipe": (fluidos, "tubo")}
    for nome, f in (("energy_cable", energia), ("network_cable", rede), ("fiber_optic_cable", fibra)):
        for n in (1, 2, 3, 4):
            r[nome + (f"_t{n}" if n > 1 else "")] = (lambda f=f, n=n: f(n), "rede" if f is rede else "cabo")
    return r


def main():
    atlas = T.Atlas(256)
    for nome, (fazer, tipo) in todos().items():
        for estado in ("on", "off") if tipo == "rede" else ("on",):
            T.acende(estado)
            m = fazer()
            if tipo == "tubo":
                m["ponta"] = m["puxa"]                                             # so quem puxa tem tomada: da para ver de onde o item sai
            fim = "" if estado == "on" else "_off"
            for k, p in m.items():
                if k in ("puxa", "icone") or fim and k in ("fio", "fundo"):
                    continue
                T.grava(f"models/block/{nome}{'' if k == 'no' else '_' + k}{fim}.json", modelo_cabo(p, atlas, not fim, vidro=k.startswith("vidro")))
            if not fim:
                T.grava(f"models/item/{nome}.json", modelo_cabo(m["icone"], atlas, True, {"display": VISTA, "gui_light": "side"}, nome == "item_pipe"))
        T.grava(f"blockstates/{nome}.json", estado_tubo(nome, nome == "item_pipe") if tipo == "tubo" else estado_cabo(nome, tipo == "rede"))
    T.acende("on")
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", "cabos_tek.png"))


if __name__ == "__main__":
    main()
