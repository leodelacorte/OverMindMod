package com.modtek.core.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Molduras das telas por familia de maquina (madeira, tijolo, azulejo, chapa) e a vitrine com o processo desenhado.
 * A moldura fica por FORA da area da tela ({@link #B} px), entao nenhum slot ou botao muda de lugar.
 */
@OnlyIn(Dist.CLIENT)
public final class GuiFrames {
    /** Espessura da moldura. */
    public static final int B = 6;
    /** Vitrine do processo (px). */
    public static final int ART_W = 40, ART_H = 20;

    private enum Pattern { WOOD, BRICK, TILE, PLATE }

    /** Tons da moldura (escuro, base, claro), cantoneira (sombra, base) e corpo (junta, base, luz). */
    public enum Family {
        MADEIRA(Pattern.WOOD, 0xFF4A2F2A, 0xFF85583A, 0xFFB07F50, 0xFF8A6630, 0xFFD8AC62, 0xFF45302E, 0xFF503936, 0xFF654A42),
        TIJOLO(Pattern.BRICK, 0xFF4A2A30, 0xFF9C5341, 0xFFC87A58, 0xFF8E4530, 0xFFDE9058, 0xFF3C282D, 0xFF472F34, 0xFF5E4042),
        AZULEJO(Pattern.TILE, 0xFF2C4A50, 0xFF528277, 0xFF86B49C, 0xFF8E4530, 0xFFDE9058, 0xFFDDD6C8, 0xFFECE6DA, 0xFFFBF7EE),
        GELO(Pattern.TILE, 0xFF31566A, 0xFF6A9FB0, 0xFFA8D8E2, 0xFF8A6630, 0xFFD8AC62, 0xFFD4DEE2, 0xFFE6EEF0, 0xFFF8FCFC),
        FORNALHA(Pattern.BRICK, 0xFF4A2A30, 0xFF9C5341, 0xFFC87A58, 0xFF8E4530, 0xFFDE9058, 0xFFE2D2C2, 0xFFF0E2D2, 0xFFFCF4E8),
        INDIGO(Pattern.PLATE, 0xFF2C2650, 0xFF514884, 0xFF8378B8, 0xFF9A7A3C, 0xFFF0D088, 0xFFDAD4E6, 0xFFE9E4F1, 0xFFFAF6FE),
        AZUL(Pattern.PLATE, 0xFF1A2140, 0xFF365080, 0xFF6A8CBC, 0xFF6E7C92, 0xFFD6DEE8, 0xFF182038, 0xFF1D2640, 0xFF2E3B60),
        TANQUE(Pattern.TILE, 0xFF22383E, 0xFF45786C, 0xFF7CB09A, 0xFF8E4530, 0xFFDE9058, 0xFF1A2F34, 0xFF203A3F, 0xFF33585A),
        CLINICA(Pattern.PLATE, 0xFF1F3A47, 0xFF41767C, 0xFF90C2B6, 0xFF8D8F9E, 0xFFF0EADD, 0xFF182C36, 0xFF1D3540, 0xFF2F5560);

        final Pattern pattern;
        final int dark, base, light, cornerDark, corner, joint, body, bodyLight;

        Family(Pattern p, int dark, int base, int light, int cornerDark, int corner, int joint, int body, int bodyLight) {
            this.pattern = p;
            this.dark = dark;
            this.base = base;
            this.light = light;
            this.cornerDark = cornerDark;
            this.corner = corner;
            this.joint = joint;
            this.body = body;
            this.bodyLight = bodyLight;
        }
    }

    private GuiFrames() {}

    private static int shade(int c, float k) {
        return 0xFF000000 | Math.round((c >> 16 & 255) * k) << 16 | Math.round((c >> 8 & 255) * k) << 8 | Math.round((c & 255) * k);
    }

    /** Rebaixo (casa do inventario, barra) no tom da familia. */
    public static void recess(GuiGraphics g, int x, int y, int w, int h, Family f) {
        g.fill(x, y, x + w, y + h, shade(f.bodyLight, 1.2f));
        g.fill(x, y, x + w - 1, y + h - 1, shade(f.body, .5f));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, shade(f.body, .7f));
    }

    /** Botao em relevo: metal da cantoneira quando ligado. */
    public static void button(GuiGraphics g, int x, int y, int w, int h, boolean on, boolean hover, Family f) {
        g.fill(x, y, x + w, y + h, on ? f.corner : shade(f.body, .5f));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, on ? shade(f.cornerDark, .75f) : hover ? shade(f.bodyLight, 1.2f) : f.bodyLight);
        if (!on) g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, f.body);
    }

    public static Family of(String machine) {
        return switch (machine) {
            case "mechanical_arm", "mechanical_drill", "mechanical_harvester", "mechanical_saw", "farm_station" -> Family.MADEIRA;
            case "atomized_engine" -> Family.TIJOLO;
            case "acid_recycler", "cryo_plant", "leaching_vat" -> Family.TANQUE;
            default -> Family.AZUL;
        };
    }

    // ------------------------------------------------------------------ moldura
    public static void frame(GuiGraphics g, int x, int y, int w, int h, Family f) {
        frame(g, x, y, w, h, f, B);
    }

    /** Moldura de {@code b} px por fora e corpo com a textura calma da familia por dentro. */
    @SuppressWarnings("deprecation")
    public static void frame(GuiGraphics g, int x, int y, int w, int h, Family f, int b) {
        g.drawManaged(() -> {                                                 // tudo num envio so
            int x0 = x - b, y0 = y - b, x1 = x + w + b, y1 = y + h + b;
            g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF15121A);
            g.fill(x0, y0, x1, y1, f.base);
            strip(g, x0, y0, x1 - x0, b, f, true);
            strip(g, x0, y1 - b, x1 - x0, b, f, true);
            strip(g, x0, y, b, h, f, false);
            strip(g, x1 - b, y, b, h, f, false);
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, f.dark);
            body(g, x, y, w, h, f);
            if (b < B) return;
            for (int cx : new int[]{x0 - 1, x1 - 8}) for (int cy : new int[]{y0 - 1, y1 - 8}) {      // cantoneiras com rebite
                g.fill(cx, cy, cx + 9, cy + 9, 0xFF15121A);
                g.fill(cx + 1, cy + 1, cx + 8, cy + 8, f.cornerDark);
                g.fill(cx + 1, cy + 1, cx + 7, cy + 7, f.corner);
                g.fill(cx + 3, cy + 3, cx + 6, cy + 6, f.cornerDark);
                g.fill(cx + 3, cy + 3, cx + 5, cy + 5, 0xFFFFF4D8);
            }
        });
    }

    private static void strip(GuiGraphics g, int x, int y, int w, int h, Family f, boolean lying) {
        int len = lying ? w : h, th = lying ? h : w;
        switch (f.pattern) {
            case WOOD -> {                                                    // tabua com veio e emendas
                line(g, x, y, 0, 0, len, 1, lying, f.light);
                line(g, x, y, 0, th - 1, len, 1, lying, f.dark);
                for (int i = 5; i < len - 6; i += 17) line(g, x, y, i, 2 + i % 3, 7 + i % 5, 1, lying, f.light);
                for (int i = 34; i < len; i += 46) line(g, x, y, i, 0, 1, th, lying, f.dark);
            }
            case BRICK -> {                                                   // fiadas de 3 px, tijolo de 8
                for (int row = 0; row * 3 < h; row++) {
                    g.fill(x, y + row * 3 + 2, x + w, y + row * 3 + 3, f.dark);
                    for (int i = (row % 2) * 4; i < w; i += 8) {
                        g.fill(x + i, y + row * 3, x + i + 1, y + row * 3 + 2, f.dark);
                        if (i + 1 < w) g.fill(x + i + 1, y + row * 3, x + Math.min(w, i + 5), y + row * 3 + 1, f.light);
                    }
                }
            }
            case TILE -> {                                                    // azulejos quadrados
                for (int i = 0; i < len; i += th) {
                    line(g, x, y, i, 0, 1, th, lying, f.dark);
                    line(g, x, y, i + 1, 1, Math.min(3, len - i - 1), 1, lying, f.light);
                }
                line(g, x, y, 0, th - 1, len, 1, lying, f.dark);
            }
            case PLATE -> {                                                   // chapa com filete e rebites
                line(g, x, y, 0, 0, len, 1, lying, f.light);
                line(g, x, y, 0, th / 2, len, 1, lying, f.dark);
                for (int i = 22; i < len - 8; i += 28) {
                    line(g, x, y, i, th / 2 - 1, 3, 3, lying, f.cornerDark);
                    line(g, x, y, i, th / 2 - 1, 2, 2, lying, f.corner);
                }
            }
        }
    }

    /** Retangulo no sistema da faixa: a = ao longo, t = atravessado. */
    private static void line(GuiGraphics g, int x, int y, int a, int t, int la, int lt, boolean lying, int c) {
        if (la <= 0) return;
        if (lying) g.fill(x + a, y + t, x + a + la, y + t + lt, c);
        else g.fill(x + t, y + a, x + t + lt, y + a + la, c);
    }

    private static void body(GuiGraphics g, int x, int y, int w, int h, Family f) {
        g.fill(x, y, x + w, y + h, f.body);
        switch (f.pattern) {
            case WOOD -> {
                for (int j = 14; j < h; j += 15) {
                    g.fill(x, y + j, x + w, y + j + 1, f.joint);
                    g.fill(x + (j * 7) % (w - 20) + 8, y + j - 14, x + (j * 7) % (w - 20) + 9, y + j, f.joint);
                }
            }
            case BRICK -> {
                for (int j = 7, r = 0; j < h; j += 8, r++) {
                    g.fill(x, y + j, x + w, y + j + 1, f.joint);
                    for (int i = 8 + r % 2 * 10; i < w; i += 20) g.fill(x + i, y + j - 7, x + i + 1, y + j, f.joint);
                }
            }
            case TILE -> {
                for (int j = 15; j < h; j += 16) g.fill(x, y + j, x + w, y + j + 1, f.joint);
                for (int i = 15; i < w; i += 16) g.fill(x + i, y, x + i + 1, y + h, f.joint);
            }
            case PLATE -> {
                for (int j = 31; j < h; j += 32) g.fill(x, y + j, x + w, y + j + 1, f.joint);
            }
        }
        g.fill(x, y, x + w, y + 1, f.bodyLight);
        g.fill(x, y, x + 1, y + h, f.bodyLight);
    }

    // ------------------------------------------------------------------ vitrine do processo
    private static final int FERRO = 0xFF6B7080, FERRO_LUZ = 0xFFA8AFBE, FERRO_ESC = 0xFF3C404E, LATAO = 0xFFD8AC62, COBRE = 0xFFC06A3E,
            BRASA = 0xFFFF8A2A, BRASA_LUZ = 0xFFFFD27A, AGUA = 0xFF3F9FD8, ACIDO = 0xFF54CC90, ACIDO_LUZ = 0xFFC8FFD8, CIANO = 0xFF6FE8FF, PEDRA = 0xFF5C5866;

    /** Miniatura animada do que a maquina faz; parada quando {@code on} e falso. */
    @SuppressWarnings("deprecation")
    public static void art(GuiGraphics g, int x, int y, String machine, boolean on, Family f) {
        float t = on ? (net.minecraft.Util.getMillis() % 3_600_000L) / 50f : 0f;
        g.drawManaged(() -> {
            g.fill(x - 2, y - 2, x + ART_W + 2, y + ART_H + 2, 0xFF15121A);
            g.fill(x - 1, y - 1, x + ART_W + 1, y + ART_H + 1, f.corner);
            g.fill(x, y, x + ART_W, y + ART_H, 0xFF1B1A26);
            g.fill(x, y, x + ART_W, y + 6, 0xFF232234);
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            scene(g, machine, t, on);
            g.pose().popPose();
        });
    }

    private static void r(GuiGraphics g, int x, int y, int w, int h, int c) {
        int x1 = Math.min(ART_W, x + w), y1 = Math.min(ART_H, y + h);
        x = Math.max(0, x);
        y = Math.max(0, y);
        if (x < x1 && y < y1) g.fill(x, y, x1, y1, c);
    }

    private static void scene(GuiGraphics g, String machine, float t, boolean on) {
        switch (machine) {
            case "hammer" -> {
                float p = t % 24;                                             // cai rapido, sobe devagar
                int drop = Math.round(p < 4 ? 7 * p * p / 16f : 7 * (1 - (p - 4) / 20f));
                r(g, 13, 16, 14, 4, FERRO_ESC);
                r(g, 11, 14, 18, 3, FERRO);
                r(g, 11, 14, 18, 1, FERRO_LUZ);
                r(g, 16, 12, 8, 2, on ? BRASA : COBRE);
                r(g, 18, 0, 4, drop, LATAO);
                r(g, 14, drop, 12, 5, FERRO);
                r(g, 14, drop, 12, 1, FERRO_LUZ);
                if (on && p >= 3 && p < 9) for (int k = 0; k < 6; k++) r(g, 20 + Math.round((k - 2.5f) * (p - 2) * 1.3f), 11 - Math.round((p - 3) * (k % 3 + 1) * .5f), 1, 1, BRASA_LUZ);
            }
            case "lathe" -> {
                r(g, 0, 16, 40, 4, FERRO_ESC);
                r(g, 2, 3, 7, 13, FERRO);
                r(g, 9, 5, 3, 9, LATAO);
                int cut = Math.round(12 + (on ? (t * .3f) % 20 : 8));
                r(g, 12, 7, 24, 5, COBRE);
                r(g, 12, 7, Math.max(0, cut - 12), 1, 0xFF1B1A26);
                for (int k = 0; k < 5; k++) r(g, 13 + k * 5, 8 + (int) ((t + k) % 4), 2, 1, 0xFFF6C08A);
                r(g, cut, 11, 2, 4, FERRO_LUZ);
                r(g, cut - 1, 14, 5, 2, FERRO);
                if (on) for (int k = 0; k < 3; k++) r(g, cut + 1 + (int) ((t + k * 3) % 6), 11 - (int) ((t + k * 3) % 6), 1, 1, BRASA_LUZ);
            }
            case "cutter" -> {
                int at = on ? Math.round(18 + 13 * Mth.sin(t * .08f)) : 18;
                r(g, 0, 2, 40, 2, FERRO);
                r(g, at - 3, 1, 7, 5, LATAO);
                r(g, at, 6, 1, 2, FERRO_LUZ);
                r(g, 2, 14, 36, 2, FERRO_LUZ);
                r(g, 4, 16, 3, 4, FERRO_ESC);
                r(g, 33, 16, 3, 4, FERRO_ESC);
                if (on) {
                    r(g, at, 8, 1, 6, CIANO);
                    r(g, at - 1, 13, 3, 2, 0xFFFFFFFF);
                    for (int k = 0; k < 5; k++) r(g, at + (k - 2) * 2, 16 + (int) ((t + k * 2) % 4), 1, 1, BRASA_LUZ);
                }
            }
            case "mechanical_drill" -> {
                r(g, 0, 12, 40, 8, PEDRA);
                for (int k = 0; k < 6; k++) r(g, 3 + k * 7, 14 + k % 3 * 2, 2, 1, k % 2 == 0 ? COBRE : 0xFF3FD0C8);
                int d = on ? (int) (t * .15f % 5) : 0;
                r(g, 14, 0, 12, 3 + d, FERRO);
                r(g, 14, 2 + d, 12, 1, LATAO);
                for (int k = 0; k < 9; k++) {
                    int w = 9 - k;
                    r(g, 20 - w / 2, 3 + d + k, w, 1, (k + (int) (t * .7f)) % 3 == 0 ? FERRO_LUZ : FERRO);
                }
                if (on) for (int k = 0; k < 4; k++) r(g, 20 + (k < 2 ? -1 : 1) * (4 + (int) ((t * .6f + k * 3) % 7)), 11 - (int) ((t * .6f + k * 3) % 4), 1, 1, 0xFF9A94A6);
            }
            case "mechanical_saw" -> {
                r(g, 0, 17, 40, 3, FERRO_ESC);
                int push = on ? (int) (t * .2f % 8) : 0;
                r(g, 2 + push, 9, 15, 8, 0xFF85583A);
                r(g, 2 + push, 9, 15, 1, 0xFFB07F50);
                r(g, 15 + push, 10, 2, 6, 0xFFE8C48A);
                g.pose().pushPose();
                g.pose().translate(27, 10, 0);
                g.pose().scale(1.7f, 1.7f, 1f);
                GuiFx.gear(g, 0, 0, 0f, on, FERRO_LUZ, FERRO);
                g.pose().popPose();
                if (on) for (int k = 0; k < 5; k++) r(g, 20 - (int) ((t * .7f + k * 2) % 8), 8 - (int) ((t * .7f + k * 2) % 6), 1, 1, 0xFFE8C48A);
            }
            case "mechanical_harvester" -> {
                r(g, 0, 17, 40, 3, 0xFF5A3A2A);
                int at = on ? (int) (t * .35f % 48) - 6 : 6;
                for (int k = 0; k < 10; k++) {
                    int px = 1 + k * 4, hh = px < at ? 2 + Math.min(3, (at - px) / 8) : 9;
                    r(g, px, 17 - hh, 1, hh, hh > 6 ? 0xFFD8B048 : 0xFF6FA84A);
                    if (hh > 6) r(g, px - 1, 8, 3, 3, 0xFFF0D070);
                }
                r(g, at - 7, 9, 5, 5, FERRO);
                g.pose().pushPose();
                g.pose().translate(at < 6 || at > 34 ? -40 : at, 12, 0);
                GuiFx.gear(g, 0, 0, 0f, on, COBRE, LATAO);
                g.pose().popPose();
            }
            case "mechanical_arm" -> {
                float a = on ? Mth.sin(t * .09f) : -.6f;
                r(g, 0, 17, 40, 3, FERRO_ESC);
                r(g, 2, 13, 8, 4, 0xFF85583A);
                r(g, 30, 13, 8, 4, 0xFF85583A);
                r(g, 16, 14, 8, 3, LATAO);
                int ex = 20 + Math.round(a * 7), hx = 20 + Math.round(a * 14), hy = 5 + Math.round(Math.abs(a) * 4);
                for (int k = 0; k <= 8; k++) {
                    r(g, Math.round(Mth.lerp(k / 8f, 19, ex)), Math.round(Mth.lerp(k / 8f, 13, 4)), 2, 2, FERRO_LUZ);
                    r(g, Math.round(Mth.lerp(k / 8f, ex, hx)), Math.round(Mth.lerp(k / 8f, 4, hy)), 2, 2, FERRO);
                }
                r(g, hx - 1, hy + 1, 4, 1, LATAO);
                if (on && Mth.cos(t * .09f) > 0) r(g, hx - 1, hy + 2, 4, 3, COBRE);
            }
            case "atomized_engine" -> {
                float s = Mth.sin(t * .5f);
                int py = 7 + Math.round(s * 3);
                r(g, 11, 2, 18, 13, FERRO_ESC);
                r(g, 13, 3, 14, 12, 0xFF1B1A26);
                if (on && s > 0) r(g, 13, 3, 14, py - 3, s > .6f ? BRASA_LUZ : BRASA);
                r(g, 13, py, 14, 4, FERRO_LUZ);
                r(g, 13, py + 2, 14, 1, FERRO);
                r(g, 19, py + 4, 2, 15 - py, LATAO);
                r(g, 15, 17, 10, 3, COBRE);
                if (on) for (int k = 0; k < 3; k++) r(g, 32 + (int) ((t * .2f + k * 2) % 6), 9 - (int) ((t * .3f + k * 3) % 8), 2, 2, 0xFF8D8A96);
            }
            case "leaching_vat" -> {
                r(g, 6, 5, 28, 14, FERRO_ESC);
                r(g, 8, 5, 24, 12, 0xFF10201C);
                r(g, 8, 8, 24, 9, ACIDO);
                for (int k = 0; k < 4; k++) r(g, 11 + k * 5, 14 + k % 2, 3, 2, k % 2 == 0 ? COBRE : PEDRA);
                r(g, 4, 5, 32, 1, LATAO);
                bubbles(g, 9, 8, 22, 9, t, on, ACIDO_LUZ);
            }
            case "acid_recycler" -> {
                for (int k = 0; k < 2; k++) {
                    int bx = k * 23 + 2;
                    r(g, bx, 3, 13, 16, FERRO_ESC);
                    r(g, bx + 1, 5, 11, 12, 0xFF10201C);
                    r(g, bx + 1, 8, 11, 9, k == 0 ? 0xFFB59A2E : ACIDO);
                    bubbles(g, bx + 2, 8, 9, 9, t + k * 7, on, k == 0 ? 0xFFF0E090 : ACIDO_LUZ);
                }
                r(g, 15, 9, 10, 3, COBRE);
                if (on) r(g, 15 + (int) (t * .5f % 10), 10, 2, 1, 0xFFFFFFFF);
            }
            case "cryo_plant" -> {
                r(g, 13, 2, 14, 17, FERRO_ESC);
                r(g, 15, 4, 10, 13, 0xFF16303C);
                r(g, 15, 9, 10, 8, 0xFF8FD8F0);
                r(g, 15, 9, 10, 1, 0xFFFFFFFF);
                for (int k = 0; k < 7; k++) {
                    int px = (k * 13 + 3) % 38, py = (int) ((t * .25f + k * 5) % 20);
                    r(g, px, py, 1, 1, 0xFFDDF6FF);
                    if (k % 3 == 0) { r(g, px - 1, py, 3, 1, 0xFFDDF6FF); r(g, px, py - 1, 1, 3, 0xFFDDF6FF); }
                }
            }
            case "transport_pad" -> {
                r(g, 8, 16, 24, 3, FERRO);
                r(g, 11, 15, 18, 1, CIANO);
                for (int k = 0; k < 3; k++) {
                    int yy = 14 - (int) ((t * .3f + k * 5) % 15);
                    if (on) r(g, 12, yy, 16, 1, 0xAA6FE8FF);
                }
                r(g, 17, on ? 8 + Math.round(2 * Mth.sin(t * .15f)) : 10, 6, 5, COBRE);
            }
            case "laser_quarry" -> {
                int at = on ? Math.round(20 + 14 * Mth.sin(t * .05f)) : 20;
                r(g, 0, 11, 40, 3, 0xFF6FA84A);
                r(g, 0, 13, 40, 7, PEDRA);
                for (int k = 0; k < 5; k++) r(g, 4 + k * 8, 15 + k % 2 * 2, 2, 2, k % 2 == 0 ? 0xFF3FD0C8 : LATAO);
                r(g, 3, 0, 34, 2, FERRO);
                r(g, at - 2, 1, 5, 3, LATAO);
                if (on) {
                    r(g, at - 1, 4, 3, 12, 0x66FF6A8A);
                    r(g, at, 4, 1, 13, 0xFFFFC8D4);
                }
            }
            case "matter_synthesizer" -> {
                for (int k = 0; k < 10; k++) {                                // particulas em espiral viram um cristal
                    float q = ((on ? t * .02f : .4f) + k * .1f) % 1f, an = q * 9 + k, rr = (1 - q) * 17;
                    r(g, 20 + Math.round(Mth.cos(an) * rr), 10 + Math.round(Mth.sin(an) * rr * .5f), 1, 1, k % 2 == 0 ? CIANO : 0xFFCDACFF);
                }
                r(g, 18, 6, 4, 8, 0xFFA878F4);
                r(g, 17, 8, 6, 4, 0xFFCDACFF);
                r(g, 19, 7, 1, 3, 0xFFFFFFFF);
            }
            case "drone_dock" -> {
                int up = on ? 4 + Math.round(2 * Mth.sin(t * .1f)) : 9;
                r(g, 8, 17, 24, 3, FERRO);
                r(g, 18, 17, 4, 1, CIANO);
                r(g, 15, up, 10, 4, 0xFFE2DCCF);
                r(g, 18, up + 1, 4, 2, CIANO);
                int w = on && (int) t % 2 == 0 ? 3 : 9;
                r(g, 12 - w / 2, up - 1, w, 1, FERRO_LUZ);
                r(g, 28 - w / 2, up - 1, w, 1, FERRO_LUZ);
                r(g, 17, up + 4, 6, 4, 0xFF85583A);
            }
            default -> {
            }
        }
    }

    private static void bubbles(GuiGraphics g, int x, int y, int w, int h, float t, boolean on, int c) {
        r(g, x - 1, y, w + 2, 1, c);
        if (!on) return;
        for (int k = 0; k < 7; k++) r(g, x + (k * 7 + 2) % w, y + h - 1 - (int) ((t * (.2f + k % 3 * .08f) + k * 4) % (h - 1)), 1 + k % 2, 1 + k % 2, c);
    }
}
