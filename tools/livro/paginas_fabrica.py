"""Capitulo "Fabrica" do manual (paginas 94 em diante) e os desenhos dele. Uso: python tools/livro/paginas_fabrica.py
So acrescenta/regrava as proprias paginas; nao mexe no resto do livro."""
import json
import os
from PIL import Image, ImageDraw

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources", "assets", "modtek")
PRIMEIRA = 94
H, G, B, R = "§l§6", "§r", "§l", "§8"


def p(pt_titulo, pt, en_titulo, en):
    return (H + pt_titulo + G + "\n\n" + pt, H + en_titulo + G + "\n\n" + en)


def img(nome, pt, en):
    with Image.open(os.path.join(A, "textures", "gui", "manual", nome + ".png")) as i:
        alto = i.height // 3
    return ("@img %s %d\n%s" % (nome, alto, pt), "@img %s %d\n%s" % (nome, alto, en))


# ------------------------------------------------------------------ desenhos (vistos de cima)
CORES = {".": None, "E": (90, 98, 112), "B": (240, 138, 28), ">": (240, 138, 28), "v": (240, 138, 28), "<": (240, 138, 28), "C": (150, 104, 56), "M": (110, 120, 140), "F": (90, 90, 96),
         "A": (40, 160, 190), "S": (170, 130, 80), "P": (220, 120, 30), "a": (26, 80, 66)}


def bloco(d, x, y, t, c):
    cor = CORES[c]
    if cor is None:
        return
    d.rectangle([x, y, x + t - 3, y + t - 3], fill=cor, outline=(20, 24, 32), width=3)
    m = x + (t - 2) // 2, y + (t - 2) // 2
    if c == "E":      # esteira: setas
        for k in (-12, 6):
            d.polygon([(m[0] + k, m[1] - 9), (m[0] + k + 11, m[1]), (m[0] + k, m[1] + 9)], fill=(220, 226, 236))
    elif c in "B>v<":  # braco: base e haste apontando para a frente
        d.ellipse([m[0] - 13, m[1] - 13, m[0] + 13, m[1] + 13], fill=(40, 44, 56))
        ponta = {"B": (m[0], y + 2), "v": (m[0], y + t - 5), ">": (x + t - 5, m[1]), "<": (x + 2, m[1])}[c]
        d.line([m, ponta], fill=(216, 222, 232), width=7)
    elif c == "C":    # bau
        d.rectangle([x + 8, m[1] - 4, x + t - 11, m[1] + 3], fill=(60, 40, 20))
        d.rectangle([m[0] - 4, m[1] - 6, m[0] + 4, m[1] + 8], fill=(230, 190, 80))
    elif c == "F":    # fornalha
        d.rectangle([m[0] - 12, m[1] - 4, m[0] + 12, m[1] + 12], fill=(250, 150, 40))
    elif c == "A":    # armazem
        d.rectangle([m[0] - 11, m[1] - 11, m[0] + 11, m[1] + 11], fill=(150, 240, 255))
    elif c == "S":    # estante
        for k in (-13, 0, 13):
            d.rectangle([x + 7, m[1] + k - 3, x + t - 10, m[1] + k + 3], fill=(90, 62, 36))
    elif c == "P":    # pedreira
        d.polygon([(m[0] - 13, m[1] - 10), (m[0] + 13, m[1] - 10), (m[0], m[1] + 14)], fill=(216, 222, 232))
    elif c == "a":    # area
        d.line([(x + 6, y + 6), (x + t - 9, y + t - 9)], fill=(60, 140, 110), width=3)


def planta(nome, linhas, t=54):
    """Cada letra e um bloco, vista de cima, com o norte em cima."""
    w = 342
    im = Image.new("RGBA", (w, t * len(linhas) + 6), (34, 40, 52, 255))
    d = ImageDraw.Draw(im)
    x0 = (w - t * len(linhas[0])) // 2
    for j, linha in enumerate(linhas):
        for i, c in enumerate(linha):
            bloco(d, x0 + i * t, 3 + j * t, t, c)
    alto = (im.height + 2) // 3 * 3
    base = Image.new("RGBA", (w, alto), (34, 40, 52, 255))
    base.paste(im, (0, 0))
    base.save(os.path.join(A, "textures", "gui", "manual", nome + ".png"))


def paginas():
    planta("fab_braco", ["EEE", ".B.", ".C."])
    planta("fab_linha", ["EEEEE", "B.B.B", "C.C.C"])
    planta("fab_forno", ["..C..", "..v..", "C>F<C"])
    planta("fab_armazem", ["SSS", "SAC", ".v."])
    planta("fab_pedreira", ["aaaaa", "aaaaa", "aaaaa", "..PAS"], 45)
    return [
        p("FÁBRICA", "Braços, esteiras e máquinas que produzem sozinhos.\n\n" + B + "Comece assim:" + G + "\n1. Um braço e um baú\n2. Uma linha de motor\n3. O armazém\n4. A pedreira\n\n" + R + "Depois, peça tudo pelo PC." + G,
          "FACTORY", "Arms, belts and machines that produce on their own.\n\n" + B + "Start like this:" + G + "\n1. One arm and a chest\n2. A motor line\n3. The warehouse\n4. The quarry\n\n" + R + "Then order from the PC." + G),
        p("BRAÇO ROBÓTICO", B + "Atrás" + G + ": de onde vem o material.\n" + B + "Frente" + G + ": onde o braço trabalha.\n\nEnergia: cabo no braço, ou ele puxa da esteira da frente.\n\nMão vazia: mostra o que ele faz. Agachado: esvazia.",
          "ROBOT ARM", B + "Behind" + G + ": where material comes from.\n" + B + "Front" + G + ": where it works.\n\nPower: cable to the arm, or it draws from the belt in front.\n\nEmpty hand: shows its job. Sneak: clears it."),
        img("fab_braco", B + "Visto de cima:" + G + " esteira, braço e baú.\nPonha o braço colado na esteira: ele já vira para ela.",
            B + "Top view:" + G + " belt, arm and chest.\nPlace the arm against the belt: it turns to face it."),
        p("LINHA DE MOTOR", "Ponha chapas de aço na esteira. Três braços:\n1. Ímã de Bobina ×2\n2. Eixo de Precisão\n3. Anel de Rolamento ×2\n\nClique cada braço com a peça dele; estoque no baú atrás.\n\nNo fim sai o " + B + "motor" + G + ".",
          "MOTOR LINE", "Feed steel plates on the belt. Three arms:\n\n1. Coil Magnet ×2\n2. Precision Shaft\n3. Bearing Ring ×2\n\nClick each arm with its part and put parts in the chest behind.\n\nThe " + B + "motor" + G + " comes out."),
        img("fab_linha", "A esteira anda para a direita e cada braço põe a sua peça, na ordem.",
            "The belt runs right and each arm adds its part, in order."),
        p("FABRICAR", "Clique no braço com " + B + "o item que você quer" + G + " (tocha, balde...).\n\nPonha os ingredientes atrás: ele fabrica e entrega na frente.\n\nClicar de novo com o mesmo item troca a função: fabricar ou só levar.",
          "CRAFTING", "Click the arm with " + B + "the item you want" + G + " (torch, bucket...).\n\nPut ingredients behind: it crafts and delivers in front.\n\nClicking again with the same item switches between crafting and carrying."),
        p("MÁQUINAS", "O braço põe e tira de fornalhas e máquinas.\n\n" + B + "Pôr:" + G + " máquina na frente; clique com o item.\n\n" + B + "Tirar:" + G + " braço sem função, com a máquina na frente e o baú atrás.",
          "MACHINES", "Arms load and unload furnaces and machines.\n\n" + B + "Load:" + G + " machine in front; click with the item.\n\n" + B + "Unload:" + G + " an arm with no job, machine in front, chest behind."),
        img("fab_forno", "Um braço leva o minério, outro o carvão (pelo lado) e o terceiro guarda a barra.",
            "One arm brings ore, one brings coal (from the side), the third stores the ingot."),
        p("PEDIR PELO PC", "Clique no braço com a " + B + "Placa de Controle" + G + ". Ele passa a esperar pedidos.\n\nCom a IA, escreva:\n" + B + "faz 4 baldes\nstatus da fábrica\ncancela a fábrica" + G + "\n\nAlcance: 32 blocos.",
          "PC ORDERS", "Click an arm with a " + B + "Control Board" + G + ". It waits for orders.\n\nTell the AI:\n" + B + "make 4 buckets\nfactory status\ncancel factory" + G + "\n\nRange: 32 blocks."),
        p("ARMAZÉM", "Junta num estoque só as " + B + "estantes" + G + " ligadas e os baús, barris e tambores vizinhos.\n\nClique para procurar, pegar (direito: um) e guardar a mochila.\n\nNo PC: " + B + "estoque" + G + ".",
          "WAREHOUSE", "Joins connected " + B + "shelves" + G + " and adjacent chests, barrels and drums into one stock.\n\nClick to search, take (right: one) and store your backpack.\n\nOn the PC: " + B + "stock" + G + "."),
        img("fab_armazem", "Estantes encostadas, o armazém no meio e um braço usando tudo como um baú só.",
            "Shelves side by side, the warehouse, and an arm using it all as one chest."),
        p("PEDREIRA", "Cava " + B + "9×9" + G + " à frente até o fundo.\n\nPrecisa de energia e de um baú ou armazém encostado.\n\nAgachado + clique: só minérios. Redstone pausa.\n\n§4Ela cava o que estiver na área!§r",
          "QUARRY", "Digs " + B + "9×9" + G + " ahead to the bottom.\n\nNeeds power and an adjacent chest or warehouse.\n\nSneak-click: ores only. Redstone pauses.\n\n§4It digs whatever is in the area!§r"),
        img("fab_pedreira", "Pedreira, estante e armazém: o minério já cai no estoque.",
            "Quarry, shelf and warehouse: ore goes straight to stock."),
        p("CURRAL E MOEDOR", B + "Curral:" + G + " cruza, tosa e abate o que passar de 8. Ração no baú.\n\n" + B + "Moedor:" + G + " mata monstros e guarda o que cair. Sem XP.\n\nÁrea 7×7 à frente; clique para ver.\n\n" + B + "Árvores:" + G + " use a Serra Mecânica.",
          "PEN AND GRINDER", B + "Pen:" + G + " breeds, shears and culls above 8. Feed in the chest.\n\n" + B + "Grinder:" + G + " kills monsters, stores drops. No XP.\n\n7×7 area ahead; click to see it.\n\n" + B + "Trees:" + G + " use the Mechanical Saw."),
        p("BANCADA DE HARDWARE", "Monte CPU, RAM, GPU, disco, placa-mãe, cooler e fonte.\n\nPrecisa de 3×2 blocos, 1000 FE e o material na mochila.\n\nNota alta devolve parte do material.\n\nDelete desmonta.",
          "HARDWARE BENCH", "Build CPU, RAM, GPU, drive, motherboard, cooler and PSU.\n\nNeeds 3×2 blocks, 1000 FE and materials on you.\n\nPerfect work returns some materials.\n\nDelete takes it apart."),
        p("OS MINIJOGOS", B + "Gravar:" + G + " clique com a máscara na marca.\n" + B + "Soldar:" + G + " segure e solte no verde.\n" + B + "Trilhas:" + G + " gire até ligar.\n" + B + "Parafusos:" + G + " circule no sentido horário.\n" + B + "Teste:" + G + " repita a ordem.",
          "MINI GAMES", B + "Etch:" + G + " click with the mask on the mark.\n" + B + "Solder:" + G + " hold, release in green.\n" + B + "Traces:" + G + " rotate to connect.\n" + B + "Screws:" + G + " circle clockwise.\n" + B + "Boot:" + G + " repeat the order."),
        p("PAROU?", B + "Braço:" + G + " mão vazia diz o motivo: sem energia, sem peça, sem esteira ou sem baú.\n\n" + B + "Pedreira:" + G + " clique mostra se falta energia ou lugar.\n\n" + B + "PC não responde:" + G + " braço com Placa de Controle a até 32 blocos.",
          "STUCK?", B + "Arm:" + G + " an empty hand tells why: no power, part, belt or chest.\n\n" + B + "Quarry:" + G + " click to see if it lacks power or room.\n\n" + B + "PC silent:" + G + " arm with a Control Board within 32 blocks."),
        p("PEÇAS AVANÇADAS", B + "Servomotor:" + G + " motor + placa.\n" + B + "Sensor:" + G + " placa + 2 quartzos.\n" + B + "Processador:" + G + " sensor + CPU.\n" + B + "Membro:" + G + " titânio + 2 servos.\n\nSó saem na linha de braços.",
          "ADVANCED PARTS", B + "Servo:" + G + " motor + board.\n" + B + "Sensor:" + G + " board + 2 quartz.\n" + B + "Processor:" + G + " sensor + CPU.\n" + B + "Limb:" + G + " titanium + 2 servos.\n\nOnly made on arm lines."),
        p("PARA QUE SERVEM", B + "Implantes" + G + " da cirurgia pedem sensor, servo ou processador.\n\n" + B + "Chassi andróide" + G + " pede membros.\n\n" + B + "Robô operário" + G + " pede servos.\n\nO braço também fabrica o que é de bancada.",
          "WHAT FOR", B + "Surgery implants" + G + " need sensor, servo or processor.\n\n" + B + "Android chassis" + G + " needs limbs.\n\n" + B + "Worker robot" + G + " needs servos.\n\nArms also craft bench items."),
        p("MELHORIAS E IA", "Clique no braço ou na pedreira com um " + B + "módulo" + G + " (até 4 de cada).\n\nPedido pelo PC: a IA acelera os braços.\n\nPergunte:\n" + B + "por que a fábrica parou?" + G + "\nEla mostra onde e o motivo.",
          "UPGRADES AND AI", "Click an arm or quarry with a " + B + "module" + G + " (up to 4 each).\n\nPC orders: the AI speeds the arms up.\n\nAsk:\n" + B + "why did the factory stop?" + G + "\nIt shows where and why."),
    ]


def main():
    todas = paginas()
    for lang, k in (("pt_br", 0), ("en_us", 1)):
        arq = os.path.join(A, "lang", lang + ".json")
        with open(arq, encoding="utf-8", newline="") as f:
            s = f.read()
        nl = "\r\n" if "\r\n" in s else "\n"
        novas = {"book.modtek.generators.%d" % (PRIMEIRA + i): par[k] for i, par in enumerate(todas)}
        novas["book.modtek.chapter.21"] = ("Fábrica", "Factory")[k]
        linhas = [l for l in s.split(nl) if not any(l.lstrip().startswith('"%s":' % c) for c in novas)]
        s = nl.join(linhas)
        at = s.index("{") + 1
        s = s[:at] + "".join("%s  %s: %s," % (nl, json.dumps(c), json.dumps(v, ensure_ascii=False)) for c, v in novas.items()) + s[at:]
        json.loads(s)
        with open(arq, "w", encoding="utf-8", newline="") as f:
            f.write(s)
    print("paginas", PRIMEIRA, "a", PRIMEIRA + len(todas) - 1)


if __name__ == "__main__":
    main()
