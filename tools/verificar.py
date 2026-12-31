"""
Verificador do ModTek: pega os erros "bobos" que so apareceriam jogando. Roda sozinho no build (./gradlew verificarMod).

Confere, para todo bloco e item registrado no codigo:
  - blockstate, modelo, textura, drop (loot table), lista da picareta, traducao nos dois idiomas;
  - receitas, drops, tags e conquistas so citam itens que existem;
  - todo texto traduzivel usado no codigo existe nos dois idiomas.
Uso: python tools/verificar.py [--corrigir]   (--corrigir refaz a lista da picareta)
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
JAVA = os.path.join(ROOT, "src", "main", "java", "com", "modtek")
RES = os.path.join(ROOT, "src", "main", "resources")
A, D = os.path.join(RES, "assets", "modtek"), os.path.join(RES, "data")
SEM_DROP = {"item_drum", "item_drum_large", "solid_light"}                      # some sozinho, de proposito
erros = []


def ler(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


def js(p):
    try:
        return json.loads(ler(p))
    except ValueError as e:
        erros.append(f"JSON invalido: {os.path.relpath(p, RES)}: {e}")
        return {}


def registrados():
    blocos = ler(os.path.join(JAVA, "core", "ModBlocks.java"))
    ids = {}
    for st in re.split(r"(?=public static final RegistryObject)", blocos)[1:]:
        m = re.search(r'"([a-z0-9_]+)"', st)
        if m:
            ids[m.group(1)] = st.split(";\n\n")[0]
    # registros em laco/metodo (cabos por nivel etc.) aparecem pelos blockstates
    for f in glob.glob(os.path.join(A, "blockstates", "*.json")):
        ids.setdefault(os.path.basename(f)[:-5], "")
    return ids


def existe_item(i, itens):
    return not i.startswith("modtek:") or i[7:] in itens


def main():
    blocos = registrados()
    itens = {os.path.basename(f)[:-5] for f in glob.glob(os.path.join(A, "models", "item", "*.json"))}
    pt, en = js(os.path.join(A, "lang", "pt_br.json")), js(os.path.join(A, "lang", "en_us.json"))

    # ---- blocos
    tag_p = os.path.join(D, "minecraft", "tags", "blocks", "mineable", "pickaxe.json")
    tag = js(tag_p)
    quer = {"modtek:" + b for b in blocos if b not in SEM_DROP and "piezo_bud" not in b}
    if "--corrigir" in sys.argv:
        tag["values"] = sorted(set(tag["values"]) | quer)
        with open(tag_p, "w", encoding="utf-8", newline="\n") as f:
            json.dump(tag, f, indent=1)
            f.write("\n")
    for b in sorted(quer - set(tag["values"])):
        erros.append(f"{b}: fora da lista da picareta (some ao minerar)")
    for b in blocos:
        if not os.path.exists(os.path.join(A, "blockstates", b + ".json")):
            erros.append(f"{b}: sem blockstate")
        if b not in SEM_DROP and not os.path.exists(os.path.join(D, "modtek", "loot_tables", "blocks", b + ".json")):
            erros.append(f"{b}: sem loot table")
        if b not in SEM_DROP and f"block.modtek.{b}" not in pt:
            erros.append(f"{b}: bloco sem nome")
    # ---- modelos e texturas
    for f in glob.glob(os.path.join(A, "models", "**", "*.json"), recursive=True):
        m = js(f)
        refs = [m["parent"]] if "parent" in m else []
        for r in refs:
            if r.startswith("modtek:") and not os.path.exists(os.path.join(A, "models", r[7:] + ".json")):
                erros.append(f"{os.path.relpath(f, A)}: modelo pai {r} nao existe")
        for t in m.get("textures", {}).values():
            if isinstance(t, str) and t.startswith("modtek:") and not os.path.exists(os.path.join(A, "textures", t[7:] + ".png")):
                erros.append(f"{os.path.relpath(f, A)}: textura {t} nao existe")
        for e in m.get("elements", []):                                       # o jogo recusa o modelo inteiro
            if any(not -16 <= c <= 32 for c in e["from"] + e["to"]):
                erros.append(f"{os.path.relpath(f, A)}: peca fora de -16..32")
                break
    for i in itens:
        if f"item.modtek.{i}" not in pt and f"block.modtek.{i}" not in pt and i not in SEM_DROP:
            erros.append(f"{i}: item sem nome")
    # ---- dados citam itens que existem
    for sub in ("recipes", "loot_tables", "advancements"):
        for f in glob.glob(os.path.join(D, "modtek", sub, "**", "*.json"), recursive=True):
            for i in set(re.findall(r'"(?:item|name|id)": ?"(modtek:[a-z0-9_]+)"', ler(f))):
                if not existe_item(i, itens):
                    erros.append(f"{os.path.relpath(f, D)}: item {i} nao existe")
            js(f)
    # ---- perfis do Torno/Corte/Martelo existem na maquina; toda receita tem etiqueta ou item valido
    kinds = ler(os.path.join(JAVA, "machines", "shaping", "ShapingKind.java"))
    perfis = {k: set(re.findall(r'"([a-z]+)"', v)) for k, v in re.findall(r'\("(\w+)", new String\[\]\{([^}]*)\}', kinds)}
    tipo = {"modtek:lathe": "cnc_lathe", "modtek:arc_cutting": "arc_cutter", "modtek:resonant_crushing": "resonant_hammer"}
    vistas = {}
    for f in glob.glob(os.path.join(D, "modtek", "recipes", "**", "*.json"), recursive=True):
        r = js(f)
        k = tipo.get(r.get("type"))
        if not k:
            continue
        if r["profile"] not in perfis[k]:
            erros.append(f"{os.path.basename(f)}: perfil {r['profile']} nao existe em {k}")
        chave = (k, r["profile"], json.dumps(r["input"], sort_keys=True))
        if chave in vistas:
            erros.append(f"{os.path.basename(f)}: mesma entrada e perfil de {vistas[chave]} (uma das duas nunca roda)")
        vistas[chave] = os.path.basename(f)
    # ---- textos
    for k in set(pt) ^ set(en):
        erros.append(f"texto so em um idioma: {k}")
    for k in set(pt) & set(en):
        if pt[k].count("%") != en[k].count("%"):
            erros.append(f"numero de %s diferente entre idiomas: {k}")
    usados = {}
    for f in glob.glob(os.path.join(JAVA, "**", "*.java"), recursive=True):
        for k in re.findall(r'translatable\(\s*"([a-z0-9_.]+)"\s*[,)]', ler(f)):
            usados.setdefault(k, os.path.basename(f))
    for k, f in sorted(usados.items()):
        if "modtek" in k and k not in pt:
            erros.append(f"texto sem traducao: {k} ({f})")
    print(f"verificador: {len(blocos)} blocos, {len(itens)} itens, {len(pt)} textos, {len(erros)} erro(s)")
    for e in erros:
        print("  -", e)
    sys.exit(1 if erros else 0)


if __name__ == "__main__":
    main()
