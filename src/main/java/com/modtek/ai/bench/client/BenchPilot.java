package com.modtek.ai.bench.client;

import com.modtek.ModTek;
import com.modtek.ai.bench.BenchProject;
import com.modtek.ai.bench.BenchStep;
import com.modtek.ai.bench.NeuralBenchBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** So no modo foto (fica fora do jar): move o cursor como uma pessoa, etapa por etapa, e tira uma foto de cada uma. */
public final class BenchPilot {
    public static volatile String snap;
    private static NeuralBenchBlockEntity be;
    private static BenchProject want;
    private static BenchGame seen;
    private static Vec3 aim;
    private static double t, wait, idle, total;
    private static int k, frames;
    private static boolean started, over;
    /** Mao desajeitada: treme mais e solta atrasado. */
    public static boolean clumsy;
    private static final Set<String> SHOT = new HashSet<>();

    private BenchPilot() {}

    public static void begin(NeuralBenchBlockEntity b, BenchProject p) {
        be = b;
        want = p;
        seen = null;
        started = over = false;
        idle = total = frames = 0;
        SHOT.clear();
        BenchScreen.open(b);
        BenchView.pilot = BenchPilot::fly;
    }

    public static boolean finished() { return over; }

    /** Comeca direto numa etapa e para na foto dela (o servidor ja pos o trabalho nesse ponto). */
    public static void only(NeuralBenchBlockEntity b) {
        begin(b, b.project());
        started = quick = true;
    }

    private static boolean quick;

    public static void end() {
        BenchView.pilot = null;
        quick = false;
    }

    private static void shot(String n) {
        if (quick && !n.contains("a_") && !n.contains("9_tocou")) over = !n.startsWith("9_") && !n.startsWith("9z") && !(want == BenchProject.SENTINEL && n.startsWith("8_"));
        if (SHOT.add(n)) snap = "bancada_" + want.name().toLowerCase(java.util.Locale.ROOT) + "_" + n;
    }

    /** Leva a mira ate o ponto a uma velocidade de gente; verdadeiro quando chegou. */
    private static boolean go(Vec3 to, double speed, double dt) {
        double d = aim.distanceTo(to), s = speed * dt;
        aim = d <= s ? to : aim.lerp(to, s / d);
        double w = clumsy ? .5 : .07;                                                             // mao de gente treme
        BenchView.point(aim.add(Math.sin(t * 9) * w, Math.sin(t * 7.3) * w * .5, Math.cos(t * 8.1) * w));
        return d <= Math.max(s, .12);
    }

    private static void fly(double dt) {
        BenchGame g = BenchView.game();
        t += dt;
        total += dt;
        frames++;
        if (over || g == null) return;
        if (be.project() == null) {
            idle += dt;
            if (started && idle > 2.4) shot("9z_pronto");
            if (started && idle > 3) {
                over = true;
                ModTek.LOGGER.info("[BANCADA] {} pronto em {} s, qualidade {}, {} quadros/s", want, Math.round(total), be.lastQuality(), Math.round(frames / total));
            } else if (!started && idle > 2) {
                shot("escolher");
                if (idle > 2.3) {
                    started = true;
                    BenchView.send(NeuralBenchBlockEntity.START, want.ordinal());
                    idle = 0;
                }
            }
            return;
        }
        idle = 0;
        if (g.step == null) return;
        if (g != seen) {
            seen = g;
            aim = g.home();
            wait = 1.1;
            k = 0;
            BenchView.press(false);
            return;
        }
        if ((wait -= dt) > 0) return;
        if (g.done()) {
            if (SHOT.add("nota" + g.step)) ModTek.LOGGER.info("[BANCADA] {} nota {}", g.step, g.score());
            if (g.step == BenchStep.WAKE) shot("9_tocou");
            return;
        }
        String n = (g.step.ordinal() + 1) + "_" + g.step.name().toLowerCase(java.util.Locale.ROOT);
        if (g.progress() > .55) shot(n);
        if (g instanceof BenchGames.Trace s) {
            if (k >= s.pts.size()) {
                k = 0;
                while (k < s.pts.size() - 1 && s.born[k] > 0) k++;
            }
            boolean jump = k == 0 || !s.link.get(k);
            if (jump && aim.distanceTo(s.pts.get(k)) > .15) {
                BenchView.press(false);
                go(s.pts.get(k), 14, dt);
                return;
            }
            if (jump && !BenchView.HAND.pressed) {
                BenchView.press(true);
                wait = .15;
                return;
            }
            BenchView.press(true);
            if (go(s.pts.get(k), 9, dt)) k++;
        } else if (g instanceof BenchGames.Dip d) {
            Vec3 grip = d.at.add(1.5, .5, -.4);
            switch (k) {
                case 0 -> { if (go(grip, 14, dt)) next(true, .25); }
                case 1 -> { if (go(new Vec3(4.5, 26, 5.6), 16, dt)) next(true, 0); }
                case 2 -> { if (go(new Vec3(-6.5, 26, 5.6), 16, dt)) next(true, 0); }
                case 3 -> { if (go(new Vec3(-6.5, 17.8, 5.6), 12, dt)) next(true, 0); }
                case 4 -> {
                    go(new Vec3(-6.5 + Math.sin(t * 3), 18, 5.6), 8, dt);
                    if (d.etch > .5) shot(n);
                    if (d.etch > (clumsy ? 1.35 : .95)) next(true, 0);
                }
                case 5 -> { if (go(new Vec3(-6.5, 26, 5.6), 18, dt)) next(true, 0); }
                case 6 -> { if (go(new Vec3(4.5, 26, 5.6), 18, dt)) next(true, 0); }
                case 7 -> { if (go(new Vec3(4.5, 16, 5.6), 14, dt)) next(false, 1); }
                default -> k = 0;
            }
        } else if (g instanceof BenchGames.Solder s) joints(s.j, dt);
        else if (g instanceof BenchGames.Nerves v) {
            if (v.count() < 5) {
                int i = 0;
                while (v.in[i]) i++;
                if (v.held < 0) {
                    BenchView.press(false);
                    if (go(v.plug[i], 16, dt)) next(true, .2);
                } else {
                    if (v.count() == 2) shot("6a_fios");
                    if (go(BenchGames.Nerves.SOCKET[v.held], 14, dt)) next(false, .3);
                }
            } else joints(v.j, dt);
        } else if (g instanceof BenchGames.Brain b) {
            if (b.next >= 6) return;
            Vec3 grip = BenchGames.Brain.ALL.get(b.next).grip();
            if (!b.held) {
                BenchView.press(false);
                if (go(grip.add(b.off), 18, dt)) next(true, .25);
            } else {
                if (b.next == 1 && aim.distanceTo(grip) < 7) shot("5a_placa");
                if (go(grip, 15, dt)) next(false, .4);
            }
        } else if (g instanceof BenchGames.Pour w) {
            if (go(new Vec3(16, 25, 1.4), 14, dt)) BenchView.press(w.level < .85);
        } else if (g instanceof BenchGames.Ignite i) {
            int l = i.v[0] < 1 ? 0 : i.v[1] < 1 ? 1 : 2;
            if (!i.dragging()) {
                BenchView.press(false);
                if (go(i.knob(l), 20, dt)) next(true, .2);
            } else {
                double up = l < 2 ? 1.1 * dt : (.78 - i.power) * 1.2 * dt;
                i.drag(up);
            }
            if (i.v[0] >= 1 && i.v[1] < 1) shot("7a_alavanca");
        } else if (g instanceof BenchGames.Wake w) {
            if (w.t > 2 && w.t < 2.3) shot("8a_fresta");
            if (w.t < 5.8) go(new Vec3(16 + Math.cos(w.t * 1.5) * 9, 23 + Math.sin(w.t * 1.5) * 4, -5), 14, dt);
            else if (go(BenchGame.CORE.add(1, -.5, -11), 12, dt)) BenchView.press(true);
            if (w.t > 4.8) shot(n);
        }
    }

    private static void joints(BenchGames.Joints j, double dt) {
        int i = 0;
        while (i < j.at.length && j.heat[i] >= (clumsy ? 2.1 : 1.1)) i++;
        if (i == j.at.length || j.now >= 0 && j.now != i) {
            BenchView.press(false);
            return;
        }
        if (go(j.at[i], 14, dt)) BenchView.press(true);
        else if (j.now < 0) BenchView.press(false);
    }

    private static void next(boolean press, double pause) {
        BenchView.press(press);
        wait = pause;
        k++;
    }
}
