package com.modtek.surgery;

import net.minecraft.network.chat.Component;

/**
 * Chips implantados pela Camara Cirurgica (Fase 4). Cada chip tem nivel, carga neural (o jogador suporta
 * {@link #MAX_LOAD} pontos ao todo: precisa escolher), e o que a operacao exige do Data-Center:
 * CPU minima do cluster, Unidades de Resfriamento ativas e temperatura maxima dos racks, energia e duracao.
 *
 * <p>Chips de suporte (nivel 1-2): utilidades do engenheiro. Chips de pilar (nivel 3): abrem os sistemas de
 * ondas e sinais da Fase 5 (Fotonica, Cimatica, Ecos).
 */
public enum ImplantType {
    //               id                        nivel carga  CPU  coolers  temp max  FE      segundos
    NEURAL_LINK("neural_link_implant",          1,   1,    10,   0,      70f,      5_000,  10),
    OPTIC_HUD("optic_hud_implant",              1,   1,    10,   0,      70f,      5_000,  10),
    EXO_SERVO("exo_servo_implant",              2,   2,    40,   1,      60f,      20_000, 15),
    THERMAL_CORE("thermal_core_implant",        2,   2,    40,   1,      60f,      20_000, 15),
    KINETIC_SHIELD("kinetic_shield_implant",    2,   2,    40,   1,      60f,      20_000, 15),
    PHOTONIC("photonic_chip",                   3,   3,    80,   2,      45f,      50_000, 22),
    CYMATIC("cymatic_chip",                     3,   3,    80,   2,      45f,      50_000, 22),
    ECHO("echo_chip",                           3,   3,    80,   2,      45f,      50_000, 22);

    /** Carga neural maxima do jogador: da para 2 chips de pilar + 1 de suporte, ou varios de suporte. */
    public static final int MAX_LOAD = 8;

    public final String id;
    public final int tier, load, cpu, coolers, ticks, fe;
    public final float maxTemp;

    ImplantType(String id, int tier, int load, int cpu, int coolers, float maxTemp, int fe, int seconds) {
        this.id = id;
        this.tier = tier;
        this.load = load;
        this.cpu = cpu;
        this.coolers = coolers;
        this.maxTemp = maxTemp;
        this.fe = fe;
        this.ticks = seconds * 20;
    }

    public boolean pillar() {
        return tier >= 3;
    }

    public Component displayName() {
        return Component.translatable("item.modtek." + id);
    }

    public Component shortDesc() {
        return Component.translatable("tooltip.modtek.implant." + id);
    }
}
