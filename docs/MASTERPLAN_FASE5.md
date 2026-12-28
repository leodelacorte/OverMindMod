# Masterplan — Fase 5: os 3 Pilares de Ondas e Sinais

> Criado em 2026-12-19. Fonte: `DOCUMENTO_MESTRE.md` §1 (regra de poderes), §3 (RAM/GPU), §6 (pilares) e Fase 5 do
> roteiro. Ordem obrigatória: **Fotônica → Acústica & Cimática → Bobinas de Eco**, um pilar por vez, cada um
> terminando compilando e testável. Critério de pronto de cada pilar (do documento): **funciona na automação da base
> E no equipamento/chip do jogador.**

---

## 0. Princípios (valem para os 3 pilares)

1. **Nada de poder genérico.** Proibido: dash, bola de fogo, raio laser comum, botão de gravidade. Todo efeito sai de
   uma *onda* (luz, som, memória) que o jogador **captura, ajusta e libera**, com regras físicas próprias.
2. **Engenheiro, não deus.** Os poderes dependem da base: o chip (Fase 4) é só a interface. A potência vem de
   máquinas, cristais, energia e do Data-Center. Longe da base dá para agir, mas com limite (bateria do chip).
3. **Mesma onda, dois usos.** Cada pilar tem **máquinas de fábrica** (automação) e **ferramenta/uso pelo chip** (campo).
   O que se aprende numa serve na outra.
4. **Hardware importa** (DOCUMENTO_MESTRE §3):
   - **GPU (VRAM)** = tamanho e complexidade das estruturas de Luz Sólida.
   - **RAM** = quantos Ecos rodam ao mesmo tempo (e rotinas, que já existem).
   - **CPU** = precisão/afinação (frequências da Cimática, fidelidade dos Ecos).
   - **Calibração do chip** (60–100%, vem da cirurgia da Fase 4) multiplica alcance e eficiência do pilar.
5. **Leve e confiável.** Tudo calculado no servidor, efeitos só no cliente; estruturas de luz são blocos reais
   temporários (não entidades pesadas); limites claros por GPU/RAM para nunca travar o servidor.
6. **Visual da Era 3:** grafite, cristal/vidro escuro, luz **violeta e dourada** (ESTILO_VISUAL), sons por síntese
   (`tools/sons/gerar_sons.py`), partículas próprias (`ModParticles`), tudo gerado por script.

---

## 1. Base comum (antes do 1º pilar) — "Sinal"

**Objetivo:** a infraestrutura que os 3 pilares usam, feita uma vez.

| Peça | O que é |
|---|---|
| **Bateria de Sinal** (no `ImplantData`) | reserva de energia do jogador para os pilares (ex.: 0–10.000 "Sinal"). Recarrega perto de um **Roteador/Antena** da rede (sem fio) ou num **Carregador de Sinal** (bloco). Mostrada no Visor Óptico/HUD. |
| **`PillarAbility`** | interface comum: custo em Sinal, recarga, alcance (× calibração), checagem de chip ativo. |
| **Teclas** | 1 tecla "Pilar" (abre roda de modos do pilar ativo) + 1 tecla "Usar". Configurável. Sem spam: tudo tem recarga. |
| **Pacotes** | `PillarActionPacket` (cliente → servidor), servidor valida chip, Sinal, alcance e limites antes de agir. |
| **Rede** | `DataNetwork` (já com cache) responde VRAM/RAM/CPU do cluster ao qual o jogador está "conectado" (último Data-Center no alcance do Link Neural/roteador). Sem rede: limites mínimos. |
| **HUD** | barra de Sinal + modo ativo + recarga, no estilo da Era 3. |

**Pronto quando:** chip de pilar instalado mostra a barra de Sinal, ela recarrega perto do roteador e a tecla abre
a roda (ainda vazia).

---

## 2. Pilar 1 — FOTÔNICA (Luz Sólida)

> "Captura de luz em prismas giratórios; tecer estruturas físicas de luz (pontes, esteiras, escudos, gaiolas,
> armas geométricas)."

### 2.1 Mecânica central
- **Luz é recurso.** Prismas giratórios captam luz (sol, lâmpadas, lava) e a guardam como **Fótons** num cristal.
- **Tecer = projetar uma forma.** O jogador escolhe uma **forma** (ponte, rampa, parede/escudo, esteira, gaiola) e o
  tamanho; a forma vira **blocos de Luz Sólida** temporários (bloco próprio, translúcido violeta/dourado, emissivo),
  que duram X segundos ou enquanto houver Fótons.
- **GPU define o tamanho máximo** (sem rede: 5 blocos; 16 GB: 16; 64 GB: 32; 256 GB+: 64) e quantas estruturas
  ativas ao mesmo tempo. A **biblioteca de simulação (Fase 1)** vira catálogo de formas: qualquer `.nbt` pequeno pode
  ser tecido em luz (pontes, escadas, plataformas prontas).

### 2.2 Fábrica (automação)
| Bloco | Função |
|---|---|
| **Prisma Giratório** | capta luz do céu/blocos de luz em volta; gira mais rápido com mais luz; gera Fótons. |
| **Condensador Fotônico** | guarda Fótons (tanque de luz), entrega por **Fibra Óptica** (que já existe — ganha uso real). |
| **Tear de Luz** | projeta estruturas de luz **permanentes enquanto alimentadas**: pontes que acendem com redstone, **esteiras de luz** que movem itens/mobs, **gaiolas** para farms (prende mobs sem blocos), **paredes-escudo** da base. Configurado escolhendo uma simulação. |
| **Lente de Foco** | concentra Fótons num feixe que **aquece** máquinas (alternativa limpa de calor para Forno de Indução/Peltier). |

### 2.3 Chip (campo)
- **Manopla Prismática** (ferramenta) + Chip Fotônico: tece formas pequenas na hora (ponte sobre abismo, parede para
  bloquear, plataforma para escalar) gastando Sinal + Fótons do cristal da manopla.
- **Escudo de Luz:** domo geométrico que absorve projéteis por alguns segundos (custa por impacto, quebra ao esgotar).
- **"Armas geométricas":** não é "raio": são **lâminas/prismas de luz** que existem como estrutura (ex.: espinhos de
  luz que sobem do chão numa área, cerca cortante). Dano por contato, gasto alto, recarga longa.

### 2.4 Fatias (cada uma compila e testa)
1. Bloco Luz Sólida (temporário, sem drop, some sozinho) + item Cristal de Fótons.
2. Prisma Giratório + Condensador + transporte por Fibra (com animação, som, partícula dourada).
3. Tear de Luz (forma a partir de simulação, liga/desliga por redstone, limite por GPU).
4. Esteira e gaiola de luz (movimento de itens/mobs).
5. Manopla Prismática + Chip: tecer formas no campo, escudo, espinhos de luz.
6. Lente de Foco (calor para máquinas). 7. Arte, sons, JEI, guia, receitas, conquistas, roteiro de teste.

**Pronto quando:** um Tear alimentado por prismas mantém uma ponte de luz na base (automação) **e** o jogador com
chip tece uma ponte no campo (equipamento).

---

## 3. Pilar 2 — ACÚSTICA & CIMÁTICA (Frequências)

> "Diapasões, sinos de cristal e frequências. Fábrica: debulhar plantações, estilhaçar minérios, moldar blocos.
> Campo/combate: escanear frequência de blocos/mobs, soltar minérios da pedra, ondas geométricas e contra-frequência."

### 3.1 Mecânica central
- **Todo material tem uma frequência** (tabela data-driven: pedra, cada minério, madeira, plantas, cada mob).
- **Afinação:** o jogador/máquina escolhe a frequência (mini-jogo de afinação na tela, com padrão cimático
  desenhado — figuras de Chladni geradas pela frequência). Acertar a frequência = efeito forte e seletivo; errar =
  efeito fraco ou em tudo.
- **CPU** do cluster melhora a precisão (janela de acerto maior); **calibração** do chip aumenta alcance.

### 3.2 Fábrica
| Bloco | Função |
|---|---|
| **Diapasão de Cristal** (cristal piezo da base!) | gerador de frequência; liga em sinos. |
| **Sino Debulhador** | colheita por ressonância: só a frequência da planta madura → colhe sem quebrar as verdes. |
| **Martelo Ressonante** | estilhaça minério em **pó** (2x rendimento, alimenta o Forno) — o "triturador" que a Era 1 nunca teve. |
| **Câmara Cimática** | molda blocos: areia → padrões de vidro, pedra → formas decorativas (blocos novos com padrões de Chladni). |

### 3.3 Chip (campo)
- **Diapasão Portátil** + Chip Cimático:
  - **Escanear:** pulso que revela minérios da frequência escolhida através da pedra (contorno por alguns segundos).
  - **Soltar minério:** ressonância que faz o minério "cair" da parede (mineração seletiva, sem quebrar a pedra em volta).
  - **Onda geométrica:** anel de som que empurra/atordoa mobs da frequência sintonizada (não é dano genérico: só
    funciona bem no mob certo).
  - **Contra-frequência:** anula ataques de mobs com som (ex.: Warden, creeper que explodiria) por alguns segundos.

### 3.4 Fatias
1. Tabela de frequências (JSON) + item Diapasão + tela de afinação com padrão cimático.
2. Escanear e soltar minério (chip). 3. Diapasão de Cristal + Sino Debulhador.
4. Martelo Ressonante (+ receitas de pó no Forno). 5. Câmara Cimática + blocos com padrões.
6. Onda geométrica e contra-frequência. 7. Arte, sons (aqui o som É o sistema), JEI, guia, conquistas.

**Pronto quando:** um Sino colhe só o trigo maduro da farm (automação) **e** o jogador escaneia e solta minério com o
diapasão (equipamento).

---

## 4. Pilar 3 — BOBINAS DE ECO & MEMÓRIA

> "Discos de cristal que gravam e reproduzem ações/momentos físicos (ecos translúcidos operando farms; carretel
> pessoal para repetir combos ou guardar impactos)."

### 4.1 Mecânica central
- **Evolução natural do Disco de Rotina (Fase 2):** em vez do braço repetir, um **Eco** (figura translúcida do jogador)
  repete a gravação no mundo: andar, abrir baús, plantar, colher, usar itens.
- **RAM do cluster = quantos Ecos rodam ao mesmo tempo** (DOCUMENTO_MESTRE §3). **CPU** = fidelidade (Ecos com CPU
  baixa erram de vez em quando).
- **Momentos físicos:** além de ações, um Eco pode guardar **impulsos** (a força de uma queda, de um golpe, de uma
  explosão) para liberar depois.

### 4.2 Fábrica
| Bloco | Função |
|---|---|
| **Gravador de Eco** | grava o jogador numa área (até N segundos) num **Disco de Cristal**. |
| **Bobina de Eco** | reproduz o disco: o Eco (entidade leve, sem IA própria, segue a gravação) opera farms em loop. Sem rede/RAM: não toca. |
| **Banco de Memória** | guarda discos e mostra no Terminal (`Meus_Projetos/` vira também "Minhas Memórias"). |

### 4.3 Chip (campo)
- **Carretel Pessoal** + Chip de Eco:
  - **Gravar e repetir um combo:** grava 3–5 s de ações e um Eco seu repete ao lado (ajuda real, mas é você mesmo).
  - **Guardar impacto:** absorve o próximo impacto forte (queda/golpe) e guarda; depois libera como empurrão na
    direção que você olha (defesa + mobilidade com custo, não é dash grátis).
  - **Marco de memória:** grava um "momento" (posição + estado do inventário rápido) e volta a ele uma vez (custo alto).

### 4.4 Fatias
1. Formato de gravação (passos + posições, compacto) + Gravador de Eco + Disco de Cristal.
2. Entidade Eco (render translúcido violeta, sem colisão) + Bobina reproduzindo movimento.
3. Eco executando ações (abrir baú, plantar, colher, usar item) — reaproveita `RoutineRecorder`.
4. Limite por RAM/CPU do cluster + Banco de Memória + Terminal.
5. Carretel Pessoal: repetir combo, guardar impacto, marco. 6. Arte, sons, JEI, guia, conquistas.

**Pronto quando:** um Eco gravado opera sozinho uma farm (automação) **e** o jogador guarda um impacto e libera
com o carretel (equipamento).

---

## 5. Integração e fechamento da Fase 5
- **Sinergias:** luz alimenta sinos (prisma → diapasão); Ecos podem tecer luz e tocar diapasões (combos de fábrica).
- **Guia/Manual:** um capítulo por pilar (livro que já existe) + simulações em `Cirurgias_e_Poderes/` na biblioteca.
- **Balanceamento:** tabela única de custos (Sinal, Fótons, FE, recargas) em um arquivo de config (item 6 do
  relatório geral: o mod ainda não tem config).
- **Roteiro de teste** por pilar em `docs/ROTEIRO_TESTE.md`.

## 6. Tamanho e ordem
| Etapa | Tamanho | Depende de |
|---|---|---|
| 0. Base comum (Sinal, teclas, pacotes, HUD) | pequena | Fase 4 (chips, calibração) ✔ |
| 1. Fotônica | grande | Base comum, Fase 1 (simulações) ✔, GPU (Fase 3, item 3 do plano) |
| 2. Acústica & Cimática | grande | Base comum, cristal piezo ✔ |
| 3. Bobinas de Eco | grande (a mais complexa) | Base comum, Disco de Rotina ✔, RAM (Fase 3, item 2 do plano) |

**Recomendação:** fazer antes os itens 2 e 3 do `PLANO_FASE3_MELHORIAS.md` (RAM e GPU ligados à rede), porque
Fotônica e Ecos dependem deles. Cada pilar ~7 fatias; uma fatia por sessão de trabalho, sempre compilando.

## 7. Riscos e como evitar
| Risco | Prevenção |
|---|---|
| Virar "poder genérico" | cada habilidade precisa de recurso da base (Fótons, frequência certa, disco gravado) e regra própria |
| Lag com estruturas de luz/ecos | limites por GPU/RAM, blocos temporários simples, ecos sem IA (só seguem a gravação) |
| Duplicação/exploit (ecos, luz) | luz não dropa nada; ecos não criam itens, só movem os que existem; tudo validado no servidor |
| Escopo explodir | uma fatia por vez, critério de pronto do documento em cada pilar |
