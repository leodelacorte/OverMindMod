package com.modtek.sovereign.energy;

import net.minecraft.world.item.ItemStack;

/** O que cada liga em que o peitoral foi forjado faz de especial. */
public final class MetalPerks {
    private MetalPerks() {
    }

    /** Quanto tempo os corações de metal duram, em ticks. */
    public static int heartsDuration(ItemStack chest) {
        return switch (ForgedMetal.of(chest)) {
            case GOLD -> 600;
            case TARNIO -> 760;
            case BARKON, SULEN, KIRAL, ZARKIO -> 560;
            default -> 400;
        };
    }

    /** Espera entre dois usos dos corações de metal, em ticks. */
    public static int heartsCooldown(ItemStack chest) {
        return switch (ForgedMetal.of(chest)) {
            case COPPER -> 800;
            case ZARKIO, SULEN -> 700;
            case TARNIO -> 600;
            default -> 1200;
        };
    }

    /** Quanto do metal do projétil engolido volta para a reserva, em múltiplos do básico. */
    public static float refund(ItemStack chest) {
        return switch (ForgedMetal.of(chest)) {
            case IRON, ORIGINAL -> 2.0F;
            case KIRAL -> 3.0F;
            case ZARKIO, SULEN -> 2.2F;
            default -> 1.0F;
        };
    }

    /** Resistência a empurrões. */
    public static double knockback(ItemStack chest) {
        return switch (ForgedMetal.of(chest)) {
            case NETHERITE -> 0.6D;
            case BARKON -> 1.0D;
            case TARNIO -> 0.7D;
            default -> 0.0D;
        };
    }

    /** Corações de metal também protegem do fogo. */
    public static boolean heartsFireproof(ItemStack chest) {
        ForgedMetal m = ForgedMetal.of(chest);
        return m == ForgedMetal.NETHERITE || m == ForgedMetal.BARKON;
    }

    /** Bônus multiplicativo de velocidade de movimento (Zárkio / Súlen). */
    public static double speedBonus(ItemStack chest) {
        return switch (ForgedMetal.of(chest)) {
            case ZARKIO -> 0.35D;
            case SULEN -> 0.18D;
            default -> 0.0D;
        };
    }

    /** Bônus de vida máxima em pontos de vida (Tárnio = +8.0 = +4 corações). */
    public static double maxHealthBonus(ItemStack chest) {
        return ForgedMetal.of(chest) == ForgedMetal.TARNIO ? 8.0D : 0.0D;
    }

    /** Bônus multiplicativo de dano de ataque (Bárkon = +35%, Kíral = +20% precisão). */
    public static double attackBonus(ItemStack chest) {
        return switch (ForgedMetal.of(chest)) {
            case BARKON -> 0.35D;
            case KIRAL -> 0.20D;
            default -> 0.0D;
        };
    }

    /** Kíral devolve projéteis direto para quem atirou! */
    public static boolean reflectsProjectiles(ItemStack chest) {
        return ForgedMetal.of(chest) == ForgedMetal.KIRAL;
    }

    /** Tárnio regenera durabilidade das 4 peças automaticamente (Remendo natural). */
    public static boolean selfMends(ItemStack chest) {
        return ForgedMetal.of(chest) == ForgedMetal.TARNIO;
    }

    /** Súlen aplica congelamento/lentidão nos inimigos atingidos e acelera na água. */
    public static boolean chillsTargets(ItemStack chest) {
        return ForgedMetal.of(chest) == ForgedMetal.SULEN;
    }

    /** Bárkon empurra inimigos para longe e causa dano em área ao atacar. */
    public static boolean heavyImpact(ItemStack chest) {
        return ForgedMetal.of(chest) == ForgedMetal.BARKON;
    }
}
