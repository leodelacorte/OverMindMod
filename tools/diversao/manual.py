"""Paginas 47+ do manual (oficina, automacao, quimica, IA, internet, poderes, androide, corpo) e nomes dos capitulos.
Confere se cada pagina cabe. Uso: python tools/diversao/manual.py"""
import json, os, re, sys
LANG = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources", "assets", "modtek", "lang")
FIRST = 47
P = [
 # Comeco
 ("PRIMEIROS PASSOS", "O §lDiário do Engenheiro§r mostra um objetivo por vez. Você o ganha ao fazer a primeira peça do mod.\n\n1. Célula Peltier\n2. Forno de Indução\n3. Aço e Torno\n4. Bancada\n5. Braço Mecânico",
  "FIRST STEPS", "The §lEngineer's Diary§r shows one goal at a time. You get it with your first mod item.\n\n1. Peltier Cell\n2. Induction Furnace\n3. Steel and Lathe\n4. Workbench\n5. Mechanical Arm"),
 ("USINA EM 1 CLIQUE", "Coloque o terminal da usina e clique nele com os blocos no inventário. Ele monta tudo e diz no chat o que falta. Nada seu é destruído.",
  "ONE-CLICK PLANT", "Place the plant terminal and click it with the blocks in your inventory. It builds itself and tells you what is missing. Nothing of yours is destroyed."),
 # Bancada e chave
 ("BANCADA", "Clique num item da lista da esquerda: a grade se enche com o que você tem.\n\n§lShift + clique§r monta vários de uma vez.\n\nVerde: dá para montar. Cinza: passe o mouse e veja o que falta.",
  "WORKBENCH", "Click an item on the left list: the grid fills with what you carry.\n\n§lShift + click§r builds many at once.\n\nGreen: ready. Gray: hover to see what is missing."),
 ("CHAVE", "• Clique: gira\n• Agachar + clique: desmonta\n• Agachar + clique esquerdo: copia ajustes\n• Clique esquerdo: cola em outra igual",
  "WRENCH", "• Click: rotate\n• Sneak + click: dismantle\n• Sneak + left-click: copy settings\n• Left-click: paste to another one"),
 # Automacao
 ("BRAÇO MECÂNICO", "Leva itens entre máquinas e baús por 40 FE/t.\n\nCom a §lChave§r: clique no braço, depois na origem e, agachado, no destino. Alcance de 6 blocos.",
  "MECHANICAL ARM", "Moves items between machines and chests for 40 FE/t.\n\nWith the §lWrench§r: click the arm, then the source and, sneaking, the target. Reach: 6 blocks."),
 ("NO CAMPO", "§lCeifadeira:§r colhe e replanta 7x7, 80 FE cada.\n§lSerra:§r árvores de até 128 toras.\n§lBroca:§r 1x1 ou túnel 3x3, 250 FE por bloco.",
  "IN THE FIELD", "§lHarvester:§r cuts and replants 7x7, 80 FE each.\n§lSaw:§r trees up to 128 logs.\n§lDrill:§r 1x1 or 3x3 tunnel, 250 FE per block."),
 ("MÓDULOS", "Cada máquina aceita até 4.\n\n§lVelocidade:§r +50% de ritmo, +25% de FE\n§lEficiência:§r -15% de FE\n§lAlcance:§r área maior",
  "MODULES", "Each machine takes up to 4.\n\n§lSpeed:§r +50% pace, +25% FE\n§lEfficiency:§r -15% FE\n§lRange:§r larger area"),
 ("LADOS", "O mapa na tela da máquina mostra os 6 lados. Clique num lado para escolher entrada, saída ou nada. Um baú encostado na saída recebe tudo.",
  "SIDES", "The map on the machine screen shows its 6 sides. Click a side to set input, output or nothing. A chest on the output gets everything."),
 # Pecas
 ("TORNO CNC", "Precisa de um §lBit§r e de lingotes. O perfil escolhe a peça: eixo, rolamento, pino, bucha, parafuso ou carcaça.\n\nIdeal: 64 FE/t. Com menos, trabalha devagar.",
  "CNC LATHE", "Needs a §lBit§r and ingots. The profile picks the part: shaft, bearing, pin, bushing, screw or housing.\n\nIdeal: 64 FE/t. With less it works slowly."),
 ("CORTE A ARCO", "Corta chapas com um §lEletrodo§r: tiras, perfis, circuitos, gabinetes e grades.\n\nIdeal: 128 FE/t. A sucata volta ao forno.",
  "ARC CUTTER", "Cuts plates with an §lElectrode§r: strips, beams, circuits, cabinets and grilles.\n\nIdeal: 128 FE/t. Scrap goes back to the furnace."),
 ("MARTELO", "O Martelo Ressonante quebra minério em §l2 pós§r com um Cristal Ressonador.\n\nDireto no forno: 1x\nMartelo: 2x\nÁcido + Martelo: 4x",
  "HAMMER", "The Resonant Hammer crushes ore into §l2 dusts§r with a Resonator Crystal.\n\nFurnace only: 1x\nHammer: 2x\nAcid + Hammer: 4x"),
 ("FORNO", "Com pouca energia o Forno de Indução trabalha devagar, mas termina. Duas Peltiers do começo já derretem uma liga em poucos minutos.",
  "FURNACE", "On little power the Induction Furnace is slow but still finishes. Two early Peltiers melt an alloy within minutes."),
 # Quimica
 ("LIXIVIADORA", "Minério com ácido vira 2 concentrados. No Martelo, cada um vira 2 pós.\n\nGasta 160 FE/t por 5 s. Encoste uma Recicladora para o ácido voltar.",
  "LEACHING VAT", "Ore and acid become 2 concentrates. In the Hammer each gives 2 dusts.\n\nUses 160 FE/t for 5 s. Put a Recycler next to it to get the acid back."),
 ("RECICLADORA", "1000 mB de ácido gasto voltam como 950 mB limpos por 15.000 FE.\n\nDa água sai só 250 mB, por 60.000 FE.",
  "RECYCLER", "1000 mB of spent acid return as 950 mB clean for 15,000 FE.\n\nFrom water you get only 250 mB, for 60,000 FE."),
 ("CRIOGENIA", "Água e gelo viram refrigerante a 4 K, 50.000 FE por vez.\n\nNeve: 250 mB\nGelo: 500 mB\nCompactado: 1000 mB\nAzul: 2000 mB",
  "CRYOGENICS", "Water and ice become 4 K coolant, 50,000 FE per batch.\n\nSnow: 250 mB\nIce: 500 mB\nPacked: 1000 mB\nBlue: 2000 mB"),
 ("ONDE USAR", "O refrigerante mantém o §lAcelerador§r frio. O ácido move a §lUsina Eletroquímica§r e a Lixiviadora.",
  "WHERE IT GOES", "Coolant keeps the §lAccelerator§r cold. Acid runs the §lElectrochemical Plant§r and the Leaching Vat."),
 # IA
 ("SUA IA", "Ligue o Terminal ao Rack com Cabo de Rede, treine e ligue.\n\nv1: responde\nv2: regras e obras\nv3: controla usinas\nv4: piloto automático\n\nUm Nobreak protege o treino.",
  "YOUR AI", "Connect the Terminal to the Rack with Network Cable, train and boot.\n\nv1: answers\nv2: rules and builds\nv3: runs plants\nv4: autopilot\n\nA UPS protects training."),
 ("CONVERSE", "• o que eu faço?\n• status, energia\n• desliga tudo\n• quando rack passar de 80 graus desliga todas as usinas\n• fica quieta",
  "TALK", "• what should I do?\n• status, energia\n• desliga tudo\n• suggest\n• be quiet"),
 ("COMPANHIA", "Ela avisa quando uma usina para, comemora recordes e sugere projetos.\n\nFala só com o dono, a até 48 blocos, ou em qualquer lugar com o Link Neural.",
  "COMPANY", "It warns when a plant stops, cheers records and suggests projects.\n\nIt speaks only to its owner, within 48 blocks, or anywhere with a Neural Link."),
 ("CHIPS", "Cada chip muda o jeito e o talento:\nAnalista: menos calor\nEngenheiro: treino +15%\nSentinela: alerta 2x\nCaótico: treino +25%, mais calor",
  "CHIPS", "Each chip changes mood and talent:\nAnalyst: less heat\nEngineer: training +15%\nSentinel: 2x alerts\nChaotic: training +25%, more heat"),
 # Internet
 ("INTERNET TEK", "Publique o Terminal e ligue um §lRoteador§r (64 blocos) ou uma §lAntena§r (todas as dimensões).\n\nCada rede tem um site com mural. Uma senha protege as suas usinas.",
  "TEK INTERNET", "Publish the Terminal and add a §lRouter§r (64 blocks) or an §lAntenna§r (every dimension).\n\nEach network has a site with a guestbook. A password protects your plants."),
 ("SENHA", "Diga à IA:\n• definir senha 1234\n• senha 1234 (entrar)\n\nTrês erros travam por 30 s.",
  "PASSWORD", "Tell the AI:\n• definir senha 1234\n• senha 1234 (log in)\n\nThree mistakes lock it for 30 s."),
 ("MERCADO", "Em tek://mercado, segure o produto numa mão e a amostra do preço na outra e clique em §lAnunciar§r.\n\nO item fica guardado. Na troca, um drone leva o pacote até cada um.",
  "MARKET", "At tek://mercado, hold the goods in one hand, a sample of the price in the other and press §lList it§r.\n\nThe item is kept safe. When traded, a drone brings each side its package."),
 ("CORREIO", "Em tek://correio, escreva o nome do jogador e a mensagem. Chega mesmo se ele estiver fora do servidor.",
  "MAIL", "At tek://correio, write the player's name and the message. It arrives even if they are offline."),
 # Poderes
 ("CIRURGIA", "A Câmara Cirúrgica (3x4x3) monta com um clique e precisa de IA v3.\n\nEntre no centro com o implante. Quanto melhor a IA, menor o risco.",
  "SURGERY", "The Surgical Chamber (3x4x3) builds with one click and needs an AI v3.\n\nStand in the center with the implant. A better AI means less risk."),
 ("SINAL", "Os poderes gastam §lSinal§r. Ele sobe 250 por segundo dentro da sua rede: 64 blocos do Roteador ou qualquer lugar com Antena.",
  "SIGNAL", "Powers spend §lSignal§r. It fills 250 per second inside your network: 64 blocks from a Router, or anywhere with an Antenna."),
 ("LUZ E SOM", "§lManopla Prismática:§r ponte, parede, escada, plataforma, espinhos e domo de luz.\n\n§lDiapasão:§r escaneia, solta minério, cria ondas e atrai.",
  "LIGHT AND SOUND", "§lPrismatic Gauntlet:§r bridge, wall, stairs, platform, spikes and dome of light.\n\n§lTuning Fork:§r scans, loosens ore, makes waves and pulls."),
 ("ECO", "Com o §lDisco§r, agache e clique para gravar 30 s de ações. A Bobina de Eco repete tudo.\n\nO Carretel guarda impactos e marca lugares.",
  "ECHO", "With the §lDisc§r, sneak and click to record 30 s of actions. The Echo Coil repeats them.\n\nThe Reel stores impacts and marks places."),
 # Androide
 ("CORPO COM IA", "Use o Chassi no chão e encoste o §lDrive Neural§r com a IA.\n\nDiga no chat §l!ia minere diamantes§r: ele cava, mata monstros, foge de lava e volta.",
  "BODY WITH AI", "Use the Chassis on the ground, then the §lNeural Drive§r with your AI.\n\nSay §l!ia mine diamonds§r in chat: it digs, kills monsters, runs from lava and returns."),
 ("ELE APRENDE", "Trabalhar dá experiência.\nNv 3: habilidade em cada modo\nNv 6: alcança 9 blocos\nNv 9: se conserta\n\nO que ele sabe vai junto no Drive.",
  "IT LEARNS", "Work gives experience.\nLv 3: a skill in each mode\nLv 6: reaches 9 blocks\nLv 9: repairs itself\n\nWhat it knows travels in the Drive."),
 ("DRONE", "A Estação de Drone constrói o que você pedir: §ocasa moderna, fazenda de trigo§r.\n\nEla usa o próprio estoque (27) e os baús encostados.",
  "DRONE", "The Drone Dock builds what you ask for: §ocasa moderna, farm de trigo§r.\n\nIt uses its own stock (27) and the chests next to it."),
 ("SEUS PROJETOS", "O §lScanner§r salva uma construção de até 32x32x32. O Projetor Holográfico mostra o holograma, e o drone monta.",
  "YOUR PROJECTS", "The §lScanner§r saves a build up to 32x32x32. The Holo Projector shows it, and the drone builds it."),
 # Corpo
 ("CORPO ROBÓTICO", "Entre nele: pare o corpo junto da Estação de Cirurgia Avançada e clique de mão vazia.\n\nTecla §lN§r: painel. A IA também dirige com você dentro; §lShift§r assume.\n\nGuarde o humano em §l15 min§r.",
  "ROBOTIC BODY", "Enter it: park the body by the Advanced Surgery Station and click empty-handed.\n\n§lN§r key: panel. The AI can drive with you inside; §lShift§r takes over.\n\nStore your human body in §l15 min§r."),
 ("DOIS CORPOS", "§lRobô:§r não respira nem come, pula mais alto e se conserta, mas vive de bateria.\n\n§lHumano:§r comer cura na hora. Ele cai no chão na troca: §lShift + clique direito§r pega.",
  "TWO BODIES", "§lRobot:§r no air or food, jumps higher and repairs itself, but lives on battery.\n\n§lHuman:§r eating heals at once."),
 ("BATERIA", "Fica no lugar da fome. Correr, voar e consertar gastam.\n\nRecarrega a 2 blocos de um Cubo de Energia ou Estação de Drone. Vazia, o corpo fica lento, mas não morre.",
  "BATTERY", "It replaces hunger. Sprinting, flying and repairs use it.\n\nIt charges within 2 blocks of an Energy Cube or Drone Dock. Empty, the body is slow but does not die."),
 ("PODERES", "O corpo já tem tudo dentro, sem vestir armadura. Pular duas vezes voa. O §lmetal líquido§r é o combustível: reponha na Estação de Skin.\n\nSegure a Roda de Ações para ver tudo.",
  "POWERS", "It is all inside the body, no armor to wear. Jump twice to fly. The §lliquid metal§r is the fuel: refill it at the Skin Station.\n\nHold the Action Wheel to see it all."),
 ("MÓDULOS", "Estação de Skin, aba §lMódulos§r: monte núcleo, escudo, sensor, servos e asas solares, do Mk1 ao Mk4.\n\nCada Mk ligado ocupa processamento. IA mais nova e núcleo melhor dão mais.",
  "MODULES", "Skin Station, §lModules§r tab: install a core, shield, sensor, servos and solar wings, Mk1 to Mk4.\n\nEach active Mk uses processing. A newer AI and a better core give more."),
 ("IA NO CORPO", "Tecla §lN§r: painel do corpo.\n\n§lPiloto:§r a IA leva para casa, luta, colhe, cuida da fábrica e constrói.\n§lCopiloto:§r ela avisa, sugere (§lJ§r aceita) e reage por você.\n§lBase:§r ligue usinas e peça itens por drone.",
  "AI IN THE BODY", "§lN§r key: body panel.\n\n§lPilot:§r the AI goes home, fights, harvests, tends the factory and builds.\n§lCopilot:§r it warns, suggests (§lJ§r accepts) and reacts for you.\n§lBase:§r switch plants and order items by drone."),
 ("USAR MÓDULOS", "Tecla §lR§r: toque usa o módulo escolhido; segure para escolher outro.\n\nVisão, mira, broca, plasma, garra, solda, salto, retorno à base e autodestruição usam a tecla. Os outros agem sozinhos.",
  "USING MODULES", "§lR§r key: tap to use the chosen module; hold to pick another.\n\nVision, targeting, drill, plasma, claw, welder, blink, recall and self-destruct use the key. The rest work on their own."),
 ("DUAS CAMADAS", "Por dentro, um robô de §lferro§r. Por fora, a skin de §lmetal líquido§r.\n\nArmas, poderes e golpes gastam metal, e a skin rasga. Sem metal sobra só o robô.\n\nReponha na Estação de Skin.",
  "TWO LAYERS", "Inside, an §liron§r robot. Outside, a skin of §lliquid metal§r.\n\nWeapons, powers and hits use metal, and the skin tears. With none left, only the robot remains.\n\nRefill it at the Skin Station."),
 ("FORMAS", "Tecla §lU§r ou painel §lN§r.\n\n§lMecha:§r 60 s de gigante. IA v3 e núcleo Supercapacitor.\n§lSingularidade:§r 30 s de buraco negro. IA v4, Antimatéria e a §lmarca§r do Acelerador. Esvazia o corpo.",
  "FORMS", "§lU§r key or §lN§r panel.\n\n§lMecha:§r 60 s as a giant. AI v3 and Supercapacitor core.\n§lSingularity:§r 30 s as a black hole. AI v4, Antimatter and the Accelerator §lmark§r. Drains the body."),
 ("OUTROS CORPOS", "§lEnxame:§r até 3 corpos seus lutam junto. Pede IA v3.\n\n§lReserva:§r marque um corpo com 50 mil FE. Se o seu cair, você acorda nele e as suas coisas ficam no antigo.",
  "MORE BODIES", "§lSwarm:§r up to 3 of your bodies fight with you. Needs AI v3.\n\n§lReserve:§r pick a body with 50k FE. If yours falls you wake up there, and your things stay in the old one."),
 ("METAS DA IA", "Com IA v4 na base, diga §lquero 10 mil FE/t§r: ela faz um plano e avisa cada etapa.\n\nEla também avisa o que vai acabar.\n\nPergunte §lo que você lembra?§r",
  "AI GOALS", "With an AI v4 at the base, say §lI want 10k FE/t§r: it makes a plan and tells you each step.\n\nIt also warns what is running out.\n\nAsk §ldo you remember?§r"),
 ("PROTÓTIPO", "Monte o corpo aos poucos no §lSuporte§r: braço, tronco, cabeça e pernas. Clique com as peças; ele diz o que falta.\n\nCada parte ajuda uma máquina perto. Com as pernas, vira um Androide.",
  "PROTOTYPE", "Build the body bit by bit on the §lStand§r: arm, torso, head and legs. Click with the parts; it says what is missing.\n\nEach part helps a nearby machine. With legs, it becomes an Android."),
 ("UMA MENTE SÓ", "A IA da base e a do corpo são a mesma.\n\nCom sinal da rede, os servidores dão §lprocessamento§r extra. Sem sinal, os módulos que não cabem dormem e depois voltam.\n\nUm implante vale §l+1 Mk§r.",
  "ONE MIND", "The base AI and the body AI are the same.\n\nWith network signal, servers lend extra §lprocessing§r. Without it, modules that do not fit sleep, then return.\n\nAn implant is worth §l+1 Mk§r."),
 ("LIGAR-SE", "No corpo, §lShift + clique§r de mão vazia numa máquina: ela rende mais e a usina carrega você.\n\n1 minuto numa usina grande ligada deixa uma §lmarca§r. Veja as cinco no painel §lN§r.",
  "LINKING", "In the body, §lsneak + click§r a machine empty-handed: it yields more and plants charge you.\n\n1 minute at a big running plant leaves a §lmark§r. See all five in the §lN§r panel."),
 ("LUZ, ONDA E ECO", "§lLuz:§r ponte; olhe para cima, escada; para baixo, plataforma; Shift, domo.\n§lOnda:§r num bloco, mostra os iguais. No ar, atordoa em volta.\n§lEco:§r repete seus últimos golpes.",
  "LIGHT, WAVE, ECHO", "§lLight:§r bridge; look up, stairs; down, platform; Shift, dome.\n§lWave:§r on a block, shows its kind. In the air, stuns around you.\n§lEcho:§r repeats your last blows."),
]
CH = [("Índice", "Index"), ("Peltier", "Peltier"), ("Eólica", "Wind"), ("Piezo", "Piezo"), ("Supercrítica", "Supercrit."), ("Eletroquím.", "Electrochem"), ("Reator Arco", "Arc Reactor"),
      ("Cristalização", "Crystallizer"), ("Acelerador", "Accelerator"), ("Minérios", "Ores"), ("Data Center", "Data Center"),
      ("Começo", "First Steps"), ("Bancada", "Workbench"), ("Automação", "Automation"), ("Peças", "Parts"), ("Química", "Chemistry"), ("IA", "AI"), ("Internet", "Internet"),
      ("Poderes", "Powers"), ("Corpo com IA", "AI body"), ("Corpo", "Body")]
NARROW = {**{c: 2 for c in "i.,:;!'|"}, **{c: 3 for c in "l`"}, **{c: 4 for c in "tI[] "}, **{c: 5 for c in "fk\"()<>*{}"}}
def width(s, bold):
    return sum(NARROW.get(c, 6) + (1 if bold else 0) for c in s)
def lines(text):
    n = 0
    for par in text.split("\n"):
        n += 1; x = 0; bold = False
        for w in re.findall(r"\S+\s*", par):
            ww = 0
            for piece in re.split(r"(§.)", w):
                if piece == "§l": bold = True
                elif piece.startswith("§"): bold = False if piece == "§r" else bold
                else: ww += width(piece, bold)
            if x and x + ww - 4 > 118: n += 1; x = 0
            x += ww
    return n
bad = 0
for i, fn in enumerate(("pt_br.json", "en_us.json")):
    p = os.path.join(LANG, fn); d = json.load(open(p, encoding="utf-8"))
    for k, page in enumerate(P):
        num = FIRST + k
        text = "§l§6%s§r\n\n%s" % (page[i * 2], page[i * 2 + 1])
        room = 15 if num % 2 else 14
        if lines(text) > room: bad += 1; print("nao cabe:", fn, num, page[i * 2], lines(text), "de", room)
        d["book.modtek.generators.%d" % num] = text
    d["book.modtek.generators.1"] = ("§l§6MANUAL MODTEK§r\n\nEscolha um capítulo na barra ao lado, ou aperte §l?§r na tela de qualquer máquina.\n\nNovo aqui? Abra §lComeço§r.\n\n§8Energia: do Peltier ao Acelerador§r",
        "§l§6MODTEK MANUAL§r\n\nPick a chapter on the side bar, or press §l?§r on any machine screen.\n\nNew here? Open §lFirst Steps§r.\n\n§8Power: from Peltier to the Accelerator§r")[i]
    for k, c in enumerate(CH): d["book.modtek.chapter.%d" % k] = c[i]
    d["gui.modtek.book.prev"] = ("< Anterior", "< Previous")[i]; d["gui.modtek.book.next"] = ("Próxima >", "Next >")[i]; d["gui.modtek.book.page"] = ("Pág. %s / %s", "Page %s / %s")[i]
    with open(p, "w", encoding="utf-8", newline="\n") as f: json.dump(d, f, ensure_ascii=False, indent=2); f.write("\n")
print("capitulos largos:", [x for c in CH for x in c if width(x, False) > 65])
print("paginas ate", FIRST + len(P) - 1, "problemas", bad)
