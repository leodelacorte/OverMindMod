# Computação da Era 3: Data Center, Internet do mod, Terminal de IA e PC Pessoal — IMPLEMENTADO

Código: `datacenter/` (hardware, racks, rede, PC, OS) e `ai/` (Terminal, versões, Internet, Assistente, varredura de usinas).
Assets: `tools/datacenter/gerar_datacenter.py` (texturas 32 px, modelos em elementos, blockstates, loot, tags, receitas e os 23 ícones do hardware; prévia `tools/datacenter/previa_datacenter.png`). Referências: as pranchas `Gemini_Generated_Image_*.jpeg` na raiz do projeto.

## Hardware (`HardwarePart` + `HardwareItem`, tooltip com tier, capacidade, FE/t e calor)
| Tipo | Itens (capacidade · FE/t · calor) |
|---|---|
| Base | Wafer de Silício; Placa-Mãe (20 FE/t); Cooler de CPU; Fonte ATX |
| CPU | T1 3.2 GHz (10 pts · 40 · 1,0); T2 Quantum Core (40 pts · 120 · 2,0) |
| RAM | 16 GB (5) · 32 (10) · 64 (12) · 128 DDR5 (20) · 256 High-Speed (30) · 512 Quantum (50) |
| GPU | 16 GB (60) · 32 (100) · 64 (160) · 128 (240) · 256 (360) · 512 (500) |
| Disco | 500 GB HDD · 1 TB SSD · 5 TB NVMe · 10 TB PCIe 5.0 · 50 TB Quantum Crystal |
Receitas progressivas: cada tier junta 2 do anterior + um material (lápis → ouro → titânio → diamante → Isótopo Exótico; discos fecham com o Cristal Precipitado). CPU T2 pede Isótopo Exótico.

## Data Center
- **Rack de Servidor** (FACING, POWERED, POPULATED): começa vazio; 1 placa, 2 CPUs, 4 RAMs, 2 GPUs, 2 discos (slots filtrados, 1 peça cada). Liga com placa + CPU + RAM + disco e FE = soma das peças (x2 treinando). Racks encostados dividem a energia (pilha com um cabo só).
- **Temperatura**: dT = calor x 0,02 − 0,004 x (T − 25) − 0,012 x (T − 25) por Unidade de Resfriamento ativa encostada. ≥ 95 °C: OVERHEATED (desarma, fumaça) até 60 °C.
- **Unidade de Resfriamento** (FACING, ACTIVE): 40 FE/t quando um rack encostado passa de 30 °C.
- **Cluster** (`DataNetwork`, BFS por Fibra Óptica e blocos de rede encostados, até 4096 nós): soma RAM, VRAM, disco e CPU dos racks rodando; lista terminais, roteadores, antenas e gabinetes.

## Rede
- **Fibra Óptica**: 6 direções, VoxelShape dinâmico, liga em qualquer bloco de rede.
- **Níveis dos cabos de dados** (`TieredCable`; o nível 1 mantém o id antigo, os outros são `_t2.._t4`). O cabo de dados **mais fraco** do cluster define o link (cluster sem cabo = encostado = sem bônus):

| Nível | Cabo de Rede | Fibra Óptica | Treino da IA | Latência do PC por cabo |
|---|---|---|---|---|
| 1 | Cat5e azul, 1 Gbps | Multimodo laranja, 10 Gbps | x1 | 1 + 4 ms |
| 2 | Cat6 verde, 10 Gbps | Monomodo amarela, 100 Gbps | x1,25 | 1 + 3 ms |
| 3 | Cat7 Blindado amarelo, 40 Gbps | DWDM ciano, 400 Gbps | x1,5 | 1 + 2 ms |
| 4 | Cat8 roxo, 100 Gbps | Quântica violeta, 1600 Gbps | x2 | 1 + 1 ms |

  Upgrade: 8 cabos do nível anterior + 1 material no meio = 8 (Rede: ouro, aço carbono, ouro champagne; Fibra: vidro de borossilicato, cristal precipitado, isótopo exótico), ou clicar no cabo colocado com um de nível maior (troca na hora, mantém as ligações, devolve o antigo). Assets: `tools/era3/gerar_cabo_rede.py` (roda por último no `gerar_datacenter.py`).
- **Cabo de Rede** (`NetworkCableBlock`, níveis acima): cabo fino, mesma rede da fibra. Cada direção vale none / cable (outro cabo ou fibra) / plug (máquina de rede: termina num plugue RJ45 encaixado na face). Liga racks, gabinetes, terminal, monitor e roteador. Receita do Cat5e: 4 linhas, 2 corantes azuis e 3 lingotes de cobre = 12.
- **Cabo aceso** (`ACTIVE`): com tráfego no cluster (rack rodando, PC ligado ou IA online) a faixa ciano e o LED verde dos plugues acendem (luz 2). Quem atualiza é o Terminal de IA e o Monitor, a cada segundo (`DataNetwork.updateCables`).
- **Dica no Terminal**: a linha de baixo da tela diz o que falta (sem rack, rack incompleto, sem energia, superaquecido, TREINAR a v1.0, falta hardware, BOOT).
- **Monitor por cabo**: sem gabinete a até 2 blocos, o monitor usa o gabinete mais perto ligado a ele pela rede (cabo/fibra), preferindo um ligado.
- **Roteador** (20 FE/t): Wi-Fi/LAN de 64 blocos para a rede publicada.
- **Antena de Uplink** (200 FE/t, `canSeeSky`): Internet global na dimensão.
- **Internet** (`ModNetworkSavedData`, salvo no mundo): rede publicada = nome, versão, dimensão, posição, online, global, roteadores.

## Terminal de IA (FACING, ONLINE, TRAINING)
| Modelo | RAM | VRAM | Disco | Racks | Treino (ticks ÷ (1 + CPU/20)) | Desbloqueia |
|---|---|---|---|---|---|---|
| v1.0 Básica | 16 GB | 16 GB | 500 GB | 1 | 2400 | energia total, respostas curtas |
| v2.0 Intermediária | 128 GB | 128 GB | 5 TB | 1 | 6000 | lista de usinas, alertas de temperatura |
| v3.0 Avançada | 512 GB | 512 GB | 20 TB | 1 | 12000 | controle remoto, diagnóstico |
| v4.0 Quântica | 2048 GB | 2048 GB | 100 TB | 2+ | 24000 | otimização automática (religa usinas paradas) |
- Botões: BOOT (online se a versão treinada ainda tem hardware), TREINAR (próxima versão; racks com consumo e calor x2), PUBLICAR NA REDE. Item renomeado na bigorna = nome da rede. Versão efetiva cai se tirarem hardware.
- Holograma de rede neural (3 camadas de nós e sinapses) girando sobre o console; mais rápido treinando.

## PC Pessoal
- **Gabinete Padrão / Panorâmico** (FACING, POWERED, POPULATED): começa vazio; placa, CPU, cooler, 2 RAMs, GPU (opcional), disco, fonte ATX. Liga com tudo menos a GPU e 50 a 250 FE/t. Energia por cabo ou pela **Mesa Modular** (a mesa conduz: puxa de fontes encostadas em qualquer mesa da fileira). Interior renderizado peça por peça (o ícone de cada tier), LED ciano ligado.
- **Mesa Modular**: emenda com as vizinhas (multipart tira os pés do lado emendado).
- **Monitor** (FACING, ACTIVE, CONNECTED): gabinete ligado a até 2 blocos; acesso por fibra direta até um Terminal online, Wi-Fi de Roteador (64 blocos) ou Antena (global). Latência: fibra 2 ms, LAN 4 + d/10, WAN 30 + d/40 (+ penalidade por versão).
- **Teclado e Mouse**: a até 2 blocos do monitor libera digitar no Assistente.
- **OS** (`SimpleChannel` `ModNetwork`: estado servidor→cliente a cada 10 ticks; ações cliente→servidor): ERRO 503 (sem gabinete / sem sinal / Data Center offline) ou 4 abas: Status, Usinas (v2 lista, v3 liga/desliga, v4 auto-otimizar), Assistente (ajuda, status, energia, usinas, temperatura, diagnostico, ligar/desligar N ou tudo, otimizar; português ou inglês) e Meu PC.
- Usinas monitoradas (`MonitoredPlant`): Peltier, Turbina (freio remoto), Gerador de Vibração, Câmara Supercrítica, Usina Eletroquímica, Reator de Arco, Torre de Cristalização e Acelerador (os 5 multiblocos com liga/desliga remoto). Raio: 64 blocos (128 na v4) em volta do Terminal.

## Núcleo de Rede Infinito (criativo, sem receita)
- Bloco `infinite_network_core` (só na aba criativa; indestrutível no sobrevivência).
- **FE infinita**: empurra até 1.000.000 FE/t para os 6 vizinhos, e qualquer máquina ou cabo pode puxar dele quanto quiser.
- **Internet própria** num raio de **128 blocos**: monitores/PCs dentro do raio ficam online com a rede "Internet Infinita"
  (IA v4.0) sem precisar de Terminal, Roteador nem Antena. Se houver uma rede publicada melhor ou igual, ela tem prioridade.
- Também conta como nó da rede de Fibra Óptica (é um `DcMachineBlock`).
- Código: `datacenter/InfiniteNetworkCoreBlockEntity.java`; alcance em `ModNetworkSavedData.reachable` (a lista de núcleos
  não vai para o disco: cada núcleo carregado se marca de novo a cada segundo).

## Itens de hardware em 3D
- No inventário: ícone desenhado 32x32 (`tools/itens_era3/gerar_icones_hardware.py`).
- Na mão, no chão e na moldura: a mesma peça 3D que fica dentro do gabinete (`tools/pc/componentes.py`), via
  `forge:separate_transforms` (perspectiva `gui` = ícone). O enquadramento é calculado pela caixa de cada peça.
