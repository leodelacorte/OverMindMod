# Cadeias longas e produção em massa (proposta, ainda não programada)

Os números são um primeiro chute, para ajustar jogando. Itens marcados com * são novos.

## O problema
Quase toda receita tem um ou dois passos, e nada pede milhares de peças. Sem consumo, fábrica grande não tem motivo.

## Três cadeias
Cada uma usa o que já existe e termina num **componente**, gasto pelas obras.

### 1. Estrutura -> Viga Mestra*
minério -> pó (Triturador) -> lingote de aço-carbono (fornos e Indução) -> chapa de aço (Prensa) -> chapa de revestimento -> **Viga Mestra** (Montadora: chapas de revestimento + chapa de titânio)

### 2. Eletrônica -> Módulo Lógico*
silício -> wafer (Corte a Arco) -> circuito (die) -> **Módulo Lógico** (Montadora: die + fio de cobre* + chapa de latão)

### 3. Força -> Grupo Motor*
zinco + cobre -> latão (Indução) -> chapa de latão -> eixo (Torno) -> **Grupo Motor** (Montadora: eixo + bobina + graxa)

## Subprodutos que viram linha
| Sobra | Vira |
|---|---|
| limalha do Torno | volta como pó metálico |
| escória* da Indução | brita para concreto técnico* |
| pó de vidro | vidro borossilicato |

## O que consome milhares

### Canteiro de Obras*
Um bloco que recebe peças por esteira. A obra sobe em etapas visíveis e, pronta, dá um prêmio permanente para a base.

| Obra | Vigas | Módulos | Motores | Prêmio |
|---|---|---|---|---|
| Torre de Sinal | 200 | 100 | - | IA enxerga mais longe |
| Hangar de Drones | 500 | 200 | 200 | mais drones de uma vez |
| Reator Monumento | 2000 | 1000 | 1000 | geração extra de FE |

Uma Viga deve custar cerca de 8 chapas. O Reator Monumento pede 16 000 chapas: 100 minutos de uma Prensa Industrial.

### Contratos*
Pedidos gerados por regras locais em Java (sem internet): "1 000 chapas de latão em 30 minutos". Entrega por esteira; paga itens raros e desbloqueios. É separado do mercado, que é entre jogadores.

### Melhorias de máquina grande*
Cada nível (I, II, III) gasta componentes e aumenta o lote: 16 -> 32 -> 64.

## Regras de equilíbrio
- Nada disso trava o que já existe: é conteúdo extra de fim de jogo.
- Cada etapa nova precisa ter máquina que automatize.
- A IA gerente deve saber calcular as cadeias novas.

## Ordem para programar
1. Os três componentes e o Canteiro com a primeira obra.
2. Contratos.
3. Subprodutos.
4. Níveis das máquinas grandes.

## A decidir
1. O prêmio da obra é **vantagem** para a base ou só **decoração**? Proposta: vantagem.
2. Contratos com **prazo**? Proposta: sem punição; o prazo só dá bônus.
