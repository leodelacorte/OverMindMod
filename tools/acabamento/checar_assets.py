"""
Area 9 da beleza (acabamento): procura tudo que vira "textura faltando" (xadrez roxo e preto) ou modelo vazio no jogo.
  - blockstate -> modelo que nao existe
  - modelo -> parent que nao existe, textura que nao existe, "#chave" que nao foi definida
  - modelo OBJ -> .mtl que nao existe; .mtl -> textura que nao existe
  - item registrado (lang item.modtek.* / block.modtek.*) sem modelo de item
Modelos e texturas do vanilla sao conferidos no client-extra.jar do Gradle (local).
Uso: python tools/acabamento/checar_assets.py   (0 problemas = ok)
"""
import glob
import json
import os
import re
import sys
import zipfile

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets")
JAR = os.path.join(os.path.expanduser("~"), ".gradle", "caches", "forge_gradle", "minecraft_repo", "versions", "1.20.1", "client-extra.jar")
VANILLA = set(zipfile.ZipFile(JAR).namelist()) if os.path.exists(JAR) else set()
# blocos sem item de proposito (so existem como efeito: a Luz Solida e criada pelo poder Fotonico)
SEM_ITEM = {"solid_light"}
FORGE_PARENTS = {"forge:item/default", "forge:item/default-tool", "builtin/generated", "builtin/entity", "forge:block/default"}


def split(rl, default_ns="minecraft"):
    ns, _, p = rl.partition(":") if ":" in rl else (default_ns, "", rl)
    return ns, p


def exists(kind, rl, ext):
    ns, p = split(rl)
    rel = f"assets/{ns}/{kind}/{p}{ext}"
    return os.path.exists(os.path.join(A, ns, kind, p + ext)) or rel in VANILLA


def load_model(rl):
    ns, p = split(rl)
    f = os.path.join(A, ns, "models", p + ".json")
    if os.path.exists(f):
        return json.load(open(f, encoding="utf-8"))
    rel = f"assets/{ns}/models/{p}.json"
    if rel in VANILLA:
        return json.loads(zipfile.ZipFile(JAR).read(rel))
    return None


def textures_of(rl, seen=None):
    """Junta as texturas do modelo e dos pais (o filho manda)."""
    seen = seen or set()
    if rl in seen:
        return {}, None
    seen.add(rl)
    m = load_model(rl)
    if m is None:
        return {}, None
    tex = {}
    par = m.get("parent")
    if par and par not in FORGE_PARENTS:
        tex, _ = textures_of(par if ":" in par else "minecraft:" + par, seen)
    tex.update(m.get("textures", {}))
    return tex, m


def main():
    probs = []
    for f in sorted(glob.glob(os.path.join(A, "modtek", "blockstates", "*.json"))):
        bs = json.load(open(f, encoding="utf-8"))
        refs = []
        for v in bs.get("variants", {}).values():
            refs += [x["model"] for x in (v if isinstance(v, list) else [v])]
        for part in bs.get("multipart", []):
            ap = part["apply"]
            refs += [x["model"] for x in (ap if isinstance(ap, list) else [ap])]
        for r in set(refs):
            if not exists("models", r, ".json"):
                probs.append(f"blockstate {os.path.basename(f)}: modelo {r} nao existe")
    for f in sorted(glob.glob(os.path.join(A, "modtek", "models", "**", "*.json"), recursive=True)):
        rel = os.path.relpath(f, os.path.join(A, "modtek", "models")).replace("\\", "/")[:-5]
        rl = "modtek:" + rel
        m = json.load(open(f, encoding="utf-8"))
        par = m.get("parent")
        if par and par not in FORGE_PARENTS and not exists("models", par if ":" in par else "minecraft:" + par, ".json"):
            probs.append(f"modelo {rel}: parent {par} nao existe")
        if m.get("loader") == "forge:obj":
            mtl_ok = os.path.exists(f[:-5] + ".mtl") or "model" in m
            objf = m.get("model")
            ons, op = split(objf) if objf else ("", "")
            if objf and not os.path.exists(os.path.join(A, ons, op)):
                probs.append(f"modelo {rel}: obj {objf} nao existe")
            continue
        tex, _ = textures_of(rl)
        for k, v in tex.items():
            if v.startswith("#"):
                if v[1:] not in tex:
                    probs.append(f"modelo {rel}: textura {k} -> {v} sem definicao")
                continue
            if not exists("textures", v, ".png"):
                probs.append(f"modelo {rel}: textura {v} nao existe")
        for el in m.get("elements", []):
            for face, d in el.get("faces", {}).items():
                t = d.get("texture", "")
                if t.startswith("#") and t[1:] not in tex:
                    probs.append(f"modelo {rel}: face {face} usa {t} sem definicao")
                    break
    for mtl in sorted(glob.glob(os.path.join(A, "modtek", "models", "**", "*.mtl"), recursive=True)):
        for line in open(mtl, encoding="utf-8"):
            if line.startswith("map_Kd"):
                t = line.split(None, 1)[1].strip()
                if t.startswith("#"):
                    continue
                if not exists("textures", t, ".png"):
                    probs.append(f"mtl {os.path.basename(mtl)}: textura {t} nao existe")
    lang = json.load(open(os.path.join(A, "modtek", "lang", "pt_br.json"), encoding="utf-8"))
    for k in lang:
        mm = re.fullmatch(r"(item|block)\.modtek\.([a-z0-9_]+)", k)
        if mm and mm.group(2) not in SEM_ITEM and not os.path.exists(os.path.join(A, "modtek", "models", "item", mm.group(2) + ".json")):
            if mm.group(1) == "item" or os.path.exists(os.path.join(A, "modtek", "blockstates", mm.group(2) + ".json")):
                probs.append(f"item {mm.group(2)}: sem modelo de item")
    for p in probs:
        print(p)
    print(f"TOTAL: {len(probs)} problema(s)")
    return len(probs)


if __name__ == "__main__":
    sys.exit(1 if main() else 0)
