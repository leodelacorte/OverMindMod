"""A pedreira: o bloco e o motor (lente com nucleo de energia) e a broca gigante anda no portico.

Desenhos feitos a mao, pixel a pixel; um pixel do modelo = um pixel da textura. L, M e N sao a luz: o modelo base sai
apagado e o que muda de cor nos outros estados vira uma casca acesa (quarry_*_on, quarry_*_erro).
    python3 tools/fabrica/pedreira_tek.py
"""
import json
import math
import os

import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek")
H = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))
# 0-7 aco, g-o grafite, k vidro preto, w-z metal duro dos dentes, L-N luz (trocada conforme o estado)
P = {"0": H("191724"), "1": H("272637"), "2": H("37384c"), "3": H("494c62"), "4": H("5e637a"), "5": H("777f92"), "6": H("949fab"), "7": H("b4c0c4"),
     "g": H("191a26"), "h": H("262837"), "i": H("33364a"), "o": H("454960"), "k": H("07060c"),
     "v": H("4d5468"), "w": H("7e8a99"), "x": H("b3c0c6"), "y": H("dfe9e8"), "z": H("ffffff")}
LUZ = {"off": ("202a38", "2b394a", "38495c"), "on": ("0f6f9c", "45d4ff", "e6fcff"), "erro": ("8a1020", "ff3b3b", "ffc0b0"),
       "ia": ("5a1fa8", "a86bff", "f0e2ff")}                                      # a IA esta no comando


def acende(estado):
    for letra, cor in zip("LMN", LUZ[estado]):
        P[letra] = H(cor)


def arte(t):
    r=[l.strip() for l in t.strip().split('\n')]; assert len({len(l) for l in r})==1,[len(l) for l in r]
    return np.array([[P[c] for c in l] for l in r],np.uint8)
# ---- desenhos a mao
FRENTE = """
5666666666666665
4555555555555554
45oooooooooooo54
45oiiiiiiiiiio54
45oiiiiiiiiiio54
45oiiiiiiiiiio54
45oiiiiiiiiiio54
45oiiiiiiiiiio54
45oiiiiiiiiiio54
45oiiiiiiiiiio54
45oiiiiiiiiiio54
45oiiiiiiiiiio54
45oiiiiiiiiiio54
45oooooooooooo54
4555555555555554
3444444444444443"""
LADO = """
55555555555555
5oooooooooooo5
5oiiiiiiiiiio5
5oihhhhhhhhio5
5oihggggggghio
5oohgggggghoo5
5hhhhhLLhhhhh5
5ggggLMMLgggg5
5LMMMNNNNMMML5
5ggggLMMLgggg5
5hhhhhLLhhhhh5
5oohhhhhhhhoo5
5oiiiiiiiiiio5
44444444444444"""
TOPO = """
666666666666
655555555556
65oooooooo56
65ohhhhhho56
65ohggggho56
65ohgLMgho56
65ohgMLgho56
65ohggggho56
65ohhhhhho56
65oooooooo56
655555555556
555555555555"""
LISO = {"aco": """
4555
3444
3444
2333""", "escuro": """
ohhh
hggg
hggg
gggg""", "preto": "kk\nkk"}


def cx(a,b,fs,rot=None): return dict(a=a,b=b,f=fs,rot=rot)
def reparte(img,w,h): # recorta (nunca estica) o canto do desenho; repete se faltar
    h=max(1,round(h)); w=max(1,round(w)); return np.array([[img[y%img.shape[0],x%img.shape[1]] for x in range(w)] for y in range(h)],np.uint8)
def caixa(x0,y0,z0,x1,y1,z1,mat,rot=None,**f):
    t={'n':(x1-x0,y1-y0),'s':(x1-x0,y1-y0),'e':(z1-z0,y1-y0),'w':(z1-z0,y1-y0),'u':(x1-x0,z1-z0),'d':(x1-x0,z1-z0)}
    fs={}
    for k,(w,h) in t.items():
        m=f.get(k,mat)
        if m is None: continue
        fs[k]=reparte(arte(LISO[m]) if isinstance(m,str) else m,w,h)
    return cx((x0,y0,z0),(x1,y1,z1),fs,rot)
CY=7.5
def disco(r,ang,w,h,fn):
    """texels da frente de uma caixa w x h girada: a cor sai da posicao real no disco."""
    W,Hh=max(1,round(w)),max(1,round(h)); im=np.zeros((Hh,W,3),np.uint8); a=math.radians(ang)
    for y in range(Hh):
        for x in range(W):
            u=(x+.5)/W*w-w/2; v=h/2-(y+.5)/Hh*h
            X=u*math.cos(a)-v*math.sin(a); Y=u*math.sin(a)+v*math.cos(a)
            im[y,x]=P[fn(math.hypot(X,Y)/r,math.atan2(Y,X))]
    return im
def octo(r,z0,z1,fn,lado):
    out=[]; s=r*.4142
    for i,(w,h,ang) in enumerate(((2*r,2*s,0),(2*s,2*r,0),(2*r,2*s,45),(2*r,2*s,-45))):
        k=.004*i; L=np.array([[P[lado[min(len(lado)-1,int(t*len(lado)/max(1,round(z1-z0))))]] for t in range(max(1,round(z1-z0)))]],np.uint8)
        q=caixa(8-w/2,CY-h/2,z0+k,8+w/2,CY+h/2,z1,L,rot=('z',ang) if ang else None)
        q['f']['n']=disco(r,ang,w,h,fn); q['f']['s']=q['f']['n']
        q['f']['u']=np.repeat(L.transpose(1,0,2),max(1,round(w)),1); q['f']['d']=q['f']['u']
        out.append(q)
    return out


def aro(r, R, z0, z1, tom, lado):
    """Anel de oito gomos em volta de (8, CY), do raio r ao R."""
    o, s = [], R * .4142
    for i, ang in enumerate((0, 45, -45)):
        z0 += .01 * i                                                                    # nunca duas faces no mesmo plano
        for sg in (1, -1):
            a, c = (r, R) if sg > 0 else (-R, -r)
            o.append(caixa(8 - s, CY + a, z0, 8 + s, CY + c, z1, arte(lado), rot=("z", ang) if ang else None, n=arte(tom) if sg > 0 else arte(tom)[::-1]))
    t = np.rot90(arte(tom))
    for sg in (1, -1):
        a, c = (r, R) if sg > 0 else (-R, -r)
        o.append(caixa(8 + a, CY - s, z0, 8 + c, CY + s, z1, arte(lado), n=t if sg < 0 else t[:, ::-1]))
    return o


def bloco():
    f, l, b = arte(FRENTE), arte(LADO), []
    b.append(caixa(1, 1, 2, 15, 15, 15, l, n=f[1:15, 1:15], s=l, u=f[1:15, 1:15]))
    quina = arte("67\n56\n55\n45\n45\n45\n45\n45\n45\n45\n45\n34\n34\n23")
    for x in (0, 14):
        for z in (1.2, 13.6):
            b.append(caixa(x, 1, z, x + 2, 15, z + 2, quina, u="aco"))
    for y in (0, 14):
        b.append(caixa(.5, y, 1, 15.5, y + 1.6, 15.9, arte("6677777777777766\n4555555555555554"), u=f, d="escuro"))
    b.append(caixa(3, 15.6, 3, 13, 16, 13, "aco", u=arte(TOPO)[1:11, 1:11]))
    # a lente: aro de grafite, anel de luz encaixado, vidro escuro e o nucleo
    b += aro(4.6, 6.3, .6, 2.2, "5555555\n4oo4oo4", "ohhhhho")
    b += aro(3.9, 4.6, .9, 2.1, "MNNNNNM", "L")
    for i, (r, letra) in enumerate(((4.2, "k"), (3.6, "h"), (2.7, "L"), (2.2, "M"), (1.1, "N"))):      # discos lisos: borda sem serrilhado
        b += octo(r, 1.6 - .08 * i, 2.1, lambda q, t, c=letra: c, letra)
    for ang in (45, -45):                                                                # quatro garras finas segurando a lente
        for sg in (1, -1):
            h0, h1 = sorted((sg * 4.4, sg * 6.8))
            b.append(caixa(7.3, CY + h0, .1, 8.7, CY + h1, 1.6, arte("6\n5\n5") if sg > 0 else arte("4\n4\n3"), rot=("z", ang)))
    return b


# ---------------------------------------------------------------- portico
def broca():
    """A broca gigante, desenhada apontando para -z e depois virada para baixo; a ponta fica em y = 0."""
    d = []
    passos = ((9.2, 18, 23), (7.4, 13, 17), (5.5, 8, 12), (3.5, 3, 7))
    for i, (r, a, b) in enumerate(passos):
        prox = passos[i + 1][0] / r if i < 3 else .45
        d += octo(r, a, b, (lambda p: lambda q, t: "g" if q < p else "5" if q > .9 else "i")(prox), "5oiih")
        if i < 3:
            d += octo(passos[i + 1][0] * .92, a - 1, a, lambda q, t: "g", "g")           # sulco escuro entre os degraus
        # quatro dentes de metal duro por degrau, meio passo girados do anterior
        for sg in (1, -1):
            m0, m1 = sorted((sg * (r + .8), sg * (r - 1.6)))
            dente = arte("zy\nyx\nwv")
            rot = ("z", 45) if i % 2 else None
            d.append(caixa(6.9, CY + m0, a - .8, 9.1, CY + m1, a + 2.4, dente, rot=rot))
            d.append(caixa(8 + m0, CY - 1.1, a - .8, 8 + m1, CY + 1.1, a + 2.4, dente, rot=rot))
    d.append(caixa(6.4, CY - 1.6, 0, 9.6, CY + 1.6, 3, arte("zyx\nyxw\nxww")))
    d += octo(9.8, 23, 26, lambda q, t: "o" if q > .8 else "h", "5N4")
    d += octo(6.0, 26, 29, lambda q, t: "4", "643")
    return [em_pe(q) for q in d]


def em_pe(e):
    """-z vira -y: gira a caixa, as faces e as texturas em volta de (8, CY, 0)."""
    (x0, y0, z0), (x1, y1, z1) = e["a"], e["b"]
    novo = {"n": "d", "s": "u", "u": "n", "d": "s", "e": "e", "w": "w"}
    a, b = (x0, z0, 8 - (y1 - CY)), (x1, z1, 8 - (y0 - CY))
    mapa = lambda p: (p[0], p[2], 8 - (p[1] - CY))
    f = {}
    for k, t in e["f"].items():
        origem = [tuple(round(v, 4) for v in mapa(p)) for p in cantos(e["a"], e["b"])[k]]
        alvo = [tuple(round(v, 4) for v in p) for p in cantos(a, b)[novo[k]]]
        f[novo[k]] = np.rot90(t, -((alvo.index(origem[0])) % 4))
    return dict(a=a, b=b, f=f, rot=("y", e["rot"][1]) if e["rot"] else None)


def cantos(a, b):
    (x0, y0, z0), (x1, y1, z1) = a, b
    return {"u": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], "d": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
            "n": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], "s": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "w": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], "e": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)]}


VIGA = """
6666666666666666
5555555555555555
hhhhhhhhhhhhhhhh
hgLLMMNNNNMMLLgh
hhhhhhhhhhhhhhhh
oooooooooooooooo
4444444444444444
3333333333333333"""
VIGA_TOPO = """
5555555555555555
4444444444444444
oooooooooooooooo
oooooooooooooooo
4444444444444444
3333333333333333"""
POSTE = "\n".join(["65oo43"] * 15 + ["54hh32"])
CARRO = """
667777777777777766
455555555555555554
45oooooooooooooo54
45oggggggggggggo54
45ogLMMNNNNMMLgo54
45ogLMMNNNNMMLgo54
45oggggggggggggo54
45oooooooooooooo54
455555555555555554
4hhhhhhhhhhhhhhhh4
344444444444444443
233333333333333332"""


def portico():
    """Pecas que o QuarryRenderer repete. A viga tem 16 em x, 8 de altura, centrada em z = 8."""
    f, viga, topo = arte(FRENTE), arte(VIGA), arte(VIGA_TOPO)
    colar = arte("55555555\nLMNNNNML\n44444444\n33333333")
    return {
        "viga": [caixa(0, 0, 5, 16, 8, 11, viga, u=topo, d="escuro")],
        "poste": [caixa(5, 0, 5, 11, 16, 11, arte(POSTE))],
        "pe": [caixa(3, 0, 3, 13, 3, 13, arte("6666666666\n4444444444\n3333333333"), u=f[3:13, 3:13]), caixa(4, 3, 4, 12, 5, 12, "escuro")],
        "capitel": [caixa(4, -6, 4, 12, -2, 12, "escuro", **{k: colar for k in "nsew"}, u=f[4:12, 4:12]),
                    caixa(3.5, -.5, 3.5, 12.5, 8.6, 12.5, np.concatenate([f[:5, 3:12], f[-4:, 3:12]]), u=arte(TOPO)[1:10, 1:10])],
        "eixo": [caixa(6, 0, 6, 10, 16, 10, arte("\n".join(["6543"] * 7 + ["oihg"] + ["6543"] * 7 + ["oihg"])))],
        "carro": [caixa(-1, -1.5, -1, 17, 10, 17, "aco", **{k: arte(CARRO) for k in "nsew"},
                        u=np.pad(arte(TOPO), ((3, 3), (3, 3), (0, 0)), mode="edge"), d="escuro")],
        "cabeca": broca()}


def casca(pecas, apagadas):
    """So os texels que mudam de cor em relacao ao modelo apagado, um tiquinho para fora: o renderer desenha com luz cheia."""
    fora = []
    for e, z in zip(pecas, apagadas):
        f = {}
        for k, t in e["f"].items():
            m = (t != z["f"][k]).any(2)
            if m.any():
                f[k] = np.dstack([t, m.astype(np.uint8) * 255])
        if f:
            fora.append(dict(a=tuple(v - .03 for v in e["a"]), b=tuple(v + .03 for v in e["b"]), f=f, rot=e["rot"], tinta=True, **({"o": e["o"]} if "o" in e else {})))
    return fora


# ---------------------------------------------------------------- saida
class Atlas:
    def __init__(self, lado=256):
        self.LADO = lado
        self.im, self.x, self.y, self.alto, self.ja = Image.new("RGBA", (self.LADO,) * 2), 0, 0, 0, {}

    def uv(self, t):
        t = np.ascontiguousarray(t)
        k, (h, w) = (t.shape, t.tobytes()), t.shape[:2]
        if k not in self.ja:
            if self.x + w + 2 > self.LADO:
                self.x, self.y, self.alto = 0, self.y + self.alto, 0
            assert self.y + h + 2 <= self.LADO, "atlas cheio"
            self.im.paste(Image.fromarray(np.pad(t, ((1, 1), (1, 1), (0, 0)), mode="edge")), (self.x, self.y))
            self.ja[k] = (self.x + 1, self.y + 1)
            self.x, self.alto = self.x + w + 2, max(self.alto, h + 2)
        x, y = self.ja[k]
        return [round(v * 16 / self.LADO, 4) for v in (x, y, x + w, y + h)]


ATLAS = Atlas()
NOMES = {"n": "north", "s": "south", "e": "east", "w": "west", "u": "up", "d": "down"}


def modelo(pecas, extra=None, atlas=None, textura="quarry_tek"):
    els = []
    for e in pecas:
        q = {"from": [round(v, 3) for v in e["a"]], "to": [round(v, 3) for v in e["b"]], "faces": {}}
        if e["rot"]:
            eixo, ang = e["rot"]
            q["rotation"] = {"angle": ang, "axis": eixo, "origin": [round(float(v), 3) for v in e.get("o", (8, CY, 8))]}
        for k, t in e["f"].items():
            q["faces"][NOMES[k]] = {"uv": (atlas or ATLAS).uv(t), "texture": "#t"}
            if e.get("tinta"):
                q["faces"][NOMES[k]]["tintindex"] = 0
        els.append(q)
    tex = "modtek:block/" + textura
    m = {"credit": "ModTek - tools/fabrica/pedreira_tek.py", "render_type": "minecraft:cutout", "textures": {"t": tex, "particle": "modtek:block/tek_particula"}, "elements": els}
    if any(e["b"][1] > 24 or min(e["a"]) < -8 or max(e["b"][0], e["b"][2]) > 24 for e in pecas):
        m["ambientocclusion"] = False                                                    # longe do bloco a sombra suave do jogo vira mancha preta
    m.update(extra or {})
    return m


def grava(caminho, dado):
    with open(os.path.join(ASSETS, caminho), "w") as f:
        json.dump(dado, f, separators=(",", ":"))


def main():
    with open(os.path.join(ASSETS, "models", "item", "quarry.json")) as f:
        display = json.load(f)["display"]
    acende("off")
    apagadas = {"": bloco(), **portico()}
    for nome, pecas in apagadas.items():
        grava(f"models/block/quarry{nome and '_' + nome}.json", modelo(pecas))
    for estado in ("on", "erro"):
        acende(estado)
        for nome, pecas in {"": bloco(), **portico()}.items():
            luz = casca(pecas, apagadas[nome])
            if luz:
                grava(f"models/block/quarry_{nome or 'luz'}_{estado}.json", modelo(luz))
    acende("on")
    grava("models/item/quarry.json", modelo(bloco(), {"display": display, "gui_light": "side"}))
    ATLAS.im.save(os.path.join(ASSETS, "textures", "block", "quarry_tek.png"))


if __name__ == "__main__":
    main()
