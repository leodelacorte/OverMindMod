"""Procura receita com lucro infinito (fabricar X, desmontar X e sair com mais do que entrou).

Ideia: se existe um preco positivo para cada item em que NENHUMA receita entrega mais valor do que recebe, nao ha
ciclo lucrativo. Um programa linear acha esses precos; as receitas que precisam de folga sao as suspeitas.
Uso: python tools/conteudo/checar_lucro.py    (le as receitas do jogo do cache do Gradle; nao usa internet)
"""
import json, sys
import numpy as np
from scipy.optimize import linprog
from scipy.sparse import coo_matrix
from receitas import *

# cada opcao de um ingrediente e uma receita propria; varias trocas ao mesmo tempo sao cobertas pelo item mais barato
items = sorted({i for _, a, b in rows for o, _ in a for i in o} | {i for _, _, b in rows for i, _ in b} | set(KEEP.values()))
ix = {n: k for k, n in enumerate(items)}
N = len(items)
# variavel m = preco minimo de cada grupo de opcoes (m <= preco de cada opcao)
groups = {}
for _, a, _ in rows:
    for o, _ in a: groups.setdefault(frozenset(o), N + len(groups))
G = N + len(groups)
I, J, V, b, line = [], [], [], [], 0
for o, g in groups.items():
    for i in o:
        I += [line, line]; J += [g, ix[i]]; V += [1, -1]
        if i in KEEP: I.append(line); J.append(ix[KEEP[i]]); V.append(1)
        b.append(0); line += 1
for k, (_, a, outs) in enumerate(rows):
    for i, c in outs: I.append(line); J.append(ix[i]); V.append(c)
    for o, c in a: I.append(line); J.append(groups[frozenset(o)]); V.append(-c)
    I.append(line); J.append(G + k); V.append(-1)
    b.append(0); line += 1
A = coo_matrix((V, (I, J)), shape=(line, G + len(rows)))
cost = np.r_[np.zeros(G), np.ones(len(rows))]
sol = linprog(cost, A_ub=A.tocsr(), b_ub=b, bounds=[(1, None)] * N + [(0, None)] * (G - N) + [(0, None)] * len(rows), method="highs")
if sol.status != 0: sys.exit("LP falhou: " + sol.message)
bad = [(sol.x[G + k], rows[k][0]) for k in range(len(rows)) if sol.x[G + k] > 1e-6]
print("receitas analisadas:", len(rows), "| do mod:", sum(r[0].startswith("modtek") for r in rows), "| fora:", dict(unread))
for v, n in sorted(bad, reverse=True): print("  LUCRO", round(v, 2), n, json.dumps(rec[n], ensure_ascii=False)[:300])
print("ciclos lucrativos:", len(bad))
sys.exit(bool(bad))
