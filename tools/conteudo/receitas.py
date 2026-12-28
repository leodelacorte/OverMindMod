"""Le as receitas e tags do jogo (cache do Gradle) e do mod. Usado por checar_lucro.py e checar_alcance.py."""
import collections, glob, json, os, sys, zipfile

R = "src/main/resources/data/"
tags, rec = collections.defaultdict(set), {}


def add_tag(ns, p, d):
    for v in d.get("values", []):
        tags[ns + ":" + p].add(v if isinstance(v, str) else v["id"])


def load(ns, kind, name, d):
    if kind == "tags/items": add_tag(ns, name[:-5], d)
    elif kind == "recipes" and "type" in d: rec[ns + ":" + name[:-5]] = d


def split(path):
    parts = path.split("/")
    if len(parts) > 2 and parts[1] == "recipes": return parts[0], "recipes", "/".join(parts[2:])
    if len(parts) > 3 and parts[1] == "tags" and parts[2] == "items": return parts[0], "tags/items", "/".join(parts[3:])
    return None


vanilla = forge = False
for j in sorted(glob.glob(os.path.expanduser("~/.gradle/caches/**/*.jar"), recursive=True)):
    if "1.20.1" not in j: continue
    try: z = zipfile.ZipFile(j)
    except Exception: continue
    names = z.namelist()
    has_v, has_f = "data/minecraft/recipes/iron_block.json" in names, "data/forge/tags/items/ingots.json" in names
    if not (has_v and not vanilla or has_f and not forge): continue
    vanilla |= has_v; forge |= has_f
    for x in names:
        s = split(x[5:]) if x.startswith("data/") and x.endswith(".json") else None
        if s and s[0] in ("minecraft", "forge"): load(*s, json.loads(z.read(x)))
if not vanilla: sys.exit("nao achei as receitas do jogo no cache do Gradle")
for f in glob.glob(R + "**/*.json", recursive=True):
    s = split(f.replace("\\", "/")[len(R):])
    if s: load(*s, json.load(open(f, encoding="utf-8")))


def expand(tag, seen=()):
    out = set()
    for v in tags.get(tag, ()):
        if not v.startswith("#"): out.add(v)
        elif v not in seen: out |= expand(v[1:], seen + (v,))
    return out


def options(i):
    if isinstance(i, list): return set().union(*map(options, i)) if i else set()
    if "item" in i: return {i["item"]}
    if "tag" in i: return expand(i["tag"])
    return options(i["ingredient"]) if "ingredient" in i else set()


def stack(r):
    return (r, 1) if isinstance(r, str) else (r.get("item") or r.get("id"), r.get("count", 1))


rows, unread = [], collections.Counter()
KEEP = {"minecraft:water_bucket": "minecraft:bucket", "minecraft:lava_bucket": "minecraft:bucket", "minecraft:milk_bucket": "minecraft:bucket"}
for name, d in rec.items():
    ty, ins, outs = d["type"], [], []
    try:
        if ty.endswith("crafting_shaped") or "pattern" in d:
            n = collections.Counter("".join(d["pattern"]).replace(" ", ""))
            ins = [(options(d["key"][k]), c) for k, c in n.items()]
        elif "ingredients" in d: ins = [(options(i), i.get("count", 1) if isinstance(i, dict) else 1) for i in d["ingredients"]]
        elif "input" in d: ins = [(options(d["input"]), d.get("count", 1))]
        elif "ingredient" in d: ins = [(options(d["ingredient"]), 1)]
        if "result" in d:
            it, c = stack(d["result"])
            outs = [(it, d.get("count", 1) if isinstance(d["result"], str) else c)]
        if "byproduct" in d: outs.append((stack(d["byproduct"])[0], stack(d["byproduct"])[1] * min(1, 2 * d.get("chance", .5))))
    except (KeyError, TypeError, AttributeError): ins = []
    if not ins or not outs or any(not o for o, _ in ins):
        unread[ty] += 1
        continue
    rows.append((name, ins, outs))
