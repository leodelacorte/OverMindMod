"""Modelos da Bancada de Hardware (3x2): a mesa no mundo e a miniatura do item. Uso: python bancada_hw_modelos.py"""
from modelos import box, modelo


def mesa():
    e = []
    for x in (-15.5, -1, 15, 29.5):                                                   # pes
        e += [box(x, 0, 1, x + 2, 11, 3, "preto"), box(x, 0, 13, x + 2, 11, 15, "preto")]
    e += [box(-16, 12, 0, 0, 14, 16, "grafite"), box(0, 12, 0, 16, 14, 16, "grafite"), box(16, 12, 0, 32, 14, 16, "grafite"),
          box(-16, 11, -0.2, 0, 12, 0.8, "latao"), box(0, 11, -0.2, 16, 12, 0.8, "latao"), box(16, 11, -0.2, 32, 12, 0.8, "latao"),
          box(-14, 3, 3, -2, 12, 14, "laranja2"), box(18, 3, 3, 30, 12, 14, "laranja2")]                  # gaveteiros
    for x in (-13, 19):
        for y in (3.8, 6.6, 9.4):
            e += [box(x, y, 2.4, x + 10, y + 2, 3.2, "laranja2"), box(x + 3.5, y + 0.7, 1.8, x + 6.5, y + 1.3, 2.4, "latao")]
    e += [box(0, 3, 12, 16, 4, 13, "grade"),
          box(-16, 14, 14, 0, 30, 15.6, "preto"), box(0, 14, 14, 16, 30, 15.6, "preto"), box(16, 14, 14, 32, 30, 15.6, "preto"),  # painel
          box(-10, 17, 13.6, 6, 28, 14, "grade"), box(6, 17, 13.6, 10, 28, 14, "grade"),
          box(-16, 30, 11, 0, 31.5, 16, "aco"), box(0, 30, 11, 16, 31.5, 16, "aco"), box(16, 30, 11, 32, 31.5, 16, "aco"),
          box(-13, 29.5, 11.5, -3, 30, 13.5, "luz"), box(3, 29.5, 11.5, 13, 30, 13.5, "luz"), box(19, 29.5, 11.5, 29, 30, 13.5, "luz")]
    for i, x in enumerate((-14.5, -12, -9.5, 25, 27.5)):                              # ferramentas penduradas
        e += [box(x, 21, 13, x + 1.2, 25, 14, ("laranja", "cromo", "laranja2", "cromo", "laranja")[i]), box(x + 0.3, 18, 13.3, x + 0.9, 21, 13.9, "cromo")]
    e += [box(19, 17, 12, 23, 23, 14, "verde"), box(20, 24, 12.5, 22, 27, 14, "latao")]
    # costas: paineis de madeira com moldura de latao, canos, respiro e caixa de energia
    for x in (-16, 0, 16):
        e += [box(x + 1.5, 16, 15.6, x + 14.5, 28, 16, "laranja2"), box(x + 1, 28, 15.6, x + 15, 29, 16.2, "latao"),
              box(x + 1, 15, 15.6, x + 15, 16, 16.2, "latao"), box(x + 0.5, 14, 15.6, x + 1.5, 30, 16.2, "aco"),
              box(x + 14.5, 14, 15.6, x + 15.5, 30, 16.2, "aco")]
    e += [box(-15, 18.5, 16, 31, 19.7, 17, "cobre"), box(-15, 21, 16, 31, 21.8, 16.7, "latao"), box(3, 20, 16, 13, 27, 17, "grade"),
          box(20, 21.5, 16, 27, 27, 17.5, "preto"), box(21.5, 24, 17.5, 23, 25.5, 18, "luz"), box(-12, 22, 16, -6, 27, 17, "preto")]
    return e


def mini():
    return [box(x, 0, z, x + 1.5, 7, z + 1.5, "preto") for x in (0.5, 14) for z in (3, 11.5)] + [
        box(0, 7, 2, 16, 8.5, 14, "grafite"), box(0, 6, 1.8, 16, 7, 2.6, "latao"), box(0, 8.5, 12, 16, 15, 14, "preto"),
        box(3, 9.5, 11.6, 13, 13.5, 12, "grade"), box(0, 15, 10, 16, 16, 14, "aco"), box(2, 14.6, 10.5, 14, 15, 11.5, "luz"),
        box(5, 8.5, 4, 11, 9.2, 9, "verde"), box(6.5, 9.2, 5.2, 9.5, 10, 7.8, "preto"), box(12, 8.5, 4, 13, 9.5, 10, "laranja")]


def main():
    modelo("hw_bench", mesa())
    modelo("hw_bench_item", mini())


if __name__ == "__main__":
    main()
