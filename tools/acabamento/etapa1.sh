for g in bancada/gerar_bancada torno/gerar_torno corte/gerar_corte forno/gerar_forno esteira/gerar_esteira peltier/gerar_peltier piezo/gerar_piezo turbina/gerar_turbina; do python tools/$g.py > g.txt 2>&1 || { echo "ERRO $g"; tail -3 g.txt; }; done
python tools/automacao/gerar_automacao.py braco serra broca ceifadeira > g.txt 2>&1 || { echo ERRO auto; tail -3 g.txt; }
python tools/beleza/gerar_fase1.py atomized_engine item_drum > g.txt 2>&1 || { echo ERRO bel; tail -3 g.txt; }
python -c "import sys; sys.path.insert(0,\"tools/poderes\"); import gerar_pilares_2_3 as g; g.hammer()" > g.txt 2>&1 || { echo ERRO martelo; tail -3 g.txt; }
