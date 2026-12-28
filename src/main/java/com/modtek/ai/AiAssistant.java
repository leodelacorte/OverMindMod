package com.modtek.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.modtek.ai.brain.AiMemory;
import com.modtek.ai.brain.AiMind;
import com.modtek.ai.brain.AiSenses;
import com.modtek.ai.brain.AiUnderstanding;
import com.modtek.datacenter.HardwarePart;
import com.modtek.datacenter.os.OsState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Assistente de IA 100% offline, gratuito e local (zero APIs externas).
 * Compreende linguagem natural em portugues e ingles por normalizacao de acentos,
 * intencoes e sinonimos, escalando habilidades reais de v1.0 ate v4.0.
 */
public final class AiAssistant {
    private static final Pattern NUMBER = Pattern.compile("\\d+");
    /** Memoria curta de sessao por rede: ultima usina mencionada ("desliga ela", "quanto ela gera?"). */
    private static final Map<String, Integer> LAST_PLANT = new ConcurrentHashMap<>();

    private AiAssistant() {}

    /** O que o comando pediu para fazer no mundo (alem de responder). */
    public enum Effect { NONE, TOGGLE_AUTO, START_ALL, STOP_ALL, START_ONE, STOP_ONE, BUILD_STRUCTURE, BUILD_SIM, PAUSE_BUILD, RESUME_BUILD, CANCEL_BUILD, BUILD_STATUS, CAMERA_STATUS, OVERCLOCK, USE_POWER, ADD_RULE, LIST_RULES, DEL_RULE, CLEAR_RULES, SHOW_MEMORY, SEARCH_SITES, SET_PASSWORD, CLEAR_PASSWORD, ENTER_PASSWORD, POST_GUESTBOOK, READ_GUESTBOOK, SUGGEST, SHOW_RECIPE, QUIET, TALK, GREET, SET_GOAL, SHOW_GOAL, DROP_GOAL, FORECAST, REMEMBER;

        /** Mexe na rede de alguem: so com permissao (dono, ou quem entrou com a senha). */
        public boolean changesNetwork() {
            return switch (this) {
                case NONE, BUILD_STATUS, CAMERA_STATUS, LIST_RULES, SHOW_MEMORY, SEARCH_SITES, ENTER_PASSWORD, POST_GUESTBOOK, READ_GUESTBOOK, SUGGEST, SHOW_RECIPE, GREET, SHOW_GOAL, FORECAST, REMEMBER -> false;
                default -> true;
            };
        }
    }

    public record Reply(List<Component> lines, Effect effect, int index, String blueprintId) {
        public Reply(List<Component> lines, Effect effect, int index) {
            this(lines, effect, index, "");
        }
    }

    private static Component line(String key, Object... args) {
        return Component.translatable("ai.modtek.tag").append(" ").append(Component.translatable(key, args));
    }

    private static String normalize(String raw) {
        return AiWords.normalize(raw);
    }

    private static boolean hasAny(String s, String... keys) {
        return AiWords.hasAny(s, keys);
    }

    private static boolean fuzzyHas(String text, String keyword) {
        if (text.contains(keyword)) return true;
        if (keyword.length() < 5) return false;
        int max = keyword.length() >= 8 ? 2 : 1;
        for (String w : text.split(" ")) {
            if (w.length() >= 4 && AiUnderstanding.distance(w, keyword) <= max) return true;
        }
        return false;
    }

    /** Aplica o tom e o prefixo do Chip de Personalidade instalado sem alterar o efeito/comando. */
    public static Reply withPersonality(Reply reply, AiPersonality personality, boolean trouble) {
        AiPersonality p = personality != null ? personality : AiPersonality.ANALYST;
        if (p == AiPersonality.ANALYST || reply.lines().isEmpty()) return reply;
        List<Component> styled = new ArrayList<>(reply.lines().size());
        for (int i = 0; i < reply.lines().size(); i++) {
            Component c = reply.lines().get(i);
            if (i == 0) {
                styled.add(p.prefix().withStyle(p.chatColor).append(c));
            } else if (i == reply.lines().size() - 1) {
                styled.add(c.copy().append(" ").append(p.flavor(trouble).copy().withStyle(p.chatColor)));
            } else {
                styled.add(c);
            }
        }
        return new Reply(styled, reply.effect(), reply.index(), reply.blueprintId());
    }

    public static List<Reply> answerAll(String raw, int version, OsState s, AiPersonality personality) {
        return answerAll(raw, version, s, personality, new AiMemory(), null);
    }

    /** A conversa completa: com memoria do jogador, sentidos da base e o tom do chip. */
    public static List<Reply> answerAll(String raw, int version, OsState s, AiPersonality personality, AiMemory memory, @javax.annotation.Nullable AiSenses senses) {
        boolean trouble = s.hotRacks() > 0 || s.temp() >= 80 || s.totalOutput() < s.draw();
        return AiMind.think(raw, version, s, memory, senses).stream().map(r -> withPersonality(r, personality, trouble)).toList();
    }

    /** Igual a {@link #answer}, com ate tres pedidos na mesma frase. */
    public static List<Reply> answerAll(String raw, int version, OsState s) {
        return AiMind.think(raw, version, s, new AiMemory(), null);
    }

    /**
     * Projeto da biblioteca que o pedido descreve. {@code strict} (o pedido tambem bate com uma obra propria da IA):
     * so vale com 2+ palavras, todas escritas certas; senao usa a busca que aceita erro de digitacao.
     */
    @javax.annotation.Nullable
    private static com.modtek.simulation.Simulation findSim(String what, boolean strict) {
        if (what.isEmpty()) return null;
        String[] words = what.split(" ");
        com.modtek.simulation.Simulation fuzzy = null;
        for (com.modtek.simulation.Simulation s : com.modtek.simulation.SimulationManager.all()) {
            if (s.id().startsWith("construcoes_da_ia/") || s.id().startsWith("cirurgias_e_poderes/")) continue;
            String text = normalize(s.searchText());
            boolean exact = true;
            for (String w : words) exact &= text.contains(w);
            if (exact && (!strict || words.length >= 2)) return s;
            if (fuzzy == null && s.matches(what)) fuzzy = s;
        }
        return strict ? null : fuzzy;
    }

    /** Uma resposta, sem memoria nem visao da base (testes e perguntas soltas). */
    public static Reply answer(String raw, int version, OsState s) {
        return answerAll(raw, version, s).get(0);
    }

    /**
     * Base de respostas prontas por palavra-chave. {@code t} = frase ja limpa.
     * @param always responder mesmo sem entender; senao devolve null
     */
    public static Reply classic(String raw, String t, int version, OsState s, boolean always) {
        List<Component> out = new ArrayList<>();
        if (version <= 0) {
            out.add(line("ai.modtek.old.0"));
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Saudacoes e ajuda
        if (hasAny(t, "oi", "ola", "salve", "eai", "hello", "hey") && t.length() <= 14) {
            out.add(line("ai.modtek.old.1", version, s.network()));
            out.add(line("ai.modtek.old.2"));
            return new Reply(out, Effect.GREET, -1);
        }
        if (hasAny(t, "ajuda", "help", "comando", "o que voce faz", "oq vc faz", "funcoes")) {
            out.add(line("ai.modtek.old.3", version));
            out.add(line("ai.modtek.old.4"));
            out.add(line("ai.modtek.old.5"));
            if (version >= 2) out.add(line("ai.modtek.old.6"));
            if (version >= 2) out.add(line("ai.modtek.old.7"));
            if (version >= 2) out.add(line("ai.modtek.old.8"));
            if (version >= 3) out.add(line("ai.modtek.old.9"));
            out.add(line("ai.modtek.old.10"));
            if (version >= 4) out.add(line("ai.modtek.old.11"));
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- "nao desliga": ordem negada nao faz nada ("por que nao liga?" e pergunta e segue para o diagnostico)
        boolean why = AiWords.asksWhy(t), privateText = hasAny(t, "recado", "senha", "password");
        if (!why && !privateText && AiWords.negated(t)) {
            return new Reply(List.of(Component.translatable("message.modtek.ai.negated")), Effect.NONE, -1);
        }

        // ---- Memoria persistente de incidentes (v1.0+)
        if (hasAny(t, "historico", "incidente", "memoria", "eventos recentes", "ultimos eventos")) {
            return new Reply(List.of(line("ai.modtek.old.12")), Effect.SHOW_MEMORY, -1);
        }

        // ---- Diagnostico por sintoma (Fase 4)
        if (hasAny(t, "acelerador parou", "acelerador desligou", "deu quench", "quench")) {
            out.add(line("ai.modtek.old.13"));
            out.add(line("ai.modtek.old.14"));
            out.add(line("ai.modtek.old.15"));
            out.add(line("ai.modtek.old.16"));
            return new Reply(out, Effect.NONE, -1);
        }
        if (hasAny(t, "pc sem sinal", "sem sinal", "erro 503", "sem rede")) {
            out.add(line("ai.modtek.old.17"));
            out.add(line("ai.modtek.old.18"));
            out.add(line("ai.modtek.old.19"));
            out.add(line("ai.modtek.old.20"));
            return new Reply(out, Effect.NONE, -1);
        }
        if (hasAny(t, "corpo expirou", "perdi meu corpo", "corpo perdido", "como voltar humano")) {
            out.add(line("ai.modtek.old.21"));
            out.add(line("ai.modtek.old.22"));
            out.add(line("ai.modtek.old.23"));
            return new Reply(out, Effect.NONE, -1);
        }
        if (hasAny(t, "camera degradada", "sinal degradado", "camera travando")) {
            out.add(line("ai.modtek.old.24"));
            out.add(line("ai.modtek.old.25"));
            out.add(line("ai.modtek.old.26"));
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Companhia: sugestoes e silencio
        if (hasAny(t, "fica quiet", "fique quiet", "cala a boca", "nao fale", "para de falar", "be quiet", "stop talking")) return new Reply(List.of(), Effect.QUIET, -1);
        if (hasAny(t, "pode falar", "volta a falar", "fala comigo", "talk to me")) return new Reply(List.of(), Effect.TALK, -1);
        if (hasAny(t, "o que eu faco", "o que faco", "o que fazer", "sugest", "sugere", "sugira", "me da uma ideia", "alguma ideia", "proximo projeto", "proximo passo", "what should i do", "suggest", "what now", "next project"))
            return new Reply(List.of(), Effect.SUGGEST, -1);

        // ---- Internet tek:// v2: busca global, senha/firewall e mural de recados entre jogadores
        if (hasAny(t, "buscar site", "busca site", "tek busca", "sites online", "diretorio", "pesquisar site")) {
            String q = t.replaceAll(".*?(buscar site|busca site|tek busca|sites online|diretorio|pesquisar site)", "").trim();
            return new Reply(List.of(line("ai.modtek.old.27", (q.isEmpty() ? "" : " '" + q + "'"))), Effect.SEARCH_SITES, -1, q);
        }
        if (hasAny(t, "remover senha", "tirar senha", "apagar senha", "desbloquear rede")) {
            return new Reply(List.of(line("ai.modtek.old.28")), Effect.CLEAR_PASSWORD, -1);
        }
        if (hasAny(t, "definir senha", "colocar senha", "proteger rede", "mudar senha", "set senha")) {
            String pw = raw.trim().replaceAll("(?i).*?(definir senha|colocar senha|proteger rede|mudar senha|set senha)\\s*", "").trim();
            if (pw.length() < 3) return new Reply(List.of(line("ai.modtek.old.29")), Effect.NONE, -1);
            return new Reply(List.of(line("ai.modtek.old.30")), Effect.SET_PASSWORD, -1, pw);
        }
        if (t.startsWith("senha") || t.startsWith("password") || hasAny(t, "entrar senha", "entrar com senha", "usar senha", "digitar senha")) {
            String pw = raw.trim().replaceAll("(?i)^.*?(senha|password)\\s*", "").trim();
            if (pw.isEmpty()) return new Reply(List.of(Component.translatable("message.modtek.net.password_help")), Effect.NONE, -1);
            return new Reply(List.of(), Effect.ENTER_PASSWORD, -1, pw);
        }
        if (hasAny(t, "ver recados", "ler recados", "mural", "recados", "guestbook")) {
            return new Reply(List.of(line("ai.modtek.old.31")), Effect.READ_GUESTBOOK, -1);
        }
        if (hasAny(t, "deixar recado", "postar recado", "novo recado", "manda recado", "recado ")) {
            String msg = raw.trim().replaceAll("(?i).*?(deixar recado|postar recado|novo recado|manda recado|recado)\\s*", "").trim();
            if (msg.isEmpty()) return new Reply(List.of(line("ai.modtek.old.32")), Effect.NONE, -1);
            return new Reply(List.of(line("ai.modtek.old.33")), Effect.POST_GUESTBOOK, -1, msg);
        }

        // ---- Regras automaticas "se X entao Y" (v2.0+)
        if (hasAny(t, "listar regras", "minhas regras", "ver regras", "regras ativas")) {
            return new Reply(List.of(line("ai.modtek.old.34")), Effect.LIST_RULES, -1);
        }
        if (hasAny(t, "limpar regras", "apagar todas regras", "remover todas regras")) {
            return new Reply(List.of(line("ai.modtek.old.35")), Effect.CLEAR_RULES, -1);
        }
        if (hasAny(t, "apagar regra", "remover regra", "deletar regra", "apaga regra")) {
            Matcher mr = NUMBER.matcher(t);
            if (mr.find()) {
                int idx = Integer.parseInt(mr.group()) - 1;
                return new Reply(List.of(line("ai.modtek.old.36", (idx + 1))), Effect.DEL_RULE, idx);
            }
            return new Reply(List.of(line("ai.modtek.old.37")), Effect.NONE, -1);
        }
        AiRuleEngine.Rule parsedRule = why ? null : AiRuleEngine.parse(t);
        if (parsedRule != null) {
            if (version < 2) {
                return new Reply(List.of(line("ai.modtek.old.38")), Effect.NONE, -1);
            }
            return new Reply(List.of(line("ai.modtek.old.39", parsedRule.describe())), Effect.ADD_RULE, -1, t);
        }

        if (hasAny(t, "overclock", "turbo")) {
            if (version < 3) return new Reply(List.of(line("ai.modtek.old.40")), Effect.NONE, -1);
            return new Reply(List.of(line("ai.modtek.old.41")), Effect.OVERCLOCK, -1);
        }

        // ---- Câmeras de Segurança (v2.0+) — ignora perguntas ("como funciona...") para não dar falso-positivo
        boolean isQuestion = hasAny(t, "como ", "oque ", "o que ", "funciona", "receita", "craft", "serve", "explica");
        if (!isQuestion && hasAny(t, "camera", "cameras", "seguranca", "invasor")) {
            return new Reply(List.of(line("ai.modtek.old.42")), Effect.CAMERA_STATUS, -1);
        }

        // ---- IA Arquiteta / Drone Construtor (v2.0+)
        if (hasAny(t, "listar obras", "que voce constroi", "o que constroi", "blueprints", "projetos")) {
            out.add(line("ai.modtek.old.43"));
            for (com.modtek.ai.builder.AiBlueprintLibrary.Blueprint bp : com.modtek.ai.builder.AiBlueprintLibrary.all()) {
                out.add(Component.translatable("ai.modtek.old.plan", bp.displayName(), bp.sizeLabel(), bp.minAiVersion()));
            }
            return new Reply(out, Effect.NONE, -1);
        }
        if (hasAny(t, "status da obra", "progresso da obra", "como ta a obra", "obra atual")) {
            out.add(line("ai.modtek.old.44"));
            return new Reply(out, Effect.BUILD_STATUS, -1);
        }
        if (hasAny(t, "pausar obra", "pausa obra", "parar obra")) {
            return new Reply(List.of(line("ai.modtek.old.45")), Effect.PAUSE_BUILD, -1);
        }
        if (hasAny(t, "retomar obra", "continuar obra", "continua obra")) {
            return new Reply(List.of(line("ai.modtek.old.46")), Effect.RESUME_BUILD, -1);
        }
        if (hasAny(t, "cancelar obra", "cancela obra", "abortar obra")) {
            return new Reply(List.of(line("ai.modtek.old.47")), Effect.CANCEL_BUILD, -1);
        }
        if (!hasAny(t, "como ") && hasAny(t, "constroi", "construir", "build", "faz uma ", "faz um ", "fazer uma ", "fazer um ", "criar uma ", "cria uma ")) {
            String bpId = null;
            if (hasAny(t, "meu blueprint", "blueprint", "minha estrutura", "replica", "meu projeto")) {
                List<com.modtek.simulation.Simulation> mine = com.modtek.simulation.SimulationManager.all().stream()
                        .filter(x -> x.id().startsWith(com.modtek.simulation.PlayerProjects.FOLDER + "/")).toList();
                if (mine.isEmpty()) return new Reply(List.of(line("ai.modtek.old.48")), Effect.NONE, -1);
                if (version < com.modtek.simulation.AutoBuilder.MIN_AI) return new Reply(List.of(line("ai.modtek.old.49", com.modtek.simulation.AutoBuilder.MIN_AI)), Effect.NONE, -1);
                com.modtek.simulation.Simulation last = mine.get(mine.size() - 1);
                return new Reply(List.of(line("ai.modtek.old.50", last.name(), last.blocks().size())), Effect.BUILD_SIM, -1, last.id());
            }
            if (hasAny(t, "casa moderna", "moderna")) bpId = "casa_moderna";
            else if (hasAny(t, "casa", "cabana", "madeira")) {
                bpId = hasAny(t, "farm", "estacao", "arvore") ? "farm_madeira" : "casa_madeira";
            } else if (hasAny(t, "galpao", "fabrica", "industrial")) bpId = "galpao_fabrica";
            else if (hasAny(t, "torre", "antena", "uplink")) bpId = "torre_antena";
            else if (hasAny(t, "trigo", "plantacao", "colheita", "ceifadeira")) bpId = "farm_trigo";
            else if (hasAny(t, "pedra", "cobble", "broca", "gerador de pedra")) bpId = "farm_pedra";

            // Fase 6: qualquer projeto da Biblioteca de Simulacoes, erguido pelo Projetor Holografico
            String what = t.replaceAll("\\b(constroi|construir|build|faz|fazer|criar|cria|uma|um|a|o|as|os|de|do|da|dos|das|pra|para|mim|por|favor|ia)\\b", " ")
                    .replaceAll("\\s+", " ").trim();
            com.modtek.simulation.Simulation sim = findSim(what, bpId != null);
            if (sim != null) {
                if (version < com.modtek.simulation.AutoBuilder.MIN_AI) {
                    out.add(line("ai.modtek.old.51", com.modtek.simulation.AutoBuilder.MIN_AI));
                    return new Reply(out, Effect.NONE, -1);
                }
                out.add(line("ai.modtek.old.50", sim.name(), sim.blocks().size()));
                return new Reply(out, Effect.BUILD_SIM, -1, sim.id());
            }

            if (bpId != null) {
                com.modtek.ai.builder.AiBlueprintLibrary.Blueprint bp = com.modtek.ai.builder.AiBlueprintLibrary.byId(bpId);
                if (bp != null) {
                    if (version < bp.minAiVersion()) {
                        out.add(line("ai.modtek.old.53", bp.displayName(), bp.minAiVersion()));
                        return new Reply(out, Effect.NONE, -1);
                    }
                    out.add(line("ai.modtek.old.54", bp.displayName(), bp.blocks().size()));
                    return new Reply(out, Effect.BUILD_STRUCTURE, -1, bpId);
                }
            }
        }

        // ---- Progresso / ETA de treino da IA (v1.0+)
        boolean asksTrainEta = hasAny(t, "tempo do treino", "tempo de treino", "progresso do treino", "esta treinando", "eta")
                || (hasAny(t, "quanto falta", "falta quanto", "progresso", "treinando")
                    && (hasAny(t, "treino", "treinar", "treinando", "acabar", "terminar")
                        || (s.trainingTarget() > 0 && !hasAny(t, "ram", "vram", "disco", "rack"))));
        if (asksTrainEta) {
            if (s.trainingTarget() > 0) {
                int sec = s.trainingEtaSec();
                String eta = sec >= 60 ? (sec / 60) + "m " + (sec % 60) + "s" : sec + "s";
                out.add(line("ai.modtek.old.55", AiVersion.byId(s.trainingTarget()).label(), s.trainingPct(), eta));
            } else {
                out.add(line("ai.modtek.old.56", version));
            }
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Base de conhecimento completa de receitas, recursos e mecanicas (v1.0+)
        if (hasAny(t, "como", "receita", "fazer", "craft", "conectar", "funciona", "onde", "achar", "requisito", "precisa", "falta", "explica", "serve")) {
            if (hasAny(t, "titanio", "titanium")) {
                out.add(line("ai.modtek.old.57"));
                out.add(line("ai.modtek.old.58"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "zinco", "zinc")) {
                out.add(line("ai.modtek.old.59"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "estanho", "tin")) {
                out.add(line("ai.modtek.old.60"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "silicio", "silicon")) {
                out.add(line("ai.modtek.old.61"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "piezo", "cristal", "vibracao")) {
                out.add(line("ai.modtek.old.62"));
                out.add(line("ai.modtek.old.63"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (fuzzyHas(t, "acelerador") || hasAny(t, "quench", "particula", "isotopo")) {
                out.add(line("ai.modtek.old.64"));
                out.add(line("ai.modtek.old.65"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "criogen", "cryo", "refrigerante", "gelo")) {
                out.add(line("ai.modtek.old.66"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "eletroquim", "acido", "reciclador")) {
                out.add(line("ai.modtek.old.67"));
                out.add(line("ai.modtek.old.68"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "reator de arco", "arco", "gas nobre", "argonio", "neonio")) {
                out.add(line("ai.modtek.old.69"));
                out.add(line("ai.modtek.old.70"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "cristaliz", "torre")) {
                out.add(line("ai.modtek.old.71"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "supercrit", "vortice")) {
                out.add(line("ai.modtek.old.72"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "ups", "nobreak", "queda", "blackout")) {
                out.add(line("ai.modtek.old.73"));
                out.add(line("ai.modtek.old.74"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "quarry", "mineradora", "laser")) {
                out.add(line("ai.modtek.old.75"));
                out.add(line("ai.modtek.old.76"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "sintetizador", "materia", "duplicar", "replicar")) {
                out.add(line("ai.modtek.old.77"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "drone", "scanner", "blueprint", "casa", "galpao", "obra")) {
                out.add(line("ai.modtek.old.78"));
                out.add(line("ai.modtek.old.79"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "torno", "cnc", "forno", "inducao", "peltier", "turbina", "eolica")) {
                out.add(line("ai.modtek.old.80"));
                out.add(line("ai.modtek.old.81"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "camera", "invasor", "seguranca")) {
                out.add(line("ai.modtek.old.82"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "cimatica", "eco", "fotonica", "diapasao", "prisma", "poder")) {
                out.add(line("ai.modtek.old.83"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "rack", "servidor")) {
                out.add(line("ai.modtek.old.84"));
                out.add(line("ai.modtek.old.85"));
                out.add(line("ai.modtek.old.86"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "site", "web", "editor", "navegador")) {
                out.add(line("ai.modtek.old.87"));
                out.add(line("ai.modtek.old.88"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "mesa", "pc", "gabinete", "teclado")) {
                out.add(line("ai.modtek.old.89"));
                out.add(line("ai.modtek.old.90"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "tubo", "pipe", "automacao", "automatizar")) {
                out.add(line("ai.modtek.old.91"));
                out.add(line("ai.modtek.old.92"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "implante", "cirurg", "camera cirurgica", "camara cirurgica", "endgame")) {
                out.add(line("ai.modtek.old.93"));
                out.add(line("ai.modtek.old.94"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "v2", "v3", "v4", "treinar", "evoluir")) {
                int target = t.contains("v4") ? 4 : t.contains("v3") ? 3 : 2;
                AiVersion ver = AiVersion.byId(target);
                out.add(line("ai.modtek.old.95", ver.label(), HardwarePart.gb(ver.ram), HardwarePart.gb(ver.vram), HardwarePart.gb(ver.storage), ver.racks));
                return new Reply(out, Effect.NONE, -1);
            }
        }

        // ---- Memoria de sessao: "quanto ela gera?" / "qual o status dela?"
        if (hasAny(t, "quanto ela", "status dela", "sobre ela", "essa usina")) {
            Integer last = LAST_PLANT.get(s.network());
            if (last != null && last >= 0 && last < s.plants().size()) {
                OsState.Plant p = s.plants().get(last);
                BlockPos bp = BlockPos.of(p.pos());
                out.add(line("ai.modtek.old.96", p.name(), p.output(), Component.translatable(p.running() ? "ai.modtek.old.running" : "ai.modtek.old.stopped"), bp.getX(), bp.getY(), bp.getZ()));
                return new Reply(out, Effect.NONE, -1);
            }
        }

        // ---- Analista de Hardware (v1.0+): aponta o maior gargalo real do cluster/rack
        if (hasAny(t, "analisa meu rack", "analisar rack", "analisa rack", "qual peca trocar", "gargalo", "benchmark", "meu hardware")) {
            out.add(line("ai.modtek.old.97", s.network(), version));
            int netFe = s.totalOutput() - s.draw();
            if (s.hotRacks() > 0) {
                out.add(line("ai.modtek.old.98", s.hotRacks()));
            } else if (s.temp() >= 80f) {
                out.add(line("ai.modtek.old.99", Math.round(s.temp())));
            }
            if (netFe < 0) {
                out.add(line("ai.modtek.old.100", netFe));
            }
            if (s.racks() >= 2 && s.link() <= 1 && s.latency() >= 3) {
                out.add(line("ai.modtek.old.101", s.latency()));
            }
            if (version < 4) {
                AiVersion next = AiVersion.byId(version + 1);
                if (s.runningRacks() < next.racks) out.add(line("ai.modtek.old.102", (next.racks - s.runningRacks()), next.label()));
                else if (s.ram() < next.ram) out.add(line("ai.modtek.old.103", HardwarePart.gb(next.ram - s.ram()), next.label()));
                else if (s.vram() < next.vram) out.add(line("ai.modtek.old.104", HardwarePart.gb(next.vram - s.vram()), next.label()));
                else if (s.storage() < next.storage) out.add(line("ai.modtek.old.105", HardwarePart.gb(next.storage - s.storage()), next.label()));
                else out.add(line("ai.modtek.old.106", next.label()));
            } else {
                out.add(line("ai.modtek.old.107", HardwarePart.gb(s.ram()), HardwarePart.gb(s.vram()), s.cpu()));
            }
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Proximo passo / evolucao inteligente (v1.0+)
        if (hasAny(t, "proximo passo", "next step", "o que fazer", "oq fazer", "evoluir agora")) {
            if (version >= 4) {
                out.add(line("ai.modtek.old.108"));
            } else {
                AiVersion next = AiVersion.byId(version + 1);
                long dRam = Math.max(0, next.ram - s.ram());
                long dVram = Math.max(0, next.vram - s.vram());
                long dDisk = Math.max(0, next.storage - s.storage());
                int dRacks = Math.max(0, next.racks - s.runningRacks());
                if (dRam == 0 && dVram == 0 && dDisk == 0 && dRacks == 0) {
                    out.add(line("ai.modtek.old.109", next.label()));
                } else {
                    out.add(line("ai.modtek.old.110", next.label()));
                    if (dRacks > 0) out.add(line("ai.modtek.old.111", dRacks));
                    if (dRam > 0) out.add(line("ai.modtek.old.112", HardwarePart.gb(dRam)));
                    if (dVram > 0) out.add(line("ai.modtek.old.113", HardwarePart.gb(dVram)));
                    if (dDisk > 0) out.add(line("ai.modtek.old.114", HardwarePart.gb(dDisk)));
                }
            }
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Controle remoto de usinas (v3.0+)
        boolean wantsOn = !why && AiWords.wantsOn(t), wantsOff = !why && AiWords.wantsOff(t);
        if (wantsOn && wantsOff) {
            return new Reply(List.of(Component.translatable("message.modtek.ai.on_or_off")), Effect.NONE, -1);
        }
        if (wantsOn || wantsOff) {
            boolean on = wantsOn && !wantsOff;
            if (version < 3) {
                out.add(line("ai.modtek.old.115"));
                return new Reply(out, Effect.NONE, -1);
            }
            if (hasAny(t, "tudo", "todas", "todos", "all")) {
                out.add(line(on ? "ai.modtek.old.on_all" : "ai.modtek.old.off_all"));
                return new Reply(out, on ? Effect.START_ALL : Effect.STOP_ALL, -1);
            }
            // Match by pronoun ("desliga ela") using session memory!
            if (hasAny(t, " ela", " essa", " aquela") || t.endsWith("ela") || t.endsWith("essa")) {
                Integer last = LAST_PLANT.get(s.network());
                if (last != null && last >= 0 && last < s.plants().size()) {
                    out.add(line("ai.modtek.old.117", Component.translatable(on ? "ai.modtek.old.on" : "ai.modtek.old.off"), s.plants().get(last).name()));
                    return new Reply(out, on ? Effect.START_ONE : Effect.STOP_ONE, last);
                }
            }
            // Match by number ("usina 2")
            Matcher m = NUMBER.matcher(t);
            if (m.find()) {
                int idx = Integer.parseInt(m.group()) - 1;
                if (idx >= 0 && idx < s.plants().size()) {
                    LAST_PLANT.put(s.network(), idx);
                    out.add(line("ai.modtek.old.117", Component.translatable(on ? "ai.modtek.old.on" : "ai.modtek.old.off"), s.plants().get(idx).name()));
                    return new Reply(out, on ? Effect.START_ONE : Effect.STOP_ONE, idx);
                }
                out.add(line("ai.modtek.old.119", s.plants().size()));
                return new Reply(out, Effect.NONE, -1);
            }
            // Match by plant type name ("desliga a turbina")
            for (int i = 0; i < s.plants().size(); i++) {
                String pname = normalize(s.plants().get(i).name().getString());
                if ((hasAny(t, "turbina", "eolica", "wind") && hasAny(pname, "turbina", "eolica", "darrieus"))
                        || (hasAny(t, "peltier", "termo") && pname.contains("peltier"))
                        || (hasAny(t, "arco", "arc") && pname.contains("arco"))
                        || (hasAny(t, "supercrit") && pname.contains("supercrit"))
                        || (hasAny(t, "eletroquim") && pname.contains("eletroquim"))
                        || (hasAny(t, "cristal") && pname.contains("cristal"))
                        || (hasAny(t, "acelerador") && pname.contains("acelerador"))) {
                    LAST_PLANT.put(s.network(), i);
                    out.add(line("ai.modtek.old.117", Component.translatable(on ? "ai.modtek.old.on" : "ai.modtek.old.off"), s.plants().get(i).name()));
                    return new Reply(out, on ? Effect.START_ONE : Effect.STOP_ONE, i);
                }
            }
            out.add(line("ai.modtek.old.121"));
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Auto-Pilot / Otimizacao (v4.0)
        if (hasAny(t, "otimiz", "autopilot", "auto pilot", "protecao", "optim")) {
            if (version < 4) {
                out.add(line("ai.modtek.old.122"));
            } else {
                out.add(line(s.autoOpt() ? "ai.modtek.old.auto_off" : "ai.modtek.old.auto_on"));
                return new Reply(out, Effect.TOGGLE_AUTO, -1);
            }
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Diagnostico completo (v2.0+)
        if (why || fuzzyHas(t, "diagnostico") || hasAny(t, "diag", "problema", "erro", "gargalo", "dica", "melhorar", "eficiencia")) {
            if (version < 2) {
                out.add(line("ai.modtek.old.124"));
                return new Reply(out, Effect.NONE, -1);
            }
            long stopped = s.plants().stream().filter(p -> !p.running()).count();
            int net = s.totalOutput() - s.draw();
            out.add(line("ai.modtek.old.125", s.network(), version));
            out.add(line("ai.modtek.old.126", s.runningRacks(), s.racks(), s.hotRacks()));
            out.add(line("ai.modtek.old.127", s.totalOutput(), s.draw(), (net >= 0 ? "+" : ""), net));
            if (s.hotRacks() > 0) out.add(line("ai.modtek.old.128"));
            else if (s.temp() >= 75) out.add(line("ai.modtek.old.129", Math.round(s.temp())));
            else if (net < 0) out.add(line("ai.modtek.old.130"));
            else if (stopped > 0) out.add(line("ai.modtek.old.131", stopped));
            else out.add(line("ai.modtek.old.132"));
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Usinas e coordenadas (v2.0+)
        if (hasAny(t, "usina", "gerador", "plant", "coord", "localiza")) {
            if (version < 2) {
                out.add(line("ai.modtek.old.133", s.totalOutput()));
                return new Reply(out, Effect.NONE, -1);
            }
            out.add(line("ai.modtek.old.134", s.plants().size()));
            int limit = Math.min(12, s.plants().size());
            for (int i = 0; i < limit; i++) {
                OsState.Plant p = s.plants().get(i);
                BlockPos bp = BlockPos.of(p.pos());
                out.add(Component.literal(" " + (i + 1) + ". ").append(p.name()).append(" " + p.output() + "FE/t "
                        + (p.running() ? "ON" : "OFF") + " [" + bp.getX() + "," + bp.getY() + "," + bp.getZ() + "]"));
            }
            if (s.plants().size() > limit) {
                out.add(line("ai.modtek.old.135", (s.plants().size() - limit)));
            }
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Temperatura
        if (hasAny(t, "temp", "calor", "quente", "esquent", "frio", "cool")) {
            int temp = Math.round(s.temp());
            if (s.hotRacks() > 0) out.add(line("ai.modtek.old.136", s.hotRacks(), temp));
            else if (temp >= 75) out.add(line("ai.modtek.old.137", temp));
            else out.add(line("ai.modtek.old.138", temp));
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Energia / Balanco
        if (hasAny(t, "energ", "power", "fe", "gerando", "consumo", "saldo")) {
            int net = s.totalOutput() - s.draw();
            out.add(line("ai.modtek.old.139", s.totalOutput(), s.draw(), (net >= 0 ? "+" : ""), net, s.plants().size()));
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Status geral
        if (hasAny(t, "status", "resumo", "geral", "info")) {
            out.add(line("ai.modtek.old.140", s.network(), version, s.latency(), s.runningRacks(), s.racks(), Math.round(s.temp()), s.totalOutput()));
            return new Reply(out, Effect.NONE, -1);
        }

        // ---- Fallback amigavel com sugestao
        if (!always) return null;
        out.add(line("ai.modtek.old.141", raw.trim()));
        return new Reply(out, Effect.NONE, -1);
    }
}
