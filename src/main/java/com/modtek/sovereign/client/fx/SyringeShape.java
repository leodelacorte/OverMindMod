package com.modtek.sovereign.client.fx;

/**
 * A seringa de injeção em três dimensões: agulha, bico, tubo de vidro com o líquido, armação com anéis,
 * apoio dos dedos e êmbolo. Também guarda os quadros da animação de aplicar no peito. Sem dependências do
 * Minecraft, para o jogo e a prévia desenharem igual. Unidades em pixels: a ponta da agulha fica na origem e
 * a seringa sobe em y até o botão do êmbolo.
 */
public final class SyringeShape {
    /** Comprimento com o êmbolo todo puxado. */
    public static final float LENGTH = 17.0F;
    /** Tamanho dela quando empunhada na animação. */
    public static final float HELD = 0.68F;

    /** Cores de cada injeção: o líquido e os anéis (rampa) e a luz. */
    public static final int[] ARTILLERY = {0x4A0C14, 0xC8303A, 0xFFC0B8}, WARRIOR = {0x4A2A06, 0xE0901C, 0xFFEBB8};
    public static final int ARTILLERY_GLOW = 0xFF463A, WARRIOR_GLOW = 0xFFB02E;
    /** Injeção do Mecha: grafite azulado a branco-azul. */
    public static final int[] MECHA = {0x16222E, 0x8CC4E6, 0xEAF6FF};
    public static final int MECHA_GLOW = 0xBCE4FF;
    public static final int[] STEEL = {0x20242E, 0x7C8596, 0xE6EBF4};

    private SyringeShape() {
    }

    /** Cor de um ponto da seringa; os tons são os de {@link WeaponShapes}. */
    public static int color(int role, boolean warrior, float nx, float ny, float nz, float px, float py, float pz,
                            float time, float light) {
        return color(role, warrior ? 1 : 0, nx, ny, nz, px, py, pz, time, light);
    }

    /** Rampa de cores de uma injeção: 0 artilharia, 1 guerreiro, 2 Mecha. */
    public static int[] ramp(int palette) {
        return palette == 2 ? MECHA : palette == 1 ? WARRIOR : ARTILLERY;
    }

    public static int glow(int palette) {
        return palette == 2 ? MECHA_GLOW : palette == 1 ? WARRIOR_GLOW : ARTILLERY_GLOW;
    }

    public static int color(int role, int palette, float nx, float ny, float nz, float px, float py, float pz,
                            float time, float light) {
        int[] accent = ramp(palette);
        return LiquidShade.weapon(role, 0.0F, role == WeaponShapes.LIQUID ? accent : STEEL, accent,
                glow(palette), nx, ny, nz, px, py, pz, time, light);
    }

    /** @param push quanto o êmbolo já desceu, de 0 (cheia) a 1 (vazia) */
    public static void build(float push, float time, WeaponShapes.Out out) {
        // Agulha e bico
        round(out, WeaponShapes.BRIGHT, 0, 0, new float[]{0.0F, 0.7F, 4.0F}, new float[]{0.02F, 0.22F, 0.22F}, 6);
        round(out, WeaponShapes.METAL, 0, 0, new float[]{3.2F, 3.8F, 4.6F, 5.0F}, new float[]{0.4F, 0.85F, 1.15F, 1.9F}, 8);
        round(out, WeaponShapes.TRIM, 0, 0, new float[]{4.9F, 5.2F, 5.8F, 6.1F}, new float[]{1.9F, 2.25F, 2.25F, 1.9F}, 8);
        // Líquido: o nível desce junto com o êmbolo
        float full = 11.2F, level = full - (full - 6.3F) * push;
        if (level > 6.35F) {
            round(out, WeaponShapes.LIQUID, 0, 0, new float[]{6.1F, level}, new float[]{1.45F, 1.45F}, 10);
        }
        round(out, WeaponShapes.DARK, 0, 0, new float[]{level, level + 0.7F}, new float[]{1.55F, 1.55F}, 10);
        // Armação: quatro hastes em volta do vidro, deixando o líquido à mostra
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4 + k * Math.PI / 2;
            round(out, WeaponShapes.METAL, (float) Math.cos(a) * 1.75F, (float) Math.sin(a) * 1.75F,
                    new float[]{5.9F, 12.2F}, new float[]{0.38F, 0.38F}, 6);
        }
        // Marcas de dose acesas
        for (int i = 0; i < 3; i++) {
            box(out, WeaponShapes.GLOW, 1.8F, 7.2F + i * 1.4F, -0.5F, 2.05F, 7.5F + i * 1.4F, 0.5F);
        }
        round(out, WeaponShapes.TRIM, 0, 0, new float[]{12.0F, 12.3F, 12.9F, 13.2F}, new float[]{1.9F, 2.25F, 2.25F, 1.6F}, 8);
        // Apoios dos dedos
        for (int s = -1; s <= 1; s += 2) {
            box(out, WeaponShapes.METAL, s * 3.0F - 1.1F, 12.3F, -0.8F, s * 3.0F + 1.1F, 13.0F, 0.8F);
            box(out, WeaponShapes.TRIM, s * 4.1F - 0.35F, 11.9F, -0.95F, s * 4.1F + 0.35F, 13.4F, 0.95F);
        }
        // Êmbolo e botão
        float top = LENGTH - 3.2F * push;
        round(out, WeaponShapes.BRIGHT, 0, 0, new float[]{level + 0.7F, top - 1.0F}, new float[]{0.55F, 0.55F}, 6);
        round(out, WeaponShapes.METAL, 0, 0, new float[]{top - 1.1F, top - 0.7F, top - 0.1F, top},
                new float[]{1.2F, 2.0F, 2.0F, 1.5F}, 8);
        round(out, WeaponShapes.GLOW, 0, 0, new float[]{top, top + 0.25F}, new float[]{0.9F, 0.7F}, 8);
    }

    /** Altura do encaixe do peito, onde a agulha entra. */
    public static final float SOCKET = 20.7F;

    /** O líquido se espalhando em veias a partir do furo, no plano do peito (x, y), na frente em z negativo. */
    public static void veins(float spread, float time, LiquidShapes.Sink sink) {
        if (spread <= 0.03F) {
            return;
        }
        for (int k = 0; k < 7; k++) {
            float a = k * 0.898F + 0.35F;
            float far = (4.2F + (k % 3) * 1.5F) * spread;
            float[][] path = new float[6][];
            float[] width = new float[6];
            for (int i = 0; i < 6; i++) {
                float t = i / 5.0F;
                float bend = (float) Math.sin(t * 7.0F + k * 2.0F - time * 0.25F) * 0.55F * t;
                path[i] = new float[]{(float) Math.cos(a) * far * t - (float) Math.sin(a) * bend,
                        (float) Math.sin(a) * far * t + (float) Math.cos(a) * bend, 0.0F};
                width[i] = 0.55F * (1.0F - t * 0.9F) * Math.min(1.0F, spread * 2.0F);
            }
            LiquidShapes.tube(sink, path, width, 5, 0.2F, time);
        }
        float core = 0.8F + 0.9F * spread;
        LiquidShapes.blob(sink, 0, 0, 0, core, core, core * 0.5F, 5, 0.3F, time);
    }

    // ===================== Animação =====================

    /**
     * Um quadro da aplicação com a mão direita, nas medidas do corpo (pixels, y para cima, pés no zero, frente
     * em z negativo, mão direita em x negativo).
     *
     * @param weight quanto a pose substitui a normal
     * @param armX,armY ângulos do braço, como os do modelo do jogador
     * @param tip    onde está a ponta da agulha
     * @param axis   da ponta para o êmbolo
     * @param push   quanto o êmbolo desceu
     * @param spread quanto o líquido já se espalhou no peito
     */
    public record Frame(float weight, float armX, float armY, float[] tip, float[] axis, float push, float spread) {
    }

    /** Ponto do tubo (a partir da ponta) que fica no punho. */
    public static final float GRIP = 9.4F;

    /** @param p andamento da aplicação, de 0 a 1 */
    public static Frame frame(float p) {
        // Levanta, afasta para tomar impulso, crava e empurra o êmbolo
        float raise = ramp(p, 0.0F, 0.22F), wind = ramp(p, 0.24F, 0.40F), stab = ramp(p, 0.41F, 0.49F);
        float push = ramp(p, 0.54F, 0.93F);
        float shake = push > 0.0F && push < 1.0F ? (float) Math.sin(p * 190.0F) * 0.018F : 0.0F;
        float armX = lerp(lerp(-1.45F, -1.54F, wind), -1.36F, stab) + shake;
        float armY = lerp(lerp(-0.08F, 0.18F, wind), -0.35F, stab);
        // A seringa anda junto com o punho, com a agulha sempre apontada para o encaixe
        float[] hand = hand(armX * raise, armY * raise);
        float[] axis = normalize(new float[]{hand[0], hand[1] - SOCKET, hand[2] + 2.6F});
        float[] tip = {hand[0] - axis[0] * GRIP * HELD, hand[1] - axis[1] * GRIP * HELD, hand[2] - axis[2] * GRIP * HELD};
        return new Frame(raise, armX, armY, tip, axis, push, ramp(p, 0.55F, 1.0F));
    }

    /** Onde o punho direito segura o tubo com o braço nesses ângulos: na ponta, um pouco para dentro e para cima. */
    private static float[] hand(float armX, float armY) {
        float down = (float) Math.cos(armX) * 10.8F, back = (float) Math.sin(armX) * 10.8F;
        return new float[]{-3.6F + back * (float) Math.sin(armY), 23.0F - down, back * (float) Math.cos(armY) - 0.6F};
    }

    /** Leva um ponto (ou, com {@code origin} nulo, uma direção) da seringa para o corpo. */
    public static float[] place(float[] origin, float[] axis, float x, float y, float z) {
        float[] side = normalize(new float[]{-axis[2], 0.0F, axis[0]});
        float[] other = {side[1] * axis[2] - side[2] * axis[1], side[2] * axis[0] - side[0] * axis[2],
                side[0] * axis[1] - side[1] * axis[0]};
        float[] result = new float[3];
        for (int i = 0; i < 3; i++) {
            result[i] = side[i] * x + axis[i] * y + other[i] * z + (origin == null ? 0.0F : origin[i]);
        }
        return result;
    }

    private static float ramp(float t, float from, float to) {
        float k = Math.max(0.0F, Math.min(1.0F, (t - from) / (to - from)));
        return k * k * (3.0F - 2.0F * k);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static float[] normalize(float[] v) {
        float length = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return length < 1.0E-5F ? new float[]{0, 1, 0} : new float[]{v[0] / length, v[1] / length, v[2] / length};
    }

    // ===================== Sólidos =====================

    /** Sólido facetado ao longo de y, fechado nas pontas. */
    private static void round(WeaponShapes.Out out, int role, float x, float z, float[] heights, float[] radius, int sides) {
        for (int i = 0; i + 1 < heights.length; i++) {
            float slope = (radius[i + 1] - radius[i]) / Math.max(0.001F, heights[i + 1] - heights[i]);
            for (int j = 0; j < sides; j++) {
                float[] p = new float[12], n = new float[12];
                double mid = (j + 0.5) * Math.PI * 2 / sides;
                float[] normal = normalize(new float[]{(float) Math.cos(mid), -slope, (float) Math.sin(mid)});
                for (int k = 0; k < 4; k++) {
                    int end = k >= 2 ? 1 : 0;
                    double a = (j + (k == 1 || k == 2 ? 1 : 0)) * Math.PI * 2 / sides;
                    p[k * 3] = x + (float) Math.cos(a) * radius[i + end];
                    p[k * 3 + 1] = heights[i + end];
                    p[k * 3 + 2] = z + (float) Math.sin(a) * radius[i + end];
                    System.arraycopy(normal, 0, n, k * 3, 3);
                }
                out.quad(role, 0.0F, p, n);
            }
        }
        for (int end = 0; end < 2; end++) {
            int at = end == 0 ? 0 : heights.length - 1;
            for (int j = 0; j < sides; j++) {
                double a = j * Math.PI * 2 / sides, b = (j + 1) * Math.PI * 2 / sides;
                float[] p = {x, heights[at], z,
                        x + (float) Math.cos(a) * radius[at], heights[at], z + (float) Math.sin(a) * radius[at],
                        x + (float) Math.cos(b) * radius[at], heights[at], z + (float) Math.sin(b) * radius[at],
                        x, heights[at], z};
                float up = end == 0 ? -1 : 1;
                out.quad(role, 0.0F, p, new float[]{0, up, 0, 0, up, 0, 0, up, 0, 0, up, 0});
            }
        }
    }

    private static void box(WeaponShapes.Out out, int role, float x0, float y0, float z0, float x1, float y1, float z1) {
        float[][] c = {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 1, 5, 4}, {2, 3, 7, 6}, {1, 2, 6, 5}, {3, 0, 4, 7}};
        float[][] normals = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}};
        for (int f = 0; f < 6; f++) {
            float[] p = new float[12], n = new float[12];
            for (int k = 0; k < 4; k++) {
                System.arraycopy(c[faces[f][k]], 0, p, k * 3, 3);
                System.arraycopy(normals[f], 0, n, k * 3, 3);
            }
            out.quad(role, 0.0F, p, n);
        }
    }
}
