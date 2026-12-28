package com.modtek.ai.bench;

/** As etapas da Bancada Neural, todas feitas com a mao. {@code fe}: energia gasta ao comecar; {@code least}: menor tempo possivel, em ticks. */
public enum BenchStep {
    CUT(1_000, 20), DRAW(200, 20), ACID(0, 40), SOLDER(500, 20), BRAIN(0, 20), NERVES(500, 30), COOL(0, 30), IGNITE(3_000, 40), WAKE(0, 40);

    public final int fe, least;

    BenchStep(int fe, int least) {
        this.fe = fe;
        this.least = least;
    }

    public String key() { return "gui.modtek.bench.step." + name().toLowerCase(java.util.Locale.ROOT); }
}
