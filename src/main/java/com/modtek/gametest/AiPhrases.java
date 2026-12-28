package com.modtek.gametest;

/**
 * Prova da IA: frases como um jogador escreve (com giria, sem acento, com erro de digitacao, em ingles).
 * Base imaginaria: 1 Turbina, 2 Turbina, 3 Reator de Arco, 4 Peltier, 5 Acelerador.
 * O que se espera: LIGA/DESLIGA:numeros ou TUDO, QUAL (perguntar qual), NADA (nao mexer em nada), ou o assunto da resposta.
 */
final class AiPhrases {
    private AiPhrases() {}

    /** Escritas antes de o entendimento novo existir. */
    static final String[] FIRST = {
            "liga tudo|LIGA:TUDO", "desliga tudo|DESLIGA:TUDO", "desliga tudo ai|DESLIGA:TUDO", "liga td|LIGA:TUDO", "delsiga tudo|DESLIGA:TUDO",
            "disliga tudo por favor|DESLIGA:TUDO", "desligaaa tudo|DESLIGA:TUDO", "turn everything off|DESLIGA:TUDO", "turn off all|DESLIGA:TUDO", "shut down all plants|DESLIGA:TUDO",
            "bota tudo pra rodar|LIGA:TUDO", "coloca tudo pra funcionar|LIGA:TUDO", "ativa todas as usinas|LIGA:TUDO", "para tudo|DESLIGA:TUDO", "derruba tudo|DESLIGA:TUDO",
            "desliga o reator|DESLIGA:3", "liga o reator de arco|LIGA:3", "desliga o raetor|DESLIGA:3", "desliga o acelerador|DESLIGA:5", "desliga o acelerdor|DESLIGA:5",
            "da pra desligar o reator?|DESLIGA:3", "pode ligar o acelerador pra mim|LIGA:5", "vc pode desligar o reator|DESLIGA:3", "turn off the reactor|DESLIGA:3", "turn on the accelerator|LIGA:5",
            "desliga usina 2|DESLIGA:2", "liga a usina 1|LIGA:1", "desliga a segunda usina|DESLIGA:2", "desliga as usinas 1 e 3|DESLIGA:1,3", "liga 1, 2 e 3|LIGA:1,2,3",
            "desliga a turbina|QUAL", "liga a eolica|QUAL", "desliga as turbinas|DESLIGA:1,2", "desliga todas as turbinas|DESLIGA:1,2", "liga as eolicas|LIGA:1,2",
            "desliga tudo menos o acelerador|DESLIGA:1,2,3", "liga tudo exceto o reator|LIGA:1,2,5", "turn off everything except the accelerator|DESLIGA:1,2,3", "desliga|QUAL", "liga ai|QUAL",
            "nao desliga nada|NADA", "não desliga o reator|NADA", "nunca desliga o acelerador|NADA", "por favor nao desliga tudo|NADA", "nao quero que desligue o reator|NADA",
            "a turbina nao liga|NADA", "o reator parou|DIAG", "por que o reator desligou?|DIAG", "pq o acelerador ta desligado|DIAG", "como ligar o reator?|NADA",
            "como faz liga de titanio|NADA", "quem desligou o reator?|DIAG", "o reator ta ligado?|NADA", "sera que eu desligo o reator?|NADA", "is the reactor on?|NADA",
            "quanta energia eu tenho|ENERGIA", "qto de energia to gerando|ENERGIA", "energia|ENERGIA", "enegia|ENERGIA", "to gastando quanto?|ENERGIA",
            "minha geração ta boa?|ENERGIA", "how much power do i have|ENERGIA", "quantos fe por tick|ENERGIA", "tem energia sobrando?|ENERGIA", "ta sobrando luz?|ENERGIA",
            "ta quente ai?|TEMP", "qual a temperatura|TEMP", "temperatra|TEMP", "os racks tao esquentando?|TEMP", "is it hot|TEMP",
            "ta pegando fogo?|TEMP", "quantos graus|TEMP", "ta frio ai|TEMP", "to com medo de superaquecer|TEMP", "how hot are the racks|TEMP",
            "como ta a base|STATUS", "status|STATUS", "me da um resumo|STATUS", "ta tudo bem por ai?|STATUS", "como estao as coisas|STATUS",
            "stauts|STATUS", "tudo certo na base?|STATUS", "relatorio|STATUS", "how is the base|STATUS", "qual a situação geral|STATUS",
            "quais usinas eu tenho|USINAS", "lista as usinas|USINAS", "mostra meus geradores|USINAS", "quantas usinas tem|USINAS", "onde ficam minhas usinas|USINAS",
            "list my plants|USINAS", "usnias|USINAS", "cade meus geradores|USINAS", "ve as usinas pra mim|USINAS", "quais geradores estao na rede|USINAS",
            "tem algum problema?|DIAG", "faz um diagnostico|DIAG", "diagnotico|DIAG", "o que ta errado|DIAG", "o que tem de errado na base|DIAG",
            "algo quebrou?|DIAG", "whats wrong|DIAG", "any problems?|DIAG", "da uma olhada se tem algo parado|DIAG", "checa a base pra mim|DIAG",
            "ajuda|AJUDA", "o que vc faz|AJUDA", "quais comandos tem|AJUDA", "me ajuda|AJUDA", "ajdua|AJUDA",
            "o q vc sabe fazer|AJUDA", "help me|AJUDA", "what can you do|AJUDA", "como eu uso vc|AJUDA", "socorro|AJUDA",
            "quanto falta pro treino|TREINO", "ta treinando ainda?|TREINO", "quando acaba o treino|TREINO", "progresso do treino|TREINO", "how long until training ends|TREINO",
            "o que eu faço agora|SUGERE", "to sem ideia|SUGERE", "me da uma ideia|SUGERE", "qual o proximo passo|SUGERE", "to entediado|SUGERE",
            "o que construo agora|SUGERE", "oq eu faço|SUGERE", "what should i do next|SUGERE", "to perdido|SUGERE", "me sugere algo legal|SUGERE",
            "o que aconteceu enquanto eu tava fora|HISTORICO", "historico|HISTORICO", "ultimos incidentes|HISTORICO", "teve algum acidente?|HISTORICO", "what happened|HISTORICO",
            "tem alguem na base?|CAMERA", "ve as cameras|CAMERA", "tem mob perto?|CAMERA", "tem invasor?|CAMERA", "check the cameras|CAMERA",
            "oi|OI", "opa|OI", "e ai|OI", "bom dia|OI", "fala ia|OI",
            "valeu|PAPO", "obrigado|PAPO", "vlw demais|PAPO", "quem é você?|PAPO", "voce é o chatgpt?|PAPO",
            "tchau|PAPO", "tudo bem com vc?|PAPO", "vc é burra|PAPO", "kkkk|PAPO", "thanks|PAPO",
            "analisa meu rack|HARDWARE", "qual peça eu troco|HARDWARE", "meu hardware ta bom?|HARDWARE", "preciso de mais ram?|HARDWARE", "qual o gargalo|HARDWARE",
            "fica quieta|QUIETA", "cala a boca|QUIETA", "para de falar|QUIETA", "fala menos|QUIETA", "pode falar|FALA",
            "quais regras tenho|REGRAS", "listar regras|REGRAS", "quando anoitecer liga tudo|REGRA", "se o rack passar de 80 graus desliga tudo|REGRA", "toda noite liga as usinas|REGRA",
            "constroi uma casa moderna|OBRA", "faz uma casa de madeira|OBRA", "como ta a obra|OBRA_STATUS", "pausa a obra|OBRA_PAUSA", "cancela a obra|OBRA_CANCELA",
    };

    /** Escritas depois do entendimento pronto, sem ajustar nada antes de medir. */
    static final String[] FRESH = {
            "mano desliga essa budega toda|DESLIGA:TUDO", "pode desligar geral|DESLIGA:TUDO", "liga todas as maquinas ai|LIGA:TUDO", "quero que vc ligue tudo|LIGA:TUDO", "desliga absolutamente tudo|DESLIGA:TUDO",
            "poe o reator pra funcionar|LIGA:3", "ativa o acelerador ai|LIGA:5", "desativa a usina numero 3|DESLIGA:3", "consegue ligar o reator?|LIGA:3", "liga o aceledaror|LIGA:5",
            "desliga a 1 e a 2|DESLIGA:1,2", "desliga tudo fora o reator|DESLIGA:1,2,5", "deixa so o reator ligado|NADA", "nao mexe no reator|NADA", "nao precisa ligar nada|NADA",
            "o acelerador ta funcionando?|NADA", "a turbina 2 ta gerando?|NADA", "quanto o reator ta produzindo|NADA", "qual a potencia do reator|NADA", "onde fica o acelerador|NADA",
            "quanto de energia sobra|ENERGIA", "a base ta consumindo muito?|ENERGIA", "tenho energia suficiente?|ENERGIA", "eneriga da base|ENERGIA", "am i losing power|ENERGIA",
            "ta fervendo ai dentro?|TEMP", "os servidores estao quentes?|TEMP", "tempertura|TEMP", "qual o calor dos racks|TEMP", "ta geladinho?|TEMP",
            "como andam as coisas|STATUS", "me atualiza|STATUS", "como que ta tudo|STATUS", "me passa um relatorio da base|STATUS", "whats the status|STATUS",
            "me mostra as usinas|USINAS", "tenho quantos geradores?|USINAS", "lista de geradores|USINAS", "which plants do i have|USINAS", "coordenadas das usinas|USINAS",
            "tem alguma coisa errada?|DIAG", "ve se ta tudo funcionando|DIAG", "acha os problemas|DIAG", "tem maquina parada?|DIAG", "is something broken|DIAG",
            "nao sei usar vc|AJUDA", "me explica o que vc faz|AJUDA", "comados|AJUDA", "como falo com vc|AJUDA", "preciso de ajuda|AJUDA",
            "falta muito pra terminar de treinar?|TREINO", "o treinamento acabou?|TREINO", "nao sei o que fazer|SUGERE", "qual minha proxima meta|SUGERE", "to sem nada pra fazer|SUGERE",
            "o que rolou aqui|HISTORICO", "mostra os ultimos acidentes|HISTORICO", "tem gente na minha base?|CAMERA", "olha as cameras ai|CAMERA", "tem creeper por perto?|CAMERA",
            "oii|OI", "salve ia|OI", "boa noite|OI", "muito obrigada|PAPO", "vc é uma pessoa?|PAPO",
            "voce é inteligente|PAPO", "hahaha|PAPO", "ate amanha|PAPO", "o que melhoro no meu pc|HARDWARE", "minha gpu é boa?|HARDWARE",
            "para de me encher|QUIETA", "remove a regra 1|DEL_RULE", "se a energia cair liga tudo|REGRA", "constroi um galpao|OBRA", "quanto falta pra obra acabar|OBRA_STATUS",
    };

    /** Terceiro lote, escrito depois do segundo ajuste: a nota que vale. */
    static final String[] UNSEEN = {
            "desliga essa porcaria toda|DESLIGA:TUDO", "manda ver, liga tudo|LIGA:TUDO", "pode parar todas as usinas|DESLIGA:TUDO", "acende tudo ai pra mim|LIGA:TUDO", "please turn all plants on|LIGA:TUDO",
            "faz o reator parar|DESLIGA:3", "bota a usina 5 pra trabalhar|LIGA:5", "desliga a usina dois|DESLIGA:2", "religa o reator|LIGA:3", "deslga o reator|DESLIGA:3",
            "desliga a turbina e o reator|DESLIGA:1,2,3", "liga tudo tirando o acelerador|LIGA:1,2,3", "eu desliguei o reator?|NADA", "nao era pra desligar o reator|NADA", "se eu desligar o reator o que acontece|NADA",
            "quero saber do reator|NADA", "como vai o acelerador|NADA", "is the accelerator running?|NADA", "me fala da usina 3|NADA", "o reator de arco ta bom?|NADA",
            "minha energia ta caindo?|ENERGIA", "quanto eu gasto de luz|ENERGIA", "sobra quanto de fe|ENERGIA", "whats my power usage|ENERGIA", "energya|ENERGIA",
            "ta calor ai dentro?|TEMP", "o data center ta quente?|TEMP", "are the servers overheating|TEMP", "temp|TEMP", "vai derreter tudo?|TEMP",
            "e ai como ta tudo|STATUS", "resumao da base|STATUS", "give me a report|STATUS", "as coisas tao indo bem?|STATUS", "qual o estado da base|STATUS",
            "tem quantas usinas ai|USINAS", "mostrar usinas|USINAS", "where are my generators|USINAS", "lista tudo que gera energia|USINAS", "usinas ligadas|USINAS",
            "ta dando algum erro?|DIAG", "o que precisa de conserto|DIAG", "verifica tudo|DIAG", "tem algo de estranho?|DIAG", "whats broken|DIAG",
            "quais sao suas funcoes|AJUDA", "o que da pra pedir pra vc|AJUDA", "como funciona vc|AJUDA", "to com duvida|AJUDA", "comands|AJUDA",
            "quanto tempo de treino falta|TREINO", "ja treinou?|TREINO", "qual meu proximo objetivo|SUGERE", "me recomenda alguma coisa|SUGERE", "i am bored|SUGERE",
            "aconteceu alguma coisa?|HISTORICO", "mostra o log|HISTORICO", "alguem invadiu a base?|CAMERA", "tem zumbi ai fora?|CAMERA", "hello there|OI",
    };
}
