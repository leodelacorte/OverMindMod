# Plano secundário — melhorias da Fase 3 (Data-Center & IA)

> **CONCLUÍDO em 2026-12-20 (os 7 itens).** O texto abaixo é o plano original.
>
> Criado em 2026-12-19. A Fase 3 está funcional (racks modulares, rede, terminal, versões da IA, PC/OS), mas o
> Documento Mestre promete que **o hardware muda o comportamento das máquinas e da IA**, e isso ainda está pela
> metade. Este plano é secundário: entra entre as fases principais, um item por vez, cada um compilando.

## Diagnóstico (conferido no código)
| Promessa do Documento Mestre | Situação |
|---|---|
| RAM = quantidade de rotinas/braços rodando ao mesmo tempo | **não existe** (o braço não consulta a rede) |
| GPU = tamanho das projeções de Luz Sólida / hologramas | **não existe** (o Projetor não consulta a rede) |
| Refrigeração = evita superaquecimento e libera Overclock temporário | aquecimento existe; **overclock não** |
| Disco (HD/SSD) = espaço para projetos e `Meus_Projetos/` | **não existe** (Scanner grava 1 projeto fixo, fora da biblioteca) |
| CPU = velocidade das máquinas, personalidade e precisão da IA | versões da IA usam CPU; **máquinas não aceleram** |
| Calculador de rede em tempo real sem pesar | `DataNetwork.scan` é chamado em 11 pontos, a cada segundo, varrendo até 4096 nós |

## Itens (ordem sugerida)
1. **Cache do cluster (desempenho).** Guardar o `Cluster` por rede e só refazer a busca quando um cabo/bloco de
   rede for colocado ou quebrado (mesmo esquema do `EnergyCableNetwork`). Ganho direto em bases grandes.
2. **Braços ligados à rede (RAM).** Um Braço Mecânico encostado/ligado por cabo a um cluster ganha "licença" de
   rotina; cada 16 GB de RAM livre = 1 braço com Disco de Rotina ativo. Sem rede, o braço continua funcionando só
   com a Chave Inglesa (A→B). Mostrar no Terminal: "Rotinas: 3/5".
3. **Projetor ligado à rede (GPU).** Tamanho máximo da simulação projetada pela VRAM do cluster
   (sem rede: até 9x9x9; 16 GB: 16³; 64 GB: 32³; 256 GB+: 64³). Mensagem clara quando passar do limite.
4. **`Meus_Projetos/` no disco (HD/SSD).** O Scanner de Blueprint passa a salvar a estrutura escaneada como
   simulação de verdade, no mundo (SavedData), listada em `Meus_Projetos/` na Biblioteca. Capacidade = soma dos
   discos do cluster (ex.: 500 GB = 2 projetos, 50 TB = 64). Sem rede: não salva.
5. **Overclock pela refrigeração.** Botão no Terminal (v3+): por 60 s as máquinas ligadas à rede trabalham +50%
   e os racks esquentam x2; só libera se houver Unidade de Resfriamento ativa e temperatura < 60 °C.
6. **CPU acelera máquinas da rede.** Torno, Corte, Forno ligados ao cluster: +1% de velocidade por ponto de CPU
   (teto +40%). Dá motivo real para trocar a CPU.
7. **Painel "Hardware → efeito" no Terminal.** Uma aba que mostra o que cada peça está liberando agora
   (RAM → rotinas, VRAM → holograma, disco → projetos, CPU → velocidade, refrigeração → overclock), para o
   jogador entender por que vale montar o rack.

## Critério de pronto (igual ao documento)
"Tirar RAM ou cooler do rack altera na hora o comportamento da IA e das máquinas": remover RAM pausa braços
excedentes; remover cooler encerra o overclock; remover GPU encolhe o holograma; remover disco esconde projetos.
