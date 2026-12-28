package com.modtek.core;

import net.minecraftforge.common.ForgeConfigSpec;

/** Ajustes de cada jogador (arquivo modtek-client.toml): so visual, nao muda o jogo. */
public final class ModClientConfig {
    public enum Particles { TUDO, POUCO, NADA }
    public enum FxQuality { ALTO, MEDIO, BAIXO }

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<Particles> PARTICLES;
    public static final ForgeConfigSpec.EnumValue<FxQuality> FX_QUALITY;

    public static final ForgeConfigSpec.BooleanValue SURGERY_SCENES, LINKS, BODY_HUD, GOAL_HUD, NEED_ICONS;

    public static final ForgeConfigSpec.DoubleValue BENCH_HAND;
    public static final ForgeConfigSpec.BooleanValue BENCH_CINEMA;
    public static final ForgeConfigSpec.BooleanValue WORLD_LIGHT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Visual").push("visual");
        PARTICLES = b.comment("Particulas das maquinas do OverMind: TUDO, POUCO (1 em cada 3) ou NADA. Ajuda o FPS em fabricas grandes.")
                .defineEnum("particulas", Particles.TUDO);
        FX_QUALITY = b.comment("Qualidade dos efeitos 3D (feixes, aneis, halos): ALTO, MEDIO (-50% vertices) ou BAIXO (-70% vertices para PCs fracos).")
                .defineEnum("qualidadeEfeitos", FxQuality.ALTO);
        SURGERY_SCENES = b.comment("Cenas com camera nas cirurgias e nas trocas de corpo. false = ver tudo pelos proprios olhos.").define("cenasDeCirurgia", true);
        LINKS = b.comment("Cabos que aparecem sozinhos entre blocos que trabalham juntos (teclado e monitor, racks, nobreak...).").define("cabosEntreBlocos", true);
        BODY_HUD = b.comment("Visor do corpo robotico: partida do sistema, radar, nucleo e modulos no canto da tela.").define("visorDoCorpo", true);
        GOAL_HUD = b.comment("Objetivo do Diario no canto da tela (a tecla K liga e desliga).").define("objetivoNaTela", true);
        NEED_ICONS = b.comment("Icone do que falta em cima das maquinas paradas.").define("iconesNasMaquinas", true);
        BENCH_CINEMA = b.comment("Cena de cinema na Bancada Neural (sombras, foco e luz de verdade). false = desenho comum, para PCs fracos.").define("cenaDeCinema", true);
        WORLD_LIGHT = b.comment("Luz de cinema no mundo inteiro: sombra de contato nos cantos e brilho em volta das luzes. Desliga sozinha com o Oculus (shaders). false = PCs fracos.").define("luzDeCinemaNoMundo", true);
        BENCH_HAND = b.comment("Velocidade da mao na Bancada Neural (a roda do mouse muda durante o trabalho).").defineInRange("maoDaBancada", 1.0, .3, 3.0);
        b.pop();
        SPEC = b.build();
    }

    private ModClientConfig() {}

    /** Fracao de particulas que aparecem (1, 1/3 ou 0). */
    public static float particleChance() {
        try {
            return switch (PARTICLES.get()) {
                case TUDO -> 1f;
                case POUCO -> 0.34f;
                case NADA -> 0f;
            };
        } catch (IllegalStateException notLoaded) {
            return 1f;
        }
    }

    public static boolean cinema() {
        try {
            return BENCH_CINEMA.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    public static float benchHand() {
        try {
            return BENCH_HAND.get().floatValue();
        } catch (IllegalStateException notLoaded) {
            return 1f;
        }
    }

    public static void benchHand(float v) { BENCH_HAND.set((double) v); }

    public static boolean links() {
        try {
            return LINKS.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    public static boolean worldLight() {
        try {
            return WORLD_LIGHT.get();
        } catch (IllegalStateException notLoaded) {
            return false;
        }
    }

    /** Nivel de detalhe dos efeitos 3D (2 = ALTO, 1 = MEDIO, 0 = BAIXO). */
    public static int fxLevel() {
        try {
            return switch (FX_QUALITY.get()) {
                case ALTO -> 2;
                case MEDIO -> 1;
                case BAIXO -> 0;
            };
        } catch (IllegalStateException notLoaded) {
            return 2;
        }
    }
}
