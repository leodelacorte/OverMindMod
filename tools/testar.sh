#!/bin/sh
# Roda os testes automaticos num servidor sem janela (nao abre o jogo) e mostra so o que importa.
cd "$(dirname "$0")/.." && mkdir -p run-test
rm -rf run-test/gameteststructures run-test/world
./gradlew runGameTestServer --offline > run-test/saida.log 2>&1
grep -aE 'failed!|tests failed|All [0-9]+ required|GAME TESTS COMPLETE|error:|Parsing error loading recipe|Couldn.t parse|Simulacao|Caused by|Reported exception|Biblioteca de sim' run-test/saida.log | cut -c1-420
