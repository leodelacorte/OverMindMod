# Equilíbrio de energia (FE)

Números tirados do código em 2026-12-20. Ajustes por mundo: `serverconfig/modtek-server.toml` (custo, velocidade, limites).

## Geradores
| Gerador | FE/t |
|---|---|
| Peltier | ~37 no começo, até 220 |
| Turbina eólica | ~18 (Y 64) a ~145 (Y 220), ×1,35 a ×1,7 com rolamento e chuva |
| Usina Eletroquímica | 600 / 1.400 / 2.600 |
| Reator de Arco | 1.400 / 2.100 / 3.400 |
| Torre de Cristalização | 1.500 / 2.900 |
| Acelerador | 12.000 / 25.000 (gasta 1.500 para acelerar) |

## Consumidores
| Máquina | Gasto | Quanto o gerador certo sustenta |
|---|---|---|
| Martelo / Torno / Corte | 48 / ver tela / 128 FE/t | Peltier ou turbina |
| Braço Mecânico | 40 FE/t com tarefa | Peltier do começo mantém 1 |
| Serra | 120 FE/t cortando | turbina alta |
| Ceifadeira / Broca | 80 por colheita / 250 por bloco | Eletroquímica básica: 1 broca usa ~21 FE/t |
| Construção automática | 500 por bloco | 1 drone rápido (2 ticks): 250 FE/t |
| Lixiviadora | 160 FE/t (16.000 por minério) | Eletroquímica básica mantém 3 |
| Recicladora de Ácido | 25.000 por balde (5.000 por minério lixiviado) | 1.250 FE/t sem parar |
| Planta Criogênica | 50.000 por balde | 2.500 FE/t sem parar |
| Laser Quarry | 250.000 por minério | Reator de Arco: 1 a cada ~4 s; Acelerador: 2 por segundo |
| Sintetizador | 50.000.000 por cópia | Acelerador: 1 a cada ~100 s |

## Minério
Direto no forno: 1×. Martelo: 2×. Lixiviadora + Martelo: 4× (200 mB de ácido por minério, 90% volta na Recicladora).

## Falta conferir jogando
O ritmo do começo: se a Peltier inicial sustenta Forno + Torno sem espera chata.
