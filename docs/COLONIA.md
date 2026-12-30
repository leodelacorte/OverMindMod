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

## Forja, peso e tamanhos
Peso da formiga = tamanho (1, 3, 8) × material; carga = peso × força (cobre 4, ferro 5, latão 4, aço 7, titânio 10). Latão monta
50% mais rápido; pesada anda menos e gasta mais FE. Olhos: ciano trabalhando, amarelo esperando, vermelho sem energia.
Pesos dos itens em `colony/Weights.java`. Item pesado demais para uma: carregadoras paradas se juntam (até 4) e levam juntas.

## Rainha e ovos
A rainha fica em cima do Formigueiro e olha quem chega. "cria formiga" faz ela pôr um ovo (1 motor): choca em 15 s (só com
energia), nasce filhote e cresce por 15 s antes de trabalhar.

## Feromônio
Carregadora sem serviço recolhe itens caídos (há mais de 5 s) a até 8 blocos e guarda. O caminho de quem entrega vira
rastro verde: as outras vão por ele, em fila; fica o mais curto e ele evapora em 1 minuto sem uso.

## Soldado
Forja: lingotes + redstone + 1 ametista. Ronda o ninho e ataca monstros a até 12 blocos (dano maior em formiga grande e
forte), gastando FE. Deixa em paz quem tem nome e os neutros. Olhos magenta em alerta.

## Bateria e encontros
Cada formiga tem bateria (2 min de trabalho). Abaixo de 20% ela volta ao Formigueiro e fica na tomada até encher (olhos verdes).
Sem energia no ninho, espera de olhos vermelhos. Duas que se cruzam param e tocam as antenas.

## Falta
Data center limitando a colônia, chip mudando o
temperamento, mineradora e zeladora, câmara para produtos especiais, guia do jogo.
