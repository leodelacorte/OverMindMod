"""
Biblioteca de simulacao da Fase 1: grava data/modtek/simulations/<pasta>/<nome>.nbt (formato do Bloco de
Estrutura do vanilla, DataVersion 3465 = 1.20.1) + <nome>.json. Escritor NBT proprio (sem dependencias).

Pastas (minusculas: caminho de recurso do Minecraft): farms/, maquinas_do_mod/.
Uso: python tools/simulacoes/gerar_simulacoes.py
"""
import gzip
import io
import json
import os
import struct

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(ROOT, "src", "main", "resources", "data", "modtek", "simulations")


# ------------------------------------------------------------------ NBT (so o necessario)
def _str(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def _payload(tag):
    kind, val = tag
    if kind == 3:
        return struct.pack(">i", val)
    if kind == 8:
        return _str(val)
    if kind == 9:
        sub, items = val
        return struct.pack(">bi", sub, len(items)) + b"".join(_payload((sub, v)) for v in items)
    if kind == 10:
        out = b""
        for k, t in val.items():
            out += struct.pack(">b", t[0]) + _str(k) + _payload(t)
        return out + b"\x00"
    raise ValueError(kind)


INT = lambda v: (3, v)
STR = lambda v: (8, v)
COMP = lambda d: (10, d)
LIST = lambda sub, items: (9, (sub, items))


def write_structure(path, blocks):
    """blocks: {(x, y, z): "id[prop=val,...]"} -> .nbt gzip."""
    xs, ys, zs = zip(*blocks)
    size = (max(xs) + 1, max(ys) + 1, max(zs) + 1)
    palette, idx = [], {}
    for st in blocks.values():
        if st not in idx:
            idx[st] = len(palette)
            palette.append(st)

    def pal(st):
        name, _, props = st.partition("[")
        d = {"Name": STR(name if ":" in name else "minecraft:" + name)}
        if props:
            d["Properties"] = COMP({k: STR(v) for k, v in (p.split("=") for p in props.rstrip("]").split(","))})
        return d
    root = {
        "DataVersion": INT(3465),
        "size": LIST(3, list(size)),
        "palette": LIST(10, [pal(p) for p in palette]),
        "blocks": LIST(10, [{"pos": LIST(3, list(p)), "state": INT(idx[s])} for p, s in sorted(blocks.items())]),
        "entities": LIST(10, []),
    }
    raw = struct.pack(">b", 10) + _str("") + _payload(COMP(root))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    buf = io.BytesIO()
    with gzip.GzipFile(fileobj=buf, mode="wb", mtime=0) as gz:
        gz.write(raw)
    with open(path, "wb") as fh:
        fh.write(buf.getvalue())


def save(folder, name, blocks, meta):
    base = os.path.join(OUT, folder, name)
    write_structure(base + ".nbt", blocks)
    with open(base + ".json", "w", encoding="utf-8", newline="\n") as fh:
        json.dump(meta, fh, indent=1, ensure_ascii=False)
    print(f"  {folder}/{name}: {len(blocks)} blocos")


def box(b, x0, y0, z0, x1, y1, z1, st, hollow=False):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                if hollow and x0 < x < x1 and z0 < z < z1:
                    continue
                b[(x, y, z)] = st


# ------------------------------------------------------------------ Farms/
def ferro():
    b = {}
    box(b, 0, 0, 0, 8, 0, 8, "stone_bricks")                  # fundacao
    b[(4, 1, 4)] = "chest[facing=north]"                       # coleta
    box(b, 3, 1, 3, 5, 1, 5, "stone_bricks", hollow=True)
    box(b, 0, 2, 0, 8, 2, 8, "smooth_stone")                   # plataforma de spawn
    b[(4, 2, 4)] = "hopper[facing=down]"                       # funil no centro -> bau
    box(b, 0, 3, 0, 8, 4, 8, "glass", hollow=True)             # parede para a agua
    for x, z in ((1, 1), (7, 1), (1, 7), (7, 7)):              # agua empurra os golems para o centro
        b[(x, 3, z)] = "water"
    b[(4, 4, 4)] = "oak_fence_gate[facing=north,open=true]"    # portao aberto segura a lava (lamina de lava)
    b[(4, 5, 4)] = "lava"
    box(b, 3, 5, 3, 5, 5, 5, "glass", hollow=True)
    # capsula dos aldeoes (3 camas + 3 composteiras) e do zumbi, em cima
    box(b, 1, 7, 1, 7, 7, 7, "glass")
    box(b, 1, 8, 1, 7, 10, 7, "glass", hollow=True)
    for i, x in enumerate((2, 4, 6)):
        b[(x, 8, 2)] = "white_bed[facing=north,part=head]"
        b[(x, 8, 3)] = "white_bed[facing=north,part=foot]"
        b[(x, 8, 6)] = "composter"
    box(b, 3, 11, 3, 5, 11, 5, "glass")                        # caixa do zumbi
    box(b, 3, 12, 3, 5, 13, 5, "glass", hollow=True)
    box(b, 1, 11, 1, 7, 11, 7, "glass")
    save("farms", "ferro", b, {
        "name": "Fazenda de Ferro (lâmina de lava)",
        "description": "Golems nascem na plataforma, a água leva até o centro, a lava na altura da cabeça mata e o ferro cai no funil.",
        "tags": ["ferro", "iron", "golem", "farm", "fazenda"],
        "notes": ["Coloque 3 aldeões na cápsula de vidro (camas + composteiras).",
                  "Coloque 1 zumbi na caixa de vidro de cima (com nome, para não sumir).",
                  "Construa a pelo menos 24 blocos de outras vilas e camas."]})
    return b


# ------------------------------------------------------------------ Maquinas_do_Mod/ (multiblocos da Era 2)
M = "modtek:"


def torre_cristalizacao():
    b = {}
    for x in range(3):
        for z in range(3):
            b[(x, 0, z)] = M + "crystallizer_base"
            for y in range(1, 5):
                if (x, z) != (1, 1):
                    b[(x, y, z)] = M + "crystallizer_glass"
            b[(x, 5, z)] = M + ("crystallizer_thermal_core" if (x, z) == (1, 1) else "crystallizer_top_cap")
    b[(1, 0, 0)] = M + "crystallizer_controller[facing=north]"
    b[(2, 0, 1)] = M + "crystallizer_fluid_in"
    b[(0, 0, 1)] = M + "crystallizer_item_out"
    b[(1, 0, 2)] = M + "crystallizer_energy_port"
    save("maquinas_do_mod", "torre_cristalizacao", b, {
        "name": "Torre de Cristalização Reativa", "description": "Multibloco 3x6x3 da Era 2. O controlador fica no centro da frente da base, virado para fora.",
        "tags": ["cristal", "era 2", "multibloco", "energia"], "notes": ["Centro das camadas 1 a 4 fica vazio (coluna de solução)."]})


def camara_supercritica():
    b = {}
    for x in range(3):
        for z in range(3):
            b[(x, 0, z)] = M + "supercritical_compressor_base"
            for y in (1, 2, 3):
                if (x, z) != (1, 1):
                    b[(x, y, z)] = M + "supercritical_reinforced_glass"
            b[(x, 4, z)] = M + "supercritical_radiator"
    b[(1, 2, 1)] = M + "supercritical_rotor_core"
    b[(1, 0, 0)] = M + "supercritical_controller[facing=north]"
    b[(2, 0, 1)] = M + "supercritical_fluid_port"
    b[(0, 0, 1)] = M + "supercritical_energy_port"
    save("maquinas_do_mod", "camara_supercritica", b, {
        "name": "Câmara Supercrítica", "description": "Multibloco 3x5x3 da Era 2: turbina de CO2 supercrítico com rotor no centro.",
        "tags": ["supercritico", "co2", "turbina", "era 2", "multibloco"], "notes": ["Centro das camadas 1 e 3 fica vazio; o rotor vai no meio."]})


def reator_arco():
    b = {}
    for x in range(3):
        for z in range(3):
            b[(x, 0, z)] = M + "arc_reactor_base"
            for y in (1, 2, 3):
                if (x, z) != (1, 1):
                    b[(x, y, z)] = M + "arc_reactor_glass"
            b[(x, 4, z)] = M + "arc_reactor_cooling_cap"
    b[(1, 1, 1)] = M + "arc_reactor_electrode[vertical_direction=up]"
    b[(1, 3, 1)] = M + "arc_reactor_electrode[vertical_direction=down]"
    b[(1, 0, 0)] = M + "arc_reactor_controller[facing=north]"
    b[(2, 0, 1)] = M + "arc_reactor_gas_port"
    b[(0, 0, 1)] = M + "arc_reactor_energy_port"
    b[(1, 0, 2)] = M + "arc_reactor_coolant_port"
    save("maquinas_do_mod", "reator_arco", b, {
        "name": "Reator de Arco", "description": "Multibloco 3x5x3 da Era 2: arco elétrico entre dois eletrodos em gás nobre.",
        "tags": ["arco", "plasma", "gas", "era 2", "multibloco"], "notes": ["O espaço entre os eletrodos (camada 2, centro) fica vazio."]})


def usina_eletroquimica():
    b = {}
    for x in range(5):
        for z in range(3):
            interior = z == 1 and 1 <= x <= 3
            b[(x, 0, z)] = M + "electrochem_tank_base"
            for y in (1, 2):
                if not interior:
                    b[(x, y, z)] = M + "electrochem_glass"
            b[(x, 3, z)] = M + ("electrochem_electrode_rack" if interior else "electrochem_exhaust")
    b[(2, 3, 0)] = M + "electrochem_plate_feeder"
    b[(2, 0, 0)] = M + "electrochem_controller[facing=north]"
    b[(3, 0, 0)] = M + "electrochem_fluid_in"
    b[(1, 0, 0)] = M + "electrochem_fluid_out"
    b[(2, 0, 2)] = M + "electrochem_energy_port"
    save("maquinas_do_mod", "usina_eletroquimica", b, {
        "name": "Usina Eletroquímica", "description": "Multibloco 5x4x3 da Era 2: banho ácido com placas de metal (pilha gigante).",
        "tags": ["acido", "pilha", "bateria", "era 2", "multibloco"], "notes": ["O tanque interno (3x2x1) fica vazio para o banho."]})


if __name__ == "__main__":
    print("Simulacoes ->", OUT)
    ferro()
    torre_cristalizacao()
    camara_supercritica()
    reator_arco()
    usina_eletroquimica()
