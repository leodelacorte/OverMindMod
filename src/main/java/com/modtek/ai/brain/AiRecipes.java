package com.modtek.ai.brain;

import com.modtek.chemistry.LeachingRecipe;
import com.modtek.core.machine.MultiblockPlans;
import com.modtek.machines.furnace.InductionRecipe;
import com.modtek.machines.shaping.ShapingRecipe;
import com.modtek.machines.workbench.AssemblyRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Como fazer qualquer item do mod: le as receitas do proprio jogo (inclusive as trocadas por datapack) e a mochila do jogador. */
public final class AiRecipes {
    public record Need(Ingredient what, int count) {}

    /** {@code rank} menor = caminho preferido. */
    public record Way(int rank, Component station, List<Need> needs, int makes, Recipe<?> recipe) {}

    private AiRecipes() {}

    @Nullable
    private static Way way(Recipe<?> r, Item item, RegistryAccess access) {
        ItemStack out = r.getResultItem(access);
        boolean side = r instanceof ShapingRecipe s && !out.is(item) && s.byproduct().is(item);
        if (!out.is(item) && !side) return null;
        List<Need> needs = new ArrayList<>();
        int rank;
        Component station;
        if (r instanceof AssemblyRecipe) {
            rank = 0;
            station = Component.translatable("block.modtek.engineering_workbench");
        } else if (r instanceof InductionRecipe i) {
            i.inputs().forEach(x -> add(needs, x.ingredient(), x.count()));
            rank = 1;
            station = Component.translatable("ai.modtek.recipe.at_heat", Component.translatable("block.modtek.induction_furnace"), i.temperature());
        } else if (r instanceof ShapingRecipe s) {
            add(needs, s.input(), s.count());
            rank = side ? 6 : 2;
            String id = s.getType() == com.modtek.core.ModRecipes.LATHE_TYPE.get() ? "cnc_lathe" : s.getType() == com.modtek.core.ModRecipes.ARC_TYPE.get() ? "arc_cutter" : "resonant_hammer";
            station = Component.translatable("block.modtek." + id);
        } else if (r instanceof LeachingRecipe l) {
            add(needs, l.input(), 1);
            rank = 5;
            station = Component.translatable("block.modtek.leaching_vat");
        } else if (r instanceof CraftingRecipe) {
            rank = r.getIngredients().stream().filter(i -> !i.isEmpty()).count() == 1 && out.getCount() == 9 ? 8 : 3;      // desmontar um bloco nao e "fazer"
            station = Component.translatable("block.minecraft.crafting_table");
        } else if (r instanceof SmeltingRecipe) {
            rank = 4;
            station = Component.translatable("block.minecraft.furnace");
        } else if (r instanceof BlastingRecipe) {
            rank = 7;
            station = Component.translatable("block.minecraft.blast_furnace");
        } else return null;
        if (needs.isEmpty()) for (Ingredient i : r.getIngredients()) add(needs, i, 1);
        return needs.isEmpty() ? null : new Way(rank, station, needs, side ? 1 : out.getCount(), r);
    }

    private static void add(List<Need> needs, Ingredient i, int count) {
        if (i.isEmpty() || i.getItems().length == 0) return;
        for (int k = 0; k < needs.size(); k++) if (needs.get(k).what.toJson().equals(i.toJson())) {
            needs.set(k, new Need(needs.get(k).what, needs.get(k).count + count));
            return;
        }
        needs.add(new Need(i, count));
    }

    /** O melhor jeito de fazer: o que falta menos; no empate, o caminho principal. */
    @Nullable
    public static Way best(Player p, Item item) {
        List<Way> all = ways(p, item);
        return all.isEmpty() ? null : all.get(0);
    }

    /** Todos os jeitos de fazer, do melhor para o pior. */
    public static List<Way> ways(Player p, Item item) {
        List<Way> ways = new ArrayList<>();
        for (Recipe<?> r : p.level().getRecipeManager().getRecipes()) {
            Way w = way(r, item, p.level().registryAccess());
            if (w != null) ways.add(w);
        }
        ways.sort(Comparator.<Way>comparingInt(w -> times(w, p.getInventory(), 1) > 0 && w.rank < 6 ? 0 : 1).thenComparingInt(Way::rank).thenComparing(w -> w.recipe.getId().toString()));
        return ways;
    }

    /** Quanto o jogador tem de cada ingrediente, sem contar o mesmo item duas vezes. */
    public static int[] have(Way w, Inventory inv, int times) {
        int[] left = new int[36], got = new int[w.needs.size()];
        for (int i = 0; i < 36; i++) left[i] = inv.getItem(i).getCount();
        for (int k = 0; k < got.length; k++) {
            int want = w.needs.get(k).count * times;
            for (int i = 0; i < 36 && got[k] < want; i++) {
                if (left[i] == 0 || !w.needs.get(k).what.test(inv.getItem(i))) continue;
                int take = Math.min(left[i], want - got[k]);
                left[i] -= take;
                got[k] += take;
            }
        }
        return got;
    }

    /** Quantas vezes a mochila da para fazer, ate {@code max}. */
    public static int times(Way w, Inventory inv, int max) {
        int n = 0;
        while (n < max) {
            int[] got = have(w, inv, n + 1);
            for (int k = 0; k < got.length; k++) if (got[k] < w.needs.get(k).count * (n + 1)) return n;
            n++;
        }
        return n;
    }

    private static Component name(Ingredient i, Inventory inv) {
        for (int k = 0; k < 36; k++) if (!inv.getItem(k).isEmpty() && i.test(inv.getItem(k))) return inv.getItem(k).getItem().getDescription();
        return i.getItems()[0].getItem().getDescription();
    }

    private static MutableComponent list(List<Component> parts) {
        MutableComponent c = Component.empty();
        for (int i = 0; i < parts.size(); i++) c.append(i == 0 ? "" : ", ").append(parts.get(i));
        return c;
    }

    private static Component part(int n, Component name) { return Component.literal(n + "x ").append(name); }

    /** Resposta completa, ou null se o item nao tem receita. */
    @Nullable
    public static List<Component> explain(Player p, Item item, int quantity) {
        for (com.modtek.ai.bench.BenchProject pr : com.modtek.ai.bench.BenchProject.values()) {
            if (!pr.result().is(item)) continue;                                        // feito a mao, etapa por etapa
            List<Component> all = new ArrayList<>();
            for (var s : pr.steps()) {
                for (var n : pr.needs(s)) all.add(part(n.getCount(), n.getHoverName()));
                if (s == com.modtek.ai.bench.BenchStep.ACID) all.add(part(1, new ItemStack(com.modtek.core.ModFluids.INDUSTRIAL_ACID_BUCKET.get()).getHoverName()));
            }
            return List.of(Component.translatable("ai.modtek.recipe.bench", item.getDescription(), list(all)));
        }
        Way w = best(p, item);
        Map<Item, Integer> whole = structure(item);
        if (w == null && whole.isEmpty()) return null;
        Inventory inv = p.getInventory();
        List<Component> out = new ArrayList<>();
        Set<Item> missingItems = new LinkedHashSet<>();
        if (w != null) {
            int runs = (quantity + w.makes - 1) / w.makes;
            out.add(Component.translatable("ai.modtek.recipe.made", part(runs * w.makes, item.getDescription()), w.station));
            int[] got = have(w, inv, runs);
            List<Component> needs = new ArrayList<>(), missing = new ArrayList<>();
            for (int k = 0; k < got.length; k++) {
                Need n = w.needs.get(k);
                int want = n.count * runs;
                needs.add(part(want, name(n.what, inv)));
                if (got[k] >= want) continue;
                missing.add(part(want - got[k], name(n.what, inv)));
                missingItems.add(n.what.getItems()[0].getItem());
            }
            out.add(Component.translatable("ai.modtek.recipe.need", list(needs)));
            int can = times(w, inv, 64);
            if (missing.isEmpty()) out.add(Component.translatable("ai.modtek.recipe.ready", can * w.makes));
            else {
                out.add(Component.translatable("ai.modtek.recipe.missing", list(missing)));
                if (can > 0) out.add(Component.translatable("ai.modtek.recipe.partial", can * w.makes));
            }
        }
        if (!whole.isEmpty()) {
            List<Component> all = new ArrayList<>(), missing = new ArrayList<>();
            whole.forEach((b, n) -> {
                int have = inv.countItem(b);
                all.add(part(n * quantity, b.getDescription()));
                if (have < n * quantity) {
                    missing.add(part(n * quantity - have, b.getDescription()));
                    missingItems.add(b);
                }
            });
            out.add(Component.translatable("ai.modtek.recipe.structure", list(all)));
            out.add(missing.isEmpty() ? Component.translatable("ai.modtek.recipe.structure_ready") : Component.translatable("ai.modtek.recipe.missing", list(missing)));
        }
        int shown = 0;
        for (Item m : missingItems) {
            Way sub = shown < 3 ? best(p, m) : null;
            if (sub == null || sub.rank >= 6) continue;
            shown++;
            out.add(Component.translatable("ai.modtek.recipe.sub", m.getDescription(), sub.station, list(sub.needs.stream().map(n -> part(n.count, name(n.what, inv))).toList())));
        }
        return out;
    }

    /** Blocos da estrutura que este terminal comanda. */
    public static Map<Item, Integer> structure(Item item) {
        Map<Item, Integer> out = new LinkedHashMap<>();
        if (item instanceof BlockItem b)
            for (MultiblockPlans.Cell c : MultiblockPlans.of(b.getBlock().defaultBlockState(), BlockPos.ZERO))
                if (c.want() != null && c.want().asItem() != item) out.merge(c.want().asItem(), 1, Integer::sum);
        return out;
    }

    /** Ate seis coisas do mod que usam este item. */
    public static List<Component> uses(Player p, Item item) {
        Set<Item> out = new LinkedHashSet<>();
        ItemStack stack = new ItemStack(item);
        for (Recipe<?> r : p.level().getRecipeManager().getRecipes()) {
            ItemStack made = r.getResultItem(p.level().registryAccess());
            if (made.isEmpty() || made.is(item) || !r.getId().getNamespace().equals("modtek")) continue;
            List<Ingredient> in = r instanceof LeachingRecipe l ? List.of(l.input()) : r.getIngredients();
            if (in.stream().anyMatch(i -> !i.isEmpty() && i.test(stack))) out.add(made.getItem());
        }
        return out.stream().limit(6).map(Item::getDescription).toList();
    }
}
