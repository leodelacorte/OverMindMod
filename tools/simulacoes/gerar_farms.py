"""
Fase 6: biblioteca de farms classicas (pasta farms/) + verificador + previa isometrica.

O verificador confere cada farm antes de gravar: nome e propriedades dos blocos contra os blockstates do jogo e do
mod, e o escoamento da agua/lava (nao pode vazar da estrutura nem passar por cima de plantacao/redstone).
A camada y=0 fica um bloco acima do chao (altura do Projetor), por isso toda agua tem fundo proprio.

Uso: python tools/simulacoes/gerar_farms.py
"""
import glob
import json
import os
import sys
import zipfile
from collections import deque

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from gerar_simulacoes import M, ROOT, box, ferro, save  # noqa: E402

ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
JAR = os.path.join(os.path.expanduser("~"), ".gradle", "caches", "forge_gradle", "minecraft_repo", "versions", "1.20.1", "client-extra.jar")
FARMS = {}


def farm(name, blocks, title, desc, tags, notes):
    FARMS[name] = (blocks, {"name": title, "description": desc, "tags": tags + ["farm", "fazenda"], "notes": notes})


# ------------------------------------------------------------------ canal de coleta comum (z=1), funil e bau na ponta
def canal(b, depth, height):
    box(b, 0, 0, 0, 9, 0, depth, "stone_bricks")
    for x in range(10):
        for y in range(1, height + 1):
            b[(x, y, 0)] = "glass"
    for x in (0, 9):
        for z in (1, 2):
            for y in range(1, height + 1):
                b[(x, y, z)] = "glass"
    b[(1, 1, 1)] = "water"
    b[(8, 0, 1)] = "hopper[facing=east]"
    b[(9, 0, 1)] = "chest[facing=east]"


def coluna(plant, name, title, desc, tags, notes):
    """Cana/bambu: o observador (y4) ve a planta crescer e o pistao (y3) corta, deixando a base."""
    b = {}
    canal(b, 4, 5)
    for x in range(1, 9):
        b[(x, 1, 2)] = "dirt"
        b[(x, 2, 2)] = plant
        for z in (3, 4):
            b[(x, 1, z)] = b[(x, 2, z)] = "stone_bricks"
        b[(x, 3, 3)] = "piston[facing=north]"
        b[(x, 4, 3)] = "observer[facing=north]"
        b[(x, 3, 4)] = "stone_bricks"
        b[(x, 4, 4)] = "redstone_wire"
    farm(name, b, title, desc, tags, notes)


def fruta(stem, name, title, tags):
    """Melancia/abobora: observador em cima da fruta; o pistao de tras quebra e empurra para o canal."""
    b = {}
    canal(b, 3, 4)
    for x in range(1, 9):
        b[(x, 1, 3)] = b[(x, 3, 3)] = "stone_bricks"
        b[(x, 4, 3)] = "redstone_wire"
        if x % 2 == 0:
            b[(x, 1, 2)] = "farmland[moisture=7]"
            b[(x, 2, 2)] = stem
            b[(x, 2, 3)] = "stone_bricks"
        else:
            b[(x, 1, 2)] = "dirt"
            b[(x, 2, 3)] = "piston[facing=north]"
            b[(x, 3, 2)] = "observer[facing=down]"
            b[(x, 4, 2)] = "stone_bricks"
    farm(name, b, title, "O caule dá a fruta ao lado, o observador de cima percebe e o pistão quebra e joga no canal de água até o baú.",
         tags, ["O espaço vazio entre os caules é onde a fruta nasce: não tampe.", "Os caules levam um tempo para amadurecer na primeira vez."])


def lava():
    b = {}
    box(b, 0, 0, 0, 6, 0, 2, "stone_bricks")
    for x in (0, 6):
        for y in (1, 2, 3):
            b[(x, y, 1)] = "stone_bricks"
    box(b, 0, 4, 0, 6, 4, 2, "stone_bricks")
    box(b, 0, 5, 0, 6, 5, 2, "stone_bricks")
    for x in range(1, 6):
        b[(x, 1, 1)] = "cauldron"
        b[(x, 3, 1)] = "pointed_dripstone[thickness=tip,vertical_direction=down]"
        b[(x, 5, 1)] = "lava"
    farm("lava", b, "Fazenda de Lava", "A lava de cima pinga pela estalactite e enche os caldeirões: combustível infinito.",
         ["lava", "combustivel", "caldeirao", "energia"], ["Recolha com balde quando o caldeirão estiver cheio.",
                                                          "É lenta: cerca de 1 balde por caldeirão a cada dia do jogo."])


def fornalha():
    b = {}
    box(b, 0, 0, 0, 5, 0, 2, "smooth_stone")
    for x in range(1, 5):
        b[(x, 0, 1)] = "hopper[facing=west]"
        b[(x, 1, 1)] = "furnace[facing=north]"
        b[(x, 2, 1)] = "hopper[facing=down]"
        b[(x, 3, 1)] = "chest[facing=north]"
        b[(x, 1, 2)] = "hopper[facing=north]"
        b[(x, 2, 2)] = "chest[facing=south]"
    b[(0, 0, 1)] = "chest[facing=west]"
    farm("fornalha_automatica", b, "Fornalha Automática (4 fornos)", "Minério nos baús de cima, combustível nos de trás: tudo fundido sai num baú só.",
         ["forno", "fornalha", "fundir", "smelter", "automatica"], ["Baús altos: o que vai fundir. Baús de trás: carvão.", "A saída fica no baú da ponta, embaixo."])


def torre_mobs():
    """Escura, 4 plataformas 8x8, canais em cruz e queda de 22 blocos (mob comum sobra com meio coracao)."""
    b = {}
    box(b, 5, 0, 7, 12, 0, 12, "cobblestone")
    for y in range(1, 24):                                      # poco 2x2 com parede em volta
        box(b, 8, y, 8, 11, y, 11, "cobblestone", hollow=True)
    b[(10, 1, 9)] = b[(9, 1, 9)] = "hopper[facing=west]"
    b[(10, 1, 10)] = "hopper[facing=west]"
    b[(9, 1, 10)] = "hopper[facing=north]"
    b[(8, 1, 9)] = "chest[facing=west]"
    for z in (9, 10):
        del b[(8, 2, z)]                                        # janela para bater nos pes
    mid = (9, 10)
    for x in range(1, 19):
        for z in range(1, 19):
            if x in mid and z in mid:
                continue
            b[(x, 23 if x in mid or z in mid else 24, z)] = "cobblestone"
    for y in range(23, 27):
        box(b, 0, y, 0, 19, y, 19, "cobblestone", hollow=True) if y > 23 else None
    box(b, 0, 27, 0, 19, 27, 19, "cobblestone")
    for m in mid:
        for e in (1, 18):
            b[(m, 24, e)] = b[(e, 24, m)] = "water"
    farm("torre_de_mobs", b, "Torre de Mobs (queda)", "Mobs nascem no escuro lá em cima, a água empurra para o poço e a queda deixa quase mortos na sua frente.",
         ["mobs", "monstros", "xp", "experiencia", "polvora", "osso", "torre"],
         ["Bata nos pés dos mobs pela janela ao lado do baú: 1 golpe e XP.", "Fique embaixo: perto demais da sala eles não nascem.",
          "Ilumine cavernas em volta para render mais.", "Grande: peça uma placa de vídeo (64 GB) no Data-Center para projetar."])


def criadouro():
    b = {}
    box(b, 0, 0, 0, 10, 0, 12, "cobblestone")
    box(b, 0, 1, 0, 10, 1, 12, "oak_planks")
    for x in range(1, 10):
        for z in range(1, 10):
            b[(x, 1, z)] = "farmland[moisture=7]"
            b[(x, 2, z)] = "carrots"
    b[(5, 1, 5)] = "water"
    del b[(5, 2, 5)]
    for y in (2, 3, 4):
        box(b, 0, y, 0, 10, y, 12, "glass", hollow=True)
    for x in (1, 3, 5, 7, 9):
        b[(x, 2, 10)] = "red_bed[facing=south,part=foot]"
        b[(x, 2, 11)] = "red_bed[facing=south,part=head]"
    b[(2, 2, 10)] = "composter"
    for x, z in ((0, 0), (10, 0), (0, 12), (10, 12)):
        b[(x, 5, z)] = "lantern"
    farm("criadouro_de_aldeoes", b, "Criadouro de Aldeões", "Um fazendeiro colhe cenoura e divide; com cama sobrando, os aldeões têm filhotes.",
         ["villager", "aldeao", "aldeoes", "criadouro", "cenoura"],
         ["Leve 2 aldeões para dentro (barco ou carrinho) por cima do vidro.", "São 5 camas: até 3 filhotes. Tire os adultos para continuar.",
          "Precisa de /gamerule mobGriefing ligado (padrão)."])


def horta():
    b = {}
    box(b, 0, 0, 0, 10, 0, 10, "cobblestone")
    box(b, 0, 1, 0, 10, 1, 10, "stone_bricks")
    for x in range(1, 10):
        for z in range(1, 10):
            b[(x, 1, z)] = "farmland[moisture=7]"
            b[(x, 2, z)] = "wheat"
    b[(5, 1, 5)] = "water"
    b[(5, 2, 5)] = "chest[facing=north]"
    b[(5, 3, 5)] = M + "resonant_bell"
    for x, z in ((0, 0), (10, 0), (0, 10), (10, 10)):
        b[(x, 2, z)] = "lantern"
    farm("horta_ressonante", b, "Horta Ressonante 9×9", "O Sino Debulhador no centro colhe só o que está maduro, replanta e guarda no baú embaixo dele.",
         ["horta", "sino", "acustica", "colheita"], ["Afine um Diapasão na planta madura e passe a frequência para o sino.", "O sino precisa de FE: ligue um cabo por cima."])


# ------------------------------------------------------------------ verificador
PASSA = {"redstone_wire", "carrots", "wheat", "melon_stem", "pumpkin_stem", "pointed_dripstone", "lantern"}


def base(s):
    return s.partition("[")[0]


def load_states():
    props = {}

    def feed(key, raw):
        js, p = json.loads(raw), {}
        conds = list(js.get("variants", {}))
        for c in conds:
            for kv in filter(None, c.split(",")):
                k, _, v = kv.partition("=")
                p.setdefault(k, set()).add(v)
        props[key] = p
    with zipfile.ZipFile(JAR) as z:
        for n in z.namelist():
            if n.startswith("assets/minecraft/blockstates/"):
                feed(os.path.basename(n)[:-5], z.read(n))
    for f in glob.glob(os.path.join(ASSETS, "blockstates", "*.json")):
        with open(f, encoding="utf-8") as fh:
            feed(M + os.path.basename(f)[:-5], fh.read())
    return props


def check(name, b, states):
    errs = []
    for p, s in b.items():
        k, _, pr = s.partition("[")
        if k not in states:
            errs.append(f"bloco inexistente {k} em {p}")
            continue
        for kv in filter(None, pr.rstrip("]").split(",")):
            a, _, v = kv.partition("=")
            if a in states[k] and v not in states[k][a]:
                errs.append(f"{k}: {a}={v} nao existe")
    mx, my, mz = (max(p[i] for p in b) for i in range(3))
    for kind, reach in (("water", 7), ("lava", 3)):
        q = deque((p, 0) for p, s in b.items() if s == kind)
        seen = {}
        while q:
            p, lv = q.popleft()
            if seen.get(p, 99) <= lv:
                continue
            seen[p] = lv
            if not (0 <= p[0] <= mx and 0 <= p[1] <= my and 0 <= p[2] <= mz):
                errs.append(f"{kind} vaza da estrutura em {p}")
                continue

            def opened(c):
                s = b.get(c)
                return s is None or base(s) in PASSA or s == kind
            if base(b.get(p, "")) in PASSA:
                errs.append(f"{kind} passa por cima de {b[p]} em {p}")
            d = (p[0], p[1] - 1, p[2])
            if opened(d) and b.get(d) != kind:
                q.append((d, 0))
                if b.get(p) != kind:
                    continue
            if lv < reach:
                for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    c = (p[0] + dx, p[1], p[2] + dz)
                    if opened(c):
                        q.append((c, lv + 1))
    print(f"  {'OK ' if not errs else 'ERRO'} {name}: {len(b)} blocos, {mx + 1}x{my + 1}x{mz + 1}")
    for e in sorted(set(errs))[:8]:
        print("      -", e)
    return not errs


# ------------------------------------------------------------------ previa isometrica (cor media da textura)
TEX = {"water": "water_still", "lava": "lava_still", "redstone_wire": "redstone_block", "farmland": "farmland_moist", "piston": "piston_side",
       "observer": "observer_top", "chest": "oak_planks", "hopper": "hopper_outside", "furnace": "furnace_front", "red_bed": "red_wool",
       "white_bed": "white_wool", "cauldron": "cauldron_side", "composter": "composter_side", "bamboo": "bamboo_stalk", "wheat": "wheat_stage7",
       "carrots": "carrots_stage3", "pointed_dripstone": "dripstone_block", "oak_fence_gate": "oak_planks"}


def colour(zf, s, cache={}):
    k = base(s)
    if k not in cache:
        c = (190, 150, 90)
        try:
            im = Image.open(zf.open(f"assets/minecraft/textures/block/{TEX.get(k, k)}.png")).convert("RGBA")
            px = [p for p in im.getdata() if p[3] > 60]
            c = tuple(sum(p[i] for p in px) // len(px) for i in range(3))
        except KeyError:
            pass
        if k == "water":
            c = (60, 110, 230)
        cache[k] = c
    return cache[k] + ((70,) if k == "glass" else (170,) if k == "water" else (255,))


def iso(zf, b, size=330):
    xs, ys, zs = (max(p[i] for p in b) + 1 for i in range(3))
    u = min(size / ((xs + zs) * 0.87), size / ((xs + zs) * 0.5 + ys))
    W = H = size + 10
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ox, oy = W / 2 + (xs - zs) * 0.435 * u * -1 + 0, 5 + ys * u

    def P(x, y, z):                                             # vista de frente-direita: -z perto
        z = zs - z
        return ox + (x - z) * 0.87 * u + (zs - 0) * 0.0, oy + (x + z) * 0.5 * u - y * u
    minx = min(P(x, 0, z)[0] for x in (0, xs) for z in (0, zs))
    maxx = max(P(x, 0, z)[0] for x in (0, xs) for z in (0, zs))
    ox += W / 2 - (minx + maxx) / 2
    for (x, y, z), s in sorted(b.items(), key=lambda e: (e[0][1], e[0][0] - e[0][2])):
        c = colour(zf, s)
        h = 0.15 if base(s) == "redstone_wire" else 0.55 if "bed" in s else 1
        lay = Image.new("RGBA", im.size, (0, 0, 0, 0)) if c[3] < 255 else im
        d = ImageDraw.Draw(lay)
        for pts, f in (([(x, y + h, z), (x + 1, y + h, z), (x + 1, y + h, z + 1), (x, y + h, z + 1)], 1.08),
                       ([(x, y, z), (x + 1, y, z), (x + 1, y + h, z), (x, y + h, z)], 0.85),
                       ([(x + 1, y, z), (x + 1, y, z + 1), (x + 1, y + h, z + 1), (x + 1, y + h, z)], 0.65)):
            d.polygon([P(*q) for q in pts], fill=tuple(min(255, int(v * f)) for v in c[:3]) + (c[3],), outline=(20, 24, 30, 90 if c[3] == 255 else 60))
        if lay is not im:
            im.alpha_composite(lay)
    return im


def main():
    coluna("sugar_cane", "cana", "Fazenda de Cana (8 colunas)", "O observador vê a cana chegar a 3 de altura, os pistões cortam e a água leva ao baú.",
           ["cana", "acucar", "papel", "sugar"], ["A redstone liga os 8 pistões juntos: cada planta madura colhe a fileira.", "O baú fica na ponta do canal."])
    coluna("bamboo", "bambu", "Fazenda de Bambu (8 colunas)", "Igual à de cana, com bambu: combustível e madeira de bambu sem parar.",
           ["bambu", "bamboo", "combustivel", "madeira"], ["Bambu cresce rápido: ligue funis do baú à Fornalha Automática."])
    fruta("melon_stem", "melancia", "Fazenda de Melancia", ["melancia", "melon", "comida"])
    fruta("pumpkin_stem", "abobora", "Fazenda de Abóbora", ["abobora", "pumpkin"])
    lava()
    fornalha()
    torre_mobs()
    criadouro()
    horta()
    FARMS["ferro (ja existente)"] = (ferro(), None)
    states = load_states()
    ok = all([check(n, b, states) for n, (b, _) in FARMS.items()])
    if not ok:
        sys.exit("Farm com erro: nada foi gravado.")
    for n, (b, meta) in FARMS.items():
        if meta:
            save("farms", n, b, meta)
    with zipfile.ZipFile(JAR) as zf:
        sheet = Image.new("RGBA", (5 * 350 + 10, 2 * 375 + 10), (26, 32, 40, 255))
        d = ImageDraw.Draw(sheet)
        for i, (n, (b, _)) in enumerate(FARMS.items()):
            x, y = 10 + i % 5 * 350, 10 + i // 5 * 375
            sheet.alpha_composite(iso(zf, b), (x, y + 20))
            d.text((x + 6, y + 4), n, fill=(230, 246, 250, 255))
    out = os.path.join(HERE, "previa_farms.png")
    sheet.save(out)
    print("previa ->", out)


if __name__ == "__main__":
    main()
