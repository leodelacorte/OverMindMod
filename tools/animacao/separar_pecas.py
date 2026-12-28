"""Rodada A da beleza: separa as pecas moveis dos modelos JSON parados e corrige as faces que piscam.

Para cada bloco, o modelo inteiro continua sendo o do item (icone). O bloco no mundo passa a usar `<nome>_base`
(so o que fica parado) e o renderizador desenha `<nome>_<peca>` girando. Os eixos estao em MovingRenderers.java.
Uso: python tools/animacao/separar_pecas.py
"""
import copy, json, os, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
MOD = os.path.join(ROOT, "src/main/resources/assets/modtek")
sys.path.insert(0, os.path.join(ROOT, "tools", "era1"))
from era1 import fix_zfight  # noqa: E402

# bloco -> {peca: indices dos elementos que se movem juntos}
SPLIT = {
    "security_camera": {"cabeca": range(3, 11)},          # gira para o jogador (pivo no pescoco 8,8,8)
    "uplink_antenna": {"prato": range(14, 29)},           # prato varre o ceu (eixo Y em 8,_,8)
    "resonant_bell": {"sino": range(3, 8)},               # balanca preso na travessa (8,13,8)
}


def load(name):
    with open(os.path.join(MOD, "models/block", name + ".json"), encoding="utf-8") as f:
        return json.load(f)


def save(name, model):
    with open(os.path.join(MOD, "models/block", name + ".json"), "w", encoding="utf-8") as f:
        json.dump(model, f, indent=1)


def split(block, parts):
    full = load(block)
    moving = set()
    for part, idx in parts.items():
        idx = list(idx)
        moving |= set(idx)
        m = copy.deepcopy(full)
        m["elements"] = [full["elements"][i] for i in idx]
        save(block + "_" + part, m)
    base = copy.deepcopy(full)
    base["elements"] = [e for i, e in enumerate(full["elements"]) if i not in moving]
    save(block + "_base", base)
    # o bloco colocado usa a base; o item continua com o modelo inteiro
    path = os.path.join(MOD, "blockstates", block + ".json")
    with open(path, encoding="utf-8") as f:
        txt = f.read()
    txt = txt.replace('"modtek:block/%s"' % block, '"modtek:block/%s_base"' % block)
    with open(path, "w", encoding="utf-8") as f:
        f.write(txt)
    item = os.path.join(MOD, "models/item", block + ".json")
    if not os.path.exists(item) or "_base" in open(item, encoding="utf-8").read():
        with open(item, "w", encoding="utf-8") as f:
            json.dump({"parent": "modtek:block/" + block}, f, indent=1)
    print("ok", block, "->", list(parts))


def zfight(name):
    m = load(name)
    fix_zfight(m["elements"])
    save(name, m)
    print("zfight corrigido", name)


if __name__ == "__main__":
    for b, p in SPLIT.items():
        split(b, p)
    for n in ("supercritical_rotor_core", "surgical_chamber"):
        zfight(n)
