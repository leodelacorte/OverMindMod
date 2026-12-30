# Colônia de robôs-formiga

![modelos](colonia.png)

A IA é a rainha; as formigas fazem a fábrica.

## Programado (compila e passa no teste; falta jogar)
- **Formigueiro:** recebe FE, até 12 formigas, atende bancadas e baús num raio de 8. Sem energia, as formigas param.
- **Carregadora:** abastece as bancadas e guarda o que ficou pronto (no baú que já tem o item; senão, no primeiro com espaço).
- **Montadora:** trabalha numa bancada pronta.
- **Bancada das Montadoras:** a etapa é escolhida clicando com a peça de encaixe.
- **Motor de Acionamento:** chapa de aço + 2 bobinas; + eixo; + 2 rolamentos (`colony/LineRecipes.java`).

## Falta
Pedido no PC (a IA como rainha de verdade), trilhas de luz e aprendizado, data center limitando a colônia, chip mudando o
temperamento, mineradora e zeladora, câmara para produtos especiais, uso do motor, guia do jogo.
