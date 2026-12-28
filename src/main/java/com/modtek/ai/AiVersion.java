package com.modtek.ai;

/**
 * Modelos de IA e o hardware minimo do cluster (soma dos racks ligados) para treinar e manter cada um online.
 * O treino dura {@code trainTicks} divididos pela velocidade do cluster (1 + pontos de CPU / 20).
 */
public enum AiVersion {
    NONE(0, 0, 0, 0, 0),
    /** v1.0 basica ("burra"): respostas curtas, so energia basica. */
    V1(16, 16, 500, 1, 2_400),
    /** v2.0 intermediaria: monitora todas as usinas, alertas de temperatura. */
    V2(128, 128, 5_000, 1, 6_000),
    /** v3.0 avancada (multi-agente): controle remoto e diagnostico detalhado. */
    V3(512, 512, 20_000, 1, 12_000),
    /** v4.0 quantica (modelo gigante): exige varios racks; otimizacao automatica da base. */
    V4(2_048, 2_048, 100_000, 2, 24_000);

    public final long ram, vram, storage;
    public final int racks, trainTicks;

    AiVersion(long ram, long vram, long storage, int racks, int trainTicks) {
        this.ram = ram;
        this.vram = vram;
        this.storage = storage;
        this.racks = racks;
        this.trainTicks = trainTicks;
    }

    public boolean meets(long ram, long vram, long storage, int racks) {
        return this != NONE && ram >= this.ram && vram >= this.vram && storage >= this.storage && racks >= this.racks;
    }

    public static AiVersion byId(int id) {
        AiVersion[] v = values();
        return id >= 0 && id < v.length ? v[id] : NONE;
    }

    public String label() {
        return this == NONE ? "-" : "v" + ordinal() + ".0";
    }
}
