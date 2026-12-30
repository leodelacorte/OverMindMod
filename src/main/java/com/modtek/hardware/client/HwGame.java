package com.modtek.hardware.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.modtek.hardware.HwStep;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** Um minijogo numa area {@link #W} x {@link #H}; o mouse chega em coordenadas da area. */
abstract class HwGame {
    static final int W = 280, H = 130;
    final Random rnd = new Random();
    /** Segundos desde o comeco. */
    double time;
    /** -1 enquanto joga; 0..100 quando acaba. */
    int score = -1;

    static HwGame of(HwStep s) {
        return switch (s) {
            case LITHO -> new Litho();
            case SOLDER -> new Solder();
            case TRACE -> new Trace();
            case SCREW -> new Screw();
            case BOOT -> new Boot();
        };
    }

    void tick(double dt, double mx, double my) { time += dt; }

    abstract void draw(GuiGraphics g, Font font, double mx, double my);

    void click(double mx, double my) {}

    void release(double mx, double my) {}

    static void sound(SoundEvent s, float pitch) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, .35f)); }

    static void box(GuiGraphics g, double x, double y, double w, double h, int color) { g.fill((int) x, (int) y, (int) (x + w), (int) (y + h), color); }

    static void ring(GuiGraphics g, double cx, double cy, double r, double from, double to, int color) {
        for (double a = from; a < to; a += .12) box(g, cx + Math.cos(a - Math.PI / 2) * r - 1, cy + Math.sin(a - Math.PI / 2) * r - 1, 3, 3, color);
    }

    static boolean over(double mx, double my, double x, double y, double w, double h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    /** Gravar camadas: a mascara passeia sobre o chip; clique quando ela estiver em cima da marca. */
    static final class Litho extends HwGame {
        private static final int LAYERS = 4;
        private final List<double[]> stamped = new ArrayList<>();
        private int sum;

        private double mx() { return W / 2.0 + Math.sin(time * (1.5 + stamped.size() * .35)) * 90; }
        private double my() { return H / 2.0 + Math.sin(time * (2.3 + stamped.size() * .4) + 1) * 34; }

        @Override
        void draw(GuiGraphics g, Font font, double a, double b) {
            box(g, W / 2.0 - 40, H / 2.0 - 40, 80, 80, 0xFF3A4152);
            box(g, W / 2.0 - 36, H / 2.0 - 36, 72, 72, 0xFF14324A);
            for (double[] s : stamped) outline(g, s[0], s[1], 0xFF35D6F0);
            outline(g, W / 2.0, H / 2.0, 0x80FFFFFF);
            if (score < 0) outline(g, mx(), my(), 0xFFFFC040);
            g.drawString(font, stamped.size() + "/" + LAYERS, 4, 4, 0xFFFFFF, false);
        }

        private void outline(GuiGraphics g, double x, double y, int c) {
            box(g, x - 24, y - 24, 48, 2, c);
            box(g, x - 24, y + 22, 48, 2, c);
            box(g, x - 24, y - 24, 2, 48, c);
            box(g, x + 22, y - 24, 2, 48, c);
            box(g, x - 8, y - 1, 16, 2, c);
            box(g, x - 1, y - 8, 2, 16, c);
        }

        @Override
        void click(double a, double b) {
            if (score >= 0) return;
            double x = mx(), y = my(), off = Math.hypot(x - W / 2.0, y - H / 2.0);
            stamped.add(new double[]{x, y});
            sum += (int) Mth.clamp(100 - Math.max(0, off - 4) * 3, 0, 100);
            sound(off < 10 ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.UI_BUTTON_CLICK.value(), off < 10 ? 1.6f : .7f);
            if (stamped.size() == LAYERS) score = sum / LAYERS;
        }
    }

    /** Soldar: segure em cima do ponto para esquentar e solte na faixa verde; passou demais, queima. */
    static final class Solder extends HwGame {
        private static final int PADS = 6;
        private final int[] got = {-1, -1, -1, -1, -1, -1};
        private int hot = -1;
        private double heat;

        private static double px(int i) { return 70 + (i % 3) * 70; }
        private static double py(int i) { return 38 + (i / 3) * 52; }

        @Override
        void tick(double dt, double mx, double my) {
            super.tick(dt, mx, my);
            if (hot < 0) return;
            heat += dt * .85;
            if (heat > 1.15) end();
        }

        @Override
        void draw(GuiGraphics g, Font font, double mx, double my) {
            box(g, 30, 10, 220, 112, 0xFF1C5046);
            for (int i = 0; i < PADS; i++) {
                double x = px(i), y = py(i);
                box(g, x - 34, y - 1, 34, 2, 0xFF4C9A80);
                int c = got[i] < 0 ? 0xFFC88A40 : got[i] >= 80 ? 0xFFE8F0F8 : got[i] >= 40 ? 0xFF9AA4B4 : 0xFF4A3020;
                box(g, x - 9, y - 9, 18, 18, c);
                box(g, x - 3, y - 3, 6, 6, 0xFF202430);
                if (i == hot) {
                    boolean good = heat >= .62 && heat <= .82;
                    box(g, x - 22, y - 20, 44, 6, 0xFF101218);
                    box(g, x - 22 + 44 * .62 / 1.15, y - 20, 44 * .2 / 1.15, 6, 0xFF2E7A2A);
                    box(g, x - 22, y - 19, 44 * Math.min(1, heat / 1.15), 3, good ? 0xFF8CFF70 : heat > .82 ? 0xFFFF4040 : 0xFFFFB040);
                    box(g, x - 4, y - 4, 8, 8, 0xFFFF9030);
                }
            }
            // o ferro de solda segue o mouse
            box(g, mx, my - 2, 4, 4, 0xFFD0D6E0);
            box(g, mx + 4, my - 8, 12, 6, 0xFF8A95AC);
            box(g, mx + 14, my - 16, 16, 9, 0xFFF08A1C);
        }

        @Override
        void click(double mx, double my) {
            if (score >= 0 || hot >= 0) return;
            for (int i = 0; i < PADS; i++)
                if (got[i] < 0 && over(mx, my, px(i) - 11, py(i) - 11, 22, 22)) {
                    hot = i;
                    heat = 0;
                    sound(SoundEvents.FIRE_EXTINGUISH, 1.8f);
                }
        }

        @Override
        void release(double mx, double my) { if (hot >= 0) end(); }

        private void end() {
            double off = heat < .62 ? .62 - heat : heat > .82 ? heat - .82 : 0;
            got[hot] = (int) Mth.clamp(100 - off * 260, 0, 100);
            sound(got[hot] >= 80 ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.UI_BUTTON_CLICK.value(), got[hot] >= 80 ? 1.6f : .7f);
            hot = -1;
            int sum = 0;
            for (int v : got) {
                if (v < 0) return;
                sum += v;
            }
            score = sum / PADS;
        }
    }

    /** Ligar as trilhas: clique gira a peca ate o sinal ir da entrada a saida. */
    static final class Trace extends HwGame {
        private static final int COLS = 6, ROWS = 4, CELL = 28, X = (W - COLS * CELL) / 2, Y = (H - ROWS * CELL) / 2;
        /** Lados abertos: 1 cima, 2 direita, 4 baixo, 8 esquerda. */
        private final int[][] tile = new int[COLS][ROWS];
        private final boolean[][] lit = new boolean[COLS][ROWS];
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
                for (int i = 0; i < spins; i++) tile[x][y] = turn(tile[x][y]);
                if (path[x][y]) {                                                       // quantos cliques bastam
                    int m = tile[x][y], n = 0;
                    while (m != want) {
                        m = turn(m);
                        n++;
                    }
                    best += n;
                }
            }
            flow();
            if (score >= 0) {                                                           // nasceu resolvido: embaralha um
                score = -1;
                tile[0][in] = turn(tile[0][in]);
                best++;
                flow();
            }
        }

        private static int turn(int m) { return (m << 1 | m >> 3) & 15; }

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
        void draw(GuiGraphics g, Font font, double mx, double my) {
            box(g, X - 4, Y - 4, COLS * CELL + 8, ROWS * CELL + 8, 0xFF12302A);
            for (int x = 0; x < COLS; x++) for (int y = 0; y < ROWS; y++) {
                int px = X + x * CELL, py = Y + y * CELL, m = tile[x][y], c = lit[x][y] ? 0xFF5CF2FF : 0xFFC88A40;
                box(g, px + 1, py + 1, CELL - 2, CELL - 2, over(mx, my, px, py, CELL, CELL) ? 0xFF2F7462 : 0xFF1C5046);
                box(g, px + 11, py + 11, 6, 6, c);
                if ((m & 1) != 0) box(g, px + 11, py, 6, 14, c);
                if ((m & 2) != 0) box(g, px + 14, py + 11, 14, 6, c);
                if ((m & 4) != 0) box(g, px + 11, py + 14, 6, 14, c);
                if ((m & 8) != 0) box(g, px, py + 11, 14, 6, c);
            }
            box(g, X - 18, Y + in * CELL + 8, 14, 12, 0xFF60FF80);
            box(g, X + COLS * CELL + 4, Y + out * CELL + 8, 14, 12, score >= 0 ? 0xFF60FF80 : 0xFF804040);
        }

        @Override
        void click(double mx, double my) {
            if (score >= 0 || !over(mx, my, X, Y, COLS * CELL, ROWS * CELL)) return;
            int x = (int) (mx - X) / CELL, y = (int) (my - Y) / CELL;
            tile[x][y] = turn(tile[x][y]);
            clicks++;
            sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f);
            flow();
        }
    }

    /** Apertar: segure no parafuso e gire o mouse em volta; solte com o torque na faixa verde. */
    static final class Screw extends HwGame {
        private static final double FULL = Math.PI * 4;
        private final int[] got = {-1, -1, -1, -1};
        private int at = -1;
        private double turned, last;

        private static double px(int i) { return 75 + (i % 2) * 130; }
        private static double py(int i) { return 34 + (i / 2) * 62; }

        @Override
        void tick(double dt, double mx, double my) {
            super.tick(dt, mx, my);
            if (at < 0) return;
            double dx = mx - px(at), dy = my - py(at);
            if (dx * dx + dy * dy < 16) return;
            double a = Math.atan2(dy, dx), d = a - last;
            d -= Math.round(d / (Math.PI * 2)) * Math.PI * 2;
            last = a;
            if (d > 0 && d < 2) {                                                       // so aperta no sentido horario
                if ((int) (turned / .8) != (int) ((turned + d) / .8)) sound(SoundEvents.TRIPWIRE_CLICK_ON, 1f + (float) (turned / FULL));
                turned += d;
            }
            if (turned > FULL * 1.2) end();
        }

        @Override
        void draw(GuiGraphics g, Font font, double mx, double my) {
            box(g, 40, 6, 200, 118, 0xFF3A4358);
            box(g, 90, 40, 100, 50, 0xFF232A3C);
            for (int i = 0; i < 4; i++) {
                double x = px(i), y = py(i);
                int c = got[i] < 0 ? 0xFFBCC6D6 : got[i] >= 80 ? 0xFF60E080 : got[i] >= 40 ? 0xFFE0C060 : 0xFFE05050;
                box(g, x - 9, y - 9, 18, 18, c);
                double a = i == at ? turned : got[i] < 0 ? .6 : FULL;
                for (int k = -6; k <= 6; k += 2) {
                    box(g, x + Math.cos(a) * k - 1, y + Math.sin(a) * k - 1, 3, 3, 0xFF202430);
                    box(g, x - Math.sin(a) * k - 1, y + Math.cos(a) * k - 1, 3, 3, 0xFF202430);
                }
                if (i != at) continue;
                double p = turned / FULL;
                ring(g, x, y, 18, 0, Math.PI * 2, 0x60000000);
                ring(g, x, y, 18, Math.PI * 2 * .8, Math.PI * 2, 0xFF2E7A2A);
                ring(g, x, y, 18, 0, Math.PI * 2 * Math.min(1, p), p > 1.02 ? 0xFFFF4040 : p >= .8 ? 0xFF8CFF70 : 0xFF5CF2FF);
            }
        }

        @Override
        void click(double mx, double my) {
            if (score >= 0 || at >= 0) return;
            for (int i = 0; i < 4; i++)
                if (got[i] < 0 && over(mx, my, px(i) - 16, py(i) - 16, 32, 32)) {
                    at = i;
                    turned = 0;
                    last = Math.atan2(my - py(i), mx - px(i));
                }
        }

        @Override
        void release(double mx, double my) { if (at >= 0) end(); }

        private void end() {
            double p = turned / FULL, off = p < .8 ? .8 - p : p > 1.02 ? p - 1.02 : 0;
            got[at] = (int) Mth.clamp(100 - off * 220, 0, 100);
            sound(got[at] >= 80 ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.ANVIL_LAND, got[at] >= 80 ? 1.6f : 1.8f);
            at = -1;
            int sum = 0;
            for (int v : got) {
                if (v < 0) return;
                sum += v;
            }
            score = sum / 4;
        }
    }

    /** Teste de partida: os chips piscam numa ordem; repita. */
    static final class Boot extends HwGame {
        private static final int LENGTH = 5, SIZE = 34, X = (W - 3 * SIZE) / 2, Y = (H - 3 * SIZE) / 2;
        private final int[] order = new int[LENGTH];
        private double shownFrom = .6, flash;
        private int typed, wrong, lit = -1, seen = -1;

        Boot() {
            for (int i = 0; i < LENGTH; i++) order[i] = rnd.nextInt(9);
        }

        private boolean showing() { return time < shownFrom + LENGTH * .5; }

        @Override
        void tick(double dt, double mx, double my) {
            super.tick(dt, mx, my);
            flash -= dt;
            if (!showing()) return;
            double t = time - shownFrom;
            int i = (int) Math.floor(t / .5);
            lit = t >= 0 && t % .5 < .35 ? order[i] : -1;
            if (t >= 0 && i != seen) {
                seen = i;
                sound(SoundEvents.NOTE_BLOCK_BIT.value(), .6f + order[i] * .12f);
            }
        }

        @Override
        void draw(GuiGraphics g, Font font, double mx, double my) {
            box(g, X - 6, Y - 6, 3 * SIZE + 12, 3 * SIZE + 12, 0xFF141A2E);
            for (int i = 0; i < 9; i++) {
                int x = X + (i % 3) * SIZE, y = Y + (i / 3) * SIZE;
                boolean on = showing() ? lit == i : flash > 0 && lit == i;
                box(g, x + 2, y + 2, SIZE - 4, SIZE - 4, on ? 0xFF5CF2FF : !showing() && over(mx, my, x, y, SIZE, SIZE) ? 0xFF566178 : 0xFF3A4358);
                box(g, x + 9, y + 9, SIZE - 18, SIZE - 18, on ? 0xFFE4FFFF : 0xFF232A3C);
            }
            for (int i = 0; i < LENGTH; i++) box(g, 8, 20 + i * 12, 8, 8, i < typed ? 0xFF60FF80 : 0xFF3A404C);
        }

        @Override
        void click(double mx, double my) {
            if (score >= 0 || showing() || !over(mx, my, X, Y, 3 * SIZE, 3 * SIZE)) return;
            int i = (int) (my - Y) / SIZE * 3 + (int) (mx - X) / SIZE;
            lit = i;
            flash = .2;
            if (i == order[typed]) {
                sound(SoundEvents.NOTE_BLOCK_BIT.value(), .6f + i * .12f);
                if (++typed == LENGTH) score = Math.max(30, 100 - wrong * 22);
            } else {                                                                    // errou: mostra de novo
                sound(SoundEvents.ANVIL_LAND, 1.9f);
                wrong++;
                typed = 0;
                seen = -1;
                shownFrom = time + .6;
                lit = -1;
            }
        }
    }
}
