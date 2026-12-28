# Roteiro de teste no jogo (sessão de 2026-12-19)

Abrir com `./gradlew runClient` (o JEI já vem junto no cliente de teste). Mundo criativo plano é o mais rápido.
Anotar o que estiver errado com o número do item.

## 1. Visual dos multiblocos (Era 2 cerâmica, Era 3 industrial)
1. Montar a Torre de Cristalização, a Câmara Supercrítica, o Reator de Arco, a Usina Eletroquímica e o Acelerador
   (o holograma do controlador mostra onde vai cada bloco). Conferir: modelo novo aparece ao formar, sem buracos,
   sem piscar (z-fight), vidro translúcido, portas no lugar certo, nada sobrando do modelo antigo.
2. Blocos soltos e ícones na aba criativa: paleta nova (cinza-aço/latão/cobre; Acelerador grafite/ciano).
3. Datacenter: UPS, Nó de E/S Redstone (acende com redstone), Câmera de Segurança, Doca de Drones.

## 2. Animações, sons e partículas
4. Ligar cada máquina (Creative Source / Núcleo Infinito dão energia): luzes acendem devagar e pulsam; ventoinha do
   teto gira (Cristalização, Supercrítica, Reator); ao desligar, luzes apagam e a ventoinha para devagar.
5. Sons: partida, loop que acompanha a intensidade e parada em Forno, Cristalização, Supercrítica, Reator,
   Eletroquímica, Acelerador, Peltier, Turbina, Torno, Corte; pisada no Piezo; "tim" quando o Forno termina.
6. Partículas novas: fagulha de latão (Forno/Torno/Corte), faísca de arco, vapor, bolha, floco de gelo, pixel de dado.

## 3. Máquinas novas
7. Torno CNC: lingote de ferro + Bit de Aço Carbono, perfil "Eixo" -> Eixo de Precisão + Limalha às vezes.
   Testar: sem bit (status FALTA FERRAMENTA), aço com bit de aço (FERRAMENTA FRACA), pouca energia (LENTO),
   bit quebrando, funil por cima entrando e funil por baixo tirando.
8. Corte a Arco: Chapa de Cobre (2 lingotes empilhados) + Eletrodo de Grafite, gabarito "Tiras".
9. Bancada: montar um Braço Mecânico com parafuso, rolamentos, eixo, ferro e redstone; fechar a tela com itens
   na grade (devem voltar ao inventário); shift-clique no resultado.
10. JEI: abrir as categorias Forno, Torno, Corte e Bancada (clicar na máquina no JEI mostra as receitas).

## 4. Sobrevivência (mundo novo)
11. Caminho: Peltier (mesa) -> Forno + Molde de Lingote -> latão -> aço (2 Peltiers) -> Torno/Corte -> peças ->
    Bancada -> máquinas. Ver se algo trava.

## 5. Fase 1 — Simulação 3D
12. Terminal de IA: botão "Simulações" abre a biblioteca; pastas Farms/, Maquinas do mod/, Construcoes da IA/;
    buscar "fero" (com erro) deve achar a Fazenda de Ferro.
13. Janela 3D: arrastar gira, roda aproxima, Shift+roda mostra camada por camada; lista de materiais com contagem.
14. Projetor Holográfico: colocar no chão, escolher a Torre de Cristalização, "Projetar aqui"; blocos fantasma
    ciano aparecem em cima; colocar um bloco certo some o fantasma; bloco errado fica vermelho; "Girar 90°".

## 6. Fase 2 — Disco de Rotina
15. Pegar o Disco de Rotina, agachar + clique no ar (começa a gravar, disco brilha). Abrir um baú, tirar 16 ferro,
    fechar; abrir o Forno de Indução, pôr o ferro, fechar. Agachar + clique (para). Tooltip mostra os 2 passos.
16. Clicar num Braço Mecânico (com energia) a até 6 blocos dos dois: ele gira até o baú, pega, gira até o forno,
    põe, e repete. Baú vazio: ele espera sem travar. Agachar com mão vazia devolve o disco.

## 7. Fase 4 — Câmara Cirúrgica
17. Projetor Holográfico com "Câmara Cirúrgica" (Maquinas do mod) ajuda a montar o 3x4x3; o controlador mostra o
    holograma enquanto falta peça; ao fechar, vira a câmara formada (braços recolhidos, luzes fracas).
18. Ligar o controlador por cabo a um Data-Center com IA v3+; abrir o painel: requisitos com ✔/✘ e precisão.
19. Entrar no centro, escolher um chip, INICIAR: escaneia, escurece a visão, braços vão à cabeça com faíscas e som de
    monitor cardíaco, fecha; chip instalado com calibração. Sair no meio: aborta e devolve o chip.
20. Sair/entrar no mundo: o chip continua instalado (capability). Remover chip pelo painel devolve o item.

## 8. Fase 5 — Pilar Fotônica
21. Instalar o Chip Fotônico (câmara): barra de SINAL aparece acima da hotbar; perto de um Roteador da rede ela enche.
22. Manopla Prismática: agachar + clique troca o modo; Ponte (sobre um buraco), Parede, Plataforma (pular de um
    penhasco e usar), Espinhos (mirar em mobs). A luz some sozinha depois de alguns segundos e não dropa nada.
23. Prisma Giratório ao sol: clique mostra fótons e taxa; o cristal gira mais rápido de dia.
24. Tear de Luz ligado por cabo aos prismas: clique → "Ponte de Luz" → Projetar; dar redstone: a ponte aparece e se
    mantém; tirar redstone: some em ~3 s. Agachar + clique = esteira (itens/jogador são empurrados).

## 9. Fase 5 — Pilares 2 e 3
25. Chip Cimático + Diapasão: agachar + clique num minério de ferro (afina); modo Escanear: contornos ciano através da
    pedra por 10 s; modo Soltar num bloco perto: o minério cai sem quebrar a pedra em volta.
26. Afinar num zumbi; modo Onda: só zumbis são jogados longe/atordoados; Contra-frequência: dano de zumbi cai a 20%.
27. Sino Debulhador (com energia) afinado no trigo, baú embaixo: só o trigo maduro é colhido e replantado.
28. Martelo Ressonante + Cristal Ressonador: minério bruto → 2 pós (+ cascalho às vezes); pó → lingote no forno; JEI mostra.
29. Disco de Cristal: gravar (agache + clique), andar, tirar itens de um baú, colher trigo, plantar sementes, parar.
    Bobina ligada a Data-Center com RAM: o Eco violeta refaz o caminho e as ações em ciclo. Sem RAM: mensagem.
30. Chip de Eco + Carretel: armar impacto, levar dano/queda (parte some e fica guardada), soltar = impulso.
    Modo Marco: marcar, andar longe, voltar.

## 10. Fase 6 — Construção automática e farms
31. Projetor encostado num cabo da rede + Estação de Drone na mesma rede (IA v3+). Escolher "Fazenda de Lava", "Projetar
    aqui", "Construir sozinho": o drone ergue tudo, com hexágonos de luz em cada bloco e o plano de luz varrendo a obra.
32. Sobrevivência: baú com parte do material encostado na Estação. Deve parar em "Falta material: X" e seguir ao repor.
    Conferir que a Estação gasta 500 FE por bloco e devolve o balde vazio.
33. Pôr um bloco no caminho: a obra avisa a posição e não o quebra. Pausar/retomar; sair e voltar ao mundo no meio.
34. "Girar 90°" antes de construir: baús, funis e pistões devem sair virados certo.
35. Braço Mecânico livre encostado no cabo, a até 6 blocos da obra: ajuda a pôr blocos. Duas Estações: duas vezes mais rápido.
36. No PC: "constroi fazenda de melancia", "status da obra", "pausar obra", "retomar obra", "cancelar obra".
37. Farms funcionando: cana, bambu, melancia, abóbora (pistões disparam e o item chega ao baú), lava, fornalha, torre de
    mobs (queda deixa vivo com pouca vida), criadouro (nasce filhote), horta ressonante. Ferro: o portão segura a lava.
38. Braço Mecânico agora gasta FE de verdade: sem energia ele para.

## 11. Rodada de qualidade (só o que precisa de olho humano; o resto está nos testes automáticos)
39. Tela nova da Broca, Serra, Ceifadeira, Braço, Quarry, Sintetizador, Estação de Drone, Recicladora, Criogênica e Lixiviadora:
    nada cortado, textos legíveis, botões de redstone/modo/lados respondem, módulos entram nos 3 slots da direita.
40. Item visível no Torno (bandeja da frente), no Corte (sobre a chapa) e no Martelo (sobre o cristal): posição e tamanho.
41. Terminal de IA: 4 botões cabem; passar o mouse em RAM, VRAM, DISK, CPU mostra o efeito; Overclock liga e descansa.
42. Scanner de Estrutura: escanear a casa, achar em Meus Projetos, projetar e construir.
43. Lixiviadora + Recicladora encostadas: o ácido gasto volta sozinho. JEI mostra a categoria nova.
44. Começo no survival: a Peltier sustenta as primeiras máquinas? Agora Braço, Broca e cia. gastam energia de verdade.

## 12. Visual novo (só dá para conferir olhando)
45. Braço: ombro e cotovelo dobram, a garra fecha no item e aponta para o baú certo (antes apontava espelhado no leste/oeste).
46. Broca nas 6 direções (cima e baixo também): ponta gira, avança e recua. Serra e Ceifadeira giram só trabalhando.
47. Drone: nariz na direção do voo, inclina, leva o bloco nos ganchos, feixe até a obra, zumbido não irrita.
48. Quarry (feixe para baixo), Sintetizador (item flutuando, anel varrendo), tanques da Recicladora, Criogênica e Lixiviadora sobem e descem.
49. Torno: a barra vira peça aos poucos na cor do metal. Corte: risco em brasa que esfria; a chapa anda, a cabeça não sai do trilho.
50. Tubos de item: itens visíveis andando pelas janelas. Cabos: pulso dourado correndo para longe do gerador; parado sem energia.
51. Blocos de construção: escadas em todas as quinas, vidro e grade sem face interna estranha, corrimão conecta, luminária ilumina.
52. Sons novos: volume e emenda dos loops; nenhum estalo.
53. FPS com ~30 máquinas ligadas juntas (F3) antes e depois de olhar para elas.

## Beleza, Fase 1 (blocos refeitos em 2026-12-22)
- [ ] Os 7 blocos viram a frente para quem coloca (a Plataforma nao tem frente) e nao ha buraco preto nos vizinhos.
- [ ] Motor Atomizado: volante gira, os 2 pistoes sobem e descem em tempos opostos, luz verde acesa a direita.
- [ ] Tambores: item, barra ambar e numero certos na frente; esvaziar apaga tudo.
- [ ] Plataforma: apagada sem par, ambar girando devagar com par, facho de luz ao viajar.
- [ ] Camara Criogenica: vazia, a tampa abre ao chegar perto; com corpo, fica fechada e mostra o corpo congelado no vidro.
- [ ] Cirurgia Avancada: arco parado sem chassi, devagar com chassi, rapido durante a transferencia.

## Diversao, Fase 1 (2026-12-22)
- [ ] Chave Inglesa agachado: tambor cheio volta com o conteudo; maquina solta itens e modulos no chao; camara com corpo recusa.
- [ ] Cirurgia Avancada: primeiro clique avisa, segundo confirma; a barra com a contagem aparece no topo e some ao guardar o corpo.
- [ ] Segurar G abre a roda de 9 acoes; soltar sobre uma executa; soltar no meio nao faz nada. Conferir em tela pequena (escala de GUI alta).
- [ ] T, L e P voltam a fazer so o que fazem no jogo base (num options.txt antigo, usar "Redefinir teclas").

## Qualidade, Fase 1 (consertos em internet, IA, chips, corpos e transferência)
- [ ] Vista uma armadura, transfira a mente e volte: a sua armadura volta igual.
- [ ] No corpo robótico os 4 espaços de armadura ficam vazios, e mesmo assim você voa, usa as armas e gasta metal líquido. Dá para vestir uma armadura comum por cima. Morra: você renasce com os poderes.
- [ ] Cutscenes: transferir pela mesa, entrar no corpo da cabine, guardar o corpo na câmara, voltar pela mesa, voltar pela câmara e instalar um implante. Cada uma tem o seu filme; Espaço pula.
- [ ] Robô por baixo da skin (cabine de skin, aba Robô): os olhos certos já vêm marcados? Clique no rosto para mudar. Teste os 4 níveis, a cor da luz e "Ver com dano".
- [ ] No jogo, com skin: perca vida (a pele rasga), conserte (fecha), voe (costas e pés abrem), gaste metal (fios prateados nos braços), deixe a bateria acabar (olhos falham e saem faíscas).
- [ ] Pular a cutscene no meio não cancela a cirurgia. Para desligar todas: `cenasDeCirurgia = false` na configuração do cliente.
- [ ] Gaste metal voando e clique na Estação de Cirurgia Avançada com lingote de ferro: o metal sobe 10%.
- [ ] Volte ao corpo humano no ar: o voo acaba junto.
- [ ] No PC: `definir senha 1234`. Com outro jogador, `desliga tudo`, os botões do Terminal, chip e Drive são recusados; `senha 1234` libera.
- [ ] `desliga tudo` pede "sim"; `não desliga tudo` e `mostra a energia de todas as usinas para mim` não desligam nada.
- [ ] Dois sites com o mesmo endereço: o segundo vira `nome-2.tek`.
- [ ] Mate um androide com itens na mochila: caem a mochila, o Drive com a IA e o chip encaixado.
- [ ] Recolha um androide com pouca bateria e solte de novo: a bateria continua baixa.
- [ ] Saia do servidor com o prazo do corpo correndo e volte: a contagem continua de onde parou.

## Sala do corpo (2026-12-26)
- [ ] Mesa de cirurgia e câmara criogênica ocupam 2 blocos; quebrar um lado tira tudo e devolve 1 item. As antigas crescem sozinhas se houver espaço ao lado.
- [ ] Estação de Skin 3x3x3: clicar chama o corpo para o meio e abre a tela; Shift + clique solta. Cabos aparecem até a mesa e a câmara (7 blocos).
- [ ] Baixe uma skin PNG de um site, solte em cima da tela, aplique: o corpo muda. Entre nele: a skin e o braço em primeira pessoa são os da imagem.
- [ ] Depois da transferência o corpo humano cai no chão; Shift + clique direito pega; clique na câmara guarda.
- [ ] Em servidor, outro jogador vê a mesma skin.

## Cabos entre blocos e reparo com metal (2026-12-26)
- [ ] Ponha o monitor e depois o teclado na frente: dois fios crescem e encaixam no pé da tela. Teste de lado, atrás e com o gabinete ao lado ou no chão.
- [ ] Racks, resfriador, nobreak, Terminal e roteador encostados ganham cabos; com algo em cima, o cabo passa por trás. Cubo de energia, tanques químicos e a doca do drone com baú também.
- [ ] Para desligar os cabos: `cabosEntreBlocos = false` na configuração do cliente.
- [ ] Barra de metal: gaste e reponha. O nível anda suave, o gasto deixa rastro, e os 4 traços mostram o estado das peças.
- [ ] Estação de Skin, com a armadura do Soberano e também no corpo robótico: aba Reparo, arraste o lingote até o funil (clique = 1, Shift + clique = pilha), Reparar. Corre o filme e tudo volta a 100%.
- [ ] Metal errado, tanque vazio e cabine ocupada dão aviso. Quebrar a cabine devolve o metal em lingotes.

## Módulos do corpo robótico (2026-12-26)
- [ ] Estação de Skin, aba Módulos: monte um núcleo e um módulo. Os braços soldam, corre o filme e a peça aparece no corpo, com e sem skin.
- [ ] Mk2 pede mais 1 módulo igual, Mk3 pede 2 e Mk4 pede 4. O "-" devolve tudo. Sem processamento sobrando, o "+" explica por quê.
- [ ] Escudo: a barra acima dos corações cai antes da vida, quebra, espera e volta gastando FE.
- [ ] Sensor: radar no canto (vermelho = monstro). Asas Solares: a carga sobe no sol. Servo-pernas Mk2: sobe bloco andando.
- [ ] Saia do corpo e entre de novo: núcleo, módulos e carga continuam nele. Mate o corpo: as peças caem.
- [ ] Para desligar o visor: `visorDoCorpo = false` na configuração do cliente.

### Fase 2: 15 módulos novos (2026-12-26)
- [ ] Tecla R: toque usa o módulo escolhido (o ícone acima do radar); segurar abre a roda.
- [ ] Visão: noturna, térmica (monstros atrás da parede) e raio-X de minérios. Mira: painel de vida, zoom e aviso "Pelas costas".
- [ ] Broca de mão vazia: normal, 3x3, veio. Agachado quebra só um bloco.
- [ ] Plasma, garra (monstro, item e bloco) e soldador (robô, peça na máquina, item na outra mão).
- [ ] Super corrida embala em 3 segundos. Aderência: água no Mk1, parede no Mk2, lava no Mk3.
- [ ] Voo com Turbo. Salto Quântico. Retorno à Base: agachado marca, em pé volta; Mk3 volta de outra dimensão.
- [ ] Autodestruição: 2 toques, fica com 1 coração, não quebra blocos. Blindagem Mk4: cair no vazio devolve ao último chão.
- [ ] Ímã (agachar para) e carregador dos itens da mochila.

### Fase 3: IA no corpo (2026-12-26)
- [ ] Tecla N abre o painel: abas Piloto, Copiloto, Base, Formas, Metas e Mochila. J aceita a ideia da IA.
- [ ] Piloto: "Ir para casa" de longe, com morro e casa no caminho. Shift devolve o controle.
- [ ] Piloto: construir uma cabana em terreno de verdade (inclinado, com árvore). Se não couber, ela avisa antes.
- [ ] Reflexos: cair na lava (v1), esqueleto atirando (v2), zumbi batendo (v3), golpe fatal (v4).
- [ ] Copiloto: os avisos ajudam ou enchem o saco? Dá para desligar no painel.
- [ ] Base: publicar a rede no Terminal, usar Roteador ou Antena, pedir um item e ver o drone chegar.

### Fase 4: duas camadas, formas, enxame e corpo reserva (2026-12-26)
- [ ] Apanhe, use poderes e armas: o metal desce e a skin vai rasgando até sobrar o robô. Reponha na Estação de Skin e ela fecha.
- [ ] Painel N, aba Formas: recolher a skin é de graça, formar de novo gasta metal.
- [ ] Forma Mecha (tecla U ou "modo mecha"): 60 s, golpe em área, queda que abala o chão, espera de 5 min. Em lugar baixo ela avisa que não cabe.
- [ ] Forma Singularidade: v4, Núcleo de Antimatéria, 300 M FE e 90% de metal. Não fere você nem seus corpos; no fim fica sem carga e sem metal.
- [ ] Enxame com 3 corpos: seguem voando e a pé, atacam o seu alvo, voltam a ficar de guarda ao dispensar.
- [ ] Corpo reserva longe, com o pedaço do mundo descarregado, e em outra dimensão: morrer passa o filme e acorda lá.

### IA: metas, previsão, memória, versões e inglês (2026-12-26)
- [ ] Com a v4: "quero 10 mil FE/t" mostra o plano; ela avisa a cada etapa e no fim. "como tá minha meta?" e "cancela a meta".
- [ ] Deixe um tanque de ácido baixar: ela avisa quando faltar menos de 10 minutos. "quanto tempo o ácido dura?"
- [ ] "o que você lembra?" conta o que foi construído, os acidentes e o seu jeito.
- [ ] v1 não lembra a conversa, v2 lembra, v3 acha a causa, v4 planeja e prevê.
- [ ] Mude o jogo para inglês: Terminal, PC, androide e corpo falam inglês.

### "A IA quer um corpo": tudo ligado (2026-12-26)
- [ ] Diário: uma história só, 4 capítulos. Da IA em diante é ela que fala. Mundo antigo continua de onde estava.
- [ ] Suporte do Protótipo: braço, tronco, cabeça (conversa de mão vazia) e pernas. No fim ele desce andando.
- [ ] Corpo perto da rede: o visor mostra "base +X". Desligue os servidores: módulos dormem e a IA avisa; ligue e eles acordam.
- [ ] Treine a IA no Terminal com o corpo já feito: a versão nova chega ao corpo.
- [ ] No corpo, Shift + clique de mão vazia numa máquina e numa usina ligada. Rende mais, carrega o corpo e marca após 1 minuto.
- [ ] As 5 marcas: faixas no ombro e quadradinhos no painel N. Singularidade só com a marca do Acelerador.
- [ ] Luz (ponte sobre um vão, escada, plataforma, domo), Onda (num minério e no ar) e Eco (bata e repita).
