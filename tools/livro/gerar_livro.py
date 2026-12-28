"""
Manual dos Geradores (livro do jogo, item modtek:generator_manual), ModTek Era 1.

Escreve as paginas em pt_br e en_us (chaves book.modtek.generators.<n>), confere se cada pagina cabe na tela de
livro vanilla (114 px de largura, 14 linhas, largura aproximada da fonte do Minecraft) e gera a previa
tools/livro/previa_livro.png. O numero de paginas tem que bater com GeneratorManualItem.PAGES.

Formatacao: codigos de cor do Minecraft (§l negrito, §6 dourado, §1 azul, §4 vermelho, §8 cinza, §r reset).
O '%' e escapado sozinho para '%%' (as chaves sao lidas como Component.translatable).

Uso: python tools/livro/gerar_livro.py
"""
import json
import os
import re
import sys

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
LANG = os.path.join(HERE, "..", "..", "src", "main", "resources", "assets", "modtek", "lang")
MANUAL = os.path.join(LANG, "..", "textures", "gui", "manual")

PT = [
    "§l§6MANUAL DOS\nGERADORES§r\n§8ModTek · Era 1§r\n\n§l1.§r Célula Peltier\n§8   calor → energia§r\n§l2.§r Turbina Darrieus\n§8   vento → energia§r\n§l3.§r Gerador de Vibração\n§8   impacto → energia§r\n§l4.§r Multiblocos\n§8Pág. 2, 8, 14 e 18\nReceitas: pág. 17§r",
    "§l§6CÉLULA PELTIER§r\n\nGera energia com a §ldiferença§r de temperatura (ΔT) entre dois lados:\n\n§6Frente§r = lado quente\n§1Trás§r = lado frio\n§6Lateral esquerda§r (de quem olha a frente) = saída de FE\nMais ΔT = mais FE/t. Sem peças internas!",
    "§l§6MONTAGEM§r\n\n§l1.§r Coloque a célula de frente para você.\n§l2.§r Na §6frente§r encoste uma fonte de calor.\n§l3.§r Atrás encoste algo frio.\n§l4.§r Ligue um cabo na lateral esquerda.\n§l5.§r Pronto: já gera. A tela só mostra e ajusta.",
    "§l§6CALOR (frente)§r\n\nFogueira acesa: 450°C\nBloco de magma: 450°C\nLava corrente: 800°C\nLava (fonte): 950°C\nForno de Indução ligado: até 1200°C\n\n§8Nada quente na frente = 0 FE/t.§r",
    "§l§1FRIO (trás)§r\n\nAr: péssimo, esquenta em ~12 s\nÁgua parada: fraca e §4ferve§r acima de 100°C\nÁgua corrente: boa, não acaba\nNeve e gelo: derretem com calor forte\nGelo compactado: bom\nGelo azul: o melhor",
    "§l§6CONTROLES§r\n\n§lVentoinha§r (Off/On): gasta 10 FE/t, esfria mais e segura água e gelo sem ferver ou derreter.\n§lCapacitor§r Contínuo ou Pico (rajadas de até 4x).\n\n§2Nada quebra:§r se o frio esquentar, o ΔT empata e ela só para.",
    "§l§6PROGRESSÃO§r\n§8(melhore o ambiente)§r\n\n§lInício:§r magma ou fogueira + água corrente: ~37 FE/t\n\n§lMédio:§r lava + água corrente + ventoinha: ~85 FE/t\n\n§lAvançado:§r lava + gelo azul: ~130 FE/t\n§8Teto: 220 FE/t§r",
    "§l§6TURBINA DARRIEUS§r\n\nTorre de 3 blocos que gira com o vento. Precisa de 2 blocos livres acima para colocar.\n\nSaída de FE: §6atrás§r da base (lado oposto ao painel).\n\nO vento cresce com a §laltitude§r e com chuva.",
    "§l§6ROLAMENTO§r\n\nSem rolamento o rotor fica parado: §40 FE/t§r.\n\n§lT1§r Ferro: vento fraco\n§lT2§r Aço Blindado: 1,35x\n§lT3§r Mancal Magnético: 1,75x, sem limite\n\n§lGraxa§r: metade do desgaste e +10% de margem.",
    "§l§6ONDE COLOCAR§r\n\n§lCéu aberto§r acima do topo (vidro e folhas bloqueiam).\n\n§l3 blocos livres§r em volta do rotor: cada bloco tira 5 a 10% (até -80%).\n\nOutra turbina a menos de §l5 blocos§r: -35% nas duas.",
    "§l§6ALTITUDE§r §8(T1, limpo)§r\n\nY 64: ~18 FE/t\nY 110: ~55 FE/t\nY 160: ~105 FE/t\nY 220+: ~145 FE/t\n\nChuva: x1,35\nTempestade: x1,70\n\nT2 rende x1,35 e T3 rende x1,75.",
    "§l§4SOBREGIRO§r\n\nVento acima do limite do rolamento: o rotor treme, a barra pisca e o rolamento se gasta. Em 0% o eixo §ltrava§r.\n\nSolução: §lAuto-Freio§r em SEGURO (segura no teto sem gastar) ou um rolamento melhor.",
    "§l§6FREIO E TELA§r\n\nClique direito na §lalavanca§r do painel: trava ou solta o rotor.\n\nPara trocar o rolamento, §ltrave antes§r.\n\nO radar 5x5 da tela mostra o que tapa o vento.",
    "§l§6GERADOR DE VIBRAÇÃO§r\n\nUm §lCristal Piezoelétrico§r encaixado vira cada pancada em FE.\n\nClique com o cristal para encaixar. Agachado de mão vazia: retira.\n\nSaída de FE: lados e embaixo.",
    "§l§6IMPACTOS§r\n\n§lLeve§r 40-80 FE: passos, pistões, blocos e sinos a até 6 blocos\n\n§lMédio§r 150-250: pular em cima, pistão encostado\n\n§lForte§r 400-800: queda alta, bigorna, explosão perto",
    "§l§6O CRISTAL§r\n\nDura §l500 pulsos§r e racha no fim. Pulso no máx. a cada 5 ticks.\n\nNasce em §lcasulos§r de rocha escura com veios âmbar, entre Y -40 e 30. Minere o aglomerado com picareta (Fortuna ajuda).",
    "§l§6RECEITAS§r\n\n§lRolamento T1:§r 4 ferro e 4 pepitas de ferro\n\n§lT2:§r 4 aço carbono e 4 pepitas de ferro\n\n§lT3:§r 4 latão, 2 cobre, 2 redstone e o T2\n\n§lGraxa (2):§r frasco, slime e carvão",
]

EN = [
    "§l§6GENERATOR\nMANUAL§r\n§8ModTek · Era 1§r\n\n§l1.§r Peltier Cell\n§8   heat → power§r\n§l2.§r Darrieus Turbine\n§8   wind → power§r\n§l3.§r Vibration Generator\n§8   impact → power§r\n§l4.§r Multiblocks\n§8Pages 2, 8, 14, 18\nRecipes: page 17§r",
    "§l§6PELTIER CELL§r\n\nMakes power from the §ltemperature difference§r (ΔT) between two sides:\n\n§6Front§r = hot side\n§1Back§r = cold side\n§6Left side§r (facing the front) = FE output\n\nMore ΔT = more FE/t. No internal parts!",
    "§l§6SETUP§r\n\n§l1.§r Place the cell facing you.\n§l2.§r Put a heat source against the §6front§r.\n§l3.§r Put something cold against the back.\n§l4.§r Connect a cable to the left side.\n§l5.§r Done: it generates. The screen only shows and tweaks.",
    "§l§6HEAT (front)§r\n\nLit campfire: 450°C\nMagma block: 450°C\nFlowing lava: 800°C\nLava source: 950°C\nRunning Induction Furnace: up to 1200°C\n\n§8Nothing hot in front = 0 FE/t.§r",
    "§l§1COLD (back)§r\n\nAir: awful, heats up in ~12 s\nStill water: weak, §4boils§r above 100°C\nFlowing water: good, never runs out\nSnow and ice: melt with strong heat\nPacked ice: good\nBlue ice: the best",
    "§l§6CONTROLS§r\n\n§lFan§r (Off/On): costs 10 FE/t, cools more and keeps water and ice from boiling or melting.\n§lCapacitor§r Continuous or Peak (bursts up to 4x).\n§2Nothing breaks:§r if the cold side heats up, ΔT closes and it just stops.",
    "§l§6PROGRESSION§r\n§8(improve the setup)§r\n\n§lEarly:§r magma or campfire + flowing water: ~37 FE/t\n\n§lMid:§r lava + flowing water + fan: ~85 FE/t\n\n§lAdvanced:§r lava + blue ice: ~130 FE/t\n§8Ceiling: 220 FE/t§r",
    "§l§6DARRIEUS TURBINE§r\n\nA 3-block tower spun by the wind. Needs 2 free blocks above to place.\n\nFE output: §6back§r of the base (opposite the panel).\n\nWind grows with §laltitude§r and rain.",
    "§l§6BEARING§r\n\nWithout a bearing the rotor stays still: §40 FE/t§r.\n\n§lT1§r Iron: light wind only\n§lT2§r Armored Steel: 1.35x\n§lT3§r Magnetic: 1.75x, no limit\n§lGrease§r: half the wear and +10% margin.",
    "§l§6WHERE TO PLACE§r\n\n§lOpen sky§r above the top (glass and leaves block it).\n\n§l3 free blocks§r around the rotor: each block costs 5 to 10% (up to -80%).\n\nAnother turbine closer than §l5 blocks§r: -35% for both.",
    "§l§6ALTITUDE§r §8(T1, clear)§r\n\nY 64: ~18 FE/t\nY 110: ~55 FE/t\nY 160: ~105 FE/t\nY 220+: ~145 FE/t\n\nRain: x1.35\nThunderstorm: x1.70\n\nT2 gives x1.35 and T3 gives x1.75.",
    "§l§4OVERSPEED§r\n\nWind above the bearing limit: the rotor shakes, the bar blinks and the bearing wears out. At 0% the shaft §ljams§r.\n\nFix: §lAuto-Brake§r on SAFE (holds the ceiling with no wear) or a better bearing.",
    "§l§6BRAKE AND SCREEN§r\n\nRight-click the panel §llever§r: locks or releases the rotor.\n\nTo swap the bearing, §llock it first§r.\n\nThe 5x5 radar on the screen shows what blocks the wind.",
    "§l§6VIBRATION GENERATOR§r\n\nA §lPiezoelectric Crystal§r inside turns every knock into FE.\n\nRight-click with the crystal to fit it. Sneak with an empty hand: remove.\n\nFE output: sides and bottom.",
    "§l§6IMPACTS§r\n\n§lLight§r 40-80 FE: steps, pistons, blocks and bells within 6 blocks\n\n§lMedium§r 150-250: jumping on top, piston touching\n\n§lStrong§r 400-800: high fall, anvil, nearby blast",
    "§l§6THE CRYSTAL§r\n\nLasts §l500 pulses§r and cracks at the end. One pulse every 5 ticks at most.\n\nGrows in §lcocoons§r of dark rock with amber veins, Y -40 to 30. Mine the cluster with a pickaxe (Fortune helps).",
    "§l§6RECIPES§r\n\n§lBearing T1:§r 4 iron and 4 iron nuggets\n\n§lT2:§r 4 carbon steel and 4 iron nuggets\n\n§lT3:§r 4 brass, 2 copper, 2 redstone and the T2\n\n§lGrease (2):§r bottle, slime and coal",
]

# ------------------------------------------------------------------------- geradores grandes (multiblocos)
# "@img <nome> <altura>" numa linha propria desenha textures/gui/manual/<nome>.png (GuideBookScreen); a imagem ocupa
# ceil(altura / 9) linhas. Os numeros das pecas seguem a legenda de tools/livro/gerar_ilustracoes.py.
NOTE_PT = "\n§8Camada 1 = base. Seta = frente (terminal). Vazio = ar.§r"
NOTE_EN = "\n§8Layer 1 = bottom. Arrow = front (terminal). Empty = air.§r"
PT += [
    "§l§6GERADORES\nGRANDES§r\n§8(estruturas de vários blocos)§r\n\nMonte a estrutura em volta do §lterminal§r. Ele confere sozinho a cada segundo; clique nele para saber o que falta.\n\nA energia sai só pela §lTomada FE§r.",
    # Camara supercritica
    "§l§6CÂMARA SUPERCRÍTICA§r\n@img supercritical_iso 75\nTorre 3x5x3: gás comprimido e frio gira o rotor.",
    "§l§6MONTAGEM§r\n@img supercritical_camadas 116",
    "§l§6PEÇAS§r\n§l1§r Terminal\n§l2§r Base Compressora\n§l3§r Válvula de Fluido §8(1)§r\n§l4§r Tomada FE §8(1)§r\n§l5§r Vidro de Quartzo\n§l6§r Núcleo do Rotor\n§l7§r Radiador\n§8(1) = até 1, no lugar de uma base§r" + NOTE_PT,
    "§l§6COMO GERA§r\n\nCápsulas de §lCO2§r ou §lxenônio§r no terminal; água ou refrigerante na válvula.\n\n§lPartida§r: aquece e pressuriza. Na zona supercrítica: 1200 a 2800 FE/t.\n\n§4Sem resfriar, perde gás.§r",
    # Usina eletroquimica
    "§l§6USINA\nELETROQUÍMICA§r\n@img electrochem_iso 75\nTanque 5x4x3: uma pilha gigante de ácido.",
    "§l§6MONTAGEM§r\n@img electrochem_camadas 116",
    "§l§6PEÇAS§r\n§l1§r Terminal\n§l2§r Base do Tanque\n§l3§r Ácido limpo §8(1)§r\n§l4§r Ácido gasto §8(1)§r\n§l5§r Tomada FE §8(1)§r\n§l6§r Vidro Antiácido\n§l7§r Eletrodos\n§l8§r Exaustor\n§l9§r Alimentador §8(1)§r" + NOTE_PT,
    "§l§6COMO GERA§r\n\nPonha um par de lingotes: §lânodo§r e §lcátodo§r.\nCobre + zinco: 600 FE/t\nFerro + níquel: 1400\nTitânio + ouro: 2600\n\nÁcido limpo entra, o gasto sai.\n§lSobrecarga§r: 2x FE e 2x desgaste.",
    # Reator de arco
    "§l§6REATOR DE ARCO§r\n@img arc_reactor_iso 75\nTorre 3x5x3: um raio entre dois eletrodos em gás nobre.",
    "§l§6MONTAGEM§r\n@img arc_reactor_camadas 116",
    "§l§6PEÇAS§r\n§l1§r Terminal\n§l2§r Base Dielétrica\n§l3§r Entrada de Gás §8(1)§r\n§l4§r Refrigerante §8(1)§r\n§l5§r Tomada FE §8(1)§r\n§l6§r Vidro de Contenção\n§l7§r Eletrodo\n§l8§r Teto Refrigerado" + NOTE_PT,
    "§l§6COMO GERA§r\n\nArgônio: 1400 FE/t\nNeônio: 2100\nXenônio: 3400\n\nÁgua ou refrigerante na entrada. §4Em 650°C desarma§r e só religa abaixo de 300°C.\n§lAlta Tensão§r: +40% FE, calor x2.",
    # Torre de cristalizacao
    "§l§6TORRE DE\nCRISTALIZAÇÃO§r\n@img crystallizer_iso 76\nTorre 3x6x3: cristais se formam na solução fria.",
    "§l§6MONTAGEM§r\n@img crystallizer_camadas 116",
    "§l§6PEÇAS§r\n§l1§r Terminal\n§l2§r Base Coletora\n§l3§r Entrada de Solução §8(1)§r\n§l4§r Extrator §8(1)§r\n§l5§r Tomada FE §8(1)§r\n§l6§r Vidro\n§l7§r Teto da Torre\n§l8§r Núcleo Térmico" + NOTE_PT,
    "§l§6COMO GERA§r\n\nSolução (ou água) + reagente:\nQuartzo ou sal: 1500 FE/t\nAmetista: 2900\n\nCristais acumulam: §4em 100% entope§r. Drene pelo Extrator.\n§lPulso Térmico§r: 2,2x por 5 s.",
    # Acelerador
    "§l§6ACELERADOR DE\nPARTÍCULAS§r §8(Era 3)§r\n@img accelerator_iso 74\nAnel oco 7x3x7. O meio fica livre.",
    "§l§6MONTAGEM§r\n@img accelerator_camadas 80\n§8Seta = frente. Peças 4 a 7: até 1 de cada.§r",
    "§l§6PEÇAS§r\n§l1§r Terminal\n§l2§r Carcaça\n§l3§r Superímã §8(cantos)§r\n§l4§r Entrada de Ignição\n§l5§r Tomada de Saída\n§l6§r Entrada Criogênica\n§l7§r Porta de Partículas\n§l8§r Tubo de Vácuo\n§l9§r Câmara de Colisão\n§8(meio, no fundo)§r",
    "§l§6COMO GERA§r\n\nEsfrie os ímãs abaixo de 6 K com criogênico.\n§lAcelerar§r: 1500 FE/t.\nA 0,80c, §lColisão§r com alvo: 12000 a 25000 FE/t + Isótopo Exótico.\n§4Sem frio: quench.§r",
]
EN += [
    "§l§6BIG\nGENERATORS§r\n§8(multiblock structures)§r\n\nBuild the structure around the §lterminal§r. It checks by itself every second; click it to see what is missing.\n\nPower leaves only through the §lFE Socket§r.",
    "§l§6SUPERCRITICAL\nCHAMBER§r\n@img supercritical_iso 75\n3x5x3 tower: cold, dense gas spins the rotor.",
    "§l§6ASSEMBLY§r\n@img supercritical_camadas 116",
    "§l§6PARTS§r\n§l1§r Terminal\n§l2§r Compressor Base\n§l3§r Fluid Valve §8(1)§r\n§l4§r FE Socket §8(1)§r\n§l5§r Quartz Glass\n§l6§r Rotor Core\n§l7§r Radiator\n§8(1) = up to 1, replacing a base§r" + NOTE_EN,
    "§l§6HOW IT WORKS§r\n\n§lCO2§r or §lxenon§r capsules in the terminal; water or coolant in the valve.\n\n§lStart§r: heats and pressurizes. In the supercritical zone: 1200 to 2800 FE/t.\n\n§4No cooling = gas loss.§r",
    "§l§6ELECTROCHEMICAL\nPLANT§r\n@img electrochem_iso 75\n5x4x3 tank: a giant acid battery.",
    "§l§6ASSEMBLY§r\n@img electrochem_camadas 116",
    "§l§6PARTS§r\n§l1§r Terminal\n§l2§r Tank Base\n§l3§r Acid Inlet §8(1)§r\n§l4§r Acid Outlet §8(1)§r\n§l5§r FE Socket §8(1)§r\n§l6§r Acid-Proof Glass\n§l7§r Electrode Rack\n§l8§r Exhaust\n§l9§r Plate Feeder §8(1)§r" + NOTE_EN,
    "§l§6HOW IT WORKS§r\n\nInsert an ingot pair: §lanode§r and §lcathode§r.\nCopper + zinc: 600 FE/t\nIron + nickel: 1400\nTitanium + gold: 2600\n\nClean acid in, spent acid out.\n§lOverload§r: 2x FE and 2x wear.",
    "§l§6ARC REACTOR§r\n@img arc_reactor_iso 75\n3x5x3 tower: an arc between two electrodes in noble gas.",
    "§l§6ASSEMBLY§r\n@img arc_reactor_camadas 116",
    "§l§6PARTS§r\n§l1§r Terminal\n§l2§r Dielectric Base\n§l3§r Gas Inlet §8(1)§r\n§l4§r Coolant §8(1)§r\n§l5§r FE Socket §8(1)§r\n§l6§r Containment Glass\n§l7§r Electrode\n§l8§r Cooled Roof" + NOTE_EN,
    "§l§6HOW IT WORKS§r\n\nArgon: 1400 FE/t\nNeon: 2100\nXenon: 3400\n\nWater or coolant in the inlet. §4At 650°C it trips§r and only restarts below 300°C.\n§lHigh Voltage§r: +40% FE, 2x heat.",
    "§l§6CRYSTALLIZATION\nTOWER§r\n@img crystallizer_iso 76\n3x6x3 tower: crystals form in cold solution.",
    "§l§6ASSEMBLY§r\n@img crystallizer_camadas 116",
    "§l§6PARTS§r\n§l1§r Terminal\n§l2§r Collector Base\n§l3§r Solution Inlet §8(1)§r\n§l4§r Extractor §8(1)§r\n§l5§r FE Socket §8(1)§r\n§l6§r Glass\n§l7§r Tower Roof\n§l8§r Thermal Core" + NOTE_EN,
    "§l§6HOW IT WORKS§r\n\nSolution (or water) + reagent:\nQuartz or salt: 1500 FE/t\nAmethyst: 2900\n\nCrystals pile up: §4at 100% it clogs§r. Drain via the Extractor.\n§lThermal Pulse§r: 2.2x for 5 s.",
    "§l§6PARTICLE\nACCELERATOR§r §8(Era 3)§r\n@img accelerator_iso 74\nHollow 7x3x7 ring. The inside stays free.",
    "§l§6ASSEMBLY§r\n@img accelerator_camadas 80\n§8Arrow = front. Parts 4 to 7: up to 1 each.§r",
    "§l§6PARTS§r\n§l1§r Terminal\n§l2§r Casing\n§l3§r Supermagnet §8(corners)§r\n§l4§r Ignition Input\n§l5§r Output Socket\n§l6§r Cryogenic Inlet\n§l7§r Particle Port\n§l8§r Vacuum Tube\n§l9§r Collision Chamber\n§8(middle, at the back)§r",
    "§l§6HOW IT WORKS§r\n\nCool the magnets below 6 K with cryogenic fluid.\n§lAccelerate§r: 1500 FE/t.\nAt 0.80c, §lCollision§r with a target: 12000 to 25000 FE/t + Exotic Isotope.\n§4No cooling: quench.§r",
]

# ---------------------------------------------------------------------------------------- largura da fonte do MC
NARROW = {"i": 2, "l": 3, "!": 2, ".": 2, ",": 2, ":": 2, ";": 2, "'": 2, "|": 2, "t": 4, "I": 4, "k": 5, "f": 5,
          " ": 4, "(": 4, ")": 4, "[": 4, "]": 4, "<": 5, ">": 5, "*": 4, "`": 3, "\"": 4, "í": 3, "ì": 3, "°": 5}
WIDTH, LINES = 114, 14


def char_w(ch, bold):
    return NARROW.get(ch, 6) + (1 if bold and ch != " " else 0)


def runs(text):
    """Quebra '§x' em (char, bold, cor)."""
    out, bold, col, i = [], False, "0", 0
    while i < len(text):
        ch = text[i]
        if ch == "§" and i + 1 < len(text):
            code = text[i + 1]
            if code == "l":
                bold = True
            elif code == "r":
                bold, col = False, "0"
            else:
                col, bold = code, False
            i += 2
            continue
        out.append((ch, bold, col))
        i += 1
    return out


IMG_RE = re.compile(r"^@img (\S+) (\d+)$")


def wrap(page):
    """Linhas da pagina; uma linha @img vira ("IMG", nome, altura) + ceil(altura / 9) - 1 linhas ("IMG", None, ...)."""
    out, text = [], []
    for raw in page.split("\n"):
        m = IMG_RE.match(raw)
        if m:
            if text:
                out += wrap_text("\n".join(text))
                text = []
            h = int(m.group(2))
            out += [("IMG", m.group(1), h)] + [("IMG", None, h)] * ((h + 8) // 9 - 1)
        else:
            text.append(raw)
    if text:
        out += wrap_text("\n".join(text))
    return out


def wrap_text(page):
    """Quebra como o Minecraft (por palavra, em 114 px); devolve as linhas como listas de (char, bold, cor)."""
    lines = []
    cur, w = [], 0
    word, ww = [], 0
    chars = runs(page) + [("\n", False, "0")]
    for c in chars:
        ch, bold, _ = c
        if ch == "\n" or ch == " ":
            if w + ww > WIDTH and cur:
                lines.append(cur)
                cur, w = [], 0
                while word and word[0][0] == " ":
                    ww -= char_w(word[0][0], word[0][1])
                    word.pop(0)
            cur += word
            w += ww
            word, ww = [], 0
            if ch == "\n":
                lines.append(cur)
                cur, w = [], 0
            else:
                word, ww = [c], char_w(ch, bold)
        else:
            word.append(c)
            ww += char_w(ch, bold)
    return lines


def check(pages, name):
    ok = True
    heights = json.load(open(os.path.join(HERE, "alturas_ilustracoes.json"), encoding="utf-8"))
    for n, page in enumerate(pages, 1):
        for m in (IMG_RE.match(x) for x in page.split("\n")):
            if m and heights.get(m.group(1)) != int(m.group(2)):
                print(f"[{name}] pagina {n}: @img {m.group(1)} {m.group(2)} != altura gerada {heights.get(m.group(1))}")
                ok = False
    for n, page in enumerate(pages, 1):
        lines = wrap(page)
        if len(lines) > LINES:
            print(f"[{name}] pagina {n}: {len(lines)} linhas (max {LINES})")
            ok = False
    return ok


COLORS = {"0": (40, 30, 20), "6": (190, 120, 0), "1": (30, 50, 150), "4": (160, 20, 20), "8": (110, 100, 90)}


def preview(pages, path):
    scale, pw, ph = 3, 146, 180
    cols = 6
    rows = (len(pages) + cols - 1) // cols
    sheet = Image.new("RGB", (cols * (pw * scale + 12) + 12, rows * (ph * scale + 12) + 12), (30, 33, 39))
    try:
        font = ImageFont.truetype("consola.ttf", 8 * scale - 4)
        bold_font = ImageFont.truetype("consolab.ttf", 8 * scale - 4)
    except OSError:
        font = bold_font = ImageFont.load_default()
    for k, page in enumerate(pages):
        x0 = 12 + (k % cols) * (pw * scale + 12)
        y0 = 12 + (k // cols) * (ph * scale + 12)
        img = Image.new("RGB", (pw * scale, ph * scale), (236, 224, 196))
        d = ImageDraw.Draw(img)
        d.rectangle([0, 0, pw * scale - 1, ph * scale - 1], outline=(150, 120, 80), width=scale)
        d.text((pw * scale - 60, 8), f"{k + 1}/{len(pages)}", fill=(110, 100, 90), font=font)
        for li, line in enumerate(wrap(page)[:LINES]):
            if isinstance(line, tuple):
                if line[1]:
                    pic = Image.open(os.path.join(MANUAL, line[1] + ".png")).convert("RGBA")
                    img.paste(pic, (16 * scale, (16 + li * 9) * scale), pic)
                continue
            x = 16 * scale
            for ch, bold, col in line:
                d.text((x, (16 + li * 9) * scale), ch, fill=COLORS.get(col, COLORS["0"]), font=bold_font if bold else font)
                x += char_w(ch, bold) * scale
        sheet.paste(img, (x0, y0))
    sheet.save(path)


def main():
    assert len(PT) == len(EN), "pt e en com numero de paginas diferente"
    if not (check(PT, "pt") & check(EN, "en")):
        sys.exit(1)
    for fn, pages, title in (("pt_br.json", PT, "Manual dos Geradores"), ("en_us.json", EN, "Generator Manual")):
        path = os.path.join(LANG, fn)
        data = json.load(open(path, encoding="utf-8"))
        for k in [k for k in data if k.startswith("book.modtek.generators.")]:
            del data[k]
        data["item.modtek.generator_manual"] = title
        for n, page in enumerate(pages, 1):
            data[f"book.modtek.generators.{n}"] = re.sub(r"%(?!%)", "%%", page.replace("%%", "%"))
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
            f.write("\n")
    preview(PT, os.path.join(HERE, "previa_livro.png"))
    print(f"{len(PT)} paginas ok (pt + en)")


if __name__ == "__main__":
    main()
