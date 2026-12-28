package com.modtek.sovereign.client.fx;

/**
 * Sombreado de metal líquido, sem dependências do Minecraft. A cor sai da normal em relação à câmera,
 * como o reflexo de um ambiente num cromo: céu claro em cima, faixa escura no horizonte, rebatida do chão
 * embaixo, dois brilhos pontuais e borda acesa. Um ruído que escorre faz o reflexo se mexer.
 */
public final class LiquidShade {
    private LiquidShade() {
    }

    /**
     * @param nx,ny,nz normal no espaço da câmera (x direita, y cima, z para quem olha)
     * @param px,py,pz posição na peça, em pixels do modelo, para o reflexo escorrer
     * @param light    claridade do lugar, de 0 a 1
     */
    public static int metal(float nx, float ny, float nz, float px, float py, float pz, float time,
                            int dark, int mid, int bright, float light) {
        float flow = LiquidMetalMath.noise(px * 0.33F, py * 0.27F - time * 0.07F, pz * 0.33F + time * 0.03F) - 0.5F;
        float fine = LiquidMetalMath.noise(px * 0.9F + time * 0.05F, py * 0.7F - time * 0.11F, pz * 0.9F) - 0.5F;
        float v = ny + flow * 0.65F + fine * 0.18F;
        int color;
        if (v > 0.12F) {
            color = mix(mid, bright, smooth((v - 0.12F) / 0.72F));
        } else if (v > -0.24F) {
            color = mix(dark, mid, smooth((v + 0.24F) / 0.36F) * smooth((v + 0.24F) / 0.36F));
        } else {
            color = mix(dark, mid, smooth((-v - 0.24F) / 0.7F) * 0.85F);
        }
        float side = nx + flow * 0.4F;
        if (side < -0.5F) {
            color = mix(color, bright, (-side - 0.5F) * 0.7F);
        }
        float facing = Math.max(0.0F, Math.min(1.0F, nz));
        float rim = (1.0F - facing) * (1.0F - facing) * (1.0F - facing);
        color = mix(color, bright, rim * 0.6F);
        color = scale(color, 0.35F + 0.65F * light);
        float first = power(nx * -0.38F + ny * 0.66F + nz * 0.65F, 5);
        float second = power(nx * 0.74F + ny * -0.08F + nz * 0.67F, 6) * 0.75F;
        return mix(color, 0xFFFFFF, Math.min(1.0F, first + second) * (0.45F + 0.55F * light));
    }

    /** O cinza das peças da armadura, usado nos enfeites das armas quando não há liga de detalhe. */
    public static final int[] PLAIN_TRIM = {0x2C2E34, 0x8B8E94, 0xECEEF2};

    /**
     * Cor de um ponto de uma arma com os tons tirados da armadura: placas foscas como as dela, os enfeites na
     * cor {@code trim}, a energia acesa e as veias de metal vivo.
     */
    public static int weapon(int role, float molten, int[] ramp, int[] trim, int glow, float nx, float ny, float nz,
                             float px, float py, float pz, float time, float light) {
        if (role == WeaponShapes.GLOW) {
            return part(role, molten, ramp, glow, nx, ny, nz, px, py, pz, time, light);
        }
        if (role == WeaponShapes.LIQUID) {
            int color = metal(nx, ny, nz, px * 1.5F, py * 1.5F - time * 0.9F, pz * 1.5F, time * 2.0F, ramp[0], ramp[1],
                    ramp[2], light);
            float pulse = 0.5F + 0.5F * (float) Math.sin(py * 0.75F - time * 0.32F);
            return mix(color, glow, 0.08F + 0.3F * pulse * pulse);
        }
        int dark = ramp[0], mid = ramp[1], bright = ramp[2];
        if (role == WeaponShapes.TRIM) {
            dark = trim[0];
            mid = trim[1];
            bright = trim[2];
        } else if (role == WeaponShapes.DARK) {
            bright = mid;
            mid = mix(dark, mid, 0.3F);
            dark = scale(dark, 0.7F);
        } else if (role == WeaponShapes.BRIGHT) {
            dark = mix(dark, mid, 0.6F);
            mid = mix(mid, bright, 0.45F);
        }
        int color = plate(nx, ny, nz, px, py, pz, dark, mid, bright);
        color = scale(color, 0.25F + 0.75F * light);
        return molten > 0.0F ? mix(color, glow, molten * molten * 0.55F) : color;
    }

    /** Placa fosca: um tom por lado, como um bloco, com o granulado de textura e só um leve reflexo. */
    private static int plate(float nx, float ny, float nz, float px, float py, float pz, int dark, int mid, int bright) {
        float v = 0.47F + ny * 0.52F - nx * 0.22F + Math.max(0.0F, nz) * 0.09F;
        int color = v < 0.52F ? mix(dark, mid, smooth(v / 0.52F)) : mix(mid, bright, smooth((v - 0.52F) / 0.62F));
        color = mix(color, bright, power(nx * -0.38F + ny * 0.66F + nz * 0.65F, 4) * 0.3F);
        float grain = LiquidMetalMath.noise(px * 1.3F, py * 1.3F, pz * 1.3F) - 0.5F;
        return scale(color, 1.0F + grain * 0.28F);
    }

    /** Cor de um ponto de uma arma conforme o tom da parte (ver {@link WeaponShapes}). */
    public static int part(int role, float molten, int[] ramp, int glow, float nx, float ny, float nz,
                           float px, float py, float pz, float time, float light) {
        if (role == WeaponShapes.GLOW) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(time * 0.35F + py * 0.5F);
            return mix(glow, 0xFFFFFF, Math.max(0.0F, nz) * 0.55F + pulse * 0.2F);
        }
        int dark = ramp[0], mid = ramp[1], bright = ramp[2];
        if (role == WeaponShapes.DARK) {
            bright = mid;
            mid = mix(dark, mid, 0.45F);
            dark = scale(dark, 0.6F);
        } else if (role == WeaponShapes.BRIGHT) {
            dark = mix(dark, mid, 0.45F);
            mid = mix(mid, bright, 0.45F);
            bright = mix(bright, 0xFFFFFF, 0.6F);
        }
        int color = metal(nx, ny, nz, px, py, pz, time, dark, mid, bright, light);
        // Recém-brotado, o metal ainda guarda um pouco do brilho da energia
        return molten > 0.0F ? mix(color, glow, molten * molten * 0.55F) : color;
    }

    /** Brilho elevado a 2^n, sem usar pow no desenho. */
    private static float power(float value, int doublings) {
        float v = Math.max(0.0F, Math.min(1.0F, value));
        for (int i = 0; i < doublings; i++) {
            v *= v;
        }
        return v;
    }

    private static float smooth(float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        return t * t * (3.0F - 2.0F * t);
    }

    public static int mix(int a, int b, float t) {
        return LiquidMetalMath.mix(a, b, t);
    }

    public static int scale(int rgb, float factor) {
        int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * factor));
        int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * factor));
        int b = Math.min(255, (int) ((rgb & 0xFF) * factor));
        return (r << 16) | (g << 8) | b;
    }
}
