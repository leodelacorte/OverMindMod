# Documento Mestre do Mod (especificação completa)

> Fonte: escopo definido pelo usuário. Plataforma efetiva do projeto: **Forge 1.20.1 / Java 17** (decisão do usuário; o documento original citava NeoForge 1.21.1).

## 1. Identidade e Regras de Ouro
- **Plataforma alvo:** Minecraft Java Edition 1.20.1 (Forge 47.x, Java 17).
- **Filosofia:** engenheiro pé no chão (o jogador não vira um deus/entidade). O mod precisa ter alma e valorizar o cotidiano do Minecraft (farms, oficina, automação, construção).
- **Padrão visual:** acabamento limpo, vibrante e geométrico (zero "caixas cinzas" estáticas). Máquinas animadas, peças móveis, feixes de luz e efeitos visuais polidos. Ver `ESTILO_VISUAL.md`.
- **Regra de poderes:** proibido poderes genéricos (sem dash, bola de fogo, raio laser comum ou botão de mudar gravidade). Os poderes são sistemas profundos baseados em **Ondas e Sinais**, entrelaçados com a tecnologia da base.
- **Liberdade de sandbox:** a base não é uma coleira punitiva. O Data-Center processa, projeta e realiza cirurgias, mas o jogador tem autonomia para explorar longe.

## 2. Linha de progressão (3 grandes eras)
| Fase | Foco principal | O que o jogador faz |
|---|---|---|
| 1. Engenharia Mecânica | Oficina, automação básica e cotidiano | Constrói máquinas mecânicas/automáticas, braços mecânicos, processamento inicial e farms comuns. |
| 2. Data-Center & IA | Hardware modular, IA nativa e simulação 3D | Monta racks com peças de PC, dá vida à IA, usa o sistema de pastas/simulações 3D e treina a IA por demonstração para operar os braços mecânicos. |
| 3. Cirurgia por IA & Poderes | Implantes cirúrgicos e os 3 Pilares de Onda | Constrói a Câmara Cirúrgica operada pela própria IA para instalar chips avançados, liberando Fotônica, Acústica/Cimática e Bobinas de Eco. |

## 3. O Data-Center e o hardware modular
Cada componente físico instalado nos racks tem impacto direto no gameplay:
- **Placa-Mãe (chassi):** define slots disponíveis e largura de banda entre racks.
- **Processador (CPU):** velocidade das máquinas, inteligência/personalidade da IA e precisão necessária para cirurgias avançadas.
- **Memória RAM:** quantidade de rotinas de automação e Ecos rodando simultaneamente.
- **Placa de vídeo (GPU):** tamanho e complexidade das projeções de Luz Sólida (hologramas no mundo e estruturas de combate).
- **Armazenamento (HDs/SSDs):** espaço para desbloquear/armazenar pastas de projetos (.nbt) e salvar construções do jogador (`Meus_Projetos/`).
- **Refrigeração:** evita superaquecimento sob carga pesada e libera modo Overclock temporário.

## 4. IA contextual nativa + sistema de simulação 3D
- **100% grátis e leve (zero lag):** sem API paga. Reconhecimento de intenção/palavras-chave em arquivos JSON (com tolerância a erros de digitação) + leitura real do estado dos blocos do Data-Center. (Opcional futuro: ponte para micro-LLM local via Ollama.)
- **Evolução por hardware:** CPU fraca = respostas curtas estilo terminal; CPU avançada = parceira tática com personalidade.
- **Interface de pastas (estilo sistema operacional):** `Farms/` (Ferro, Ouro, Villager...), `Maquinas_do_Mod/` (Braço Mecânico, Data-Center, Câmara Cirúrgica), `Cirurgias_e_Poderes/` (chips e módulos), `Meus_Projetos/` (construções escaneadas pelo jogador).
- **Motor de simulação 3D (padrão único estilo Ponder):** todo projeto que exige construção lê um `.nbt` (Structure Block) + `.json` e oferece:
  - **Janela 3D interativa:** passo a passo camada por camada, câmera livre, pausa e lista automática de materiais.
  - **Projeção holográfica no mundo:** desenha o holograma em Luz Sólida no terreno indicando blocos faltando/errados.
  - **Execução automática (endgame):** a IA usa braços mecânicos/drones conectados para construir a simulação sozinha.

## 5. Treinamento por demonstração e cirurgia por IA
- **Treinamento:** em vez de programar código, o jogador grava a si mesmo fazendo uma atividade e mostra para a IA; ela replica a tarefa usando os braços mecânicos e máquinas com acesso liberado.
- **Cirurgia por IA:** o jogador entra numa Câmara Cirúrgica multibloco. A própria IA controla os braços de precisão para implantar os chips. Chips mais fortes exigem mais CPU e refrigeração no Data-Center para garantir precisão.

## 6. Os 3 pilares de poderes (ondas e sinais)
- **Fotônica (Luz Sólida):** captura de luz em prismas giratórios; tecer estruturas físicas de luz (pontes, esteiras, escudos, gaiolas, armas geométricas).
- **Acústica & Cimática:** diapasões, sinos de cristal e frequências. Na fábrica: debulhar plantações, estilhaçar minérios, moldar blocos. No campo/combate: escanear frequência de blocos/mobs, soltar minérios da pedra, ondas geométricas e contra-frequência.
- **Bobinas de Eco & Memória:** discos de cristal que gravam e reproduzem ações/momentos físicos (ecos translúcidos operando farms; carretel pessoal para repetir combos ou guardar impactos).

---

# Roadmap de execução (fases modulares, cada uma termina com o jogo compilando e testável)

Regra: nunca pedir tudo de uma vez. Cada fase é uma fatia vertical.

**Fase 0 — Fundação.** Repositório Forge 1.20.1 com Gradle compilando limpo; `ARCHITECTURE.md` com pacotes `core/`, `machines/`, `datacenter/`, `ai/`, `simulation/`, `surgery/`, `powers/`. *Conclusão:* `./gradlew runClient` abre o jogo sem erros com 1 aba criativa vazia.

**Fase 1 — Motor de simulação 3D e pastas da IA (prioridade alta, diferencial).** Leitor `.nbt` + `.json` em `data/<modid>/simulations/<pasta>/`; GUI do Terminal com árvore de pastas e busca tolerante a erros (Levenshtein); janela de simulação 3D (câmera rotacionável, slider de camadas Y, lista de materiais); projetor holográfico no mundo (translúcido em Luz Sólida + verificação de blocos). *Conclusão:* um `ferro.nbt` + `ferro.json` em `Farms/` aparece no terminal, roda a simulação 3D e projeta o holograma.

**Fase 2 — Engenharia mecânica base.** Primeira fonte de energia/movimento e 2 máquinas utilitárias animadas; braço mecânico com animação fluida (pegar de A, colocar em B, interagir com blocos); gravação de demonstração v1 num "Disco de Rotina". *Conclusão:* um braço executa uma rotina gravada numa farm simples.

**Fase 3 — Data-Center modular e IA viva.** Rack de servidor (multibloco conectável) com inventário tipado (placa-mãe, CPU, RAM, GPU, HD, cooler); calculador de rede (CPU, RAM, GPU, calor, energia em tempo real); terminal da IA conectado ao Data-Center (respostas contextuais, personalidade por CPU, limite de braços/rotinas pela RAM, tamanho do holograma pela GPU). *Conclusão:* tirar RAM ou cooler do rack altera na hora o comportamento da IA e das máquinas.

**Fase 4 — Câmara cirúrgica e chips.** Dados de jogador (capabilities em 1.20.1) para os chips implantados, com sincronização cliente-servidor; câmara cirúrgica multibloco conectada ao Data-Center; animação de cirurgia pela IA com checagem mínima de CPU/refrigeração. *Conclusão:* entrar na câmara com o Data-Center ligado instala um chip de teste que persiste após reiniciar o mundo.

**Fase 5 — Os 3 pilares de poderes** (um por vez): Fotônica → Acústica & Cimática → Bobinas de Eco. *Conclusão:* cada pilar funciona na automação da base e no equipamento/chip do jogador.

**Fase 6 — Polimento visual e endgame.** Shaders/partículas geométricas, construção automática pela IA (braços/drones), biblioteca inicial de `.nbt` de farms clássicas e máquinas do mod.
