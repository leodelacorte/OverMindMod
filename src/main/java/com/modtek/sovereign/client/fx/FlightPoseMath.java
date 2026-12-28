package com.modtek.sovereign.client.fx;

/**
 * Ângulos (radianos) dos braços e pernas em cada pose de voo, sem dependências do Minecraft para que o
 * jogo e a prévia local usem os mesmos valores. Convenção do modelo do jogador: x negativo leva o braço
 * para a frente; z positivo afasta o braço direito do corpo.
 */
public final class FlightPoseMath {
    private static final float PI = (float) Math.PI;

    /** Braço direito, braço esquerdo, perna direita, perna esquerda: cada um com {x, z}. */
    public static final int RIGHT_ARM = 0, LEFT_ARM = 1, RIGHT_LEG = 2, LEFT_LEG = 3;

    /** No turbo o ombro direito avança (pixels), para o punho passar da altura do capacete. */
    public static final float FIST_REACH = 3.5F;

    private FlightPoseMath() {
    }

    /** Pouso de impacto: ajoelhado, com o punho direito no chão. */
    public static float[][] kneel() {
        return new float[][]{{-0.75F, 0.15F}, {0.50F, -0.55F}, {-1.45F, 0.08F}, {0.75F, -0.06F}};
    }

    /**
     * @param lie   quanto o corpo está deitado (0 = flutuando em pé)
     * @param turbo mistura da pose de punho à frente
     * @param brake mistura da freada, com os jatos das mãos virados para a frente
     * @param time  idade em ticks, para o balanço
     */
    public static float[][] flying(float lie, float turbo, float brake, float time) {
        float bob = (float) Math.sin(time * 0.09F);
        float[][] hover = {{0.08F + bob * 0.05F, 0.42F + bob * 0.06F}, {0.08F - bob * 0.05F, -0.42F - bob * 0.06F},
                {0.04F + bob * 0.04F, 0.07F}, {0.28F - bob * 0.05F, -0.07F}};
        float[][] cruise = {{0.05F, 0.14F}, {0.05F, -0.14F}, {0.02F, 0.03F}, {0.06F, -0.03F}};
        float[][] fist = {{-PI, 0.06F}, {0.12F, -0.18F}, {0.0F, 0.02F}, {0.05F, -0.02F}};
        float[][] stop = {{-1.45F, 0.20F}, {-1.45F, -0.20F}, {-0.45F, 0.08F}, {-0.25F, -0.08F}};
        float[][] pose = mix(hover, cruise, lie);
        pose = mix(pose, fist, turbo);
        return mix(pose, stop, brake);
    }

    private static float[][] mix(float[][] a, float[][] b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        float[][] out = new float[4][2];
        for (int i = 0; i < 4; i++) {
            out[i][0] = a[i][0] + (b[i][0] - a[i][0]) * t;
            out[i][1] = a[i][1] + (b[i][1] - a[i][1]) * t;
        }
        return out;
    }
}
