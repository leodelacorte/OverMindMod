package com.modtek.ai;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * O que a IA v2 em diante guarda de cada base: o que foi construido e em que dia, o jeito de jogar do dono e os acidentes.
 * Vive em {@link AiMemorySavedData}; aqui fica so o que ela faz com essas lembrancas.
 */
public final class AiPast {
    public static final int VERSION = 2;

    private AiPast() {}

    public static long day(net.minecraft.world.level.Level l) { return l.getDayTime() / 24_000 + 1; }

    /** Uma usina deste tipo gerou pela primeira vez aqui? Guarda e conta. */
    public static boolean built(AiMemorySavedData d, String net, String block, long day) {
        CompoundTag p = d.past(net), b = p.getCompound("Built");
        if (b.contains(block)) return false;
        b.putLong(block, day);
        p.put("Built", b);
        if (!p.contains("Born")) p.putLong("Born", day);
        d.setDirty();
        return true;
    }

    /** {@code kind}: heat, blackout, stopped, camera, dry. */
    public static void accident(AiMemorySavedData d, String net, String kind, long day) {
        CompoundTag p = d.past(net), b = p.getCompound("Bad");
        b.putInt(kind, b.getInt(kind) + 1);
        p.put("Bad", b);
        p.putString("LastBad", kind);
        p.putLong("LastBadDay", day);
        d.setDirty();
    }

    /** {@code style}: builder, crafter, commander, guard, planner. */
    public static void habit(AiMemorySavedData d, String net, AiAssistant.Effect e, long day) {
        String k = switch (e) {
            case BUILD_STRUCTURE, BUILD_SIM, BUILD_STATUS, RESUME_BUILD -> "builder";
            case SHOW_RECIPE -> "crafter";
            case START_ALL, STOP_ALL, START_ONE, STOP_ONE, TOGGLE_AUTO, OVERCLOCK, ADD_RULE -> "commander";
            case CAMERA_STATUS, SET_PASSWORD, USE_POWER -> "guard";
            case SET_GOAL, SHOW_GOAL, FORECAST, SUGGEST -> "planner";
            default -> null;
        };
        CompoundTag p = d.past(net);
        p.putInt("Talks", p.getInt("Talks") + 1);
        p.putLong("Seen", day);
        if (!p.contains("Born")) p.putLong("Born", day);
        if (k != null) {
            CompoundTag h = p.getCompound("Habits");
            h.putInt(k, h.getInt(k) + 1);
            p.put("Habits", h);
        }
        d.setDirty();
    }

    private static String top(CompoundTag t) {
        String best = "";
        for (String k : t.getAllKeys()) if (best.isEmpty() || t.getInt(k) > t.getInt(best)) best = k;
        return best;
    }

    /** O jeito de jogar que mais aparece, depois de umas conversas; "" = ainda nao sabe. */
    public static String style(CompoundTag past) {
        CompoundTag h = past.getCompound("Habits");
        String k = top(h);
        return k.isEmpty() || h.getInt(k) < 5 ? "" : k;
    }

    private static Component name(String block) { return Component.translatable("block." + block.replace(':', '.')); }

    /** "O que voce lembra?" */
    public static List<Component> tell(CompoundTag p, long day) {
        List<Component> out = new ArrayList<>();
        if (!p.contains("Born")) return List.of(Component.translatable("ai.modtek.past.nothing"));
        out.add(Component.translatable("ai.modtek.past.since", p.getLong("Born"), Math.max(0, day - p.getLong("Born")), p.getInt("Talks")));
        CompoundTag bad = p.getCompound("Bad");
        if (!bad.isEmpty()) out.add(Component.translatable("ai.modtek.past.bad", Component.translatable("ai.modtek.past.bad." + top(bad)), bad.getInt(top(bad)), p.getLong("LastBadDay")));
        else out.add(Component.translatable("ai.modtek.past.clean"));
        String s = style(p);
        if (!s.isEmpty()) out.add(Component.translatable("ai.modtek.past.style." + s));
        CompoundTag foes = p.getCompound("Body").getCompound("Foes");                                  // o corpo e ela: o que ele viveu, ela lembra
        if (!foes.isEmpty()) out.add(Component.translatable("ai.modtek.past.body", com.modtek.surgery.BodyMind.foeName(top(foes)), foes.getInt(top(foes))));
        CompoundTag b = p.getCompound("Built");
        if (!b.isEmpty()) {
            MutableComponent all = Component.empty();
            int i = 0;
            for (String k : b.getAllKeys().stream().sorted(java.util.Comparator.comparingLong(b::getLong)).limit(6).toList()) all.append(i++ == 0 ? "" : ", ").append(Component.translatable("ai.modtek.past.item", name(k), b.getLong(k)));
            out.add(Component.translatable("ai.modtek.past.built", all));
        }
        return out;
    }

    /** Uma lembranca para por no "oi", ou null. Muda de um dia para o outro. */
    @Nullable
    public static Component hello(CompoundTag p, long day) {
        List<Component> can = new ArrayList<>();
        if (p.contains("LastBad") && day - p.getLong("LastBadDay") <= 5) can.add(Component.translatable("ai.modtek.past.hello.bad", Component.translatable("ai.modtek.past.bad." + p.getString("LastBad")), p.getLong("LastBadDay")));
        CompoundTag b = p.getCompound("Built");
        String newest = "";
        for (String k : b.getAllKeys()) if (newest.isEmpty() || b.getLong(k) > b.getLong(newest)) newest = k;
        if (!newest.isEmpty()) can.add(Component.translatable("ai.modtek.past.hello.built", name(newest), b.getLong(newest)));
        String s = style(p);
        if (!s.isEmpty()) can.add(Component.translatable("ai.modtek.past.hello." + s));
        if (p.contains("Born") && day - p.getLong("Born") >= 10) can.add(Component.translatable("ai.modtek.past.hello.days", day - p.getLong("Born")));
        return can.isEmpty() ? null : can.get((int) Math.floorMod(day + p.getInt("Talks"), can.size()));
    }
}
