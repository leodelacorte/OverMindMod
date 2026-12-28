package com.modtek.core.client;

import com.modtek.ModTek;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Area 5 da beleza (telas): efeitos comuns a todas as telas do mod, desenhados com fill (sem textura nova).
 * <ul>
 * <li>{@link #flow}: barra viva - faixas de luz subindo pelo que esta cheio e superficie ondulando no topo;</li>
 * <li>{@link #gear}: engrenagem de progresso que gira enquanto a maquina trabalha;</li>
 * <li>{@link #scanlines}: linhas de varredura de tela antiga nos visores;</li>
 * <li>abrir tela: toda tela do mod entra crescendo de 94% e clareando em 0,15 s.</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class GuiFx {
    private GuiFx() {}

    private static float now() {
        return (Util.getMillis() % 1_000_000L) / 50f;          // em "ticks" (20 por segundo), sem depender do mundo
    }

    private static int shade(int argb, float k) {
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        if (k >= 0) {
            r += (int) ((255 - r) * k);
            g += (int) ((255 - g) * k);
            b += (int) ((255 - b) * k);
        } else {
            r = (int) (r * (1 + k));
            g = (int) (g * (1 + k));
            b = (int) (b * (1 + k));
        }
        return a << 24 | r << 16 | g << 8 | b;
    }

    /**
     * Anima o trecho cheio de uma barra (x0..x1, y0..y1 em pixels de tela). Vertical (mais alta que larga): faixas
     * claras sobem e o topo ondula. Horizontal: as faixas correm para a direita e a ponta ondula.
     */
    public static void flow(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int w = x1 - x0, h = y1 - y0;
        if (w <= 0 || h <= 0) return;
        float t = now();
        int light = shade(color, 0.35f), dark = shade(color, -0.22f);
        if (h >= w) {
            for (int k = 0; k < 2; k++) {                                     // duas faixas de luz subindo
                int y = y1 - 1 - (int) ((t * 0.9f + k * 17) % (h + 6)) + 3;
                if (y >= y0 && y < y1) g.fill(x0, y, x1, y + 1, light);
            }
            for (int x = x0; x < x1; x++) {                                   // superficie: 1 px que sobe e desce
                int dy = Mth.sin(t * 0.25f + x * 0.9f) > 0.3f ? 1 : 0;
                g.fill(x, y0, x + 1, y0 + 1 + dy, dy > 0 ? light : dark);
            }
            if (w >= 4 && h > 6) {                                            // bolinha subindo (cara de liquido)
                int bx = x0 + 1 + (int) ((t * 0.37f) % Math.max(1, w - 2));
                int by = y1 - 2 - (int) ((t * 0.6f) % Math.max(1, h - 3));
                g.fill(bx, by, bx + 1, by + 1, light);
            }
        } else {
            for (int k = 0; k < 2; k++) {
                int x = x0 + (int) ((t * 1.2f + k * 29) % (w + 6)) - 3;
                if (x >= x0 && x < x1) g.fill(x, y0, x + 1, y1, light);
            }
            for (int y = y0; y < y1; y++) {
                int dx = Mth.sin(t * 0.25f + y * 0.9f) > 0.3f ? 1 : 0;
                g.fill(x1 - 1 - dx, y, x1, y + 1, dx > 0 ? light : dark);
            }
        }
    }

    /**
     * Engrenagem de 10 px (centro cx, cy) que gira com o progresso: parada em 0, girando enquanto avanca.
     * Desenhada por pixels (8 dentes + cubo), nas cores dadas.
     */
    public static void gear(GuiGraphics g, int cx, int cy, float progress, boolean working, int body, int edge) {
        float a = working ? now() * 0.12f : progress * 6.283f;
        for (int k = 0; k < 8; k++) {                                         // dentes
            float ang = a + k * 0.785f;
            int tx = cx + Math.round(Mth.cos(ang) * 4.3f), ty = cy + Math.round(Mth.sin(ang) * 4.3f);
            g.fill(tx - 1, ty - 1, tx + 1, ty + 1, edge);
        }
        for (int dy = -3; dy <= 3; dy++) {                                    // disco
            for (int dx = -3; dx <= 3; dx++) {
                int d2 = dx * dx + dy * dy;
                if (d2 <= 11) g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, d2 >= 7 ? edge : body);
            }
        }
        g.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFF1A1D22);                   // furo do eixo
    }

    /** Linhas de varredura (1 px escuro a cada 2) e uma faixa clara que desce devagar, como monitor antigo. */
    public static void scanlines(GuiGraphics g, int x0, int y0, int x1, int y1) {
        for (int y = y0; y < y1; y += 2) g.fill(x0, y, x1, y + 1, 0x14000000);
        int h = y1 - y0;
        if (h <= 4) return;
        int y = y0 + (int) ((now() * 0.6f) % (h + 12)) - 6;
        for (int k = 0; k < 4; k++) {
            int yy = y + k;
            if (yy >= y0 && yy < y1) g.fill(x0, yy, x1, yy + 1, (0x10 - k * 3) << 24 | 0xBFF4FF);
        }
    }

    // ------------------------------------------------------------------ letras e casas do inventario
    /**
     * Escala de texto que cai em pixels inteiros da tela: 0,45 ou 0,6 fazem as letras perderem colunas e ficarem ilegiveis.
     * Arredonda para o tamanho nitido mais proximo (nunca abaixo de 1 pixel por ponto da fonte).
     */
    public static float crisp(float scale) {
        double gui = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
        if (scale >= 1f || gui < 2) return scale;
        return (float) (Math.max(1, Math.ceil(scale * gui - 0.501)) / gui);
    }

    /** Escreve encolhendo so o necessario para caber em {@code maxW}. */
    public static void fit(GuiGraphics g, net.minecraft.client.gui.Font font, net.minecraft.network.chat.Component text, int x, int y, int maxW, int color) {
        float w = font.width(text), k = w <= maxW ? 1f : maxW / w;
        if (k < 1f) {
            double gui = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
            k = (float) (Math.max(1, Math.floor(k * gui)) / gui);
        }
        g.pose().pushPose();
        g.pose().translate(x, y + (1f - k) * 4f, 0);
        g.pose().scale(k, k, 1f);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    /** Letras dos botoes: todos da mesma tela no mesmo tamanho (o do texto mais comprido), centrados na altura. */
    public static void buttons(GuiGraphics g, net.minecraft.client.gui.Font font, net.minecraft.network.chat.Component[] text, int[][] at, int y, int dx, int color) {
        float k = 1f;
        for (int i = 0; i < text.length; i++) k = Math.min(k, (at[i][1] - dx - 3f) / font.width(text[i]));
        if (k < 1f) {
            double gui = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
            k = (float) (Math.max(1, Math.floor(k * gui)) / gui);
        }
        for (int i = 0; i < text.length; i++) {
            g.pose().pushPose();
            g.pose().translate(at[i][0] + dx, y + (1f - k) * 4f, 0);
            g.pose().scale(k, k, 1f);
            g.drawString(font, text[i], 0, 0, color, false);
            g.pose().popPose();
        }
    }

    /** Telas que nao desenhavam as casas do inventario -> [luz, borda, fundo] no tema de cada uma. */
    private static final Map<String, int[]> SLOT_THEME = new java.util.HashMap<>();

    static {
        int[] ceramic = {0xFFFFFAF0, 0xFF8E8690, 0xFFBDB5B4}, brass = {0xFF7A5A4C, 0xFF2A1C1E, 0xFF382629}, dark = {0xFF4A5C84, 0xFF0C1122, 0xFF182038};
        for (String n : new String[]{"ArcReactorScreen", "CrystallizerScreen", "ElectrochemScreen", "SupercriticalScreen"}) SLOT_THEME.put(n, ceramic);
        for (String n : new String[]{"PiezoGeneratorScreen", "WindTurbineScreen"}) SLOT_THEME.put(n, brass);
        for (String n : new String[]{"AcceleratorScreen", "PcCaseScreen", "DatacenterRackScreen", "AndroidScreen"}) SLOT_THEME.put(n, dark);
    }

    @SubscribeEvent
    public static void slots(net.minecraftforge.client.event.ContainerScreenEvent.Render.Background e) {
        var screen = e.getContainerScreen();
        int[] c = ours(screen) ? SLOT_THEME.get(screen.getClass().getSimpleName()) : null;
        if (c == null) return;
        GuiGraphics g = e.getGuiGraphics();
        for (var slot : screen.getMenu().slots) {
            if (!(slot.container instanceof net.minecraft.world.entity.player.Inventory)) continue;
            int x = screen.getGuiLeft() + slot.x - 1, y = screen.getGuiTop() + slot.y - 1;
            g.fill(x, y, x + 18, y + 18, c[0]);
            g.fill(x, y, x + 17, y + 17, c[1]);
            g.fill(x + 1, y + 1, x + 17, y + 17, c[2]);
        }
    }

    // ------------------------------------------------------------------ paineis flutuantes (lista nova, area 5)
    /** Historico de energia de uma tela aberta: 60 amostras de 0,5 s (30 s). Amostrar todo quadro; desenha ao passar o mouse. */
    public static final class EnergyGraph {
        private final float[] v = new float[60];
        private int n;
        private long last;

        public void sample(float frac) {
            long now = Util.getMillis();
            if (now - last < 500) return;
            last = now;
            System.arraycopy(v, 1, v, 0, v.length - 1);
            v[v.length - 1] = Mth.clamp(frac, 0f, 1f);
            n = Math.min(v.length, n + 1);
        }

        /** Painel 96x46 acima do mouse: barras da carga nos ultimos 30 s (mais nova a direita). */
        public void draw(GuiGraphics g, net.minecraft.client.gui.Font font, int mx, int my, int screenW) {
            int w = 96, h = 46, x = Mth.clamp(mx + 10, 2, screenW - w - 2), y = Math.max(2, my - h - 8);
            g.pose().pushPose();
            g.pose().translate(0, 0, 500);
            g.fill(x, y, x + w, y + h, 0xF0101418);
            g.renderOutline(x, y, w, h, 0xFFFFB347);
            g.pose().pushPose();
            g.pose().scale(crisp(.6f), crisp(.6f), 1f);
            g.drawString(font, net.minecraft.network.chat.Component.translatable("gui.modtek.graph.energy"), (int) ((x + 4) / .6f), (int) ((y + 3) / .6f), 0xFFFFE2B0, false);
            g.pose().popPose();
            int gx = x + 4, gy0 = y + 11, gy1 = y + h - 4, gw = w - 8;
            g.fill(gx, gy0, gx + gw, gy1, 0xFF0B0F13);
            for (int k = 1; k < 4; k++) g.fill(gx, gy1 - (gy1 - gy0) * k / 4, gx + gw, gy1 - (gy1 - gy0) * k / 4 + 1, 0x30FFFFFF);
            for (int i = 0; i < n; i++) {
                int idx = v.length - n + i, bx = gx + gw - (n - i) * gw / v.length;
                int hh = Math.round((gy1 - gy0) * v[idx]);
                if (hh > 0) g.fill(bx, gy1 - hh, bx + Math.max(1, gw / v.length), gy1, i == n - 1 ? 0xFFFFE2B0 : 0xFFFF9F1C);
            }
            g.pose().popPose();
        }
    }

    /**
     * Mapa dos 6 lados (cruz de um cubo aberto: cima, oeste/frente/leste/tras, baixo), cada lado na cor do seu modo;
     * o lado sob o mouse fica com contorno branco. {@code modes}/{@code letters} na ordem de Direction (baixo, cima, norte, sul, oeste, leste).
     */
    public static void sideNet(GuiGraphics g, net.minecraft.client.gui.Font font, int mx, int my, int screenW, int[] colors,
                               String[] letters, int highlight) {
        int c = 12, w = 4 * c + 8, h = 3 * c + 8, x = Mth.clamp(mx + 10, 2, screenW - w - 2), y = Math.max(2, my - h - 8);
        int[][] at = {{1, 2}, {1, 0}, {1, 1}, {3, 1}, {0, 1}, {2, 1}};          // posicao na cruz de cada Direction
        g.pose().pushPose();
        g.pose().translate(0, 0, 500);
        g.fill(x, y, x + w, y + h, 0xF0101418);
        g.renderOutline(x, y, w, h, 0xFF35D6F0);
        for (int d = 0; d < 6; d++) {
            int sx = x + 4 + at[d][0] * c, sy = y + 4 + at[d][1] * c;
            g.fill(sx, sy, sx + c - 1, sy + c - 1, colors[d]);
            if (d == highlight) g.renderOutline(sx - 1, sy - 1, c + 1, c + 1, 0xFFFFFFFF);
            g.pose().pushPose();
            g.pose().scale(crisp(.6f), crisp(.6f), 1f);
            g.drawString(font, letters[d], (int) ((sx + 3) / .6f), (int) ((sy + 3) / .6f), 0xFF101418, false);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ animacao de abrir
    private static final Map<Screen, Long> OPENED = new WeakHashMap<>();
    private static final float OPEN_MS = 150f;

    private static boolean ours(Screen s) {
        return s != null && s.getClass().getName().startsWith("com.modtek.");
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening e) {
        if (ours(e.getNewScreen())) OPENED.put(e.getNewScreen(), Util.getMillis());
    }

    @SubscribeEvent
    public static void before(ScreenEvent.Render.Pre e) {
        Screen s = e.getScreen();
        if (!ours(s)) return;
        Long t0 = OPENED.get(s);
        float k = t0 == null ? 1f : Mth.clamp((Util.getMillis() - t0) / OPEN_MS, 0f, 1f);
        float ease = 1f - (1f - k) * (1f - k);
        float sc = 0.94f + 0.06f * ease;
        var pose = e.getGuiGraphics().pose();
        pose.pushPose();
        pose.translate(s.width / 2f, s.height / 2f, 0);
        pose.scale(sc, sc, 1f);
        pose.translate(-s.width / 2f, -s.height / 2f, 0);
    }

    @SubscribeEvent
    public static void after(ScreenEvent.Render.Post e) {
        Screen s = e.getScreen();
        if (!ours(s)) return;
        e.getGuiGraphics().pose().popPose();
        Long t0 = OPENED.get(s);
        if (t0 == null) return;
        float k = (Util.getMillis() - t0) / OPEN_MS;
        if (k >= 1f) {
            OPENED.remove(s);
            return;
        }
        int a = (int) (200 * (1f - k));                                       // clareia: some um veu escuro por cima
        e.getGuiGraphics().fill(0, 0, s.width, s.height, a << 24 | 0x0B0F13);
    }

    /** Texto em tamanho cheio, cortado com reticencias quando nao cabe: em lista, todas as linhas ficam do mesmo tamanho. */
    public static void clip(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.gui.Font font, net.minecraft.network.chat.Component text, int x, int y, int maxW, int color) {
        String s = text.getString();
        if (font.width(s) > maxW) s = font.plainSubstrByWidth(s, maxW - font.width("…")).stripTrailing() + "…";
        g.drawString(font, s, x, y, color, false);
    }
}
