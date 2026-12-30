"""Modelos das pecas de logistica. Uso: python tools/beleza_fases/logistica_modelos.py"""
from modelos import box, modelo


def base():
    return ([box(1, 0, 0, 15, 5, 16, "grafite"), box(0, 0, 0, 1.5, 7, 16, "ferro"), box(14.5, 0, 0, 16, 7, 16, "ferro")]
            + [box(2, 5, z, 14, 6, z + 2, "aco") for z in (1, 5, 9, 13)])


ARCO = [box(-1.5, 0, 4, 0, 24, 12, "ferro"), box(16, 0, 4, 17.5, 24, 12, "ferro"), box(-1.5, 22, 3, 17.5, 27, 13, "latao"),
        box(5, 27, 5, 11, 31, 11, "verde")]


def main():
    modelo("belt_splitter", base() + [box(-0.3, 6, -0.3, 16.3, 8, 2, "ferro"), box(-0.3, 6, 14, 16.3, 8, 16.3, "ferro"),
                                      box(0, 14, 7, 2, 16, 9, "verde"), box(14, 14, 7, 16, 16, 9, "verde"), box(0, 7, 7, 1, 14, 9, "aco"),
                                      box(15, 7, 7, 16, 14, 9, "aco"), box(2, 14.5, 7.5, 14, 15.5, 8.5, "aco"), box(6, 13.5, 6, 10, 16.5, 10, "luz")])
    modelo("belt_filter", base() + [box(-0.3, 7, 6, 1.5, 15, 10, "latao"), box(14.5, 7, 6, 16.3, 15, 10, "latao"),
                                    box(-0.3, 13, 6, 16.3, 16, 10, "latao"), box(5, 16, 7, 11, 20, 9, "grade"), box(6.5, 17, 6, 9.5, 19, 7, "cobre")])
    modelo("belt_lift", [box(x, 0, z, x + 2, 16, z + 2, "ferro") for x in (0, 14) for z in (0, 14)]
           + [box(1, 0, 1, 15, 1, 15, "grafite"), box(2, 0, 0, 14, 1.5, 1.5, "latao"), box(2, 0, 14.5, 14, 1.5, 16, "latao"),
              box(0, 0, 2, 1.5, 1.5, 14, "latao"), box(14.5, 0, 2, 16, 1.5, 14, "latao"),
              box(7, 0, -0.3, 9, 16, 0.5, "cobre"), box(7, 0, 15.5, 9, 16, 16.3, "cobre")])
    modelo("belt_bridge", base() + [box(-0.3, 7, 4, 1.5, 17, 7, "verde"), box(14.5, 7, 4, 16.3, 17, 7, "verde"),
                                    box(-0.3, 17, 4, 16.3, 19, 7, "verde"), box(2, 19, 4.5, 14, 20, 6.5, "aco")])
    modelo("belt_press", base() + ARCO)
    modelo("belt_saw", base() + ARCO)
    modelo("belt_press_head", [box(6.5, 17, 6.5, 9.5, 24, 9.5, "aco"), box(3, 13, 3, 13, 17, 13, "listra")])
    modelo("belt_saw_blade", [box(7, 15, 7, 9, 24, 9, "aco"), box(7.4, 8, 7, 8.6, 17, 9, "latao"),
                              box(7.5, 9, 9, 8.5, 16, 16, "aco"), box(7.5, 9, 0, 8.5, 16, 7, "aco")])


if __name__ == "__main__":
    main()
