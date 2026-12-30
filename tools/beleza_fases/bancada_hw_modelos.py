"""Modelo da Bancada de Hardware. Uso: python bancada_hw_modelos.py"""
from modelos import box, modelo


def main():
    modelo("hw_bench", [box(x, 0, z, x + 2, 9, z + 2, "preto") for x in (0.5, 13.5) for z in (0.5, 13.5)] + [
        box(1, 3, 2, 15, 4, 14, "grade"), box(2, 4, 7, 7, 8, 13, "aco"), box(9, 4, 8, 14, 7, 13, "laranja2"),
        box(0, 9, 0, 16, 10.5, 16, "prata"), box(0, 10.5, 0, 16, 11, 16, "preto"),
        box(4, 11, 3, 12, 11.4, 9, "verde"), box(6, 11.4, 4.5, 9, 12, 7.5, "preto"), box(5, 11.4, 7.8, 11, 11.8, 8.6, "cromo"),
        box(1, 11, 13, 15, 12, 15, "preto"), box(2, 12, 13.5, 3, 16, 14.5, "cromo"), box(13, 12, 13.5, 14, 16, 14.5, "cromo"),
        box(1, 15, 13, 15, 22, 15, "preto"), box(2, 16, 12.7, 14, 21, 13, "luz"),
        box(13, 11, 2, 15, 12.5, 4, "laranja"), box(13.6, 12.5, 2.6, 14.4, 15, 3.4, "cromo"), box(13.3, 15, 2.3, 14.7, 16, 3.7, "solda"),
        box(1, 11, 9, 2, 18, 10, "laranja"), box(1, 17, 4, 2, 18, 10, "laranja"), box(0.5, 16, 3, 3.5, 17, 6, "cromo")])


if __name__ == "__main__":
    main()
