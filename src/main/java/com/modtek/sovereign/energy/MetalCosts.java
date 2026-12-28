package com.modtek.sovereign.energy;

/**
 * Quanto cada coisa tira da reserva de metal líquido (de {@link MetalReserve#MAX} = 1000), numa armadura de
 * ferro; a pureza de cada liga multiplica isso ({@link ForgedMetal#thirst}). Tudo o que a armadura faz sai daqui;
 * para deixar o jogo mais leve ou mais pesado, é só mexer em {@link #SCALE}.
 */
public final class MetalCosts {
    /** Multiplica todos os custos abaixo: 0,4 = gasta 40% do valor de tabela. */
    public static final float SCALE = 0.4F;

    // ---------- Voo (a cada meio segundo) ----------
    /** Voando normalmente a reserva cheia dura cerca de 14 minutos. */
    public static final float FLIGHT = 1.5F;
    /** No turbo, uns 4 minutos e meio. */
    public static final float TURBO = 4.5F;
    /** Decolagem, esquiva e pouso de impacto. */
    public static final float MANEUVER = 12.0F;

    // ---------- Armas ----------
    /** Montar uma arma no braço. */
    public static final float FORM_WEAPON = 15.0F;
    /** Por bala da minigun (dez por segundo). */
    public static final float BULLET = 2.2F;
    public static final float BEAM = 110.0F;
    public static final float LANCE_VOLLEY = 90.0F;
    public static final float MISSILE_VOLLEY = 130.0F;

    // ---------- Guerreiro ----------
    public static final float BLADE = 6.0F;
    public static final float CLAW = 2.5F;
    public static final float HAMMER = 45.0F;
    public static final float WHIP = 20.0F;

    // ---------- Drone ----------
    /** Soltar o drone. */
    public static final float SENTINEL_LAUNCH = 60.0F;
    /** Mantê-lo no ar, a cada meio segundo. */
    public static final float SENTINEL_UPKEEP = 0.5F;

    // ---------- ARGOS ----------
    /** Fuga de emergência com a vida no fim. */
    public static final float EMERGENCY = 60.0F;

    // ---------- Regeneração ----------
    /** Por ponto de durabilidade recuperado em qualquer peça. */
    public static final float PER_DURABILITY = 0.5F;
    /** Pontos que cada peça recupera a cada meio segundo. */
    public static final int DURABILITY_STEP = 4;
    /** Fechar todos os buracos de uma colisão, pago aos poucos enquanto fecham. */
    public static final float CLOSE_HOLES = 100.0F;
    /** O metal que se espalha na hora da colisão. */
    public static final float CRASH = 60.0F;

    // ---------- Proteções ----------
    /** Onda de sobrecarga. */
    public static final float OVERLOAD = 150.0F;
    /** Corações de metal quando a vida cai abaixo de seis. */
    public static final float METAL_HEARTS = 120.0F;
    /** Apagar o fogo, por tick em chamas (na lava são 4 por segundo). */
    public static final float EXTINGUISH = 0.5F;
    /** Amortecer uma queda, por bloco além dos três primeiros. */
    public static final float FALL_PER_BLOCK = 2.0F;
    public static final float FALL_LIMIT = 60.0F;
    /** Bloquear um golpe pelas costas com o manto. */
    public static final float BACK_BLOCK = 5.0F;
    /** Remontar a armadura escondida pela tecla B. */
    public static final float REASSEMBLE = 15.0F;

    private MetalCosts() {
    }
}
