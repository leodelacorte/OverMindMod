# Colônia de robôs-formiga

![modelos](colonia.png)

A IA é a rainha; as formigas fazem a fábrica.

## Programado (compila e passa no teste; falta jogar)
- **Formigueiro:** recebe FE, 6 vagas (até 16), atende bancadas e baús num raio de 8. Sem energia, as formigas param.
- **Carregadora:** abastece as bancadas e guarda o que ficou pronto (no baú que já tem o item; senão, no primeiro com espaço).
- **Montadora:** trabalha numa bancada pronta.
- **Bancada das Montadoras:** a etapa é escolhida clicando com a peça de encaixe.
- **Motor de Acionamento:** chapa de aço + 2 bobinas; + eixo; + 2 rolamentos (`colony/LineRecipes.java`).

- **Rainha (PC):** "faz 10 motores" (ela distribui as etapas pelas bancadas e diz o que falta), "colônia", "cancela os motores",
  "cria 2 formigas carregadoras" (cada uma custa 1 motor). Motor clicado no Formigueiro = +1 vaga (6 a 16).

- **Trilhas de luz:** cada passo deixa rastro (partículas ciano); trilha batida anda até 60% mais rápido e apaga se ninguém usa.
- **Produtos:** Motor de Acionamento; Módulo de Velocidade, Eficiência e Alcance (via Placa de Controle: chapa de latão + 2
  circuitos, depois + açúcar, ametista ou pérola).

## Falta
Data center limitando a colônia, chip mudando o
temperamento, mineradora e zeladora, câmara para produtos especiais, guia do jogo.
