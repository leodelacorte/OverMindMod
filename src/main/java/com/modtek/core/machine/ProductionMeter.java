package com.modtek.core.machine;

/** Quantos itens uma maquina fez nos ultimos 60 segundos. So na memoria: zera ao recarregar o mundo. */
public final class ProductionMeter {
    private final long[] second = new long[60];
    private final int[] made = new int[60];

    public void add(long gameTime, int count) {
        long s = gameTime / 20;
        int i = (int) (s % 60);
        if (second[i] != s) {
            second[i] = s;
            made[i] = 0;
        }
        made[i] += count;
    }

    public int perMinute(long gameTime) {
        long s = gameTime / 20;
        int sum = 0;
        for (int i = 0; i < 60; i++) if (s - second[i] < 60) sum += made[i];
        return sum;
    }
}
