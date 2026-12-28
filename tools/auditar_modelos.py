"""
Auditoria dos modelos do ModTek: lista o que esta fora do padrao visual (docs/ESTILO_VISUAL.md).

Confere em todo modelo de bloco (seguindo o "parent"):
  - medidas fora da grade de meio pixel (0,5);
  - textura com densidade diferente de 32 px por bloco (UV de 16 unidades sobre textura de W px);
  - modelo que nao enche o bloco mas o bloco nao tem forma propria (colisao de cubo inteiro);
  - modelo "caixa lisa": poucos elementos (menos de 4) em bloco que nao e de construcao.
Gera tools/auditoria_modelos.txt. Uso: python tools/auditar_modelos.py
"""
import glob
import json
import os
import re

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek")
JAVA = os.path.join(ROOT, "src", "main", "java", "com", "modtek")
CONSTRUCAO = re.compile(r"(_beam|_glass|_grate|_lamp|_panel|_slab|_stairs|_railing|_tiles|_ore|casing|cable|pipe|bud|cluster|budding)")


def ler(rel):
    ns, _, p = rel.partition(":") if ":" in rel else ("modtek", "", rel)
    if ns != "modtek":
        return None
    f = os.path.join(A, "models", p + ".json")
    if not os.path.exists(f):
        return None
    with open(f, encoding="utf-8") as h:
        return json.load(h)


def resolve(rel):
    m, tex, els = ler(rel), {}, None
    guard = 0
    while m and guard < 8:
        tex = {**m.get("textures", {}), **tex}
        if els is None and "elements" in m:
            els = m["elements"]
        par = m.get("parent")
        if m.get("loader") or not par:
            break
        m, guard = ler(par), guard + 1
    return tex, els or []


def tex_size(ref):
    if not ref or ref.startswith("#") or ":" in ref and not ref.startswith("modtek:"):
        return None
    f = os.path.join(A, "textures", ref.split(":")[-1] + ".png")
    return Image.open(f).size if os.path.exists(f) else None


def modelos_do_bloco(bs):
    out = set()
    def walk(o):
        if isinstance(o, dict):
            if "model" in o and isinstance(o["model"], str):
                out.add(o["model"].replace("modtek:", ""))
            for v in o.values():
                walk(v)
        elif isinstance(o, list):
            for v in o:
                walk(v)
    walk(bs)
    return out


def tem_forma(bloco):
    """Procura no Java se a classe do bloco define getShape (ou usa uma base que define)."""
    reg = open(os.path.join(JAVA, "core", "ModBlocks.java"), encoding="utf-8").read()
    m = re.search(r'"%s",\s*\(\)\s*->\s*new\s+([\w.]+)' % re.escape(bloco), reg)
    if not m:
        return None
    cls = m.group(1).split(".")[-1]
    if cls in ("Block", "GlassBlock", "AmethystClusterBlock", "SlabBlock", "StairBlock"):
        return False
    for f in glob.glob(os.path.join(JAVA, "**", cls + ".java"), recursive=True):
        src = open(f, encoding="utf-8").read()
        if "getShape" in src:
            return True
        ext = re.search(r"extends\s+(\w+)", src)
        if ext and ext.group(1) in ("MachineBlock", "DcMachineBlock", "PairPart", "TallPart"):
            return True
    return False


def main():
    linhas, cont = [], {"grade": 0, "densidade": 0, "colisao": 0, "lisa": 0}
    for f in sorted(glob.glob(os.path.join(A, "blockstates", "*.json"))):
        bloco = os.path.basename(f)[:-5]
        bs = json.load(open(f, encoding="utf-8"))
        probs, caixa, n_el = [], [16, 16, 16, 0, 0, 0], 0
        for mod in sorted(modelos_do_bloco(bs)):
            tex, els = resolve(mod)
            n_el += len(els)
            fora = 0
            for e in els:
                for v in e["from"] + e["to"]:
                    # ate 0,03 de desvio e o empurrao anti-piscar (fix_zfight): de proposito
                    if not e.get("rotation") and abs(v * 2 - round(v * 2)) > 0.061:
                        fora += 1
                for i in range(3):
                    caixa[i] = min(caixa[i], e["from"][i])
                    caixa[3 + i] = max(caixa[3 + i], e["to"][i])
            if fora:
                probs.append(f"grade: {mod} tem {fora} medidas fora do meio pixel")
                cont["grade"] += 1
            for k, ref in tex.items():
                if k == "particle":
                    continue
                sz = tex_size(ref)
                if sz and sz[0] < 32 and not CONSTRUCAO.search(bloco):
                    probs.append(f"densidade: {mod} usa {ref} com {sz[0]}x{sz[1]} px (padrao 32+)")
                    cont["densidade"] += 1
                    break
        cheio = caixa[:3] == [0, 0, 0] and caixa[3:] == [16, 16, 16]
        if n_el and not cheio and not CONSTRUCAO.search(bloco) and tem_forma(bloco) is False:
            probs.append("colisao: modelo nao enche o bloco mas a colisao e um cubo inteiro")
            cont["colisao"] += 1
        if 0 < n_el < 4 and not CONSTRUCAO.search(bloco):
            probs.append(f"lisa: so {n_el} elementos")
            cont["lisa"] += 1
        if probs:
            linhas.append(bloco + "\n  - " + "\n  - ".join(probs))
    resumo = ", ".join(f"{k}: {v}" for k, v in cont.items())
    out = os.path.join(ROOT, "tools", "auditoria_modelos.txt")
    with open(out, "w", encoding="utf-8") as h:
        h.write("Auditoria de modelos (" + resumo + ")\n\n" + "\n".join(linhas) + "\n")
    print(resumo)
    print("\n".join(linhas))


if __name__ == "__main__":
    main()
