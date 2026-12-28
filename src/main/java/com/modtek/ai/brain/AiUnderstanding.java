package com.modtek.ai.brain;

import com.modtek.ai.AiWords;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Le a frase do jogador: troca giria e abreviacao, corrige erro de digitacao e da pontos para cada assunto, em vez de
 * obedecer a primeira palavra conhecida. Tudo local, sem rede.
 */
public final class AiUnderstanding {
    /** Assuntos de conversa. {@code order} = frase que a base de respostas ja entende; "" = conversa (ai.modtek.chat.*). */
    public enum Topic {
        ENERGY("energia"), HEAT("temperatura"), STATUS("status"), PLANTS("usinas"), CHECK("diagnostico"), TRAINING("progresso do treino"), HELP("ajuda"),
        SUGGEST("o que eu faco"), HISTORY("historico"), CAMERA("camera"), HARDWARE("analisa meu rack"), HELLO("oi"), QUIET("fica quieta"),
        THANKS(""), WHO(""), HOW_ARE_YOU(""), BYE(""), INSULT(""), LAUGH(""), PRAISE("");

        public final String order;

        Topic(String order) { this.order = order; }
    }

    private record Clue(Topic topic, String key, int points) {}

    private static final List<Clue> CLUES = new ArrayList<>();
    private static final Map<String, String> SLANG = new HashMap<>();
    /** Palavras que a correcao pode devolver. */
    private static final Set<String> GOAL = new HashSet<>();
    /** Palavras comuns que nunca sao erro de digitacao. */
    private static final Set<String> COMMON = new HashSet<>(List.of(("casa coisa coisas mesa vida lado nada nunca sempre todo toda todos todas tudo quando quanto quantos onde como porque agora antes depois ainda "
            + "aqui algo alguem cada certo certa claro comigo dentro fora deixa deixar dizer disso deste desse dessa estou esta estao estava estavam ficar fica foram gente grande hora hoje isso isto lugar maior melhor "
            + "menos mesmo minha minhas muito muita noite nossa novo nova outra outro outras outros pouco pode podem posso preciso pronto pronta quase quero queria quer sabe saber sera seria sobre tarde tempo tenho tinha "
            + "vamos vezes vocês voce minuto minutos segundo segundos primeira primeiro segunda terceira terceiro quarta quinta lista mostra mostrar ligar ligado ligada ligo desligo desligado desligada desligou ligou parou parado parada "
            + "about after again could every thing things there these those where which while would should what when with your have does doing running make build left right need want know tell show "
            + "moderna madeira pedra trigo galpao torre construir constroi recado recados regra regras senha site sites camera cameras obra obras corpo").split(" ")));

    private static void clue(Topic t, int points, String keys) {
        for (String k : keys.split("\\|")) CLUES.add(new Clue(t, k, points));
    }

    static {
        clue(Topic.ENERGY, 3, "energ|fe |geracao|gast|consum|saldo|watt|power");
        clue(Topic.ENERGY, 2, "gerando|sobra|luz|eletricidade");
        clue(Topic.HEAT, 4, "temperat|superaquec|overheat");
        clue(Topic.HEAT, 3, "temp|quente|esquent|calor|hot |heat|grau|degree|frio|fogo|fire|queimando|ferven");
        clue(Topic.HEAT, 2, "gelad|cool|cold");
        clue(Topic.STATUS, 4, "como esta a base|como estao as coisas|como esta tudo|how is the base|how is everything|situacao geral");
        clue(Topic.STATUS, 3, "status|resumo|situac|relatorio|report|summary|tudo certo|tudo ok|esta tudo bem|informacoes gerais");
        clue(Topic.STATUS, 1, "base|geral|como esta|como estao|info");
        clue(Topic.PLANTS, 3, "usina|gerador|geradores|plant|generator|coordenada");
        clue(Topic.PLANTS, 1, "quais|quantas|lista|onde|mostra|list |where");
        clue(Topic.CHECK, 4, "diagnost|defeito|algo quebr|algo errado|algo parado|o que esta errado|wrong");
        clue(Topic.CHECK, 3, "problem|errad|erro|quebr|checa|checar|verific|falha|broken|parado|vistoria|issue");
        clue(Topic.CHECK, 2, "olhada|check|revisa|parada");
        clue(Topic.TRAINING, 5, "treino|treinando|treinamento|training|progresso do treino");
        clue(Topic.HELP, 4, "ajuda|help|comando|socorro|voce faz|sabe fazer|can you do|uso voce|usar voce|te usar|te uso|funcoes|how do i use|tutorial");
        clue(Topic.SUGGEST, 5, "o que eu faco|o que faco|o que fazer|o que eu constru|o que constru|should i|proximo passo|proximo projeto|next step|what now|fazer agora|sem ideia");
        clue(Topic.SUGGEST, 4, "ideia|suger|sugir|sugest|recomend|entediad|tedio|bored|suggest|idea");
        clue(Topic.SUGGEST, 3, "perdido|perdida|lost |conselho|advice|objetivo");
        clue(Topic.HISTORY, 4, "historic|history|incident|acident|aconteceu|happened|eventos|ultimos eventos|accident");
        clue(Topic.HISTORY, 2, "enquanto eu|estava fora|while i was");
        clue(Topic.CAMERA, 4, "camera|invasor|intrus|intruder");
        clue(Topic.CAMERA, 3, "alguem na|alguem perto|alguem ai|mob |mobs|monstr|segur|zumbi|creeper|anyone|anybody|perto da base");
        clue(Topic.HARDWARE, 5, "hardware|gargalo|benchmark|qual peca|bottleneck");
        clue(Topic.HARDWARE, 3, "ram |vram|gpu |placa de video|mais memoria|upgrade");
        clue(Topic.HARDWARE, 2, "rack|peca|disco|servidor");
        clue(Topic.QUIET, 6, "fala menos|fale menos|silencio|quieta|quieto|shut up|talk less|calada|calado");
        clue(Topic.THANKS, 4, "valeu|obrigad|thank|agradec|brigad");
        clue(Topic.WHO, 5, "quem e voce|voce e quem|who are you|chatgpt|claude|gemini|voce e uma ia|voce e real|seu nome|qual o seu nome|your name|voce e um robo|voce pensa|are you real|are you an ai");
        clue(Topic.HOW_ARE_YOU, 6, "tudo bem com voce|como voce esta|how are you|voce esta bem|como vai voce");
        clue(Topic.BYE, 4, "tchau|ate mais|ate logo|falou|bye|vou sair|vou dormir|fui|see you|good night");
        clue(Topic.INSULT, 4, "burra|burro|idiota|inutil|lixo|stupid|dumb|useless|imbecil|voce e ruim");
        clue(Topic.LAUGH, 3, "kkk|haha|rsrs|lol|hehe|huehue");
        clue(Topic.PRAISE, 4, "voce e foda|voce e incrivel|mandou bem|te amo|love you|good job|nice job|voce e linda|voce e demais|arrasou|boa ia|muito boa");

        // jeitos soltos de falar
        clue(Topic.HISTORY, 5, "log |logs|registro");
        clue(Topic.CAMERA, 5, "invadi|invadiu|invadir");
        clue(Topic.CHECK, 4, "estranh|esquisit|weird|conserto");
        clue(Topic.HELP, 6, "duvida|pedir para voce|pedir pra voce|como funciona voce|como voce funciona");
        clue(Topic.STATUS, 4, "indo bem|estado da base|estado geral");
        clue(Topic.HEAT, 3, "derret");
        clue(Topic.PLANTS, 4, "gera energia|geram energia");
        clue(Topic.STATUS, 4, "como andam|como anda |como vao|me atualiza|atualiza ai|novidade|como que esta|esta tudo|catch me up|update me");
        clue(Topic.CHECK, 6, "tudo funcionando|funcionando direito|funcionando bem|everything working");
        clue(Topic.CHECK, 3, "conserta|arrumar|estragad|ruim na base");
        clue(Topic.HELP, 6, "falo com voce|converso com voce|mexo com voce|sei usar|nao sei mexer|para que voce serve|pra que voce serve");
        clue(Topic.TRAINING, 5, "treinar|trein");
        clue(Topic.SUGGEST, 5, "meta |nada para fazer|nada pra fazer|qual a proxima|o que tem para fazer|o que tem pra fazer|o que mais posso fazer|por onde comeco|where do i start");
        clue(Topic.HISTORY, 5, "rolou|o que houve|o que perdi|did i miss");
        clue(Topic.CAMERA, 5, "tem gente|gente na|gente perto|alguem entrou|alguem aqui|inimigo|enemies|enemy|esqueleto|skeleton|zombie");
        clue(Topic.WHO, 5, "uma pessoa|humano|humana|de verdade|inteligencia artificial|como voce se chama|quem te|tem sentimento");
        clue(Topic.PRAISE, 4, "inteligente|esperta|gosto de voce|voce e legal|voce e top|smart|amei|perfeita|perfeito|show de bola");
        clue(Topic.BYE, 5, "ate amanha|ate depois|estou indo|vou nessa|fui dormir|goodbye");
        clue(Topic.HARDWARE, 4, "meu pc|meu computador|my pc|my server|melhoro o rack|pecas");
        clue(Topic.HEAT, 3, "frequinho|fresquinho|derretendo|abafad");
        clue(Topic.ENERGY, 3, "bateria|eletric|potencia|carga");

        String[] s = {"vc", "voce", "vcs", "voces", "ce", "voce", "q", "que", "oq", "o que", "oque", "o que", "pq", "por que", "porq", "por que", "td", "tudo", "tds", "todos", "ta", "esta", "tah", "esta",
                "tao", "estao", "tava", "estava", "tavam", "estavam", "to", "estou", "tou", "estou", "tô", "estou", "qto", "quanto", "qnto", "quanto", "qnt", "quanto", "qtos", "quantos", "qtas", "quantas",
                "vlw", "valeu", "obg", "obrigado", "brigado", "obrigado", "pfv", "por favor", "pf", "por favor", "pfvr", "por favor", "pls", "por favor", "plz", "por favor", "please", "por favor",
                "n", "nao", "naum", "nao", "nn", "nao", "cade", "onde esta", "kd", "onde esta", "agr", "agora", "hj", "hoje", "msm", "mesmo", "tbm", "tambem", "blz", "beleza", "eh", "e",
                "everything", "tudo", "all", "tudo", "plants", "usinas", "generators", "geradores", "except", "exceto", "whats", "what is", "oi3", "oi", "aki", "aqui", "neh", "ne", "dms", "demais"};
        for (int i = 0; i < s.length; i += 2) SLANG.put(s[i], s[i + 1]);
        for (Clue c : CLUES) for (String w : c.key.trim().split(" ")) if (w.length() >= 5) GOAL.add(w);
        // palavras inteiras: as pistas acima sao so o comeco de muitas delas
        GOAL.addAll(List.of(("liga ligar ligue desliga desligar desligue ativar ativa desativa desativar energia energias consumo gastando gasto temperatura quente esquentando superaquecer status resumo situacao relatorio "
                + "usina usinas gerador geradores turbina turbinas eolica reator acelerador peltier diagnostico problema problemas errado defeito treino treinando ajuda comandos socorro sugere sugestao ideia historico incidentes "
                + "acidente invasor hardware gargalo obrigado receita fazer material forno torno supercritica eletroquimica cristalizacao reactor turbine accelerator temperature problems training overclock otimizar bateria titanio silicio").split(" ")));
        COMMON.addAll(GOAL);
        COMMON.addAll(AiLexicon.FILLER);
        COMMON.addAll(List.of(("funcionar funciona funcionava trabalhar trabalha rodar gerar geram produzir pena falo fala conversa meta metas falta faltou faltando falar falando conta contar entrar entra sair achei achar acha andar abrir abre fechar fecha pegar pega levar leva trazer traz jogar joga ganhar ganha perder perde comer comida agua terra ferro ouro cobre carvao "
                + "lava magma gelo bloco blocos porta parede chao telhado perto longe cima baixo frente atras direita esquerda norte leste oeste alto alta baixa forte fraco rapido devagar cheio cheia vazio vazia velho velha bonito bonita feio legal chato dificil facil "
                + "dono dona nome nomes numero amigos servidor mundo mapa portal nether bicho bichos vaca porco galinha ovelha lobo gato cachorro espada arco flecha armadura picareta machado bancada bau baus tubo tubos cabo cabos fio fios tanque fluido oleo combustivel "
                + "ideal fazia faria fizer fiz feito feita vendo ver viu vejo olha olhar ouvir ouvi pensar penso acho achou vontade medo raiva feliz triste sozinho sozinha juntos junto pedir pede peco dar dando deu vir vem vindo indo vamos ficou ficar valer vale "
                + "eles elas deles delas nossos nossas dele dela nele nela pelo pela pelos pelas entre contra desde talvez exato igual diferente mercado correio diario manual implante implantes cirurgia poder poderes chip chips skin armas laser "
                + "their they them than some more most only other over under into just like look take give good fine nice best find found free full empty close open play stop start work works used using here near both been being because before between").split(" ")));
        for (Clue c : CLUES) for (String w : c.key.trim().split(" ")) COMMON.add(w);
    }

    private AiUnderstanding() {}

    /** Distancia de Damerau-Levenshtein: letras trocadas, faltando, sobrando ou invertidas. */
    public static int distance(String a, String b) {
        int la = a.length(), lb = b.length();
        if (Math.abs(la - lb) > 2) return 99;
        int[][] d = new int[la + 1][lb + 1];
        for (int i = 0; i <= la; i++) d[i][0] = i;
        for (int j = 0; j <= lb; j++) d[0][j] = j;
        for (int i = 1; i <= la; i++) for (int j = 1; j <= lb; j++) {
            d[i][j] = Math.min(Math.min(d[i - 1][j], d[i][j - 1]) + 1, d[i - 1][j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
        }
        return d[la][lb];
    }

    private static final Pattern TURN = Pattern.compile("\\b(turn|switch) (?!on\\b|off\\b)(.{1,40}?) (on|off)\\b");

    /** Frase limpa: sem acento, sem giria, com os erros de digitacao corrigidos. */
    public static String clean(String raw) {
        String t = AiWords.normalize(raw).replaceAll("([a-z])\\1{2,}", "$1");
        if (t.matches("k+|(ha)+h?|(rs)+")) return "haha";
        StringBuilder out = new StringBuilder();
        for (String w : t.split(" ")) {
            String s = SLANG.get(w);
            out.append(s != null ? s : fix(w)).append(' ');
        }
        String c = out.toString().trim();
        Matcher m = TURN.matcher(c);
        c = m.replaceAll("turn $3 $2").replace("switch on", "turn on").replace("switch off", "turn off");
        return c.replaceAll("\\b(?:bota|botar|coloca|colocar|poe|mete) (.{0,30}?)(?:para|pra) (?:rodar|funcionar|trabalhar|gerar)\\b", "liga $1")
                .replaceAll("\\bfaz (.{0,30}?)parar\\b", "desliga $1").replaceAll("^(derruba|derrubar|corta|cortar) (?=tudo|a |o |as |os |usina)", "desliga ").replaceAll("\\s+", " ").trim();
    }

    private static String fix(String w) {
        if (w.length() < 4 || COMMON.contains(w) || w.matches(".*\\d.*") || AiLexicon.vocabulary().contains(AiLexicon.singular(w))) return w;
        // "eu desliguei?", "ele ligava": outro tempo do verbo nao e erro de digitacao, e nunca vira ordem
        if (w.matches("(?:des|re)?(?:lig|ativ|apag|inici|acend)(?:u?ei|ou|eu|aram|eram|ava|avam|aria|ariam|ando|endo|amos|arei|aremos|arem|asse|assem|ado|ada|ados|adas|aste)")) return w;
        for (Clue c : CLUES) if (!c.key.contains(" ") && c.key.length() >= 4 && w.startsWith(c.key)) return w;
        String best = w;
        int near = w.length() >= 8 ? 3 : 2;
        for (String g : GOAL) {
            if (g.length() < 4 || g.charAt(0) != w.charAt(0) && (g.charAt(0) != w.charAt(1) || g.charAt(1) != w.charAt(0))) continue;
            int d = distance(w, g);
            // palavra curta: so letras invertidas ou uma sobrando, para "vida" nao virar outra coisa
            if (g.length() == 4 && !(d == 1 && (w.length() == 5 || sameLetters(w, g)))) continue;
            if (d < near || d == near && d < 3 && best != w && g.compareTo(best) < 0) {
                near = d;
                best = g;
            }
        }
        return best;
    }

    private static boolean sameLetters(String a, String b) {
        char[] x = a.toCharArray(), y = b.toCharArray();
        java.util.Arrays.sort(x);
        java.util.Arrays.sort(y);
        return java.util.Arrays.equals(x, y);
    }

    /** Assuntos com pontos, do mais provavel para o menos. */
    public static List<Map.Entry<Topic, Integer>> topics(String t) {
        Map<Topic, Integer> sum = new EnumMap<>(Topic.class);
        for (Clue c : CLUES) if (AiWords.has(t, c.key)) sum.merge(c.topic, c.points, Integer::sum);
        if (t.matches("(?:oi+|ola+|opa+|eai|e ai|ei|salve|fala|hello|hey|hi|yo|bom dia|boa tarde|boa noite|good morning|coe|iae)(?: (?:ia|ai|gente|mano|amiga|amigo|querida|tudo bem|tudo bom|oi|there))*"))
            sum.merge(Topic.HELLO, 9, Integer::sum);
        return sum.entrySet().stream().sorted(Map.Entry.<Topic, Integer>comparingByValue().reversed()).toList();
    }

    private static final Map<String, Integer> NUMBERS = Map.ofEntries(Map.entry("primeira", 1), Map.entry("primeiro", 1), Map.entry("first", 1), Map.entry("segunda", 2), Map.entry("segundo", 2), Map.entry("second", 2),
            Map.entry("terceira", 3), Map.entry("terceiro", 3), Map.entry("third", 3), Map.entry("quarta", 4), Map.entry("quarto", 4), Map.entry("quinta", 5), Map.entry("quinto", 5),
            Map.entry("dois", 2), Map.entry("duas", 2), Map.entry("tres", 3), Map.entry("quatro", 4), Map.entry("cinco", 5), Map.entry("seis", 6));

    /** Numeros citados, em algarismo ou por extenso, na ordem. */
    public static List<Integer> numbers(String t) {
        List<Integer> out = new ArrayList<>();
        for (String w : t.split(" ")) {
            Integer n = w.matches("\\d{1,3}") ? Integer.valueOf(w) : NUMBERS.get(w);
            if (n != null && !out.contains(n)) out.add(n);
        }
        return out;
    }

    static boolean isNumber(String w) { return w.matches("\\d{1,3}") || NUMBERS.containsKey(w); }
}
