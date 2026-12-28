package com.modtek.robotics;

import javax.annotation.Nullable;

/**
 * O que denuncia o robo por baixo de uma skin de Minecraft. {@code eyes}: um bit por ponto do rosto 8x8 (linha a linha), os que
 * acendem; {@link #AUTO} = o mod procura. {@code light}: cor dos olhos, do LED e das luzes (0 = olhos na cor da propria skin e o
 * resto ciano). {@code level}: quanto de maquina aparece sempre.
 */
public record RobotTraits(long eyes, int light, int level) {
    public static final long AUTO = -1L;
    /** So olhos e nuca; mais LED e encaixes; mais um braco de metal; mais meio rosto. */
    public static final int DISGUISED = 0, ANDROID = 1, ARM = 2, FACE = 3;
    public static final int DEFAULT_LIGHT = 0x5BE3FF;
    public static final RobotTraits DEFAULT = new RobotTraits(AUTO, 0, ANDROID);

    public RobotTraits {
        light &= 0xFFFFFF;
        level = Math.max(DISGUISED, Math.min(FACE, level));
    }

    /** Cor das luzes que nao sao os olhos. */
    public int glow() { return light == 0 ? DEFAULT_LIGHT : light; }

    public String save() { return Long.toHexString(eyes) + "," + Integer.toHexString(light) + "," + level; }

    /** Texto estragado ou vazio (corpo de antes desta versao) vira o padrao. */
    public static RobotTraits load(@Nullable String s) {
        if (s == null || s.isEmpty() || s.length() > 32) return DEFAULT;
        String[] p = s.split(",");
        try {
            return p.length == 3 ? new RobotTraits(Long.parseUnsignedLong(p[0], 16), Integer.parseInt(p[1], 16), Integer.parseInt(p[2])) : DEFAULT;
        } catch (NumberFormatException e) {
            return DEFAULT;
        }
    }

    // ------------------------------------------------------------------ achar os olhos
    /** O rosto como se ve: o chapeu por cima da pele. 64 cores RGB. */
    public static int[] face(byte[] rgba) {
        int[] f = new int[64];
        for (int i = 0; i < 64; i++) {
            int x = i % 8, y = 8 + i / 8, hat = (y * 64 + 40 + x) * 4, at = (rgba[hat + 3] & 255) >= 128 ? hat : (y * 64 + 8 + x) * 4;
            f[i] = (rgba[at] & 255) << 16 | (rgba[at + 1] & 255) << 8 | rgba[at + 2] & 255;
        }
        return f;
    }

    private static float diff(int a, int b) { return (Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255))) / 3f; }

    private static boolean white(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, min = Math.min(r, Math.min(g, b));
        return min > 185 && Math.max(r, Math.max(g, b)) - min < 45;
    }

    private static final float[] ROW = {60, 60, 30, 8, 0, 6, 40, 60};

    /**
     * Procura dois olhos: pares espelhados, de 1 ou 2 pontos de lado, que mais destoam da pele em volta. Devolve os pontos da
     * iris (o branco do olho fica como esta), ou 0 se nada parece olho.
     */
    public static long findEyes(byte[] rgba) {
        int[] f = face(rgba);
        float best = 45;
        long found = 0;
        for (int h = 1; h <= 2; h++) for (int w = 1; w <= 2; w++) for (int y = 2; y <= 6 - h; y++) for (int x = 0; x <= 4 - w; x++) {
            long left = 0, all = 0;
            float sym = 0;
            for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
                int a = (y + j) * 8 + x + i, b = (y + j) * 8 + 7 - x - i;
                left |= 1L << a;
                all |= 1L << a | 1L << b;
                sym += diff(f[a], f[b]) / (w * h);
            }
            float sum = 0, low = 255;
            int n = 0;
            for (int p = 0; p < 64; p++) {
                if ((all >> p & 1) == 0) continue;
                int px = p % 8, py = p / 8;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}}) {
                    int qx = px + d[0], qy = py + d[1];
                    if (qx < 0 || qx > 7 || qy > 7 || (all >> qy * 8 + qx & 1) != 0) continue;
                    float c = diff(f[p], f[qy * 8 + qx]);
                    sum += c;
                    low = Math.min(low, c);
                    n++;
                }
            }
            float score = sum / Math.max(1, n) + low * .5f - sym * .6f - ROW[y + h - 1] - (x == 0 ? 12 : 0) - (x + w == 4 ? 45 : 0) - (h == 2 ? 8 : 0);
            long iris = all;
            if (w == 2) {
                int whites = 0;
                for (int p = 0; p < 64; p++) if ((left >> p & 1) != 0 && white(f[p])) whites++;
                if (whites > 0 && whites < w * h) {                                          // branco do lado de cor: e um olho mesmo
                    score += 45;
                    for (int p = 0; p < 64; p++) if ((all >> p & 1) != 0 && white(f[p])) iris &= ~(1L << p);
                } else if (diff(f[y * 8 + x], f[y * 8 + x + 1]) > 25) score -= 10;
            } else if (h == 1 && white(f[y * 8 + x]) && x < 3) {                             // achou so o branco: a iris esta ao lado, para dentro
                int in = y * 8 + x + 1, out = y * 8 + 6 - x;
                if (diff(f[in], f[in + 8]) > 12 && diff(f[in], f[out]) < 30) iris = 1L << in | 1L << out;
            }
            if (score > best) {
                best = score;
                found = iris;
            }
        }
        return found;
    }
}
