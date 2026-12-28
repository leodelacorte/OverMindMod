package com.modtek.robotics;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Skin de Minecraft usada pelo corpo robotico: 64x64 pontos em RGBA, sempre do mesmo tamanho. O nome dela e a letra do
 * braco (s = fino, w = normal) e o resumo dos pontos, entao duas iguais ocupam o lugar de uma e ninguem troca o conteudo.
 */
public final class BodySkin {
    public static final int SIZE = 64, BYTES = SIZE * SIZE * 4;
    /** Regioes da camada de baixo: precisam ser opacas (senao daria para fazer um corpo invisivel). {x0, y0, x1, y1}. */
    private static final int[][] SOLID = {{0, 0, 32, 16}, {0, 16, 64, 32}, {16, 48, 48, 64}};

    private BodySkin() {}

    public static boolean valid(String id) { return id != null && id.length() == 41 && (id.charAt(0) == 's' || id.charAt(0) == 'w') && id.chars().skip(1).allMatch(c -> c >= '0' && c <= '9' || c >= 'a' && c <= 'f'); }

    public static boolean slim(String id) { return !id.isEmpty() && id.charAt(0) == 's'; }

    /** Copia com a camada de baixo opaca. */
    public static byte[] clean(byte[] rgba) {
        byte[] out = rgba.clone();
        for (int[] r : SOLID) for (int y = r[1]; y < r[3]; y++) for (int x = r[0]; x < r[2]; x++) out[(y * SIZE + x) * 4 + 3] = (byte) 255;
        return out;
    }

    public static String id(byte[] clean, boolean slim) {
        try {
            return (slim ? "s" : "w") + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(clean));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Imagem lida do computador (ARGB, linha a linha) para 64x64 RGBA; null se nao tiver formato de skin.
     * Aceita 64x64, a antiga 64x32 (as pernas e os bracos esquerdos sao espelhados) e as HD, que sao reduzidas.
     */
    public static byte[] fromImage(int[] argb, int w, int h) {
        if (w < SIZE || w % SIZE != 0 || h != w && h * 2 != w || argb.length != w * h) return null;
        int step = w / SIZE;
        int[] px = new int[SIZE * SIZE];
        for (int y = 0; y < h / step; y++) for (int x = 0; x < SIZE; x++) px[y * SIZE + x] = argb[(y * step + step / 2) * w + x * step + step / 2];
        if (h != w) {                                                                         // 64x32: monta o lado esquerdo, como o jogo faz
            int[][] parts = {{4, 16, 16, 32, 4, 4}, {8, 16, 16, 32, 4, 4}, {0, 20, 24, 32, 4, 12}, {4, 20, 16, 32, 4, 12}, {8, 20, 8, 32, 4, 12}, {12, 20, 16, 32, 4, 12},
                    {44, 16, -8, 32, 4, 4}, {48, 16, -8, 32, 4, 4}, {40, 20, 0, 32, 4, 12}, {44, 20, -8, 32, 4, 12}, {48, 20, -16, 32, 4, 12}, {52, 20, -8, 32, 4, 12}};
            for (int[] p : parts) for (int y = 0; y < p[5]; y++) for (int x = 0; x < p[4]; x++)
                px[(p[1] + p[3] + y) * SIZE + p[0] + p[2] + p[4] - 1 - x] = px[(p[1] + y) * SIZE + p[0] + x];
            boolean solidHat = true;                                                          // chapeu todo opaco na skin antiga = sem chapeu
            for (int y = 0; y < 16 && solidHat; y++) for (int x = 32; x < 64; x++) if (px[y * SIZE + x] >>> 24 < 128) { solidHat = false; break; }
            if (solidHat) for (int y = 0; y < 16; y++) for (int x = 32; x < 64; x++) px[y * SIZE + x] = 0;
        }
        byte[] out = new byte[BYTES];
        for (int i = 0; i < px.length; i++) {
            out[i * 4] = (byte) (px[i] >> 16);
            out[i * 4 + 1] = (byte) (px[i] >> 8);
            out[i * 4 + 2] = (byte) px[i];
            out[i * 4 + 3] = (byte) (px[i] >>> 24);
        }
        return out;
    }

    /** Braco fino? Na skin fina a ultima coluna do braco direito fica vazia. Vale antes de {@link #clean}. */
    public static boolean looksSlim(byte[] rgba) {
        for (int y = 20; y < 32; y++) if ((rgba[(y * SIZE + 54) * 4 + 3] & 255) > 10) return false;
        return true;
    }
}
