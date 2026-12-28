package com.modtek.sovereign.client.fx;

/**
 * Matemática do metal líquido, sem dependências do Minecraft para que o jogo e a prévia local
 * (tools/PreviewArmor.java) usem exatamente a mesma animação. Posições em pixels do modelo
 * (16 = 1 bloco), y crescendo para cima a partir dos pés.
 */
public final class LiquidMetalMath {
    /** Tamanho aproximado de cada célula em que as faces são subdivididas. */
    public static final float CELL = 0.4F;
    public static final int MAX_CELLS = 28;

    public static final int HIDDEN = 0;
    public static final int SOLID = 1;
    public static final int MOLTEN = 2;
    public static final int DAMAGED = 3;
    public static final int HOLE = 4;

    private static final float FRONT = 0.24F;
    /** Fração do reparo que cada buraco leva para fechar depois que o metal chega nele. */
    private static final float REPAIR_FRONT = 0.28F;
    private static final float HOLE_LEVEL = 0.61F;
    // Ponto de origem (altura) e alcance de cada peça: elmo, peitoral, calças, botas
    private static final float[] ORIGIN = {23.5F, 20.6F, 12.2F, 5.4F};
    private static final float[] RADIUS = {12.5F, 14.0F, 8.6F, 9.5F};

    private LiquidMetalMath() {
    }

    /** Quanto o metal já avançou neste ponto durante a montagem: &lt;0 não chegou, &gt;=1 solidificou. */
    public static float assembly(int piece, float x, float y, float z, float progress) {
        return advance(arrival(piece, x, y, z), progress);
    }

    private static float advance(float arrival, float progress) {
        return (progress * (1.0F + FRONT + 0.04F) - arrival) / FRONT;
    }

    /** Estado de uma célula durante a montagem, a partir de quando o metal chega nela. */
    public static int assemblyState(float arrival, float progress) {
        float phase = advance(arrival, progress);
        return phase <= 0.0F ? HIDDEN : phase < 1.0F ? MOLTEN : SOLID;
    }

    /** Quando a frente da montagem chega neste ponto: depende só do lugar. */
    public static float arrival(int piece, float x, float y, float z) {
        float dx = x, dy = y - ORIGIN[piece];
        float distance = Math.min(1.0F, (float) Math.sqrt(dx * dx + dy * dy) / RADIUS[piece]);
        // O ruído transforma a frente reta em línguas de metal escorrendo
        float tongues = noise(x * 0.34F, y * 0.14F, z * 0.34F) * 0.85F + noise(x * 0.8F, y * 0.5F, z * 0.8F) * 0.15F;
        return distance * 0.74F + tongues * 0.26F;
    }

    /** Andamento do buraco desta região: &lt;0 o metal ainda tenta alcançar, 0..1 fechando, &gt;=1 consertado. */
    public static float repair(float x, float y, float z, float repaired) {
        float spread = noise(x * 0.13F + 11.0F, y * 0.13F, z * 0.13F);
        float arrival = 0.10F + Math.max(0.0F, Math.min(1.0F, (spread - 0.25F) / 0.5F)) * 0.60F;
        return (repaired - arrival) / REPAIR_FRONT;
    }

    private static float holeNoise(float x, float y, float z) {
        return noise(x * 0.42F + 3.0F, y * 0.42F + 7.0F, z * 0.42F) * 0.76F
                + noise(x * 1.2F, y * 1.2F, z * 1.2F + 9.0F) * 0.24F;
    }

    /** Pontos arrancados pela colisão, onde aparece o interior da armadura. */
    public static boolean isHole(float x, float y, float z) {
        return holeNoise(x, y, z) > HOLE_LEVEL;
    }

    /** Profundidade dentro do buraco: 0 na borda, 1 no miolo. */
    private static float depth(float x, float y, float z) {
        return Math.max(0.0F, Math.min(1.0F, (holeNoise(x, y, z) - HOLE_LEVEL) / 0.13F));
    }

    // ---------- Fios que atravessam os buracos ----------
    /** Comprimento de cada segmento desenhado de um fio, em pixels. */
    public static final float STRAND_STEP = 0.3F;
    /** Distância média entre fios vizinhos numa face, em pixels. */
    public static final float STRAND_SPACING = 0.95F;

    /** Altura (na face) do fio {@code k} na posição {@code u}; ondula como se estivesse esticando. */
    public static float strandPath(int k, int count, float u, float width, float height, float seed, float time) {
        float base = (k + 0.5F) * height / count;
        float slope = (Math.floorMod(k * 5 + (int) seed, 3) - 1) * 0.30F;
        float sway = noise(u * 0.75F + seed, k * 3.7F, time * 0.11F) - 0.5F;
        return base + slope * (u - width * 0.5F) + sway * 1.25F + (float) Math.sin(u * 2.3F + k + seed) * 0.10F;
    }

    /**
     * Espessura (metade, em pixels) do fio neste ponto; 0 = não há fio aqui. O fio só existe sobre
     * um buraco que ainda não fechou, e antes de firmar rompe e tenta de novo.
     */
    public static float strandWidth(int k, float x, float y, float z, float repaired, float time) {
        float phase = repair(x, y, z, repaired);
        if (phase < -0.9F || phase >= 1.0F || !isHole(x, y, z) || isFilled(x, y, z, phase)) {
            return 0.0F;
        }
        float strength = Math.max(0.0F, Math.min(1.0F, (phase + 0.9F) / 1.3F));
        if (phase < 0.2F && noise(x * 0.8F + time * 0.19F, y * 0.8F + k * 1.7F, z * 0.8F - time * 0.15F)
                > 0.42F + strength * 0.32F) {
            return 0.0F;
        }
        float knot = noise(x * 1.6F, y * 1.6F, z * 1.6F - time * 0.22F);
        return (0.045F + 0.13F * strength) * (0.65F + knot * 0.8F);
    }

    /** Cor do fio: prata líquida, com as pontas soltas incandescendo na cor das luzes. */
    public static int strandColor(float x, float y, float z, float time, boolean tip, int glowRgb) {
        float pulse = noise(x * 0.9F - time * 0.25F, y * 0.9F, z * 0.9F);
        if (tip) {
            return mix(glowRgb, 0xFFFFFF, pulse);
        }
        return pulse > 0.5F ? mix(0xAEBBCD, 0xFFFFFF, (pulse - 0.5F) * 3.0F) : mix(0x66768F, 0xAEBBCD, pulse * 2.0F);
    }

    /** O metal avança da borda do buraco para o miolo. */
    private static boolean isFilled(float x, float y, float z, float phase) {
        return phase > 0.0F && depth(x, y, z) < phase * phase * 1.05F;
    }

    /**
     * Estado de uma célula. {@code progress} é a montagem da peça (1 = pronta) e {@code repaired}
     * o andamento do reparo (1 = sem avarias). No reparo o metal líquido só existe dentro dos buracos.
     */
    public static int state(int piece, float x, float y, float z, float progress, float repaired) {
        if (progress < 1.0F) {
            float phase = assembly(piece, x, y, z, progress);
            return phase <= 0.0F ? HIDDEN : phase < 1.0F ? MOLTEN : SOLID;
        }
        if (repaired >= 1.0F) {
            return SOLID;
        }
        float phase = repair(x, y, z, repaired);
        if (!isHole(x, y, z)) {
            // Riscos e fuligem só somem depois que os buracos em volta já fecharam
            return phase >= 1.15F ? SOLID : DAMAGED;
        }
        if (phase >= 1.0F) {
            return SOLID;
        }
        return isFilled(x, y, z, phase) ? MOLTEN : HOLE;
    }

    /** Fase da célula líquida, de 0 (ponta que avança, brilhante) a 1 (quase sólida). */
    public static float moltenPhase(int piece, float x, float y, float z, float progress, float repaired) {
        if (progress < 1.0F) {
            return Math.max(0.0F, Math.min(1.0F, assembly(piece, x, y, z, progress)));
        }
        float phase = Math.max(0.0F, repair(x, y, z, repaired));
        return Math.max(0.04F, Math.min(1.0F, (phase * phase * 1.05F - depth(x, y, z)) * 2.4F + 0.12F));
    }

    /** Relevo do metal dentro de um buraco, em pixels: baixo, para não passar da blindagem. */
    public static float patchBulge(float x, float y, float z, float time) {
        return 0.04F + noise(x * 1.1F, y * 1.1F - time * 0.14F, z * 1.1F) * 0.16F;
    }

    /** Quanto o metal líquido estufa para fora, em pixels. Contínuo entre células vizinhas. */
    public static float bulge(float x, float y, float z, float phase, float time) {
        // Gordo no meio da frente e rente à superfície nas duas bordas, como uma onda de mercúrio
        float swell = (float) Math.sin(Math.PI * Math.max(0.0F, Math.min(1.0F, phase)));
        float ripple = noise(x * 0.42F, y * 0.42F - time * 0.11F, z * 0.42F);
        return 0.05F + swell * swell * (0.16F + ripple * 0.30F);
    }

    /** Cor cromada (0xRRGGBB) com reflexo falso calculado a partir da ondulação da superfície. */
    public static int chrome(float x, float y, float z, float nx, float ny, float nz,
                             float phase, float time, int glowRgb) {
        float e = 0.5F;
        float here = wave(x, y, z, time);
        float gx = wave(x + e, y, z, time) - here;
        float gy = wave(x, y + e, z, time) - here;
        float gz = wave(x, y, z + e, time) - here;
        float rx = nx - gx * 1.6F, ry = ny - gy * 1.6F, rz = nz - gz * 1.6F;
        // Reflexo em faixas largas e contínuas, que escorrem devagar pela superfície
        float band = (float) Math.sin(y * 0.62F + x * 0.21F - time * 0.22F + here * 3.4F + ry * 1.6F + rx * 0.8F);
        int color = band > 0.0F ? mix(0x9AA8BC, 0xE4ECF7, band) : mix(0x9AA8BC, 0x56657D, -band);
        float gleam = Math.max(0.0F, band - 0.78F) / 0.22F;
        color = mix(color, 0xFFFFFF, gleam * gleam);
        color = mix(color, 0x3B475C, Math.max(0.0F, -rz * 0.1F - ry * 0.45F));
        // Só um filete na borda que avança brilha na cor das luzes
        if (phase < 0.16F) {
            color = mix(color, glowRgb, 1.0F - phase / 0.16F);
        }
        return color;
    }

    /** Brasa pulsante no fundo dos buracos. */
    public static int interior(float x, float y, float z, float time) {
        float heat = noise(x * 1.9F, y * 1.9F, z * 1.9F + time * 0.07F);
        return heat > 0.60F ? mix(0x3A1206, 0xFF8A1E, (heat - 0.60F) * 3.5F) : mix(0x0B0D12, 0x232A36, heat);
    }

    private static float wave(float x, float y, float z, float time) {
        return noise(x * 0.3F, y * 0.3F - time * 0.07F, z * 0.3F + time * 0.03F);
    }

    // ---------- Armadura se desfazendo com a falta de metal ----------
    public static final int PART_HEAD = 0, PART_TORSO = 1, PART_RIGHT_ARM = 2, PART_LEFT_ARM = 3, PART_LEG = 4,
            PART_BOOT = 5;
    /** Acima desta reserva a armadura está inteira. */
    public static final float WHOLE = 0.76F;
    private static final float DRIP = 0.03F;

    /** Parte do corpo a que pertence um osso do modelo. */
    public static int part(String bone) {
        if (bone.equals("armorHead") || bone.startsWith("mask")) return PART_HEAD;
        if (bone.equals("armorRightArm")) return PART_RIGHT_ARM;
        if (bone.equals("armorLeftArm")) return PART_LEFT_ARM;
        if (bone.endsWith("Leg")) return PART_LEG;
        if (bone.endsWith("Boot")) return PART_BOOT;
        return PART_TORSO;
    }

    /**
     * Reserva (0 a 1) abaixo da qual a célula desaparece; negativo = nunca. A ordem é: mão e antebraço
     * esquerdos, capacete, braço esquerdo, mão direita, botas, pernas, braço direito, cintura e peito.
     * Só o entorno do encaixe central resiste até o fim.
     */
    public static float vanishPoint(int part, float x, float y, float z) {
        float low, high, order;
        switch (part) {
            case PART_HEAD -> {
                low = 0.40F;
                high = 0.57F;
                order = (y - 24.0F) / 9.0F;
            }
            case PART_LEFT_ARM -> {
                boolean forearm = y < 17.5F;
                low = forearm ? 0.55F : 0.33F;
                high = forearm ? 0.73F : 0.47F;
                order = forearm ? (17.5F - y) / 6.0F : (26.0F - y) / 8.5F;
            }
            case PART_RIGHT_ARM -> {
                boolean forearm = y < 17.5F;
                low = forearm ? 0.25F : 0.10F;
                high = forearm ? 0.38F : 0.20F;
                order = forearm ? (17.5F - y) / 6.0F : (26.0F - y) / 8.5F;
            }
            case PART_BOOT -> {
                low = 0.24F;
                high = 0.34F;
                order = (5.0F - y) / 5.0F;
            }
            case PART_LEG -> {
                low = 0.13F;
                high = 0.27F;
                order = (12.0F - y) / 7.0F;
            }
            default -> {
                float distance = (float) Math.hypot(x, y - 20.6F);
                if (distance < 2.9F) {
                    return -1.0F;
                }
                low = y < 17.0F ? 0.07F : 0.005F;
                high = y < 17.0F ? 0.16F : 0.08F;
                order = y < 17.0F ? (17.0F - y) / 5.0F : (distance - 2.9F) / 4.0F;
            }
        }
        float ragged = noise(x * 0.75F + part * 13.0F, y * 0.75F, z * 0.75F);
        float mixed = Math.max(0.0F, Math.min(1.0F, order * 0.65F + (ragged - 0.5F) * 0.9F + 0.18F));
        return low + (high - low) * mixed;
    }

    /** A parte ainda não perdeu nenhum pedaço por falta de metal (limites de {@link #vanishPoint}). */
    public static boolean intact(int part, float reserve) {
        float first = switch (part) {
            case PART_HEAD -> 0.57F;
            case PART_LEFT_ARM -> 0.73F;
            case PART_RIGHT_ARM -> 0.38F;
            case PART_BOOT -> 0.34F;
            case PART_LEG -> 0.27F;
            default -> 0.16F;
        };
        return reserve >= first + DRIP;
    }

    /** Estado da célula só pela reserva: sumida, escorrendo (borda líquida) ou sólida. */
    public static int reserveState(int part, float x, float y, float z, float reserve) {
        if (reserve >= WHOLE) {
            return SOLID;
        }
        return reserveState(vanishPoint(part, x, y, z), reserve);
    }

    /** O mesmo, com o ponto em que a célula some já calculado. */
    public static int reserveState(float point, float reserve) {
        if (reserve >= WHOLE || point < 0.0F) {
            return SOLID;
        }
        return reserve < point ? HIDDEN : reserve < point + DRIP ? MOLTEN : SOLID;
    }

    /** Fase do metal que escorre antes de a célula sumir. */
    public static float reservePhase(int part, float x, float y, float z, float reserve) {
        return Math.max(0.04F, Math.min(1.0F, (reserve - vanishPoint(part, x, y, z)) / DRIP));
    }

    // ---------- Capa retrátil ----------
    // deploy: 1 = capa aberta, 0 = toda dentro da armadura; u de -1 a 1 (largura), t de 0 (gola) a 1 (barra)

    /** Fase do metal neste ponto da capa: negativa = ainda é tecido; 0 = frente que avança, 1 = líquido. */
    public static float capeMolten(float u, float t, float deploy) {
        if (deploy >= 1.0F) {
            return -1.0F;
        }
        // Entre 100% e 60% o metal sobe da barra até a gola, em línguas irregulares
        float solid = Math.max(0.0F, Math.min(1.0F, (deploy - 0.6F) / 0.4F));
        float line = -0.2F + solid * 1.45F - noise(u * 3.1F + 5.0F, t * 2.0F, 0.5F) * 0.2F;
        return t <= line ? -1.0F : Math.min(1.0F, (t - line) / 0.25F);
    }

    /** Comprimento que resta de cada coluna: abaixo de 75% a capa é sugada, em ritmos diferentes. */
    public static float capeLength(float u, float deploy) {
        float k = 0.35F;
        float length = deploy / 0.75F * (1.0F + k) - k * noise(u * 4.3F, 2.5F, 7.0F);
        return smooth(Math.max(0.0F, Math.min(1.0F, length)));
    }

    /** Largura que resta: o metal se junta no meio das costas antes de entrar. */
    public static float capeWidth(float deploy) {
        return 0.3F + 0.7F * smooth(Math.max(0.0F, Math.min(1.0F, deploy / 0.65F)));
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int r = (int) (((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) (((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** Ruído de valor suave em 3D, de 0 a 1. */
    public static float noise(float x, float y, float z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        float fx = smooth(x - ix), fy = smooth(y - iy), fz = smooth(z - iz);
        float low = lerp(lerp(hash(ix, iy, iz), hash(ix + 1, iy, iz), fx),
                lerp(hash(ix, iy + 1, iz), hash(ix + 1, iy + 1, iz), fx), fy);
        float high = lerp(lerp(hash(ix, iy, iz + 1), hash(ix + 1, iy, iz + 1), fx),
                lerp(hash(ix, iy + 1, iz + 1), hash(ix + 1, iy + 1, iz + 1), fx), fy);
        return lerp(low, high, fz);
    }

    private static float hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1440662683;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0F;
    }

    private static float smooth(float t) {
        return t * t * (3.0F - 2.0F * t);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
