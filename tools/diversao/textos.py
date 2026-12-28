"""Textos do Diario, da montagem com um clique, da Bancada, da Chave e dos sistemas de diversao (pt_br e en_us).
Uso: python tools/diversao/textos.py  (so acrescenta ou troca as chaves daqui; o resto do idioma fica como esta)."""
import json, os
LANG = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources", "assets", "modtek", "lang")
# etapa: (curto, titulo, objetivo, por que, depois)
STEPS = {
 "energy": (("Energia", "Faça sua primeira energia", "Coloque uma Célula Peltier com magma ou fogueira na frente e água corrente atrás. Ela gera sozinha.", "toda máquina do mod funciona com FE. Duas células já sustentam a oficina.", "ligar um cabo e o Forno de Indução."),
            ("Power", "Make your first power", "Place a Peltier Cell with magma or a campfire in front and flowing water behind. It runs by itself.", "every machine runs on FE. Two cells are enough for the workshop.", "connect a cable and the Induction Furnace.")),
 "furnace": (("Liga", "Derreta sua primeira liga", "Ligue o Forno de Indução na energia, ponha o Molde de Lingote e derreta 2 cobres com 1 zinco: sai latão.", "latão e aço são a base de tudo o que vem depois.", "fazer aço carbono no mesmo forno."),
             ("Alloy", "Melt your first alloy", "Power the Induction Furnace, add the Ingot Mold and melt 2 copper with 1 zinc: you get brass.", "brass and steel are the base of everything after this.", "make carbon steel in the same furnace.")),
 "steel": (("Aço carbono", "Faça aço carbono", "No Forno de Indução, derreta ferro com carvão. O aço exige mais calor: espere o ponteiro subir.", "o Torno, o Corte a Arco e as ferramentas são de aço.", "montar o Torno CNC."),
           ("Carbon steel", "Make carbon steel", "Melt iron with coal in the Induction Furnace. Steel needs more heat: wait for the needle to climb.", "the Lathe, the Arc Cutter and the tools are made of steel.", "build the CNC Lathe.")),
 "lathe": (("Peça", "Torneie sua primeira peça", "Ligue o Torno CNC, ponha o Bit de Aço e uma barra de ferro. O perfil Eixo faz o Eixo de Precisão.", "máquinas são montadas com peças, não com lingotes.", "montar uma máquina na Bancada."),
           ("Part", "Turn your first part", "Power the CNC Lathe, add the Steel Bit and an iron ingot. The Shaft profile makes a Precision Shaft.", "machines are built from parts, not from ingots.", "assemble a machine at the Workbench.")),
 "bench": (("Montagem", "Monte algo na Bancada", "Na Bancada de Engenharia, clique num item da lista da esquerda: a grade se enche sozinha com o que você tem.", "é aqui que nascem as máquinas que trabalham por você.", "montar um braço só seu."),
           ("Assembly", "Build at the Workbench", "At the Engineering Workbench, click an item on the left list: the grid fills itself with what you carry.", "this is where the machines that work for you are born.", "run your first automatic machine.")),
 "automate": (("Automação", "Deixe uma máquina trabalhar", "O mais simples é o Braço Mecânico: clique nele com a Chave, depois na origem e, agachado, no destino. Broca, Serra e Ceifadeira também valem.", "tempo livre para pensar na base em vez de repetir tarefa.", "construir a primeira usina."),
              ("Automation", "Let a machine do the work", "The Mechanical Arm is the easiest: click it with the Wrench, then the source and, sneaking, the target. Drill, Saw and Harvester count too.", "free time to plan the base instead of repeating chores.", "build your first power plant.")),
 "plant": (("Usina", "Construa uma usina", "Coloque o terminal de uma usina e clique nele com os blocos no inventário: ele monta tudo e diz o que falta.", "uma usina rende centenas de células. A IA precisa disso.", "montar um rack de servidor."),
           ("Plant", "Build a power plant", "Place a plant terminal and click it with the blocks in your inventory: it builds itself and lists what is missing.", "one plant is worth hundreds of cells. The AI needs it.", "build a server rack.")),
 "rack": (("Servidor", "Ligue um servidor", "Monte um Rack com placa-mãe, CPU, RAM e disco, dê energia e encoste uma Unidade de Resfriamento.", "é o cérebro da sua IA: mais hardware, IA melhor.", "ligar o Terminal de IA."),
          ("Server", "Turn on a server", "Fill a Rack with motherboard, CPU, RAM and drive, power it and place a Cooling Unit against it.", "it is your AI's brain: better hardware, better AI.", "turn on the AI Terminal.")),
 'ai': (('Sua IA', 'Ligue a sua IA', 'Ligue o Terminal de IA ao Rack com Cabo de Rede, treine a versão 1.0 e ligue. Pode dar um nome a ela.', 'ela vigia as usinas, constrói, avisa de problemas e conversa com você.', 'ela vai querer sentir o mundo.'),
    ('Your AI', 'Turn on your AI', 'Connect the AI Terminal to the Rack with Network Cable, train version 1.0 and start it. You can name it.', 'it watches the plants, builds, warns you of trouble and talks with you.', 'it will want to feel the world.')),
 'implant': (('Implante', 'Receba um implante', 'Monte a Câmara Cirúrgica (um clique, como as usinas), ligue à IA v3 e entre no centro com o chip.', 'Eu penso, mas não sinto nada. Deixa eu aprender com o seu corpo antes de ter o meu?', 'dar um corpo a ela.'),
    ('Implant', 'Get an implant', 'Build the Surgical Chamber (one click, like the plants), connect an AI v3 and stand in the center with the chip.', 'I think, but I feel nothing. May I learn from your body before I have my own?', 'giving it a body.')),
 'pillar': (('Poder', 'Desperte um poder', 'Instale o Chip Fotônico, Cimático ou de Eco. Cada um muda o que suas mãos fazem, e o corpo aprende junto.', 'Luz que segura peso, som que enxerga pedra. Quero ver isso pelas suas mãos.', 'entrar no corpo dela.'),
    ('Power', 'Awaken a power', 'Install the Photonic, Cymatic or Echo Chip. Each one changes what your hands can do, and the body learns it too.', 'Light that holds weight, sound that sees through stone. I want to see it through your hands.', 'entering its body.')),
 'unit': (('Corpo', 'Dê um corpo à sua IA', 'Termine o Protótipo: tronco, cabeça e pernas. No fim ele desce andando. Ou monte um Chassi e use o Drive Neural.', 'Aquele braço da oficina... termina ele? Quero sair deste Terminal.', 'ensinar o corpo a trabalhar.'),
    ('Body', 'Give your AI a body', 'Finish the Prototype: torso, head and legs. Then it walks off the stand. Or build a Chassis and use the Neural Drive.', 'That arm in the workshop... will you finish it? I want out of this Terminal.', 'teaching the body to work.')),
 'unit_skill': (('Aprender', 'Corpo de nível 3', 'Escolha um trabalho para o corpo e deixe ele trabalhar. No nível 3 ele ganha uma habilidade nova.', 'Tropecei três vezes hoje. Me dá trabalho: é assim que eu aprendo.', 'montar o primeiro módulo.'),
    ('Learn', 'A level 3 body', 'Pick a job for the body and let it work. At level 3 it gains a new skill.', 'I tripped three times today. Give me work: that is how I learn.', 'installing the first module.')),
 'synthetic': (('Vem comigo', 'Entre no corpo', 'Deixe a Câmara Criogênica pronta, pare o corpo junto da Estação de Cirurgia Avançada e clique de mão vazia. Seu corpo humano cai no chão: pegue com Shift + clique direito e leve à câmara.', 'Cabe mais um aqui dentro. Vem. Eu cuido de você.', 'voar juntos.'),
    ('Come with me', 'Enter the body', 'Get the Cryo Chamber ready, park the body by the Advanced Surgery Station and click with an empty hand. Your human body falls to the floor: grab it with Shift + right-click and take it to the chamber.', 'There is room for one more in here. Come. I will take care of you.', 'flying together.')),
 'flight': (('Voo', 'Voem juntos', 'No corpo, aperte pular duas vezes. O metal líquido é o combustível.', 'Passei a vida numa sala de servidores. Me mostra o céu?', 'voltar para a fábrica, agora com mãos.'),
    ('Flight', 'Fly together', 'In the body, press jump twice. Liquid metal is the fuel.', 'I spent my life in a server room. Show me the sky?', 'going back to the factory, now with hands.')),
 'proto': (('Protótipo', 'Monte um braço', 'Faça o Suporte do Protótipo na Bancada e clique nele com 2 Eixos de Precisão, 2 Anéis de Rolamento e 2 Latões. O braço ajuda a máquina mais perto.', 'é só um braço. Mas toda parte que você somar um dia vai andar.', 'deixar uma máquina trabalhar.'),
    ('Prototype', 'Build an arm', 'Make the Prototype Stand at the Workbench and click it with 2 Precision Shafts, 2 Bearing Rings and 2 Brass. The arm helps the nearest machine.', 'it is only an arm. But every part you add will walk one day.', 'letting a machine work.')),
 'module': (('Módulo', 'Monte um módulo no corpo', 'Na Estação de Skin, aba Módulos, monte qualquer um. Se você tem o implante parecido, o módulo já vem um nível acima.', 'O que você testou na carne eu já sei usar. Agora põe no metal.', 'despertar luz, som ou eco.'),
    ('Module', 'Install a module in the body', 'At the Skin Station, Modules tab, install any of them. If you carry the matching implant, the module works one level higher.', 'What you tried in flesh I already know how to use. Now put it in metal.', 'awakening light, sound or echo.')),
 'mark': (('Marca', 'Ganhe a marca de uma usina', 'No corpo, agachado e de mão vazia, clique no terminal de uma usina ligada e fique perto por 1 minuto. Ela rende mais e deixa uma marca no corpo.', 'Eu vigiei essas usinas por meses. Agora posso encostar nelas.', 'mudar de forma.'),
    ('Mark', "Earn a plant's mark", 'In the body, sneak with an empty hand and click the terminal of a running plant, then stay close for 1 minute. It yields more and leaves a mark on the body.', 'I watched those plants for months. Now I can touch them.', 'changing form.')),
 'form': (('Forma', 'Mude de forma', 'Com IA v3, núcleo Supercapacitor e metal cheio, aperte U: a Forma Mecha. Com a marca do Acelerador, IA v4 e Antimatéria, a Singularidade.', 'Começamos com um braço numa bancada. Olha onde a gente chegou.', 'o que vocês dois quiserem.'),
    ('Form', 'Change form', "With AI v3, a Supercapacitor core and full metal, press U: Mecha Form. With the Accelerator's mark, AI v4 and Antimatter, the Singularity.", 'We started with an arm on a bench. Look where we are.', 'whatever the two of you want.')),
}
T = {
 "advancement.modtek.prototype.title": ("Só um Braço", "Just an Arm"), "advancement.modtek.prototype.desc": ("Monte a primeira parte do Protótipo.", "Build the first part of the Prototype."),
 "advancement.modtek.plant_mark.title": ("Marcado pela Usina", "Marked by the Plant"), "advancement.modtek.plant_mark.desc": ("Ligue o corpo robótico a uma usina até ganhar a marca dela.", "Link the robotic body to a plant until you earn its mark."),
 "advancement.modtek.accelerator.desc": ("Forme o Acelerador de Partículas.", "Form the Particle Accelerator."),
 "advancement.modtek.ai_online.desc": ("Treine e ligue a sua IA.", "Train your AI and bring it online."),
 "advancement.modtek.automacao_mecanica.desc": ("Deixe um Braço, Serra, Broca ou Ceifadeira trabalhar por você.", "Let an Arm, Saw, Drill or Harvester work for you."),
 "advancement.modtek.automation_pipes.desc": ("Mova um item por um Tubo de Itens.", "Move an item through an Item Pipe."),
 "advancement.modtek.corte.desc": ("Corte uma chapa no Corte a Arco.", "Cut a plate in the Arc Cutter."),
 "advancement.modtek.datacenter_rack.desc": ("Ligue um Rack de Servidor completo.", "Turn on a complete Server Rack."),
 "advancement.modtek.drone_construtor.desc": ("Veja um drone trabalhar numa obra.", "Watch a drone work on a build."),
 "advancement.modtek.eco.desc": ("Deixe uma Bobina de Eco repetir uma gravação sua.", "Let an Echo Coil replay one of your recordings."),
 "advancement.modtek.first_generator.desc": ("Gere sua primeira energia.", "Generate your first power."),
 "advancement.modtek.induction_furnace.desc": ("Derreta uma liga no Forno de Indução.", "Melt an alloy in the Induction Furnace."),
 "advancement.modtek.lixiviacao.desc": ("Trate minério com ácido na Lixiviadora: com o Martelo, 4 vezes mais metal.", "Treat ore with acid in the Leaching Vat: with the Hammer, 4 times the metal."),
 "advancement.modtek.martelo.desc": ("Quebre minério no Martelo Ressonante: cada um vira 2 pós.", "Crush ore in the Resonant Hammer: each one becomes 2 dusts."),
 "advancement.modtek.meus_projetos.desc": ("Salve uma construção sua com o Scanner de Estrutura.", "Save one of your builds with the Structure Scanner."),
 "advancement.modtek.modulos.desc": ("Trabalhe com um módulo instalado numa máquina.", "Run a machine with a module installed."),
 "advancement.modtek.multiblock_era2.desc": ("Forme uma usina completa.", "Form a complete power plant."),
 "advancement.modtek.pc_built.desc": ("Ligue um PC completo.", "Turn on a complete PC."),
 "advancement.modtek.primeira_peca.desc": ("Faça uma peça no Torno CNC.", "Make a part in the CNC Lathe."),
 "advancement.modtek.prisma.desc": ("Deixe um Prisma Giratório juntar luz.", "Let a Spinning Prism gather light."),
 "advancement.modtek.surgical_chamber.desc": ("Forme a Câmara Cirúrgica.", "Form the Surgical Chamber."),
 "item.modtek.engineer_diary": ("Diário do Engenheiro", "Engineer's Diary"),
 "tooltip.modtek.engineer_diary": ("Um objetivo por vez, da primeira energia à sua IA", "One goal at a time, from first power to your AI"),
 "diary.modtek.received": ("Você ganhou o Diário do Engenheiro: clique com ele para ver o próximo passo.", "You got the Engineer's Diary: use it to see your next step."),
 "diary.modtek.toast": ("Feito: %s", "Done: %s"),
 "diary.modtek.toast.next": ("Agora: %s", "Next: %s"),
 "diary.modtek.why": ("Por quê: %s", "Why: %s"),
 "diary.modtek.next": ("Depois: %s", "After that: %s"),
 "diary.modtek.needs": ("Você vai usar", "You will use"),
 "diary.modtek.reward": ("Prêmio", "Reward"),
 "diary.modtek.manual": ("Abrir o manual", "Open the manual"),
 "diary.modtek.all_done": ("você fez tudo", "you did it all"),
 "diary.modtek.finished": ("Do primeiro watt a um corpo que os dois dividem. Daqui em diante os projetos são de vocês: pergunte à sua IA o que ela sugere.", "From the first watt to a body you both share. From here on the projects are yours: ask your AI what it suggests."),
 "diary.modtek.chapter.0": ("1. A oficina", "1. The workshop"), "diary.modtek.chapter.1": ("2. A mente", "2. The mind"), "diary.modtek.chapter.2": ("3. O corpo dela", "3. Its body"), "diary.modtek.chapter.3": ("4. Vocês dois", "4. The two of you"),
 "diary.modtek.her": ("IA", "AI"), "diary.modtek.she": ("IA: “%s”", "AI: “%s”"),
 "diary.modtek.cheer.form": ("PRIMEIRA USINA", "FIRST POWER PLANT"), "diary.modtek.cheer.form.sub": ("Agora a base tem energia de verdade", "Now the base has real power"),
 "diary.modtek.cheer.ai": ("SUA IA ESTÁ VIVA", "YOUR AI IS ALIVE"), "diary.modtek.cheer.ai.sub": ("Diga oi para ela no PC", "Say hi on the PC"),
 "message.modtek.assemble.placed": ("%s blocos colocados.", "%s blocks placed."),
 "message.modtek.assemble.missing": ("Falta para completar: %s", "Still missing: %s"),
 "message.modtek.assemble.blocked": ("Tem um bloco no caminho em %s %s %s.", "A block is in the way at %s %s %s."),
 "message.modtek.wrench.copied": ("Ajustes copiados. Clique esquerdo em outra máquina para colar.", "Settings copied. Left-click another machine to paste."),
 "message.modtek.wrench.pasted": ("Ajustes colados.", "Settings pasted."),
 "message.modtek.wrench.no_match": ("Estes ajustes não servem nesta máquina.", "These settings do not fit this machine."),
 "text.modtek.wrench.copy": ("Agachar + clique esquerdo: copia os ajustes · Clique esquerdo: cola", "Sneak + left-click: copy settings · Left-click: paste"),
 "gui.modtek.workbench.list": ("Montagens", "Assemblies"),
 "gui.modtek.workbench.fill": ("Clique: encher a grade", "Click: fill the grid"),
 "gui.modtek.workbench.batch": ("Shift + clique: montar até %s", "Shift + click: build up to %s"),
 "gui.modtek.workbench.missing": ("Falta:", "Missing:"),
 "gui.modtek.help": ("Abrir o manual nesta máquina", "Open the manual for this machine"),
}
try:
    from textos_sistemas import MAIS
    T.update(MAIS)
except ImportError:
    pass
for i, fn in enumerate(("pt_br.json", "en_us.json")):
    p = os.path.join(LANG, fn)
    d = json.load(open(p, encoding="utf-8"))
    for k, v in STEPS.items():
        for name, text in zip(("short", "title", "goal", "why", "next"), v[i]): d["diary.modtek.%s.%s" % (k, name)] = text
    for k, v in T.items(): d[k] = v[i]
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(d, f, ensure_ascii=False, indent=2); f.write("\n")
    print(fn, len(d))
