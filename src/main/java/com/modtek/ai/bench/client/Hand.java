package com.modtek.ai.bench.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * A mao do jogador na bancada. Duas partes: a PONTA da ferramenta obedece o mouse quase na hora (e nela que se trabalha), e o
 * BRACO vem atras, com peso: atrasa, inclina para onde vai, afunda ao apertar e treme com o esforco. Assim ela e precisa e
 * ainda parece viva. As contas usam o tempo real de cada quadro e passos curtos, entao a sensacao e a mesma a 30 ou 240 FPS.
 */
@OnlyIn(Dist.CLIENT)
public final class Hand {
    /** Quanto a ponta anda por segundo em direcao ao alvo (maior = mais colada no mouse). */
    private static final double FOLLOW = 80, ARM = 15, STEP = 1 / 240.0;

    /** Ponta agora e no quadro anterior, em pixels da bancada. */
    public Vec3 tip = new Vec3(8, 18, 2), before = tip;
    private Vec3 body = tip, bodyVel = Vec3.ZERO, speed = Vec3.ZERO;
    /** 0 = no alto, 1 = encostada; passa um pouco de 1 na batida. */
    private double down, downVel;
    private double roll, rollVel, shake, kick;
    private float clock;
    public boolean pressed;

    void place(Vec3 at) {
        tip = before = body = at;
        bodyVel = speed = Vec3.ZERO;
        down = downVel = roll = rollVel = shake = kick = 0;
    }

    /** @param target onde o mouse esta @param hover altura da ferramenta solta @param work esforco de agora, 0..1 */
    void update(double dt, Vec3 target, boolean press, double work) {
        before = tip;
        pressed = press;
        clock += (float) dt;
        for (double left = Math.min(dt, .1); left > 1e-6; left -= STEP) {
            double h = Math.min(STEP, left);
            Vec3 old = tip;
            tip = tip.lerp(target, 1 - Math.exp(-FOLLOW * h));
            speed = speed.lerp(tip.subtract(old).scale(1 / h), 1 - Math.exp(-18 * h));
            // o corpo do braco e uma mola com amortecimento: chega depois da ponta e assenta sem balancar demais
            bodyVel = bodyVel.add(tip.subtract(body).scale(ARM * ARM * h)).scale(Math.exp(-1.5 * ARM * h));
            body = body.add(bodyVel.scale(h));
            double goal = press ? 1 : 0, w = press ? 46 : 26;                     // desce rapido, sobe macio
            downVel = (downVel + (goal - down) * w * w * h) * Math.exp(-1.45 * w * h);
            down += downVel * h;
            double lean = Mth.clamp(speed.x * .7, -26, 26);
            rollVel = (rollVel + (lean - roll) * 150 * h) * Math.exp(-17 * h);
            roll += rollVel * h;
            shake += (work - shake) * (1 - Math.exp(-14 * h));
            kick *= Math.exp(-13 * h);
        }
    }

    /** Tranco curto: encaixe, choque, alavanca que bate no fim. */
    void bump(double force) { kick = Math.min(1.6, kick + force); }

    public double depth() { return Mth.clamp(down, -.1, 1.08); }

    /** Encostada de verdade: so conta o trabalho depois que a ponta chega. */
    public boolean touching() { return pressed && down > .72; }

    public double speed() { return speed.length(); }

    float roll() { return (float) roll; }

    /** Quanto o braco esta para tras da ponta. */
    Vec3 lag() { return body.subtract(tip).add(0, kick * .5, -kick * .7); }

    /** Tremor da ferramenta: respiracao parada, mais o esforco. Pequeno, nunca tira a ponta do lugar de trabalho. */
    Vec3 tremble() {
        double a = .018 + .05 * shake + .09 * kick, q = clock * (shake > .05 ? 44 : 2.1);
        return new Vec3(Math.sin(q * 1.13) * a, Math.sin(q * .71 + 1) * a, Math.cos(q * .93 + 2) * a);
    }
}
