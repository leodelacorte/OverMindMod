package com.modtek.ai.brain;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

import com.modtek.ai.AiAssistant.Effect;
import com.modtek.ai.AiAssistant.Reply;
import com.modtek.ai.AiWords;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModRecipes;
import com.modtek.machines.shaping.ShapingRecipe;
import com.modtek.machines.workbench.AssemblyRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * A IA gerente: "quero 60 chapas de ferro por minuto" vira a lista de maquinas da cadeia, o que ja existe, o que falta,
 * o gargalo e a materia-prima. Codigo local, so com as receitas do jogo. Ela nao constroi nem cria item.
 */
public final class AiProduction {
    public static final int VERSION = 4;
    private static final int MAX_NODES = 10, MAX_DEPTH = 6;

    private static final Pattern ORDER = Pattern.compile("\\b(?:quero|queria|preciso de|preciso|produza|produz|produzir|faca|faz|fazer|i want|i need|make|produce)\\s+(\\d{1,5})\\s+(?:de\\s+)?(.+?)\\s*(?:por minuto|por min|/ ?min(?:uto)?|per minute|a minute)\\b");
    private static final Pattern STATUS = Pattern.compile("\\b(?:status|andamento|como (?:esta|vai|anda)).*\\bpedido\\b|^(?:meu )?pedido$|^(?:my )?order$|order status");

    /** Um elo da cadeia: quantos por minuto e as maquinas que fazem (a grande pode nao existir). */
    public record Node(Item item, int perMinute, Block small, int smallRate, @Nullable Block big, int bigRate) {}

    /** {@code supply}: o que nenhuma maquina faz e o jogador precisa entregar, com a quantidade por minuto. */
    public record Plan(List<Node> nodes, Map<Item, Integer> supply) {}

    private AiProduction() {}

    /** A resposta ao pedido, ou null se a frase nao e sobre producao. */
    @Nullable
    static Reply hear(String raw, int version, AiMemory mem, @Nullable AiSenses senses) {
        String t = Normalizer.normalize(raw.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
        Matcher m = ORDER.matcher(t);
        boolean asked = m.find();
        boolean status = !asked && mem.orderItem != null && STATUS.matcher(t).find();
        if (!asked && !status) return null;
        if (asked && m.group(2).matches("(?:mil |k |m )?(?:de )?(?:k|m)?(?:fe|rf|energia|power)\\b.*")) return null;   // energia e meta, nao item
        if (version < VERSION) return reply(Component.translatable("ai.modtek.prod.version"));
        if (senses == null || senses.player == null || !senses.seesBase()) return reply(Component.translatable("ai.modtek.prod.blind"));
        if (asked) {
            AiLexicon.Match found = AiLexicon.find(AiWords.normalize(m.group(2)));
            if (found.none()) return reply(Component.translatable("ai.modtek.prod.unknown", m.group(2)));
            mem.orderItem = found.items().get(0);
            mem.orderRate = Math.max(1, Integer.parseInt(m.group(1)));
        }
        return report(plan(senses.player.level(), mem.orderItem, mem.orderRate), mem, senses);
    }

    public static Plan plan(Level level, Item item, int perMinute) {
        Map<Item, int[]> need = new LinkedHashMap<>();
        Map<Item, Node> makers = new LinkedHashMap<>();
        Map<Item, Integer> supply = new LinkedHashMap<>();
        walk(level, item, perMinute, 0, new ArrayList<>(), need, makers, supply);
        List<Node> nodes = new ArrayList<>();
        makers.forEach((i, n) -> nodes.add(new Node(i, need.get(i)[0], n.small(), n.smallRate(), n.big(), n.bigRate())));
        return new Plan(nodes, supply);
    }

    private static void walk(Level level, Item item, int rate, int depth, List<Item> path, Map<Item, int[]> need,
            Map<Item, Node> makers, Map<Item, Integer> supply) {
        Step step = depth < MAX_DEPTH && !path.contains(item) && (depth == 0 || !raw(item)) && makers.size() < MAX_NODES
                ? step(level, item) : null;
        if (step == null) {
            supply.merge(item, rate, Integer::sum);
            return;
        }
        makers.putIfAbsent(item, step.node());
        need.computeIfAbsent(item, k -> new int[1])[0] += rate;
        path.add(item);
        for (Map.Entry<Item, Double> in : step.inputs().entrySet())
            walk(level, in.getKey(), (int) Math.ceil(in.getValue() * rate), depth + 1, path, need, makers, supply);
        path.remove(path.size() - 1);
    }

    /** Lingote e minerio bruto entram de fora: sem isso a cadeia daria voltas (lingote, po, lingote). */
    private static boolean raw(Item i) {
        ItemStack s = new ItemStack(i);
        return s.is(net.minecraftforge.common.Tags.Items.INGOTS) || s.is(net.minecraftforge.common.Tags.Items.RAW_MATERIALS);
    }

    /** A maquina que faz o item e quanto de cada ingrediente vai em uma peca. */
    private record Step(Node node, Map<Item, Double> inputs) {}

    @Nullable
    private static Step step(Level level, Item item) {
        for (ShapingRecipe r : level.getRecipeManager().getAllRecipesFor(ModRecipes.HAMMER_TYPE.get())) {
            if (!r.result().is(item)) continue;
            boolean plate = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath().endsWith("_plate");
            return shaping(r, item, ModBlocks.RESONANT_HAMMER.get(), plate ? ModBlocks.MEGA_PRESS.get() : ModBlocks.MEGA_CRUSHER.get(), 160 * r.result().getCount());
        }
        for (ShapingRecipe r : level.getRecipeManager().getAllRecipesFor(ModRecipes.LATHE_TYPE.get())) {
            if (r.result().is(item)) return shaping(r, item, ModBlocks.CNC_LATHE.get(), null, 0);
        }
        for (AssemblyRecipe r : level.getRecipeManager().getAllRecipesFor(ModRecipes.ASSEMBLY_TYPE.get())) {
            ItemStack out = r.getResultItem(level.registryAccess());
            if (!out.is(item)) continue;
            Map<Item, Double> in = new LinkedHashMap<>();
            for (Ingredient g : r.getIngredients()) add(in, g, 1.0 / out.getCount());
            return new Step(new Node(item, 0, ModBlocks.AUTO_ASSEMBLER.get(), 30 * out.getCount(), null, 0), in);
        }
        for (SmeltingRecipe r : level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING)) {
            if (!r.getResultItem(level.registryAccess()).is(item)) continue;
            Map<Item, Double> in = new LinkedHashMap<>();
            add(in, r.getIngredients().get(0), 1.0);
            return new Step(new Node(item, 0, Blocks.FURNACE, 6, ModBlocks.MEGA_FURNACE.get(), 160), in);
        }
        return null;
    }

    private static Step shaping(ShapingRecipe r, Item item, Block small, @Nullable Block big, int bigRate) {
        Map<Item, Double> in = new LinkedHashMap<>();
        add(in, r.input(), r.count() / (double) r.result().getCount());
        int rate = Math.max(1, 1200 * r.result().getCount() / Math.max(1, r.ticks()));
        return new Step(new Node(item, 0, small, rate, big, bigRate), in);
    }

    private static void add(Map<Item, Double> in, Ingredient g, double amount) {
        if (!g.isEmpty() && g.getItems().length > 0) in.merge(g.getItems()[0].getItem(), amount, Double::sum);
    }

    private static Reply report(Plan plan, AiMemory mem, AiSenses senses) {
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("ai.modtek.tag").append(" ")
                .append(Component.translatable("ai.modtek.prod.title", mem.orderRate, mem.orderItem.getDescription()).withStyle(ChatFormatting.GOLD)));
        if (plan.nodes().isEmpty()) out.add(Component.translatable("ai.modtek.prod.no_machine"));
        Node worst = null;
        double worstShare = 1.0;
        for (Node n : plan.nodes()) {
            int small = 0, big = 0, now = 0;
            for (AiSenses.Machine m : senses.machines()) {
                boolean isSmall = m.name().equals(n.small().getName()), isBig = n.big() != null && m.name().equals(n.big().getName());
                if (isSmall) small++;
                if (isBig) big++;
                if ((isSmall || isBig) && m.perMinute() > 0) now += m.perMinute();
            }
            int capacity = small * n.smallRate() + big * n.bigRate(), missing = n.perMinute() - capacity;
            Component line = Component.translatable("ai.modtek.prod.line", n.item().getDescription(), n.perMinute(), small + big, now);
            out.add(line);
            out.add(bar(Math.min(1.0, capacity / (double) Math.max(1, n.perMinute()))));
            if (missing <= 0) continue;
            boolean useBig = n.big() != null && missing > 4 * n.smallRate();
            int add = (int) Math.ceil(missing / (double) (useBig ? n.bigRate() : n.smallRate()));
            out.add(Component.translatable("ai.modtek.prod.add", add, (useBig ? n.big() : n.small()).getName()).withStyle(ChatFormatting.YELLOW));
            double share = capacity / (double) n.perMinute();
            if (share < worstShare) {
                worstShare = share;
                worst = n;
            }
        }
        plan.supply().forEach((i, n) -> out.add(Component.translatable("ai.modtek.prod.supply", n, i.getDescription())));
        out.add(worst == null ? Component.translatable("ai.modtek.prod.ok").withStyle(ChatFormatting.GREEN)
                : Component.translatable("ai.modtek.prod.bottleneck", worst.item().getDescription()).withStyle(ChatFormatting.RED));
        if (worst != null) mark(senses, worst);
        return new Reply(out, Effect.NONE, -1);
    }

    /** Barra de quanto as maquinas montadas dao conta: verde cheia, amarela a meio, vermelha quase vazia. */
    private static Component bar(double share) {
        int full = (int) Math.round(share * 20);
        ChatFormatting color = share >= 1 ? ChatFormatting.GREEN : share >= 0.5 ? ChatFormatting.YELLOW : ChatFormatting.RED;
        return Component.literal("    " + "\u2588".repeat(full)).withStyle(color)
                .append(Component.literal("\u2591".repeat(20 - full)).withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(" " + (int) (share * 100) + "%").withStyle(color));
    }

    /** Um facho de faiscas sobre cada maquina do elo mais fraco, so para quem perguntou. */
    private static void mark(AiSenses senses, Node worst) {
        for (AiSenses.Machine m : senses.machines()) {
            if (!m.name().equals(worst.small().getName()) && (worst.big() == null || !m.name().equals(worst.big().getName()))) continue;
            for (int i = 0; i < 12; i++) {
                senses.player.serverLevel().sendParticles(senses.player, ParticleTypes.END_ROD, true,
                        m.pos().getX() + 0.5, m.pos().getY() + 1.2 + i * 0.3, m.pos().getZ() + 0.5, 2, 0.05, 0.05, 0.05, 0.002);
            }
        }
    }

    private static Reply reply(Component line) {
        return new Reply(List.of(Component.translatable("ai.modtek.tag").append(" ").append(line)), Effect.NONE, -1);
    }
}
