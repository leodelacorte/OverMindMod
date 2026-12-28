package com.modtek.sovereign.client.fx;

/**
 * Pintura dos detalhes da armadura (o que no desenho original é cinza) com a cor de outra liga, sem
 * dependências do Minecraft para o jogo e a prévia local pintarem igual. A máscara gerada junto das
 * texturas diz quais pixels são detalhe e quão claro é cada um.
 */
public final class DetailPaint {
    private DetailPaint() {
    }

    /** Sombra, meio-tom e realce de cada liga quando usada nos detalhes. */
    public static int[] ramp(String id) {
        return switch (id) {
            case "copper" -> new int[]{0x4A2416, 0xC8714A, 0xFFC4A4};
            case "iron" -> new int[]{0x3A4048, 0xAEB5BD, 0xF4F6F8};
            case "gold" -> new int[]{0x5A3B06, 0xE6AE1E, 0xFFEC8A};
            case "netherite" -> new int[]{0x0C0A0F, 0x2E2A34, 0x74697A};
            case "zarkio" -> new int[]{0x104A7A, 0x38E0FF, 0xE6FBFF};
            case "kiral" -> new int[]{0x6A58A0, 0xE0C8FF, 0xFFFFFF};
            case "tarnio" -> new int[]{0x0A4222, 0x24C86E, 0xFFE47A};
            case "barkon" -> new int[]{0x3C060E, 0xC81A2C, 0xFF8A94};
            case "sulen" -> new int[]{0x10286A, 0x4A78FF, 0xD2B4FF};
            case "diamond" -> new int[]{0x0D4F57, 0x38CFC8, 0xD8FFFA};
            case "emerald" -> new int[]{0x0A431C, 0x1FAE52, 0xB4FFC8};
            case "redstone" -> new int[]{0x4A0807, 0xC4241A, 0xFF9A80};
            case "lapis" -> new int[]{0x0C1A52, 0x2A55C8, 0xA8C2FF};
            case "amethyst" -> new int[]{0x2E1654, 0x8E58D8, 0xE6D0FF};
            case "quartz" -> new int[]{0x7C746A, 0xE6E0D6, 0xFFFFFF};
            default -> new int[]{0x333A42, 0x8A929C, 0xDCE1E7};
        };
    }

    /**
     * @param level claridade do pixel na máscara, 0 a 255
     * @param wear  quanto a versão avariada escureceu ou clareou o pixel (1 na armadura inteira)
     */
    public static int color(int[] ramp, int level, float wear) {
        float t = level / 255.0F;
        int rgb = t < 0.6F ? LiquidMetalMath.mix(ramp[0], ramp[1], t / 0.6F)
                : LiquidMetalMath.mix(ramp[1], ramp[2], (t - 0.6F) / 0.4F);
        return wear == 1.0F ? rgb : LiquidShade.scale(rgb, wear);
    }

    /** Claridade percebida de uma cor. */
    public static float light(int r, int g, int b) {
        return 0.3F * r + 0.59F * g + 0.11F * b;
    }
}
