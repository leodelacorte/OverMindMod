package com.modtek.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/**
 * Motor de regras automaticas em linguagem natural ("se X entao Y") da IA do ModTek.
 * 100% local, offline e persistido no NBT do Terminal de IA.
 */
public final class AiRuleEngine {
    public static final int MAX_RULES = 12;
    private static final Pattern NUMBER = Pattern.compile("\\d+");

    public enum Condition {
        TEMP_ABOVE,
        RACK_HOT,
        ENERGY_DEFICIT,
        NIGHT,
        DAY,
        NO_UPS,
        CAMERA_THREAT,
        UPS_LOW
    }

    public enum Action {
        START_ALL,
        STOP_ALL
    }

    public static final class Rule {
        public final Condition condition;
        public final int threshold;
        public final Action action;
        public final String target;
        public long lastFiredTick = -1000L;
        public boolean lastState = false;

        public Rule(Condition condition, int threshold, Action action, String target) {
            this.condition = condition;
            this.threshold = threshold;
            this.action = action;
            this.target = target == null ? "" : target;
        }

        public Component describe() {
            return Component.translatable("ai.modtek.rule", Component.translatable("ai.modtek.rule.if." + condition.name().toLowerCase(java.util.Locale.ROOT), threshold),
                    Component.translatable("ai.modtek.rule.then." + action.name().toLowerCase(java.util.Locale.ROOT)));
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Cond", condition.name());
            t.putInt("Thresh", threshold);
            t.putString("Act", action.name());
            t.putString("Target", target);
            t.putLong("LastTick", lastFiredTick);
            t.putBoolean("LastState", lastState);
            return t;
        }

        @Nullable
        public static Rule load(CompoundTag t) {
            try {
                Rule r = new Rule(
                        Condition.valueOf(t.getString("Cond")),
                        t.getInt("Thresh"),
                        Action.valueOf(t.getString("Act")),
                        t.getString("Target")
                );
                r.lastFiredTick = t.getLong("LastTick");
                r.lastState = t.getBoolean("LastState");
                return r;
            } catch (Exception e) {
                return null;
            }
        }
    }

    private AiRuleEngine() {}

    /** Interpreta uma frase normalizada em portugues/ingles como regra "se X entao Y". */
    @Nullable
    public static Rule parse(String normalized) {
        if (normalized == null || normalized.isBlank()) return null;
        boolean hasTrigger = AiWords.has(normalized, "quando") || AiWords.has(normalized, "se ")
                || AiWords.has(normalized, "toda noite") || AiWords.has(normalized, "todo dia")
                || AiWords.has(normalized, "ao anoitecer") || AiWords.has(normalized, "ao amanhecer");
        if (!hasTrigger) return null;

        Condition cond = null;
        int thresh = 80;
        if (AiWords.has(normalized, "noite") || AiWords.has(normalized, "anoitecer")) {
            cond = Condition.NIGHT;
        } else if (AiWords.has(normalized, "dia") || AiWords.has(normalized, "amanhecer")) {
            cond = Condition.DAY;
        } else if (AiWords.has(normalized, "superaquec") || AiWords.has(normalized, "overheat")) {
            cond = Condition.RACK_HOT;
        } else if (AiWords.has(normalized, "camera") || AiWords.has(normalized, "intrus") || AiWords.has(normalized, "invasor") || AiWords.has(normalized, "ameaca")) {
            cond = Condition.CAMERA_THREAT;
        } else if ((AiWords.has(normalized, "ups") || AiWords.has(normalized, "nobreak") || AiWords.has(normalized, "bateria"))
                && (AiWords.has(normalized, "baix") || AiWords.has(normalized, "menos") || AiWords.has(normalized, "frac") || NUMBER.matcher(normalized).find())) {
            cond = Condition.UPS_LOW;
            Matcher m = NUMBER.matcher(normalized);
            thresh = m.find() ? Math.max(5, Math.min(90, Integer.parseInt(m.group()))) : 25;
        } else if (AiWords.has(normalized, "sem ups") || AiWords.has(normalized, "acabar ups") || AiWords.has(normalized, "sem nobreak")) {
            cond = Condition.NO_UPS;
        } else if (AiWords.has(normalized, "energ") || AiWords.has(normalized, "saldo") || AiWords.has(normalized, "deficit")) {
            cond = Condition.ENERGY_DEFICIT;
        } else if (AiWords.has(normalized, "temp") || AiWords.has(normalized, "grau") || AiWords.has(normalized, "calor") || AiWords.has(normalized, "rack")) {
            cond = Condition.TEMP_ABOVE;
            Matcher m = NUMBER.matcher(normalized);
            if (m.find()) {
                thresh = Math.max(30, Math.min(95, Integer.parseInt(m.group())));
            }
        }
        if (cond == null) return null;

        boolean turnOff = AiWords.ruleOff(normalized), turnOn = AiWords.ruleOn(normalized);
        if (turnOff == turnOn || AiWords.negated(normalized)) return null;

        Action act = turnOff ? Action.STOP_ALL : Action.START_ALL;
        return new Rule(cond, thresh, act, "");
    }

    public static boolean matches(Rule r, float maxTemp, int hotRacks, int netFe, boolean isNight, boolean hasUps) {
        return matches(r, maxTemp, hotRacks, netFe, isNight, hasUps, 0, hasUps ? 100 : 0);
    }

    public static boolean matches(Rule r, float maxTemp, int hotRacks, int netFe, boolean isNight, boolean hasUps,
                                  int cameraThreats, int upsPct) {
        return switch (r.condition) {
            case TEMP_ABOVE -> maxTemp >= r.threshold;
            case RACK_HOT -> hotRacks > 0;
            case ENERGY_DEFICIT -> netFe < 0;
            case NIGHT -> isNight;
            case DAY -> !isNight;
            case NO_UPS -> !hasUps;
            case CAMERA_THREAT -> cameraThreats > 0;
            case UPS_LOW -> !hasUps || upsPct <= r.threshold;
        };
    }

    public static ListTag saveList(List<Rule> rules) {
        ListTag list = new ListTag();
        for (Rule r : rules) list.add(r.save());
        return list;
    }

    public static List<Rule> loadList(ListTag list) {
        List<Rule> out = new ArrayList<>();
        for (Tag raw : list) {
            if (raw instanceof CompoundTag ct) {
                Rule r = Rule.load(ct);
                if (r != null) out.add(r);
            }
        }
        return out;
    }
}
