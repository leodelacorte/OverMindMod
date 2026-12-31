"""A pedreira no tek com cor: o bloco (lente com nucleo de energia) e as pecas do portico que o QuarryRenderer repete.

    python3 tools/fabrica/pedreira_cor.py
"""
import json
import os

from cor_tek import *
CY=7.5

def bloco():
    """Olho da mina: carcaca azul, colunas brancas, cinta laranja e a lente encaixada na frente."""
    familia("mina")
    b=[pb(1,1.4,2,15,14.4,15), pb(.4,0,1,15.6,1.8,15.7,grafite), pb(.6,14,1.4,15.4,15,15.6,cinta), pb(1.4,15,2.4,14.6,16,14.6)]
    for x in (0,13.8):
        for z in (1.2,13.7):
            b+=[pb(x,1.35,z,x+2.2,14.6,z+2.2,branca), pb(x-.05,3,z-.1,x+2.25,4.2,z+2.3,cinta)]
    b+=cily(8,8.5,16,16.7,3.8,cor_lisa("Q"),"OQ")+cily(8,8.5,16.7,17.2,2.9,cor_lisa("S"),"RT")+cily(8,8.5,17.2,17.6,1.7,cor_lisa("N"),"M")
    for x in (.7,14.8):
        b.append(pb(x,4.6,5.4,x+.5,12.4,12.4,grade))
    b.append(pb(3.4,3.4,14.8,12.6,12,15.5,grade))
    b+=anel(8,CY,5.2,6.5,.5,2.2,"RRRRRRR\nSSSSSSS","RSST")+anel(8,CY,4.5,5.2,.9,2.1,"QOQQQOQ","OQW")+anel(8,CY,3.9,4.5,1.1,2.1,"MNNNNNM","L")
    for i,(r,l) in enumerate(((4.1,"k"),(3.4,"g"),(2.6,"L"),(2,"M"),(1,"N"))):
        b+=disco(8,CY,r,1.7-.08*i,2.15,lambda q,t,c=l:c,l)
    return b

def viga_lado(w,h):
    return arte("AAAAAAAAAAAAAAAA\nBBBBBBBBBBBBBBBB\nCkkkkkkkkkkkkkkD\nCkLMMNNNNNNMMLkD\nCkkkkkkkkkkkkkkD\nCCCCCCCCCCCCCCCC\nDDDDDDDDDDDDDDDD\nEEEEEEEEEEEEEEEE")
def fatias(t,n): return arte("\n".join([t]*n))

def broca():
    """Cone de aco em degraus: o corpo e azul-escuro, os dentes sao claros, a ponta fica em y = 0."""
    d=[]
    passos=((9.2,18,23),(7.4,13,18),(5.5,8,13),(3.5,3,8))
    for i,(r,a,b) in enumerate(passos):
        d+=cily(8,8,a+1.4,b,r,cor_lisa("w"),"yxxwv") + cily(8,8,a,a+1.4,r+.25,cor_lisa("Q"),"QW")
        d+=virar(dentes(0,0,r,a-.9,a+2.6,4,45*(i%2),2.4,1.2,"zy\nyx\nxw"),"y",(0,0,0),(8,0,8))
    d+=[cx(6.4,0,6.4,9.6,3.2,9.6,"zyxw"),cx(7.2,-1.2,7.2,8.8,0,8.8,"zy")]
    d+=cily(8,8,23,24,9.8,cor_lisa("S"),"S")+cily(8,8,24,25,9.4,cor_lisa("N"),"N")+cily(8,8,25,26,9.8,cor_lisa("S"),"ST")
    d+=cily(8,8,26,29,6,cor_lisa("C"),"BCD")
    d+=cily(8,8,22.2,23.4,10.2,cor_lisa("B"),"BD")
    return d

def portico():
    familia("mina")
    o={}
    lado=viga_lado(16,8)
    o["viga"]=[pb(0,0,5,16,8,11,n=lado,s=lado,u=fatias("A"*16,1).repeat(6,0),d=fatias("E"*16,1).repeat(6,0)),
               pb(-.8,-.35,4.65,.8,8.35,11.35,cinta)]
    o["poste"]=[cx(5,0,5,11,16,11,"S",**{k:fatias("RSSSTU",16) for k in "nsew"}), pb(4.6,4,4.6,11.4,6,11.4,cinta)]
    o["pe"]=[pb(2.4,0,2.4,13.6,2.6,13.6,grafite),pb(3.4,2.6,3.4,12.6,6.4,12.6),pb(3.1,6,3.1,12.9,7.4,12.9,cinta)]
    colar=arte("BBBBBBBB\nkLMNNMLk\nDDDDDDDD\nEEEEEEEE")
    o["capitel"]=[cx(4,-6,4,12,-2,12,"C",**{k:colar for k in "nsew"}),pb(3.7,-2,3.7,12.3,-.8,12.3,cinta),pb(3.5,-.8,3.5,12.5,9,12.5,branca),pb(4.4,9,4.4,11.6,10.2,11.6)]+cily(8,8,10.2,11.6,2.2,cor_lisa("N"),"MN")
    o["eixo"]=cily(8,8,0,16,2.2,cor_lisa("y"),"yyyxwwyyyyxwwyyx")
    f=np.concatenate([chapa(18,2),arte("BCkkkkkkkkkkkkkkCD\nBCkLMMNNNNNNMMLkCD\nBCkkkkkkkkkkkkkkCD\nDCCCCCCCCCCCCCCCDE"),chapa(18,2)[::-1]*1])
    o["carro"]=[pb(-1,0,-1,17,8,17,**{k:f for k in "nsew"}),pb(-1.4,-1.5,-1.4,17.4,.2,17.4,cinta),pb(1.5,8,1.5,14.5,10.4,14.5,branca)]
    for x in (-1.5,14.5):
        for z in (-1.5,14.5): o["carro"].append(pb(x,.2,z,x+3,8.8,z+3,branca))
    o["carro"]+=cily(8,8,10.4,13.6,4.6,cor_lisa("Q"),"OQQW")+cily(8,8,13.6,14.4,3.4,cor_lisa("S"),"RT")+cily(8,8,14.4,15,1.8,cor_lisa("N"),"M")+[pb(2,10.4,6,4,12.4,10,grafite),pb(12,10.4,6,14,12.4,10,grafite)]
    o["cabeca"]=broca()
    return o


MAQUINAS = {"quarry": lambda: {"fixo": bloco(), **portico()}}                    # para o confere.py


def main():
    atlas, tex, tudo = T.Atlas(512), "quarry_tek", MAQUINAS["quarry"]
    with open(os.path.join(T.ASSETS, "models", "item", "quarry.json")) as f:
        display = json.load(f)["display"]
    T.acende("off")
    off = tudo()
    for k, p in off.items():
        T.grava(f"models/block/quarry{'' if k == 'fixo' else '_' + k}.json", T.modelo(p, None, atlas, tex))
    for estado in ("on", "erro"):
        T.acende(estado)
        for k, p in tudo().items():
            luz = T.casca(p, off[k])
            if luz:
                T.grava(f"models/block/quarry_{'luz' if k == 'fixo' else k}_{estado}.json", T.modelo(luz, None, atlas, tex))
    T.acende("on")
    T.grava("models/item/quarry.json", T.modelo(bloco(), {"display": display, "gui_light": "side"}, atlas, tex))
    atlas.im.save(os.path.join(T.ASSETS, "textures", "block", tex + ".png"))


if __name__ == "__main__":
    main()
