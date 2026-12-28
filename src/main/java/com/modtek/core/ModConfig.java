package com.modtek.core;

import net.minecraftforge.common.ForgeConfigSpec;

/** Ajustes de equilibrio (arquivo modtek-server.toml de cada mundo; o servidor manda para os jogadores). */
public final class ModConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue ENERGY_COST, ENERGY_GENERATION, SPEED_PER_UPGRADE, EFFICIENCY_PER_UPGRADE, CPU_SPEED_CAP, OVERCLOCK_SPEED;
    public static final ForgeConfigSpec.IntValue DRILL_TUNNEL, BUILD_FE, BUILD_RAM, ECHO_RAM, OVERCLOCK_SECONDS, GB_PER_PROJECT, ARM_ROUTINE_RAM, BODY_MINUTES;
    public static final ForgeConfigSpec.BooleanValue QUARRY_ENABLED, SYNTHESIZER_ENABLED, RESPECT_CLAIMS, BODY_LOSS, FOOD_HEALS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Energia e velocidade das maquinas").push("maquinas");
        ENERGY_COST = b.comment("Multiplica o gasto de FE das maquinas utilitarias (broca, serra, quarry, sintetizador...)").defineInRange("custoEnergia", 1.0, 0.0, 100.0);
        ENERGY_GENERATION = b.comment("Multiplica a geracao de FE das usinas multibloco (Acelerador, Arco, Cristalizacao, Eletroquimica, Supercritica)").defineInRange("geracaoEnergia", 1.0, 0.1, 100.0);
        SPEED_PER_UPGRADE = b.comment("Velocidade extra por Modulo de Velocidade (0.5 = +50%)").defineInRange("velocidadePorModulo", 0.5, 0.0, 5.0);
        EFFICIENCY_PER_UPGRADE = b.comment("Desconto de FE por Modulo de Eficiencia (0.15 = -15%, acumulado)").defineInRange("eficienciaPorModulo", 0.15, 0.0, 0.9);
        DRILL_TUNNEL = b.comment("Comprimento do tunel da Broca, em blocos").defineInRange("tunelBroca", 16, 1, 128);
        b.pop().comment("Data-Center").push("datacenter");
        CPU_SPEED_CAP = b.comment("Velocidade extra maxima pela CPU da rede (+1% por ponto; 0.4 = +40%)").defineInRange("tetoBonusCpu", 0.4, 0.0, 10.0);
        OVERCLOCK_SPEED = b.comment("Velocidade extra durante o Overclock").defineInRange("bonusOverclock", 0.5, 0.0, 10.0);
        OVERCLOCK_SECONDS = b.comment("Duracao do Overclock, em segundos").defineInRange("duracaoOverclock", 60, 1, 3600);
        ECHO_RAM = b.comment("GB de RAM por Eco").defineInRange("ramPorEco", 16, 1, 4096);
        ARM_ROUTINE_RAM = b.comment("GB de RAM por Braco com Disco de Rotina ligado a rede").defineInRange("ramPorRotina", 16, 1, 4096);
        GB_PER_PROJECT = b.comment("GB de disco por construcao salva em Meus Projetos").defineInRange("gbPorProjeto", 250, 1, 1_000_000);
        b.pop().comment("Construcao automatica").push("construcao");
        BUILD_FE = b.comment("FE por bloco colocado").defineInRange("fePorBloco", 500, 0, 60_000);
        BUILD_RAM = b.comment("GB de RAM por construtor").defineInRange("ramPorConstrutor", 16, 1, 4096);
        b.pop().comment("Servidor").push("servidor");
        QUARRY_ENABLED = b.comment("Permite a Laser Quarry").define("laserQuarry", true);
        SYNTHESIZER_ENABLED = b.comment("Permite o Sintetizador de Materia").define("sintetizador", true);
        RESPECT_CLAIMS = b.comment("Maquinas pedem permissao aos mods de protecao de terreno antes de quebrar/colocar").define("respeitarProtecao", true);
        b.pop().comment("Transferencia de consciencia").push("corpo");
        BODY_LOSS = b.comment("O corpo humano original se perde se nao for guardado na Camara Criogenica a tempo. false = nunca se perde").define("perdaDoCorpo", true);
        FOOD_HEALS = b.comment("Comer cura na hora quem esta no corpo humano (1 de vida a cada 4 de fome)").define("comidaCura", true);
        BODY_MINUTES = b.comment("Minutos para guardar o corpo original depois da transferencia (vale para as proximas transferencias)").defineInRange("minutosDoCorpo", 15, 1, 1440);
        b.pop();
        SPEC = b.build();
    }

    /** Aplica o multiplicador de geracao de energia configurado no servidor (modtek-server.toml). */
    public static int scaleGen(float base) {
        double mult = ENERGY_GENERATION != null ? ENERGY_GENERATION.get() : 1.0;
        return Math.max(0, (int) Math.min(Integer.MAX_VALUE, Math.round(base * mult)));
    }

    private ModConfig() {}
}
