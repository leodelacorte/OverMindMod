"""Ajudantes dos scripts de conteudo: editar Java por trecho exato, textos pt/en e receitas."""
import json, os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
S = os.path.join(ROOT, "src/main/java/com/modtek/")
RES = os.path.join(ROOT, "src/main/resources")
A = os.path.join(RES, "assets/modtek")
D = os.path.join(RES, "data/modtek")


def sub(f, old, new, count=1):
    p = os.path.join(S, f)
    t = open(p, encoding="utf-8", newline="").read()
    crlf = "\r\n" in t
    t = t.replace("\r\n", "\n")
    assert t.count(old) == count, (f, old, t.count(old))
    t = t.replace(old, new)
    open(p, "w", encoding="utf-8", newline="").write(t.replace("\n", "\r\n") if crlf else t)


def java(f, text):
    p = os.path.join(S, f)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, "w", encoding="utf-8", newline="\n").write(text.lstrip("\n"))


def lang(entries):
    """entries: chave -> (pt, en). Acrescenta no fim dos dois arquivos; nao duplica chave."""
    for i, name in enumerate(["pt_br", "en_us"]):
        p = os.path.join(A, "lang", name + ".json")
        t = open(p, encoding="utf-8", newline="").read()
        nl = "\r\n" if "\r\n" in t else "\n"
        have = json.loads(t)
        new = [(k, v[i]) for k, v in entries.items() if k not in have]
        if not new:
            continue
        body = t.rstrip()[:-1].rstrip() + "," + nl
        body += ("," + nl).join("  %s: %s" % (json.dumps(k), json.dumps(v, ensure_ascii=False)) for k, v in new) + nl + "}" + nl
        json.loads(body)
        open(p, "w", encoding="utf-8", newline="").write(body)


def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=1, ensure_ascii=False)
        f.write("\n")


def ing(v):
    if v.startswith("#"):
        return {"tag": v[1:]}
    return {"item": v if ":" in v else "modtek:" + v}


def bench(name, pattern, key, result=None, count=1, kind="modtek:assembly"):
    wj(os.path.join(D, "recipes", name + ".json"), {"type": kind, "category": "misc", "pattern": pattern,
       "key": {k: ing(v) for k, v in key.items()},
       "result": {"item": ing(result or name)["item"], "count": count}})
