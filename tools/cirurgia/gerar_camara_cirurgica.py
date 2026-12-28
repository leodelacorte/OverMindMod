"""
Camara Cirurgica FORMADA (3x4x3, Fase 4) - Era 3, tema "industrial" do tools/era2/era2.py (grafite, aco, ciano).
Origem = centro da base; frente (-Z) = porta aberta por onde o paciente entra; paciente em pe no centro (pes y16).
Pecas animadas: arm_l (+X) e arm_r (-X), giram em Z no pivo (+-19, 44, 0) do recolhido (-55 graus) ate a cabeca (0).
Uso: python tools/cirurgia/gerar_camara_cirurgica.py
"""
import os
import sys

os.environ["MODTEK_ERA2_TEMA"] = "industrial"
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "era2"))
import era2  # noqa: E402

H = 24
PIVOT_Y = 44


def arm(sh, sgn):
    """Braco de precisao: ombro no pilar lateral, antebraco ate a cabeca, ponta com laser ciano."""
    sh.group = "arm_l" if sgn > 0 else "arm_r"
    x0 = sgn * 19
    sh.cylinder((x0, PIVOT_Y, -2.5), (x0, PIVOT_Y, 2.5), 2.6, "S", segs=10)          # junta do ombro
    a, b = sorted((x0, sgn * 9))
    sh.box((a, PIVOT_Y - 1.5, -1.5), (b, PIVOT_Y + 1.5, 1.5), "F", default="rivets")  # braco
    a, b = sorted((sgn * 9, sgn * 4.5))
    sh.box((a, PIVOT_Y - 1, -1), (b, PIVOT_Y + 1, 1), "S")                          # antebraco
    sh.cylinder((sgn * 9, PIVOT_Y, -1.8), (sgn * 9, PIVOT_Y, 1.8), 1.8, "S", segs=8)  # cotovelo
    sh.cylinder((sgn * 4.5, PIVOT_Y, 0), (sgn * 3, PIVOT_Y, 0), .6, "Y", segs=6, glow=True)  # ponta
    sh.group = None


def main():
    era2.usina("cirurgia")
    sh = era2.Shell()
    era2.kit_base(sh, H, H, vents=True)
    era2.port_console(sh, "front", H)
    # camara: pilares, aneis e vidro so nas laterais e no fundo (frente aberta = porta)
    era2.kit_chamber(sh, H, H, 16, 56, glass=False, inner_ceiling="plain")
    ix = H - 5
    sh.box((-H + 2.5, 20, -ix), (-H + 3, 52, ix), "glass")
    sh.box((H - 3, 20, -ix), (H - 2.5, 52, ix), "glass")
    sh.box((-ix, 20, H - 3), (ix, 52, H - 2.5), "glass")
    # piso do paciente: plataforma com aro ciano
    sh.lathe(0, 0, [(9, 16), (9, 17), (0, 17)], "S", segs=16)
    sh.lathe(0, 0, [(9.2, 16.2), (9.2, 16.8)], "Y", segs=16, glow=True)
    # luz cirurgica (prato + anel aceso) pendurada no teto
    sh.lathe(0, 0, [(7, 50), (8, 52), (8, 54), (0, 54)], "F", segs=16)
    sh.lathe(0, 0, [(6, 49.5), (6, 50), (0, 50)], "Y", segs=16, glow=True)
    sh.cylinder((0, 54, 0), (0, 56, 0), 1.2, "S", segs=8)
    # monitor de sinais vitais no fundo (de dentro se ve)
    sh.box((-6, 34, H - 3.5), (6, 42, H - 3), "Y", default="screen", glow=True)
    # suportes dos bracos nos pilares do meio das laterais
    for sgn in (1, -1):
        a, b = sorted((sgn * 20, sgn * 24))
        sh.box((a, 38, -3), (b, 50, 3), "F", default="rivets")
        arm(sh, sgn)
    top = era2.kit_roof(sh, H, H, 56)
    era2.kit_radiators(sh, top)
    era2.back_pipes(sh, (14, -14), 26.5, 2, 60, 22)
    sh.export("surgical_chamber_shell", HERE, "Camara Cirurgica formada - Era 3 (tema industrial)")


if __name__ == "__main__":
    main()
