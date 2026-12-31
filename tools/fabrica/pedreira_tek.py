"""As ferramentas do tek: paleta, luz por estado, disco e anel de oito lados, casca acesa, atlas e exportador.

Um pixel do modelo = um pixel da textura. L, M e N sao a luz: o modelo base sai apagado e o que muda de cor nos outros
estados vira uma casca acesa (*_on, *_erro). O desenho da pedreira fica em pedreira_cor.py.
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


def cantos(a, b):
    (x0, y0, z0), (x1, y1, z1) = a, b
    return {"u": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], "d": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
            "n": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], "s": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "w": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], "e": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)]}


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


def modelo(pecas, extra=None, atlas=None, textura="tek"):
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
