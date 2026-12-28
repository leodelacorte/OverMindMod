package com.modtek.ai;

import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Chips de personalidade encaixaveis no Terminal de IA e no Androide Robotico.
 * Cada chip altera o tom de fala, a cor do visor do robo e o foco dos comentarios da IA.
 */
public enum AiPersonality {
    ANALYST("analyst", 0xFF35D6F0, ChatFormatting.AQUA),
    ENGINEER("engineer", 0xFFFFB347, ChatFormatting.GOLD),
    SENTINEL("sentinel", 0xFFFF5A4A, ChatFormatting.RED),
    CHAOTIC("chaotic", 0xFFB388FF, ChatFormatting.LIGHT_PURPLE),
    COMPANION("companion", 0xFF4CE09B, ChatFormatting.GREEN);

    public final String id;
    public final int color;
    public final ChatFormatting chatColor;

    AiPersonality(String id, int color, ChatFormatting chatColor) {
        this.id = id;
        this.color = color;
        this.chatColor = chatColor;
    }

    public static AiPersonality byId(String raw) {
        if (raw == null || raw.isBlank()) return ANALYST;
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        for (AiPersonality p : values()) {
            if (p.id.equals(norm) || p.name().toLowerCase(Locale.ROOT).equals(norm)) return p;
        }
        return ANALYST;
    }

    public static AiPersonality byOrdinal(int ord) {
        AiPersonality[] vals = values();
        return ord >= 0 && ord < vals.length ? vals[ord] : ANALYST;
    }

    private Component text(String what, Object... args) { return Component.translatable("ai.modtek.chip." + id + "." + what, args); }

    public MutableComponent title() { return Component.translatable("ai.modtek.chip." + id); }

    /** "[IA · Analista] " */
    public MutableComponent prefix() { return Component.translatable("ai.modtek.prefix", title()).append(" "); }

    public Component greeting(String name, int version, boolean degraded) { return text(degraded ? "weak" : "hello", name + " v" + Math.max(1, version) + ".0"); }

    private static int flavorCursor;

    /** O comentario do chip no fim da resposta: muda a cada vez, e muda de tom quando a base esta com problema. */
    public Component flavor(boolean trouble) { return text((trouble ? "bad." : "flavor.") + Math.floorMod(flavorCursor++, 3)); }

    public Component modeLine(Component mode) { return text("mode", mode); }

    // ---- Perks reais de gameplay quando instalado no Androide ----
    public float feDrainMultiplier() {
        return switch (this) {
            case ANALYST -> 0.70f;
            case CHAOTIC -> 1.25f;
            default -> 1.0f;
        };
    }

    public float thermalAlertTemp() {
        return this == ANALYST ? 70f : 80f;
    }

    public float damageMultiplier() {
        return this == SENTINEL ? 1.40f : 1.0f;
    }

    public float moveSpeedMultiplier() {
        return this == CHAOTIC ? 1.25f : 1.0f;
    }

    public double pickupRadius() {
        return (this == COMPANION || this == ENGINEER) ? 5.0 : 3.5;
    }

    public int workIntervalTicks() {
        return this == ENGINEER ? 20 : 40;
    }

    public int patrolRadius() {
        return this == SENTINEL ? 20 : 16;
    }

    // ---- Perks reais no Data Center / Terminal de IA ----
    public float trainSpeedMultiplier() {
        return switch (this) {
            case ENGINEER -> 1.15f;
            case CHAOTIC -> 1.25f;
            default -> 1.0f;
        };
    }

    public float cameraAlertCooldownMultiplier() {
        return this == SENTINEL ? 0.5f : 1.0f;
    }

    public float rackHeatMultiplier() {
        return switch (this) {
            case ANALYST -> 0.95f;
            case CHAOTIC -> 1.10f;
            default -> 1.0f;
        };
    }

    public Component perkSummary() { return text("perk"); }
}
