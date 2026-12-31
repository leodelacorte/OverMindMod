# Fábrica que pensa: plano

> Pedido do usuário (2026-12-31): não copiar o Create. Quem aprende é a **IA ligada na fábrica**, não cada braço:
> quanto mais ela faz do mesmo item, melhor e mais rápido trabalham **todas** as máquinas ligadas a ela.
> Estado: **etapa 1 pronta** (Cérebro, prática por item, bônus e luz roxa nos Braços Robóticos). O resto é plano e
> desenho (`tools/fabrica/ia_tek.py`). Código: `factory/FactoryBrainBlockEntity`. Os números são ponto de partida.
> Tudo é código local em Java, com regras e contas: sem internet, sem IA externa, custo zero. Energia só em FE.

## Blocos
| Bloco | Papel |
|---|---|
| **Cérebro da Fábrica** (`factory_brain`) | Guarda a experiência, recebe pedidos e comanda as máquinas ligadas |
| **Olho da Linha** (`line_eye`) | Fica sobre a esteira, lê a nota da peça e tira da linha a que ficou abaixo da mínima |
| **Conector Neural** (`factory_link`; `neural_link` já é o implante) | Plaquinha que liga uma máquina ao Cérebro. Braços e esteiras no alcance de 32 blocos ligam sozinhos |

Luz: máquina comandada pela IA acende **roxa**; sozinha, continua gelo; problema continua vermelho; parada, apagada.

## 1. A IA aprende por item
Cada item tem sua experiência no Cérebro. Cada fabricação de uma máquina ligada soma 1 vez.

| Nível | Vezes feito | Velocidade | FE por item | Chance de A / S |
|---|---|---|---|---|
| Novo | 0 | 1,0x | 100% | 5% / 0% |
| Conhecido | 20 | 1,15x | 95% | 15% / 1% |
| Treinado | 100 | 1,35x | 90% | 30% / 3% |
| Experiente | 500 | 1,6x | 80% | 45% / 8% |
| Mestre | 2.000 | 2,0x | 70% | 60% / 15% |

- Item parecido ajuda: a etapa ou receita que vem antes ou depois na linha ganha 25% da experiência.
- Nunca esquece. Cérebro sem energia só perde o bônus; quebrado, o item guarda tudo.
- Memória ativa: 3 itens sozinho, até 12. Ligado ao Data Center: +1 item a cada 32 GB de RAM; +25% de aprendizado a cada
  64 GB de vídeo, até o dobro. Item sem uso por 1 minuto libera a vaga (a prática fica guardada).
- Conta por fabricação, não por unidade: receita que rende 16 vale 1 vez.
- O bônus soma com as melhorias que o braço já tem (não tira nada de quem já investiu). Dois Cérebros não somam.
- Contra abuso: só conta item fabricado de verdade. Filtrar ou passar item em círculo não ensina.

## 2. Qualidade
- Notas C, B, A, S. **C funciona como hoje**; as outras são bônus. Nunca há peça inútil.
- Só em peça que tem desempenho: hardware, partes de androide, armas e baterias. Matéria-prima, bloco e comida não têm nota.
- Bônus: B +5%, A +12%, S +25% no atributo principal da peça.
- No máximo quatro pilhas por item (uma por nota). Receitas aceitam qualquer nota.
- Feito à mão sai B: a fábrica nova começa um pouco pior que a mão e ultrapassa com a prática.

## 3. Olho da Linha
- Marca a nota mínima no painel. A peça abaixo dela vai para o lado do empurrador.
- Peça tirada pode voltar para o reciclador ou seguir para outro baú.
- Cada peça lida ensina a IA em dobro: linha com Olho aprende mais rápido.

## 4. Pedidos e gargalo
- O PC já entende "faz 50 motores" e divide entre os braços (`FactoryOrders`). O Cérebro passa a ser quem recebe.
- Novo: "mantém 200 chips" (liga e desliga sozinho), "o que ela sabe fazer" e "qual máquina está travando a linha".

## Ordem de construção
1. Cérebro + experiência por item + bônus nos braços e na luz roxa.
2. Conector Neural nas outras máquinas e pedidos pelo Cérebro.
3. Qualidade nas peças de hardware e Olho da Linha.
4. Tela do Cérebro, etapa no guia do jogo e testes automáticos de cada regra.

## Depois (ideias aprovadas em conversa, ainda sem plano)
Gêmeo Holográfico, desgaste e manutenção, Impressora Atômica, Sala Limpa, Linha de Androides, Levitador,
braço com seringa, Câmara de Plasma e cápsula magnética.
