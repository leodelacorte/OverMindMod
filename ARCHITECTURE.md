# Arquitetura do ModTek (Forge 1.20.1 / Java 17)

Escopo completo: `docs/DOCUMENTO_MESTRE.md`. Estilo visual: `docs/ESTILO_VISUAL.md`.
Projeto anterior (descartado, so para consulta): `_arquivo_projeto_antigo/`.

## Pacotes (`com.modtek`)
| Pacote | Responsabilidade | Fase |
|---|---|---|
| `core/` | registros (blocos, itens, entidades de bloco, menus, sons), energia/ondas, rede, utilidades compartilhadas | 0+ |
| `machines/` | fonte de energia/movimento, maquinas animadas, braco mecanico, gravacao de demonstracao | 2 |
| `datacenter/` | rack de servidor, pecas de PC tipadas, calculo de status da rede (CPU/RAM/GPU/calor/energia) | 3 |
| `ai/` | terminal, parser de intencao JSON com tolerancia a erros, arvore de pastas | 1, 3 |
| `simulation/` | leitor `.nbt`+`.json`, janela 3D estilo Ponder, holograma no mundo | 1 |
| `surgery/` | camara cirurgica multibloco, chips no jogador (capabilities), animacao | 4 |
| `powers/` | Fotonica, Acustica/Cimatica, Bobinas de Eco | 5 |

## Regras de codigo
- Uma fase por vez; cada fase termina compilando (`./gradlew compileJava --offline`) e testavel.
- Logica no servidor; renderizacao so no cliente (`@OnlyIn(Dist.CLIENT)`, renderers separados do bloco).
- Nada de API paga, busca na web ou servico externo (custo zero).
- Estado do jogo que a IA/maquinas leem vem de blocos reais (nunca de valores fixos no texto).

## Status
- Fase 0: estrutura criada. Falta apenas confirmar `runClient` quando o usuario mandar abrir o jogo.
- Visual da Era 1: modulo comum `tools/era1/era1.py`; cada bloco tem `tools/<bloco>/gerar_<bloco>.py` que gera textura, modelos, blockstate e previa (nao editar os JSON na mao; mudar o script e rodar de novo).
- Bancada de Engenharia 1x2 (`machines/workbench/`, `tools/bancada/`): bloco de referencia da estetica da Era 1.
- Torno CNC de Precisao 1x1 (`machines/lathe/`, `tools/fabrica/lote3_tek.py`): modelo fixo + parciais animados (fuso, carro, ponta) desenhados por `CncLatheRenderer`; clique direito liga/desliga (provisorio ate a Fase 2).
- Camara de Corte a Arco 1x1 (`machines/arc/`, `tools/fabrica/lote3_tek.py`): portico sobre mesa grelhada; cabeca de corte e eletrodo parciais (X e Z) desenhados por `ArcCutterRenderer`.
- Forno de Inducao Eletromagnetica 1x2 (`machines/furnace/`, `tools/fabrica/lote3_tek.py`): FUNCIONAL. LEFT = cadinho (block entity mestre: inventario, FE, temperatura, receitas); RIGHT = gabinete com termometro (ponteiro parcial girado pelo `InductionFurnaceRenderer`), molde e canaleta. O renderizador acende o metal (laranja) conforme a temperatura; `heat` 0..3 muda a luz do bloco e as faiscas. Receitas data-driven `modtek:induction_melting` em `data/modtek/recipes/induction/`. GUI desenhada em codigo (`InductionFurnaceScreen`). Spec: `docs/MAQUINAS_ERA1.md`.
- Celula Termoeletrica Peltier 1x1 (`machines/peltier/`, `tools/fabrica/lote3_tek.py`): FUNCIONAL. Frente = entrada quente, tras = radiador, lateral esquerda = saida FE (`facing.getClockWise()`). Fisica em `PeltierGeneratorBlockEntity` (deltaT x soma K, equilibrio termico, consumo de agua/gelo, choque termico, Auto-Trip, ventoinhas, capacitores); fontes em `PeltierSources`; tela `PeltierGeneratorScreen` (botoes via `clickMenuButton`, sem pacote proprio); placas `PeltierPlateItem` T1..T3.
- Turbina Eolica Vertical (Darrieus) 1x3 vertical (`machines/wind/`, `tools/fabrica/lote3_tek.py`): SO O DESIGN. BOTTOM = base/painel (mestre), MIDDLE = gaiola + rotor, TOP = coroa/anemometro/farol (`machines/TallPart`). Parciais: rotor, anemometro, 2 ponteiros e alavanca de freio (`WindTurbineRenderer`).
- Fonte Criativa (`machines/source/`, `tools/fonte/`): TESTE, FE infinito para os 6 lados ate existirem as fontes de verdade.
- Itens simples (lingotes, silicio, po de vidro, molde, vidro de borossilicato): `tools/itens/gerar_itens.py`.
- Energia: Forge Energy (FE); bateria interna das maquinas em `core/energy/MachineEnergyStorage`. Maquinas 1x2 usam `machines/PairPart`.
- Base das maquinas 1x1: `machines/MachineBlock` (facing, RUNNING, forma girada, ticker) e `machines/MachineBlockEntity` (velocidade da animacao com aceleracao suave).
- `core/client/ModClientEvents`: registra renderizadores e modelos parciais (so cliente); `core/client/PartialModels` desenha parciais.
- **Fase 1 — Simulação 3D: FEITA (2026-12-19).** `simulation/`: `Simulation` (paleta+blocos, busca Levenshtein),
  `SimulationManager` (lê `data/<ns>/simulations/**/<nome>.json + .nbt` a cada /reload, inclui as construções
  procedurais da IA, sincroniza no login/reload via `ModNetwork.SimLibraryPacket`), `HoloProjectorBlock/BlockEntity`
  (escolha via `SelectSimPacket`; rotação 0..3; estrutura em cima do projetor), `client/SimulationScreen` (pastas, busca
  tolerante, 3D arrastável com zoom e camadas Shift+roda, materiais) e `client/HoloProjectorRenderer` (falta = ciano,
  errado = vermelho). Botão "Simulações" no Terminal de IA. Conteúdo: `tools/simulacoes/gerar_simulacoes.py`
  (farms/ferro + as 4 torres da Era 2 em maquinas_do_mod/). Pastas em minúsculas (caminho de recurso).
- **Fase 2 — completa (2026-12-19):** Disco de Rotina (`automation/RoutineDiscItem`, `RoutineRecorder`): agachar+clique
  grava; abrir recipientes e mover itens vira passos (diferenca do inventario ao abrir/fechar, ate 16); clicar no
  Braco ensina; o braco repete em ciclo (`MechanicalArmBlockEntity.runRoutine`), pula passo fora do alcance e espera
  quando nao ha o que pegar. Agachar com mao vazia devolve o disco. Melhorias da Fase 3: `docs/PLANO_FASE3_MELHORIAS.md`.
- **Fase 4 — Câmara Cirúrgica e chips: FEITA (2026-12-19).** `surgery/`: `ImplantType` (8 chips: 5 de suporte +
  Fotônico/Cimático/Eco; nível, carga neural máx. 8, CPU, resfriadores, temperatura, FE, duração), `ImplantData`
  (capability no jogador: instalados, pausados, calibração; migra o NBT antigo), `PlayerImplants` (fachada),
  `SurgicalStructure` (multibloco 3x4x3), `SurgicalChamberBlockEntity` (cirurgia: escaneamento → sedação → operação →
  fechamento; precisão por CPU/temperatura → calibração 60-100 e risco de complicação até 35%; sair aborta e devolve
  o chip), tela com requisitos ✔/✘, `client/SurgicalChamberRenderer` (holograma de montagem; formada: carcaça +
  braços animados). Arte/dados: `tools/cirurgia/`. Sons `surgery.*`. Corrigido crash da tela com o 5º implante.
- **Fase 5 — em andamento (2026-12-19).** Base comum: Sinal no `ImplantData` (máx. 10.000; recarga 250/s ao alcance
  da rede publicada, `powers/SignalEvents`; HUD `powers/client/SignalHud`); `DataNetwork.adjacent/reachable/nodes/gpuLimit`
  (GPU limita Projetor e Tear: Fase 3 item 3 FEITO). **Pilar 1 Fotônica FEITO** (`powers/photonic/`): Luz Sólida
  (temporária, sem drop; sólida/esteira/espinhos), Prisma Giratório (fótons pela luz, nó da rede, cristal gira),
  Tear de Luz (forma da Biblioteca, redstone, paga fótons dos prismas da mesma rede, modo esteira), Manopla
  Prismática (ponte/parede/plataforma/espinhos, Sinal, escala com a calibração). Arte/dados `tools/fotonica/`.
  Pendentes: Lente de Foco (fatia 6), Pilar 2 Acústica & Cimática, Pilar 3 Bobinas de Eco (`docs/MASTERPLAN_FASE5.md`).
- **Fase 5 — CONCLUÍDA (2026-12-19).** **Pilar 2 Acústica & Cimática** (`powers/cymatic/`): `Resonance` (frequência fixa
  por bloco/mob), Diapasão Portátil (afinar; escanear através da pedra com contorno no cliente; soltar minério;
  onda que só pega forte no mob sintonizado; contra-frequência −80% de dano), Sino Debulhador (colhe só o maduro da
  frequência, replanta, guarda embaixo), Martelo Ressonante (3º `ShapingKind`, receitas `modtek:resonant_crushing`:
  minério → 2x pó, pó → lingote no forno). **Pilar 3 Bobinas de Eco** (`powers/echo/`): Disco de Cristal grava 30 s
  (quadros + ações em recipientes, quebrar, colocar), Bobina de Eco reproduz um Eco translúcido que repete as ações
  (sem criar itens, alcance 24, CPU<40 erra 10%), vagas por RAM (`DataNetwork.claim`, 16 GB por Eco — Fase 3 item 2
  para Ecos), Carretel Pessoal (guardar impacto e soltar como impulso; marco de memória). Arte/dados
  `tools/poderes/gerar_pilares_2_3.py`. Fora do escopo entregue: Lente de Foco e Câmara Cimática (moldar blocos).
- **Fase 6 — CONCLUÍDA no código (2026-12-19), sem teste no jogo.** Construção automática: `simulation/AutoBuilder` (vive no
  Projetor Holográfico; botão "Construir sozinho" ou "constroi X" à IA via `AiAssistant.findSim`) ergue qualquer simulação
  com as Estações de Drone da rede e os Braços ociosos encostados nela (alcance 6). Exige IA v3+, 16 GB de RAM por
  construtor, 500 FE e o item por bloco; CPU acelera. Criativo: grátis, só precisa da rede e de um construtor. Nunca
  quebra blocos do terreno (avisa a posição). `simulation/BuildParts`: custo, peças de várias partes e rotação.
  Biblioteca: `tools/simulacoes/gerar_farms.py` (9 farms + verificador de blocos/vazamento + `previa_farms.png`).
  Visual: partículas `holo_hex`/`holo_shard` e plano de luz que varre a obra (sem shader GLSL próprio).
  Fora: fazenda de Ouro (exige portal aceso).
- **Rodada de qualidade (2026-12-20).**
  - **Base única** `core/machine/UtilityMachine` (+ `UtilityMenu`/`UtilityScreen`): energia, módulos (velocidade, eficiência, alcance),
    redstone, lados, motivo de parada, comparador, dono, sobra presa em vez de item no chão. Broca, Serra, Ceifadeira, Braço,
    Quarry, Sintetizador, Estação de Drone e químicas (`chemistry/FluidMachine`) só escrevem `work()`. **Máquina nova: herdar dela.**
  - `core/machine/Protection` pergunta aos mods de proteção; `NetBoost` = CPU + Overclock; `core/ModConfig` = ajustes do servidor.
  - Plano da Fase 3 concluído: braços por RAM, `simulation/PlayerProjects` (Meus Projetos no disco), Overclock, CPU, dicas hardware → efeito.
  - Minério 4×: `chemistry/LeachingVat` + Martelo. Energia: `docs/EQUILIBRIO_ENERGIA.md`.
  - Código de cliente dos pacotes só em `core/client/ClientPackets` (antes o mod não iniciava em servidor dedicado).
- **Antes de entregar qualquer mudança:** `python tools/verificar.py` (dados), `python tools/acabamento/checar_assets.py` (textura/modelo faltando) e `sh tools/testar.sh` (testes em
  `gametest/ModTekTests`, servidor sem janela, não abre o jogo). Bloco novo: `verificar.py --corrigir` refaz a lista da picareta.
- **Modelos (2026-12-20).** Colisão gerada do modelo: `tools/gerar_formas.py` → `data/modtek/shapes/<bloco>.json`, lida por
  `core/ModelShapes` (bloco novo de forma irregular: pôr na lista e chamar `ModelShapes.get` no `getShape`). Auditoria:
  `tools/auditar_modelos.py` (grade, densidade, colisão). Prévia de qualquer modelo JSON: `tools/previa_json.py`.
  Cubos T1-T4 e Tanque: `tools/era3/gerar_cubos_tanque.py`. Cristais piezo 3D: `tools/piezo/gerar_cristais.py`.
  Flange lateral onde há cabo/tubo: `Fx.connectors` (modelo de `tools/gerar_conector.py`). Drone pousado: `MovingRenderers.dock`.
  Cuidado: os geradores antigos (supercritico, reator_arco) reescrevem arquivos que foram repintados depois; rodar e
  reverter com git o que não era para mudar.
