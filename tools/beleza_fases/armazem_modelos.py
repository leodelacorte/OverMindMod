"""Modelos da Pedreira, do Armazem Central e da Estante. Uso: python armazem_modelos.py"""
from modelos import box, modelo


def main():
    modelo("quarry", [box(0, 0, 0, 16, 3, 16, "grafite"), box(1, 3, 1, 15, 12, 15, "laranja"), box(0, 12, 0, 16, 14, 16, "aco"),
                      box(3, 4, -0.5, 13, 11, 1, "faixa"), box(1, 4, 1, 15, 11, 15, "laranja"), box(15, 4, 3, 16.5, 11, 13, "grade"), box(-0.5, 4, 3, 1, 11, 13, "grade"),
                      box(4, 14, 4, 12, 16, 12, "preto"), box(6, 14.5, 6, 10, 16, 10, "latao")]
           + [box(x, 14, z, x + 2, 16, z + 2, "latao") for x in (0.5, 13.5) for z in (0.5, 13.5)])
    modelo("warehouse", [box(0, 0, 0, 16, 2, 16, "grafite"), box(1, 2, 1, 15, 14, 15, "ferro"), box(0, 14, 0, 16, 16, 16, "aco")]
           + [box(x, 2, z, x + 2, 14, z + 2, "latao") for x in (0, 14) for z in (0, 14)]
           + [box(4, 5, 0.3, 12, 12, 1, "preto"), box(5, 6, 0, 11, 11, 0.3, "luz"), box(4, 5, 15, 12, 12, 15.7, "preto"), box(5, 6, 15.7, 11, 11, 16, "luz"),
              box(0.3, 5, 4, 1, 12, 12, "grade"), box(15, 5, 4, 15.7, 12, 12, "grade")])
    shelf = [box(x, 0, z, x + 1.5, 16, z + 1.5, "aco") for x in (0, 14.5) for z in (0, 14.5)]
    shelf += [box(0, y, 0, 16, y + 1, 16, "ferro") for y in (0, 5, 10, 15)]
    for y, cores in ((1, ("laranja", "verde")), (6, ("latao", "laranja")), (11, ("verde", "latao"))):
        shelf += [box(2, y, 2, 7.5, y + 3.5, 14, cores[0]), box(8.5, y, 2, 14, y + 3, 14, cores[1])]
        shelf += [box(3.5, y + 1.2, 1.6, 6, y + 2.2, 2, "cromo"), box(10, y + 1, 1.6, 12.5, y + 2, 2, "cromo")]
    modelo("warehouse_shelf", shelf)


if __name__ == "__main__":
    main()
