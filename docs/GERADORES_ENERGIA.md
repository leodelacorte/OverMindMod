# Geradores de energia (FE) — especificação

> Fonte: spec do usuário (2026-12-12). **Só guardado — nada disto foi implementado ainda.**
> Regra do mod: toda energia é elétrica (FE, Forge Energy). Não existe RPM/energia cinética.
> Até os geradores existirem, as máquinas são testadas com a **Fonte Criativa** (bloco de teste).

Filosofia: mesmo os primeiros geradores da Era 1 têm condições rígidas desde o dia 1 — não funcionam se o jogador
só largar o bloco num canto da base.

---

## Geradores iniciais (Era 1)

### 1. Célula Termoelétrica (Peltier) — gradiente térmico ativo
Resumo: fonte quente encostada na entrada térmica + fonte fria ativa no radiador ao mesmo tempo. Só lava com o
outro lado no ar entra em equilíbrio térmico em segundos (0 FE/t). Sem placas: ~37 FE/t no início, ~130 FE/t com lava
+ gelo azul, teto de 220 FE/t com cogeração da Era 2. Detalhes completos em **"Célula Peltier — mecânica completa"** no fim deste arquivo.

**Design: bloco 1x1 (decisão do usuário, 2026-12-12)** — `tools/peltier/gerar_peltier.py`, bloco
`modtek:peltier_generator`, referência `referencias/celula_peltier_1x1_ref.jpeg`. Mecânica implementada (sem placas).

### 2. Turbina Eólica Vertical (Darrieus) — altitude + espaço aberto
Resumo: só gira com céu aberto e raio livre; potência sobe com a altitude e com chuva/tempestade. Saída de 18 FE/t
(Y=64, Tier 1) até ~430 FE/t (Y=220+, tempestade, Tier 3). Detalhes em **"Turbina Eólica — mecânica completa"** no
fim deste arquivo.

**Formato: multibloco vertical 1x3 (1 de largura, 3 de altura)** — correção do usuário (2026-12-12); o texto original
dizia 1x2. Design: `tools/turbina/gerar_turbina.py`, bloco `modtek:wind_turbine`, referência `referencias/turbina_eolica_ref.jpeg`.

### 3. Motor de Combustível Atomizado — pré-processamento + exaustão livre
- Recusa carvão, madeira ou lava bruta (equivalente ao Bio-Generator do Mekanism).
- Combustível precisa ser processado: carvão/biomassa no **Triturador de Mandíbula Vibratória** e depois no
  **Separador Centrífugo**, virando **Bio-Óleo Limpo** ou **Pó Combustível Atomizado**.
- Escapamento físico na traseira: precisa dar para o ar livre ou para um duto de exaustão. Traseira tampada = câmara
  entope de fumaça, o motor engasga e desliga.
- **Saída:** 140 a 280 FE/t, conforme a pureza do combustível.

---

## Sistemas complexos (multiblocos, cadeias químicas e ignição)
Se faltar um estágio, o sistema para ou entra em falha crítica.

### 4. Usina de Vapor em Ciclo Fechado (transição Era 1 → Era 2)
- **Arquitetura:** Purificador de Água → Caldeira Pressurizada → Turbina Axial (multibloco 3x3x4) → Condensador.
- **Zero água bruta:** água direto do rio cria incrustação mineral e derruba a eficiência até travar a caldeira;
  tem que passar pelo Purificador.
- **Alívio de saída:** a turbina só gera enquanto o vapor exaurido volta a ser água no Condensador (que exige
  refrigeração). Condensador cheio ou quente → contrapressão trava as pás → pressão da caldeira dispara até abrir a
  válvula de emergência (desperdiça água e para a usina).
- **Saída:** 1.000 a 4.000 FE/t.

### 5. Turbina de Gás Sintético & Oxigênio (Era 2 — cadeia estilo Ethylene/PRC)
- **Arquitetura:** Câmara de Eletrólise + Gaseificador + Separador Centrífugo → Turbina a Gás multibloco.
- Combustível não existe pronto: eletrólise separa água destilada em Hidrogênio + Oxigênio; o Gaseificador
  transforma carvão/biomassa em Gás Bruto; o Separador Centrífugo limpa; o combustível final é comprimido.
- Dois dutos independentes sincronizados: Gás Combustível e Oxigênio Pressurizado. Sem oxigênio, a combustão fica
  rica/suja, a geração cai 70% e os injetores entopem (exige manutenção).
- **Saída:** 4.500 a 12.000 FE/t. O calor do escapamento pode alimentar a Caldeira do sistema 4 (ciclo combinado).

### 6. Reator de Fissão Controlada (Era 2 avançada — risco real + IA)
- **Arquitetura:** multibloco selado (3x4x3 até 7x7x7) com Hastes de Combustível, Hastes de Controle, Trocador de
  Calor e Silo Blindado de Resíduos.
- **Enriquecimento:** cadeia completa Triturador → Separador Centrífugo → Forno de Indução.
- **Refrigeração ininterrupta:** circuito bombeado com Blocos de Refrigeração Líquida & Radiadores (ou água pesada)
  rodando 100% do tempo.
- **Resíduo:** gera Escória Radioativa sem parar; se o tanque de saída encher e não escoar para o Silo Blindado
  (onde decai com o tempo), o núcleo superaquece.
- **Punição:** passou do limite térmico sem refrigeração = derretimento do núcleo (danifica o multibloco e libera
  zona tóxica temporária).
- **Diferencial:** conectado ao Terminal da IA, o Data-Center monitora a temperatura em tempo real e aciona SCRAM
  automático (abaixa as hastes antes do derretimento), desde que não esteja sem CPU ou superaquecido.
- **Saída:** 15.000 a 60.000 FE/t (via vapor superaquecido na turbina).

### 7. Reator de Confinamento de Ondas (Era 3 — ignição por pulso estilo Fusion Reactor)
- **Arquitetura:** anel toroidal/octogonal (5x5x5) em Preto Carbono e Platina Pura, cercado por Coletores
  Prismáticos e Torres de Ressonância Cimática.
- **Ignição (sem botão de ligar):** carregar um banco de capacitores até um pulso massivo (ex.: 50.000.000 FE),
  inserir um Núcleo Catalisador carregado e disparar um feixe sincronizado dos Coletores Prismáticos na porta de
  ignição.
- **Para manter aceso:** injeção contínua de combustível de alta frequência, pelo menos 4 Torres de Ressonância
  Cimática calibradas segurando a contenção por onda acústica, e CPU + RAM dedicadas do Data-Center corrigindo a
  fase em tempo real.
- Falta de combustível, Data-Center caído ou torre fora de sintonia → o campo colapsa e o reator apaga na hora;
  é preciso recarregar o pulso de ignição inteiro.
- **Saída:** 120.000 a 500.000+ FE/t (sustenta Racks em Overclock, Câmara Cirúrgica Tier III e projetos gigantes de
  Luz Sólida).

---

## Mapa de condições e falhas
| Sistema | Era | Condição obrigatória | Se fizer errado | Saída |
|---|---|---|---|---|
| Célula Peltier | 1 | Quente + frio ativo em faces opostas | Equilíbrio térmico → 0 FE/t; o frio evapora | 20 – 80 FE/t |
| Turbina Eólica Vertical | 1 | Céu aberto + raio livre + altitude (Y) | Bloqueada / caverna → 0 FE/t | 15 – 220 FE/t |
| Motor Atomizado | 1 | Combustível refinado + escapamento livre | Recusa carvão bruto; engasga tampado | 140 – 280 FE/t |
| Usina de Vapor Fechada | 1→2 | Água destilada + condensador resfriado | Incrustação; contrapressão trava a turbina | 1.000 – 4.000 FE/t |
| Turbina Gás + Oxigênio | 2 | Eletrólise + Centrífuga + 2 dutos (Gás/O₂) | Sem O₂ → −70% e entope | 4.500 – 12.000 FE/t |
| Reator de Fissão + IA | 2 | Combustível enriquecido + radiador + silo | Superaquece e derrete (ou a IA faz SCRAM) | 15.000 – 60.000 FE/t |
| Reator de Ondas (Fusão) | 3 | Pulso de ignição + Cimática + CPU/RAM | Campo colapsa e apaga (refaz a ignição) | 120k – 500k+ FE/t |

---

## Célula Peltier — mecânica completa (spec do usuário, 2026-12-12; IMPLEMENTADA em 2026-12-12)

**Redesenho do usuário (2026-12-12): SEM PLACAS.** A conversão termoelétrica já faz parte do bloco; nada de slot,
upgrade interno, Auto-Trip ou dano. Encostou quente na frente e frio atrás, gera FE/t na hora proporcional ao ΔT. A
progressão vem só do ambiente (fontes melhores). Se o frio secar ou esquentar, o ΔT empata e ela só para.

**Como ficou no código:** núcleo com condutância G = 25, capacidade térmica do lado frio C = 80 (ar satura em
~12 s), K = 0,21 FE/t por °C, teto de 220 FE/t, buffer fixo de 32.000 FE. Calor que entra = G × (T_quente − T_fria);
calor que sai = D × (T_fria − T_base). D por fonte: ar 0, água parada 10, água corrente 17, neve 12, gelo 14, gelo
compactado 25, gelo azul 40. Ventoinha traseira (Off/On, 10 FE/t): D × 1,35 e tolerância das fontes frias × 2,25.
Fontes que se gastam aguentam um fluxo de calor máximo (D × (T_fria − T_base)): água parada 4.000 (ferve em 8 s),
neve 3.000 (6 s), gelo 3.500 (vira água em 10 s), gelo compactado 11.000 (vira gelo em 60 s). Água corrente e gelo
azul nunca acabam. A tela não tem slots nem inventário.
**Ainda não feito:** Paquímetro de Calibração (mini-HUD), radiador/fluido da Era 2.

> A spec original foi escrita para o modelo 1x2. O bloco agora é **1x1**; o mapeamento de faces abaixo já está
> convertido. A questão dos bancos/chaves faca acabou: sem placas não há bancos.

### Faces do bloco 1x1 (frente = face para o jogador ao colocar)
| Face | Função |
|---|---|
| Frente (boca circular de latão) | **Entrada térmica**: precisa encostar num bloco/máquina quente; sem contato = 0 FE/t |
| Trás (banco de aletas + ventoinha) | **Dissipação fria**: contato com blocos frios (água corrente, gelo) ou tubo de refrigerante |
| Topo (capacitores) | Buffer de energia (32.000 FE fixo). Ventoinha exige ar livre (na spec 1x2 era o topo; no 1x1 a ventoinha fica atrás) |
| Lateral esquerda (painel) | Relógios, seletores, barra ΔT e **soquete de saída de FE** (cabos, barramentos ou Volante Magnético a Vácuo) |
| Lateral direita | Só tubulação curta (sem função) |

### Física
**FE/t = ΔT × K** (K = 0,21, teto 220), com ΔT = T_quente − T_fria (°C).
- O núcleo transfere **calor residual** do lado quente para o frio. Se a fonte fria não absorve, T_fria sobe
  tick a tick, ΔT despenca até 0 FE/t (equilíbrio térmico).
- Fontes frias estáticas se consomem sob carga: água parada (fonte) ferve e some se a face fria passar de 100 °C;
  neve/gelo comum derretem rápido com fonte acima de 300 °C; água corrente renova sem evaporar (carga média).
- **Nada quebra:** sem choque térmico nem desgaste; o ΔT só empata em zero até você resfriar de novo.

### Controles (2 seletores do painel lateral)
- **Seletor 1 — Ventoinha traseira (Off / On):** gasta 10 FE/t da própria energia para girar a hélice traseira e
  segurar o lado frio, sem deixar a água ferver ou o gelo derreter.
- **Seletor 2 — Capacitores (Contínuo / Pico):** contínuo envia FE/t constante; pico acumula nos 2 cilindros de vidro
  do topo e libera rajadas de até 4x a taxa nominal (partida de máquinas pesadas).

### Fontes de calor (entrada térmica)
| Fonte | T_quente | Comportamento |
|---|---|---|
| Fogueira / Bloco de Magma | 450 °C | Estável 24h, ideal no início |
| Lava (fonte) | 950 °C | Padrão da Era 1; muita carga residual |
| Forno de Indução ativo (cogeração) | 1.200 °C | Aproveita o calor da fusão de ligas |
| Aquecedor Resistivo / Vapor (Era 2) | 1.350 °C | Calor constante sem lava exposta |

### Fontes de frio (radiador)
| Fonte | T_fria base | Dissipação | Sob lava (950 °C) |
|---|---|---|---|
| Ar livre | 25 °C | Muito baixa | Satura em ~12 s → 0 FE/t |
| Água parada (1 bloco) | 15 °C | Baixa | Ferve; com a ventoinha ligada aguenta |
| Água corrente | 10 °C | Média | Estável, nunca acaba |
| Gelo compactado | −15 °C | Média-alta | Estável com 3; degela devagar com 4 |
| Gelo azul | −40 °C | Alta | Estável, nunca acaba |
| Fluido refrigerante / Radiador Era 2 | −80 °C | Máxima | Leva ao teto de 220 FE/t (Era 2) |

### Progressão (100% pelo ambiente; números simulados do código)
| Montagem | Sem ventoinha | Com ventoinha (líquido) |
|---|---|---|
| Início: fogueira/magma + água corrente | ~37 FE/t | ~34 FE/t |
| Médio: lava + água corrente | ~80 FE/t | ~85 FE/t |
| Lava + água parada | ~56 FE/t (ferve) | ~59 FE/t (segura) |
| Avançado: lava + gelo azul | ~128 FE/t | ~132 FE/t |
| Forno de Indução + gelo azul | ~160 FE/t | ~168 FE/t |
| Cogeração: Forno + Radiador da Era 2 | teto 220 FE/t | — |

### HUD no mundo e GUI
- **Relógio esquerdo:** T_quente (0 a 1.400 °C). **Relógio direito:** T_fria (−100 a +200 °C, faixa vermelha acima de
  100 °C).
- **Barra âmbar (8 segmentos):** eficiência do ΔT; pisca rápido em alerta térmico.
- **Capacitores:** brilho do filamento sobe com o buffer.
- O **Paquímetro de Calibração** (ainda não feito) mostra mini-HUD com ΔT,
  FE/t, Carga Térmica % e status da fonte fria.
- **GUI (3 zonas):** esquerda = T_quente (termômetro + fonte detectada, ex. "Lava — 950 °C") e seta de fluxo de calor;
  centro = núcleo termoelétrico (pastilhas que acendem com a geração), ΔT grande, barra de equilíbrio e os 2 seletores;
  direita = T_fria + status ("Água Corrente — Estável" / "Fervendo em 8 s"), tanque de fluido
  1.000 mB opcional, indicador de saída (cabo e FE/t drenados) e coluna de buffer (0 / 32.000 FE). Sem slots nem inventário.

---

## Turbina Eólica — mecânica completa (spec do usuário, 2026-12-12; IMPLEMENTADA em 2026-12-12)

### Visual e separação 3D (1x3 vertical, escala do Forno de Indução)
- **Base (bloco de baixo):** trapezoidal chanfrada em grafite sobre 4 pés, cantoneiras de latão.
  - Painel frontal rebaixado: 2 relógios (velocidade do vento e carga do estator), 2 seletores de latão, alavanca de
    freio eletromagnético no centro, barra âmbar segmentada à direita.
  - Laterais: bobinas horizontais de cobre atrás de barras de aço; lateral direita com capacitor externo de vidro e
    latão com filamento âmbar (estabilizador de rajada).
  - Traseira: aletas de dissipação do freio + soquete de latão de saída de FE.
- **Gaiola e rotor:** 4 colunas finas de grafite com junções de latão formam uma gaiola vazada em volta do mancal
  octogonal escalonado; acima, eixo de aço com 3 pás verticais helicoidais (nervuras de grafite, braços de latão).
- **Topo:** coroa octogonal de latão com farol de balizamento âmbar e anemômetro de 3 pás.
- **Animado (BER):** rotor (eixo + pás, gira em Y), anemômetro (gira mesmo com o rotor freado), 2 ponteiros e a
  alavanca de freio. **Emissivo:** barra de saída, filamento do capacitor e farol (pisca devagar à noite ou em sobregiro).

### Condições (checadas a cada 2 s)
- **Céu 100% aberto** acima do bloco do topo (vidro também bloqueia). Teto = 0 FE/t.
- **Raio livre de 3 blocos** na altura do rotor; blocos sólidos ao redor fazem sombra de vento (até −80%).
- **Turbulência:** outra turbina a menos de 5 blocos (entre centros) = −35% por vizinha próxima, para as duas.
- **Sobregiro:** em trovoada ou Y > 180 as rajadas podem passar do limite do rolamento. Sem proteção o rotor vibra
  (som metálico agudo + barra piscando), gasta o rolamento e, a 0% de integridade, trava até trocar o rolamento.
  Contramedida: alavanca de freio (manual ou Auto-Freio pelo seletor) dissipa o excesso pelas aletas traseiras e
  limita a geração ao teto seguro.

### Rolamento Axial (obrigatório, usinado no Torno CNC; sem ele = 0 FE/t)
| Tier | Origem | Limite seguro | Eficiência |
|---|---|---|---|
| 1 — Rolamento de Ferro | Lingote de Ferro | Até Y=120, clima limpo | 1,0x |
| 2 — Rolamento de Aço Blindado | Lingote de Aço | Até Y=190 + chuva | 1,35x |
| 3 — Mancal Magnético (Era 1.5/2) | Aço + Latão + Bobinas | Ilimitado (tempestade no topo do mundo) | 1,75x, desgaste quase zero |

### Geração por altitude e clima (100% desobstruída, Tier 1 → Tier 3)
| Altitude | Limpo | Chuva (+35%) | Tempestade (+70%, risco de sobregiro) |
|---|---|---|---|
| Y = 64 | 18 – 32 FE/t | 24 – 43 FE/t | 30 – 54 FE/t |
| Y = 110 | 55 – 96 FE/t | 74 – 130 FE/t | 93 – 163 FE/t (freio no Tier 1) |
| Y = 160 | 105 – 184 FE/t | 142 – 248 FE/t | 178 – 312 FE/t (Tier 2+) |
| Y = 220+ | 145 – 255 FE/t | 195 – 345 FE/t | 245 – 430 FE/t (só Tier 3) |

Capacitor lateral: 16.000 FE para suavizar as rajadas e entregar corrente estável na traseira.

### HUD no mundo e GUI (implementado: `WindTurbineScreen`, 212x200)
- Relógio esquerdo: vento. Relógio direito: carga no mancal (acima de 85% = sobregiro, ponteiro treme).
- Alavanca: clique direito na caixa da alavanca (frente da base) trava/solta o freio sem abrir a tela; clique em
  qualquer outro ponto (inclusive gaiola e topo) abre a tela. Tela e alavanca ficam sincronizadas.
- Anemômetro gira mesmo freado. Barra âmbar acesa gerando; pisca em sobregiro. Rotor treme sem Auto-Freio.
- **Tela:** LED de status (âmbar fixo / âmbar piscando / cinza) + "Y=… • fator" no cabeçalho.
  - Esquerda: radar 5x5 (norte em cima; anel de fora junta as distâncias 2 e 3; célula de dentro bloqueada = -10%,
    de fora = -5%, total até -80%; espiral = turbina vizinha), ícones céu/chuva/tempestade/turbulência, vento em m/s,
    obstrução %, clima e nº de vizinhas. Céu tampado escurece o radar com "CÉU OBSTRUÍDO — 0 FE/t".
  - Centro: relógio de carga (aço / âmbar / vermelho), slot do Rolamento com borda de latão e barra de integridade
    (não sai com o rotor girando: "Acione o freio antes de remover o rolamento"), slot de Graxa com micro-tanque
    0–1.000 mB, avisos (EIXO TRAVADO, SOBREGIRO!, Auto-Freio segurando, Freio acionado, Travada por redstone).
  - Direita: capacitor de 12 segmentos (0 / 16.000 FE; tooltip com bruta x entregue e saída traseira), geração,
    teto do rolamento, saída do soquete, e os botões Freio (SOLTO/TRAVADO), Auto-Freio (OFF/SEGURO) e Redstone
    (Ignorar / Trava c/ sinal / Libera c/ sinal).
- Shift-clique manda rolamento e graxa direto para o slot certo.

### Números da implementação
- Índice de vento = base(Y) x clima x rajada. base(Y) interpola (0,0) (64,18) (110,55) (160,105) (220,145) e fica
  em 145 acima de Y=220. Clima: chuva 1,35x, tempestade 1,70x (só onde o bioma tem precipitação). Rajada: ±8% limpo,
  ±15% chuva, ±30% tempestade. Vento em m/s = 2,2 x raiz cúbica do índice.
- Vento no rotor = índice x (1 - sombra) x 0,65^vizinhas. FE/t = vento no rotor x eficiência do rolamento.
- Céu: heightmap MOTION_BLOCKING acima do topo (vidro e folhas bloqueiam). Varredura a cada 40 ticks.
- Rolamentos (`AxialBearingItem`): limite seguro T1 = 75, T2 = 180, T3 ilimitado (escala do índice); eficiência
  1,00 / 1,35 / 1,75; integridade 7.200 / 14.400 / 144.000 (1 por segundo girando). Sobregiro sem freio: +20 por
  segundo. Graxa: metade do desgaste e limite +10%; cada Graxa Industrial = 250 mB, gasta 1 mB a cada 10 s girando.
  Integridade 0% = eixo travado até trocar.
- Auto-Freio no sobregiro: geração presa em limite x eficiência, sem desgaste extra, fumaça nas aletas traseiras.
- Saída de FE só pela traseira (lado oposto à frente), até 1.024 FE/t.
- **Giro das pás (só visual, não é mecânica):** a hélice só gira quando está gerando de verdade (rolamento, sem
  freio, céu aberto). Quanto mais vento chega no rotor, mais rápido ela gira: 6 + 0,09 x índice de vento (graus por
  tick, teto 24). Fica ~8 em Y=64, ~11 em Y=110, ~15 em Y=160, ~19 em Y=220 e mais ainda com chuva/tempestade.
  Inércia: acelera em ~3 s, sem vento desacelera devagar, o freio para em ~1 s. No Auto-Freio gira na velocidade do
  teto seguro. Sem rolamento ou com o eixo travado fica parada.
- Receitas provisórias na bancada (o Torno CNC ainda não processa receitas): T1 = ferro + pepitas; T2 = aço +
  pepitas; T3 = latão + cobre + redstone + T2; Graxa = frasco + slime + carvão (2 unidades).

---

## Câmara de Gás Supercrítico (Era 2): IMPLEMENTADA

Multibloco 3x5x3 (largura x altura x profundidade). Código em `machines/supercritical/`; texturas, modelos, blockstates, loot e receitas gerados por `tools/supercritico/gerar_supercritico.py` (prévia em `tools/supercritico/previa_supercritico.png`).

### Estrutura (gira com o FACING do terminal)
- **Camada 1 (base 3x3):** Terminal no centro da frente; os outros 8 são Base Compressora, podendo trocar até 1 por Válvula de Fluido e até 1 por Tomada FE.
- **Camadas 2-4:** as 8 bordas são Vidro de Quartzo Reforçado; centro = ar / Núcleo do Rotor / ar.
- **Camada 5 (teto 3x3):** 9 Radiadores.
- Clique direito no terminal desmontado: forma, ou diz no actionbar qual bloco falta e onde. Ele confere a estrutura sozinho a cada segundo: fechou, forma (mensagem + som); quebrou qualquer bloco, desmonta.

### Ciclo (só FE)
- Gás de trabalho por cápsula (1000 mB cada, tanque de 8000 mB, sem misturar): **CO₂** (Pc 7,38 MPa / Tc 31,1 °C, base 1200 FE/t, limite seguro 20 MPa) ou **Gás Nobre/xenônio** (Pc 5,84 / Tc 16,6, base 2800 FE/t, limite 16 MPa).
- Resfriamento pela Válvula de Fluido (cano ou balde), tanque de 16000 mB: água ou qualquer fluido com temperatura < 250 K (refrigerante: rende 2,5x).
- Com a Partida ligada, o compressor aquece +0,35 °C/tick; o resfriamento tira 0,008 x (T − 10). Equilíbrio com água ≈ 50 °C, gastando ≈ 12 mB/s.
- Pressão = gás/8000 x 13 MPa x (T+273)/333 (parada: x0,45). O CO₂ precisa de ~60% de gás para passar do ponto crítico.
- **Zona supercrítica** (P ≥ Pc e T ≥ Tc): geração = base x giro do rotor x estabilidade x catalisador. Fora dela, x0,06.
- Pressão no limite seguro abre a válvula do teto (vapor, perde 6 mB de gás/tick). Sem resfriamento, a temperatura dispara e o gás vai sendo perdido.
- Estabilidade: 85 base; +10 quartzo / +15 ametista; cai acima de 80% do limite de pressão, acima de 150 °C e quando o gás está colado no ponto crítico.
- Catalisador: quartzo (gema ou `forge:dusts/quartz`) +10% FE, ametista +20%; uma unidade dura 2400 ticks gerando.
- Buffer de 64000 FE no terminal; sai só pela Tomada FE (até 8192 FE/t para vizinhos fora da estrutura).
- Botões: PARTIDA/PARAR, ALÍVIO (3 s de válvula) e AUTO-CICLO (dá a partida com ≥ 25% de gás e resfriamento, desliga sem resfriamento ou com a bateria cheia, alivia a 90% do limite).

### Visual
- O Núcleo do Rotor solto mostra o rotor parado; formado, o terminal desenha o mesmo modelo girando (só visual, sem RPM como mecânica).
- Supercrítico: vórtice âmbar em ampulheta (3 fitas helicoidais, brilho aditivo) na coluna de vidro, e as bobinas iluminam a câmara.
- Alívio de pressão: nuvens de vapor branco saindo dos radiadores do teto, com chiado.

---

## Usina Eletroquímica (Era 2): IMPLEMENTADA

Multibloco 5x4x3 (largura x altura x profundidade). Código em `machines/electrochem/`; texturas, modelos, blockstates, loot e receitas gerados por `tools/eletroquimica/gerar_eletroquimica.py` (prévia em `tools/eletroquimica/previa_eletroquimica.png`; reaproveita as funções de `tools/supercritico/`).

### Estrutura (gira com o FACING do terminal)
- **Camada 1 (base 5x3):** Terminal no centro da frente; os outros 14 são Base do Tanque Ácido, podendo trocar até 1 por Entrada de Ácido Limpo, 1 por Saída de Ácido Gasto e 1 por Tomada FE.
- **Camadas 2-3:** as 12 posições de parede são Vidro Resistente a Ácido; o interior 3x1 (6 blocos) fica vazio.
- **Camada 4 (teto 5x3):** os 3 do meio são Suporte de Eletrodos; os 12 da borda são Exaustores, podendo trocar até 1 por Alimentador Automático de Placas.
- Clique direito no terminal desmontado diz qual bloco falta e onde; ele confere a estrutura a cada segundo (forma com mensagem e som; desmonta se quebrar qualquer bloco).

### Placas (lingotes servem de placa; o mod ainda não tem placas próprias)
| Par (ordem tanto faz) | FE/t base | Vida de cada placa a 1x |
|---|---|---|
| Cobre + Zinco, Cobre + Ferro | 600 | 3 min |
| Ferro + Níquel, Ferro + Aço, Aço + Níquel | 1400 | 8 min |
| Titânio + Lítio, Titânio + Ouro, Ouro + Diamante | 2600 | 6 min |
- Ânodo e Cátodo ativos (1 de cada vez) + 2 slots de reserva. Placa acabou: a reserva entra sozinha (prefere o mesmo metal; senão um que feche par). O Alimentador do teto expõe os slots de reserva como ITEM_HANDLER (funil/duto).
- Níquel e lítio entram por tag `forge:ingots/nickel` / `forge:ingots/lithium` (outros mods).

### Ácido
- Entrada de Ácido Limpo (cano ou balde): fluido de outro mod com "acid" no nome, ou água para testes. Tanque de 8000 mB.
- O banho (6000 mB) enche a 50 mB/tick. Gerar satura o ácido (básico 1/14400 por tick, durável 1/12000, avançado 1/9000; x2 em Sobrecarga).
- Bomba: 3 mB/tick de ácido gasto vão para a Saída (8000 mB, cano ou balde) e entra o mesmo tanto de limpo. Saída cheia = a bomba para.
- Geração = base x pureza (1 − saturação) x submersão (banho ≥ 60% = 100%). Saturação 100% = para.
- Pureza estável simulada: básico 86% (x2: 72%), durável 83% (67%), avançado 78% (56%).

### Sobrecarga
- Botão, ou calor sob qualquer bloco da base (lava, magma, fogo, fogueira acesa): 2x FE/t, 2x desgaste das placas, 2x saturação; vapor ácido (nuvens e partículas verdes) sai pelos exaustores, com chiado.

### Energia e tela
- Buffer de 80000 FE no terminal; sai só pela Tomada FE (até 8192 FE/t para vizinhos fora da estrutura).
- Tela 248x222: Ânodo/Cátodo com barra de desgaste e cor do metal, 2 reservas, corte do tanque (nível, cor, placas encolhendo, bolhas, pureza), barras de ácido limpo, ácido gasto e energia, FE/t, botões LIGAR/DESLIGAR e SOBRECARGA.

### Visual 3D (renderizador do terminal)
- Banho com a textura de água tingida: ciano/esmeralda limpo → amarelo turvo gasto, altura pelo volume, leve ondulação.
- 6 placas alternadas (ânodo/cátodo) penduradas do suporte com garra de latão; encolhem de baixo para cima conforme gastam.
- Bolhas brilhantes subindo enquanto gera (40 em Sobrecarga, 18 normal).

---

## Reator de Arco em Gás Nobre (Era 2): IMPLEMENTADO

Multibloco 3x5x3. Código em `machines/arcreactor/`; texturas, modelos (o Eletrodo em elementos), blockstates, loot, receitas e cápsulas gerados por `tools/reator_arco/gerar_reator_arco.py` (prévia em `tools/reator_arco/previa_reator_arco.png`).

### Estrutura (gira com o FACING do terminal)
- **Base 3x3:** Terminal no centro da frente; os outros 8 são Base Dielétrica, podendo trocar até 1 por Entrada de Gás Nobre, 1 por Entrada de Refrigerante e 1 por Tomada FE.
- **Camadas 2-4:** as 8 bordas são Vidro de Contenção; centro = Eletrodo / ar / Eletrodo. Ao formar, o terminal vira as pontas uma para a outra (o arco vai de y+1,75 a y+3,25).
- **Teto 3x3:** 9 Tetos Refrigerados.

### Gás (cápsulas de 1000 mB; o xenônio é a Cápsula de Gás Nobre da Câmara Supercrítica)
| Gás | FE/t | Calor (°C/tick) | Tensão | Cor dos raios |
|---|---|---|---|---|
| Argônio | 1400 | 0,6 | 12 kV | azul-violeta |
| Neônio | 2100 | 1,0 | 18 kV | âmbar |
| Xenônio | 3400 | 1,6 | 26 kV | branco-ciano |
- Entra pelo slot, por funil na Entrada de Gás, por clique com a cápsula na porta, ou como fluido de outro mod com o nome do gás. Tanque de 8000 mB, sem misturar. Ionização: 2 mB/s (4 em Alta Tensão).

### Calor e segurança
- O vidro esquenta com o arco; resfriamento = 0,006 x (T − 25) com água (x2 com refrigerante criogênico, que também gasta 60% menos). Passivo: 0,0008 x (T − 25).
- Zona segura até 500 °C; acima disso a estabilidade cai (−1% a cada 6 °C). Em 650 °C o reator **desarma**: apaga o arco, fumaça e faíscas, aviso no actionbar; só reacende abaixo de 300 °C.
- Equilíbrio simulado: sem refrigerante qualquer gás desarma. Com água: argônio 113 °C, neônio 172, xenônio 260. Xenônio em Alta Tensão: água 496 °C (3526 FE/t), criogênico 275 °C (4284 FE/t).

### Alta Tensão
- +40% FE/t e tensão, calor x2 (logo, refrigerante x2), gás x2, −10% de estabilidade; raios mais grossos e agitados.

### Energia, tela e visual
- Buffer de 100000 FE no terminal, sai só pela Tomada FE (até 8192 FE/t).
- Tela 248x222: gás ativo (nome, lâmpada da cor, tanque, slot), visor com o arco animado, refrigerante, temperatura do vidro (zonas segura/perigo/desarme), estabilidade, energia, FE/t, kV, botões IGNIÇÃO e ALTA TENSÃO.
- 3D: 2 raios em zigue-zague (3 em Alta Tensão) redesenhados a cada 2 ticks, com halo da cor do gás, núcleo branco, ramos até o vidro (globo de plasma) e brilho suave; faíscas elétricas na câmara; os eletrodos iluminam o interior (luz 14) com o arco aceso.

---

## Torre de Cristalização Reativa (Era 2): IMPLEMENTADA

Multibloco 3x6x3. Código em `machines/crystallizer/`; texturas, modelos, blockstates, loot, receitas e o item Cristal Precipitado gerados por `tools/cristalizacao/gerar_cristalizacao.py` (prévia em `tools/cristalizacao/previa_cristalizacao.png`).

### Estrutura (gira com o FACING do terminal)
- **Base 3x3:** Terminal no centro da frente; os outros 8 são Base Coletora, podendo trocar até 1 por Entrada de Solução Química, 1 por Extrator de Cristais e 1 por Tomada FE.
- **Camadas 2-5:** as 8 bordas são Vidro de Cristalização; a coluna do meio (1x4x1) fica vazia.
- **Teto:** Núcleo Térmico Injetor no centro (bicos acendem em azul-gelo e iluminam, luz 10, enquanto gera); 8 Tetos da Torre.

### Reação
- Solução: fluido de outro mod com "solution", "brine" ou "chemical" no nome, ou água para testes. Tanque de 8000 mB; gasta 2 mB/tick (4 no pulso).
- Reagente sólido (cada unidade = 600 ticks de reação): quartzo, pó de quartzo ou sal = **1500 FE/t**; ametista ou certus = **2900 FE/t**.
- Temperatura: o Núcleo puxa a solução para 5 °C (−0,02 x (T − 5) por tick); a precipitação libera +0,05 °C/tick (x3 no pulso). Rende 0% acima de 20 °C e 100% a 10 °C ou menos (equilíbrio ≈ 7,5 °C; leva uns 4 s para começar).
- Cristais: 1 Cristal Precipitado a cada 100 ticks gerando (x3 no pulso), empilhando no fundo (slot de saída, 64 = 100%).
- **Entupimento:** acima de 75% a eficiência cai linearmente até 30%; em 100% a torre para. Drena pelo Extrator (ITEM_HANDLER, só saída: funil/tubo) ou tirando da tela. Sem drenar, entope em ≈ 5 min e 20 s (média de 1368 / 2646 FE/t até lá).
- **Pulso Térmico:** 100 ticks com 2,2x FE/t, 3x cristais, consumo em dobro; recarga de 300 ticks.
- 9 Cristais Precipitados = 1 quartzo na bancada (redissolvido).

### Energia, tela e visual
- Buffer de 90000 FE no terminal, sai só pela Tomada FE (até 8192 FE/t).
- Tela 248x222: tanque de solução, slot de reagente (com a carga), slot dos cristais, corte da torre (solução, nevasca, pilha), temperatura com a zona de precipitação, acúmulo com linha de 75% e alerta ENTUPIDO piscando, energia, FE/t, estado do pulso, botões LIGAR e PULSO TÉRMICO.
- 3D: coluna de solução perolada (água tingida) com altura pelo volume (meio tanque enche a coluna); pilha de cristais no fundo (camada + 7 pontas inclinadas) crescendo até ~1 bloco; nevasca de 40 cristais brilhantes (90 no pulso) nascendo no topo do líquido e caindo devagar, balançando; flocos de neve e brilhos (partículas) na coluna.

---

## Acelerador de Partículas em Anel (Era 3, endgame): IMPLEMENTADO

Anel oco 7x3x7. Código em `machines/accelerator/`; texturas, modelos, blockstates, loot, receitas e o item Isótopo Exótico gerados por `tools/acelerador/gerar_acelerador.py` (prévia em `tools/acelerador/previa_acelerador.png`). Paleta da Era 3: titânio grafite, cerâmica branca e LED ciano, **sem cobre nem latão**.

### Estrutura (só o perímetro 7x7; o interior 5x3x5 fica livre, não é checado)
- **Base:** 4 cantos Superímã; centro da frente o Terminal; os outros 19 Carcaça, podendo trocar até 1 por Entrada de Ignição FE, 1 por Tomada de Saída FE, 1 por Entrada Criogênica e 1 por Porta de Partículas.
- **Meio (pista do feixe):** 4 cantos Superímã; centro do fundo a Câmara de Colisão; os outros 19 Tubo de Vácuo em Vidro.
- **Teto:** 4 cantos Superímã; os outros 20 Carcaça.

### Física
- **Criogenia:** refrigerante criogênico (fluido < 150 K de outro mod) ou água (gasta 3x) puxa os superímãs para 4,2 K. Eles supercondutam abaixo de **6 K**; partindo de 300 K leva ≈ 7 s (≈ 480 mB criogênicos). Consumo em operação: 0,1 + 2v mB/tick (≈ 40 mB/s a 0,95c; 120 com água).
- **Aceleração:** v += (0,999 − v) x 0,004 por tick, custando **1500 FE/t** (da Entrada de Ignição; sem ela, da própria geração). 0 → 0,80c em ≈ 20 s (≈ 600 mil FE de ignição). Sem energia o feixe perde 0,5%/tick.
- **Quench:** sem criogenia, o feixe aquece os ímãs em 0,4v² K/tick; em **9,2 K** (crítico do NbTi; ≈ 14 ticks a 0,95c) o feixe zera, a aceleração desliga, sai vapor branco e faíscas ciano nos 4 cantos, aviso no actionbar e os ímãs vão a 40 K. Nenhum bloco é destruído; religa abaixo de 6 K.
- **Colisão** (≥ 0,80c, Colisão Contínua ligada, alvo no slot): alvo padrão (quartzo, ferro, ouro) **12000 FE/t**, ciclo de 30 s; avançado (Cristal Precipitado, diamante, ametista) **25000 FE/t**, ciclo de 20 s. A geração escala de 60% (0,80c) a 100% (0,999c). Cada ciclo gasta 1 alvo e produz 1 **Isótopo Exótico**.
- **Drenagem de Emergência:** descarga segura do feixe (−10%/tick, sem quench), para o anel.
- Buffers: ignição 100000 FE (recebe até 20000 FE/t); geração 500000 FE, sai só pela Tomada de Saída (até 30000 FE/t).
- Porta de Partículas (ITEM_HANDLER): só põe alvo e só tira isótopo.

### Tela e visual
- Console 248x222 grafite/cerâmica/ciano: mini-anel 7x7 com o pacote girando conforme v (e a câmara piscando na colisão), temperatura em K (zona supercondutora e linha de quench), criogenia, ignição, energia gerada, FE/t gerado e consumido, slots de alvo e isótopo com o progresso do ciclo, botões ACELERAR/PARAR, COLISÃO e DRENAR.
- 3D: anel contínuo ciano com núcleo branco pelo centro da camada do meio (curva dentro dos superímãs, tremor elétrico sutil), 3 pacotes brilhantes com cauda correndo na velocidade do feixe; na colisão, clarão branco-ciano pulsante com raios curtos na Câmara (o visor é translúcido) e partículas de luz e faíscas.

---

## Gerador de Vibração / Impacto (Piezoelétrico) — 3º gerador da Era 1: IMPLEMENTADO

Código em `machines/piezo/`. Modelo pelo pipeline da Era 1 (`tools/piezo/gerar_piezo.py`, referência `referencias/gerador_piezo_1x1_ref.jpeg`, prévias `tools/piezo/previa_piezo*.png`); blocos naturais, loot, worldgen e receita em `tools/piezo/gerar_casulo.py`; o item do cristal em `tools/itens/gerar_itens.py`. Manual dos Geradores: páginas 14 a 16.

### Bloco
- 1x1, FACING + `has_crystal` (modelo com o cristal âmbar na câmara e a lâmpada acesa) + `active` (luz 10 por 10 ticks depois de um pulso; com cristal parado, luz 4).
- Corpo de grafite vazado: janelas com moldura de aço, grade e vidro na frente e na direita; relógio, lâmpada e cotovelo de latão na frente; venezianas e tomada de FE atrás; tubo de latão na esquerda; 4 molas de latão e a **placa de impacto** de aço no topo (modelo parcial `plate`).
- Clique com o Cristal Piezoelétrico: encaixa. Agachado de mão vazia: retira. Senão abre a tela.

### Pulsos (o evento mais forte de cada janela vira 1 pulso; recarga de 5 ticks)
| Origem | FE por pulso |
|---|---|
| Vibrações a até 6 blocos (game events do vanilla): passos (correndo rende mais), pistões/alavancas/portas, blocos postos/quebrados, sinos, projéteis, dano | 40 a 80 (mais perto, mais) |
| Quedas de outras entidades perto | 40 a 120 |
| Pulo direto em cima (`fallOn`, 0,5 a 3 blocos), areia/cascalho caindo em cima, pistão encostado (`neighborChanged`) | 150 a 250 |
| Queda alta em cima (3 a 20 blocos), bigorna caindo em cima, explosão perto | 400 a 800 |
- Cada pulso gasta 1 de integridade do cristal (500; guardada no NBT do item, com barra de durabilidade). Em 0 o cristal racha (som, aviso) e a máquina volta a ficar vazia.
- Buffer de 16000 FE; sai pelos 4 lados e por baixo (até 2000 FE/t), nunca pelo topo.

### Tela (176x166, grafite/latão/âmbar)
- Slot do cristal em moldura de latão, barra de integridade, osciloscópio de fósforo âmbar (24 colunas = picos dos últimos 6 s), último pulso (+FE e classe), saída e buffer de FE.

### Animação (BlockEntityRenderer, evento de bloco no pulso)
- A placa afunda até 2,5 px e volta com mola amortecida (mais fundo no impacto forte); o cristal dá um flash âmbar (brilho aditivo); faíscas elétricas e pó âmbar; som grave de bigorna + ressonância de ametista.

### Cristal e Casulo Subterrâneo
- `piezo_casing_stone` (rocha estriada com veios âmbar), `budding_piezo_block` (matriz, como a ametista brotante: 1 chance em 5 por tick aleatório de crescer um estágio), `small/medium/large_piezo_bud` e `piezo_cluster` (luz 1/2/4/5).
- Aglomerado: com picareta dá **2 cristais** (+ Fortuna, fórmula de minério); sem picareta 1; toque suave pega o bloco. Brotos só com toque suave. A matriz não dropa (como a ametista).
- **Casulo** = feature `minecraft:geode` com os nossos blocos (casca e parede interna de rocha piezoelétrica, camada do meio de tufo, matriz como camada alternada, brotos e aglomerados dentro). `rarity_filter` 1 em 24 (igual ao geodo de ametista), Y −40 a 30, todo bioma do Overworld (biome modifier do Forge, passo `local_modifications`).
- Receita do gerador: 2 latão + placa de pressão pesada + 2 barras de ferro + redstone + 3 ferro.
