package com.modtek.ai;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Leitura das frases do jogador, por palavra inteira: "para mim" nao e "parar", "noite" nao contem "oi" e
 * "nao desliga" nao e uma ordem de desligar.
 */
public final class AiWords {
    private static final String ON = "liga|ligar|ligue|religa|religar|religue|ativa|ativar|ative|inicia|iniciar|inicie|acende|acender|acenda|start|turn on|enable";
    private static final String OFF = "desliga|desligar|desligue|desativa|desativar|desative|apaga|apagar|apague|pare|parar|stop|shutdown|shut down|turn off|disable";
    private static final String OTHER = "constroi|construir|construa|build|cancel\\w*|remov\\w*|limp\\w*|paus\\w*|retom\\w*|otimiz\\w*|overclock|delet\\w*";

    private static final Pattern P_ON = Pattern.compile("\\b(?:" + ON + ")\\b");
    private static final Pattern P_OFF = Pattern.compile("\\b(?:" + OFF + ")\\b");
    private static final Pattern P_RULE_ON = Pattern.compile("\\b(?:" + ON + "|abre|abrir|abra)\\b");
    private static final Pattern P_RULE_OFF = Pattern.compile("\\b(?:" + OFF + "|fecha|fechar|feche)\\b");
    /** "para" so e verbo no comeco da frase ("para a turbina") ou seguido do alvo numa regra ("... para tudo"). */
    private static final Pattern P_PARA = Pattern.compile("^(?:ia |por favor )*para (?!mim|que|onde|quem|isso|qual|voce)");
    private static final Pattern P_RULE_PARA = Pattern.compile("\\bpara (?:tudo|todas|todos|as usinas|os geradores)\\b");
    private static final Pattern P_NEG = Pattern.compile("\\b(?:nao|nunca|jamais|dont|don t|do not|not)\\s+(?:\\w+\\s+){0,2}?(?:" + ON + "|" + OFF + "|" + OTHER + ")\\b");
    private static final Pattern P_WHY = Pattern.compile("\\b(?:por que|porque|pq|why)\\b");
    private static final Pattern P_YES = Pattern.compile("^(?:ia )?(?:sim|s|yes|y|confirmo|confirma|confirmar|pode|pode sim|sim pode|sim confirmo)$");

    private AiWords() {}

    /** Minusculas, sem acento nem pontuacao, um espaco entre palavras. */
    public static String normalize(String raw) {
        String s = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return s.replaceAll("[^a-z0-9_\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    /**
     * A chave aparece no comeco de uma palavra? A ultima palavra da chave vale como radical ("energ" acha "energia"),
     * menos quando tem ate 3 letras ou a chave termina em espaco: ai precisa ser a palavra inteira.
     */
    public static boolean has(String text, String key) {
        String k = key.trim();
        if (k.isEmpty()) return false;
        boolean whole = key.endsWith(" ") || k.length() - (k.lastIndexOf(' ') + 1) <= 3;
        for (int i = text.indexOf(k); i >= 0; i = text.indexOf(k, i + 1)) {
            int end = i + k.length();
            if ((i == 0 || text.charAt(i - 1) == ' ') && (!whole || end == text.length() || text.charAt(end) == ' ')) return true;
        }
        return false;
    }

    public static boolean hasAny(String text, String... keys) {
        for (String k : keys) if (has(text, k)) return true;
        return false;
    }

    public static boolean wantsOn(String t) { return P_ON.matcher(t).find(); }

    public static boolean wantsOff(String t) { return P_OFF.matcher(t).find() || P_PARA.matcher(t).find(); }

    static boolean ruleOn(String t) { return P_RULE_ON.matcher(t).find(); }

    static boolean ruleOff(String t) { return P_RULE_OFF.matcher(t).find() || !ruleOn(t) && P_RULE_PARA.matcher(t).find(); }

    /** "nao desliga", "nunca liga a usina 2"... */
    public static boolean negated(String t) { return P_NEG.matcher(t).find(); }

    /** "por que a turbina nao liga?" e pergunta, nao ordem. */
    public static boolean asksWhy(String t) { return P_WHY.matcher(t).find(); }

    public static boolean yes(String raw) { return P_YES.matcher(normalize(raw)).matches(); }

    /** O que aparece no chat: a senha digitada nunca fica a vista. */
    public static String hidePassword(String raw) {
        return raw.replaceAll("(?i)(senha|password)\\s+.+", "$1 ••••");
    }
}
