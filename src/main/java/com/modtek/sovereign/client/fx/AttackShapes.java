package com.modtek.sovereign.client.fx;

import java.util.Random;

/**
 * Formas dos ataques de metal líquido, sem dependências do Minecraft (usadas também pela prévia local).
 * Unidades em pixels (16 = 1 bloco), centradas no ponto do efeito.
 */
public final class AttackShapes {
    private AttackShapes() {
    }

    /** Gota esticada na direção {@code way}, com a cabeça arredondada na frente e cauda fina atrás. */
    public static void droplet(LiquidShapes.Sink sink, float[] at, float[] way, float length, float radius, float time) {
        float[] steps = {-0.62F, -0.3F, 0.0F, 0.22F, 0.38F};
        float[][] path = new float[steps.length][];
        for (int i = 0; i < steps.length; i++) {
            path[i] = add(at, scale(way, steps[i] * length));
        }
        LiquidShapes.tube(sink, path, new float[]{0.0F, radius * 0.4F, radius, radius * 0.82F, 0.0F}, 7, 0.16F, time);
    }

    private static void spindle(LiquidShapes.Sink sink, float[] way, float[] distance, float[] radius, int sides,
                                float wobble, float time) {
        float[][] path = new float[distance.length][];
        for (int i = 0; i < distance.length; i++) {
            path[i] = scale(way, distance[i]);
        }
        LiquidShapes.tube(sink, path, radius, sides, wobble, time);
    }

    /** Bala: uma gota veloz com uma gotinha logo atrás. */
    public static void bullet(LiquidShapes.Sink sink, float[] way, float time) {
        droplet(sink, new float[3], way, 12.0F, 0.95F, time);
        droplet(sink, scale(way, -11.0F), way, 4.0F, 0.45F, time + 3.0F);
    }

    /** Respingo da bala batendo; {@code since} em ticks desde o impacto. */
    public static void bulletHit(LiquidShapes.Sink sink, float[] way, float since, float fade, int count, long seed, float time) {
        Random random = new Random(seed);
        for (int i = 0; i < count; i++) {
            float[] push = scale(normalize(add(direction(random), scale(way, -0.9F))), 0.9F + random.nextFloat() * 1.5F);
            float[] at = add(scale(push, since), new float[]{0, -0.28F * since * since, 0});
            droplet(sink, at, normalize(add(push, new float[]{0, -0.56F * since, 0})), 2.4F, 0.7F * fade, time + i);
        }
    }

    /** Lança afiada ou míssil em forma de lágrima, soltando gotas pelo caminho. */
    public static void projectile(LiquidShapes.Sink sink, boolean lance, float[] way, float time) {
        if (lance) {
            spindle(sink, way, new float[]{-30.0F, -25.0F, -20.0F, -15.0F, 2.0F, 7.0F, 11.0F, 21.0F},
                    new float[]{0.0F, 1.9F, 0.8F, 1.05F, 1.15F, 2.6F, 1.5F, 0.0F}, 10, 0.1F, time);
        } else {
            spindle(sink, way, new float[]{-15.0F, -9.0F, -3.0F, 1.0F, 4.5F, 6.5F},
                    new float[]{0.0F, 1.0F, 2.5F, 3.0F, 2.2F, 0.0F}, 11, 0.28F, time);
        }
        for (int k = 0; k < 6; k++) {
            float lag = (lance ? 33.0F : 17.0F) + k * 6.0F + (time * 1.7F + k * 5.0F) % 6.0F;
            float[] jitter = scale(new float[]{(float) Math.sin(time * 0.7F + k * 2.0F), (float) Math.cos(time * 0.9F + k),
                    (float) Math.sin(time * 0.6F + k * 3.0F)}, 0.5F + k * 0.25F);
            droplet(sink, add(scale(way, -lag), jitter), way, 3.4F - k * 0.35F, Math.max(0.15F, 1.0F - k * 0.15F), time + k);
        }
    }

    /** Jato contínuo do canhão, da boca (origem) até {@code length} pixels na direção {@code way}. */
    public static void jet(LiquidShapes.Sink sink, float[] way, float length, float time) {
        float[] side = normalize(cross(way, Math.abs(way[1]) > 0.95F ? new float[]{1, 0, 0} : new float[]{0, 1, 0}));
        float[] up = cross(side, way);
        int pieces = Math.min(52, 3 + (int) (length / 9.0F));
        float[][] core = new float[pieces][];
        float[][] left = new float[pieces][];
        float[][] right = new float[pieces][];
        float[] radius = new float[pieces];
        float[] thin = new float[pieces];
        for (int i = 0; i < pieces; i++) {
            float along = length * i / (pieces - 1);
            float d = along / 16.0F;
            core[i] = add(add(scale(way, along), scale(side, (float) Math.sin(d * 2.3F - time * 1.3F) * 0.55F)),
                    scale(up, (float) Math.cos(d * 1.7F - time) * 0.5F));
            float open = Math.min(1.0F, 0.35F + d * 0.9F);
            radius[i] = 2.7F * open * (1.0F + 0.3F * (float) Math.sin(time * 1.5F - d * 3.1F));
            float turn = d * 2.6F - time * 0.9F;
            float[] orbit = add(scale(side, (float) Math.cos(turn) * 4.6F * open), scale(up, (float) Math.sin(turn) * 4.6F * open));
            left[i] = add(core[i], orbit);
            right[i] = add(core[i], scale(orbit, -1.0F));
            thin[i] = i == 0 || i == pieces - 1 ? 0.0F : 0.55F * (0.6F + 0.4F * (float) Math.sin(d * 4.0F - time * 2.0F));
        }
        LiquidShapes.tube(sink, core, radius, 12, 0.3F, time * 2.0F);
        LiquidShapes.tube(sink, left, thin, 6, 0.25F, time);
        LiquidShapes.tube(sink, right, thin, 6, 0.25F, time + 9.0F);
    }

    /** Coroa de respingos onde o jato bate. */
    public static void jetHit(LiquidShapes.Sink sink, float[] way, long seed, float time) {
        Random random = new Random(seed);
        LiquidShapes.blob(sink, 0, 0, 0, 5.0F, 5.0F, 5.0F, 8, 0.6F, time * 1.6F);
        for (int i = 0; i < 18; i++) {
            float[] push = normalize(add(direction(random), scale(way, -0.7F)));
            float travel = (time * 0.11F + i * 0.19F) % 1.0F;
            float[] at = add(scale(push, 3.0F + travel * 22.0F), new float[]{0, -travel * travel * 11.0F, 0});
            droplet(sink, at, push, 4.0F, 1.5F * (1.0F - travel), time + i);
        }
    }

    /** Bola de metal se juntando na boca do canhão. */
    public static void charging(LiquidShapes.Sink sink, float charge, long seed, float time) {
        Random random = new Random(seed);
        float r = 0.5F + charge * 2.6F;
        LiquidShapes.blob(sink, 0, 0, 0, r, r, r, 10, 0.3F, time);
        for (int i = 0; i < 16; i++) {
            float[] way = direction(random);
            float travel = (time * 0.075F + i * 0.137F) % 1.0F;
            droplet(sink, scale(way, r + (1.0F - travel) * 13.0F), scale(way, -1.0F), 2.0F + travel * 3.0F,
                    (0.25F + travel * 0.55F) * charge, time + i);
        }
    }

    /**
     * Poça que estoura: bolha central, coroa e gotas que caem.
     *
     * @param radius raio do impacto em blocos
     * @param age    ticks desde o impacto; {@code p} a mesma idade de 0 a 1
     */
    public static void splash(LiquidShapes.Sink sink, float radius, float age, float p, long seed, float time) {
        Random random = new Random(seed);
        float fade = 1.0F - p;
        float reach = radius * 16.0F;
        float ease = 1.0F - fade * fade * fade;
        if (p < 0.7F) {
            float body = 1.0F + reach * 0.3F * (float) Math.sin(Math.PI * Math.min(1.0F, p * 1.45F));
            LiquidShapes.blob(sink, 0, 0, 0, body, body * 0.6F, body, 11, 0.55F, time * 1.4F);
        }
        LiquidShapes.ring(sink, 0, -1.0F, 0, 1.0F + reach * 0.8F * ease, (0.5F + reach * 0.07F) * fade, 30, 0.65F, time);
        int drops = 8 + (int) (radius * 8.0F);
        float gravity = reach * 0.017F;
        for (int i = 0; i < drops; i++) {
            float[] d = direction(random);
            float[] push = scale(new float[]{d[0], Math.abs(d[1]) * 0.9F + 0.15F, d[2]}, reach * (0.07F + random.nextFloat() * 0.09F));
            float[] at = add(scale(push, age), new float[]{0, -gravity * age * age * 0.5F, 0});
            float size = (0.5F + random.nextFloat() * (0.4F + reach * 0.035F)) * (1.0F - p * p);
            droplet(sink, at, normalize(add(push, new float[]{0, -gravity * age, 0})), size * 4.2F, size, time + i);
        }
    }

    // ===================== Vetores =====================

    private static float[] direction(Random random) {
        return normalize(new float[]{(float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian()});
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

    /** Prisma hexagonal chapado, de frente para a direção (nx, nz); ondula enquanto está se formando. */
    private static void hexagon(LiquidShapes.Sink sink, float x, float y, float z, float nx, float nz, float radius,
                                float half, float molten, float time) {
        float[][] front = new float[6][], back = new float[6][];
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 6.0D + i * Math.PI / 3.0D;
            float side = (float) Math.cos(a) * radius, up = (float) Math.sin(a) * radius;
            float wave = molten * (LiquidMetalMath.noise(x + i, y - time * 0.3F, z) - 0.5F) * 3.0F;
            float px = x - nz * side + nx * wave, py = y + up, pz = z + nx * side + nz * wave;
            front[i] = new float[]{px + nx * half, py, pz + nz * half};
            back[i] = new float[]{px - nx * half, py, pz - nz * half};
        }
        float[] face = {nx, 0.0F, nz};
        float[] center = {x + nx * (half + 0.35F), y, z + nz * (half + 0.35F)};
        for (int i = 0; i < 6; i++) {
            float[] a = front[i], b = front[(i + 1) % 6], c = back[(i + 1) % 6], d = back[i];
            // Tampa levemente abaulada, com a normal inclinada para as bordas
            flat(sink, new float[][]{center, a, b, center}, new float[][]{face, tilt(face, a, x, y, z), tilt(face, b, x, y, z), face});
            float[] rim = tilt(new float[]{0, 0, 0}, mix(a, b), x, y, z);
            flat(sink, new float[][]{a, d, c, b}, new float[][]{rim, rim, rim, rim});
        }
    }

    private static float[] mix(float[] a, float[] b) {
        return new float[]{(a[0] + b[0]) * 0.5F, (a[1] + b[1]) * 0.5F, (a[2] + b[2]) * 0.5F};
    }

    private static float[] tilt(float[] face, float[] point, float x, float y, float z) {
        float dx = point[0] - x, dy = point[1] - y, dz = point[2] - z;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 1.0E-4F;
        float nx = face[0] + dx / length * 0.8F, ny = face[1] + dy / length * 0.8F, nz = face[2] + dz / length * 0.8F;
        float n = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1.0E-4F;
        return new float[]{nx / n, ny / n, nz / n};
    }

    private static void flat(LiquidShapes.Sink sink, float[][] p, float[][] n) {
        float[] points = new float[12], normals = new float[12];
        for (int i = 0; i < 4; i++) {
            System.arraycopy(p[i], 0, points, i * 3, 3);
            System.arraycopy(n[i], 0, normals, i * 3, 3);
        }
        sink.quad(points, normals);
    }

    // ===================== Guerreiro =====================

    /** Gira do espaço de quem olha (x para a direita, z para a frente) para o do mundo. */
    public static LiquidShapes.Sink facing(LiquidShapes.Sink sink, float dirX, float dirZ) {
        return (p, n) -> {
            float[] points = new float[12], normals = new float[12];
            for (int i = 0; i < 4; i++) {
                points[i * 3] = -dirZ * p[i * 3] + dirX * p[i * 3 + 2];
                points[i * 3 + 1] = p[i * 3 + 1];
                points[i * 3 + 2] = dirX * p[i * 3] + dirZ * p[i * 3 + 2];
                normals[i * 3] = -dirZ * n[i * 3] + dirX * n[i * 3 + 2];
                normals[i * 3 + 1] = n[i * 3 + 1];
                normals[i * 3 + 2] = dirX * n[i * 3] + dirZ * n[i * 3 + 2];
            }
            sink.quad(points, normals);
        };
    }

    /**
     * Rastro de um corte: lua de metal que atravessa a frente.
     *
     * @param t    0 a 1 do golpe
     * @param side de que lado começa (1 ou -1)
     * @param reach raio do arco, em pixels
     */
    public static void crescent(LiquidShapes.Sink sink, float t, float side, float reach, float height, float thick,
                                float time) {
        float head = -1.35F + Math.min(1.0F, t * 1.35F) * 2.6F;
        float length = 1.7F * (float) Math.sin(Math.PI * Math.min(1.0F, t * 0.9F + 0.08F));
        if (length < 0.08F) {
            return;
        }
        int points = 16;
        float[][] path = new float[points][];
        float[] radius = new float[points];
        for (int i = 0; i < points; i++) {
            float k = i / (points - 1.0F);
            float a = (head - length * (1.0F - k)) * side;
            path[i] = new float[]{(float) Math.sin(a) * reach, height - (float) Math.sin(a) * 4.0F * side,
                    (float) Math.cos(a) * reach};
            radius[i] = thick * (float) Math.pow(Math.sin(Math.PI * Math.min(0.97F, k * 0.85F + 0.02F)), 1.4F);
        }
        LiquidShapes.tube(sink, path, radius, 7, 0.12F, time);
    }

    /** Onda de choque da marreta: aro de metal e lanças que brotam do chão em volta do ponto. */
    public static void shockwave(LiquidShapes.Sink sink, float radius, float t, float time) {
        float spread = 4.0F + radius * (float) Math.pow(t, 0.55F);
        float rise = (float) Math.sin(Math.PI * Math.min(1.0F, t * 1.15F));
        if (rise <= 0.0F) {
            return;
        }
        LiquidShapes.ring(sink, 0, 0.8F, 0.0F, spread, 1.5F * rise, 40, 0.25F, time);
        for (int k = 0; k < 14; k++) {
            float a = k * 0.4488F + (k % 2) * 0.12F;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            float tall = (7.0F + (k * 5 % 4) * 3.0F) * rise;
            float at = spread * (k % 2 == 0 ? 1.0F : 0.72F);
            LiquidShapes.tube(sink, new float[][]{{c * at, 0.0F, s * at}, {c * (at + tall * 0.18F), tall * 0.55F, s * (at + tall * 0.18F)},
                    {c * (at + tall * 0.45F), tall, s * (at + tall * 0.45F)}}, new float[]{2.1F * rise, 1.0F * rise, 0.0F}, 6, 0.08F, time);
        }
    }

    /**
     * Rastro de um golpe de garras: um risco em diagonal, de cima para baixo, que afina nas pontas. As três garras
     * dão três riscos paralelos, lado a lado ({@code lateral}).
     *
     * @param side  de que lado o golpe começa (1 ou -1)
     * @param reach distância à frente do jogador, em pixels
     */
    public static void rake(LiquidShapes.Sink sink, float t, float side, float reach, float lateral, float thick, float time) {
        float head = Math.min(1.0F, t * 1.45F);
        float length = 0.8F * (float) Math.sin(Math.PI * Math.min(1.0F, t * 0.9F + 0.08F));
        if (length < 0.06F) {
            return;
        }
        int points = 14;
        float[][] path = new float[points][];
        float[] radius = new float[points];
        for (int i = 0; i < points; i++) {
            float k = i / (points - 1.0F);
            float u = Math.max(0.0F, Math.min(1.0F, head - length * (1.0F - k)));
            path[i] = new float[]{lateral + side * (0.5F - u) * 15.0F, 18.0F - u * 34.0F, reach * (0.84F + 0.16F * (float) Math.sin(Math.PI * u))};
            radius[i] = thick * (float) Math.pow(Math.sin(Math.PI * Math.min(0.97F, k * 0.85F + 0.02F)), 1.3F);
        }
        LiquidShapes.tube(sink, path, radius, 6, 0.1F, time);
    }

    /**
     * Chicotada: corrente de elos pesados que estala até o ponto, com um ferrão na ponta e, no estalo, um anel de
     * choque que se abre.
     *
     * @param x,y,z ponta, em pixels a partir da mão
     * @param t     0 a 1
     */
    public static void lash(LiquidShapes.Sink sink, float x, float y, float z, float t, float time) {
        float extend = Math.min(1.0F, t * 3.2F) * (t > 0.62F ? Math.max(0.0F, 1.0F - (t - 0.62F) / 0.38F) : 1.0F);
        if (extend <= 0.02F) {
            return;
        }
        float length = (float) Math.sqrt(x * x + y * y + z * z) + 1.0E-3F;
        float dx = x / length, dy = y / length, dz = z / length;
        float ux = -dz, uz = dx;
        float u = (float) Math.sqrt(ux * ux + uz * uz) + 1.0E-3F;
        ux /= u;
        uz /= u;
        int links = (int) Math.max(6, Math.min(20, length * extend / 7.5F));
        float[] last = {0.0F, 0.0F, 0.0F};
        float[][] spine = new float[links + 1][];
        float[] spineRadius = new float[links + 1];
        spine[0] = last;
        spineRadius[0] = 1.0F;
        for (int i = 1; i <= links; i++) {
            float k = i / (float) links;
            float wave = (float) Math.sin(k * 9.0F - t * 24.0F) * 5.0F * (float) Math.sin(Math.PI * k) * (1.0F - Math.min(1.0F, t * 1.6F));
            float far = length * extend * k;
            float[] next = {dx * far + ux * wave, dy * far + wave * 0.35F, dz * far + uz * wave};
            float[] mid = {last[0] + (next[0] - last[0]) * 0.45F, last[1] + (next[1] - last[1]) * 0.45F, last[2] + (next[2] - last[2]) * 0.45F};
            float[] end = {last[0] + (next[0] - last[0]) * 0.95F, last[1] + (next[1] - last[1]) * 0.95F, last[2] + (next[2] - last[2]) * 0.95F};
            float r = 3.4F - k * 1.2F;
            // Elo: comprido, de seção quadrada ou hexagonal, com um vão pequeno até o próximo
            LiquidShapes.tube(sink, new float[][]{last, mid, end}, new float[]{r * 0.8F, r, r * 0.8F}, i % 2 == 0 ? 4 : 6, 0.05F, time);
            spine[i] = next;
            spineRadius[i] = 1.0F - k * 0.35F;
            last = next;
        }
        // Veio contínuo por dentro dos elos
        LiquidShapes.tube(sink, spine, spineRadius, 6, 0.1F, time);
        // Ferrão: pirâmide comprida e duas farpas viradas para trás
        LiquidShapes.tube(sink, new float[][]{last, {last[0] + dx * 5.0F, last[1] + dy * 5.0F, last[2] + dz * 5.0F},
                {last[0] + dx * 12.0F, last[1] + dy * 12.0F, last[2] + dz * 12.0F}}, new float[]{1.8F, 2.5F, 0.0F}, 4, 0.03F, time);
        for (int s = -1; s <= 1; s += 2) {
            LiquidShapes.tube(sink, new float[][]{{last[0] + dx * 5.0F, last[1] + dy * 5.0F, last[2] + dz * 5.0F},
                    {last[0] + dx * 3.0F + ux * s * 3.8F, last[1] + dy * 3.0F, last[2] + dz * 3.0F + uz * s * 3.8F}}, new float[]{0.7F, 0.0F}, 4, 0.03F, time);
        }
        // Estalo: um anel que se abre em volta da ponta
        float crack = (t - 0.5F) / 0.3F;
        if (crack > 0.0F && crack < 1.0F) {
            LiquidShapes.ring(sink, last[0], last[1], last[2], 2.0F + 11.0F * crack, 1.3F * (1.0F - crack) + 0.1F, 26, 0.1F, time);
        }
    }
}
