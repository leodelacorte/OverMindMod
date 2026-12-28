package com.modtek.sovereign.client.fx;

/**
 * O líquido da injeção pairando no encaixe do peito: uma poça no fundo do buraco, uma gota viva flutuando na
 * boca, duas correntes girando em volta e gotas que saem e voltam. Sem dependências do Minecraft, para o jogo e
 * a prévia desenharem igual. Medidas do corpo em pixels: y para cima, pés no zero, frente em z negativo.
 */
public final class ChestLiquid {
    public interface Sink {
        /** {@code p} são 4 cantos (x, y, z); {@code light} true soma luz em vez de cobrir. */
        void quad(float[] p, int[] argb, boolean light);
    }

    /** Centro do encaixe: o mesmo do modelo da armadura. */
    public static final float Y = 20.6F;
    private static final float TURN = (float) (Math.PI * 2);

    private ChestLiquid() {
    }

    /** @param fill quanto de líquido já chegou, de 0 a 1 */
    public static void build(boolean warrior, float fill, float time, Sink out) {
        build(warrior ? 1 : 0, fill, time, out);
    }

    /** @param palette 0 artilharia, 1 guerreiro, 2 Mecha */
    public static void build(int palette, float fill, float time, Sink out) {
        if (fill <= 0.02F) {
            return;
        }
        int[] ramp = SyringeShape.ramp(palette);
        int glow = SyringeShape.glow(palette);
        float k = Math.min(1.0F, fill);
        float beat = 0.5F + 0.5F * (float) Math.sin(time * 0.17F);
        LiquidShapes.Sink liquid = (p, n) -> {
            int[] colors = new int[4];
            for (int i = 0; i < 4; i++) {
                colors[i] = shade(ramp, glow, n[i * 3], n[i * 3 + 1], n[i * 3 + 2]);
            }
            out.quad(p.clone(), colors, false);
        };
        // A poça no fundo do buraco
        LiquidShapes.blob((p, n) -> {
            int[] colors = new int[4];
            for (int i = 0; i < 4; i++) {
                // Fundo e escuro, com um clarão que anda devagar pela superfície
                float shine = Math.max(0.0F, n[i * 3] * (float) Math.sin(time * 0.05F) + n[i * 3 + 1] * (float) Math.cos(time * 0.05F));
                colors[i] = 0xFF000000 | LiquidMetalMath.mix(LiquidMetalMath.mix(ramp[0], 0x000000, 0.25F), ramp[1], Math.min(1.0F, shine * 1.1F));
            }
            out.quad(p.clone(), colors, false);
        }, 0.0F, Y, -2.86F, 1.22F * k, 1.22F * k, 0.14F, 12, 0.22F, time * 0.7F);
        // A gota que paira na boca do encaixe
        float bobX = (float) Math.sin(time * 0.061F) * 0.20F, bobY = (float) Math.sin(time * 0.093F + 1.3F) * 0.24F;
        float coreZ = -3.62F - 0.22F * (float) Math.sin(time * 0.071F);
        float core = (0.58F + 0.07F * beat) * k;
        LiquidShapes.blob(liquid, bobX, Y + bobY, coreZ, core, core * (1.0F + 0.12F * (float) Math.sin(time * 0.21F)), core * 0.85F,
                10, 0.42F, time);
        // O fio que ainda a prende ao fundo
        LiquidShapes.tube(liquid, new float[][]{{0.0F, Y, -2.9F}, {bobX * 0.3F, Y + bobY * 0.2F, -3.15F}, {bobX * 0.8F, Y + bobY * 0.8F, -3.4F},
                {bobX, Y + bobY, coreZ}}, new float[]{0.34F * k, 0.13F * k, 0.15F * k, 0.30F * k}, 6, 0.25F, time);
        // Duas correntes girando em sentidos contrários, entrando e saindo do buraco
        for (int s = 0; s < 2; s++) {
            float way = s == 0 ? 1.0F : -1.0F;
            float start = time * (0.085F + s * 0.03F) * way + s * 3.1F;
            float radius = (s == 0 ? 1.12F : 0.86F) * (0.6F + 0.4F * k);
            float[][] path = new float[9][];
            float[] width = new float[9];
            for (int i = 0; i < 9; i++) {
                float t = i / 8.0F;
                float a = start + way * t * TURN * 0.55F;
                float z = -3.12F - 0.30F * (float) Math.sin(a * 2.0F + time * 0.05F + s) - s * 0.28F;
                path[i] = new float[]{(float) Math.cos(a) * radius, Y + (float) Math.sin(a) * radius, z};
                // Cabeça grossa na frente, cauda fina atrás
                width[i] = (0.02F + 0.24F * t * t) * k;
            }
            LiquidShapes.tube(liquid, path, width, 6, 0.28F, time + s * 9.0F);
            float[] head = path[8];
            LiquidShapes.blob(liquid, head[0], head[1], head[2], 0.27F * k, 0.27F * k, 0.25F * k, 6, 0.3F, time + s * 5.0F);
        }
        // Gotas que se soltam, flutuam para fora e voltam
        for (int i = 0; i < 7; i++) {
            float life = (time * (0.011F + (i % 3) * 0.0027F) + i * 0.143F) % 1.0F;
            float out1 = (float) Math.sin(life * TURN / 2);
            float a = i * 2.399F + time * 0.021F * (i % 2 == 0 ? 1 : -1) + life * 1.4F;
            float reach = 0.55F + out1 * (1.25F + (i % 3) * 0.35F);
            float size = (0.08F + (i % 3) * 0.045F + 0.09F * out1) * k;
            float x = (float) Math.cos(a) * reach, y = Y + (float) Math.sin(a) * reach * 0.9F + out1 * 0.35F;
            float z = -3.1F - out1 * (0.9F + (i % 2) * 0.5F);
            LiquidShapes.blob(liquid, x, y, z, size, size * 1.15F, size, 5, 0.25F, time + i * 4.0F);
            halo(out, x, y, z - size, size * 3.2F, glow, 0.22F * out1 * k);
        }
        // O brilho: largo e fraco em volta, forte no miolo
        halo(out, 0.0F, Y, -3.22F, 3.4F + 0.35F * beat, glow, (0.20F + 0.10F * beat) * k);
        halo(out, bobX, Y + bobY, coreZ - core, 1.25F, glow, (0.34F + 0.16F * beat) * k);
        halo(out, bobX - 0.17F, Y + bobY + 0.20F, coreZ - core - 0.05F, 0.26F, 0xFFFFFF, 0.75F * k);
        // Um anel de onda saindo do encaixe a cada pulso
        float wave = (time * 0.022F) % 1.0F;
        ring(out, 1.35F + wave * 1.9F, 0.16F * (1.0F - wave), -3.2F, glow, 0.55F * (1.0F - wave) * k);
    }

    /** Líquido grosso e aceso por dentro: sombra funda nas bordas, reflexo claro no alto. */
    static int shade(int[] ramp, int glow, float nx, float ny, float nz) {
        float light = Math.max(0.0F, -0.25F * nx + 0.62F * ny - 0.74F * nz);
        float facing = Math.max(0.0F, -nz);
        int color = light < 0.55F ? LiquidMetalMath.mix(ramp[0], ramp[1], light / 0.55F)
                : LiquidMetalMath.mix(ramp[1], ramp[2], (light - 0.55F) / 0.45F);
        color = LiquidMetalMath.mix(color, glow, 0.28F * facing + 0.35F * (1.0F - Math.min(1.0F, Math.abs(nz) * 1.6F)));
        float sharp = (float) Math.pow(Math.max(0.0F, light - 0.70F) / 0.30F, 3.0);
        return 0xFF000000 | LiquidMetalMath.mix(color, 0xFFFFFF, Math.min(1.0F, sharp));
    }

    /** Mancha de luz de frente para fora do peito. */
    private static void halo(Sink out, float x, float y, float z, float r, int rgb, float alpha) {
        if (alpha <= 0.01F) {
            return;
        }
        int sides = r > 1.5F ? 20 : 10, mid = argb(alpha, rgb), edge = argb(0.0F, rgb);
        for (int i = 0; i < sides; i++) {
            float a = i * TURN / sides, b = (i + 1) * TURN / sides;
            out.quad(new float[]{x, y, z, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r, z,
                    x + (float) Math.cos(b) * r, y + (float) Math.sin(b) * r, z, x, y, z}, new int[]{mid, edge, edge, mid}, true);
        }
    }

    private static void ring(Sink out, float r, float half, float z, int rgb, float alpha) {
        if (alpha <= 0.01F) {
            return;
        }
        int sides = 24, mid = argb(alpha, rgb), edge = argb(0.0F, rgb);
        for (int i = 0; i < sides; i++) {
            float a = i * TURN / sides, b = (i + 1) * TURN / sides;
            for (int s = -1; s <= 1; s += 2) {
                float far = r + s * half * 2.0F;
                out.quad(new float[]{(float) Math.cos(a) * r, Y + (float) Math.sin(a) * r, z,
                        (float) Math.cos(a) * far, Y + (float) Math.sin(a) * far, z,
                        (float) Math.cos(b) * far, Y + (float) Math.sin(b) * far, z,
                        (float) Math.cos(b) * r, Y + (float) Math.sin(b) * r, z}, new int[]{mid, edge, edge, mid}, true);
            }
        }
    }

    private static int argb(float alpha, int rgb) {
        return (int) (Math.max(0.0F, Math.min(1.0F, alpha)) * 255) << 24 | rgb & 0xFFFFFF;
    }
}
