# Estudo de estilo (mods de fabrica no estilo Minecraft) e a nossa versao tek

Observado no codigo publico do Create (a arte deles e "todos os direitos reservados": serve so de estudo,
nada e copiado). Medidas em 2026-12-30.

## O que medimos
- Textura: a maioria e 16 x 16 (32 e 64 so em atlas de peca movel). Mediana de 11 cores por textura de 16.
- Modelo: mediana de 3 elementos, 3/4 com ate 6, maximo 25. Cerca de 2 texturas por modelo.
- Rotacoes so em 45 e 22,5. Poucas pecas com menos de 1 pixel.
- O nosso: 32 x 32, atlas com centenas de cores, 18 a 73 elementos por maquina.

## Como eles desenham
1. **Uma carcaca para tudo:** moldura de 2 px + painel rebaixado. A moldura muda o material (pedra, latao, cobre) e a
   familia inteira se reconhece.
2. **Luz pintada:** a moldura tem cima clara, baixo escura e cantos mais fechados. A sombra muda de tom (puxa para o
   vermelho no latao, para o verde na pedra), nao so escurece.
3. **Painel calmo:** veios ou listras largas com 3 ou 4 tons proximos. Sem rebite, sem chuvisco.
4. **Contraste por funcao:** o buraco do eixo e preto puro; o que se mexe tem cor propria.
5. **Forma grande:** bloco cheio ou moldura aberta, com o mecanismo saindo dele (eixo, engrenagem, cabeca).
6. **Silhueta = funcao:** a prensa tem o pistao em cima, o moinho tem a boca, a furadeira tem a broca.

## A nossa pitada tek
- Mesma gramatica (16 px, moldura + painel, formas grandes), **nossa paleta**: moldura de aco grafite com sombra arroxeada,
  painel de latao com sombra avermelhada.
- Sem latao, sem luz de fogo e sem grade nas maquinas tek: carcaca de aco, painel de grafite escuro e vidro preto
  (o latao deixava a pedreira com cara de forno).
- Assinatura: **linha de energia** no painel e uma **lente com nucleo aceso** como peca principal. Uma forma forte e textura
  rica em vez de muitas pecas, tudo dentro do bloco.
- Cor da luz = estado: **gelo** trabalhando, **vermelho** com problema, **apagada** parada, **roxo** controlada pela IA.
- Modelo de referencia: a pedreira (`tools/fabrica/pedreira_tek.py`).

## Regra do usuario: NAO mexer nos multiblocos
Os multiblocos estao bonitos e ficam como estao: modelos, texturas, portas, carcacas e as telas deles
(acelerador, reator de arco, cristalizador, eletroquimica e camara supercritica).
O estilo de 16 px e a unificacao de telas valem so para o resto. So o usuario muda esta regra.

## Telas, itens, decoracao e animacao (amostra ampla)
- **Telas:** uma gramatica so. Barra de titulo na cor do material (latao, pedra), miolo com cor por funcao e trama
  fina, rodape cinza claro com seta e botao de confirmar. Slots cinza iguais em todas. Desenho do que a tela faz no meio.
- **Itens:** 16 px, contorno escuro no tom do proprio material, luz em cima a esquerda, silhueta grossa que se le pequena.
- **Decoracao:** cada pedra tem os mesmos recortes (tijolo, pilar, camadas, moldura). Textura manchada de baixo
  contraste; o desenho vem das juntas, nao de listras finas.
- **Animacao:** a prensa desce acelerando (curva cubica, cerca de 2/3 do ciclo), bate e sobe mais rapido; a
  velocidade do ciclo acompanha a potencia. Antecipar e bater: o movimento nao e constante.
