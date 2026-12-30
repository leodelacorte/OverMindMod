# Revisão do código das fases A a D (só leitura, sem compilar)

Lidos: máquinas grandes, farm, montadora, IA gerente, renderizadores, medidor e testes, conferindo as chamadas contra o código existente.
Não achei erro de compilação lendo. Isso **não garante** que compile.

## Corrigido
- "Quero 10 mil FE por minuto" caía na IA gerente e respondia "não sei que item é". Agora segue para as metas.

## Limites conhecidos (não corrigidos)
1. A IA gerente não enxerga a fornalha do jogo: pede para montar mesmo que já exista.
2. A tela da Montadora mostra a receita em linha, não em grade 3x3. É confuso de usar.
3. A Montadora só percebe receita mudada por `/reload` quando o molde é trocado.
4. O "por minuto" da farm também conta as sementes que voltam ao silo.
5. Uma máquina grande sem uma carcaça pode levar até 1 s para parar.

## Só jogando para saber
Posição das peças móveis, luz dos modelos novos, colisão e tamanho dos textos no Terminal.

## Compilação no GitHub (depois desta revisão)
O mod compilou e todos os testes automáticos passaram (`.github/workflows/compilar.yml`). Corrigidos no caminho: a Montadora
reparte ingrediente repetido entre as casas, e a farm não derruba mais as plantas vizinhas no escuro.
