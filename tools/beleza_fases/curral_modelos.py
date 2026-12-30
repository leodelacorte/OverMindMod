"""Modelos do Curral Automatico e do Moedor de Monstros. Uso: python curral_modelos.py"""
from modelos import box, modelo

BASE = [box(0, 0, 0, 16, 3, 16, "grafite"), box(1, 3, 1, 15, 11, 15, "ferro"), box(0, 11, 0, 16, 13, 16, "aco")]


def main():
    modelo("animal_pen", BASE + [box(x, 13, z, x + 2, 16, z + 2, "latao") for x in (0, 14) for z in (0, 14)]
           + [box(3, 4, 0, 13, 10, 1, "grade"), box(4, 13, 4, 12, 15, 12, "verde"), box(6, 15, 6, 10, 16, 10, "luz"),
              box(2, 14, 0.5, 14, 15, 1.5, "latao")])
    modelo("mob_grinder", BASE + [box(2, 4, -0.5, 14, 10, 1, "faixa"), box(3, 13, 3, 13, 14, 13, "preto")]
           + [box(x, 14, z, x + 1, 16, z + 1, "cromo") for x in (4, 7.5, 11) for z in (4, 7.5, 11)]
           + [box(x, 6, -2, x + 1, 8, -0.5, "cromo") for x in (4, 7.5, 11)])


if __name__ == "__main__":
    main()
