"""A pedreira: o bloco e o motor (nucleo aceso na boca de latao) e a broca gigante anda no portico.

Desenhos feitos a mao, pixel a pixel; um pixel do modelo = um pixel da textura.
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
# 0-7 aco (sombra roxa, luz esverdeada), a-f latao, k preto, v-z cromo, L-N luz (trocada conforme o estado)
P = {"0": H("191724"), "1": H("272637"), "2": H("37384c"), "3": H("494c62"), "4": H("5e637a"), "5": H("777f92"), "6": H("949fab"), "7": H("b4c0c4"),
     "a": H("4f2418"), "b": H("85451d"), "c": H("b87427"), "d": H("dd9f38"), "e": H("f7c859"), "f": H("ffeaa0"),
     "k": H("07060c"), "j": H("100f19"), "v": H("4d5468"), "w": H("7e8a99"), "x": H("b3c0c6"), "y": H("dfe9e8"), "z": H("ffffff"),
     "L": H("c4560f"), "M": H("ffa425"), "N": H("fff0b8")}
LUZ = {"on": ("c4560f", "ffa425", "fff0b8"), "erro": ("8a1020", "ff3b3b", "ffc0b0"), "off": ("1c1b27", "2b2934", "3d3a44")}


def arte(t):
    r=[l.strip() for l in t.strip().split('\n')]; assert len({len(l) for l in r})==1,[len(l) for l in r]
    return np.array([[P[c] for c in l] for l in r],np.uint8)
# ---- desenhos a mao
LADO=arte("""
22222222222222
24543554354542
24543554354542
23333333333332
26666666666662
20000000000002
26666666666662
20000000000002
24543554354542
23432443243432""")                       # 14 x 10: nervuras largas, trilha e grelha
FRENTE=arte("""
4555545554455554
3444434444344443
3455555555555543
3443444444434432
3435444444445332
3444444444444432
3444444444444432
3444444444444432
3444444444444432
3444444444444432
3444444444444432
3444444444444432
3434444444443432
3444344444344432
3333433333343332
1222212222122221""")
TOPO=arte("""
6777677767777676
6555555555555554
6544444444444434
6543333333333434
6543555555552434
6543511111142434
6543544444442434
6543511111142434
6543544444442434
6543511111142434
6543544444442434
6543422222222434
6544444444444434
6533333333333334
6555555555555554
5444434444434443""")
FITA=arte("""
6777677767776776
4445444544454444""")
PILAR=arte("""
67
56
56
55
46
45
55
45
45
34""")
COSTAS=arte("""
11111111111111
11111111111111
13432443243421
13432443243421
13321111111421
13421666665321
13421611114431
13321611114421
12421611114421
12432544443321
12321111111211
13432443243421
11111111111111
11111111111111""")
LISO={'aco':arte("""
4555
3444
3343
2333"""),'latao':arte("""
eefe
ddde
cddc
bccb"""),'escuro':arte("""
2333
1222
1221
0111"""),'luz':arte("""
LMNNNMML""") ,'preto':arte("""
kk
kk""")}
def cx(a,b,fs,rot=None): return dict(a=a,b=b,f=fs,rot=rot)
def reparte(img,w,h): # recorta (nunca estica) o canto do desenho; repete se faltar
    h=max(1,round(h)); w=max(1,round(w)); return np.array([[img[y%img.shape[0],x%img.shape[1]] for x in range(w)] for y in range(h)],np.uint8)
def caixa(x0,y0,z0,x1,y1,z1,mat,rot=None,**f):
    t={'n':(x1-x0,y1-y0),'s':(x1-x0,y1-y0),'e':(z1-z0,y1-y0),'w':(z1-z0,y1-y0),'u':(x1-x0,z1-z0),'d':(x1-x0,z1-z0)}
    fs={}
    for k,(w,h) in t.items():
        m=f.get(k,mat)
        if m is None: continue
        fs[k]=reparte(LISO[m] if isinstance(m,str) else m,w,h)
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


NUCLEO = """
0011111100
0122222210
12LLMMLL21
12LMNNML21
12MNNNNM21
12MNNNNM21
12LMNNML21
12LLMMLL21
0122222210
0011111100"""


def pintar_luz(texto, estado):
    cores = dict(zip("LMN", (H(c) for c in LUZ[estado])))
    return np.array([[cores.get(c, P[c]) for c in l.strip()] for l in texto.strip().split("\n")], np.uint8)


def bloco():
    b = []
    h = 4.7
    y0, y1 = CY - h, CY + h
    corta = lambda x, y, w, hh: FRENTE[y:y + hh, x:x + w]
    l14 = np.concatenate([LADO[:1].repeat(2, 0), LADO, LADO[-1:].repeat(2, 0)])
    wf, wt, et, ef = l14[:, :2], l14[:, 2:], l14[:, :12], l14[:, 12:]
    pre = "preto"
    b.append(caixa(1, 0, 3, 15, 14, 15, LADO, n=pre, e=et, w=wt, s=COSTAS, u="escuro"))
    b.append(caixa(1, y1, 1, 15, 14, 3, LADO, e=ef, w=wf, n=corta(1, 1, 14, 2), d=pre, u="escuro", s=None))
    b.append(caixa(1, 0, 1, 15, y0, 3, LADO, e=ef[11:], w=wf[11:], n=corta(1, 13, 14, 3), u=pre, s=None))
    b.append(caixa(1, y0, 1, 8 - h, y1, 3, LADO, w=wf[2:], n=corta(1, 3, 2, 9), e=pre, s=None))
    b.append(caixa(8 + h, y0, 1, 15, y1, 3, LADO, e=ef[2:], n=corta(13, 3, 2, 9), w=pre, s=None))
    b.append(caixa(0, 0, 1.02, 16, 2, 15.98, FITA, u="aco", d="escuro"))
    b.append(caixa(0, 12, 1.02, 16, 14, 15.98, FITA, u=TOPO[1:, :]))
    for x in (0, 14):
        for z in (1.02, 13.98):
            b.append(caixa(x, 2, z, x + 2, 12, z + 2, PILAR))
    b.append(caixa(3, 14, 3, 13, 16, 14, FITA, u=TOPO[2:13, 3:13]))
    # aro de latao: oito gomos
    R, r = 6.6, 5.0
    s = R * .4142
    for ang in (0, 45, -45):
        for sg in (1, -1):
            tom = arte("eefeee\nddeddd") if sg > 0 else arte("ddcddd\nbbabbb")
            a, c = (r, R) if sg > 0 else (-R, -r)
            b.append(caixa(8 - s, CY + a, 0, 8 + s, CY + c, 2.4, "latao", rot=("z", ang) if ang else None, n=tom,
                           u=arte("efeeee\nddeddd") if sg > 0 else arte("bbcbbb\naabaaa"), d=arte("bbabbb\naaabaa")))
    for sg in (1, -1):
        a, c = (r, R) if sg > 0 else (-R, -r)
        b.append(caixa(8 + a, CY - s, 0, 8 + c, CY + s, 2.4, "latao", n=arte("ee\ned\ndd\ndd\ndc\ncc")))
    # grade em cruz na frente do nucleo
    b += [caixa(8 - w, CY - g, 1.3, 8 + w, CY + g, 1.9, "aco") for w, g in ((.6, 5.2), (5.2, .6))]
    return b


def luz_bloco(estado, f=0.0):
    n = caixa(3, CY - 5, 2.6 - f, 13, CY + 5, 2.95, "preto", n=pintar_luz(NUCLEO, estado), s=None, e=None, w=None, u=None, d=None)
    t = caixa(4, 14.5, 2.9 - f, 12, 15.5, 3.1, "preto", n=pintar_luz("LMNNNMML", estado), s=None, e=None, w=None, u=None, d=None)
    n["tinta"] = t["tinta"] = f > 0                                                     # o renderer faz pulsar
    return [n, t]


# ---------------------------------------------------------------- portico
def broca():
    """A broca gigante, desenhada apontando para -z e depois virada para baixo; a ponta fica em y = 0."""
    d = []
    passos = ((9.2, 18, 23), (7.4, 13, 17), (5.5, 8, 12), (3.5, 3, 7))
    for i, (r, a, b) in enumerate(passos):
        prox = passos[i + 1][0] / r if i < 3 else .45
        d += octo(r, a, b, (lambda p: lambda q, t: "2" if q < p else "y" if q > .9 else "w")(prox), "yxwwv")
        if i < 3:
            d += octo(passos[i + 1][0] * .92, a - 1, a, lambda q, t: "1", "1")           # sulco escuro entre os degraus
        # quatro dentes de metal duro por degrau, meio passo girados do anterior
        for sg in (1, -1):
            m0, m1 = sorted((sg * (r + .8), sg * (r - 1.6)))
            dente = arte("zy\nyx\nwv")
            rot = ("z", 45) if i % 2 else None
            d.append(caixa(6.9, CY + m0, a - .8, 9.1, CY + m1, a + 2.4, dente, rot=rot))
            d.append(caixa(8 + m0, CY - 1.1, a - .8, 8 + m1, CY + 1.1, a + 2.4, dente, rot=rot))
    d.append(caixa(6.4, CY - 1.6, 0, 9.6, CY + 1.6, 3, arte("zyx\nyxw\nxww")))
    d += octo(9.8, 23, 26, lambda q, t: "d", "ecb")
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


VIGA = arte("""
6777677767776776
5444544454445444
1111111111111111
2333322223333222
2333322223333222
2222222222222222
1111111111111111
4555455545554554""")
VIGA_TOPO = arte("""
6555655565556555
5444544454445444
5333333333333333
5333333333333333
4444344434443444
3222322232223222""")
POSTE = arte("""
675543
564432
565432
565443
564432
565432
665432
565443
565432
564432
565432
565443
665432
564432
565432
555432""")


def portico():
    """Pecas que o QuarryRenderer repete. A viga tem 16 em x, 8 de altura, centrada em z = 8."""
    viga = [caixa(0, 0, 5, 16, 8, 11, VIGA, u=VIGA_TOPO, d=VIGA_TOPO)]
    poste = [caixa(5, 0, 5, 11, 16, 11, POSTE)]
    pe = [caixa(3, 0, 3, 13, 3, 13, FITA, u=TOPO[1:11, 1:11]), caixa(4, 3, 4, 12, 5, 12, "escuro")]
    capitel = [caixa(4, -6, 4, 12, -2, 12, "latao", **{k: arte("efeeeefe\nedddeddd\ndcddcddc\nbbabbbab") for k in "nsew"}),
               caixa(3.5, -.5, 3.5, 12.5, 8.6, 12.5, FRENTE[:9, :9], u=TOPO[:9, :9])]
    eixo = [caixa(6, 0, 6, 10, 16, 10, arte("\n".join(("xywv", "wxwv", "wxwv", "wywv") * 4)))]
    carro = [caixa(-1, -1.5, -1, 17, 10, 17, "aco", **{k: CARRO for k in "nsew"}, u=CARRO_TOPO, d="escuro")]
    return {"viga": viga, "poste": poste, "pe": pe, "capitel": capitel, "eixo": eixo, "carro": carro, "cabeca": broca()}


CARRO = arte("""
677767776777677767
544444444444444445
543333333333333345
543000000000000345
543000000000000345
543333333333333345
544444444444444445
532323232323232325
532323232323232325
544444444444444445
433343334333433343
211121112111211121""")
CARRO_TOPO = np.pad(TOPO, ((1, 1), (1, 1), (0, 0)), mode="edge")


def luz_carro(estado, f=0.0):
    faixa = pintar_luz("LMMNNNNNNMML\nLLMMNNNNMMLL", estado)
    e = [caixa(2, 5, -1.02 - f, 14, 7, 17.02 + f, "preto", n=faixa, s=faixa, e=None, w=None, u=None, d=None),
         caixa(-1.02 - f, 5, 2, 17.02 + f, 7, 14, "preto", e=faixa, w=faixa, n=None, s=None, u=None, d=None)]
    for q in e:
        q["tinta"] = f > 0
    return e


# ---------------------------------------------------------------- saida
class Atlas:
    LADO = 256

    def __init__(self):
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


def modelo(pecas, extra=None):
    els = []
    for e in pecas:
        q = {"from": [round(v, 3) for v in e["a"]], "to": [round(v, 3) for v in e["b"]], "faces": {}}
        if e["rot"]:
            eixo, ang = e["rot"]
            q["rotation"] = {"angle": ang, "axis": eixo, "origin": [8, CY, 8]}
        for k, t in e["f"].items():
            q["faces"][NOMES[k]] = {"uv": ATLAS.uv(t), "texture": "#t"}
            if e.get("tinta"):
                q["faces"][NOMES[k]]["tintindex"] = 0
        els.append(q)
    tex = "modtek:block/quarry_tek"
    m = {"credit": "ModTek - tools/fabrica/pedreira_tek.py", "render_type": "minecraft:cutout", "textures": {"t": tex, "particle": tex}, "elements": els}
    m.update(extra or {})
    return m


def grava(caminho, dado):
    with open(os.path.join(ASSETS, caminho), "w") as f:
        json.dump(dado, f, separators=(",", ":"))


def main():
    with open(os.path.join(ASSETS, "models", "item", "quarry.json")) as f:
        display = json.load(f)["display"]
    grava("models/block/quarry.json", modelo(bloco() + luz_bloco("off")))
    grava("models/item/quarry.json", modelo(bloco() + luz_bloco("on"), {"display": display, "gui_light": "side"}))
    pecas = portico()
    pecas["carro"] += luz_carro("off")
    for nome, p in pecas.items():
        grava(f"models/block/quarry_{nome}.json", modelo(p))
    for estado in ("on", "erro"):
        grava(f"models/block/quarry_luz_{estado}.json", modelo(luz_bloco(estado, .04)))
        grava(f"models/block/quarry_carro_{estado}.json", modelo(luz_carro(estado, .04)))
    ATLAS.im.save(os.path.join(ASSETS, "textures", "block", "quarry_tek.png"))


if __name__ == "__main__":
    main()
