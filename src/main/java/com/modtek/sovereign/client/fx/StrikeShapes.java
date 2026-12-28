package com.modtek.sovereign.client.fx;

import java.util.Random;

/**
 * As peças dos ataques que têm mais de um tom (metal, enfeite, energia e metal vivo): projéteis, rastros e os
 * arremates que vão por cima das formas líquidas de {@link AttackShapes}. Sem dependências do Minecraft.
 * Unidades em pixels, centradas no ponto do efeito; os tons são os de {@link WeaponShapes}.
 */
public final class StrikeShapes {
    private static final int METAL = WeaponShapes.METAL, BRIGHT = WeaponShapes.BRIGHT, GLOW = WeaponShapes.GLOW,
            TRIM = WeaponShapes.TRIM, LIQUID = WeaponShapes.LIQUID;

    private StrikeShapes() {
    }

    private static LiquidShapes.Sink sink(WeaponShapes.Out out, int role) {
        return (p, n) -> out.quad(role, 0.0F, p, n);
    }

    // ===================== Projéteis =====================

    /** Míssil: fuselagem, ogiva, cinta acesa, quatro aletas girando e a chama atrás. */
    public static void missile(WeaponShapes.Out out, float[] way, float time) {
        float[][] axes = axes(way);
        float[] u = axes[0], v = axes[1];
        spindle(sink(out, METAL), way, new float[]{-6.4F, -5.6F, -3.0F, 1.5F, 4.4F}, new float[]{1.2F, 1.75F, 2.05F, 2.0F, 1.55F}, 8, 0.02F, time);
        spindle(sink(out, TRIM), way, new float[]{4.2F, 4.8F, 6.6F, 9.0F, 10.6F}, new float[]{1.75F, 1.6F, 1.15F, 0.45F, 0.0F}, 8, 0.0F, time);
        spindle(sink(out, GLOW), way, new float[]{0.2F, 0.5F, 1.3F, 1.6F}, new float[]{1.9F, 2.3F, 2.3F, 1.9F}, 8, 0.0F, time);
        spindle(sink(out, TRIM), way, new float[]{-7.4F, -6.9F, -6.0F}, new float[]{0.9F, 1.45F, 1.3F}, 8, 0.0F, time);
        for (int k = 0; k < 4; k++) {
            double a = time * 0.55F + k * Math.PI / 2;
            float[] side = add(scale(u, (float) Math.cos(a)), scale(v, (float) Math.sin(a)));
            fin(out, TRIM, way, side, new float[][]{{-1.8F, 1.6F}, {-5.2F, 4.6F}, {-7.4F, 4.4F}, {-6.2F, 1.3F}});
        }
        float flicker = 1.0F + 0.3F * (float) Math.sin(time * 2.7F);
        spindle(sink(out, GLOW), way, new float[]{-7.2F - 8.0F * flicker, -11.5F, -8.6F, -7.3F}, new float[]{0.0F, 0.9F, 1.35F, 0.8F}, 7, 0.35F, time * 3.0F);
        spindle(sink(out, LIQUID), way, new float[]{-9.0F - 15.0F * flicker, -14.0F, -9.0F}, new float[]{0.0F, 0.75F, 0.35F}, 6, 0.5F, time * 2.0F);
    }

    /** Lança arremessada: haste, ponta facetada com farpas, empenas e dois fios de metal vivo enrolados atrás. */
    public static void lance(WeaponShapes.Out out, float[] way, float time) {
        float[][] axes = axes(way);
        float[] u = axes[0], v = axes[1];
        spindle(sink(out, METAL), way, new float[]{-22.0F, -20.0F, 5.0F, 8.0F}, new float[]{0.35F, 0.85F, 0.9F, 0.8F}, 6, 0.0F, time);
        spindle(sink(out, TRIM), way, new float[]{4.0F, 4.8F, 7.4F, 8.4F}, new float[]{0.9F, 1.75F, 1.7F, 0.9F}, 8, 0.0F, time);
        spindle(sink(out, BRIGHT), way, new float[]{7.6F, 11.0F, 23.0F}, new float[]{1.1F, 3.1F, 0.0F}, 4, 0.0F, time);
        spindle(sink(out, GLOW), way, new float[]{5.6F, 6.6F}, new float[]{1.95F, 1.95F}, 8, 0.0F, time);
        spindle(sink(out, GLOW), way, new float[]{-22.8F, -21.6F, -20.2F}, new float[]{0.0F, 1.15F, 0.0F}, 6, 0.0F, time);
        for (int k = 0; k < 2; k++) {
            float[] side = scale(u, k == 0 ? 1.0F : -1.0F);
            fin(out, TRIM, way, side, new float[][]{{10.6F, 2.4F}, {6.0F, 6.2F}, {2.2F, 6.4F}, {8.0F, 1.4F}});
        }
        for (int k = 0; k < 3; k++) {
            double a = k * 2.0944F + 0.5F;
            float[] side = add(scale(u, (float) Math.cos(a)), scale(v, (float) Math.sin(a)));
            fin(out, METAL, way, side, new float[][]{{-15.0F, 0.7F}, {-20.0F, 3.6F}, {-23.0F, 3.4F}, {-20.4F, 0.6F}});
        }
        for (int strand = 0; strand < 2; strand++) {
            int points = 18;
            float[][] path = new float[points][];
            float[] radius = new float[points];
            for (int i = 0; i < points; i++) {
                float t = i / (points - 1.0F);
                float turn = t * 11.0F - time * 0.9F + strand * (float) Math.PI;
                float far = 1.2F + t * 2.8F;
                path[i] = add(scale(way, -18.0F - t * 26.0F), add(scale(u, (float) Math.cos(turn) * far), scale(v, (float) Math.sin(turn) * far)));
                radius[i] = 0.62F * (float) Math.sin(Math.PI * (0.12F + 0.88F * t));
            }
            LiquidShapes.tube(sink(out, LIQUID), path, radius, 6, 0.2F, time);
        }
    }

    /**
     * Rastro que segue o caminho de verdade do projétil, mostrando as curvas.
     *
     * @param path pontos do mais antigo ao atual, em relação ao atual
     */
    public static void trail(WeaponShapes.Out out, float[][] path, float width, float time) {
        if (path.length < 3) {
            return;
        }
        float[] radius = new float[path.length];
        for (int i = 0; i < path.length; i++) {
            float t = i / (path.length - 1.0F);
            radius[i] = i == path.length - 1 ? 0.25F : width * t * t;
        }
        LiquidShapes.tube(sink(out, LIQUID), path, radius, 6, 0.55F, time);
        for (int i = 1; i < path.length - 1; i += 2) {
            float size = width * 0.55F * i / path.length;
            float[] jitter = {(float) Math.sin(i * 4.1F + time * 0.3F) * 1.8F, (float) Math.cos(i * 2.7F + time * 0.2F) * 1.8F,
                    (float) Math.sin(i * 5.3F) * 1.8F};
            float[] at = add(path[i], jitter);
            LiquidShapes.blob(sink(out, METAL), at[0], at[1], at[2], size, size, size, 4, 0.3F, time + i);
        }
    }

    /** O metal saltando da boca no disparo: pétalas, um aro e o clarão. */
    public static void muzzle(WeaponShapes.Out out, float[] way, float t, long seed, float time) {
        float fade = 1.0F - Math.min(1.0F, t);
        if (fade <= 0.05F) {
            return;
        }
        float[][] axes = axes(way);
        Random random = new Random(seed);
        float turn = random.nextFloat() * 6.28F;
        for (int k = 0; k < 6; k++) {
            double a = turn + k * 1.0472F;
            float[] side = add(scale(axes[0], (float) Math.cos(a)), scale(axes[1], (float) Math.sin(a)));
            float far = (3.6F + random.nextFloat() * 3.0F) * (0.4F + t);
            LiquidShapes.tube(sink(out, k % 2 == 0 ? LIQUID : GLOW), new float[][]{scale(side, 0.8F),
                    add(scale(way, 3.0F + t * 4.0F), scale(side, far * 0.7F)), add(scale(way, 4.5F + t * 9.0F), scale(side, far))},
                    new float[]{0.95F * fade, 0.6F * fade, 0.0F}, 5, 0.1F, time);
        }
        loop(sink(out, TRIM), scale(way, 2.0F + t * 8.0F), way, 1.8F + t * 4.4F, 0.5F * fade, time);
        spindle(sink(out, GLOW), way, new float[]{-0.5F, 1.8F, 3.0F + 7.0F * fade}, new float[]{0.6F * fade, 1.9F * fade, 0.0F}, 7, 0.2F, time);
    }

    // ===================== Canhão =====================

    /** Anéis correndo pelo jato e o colar que se abre na boca. */
    public static void jetRings(WeaponShapes.Out out, float[] way, float length, float time) {
        float[][] axes = axes(way);
        for (float at = (time * 7.0F) % 34.0F + 6.0F; at < length - 4.0F; at += 34.0F) {
            float swell = 1.0F + 0.18F * (float) Math.sin(at * 0.13F + time * 0.6F);
            loop(sink(out, GLOW), scale(way, at), way, 5.6F * swell, 0.45F, time);
            loop(sink(out, TRIM), scale(way, at - 3.2F), way, 4.2F * swell, 0.6F, time + 4.0F);
        }
        loop(sink(out, TRIM), scale(way, 3.0F), way, 6.2F, 0.8F, time);
        loop(sink(out, GLOW), scale(way, 6.5F), way, 7.8F, 0.4F, time + 2.0F);
        for (int k = 0; k < 6; k++) {
            double a = time * 0.4F + k * 1.0472F;
            float[] side = add(scale(axes[0], (float) Math.cos(a)), scale(axes[1], (float) Math.sin(a)));
            spindleFrom(sink(out, TRIM), scale(side, 7.4F), way, new float[]{-1.0F, 2.5F, 8.0F}, new float[]{0.2F, 1.0F, 0.0F}, 4, time);
        }
    }

    /** Onde o jato fura: aros de pressão e espetos de metal voltando. */
    public static void jetBurst(WeaponShapes.Out out, float[] way, float time) {
        float[][] axes = axes(way);
        for (int k = 0; k < 2; k++) {
            float t = (time * 0.09F + k * 0.5F) % 1.0F;
            loop(sink(out, k == 0 ? GLOW : LIQUID), scale(way, -2.0F - t * 6.0F), way, 4.0F + t * 15.0F, 0.9F * (1.0F - t), time);
        }
        for (int k = 0; k < 9; k++) {
            double a = k * 0.698F + time * 0.07F;
            float[] side = add(scale(axes[0], (float) Math.cos(a)), scale(axes[1], (float) Math.sin(a)));
            float far = 9.0F + 4.0F * (float) Math.sin(time * 0.9F + k * 2.2F);
            LiquidShapes.tube(sink(out, METAL), new float[][]{scale(side, 2.5F), add(scale(side, far * 0.65F), scale(way, -3.5F)),
                    add(scale(side, far), scale(way, -7.5F))}, new float[]{1.7F, 0.8F, 0.0F}, 5, 0.12F, time + k);
        }
    }

    // ===================== Impactos =====================

    /**
     * Estouro por cima da poça: coroa de espinhos que brota e recolhe, estilhaços e o núcleo aceso.
     *
     * @param radius raio do impacto em blocos
     * @param p      idade do estouro, de 0 a 1
     */
    public static void burst(WeaponShapes.Out out, float radius, float p, long seed, float time) {
        float reach = radius * 16.0F;
        float rise = (float) Math.sin(Math.PI * Math.min(1.0F, p * 1.35F));
        Random random = new Random(seed ^ 77L);
        float core = Math.max(0.0F, 1.0F - p * 2.8F);
        if (core > 0.0F) {
            float r = 1.0F + reach * 0.24F * (1.0F - core * 0.5F);
            LiquidShapes.blob(sink(out, GLOW), 0, 0, 0, r * core, r * core, r * core, 7, 0.5F, time * 2.0F);
        }
        if (rise > 0.02F) {
            int spikes = 11;
            for (int k = 0; k < spikes; k++) {
                float a = k * 6.2832F / spikes + random.nextFloat() * 0.4F;
                float c = (float) Math.cos(a), s = (float) Math.sin(a);
                float base = reach * 0.16F + reach * 0.3F * p;
                float tall = reach * (0.24F + random.nextFloat() * 0.3F) * rise;
                float thick = (0.7F + reach * 0.045F) * (1.0F - p * 0.8F);
                LiquidShapes.tube(sink(out, k % 3 == 0 ? TRIM : METAL), new float[][]{{c * base * 0.55F, -1.0F, s * base * 0.55F},
                        {c * (base + tall * 0.28F), tall * 0.66F, s * (base + tall * 0.28F)},
                        {c * (base + tall * 0.75F), tall, s * (base + tall * 0.75F)}}, new float[]{thick * 1.7F, thick * 0.75F, 0.0F}, 5, 0.1F, time + k);
            }
        }
        float spread = reach * (0.25F + 1.0F * (float) Math.pow(p, 0.6F));
        loop(sink(out, GLOW), new float[]{0, reach * 0.16F * p, 0}, new float[]{0, 1, 0}, spread, (0.3F + reach * 0.018F) * (1.0F - p), time);
        for (int k = 0; k < 10; k++) {
            float[] push = normalize(new float[]{(float) random.nextGaussian(), Math.abs((float) random.nextGaussian()) + 0.2F,
                    (float) random.nextGaussian()});
            float far = reach * (0.3F + 1.1F * p) * (0.6F + random.nextFloat() * 0.7F);
            float[] at = add(scale(push, far), new float[]{0, -reach * 0.85F * p * p, 0});
            float size = (0.7F + reach * 0.032F) * (1.0F - p);
            if (size > 0.08F) {
                spindleFrom(sink(out, k % 2 == 0 ? BRIGHT : TRIM), at, normalize(add(push, new float[]{0, -1.6F * p, 0})),
                        new float[]{-size * 1.8F, 0.0F, size * 3.4F}, new float[]{0.0F, size, 0.0F}, 4, time);
            }
        }
    }

    // ===================== Guerreiro =====================

    /** O fio aceso por fora do corte e os pingos que ele atira. Espaço de quem olha, como a lua de metal. */
    public static void slashEdge(WeaponShapes.Out out, float t, float side, float reach, float height, float thick,
                                 float time) {
        AttackShapes.crescent(sink(out, GLOW), t, side, reach + thick * 0.95F, height, thick * 0.26F, time);
        AttackShapes.crescent(sink(out, LIQUID), Math.max(0.0F, t - 0.09F), side, reach - thick * 2.1F, height - 0.8F, thick * 0.3F, time + 5.0F);
        float head = -1.35F + Math.min(1.0F, t * 1.35F) * 2.6F;
        for (int k = 0; k < 7; k++) {
            float a = (head - k * 0.2F) * side;
            float out2 = reach + thick * 1.5F + k * 1.4F + t * 9.0F;
            float size = thick * 0.34F * (1.0F - t) * (1.0F - k * 0.1F);
            if (size > 0.07F) {
                float[] at = {(float) Math.sin(a) * out2, height - (float) Math.sin(a) * 4.0F * side - k * 0.5F, (float) Math.cos(a) * out2};
                float[] way = normalize(new float[]{(float) Math.cos(a) * side, -0.25F, -(float) Math.sin(a) * side});
                AttackShapes.droplet(sink(out, k % 2 == 0 ? METAL : GLOW), at, way, size * 7.0F, size, time + k);
            }
        }
    }

    /** Brilho e faíscas do rastro das garras: um fio aceso ao lado do risco e gotas de metal saltando. */
    public static void rakeEdge(WeaponShapes.Out out, float t, float side, float reach, float lateral, float thick, float time) {
        AttackShapes.rake(sink(out, GLOW), t, side, reach + 0.6F, lateral, thick * 0.3F, time);
        AttackShapes.rake(sink(out, LIQUID), Math.max(0.0F, t - 0.08F), side, reach - 0.4F, lateral, thick * 0.35F, time + 4.0F);
        float head = Math.min(1.0F, t * 1.45F);
        for (int k = 0; k < 6; k++) {
            float u = Math.max(0.0F, head - k * 0.07F);
            float size = thick * 0.3F * (1.0F - t) * (1.0F - k * 0.1F);
            if (size > 0.07F) {
                float[] at = {lateral + side * (0.5F - u) * 15.0F + k * side * 0.8F, 18.0F - u * 34.0F - k * 1.2F, reach + 1.5F + k};
                float[] way = normalize(new float[]{side * 0.3F, -1.0F, 0.5F});
                AttackShapes.droplet(sink(out, k % 2 == 0 ? METAL : GLOW), at, way, size * 7.0F, size, time + k);
            }
        }
    }

    /** Rachaduras acesas no chão, segundo aro atrasado e as pedras de metal que saltam da pancada. */
    public static void quake(WeaponShapes.Out out, float radius, float t, float time) {
        float fade = Math.max(0.0F, 1.0F - t);
        float spread = radius * (float) Math.pow(t, 0.45F);
        for (int k = 0; k < 9; k++) {
            float a = k * 0.698F + (k % 3) * 0.14F;
            float[][] crack = new float[7][];
            float[] width = new float[7];
            for (int i = 0; i < 7; i++) {
                float d = spread * i / 6.0F;
                float jag = i == 0 ? 0.0F : (Math.floorMod(i * 5 + k * 3, 5) - 2) * 0.075F;
                crack[i] = new float[]{(float) Math.cos(a + jag) * d, 0.35F, (float) Math.sin(a + jag) * d};
                width[i] = 1.5F * fade * (1.0F - i / 6.6F);
            }
            LiquidShapes.tube(sink(out, GLOW), crack, width, 4, 0.0F, time);
        }
        if (t > 0.18F) {
            float late = (t - 0.18F) / 0.82F;
            loop(sink(out, TRIM), new float[]{0, 1.2F + 3.0F * late, 0}, new float[]{0, 1, 0}, 3.0F + radius * 0.72F * (float) Math.pow(late, 0.6F),
                    1.1F * (1.0F - late), time);
        }
        for (int k = 0; k < 12; k++) {
            float a = k * 0.5236F + 0.2F;
            float d = 4.0F + radius * 0.5F * t * (0.5F + (k % 3) * 0.3F);
            float high = (float) Math.sin(Math.PI * Math.min(1.0F, t * 1.1F)) * (7.0F + (k * 7 % 5) * 3.0F);
            float size = 1.4F * fade + 0.2F;
            float[] at = {(float) Math.cos(a) * d, high, (float) Math.sin(a) * d};
            spindleFrom(sink(out, k % 2 == 0 ? METAL : TRIM), at, normalize(new float[]{(float) Math.sin(k + t * 6.0F), 1.0F, (float) Math.cos(k * 2 + t * 5.0F)}),
                    new float[]{-size * 1.3F, 0.0F, size * 1.3F}, new float[]{0.0F, size, 0.0F}, 4, time);
        }
    }

    // ===================== Peças =====================

    /** Aro fechado em volta de {@code center}, de frente para {@code way}. */
    private static void loop(LiquidShapes.Sink sink, float[] center, float[] way, float radius, float thickness, float time) {
        if (thickness <= 0.05F) {
            return;
        }
        float[][] axes = axes(way);
        int points = 26;
        float[][] path = new float[points][];
        float[] width = new float[points];
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2.0D * i / (points - 1);
            path[i] = add(center, add(scale(axes[0], (float) Math.cos(a) * radius), scale(axes[1], (float) Math.sin(a) * radius)));
            width[i] = thickness;
        }
        // Em dois arcos: o tubo precisa de pontas separadas para saber para onde corre
        int half = points / 2;
        for (int part = 0; part < 2; part++) {
            int from = part == 0 ? 0 : half - 1, count = part == 0 ? half : points - half + 1;
            float[][] arc = new float[Math.max(24, count)][];
            float[] thick = new float[arc.length];
            for (int i = 0; i < arc.length; i++) {
                double a = Math.PI * 2.0D * (from + (count - 1) * i / (double) (arc.length - 1)) / (points - 1);
                arc[i] = add(center, add(scale(axes[0], (float) Math.cos(a) * radius), scale(axes[1], (float) Math.sin(a) * radius)));
                thick[i] = thickness;
            }
            LiquidShapes.tube(sink, arc, thick, 5, 0.1F, time);
        }
    }

    /** Aleta chata: contorno em pares {distância no eixo, distância para fora}, com um pouco de espessura. */
    private static void fin(WeaponShapes.Out out, int role, float[] way, float[] side, float[][] outline) {
        float[] flat = normalize(cross(way, side));
        for (int face = -1; face <= 1; face += 2) {
            float[] p = new float[12], n = new float[12];
            for (int i = 0; i < 4; i++) {
                float[] at = add(add(scale(way, outline[i][0]), scale(side, outline[i][1])), scale(flat, face * 0.22F));
                System.arraycopy(at, 0, p, i * 3, 3);
                float[] normal = scale(flat, face);
                System.arraycopy(normal, 0, n, i * 3, 3);
            }
            out.quad(role, 0.0F, p, n);
        }
        for (int edge = 0; edge < 3; edge++) {
            float[] a = add(scale(way, outline[edge][0]), scale(side, outline[edge][1]));
            float[] b = add(scale(way, outline[edge + 1][0]), scale(side, outline[edge + 1][1]));
            float[] p = new float[12], n = new float[12];
            float[][] corners = {add(a, scale(flat, 0.22F)), add(b, scale(flat, 0.22F)), add(b, scale(flat, -0.22F)), add(a, scale(flat, -0.22F))};
            for (int i = 0; i < 4; i++) {
                System.arraycopy(corners[i], 0, p, i * 3, 3);
                System.arraycopy(side, 0, n, i * 3, 3);
            }
            out.quad(role, 0.0F, p, n);
        }
    }

    private static void spindle(LiquidShapes.Sink sink, float[] way, float[] distance, float[] radius, int sides,
                                float wobble, float time) {
        spindleFrom(sink, new float[3], way, distance, radius, sides, wobble, time);
    }

    private static void spindleFrom(LiquidShapes.Sink sink, float[] at, float[] way, float[] distance, float[] radius,
                                    int sides, float time) {
        spindleFrom(sink, at, way, distance, radius, sides, 0.0F, time);
    }

    /** Sólido de revolução ao longo de {@code way}, sem arredondar o perfil (as quinas ficam). */
    private static void spindleFrom(LiquidShapes.Sink sink, float[] at, float[] way, float[] distance, float[] radius,
                                    int sides, float wobble, float time) {
        float[][] path = new float[distance.length][];
        for (int i = 0; i < distance.length; i++) {
            path[i] = add(at, scale(way, distance[i]));
        }
        straight(sink, path, radius, way, sides, wobble, time);
    }

    /** Seções poligonais ligadas em linha reta, com a normal acompanhando a inclinação. */
    private static void straight(LiquidShapes.Sink sink, float[][] path, float[] radius, float[] way, int sides,
                                 float wobble, float time) {
        float[][] axes = axes(way);
        for (int i = 0; i + 1 < path.length; i++) {
            float dx = path[i + 1][0] - path[i][0], dy = path[i + 1][1] - path[i][1], dz = path[i + 1][2] - path[i][2];
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length < 1.0E-4F) {
                continue;
            }
            float slope = (radius[i + 1] - radius[i]) / length;
            for (int j = 0; j < sides; j++) {
                float[] p = new float[12], n = new float[12];
                for (int k = 0; k < 4; k++) {
                    int end = k == 1 || k == 2 ? 1 : 0;
                    double a = Math.PI * 2.0D * ((j + (k >= 2 ? 1 : 0)) % sides) / sides + Math.PI / sides;
                    float[] side = add(scale(axes[0], (float) Math.cos(a)), scale(axes[1], (float) Math.sin(a)));
                    float r = radius[i + end];
                    if (wobble > 0.0F) {
                        r *= 1.0F + wobble * (LiquidMetalMath.noise((float) a * 2.0F, time * 0.2F, path[i + end][0]) - 0.5F);
                    }
                    float[] at = add(path[i + end], scale(side, r));
                    float[] normal = normalize(add(side, scale(way, -slope)));
                    System.arraycopy(at, 0, p, k * 3, 3);
                    System.arraycopy(normal, 0, n, k * 3, 3);
                }
                sink.quad(p, n);
            }
        }
    }

    /** Dois eixos perpendiculares a {@code way}. */
    private static float[][] axes(float[] way) {
        float[] u = normalize(cross(way, Math.abs(way[1]) > 0.95F ? new float[]{1, 0, 0} : new float[]{0, 1, 0}));
        return new float[][]{u, normalize(cross(u, way))};
    }

    private static float[] add(float[] a, float[] b) {
        return new float[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    private static float[] scale(float[] a, float k) {
        return new float[]{a[0] * k, a[1] * k, a[2] * k};
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float[] normalize(float[] v) {
        float length = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return length < 1.0E-5F ? new float[]{0, 1, 0} : new float[]{v[0] / length, v[1] / length, v[2] / length};
    }
}
