"""Quarto lote no estilo tek: maquinas avancadas, estacao da farm e bancada de engenharia.

Os eixos e as alturas dos liquidos sao os mesmos do MachineRenderers.  Uso: python tools/fabrica/lote4_tek.py"""
import os

from lote1_tek import VISTA
from lote2_tek import LISA, TAMPA, cilx, cily, encolher, mover
from lote3_tek import colunas, fio, tira
from tek import *

VENT = lambda q, t: "5" if q > .85 else "g"


def vidro(x0, y0, z0, x1, y1, z1):
    """Quatro paredes de vidro: quase nada no meio, um brilho na quina."""
    e = cx(x0, y0, z0, x1, y1, z1, "y", u=None, d=None)
    for k, t in e["f"].items():
        h, w = t.shape[:2]
        a = np.full((h, w), 26, np.uint8)
        a[:, 0] = a[:, -1] = 90
        a[0] = a[-1] = 90
        for i in range(min(h, w) - 2):
            a[h - 2 - i, 1 + i] = 70
        e["f"][k] = np.dstack([np.full((h, w, 3), (190, 235, 255), np.uint8), a])
    return [e]


def liquido(x0, y0, z0, x1, y1, z1):
    """Branco: o renderer pinta com a cor do que esta dentro."""
    g = lambda w, h: arte("\n".join("".join("z" if (x * 3 + y * 5) % 11 < 2 else "y" for x in range(max(1, round(w)))) for y in range(max(1, round(h)))))
    lado, topo = g(x1 - x0, y1 - y0), g(x1 - x0, z1 - z0)
    return [cx(x0, y0, z0, x1, y1, z1, lado, u=topo, d=topo)]


def filete(y, x0=3, x1=13):
    """Linha de luz nos quatro lados de um corpo baixo, onde a do painel nao cabe."""
    n = round(x1 - x0)
    t = np.concatenate([arte("g" * n), fio(n), arte("g" * n)])
    out = []
    for p in (-.12, 15.62):
        out += [cx(x0, y, p, x1, y + 1.8, p + .5, "g", n=t, s=t), cx(p, y, x0, p + .5, y + 1.8, x1, "g", e=t, w=t)]
    return out


def mineradora():
    """Vazada embaixo: o feixe desce pelo meio. Lente de y 4,6 a 10,4; aro de y 6,2 a 9."""
    b = [cx(0, 0, 0, 16, 2, 3, "543", u="65"), cx(0, 0, 13, 16, 2, 16, "543", u="65"), cx(0, 0, 3, 3, 2, 13, "543", u="65"), cx(13, 0, 3, 16, 2, 13, "543", u="65")]
    for x in (.2, 13):
        for z in (.2, 13):
            b += [cx(x, 2, z, x + 2.8, 12, z + 2.8, "654"), cx(x + .5, 3.4, z + .5, x + 2.3, 10.6, z + 2.3, "o")]
    for x in (1.15, 13.95):
        for z in (.05, 15.65):
            b.append(cx(x, 3, z, x + .9, 11, z + .3, fio(8).transpose(1, 0, 2)))
    b += carcaca(0, 11, 0, 16, 17, 16)
    b += cily(8, 8, 10.4, 11.4, 4, LISA, "654") + cily(8, 8, 17, 18.6, 5.4, LISA, "654") + cily(8, 8, 18.6, 19.4, 4.4, lambda q, t: "N" if .5 < q < .8 else "g", "M") + cily(8, 8, 18.6, 20.6, 1.8, LISA, "65")
    lente = [cx(6.4, 6.4, 6.4, 9.6, 10.4, 9.6, "654", rot=("y", 45)), cx(6.9, 4.6, 6.9, 9.1, 6.6, 9.1, "MN", d="N", rot=("y", 45)), cx(6.2, 7.6, 6.2, 9.8, 8.4, 9.8, "N", rot=("y", 45))]
    aro = virar(anel(0, 0, 4, 5.2, -.8, .8, "6\n5", "654"), "y", (0, 0, 0), (8, 7.6, 8))
    for x, z in ((12.5, 8), (3.5, 8), (8, 12.5), (8, 3.5)):
        aro += [cx(x - .8, 6.2, z - .8, x + .8, 9, z + .8, "65"), cx(x - .5, 5.6, z - .5, x + .5, 6.3, z + .5, "N")]
    return {"fixo": b, "aro": aro, "lente": lente}


def sintetizador():
    """Camara aberta: o molde flutua em y 7,9 entre dois emissores e o aro varre ele."""
    b = carcaca(0, 0, 0, 16, 4, 16, topo=painel(16, 16, miolo="g")) + colunas(.6, .6, 15.4, 15.4, 4, 12, 1.8) + filete(1.1) + filete(12.9)
    b += cily(8, 8, 4, 4.7, 3.6, lambda q, t: "5" if q > .8 else "N" if q < .5 else "M" if q < .65 else "g", "65")
    b += carcaca(0, 11.6, 0, 16, 16, 16) + cily(8, 8, 10.9, 11.6, 3.6, lambda q, t: "5" if q > .8 else "N" if q < .5 else "g", "65")
    b += cily(8, 8, 16, 17.4, 5, LISA, "654") + cily(8, 8, 17.4, 18.2, 3.8, LISA, "N") + cily(8, 8, 18.2, 19.4, 2.6, TAMPA, "654")
    aro = virar(anel(0, 0, 4.2, 5.2, -.6, .6, "6\n5", "654") + anel(0, 0, 3.8, 4.25, -.3, .3, "N", "N"), "y", (0, 0, 0), (8, 7.9, 8))
    return {"fixo": b, "aro": aro}


def tanques(topo):
    """Corpo das duas quimicas: dois tanques de vidro (liquido de y 4 a 12) vistos dos quatro lados."""
    b = carcaca(0, 0, 0, 16, 4, 16) + colunas(.4, .4, 15.6, 15.6, 4, 12, 1.6) + filete(1.1) + filete(13.1, 5, 11)
    b += [cx(7.2, 4, 7, 8.8, 12, 9, "654"), cx(7.6, 5, 6.9, 8.4, 11, 9.1, "N", n=tira(6)[:, 1:2], s=tira(6)[:, 1:2])]
    for x in (4.4, 11.6):
        for y in (4, 11.4):
            b.append(cx(x - 2.7, y, 5.3, x + 2.7, y + .6, 10.7, "65"))
    b += carcaca(0, 12, 0, 16, 16, 16) + topo
    v = vidro(1.9, 4.4, 5.5, 6.9, 11.6, 10.5) + vidro(9.1, 4.4, 5.5, 14.1, 11.6, 10.5)
    return {"fixo": b, "vidro": v, "liq_a": liquido(9.5, 4, 5.9, 13.7, 12, 10.1), "liq_b": liquido(2.3, 4, 5.9, 6.5, 12, 10.1)}


def recicladora():
    t = []
    for x in (4.4, 11.6):                                                                       # um tubo leva de um tanque ao outro, passando pelo filtro
        t += cily(x, 8, 16, 17.2, 3, LISA, "654") + cily(x, 8, 17.2, 20.6, 1.5, LISA, "yxw")
    t += cilx(2.8, 13.2, 20.6, 8, 1.5, LISA, "yxwxxxxwxy") + cilx(6, 10, 20.6, 8, 2.5, LISA, "654") + cilx(7.4, 8.6, 20.6, 8, 2.65, LISA, "N")
    return tanques(t)


def criogenica():
    """Ventoinha grande em cima (gira em volta de 8, 8) e aletas dos lados."""
    t = virar(anel(0, 0, 5.4, 7, 0, 2.6, "66\n54", "654"), "y", (0, 0, 0), (8, 16, 8)) + cily(8, 8, 16, 16.3, 5.6, lambda q, t: "g", "g")
    t += [cx(2, 18, 7.6, 14, 18.5, 8.4, "5"), cx(7.6, 18, 2, 8.4, 18.5, 14, "5")]
    m = tanques(t)
    for z in range(5):
        for x in (-.35, 15.55):
            m["fixo"].append(cx(x, 12.6, 1.9 + z * 2.6, x + .8, 15.4, 3.7 + z * 2.6, "yxw"))
    pa = arte("yyxxw\nyxxww")
    m["helice"] = cily(8, 8, 16.4, 17.7, 1.4, TAMPA, "65") + [cx(3, 16.8, 7, 13, 17.2, 9, pa, rot=("y", 22.5), o=(8, 17, 8)), cx(7, 16.8, 3, 9, 17.2, 13, pa.transpose(1, 0, 2), rot=("y", 22.5), o=(8, 17, 8))]
    return m


def lixiviadora():
    """Tanque aberto: o acido sobe de y 3; as pas giram em volta de (8, 8) penduradas na ponte."""
    b = carcaca(0, 0, 0, 16, 3.4, 16, luz=False) + colunas(0, 0, 16, 16, 3.4, 14, 2.6)
    for a, q in (((2.6, 0), (13.4, 1.4)), ((2.6, 14.6), (13.4, 16)), ((0, 2.6), (1.4, 13.4)), ((14.6, 2.6), (16, 13.4))):
        b.append(cx(a[0], 3.4, a[1], q[0], 5.2, q[1], "54"))
        b.append(cx(a[0], 13.4, a[1], q[0], 15, q[1], "654"))
    for x in (1.1, 14):
        for z in (-.1, 15.8):
            b.append(cx(x, 4.4, z, x + .9, 13, z + .3, fio(9).transpose(1, 0, 2)))
    for z in (-.15, 15.75):
        b.append(cx(3.4, .9, z, 12.6, 2.5, z + .4, "gg", n=np.concatenate([arte("g" * 9), fio(9), arte("g" * 9)]), s=np.concatenate([arte("g" * 9), fio(9), arte("g" * 9)])))
    v = vidro(2.6, 5.2, .5, 13.4, 13.4, .9) + vidro(2.6, 5.2, 15.1, 13.4, 13.4, 15.5) + vidro(.5, 5.2, 2.6, .9, 13.4, 13.4) + vidro(15.1, 5.2, 2.6, 15.5, 13.4, 13.4)
    ponte = [cx(0, 15, 5.6, 16, 16.4, 10.4, "654", u="painel")] + cily(8, 8, 16.4, 19.4, 2.6, TAMPA, "654") + cily(8, 8, 17.2, 18, 2.75, LISA, "N")
    pa = cily(8, 8, 5, 15.2, .9, LISA, "yxw") + [cx(3.6, 5, 7.4, 12.4, 7.4, 8.6, "yxw"), cx(7.4, 9, 3.6, 8.6, 11.2, 12.4, "yxw")]
    return {"fixo": b, "vidro": v, "acido": liquido(1.5, 3, 1.5, 14.5, 13.6, 14.5), "pa": pa, "ponte": ponte}


def doca():
    """O drone pousa em y 11,5, nos quatro pinos."""
    b = carcaca(0, 0, 0, 16, 5.6, 16) + cily(8, 8, 5.6, 8, 4.6, LISA, "654") + filete(1.9)
    for x, z in ((1.6, 1.6), (12.8, 1.6), (1.6, 12.8), (12.8, 12.8)):
        b.append(cx(x, 5.6, z, x + 1.6, 8.4, z + 1.6, "yxw"))

    def alvo(q, t):
        return "6" if q > .9 else "g" if q > .76 else "M" if q > .7 else "N" if q > .6 else "g" if q > .34 else "M" if q > .26 else "h"
    b += cily(8, 8, 8, 9.6, 7.9, alvo, "654")
    for x, z in ((4.6, 4.6), (10.2, 4.6), (4.6, 10.2), (10.2, 10.2)):
        b += [cx(x, 9.6, z, x + 1.2, 11, z + 1.2, "65"), cx(x + .2, 11, z + .2, x + 1, 11.5, z + 1, "N")]
    return {"fixo": b}


def plataforma():
    """Baixinha (o jogador pisa em y 4). O renderer pinta o nucleo e o brilho com a cor do estado."""
    b = [cx(0, 0, 0, 16, 1.6, 16, "543", u=painel(16, 16, miolo="g"))]
    for x in (0, 12.6):
        for z in (0, 12.6):
            b += [cx(x, 1.6, z, x + 3.4, 2.8, z + 3.4, "65"), cx(x + 1, 2.8, z + 1, x + 2.4, 3.1, z + 2.4, "g")]
    b += cily(8, 8, 1.6, 2.5, 7, lambda q, t: "5" if q > .9 else "o" if q > .8 else "g", "654") + cily(8, 8, 2.5, 3.1, 3, VENT, "65")
    aro = virar(anel(0, 0, 4.4, 6.2, 0, 1, "66\n55", "654"), "y", (0, 0, 0), (8, 2.6, 8))
    brilho = []
    for x, z in ((2.4, 8), (13.6, 8), (8, 2.4), (8, 13.6)):
        w, p = (.5, 1.8) if z == 8 else (1.8, .5)
        brilho.append(cx(x - w, 3.5, z - p, x + w, 3.8, z + p, "z"))
    return {"fixo": b, "aro": aro, "brilho": brilho, "nucleo": cily(8, 8, 3.1, 3.5, 2.3, lambda q, t: "z" if q < .6 else "y", "z")}


MUDA = """
ggggggggggg
ggMggggMggg
gNNMggMNNgg
gNNNMgNNNgg
ggMNNNNNggg
ggggMNMgggg
gggggNggggg
gggggNggggg
ggLLMNMLLgg
ggggggggggg
"""


def estacao():
    """O cerebro da farm: tela com a muda, funil de sementes e a antena que fala com o portico."""
    b = carcaca(0, 0, 0, 16, 13, 16, luz=False)
    b += [cx(2.4, 2.6, -.1, 13.6, 11, .8, "5", n=np.concatenate([arte("5" * 11), arte(MUDA)[:, :11], arte("4" * 11)]))]
    for x, l in ((-.1, "w"), (15.6, "e")):
        b.append(cx(x, 3.6, 3, x + .5, 9.4, 13, "painel", **{l: "luz"}))
    b += [cx(4.4, 12.8, 5, 11.6, 15, 12, "65", u="escuro"), cx(3.4, 15, 4, 12.6, 16.6, 13, "654", u=arte("666666666\n6ggggggg4\n6gdcdcdg4\n6gcdcdcg4\n6gdcdcdg4\n6gcdcdcg4\n6gdcdcdg4\n6ggggggg4\n444444444"))]
    b += [cx(13, 13, 12.6, 14.2, 21, 13.8, "654"), cx(12.6, 21, 12.2, 14.6, 23, 14.2, "NM"), cx(11.4, 18, 12.8, 15.8, 18.8, 13.6, "65")]
    return {"fixo": b}


def farm_poste():
    b = [cx(3, 2, 5, 13, 5.4, 11, "painel", u="65")]
    for x in (3.4, 10.4):
        for z in (4, 12):
            b += cilx(x, x + 2.2, 2, z, 2, TAMPA, "4o4")
    b += [cx(6, 5.4, 6, 10, 24, 10, "654", n=tira(18), s=tira(18), e="painel", w="painel"), cx(4.6, 5, 5, 11.4, 7.4, 11, "65"), cx(4.4, 23, 4.4, 11.6, 30.4, 11.6, "luz", u="painel", d="escuro")]
    return b


def farm_viga():
    b = [cx(0, 24, 6, 16, 26, 10, "654", u="6"), cx(0, 29, 6.6, 16, 30.4, 9.4, "654"), cx(0, 24.7, 5.8, 16, 25.4, 10.2, "N")]
    for x in (0, 7, 14):
        b.append(cx(x, 26, 7, x + 2, 29, 9, "54"))
    return b + [cx(5.4, 22.2, 5.4, 10.6, 24, 10.6, "65", d="escuro"), cx(6.8, 19, 6.8, 9.2, 22.2, 9.2, "yxw")]


def farm_motor():
    b = carcaca(3, 14, 3, 13, 22.6, 13) + cily(8, 8, 22.6, 24, 4, LISA, "654") + cily(8, 8, 24, 25.2, 2.6, LISA, "N")
    return b + [cx(1, 16, 5, 3.2, 20, 11, "654", w="painel"), cx(12.8, 16, 5, 15, 20, 11, "654", e="painel")]


def farm_trilho():
    b = [cx(0, 0, z, 16, 1, z + 3, "43", u="5") for z in (1, 6.5, 12)]
    for x in (2.6, 10.6):
        b += [cx(x + .5, 1, 0, x + 2.3, 2.3, 16, "o"), cx(x, 2.3, 0, x + 2.8, 3.1, 16, "65", u=arte("\n".join(["6x5"] * 16)))]
    return b + [cx(6.6, .9, 0, 9.4, 1.4, 16, "g", u=arte("\n".join(["gLg", "gMg", "gNg", "gMg", "gLg", "ggg", "ggg", "ggg"] * 2)))]


def bancada():
    """Dois blocos (x 0..16 e -16..0): tampo com morsa, planta acesa e ferramentas penduradas no painel do fundo."""
    b = [cx(-16, 13, 0, 16, 15.6, 16, "6666666666666666\n5555555555555555\n4444444444444444", u=painel(32, 16)), cx(-15.6, 12.2, .4, 15.6, 13, 15.6, "3")]
    b += carcaca(2, 0, 1.4, 15.6, 12.4, 14.6, luz=False)                                                                       # gaveteiro
    for y in (1.8, 5, 8.2):
        b += [cx(4, y, .9, 13.6, y + 2.7, 2.2, "5oo4"), cx(7, y + 1, .5, 10.6, y + 1.7, 1, "yx")]
    for x in (-15.6, -2.4):
        for z in (.6, 13):
            b.append(cx(x, 0, z, x + 2.4, 12.4, z + 2.4, "654"))
    b += [cx(-14, 2.4, 2, -1, 3.8, 14, "54", u="painel"), cx(-15.2, 0, .2, -.4, .9, 15.8, "43")]                                 # prateleira com pecas
    b += cilx(-13, -9.4, 5.7, 8, 1.9, TAMPA, "yxw") + [cx(-7.6, 3.8, 4.4, -2.4, 7.4, 10.4, "painel", u="65"), cx(-7.7, 5, 4.3, -2.3, 5.8, 10.5, "M")]
    b += [cx(-15.6, 15.6, 14, 15.6, 25, 15.8, "654", n=painel(32, 9)), cx(-16, 25, 11.6, 16, 27, 16, "654"), cx(-14.6, 24.4, 11.9, 14.6, 25.1, 13, "N", d=fio(30))]
    for x, h, t in ((12, 6, "yxw"), (9.2, 4.6, "xw"), (6.6, 5.4, "yxw")):                                                       # chave, martelo e lima
        b += [cx(x - .45, 23 - h, 13.4, x + .45, 23, 14, t), cx(x - 1.2, 23 - h - .6, 13.3, x + 1.2, 23 - h + .9, 14, "xw")]
    b += [cx(-13, 17.4, 13.6, -3, 23, 14, "g", n=arte("6666666666\n6gggggggg4\n6gNNgMMMg4\n6gNNgLLgg4\n6gggggggg4\n4444444444"))]    # telinha com a medida
    b += [cx(8.6, 15.6, 2, 14.4, 16.6, 8, "54"), cx(9, 16.6, 5.8, 14, 19.4, 7.4, "yxw"), cx(9, 16.6, 2.6, 14, 19.4, 4.2, "yxw")] + [cx(11.1, 17.4, -.6, 11.9, 18.2, 2.6, "x"), cx(9.8, 17.5, -.9, 13.2, 18.1, -.4, "yxw")]
    planta = "6666666666666\n6ggggggggggg4\n6gMMMMMMMMMg4\n6gMgggMgggMg4\n6gMgNgMgNgMg4\n6gMgggMgggMg4\n6gMMMMMMMMMg4\n6gLggLggLggg4\n6ggggggggggg4\n4444444444444"
    b += [cx(-14, 15.6, 2.4, -1, 16.1, 12, "54", u=arte(planta)), cx(2.4, 15.6, 9.6, 6.4, 16.6, 12.6, "yxw"), cx(3.4, 15.6, 3.4, 4.6, 17.8, 4.6, "yx")]
    return {"fixo": b}


MAQUINAS = {"laser_quarry": mineradora, "matter_synthesizer": sintetizador, "acid_recycler": recicladora, "cryo_plant": criogenica, "leaching_vat": lixiviadora,
            "drone_dock": doca, "transport_pad": plataforma, "farm_station": estacao, "engineering_workbench": bancada}
PARADOS = {"farm_carro_poste": farm_poste, "farm_carro_viga": farm_viga, "farm_carro_motor": farm_motor, "farm_rail": farm_trilho}
ICONE = {"laser_quarry": .74, "matter_synthesizer": .8, "acid_recycler": .7, "cryo_plant": .82, "leaching_vat": .8, "drone_dock": .96, "transport_pad": 1, "farm_station": .68, "engineering_workbench": .5}
COR = {"acid_recycler": ("d9e26a", "8fe07a"), "cryo_plant": ("d8f6ff", "9fe8ff"), "leaching_vat": ("9ce05a",) * 2, "transport_pad": ("45d4ff",) * 2}


def tinge(pecas, cor):
    """No icone nao ha renderer: a cor do liquido vai pintada."""
    c = np.array(T.H(cor), float) / 255
    return [dict(e, f={k: (t * c).astype(np.uint8) for k, t in e["f"].items()}) for e in pecas]


def icone(nome, m):
    es = []
    for k, p in m.items():
        if k != "vidro":
            es += tinge(p, COR[nome][k == "liq_b"]) if k in ("liq_a", "liq_b", "acido", "nucleo", "brilho") else p
    return es


def main():
    atlas, tex = T.Atlas(512), "lote4_tek"
    modelo = lambda pecas, extra=None: T.modelo(pecas, extra, atlas, tex)

    def monta(estado, fazer):
        T.acende(estado)
        return fazer()

    def aceso(on, off):
        m, luz = modelo(off, {"parent": "minecraft:block/block"}), modelo(T.casca(on, off))
        for e in luz["elements"]:
            e["forge_data"] = {"block_light": 15, "sky_light": 15}
            for f in e["faces"].values():
                f.pop("tintindex", None)
        m["elements"] += luz["elements"]
        return m

    for nome, fazer in MAQUINAS.items():
        off, on = monta("off", fazer), monta("on", fazer)
        if nome == "engineering_workbench":                                                  # sem renderer: a luz vai no modelo, metade em cada bloco
            for lado, dx, dentro in (("left", 0, lambda c: c >= 0), ("right", 16, lambda c: c < 0)):
                a, z = zip(*[(p, q) for p, q in zip(corta(on["fixo"]), corta(off["fixo"])) if dentro(p["a"][0] + p["b"][0])])
                T.grava(f"models/block/{nome}_{lado}.json", aceso(mover(a, (dx, 0, 0)), mover(z, (dx, 0, 0))))
        else:
            for k, p in off.items():
                T.grava(f"models/block/{nome}{'' if k == 'fixo' else '_' + k}.json", modelo(p, {"parent": "minecraft:block/block"} if k == "fixo" else None))
            for estado in ("on", "erro"):
                for k, p in monta(estado, fazer).items():
                    luz = T.casca(p, off[k])
                    if luz:
                        T.grava(f"models/block/{nome}_{'luz' if k == 'fixo' else k}_{estado}.json", modelo(luz))
        T.acende("on")
        tudo = icone(nome, fazer())
        T.grava(f"models/item/{nome}.json", modelo(encolher(mover(tudo, (8, 0, 0)) if nome == "engineering_workbench" else tudo, ICONE[nome]), {"display": VISTA, "gui_light": "side"}))
    for nome, fazer in PARADOS.items():
        off, on = monta("off", fazer), monta("on", fazer)
        T.grava(f"models/block/{nome}.json", aceso(on, off))
    print("atlas usado ate a linha", atlas.y + atlas.alto)
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))


def corta(pecas):
    """Divide em x = 0 o que atravessa os dois blocos (so caixas sem giro)."""
    out = []
    for e in pecas:
        a, b = e["a"], e["b"]
        if a[0] >= 0 or b[0] <= 0:
            out.append(e)
            continue
        k = -a[0] / (b[0] - a[0])
        for lado in (0, 1):
            f = {}
            for n, t in e["f"].items():
                if (n, lado) in (("e", 0), ("w", 1)):
                    continue
                if n in "nsud":
                    w = t.shape[1]
                    c = round(w * (1 - k if n == "n" else k))                                # a face norte e vista ao contrario
                    t = t[:, :c] if (lado == 0) != (n == "n") else t[:, c:]
                f[n] = t
            out.append(dict(e, a=a if lado == 0 else (0, *a[1:]), b=(0, *b[1:]) if lado == 0 else b, f=f))
    return out


if __name__ == "__main__":
    main()
