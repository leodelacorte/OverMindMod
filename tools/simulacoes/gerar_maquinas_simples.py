"""
Area 6 da beleza: maquinas pequenas na Biblioteca de Simulacao (pasta maquinas_simples/). Cada uma num piso, ligada
por cabo a uma bateria, com o contexto do trabalho dela; a janela 3D monta e depois mostra a maquina funcionando
(SimPlayback anima as pecas moveis).
Uso: python tools/simulacoes/gerar_maquinas_simples.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gerar_simulacoes import box, save  # noqa: E402

M = "modtek:"
PASTA = "maquinas_simples"


def base(extra_z=3):
    """Piso 4 x extra_z, bateria no canto oeste e cabo reto ate a maquina em (2, 1, 1)."""
    b = {}
    box(b, 0, 0, 0, 3, 0, extra_z - 1, "smooth_stone")
    b[(0, 1, 1)] = M + "energy_cube_t1"
    b[(1, 1, 1)] = M + "energy_cable[west=plug,east=plug,straight=true]"
    return b


def cena(nome, maquina, titulo, desc, tags, notas, extra=None):
    b = base()
    b[(2, 1, 1)] = M + maquina
    if extra:
        extra(b)
    save(PASTA, nome, b, {"name": titulo, "description": desc, "tags": tags + ["maquina", "era 1"], "notes": notas})


if __name__ == "__main__":
    print("Maquinas simples")

    def pedra(b):
        b[(2, 1, 0)] = "stone"
        b[(2, 2, 0)] = "iron_ore"
        b[(3, 1, 0)] = "stone"
    cena("broca_mecanica", "mechanical_drill[facing=north]", "Broca Mecânica",
         "Quebra o bloco na frente dela e guarda o que sair. Gira mais rápido com módulo de velocidade.",
         ["broca", "mineracao"], ["A ponta fica virada para o bloco que vai ser quebrado."], pedra)

    def tronco(b):
        b[(2, 1, 0)] = "oak_log"
        b[(2, 2, 0)] = "oak_log"
        b[(2, 3, 0)] = "oak_leaves[persistent=true]"
    cena("serra_mecanica", "mechanical_saw[facing=north]", "Serra Mecânica",
         "Corta a árvore inteira na frente dela e junta as toras.", ["serra", "madeira", "arvore"],
         ["Plante uma muda na frente: ela corta quando a árvore cresce."], tronco)

    def trigo(b):
        for x in (1, 2, 3):
            b[(x, 0, 0)] = "farmland[moisture=7]"
            b[(x, 1, 0)] = "wheat[age=7]"
    cena("ceifadeira_mecanica", "mechanical_harvester[facing=north]", "Ceifadeira Mecânica",
         "Colhe a plantação madura na frente dela e replanta sozinha.", ["ceifadeira", "fazenda", "trigo"],
         ["Só colhe o que está maduro; o resto espera."], trigo)

    def baus(b):
        b[(3, 1, 1)] = "chest[facing=west]"
        b[(2, 1, 2)] = "chest[facing=north]"
    cena("braco_mecanico", "mechanical_arm", "Braço Mecânico",
         "Leva itens de um baú para outro, ou repete a rotina gravada num Disco de Rotina.",
         ["braco", "automacao", "itens"], ["Alcance maior com módulo de alcance.", "Agache e clique com o disco para ensinar."], baus)

    cena("laser_quarry", "laser_quarry", "Laser Quarry",
         "Minera a área embaixo dela com um feixe de laser, camada por camada.", ["quarry", "laser", "mineracao", "era 3"],
         ["Use módulo de alcance para uma área maior."])
    cena("sintetizador_materia", "matter_synthesizer", "Sintetizador de Matéria",
         "Copia o item do molde usando muita energia: o anel varre o item enquanto ele se forma.",
         ["sintetizador", "materia", "era 3"], ["Precisa de um molde do item a copiar."])
    cena("recicladora_acido", "acid_recycler", "Recicladora de Ácido",
         "Transforma ácido gasto de volta em ácido industrial; o vapor sai pela chaminé.", ["acido", "quimica", "reciclagem"],
         ["Entrada e saída de fluido pelos lados (configure na tela)."])
    cena("planta_criogenica", "cryo_plant", "Planta Criogênica",
         "Produz refrigerante criogênico para resfriar racks e máquinas quentes.", ["criogenico", "frio", "refrigerante"],
         ["A hélice do teto gira enquanto ela trabalha."])
    cena("cuba_lixiviacao", "leaching_vat", "Cuba de Lixiviação",
         "Dissolve minério em ácido: até 4 vezes mais metal por minério.", ["lixiviacao", "minerio", "acido"],
         ["Junte com o Martelo para quebrar o minério antes."])
