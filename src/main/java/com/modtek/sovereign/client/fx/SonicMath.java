package com.modtek.sovereign.client.fx;

/**
 * Geometria do rompimento da barreira do som, sem dependências do Minecraft para que o jogo e a prévia
 * local (tools/PreviewArmor.java) desenhem o mesmo efeito. Unidades em blocos, centradas no jogador.
 */
public final class SonicMath {
    /** Recebe um quadrilátero: 4 pontos (x,y,z), uma cor 0xRRGGBB e a opacidade de cada ponto. */
    public interface Sink {
        void quad(float[][] points, int rgb, float[] alpha, boolean glow);
    }

    /** Duração do estouro em ticks. */
    public static final int BOOM_TICKS = 30;
    private static final int SEGMENTS = 48;

    private SonicMath() {
    }

    /** Estouro: clarão curto, onda de choque que se abre e um segundo anel menor logo atrás. */
    public static void boom(Sink sink, float[] dir, float age, float ahead) {
        float progress = Math.min(1.0F, age / BOOM_TICKS);
        float fade = 1.0F - progress;
        float ease = 1.0F - fade * fade * fade;
        float[][] basis = basis(dir);
        float along = ahead - age * 0.10F;
        float radius = 0.9F + 9.5F * ease;
        float width = 0.5F + 1.7F * ease;
        ring(sink, basis, along, radius - width, radius - width * 0.3F, radius, 0.80F * fade, 0xF4F8FF, false, age);
        ring(sink, basis, along, radius - 0.16F, radius, radius + 0.22F, 0.90F * fade * fade, 0x9FE8FF, true, 0.0F);
        float inner = radius * 0.55F;
        ring(sink, basis, along - 1.4F, inner - width * 0.6F, inner - width * 0.2F, inner, 0.45F * fade, 0xE6EEF8, false, age + 7.0F);
        if (progress < 0.22F) {
            float flash = 1.0F - progress / 0.22F;
            float size = 0.8F + progress * 12.0F;
            ring(sink, basis, along, 0.0F, size * 0.35F, size, 0.75F * flash, 0xFFFFFF, true, 0.0F);
        }
    }

    /** Efeito contínuo acima da barreira: cone de vapor em volta do corpo e riscos de vento. */
    public static void cone(Sink sink, float[] dir, float strength, float time, boolean firstPerson) {
        float[][] basis = basis(dir);
        if (!firstPerson) {
            int bands = 12;
            for (int band = 0; band < bands; band++) {
                float d0 = band / (float) bands, d1 = (band + 1) / (float) bands;
                for (int i = 0; i < SEGMENTS; i++) {
                    float a0 = angle(i), a1 = angle(i + 1);
                    float[][] points = {coneP(basis, d0, a0), coneP(basis, d1, a0), coneP(basis, d1, a1), coneP(basis, d0, a1)};
                    float[] alpha = {coneA(d0, i, strength, time), coneA(d1, i, strength, time),
                            coneA(d1, i + 1, strength, time), coneA(d0, i + 1, strength, time)};
                    sink.quad(points, 0xF2F7FF, alpha, false);
                }
            }
        }
        for (int k = 0; k < 14; k++) {
            float a = k * 2.39996F;
            float radius = (firstPerson ? 2.6F : 1.7F) + (k % 5) * 0.45F;
            float travel = (time * 0.23F + k * 0.371F) % 1.0F;
            // Vistos de fora, os riscos nascem na altura do corpo e vão para trás, sem passar à frente
            float head = firstPerson ? 6.0F - travel * 12.0F : 0.8F - travel * 10.0F;
            float visible = (float) Math.sin(Math.PI * travel) * 0.55F * strength;
            float[] front = point(basis, head, radius, a);
            float[] back = point(basis, head - 2.2F, radius, a);
            float[] frontWide = point(basis, head, radius + 0.045F, a);
            float[] backWide = point(basis, head - 2.2F, radius + 0.045F, a);
            sink.quad(new float[][]{front, frontWide, backWide, back}, 0xCFEFFF,
                    new float[]{visible, visible, 0.0F, 0.0F}, true);
        }
    }

    private static float[] coneP(float[][] basis, float d, float a) {
        return point(basis, 1.35F - d * 3.0F, 0.28F + 1.75F * (float) Math.sqrt(d), a);
    }

    private static float coneA(float d, int segment, float strength, float time) {
        int i = Math.floorMod(segment, SEGMENTS);
        float shape = (float) Math.sin(Math.PI * Math.min(1.0F, d * 1.05F));
        float wisps = 0.45F + 1.1F * LiquidMetalMath.noise(i * 0.55F, d * 5.0F - time * 0.9F, time * 0.15F);
        return Math.min(1.0F, 0.40F * strength * shape * shape * wisps);
    }

    /** Anel macio: transparente nas bordas e opaco no raio do meio, com falhas de vapor. */
    private static void ring(Sink sink, float[][] basis, float along, float from, float peak, float to,
                             float alpha, int rgb, boolean glow, float seed) {
        float[] radius = {Math.max(0.0F, from), Math.max(0.0F, peak), to};
        float[] shape = {0.0F, 1.0F, 0.0F};
        for (int band = 0; band < 2; band++) {
            for (int i = 0; i < SEGMENTS; i++) {
                float a0 = angle(i), a1 = angle(i + 1);
                float w0 = alpha * wisp(i, seed), w1 = alpha * wisp(i + 1, seed);
                float[][] points = {point(basis, along, radius[band], a0), point(basis, along, radius[band + 1], a0),
                        point(basis, along, radius[band + 1], a1), point(basis, along, radius[band], a1)};
                sink.quad(points, rgb, new float[]{w0 * shape[band], w0 * shape[band + 1],
                        w1 * shape[band + 1], w1 * shape[band]}, glow);
            }
        }
    }

    private static float wisp(int segment, float seed) {
        if (seed <= 0.0F) {
            return 1.0F;
        }
        return 0.45F + 0.85F * LiquidMetalMath.noise(Math.floorMod(segment, SEGMENTS) * 0.5F, seed * 0.12F, 3.0F);
    }

    private static float angle(int i) {
        return (float) (Math.floorMod(i, SEGMENTS) * Math.PI * 2.0D / SEGMENTS);
    }

    /** Direção do voo e dois eixos perpendiculares a ela. */
    private static float[][] basis(float[] dir) {
        float[] f = normalize(dir[0], dir[1], dir[2]);
        boolean vertical = Math.abs(f[1]) > 0.95F;
        float[] ref = vertical ? new float[]{1.0F, 0.0F, 0.0F} : new float[]{0.0F, 1.0F, 0.0F};
        float[] side = normalize(f[1] * ref[2] - f[2] * ref[1], f[2] * ref[0] - f[0] * ref[2], f[0] * ref[1] - f[1] * ref[0]);
        float[] up = {side[1] * f[2] - side[2] * f[1], side[2] * f[0] - side[0] * f[2], side[0] * f[1] - side[1] * f[0]};
        return new float[][]{f, side, up};
    }

    private static float[] point(float[][] b, float along, float radius, float angle) {
        float c = (float) Math.cos(angle) * radius, s = (float) Math.sin(angle) * radius;
        return new float[]{b[0][0] * along + b[1][0] * c + b[2][0] * s,
                b[0][1] * along + b[1][1] * c + b[2][1] * s,
                b[0][2] * along + b[1][2] * c + b[2][2] * s};
    }

    private static float[] normalize(float x, float y, float z) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        return length < 1.0E-5F ? new float[]{0.0F, 1.0F, 0.0F} : new float[]{x / length, y / length, z / length};
    }
}
