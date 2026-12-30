package com.modtek.colony;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A rainha: a IA do PC manda na colonia. "faz 10 motores", "faz 2 modulos de velocidade", "cria 2 formigas carregadoras", "colonia", "cancela o pedido
 * da colonia". So codigo local, por palavras.
 */
public final class AntQueen {
    public static final int RANGE = 32, MAX_ORDER = 999;

    private static final Pattern ORDER = Pattern.compile("\\b(?:quero|queria|preciso de|preciso|produza|produz|produzir|fabrique|fabrica|fabricar|faca|faz|fazer|i want|i need|make|produce|build)\\s+(\\d{1,4}|um|uma|a|one)\\s+(?:de\\s+)?"
            + "(motor(?:es)?(?: de acionamento)?|drive motors?|modulos? de (?:velocidade|eficiencia|alcance)|(?:speed|efficiency|range) (?:modules?|upgrades?))\\b");

    private static String product(String words) {
        if (words.contains("veloc") || words.startsWith("speed")) return "speed_upgrade";
        if (words.contains("efici") || words.startsWith("effic")) return "efficiency_upgrade";
        if (words.contains("alcance") || words.startsWith("range")) return "range_upgrade";
        return "drive_motor";
    }
    private static final Pattern BIRTH = Pattern.compile("\\b(?:cria|crie|criar|gera|gere|nova|novas|new|spawn|hatch)\\b.*?(carregadora|montadora|soldad[oa]|carrier|assembler|soldier)");
    private static final Pattern NUMBER = Pattern.compile("\\b(\\d{1,2})\\b");
    private static final Pattern STATUS = Pattern.compile("^(?:(?:como (?:esta|vai|anda)|status d[ae]?) )?(?:a |as )?(?:colonia|formigas|rainha|colony|ants)\\W*$");
    private static final Pattern CANCEL = Pattern.compile("\\b(?:cancela|cancelar|cancel|para|pare|stop)\\b.*\\b(?:colonia|formigas|motor(?:es)?|modulos?|colony|ants)\\b");

    private AntQueen() {}

    /** A resposta da rainha, ou null se a frase nao e sobre a colonia. */
    @Nullable
    public static List<Component> hear(ServerLevel level, BlockPos near, String raw) {
        String t = Normalizer.normalize(raw.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
        Matcher order = ORDER.matcher(t), birth = BIRTH.matcher(t);
        boolean asked = order.find() && !t.contains("por minuto") && !t.contains("por min") && !t.contains("per minute");
        boolean born = !asked && birth.find();
        boolean cancel = !asked && !born && CANCEL.matcher(t).find();
        if (!asked && !born && !cancel && !STATUS.matcher(t).find()) return null;
        AntNestBlockEntity nest = nearest(level, near);
        if (nest == null) return List.of(Component.translatable("ai.modtek.queen.no_nest", RANGE));
        List<Component> out = new ArrayList<>();
        if (asked) {
            String n = order.group(1);
            nest.order(product(order.group(2)), Math.min(MAX_ORDER, Character.isDigit(n.charAt(0)) ? Integer.parseInt(n) : 1));
            out.add(Component.translatable("ai.modtek.queen.order", nest.order(), nest.product().getDescription()));
            missing(nest, out);
        } else if (born) {
            hatch(nest, birth.group(1).startsWith("carr") ? AntRole.CARRIER : birth.group(1).startsWith("sol") ? AntRole.SOLDIER : AntRole.ASSEMBLER, t, out);
        } else if (cancel) {
            nest.order(0);
            out.add(Component.translatable("ai.modtek.queen.cancel"));
        } else {
            out.add(nest.report());
            if (nest.order() > 0) missing(nest, out);
        }
        return out;
    }

    /** Cada formiga nova custa um Motor de Acionamento dos baus da colonia. */
    private static void hatch(AntNestBlockEntity nest, AntRole role, String t, List<Component> out) {
        Matcher m = NUMBER.matcher(t);
        int want = m.find() ? Integer.parseInt(m.group(1)) : 1, made = 0;
        var motor = com.modtek.core.ModItems.DRIVE_MOTOR.get();
        while (made < want && nest.room() && nest.stock(motor) > 0) {
            if (!nest.take(motor)) break;
            if (!nest.lay(AntSpec.basic(role))) {
                nest.stash(new net.minecraft.world.item.ItemStack(motor));
                break;
            }
            made++;
        }
        out.add(Component.translatable("ai.modtek.queen.born", made));
        if (made < want) out.add(Component.translatable(!nest.room() ? "ai.modtek.queen.full" : "ai.modtek.queen.no_motor"));
    }

    /** O que falta nos baus para fechar o pedido, e se ha formiga para trabalhar. */
    private static void missing(AntNestBlockEntity nest, List<Component> out) {
        var made = LineRecipes.ALL.stream().map(LineRecipes.Step::resultItem).collect(java.util.stream.Collectors.toSet());
        nest.needs(new int[LineRecipes.ALL.size()]).forEach((item, n) -> {
            int lack = n - nest.stock(item);
            if (!made.contains(item) && lack > 0) out.add(Component.translatable("ai.modtek.queen.lack", lack, item.getDescription()));
        });
        if (nest.count(AntRole.CARRIER) > 0) nest.needs(new int[LineRecipes.ALL.size()]).keySet().stream()
                .filter(item -> Weights.of(new net.minecraft.world.item.ItemStack(item)) > nest.strongest())
                .forEach(item -> out.add(Component.translatable("ai.modtek.queen.heavy", item.getDescription(), AntSpec.kg(Weights.of(new net.minecraft.world.item.ItemStack(item))), AntSpec.kg(nest.strongest()))));
        if (nest.benches().isEmpty()) out.add(Component.translatable("ai.modtek.queen.no_bench"));
        if (nest.count(AntRole.CARRIER) == 0 || nest.count(AntRole.ASSEMBLER) == 0) out.add(Component.translatable("ai.modtek.queen.no_ants"));
    }

    @Nullable
    private static AntNestBlockEntity nearest(ServerLevel level, BlockPos near) {
        AntNestBlockEntity best = null;
        for (int x = (near.getX() - RANGE) >> 4; x <= (near.getX() + RANGE) >> 4; x++)
            for (int z = (near.getZ() - RANGE) >> 4; z <= (near.getZ() + RANGE) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values())
                    if (be instanceof AntNestBlockEntity n && near.distSqr(be.getBlockPos()) <= RANGE * RANGE
                            && (best == null || near.distSqr(be.getBlockPos()) < near.distSqr(best.getBlockPos()))) best = n;
            }
        return best;
    }
}
