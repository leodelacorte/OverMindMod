# Farm modular de plantação (desenho, nada programado)

Objetivo: o jogador monta a fazenda, vê cada etapa acontecer e melhora as escolhas. A IA mede e sugere.
Todos os números abaixo são **proposta**, para ajustar jogando. Esquema: `docs/farm_modular.png`.

## A ideia
Um **pórtico** anda por cima da plantação em um trilho. Ele carrega **cabeças** que o jogador escolhe e põe em ordem.
A Ceifadeira atual continua como a versão simples do começo (7x7, faz tudo sozinha, não rega nem escolhe nada).

## Peças
| Peça | O que faz | Energia (FE) | Receita (itens que já existem) |
|---|---|---|---|
| Estação do Trilho | motor, painel, liga na rede; é o bloco mestre | 20/t andando | 2 eixos de precisão, 4 anéis de rolamento, 2 chapas de aço, 1 matriz de circuito |
| Trilho Agrícola (x4) | define o comprimento, até 16 casas | 0 | 3 chapas de ferro, 2 pinos de contato |
| Viga do Carro | define a largura: 3, 5 ou 7 (1 viga a cada 2 casas) | 0 | 2 vigas finas, 1 parafuso micrométrico |
| Cabeça Lâmina | colhe só o que está maduro | 40 por planta | 2 chapas de aço, 1 eixo de alta resistência |
| Cabeça Plantadora | replanta com a semente do Silo | 20 por semente | 2 chapas de cobre, 2 pinos de contato |
| Cabeça Aspersora | rega e dá chance extra de crescer | 10 por casa + água | 3 chapas de cobre, 1 tubo de fluido |
| Cabeça Coletora | puxa o que caiu para a Tremonha | 10/t ligada | 2 chapas de ferro, 1 funil |
| Silo de Sementes | guarda sementes; uma cultura por fileira | 0 | baú + 4 chapas de latão |
| Tremonha de Saída | entrega para esteira, tubo ou baú | 0 | funil + 2 chapas de ferro |

## Escolhas do jogador (o que falta hoje)
1. **Quantas cabeças:** o carro leva 2. Com a Estação Mk2, 3. Não cabem as 4, então é preciso escolher ou usar dois carros.
2. **Ordem:** Lâmina antes da Plantadora replanta na mesma passada; ao contrário, o buraco espera a próxima.
3. **Formato:** comprida e estreita volta rápido; larga cobre mais e gasta mais por passada.
4. **Água:** tanque ou cano até a Estação. Sem água, o Aspersor para.
5. **Culturas:** fileiras diferentes, com o Silo separando as sementes.

## Vários jeitos de montar
| Montagem | Cabeças | Serve para |
|---|---|---|
| Básica | Lâmina + Plantadora (os itens caem no chão e um funil recolhe) | começo, pouca energia |
| Limpa | Lâmina + Coletora (plantio à mão ou por outro carro) | cana, melancia, abóbora |
| Turbo (ciclo completo) | carro 1: Aspersora + Lâmina; carro 2: Coletora + Plantadora | produção alta, gasta mais água e FE |

## O que se vê
- O carro anda, para sobre a planta madura, a lâmina gira, o item sobe até a Tremonha.
- A Plantadora bate no chão e o broto aparece. O Aspersor solta gotas e a terra escurece.
- Luz na Estação: verde produzindo, âmbar esperando crescer, vermelha parada (e o motivo no painel).

## A IA na farm (usa o Terminal e a rede que já existem)
| Versão | O que faz |
|---|---|
| v1 | lista as farms e diz quais pararam |
| v2 | mede itens por minuto de cada uma |
| v3 | diz o gargalo: "falta água", "o carro volta tarde demais", "semente acabou" |
| v4 | recebe "quero 30 trigos por minuto", calcula quantas casas e carros faltam e projeta a ampliação |

Ela nunca cria item nem semente, e só constrói com aprovação e com os materiais do jogador.

## Regras técnicas
- Só trabalha em chunk carregado; respeita `core/machine/Protection`.
- A Estação herda de `core/machine/UtilityMachine` (energia, módulos, redstone, motivo de parada).
- Só o carro é desenhado por BlockEntityRenderer; o trilho é bloco comum (bom para o FPS).
- Um bloco mestre por trilho processa uma casa por vez: custo de servidor parecido com o da Ceifadeira.

## Etapas (cada uma termina compilando)
1. Estação, trilho e carro andando (sem colher).
2. Lâmina e Plantadora + testes automáticos.
3. Coletora, Silo e Tremonha.
4. Aspersora e água.
5. Visual e sons.
6. Medição e IA.

## Decidido (2026-12-29)
- O carro anda **por cima**, como um pórtico.
- A farm modular é uma **etapa nova** no Diário; a Ceifadeira continua.

## Situação (fase B)
Escrita **sem compilar nem rodar**. Diferenças do desenho: cabeças (2), silo (7 slots, um por fileira) e saída (9) ficam **dentro da Estação**;
o trilho é uma linha só, à frente dela, e a plantação fica à direita (largura 3, +2 por Viga, até 7); a água é um bloco encostado na Estação (lado ou baixo).
Ficou de fora: Estação Mk2 (3 cabeças), dois carros no mesmo trilho (o ciclo completo pede duas fazendas) e a meta de produção da IA v4.
