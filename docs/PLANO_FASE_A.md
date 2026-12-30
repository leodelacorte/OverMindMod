# Fase A: arrumar o que já existe (plano, nada programado)

Objetivo: uma linha de produção completa que funcione sozinha e dê gosto de olhar, antes da farm modular e dos mega maquinários.

## O que o código mostra hoje
- Esteira puxa pela face de baixo da máquina de trás (a saída) e entrega na da frente. Forno e máquinas de modelagem separam entrada e saída.
- Tubos movem até 4 itens a cada 10 ticks, com filtro e divisão. Braço move até 16 por ciclo, com até 4 ligações.
- Há teste de uma linha curta: baú, esteira, Martelo, esteira, baú (`EsteiraTests.linhaDeChapas`).
- **Não achei como automatizar a Bancada de Engenharia** (não há inventário que esteira, tubo ou braço acessem). É nela que as peças viram máquinas.
- Não há teste de linha longa. Nada foi visto rodando nesta análise.

## Etapas
| Etapa | O que faço | Pronto quando |
|---|---|---|
| A1. Testar a cadeia | testes automáticos: Broca → esteira → Martelo → Forno → Torno → baú; e uma fazenda Ceifadeira → tubo → baú | os testes rodam e listam onde trava |
| A2. Consertar | o que A1 mostrar. Suspeitas a conferir: Forno com 2 ingredientes e molde por automação; troca do bit do Torno quando quebra; falta de energia no meio da linha | a cadeia roda 10 minutos de jogo sem travar nem perder item |
| A3. Montadora automática | versão automática da Bancada: recebe os itens pela esteira e monta a receita escolhida | a linha entrega uma peça montada sozinha |
| A4. Ver funcionando | item visível entrando e saindo de cada máquina, luz verde/âmbar/vermelha, som de cada passo | dá para entender a linha só olhando |
| A5. Medir | cada máquina conta itens por minuto e motivo de parada, para a IA usar depois | o terminal lista a linha com os números |

Ordem: A1, A2, A3, A4, A5. A3 é o maior pedaço novo.

## Como verificar
Este ambiente na nuvem não baixa o Forge, então eu escrevo e **você roda no seu PC**, sem abrir o jogo:
1. `./gradlew compileJava --offline`
2. `./gradlew runGameTestServer --offline` (servidor de testes, sem janela)

Cada etapa só fecha depois desses dois passarem. A4 também precisa de uma olhada sua no jogo ou de fotos.

## Fora desta fase
Farm modular (`docs/FARM_MODULAR.md`), mega maquinários e a IA gerente completa.

## A1: situação
Testes escritos em `gametest/CadeiaTests.java` (um por elo da linha). **Ainda não compilados nem rodados.**
Rodar no PC: `./gradlew runGameTestServer --offline`.

| Teste | Elo |
|---|---|
| `brocaAlimentaEsteira` | Broca, esteira, baú |
| `esteiraAlimentaTorno` | baú, esteira, Torno, esteira, baú |
| `esteiraAlimentaFornalha` | pó de ferro, fornalha do jogo, lingote |
| `esteiraAlimentaFornoDeInducao` | ferro e carvão vegetal, Forno de Indução, aço |
| `ceifadeiraTuboBau` | Ceifadeira, tubo, baú |

Suspeitas pela leitura do código, a confirmar:
- A esteira entra na fornalha do jogo pela lateral, que só aceita combustível: o pó de ferro deve travar ali.
- A esteira puxa também o subproduto (limalha, cascalho) junto com a peça; se a máquina seguinte recusar, a linha inteira para.

## A2: situação
Feito **sem compilar nem rodar**:
- Esteira: o que assa entra na fornalha do jogo (e no alto-forno e defumador) por cima; combustível continua pela lateral.
- Torno, Corte e Martelo: com baú ou barril encostado, o subproduto vai para ele e não segue na esteira. Sem baú, nada muda.

Ainda em aberto: o que os testes da A1 mostrarem, e o Forno de Indução recebendo item errado pela esteira.

## A3: situação
Montadora Automática feita **sem compilar nem rodar**.
- 1º slot: molde (uma peça pronta, não é gasta). Slots 2 a 10: casas da receita. Último: saída.
- Receita: chapa de ferro, circuito, eixo, Bancada, anel de rolamento e parafuso micrométrico. 400 FE por peça.
- Alimentar com **tubos ou braço**. Com uma esteira só e vários ingredientes, o que não couber para na frente e prende o resto.
- A saída vai para trás (ou é puxada por esteira embaixo).
- Falta: animação e braços à vista (A4) e entrada no guia e no Diário.

## A4 e A5: situação
Feitas **sem compilar nem rodar**.
- A4: a Montadora mostra os ingredientes em cima, a peça girando e a luz (verde, âmbar, vermelha sem energia). Nas outras máquinas utilitárias, a luz fica vermelha quando falta energia. A esteira e o tubo já mostravam o item.
- A5: itens dos últimos 60 s na Montadora, nas máquinas que colhem ou cavam, no Torno, Corte, Martelo e Forno de Indução. Aparece no Terminal (IA v2 ou mais, ao pedir status ou diagnóstico) e no Jade. Zera ao recarregar o mundo.
- Ficou de fora: animação de braços na Montadora, braço mecânico e máquinas químicas sem contagem própria, guia e Diário.

## Fase D: IA gerente
Feita **sem compilar nem rodar** (`ai/brain/AiProduction.java`, IA v4).
- Pedido: "quero 60 chapas de ferro por minuto" (ou "i want 60 iron plates per minute"). "Status do pedido" repete a conta.
- Responde: máquinas de cada elo, quantas existem e quanto fazem agora, quantas faltam, gargalo e matéria-prima.
- Cobre Martelo/Prensa/Triturador, Torno, Montadora e fornalha/Alto-forno. Ligas do Forno de Indução, Corte a Arco e farm entram como matéria-prima ou ficam de fora.
- Ficou de fora: construir com drones, balancear sozinha, luzes e holograma sobre o gargalo, aba "Fábrica". O pedido é esquecido após 3 minutos sem conversa.
