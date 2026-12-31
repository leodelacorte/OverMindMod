"""Quarto lote, no tek com cor (cor_tek.py): maquinas avancadas, estacao da farm e bancada de engenharia.

Os eixos e as alturas dos liquidos sao os mesmos do MachineRenderers.  Uso: python tools/fabrica/lote4_tek.py"""
import os

from cor_tek import *
from lote1_tek import VISTA
from lote3_tek import fio


def mineradora():
    """Vazada embaixo: o feixe desce pelo meio. Lente de y 4,6 a 10,4; aro de y 6,2 a 9."""
    familia("mina")
    b = []
    for x in (0, 12):
        for z in (0, 12):
            b += [pb(x, 0, z, x + 4, 2, z + 4, grafite), pb(x + .6, 2, z + .6, x + 3.4, 11, z + 3.4), pb(x + .2, 5.4, z + .2, x + 3.8, 6.8, z + 3.8, cinta)]
    for k in (.9, 13.1):
        b += [pb(4, .3, k, 12, 1.6, k + 2, grafite), pb(k, .3, 4, k + 2, 1.6, 12, grafite)]
    frente = np.concatenate([chapa(15, 1), arte("CCEEEEEEEEEEECD\nCCEkkkkkkkkkECD\nCCELMMNNNMMLECD\nDDEkkkkkkkkkEDE")])
    b += [pb(0, 10.6, 0, 16, 12.2, 16, cinta), pb(.6, 12.2, .6, 15.4, 17, 15.4, n=frente, s=frente), pb(.4, 17, .4, 15.6, 18.2, 15.6)]
    b += [pb(.3, 13, 4, .7, 16, 12, grade), pb(15.3, 13, 4, 15.7, 16, 12, grade)]
    for x in (-.1, 14):
        for z in (-.1, 14):
            b.append(pb(x, 12.2, z, x + 2.1, 17.4, z + 2.1, branca))
    b += cily(8, 8, 18.2, 19.6, 5.6, cor_lisa("Q"), "OQW")
    b += cily(8, 8, 19.6, 20.6, 4.8, lambda q, t: "S" if q > .8 else "k" if q > .66 else "M" if q > .5 else "N" if q > .36 else "k", "ST")
    b += cily(8, 8, 20.6, 22.4, 1.6, lambda q, t: "O" if q > .5 else "N", "OQW")
    lente = cily(8, 8, 9, 10.5, 2.6, cor_lisa("Q"), "OQW") + cily(8, 8, 6.4, 9, 1.9, cor_lisa("S"), "RST") + cily(8, 8, 4.6, 6.4, 1.3, cor_lisa("N"), "MNN")
    aro = anelh(8, 8, 3.6, 5, 6.9, 1.4, "RST")
    for x, z in ((12.3, 8), (3.7, 8), (8, 12.3), (8, 3.7)):
        aro += [pb(x - .9, 6.3, z - .9, x + .9, 8.9, z + .9, cinta), cx(x - .5, 5.7, z - .5, x + .5, 6.3, z + .5, "N")]
    return {"fixo": b, "aro": aro, "lente": lente}


def sintetizador():
    """Camara aberta: o molde flutua em y 7,9 entre dois emissores e o aro varre ele."""
    familia("ciencia")
    emissor = lambda q, t: "S" if q > .82 else "k" if q > .68 else "M" if q > .5 else "N"
    b = base() + cily(8, 8, 3.4, 4, 5.2, cor_lisa("Q"), "QW") + cily(8, 8, 4, 4.7, 3.8, emissor, "ST")
    for x in (.5, 13.3):
        for z in (.5, 13.3):
            b += [pb(x, 3.4, z, x + 2.2, 12.2, z + 2.2), pb(x - .3, 7.2, z - .3, x + 2.5, 8.6, z + 2.5, cinta)]
    tela = arte("AAAAAAAAAAAAAAA\nCBkkkkkkkkkkkCD\nCBkMNNkMkNMkkCD\nEEEEEEEEEEEEEEE")
    b += [pb(0, 12, 0, 16, 13, 16, cinta), pb(.4, 13, .4, 15.6, 16.6, 15.6, n=tela, s=tela)] + cily(8, 8, 11.3, 12, 3.8, emissor, "ST")
    b += cily(8, 8, 16.6, 17.6, 6, cor_lisa("Q"), "OQW") + cily(8, 8, 17.6, 18.9, 4.8, lambda q, t: "R" if q > .6 and -2.6 < t < -1.2 else "S", "RST")
    b += cily(8, 8, 18.9, 20, 3.2, cor_lisa("C"), "BCD") + cily(8, 8, 20, 22, 1.4, cor_lisa("N"), "MNN") + cily(8, 8, 22, 22.8, 1.8, cor_lisa("Q"), "OQ")
    aro = anelh(8, 8, 4.2, 5.4, 7.2, 1.4, "OQW") + anelh(8, 8, 3.8, 4.25, 7.6, .6, "NNN")
    for x, z in ((12.8, 8), (3.2, 8), (8, 12.8), (8, 3.2)):
        aro.append(pb(x - .9, 6.9, z - .9, x + .9, 8.9, z + .9))
    return {"fixo": b, "aro": aro}


def recicladora():
    """Dois tanques redondos (liquido de y 4 a 12) e o tubo laranja que passa pelo filtro. O fundo e a caixa das bombas."""
    familia("quimica")
    b, v = base(), []
    for x in (4.5, 11.5):
        v += tanque_vidro(x, 8.2, 3.1, 4, 12.8)
        b += anelh(x, 8.2, 2.6, 3.5, 3.4, 1.1) + anelh(x, 8.2, 2.95, 3.4, 8, .8) + cily(x, 8.2, 12.8, 13.9, 3.5, cor_lisa("Q"), "OQW") + domo(x, 8.2, 3, 13.9)
        b += cily(x, 8.2, 16.6, 18.6, 1.1, LISO5, "654")
    b += cilx(3.4, 12.6, 19.4, 8.2, 1.25, cor_lisa("W"), "OQW") + [pb(6.4, 17.8, 6.6, 9.6, 21, 9.8), pb(6.1, 18.8, 6.3, 9.9, 20, 10.1, cinta)]
    for x in (.3, 13.5):
        b += poste(x, 13.4, 3.4, 17)
    b += [pb(.3, 17, 13.4, 15.7, 18.6, 15.6), pb(2.4, 3.4, 13.1, 13.6, 9.6, 15.2, s=np.concatenate([chapa(11, 1), arte("CESSSEkkkkD\nCESVSECCCCD\nDESVSEkkkkD\nDESSSEDDDDD"), arte("E" * 11)])), pb(2.3, 9.6, 12.9, 13.7, 10.8, 15.4, cinta)]
    for x in (4.5, 11.5):
        b.append(pb(x - .8, 10.8, 13.6, x + .8, 17, 15, cinta))
    b += console(5.5, .8, -.3) + volante(1.9, 2.2, -.02) + volante(14.1, 2.2, -.02)
    return {"fixo": b, "vidro": v, "liq_a": tanque_liquido(11.5, 8.2, 2.7, 4, 12), "liq_b": tanque_liquido(4.5, 8.2, 2.7, 4, 12)}


def criogenica():
    """Torre de frio: ventoinha branca grande em cima (gira em volta de 8, 8) e os dois tanques embaixo."""
    familia("quimica")
    b, v = base(), []
    for x in (4.5, 11.5):
        v += tanque_vidro(x, 8, 2.9, 4, 12)
        b += anelh(x, 8, 2.4, 3.3, 3.4, 1.1) + anelh(x, 8, 2.75, 3.2, 7.6, .8)
    for x in (.3, 13.5):
        b += poste(x, 13.3, 3.4, 12.2) + poste(x, .5, 3.4, 12.2)
    b += [pb(0, 12, 0, 16, 12.8, 16, cinta), pb(.3, 12.8, .3, 15.7, 15.6, 15.7)]
    for z in range(5):
        for x in (-.2, 15.4):
            b.append(pb(x, 13.2, 2.2 + z * 2.5, x + .8, 15.2, 3.8 + z * 2.5, branca))
    b += anelh(8, 8, 5.6, 7.4, 15.6, 3, "RST") + anelh(8, 8, 5.5, 7.6, 18.4, .7) + cily(8, 8, 15.6, 15.9, 5.8, cor_lisa("g"), "g")
    b += [cx(2, 18.2, 7.6, 14, 18.7, 8.4, "5"), cx(7.6, 18.25, 2, 8.4, 18.75, 14, "5")]
    pa = arte("RRSTU\nRSSTU")
    h = cily(8, 8, 16, 18, 1.5, lambda q, t: "N" if q < .6 else "Q", "QW")
    h += [cx(2.8, 16.6, 6.9, 13.2, 17, 9.1, pa, rot=("y", 22.5), o=(8, 17, 8)), cx(6.9, 16.65, 2.8, 9.1, 17.05, 13.2, pa.transpose(1, 0, 2), rot=("y", 22.5), o=(8, 17, 8))]
    return {"fixo": b + console(5.5, .8, -.3), "vidro": v, "liq_a": tanque_liquido(11.5, 8, 2.5, 4, 12), "liq_b": tanque_liquido(4.5, 8, 2.5, 4, 12), "helice": h}


def lixiviadora():
    """Um tanque redondo so, enorme: o acido sobe de y 3 e as pas giram em volta de (8, 8) penduradas na ponte."""
    familia("quimica")
    b = base(3) + anelh(8, 8, 6, 7.4, 3, 1.4) + anelh(8, 8, 6.7, 7.2, 8.2, 1) + anelh(8, 8, 6, 7.5, 13, 1.6, "RST")
    for x in (-.02, 13.4):
        b += [pb(x, 3, 6.6, x + 2.62, 15.4, 9.4), pb(x - .3, 8, 6.3, x + 2.92, 9.6, 9.7, cinta)]
    ponte = [pb(0, 15.2, 5.8, 16, 17, 10.2), pb(4.6, 15, 5.2, 11.4, 17.2, 10.8, branca)] + cily(8, 8, 17.2, 18.6, 3, cor_lisa("Q"), "OQW") + cily(8, 8, 18.6, 21, 2.4, LISO5, "5oi")
    ponte += cily(8, 8, 21, 21.8, 1.8, lambda q, t: "N" if q < .55 else "Q", "OQ")
    pa = cily(8, 8, 4.4, 15, .8, LISO5, "yxw") + [cx(3.6, 5, 7.4, 12.4, 7.4, 8.6, "OQW"), cx(7.4, 9.4, 3.6, 8.6, 11.6, 12.4, "OQW")]
    return {"fixo": b + console(5.5, .6, -.3), "vidro": tanque_vidro(8, 8, 6.8, 3.4, 13.4), "acido": tanque_liquido(8, 8, 6.3, 3, 13.2), "pa": pa, "ponte": ponte}


ZEBRA = lambda w, h: arte("\n".join("".join("BBkk"[x % 4] for x in range(max(1, round(w)))) for y in range(max(1, round(h)))))


def doca():
    """O drone pousa em y 11,5, nos quatro pinos."""
    familia("logistica")
    b = [pb(0, 0, 0, 16, 2, 16, grafite), pb(.4, 2, .4, 15.6, 5.4, 15.6), pb(3.4, 2.6, .1, 12.6, 4.8, .5, ZEBRA), pb(3.4, 2.6, 15.5, 12.6, 4.8, 15.9, ZEBRA)]
    for x in (0, 13.4):
        for z in (0, 13.4):
            b.append(pb(x - .1, 1.6, z - .1, x + 2.7, 6.2, z + 2.7, branca))
    alvo = lambda q, t: "S" if q > .88 else "T" if q > .82 else "i" if q > .72 else "M" if q > .66 else "N" if q > .56 else "h" if q > .36 else "Q" if q > .3 else "N" if abs(math.sin(2 * t)) < .45 else "h"
    b += cily(8, 8, 5.4, 7.6, 5, LISO5, "5oi") + cily(8, 8, 7.6, 9.6, 7.9, alvo, "RST")
    for x, z in ((4.6, 4.6), (10.2, 4.6), (4.6, 10.2), (10.2, 10.2)):
        b += [cx(x, 9.6, z, x + 1.2, 11, z + 1.2, "BCD"), cx(x + .2, 11, z + .2, x + 1, 11.5, z + 1, "N")]
    return {"fixo": b}


def plataforma():
    """Baixinha (o jogador pisa em y 4). O renderer pinta o nucleo e o brilho com a cor do estado."""
    familia("logistica")
    b = [pb(0, 0, 0, 16, 1.7, 16, grafite)]
    for x in (0, 12.4):
        for z in (0, 12.4):
            b += [pb(x - .02, -.02, z - .02, x + 3.62, 2.7, z + 3.62), cx(x + 1.2, 2.7, z + 1.2, x + 2.4, 3, z + 2.4, "R")]
    for z in (.02, 14.4):
        b += [pb(3.6, 1.7, z, 12.4, 2, z + 1.6, ZEBRA), pb(z, 1.7, 3.6, z + 1.6, 2, 12.4, ZEBRA)]
    b += cily(8, 8, 1.7, 2.5, 7, lambda q, t: "S" if q > .88 else "T" if q > .8 else "h", "RST") + cily(8, 8, 2.5, 3.1, 3, LISO5, "65")
    aro = anelh(8, 8, 4.3, 6, 2.6, 1, "BCD")
    brilho = []
    for x, z in ((2.9, 8), (13.1, 8), (8, 2.9), (8, 13.1)):
        w, p = (.5, 1.8) if z == 8 else (1.8, .5)
        brilho.append(cx(x - w, 3.5, z - p, x + w, 3.8, z + p, "z"))
    return {"fixo": b, "aro": aro, "brilho": brilho, "nucleo": cily(8, 8, 3.1, 3.5, 2.3, lambda q, t: "z" if q < .6 else "y", "z")}


def estacao():
    """O cerebro da farm: estufa com a muda dentro, tela na frente e a antena que fala com o portico."""
    familia("farm")
    b = base() + [pb(1, 3.4, 2, 15, 11.4, 15), pb(.6, 11.4, 1.6, 15.4, 12.6, 15.4, cinta), pb(.4, 12.6, 1.2, 15.6, 14, 15.8)]
    for x in (0, 13.8):
        for z in (1.2, 13.6):
            b.append(pb(x, 3, z - .1 if z < 5 else z + .1, x + 2.2, 14.6, z + 2.1 if z < 5 else z + 2.3, branca))
    b.append(cx(3, 4.2, 1.4, 13, 11.2, 2.1, "543", n=arte("OQQQQQQQQW\nQkkkkkkkkW\nQkNkkkkNkW\nQkMNkkNMkW\nQkkMNNMkkW\nQkkkMMkkkW\nWWWWWWWWWX")))
    b += [pb(.7, 4.6, 5, 1.1, 10.4, 12, grade), pb(14.9, 4.6, 5, 15.3, 10.4, 12, grade), pb(4, 4.6, 14.8, 12, 10.4, 15.2, grade)]
    b += [pb(3.4, 14, 4.4, 12.6, 15.6, 13.6, branca), cx(4.4, 15.6, 5.4, 11.6, 16, 12.6, "X", u=arte("\n".join(["XWXXWXX", "XXXWXXW"] * 3)))]
    b += [cx(7.6, 16, 8.6, 8.4, 20, 9.4, "BCD"), cx(5, 18, 8, 11, 18.5, 10, "AB", o=(8, 8, 9)), cx(5.4, 19.6, 8, 10.6, 20.1, 10, "AB", rot=("y", 45), o=(8, 8, 9)), cx(7, 20.4, 8, 9, 21.4, 10, "AB")]
    v = [dict(a=(4, 16, 5), b=(12, 23, 13), f={k: vidro_lado(8, 7) for k in "nsew"}, rot=None, o=(8, 8, 8))]
    b += [pb(3.6, 23, 4.6, 12.4, 24.4, 13.4, branca), pb(5.6, 24.4, 6.6, 10.4, 25.2, 11.4, cinta), cx(7.4, 25.2, 8.4, 8.6, 28, 9.6, "654"), cx(6.8, 28, 7.8, 9.2, 30, 10.2, "NM")]
    return {"fixo": b, "vidro": v}


def farm_poste():
    familia("farm")
    b = [pb(3, 2, 5, 13, 5.4, 11)]
    for x in (3.4, 10.4):
        for z in (4, 12):
            b += cilx(x, x + 2.2, 2, z, 2, lambda q, t: "S" if q < .45 else "h", "iki")
    return b + [pb(6, 5.4, 6, 10, 24, 10, branca), pb(5.4, 5, 5.4, 10.6, 6.8, 10.6, cinta), pb(5.6, 14, 5.6, 10.4, 15.4, 10.4, cinta), pb(4.4, 23, 4.4, 11.6, 30.4, 11.6), pb(4, 25.6, 4, 12, 27, 12, cinta), cx(7, 30.4, 7, 9, 31.4, 9, "N")]


def farm_viga():
    familia("farm")
    b = [pb(0, 24, 6, 16, 26, 10), pb(0, 29, 6.6, 16, 30.4, 9.4), cx(0, 24.6, 5.8, 16, 25.2, 10.2, "Q", e=None, w=None)]
    for x in (0, 7, 14):
        b.append(pb(x, 26, 7, x + 2, 29, 9, branca))
    return b + [pb(5.4, 22.2, 5.4, 10.6, 24, 10.6, cinta), cx(6.8, 19, 6.8, 9.2, 22.2, 9.2, "yxw")]


def farm_motor():
    familia("farm")
    b = [pb(3, 14, 3, 13, 21.4, 13, n=np.concatenate([chapa(10, 3), arte("BCkkkkkkCD\nBCkMNNMkCD\nDDkkkkkkDD\nEEEEEEEEEE")])), pb(2.6, 21.4, 2.6, 13.4, 22.6, 13.4, cinta)] + domo(8, 8, 4.4, 22.6)
    return b + [pb(1.4, 15.4, 5, 3.2, 20, 11, branca), pb(12.8, 15.4, 5, 14.6, 20, 11, branca)]


def farm_trilho():
    familia("farm")
    b = [pb(0, 0, z, 16, 1, z + 3) for z in (1, 6.5, 12)]
    for x in (2.6, 10.6):
        b += [cx(x + .5, 1, 0, x + 2.3, 2.3, 16, "o"), cx(x, 2.3, 0, x + 2.8, 3.1, 16, "65", u=arte("\n".join(["6x5"] * 16)))]
        b += [cx(x - .4, 1, z, x + 3.2, 1.7, z + 2, "OQ") for z in (1.5, 7, 12.5)]
    return b


def bancada():
    """Dois blocos (x 0..16 e -16..0): tampo branco, morsa, planta acesa e ferramentas no painel do fundo."""
    familia("metal")
    b = [pb(-16, 13.4, 0, 16, 15.6, 16, branca), pb(-15.9, 12.4, .1, 15.9, 13.4, 15.9, cinta)]
    b += [pb(2, 1.4, 1.4, 15.6, 12.4, 14.8), pb(2, 0, 1.4, 15.6, 1.4, 14.8, grafite)]                                      # gaveteiro
    for y in (2, 5.4, 8.8):
        b += [pb(3.4, y, .9, 14.2, y + 2.9, 1.6, branca), cx(7, y + 1, .3, 10.6, y + 1.8, .9, "QW")]
    for x in (-15.6, -2.4):
        for z in (.6, 13):
            b += [pb(x, 0, z, x + 2.4, 12.4, z + 2.4), pb(x - .3, 0, z - .3, x + 2.7, 1.4, z + 2.7, grafite)]
    b += [pb(-14, 2.4, 1.6, -1, 3.8, 14.4)] + cilx(-13, -9.4, 5.9, 8, 2.1, cor_lisa("Q"), "OQW") + cilx(-12, -10.4, 5.9, 8, 2.4, cor_lisa("S"), "RS")  # prateleira com pecas
    b += [pb(-7.6, 3.8, 4.4, -2.4, 7.4, 10.4, branca), pb(-7.8, 5, 4.2, -2.2, 6, 10.6, cinta)]
    b += [pb(-15.6, 15.6, 14, 15.6, 25, 15.8), pb(2.4, 16.6, 13.7, 14.6, 23.8, 14, funda), pb(-16, 25, 11.6, 16, 27, 16), pb(-16, 24.4, 13.6, 16, 24.95, 16, cinta), cx(-14.6, 24.4, 11.9, 14.6, 25.1, 13, "N", d=fio(30))]
    for x, h, t in ((12, 5, "OQW"), (9, 4, "RST"), (6, 4.6, "BCD")):                                                         # tres ferramentas penduradas, cabo colorido
        b += [cx(x - .6, 23 - h, 13.2, x + .6, 23, 13.8, t), cx(x - 1.4, 22 - h - .8, 13.1, x + 1.4, 23 - h + .3, 13.8, "yxw")]
    b.append(pb(-13, 17.2, 13.5, -3, 23.2, 14, grafite, n=arte("OQQQQQQQQW\nQkkkkkkkkW\nQkNNkMMMkW\nQkNNkLLkkW\nQkkkkkkkkW\nWWWWWWWWWX")))
    b += [pb(8.6, 15.6, 2, 14.4, 16.6, 8, grafite), pb(9, 16.6, 5.8, 14, 19.4, 7.4), pb(9, 16.6, 2.6, 14, 19.4, 4.2), cx(11.1, 17.4, -.6, 11.9, 18.2, 2.6, "x"), cx(9.8, 17.5, -.9, 13.2, 18.1, -.4, "OQ")]
    planta = "5555555555555\n5kkkkkkkkkkk4\n5kMMMMMMMMMk4\n5kMkkkMkkkMk4\n5kMkNkMkNkMk4\n5kMkkkMkkkMk4\n5kMMMMMMMMMk4\n5kLkkLkkLkkk4\n5kkkkkkkkkkk4\n4444444444444"
    b += [cx(-14, 15.6, 2.4, -1, 16.1, 12, "54", u=arte(planta)), pb(2.4, 15.6, 9.6, 6.4, 16.8, 12.6), cx(3.4, 15.6, 3.4, 4.6, 17.8, 4.6, "OQW")]
    return {"fixo": b}


MAQUINAS = {"laser_quarry": mineradora, "matter_synthesizer": sintetizador, "acid_recycler": recicladora, "cryo_plant": criogenica, "leaching_vat": lixiviadora,
            "drone_dock": doca, "transport_pad": plataforma, "farm_station": estacao, "engineering_workbench": bancada}
PARADOS = {"farm_carro_poste": farm_poste, "farm_carro_viga": farm_viga, "farm_carro_motor": farm_motor, "farm_rail": farm_trilho}
ICONE = {"laser_quarry": .72, "matter_synthesizer": .7, "acid_recycler": .7, "cryo_plant": .82, "leaching_vat": .74, "drone_dock": .96, "transport_pad": 1, "farm_station": .56, "engineering_workbench": .5}
COR = {"acid_recycler": ("d9e26a", "8fe07a"), "cryo_plant": ("d8f6ff", "9fe8ff"), "leaching_vat": ("9ce05a",) * 2, "transport_pad": ("45d4ff",) * 2}


def tinge(pecas, cor):
    """No icone nao ha renderer: a cor do liquido vai pintada."""
    c = np.array(T.H(cor), float) / 255
    return [dict(e, f={k: (t * c).astype(np.uint8) for k, t in e["f"].items()}) for e in pecas]


def icone(nome, m):
    es = []
    for k, p in m.items():
        if k != "vidro" or nome == "farm_station":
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
        off, on = pintavel(monta("off", fazer), "liq_a", "liq_b", "acido", "nucleo", "brilho"), monta("on", fazer)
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
        T.grava(f"models/item/{nome}.json", modelo(encolher(mover(tudo, (8, 0, 0)) if nome == "engineering_workbench" else tudo, ICONE[nome]), {"display": VISTA, "gui_light": "side", **({"render_type": "minecraft:translucent"} if nome == "farm_station" else {})}))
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
                    if w > 1:
                        c = min(w - 1, max(1, round(w * (1 - k if n == "n" else k))))                                # a face norte e vista ao contrario
                        t = t[:, :c] if (lado == 0) != (n == "n") else t[:, c:]
                f[n] = t
            out.append(dict(e, a=a if lado == 0 else (0, *a[1:]), b=(0, *b[1:]) if lado == 0 else b, f=f))
    return out


if __name__ == "__main__":
    main()
