package com.modtek.sovereign.client.fx;

import java.util.Arrays;

/**
 * Tira os tons das armas da própria textura da armadura, para as duas terem a mesma cor: sombra, meio-tom e
 * realce das placas, e os mesmos três do cinza (ou da liga de detalhe). Sem dependências do Minecraft.
 */
public record ArmorPalette(int[] shell, int[] trim) {
    /**
     * @param base   pixels ARGB da textura da armadura
     * @param glow   pixels da máscara de luz (ficam de fora)
     * @param mask   pixels da máscara de detalhe (o cinza)
     * @param detail rampa da liga de detalhe, ou nulo para o cinza original
     */
    public static ArmorPalette of(int[] base, int[] glow, int[] mask, int[] detail) {
        int[] plates = new int[base.length], marks = new int[base.length];
        int plateCount = 0, markCount = 0;
        for (int i = 0; i < base.length; i++) {
            if ((base[i] >>> 24) < 200 || (glow[i] >>> 24) != 0) {
                continue;
            }
            if ((mask[i] >>> 24) == 0) {
                plates[plateCount++] = base[i] & 0xFFFFFF;
            } else {
                marks[markCount++] = detail == null ? base[i] & 0xFFFFFF
                        : DetailPaint.color(detail, (mask[i] >> 16) & 0xFF, 1.0F) & 0xFFFFFF;
            }
        }
        int[] shell = ramp(plates, plateCount, new int[]{0x182A3E, 0x52728F, 0xCDE2F4});
        return new ArmorPalette(shell, ramp(marks, markCount, LiquidShade.PLAIN_TRIM));
    }

    /** Lado de cada ladrilho e quantos há lado a lado: placa, sombra, realce e enfeite. */
    public static final int TILE = 16, TILES = 4;

    /**
     * A textura das armas, feita com os pixels da própria armadura (ARGB, {@code TILE * TILES} por {@code TILE}),
     * para elas serem desenhadas como a armadura é, com a mesma sombra por face.
     */
    public static int[] skin(int[] base, int[] glow, int[] mask, int[] detail) {
        int[] plates = new int[base.length], marks = new int[base.length];
        int plateCount = 0, markCount = 0;
        for (int i = 0; i < base.length; i++) {
            if ((base[i] >>> 24) < 200 || (glow[i] >>> 24) != 0) {
                continue;
            }
            if ((mask[i] >>> 24) == 0) {
                plates[plateCount++] = base[i] & 0xFFFFFF;
            } else {
                marks[markCount++] = detail == null ? base[i] & 0xFFFFFF
                        : DetailPaint.color(detail, (mask[i] >> 16) & 0xFF, 1.0F) & 0xFFFFFF;
            }
        }
        long[] plate = sorted(plates, plateCount, 0x52728F), mark = sorted(marks, markCount, LiquidShade.PLAIN_TRIM[1]);
        int[] result = new int[TILE * TILES * TILE];
        long[][] source = {plate, plate, plate, mark};
        int[][] range = {{56, 80}, {18, 38}, {80, 94}, {46, 82}};
        java.util.Random random = new java.util.Random(5L);
        for (int tile = 0; tile < TILES; tile++) {
            long[] colors = source[tile];
            int typical = (range[tile][0] + range[tile][1]) / 2;
            for (int y = 0; y < TILE; y++) {
                for (int x = 0; x < TILE; x++) {
                    // Quase tudo no tom típico, com um ou outro pixel mais claro ou escuro, como nas placas
                    int at = random.nextInt(10) < 6 ? typical : range[tile][0] + random.nextInt(range[tile][1] - range[tile][0] + 1);
                    result[y * TILE * TILES + tile * TILE + x] = 0xFF000000 | (int) colors[(colors.length - 1) * at / 100];
                }
            }
        }
        return result;
    }

    /** As cores do mais escuro ao mais claro (nos 24 bits de baixo). */
    private static long[] sorted(int[] colors, int count, int fallback) {
        if (count < 8) {
            return new long[]{fallback};
        }
        long[] result = new long[count];
        for (int i = 0; i < count; i++) {
            int c = colors[i];
            long light = 3L * ((c >> 16) & 0xFF) + 6L * ((c >> 8) & 0xFF) + (c & 0xFF);
            result[i] = light << 24 | c;
        }
        Arrays.sort(result);
        for (int i = 0; i < count; i++) {
            result[i] &= 0xFFFFFF;
        }
        return result;
    }

    /** Em que ladrilho fica um tom de {@link WeaponShapes}. */
    public static int tile(int role) {
        return role == WeaponShapes.DARK ? 1 : role == WeaponShapes.BRIGHT ? 2 : role == WeaponShapes.TRIM ? 3 : 0;
    }

    /**
     * Coordenadas de textura dos 4 cantos de um quadrilátero, um pixel de textura por pixel do modelo,
     * projetadas no plano em que a face mais se deita.
     */
    public static float[] uv(int role, float[] p, float[] n) {
        float ax = Math.abs(n[0] + n[6]), ay = Math.abs(n[1] + n[7]), az = Math.abs(n[2] + n[8]);
        int first = ax >= ay && ax >= az ? 2 : 0, second = ay > ax && ay >= az ? 2 : 1;
        float[] result = new float[8];
        for (int axis = 0; axis < 2; axis++) {
            int k = axis == 0 ? first : second;
            float low = Math.min(Math.min(p[k], p[3 + k]), Math.min(p[6 + k], p[9 + k]));
            float start = (float) Math.floor(low / 8.0F) * 8.0F;
            for (int i = 0; i < 4; i++) {
                float local = Math.max(0.02F, Math.min(TILE - 0.02F, p[i * 3 + k] - start));
                result[i * 2 + axis] = axis == 0 ? (tile(role) * TILE + local) / (TILE * TILES) : local / TILE;
            }
        }
        return result;
    }

    private static int[] ramp(int[] colors, int count, int[] fallback) {
        if (count < 8) {
            return fallback;
        }
        long[] sorted = new long[count];
        for (int i = 0; i < count; i++) {
            int c = colors[i];
            long light = 3L * ((c >> 16) & 0xFF) + 6L * ((c >> 8) & 0xFF) + (c & 0xFF);
            sorted[i] = light << 32 | c;
        }
        Arrays.sort(sorted);
        int dark = (int) sorted[count * 12 / 100];
        int mid = (int) sorted[count * 58 / 100];
        // O realce é o claro da textura, com um pouco de luz para as quinas aparecerem
        int bright = LiquidShade.mix((int) sorted[count * 94 / 100], 0xFFFFFF, 0.08F);
        return new int[]{dark, mid, bright};
    }
}
