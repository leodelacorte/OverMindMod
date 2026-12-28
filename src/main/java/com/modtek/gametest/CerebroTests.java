package com.modtek.gametest;

import com.mojang.authlib.GameProfile;
import com.modtek.ModTek;
import com.modtek.ai.AiAssistant;
import com.modtek.ai.AiAssistant.Effect;
import com.modtek.ai.AiAssistant.Reply;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.AiWords;
import com.modtek.ai.brain.AiLexicon;
import com.modtek.ai.brain.AiMemory;
import com.modtek.ai.brain.AiRecipes;
import com.modtek.ai.brain.AiSenses;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.datacenter.os.OsState;
import com.modtek.machines.MonitoredPlant;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** O raciocinio da IA: entender, lembrar, achar a causa e saber as receitas. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CerebroTests {
    private static final String BOX = "caixa_teste";

    private CerebroTests() {}

    private static OsState.Plant plant(String key, int at, int out, boolean control) {
        return new OsState.Plant(Component.translatable("block.modtek." + key), BlockPos.asLong(at, 64, 0), out, out > 0, control);
    }

    private static OsState base() {
        return DefeitosTests.state(4, List.of(plant("wind_turbine", 1, 60, true), plant("wind_turbine", 2, 0, true), plant("arc_reactor_controller", 3, 9_000, true),
                plant("peltier_generator", 4, 40, false), plant("accelerator_controller", 5, 0, true)));
    }

    private static boolean key(Component c, String start) {
        return c.getContents() instanceof TranslatableContents t && (t.getKey().startsWith(start) || java.util.Arrays.stream(t.getArgs()).anyMatch(a -> a instanceof Component x && key(x, start))) || c.getSiblings().stream().anyMatch(s -> key(s, start));
    }

    private static boolean says(List<Reply> r, String start) {
        return r.stream().flatMap(x -> x.lines().stream()).anyMatch(c -> key(c, start));
    }

    private static boolean old(List<Reply> r, int n) {
        return r.stream().flatMap(x -> x.lines().stream()).anyMatch(c -> exact(c, "ai.modtek.old." + n));
    }

    private static boolean exact(Component c, String k) {
        return c.getContents() instanceof TranslatableContents t && (t.getKey().equals(k) || java.util.Arrays.stream(t.getArgs()).anyMatch(a -> a instanceof Component x && exact(x, k))) || c.getSiblings().stream().anyMatch(s -> exact(s, k));
    }

    private static String text(List<Reply> r) {
        return r.stream().flatMap(x -> x.lines().stream()).map(Component::getString).collect(Collectors.joining(" / "));
    }

    private static List<Reply> ask(String q, AiMemory m, AiSenses s) {
        return AiAssistant.answerAll(q, 4, base(), AiPersonality.ANALYST, m, s);
    }

    // ------------------------------------------------------------------ 1: entender
    /** O que a resposta fez, no mesmo formato das frases. */
    private static String did(List<Reply> r) {
        List<Integer> on = new ArrayList<>(), off = new ArrayList<>();
        for (Reply x : r) {
            if (x.effect() == Effect.START_ONE) on.add(x.index() + 1);
            if (x.effect() == Effect.STOP_ONE) off.add(x.index() + 1);
        }
        java.util.function.Function<List<Integer>, String> list = l -> l.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
        if (!on.isEmpty()) return "LIGA:" + list.apply(on);
        if (!off.isEmpty()) return "DESLIGA:" + list.apply(off);
        switch (r.get(0).effect()) {
            case START_ALL: return "LIGA:TUDO";
            case STOP_ALL: return "DESLIGA:TUDO";
            case SUGGEST: return "SUGERE";
            case GREET: return "OI";
            case SHOW_MEMORY: return "HISTORICO";
            case CAMERA_STATUS: return "CAMERA";
            case QUIET: return "QUIETA";
            case TALK: return "FALA";
            case LIST_RULES: return "REGRAS";
            case ADD_RULE: return "REGRA";
            case BUILD_SIM, BUILD_STRUCTURE: return "OBRA";
            case BUILD_STATUS: return "OBRA_STATUS";
            case PAUSE_BUILD: return "OBRA_PAUSA";
            case CANCEL_BUILD: return "OBRA_CANCELA";
            case NONE: break;
            default: return r.get(0).effect().name();
        }
        if (says(r, "ai.modtek.ask.which_o") || old(r, 121)) return "QUAL";
        if (says(r, "ai.modtek.chat")) return "PAPO";
        if (old(r, 139)) return "ENERGIA";
        if (old(r, 136) || old(r, 137) || old(r, 138)) return "TEMP";
        if (old(r, 134)) return "USINAS";
        if (old(r, 125)) return "DIAG";
        if (old(r, 3)) return "AJUDA";
        if (old(r, 56) || old(r, 55)) return "TREINO";
        if (old(r, 97)) return "HARDWARE";
        if (old(r, 1)) return "OI";
        if (old(r, 140)) return "STATUS";
        return "NADA";
    }

    private static int score(String title, String[] phrases, java.util.function.Function<String, List<Reply>> ai) {
        int ok = 0;
        StringBuilder wrong = new StringBuilder();
        for (String p : phrases) {
            String[] x = p.split("\\|");
            String got = did(ai.apply(x[0]));
            if (got.equals(x[1])) ok++;
            else wrong.append("\nSimulacao    '").append(x[0]).append("' esperado ").append(x[1]).append(", fez ").append(got);
        }
        ModTek.LOGGER.info("Simulacao IA: {} acertou {} de {}{}", title, ok, phrases.length, wrong);
        return ok * 100 / phrases.length;
    }

    @GameTest(template = BOX)
    public static void iaEntendeFrasesDeVerdade(GameTestHelper h) {
        OsState s = base();
        score("ANTES", AiPhrases.FIRST, q -> List.of(AiAssistant.classic(q, AiWords.normalize(q), 4, s, true)));
        int now = score("AGORA", AiPhrases.FIRST, q -> AiAssistant.answerAll(q, 4, s));
        int fresh = score("FRASES NOVAS", AiPhrases.FRESH, q -> AiAssistant.answerAll(q, 4, s));
        int unseen = score("INEDITAS", AiPhrases.UNSEEN, q -> AiAssistant.answerAll(q, 4, s));
        score("INEDITAS na IA antiga", AiPhrases.UNSEEN, q -> List.of(AiAssistant.classic(q, AiWords.normalize(q), 4, s, true)));
        score("FRASES NOVAS na IA antiga", AiPhrases.FRESH, q -> List.of(AiAssistant.classic(q, AiWords.normalize(q), 4, s, true)));
        // o que nunca pode acontecer: mexer numa usina sem ninguem ter mandado
        for (String q : new String[]{"eu desliguei o reator?", "o reator desligou", "alguém ligou o acelerador?", "eu liguei tudo", "quando desligo o reator?", "o reator desligado gasta energia?", "a turbina ligava antes", "vou desligar o reator?",
                "preciso ligar o reator?", "tem que desligar tudo?", "e se desligar tudo?", "o que acontece se desligar o reator", "vale a pena ligar o acelerador?", "how do i turn off the reactor", "did you turn off the reactor?", "should i turn on the accelerator?",
                "não é pra desligar nada", "jamais desligue o acelerador", "don't turn off anything", "não liga o reator ainda"}) {
            String got = did(AiAssistant.answerAll(q, 4, s));
            h.assertTrue(!got.contains("LIGA:"), "'" + q + "' virou ordem: " + got + " <- " + com.modtek.ai.brain.AiUnderstanding.clean(q));
        }
        h.assertTrue(unseen >= 80, "a IA entendeu so " + unseen + "% das ineditas");
        h.assertTrue(fresh >= 85, "a IA entendeu so " + fresh + "% das frases novas");
        h.assertTrue(now >= 95, "a IA entendeu so " + now + "% das frases");
        h.succeed();
    }

    // ------------------------------------------------------------------ 2: lembrar
    @GameTest(template = BOX)
    public static void iaLembraDaConversa(GameTestHelper h) {
        AiMemory m = new AiMemory();
        h.assertTrue(did(ask("como está o reator?", m, null)).equals("NADA"), "perguntar nao e ordem");
        h.assertTrue(did(ask("desliga ele", m, null)).equals("DESLIGA:3"), "'desliga ele' deveria ser o reator");
        h.assertTrue(did(ask("liga de novo", m, null)).equals("LIGA:3"), "'liga de novo' deveria ser o reator");
        h.assertTrue(did(ask("desliga a turbina", m, null)).equals("QUAL"), "com duas turbinas ela deveria perguntar");
        h.assertTrue(did(ask("a segunda", m, null)).equals("DESLIGA:2"), "nao entendeu a resposta 'a segunda'");
        ask("liga a turbina", m, null);
        h.assertTrue(did(ask("as duas", m, null)).equals("LIGA:1,2"), "nao entendeu 'as duas'");
        ask("desliga a turbina", m, null);
        h.assertTrue(did(ask("deixa pra lá", m, null)).equals("NADA") && did(ask("2", m, null)).equals("NADA"), "a pergunta cancelada continuou aberta");
        ask("desliga a turbina", m, null);
        h.assertTrue(did(ask("quanta energia eu tenho?", m, null)).equals("ENERGIA"), "mudar de assunto deveria funcionar");
        h.assertTrue(did(ask("desliga tudo menos o abacaxi", m, null)).equals("NADA"), "excecao desconhecida nao pode desligar a base");
        h.succeed();
    }

    // ------------------------------------------------------------------ 3: causa
    @GameTest(template = BOX)
    public static void iaAchaACausa(GameTestHelper h) {
        var issues = Map.of(BlockPos.asLong(2, 64, 0), "worn_bearing", BlockPos.asLong(5, 64, 0), "off");
        var machines = List.of(new AiSenses.Machine(Component.translatable("block.modtek.induction_furnace"), BlockPos.ZERO, Component.translatable("ai.modtek.furnace.3"), true, false),
                new AiSenses.Machine(Component.translatable("block.modtek.cnc_lathe"), BlockPos.ZERO, Component.translatable("ai.modtek.shaping.4"), false, false));
        AiSenses s = new AiSenses(issues, machines, null);
        AiMemory m = new AiMemory();
        var r = ask("por que o forno parou?", m, s);
        h.assertTrue(says(r, "ai.modtek.furnace.3") && says(r, "ai.modtek.power.plant") && text(r).contains("bearing"), "deveria ligar o forno parado ao rolamento da turbina: " + text(r));
        h.assertTrue(did(ask("sim", m, s)).equals("LIGA:5"), "ofereceu ligar o Acelerador e nao ligou");
        r = ask("o torno não funciona", m, s);
        h.assertTrue(says(r, "ai.modtek.shaping.4") && !says(r, "ai.modtek.power"), "o torno so esta sem ferramenta: " + text(r));
        r = ask("a turbina não liga", m, s);
        h.assertTrue(says(r, "ai.modtek.plant") && did(r).equals("NADA"), "reclamacao virou ordem: " + text(r));
        r = ask("tem algo errado?", m, s);
        h.assertTrue(says(r, "ai.modtek.cause.worn_bearing") && says(r, "ai.modtek.shaping.4"), "o diagnostico nao citou tudo: " + text(r));
        h.succeed();
    }

    /** O motivo vem do bloco de verdade, nao de texto pronto. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void usinaDizPorQueParou(GameTestHelper h) {
        BlockPos w = new BlockPos(1, 2, 1), p = new BlockPos(3, 2, 3), a = new BlockPos(5, 2, 5);
        h.setBlock(w, ModBlocks.WIND_TURBINE.get());
        h.setBlock(p, ModBlocks.PELTIER_GENERATOR.get());
        h.setBlock(a, ModBlocks.ARC_REACTOR_CONTROLLER.get());
        h.runAfterDelay(45, () -> {
            h.assertTrue(((MonitoredPlant) h.getBlockEntity(w)).plantIssue().equals("no_bearing"), "turbina vazia");
            h.assertTrue(((MonitoredPlant) h.getBlockEntity(p)).plantIssue().equals("no_heat"), "peltier sem calor");
            h.assertTrue(((MonitoredPlant) h.getBlockEntity(a)).plantIssue().equals("unformed"), "reator sem estrutura");
            h.succeed();
        });
    }

    /** O Terminal enxerga de verdade a turbina sem rolamento e o forno. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void terminalSenteABase(GameTestHelper h) {
        BlockPos t = new BlockPos(1, 2, 1), w = new BlockPos(3, 2, 3), f = new BlockPos(5, 2, 5);
        h.setBlock(t, ModBlocks.AI_TERMINAL.get());
        h.setBlock(w, ModBlocks.WIND_TURBINE.get());
        h.setBlock(f, ModBlocks.INDUCTION_FURNACE.get());
        h.runAfterDelay(45, () -> {
            AiSenses s = new AiSenses((com.modtek.ai.AiTerminalBlockEntity) h.getBlockEntity(t), 4, null);
            h.assertTrue(s.seesBase() && s.issue(h.absolutePos(w).asLong()).equals("no_bearing"), "nao sentiu a turbina");
            h.assertTrue(s.machines().stream().anyMatch(m -> m.pos().equals(h.absolutePos(f)) && m.resting()), "nao sentiu o forno");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ 4: receitas
    private static ServerPlayer player(GameTestHelper h) {
        return FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "aprendiz"));
    }

    @GameTest(template = BOX)
    public static void iaSabeAsReceitas(GameTestHelper h) {
        ServerPlayer p = player(h);
        AiSenses s = new AiSenses(Map.of(), List.of(), p);
        AiMemory m = new AiMemory();
        var r = ask("como faço latão?", m, s);
        h.assertTrue(says(r, "ai.modtek.recipe.missing") && text(r).contains("Induction"), "receita do latao: " + text(r));
        p.getInventory().add(new ItemStack(Items.COPPER_INGOT, 64));
        p.getInventory().add(new ItemStack(ModItems.ZINC_INGOT.get(), 64));
        r = ask("e agora, já tenho tudo?", m, s);
        h.assertTrue(says(r, "ai.modtek.recipe.ready"), "com cobre e zinco na mochila dava para fazer: " + text(r));
        r = ask("o que falta pro acelerador?", m, s);
        h.assertTrue(says(r, "ai.modtek.recipe.structure") && text(r).contains("12x"), "a estrutura leva 12 imas: " + text(r));
        r = ask("como faço ram?", m, s);
        h.assertTrue(says(r, "ai.modtek.ask.which_item"), "ha seis memorias, deveria perguntar: " + text(r));
        r = ask("a 2", m, s);
        h.assertTrue(says(r, "ai.modtek.recipe.made") && text(r).contains("RAM"), "nao entendeu a escolha: " + text(r));
        r = ask("pra que serve o silício?", m, s);
        h.assertTrue(says(r, "ai.modtek.recipe.uses"), "usos do silicio: " + text(r));
        for (String q : new String[]{"como faz um rack", "como fazer 3 racks?", "receita do torno", "how do i make a wind turbine", "o que preciso pra fazer a bancada", "como crafto o terminal de ia", "quero fazer um androide", "como faz lingote de titanio", "como faço liga de titânio"})
            h.assertTrue(says(ask(q, new AiMemory(), s), "ai.modtek.recipe.made"), "nao achou a receita: " + q + " -> " + text(ask(q, new AiMemory(), s)));
        h.succeed();
    }

    /** A resposta abre o cartao, e o pedido de montagem abre direto na construcao em 3D. */
    @GameTest(template = BOX)
    public static void iaMostraOCartao(GameTestHelper h) {
        AiSenses s = new AiSenses(Map.of(), List.of(), player(h));
        Reply r = ask("como faço 3 racks?", new AiMemory(), s).get(0);
        h.assertTrue(r.effect() == Effect.SHOW_RECIPE && r.index() == 3 && r.blueprintId().equals("modtek:datacenter_rack"), "cartao do rack: " + r.effect() + " " + r.index() + " " + r.blueprintId());
        r = ask("como monta o acelerador?", new AiMemory(), s).get(0);
        h.assertTrue(r.blueprintId().equals("modtek:accelerator_controller#3d"), "a montagem do Acelerador deveria abrir em 3D: " + r.blueprintId());
        h.assertTrue(ask("como faço o acelerador?", new AiMemory(), s).get(0).blueprintId().equals("modtek:accelerator_controller"), "a receita do terminal nao e a montagem");
        for (var b : List.of(ModBlocks.ACCELERATOR_CONTROLLER, ModBlocks.ARC_REACTOR_CONTROLLER, ModBlocks.CRYSTALLIZER_CONTROLLER, ModBlocks.ELECTROCHEM_CONTROLLER, ModBlocks.SUPERCRITICAL_CONTROLLER, ModBlocks.SURGICAL_CHAMBER)) {
            var sim = com.modtek.core.machine.MultiblockPlans.simulation(b.get());
            int blocks = AiRecipes.structure(b.get().asItem()).values().stream().mapToInt(Integer::intValue).sum();
            h.assertTrue(sim != null && sim.blocks().size() == blocks + 1 && sim.blocks().stream().allMatch(x -> x.pos().getX() >= 0 && x.pos().getX() < sim.size().getX() && x.pos().getZ() >= 0 && x.pos().getZ() < sim.size().getZ()), "plano 3D errado: " + b.getId());
        }
        h.succeed();
    }

    /** Todo item do mod: achado pelo nome inteiro, nos dois idiomas, e a resposta da receita nunca quebra. */
    @GameTest(template = BOX, timeoutTicks = 400)
    public static void iaConheceTodosOsItens(GameTestHelper h) {
        ServerPlayer p = player(h);
        List<String> lost = new ArrayList<>();
        int items = 0, made = 0;
        for (Item i : ForgeRegistries.ITEMS) {
            var id = ForgeRegistries.ITEMS.getKey(i);
            if (id == null || !id.getNamespace().equals(ModTek.MOD_ID)) continue;
            items++;
            String name = AiLexicon.both(i.getDescriptionId()).trim();
            if (name.isEmpty()) continue;
            if (!AiLexicon.find(AiWords.normalize(i.getDescription().getString())).items().contains(i)) lost.add(id.getPath());
            var lines = AiRecipes.explain(p, i, 1);
            if (lines != null) made++;
        }
        ModTek.LOGGER.info("Simulacao IA: {} itens, {} com receita, nao achou pelo nome: {}", items, made, lost);
        h.assertTrue(lost.size() <= 3 && made > 150, "itens perdidos: " + lost + ", com receita " + made);
        h.succeed();
    }
}
