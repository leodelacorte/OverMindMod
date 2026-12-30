package com.modtek.ai.brain;

import com.modtek.ai.AiAssistant;
import com.modtek.ai.AiAssistant.Effect;
import com.modtek.ai.AiAssistant.Reply;
import com.modtek.ai.AiRuleEngine;
import com.modtek.ai.AiWords;
import com.modtek.ai.brain.AiMemory.Ask;
import com.modtek.ai.brain.AiMemory.Question;
import com.modtek.ai.brain.AiUnderstanding.Topic;
import com.modtek.datacenter.os.OsState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * O raciocinio da IA, 100% local: entende a frase, lembra da conversa, acha a causa dos problemas e sabe as receitas.
 * O que nao for com ela segue para as respostas prontas de {@link AiAssistant#classic}.
 */
public final class AiMind {
    private static final int CONTROL = 3, CAUSES = 3;

    /** Tipos de usina: pedaco da chave do bloco e as palavras que o jogador usa. */
    private enum Kind {
        WIND("wind_turbine", "turbina eolica turbine wind catavento"), ARC("arc_reactor", "reator arco reactor arc"), ACCELERATOR("accelerator", "acelerador accelerator"),
        SUPERCRITICAL("supercritical", "supercritica supercritico supercritical"), ELECTROCHEM("electrochem", "eletroquimica eletroquimico electrochemical"),
        CRYSTAL("crystallizer", "cristalizacao cristalizador cristalizadora crystallizer crystallization"), PELTIER("peltier", "peltier termoeletrica termoeletrico thermoelectric"),
        PIEZO("piezo_generator", "piezo piezoeletrico vibracao vibration");

        final String key;
        final Set<String> words;

        Kind(String key, String words) {
            this.key = key;
            this.words = new HashSet<>(List.of(words.split(" ")));
        }

        boolean is(OsState.Plant p) {
            if (p.name().getContents() instanceof TranslatableContents t) return t.getKey().contains(key);
            return Arrays.stream(AiWords.normalize(p.name().getString()).split(" ")).anyMatch(words::contains);
        }
    }

    private static final Pattern PRIVATE = Pattern.compile("\\b(?:recados?|mural|guestbook|senha|password|firewall|proteger rede|desbloquear rede|buscar? site|pesquisar site|sites online|tek busca|diretorio)\\b");
    private static final Pattern LEGACY = Pattern.compile("\\b(?:fique? quiet\\w*|cala a boca|nao fale|para de falar|be quiet|stop talking|pode falar|volta a falar|fala comigo|talk to me|overclock|turbo|otimiz\\w*|optim\\w*|auto ?pilot"
            + "|quench|sem sinal|erro 503|sem rede|corpo expirou|perdi meu corpo|corpo perdido|voltar humano|camera degradada|sinal degradado|camera travando|v[1-4]|blueprints?|listar obras|que voce constroi)\\b");
    private static final Pattern BUILD = Pattern.compile("\\b(?:constroi|construa|construir|build|faz uma?|fazer uma?|cria uma?|criar uma?)\\b");
    private static final Pattern RECIPE = Pattern.compile("\\b(?:como (?:eu |se |que )?(?:faz|faco|fazer|fabric\\w*|cri[ao]\\w*|craft\\w*|mont\\w+|constru\\w+|constroi|consig\\w+|consegu\\w+|obt\\w+)|receita|recipe|craft\\w*|ingredientes?|do que e feito"
            + "|how (?:do i|do you|can i|to) (?:make|craft|build|get)|(?:o que|que|quanto|quantos|quantas) (?:e que )?(?:eu )?precis\\w+|(?:o que|quanto|quantos|quantas) (?:me |ainda |que )?falta\\w*|falta\\w* (?:para|pra|pro|quanto|o que)"
            + "|(?:da|dá) (?:para|pra) fazer|(?:posso|consigo) fazer|tenho (?:material|tudo|o suficiente)|quero (?:fazer|uma?|craftar|montar)|faz uma?|fazer uma?|liga de (?!novo|volta|manha|noite|dia|uma vez)|preciso de (?!mais|ajuda))\\b");
    /** Pediu a montagem, nao so a receita do terminal: o cartao abre na construcao em 3D. */
    private static final Pattern BUILT = Pattern.compile("\\b(?:mont\\w+|constru\\w+|constroi|build|built|estrutura|multibloco|structure)\\b");
    private static final Pattern USES = Pattern.compile("\\b(?:(?:para|pra) que serve|serve (?:para|pra)|o que (?:eu )?faco com|onde (?:eu )?uso|used for|what is .+ for)\\b");
    private static final Pattern HOW = Pattern.compile("\\b(?:como (?:que )?(?:funciona|conect\\w*|treina\\w*|usa\\w*|automatiz\\w*)|explica\\w*|o que e|what is an?|how does|onde (?:eu )?(?:acho|achar|encontr\\w*|fica o minerio|nasce)|minerio)\\b");
    private static final Pattern NOT_ORDER = Pattern.compile("^(?:e )?(?:como|how|sera|posso|devo|eu devo|quem|quando|when|who|should|se|vou|preciso|tem que|precisa|vale a pena|o que|what|did|does|do i|eu|alguem|adianta|melhor)\\b(?! quero| preciso que)");
    /** Reclamacao: "a turbina nao liga", "o forno parou", "acabou a luz". */
    private static final Pattern BROKEN = Pattern.compile("\\b(?:parou|pararam|quebrou|travou|morreu|desligou|caiu|estragou|bugou|parado|parada|sem energia|sem luz|acabou a (?:energia|luz)|falta de energia|no power|stopped|not working|doesn t work|died"
            + "|nao (?:(?:esta|quer|consegue|vai|mais|estao) ){0,2}(?:ligando|funciona\\w*|gera\\w*|produz\\w*|roda\\w*|trabalha\\w*|carrega\\w*|anda|derret\\w*))\\b");
    private static final Pattern WONT_START = Pattern.compile("\\b(?!(?:favor|ia|eu|voce|mas|e|entao|ei|oi)\\b)\\w+ nao (?:(?:esta|quer|consegue|vai|mais) ){0,2}(?:liga|ligar|gera|roda|anda|funciona)\\b");
    private static final Pattern POWER = Pattern.compile("\\b(?:sem energia|sem luz|acabou a|falta de energia|no power|energia caiu|caiu a (?:energia|luz)|luz caiu)\\b");
    private static final Pattern STATE = Pattern.compile("\\b(?:esta|estao|quanto|status|gera|gerando|gerou|produz\\w*|situacao|ligad[oa]s?|desligad[oa]s?|funcionando|mostra|info|how|is|are|running|temperatura|onde|fala|saber|sobre|potencia|producao)\\b");
    private static final Pattern THAT = Pattern.compile("\\b(?:el[ae]s?|del[ae]s?|nel[ae]s?|ess[ae]s?|dess[ae]s?|aquel[ae]s?|isso|it|them|that)\\b");
    private static final Pattern ALL = Pattern.compile("\\b(?:tudo|todas|todos|geral|all|every)\\b|\\b(?:toda|todo|inteira|inteiro)$");
    private static final Pattern BUT = Pattern.compile("\\b(?:menos|exceto|fora|tirando|sem ser|but|except)\\b");
    private static final Pattern NEVER_MIND = Pattern.compile("^(?:nao|nenhuma?|deixa|deixa (?:para|pra) la|cancela|esquece|nada|no|none|never mind|nao quero)(?: .{0,12})?$");
    private static final Set<String> ORDER_FILLER = new HashSet<>(List.of(("liga ligar ligue religa religar ativa ativar ative inicia iniciar inicie acende start turn on off desliga desligar desligue desativa desativar desative apaga apagar pare para parar stop shutdown shut down "
            + "disable enable a o as os um uma e ai la ja agora por favor ia pode poderia voce para mim da de do me the and please can could you now rapido logo mano amigo usina usinas gerador geradores plant plants numero n todas todos tudo novo novamente vez tambem again back volta voltar").split(" ")));

    private AiMind() {}

    // ------------------------------------------------------------------ entrada
    /** Uma ou mais respostas (ate tres pedidos na mesma frase). */
    public static List<Reply> think(String raw, int version, OsState s, AiMemory mem, @Nullable AiSenses senses) {
        String t = AiUnderstanding.clean(raw);
        if (version <= 0 || PRIVATE.matcher(AiWords.normalize(raw)).find()) return List.of(AiAssistant.classic(raw, AiWords.normalize(raw), version, s, true));
        if (senses != null && senses.player != null && senses.player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            var factory = com.modtek.factory.FactoryOrders.hear(sl, senses.player.blockPosition(), raw, version);      // pedidos para os bracos
            if (factory != null) return List.of(new Reply(factory, AiAssistant.Effect.NONE, -1));
        }
        Reply production = AiProduction.hear(raw, version, mem, senses);          // antes das metas: "quero X por minuto"
        if (production != null) return List.of(production);
        Reply plan = ahead(raw, t, version);
        if (plan != null) return List.of(plan);
        if (mem.question != null) {
            List<Reply> r = answered(t, version, s, mem, senses);
            if (r != null) return r;
        }
        mem.question = null;
        List<String> parts = parts(t);
        List<Reply> out = new ArrayList<>();
        for (String p : parts) out.addAll(one(raw, p, version, s, mem, senses));
        return out;
    }

    private static final Pattern FORECAST = Pattern.compile("\\b(?:quanto tempo .*(?:dura|resta|acaba)\\w*|(?:vai|vao|pode) (?:acabar|durar|faltar)|quando .*acaba\\w*|previs(?:ao|oes)|prev[ei]\\w*|forecast|run(?:s|ning)? out|how long .*last)\\b");
    /** "usa seu poder", "solta o poder do chip", "use your power"; com pergunta junto, ela so explica. "Power" sozinho e energia. */
    private static final Pattern CHIP_POWER = Pattern.compile("\\b(?:seu|teu) (?:super ?)?poder\\b|\\bpoder d[oa] (?:chip|ia)\\b|\\b(?:usa|use|usar|solta|solte|soltar|ativa|ative|ativar) o poder\\b|\\byour (?:super ?)?power\\b(?! (?:draw|use|usage|consumption|plant|supply))|\\bchip'?s? power\\b"),
            POWER_ASK = Pattern.compile("\\b(?:qual|quais|que|como|what|whats|how|explica|explain)\\b");
    private static final Pattern REMEMBER = Pattern.compile("\\b(?:(?:voce|se) lembra|lembra (?:de|do|da|o que|quando)|lembrancas?|nossa historia|sabe (?:de|sobre) mim|me conhece|(?:do you|you) remember|what do you know about me|our story)\\b");

    /** Metas e previsao (v4) e lembrancas (v2): o que cada versao da IA destrava. */
    @Nullable
    private static Reply ahead(String raw, String t, int version) {
        if (CHIP_POWER.matcher(t).find()) return new Reply(List.of(), Effect.USE_POWER, POWER_ASK.matcher(t).find() ? 1 : 0);
        if (REMEMBER.matcher(t).find()) return version < com.modtek.ai.AiPast.VERSION ? say("ai.modtek.past.version", true) : new Reply(List.of(), Effect.REMEMBER, -1);
        String goal = com.modtek.ai.AiGoals.hear(raw);
        boolean soon = goal == null && FORECAST.matcher(t).find() && !AiWords.hasAny(t, "trein", "training");
        if (goal == null && !soon) return null;
        if (version < com.modtek.ai.AiGoals.VERSION) return say(soon ? "ai.modtek.soon.version" : "ai.modtek.goal.version", true);
        return new Reply(List.of(), soon ? Effect.FORECAST : goal.equals("SHOW") ? Effect.SHOW_GOAL : goal.equals("DROP") ? Effect.DROP_GOAL : Effect.SET_GOAL, -1, soon ? "" : goal);
    }

    /** Separa "desliga tudo e mostra a energia", mas nao "usinas 1 e 3" nem uma regra ou pergunta. */
    private static List<String> parts(String t) {
        if (AiRuleEngine.parse(t) != null || RECIPE.matcher(t).find() || HOW.matcher(t).find() || BROKEN.matcher(t).find() || AiWords.asksWhy(t) || AiWords.negated(t)) return List.of(t);
        List<String> out = new ArrayList<>();
        for (String p : t.split(" (?:e depois|depois|e|and then|and|then) ")) {
            boolean alone = AiWords.wantsOn(p) || AiWords.wantsOff(p) || BUILD.matcher(p).find() || AiUnderstanding.topics(p).stream().anyMatch(e -> e.getValue() >= 3 && e.getKey() != Topic.PLANTS);
            if (out.isEmpty() || alone) out.add(p);
            else out.set(out.size() - 1, out.get(out.size() - 1) + " e " + p);
        }
        boolean first = out.size() < 2 || AiWords.wantsOn(out.get(0)) || AiWords.wantsOff(out.get(0)) || !AiUnderstanding.topics(out.get(0)).isEmpty() || BUILD.matcher(out.get(0)).find();
        return !first ? List.of(t) : out.size() > 3 ? out.subList(0, 3) : out;
    }

    private static List<Reply> one(String raw, String t, int version, OsState s, AiMemory mem, @Nullable AiSenses senses) {
        boolean why = AiWords.asksWhy(t), recipe = RECIPE.matcher(t).find(), how = HOW.matcher(t).find();
        boolean broken = BROKEN.matcher(t).find() || WONT_START.matcher(t).find();
        if (!why && !broken && !recipe && AiWords.negated(t)) return List.of(say("message.modtek.ai.negated", false));
        String fixed = works(t);
        if (fixed != null) return List.of(AiAssistant.classic(raw, fixed, version, s, true));
        if (LEGACY.matcher(t).find() || !why && AiRuleEngine.parse(t) != null && (AiWords.wantsOn(t) || AiWords.wantsOff(t))) {
            Reply r = AiAssistant.classic(raw, t, version, s, false);
            if (r != null) return List.of(r);
        }

        if (t.matches("(?:ia )?para de (?!gerar|funcionar|trabalhar|produzir|rodar).*")) return List.of(talk(Topic.QUIET, raw, version, s, senses));

        // ---- fazer: primeiro as obras do drone ("faz uma casa"), depois as receitas
        if (!t.contains("como ") && BUILD.matcher(t).find()) {
            Reply r = AiAssistant.classic(raw, t, version, s, false);
            if (r != null && r.effect() != Effect.NONE) return List.of(r);
        }
        boolean training = AiWords.hasAny(t, "trein", "training");
        if (senses != null && senses.player != null && !training) {
            List<Reply> r = craft(t, recipe, how, version, s, mem, senses, raw);
            if (r != null) return r;
        }

        // ---- por que parou?
        if (why || broken) {
            List<Reply> r = cause(t, version, s, mem, senses);
            return r != null ? r : List.of(AiAssistant.classic(raw, why ? t : t + " problema", version, s, true));
        }

        // ---- ligar e desligar
        boolean on = AiWords.wantsOn(t), off = AiWords.wantsOff(t);
        if ((on || off) && !recipe) {
            if (on && off) return List.of(say("message.modtek.ai.on_or_off", false));
            if (NOT_ORDER.matcher(t).find()) {
                List<OsState.Plant> about = named(t, s);
                return about.isEmpty() ? List.of(say("ai.modtek.order.how", true)) : List.of(info(about, version, s, mem, senses), say("ai.modtek.order.how", true));
            }
            return order(t, on, version, s, mem, senses);
        }

        // ---- "como ta o reator?", "e a 2?", "quanto ela gera?"
        if (!how && !recipe) {
            List<OsState.Plant> about = named(t, s);
            boolean that = about.isEmpty() && !mem.plants.isEmpty() && THAT.matcher(t).find();
            if (that) about = known(mem.plants, s);
            boolean bare = Arrays.stream(t.split(" ")).allMatch(w -> ORDER_FILLER.contains(w) || AiUnderstanding.isNumber(w) || kind(w) != null);
            if (!about.isEmpty() && (that || bare || STATE.matcher(t).find()) && !ALL.matcher(t).find()) return List.of(info(about, version, s, mem, senses));
        }

        // ---- assunto com mais pontos
        if (how) {
            Reply r = AiAssistant.classic(raw, t, version, s, false);
            if (r != null) return List.of(r);
        }
        var topics = AiUnderstanding.topics(t);
        if (topics.isEmpty()) {
            Reply r = AiAssistant.classic(raw, t, version, s, false);
            return List.of(r != null ? r : say("ai.modtek.lost", true, raw.trim()));
        }
        if (topics.size() > 1 && topics.get(0).getValue().equals(topics.get(1).getValue()) && topics.get(0).getValue() >= 2) {
            Topic a = topics.get(0).getKey(), b = topics.get(1).getKey();
            mem.question = new Question(Ask.TOPIC, List.of(a, b), 1);
            return List.of(say("ai.modtek.ask.topic", true, name(a), name(b)));
        }
        if (topics.get(0).getValue() < 2) {
            Reply r = AiAssistant.classic(raw, t, version, s, false);
            if (r != null) return List.of(r);
        }
        return List.of(talk(topics.get(0).getKey(), raw, version, s, senses));
    }

    /** Obras do drone e regras escritas de outro jeito, na forma que a base de respostas espera. */
    @Nullable
    private static String works(String t) {
        if (AiWords.hasAny(t, "obra", "construcao") && !BUILD.matcher(t).find()) {
            if (AiWords.hasAny(t, "paus", "para ", "parar")) return "pausar obra";
            if (AiWords.hasAny(t, "retom", "continu", "volta")) return "retomar obra";
            if (AiWords.hasAny(t, "cancel", "abort")) return "cancelar obra";
            if (AiWords.hasAny(t, "como", "quanto", "status", "progresso", "falta", "atual", "anda")) return "obra atual";
        }
        if (AiWords.hasAny(t, "regra", "regras", "rules") && AiRuleEngine.parse(t) == null) {
            if (AiWords.hasAny(t, "apag", "remov", "delet", "tira", "limp")) return !AiUnderstanding.numbers(t).isEmpty() ? "apagar regra " + AiUnderstanding.numbers(t).get(0) : AiWords.hasAny(t, "todas", "tudo", "limp") ? "limpar regras" : "apagar regra";
            if (!AiWords.hasAny(t, "como", "explica")) return "listar regras";
        }
        return null;
    }

    private static Reply talk(Topic topic, String raw, int version, OsState s, @Nullable AiSenses senses) {
        if (topic.order.isEmpty()) return say("ai.modtek.chat." + topic.name().toLowerCase(java.util.Locale.ROOT), true, s.network());
        Reply r = AiAssistant.classic(raw, topic.order, version, s, true);
        List<Component> more = new ArrayList<>();
        if (topic == Topic.CHECK && version >= CAUSES && senses != null && senses.seesBase()) more.addAll(problems(s, senses));
        if ((topic == Topic.CHECK || topic == Topic.STATUS) && version >= 2 && senses != null && senses.seesBase()) more.addAll(production(senses));
        if (topic == Topic.HELP) more.add(Component.translatable("ai.modtek.help_more"));
        return more.isEmpty() ? r : with(r, more);
    }

    // ------------------------------------------------------------------ perguntas em aberto
    @Nullable
    private static List<Reply> answered(String t, int version, OsState s, AiMemory mem, @Nullable AiSenses senses) {
        Question q = mem.question;
        if (NEVER_MIND.matcher(t).matches()) {
            mem.question = null;
            return List.of(say("ai.modtek.ask.dropped", true));
        }
        if (q.kind() == Ask.OFFER_ON) {
            if (!AiWords.yes(t) && !t.matches("(?:pode |sim )?liga(?: ela| ele| ai)?|quero|claro|manda|vai|faz isso|do it|sure")) return null;
            mem.question = null;
            return power(known(q.options().stream().map(o -> (Long) o).toList(), s), true, version, s, mem, senses);
        }
        List<Object> picked = new ArrayList<>();
        boolean plants = q.kind() == Ask.TURN_ON || q.kind() == Ask.TURN_OFF;
        if (plants && (ALL.matcher(t).find() || t.matches("(?:as |os )?(?:duas|dois|ambas|ambos|both).*")) && t.length() < 24) picked.addAll(q.options());
        else if (t.split(" ").length <= 4 && !AiWords.hasAny(t, "usina", "mostra")) {
            for (int n : AiUnderstanding.numbers(t)) {
                boolean ordinal = !t.matches(".*\\b" + n + "\\b.*");                              // "a segunda" = a segunda da lista que ela mostrou
                for (int i = 0; i < q.options().size(); i++)
                    if (plants && !ordinal ? number(s, (Long) q.options().get(i)) == n : i + 1 == n) picked.add(q.options().get(i));
            }
        }
        if (picked.isEmpty() && q.kind() == Ask.RECIPE) {
            var m = AiLexicon.find(t);
            for (Item i : m.items()) if (m.items().size() == 1 && q.options().contains(i)) picked.add(i);
        }
        if (picked.isEmpty() && q.kind() == Ask.TOPIC) for (var e : AiUnderstanding.topics(t)) if (q.options().contains(e.getKey()) && t.split(" ").length <= 3 && picked.isEmpty()) picked.add(e.getKey());
        if (picked.isEmpty()) return null;
        mem.question = null;
        return switch (q.kind()) {
            case TURN_ON, TURN_OFF -> power(known(picked.stream().map(o -> (Long) o).toList(), s), q.kind() == Ask.TURN_ON, version, s, mem, senses);
            case RECIPE -> senses == null || senses.player == null ? null : List.of(recipe((Item) picked.get(0), q.quantity(), false, mem, senses));
            default -> List.of(talk((Topic) picked.get(0), t, version, s, senses));
        };
    }

    // ------------------------------------------------------------------ usinas
    @Nullable
    private static Kind kind(String word) {
        String w = AiLexicon.singular(word);
        for (Kind k : Kind.values()) if (k.words.contains(w)) return k;
        return null;
    }

    /** Usinas que a frase cita: por numero da lista, por tipo, ou os dois. */
    private static List<OsState.Plant> named(String t, OsState s) {
        List<OsState.Plant> out = new ArrayList<>();
        Set<Kind> kinds = new HashSet<>();
        for (String w : t.split(" ")) {
            Kind k = kind(w);
            if (k != null) kinds.add(k);
        }
        boolean counts = !kinds.isEmpty() || AiWords.hasAny(t, "usina", "gerador", "plant", "numero")
                || Arrays.stream(t.split(" ")).allMatch(w -> ORDER_FILLER.contains(w) || AiUnderstanding.isNumber(w));
        if (counts) for (int n : AiUnderstanding.numbers(t)) {
            if (n < 1 || n > s.plants().size() && kinds.isEmpty()) continue;
            OsState.Plant p = n <= s.plants().size() ? s.plants().get(n - 1) : null;
            if (!kinds.isEmpty() && (p == null || !isAny(p, kinds))) {                             // "turbina 2" e a segunda turbina, se a usina 2 for outra coisa
                List<OsState.Plant> same = s.plants().stream().filter(x -> isAny(x, kinds)).toList();
                p = n <= same.size() ? same.get(n - 1) : null;
            }
            if (p != null && !out.contains(p)) out.add(p);
        }
        if (out.isEmpty()) for (OsState.Plant p : s.plants()) if (isAny(p, kinds)) out.add(p);
        return out;
    }

    private static boolean isAny(OsState.Plant p, Set<Kind> kinds) {
        return kinds.stream().anyMatch(k -> k.is(p));
    }

    private static List<OsState.Plant> known(List<Long> at, OsState s) {
        return s.plants().stream().filter(p -> at.contains(p.pos())).toList();
    }

    private static int number(OsState s, long pos) {
        for (int i = 0; i < s.plants().size(); i++) if (s.plants().get(i).pos() == pos) return i + 1;
        return 0;
    }

    private static Component label(OsState.Plant p, OsState s) {
        return p.name().copy().append(" #" + number(s, p.pos()));
    }

    private static List<Reply> order(String t, boolean on, int version, OsState s, AiMemory mem, @Nullable AiSenses senses) {
        if (version < CONTROL) return List.of(say("ai.modtek.order.version", true));
        List<OsState.Plant> can = s.plants().stream().filter(OsState.Plant::controllable).toList();
        String[] cut = BUT.split(t, 2);
        List<OsState.Plant> target = named(cut[0], s);
        boolean all = ALL.matcher(cut[0]).find();
        if (cut.length > 1) {
            List<OsState.Plant> spared = named(cut[1], s);
            if (spared.isEmpty()) return List.of(say("ai.modtek.order.spare_who", true));             // na duvida nao desliga nada
            List<OsState.Plant> from = target.isEmpty() ? can : target;
            return power(from.stream().filter(p -> p.controllable() && !spared.contains(p)).toList(), on, version, s, mem, senses);
        }
        if (all && target.isEmpty()) return List.of(new Reply(List.of(line(on ? "ai.modtek.order.all_on" : "ai.modtek.order.all_off")), on ? Effect.START_ALL : Effect.STOP_ALL, -1));
        boolean plural = Arrays.stream(cut[0].split(" ")).anyMatch(w -> w.endsWith("s") && kind(w) != null);
        boolean numbered = !AiUnderstanding.numbers(cut[0]).isEmpty();
        if (target.isEmpty() && !mem.plants.isEmpty() && (THAT.matcher(t).find() || Arrays.stream(t.split(" ")).allMatch(ORDER_FILLER::contains))) target = known(mem.plants, s);
        else if (target.size() > 1 && !all && !plural && !numbered) return List.of(which(target.stream().filter(OsState.Plant::controllable).toList(), on, s, mem));
        if (!target.isEmpty()) return power(target, on, version, s, mem, senses);
        if (numbered) return List.of(say("ai.modtek.order.no_number", true, s.plants().size()));
        for (String w : t.split(" ")) if (kind(w) != null) return List.of(say("ai.modtek.order.none_of", true, w));
        if (senses != null && senses.seesBase()) {
            AiSenses.Machine m = machine(t, senses);
            if (m != null) return List.of(new Reply(machineLines(m, s, mem, senses, version, "ai.modtek.order.machine"), Effect.NONE, -1));
        }
        if (can.isEmpty()) return List.of(say("ai.modtek.order.nothing", true));
        return can.size() == 1 && Arrays.stream(t.split(" ")).allMatch(ORDER_FILLER::contains) ? power(can, on, version, s, mem, senses) : List.of(which(can, on, s, mem));
    }

    private static Reply which(List<OsState.Plant> list, boolean on, OsState s, AiMemory mem) {
        List<OsState.Plant> shown = list.size() > 8 ? list.subList(0, 8) : list;
        mem.question = new Question(on ? Ask.TURN_ON : Ask.TURN_OFF, List.copyOf(shown.stream().map(OsState.Plant::pos).toList()), 1);
        List<Component> lines = new ArrayList<>(List.of(line(on ? "ai.modtek.ask.which_on" : "ai.modtek.ask.which_off")));
        for (OsState.Plant p : shown) {
            BlockPos at = BlockPos.of(p.pos());
            lines.add(Component.literal(" " + number(s, p.pos()) + ") ").append(p.name()).append(" [" + at.getX() + ", " + at.getY() + ", " + at.getZ() + "]"));
        }
        return new Reply(lines, Effect.NONE, -1);
    }

    /** Liga ou desliga estas usinas e avisa quando a ordem nao vai adiantar. */
    private static List<Reply> power(List<OsState.Plant> list, boolean on, int version, OsState s, AiMemory mem, @Nullable AiSenses senses) {
        if (version < CONTROL) return List.of(say("ai.modtek.order.version", true));
        if (list.isEmpty()) return List.of(say("ai.modtek.order.nothing", true));
        mem.plants = List.copyOf(list.stream().map(OsState.Plant::pos).toList());
        mem.aboutItem = false;
        List<Reply> out = new ArrayList<>();
        for (OsState.Plant p : list) {
            if (!p.controllable()) {
                out.add(say("ai.modtek.order.no_switch", true, label(p, s)));
                continue;
            }
            List<Component> lines = new ArrayList<>(List.of(line(on ? "ai.modtek.order.on" : "ai.modtek.order.off", label(p, s))));
            String issue = on && senses != null && senses.seesBase() ? senses.issue(p.pos()) : "";
            if (!issue.isEmpty() && !issue.equals("off")) lines.add(Component.translatable("ai.modtek.order.but", Component.translatable("ai.modtek.cause." + issue)));
            out.add(new Reply(lines, on ? Effect.START_ONE : Effect.STOP_ONE, s.plants().indexOf(p)));
        }
        return out;
    }

    private static Reply info(List<OsState.Plant> list, int version, OsState s, AiMemory mem, @Nullable AiSenses senses) {
        mem.plants = List.copyOf(list.stream().map(OsState.Plant::pos).toList());
        mem.aboutItem = false;
        List<Component> lines = new ArrayList<>();
        for (OsState.Plant p : list.subList(0, Math.min(6, list.size()))) {
            BlockPos at = BlockPos.of(p.pos());
            lines.add(line(p.output() > 0 ? "ai.modtek.plant.making" : p.running() ? "ai.modtek.plant.idle" : "ai.modtek.plant.off", label(p, s), p.output(), at.getX() + ", " + at.getY() + ", " + at.getZ()));
            String issue = version >= CAUSES && senses != null && senses.seesBase() ? senses.issue(p.pos()) : "";
            if (!issue.isEmpty()) lines.add(Component.literal("   ").append(Component.translatable("ai.modtek.cause." + issue)));
        }
        return new Reply(lines, Effect.NONE, -1);
    }

    // ------------------------------------------------------------------ causas
    @Nullable
    private static AiSenses.Machine machine(String t, AiSenses senses) {
        List<String> words = AiLexicon.words(t);
        AiSenses.Machine best = null;
        double top = 0;
        for (AiSenses.Machine m : senses.machines()) {
            String names = m.name().getContents() instanceof TranslatableContents c ? AiLexicon.both(c.getKey()) : AiWords.normalize(m.name().getString());
            Set<String> own = new HashSet<>(AiLexicon.words(names));
            double hit = words.stream().filter(own::contains).count() + (m.why() != null ? .5 : 0) + (m.why() != null && !m.resting() ? .25 : 0);    // entre iguais, a parada
            if (hit >= 1 && hit > top) {
                top = hit;
                best = m;
            }
        }
        return best;
    }

    /** null = nao ve a base ou a frase nao e sobre maquina: segue para a base de respostas. */
    @Nullable
    private static List<Reply> cause(String t, int version, OsState s, AiMemory mem, @Nullable AiSenses senses) {
        if (senses == null || !senses.seesBase()) return null;
        if (version < CAUSES) return List.of(say("ai.modtek.cause_version", true));
        List<OsState.Plant> about = named(t, s);
        if (about.isEmpty() && THAT.matcher(t).find()) about = known(mem.plants, s);
        if (!about.isEmpty()) {
            List<OsState.Plant> bad = about.stream().filter(p -> !senses.issue(p.pos()).isEmpty()).toList();
            Reply r = info(bad.isEmpty() ? about : bad, version, s, mem, senses);
            List<Component> more = bad.isEmpty() ? List.of(Component.translatable("ai.modtek.plant.fine")) : offer(bad, version, s, mem, senses);
            return List.of(with(r, more));
        }
        if (!POWER.matcher(t).find()) {
            AiSenses.Machine m = machine(t, senses);
            if (m != null) return List.of(new Reply(machineLines(m, s, mem, senses, version, "ai.modtek.machine.why"), Effect.NONE, -1));
        } else return List.of(new Reply(powerLines(s, mem, senses, version), Effect.NONE, -1));
        List<Component> all = problems(s, senses);
        if (all.isEmpty()) return null;
        all.add(0, line("ai.modtek.problems"));
        return List.of(new Reply(all, Effect.NONE, -1));
    }

    private static List<Component> machineLines(AiSenses.Machine m, OsState s, AiMemory mem, AiSenses senses, int version, String key) {
        List<Component> lines = new ArrayList<>();
        if (m.why() == null) lines.add(line("ai.modtek.machine.fine", m.name()));
        else lines.add(line(key, m.name(), m.why()));
        if (m.starved()) lines.addAll(powerLines(s, mem, senses, version));
        return lines;
    }

    /** De onde vem a falta de energia: usina com defeito, usina desligada, consumo maior que a geracao ou cabo solto. */
    private static List<Component> powerLines(OsState s, AiMemory mem, AiSenses senses, int version) {
        List<Component> lines = new ArrayList<>();
        List<OsState.Plant> bad = s.plants().stream().filter(p -> !senses.issue(p.pos()).isEmpty()).toList();
        for (OsState.Plant p : bad.subList(0, Math.min(3, bad.size()))) lines.add(line("ai.modtek.power.plant", label(p, s), Component.translatable("ai.modtek.cause." + senses.issue(p.pos()))));
        int net = s.totalOutput() - s.draw();
        if (s.plants().isEmpty()) lines.add(line("ai.modtek.power.no_plants"));
        else if (net < 0) lines.add(line("ai.modtek.power.short", s.totalOutput(), s.draw(), -net));
        else if (bad.isEmpty()) lines.add(line("ai.modtek.power.cable", s.totalOutput()));
        lines.addAll(offer(bad, version, s, mem, senses));
        return lines;
    }

    /** So falta ligar? Entao se oferece para ligar. */
    private static List<Component> offer(List<OsState.Plant> bad, int version, OsState s, AiMemory mem, AiSenses senses) {
        List<OsState.Plant> off = bad.stream().filter(p -> p.controllable() && senses.issue(p.pos()).equals("off")).toList();
        if (off.isEmpty() || version < CONTROL) return List.of();
        mem.question = new Question(Ask.OFFER_ON, List.copyOf(off.stream().map(OsState.Plant::pos).toList()), 1);
        return List.of(line("ai.modtek.ask.turn_on", off.size() == 1 ? label(off.get(0), s) : Component.translatable("ai.modtek.ask.these", off.size())));
    }

    /** Tudo que esta parado agora, com o motivo. */
    private static List<Component> problems(OsState s, AiSenses senses) {
        List<Component> out = new ArrayList<>();
        for (OsState.Plant p : s.plants()) {
            String i = senses.issue(p.pos());
            if (!i.isEmpty() && out.size() < 5) out.add(Component.literal(" • ").append(label(p, s)).append(": ").append(Component.translatable("ai.modtek.cause." + i)));
        }
        List<AiSenses.Machine> stuck = senses.stuck();
        for (AiSenses.Machine m : stuck) if (out.size() < 8) out.add(Component.literal(" • ").append(m.name()).append(" [" + m.pos().toShortString() + "]: ").append(m.why()));
        return out;
    }

    /** Uma linha por maquina que produz: itens no ultimo minuto e, se parou, o motivo. */
    private static List<Component> production(AiSenses senses) {
        List<Component> out = new ArrayList<>();
        for (AiSenses.Machine m : senses.machines()) {
            if (m.perMinute() < 0 || out.size() >= 8) continue;
            var line = Component.translatable("ai.modtek.production", m.name(), m.pos().toShortString(), m.perMinute());
            out.add(m.why() == null ? line : line.append(" - ").append(m.why()));
        }
        return out;
    }

    // ------------------------------------------------------------------ receitas
    @Nullable
    private static List<Reply> craft(String t, boolean asked, boolean how, int version, OsState s, AiMemory mem, AiSenses senses, String raw) {
        boolean uses = USES.matcher(t).find();
        boolean follow = mem.aboutItem && t.matches("(?:e|and) .+") && !AiWords.wantsOn(t) && !AiWords.wantsOff(t);           // "e o torno?"
        boolean again = mem.item != null && t.matches(".*\\b(?:falta|faltam|tenho tudo|tenho material|e agora|consigo|da para fazer|da pra fazer|quantos)\\b.*");
        if (!asked && !uses && !follow && !again) return null;
        if (how && !uses) return null;
        String left = RECIPE.matcher(USES.matcher(t).replaceAll(" ")).replaceAll(m -> m.group().startsWith("liga de") ? "liga " : " ").replaceAll("^e ", "").replaceAll("\\s+", " ").trim();
        var found = AiLexicon.find(left);
        if (found.none()) {
            boolean empty = AiLexicon.words(left).stream().allMatch(w -> w.matches("\\d+|isso|ele|ela|it|that|tudo|ainda|agora"));
            if (mem.item == null || !empty) return null;
            var n = AiUnderstanding.numbers(left);
            return List.of(recipe(mem.item, n.isEmpty() ? 1 : Math.max(1, Math.min(64, n.get(0))), BUILT.matcher(t).find(), mem, senses));
        }
        if (uses) {
            Item i = found.items().get(0);
            mem.item = i;
            mem.aboutItem = true;
            List<Component> into = AiRecipes.uses(senses.player, i);
            Reply known = AiAssistant.classic(raw, "como funciona " + left, version, s, false);
            if (known != null && known.effect() == Effect.NONE) return List.of(into.isEmpty() ? known : with(known, List.of(line("ai.modtek.recipe.uses", i.getDescription(), join(into)))));
            return List.of(into.isEmpty() ? say("ai.modtek.recipe.no_uses", true, i.getDescription()) : say("ai.modtek.recipe.uses", true, i.getDescription(), join(into)));
        }
        if (found.items().size() > 1) {
            List<Item> options = found.items().subList(0, Math.min(8, found.items().size()));
            mem.question = new Question(Ask.RECIPE, List.copyOf(options), found.quantity());
            List<Component> lines = new ArrayList<>(List.of(line("ai.modtek.ask.which_item")));
            for (int i = 0; i < options.size(); i++) lines.add(Component.literal(" " + (i + 1) + ") ").append(options.get(i).getDescription()));
            return List.of(new Reply(lines, Effect.NONE, -1));
        }
        return List.of(recipe(found.items().get(0), found.quantity(), BUILT.matcher(t).find(), mem, senses));
    }

    private static Reply recipe(Item item, int quantity, boolean build, AiMemory mem, AiSenses senses) {
        mem.item = item;
        mem.aboutItem = true;
        List<Component> lines = AiRecipes.explain(senses.player, item, quantity);
        if (lines == null) return say("ai.modtek.recipe.none", true, item.getDescription());
        lines.set(0, Component.translatable("ai.modtek.tag").append(" ").append(lines.get(0)));
        boolean whole = build && !AiRecipes.structure(item).isEmpty();
        return new Reply(lines, Effect.SHOW_RECIPE, quantity, net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item) + (whole ? "#3d" : ""));
    }

    // ------------------------------------------------------------------ texto
    private static Component join(List<Component> parts) {
        MutableComponent c = Component.empty();
        for (int i = 0; i < parts.size(); i++) c.append(i == 0 ? "" : ", ").append(parts.get(i));
        return c;
    }

    private static Component name(Topic t) { return Component.translatable("ai.modtek.topic." + t.name().toLowerCase(java.util.Locale.ROOT)); }

    private static Component line(String key, Object... args) { return Component.translatable("ai.modtek.tag").append(" ").append(Component.translatable(key, args)); }

    private static Reply say(String key, boolean tag, Object... args) {
        return new Reply(List.of(tag ? line(key, args) : Component.translatable(key, args)), Effect.NONE, -1);
    }

    private static Reply with(Reply r, List<Component> more) {
        List<Component> lines = new ArrayList<>(r.lines());
        lines.addAll(more);
        return new Reply(lines, r.effect(), r.index(), r.blueprintId());
    }
}
