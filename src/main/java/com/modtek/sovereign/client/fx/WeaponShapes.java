package com.modtek.sovereign.client.fx;

/**
 * Formato das armas de metal líquido, sem dependências do Minecraft (usado também pela prévia local):
 * mecânica pesada, de placas chanfradas, tambores e frestas acesas. Unidades em pixels do modelo no espaço
 * da peça: y cresce para baixo. No braço direito a origem é o ombro, o centro fica em x = -1 e, com o braço
 * mirando para a frente, z negativo fica em cima; no corpo a origem é a base do pescoço e z positivo são as
 * costas. Enquanto a arma se forma, cada parte escorre desde a raiz, ondulando, e endurece no lugar.
 */
public final class WeaponShapes {
    public static final int ARM = 0;
    public static final int BODY = 1;
    /** O braço visto em primeira pessoa: sem as aletas do cotovelo, que ficariam na cara, e com o braço seguindo
     * para fora da tela. */
    public static final int HAND = 2;
    /** Braço esquerdo, espelho do direito (só as garras o usam). */
    public static final int LEFT = 3;
    /** Tons da liga: placa, sombra, realce e luz de energia; o cinza (ou a liga de detalhe) e o metal vivo. */
    public static final int METAL = 0, DARK = 1, BRIGHT = 2, GLOW = 3, TRIM = 4, LIQUID = 5;

    public interface Out {
        /** {@code molten} de 0 (pronta) a 1 (ainda brotando). */
        void quad(int role, float molten, float[] p, float[] n);
    }

    private static final float AXIS = -1.0F;
    /** Direções em volta do braço quando ele mira. */
    private static final float UP = (float) (-Math.PI / 2), DOWN = (float) (Math.PI / 2);
    /** Divisões de cada face plana, para o reflexo correr por ela. */
    private static final int GRID = 3;

    /** Estado de uma montagem: qual peça desenhar e quanto ela já se formou. */
    private record Build(Out out, int anchor, boolean firstPerson, float progress, float time) {
    }

    private WeaponShapes() {
    }

    /**
     * @param weapon 1 minigun, 2 canhão, 3 lanças, 4 mísseis; do Guerreiro: 5 lâmina, 6 marreta, 7 chicote, 8 garras
     * @param anchor {@link #ARM}, {@link #HAND} ou {@link #BODY}
     */
    public static void build(int weapon, int anchor, float spin, float charge, float progress, float time, Out out) {
        if (weapon < 1) {
            return;
        }
        if (anchor == LEFT) {
            build(weapon, ARM, spin, charge, progress, time, (role, molten, p, n) -> {
                float[] points = p.clone(), normals = n.clone();
                for (int i = 0; i < 4; i++) {
                    points[i * 3] = -points[i * 3];
                    normals[i * 3] = -normals[i * 3];
                }
                out.quad(role, molten, points, normals);
            });
            return;
        }
        Build b = new Build(out, anchor == HAND ? ARM : anchor, anchor == HAND, progress, time);
        forearm(b);
        switch (weapon) {
            case 1 -> minigun(b, spin);
            case 2 -> cannon(b, charge);
            case 3 -> lances(b);
            case 4 -> missiles(b);
            case 5 -> blade(b);
            case 6 -> hammer(b);
            case 7 -> whip(b);
            case 8 -> claws(b);
            // ZÁRKIO (9..12): Bobina Tesla, Garfo de Arco, Tridente Voltaico, Colmeia Hexagonal
            case 9 -> voltCarbine(b, spin);
            case 10 -> arcCannon(b, charge);
            case 11 -> lightningTrident(b);
            case 12 -> sparkHive(b, spin);
            // KÍRAL (13..16): Rifle de Lentes, Parabólica Solar, Aro de Chakrams, Pirâmide Dispersora
            case 13 -> prismRifle(b);
            case 14 -> focusLens(b, charge);
            case 15 -> mirrorChakram(b, spin);
            case 16 -> refractPyramid(b);
            // TÁRNIO (17..20): Flor de Espinhos, Sifão de Seiva, Arpão-Raiz, Casulo de Esporos
            case 17 -> thornBloom(b);
            case 18 -> sapSiphon(b, charge);
            case 19 -> petrifiedHarpoon(b);
            case 20 -> sporePod(b);
            // BÁRKON (21..24): Morteiro de Pressão, Broca Térmica, Martelo-Pilar Sísmico, Tambor de Minas
            case 21 -> pressureMortar(b);
            case 22 -> tectonicDrill(b, charge);
            case 23 -> basaltPillarHammer(b);
            case 24 -> volcanicDrum(b, spin);
            // SÚLEN (25..28): Lança-Névoa Aletado, Turbinas Duplas, Besta Criogênica, Tubo Duplo de Torpedos
            case 25 -> cryoRadiator(b);
            case 26 -> glacialTwinJet(b, charge);
            case 27 -> iceCrossbow(b);
            default -> mistTorpedoPods(b);
        }
    }

    // ===================== ZÁRKIO (9..12) =====================

    /** 9: Fuzil Bobina-Tesla — canos gêmeos abertos com 3 bobinas concêntricas e esfera elétrica na ponta. */
    private static void voltCarbine(Build b, float spin) {
        prism(b, ARM, DARK, AXIS, 0, 6, spin * 0.45F, new float[]{11.2F, 13.0F, 24.5F}, new float[]{3.2F, 2.0F, 1.3F});
        for (int k = 0; k < 2; k++) {
            float a = spin * 0.45F + k * (float) Math.PI;
            float cx = AXIS + (float) Math.cos(a) * 2.1F;
            float cz = (float) Math.sin(a) * 2.1F;
            prism(b, ARM, METAL, cx, cz, 6, a, new float[]{11.5F, 24.0F}, new float[]{0.95F, 0.75F});
            prism(b, ARM, GLOW, cx, cz, 6, a, new float[]{24.0F, 26.8F}, new float[]{0.65F, 0.12F});
        }
        for (int k = 0; k < 3; k++) {
            float y = 14.0F + k * 3.8F;
            ring(b, k == 1 ? GLOW : TRIM, y, 4.4F - k * 0.55F, 0.52F);
        }
        blob(b, ARM, GLOW, 0.35F, AXIS, 25.8F, 0.0F, 1.15F + 0.18F * (float) Math.sin(b.time * 0.45F + spin));
    }

    /** 10: Canhão de Arco em Garfo — dois grandes trilhos magnéticos em U que ABREM ao carregar com esfera de plasma! */
    private static void arcCannon(Build b, float charge) {
        prism(b, ARM, TRIM, AXIS, 0, 8, 0, new float[]{11.0F, 13.5F}, new float[]{4.3F, 4.6F + charge * 0.5F});
        float spread = 3.6F + charge * 1.15F;
        for (int s = -1; s <= 1; s += 2) {
            box(b, ARM, METAL, AXIS + s * spread - 0.9F, 12.5F, -1.6F, AXIS + s * spread + 0.9F, 27.5F, 1.6F);
            box(b, ARM, BRIGHT, AXIS + s * (spread + 0.9F) - 0.35F, 14.0F, -0.7F, AXIS + s * (spread + 0.9F) + 0.35F, 26.5F, 0.7F);
            box(b, ARM, GLOW, AXIS + s * (spread - 1.1F) - 0.3F, 14.5F, -0.5F, AXIS + s * (spread - 1.1F) + 0.3F, 26.8F, 0.5F);
        }
        float rad = 1.4F + charge * 1.6F + 0.25F * (float) Math.sin(b.time * 0.4F);
        blob(b, ARM, GLOW, 0.45F, AXIS, 21.0F, 0.0F, rad);
        ring(b, GLOW, 21.0F, 2.3F + charge * 1.2F, 0.38F);
    }

    /** 11: Tridente Voltaico — três hastes afiadas em leque estendendo-se além do punho com arco elétrico. */
    private static void lightningTrident(Build b) {
        prism(b, ARM, TRIM, AXIS, 0, 6, 0, new float[]{11.0F, 14.0F, 15.5F}, new float[]{3.6F, 4.8F, 2.4F});
        // Haste central longa
        prism(b, ARM, BRIGHT, AXIS, 0, 4, 0, new float[]{13.5F, 22.0F, 31.0F}, new float[]{1.2F, 0.95F, 0.1F});
        // Hastes laterais abertas em garfo
        for (int s = -1; s <= 1; s += 2) {
            float[][] prong = {
                    {AXIS + s * 1.5F, 13.5F, 0.0F},
                    {AXIS + s * 4.4F, 17.5F, 0.0F},
                    {AXIS + s * 4.0F, 24.0F, 0.0F},
                    {AXIS + s * 2.6F, 28.5F, 0.0F}
            };
            tube(b, ARM, METAL, 0.04F, 6, prong, new float[]{1.0F, 0.95F, 0.7F, 0.12F});
            blob(b, ARM, GLOW, 0.3F, AXIS + s * 2.6F, 28.0F, 0.0F, 0.65F);
        }
        ring(b, GLOW, 17.5F, 4.3F, 0.32F);
    }

    /** 12: Colmeia Hexagonal de Drones-Faísca — lançador largo de 6 células brilhantes giratórias. */
    private static void sparkHive(Build b, float spin) {
        prism(b, ARM, METAL, AXIS, 0, 6, spin * 0.25F, new float[]{11.2F, 13.0F, 19.5F, 20.5F}, new float[]{3.8F, 5.6F, 5.6F, 4.8F});
        for (int k = 0; k < 6; k++) {
            float a = spin * 0.25F + k * (float) (Math.PI / 3.0D);
            float cx = AXIS + (float) Math.cos(a) * 3.3F;
            float cz = (float) Math.sin(a) * 3.3F;
            prism(b, ARM, DARK, cx, cz, 6, 0, new float[]{12.5F, 21.2F}, new float[]{1.25F, 1.15F});
            blob(b, ARM, GLOW, 0.22F, cx, 21.4F, cz, 0.72F);
        }
    }

    // ===================== KÍRAL (13..16) =====================

    /** 13: Rifle de Lentes Flutuantes — calha aberta com 3 cristais octaedros em suspensão alinhada. */
    private static void prismRifle(Build b) {
        plate(b, METAL, DOWN, new float[][]{{11.0F, 2.2F, 4.2F, 1.8F}, {26.0F, 2.2F, 3.4F, 0.8F}});
        for (int k = 0; k < 3; k++) {
            float y = 14.5F + k * 4.8F + 0.35F * (float) Math.sin(b.time * 0.18F + k);
            float r = 2.5F - k * 0.45F;
            prism(b, ARM, k == 2 ? GLOW : BRIGHT, AXIS, -0.5F, 4, b.time * 0.07F + k,
                    new float[]{y - 1.7F, y, y + 1.7F}, new float[]{0.12F, r, 0.12F});
        }
        ring(b, GLOW, 26.8F, 1.9F, 0.28F);
    }

    /** 14: Lente Parabólica Solar — anel espelhado gigante aberto ao redor do punho convergindo num cristal focal. */
    private static void focusLens(Build b, float charge) {
        ring(b, BRIGHT, 13.5F, 6.2F + charge * 0.6F, 0.75F);
        ring(b, GLOW, 14.2F, 4.6F, 0.38F);
        for (int k = 0; k < 4; k++) {
            float a = k * (float) (Math.PI / 2.0D) + b.time * 0.04F;
            float[][] strut = {
                    {AXIS + (float) Math.cos(a) * 6.0F, 13.5F, (float) Math.sin(a) * 6.0F},
                    {AXIS + (float) Math.cos(a) * 3.8F, 19.5F, (float) Math.sin(a) * 3.8F},
                    {AXIS + (float) Math.cos(a) * 1.2F, 23.0F, (float) Math.sin(a) * 1.2F}
            };
            tube(b, ARM, TRIM, 0.02F, 4, strut, new float[]{0.55F, 0.42F, 0.28F});
        }
        prism(b, ARM, GLOW, AXIS, 0, 4, -b.time * 0.12F, new float[]{20.5F, 23.2F, 26.2F},
                new float[]{0.15F, 1.5F + charge * 0.9F, 0.15F});
    }

    /** 15: Aro de Chakrams Espelhados — disco giratório largo com 6 lâminas de cristal orbitando o pulso. */
    private static void mirrorChakram(Build b, float spin) {
        ring(b, TRIM, 15.5F, 6.4F, 0.55F);
        ring(b, GLOW, 15.5F, 5.4F, 0.30F);
        float rot = b.time * 0.18F + spin;
        for (int k = 0; k < 6; k++) {
            float a = rot + k * (float) (Math.PI / 3.0D);
            plate(b, k % 2 == 0 ? BRIGHT : GLOW, a, new float[][]{
                    {14.4F, 5.8F, 8.8F, 0.22F},
                    {15.5F, 5.8F, 9.8F, 0.55F},
                    {16.6F, 5.8F, 8.8F, 0.22F}
            });
        }
    }

    /** 16: Pirâmide Dispersora — pirâmide invertida giratória com 4 aletas refratoras em cruz. */
    private static void refractPyramid(Build b) {
        float rot = b.time * 0.08F;
        prism(b, ARM, BRIGHT, AXIS, 0, 4, rot, new float[]{12.0F, 16.5F, 24.0F}, new float[]{1.6F, 5.4F, 0.18F});
        prism(b, ARM, GLOW, AXIS, 0, 4, rot + 0.785F, new float[]{14.0F, 17.5F, 22.5F}, new float[]{1.2F, 4.2F, 0.2F});
        for (int k = 0; k < 4; k++) {
            plate(b, TRIM, rot + k * (float) (Math.PI / 2.0D), new float[][]{
                    {13.0F, 3.8F, 6.2F, 0.3F}, {19.0F, 2.2F, 5.5F, 0.45F}, {23.5F, 0.8F, 2.0F, 0.15F}
            });
        }
    }

    // ===================== TÁRNIO (17..20) =====================

    /** 17: Flor de Espinhos (Escopeta Orgânica) — 5 pétalas blindadas abertas em leque com núcleo de espinhos. */
    private static void thornBloom(Build b) {
        prism(b, ARM, DARK, AXIS, 0, 5, 0, new float[]{11.0F, 16.0F}, new float[]{3.4F, 4.4F});
        for (int k = 0; k < 5; k++) {
            float a = k * (float) (Math.PI * 2.0D / 5.0D);
            plate(b, METAL, a, new float[][]{
                    {12.5F, 3.0F, 4.4F, 1.3F},
                    {17.5F, 4.2F, 6.8F, 1.8F},
                    {22.0F, 5.2F, 7.2F, 0.5F}
            });
            // Espinho interno brilhante
            float cx = AXIS + (float) Math.cos(a) * 2.4F, cz = (float) Math.sin(a) * 2.4F;
            prism(b, ARM, GLOW, cx, cz, 4, a, new float[]{15.0F, 22.5F}, new float[]{0.65F, 0.08F});
        }
        blob(b, ARM, GLOW, 0.28F, AXIS, 18.0F, 0.0F, 1.5F);
    }

    /** 18: Sifão Pressurizado de Seiva — tanque orgânico dorsal conectado por tubos curvos ao bocal largo. */
    private static void sapSiphon(Build b, float charge) {
        // Tanque dorsal pressurizado de seiva
        prism(b, ARM, GLOW, AXIS, -5.2F, 8, 0, new float[]{4.5F, 6.0F, 14.5F, 16.0F}, new float[]{1.8F, 2.8F, 2.8F, 1.6F});
        prism(b, ARM, TRIM, AXIS, -5.2F, 8, 0, new float[]{4.0F, 5.5F}, new float[]{2.9F, 3.1F});
        prism(b, ARM, TRIM, AXIS, -5.2F, 8, 0, new float[]{14.8F, 16.4F}, new float[]{3.1F, 2.5F});
        // Bocal pulverizador largo
        prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{11.2F, 18.0F, 22.0F}, new float[]{3.4F, 2.8F, 4.8F + charge * 0.8F});
        ring(b, GLOW, 21.8F, 4.2F, 0.55F);
        // 2 tubos orgânicos conectando o tanque ao bocal
        for (int s = -1; s <= 1; s += 2) {
            float[][] hose = {{AXIS + s * 2.2F, 14.5F, -4.8F}, {AXIS + s * 4.4F, 17.0F, -2.0F}, {AXIS + s * 3.0F, 19.5F, 0.0F}};
            tube(b, ARM, LIQUID, 0.22F, 6, hose, new float[]{0.65F, 0.72F, 0.58F});
        }
    }

    /** 19: Arpão-Raiz Petrificado — pinça dupla pesada segurando enorme estaca-raiz central. */
    private static void petrifiedHarpoon(Build b) {
        prism(b, ARM, DARK, AXIS, 0, 6, 0, new float[]{11.0F, 15.0F}, new float[]{3.6F, 4.2F});
        // Estaca central gigantesca com anéis de seiva
        prism(b, ARM, METAL, AXIS, 0, 6, 0, new float[]{12.0F, 24.0F, 32.5F}, new float[]{2.0F, 1.6F, 0.12F});
        ring(b, GLOW, 17.5F, 2.4F, 0.42F);
        ring(b, GLOW, 22.0F, 2.0F, 0.36F);
        // Pinças laterais curvas
        for (int s = -1; s <= 1; s += 2) {
            float[][] claw = {
                    {AXIS + s * 3.2F, 12.5F, 0.0F},
                    {AXIS + s * 5.2F, 18.0F, 0.0F},
                    {AXIS + s * 3.8F, 24.5F, 0.0F},
                    {AXIS + s * 1.9F, 26.5F, 0.0F}
            };
            tube(b, ARM, TRIM, 0.06F, 6, claw, new float[]{1.2F, 1.0F, 0.75F, 0.18F});
        }
    }

    /** 20: Casulo Incubador de Esporos — bulbo orgânico pulsante perfurado por poros luminosos. */
    private static void sporePod(Build b) {
        float pulse = 1.0F + 0.07F * (float) Math.sin(b.time * 0.22F);
        prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{11.0F, 14.5F, 19.5F, 23.0F},
                new float[]{3.4F, 5.5F * pulse, 5.2F * pulse, 2.4F});
        for (int k = 0; k < 6; k++) {
            float a = k * (float) (Math.PI / 3.0D);
            blob(b, ARM, GLOW, 0.25F, AXIS + (float) Math.cos(a) * 4.8F * pulse, 16.5F + (k % 2) * 2.2F,
                    (float) Math.sin(a) * 4.8F * pulse, 0.95F);
        }
        blob(b, ARM, GLOW, 0.32F, AXIS, 23.4F, 0.0F, 1.45F);
    }

    // ===================== BÁRKON (21..24) =====================

    /** 21: Morteiro Hidráulico de Pressão — boca curtíssima e colossal de sino com 4 pistões pesados. */
    private static void pressureMortar(Build b) {
        prism(b, ARM, DARK, AXIS, 0, 8, 0, new float[]{11.0F, 15.0F, 19.5F}, new float[]{4.0F, 6.2F, 6.8F});
        ring(b, GLOW, 19.4F, 6.3F, 0.75F);
        for (int k = 0; k < 4; k++) {
            float a = k * (float) (Math.PI / 2.0D) + 0.785F;
            float px = AXIS + (float) Math.cos(a) * 5.6F, pz = (float) Math.sin(a) * 5.6F;
            prism(b, ARM, TRIM, px, pz, 6, 0, new float[]{8.0F, 18.5F}, new float[]{1.35F, 1.35F});
            prism(b, ARM, BRIGHT, px, pz, 6, 0, new float[]{18.5F, 21.5F}, new float[]{0.85F, 0.85F});
        }
    }

    /** 22: Broca Térmica Giratória — cone espiralado massivo girando com fendas incandescentes. */
    private static void tectonicDrill(Build b, float charge) {
        float rot = b.time * (0.22F + charge * 0.45F);
        prism(b, ARM, TRIM, AXIS, 0, 8, 0, new float[]{11.0F, 14.0F}, new float[]{4.5F, 5.2F});
        prism(b, ARM, METAL, AXIS, 0, 6, rot, new float[]{14.0F, 20.5F, 27.5F, 30.5F}, new float[]{5.0F, 3.6F, 1.6F, 0.12F});
        // Anéis de magma em espiral
        for (int k = 0; k < 4; k++) {
            ring(b, GLOW, 15.5F + k * 3.4F, 4.7F - k * 1.0F, 0.48F);
        }
    }

    /** 23: Martelo-Pilar Sísmico — bigorna/bloco maciço de basalto blindado com núcleo rubro na ponta. */
    private static void basaltPillarHammer(Build b) {
        prism(b, ARM, DARK, AXIS, 0, 6, 0, new float[]{11.0F, 16.5F}, new float[]{3.6F, 3.2F});
        box(b, ARM, METAL, AXIS - 6.2F, 16.5F, -4.8F, AXIS + 6.2F, 24.5F, 4.8F);
        box(b, ARM, TRIM, AXIS - 6.6F, 17.5F, -5.2F, AXIS + 6.6F, 23.5F, 5.2F);
        box(b, ARM, GLOW, AXIS - 4.0F, 24.2F, -3.0F, AXIS + 4.0F, 25.4F, 3.0F);
    }

    /** 24: Tambor Rotativo de Minas Vulcânicas — grande revólver transversal com 4 bombas rubras. */
    private static void volcanicDrum(Build b, float spin) {
        drum(b, METAL, AXIS - 5.5F, AXIS + 5.5F, 15.5F, 0.0F, 4.6F);
        for (int k = 0; k < 4; k++) {
            float a = spin * 0.4F + k * (float) (Math.PI / 2.0D);
            float cy = 15.5F + (float) Math.cos(a) * 3.8F;
            float cz = (float) Math.sin(a) * 3.8F;
            blob(b, ARM, GLOW, 0.18F, AXIS, cy, cz, 1.45F);
        }
        prism(b, ARM, DARK, AXIS, 0, 8, 0, new float[]{19.5F, 23.0F}, new float[]{3.0F, 3.5F});
    }

    // ===================== SÚLEN (25..28) =====================

    /** 25: Lança-Névoa Aletado Criogênico — cano fino longo com 5 aletas radiadoras azuis e cilindro lateral. */
    private static void cryoRadiator(Build b) {
        prism(b, ARM, METAL, AXIS, 0, 6, 0, new float[]{11.0F, 26.5F}, new float[]{2.4F, 1.5F});
        for (int k = 0; k < 5; k++) {
            ring(b, k % 2 == 0 ? BRIGHT : GLOW, 13.5F + k * 2.8F, 3.8F - k * 0.25F, 0.35F);
        }
        // Cilindro criogênico lateral
        prism(b, ARM, GLOW, AXIS - 4.2F, 0, 8, 0, new float[]{9.0F, 19.0F}, new float[]{1.75F, 1.75F});
        prism(b, ARM, TRIM, AXIS - 4.2F, 0, 8, 0, new float[]{8.5F, 10.0F}, new float[]{2.0F, 2.0F});
        prism(b, ARM, TRIM, AXIS - 4.2F, 0, 8, 0, new float[]{18.0F, 19.5F}, new float[]{2.0F, 2.0F});
    }

    /** 26: Turbinas Duplas Abissais — dois bocais de turbina paralelos acima e abaixo com anéis giratórios. */
    private static void glacialTwinJet(Build b, float charge) {
        for (int s = -1; s <= 1; s += 2) {
            float cz = s * 3.1F;
            prism(b, ARM, METAL, AXIS, cz, 8, 0, new float[]{11.0F, 16.0F, 23.5F}, new float[]{2.8F, 3.2F, 2.2F});
            prism(b, ARM, GLOW, AXIS, cz, 8, 0, new float[]{22.8F, 24.4F}, new float[]{1.9F, 1.6F + charge * 0.5F});
        }
        ring(b, BRIGHT, 16.0F, 5.4F, 0.45F);
    }

    /** 27: Besta Criogênica de Braço — dois arcos laterais longos curvados com corda de energia e estaca de gelo. */
    private static void iceCrossbow(Build b) {
        prism(b, ARM, DARK, AXIS, 0, 6, 0, new float[]{11.0F, 23.0F}, new float[]{2.8F, 1.6F});
        // Estaca de gelo brilhante pronta no trilho
        prism(b, ARM, GLOW, AXIS, -1.8F, 4, 0, new float[]{12.0F, 26.0F, 31.5F}, new float[]{0.85F, 0.95F, 0.08F});
        // Arcos laterais da besta
        for (int s = -1; s <= 1; s += 2) {
            float[][] limb = {
                    {AXIS + s * 2.0F, 20.0F, 0.0F},
                    {AXIS + s * 6.5F, 19.0F, 0.0F},
                    {AXIS + s * 10.2F, 15.8F, 0.0F}
            };
            tube(b, ARM, BRIGHT, 0.03F, 6, limb, new float[]{1.1F, 0.85F, 0.45F});
            // Corda luminosa voltando pro gatilho
            float[][] string = {
                    {AXIS + s * 10.2F, 15.8F, 0.0F},
                    {AXIS, 12.2F, -1.6F}
            };
            tube(b, ARM, GLOW, 0.05F, 4, string, new float[]{0.22F, 0.22F});
        }
    }

    /** 28: Tubo Duplo de Torpedos Abissais — dois lançadores hidrodinâmicos com nadadeiras laterais. */
    private static void mistTorpedoPods(Build b) {
        for (int s = -1; s <= 1; s += 2) {
            float cx = AXIS + s * 3.8F;
            prism(b, ARM, METAL, cx, 0, 8, 0, new float[]{9.5F, 13.0F, 22.5F, 24.5F}, new float[]{1.8F, 2.7F, 2.5F, 1.9F});
            blob(b, ARM, GLOW, 0.2F, cx, 24.8F, 0.0F, 1.25F);
            plate(b, TRIM, s > 0 ? 0.0F : (float) Math.PI, new float[][]{
                    {12.0F, 5.4F, 7.6F, 0.25F}, {20.0F, 5.4F, 6.8F, 0.35F}
            });
        }
    }

    // ===================== Antebraço comum =====================

    /** Antebraço blindado: miolo escuro, quatro placas em duas partes, frestas acesas e aletas no cotovelo. */
    private static void forearm(Build b) {
        prism(b, ARM, DARK, AXIS, 0, 8, 0, new float[]{0.8F, 1.8F, 10.8F, 11.6F}, new float[]{2.4F, 3.05F, 3.05F, 2.6F});
        for (int k = 0; k < 4; k++) {
            float a = (float) (Math.PI / 4 + k * Math.PI / 2);
            plate(b, METAL, a, new float[][]{{1.4F, 2.9F, 3.5F, 1.0F}, {2.9F, 2.9F, 4.25F, 1.75F}, {5.9F, 2.9F, 4.25F, 1.75F},
                    {6.2F, 2.9F, 3.8F, 1.6F}});
            plate(b, METAL, a, new float[][]{{6.8F, 2.9F, 3.8F, 1.6F}, {7.1F, 2.9F, 4.15F, 1.7F}, {9.8F, 2.9F, 4.15F, 1.55F},
                    {11.4F, 2.9F, 3.4F, 0.8F}});
            plate(b, BRIGHT, a, new float[][]{{3.2F, 4.2F, 4.55F, 0.28F}, {9.4F, 4.1F, 4.5F, 0.28F}});
            plate(b, GLOW, (float) (k * Math.PI / 2), new float[][]{{3.0F, 2.8F, 3.2F, 0.22F}, {9.6F, 2.8F, 3.2F, 0.22F}});
        }
        // Faixa na emenda das placas e o núcleo de energia em cima, no soquete
        prism(b, ARM, TRIM, AXIS, 0, 8, 0, new float[]{6.05F, 6.25F, 6.75F, 6.95F}, new float[]{3.7F, 4.12F, 4.12F, 3.7F});
        plate(b, TRIM, UP, new float[][]{{3.3F, 3.9F, 4.7F, 0.9F}, {4.4F, 3.9F, 5.3F, 1.6F}, {8.4F, 3.9F, 5.3F, 1.6F},
                {9.6F, 3.9F, 4.6F, 0.7F}});
        plate(b, DARK, UP, new float[][]{{4.5F, 5.1F, 5.5F, 1.1F}, {8.2F, 5.1F, 5.5F, 1.1F}});
        plate(b, GLOW, UP, new float[][]{{4.9F, 5.3F, 5.75F, 0.18F}, {6.35F, 5.3F, 6.25F, 0.72F}, {7.85F, 5.3F, 5.75F, 0.18F}});
        for (int side = -1; side <= 1; side += 2) {
            // Pistões por baixo
            float a = DOWN + side * 0.72F;
            float x = AXIS + (float) Math.cos(a) * 4.75F, z = (float) Math.sin(a) * 4.75F;
            prism(b, ARM, DARK, x, z, 6, 0, new float[]{1.2F, 6.2F}, new float[]{0.82F, 0.82F});
            prism(b, ARM, BRIGHT, x, z, 6, 0, new float[]{6.2F, 11.2F}, new float[]{0.42F, 0.42F});
            prism(b, ARM, TRIM, x, z, 6, 0, new float[]{0.4F, 0.8F, 1.6F}, new float[]{0.7F, 1.12F, 0.95F});
            prism(b, ARM, TRIM, x, z, 6, 0, new float[]{5.7F, 6.4F}, new float[]{1.05F, 0.9F});
            prism(b, ARM, TRIM, x, z, 6, 0, new float[]{10.8F, 11.8F}, new float[]{0.95F, 0.7F});
            // Veias de metal vivo correndo pelos lados, do cotovelo até a arma
            float[][] vein = new float[11][];
            float[] thick = new float[11];
            for (int i = 0; i < vein.length; i++) {
                float t = i / 10.0F;
                float wave = (float) Math.sin(t * 8.0F - b.time * 0.11F + side) * 1.05F * (float) Math.sin(Math.PI * t);
                vein[i] = new float[]{AXIS + side * (4.15F + 0.45F * (float) Math.sin(Math.PI * t)), -0.6F + t * 13.2F, wave};
                thick[i] = 0.36F * (1.0F + 0.4F * (float) Math.sin(t * 17.0F - b.time * 0.34F));
            }
            tube(b, ARM, LIQUID, 0.18F, 7, vein, thick);
        }
        if (b.firstPerson) {
            prism(b, ARM, DARK, AXIS, 0, 8, 0, new float[]{0.9F, -4.0F, -12.0F}, new float[]{2.35F, 2.5F, 2.8F});
            prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{0.4F, -0.6F, -2.2F, -3.0F}, new float[]{2.7F, 3.15F, 3.15F, 2.7F});
            return;
        }
        // Aletas do cotovelo, varridas para trás
        for (int side = -1; side <= 1; side++) {
            plate(b, BRIGHT, UP + side * 1.25F, new float[][]{{-3.6F, 5.2F, 5.5F, 0.08F}, {-0.2F, 4.0F, 5.0F, 0.3F},
                    {3.4F, 3.6F, 4.5F, 0.42F}, {5.0F, 3.9F, 4.3F, 0.1F}});
        }
    }

    // ===================== Minigun =====================

    private static void minigun(Build b, float spin) {
        if (b.anchor != ARM) {
            return;
        }
        // Colarinho do conjunto giratório
        prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{11.3F, 11.9F, 13.6F, 14.2F}, new float[]{3.2F, 3.95F, 3.95F, 3.1F});
        prism(b, ARM, GLOW, AXIS, 0, 8, 0, new float[]{14.2F, 14.55F}, new float[]{3.0F, 3.0F});
        for (int i = 0; i < 6; i++) {
            double a = spin + i * Math.PI / 3.0D;
            float x = AXIS + (float) Math.cos(a) * 2.2F, z = (float) Math.sin(a) * 2.2F;
            prism(b, ARM, i % 2 == 0 ? METAL : TRIM, x, z, 6, spin, new float[]{14.4F, 24.8F}, new float[]{0.78F, 0.78F});
            prism(b, ARM, DARK, x, z, 6, spin, new float[]{24.8F, 25.2F, 27.4F, 27.8F}, new float[]{0.8F, 1.0F, 1.0F, 0.75F});
            prism(b, ARM, GLOW, x, z, 6, spin, new float[]{27.8F, 27.95F}, new float[]{0.42F, 0.42F});
        }
        prism(b, ARM, BRIGHT, AXIS, 0, 8, spin, new float[]{14.4F, 26.6F, 28.8F}, new float[]{1.0F, 1.0F, 0.1F});
        prism(b, ARM, DARK, AXIS, 0, 12, spin, new float[]{17.8F, 18.2F, 19.4F, 19.8F}, new float[]{2.7F, 3.2F, 3.2F, 2.7F});
        prism(b, ARM, METAL, AXIS, 0, 12, spin, new float[]{23.1F, 23.5F, 24.2F, 24.6F}, new float[]{2.7F, 3.15F, 3.15F, 2.7F});
        // Aros que abraçam os canos e as aletas de refrigeração do motor
        ring(b, TRIM, 21.2F, 3.15F, 0.34F);
        ring(b, TRIM, 26.1F, 3.15F, 0.42F);
        ring(b, GLOW, 26.75F, 3.05F, 0.12F);
        for (int k = 0; k < 8; k++) {
            plate(b, TRIM, (float) (k * Math.PI / 4), new float[][]{{10.6F, 3.5F, 4.1F, 0.12F}, {12.0F, 3.7F, 5.25F, 0.2F},
                    {13.6F, 3.7F, 5.0F, 0.16F}, {14.9F, 3.2F, 3.8F, 0.08F}});
        }
        // Cartucho de metal vivo por baixo, alimentando o motor
        prism(b, ARM, LIQUID, AXIS, 6.3F, 10, 0, new float[]{8.4F, 15.6F}, new float[]{1.45F, 1.45F});
        for (int end = 0; end < 2; end++) {
            float y = end == 0 ? 7.4F : 15.4F;
            prism(b, ARM, DARK, AXIS, 6.3F, 8, 0, new float[]{y, y + 0.3F, y + 1.0F, y + 1.3F}, new float[]{1.3F, 1.85F, 1.85F, 1.3F});
        }
        box(b, ARM, TRIM, AXIS - 0.28F, 7.8F, 7.65F, AXIS + 0.28F, 16.2F, 8.15F);
        tube(b, ARM, LIQUID, 0.15F, 6, new float[][]{{AXIS, 15.8F, 6.2F}, {AXIS + 1.4F, 17.4F, 5.2F}, {AXIS + 0.6F, 16.6F, 3.2F},
                {AXIS, 14.0F, 2.6F}}, new float[]{0.5F, 0.42F, 0.42F, 0.5F});
        // Tambor de munição por fora do braço
        drum(b, DARK, -8.2F, -5.0F, 6.0F, 0.6F, 3.5F);
        drum(b, METAL, -8.7F, -8.2F, 6.0F, 0.6F, 2.7F);
        drum(b, GLOW, -8.9F, -8.7F, 6.0F, 0.6F, 1.1F);
        drum(b, TRIM, -7.3F, -6.5F, 6.0F, 0.6F, 3.85F);
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + spin * 0.5F;
            float y = 6.0F + (float) Math.cos(a) * 1.9F, z = 0.6F + (float) Math.sin(a) * 1.9F;
            box(b, ARM, DARK, -9.05F, y - 0.4F, z - 0.4F, -8.65F, y + 0.4F, z + 0.4F);
        }
        // Esteira de munição: os elos andam enquanto os canos giram
        float run = (float) ((spin * 0.9D) % 1.0D);
        for (int i = 0; i < 7; i++) {
            float t = Math.min(1.0F, (i + run) / 7.0F);
            float x = -6.4F + t * 2.2F;
            float y = 7.4F + t * 5.4F;
            float z = 0.6F + (float) Math.sin(t * Math.PI) * 4.0F + t * 1.2F;
            box(b, ARM, i % 2 == 0 ? BRIGHT : METAL, x - 1.0F, y - 0.34F, z - 0.55F, x + 1.0F, y + 0.34F, z + 0.55F);
        }
        // Mira em cima
        box(b, ARM, METAL, AXIS - 0.5F, 6.5F, -5.0F, AXIS + 0.5F, 11.0F, -4.1F);
        box(b, ARM, DARK, AXIS - 0.8F, 7.2F, -6.2F, AXIS + 0.8F, 10.4F, -5.0F);
        box(b, ARM, GLOW, AXIS - 0.45F, 10.4F, -6.0F, AXIS + 0.45F, 10.65F, -5.2F);
    }

    // ===================== Canhão =====================

    private static void cannon(Build b, float charge) {
        if (b.anchor != ARM) {
            return;
        }
        prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{11.0F, 11.8F, 14.2F, 15.0F}, new float[]{3.3F, 4.3F, 4.3F, 3.2F});
        prism(b, ARM, DARK, AXIS, 0, 8, 0, new float[]{15.0F, 16.0F}, new float[]{2.4F, 2.4F});
        // Os trilhos se afastam enquanto a carga sobe
        float open = charge * 0.9F;
        for (int s = 0; s < 2; s++) {
            float a = s == 0 ? UP : DOWN;
            plate(b, METAL, a, new float[][]{{13.0F, 2.2F, 4.4F, 2.0F}, {16.0F, 2.5F + open * 0.4F, 5.7F + open * 0.4F, 2.2F},
                    {22.0F, 2.3F + open * 0.8F, 4.6F + open * 0.8F, 1.55F}, {29.5F, 2.1F + open, 3.3F + open, 0.85F},
                    {31.5F, 1.4F + open, 2.1F + open, 0.25F}});
            plate(b, BRIGHT, a, new float[][]{{16.2F, 5.55F + open * 0.4F, 6.15F + open * 0.4F, 0.55F},
                    {22.0F, 4.45F + open * 0.8F, 5.0F + open * 0.8F, 0.42F}, {29.0F, 3.25F + open, 3.7F + open, 0.2F}});
            plate(b, GLOW, a, new float[][]{{15.8F, 1.95F + open * 0.4F, 2.35F + open * 0.4F, 0.6F},
                    {29.4F, 1.9F + open, 2.15F + open, 0.28F}});
        }
        for (int s = 0; s < 2; s++) {
            float a = s == 0 ? UP : DOWN;
            plate(b, TRIM, a, new float[][]{{16.6F, 5.9F + open * 0.45F, 6.7F + open * 0.45F, 0.24F},
                    {21.8F, 4.9F + open * 0.8F, 5.55F + open * 0.8F, 0.22F}, {26.6F, 3.9F + open, 4.35F + open, 0.1F}});
            // Aletas traseiras varridas
            for (int side = -1; side <= 1; side += 2) {
                plate(b, TRIM, a + side * 0.82F, new float[][]{{8.4F, 4.1F, 4.5F, 0.1F}, {11.6F, 4.2F, 7.6F, 0.34F},
                        {13.4F, 4.2F, 7.9F, 0.2F}, {16.4F, 3.8F, 4.9F, 0.08F}});
                plate(b, GLOW, a + side * 0.82F, new float[][]{{11.2F, 6.2F, 6.55F, 0.42F}, {14.0F, 5.9F, 6.3F, 0.3F}});
            }
        }
        // Capacitores dos lados, com o metal vivo à mostra
        for (int side = -1; side <= 1; side += 2) {
            float x = AXIS + side * 5.5F;
            prism(b, ARM, LIQUID, x, 0, 10, 0, new float[]{11.4F, 19.2F}, new float[]{1.15F, 1.15F});
            for (int end = 0; end < 2; end++) {
                float y = end == 0 ? 10.2F : 19.0F;
                prism(b, ARM, DARK, x, 0, 8, 0, new float[]{y, y + 0.35F, y + 1.2F, y + 1.55F}, new float[]{1.0F, 1.55F, 1.55F, 1.0F});
            }
            box(b, ARM, TRIM, x + side * 1.2F - 0.25F, 10.6F, -0.35F, x + side * 1.2F + 0.25F, 20.2F, 0.35F);
            prism(b, ARM, GLOW, x, 0, 6, 0, new float[]{20.55F, 21.2F, 22.2F}, new float[]{0.65F, 0.5F, 0.05F});
            tube(b, ARM, LIQUID, 0.2F, 6, new float[][]{{x, 20.4F, 0}, {x - side * 0.6F, 23.4F, 0.9F}, {AXIS + side * 1.6F, 25.6F, 0}},
                    new float[]{0.45F, 0.25F, 0.12F});
        }
        // Estilhaços em órbita da boca, e o aro em volta da carga
        for (int k = 0; k < 4; k++) {
            double a = b.time * (0.11F + charge * 0.2F) + k * Math.PI / 2;
            float far = 5.6F - charge * 1.2F;
            spearHead(b, ARM, TRIM, AXIS + (float) Math.cos(a) * far, (float) Math.sin(a) * far, 28.4F, 29.8F, 34.4F, 0.75F, 0.45F);
        }
        ring(b, GLOW, 29.0F, 2.5F + charge * 1.7F, 0.12F + charge * 0.08F);
        // Bobinas e o eixo entre os trilhos
        for (int k = 0; k < 3; k++) {
            ring(b, GLOW, 17.2F + k * 3.4F, 1.75F - k * 0.2F, 0.2F + charge * 0.16F);
            ring(b, DARK, 17.9F + k * 3.4F, 1.6F - k * 0.2F, 0.28F);
        }
        prism(b, ARM, BRIGHT, AXIS, 0, 8, 0, new float[]{15.5F, 24.0F, 25.4F}, new float[]{0.75F, 0.55F, 0.05F});
        blob(b, ARM, GLOW, 0.2F + charge * 0.1F, AXIS, 29.0F, 0, 0.95F + charge * 1.25F);
        // Arcos de energia saltando de um trilho ao outro
        int step = (int) (b.time * 0.5F);
        for (int k = 0; k < 3; k++) {
            float[][] arc = new float[6][];
            float reach = 1.9F + open;
            for (int i = 0; i < 6; i++) {
                float t = i / 5.0F;
                float jag = i == 0 || i == 5 ? 0.0F : (Math.floorMod(i * 7 + k * 3 + step * (k + 2), 5) - 2) * (0.4F + charge * 0.35F);
                arc[i] = new float[]{AXIS + jag, 19.0F + k * 3.6F + jag * 0.5F, -reach + t * reach * 2.0F};
            }
            float w = 0.11F + charge * 0.09F;
            tube(b, ARM, GLOW, 0.0F, 4, arc, new float[]{w, w, w, w, w, w});
        }
        // Metal puxado para a boca enquanto carrega
        if (charge > 0.0F) {
            for (int i = 0; i < 7; i++) {
                float travel = (b.time * 0.09F + i * 0.143F) % 1.0F;
                float a = i * 2.4F + b.time * 0.12F;
                float far = (1.0F - travel) * 4.6F + 0.8F;
                blob(b, ARM, BRIGHT, 0.2F, AXIS + (float) Math.cos(a) * far, 30.0F + (float) Math.sin(a * 1.7F) * far * 0.5F,
                        (float) Math.sin(a) * far, 0.3F);
            }
        }
    }

    // ===================== Lanças =====================

    private static void lances(Build b) {
        if (b.anchor == ARM) {
            prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{11.0F, 11.7F, 13.4F, 14.0F}, new float[]{3.1F, 3.75F, 3.75F, 2.7F});
            prism(b, ARM, GLOW, AXIS, 0, 8, 0, new float[]{14.0F, 14.35F}, new float[]{2.5F, 2.5F});
            // Três garras que guiam a lança
            for (int k = 0; k < 3; k++) {
                float a = UP + k * 2.0944F;
                plate(b, DARK, a, new float[][]{{12.6F, 2.2F, 3.7F, 0.9F}, {17.0F, 2.5F, 4.1F, 0.7F}, {21.6F, 1.7F, 2.4F, 0.15F}});
                plate(b, GLOW, a, new float[][]{{14.4F, 2.15F, 2.5F, 0.18F}, {19.6F, 1.95F, 2.3F, 0.12F}});
            }
            // Haste, cabeça em losango e farpas
            prism(b, ARM, METAL, AXIS, 0, 6, 0, new float[]{13.5F, 22.8F}, new float[]{0.85F, 0.85F});
            prism(b, ARM, DARK, AXIS, 0, 6, 0, new float[]{21.4F, 21.9F, 22.8F, 23.3F}, new float[]{0.9F, 1.45F, 1.45F, 0.9F});
            spearHead(b, ARM, BRIGHT, AXIS, 0, 23.0F, 25.0F, 32.0F, 2.5F, 0.8F);
            // Lâmina atravessada, para a ponta ter corpo vista de lado
            loft(b, ARM, METAL, new float[][][]{diamond(AXIS, 23.2F, 0, 0.55F, 0.5F), diamond(AXIS, 25.4F, 0, 0.5F, 2.1F),
                    diamond(AXIS, 30.2F, 0, 0.04F, 0.03F)});
            box(b, ARM, GLOW, AXIS - 0.9F, 24.4F, -0.9F, AXIS + 0.9F, 24.9F, 0.9F);
            for (int s = 0; s < 2; s++) {
                plate(b, METAL, (float) (s * Math.PI), new float[][]{{20.4F, 3.0F, 3.35F, 0.12F}, {23.4F, 1.2F, 2.5F, 0.3F},
                        {25.2F, 0.8F, 1.9F, 0.15F}});
            }
            float[][] spiral = new float[13][];
            float[] thin = new float[13];
            for (int i = 0; i < spiral.length; i++) {
                float t = i / 12.0F;
                float a = t * 9.0F - b.time * 0.18F;
                float r = 1.7F - t * 0.5F;
                spiral[i] = new float[]{AXIS + (float) Math.cos(a) * r, 14.4F + t * 7.2F, (float) Math.sin(a) * r};
                thin[i] = 0.2F * (float) Math.sin(Math.PI * t);
            }
            tube(b, ARM, GLOW, 0.2F, 6, spiral, thin);
            float[][] second = new float[13][];
            float[] body = new float[13];
            for (int i = 0; i < second.length; i++) {
                second[i] = new float[]{2.0F * AXIS - spiral[i][0], spiral[i][1], -spiral[i][2]};
                body[i] = thin[i] * 2.1F;
            }
            tube(b, ARM, LIQUID, 0.25F, 7, second, body);
            // Farpas grandes voltadas para trás e o fio nas garras
            for (int side = -1; side <= 1; side += 2) {
                loft(b, ARM, TRIM, new float[][][]{diamond(AXIS, 25.2F, side * 1.4F, 0.4F, 0.9F),
                        diamond(AXIS, 24.0F, side * 3.5F, 0.32F, 0.65F), diamond(AXIS, 20.6F, side * 4.8F, 0.03F, 0.03F)});
            }
            for (int k = 0; k < 3; k++) {
                plate(b, TRIM, UP + k * 2.0944F, new float[][]{{12.4F, 3.55F, 4.2F, 0.34F}, {17.0F, 3.95F, 4.75F, 0.26F},
                        {20.2F, 2.75F, 3.35F, 0.1F}});
            }
            return;
        }
        // Encaixe nas costas
        box(b, BODY, DARK, -3.2F, 3.4F, 2.2F, 3.2F, 8.6F, 3.5F);
        box(b, BODY, METAL, -2.2F, 4.4F, 3.5F, 2.2F, 7.6F, 4.2F);
        box(b, BODY, GLOW, -0.5F, 5.0F, 4.2F, 0.5F, 7.0F, 4.4F);
        // Arco atrás da cabeça, com os nós de energia que seguram as lanças
        float[][] halo = new float[15][];
        float[] band = new float[15];
        for (int i = 0; i < halo.length; i++) {
            double a = Math.PI * (0.04D + 0.92D * i / 14.0D);
            halo[i] = new float[]{(float) Math.cos(a) * 11.6F, 1.2F - (float) Math.sin(a) * 12.0F, 5.6F};
            band[i] = 0.62F * (float) Math.sin(Math.PI * (0.08D + 0.84D * i / 14.0D));
        }
        tube(b, BODY, TRIM, 0.05F, 6, halo, band);
        for (int k = 0; k < 5; k++) {
            double a = Math.PI * (0.14D + 0.18D * k);
            float pulse = 0.72F + 0.16F * (float) Math.sin(b.time * 0.16F - k * 1.3F);
            blob(b, BODY, GLOW, 0.12F, (float) Math.cos(a) * 11.6F, 1.2F - (float) Math.sin(a) * 12.0F, 5.9F, pulse);
        }
        // Quatro lanças prontas, flutuando atrás das costas e presas por fios de metal
        for (int k = 0; k < 4; k++) {
            float side = k % 2 == 0 ? -1.0F : 1.0F;
            float x = side * (6.4F + (k / 2) * 3.2F);
            float top = -5.0F + (k / 2) * 2.8F + (float) Math.sin(b.time * 0.08F + k * 1.7F) * 0.45F;
            spearHead(b, BODY, BRIGHT, x, 4.5F, top, top - 1.8F, top - 7.0F, 1.7F, 0.7F);
            for (int barb = -1; barb <= 1; barb += 2) {
                loft(b, BODY, TRIM, new float[][][]{diamond(x + barb * 0.9F, top - 1.6F, 4.5F, 0.45F, 0.45F),
                        diamond(x + barb * 2.35F, top - 0.2F, 4.5F, 0.28F, 0.28F), diamond(x + barb * 2.6F, top + 2.4F, 4.5F, 0.03F, 0.03F)});
            }
            prism(b, BODY, DARK, x, 4.5F, 6, 0, new float[]{top - 0.5F, top, top + 0.8F, top + 1.2F}, new float[]{0.6F, 0.95F, 0.95F, 0.6F});
            prism(b, BODY, METAL, x, 4.5F, 6, 0, new float[]{top + 0.8F, top + 11.6F}, new float[]{0.55F, 0.55F});
            prism(b, BODY, GLOW, x, 4.5F, 6, 0, new float[]{top + 1.5F, top + 2.1F}, new float[]{0.66F, 0.66F});
            prism(b, BODY, GLOW, x, 4.5F, 6, 0, new float[]{top + 9.6F, top + 10.2F}, new float[]{0.66F, 0.66F});
            spearHead(b, BODY, DARK, x, 4.5F, top + 11.4F, top + 12.6F, top + 14.8F, 1.0F, 0.6F);
            fin(b, METAL, x, 4.5F, top + 8.0F, -1.0F);
            fin(b, METAL, x, 4.5F, top + 8.0F, 1.0F);
            tube(b, BODY, LIQUID, 0.4F, 6, new float[][]{{x * 0.12F, 6.0F, 3.4F}, {x * 0.45F, top + 11.2F, 3.6F},
                    {x * 0.8F, top + 10.6F, 4.6F}, {x, top + 10.4F, 4.5F}}, new float[]{0.55F, 0.22F, 0.14F, 0.35F});
        }
    }

    /** Aleta traseira de uma lança das costas. */
    private static void fin(Build b, int role, float x, float z, float y, float side) {
        loft(b, BODY, role, new float[][][]{
                {{x + side * 0.4F, y, z - 0.16F}, {x + side * 0.55F, y, z}, {x + side * 0.4F, y, z + 0.16F}, {x + side * 0.3F, y, z}},
                {{x + side * 0.4F, y + 3.2F, z - 0.16F}, {x + side * 1.8F, y + 4.0F, z}, {x + side * 0.4F, y + 3.2F, z + 0.16F},
                        {x + side * 0.3F, y + 3.2F, z}}});
    }

    /** Ponta em losango: larga em x, fina em z, da raiz ({@code from}) ao bico ({@code tip}). */
    private static void spearHead(Build b, int anchor, int role, float x, float z, float from, float widest, float tip,
                                  float width, float thickness) {
        loft(b, anchor, role, new float[][][]{diamond(x, from, z, width * 0.3F, thickness * 0.7F),
                diamond(x, widest, z, width, thickness), diamond(x, tip, z, 0.04F, 0.03F)});
    }

    private static float[][] diamond(float x, float y, float z, float width, float thickness) {
        return new float[][]{{x - width, y, z}, {x, y, z - thickness}, {x + width, y, z}, {x, y, z + thickness}};
    }

    // ===================== Mísseis =====================

    private static void missiles(Build b) {
        if (b.anchor == ARM) {
            // Emissor de mira na ponta do braço
            prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{11.0F, 11.7F, 13.6F, 14.3F}, new float[]{3.0F, 3.6F, 3.4F, 2.4F});
            prism(b, ARM, DARK, AXIS, 0, 8, 0, new float[]{14.3F, 15.2F}, new float[]{2.0F, 1.9F});
            prism(b, ARM, GLOW, AXIS, 0, 8, 0, new float[]{15.2F, 15.8F, 16.1F}, new float[]{1.35F, 1.0F, 0.2F});
            for (int k = 0; k < 3; k++) {
                float a = UP + k * 2.0944F;
                plate(b, BRIGHT, a, new float[][]{{12.8F, 2.6F, 3.9F, 0.5F}, {16.0F, 2.5F, 3.4F, 0.35F}, {19.0F, 1.9F, 2.25F, 0.1F}});
                plate(b, GLOW, a, new float[][]{{18.6F, 1.65F, 2.0F, 0.2F}, {19.4F, 1.65F, 2.0F, 0.2F}});
            }
            // Colchetes de mira girando na frente do emissor
            ring(b, TRIM, 13.7F, 3.75F, 0.32F);
            for (int k = 0; k < 3; k++) {
                double a = b.time * 0.13F + k * 2.0944F;
                float x = AXIS + (float) Math.cos(a) * 3.4F, z = (float) Math.sin(a) * 3.4F;
                spearHead(b, ARM, GLOW, x, z, 18.8F, 19.7F, 21.6F, 0.5F, 0.5F);
                tube(b, ARM, LIQUID, 0.1F, 5, new float[][]{{AXIS + (float) Math.cos(a) * 2.4F, 14.6F, (float) Math.sin(a) * 2.4F},
                        {AXIS + (float) Math.cos(a) * 3.9F, 17.0F, (float) Math.sin(a) * 3.9F}, {x, 18.9F, z}},
                        new float[]{0.3F, 0.18F, 0.1F});
            }
            return;
        }
        for (int s = -1; s <= 1; s += 2) {
            float x = s * 8.0F, y = -5.2F;
            // Moldura da frente, tampa levantada, bocais atrás e a veia que alimenta o casulo
            box(b, BODY, TRIM, x - 3.35F, y - 3.15F, -3.35F, x + 3.35F, y - 2.35F, -2.35F);
            box(b, BODY, TRIM, x - 3.35F, y + 2.35F, -3.35F, x + 3.35F, y + 3.15F, -2.35F);
            for (int edge = -1; edge <= 1; edge += 2) {
                box(b, BODY, TRIM, x + edge * 2.95F - 0.4F, y - 2.35F, -3.35F, x + edge * 2.95F + 0.4F, y + 2.35F, -2.35F);
                barrel(b, DARK, x + edge * 1.35F, y + 0.9F, new float[]{3.0F, 4.1F}, new float[]{0.95F, 1.1F});
                barrel(b, GLOW, x + edge * 1.35F, y + 0.9F, new float[]{4.1F, 4.5F, 5.0F}, new float[]{0.75F, 0.45F, 0.04F});
            }
            loft(b, BODY, TRIM, new float[][][]{
                    {{x - 2.6F, y - 3.9F, 1.9F}, {x + 2.6F, y - 3.9F, 1.9F}, {x + 2.6F, y - 3.45F, 1.9F}, {x - 2.6F, y - 3.45F, 1.9F}},
                    {{x - 2.3F, y - 6.3F, -2.9F}, {x + 2.3F, y - 6.3F, -2.9F}, {x + 2.3F, y - 5.85F, -2.9F}, {x - 2.3F, y - 5.85F, -2.9F}}});
            box(b, BODY, GLOW, x - 1.8F, y - 4.9F, -0.9F, x + 1.8F, y - 4.55F, -0.4F);
            tube(b, BODY, LIQUID, 0.25F, 7, new float[][]{{s * 1.6F, 5.6F, 4.0F}, {s * 4.4F, 3.6F, 5.0F}, {s * 6.2F, 0.2F, 4.4F},
                    {x, y + 2.2F, 3.0F}}, new float[]{0.65F, 0.5F, 0.45F, 0.65F});
            for (int k = 0; k < 3; k++) {
                box(b, BODY, k % 2 == 0 ? TRIM : DARK, x + s * 3.25F - 0.2F, y - 1.9F, -1.6F + k * 1.3F, x + s * 3.25F + 0.2F,
                        y - 0.6F, -0.6F + k * 1.3F);
            }
            if (s > 0) {
                box(b, BODY, DARK, x + 2.0F, y - 8.4F, 2.0F, x + 2.35F, y - 3.5F, 2.35F);
                blob(b, BODY, GLOW, 0.08F, x + 2.18F, y - 8.7F, 2.18F, 0.55F + 0.12F * (float) Math.sin(b.time * 0.3F));
            }
            // Suporte que sai das costas
            strut(b, DARK, new float[][]{{s * 2.4F, 2.6F, 2.8F}, {s * 4.8F, 0.2F, 2.6F}, {s * 6.9F, -2.6F, 1.4F}}, 1.0F);
            box(b, BODY, METAL, s * 3.4F - 1.2F, 0.6F, 2.2F, s * 3.4F + 1.2F, 3.4F, 3.9F);
            // Casulo chanfrado com a frente rebaixada
            casing(b, METAL, x, y, new float[]{3.0F, 2.3F, -2.1F, -2.7F}, new float[]{2.5F, 3.2F, 3.2F, 2.9F},
                    new float[]{2.4F, 3.0F, 3.0F, 2.75F});
            casing(b, DARK, x, y, new float[]{-2.7F, -2.95F}, new float[]{2.6F, 2.6F}, new float[]{2.45F, 2.45F});
            for (int col = -1; col <= 1; col += 2) {
                for (int row = -1; row <= 1; row += 2) {
                    float wx = x + col * 1.2F, wy = y + row * 1.15F;
                    barrel(b, BRIGHT, wx, wy, new float[]{-2.9F, -3.9F}, new float[]{1.05F, 1.0F});
                    barrel(b, DARK, wx, wy, new float[]{-3.9F, -4.0F}, new float[]{0.72F, 0.72F});
                    // Ponta do míssil, pulsando fora do tubo
                    float peek = 0.25F * (float) Math.sin(b.time * 0.12F + col * 1.4F + row * 2.3F + s);
                    barrel(b, GLOW, wx, wy, new float[]{-4.0F, -4.5F - peek, -5.4F - peek}, new float[]{0.55F, 0.45F, 0.04F});
                }
            }
            // Tampa inclinada, aleta de fora e fresta lateral
            box(b, BODY, BRIGHT, x - 2.2F, y - 3.65F, -2.2F, x + 2.2F, y - 3.0F, 1.8F);
            loft(b, BODY, DARK, new float[][][]{
                    {{x + s * 3.1F, y - 1.2F, -1.4F}, {x + s * 3.5F, y - 1.2F, -1.4F}, {x + s * 3.5F, y + 1.4F, -1.4F},
                            {x + s * 3.1F, y + 1.4F, -1.4F}},
                    {{x + s * 3.1F, y - 1.8F, 3.0F}, {x + s * 4.0F, y - 2.9F, 3.3F}, {x + s * 4.0F, y - 2.4F, 3.3F},
                            {x + s * 3.1F, y + 0.4F, 3.0F}}});
            box(b, BODY, GLOW, x + s * 3.15F - 0.15F, y + 1.7F, -2.0F, x + s * 3.15F + 0.15F, y + 2.15F, 2.2F);
            box(b, BODY, GLOW, x - 1.5F, y - 0.2F, 2.95F, x + 1.5F, y + 0.2F, 3.2F);
        }
    }

    /** Casulo octogonal ao longo de z, da traseira para a frente. */
    private static void casing(Build b, int role, float x, float y, float[] depths, float[] wide, float[] tall) {
        float[][][] sections = new float[depths.length][][];
        for (int i = 0; i < depths.length; i++) {
            float w = wide[i], h = tall[i], z = depths[i], c = 0.8F;
            sections[i] = new float[][]{{x - w + c, y - h, z}, {x + w - c, y - h, z}, {x + w, y - h + c, z}, {x + w, y + h - c, z},
                    {x + w - c, y + h, z}, {x - w + c, y + h, z}, {x - w, y + h - c, z}, {x - w, y - h + c, z}};
        }
        loft(b, BODY, role, sections);
    }

    /** Cilindro facetado ao longo de z. */
    private static void barrel(Build b, int role, float x, float y, float[] depths, float[] radius) {
        float[][][] sections = new float[depths.length][6][];
        for (int i = 0; i < depths.length; i++) {
            for (int j = 0; j < 6; j++) {
                double a = j * Math.PI / 3.0D;
                sections[i][j] = new float[]{x + (float) Math.cos(a) * radius[i], y + (float) Math.sin(a) * radius[i], depths[i]};
            }
        }
        loft(b, BODY, role, sections);
    }

    /** Viga de seção quadrada seguindo um caminho. */
    private static void strut(Build b, int role, float[][] path, float half) {
        float[][][] sections = new float[path.length][][];
        for (int i = 0; i < path.length; i++) {
            float x = path[i][0], y = path[i][1], z = path[i][2];
            sections[i] = new float[][]{{x - half, y, z - half * 0.7F}, {x, y - half, z - half * 0.7F}, {x + half, y, z + half * 0.7F},
                    {x, y + half, z + half * 0.7F}};
        }
        loft(b, BODY, role, sections);
    }

    // ===================== Guerreiro =====================

    private static void blade(Build b) {
        if (b.anchor != ARM) {
            return;
        }
        prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{11.0F, 11.7F, 13.2F, 13.8F}, new float[]{3.0F, 3.6F, 3.6F, 2.4F});
        ring(b, TRIM, 12.4F, 3.75F, 0.3F);
        // Guarda em asas de duas camadas, acima e abaixo da lâmina, com gemas dos lados
        for (int s = 0; s < 2; s++) {
            float a = s == 0 ? UP : DOWN;
            plate(b, TRIM, a, new float[][]{{11.2F, 2.8F, 4.5F, 1.1F}, {13.2F, 3.0F, 6.8F, 0.85F}, {17.4F, 5.9F, 8.0F, 0.12F}});
            plate(b, BRIGHT, a, new float[][]{{10.2F, 3.2F, 4.4F, 0.5F}, {11.8F, 4.4F, 6.6F, 0.4F}, {13.0F, 6.8F, 8.6F, 0.06F}});
            plate(b, GLOW, a, new float[][]{{13.0F, 4.6F, 5.1F, 0.28F}, {15.6F, 5.9F, 6.35F, 0.12F}});
        }
        for (int side = -1; side <= 1; side += 2) {
            blob(b, ARM, GLOW, 0.1F, AXIS + side * 3.45F, 12.5F, 0, 1.0F);
        }
        // Lâmina de dois gumes, alta em z e fina em x, com a cintura e a barriga antes do bico
        loft(b, ARM, METAL, new float[][][]{edge(13.4F, 2.7F, 0.9F), edge(17.0F, 3.7F, 0.82F), edge(25.0F, 2.8F, 0.66F),
                edge(33.0F, 3.5F, 0.6F), edge(42.5F, 0.05F, 0.05F)});
        loft(b, ARM, TRIM, new float[][][]{edge(13.4F, 1.7F, 1.25F), edge(16.2F, 2.1F, 1.2F), edge(20.6F, 0.05F, 0.05F)});
        // Fio aceso nos dois gumes
        for (int s = -1; s <= 1; s += 2) {
            tube(b, ARM, GLOW, 0.0F, 4, new float[][]{{AXIS, 14.0F, s * 2.95F}, {AXIS, 17.0F, s * 3.72F}, {AXIS, 21.0F, s * 3.3F},
                    {AXIS, 25.0F, s * 2.82F}, {AXIS, 29.0F, s * 3.18F}, {AXIS, 33.0F, s * 3.5F}, {AXIS, 38.0F, s * 1.8F},
                    {AXIS, 42.4F, 0}}, new float[]{0.16F, 0.26F, 0.24F, 0.2F, 0.24F, 0.28F, 0.2F, 0.02F});
            // Metal vivo correndo no canal das duas faces
            float[][] channel = new float[10][];
            float[] width = new float[10];
            for (int i = 0; i < channel.length; i++) {
                float t = i / 9.0F;
                channel[i] = new float[]{AXIS + s * (0.86F - t * 0.28F), 17.6F + t * 18.4F,
                        (float) Math.sin(t * 11.0F - b.time * 0.2F + s) * 0.75F};
                width[i] = 0.46F * (float) Math.sin(Math.PI * (0.1F + 0.82F * t));
            }
            tube(b, ARM, LIQUID, 0.2F, 6, channel, width);
        }
        // Dentes na nuca e o gancho perto do bico
        for (int k = 0; k < 3; k++) {
            float y = 18.2F + k * 3.2F;
            loft(b, ARM, TRIM, new float[][][]{edgeAt(y, 3.0F, 1.0F, 0.5F), edgeAt(y + 2.6F, 5.0F - k * 0.25F, 0.06F, 0.06F)});
        }
        loft(b, ARM, METAL, new float[][][]{edgeAt(31.6F, 2.8F, 1.3F, 0.5F), edgeAt(34.0F, 4.9F, 0.7F, 0.35F),
                edgeAt(38.6F, 6.1F, 0.04F, 0.04F)});
    }

    private static float[][] edge(float y, float height, float width) {
        return new float[][]{{AXIS - width, y, 0}, {AXIS, y, -height}, {AXIS + width, y, 0}, {AXIS, y, height}};
    }

    private static float[][] edgeAt(float y, float z, float height, float width) {
        return new float[][]{{AXIS - width, y, z}, {AXIS, y, z - height}, {AXIS + width, y, z}, {AXIS, y, z + height}};
    }

    private static void hammer(Build b) {
        if (b.anchor != ARM) {
            return;
        }
        prism(b, ARM, DARK, AXIS, 0, 8, 0, new float[]{11.0F, 11.8F, 16.0F}, new float[]{3.0F, 2.6F, 2.2F});
        ring(b, TRIM, 12.2F, 2.9F, 0.42F);
        ring(b, GLOW, 13.7F, 2.65F, 0.2F);
        // Cabeça: bloco de oito faces atravessado, com cintas e as faces de bater em cima e embaixo
        block(b, METAL, 4.1F, 5.4F, 20.2F, -5.6F, 5.6F);
        block(b, DARK, 4.45F, 3.2F, 20.2F, -3.4F, 3.4F);
        for (int s = -1; s <= 1; s += 2) {
            block(b, TRIM, 4.55F, 5.85F, 20.2F, s * 3.7F - 0.45F, s * 3.7F + 0.45F);
            block(b, TRIM, 5.0F, 6.3F, 20.2F, s * 6.35F - 0.8F, s * 6.35F + 0.8F);
            block(b, BRIGHT, 4.2F, 5.4F, 20.2F, s * 7.5F - 0.35F, s * 7.5F + 0.35F);
            block(b, DARK, 2.9F, 3.9F, 20.2F, s * 8.1F - 0.3F, s * 8.1F + 0.3F);
            box(b, ARM, GLOW, AXIS - 2.3F, 19.7F, s * 8.45F - 0.1F, AXIS + 2.3F, 20.7F, s * 8.45F + 0.1F);
            box(b, ARM, GLOW, AXIS - 0.5F, 17.2F, s * 8.45F - 0.1F, AXIS + 0.5F, 23.2F, s * 8.45F + 0.1F);
            block(b, GLOW, 4.3F, 5.55F, 20.2F, s * 5.2F - 0.14F, s * 5.2F + 0.14F);
            // Núcleo nas laterais, com seis cravos girando em volta
            float x = AXIS + s * 4.6F;
            blob(b, ARM, GLOW, 0.14F, x, 20.2F, 0, 1.45F + 0.12F * (float) Math.sin(b.time * 0.22F));
            for (int k = 0; k < 6; k++) {
                double a = b.time * 0.09F * s + k * Math.PI / 3;
                float y = 20.2F + (float) Math.cos(a) * 2.65F, z = (float) Math.sin(a) * 2.65F;
                box(b, ARM, TRIM, x - 0.35F, y - 0.55F, z - 0.55F, x + 0.35F, y + 0.55F, z + 0.55F);
            }
            // Veias que saem do braço e entram na cabeça
            tube(b, ARM, LIQUID, 0.25F, 7, new float[][]{{AXIS + s * 3.6F, 10.4F, 0}, {AXIS + s * 5.2F, 13.4F, 1.4F * s},
                    {AXIS + s * 4.5F, 15.8F, 2.2F * s}, {AXIS + s * 4.0F, 17.6F, 3.0F * s}}, new float[]{0.55F, 0.62F, 0.5F, 0.55F});
        }
        // Cravos nos cantos e a ponta que sai pela frente
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                spearHead(b, ARM, TRIM, AXIS + sx * 2.9F, sz * 3.3F, 24.8F, 25.8F, 28.4F, 0.85F, 0.85F);
            }
        }
        prism(b, ARM, TRIM, AXIS, 0, 8, 0, new float[]{25.2F, 25.8F, 26.8F}, new float[]{2.9F, 2.9F, 2.1F});
        prism(b, ARM, METAL, AXIS, 0, 4, 0, new float[]{26.6F, 28.2F, 33.0F}, new float[]{2.2F, 1.8F, 0.08F});
    }

    /** Bloco de oito faces ao longo de z em volta do eixo do braço, para a cabeça da marreta. */
    private static void block(Build b, int role, float halfX, float halfY, float y, float z0, float z1) {
        float cut = Math.min(halfX, halfY) * 0.34F;
        float[][][] sections = new float[2][][];
        for (int i = 0; i < 2; i++) {
            float z = i == 0 ? z0 : z1;
            sections[i] = new float[][]{{AXIS - halfX + cut, y - halfY, z}, {AXIS + halfX - cut, y - halfY, z},
                    {AXIS + halfX, y - halfY + cut, z}, {AXIS + halfX, y + halfY - cut, z}, {AXIS + halfX - cut, y + halfY, z},
                    {AXIS - halfX + cut, y + halfY, z}, {AXIS - halfX, y + halfY - cut, z}, {AXIS - halfX, y - halfY + cut, z}};
        }
        loft(b, ARM, role, sections);
    }

    /**
     * Chicote de elos: cano grosso com dois carretéis de corrente, elos pesados de placa que se alternam em volta de
     * um veio de metal vivo, e na ponta um peso e uma lâmina em losango com duas farpas.
     */
    private static void whip(Build b) {
        if (b.anchor != ARM) {
            return;
        }
        // Cano do carretel
        prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{10.6F, 11.4F, 14.4F, 15.6F}, new float[]{3.3F, 4.1F, 4.1F, 2.7F});
        ring(b, TRIM, 12.2F, 4.25F, 0.42F);
        ring(b, TRIM, 14.2F, 4.25F, 0.3F);
        ring(b, GLOW, 13.2F, 4.15F, 0.14F);
        // Carretéis dos dois lados: miolo escuro, voltas de corrente, flanges e tampa acesa
        for (int s = -1; s <= 1; s += 2) {
            float in = AXIS + s * 3.5F, out = AXIS + s * 7.1F;
            drum(b, DARK, Math.min(in, out), Math.max(in, out), 12.9F, 0, 2.2F);
            for (int k = 0; k < 3; k++) {
                float at = AXIS + s * (4.2F + k * 1.05F);
                drum(b, METAL, at - 0.34F, at + 0.34F, 12.9F, 0, 3.05F);
            }
            drum(b, TRIM, AXIS + s * 3.45F - 0.2F, AXIS + s * 3.45F + 0.2F, 12.9F, 0, 3.7F);
            drum(b, TRIM, AXIS + s * 7.1F - 0.2F, AXIS + s * 7.1F + 0.2F, 12.9F, 0, 3.7F);
            drum(b, GLOW, AXIS + s * 7.35F - 0.12F, AXIS + s * 7.35F + 0.12F, 12.9F, 0, 1.4F);
        }
        // O caminho da corrente: sai do cano, sobe em arco e se balança
        int links = 11;
        float[][] path = new float[links + 1][];
        float[] core = new float[links + 1];
        for (int i = 0; i <= links; i++) {
            float t = i / (float) links;
            path[i] = new float[]{AXIS + (float) Math.sin(b.time * 0.11F - t * 4.0F) * 2.2F * t,
                    15.6F + t * 25.0F, -5.2F * (float) Math.sin(Math.PI * Math.pow(t, 0.85D)) + (float) Math.cos(b.time * 0.09F - t * 3.5F) * 1.4F * t};
            core[i] = 0.75F - t * 0.3F;
        }
        tube(b, ARM, LIQUID, 0.12F, 6, path, core);
        // Elos pesados, com vão entre eles para o veio aparecer
        for (int i = 0; i < links; i++) {
            float t = i / (float) links;
            float r = 2.5F * (1.0F - 0.38F * t);
            segment(b, i % 2 == 0 ? METAL : TRIM, mix(path[i], path[i + 1], 0.06F), path[i + 1], r, 0.88F);
            if (i % 2 == 0) {
                // aro escuro entre um elo e o outro
                float[] at = mix(path[i], path[i + 1], 0.97F);
                blob(b, ARM, DARK, 0.0F, at[0], at[1], at[2], r * 0.62F);
            }
        }
        // Peso e lâmina da ponta, com duas farpas viradas para trás
        float[] end = path[links];
        prism(b, ARM, TRIM, end[0], end[2], 6, 0, new float[]{end[1] - 0.3F, end[1] + 1.6F, end[1] + 3.0F}, new float[]{1.9F, 2.5F, 1.6F});
        blob(b, ARM, GLOW, 0.15F, end[0], end[1] + 1.3F, end[2], 1.05F);
        spearHead(b, ARM, BRIGHT, end[0], end[2], end[1] + 2.8F, end[1] + 7.0F, end[1] + 16.0F, 2.6F, 0.95F);
        tube(b, ARM, GLOW, 0.0F, 4, new float[][]{{end[0], end[1] + 4.0F, end[2] - 0.9F}, {end[0], end[1] + 10.0F, end[2] - 0.7F},
                {end[0], end[1] + 14.6F, end[2] - 0.2F}}, new float[]{0.3F, 0.26F, 0.04F});
        for (int s = -1; s <= 1; s += 2) {
            loft(b, ARM, METAL, new float[][][]{diamond(end[0] + s * 0.8F, end[1] + 6.2F, end[2], 0.7F, 0.4F),
                    diamond(end[0] + s * 3.8F, end[1] + 3.0F, end[2], 0.04F, 0.03F)});
        }
    }

    private static float[] mix(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    /** Peça de seção quadrada de um ponto a outro, até a fração {@code reach} do caminho. */
    private static void segment(Build b, int role, float[] from, float[] to, float radius, float reach) {
        float dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 1.0E-4F;
        dx /= length;
        dy /= length;
        dz /= length;
        // Dois eixos perpendiculares ao segmento
        float ux = -dy, uy = dx, uz = 0;
        float u = (float) Math.sqrt(ux * ux + uy * uy) + 1.0E-4F;
        ux /= u;
        uy /= u;
        float vx = dy * uz - dz * uy, vy = dz * ux - dx * uz, vz = dx * uy - dy * ux;
        float[][][] sections = new float[4][4][];
        float[] along = {0.0F, 0.25F, 0.75F, 1.0F};
        float[] wide = {0.6F, 1.0F, 1.0F, 0.55F};
        for (int i = 0; i < 4; i++) {
            float[] c = mix(from, to, along[i] * reach);
            float r = radius * wide[i];
            sections[i][0] = new float[]{c[0] + ux * r, c[1] + uy * r, c[2] + uz * r};
            sections[i][1] = new float[]{c[0] + vx * r, c[1] + vy * r, c[2] + vz * r};
            sections[i][2] = new float[]{c[0] - ux * r, c[1] - uy * r, c[2] - uz * r};
            sections[i][3] = new float[]{c[0] - vx * r, c[1] - vy * r, c[2] - vz * r};
        }
        loft(b, ARM, role, sections);
    }

    /**
     * Garras ceifadoras: punho blindado com três pistões e três lâminas largas, que se curvam para dentro como
     * foices, com dentes no dorso, fio aceso e tendões de metal vivo saindo do antebraço.
     */
    private static void claws(Build b) {
        if (b.anchor != ARM) {
            return;
        }
        prism(b, ARM, METAL, AXIS, 0, 8, 0, new float[]{10.4F, 11.2F, 13.4F, 14.2F}, new float[]{3.3F, 4.0F, 3.8F, 2.8F});
        ring(b, TRIM, 11.7F, 4.1F, 0.34F);
        ring(b, GLOW, 12.8F, 3.95F, 0.16F);
        // Travessa dos nós dos dedos, com chanfros
        box(b, ARM, TRIM, AXIS - 2.9F, 13.0F, -5.2F, AXIS + 2.9F, 15.0F, 5.2F);
        box(b, ARM, DARK, AXIS - 2.0F, 13.5F, -5.5F, AXIS + 2.0F, 14.5F, 5.5F);
        for (int k = -1; k <= 1; k++) {
            // As três lâminas ficam lado a lado (em x); cada uma é larga na vertical e curva para baixo como uma garra
            float lane = AXIS + k * 3.3F;
            prism(b, ARM, METAL, lane, 0, 6, 0, new float[]{6.4F, 7.2F, 12.4F, 13.2F}, new float[]{0.8F, 1.1F, 1.1F, 0.8F});
            prism(b, ARM, DARK, lane, 0, 6, 0, new float[]{13.0F, 14.0F, 16.4F}, new float[]{1.2F, 1.55F, 1.0F});
            float[][][] sections = new float[5][][];
            float[][] center = new float[5][];
            float[] tall = {2.5F, 2.5F, 2.1F, 1.4F, 0.05F}, thin = {0.8F, 0.75F, 0.6F, 0.42F, 0.03F};
            for (int i = 0; i < 5; i++) {
                float t = i / 4.0F;
                center[i] = new float[]{lane + k * 0.9F * t, 15.2F + t * 22.0F, 6.4F * t * t};
                sections[i] = diamond(center[i][0], center[i][1], center[i][2], thin[i], tall[i]);
            }
            loft(b, ARM, BRIGHT, sections);
            // Fio aceso embaixo e dentes no dorso, em cima
            float[][] edge = new float[5][];
            float[] edgeRadius = {0.28F, 0.3F, 0.26F, 0.2F, 0.02F};
            for (int i = 0; i < 5; i++) {
                edge[i] = new float[]{center[i][0], center[i][1], center[i][2] + tall[i] * 0.92F};
            }
            tube(b, ARM, GLOW, 0.0F, 4, edge, edgeRadius);
            for (int i = 1; i <= 3; i++) {
                float[] back = {center[i][0], center[i][1], center[i][2] - tall[i] * 0.95F};
                segment(b, TRIM, back, new float[]{back[0], back[1] - 1.7F, back[2] - 1.9F}, 0.5F, 1.0F);
            }
            tube(b, ARM, LIQUID, 0.16F, 6, new float[][]{{lane, 6.8F, 0.0F}, {lane, 11.0F, 0.0F}, {center[0][0], 15.2F, 0.0F}},
                    new float[]{0.3F, 0.45F, 0.4F});
        }
        blob(b, ARM, GLOW, 0.1F, AXIS, 13.9F, -5.6F, 0.95F);
        blob(b, ARM, GLOW, 0.1F, AXIS, 13.9F, 5.6F, 0.95F);
    }

    private static float formed(Build b, float centerY) {
        float distance = Math.min(1.0F, Math.abs(centerY - (b.anchor == ARM ? 3.0F : -2.0F)) / 21.0F);
        return Math.max(0.0F, Math.min(1.0F, (b.progress * 1.5F - distance * 0.9F) / 0.55F));
    }

    private static LiquidShapes.Sink sink(Build b, int role, float molten) {
        return (p, n) -> b.out.quad(role, molten, p, n);
    }

    /** Fio de metal líquido que estica a partir da raiz. */
    private static void tube(Build b, int anchor, int role, float wobble, int sides, float[][] path, float[] radius) {
        if (anchor != b.anchor) {
            return;
        }
        float f = formed(b, (path[0][1] + path[path.length - 1][1]) * 0.5F);
        if (f <= 0.0F) {
            return;
        }
        float molten = 1.0F - f;
        float[][] grown = new float[path.length][];
        float[] width = new float[radius.length];
        float reach = 0.2F + 0.8F * f;
        for (int i = 0; i < path.length; i++) {
            grown[i] = new float[]{path[0][0] + (path[i][0] - path[0][0]) * reach, path[0][1] + (path[i][1] - path[0][1]) * reach,
                    path[0][2] + (path[i][2] - path[0][2]) * reach};
            width[i] = radius[i] * (0.45F + 0.55F * f);
        }
        LiquidShapes.tube(sink(b, role, molten), grown, width, sides, wobble + molten * 0.4F, b.time);
    }

    private static void blob(Build b, int anchor, int role, float wobble, float x, float y, float z, float radius) {
        if (anchor != b.anchor) {
            return;
        }
        float f = formed(b, y);
        if (f <= 0.0F) {
            return;
        }
        float r = radius * (0.3F + 0.7F * f);
        LiquidShapes.blob(sink(b, role, 1.0F - f), x, y, z, r, r, r, radius > 0.6F ? 9 : 4, wobble + (1.0F - f) * 0.45F, b.time);
    }

    private static void ring(Build b, int role, float y, float radius, float thickness) {
        if (b.anchor != ARM) {
            return;
        }
        float f = formed(b, y);
        if (f <= 0.0F) {
            return;
        }
        LiquidShapes.ring(sink(b, role, 1.0F - f), (int) AXIS, y, 0.0F, radius * (0.4F + 0.6F * f), thickness * (0.5F + 0.5F * f),
                20, (1.0F - f) * 0.6F, b.time);
    }

    /** Placa chanfrada em volta do braço: cada linha é {y, raio de dentro, raio de fora, meia largura}. */
    private static void plate(Build b, int role, float angle, float[][] rows) {
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        float[][][] sections = new float[rows.length][][];
        for (int i = 0; i < rows.length; i++) {
            float y = rows[i][0], inner = rows[i][1], outer = rows[i][2], w = rows[i][3];
            float bevel = Math.min(w * 0.35F, (outer - inner) * 0.45F);
            sections[i] = new float[][]{radial(c, s, y, inner, -w), radial(c, s, y, outer - bevel, -w),
                    radial(c, s, y, outer, -w + bevel), radial(c, s, y, outer, w - bevel), radial(c, s, y, outer - bevel, w),
                    radial(c, s, y, inner, w)};
        }
        loft(b, ARM, role, sections);
    }

    private static float[] radial(float c, float s, float y, float r, float t) {
        return new float[]{AXIS + c * r - s * t, y, s * r + c * t};
    }

    /** Prisma facetado ao longo do eixo y; {@code turn} gira as facetas. */
    private static void prism(Build b, int anchor, int role, float x, float z, int sides, float turn, float[] heights,
                              float[] radius) {
        float[][][] sections = new float[heights.length][sides][];
        for (int i = 0; i < heights.length; i++) {
            for (int j = 0; j < sides; j++) {
                double a = (j + 0.5D) * Math.PI * 2.0D / sides + turn;
                sections[i][j] = new float[]{x + (float) Math.cos(a) * radius[i], heights[i], z + (float) Math.sin(a) * radius[i]};
            }
        }
        loft(b, anchor, role, sections);
    }

    /** Tambor facetado com o eixo atravessado no braço. */
    private static void drum(Build b, int role, float x0, float x1, float y, float z, float radius) {
        float edge = 0.35F * Math.min(1.0F, x1 - x0);
        float[] xs = {x1, x1 - edge, x0 + edge, x0};
        float[] rs = {radius * 0.82F, radius, radius, radius * 0.82F};
        float[][][] sections = new float[4][10][];
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 10; j++) {
                double a = j * Math.PI * 2.0D / 10;
                sections[i][j] = new float[]{xs[i], y + (float) Math.cos(a) * rs[i], z + (float) Math.sin(a) * rs[i]};
            }
        }
        loft(b, ARM, role, sections);
    }

    private static void box(Build b, int anchor, int role, float x0, float y0, float z0, float x1, float y1, float z1) {
        float bx = Math.min(0.22F, (x1 - x0) * 0.2F), bz = Math.min(0.22F, (z1 - z0) * 0.2F);
        float[][][] sections = new float[2][][];
        for (int i = 0; i < 2; i++) {
            float y = i == 0 ? y0 : y1;
            sections[i] = new float[][]{{x0 + bx, y, z0}, {x1 - bx, y, z0}, {x1, y, z0 + bz}, {x1, y, z1 - bz}, {x1 - bx, y, z1},
                    {x0 + bx, y, z1}, {x0, y, z1 - bz}, {x0, y, z0 + bz}};
        }
        loft(b, anchor, role, sections);
    }

    /**
     * Peça de faces planas ligando seções, com as pontas fechadas. A primeira seção é a raiz: enquanto a
     * peça se forma, ela estica a partir dali.
     */
    private static void loft(Build b, int anchor, int role, float[][][] sections) {
        if (anchor != b.anchor) {
            return;
        }
        float[] root = mean(sections[0]);
        float f = formed(b, (root[1] + mean(sections[sections.length - 1])[1]) * 0.5F);
        if (f <= 0.0F) {
            return;
        }
        if (f < 1.0F) {
            float[][][] grown = new float[sections.length][][];
            float reach = 0.2F + 0.8F * f, girth = 0.45F + 0.55F * f;
            for (int i = 0; i < sections.length; i++) {
                float[] center = mean(sections[i]);
                grown[i] = new float[sections[i].length][3];
                for (int j = 0; j < sections[i].length; j++) {
                    for (int k = 0; k < 3; k++) {
                        grown[i][j][k] = root[k] + (center[k] - root[k]) * reach + (sections[i][j][k] - center[k]) * girth;
                    }
                }
            }
            sections = grown;
        }
        int sides = sections[0].length;
        float molten = 1.0F - f;
        for (int i = 0; i + 1 < sections.length; i++) {
            float[] middle = mean(new float[][]{mean(sections[i]), mean(sections[i + 1])});
            for (int j = 0; j < sides; j++) {
                face(b, role, molten, middle, sections[i][j], sections[i + 1][j], sections[i + 1][(j + 1) % sides],
                        sections[i][(j + 1) % sides]);
            }
        }
        for (int end = 0; end < 2; end++) {
            float[][] cap = sections[end == 0 ? 0 : sections.length - 1];
            float[] center = mean(cap);
            float[] inside = mean(sections[end == 0 ? 1 : sections.length - 2]);
            for (int j = 0; j < sides; j++) {
                face(b, role, molten, inside, center, cap[j], cap[(j + 1) % sides], center);
            }
        }
    }

    /** Face plana (a normal aponta para longe de {@code inside}); ondula enquanto o metal não endureceu. */
    private static void face(Build b, int role, float molten, float[] inside, float[] a, float[] bb, float[] c, float[] d) {
        float[] ac = {c[0] - a[0], c[1] - a[1], c[2] - a[2]}, bd = {d[0] - bb[0], d[1] - bb[1], d[2] - bb[2]};
        float[] n = {ac[1] * bd[2] - ac[2] * bd[1], ac[2] * bd[0] - ac[0] * bd[2], ac[0] * bd[1] - ac[1] * bd[0]};
        float length = (float) Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
        if (length < 1.0E-5F) {
            return;
        }
        float[] middle = mean(new float[][]{a, bb, c, d});
        float sign = n[0] * (middle[0] - inside[0]) + n[1] * (middle[1] - inside[1]) + n[2] * (middle[2] - inside[2]) < 0 ? -1 : 1;
        for (int k = 0; k < 3; k++) {
            n[k] *= sign / length;
        }
        for (int i = 0; i < GRID; i++) {
            for (int j = 0; j < GRID; j++) {
                float[] p = new float[12], normals = new float[12];
                for (int v = 0; v < 4; v++) {
                    float u = (i + (v == 1 || v == 2 ? 1 : 0)) / (float) GRID;
                    float w = (j + (v >= 2 ? 1 : 0)) / (float) GRID;
                    for (int k = 0; k < 3; k++) {
                        float top = a[k] + (bb[k] - a[k]) * u, bottom = d[k] + (c[k] - d[k]) * u;
                        p[v * 3 + k] = top + (bottom - top) * w;
                        normals[v * 3 + k] = n[k];
                    }
                    if (molten > 0.0F) {
                        float ripple = LiquidMetalMath.noise(p[v * 3] * 0.7F, p[v * 3 + 1] * 0.7F - b.time * 0.25F,
                                p[v * 3 + 2] * 0.7F) - 0.5F;
                        for (int k = 0; k < 3; k++) {
                            p[v * 3 + k] += n[k] * ripple * molten * 2.2F;
                        }
                        normals[v * 3 + 1] += ripple * molten * 2.5F;
                    }
                }
                b.out.quad(role, molten, p, normals);
            }
        }
    }

    private static float[] mean(float[][] points) {
        float[] r = new float[3];
        for (float[] p : points) {
            for (int k = 0; k < 3; k++) {
                r[k] += p[k] / points.length;
            }
        }
        return r;
    }
}
