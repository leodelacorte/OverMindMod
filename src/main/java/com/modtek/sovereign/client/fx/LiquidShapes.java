package com.modtek.sovereign.client.fx;

/**
 * Superfícies lisas e ondulantes (tubos de espessura variável, gotas e aros), sem dependências do
 * Minecraft. Cada quadrilátero sai com 4 posições e 4 normais.
 */
public final class LiquidShapes {
    public interface Sink {
        /** {@code p} e {@code n} têm 12 valores: x, y, z de cada um dos 4 cantos. */
        void quad(float[] p, float[] n);
    }

    private LiquidShapes() {
    }

    /**
     * Tubo ao longo de um caminho; raio zero nas pontas fecha em bico.
     *
     * @param wobble quanto a superfície ondula, em fração do raio
     */
    public static void tube(Sink sink, float[][] path, float[] radius, int sides, float wobble, float time) {
        if (path.length < 24) {
            // Poucos pontos: arredonda o caminho e o perfil para a silhueta não ficar quebrada
            int steps = 3;
            int total = (path.length - 1) * steps + 1;
            float[][] smooth = new float[total][3];
            float[] width = new float[total];
            for (int i = 0; i < total; i++) {
                int k = Math.min(path.length - 2, i / steps);
                float t = (i - k * steps) / (float) steps;
                int a = Math.max(0, k - 1), d = Math.min(path.length - 1, k + 2);
                for (int axis = 0; axis < 3; axis++) {
                    smooth[i][axis] = spline(path[a][axis], path[k][axis], path[k + 1][axis], path[d][axis], t);
                }
                float low = Math.min(radius[k], radius[k + 1]), high = Math.max(radius[k], radius[k + 1]);
                float value = spline(radius[a], radius[k], radius[k + 1], radius[d], t);
                width[i] = Math.max(Math.max(0.0F, low - (high - low) * 0.12F), Math.min(high + (high - low) * 0.12F, value));
            }
            path = smooth;
            radius = width;
        }
        int count = path.length;
        float[][][] points = new float[count][sides + 1][];
        float[][][] normals = new float[count][sides + 1][];
        float[] along = direction(path[0], path[count - 1]);
        float[] reference = Math.abs(along[2]) > 0.8F ? new float[]{1, 0, 0} : new float[]{0, 0, 1};
        for (int i = 0; i < count; i++) {
            float[] before = path[Math.max(0, i - 1)], after = path[Math.min(count - 1, i + 1)];
            float[] t = direction(before, after);
            float[] u = normalize(cross(t, reference));
            float[] v = cross(t, u);
            float length = distance(before, after);
            float slope = length < 1.0E-4F ? 0.0F : (radius[Math.min(count - 1, i + 1)] - radius[Math.max(0, i - 1)]) / length;
            for (int j = 0; j <= sides; j++) {
                int k = j % sides;
                double angle = k * Math.PI * 2.0D / sides;
                float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
                float[] out = {u[0] * c + v[0] * s, u[1] * c + v[1] * s, u[2] * c + v[2] * s};
                float ripple = LiquidMetalMath.noise(c * 1.6F + path[i][0] * 0.4F, s * 1.6F + path[i][1] * 0.45F - time * 0.16F,
                        path[i][2] * 0.4F + time * 0.05F) - 0.5F;
                float r = Math.max(0.0F, radius[i] * (1.0F + ripple * 2.0F * wobble));
                points[i][j] = new float[]{path[i][0] + out[0] * r, path[i][1] + out[1] * r, path[i][2] + out[2] * r};
                // A ondulação também inclina a normal, para o reflexo acompanhar o relevo
                float bend = ripple * wobble * 3.0F;
                normals[i][j] = normalize(new float[]{out[0] - t[0] * (slope + bend), out[1] - t[1] * (slope + bend),
                        out[2] - t[2] * (slope + bend)});
            }
        }
        for (int i = 0; i + 1 < count; i++) {
            for (int j = 0; j < sides; j++) {
                emit(sink, points[i][j], points[i + 1][j], points[i + 1][j + 1], points[i][j + 1],
                        normals[i][j], normals[i + 1][j], normals[i + 1][j + 1], normals[i][j + 1]);
            }
        }
    }

    /** Curva de Catmull-Rom entre {@code b} e {@code c}. */
    private static float spline(float a, float b, float c, float d, float t) {
        float t2 = t * t, t3 = t2 * t;
        return 0.5F * (2.0F * b + (c - a) * t + (2.0F * a - 5.0F * b + 4.0F * c - d) * t2 + (3.0F * b - a - 3.0F * c + d) * t3);
    }

    /** Gota ou esfera achatada, com ondulação. */
    public static void blob(Sink sink, float cx, float cy, float cz, float rx, float ry, float rz, int stacks,
                            float wobble, float time) {
        int slices = stacks * 2;
        float[][][] points = new float[stacks + 1][slices + 1][];
        float[][][] normals = new float[stacks + 1][slices + 1][];
        for (int i = 0; i <= stacks; i++) {
            double polar = Math.PI * i / stacks;
            for (int j = 0; j <= slices; j++) {
                double yaw = Math.PI * 2.0D * (j % slices) / slices;
                float x = (float) (Math.sin(polar) * Math.cos(yaw)), y = (float) Math.cos(polar),
                        z = (float) (Math.sin(polar) * Math.sin(yaw));
                float ripple = LiquidMetalMath.noise(x * 1.7F + cx, y * 1.7F + cy - time * 0.17F, z * 1.7F + cz + time * 0.09F) - 0.5F;
                float k = 1.0F + ripple * 2.0F * wobble;
                points[i][j] = new float[]{cx + x * rx * k, cy + y * ry * k, cz + z * rz * k};
                normals[i][j] = normalize(new float[]{x / Math.max(0.001F, rx) + ripple * wobble, y / Math.max(0.001F, ry) - ripple * wobble,
                        z / Math.max(0.001F, rz)});
            }
        }
        for (int i = 0; i < stacks; i++) {
            for (int j = 0; j < slices; j++) {
                emit(sink, points[i][j], points[i + 1][j], points[i + 1][j + 1], points[i][j + 1],
                        normals[i][j], normals[i + 1][j], normals[i + 1][j + 1], normals[i][j + 1]);
            }
        }
    }

    /** Aro em volta do eixo y. */
    public static void ring(Sink sink, float cx, float cy, float cz, float radius, float thickness, int segments,
                            float wobble, float time) {
        int sides = 8;
        float[][][] points = new float[segments + 1][sides + 1][];
        float[][][] normals = new float[segments + 1][sides + 1][];
        for (int i = 0; i <= segments; i++) {
            double a = Math.PI * 2.0D * (i % segments) / segments;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            float swell = 1.0F + (LiquidMetalMath.noise(c * 2.3F + cx, cy - time * 0.13F, s * 2.3F + cz) - 0.5F) * 2.0F * wobble;
            for (int j = 0; j <= sides; j++) {
                double b = Math.PI * 2.0D * (j % sides) / sides;
                float out = (float) Math.cos(b), up = (float) Math.sin(b);
                float r = radius + out * thickness * swell;
                points[i][j] = new float[]{cx + c * r, cy + up * thickness * swell, cz + s * r};
                normals[i][j] = new float[]{c * out, up, s * out};
            }
        }
        for (int i = 0; i < segments; i++) {
            for (int j = 0; j < sides; j++) {
                emit(sink, points[i][j], points[i + 1][j], points[i + 1][j + 1], points[i][j + 1],
                        normals[i][j], normals[i + 1][j], normals[i + 1][j + 1], normals[i][j + 1]);
            }
        }
    }

    private static void emit(Sink sink, float[] a, float[] b, float[] c, float[] d, float[] na, float[] nb, float[] nc, float[] nd) {
        sink.quad(new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]},
                new float[]{na[0], na[1], na[2], nb[0], nb[1], nb[2], nc[0], nc[1], nc[2], nd[0], nd[1], nd[2]});
    }

    private static float[] direction(float[] from, float[] to) {
        return normalize(new float[]{to[0] - from[0], to[1] - from[1], to[2] - from[2]});
    }

    private static float distance(float[] a, float[] b) {
        float x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float[] normalize(float[] v) {
        float length = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return length < 1.0E-5F ? new float[]{0, 1, 0} : new float[]{v[0] / length, v[1] / length, v[2] / length};
    }
}
