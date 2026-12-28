package com.modtek.machines.supercritical;

/**
 * Gas de trabalho da Camara Supercritica (ciclo fechado). Ponto critico real de cada gas: acima de {@code pc} MPa
 * E de {@code tc} graus C o fluido vira supercritico e a turbina rende {@code baseOutput} FE/t.
 * {@code safePressure} e a pressao em que a valvula de alivio do teto abre sozinha.
 */
public enum SupercriticalGas {
    NONE(0f, 0f, 0, 1f),
    /** CO2: Pc 7,38 MPa / Tc 31,1 C. */
    CO2(7.38f, 31.1f, 6_000, 20f),
    /** Gas nobre (xenonio): Pc 5,84 MPa / Tc 16,6 C. Rende mais, mas aguenta menos pressao. */
    NOBLE(5.84f, 16.6f, 16_000, 16f);

    public final float pc, tc, safePressure;
    public final int baseOutput;

    SupercriticalGas(float pc, float tc, int baseOutput, float safePressure) {
        this.pc = pc;
        this.tc = tc;
        this.baseOutput = baseOutput;
        this.safePressure = safePressure;
    }

    public static SupercriticalGas byId(int id) {
        SupercriticalGas[] v = values();
        return id >= 0 && id < v.length ? v[id] : NONE;
    }
}
