package com.modtek.ai;

import com.modtek.ai.brain.AiLexicon;
import com.modtek.ai.brain.AiRecipes;
import com.modtek.datacenter.HardwarePart;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Metas da IA v4: "quero 10 mil FE/t" vira um plano em etapas. Uma vez por segundo ela confere cada etapa no mundo e avisa
 * quando uma termina. A meta fica gravada no Terminal.
 */
public final class AiGoals {
    public static final int VERSION = 4;

    public enum Type { POWER, TRAIN, ITEM }

    /** O que o jogador pediu. {@code item}: so em ITEM. */
    public record Ask(Type type, long amount, String item) {
        public String save() { return type + " " + amount + " " + item; }

        @Nullable
        public static Ask load(String s) {
            String[] p = s.split(" ", 3);
            try {
                return new Ask(Type.valueOf(p[0]), Long.parseLong(p[1]), p.length > 2 ? p[2] : "");
            } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
                return null;
            }
        }

        public Component title() {
            return type == Type.POWER ? Component.translatable("ai.modtek.goal.power", number(amount)) : type == Type.TRAIN ? Component.translatable("ai.modtek.goal.train", amount)
                    : Component.translatable("ai.modtek.goal.item", amount, AiGoals.item(item).getDescription());
        }
    }

    /** O que ela confere. {@code blocks}: bloco da usina -> {quantas, quantas gerando}. */
    public record World(long gen, int issues, Map<String, int[]> blocks, int racks, long ram, long vram, long disk, int trained, @Nullable ServerPlayer owner) {}

    /** {@code check} em texto simples: "gen 10000", "count modtek:arc_reactor_controller 1"... */
    public record Step(Component text, String check, boolean done) {}

    /** Uma usina que o plano pode sugerir, e quanto ela rende de verdade, por baixo. */
    private record Plant(String block, int gives) {}

    private static final List<Plant> LADDER = List.of(new Plant("modtek:wind_turbine", 60), new Plant("modtek:supercritical_controller", 6_000),
            new Plant("modtek:crystallizer_controller", 20_000), new Plant("modtek:arc_reactor_controller", 30_000), new Plant("modtek:accelerator_controller", 800_000));

    private static final Pattern AIM = Pattern.compile("\\b(?:minha meta|a meta|meta|metas|objetivo|quero|queria|preciso de|chegar|plano|planeja|planeje|goal|target|i want|i need|reach|get to|plan)\\b");
    private static final Pattern FE = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(mil|k|m|mi|milhao|milhoes|million|thousand)?\\s*(?:de\\s+)?(?:(k|m)?fe\\b|(?:de )?energia|power|rf\\b)");
    private static final Pattern TRAIN = Pattern.compile("\\b(?:ia|ai|treinar|train|versao|version)\\b.*?\\bv?([2-4])\\b|\\bv([2-4])\\b");
    private static final Pattern STATUS = Pattern.compile("\\b(?:minhas? metas?|(?:como|quanto|qual|cade|mostra|ver|status|andamento) .*\\b(?:metas?|plano|objetivo)|(?:my|show|the) (?:goals?|plan)|goal status|metas?|goals?)$");
    private static final Pattern DROP = Pattern.compile("\\b(?:cancela\\w*|esquec\\w*|apaga\\w*|remov\\w*|deixa|larga|tira\\w*|cancel|drop|forget|remove)\\b.*\\b(?:metas?|plano|objetivo|goals?|plan)\\b");

    private AiGoals() {}

    // ------------------------------------------------------------------ entender
    /** "SHOW", "DROP", o pedido gravado, ou null se a frase nao e sobre metas. */
    @Nullable
    public static String hear(String raw) {
        String t = AiWords.normalize(raw), keep = java.text.Normalizer.normalize(raw.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        if (DROP.matcher(t).find()) return "DROP";
        if (AIM.matcher(t).find() && !AiWords.negated(t) && !t.matches(".*\\b(?:nao|dont|don t|do not)\\b.*") && !t.matches(".*\\b(?:quanto|quanta|gera|quando|por que|how much)\\b.*")) {
            Matcher m = FE.matcher(keep);
            if (m.find()) {
                double n = Double.parseDouble(m.group(1).matches("\\d+[.,]\\d{3}") ? m.group(1).replaceAll("[.,]", "") : m.group(1).replace(',', '.'));
                String unit = m.group(2) == null ? m.group(3) == null ? "" : m.group(3) : m.group(2);
                n *= unit.equals("mil") || unit.equals("k") || unit.equals("thousand") ? 1_000 : unit.isEmpty() ? 1 : 1_000_000;
                if (n >= 1) return new Ask(Type.POWER, (long) Math.min(n, 1e9), "").save();
            }
            boolean goal = t.matches(".*\\b(?:metas?|objetivo|plano|planeja|planeje|goal|target|plan)\\b.*");
            Matcher v = TRAIN.matcher(t);
            if ((goal || t.contains("trein") || t.contains("train")) && v.find()) return new Ask(Type.TRAIN, Integer.parseInt(v.group(1) != null ? v.group(1) : v.group(2)), "").save();
            if (goal) {
                String left = t.replaceAll("\\b(?:minha|meu|nova|novo|a|o|uma?|e|eh|meta|metas|objetivo|plano|planeja|planeje|para|pra|quero|fazer|ter|construir|montar|my|new|the|goal|target|plan|is|to|make|build|have|get|an|for)\\b", " ").replaceAll("\\s+", " ").trim();
                var found = left.isEmpty() ? null : AiLexicon.find(left);
                if (found != null && !found.none()) return new Ask(Type.ITEM, Math.max(1, Math.min(64, found.quantity())), BuiltInRegistries.ITEM.getKey(found.items().get(0)).toString()).save();
            }
        }
        return STATUS.matcher(t).find() && !t.contains("proxim") && !t.contains("next") ? "SHOW" : null;
    }

    // ------------------------------------------------------------------ planejar
    private static Item item(String id) {
        ResourceLocation r = ResourceLocation.tryParse(id);
        return r == null ? Items.AIR : BuiltInRegistries.ITEM.get(r);
    }

    static String number(long n) { return String.format(Locale.ROOT, "%,d", n).replace(',', '.'); }

    private static Step step(String check, String key, Object... args) { return new Step(Component.translatable("ai.modtek.goal.step." + key, args), check, false); }

    public static List<Step> plan(Ask a, World w) {
        List<Step> out = new ArrayList<>();
        switch (a.type) {
            case POWER -> {
                if (w.issues > 0) out.add(step("issues 0", "fix", w.issues));
                long gap = a.amount - w.gen;
                if (gap > 0) {
                    Plant p = LADDER.get(LADDER.size() - 1);
                    for (Plant x : LADDER) if ((long) x.gives * (x.gives < 1_000 ? 6 : 1) >= gap) {
                        p = x;
                        break;
                    }
                    int more = (int) Math.min(16, (gap + p.gives - 1) / p.gives), have = w.blocks.getOrDefault(p.block, new int[2])[0], on = w.blocks.getOrDefault(p.block, new int[2])[1];
                    Component name = item(p.block).getDescription();
                    out.add(step("item " + p.block + " " + more + " " + (have + more), "craft", more, name));
                    out.add(step("count " + p.block + " " + (have + more), "place", more, name));
                    out.add(step("run " + p.block + " " + (on + more), "run", name));
                    if (gap > 1_000 || w.gen > 0) out.add(step("gen " + (w.gen + gap / 2), "half", number(w.gen + gap / 2)));
                }
                out.add(step("gen " + a.amount, "reach", number(a.amount)));
            }
            case TRAIN -> {
                AiVersion v = AiVersion.byId((int) a.amount);
                if (w.racks < v.racks) out.add(step("racks " + v.racks, "racks", v.racks));
                if (w.ram < v.ram) out.add(step("ram " + v.ram, "ram", HardwarePart.gb(v.ram)));
                if (w.vram < v.vram) out.add(step("vram " + v.vram, "vram", HardwarePart.gb(v.vram)));
                if (w.disk < v.storage) out.add(step("disk " + v.storage, "disk", HardwarePart.gb(v.storage)));
                if (a.amount > w.trained + 1) out.add(step("trained " + (a.amount - 1), "train", a.amount - 1));
                out.add(step("trained " + a.amount, "train", a.amount));
            }
            case ITEM -> {
                Item i = item(a.item);
                AiRecipes.Way way = w.owner == null ? null : AiRecipes.best(w.owner, i);
                if (way != null) {
                    int runs = (int) ((a.amount + way.makes() - 1) / way.makes());
                    for (AiRecipes.Need n : way.needs()) {
                        ItemStack[] any = n.what().getItems();
                        if (any.length > 0 && out.size() < 6) out.add(step("item " + BuiltInRegistries.ITEM.getKey(any[0].getItem()) + " " + n.count() * runs, "gather", n.count() * runs, any[0].getItem().getDescription()));
                    }
                }
                out.add(step("item " + a.item + " " + a.amount, "make", a.amount, i.getDescription()));
            }
        }
        return out;
    }

    static boolean met(String check, World w) {
        String[] c = check.split(" ");
        long n = Long.parseLong(c[c.length - 1]);
        return switch (c[0]) {
            case "issues" -> w.issues == 0;
            case "gen" -> w.gen >= n;
            case "count" -> w.blocks.getOrDefault(c[1], new int[2])[0] >= n;
            case "run" -> w.blocks.getOrDefault(c[1], new int[2])[1] >= n;
            case "racks" -> w.racks >= n;
            case "ram" -> w.ram >= n;
            case "vram" -> w.vram >= n;
            case "disk" -> w.disk >= n;
            case "trained" -> w.trained >= n;
            case "item" -> c.length > 3 && w.blocks.getOrDefault(c[1], new int[2])[0] >= n || w.owner != null && w.owner.getInventory().countItem(item(c[1])) >= Long.parseLong(c[2]);
            default -> false;
        };
    }

    // ------------------------------------------------------------------ acompanhar
    /** A meta de uma rede. */
    public static final class Goal {
        public final Ask ask;
        public final List<Step> steps;

        public Goal(Ask ask, List<Step> steps) {
            this.ask = ask;
            this.steps = new ArrayList<>(steps);
        }

        /** Confere tudo. Devolve o que ela tem a dizer: cada etapa que terminou agora, e a meta cumprida no fim. */
        public List<Component> second(World w) {
            List<Component> say = new ArrayList<>();
            int last = steps.size() - 1;
            boolean won = met(steps.get(last).check, w);
            for (int i = 0; i < last; i++) {
                Step s = steps.get(i);
                if (s.done || !won && !met(s.check, w)) continue;
                steps.set(i, new Step(s.text, s.check, true));
                if (!won) say.add(Component.translatable("ai.modtek.goal.step_done", s.text, done(), steps.size()));
            }
            if (won) {
                steps.set(last, new Step(steps.get(last).text, steps.get(last).check, true));
                say.add(Component.translatable("ai.modtek.goal.won", ask.title()));
            } else if (!say.isEmpty()) say.add(Component.translatable("ai.modtek.goal.next", next().text));
            return say;
        }

        public int done() { return (int) steps.stream().filter(Step::done).count(); }

        public boolean won() { return steps.get(steps.size() - 1).done; }

        public Step next() { return steps.stream().filter(s -> !s.done).findFirst().orElse(steps.get(steps.size() - 1)); }

        public List<Component> lines() {
            List<Component> out = new ArrayList<>();
            out.add(Component.translatable("ai.modtek.goal.title", ask.title(), done(), steps.size()));
            for (Step s : steps) out.add(Component.literal(s.done ? " ✔ " : s == next() ? " ▶ " : " ○ ").append(s.text).withStyle(s.done ? net.minecraft.ChatFormatting.GREEN : s == next() ? net.minecraft.ChatFormatting.WHITE : net.minecraft.ChatFormatting.GRAY));
            return out;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Ask", ask.save());
            t.putString("Title", Component.Serializer.toJson(ask.title()));
            ListTag l = new ListTag();
            for (Step s : steps) {
                CompoundTag x = new CompoundTag();
                x.putString("Text", Component.Serializer.toJson(s.text));
                x.putString("Check", s.check);
                x.putBoolean("Done", s.done);
                l.add(x);
            }
            t.put("Steps", l);
            return t;
        }

        @Nullable
        public static Goal load(CompoundTag t) {
            Ask a = Ask.load(t.getString("Ask"));
            List<Step> steps = new ArrayList<>();
            for (Tag x : t.getList("Steps", Tag.TAG_COMPOUND)) if (x instanceof CompoundTag c) steps.add(new Step(Component.Serializer.fromJson(c.getString("Text")), c.getString("Check"), c.getBoolean("Done")));
            return a == null || steps.isEmpty() ? null : new Goal(a, steps);
        }
    }
}
