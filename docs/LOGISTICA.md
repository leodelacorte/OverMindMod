# Logística

**Programado (compila e passa nos testes; falta jogar):** divisor, filtro, elevador, ponte, prensa e serra de esteira
(`core/logistics/Logistics*.java`). O elevador não tem limite de altura. **Falta:** braço de esteira, páginas no guia e a IA
gerente contar as estações.

Imagem: `logistica.png`. É um esboço das formas, não o visual final.

**Já existe:** esteira com 4 pilhas por bloco, curvas, junção de linhas pela lateral, entrada e saída em máquinas e baús.

| Peça | O que faz | Regra proposta |
|---|---|---|
| Divisor | reparte uma linha em até 3 | alterna frente, esquerda e direita; pula saída cheia |
| Filtro | separa um item | até 5 itens-modelo; marcado vai para o lado, o resto segue |
| Elevador | sobe ou desce | 2 a 8 blocos, mesma velocidade da esteira |
| Ponte | cruza duas linhas | vão de 1 a 4 blocos |
| Prensa de esteira | faz chapa no item que passa | receitas do Martelo |
| Serra de esteira | corta | receitas de corte que o mod já tiver |
| Braço de esteira | põe uma peça sobre a base | receitas simples de montagem |

Energia: só FE, puxada da própria esteira. As estações param o item por 1 s, trabalham à vista e soltam.

Máquina grande = muito volume, sem mostrar cada peça. Estação de esteira = menor, barata e visível.

## Ordem para programar
1. Divisor e filtro (com testes).
2. Prensa de esteira (o maior efeito visual).
3. Elevador e ponte.
4. Serra e braço.

## A decidir
1. A estação **para** o item (mais bonito) ou processa **andando** (mais rápido)? Proposta: para.
2. Elevador **vertical** ou **rampa** inclinada? Proposta: vertical.
3. Divisor com **prioridade** configurável? Proposta: só alternar, na primeira versão.
