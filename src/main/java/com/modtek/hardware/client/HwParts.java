package com.modtek.hardware.client;

import com.modtek.hardware.HwProject;

/**
 * O componente em 3D, montado aos poucos: {@code f} de 0 (so a placa) a 1 (pronto). Desenhado em volta de (0, 0, 0), deitado,
 * com uns 12 pixels de largura.
 */
final class HwParts {
    private static final int PCB = 0x1C6A50, PCB_D = 0x12483A, GOLD = 0xF0B840, STEEL = 0xC8D0DC, STEEL_D = 0x7C879A, BLACK = 0x1A1D26, DARK = 0x333A4A, COPPER = 0xD07840;
    private static final int[] ACCENT = {0x35D6F0, 0x60E060, 0xFFC830, 0xFF8030, 0xFF4060, 0xB060FF};

    private HwParts() {}

    /** Posicao dentro da familia (0 = o mais simples). */
    static int tier(HwProject p) {
        String n = p.name();
        String family = n.substring(0, n.indexOf('_'));
        int t = 0;
        for (HwProject o : HwProject.values()) {
            if (o == p) return t;
            if (o.name().startsWith(family)) t++;
        }
        return t;
    }

    static void draw(HwPaint g, HwProject p, double f, double time) {
        String n = p.name();
        int tier = tier(p), accent = ACCENT[Math.min(tier, ACCENT.length - 1)];
        if (n.startsWith("CPU")) cpu(g, f, tier, accent);
        else if (n.startsWith("RAM")) ram(g, f, tier, accent);
        else if (n.startsWith("GPU")) gpu(g, f, tier, accent, time);
        else if (n.startsWith("DRIVE")) drive(g, f, accent, time);
        else if (p == HwProject.MOTHERBOARD_ITEM) board(g, f);
        else if (p == HwProject.PC_CPU_COOLER) cooler(g, f, time);
        else psu(g, f, time);
    }

    private static void cpu(HwPaint g, double f, int tier, int accent) {
        g.at(0, 0, 0, 10, .6, 10, PCB);
        for (int i = -4; i <= 4; i++) {                                                 // contatos dourados na borda
            g.at(i, -.1, -5.2, .5, .4, .6, GOLD);
            g.at(i, -.1, 5.2, .5, .4, .6, GOLD);
            g.at(-5.2, -.1, i, .6, .4, .5, GOLD);
            g.at(5.2, -.1, i, .6, .4, .5, GOLD);
        }
        if (f > 0) {
            g.at(0, .6, 0, 4 + tier, .6, 4 + tier, BLACK);
            g.light(0, 1.2, 0, 2, .08, 2, accent);
        }
        if (f >= .45) for (int i = -3; i <= 3; i += 2) {
            g.at(i, .6, -4, .8, .7, .6, COPPER);
            g.at(i, .6, 4, .8, .7, .6, COPPER);
        }
        if (f >= 1) {
            g.at(0, 1.2, 0, 7, .9, 7, STEEL);
            g.at(0, 2.1, 0, 6, .4, 6, STEEL);
            g.light(0, 2.5, 0, 3.4, .08, .6, accent);
            g.light(0, 2.5, 1.4, 2, .08, .4, accent);
        }
    }

    private static void ram(HwPaint g, double f, int tier, int accent) {
        g.at(0, 0, 0, 13, .5, 4, PCB);
        for (double i = -6; i <= 6; i += .8) g.at(i, .05, -2.2, .4, .45, .5, GOLD);
        int chips = 3 + tier;
        for (int i = 0; i < chips && f > 0; i++) g.at(-5.4 + i * (10.8 / (chips - 1)), .5, .2, Math.min(2.2, 9.0 / chips), .5, 2.4, BLACK);
        if (f >= .45) for (double i = -5.5; i <= 5.5; i += 1.6) g.at(i, .5, -1.5, .5, .35, .5, COPPER);
        if (f >= 1) {
            g.at(0, 1, .3, 12.6, .6, 3, DARK);
            for (double i = -5; i <= 5; i += 2) g.at(i, 1.6, .3, .7, .5, 3, STEEL_D);
            g.light(0, 1.6, 1.9, 12, .5, .4, accent);
        }
    }

    private static void gpu(HwPaint g, double f, int tier, int accent, double time) {
        g.at(0, 0, 0, 14, .6, 7, PCB_D);
        for (double i = -4; i <= 2; i += .7) g.at(i, -.1, -3.8, .4, .4, .6, GOLD);
        g.at(-7.3, 0, 0, .6, 2.6, 7, STEEL);
        if (f > 0) {
            g.at(0, .6, 0, 3.4, .5, 3.4, BLACK);
            for (int i = 0; i < 4 + tier; i++) g.at(-5 + i % 5 * 2.5, .6, i < 5 ? 2.4 : -2.4, 1.4, .4, 1.1, BLACK);
        }
        if (f >= .45) for (double i = 3; i <= 6; i += 1) g.at(i, .6, 0, .7, 1.1, 1.6, STEEL_D);
        if (f >= 1) {
            g.at(0, 1.7, 0, 13, 1.1, 6.6, DARK);
            g.light(0, 2.8, 3, 11, .1, .4, accent);
            for (int side = -1; side <= 1; side += 2) {
                int s = side;
                g.at(s * 3.3, 2.8, 0, 5.4, .15, 5.4, BLACK);
                g.turn(s * 3.3, 0, 0, time * 220 * s, () -> {
                    for (int k = 0; k < 4; k++) g.turn(s * 3.3, 0, 0, k * 45, () -> g.at(s * 3.3, 2.95, 0, 4.8, .2, .7, STEEL_D));
                });
                g.light(s * 3.3, 3.15, 0, 1, .2, 1, accent);
            }
        }
    }

    private static void drive(HwPaint g, double f, int accent, double time) {
        g.at(0, 0, 0, 10, .7, 12, DARK);
        for (int s = -1; s <= 1; s += 2) g.at(s * 4.7, .7, 0, .6, 1.2, 12, STEEL_D);
        g.at(0, .7, 5.7, 10, 1.2, .6, STEEL_D);
        g.at(0, .7, -5.7, 10, 1.2, .6, STEEL_D);
        if (f > 0) g.turn(0, 0, 1, time * (f >= 1 ? 30 : 140), () -> {
            g.at(0, 1, 1, 7, .3, 5.4, STEEL);
            g.at(0, 1.01, 1, 5.4, .31, 7, STEEL);
        });
        if (f > 0) g.at(0, 1.3, 1, 1.6, .4, 1.6, BLACK);
        if (f >= .45) g.turn(3.4, 0, -3.6, 35 + Math.sin(time * 3) * 12, () -> {
            g.at(3.4, 1.5, -1.6, .6, .3, 4.4, GOLD);
            g.at(3.4, 1.4, -3.8, 1.6, .5, 1.6, STEEL_D);
        });
        if (f >= 1) {
            g.at(0, 1.9, 0, 10, .5, 12, STEEL);
            g.at(0, 2.4, .8, 7, .08, 6, 0xF0F0E8);
            g.light(0, 2.5, 2, 5, .08, .7, accent);
        }
    }

    private static void board(HwPaint g, double f) {
        g.at(0, 0, 0, 14, .5, 12, PCB);
        for (int i = -5; i <= 5; i += 2) g.at(i, .5, -5, .2, .05, 1.6, GOLD);
        if (f > 0) {
            g.at(-2, .5, 1.5, 4.4, .5, 4.4, STEEL);
            g.at(-2, 1, 1.5, 2.8, .15, 2.8, BLACK);
        }
        if (f >= .3) for (int i = 0; i < 4; i++) g.at(2.2 + i * 1.1, .5, 1.5, .6, 1, 7, i % 2 == 0 ? BLACK : 0x2850C8);
        if (f >= .6) {
            for (int i = 0; i < 2; i++) g.at(-1, .5, -2.4 - i * 1.6, 9, .7, .7, DARK);
            for (int i = 0; i < 6; i++) g.at(-6, .5, -1 + i * 1.2, .8, 1.2, .8, i % 2 == 0 ? COPPER : STEEL_D);
        }
        if (f >= 1) {
            g.at(5, .5, -3, 2.6, 1.2, 2.6, STEEL_D);
            g.light(5, 1.7, -3, 1.6, .1, 1.6, ACCENT[0]);
            g.at(-6.3, .5, 4.4, 1.2, 2, 2.6, STEEL);
        }
    }

    private static void cooler(HwPaint g, double f, double time) {
        g.at(0, 0, 0, 7, .8, 7, COPPER);
        if (f > 0) for (int s = -1; s <= 1; s++) g.at(s * 2, .8, 0, .7, 5, .7, COPPER);
        for (int i = 0; i < 9 && f >= .45; i++) g.at(0, 1.4 + i * .5, 0, 8, .2, 8, STEEL);
        if (f >= 1) {
            g.at(0, 6, 0, 8.4, .5, 8.4, BLACK);
            g.turn(0, 0, 0, time * 400, () -> {
                for (int k = 0; k < 4; k++) g.turn(0, 0, 0, k * 45, () -> g.at(0, 6.5, 0, 7, .25, 1, DARK));
            });
            g.light(0, 6.75, 0, 1.8, .2, 1.8, ACCENT[0]);
        }
    }

    private static void psu(HwPaint g, double f, double time) {
        g.at(0, 0, 0, 12, .5, 10, STEEL_D);
        for (int s = -1; s <= 1; s += 2) g.at(s * 5.8, .5, 0, .4, 4, 10, DARK);
        g.at(0, .5, 4.8, 12, 4, .4, DARK);
        if (f > 0) {
            g.at(0, .5, 0, 10, .3, 8, PCB);
            for (int i = -3; i <= 3; i += 3) g.at(i, .8, 2, 1.8, 2.6, 1.8, BLACK);
        }
        if (f >= .3) for (int i = -2; i <= 2; i += 4) {
            g.at(i, .8, -1.6, 2.4, 1.8, 2.4, COPPER);
            g.at(i, 2.6, -1.6, 1, .2, 1, BLACK);
        }
        if (f >= .6) g.at(0, .8, -3.4, 8, 1.2, .8, STEEL);
        if (f >= 1) {
            g.at(0, 4.5, 0, 12, .5, 10, DARK);
            g.at(0, 5, 0, 7.4, .1, 7.4, BLACK);
            g.turn(0, 0, 0, time * 300, () -> {
                for (int k = 0; k < 4; k++) g.turn(0, 0, 0, k * 45, () -> g.at(0, 5.1, 0, 6.6, .2, .9, STEEL_D));
            });
            for (int i = -3; i <= 3; i += 2) g.at(i, 5.4, 0, .25, .2, 8, STEEL);
            g.light(4.6, 1.5, -5.05, 1, 1, .2, ACCENT[1]);
        }
    }
}
