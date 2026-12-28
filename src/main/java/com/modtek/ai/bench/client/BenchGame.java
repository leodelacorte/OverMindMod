package com.modtek.ai.bench.client;

import com.modtek.ai.bench.BenchProject;
import com.modtek.ai.bench.BenchStep;
import com.modtek.ai.bench.NeuralBenchBlockEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/** Uma etapa jogada com a mao. Tudo em pixels da bancada (ver tools/bancada_neural/gerar_bancada_neural.py). */
@OnlyIn(Dist.CLIENT)
abstract class BenchGame {
    record Cam(Vec3 at, Vec3 look, double fov) {}

    record Plane(Vec3 at, Vec3 normal) {}

    /** Centro do prato da lamina (topo) e do Nucleo. */
    static final Vec3 PAD = new Vec3(3, 15, 6), CORE = new Vec3(16, 23, 6);
    static final double FACE = 15.36, INK = 2.55;
    /** Plano inclinado que vai da mesa ate a boca do Nucleo: subir o mouse leva a mao para cima e para dentro. */
    static final Plane RISE = new Plane(new Vec3(16, 15.4, -.5), new Vec3(0, -4.5, 13).normalize());

    final BenchStep step;
    final BenchProject project;
    final NeuralBenchBlockEntity be;
    boolean fresh, sent;
    private boolean done;
    private double after;
    private int score = 100;

    BenchGame(NeuralBenchBlockEntity be, @Nullable BenchStep step) {
        this.be = be;
        this.step = step;
        this.project = be.project();
    }

    static BenchGame of(NeuralBenchBlockEntity be, @Nullable BenchStep s) {
        if (s == null || be.project() == null) return new BenchGames.Idle(be);
        return switch (s) {
            case CUT, DRAW -> new BenchGames.Trace(be, s);
            case ACID -> new BenchGames.Dip(be);
            case SOLDER -> new BenchGames.Solder(be);
            case BRAIN -> new BenchGames.Brain(be);
            case NERVES -> new BenchGames.Nerves(be);
            case COOL -> new BenchGames.Pour(be);
            case IGNITE -> new BenchGames.Ignite(be);
            case WAKE -> new BenchGames.Wake(be);
        };
    }

    abstract Cam cam();

    /** A mesma etapa vista pelos olhos de quem esta em pe na bancada, olhando para baixo. */
    abstract Cam eyes();

    /** Onde a camera foca e a luz bate. */
    Vec3 focus(Hand h) { return h.tip; }

    abstract Plane plane();

    /** Onde a mao comeca. */
    abstract Vec3 home();

    abstract void tick(double dt, Hand h);

    abstract void draw(Pen p, Hand h);

    /** Ferramenta na mao: laser, caneta, ferro, pinca, garrafa; "" = mao vazia. */
    String tool() { return ""; }

    /** Limite duro (parede, tampo): o cursor para junto, entao voltar responde na hora. */
    Vec3 wall(Vec3 raw, Hand h) { return raw; }

    /** Ajuda leve de mira: puxa para o alvo, nunca trava nele. */
    Vec3 guide(Vec3 raw, Hand h) { return raw; }

    /** Altura da ferramenta solta, em pixels. */
    double hover() { return 1.3; }

    double effort() { return 0; }

    double gloom() { return 0; }

    double progress() { return 0; }

    /** Final da chave da dica de agora: gui.modtek.bench.tip.*. */
    String tip() { return step == null ? "idle" : step.name().toLowerCase(java.util.Locale.ROOT); }

    /** Para onde a cabeca do laser vai (x, z), ou null = estacionada. */
    @Nullable
    Vec3 laser() { return null; }

    float[] levers() { return new float[]{0, 0, 0}; }

    double needle() { return 0; }

    /** 0..1: medidor grande na tela (forca, nivel); -1 = nenhum. {lo, hi} = faixa boa. */
    double meter() { return -1; }

    double[] good() { return new double[]{0, 1}; }

    boolean done() { return done; }

    int score() { return score; }

    void finish(double s) {
        if (done) return;
        done = true;
        score = (int) Math.round(Mth.clamp(s, 0, 100));
        BenchView.sound("done", .6f, score >= 88 ? 1.12f : 1f);
    }

    /** Tempo parado no resultado antes de avisar o servidor. Se ele nao responder em 1 s, manda de novo. */
    boolean settle(double dt) { return (after += dt) > (Cine.ready() ? step == BenchStep.WAKE ? 3 : 1.5 : .75); }

    boolean retry(double dt) {
        after += dt;
        if (after < 4.5) return false;
        after = 3.3;
        return true;
    }

    // ------------------------------------------------------------------ contas
    /** Distancia entre dois pontos como a camera ve, em alturas de tela (0,1 = um decimo da tela). */
    static double apart(Vec3 a, Vec3 b) {
        Vec3 p = seen(a), q = seen(b);
        return Math.hypot(p.x - q.x, p.y - q.y);
    }

    private static Vec3 seen(Vec3 a) {
        Vec3 d = a.subtract(BenchView.cam());
        double z = Math.max(.1, d.dot(BenchView.camForward()));
        return new Vec3(d.dot(BenchView.camRight()) / z, d.dot(BenchView.camUp()) / z, 0);
    }

    /** Puxao do ima: 1 em cima do alvo, 0 fora do alcance, curva macia. */
    static double pull(double dist, double reach) {
        double k = Mth.clamp(1 - dist / reach, 0, 1);
        return k * k * (3 - 2 * k);
    }

    static Plane flat(double y) { return new Plane(new Vec3(0, y, 0), new Vec3(0, 1, 0)); }

    static Vec3 ink(float[] q, Vec3 center, double size) { return new Vec3(center.x + q[0] * size, center.y, center.z + q[1] * size); }

    /** O circuito inteiro numa cor. */
    static void circuit(Pen p, BenchProject pr, Vec3 c, double size, int rgb, boolean lit) {
        for (var l : pr.lines) {
            for (int i = 1; i < l.size(); i++) p.line(ink(l.get(i - 1), c, size), ink(l.get(i), c, size), .16 * size / INK, .07, rgb, lit);
            for (float[] q : l) p.box(ink(q, c, size), .36 * size / INK, .1, .36 * size / INK, 0, rgb, lit);
        }
    }
}
