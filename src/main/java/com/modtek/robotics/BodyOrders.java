package com.modtek.robotics;

import com.modtek.surgery.BodyPilot;
import com.modtek.surgery.PlayerBodyState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Ordens faladas para o corpo robotico: "minere 10 diamantes", "corta madeira", "fica de guarda", "volta". Tudo regra local. */
public final class BodyOrders {
    /** {@code mode} -1 = minerar {@code ore}; -2 = parar; -3 = a tarefa {@code task} ({@code plan}: planta da obra). */
    public record Order(@Nullable MineJob.Ore ore, int amount, int mode, @Nullable BodyTask.Kind task, String plan) {
        public Order(@Nullable MineJob.Ore ore, int amount, int mode) { this(ore, amount, mode, null, ""); }
    }

    private static final Pattern HOME = Pattern.compile("^(ia )?(vai|va|vamos|ir|me lev(a|e)|lev(a|e) eu|voa|voe|volt(a|e|ar)|go|take me|fly|return)( (de volta|back))?( (para|pra|a|ate|to))*( (casa|base|minha casa|minha base|home|the base|my base))$|^(ia )?go home$");
    private static final Pattern FIGHT = Pattern.compile("\\b(limp(a|e|ar) (a |essa |esta )?area|lut(a|e|ar)( por mim)?|mat(a|e|ar) (os |todos os |esses )?(monstros?|mobs?)|clear the area|fight|kill (the |all )?(mobs?|monsters?))\\b");
    private static final Pattern ROUND = Pattern.compile("\\b(faz(er)? (a |uma )?ronda|cuid(a|e|ar) d(a|as) (fabrica|usinas|maquinas)|inspecion(a|e|ar)|consert(a|e|ar) as (maquinas|usinas)|check the (factory|machines)|inspect)\\b");
    private static final Pattern BUILD = Pattern.compile("\\b(constro(i|a)|construir|constru(a|ir)|build)\\b");
    /** Mais especifico primeiro. */
    private static final Map<String, String> PLANS = new java.util.LinkedHashMap<>();

    static {
        PLANS.put("cabana|cabin", "casa_madeira");
        PLANS.put("casa|house", "casa_moderna");
        PLANS.put("galpao|hall|warehouse", "galpao_fabrica");
        PLANS.put("torre|antena|tower|antenna", "torre_antena");
        PLANS.put("trigo|wheat", "farm_trigo");
        PLANS.put("madeira|arvores?|wood|trees?", "farm_madeira");
        PLANS.put("pedra|pedregulho|stone|cobble\\w*", "farm_pedra");
    }

    private static final Pattern QUESTION = Pattern.compile("\\?|\\b(como|onde|quanto|quantos|quantas|quando|por ?que|pq|qual|quais|what|how|where|when|why|which|receita|recipe|nao|not|dont)\\b");
    private static final Pattern MINE = Pattern.compile("\\b(min(e|ar|era|ere|erar|erando)|cav(a|e|ar|uca)|escav\\w+|busc\\w+|procur\\w+|ach(a|e|ar)|encontr\\w+|peg(a|ue|ar)|colet\\w+|traz(er)?|traga|mine|dig|find|get|fetch|bring|collect)\\b");
    private static final Pattern STOP = Pattern.compile("^(ia )?(par(a|e|ar)|cancel(a|e|ar)?|volt(a|e|ar)|chega|stop|cancel|come back|return)( (tudo|agora|ai|aqui|o trabalho|de (minerar|cavar|trabalhar)|mining|now))*$");
    private static final Map<MineJob.Ore, String> WORDS = Map.ofEntries(
            Map.entry(MineJob.Ore.DIAMOND, "diamantes?|dimas?|diamonds?"), Map.entry(MineJob.Ore.IRON, "ferros?|iron"), Map.entry(MineJob.Ore.GOLD, "ouros?|gold"),
            Map.entry(MineJob.Ore.COAL, "carvao|carvoes|coal"), Map.entry(MineJob.Ore.COPPER, "cobres?|copper"), Map.entry(MineJob.Ore.REDSTONE, "redstones?"),
            Map.entry(MineJob.Ore.LAPIS, "lapis"), Map.entry(MineJob.Ore.TIN, "estanhos?|tin"), Map.entry(MineJob.Ore.ZINC, "zincos?|zinc"),
            Map.entry(MineJob.Ore.TITANIUM, "titanios?|titanium"), Map.entry(MineJob.Ore.QUARTZ, "quartzos?|quartz"), Map.entry(MineJob.Ore.DEBRIS, "netherite|netherita|detritos?|debris"));

    private BodyOrders() {}

    @Nullable
    public static Order parse(String raw) {
        String t = Normalizer.normalize(raw, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[.,!;]", " ").replaceAll("\\s+", " ").trim();
        if (HOME.matcher(t).matches()) return new Order(null, 0, -3, BodyTask.Kind.HOME, "");
        if (STOP.matcher(t).matches()) return new Order(null, 0, -2);
        if (QUESTION.matcher(t).find()) return null;
        if (BUILD.matcher(t).find()) {
            for (var e : PLANS.entrySet()) if (Pattern.compile("\\b(" + e.getKey() + ")\\b").matcher(t).find()) return new Order(null, 0, -3, BodyTask.Kind.BUILD, e.getValue());
            return null;
        }
        if (FIGHT.matcher(t).find()) return new Order(null, 0, -3, BodyTask.Kind.FIGHT, "");
        if (ROUND.matcher(t).find()) return new Order(null, 0, -3, BodyTask.Kind.FACTORY, "");
        if (Pattern.compile("^(ia )?(colh(e|a|er)) (tudo|a plantacao|o trigo)$|^harvest (all|everything)$").matcher(t).find()) return new Order(null, 0, -3, BodyTask.Kind.FARM, "");
        if (Pattern.compile("\\b(cort\\w+|derrub\\w+|chop|cut|peg(a|ue))\\b.*\\b(madeiras?|arvores?|lenha|troncos?|wood|trees?|logs?)\\b").matcher(t).find()) return new Order(null, 0, AiAndroidEntity.MODE_LUMBER);
        if (Pattern.compile("^(ia )?(colh(e|a|er)|harvest)\\b").matcher(t).find()) return new Order(null, 0, AiAndroidEntity.MODE_FARM);
        if (Pattern.compile("\\b(fi(ca|que) de (guarda|vigia)|patrulh(a|e)|patrol|stand guard)\\b").matcher(t).find())
            return new Order(null, 0, AiAndroidEntity.MODE_SENTINEL);
        if (!MINE.matcher(t).find()) return null;
        for (var e : WORDS.entrySet()) if (Pattern.compile("\\b(" + e.getValue() + ")\\b").matcher(t).find()) {
            Matcher n = Pattern.compile("\\b(\\d{1,3})\\b").matcher(t);
            return new Order(e.getKey(), n.find() ? Math.max(1, Integer.parseInt(n.group(1))) : e.getKey().amount, -1);
        }
        return null;
    }

    /** O corpo que vai obedecer: o que a IA ja dirige, ou o mais perto do dono. */
    @Nullable
    private static AiAndroidEntity near(ServerPlayer p) {
        if (BodyPilot.active(p)) return BodyPilot.body(p);
        List<AiAndroidEntity> all = p.level().getEntitiesOfClass(AiAndroidEntity.class, new AABB(p.blockPosition()).inflate(32), b -> b.isAlive() && b.ownerUuid() != null && b.isOwner(p) && b.pilot() == null);
        return all.stream().min(Comparator.comparingDouble(b -> b.distanceToSqr(p))).orElse(null);
    }

    /** Tenta cumprir. Falso = a frase nao e para o corpo (ou nao ha corpo por perto) e segue para a IA da base. */
    public static boolean hear(ServerPlayer p, String text, Consumer<Component> say) {
        return hear(p, text, say, false);
    }

    /** @param body falou direto com o corpo: "construa uma casa" e obra dele, e nao dos drones da base */
    public static boolean hear(ServerPlayer p, String text, Consumer<Component> say, boolean body) {
        Order o = parse(text);
        if (o != null && o.task == BodyTask.Kind.BUILD && !body) return false;
        return o != null && give(p, o, near(p), say);
    }

    public static boolean give(ServerPlayer p, Order o, @Nullable AiAndroidEntity bot, Consumer<Component> say) {
        if (o.mode == -2) {
            if (bot == null || bot.job() == null && bot.task() == null && !BodyPilot.active(p)) return false;
            if (bot.task() != null) bot.task().finish("stopped");
            else if (bot.job() != null) bot.job().finish("stopped");
            else BodyPilot.stop(p, Component.translatable("ai.modtek.pilot.back"));
            say.accept(line(bot, Component.translatable("ai.modtek.job.coming")));
            return true;
        }
        boolean inside = PlayerBodyState.isSynthetic(p);
        if (bot == null && !inside) return false;
        if (o.ore != null) {
            Component no = !p.level().dimension().equals(o.ore.dimension) ? Component.translatable("ai.modtek.job.wrong_world", o.ore.label())
                    : (bot != null ? bot.aiVersion() : com.modtek.surgery.BodyUnit.of(p).getInt("AiVersion")) < o.ore.version ? Component.translatable("ai.modtek.job.weak", o.ore.label(), o.ore.version) : null;
            if (no == null && inside && bot == null && com.modtek.surgery.RobotBody.battery(p) < 10_000) no = Component.translatable("ai.modtek.job.charge_first");
            if (no == null && inside && bot == null && !p.onGround()) no = Component.translatable("ai.modtek.job.land_first");
            if (no != null) {
                say.accept(no);
                return true;
            }
        }
        BodyTask task = null;
        if (o.task != null) {
            var bp = com.modtek.ai.builder.AiBlueprintLibrary.byId(o.plan);
            BlockPos home = o.task == BodyTask.Kind.HOME ? BodyTask.home(p) : null;
            var face = p.getDirection();
            boolean own = inside && (bot == null || bot.pilot() == null);
            BlockPos from = own || o.task == BodyTask.Kind.BUILD ? p.blockPosition() : bot.blockPosition(), spot = from.relative(face, 4).below();
            boolean free = p.getAbilities().instabuild;
            Component no = null;
            int version = own ? com.modtek.surgery.BodyMind.version(p) : bot.aiVersion();
            if ((own ? com.modtek.surgery.RobotBody.battery(p) : bot.energy()) < 5_000) no = Component.translatable("ai.modtek.job.charge_first");
            else if (o.task == BodyTask.Kind.HOME && home == null) no = Component.translatable("ai.modtek.task.no_home");
            else if (o.task == BodyTask.Kind.BUILD) {
                if (bp == null) return false;
                java.util.List<net.minecraft.world.item.ItemStack> have = new java.util.ArrayList<>(p.getInventory().items);
                if (!own) for (int i = 0; i < bot.backpack().getContainerSize(); i++) have.add(bot.backpack().getItem(i));
                else have.addAll(com.modtek.surgery.BodyUnit.build(p, p.level()).backpack().removeAllItems());
                Map<net.minecraft.world.item.Item, Integer> need = BodyTask.missing(p.serverLevel(), bp, spot, face, have);
                if (version < bp.minAiVersion()) no = Component.translatable("ai.modtek.task.build_version", bp.displayName(), bp.minAiVersion());
                else if (need == null) no = Component.translatable("ai.modtek.task.no_space", bp.displayName());
                else if (!free && !need.isEmpty()) {
                    var list = Component.literal("");
                    int n = 0;
                    for (var e : need.entrySet()) if (n++ < 6) list.append(n > 1 ? ", " : "").append(e.getValue() + "x ").append(e.getKey().getDescription());
                    no = Component.translatable("ai.modtek.task.need", bp.displayName(), need.size() > 6 ? list.append("...") : list);
                }
            }
            if (no != null) {
                say.accept(no);
                return true;
            }
            task = new BodyTask(o.task, o.task == BodyTask.Kind.HOME ? home : o.task == BodyTask.Kind.BUILD ? spot : from, o.plan, face, free);
        }
        if (inside && (bot == null || bot.pilot() == null)) bot = BodyPilot.start(p);                // no corpo: a IA assume este aqui
        if (bot == null) return false;
        if (task != null) {
            bot.setTask(task);
            say.accept(line(bot, Component.translatable("ai.modtek.task.start", task.kind.label())));
        } else if (o.ore != null) {
            BlockPos at = bot.blockPosition();
            bot.setJob(new MineJob(o.ore, o.amount, at, bot.getDirection(), bot.level().getMinBuildHeight()));
            if (bot.level().canSeeSky(at) && bot.job().layer() > at.getY() - 6)                 // ja esta na altura certa, mas do lado de fora: entra na terra
                bot.job().layer(Math.max(bot.level().getMinBuildHeight() + 6, at.getY() - 6));
            say.accept(line(bot, Component.translatable("ai.modtek.job.start", o.ore.label(), bot.job().wanted, bot.job().layer())));
        } else {
            bot.setJob(null);
            bot.setTask(null);
            bot.setMode(o.mode);
            say.accept(line(bot, Component.translatable("ai.modtek.job.mode", Component.translatable("gui.modtek.android.mode." + o.mode))));
        }
        return true;
    }

    private static Component line(AiAndroidEntity bot, Component text) {
        return bot.personality().prefix().append(text).withStyle(bot.personality().chatColor);
    }
}
