package com.modtek.ai.bench.client;

import com.modtek.ai.bench.BenchStep;
import com.modtek.ai.bench.NeuralBenchBlockEntity;
import com.modtek.core.client.Fx;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** As etapas da Bancada Neural. Nenhuma pede pressa nem perde material: errar so tira nota. */
@OnlyIn(Dist.CLIENT)
final class BenchGames {
    static final int RED = 0xE83A34, ICE = 0x50CEEC, AMBER = 0xFF9C28, GOLD = 0xF2C060, ACID = 0x68D638, STEEL = 0xC4CCD6;
    static final int[] WIRE = {RED, ICE, AMBER, 0x8C5CEC, 0x60CE34};

    private BenchGames() {}

    private static double rnd() { return BenchView.RND.nextDouble(); }

    // ================================================================== parada: escolher, ou falta material
    static final class Idle extends BenchGame {
        Idle(NeuralBenchBlockEntity be) { super(be, null); }

        @Override Cam eyes() { return new Cam(new Vec3(16, 44, -27), new Vec3(16, 17.5, 5), 54); }
        @Override Cam cam() { return new Cam(new Vec3(16, 41, -35), new Vec3(16, 19.5, 6), 52); }
        @Override Plane plane() { return RISE; }
        @Override Vec3 home() { return new Vec3(16, 15.4, -.5); }
        @Override void tick(double dt, Hand h) {}
        @Override void draw(Pen p, Hand h) {}
    }

    // ================================================================== 1 e 2: seguir a linha
    /** Corte (contorno da lamina) e desenho do circuito: segurar o botao e seguir o tracado, em qualquer ordem. */
    static final class Trace extends BenchGame {
        static final double GAP = .11;
        final boolean cut;
        final double tol;
        /** Pontos do caminho; {@code link}: este ponto continua o anterior. */
        final List<Vec3> pts = new ArrayList<>();
        final List<Boolean> link = new ArrayList<>();
        final double[] born;
        final double total;
        double off, walked, miss, load, run;
        int left;

        Trace(NeuralBenchBlockEntity be, BenchStep s) {
            super(be, s);
            cut = s == BenchStep.CUT;
            tol = cut ? .46 : .38;
            Vec3 c = new Vec3(PAD.x, FACE, PAD.z);
            List<List<float[]>> lines = new ArrayList<>();
            if (cut) {
                List<float[]> oct = new ArrayList<>();
                for (int i = 0; i <= 8; i++) oct.add(new float[]{(float) Math.cos(Math.PI / 8 + i * Math.PI / 4), (float) Math.sin(Math.PI / 8 + i * Math.PI / 4)});
                lines.add(oct);
            } else lines.addAll(project.lines);
            for (var l : lines) for (int i = 1; i < l.size(); i++) {
                Vec3 a = ink(l.get(i - 1), c, cut ? 3.25 : INK), b = ink(l.get(i), c, cut ? 3.25 : INK);
                int n = Math.max(1, (int) Math.ceil(a.distanceTo(b) / GAP));
                for (int k = i == 1 ? 0 : 1; k <= n; k++) {
                    link.add(!(i == 1 && k == 0));
                    pts.add(a.lerp(b, k / (double) n));
                }
            }
            born = new double[pts.size()];
            left = pts.size();
            total = left * GAP;
        }

        @Override Cam eyes() { return new Cam(new Vec3(5, 33.5, -11), new Vec3(3.5, 15, 4.4), 42); }
        @Override Cam cam() { return cut ? new Cam(new Vec3(4.6, 29, -8), new Vec3(3.2, 16, 5.8), 40) : new Cam(new Vec3(3.6, 29, -3.4), new Vec3(3.2, 15.6, 5.6), 36); }
        @Override Plane plane() { return flat(FACE); }
        @Override Vec3 home() { return pts.get(0).add(.6, 0, -.8); }
        @Override String tool() { return cut ? "laser" : "caneta"; }
        @Override double effort() { return load * (cut ? .7 : .35); }
        @Override double gloom() { return cut ? .18 : .1; }
        @Override double progress() { return 1 - left / (double) pts.size(); }
        @Override Vec3 laser() { return cut ? BenchView.HAND.tip : null; }

        int nearest(Vec3 q) {
            int best = 0;
            double d = 1e9;
            for (int i = 0; i < pts.size(); i++) {
                double e = pts.get(i).distanceToSqr(q);
                if (e < d) {
                    d = e;
                    best = i;
                }
            }
            return best;
        }

        @Override
        Vec3 guide(Vec3 raw, Hand h) {
            Vec3 q = pts.get(nearest(raw));
            return raw.lerp(q, .5 * pull(q.distanceTo(raw), 1.15));
        }

        @Override
        void tick(double dt, Hand h) {
            run += dt;
            boolean on = h.touching() && !done();
            load += ((on ? 1 : 0) - load) * (1 - Math.exp(-20 * dt));
            BenchView.loop(cut ? "laser" : "trace", load * (cut ? .55 : .3 + .3 * Math.min(1, h.speed() / 12)), cut ? 1 : .9 + Math.min(.5, h.speed() / 40));
            if (!on) return;
            // o caminho entre dois quadros e percorrido em passinhos: mao rapida nao pula pedaco
            double len = h.before.distanceTo(h.tip);
            int n = Math.max(1, (int) Math.ceil(len / .07));
            for (int s = 1; s <= n; s++) {
                Vec3 q = h.before.lerp(h.tip, s / (double) n);
                double d = Math.sqrt(pts.get(nearest(q)).distanceToSqr(q));
                walked += len / n;
                if (d > tol) {
                    off += len / n;
                    miss = 1;
                    continue;
                }
                for (int i = 0; i < pts.size(); i++) if (born[i] == 0 && pts.get(i).distanceToSqr(q) < tol * tol) {
                    born[i] = BenchView.clock;
                    left--;
                }
            }
            miss *= Math.exp(-6 * dt);
            if (rnd() < dt * (cut ? 90 : 34)) BenchView.SPARKS.burst(h.tip, 1, cut ? 7 : 3, miss > .3 ? RED : cut ? AMBER : ICE);
            if (cut && rnd() < dt * 9) BenchView.SPARKS.smoke(h.tip, 0x6C7078);
            if (left <= Math.max(2, pts.size() * .012)) {
                for (int i = 0; i < born.length; i++) if (born[i] == 0) born[i] = BenchView.clock;
                left = 0;
                finish(100 - 125 * off / total);
                if (cut) {
                    BenchView.sound("snap", .5f, 1.3f);
                    h.bump(.4);
                }
            }
        }

        @Override
        void draw(Pen p, Hand h) {
            int guide = cut ? 0xFFB070 : project.color, first = -1;
            for (int i = 0; i < pts.size() && first < 0; i++) if (born[i] == 0) first = i;
            for (int i = 1; i < pts.size(); i++) {
                if (!link.get(i)) continue;
                boolean ok = born[i] > 0 && born[i - 1] > 0;
                if (ok) {
                    double hot = Math.exp(-(BenchView.clock - Math.max(born[i], born[i - 1])) * 1.6);       // a linha nasce acesa e esfria
                    p.line(pts.get(i - 1), pts.get(i), cut ? .13 : .2, .06, Fx.mix(cut ? 0x23262E : 0x8A93A6, cut ? AMBER : 0xE8FCFF, (float) hot), hot > .08);
                } else if (i % 3 != 0) p.line(pts.get(i - 1), pts.get(i), .1, .03, Fx.mix(0x39435C, guide, .55f), true);
            }
            if (!cut) for (var l : project.lines) for (float[] q : l) p.box(ink(q, new Vec3(PAD.x, FACE, PAD.z), INK), .34, .09, .34, 0, project.color, true);
            if (first >= 0) {                                                       // onde falta: um ponto de luz corre no sentido da linha
                int k = first + (int) (run * 26) % 24;
                if (k < pts.size() && born[k] == 0) p.glow(pts.get(k).add(0, .1, 0), .7, guide, .8);
            }
            if (load > .05) {
                if (cut) p.ray(new Vec3(h.tip.x, 24, h.tip.z), h.tip, .16, 0xFF3A28, load);
                p.glow(h.tip.add(0, .12, 0), 1.3 * load, miss > .3 ? RED : cut ? 0xFF6A30 : ICE, .9);
            }
        }
    }

    // ================================================================== 3: banho de acido
    static final class Dip extends BenchGame {
        static final double FULL = 1, OVER = 1.16;
        Vec3 at = PAD;
        boolean held;
        double etch, fall, wet, warn;

        Dip(NeuralBenchBlockEntity be) { super(be, BenchStep.ACID); }

        @Override Cam eyes() { return new Cam(new Vec3(-1.5, 38, -17), new Vec3(-3, 17.6, 5), 48); }
        @Override Vec3 focus(Hand h) { return at.lerp(h.tip, .4); }
        @Override Cam cam() { return new Cam(new Vec3(-3.2, 33, -16), new Vec3(-3.4, 18, 6), 40); }
        @Override Plane plane() { return new Plane(new Vec3(0, 15.4, 5.4), new Vec3(0, -.05, 1).normalize()); }
        @Override Vec3 home() { return new Vec3(5, 18, 5.6); }
        @Override String tool() { return "pinca"; }
        @Override double hover() { return .5; }
        @Override double effort() { return held ? .12 : 0; }
        @Override double progress() { return Math.min(1, etch); }
        @Override double meter() { return Math.min(1, etch / 1.6); }
        @Override double[] good() { return new double[]{.92 / 1.6, OVER / 1.6}; }
        @Override String tip() { return etch > OVER ? "acid_burn" : etch >= .92 ? "acid_out" : wet > .5 ? "acid_wait" : held ? "acid_in" : "acid"; }

        static boolean inside(Vec3 q) { return q.x > -12.6 && q.x < -3.4; }

        /** As paredes do tanque existem: a mao passa por cima da borda. */
        @Override
        Vec3 wall(Vec3 t, Hand h) {
            boolean deep = h.tip.y < 21.6 && inside(new Vec3(h.tip.x - 1.5, 0, 0));
            double x = Mth.clamp(t.x, -14, 16), y = Mth.clamp(t.y, 15.6, 31);
            if (held) {
                if (deep) x = Mth.clamp(x, -7.9, -5.1);                              // dentro: so sai por cima
                else if (x < 2.7 && x > -13 && y < 23.9 && (x < -8.1 || x > -4.9)) y = 23.9;
                if (x < 2.7) y = Math.max(y, 17.5);
            }
            return new Vec3(x, y, t.z);
        }

        @Override
        Vec3 guide(Vec3 q, Hand h) {
            Vec3 grip = at.add(1.5, .5, -.4);
            return held || done() ? q : q.lerp(grip, .55 * pull(apart(q, grip), .12));
        }

        @Override
        void tick(double dt, Hand h) {
            Vec3 grip = at.add(1.5, .5, -.4);
            if (!held && h.pressed && apart(h.tip, grip) < .1 && !done()) {
                held = true;
                fall = 0;
                BenchView.sound("grab", .7f, 1);
            } else if (held && !h.pressed) {
                held = false;
                if (at.x > -2.4 && etch >= .92) {
                    at = PAD;
                    BenchView.sound("snap", .5f, 1.4f);
                    h.bump(.3);
                    finish(etch <= OVER ? 100 : 100 - (etch - OVER) * 150);
                }
            }
            if (held) at = at.lerp(new Vec3(h.tip.x - 1.5, h.tip.y - .5, 6), 1 - Math.exp(-40 * dt));
            else if (!done()) {
                boolean tank = inside(at);
                Vec3 rest = tank ? new Vec3(Mth.clamp(at.x, -9.4, -6.6), 16, 6) : PAD;
                fall = Math.min(40, fall + 90 * dt);
                at = new Vec3(Mth.lerp(1 - Math.exp(-9 * dt), at.x, rest.x), Math.max(rest.y, at.y - fall * dt * (tank && at.y < 19 ? .15 : 1)), 6);
            }
            boolean under = inside(at) && at.y < 18.8;
            if (under && wet < .1) {
                BenchView.sound("grab", .4f, .6f);
                for (int i = 0; i < 14; i++) BenchView.SPARKS.add(new Vec3(at.x + (rnd() - .5) * 5, 19.4, 6 + (rnd() - .5) * 3), new Vec3((rnd() - .5) * 8, 8 + rnd() * 9, (rnd() - .5) * 8), .5, .2, 46, ACID, true);
            }
            wet += ((under ? 1 : 0) - wet) * (1 - Math.exp(-9 * dt));
            if (under && !done()) {
                etch += dt / 5 * (1 + Math.min(1, h.speed() / 14) * (held ? .7 : 0));     // mexer de leve ajuda a corroer
                if (rnd() < dt * 26) BenchView.SPARKS.add(new Vec3(at.x + (rnd() - .5) * 5, at.y + .4, 6 + (rnd() - .5) * 3), new Vec3(0, 3 + rnd() * 2, 0), .7, .14, -1, 0xD8FFB8, true);
                if (etch >= .92 && warn == 0) {
                    warn = 1;
                    BenchView.sound("done", .4f, 1.5f);
                }
                if (etch > OVER && rnd() < dt * 20) BenchView.SPARKS.smoke(new Vec3(at.x, 19.6, 6), 0x8A9A58);
            }
            BenchView.loop("fizz", wet * (.35 + .3 * Math.min(1, etch)), etch > OVER ? .8 : 1);
        }

        @Override
        void draw(Pen p, Hand h) {
            p.loose("lamina", at, 0, 0, 1, 0xFFFFFF, false);
            circuit(p, project, at.add(0, .37, 0), INK, etch > OVER ? Fx.mix(GOLD, 0x5A3A20, (float) Math.min(1, (etch - OVER) * 1.6)) : Fx.mix(0x8A93A6, GOLD, (float) Math.min(1, etch)), etch > .5);
            if (wet > .05) p.glow(at.add(0, 1, -2), 5 * wet, ACID, .45);
            if (!held && !done()) p.glow(at.add(1.5, .7, -.4), .8 + .2 * Math.sin(BenchView.clock * 5), 0xFFFFFF, .5);
        }
    }

    // ================================================================== solda (chip) e segunda metade dos nervos
    /** Pontos de solda: encostar ate brilhar e soltar. */
    static final class Joints {
        final Vec3[] at;
        final double[] heat;
        final boolean[] rang;
        double load;
        int now = -1;

        Joints(Vec3... at) {
            this.at = at;
            heat = new double[at.length];
            rang = new boolean[at.length];
        }

        Vec3 pull(Vec3 raw) {
            Vec3 best = raw;
            double d = .16;
            for (int i = 0; i < at.length; i++) {
                double e = BenchGame.apart(raw, at[i]);
                if (e < d && (heat[i] < .9 || i == now)) {
                    d = e;
                    best = at[i];
                }
            }
            return raw.lerp(best, .8 * BenchGame.pull(d, .16));
        }

        void tick(double dt, Hand h) {
            int on = -1;
            if (h.touching()) for (int i = 0; i < at.length; i++) if (BenchGame.apart(h.tip, at[i]) < .05 && (heat[i] < .9 || i == now)) on = i;
            now = on;
            load += ((on >= 0 ? 1 : 0) - load) * (1 - Math.exp(-18 * dt));
            BenchView.loop("solder", load * .55, on >= 0 && heat[on] > 1 ? 1.25 : 1);
            if (on < 0) return;
            heat[on] += dt / .7;
            if (rnd() < dt * 40) BenchView.SPARKS.burst(at[on].add(0, .3, 0), 1, 6, AMBER);
            if (rnd() < dt * 14) BenchView.SPARKS.smoke(at[on], heat[on] > 1.7 ? 0x3A3638 : 0x9AA0A8);
            if (heat[on] >= 1 && !rang[on]) {
                rang[on] = true;
                h.bump(.18);
                BenchView.sound("plug", .55f, 1.5f);
            }
        }

        int count() {
            int n = 0;
            for (double v : heat) if (v >= .9) n++;
            return n;
        }

        boolean done() { return count() == at.length && now < 0; }

        double score() {
            double s = 0;
            for (double v : heat) s += v <= 1.75 ? 100 : Math.max(35, 100 - (v - 1.75) * 80);
            return s / heat.length;
        }

        void draw(Pen p) {
            for (int i = 0; i < at.length; i++) {
                double k = Math.min(1, heat[i]);
                if (k > .02) p.box(at[i], .25 + .5 * k, .1 + .35 * k, .25 + .5 * k, .78f, i == now ? Fx.mix(0xFFB040, 0xFFFFFF, (float) Math.max(0, k * 2 - 1)) : heat[i] > 1.75 ? 0x5C5048 : STEEL, i == now);
                if (i == now) p.glow(at[i].add(0, .3, 0), 1.6 + .4 * Math.sin(BenchView.clock * 40), heat[i] >= 1 ? 0xFFFFFF : AMBER, .9);
                else if (heat[i] < .9) p.glow(at[i].add(0, .35, 0), .55 + .12 * Math.sin(BenchView.clock * 5 + i), AMBER, .55);
            }
        }
    }

    static final class Solder extends BenchGame {
        final Joints j;

        Solder(NeuralBenchBlockEntity be) {
            super(be, BenchStep.SOLDER);
            Vec3[] a = new Vec3[6];
            for (int i = 0; i < 6; i++) a[i] = new Vec3(i < 3 ? -1.3 : 7.3, 15.7, 6 + (i % 3 - 1) * 2.4);
            j = new Joints(a);
        }

        @Override Cam eyes() { return new Cam(new Vec3(4, 33, -11), new Vec3(3, 15.2, 4.8), 42); }
        @Override Cam cam() { return new Cam(new Vec3(3.4, 29, -6), new Vec3(3, 15.4, 5.6), 40); }
        @Override Plane plane() { return flat(15.7); }
        @Override Vec3 home() { return new Vec3(3, 15.7, 1.4); }
        @Override String tool() { return "ferro"; }
        @Override Vec3 guide(Vec3 raw, Hand h) { return j.pull(raw); }
        @Override double effort() { return j.load * .6; }
        @Override double progress() { return j.count() / 6.0; }
        @Override double gloom() { return .12; }

        @Override
        void tick(double dt, Hand h) {
            j.tick(dt, h);
            if (!done() && j.done()) finish(j.score());
        }

        @Override void draw(Pen p, Hand h) { j.draw(p); }
    }

    // ================================================================== 4: cristal e capsula
    static final class Brain extends BenchGame {
        /** Peca, onde se pega nela pronta, e quanto ela esta fora do lugar quando ainda esta na mesa. Primeiro os tres pedacos do cristal. */
        record Piece(String part, Vec3 grip, Vec3 rest) {}

        /** As paredes esperam de pe em volta do prato, no mesmo desenho que vao ter na capsula. */
        static final Vec3 PAD_SIDE = new Vec3(-13, -3.7, 0);
        static final List<Piece> ALL = List.of(
                new Piece("cristal_0", new Vec3(16, 21, 6), new Vec3(9, -4.35, -4.6)), new Piece("cristal_1", new Vec3(16, 23.5, 6), new Vec3(14.2, -7.85, -5.8)), new Piece("cristal_2", new Vec3(16, 26, 6), new Vec3(18, -10.85, -5.8)),
                new Piece("nucleo_fundo", new Vec3(16, 25, 11), PAD_SIDE), new Piece("nucleo_esq", new Vec3(11.6, 25, 3.5), PAD_SIDE), new Piece("nucleo_dir", new Vec3(20.4, 25, 3.5), PAD_SIDE));
        int next, drops;
        boolean held;
        /** Desvio da peca da vez em relacao ao lugar final. */
        Vec3 off;
        double land = 1;

        Brain(NeuralBenchBlockEntity be) {
            super(be, BenchStep.BRAIN);
            off = rest(0);
        }

        static Vec3 rest(int i) {
            return ALL.get(i).rest;
        }

        int placed() { return next; }

        @Override Cam eyes() { return new Cam(new Vec3(16, 42, -20), new Vec3(15.6, 19, 4), 52); }
        @Override Vec3 focus(Hand h) { return new Vec3(16, 20, 3).lerp(h.tip, .5); }
        @Override Cam cam() { return new Cam(new Vec3(15.5, 33, -21), new Vec3(15.2, 20.2, 5), 48); }
        @Override Plane plane() { return RISE; }
        @Override Vec3 home() { return new Vec3(24, 16, -.3); }
        @Override double hover() { return .4; }
        @Override double effort() { return held ? .08 : 0; }
        @Override double progress() { return next / (double) ALL.size(); }
        @Override String tip() { return next < 3 ? held ? "brain_put" : "brain" : held ? "shell_put" : "shell"; }

        @Override
        Vec3 guide(Vec3 raw, Hand h) {
            if (next >= ALL.size()) return raw;
            Vec3 goal = ALL.get(next).grip, to = held ? goal : goal.add(off);
            return raw.lerp(to, (held ? .72 : .5) * pull(apart(raw, to), held ? .16 : .13));
        }

        @Override
        void tick(double dt, Hand h) {
            land = Math.min(1, land + dt * 5);
            if (next >= ALL.size()) return;
            Vec3 grip = ALL.get(next).grip;
            if (!held && h.pressed && apart(h.tip, grip.add(off)) < .13) {
                held = true;
                BenchView.sound("grab", .7f, next < 3 ? 1 : .7f);
            } else if (held && !h.pressed) {
                held = false;
                if (apart(h.tip, grip) < .13) {
                    next++;
                    land = 0;
                    h.bump(.7);
                    BenchView.jolt(.25);
                    BenchView.sound("snap", .9f, next <= 3 ? 1.15f : .85f);
                    BenchView.SPARKS.burst(grip, 8, 6, next <= 3 ? ICE : GOLD);
                    if (next == ALL.size()) finish(100 - drops * 7);
                    else off = rest(next);
                    return;
                }
                drops++;
                BenchView.sound("grab", .5f, .6f);
            }
            Vec3 want = held ? h.tip.subtract(grip) : rest(next);
            if (held) want = want.scale(1 - pull(apart(h.tip, grip), .11));             // perto do lugar a peca se alinha sozinha
            off = off.lerp(want, 1 - Math.exp((held ? -34 : -11) * dt));
        }

        @Override
        void draw(Pen p, Hand h) {
            for (int i = 0; i < ALL.size(); i++) {
                Vec3 o = i < next ? new Vec3(0, i == next - 1 ? .5 * (1 - land) : 0, 0) : i == next ? off : rest(i);
                if (i < 3) p.crystal(i, o, i < next ? .12 : .04);
                else p.walled(ALL.get(i).part, o.x, o.y, o.z);
            }
            BenchRenderer.mind(p, project, Math.min(3, next), next <= 3 ? land : 1);
            if (done() || next >= ALL.size()) return;
            double beat = .7 + .3 * Math.sin(BenchView.clock * 5);
            Vec3 g = ALL.get(next).grip;
            if (held) p.glow(g, 3.2 * beat, 0x7CFFB0, .6);
            else p.glow(g.add(off).add(0, .4, 0), 2.2 * beat, 0xFFFFFF, .5);
        }
    }

    // ================================================================== 5: nervos
    static final class Nerves extends BenchGame {
        static final Vec3[] SOCKET = {new Vec3(12.1, 20.6, 1), new Vec3(12.1, 25.6, 1), new Vec3(16, 28.3, -.4), new Vec3(19.9, 25.6, 1), new Vec3(19.9, 20.6, 1)};      // nas duas hastes da frente e na borda da tampa
        final Integer[] spot = {0, 1, 2, 3, 4};
        final Vec3[] plug = new Vec3[5], mid = new Vec3[5], vel = new Vec3[5];
        final boolean[] in = new boolean[5];
        final Joints j = new Joints(SOCKET);
        int held = -1, wrong;

        Nerves(NeuralBenchBlockEntity be) {
            super(be, BenchStep.NERVES);
            List<Integer> l = new ArrayList<>(List.of(0, 1, 2, 3, 4));
            Collections.shuffle(l, BenchView.RND);
            l.toArray(spot);
            for (int k = 0; k < 5; k++) {
                plug[k] = rest(k);
                mid[k] = root(k).lerp(plug[k], .5);
                vel[k] = Vec3.ZERO;
            }
        }

        static Vec3 root(int k) { return new Vec3(16 + (k - 2) * 1.1, 20.75 + k % 3 * 1.9, 3.9); }

        Vec3 rest(int k) { return new Vec3(16 + (spot[k] - 2) * 3.6, 15.1, -.6); }

        int count() {
            int n = 0;
            for (boolean b : in) if (b) n++;
            return n;
        }

        boolean soldering() { return count() == 5; }

        @Override Cam eyes() { return new Cam(new Vec3(16, 38, -19), new Vec3(16, 19, 3.4), 50); }
        @Override Vec3 focus(Hand h) { return new Vec3(16, 21, 2).lerp(h.tip, .5); }
        @Override Cam cam() { return new Cam(new Vec3(16, 31.5, -18.5), new Vec3(16, 20.2, 4), 51); }
        @Override Plane plane() { return RISE; }
        @Override Vec3 home() { return new Vec3(16, 16.4, -.4); }
        @Override double hover() { return soldering() ? 1.2 : .3; }
        @Override String tool() { return soldering() ? "ferro" : ""; }
        @Override double effort() { return j.load * .6; }
        @Override double progress() { return (count() + j.count()) / 10.0; }
        @Override double gloom() { return .1; }
        @Override String tip() { return soldering() ? "nerves_solder" : held >= 0 ? "nerves_put" : "nerves"; }

        @Override
        Vec3 guide(Vec3 raw, Hand h) {
            if (soldering()) return j.pull(raw);
            Vec3 best = raw;
            double d = .12;
            for (int k = 0; k < 5; k++) {
                if (in[k]) continue;
                Vec3 q = held >= 0 ? SOCKET[k] : plug[k];
                double e = apart(raw, q);
                if (e < d) {
                    d = e;
                    best = q;
                }
            }
            return raw.lerp(best, .7 * pull(d, .12));
        }

        @Override
        void tick(double dt, Hand h) {
            if (soldering()) {
                j.tick(dt, h);
                if (!done() && j.done()) finish(j.score() - wrong * 7);
            } else if (held < 0 && h.pressed) {
                double d = .09;
                for (int k = 0; k < 5; k++) if (!in[k] && apart(h.tip, plug[k]) < d) {
                    d = apart(h.tip, plug[k]);
                    held = k;
                }
                if (held >= 0) BenchView.sound("grab", .6f, 1.2f);
            } else if (held >= 0 && !h.pressed) {
                for (int k = 0; k < 5; k++) {
                    if (in[k] || apart(h.tip, SOCKET[k]) > .07) continue;
                    if (k == held) {
                        in[k] = true;
                        h.bump(.5);
                        BenchView.sound("plug", .9f, .9f + .08f * count());
                        BenchView.SPARKS.burst(SOCKET[k], 6, 5, WIRE[k]);
                    } else {
                        wrong++;
                        h.bump(1);
                        BenchView.jolt(.35);
                        BenchView.sound("trip", .35f, 1.8f);
                        BenchView.SPARKS.burst(SOCKET[k], 20, 11, 0xBFE8FF);
                    }
                    break;
                }
                held = -1;
            }
            for (int k = 0; k < 5; k++) {
                Vec3 want = in[k] ? SOCKET[k] : k == held ? h.tip : rest(k);
                plug[k] = plug[k].lerp(want, 1 - Math.exp((k == held || in[k] ? -46 : -10) * dt));
                // o meio do fio e um peso preso nas duas pontas: ele balanca quando a mao anda
                Vec3 hang = root(k).lerp(plug[k], .5).add(0, -1.7 + .06 * root(k).distanceTo(plug[k]), -1.9);
                for (double left = dt; left > 1e-6; left -= 1 / 240.0) {
                    double s = Math.min(left, 1 / 240.0);
                    vel[k] = vel[k].add(hang.subtract(mid[k]).scale(170 * s)).scale(Math.exp(-7 * s));
                    mid[k] = mid[k].add(vel[k].scale(s));
                }
            }
        }

        @Override
        void draw(Pen p, Hand h) {
            for (int k = 0; k < 5; k++) {
                wire(p, k, mid[k], plug[k]);
                socket(p, k);
                boolean want = held == k || held < 0 && !in[k] && !soldering();
                if (want && !in[k]) p.glow(held == k ? SOCKET[k] : plug[k].add(0, .5, 0), 1.3 + .3 * Math.sin(BenchView.clock * 6 + k), WIRE[k], .7);
                for (int i = 0; i <= k && !in[k]; i++) p.box(plug[k].add((i - k / 2.0) * .42, .95, -.55), .22, .22, .1, 0, 0xFFFFFF, true);         // pontinhos: 1 a 5, para quem nao separa as cores
            }
            if (soldering()) j.draw(p);
        }

        static void socket(Pen p, int k) {
            p.box(SOCKET[k].add(0, -.65, .35), 1.3, 1.3, .5, 0, 0x2A2E38, false);
            p.box(SOCKET[k].add(0, -.4, .1), .8, .8, .3, 0, WIRE[k], true);
            for (int i = 0; i <= k; i++) p.box(SOCKET[k].add((i - k / 2.0) * .42, -1.1, .1), .22, .22, .2, 0, 0xFFFFFF, true);
        }

        static void wire(Pen p, int k, Vec3 mid, Vec3 end) {
            Vec3 a = root(k), c = mid.scale(2).subtract(a.lerp(end, .5));
            List<Vec3> pts = new ArrayList<>();
            for (int i = 0; i <= 12; i++) {
                double t = i / 12.0;
                pts.add(a.scale((1 - t) * (1 - t)).add(c.scale(2 * t * (1 - t))).add(end.scale(t * t)));
            }
            p.tube(pts, .27, WIRE[k]);
            p.box(end.add(0, -.35, 0), .75, .75, .75, 0, WIRE[k], false);
        }

        /** Pronto, visto por quem passa. */
        static void still(Pen p) {
            for (int k = 0; k < 5; k++) {
                wire(p, k, root(k).lerp(SOCKET[k], .5).add(0, -1.4, -1.9), SOCKET[k]);
                socket(p, k);
                p.box(SOCKET[k], .7, .4, .7, .78f, STEEL, false);
            }
        }
    }

    // ================================================================== 6: resfriamento
    static final class Pour extends BenchGame {
        static final double LOW = .8, HIGH = .97;
        /** Onde o frio comeca e quantos pixels ele sobe com a capsula cheia. */
        static final double FLOOR = 18.3, RISE_PX = 2.6;
        double level, flow, spill, still, close;

        Pour(NeuralBenchBlockEntity be) { super(be, BenchStep.COOL); }

        @Override Cam eyes() { return new Cam(new Vec3(16.8, 38, -18), new Vec3(16.3, 20.4, 4.5), 50); }
        @Override Vec3 focus(Hand h) { return new Vec3(16, 21, 2); }
        @Override Cam cam() { return new Cam(new Vec3(17, 31, -16), new Vec3(16.4, 21.4, 6), 44); }
        @Override Plane plane() { return new Plane(new Vec3(0, 0, 1.4), new Vec3(0, 0, 1)); }
        @Override Vec3 home() { return new Vec3(21, 24, 1.4); }
        @Override String tool() { return "garrafa"; }
        @Override double hover() { return .3; }
        @Override double effort() { return flow * .25; }
        @Override double progress() { return Math.min(1, level / LOW); }
        @Override double meter() { return Math.min(1, level / 1.15); }
        @Override double[] good() { return new double[]{LOW / 1.15, HIGH / 1.15}; }
        @Override String tip() { return level > HIGH ? "cool_over" : level >= LOW ? "cool_stop" : "cool"; }

        double level() { return level; }

        double close() { return close; }

        double flow() { return flow; }

        @Override Vec3 wall(Vec3 raw, Hand h) { return new Vec3(raw.x, Mth.clamp(raw.y, 20.4, 31), raw.z); }

        static boolean over(Vec3 q) { return Math.abs(q.x - 16) < 4.6 && q.y < 26.4; }

        @Override
        void tick(double dt, Hand h) {
            flow += ((h.pressed && !done() ? 1 : 0) - flow) * (1 - Math.exp(-(h.pressed ? 3.2 : 9) * dt));      // a garrafa vira aos poucos e fecha rapido
            BenchView.loop("pour", flow * .6, .85 + level * .5);
            if (flow > .06 && !done()) {
                if (over(h.tip)) level += flow * dt / 4.6;
                else {
                    spill += flow * dt;
                    if (rnd() < dt * 40) BenchView.SPARKS.add(h.tip, new Vec3((rnd() - .5) * 3, 0, -2 * rnd()), .7, .22, 46, ICE, true);
                }
                if (level > 1.05) {
                    spill += dt;
                    if (rnd() < dt * 60) BenchView.SPARKS.add(new Vec3(16 + (rnd() - .5) * 8, 21.2, .8), new Vec3((rnd() - .5) * 4, 2, -5 * rnd()), .8, .24, 46, ICE, true);
                }
                if (over(h.tip) && rnd() < dt * 30) BenchView.SPARKS.add(new Vec3(h.tip.x, surface() + .1, h.tip.z), new Vec3((rnd() - .5) * 5, 3 + rnd() * 3, (rnd() - .5) * 5), .3, .14, 46, 0xD8F8FF, true);
            }
            if (level >= LOW && !h.pressed) still += dt;
            else still = 0;
            if (still > .7 && !done()) {
                finish(100 - Math.max(0, level - HIGH) * 160 - spill * 18);
                BenchView.sound("snap", .9f, .7f);
                BenchView.jolt(.3);
            }
            if (done()) close = Math.min(1, close + dt * 2.6);
        }

        double surface() { return FLOOR + Math.min(1.1, level) * RISE_PX; }

        @Override
        void draw(Pen p, Hand h) {
            if (flow <= .06) return;
            Vec3 a = h.tip, b = new Vec3(a.x, over(a) ? surface() : 14.2, a.z);
            if (a.y > b.y) {
                p.box(b, .5 * flow, a.y - b.y, .5 * flow, .4f, 0x7FE4F8, true);
                p.glow(b.add(0, .3, 0), 1.6 * flow, ICE, .7);
            }
        }
    }

    // ================================================================== 7: ignicao
    static final class Ignite extends BenchGame {
        static final double LO = .7, HI = .86;
        final float[] v = new float[3];
        final boolean core;
        final double need;
        double power, hold, hot, out, seed = rnd() * 50, flash;
        int held = -1, trips;

        Ignite(NeuralBenchBlockEntity be) {
            super(be, BenchStep.IGNITE);
            core = project.chip == null;
            need = core ? 3.6 : 2;
        }

        static Vec3 base(int i) { return new Vec3(41.3 + 2.2 * i, 17, 7); }

        Vec3 knob(int i) {
            double a = Math.toRadians(Mth.lerp(v[i], -42, 42));
            return base(i).add(0, 4 * Math.cos(a), 4 * Math.sin(a));
        }

        boolean armed() { return v[0] >= 1 && v[1] >= 1; }

        @Override Cam eyes() { return core ? new Cam(new Vec3(33, 41, -23), new Vec3(30.4, 19.2, 5), 55) : new Cam(new Vec3(25, 42, -24), new Vec3(23.5, 17.5, 5), 56); }
        @Override Vec3 focus(Hand h) { return (core ? new Vec3(17, 22, 0) : new Vec3(3, 15.6, 6)).lerp(h.tip, .45); }
        @Override Cam cam() { return core ? new Cam(new Vec3(34, 35, -23), new Vec3(30.5, 20.5, 6), 53) : new Cam(new Vec3(27, 36, -22), new Vec3(25, 18.5, 6), 52); }
        @Override Plane plane() { return new Plane(new Vec3(0, 20.4, 7), new Vec3(0, 1, -.35).normalize()); }
        @Override Vec3 home() { return knob(0).add(0, .4, -1.2); }
        @Override double hover() { return .6; }
        @Override double effort() { return held >= 0 ? .25 + .6 * power : 0; }
        @Override double gloom() { return core ? .2 + .55 * Math.min(1, power) : .3 * power; }
        @Override double progress() { return Math.min(1, hold / need); }
        @Override float[] levers() { return v; }
        @Override double needle() { return power; }
        @Override double meter() { return power; }
        @Override double[] good() { return new double[]{LO, HI}; }
        @Override String tip() { return !armed() ? "ignite" : power > HI ? "ignite_high" : power < LO ? "ignite_low" : "ignite_hold"; }

        double hold() { return hold / need; }

        double flash() { return flash; }

        @Override
        Vec3 guide(Vec3 raw, Hand h) {
            if (held >= 0) return knob(held);                                      // segurando, a mao anda junto com a alavanca
            Vec3 best = raw;
            double d = .12;
            for (int i = 0; i < 3; i++) {
                double e = apart(raw, knob(i));
                if (e < d && (i < 2 ? v[i] < 1 : armed())) {
                    d = e;
                    best = knob(i);
                }
            }
            return raw.lerp(best, .7 * pull(d, .12));
        }

        /** O cursor puxa a alavanca pelo quanto ela sobe na tela. */
        void drag(double dy) {
            if (held < 0) return;
            float was = v[held];
            v[held] = (float) Mth.clamp(v[held] + dy * (held == 2 ? 1.5 : 2.6), 0, 1);
            if (held < 2 && v[held] >= 1 && was < 1) {
                BenchView.HAND.bump(1.1);
                BenchView.jolt(.5);
                BenchView.sound("lever", 1, held == 0 ? .9f : 1.05f);
                BenchView.SPARKS.burst(knob(held), 14, 9, AMBER);
                held = -1;
            }
        }

        boolean dragging() { return held >= 0; }

        @Override
        void tick(double dt, Hand h) {
            flash *= Math.exp(-5 * dt);
            if (!h.pressed) held = -1;
            else if (held < 0 && !done()) for (int i = 0; i < 3; i++) if ((i < 2 ? v[i] < 1 : armed()) && apart(h.tip, knob(i)) < .08) {
                held = i;
                BenchView.sound("grab", .6f, .8f);
                break;
            }
            for (int i = 0; i < 3; i++) if (i != held && v[i] < 1 && !done()) v[i] = (float) Math.max(0, v[i] - dt * (i == 2 ? .1 : 1.4));     // solta, ela volta
            double t = BenchView.clock + seed, surge = !armed() ? 0 : (Math.sin(t * 1.7) * .6 + Math.sin(t * 2.9 + 1) * .4) * (core ? .1 : .05);
            double want = (v[0] + v[1]) * .21 + (armed() ? v[2] * .72 : 0) + surge;
            if (done()) want = .8;
            power += (Math.max(0, want) - power) * (1 - Math.exp(-4.2 * dt));
            boolean ok = armed() && power >= LO && power <= HI;
            if (!done()) {
                if (ok) hold += dt;
                else if (armed()) {
                    hold = Math.max(0, hold - dt * .3);
                    if (v[2] > .1) out += dt;
                }
                hot = power > .97 ? hot + dt : 0;
                if (hot > .3) {                                                     // passou do ponto: desarma tudo
                    trips++;
                    v[0] = v[1] = v[2] = 0;
                    held = -1;
                    hold = hot = 0;
                    power = .1;
                    flash = 1;
                    h.bump(1.5);
                    BenchView.jolt(1.3);
                    BenchView.sound("trip", 1, 1);
                    BenchView.SPARKS.burst(core ? CORE : PAD, 60, 15, 0xBFE8FF);
                }
                if (hold >= need) {
                    flash = 1;
                    BenchView.jolt(.8);
                    BenchView.sound("lever", 1, .6f);
                    finish(100 - trips * 14 - Math.min(24, Math.max(0, out - 3) * 3));
                }
            }
            BenchView.loop("charge", done() ? 0 : Math.min(.7, power * .8), .6 + power * .7);
            if (power > .55 && rnd() < dt * 12 * power) BenchView.jolt(.05 + .12 * power);
        }

        @Override
        void draw(Pen p, Hand h) {
            if (!done()) for (int i = 0; i < 3; i++) if (i != held && (i < 2 ? v[i] < 1 : armed())) {
                p.glow(knob(i).add(0, .3, -.3), 1.4 + .3 * Math.sin(BenchView.clock * 6), i == 2 ? AMBER : RED, .65);
                if (i < 2) break;                                                  // uma de cada vez
            }
            arcs(p, core ? CORE : PAD.add(0, .6, 0), core ? 7 : 3.4, power);
            if (flash > .02) p.glow(core ? CORE.add(0, 0, -5) : PAD.add(0, 1, 0), 16 * flash, 0xDFF4FF, flash);
        }

        /** Raios em volta do que esta sendo ligado; mudam 14 vezes por segundo. */
        static void arcs(Pen p, Vec3 c, double r, double power) {
            var g = new java.util.Random((long) (BenchView.clock * 14));
            int n = (int) (power * 6);
            for (int i = 0; i < n; i++) {
                double a = g.nextDouble() * Math.PI * 2;
                Vec3 at = c.add(Math.cos(a) * r * .8, (g.nextDouble() - .5) * r, -Math.abs(Math.sin(a)) * r * .8);
                for (int k = 0; k < 4; k++) {
                    Vec3 to = at.add((g.nextDouble() - .5) * r * .55 + Math.cos(a) * .6, (g.nextDouble() - .5) * r * .5, -g.nextDouble() * r * .3);
                    p.ray(at, to, .09, 0x8FDCFF, .5 + .5 * power);
                    at = to;
                }
            }
        }
    }

    // ================================================================== 8: ela acorda
    static final class Wake extends BenchGame {
        double t, lit, flick, next = 6, close;
        Vec3 look = Vec3.ZERO;
        boolean said, touched;

        Wake(NeuralBenchBlockEntity be) { super(be, BenchStep.WAKE); }

        @Override Cam eyes() { return new Cam(new Vec3(16, t < 2.2 ? 33 : 30.5, t < 2.2 ? -21 : -18.5), new Vec3(16, 21.8, 3), 46); }
        @Override Vec3 focus(Hand h) { return new Vec3(16, 23, -3); }
        @Override Cam cam() { return new Cam(new Vec3(16, 25.5, t < 2.2 ? -21 : -18), new Vec3(16, 22.6, 6), 46); }
        @Override Plane plane() { return new Plane(new Vec3(0, 0, -5), new Vec3(0, 0, 1)); }
        @Override Vec3 home() { return new Vec3(23, 17.6, -5); }
        @Override double hover() { return .2; }
        @Override double gloom() { return touched ? .45 : .82; }
        @Override double progress() { return touched ? 1 : Math.min(.9, t / 6); }
        @Override String tip() { return t < 5.6 ? "wake_wait" : "wake"; }

        /** Quantas letras da fala ja apareceram; -1 antes dela falar. */
        int letters() { return t < 3 ? -1 : (int) ((t - 3) * 17); }

        /** Quanto o cristal esta aceso: uma faisca, depois inteiro, com piscadas. */
        double light() { return Math.min(1, lit * (1 - .7 * flick) + (touched ? .15 : 0)); }

        Vec3 look() { return look; }

        double near() { return close; }

        @Override
        void tick(double dt, Hand h) {
            t += dt;
            if (!said && t > .9) {
                said = true;
                BenchView.sound("wake", 1, 1);
            }
            double open = t < 1.4 ? 0 : t < 2.3 ? .16 : 1;                             // uma faisca primeiro
            lit += (open - lit) * (1 - Math.exp((t < 2.3 ? -3 : -13) * dt));
            next -= dt;
            if (next < 0) next = 2.5 + rnd() * 4;
            flick = next < .13 && !touched ? 1 : flick * Math.exp(-16 * dt);
            Vec3 d = h.tip.subtract(CORE.add(0, 0, -7));
            double far = Math.hypot(d.x, d.y);
            close = pull(far, 10);
            Vec3 want = t < 2.6 ? Vec3.ZERO : new Vec3(d.x, d.y, 0).scale(1 / Math.max(1, far) * Math.min(1, far / 7) * 1.05);
            look = look.lerp(want, 1 - Math.exp(-(t % 1.7 < .5 ? 22 : 5) * dt));          // o brilho segue a mao aos saltos: tem alguem ali dentro
            if (t > 5.6 && !touched && h.pressed && far < 4.2) {
                touched = true;
                h.bump(.5);
                BenchView.jolt(.4);
                BenchView.sound("wake", .8f, 1.5f);
                finish(100);
            }
        }

        @Override
        void draw(Pen p, Hand h) {
            if (t > 5.6 && !touched) p.glow(CORE.add(0, 0, -8), 4 + Math.sin(BenchView.clock * 3), 0xB87AFF, .3);
            if (touched) Ignite.arcs(p, CORE, 7, .5);
        }
    }
}
