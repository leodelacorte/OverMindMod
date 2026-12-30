"""Relevo nas pecas de maquina que ainda eram lisas: tubo de itens, Camara de Colisao e Pedra de Revestimento.
Uso: python tools/beleza_fases/antigas.py  (pode rodar de novo: o que ele mesmo criou e marcado e refeito)."""
import json
import os

from modelos import A, box

B = os.path.join(A, "models", "block")


def ler(n):
    with open(os.path.join(B, n + ".json"), encoding="utf-8") as f:
        return json.load(f)


def gravar(n, m):
    with open(os.path.join(B, n + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(m, f, indent=1)
        f.write("\n")


def relevo(nome, textura, borda, placa, tipo=None):
    """Cubo inteiro por dentro e o relevo para FORA (meio pixel): nao precisa mudar a oclusao do bloco."""
    nucleo = box(0, 0, 0, 16, 16, 16, "all", cheia=("north", "south", "east", "west", "up", "down"))
    for f in nucleo["faces"]:
        nucleo["faces"][f]["cullface"] = f
    els, o = [nucleo], -0.4
    for a in (o, 13.4):
        for b in (o, 13.4):
            els += [box(a, o, b, a + 3, 16.4, b + 3, "borda"), box(2.6, a, b, 13.4, a + 3, b + 3, "borda"),
                    box(b, a, 2.6, b + 3, a + 3, 13.4, "borda")]
    if placa:                                                            # um botao pequeno no meio de cada face
        els += [box(6.5, 6.5, -0.4, 9.5, 9.5, 0, "placa"), box(6.5, 6.5, 16, 9.5, 9.5, 16.4, "placa"),
                box(-0.4, 6.5, 6.5, 0, 9.5, 9.5, "placa"), box(16, 6.5, 6.5, 16.4, 9.5, 9.5, "placa"),
                box(6.5, 16, 6.5, 9.5, 16.4, 9.5, "placa"), box(6.5, -0.4, 6.5, 9.5, 0, 9.5, "placa")]
    m = {"parent": "minecraft:block/block",
         "textures": {"all": textura, "borda": "modtek:block/" + borda, "particle": textura},
         "elements": els}
    if placa:
        m["textures"]["placa"] = "modtek:block/" + placa
    if tipo:
        m["render_type"] = tipo
    gravar(nome, m)


def anel(m, x0, y0, z0, x1, y1, z1):
    m["textures"]["anel"] = "modtek:block/bz_latao"
    e = box(x0, y0, z0, x1, y1, z1, "anel")
    e["name"] = "anel"
    m["elements"].append(e)


def tubo():
    for n in ("item_pipe_core", "item_pipe_arm", "item_pipe_arm_extract"):
        m = ler(n)
        m["elements"] = [e for e in m["elements"] if e.get("name") != "anel"]
        if n.endswith("core"):
            for x in (5.4, 9.4):
                for y in (5.4, 9.4):
                    for z in (5.4, 9.4):
                        anel(m, x, y, z, x + 1.2, y + 1.2, z + 1.2)      # oito cantoneiras na juncao
        else:
            anel(m, 5.25, 5.25, 0.02, 10.75, 10.75, 1.4)                  # flange na ponta
            anel(m, 5.6, 5.6, 3.2, 10.4, 10.4, 4)                         # bracadeira
        gravar(n, m)


def main():
    relevo("accelerator_collision_chamber", "modtek:block/ac_chamber", "bz_grafite", "bz_luz", "minecraft:translucent")
    relevo("piezo_casing_stone", "modtek:block/piezo_casing_stone", "bz_ferro", None)
    tubo()


if __name__ == "__main__":
    main()
