package com.modtek.hardware.client;

import java.util.Random;

import com.modtek.hardware.HwStep;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** Um minijogo em cima da mesa. O mouse chega como o ponto (u, v) que ele toca, um pixel acima do tampo. */
abstract class HwGame {
    static final float T = HwPaint.TOP;
    final Random rnd = new Random();
    double time;
    /** -1 enquanto joga; 0..100 quando acaba. */
    int score = -1;
    /** Onde a mao esta agora. */
    double u, v;
    boolean down;

    static HwGame of(HwStep s) {
        return switch (s) {
            case LITHO -> new Litho();
            case SOLDER -> new Solder();
            case TRACE -> new Trace();
            case SCREW -> new Screw();
            case BOOT -> new Boot();
        };
    }

    void tick(double dt) { time += dt; }

    abstract void draw(HwPaint g);

    void click() {}

    void release() {}

    static void sound(SoundEvent s, float pitch) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, .4f)); }

    static void chime(boolean good) { sound(good ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.UI_BUTTON_CLICK.value(), good ? 1.6f : .7f); }

    /** O tapete antiestatico com a placa de trabalho. */
    static void mat(HwPaint g) {
        g.box(-12, T, -8, 12, T + .2, 6, 0x22303C);
        for (int s = -1; s <= 1; s += 2) g.box(s * 11.7 - .15, T + .2, -7.7, s * 11.7 + .15, T + .24, 5.7, 0x35D6F0);
    }

    /** Ponteira isolada seguindo a mao. */
    void probe(HwPaint g) {
        double h = T + (down ? 1 : 2);
        g.tilt(u, h, v, -30, () -> {
            g.at(u, h, v, .25, 1.4, .25, 0xD8DEE8);
            g.at(u, h + 1.4, v, .8, 4, .8, 0x2850C8);
            g.at(u, h + 5.4, v, 1, 1, 1, 0x1A1D26);
        });
        g.light(u, T + .25, v, .7, .05, .7, 0x80E8FF);
    }

    /** Gravar camadas: a mascara passeia sobre o chip; clique quando ela estiver em cima da marca. */
    static final class Litho extends HwGame {
        private static final int LAYERS = 4;
        private static final int[] COLORS = {0x35D6F0, 0x60E060, 0xFFC830, 0xFF60A0};
        private final double[][] done = new double[LAYERS][];
        private int count, sum;
        private double flash;

        private double maskU() { return Math.sin(time * (1.5 + count * .35)) * 7; }
        private double maskV() { return Math.sin(time * (2.3 + count * .4) + 1) * 3.4 - 1; }

        @Override
        void tick(double dt) {
            super.tick(dt);
            flash -= dt;
        }

        @Override
        void draw(HwPaint g) {
            mat(g);
            g.at(0, T + .2, -1, 9, .8, 9, 0x3A4152);
            g.at(0, T + 1, -1, 8, .15, 8, 0x14324A);
            for (int i = 0; i < count; i++) frame(g, done[i][0], done[i][1], T + 1.2 + i * .06, COLORS[i], true);
            frame(g, 0, -1, T + 1.18, 0xE8F0F8, false);
            if (score < 0) {
                double a = maskU(), b = maskV(), h = T + 4 - Math.max(0, flash) * 14;
                frame(g, a, b, h, COLORS[count], true);
                g.at(a, h - .15, b, 5.6, .1, .2, 0x88A0C0);
                g.at(a, h - .15, b, .2, .1, 5.6, 0x88A0C0);
                for (int s = -1; s <= 1; s += 2) g.at(a + s * 3.6, h, b, 1.4, .5, .8, 0x7C879A);   // os bracos que seguram a mascara
                g.light(a, T + 1.25, b, .5, .05, .5, 0xFFC040);                                    // a mira no chip
            }
            // lampada UV
            g.at(0, T + 9, -1, 4, 1.2, 4, 0x1A1D26);
            g.light(0, T + 8.8, -1, 3, .2, 3, flash > 0 ? 0xD0A0FF : 0x502878);
            if (flash > 0) g.light(0, T + 1.3, -1, 1.2, 7.4, 1.2, 0xC890FF);
        }

        private static void frame(HwPaint g, double a, double b, double h, int rgb, boolean lit) {
            for (int s = -1; s <= 1; s += 2) {
                if (lit) {
                    g.light(a, h, b + s * 2.8, 6, .25, .4, rgb);
                    g.light(a + s * 2.8, h, b, .4, .25, 6, rgb);
                } else {
                    g.at(a, h, b + s * 2.8, 6, .1, .2, rgb);
                    g.at(a + s * 2.8, h, b, .2, .1, 6, rgb);
                }
            }
        }

        @Override
        void click() {
            if (score >= 0 || flash > 0) return;
            double a = maskU(), b = maskV(), off = Math.hypot(a, b + 1);
            done[count++] = new double[]{a, b};
            sum += (int) Mth.clamp(100 - Math.max(0, off - .4) * 30, 0, 100);
            flash = .2;
            chime(off < 1);
            HwView.burst(ParticleTypes.ELECTRIC_SPARK, a, T + 2, b, off < 1 ? 14 : 4, .15);
            if (count == LAYERS) score = sum / LAYERS;
        }
    }

    /** Soldar: segure sobre o ponto para esquentar e solte na faixa verde; passou demais, queima. */
    static final class Solder extends HwGame {
        private static final int PADS = 6;
        private final int[] got = {-1, -1, -1, -1, -1, -1};
        private int hot = -1;
        private double heat, puff;

        private static double pu(int i) { return (i % 3 - 1) * 6; }
        private static double pv(int i) { return i < 3 ? 1.6 : -4; }

        @Override
        void tick(double dt) {
            super.tick(dt);
            if (hot < 0) return;
            heat += dt * .85;
            puff -= dt;
            if (puff < 0) {
                puff = .12;
                HwView.burst(heat > .82 ? ParticleTypes.SMOKE : ParticleTypes.WHITE_ASH, pu(hot), T + 2, pv(hot), 2, .02);
                if (heat > .82) HwView.burst(ParticleTypes.FLAME, pu(hot), T + 1.6, pv(hot), 1, .01);
            }
            if (heat > 1.15) end();
        }

        @Override
        void draw(HwPaint g) {
            mat(g);
            g.at(0, T + .2, -1.2, 19, .5, 10, 0x1C5046);
            for (int i = 0; i < PADS; i++) {
                double a = pu(i), b = pv(i);
                g.at(a - 2, T + .7, b, 3, .1, .35, 0xD0A040);
                g.at(a, T + .7, b, 2, .2, 2, 0xC88A40);
                for (int s = -1; s <= 1; s += 2) g.at(a + s * 1.5, T + .7, b, .7, .8, 1.3, 0x1A1D26);
                double size = got[i] >= 0 ? 1 : i == hot ? Math.min(1, heat / .7) : 0;
                if (size <= 0) continue;
                int c = got[i] < 0 ? 0xFFF0D0 : got[i] >= 80 ? 0xE8F0F8 : got[i] >= 40 ? 0x8A94A4 : 0x3A2818;
                g.at(a, T + .9, b, 1.5 * size, .5 * size, 1.5 * size, c);
                g.at(a, T + .9 + .5 * size, b, .8 * size, .4 * size, .8 * size, c);
            }
            if (hot >= 0) {                                                             // a barra de calor em pe, acima do ponto
                double a = pu(hot), b = pv(hot) + 1.6, k = Math.min(1, heat / 1.15);
                boolean good = heat >= .62 && heat <= .82;
                g.at(a, T + 4.4, b, 6.4, 1.2, .3, 0x101218);
                g.light(a - 3 + 6 * (.72 / 1.15), T + 4.6, b - .2, 6 * .2 / 1.15, .8, .2, 0x2E7A2A);
                g.light(a - 3 + 3 * k, T + 4.8, b - .4, 6 * k, .4, .2, good ? 0x8CFF70 : heat > .82 ? 0xFF4040 : 0xFFB040);
            }
            double h = T + (down ? 1 : 2.6);                                            // o ferro de solda
            g.tilt(u, h, v, -38, () -> {
                g.light(u, h, v, .35, 1.2, .35, hot >= 0 ? 0xFF9030 : 0xD0D6E0);
                g.at(u, h + 1.2, v, .6, 1.6, .6, 0xC8D0DC);
                g.at(u, h + 2.8, v, 1.4, .5, 1.4, 0x7C879A);
                g.at(u, h + 3.3, v, 1.2, 4.2, 1.2, 0xF08A1C);
                g.at(u, h + 7.5, v, .5, 2, .5, 0x1A1D26);
            });
            g.at(10, T + .2, 4, 2.6, 1.4, 2.6, 0xD8B048);                               // esponja no suporte
            g.at(10, T + 1.6, 4, 2.2, .4, 2.2, 0xE8E060);
        }

        @Override
        void click() {
            if (score >= 0 || hot >= 0) return;
            for (int i = 0; i < PADS; i++)
                if (got[i] < 0 && Math.abs(u - pu(i)) < 1.8 && Math.abs(v - pv(i)) < 1.8) {
                    hot = i;
                    heat = 0;
                    sound(SoundEvents.FIRE_EXTINGUISH, 1.8f);
                }
        }

        @Override
        void release() { if (hot >= 0) end(); }

        private void end() {
            double off = heat < .62 ? .62 - heat : heat > .82 ? heat - .82 : 0;
            got[hot] = (int) Mth.clamp(100 - off * 260, 0, 100);
            chime(got[hot] >= 80);
            HwView.burst(got[hot] >= 80 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SMOKE, pu(hot), T + 2, pv(hot), got[hot] >= 80 ? 12 : 8, .1);
            hot = -1;
            int sum = 0;
            for (int s : got) {
                if (s < 0) return;
                sum += s;
            }
            score = sum / PADS;
        }
    }

    /** Ligar as trilhas: clique gira a peca ate o sinal ir da entrada a saida. */
    static final class Trace extends HwGame {
        private static final int COLS = 6, ROWS = 4;
        private static final double CELL = 3, U0 = -COLS * CELL / 2, V0 = 5;
        /** Lados abertos: 1 longe, 2 direita, 4 perto, 8 esquerda. */
        private final int[][] tile = new int[COLS][ROWS];
        private final boolean[][] lit = new boolean[COLS][ROWS];
        private final double[][] spin = new double[COLS][ROWS];
        private final int in, out;
        private int clicks, best;

        Trace() {
            int x = 0, y = in = rnd.nextInt(ROWS), from = 8;
            boolean[][] path = new boolean[COLS][ROWS];
            while (true) {
                path[x][y] = true;
                int to = 2, pick = rnd.nextInt(3);
                if (pick == 0 && y > 0 && !path[x][y - 1]) to = 1;
                else if (pick == 1 && y < ROWS - 1 && !path[x][y + 1]) to = 4;
                tile[x][y] = from | to;
                if (to == 2 && x == COLS - 1) break;
                if (to == 1) y--;
                else if (to == 4) y++;
                else x++;
                from = to == 2 ? 8 : to == 1 ? 4 : 1;
            }
            out = y;
            for (x = 0; x < COLS; x++) for (y = 0; y < ROWS; y++) {
                if (!path[x][y]) tile[x][y] = rnd.nextBoolean() ? 5 : 3;
                int want = tile[x][y], spins = rnd.nextInt(4);
                for (int i = 0; i < spins; i++) tile[x][y] = turned(tile[x][y]);
                if (path[x][y]) {
                    int m = tile[x][y];
                    while (m != want) {
                        m = turned(m);
                        best++;
                    }
                }
            }
            flow();
            if (score >= 0) {                                                           // nasceu resolvido: embaralha um
                score = -1;
                tile[0][in] = turned(tile[0][in]);
                best++;
                flow();
            }
        }

        private static int turned(int m) { return (m << 1 | m >> 3) & 15; }

        private void flow() {
            for (boolean[] c : lit) java.util.Arrays.fill(c, false);
            if ((tile[0][in] & 8) != 0) spread(0, in);
            if (lit[COLS - 1][out] && (tile[COLS - 1][out] & 2) != 0) score = Mth.clamp(100 - Math.max(0, clicks - best - 2) * 4, 40, 100);
        }

        private void spread(int x, int y) {
            if (lit[x][y]) return;
            lit[x][y] = true;
            int m = tile[x][y];
            if ((m & 1) != 0 && y > 0 && (tile[x][y - 1] & 4) != 0) spread(x, y - 1);
            if ((m & 2) != 0 && x < COLS - 1 && (tile[x + 1][y] & 8) != 0) spread(x + 1, y);
            if ((m & 4) != 0 && y < ROWS - 1 && (tile[x][y + 1] & 1) != 0) spread(x, y + 1);
            if ((m & 8) != 0 && x > 0 && (tile[x - 1][y] & 2) != 0) spread(x - 1, y);
        }

        @Override
        void tick(double dt) {
            super.tick(dt);
            for (double[] c : spin) for (int i = 0; i < c.length; i++) c[i] = Math.max(0, c[i] - dt * 600);
        }

        @Override
        void draw(HwPaint g) {
            mat(g);
            for (int x = 0; x < COLS; x++) for (int y = 0; y < ROWS; y++) {
                double a = U0 + (x + .5) * CELL, b = V0 - (y + .5) * CELL;
                int m = tile[x][y], c = lit[x][y] ? 0x5CF2FF : 0xC88A40;
                boolean over = Math.abs(u - a) < CELL / 2 && Math.abs(v - b) < CELL / 2;
                double lift = over ? .3 : 0;
                g.turn(a, 0, b, spin[x][y], () -> {
                    g.at(a, T + .2 + lift, b, CELL - .3, .6, CELL - .3, over ? 0x2F7462 : 0x1C5046);
                    double h = T + .8 + lift;
                    g.light(a, h, b, .7, .25, .7, c);
                    if ((m & 1) != 0) g.light(a, h, b + .75, .7, .2, 1.5, c);
                    if ((m & 2) != 0) g.light(a + .75, h, b, 1.5, .2, .7, c);
                    if ((m & 4) != 0) g.light(a, h, b - .75, .7, .2, 1.5, c);
                    if ((m & 8) != 0) g.light(a - .75, h, b, 1.5, .2, .7, c);
                });
            }
            double bi = V0 - (in + .5) * CELL, bo = V0 - (out + .5) * CELL;
            g.at(U0 - 1.4, T + .2, bi, 1.8, 1.4, 1.8, 0x3A4152);
            g.light(U0 - 1.4, T + 1.6, bi, 1, .3, 1, 0x60FF80);
            g.at(-U0 + 1.4, T + .2, bo, 1.8, 1.4, 1.8, 0x3A4152);
            g.light(-U0 + 1.4, T + 1.6, bo, 1, .3, 1, score >= 0 ? 0x60FF80 : 0x804040);
            probe(g);
        }

        @Override
        void click() {
            int x = (int) Math.floor((u - U0) / CELL), y = (int) Math.floor((V0 - v) / CELL);
            if (score >= 0 || x < 0 || y < 0 || x >= COLS || y >= ROWS) return;
            tile[x][y] = turned(tile[x][y]);
            spin[x][y] = -0.0 + 90;
            clicks++;
            sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f);
            flow();
            if (score >= 0) for (int i = 0; i < COLS; i++) HwView.burst(ParticleTypes.ELECTRIC_SPARK, U0 + (i + .5) * CELL, T + 2, v, 3, .1);
        }
    }

    /** Apertar: segure no parafuso e circule o mouse no sentido horario; solte com o torque no verde. */
    static final class Screw extends HwGame {
        private static final double FULL = Math.PI * 4;
        private final int[] got = {-1, -1, -1, -1};
        private final double[] in = new double[4];
        private int at = -1;
        private double turned, last;

        private static double pu(int i) { return i % 2 == 0 ? -7 : 7; }
        private static double pv(int i) { return i < 2 ? 2.4 : -4.6; }

        @Override
        void tick(double dt) {
            super.tick(dt);
            if (at < 0) return;
            double du = u - pu(at), dv = v - pv(at);
            if (du * du + dv * dv < .3) return;
            double a = Math.atan2(dv, du), d = a - last;
            d -= Math.round(d / (Math.PI * 2)) * Math.PI * 2;
            last = a;
            d = -d;                                                                     // horario visto de cima
            if (d > 0 && d < 2) {
                if ((int) (turned / .8) != (int) ((turned + d) / .8)) sound(SoundEvents.TRIPWIRE_CLICK_ON, 1f + (float) (turned / FULL));
                turned += d;
                in[at] = Math.min(1, turned / FULL);
            }
            if (turned > FULL * 1.2) end();
        }

        @Override
        void draw(HwPaint g) {
            mat(g);
            g.at(0, T + .2, -1.1, 18, 1.2, 10.5, 0x46506A);
            g.at(0, T + 1.4, -1.1, 9, .5, 5, 0x232A3C);
            for (int i = -3; i <= 3; i += 2) g.at(i, T + 1.9, -1.1, .8, .4, 4, 0x8A95AC);
            for (int i = 0; i < 4; i++) {
                double a = pu(i), b = pv(i), h = T + 2.6 - in[i] * 1.1;
                double deg = -Math.toDegrees(i == at ? turned : got[i] < 0 ? .6 : FULL);
                int c = got[i] < 0 ? 0xC8D0DC : got[i] >= 80 ? 0x60E080 : got[i] >= 40 ? 0xE0C060 : 0xE05050;
                g.at(a, T + 1.4, b, 3, .2, 3, 0x1A1D26);
                g.at(a, T + 1.4, b, .8, h - T - 1.4, .8, 0x8A95AC);
                g.turn(a, 0, b, deg, () -> {
                    g.at(a, h, b, 1.9, .6, 1.9, c);
                    g.at(a, h + .6, b, 1.4, .08, .35, 0x1A1D26);
                    g.at(a, h + .6, b, .35, .08, 1.4, 0x1A1D26);
                });
                if (i != at) continue;
                double p = turned / FULL;
                for (int k = 0; k < 24; k++) {                                          // o anel do torque
                    double ang = -k / 24.0 * Math.PI * 2 + Math.PI / 2;
                    boolean on = k / 24.0 < p;
                    g.light(a + Math.cos(ang) * 2.6, T + 1.7, b + Math.sin(ang) * 2.6, .45, .25, .45, on ? p > 1.02 ? 0xFF4040 : p >= .8 ? 0x8CFF70 : 0x5CF2FF : k >= 19 ? 0x2E7A2A : 0x303848);
                }
            }
            // a parafusadeira
            double a = at >= 0 ? pu(at) : u, b = at >= 0 ? pv(at) : v, h = at >= 0 ? T + 3.2 - in[at] * 1.1 : T + 4;
            g.at(a, h, b, .4, 2.4, .4, 0xD8DEE8);
            g.turn(a, 0, b, at >= 0 ? -Math.toDegrees(turned) : 0, () -> {
                g.at(a, h + 2.4, b, 1.6, 3.4, 1.6, 0xF08A1C);
                g.at(a, h + 3, b, 1.9, .5, 1.9, 0x1A1D26);
                g.at(a, h + 4.4, b, 1.9, .5, 1.9, 0x1A1D26);
                g.at(a, h + 5.8, b, 1, .6, 1, 0x7C879A);
            });
            if (at >= 0) g.light(u, T + 1.8, v, .6, .1, .6, 0xFFC040);                  // onde a mao esta
        }

        @Override
        void click() {
            if (score >= 0 || at >= 0) return;
            for (int i = 0; i < 4; i++)
                if (got[i] < 0 && Math.abs(u - pu(i)) < 2.6 && Math.abs(v - pv(i)) < 2.6) {
                    at = i;
                    turned = 0;
                    last = Math.atan2(v - pv(i), u - pu(i));
                }
        }

        @Override
        void release() { if (at >= 0) end(); }

        private void end() {
            double p = turned / FULL, off = p < .8 ? .8 - p : p > 1.02 ? p - 1.02 : 0;
            got[at] = (int) Mth.clamp(100 - off * 220, 0, 100);
            chime(got[at] >= 80);
            HwView.burst(got[at] >= 80 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CRIT, pu(at), T + 3, pv(at), 10, .15);
            at = -1;
            int sum = 0;
            for (int s : got) {
                if (s < 0) return;
                sum += s;
            }
            score = sum / 4;
        }
    }

    /** Teste de partida: os chips acendem numa ordem; repita. */
    static final class Boot extends HwGame {
        private static final int LENGTH = 5;
        private final int[] order = new int[LENGTH];
        private double from = 1.2, flash;
        private int typed, wrong, lit = -1, seen = -1;

        Boot() {
            for (int i = 0; i < LENGTH; i++) order[i] = rnd.nextInt(9);
        }

        private static double pu(int i) { return (i % 3 - 1) * 4.4; }
        private static double pv(int i) { return 3 - i / 3 * 4.4; }

        private boolean showing() { return time < from + LENGTH * .5; }

        private int under() {
            for (int i = 0; i < 9; i++) if (Math.abs(u - pu(i)) < 1.9 && Math.abs(v - pv(i)) < 1.9) return i;
            return -1;
        }

        @Override
        void tick(double dt) {
            super.tick(dt);
            flash -= dt;
            if (!showing()) return;
            double t = time - from;
            int i = (int) Math.floor(t / .5);
            lit = t >= 0 && t % .5 < .35 ? order[i] : -1;
            if (t >= 0 && i != seen) {
                seen = i;
                sound(SoundEvents.NOTE_BLOCK_BIT.value(), .6f + order[i] * .12f);
                HwView.burst(ParticleTypes.ELECTRIC_SPARK, pu(order[i]), T + 2.5, pv(order[i]), 5, .08);
            }
        }

        @Override
        void draw(HwPaint g) {
            mat(g);
            g.at(0, T + .2, -1.4, 14.5, .6, 14.5, 0x141A2E);
            int hover = showing() ? -1 : under();
            for (int i = 0; i < 9; i++) {
                double a = pu(i), b = pv(i);
                boolean on = lit == i && (showing() || flash > 0);
                double h = on && !showing() ? .7 : 1.2;
                g.at(a, T + .8, b, 3.4, h, 3.4, hover == i ? 0x566178 : 0x3A4358);
                if (on) g.light(a, T + .8 + h, b, 2.2, .2, 2.2, 0x9CFAFF);
                else g.at(a, T + .8 + h, b, 2.2, .2, 2.2, 0x1A1D26);
                for (int s = -1; s <= 1; s += 2) for (int k = -1; k <= 1; k++) g.at(a + s * 1.9, T + .8, b + k, .5, .3, .4, 0xD0A040);
                if (on) g.light(a, T + .85, b, 4, .06, 4, 0x2C8CB0);
            }
            for (int i = 0; i < LENGTH; i++) g.light(9, T + .4, 3 - i * 2.2, 1.2, .6, 1.2, i < typed ? 0x60FF80 : 0x303848);
            g.light(-9, T + .4, 0, 1.4, .8, 1.4, showing() ? 0xFFC830 : 0x60FF80);        // amarelo: olhe; verde: sua vez
            probe(g);
        }

        @Override
        void click() {
            int i = under();
            if (score >= 0 || showing() || i < 0) return;
            lit = i;
            flash = .2;
            if (i == order[typed]) {
                sound(SoundEvents.NOTE_BLOCK_BIT.value(), .6f + i * .12f);
                HwView.burst(ParticleTypes.ELECTRIC_SPARK, pu(i), T + 2.5, pv(i), 6, .1);
                if (++typed == LENGTH) score = Math.max(30, 100 - wrong * 22);
            } else {
                sound(SoundEvents.ANVIL_LAND, 1.9f);
                HwView.burst(ParticleTypes.SMOKE, pu(i), T + 2.5, pv(i), 10, .04);
                wrong++;
                typed = 0;
                seen = -1;
                from = time + .8;
                lit = -1;
            }
        }
    }
}
