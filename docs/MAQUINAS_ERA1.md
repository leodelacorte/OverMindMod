# Máquinas da Era 1 — especificação de gameplay

> Fonte: spec do usuário (2026-12-12). Visual segue `ESTILO_VISUAL.md`. Implementação em etapas (ver fim do arquivo).

## Fluxo da oficina (sinergia)
Triturador quebra minérios → **Forno de Indução** funde as ligas (Latão/Bronze/Aço) → **Torno CNC** usina eixos e
rolamentos dos lingotes → **Câmara de Corte a Arco** corta chapas e tiras de contato → tudo converge na
**Bancada de Engenharia**, que monta os maquinários complexos e componentes de servidor para ligar a Era 2.

---

## 2. Torno CNC de Precisão

### Requisitos
- **Energia elétrica (FE):** motor elétrico interno do mandril; cabo/fonte em qualquer face.
  - Mínimo 16 FE/t (lento); ideal 64–128 FE/t (velocidade ideal de usinagem).
  - **Carga/estol:** com menos de 16 FE/t disponíveis cortando material duro, o motor estola: trava o mandril,
    toca som de engrenagem raspando e gasta durabilidade do bit sem progredir.
- **Bit de usinagem** (consumível, no carro-ferramenta):
  - Aço Carbono: durabilidade baixa; usina Ferro, Cobre, Latão.
  - Carboneto de Tungstênio: durabilidade alta; necessário para Aço e Titânio.
  - Diamante: qualquer material, 50% mais rápido, quase indestrutível.
- **Lubrificante (opcional):** tanque de 1.000 mB de Água ou Óleo Solúvel; −50% desgaste do bit, +25% velocidade.

### No mundo (sem GUI)
- Mostrador analógico frontal: ponteiro de potência (FE/t) + barra graduada do diâmetro da peça diminuindo.
- Cúpula de vidro: clique direito abre/fecha; não funciona aberta (segurança).
- Animação: mandril gira o lingote; carro avança no eixo X soltando fagulhas que batem no vidro.

### GUI (Painel CNC)
```
| [Torno CNC de Precisão]                   Potência: 128 FE/t|
|                                                Carga: 22%   |
|  [Matéria-Prima] -------> [ Perfil / Molde ] ----> [Output] |
|                            Eixo Redondo / Pino Contato /    |
|  [Bit de Corte]            Anel Rolamento / Carcaça Fina /  |
|                            Rosca-Parafuso          [Sobra]  |
|  [Tanque de Fluido] [========= 100% =========]              |
|  Progresso: [||||||||||||||||------] 72%                    |
```

### Receitas (tempos a 64 FE/t) — toda usinagem gera Limalha de Metal no slot secundário (refundível)
| Input | Molde | Output | Tempo | Bit mínimo |
|---|---|---|---|---|
| Lingote de Ferro | Eixo Redondo | 1x Eixo de Precisão | 6s | Aço Carbono |
| Lingote de Ferro | Anel de Rolamento | 2x Anéis de Rolamento | 10s | Aço Carbono |
| Barra de Cobre | Pino de Contato | 4x Pinos de Contato | 4s | Aço Carbono |
| Barra de Cobre | Bucha Condutora | 2x Buchas Condutoras | 6s | Aço Carbono |
| Lingote de Latão | Rosca/Parafuso | 6x Parafusos Micrométricos | 5s | Aço Carbono |
| Lingote de Latão | Carcaça Fina | 1x Carcaça de Instrumento | 8s | Aço Carbono |
| Lingote de Aço | Eixo Redondo | 1x Eixo de Alta Resistência | 12s | Carboneto de Tungstênio |
| Lingote de Aço | Anel de Rolamento | 2x Rolamentos Blindados | 16s | Carboneto de Tungstênio |
| Lingote de Titânio (Era 2) | Eixo Redondo | 1x Eixo de Titânio Ultra-Leve | 22s | Diamante |

---

## 3. Câmara de Corte a Arco

### Requisitos
- **Energia elétrica:** Célula Termoelétrica Peltier, baterias ou bobina geradora de indução (Era 1).
  - 32 FE/t mínimo (metais macios); 128 FE/t ideal (ligas duras, corte rápido).
- **Eletrodo de sacrifício** (na cabeça de corte):
  - Grafite: barato, gasta rápido, metais básicos.
  - Tungstênio: alta durabilidade, necessário para Aço e Titânio.
- **Ar pressurizado (opcional):** duto pneumático; +35% velocidade (arco-plasma) e sem escória.

### No mundo (sem GUI)
- Clique direito com a chapa na mesa grelhada inicia o corte se houver padrão selecionado.
- Arco ativo: eletrodo desliza em X e Z com clarão âmbar intermitente, deixando linha incandescente que separa a chapa.
- Medidor frontal: amperagem do arco + desgaste do eletrodo.

### GUI (Painel de Corte)
```
| [Câmara de Corte a Arco]                  Amperagem: 160A    |
|                                           Ar Pressurizado: OK|
|  [Chapa / Placa] --------> [ Padrões de Corte ] -> [Output]  |
|                             Chapa Perfurada / Placa de       |
|  [Eletrodo]                 Circuito / Tiras de Contato /    |
|                             Perfil em L-U / Painel Gabinete  |
|                                                    [Sucata]  |
|  Gabarito de Corte [+ + + +]  Progresso do Arco: 68%         |
```

### Receitas — peças cortadas geram Sucata de Metal no slot secundário (refundível no Forno de Indução)
| Input | Gabarito | Output | Tempo | Eletrodo |
|---|---|---|---|---|
| Chapa de Ferro | Tiras de Contato | 4x Tiras Metálicas de Contato | 5s | Grafite |
| Chapa de Ferro | Perfil em L/U | 2x Vigas Estruturais Finas | 7s | Grafite |
| Chapa de Cobre | Tiras de Contato | 6x Tiras Condutoras de Cobre | 4s | Grafite |
| Chapa de Cobre | Placa de Circuito Bruto | 2x Matrizes de Circuito Era 1 | 6s | Grafite |
| Chapa de Latão | Painel Gabinete | 1x Placa de Revestimento | 8s | Grafite |
| Chapa de Aço | Perfil em L/U | 2x Vigas de Aço Reforçadas | 12s | Tungstênio |
| Chapa de Aço | Chapa Perfurada | 1x Grelha de Ventilação de Aço | 10s | Tungstênio |
| Placa de Silício (Era 2) | Backplane Modular | 1x Base de Placa-Mãe | 15s | Tungstênio |
| Chapa de Titânio (Era 2) | Painel Gabinete | 1x Painel de Servidor (Rack) | 20s | Tungstênio |

---

## 4. Forno de Indução Eletromagnética (multibloco 1x2)

### Requisitos
- **Só energia elétrica** (sem carvão/lava): 64 FE/t para manter ligas leves; até 256 FE/t para ligas pesadas.
- **Pré-aquecimento:** 10–20 s até a temperatura da receita; sem energia esfria ~10 °C/s.
- **Cadinho:** ingredientes nos slots internos. Saída por Moldes de Lingote/Bloco no slot de saída, ou
  duto/canaleta embaixo escoando metal líquido para moldes externos ou máquinas.

### No mundo (sem GUI)
- Cadinho brilha conforme a temperatura: frio = cinza escuro; ~500 °C vermelho fosco; ~950 °C vermelho-laranja com
  microfaíscas nas bobinas; ~1400 °C+ âmbar quase branco com fumaça leve e faíscas.
- Termômetro frontal analógico de 0 a 2000 °C.

### GUI (Painel de Indução)
```
| [Forno de Indução Eletromagnética]         Temp: 1420°C     |
|                                            Potência: 100%   |
|  [Ingrediente 1] \                                          |
|  [Ingrediente 2] ---> [ Cadinho: 930°C / 930°C ] -> [Output]|
|  [Fluxo/Fundente] /                                [Molde]  |
|  Status: FUSÃO ATIVA                                        |
|  Temperatura: [=================>------] 1420°C             |
|  Progresso:   [|||||||||||----------] 62%                   |
```

### Receitas — Quartzo ou Pó de Vidro no slot de Fluxo: −20% tempo e remove impurezas
| Ingredientes | Proporção | Temperatura | Tempo | Output |
|---|---|---|---|---|
| Cobre + Zinco | 2:1 | 930 °C | 12s | 3x Lingote de Latão Acetinado |
| Cobre + Estanho | 2:1 | 950 °C | 12s | 3x Lingote de Bronze Mecânico |
| Ferro + Carvão Vegetal | 2:1 | 1400 °C | 18s | 2x Lingote de Aço Carbono |
| Ouro + Cobre | 1:1 | 1000 °C | 14s | 2x Lingote de Ouro Champagne |
| Sucata/Limalha | 4 do mesmo metal | conforme metal | 8s | 1x Lingote Reciclado |
| Titânio + Silício (Era 1.5/2) | 2:1 | 1650 °C | 28s | 2x Liga de Titânio-Silício |
| Areia | 1 | 1200 °C | 10s | 1x Bloco de Vidro de Borossilicato |

---

## Etapas de implementação
Decisão do usuário (2026-12-12): **o mod usa só energia elétrica (FE); não existe RPM/energia cinética.**
Uma máquina por vez, completa; energia por enquanto vem da **Fonte Criativa**
(bloco de teste, FE infinito). Ordem: Forno de Indução → Torno CNC → Câmara de Corte a Arco.

### Forno de Indução — FEITO (2026-12-12)
- Multibloco 1x2, temperatura física (80 °C/s aquecendo, 10 °C/s esfriando), consumo 64–256 FE/t, 4 faixas visuais
  de incandescência + partículas, termômetro analógico com ponteiro, GUI do Painel de Indução, molde obrigatório
  para metais, fundente −20% de tempo, automação (funis/canos: entradas por cima/lados, saída por baixo).
- Receitas: Latão, Bronze, Aço Carbono, Ouro Champagne, Titânio-Silício, Vidro de Borossilicato.
- Pendente (depende de outras máquinas/sistemas): reciclagem de Limalha/Sucata (entra com o Torno e o Corte),
  Molde de Bloco, canaleta de metal líquido para fora do forno, minérios de zinco/estanho/titânio (Triturador).

### Cabo de Energia — FEITO (2026-12-13)
- `core/energy/EnergyCable*`: cabos encostados formam uma rede (sem buffer). Gerador que empurra FE num cabo entrega na
  hora às máquinas da rede (menos a que mandou), dividido por igual; a rede também puxa 1x por tick de quem deixa
  extrair. Cada direção: none / cable / plug (conector de latão e cobre na face com FE);
  os braços são reconferidos a cada segundo (multiblocos que só expõem FE depois de formados).
- **4 níveis** (`TieredCable`; ids `energy_cable`, `energy_cable_t2..t4`); a rede passa o FE/t do cabo **mais fraco**:
  Cobre 1.024 · Latão Reforçado 8.192 · Titânio Blindado 32.768 · Supercondutor 131.072 FE/t por fonte.
- Receitas: Cobre = 6 algas secas + 3 lingotes de cobre = 8; cada upgrade = 8 do nível anterior + 1 no meio (lingote
  de latão, lingote de titânio, isótopo exótico) = 8. Ou clicar num cabo colocado com um de nível maior (troca na
  hora e devolve o antigo). Assets: `tools/cabo_energia/gerar_cabo_energia.py`.

Dependências que ainda não existem: tanques de fluido, dutos pneumáticos, minérios de zinco/estanho/titânio,
Triturador. (Já existem: geração de FE, `GERADORES_ENERGIA.md`, e o Cabo de Energia.)

### Torno CNC e Camara de Corte a Arco — FEITOS (2026-12-19)
- Base comum `machines/shaping/` (`ShapingKind`, `ShapingRecipe`, `ShapingToolItem`, `ShapingMachineBlockEntity`,
  `ShapingMenu`, `client/ShapingScreen`): materia-prima + ferramenta + perfil escolhido na tela -> peca + subproduto.
  Energia: Torno 64 FE/t ideal / 16 minimo; Corte 128 / 32 (entre minimo e ideal = meia velocidade). Funis: cima/lados
  entram materia-prima e ferramenta, por baixo saem peca e subproduto. RUNNING liga animacao e som.
- Receitas `modtek:lathe` (data/modtek/recipes/lathe/) e `modtek:arc_cutting` (recipes/arc_cutting/), tabelas deste doc.
  Ferramentas: bits Aco Carbono (n1) / Carboneto (n2) / Diamante (n3, +50%); eletrodos Grafite (n1) / Tungstenio (n2).
  Chapas = 2 lingotes empilhados na mesa de trabalho. Limalha/Sucata: 4 -> 1 lingote de ferro no Forno.
- Simplificado por enquanto: sem tanque de lubrificante, sem ar pressurizado, sem cupula de vidro, sem estol
  (desgasta o bit). Tudo gerado por `tools/pecas/gerar_pecas.py` (icones, modelos, receitas, traducoes).

### Bancada de Engenharia — FEITA (2026-12-19)
- Mesa de montagem sem energia: grade 3x3 so com receitas `modtek:assembly` (`machines/workbench/AssemblyRecipe`,
  `WorkbenchMenu`, `client/WorkbenchScreen`); a grade volta para o jogador ao fechar.
- Montadas na Bancada com pecas: braco, broca, serra, colhedora, piezo, cubo T1, turbina eolica, rack, placa-mae,
  gabinete, fonte ATX, resfriador, doca de drones, laser quarry.
- Progressao destravada: Molde de Lingote (tijolos), Peltier (ferro, cobre, redstone, magma) na mesa comum.
