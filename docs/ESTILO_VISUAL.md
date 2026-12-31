# Estilo visual do ModTek

## Tek com cor (aprovado pelo usuário em 2026-12-31) — vale para toda máquina de um bloco
Kit em `tools/fabrica/cor_tek.py`; exemplo completo em `tools/fabrica/lote4_tek.py`; `confere.py` acha faces que piscam.
- **Cor diz a função**: química verde-água, mineração azul, metal vermelho, energia laranja com cinta azul-aço, farm verde, logística e linha de produção amarelo (portal vermelho onde se mexe no metal), eletrônica azul-claro, ciência roxo com ouro.
- **Três materiais que contrastam**: chapa pintada (`chapa`), placa branca (`branca`) e cinta laranja com rebite (`cinta`). Base em grafite.
- **Silhueta própria**: nada de "caixa com listra"; o que a máquina faz fica à mostra (tanque, lente, ventoinha, estufa).
- **Luz só no ponto focal** (telinha, núcleo, lâmpada): gelo trabalhando, vermelho problema, apagada parada. Luz roxa é só da IA.
- Multiblocos não mudam: foram eles que deram a referência.


**Estrutura de varios blocos** (`tools/fabrica/mega_tek.py`): uma peca grande e redonda no centro, colunas finas em volta, base inteira de grafite
com fio de luz continuo e console para fora. Cada uma com uma silhueta propria; nunca o mesmo caixote com chapeu diferente (versao reprovada pelo usuario).

## Estilo atual (pedido do usuário em 2026-12-26: "nível Create, com a vibe Minecraft") — vale acima do resto deste arquivo
- **Uma cor por família** (`familia("...")` no `tools/era1/era1.py`, antes de pintar): mecânica = madeira, ferro e latão; calor = tijolo e cobre;
  energia = verde e cobre; química = azulejo creme e cobre; médica = verde-azulado e creme; dados = azul-noite; avançada = índigo e ouro.
- **Silhueta própria:** cada máquina se reconhece pelo contorno. Sem cantoneiras repetidas e sem "caixa lisa".
- **Curva em degraus:** peça redonda pequena tem 8 lados (`FACE_RETA` em `obj3d.py`). Textura com pixel à vista, sombra colorida, sem degradê.
- **Processo à vista:** o item aparece na máquina, muda e sai (Forno, Martelo, Esteira, Tubo de Itens de vidro).
- **Peso:** sobe devagar, cai rápido, treme ao ligar e ao parar; apagada quando parada.
- **Construção:** `python tools/decoracao/novo_estilo.py` repinta tudo a partir de `tools/decoracao/base`; painéis e vidros se ligam (`_ctm`).
  Vidro usa `render_type` translucent (em cutout ele fica opaco). Rodar por último: outros scripts de decoração sobrescrevem as texturas.
- **Julgar pelo conjunto:** `./gradlew runFotos --offline -Pso=fabrica` monta e fotografa uma fábrica funcionando, de dia e de noite.
- **Multiblocos com cara própria** (`tools/era2/usinas.py`; cores em `USINAS` no `era2.py`): Reator de Arco = esfera com anel (índigo e ouro);
  Câmara Supercrítica = caldeira de tijolo com turbina e chaminé; Usina Eletroquímica = três tanques em fila (verde e azulejo);
  Torre de Cristalização = prisma alto com cristal que cresce (gelo e creme); Acelerador azul-noite; Câmara Cirúrgica verde-azulada.
  Os blocos soltos usam a mesma cor (`repintar_blocos.py`).
- **Telas** (`core/client/GuiFrames`): moldura da família por fora do painel (madeira, tijolo, azulejo, chapa) e vitrine animada do processo no cabeçalho.

## Era 1 — Engenharia Mecânica (PADRÃO OFICIAL)

**Bloco de referência:** a Bancada de Engenharia (`engineering_workbench`), gerada por
`tools/fabrica/lote4_tek.py`. Aprovada pelo usuário em 2026-12-11. **Todo bloco, máquina e item da
Era 1 segue esta estética.** Na dúvida, compare com a bancada (prévia: `tools/bancada/previa_bancada.png`).

### Identidade
Oficina industrial robusta e limpa: estrutura de grafite cinza-azulado, chapas de aço escovado,
acabamentos de latão e luz âmbar. Peças reais em relevo (nada de "caixa lisa pintada"), silhueta
legível de longe e detalhe que recompensa quem olha de perto.

### Paleta (rampas de 5 tons: sombra funda, sombra, base, luz, brilho)
| Papel | Base | Uso |
|---|---|---|
| Estrutura (F) | `#4A5059` (sombras até `#2B2E33`) | pernas, colunas, aros, travessas, tampos |
| Painel (M) | mistura `#4A5059` + `#8D96A0` | chapas do corpo, painéis rebaixados |
| Aço escovado (S) | `#8D96A0` (sombras puxadas para o azul) | tampos, gavetas, engrenagens, mordentes |
| Latão acetinado (B) | `#C89B54` (sombras puxadas para o quente) | cantoneiras, molduras, encaixes, puxadores, tubos |
| Âmbar quente (A) | `#FF9F1C` | lâmpadas, tubos de vidro, indicadores (sempre emissivo) |
| Papel (P) | tons claros do latão | plantas técnicas, etiquetas |
| Vão/interior | `#2B2E33` escurecido | aberturas, fendas, furos |

### Regras de modelo
1. **Densidade: 32 px por bloco** (2 texels por pixel de modelo), UV sempre 1:1.
2. **Grade de meio pixel:** toda medida é múltipla de 0,5 (= 1 texel). Nada de texel cortado.
3. **Relevo real:** pernas com vão embaixo, painéis rebaixados, aros e cantoneiras saltados de 0,5 a 1 px,
   peças pequenas em voxels (sprites de pixel art viram volume). Rotações só de 22,5°/45°.
4. **Proporção robusta:** corpo pesado embaixo e detalhes funcionais em cima; peças podem passar de y=16
   quando a referência pede (morsa, rolos, encaixes).
5. **Multibloco:** dividir em blocos de 16, cada um com VoxelShape acompanhando o formato real. Horizontal:
   `Model(2)` (left/right). Vertical: `Model(1, tall=3)` (bottom/middle/top, y 0..48); pecas animadas vao inteiras
   para o bloco onde o grupo comeca (ate y = 32 local). Exemplo vertical: `tools/turbina/gerar_turbina.py`.
7. **Curvas de verdade (OBJ, decisão do usuário 2026-12-12):** tudo que é redondo ou torcido (aros, cilindros,
   tubos, pás helicoidais) vai em malha OBJ (`tools/era1/obj3d.py`: `lathe`, `lathe_z`, `cylinder`, `ribbon`, `box`)
   passada ao `export(meshes={nome: (Mesh, bloco[, no_icone, render_type])})`. Sai `<bloco>_<nome>.obj/.mtl/.json`
   (loader `forge:obj`, textura = o mesmo atlas `#0`; material `glow` acende) e o ícone vira `forge:composite`.
   As malhas são desenhadas pelo BlockEntityRenderer (`PartialModels.draw`). Retas e detalhes (cantoneiras,
   rebites, painéis) continuam em cubos JSON para manter a cara da Era 1.
6. **Emissivo:** âmbar com `"shade": false` + `"forge_data": {"block_light": 15, "sky_light": 15}` e o
   bloco com um pouco de `lightLevel`.

### Regras de textura
1. **Nada de ruído aleatório por face.** As superfícies grandes são *vistas desenhadas* (frente, fundo, topo,
   laterais) projetadas nas faces do contorno externo; as faces internas recebem azulejo do material.
2. **Luz só de cima:** borda de cima clara, de baixo escura, laterais neutras (igual de todos os lados).
3. **Assinaturas da era:** rebites 2x2 com brilho, chanfro de 1 texel, aço escovado na horizontal,
   faixa de brilho no latão, desgaste discreto só nas quinas, sombra de contato sob tampos e dentro de vãos.
4. **Painéis rebaixados** (sombra em cima, luz embaixo) contrastando com aros saltados.
5. **Atlas com 2 px de margem repetida** em cada região (sem riscos de mipmap).
6. **Validar antes de mostrar:** prévia em 4 ângulos + tamanho de jogo, ao lado da referência.

### Como fazer um bloco novo da Era 1
Criar `tools/<bloco>/gerar_<bloco>.py` importando o módulo comum `tools/era1/era1.py` (paleta, `make_views`,
`Model`, azulejos, sprites/voxels, atlas, prévia e `export`) e descrever só a geometria e as vistas desenhadas.
Exemplos: `tools/fabrica/lote4_tek.py` (2 blocos) e `tools/fabrica/lote3_tek.py` (1 bloco com peças
animadas: `b.group = "nome"` manda os cubos para um modelo parcial desenhado por um BlockEntityRenderer).

## Eras seguintes (a definir com o usuário)
- **Era 2 (PADRÃO OFICIAL, aprovado 2026-12-19) — tema "ceramica" (padrão do `era2.py`):** estrutura cinza-aço
  quente, cerâmica clara nos pilares/painéis, LATÃO nas quinas/rebites/frisos/válvulas, COBRE nos tubos e injetor,
  luz azul-gelo suave. Reprovados: tema grafite+ciano ("futurista demais") e "clean" (branco demais).
  `kit_trim` (tubo de cobre na base + válvulas + friso) e `roof_detail` (tubos do injetor + tampas) em todas. Módulo
  `tools/era2/era2.py` (mesmas regras da Era 1) com kit comum: `kit_base`, `kit_chamber`, `kit_roof`,
  `kit_radiators`, `kit_injector`, `port_console/fluid/item/energy` (portas giradas para a face real), `back_pipes`.
  Cada multibloco formado = UMA malha OBJ `<maquina>_shell(.obj/_glass.obj)` desenhada pelo renderer do controlador:
  `tools/cristalizacao/gerar_torre_formada.py`, `tools/supercritico/gerar_camara_formada.py`,
  `tools/reator_arco/gerar_reator_formado.py`, `tools/eletroquimica/gerar_tanque_formado.py`,
  (Acelerador: ver Era 3) (prévias `previa_*_formada.png` em cada pasta).
  Blocos soltos/ícones: `tools/era2/repintar_blocos.py` (62 texturas, prévia `tools/era2/previa_blocos_era2.png`).
  **Atenção:** os scripts antigos (`gerar_cristalizacao.py`, `gerar_supercritico.py`...) ainda geram receitas,
  modelos e loot; se forem rodados de novo, rode `repintar_blocos.py` depois (eles sobrescrevem as texturas).
- Era 3 Poderes: cristal/vidro escuro; luz violeta e dourada. **Acelerador = tema "industrial" do `era2.py`** (grafite, aço,
  cobre, luz ciano; o tema "era3" violeta/ouro foi REPROVADO em 2026-12-19). Arquivos: Acelerador (`tools/acelerador/gerar_anel_formado.py`; blocos `ac_*`
  com `python tools/era2/repintar_blocos.py era3`). O Acelerador NÃO é da Era 2.

## Como validar (sem abrir o jogo)
- `python tools/era1/checar_zfight.py` tem que dar `TOTAL: 0` (faces no mesmo plano piscam/se misturam no jogo).
  O `export` do era1 ja corrige sozinho (`fix_zfight`: a peca menor sai 0,01 px para fora), mas confira sempre.
`./gradlew compileJava --offline` + checagem dos JSON + prévias PNG. O jogo só é aberto (`runClient`)
quando o usuário mandar.

## Movimento, luz e construção (2026-12-20)
- **Peças móveis em malha:** `tools/automacao/pecas3d.py` (`PM`: `tbox` com texel certo, `cyl`, `turn`, `turnz`, `hose`, `rotated`) e
  `gerar_automacao.py` (Braço, Broca, Serra, Ceifadeira, Quarry, Sintetizador, Recicladora, Criogênica, Lixiviadora, Drone; folha em
  `previa_todas.png`). Modelar na pose de repouso e anotar o eixo; o jogo gira em `core/machine/client/MachineRenderers`.
- **Rampa "Z" (branca)** = peça que recebe cor no jogo (`Fx.part(..., rgb, brilho, ...)`): luz de status, líquidos, barra do Torno, chapa do Corte.
  No ícone ela precisa de uma versão colorida (`*_icone`).
- **Luz de status em toda máquina:** verde respirando = trabalhando; âmbar piscando = problema; apagada = nada para fazer.
- **Nada se mexe à toa:** item no tubo e pulso no cabo só aparecem quando o servidor avisa um transporte de verdade (`core/client/FlowFx`).
- **Blocos de construção:** `tools/decoracao/gerar_decoracao.py` + `core/ModDecor` (oficina, cerâmica, titânio; 9 peças cada; aba própria).
- **Telas:** máquinas `mechanical_*` em grafite e latão; as outras em cerâmica e ciano (`UtilityScreen`).
- **Sons novos:** `python tools/sons/gerar_sons.py automacao` (só esse grupo).

## Área 1 da beleza: texturas (2026-12-21)
- **Paleta única:** `tools/texturas/paleta.py` (rampas de 5 tons por material, Eras 1-3 + minérios + estado). Auditoria:
  `python tools/texturas/paleta.py` → `auditoria_paleta.txt` (hoje ~95% dos pixels dentro da paleta; o resto são cores
  de propósito: cabo azul, placa verde, ouro).
- **`tools/texturas/area1_texturas.py`:** minérios de estanho/zinco/titânio no estilo do vanilla (16 px, pedra do jogo +
  veio do ferro espelhado e recolorido; 4 giros sorteados no blockstate), `mb_brass` = chapa do `mb_steel` em latão,
  `mb_solution` animada, luz sólida (`solid_light`, `_flow` com setas, `_cyan`) com trama hexagonal e brilho que corre,
  `<grade>_ctm` das grades conectadas e limpeza de texturas sem uso. Prévia: `tools/texturas/previa_area1.png`.
- **Conectados:** vidros e grades (`ModClientEvents.CONNECTED_GLASS`). Painéis ficaram de fora de propósito (perderiam as variantes).
- **Ícones de chip** (cimático, eco, fotônico): os pinos dourados são o contorno; exceção na auditoria.

## Área 2 da beleza: modelos (2026-12-21)
- **Tubos e cabos:** `tools/fabrica/cabos_tek.py` faz modelos, icones e blockstates dos 14 blocos. Emenda = caixinha branca com faixa de cor
  e telinha com o simbolo; trecho reto = uma presilha branca, sem caixinha. Nivel: cobre, dourado, azul, verde. Referencia aprovada: o cabo de rede.
- **Flange de encaixe** (`Fx.connectors`) agora também no Torno, Corte a Arco, Forno de Indução, Peltier, Piezo, Turbina,
  Gabinete de PC, Terminal de IA e Rack.
- **Silhueta própria:** Laser Quarry (torre do laser no teto), Sintetizador (cúpula com anel aceso), Recicladora (chaminé).

## Área 3 da beleza: animação (2026-12-21)
- **Acelerar/frear:** `Fx.ramp(be, ligado, graus_por_tick, tempo)` para peças que giram só ligadas (antena, ventoinha do resfriador);
  as máquinas utilitárias e os multiblocos já tinham (`UtilityMachine.speed`, `ShellRender`). Nunca usar `on ? time * k : 0`.
- **Braço mecânico:** mola amortecida no cliente (arranca, acelera, freia, passa ~3% e assenta).
- **Drone:** além de subir/descer, balança de leve de lado.
- **Overclock:** máquina utilitária com ritmo acima de 1,5x treme de leve (`MachineRenderers`).
- **Pendente (item 21):** portas/tampas abrindo com a tela aberta precisam de peças novas no modelo de cada máquina.

## Área 4 da beleza: luz e efeitos (2026-12-21)
- **Halo nas luzes de status** das máquinas utilitárias (`MachineRenderers.LAMP_AT`, posição da `lampada()` do gerador).
- **Forno de Indução:** halo laranja no cadinho que cresce com a temperatura e "ar tremendo" acima de ~800 °C (fitas quase
  transparentes ondulando, sem shader).
- **Faíscas de latão e lascas de metal quicam** no chão (`ModParticle.tick`).
- **Recicladora:** vapor sai pela chaminé nova.
- **Holograma parado:** linha de varredura ciano subindo + falha rápida de vez em quando.
- **Poderes:** `Fx.ring` (anel de onda). Martelo Ressonante solta onda de choque a cada batida; o Eco solta ondas dos pés.
- Já existiam: pulso nos cabos mais forte com mais carga (`FlowFx`), brilho nos multiblocos, partículas de dados/cristal/som.
- **Pendente (item 28):** luz de estado verde/âmbar/vermelha igual em TODAS as máquinas (hoje só nas utilitárias).

## Área 5 da beleza: telas (2026-12-21)
- `core/client/GuiFx`: `flow` (barra viva: faixas de luz subindo, superfície ondulando, bolinha subindo), `gear` (engrenagem
  de progresso), `scanlines` (visores da Era 3 via `Era3Gui.screen`) e a animação de abrir (toda tela `com.modtek.*` entra
  crescendo de 94% e clareando em 0,15 s; `ScreenEvent`).
- `flow` foi ligado nas 19 barras de energia/fluido/temperatura de 11 telas. Barra nova: chamar `GuiFx.flow` logo depois do fill.
- Torno/Corte/Martelo e Forno: engrenagem rodando na ponta da barra de progresso.
- Terminal de IA: cursor piscando na última linha do cluster. Máquinas utilitárias: ícone no botão de redstone.
- As duas famílias de tela (Era 1 grafite+latão, Eras 2/3 cerâmica+ciano) são de propósito; não unificar numa só.

## Área 6 da beleza: simulação estilo Ponder (2026-12-21)
- `SimPlayback`: roteiro automático. Cada peça importante (controlador, portas, núcleo, eletrodo, bateria, cabo, baú,
  funil, máquina) cai sozinha com pausa de 2,6 s, caixa de luz piscando e texto `gui.modtek.sim.step.<tipo>` com seta
  pontilhada até ela (`SimulationScreen.caption`). Uma explicação por tipo de peça em cada simulação.
- Câmera automática: gira até a peça explicada e aproxima (1,3x); funcionando, dá a volta devagar. Parada 5 s depois
  de o jogador arrastar ou dar zoom.
- Máquinas pequenas: pasta `maquinas_simples/` (`tools/simulacoes/gerar_maquinas_simples.py`, 9 cenas com bateria e cabo)
  e `SmallParts` (peças móveis girando sem BlockEntity, mesmos eixos do `MachineRenderers`).

## Área 7 da beleza: mundo e construção (2026-12-21)
- `tools/decoracao/gerar_decoracao_extra.py`: por família (workshop/ceramic/titanium) `tread_plate` (chapa antiderrapante),
  `panel_wall` (muro; tag `minecraft:walls`), `glass_pane` (vidraça) e `hazard` (faixa de aviso). NÃO rodar
  `gerar_decoracao.py` de novo sem refazer as variantes. Cuidado com nomes: `<familia>_plate` colide com `titanium_plate` (item).
- Minérios do mod = `GlintOreBlock`: brilho de cristal de vez em quando na face exposta.
- Estrutura **Oficina Abandonada** (`tools/mundo/gerar_oficina.py`): ruína 9x6x7 nos blocos de Oficina com baú
  (`modtek:chests/oficina_abandonada`), jigsaw de 1 peça, espaçamento 40/14, biomas em `#modtek:has_structure/oficina_abandonada`.

## Área 8 da beleza: sons (2026-12-21)
- `MachineSounds`: camada por baixo do loop de cada máquina (`machine.gears` nas mecânicas, `machine.hum` nas elétricas;
  `LAYER_OF`), no volume da intensidade e 45% do volume do loop. Sons novos: `python tools/sons/gerar_sons.py camadas`.
- Tom alto acompanha módulos/Overclock em tempo real (`UtilityMachine`: `paceTone`).
- Eco nos multiblocos grandes (`ECHO`): todo som avulso (partida, parada, pulso, colisão) volta 2x mais baixo e atrasado.

## Área 9 da beleza: acabamento (2026-12-21)
- `tools/acabamento/checar_assets.py`: blockstate→modelo, modelo→parent/textura/"#chave", OBJ/MTL e itens sem modelo
  (vanilla conferido no client-extra.jar). Hoje: 0. Junto com `checar_zfight.py` (0) e `auditar_texturas.py` (0).
- Revisão do mod inteiro numa folha (todas as `previa_*.png`): famílias coerentes; a Mesa Modular ganhou friso, faixa e
  passa-cabo no tampo (era branco liso). O Tanque parece chapado só na prévia (o vidro é translúcido e mostra o fluido no jogo).
- FPS: `Fx.near(pos, blocos)` — halo das luzes e ar tremendo do forno só até 24 blocos; camada de som só até 16 blocos
  (poupa canais de som). Partículas já respeitam a opção do jogador.

## Lista nova, área 1: pendentes (2026-12-21)
- **Luz de estado em todas as máquinas:** `core/client/StatusLed` (verde respirando / âmbar piscando / cinza), no canto da
  frente x 1,5..2, y 3..5,5 px, na profundidade da face de cada modelo: Torno e Corte (z 0, por cima da lâmpada âmbar
  antiga), Martelo (0,5), Forno (bloco do mostrador), Peltier, Piezo e Turbina (1). Utilitárias já tinham; multiblocos mostram
  pelas luzes da carcaça e pelo holograma âmbar quando incompletos.

## Lista nova, área 2: modelos (2026-12-21)
- Vidro translúcido (`glass_t` do era1.py) com 2 faixas diagonais de reflexo; refeitos tanque, Recicladora, Criogênica,
  Cuba, rack e gabinetes (só as texturas mudaram).
- `ConnectedGlassModel(modelo, bordaPx)`: moldura por bloco. Luminárias (7 px) viram painel de luz; **Painel Liso**
  novo nas 3 famílias (3 px) vira parede contínua. Emendas `<bloco>_ctm` em `gerar_decoracao_extra.py`.
- Ferramentas com volume na mão: `tools/modelos/itens_3d.py` (Scanner, Chave, Multiferramenta, Diapasão, Luva; 2 px).
- Curva do cabo de energia com o canto de fora chanfrado (peça a −45°, sem faces sobrepostas).
- Multiblocos sem formar: texturas já têm painel/grade/rebite; não mexido.

## Lista nova, área 3: animação (2026-12-21)
- Tubos (`FlowFx`): item faz curva arredondada (Bézier pelo centro do bloco da curva) e balança de leve; golfada de fluido
  respinga 3 gotas ao chegar na máquina.
- Desmontar multibloco: `ShellRender.begin(be, pose)` no início do render + `unformed(be, pose, buffers)` no ramo não formado:
  a carcaça afunda no lugar em 25 ticks (posição relativa guardada no último `draw`). Nos 6 multiblocos.
- Turbina eólica: rotor, cubo e anemômetro balançam sobre o mancal conforme o vento (`windNow`), com rajadas.
- Ficaram para depois de ver no jogo: engrenagens à mostra no Torno/Bancada/Forno e maca/paciente na Câmara Cirúrgica
  (peças novas dentro de modelos aprovados).

## Lista nova, área 4: luz e efeitos (2026-12-21)
- Multiblocos iluminam a sala de verdade: `core/machine/LitMultiblock` (controlador implementa `shellLight()`, bloco usa
  `LitMultiblock.of` no `getLightEmission`; `update(this)` no tick do cliente; luz contínua em degraus de 3).
- Reator de Arco: clarão do arco lavando as 4 paredes de vidro por dentro, tremendo e na cor do gás.
- Máquina utilitária parada com problema: fumaça escura de vez em quando (além do bipe).
- Câmara Cirúrgica: ao terminar a operação, clarão ciano e espiral de brilhos subindo pelo paciente.
- Luz Sólida: hexágonos ao aparecer, estilhaços ao sumir (`powers/client/SolidLightFx`, só cliente e até 24 blocos).
- Já existiam: faíscas do Corte a Arco (agora quicam). Sombra de contato: o sombreamento suave do próprio Minecraft já faz.

## Lista nova, área 5: telas (2026-12-21)
- Manual: as figuras "vista 3D" dos multiblocos viram a simulação ao vivo girando (`GuideBookScreen.live`, usa
  `SimulationScreen.render3d` estático). Acelerador segue com imagem (não tem simulação).
- `GuiFx.EnergyGraph`: painel flutuante com a carga dos últimos 30 s ao passar o mouse na energia (máquinas utilitárias,
  Peltier, Turbina; Piezo já tinha gráfico). `GuiFx.sideNet`: mapa dos 6 lados ao passar o mouse nos botões de lado.
- Turbina: barras vivas no capacitor e no lubrificante (as outras telas da Era 1 já tinham).
- Item girando dentro da tela: não feito (o espaço livre de cada tela só dá para decidir vendo no jogo).

## Duas rodadas de beleza vendo o jogo por foto (2026-12-22)
- **Modo foto:** `./gradlew runFotos --offline [-Pso=multi_,tela_]` abre o jogo num mundo à parte (`run-fotos/`), fotografa máquinas, telas,
  blocos, multiblocos, androides e armas em `run-fotos/fotos/`, mede FPS e fecha sozinho. Não toca nos mundos do jogador.
- Corpo dos androides e corpo robótico do jogador: um modelo só (`robotics/client/AndroidModel`), gerado por `tools/robotica/gerar_androide.py`.
- Vidro das carcaças é desenhado POR ÚLTIMO (`ShellRender.glass`): ele grava profundidade e escondia o que está dentro. Dentro da câmara,
  flocos e bolhas vêm antes do líquido.
- Letras de tela: sempre por `GuiFx.crisp` (escala em pixels inteiros), `GuiFx.fit` (cabe na largura) ou `GuiFx.buttons` (botões iguais).
- Famílias de construção: `tools/decoracao/unificar_familias.py`; o miolo do vidro tem a mesma cor do `_ctm`, senão aparecem faixas.
- Blocos soltos das usinas: faixa de cor (âmbar supercrítico, verde eletroquímica, violeta arco, gelo cristalização, ciano acelerador).
- `Fx.glow` é um disco redondo com borda que some; nada de brilho quadrado.

## Acabamento final (2026-12-27)
Rodar nesta ordem, depois de qualquer gerador:
1. `tools/fabrica/neural_tek.py`: Bancada Neural (bloco, item e cena de cinema dos minijogos saem do mesmo desenho; `tools/bancada_neural/cinema.py` guarda so as formas e o formato do arquivo). A antiga esta em `tools/bancada_neural/originais`.
2. `tools/acabamento/luz.py`: sombra macia gravada nos vertices de todos os modelos 3D (`--faltam` faz so os novos; `--desfazer` volta).
3. `tools/acabamento/icones.py`: volume, brilho e sombra nos icones 2D.
- Peca movel se desenha com `Fx.mesh` (o `renderModel` do jogo ignora a sombra gravada).
- `luzDeCinemaNoMundo` (config do cliente, ligada): sombra de contato e brilho no mundo inteiro.

### Etapas do acabamento (8 no total)
Etapa 1 (maquinas do comeco) feita em 2026-12-27: paleta de alto contraste em `era1.py` (metal azulado x madeira quente, tijolo vivo, latao dourado), borda clara em toda peca, sem risco solto, um ponto de luz ambar;
forma nova em esteira, piezo, Peltier, torno e cortador. Refazer: `tools/acabamento/etapa1.sh`, depois `luz.py --faltam`. Versao antiga: `tools/acabamento/antes_etapa1`.
Etapas 2 a 6 (2026-12-27): `tools/acabamento/paleta.py` troca os tons direto nas texturas prontas (nao mexe em modelo; varios geradores antigos ja nao refazem os modelos iguais, nao rodar) e `decoracao/novo_estilo.py`.
Etapa 7: `icones.py` faz pulsar 53 icones com energia; `GroundGlow.java` poe luz embaixo deles no chao. Etapa 8: luz de cinema ligada de fabrica (custa ~4% de FPS; desliga com Oculus).
Forma nova: as 5 da etapa 1, a Bancada Neural e as 14 pecas de computadores e IA (2026-12-28, `tools/acabamento/acrescimos.py`: pecas novas por cima do modelo de cubos, depois `luz.py --faltam`) e os 9 blocos de corpo e cirurgia mais a Camara montada (mesmo script: `NOVOS` = modelo inteiro novo, `MOVEIS` = moveis grandes, `_ac` = pecas por cima da casca) e, na fase 5, 18 maquinas avancadas e as 5 usinas (`CASCAS`: `<nome>_shell_ac` = metal, `<nome>_shell_ac_luz` = luz que acende com a usina, desenhadas por `ShellRender.model`). Construcao fica como esta: os blocos se emendam. Nas outras mudou cor, contraste, sombra e luz.

## Robo Trabalhador (2026-12-28)
Casco claro, faixa laranja, tela no rosto e olhos na cor do chip da IA. Gerado por `python tools/robo/trabalhador.py`
(modelos de cubos + textura `block/worker_robot.png`); as pecas sao animadas em `WorkerRobotRenderer`.

## Blocos soltos "oficina tek" (2026-12-29)
Piloto: Reator de Arco, `python tools/reator_arco/pintar_blocos.py` (rodar DEPOIS de `era2/repintar_blocos.py`, que sobrescreve as `ar_*`).
- Rampas de 5 tons com sombra fria e brilho quente; sem degradê e sem a moldura de 4 rebites igual em tudo.
- Estrutura (colunas, rodapé, piso) em ferro escuro; a cor da usina só nos painéis. Marca só com motivo: quina gasta, parafuso, emenda.
- Ouro e cobre só onde há função; violeta só onde há energia. A parede emenda entre blocos (faixa de aço em cima, rodapé embaixo).
- Desenhar em cima do relevo do modelo `_assado`: portas = miolo 16x16 (8 a 23) com sulco de 4 px; controlador visível de 4 a 27; tampa com 4 fendas.

As outras quatro usinas seguem o mesmo desenho (`tools/usinas_tek/pintar_usinas.py`, rodar depois do `repintar_blocos.py`):
painel gelo (cristalização), tijolo (supercrítica), verde (eletroquímica) e grafite com luz ciano (acelerador).
